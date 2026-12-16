package com.example.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.CandlestickChart
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.CandlestickChart
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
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
import com.example.R
import com.example.data.ai.AiSignalService
import com.example.data.firebase.FirestoreRepository
import com.example.data.market.MarketDataRepository
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.signOutUser
import com.example.ui.components.BlockedAccountScreen
import com.example.ui.screens.AccuracyScreen
import com.example.ui.screens.AdminPanelScreen
import com.example.ui.screens.MarketDashboardScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.ScreenAnalyzerScreen
import com.example.ui.theme.AISignalProTheme
import com.example.ui.theme.MutedSlate
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SurfaceDark
import com.example.ui.theme.parseHexColorOrDefault
import com.example.viewmodel.TradingViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

private const val ROUTE_MARKET = "market"
private const val ROUTE_VISION = "vision"
private const val ROUTE_ACCURACY = "accuracy"
private const val ROUTE_ADMIN = "admin"
private const val ROUTE_PROFILE = "profile"

private data class NavDestination(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

@Composable
fun AppNavigation() {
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
        AISignalProTheme {
            AuthScreen(
                onAuthSuccess = {
                    currentUser = Firebase.auth.currentUser
                }
            )
        }
    } else {
        key(user.uid) {
            AuthenticatedShell(currentUserId = user.uid)
        }
    }
}

@Composable
private fun AuthenticatedShell(currentUserId: String) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: TradingViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                TradingViewModel(
                    firestoreRepo = FirestoreRepository(db),
                    marketRepo = MarketDataRepository(),
                    aiService = AiSignalService(),
                    currentUserId = currentUserId
                )
            }
        }
    )

    val userProfile by viewModel.userProfile.collectAsStateWithLifecycle()
    val appConfig by viewModel.appConfig.collectAsStateWithLifecycle()
    val announcements by viewModel.announcements.collectAsStateWithLifecycle()
    val selectedPair by viewModel.selectedPair.collectAsStateWithLifecycle()
    val selectedTimeframe by viewModel.selectedTimeframe.collectAsStateWithLifecycle()
    val marketState by viewModel.marketState.collectAsStateWithLifecycle()
    val predictionState by viewModel.predictionState.collectAsStateWithLifecycle()
    val visionState by viewModel.visionState.collectAsStateWithLifecycle()
    val userPredictions by viewModel.userPredictions.collectAsStateWithLifecycle()
    val userAccuracy by viewModel.userAccuracySummary.collectAsStateWithLifecycle()
    val isVerifying by viewModel.isVerifyingOutcomes.collectAsStateWithLifecycle()
    val statusMessage by viewModel.statusMessage.collectAsStateWithLifecycle()
    val adminUsers by viewModel.adminUsers.collectAsStateWithLifecycle()
    val adminAllPredictions by viewModel.adminAllPredictions.collectAsStateWithLifecycle()
    val adminAccuracy by viewModel.adminAccuracySummary.collectAsStateWithLifecycle()

    val accentColor = remember(appConfig.accentColorHex) {
        parseHexColorOrDefault(appConfig.accentColorHex)
    }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(statusMessage) {
        val msg = statusMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatusMessage()
        }
    }

    AISignalProTheme(accentColor = accentColor) {
        if (userProfile?.blocked == true && !viewModel.isOwner) {
            BlockedAccountScreen(
                email = userProfile?.email.orEmpty(),
                onSignOut = {
                    signOutUser(credentialManager, scope)
                }
            )
            return@AISignalProTheme
        }

        val destinations = remember(viewModel.isOwner) {
            buildList {
                add(NavDestination(ROUTE_MARKET, "Market", Icons.Filled.CandlestickChart, Icons.Outlined.CandlestickChart))
                add(NavDestination(ROUTE_VISION, "Vision", Icons.Filled.Visibility, Icons.Outlined.Visibility))
                add(NavDestination(ROUTE_ACCURACY, "Accuracy", Icons.Filled.Analytics, Icons.Outlined.Analytics))
                if (viewModel.isOwner) {
                    add(NavDestination(ROUTE_ADMIN, "Admin", Icons.Filled.AdminPanelSettings, Icons.Outlined.AdminPanelSettings))
                }
                add(NavDestination(ROUTE_PROFILE, "Profile", Icons.Filled.Person, Icons.Outlined.Person))
            }
        }

        val navController = rememberNavController()
        val navBackStackEntry by navController.currentBackStackEntryAsState()
        val currentRoute = navBackStackEntry?.destination?.route

        fun navigateToTab(route: String) {
            navController.navigate(route) {
                popUpTo(navController.graph.findStartDestination().id) {
                    saveState = true
                }
                launchSingleTop = true
                restoreState = true
            }
        }

        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 600.dp

            Scaffold(
                containerColor = ObsidianBlack,
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                bottomBar = {
                    if (!useRail) {
                        NavigationBar(
                            containerColor = SurfaceDark,
                            modifier = Modifier.navigationBarsPadding()
                        ) {
                            destinations.forEach { dest ->
                                val selected = currentRoute == dest.route
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { navigateToTab(dest.route) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = dest.label
                                        )
                                    },
                                    label = { Text(dest.label) },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = accentColor,
                                        selectedTextColor = PureWhite,
                                        unselectedIconColor = MutedSlate,
                                        unselectedTextColor = MutedSlate,
                                        indicatorColor = accentColor.copy(alpha = 0.16f)
                                    )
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
                        NavigationRail(
                            containerColor = SurfaceDark,
                            modifier = Modifier.statusBarsPadding()
                        ) {
                            destinations.forEach { dest ->
                                val selected = currentRoute == dest.route
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { navigateToTab(dest.route) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = dest.label
                                        )
                                    },
                                    label = { Text(dest.label) },
                                    colors = NavigationRailItemDefaults.colors(
                                        selectedIconColor = accentColor,
                                        selectedTextColor = PureWhite,
                                        unselectedIconColor = MutedSlate,
                                        unselectedTextColor = MutedSlate,
                                        indicatorColor = accentColor.copy(alpha = 0.16f)
                                    )
                                )
                            }
                        }
                    }

                    Box(modifier = Modifier.fillMaxSize()) {
                        NavHost(
                            navController = navController,
                            startDestination = ROUTE_MARKET
                        ) {
                            composable(ROUTE_MARKET) {
                                MarketDashboardScreen(
                                    appConfig = appConfig,
                                    accentColor = accentColor,
                                    announcements = announcements,
                                    selectedPair = selectedPair,
                                    selectedTimeframe = selectedTimeframe,
                                    marketState = marketState,
                                    predictionState = predictionState,
                                    onSelectPair = viewModel::selectPair,
                                    onSelectTimeframe = viewModel::selectTimeframe,
                                    onRefreshMarket = viewModel::refreshMarketManual,
                                    onGeneratePrediction = viewModel::generateNextCandlePrediction
                                )
                            }
                            composable(ROUTE_VISION) {
                                ScreenAnalyzerScreen(
                                    appConfig = appConfig,
                                    accentColor = accentColor,
                                    visionState = visionState,
                                    onAnalyzeBitmap = viewModel::analyzeChartBitmap,
                                    onError = viewModel::reportUiError
                                )
                            }
                            composable(ROUTE_ACCURACY) {
                                AccuracyScreen(
                                    accentColor = accentColor,
                                    summary = userAccuracy,
                                    predictions = userPredictions,
                                    isVerifying = isVerifying,
                                    onVerifyPending = viewModel::verifyPendingPredictions
                                )
                            }
                            if (viewModel.isOwner) {
                                composable(ROUTE_ADMIN) {
                                    AdminPanelScreen(
                                        appConfig = appConfig,
                                        accentColor = accentColor,
                                        users = adminUsers,
                                        announcements = announcements,
                                        allPredictions = adminAllPredictions,
                                        globalAccuracy = adminAccuracy,
                                        onSaveConfig = viewModel::saveAdminConfig,
                                        onUpdateUserAccess = viewModel::updateUserAccess,
                                        onCreateAnnouncement = viewModel::createAnnouncement,
                                        onToggleAnnouncement = viewModel::toggleAnnouncement,
                                        onDeleteAnnouncement = viewModel::deleteAnnouncement
                                    )
                                }
                            }
                            composable(ROUTE_PROFILE) {
                                ProfileScreen(
                                    userProfile = userProfile,
                                    appConfig = appConfig,
                                    accentColor = accentColor,
                                    isOwner = viewModel.isOwner,
                                    onShareCopied = viewModel::reportUiError,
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
