package com.fintrack.app.core.update

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.core.content.FileProvider
import com.fintrack.app.BuildConfig
import com.fintrack.app.core.util.AppLogger
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Updates the app from GitHub Releases (both builds are sideloaded): reads the latest published
 * release, compares its tag with the installed version, downloads this build's APK asset
 * ("-mpesa.apk" for the M-Pesa build, the plain ".apk" otherwise) into the cache and hands it to
 * Android's package installer. Android itself refuses an APK that isn't signed
 * with the same key as the installed app.
 */
@Singleton
class GitHubAppUpdater @Inject constructor(
    @ApplicationContext private val context: Context,
    private val schedule: UpdateCheckSchedule,
    flavor: com.fintrack.app.core.di.AppFlavorIntegration
) : AppUpdater {

    private val isMpesaBuild = flavor.supportsMpesa

    private data class Release(val update: AvailableUpdate, val code: Int, val apkUrl: String)

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _state = MutableStateFlow<UpdateState>(UpdateState.Idle)
    override val state: StateFlow<UpdateState> = _state.asStateFlow()

    private var release: Release? = null
    private var downloadJob: Job? = null
    private val updatesDir get() = File(context.cacheDir, "updates")

    override suspend fun checkIfDue() {
        if (!schedule.isDue() || _state.value !is UpdateState.Idle) return
        check(manual = false)
    }

    override suspend fun checkNow() {
        if (_state.value is UpdateState.Downloading) return
        check(manual = true)
    }

    private suspend fun check(manual: Boolean) {
        _state.value = UpdateState.Checking
        val result = runCatching { withContext(Dispatchers.IO) { fetchLatestRelease() } }
        schedule.markChecked()
        result.onFailure { AppLogger.e(TAG, "Update check failed", it) }
        val latest = result.getOrNull()
        _state.value = when {
            latest != null && latest.code > BuildConfig.VERSION_CODE -> {
                release = latest
                val apk = apkFile(latest)
                // Already downloaded on an earlier run (e.g. the user tapped Later on the install)
                if (apk.exists() && apk.length() == latest.update.sizeBytes) {
                    UpdateState.ReadyToInstall(latest.update, restartToInstall = false)
                } else {
                    UpdateState.Available(latest.update)
                }
            }
            !manual -> UpdateState.Idle
            result.isFailure -> UpdateState.Failed("Check your internet connection and try again.")
            else -> UpdateState.UpToDate
        }
        if (_state.value !is UpdateState.ReadyToInstall) cleanOldDownloads(keep = null)
    }

    private fun fetchLatestRelease(): Release? {
        // "latest" skips drafts and pre-releases
        val connection = (URL(LATEST_RELEASE_URL).openConnection() as HttpURLConnection).apply {
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("User-Agent", "FinTrack-Android")
            connectTimeout = 15_000
            readTimeout = 15_000
        }
        try {
            if (connection.responseCode == HttpURLConnection.HTTP_NOT_FOUND) return null // no releases yet
            if (connection.responseCode != HttpURLConnection.HTTP_OK) {
                throw IllegalStateException("GitHub returned ${connection.responseCode}")
            }
            val json = JSONObject(connection.inputStream.bufferedReader().use { it.readText() })
            val tag = json.getString("tag_name")
            val code = ReleaseVersion.codeFromTag(tag) ?: return null
            val assets = json.getJSONArray("assets")
            val byName = (0 until assets.length()).map { assets.getJSONObject(it) }.associateBy { it.getString("name") }
            val apkName = ReleaseVersion.pickApk(byName.keys.toList(), mpesa = isMpesaBuild) ?: return null
            val asset = byName.getValue(apkName)
            return Release(
                update = AvailableUpdate(
                    versionName = ReleaseVersion.nameFromTag(tag) ?: tag,
                    notes = ReleaseVersion.plainNotes(json.optString("body").takeIf { it.isNotBlank() }),
                    sizeBytes = asset.optLong("size").takeIf { it > 0 }
                ),
                code = code,
                apkUrl = asset.getString("browser_download_url")
            )
        } finally {
            connection.disconnect()
        }
    }

    override fun startUpdate(activity: Activity) {
        val target = release ?: return
        if (downloadJob?.isActive == true) return
        _state.value = UpdateState.Downloading(target.update, progress = null)
        downloadJob = scope.launch {
            runCatching { download(target) }
                .onSuccess {
                    _state.value = UpdateState.ReadyToInstall(target.update, restartToInstall = false)
                }
                .onFailure {
                    AppLogger.e(TAG, "Update download failed", it)
                    apkFile(target).delete()
                    _state.value = UpdateState.Failed("The download didn't finish. Check your connection and try again.")
                }
        }
    }

    private suspend fun download(target: Release) = withContext(Dispatchers.IO) {
        updatesDir.mkdirs()
        cleanOldDownloads(keep = target)
        val file = apkFile(target)
        val partial = File(file.path + ".part")
        val connection = (URL(target.apkUrl).openConnection() as HttpURLConnection).apply {
            setRequestProperty("User-Agent", "FinTrack-Android")
            instanceFollowRedirects = true // GitHub redirects asset downloads to its CDN
            connectTimeout = 15_000
            readTimeout = 30_000
        }
        try {
            check(connection.responseCode == HttpURLConnection.HTTP_OK) { "HTTP ${connection.responseCode}" }
            val total = connection.contentLengthLong.takeIf { it > 0 } ?: target.update.sizeBytes
            var read = 0L
            var lastReported = -1
            connection.inputStream.use { input ->
                partial.outputStream().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    while (isActive) {
                        val n = input.read(buffer)
                        if (n < 0) break
                        output.write(buffer, 0, n)
                        read += n
                        if (total != null) {
                            val percent = (read * 100 / total).toInt()
                            if (percent != lastReported) {
                                lastReported = percent
                                _state.value = UpdateState.Downloading(target.update, read.toFloat() / total)
                            }
                        }
                    }
                }
            }
            target.update.sizeBytes?.let { expected ->
                check(partial.length() == expected) { "Size mismatch: ${partial.length()} != $expected" }
            }
            check(partial.renameTo(file)) { "Couldn't save the update" }
        } finally {
            connection.disconnect()
            partial.delete()
        }
    }

    override fun install(activity: Activity) {
        val target = release ?: return
        val file = apkFile(target)
        if (!file.exists()) {
            _state.value = UpdateState.Available(target.update)
            return
        }
        // Android 8+: the user allows "Install unknown apps" for FinTrack once. The banner stays,
        // so they tap Install again when they come back from that settings screen.
        if (!context.packageManager.canRequestPackageInstalls()) {
            activity.startActivity(
                Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))
            )
            return
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        activity.startActivity(
            Intent(Intent.ACTION_VIEW)
                .setDataAndType(uri, "application/vnd.android.package-archive")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        )
    }

    override fun dismiss() {
        // A running download keeps going; only the finished/idle states hide
        if (_state.value !is UpdateState.Downloading) _state.value = UpdateState.Idle
    }

    private fun apkFile(target: Release) = File(updatesDir, "fintrack${if (isMpesaBuild) "-mpesa" else ""}-${target.update.versionName}.apk")

    private fun cleanOldDownloads(keep: Release?) {
        val keepName = keep?.let { apkFile(it).name }
        updatesDir.listFiles()?.filter { it.name != keepName }?.forEach { it.delete() }
    }

    private companion object {
        const val TAG = "AppUpdater"
        const val LATEST_RELEASE_URL = "https://api.github.com/repos/MichaelCommitsAt3AM/fin-track/releases/latest"
    }
}
