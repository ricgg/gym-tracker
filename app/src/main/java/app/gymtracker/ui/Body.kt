package app.gymtracker.ui

import android.annotation.SuppressLint
import android.net.Uri
import android.view.ViewGroup
import android.webkit.JavascriptInterface
import android.webkit.WebView
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.gymtracker.data.Store
import app.gymtracker.domain.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.*
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

@Composable
fun MeasuresTab() {
    val app = LocalApp.current
    val nav = LocalNav.current
    val readings by app.store.readings.collectAsStateWithLifecycle()
    val latest = remember(readings) { readings.groupBy { it.measure }.mapValues { it.value.first() } }
    val weight = remember(readings) { measureSeries(readings.filter { it.measure == Measure.WEIGHT }) }
    Page("Medidas") { padding ->
        LazyColumn(Modifier.padding(padding).fillMaxSize(), contentPadding = PaddingValues(vertical = 8.dp)) {
            item { Panel(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) { Text("Tu peso", fontWeight = FontWeight.SemiBold); WeightEntry() } }
            item { MiniChart("Peso", weight, "kg", Modifier.padding(horizontal = 16.dp, vertical = 8.dp), onExpand = { nav.go(Screen.Chart("measure:WEIGHT")) }) }
            Measure.entries.groupBy { it.part }.forEach { (part, measures) ->
                if (part) item { Heading("Partes del cuerpo", Modifier.padding(16.dp, 20.dp, 16.dp, 8.dp)) }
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
    Page(measure.label, nav::back, { IconButton({ editing = Reading(0, measure, readings.firstOrNull()?.value ?: 0.0, System.currentTimeMillis()) }) { Icon(Icons.Default.Add, "Añadir") } }) { padding ->
        LazyColumn(Modifier.padding(padding).fillMaxSize(), contentPadding = PaddingValues(16.dp)) {
            item {
                MiniChart(measure.label, remember(all) { measureSeries(readings) }, measure.unit, height = 180) { nav.go(Screen.Chart("measure:${measure.name}")) }
                Spacer(Modifier.height(16.dp))
                Button({ editing = Reading(0, measure, readings.firstOrNull()?.value ?: 0.0, System.currentTimeMillis()) }, Modifier.fillMaxWidth().height(48.dp), shape = MaterialTheme.shapes.small) { Text("AÑADIR MEDIDA") }
                Spacer(Modifier.height(16.dp))
                Muted("HISTORIAL")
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
        confirmButton = { TextButton({ onDismiss(); app.store.run { save(reading.copy(value = value!!, at = at)) } }, enabled = value != null) { Text("Guardar") } },
        dismissButton = {
            if (reading.id != 0L) TextButton({ onDismiss(); app.store.run { deleteReading(reading.id) } }) { Text("Eliminar", color = MaterialTheme.colorScheme.error) }
            TextButton(onDismiss) { Text("Cancelar") }
        },
    )
}

private data class ChartData(val title: String, val unit: String, val points: List<Point>)

private fun chartData(store: Store, key: String): ChartData? {
    if (key.startsWith("lifted")) {
        val name = key.substringAfter(':', "").ifEmpty { null }
        return ChartData("Peso levantado" + if (name == null) "" else " · $name", "kg", liftedSeries(store.history.value, store.exercises.value, name))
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

private class ChartHost(private val input: String, private val onSave: (String) -> Unit, private val onClose: () -> Unit) {
    @JavascriptInterface fun load(): String = input
    @JavascriptInterface fun save(drawings: String) = onSave(drawings)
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
            put("title", data?.title ?: "Gráfico")
            put("unit", data?.unit.orEmpty())
            put("theme", if (dark) "dark" else "light")
            put("key", key)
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
                    addJavascriptInterface(ChartHost(loaded, { app.store.saveDrawings(key, it) }, { post { nav.back() } }), "GymHost")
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
    Page("Perfil", actions = { IconButton({ nav.go(Screen.Settings) }) { Icon(Icons.Default.Settings, "Ajustes") } }) { padding ->
        LazyColumn(Modifier.padding(padding).fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            item { StreakCard(history) }
            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    Stat("${history.size}", "entrenamientos")
                    Stat("${remember(history) { history.count { monday(dayOf(it.startedAt)) == monday(LocalDate.now()) } }}", "esta semana")
                    Stat("${formatNumber(remember(history, exercises) { history.sumOf { workoutVolume(it, exercises) } } / 1000, 1)} t", "levantadas")
                }
            }
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Heading("Panel de control", Modifier.weight(1f))
                    TextButton({ editing = true }) {
                        Icon(Icons.Default.Edit, null, Modifier.size(18.dp))
                        Text("Editar", Modifier.padding(start = 6.dp))
                    }
                }
            }
            if (prefs.widgets.isEmpty()) item { Panel(onClick = { editing = true }) { Text("Tu panel está vacío", fontWeight = FontWeight.SemiBold); Muted("Toca aquí para elegir qué tarjetas quieres ver") } }
            items(prefs.widgets, key = { it }) { widget ->
                when (widget) {
                    "lifted" -> LiftedCard(history, exercises)
                    "weeks" -> WeeksCard(history)
                    "muscles" -> MusclesCard(history, exercises)
                    else -> remember(widget, history, readings, exercises) { chartData(app.store, widget) }?.let { data -> MiniChart(data.title, data.points, data.unit) { nav.go(Screen.Chart(widget)) } }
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
        listOf("lifted" to "Peso levantado", "weeks" to "Entrenamientos por semana", "muscles" to "Músculos trabajados") +
            Measure.entries.map { "measure:${it.name}" to it.label } +
            done.flatMap { e -> chartsFor(e.category).map { "exercise:${e.id}:${it.name}" to "${e.name} · ${it.label}" } }
    }
    val labels = options.toMap()
    fun move(from: Int, to: Int) = onChange(current.toMutableList().apply { add(to, removeAt(from)) })
    ModalBottomSheet(onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = MaterialTheme.colorScheme.background) {
        LazyColumn(Modifier.fillMaxHeight(.85f), contentPadding = PaddingValues(16.dp, 0.dp, 16.dp, 32.dp)) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Heading("Editar panel", Modifier.weight(1f))
                    TextButton(onDismiss) { Text("Hecho") }
                }
                Muted("EN TU PANEL", Modifier.padding(top = 8.dp, bottom = 4.dp))
                if (current.isEmpty()) Muted("Ninguna tarjeta. Añade las que quieras de la lista de abajo.")
            }
            itemsIndexed(current, key = { _, key -> "on$key" }) { i, key ->
                val label = labels[key] ?: "Ejercicio"
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton({ onChange(current - key) }) { Icon(Icons.Default.RemoveCircle, "Quitar $label", tint = MaterialTheme.colorScheme.error) }
                    Text(label, Modifier.weight(1f))
                    IconButton({ move(i, i - 1) }, enabled = i > 0) { Icon(Icons.Default.KeyboardArrowUp, "Subir $label") }
                    IconButton({ move(i, i + 1) }, enabled = i < current.lastIndex) { Icon(Icons.Default.KeyboardArrowDown, "Bajar $label") }
                }
            }
            item { Muted("PARA AÑADIR", Modifier.padding(top = 20.dp, bottom = 4.dp)) }
            items(options.filter { it.first !in current }, key = { "off${it.first}" }) { (key, label) ->
                Row(Modifier.fillMaxWidth().clickable { onChange(current + key) }, verticalAlignment = Alignment.CenterVertically) {
                    IconButton({ onChange(current + key) }) { Icon(Icons.Default.AddCircle, "Añadir $label", tint = Green) }
                    Text(label)
                }
            }
            item { Muted("Los ejercicios salen aquí cuando los haces por primera vez.", Modifier.padding(top = 12.dp)) }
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
        MiniChart("Peso levantado", remember(history, exercises, name) { liftedSeries(history, exercises, name) }, "kg") { nav.go(Screen.Chart(if (name == null) "lifted" else "lifted:$name")) }
        if (names.isNotEmpty()) Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            (listOf<String?>(null) + names).forEach { option -> FilterChip(option == name, { picked = option }, { Text(option ?: "Todos") }, shape = RoundedCornerShape(13.dp)) }
        }
    }
}

@Composable
private fun WeeksCard(history: List<Workout>) = Panel {
    val current = monday(LocalDate.now())
    val counts = remember(history) { history.groupingBy { monday(dayOf(it.startedAt)) }.eachCount() }
    val weeks = (7 downTo 0).map { current.minusWeeks(it.toLong()) }
    val top = maxOf(4, weeks.maxOf { counts[it] ?: 0 })
    Text("Entrenamientos por semana", fontWeight = FontWeight.SemiBold)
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
    Text("Músculos trabajados", fontWeight = FontWeight.SemiBold)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { listOf(7, 30, 90).forEach { FilterChip(days == it, { days = it }, { Text("$it días") }, shape = RoundedCornerShape(13.dp)) } }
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
            if (sets.isEmpty()) Muted("Sin series en estos días")
            sets.entries.sortedByDescending { it.value }.forEach { (part, count) ->
                Row(Modifier.padding(vertical = 2.dp)) { Text(part.label, Modifier.weight(1f), fontSize = 13.sp, maxLines = 1); Text("$count", fontSize = 13.sp, fontWeight = FontWeight.SemiBold) }
            }
            if (sets.isNotEmpty()) Muted("series")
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
            }.fold({ "Copia guardada." }, { "No se ha podido guardar la copia." })
        }
    }
    val import = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { importing = it }
    Page("Ajustes", nav::back) { padding ->
        Column(Modifier.padding(padding).verticalScroll(rememberScrollState()).padding(16.dp)) {
            Heading("Apariencia")
            Option("Tema", themeName(prefs.dark)) { dialog = "theme" }
            Section("Entrenamiento")
            SwitchRow("Descanso automático", "Empieza al marcar una serie", prefs.autoRest) { on -> app.store.setPrefs { it.copy(autoRest = on) } }
            SwitchRow("Pantalla encendida", "Mientras la sesión está abierta", prefs.keepScreenOn) { on -> app.store.setPrefs { it.copy(keepScreenOn = on) } }
            SwitchRow("Efectos de sonido", "Al terminar un entrenamiento, con el volumen multimedia", prefs.sounds) { on -> app.store.setPrefs { it.copy(sounds = on) } }
            SwitchRow("Confirmar al eliminar series", null, prefs.confirmDeleteSet) { on -> app.store.setPrefs { it.copy(confirmDeleteSet = on) } }
            Option("Serie anterior", if (prefs.previousFromTemplate) "Misma plantilla" else "Cualquier entrenamiento") { dialog = "previous" }
            Option("Discos disponibles", prefs.plates.joinToString(" · ") { formatNumber(it) }) { dialog = "plates" }
            Section("Tus datos")
            Muted("Todo se guarda solo en este móvil. Si desinstalas la app se borra: guarda una copia de vez en cuando.")
            Option("Guardar copia", "Un archivo con todo, para otro móvil o por si acaso") { export.launch("gym-tracker-${LocalDate.now()}.json") }
            Option("Restaurar copia", "Sustituye todo lo que hay en la app") { import.launch(arrayOf("application/json", "application/octet-stream", "text/plain")) }
            Section("Acerca de")
            Text("Los gráficos ampliados usan TradingView Lightweight Charts™, Copyright © 2025 TradingView, Inc., con licencia Apache 2.0. https://www.tradingview.com/", fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    when (dialog) {
        "theme" -> Choose("Tema", listOf(null, true, false), prefs.dark, ::themeName, { dialog = null }) { value -> app.store.setPrefs { it.copy(dark = value) } }
        "previous" -> Choose("La columna Anterior muestra", listOf(false, true), prefs.previousFromTemplate, { if (it) "La última vez con la misma plantilla" else "La última vez en cualquier entrenamiento" }, { dialog = null }) { value -> app.store.setPrefs { it.copy(previousFromTemplate = value) } }
        "plates" -> AlertDialog({ dialog = null }, { TextButton({ dialog = null }) { Text("Hecho") } }, title = { Text("Discos disponibles") }, text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                ALL_PLATES.forEach { plate -> SwitchRow("${formatNumber(plate)} kg", null, plate in prefs.plates) { on -> app.store.setPrefs { p -> p.copy(plates = (if (on) p.plates + plate else p.plates - plate).sortedDescending()) } } }
            }
        })
    }
    message?.let { text -> AlertDialog({ message = null }, { TextButton({ message = null }) { Text("Vale") } }, text = { Text(text) }) }
    importing?.let { uri ->
        Confirm("¿Restaurar esta copia?", "Se borra todo lo que hay ahora en la app y se pone lo de la copia. No se puede deshacer.", "Restaurar", danger = true, { importing = null }) {
            scope.launch {
                message = runCatching {
                    val text = withContext(Dispatchers.IO) { context.contentResolver.openInputStream(uri)!!.use { it.readBytes().decodeToString() } }
                    app.store.import(text)
                }.fold({ "Copia restaurada." }, { "Ese archivo no es una copia válida. No se ha cambiado nada." })
            }
        }
    }
}

private fun themeName(dark: Boolean?) = when (dark) { null -> "Como el móvil"; true -> "Oscuro"; false -> "Claro" }

@Composable
private fun Section(title: String) = Heading(title, Modifier.padding(top = 26.dp, bottom = 6.dp))

@Composable
private fun Option(title: String, text: String, onClick: () -> Unit) = Column(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 10.dp)) {
    Text(title)
    Muted(text)
}
