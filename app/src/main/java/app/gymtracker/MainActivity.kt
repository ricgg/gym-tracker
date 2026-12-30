package app.gymtracker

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
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color as ComposeColor
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.lifecycleScope
import app.gymtracker.update.LOOK_AGAIN_MS
import app.gymtracker.domain.HomeTab
import app.gymtracker.domain.startTab
import app.gymtracker.timer.OPEN_SESSION
import app.gymtracker.ui.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalTime

private val ICONS = listOf(Icons.Default.Person, Icons.Default.Schedule, Icons.Default.Add, Icons.Default.FitnessCenter, Icons.Default.Straighten)

class MainActivity : ComponentActivity() {
    private val nav: Nav by viewModels()

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        openSession(intent)
    }

    /** From a notification: straight to the session. */
    private fun openSession(intent: Intent?) {
        if (intent?.action == OPEN_SESSION) nav.sessionOpen = true
    }

    /** Opening the app lands on the session under way or, without one, on the tab for this time of day. */
    override fun onStart() {
        super.onStart()
        val app = application as GymApp
        app.updates.checkQuietly()
        if (intent?.action == OPEN_SESSION || !nav.isFreshOpen(System.currentTimeMillis())) return
        val prefs = app.store.prefs.value
        val now = LocalTime.now()
        nav.openOn(startTab(prefs.start, prefs.startOtherwise, now.hour * 60 + now.minute))
        lifecycleScope.launch {
            app.store.ready.first { it }
            if (app.store.active.value != null) nav.sessionOpen = true
        }
    }

    override fun onResume() {
        super.onResume()
        (application as GymApp).updates.returned()
    }

    override fun onStop() {
        super.onStop()
        nav.left(System.currentTimeMillis())
        // A notification's request is for that opening only.
        intent = Intent()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val app = application as GymApp
        app.rest.dropStale()
        if (savedInstanceState == null) openSession(intent)
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                while (true) {
                    app.updates.checkQuietly()
                    delay(LOOK_AGAIN_MS)
                }
            }
        }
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
    UpdateDialog(training = session != null)
    val screen = nav.stack.lastOrNull()
    if (screen is Screen.Chart) return ChartScreen(screen.key)
    val scroll = remember(nav.tab, screen) { PillScroll() }
    var barHeight by remember { mutableStateOf(0.dp) }
    val density = LocalDensity.current
    Column(Modifier.fillMaxSize()) {
        Box(Modifier.weight(1f).nestedScroll(scroll).statusBarsPadding().consumeWindowInsets(WindowInsets.statusBars)) {
            key(screen) {
                when (screen) {
                    null -> saver.SaveableStateProvider(nav.tab) {
                        CompositionLocalProvider(LocalBarSpace provides barHeight) {
                            when (nav.tab) {
                                0 -> ProfileTab()
                                1 -> HistoryTab()
                                2 -> TrainTab()
                                3 -> ExercisesTab()
                                else -> MeasuresTab()
                            }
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
            if (screen == null) Column(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth().onSizeChanged { barHeight = with(density) { it.height.toDp() } }
                    .background(Brush.verticalGradient(0f to ComposeColor.Transparent, .7f to MaterialTheme.colorScheme.background)).navigationBarsPadding().padding(top = 8.dp, bottom = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (session != null) SessionBar(session, floating = true) { nav.sessionOpen = true }
                NavPill(nav.tab, scroll.folded, HomeTab.entries.mapIndexed { i, tab -> ICONS[i] to tab.label }) { scroll.folded = false; nav.tab = it }
            }
        }
        if (screen != null) {
            if (session != null) SessionBar(session) { nav.sessionOpen = true }
            if (screen !is Screen.Edit) Spacer(Modifier.navigationBarsPadding())
        }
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
