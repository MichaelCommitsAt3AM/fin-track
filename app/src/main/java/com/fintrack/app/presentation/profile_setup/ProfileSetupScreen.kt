package com.fintrack.app.presentation.profile_setup

import com.fintrack.app.core.ui.components.AppSelectField
import com.fintrack.app.core.ui.components.AppSelectSheet
import com.fintrack.app.core.ui.components.SelectOption
import android.Manifest
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileSetupScreen(
    onNavigateToHome: () -> Unit,
    viewModel: ProfileSetupViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    var showAvatarPicker by remember { mutableStateOf(false) }

    if (showAvatarPicker) {
        com.fintrack.app.presentation.settings.profile.AvatarPickerDialog(
            availableAvatars = com.fintrack.app.presentation.settings.profile.ProfileUiState().availableAvatars,
            selectedAvatarId = state.avatarId,
            onAvatarSelected = {
                viewModel.onEvent(ProfileSetupUiEvent.OnAvatarChange(it))
                showAvatarPicker = false
            },
            onDismiss = { showAvatarPicker = false }
        )
    }

    // Notification permission launcher for Android 13+
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            Toast.makeText(context, "Notifications enabled", Toast.LENGTH_SHORT).show()
        }
        // Navigate regardless of permission result
        onNavigateToHome()
    }

    // Listen for events
    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is ProfileSetupEvent.NavigateToHome -> {
                    // Request notification permission before navigating
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        onNavigateToHome()
                    }
                }
                is ProfileSetupEvent.ShowError -> {
                    Toast.makeText(context, event.message, Toast.LENGTH_SHORT).show()
                }
                is ProfileSetupEvent.ShowSuccess -> {
                    Toast.makeText(context, event.message, Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    Text(
                        "Profile Setup",
                        fontWeight = FontWeight.Bold
                    )
                },
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .imePadding()
                // Scrolls so the buttons stay reachable with the keyboard open on small phones
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top spacer
            Spacer(modifier = Modifier.height(32.dp))

            // Main content
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(24.dp)
            ) {
                // Avatar Section
                Box(
                    modifier = Modifier.size(128.dp),
                    contentAlignment = Alignment.BottomEnd
                ) {
                    // Avatar: the app's built-in set (the old photo upload buttons did nothing)
                    com.fintrack.app.core.ui.components.UserAvatar(
                        avatarId = state.avatarId,
                        contentDescription = "Profile picture",
                        modifier = Modifier
                            .size(128.dp)
                            .clip(CircleShape)
                            .clickable { showAvatarPicker = true }
                    )

                    FloatingActionButton(
                        onClick = { showAvatarPicker = true },
                        modifier = Modifier.size(40.dp),
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ) {
                        Icon(
                            Icons.Default.Edit,
                            contentDescription = "Choose avatar",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Full Name Field
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "Full Name",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                    OutlinedTextField(
                        value = state.fullName,
                        onValueChange = { viewModel.onEvent(ProfileSetupUiEvent.OnFullNameChange(it)) },
                        placeholder = {
                            Text(
                                "Enter your full name",
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer
                        ),
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                            capitalization = androidx.compose.ui.text.input.KeyboardCapitalization.Words,
                            imeAction = androidx.compose.ui.text.input.ImeAction.Done
                        )
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Currency Selection
                if (state.isCurrencySelectionEnabled) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "Preferred Currency",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(bottom = 8.dp)
                        )

                        var expanded by remember { mutableStateOf(false) }

                        AppSelectField(
                            value = "${state.selectedCurrency.label} (${state.selectedCurrency.symbol})",
                            placeholder = "Select currency",
                            onClick = { expanded = true },
                            contentDescription = "Preferred currency"
                        )
                        if (expanded) {
                            AppSelectSheet(
                                title = "Preferred currency",
                                options = com.fintrack.app.core.domain.model.Currency.entries.map { SelectOption(it, it.label, description = it.symbol) },
                                selected = state.selectedCurrency,
                                onSelect = { viewModel.onEvent(ProfileSetupUiEvent.OnCurrencyChange(it)) },
                                onDismiss = { expanded = false },
                                emptyText = "No currencies",
                            )
                        }
                    }
                }
            }

            // Bottom Buttons
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Complete Setup Button
                Button(
                    onClick = { viewModel.onEvent(ProfileSetupUiEvent.OnCompleteSetup) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                    enabled = !state.isLoading
                ) {
                    if (state.isLoading) {
                        CircularProgressIndicator(
                            color = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(24.dp)
                        )
                    } else {
                        Text(
                            "Complete Setup",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                // Skip Button
                TextButton(
                    onClick = { viewModel.onEvent(ProfileSetupUiEvent.OnSkip) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp),
                    enabled = !state.isLoading
                ) {
                    Text(
                        "Skip for now",
                        fontSize = 16.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
