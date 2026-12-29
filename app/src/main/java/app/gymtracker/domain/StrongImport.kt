package app.gymtracker.domain

import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

/** What a Strong export holds that the app doesn't have yet. New exercises carry negative ids until they are saved. */
data class StrongImport(val workouts: List<Workout>, val newExercises: List<Exercise>, val stickyNotes: Map<Long, String>, val alreadyHere: Int)

/** Marks what came from Strong, so the import can be undone. */
const val FROM_STRONG = "strong"

/** Strong's name for an exercise of the catalogue, by its English name there. Only for the very same exercise: two of Strong's must never share one here. */
private val SAME = mapOf(
    "Lat Pulldown (Cable)" to "Lat Pulldown", "Chest Fly" to "Pec Deck", "Triceps Pushdown (Cable - Straight Bar)" to "Triceps Pushdown",
    "Triceps Pushdown (Cable - Rope)" to "Triceps Pushdown (Rope)", "Hammer Curl (Dumbbell)" to "Hammer Curl",
    "Seated Leg Curl (Machine)" to "Seated Leg Curl", "Leg Extension (Machine)" to "Leg Extension", "Colgarse" to "Dead Hang", "Lying Leg Curl (Machine)" to "Lying Leg Curl",
    "Seated Row (Cable)" to "Seated Cable Row", "Preacher Curl (Dumbbell)" to "Preacher Curl", "Hip Adductor (Machine)" to "Hip Adduction (Machine)",
    "Hip Abductor (Machine)" to "Hip Abduction (Machine)", "Bicep Curl (Dumbbell)" to "Biceps Curl (Dumbbell)", "Bicep Curl (Barbell)" to "Biceps Curl (Barbell)",
    "Bicep Curl (Cable)" to "Cable Curl", "Seated Calf Raise (Plate Loaded)" to "Seated Calf Raise", "Reverse Fly (Machine)" to "Reverse Pec Deck",
    "Crunches puteros" to "Crunch putero", "Triceps Extension (Dumbbell)" to "Overhead Triceps Extension", "Seated Overhead Press (Dumbbell)" to "Shoulder Press (Dumbbell)",
    "Calf Press on Leg Press" to "Calf Press (Leg Press)", "Deadlift (Barbell)" to "Deadlift", "Arnold Press (Dumbbell)" to "Arnold Press", "Face Pull (Cable)" to "Face Pull",
    "Romanian Deadlift (Barbell)" to "Romanian Deadlift (Barbell)", "Bent Over One Arm Row (Dumbbell)" to "One-Arm Dumbbell Row", "T Bar Row" to "T-Bar Row",
    "Hack Squat" to "Hack Squat (Machine)", "Running (Treadmill)" to "Treadmill", "Hanging Leg Raise" to "Hanging Leg Raise", "Skullcrusher (Barbell)" to "Skullcrusher",
)

/** One of Strong's that the catalogue lacks: its name here, what it is and whose drawing resembles it. */
private class New(val es: String, val en: String, val part: BodyPart, val category: Category, val like: String?)

private val NEW = mapOf(
    "Lat Pulldown (Machine)" to New("Jalón al pecho (máquina)", "Lat Pulldown (Machine)", BodyPart.BACK, Category.MACHINE, "Lat Pulldown (Machine)"),
    "Lat Pulldown - Underhand (Cable)" to New("Jalón al pecho supino", "Underhand Lat Pulldown", BodyPart.BACK, Category.CABLE, "Close-Grip Lat Pulldown"),
    "Bicep Curl (Machine)" to New("Curl de bíceps (máquina)", "Biceps Curl (Machine)", BodyPart.BICEPS, Category.MACHINE, "Biceps Curl (Machine)"),
    "Preacher Curl (Machine)" to New("Curl predicador (máquina)", "Preacher Curl (Machine)", BodyPart.BICEPS, Category.MACHINE, "Preacher Curl (Machine)"),
    "Preacher Curl (Barbell)" to New("Curl predicador (barra)", "Preacher Curl (Barbell)", BodyPart.BICEPS, Category.BARBELL, "Preacher Curl (Barbell)"),
    "Triceps Extension (Cable)" to New("Extensión de tríceps sobre la cabeza (polea)", "Overhead Triceps Extension (Cable)", BodyPart.TRICEPS, Category.CABLE, "Overhead Triceps Extension (Cable)"),
    "Triceps Extension (Machine)" to New("Extensión de tríceps (máquina)", "Triceps Extension (Machine)", BodyPart.TRICEPS, Category.MACHINE, "Triceps Extension (Machine)"),
    "Triceps Pushdown (Machine)" to New("Empuje de tríceps (máquina)", "Triceps Pushdown (Machine)", BodyPart.TRICEPS, Category.MACHINE, "Triceps Pushdown (Machine)"),
    "Standing Calf Raise (Barbell)" to New("Elevación de gemelos de pie (barra)", "Standing Calf Raise (Barbell)", BodyPart.CALVES, Category.BARBELL, "Standing Calf Raise (Barbell)"),
    "Standing Calf Raise (Dumbbell)" to New("Elevación de gemelos de pie (mancuernas)", "Standing Calf Raise (Dumbbell)", BodyPart.CALVES, Category.DUMBBELL, "Standing Calf Raise (Dumbbell)"),
    "Incline Bench Press (Smith Machine)" to New("Press inclinado (multipower)", "Incline Bench Press (Smith Machine)", BodyPart.CHEST, Category.MACHINE, "Incline Bench Press (Smith Machine)"),
    "Incline Chest Press (Machine)" to New("Press inclinado (máquina)", "Incline Chest Press (Machine)", BodyPart.CHEST, Category.MACHINE, "Incline Chest Press (Machine)"),
    "Reverse Curl (Dumbbell)" to New("Curl inverso (mancuernas)", "Reverse Curl (Dumbbell)", BodyPart.FOREARMS, Category.DUMBBELL, "Reverse Curl (Dumbbell)"),
    "Seated Leg Press (Machine)" to New("Prensa de piernas sentado", "Seated Leg Press", BodyPart.QUADS, Category.MACHINE, "Seated Leg Press"),
    "Seated Palms Up Wrist Curl (Dumbbell)" to New("Curl de muñeca (mancuernas)", "Wrist Curl (Dumbbell)", BodyPart.FOREARMS, Category.DUMBBELL, "Wrist Curl (Dumbbell)"),
    "Reverse Fly (Cable)" to New("Pájaros en polea", "Reverse Fly (Cable)", BodyPart.SHOULDERS, Category.CABLE, "Reverse Fly (Cable)"),
    "Pullover (Dumbbell)" to New("Pullover (mancuerna)", "Pullover (Dumbbell)", BodyPart.BACK, Category.OTHER, "Pullover (Dumbbell)"),
    "Upper back" to New("Upper back", "Upper back", BodyPart.BACK, Category.MACHINE, "Row (Machine)"),
    "Lateral tumbado" to New("Lateral tumbado", "Lateral tumbado", BodyPart.SHOULDERS, Category.OTHER, null),
    "Crunches Verticales" to New("Crunches verticales", "Vertical Crunch", BodyPart.CORE, Category.REPS, "Vertical Crunch"),
    "Sit Up" to New("Abdominales", "Sit Up", BodyPart.CORE, Category.REPS, "Crunch"),
    "Flat Leg Raise" to New("Elevación de piernas tumbado", "Lying Leg Raise", BodyPart.CORE, Category.REPS, "Lying Leg Raise"),
    "Wrist Roller" to New("Rodillo de muñeca", "Wrist Roller", BodyPart.FOREARMS, Category.OTHER, "Wrist Roller"),
)

/** Sessions from Strong with one exercise put in the place of another, for one that was matched wrongly; only those that change. */
fun rematched(workouts: List<Workout>, from: Long, to: Long): List<Workout> =
    workouts.filter { w -> w.source == FROM_STRONG && w.exercises.any { it.exerciseId == from } }
        .map { w -> w.copy(exercises = w.exercises.map { if (it.exerciseId == from) it.copy(exerciseId = to) else it }) }

/** Split at the separators, minding quotes, which may hold line breaks. */
fun parseCsv(text: String): List<List<String>> {
    val separator = text.substringBefore('\n').let { if (it.count { c -> c == ';' } > it.count { c -> c == ',' }) ';' else ',' }
    val rows = mutableListOf<List<String>>()
    var row = mutableListOf<String>()
    val field = StringBuilder()
    var quoted = false
    var i = 0
    fun endRow() { row += field.toString(); field.clear(); if (row.size > 1 || row[0].isNotEmpty()) rows += row; row = mutableListOf() }
    while (i < text.length) {
        val c = text[i]
        when {
            quoted && c == '"' && text.getOrNull(i + 1) == '"' -> { field.append('"'); i++ }
            c == '"' -> quoted = !quoted
            quoted -> field.append(c)
            c == separator -> { row += field.toString(); field.clear() }
            c == '\n' -> endRow()
            c != '\r' && c != '\uFEFF' -> field.append(c)
        }
        i++
    }
    if (field.isNotEmpty() || row.isNotEmpty()) endRow()
    return rows
}

private class Row(private val columns: Map<String, Int>, private val cells: List<String>) {
    fun text(vararg names: String): String = names.firstNotNullOfOrNull { columns[it.lowercase()] }?.let { cells.getOrNull(it) }.orEmpty().trim()
    fun number(vararg names: String): Double? = text(*names).replace(',', '.').toDoubleOrNull()
}

private val STAMP = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")
private val OFFSET = Regex("[+-]\\d\\d:\\d\\d")

/** The body part a name suggests, for exercises only their owner knows. */
private fun guessPart(name: String): BodyPart = name.lowercase().let { n ->
    fun has(vararg words: String) = words.any { it in n }
    when {
        has("tricep", "trícep", "skull") -> BodyPart.TRICEPS
        has("wrist", "forearm", "muñeca") -> BodyPart.FOREARMS
        has("leg curl", "hamstring", "romanian", "femoral") -> BodyPart.HAMSTRINGS
        has("curl", "bicep", "bícep") -> BodyPart.BICEPS
        has("calf", "gemelo") -> BodyPart.CALVES
        has("squat", "leg", "lunge", "step", "pierna", "sentadilla") -> BodyPart.QUADS
        has("glute", "hip", "cadera") -> BodyPart.GLUTES
        has("crunch", "ab ", "plank", "sit up", "abdom") -> BodyPart.CORE
        has("chest", "bench", "pecho", "fly") -> BodyPart.CHEST
        has("row", "pull", "lat ", "back", "deadlift", "espalda", "remo") -> BodyPart.BACK
        has("shoulder", "raise", "lateral", "overhead", "press", "hombro") -> BodyPart.SHOULDERS
        has("run", "cycl", "walk", "elliptical", "correr") -> BodyPart.CARDIO
        else -> BodyPart.FULL_BODY
    }
}

private fun guessCategory(name: String, rows: List<Row>): Category = when {
    "(Barbell)" in name -> Category.BARBELL
    "(Dumbbell)" in name -> Category.DUMBBELL
    "Machine" in name || "Plate Loaded" in name -> Category.MACHINE
    "(Cable" in name -> Category.CABLE
    "Assisted" in name -> Category.ASSISTED_BODYWEIGHT
    rows.any { (it.number("Distance (m)", "Distance") ?: 0.0) > 0 } -> Category.CARDIO
    rows.none { (it.number("Reps") ?: 0.0) > 0 } -> Category.DURATION
    rows.none { (it.number("Weight (kg)", "Weight") ?: 0.0) > 0 } -> Category.REPS
    else -> Category.OTHER
}

/**
 * Reads the CSV that Strong exports. `englishNames` gives each catalogue exercise's English name;
 * sessions that start at the same second as one in `history` are left out, so importing twice is safe.
 * Throws when the text isn't such an export.
 */
fun readStrong(text: String, exercises: Collection<Exercise>, englishNames: Map<Long, String>, history: List<Workout>, zone: ZoneId = ZoneId.systemDefault()): StrongImport {
    val table = parseCsv(text)
    val columns = table.firstOrNull().orEmpty().mapIndexed { i, name -> name.trim().lowercase() to i }.toMap()
    require("date" in columns && ("exercise" in columns || "exercise name" in columns) && "reps" in columns)
    val rows = table.drop(1).map { Row(columns, it) }.filter { !it.text("Set", "Set Order").contains("rest", ignoreCase = true) }

    val byName = buildMap {
        for (e in exercises) if (!e.archived) { put(e.name.lowercase(), e); englishNames[e.id]?.takeIf { !e.custom }?.let { put(it.lowercase(), e) } }
    }
    val byEnglish = englishNames.entries.associate { it.value to it.key }
    val created = mutableListOf<Exercise>()
    val found = rows.groupBy { it.text("Exercise", "Exercise Name") }.filterKeys { it.isNotEmpty() }.mapValues { (name, theirs) ->
        val new = NEW[name]
        byName[(SAME[name] ?: name).lowercase()] ?: new?.let { byName[it.es.lowercase()] ?: byName[it.en.lowercase()] } ?: Exercise(
            id = -1L - created.size, name = new?.let { t(it.es, it.en) } ?: name, custom = true,
            bodyPart = new?.part ?: guessPart(name), category = new?.category ?: guessCategory(name, theirs), drawing = new?.like?.let { byEnglish[it] },
        ).also { created += it }
    }

    val known = history.map { it.startedAt / 1000 }.toSet()
    var already = 0
    val notes = mutableMapOf<Long, String>()
    val workouts = rows.groupBy { it.text("Date") to it.text("Workout", "Workout Name") }.mapNotNull { (key, sets) ->
        val local = LocalDateTime.parse(key.first.take(19), STAMP)
        val offset = OFFSET.find(sets[0].text("Timezone"))?.let { ZoneOffset.of(it.value) }
        val start = (if (offset != null) local.toInstant(offset) else local.atZone(zone).toInstant()).toEpochMilli()
        if (start / 1000 in known) { already++; return@mapNotNull null }
        val entries = mutableListOf<ExerciseEntry>()
        var last: String? = null
        for (row in sets) {
            val name = row.text("Exercise", "Exercise Name")
            val exercise = found[name] ?: continue
            val set = strongSet(row, exercise)
            if (name == last) entries[entries.lastIndex] = entries.last().let { it.copy(sets = it.sets + set) }
            else {
                val note = row.text("Exercise Notes", "Notes").split("---").map { it.trim() }.filter { it.isNotEmpty() }.distinct().joinToString("\n")
                if (note.isNotEmpty()) notes[exercise.id] = note
                val group = row.text("Group")
                entries += ExerciseEntry(newUid(), exercise.id, if (group.isEmpty()) null else group.hashCode() and 0xFFFF, note, sets = listOf(set))
            }
            last = name
        }
        val seconds = sets[0].number("Workout Duration (s)")?.toLong() ?: 0
        Workout(kind = Kind.DONE, name = key.second.ifEmpty { defaultName(local.hour) }, note = sets[0].text("Workout Notes"), startedAt = start, endedAt = start + seconds * 1000, source = FROM_STRONG, exercises = entries)
    }
    val used = workouts.flatMap { w -> w.exercises.map { it.exerciseId } }.toSet()
    return StrongImport(workouts, created.filter { it.id in used }, notes.filterKeys { it in used }, already)
}

private fun strongSet(row: Row, exercise: Exercise): SetEntry {
    val reps = row.number("Reps")?.toInt()?.takeIf { it > 0 }
    val seconds = row.number("Duration (s)", "Seconds")?.toInt()?.takeIf { it > 0 }
    val type = when (row.text("Set", "Set Order")) { "W" -> SetType.WARMUP; "D" -> SetType.DROP; "F" -> SetType.FAILURE; else -> SetType.NORMAL }
    val base = SetEntry(newUid(), type, rpe = row.number("RPE"), done = true, restSec = row.number("Rest Timer (s)")?.toInt()?.takeIf { it > 0 })
    return when (exercise.category.fields) {
        Fields.WEIGHT_REPS -> base.copy(weight = (row.number("Weight (kg)", "Weight") ?: 0.0).let { if (it == 0.0) 0.0 else it }, reps = reps)
        Fields.REPS -> base.copy(reps = reps)
        // Without a timed exercise at hand, holds get logged with their seconds as repetitions.
        Fields.TIME, Fields.TIME_SPEED -> base.copy(seconds = seconds ?: reps)
        Fields.DISTANCE_TIME -> base.copy(km = row.number("Distance (m)")?.let { it / 1000 }, seconds = seconds)
    }
}
