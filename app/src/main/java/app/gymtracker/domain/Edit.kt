package app.gymtracker.domain

import java.util.concurrent.atomic.AtomicLong

private val lastUid = AtomicLong(System.currentTimeMillis() * 1000)
fun newUid(): Long = lastUid.incrementAndGet()

fun Workout.edit(entryUid: Long, change: (ExerciseEntry) -> ExerciseEntry): Workout =
    copy(exercises = exercises.map { if (it.uid == entryUid) change(it) else it })

fun Workout.editSet(setUid: Long, change: (SetEntry) -> SetEntry): Workout =
    copy(exercises = exercises.map { e -> if (e.sets.none { it.uid == setUid }) e else e.copy(sets = e.sets.map { if (it.uid == setUid) change(it) else it }) })

fun Workout.findSet(setUid: Long): SetEntry? = exercises.firstNotNullOfOrNull { e -> e.sets.firstOrNull { it.uid == setUid } }

/** A new entry with as many empty sets as last time, or one. */
fun newEntry(exercise: Exercise, previous: ExerciseEntry?, superset: Int? = null): ExerciseEntry {
    val like = previous?.sets?.filter { it.done }.orEmpty().ifEmpty { listOf(SetEntry(0, seconds = exercise.targetSec, restSec = exercise.restSec)) }
    return ExerciseEntry(newUid(), exercise.id, superset, sets = like.map {
        SetEntry(newUid(), it.type, seconds = it.seconds.takeIf { _ -> previous == null }, restSec = if (it.type == SetType.WARMUP) exercise.warmupRestSec else exercise.restSec)
    })
}

fun Workout.nextSuperset(): Int = (exercises.mapNotNull { it.superset }.maxOrNull() ?: -1) + 1

/** Another working set, resting as long as the one before it. */
fun Workout.addSet(entryUid: Long, exercise: Exercise): Workout = edit(entryUid) { e ->
    val last = e.sets.lastOrNull { it.type != SetType.WARMUP }
    e.copy(sets = e.sets + SetEntry(newUid(), restSec = if (last == null) exercise.restSec else last.restSec))
}

fun Workout.removeSet(setUid: Long): Workout =
    copy(exercises = exercises.map { e -> e.copy(sets = e.sets.filter { it.uid != setUid }) })

fun Workout.removeExercise(entryUid: Long): Workout = copy(exercises = exercises.filter { it.uid != entryUid }).dropLoneSupersets()

fun Workout.moveExercise(entryUid: Long, by: Int): Workout {
    val from = exercises.indexOfFirst { it.uid == entryUid }
    val to = from + by
    if (from < 0 || to !in exercises.indices) return this
    return copy(exercises = exercises.toMutableList().apply { add(to, removeAt(from)) })
}

/** Groups the exercises into one superset, next to each other after the first of them. */
fun Workout.makeSuperset(entryUids: Set<Long>): Workout {
    if (entryUids.size < 2) return this
    val group = nextSuperset()
    val members = exercises.filter { it.uid in entryUids }.map { it.copy(superset = group) }
    val first = exercises.indexOfFirst { it.uid in entryUids }
    val rest = exercises.filter { it.uid !in entryUids }
    return copy(exercises = rest.take(first) + members + rest.drop(first)).dropLoneSupersets()
}

fun Workout.leaveSuperset(entryUid: Long): Workout = edit(entryUid) { it.copy(superset = null) }.dropLoneSupersets()

private fun Workout.dropLoneSupersets(): Workout {
    val sizes = exercises.groupingBy { it.superset }.eachCount()
    return copy(exercises = exercises.map { if (it.superset != null && sizes[it.superset] == 1) it.copy(superset = null) else it })
}

/** The other exercise takes the entry's place with its number of sets, emptied. */
fun Workout.replaceExercise(entryUid: Long, exercise: Exercise): Workout = edit(entryUid) { e ->
    e.copy(exerciseId = exercise.id, note = "", sets = e.sets.map {
        SetEntry(newUid(), it.type, restSec = if (it.type == SetType.WARMUP) exercise.warmupRestSec else exercise.restSec)
    })
}

/** Fills what was left empty from the last time, as ticking a set does. */
fun SetEntry.filledFrom(previous: SetEntry?): SetEntry = copy(
    weight = weight ?: previous?.weight, reps = reps ?: previous?.reps,
    seconds = seconds ?: previous?.seconds, km = km ?: previous?.km, kmh = kmh ?: previous?.kmh,
)

/** Whether a set says enough to be ticked off. */
fun SetEntry.isComplete(category: Category): Boolean = when (category.fields) {
    Fields.WEIGHT_REPS -> (reps ?: 0) > 0 && (weight != null || category == Category.WEIGHTED_BODYWEIGHT || category == Category.ASSISTED_BODYWEIGHT)
    Fields.REPS -> (reps ?: 0) > 0
    Fields.DISTANCE_TIME -> (km ?: 0.0) > 0 || (seconds ?: 0) > 0
    Fields.TIME, Fields.TIME_SPEED -> (seconds ?: 0) > 0
}

/** Stops the set's stopwatch and notes what it ran. */
fun SetEntry.stopped(at: Long): SetEntry =
    if (runningSince == null) this else copy(seconds = ((at - runningSince) / 1000).toInt().coerceAtLeast(1), runningSince = null)

/** The finished session: ticked sets only, and no exercise left without one. */
fun Workout.finished(at: Long): Workout = copy(
    kind = Kind.DONE,
    endedAt = endedAt ?: at,
    exercises = exercises.map { e -> e.copy(sets = e.sets.filter { it.done }.map { it.copy(runningSince = null) }) }.filter { it.sets.isNotEmpty() },
).dropLoneSupersets()

/** The same exercises and sets, unticked, as a template or a new session. */
fun Workout.restarted(kind: Kind, at: Long, templateId: Long?): Workout = Workout(
    kind = kind, name = name, note = if (kind == Kind.TEMPLATE) note else "", startedAt = at, templateId = templateId,
    folderId = if (kind == Kind.TEMPLATE) folderId else null, icon = icon, color = color,
    exercises = exercises.map { e -> e.copy(uid = newUid(), sets = e.sets.map { it.copy(uid = newUid(), done = false, rpe = null, runningSince = null) }) },
)

/** Whether a session did other exercises or sets than its template, so it may be worth updating. */
fun differs(template: Workout, session: Workout): Boolean {
    fun shape(w: Workout) = w.exercises.map { e -> e.exerciseId to e.sets.map { listOf(it.type, it.weight, it.reps, it.seconds, it.km, it.kmh) } }
    return shape(template) != shape(session)
}

fun defaultName(hour: Int): String = when (hour) {
    in 5..11 -> t("Entrenamiento de mañana", "Morning workout")
    in 12..14 -> t("Entrenamiento de mediodía", "Midday workout")
    in 15..19 -> t("Entrenamiento de tarde", "Afternoon workout")
    in 20..23 -> t("Entrenamiento de noche", "Evening workout")
    else -> t("Entrenamiento de madrugada", "Night workout")
}

/** What comes after ticking a set of `entryUid`: the rest of its superset in turn, then its own sets, then the others. */
fun Workout.nextUp(entryUid: Long): Pair<ExerciseEntry, SetEntry>? {
    val index = exercises.indexOfFirst { it.uid == entryUid }
    if (index < 0) return null
    val entry = exercises[index]
    val group = if (entry.superset == null) listOf(entry) else exercises.filter { it.superset == entry.superset }
    val turn = group.indexOf(entry)
    val order = group.drop(turn + 1) + group.take(turn + 1) + exercises.drop(index + 1) + exercises.take(index)
    return order.firstNotNullOfOrNull { e -> e.sets.firstOrNull { !it.done }?.let { e to it } }
}
