package com.fintrack.app.presentation.home


import com.fintrack.app.core.ui.components.UserAvatar
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush.Companion.linearGradient
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.fintrack.app.core.util.formatMoney
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import com.fintrack.app.presentation.navigation.AppRoutes
import com.fintrack.app.presentation.navigation.BottomNavItem
import com.fintrack.app.core.ui.components.SyncStatusOverlay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    navController: NavController,
    paddingValues: PaddingValues, // These usually come from Scaffold
    onOpenDrawer: () -> Unit = {},
    viewModel: HomeViewModel = hiltViewModel()
) {
    val recentTransactions by viewModel.recentTransactions.collectAsState()
    val spendingCategories by viewModel.spendingCategories.collectAsState()
    val currentUser by viewModel.currentUser.collectAsState()
    val currency by viewModel.currencyPreference.collectAsState()
    val weeklySpending by viewModel.weeklySpending.collectAsState()
    val syncStatus by viewModel.syncStatus.collectAsState()
    val canSync by viewModel.canSync.collectAsState()

    // Switch to the Transactions bottom-nav tab (same behaviour as tapping the tab itself)
    val navigateToTransactions: () -> Unit = {
        navController.navigate(BottomNavItem.Transactions.route) {
            navController.graph.startDestinationRoute?.let { route ->
                popUpTo(route) {
                    saveState = true
                }
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    // Root Box is essential for Overlay behavior
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // LAYER 1: Main Content
        val content: @Composable () -> Unit = {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues) // Apply Scaffold padding here
                    .padding(horizontal = 20.dp),
                contentPadding = PaddingValues(bottom = 96.dp) // room to scroll the last row clear of the + button
            ) {
                // REMOVED: SyncStatusBanner from here (item block deleted)

                item {
                    HomeHeader(
                        user = currentUser,
                        onProfileClick = onOpenDrawer,
                        onNotificationClick = { navController.navigate(AppRoutes.Notifications.route) }
                    )
                }

                item {
                    WeeklySpendingCard(
                        amountSpent = weeklySpending.first,
                        lastWeekSpent = weeklySpending.second,
                        currencySymbol = currency.symbol,
                        onClick = navigateToTransactions
                    )
                }

                item {
                    SpendingSection(
                        categories = spendingCategories,
                        isEmpty = spendingCategories.isEmpty()
                    )
                }

                item {
                    TransactionsSection(
                        transactions = recentTransactions,
                        currencySymbol = currency.symbol,
                        onViewAllClick = navigateToTransactions,
                        onTransactionClick = { id ->
                            navController.navigate(AppRoutes.ManageTransaction.createRoute(id))
                        }
                    )
                }
            }
        }

        // Pull-to-refresh syncs with the cloud, so it's only offered when sync is on
        if (canSync) {
            PullToRefreshBox(
                isRefreshing = syncStatus is SyncStatus.Syncing,
                onRefresh = { viewModel.triggerManualSync() },
                modifier = Modifier.align(Alignment.TopCenter)
            ) { content() }
        } else {
            Box(modifier = Modifier.align(Alignment.TopCenter)) { content() }
        }

        // LAYER 2: Overlay Banner
        // We place it at the top. It is NOT inside the LazyColumn.
        // It ignores paddingValues.top so it can slide in from the very edge of the screen.
        SyncStatusOverlay(
            status = syncStatus,
            modifier = Modifier.align(Alignment.TopCenter)
        )
    }
}



@Composable
fun HomeHeader(
    user: UserUiModel?,
    onProfileClick: () -> Unit,
    onNotificationClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 24.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {

            // Clickable avatar
            UserAvatar(
                avatarId = user?.avatarId ?: 1,
                contentDescription = "Open profile menu",
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .clickable { onProfileClick() }
            )

            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(
                    text = "Welcome back,",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = user?.let { u -> u.fullName.takeIf { it.isNotBlank() }?.substringBefore(" ") ?: "User" } ?: "Loading...",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }
        }
        IconButton(
            onClick = onNotificationClick,
            modifier = Modifier
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceContainerLow)
        ) {
            Icon(
                imageVector = Icons.Default.Notifications,
                contentDescription = "Notifications",
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun WeeklySpendingCard(
    amountSpent: Double,
    lastWeekSpent: Double,
    currencySymbol: String,
    onClick: () -> Unit = {}
) {
    val difference = amountSpent - lastWeekSpent
    val percentageChange = if (lastWeekSpent > 0) {
        ((difference / lastWeekSpent) * 100).toInt()
    } else 0
    val isUp = difference > 0

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp)
    ) {
        Card(
            onClick = onClick,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(
                containerColor = Color.Transparent
            ),
            elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        brush = linearGradient(
                            // Slightly deeper than the original #5B7FFF -> #9B59B6 so white text
                            // keeps at least 4.5:1 contrast across the whole gradient
                            colors = listOf(
                                Color(0xFF3F5FE0),
                                Color(0xFF8E44AD)
                            ),
                            start = androidx.compose.ui.geometry.Offset(0f, 0f),
                            end = androidx.compose.ui.geometry.Offset(1000f, 1000f)
                        )
                    )
            ) {
                Box(
                    modifier = Modifier
                        .size(128.dp)
                        .offset(x = 250.dp, y = (-48).dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.1f))
                )

                Box(
                    modifier = Modifier
                        .size(160.dp)
                        .offset(x = (-32).dp, y = 100.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.1f))
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp)
                ) {
                    Text(
                        text = "Weekly Spending",
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium,
                        color = Color.White.copy(alpha = 0.9f)
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    Row(
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = currencySymbol,
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Text(
                            text = formatMoney(amountSpent, currencySymbol).removePrefix("$currencySymbol "),
                            style = MaterialTheme.typography.displayMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            lineHeight = 48.sp
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "vs. last week (${formatMoney(lastWeekSpent, currencySymbol)})",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Medium,
                            color = Color.White.copy(alpha = 0.9f)
                        )

                        // No % change without a previous week to compare against (it read "0%")
                        if (lastWeekSpent > 0) Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color.Black.copy(alpha = 0.22f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Icon(
                                    imageVector = if (isUp) Icons.Default.ArrowUpward else Icons.Default.ArrowDownward,
                                    contentDescription = if (isUp) "Up" else "Down",
                                    // White: the pink/mint tints were ~2:1 on the lilac badge
                                    tint = Color.White,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = "${kotlin.math.abs(percentageChange)}%",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color.White
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SpendingSection(
    categories: List<SpendingCategoryUiModel>,
    isEmpty: Boolean
) {
    Column(modifier = Modifier.padding(top = 28.dp)) {
        SectionHeader(title = "Spending", onViewAllClick = null)

        if (isEmpty) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(200.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Receipt,
                        contentDescription = null,
                        modifier = Modifier.size(48.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "No spending data this month",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            // Plain rows, not a fixed-height lazy grid: nested in the LazyColumn, the grid
            // clipped its content and needed its own inner scroll
            Column(
                modifier = Modifier.padding(top = 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                categories.chunked(2).forEach { rowItems ->
                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        rowItems.forEach { category ->
                            Box(modifier = Modifier.weight(1f)) { SpendingItem(category) }
                        }
                        if (rowItems.size == 1) Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
fun SpendingItem(category: SpendingCategoryUiModel) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
    ) {
        // Stacked, not icon-beside-text: in a half-width card the side-by-side layout left the
        // amount ~75dp and cut it to "Ksh 1,…" (worse with a larger system font)
        Column(modifier = Modifier.padding(16.dp)) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(category.color.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = category.icon,
                    contentDescription = null, // the name is right below it
                    tint = category.color,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = category.name,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            // Never ellipsize a money amount: wrap instead so every digit stays visible
            Text(
                text = category.amount,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 2
            )
        }
    }
}

@Composable
fun TransactionsSection(
    transactions: List<TransactionUiModel>,
    currencySymbol: String,
    onViewAllClick: (() -> Unit)?,
    onTransactionClick: (String) -> Unit = {}
) {
    Column(modifier = Modifier.padding(top = 28.dp)) {
        SectionHeader(
            title = "Recent Transactions",
            onViewAllClick = onViewAllClick.takeIf { transactions.isNotEmpty() }
        )
        Spacer(modifier = Modifier.height(16.dp))
        if (transactions.isEmpty()) {
            Text(
                text = "No transactions yet. Tap + to add your first one.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 24.dp)
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            transactions.forEach { transaction ->
                TransactionItem(transaction, currencySymbol, onClick = { onTransactionClick(transaction.id) })
            }
        }
    }
}

@Composable
fun TransactionItem(transaction: TransactionUiModel, currencySymbol: String, onClick: () -> Unit = {}) {
    val amountColor = if (transaction.amount > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
    val amountString = formatMoney(transaction.amount, currencySymbol, signed = true)

    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(amountColor.copy(alpha = 0.1f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = transaction.icon,
                    contentDescription = null, // the name is right next to it
                    tint = amountColor
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = transaction.name,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = transaction.date,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = amountString,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Bold,
                color = amountColor
            )
        }
    }
}

@Composable
fun SectionHeader(title: String, onViewAllClick: (() -> Unit)?) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground
        )
        if (onViewAllClick != null) {
            // A real button: 48dp touch target and announced as a button by TalkBack
            TextButton(onClick = onViewAllClick) {
                Text("View All", fontWeight = FontWeight.Medium)
            }
        }
    }
}

@Composable
fun ProfileDrawerContent(
    user: UserUiModel?,
    onCloseDrawer: () -> Unit,
    onNavigateToProfile: () -> Unit,
    onNavigateToSettings: () -> Unit
) {
    ModalDrawerSheet(
        modifier = Modifier.width(280.dp),
        drawerContainerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier.fillMaxHeight()
        ) {
            // Profile Header
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceContainerLow)
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Large Avatar with border
                Box {
                    UserAvatar(
                        avatarId = user?.avatarId ?: 1,
                        contentDescription = null, // decorative: the name follows
                        modifier = Modifier
                            .size(96.dp)
                            .clip(CircleShape)
                            .border(4.dp, MaterialTheme.colorScheme.primary, CircleShape)
                            .padding(4.dp)
                    )
                }
                
                Spacer(modifier = Modifier.height(16.dp))
                
                Text(
                    text = user?.fullName?.takeIf { it.isNotBlank() } ?: "User",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                
                // Phone-only profiles have no email: show nothing rather than a fake address
                user?.email?.takeIf { it.isNotBlank() }?.let { email ->
                    Text(
                        text = email,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            
            HorizontalDivider()
            
            // Menu Items
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(vertical = 8.dp)
            ) {
                DrawerMenuItem(
                    icon = Icons.Default.Person,
                    text = "My Profile",
                    onClick = onNavigateToProfile
                )
                
                DrawerMenuItem(
                    icon = Icons.Default.Settings,
                    text = "Settings",
                    onClick = onNavigateToSettings
                )
            }
        }
    }
}

@Composable
fun DrawerMenuItem(
    icon: ImageVector,
    text: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null, // the label is read instead
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(24.dp)
        )
        Spacer(modifier = Modifier.width(20.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
