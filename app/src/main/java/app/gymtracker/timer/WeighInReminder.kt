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
import app.gymtracker.R
import app.gymtracker.domain.dayOf
import app.gymtracker.domain.formatNumber
import app.gymtracker.domain.t
import app.gymtracker.widget.QuickWeightActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

private const val CHANNEL = "weigh_in"
private const val NOTICE = 3
private const val DUE = "app.gymtracker.WEIGH_IN"

/**
 * One alarm at a time, for the next reminder; each one sets the following. Android forgets alarms
 * when the phone restarts and their hour moves with the clock, so those moments set it again too.
 */
class WeighInReminder : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext as GymApp
        if (intent.action != DUE) return schedule(app)
        val pending = goAsync()
        CoroutineScope(Dispatchers.Main).launch {
            try {
                val last = app.store.latestWeight()
                if (app.store.prefs.value.weighIn.enabled && last?.let { dayOf(it.at) } != LocalDate.now()) notify(app, last?.value)
                schedule(app)
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        fun schedule(app: GymApp) {
            val alarms = app.getSystemService(AlarmManager::class.java)
            val due = PendingIntent.getBroadcast(app, 0, Intent(app, WeighInReminder::class.java).setAction(DUE), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            alarms.cancel(due)
            val at = app.store.prefs.value.weighIn.next(LocalDateTime.now())?.atZone(ZoneId.systemDefault())?.toInstant()?.toEpochMilli() ?: return clear(app)
            if (Build.VERSION.SDK_INT < 31 || alarms.canScheduleExactAlarms()) alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, due)
            else alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, due)
        }

        /** The notice has nothing left to say once the day has its weight. */
        fun clear(context: Context) = NotificationManagerCompat.from(context).cancel(NOTICE)

        fun allowed(context: Context): Boolean = NotificationManagerCompat.from(context).areNotificationsEnabled() &&
            (Build.VERSION.SDK_INT < 33 || context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED)

        private fun notify(context: Context, last: Double?) {
            context.getSystemService(NotificationManager::class.java)
                .createNotificationChannel(NotificationChannel(CHANNEL, t("Recordatorio para pesarte", "Weigh-in reminder"), NotificationManager.IMPORTANCE_DEFAULT))
            if (!allowed(context)) return
            val open = PendingIntent.getActivity(context, 5, Intent(context, QuickWeightActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
            NotificationManagerCompat.from(context).notify(
                NOTICE,
                NotificationCompat.Builder(context, CHANNEL).setSmallIcon(R.drawable.ic_dumbbell).setContentIntent(open).setAutoCancel(true)
                    .setContentTitle(t("Toca pesarse", "Time to weigh in"))
                    .setContentText(if (last == null) t("Toca para apuntar tu peso", "Tap to log your weight") else t("El último fue ${formatNumber(last)} kg. Toca para apuntar el de hoy", "Your last was ${formatNumber(last)} kg. Tap to log today's"))
                    .build(),
            )
        }
    }
}
