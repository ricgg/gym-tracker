package app.gymtracker

import app.gymtracker.domain.t
import android.Manifest
import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.gymtracker.timer.OPEN_SESSION
import app.gymtracker.ui.*

private val TABS get() = listOf(
    t("Perfil", "Profile") to Icons.Default.Person, t("Historial", "History") to Icons.Default.Schedule, t("Entrenar", "Train") to Icons.Default.Add,
    t("Ejercicios", "Exercises") to Icons.Default.FitnessCenter, t("Medidas", "Measures") to Icons.Default.Straighten,
)

class MainActivity : ComponentActivity() {
    private val nav: Nav by viewModels()

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        openSession(intent)
    }

    /** From a notification: straight to the session. */
    private fun openSession(intent: Intent?) {
        if (intent?.action == OPEN_SESSION) nav.sessionOpen = true
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val app = application as GymApp
        app.rest.dropStale()
        if (savedInstanceState == null) openSession(intent)
        setContent {
            val prefs by app.store.prefs.collectAsStateWithLifecycle()
            val dark = isDark(prefs.dark)
            LaunchedEffect(dark) {
                val style = if (dark) SystemBarStyle.dark(Color.TRANSPARENT) else SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                enableEdgeToEdge(style, style)
            }
            CompositionLocalProvider(LocalNav provides nav, LocalApp provides app) { key(prefs.language) { GymTheme(dark) { Root() } } }
        }
    }
}

@Composable
private fun Root() {
    val app = LocalApp.current
    val nav = LocalNav.current
    val ready by app.store.ready.collectAsStateWithLifecycle()
    val active by app.store.active.collectAsStateWithLifecycle()
    if (!ready) return
    val session = active
    AskNotifications(session != null)
    val saver = androidx.compose.runtime.saveable.rememberSaveableStateHolder()

    if (session != null && nav.sessionOpen) {
        BackHandler { nav.sessionOpen = false }
        return SessionScreen(session)
    }
    BackHandler(nav.stack.isNotEmpty()) { nav.back() }
    val screen = nav.stack.lastOrNull()
    if (screen is Screen.Chart) return ChartScreen(screen.key)
    Column(Modifier.fillMaxSize()) {
        Box(Modifier.weight(1f).statusBarsPadding().consumeWindowInsets(WindowInsets.statusBars)) {
            key(screen) {
                when (screen) {
                    null -> saver.SaveableStateProvider(nav.tab) {
                        when (nav.tab) {
                            0 -> ProfileTab()
                            1 -> HistoryTab()
                            2 -> TrainTab()
                            3 -> ExercisesTab()
                            else -> MeasuresTab()
                        }
                    }
                    is Screen.WorkoutDetail -> WorkoutDetailScreen(screen.id)
                    is Screen.ExerciseDetail -> ExerciseDetailScreen(screen.id)
                    is Screen.ExerciseForm -> ExerciseFormScreen(screen.id, nav::back) { nav.back() }
                    is Screen.MeasureDetail -> MeasureScreen(screen.measure)
                    is Screen.Edit -> EditScreen(screen.workout)
                    is Screen.Summary -> SummaryScreen(screen.id)
                    Screen.Calendar -> CalendarScreen()
                    Screen.Settings -> SettingsScreen()
                    is Screen.Chart -> {}
                }
            }
        }
        if (session != null) SessionBar(session) { nav.sessionOpen = true }
        if (screen == null) NavigationBar {
            TABS.forEachIndexed { i, (label, icon) ->
                NavigationBarItem(nav.tab == i, { nav.tab = i }, { Icon(icon, null) }, label = { Text(label, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) })
            }
        } else if (screen !is Screen.Edit) Spacer(Modifier.navigationBarsPadding())
    }
}

/** Asked with the first session, when it is clear what for: the rest notice. */
@Composable
private fun AskNotifications(training: Boolean) {
    if (Build.VERSION.SDK_INT < 33) return
    val app = LocalApp.current
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { if (it) app.rest.refresh() }
    LaunchedEffect(training) { if (training) ask.launch(Manifest.permission.POST_NOTIFICATIONS) }
}
