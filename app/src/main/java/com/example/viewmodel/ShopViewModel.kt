package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AiChatMessage
import com.example.data.AiShopAssistantService
import com.example.data.AuditLog
import com.example.data.BillLineItem
import com.example.data.Customer
import com.example.data.DashboardMetrics
import com.example.data.DiaryTransaction
import com.example.data.ReminderLog
import com.example.data.ShopBill
import com.example.data.ShopRepository
import com.example.data.ShopSettings
import com.example.data.UiState
import com.example.util.Formatters
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID

class ShopViewModel(
    private val repository: ShopRepository,
    val currentUserId: String,
    private val aiService: AiShopAssistantService = AiShopAssistantService()
) : ViewModel() {

    private companion object {
        const val TAG = "ShopViewModel"
        const val STOP_TIMEOUT_MS = 5000L
    }

    private fun <T> Flow<T>.asUiStateFlow(initial: UiState<T> = UiState.Loading): StateFlow<UiState<T>> =
        this.map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Stream error in ShopViewModel", rootError)
                emit(UiState.Error(rootError.message ?: "डेटा लोड करने में समस्या आई।"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = initial
            )

    val settingsState: StateFlow<UiState<ShopSettings>> =
        repository.observeSettings(currentUserId).asUiStateFlow()

    val customersState: StateFlow<UiState<List<Customer>>> =
        repository.observeCustomers(currentUserId).asUiStateFlow()

    val transactionsState: StateFlow<UiState<List<DiaryTransaction>>> =
        repository.observeTransactions(currentUserId).asUiStateFlow()

    val billsState: StateFlow<UiState<List<ShopBill>>> =
        repository.observeBills(currentUserId).asUiStateFlow()

    val remindersState: StateFlow<UiState<List<ReminderLog>>> =
        repository.observeReminders(currentUserId).asUiStateFlow()

    val auditLogsState: StateFlow<UiState<List<AuditLog>>> =
        repository.observeAuditLogs(currentUserId).asUiStateFlow()

    val dashboardMetrics: StateFlow<DashboardMetrics> = combine(
        customersState,
        transactionsState,
        billsState
    ) { custState, txState, billState ->
        val customers = (custState as? UiState.Success)?.data.orEmpty()
        val txs = (txState as? UiState.Success)?.data.orEmpty()
        val bills = (billState as? UiState.Success)?.data.orEmpty()
        val today = Formatters.todayIso()

        val todayBillsTotal = bills.filter { it.billDate == today }.sumOf { it.grandTotal }
        val todayUdhariTotal = txs.filter { it.txDate == today && it.type == "UDHARI" }.sumOf { it.totalAmount }
        val todaySales = todayBillsTotal + todayUdhariTotal

        val todayPayments = txs
            .filter { it.txDate == today && it.paymentStatus == "CONFIRMED" }
            .sumOf { if (it.type == "PAYMENT") it.totalAmount else it.paidAmount } +
            bills.filter { it.billDate == today }.sumOf { it.paidAmount }

        val totalUdhari = customers.sumOf { it.totalUdhari }
        val totalCollected = customers.sumOf { it.totalPaid }
        val totalRemaining = customers.sumOf { it.balance }
        val overdue = customers.filter { Formatters.isOverdue(it.nextDueDate, it.balance) }
        val dueToday = customers.filter { Formatters.isDueToday(it.nextDueDate, it.balance) }
        val pendingCount = txs.count { it.paymentStatus == "PENDING_VERIFICATION" }

        DashboardMetrics(
            todaySales = todaySales,
            totalUdhari = totalUdhari,
            totalCollected = totalCollected,
            totalRemaining = totalRemaining,
            todayPayments = todayPayments,
            overdueCount = overdue.size,
            overdueCustomers = overdue,
            dueTodayCustomers = dueToday,
            pendingVerificationCount = pendingCount,
            totalCustomers = customers.size
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
        initialValue = DashboardMetrics()
    )

    private val _toastMessage = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val toastMessage: SharedFlow<String> = _toastMessage.asSharedFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    // AI Chat state
    private val _aiMessages = MutableStateFlow(
        listOf(
            AiChatMessage(
                id = "welcome",
                isUser = false,
                text = "नमस्ते! मैं आपका **Mintu दुकान AI** सहायक हूँ। आप मुझसे हिंदी में बोलकर या लिखकर पूछ सकते हैं:\n• \"आज कितने पैसे जमा हुए?\"\n• \"किस ग्राहक का सबसे ज़्यादा उधार बाकी है?\"\n• \"समय पार ग्राहक कौन हैं?\"\n\nमैं कोई भी रिकॉर्ड बदलने या संदेश भेजने से पहले आपकी अनुमति ज़रूर लूँगा।"
            )
        )
    )
    val aiMessages: StateFlow<List<AiChatMessage>> = _aiMessages.asStateFlow()

    private val _aiLoading = MutableStateFlow(false)
    val aiLoading: StateFlow<Boolean> = _aiLoading.asStateFlow()

    fun currentSettings(): ShopSettings =
        (settingsState.value as? UiState.Success)?.data ?: ShopSettings(userId = currentUserId)

    fun currentCustomers(): List<Customer> =
        (customersState.value as? UiState.Success)?.data.orEmpty()

    fun currentTransactions(): List<DiaryTransaction> =
        (transactionsState.value as? UiState.Success)?.data.orEmpty()

    fun currentBills(): List<ShopBill> =
        (billsState.value as? UiState.Success)?.data.orEmpty()

    fun currentReminders(): List<ReminderLog> =
        (remindersState.value as? UiState.Success)?.data.orEmpty()

    fun addCustomer(
        name: String,
        phone: String,
        address: String,
        notes: String,
        reminderOptIn: Boolean,
        onCreated: (String) -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.addCustomer(name, phone, address, notes, reminderOptIn)
            _isBusy.value = false
            res.onSuccess { id ->
                _toastMessage.tryEmit("ग्राहक जोड़ा गया: $name")
                onCreated(id)
            }.onFailure { err ->
                _toastMessage.tryEmit("त्रुटि: ${err.localizedMessage ?: "ग्राहक नहीं जुड़ पाया"}")
            }
        }
    }

    fun updateCustomer(
        customerId: String,
        name: String,
        phone: String,
        address: String,
        notes: String,
        reminderOptIn: Boolean,
        remindersStopped: Boolean
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.updateCustomer(customerId, name, phone, address, notes, reminderOptIn, remindersStopped)
            _isBusy.value = false
            res.onSuccess {
                _toastMessage.tryEmit("ग्राहक विवरण सेव हो गया")
            }.onFailure { err ->
                _toastMessage.tryEmit("त्रुटि: ${err.localizedMessage ?: "अपडेट नहीं हो पाया"}")
            }
        }
    }

    fun rotatePortalToken(customer: Customer, onNewToken: (String) -> Unit = {}) {
        viewModelScope.launch {
            val res = repository.rotatePortalToken(customer.id, customer.name)
            res.onSuccess { token ->
                _toastMessage.tryEmit("नया निजी लिंक बन गया (30 दिन वैध)")
                onNewToken(token)
            }.onFailure { err ->
                _toastMessage.tryEmit("त्रुटि: ${err.localizedMessage ?: "लिंक अपडेट नहीं हो सका"}")
            }
        }
    }

    fun addUdhari(
        customer: Customer,
        itemName: String,
        quantity: Double,
        unitPrice: Double,
        dueDate: String,
        promiseNote: String
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.addUdhariEntry(customer, itemName, quantity, unitPrice, dueDate, promiseNote)
            _isBusy.value = false
            res.onSuccess {
                _toastMessage.tryEmit("उधारी डायरी में दर्ज हो गया")
            }.onFailure { err ->
                _toastMessage.tryEmit("त्रुटि: ${err.localizedMessage ?: "उधारी सेव नहीं हुई"}")
            }
        }
    }

    fun recordPayment(
        customer: Customer,
        amount: Double,
        paymentRef: String,
        confirmedByOwner: Boolean,
        note: String
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.recordPayment(customer, amount, paymentRef, confirmedByOwner, note)
            _isBusy.value = false
            res.onSuccess {
                _toastMessage.tryEmit(
                    if (confirmedByOwner) "भुगतान जमा पक्का हो गया!" else "भुगतान रेफरेंस सेव हुआ (जांच बाकी)"
                )
            }.onFailure { err ->
                _toastMessage.tryEmit("त्रुटि: ${err.localizedMessage ?: "भुगतान सेव नहीं हुआ"}")
            }
        }
    }

    fun confirmPendingPayment(tx: DiaryTransaction, customer: Customer) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.confirmPendingPayment(tx, customer)
            _isBusy.value = false
            res.onSuccess {
                _toastMessage.tryEmit("भुगतान मालिक द्वारा सत्यापित हो गया!")
            }.onFailure { err ->
                _toastMessage.tryEmit("त्रुटि: ${err.localizedMessage ?: "सत्यापन नहीं हुआ"}")
            }
        }
    }

    fun createBill(
        customer: Customer,
        items: List<BillLineItem>,
        discount: Double,
        paidAmount: Double,
        dueDate: String,
        onBillCreated: (ShopBill) -> Unit
    ) {
        val nextNo = "MPGS-${1001 + currentBills().size}"
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.createBill(customer, nextNo, items, discount, paidAmount, dueDate)
            _isBusy.value = false
            res.onSuccess { bill ->
                _toastMessage.tryEmit("बिल #$nextNo तैयार और डायरी में सेव हुआ!")
                onBillCreated(bill)
            }.onFailure { err ->
                _toastMessage.tryEmit("त्रुटि: ${err.localizedMessage ?: "बिल नहीं बन सका"}")
            }
        }
    }

    fun logReminder(
        customer: Customer,
        channel: String,
        status: String,
        followUpCount: Long,
        messagePreview: String,
        portalLink: String
    ) {
        viewModelScope.launch {
            val res = repository.logReminder(customer, channel, status, followUpCount, messagePreview, portalLink)
            res.onSuccess {
                _toastMessage.tryEmit("रिमाइंडर रिकॉर्ड सेव हुआ")
            }.onFailure { err ->
                _toastMessage.tryEmit("त्रुटि: ${err.localizedMessage ?: "रिमाइंडर सेव नहीं हुआ"}")
            }
        }
    }

    fun saveShopSettings(
        shopName: String,
        ownerName: String,
        phone: String,
        address: String,
        upiId: String,
        qrImageLocalPath: String,
        customerPortalBaseUrl: String,
        autoReminderEnabled: Boolean,
        maxFollowUps: Long
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.saveShopSettings(
                shopName, ownerName, phone, address, upiId,
                qrImageLocalPath, customerPortalBaseUrl, autoReminderEnabled, maxFollowUps
            )
            _isBusy.value = false
            res.onSuccess {
                _toastMessage.tryEmit("दुकान सेटिंग्स सुरक्षित सेव हो गईं!")
            }.onFailure { err ->
                _toastMessage.tryEmit("त्रुटि: ${err.localizedMessage ?: "सेटिंग्स सेव नहीं हुईं"}")
            }
        }
    }

    fun buildBackupJson(): String = repository.buildBackupJson(
        currentSettings(),
        currentCustomers(),
        currentTransactions(),
        currentBills(),
        currentReminders()
    )

    fun askAi(question: String) {
        val cleanQ = question.trim()
        if (cleanQ.isEmpty() || _aiLoading.value) return

        val userMsg = AiChatMessage(
            id = UUID.randomUUID().toString(),
            isUser = true,
            text = cleanQ
        )
        val assistantId = UUID.randomUUID().toString()
        _aiMessages.value = _aiMessages.value + userMsg
        _aiLoading.value = true

        viewModelScope.launch {
            try {
                val contextText = aiService.buildShopContextSummary(
                    settings = currentSettings(),
                    metrics = dashboardMetrics.value,
                    customers = currentCustomers(),
                    transactions = currentTransactions(),
                    bills = currentBills()
                )
                val reply = aiService.askStream(
                    question = cleanQ,
                    shopContext = contextText,
                    onChunk = { partial ->
                        val currentList = _aiMessages.value.toMutableList()
                        val idx = currentList.indexOfFirst { it.id == assistantId }
                        val msg = AiChatMessage(id = assistantId, isUser = false, text = partial)
                        if (idx >= 0) currentList[idx] = msg else currentList.add(msg)
                        _aiMessages.value = currentList
                    }
                )
                if (reply.isBlank()) {
                    _aiMessages.value = _aiMessages.value + AiChatMessage(
                        id = assistantId,
                        isUser = false,
                        text = "क्षमा करें, अभी उत्तर नहीं मिल सका। कृपया फिर पूछें।",
                        isError = true
                    )
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI timed out", e)
                _aiMessages.value = _aiMessages.value + AiChatMessage(
                    id = assistantId,
                    isUser = false,
                    text = "AI उत्तर आने में ज़्यादा समय लगा। कृपया फिर प्रयास करें।",
                    isError = true
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI assistant failed", e)
                _aiMessages.value = _aiMessages.value + AiChatMessage(
                    id = assistantId,
                    isUser = false,
                    text = "AI सेवा त्रुटि: ${e.localizedMessage ?: "कनेक्शन जांचें"}",
                    isError = true
                )
            } finally {
                _aiLoading.value = false
            }
        }
    }
}
