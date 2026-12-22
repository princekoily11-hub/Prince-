package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.Customer
import com.example.data.DiaryTransaction
import com.example.data.ShopBill
import com.example.data.ShopSettings
import com.example.ui.components.SectionHeader
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.MarigoldSecondary
import com.example.ui.theme.SuccessGreen
import com.example.util.Formatters
import com.example.util.PdfGenerator

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportsScreen(
    settings: ShopSettings,
    customers: List<Customer>,
    transactions: List<DiaryTransaction>,
    bills: List<ShopBill>,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    var period by remember { mutableStateOf("DAILY") } // DAILY | WEEKLY | MONTHLY

    val fromDate = remember(period) {
        when (period) {
            "DAILY" -> Formatters.todayIso()
            "WEEKLY" -> Formatters.daysAgoIso(7)
            else -> Formatters.daysAgoIso(30)
        }
    }

    val periodLabel = when (period) {
        "DAILY" -> "आज की रिपोर्ट"
        "WEEKLY" -> "साप्ताहिक रिपोर्ट (7 दिन)"
        else -> "मासिक रिपोर्ट (30 दिन)"
    }

    val periodSales = remember(bills, transactions, fromDate) {
        bills.filter { it.billDate >= fromDate }.sumOf { it.grandTotal } +
            transactions.filter { it.txDate >= fromDate && it.type == "UDHARI" }.sumOf { it.totalAmount }
    }
    val periodCollected = remember(bills, transactions, fromDate) {
        transactions.filter { it.txDate >= fromDate && it.paymentStatus == "CONFIRMED" && it.type == "PAYMENT" }.sumOf { it.totalAmount } +
            bills.filter { it.billDate >= fromDate }.sumOf { it.paidAmount }
    }
    val totalOutstanding = customers.sumOf { it.balance }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("बिक्री और उधारी रिपोर्ट", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "वापस")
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
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = period == "DAILY", onClick = { period = "DAILY" }, label = { Text("दैनिक") })
                    FilterChip(selected = period == "WEEKLY", onClick = { period = "WEEKLY" }, label = { Text("साप्ताहिक") })
                    FilterChip(selected = period == "MONTHLY", onClick = { period = "MONTHLY" }, label = { Text("मासिक") })
                }
            }

            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(periodLabel, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Column {
                                Text("बिक्री", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(Formatters.formatRupees(periodSales), style = MaterialTheme.typography.titleLarge, color = EmeraldPrimary, fontWeight = FontWeight.Bold)
                            }
                            Column {
                                Text("वसूली", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(Formatters.formatRupees(periodCollected), style = MaterialTheme.typography.titleLarge, color = SuccessGreen, fontWeight = FontWeight.Bold)
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text("कुल बाकी", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(Formatters.formatRupees(totalOutstanding), style = MaterialTheme.typography.titleLarge, color = CrimsonError, fontWeight = FontWeight.Bold)
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))
                        val maxVal = maxOf(periodSales, periodCollected, totalOutstanding, 1.0)
                        Canvas(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(130.dp)
                        ) {
                            val barWidth = size.width / 6f
                            val heights = listOf(
                                (periodSales / maxVal).toFloat() * (size.height - 20f),
                                (periodCollected / maxVal).toFloat() * (size.height - 20f),
                                (totalOutstanding / maxVal).toFloat() * (size.height - 20f)
                            )
                            val colors = listOf(EmeraldPrimary, MarigoldSecondary, CrimsonError)
                            val xs = listOf(size.width * 0.16f, size.width * 0.45f, size.width * 0.74f)
                            heights.indices.forEach { i ->
                                val h = maxOf(heights[i], 8f)
                                drawRoundRect(
                                    color = colors[i],
                                    topLeft = Offset(xs[i] - barWidth / 2f, size.height - h),
                                    size = Size(barWidth, h),
                                    cornerRadius = CornerRadius(12f, 12f)
                                )
                            }
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
                            Text("बिक्री", style = MaterialTheme.typography.labelSmall, color = EmeraldPrimary)
                            Text("वसूली", style = MaterialTheme.typography.labelSmall, color = MarigoldSecondary)
                            Text("कुल बाकी", style = MaterialTheme.typography.labelSmall, color = CrimsonError)
                        }

                        Button(
                            onClick = {
                                val rows = customers.map { c ->
                                    "${c.name} | उधारी: ${Formatters.formatRupees(c.totalUdhari)} | जमा: ${Formatters.formatRupees(c.totalPaid)} | बाकी: ${Formatters.formatRupees(c.balance)}"
                                }
                                PdfGenerator.generateAndShareStatementPdf(
                                    context = context,
                                    settings = settings,
                                    title = periodLabel,
                                    subtitle = "अवधि: ${Formatters.formatDisplayDate(fromDate)} से ${Formatters.formatDisplayDate(Formatters.todayIso())}",
                                    summaryLines = listOf(
                                        "अवधि में बिक्री" to Formatters.formatRupees(periodSales),
                                        "अवधि में वसूली" to Formatters.formatRupees(periodCollected),
                                        "कुल बाकी उधार" to Formatters.formatRupees(totalOutstanding),
                                        "कुल ग्राहक" to customers.size.toString()
                                    ),
                                    rows = rows.ifEmpty { listOf("अभी कोई ग्राहक डेटा नहीं है।") }
                                )
                            },
                            modifier = Modifier.fillMaxWidth().testTag("download_report_pdf_button")
                        ) {
                            Icon(Icons.Filled.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("PDF रिपोर्ट डाउनलोड / प्रिंट करें")
                        }
                    }
                }
            }

            item { SectionHeader(title = "ग्राहक-वार बाकी खाता") }
            items(customers, key = { it.id }) { c ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(c.name, fontWeight = FontWeight.Bold)
                            Text("कुल उधारी: ${Formatters.formatRupees(c.totalUdhari)} • जमा: ${Formatters.formatRupees(c.totalPaid)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text(
                            Formatters.formatRupees(c.balance),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (c.balance > 0) CrimsonError else SuccessGreen
                        )
                    }
                }
            }
        }
    }
}
