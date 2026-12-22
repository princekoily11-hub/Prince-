package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.ShopRepository
import com.example.data.ShopSettings
import com.example.data.UiState
import com.example.data.configureAppCheck
import com.example.data.signOutUser
import com.example.ui.screens.AiAssistantScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.BillingScreen
import com.example.ui.screens.CustomerDiaryScreen
import com.example.ui.screens.CustomersScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.RemindersScreen
import com.example.ui.screens.ReportsScreen
import com.example.ui.screens.SettingsMoreScreen
import com.example.ui.theme.MintuDukanTheme
import com.example.viewmodel.ShopViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

private enum class MainTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
) {
    HOME("होम", Icons.Filled.Dashboard, Icons.Outlined.Dashboard, "nav_home"),
    CUSTOMERS("ग्राहक", Icons.Filled.MenuBook, Icons.Outlined.MenuBook, "nav_customers"),
    BILLING("बिल", Icons.Filled.ReceiptLong, Icons.Outlined.ReceiptLong, "nav_billing"),
    AI("AI", Icons.Filled.AutoAwesome, Icons.Outlined.AutoAwesome, "nav_ai"),
    MORE("सेटिंग्स", Icons.Filled.Settings, Icons.Outlined.Settings, "nav_more")
}

private enum class OverlayScreen {
    NONE,
    DIARY,
    REPORTS,
    REMINDERS
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure Firebase App Check with launch intent BEFORE any UI/ViewModels/Firebase calls
        configureAppCheck(this, intent)

        enableEdgeToEdge()

        setContent {
            MintuDukanTheme {
                MintuDukanAppRoot()
            }
        }
    }
}

@Composable
private fun MintuDukanAppRoot() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
    } else {
        key(user.uid) {
            AuthenticatedOwnerShell(
                currentUserId = user.uid,
                userEmail = user.email ?: "मालिक खाता"
            )
        }
    }
}

@Composable
private fun AuthenticatedOwnerShell(
    currentUserId: String,
    userEmail: String
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: ShopViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                ShopViewModel(ShopRepository(db), currentUserId)
            }
        }
    )

    val settingsState by viewModel.settingsState.collectAsStateWithLifecycle()
    val customersState by viewModel.customersState.collectAsStateWithLifecycle()
    val transactionsState by viewModel.transactionsState.collectAsStateWithLifecycle()
    val billsState by viewModel.billsState.collectAsStateWithLifecycle()
    val remindersState by viewModel.remindersState.collectAsStateWithLifecycle()
    val auditState by viewModel.auditLogsState.collectAsStateWithLifecycle()
    val metrics by viewModel.dashboardMetrics.collectAsStateWithLifecycle()
    val aiMessages by viewModel.aiMessages.collectAsStateWithLifecycle()
    val aiLoading by viewModel.aiLoading.collectAsStateWithLifecycle()

    val settings = (settingsState as? UiState.Success)?.data ?: ShopSettings(userId = currentUserId)
    val customers = (customersState as? UiState.Success)?.data.orEmpty()
    val transactions = (transactionsState as? UiState.Success)?.data.orEmpty()
    val bills = (billsState as? UiState.Success)?.data.orEmpty()
    val reminders = (remindersState as? UiState.Success)?.data.orEmpty()
    val auditLogs = (auditState as? UiState.Success)?.data.orEmpty()

    var currentTab by remember { mutableStateOf(MainTab.HOME) }
    var overlay by remember { mutableStateOf(OverlayScreen.NONE) }
    var selectedCustomerId by remember { mutableStateOf<String?>(null) }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(viewModel) {
        viewModel.toastMessage.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    val selectedCustomer = remember(customers, selectedCustomerId) {
        customers.firstOrNull { it.id == selectedCustomerId }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (!useRail && overlay == OverlayScreen.NONE) {
                    NavigationBar(
                        windowInsets = WindowInsets.navigationBars
                    ) {
                        MainTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail && overlay == OverlayScreen.NONE) {
                    NavigationRail(
                        modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)
                    ) {
                        MainTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    when (overlay) {
                        OverlayScreen.DIARY -> {
                            val cust = selectedCustomer
                            if (cust != null) {
                                CustomerDiaryScreen(
                                    customer = cust,
                                    settings = settings,
                                    transactions = transactions,
                                    onBack = { overlay = OverlayScreen.NONE },
                                    onAddUdhari = { item, qty, price, due, promise ->
                                        viewModel.addUdhari(cust, item, qty, price, due, promise)
                                    },
                                    onRecordPayment = { amount, ref, confirmed, note ->
                                        viewModel.recordPayment(cust, amount, ref, confirmed, note)
                                    },
                                    onConfirmPendingPayment = { tx ->
                                        viewModel.confirmPendingPayment(tx, cust)
                                    },
                                    onRotateToken = { viewModel.rotatePortalToken(cust) },
                                    onLogReminder = { channel, msg, link ->
                                        val count = reminders.count { it.customerId == cust.id && it.status == "SHARED_MANUALLY" }.toLong() + 1L
                                        viewModel.logReminder(cust, channel, "SHARED_MANUALLY", count, msg, link)
                                    }
                                )
                            } else {
                                overlay = OverlayScreen.NONE
                            }
                        }

                        OverlayScreen.REPORTS -> {
                            ReportsScreen(
                                settings = settings,
                                customers = customers,
                                transactions = transactions,
                                bills = bills,
                                onBack = { overlay = OverlayScreen.NONE }
                            )
                        }

                        OverlayScreen.REMINDERS -> {
                            RemindersScreen(
                                settings = settings,
                                customers = customers,
                                reminders = reminders,
                                onBack = { overlay = OverlayScreen.NONE },
                                onLogReminder = { cust, ch, st, cnt, msg, link ->
                                    viewModel.logReminder(cust, ch, st, cnt, msg, link)
                                }
                            )
                        }

                        OverlayScreen.NONE -> {
                            when (currentTab) {
                                MainTab.HOME -> DashboardScreen(
                                    settings = settings,
                                    metrics = metrics,
                                    recentTransactions = transactions,
                                    onOpenCustomers = { currentTab = MainTab.CUSTOMERS },
                                    onOpenBilling = { currentTab = MainTab.BILLING },
                                    onOpenAi = { currentTab = MainTab.AI },
                                    onOpenReminders = { overlay = OverlayScreen.REMINDERS },
                                    onOpenReports = { overlay = OverlayScreen.REPORTS },
                                    onOpenCustomerDiary = { c ->
                                        selectedCustomerId = c.id
                                        overlay = OverlayScreen.DIARY
                                    }
                                )

                                MainTab.CUSTOMERS -> CustomersScreen(
                                    customers = customers,
                                    onAddCustomer = { name, phone, address, notes, optIn ->
                                        viewModel.addCustomer(name, phone, address, notes, optIn)
                                    },
                                    onEditCustomer = { cust, name, phone, address, notes, optIn, stopped ->
                                        viewModel.updateCustomer(cust.id, name, phone, address, notes, optIn, stopped)
                                    },
                                    onOpenDiary = { c ->
                                        selectedCustomerId = c.id
                                        overlay = OverlayScreen.DIARY
                                    }
                                )

                                MainTab.BILLING -> BillingScreen(
                                    settings = settings,
                                    customers = customers,
                                    bills = bills,
                                    onCreateBill = { c, items, disc, paid, due, cb ->
                                        viewModel.createBill(c, items, disc, paid, due, cb)
                                    },
                                    onOpenCustomers = { currentTab = MainTab.CUSTOMERS }
                                )

                                MainTab.AI -> AiAssistantScreen(
                                    messages = aiMessages,
                                    isLoading = aiLoading,
                                    onSendQuestion = { q -> viewModel.askAi(q) }
                                )

                                MainTab.MORE -> SettingsMoreScreen(
                                    settings = settings,
                                    userEmail = userEmail,
                                    auditLogs = auditLogs,
                                    onSaveSettings = { sName, oName, ph, addr, upi, qr, url, auto, maxF ->
                                        viewModel.saveShopSettings(sName, oName, ph, addr, upi, qr, url, auto, maxF)
                                    },
                                    onBuildBackupJson = { viewModel.buildBackupJson() },
                                    onOpenReports = { overlay = OverlayScreen.REPORTS },
                                    onOpenReminders = { overlay = OverlayScreen.REMINDERS },
                                    onSignOut = {
                                        signOutUser(credentialManager, scope)
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
