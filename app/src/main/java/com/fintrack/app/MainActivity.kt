package com.fintrack.app

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.systemBars
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.FabPosition
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.core.view.WindowCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.lifecycleScope
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.fintrack.app.core.data.local.LocalAuthManager
import com.fintrack.app.core.ui.components.BottomNavBar
import com.fintrack.app.presentation.MainViewModel
import com.fintrack.app.presentation.auth.BiometricLoginScreen
import com.fintrack.app.presentation.auth.pin.PinLoginScreen
import com.fintrack.app.presentation.common.components.OfflineBanner
import com.fintrack.app.presentation.navigation.AppRoutes
import com.fintrack.app.presentation.navigation.NavGraph
import com.fintrack.app.presentation.ui.theme.FinTrackTheme
import com.google.firebase.auth.FirebaseAuth
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch

@AndroidEntryPoint
class MainActivity : FragmentActivity() { // Changed to FragmentActivity for BiometricPrompt

    @Inject lateinit var localAuthManager: LocalAuthManager
    @Inject lateinit var profileManager: com.fintrack.app.core.profile.ProfileManager
    @Inject lateinit var settingsIntegration: com.fintrack.app.presentation.navigation.SettingsIntegration
    @Inject lateinit var onboardingIntegration: com.fintrack.app.presentation.navigation.OnboardingIntegration

    private val mainViewModel: MainViewModel by viewModels()

    private var lastBackgroundTimestamp: Long = 0
    private var isFirstLaunch = true
    private var isSecurityEnabled = false

    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations) {
            lastBackgroundTimestamp = System.currentTimeMillis()
        }
    }

    override fun onStart() {
        super.onStart()
        if (lastBackgroundTimestamp > 0) {
            val timeAway = System.currentTimeMillis() - lastBackgroundTimestamp
            val oneMinute = 60 * 1000L
            val tenMinutes = 10 * oneMinute
            val thirtyMinutes = 30 * oneMinute

            if (timeAway > thirtyMinutes) {
                // > 30 mins: Restart app (Session Expiry)
                val intent = intent
                finish()
                startActivity(intent)
            } else if (timeAway > tenMinutes) {
                // > 10 mins: Lock app
                // Only if biometric is enabled (checked inside ViewModel state or we check here)
                 // For simplicity, we trigger the lock. The UI will decide if it shows Pin/Biometric or nothing (if disabled).
                 // However, the current UI logic relies on `isAppLocked` which wraps the whole content.
                 // We need to ensure we don't lock if the user has disabled security.
                 // We can check localAuthManager again or rely on the previous state.
                 // Since isAppLocked controls the overlay, setting it to true shows the lock screen.
                 // We should only set it to true if security IS enabled.
                 
                 // We can't access the flow value easily here without blocking.
                 // Better approach: Set the flag in ViewModel. The ViewModel can check preference before updating state?
                 // Or we just set it, and the UI (which observes preference) decides?
                 // Current UI: `if (isAppLocked) { ... }`
                 // `isAppLocked` was initialized with `isBiometricEnabled`.
                 // So we should only set it to true if we know security is enabled.
                 
                 // Let's use the local scope in setContent? No, onStart is outside.
                 // We will optimistically lock. But we need to know if we SHOULD lock.
                 // Ideally, we persist "isSecurityEnabled" in a simple var in MainActivity during onCreate?
                 if (isSecurityEnabled) {
                     mainViewModel.setAppLocked(true)
                 }
            }
            lastBackgroundTimestamp = 0
        }
    }


    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.setFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE, android.view.WindowManager.LayoutParams.FLAG_SECURE)

        // Check security status synchronously (Biometric OR PIN)
        val isBiometricEnabled = runBlocking { localAuthManager.isBiometricEnabled.first() }
        val hasPin = runBlocking { localAuthManager.hasPinSet() }
        isSecurityEnabled = isBiometricEnabled || hasPin // Store for lifecycle checks

        // Initialize ViewModel state
        if (isFirstLaunch) {
            mainViewModel.setAppLocked(isSecurityEnabled)
            isFirstLaunch = false
        }
        
        // Keep isSecurityEnabled updated
        // We observe both Biometric and PIN state
        lifecycleScope.launch {
            kotlinx.coroutines.flow.combine(
                localAuthManager.isBiometricEnabled,
                localAuthManager.userPin
            ) { bioEnabled, pin ->
                bioEnabled || (pin != null)
            }.collect { enabled ->
                isSecurityEnabled = enabled
            }
        }

        setContent {
            val themePreference by localAuthManager.themePreference.collectAsState(initial = "Dark")

            val useDarkTheme =
                    when (themePreference) {
                        "Light" -> false
                        "Dark" -> true
                        else -> isSystemInDarkTheme()
                    }

            FinTrackTheme(darkTheme = useDarkTheme) {
                // State to control the app lock.
                // Observed from ViewModel now.
                val isAppLocked by mainViewModel.isAppLocked.collectAsState()
                
                // If Biometric is disabled but app is locked (because PIN is set), default to PIN screen
                val currentBiometricEnabled by localAuthManager.isBiometricEnabled.collectAsState(initial = isBiometricEnabled)
                var showPinLock by remember(currentBiometricEnabled) { mutableStateOf(!currentBiometricEnabled) }

                val showLocalForgotPin by mainViewModel.showLocalForgotPin.collectAsState()
                if (isAppLocked && showLocalForgotPin) {
                    com.fintrack.app.presentation.auth.pin.LocalForgotPinDialog(
                        onDismiss = { mainViewModel.dismissLocalForgotPin() },
                        onErased = { mainViewModel.onLocalDataErased() }
                    )
                }

                if (isAppLocked) {
                    Surface(
                            modifier = Modifier.fillMaxSize(),
                            color = MaterialTheme.colorScheme.background
                    ) {
                        if (showPinLock) {
                            PinLoginScreen(
                                    onPinVerified = { mainViewModel.setAppLocked(false) },
                                    onUseBiometrics = { showPinLock = false },
                                    onForgotPin = {
                                        // Signs out and clears the PIN before unlocking, so the
                                        // user lands on Login instead of inside the account
                                        mainViewModel.onForgotPin()
                                    },
                                    isBiometricAvailable = currentBiometricEnabled
                            )
                        } else {
                            BiometricLoginScreen(
                                    onSuccess = { mainViewModel.setAppLocked(false) },
                                    onUsePin = { showPinLock = true }
                            )
                        }
                    }
                } else {
                    // --- Main Application Content ---
                    val navController = rememberNavController()

                    // Determine start destination based on current auth state
                    // This runs only after the local app lock is cleared
                    val startDestination = remember {
                        val currentUser = FirebaseAuth.getInstance().currentUser
                        val profileMode = profileManager.state.value.mode
                        when {
                            // Chose "Continue without an account": no sign-in or email check applies
                            profileMode == com.fintrack.app.core.profile.AccountMode.LOCAL_ONLY -> {
                                runBlocking { onboardingIntegration.getStartDestinationIfRequired() }
                                    ?: AppRoutes.Home.route
                            }
                            currentUser == null -> AppRoutes.Login.route
                            !currentUser.isEmailVerified -> AppRoutes.VerifyEmail.route
                            else -> {
                                // Check if variant-specific onboarding is needed
                                val onboardingRoute = runBlocking { 
                                    onboardingIntegration.getStartDestinationIfRequired() 
                                }
                                onboardingRoute ?: AppRoutes.Home.route
                            }
                        }
                    }

                    val navBackStackEntry by navController.currentBackStackEntryAsState()
                    val currentRoute = navBackStackEntry?.destination?.route

                    val mainTabRoutes =
                            listOf(
                                    AppRoutes.Home.route,
                                    AppRoutes.Reports.route,
                                    AppRoutes.Goals.route,
                                    AppRoutes.TransactionList.route
                            )

                    val showBottomNav = currentRoute in mainTabRoutes

                    // Offline banner state management
                    val isOnline by mainViewModel.isOnline.collectAsState()
                    val currentUser by mainViewModel.currentUser.collectAsState()
                    val canSync by mainViewModel.canSync.collectAsState()
                    var showOfflineBanner by remember { mutableStateOf(true) }

                    // In-app updates: checks at most once a day (release builds); the banner shows
                    // on the main tabs and Settings, never during sign-in or onboarding
                    val updateViewModel: com.fintrack.app.presentation.update.AppUpdateViewModel =
                        androidx.hilt.navigation.compose.hiltViewModel()
                    val updateState by updateViewModel.state.collectAsState()
                    LaunchedEffect(Unit) { updateViewModel.checkIfDue() }
                    val showUpdateBanner = com.fintrack.app.presentation.update.isUpdateBannerVisible(updateState) &&
                        (currentRoute in mainTabRoutes || currentRoute == AppRoutes.Settings.route)

                    // Reset banner visibility when coming back online
                    LaunchedEffect(isOnline) {
                        if (isOnline) {
                            showOfflineBanner = true
                        }
                    }

                    // Trigger sync when network reconnects
                    LaunchedEffect(isOnline) {
                        if (isOnline && currentRoute in mainTabRoutes) {
                            // Trigger background sync when back online
                            val workManager = androidx.work.WorkManager.getInstance(applicationContext)
                            val syncWork = androidx.work.OneTimeWorkRequestBuilder<com.fintrack.app.core.worker.TransactionSyncWorker>()
                                .setConstraints(com.fintrack.app.core.worker.TransactionSyncWorker.getConstraints())
                                .build()
                            
                            workManager.enqueueUniqueWork(
                                com.fintrack.app.core.worker.TransactionSyncWorker.WORK_NAME,
                                androidx.work.ExistingWorkPolicy.REPLACE,
                                syncWork
                            )
                        }
                    }

                    Column(modifier = Modifier.fillMaxSize()) {
                        // Update banner pushes the app down instead of covering it
                        if (currentRoute in mainTabRoutes || currentRoute == AppRoutes.Settings.route) {
                            com.fintrack.app.presentation.update.AppUpdateBanner(
                                state = updateState,
                                viewModel = updateViewModel
                            )
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                // The banner already covers the status bar; don't pad for it twice
                                .then(
                                    if (showUpdateBanner) Modifier.consumeWindowInsets(WindowInsets.statusBars)
                                    else Modifier
                                )
                        ) {
                            // Drawer state for profile drawer
                            val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
                            val scope = rememberCoroutineScope()

                            ModalNavigationDrawer(
                                drawerState = drawerState,
                                gesturesEnabled = drawerState.isOpen,
                                scrimColor = MaterialTheme.colorScheme.scrim.copy(alpha = 0.32f),
                                drawerContent = {
                                    com.fintrack.app.presentation.home.ProfileDrawerContent(
                                        user = currentUser,
                                        onCloseDrawer = {
                                            scope.launch { drawerState.close() }
                                        },
                                        onNavigateToProfile = {
                                            scope.launch { drawerState.close() }
                                            navController.navigate(AppRoutes.ManageProfile.route)
                                        },
                                        onNavigateToSettings = {
                                            scope.launch { drawerState.close() }
                                            navController.navigate(AppRoutes.Settings.route)
                                        }
                                    )
                                }
                            ) {
                                val isEdgeToEdge = currentRoute == "mpesa_onboarding"
                                Scaffold(
                                        contentWindowInsets = if (isEdgeToEdge) WindowInsets(0.dp) else WindowInsets.systemBars,
                                        bottomBar = {
                                            if (showBottomNav) {
                                                BottomNavBar(navController = navController)
                                            }
                                        },
                                        floatingActionButton = {
                                            if (showBottomNav) {
                                                FloatingActionButton(
                                                        onClick = {
                                                            navController.navigate(
                                                                    AppRoutes.AddTransaction.route
                                                            )
                                                        },
                                                        containerColor = MaterialTheme.colorScheme.primary,
                                                        contentColor = MaterialTheme.colorScheme.onPrimary,
                                                        shape = CircleShape
                                                ) {
                                                    Icon(
                                                            imageVector = Icons.Default.Add,
                                                            contentDescription = "Add Transaction"
                                                    )
                                                }
                                            }
                                        },
                                        floatingActionButtonPosition = FabPosition.End
                                ) { paddingValues ->
                                    NavGraph(
                                            navController = navController,
                                            paddingValues = paddingValues,
                                            startDestination = startDestination,
                                            onOpenDrawer = { scope.launch { drawerState.open() } },
                                            settingsIntegration = settingsIntegration,
                                            onboardingIntegration = onboardingIntegration
                                    )
                                }
                            }

                            // Global Offline Banner
                            androidx.compose.animation.AnimatedVisibility(
                                    // Phone-only / sync-off profiles work fully offline: no banner
                                    visible = canSync && !isOnline && showOfflineBanner,
                                    enter = slideInVertically(initialOffsetY = { -it }),
                                    exit = slideOutVertically(targetOffsetY = { -it }),
                                    modifier = Modifier
                                            .align(Alignment.TopCenter)
                                            .fillMaxWidth()
                                            .padding(WindowInsets.statusBars.asPaddingValues())
                            ) {
                                OfflineBanner(
                                        onDismiss = { showOfflineBanner = false }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
