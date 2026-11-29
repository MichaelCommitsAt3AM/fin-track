package com.fintrack.app.presentation.update

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fintrack.app.core.update.AppUpdater
import com.fintrack.app.core.update.UpdateState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class AppUpdateViewModel @Inject constructor(
    private val updater: AppUpdater
) : ViewModel() {
    val state: StateFlow<UpdateState> = updater.state

    fun checkIfDue() = viewModelScope.launch { updater.checkIfDue() }
    fun checkNow() = viewModelScope.launch { updater.checkNow() }
    fun startUpdate(activity: Activity) = updater.startUpdate(activity)
    fun install(activity: Activity) = updater.install(activity)
    fun dismiss() = updater.dismiss()
}

/**
 * Update banner at the top of the screen. It sits above the app content (not over it), so the
 * screen slides down while it's showing. Takes the status bar space itself; the caller stops
 * the content below from adding it again (see [isUpdateBannerVisible]).
 */
@Composable
fun AppUpdateBanner(state: UpdateState, viewModel: AppUpdateViewModel, modifier: Modifier = Modifier) {
    val activity = LocalContext.current.findActivity()

    // "Up to date" is a short confirmation after a manual check; it hides itself
    if (state is UpdateState.UpToDate) {
        LaunchedEffect(state) {
            delay(3000)
            viewModel.dismiss()
        }
    }

    AnimatedVisibility(
        visible = isUpdateBannerVisible(state),
        enter = expandVertically(expandFrom = Alignment.Top),
        exit = shrinkVertically(shrinkTowards = Alignment.Top),
        modifier = modifier
    ) {
        // Remember the last visible state so the exit animation still has content to draw
        var shown by remember { mutableStateOf(state) }
        if (isUpdateBannerVisible(state)) shown = state

        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            contentColor = MaterialTheme.colorScheme.onSurface,
            tonalElevation = 2.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .statusBarsPadding()
                    .padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 12.dp)
            ) {
                BannerContent(shown, viewModel, activity)
            }
        }
    }
}

/** Whether the banner takes space at the top of the screen. */
fun isUpdateBannerVisible(state: UpdateState): Boolean = when (state) {
    is UpdateState.Available, is UpdateState.Downloading, is UpdateState.ReadyToInstall,
    is UpdateState.Failed, UpdateState.UpToDate -> true
    UpdateState.Idle, UpdateState.Checking -> false
}

@Composable
private fun BannerContent(state: UpdateState, viewModel: AppUpdateViewModel, activity: Activity?) {
    when (state) {
        is UpdateState.Available -> BannerRow(
            icon = { BannerIcon(Icons.Default.SystemUpdate, MaterialTheme.colorScheme.primary) },
            title = "Update available: version ${state.update.versionName}",
            body = state.update.notes,
            onClose = viewModel::dismiss,
            actions = {
                TextButton(onClick = viewModel::dismiss) { Text("Later") }
                Button(
                    onClick = { activity?.let(viewModel::startUpdate) },
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 20.dp)
                ) { Text("Update", fontWeight = FontWeight.Bold) }
            }
        )

        is UpdateState.Downloading -> Column(modifier = Modifier.padding(end = 8.dp)) {
            BannerRow(
                icon = { BannerIcon(Icons.Default.SystemUpdate, MaterialTheme.colorScheme.primary) },
                title = "Downloading version ${state.update.versionName}" +
                    (state.progress?.let { " · ${(it * 100).toInt()}%" } ?: ""),
                body = "You can keep using FinTrack.",
                onClose = null
            )
            Spacer(modifier = Modifier.height(10.dp))
            val progressModifier = Modifier.fillMaxWidth().height(4.dp)
            if (state.progress != null) {
                LinearProgressIndicator(progress = { state.progress }, modifier = progressModifier)
            } else {
                LinearProgressIndicator(modifier = progressModifier)
            }
        }

        is UpdateState.ReadyToInstall -> BannerRow(
            icon = { BannerIcon(Icons.Default.CheckCircle, MaterialTheme.colorScheme.primary) },
            title = "Version ${state.update.versionName} is ready",
            body = if (state.restartToInstall) "Restart FinTrack to finish updating."
            else "Android will ask you to confirm the install.",
            onClose = viewModel::dismiss,
            actions = {
                TextButton(onClick = viewModel::dismiss) { Text("Later") }
                Button(
                    onClick = { activity?.let(viewModel::install) },
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 20.dp)
                ) { Text(if (state.restartToInstall) "Restart" else "Install", fontWeight = FontWeight.Bold) }
            }
        )

        is UpdateState.Failed -> BannerRow(
            icon = { BannerIcon(Icons.Default.ErrorOutline, MaterialTheme.colorScheme.error) },
            title = "Couldn't update",
            body = state.message,
            onClose = viewModel::dismiss
        )

        UpdateState.UpToDate -> BannerRow(
            icon = { BannerIcon(Icons.Default.CheckCircle, MaterialTheme.colorScheme.primary) },
            title = "You're on the latest version",
            body = null,
            onClose = viewModel::dismiss
        )

        UpdateState.Idle, UpdateState.Checking -> Unit
    }
}

@Composable
private fun BannerRow(
    icon: @Composable () -> Unit,
    title: String,
    body: String?,
    onClose: (() -> Unit)?,
    actions: (@Composable RowScope.() -> Unit)? = null
) {
    Column {
        Row(verticalAlignment = Alignment.Top) {
            Box(modifier = Modifier.padding(top = 2.dp)) { icon() }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f).padding(top = 2.dp)) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                if (body != null) {
                    Text(
                        body,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }
            }
            if (onClose != null) {
                IconButton(onClick = onClose, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Default.Close, contentDescription = "Dismiss", modifier = Modifier.size(18.dp))
                }
            }
        }
        if (actions != null) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp, end = 8.dp),
                content = actions
            )
        }
    }
}

@Composable
private fun BannerIcon(icon: androidx.compose.ui.graphics.vector.ImageVector, tint: androidx.compose.ui.graphics.Color) {
    Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
