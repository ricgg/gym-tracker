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

private fun plain(text: String) = Normalizer.normalize(text.lowercase(Lang.locale), Normalizer.Form.NFD).replace(Regex("\\p{M}"), "")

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
        val names = compareBy<Exercise, String>(Collator.getInstance(Lang.locale)) { it.name }
        exercises.values
            .filter { e -> !e.archived && (part == null || e.bodyPart == part) && (category == null || e.category == category) && plain(e.name).let { n -> words.all { it in n } } }
            .sortedWith(if (byUse) compareByDescending<Exercise> { uses[it.id] ?: 0 }.then(names) else names)
    }
    Column(modifier) {
        OutlinedTextField(
            query, { query = it }, Modifier.fillMaxWidth().padding(horizontal = 16.dp), singleLine = true, placeholder = { Text(t("Buscar", "Search")) },
            leadingIcon = { Icon(Icons.Default.Search, null) },
            trailingIcon = if (query.isEmpty()) null else ({ IconButton({ query = "" }) { Icon(Icons.Default.Close, t("Borrar", "Clear")) } }),
        )
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(part != null, { dialog = "part" }, { Text(part?.label ?: t("Músculo", "Muscle")) }, leadingIcon = { BadgeIcon(part?.let(::badgeOf) ?: "body", HIGHLIGHT, 24.dp) }, shape = RoundedCornerShape(13.dp))
            FilterChip(category != null, { dialog = "category" }, { Text(category?.label ?: t("Material", "Equipment")) }, leadingIcon = { BadgeIcon(category?.let(::badgeOf) ?: "dumbbell", HIGHLIGHT, 24.dp) }, shape = RoundedCornerShape(13.dp))
            FilterChip(byUse, { byUse = !byUse }, { Text(t("Más usados", "Most used")) }, shape = RoundedCornerShape(13.dp))
        }
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 90.dp)) {
            if (shown.isEmpty()) item { Empty(t("Sin resultados", "No results"), t("Puedes crear el ejercicio con el botón +.", "You can create the exercise with the + button.")) }
            items(shown, key = { it.id }) { exercise ->
                val selected = exercise.id in chosen
                Row(
                    Modifier.fillMaxWidth().background(if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.background).clickable { onClick(exercise) }.padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (selected) Box(Modifier.size(48.dp).clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.primary), contentAlignment = Alignment.Center) { Icon(Icons.Default.Check, t("Elegido", "Chosen"), tint = MaterialTheme.colorScheme.onPrimary) }
                    else ExerciseIcon(exercise, 48.dp)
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
        "part" -> Choose(t("Músculo", "Muscle"), listOf<BodyPart?>(null) + BodyPart.entries, part, { it?.label ?: t("Todos", "All") }, { dialog = null }, { it?.let(::badgeOf) }) { part = it }
        "category" -> Choose(t("Material", "Equipment"), listOf<Category?>(null) + Category.entries, category, { it?.label ?: t("Todo", "All") }, { dialog = null }, { it?.let(::badgeOf) }) { category = it }
    }
}

@Composable
fun ExercisesTab() {
    val nav = LocalNav.current
    Page(t("Ejercicios", "Exercises"), actions = { IconButton({ nav.go(Screen.ExerciseForm(null)) }) { Icon(Icons.Default.Add, t("Crear ejercicio", "Create exercise")) } }) { padding ->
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
    Page(if (single) t("Reemplazar por", "Replace with") else t("Añadir ejercicios", "Add exercises"), onBack, { IconButton({ creating = true }) { Icon(Icons.Default.Add, t("Crear ejercicio", "Create exercise")) } }) { padding ->
        Box(Modifier.padding(padding).fillMaxSize()) {
            ExerciseList(chosen.toSet(), Modifier) { if (single) onPick(listOf(it.id), false) else chosen = if (it.id in chosen) chosen - it.id else chosen + it.id }
            if (chosen.isNotEmpty()) Row(Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (chosen.size > 1) ElevatedButton({ onPick(chosen, true) }, Modifier.weight(1f).height(50.dp), shape = MaterialTheme.shapes.small) { Text(t("Superserie", "Superset")) }
                Button({ onPick(chosen, false) }, Modifier.weight(1f).height(50.dp), shape = MaterialTheme.shapes.small) { Text(t("Añadir (${chosen.size})", "Add (${chosen.size})")) }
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
    Page(if (id == null) t("Crear ejercicio", "Create exercise") else t("Editar ejercicio", "Edit exercise"), onBack, {
        TextButton({
            val base = existing ?: Exercise(name = "", bodyPart = part!!, category = category!!, custom = true)
            app.store.run { onSaved(save(base.copy(name = name.trim(), bodyPart = part!!, category = category!!, instructions = how.trim(), doubled = if (existing?.category == category) base.doubled else category == Category.DUMBBELL))) }
        }, enabled = name.isNotBlank() && part != null && category != null && !taken) { Text(t("GUARDAR", "SAVE")) }
    }) { padding ->
        Column(Modifier.padding(padding).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            OutlinedTextField(name, { name = it }, Modifier.fillMaxWidth(), label = { Text(t("Nombre", "Name")) }, singleLine = true, isError = taken, supportingText = if (taken) ({ Text(t("Ya hay un ejercicio con ese nombre", "There is already an exercise with that name")) }) else null, keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences))
            Panel(onClick = { dialog = "part" }) { Muted(t("Músculo", "Muscle")); Text(part?.label ?: t("Elegir", "Choose")) }
            Panel(onClick = if (used) null else ({ dialog = "category" })) {
                Muted(t("Tipo", "Type"))
                Text(category?.label ?: t("Elegir", "Choose"))
                if (used) Muted(t("No se puede cambiar: ya tiene series apuntadas.", "It can't change: it already has logged sets."))
            }
            OutlinedTextField(how, { how = it }, Modifier.fillMaxWidth(), label = { Text(t("Instrucciones (opcional)", "Instructions (optional)")) }, minLines = 3)
        }
    }
    when (dialog) {
        "part" -> Choose(t("Músculo", "Muscle"), BodyPart.entries, part, { it.label }, { dialog = null }, ::badgeOf) { part = it }
        "category" -> Choose(t("Tipo", "Type"), Category.entries, category, { it.label }, { dialog = null }, ::badgeOf) { category = it }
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
            IconButton({ menu = true }) { Icon(Icons.Default.MoreVert, t("Más opciones", "More options")) }
            DropdownMenu(menu, { menu = false }) {
                MenuItem(t("Editar", "Edit"), Icons.Default.Edit) { menu = false; nav.go(Screen.ExerciseForm(id)) }
                MenuItem(t("Preferencias", "Preferences"), Icons.Default.Tune) { menu = false; dialog = "prefs" }
                MenuItem(if (exercise.archived) t("Recuperar", "Bring back") else t("Archivar", "Archive"), Icons.Default.Archive, danger = !exercise.archived) { menu = false; if (exercise.archived) app.store.run { save(exercise.copy(archived = false)) } else dialog = "archive" }
            }
        }
    }) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            PrimaryScrollableTabRow(tab, edgePadding = 8.dp, containerColor = MaterialTheme.colorScheme.background) {
                listOf(t("Descripción", "About"), t("Historial", "History"), t("Gráficas", "Charts"), t("Récords", "Records")).forEachIndexed { i, title -> Tab(tab == i, { tab = i }, text = { Text(title) }) }
            }
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                when (tab) {
                    0 -> item {
                        Box(Modifier.fillMaxWidth().padding(bottom = 14.dp), contentAlignment = Alignment.Center) { ExerciseMotion(exercise, 230.dp) }
                        Panel { Text(exercise.instructions.ifEmpty { t("Sin instrucciones. Puedes añadirlas desde Editar.", "No instructions. You can add them from Edit.") }, lineHeight = 24.sp) }
                        listOf(t("Músculo", "Muscle") to exercise.bodyPart.label, t("Tipo", "Type") to exercise.category.label, t("Descanso", "Rest") to restText(exercise.restSec), t("Veces hecho", "Times done") to "${sessions.size}").forEach { (label, value) ->
                            Row(Modifier.fillMaxWidth().padding(top = 14.dp)) { Muted(label, Modifier.weight(1f)); Text(value) }
                        }
                        if (exercise.stickyNote.isNotEmpty()) { Spacer(Modifier.height(14.dp)); Panel { Muted(t("Nota fija", "Sticky note")); Text(exercise.stickyNote) } }
                    }
                    1 -> if (sessions.isEmpty()) item { Empty(t("Sin historial", "No history"), t("Aquí verás cada vez que hagas este ejercicio.", "Each time you do this exercise will show here.")) } else items(sessions, key = { it.id }) { w ->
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
                        if (best.isEmpty()) item { Empty(t("Sin récords todavía", "No records yet"), t("El primero llega con la primera serie.", "The first one comes with your first set.")) }
                        items(best.values.toList()) { record ->
                            Panel(onClick = { nav.go(Screen.WorkoutDetail(record.workout.id)) }) {
                                Muted(recordTitle(record.type))
                                Text(recordValue(record), fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                                Muted("${describeSet(exercise, record.set)} · ${millisText(record.workout.startedAt, "d MMM yyyy")}")
                            }
                        }
                        val oneRm = best[RecordType.ONE_RM]?.value
                        if (oneRm != null) item {
                            Heading(t("Máximos estimados", "Estimated maxes"))
                            (1..12).forEach { reps -> Row(Modifier.padding(top = 8.dp)) { Muted("$reps reps", Modifier.weight(1f)); Text("${formatNumber(if (reps == 1) oneRm else oneRm / (1 + reps / 30.0), 1)} kg") } }
                        }
                    }
                }
            }
        }
    }
    when (dialog) {
        "prefs" -> ExercisePrefs(exercise, { dialog = null }) { app.store.run { save(it) } }
        "archive" -> Confirm(t("¿Archivar ${exercise.name}?", "Archive ${exercise.name}?"), t("Deja de salir en la lista. Tu historial con él se conserva.", "It leaves the list. Your history with it is kept."), t("Archivar", "Archive"), danger = true, { dialog = null }) { nav.back(); app.store.run { save(exercise.copy(archived = true)) } }
    }
}

private fun recordTitle(type: RecordType) = when (type) {
    RecordType.ONE_RM -> t("1RM estimado", "Estimated 1RM")
    RecordType.VOLUME -> t("Mayor volumen en una serie", "Most volume in a set")
    RecordType.WEIGHT -> t("Peso máximo", "Heaviest weight")
    RecordType.REPS -> t("Más repeticiones", "Most reps")
    RecordType.DISTANCE -> t("Mayor distancia", "Longest distance")
    RecordType.SPEED -> t("Mayor velocidad", "Top speed")
    RecordType.DURATION -> t("Mayor tiempo", "Longest time")
}

private fun recordValue(record: Record) = when (record.type) {
    RecordType.REPS -> "${record.value.toInt()} reps"
    RecordType.DISTANCE -> "${formatNumber(record.value)} km"
    RecordType.SPEED -> "${formatNumber(record.value)} km/h"
    RecordType.DURATION -> formatClock(record.value.toLong())
    else -> "${formatNumber(record.value, 1)} kg"
}
