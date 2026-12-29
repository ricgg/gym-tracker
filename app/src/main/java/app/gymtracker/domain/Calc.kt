package app.gymtracker.domain

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import kotlin.math.max
import kotlin.math.roundToLong

/** Above this many reps the formula says little about a single one. */
private const val MAX_1RM_REPS = 30

/** Epley's estimate of the most that could be lifted once. */
fun oneRepMax(weight: Double, reps: Int): Double = when {
    reps <= 0 || weight <= 0 -> 0.0
    reps == 1 -> weight
    else -> weight * (1 + minOf(reps, MAX_1RM_REPS) / 30.0)
}

/** The kilos one repetition moves: both dumbbells, or the body plus (or minus) what is typed. */
fun repLoad(exercise: Exercise, set: SetEntry, bodyweight: Double?): Double {
    val typed = set.weight ?: 0.0
    return when (exercise.category) {
        Category.WEIGHTED_BODYWEIGHT -> (bodyweight ?: 0.0) + typed
        Category.ASSISTED_BODYWEIGHT -> max(0.0, (bodyweight ?: 0.0) - typed)
        else -> if (exercise.doubled) typed * 2 else typed
    }
}

fun setVolume(exercise: Exercise, set: SetEntry, bodyweight: Double?): Double =
    if (exercise.category.fields != Fields.WEIGHT_REPS) 0.0 else repLoad(exercise, set, bodyweight) * (set.reps ?: 0)

/** Kilometres: typed, or worked out from the speed. */
val SetEntry.distance: Double get() = km ?: ((kmh ?: 0.0) * (seconds ?: 0) / 3600)

/** Done and not a warm-up: what volume, records and charts count. */
val SetEntry.counts: Boolean get() = done && type != SetType.WARMUP

fun entryVolume(exercise: Exercise, entry: ExerciseEntry, bodyweight: Double?): Double =
    entry.sets.filter { it.counts }.sumOf { setVolume(exercise, it, bodyweight) }

fun workoutVolume(workout: Workout, exercises: Map<Long, Exercise>): Double =
    workout.exercises.sumOf { e -> exercises[e.exerciseId]?.let { entryVolume(it, e, workout.bodyweight) } ?: 0.0 }

/** What a focus metric reads for an exercise in the session under way. */
fun metricValue(metric: Metric, exercise: Exercise, entry: ExerciseEntry, bodyweight: Double?, previousVolume: Double?): String {
    val volume = entryVolume(exercise, entry, bodyweight)
    val reps = entry.sets.filter { it.counts }.sumOf { it.reps ?: 0 }
    return when (metric) {
        Metric.VOLUME -> "${formatNumber(volume)} kg"
        Metric.VOLUME_INCREASE ->
            if (previousVolume == null || previousVolume == 0.0) "+0%"
            else ((volume / previousVolume - 1) * 100).roundToLong().let { if (it >= 0) "+$it%" else "$it%" }
        Metric.REPS -> "$reps reps"
        Metric.WEIGHT_PER_REP -> "${formatNumber(if (reps == 0) 0.0 else volume / reps)} kg"
    }
}

enum class RecordType(private val es: String, private val en: String) {
    ONE_RM("1RM", "1RM"), VOLUME("Vol.", "Vol."), WEIGHT("Peso", "Weight"), REPS("Reps", "Reps"), DISTANCE("Dist.", "Dist."), DURATION("Tiempo", "Time"), SPEED("Vel.", "Speed");

    val label: String get() = t(es, en)
}

/** A set's figure for each record its exercise can hold. */
fun recordFigures(exercise: Exercise, set: SetEntry, bodyweight: Double?): Map<RecordType, Double> = when (exercise.category) {
    Category.ASSISTED_BODYWEIGHT -> mapOf(RecordType.VOLUME to setVolume(exercise, set, bodyweight), RecordType.REPS to (set.reps ?: 0).toDouble())
    else -> when (exercise.category.fields) {
        Fields.WEIGHT_REPS -> mapOf(
            RecordType.ONE_RM to oneRepMax(set.weight ?: 0.0, set.reps ?: 0),
            RecordType.VOLUME to setVolume(exercise, set, bodyweight),
            RecordType.WEIGHT to if ((set.reps ?: 0) > 0) set.weight ?: 0.0 else 0.0,
        )
        Fields.REPS -> mapOf(RecordType.REPS to (set.reps ?: 0).toDouble())
        Fields.DISTANCE_TIME -> mapOf(RecordType.DISTANCE to (set.km ?: 0.0), RecordType.DURATION to (set.seconds ?: 0).toDouble())
        Fields.TIME_SPEED -> mapOf(RecordType.DURATION to (set.seconds ?: 0).toDouble(), RecordType.SPEED to (set.kmh ?: 0.0))
        Fields.TIME -> mapOf(RecordType.DURATION to (set.seconds ?: 0).toDouble())
    }
}

data class Record(val type: RecordType, val value: Double, val set: SetEntry, val workout: Workout)

fun bestRecords(exercise: Exercise, workouts: List<Workout>): Map<RecordType, Record> {
    val best = mutableMapOf<RecordType, Record>()
    for (workout in workouts.sortedBy { it.startedAt }) for (entry in workout.exercises) {
        if (entry.exerciseId != exercise.id) continue
        for (set in entry.sets) if (set.counts) for ((type, value) in recordFigures(exercise, set, workout.bodyweight)) {
            if (value > (best[type]?.value ?: 0.0)) best[type] = Record(type, value, set, workout)
        }
    }
    return best
}

/** The records each set of `workout` broke against everything before it, by set uid. One set per record. */
fun recordsBroken(workout: Workout, history: List<Workout>, exercises: Map<Long, Exercise>): Map<Long, List<RecordType>> {
    val before = history.filter { it.id != workout.id && it.startedAt < workout.startedAt }
    val broken = mutableMapOf<Long, MutableList<RecordType>>()
    for (id in workout.exercises.map { it.exerciseId }.distinct()) {
        val exercise = exercises[id] ?: continue
        val old = bestRecords(exercise, before)
        for ((type, record) in bestRecords(exercise, listOf(workout))) {
            if (record.value > (old[type]?.value ?: 0.0) + 1e-6) broken.getOrPut(record.set.uid) { mutableListOf() } += type
        }
    }
    return broken
}

/** `recordsBroken` for every session at once, by workout id: one pass in order, as a long history is too slow to go over for each. */
fun allRecordsBroken(history: List<Workout>, exercises: Map<Long, Exercise>): Map<Long, Map<Long, List<RecordType>>> {
    val best = mutableMapOf<Pair<Long, RecordType>, Double>()
    return history.sortedBy { it.startedAt }.associate { workout ->
        val broken = mutableMapOf<Long, MutableList<RecordType>>()
        for (id in workout.exercises.map { it.exerciseId }.distinct()) for ((type, record) in bestRecords(exercises[id] ?: continue, listOf(workout))) {
            val old = best[id to type] ?: 0.0
            if (record.value > old + 1e-6) broken.getOrPut(record.set.uid) { mutableListOf() } += type
            best[id to type] = maxOf(old, record.value)
        }
        workout.id to broken
    }
}

/** The latest finished entry of an exercise before `before`; from the same template only when asked. */
fun previousEntry(exerciseId: Long, history: List<Workout>, before: Long, templateId: Long? = null): ExerciseEntry? =
    history.asSequence()
        .filter { it.startedAt < before && (templateId == null || it.templateId == templateId) }
        .sortedByDescending { it.startedAt }
        .firstNotNullOfOrNull { w -> w.exercises.firstOrNull { it.exerciseId == exerciseId && it.sets.any(SetEntry::done) } }

/** The previous set to show beside set `index`: warm-ups match warm-ups, working sets match working sets. */
fun previousSet(sets: List<SetEntry>, index: Int, previous: ExerciseEntry?): SetEntry? {
    val warmup = sets[index].type == SetType.WARMUP
    val nth = sets.take(index).count { (it.type == SetType.WARMUP) == warmup }
    return previous?.sets?.filter { it.done && (it.type == SetType.WARMUP) == warmup }?.getOrNull(nth)
}

/** What an empty set suggests: the same set last time or, for one more than then, the values of the set above. */
fun suggestedSet(sets: List<SetEntry>, index: Int, previous: ExerciseEntry?): SetEntry? =
    previousSet(sets, index, previous) ?: (index - 1 downTo 0).firstOrNull { (sets[it].type == SetType.WARMUP) == (sets[index].type == SetType.WARMUP) }
        ?.let { sets[it].filledFrom(suggestedSet(sets, it, previous)) }

private val WARMUP_STEPS = listOf(0.4 to 10, 0.6 to 5, 0.8 to 3)

/** Warm-ups building up to a working weight, rounded to 2.5 kg and never under the empty bar. */
fun warmupSets(workingWeight: Double, minimum: Double): List<Pair<Double, Int>> =
    WARMUP_STEPS.map { (share, reps) -> max(minimum, (workingWeight * share / 2.5).roundToLong() * 2.5) to reps }
        .filter { it.first < workingWeight }
        .distinctBy { it.first }

val ALL_PLATES = listOf(25.0, 20.0, 15.0, 10.0, 5.0, 2.5, 1.25, 1.0, 0.5, 0.25)

data class Plates(val perSide: List<Double>, val missing: Double)

/** The plates for each side of the bar, heaviest first, and the total kilos they can't make up. */
fun platesFor(total: Double, bar: Double, available: Collection<Double>): Plates {
    var side = (total - bar) / 2
    if (side < 0) return Plates(emptyList(), total - bar)
    val used = mutableListOf<Double>()
    for (plate in available.sortedDescending()) while (side >= plate - 1e-9) {
        used += plate
        side -= plate
    }
    return Plates(used, (side * 2).let { if (it < 1e-6) 0.0 else it })
}

enum class ExerciseChart(private val es: String, private val en: String, val unit: String) {
    ONE_RM("1RM estimado", "Estimated 1RM", "kg"),
    MAX_WEIGHT("Peso máximo", "Heaviest weight", "kg"),
    VOLUME("Volumen por sesión", "Volume per workout", "kg"),
    REPS("Repeticiones por sesión", "Reps per workout", "reps"),
    DISTANCE("Distancia por sesión", "Distance per workout", "km"),
    DURATION("Tiempo por sesión", "Time per workout", "min"),
    SPEED("Velocidad máxima", "Top speed", "km/h");

    val label: String get() = t(es, en)
}

fun chartsFor(category: Category): List<ExerciseChart> = when {
    category == Category.ASSISTED_BODYWEIGHT -> listOf(ExerciseChart.VOLUME, ExerciseChart.REPS)
    else -> when (category.fields) {
        Fields.WEIGHT_REPS -> listOf(ExerciseChart.ONE_RM, ExerciseChart.MAX_WEIGHT, ExerciseChart.VOLUME, ExerciseChart.REPS)
        Fields.REPS -> listOf(ExerciseChart.REPS)
        Fields.DISTANCE_TIME -> listOf(ExerciseChart.DISTANCE, ExerciseChart.DURATION)
        Fields.TIME_SPEED -> listOf(ExerciseChart.DURATION, ExerciseChart.SPEED, ExerciseChart.DISTANCE)
        Fields.TIME -> listOf(ExerciseChart.DURATION)
    }
}

/** A chart point: UTC midnight of the local day, in seconds. */
data class Point(val time: Long, val value: Double)

fun dayOf(millis: Long, zone: ZoneId = ZoneId.systemDefault()): LocalDate = Instant.ofEpochMilli(millis).atZone(zone).toLocalDate()

private fun LocalDate.chartTime() = atStartOfDay(ZoneOffset.UTC).toEpochSecond()

fun exerciseSeries(chart: ExerciseChart, exercise: Exercise, history: List<Workout>, zone: ZoneId = ZoneId.systemDefault()): List<Point> =
    history.groupBy { dayOf(it.startedAt, zone) }.toSortedMap().mapNotNull { (day, workouts) ->
        val sets = workouts.flatMap { w -> w.exercises.filter { it.exerciseId == exercise.id }.flatMap { e -> e.sets.filter { it.counts }.map { w to it } } }
        val value = when (chart) {
            ExerciseChart.ONE_RM -> sets.maxOfOrNull { (_, s) -> oneRepMax(s.weight ?: 0.0, s.reps ?: 0) }
            ExerciseChart.MAX_WEIGHT -> sets.maxOfOrNull { (_, s) -> s.weight ?: 0.0 }
            ExerciseChart.VOLUME -> sets.sumOf { (w, s) -> setVolume(exercise, s, w.bodyweight) }
            ExerciseChart.REPS -> sets.sumOf { (_, s) -> s.reps ?: 0 }.toDouble()
            ExerciseChart.DISTANCE -> sets.sumOf { (_, s) -> s.distance }
            ExerciseChart.SPEED -> sets.maxOfOrNull { (_, s) -> s.kmh ?: 0.0 }
            ExerciseChart.DURATION -> sets.sumOf { (_, s) -> s.seconds ?: 0 } / 60.0
        }
        value?.takeIf { it > 0 }?.let { Point(day.chartTime(), it) }
    }

/** Kilos lifted each day trained, in every session or only in those called `name`. */
fun liftedSeries(history: List<Workout>, exercises: Map<Long, Exercise>, name: String? = null, zone: ZoneId = ZoneId.systemDefault()): List<Point> =
    history.filter { name == null || it.name == name }.groupBy { dayOf(it.startedAt, zone) }.toSortedMap()
        .map { (day, workouts) -> Point(day.chartTime(), workouts.sumOf { workoutVolume(it, exercises) }) }.filter { it.value > 0 }

/** One point a day: the day's last reading. */
fun measureSeries(readings: List<Reading>, zone: ZoneId = ZoneId.systemDefault()): List<Point> =
    readings.sortedBy { it.at }.associateBy { dayOf(it.at, zone) }.toSortedMap().map { (day, r) -> Point(day.chartTime(), r.value) }

/** Working sets per body part since `since`, for the muscle map. */
fun setsPerBodyPart(history: List<Workout>, exercises: Map<Long, Exercise>, since: Long): Map<BodyPart, Int> =
    history.filter { it.startedAt >= since }.flatMap { it.exercises }
        .groupBy { exercises[it.exerciseId]?.bodyPart }
        .mapNotNull { (part, entries) -> part?.let { it to entries.sumOf { e -> e.sets.count(SetEntry::counts) } } }
        .filter { it.second > 0 }.toMap()

fun formatNumber(value: Double, decimals: Int = 2): String {
    val text = String.format(java.util.Locale.ROOT, "%.${decimals}f", value).trimEnd('0').trimEnd('.')
    return (if (text == "-0" || text.isEmpty()) "0" else text).replace('.', if (Lang.english) '.' else ',')
}

fun formatClock(seconds: Long): String {
    val s = max(0, seconds)
    return if (s >= 3600) "%d:%02d:%02d".format(s / 3600, s / 60 % 60, s % 60) else "%d:%02d".format(s / 60, s % 60)
}

/** A set as text: "20 kg × 10", "5 km · 25:00", "1:30". */
fun describeSet(exercise: Exercise, set: SetEntry): String {
    val rpe = set.rpe?.let { " @ ${formatNumber(it)}" } ?: ""
    return when (exercise.category.fields) {
        Fields.WEIGHT_REPS -> {
            val sign = when (exercise.category) { Category.WEIGHTED_BODYWEIGHT -> "+"; Category.ASSISTED_BODYWEIGHT -> "-"; else -> "" }
            "$sign${formatNumber(set.weight ?: 0.0)} kg × ${set.reps ?: 0}"
        }
        Fields.REPS -> "${set.reps ?: 0} reps"
        Fields.DISTANCE_TIME -> "${formatNumber(set.km ?: 0.0)} km · ${formatClock((set.seconds ?: 0).toLong())}"
        Fields.TIME_SPEED -> formatClock((set.seconds ?: 0).toLong()) + (set.kmh?.let { " · ${formatNumber(it)} km/h" } ?: "")
        Fields.TIME -> formatClock((set.seconds ?: 0).toLong())
    } + rpe
}

/** The set a history card shows as best: highest 1RM, or longest, or most reps. */
fun bestSet(exercise: Exercise, entry: ExerciseEntry): SetEntry? = entry.sets.filter { it.counts }.maxByOrNull {
    when (exercise.category.fields) {
        Fields.WEIGHT_REPS -> if (exercise.category == Category.ASSISTED_BODYWEIGHT) -(it.weight ?: 0.0) else oneRepMax(it.weight ?: 0.0, it.reps ?: 0)
        Fields.REPS -> (it.reps ?: 0).toDouble()
        Fields.DISTANCE_TIME -> it.km ?: 0.0
        Fields.TIME, Fields.TIME_SPEED -> (it.seconds ?: 0).toDouble()
    }
}

/** Days trained in a row. */
data class Streak(val current: Int, val best: Int)

/** Today only adds: until it is over, not having trained yet doesn't break the streak. */
fun streak(trained: Set<LocalDate>, today: LocalDate): Streak {
    fun runEndingOn(day: LocalDate) = generateSequence(day) { it.minusDays(1) }.takeWhile { it in trained }.count()
    val current = runEndingOn(if (today in trained) today else today.minusDays(1))
    val best = trained.filter { it.plusDays(1) !in trained }.maxOfOrNull(::runEndingOn) ?: 0
    return Streak(current, best)
}

/** The reading to save for a day's weight: that day's latest corrected, or a new one (at 8:00 when it isn't today's). */
fun weightFor(day: LocalDate, kg: Double, weights: List<Reading>, now: Long, zone: ZoneId = ZoneId.systemDefault()): Reading =
    weights.filter { dayOf(it.at, zone) == day }.maxByOrNull { it.at }?.copy(value = kg)
        ?: Reading(0, Measure.WEIGHT, kg, if (day == dayOf(now, zone)) now else day.atTime(8, 0).atZone(zone).toInstant().toEpochMilli())

/** How much of a chart shows, counted back from its last point. The web chart knows them by `id`. */
enum class ChartRange(val id: String, val days: Int?, private val es: String, private val en: String) {
    WEEK("7D", 7, "7D", "7D"),
    MONTH("1M", 30, "1M", "1M"),
    QUARTER("3M", 91, "3M", "3M"),
    HALF("6M", 182, "6M", "6M"),
    YEAR("1Y", 365, "1A", "1Y"),
    ALL("ALL", null, "Todo", "All");

    val label: String get() = t(es, en)
}

/** The points of a range, or the last two when it holds fewer, so there is still a line. */
fun List<Point>.within(range: ChartRange): List<Point> {
    val days = range.days ?: return this
    val from = (lastOrNull() ?: return this).time - days * 86_400L
    return takeLast(maxOf(2, count { it.time >= from }))
}
