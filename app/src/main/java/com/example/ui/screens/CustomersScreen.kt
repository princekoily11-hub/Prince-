package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PhoneDisabled
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.Customer
import com.example.ui.components.EmptyDiaryState
import com.example.ui.components.StatusPill
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.CrimsonSoft
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.EmeraldSoft
import com.example.ui.theme.MarigoldDark
import com.example.ui.theme.MarigoldSoft
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.SuccessSoft
import com.example.util.Formatters

@Composable
fun CustomersScreen(
    customers: List<Customer>,
    onAddCustomer: (name: String, phone: String, address: String, notes: String, optIn: Boolean) -> Unit,
    onEditCustomer: (Customer, name: String, phone: String, address: String, notes: String, optIn: Boolean, stopped: Boolean) -> Unit,
    onOpenDiary: (Customer) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var filterMode by remember { mutableStateOf("ALL") } // ALL | DUE | OVERDUE | NO_PHONE
    var showAddDialog by remember { mutableStateOf(false) }
    var editingCustomer by remember { mutableStateOf<Customer?>(null) }

    val filtered = remember(customers, searchQuery, filterMode) {
        customers.filter { c ->
            val matchesQuery = searchQuery.isBlank() ||
                c.name.contains(searchQuery, ignoreCase = true) ||
                c.phone.contains(searchQuery) ||
                c.address.contains(searchQuery, ignoreCase = true)
            val matchesFilter = when (filterMode) {
                "DUE" -> c.balance > 0.0
                "OVERDUE" -> Formatters.isOverdue(c.nextDueDate, c.balance)
                "NO_PHONE" -> c.phone.isBlank()
                else -> true
            }
            matchesQuery && matchesFilter
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showAddDialog = true },
                icon = { Icon(Icons.Filled.PersonAdd, contentDescription = "ग्राहक जोड़ें") },
                text = { Text("नया ग्राहक") },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("add_customer_fab")
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                Text(
                    text = "ग्राहक एवं उधारी डायरी (${customers.size})",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("नाम, मोबाइल या पता खोजें...") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = "खोजें") },
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("customer_search_input")
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = filterMode == "ALL",
                        onClick = { filterMode = "ALL" },
                        label = { Text("सभी") }
                    )
                    FilterChip(
                        selected = filterMode == "DUE",
                        onClick = { filterMode = "DUE" },
                        label = { Text("बाकी वाले") }
                    )
                    FilterChip(
                        selected = filterMode == "OVERDUE",
                        onClick = { filterMode = "OVERDUE" },
                        label = { Text("समय पार") }
                    )
                    FilterChip(
                        selected = filterMode == "NO_PHONE",
                        onClick = { filterMode = "NO_PHONE" },
                        label = { Text("बिना मोबाइल") }
                    )
                }
            }

            if (filtered.isEmpty()) {
                EmptyDiaryState(
                    title = if (customers.isEmpty()) "अभी कोई ग्राहक नहीं है" else "कोई ग्राहक नहीं मिला",
                    subtitle = "नीचे 'नया ग्राहक' बटन दबाकर बिना मोबाइल नंबर के भी ग्राहक की डायरी बनाएं।"
                )
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 92.dp, top = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(filtered, key = { it.id }) { customer ->
                        val isOverdue = Formatters.isOverdue(customer.nextDueDate, customer.balance)
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenDiary(customer) }
                                .testTag("customer_card_${customer.id}"),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(
                                1.dp,
                                if (isOverdue) CrimsonError.copy(alpha = 0.4f) else MaterialTheme.colorScheme.outlineVariant
                            ),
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
                                        .size(44.dp)
                                        .clip(CircleShape)
                                        .background(if (customer.balance > 0) MarigoldSoft else EmeraldSoft),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = customer.name.firstOrNull()?.toString() ?: "?",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = if (customer.balance > 0) MarigoldDark else EmeraldPrimary,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = customer.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        if (customer.phone.isBlank()) {
                                            Icon(
                                                Icons.Filled.PhoneDisabled,
                                                contentDescription = "मोबाइल नहीं",
                                                modifier = Modifier.size(13.dp),
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(
                                                "मोबाइल नहीं (डायरी चालू)",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        } else {
                                            Text(
                                                text = customer.phone,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    if (customer.lastPromise.isNotBlank() && customer.balance > 0) {
                                        Text(
                                            text = "वादा: ${customer.lastPromise}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MarigoldDark,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = Formatters.formatRupees(customer.balance),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = when {
                                            isOverdue -> CrimsonError
                                            customer.balance > 0 -> MarigoldDark
                                            else -> SuccessGreen
                                        }
                                    )
                                    StatusPill(
                                        text = when {
                                            isOverdue -> "समय पार"
                                            customer.balance > 0 -> "बाकी"
                                            else -> "चुका"
                                        },
                                        bgColor = when {
                                            isOverdue -> CrimsonSoft
                                            customer.balance > 0 -> MarigoldSoft
                                            else -> SuccessSoft
                                        },
                                        textColor = when {
                                            isOverdue -> CrimsonError
                                            customer.balance > 0 -> MarigoldDark
                                            else -> SuccessGreen
                                        }
                                    )
                                }
                                IconButton(
                                    onClick = { editingCustomer = customer },
                                    modifier = Modifier.testTag("edit_customer_${customer.id}")
                                ) {
                                    Icon(
                                        Icons.Filled.Edit,
                                        contentDescription = "संपादित करें",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        CustomerFormDialog(
            title = "नया ग्राहक जोड़ें",
            initial = null,
            onDismiss = { showAddDialog = false },
            onSave = { name, phone, address, notes, optIn, _ ->
                onAddCustomer(name, phone, address, notes, optIn)
                showAddDialog = false
            }
        )
    }

    editingCustomer?.let { cust ->
        CustomerFormDialog(
            title = "ग्राहक विवरण बदलें",
            initial = cust,
            onDismiss = { editingCustomer = null },
            onSave = { name, phone, address, notes, optIn, stopped ->
                onEditCustomer(cust, name, phone, address, notes, optIn, stopped)
                editingCustomer = null
            }
        )
    }
}

@Composable
private fun CustomerFormDialog(
    title: String,
    initial: Customer?,
    onDismiss: () -> Unit,
    onSave: (name: String, phone: String, address: String, notes: String, optIn: Boolean, stopped: Boolean) -> Unit
) {
    var name by remember { mutableStateOf(initial?.name.orEmpty()) }
    var phone by remember { mutableStateOf(initial?.phone.orEmpty()) }
    var address by remember { mutableStateOf(initial?.address.orEmpty()) }
    var notes by remember { mutableStateOf(initial?.notes.orEmpty()) }
    var optIn by remember { mutableStateOf(initial?.reminderOptIn ?: false) }
    var stopped by remember { mutableStateOf(initial?.remindersStopped ?: false) }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it; error = null },
                    label = { Text("ग्राहक का नाम *") },
                    singleLine = true,
                    isError = error != null,
                    supportingText = error?.let { msg -> { Text(msg) } },
                    modifier = Modifier.fillMaxWidth().testTag("customer_name_input")
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("मोबाइल नंबर (वैकल्पिक)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("customer_phone_input")
                )
                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it },
                    label = { Text("पता (वैकल्पिक)") },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("टिप्पणी (वैकल्पिक)") },
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        "रिमाइंडर संदेश की सहमति",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(checked = optIn, onCheckedChange = { optIn = it })
                }
                if (initial != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            "रिमाइंडर रोकें (Opt-out)",
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f)
                        )
                        Switch(checked = stopped, onCheckedChange = { stopped = it })
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.trim().isEmpty()) {
                        error = "कृपया ग्राहक का नाम लिखें"
                    } else {
                        onSave(name, phone, address, notes, optIn, stopped)
                    }
                },
                modifier = Modifier.testTag("save_customer_button")
            ) {
                Text("सेव करें")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("रद्द करें") }
        }
    )
}
