package app.gymtracker.widget

import app.gymtracker.domain.t
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import app.gymtracker.GymApp
import app.gymtracker.R
import app.gymtracker.domain.dayOf
import app.gymtracker.domain.formatNumber
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.LocalDate
import kotlin.math.roundToInt

private const val STEP = "app.gymtracker.WEIGHT_STEP"
private const val SAVE = "app.gymtracker.WEIGHT_SAVE"
private const val DEFAULT_KG = 70.0

/**
 * Today's weight on the home screen: − and + from the last one, and Save. A widget can't take
 * typing, so its number opens `QuickWeightActivity`. The number being adjusted lasts for the day.
 */
class WeightWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = work(context) {}

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            STEP -> work(context) { app -> setDraft(context, ((shown(app) + intent.getDoubleExtra("by", 0.0)) * 100).roundToInt() / 100.0) }
            SAVE -> work(context) { app ->
                app.store.saveWeight(shown(app), LocalDate.now())
                setDraft(context, null)
            }
            else -> super.onReceive(context, intent)
        }
    }

    private fun work(context: Context, change: suspend (GymApp) -> Unit) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.Main).launch {
            try {
                val app = context.applicationContext as GymApp
                change(app)
                draw(app)
            } finally {
                pending?.finish()
            }
        }
    }

    companion object {
        private fun file(context: Context) = context.getSharedPreferences("weight_widget", Context.MODE_PRIVATE)

        private fun setDraft(context: Context, value: Double?) =
            file(context).edit().putString("day", LocalDate.now().toString()).putString("kg", value?.toString()).apply()

        private suspend fun shown(app: GymApp): Double {
            val saved = file(app)
            val draft = saved.getString("kg", null)?.toDoubleOrNull()?.takeIf { saved.getString("day", null) == LocalDate.now().toString() }
            return (draft ?: app.store.latestWeight()?.value ?: DEFAULT_KG).coerceIn(1.0, 500.0)
        }

        suspend fun draw(app: GymApp) {
            val manager = AppWidgetManager.getInstance(app)
            val ids = manager.getAppWidgetIds(ComponentName(app, WeightWidget::class.java))
            if (ids.isEmpty()) return
            val value = shown(app)
            val last = app.store.latestWeight()
            val saved = last != null && dayOf(last.at) == LocalDate.now()
            val views = RemoteViews(app.packageName, R.layout.weight_widget).apply {
                setTextViewText(R.id.value, "${formatNumber(value)} kg")
                setTextViewText(R.id.title, if (saved) t("Hoy ✓ ${formatNumber(last!!.value)} kg", "Today ✓ ${formatNumber(last!!.value)} kg") else t("Peso de hoy", "Today's weight"))
                setTextViewText(R.id.save, if (saved) t("Cambiar", "Change") else t("Guardar", "Save"))
                setOnClickPendingIntent(R.id.less, step(app, -0.1, 1))
                setOnClickPendingIntent(R.id.more, step(app, 0.1, 2))
                setOnClickPendingIntent(R.id.save, send(app, Intent(app, WeightWidget::class.java).setAction(SAVE), 3))
                setOnClickPendingIntent(R.id.value, PendingIntent.getActivity(app, 4, Intent(app, QuickWeightActivity::class.java), PendingIntent.FLAG_IMMUTABLE))
            }
            manager.updateAppWidget(ids, views)
        }

        private fun step(app: GymApp, by: Double, code: Int) = send(app, Intent(app, WeightWidget::class.java).setAction(STEP).putExtra("by", by), code)
        private fun send(app: GymApp, intent: Intent, code: Int) =
            PendingIntent.getBroadcast(app, code, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }
}
