package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.BillLineItem
import com.example.data.Customer
import com.example.data.ShopBill
import com.example.data.ShopSettings
import com.example.ui.components.EmptyDiaryState
import com.example.ui.components.StatusPill
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.CrimsonSoft
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.MarigoldDark
import com.example.ui.theme.MarigoldSoft
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.SuccessSoft
import com.example.util.Formatters
import com.example.util.PdfGenerator

private data class DraftLine(
    val id: Int,
    var name: String = "",
    var qty: String = "1",
    var price: String = ""
)

@Composable
fun BillingScreen(
    settings: ShopSettings,
    customers: List<Customer>,
    bills: List<ShopBill>,
    onCreateBill: (Customer, List<BillLineItem>, Double, Double, String, (ShopBill) -> Unit) -> Unit,
    onOpenCustomers: () -> Unit
) {
    val context = LocalContext.current
    var selectedTab by remember { mutableIntStateOf(0) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Text(
            text = "बिलिंग और PDF रसीद",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
        )
        TabRow(selectedTabIndex = selectedTab) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                text = { Text("नया बिल बनाएं") }
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                text = { Text("पुराने बिल (${bills.size})") }
            )
        }

        if (selectedTab == 0) {
            CreateBillTab(
                settings = settings,
                customers = customers,
                onOpenCustomers = onOpenCustomers,
                onCreateBill = { customer, items, discount, paid, due ->
                    onCreateBill(customer, items, discount, paid, due) { savedBill ->
                        PdfGenerator.generateAndShareBillPdf(context, settings, savedBill)
                        selectedTab = 1
                    }
                }
            )
        } else {
            BillsHistoryTab(settings = settings, bills = bills)
        }
    }
}

@Composable
private fun CreateBillTab(
    settings: ShopSettings,
    customers: List<Customer>,
    onOpenCustomers: () -> Unit,
    onCreateBill: (Customer, List<BillLineItem>, Double, Double, String) -> Unit
) {
    var selectedCustomer by remember(customers) { mutableStateOf(customers.firstOrNull()) }
    var customerMenuOpen by remember { mutableStateOf(false) }
    var nextLineId by remember { mutableIntStateOf(2) }
    val draftLines = remember { mutableStateListOf(DraftLine(1)) }
    var discountText by remember { mutableStateOf("0") }
    var paidText by remember { mutableStateOf("0") }
    var dueDate by remember { mutableStateOf(Formatters.daysAheadIso(7)) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val parsedItems = draftLines.map { line ->
        val q = line.qty.toDoubleOrNull() ?: 0.0
        val p = line.price.toDoubleOrNull() ?: 0.0
        BillLineItem(name = line.name.trim(), qty = q, price = p, amount = q * p)
    }
    val subtotal = parsedItems.sumOf { it.amount }
    val discount = (discountText.toDoubleOrNull() ?: 0.0).coerceIn(0.0, subtotal)
    val grandTotal = (subtotal - discount).coerceAtLeast(0.0)
    val paid = (paidText.toDoubleOrNull() ?: 0.0).coerceIn(0.0, grandTotal)
    val remaining = (grandTotal - paid).coerceAtLeast(0.0)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (customers.isEmpty()) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MarigoldSoft),
                    shape = MaterialTheme.shapes.medium
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("बिल बनाने के लिए पहले एक ग्राहक जोड़ें।", fontWeight = FontWeight.Bold, color = MarigoldDark)
                        Button(onClick = onOpenCustomers) { Text("ग्राहक जोड़ने जाएं") }
                    }
                }
            }
            return@LazyColumn
        }

        // Customer Selector
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text("ग्राहक चुनें", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedButton(
                        onClick = { customerMenuOpen = true },
                        modifier = Modifier.fillMaxWidth().testTag("bill_customer_selector")
                    ) {
                        Text(selectedCustomer?.let { "${it.name} (${it.phone.ifBlank { "बिना फोन" }})" } ?: "ग्राहक चुनें")
                    }
                    DropdownMenu(expanded = customerMenuOpen, onDismissRequest = { customerMenuOpen = false }) {
                        customers.forEach { c ->
                            DropdownMenuItem(
                                text = { Text("${c.name} — बाकी ${Formatters.formatRupees(c.balance)}") },
                                onClick = {
                                    selectedCustomer = c
                                    customerMenuOpen = false
                                }
                            )
                        }
                    }
                }
            }
        }

        // Line items
        items(draftLines, key = { it.id }) { line ->
            val idx = draftLines.indexOfFirst { it.id == line.id }
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("सामान #${idx + 1}", style = MaterialTheme.typography.labelLarge, color = EmeraldPrimary)
                        if (draftLines.size > 1) {
                            IconButton(onClick = { draftLines.removeAll { it.id == line.id } }) {
                                Icon(Icons.Filled.DeleteOutline, contentDescription = "हटाएं", tint = CrimsonError)
                            }
                        }
                    }
                    OutlinedTextField(
                        value = line.name,
                        onValueChange = { v -> if (idx >= 0) draftLines[idx] = line.copy(name = v) },
                        label = { Text("सामान का नाम (जैसे: आटा 10 किलो)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = line.qty,
                            onValueChange = { v -> if (idx >= 0) draftLines[idx] = line.copy(qty = v) },
                            label = { Text("मात्रा") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = line.price,
                            onValueChange = { v -> if (idx >= 0) draftLines[idx] = line.copy(price = v) },
                            label = { Text("दर (₹)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    val rowAmt = (line.qty.toDoubleOrNull() ?: 0.0) * (line.price.toDoubleOrNull() ?: 0.0)
                    Text(
                        text = "रकम: ${Formatters.formatRupees(rowAmt)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.align(Alignment.End)
                    )
                }
            }
        }

        item {
            OutlinedButton(
                onClick = {
                    if (draftLines.size < 25) {
                        draftLines.add(DraftLine(nextLineId++))
                    }
                },
                modifier = Modifier.fillMaxWidth().testTag("add_bill_item_button")
            ) {
                Icon(Icons.Filled.Add, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text("एक और सामान जोड़ें")
            }
        }

        // Totals & Payment
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = discountText,
                            onValueChange = { discountText = it },
                            label = { Text("छूट (₹)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = paidText,
                            onValueChange = { paidText = it },
                            label = { Text("अभी जमा (₹)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (remaining > 0.0) {
                        OutlinedTextField(
                            value = dueDate,
                            onValueChange = { dueDate = it },
                            label = { Text("बाकी रकम देने की तारीख (YYYY-MM-DD)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("उप-कुल:")
                        Text(Formatters.formatRupees(subtotal), fontWeight = FontWeight.SemiBold)
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("कुल बिल:", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(Formatters.formatRupees(grandTotal), style = MaterialTheme.typography.titleLarge, color = EmeraldPrimary, fontWeight = FontWeight.Bold)
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("बाकी उधार:")
                        Text(
                            Formatters.formatRupees(remaining),
                            color = if (remaining > 0) CrimsonError else SuccessGreen,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    if (errorMsg != null) {
                        Text(errorMsg!!, color = CrimsonError, style = MaterialTheme.typography.bodySmall)
                    }
                    Button(
                        onClick = {
                            val cust = selectedCustomer
                            val validItems = parsedItems.filter { it.name.isNotBlank() && it.qty > 0.0 }
                            when {
                                cust == null -> errorMsg = "कृपया ग्राहक चुनें"
                                validItems.isEmpty() -> errorMsg = "कम से कम एक सामान का नाम और कीमत लिखें"
                                else -> {
                                    errorMsg = null
                                    onCreateBill(cust, validItems, discount, paid, dueDate)
                                }
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("save_bill_pdf_button")
                    ) {
                        Icon(Icons.Filled.ReceiptLong, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("बिल सेव करें और PDF बनाएं")
                    }
                }
            }
        }
        item { Spacer(modifier = Modifier.height(72.dp)) }
    }
}

@Composable
private fun BillsHistoryTab(
    settings: ShopSettings,
    bills: List<ShopBill>
) {
    val context = LocalContext.current
    if (bills.isEmpty()) {
        EmptyDiaryState(
            title = "अभी कोई बिल नहीं बना है",
            subtitle = "'नया बिल बनाएं' टैब से ग्राहक के लिए प्रोफेशनल PDF बिल तैयार करें।"
        )
    } else {
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(bills, key = { it.id }) { bill ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "#${bill.billNumber} • ${bill.customerName}",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = Formatters.formatDisplayDate(bill.billDate),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            StatusPill(
                                text = when (bill.paymentStatus) {
                                    "PAID" -> "पूरा जमा"
                                    "PARTIAL" -> "आंशिक"
                                    else -> "बाकी"
                                },
                                bgColor = when (bill.paymentStatus) {
                                    "PAID" -> SuccessSoft
                                    "PARTIAL" -> MarigoldSoft
                                    else -> CrimsonSoft
                                },
                                textColor = when (bill.paymentStatus) {
                                    "PAID" -> SuccessGreen
                                    "PARTIAL" -> MarigoldDark
                                    else -> CrimsonError
                                }
                            )
                        }
                        Text(bill.itemsSummary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("कुल: ${Formatters.formatRupees(bill.grandTotal)}", fontWeight = FontWeight.Bold)
                            Text(
                                "बाकी: ${Formatters.formatRupees(bill.remainingAmount)}",
                                color = if (bill.remainingAmount > 0) CrimsonError else SuccessGreen,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { PdfGenerator.generateAndShareBillPdf(context, settings, bill) },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Filled.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("PDF / शेयर")
                            }
                            OutlinedButton(
                                onClick = {
                                    val msg = "नमस्ते ${bill.customerName} जी,\n${settings.shopName} से आपका बिल #${bill.billNumber}\nसामान: ${bill.itemsSummary}\nकुल: ${Formatters.formatRupees(bill.grandTotal)}\nजमा: ${Formatters.formatRupees(bill.paidAmount)}\nबाकी: ${Formatters.formatRupees(bill.remainingAmount)}"
                                    Formatters.shareOnWhatsApp(context, bill.customerPhone, msg)
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("WhatsApp")
                            }
                        }
                    }
                }
            }
            item { Spacer(modifier = Modifier.height(72.dp)) }
        }
    }
}
