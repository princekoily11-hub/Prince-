package com.example.ui.screens

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.AuditLog
import com.example.data.ShopSettings
import com.example.ui.components.SectionHeader
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.EmeraldPrimary
import com.example.util.Formatters
import java.io.File

@Composable
fun SettingsMoreScreen(
    settings: ShopSettings,
    userEmail: String,
    auditLogs: List<AuditLog>,
    onSaveSettings: (String, String, String, String, String, String, String, Boolean, Long) -> Unit,
    onBuildBackupJson: () -> String,
    onOpenReports: () -> Unit,
    onOpenReminders: () -> Unit,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    var shopName by remember(settings) { mutableStateOf(settings.shopName) }
    var ownerName by remember(settings) { mutableStateOf(settings.ownerName) }
    var phone by remember(settings) { mutableStateOf(settings.phone) }
    var address by remember(settings) { mutableStateOf(settings.address) }
    var upiId by remember(settings) { mutableStateOf(settings.upiId) }
    var qrPath by remember(settings) { mutableStateOf(settings.qrImageLocalPath) }
    var portalUrl by remember(settings) { mutableStateOf(settings.customerPortalBaseUrl) }
    var autoReminder by remember(settings) { mutableStateOf(settings.autoReminderEnabled) }
    var maxFollowUps by remember(settings) { mutableStateOf(settings.maxFollowUps.toFloat().coerceIn(1f, 3f)) }
    var showAudit by remember { mutableStateOf(false) }

    LaunchedEffect(settings.updatedAt) {
        if (settings.shopName.isNotBlank()) shopName = settings.shopName
    }

    // Zero-permission Android Photo Picker for genuine merchant UPI QR
    val qrPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            val savedPath = Formatters.copyUriToInternalQr(context, uri)
            if (savedPath != null) {
                qrPath = savedPath
                Toast.makeText(context, "UPI QR चुन लिया गया! नीचे 'सेटिंग्स सेव करें' दबाएं।", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(context, "QR इमेज सेव नहीं हो पाई", Toast.LENGTH_SHORT).show()
            }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("अधिक और सेटिंग्स", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text("लॉगिन खाता: $userEmail", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        // Quick nav cards for Reports & Reminders
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = onOpenReports,
                    modifier = Modifier.weight(1f).height(52.dp).testTag("open_reports_button")
                ) {
                    Icon(Icons.Filled.Assessment, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("रिपोर्ट")
                }
                OutlinedButton(
                    onClick = onOpenReminders,
                    modifier = Modifier.weight(1f).height(52.dp).testTag("open_reminders_button")
                ) {
                    Icon(Icons.Filled.NotificationsActive, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("रिमाइंडर")
                }
            }
        }

        // Shop Profile & Settings Card
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("दुकान का विवरण", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    OutlinedTextField(value = shopName, onValueChange = { shopName = it }, label = { Text("दुकान का नाम") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = ownerName, onValueChange = { ownerName = it }, label = { Text("मालिक का नाम") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("संपर्क मोबाइल नंबर") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text("दुकान का पता") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = upiId, onValueChange = { upiId = it }, label = { Text("असली मर्चेंट UPI ID (जैसे: name@ybl)") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = portalUrl, onValueChange = { portalUrl = it }, label = { Text("ग्राहक वेबसाइट URL (वैकल्पिक)") }, modifier = Modifier.fillMaxWidth())

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("स्मार्ट रिमाइंडर चालू रखें", modifier = Modifier.weight(1f))
                        Switch(checked = autoReminder, onCheckedChange = { autoReminder = it })
                    }
                    Text("अधिकतम फ़ॉलो-अप सीमा: ${maxFollowUps.toInt()} बार", style = MaterialTheme.typography.bodySmall)
                    Slider(
                        value = maxFollowUps,
                        onValueChange = { maxFollowUps = it },
                        valueRange = 1f..3f,
                        steps = 1
                    )
                    Text("भाषा: हिंदी (संपूर्ण ऐप)", style = MaterialTheme.typography.bodySmall, color = EmeraldPrimary)

                    // Genuine Merchant UPI QR upload
                    OutlinedButton(
                        onClick = {
                            qrPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        modifier = Modifier.fillMaxWidth().testTag("upload_qr_button")
                    ) {
                        Icon(Icons.Filled.QrCode2, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(if (qrPath.isBlank()) "अपना असली UPI QR फोटो चुनें" else "UPI QR बदलें")
                    }
                    if (qrPath.isNotBlank() && File(qrPath).exists()) {
                        AsyncImage(
                            model = File(qrPath),
                            contentDescription = "दुकान का UPI QR",
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(220.dp)
                                .padding(vertical = 6.dp),
                            contentScale = ContentScale.Fit
                        )
                    }

                    Button(
                        onClick = {
                            onSaveSettings(
                                shopName, ownerName, phone, address, upiId,
                                qrPath, portalUrl, autoReminder, maxFollowUps.toLong()
                            )
                        },
                        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("save_settings_button")
                    ) {
                        Icon(Icons.Filled.Save, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("सेटिंग्स सेव करें")
                    }
                }
            }
        }

        // Backup & Security
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("डेटा बैकअप और सुरक्षा", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    OutlinedButton(
                        onClick = {
                            val json = onBuildBackupJson()
                            Formatters.shareText(context, "दुकान डेटा बैकअप साझा करें", json)
                        },
                        modifier = Modifier.fillMaxWidth().testTag("backup_export_button")
                    ) {
                        Icon(Icons.Filled.Backup, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("JSON बैकअप निकालें और शेयर करें")
                    }
                    OutlinedButton(
                        onClick = { showAudit = !showAudit },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Filled.History, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(if (showAudit) "ऑडिट इतिहास छुपाएं" else "सुरक्षा ऑडिट इतिहास (${auditLogs.size})")
                    }
                    Button(
                        onClick = onSignOut,
                        colors = ButtonDefaults.buttonColors(containerColor = CrimsonError),
                        modifier = Modifier.fillMaxWidth().testTag("sign_out_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("सुरक्षित लॉगआउट करें")
                    }
                }
            }
        }

        if (showAudit) {
            item { SectionHeader(title = "ऑडिट इतिहास (अमिट रिकॉर्ड)") }
            items(auditLogs.take(30), key = { it.id }) { log ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(log.action, style = MaterialTheme.typography.labelSmall, color = EmeraldPrimary, fontWeight = FontWeight.Bold)
                        Text(log.summary, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
        item { Spacer(modifier = Modifier.height(72.dp)) }
    }
}
