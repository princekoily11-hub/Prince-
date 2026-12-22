package com.example.ui.screens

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.activity.compose.BackHandler
import com.example.data.Customer
import com.example.data.ReminderLog
import com.example.data.ShopSettings
import com.example.ui.components.EmptyDiaryState
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.CrimsonSoft
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.MarigoldDark
import com.example.ui.theme.MarigoldSoft
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.SuccessSoft
import com.example.util.Formatters

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RemindersScreen(
    settings: ShopSettings,
    customers: List<Customer>,
    reminders: List<ReminderLog>,
    onBack: () -> Unit,
    onLogReminder: (Customer, channel: String, status: String, followUpCount: Long, msg: String, link: String) -> Unit
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val dueCustomers = customers.filter { it.balance > 0.0 }
        .sortedBy { it.nextDueDate.ifBlank { "9999-12-31" } }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("स्मार्ट रिमाइंडर और संदेश", fontWeight = FontWeight.Bold) },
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
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f))
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text("विनम्र और नियम-आधारित रिमाइंडर", fontWeight = FontWeight.Bold, color = EmeraldPrimary)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            "• अधिकतम फ़ॉलो-अप सीमा: ${settings.maxFollowUps} बार\n• भुगतान पक्का होते ही रिमाइंडर स्वतः रुक जाते हैं\n• ग्राहक सहमति (Opt-in) के बिना कोई स्वचालित कॉल नहीं",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }

            item { SectionHeader(title = "बाकी भुगतान वाले ग्राहक (${dueCustomers.size})") }

            if (dueCustomers.isEmpty()) {
                item {
                    EmptyDiaryState(
                        title = "कोई बकाया रिमाइंडर बाकी नहीं!",
                        subtitle = "सभी ग्राहकों का खाता साफ है या अभी कोई उधारी दर्ज नहीं है।"
                    )
                }
            } else {
                items(dueCustomers, key = { it.id }) { cust ->
                    val pastCount = reminders.count { it.customerId == cust.id && it.status == "SHARED_MANUALLY" }.toLong()
                    val reachedLimit = pastCount >= settings.maxFollowUps
                    val isLate = Formatters.isOverdue(cust.nextDueDate, cust.balance)
                    val portalLink = Formatters.buildPortalLink(settings.customerPortalBaseUrl, cust.portalToken)
                    val msg = Formatters.buildReminderHindiMessage(
                        shopName = settings.shopName,
                        customerName = cust.name,
                        balance = cust.balance,
                        dueDate = cust.nextDueDate,
                        promiseNote = cust.lastPromise,
                        portalLink = portalLink,
                        upiId = settings.upiId
                    )

                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, if (isLate) CrimsonError.copy(alpha = 0.35f) else MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(cust.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Text(
                                        "तारीख: ${Formatters.formatDisplayDate(cust.nextDueDate)} • भेजे गए: $pastCount/${settings.maxFollowUps}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    Formatters.formatRupees(cust.balance),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isLate) CrimsonError else MarigoldDark
                                )
                            }
                            if (cust.remindersStopped || !cust.reminderOptIn) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Filled.Block, contentDescription = null, tint = MarigoldDark, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        if (cust.remindersStopped) "ग्राहक ने रिमाइंडर बंद (Opt-out) किया है"
                                        else "स्वचालित सहमति नहीं (केवल मैनुअल शेयर)",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MarigoldDark
                                    )
                                }
                            } else if (reachedLimit) {
                                StatusPill(
                                    text = "फ़ॉलो-अप सीमा पूरी ($pastCount/${settings.maxFollowUps})",
                                    bgColor = CrimsonSoft,
                                    textColor = CrimsonError
                                )
                            } else {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(
                                        onClick = {
                                            Formatters.shareOnWhatsApp(context, cust.phone, msg)
                                            onLogReminder(cust, "WHATSAPP", "SHARED_MANUALLY", pastCount + 1, msg, portalLink)
                                        },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("WhatsApp भेजें")
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            Formatters.sendSmsManual(context, cust.phone, msg)
                                            onLogReminder(cust, "SMS", "SHARED_MANUALLY", pastCount + 1, msg, portalLink)
                                        },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Filled.Sms, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("SMS भेजें")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item { SectionHeader(title = "संदेश इतिहास (${reminders.size})") }
            if (reminders.isEmpty()) {
                item {
                    Text("अभी तक कोई रिमाइंडर रिकॉर्ड नहीं है।", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            } else {
                items(reminders.take(20), key = { it.id }) { log ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Filled.CheckCircle,
                                contentDescription = null,
                                tint = EmeraldPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${log.customerName} (${log.channel})", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "रकम: ${Formatters.formatRupees(log.amountDue)} • फ़ॉलो-अप #${log.followUpCount}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            StatusPill(
                                text = when (log.status) {
                                    "SHARED_MANUALLY" -> "शेयर खुला"
                                    "STOPPED_PAID" -> "जमा/बंद"
                                    "OPTED_OUT" -> "बंद"
                                    else -> "निर्धारित"
                                },
                                bgColor = SuccessSoft,
                                textColor = SuccessGreen
                            )
                        }
                    }
                }
            }
        }
    }
}
