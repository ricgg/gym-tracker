package app.gymtracker.ui

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.gymtracker.data.canRandomize
import app.gymtracker.data.randomized
import app.gymtracker.domain.*
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle

@Composable
fun TrainTab() {
    val app = LocalApp.current
    val nav = LocalNav.current
    val templates by app.store.templates.collectAsStateWithLifecycle()
    val folders by app.store.folders.collectAsStateWithLifecycle()
    val active by app.store.active.collectAsStateWithLifecycle()
    var naming by remember { mutableStateOf<Folder?>(null) }
    var deleting by remember { mutableStateOf<Folder?>(null) }
    var pending by remember { mutableStateOf<(() -> Unit)?>(null) }
    val start: (Workout?) -> Unit = { template ->
        val go = { app.begin(nav, template, template?.id) }
        if (active == null) go() else pending = go
    }
    Page(t("Entrenamiento", "Workout")) { padding ->
        LazyColumn(Modifier.padding(padding).fillMaxSize(), contentPadding = PaddingValues(16.dp, 16.dp, 16.dp, 16.dp + LocalBarSpace.current), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                Heading(t("Inicio rápido", "Quick start"))
                Spacer(Modifier.height(10.dp))
                Button({ start(null) }, Modifier.fillMaxWidth().height(50.dp), shape = MaterialTheme.shapes.small) { Text(t("COMENZAR UN ENTRENAMIENTO VACÍO", "START AN EMPTY WORKOUT"), letterSpacing = 1.sp) }
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Heading(t("Plantillas", "Templates"), Modifier.weight(1f))
                    IconButton({ nav.go(Screen.Edit(Workout(kind = Kind.TEMPLATE, name = t("Nueva plantilla", "New template")))) }) { Icon(Icons.Default.Add, t("Nueva plantilla", "New template")) }
                    IconButton({ naming = Folder(name = "") }) { Icon(Icons.Default.CreateNewFolder, t("Nueva carpeta", "New folder")) }
                }
            }
            val loose = templates.filter { t -> folders.none { it.id == t.folderId } }
            item { FolderTitle(t("Mis plantillas", "My templates"), loose.size) }
            if (loose.isEmpty()) item {
                Panel(onClick = { nav.go(Screen.Edit(Workout(kind = Kind.TEMPLATE, name = t("Nueva plantilla", "New template")))) }) {
                    Text(t("Crear una plantilla", "Create a template"), color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                    Muted(t("O termina un entrenamiento y guárdalo como plantilla", "Or finish a workout and save it as a template"))
                }
            }
            items(loose, key = { it.id }) { TemplateCard(it, folders, start) }
            folders.forEach { folder ->
                val inside = templates.filter { it.folderId == folder.id }
                item(key = "folder${folder.id}") { FolderTitle(folder.name, inside.size, { naming = folder }, { deleting = folder }) }
                items(inside, key = { it.id }) { TemplateCard(it, folders, start) }
            }
        }
    }
    naming?.let { folder -> TextPrompt(if (folder.id == 0L) t("Nueva carpeta", "New folder") else t("Cambiar nombre", "Rename"), folder.name, onDismiss = { naming = null }) { app.store.run { save(folder.copy(name = it)) } } }
    deleting?.let { folder -> Confirm(t("¿Eliminar «${folder.name}»?", "Delete “${folder.name}”?"), t("Sus plantillas no se borran: pasan a Mis plantillas.", "Its templates aren't deleted: they move to My templates."), t("Eliminar", "Delete"), danger = true, { deleting = null }) { app.store.run { deleteFolder(folder.id) } } }
    pending?.let { go -> Confirm(t("Ya hay un entrenamiento en curso", "A workout is already in progress"), t("Si empiezas otro, se pierde el que tienes abierto.", "If you start another, the open one is lost."), t("Empezar otro", "Start another"), danger = true, { pending = null }) { app.rest.stop(); go() } }
}

@Composable
private fun FolderTitle(name: String, count: Int, onRename: (() -> Unit)? = null, onDelete: () -> Unit = {}) = Row(Modifier.heightIn(min = 40.dp), verticalAlignment = Alignment.CenterVertically) {
    var menu by remember { mutableStateOf(false) }
    Text("$name ($count)", Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
    if (onRename != null) Box {
        IconButton({ menu = true }) { Icon(Icons.Default.MoreHoriz, t("Opciones de $name", "Options for $name")) }
        DropdownMenu(menu, { menu = false }) {
            MenuItem(t("Cambiar nombre", "Rename"), Icons.Default.Edit) { menu = false; onRename() }
            MenuItem(t("Eliminar carpeta", "Delete folder"), Icons.Default.Delete, danger = true) { menu = false; onDelete() }
        }
    }
}

/** What a template holds before starting it: as it is, or with an exercise or two changed just for today. */
@Composable
private fun TemplateDialog(template: Workout, exercises: Map<Long, Exercise>, onDismiss: () -> Unit, onEdit: () -> Unit, onStart: (Workout) -> Unit) {
    var today by remember { mutableStateOf(template) }
    fun spice() { repeat(8) { val next = template.spicedUp(exercises.values); if (next != today) { today = next; return } } }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(template.name) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                if (template.note.isNotEmpty()) Text(template.note, Modifier.padding(bottom = 8.dp))
                today.exercises.forEach { now ->
                    val before = template.exercises.firstOrNull { it.uid == now.uid }
                    val name = exercises[now.exerciseId]?.name.orEmpty()
                    if (now == before) Text("${now.sets.size} × $name", Modifier.padding(vertical = 4.dp))
                    else Column(Modifier.padding(vertical = 4.dp)) {
                        Text("${now.sets.size} × $name", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                        val set = now.sets.firstOrNull()
                        val old = before?.let { exercises[it.exerciseId]?.name }
                        when {
                            old != null -> Muted(t("En vez de $old", "Instead of $old"))
                            set?.reps != null -> Muted(t("${set.reps} repeticiones", "${set.reps} reps"))
                            set?.seconds != null -> Muted("${set.seconds / 60} min")
                        }
                    }
                }
                if (today != template) Muted(t("Solo para hoy: la plantilla no cambia.", "Just for today: the template stays the same."), Modifier.padding(top = 8.dp))
            }
        },
        confirmButton = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val wide = Modifier.fillMaxWidth().heightIn(min = 50.dp)
                Button({ onStart(today) }, wide, shape = MaterialTheme.shapes.small) { Text(t("Empezar", "Start")) }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val half = Modifier.weight(1f).heightIn(min = 50.dp)
                    val tight = PaddingValues(horizontal = 8.dp)
                    if (canRandomize(template)) FilledTonalButton({ today = randomized(template, exercises.values) }, half, shape = MaterialTheme.shapes.small, contentPadding = tight) {
                        Icon(Icons.Default.Shuffle, null, Modifier.size(20.dp))
                        Text(t("Aleatoria", "Randomize"), Modifier.padding(start = 6.dp), maxLines = 1)
                    }
                    FilledTonalButton(::spice, half, enabled = template.exercises.isNotEmpty(), shape = MaterialTheme.shapes.small, contentPadding = tight) {
                        Icon(Icons.Default.LocalFireDepartment, null, Modifier.size(20.dp))
                        Text(t("Darle chispa", "Spice up"), Modifier.padding(start = 6.dp), maxLines = 1)
                    }
                }
                if (today == template) TextButton(onEdit, wide, shape = MaterialTheme.shapes.small) { Text(t("Editar", "Edit")) }
                else TextButton({ today = template }, wide, shape = MaterialTheme.shapes.small) { Text(t("Volver a la plantilla", "Back to the template")) }
            }
        },
    )
}

@Composable
private fun TemplateCard(template: Workout, folders: List<Folder>, onStart: (Workout) -> Unit) {
    val app = LocalApp.current
    val nav = LocalNav.current
    val exercises by app.store.exercises.collectAsStateWithLifecycle()
    val history by app.store.history.collectAsStateWithLifecycle()
    var menu by remember { mutableStateOf(false) }
    var open by remember { mutableStateOf(false) }
    var dialog by remember { mutableStateOf<String?>(null) }
    val last = history.firstOrNull { it.templateId == template.id }
    val lines = template.exercises.map { "${it.sets.size} × ${exercises[it.exerciseId]?.name.orEmpty()}" }
    Panel(onClick = { open = true }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (template.icon != null) BadgeIcon(template.icon, template.color, modifier = Modifier.padding(end = 12.dp))
            Text(template.name, Modifier.weight(1f), fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
            Box {
                IconButton({ menu = true }, Modifier.size(32.dp)) { Icon(Icons.Default.MoreHoriz, t("Opciones de ${template.name}", "Options for ${template.name}"), tint = MaterialTheme.colorScheme.primary) }
                DropdownMenu(menu, { menu = false }) {
                    MenuItem(t("Editar", "Edit"), Icons.Default.Edit) { menu = false; nav.go(Screen.Edit(template)) }
                    MenuItem(if (template.icon == null) t("Poner icono", "Add icon") else t("Icono y color", "Icon and colour"), Icons.Default.Palette) { menu = false; dialog = "icon" }
                    MenuItem(t("Duplicar", "Duplicate"), Icons.Default.ContentCopy) { menu = false; app.store.run { save(template.restarted(Kind.TEMPLATE, 0, null).copy(name = t("${template.name} (copia)", "${template.name} (copy)"))) } }
                    if (folders.isNotEmpty()) MenuItem(t("Mover a carpeta", "Move to folder"), Icons.Default.Folder) { menu = false; dialog = "folder" }
                    MenuItem(t("Eliminar", "Delete"), Icons.Default.Delete, danger = true) { menu = false; dialog = "delete" }
                }
            }
        }
        Spacer(Modifier.height(if (template.icon != null) 12.dp else 4.dp))
        Muted(lines.joinToString(", "), maxLines = 3)
        Spacer(Modifier.height(8.dp))
        Muted(if (last == null) t("Sin hacer todavía", "Not done yet") else t("Última vez: ${millisText(last.startedAt, "d MMM yyyy")}", "Last time: ${millisText(last.startedAt, "d MMM yyyy")}"))
    }
    if (open) TemplateDialog(template, exercises, { open = false }, { open = false; nav.go(Screen.Edit(template)) }) { open = false; onStart(it) }
    when (dialog) {
        "icon" -> BadgeDialog(template.icon, template.color, { dialog = null }) { icon, color -> app.store.run { save(template.copy(icon = icon, color = color)) } }
        "delete" -> Confirm(t("¿Eliminar «${template.name}»?", "Delete “${template.name}”?"), t("Los entrenamientos que hiciste con ella se conservan.", "The workouts you did with it are kept."), t("Eliminar", "Delete"), danger = true, { dialog = null }) { app.store.run { deleteWorkout(template.id) } }
        "folder" -> Choose(t("Mover a", "Move to"), listOf<Folder?>(null) + folders, folders.firstOrNull { it.id == template.folderId }, { it?.name ?: t("Mis plantillas", "My templates") }, { dialog = null }) { app.store.run { save(template.copy(folderId = it?.id)) } }
    }
}

@Composable
fun WorkoutCard(workout: Workout, onClick: () -> Unit) {
    val exercises by LocalApp.current.store.exercises.collectAsStateWithLifecycle()
    val records = LocalApp.current.store.records.collectAsStateWithLifecycle().value[workout.id]?.values?.sumOf { it.size } ?: 0
    Panel(onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (workout.icon != null) BadgeIcon(workout.icon, workout.color, 42.dp, Modifier.padding(end = 12.dp))
            Column {
                Text(workout.name, fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
                Muted(millisText(workout.startedAt))
            }
        }
        Spacer(Modifier.height(10.dp))
        Row {
            Text(t("Series", "Sets"), Modifier.weight(1.6f), fontWeight = FontWeight.Medium, fontSize = 14.sp)
            Text(t("Mejor serie", "Best set"), Modifier.weight(1f), fontWeight = FontWeight.Medium, fontSize = 14.sp)
        }
        workout.exercises.forEach { entry ->
            val exercise = exercises[entry.exerciseId] ?: return@forEach
            Row(Modifier.padding(top = 2.dp)) {
                Muted("${entry.sets.size} × ${exercise.name}", Modifier.weight(1.6f).padding(end = 8.dp), maxLines = 1)
                Muted(bestSet(exercise, entry)?.let { describeSet(exercise, it) } ?: "—", Modifier.weight(1f), maxLines = 1)
            }
        }
        Spacer(Modifier.height(10.dp))
        Totals(workout, exercises, records)
    }
}

@Composable
private fun Totals(workout: Workout, exercises: Map<Long, Exercise>, records: Int) = Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
    Total(Icons.Default.Schedule, durationText((workout.endedAt ?: workout.startedAt) - workout.startedAt))
    Total(Icons.Default.FitnessCenter, "${formatNumber(workoutVolume(workout, exercises), 1)} kg")
    if (records > 0) Total(Icons.Default.EmojiEvents, if (records == 1) t("1 récord", "1 record") else t("$records récords", "$records records"))
}

@Composable
private fun Total(icon: ImageVector, text: String) = Row(verticalAlignment = Alignment.CenterVertically) {
    Icon(icon, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
    Spacer(Modifier.width(5.dp))
    Text(text, fontSize = 14.sp)
}

@Composable
fun HistoryTab() {
    val nav = LocalNav.current
    val history by LocalApp.current.store.history.collectAsStateWithLifecycle()
    Page(t("Historial", "History"), actions = { IconButton({ nav.go(Screen.Calendar) }) { Icon(Icons.Default.CalendarMonth, t("Calendario", "Calendar")) } }) { padding ->
        if (history.isEmpty()) return@Page Empty(t("Aún no hay entrenamientos", "No workouts yet"), t("Los que termines aparecerán aquí.", "The ones you finish will show here."), Modifier.padding(padding).padding(top = 120.dp))
        val months = remember(history) { history.groupBy { YearMonth.from(dayOf(it.startedAt)) } }
        LazyColumn(Modifier.padding(padding).fillMaxSize(), contentPadding = PaddingValues(16.dp, 16.dp, 16.dp, 16.dp + LocalBarSpace.current), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            months.forEach { (month, workouts) ->
                item(key = month.toString()) {
                    Row(verticalAlignment = Alignment.Bottom) {
                        Heading(monthTitle(month), Modifier.weight(1f))
                        Muted(if (workouts.size == 1) t("1 entrenamiento", "1 workout") else t("${workouts.size} entrenamientos", "${workouts.size} workouts"))
                    }
                }
                items(workouts, key = { it.id }) { w -> WorkoutCard(w) { nav.go(Screen.WorkoutDetail(w.id)) } }
            }
        }
    }
}

private fun monthTitle(month: YearMonth) =
    month.month.getDisplayName(TextStyle.FULL_STANDALONE, Lang.locale).replaceFirstChar { it.uppercase(Lang.locale) } + if (month.year == LocalDate.now().year) "" else " ${month.year}"

/** Every month and the two to come, with the trained days in green; only those can be tapped, and what was done then pops up. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CalendarScreen() {
    val nav = LocalNav.current
    val history by LocalApp.current.store.history.collectAsStateWithLifecycle()
    val days = remember(history) { history.groupBy { dayOf(it.startedAt) } }
    val today = LocalDate.now()
    val current = YearMonth.now()
    val first = days.keys.minOrNull()?.let(YearMonth::from)?.takeIf { it < current.minusMonths(11) } ?: current.minusMonths(11)
    val months = remember(first, current) { generateSequence(current.plusMonths(2)) { it.minusMonths(1) }.takeWhile { it >= first }.toList() }
    var open by remember { mutableStateOf<LocalDate?>(null) }
    Page(t("Calendario", "Calendar"), nav::back) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            Row(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                DayOfWeek.entries.forEach { Text(it.getDisplayName(TextStyle.SHORT, Lang.locale).uppercase(Lang.locale), Modifier.weight(1f), fontSize = 12.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center) }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            // Opens on this month with the next one below it.
            LazyColumn(Modifier.weight(1f), rememberLazyListState(1), reverseLayout = true, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)) {
                items(months, key = { it.toString() }) { month -> Month(month, days.keys, today) { open = it } }
            }
        }
    }
    open?.let { day ->
        ModalBottomSheet({ open = null }, containerColor = MaterialTheme.colorScheme.background) {
            LazyColumn(contentPadding = PaddingValues(16.dp, 0.dp, 16.dp, 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                item { Heading(dayTitle(day)) }
                items(days[day].orEmpty(), key = { it.id }) { w -> WorkoutCard(w) { open = null; nav.go(Screen.WorkoutDetail(w.id)) } }
            }
        }
    }
}

private fun dayTitle(day: LocalDate) = java.time.format.DateTimeFormatter.ofPattern(t("EEEE, d 'de' MMMM", "EEEE, d MMMM"), Lang.locale).format(day).replaceFirstChar { it.uppercase(Lang.locale) }

@Composable
private fun Month(month: YearMonth, trained: Set<LocalDate>, today: LocalDate, onOpen: (LocalDate) -> Unit) = Column(Modifier.padding(bottom = 18.dp)) {
    val count = trained.count { YearMonth.from(it) == month }
    Row(Modifier.padding(vertical = 8.dp)) {
        Text(monthTitle(month), Modifier.weight(1f), fontWeight = FontWeight.SemiBold, fontSize = 18.sp)
        if (count > 0) Muted(if (count == 1) t("1 día", "1 day") else t("$count días", "$count days"))
    }
    val blanks = month.atDay(1).dayOfWeek.value - 1
    (List<LocalDate?>(blanks) { null } + (1..month.lengthOfMonth()).map(month::atDay)).chunked(7).forEach { week ->
        Row {
            repeat(7) { i ->
                val day = week.getOrNull(i)
                val done = day in trained
                Box(Modifier.weight(1f).height(52.dp), contentAlignment = Alignment.Center) {
                    if (day != null) Box(
                        Modifier.size(44.dp).clip(CircleShape).background(if (done) Green else Color.Transparent)
                            .then(if (day == today) Modifier.border(2.dp, MaterialTheme.colorScheme.primary, CircleShape) else Modifier)
                            .then(if (done) Modifier.clickable { onOpen(day) } else Modifier),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            "${day.dayOfMonth}", fontWeight = if (done) FontWeight.Bold else FontWeight.Normal,
                            color = if (done) Color.White else if (day > today) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.onBackground,
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WorkoutDetailScreen(id: Long) {
    val app = LocalApp.current
    val nav = LocalNav.current
    val context = LocalContext.current
    val history by app.store.history.collectAsStateWithLifecycle()
    val exercises by app.store.exercises.collectAsStateWithLifecycle()
    val active by app.store.active.collectAsStateWithLifecycle()
    val workout = history.firstOrNull { it.id == id }
    var menu by remember { mutableStateOf(false) }
    var dialog by remember { mutableStateOf<String?>(null) }
    val records = app.store.records.collectAsStateWithLifecycle().value[id].orEmpty()
    Page("", nav::back, {
        if (workout != null) {
            IconButton({ shareText(context, workoutText(workout, exercises)) }) { Icon(Icons.Default.Share, t("Compartir", "Share")) }
            Box {
                IconButton({ menu = true }) { Icon(Icons.Default.MoreVert, t("Más opciones", "More options")) }
                DropdownMenu(menu, { menu = false }) {
                    MenuItem(t("Editar", "Edit"), Icons.Default.Edit) { menu = false; nav.go(Screen.Edit(workout)) }
                    MenuItem(t("Guardar como plantilla", "Save as template"), Icons.Default.BookmarkAdd) { menu = false; app.store.run { save(workout.restarted(Kind.TEMPLATE, 0, null)) }; dialog = "saved" }
                    MenuItem(t("Eliminar", "Delete"), Icons.Default.Delete, danger = true) { menu = false; dialog = "delete" }
                }
            }
        }
    }) { padding ->
        if (workout == null) return@Page
        Column(Modifier.padding(padding).fillMaxSize()) {
            LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(16.dp)) {
                item {
                    Text(workout.name, fontSize = 28.sp, lineHeight = 34.sp)
                    Spacer(Modifier.height(6.dp))
                    Muted(millisText(workout.startedAt))
                    if (workout.note.isNotEmpty()) Text(workout.note, Modifier.padding(top = 10.dp))
                    Spacer(Modifier.height(12.dp))
                    Totals(workout, exercises, records.values.sumOf { it.size })
                }
                items(workout.exercises, key = { it.uid }) { entry ->
                    val exercise = exercises[entry.exerciseId] ?: return@items
                    val weights = exercise.category.fields == Fields.WEIGHT_REPS && exercise.category != Category.ASSISTED_BODYWEIGHT
                    Column(Modifier.padding(top = 20.dp)) {
                        Row {
                            Text(exercise.name, Modifier.weight(1f).clickable { nav.go(Screen.ExerciseDetail(exercise.id)) }, fontWeight = FontWeight.SemiBold)
                            if (weights) Text("1RM", fontWeight = FontWeight.SemiBold)
                        }
                        if (entry.superset != null) Muted(t("Superserie", "Superset"))
                        if (entry.note.isNotEmpty()) Muted(entry.note)
                        entry.sets.forEachIndexed { i, set ->
                            Row(Modifier.padding(top = 6.dp)) {
                                Text(set.type.letter ?: "${entry.sets.take(i + 1).count { it.type != SetType.WARMUP }}", Modifier.width(28.dp), color = setTypeColor[set.type] ?: MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(describeSet(exercise, set), Modifier.weight(1f))
                                if (weights && set.type != SetType.WARMUP) Muted("${Math.round(oneRepMax(set.weight ?: 0.0, set.reps ?: 0))}")
                            }
                            records[set.uid]?.let { broken ->
                                FlowRow(Modifier.padding(start = 28.dp, top = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    broken.forEach { RecordChip(it.label) }
                                }
                            }
                        }
                    }
                }
            }
            val again = { app.rest.stop(); app.begin(nav, workout, workout.templateId) }
            Button({ if (active == null) again() else dialog = "again" }, Modifier.fillMaxWidth().padding(16.dp).height(50.dp), shape = MaterialTheme.shapes.small) { Text(t("REALIZAR DE NUEVO", "DO IT AGAIN"), letterSpacing = 1.sp) }
            if (dialog == "again") Confirm(t("Ya hay un entrenamiento en curso", "A workout is already in progress"), t("Si empiezas otro, se pierde el que tienes abierto.", "If you start another, the open one is lost."), t("Empezar otro", "Start another"), danger = true, { dialog = null }, again)
        }
    }
    when (dialog) {
        "delete" -> Confirm(t("¿Eliminar este entrenamiento?", "Delete this workout?"), t("Desaparece del historial, del calendario y de las gráficas. No se puede deshacer.", "It goes from the history, the calendar and the charts. This can't be undone."), t("Eliminar", "Delete"), danger = true, { dialog = null }) { nav.back(); app.store.run { deleteWorkout(id) } }
        "saved" -> AlertDialog({ dialog = null }, { TextButton({ dialog = null }) { Text(t("Vale", "OK")) } }, text = { Text(t("Guardado en Mis plantillas.", "Saved in My templates.")) })
    }
}

@Composable
private fun RecordChip(text: String) = Row(
    Modifier.clip(CircleShape).background(Color(0x3326B99A)).border(1.dp, Color(0xFF26B99A), CircleShape).padding(horizontal = 9.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically,
) {
    Icon(Icons.Default.EmojiEvents, t("Récord", "Record"), Modifier.size(13.dp), tint = Color(0xFF26B99A))
    Spacer(Modifier.width(4.dp))
    Text(text, color = Color(0xFF26B99A), fontSize = 13.sp)
}
