package app.gymtracker.update

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build
import app.gymtracker.BuildConfig
import app.gymtracker.GymApp
import app.gymtracker.domain.Release
import app.gymtracker.domain.isNewer
import app.gymtracker.domain.readRelease
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

private const val HOUR = 3_600_000L

sealed interface UpdateState {
    data object Idle : UpdateState
    data object Checking : UpdateState
    data object UpToDate : UpdateState
    /** `asked` when the user looked for it, so it shows even with a workout under way. */
    data class Available(val release: Release, val asked: Boolean, val failed: Boolean = false) : UpdateState
    data class Downloading(val release: Release, val share: Float) : UpdateState
    data object NoConnection : UpdateState
}

/**
 * New versions, from the repository's releases on GitHub. It is the only thing the app uses the internet
 * for and it sends nothing about the user. Android itself refuses a file not signed with the same key.
 */
class Updates(private val app: GymApp, private val scope: CoroutineScope) {
    val state = MutableStateFlow<UpdateState>(UpdateState.Idle)
    private val memory = app.getSharedPreferences("updates", Context.MODE_PRIVATE)
    private var installerOpen = false
    private val busy get() = state.value.let { it is UpdateState.Checking || it is UpdateState.Downloading }

    /** On opening the app: every few hours at most, and not until tomorrow if it was put off. */
    fun checkQuietly() {
        val now = System.currentTimeMillis()
        if (!app.store.prefs.value.checkUpdates || busy || state.value is UpdateState.Available) return
        if (now < memory.getLong("postponed", 0) || now - memory.getLong("checked", 0) in 0 until 6 * HOUR) return
        check(asked = false)
    }

    fun check(asked: Boolean = true) {
        if (busy) return
        state.value = UpdateState.Checking
        scope.launch {
            state.value = try {
                val release = withContext(Dispatchers.IO) { readRelease(open(BuildConfig.UPDATES_URL).inputStream.bufferedReader().use { it.readText() }) }
                memory.edit().putLong("checked", System.currentTimeMillis()).apply()
                if (release != null && isNewer(release.version, BuildConfig.VERSION_NAME)) UpdateState.Available(release, asked) else if (asked) UpdateState.UpToDate else UpdateState.Idle
            } catch (_: Exception) {
                if (asked) UpdateState.NoConnection else UpdateState.Idle
            }
        }
    }

    fun postpone() {
        memory.edit().putLong("postponed", System.currentTimeMillis() + 24 * HOUR).apply()
        state.value = UpdateState.Idle
    }

    fun install(release: Release) {
        if (busy) return
        state.value = UpdateState.Downloading(release, 0f)
        scope.launch {
            try { withContext(Dispatchers.IO) { download(release) } } catch (_: Exception) { failed(release) }
        }
    }

    /** Android's own window is about to cover the app. */
    fun installerOpens() { installerOpen = true }

    /** Back in the app with that window gone: some phones say nothing when it is closed. */
    fun returned() {
        if (installerOpen) installerClosed(problem = false)
    }

    /** Closing Android's window leaves the offer open. */
    fun installerClosed(problem: Boolean) {
        installerOpen = false
        val release = (state.value as? UpdateState.Downloading)?.release ?: return
        if (problem) failed(release) else state.value = UpdateState.Available(release, asked = true)
    }

    private fun failed(release: Release) { state.value = UpdateState.Available(release, asked = true, failed = true) }

    private fun open(url: String): HttpURLConnection = (URL(url).openConnection() as HttpURLConnection).apply {
        connectTimeout = 10_000
        readTimeout = 20_000
        if (responseCode != 200) throw IOException("HTTP $responseCode")
    }

    private fun download(release: Release) {
        val installer = app.packageManager.packageInstaller
        installer.mySessions.forEach { runCatching { installer.abandonSession(it.sessionId) } }
        val id = installer.createSession(PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply { setAppPackageName(app.packageName) })
        installer.openSession(id).use { session ->
            session.openWrite("app", 0, -1).use { out ->
                open(release.url).inputStream.use { input ->
                    val buffer = ByteArray(64 * 1024)
                    var done = 0L
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        out.write(buffer, 0, read)
                        done += read
                        if (release.bytes > 0) state.value = UpdateState.Downloading(release, (done.toFloat() / release.bytes).coerceAtMost(1f))
                    }
                    if (release.bytes > 0 && done != release.bytes) throw IOException("cut short")
                }
                session.fsync(out)
            }
            val flags = PendingIntent.FLAG_UPDATE_CURRENT or if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0
            session.commit(PendingIntent.getBroadcast(app, id, Intent(app, InstallReceiver::class.java), flags).intentSender)
        }
    }
}

/** What Android says about the installation: it asks the user first, then reports how it went. */
class InstallReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val updates = (context.applicationContext as GymApp).updates
        when (intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                @Suppress("DEPRECATION") val ask = intent.getParcelableExtra<Intent>(Intent.EXTRA_INTENT) ?: return updates.installerClosed(problem = true)
                updates.installerOpens()
                context.startActivity(ask.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
            PackageInstaller.STATUS_SUCCESS -> {}
            PackageInstaller.STATUS_FAILURE_ABORTED -> updates.installerClosed(problem = false)
            else -> updates.installerClosed(problem = true)
        }
    }
}
