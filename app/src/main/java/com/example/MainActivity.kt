package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.PointOfSale
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.PointOfSale
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.auth.AuthScreen
import com.example.auth.signOut
import com.example.data.PayGateRepository
import com.example.model.BankAccount
import com.example.model.GatewayProfile
import com.example.model.GatewayTransaction
import com.example.model.PaymentLink
import com.example.model.PayoutRecord
import com.example.ui.screens.CollectScreen
import com.example.ui.screens.GatewayScreen
import com.example.ui.screens.LedgerScreen
import com.example.ui.screens.OverviewScreen
import com.example.ui.theme.PayGateTheme
import com.example.viewmodel.PayGateViewModel
import com.example.viewmodel.UiState
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

const val ROUTE_OVERVIEW = "overview"
const val ROUTE_COLLECT = "collect"
const val ROUTE_LEDGER = "ledger"
const val ROUTE_GATEWAY = "gateway"

private data class NavDestination(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val PayGateDestinations = listOf(
    NavDestination(ROUTE_OVERVIEW, R.string.nav_overview, Icons.Filled.Dashboard, Icons.Outlined.Dashboard),
    NavDestination(ROUTE_COLLECT, R.string.nav_collect, Icons.Filled.PointOfSale, Icons.Outlined.PointOfSale),
    NavDestination(ROUTE_LEDGER, R.string.nav_ledger, Icons.Filled.ReceiptLong, Icons.Outlined.ReceiptLong),
    NavDestination(ROUTE_GATEWAY, R.string.nav_gateway, Icons.Filled.Settings, Icons.Outlined.Settings)
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            PayGateTheme {
                AppContent()
            }
        }
    }
}

@Composable
fun AppContent() {
    val context = LocalContext.current
    val isFirebaseConfigured = remember(context) { FirebaseApp.getApps(context).isNotEmpty() }
    if (!isFirebaseConfigured) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                shape = MaterialTheme.shapes.large,
                tonalElevation = 2.dp
            ) {
                Text(
                    text = "Firebase configuration (google-services.json) is not included in this build. Download the APK from AI Studio Settings -> Generate APK, or add GOOGLE_SERVICES_JSON_BASE64 and DEBUG_KEYSTORE_BASE64 secrets to your GitHub workflow.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(20.dp)
                )
            }
        }
        return
    }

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
        val uid = user.uid
        val defaultName = user.displayName?.takeIf { it.isNotBlank() }
            ?: user.email?.substringBefore("@")?.replaceFirstChar { it.uppercase() }
            ?: "Personal PayGate"
        key(uid) {
            PayGateShell(
                currentUserId = uid,
                userEmail = user.email,
                initialMerchantName = defaultName
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PayGateShell(
    currentUserId: String,
    userEmail: String?,
    initialMerchantName: String
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: PayGateViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                PayGateViewModel(
                    repository = PayGateRepository(db),
                    currentUserId = currentUserId,
                    initialMerchantName = initialMerchantName
                )
            }
        }
    )

    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val bankAccountsState by viewModel.bankAccountsState.collectAsStateWithLifecycle()
    val transactionsState by viewModel.transactionsState.collectAsStateWithLifecycle()
    val linksState by viewModel.paymentLinksState.collectAsStateWithLifecycle()
    val payoutsState by viewModel.payoutsState.collectAsStateWithLifecycle()
    val isMutating by viewModel.isMutating.collectAsStateWithLifecycle()
    val feedbackMessage by viewModel.feedbackMessage.collectAsStateWithLifecycle()
    val lastCreatedTx by viewModel.lastCreatedTransaction.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(feedbackMessage) {
        val msg = feedbackMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.clearFeedback()
    }

    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route ?: ROUTE_OVERVIEW

    var collectInitialTab by remember { mutableIntStateOf(0) }
    var openPayoutDialog by remember { mutableStateOf(false) }

    fun navigateTopLevel(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    val profile: GatewayProfile? = (profileState as? UiState.Success)?.data
    val bankAccounts: List<BankAccount> = (bankAccountsState as? UiState.Success)?.data ?: emptyList()
    val transactions: List<GatewayTransaction> = (transactionsState as? UiState.Success)?.data ?: emptyList()
    val paymentLinks: List<PaymentLink> = (linksState as? UiState.Success)?.data ?: emptyList()
    val payouts: List<PayoutRecord> = (payoutsState as? UiState.Success)?.data ?: emptyList()

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                TopAppBar(
                    title = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.AccountBalanceWallet,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(Modifier.padding(horizontal = 5.dp))
                            Text(
                                text = stringResource(R.string.app_name),
                                style = MaterialTheme.typography.titleLarge
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background
                    )
                )
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar {
                        PayGateDestinations.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTopLevel(dest.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = stringResource(dest.labelRes)
                                    )
                                },
                                label = { Text(stringResource(dest.labelRes)) },
                                modifier = Modifier.testTag("nav_${dest.route}")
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
                if (useRail) {
                    NavigationRail {
                        PayGateDestinations.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTopLevel(dest.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = stringResource(dest.labelRes)
                                    )
                                },
                                label = { Text(stringResource(dest.labelRes)) },
                                modifier = Modifier.testTag("rail_${dest.route}")
                            )
                        }
                    }
                }

                when (val pState = profileState) {
                    is UiState.Loading -> {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator()
                        }
                    }
                    is UiState.Error -> {
                        Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                            Surface(
                                color = MaterialTheme.colorScheme.errorContainer,
                                shape = MaterialTheme.shapes.medium
                            ) {
                                Text(
                                    text = pState.message,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.padding(16.dp)
                                )
                            }
                        }
                    }
                    is UiState.Success -> {
                        val activeProfile = profile ?: GatewayProfile(
                            userId = currentUserId,
                            merchantName = initialMerchantName
                        )
                        NavHost(
                            navController = navController,
                            startDestination = ROUTE_OVERVIEW,
                            modifier = Modifier.fillMaxSize()
                        ) {
                            composable(ROUTE_OVERVIEW) {
                                OverviewScreen(
                                    profile = activeProfile,
                                    transactions = transactions,
                                    paymentLinks = paymentLinks,
                                    isMutating = isMutating,
                                    onToggleMode = { viewModel.toggleEnvironment(activeProfile) },
                                    onNavigateToTerminal = {
                                        collectInitialTab = 0
                                        navigateTopLevel(ROUTE_COLLECT)
                                    },
                                    onNavigateToLinks = {
                                        collectInitialTab = 2
                                        navigateTopLevel(ROUTE_COLLECT)
                                    },
                                    onNavigateToPayouts = {
                                        openPayoutDialog = true
                                        navigateTopLevel(ROUTE_GATEWAY)
                                    },
                                    onNavigateToLedger = { navigateTopLevel(ROUTE_LEDGER) },
                                    onTransitionTransaction = { tx, nextStatus ->
                                        viewModel.transitionTransactionStatus(activeProfile, tx, nextStatus)
                                    }
                                )
                            }
                            composable(ROUTE_COLLECT) {
                                CollectScreen(
                                    profile = activeProfile,
                                    paymentLinks = paymentLinks,
                                    isMutating = isMutating,
                                    initialTab = collectInitialTab,
                                    lastCreatedTransaction = lastCreatedTx,
                                    onDismissReceipt = { viewModel.clearLastCreatedTransaction() },
                                    onProcessCharge = { amount, name, email, desc, method, provider, status ->
                                        viewModel.processCharge(
                                            profile = activeProfile,
                                            amountCents = amount,
                                            customerName = name,
                                            customerEmail = email,
                                            description = desc,
                                            method = method,
                                            paymentProvider = provider,
                                            targetStatus = status
                                        )
                                    },
                                    onCreateLink = { title, desc, cents, reusable, channels ->
                                        viewModel.createPaymentLink(activeProfile, title, desc, cents, reusable, channels)
                                    },
                                    onToggleLinkStatus = { link -> viewModel.togglePaymentLinkStatus(link) },
                                    onDeleteLink = { id -> viewModel.deletePaymentLink(id) },
                                    onRecordLinkCheckout = { link, payerName, payerEmail, method, provider ->
                                        viewModel.recordLinkCheckout(activeProfile, link, payerName, payerEmail, method, provider)
                                    },
                                    onCopyMessage = { msg ->
                                        scope.launch { snackbarHostState.showSnackbar(msg) }
                                    }
                                )
                            }
                            composable(ROUTE_LEDGER) {
                                LedgerScreen(
                                    profile = activeProfile,
                                    transactions = transactions,
                                    isMutating = isMutating,
                                    onTransitionTransaction = { tx, nextStatus ->
                                        viewModel.transitionTransactionStatus(activeProfile, tx, nextStatus)
                                    }
                                )
                            }
                            composable(ROUTE_GATEWAY) {
                                GatewayScreen(
                                    profile = activeProfile,
                                    bankAccounts = bankAccounts,
                                    payouts = payouts,
                                    userEmail = userEmail,
                                    isMutating = isMutating,
                                    openPayoutDialogInitially = openPayoutDialog,
                                    onConsumeOpenPayout = { openPayoutDialog = false },
                                    onAddBankAccount = { bank, branch, routing, holder, accNum, type, primary ->
                                        viewModel.addBangladeshiBankAccount(
                                            existingAccounts = bankAccounts,
                                            bankName = bank,
                                            branchName = branch,
                                            routingNumber = routing,
                                            accountHolderName = holder,
                                            accountNumber = accNum,
                                            accountType = type,
                                            setAsPrimary = primary
                                        )
                                    },
                                    onSetPrimaryBankAccount = { acc ->
                                        viewModel.setPrimaryBankAccount(acc, bankAccounts)
                                    },
                                    onDeleteBankAccount = { acc ->
                                        viewModel.deleteBankAccount(acc, bankAccounts)
                                    },
                                    onRequestPayout = { cents, destOverride ->
                                        viewModel.requestPayout(activeProfile, cents, destOverride)
                                    },
                                    onCompletePayout = { po -> viewModel.markPayoutCompleted(po) },
                                    onSaveConfig = { name, cur, env, bps, fix, dest, hook ->
                                        viewModel.updateGatewayConfig(name, cur, env, bps, fix, dest, hook)
                                    },
                                    onRotateKey = { env -> viewModel.rotatePublishableKey(env) },
                                    onCopyMessage = { msg ->
                                        scope.launch { snackbarHostState.showSnackbar(msg) }
                                    },
                                    onSignOut = {
                                        signOut(credentialManager, scope)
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
