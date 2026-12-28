package app.gymtracker.domain

import kotlinx.serialization.Serializable

/** What each set of an exercise records. */
enum class Fields { WEIGHT_REPS, REPS, DISTANCE_TIME, TIME_SPEED, TIME }

enum class Category(val label: String, val fields: Fields) {
    BARBELL("Barra", Fields.WEIGHT_REPS),
    DUMBBELL("Mancuerna", Fields.WEIGHT_REPS),
    MACHINE("Máquina", Fields.WEIGHT_REPS),
    CABLE("Polea", Fields.WEIGHT_REPS),
    OTHER("Otro con peso", Fields.WEIGHT_REPS),
    WEIGHTED_BODYWEIGHT("Peso corporal con lastre", Fields.WEIGHT_REPS),
    ASSISTED_BODYWEIGHT("Peso corporal asistido", Fields.WEIGHT_REPS),
    REPS("Solo repeticiones", Fields.REPS),
    CARDIO("Distancia y tiempo", Fields.DISTANCE_TIME),
    TIME_SPEED("Tiempo y velocidad", Fields.TIME_SPEED),
    DURATION("Duración", Fields.TIME),
}

enum class BodyPart(val label: String) {
    CHEST("Pecho"),
    BACK("Espalda"),
    SHOULDERS("Hombros"),
    BICEPS("Bíceps"),
    TRICEPS("Tríceps"),
    FOREARMS("Antebrazos"),
    CORE("Core"),
    QUADS("Cuádriceps"),
    HAMSTRINGS("Femorales"),
    GLUTES("Glúteos"),
    CALVES("Gemelos"),
    FULL_BODY("Cuerpo entero"),
    CARDIO("Cardio"),
}

enum class SetType(val label: String, val letter: String?, val help: String) {
    NORMAL("Normal", null, "Serie de trabajo."),
    WARMUP("Calentamiento", "W", "Prepara el movimiento con poco peso. No cuenta para volumen ni récords."),
    DROP("Serie decreciente", "D", "Bajas el peso y sigues sin descansar."),
    FAILURE("Fallo", "F", "Llegas hasta que no sale otra repetición."),
}

enum class Metric(val label: String) {
    VOLUME("Volumen total"),
    VOLUME_INCREASE("Aumento de volumen"),
    REPS("Repeticiones totales"),
    WEIGHT_PER_REP("Peso/Repetición"),
}

@Serializable
data class Exercise(
    val id: Long = 0,
    val name: String,
    val bodyPart: BodyPart,
    val category: Category,
    val instructions: String = "",
    val custom: Boolean = false,
    val archived: Boolean = false,
    /** Shown every time the exercise is done. */
    val stickyNote: String = "",
    val restSec: Int = 120,
    val warmupRestSec: Int = 60,
    /** The weight typed is one dumbbell's and two are lifted. */
    val doubled: Boolean = category == Category.DUMBBELL,
    val barKg: Double = 20.0,
    /** The time a first set starts with. */
    val targetSec: Int? = null,
)

@Serializable
data class SetEntry(
    val uid: Long,
    val type: SetType = SetType.NORMAL,
    val weight: Double? = null,
    val reps: Int? = null,
    val seconds: Int? = null,
    val km: Double? = null,
    val kmh: Double? = null,
    /** When its stopwatch was started; null while it isn't running. */
    val runningSince: Long? = null,
    val rpe: Double? = null,
    val done: Boolean = false,
    /** Rest after the set; null for none. */
    val restSec: Int? = 120,
)

@Serializable
data class ExerciseEntry(
    val uid: Long,
    val exerciseId: Long,
    val superset: Int? = null,
    val note: String = "",
    val metric: Metric? = null,
    val sets: List<SetEntry> = emptyList(),
)

enum class Kind { ACTIVE, DONE, TEMPLATE }

/** A session under way, a finished one or a template: all three are the same list of exercises and sets. */
@Serializable
data class Workout(
    val id: Long = 0,
    val kind: Kind,
    val name: String,
    val note: String = "",
    val startedAt: Long = 0,
    val endedAt: Long? = null,
    val folderId: Long? = null,
    val templateId: Long? = null,
    /** A `Badge` id and an ARGB colour, both optional; a session takes its template's. */
    val icon: String? = null,
    val color: Long? = null,
    /** The user's body weight then, for exercises that lift it. */
    val bodyweight: Double? = null,
    val exercises: List<ExerciseEntry> = emptyList(),
)

@Serializable
data class Folder(val id: Long = 0, val name: String)

enum class Measure(val label: String, val unit: String, val part: Boolean = true) {
    WEIGHT("Peso", "kg", false),
    BODY_FAT("Porcentaje de grasa corporal", "%", false),
    CALORIES("Consumo de calorías", "kcal", false),
    NECK("Cuello", "cm"),
    SHOULDERS("Hombros", "cm"),
    CHEST("Pecho", "cm"),
    LEFT_BICEP("Bíceps izquierdo", "cm"),
    RIGHT_BICEP("Bíceps derecho", "cm"),
    LEFT_FOREARM("Antebrazo izquierdo", "cm"),
    RIGHT_FOREARM("Antebrazo derecho", "cm"),
    UPPER_ABS("Abdomen superior", "cm"),
    WAIST("Cintura", "cm"),
    LOWER_ABS("Abdomen inferior", "cm"),
    HIPS("Caderas", "cm"),
    LEFT_THIGH("Muslo izquierdo", "cm"),
    RIGHT_THIGH("Muslo derecho", "cm"),
    LEFT_CALF("Gemelo izquierdo", "cm"),
    RIGHT_CALF("Gemelo derecho", "cm"),
}

@Serializable
data class Reading(val id: Long = 0, val measure: Measure, val value: Double, val at: Long)
