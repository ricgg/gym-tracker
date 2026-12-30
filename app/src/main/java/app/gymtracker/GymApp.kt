package app.gymtracker

import android.app.Application
import app.gymtracker.data.Store
import app.gymtracker.domain.Measure
import app.gymtracker.domain.dayOf
import app.gymtracker.timer.RestTimer
import app.gymtracker.timer.WeighInReminder
import app.gymtracker.update.Updates
import app.gymtracker.widget.WeightWidget
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.time.LocalDate

class GymApp : Application() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    lateinit var store: Store
        private set
    lateinit var sounds: Sounds
        private set
    lateinit var rest: RestTimer
        private set
    lateinit var updates: Updates
        private set

    override fun onCreate() {
        super.onCreate()
        store = Store(this, scope)
        sounds = Sounds(this) { store.prefs.value.sounds }
        rest = RestTimer(this, sounds)
        updates = Updates(this, scope)
        scope.launch {
            // Also redraws the widget when a weight is saved, changed or restored in the app.
            launch { combine(store.readings, store.prefs) { _, prefs -> prefs.language }.collect { WeightWidget.draw(this@GymApp); rest.refresh() } }
            launch { store.prefs.map { it.weighIn }.distinctUntilChanged().collect { WeighInReminder.schedule(this@GymApp) } }
            launch { store.readings.collect { all -> if (all.any { it.measure == Measure.WEIGHT && dayOf(it.at) == LocalDate.now() }) WeighInReminder.clear(this@GymApp) } }
            store.ready.filter { it }.first()
            store.active.collect { rest.setSession(it?.let { w -> w.name to w.startedAt }) }
        }
    }
}
