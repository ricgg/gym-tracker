package app.gymtracker.domain

import kotlinx.serialization.Serializable

/** What each set of an exercise records. */
enum class Fields { WEIGHT_REPS, REPS, DISTANCE_TIME, TIME_SPEED, TIME }

enum class Category(private val es: String, private val en: String, val fields: Fields) {
    BARBELL("Barra", "Barbell", Fields.WEIGHT_REPS),
    DUMBBELL("Mancuerna", "Dumbbell", Fields.WEIGHT_REPS),
    MACHINE("Máquina", "Machine", Fields.WEIGHT_REPS),
    CABLE("Polea", "Cable", Fields.WEIGHT_REPS),
    OTHER("Otro con peso", "Other weight", Fields.WEIGHT_REPS),
    WEIGHTED_BODYWEIGHT("Peso corporal con lastre", "Weighted bodyweight", Fields.WEIGHT_REPS),
    ASSISTED_BODYWEIGHT("Peso corporal asistido", "Assisted bodyweight", Fields.WEIGHT_REPS),
    REPS("Solo repeticiones", "Reps only", Fields.REPS),
    CARDIO("Distancia y tiempo", "Distance and time", Fields.DISTANCE_TIME),
    TIME_SPEED("Tiempo y velocidad", "Time and speed", Fields.TIME_SPEED),
    DURATION("Duración", "Duration", Fields.TIME);

    val label: String get() = t(es, en)
}

enum class BodyPart(private val es: String, private val en: String) {
    CHEST("Pecho", "Chest"),
    BACK("Espalda", "Back"),
    SHOULDERS("Hombros", "Shoulders"),
    BICEPS("Bíceps", "Biceps"),
    TRICEPS("Tríceps", "Triceps"),
    FOREARMS("Antebrazos", "Forearms"),
    CORE("Core", "Core"),
    QUADS("Cuádriceps", "Quads"),
    HAMSTRINGS("Femorales", "Hamstrings"),
    GLUTES("Glúteos", "Glutes"),
    CALVES("Gemelos", "Calves"),
    FULL_BODY("Cuerpo entero", "Full body"),
    CARDIO("Cardio", "Cardio");

    val label: String get() = t(es, en)
}

enum class SetType(private val es: String, private val en: String, val letter: String?, private val helpEs: String, private val helpEn: String) {
    NORMAL("Normal", "Normal", null, "Serie de trabajo.", "A working set."),
    WARMUP("Calentamiento", "Warm-up", "W", "Prepara el movimiento con poco peso. No cuenta para volumen ni récords.", "Readies the movement with little weight. It doesn't count for volume or records."),
    DROP("Serie decreciente", "Drop set", "D", "Bajas el peso y sigues sin descansar.", "You lower the weight and go on without resting."),
    FAILURE("Fallo", "Failure", "F", "Llegas hasta que no sale otra repetición.", "You go on until not one more rep comes out.");

    val label: String get() = t(es, en)
    val help: String get() = t(helpEs, helpEn)
}

enum class Metric(private val es: String, private val en: String) {
    VOLUME("Volumen total", "Total volume"),
    VOLUME_INCREASE("Aumento de volumen", "Volume increase"),
    REPS("Repeticiones totales", "Total reps"),
    WEIGHT_PER_REP("Peso/Repetición", "Weight/Rep");

    val label: String get() = t(es, en)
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
    /** The catalogue exercise whose drawing a custom one borrows. */
    val drawing: Long? = null,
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
    /** The app it was imported from. */
    val source: String? = null,
    val exercises: List<ExerciseEntry> = emptyList(),
)

@Serializable
data class Folder(val id: Long = 0, val name: String)

enum class Measure(private val es: String, private val en: String, val unit: String, val part: Boolean = true) {
    WEIGHT("Peso", "Weight", "kg", false),
    BODY_FAT("Porcentaje de grasa corporal", "Body fat percentage", "%", false),
    CALORIES("Consumo de calorías", "Calorie intake", "kcal", false),
    NECK("Cuello", "Neck", "cm"),
    SHOULDERS("Hombros", "Shoulders", "cm"),
    CHEST("Pecho", "Chest", "cm"),
    LEFT_BICEP("Bíceps izquierdo", "Left biceps", "cm"),
    RIGHT_BICEP("Bíceps derecho", "Right biceps", "cm"),
    LEFT_FOREARM("Antebrazo izquierdo", "Left forearm", "cm"),
    RIGHT_FOREARM("Antebrazo derecho", "Right forearm", "cm"),
    UPPER_ABS("Abdomen superior", "Upper abs", "cm"),
    WAIST("Cintura", "Waist", "cm"),
    LOWER_ABS("Abdomen inferior", "Lower abs", "cm"),
    HIPS("Caderas", "Hips", "cm"),
    LEFT_THIGH("Muslo izquierdo", "Left thigh", "cm"),
    RIGHT_THIGH("Muslo derecho", "Right thigh", "cm"),
    LEFT_CALF("Gemelo izquierdo", "Left calf", "cm"),
    RIGHT_CALF("Gemelo derecho", "Right calf", "cm");

    val label: String get() = t(es, en)
}

@Serializable
data class Reading(val id: Long = 0, val measure: Measure, val value: Double, val at: Long)
