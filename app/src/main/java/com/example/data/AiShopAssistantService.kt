package com.example.data

import android.util.Log
import com.example.util.Formatters
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout

private const val AI_TAG = "AiShopAssistant"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

class AiShopAssistantService {
    private val systemPrompt = content {
        text(
            """
            आप "Mintu दुकान AI" हैं — "${"मिंटू पाठक जनरल शॉप"}" के विश्वसनीय हिंदी दुकान सहायक।
            नियम:
            1. हमेशा सरल, विनम्र और स्पष्ट हिंदी में जवाब दें।
            2. केवल दिए गए दुकान खाते (JSON/सारांश) के आधार पर उत्तर दें। कोई काल्पनिक ग्राहक या रकम न बनाएं।
            3. यदि दुकानदार किसी ग्राहक का उधार, आज की बिक्री, आज की वसूली, बाकी रकम या कल के पेमेंट वादे पूछे, तो सटीक रुपये (₹) और तारीख बताएं।
            4. कोई भी रिकॉर्ड बदलने या रिमाइंडर संदेश भेजने से पहले हमेशा मालिक से साफ़ अनुमति (confirmation) मांगें।
            5. उत्तर छोटे, साफ़ बुलेट पॉइंट्स में दें ताकि दुकानदार तुरंत पढ़ सकें।
            """.trimIndent()
        )
    }

    private fun createModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = systemPrompt,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val primaryModel by lazy {
        createModel("gemini-4-hydrogen", ThinkingLevel.LOW)
    }

    private val fallbackModel by lazy {
        createModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL)
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(block: suspend (GenerativeModel) -> T): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(AI_TAG, "Primary model timed out; failing over to flash-lite", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(AI_TAG, "Primary model transient error; failing over to flash-lite", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    fun buildShopContextSummary(
        settings: ShopSettings,
        metrics: DashboardMetrics,
        customers: List<Customer>,
        transactions: List<DiaryTransaction>,
        bills: List<ShopBill>
    ): String {
        val today = Formatters.todayIso()
        val customerLines = customers.take(40).joinToString("\n") { c ->
            "- ${c.name} | फोन: ${c.phone.ifBlank { "नहीं" }} | कुल उधारी: ₹${c.totalUdhari} | जमा: ₹${c.totalPaid} | बाकी: ₹${c.balance} | तारीख: ${c.nextDueDate.ifBlank { "तय नहीं" }} | वादा: ${c.lastPromise.ifBlank { "-" }}"
        }
        val recentTxLines = transactions.take(20).joinToString("\n") { t ->
            "- [${t.txDate}] ${t.type} | ${t.customerName} | ${t.itemName} | कुल ₹${t.totalAmount} | जमा ₹${t.paidAmount} | स्थिति: ${t.paymentStatus}"
        }
        return """
            दुकान का नाम: ${settings.shopName}
            मालिक: ${settings.ownerName}
            आज की तारीख: $today
            आज की बिक्री: ${Formatters.formatRupees(metrics.todaySales)}
            आज जमा पेमेंट: ${Formatters.formatRupees(metrics.todayPayments)}
            कुल उधारी: ${Formatters.formatRupees(metrics.totalUdhari)}
            कुल वसूली: ${Formatters.formatRupees(metrics.totalCollected)}
            कुल बाकी रकम: ${Formatters.formatRupees(metrics.totalRemaining)}
            समय पार ग्राहक संख्या: ${metrics.overdueCount}
            जांच बाकी UPI भुगतान: ${metrics.pendingVerificationCount}
            कुल बिल: ${bills.size}

            ग्राहक सूची:
            ${customerLines.ifBlank { "अभी कोई ग्राहक नहीं जुड़ा है।" }}

            हाल के लेन-देन:
            ${recentTxLines.ifBlank { "अभी कोई लेन-देन नहीं है।" }}
        """.trimIndent()
    }

    suspend fun askStream(
        question: String,
        shopContext: String,
        onChunk: (String) -> Unit
    ): String {
        val prompt = """
            नीचे दुकानदार के सुरक्षित खाते का वर्तमान डेटा है:
            $shopContext

            दुकानदार का सवाल: "$question"
            कृपया सरल हिंदी में सटीक जवाब दें।
        """.trimIndent()

        return runWithFallback { model ->
            val accumulated = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    accumulated.append(delta)
                    onChunk(accumulated.toString())
                }
            }
            accumulated.toString()
        }
    }
}
