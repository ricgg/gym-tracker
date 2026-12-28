package app.gymtracker.domain

import kotlinx.serialization.Serializable

/** The app's tabs, in order; what a start window opens is saved by this name. */
enum class HomeTab(private val es: String, private val en: String) {
    PROFILE("Perfil", "Profile"),
    HISTORY("Historial", "History"),
    TRAIN("Entrenar", "Train"),
    EXERCISES("Ejercicios", "Exercises"),
    MEASURES("Medidas", "Measures");

    val label: String get() = t(es, en)
}

/** Opens the app on `tab` from one minute of the day up to another; it may cross midnight. */
@Serializable
data class StartWindow(val tab: HomeTab, val from: Int, val to: Int, val enabled: Boolean = true) {
    fun covers(minute: Int): Boolean = enabled && if (from <= to) minute in from until to else minute >= from || minute < to
}

/** The weight in the morning and the gym in the afternoon. */
val DEFAULT_START = listOf(StartWindow(HomeTab.MEASURES, 6 * 60, 12 * 60), StartWindow(HomeTab.TRAIN, 15 * 60, 22 * 60))

/** The first window that covers the minute wins; `otherwise` is for the rest of the day. */
fun startTab(windows: List<StartWindow>, otherwise: HomeTab, minute: Int): HomeTab = windows.firstOrNull { it.covers(minute) }?.tab ?: otherwise

fun minuteText(minute: Int): String = "%d:%02d".format(minute / 60, minute % 60)
