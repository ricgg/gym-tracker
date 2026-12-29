package app.gymtracker.data

import app.gymtracker.domain.*
import kotlin.random.Random

/** One place in a routine: the catalogue exercises that can fill it, with the sets and the repetitions (or minutes) that suit it. */
private class Slot(val sets: Int, val amounts: List<Int>, vararg val options: List<Long>)

// Exercises that do the same job, by catalogue id.
private val FLAT_PRESS = listOf<Long>(1, 2, 6, 7)
private val INCLINE_PRESS = listOf<Long>(3, 4, 130, 135)
private val CHEST_FLY = listOf<Long>(8, 9, 10, 11, 12)
private val SHOULDER_PRESS = listOf<Long>(35, 36, 37, 38)
private val LATERAL_RAISE = listOf<Long>(39, 40, 41)
private val REAR_SHOULDER = listOf<Long>(43, 44, 45, 134)
private val TRICEPS = listOf<Long>(55, 56, 57, 58, 125, 126, 127)
private val VERTICAL_PULL = listOf<Long>(16, 17, 18, 19, 20, 119, 120)
private val ROW = listOf<Long>(22, 24, 25, 26, 27, 121)
private val BICEPS = listOf<Long>(47, 48, 49, 50, 51, 52, 53, 54, 122, 123, 124)
private val SQUAT = listOf<Long>(66, 67, 68, 69)
private val SECOND_LEG = listOf<Long>(71, 72, 74, 132, 137)
private val HINGE = listOf<Long>(77, 78, 83)
private val LEG_CURL = listOf<Long>(79, 80)
private val CALVES = listOf<Long>(88, 89, 90, 128, 129)
private val CORE = listOf<Long>(93, 94, 95, 96, 118, 136, 138)
private val CARDIO = listOf<Long>(106, 107, 110, 111, 112, 113)

private val MAIN = listOf(6, 8)
private val SECOND = listOf(8, 10)
private val DETAIL = listOf(12, 15)

/**
 * The big lifts go first with more sets and fewer repetitions, the small muscles last with more of them;
 * no movement is done twice and each day covers all it is meant to.
 */
private val ROUTINES: Map<String, List<Slot>> = mapOf(
    "Cuerpo entero A" to listOf(Slot(4, MAIN, SQUAT), Slot(3, SECOND, FLAT_PRESS), Slot(3, SECOND, ROW), Slot(3, DETAIL, LATERAL_RAISE), Slot(3, DETAIL, CORE)),
    "Cuerpo entero B" to listOf(Slot(4, MAIN, HINGE), Slot(3, SECOND, SHOULDER_PRESS), Slot(3, SECOND, VERTICAL_PULL), Slot(3, SECOND, SECOND_LEG), Slot(3, DETAIL, BICEPS, TRICEPS)),
    "Empuje" to listOf(Slot(4, MAIN, FLAT_PRESS), Slot(3, SECOND, SHOULDER_PRESS), Slot(3, SECOND, INCLINE_PRESS, CHEST_FLY), Slot(3, DETAIL, LATERAL_RAISE), Slot(3, DETAIL, TRICEPS)),
    "Tirón" to listOf(Slot(4, MAIN, VERTICAL_PULL), Slot(3, SECOND, ROW), Slot(3, SECOND, ROW, VERTICAL_PULL), Slot(3, DETAIL, REAR_SHOULDER), Slot(3, DETAIL, BICEPS)),
    "Pierna" to listOf(Slot(4, MAIN, SQUAT), Slot(3, SECOND, HINGE), Slot(3, SECOND, SECOND_LEG), Slot(3, DETAIL, LEG_CURL), Slot(4, DETAIL, CALVES)),
    "Cardio" to listOf(Slot(1, listOf(5, 10), listOf(116L)), Slot(1, listOf(10, 15, 20), CARDIO), Slot(1, listOf(10, 15), CARDIO)),
)

private fun routineOf(template: Workout): List<Slot>? = ROUTINES[spanishExamples[template.name] ?: template.name]

/** Whether the template is one of the examples, which are the ones that know what their day is for. */
fun canRandomize(template: Workout): Boolean = routineOf(template) != null

/** An example with other exercises for the same day. The weights are left for each exercise's last ones. */
fun randomized(template: Workout, exercises: Collection<Exercise>, random: Random = Random): Workout {
    val slots = routineOf(template) ?: return template
    val usable = exercises.filter { !it.archived }
    // One that came from Strong before it was in the catalogue is known by its drawing.
    fun find(id: Long) = usable.firstOrNull { it.id == id } ?: usable.firstOrNull { it.custom && it.drawing == id }
    val used = mutableSetOf<Long>()
    return template.copy(exercises = slots.mapNotNull { slot ->
        val exercise = slot.options.toList().shuffled(random).firstNotNullOfOrNull { options -> options.mapNotNull(::find).filter { it.id !in used }.randomOrNull(random) } ?: return@mapNotNull null
        used += exercise.id
        val amount = slot.amounts.random(random)
        val timed = exercise.category.fields !in setOf(Fields.WEIGHT_REPS, Fields.REPS)
        ExerciseEntry(newUid(), exercise.id, sets = List(slot.sets) {
            SetEntry(newUid(), reps = amount.takeIf { !timed }, seconds = (amount * 60).takeIf { timed }, restSec = exercise.restSec)
        })
    })
}
