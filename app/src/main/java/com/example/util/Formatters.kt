package com.example.util

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import java.io.File
import java.io.FileOutputStream
import java.security.SecureRandom
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object Formatters {
    private val indianLocale = Locale("hi", "IN")
    private val isoDateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    private val isoDateTimeFormat = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US)
    private val displayDateFormat = SimpleDateFormat("dd MMM yyyy", Locale("hi", "IN"))
    private val random = SecureRandom()
    private val tokenChars = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz23456789"

    fun formatRupees(amount: Double): String {
        val formatter = NumberFormat.getCurrencyInstance(Locale("en", "IN"))
        formatter.maximumFractionDigits = if (amount % 1.0 == 0.0) 0 else 2
        return formatter.format(amount)
    }

    fun formatQty(qty: Double): String {
        return if (qty % 1.0 == 0.0) qty.toInt().toString() else String.format(Locale.US, "%.2f", qty)
    }

    fun todayIso(): String = isoDateFormat.format(Date())

    fun daysAgoIso(days: Int): String {
        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_YEAR, -days)
        return isoDateFormat.format(cal.time)
    }

    fun daysAheadIso(days: Int): String {
        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_YEAR, days)
        return isoDateFormat.format(cal.time)
    }

    fun expiryIso(daysValid: Int = 30): String {
        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_YEAR, daysValid)
        return isoDateTimeFormat.format(cal.time)
    }

    fun formatDisplayDate(iso: String): String {
        if (iso.isBlank()) return "तय नहीं"
        return try {
            val date = isoDateFormat.parse(iso) ?: return iso
            displayDateFormat.format(date)
        } catch (_: Exception) {
            iso
        }
    }

    fun isOverdue(dueDateIso: String, balance: Double): Boolean {
        if (dueDateIso.isBlank() || balance <= 0.0) return false
        return dueDateIso < todayIso()
    }

    fun isDueToday(dueDateIso: String, balance: Double): Boolean {
        if (dueDateIso.isBlank() || balance <= 0.0) return false
        return dueDateIso == todayIso()
    }

    fun generatePortalToken(length: Int = 24): String {
        val sb = StringBuilder(length)
        repeat(length) {
            sb.append(tokenChars[random.nextInt(tokenChars.length)])
        }
        return "tok_$sb"
    }

    fun buildPortalLink(baseUrl: String, token: String): String {
        val cleanBase = baseUrl.trim().trimEnd('/')
        return if (cleanBase.startsWith("https://") || cleanBase.startsWith("http://")) {
            "$cleanBase/?token=$token"
        } else {
            "https://mintu-dukan-ai.web.app/?token=$token"
        }
    }

    fun buildReminderHindiMessage(
        shopName: String,
        customerName: String,
        balance: Double,
        dueDate: String,
        promiseNote: String,
        portalLink: String,
        upiId: String
    ): String = buildString {
        append("नमस्ते $customerName जी,\n")
        append("$shopName की ओर से विनम्र स्मरण।\n")
        append("आपका वर्तमान बाकी उधार: ${formatRupees(balance)}\n")
        if (dueDate.isNotBlank()) {
            append("भुगतान तारीख: ${formatDisplayDate(dueDate)}\n")
        }
        if (promiseNote.isNotBlank()) {
            append("नोट/वादा: $promiseNote\n")
        }
        if (upiId.isNotBlank()) {
            append("UPI ID: $upiId\n")
        }
        append("\nअपना बिल और खाता देखने के लिए निजी लिंक:\n$portalLink\n")
        append("(यदि भुगतान हो चुका हो तो कृपया इस संदेश को अनदेखा करें। धन्यवाद!)")
    }

    fun shareText(context: Context, title: String, text: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        context.startActivity(Intent.createChooser(intent, title))
    }

    fun shareOnWhatsApp(context: Context, phone: String, text: String) {
        val digits = phone.filter { it.isDigit() }
        val normalized = when {
            digits.length == 10 -> "91$digits"
            digits.length >= 11 -> digits
            else -> ""
        }
        try {
            val intent = if (normalized.isNotBlank()) {
                Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/$normalized?text=${Uri.encode(text)}"))
            } else {
                Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    setPackage("com.whatsapp")
                    putExtra(Intent.EXTRA_TEXT, text)
                }
            }
            context.startActivity(intent)
        } catch (_: Exception) {
            shareText(context, "संदेश साझा करें", text)
        }
    }

    fun sendSmsManual(context: Context, phone: String, text: String) {
        val cleanPhone = phone.filter { it.isDigit() || it == '+' }
        val uri = if (cleanPhone.isNotBlank()) Uri.parse("smsto:$cleanPhone") else Uri.parse("smsto:")
        val intent = Intent(Intent.ACTION_SENDTO, uri).apply {
            putExtra("sms_body", text)
        }
        try {
            context.startActivity(intent)
        } catch (_: Exception) {
            Toast.makeText(context, "SMS ऐप नहीं मिला, शेयर विकल्प खोल रहे हैं", Toast.LENGTH_SHORT).show()
            shareText(context, "SMS साझा करें", text)
        }
    }

    fun copyToClipboard(context: Context, label: String, text: String) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText(label, text))
        Toast.makeText(context, "कॉपी हो गया!", Toast.LENGTH_SHORT).show()
    }

    fun copyUriToInternalQr(context: Context, sourceUri: Uri): String? {
        return try {
            val qrDir = File(context.filesDir, "qr").apply { mkdirs() }
            val dest = File(qrDir, "merchant_upi_qr.jpg")
            context.contentResolver.openInputStream(sourceUri)?.use { input ->
                FileOutputStream(dest).use { output ->
                    input.copyTo(output)
                }
            } ?: return null
            dest.absolutePath
        } catch (_: Exception) {
            null
        }
    }

    fun hindiDateLocale(): Locale = indianLocale
}
