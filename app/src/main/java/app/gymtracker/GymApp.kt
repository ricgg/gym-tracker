package app.gymtracker

import android.app.Application
import app.gymtracker.data.Store
import app.gymtracker.timer.RestTimer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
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
            store.ready.filter { it }.first()
            store.active.collect { rest.setSession(it?.let { w -> w.name to w.startedAt }) }
        }
    }
}
