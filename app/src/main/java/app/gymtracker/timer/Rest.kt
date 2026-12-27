package app.gymtracker.timer

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import app.gymtracker.GymApp
import app.gymtracker.MainActivity
import app.gymtracker.R
import app.gymtracker.data.json
import app.gymtracker.domain.formatClock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.serialization.Serializable

/** The rest running after a set. `pausedLeft` is set while it is paused. */
@Serializable
data class Rest(val setUid: Long, val totalMs: Long, val endsAt: Long, val pausedLeft: Long? = null, val next: String = "") {
    fun left(now: Long): Long = pausedLeft ?: (endsAt - now)
}

private const val ONGOING = 1
private const val FINISHED = 2
private const val CHANNEL_SESSION = "session"
private const val CHANNEL_REST = "rest_over"

/**
 * One rest at a time. An exact alarm ends it, so it rings with the screen off
 * or the app closed; the notification counts by itself, with no service running.
 */
class RestTimer(private val context: Context) {
    private val file = context.getSharedPreferences("rest", Context.MODE_PRIVATE)
    private val alarms = context.getSystemService(AlarmManager::class.java)
    val current = MutableStateFlow(
        file.getString("rest", null)?.let { runCatching { json.decodeFromString<Rest>(it) }.getOrNull() }
    )
    private var session: Pair<String, Long>? = null

    init {
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel(CHANNEL_SESSION, "Entrenamiento en curso", NotificationManager.IMPORTANCE_LOW))
        manager.createNotificationChannel(NotificationChannel(CHANNEL_REST, "Fin del descanso", NotificationManager.IMPORTANCE_HIGH).apply {
            enableVibration(true)
            vibrationPattern = longArrayOf(0, 400, 200, 400)
        })
    }

    fun start(setUid: Long, seconds: Int, next: String) =
        set(Rest(setUid, seconds * 1000L, System.currentTimeMillis() + seconds * 1000L, next = next))

    fun togglePause() = change { rest, now ->
        val left = rest.pausedLeft
        if (left == null) rest.copy(pausedLeft = rest.left(now)) else rest.copy(pausedLeft = null, endsAt = now + left)
    }

    fun add(seconds: Int) = change { rest, now ->
        val left = (rest.left(now) + seconds * 1000L).coerceAtLeast(1000)
        rest.copy(totalMs = maxOf(rest.totalMs, left), endsAt = now + left, pausedLeft = rest.pausedLeft?.let { left })
    }

    fun reset() = change { rest, now -> rest.copy(endsAt = now + rest.totalMs, pausedLeft = null) }

    fun stop() = set(null)

    fun finish() {
        val rest = current.value ?: return
        set(null)
        val builder = NotificationCompat.Builder(context, CHANNEL_REST).setSmallIcon(R.drawable.ic_dumbbell)
            .setContentTitle("Descanso terminado").setContentText(rest.next.ifEmpty { "A por la siguiente serie" })
            .setPriority(NotificationCompat.PRIORITY_HIGH).setCategory(NotificationCompat.CATEGORY_ALARM)
            .setContentIntent(open()).setAutoCancel(true).setTimeoutAfter(60_000)
        post(FINISHED, builder)
    }

    /** The session's name and start, for the notification; null once there is none. */
    fun setSession(value: Pair<String, Long>?) {
        if (session == value) return
        session = value
        if (value == null && current.value != null) set(null) else showOngoing()
    }

    fun refresh() = showOngoing()

    /** A rest whose alarm was lost (a reboot) would otherwise stay for ever; the alarm itself gets a few seconds. */
    fun dropStale() {
        if ((current.value ?: return).left(System.currentTimeMillis()) < -10_000) stop()
    }

    private fun change(update: (Rest, Long) -> Rest) {
        current.value?.let { set(update(it, System.currentTimeMillis())) }
    }

    private fun set(rest: Rest?) {
        current.value = rest
        file.edit().putString("rest", rest?.let { json.encodeToString(Rest.serializer(), it) }).apply()
        val ring = intent("finish")
        alarms.cancel(ring)
        if (rest != null) {
            NotificationManagerCompat.from(context).cancel(FINISHED)
            if (rest.pausedLeft == null) {
                if (Build.VERSION.SDK_INT < 31 || alarms.canScheduleExactAlarms()) alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, rest.endsAt, ring)
                else alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, rest.endsAt, ring)
            }
        }
        showOngoing()
    }

    private fun showOngoing() {
        val (name, startedAt) = session ?: return NotificationManagerCompat.from(context).cancel(ONGOING)
        val rest = current.value
        val builder = NotificationCompat.Builder(context, CHANNEL_SESSION).setSmallIcon(R.drawable.ic_dumbbell)
            .setOngoing(true).setOnlyAlertOnce(true).setSilent(true).setContentIntent(open())
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
        if (rest == null) builder.setContentTitle(name).setContentText("Entrenamiento en curso").setUsesChronometer(true).setWhen(startedAt).setShowWhen(true)
        else {
            builder.setContentTitle(rest.next.ifEmpty { name })
            if (rest.pausedLeft == null) builder.setContentText("Descanso").setUsesChronometer(true).setChronometerCountDown(true).setWhen(rest.endsAt).setShowWhen(true)
            else builder.setContentText("Descanso en pausa · ${formatClock(rest.pausedLeft / 1000)}").setShowWhen(false)
            builder.addAction(0, if (rest.pausedLeft == null) "Pausa" else "Seguir", intent("pause"))
                .addAction(0, "Omitir", intent("skip")).addAction(0, "+30 s", intent("more"))
        }
        post(ONGOING, builder)
    }

    private fun post(id: Int, builder: NotificationCompat.Builder) {
        val allowed = Build.VERSION.SDK_INT < 33 || context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        if (allowed) NotificationManagerCompat.from(context).notify(id, builder.build())
    }

    private fun intent(action: String) = PendingIntent.getBroadcast(
        context, 0, Intent(context, RestReceiver::class.java).setAction(action), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    private fun open() = PendingIntent.getActivity(context, 0, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
}

class RestReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val timer = (context.applicationContext as GymApp).rest
        when (intent.action) {
            "finish" -> timer.finish()
            "pause" -> timer.togglePause()
            "skip" -> timer.stop()
            "more" -> timer.add(30)
        }
    }
}
