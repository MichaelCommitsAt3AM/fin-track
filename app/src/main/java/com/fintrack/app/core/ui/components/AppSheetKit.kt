package com.fintrack.app.core.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

/*
 * Bottom sheets that replace the app's centered dialogs and drop-down menus:
 *  - AppSheet: the base container (drag handle, title, optional subtitle, scrolls)
 *  - AppOptionsSheet: replaces "⋮" overflow menus; large rows with icon, label, description
 *  - AppConfirmSheet: replaces "Delete …?" alert dialogs
 *  - AppSelectField + AppSelectSheet: replace form drop-downs (category, payment method,
 *    currency…); long lists get a search box
 *
 * Sheets sit at the bottom where the thumb is, and give each choice a 56dp+ row instead of
 * a small floating menu.
 */

/** Hides the sheet with its slide-down animation, then runs [then]. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun rememberSheetCloser(sheetState: SheetState, onDismiss: () -> Unit): (then: () -> Unit) -> Unit {
    val scope = rememberCoroutineScope()
    return remember(sheetState, onDismiss) {
        { then ->
            scope.launch { sheetState.hide() }.invokeOnCompletion {
                onDismiss()
                then()
            }
        }
    }
}

/** Base bottom sheet in the app's style. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppSheet(
    onDismiss: () -> Unit,
    title: String? = null,
    subtitle: String? = null,
    scrollable: Boolean = true,
    content: @Composable ColumnScope.() -> Unit
) = AppSheet(
    onDismiss = onDismiss,
    sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    title = title,
    subtitle = subtitle,
    scrollable = scrollable,
    content = content
)

/** [AppSheet] with a caller-held state, so the sheet can animate closed before an action runs. */
@ExperimentalMaterial3Api
@Composable
internal fun AppSheet(
    onDismiss: () -> Unit,
    sheetState: SheetState,
    title: String? = null,
    subtitle: String? = null,
    scrollable: Boolean = true,
    content: @Composable ColumnScope.() -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        contentColor = MaterialTheme.colorScheme.onSurface,
        dragHandle = { BottomSheetDefaults.DragHandle() }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (scrollable) Modifier.verticalScroll(rememberScrollState()) else Modifier)
                .imePadding()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp)
        ) {
            if (title != null) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 8.dp)
                )
                if (subtitle != null) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
            content()
        }
    }
}

// ---------------------------------------------------------------- row colours

/*
 * Rows sit one step lighter than the sheet (same blue-grey family in dark mode), so they read
 * as raised cards rather than dark holes. Borders are a faint hairline; the selected row gets
 * a soft primary tint and outline instead of a solid neon border.
 */
@Composable private fun rowColor() = MaterialTheme.colorScheme.surfaceContainerHigh
@Composable private fun rowBorder() = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)
@Composable private fun selectedRowColor() =
    MaterialTheme.colorScheme.primary.copy(alpha = 0.10f).compositeOver(rowColor())
@Composable private fun selectedRowBorder() = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)

// ---------------------------------------------------------------- options (overflow menus)

data class SheetOption(
    val label: String,
    val icon: ImageVector,
    val description: String? = null,
    val danger: Boolean = false,
    val onClick: () -> Unit
)

/**
 * Replaces a "⋮" drop-down menu. Regular options are grouped in one card, destructive ones in
 * a separate card below so they're harder to hit by mistake.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppOptionsSheet(
    title: String,
    options: List<SheetOption>,
    onDismiss: () -> Unit,
    subtitle: String? = null
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val close = rememberSheetCloser(sheetState, onDismiss)
    AppSheet(onDismiss = onDismiss, title = title, subtitle = subtitle, sheetState = sheetState) {
        // Each option is its own bordered card; destructive ones go last, after a gap, with a
        // red-tinted border so they're harder to hit by mistake
        val (danger, regular) = options.partition { it.danger }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            regular.forEach { option -> OptionCard(option) { close(option.onClick) } }
            if (danger.isNotEmpty() && regular.isNotEmpty()) Spacer(modifier = Modifier.height(4.dp))
            danger.forEach { option -> OptionCard(option) { close(option.onClick) } }
        }
    }
}

@Composable
private fun OptionCard(option: SheetOption, onClick: () -> Unit) {
    val borderColor = if (option.danger) MaterialTheme.colorScheme.error.copy(alpha = 0.3f) else rowBorder()
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = rowColor(),
        border = androidx.compose.foundation.BorderStroke(1.dp, borderColor),
        modifier = Modifier.fillMaxWidth()
    ) {
        OptionRow(option, onClick)
    }
}

@Composable
private fun OptionRow(option: SheetOption, onClick: () -> Unit) {
    val accent = if (option.danger) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(accent.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(option.icon, contentDescription = null, tint = accent, modifier = Modifier.size(22.dp))
        }
        Spacer(modifier = Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = option.label,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = if (option.danger) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
            )
            if (option.description != null) {
                Text(
                    text = option.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

// ---------------------------------------------------------------- confirmation

/**
 * Replaces a confirmation alert dialog: icon, title, message, then Cancel and the action side
 * by side at thumb height. [danger] colours the icon and button red.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppConfirmSheet(
    title: String,
    message: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    icon: ImageVector = Icons.Outlined.DeleteOutline,
    danger: Boolean = true,
    dismissLabel: String = "Cancel"
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val close = rememberSheetCloser(sheetState, onDismiss)
    val accent = if (danger) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
    AppSheet(onDismiss = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(32.dp))
            }
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(28.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = { close {} },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f).heightIn(min = 52.dp)
                ) { Text(dismissLabel) }
                Button(
                    onClick = { close(onConfirm) },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accent,
                        contentColor = if (danger) MaterialTheme.colorScheme.onError else MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier.weight(1f).heightIn(min = 52.dp)
                ) { Text(confirmLabel, fontWeight = FontWeight.Bold) }
            }
        }
    }
}

// ---------------------------------------------------------------- selection (form drop-downs)

/** Looks like the app's text fields; tapping it opens a selection sheet. */
@Composable
fun AppSelectField(
    value: String?,
    placeholder: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leadingIcon: ImageVector? = null,
    contentDescription: String? = null
) {
    val shape = RoundedCornerShape(12.dp)
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .then(
                if (contentDescription != null)
                    Modifier.semantics { this.contentDescription = contentDescription }
                else Modifier
            )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (leadingIcon != null) {
                Icon(leadingIcon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(modifier = Modifier.width(12.dp))
            }
            Text(
                text = value ?: placeholder,
                style = MaterialTheme.typography.bodyLarge,
                color = when {
                    !enabled -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                    value == null -> MaterialTheme.colorScheme.onSurfaceVariant
                    else -> MaterialTheme.colorScheme.onSurface
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Icon(
                Icons.Default.ExpandMore,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

data class SelectOption<T>(
    val value: T,
    val label: String,
    val icon: ImageVector? = null,
    val iconTint: Color? = null,
    val description: String? = null
)

/**
 * Pick one value from a list. Shows a search box once there are more than [searchThreshold]
 * options. [addLabel] adds an "Add new …" row at the end (e.g. "Add new category").
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun <T> AppSelectSheet(
    title: String,
    options: List<SelectOption<T>>,
    selected: T?,
    onSelect: (T) -> Unit,
    onDismiss: () -> Unit,
    emptyText: String = "Nothing here yet",
    addLabel: String? = null,
    onAdd: (() -> Unit)? = null,
    searchThreshold: Int = 8
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val close = rememberSheetCloser(sheetState, onDismiss)
    var query by remember { mutableStateOf("") }
    val shown = remember(options, query) {
        if (query.isBlank()) options else options.filter { it.label.contains(query.trim(), ignoreCase = true) }
    }

    AppSheet(onDismiss = onDismiss, title = title, sheetState = sheetState, scrollable = false) {
        if (options.size > searchThreshold) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Search") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = rowColor(),
                    unfocusedContainerColor = rowColor(),
                    unfocusedBorderColor = rowBorder()
                ),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(12.dp))
        }

        // Lazy list with a height cap so long category lists scroll inside the sheet
        LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 480.dp)) {
            if (shown.isEmpty()) {
                item {
                    Text(
                        text = if (query.isBlank()) emptyText else "No matches for \"${query.trim()}\"",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 16.dp)
                    )
                }
            }
            items(shown, key = { it.label }) { option ->
                val isSelected = option.value == selected
                val rowShape = RoundedCornerShape(12.dp)
                Row(
                    modifier = Modifier
                        .padding(vertical = 4.dp)
                        .fillMaxWidth()
                        .clip(rowShape)
                        .background(if (isSelected) selectedRowColor() else rowColor())
                        // Each option is its own card with a hairline border; selected = soft green
                        .border(1.dp, if (isSelected) selectedRowBorder() else rowBorder(), rowShape)
                        .clickable(role = Role.RadioButton) { close { onSelect(option.value) } }
                        .heightIn(min = 56.dp)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (option.icon != null) {
                        val tint = option.iconTint ?: MaterialTheme.colorScheme.primary
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(tint.copy(alpha = 0.12f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(option.icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
                        }
                        Spacer(modifier = Modifier.width(14.dp))
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = option.label,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                        )
                        if (option.description != null) {
                            Text(
                                text = option.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    if (isSelected) {
                        Icon(
                            Icons.Default.Check,
                            contentDescription = "Selected",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
            if (addLabel != null && onAdd != null) {
                item {
                    val addShape = RoundedCornerShape(12.dp)
                    Row(
                        modifier = Modifier
                            .padding(top = 12.dp, bottom = 4.dp)
                            .fillMaxWidth()
                            .clip(addShape)
                            .background(rowColor())
                            .border(1.dp, rowBorder(), addShape)
                            .clickable(role = Role.Button) { close(onAdd) }
                            .heightIn(min = 56.dp)
                            .padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Default.Add,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(14.dp))
                        Text(
                            text = addLabel,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    }
}
