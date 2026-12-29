package app.gymtracker.ui

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.gymtracker.domain.*
import java.time.Instant
import java.time.ZoneId

@Composable
fun SessionScreen(workout: Workout) {
    val app = LocalApp.current
    val nav = LocalNav.current
    val exercises by app.store.exercises.collectAsStateWithLifecycle()
    val prefs by app.store.prefs.collectAsStateWithLifecycle()
    val time = now()
    var dialog by remember { mutableStateOf<String?>(null) }
    val view = LocalView.current
    DisposableEffect(prefs.keepScreenOn) {
        view.keepScreenOn = prefs.keepScreenOn
        onDispose { view.keepScreenOn = false }
    }
    val elapsed = formatClock((time - workout.startedAt) / 1000)

    fun finish(final: Workout) {
        app.store.run {
            val id = save(final.finished(System.currentTimeMillis()).copy(id = 0))
            setActive(null)
            app.rest.stop()
            nav.sessionOpen = false
            nav.go(Screen.Summary(id))
        }
    }

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton({ nav.sessionOpen = false }) { Icon(Icons.Default.KeyboardArrowDown, t("Minimizar", "Minimise")) }
            FilledTonalIconButton({ dialog = "timer" }) { Icon(Icons.Default.Timer, t("Temporizador", "Timer")) }
            Clock(elapsed, Modifier.weight(1f))
            TextButton({ dialog = "finish" }) { Text(t("TERMINAR", "FINISH"), letterSpacing = 1.sp, fontWeight = FontWeight.SemiBold) }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Editor(workout, app.store::setActive, header = {
            item { WorkoutHeader(workout, elapsed, app.store::setActive) }
        }, footer = {
            item { TextButton({ dialog = "cancel" }, Modifier.fillMaxWidth()) { Text(t("CANCELAR ENTRENAMIENTO", "CANCEL WORKOUT"), color = MaterialTheme.colorScheme.error, letterSpacing = 1.sp) } }
        })
    }

    when (dialog) {
        "cancel" -> Confirm(t("¿Descartar entrenamiento?", "Discard workout?"), t("Se pierde todo lo apuntado en esta sesión y no se puede deshacer.", "Everything logged in this workout is lost. This can't be undone."), t("Descartar", "Discard"), danger = true, { dialog = null }) {
            app.rest.stop()
            app.store.setActive(null)
            nav.sessionOpen = false
        }
        "timer" -> TimerDialog { dialog = null }
        "finish" -> {
            val pending = workout.exercises.flatMap { e -> exercises[e.exerciseId]?.let { x -> e.sets.filter { !it.done && it.isComplete(x.category) } }.orEmpty() }.map { it.uid }.toSet()
            val done = workout.exercises.any { e -> e.sets.any { it.done } }
            if (pending.isNotEmpty()) AlertDialog(
                onDismissRequest = { dialog = null },
                title = { Text(t("Hay series sin marcar", "Some sets aren't ticked")) },
                text = { Text(if (pending.size == 1) t("Una serie tiene datos pero no está marcada como hecha.", "One set has data but isn't ticked as done.") else t("${pending.size} series tienen datos pero no están marcadas como hechas.", "${pending.size} sets have data but aren't ticked as done.")) },
                confirmButton = {
                    Column(horizontalAlignment = Alignment.End) {
                        TextButton({ dialog = null; finish(workout.copy(exercises = workout.exercises.map { e -> e.copy(sets = e.sets.map { if (it.uid in pending) it.copy(done = true) else it }) })) }) { Text(t("Marcarlas y terminar", "Tick them and finish")) }
                        if (done) TextButton({ dialog = null; finish(workout) }) { Text(t("Terminar sin ellas", "Finish without them"), color = MaterialTheme.colorScheme.error) }
                        TextButton({ dialog = null }) { Text(t("Seguir entrenando", "Keep training")) }
                    }
                },
            )
            else if (!done) AlertDialog(
                { dialog = null }, { TextButton({ dialog = null }) { Text(t("Seguir entrenando", "Keep training")) } },
                title = { Text(t("Aún no hay series hechas", "No sets done yet")) }, text = { Text(t("Marca al menos una serie para guardar el entrenamiento, o cancélalo desde el final de la lista.", "Tick at least one set to save the workout, or cancel it at the end of the list.")) },
            )
            else Confirm(t("¿Terminar el entrenamiento?", "Finish the workout?"), null, t("Terminar", "Finish"), onDismiss = { dialog = null }) { finish(workout) }
        }
    }
}

/** The rest that is running, or else how long the session has lasted. */
@Composable
private fun Clock(elapsed: String, modifier: Modifier) {
    val rest by LocalApp.current.rest.current.collectAsStateWithLifecycle()
    val left = rest?.left(now(100)) ?: 0
    Text(
        if (left > 0) (if (rest?.work == true) t("En marcha", "Running") else t("Descanso", "Rest")) + " " + formatClock((left + 999) / 1000) else elapsed,
        modifier, textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        color = if (left > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/** Name, note and times, with their menu. `subtitle` is the clock or the date. */
@Composable
fun WorkoutHeader(workout: Workout, subtitle: String, onChange: (Workout) -> Unit) {
    var menu by remember { mutableStateOf(false) }
    var dialog by remember { mutableStateOf<String?>(null) }
    val gap = if (workout.icon != null) 10.dp else 0.dp
    Column(Modifier.padding(start = 14.dp, end = 4.dp, top = 12.dp, bottom = gap)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (workout.icon != null) BadgeIcon(workout.icon, workout.color, modifier = Modifier.padding(end = 12.dp).clickable { dialog = "icon" })
            Text(workout.name, Modifier.weight(1f).clickable { dialog = "name" }, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Box {
                IconButton({ menu = true }) { Icon(Icons.Default.MoreHoriz, t("Opciones del entrenamiento", "Workout options"), tint = MaterialTheme.colorScheme.primary) }
                DropdownMenu(menu, { menu = false }) {
                    MenuItem(t("Cambiar nombre", "Rename"), Icons.Default.Edit) { menu = false; dialog = "name" }
                    if (workout.kind == Kind.TEMPLATE) MenuItem(if (workout.icon == null) t("Poner icono", "Add icon") else t("Icono y color", "Icon and colour"), Icons.Default.Palette) { menu = false; dialog = "icon" }
                    if (workout.kind != Kind.TEMPLATE) MenuItem(t("Ajustar inicio y fin", "Adjust start and end"), Icons.Default.Schedule) { menu = false; dialog = "times" }
                    MenuItem(if (workout.note.isEmpty()) t("Añadir nota", "Add note") else t("Editar nota", "Edit note"), Icons.Default.Description) { menu = false; dialog = "note" }
                }
            }
        }
        if (subtitle.isNotEmpty()) Muted(subtitle, Modifier.padding(top = gap))
        if (workout.note.isNotEmpty()) Text(workout.note, Modifier.clickable { dialog = "note" }.padding(vertical = 8.dp))
    }
    when (dialog) {
        "name" -> TextPrompt(t("Nombre", "Name"), workout.name, onDismiss = { dialog = null }) { onChange(workout.copy(name = it)) }
        "note" -> TextPrompt(t("Nota", "Note"), workout.note, singleLine = false, allowEmpty = true, onDismiss = { dialog = null }) { onChange(workout.copy(note = it)) }
        "icon" -> BadgeDialog(workout.icon, workout.color, { dialog = null }) { icon, color -> onChange(workout.copy(icon = icon, color = color)) }
        "times" -> TimesDialog(workout, { dialog = null }, onChange)
    }
}

fun pickMoment(context: Context, initial: Long, onPick: (Long) -> Unit) {
    val start = Instant.ofEpochMilli(initial).atZone(ZoneId.systemDefault())
    DatePickerDialog(context, { _, year, month, day ->
        TimePickerDialog(context, { _, hour, minute ->
            onPick(start.withYear(year).withDayOfYear(1).withMonth(month + 1).withDayOfMonth(day).withHour(hour).withMinute(minute).withSecond(0).toInstant().toEpochMilli())
        }, start.hour, start.minute, true).show()
    }, start.year, start.monthValue - 1, start.dayOfMonth).show()
}

@Composable
private fun TimesDialog(workout: Workout, onDismiss: () -> Unit, onChange: (Workout) -> Unit) {
    val context = LocalContext.current
    var start by remember { mutableLongStateOf(workout.startedAt) }
    var end by remember { mutableStateOf(workout.endedAt) }
    val problem = when {
        start > System.currentTimeMillis() -> t("El inicio no puede ser futuro.", "The start can't be in the future.")
        end != null && end!! < start -> t("El fin no puede ser anterior al inicio.", "The end can't be before the start.")
        else -> null
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(t("Inicio y fin", "Start and end")) },
        text = {
            Column {
                TextButton({ pickMoment(context, start) { start = it } }) { Text(t("Inicio: ${millisText(start, "d MMM yyyy, H:mm")}", "Start: ${millisText(start, "d MMM yyyy, H:mm")}")) }
                TextButton({ pickMoment(context, end ?: System.currentTimeMillis()) { end = it } }) { Text(t("Fin: ${end?.let { millisText(it, "d MMM yyyy, H:mm") } ?: "al terminar"}", "End: ${end?.let { millisText(it, "d MMM yyyy, H:mm") } ?: "when you finish"}")) }
                if (problem != null) Text(problem, color = MaterialTheme.colorScheme.error)
            }
        },
        confirmButton = { TextButton({ onDismiss(); onChange(workout.copy(startedAt = start, endedAt = end)) }, enabled = problem == null) { Text(t("Guardar", "Save")) } },
        dismissButton = { TextButton(onDismiss) { Text(t("Cancelar", "Cancel")) } },
    )
}

@Composable
private fun TimerDialog(onDismiss: () -> Unit) {
    val timer = LocalApp.current.rest
    val rest by timer.current.collectAsStateWithLifecycle()
    val left = rest?.left(now(200)) ?: 0
    // Worked out here and not while drawing: by then the timer may be gone (skipped, or over).
    val share = rest?.let { (left.toFloat() / it.totalMs).coerceIn(0f, 1f) } ?: 0f
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(t("Temporizador", "Timer")) },
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                if (left > 0) {
                    Text(formatClock((left + 999) / 1000), fontSize = 52.sp, fontWeight = FontWeight.Light)
                    LinearProgressIndicator({ share }, Modifier.fillMaxWidth().padding(vertical = 12.dp))
                    Row {
                        TextButton({ timer.add(-10) }) { Text("−10 s") }
                        TextButton(timer::togglePause) { Text(if (rest?.pausedLeft == null) t("Pausa", "Pause") else t("Seguir", "Resume")) }
                        TextButton({ timer.add(10) }) { Text("+10 s") }
                    }
                } else listOf(listOf(30, 60, 90), listOf(120, 180, 300)).forEach { row ->
                    Row { row.forEach { seconds -> TextButton({ timer.start(0, seconds, "") }, Modifier.weight(1f)) { Text(formatClock(seconds.toLong()), fontSize = 20.sp) } } }
                }
            }
        },
        confirmButton = { TextButton(onDismiss) { Text(t("Cerrar", "Close")) } },
        dismissButton = if (left > 0) ({ TextButton(timer::stop) { Text(t("Omitir", "Skip")) } }) else null,
    )
}

/** The bar over the tabs while a session is minimised. */
@Composable
fun SessionBar(workout: Workout, floating: Boolean = false, onOpen: () -> Unit) {
    val rest by LocalApp.current.rest.current.collectAsStateWithLifecycle()
    val time = now()
    val left = rest?.left(time) ?: 0
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh, onClick = onOpen, modifier = Modifier.fillMaxWidth().padding(horizontal = if (floating) 16.dp else 0.dp),
        shape = if (floating) RoundedCornerShape(22.dp) else androidx.compose.ui.graphics.RectangleShape, shadowElevation = if (floating) 8.dp else 0.dp,
    ) {
        Column(Modifier.padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(workout.name, fontWeight = FontWeight.Bold, maxLines = 1)
            Muted(if (left > 0) (if (rest?.work == true) t("En marcha", "Running") else t("Descanso", "Rest")) + " · " + formatClock((left + 999) / 1000) else formatClock((time - workout.startedAt) / 1000))
        }
    }
}

/** Edits a copy of a template or a finished session. */
@Composable
fun EditScreen(original: Workout) {
    val app = LocalApp.current
    val nav = LocalNav.current
    var draft by remember { mutableStateOf(original) }
    var leaving by remember { mutableStateOf(false) }
    val template = original.kind == Kind.TEMPLATE
    val leave = { if (draft == original) nav.back() else leaving = true }
    androidx.activity.compose.BackHandler(onBack = leave)
    val ok = if (template) draft.exercises.isNotEmpty() else draft.exercises.any { e -> e.sets.any { it.done } }
    Page(if (template) (if (original.id == 0L) t("Nueva plantilla", "New template") else t("Editar plantilla", "Edit template")) else t("Editar entrenamiento", "Edit workout"), leave, {
        TextButton({ app.store.run { save(if (template) draft else draft.finished(draft.startedAt)) }; nav.back() }, enabled = ok) { Text(t("GUARDAR", "SAVE")) }
    }) { padding ->
        Column(Modifier.padding(padding)) {
            Editor(draft, { draft = it }, header = { item { WorkoutHeader(draft, if (template) "" else millisText(draft.startedAt), { draft = it }) } }, footer = {})
        }
    }
    if (leaving) Confirm(t("¿Descartar los cambios?", "Discard the changes?"), null, t("Descartar", "Discard"), danger = true, { leaving = false }) { nav.back() }
}

fun shareText(context: Context, text: String) =
    context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), null))

fun workoutText(workout: Workout, exercises: Map<Long, Exercise>): String = buildString {
    appendLine(workout.name)
    appendLine(millisText(workout.startedAt))
    for (entry in workout.exercises) {
        val exercise = exercises[entry.exerciseId] ?: continue
        appendLine()
        appendLine(exercise.name)
        entry.sets.forEach { appendLine("${it.type.letter ?: "·"} ${describeSet(exercise, it)}") }
    }
}

@Composable
fun SummaryScreen(id: Long) {
    val app = LocalApp.current
    val nav = LocalNav.current
    val history by app.store.history.collectAsStateWithLifecycle()
    val templates by app.store.templates.collectAsStateWithLifecycle()
    val workout = history.firstOrNull { it.id == id }
    val context = LocalContext.current
    var asked by remember { mutableStateOf(false) }
    val fresh = remember { nav.celebrated != id }
    // The question about the template waits until the party has been seen.
    var settled by remember { mutableStateOf(!fresh) }
    LaunchedEffect(id) {
        if (!fresh) return@LaunchedEffect
        nav.celebrated = id
        if (app.store.prefs.value.sounds) playChime(context)
        kotlinx.coroutines.delay(CELEBRATION_MS)
        settled = true
    }
    Page("", nav::back) { padding ->
        if (workout == null) return@Page
        LazyColumn(Modifier.padding(padding).fillMaxSize(), contentPadding = PaddingValues(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            item {
                Stars(fresh)
                Spacer(Modifier.height(12.dp))
                Text(t("¡Enhorabuena!", "Congratulations!"), fontSize = 26.sp, fontWeight = FontWeight.Bold)
                Muted(t("Este es tu entrenamiento número ${history.size}", "This is workout number ${history.size}"))
                Spacer(Modifier.height(24.dp))
                WorkoutCard(workout) { nav.back(); nav.go(Screen.WorkoutDetail(id)) }
            }
        }
        if (fresh) Confetti()
        val template = templates.firstOrNull { it.id == workout.templateId }
        if (!asked && settled) {
            if (template == null) Confirm(t("¿Guardar como plantilla?", "Save as a template?"), t("Así podrás repetir este entrenamiento cuando quieras.", "So you can repeat this workout whenever you like."), t("Guardar", "Save"), onDismiss = { asked = true }) {
                app.store.run { save(workout.restarted(Kind.TEMPLATE, 0, null)) }
            }
            else if (differs(template, workout)) TemplateChoice(template, onKeep = { asked = true }) { change -> asked = true; app.store.run { save(change(workout)) } }
        }
    }
}

/** What becomes of the template after a session that did something else: nothing, its weights, or all of it. */
@Composable
private fun TemplateChoice(template: Workout, onKeep: () -> Unit, onChange: ((Workout) -> Workout) -> Unit) = AlertDialog(
    onDismissRequest = onKeep,
    title = { Text(t("¿Qué hago con «${template.name}»?", "What about “${template.name}”?")) },
    text = { Text(t("Hoy no has hecho exactamente lo que decía la plantilla. Elijas lo que elijas, el entrenamiento queda en tu historial.", "You didn't do exactly what the template said today. Whatever you choose, the workout stays in your history.")) },
    confirmButton = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            val wide = Modifier.fillMaxWidth().heightIn(min = 50.dp)
            Button({ onChange(template::withWeightsOf) }, wide, shape = MaterialTheme.shapes.small) { Text(t("Actualizar solo los pesos", "Update the weights only")) }
            FilledTonalButton({ onChange(template::replacedBy) }, wide, shape = MaterialTheme.shapes.small) { Text(t("Actualizar pesos y ejercicios", "Update weights and exercises")) }
            OutlinedButton(onKeep, wide, shape = MaterialTheme.shapes.small) { Text(t("Dejarla como estaba", "Leave it as it was")) }
        }
    },
)
