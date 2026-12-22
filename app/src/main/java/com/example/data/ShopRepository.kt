package com.example.data

import com.example.util.Formatters
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import org.json.JSONArray
import org.json.JSONObject

class ShopRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("कृपया पहले Google खाते से लॉगिन करें।")

    private fun userDoc(uid: String) = db.collection("users").document(uid)

    private fun <T> Flow<T>.logAndRethrow(uid: String, op: OperationType, path: String): Flow<T> =
        catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val toLog = firestoreError ?: (error as? Exception)
            if (toLog != null && auth.currentUser?.uid == uid) {
                handleFirestoreError(toLog, op, path)
            }
            throw error
        }

    fun observeSettings(userId: String): Flow<ShopSettings> = flow {
        val path = "users/$userId/profile/shop"
        emitAll(
            userDoc(userId).collection("profile").document("shop")
                .snapshots()
                .map { snap ->
                    snap.toObject(ShopSettings::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        ?: ShopSettings(userId = userId)
                }
                .logAndRethrow(userId, OperationType.GET, path)
        )
    }

    fun observeCustomers(userId: String): Flow<List<Customer>> = flow {
        val path = "users/$userId/customers"
        emitAll(
            userDoc(userId).collection("customers")
                .snapshots()
                .map { snap ->
                    snap.toObjects(Customer::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.balance }
                }
                .logAndRethrow(userId, OperationType.LIST, path)
        )
    }

    fun observeTransactions(userId: String): Flow<List<DiaryTransaction>> = flow {
        val path = "users/$userId/transactions"
        emitAll(
            userDoc(userId).collection("transactions")
                .snapshots()
                .map { snap ->
                    snap.toObjects(DiaryTransaction::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .logAndRethrow(userId, OperationType.LIST, path)
        )
    }

    fun observeBills(userId: String): Flow<List<ShopBill>> = flow {
        val path = "users/$userId/bills"
        emitAll(
            userDoc(userId).collection("bills")
                .snapshots()
                .map { snap ->
                    snap.toObjects(ShopBill::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .logAndRethrow(userId, OperationType.LIST, path)
        )
    }

    fun observeReminders(userId: String): Flow<List<ReminderLog>> = flow {
        val path = "users/$userId/reminders"
        emitAll(
            userDoc(userId).collection("reminders")
                .snapshots()
                .map { snap ->
                    snap.toObjects(ReminderLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .logAndRethrow(userId, OperationType.LIST, path)
        )
    }

    fun observeAuditLogs(userId: String): Flow<List<AuditLog>> = flow {
        val path = "users/$userId/audit_logs"
        emitAll(
            userDoc(userId).collection("audit_logs")
                .snapshots()
                .map { snap ->
                    snap.toObjects(AuditLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .logAndRethrow(userId, OperationType.LIST, path)
        )
    }

    private fun auditPayload(uid: String, action: String, summary: String, entityType: String, entityId: String): Map<String, Any> =
        mapOf(
            "userId" to uid,
            "action" to action.take(100),
            "summary" to summary.take(500),
            "entityType" to entityType.take(50),
            "entityId" to entityId.take(128),
            "createdAt" to FieldValue.serverTimestamp()
        )

    suspend fun saveShopSettings(
        shopName: String,
        ownerName: String,
        phone: String,
        address: String,
        upiId: String,
        qrImageLocalPath: String,
        customerPortalBaseUrl: String,
        autoReminderEnabled: Boolean,
        maxFollowUps: Long
    ): Result<Unit> {
        var path = "users/unknown/profile/shop"
        return try {
            val uid = requireUserId()
            val cleanShop = shopName.trim().take(100).ifBlank { "मिंटू पाठक जनरल शॉप" }
            val cleanOwner = ownerName.trim().take(100).ifBlank { "मिंटू पाठक" }
            val ref = userDoc(uid).collection("profile").document("shop")
            path = ref.path
            val existing = ref.get().await()
            val cleanMax = maxFollowUps.coerceIn(1L, 3L)
            if (existing.exists()) {
                ref.update(
                    mapOf(
                        "shopName" to cleanShop,
                        "ownerName" to cleanOwner,
                        "phone" to phone.trim().take(20),
                        "address" to address.trim().take(250),
                        "upiId" to upiId.trim().take(100),
                        "qrImageLocalPath" to qrImageLocalPath.trim().take(300),
                        "customerPortalBaseUrl" to customerPortalBaseUrl.trim().take(300),
                        "autoReminderEnabled" to autoReminderEnabled,
                        "maxFollowUps" to cleanMax,
                        "language" to "hi",
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                ref.set(
                    mapOf(
                        "userId" to uid,
                        "shopName" to cleanShop,
                        "ownerName" to cleanOwner,
                        "phone" to phone.trim().take(20),
                        "address" to address.trim().take(250),
                        "upiId" to upiId.trim().take(100),
                        "qrImageLocalPath" to qrImageLocalPath.trim().take(300),
                        "customerPortalBaseUrl" to customerPortalBaseUrl.trim().take(300),
                        "autoReminderEnabled" to autoReminderEnabled,
                        "maxFollowUps" to cleanMax,
                        "language" to "hi",
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            userDoc(uid).collection("audit_logs").document()
                .set(auditPayload(uid, "SETTINGS_UPDATED", "दुकान सेटिंग्स अपडेट की गईं: $cleanShop", "SETTINGS", "shop"))
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun addCustomer(
        name: String,
        phone: String,
        address: String,
        notes: String,
        reminderOptIn: Boolean
    ): Result<String> {
        var path = "users/unknown/customers"
        return try {
            val uid = requireUserId()
            val cleanName = name.trim().take(100)
            require(cleanName.isNotEmpty()) { "कृपया ग्राहक का नाम लिखें।" }

            val custRef = userDoc(uid).collection("customers").document()
            val auditRef = userDoc(uid).collection("audit_logs").document()
            path = custRef.path
            val token = Formatters.generatePortalToken()

            val batch = db.batch()
            batch.set(
                custRef,
                mapOf(
                    "userId" to uid,
                    "name" to cleanName,
                    "phone" to phone.trim().take(20),
                    "address" to address.trim().take(250),
                    "totalUdhari" to 0.0,
                    "totalPaid" to 0.0,
                    "balance" to 0.0,
                    "nextDueDate" to "",
                    "lastPromise" to "",
                    "portalToken" to token,
                    "portalTokenExpiresAt" to Formatters.expiryIso(30),
                    "reminderOptIn" to reminderOptIn,
                    "remindersStopped" to false,
                    "notes" to notes.trim().take(500),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                auditRef,
                auditPayload(uid, "CUSTOMER_ADDED", "नया ग्राहक जोड़ा गया: $cleanName", "CUSTOMER", custRef.id)
            )
            batch.commit().await()
            Result.success(custRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateCustomer(
        customerId: String,
        name: String,
        phone: String,
        address: String,
        notes: String,
        reminderOptIn: Boolean,
        remindersStopped: Boolean
    ): Result<Unit> {
        var path = "users/unknown/customers/$customerId"
        return try {
            val uid = requireUserId()
            val cleanName = name.trim().take(100)
            require(customerId.isNotBlank() && cleanName.isNotEmpty()) { "ग्राहक का नाम ज़रूरी है।" }
            val ref = userDoc(uid).collection("customers").document(customerId)
            path = ref.path
            val auditRef = userDoc(uid).collection("audit_logs").document()
            val batch = db.batch()
            batch.update(
                ref,
                mapOf(
                    "name" to cleanName,
                    "phone" to phone.trim().take(20),
                    "address" to address.trim().take(250),
                    "notes" to notes.trim().take(500),
                    "reminderOptIn" to reminderOptIn,
                    "remindersStopped" to remindersStopped,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                auditRef,
                auditPayload(uid, "CUSTOMER_UPDATED", "ग्राहक विवरण बदला गया: $cleanName", "CUSTOMER", customerId)
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun rotatePortalToken(customerId: String, customerName: String): Result<String> {
        var path = "users/unknown/customers/$customerId"
        return try {
            val uid = requireUserId()
            val newToken = Formatters.generatePortalToken()
            val ref = userDoc(uid).collection("customers").document(customerId)
            path = ref.path
            val auditRef = userDoc(uid).collection("audit_logs").document()
            val batch = db.batch()
            batch.update(
                ref,
                mapOf(
                    "portalToken" to newToken,
                    "portalTokenExpiresAt" to Formatters.expiryIso(30),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                auditRef,
                auditPayload(uid, "PORTAL_TOKEN_ROTATED", "निजी लिंक नया किया गया: $customerName", "CUSTOMER", customerId)
            )
            batch.commit().await()
            Result.success(newToken)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun addUdhariEntry(
        customer: Customer,
        itemName: String,
        quantity: Double,
        unitPrice: Double,
        dueDate: String,
        promiseNote: String,
        txDate: String = Formatters.todayIso()
    ): Result<Unit> {
        var path = "users/unknown/transactions"
        return try {
            val uid = requireUserId()
            val cleanItem = itemName.trim().take(200)
            require(cleanItem.isNotEmpty()) { "सामान का नाम लिखें।" }
            require(quantity > 0.0 && unitPrice >= 0.0) { "सही मात्रा और कीमत लिखें।" }

            val total = quantity * unitPrice
            val newUdhari = customer.totalUdhari + total
            val newBalance = (customer.balance + total).coerceAtLeast(0.0)
            val effectiveDue = dueDate.trim().ifBlank { customer.nextDueDate }

            val txRef = userDoc(uid).collection("transactions").document()
            val custRef = userDoc(uid).collection("customers").document(customer.id)
            val auditRef = userDoc(uid).collection("audit_logs").document()
            path = txRef.path

            val batch = db.batch()
            batch.set(
                txRef,
                mapOf(
                    "userId" to uid,
                    "customerId" to customer.id,
                    "customerName" to customer.name.take(100),
                    "type" to "UDHARI",
                    "itemName" to cleanItem,
                    "quantity" to quantity,
                    "unitPrice" to unitPrice,
                    "totalAmount" to total,
                    "paidAmount" to 0.0,
                    "balanceImpact" to total,
                    "dueDate" to effectiveDue.take(20),
                    "promiseNote" to promiseNote.trim().take(200),
                    "paymentRef" to "",
                    "paymentStatus" to "DUE",
                    "txDate" to txDate.take(20),
                    "billId" to "",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                custRef,
                mapOf(
                    "totalUdhari" to newUdhari,
                    "balance" to newBalance,
                    "nextDueDate" to effectiveDue.take(20),
                    "lastPromise" to promiseNote.trim().ifBlank { customer.lastPromise }.take(200),
                    "remindersStopped" to false,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                auditRef,
                auditPayload(
                    uid,
                    "UDHARI_ADDED",
                    "${customer.name}: $cleanItem (${Formatters.formatRupees(total)}) उधारी लिखा गया",
                    "TRANSACTION",
                    txRef.id
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun recordPayment(
        customer: Customer,
        amount: Double,
        paymentRef: String,
        confirmedByOwner: Boolean,
        note: String,
        txDate: String = Formatters.todayIso()
    ): Result<Unit> {
        var path = "users/unknown/transactions"
        return try {
            val uid = requireUserId()
            require(amount > 0.0) { "भुगतान रकम शून्य से ज़्यादा होनी चाहिए।" }

            val status = if (confirmedByOwner) "CONFIRMED" else "PENDING_VERIFICATION"
            val txRef = userDoc(uid).collection("transactions").document()
            val custRef = userDoc(uid).collection("customers").document(customer.id)
            val auditRef = userDoc(uid).collection("audit_logs").document()
            path = txRef.path

            val batch = db.batch()
            batch.set(
                txRef,
                mapOf(
                    "userId" to uid,
                    "customerId" to customer.id,
                    "customerName" to customer.name.take(100),
                    "type" to "PAYMENT",
                    "itemName" to note.trim().ifBlank { if (confirmedByOwner) "भुगतान जमा" else "UPI भुगतान (जांच बाकी)" }.take(200),
                    "quantity" to 1.0,
                    "unitPrice" to amount,
                    "totalAmount" to amount,
                    "paidAmount" to amount,
                    "balanceImpact" to if (confirmedByOwner) -amount else 0.0,
                    "dueDate" to "",
                    "promiseNote" to "",
                    "paymentRef" to paymentRef.trim().take(100),
                    "paymentStatus" to status,
                    "txDate" to txDate.take(20),
                    "billId" to "",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            if (confirmedByOwner) {
                val newPaid = customer.totalPaid + amount
                val newBalance = (customer.balance - amount).coerceAtLeast(0.0)
                batch.update(
                    custRef,
                    mapOf(
                        "totalPaid" to newPaid,
                        "balance" to newBalance,
                        "nextDueDate" to if (newBalance <= 0.0) "" else customer.nextDueDate,
                        "lastPromise" to if (newBalance <= 0.0) "" else customer.lastPromise,
                        "remindersStopped" to (newBalance <= 0.0),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.set(
                auditRef,
                auditPayload(
                    uid,
                    if (confirmedByOwner) "PAYMENT_CONFIRMED" else "PAYMENT_PENDING_REF",
                    "${customer.name}: ${Formatters.formatRupees(amount)} (${if (confirmedByOwner) "जमा पक्का" else "जांच बाकी"}) Ref: ${paymentRef.ifBlank { "-" }}",
                    "TRANSACTION",
                    txRef.id
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun confirmPendingPayment(tx: DiaryTransaction, customer: Customer): Result<Unit> {
        var path = "users/unknown/transactions/${tx.id}"
        return try {
            val uid = requireUserId()
            require(tx.paymentStatus == "PENDING_VERIFICATION") { "यह भुगतान पहले ही जांच हो चुका है।" }

            val txRef = userDoc(uid).collection("transactions").document(tx.id)
            val custRef = userDoc(uid).collection("customers").document(customer.id)
            val auditRef = userDoc(uid).collection("audit_logs").document()
            path = txRef.path

            val newPaid = customer.totalPaid + tx.totalAmount
            val newBalance = (customer.balance - tx.totalAmount).coerceAtLeast(0.0)

            val batch = db.batch()
            batch.update(
                txRef,
                mapOf(
                    "paymentStatus" to "CONFIRMED",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                custRef,
                mapOf(
                    "totalPaid" to newPaid,
                    "balance" to newBalance,
                    "nextDueDate" to if (newBalance <= 0.0) "" else customer.nextDueDate,
                    "remindersStopped" to (newBalance <= 0.0),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                auditRef,
                auditPayload(
                    uid,
                    "PAYMENT_VERIFIED_BY_OWNER",
                    "${customer.name}: ${Formatters.formatRupees(tx.totalAmount)} मालिक द्वारा पक्का किया गया",
                    "TRANSACTION",
                    tx.id
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun createBill(
        customer: Customer,
        billNumber: String,
        items: List<BillLineItem>,
        discount: Double,
        paidAmount: Double,
        dueDate: String,
        billDate: String = Formatters.todayIso()
    ): Result<ShopBill> {
        var path = "users/unknown/bills"
        return try {
            val uid = requireUserId()
            val cleanItems = items.filter { it.name.isNotBlank() && it.qty > 0.0 }.take(25)
            require(cleanItems.isNotEmpty()) { "कम से कम एक सामान जोड़ें।" }

            val subtotal = cleanItems.sumOf { it.qty * it.price }
            val safeDiscount = discount.coerceIn(0.0, subtotal)
            val grandTotal = (subtotal - safeDiscount).coerceAtLeast(0.0)
            val safePaid = paidAmount.coerceIn(0.0, grandTotal)
            val remaining = (grandTotal - safePaid).coerceAtLeast(0.0)
            val paymentStatus = when {
                remaining <= 0.0 -> "PAID"
                safePaid > 0.0 -> "PARTIAL"
                else -> "UNPAID"
            }

            val itemsMaps: List<Map<String, Any>> = cleanItems.map {
                mapOf(
                    "name" to it.name.trim().take(80),
                    "qty" to it.qty,
                    "price" to it.price,
                    "amount" to (it.qty * it.price)
                )
            }
            val summary = cleanItems.joinToString(", ") { "${it.name.trim()} (${Formatters.formatQty(it.qty)})" }.take(1000)

            val billRef = userDoc(uid).collection("bills").document()
            val txRef = userDoc(uid).collection("transactions").document()
            val custRef = userDoc(uid).collection("customers").document(customer.id)
            val auditRef = userDoc(uid).collection("audit_logs").document()
            path = billRef.path

            val newUdhari = customer.totalUdhari + grandTotal
            val newPaid = customer.totalPaid + safePaid
            val newBalance = (customer.balance + remaining).coerceAtLeast(0.0)
            val effectiveDue = if (remaining > 0.0) dueDate.trim().ifBlank { customer.nextDueDate } else ""

            val batch = db.batch()
            batch.set(
                billRef,
                mapOf(
                    "userId" to uid,
                    "billNumber" to billNumber.take(40),
                    "customerId" to customer.id,
                    "customerName" to customer.name.take(100),
                    "customerPhone" to customer.phone.take(20),
                    "itemsSummary" to summary,
                    "lineItems" to itemsMaps,
                    "subtotal" to subtotal,
                    "discount" to safeDiscount,
                    "grandTotal" to grandTotal,
                    "paidAmount" to safePaid,
                    "remainingAmount" to remaining,
                    "dueDate" to dueDate.trim().take(20),
                    "billDate" to billDate.take(20),
                    "paymentStatus" to paymentStatus,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                txRef,
                mapOf(
                    "userId" to uid,
                    "customerId" to customer.id,
                    "customerName" to customer.name.take(100),
                    "type" to "BILL",
                    "itemName" to "बिल #$billNumber: ${summary.take(160)}".take(200),
                    "quantity" to cleanItems.size.toDouble(),
                    "unitPrice" to grandTotal,
                    "totalAmount" to grandTotal,
                    "paidAmount" to safePaid,
                    "balanceImpact" to remaining,
                    "dueDate" to effectiveDue.take(20),
                    "promiseNote" to "",
                    "paymentRef" to "",
                    "paymentStatus" to if (remaining <= 0.0) "CONFIRMED" else "DUE",
                    "txDate" to billDate.take(20),
                    "billId" to billRef.id,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                custRef,
                mapOf(
                    "totalUdhari" to newUdhari,
                    "totalPaid" to newPaid,
                    "balance" to newBalance,
                    "nextDueDate" to effectiveDue.take(20),
                    "remindersStopped" to (newBalance <= 0.0),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                auditRef,
                auditPayload(
                    uid,
                    "BILL_CREATED",
                    "बिल #$billNumber (${customer.name}): कुल ${Formatters.formatRupees(grandTotal)}, जमा ${Formatters.formatRupees(safePaid)}",
                    "BILL",
                    billRef.id
                )
            )
            batch.commit().await()

            Result.success(
                ShopBill(
                    id = billRef.id,
                    userId = uid,
                    billNumber = billNumber,
                    customerId = customer.id,
                    customerName = customer.name,
                    customerPhone = customer.phone,
                    itemsSummary = summary,
                    lineItems = itemsMaps,
                    subtotal = subtotal,
                    discount = safeDiscount,
                    grandTotal = grandTotal,
                    paidAmount = safePaid,
                    remainingAmount = remaining,
                    dueDate = dueDate,
                    billDate = billDate,
                    paymentStatus = paymentStatus
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun logReminder(
        customer: Customer,
        channel: String,
        status: String,
        followUpCount: Long,
        messagePreview: String,
        portalLink: String
    ): Result<Unit> {
        var path = "users/unknown/reminders"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("reminders").document()
            val auditRef = userDoc(uid).collection("audit_logs").document()
            path = ref.path
            val batch = db.batch()
            batch.set(
                ref,
                mapOf(
                    "userId" to uid,
                    "customerId" to customer.id,
                    "customerName" to customer.name.take(100),
                    "customerPhone" to customer.phone.take(20),
                    "channel" to channel,
                    "status" to status,
                    "dueDate" to customer.nextDueDate.take(20),
                    "promiseNote" to customer.lastPromise.take(200),
                    "followUpCount" to followUpCount.coerceIn(0L, 3L),
                    "messagePreview" to messagePreview.take(1000),
                    "portalLink" to portalLink.take(500),
                    "amountDue" to customer.balance.coerceAtLeast(0.0),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                auditRef,
                auditPayload(
                    uid,
                    "REMINDER_LOGGED",
                    "${customer.name} को रिमाइंडर ($channel - $status)",
                    "REMINDER",
                    ref.id
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    fun buildBackupJson(
        settings: ShopSettings,
        customers: List<Customer>,
        transactions: List<DiaryTransaction>,
        bills: List<ShopBill>,
        reminders: List<ReminderLog>
    ): String {
        val root = JSONObject()
        root.put("exportedAt", Formatters.expiryIso(0))
        root.put("shopName", settings.shopName)
        root.put("ownerName", settings.ownerName)
        root.put("phone", settings.phone)
        root.put("address", settings.address)
        root.put("upiId", settings.upiId)

        val custArray = JSONArray()
        customers.forEach { c ->
            custArray.put(JSONObject().apply {
                put("id", c.id)
                put("name", c.name)
                put("phone", c.phone)
                put("address", c.address)
                put("totalUdhari", c.totalUdhari)
                put("totalPaid", c.totalPaid)
                put("balance", c.balance)
                put("nextDueDate", c.nextDueDate)
                put("lastPromise", c.lastPromise)
                put("reminderOptIn", c.reminderOptIn)
            })
        }
        root.put("customers", custArray)

        val txArray = JSONArray()
        transactions.forEach { t ->
            txArray.put(JSONObject().apply {
                put("id", t.id)
                put("customerId", t.customerId)
                put("customerName", t.customerName)
                put("type", t.type)
                put("itemName", t.itemName)
                put("quantity", t.quantity)
                put("unitPrice", t.unitPrice)
                put("totalAmount", t.totalAmount)
                put("paidAmount", t.paidAmount)
                put("paymentStatus", t.paymentStatus)
                put("paymentRef", t.paymentRef)
                put("txDate", t.txDate)
            })
        }
        root.put("transactions", txArray)

        val billArray = JSONArray()
        bills.forEach { b ->
            billArray.put(JSONObject().apply {
                put("id", b.id)
                put("billNumber", b.billNumber)
                put("customerName", b.customerName)
                put("grandTotal", b.grandTotal)
                put("paidAmount", b.paidAmount)
                put("remainingAmount", b.remainingAmount)
                put("billDate", b.billDate)
                put("itemsSummary", b.itemsSummary)
            })
        }
        root.put("bills", billArray)
        root.put("reminderCount", reminders.size)
        return root.toString(2)
    }
}
