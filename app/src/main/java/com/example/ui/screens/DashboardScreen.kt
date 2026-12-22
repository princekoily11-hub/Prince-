package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AddCard
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CurrencyRupee
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.Customer
import com.example.data.DashboardMetrics
import com.example.data.DiaryTransaction
import com.example.data.ShopSettings
import com.example.ui.components.EmptyDiaryState
import com.example.ui.components.MetricCard
import com.example.ui.components.QuickActionTile
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.CrimsonSoft
import com.example.ui.theme.EmeraldDark
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.EmeraldSoft
import com.example.ui.theme.MarigoldDark
import com.example.ui.theme.MarigoldSecondary
import com.example.ui.theme.MarigoldSoft
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.SuccessSoft
import com.example.util.Formatters

@Composable
fun DashboardScreen(
    settings: ShopSettings,
    metrics: DashboardMetrics,
    recentTransactions: List<DiaryTransaction>,
    onOpenCustomers: () -> Unit,
    onOpenBilling: () -> Unit,
    onOpenAi: () -> Unit,
    onOpenReminders: () -> Unit,
    onOpenReports: () -> Unit,
    onOpenCustomerDiary: (Customer) -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Hero Shop Header Banner
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = Color.Transparent),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                colors = listOf(EmeraldPrimary, EmeraldDark)
                            )
                        )
                        .padding(18.dp)
                ) {
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = settings.shopName,
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "आज: ${Formatters.formatDisplayDate(Formatters.todayIso())} • ${metrics.totalCustomers} ग्राहक",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.85f)
                                )
                            }
                            Surface(
                                color = MarigoldSecondary,
                                shape = CircleShape
                            ) {
                                Text(
                                    text = "AI",
                                    color = Color.White,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(16.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Bottom
                        ) {
                            Column {
                                Text(
                                    text = "कुल बाकी उधार (लेना है)",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color.White.copy(alpha = 0.85f)
                                )
                                Text(
                                    text = Formatters.formatRupees(metrics.totalRemaining),
                                    style = MaterialTheme.typography.displaySmall,
                                    color = Color.White
                                )
                            }
                            if (metrics.overdueCount > 0) {
                                StatusPill(
                                    text = "${metrics.overdueCount} समय पार",
                                    bgColor = CrimsonSoft,
                                    textColor = CrimsonError
                                )
                            } else {
                                StatusPill(
                                    text = "सभी समय पर",
                                    bgColor = SuccessSoft,
                                    textColor = SuccessGreen
                                )
                            }
                        }
                    }
                }
            }
        }

        // Quick Actions Row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                QuickActionTile(
                    label = "नया बिल",
                    icon = Icons.Filled.ReceiptLong,
                    tint = EmeraldPrimary,
                    bgColor = EmeraldSoft,
                    testTag = "quick_new_bill",
                    onClick = onOpenBilling,
                    modifier = Modifier.weight(1f)
                )
                QuickActionTile(
                    label = "ग्राहक/उधारी",
                    icon = Icons.Filled.PersonAdd,
                    tint = MarigoldDark,
                    bgColor = MarigoldSoft,
                    testTag = "quick_customers",
                    onClick = onOpenCustomers,
                    modifier = Modifier.weight(1f)
                )
                QuickActionTile(
                    label = "AI सहायक",
                    icon = Icons.Filled.AutoAwesome,
                    tint = EmeraldDark,
                    bgColor = EmeraldSoft,
                    testTag = "quick_ai",
                    onClick = onOpenAi,
                    modifier = Modifier.weight(1f)
                )
                QuickActionTile(
                    label = "रिमाइंडर",
                    icon = Icons.Filled.NotificationsActive,
                    tint = CrimsonError,
                    bgColor = CrimsonSoft,
                    testTag = "quick_reminders",
                    onClick = onOpenReminders,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Pending UPI verification banner
        if (metrics.pendingVerificationCount > 0) {
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onOpenCustomers),
                    colors = CardDefaults.cardColors(containerColor = MarigoldSoft),
                    border = BorderStroke(1.dp, MarigoldSecondary.copy(alpha = 0.5f)),
                    shape = MaterialTheme.shapes.medium
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Filled.WarningAmber,
                            contentDescription = "जांच बाकी",
                            tint = MarigoldDark
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "${metrics.pendingVerificationCount} UPI भुगतान रेफरेंस आपकी पुष्टि का इंतज़ार कर रहे हैं।",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MarigoldDark,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        }

        // 2x2 Key Metrics Grid + Row
        item {
            SectionHeader(title = "आज का और कुल हिसाब", actionLabel = "रिपोर्ट देखें", onAction = onOpenReports)
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MetricCard(
                    label = "आज की बिक्री",
                    value = Formatters.formatRupees(metrics.todaySales),
                    icon = Icons.Filled.TrendingUp,
                    containerColor = EmeraldSoft,
                    contentColor = EmeraldPrimary,
                    modifier = Modifier.weight(1f),
                    onClick = onOpenReports
                )
                MetricCard(
                    label = "आज जमा पेमेंट",
                    value = Formatters.formatRupees(metrics.todayPayments),
                    icon = Icons.Filled.Payments,
                    containerColor = SuccessSoft,
                    contentColor = SuccessGreen,
                    modifier = Modifier.weight(1f),
                    onClick = onOpenReports
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MetricCard(
                    label = "कुल उधारी दी",
                    value = Formatters.formatRupees(metrics.totalUdhari),
                    icon = Icons.Filled.AddCard,
                    containerColor = MarigoldSoft,
                    contentColor = MarigoldDark,
                    modifier = Modifier.weight(1f),
                    onClick = onOpenCustomers
                )
                MetricCard(
                    label = "कुल वसूली",
                    value = Formatters.formatRupees(metrics.totalCollected),
                    icon = Icons.Filled.AccountBalanceWallet,
                    containerColor = EmeraldSoft,
                    contentColor = EmeraldDark,
                    modifier = Modifier.weight(1f),
                    onClick = onOpenReports
                )
            }
        }

        // Overdue / Due Today Customers
        if (metrics.overdueCustomers.isNotEmpty() || metrics.dueTodayCustomers.isNotEmpty()) {
            item {
                SectionHeader(
                    title = "भुगतान वादा और समय पार ग्राहक",
                    actionLabel = "रिमाइंडर भेजें",
                    onAction = onOpenReminders
                )
            }
            val alertList = (metrics.overdueCustomers + metrics.dueTodayCustomers).distinctBy { it.id }.take(5)
            items(alertList, key = { "alert_${it.id}" }) { cust ->
                val isLate = Formatters.isOverdue(cust.nextDueDate, cust.balance)
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenCustomerDiary(cust) },
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(
                        1.dp,
                        if (isLate) CrimsonError.copy(alpha = 0.35f) else MarigoldSecondary.copy(alpha = 0.45f)
                    ),
                    shape = MaterialTheme.shapes.medium
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = cust.name,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "तारीख: ${Formatters.formatDisplayDate(cust.nextDueDate)}" +
                                    if (cust.lastPromise.isNotBlank()) " • \"${cust.lastPromise}\"" else "",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = Formatters.formatRupees(cust.balance),
                                style = MaterialTheme.typography.titleMedium,
                                color = if (isLate) CrimsonError else MarigoldDark,
                                fontWeight = FontWeight.Bold
                            )
                            StatusPill(
                                text = if (isLate) "समय पार" else "आज देय",
                                bgColor = if (isLate) CrimsonSoft else MarigoldSoft,
                                textColor = if (isLate) CrimsonError else MarigoldDark
                            )
                        }
                    }
                }
            }
        }

        // Recent Transactions
        item {
            SectionHeader(title = "हाल के लेन-देन (बही-खाता)")
        }
        if (recentTransactions.isEmpty()) {
            item {
                EmptyDiaryState(
                    title = "आपका डिजिटल बही-खाता तैयार है!",
                    subtitle = "पहला ग्राहक जोड़कर उधारी, बिल और पेमेंट लिखना शुरू करें।"
                )
            }
        } else {
            items(recentTransactions.take(8), key = { it.id }) { tx ->
                val isPay = tx.type == "PAYMENT"
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    shape = MaterialTheme.shapes.medium
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(if (isPay) SuccessSoft else MarigoldSoft),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (isPay) Icons.Filled.Payments else Icons.Filled.CurrencyRupee,
                                contentDescription = tx.type,
                                tint = if (isPay) SuccessGreen else MarigoldDark,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = tx.customerName,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${tx.itemName} • ${Formatters.formatDisplayDate(tx.txDate)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "${if (isPay) "+" else ""}${Formatters.formatRupees(tx.totalAmount)}",
                                style = MaterialTheme.typography.titleSmall,
                                color = if (isPay) SuccessGreen else MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.Bold
                            )
                            val pillText = when (tx.paymentStatus) {
                                "CONFIRMED" -> "जमा पक्का"
                                "PENDING_VERIFICATION" -> "जांच बाकी"
                                else -> "उधारी"
                            }
                            StatusPill(
                                text = pillText,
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
                }
            }
        }
        item { Spacer(modifier = Modifier.height(80.dp)) }
    }
}
