package com.fintrack.app.presentation.settings.recurring

import com.fintrack.app.core.ui.components.AppOptionsSheet
import com.fintrack.app.core.ui.components.SheetOption
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fintrack.app.core.domain.model.RecurringTransaction
import com.fintrack.app.core.domain.model.RecurrenceFrequency
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.*

@Composable
fun RecurringTransactionsScreen(
    onNavigateBack: () -> Unit,
    onNavigateToEditRecurringTransaction: (String) -> Unit,
    viewModel: RecurringTransactionsViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val currency by viewModel.currencyPreference.collectAsStateWithLifecycle()
    var pendingDelete by remember { mutableStateOf<RecurringTransaction?>(null) }

    pendingDelete?.let { toDelete ->
        com.fintrack.app.core.ui.components.AppActionSheet(
            title = "Delete recurring transaction?",
            icon = Icons.Default.Delete,
            heading = toDelete.category,
            message = "It won't repeat any more. Transactions already added stay in your history.",
            tone = com.fintrack.app.core.ui.components.SheetTone.DANGER,
            onDismiss = { pendingDelete = null },
            actions = listOf(
                com.fintrack.app.core.ui.components.SheetAction(
                    "Cancel", com.fintrack.app.core.ui.components.SheetActionKind.SECONDARY
                ) { pendingDelete = null },
                com.fintrack.app.core.ui.components.SheetAction(
                    "Delete", com.fintrack.app.core.ui.components.SheetActionKind.DANGER
                ) {
                    viewModel.deleteRecurringTransaction(toDelete)
                    pendingDelete = null
                }
            )
        )
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            RecurringTransactionsTopBar(onBackClick = onNavigateBack)
        }
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            if (uiState.isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.align(Alignment.Center)
                )
            } else if (uiState.recurringTransactions.isEmpty()) {
                EmptyState(modifier = Modifier.align(Alignment.Center))
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(uiState.recurringTransactions, key = { it.id }) { transaction ->
                        RecurringTransactionItem(
                            transaction = transaction,
                            currencySymbol = currency.symbol,
                            onEdit = {
                                // By row ID: passing the category name opened an empty form
                                onNavigateToEditRecurringTransaction(transaction.id.toString())
                            },
                            onDelete = { pendingDelete = transaction }
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecurringTransactionsTopBar(onBackClick: () -> Unit) {
    CenterAlignedTopAppBar(
        title = {
            Text(
                text = "Recurring Transactions",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        },
        navigationIcon = {
            IconButton(onClick = onBackClick) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back"
                )
            }
        },
        colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
            containerColor = MaterialTheme.colorScheme.background.copy(alpha = 0.9f),
            titleContentColor = MaterialTheme.colorScheme.onBackground
        )
    )
}

@Composable
fun RecurringTransactionItem(
    transaction: RecurringTransaction,
    currencySymbol: String,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val iconName = getCategoryIcon(transaction.category)
    val formattedAmount = com.fintrack.app.core.util.formatMoney(transaction.amount, currencySymbol)
    val frequencyText = formatFrequency(transaction.frequency, transaction.startDate)

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        tonalElevation = 2.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Category Icon
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = iconName,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(28.dp)
                )
            }

            Spacer(modifier = Modifier.width(16.dp))

            // Transaction Details
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = transaction.category,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = formattedAmount,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = frequencyText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            // Dropdown Menu
            Box {
                IconButton(
                    onClick = { expanded = true },
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.MoreVert,
                        contentDescription = "Options",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (expanded) {
                    AppOptionsSheet(
                        title = transaction.notes?.takeIf { it.isNotBlank() } ?: transaction.category,
                        subtitle = formattedAmount,
                        options = listOf(
                            SheetOption("Edit", Icons.Default.Edit, "Change the amount, category or schedule") { onEdit() },
                            SheetOption("Delete", Icons.Outlined.DeleteOutline, "Stops future entries; past ones stay", danger = true) { onDelete() }
                        ),
                        onDismiss = { expanded = false }
                    )
                }
            }
        }
    }
}

@Composable
fun EmptyState(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(96.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.Receipt,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(48.dp)
            )
        }

        Spacer(modifier = Modifier.height(24.dp))

        Text(
            text = "No Recurring Transactions",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = "You haven't set up any recurring transactions yet. Add them from the transaction screen.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp)
        )
    }
}

// Helper Functions
private fun getCategoryIcon(category: String): androidx.compose.ui.graphics.vector.ImageVector {
    return when (category.lowercase()) {
        "rent" -> Icons.Default.House
        "netflix", "tv", "entertainment" -> Icons.Default.Tv
        "spotify", "music" -> Icons.Default.MusicNote
        "car insurance", "insurance" -> Icons.Default.DirectionsCar
        "food" -> Icons.Default.Restaurant
        "transport" -> Icons.Default.DirectionsBus
        else -> Icons.Default.Receipt
    }
}

private fun formatFrequency(frequency: RecurrenceFrequency, startDate: Long): String {
    val frequencyText = when (frequency) {
        RecurrenceFrequency.DAILY -> "Daily"
        RecurrenceFrequency.WEEKLY -> "Weekly"
        RecurrenceFrequency.MONTHLY -> "Monthly"
        RecurrenceFrequency.YEARLY -> "Yearly"
    }

    val dateFormat = SimpleDateFormat("MMM dd", Locale.getDefault())
    val dateText = dateFormat.format(Date(startDate))

    return "$frequencyText, due $dateText"
}
