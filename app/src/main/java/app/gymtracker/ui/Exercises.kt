package app.gymtracker.ui

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.gymtracker.domain.*
import java.text.Collator
import java.text.Normalizer

private fun plain(text: String) = Normalizer.normalize(text.lowercase(SPANISH), Normalizer.Form.NFD).replace(Regex("\\p{M}"), "")

/** The filterable list both the tab and the picker show. */
@Composable
private fun ExerciseList(chosen: Set<Long>, modifier: Modifier, onClick: (Exercise) -> Unit) {
    val app = LocalApp.current
    val exercises by app.store.exercises.collectAsStateWithLifecycle()
    val history by app.store.history.collectAsStateWithLifecycle()
    var query by remember { mutableStateOf("") }
    var part by remember { mutableStateOf<BodyPart?>(null) }
    var category by remember { mutableStateOf<Category?>(null) }
    var byUse by remember { mutableStateOf(false) }
    var dialog by remember { mutableStateOf<String?>(null) }
    val uses = remember(history) { history.flatMap { w -> w.exercises.map { it.exerciseId }.distinct() }.groupingBy { it }.eachCount() }
    val shown = remember(exercises, query, part, category, byUse, uses) {
        val words = plain(query).split(' ').filter { it.isNotEmpty() }
        val names = compareBy<Exercise, String>(Collator.getInstance(SPANISH)) { it.name }
        exercises.values
            .filter { e -> !e.archived && (part == null || e.bodyPart == part) && (category == null || e.category == category) && plain(e.name).let { n -> words.all { it in n } } }
            .sortedWith(if (byUse) compareByDescending<Exercise> { uses[it.id] ?: 0 }.then(names) else names)
    }
    Column(modifier) {
        OutlinedTextField(
            query, { query = it }, Modifier.fillMaxWidth().padding(horizontal = 16.dp), singleLine = true, placeholder = { Text("Buscar") },
            leadingIcon = { Icon(Icons.Default.Search, null) },
            trailingIcon = if (query.isEmpty()) null else ({ IconButton({ query = "" }) { Icon(Icons.Default.Close, "Borrar") } }),
        )
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(part != null, { dialog = "part" }, { Text(part?.label ?: "Músculo") }, leadingIcon = { BadgeIcon(part?.let(::badgeOf) ?: "body", HIGHLIGHT, 24.dp) }, shape = RoundedCornerShape(13.dp))
            FilterChip(category != null, { dialog = "category" }, { Text(category?.label ?: "Material") }, leadingIcon = { BadgeIcon(category?.let(::badgeOf) ?: "dumbbell", HIGHLIGHT, 24.dp) }, shape = RoundedCornerShape(13.dp))
            FilterChip(byUse, { byUse = !byUse }, { Text("Más usados") }, shape = RoundedCornerShape(13.dp))
        }
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 90.dp)) {
            if (shown.isEmpty()) item { Empty("Sin resultados", "Puedes crear el ejercicio con el botón +.") }
            items(shown, key = { it.id }) { exercise ->
                val selected = exercise.id in chosen
                Row(
                    Modifier.fillMaxWidth().background(if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.background).clickable { onClick(exercise) }.padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (selected) Box(Modifier.size(44.dp).clip(RoundedCornerShape(15.dp)).background(MaterialTheme.colorScheme.primary), contentAlignment = Alignment.Center) { Icon(Icons.Default.Check, "Elegido", tint = MaterialTheme.colorScheme.onPrimary) }
                    else BadgeIcon(badgeOf(exercise.bodyPart), HIGHLIGHT, 44.dp)
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(exercise.name)
                        Muted("${exercise.bodyPart.label} · ${exercise.category.label}")
                    }
                    uses[exercise.id]?.let { Muted("$it×") }
                }
            }
        }
    }
    when (dialog) {
        "part" -> Choose("Músculo", listOf<BodyPart?>(null) + BodyPart.entries, part, { it?.label ?: "Todos" }, { dialog = null }, { it?.let(::badgeOf) }) { part = it }
        "category" -> Choose("Material", listOf<Category?>(null) + Category.entries, category, { it?.label ?: "Todo" }, { dialog = null }, { it?.let(::badgeOf) }) { category = it }
    }
}

@Composable
fun ExercisesTab() {
    val nav = LocalNav.current
    Page("Ejercicios", actions = { IconButton({ nav.go(Screen.ExerciseForm(null)) }) { Icon(Icons.Default.Add, "Crear ejercicio") } }) { padding ->
        ExerciseList(emptySet(), Modifier.padding(padding)) { nav.go(Screen.ExerciseDetail(it.id)) }
    }
}

/** Over the editor: one exercise to replace another, or several to add, as a superset if asked. */
@Composable
fun ExercisePicker(single: Boolean, onBack: () -> Unit, onPick: (List<Long>, Boolean) -> Unit) {
    var chosen by remember { mutableStateOf(emptyList<Long>()) }
    var creating by remember { mutableStateOf(false) }
    androidx.activity.compose.BackHandler { if (creating) creating = false else onBack() }
    if (creating) return ExerciseFormScreen(null, { creating = false }) { id -> creating = false; if (single) onPick(listOf(id), false) else chosen = chosen + id }
    Page(if (single) "Reemplazar por" else "Añadir ejercicios", onBack, { IconButton({ creating = true }) { Icon(Icons.Default.Add, "Crear ejercicio") } }) { padding ->
        Box(Modifier.padding(padding).fillMaxSize()) {
            ExerciseList(chosen.toSet(), Modifier) { if (single) onPick(listOf(it.id), false) else chosen = if (it.id in chosen) chosen - it.id else chosen + it.id }
            if (chosen.isNotEmpty()) Row(Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (chosen.size > 1) ElevatedButton({ onPick(chosen, true) }, Modifier.weight(1f).height(50.dp), shape = MaterialTheme.shapes.small) { Text("Superserie") }
                Button({ onPick(chosen, false) }, Modifier.weight(1f).height(50.dp), shape = MaterialTheme.shapes.small) { Text("Añadir (${chosen.size})") }
            }
        }
    }
}

@Composable
fun ExerciseFormScreen(id: Long?, onBack: () -> Unit, onSaved: (Long) -> Unit) {
    val app = LocalApp.current
    val existing = id?.let { app.store.exercises.value[it] }
    var name by remember { mutableStateOf(existing?.name.orEmpty()) }
    var part by remember { mutableStateOf(existing?.bodyPart) }
    var category by remember { mutableStateOf(existing?.category) }
    var how by remember { mutableStateOf(existing?.instructions.orEmpty()) }
    var dialog by remember { mutableStateOf<String?>(null) }
    val used = existing != null && app.store.history.value.any { w -> w.exercises.any { it.exerciseId == id } }
    val taken = app.store.exercises.value.values.any { it.id != id && !it.archived && plain(it.name) == plain(name.trim()) }
    Page(if (id == null) "Crear ejercicio" else "Editar ejercicio", onBack, {
        TextButton({
            val base = existing ?: Exercise(name = "", bodyPart = part!!, category = category!!, custom = true)
            app.store.run { onSaved(save(base.copy(name = name.trim(), bodyPart = part!!, category = category!!, instructions = how.trim(), doubled = if (existing?.category == category) base.doubled else category == Category.DUMBBELL))) }
        }, enabled = name.isNotBlank() && part != null && category != null && !taken) { Text("GUARDAR") }
    }) { padding ->
        Column(Modifier.padding(padding).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            OutlinedTextField(name, { name = it }, Modifier.fillMaxWidth(), label = { Text("Nombre") }, singleLine = true, isError = taken, supportingText = if (taken) ({ Text("Ya hay un ejercicio con ese nombre") }) else null, keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences))
            Panel(onClick = { dialog = "part" }) { Muted("Músculo"); Text(part?.label ?: "Elegir") }
            Panel(onClick = if (used) null else ({ dialog = "category" })) {
                Muted("Tipo")
                Text(category?.label ?: "Elegir")
                if (used) Muted("No se puede cambiar: ya tiene series apuntadas.")
            }
            OutlinedTextField(how, { how = it }, Modifier.fillMaxWidth(), label = { Text("Instrucciones (opcional)") }, minLines = 3)
        }
    }
    when (dialog) {
        "part" -> Choose("Músculo", BodyPart.entries, part, { it.label }, { dialog = null }, ::badgeOf) { part = it }
        "category" -> Choose("Tipo", Category.entries, category, { it.label }, { dialog = null }, ::badgeOf) { category = it }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExerciseDetailScreen(id: Long) {
    val app = LocalApp.current
    val nav = LocalNav.current
    val exercises by app.store.exercises.collectAsStateWithLifecycle()
    val history by app.store.history.collectAsStateWithLifecycle()
    val exercise = exercises[id] ?: return
    var tab by remember { mutableIntStateOf(0) }
    var menu by remember { mutableStateOf(false) }
    var dialog by remember { mutableStateOf<String?>(null) }
    val sessions = remember(history) { history.filter { w -> w.exercises.any { it.exerciseId == id } } }
    Page(exercise.name, nav::back, {
        Box {
            IconButton({ menu = true }) { Icon(Icons.Default.MoreVert, "Más opciones") }
            DropdownMenu(menu, { menu = false }) {
                MenuItem("Editar", Icons.Default.Edit) { menu = false; nav.go(Screen.ExerciseForm(id)) }
                MenuItem("Preferencias", Icons.Default.Tune) { menu = false; dialog = "prefs" }
                MenuItem(if (exercise.archived) "Recuperar" else "Archivar", Icons.Default.Archive, danger = !exercise.archived) { menu = false; if (exercise.archived) app.store.run { save(exercise.copy(archived = false)) } else dialog = "archive" }
            }
        }
    }) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            PrimaryScrollableTabRow(tab, edgePadding = 8.dp, containerColor = MaterialTheme.colorScheme.background) {
                listOf("Descripción", "Historial", "Gráficas", "Récords").forEachIndexed { i, title -> Tab(tab == i, { tab = i }, text = { Text(title) }) }
            }
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                when (tab) {
                    0 -> item {
                        Panel { Text(exercise.instructions.ifEmpty { "Sin instrucciones. Puedes añadirlas desde Editar." }, lineHeight = 24.sp) }
                        listOf("Músculo" to exercise.bodyPart.label, "Tipo" to exercise.category.label, "Descanso" to restText(exercise.restSec), "Veces hecho" to "${sessions.size}").forEach { (label, value) ->
                            Row(Modifier.fillMaxWidth().padding(top = 14.dp)) { Muted(label, Modifier.weight(1f)); Text(value) }
                        }
                        if (exercise.stickyNote.isNotEmpty()) { Spacer(Modifier.height(14.dp)); Panel { Muted("Nota fija"); Text(exercise.stickyNote) } }
                    }
                    1 -> if (sessions.isEmpty()) item { Empty("Sin historial", "Aquí verás cada vez que hagas este ejercicio.") } else items(sessions, key = { it.id }) { w ->
                        Panel(onClick = { nav.go(Screen.WorkoutDetail(w.id)) }) {
                            Text(w.name, fontWeight = FontWeight.SemiBold)
                            Muted(millisText(w.startedAt))
                            w.exercises.filter { it.exerciseId == id }.flatMap { it.sets }.forEach { Text("${it.type.letter ?: "·"}  ${describeSet(exercise, it)}", Modifier.padding(top = 4.dp)) }
                        }
                    }
                    2 -> items(chartsFor(exercise.category)) { chart ->
                        val points = remember(history, exercise) { exerciseSeries(chart, exercise, history) }
                        MiniChart(chart.label, points, chart.unit) { nav.go(Screen.Chart("exercise:$id:${chart.name}")) }
                    }
                    else -> {
                        val best = bestRecords(exercise, history)
                        if (best.isEmpty()) item { Empty("Sin récords todavía", "El primero llega con la primera serie.") }
                        items(best.values.toList()) { record ->
                            Panel(onClick = { nav.go(Screen.WorkoutDetail(record.workout.id)) }) {
                                Muted(recordTitle(record.type))
                                Text(recordValue(record), fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                                Muted("${describeSet(exercise, record.set)} · ${millisText(record.workout.startedAt, "d MMM yyyy")}")
                            }
                        }
                        val oneRm = best[RecordType.ONE_RM]?.value
                        if (oneRm != null) item {
                            Heading("Máximos estimados")
                            (1..12).forEach { reps -> Row(Modifier.padding(top = 8.dp)) { Muted("$reps reps", Modifier.weight(1f)); Text("${formatNumber(if (reps == 1) oneRm else oneRm / (1 + reps / 30.0), 1)} kg") } }
                        }
                    }
                }
            }
        }
    }
    when (dialog) {
        "prefs" -> ExercisePrefs(exercise, { dialog = null }) { app.store.run { save(it) } }
        "archive" -> Confirm("¿Archivar ${exercise.name}?", "Deja de salir en la lista. Tu historial con él se conserva.", "Archivar", danger = true, { dialog = null }) { nav.back(); app.store.run { save(exercise.copy(archived = true)) } }
    }
}

private fun recordTitle(type: RecordType) = when (type) {
    RecordType.ONE_RM -> "1RM estimado"
    RecordType.VOLUME -> "Mayor volumen en una serie"
    RecordType.WEIGHT -> "Peso máximo"
    RecordType.REPS -> "Más repeticiones"
    RecordType.DISTANCE -> "Mayor distancia"
    RecordType.SPEED -> "Mayor velocidad"
    RecordType.DURATION -> "Mayor tiempo"
}

private fun recordValue(record: Record) = when (record.type) {
    RecordType.REPS -> "${record.value.toInt()} reps"
    RecordType.DISTANCE -> "${formatNumber(record.value)} km"
    RecordType.SPEED -> "${formatNumber(record.value)} km/h"
    RecordType.DURATION -> formatClock(record.value.toLong())
    else -> "${formatNumber(record.value, 1)} kg"
}
