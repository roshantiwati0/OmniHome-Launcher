package com.omnihome.launcher.data.update

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/** What the update file on the release page says about the newest version. */
@Serializable
data class UpdateInfo(
    val versionCode: Long = 0,
    val versionName: String = "",
    val notes: String = "",
    val apkUrl: String = "",
    val sha256: String = "",
    val sizeBytes: Long = 0
)

sealed interface UpdateState {
    data object Idle : UpdateState
    data object Checking : UpdateState
    data object UpToDate : UpdateState
    data class Available(val info: UpdateInfo) : UpdateState
    data class Downloading(val info: UpdateInfo, val percent: Int) : UpdateState
    data class Ready(val info: UpdateInfo) : UpdateState
    data class Installing(val info: UpdateInfo) : UpdateState
    data class Failed(val message: String, val info: UpdateInfo?) : UpdateState
}

/** What the system installer reported back. */
sealed interface InstallEvent {
    /** The phone wants the user to confirm; start this screen from the activity. */
    class NeedsConfirm(val intent: Intent) : InstallEvent
    class Failed(val message: String) : InstallEvent
}

object UpdateEvents {
    private val _events = MutableSharedFlow<InstallEvent>(extraBufferCapacity = 4)
    val events: SharedFlow<InstallEvent> = _events.asSharedFlow()
    fun emit(event: InstallEvent) {
        _events.tryEmit(event)
    }
}

/**
 * Looks for a newer OmniHome on the project's release page, downloads it and hands it to the
 * system installer. Nothing about the phone or the user is sent: it only reads two public files.
 */
class UpdateManager(private val context: Context) {

    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
    }

    private val updatesDir: File get() = File(context.cacheDir, "updates").apply { mkdirs() }

    fun installedVersionCode(): Long = runCatching {
        context.packageManager.getPackageInfo(context.packageName, 0).longVersionCode
    }.getOrDefault(0L)

    fun installedVersionName(): String = runCatching {
        context.packageManager.getPackageInfo(context.packageName, 0).versionName
    }.getOrNull() ?: ""

    /** True on Wi-Fi and other connections that are not counted against a data pack. */
    fun isUnmetered(): Boolean = runCatching {
        val cm = context.getSystemService(ConnectivityManager::class.java)
        cm.getNetworkCapabilities(cm.activeNetwork)?.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED) == true
    }.getOrDefault(false)

    /** The phone setting "Install unknown apps" must be on for OmniHome before it can update itself. */
    fun canInstall(): Boolean = runCatching { context.packageManager.canRequestPackageInstalls() }.getOrDefault(false)

    private fun open(url: String): HttpURLConnection {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 15_000
        c.readTimeout = 30_000
        c.instanceFollowRedirects = true
        c.setRequestProperty("User-Agent", "OmniHome-Updater")
        return c
    }

    /** Null when the release page cannot be reached or has no update file yet. */
    suspend fun fetchLatest(): UpdateInfo? = withContext(Dispatchers.IO) {
        runCatching {
            val c = open(FEED_URL)
            try {
                if (c.responseCode != 200) return@runCatching null
                val text = c.inputStream.use { it.readBytes().take(64 * 1024).toByteArray().decodeToString() }
                val info = json.decodeFromString<UpdateInfo>(text)
                // only ever download from this project's own release page
                if (info.versionCode <= 0 || !info.apkUrl.startsWith(RELEASE_PREFIX)) null else info
            } finally {
                c.disconnect()
            }
        }.getOrNull()
    }

    fun apkFile(info: UpdateInfo): File = File(updatesDir, "OmniHome-${info.versionCode}.apk")

    private fun sha256Of(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val n = input.read(buffer)
                if (n < 0) break
                digest.update(buffer, 0, n)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    /** A finished download that is whole, is OmniHome, and is newer than what is installed. */
    fun isUsable(info: UpdateInfo): Boolean = runCatching {
        val file = apkFile(info)
        if (!file.exists() || file.length() == 0L) return@runCatching false
        if (info.sha256.isNotBlank() && !sha256Of(file).equals(info.sha256.trim(), ignoreCase = true)) return@runCatching false
        val archive = context.packageManager.getPackageArchiveInfo(file.absolutePath, 0) ?: return@runCatching false
        archive.packageName == context.packageName && archive.longVersionCode > installedVersionCode()
    }.getOrDefault(false)

    /** Downloads the APK. Throws with a readable message when it fails. */
    suspend fun download(info: UpdateInfo, onProgress: (Int) -> Unit): File = withContext(Dispatchers.IO) {
        val target = apkFile(info)
        if (isUsable(info)) return@withContext target
        updatesDir.listFiles()?.forEach { it.delete() }
        val part = File(updatesDir, target.name + ".part")
        val c = open(info.apkUrl)
        try {
            if (c.responseCode != 200) error("The update file could not be downloaded")
            val total = c.contentLengthLong.takeIf { it > 0 } ?: info.sizeBytes
            var done = 0L
            var lastPercent = -1
            c.inputStream.use { input ->
                part.outputStream().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        val n = input.read(buffer)
                        if (n < 0) break
                        output.write(buffer, 0, n)
                        done += n
                        if (total > 0) {
                            val percent = (done * 100 / total).toInt().coerceIn(0, 100)
                            if (percent != lastPercent) {
                                lastPercent = percent
                                onProgress(percent)
                            }
                        }
                    }
                }
            }
        } finally {
            c.disconnect()
        }
        if (!part.renameTo(target)) error("Could not save the update")
        if (!isUsable(info)) {
            target.delete()
            error("The downloaded update was damaged. Try again.")
        }
        target
    }

    /**
     * Gives the APK to the system installer. With [silent] the phone installs it without asking
     * where it allows that (Android 12 and newer); otherwise it shows its own confirm screen.
     */
    suspend fun install(info: UpdateInfo, silent: Boolean) = withContext(Dispatchers.IO) {
        val file = apkFile(info)
        val installer = context.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL)
        params.setAppPackageName(context.packageName)
        params.setSize(file.length())
        if (silent && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            params.setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
        }
        val sessionId = installer.createSession(params)
        installer.openSession(sessionId).use { session ->
            session.openWrite("omnihome.apk", 0, file.length()).use { out ->
                file.inputStream().use { it.copyTo(out, 64 * 1024) }
                session.fsync(out)
            }
            val callback = Intent(context, UpdateInstallReceiver::class.java).setAction(ACTION_INSTALL_RESULT)
            // the installer fills in the result, so this one has to be mutable
            val flags = PendingIntent.FLAG_UPDATE_CURRENT or
                (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0)
            session.commit(PendingIntent.getBroadcast(context, sessionId, callback, flags).intentSender)
        }
    }

    fun clearDownloads() {
        runCatching { updatesDir.listFiles()?.forEach { it.delete() } }
    }

    companion object {
        const val RELEASE_PREFIX = "https://github.com/roshantiwati0/OmniHome-Launcher/releases/"
        const val FEED_URL = RELEASE_PREFIX + "latest/download/update.json"
        const val ACTION_INSTALL_RESULT = "com.omnihome.launcher.UPDATE_INSTALL_RESULT"
    }
}

/** Receives the installer's answer for an update that was handed over. */
class UpdateInstallReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != UpdateManager.ACTION_INSTALL_RESULT) return
        when (val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                val confirm: Intent? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra(Intent.EXTRA_INTENT)
                }
                if (confirm != null) UpdateEvents.emit(InstallEvent.NeedsConfirm(confirm))
                else UpdateEvents.emit(InstallEvent.Failed("The phone did not show its install screen"))
            }
            // on success the phone restarts OmniHome by itself, there is nothing left to do here
            PackageInstaller.STATUS_SUCCESS -> Unit
            else -> {
                val message = when (status) {
                    PackageInstaller.STATUS_FAILURE_ABORTED -> "Update cancelled"
                    PackageInstaller.STATUS_FAILURE_STORAGE -> "Not enough free space for the update"
                    PackageInstaller.STATUS_FAILURE_CONFLICT, PackageInstaller.STATUS_FAILURE_INCOMPATIBLE ->
                        "This update does not match the installed OmniHome. Install the newest APK from the release page once."
                    PackageInstaller.STATUS_FAILURE_BLOCKED -> "The phone blocked the update"
                    else -> "The update could not be installed"
                }
                UpdateEvents.emit(InstallEvent.Failed(message))
            }
        }
    }
}
