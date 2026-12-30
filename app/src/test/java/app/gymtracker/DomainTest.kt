package app.gymtracker

import app.gymtracker.domain.*
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset

private val MADRID = ZoneId.of("Europe/Madrid")
private val press = Exercise(1, "Press Arnold", BodyPart.SHOULDERS, Category.DUMBBELL)
private val squat = Exercise(2, "Sentadilla", BodyPart.QUADS, Category.BARBELL)
private val dips = Exercise(3, "Fondos", BodyPart.CHEST, Category.WEIGHTED_BODYWEIGHT)
private val plank = Exercise(4, "Plancha", BodyPart.CORE, Category.DURATION)
private val all = listOf(press, squat, dips, plank).associateBy { it.id }

private fun at(day: Int, hour: Int = 18) = LocalDateTime.of(2026, 12, day, hour, 0).atZone(MADRID).toInstant().toEpochMilli()
private fun done(weight: Double, reps: Int, type: SetType = SetType.NORMAL) = SetEntry(newUid(), type, weight, reps, done = true)
private fun session(id: Long, day: Int, exercise: Exercise, vararg sets: SetEntry, hour: Int = 18) =
    Workout(id, Kind.DONE, "s$id", startedAt = at(day, hour), endedAt = at(day, hour) + 1, bodyweight = 80.0, exercises = listOf(ExerciseEntry(newUid(), exercise.id, sets = sets.toList())))

class CalcTest {
    @Test fun `matches the session recorded in Strong`() {
        val w = session(1, 28, press, done(20.0, 10))
        assertEquals(400.0, workoutVolume(w, all), 0.0)
        assertEquals(27, Math.round(oneRepMax(20.0, 10)))
        assertEquals(setOf(RecordType.ONE_RM, RecordType.VOLUME, RecordType.WEIGHT), recordsBroken(w, emptyList(), all).values.single().toSet())
    }

    @Test fun `one rep is its own maximum and none is zero`() {
        assertEquals(100.0, oneRepMax(100.0, 1), 0.0)
        assertEquals(0.0, oneRepMax(100.0, 0), 0.0)
    }

    @Test fun `bodyweight exercises lift the body too`() {
        assertEquals(900.0, setVolume(dips, done(10.0, 10), 80.0), 0.0)
        val assisted = dips.copy(category = Category.ASSISTED_BODYWEIGHT)
        assertEquals(600.0, setVolume(assisted, done(20.0, 10), 80.0), 0.0)
    }

    @Test fun `warm-ups and unticked sets count for nothing`() {
        val w = session(1, 1, squat, done(60.0, 5, SetType.WARMUP), done(100.0, 5), done(200.0, 5).copy(done = false))
        assertEquals(500.0, workoutVolume(w, all), 0.0)
        assertEquals(100.0, bestRecords(squat, listOf(w))[RecordType.WEIGHT]!!.value, 0.0)
    }

    @Test fun `a record must beat what came before, not equal it, and ignores later sessions`() {
        val first = session(1, 1, squat, done(100.0, 5))
        val same = session(2, 2, squat, done(100.0, 5))
        val later = session(3, 3, squat, done(150.0, 5))
        val history = listOf(first, same, later)
        assertTrue(recordsBroken(same, history, all).isEmpty())
        assertEquals(3, recordsBroken(first, history, all).values.flatten().size)
        val heavier = session(4, 4, squat, done(155.0, 1))
        assertEquals(listOf(RecordType.WEIGHT), recordsBroken(heavier, history, all).values.flatten())
    }

    @Test fun `previous sets line up by kind`() {
        val before = session(1, 1, squat, done(40.0, 10, SetType.WARMUP), done(100.0, 5), done(105.0, 4)).exercises[0]
        val now = listOf(SetEntry(1), SetEntry(2), SetEntry(3))
        assertEquals(100.0, previousSet(now, 0, before)!!.weight!!, 0.0)
        assertEquals(105.0, previousSet(now, 1, before)!!.weight!!, 0.0)
        assertNull(previousSet(now, 2, before))
        assertEquals(40.0, previousSet(listOf(SetEntry(1, SetType.WARMUP)), 0, before)!!.weight!!, 0.0)
    }

    @Test fun `previous comes from the latest earlier session, or the same template`() {
        val a = session(1, 1, squat, done(90.0, 5)).copy(templateId = 7)
        val b = session(2, 2, squat, done(100.0, 5))
        assertEquals(100.0, previousEntry(2, listOf(a, b), at(3))!!.sets[0].weight!!, 0.0)
        assertEquals(90.0, previousEntry(2, listOf(a, b), at(3), 7)!!.sets[0].weight!!, 0.0)
        assertNull(previousEntry(2, listOf(a, b), at(1)))
    }

    @Test fun `plates per side`() {
        assertEquals(Plates(listOf(25.0, 15.0), 0.0), platesFor(100.0, 20.0, listOf(25.0, 15.0, 10.0)))
        assertEquals(Plates(emptyList(), 0.0), platesFor(20.0, 20.0, ALL_PLATES))
        assertEquals(2.0, platesFor(42.0, 20.0, listOf(10.0)).missing, 1e-6)
        assertEquals(-10.0, platesFor(10.0, 20.0, ALL_PLATES).missing, 0.0)
        assertEquals(listOf(1.25), platesFor(22.5, 20.0, ALL_PLATES).perSide)
    }

    @Test fun `warm-ups climb to the working weight`() {
        assertEquals(listOf(40.0 to 10, 60.0 to 5, 80.0 to 3), warmupSets(100.0, 20.0))
        assertEquals(emptyList<Pair<Double, Int>>(), warmupSets(20.0, 20.0))
    }

    @Test fun `series take one point per local day`() {
        val late = session(1, 1, squat, done(100.0, 5), hour = 0)
        val evening = session(2, 1, squat, done(110.0, 5), hour = 23)
        val points = exerciseSeries(ExerciseChart.MAX_WEIGHT, squat, listOf(evening, late), MADRID)
        assertEquals(listOf(Point(LocalDate.of(2026, 12, 1).atStartOfDay(ZoneOffset.UTC).toEpochSecond(), 110.0)), points)
        val weights = measureSeries(listOf(Reading(1, Measure.WEIGHT, 81.0, at(2, 20)), Reading(2, Measure.WEIGHT, 80.0, at(2, 8)), Reading(3, Measure.WEIGHT, 79.0, at(1))), MADRID)
        assertEquals(listOf(79.0, 81.0), weights.map { it.value })
    }

    @Test fun `texts`() {
        assertEquals("22,5", formatNumber(22.5))
        assertEquals("100", formatNumber(100.0))
        assertEquals("0", formatNumber(-0.001))
        assertEquals("1:05", formatClock(65))
        assertEquals("1:01:01", formatClock(3661))
        assertEquals("20 kg × 10 @ 8,5", describeSet(press, done(20.0, 10).copy(rpe = 8.5)))
        assertEquals("1:30", describeSet(plank, SetEntry(1, seconds = 90)))
    }
}

class EditTest {
    private fun live() = Workout(9, Kind.ACTIVE, "x", startedAt = at(5), exercises = listOf(
        ExerciseEntry(1, 1, sets = listOf(SetEntry(11), SetEntry(12))),
        ExerciseEntry(2, 2, sets = listOf(SetEntry(21))),
        ExerciseEntry(3, 3, sets = listOf(SetEntry(31))),
    ))

    @Test fun `finishing keeps ticked sets only`() {
        val w = live().editSet(12) { it.copy(weight = 20.0, reps = 5, done = true) }.finished(at(5) + 60_000)
        assertEquals(Kind.DONE, w.kind)
        assertEquals(listOf(12L), w.exercises.flatMap { e -> e.sets.map { it.uid } })
        assertEquals(at(5) + 60_000, w.endedAt)
    }

    @Test fun `a superset gathers its exercises and dissolves when one is left`() {
        val w = live().makeSuperset(setOf(1, 3))
        assertEquals(listOf(1L, 3L, 2L), w.exercises.map { it.uid })
        assertEquals(listOf(0, 0, null), w.exercises.map { it.superset })
        assertTrue(w.removeExercise(1).exercises.all { it.superset == null })
        assertTrue(w.leaveSuperset(3).exercises.all { it.superset == null })
    }

    @Test fun `moving stops at the ends`() {
        assertEquals(listOf(2L, 1L, 3L), live().moveExercise(1, 1).exercises.map { it.uid })
        assertEquals(live(), live().moveExercise(1, -1))
    }

    @Test fun `ticking fills blanks from last time but keeps what was typed`() {
        val filled = SetEntry(1, reps = 8).filledFrom(done(50.0, 10))
        assertEquals(50.0, filled.weight!!, 0.0)
        assertEquals(8, filled.reps)
        assertFalse(SetEntry(1, weight = 50.0).isComplete(Category.BARBELL))
        assertTrue(SetEntry(1, reps = 8).isComplete(Category.WEIGHTED_BODYWEIGHT))
    }

    @Test fun `repeating starts fresh and unticked`() {
        val again = session(5, 1, squat, done(100.0, 5)).restarted(Kind.ACTIVE, at(9), null)
        assertEquals(0L, again.id)
        assertNull(again.endedAt)
        val set = again.exercises.single().sets.single()
        assertFalse(set.done)
        assertEquals(100.0, set.weight!!, 0.0)
    }

    @Test fun `a new entry has last time's sets, empty`() {
        val previous = session(1, 1, squat, done(40.0, 10, SetType.WARMUP), done(100.0, 5)).exercises[0]
        val entry = newEntry(squat, previous)
        assertEquals(listOf(SetType.WARMUP, SetType.NORMAL), entry.sets.map { it.type })
        assertTrue(entry.sets.all { it.weight == null })
        assertEquals(listOf<Int?>(60, 120), entry.sets.map { it.restSec })
    }

    @Test fun `a session differs from its template when sets or weights change`() {
        val template = session(1, 1, squat, done(100.0, 5))
        assertFalse(differs(template, template.restarted(Kind.ACTIVE, 0, 1)))
        assertTrue(differs(template, session(2, 2, squat, done(102.5, 5))))
    }

    @Test fun `next up goes round the superset before moving on`() {
        val w = live().makeSuperset(setOf(1, 2)).editSet(11) { it.copy(done = true) }
        assertEquals(21L, w.nextUp(1)!!.second.uid)
        val both = w.editSet(21) { it.copy(done = true) }
        assertEquals(12L, both.nextUp(2)!!.second.uid)
        assertEquals(31L, both.editSet(12) { it.copy(done = true) }.nextUp(1)!!.second.uid)
        assertNull(both.editSet(12) { it.copy(done = true) }.editSet(31) { it.copy(done = true) }.nextUp(3))
    }

    @Test fun `a session takes its template's icon and colour`() {
        val template = live().copy(kind = Kind.TEMPLATE, icon = "chest", color = 0xFFEF5350)
        assertEquals("chest" to 0xFFEF5350, template.restarted(Kind.ACTIVE, 0, 9).let { it.icon to it.color })
    }

    @Test fun `the streak counts days in a row and survives until today ends`() {
        val today = LocalDate.of(2026, 12, 28)
        fun ago(vararg days: Long) = days.map { today.minusDays(it) }.toSet()
        assertEquals(Streak(0, 0), streak(emptySet(), today))
        assertEquals(Streak(3, 3), streak(ago(0, 1, 2), today))
        assertEquals(Streak(2, 2), streak(ago(1, 2), today))
        assertEquals(Streak(0, 4), streak(ago(2, 3, 4, 5), today))
        assertEquals(Streak(1, 3), streak(ago(0, 2, 3, 4), today))
    }

    @Test fun `the examples and their exercises exist`() {
        val templates = app.gymtracker.data.seedTemplates(1)
        val run = app.gymtracker.data.seedExercises.single { it.name == "Correr" }
        assertTrue(run.id in templates.single { it.name == "Cardio" }.exercises.map { it.exerciseId })
        assertEquals(app.gymtracker.data.seedExercises.size, app.gymtracker.data.seedExercises.map { it.name }.toSet().size)
    }

    @Test fun `a day keeps one weight`() {
        val today = LocalDate.of(2026, 12, 5)
        val saved = listOf(Reading(4, Measure.WEIGHT, 81.0, at(5, 7)))
        assertEquals(Reading(4, Measure.WEIGHT, 80.5, at(5, 7)), weightFor(today, 80.5, saved, at(5, 20), MADRID))
        assertEquals(Reading(0, Measure.WEIGHT, 80.5, at(5, 20)), weightFor(today, 80.5, emptyList(), at(5, 20), MADRID))
        assertEquals(Reading(0, Measure.WEIGHT, 82.0, at(4, 8)), weightFor(today.minusDays(1), 82.0, saved, at(5, 20), MADRID))
    }

    @Test fun `lifted kilos add up by day and can be narrowed to one workout`() {
        val history = listOf(
            session(1, 1, squat, done(100.0, 5)).copy(name = "Pierna"), session(2, 1, press, done(20.0, 10), hour = 20).copy(name = "Empuje"),
            session(3, 3, squat, done(110.0, 5)).copy(name = "Pierna"), session(4, 4, plank, SetEntry(1, seconds = 60, done = true)).copy(name = "Pierna"),
        )
        assertEquals(listOf(900.0, 550.0), liftedSeries(history, all, zone = MADRID).map { it.value })
        assertEquals(listOf(500.0, 550.0), liftedSeries(history, all, "Pierna", MADRID).map { it.value })
    }

    @Test fun `timed sets run a stopwatch and give a distance from the speed`() {
        assertEquals(SetEntry(1, seconds = 45), SetEntry(1, seconds = 60, runningSince = 1_000).stopped(46_500))
        val run = Exercise(9, "Correr", BodyPart.CARDIO, Category.TIME_SPEED, targetSec = 600)
        assertEquals(600, newEntry(run, null).sets.single().seconds)
        val set = SetEntry(1, seconds = 600, kmh = 9.0, done = true)
        assertEquals(1.5, set.distance, 1e-9)
        assertEquals("10:00 · 9 km/h", describeSet(run, set))
        assertTrue(SetEntry(1, seconds = 600).isComplete(Category.TIME_SPEED))
        assertEquals(setOf(RecordType.DURATION, RecordType.SPEED), bestRecords(run, listOf(session(1, 1, run, set))).keys)
    }

    @Test fun `the English catalogue lines up and the language can go back and forth`() {
        try {
            val bench = app.gymtracker.data.seedExercises.first()
            val pairs = app.gymtracker.data.seedExercises.map { es -> Lang.english = true; es to app.gymtracker.data.localized(es) }
            assertTrue(pairs.all { (es, en) -> es.instructions != en.instructions })
            assertEquals("Stairmaster", pairs.single { it.first.name.startsWith("Stairmaster") }.second.name)
            assertEquals("Dead Hang", pairs.single { it.first.name == "Colgarse de la barra" }.second.name)
            assertEquals("Distance Run", pairs.single { it.first.name == "Correr con distancia" }.second.name)
            assertEquals("22.5", formatNumber(22.5))
            assertEquals("Push", app.gymtracker.data.localizedExample("Empuje"))
            Lang.english = false
            assertEquals(bench, app.gymtracker.data.localized(pairs.first().second))
            assertEquals("Mi press", app.gymtracker.data.localized(bench.copy(name = "Mi press")).name)
            assertEquals("Empuje", app.gymtracker.data.localizedExample("Push"))
        } finally {
            Lang.english = false
        }
    }

    @Test fun `a set beyond last time's suggests the one above it`() {
        val last = session(1, 1, squat, done(100.0, 5)).exercises[0]
        val now = listOf(SetEntry(1), SetEntry(2), SetEntry(3, SetType.WARMUP), SetEntry(4))
        assertEquals(100.0, suggestedSet(now, 1, last)!!.weight!!, 0.0)
        assertEquals(5, suggestedSet(now, 3, last)!!.reps)
        assertNull(suggestedSet(now, 2, last))
        assertEquals(110.0, suggestedSet(listOf(SetEntry(1, weight = 110.0), SetEntry(2)), 1, null)!!.weight!!, 0.0)
        assertNull(suggestedSet(now, 0, null))
    }

    @Test fun `every catalogue exercise has its drawing`() {
        val icons = app.gymtracker.ui.parseIcons(java.io.File("src/main/assets/exercise-icons.txt").readText())
        assertEquals(app.gymtracker.data.seedExercises.size, icons.size)
        assertTrue(icons.all { icon -> icon.any { it.color == 'b' } && icon.any { it.color == 'm' } && icon.all { s -> s.points.isNotEmpty() && s.points.all { (x, y) -> x in 0f..100f && y in 0f..100f } } })
    }

    @Test fun `the opening screen follows the time of day`() {
        fun at(hour: Int, minute: Int = 0, windows: List<StartWindow> = DEFAULT_START) = startTab(windows, HomeTab.PROFILE, hour * 60 + minute)
        assertEquals(listOf(HomeTab.PROFILE, HomeTab.MEASURES, HomeTab.MEASURES, HomeTab.PROFILE), listOf(at(5, 59), at(6), at(11, 59), at(12)))
        assertEquals(HomeTab.TRAIN, at(18))
        assertEquals(HomeTab.PROFILE, at(18, 0, DEFAULT_START.map { it.copy(enabled = false) }))
        val night = listOf(StartWindow(HomeTab.HISTORY, 22 * 60, 2 * 60))
        assertEquals(listOf(HomeTab.HISTORY, HomeTab.HISTORY, HomeTab.PROFILE), listOf(at(23, 0, night), at(1, 0, night), at(2, 0, night)))
    }

    @Test fun `every catalogue exercise moves, and never past its square`() {
        val motions = java.io.File("src/main/assets/exercise-motion.txt").readText().trim().lines().map { app.gymtracker.ui.parseMotion(it) }
        assertEquals(app.gymtracker.data.seedExercises.size, motions.size)
        for (motion in motions) {
            val (left, top, side) = motion.box
            assertTrue(side in 50f..150f && motion.frames.size > 7 && motion.periodMs in 500..5000)
            assertTrue(listOf(0L, 333L, 1300L, 4999L).all { ms -> motion.at(ms).all { s -> s.points.all { (x, y) -> x in left..left + side && y in top..top + side } } })
            assertTrue(motion.at(0).map { it.points } != motion.at(motion.periodMs / 2L).map { it.points } || motion.turns)
        }
    }
}

class StrongImportTest {
    private val seeds = app.gymtracker.data.seedExercises
    private fun read(csv: String, history: List<Workout> = emptyList()) = readStrong(csv, seeds, app.gymtracker.data.englishNames, history, MADRID)
    private val head = "Date,Timezone,Workout,Workout Duration (s),Group,Exercise,Set,Weight (kg),Reps,RPE,Distance (m),Duration (s),Rest Timer (s),Workout Notes,Exercise Notes\n"
    private val file = head + listOf(
        "2025-01-10 18:00:00,Europe/Zurich (+01:00),\"Pecho, Hombro\",3600,,Bench Press (Dumbbell),W,10,12,,,,60,,",
        "2025-01-10 18:00:00,Europe/Zurich (+01:00),\"Pecho, Hombro\",3600,,Bench Press (Dumbbell),1,20,10,9.5,,,120,,",
        "2025-01-10 18:00:00,Europe/Zurich (+01:00),\"Pecho, Hombro\",3600,,Push Up,F,-0,15,,,,,,",
        "2025-01-10 18:00:00,Europe/Zurich (+01:00),\"Pecho, Hombro\",3600,,Colgarse,1,0,45,,,,120,,",
        "2025-07-10 18:00:00,Europe/Madrid (+02:00) [device],Espalda,1800,,Lat Pulldown (Machine),1,50,10,,,,120,,\"Asiento 5\n\n---\n\nSubir a \"\"55\"\"\"",
        "2025-07-10 18:00:00,Europe/Madrid (+02:00) [device],Espalda,1800,,Algo mío,1,5,10,,,,,,",
    ).joinToString("\n")

    @Test fun `reads sessions with their time, sets and notes`() {
        val (workouts, created, notes) = read(file)
        assertEquals(listOf("Pecho, Hombro", "Espalda"), workouts.map { it.name })
        assertEquals("2025-01-10T17:00:00Z", java.time.Instant.ofEpochMilli(workouts[0].startedAt).toString())
        assertEquals("2025-07-10T16:00:00Z", java.time.Instant.ofEpochMilli(workouts[1].startedAt).toString())
        assertEquals(3_600_000L, workouts[0].endedAt!! - workouts[0].startedAt)
        val (bench, push, hang) = workouts[0].exercises
        assertEquals(listOf(SetType.WARMUP to 10.0, SetType.NORMAL to 20.0), bench.sets.map { it.type to it.weight!! })
        assertEquals(9.5, bench.sets[1].rpe!!, 0.0)
        assertEquals(SetType.FAILURE to 15, push.sets.single().let { it.type to it.reps })
        assertNull(push.sets.single().weight)
        assertEquals(45, hang.sets.single().seconds)
        assertEquals("Dead Hang", app.gymtracker.data.englishNames[hang.exerciseId])
        assertEquals(listOf("Algo mío"), created.map { it.name })
        val pulldown = workouts[1].exercises[0].exerciseId
        assertEquals("Lat Pulldown (Machine)", app.gymtracker.data.englishNames[pulldown])
        assertEquals("Asiento 5\nSubir a \"55\"", notes[pulldown])
    }

    @Test fun `importing twice adds nothing and other files are refused`() {
        val first = read(file)
        val again = read(file, first.workouts)
        assertEquals(0 to 2, again.workouts.size to again.alreadyHere)
        assertTrue(again.newExercises.isEmpty())
        assertThrows(IllegalArgumentException::class.java) { read("a,b\n1,2") }
    }

    @Test fun `no two of Strong's exercises end up as one`() {
        val names = listOf("Iso-Lateral Row (Machine)", "Seated Row (Cable)", "Row (Machine)", "Lat Pulldown (Machine)", "Lat Pulldown (Cable)", "Triceps Extension (Cable)", "Triceps Extension (Machine)", "Triceps Extension (Dumbbell)", "Triceps Pushdown (Machine)",
            "Triceps Pushdown (Cable - Straight Bar)", "Preacher Curl (Machine)", "Preacher Curl (Dumbbell)", "Preacher Curl (Barbell)", "Bicep Curl (Machine)", "Bicep Curl (Dumbbell)", "Chest Fly", "Chest Fly (Dumbbell)", "Crunch", "Crunches puteros", "Crunches Verticales")
        val done = read(head + names.joinToString("\n") { "2025-01-10 18:00:00,(+01:00),x,60,,$it,1,5,5,,,,,," })
        assertEquals(names.size, done.workouts.single().exercises.map { it.exerciseId }.toSet().size)
    }

    @Test fun `records in one pass match those worked out one by one`() {
        val history = (1..20).map { d -> session(d.toLong(), d, if (d % 3 == 0) press else squat, done(50.0 + (d * 7) % 11, 5 + d % 4), done(60.0, d % 6 + 1)) }
        val every = allRecordsBroken(history, all)
        for (w in history) assertEquals(recordsBroken(w, history, all).mapValues { it.value.toSet() }, every.getValue(w.id).mapValues { it.value.toSet() })
    }

    @Test fun `weights come in one a day and never over one already here`() {
        val here = listOf(Reading(1, Measure.WEIGHT, 70.0, at(2, 20)), Reading(2, Measure.WAIST, 80.0, at(1)))
        val (new, kept) = readWeights("Date,Weight (kg)\n2026-12-03,72.45\n2026-12-01,\"72,5\"\n2026-12-02,99\nnada,5\n", here, MADRID)
        assertEquals(listOf(LocalDate.of(2026, 12, 1) to 72.5, LocalDate.of(2026, 12, 3) to 72.45), new.map { dayOf(it.at, MADRID) to it.value })
        assertEquals(1, kept)
        assertEquals(45.36, readWeights("fecha;peso (lb)\n1/12/2026;100", emptyList(), MADRID).readings.single().value, 1e-9)
        assertThrows(IllegalArgumentException::class.java) { readWeights("a,b\n1,2", emptyList(), MADRID) }
    }

    @Test fun `the weigh-in reminder finds its next day and hour`() {
        val monday = LocalDateTime.of(2026, 12, 28, 7, 0)
        val every = WeighIn(enabled = true, minute = 8 * 60 + 30)
        assertNull(WeighIn().next(monday))
        assertEquals(monday.withHour(8).withMinute(30), every.next(monday))
        assertEquals(monday.plusDays(1).withHour(8).withMinute(30), every.next(monday.withHour(8).withMinute(30)))
        assertEquals(LocalDateTime.of(2027, 1, 1, 8, 30), every.copy(days = listOf(5)).next(monday))
        assertEquals(monday.plusDays(7).withHour(8).withMinute(30), every.copy(days = listOf(1)).next(monday.withHour(9)))
    }

    @Test fun `rematching touches only what came from Strong`() {
        val strong = session(1, 1, squat, done(50.0, 5), done(55.0, 5)).copy(source = FROM_STRONG)
        val own = session(2, 2, squat, done(60.0, 5))
        val moved = rematched(listOf(strong, own), squat.id, press.id)
        assertEquals(listOf(1L), moved.map { it.id })
        assertEquals(press.id, moved.single().exercises.single().exerciseId)
        assertEquals(strong.exercises.single().sets, moved.single().exercises.single().sets)
    }

    @Test fun `a template can take today's weights and nothing else`() {
        fun set(kg: Double?, reps: Int?, type: SetType = SetType.NORMAL) = SetEntry(newUid(), type, kg, reps)
        val template = Workout(7, Kind.TEMPLATE, "Pierna", folderId = 3, icon = "legs", exercises = listOf(
            ExerciseEntry(1, squat.id, sets = listOf(set(40.0, 10, SetType.WARMUP), set(100.0, 5), set(100.0, 5), set(100.0, 5))),
            ExerciseEntry(2, press.id, sets = listOf(set(20.0, 10))),
        ))
        val today = session(9, 5, squat, done(50.0, 8, SetType.WARMUP), done(105.0, 4), done(107.5, 3)).let { w ->
            w.copy(exercises = w.exercises + ExerciseEntry(3, plank.id, sets = listOf(SetEntry(4, seconds = 60, done = true))))
        }
        val weights = template.withWeightsOf(today)
        assertEquals(listOf(50.0, 105.0, 107.5, 100.0), weights.exercises[0].sets.map { it.weight })
        assertEquals(template.exercises[0].sets.map { it.reps to it.uid }, weights.exercises[0].sets.map { it.reps to it.uid })
        assertEquals(template.exercises[1], weights.exercises[1])
        assertEquals(2, weights.exercises.size)

        val all = template.replacedBy(today)
        assertEquals(listOf(squat.id, plank.id), all.exercises.map { it.exerciseId })
        assertEquals(listOf(7L, "Pierna", 3L, "legs", Kind.TEMPLATE), listOf(all.id, all.name, all.folderId, all.icon, all.kind))
        assertFalse(differs(all, today))
        assertTrue(all.exercises.all { e -> e.sets.none { it.done } })
    }

    @Test fun `the search forgives spelling`() {
        val all = app.gymtracker.data.seedExercises
        fun first(query: String, n: Int = 1) = search(query, all, { app.gymtracker.data.searchable(it) }).take(n).map { it.name }
        assertEquals(all.size, search("  ", all, { app.gymtracker.data.searchable(it) }).size)
        for (typed in listOf("crunch putero", "crunh putero", "cruch puterro", "crunchputero")) assertEquals(typed, listOf("Crunch putero"), first(typed))
        for (typed in listOf("sentadiya", "centadilla", "sentadlila", "setadilla")) assertTrue(typed, "Sentadilla" in first(typed).single())
        for (typed in listOf("jalon", "halon al pecho", "jalon pehco")) assertTrue(typed, "Jalón" in first(typed).single())
        for (typed in listOf("dominada", "dominasdas", "dominadsa")) assertTrue(typed, "ominada" in first(typed).single())
        assertTrue(first("biseps", 5).all { it.contains("curl", true) || it.contains("bíceps", true) })
        assertTrue("Extensión de tríceps sobre la cabeza (polea)" in first("triceps cuerda", 3))
        assertTrue("Extensión de tríceps sobre la cabeza (polea)" in first("trisep querda", 3))
        assertTrue("Curl predicador (barra)" in first("preacher curl", 3))
        assertEquals(emptyList<String>(), first("zzzzqqqq"))
    }

    @Test fun `spicing up swaps one or two exercises for others of the same muscle`() {
        val all = app.gymtracker.data.seedExercises
        val byId = all.associateBy { it.id }
        val template = Workout(7, Kind.TEMPLATE, "Todo", exercises = all.filter { it.id % 20 == 1L }.mapIndexed { i, e ->
            ExerciseEntry(i + 1L, e.id, sets = listOf(SetEntry(100L + i, weight = 40.0, reps = 8), SetEntry(200L + i, weight = 40.0, reps = 6)))
        })
        val counts = (1..200).map { seed ->
            val spiced = template.spicedUp(all, kotlin.random.Random(seed))
            assertEquals(template.exercises.size, spiced.exercises.map { it.exerciseId }.distinct().size)
            val changed = template.exercises.zip(spiced.exercises).filter { (a, b) -> a.exerciseId != b.exerciseId }
            for ((a, b) in changed) {
                assertEquals(byId.getValue(a.exerciseId).bodyPart, byId.getValue(b.exerciseId).bodyPart)
                assertEquals(byId.getValue(a.exerciseId).category.fields, byId.getValue(b.exerciseId).category.fields)
                assertEquals(listOf(8, 6), b.sets.map { it.reps })
                assertTrue(b.sets.all { it.weight == null })
            }
            changed.size
        }
        assertEquals(setOf(1, 2), counts.toSet())
        val alone = template.copy(exercises = template.exercises.take(1))
        assertEquals(alone, alone.spicedUp(listOf(byId.getValue(alone.exercises[0].exerciseId))))
    }

    @Test fun `a random routine covers what its day is for, big lifts first`() {
        val all = app.gymtracker.data.seedExercises
        val byId = all.associateBy { it.id }
        val days = mapOf(
            "Empuje" to setOf(BodyPart.CHEST, BodyPart.SHOULDERS, BodyPart.TRICEPS),
            "Pull" to setOf(BodyPart.BACK, BodyPart.SHOULDERS, BodyPart.BICEPS),
            "Pierna" to setOf(BodyPart.QUADS, BodyPart.HAMSTRINGS, BodyPart.CALVES),
            "Cuerpo entero A" to setOf(BodyPart.QUADS, BodyPart.CHEST, BodyPart.BACK, BodyPart.SHOULDERS, BodyPart.CORE),
            "Full body B" to setOf(BodyPart.SHOULDERS, BodyPart.BACK, BodyPart.QUADS),
            "Cardio" to setOf(BodyPart.CARDIO),
        )
        for ((name, parts) in days) {
            val template = Workout(3, Kind.TEMPLATE, name)
            assertTrue(app.gymtracker.data.canRandomize(template))
            val made = (1..100).map { app.gymtracker.data.randomized(template, all, kotlin.random.Random(it)) }
            assertTrue(name, made.map { w -> w.exercises.map { it.exerciseId } }.distinct().size > 10)
            for (w in made) {
                val ids = w.exercises.map { it.exerciseId }
                assertEquals(ids.distinct(), ids)
                assertTrue(name, ids.map { byId.getValue(it).bodyPart }.toSet().containsAll(parts))
                assertTrue(w.exercises.flatMap { it.sets }.all { (it.reps != null) != (it.seconds != null) && it.weight == null })
                val reps = w.exercises.map { it.sets[0].reps ?: 0 }
                assertTrue(reps.first() <= reps.last())
            }
        }
        assertFalse(app.gymtracker.data.canRandomize(Workout(4, Kind.TEMPLATE, "La mía")))
    }

    @Test fun `a new version is told from the installed one`() {
        assertTrue(isNewer("0.10.0", "0.9.1"))
        assertTrue(isNewer("1.0", "0.9.9-debug"))
        assertFalse(isNewer("0.2.0", "0.2.0-debug"))
        assertFalse(isNewer("0.1.9", "0.2"))
        val json = """{"tag_name":"v0.3.0","body":"Cambios\n","draft":false,"assets":[{"name":"notas.txt","size":1,"browser_download_url":"x"},{"name":"Gym-Tracker.apk","size":123,"browser_download_url":"https://example.com/a.apk"}]}"""
        assertEquals(Release("0.3.0", "Cambios", "https://example.com/a.apk", 123), readRelease(json))
        assertNull(readRelease("""{"tag_name":"v1","body":null,"assets":[]}"""))
    }

    @Test fun `a chart shows the range picked, and always a line`() {
        val day = 86_400L
        val points = listOf(0L, 300, 360, 380, 390, 396, 400).map { Point(it * day, it.toDouble()) }
        assertEquals(points, points.within(ChartRange.ALL))
        assertEquals(listOf(396L, 400), points.within(ChartRange.WEEK).map { it.time / day })
        assertEquals(listOf(380L, 390, 396, 400), points.within(ChartRange.MONTH).map { it.time / day })
        assertEquals(points.drop(1), points.within(ChartRange.YEAR))
        assertEquals(points.take(2), points.take(2).within(ChartRange.WEEK))
        assertEquals(emptyList<Point>(), emptyList<Point>().within(ChartRange.WEEK))
    }

    @Test
    fun `putting a version off silences that one for a while, not the next`() {
        val putOff = PutOff("0.2.1", until = 1000)
        assertTrue(isPutOff("0.2.1", putOff, now = 999))
        assertFalse(isPutOff("0.2.1", putOff, now = 1000))
        assertFalse(isPutOff("0.2.2", putOff, now = 999))
        assertFalse(isPutOff("0.2.1", PutOff("", 0), now = 999))
    }
}
