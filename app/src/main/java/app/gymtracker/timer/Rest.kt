package app.gymtracker.timer

import app.gymtracker.domain.t
import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import app.gymtracker.GymApp
import app.gymtracker.MainActivity
import app.gymtracker.R
import app.gymtracker.Sounds
import app.gymtracker.data.json
import app.gymtracker.domain.formatClock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.serialization.Serializable

/** The rest running after a set. `pausedLeft` is set while it is paused. */
@Serializable
data class Rest(val setUid: Long, val totalMs: Long, val endsAt: Long, val pausedLeft: Long? = null, val next: String = "", /** A timed set reaching its goal, not a rest. */ val work: Boolean = false) {
    fun left(now: Long): Long = pausedLeft ?: (endsAt - now)
}

const val OPEN_SESSION = "app.gymtracker.OPEN_SESSION"
private const val ONGOING = 1
private const val FINISHED = 2
private const val CHANNEL_SESSION = "session"
private const val CHANNEL_REST = "rest_over_3"

/** One pulse at 3, 2 and 1 seconds left, each with its knock in `R.raw.countdown`; a longer one when it ends. */
const val COUNTDOWN_MS = 3000L
private val COUNTDOWN = longArrayOf(0, 350, 650, 350, 650, 350)
private val OVER = longArrayOf(0, 700, 150, 300)

/**
 * One rest at a time. An exact alarm ends it, so it rings with the screen off
 * or the app closed; the notification counts by itself, with no service running.
 * Android may hold an alarm set a few seconds ahead, so while the app is alive a
 * handler does the same on time and the alarm then finds nothing left to do.
 */
class RestTimer(private val context: Context, private val sounds: Sounds) {
    private val file = context.getSharedPreferences("rest", Context.MODE_PRIVATE)
    private val alarms = context.getSystemService(AlarmManager::class.java)
    val current = MutableStateFlow(
        file.getString("rest", null)?.let { runCatching { json.decodeFromString<Rest>(it) }.getOrNull() }
    )
    private var session: Pair<String, Long>? = null
    private val handler = Handler(Looper.getMainLooper())
    private var counted = 0L
    private val vibrator = if (Build.VERSION.SDK_INT >= 31) context.getSystemService(VibratorManager::class.java).defaultVibrator
    else @Suppress("DEPRECATION") (context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator)

    init {
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel(CHANNEL_SESSION, t("Entrenamiento en curso", "Workout in progress"), NotificationManager.IMPORTANCE_LOW))
        manager.createNotificationChannel(NotificationChannel(CHANNEL_REST, t("Fin del descanso", "Rest over"), NotificationManager.IMPORTANCE_HIGH).apply {
            // The timer vibrates and sounds by itself, so that it also does with the phone on silent.
            enableVibration(false)
            setSound(null, null)
        })
        manager.deleteNotificationChannel("rest_over")
        manager.deleteNotificationChannel("rest_over_2")
    }

    fun start(setUid: Long, seconds: Int, next: String, work: Boolean = false) =
        set(Rest(setUid, seconds * 1000L, System.currentTimeMillis() + seconds * 1000L, next = next, work = work))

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
        vibrate(OVER)
        sounds.play(R.raw.rest_over)
        val builder = NotificationCompat.Builder(context, CHANNEL_REST).setSmallIcon(R.drawable.ic_dumbbell)
            .setContentTitle(if (rest.work) t("¡Tiempo cumplido!", "Time's up!") else t("Descanso terminado", "Rest over")).setContentText(rest.next.ifEmpty { t("A por la siguiente serie", "On to the next set") })
            .setPriority(NotificationCompat.PRIORITY_HIGH).setCategory(NotificationCompat.CATEGORY_ALARM)
            .setContentIntent(open()).setAutoCancel(true).setTimeoutAfter(60_000)
        post(FINISHED, builder)
    }

    fun countDown() {
        val rest = current.value ?: return
        val left = rest.left(System.currentTimeMillis())
        if (rest.pausedLeft != null || left < COUNTDOWN_MS / 2 || counted == rest.endsAt) return
        counted = rest.endsAt
        vibrate(COUNTDOWN)
        sounds.play(R.raw.countdown)
    }

    /** As an alarm: Android ignores any other kind from an app that isn't on screen. */
    private fun vibrate(pattern: LongArray) {
        val effect = VibrationEffect.createWaveform(pattern, -1)
        if (Build.VERSION.SDK_INT >= 33) vibrator.vibrate(effect, VibrationAttributes.createForUsage(VibrationAttributes.USAGE_ALARM))
        else @Suppress("DEPRECATION") vibrator.vibrate(effect, AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build())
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
        val count = intent("count")
        alarms.cancel(ring)
        alarms.cancel(count)
        handler.removeCallbacksAndMessages(null)
        vibrator.cancel()
        sounds.stop(R.raw.countdown)
        if (rest != null) {
            NotificationManagerCompat.from(context).cancel(FINISHED)
            if (rest.pausedLeft == null) {
                val left = rest.left(System.currentTimeMillis())
                if (left > COUNTDOWN_MS) handler.postDelayed(::countDown, left - COUNTDOWN_MS)
                handler.postDelayed(::finish, left)
                if (Build.VERSION.SDK_INT < 31 || alarms.canScheduleExactAlarms()) {
                    alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, rest.endsAt, ring)
                    if (rest.left(System.currentTimeMillis()) > COUNTDOWN_MS) alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, rest.endsAt - COUNTDOWN_MS, count)
                } else alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, rest.endsAt, ring)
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
        if (rest == null) builder.setContentTitle(name).setContentText(t("Entrenamiento en curso", "Workout in progress")).setUsesChronometer(true).setWhen(startedAt).setShowWhen(true)
        else {
            builder.setContentTitle(rest.next.ifEmpty { name })
            if (rest.pausedLeft == null) builder.setContentText(if (rest.work) t("En marcha", "Running") else t("Descanso", "Rest")).setUsesChronometer(true).setChronometerCountDown(true).setWhen(rest.endsAt).setShowWhen(true)
            else builder.setContentText(t("Descanso en pausa · ${formatClock(rest.pausedLeft / 1000)}", "Rest paused · ${formatClock(rest.pausedLeft / 1000)}")).setShowWhen(false)
            if (!rest.work) builder.addAction(0, if (rest.pausedLeft == null) t("Pausa", "Pause") else t("Seguir", "Resume"), intent("pause"))
                .addAction(0, t("Omitir", "Skip"), intent("skip")).addAction(0, "+30 s", intent("more"))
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

    private fun open() = PendingIntent.getActivity(context, 0, Intent(context, MainActivity::class.java).setAction(OPEN_SESSION), PendingIntent.FLAG_IMMUTABLE)
}

class RestReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val timer = (context.applicationContext as GymApp).rest
        when (intent.action) {
            "count" -> timer.countDown()
            "finish" -> timer.finish()
            "pause" -> timer.togglePause()
            "skip" -> timer.stop()
            "more" -> timer.add(30)
        }
    }
}
