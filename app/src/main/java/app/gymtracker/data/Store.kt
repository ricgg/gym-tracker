package app.gymtracker.data

import android.content.Context
import androidx.room.*
import app.gymtracker.domain.*
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import java.time.LocalDate
import kotlinx.serialization.json.Json

/** Exercises and workouts are kept as JSON: they are always read whole, and a new field needs no migration. */
@Entity(tableName = "exercise")
data class ExerciseRow(@PrimaryKey(autoGenerate = true) val id: Long = 0, val body: String)

@Entity(tableName = "workout", indices = [Index("kind", "startedAt")])
data class WorkoutRow(@PrimaryKey(autoGenerate = true) val id: Long = 0, val kind: String, val startedAt: Long, val body: String)

@Entity(tableName = "folder")
data class FolderRow(@PrimaryKey(autoGenerate = true) val id: Long = 0, val name: String)

@Entity(tableName = "reading", indices = [Index("measure", "at")])
data class ReadingRow(@PrimaryKey(autoGenerate = true) val id: Long = 0, val measure: String, val value: Double, val at: Long)

/** The lines drawn on one expanded chart, as the page's own JSON. */
@Entity(tableName = "drawing")
data class DrawingRow(@PrimaryKey val chart: String, val body: String)

@Dao
interface GymDao {
    @Query("SELECT * FROM exercise") fun exercises(): Flow<List<ExerciseRow>>
    @Query("SELECT * FROM workout WHERE kind = :kind ORDER BY startedAt DESC, id") fun workouts(kind: String): Flow<List<WorkoutRow>>
    @Query("SELECT * FROM workout WHERE kind = 'ACTIVE' LIMIT 1") suspend fun active(): WorkoutRow?
    @Query("SELECT * FROM folder ORDER BY id") fun folders(): Flow<List<FolderRow>>
    @Query("SELECT * FROM reading ORDER BY at DESC, id DESC") fun readings(): Flow<List<ReadingRow>>
    @Query("SELECT * FROM reading WHERE measure = 'WEIGHT' ORDER BY at DESC, id DESC") suspend fun weights(): List<ReadingRow>
    @Query("SELECT body FROM drawing WHERE chart = :chart") suspend fun drawing(chart: String): String?
    @Query("SELECT * FROM drawing") suspend fun drawings(): List<DrawingRow>
    @Query("SELECT COUNT(*) FROM exercise") suspend fun exerciseCount(): Int

    @Query("SELECT MAX(id) FROM exercise") suspend fun lastExerciseId(): Long?

    @Upsert suspend fun put(row: ExerciseRow): Long
    @Upsert suspend fun put(row: WorkoutRow): Long
    @Upsert suspend fun put(row: FolderRow): Long
    @Upsert suspend fun put(row: ReadingRow): Long
    @Upsert suspend fun put(row: DrawingRow)

    @Query("DELETE FROM workout WHERE id = :id") suspend fun deleteWorkout(id: Long)
    @Query("DELETE FROM workout WHERE kind = 'ACTIVE'") suspend fun deleteActive()
    @Query("DELETE FROM folder WHERE id = :id") suspend fun deleteFolder(id: Long)
    @Query("DELETE FROM reading WHERE id = :id") suspend fun deleteReading(id: Long)
    @Query("DELETE FROM drawing WHERE chart = :chart") suspend fun deleteDrawing(chart: String)

    @Query("DELETE FROM exercise") suspend fun clearExercises()
    @Query("DELETE FROM workout") suspend fun clearWorkouts()
    @Query("DELETE FROM folder") suspend fun clearFolders()
    @Query("DELETE FROM reading") suspend fun clearReadings()
    @Query("DELETE FROM drawing") suspend fun clearDrawings()
}

@Database(entities = [ExerciseRow::class, WorkoutRow::class, FolderRow::class, ReadingRow::class, DrawingRow::class], version = 1)
abstract class GymDatabase : RoomDatabase() {
    abstract fun dao(): GymDao
}

@Serializable
data class Prefs(
    /** "es", "en" or null for the phone's. */
    val language: String? = null,
    /** null follows the phone. */
    val dark: Boolean? = null,
    /** Which tab the app opens on, by the time of day. */
    val start: List<StartWindow> = DEFAULT_START,
    val startOtherwise: HomeTab = HomeTab.TRAIN,
    val weighIn: WeighIn = WeighIn(),
    /** Look for a new version when the app opens. */
    val checkUpdates: Boolean = true,
    /** The range picked in each chart, by its key: a `ChartRange` id. */
    val chartRanges: Map<String, String> = emptyMap(),
    val autoRest: Boolean = true,
    val keepScreenOn: Boolean = true,
    val sounds: Boolean = true,
    val confirmDeleteSet: Boolean = false,
    /** "Anterior" looks only at sessions of the same template. */
    val previousFromTemplate: Boolean = false,
    val plates: List<Double> = listOf(25.0, 20.0, 15.0, 10.0, 5.0, 2.5, 1.25),
    val widgets: List<String> = listOf("lifted", "weeks", "muscles", "measure:WEIGHT"),
)

@Serializable
data class Backup(
    val version: Int = 1,
    val exercises: List<Exercise>,
    val workouts: List<Workout>,
    val folders: List<Folder>,
    val readings: List<Reading>,
    val drawings: Map<String, String>,
    val prefs: Prefs,
)

private const val FIRST_CUSTOM_ID = 10_000L

/** Goes up when `Seed.kt` gains something that installed apps should get too: see `addNewExamples`. */
private const val SEED_VERSION = 6

val json = Json { ignoreUnknownKeys = true; encodeDefaults = false }

class Store(context: Context, private val scope: CoroutineScope) {
    private val db = Room.databaseBuilder(context, GymDatabase::class.java, "gym.db").build()
    private val dao = db.dao()
    private val prefsFile = context.getSharedPreferences("prefs", Context.MODE_PRIVATE)

    val prefs = MutableStateFlow(prefsFile.getString("prefs", null)?.let { runCatching { json.decodeFromString<Prefs>(it) }.getOrNull() } ?: Prefs())

    init {
        Lang.use(prefs.value.language)
    }

    /** Catalogue texts follow it. */
    private val language = MutableStateFlow(Lang.english)

    val exercises: StateFlow<Map<Long, Exercise>> = dao.exercises()
        .combine(language) { rows, _ -> rows.associate { it.id to localized(json.decodeFromString<Exercise>(it.body).copy(id = it.id)) } }.keep(emptyMap())
    val history: StateFlow<List<Workout>> = dao.workouts(Kind.DONE.name).map { it.map(::workout) }.keep(emptyList())
    /** The records each finished session broke, by workout and set. */
    val records: StateFlow<Map<Long, Map<Long, List<RecordType>>>> = combine(history, exercises) { h, e -> allRecordsBroken(h, e) }.keep(emptyMap())
    val templates: StateFlow<List<Workout>> = dao.workouts(Kind.TEMPLATE.name).combine(language) { rows, _ -> rows.map { workout(it).let { w -> w.copy(name = localizedExample(w.name)) } } }.keep(emptyList())
    val folders: StateFlow<List<Folder>> = dao.folders().combine(language) { rows, _ -> rows.map { Folder(it.id, localizedExample(it.name)) } }.keep(emptyList())
    val readings: StateFlow<List<Reading>> = dao.readings()
        .map { it.map(::reading) }.keep(emptyList())

    /** The session under way lives here; each change is also written, so it survives the app being killed. */
    val active = MutableStateFlow<Workout?>(null)
    val ready = MutableStateFlow(false)
    private val saves = Channel<Workout?>(Channel.CONFLATED)

    private fun <T> Flow<T>.keep(initial: T) = flowOn(Dispatchers.Default).stateIn(scope, SharingStarted.Eagerly, initial)
    private fun reading(row: ReadingRow) = Reading(row.id, Measure.valueOf(row.measure), row.value, row.at)
    private fun workout(row: WorkoutRow) = json.decodeFromString<Workout>(row.body).copy(id = row.id)
    private fun row(w: Workout) = WorkoutRow(w.id, w.kind.name, w.startedAt, json.encodeToString(Workout.serializer(), w))
    private fun row(e: Exercise) = ExerciseRow(e.id, json.encodeToString(Exercise.serializer(), e))

    init {
        scope.launch(Dispatchers.IO) {
            if (dao.exerciseCount() == 0) db.withTransaction {
                seedExercises.forEach { dao.put(row(it)) }
                val folder = dao.put(FolderRow(name = "Ejemplos"))
                seedTemplates(folder).forEach { dao.put(row(it)) }
            }
            else if (prefsFile.getInt("seed", 1) < SEED_VERSION) addNewExamples()
            prefsFile.edit().putInt("seed", SEED_VERSION).apply()
            active.value = dao.active()?.let(::workout)
            ready.value = true
            for (session in saves) db.withTransaction {
                dao.deleteActive()
                if (session != null) dao.put(row(session.copy(id = 0)))
            }
        }
    }

    /** Brings an app installed earlier up to the current catalogue and examples; whatever its user changed or used stays. */
    private suspend fun addNewExamples() = db.withTransaction {
        val used = (dao.workouts(Kind.DONE.name).first().map(::workout) + listOfNotNull(dao.active()?.let(::workout))).flatMap { w -> w.exercises.map { it.exerciseId } }.toSet()
        val exercises = dao.exercises().first().map { json.decodeFromString<Exercise>(it.body).copy(id = it.id) }.associateBy { it.id }
        val byEnglish = englishNames.entries.associate { it.value to it.key }
        for (seed in seedExercises) {
            val old = exercises[seed.id]
            // Whoever imported one of these from Strong already has it, with its history: it only needs its own drawing.
            val theirs = if (old == null) exercises.values.firstOrNull { it.custom && it.name in setOf(seed.name, englishNames[seed.id]) } else null
            if (theirs != null) { dao.put(row(theirs.copy(drawing = seed.id, instructions = theirs.instructions.ifEmpty { seed.instructions }))); continue }
            val stale = old != null && !old.custom && old.id !in used && (old.category != seed.category || old.name in setOf("Correr al aire libre", "Escaladora"))
            val reworded = old != null && old.instructions.startsWith("Tumbado en la máquina, con las piernas sujetas") && old.instructions != seed.instructions
            if (reworded) dao.put(row(old!!.copy(instructions = seed.instructions)))
            else if (old == null || stale) dao.put(row(seed.copy(stickyNote = old?.stickyNote.orEmpty(), archived = old?.archived ?: false)))
        }
        if (prefsFile.getInt("seed", 1) < 6) {
            // The iso-lateral row used to come in as the machine row with a chest pad.
            val padded = byEnglish.getValue("Row (Machine)")
            val free = byEnglish.getValue("Iso-Lateral Row (Machine)")
            val moved = rematched(dao.workouts(Kind.DONE.name).first().map(::workout), padded, free)
            moved.forEach { dao.put(row(it)) }
            val note = exercises[padded]?.stickyNote.orEmpty()
            if (moved.isNotEmpty() && note.isNotEmpty()) {
                dao.put(row(exercises.getValue(padded).copy(stickyNote = "")))
                dao.put(row(seedExercises.first { it.id == free }.copy(stickyNote = note)))
            }
            // Dropped from the app; archived so that the session that has it keeps its sets.
            exercises.values.firstOrNull { it.custom && it.name == "Lateral tumbado" }?.let { dao.put(row(it.copy(archived = true))) }
        }
        val folder = dao.folders().first().firstOrNull { it.name in setOf("Ejemplos", "Examples") } ?: return@withTransaction
        val existing = dao.workouts(Kind.TEMPLATE.name).first().map(::workout).filter { it.folderId == folder.id }
        for (example in seedTemplates(folder.id)) {
            val old = existing.firstOrNull { it.name == example.name }
            when {
                example.name == "Cardio" && (old == null || old.exercises.size == 1) -> dao.put(row(example.copy(id = old?.id ?: 0)))
                old != null && old.icon == null -> dao.put(row(old.copy(icon = example.icon, color = example.color)))
            }
        }
    }

    /** For writes that must finish even if the screen that asked goes away. */
    fun run(block: suspend Store.() -> Unit) { scope.launch { block() } }

    fun setActive(workout: Workout?) {
        active.value = workout
        saves.trySend(workout)
    }

    fun setPrefs(change: (Prefs) -> Prefs) {
        val next = change(prefs.value)
        Lang.use(next.language)
        language.value = Lang.english
        prefs.value = next
        prefsFile.edit().putString("prefs", json.encodeToString(Prefs.serializer(), prefs.value)).apply()
    }

    /** Returns the row's id. */
    suspend fun save(workout: Workout): Long = dao.put(row(workout)).let { if (workout.id != 0L) workout.id else it }
    suspend fun save(exercise: Exercise): Long {
        // The user's own start far from the catalogue, which can then grow without meeting them.
        val id = if (exercise.id != 0L) exercise.id else maxOf(FIRST_CUSTOM_ID, (dao.lastExerciseId() ?: 0) + 1)
        dao.put(row(exercise.copy(id = id)))
        return id
    }
    suspend fun save(folder: Folder) { dao.put(FolderRow(folder.id, folder.name)) }
    suspend fun save(reading: Reading) { dao.put(ReadingRow(reading.id, reading.measure.name, reading.value, reading.at)) }
    suspend fun latestWeight(): Reading? = dao.weights().firstOrNull()?.let(::reading)

    /** One weight a day: a second one for the same day corrects it. */
    suspend fun saveWeight(kg: Double, day: LocalDate) = save(weightFor(day, kg, dao.weights().map(::reading), System.currentTimeMillis()))

    suspend fun deleteWorkout(id: Long) = dao.deleteWorkout(id)
    suspend fun deleteReading(id: Long) = dao.deleteReading(id)

    /** Its templates stay, outside any folder. */
    suspend fun deleteFolder(id: Long) = db.withTransaction {
        templates.value.filter { it.folderId == id }.forEach { dao.put(row(it.copy(folderId = null))) }
        dao.deleteFolder(id)
    }

    /** Adds everything or nothing. */
    suspend fun addFromStrong(import: StrongImport) = db.withTransaction {
        val ids = import.newExercises.associate { it.id to save(it.copy(id = 0, stickyNote = import.stickyNotes[it.id].orEmpty())) }
        for ((id, note) in import.stickyNotes) exercises.value[id]?.takeIf { it.stickyNote.isEmpty() }?.let { save(it.copy(stickyNote = note)) }
        for (w in import.workouts) save(w.copy(exercises = w.exercises.map { it.copy(exerciseId = ids[it.exerciseId] ?: it.exerciseId) }))
    }

    /** Adds everything or nothing. */
    suspend fun addReadings(all: List<Reading>) = db.withTransaction { all.forEach { save(it) } }

    /** Takes the imported sessions out again; exercises and notes stay. */
    suspend fun removeStrong() = db.withTransaction { history.value.filter { it.source == FROM_STRONG }.forEach { dao.deleteWorkout(it.id) } }

    suspend fun drawings(chart: String): String = dao.drawing(chart) ?: "[]"
    fun saveDrawings(chart: String, body: String) {
        scope.launch(Dispatchers.IO) { if (body == "[]") dao.deleteDrawing(chart) else dao.put(DrawingRow(chart, body)) }
    }

    suspend fun export(): String = json.encodeToString(
        Backup.serializer(),
        Backup(
            exercises = exercises.value.values.toList(), workouts = history.value + templates.value, folders = folders.value,
            readings = readings.value, drawings = dao.drawings().associate { it.chart to it.body }, prefs = prefs.value,
        ),
    )

    /** Replaces everything. Throws before touching anything when the text is no backup. */
    suspend fun import(text: String) {
        val backup = json.decodeFromString(Backup.serializer(), text)
        require(backup.exercises.isNotEmpty())
        db.withTransaction {
            dao.clearExercises(); dao.clearWorkouts(); dao.clearFolders(); dao.clearReadings(); dao.clearDrawings()
            backup.exercises.forEach { dao.put(row(it)) }
            backup.workouts.forEach { dao.put(row(it)) }
            backup.folders.forEach { dao.put(FolderRow(it.id, it.name)) }
            backup.readings.forEach { dao.put(ReadingRow(it.id, it.measure.name, it.value, it.at)) }
            backup.drawings.forEach { (chart, body) -> dao.put(DrawingRow(chart, body)) }
        }
        setPrefs { backup.prefs }
    }
}
