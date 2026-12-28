package app.gymtracker.ui

import androidx.compose.runtime.*
import androidx.lifecycle.ViewModel
import app.gymtracker.GymApp
import app.gymtracker.domain.*

sealed interface Screen {
    data class WorkoutDetail(val id: Long) : Screen
    data class ExerciseDetail(val id: Long) : Screen
    data class ExerciseForm(val id: Long?) : Screen
    data class MeasureDetail(val measure: Measure) : Screen
    /** `key` is `measure:WEIGHT` or `exercise:12:ONE_RM`; its drawings are saved under it. */
    data class Chart(val key: String) : Screen
    /** A template or a finished session, edited as a copy until saved. */
    data class Edit(val workout: Workout) : Screen
    data class Summary(val id: Long) : Screen
    data object Calendar : Screen
    data object Settings : Screen
}

private const val FRESH_AFTER_MS = 10 * 60_000L

class Nav : ViewModel() {
    var tab by mutableIntStateOf(HomeTab.TRAIN.ordinal)
    val stack = mutableStateListOf<Screen>()
    var sessionOpen by mutableStateOf(false)
    /** The session whose end was already celebrated, so coming back to its summary is quiet. */
    var celebrated = 0L

    /** When the app was last left; 0 when it has just been started. */
    private var leftAt = 0L

    fun left(now: Long) { leftAt = now }

    /** Whether coming back now counts as opening the app: not after a moment away, nor over something half written. */
    fun isFreshOpen(now: Long): Boolean = now - leftAt >= FRESH_AFTER_MS && stack.none { it is Screen.Edit || it is Screen.ExerciseForm }

    fun openOn(tab: HomeTab) {
        stack.clear()
        this.tab = tab.ordinal
    }

    fun go(screen: Screen) { stack += screen }
    fun back() { stack.removeLastOrNull() }
}

val LocalNav = staticCompositionLocalOf<Nav> { error("no nav") }
val LocalApp = staticCompositionLocalOf<GymApp> { error("no app") }

fun GymApp.begin(nav: Nav, from: Workout?, templateId: Long?) {
    val at = System.currentTimeMillis()
    val hour = java.time.LocalTime.now().hour
    val workout = from?.restarted(Kind.ACTIVE, at, templateId) ?: Workout(kind = Kind.ACTIVE, name = defaultName(hour), startedAt = at)
    store.setActive(workout.copy(bodyweight = store.readings.value.firstOrNull { it.measure == Measure.WEIGHT }?.value))
    nav.stack.clear()
    nav.sessionOpen = true
}
