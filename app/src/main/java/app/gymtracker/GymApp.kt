package app.gymtracker

import android.app.Application
import app.gymtracker.data.Store
import app.gymtracker.timer.RestTimer
import app.gymtracker.widget.WeightWidget
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class GymApp : Application() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    lateinit var store: Store
        private set
    lateinit var rest: RestTimer
        private set

    override fun onCreate() {
        super.onCreate()
        store = Store(this, scope)
        rest = RestTimer(this)
        scope.launch {
            // Also redraws the widget when a weight is saved, changed or restored in the app.
            launch { combine(store.readings, store.prefs) { _, prefs -> prefs.language }.collect { WeightWidget.draw(this@GymApp); rest.refresh() } }
            store.ready.filter { it }.first()
            store.active.collect { rest.setSession(it?.let { w -> w.name to w.startedAt }) }
        }
    }
}
