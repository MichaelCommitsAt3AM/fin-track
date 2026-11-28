package com.fintrack.app.presentation.goals.saving

import com.fintrack.app.core.ui.components.AppSheet
import androidx.compose.ui.focus.focusRequester
import com.fintrack.app.core.ui.components.AppOptionsSheet
import com.fintrack.app.core.ui.components.SheetOption
import com.fintrack.app.core.ui.components.AppConfirmSheet
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.fintrack.app.core.domain.model.Currency
import java.text.SimpleDateFormat
import java.util.*

// Mock data class removed - using GoalUtils models
import com.fintrack.app.presentation.goals.SavingGoal
import com.fintrack.app.presentation.goals.saving.SavingViewModel
import com.fintrack.app.presentation.goals.UiContribution
import com.fintrack.app.presentation.goals.toUiModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ManageSavingScreen(
    savingId: String,
    onNavigateBack: () -> Unit,
    onEdit: () -> Unit = {},
    viewModel: SavingViewModel = hiltViewModel()
) {
    val domainSaving by viewModel.currentSaving.collectAsState()
    val domainContributions by viewModel.contributions.collectAsState()
    val currency by viewModel.currencyPreference.collectAsState()
    
    // Map domain model to UI model
    val saving = domainSaving?.toUiModel(domainContributions)
    
    // Load saving data when screen opens
    LaunchedEffect(savingId) {
        viewModel.loadSaving(savingId)
    }
    
    // Mock data for preview - will be replaced by actual saving
    val mockSaving = remember {
        when (savingId) {
            "laptop" -> SavingGoal(
                id = "laptop",
                title = "New Laptop",
                targetAmount = 2000.0,
                currentAmount = 1200.0,
                targetDate = System.currentTimeMillis() + 60L * 24 * 60 * 60 * 1000, // 60 days
                icon = Icons.Default.Computer,
                color = Color(0xFF10B981),
                contributions = listOf(
                    UiContribution(
                        "1",
                        500.0,
                        System.currentTimeMillis() - 30L * 24 * 60 * 60 * 1000,
                        "Initial deposit"
                    ),
                    UiContribution(
                        "2",
                        300.0,
                        System.currentTimeMillis() - 20L * 24 * 60 * 60 * 1000
                    ),
                    UiContribution(
                        "3",
                        200.0,
                        System.currentTimeMillis() - 10L * 24 * 60 * 60 * 1000,
                        "Bonus money"
                    ),
                    UiContribution(
                        "4",
                        200.0,
                        System.currentTimeMillis() - 2L * 24 * 60 * 60 * 1000
                    )
                )
            )
            "vacation" -> SavingGoal(
                id = "vacation",
                title = "Vacation",
                targetAmount = 3500.0,
                currentAmount = 875.0,
                targetDate = System.currentTimeMillis() + 90L * 24 * 60 * 60 * 1000,
                icon = Icons.Default.BeachAccess,
                color = Color(0xFF3B82F6),
                contributions = listOf(
                    UiContribution(
                        "1",
                        500.0,
                        System.currentTimeMillis() - 45L * 24 * 60 * 60 * 1000
                    ),
                    UiContribution(
                        "2",
                        375.0,
                        System.currentTimeMillis() - 15L * 24 * 60 * 60 * 1000
                    )
                )
            )
            else -> SavingGoal(
                id = "emergency",
                title = "Emergency Fund",
                targetAmount = 10000.0,
                currentAmount = 8000.0,
                targetDate = System.currentTimeMillis() + 120L * 24 * 60 * 60 * 1000,
                icon = Icons.Default.HealthAndSafety,
                color = Color(0xFFA855F7),
                contributions = listOf(
                    UiContribution(
                        "1",
                        5000.0,
                        System.currentTimeMillis() - 90L * 24 * 60 * 60 * 1000,
                        "Starting fund"
                    ),
                    UiContribution(
                        "2",
                        1500.0,
                        System.currentTimeMillis() - 60L * 24 * 60 * 60 * 1000
                    ),
                    UiContribution(
                        "3",
                        1000.0,
                        System.currentTimeMillis() - 30L * 24 * 60 * 60 * 1000
                    ),
                    UiContribution(
                        "4",
                        500.0,
                        System.currentTimeMillis() - 5L * 24 * 60 * 60 * 1000
                    )
                )
            )
        }
    }
    
    // Use actual saving or mock for safety
    val displaySaving = saving ?: mockSaving
    val displayContributions = displaySaving.contributions

    var showContributionDialog by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var showMenu by remember { mutableStateOf(false) }

    val percentage = (displaySaving.currentAmount / displaySaving.targetAmount).toFloat().coerceIn(0f, 1f)

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            CenterAlignedTopAppBar(
                title = { 
                    Text(
                        displaySaving.title,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    ) 
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                },
                actions = {
                    Box {
                        IconButton(onClick = { showMenu = true }) {
                            Icon(Icons.Default.MoreVert, contentDescription = "More")
                        }
                        if (showMenu) {
                            AppOptionsSheet(
                                title = "Goal options",
                                options = listOf(
                                SheetOption("Edit goal", Icons.Default.Edit, "Change the name, target or deadline") { onEdit() },
                                SheetOption("Delete goal", Icons.Outlined.DeleteOutline, danger = true) { showDeleteDialog = true }
                                ),
                                onDismiss = { showMenu = false }
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
            contentPadding = PaddingValues(vertical = 24.dp)
        ) {
            // Hero Section - Circular Progress
            item {
                SavingProgressHero(
                    saving = displaySaving,
                    percentage = percentage,
                    currency = currency
                )
            }

            // Quick Stats Cards
            item {
                QuickStatsRow(saving = displaySaving, percentage = percentage, currency = currency)
            }

            // Add Contribution Button
            item {
                Button(
                    onClick = { showContributionDialog = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = displaySaving.color
                    ),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        "Add Contribution",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            // Contribution History Section
            item {
                Text(
                    text = "Contribution History",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }

            items(displayContributions.sortedByDescending { it.date }) { contribution ->
                ContributionHistoryItem(contribution = contribution, currency = currency)
            }

            // Empty state if no contributions
            if (displayContributions.isEmpty()) {
                item {
                    EmptyContributionState()
                }
            }
        }
    }

    // Contribution Dialog
    if (showContributionDialog) {
        AddContributionDialog(
            onDismiss = { showContributionDialog = false },
            onConfirm = { amount, note ->
                viewModel.addContribution(savingId, amount, note)
                showContributionDialog = false
            },
            color = displaySaving.color,
            currency = currency
        )
    }

    // Delete Confirmation Dialog
    if (showDeleteDialog) {
        AppConfirmSheet(
            title = "Delete this goal?",
            message = "\"${displaySaving.title}\" and its contributions will be removed. This can't be undone.",
            confirmLabel = "Delete",
            onConfirm = { viewModel.deleteSaving(savingId); onNavigateBack() },
            onDismiss = { showDeleteDialog = false }
        )
    }
}

@Composable
fun SavingProgressHero(
    saving: SavingGoal,
    percentage: Float,
    currency: Currency
) {
    val animatedProgress = remember { Animatable(0f) }

    LaunchedEffect(percentage) {
        animatedProgress.animateTo(
            targetValue = percentage,
            animationSpec = tween(durationMillis = 1000, easing = LinearEasing)
        )
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        border = BorderStroke(
            1.dp,
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f)
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(200.dp)
            ) {
                // Background circle (theme colours resolved here: Canvas draw blocks aren't composable)
                val ringTrackColor = MaterialTheme.colorScheme.outlineVariant
                val ringProgressColor = MaterialTheme.colorScheme.primary
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawCircle(
                        color = ringTrackColor,
                        style = Stroke(width = 20.dp.toPx(), cap = StrokeCap.Round)
                    )
                }

                // Progress circle
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawArc(
                        color = saving.color,
                        startAngle = -90f,
                        sweepAngle = 360f * animatedProgress.value,
                        useCenter = false,
                        style = Stroke(width = 20.dp.toPx(), cap = StrokeCap.Round)
                    )
                }

                // Center content
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = saving.icon,
                        contentDescription = null,
                        tint = saving.color,
                        modifier = Modifier.size(48.dp)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "${(percentage * 100).toInt()}%",
                        fontSize = 32.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Complete",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Amount display
            Text(
                text = "${com.fintrack.app.core.util.formatMoney(saving.currentAmount, currency.symbol)}",
                fontSize = 36.sp,
                fontWeight = FontWeight.Bold,
                color = saving.color
            )
            Text(
                text = "of ${com.fintrack.app.core.util.formatMoney(saving.targetAmount, currency.symbol)}",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun QuickStatsRow(saving: SavingGoal, percentage: Float, currency: Currency) {
    val remaining = saving.targetAmount - saving.currentAmount
    val dateFormat = SimpleDateFormat("MMM dd, yyyy", Locale.getDefault())

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        StatCard(
            modifier = Modifier.weight(1f),
            icon = Icons.Default.CalendarToday,
            label = "Deadline",
            value = dateFormat.format(Date(saving.targetDate)),
            color = Color(0xFF6366F1)
        )
        StatCard(
            modifier = Modifier.weight(1f),
            icon = Icons.Default.TrendingUp,
            label = "Remaining",
            value = "${com.fintrack.app.core.util.formatMoney(remaining, currency.symbol)}",
            color = Color(0xFFF59E0B)
        )
    }
}

@Composable
fun StatCard(
    modifier: Modifier = Modifier,
    icon: ImageVector,
    label: String,
    value: String,
    color: Color
) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        border = BorderStroke(
            1.dp,
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f)
        )
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(color.copy(alpha = 0.1f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = color,
                    modifier = Modifier.size(18.dp)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
fun ContributionHistoryItem(contribution: UiContribution, currency: Currency) {
    val dateFormat = SimpleDateFormat("MMM dd, yyyy", Locale.getDefault())

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        border = BorderStroke(
            1.dp,
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f)
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.1f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Column {
                    Text(
                        text = if (contribution.note.isNotEmpty()) contribution.note else "Contribution",
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = dateFormat.format(Date(contribution.date)),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Text(
                text = "+${com.fintrack.app.core.util.formatMoney(contribution.amount, currency.symbol)}",
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                style = MaterialTheme.typography.bodyLarge
            )
        }
    }
}

@Composable
fun EmptyContributionState() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = Icons.Default.AccountBalance,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
            modifier = Modifier.size(64.dp)
        )
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = "No contributions yet",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = FontWeight.Medium
        )
        Text(
            text = "Start saving by adding your first contribution",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
            textAlign = TextAlign.Center
        )
    }
}

@Composable
fun AddContributionDialog(
    onDismiss: () -> Unit,
    onConfirm: (amount: Double, note: String) -> Unit,
    color: Color,
    currency: Currency
) {
    var amount by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }

    val amountFocus = remember { androidx.compose.ui.focus.FocusRequester() }
    // Open with the keyboard up on the amount field
    LaunchedEffect(Unit) { amountFocus.requestFocus() }
    AppSheet(
        onDismiss = onDismiss,
        title = "Add a contribution",
        subtitle = "Money you've put toward this goal",
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedTextField(
                value = amount,
                onValueChange = {
                    if (it.matches(Regex("""^\d*\.?\d{0,2}$"""))) {
                        amount = it
                    }
                },
                label = { Text("Amount") },
                leadingIcon = { Text(currency.symbol, fontWeight = FontWeight.Bold) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = androidx.compose.ui.text.input.ImeAction.Next),
                singleLine = true,
                modifier = Modifier.fillMaxWidth().focusRequester(amountFocus),
                shape = RoundedCornerShape(12.dp)
            )
            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text("Note (optional)") },
                leadingIcon = { Icon(Icons.Default.Description, contentDescription = null) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = androidx.compose.ui.text.input.KeyboardCapitalization.Sentences),
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            )
        }
        Spacer(modifier = Modifier.height(24.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(
                onClick = onDismiss,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1f).heightIn(min = 52.dp)
            ) { Text("Cancel") }
            Button(
                onClick = {
                    val value = amount.toDoubleOrNull()
                    if (value != null && value > 0) onConfirm(value, note.trim())
                },
                enabled = (amount.toDoubleOrNull() ?: 0.0) > 0,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = color),
                modifier = Modifier.weight(1f).heightIn(min = 52.dp)
            ) { Text("Add", fontWeight = FontWeight.Bold) }
        }
    }
}
