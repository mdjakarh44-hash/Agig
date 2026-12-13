package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.People
import androidx.compose.material.icons.outlined.Settings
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.data.preferences.ThemeMode
import com.example.ui.TallyViewModel
import com.example.ui.components.CustomerFormDialog
import com.example.ui.components.TallyLogoMark
import com.example.ui.screens.CustomerLedgerScreen
import com.example.ui.screens.CustomersScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.PinLockGateScreen
import com.example.ui.screens.ReportsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.AmarTallyKhataTheme
import kotlinx.coroutines.flow.collectLatest

object TallyRoutes {
    const val ROUTE_DASHBOARD = "dashboard"
    const val ROUTE_CUSTOMERS = "customers"
    const val ROUTE_REPORTS = "reports"
    const val ROUTE_SETTINGS = "settings"
    const val ROUTE_CUSTOMER_LEDGER = "customer_ledger/{customerId}"

    fun customerLedger(customerId: Long): String = "customer_ledger/$customerId"
}

private data class TopLevelNavItem(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val viewModel: TallyViewModel = viewModel()
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            val pinGateState by viewModel.pinGateState.collectAsStateWithLifecycle()
            val lifecycleOwner = LocalLifecycleOwner.current

            DisposableEffect(lifecycleOwner) {
                val observer = LifecycleEventObserver { _, event ->
                    if (event == Lifecycle.Event.ON_STOP && !isChangingConfigurations) {
                        viewModel.onAppMovedToBackground()
                    }
                }
                lifecycleOwner.lifecycle.addObserver(observer)
                onDispose {
                    lifecycleOwner.lifecycle.removeObserver(observer)
                }
            }

            val isDark = when (uiState.settings.themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }

            AmarTallyKhataTheme(darkTheme = isDark) {
                when {
                    !pinGateState.isLoaded -> {
                        Surface(
                            color = MaterialTheme.colorScheme.background,
                            modifier = Modifier.fillMaxSize()
                        ) {
                            Box(modifier = Modifier.fillMaxSize())
                        }
                    }
                    pinGateState.needsInitialSetup || (pinGateState.isPinEnabled && !pinGateState.isUnlocked) -> {
                        PinLockGateScreen(
                            shopName = uiState.settings.shopName,
                            gateState = pinGateState,
                            onVerifyPin = viewModel::verifyAndUnlock,
                            onSetupPin = viewModel::setupNewPin,
                            onSkipSetup = viewModel::skipInitialPinSetup
                        )
                    }
                    else -> {
                        AmarTallyKhataApp(viewModel = viewModel)
                    }
                }
            }
        }
    }
}

@Composable
fun AmarTallyKhataApp(viewModel: TallyViewModel) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    val snackbarHostState = remember { SnackbarHostState() }

    var showAddCustomerDialog by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        viewModel.toastMessage.collectLatest { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    val topLevelItems = remember {
        listOf(
            TopLevelNavItem(
                route = TallyRoutes.ROUTE_DASHBOARD,
                label = "হোম",
                selectedIcon = Icons.Filled.Dashboard,
                unselectedIcon = Icons.Outlined.Dashboard,
                testTag = "nav_dashboard"
            ),
            TopLevelNavItem(
                route = TallyRoutes.ROUTE_CUSTOMERS,
                label = "গ্রাহক",
                selectedIcon = Icons.Filled.People,
                unselectedIcon = Icons.Outlined.People,
                testTag = "nav_customers"
            ),
            TopLevelNavItem(
                route = TallyRoutes.ROUTE_REPORTS,
                label = "রিপোর্ট",
                selectedIcon = Icons.Filled.Assessment,
                unselectedIcon = Icons.Outlined.Assessment,
                testTag = "nav_reports"
            ),
            TopLevelNavItem(
                route = TallyRoutes.ROUTE_SETTINGS,
                label = "সেটিংস",
                selectedIcon = Icons.Filled.Settings,
                unselectedIcon = Icons.Outlined.Settings,
                testTag = "nav_settings"
            )
        )
    }

    val showTopLevelNav = currentRoute in topLevelItems.map { it.route }

    fun navigateTopLevel(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavigationRail = maxWidth >= 640.dp

        Scaffold(
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (showTopLevelNav && !useNavigationRail) {
                    NavigationBar {
                        topLevelItems.forEach { item ->
                            val selected = currentRoute == item.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTopLevel(item.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = item.label
                                    )
                                },
                                label = { Text(item.label) },
                                modifier = Modifier.testTag(item.testTag)
                            )
                        }
                    }
                }
            },
            contentWindowInsets = WindowInsets.safeDrawing,
            modifier = Modifier.fillMaxSize()
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (showTopLevelNav && useNavigationRail) {
                    NavigationRail(
                        header = {
                            Spacer(modifier = Modifier.height(12.dp))
                            TallyLogoMark(size = 40.dp)
                        },
                        modifier = Modifier.windowInsetsPadding(WindowInsets(0, 0, 0, 0))
                    ) {
                        Spacer(modifier = Modifier.height(12.dp))
                        topLevelItems.forEach { item ->
                            val selected = currentRoute == item.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTopLevel(item.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = item.label
                                    )
                                },
                                label = { Text(item.label) },
                                modifier = Modifier.testTag(item.testTag)
                            )
                        }
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = TallyRoutes.ROUTE_DASHBOARD,
                    modifier = Modifier.weight(1f)
                ) {
                    composable(TallyRoutes.ROUTE_DASHBOARD) {
                        DashboardScreen(
                            uiState = uiState,
                            onAddCustomerClick = { showAddCustomerDialog = true },
                            onOpenCustomers = { navigateTopLevel(TallyRoutes.ROUTE_CUSTOMERS) },
                            onOpenReports = { navigateTopLevel(TallyRoutes.ROUTE_REPORTS) },
                            onOpenCustomerLedger = { customerId ->
                                navController.navigate(TallyRoutes.customerLedger(customerId))
                            },
                            onAddTransaction = viewModel::addTransaction,
                            onUpdateTransaction = viewModel::updateTransaction,
                            onDeleteTransaction = viewModel::deleteTransaction
                        )
                    }

                    composable(TallyRoutes.ROUTE_CUSTOMERS) {
                        CustomersScreen(
                            uiState = uiState,
                            onSearchQueryChange = viewModel::updateSearchQuery,
                            onFilterChange = viewModel::updateCustomerFilter,
                            onOpenCustomerLedger = { customerId ->
                                navController.navigate(TallyRoutes.customerLedger(customerId))
                            },
                            onAddCustomerClick = { showAddCustomerDialog = true },
                            onUpdateCustomer = viewModel::updateCustomer,
                            onDeleteCustomer = viewModel::deleteCustomer
                        )
                    }

                    composable(TallyRoutes.ROUTE_REPORTS) {
                        ReportsScreen(
                            uiState = uiState,
                            viewModel = viewModel,
                            onOpenCustomerLedger = { customerId ->
                                navController.navigate(TallyRoutes.customerLedger(customerId))
                            }
                        )
                    }

                    composable(TallyRoutes.ROUTE_SETTINGS) {
                        SettingsScreen(
                            uiState = uiState,
                            viewModel = viewModel
                        )
                    }

                    composable(
                        route = TallyRoutes.ROUTE_CUSTOMER_LEDGER,
                        arguments = listOf(navArgument("customerId") { type = NavType.LongType })
                    ) { backStackEntry ->
                        val customerId = backStackEntry.arguments?.getLong("customerId") ?: 0L
                        CustomerLedgerScreen(
                            customerId = customerId,
                            viewModel = viewModel,
                            onBack = { navController.popBackStack() }
                        )
                    }
                }
            }
        }
    }

    if (showAddCustomerDialog) {
        CustomerFormDialog(
            onDismiss = { showAddCustomerDialog = false },
            onConfirm = { name, phone, address ->
                showAddCustomerDialog = false
                viewModel.addCustomer(name, phone, address) { newId ->
                    navController.navigate(TallyRoutes.customerLedger(newId))
                }
            }
        )
    }
}
