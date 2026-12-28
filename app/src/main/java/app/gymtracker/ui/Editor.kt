package app.gymtracker.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Help
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.gymtracker.domain.*
import app.gymtracker.timer.Rest

private data class Focus(val setUid: Long, val field: Field)
private sealed interface Picking {
    data object Add : Picking
    data class Replace(val entryUid: Long) : Picking
}

val setTypeColor = mapOf(SetType.WARMUP to Color(0xFFF5A623), SetType.DROP to Color(0xFF9B51E0), SetType.FAILURE to Color(0xFFEF5350))
private val supersetColors = listOf(Color(0xFF5C6F82), Color(0xFF26A69A), Color(0xFFAB47BC), Color(0xFFFFA726), Color(0xFF42A5F5))
val REST_CHOICES = listOf(0, 15, 30, 45, 60, 75, 90, 105, 120, 150, 180, 210, 240, 300, 360, 420, 480, 600)
fun restText(seconds: Int?) = if (seconds == null || seconds == 0) "Sin descanso" else formatClock(seconds.toLong())

/**
 * The exercises and sets of a session, a template or a finished session. Ticks show in all but
 * templates; rest timers run only in the session under way.
 */
@Composable
fun Editor(workout: Workout, onChange: (Workout) -> Unit, header: LazyListScope.() -> Unit, footer: LazyListScope.() -> Unit) {
    val app = LocalApp.current
    val nav = LocalNav.current
    val haptics = LocalHapticFeedback.current
    val exercises by app.store.exercises.collectAsStateWithLifecycle()
    val history by app.store.history.collectAsStateWithLifecycle()
    val prefs by app.store.prefs.collectAsStateWithLifecycle()
    val rest by app.rest.current.collectAsStateWithLifecycle()
    val live = workout.kind == Kind.ACTIVE
    var focus by remember { mutableStateOf<Focus?>(null) }
    var typed by remember(focus) { mutableStateOf<String?>(null) }
    var restPad by remember { mutableStateOf(false) }
    var picking by remember { mutableStateOf<Picking?>(null) }
    var plates by remember { mutableStateOf<Pair<Double, Double>?>(null) }
    val latest by rememberUpdatedState(workout)
    val update: (Workout) -> Unit = onChange

    val before = if (live || workout.kind == Kind.TEMPLATE) Long.MAX_VALUE else workout.startedAt
    val previous = remember(workout.exercises.map { it.exerciseId }, history, prefs.previousFromTemplate) {
        workout.exercises.associate { e ->
            e.exerciseId to previousEntry(e.exerciseId, history, before, workout.templateId.takeIf { prefs.previousFromTemplate && it != null })
        }
    }

    picking?.let { mode ->
        val single = mode is Picking.Replace
        ExercisePicker(single, onBack = { picking = null }) { ids, superset ->
            picking = null
            val chosen = ids.mapNotNull { exercises[it] }
            if (mode is Picking.Replace) chosen.firstOrNull()?.let { update(latest.replaceExercise(mode.entryUid, it)) }
            else {
                val group = if (superset) latest.nextSuperset() else null
                update(latest.copy(exercises = latest.exercises + chosen.map {
                    newEntry(it, previousEntry(it.id, history, before), group)
                }))
            }
        }
        return
    }

    val order = workout.exercises.flatMap { e -> exercises[e.exerciseId]?.let { x -> e.sets.flatMap { s -> fieldsOf(x.category).map { Focus(s.uid, it) } } }.orEmpty() }
    val focused = focus?.let { f -> workout.exercises.firstNotNullOfOrNull { e -> e.sets.firstOrNull { it.uid == f.setUid }?.let { Triple(e, it, f.field) } } }
    BackHandler(focused != null || restPad) { focus = null; restPad = false }

    fun setField(value: Double?) = focus?.let { f -> update(latest.editSet(f.setUid) { it.write(f.field, value) }) }

    fun tick(entry: ExerciseEntry, set: SetEntry, before: SetEntry?) {
        val exercise = exercises[entry.exerciseId] ?: return
        if (set.done) {
            update(latest.editSet(set.uid) { it.copy(done = false) })
            if (live && rest?.setUid == set.uid) app.rest.stop()
            return
        }
        // Ticking a running set keeps the time it was set to; without one, what the stopwatch says.
        val filled = (if (set.runningSince != null && set.seconds == null) set.stopped(System.currentTimeMillis()) else set.copy(runningSince = null)).filledFrom(before)
        if (live && rest?.setUid == set.uid) app.rest.stop()
        if (!filled.isComplete(exercise.category)) {
            fieldsOf(exercise.category).firstOrNull { filled.read(it) == null }?.let { restPad = false; focus = Focus(set.uid, it) }
            return
        }
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        val next = latest.editSet(set.uid) { filled.copy(done = true) }
        update(next)
        if (focus?.setUid == set.uid) focus = null
        if (live && prefs.autoRest && (set.restSec ?: 0) > 0) {
            val up = next.nextUp(entry.uid)
            app.rest.start(set.uid, set.restSec!!, up?.let { (e, s) ->
                val x = exercises[e.exerciseId]
                val target = s.takeIf { x != null && it.isComplete(x.category) } ?: previousSet(e.sets, e.sets.indexOf(s), previous[e.exerciseId])
                "Siguiente: ${x?.name.orEmpty()}" + if (x != null && target != null) " · ${describeSet(x, target.copy(rpe = null))}" else ""
            } ?: "Última serie hecha")
        }
    }

    /** Starts the set's stopwatch, or stops it and ticks the set with the time it ran. */
    fun run(entry: ExerciseEntry, set: SetEntry, before: SetEntry?) {
        val exercise = exercises[entry.exerciseId] ?: return
        val now = System.currentTimeMillis()
        if (set.runningSince != null) return tick(entry, set.stopped(now), before)
        focus = null
        restPad = false
        val goal = set.seconds ?: before?.seconds
        update(latest.copy(exercises = latest.exercises.map { e ->
            e.copy(sets = e.sets.map { if (it.uid == set.uid) it.copy(runningSince = now, seconds = goal) else it.copy(runningSince = null) })
        }))
        if (goal != null) app.rest.start(set.uid, goal, exercise.name, work = true) else app.rest.stop()
    }

    Column(Modifier.fillMaxSize()) {
        LazyColumn(Modifier.weight(1f).fillMaxWidth(), contentPadding = PaddingValues(bottom = 40.dp)) {
            header()
            items(workout.exercises, key = { it.uid }) { entry ->
                val exercise = exercises[entry.exerciseId]
                if (exercise != null) EntryCard(
                    workout, entry, exercise, previous[entry.exerciseId], rest.takeIf { live }, focus, typed, prefs.confirmDeleteSet,
                    onUpdate = update,
                    onFocus = { set, field -> restPad = false; focus = Focus(set.uid, field) },
                    onTick = { set, previousSet -> tick(entry, set, previousSet) },
                    onRun = { set, previousSet -> run(entry, set, previousSet) },
                    onRest = { focus = null; restPad = true },
                    onReplace = { picking = Picking.Replace(entry.uid) },
                    onOpen = { nav.go(Screen.ExerciseDetail(exercise.id)); nav.sessionOpen = false },
                )
            }
            item {
                TextButton({ focus = null; picking = Picking.Add }, Modifier.fillMaxWidth().padding(top = 8.dp)) { Text("AÑADIR EJERCICIO", letterSpacing = 1.sp) }
            }
            footer()
        }
        if (focused != null) {
            val (entry, set, field) = focused
            val exercise = exercises[entry.exerciseId]
            Keypad(
                field, set.rpe, exercise?.category == Category.BARBELL,
                onKey = { key -> field.press(typed.orEmpty(), key).let { typed = it; setField(field.parse(it)) } },
                onErase = { (typed ?: field.typedFrom(set.read(field))).dropLast(1).let { typed = it; setField(field.parse(it)) } },
                onStep = { step ->
                    val base = set.read(field) ?: previousSet(entry.sets, entry.sets.indexOf(set), previous[entry.exerciseId])?.read(field) ?: 0.0
                    typed = null
                    setField(Math.round((base + step).coerceAtLeast(0.0) * 100) / 100.0)
                },
                onRpe = { value -> update(latest.editSet(set.uid) { it.copy(rpe = value) }) },
                onPlates = {
                    val weight = set.weight ?: previousSet(entry.sets, entry.sets.indexOf(set), previous[entry.exerciseId])?.weight
                    if (weight != null && exercise != null) plates = weight to exercise.barKg
                },
                onNext = { focus = order.getOrNull(order.indexOf(focus) + 1) },
                onHide = { focus = null },
            )
        } else if (restPad && rest != null) RestPad(
            rest?.pausedLeft != null, app.rest::togglePause, app.rest::add, app.rest::reset,
            { app.rest.stop(); restPad = false }, { restPad = false },
        )
    }
    plates?.let { (weight, bar) -> PlatesDialog(weight, bar, prefs.plates) { plates = null } }
}

@Composable
private fun EntryCard(
    workout: Workout, entry: ExerciseEntry, exercise: Exercise, previous: ExerciseEntry?, rest: Rest?, focus: Focus?, typed: String?, confirmDelete: Boolean,
    onUpdate: (Workout) -> Unit, onFocus: (SetEntry, Field) -> Unit, onTick: (SetEntry, SetEntry?) -> Unit, onRun: (SetEntry, SetEntry?) -> Unit, onRest: () -> Unit,
    onReplace: () -> Unit, onOpen: () -> Unit,
) {
    val app = LocalApp.current
    var menu by remember { mutableStateOf(false) }
    var metrics by remember { mutableStateOf(false) }
    var dialog by remember { mutableStateOf<String?>(null) }
    val fields = fieldsOf(exercise.category)
    val ticks = workout.kind != Kind.TEMPLATE
    val latest by rememberUpdatedState(workout)
    val stripe = entry.superset?.let { supersetColors[it % supersetColors.size] }

    Column(Modifier.fillMaxWidth().padding(top = 14.dp).drawBehind { if (stripe != null) drawRect(stripe, size = Size(5.dp.toPx(), size.height)) }.padding(start = if (stripe != null) 5.dp else 0.dp)) {
        Row(Modifier.padding(start = 14.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(exercise.name, Modifier.weight(1f).clickable(onClick = onOpen).padding(vertical = 8.dp), color = MaterialTheme.colorScheme.primary, fontSize = 17.sp, fontWeight = FontWeight.Medium)
            if (ticks) Box {
                val metric = entry.metric
                val previousVolume = previous?.let { entryVolume(exercise, it, workout.bodyweight) }
                if (metric == null) IconButton({ metrics = true }) { Icon(Icons.Default.Timeline, "Métrica de enfoque", tint = MaterialTheme.colorScheme.primary) }
                else TextButton({ metrics = true }) { Text(metricValue(metric, exercise, entry, workout.bodyweight, previousVolume)) }
                DropdownMenu(metrics, { metrics = false }) {
                    Muted("Métrica de enfoque", Modifier.padding(12.dp, 4.dp))
                    Metric.entries.forEach { option ->
                        DropdownMenuItem(
                            { Text(option.label) },
                            { metrics = false; onUpdate(latest.edit(entry.uid) { it.copy(metric = option.takeIf { o -> o != metric }) }) },
                            trailingIcon = { Muted(metricValue(option, exercise, entry, workout.bodyweight, previousVolume)) },
                        )
                    }
                }
            }
            Box {
                IconButton({ menu = true }) { Icon(Icons.Default.MoreHoriz, "Opciones de ${exercise.name}", tint = MaterialTheme.colorScheme.primary) }
                DropdownMenu(menu, { menu = false }) {
                    fun pick(action: () -> Unit) = { menu = false; action() }
                    MenuItem(if (entry.note.isEmpty()) "Añadir nota" else "Editar nota", Icons.Default.Description, onClick = pick { dialog = "note" })
                    MenuItem(if (exercise.stickyNote.isEmpty()) "Añadir nota fija" else "Editar nota fija", Icons.Default.PushPin, onClick = pick { dialog = "sticky" })
                    if (exercise.category.fields == Fields.WEIGHT_REPS) MenuItem("Añadir calentamiento", Icons.Default.Whatshot, onClick = pick {
                        val working = entry.sets.firstOrNull { it.type != SetType.WARMUP }
                        val weight = working?.weight ?: previous?.sets?.firstOrNull { it.counts }?.weight
                        val minimum = if (exercise.category == Category.BARBELL) exercise.barKg else 2.5
                        val steps = weight?.let { warmupSets(it, minimum) }?.ifEmpty { null } ?: listOf(null to null)
                        onUpdate(latest.edit(entry.uid) { e ->
                            e.copy(sets = steps.map { (kg, reps) -> SetEntry(newUid(), SetType.WARMUP, kg, reps, restSec = exercise.warmupRestSec) } + e.sets)
                        })
                    })
                    MenuItem("Tiempos de descanso", Icons.Default.Timer, onClick = pick { dialog = "rest" })
                    HorizontalDivider()
                    MenuItem("Reemplazar ejercicio", Icons.Default.SwapHoriz, onClick = pick(onReplace))
                    if (entry.superset == null) { if (workout.exercises.size > 1) MenuItem("Crear superserie", Icons.Default.Link, onClick = pick { dialog = "superset" }) }
                    else MenuItem("Salir de la superserie", Icons.Default.LinkOff, onClick = pick { onUpdate(latest.leaveSuperset(entry.uid)) })
                    if (workout.exercises.first().uid != entry.uid) MenuItem("Mover arriba", Icons.Default.ArrowUpward, onClick = pick { onUpdate(latest.moveExercise(entry.uid, -1)) })
                    if (workout.exercises.last().uid != entry.uid) MenuItem("Mover abajo", Icons.Default.ArrowDownward, onClick = pick { onUpdate(latest.moveExercise(entry.uid, 1)) })
                    HorizontalDivider()
                    MenuItem("Preferencias", Icons.Default.Tune, onClick = pick { dialog = "prefs" })
                    MenuItem("Eliminar ejercicio", Icons.Default.Close, danger = true, onClick = pick { dialog = "delete" })
                }
            }
        }
        if (exercise.stickyNote.isNotEmpty()) NoteLine(exercise.stickyNote, sticky = true) { dialog = "sticky" }
        if (entry.note.isNotEmpty()) NoteLine(entry.note, sticky = false) { dialog = "note" }

        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Column1("SERIE", Modifier.width(46.dp))
            Column1("ANTERIOR", Modifier.weight(1.15f))
            fields.forEach { Column1(if (it == Field.WEIGHT) weightTitle(exercise.category) else it.title, Modifier.weight(1f)) }
            if (ticks) Icon(Icons.Default.Check, null, Modifier.width(48.dp).size(18.dp))
        }
        entry.sets.forEachIndexed { index, set ->
            key(set.uid) {
                SetRow(
                    set, number = entry.sets.take(index + 1).count { it.type != SetType.WARMUP }, exercise, previousSet(entry.sets, index, previous), fields, ticks,
                    focusedField = focus?.takeIf { it.setUid == set.uid }?.field, typed, confirmDelete,
                    onType = { type -> onUpdate(latest.editSet(set.uid) { it.copy(type = type, restSec = if (type == SetType.DROP) null else it.restSec) }) },
                    onUsePrevious = { p -> onUpdate(latest.editSet(set.uid) { it.copy(weight = p.weight, reps = p.reps, seconds = p.seconds, km = p.km, kmh = p.kmh) }) },
                    onFocus = { onFocus(set, it) },
                    onTick = { onTick(set, previousSet(entry.sets, index, previous)) },
                    onNoRest = { onUpdate(latest.editSet(set.uid) { it.copy(restSec = null) }) },
                    onDelete = { onUpdate(latest.removeSet(set.uid)); if (rest?.setUid == set.uid) app.rest.stop() },
                )
                if (workout.kind == Kind.ACTIVE && !set.done && Field.TIME in fields) {
                    val previousSet = previousSet(entry.sets, index, previous)
                    RunLine(set, set.seconds ?: previousSet?.seconds) { onRun(set, previousSet) }
                }
                RestLine(set, rest?.takeIf { it.setUid == set.uid && !it.work }, onRest) { seconds -> onUpdate(latest.editSet(set.uid) { it.copy(restSec = seconds.takeIf { s -> s > 0 }) }) }
            }
        }
        val nextRest = entry.sets.lastOrNull { it.type != SetType.WARMUP }?.let { it.restSec ?: 0 } ?: exercise.restSec
        TextButton({ onUpdate(latest.addSet(entry.uid, exercise)) }, Modifier.fillMaxWidth()) {
            Text("AÑADIR SERIE" + if (nextRest > 0) " (${restText(nextRest)})" else "", letterSpacing = 1.sp)
        }
    }

    when (dialog) {
        "note" -> TextPrompt("Nota de hoy", entry.note, singleLine = false, allowEmpty = true, onDismiss = { dialog = null }) { text -> onUpdate(latest.edit(entry.uid) { it.copy(note = text) }) }
        "sticky" -> TextPrompt("Nota fija del ejercicio", exercise.stickyNote, singleLine = false, allowEmpty = true, onDismiss = { dialog = null }) { text -> app.store.run { save(exercise.copy(stickyNote = text)) } }
        "delete" -> Confirm("¿Eliminar ${exercise.name}?", "Se quitan también sus series.", "Eliminar", danger = true, { dialog = null }) { onUpdate(latest.removeExercise(entry.uid)) }
        "prefs" -> ExercisePrefs(exercise, { dialog = null }) { app.store.run { save(it) } }
        "rest" -> RestDialog(exercise, { dialog = null }) { working, warmup ->
            onUpdate(latest.edit(entry.uid) { e -> e.copy(sets = e.sets.map { it.copy(restSec = (if (it.type == SetType.WARMUP) warmup else working).takeIf { s -> s > 0 }) }) })
            app.store.run { save(exercise.copy(restSec = working, warmupRestSec = warmup)) }
        }
        "superset" -> SupersetDialog(workout, entry, { dialog = null }) { onUpdate(latest.makeSuperset(it + entry.uid)) }
    }
}

private fun weightTitle(category: Category) = when (category) {
    Category.WEIGHTED_BODYWEIGHT -> "+KG"
    Category.ASSISTED_BODYWEIGHT -> "−KG"
    else -> "KG"
}

@Composable
private fun Column1(text: String, modifier: Modifier) = Text(text, modifier, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp, textAlign = TextAlign.Center, maxLines = 1)

@Composable
private fun NoteLine(text: String, sticky: Boolean, onClick: () -> Unit) = Row(
    Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 3.dp).clip(RoundedCornerShape(14.dp))
        .background(if (sticky) Color(0x33F5C542) else MaterialTheme.colorScheme.surfaceVariant).clickable(onClick = onClick).padding(10.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    if (sticky) Icon(Icons.Default.PushPin, "Nota fija", Modifier.padding(end = 8.dp).size(16.dp))
    Text(text, fontSize = 14.sp)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SetRow(
    set: SetEntry, number: Int, exercise: Exercise, previous: SetEntry?, fields: List<Field>, ticks: Boolean, focusedField: Field?, typed: String?, confirmDelete: Boolean,
    onType: (SetType) -> Unit, onUsePrevious: (SetEntry) -> Unit, onFocus: (Field) -> Unit, onTick: () -> Unit, onNoRest: () -> Unit, onDelete: () -> Unit,
) {
    var menu by remember { mutableStateOf(false) }
    var help by remember { mutableStateOf<SetType?>(null) }
    var confirming by remember { mutableStateOf(false) }
    val remove = rememberUpdatedState { if (confirmDelete) confirming = true else onDelete() }
    val swipe = rememberSwipeToDismissBoxState(
        confirmValueChange = { value -> if (value == SwipeToDismissBoxValue.EndToStart) { remove.value(); !confirmDelete } else false },
        positionalThreshold = { it * .45f },
    )
    SwipeToDismissBox(swipe, enableDismissFromStartToEnd = false, backgroundContent = {
        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.error).padding(end = 20.dp), contentAlignment = Alignment.CenterEnd) { Text("Eliminar", color = Color.White) }
    }) {
        Row(
            Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background).background(if (set.done && ticks) Green.copy(alpha = .13f) else Color.Transparent).padding(horizontal = 8.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.width(46.dp)) {
                Text(
                    set.type.letter ?: "$number", Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable { menu = true }.padding(vertical = 9.dp),
                    color = setTypeColor[set.type] ?: Color.Unspecified, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center,
                )
                DropdownMenu(menu, { menu = false }) {
                    SetType.entries.filter { it != SetType.NORMAL }.forEach { type ->
                        DropdownMenuItem(
                            { Text(type.label) }, { menu = false; onType(if (set.type == type) SetType.NORMAL else type) },
                            leadingIcon = { Text(type.letter!!, color = setTypeColor.getValue(type), fontWeight = FontWeight.Bold) },
                            trailingIcon = {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    if (set.type == type) Icon(Icons.Default.Check, "Elegido")
                                    IconButton({ menu = false; help = type }) { Icon(Icons.AutoMirrored.Filled.Help, "Qué es ${type.label}") }
                                }
                            },
                        )
                    }
                    if (set.restSec != null) MenuItem("Quitar descanso", Icons.Default.TimerOff) { menu = false; onNoRest() }
                    MenuItem("Eliminar serie", Icons.Default.Close, danger = true) { menu = false; remove.value() }
                }
            }
            Text(
                previous?.let { describeSet(exercise, it) } ?: "—",
                Modifier.weight(1.15f).clip(RoundedCornerShape(14.dp)).clickable(enabled = previous != null) { onUsePrevious(previous!!) }.padding(vertical = 8.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
            fields.forEach { field ->
                val active = focusedField == field
                val value = set.read(field)
                val shown = if (active && typed != null && field != Field.TIME) typed else field.text(value)
                Box(
                    Modifier.weight(1f).padding(horizontal = 4.dp).height(38.dp).clip(RoundedCornerShape(14.dp))
                        .background(if (set.done && ticks) Color.Transparent else MaterialTheme.colorScheme.surfaceVariant)
                        .then(if (active) Modifier.border(2.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(14.dp)) else Modifier)
                        .clickable { onFocus(field) },
                    contentAlignment = Alignment.Center,
                ) {
                    if (shown.isEmpty()) Text(field.text(previous?.read(field)), color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = .55f), fontSize = 17.sp)
                    else Text(shown, fontSize = 17.sp, fontWeight = FontWeight.Medium)
                    if (field == fields.last() && set.rpe != null) Text(
                        "@${formatNumber(set.rpe)}", Modifier.align(Alignment.BottomEnd).padding(end = 4.dp), color = MaterialTheme.colorScheme.primary, fontSize = 10.sp,
                    )
                }
            }
            if (ticks) Box(
                Modifier.width(48.dp).height(38.dp).padding(horizontal = 4.dp).clip(RoundedCornerShape(14.dp))
                    .background(if (set.done) Green else MaterialTheme.colorScheme.surfaceVariant).clickable(onClick = onTick),
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Default.Check, if (set.done) "Serie hecha" else "Marcar serie", tint = if (set.done) Color.White else MaterialTheme.colorScheme.onSurfaceVariant) }
        }
    }
    help?.let { type -> AlertDialog({ help = null }, { TextButton({ help = null }) { Text("Entendido") } }, title = { Text(type.label) }, text = { Text(type.help) }) }
    if (confirming) Confirm("¿Eliminar la serie?", null, "Eliminar", danger = true, { confirming = false }, onDelete)
}

/** Under a timed set: starts it, then shows it running towards its goal, if it has one, until stopped. */
@Composable
private fun RunLine(set: SetEntry, goal: Int?, onClick: () -> Unit) {
    val since = set.runningSince
    val shape = RoundedCornerShape(14.dp)
    Box(
        Modifier.fillMaxWidth().padding(14.dp, 5.dp).height(46.dp).clip(shape).background(Green.copy(alpha = .16f)).clickable(onClick = onClick), contentAlignment = Alignment.Center,
    ) {
        if (since != null) {
            val ran = (now(200) - since).coerceAtLeast(0)
            if (goal != null && goal > 0) Box(Modifier.align(Alignment.CenterStart).fillMaxHeight().fillMaxWidth((ran / (goal * 1000f)).coerceIn(0f, 1f)).background(Green.copy(alpha = .45f)))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Stop, null)
                Text(formatClock(ran / 1000) + (if (goal != null) " / ${formatClock(goal.toLong())}" else ""), Modifier.padding(horizontal = 8.dp), fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Text("Parar", fontWeight = FontWeight.Medium)
            }
        } else Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.PlayArrow, null, tint = Green)
            Text(if (goal == null) "Iniciar cronómetro" else "Iniciar ${formatClock(goal.toLong())}", Modifier.padding(start = 6.dp), fontWeight = FontWeight.SemiBold)
        }
    }
}

/** Under each set: its rest time, or the countdown while it runs. */
@Composable
private fun RestLine(set: SetEntry, rest: Rest?, onRunning: () -> Unit, onPick: (Int) -> Unit) {
    var choosing by remember { mutableStateOf(false) }
    if (rest != null) {
        val left = rest.left(now(200))
        if (left > 0) {
            val share = (left.toFloat() / rest.totalMs).coerceIn(0f, 1f)
            Box(Modifier.fillMaxWidth().padding(14.dp, 5.dp).height(34.dp).clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.primaryContainer).clickable(onClick = onRunning), contentAlignment = Alignment.Center) {
                Box(Modifier.align(Alignment.CenterStart).fillMaxHeight().fillMaxWidth(share).background(MaterialTheme.colorScheme.primary))
                Text((if (rest.pausedLeft != null) "En pausa · " else "") + formatClock((left + 999) / 1000), color = if (share > .55f) Color.White else MaterialTheme.colorScheme.onPrimaryContainer, fontWeight = FontWeight.Medium)
            }
            return
        }
    }
    if (set.restSec == null) return
    Row(Modifier.fillMaxWidth().clickable { choosing = true }.padding(horizontal = 14.dp, vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
        val color = if (set.done) Green.copy(alpha = .5f) else MaterialTheme.colorScheme.primaryContainer
        HorizontalDivider(Modifier.weight(1f), 3.dp, color)
        Text(restText(set.restSec), Modifier.padding(horizontal = 10.dp), color = MaterialTheme.colorScheme.primary, fontSize = 13.sp)
        HorizontalDivider(Modifier.weight(1f), 3.dp, color)
    }
    if (choosing) Choose("Descanso tras la serie", REST_CHOICES, set.restSec, ::restText, { choosing = false }, onPick = onPick)
}

@Composable
private fun RestDialog(exercise: Exercise, onDismiss: () -> Unit, onSave: (Int, Int) -> Unit) {
    var working by remember { mutableIntStateOf(exercise.restSec) }
    var warmup by remember { mutableIntStateOf(exercise.warmupRestSec) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Tiempos de descanso") },
        text = {
            Column {
                Stepper("Series de trabajo", working) { working = it }
                Stepper("Calentamiento", warmup) { warmup = it }
                Muted("Se aplican a todas las series y quedan guardados para este ejercicio.")
            }
        },
        confirmButton = { TextButton({ onDismiss(); onSave(working, warmup) }) { Text("Aplicar") } },
        dismissButton = { TextButton(onDismiss) { Text("Cancelar") } },
    )
}

@Composable
fun Stepper(label: String, seconds: Int, onChange: (Int) -> Unit) = Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
    Text(label, Modifier.weight(1f))
    IconButton({ onChange((seconds - 15).coerceAtLeast(0)) }) { Icon(Icons.Default.Remove, "Menos") }
    Text(if (seconds == 0) "No" else formatClock(seconds.toLong()), Modifier.width(44.dp), textAlign = TextAlign.Center)
    IconButton({ onChange((seconds + 15).coerceAtMost(900)) }) { Icon(Icons.Default.Add, "Más") }
}

@Composable
fun ExercisePrefs(exercise: Exercise, onDismiss: () -> Unit, onSave: (Exercise) -> Unit) {
    var working by remember { mutableIntStateOf(exercise.restSec) }
    var warmup by remember { mutableIntStateOf(exercise.warmupRestSec) }
    var doubled by remember { mutableStateOf(exercise.doubled) }
    var bar by remember { mutableStateOf(formatNumber(exercise.barKg)) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Preferencias") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Stepper("Descanso", working) { working = it }
                Stepper("Descanso tras calentar", warmup) { warmup = it }
                if (exercise.category.fields == Fields.WEIGHT_REPS) SwitchRow("Peso por mancuerna", "El volumen cuenta el doble de lo que apuntas", doubled) { doubled = it }
                if (exercise.category == Category.BARBELL) OutlinedTextField(bar, { bar = it }, label = { Text("Peso de la barra (kg)") }, singleLine = true, keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Decimal))
            }
        },
        confirmButton = {
            TextButton({ onDismiss(); onSave(exercise.copy(restSec = working, warmupRestSec = warmup, doubled = doubled, barKg = parseNumber(bar)?.takeIf { it >= 0 } ?: exercise.barKg)) }) { Text("Guardar") }
        },
        dismissButton = { TextButton(onDismiss) { Text("Cancelar") } },
    )
}

@Composable
private fun SupersetDialog(workout: Workout, entry: ExerciseEntry, onDismiss: () -> Unit, onSave: (Set<Long>) -> Unit) {
    val exercises by LocalApp.current.store.exercises.collectAsStateWithLifecycle()
    var chosen by remember { mutableStateOf(emptySet<Long>()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Superserie") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text("Elige con qué ejercicios se alterna.")
                workout.exercises.filter { it.uid != entry.uid }.forEach { other ->
                    Row(Modifier.fillMaxWidth().clickable { chosen = if (other.uid in chosen) chosen - other.uid else chosen + other.uid }.heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(other.uid in chosen, null)
                        Spacer(Modifier.width(12.dp))
                        Text(exercises[other.exerciseId]?.name.orEmpty())
                    }
                }
            }
        },
        confirmButton = { TextButton({ onDismiss(); onSave(chosen) }, enabled = chosen.isNotEmpty()) { Text("Crear") } },
        dismissButton = { TextButton(onDismiss) { Text("Cancelar") } },
    )
}
