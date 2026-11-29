package com.fintrack.app.core.update

import android.app.Activity
import android.content.Context
import com.fintrack.app.BuildConfig
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.StateFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Checks for and installs app updates. Both builds are distributed through GitHub Releases;
 * see [GitHubAppUpdater]. Kept as an interface so a store-specific updater (e.g. Google Play
 * In-App Updates) can be bound instead if the store build is ever published on Play.
 */
interface AppUpdater {
    val state: StateFlow<UpdateState>

    /** Automatic check on app start: release builds only, at most once a day. */
    suspend fun checkIfDue()

    /** Check now (Settings → Check for updates). Reports "up to date" and errors too. */
    suspend fun checkNow()

    /** User chose "Update": start downloading. */
    fun startUpdate(activity: Activity)

    /** Download finished: install it (GitHub) or restart into it (Play). */
    fun install(activity: Activity)

    /** Hide the banner until the next check. */
    fun dismiss()
}

data class AvailableUpdate(
    val versionName: String,
    val notes: String? = null,
    val sizeBytes: Long? = null
)

sealed interface UpdateState {
    data object Idle : UpdateState
    data object Checking : UpdateState
    /** Only after a manual check. */
    data object UpToDate : UpdateState
    data class Available(val update: AvailableUpdate) : UpdateState
    /** [progress] is 0..1, or null while the size isn't known yet. */
    data class Downloading(val update: AvailableUpdate, val progress: Float?) : UpdateState
    data class ReadyToInstall(val update: AvailableUpdate, val restartToInstall: Boolean) : UpdateState
    /** Only after a manual check or a failed download. */
    data class Failed(val message: String) : UpdateState
}

/** Remembers when the app last checked, so automatic checks happen at most once a day. */
@Singleton
class UpdateCheckSchedule @Inject constructor(@ApplicationContext context: Context) {
    private val prefs = context.getSharedPreferences("app_update", Context.MODE_PRIVATE)

    fun isDue(now: Long = System.currentTimeMillis()): Boolean {
        // Local/debug builds have versionCode 1, so every release would look newer
        if (BuildConfig.DEBUG) return false
        return now - prefs.getLong(KEY_LAST_CHECK, 0L) >= CHECK_INTERVAL_MS
    }

    fun markChecked(now: Long = System.currentTimeMillis()) {
        prefs.edit().putLong(KEY_LAST_CHECK, now).apply()
    }

    private companion object {
        const val KEY_LAST_CHECK = "last_check"
        const val CHECK_INTERVAL_MS = 24L * 60 * 60 * 1000
    }
}
