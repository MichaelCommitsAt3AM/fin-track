package com.fintrack.app.presentation.settings

import com.fintrack.app.core.ui.components.UserAvatar
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.HelpCenter
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import com.fintrack.app.presentation.navigation.AppRoutes
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.fintrack.app.R
import com.fintrack.app.core.domain.model.Currency
import kotlinx.coroutines.tasks.await

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onNavigateToLogin: () -> Unit,
    onNavigateBack: () -> Unit,
    onNavigateToManageCategories: () -> Unit,
    onNavigateToSignInMethods: () -> Unit,
    onNavigateToPaymentMethods: () -> Unit,
    navController: NavController,
    paddingValues: PaddingValues,
    viewModel: SettingsViewModel = hiltViewModel(),
    settingsIntegration: com.fintrack.app.presentation.navigation.SettingsIntegration? = null
) {
    // Observe states from ViewModel
    val isBiometricEnabled by viewModel.isBiometricEnabled.collectAsState()
    val themePreference by viewModel.themePreference.collectAsState()
    val currencyPreference by viewModel.currencyPreference.collectAsState()
    val profileState by viewModel.profileState.collectAsState()

    var showThemeSheet by remember { mutableStateOf(false) }
    var showCurrencySheet by remember { mutableStateOf(false) }
    var showLogoutConfirm by remember { mutableStateOf(false) }
    val hasAccount = profileState.mode == com.fintrack.app.core.profile.AccountMode.ACCOUNT

    // Logging out is one tap away from a list of settings: confirm it first
    if (showLogoutConfirm) {
        com.fintrack.app.core.ui.components.AppActionSheet(
            title = "Log out?",
            icon = Icons.AutoMirrored.Filled.Logout,
            heading = "Sign out of this phone",
            message = "You'll need to sign in again to see your data in FinTrack.",
            tone = com.fintrack.app.core.ui.components.SheetTone.DANGER,
            onDismiss = { showLogoutConfirm = false },
            actions = listOf(
                com.fintrack.app.core.ui.components.SheetAction(
                    "Cancel", com.fintrack.app.core.ui.components.SheetActionKind.SECONDARY
                ) { showLogoutConfirm = false },
                com.fintrack.app.core.ui.components.SheetAction(
                    "Log Out", com.fintrack.app.core.ui.components.SheetActionKind.DANGER
                ) {
                    showLogoutConfirm = false
                    viewModel.onLogout()
                }
            )
        )
    }

    // Listen for logout event
    LaunchedEffect(key1 = true) {
        viewModel.settingsEvent.collect { event ->
            when (event) {
                is SettingsEvent.NavigateToLogin -> {
                    onNavigateToLogin()
                }
            }
        }
    }

    if (showThemeSheet) {
        ThemeSelectionSheet(
            onDismiss = { showThemeSheet = false },
            currentTheme = themePreference,
            onThemeSelected = { selectedTheme ->
                viewModel.setThemePreference(selectedTheme)
                showThemeSheet = false
            }
        )
    }

    if (showCurrencySheet) {
        CurrencySelectionSheet(
            onDismiss = { showCurrencySheet = false },
            currentCurrency = currencyPreference,
            onCurrencySelected = { selectedCurrency ->
                viewModel.setCurrencyPreference(selectedCurrency)
                showCurrencySheet = false
            }
        )
    }


    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            SettingsTopBar(onBackClick = { navController.popBackStack() })
        }
    ) { scaffoldPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = scaffoldPadding.calculateTopPadding())
                .padding(paddingValues)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
        ) {
            // Profile Section
            ProfileHeader(viewModel)

            Spacer(modifier = Modifier.height(24.dp))

            // Account & sync (local-only back-up card, or email + Cloud sync switch)
            AccountSyncSection(navController)

            Spacer(modifier = Modifier.height(24.dp))

            // Security Section
            SettingsSection(title = "Security") {
                // Phone-only profiles have no account, so no sign-in methods to manage
                if (hasAccount) {
                    SettingsItem(
                        icon = Icons.Default.Lock,
                        title = "Sign-in Methods",
                        onClick = onNavigateToSignInMethods
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                }

                // Biometric Toggle
                SettingsItem(
                    icon = Icons.Default.Fingerprint,
                    title = "Biometric Login",
                    hasToggle = true,
                    isToggleChecked = isBiometricEnabled,
                    onToggleChange = { isChecked ->
                        if (isChecked) {
                            // If turning ON, navigate to Setup Screen
                            navController.navigate(AppRoutes.BiometricSetup.route)
                        } else {
                            // If turning OFF, disable immediately via ViewModel
                            viewModel.disableBiometric()
                        }
                    }
                )

                // HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                // SettingsItem(icon = Icons.Default.VerifiedUser, title = "Two-Factor Authentication", onClick = {})
            }

            Spacer(modifier = Modifier.height(24.dp))

            // App Preferences Section
            SettingsSection(title = "App Preferences") {
                SettingsItem(icon = Icons.Default.Payment, title = "Payment Methods", onClick = onNavigateToPaymentMethods)
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                SettingsItem(
                    icon = Icons.Default.Category,
                    title = "Manage Categories",
                    onClick = onNavigateToManageCategories
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                SettingsItem(
                    icon = Icons.Default.Repeat,
                    title = "Manage Recurring Transactions",
                    onClick = { navController.navigate(AppRoutes.RecurringTransactions.route)}
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                // Variant-specific settings (e.g. M-Pesa for Personal)
                if (navController is androidx.navigation.NavHostController) {
                    settingsIntegration?.SettingsEntryPoint(navController)
                }
                
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                SettingsItem(icon = Icons.Default.Notifications, title = "Notifications", onClick = { navController.navigate(AppRoutes.NotificationSettings.route) })
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                SettingsItem(
                    icon = Icons.Default.Paid,
                    title = "Currency",
                    trailingText = currencyPreference.name,
                    onClick = { showCurrencySheet = true }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                
                SettingsItem(
                    icon = Icons.Default.Contrast,
                    title = "Theme",
                    trailingText = themePreference,
                    onClick = { showThemeSheet = true }
                )


            }

            Spacer(modifier = Modifier.height(24.dp))

            // Support Section
            SettingsSection(title = "Support") {
                SettingsItem(icon = Icons.AutoMirrored.Filled.HelpCenter, title = "Help & Support", onClick = { navController.navigate(AppRoutes.HelpSupport.route) })
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                SettingsItem(icon = Icons.Default.Gavel, title = "Terms of Service", onClick = { navController.navigate(AppRoutes.TermsOfService.route) })
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                SettingsItem(icon = Icons.Default.PrivacyTip, title = "Privacy Policy", onClick = { navController.navigate(AppRoutes.PrivacyPolicy.route) })
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                CheckForUpdatesItem()
            }

            Spacer(modifier = Modifier.height(32.dp))

            // Logout Button (a local-only profile has no account to sign out of)
            if (hasAccount) Button(
                onClick = { showLogoutConfirm = true },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    contentColor = MaterialTheme.colorScheme.error
                ),
                elevation = ButtonDefaults.buttonElevation(defaultElevation = 1.dp)
            ) {
                Icon(imageVector = Icons.AutoMirrored.Filled.Logout, contentDescription = "Log Out")
                Spacer(modifier = Modifier.width(8.dp))
                Text(text = "Log Out", fontSize = 16.sp, fontWeight = FontWeight.Bold)
            }

            Spacer(modifier = Modifier.height(32.dp))
        }
    }
}

// --- Reusable Components ---

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ThemeSelectionSheet(
    onDismiss: () -> Unit,
    currentTheme: String,
    onThemeSelected: (String) -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        dragHandle = { BottomSheetDefaults.DragHandle() }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 32.dp)
        ) {
            Text(
                text = "Select Theme",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(bottom = 16.dp, start = 8.dp)
            )

            ThemeOptionItem(
                label = "Light Mode",
                icon = Icons.Default.LightMode,
                isSelected = currentTheme == "Light",
                onClick = { onThemeSelected("Light") }
            )
            Spacer(modifier = Modifier.height(8.dp))
            ThemeOptionItem(
                label = "Dark Mode",
                icon = Icons.Default.DarkMode,
                isSelected = currentTheme == "Dark",
                onClick = { onThemeSelected("Dark") }
            )
            Spacer(modifier = Modifier.height(8.dp))
            ThemeOptionItem(
                label = "System Default",
                icon = Icons.Default.SettingsBrightness,
                isSelected = currentTheme == "System Default",
                onClick = { onThemeSelected("System Default") }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CurrencySelectionSheet(
    onDismiss: () -> Unit,
    currentCurrency: Currency,
    onCurrencySelected: (Currency) -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        dragHandle = { BottomSheetDefaults.DragHandle() }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 32.dp)
        ) {
            Text(
                text = "Select Currency",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(bottom = 16.dp, start = 8.dp)
            )

            Currency.entries.forEach { currency ->
                CurrencyOptionItem(
                    label = currency.label,
                    symbol = currency.symbol,
                    isSelected = currentCurrency == currency,
                    onClick = { onCurrencySelected(currency) }
                )
                Spacer(modifier = Modifier.height(8.dp))
            }
        }
    }
}

@Composable
fun ThemeOptionItem(
    label: String,
    icon: ImageVector,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.1f) else Color.Transparent,
        border = if (isSelected) androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)) else null
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.background),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(24.dp)
                )
            }
            Spacer(modifier = Modifier.width(16.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.weight(1f))
            if (isSelected) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
fun CurrencyOptionItem(
    label: String,
    symbol: String,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.1f) else Color.Transparent,
        border = if (isSelected) androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)) else null
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.background),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = symbol,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary
                )
            }
            Spacer(modifier = Modifier.width(16.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.weight(1f))
            if (isSelected) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsTopBar(onBackClick: () -> Unit) {
    CenterAlignedTopAppBar(
        title = {
            Text(
                text = "Settings",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        },
        navigationIcon = {
            IconButton(onClick = onBackClick) {
                Icon(imageVector = Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
        },
        colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
            containerColor = MaterialTheme.colorScheme.background.copy(alpha = 0.9f),
            titleContentColor = MaterialTheme.colorScheme.onBackground
        ),
    )
}

@Composable
fun ProfileHeader(viewModel: SettingsViewModel = hiltViewModel()) {
    val user by viewModel.currentUser.collectAsState()

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth()
    ) {
        UserAvatar(
            avatarId = user?.avatarId ?: 1,
            contentDescription = "Profile Picture",
            modifier = Modifier
                .size(72.dp)
                .clip(CircleShape)
        )

        Spacer(modifier = Modifier.width(16.dp))
        Column {
            Text(
                text = user?.fullName?.takeIf { it.isNotBlank() } ?: "User",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = user?.email ?: "",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}


@Composable
fun SettingsSection(title: String, content: @Composable () -> Unit) {
    Column {
        Text(
            text = title.uppercase(),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 8.dp, bottom = 8.dp)
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerLow)
        ) {
            content()
        }
    }
}

@Composable
fun SettingsItem(
    icon: ImageVector,
    title: String,
    trailingText: String? = null,
    hasToggle: Boolean = false,
    isToggleChecked: Boolean = false,
    onToggleChange: ((Boolean) -> Unit)? = null,
    onClick: () -> Unit = {}
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = !hasToggle) { onClick() }
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Icon Box
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(MaterialTheme.colorScheme.background), // icon-bg-light/dark
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(24.dp)
            )
        }

        Spacer(modifier = Modifier.width(16.dp))

        // Title
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )

        // Trailing Content
        if (hasToggle) {
            Switch(
                checked = isToggleChecked,
                onCheckedChange = onToggleChange,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                    checkedTrackColor = MaterialTheme.colorScheme.primary,
                    uncheckedBorderColor = MaterialTheme.colorScheme.outline,
                    uncheckedThumbColor = MaterialTheme.colorScheme.outline
                ),
                modifier = Modifier.scale(0.8f)
            )
        } else {
            if (trailingText != null) {
                Text(
                    text = trailingText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(end = 8.dp)
                )
            }
            Icon(
                imageVector = Icons.Default.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

// Helper Function
fun getAvatarResource(avatarId: Int): Int {
    return when (avatarId) {
        1 -> R.drawable.avatar_default
        2 -> R.drawable.avatar_female
        3 -> R.drawable.avatar_male
        4 -> R.drawable.avatar_grandpa
        5 -> R.drawable.avatar_girl
        else -> R.drawable.avatar_default
    }
}

/** Settings row: shows the installed version and checks for updates; results show in the top banner. */
@Composable
private fun CheckForUpdatesItem(
    viewModel: com.fintrack.app.presentation.update.AppUpdateViewModel = androidx.hilt.navigation.compose.hiltViewModel()
) {
    val state by viewModel.state.collectAsState()
    val subtitle = when (state) {
        com.fintrack.app.core.update.UpdateState.Checking -> "Checking…"
        is com.fintrack.app.core.update.UpdateState.Downloading -> "Downloading update…"
        else -> "Version ${com.fintrack.app.BuildConfig.VERSION_NAME}"
    }
    com.fintrack.app.core.ui.components.SettingsDetailItem(
        icon = Icons.Default.SystemUpdate,
        title = "Check for updates",
        subtitle = subtitle,
        trailing = com.fintrack.app.core.ui.components.DetailTrailing.None,
        enabled = state != com.fintrack.app.core.update.UpdateState.Checking,
        onClick = { viewModel.checkNow() }
    )
}
