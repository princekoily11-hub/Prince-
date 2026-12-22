package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AddCard
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.Customer
import com.example.data.DiaryTransaction
import com.example.data.ShopSettings
import com.example.ui.components.EmptyDiaryState
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.CrimsonSoft
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.EmeraldSoft
import com.example.ui.theme.MarigoldDark
import com.example.ui.theme.MarigoldSecondary
import com.example.ui.theme.MarigoldSoft
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.SuccessSoft
import com.example.util.Formatters
import com.example.util.PdfGenerator

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomerDiaryScreen(
    customer: Customer,
    settings: ShopSettings,
    transactions: List<DiaryTransaction>,
    onBack: () -> Unit,
    onAddUdhari: (itemName: String, qty: Double, price: Double, dueDate: String, promise: String) -> Unit,
    onRecordPayment: (amount: Double, ref: String, confirmed: Boolean, note: String) -> Unit,
    onConfirmPendingPayment: (DiaryTransaction) -> Unit,
    onRotateToken: () -> Unit,
    onLogReminder: (channel: String, message: String, portalLink: String) -> Unit
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    var showUdhariDialog by remember { mutableStateOf(false) }
    var showPaymentDialog by remember { mutableStateOf(false) }

    val portalLink = remember(settings.customerPortalBaseUrl, customer.portalToken) {
        Formatters.buildPortalLink(settings.customerPortalBaseUrl, customer.portalToken)
    }

    val customerTxs = remember(transactions, customer.id) {
        transactions.filter { it.customerId == customer.id }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(customer.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text(
                            text = customer.phone.ifBlank { "मोबाइल नंबर नहीं" },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("diary_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "वापस")
                    }
                },
                actions = {
                    IconButton(
                        onClick = { PdfGenerator.generateCustomerStatement(context, settings, customer, customerTxs) },
                        modifier = Modifier.testTag("diary_pdf_button")
                    ) {
                        Icon(Icons.Filled.PictureAsPdf, contentDescription = "PDF स्टेटमेंट", tint = EmeraldPrimary)
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .background(MaterialTheme.colorScheme.background),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Balance Summary Card
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    shape = MaterialTheme.shapes.large
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("वर्तमान बाकी उधार", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            text = Formatters.formatRupees(customer.balance),
                            style = MaterialTheme.typography.displaySmall,
                            color = if (customer.balance > 0) CrimsonError else SuccessGreen
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Column {
                                Text("कुल उधारी", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(Formatters.formatRupees(customer.totalUdhari), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            }
                            Column {
                                Text("कुल जमा", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(Formatters.formatRupees(customer.totalPaid), style = MaterialTheme.typography.titleMedium, color = SuccessGreen, fontWeight = FontWeight.Bold)
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text("भुगतान तारीख", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(Formatters.formatDisplayDate(customer.nextDueDate), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            }
                        }
                        if (customer.lastPromise.isNotBlank()) {
                            Spacer(modifier = Modifier.height(8.dp))
                            StatusPill(
                                text = "वादा: \"${customer.lastPromise}\"",
                                bgColor = MarigoldSoft,
                                textColor = MarigoldDark
                            )
                        }
                    }
                }
            }

            // Primary Udhari & Payment Actions
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = { showUdhariDialog = true },
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("add_udhari_button"),
                        colors = ButtonDefaults.buttonColors(containerColor = MarigoldSecondary)
                    ) {
                        Icon(Icons.Filled.AddCard, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("उधारी लिखें")
                    }
                    Button(
                        onClick = { showPaymentDialog = true },
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("record_payment_button"),
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary)
                    ) {
                        Icon(Icons.Filled.Payments, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("पैसे जमा")
                    }
                }
            }

            // Private Customer Portal Link Card
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = EmeraldSoft.copy(alpha = 0.55f)),
                    border = BorderStroke(1.dp, EmeraldPrimary.copy(alpha = 0.25f)),
                    shape = MaterialTheme.shapes.medium
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.Link, contentDescription = null, tint = EmeraldPrimary, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("ग्राहक का निजी वेब लिंक", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            }
                            IconButton(onClick = onRotateToken) {
                                Icon(Icons.Filled.Refresh, contentDescription = "लिंक नया करें", tint = EmeraldPrimary, modifier = Modifier.size(18.dp))
                            }
                        }
                        Text(
                            text = portalLink,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "ग्राहक बिना ऐप डाउनलोड किए सिर्फ अपना बिल, बाकी उधार और UPI QR देख सकता है।",
                            style = MaterialTheme.typography.bodySmall,
                            color = EmeraldPrimary
                        )
                        val reminderMsg = Formatters.buildReminderHindiMessage(
                            shopName = settings.shopName,
                            customerName = customer.name,
                            balance = customer.balance,
                            dueDate = customer.nextDueDate,
                            promiseNote = customer.lastPromise,
                            portalLink = portalLink,
                            upiId = settings.upiId
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { Formatters.copyToClipboard(context, "निजी लिंक", portalLink) },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("कॉपी")
                            }
                            OutlinedButton(
                                onClick = {
                                    Formatters.shareOnWhatsApp(context, customer.phone, reminderMsg)
                                    onLogReminder("WHATSAPP", reminderMsg, portalLink)
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("WhatsApp")
                            }
                            OutlinedButton(
                                onClick = {
                                    Formatters.sendSmsManual(context, customer.phone, reminderMsg)
                                    onLogReminder("SMS", reminderMsg, portalLink)
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Filled.Sms, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("SMS")
                            }
                        }
                    }
                }
            }

            // Transaction History (Never silently deleted)
            item {
                SectionHeader(title = "पूरा लेन-देन इतिहास (${customerTxs.size})")
            }

            if (customerTxs.isEmpty()) {
                item {
                    EmptyDiaryState(
                        title = "डायरी में अभी कोई एंट्री नहीं है",
                        subtitle = "'उधारी लिखें' या 'पैसे जमा' दबाकर पहली एंट्री दर्ज करें।"
                    )
                }
            } else {
                items(customerTxs, key = { it.id }) { tx ->
                    val isPayment = tx.type == "PAYMENT"
                    val isPending = tx.paymentStatus == "PENDING_VERIFICATION"
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        shape = MaterialTheme.shapes.medium
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = tx.itemName,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "${Formatters.formatDisplayDate(tx.txDate)} • मात्रा: ${Formatters.formatQty(tx.quantity)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (tx.promiseNote.isNotBlank()) {
                                        Text("वादा: ${tx.promiseNote}", style = MaterialTheme.typography.bodySmall, color = MarigoldDark)
                                    }
                                    if (tx.paymentRef.isNotBlank()) {
                                        Text("UPI Ref / UTR: ${tx.paymentRef}", style = MaterialTheme.typography.bodySmall, color = EmeraldPrimary)
                                    }
                                    if (tx.dueDate.isNotBlank() && !isPayment) {
                                        Text("देय तारीख: ${Formatters.formatDisplayDate(tx.dueDate)}", style = MaterialTheme.typography.bodySmall, color = CrimsonError)
                                    }
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = "${if (isPayment) "+" else ""}${Formatters.formatRupees(tx.totalAmount)}",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = if (isPayment) SuccessGreen else CrimsonError,
                                        fontWeight = FontWeight.Bold
                                    )
                                    StatusPill(
                                        text = when (tx.paymentStatus) {
                                            "CONFIRMED" -> "पक्का जमा"
                                            "PENDING_VERIFICATION" -> "जांच बाकी"
                                            else -> "उधारी"
                                        },
                                        bgColor = when (tx.paymentStatus) {
                                            "CONFIRMED" -> SuccessSoft
                                            "PENDING_VERIFICATION" -> MarigoldSoft
                                            else -> CrimsonSoft
                                        },
                                        textColor = when (tx.paymentStatus) {
                                            "CONFIRMED" -> SuccessGreen
                                            "PENDING_VERIFICATION" -> MarigoldDark
                                            else -> CrimsonError
                                        }
                                    )
                                }
                            }
                            if (isPending) {
                                Spacer(modifier = Modifier.height(8.dp))
                                Button(
                                    onClick = { onConfirmPendingPayment(tx) },
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = ButtonDefaults.buttonColors(containerColor = SuccessGreen)
                                ) {
                                    Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("मैंने खाता जांच लिया — भुगतान पक्का करें")
                                }
                            }
                        }
                    }
                }
            }
            item { Spacer(modifier = Modifier.height(24.dp)) }
        }
    }

    if (showUdhariDialog) {
        AddUdhariDialog(
            onDismiss = { showUdhariDialog = false },
            onSave = { item, qty, price, due, promise ->
                onAddUdhari(item, qty, price, due, promise)
                showUdhariDialog = false
            }
        )
    }

    if (showPaymentDialog) {
        RecordPaymentDialog(
            defaultAmount = if (customer.balance > 0) customer.balance else 0.0,
            onDismiss = { showPaymentDialog = false },
            onSave = { amount, ref, confirmed, note ->
                onRecordPayment(amount, ref, confirmed, note)
                showPaymentDialog = false
            }
        )
    }
}

@Composable
private fun AddUdhariDialog(
    onDismiss: () -> Unit,
    onSave: (String, Double, Double, String, String) -> Unit
) {
    var item by remember { mutableStateOf("") }
    var qtyText by remember { mutableStateOf("1") }
    var priceText by remember { mutableStateOf("") }
    var dueDate by remember { mutableStateOf(Formatters.daysAheadIso(7)) }
    var promise by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("उधारी सामान लिखें") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = item,
                    onValueChange = { item = it; error = null },
                    label = { Text("सामान का नाम *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("udhari_item_input")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = qtyText,
                        onValueChange = { qtyText = it },
                        label = { Text("मात्रा") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = priceText,
                        onValueChange = { priceText = it },
                        label = { Text("कीमत (₹) *") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("udhari_price_input")
                    )
                }
                OutlinedTextField(
                    value = dueDate,
                    onValueChange = { dueDate = it },
                    label = { Text("भुगतान तारीख (YYYY-MM-DD)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = promise,
                    onValueChange = { promise = it },
                    label = { Text("ग्राहक का वादा (जैसे: कल दे दूँगा)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (error != null) {
                    Text(error!!, color = CrimsonError, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val qty = qtyText.toDoubleOrNull() ?: 0.0
                    val price = priceText.toDoubleOrNull() ?: -1.0
                    when {
                        item.isBlank() -> error = "सामान का नाम लिखें"
                        qty <= 0.0 || price < 0.0 -> error = "सही मात्रा और कीमत लिखें"
                        else -> onSave(item, qty, price, dueDate, promise)
                    }
                },
                modifier = Modifier.testTag("save_udhari_button")
            ) {
                Text("डायरी में लिखें")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("रद्द करें") } }
    )
}

@Composable
private fun RecordPaymentDialog(
    defaultAmount: Double,
    onDismiss: () -> Unit,
    onSave: (Double, String, Boolean, String) -> Unit
) {
    var amountText by remember { mutableStateOf(if (defaultAmount > 0) Formatters.formatQty(defaultAmount) else "") }
    var paymentRef by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var confirmed by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("भुगतान (पेमेंट) दर्ज करें") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it; error = null },
                    label = { Text("रकम (₹) *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("payment_amount_input")
                )
                OutlinedTextField(
                    value = paymentRef,
                    onValueChange = { paymentRef = it },
                    label = { Text("UPI Ref / UTR नंबर (वैकल्पिक)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("नोट (नकद / फोनपे / बैंक)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = confirmed, onCheckedChange = { confirmed = it })
                    Text(
                        text = if (confirmed) "पक्का जमा (पैसा मिल गया है)" else "जांच बाकी (केवल QR रेफरेंस मिला है)",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                if (error != null) {
                    Text(error!!, color = CrimsonError, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amt = amountText.toDoubleOrNull() ?: 0.0
                    if (amt <= 0.0) {
                        error = "सही रकम लिखें"
                    } else {
                        onSave(amt, paymentRef, confirmed, note)
                    }
                },
                modifier = Modifier.testTag("save_payment_button")
            ) {
                Text("दर्ज करें")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("रद्द करें") } }
    )
}
