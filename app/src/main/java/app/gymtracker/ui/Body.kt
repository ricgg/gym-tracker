package app.gymtracker.ui

import android.Manifest
import android.annotation.SuppressLint
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.view.ViewGroup
import android.webkit.JavascriptInterface
import android.webkit.WebView
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.gymtracker.data.Store
import app.gymtracker.BuildConfig
import app.gymtracker.data.englishNames
import app.gymtracker.update.UpdateState
import app.gymtracker.domain.*
import app.gymtracker.timer.WeighInReminder
import app.gymtracker.widget.WeightWidget
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.*
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.TextStyle
import java.time.temporal.TemporalAdjusters

@Composable
fun MeasuresTab() {
    val app = LocalApp.current
    val nav = LocalNav.current
    val readings by app.store.readings.collectAsStateWithLifecycle()
    val latest = remember(readings) { readings.groupBy { it.measure }.mapValues { it.value.first() } }
    val weight = remember(readings) { measureSeries(readings.filter { it.measure == Measure.WEIGHT }) }
    Page(t("Medidas", "Measures")) { padding ->
        LazyColumn(Modifier.padding(padding).fillMaxSize(), contentPadding = PaddingValues(top = 8.dp, bottom = 8.dp + LocalBarSpace.current)) {
            item { Panel(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) { Text(t("Tu peso", "Your weight"), fontWeight = FontWeight.SemiBold); WeightEntry() } }
            item { MiniChart(t("Peso", "Weight"), weight, "kg", "measure:WEIGHT", Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) }
            Measure.entries.groupBy { it.part }.forEach { (part, measures) ->
                if (part) item { Heading(t("Partes del cuerpo", "Body parts"), Modifier.padding(16.dp, 20.dp, 16.dp, 8.dp)) }
                items(measures) { measure ->
                    Row(Modifier.fillMaxWidth().clickable { nav.go(Screen.MeasureDetail(measure)) }.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(measure.label, Modifier.weight(1f))
                        latest[measure]?.let { Text("${formatNumber(it.value)} ${measure.unit}", fontWeight = FontWeight.Medium) }
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.outline)
                    }
                }
            }
        }
    }
}

@Composable
fun MeasureScreen(measure: Measure) {
    val app = LocalApp.current
    val nav = LocalNav.current
    val all by app.store.readings.collectAsStateWithLifecycle()
    val readings = all.filter { it.measure == measure }
    var editing by remember { mutableStateOf<Reading?>(null) }
    Page(measure.label, nav::back, { IconButton({ editing = Reading(0, measure, readings.firstOrNull()?.value ?: 0.0, System.currentTimeMillis()) }) { Icon(Icons.Default.Add, t("Añadir", "Add")) } }) { padding ->
        LazyColumn(Modifier.padding(padding).fillMaxSize(), contentPadding = PaddingValues(16.dp)) {
            item {
                MiniChart(measure.label, remember(all) { measureSeries(readings) }, measure.unit, "measure:${measure.name}", height = 180)
                Spacer(Modifier.height(16.dp))
                Button({ editing = Reading(0, measure, readings.firstOrNull()?.value ?: 0.0, System.currentTimeMillis()) }, Modifier.fillMaxWidth().height(48.dp), shape = MaterialTheme.shapes.small) { Text(t("AÑADIR MEDIDA", "ADD MEASUREMENT")) }
                Spacer(Modifier.height(16.dp))
                Muted(t("HISTORIAL", "HISTORY"))
            }
            items(readings, key = { it.id }) { reading ->
                Row(Modifier.fillMaxWidth().clickable { editing = reading }.padding(vertical = 14.dp)) {
                    Text(millisText(reading.at, "d MMM yyyy, H:mm"), Modifier.weight(1f))
                    Text("${formatNumber(reading.value)} ${measure.unit}", fontWeight = FontWeight.Medium)
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
        }
    }
    editing?.let { ReadingDialog(it) { editing = null } }
}

@Composable
private fun ReadingDialog(reading: Reading, onDismiss: () -> Unit) {
    val app = LocalApp.current
    val context = LocalContext.current
    var text by remember { mutableStateOf(if (reading.id == 0L) "" else formatNumber(reading.value)) }
    var at by remember { mutableLongStateOf(reading.at) }
    val value = parseNumber(text)?.takeIf { it > 0 && it < 100_000 }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(reading.measure.label) },
        text = {
            Column {
                OutlinedTextField(
                    text, { text = it }, singleLine = true, suffix = { Text(reading.measure.unit) }, placeholder = { if (reading.value > 0) Text(formatNumber(reading.value)) },
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Decimal),
                )
                TextButton({ pickMoment(context, at) { at = minOf(it, System.currentTimeMillis()) } }) { Text(millisText(at, "d MMM yyyy, H:mm")) }
            }
        },
        confirmButton = { TextButton({ onDismiss(); app.store.run { save(reading.copy(value = value!!, at = at)) } }, enabled = value != null) { Text(t("Guardar", "Save")) } },
        dismissButton = {
            if (reading.id != 0L) TextButton({ onDismiss(); app.store.run { deleteReading(reading.id) } }) { Text(t("Eliminar", "Delete"), color = MaterialTheme.colorScheme.error) }
            TextButton(onDismiss) { Text(t("Cancelar", "Cancel")) }
        },
    )
}

private data class ChartData(val title: String, val unit: String, val points: List<Point>)

private fun chartData(store: Store, key: String): ChartData? {
    if (key.startsWith("lifted")) {
        val name = key.substringAfter(':', "").ifEmpty { null }
        return ChartData(t("Peso levantado", "Weight lifted") + if (name == null) "" else " · $name", "kg", liftedSeries(store.history.value, store.exercises.value, name))
    }
    val parts = key.split(":")
    if (parts[0] == "measure") {
        val measure = Measure.entries.firstOrNull { it.name == parts.getOrNull(1) } ?: return null
        return ChartData(measure.label, measure.unit, measureSeries(store.readings.value.filter { it.measure == measure }))
    }
    val exercise = store.exercises.value[parts.getOrNull(1)?.toLongOrNull()] ?: return null
    val chart = ExerciseChart.entries.firstOrNull { it.name == parts.getOrNull(2) } ?: return null
    return ChartData("${exercise.name} · ${chart.label}", chart.unit, exerciseSeries(chart, exercise, store.history.value))
}

private class ChartHost(private val input: String, private val onSave: (String) -> Unit, private val onRange: (String) -> Unit, private val onClose: () -> Unit) {
    @JavascriptInterface fun load(): String = input
    @JavascriptInterface fun save(drawings: String) = onSave(drawings)
    @JavascriptInterface fun range(id: String) = onRange(id)
    @JavascriptInterface fun close() = onClose()
}

/** The expanded chart: TradingView's library with Eraria's drawing tools (`chart-web/`), from files inside the app. */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun ChartScreen(key: String) {
    val app = LocalApp.current
    val nav = LocalNav.current
    val dark = isDark(app.store.prefs.collectAsStateWithLifecycle().value.dark)
    val background = MaterialTheme.colorScheme.background
    var web by remember { mutableStateOf<WebView?>(null) }
    BackHandler {
        val page = web
        if (page == null) nav.back() else page.evaluateJavascript("window.onHostBack ? window.onHostBack() : false") { if (it != "true") nav.back() }
    }
    val input by produceState<String?>(null, key) {
        val data = chartData(app.store, key)
        val drawings = app.store.drawings(key)
        value = buildJsonObject {
            put("title", data?.title ?: t("Gráfico", "Chart"))
            put("unit", data?.unit.orEmpty())
            put("lang", if (Lang.english) "en" else "es")
            put("theme", if (dark) "dark" else "light")
            put("key", key)
            put("range", app.store.prefs.value.chartRanges[key] ?: ChartRange.ALL.id)
            putJsonArray("averages") { if (key == "measure:WEIGHT") add(7) }
            putJsonArray("points") { data?.points.orEmpty().forEach { addJsonObject { put("time", it.time); put("value", it.value) } } }
            put("drawings", Json.parseToJsonElement(drawings))
        }.toString()
    }
    input?.let { loaded ->
        AndroidView(
            modifier = Modifier.fillMaxSize().systemBarsPadding(),
            factory = { context ->
                WebView(context).apply {
                    // Without a size of its own the page lays itself out with no height.
                    layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
                    setBackgroundColor(background.toArgb())
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.blockNetworkLoads = true
                    settings.textZoom = 100
                    addJavascriptInterface(ChartHost(loaded, { app.store.saveDrawings(key, it) }, { id -> post { app.store.setPrefs { it.copy(chartRanges = it.chartRanges + (key to id)) } } }, { post { nav.back() } }), "GymHost")
                    loadUrl("file:///android_asset/chart/index.html")
                    web = this
                }
            },
            onRelease = { web = null; it.destroy() },
        )
    }
}

@Composable
fun ProfileTab() {
    val app = LocalApp.current
    val nav = LocalNav.current
    val history by app.store.history.collectAsStateWithLifecycle()
    val exercises by app.store.exercises.collectAsStateWithLifecycle()
    val readings by app.store.readings.collectAsStateWithLifecycle()
    val prefs by app.store.prefs.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf(false) }
    Page(t("Perfil", "Profile"), actions = { IconButton({ nav.go(Screen.Settings) }) { Icon(Icons.Default.Settings, t("Ajustes", "Settings")) } }) { padding ->
        LazyColumn(Modifier.padding(padding).fillMaxSize(), contentPadding = PaddingValues(16.dp, 16.dp, 16.dp, 16.dp + LocalBarSpace.current), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            item { StreakCard(history) }
            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    Stat("${history.size}", t("entrenamientos", "workouts"))
                    Stat("${remember(history) { history.count { monday(dayOf(it.startedAt)) == monday(LocalDate.now()) } }}", t("esta semana", "this week"))
                    Stat("${formatNumber(remember(history, exercises) { history.sumOf { workoutVolume(it, exercises) } } / 1000, 1)} t", t("levantadas", "lifted"))
                }
            }
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Heading(t("Panel de control", "Dashboard"), Modifier.weight(1f))
                    TextButton({ editing = true }) {
                        Icon(Icons.Default.Edit, null, Modifier.size(18.dp))
                        Text(t("Editar", "Edit"), Modifier.padding(start = 6.dp))
                    }
                }
            }
            if (prefs.widgets.isEmpty()) item { Panel(onClick = { editing = true }) { Text(t("Tu panel está vacío", "Your dashboard is empty"), fontWeight = FontWeight.SemiBold); Muted(t("Toca aquí para elegir qué tarjetas quieres ver", "Tap here to choose the cards you want to see")) } }
            items(prefs.widgets, key = { it }) { widget ->
                when (widget) {
                    "lifted" -> LiftedCard(history, exercises)
                    "weeks" -> WeeksCard(history)
                    "muscles" -> MusclesCard(history, exercises)
                    else -> remember(widget, history, readings, exercises) { chartData(app.store, widget) }?.let { data -> MiniChart(data.title, data.points, data.unit, widget) }
                }
            }
        }
    }
    if (editing) EditWidgets(prefs.widgets, exercises, history, { editing = false }) { list -> app.store.setPrefs { it.copy(widgets = list) } }
}

@Composable
private fun Stat(value: String, label: String) = Column(horizontalAlignment = Alignment.CenterHorizontally) {
    Text(value, fontSize = 26.sp, fontWeight = FontWeight.Bold)
    Muted(label)
}

private fun monday(day: LocalDate) = day.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

/** Every card there is: those on the panel, to order or take off, and the rest, to put on. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EditWidgets(current: List<String>, exercises: Map<Long, Exercise>, history: List<Workout>, onDismiss: () -> Unit, onChange: (List<String>) -> Unit) {
    val done = remember(history, exercises) { history.flatMap { w -> w.exercises.map { it.exerciseId } }.distinct().mapNotNull { exercises[it] } }
    val options = remember(done) {
        listOf("lifted" to t("Peso levantado", "Weight lifted"), "weeks" to t("Entrenamientos por semana", "Workouts per week"), "muscles" to t("Músculos trabajados", "Muscles trained")) +
            Measure.entries.map { "measure:${it.name}" to it.label } +
            done.flatMap { e -> chartsFor(e.category).map { "exercise:${e.id}:${it.name}" to "${e.name} · ${it.label}" } }
    }
    val labels = options.toMap()
    fun move(from: Int, to: Int) = onChange(current.toMutableList().apply { add(to, removeAt(from)) })
    ModalBottomSheet(onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = MaterialTheme.colorScheme.background) {
        LazyColumn(Modifier.fillMaxHeight(.85f), contentPadding = PaddingValues(16.dp, 0.dp, 16.dp, 32.dp)) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Heading(t("Editar panel", "Edit dashboard"), Modifier.weight(1f))
                    TextButton(onDismiss) { Text(t("Hecho", "Done")) }
                }
                Muted(t("EN TU PANEL", "ON YOUR DASHBOARD"), Modifier.padding(top = 8.dp, bottom = 4.dp))
                if (current.isEmpty()) Muted(t("Ninguna tarjeta. Añade las que quieras de la lista de abajo.", "No cards. Add the ones you want from the list below."))
            }
            itemsIndexed(current, key = { _, key -> "on$key" }) { i, key ->
                val label = labels[key] ?: t("Ejercicio", "Exercise")
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton({ onChange(current - key) }) { Icon(Icons.Default.RemoveCircle, t("Quitar $label", "Remove $label"), tint = MaterialTheme.colorScheme.error) }
                    Text(label, Modifier.weight(1f))
                    IconButton({ move(i, i - 1) }, enabled = i > 0) { Icon(Icons.Default.KeyboardArrowUp, t("Subir $label", "Move $label up")) }
                    IconButton({ move(i, i + 1) }, enabled = i < current.lastIndex) { Icon(Icons.Default.KeyboardArrowDown, t("Bajar $label", "Move $label down")) }
                }
            }
            item { Muted(t("PARA AÑADIR", "TO ADD"), Modifier.padding(top = 20.dp, bottom = 4.dp)) }
            items(options.filter { it.first !in current }, key = { "off${it.first}" }) { (key, label) ->
                Row(Modifier.fillMaxWidth().clickable { onChange(current + key) }, verticalAlignment = Alignment.CenterVertically) {
                    IconButton({ onChange(current + key) }) { Icon(Icons.Default.AddCircle, t("Añadir $label", "Add $label"), tint = Green) }
                    Text(label)
                }
            }
            item { Muted(t("Los ejercicios salen aquí cuando los haces por primera vez.", "Exercises show up here once you have done them."), Modifier.padding(top = 12.dp)) }
        }
    }
}

/** How the kilos lifted evolve, in all sessions or in one kind of them. */
@Composable
private fun LiftedCard(history: List<Workout>, exercises: Map<Long, Exercise>) {
    val nav = LocalNav.current
    val names = remember(history) { history.groupingBy { it.name }.eachCount().filter { it.value > 1 }.entries.sortedByDescending { it.value }.map { it.key } }
    var picked by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf<String?>(null) }
    val name = picked?.takeIf { it in names }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        MiniChart(t("Peso levantado", "Weight lifted"), remember(history, exercises, name) { liftedSeries(history, exercises, name) }, "kg", if (name == null) "lifted" else "lifted:$name")
        if (names.isNotEmpty()) Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            (listOf<String?>(null) + names).forEach { option -> FilterChip(option == name, { picked = option }, { Text(option ?: t("Todos", "All")) }, shape = RoundedCornerShape(13.dp)) }
        }
    }
}

@Composable
private fun WeeksCard(history: List<Workout>) = Panel {
    val current = monday(LocalDate.now())
    val counts = remember(history) { history.groupingBy { monday(dayOf(it.startedAt)) }.eachCount() }
    val weeks = (7 downTo 0).map { current.minusWeeks(it.toLong()) }
    val top = maxOf(4, weeks.maxOf { counts[it] ?: 0 })
    Text(t("Entrenamientos por semana", "Workouts per week"), fontWeight = FontWeight.SemiBold)
    Row(Modifier.fillMaxWidth().height(150.dp), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        weeks.forEach { week ->
            val count = counts[week] ?: 0
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(if (count > 0) "$count" else "", fontSize = 12.sp)
                Box(Modifier.fillMaxWidth().height((100f * count / top).coerceAtLeast(3f).dp).clip(RoundedCornerShape(7.dp)).background(if (count > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant))
                Text("${week.dayOfMonth}/${week.monthValue}", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            }
        }
    }
}

@Composable
private fun MusclesCard(history: List<Workout>, exercises: Map<Long, Exercise>) = Panel {
    var days by remember { mutableIntStateOf(7) }
    val sets = remember(history, exercises, days) { setsPerBodyPart(history, exercises, System.currentTimeMillis() - days * 86_400_000L) }
    val top = (sets.filterKeys { it != BodyPart.CARDIO && it != BodyPart.FULL_BODY }.values.maxOrNull() ?: 0).coerceAtLeast(1)
    val idle = MaterialTheme.colorScheme.outlineVariant
    Text(t("Músculos trabajados", "Muscles trained"), fontWeight = FontWeight.SemiBold)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { listOf(7, 30, 90).forEach { FilterChip(days == it, { days = it }, { Text(t("$it días", "$it days")) }, shape = RoundedCornerShape(13.dp)) } }
    Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        listOf(FRONT, BACKSIDE).forEach { figure ->
            Canvas(Modifier.weight(1f).aspectRatio(100f / 200f)) {
                drawFigure(figure, size.width / 100) { part ->
                    val count = sets[part] ?: 0
                    if (count == 0) idle else lerp(Color(0xFFFFC27A), Color(0xFFE8453C), count.toFloat() / top)
                }
            }
        }
        Column(Modifier.weight(1.25f).padding(start = 8.dp)) {
            if (sets.isEmpty()) Muted(t("Sin series en estos días", "No sets in these days"))
            sets.entries.sortedByDescending { it.value }.forEach { (part, count) ->
                Row(Modifier.padding(vertical = 2.dp)) { Text(part.label, Modifier.weight(1f), fontSize = 13.sp, maxLines = 1); Text("$count", fontSize = 13.sp, fontWeight = FontWeight.SemiBold) }
            }
            if (sets.isNotEmpty()) Muted(t("series", "sets"))
        }
    }
}

@Composable
fun SettingsScreen() {
    val app = LocalApp.current
    val nav = LocalNav.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs by app.store.prefs.collectAsStateWithLifecycle()
    var dialog by remember { mutableStateOf<String?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var importing by remember { mutableStateOf<Uri?>(null) }
    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) scope.launch {
            message = runCatching {
                val text = app.store.export()
                withContext(Dispatchers.IO) { context.contentResolver.openOutputStream(uri, "wt")!!.use { it.write(text.toByteArray()) } }
            }.fold({ t("Copia guardada.", "Backup saved.") }, { t("No se ha podido guardar la copia.", "The backup could not be saved.") })
        }
    }
    val import = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { importing = it }
    var strong by remember { mutableStateOf<StrongImport?>(null) }
    val history by app.store.history.collectAsStateWithLifecycle()
    var weights by remember { mutableStateOf<WeightImport?>(null) }
    val pickWeights = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            val read = runCatching {
                withContext(Dispatchers.IO) { readWeights(context.contentResolver.openInputStream(uri)!!.use { it.readBytes().decodeToString() }, app.store.readings.value) }
            }.getOrNull()
            when {
                read == null -> message = t("Ese archivo no tiene una columna de fecha y otra de peso.", "That file doesn't have a date column and a weight column.")
                read.readings.isEmpty() -> message = t("Ya tienes un peso en todos los días de ese archivo.", "You already have a weight on every day in that file.")
                else -> weights = read
            }
        }
    }
    val pickStrong = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            val read = runCatching {
                withContext(Dispatchers.IO) {
                    val text = context.contentResolver.openInputStream(uri)!!.use { it.readBytes().decodeToString() }
                    readStrong(text, app.store.exercises.value.values, englishNames, app.store.history.value)
                }
            }.getOrNull()
            when {
                read == null -> message = t("Ese archivo no es una exportación de Strong.", "That file isn't a Strong export.")
                read.workouts.isEmpty() -> message = t("Ya tienes todos los entrenamientos de ese archivo.", "You already have every workout in that file.")
                else -> strong = read
            }
        }
    }
    Page(t("Ajustes", "Settings"), nav::back) { padding ->
        Column(Modifier.padding(padding).verticalScroll(rememberScrollState()).padding(16.dp)) {
            Heading(t("Apariencia", "Appearance"))
            Option(t("Idioma", "Language"), languageName(prefs.language)) { dialog = "language" }
            Option(t("Tema", "Theme"), themeName(prefs.dark)) { dialog = "theme" }
            Section(t("Pantalla al abrir", "Opening screen"))
            Muted(t("Con un entrenamiento en curso, la app se abre siempre en él.", "With a workout in progress, the app always opens on it."))
            prefs.start.forEachIndexed { i, window ->
                fun change(next: StartWindow) = app.store.setPrefs { p -> p.copy(start = p.start.mapIndexed { j, w -> if (j == i) next else w }) }
                StartRow(window, ::change)
            }
            Option(t("El resto del día", "The rest of the day"), prefs.startOtherwise.label) { dialog = "start" }
            Section(t("Entrenamiento", "Workout"))
            SwitchRow(t("Descanso automático", "Automatic rest"), t("Empieza al marcar una serie", "Starts when you tick a set"), prefs.autoRest) { on -> app.store.setPrefs { it.copy(autoRest = on) } }
            SwitchRow(t("Pantalla encendida", "Keep screen on"), t("Mientras la sesión está abierta", "While the workout is open"), prefs.keepScreenOn) { on -> app.store.setPrefs { it.copy(keepScreenOn = on) } }
            SwitchRow(t("Efectos de sonido", "Sound effects"), t("Al marcar series, en el descanso y al terminar, con el volumen multimedia", "When you tick sets, during rests and when you finish, at media volume"), prefs.sounds) { on -> app.store.setPrefs { it.copy(sounds = on) } }
            SwitchRow(t("Confirmar al eliminar series", "Confirm before deleting sets"), null, prefs.confirmDeleteSet) { on -> app.store.setPrefs { it.copy(confirmDeleteSet = on) } }
            Option(t("Serie anterior", "Previous set"), if (prefs.previousFromTemplate) t("Misma plantilla", "Same template") else t("Cualquier entrenamiento", "Any workout")) { dialog = "previous" }
            Option(t("Discos disponibles", "Available plates"), prefs.plates.joinToString(" · ") { formatNumber(it) }) { dialog = "plates" }
            Section(t("Peso", "Weight"))
            WeighInRow(prefs.weighIn) { next -> app.store.setPrefs { it.copy(weighIn = next) } }
            val widgets = remember { AppWidgetManager.getInstance(context) }
            if (widgets.isRequestPinAppWidgetSupported) Option(t("Widget de peso", "Weight widget"), t("Ponlo en la pantalla de inicio y apunta tu peso sin abrir la app", "Put it on the home screen and log your weight without opening the app")) {
                widgets.requestPinAppWidget(ComponentName(context, WeightWidget::class.java), null, null)
            }
            Section(t("Tus datos", "Your data"))
            Muted(t("Todo se guarda solo en este móvil. Si desinstalas la app se borra: guarda una copia de vez en cuando.", "Everything is kept on this phone only. Uninstalling the app deletes it: save a backup now and then."))
            Option(t("Guardar copia", "Save backup"), t("Un archivo con todo, para otro móvil o por si acaso", "One file with everything, for another phone or just in case")) { export.launch("gym-tracker-${LocalDate.now()}.json") }
            Option(t("Restaurar copia", "Restore backup"), t("Sustituye todo lo que hay en la app", "Replaces everything in the app")) { import.launch(arrayOf("application/json", "application/octet-stream", "text/plain")) }
            Option(t("Importar de Strong", "Import from Strong"), t("El archivo CSV que exporta Strong. Se añade a lo que ya tienes", "The CSV file Strong exports. It adds to what you have")) { pickStrong.launch(arrayOf("text/*", "application/csv", "application/vnd.ms-excel", "application/octet-stream")) }
            Option(t("Importar pesos", "Import weights"), t("Un archivo CSV con una columna de fecha y otra de peso", "A CSV file with a date column and a weight column")) { pickWeights.launch(arrayOf("text/*", "application/csv", "application/vnd.ms-excel", "application/octet-stream")) }
            val imported = history.count { it.source == FROM_STRONG }
            if (imported > 0) Option(t("Quitar lo importado de Strong", "Remove what came from Strong"), t("$imported entrenamientos", "$imported workouts")) { dialog = "unstrong" }
            Section(t("Actualizaciones", "Updates"))
            SwitchRow(t("Avisar de versiones nuevas", "Tell me about new versions"), t("Lo mira al abrir la app. Es lo único para lo que usa internet", "It looks when the app opens. It's all it uses the internet for"), prefs.checkUpdates) { on -> app.store.setPrefs { it.copy(checkUpdates = on) } }
            val update by app.updates.state.collectAsStateWithLifecycle()
            Option(t("Buscar actualizaciones", "Check for updates"), when (update) {
                UpdateState.Checking -> t("Buscando…", "Looking…")
                UpdateState.UpToDate -> t("Tienes la última versión, la ${BuildConfig.VERSION_NAME}", "You have the latest version, ${BuildConfig.VERSION_NAME}")
                UpdateState.NoConnection -> t("No se ha podido mirar. Prueba con conexión", "It couldn't be checked. Try again when online")
                else -> t("Tienes la ${BuildConfig.VERSION_NAME}", "You have ${BuildConfig.VERSION_NAME}")
            }) { app.updates.check() }
            Section(t("Acerca de", "About"))
            Text(t("Los gráficos ampliados usan TradingView Lightweight Charts™, Copyright © 2025 TradingView, Inc., con licencia Apache 2.0. https://www.tradingview.com/", "Expanded charts use TradingView Lightweight Charts™, Copyright © 2025 TradingView, Inc., under the Apache 2.0 licence. https://www.tradingview.com/"), fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    when (dialog) {
        "language" -> Choose("Idioma · Language", listOf(null, "es", "en"), prefs.language, ::languageName, { dialog = null }) { value -> app.store.setPrefs { it.copy(language = value) } }
        "start" -> Choose(t("El resto del día", "The rest of the day"), HomeTab.entries, prefs.startOtherwise, { it.label }, { dialog = null }) { value -> app.store.setPrefs { it.copy(startOtherwise = value) } }
        "unstrong" -> Confirm(t("¿Quitar los entrenamientos importados?", "Remove the imported workouts?"), t("Se borran los que vinieron de Strong. Los hechos aquí se conservan, y puedes volver a importar el archivo.", "Those that came from Strong are deleted. The ones done here stay, and you can import the file again."), t("Quitar", "Remove"), danger = true, { dialog = null }) { app.store.run { removeStrong() } }
        "theme" -> Choose(t("Tema", "Theme"), listOf(null, true, false), prefs.dark, ::themeName, { dialog = null }) { value -> app.store.setPrefs { it.copy(dark = value) } }
        "previous" -> Choose(t("La columna Anterior muestra", "The Previous column shows"), listOf(false, true), prefs.previousFromTemplate, { if (it) t("La última vez con la misma plantilla", "The last time with the same template") else t("La última vez en cualquier entrenamiento", "The last time in any workout") }, { dialog = null }) { value -> app.store.setPrefs { it.copy(previousFromTemplate = value) } }
        "plates" -> AlertDialog({ dialog = null }, { TextButton({ dialog = null }) { Text(t("Hecho", "Done")) } }, title = { Text(t("Discos disponibles", "Available plates")) }, text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                ALL_PLATES.forEach { plate -> SwitchRow("${formatNumber(plate)} kg", null, plate in prefs.plates) { on -> app.store.setPrefs { p -> p.copy(plates = (if (on) p.plates + plate else p.plates - plate).sortedDescending()) } } }
            }
        })
    }
    message?.let { text -> AlertDialog({ message = null }, { TextButton({ message = null }) { Text(t("Vale", "OK")) } }, text = { Text(text) }) }
    weights?.let { found ->
        val from = millisText(found.readings.first().at, "d MMM yyyy")
        val to = millisText(found.readings.last().at, "d MMM yyyy")
        Confirm(
            t("¿Importar ${found.readings.size} pesos?", "Import ${found.readings.size} weights?"),
            t("Del $from al $to.", "From $from to $to.") + (if (found.alreadyHere > 0) t(" En ${found.alreadyHere} días ya tenías un peso y se queda el tuyo.", " ${found.alreadyHere} days already had a weight, which stays.") else ""),
            t("Importar", "Import"), onDismiss = { weights = null },
        ) {
            scope.launch {
                message = runCatching { app.store.addReadings(found.readings) }.fold({ t("Importados ${found.readings.size} pesos.", "Imported ${found.readings.size} weights.") }, { t("No se ha podido importar. No se ha cambiado nada.", "The import failed. Nothing was changed.") })
            }
        }
    }
    strong?.let { found ->
        fun day(at: Long) = millisText(at, "d MMM yyyy")
        val new = found.newExercises.size
        Confirm(
            t("¿Importar ${found.workouts.size} entrenamientos?", "Import ${found.workouts.size} workouts?"),
            t("Del ${day(found.workouts.minOf { it.startedAt })} al ${day(found.workouts.maxOf { it.startedAt })}.", "From ${day(found.workouts.minOf { it.startedAt })} to ${day(found.workouts.maxOf { it.startedAt })}.") +
                (if (new > 0) t(" Se crean $new ejercicios que no tenías.", " $new exercises you didn't have are created.") else "") +
                (if (found.alreadyHere > 0) t(" ${found.alreadyHere} ya estaban y no se repiten.", " ${found.alreadyHere} were already here and aren't repeated.") else "") +
                t(" Lo que ya tienes no cambia, y puedes deshacerlo desde aquí.", " What you have doesn't change, and you can undo it from here."),
            t("Importar", "Import"), onDismiss = { strong = null },
        ) {
            scope.launch {
                message = runCatching { app.store.addFromStrong(found) }.fold({ t("Importados ${found.workouts.size} entrenamientos.", "Imported ${found.workouts.size} workouts.") }, { t("No se ha podido importar. No se ha cambiado nada.", "The import failed. Nothing was changed.") })
            }
        }
    }
    importing?.let { uri ->
        Confirm(t("¿Restaurar esta copia?", "Restore this backup?"), t("Se borra todo lo que hay ahora en la app y se pone lo de la copia. No se puede deshacer.", "Everything in the app now is deleted and replaced by the backup. This can't be undone."), t("Restaurar", "Restore"), danger = true, { importing = null }) {
            scope.launch {
                message = runCatching {
                    val text = withContext(Dispatchers.IO) { context.contentResolver.openInputStream(uri)!!.use { it.readBytes().decodeToString() } }
                    app.store.import(text)
                }.fold({ t("Copia restaurada.", "Backup restored.") }, { t("Ese archivo no es una copia válida. No se ha cambiado nada.", "That file isn't a valid backup. Nothing was changed.") })
            }
        }
    }
}

/** The weigh-in reminder: whether it is on, its time and its days. It needs leave to notify, asked for when it is turned on. */
@Composable
private fun WeighInRow(weighIn: WeighIn, onChange: (WeighIn) -> Unit) {
    val context = LocalContext.current
    var refused by remember { mutableStateOf(false) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted -> if (granted) onChange(weighIn.copy(enabled = true)) else refused = true }
    SwitchRow(t("Recordatorio para pesarte", "Weigh-in reminder"), t("Si ese día ya te has pesado, no avisa", "It stays quiet once you have weighed in that day"), weighIn.enabled) { on ->
        when {
            !on || WeighInReminder.allowed(context) -> onChange(weighIn.copy(enabled = on))
            Build.VERSION.SDK_INT >= 33 -> ask.launch(Manifest.permission.POST_NOTIFICATIONS)
            else -> refused = true
        }
    }
    if (weighIn.enabled) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Muted(t("A las", "At"))
            TextButton({ android.app.TimePickerDialog(context, { _, hour, min -> onChange(weighIn.copy(minute = hour * 60 + min)) }, weighIn.minute / 60, weighIn.minute % 60, true).show() }) { Text(minuteText(weighIn.minute), fontSize = 16.sp) }
        }
        Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            DayOfWeek.entries.forEach { day ->
                val on = day.value in weighIn.days
                Box(
                    Modifier.size(40.dp).clip(RoundedCornerShape(14.dp)).background(if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant)
                        .toggleable(on, role = Role.Checkbox) { onChange(weighIn.copy(days = if (on) (weighIn.days - day.value).ifEmpty { weighIn.days } else (weighIn.days + day.value).sorted())) }
                        .semantics { contentDescription = day.getDisplayName(TextStyle.FULL, Lang.locale) },
                    contentAlignment = Alignment.Center,
                ) { Text(day.getDisplayName(TextStyle.NARROW, Lang.locale), color = if (on) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.SemiBold) }
            }
        }
    }
    if (refused) AlertDialog(
        { refused = false }, { TextButton({ refused = false; context.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)) }) { Text(t("Abrir ajustes", "Open settings")) } },
        dismissButton = { TextButton({ refused = false }) { Text(t("Cancelar", "Cancel")) } },
        text = { Text(t("Para avisarte, la app necesita permiso para enviar notificaciones.", "To remind you, the app needs leave to send notifications.")) },
    )
}

/** One window: its screen, its two times and whether it is on. */
@Composable
private fun StartRow(window: StartWindow, onChange: (StartWindow) -> Unit) {
    val context = LocalContext.current
    var choosing by remember { mutableStateOf(false) }
    fun pick(minute: Int, onPick: (Int) -> Unit) = android.app.TimePickerDialog(context, { _, hour, min -> onPick(hour * 60 + min) }, minute / 60, minute % 60, true).show()
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(window.tab.label, Modifier.clickable { choosing = true }.padding(top = 6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Muted(t("De", "From"))
                TextButton({ pick(window.from) { onChange(window.copy(from = it)) } }, enabled = window.enabled) { Text(minuteText(window.from), fontSize = 16.sp) }
                Muted(t("a", "to"))
                TextButton({ pick(window.to) { onChange(window.copy(to = it)) } }, enabled = window.enabled) { Text(minuteText(window.to), fontSize = 16.sp) }
            }
        }
        Switch(window.enabled, { onChange(window.copy(enabled = it)) })
    }
    if (choosing) Choose(t("Pantalla", "Screen"), HomeTab.entries, window.tab, { it.label }, { choosing = false }) { onChange(window.copy(tab = it)) }
}

private fun languageName(code: String?) = when (code) { null -> t("Como el móvil", "Same as phone"); "es" -> "Español"; else -> "English" }

private fun themeName(dark: Boolean?) = when (dark) { null -> t("Como el móvil", "Same as phone"); true -> t("Oscuro", "Dark"); false -> t("Claro", "Light") }

@Composable
private fun Section(title: String) = Heading(title, Modifier.padding(top = 26.dp, bottom = 6.dp))

@Composable
private fun Option(title: String, text: String, onClick: () -> Unit) = Column(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 10.dp)) {
    Text(title)
    Muted(text)
}
