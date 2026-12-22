package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

@Keep
@IgnoreExtraProperties
data class ShopSettings(
    @DocumentId val id: String = "shop",
    val userId: String = "",
    val shopName: String = "मिंटू पाठक जनरल शॉप",
    val ownerName: String = "मिंटू पाठक",
    val phone: String = "",
    val address: String = "",
    val upiId: String = "",
    val qrImageLocalPath: String = "",
    val customerPortalBaseUrl: String = "",
    val autoReminderEnabled: Boolean = true,
    val maxFollowUps: Long = 2L,
    val language: String = "hi",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Customer(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val phone: String = "",
    val address: String = "",
    val totalUdhari: Double = 0.0,
    val totalPaid: Double = 0.0,
    val balance: Double = 0.0,
    val nextDueDate: String = "",
    val lastPromise: String = "",
    val portalToken: String = "",
    val portalTokenExpiresAt: String = "",
    val reminderOptIn: Boolean = false,
    val remindersStopped: Boolean = false,
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class DiaryTransaction(
    @DocumentId val id: String = "",
    val userId: String = "",
    val customerId: String = "",
    val customerName: String = "",
    val type: String = "UDHARI", // UDHARI | PAYMENT | BILL
    val itemName: String = "",
    val quantity: Double = 1.0,
    val unitPrice: Double = 0.0,
    val totalAmount: Double = 0.0,
    val paidAmount: Double = 0.0,
    val balanceImpact: Double = 0.0,
    val dueDate: String = "",
    val promiseNote: String = "",
    val paymentRef: String = "",
    val paymentStatus: String = "DUE", // CONFIRMED | PENDING_VERIFICATION | DUE
    val txDate: String = "",
    val billId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class BillLineItem(
    val name: String = "",
    val qty: Double = 1.0,
    val price: Double = 0.0,
    val amount: Double = 0.0
)

@Keep
@IgnoreExtraProperties
data class ShopBill(
    @DocumentId val id: String = "",
    val userId: String = "",
    val billNumber: String = "",
    val customerId: String = "",
    val customerName: String = "",
    val customerPhone: String = "",
    val itemsSummary: String = "",
    val lineItems: List<Map<String, Any>> = emptyList(),
    val subtotal: Double = 0.0,
    val discount: Double = 0.0,
    val grandTotal: Double = 0.0,
    val paidAmount: Double = 0.0,
    val remainingAmount: Double = 0.0,
    val dueDate: String = "",
    val billDate: String = "",
    val paymentStatus: String = "UNPAID", // PAID | PARTIAL | UNPAID
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun parsedLineItems(): List<BillLineItem> = lineItems.map { map ->
        BillLineItem(
            name = (map["name"] as? String).orEmpty(),
            qty = (map["qty"] as? Number)?.toDouble() ?: 0.0,
            price = (map["price"] as? Number)?.toDouble() ?: 0.0,
            amount = (map["amount"] as? Number)?.toDouble() ?: 0.0
        )
    }
}

@Keep
@IgnoreExtraProperties
data class ReminderLog(
    @DocumentId val id: String = "",
    val userId: String = "",
    val customerId: String = "",
    val customerName: String = "",
    val customerPhone: String = "",
    val channel: String = "WHATSAPP", // WHATSAPP | SMS | VOICE_CONSENT | OWNER_ALERT
    val status: String = "SCHEDULED", // SCHEDULED | SHARED_MANUALLY | STOPPED_PAID | OPTED_OUT | FAILED
    val dueDate: String = "",
    val promiseNote: String = "",
    val followUpCount: Long = 0L,
    val messagePreview: String = "",
    val portalLink: String = "",
    val amountDue: Double = 0.0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AuditLog(
    @DocumentId val id: String = "",
    val userId: String = "",
    val action: String = "",
    val summary: String = "",
    val entityType: String = "",
    val entityId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

data class DashboardMetrics(
    val todaySales: Double = 0.0,
    val totalUdhari: Double = 0.0,
    val totalCollected: Double = 0.0,
    val totalRemaining: Double = 0.0,
    val todayPayments: Double = 0.0,
    val overdueCount: Int = 0,
    val overdueCustomers: List<Customer> = emptyList(),
    val dueTodayCustomers: List<Customer> = emptyList(),
    val pendingVerificationCount: Int = 0,
    val totalCustomers: Int = 0
)

data class AiChatMessage(
    val id: String,
    val isUser: Boolean,
    val text: String,
    val suggestedActionLabel: String? = null,
    val suggestedActionCustomerId: String? = null,
    val suggestedActionMessage: String? = null,
    val isError: Boolean = false
)
