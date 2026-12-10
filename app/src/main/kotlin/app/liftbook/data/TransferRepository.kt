package app.liftbook.data

import androidx.room3.withWriteTransaction
import app.liftbook.data.db.ExerciseEntity
import app.liftbook.data.db.ExerciseTagEntity
import app.liftbook.data.db.FocusNoteEntity
import app.liftbook.data.db.FocusRow
import app.liftbook.data.db.LiftbookDatabase
import app.liftbook.data.db.ProgramDayEntity
import app.liftbook.data.db.ProgramExerciseEntity
import app.liftbook.data.db.SetLogEntity
import app.liftbook.data.db.TagEntity
import app.liftbook.data.db.WorkoutEntity
import app.liftbook.data.db.WorkoutExerciseEntity
import app.liftbook.data.markdown.DiffRow
import app.liftbook.data.markdown.LiftbookMarkdown
import app.liftbook.data.markdown.MdDay
import app.liftbook.data.markdown.MdDoc
import app.liftbook.data.markdown.MdExercise
import app.liftbook.data.markdown.MdSet
import app.liftbook.data.markdown.MdWorkout
import app.liftbook.data.markdown.ProgramChange
import app.liftbook.data.markdown.ReportExercise
import app.liftbook.data.markdown.ReportInput
import app.liftbook.data.markdown.ReportWeeks
import app.liftbook.data.markdown.ReportWorkout
import app.liftbook.data.markdown.aiReport
import app.liftbook.data.markdown.inDay
import app.liftbook.data.markdown.normalizeName
import app.liftbook.data.markdown.programDiff
import app.liftbook.data.markdown.suggestName
import app.liftbook.data.model.Equipment
import app.liftbook.data.model.SetType
import app.liftbook.data.model.TagKind
import app.liftbook.data.seed.Seeder
import java.time.DayOfWeek
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.temporal.IsoFields
import java.time.temporal.TemporalAdjusters
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first

/** What an import would change, shown before anything is written. */
data class ImportPreview(
    val programName: String?,
    val changes: List<ProgramChange>,
    /** New exercises the import would create, with the closest library name if there is one. */
    val newExercises: List<Pair<String, String?>>,
    val workoutsAdded: List<LocalDate>,
    /** Dates that already have a workout; those workouts are kept as they are. */
    val workoutsSkipped: List<LocalDate>,
    val focus: List<FocusPreview>,
    val advice: String,
    val warnings: List<String>,
    /** Blocking problems: nothing can be applied while any is present. */
    val errors: List<String>,
    internal val plan: ImportPlan,
) {
    val isEmpty get() = changes.isEmpty() && workoutsAdded.isEmpty() && focus.none { it.known } && programName == null
}

data class FocusPreview(val exercise: String, val text: String, val known: Boolean)

class ImportPlan internal constructor(val program: MdDoc.Program?, val weeks: List<MdWorkout>, val focus: List<MdDoc.Focus>)

/** Undo for an applied import. */
fun interface ImportUndo {
    suspend fun undo()
}

private const val FocusWeeks = 4L

class TransferRepository(
    private val db: LiftbookDatabase,
    private val seeder: Seeder,
    private val zone: () -> ZoneId = ZoneId::systemDefault,
) {
    private val dao get() = db.transferDao()

    fun activeFocus(now: Instant): Flow<List<FocusRow>> = dao.activeFocus(now)

    suspend fun dismissFocus(id: Long) = dao.dismissFocus(id)

    suspend fun restoreFocus(id: Long) = dao.restoreFocus(id)

    // ---- Export ----

    suspend fun programDoc(): MdDoc.Program {
        seeder.ensureSeeded()
        val program = dao.activeProgram()
        val days = program?.let { dao.days(it.id) }.orEmpty()
        val exercises = dao.exercises().associateBy { it.id }
        val tags = dao.exerciseTags().groupBy { it.exerciseId }
        val mdDays = days.map { day -> MdDay(day.name, db.programDao().dayRows(day.id).map { row ->
            val e = exercises.getValue(row.exerciseId)
            MdExercise(
                name = e.name,
                muscles = e.primaryMuscles,
                sets = row.setTypes.size,
                repMin = row.repMin,
                repMax = row.repMax,
                incrementGrams = e.incrementGrams,
                howTo = e.howToUrl,
                tags = tags[e.id].orEmpty().map { it.name },
                setTypes = row.setTypes.takeUnless { t -> t.all { it == SetType.Working } },
                note = row.note,
            )
        }) }
        return MdDoc.Program(program?.name ?: "Program", mdDays.ifEmpty { listOf(MdDay("Workout", emptyList())) })
    }

    /** Week files, oldest first; [from] limits them to weeks on or after that date. */
    suspend fun weekDocs(from: LocalDate? = null): List<MdDoc.Week> {
        val workouts = (if (from == null) dao.allWorkouts() else dao.workoutsBetween(weekStart(from), LocalDate.MAX))
        val exercises = dao.exercises().associateBy { it.id }
        return workouts.groupBy { weekId(it.date) }.map { (week, list) ->
            MdDoc.Week(week, list.mapNotNull { mdWorkout(it, exercises) })
        }.filter { it.workouts.isNotEmpty() }
    }

    suspend fun weekDoc(date: LocalDate): MdDoc.Week? =
        weekDocs(date).firstOrNull { it.week == weekId(date) }

    /** Full history as one text: every week file, separated by blank lines. */
    suspend fun historyText(): String = weekDocs().joinToString("\n") { LiftbookMarkdown.write(it) }

    private suspend fun mdWorkout(w: WorkoutEntity, exercises: Map<Long, ExerciseEntity>): MdWorkout? {
        val rows = db.workoutDao().workoutRows(w.id)
        val logs = db.workoutDao().workoutLogs(w.id).groupBy { it.workoutExerciseId }
        if (logs.isEmpty() && w.feel == null) return null
        return MdWorkout(
            w.date,
            w.feel,
            rows.map { row ->
                val e = exercises.getValue(row.exerciseId)
                MdExercise(
                    name = e.name,
                    muscles = e.primaryMuscles,
                    sets = row.setTypes.size,
                    repMin = row.repMin,
                    repMax = row.repMax,
                    logged = logs[row.id].orEmpty().sortedBy { it.position }.map { MdSet(it.weightGrams, it.reps, it.type) },
                )
            },
        )
    }

    suspend fun aiReportText(today: LocalDate): String {
        val program = programDoc()
        val exercises = dao.exercises()
        val byId = exercises.associateBy { it.id }
        val from = today.minusWeeks(ReportWeeks)
        val workouts = dao.workoutsBetween(from, today).mapNotNull { w ->
            val md = mdWorkout(w, byId) ?: return@mapNotNull null
            ReportWorkout(md.date, md.feel, md.exercises.map { ReportExercise(it.name, it.muscles, it.logged) })
        }
        val tags = dao.exerciseTags()
        val unavailable = tags.filter { it.kind == TagKind.Unavailable }.map { it.exerciseId }.toSet()
        return aiReport(
            ReportInput(
                today = today,
                program = program,
                workouts = workouts,
                liked = exercises.filter { it.rating > 0 }.map { it.name }.sorted(),
                avoid = exercises.filter { it.rating < 0 || it.id in unavailable }.map { it.name }.sorted(),
                customTags = tags.filter { it.kind == TagKind.Custom }.groupBy({ byId.getValue(it.exerciseId).name }, { it.name }),
                focus = focusLines(reportFocus(today)),
            )
        )
    }

    private suspend fun reportFocus(today: LocalDate): Focus {
        val stats = db.statsDao()
        return focus(
            today,
            stats.sets().first(),
            stats.exercises().first().associateBy { it.id },
            stats.programSets().first().map { it.working() },
        )
    }

    // ---- Import ----

    /** Parses [text] and works out what it would change. Throws on a parse error, with its line number. */
    suspend fun preview(text: String): ImportPreview {
        seeder.ensureSeeded()
        val parsed = LiftbookMarkdown.parse(text)
        val programs = parsed.docs.filterIsInstance<MdDoc.Program>()
        val weeks = parsed.docs.filterIsInstance<MdDoc.Week>().flatMap { it.workouts }
        val focus = parsed.docs.filterIsInstance<MdDoc.Focus>()
        val warnings = ArrayList<String>()
        val errors = ArrayList<String>()
        val library = dao.exercises()
        val resolver = Resolver(library)
        val tags = dao.exerciseTags()
        val unavailable = tags.filter { it.kind == TagKind.Unavailable }.map { it.exerciseId }.toSet()

        if (programs.size > 1) warnings += "Only the first program block is used."
        val program = programs.firstOrNull()

        val newExercises = LinkedHashMap<String, String?>()
        fun checkNew(e: MdExercise) {
            if (resolver.find(e.name) != null) return
            if (e.muscles.isEmpty()) errors += "Line ${e.line}: new exercise \"${e.name}\" needs its muscles, like \"${e.name} | Chest | 3 × 8\"."
            newExercises.putIfAbsent(e.name, suggestName(e.name, library.map { it.name }))
        }

        var changes = emptyList<ProgramChange>()
        var rename: String? = null
        if (program != null) {
            program.days.flatMap { it.exercises }.forEach { e ->
                checkNew(e)
                val known = resolver.find(e.name)
                if (known != null && (known.rating < 0 || known.id in unavailable)) {
                    warnings += "Line ${e.line}: ${known.name} is marked as disliked or not in your gym."
                }
            }
            val current = programDoc().days
            val multiple = maxOf(current.size, program.days.size) > 1
            // Days are matched by position: the first imported day replaces the first day, and so on.
            changes = (0 until maxOf(current.size, program.days.size)).flatMap { i ->
                val old = current.getOrNull(i)?.exercises.orEmpty()
                val new = program.days.getOrNull(i)?.exercises.orEmpty()
                val label = (program.days.getOrNull(i) ?: current[i]).name
                programDiff(old.map { it.diffRow(resolver) }, keptNotes(new, old, resolver).map { it.diffRow(resolver) })
                    .map { if (multiple) it.inDay(label) else it }
            }
            val currentName = dao.activeProgram()?.name
            if (program.name != currentName) rename = program.name
        }

        val added = ArrayList<LocalDate>()
        val skipped = ArrayList<LocalDate>()
        for (w in weeks) {
            if (dao.countOn(w.date) > 0 || w.date in added) skipped += w.date else added += w.date
            w.exercises.forEach(::checkNew)
        }

        val focusItems = focus.flatMap { it.items }.map { n ->
            val known = resolver.find(n.exercise) != null
            if (!known) warnings += "Line ${n.line}: no exercise named \"${n.exercise}\"; that note is skipped."
            FocusPreview(n.exercise, n.text, known)
        }

        return ImportPreview(
            programName = rename,
            changes = changes,
            newExercises = newExercises.toList(),
            workoutsAdded = added,
            workoutsSkipped = skipped.distinct(),
            focus = focusItems,
            advice = parsed.prose,
            warnings = warnings,
            errors = errors,
            plan = ImportPlan(program, weeks.filter { it.date in added }.distinctBy { it.date }, focus),
        )
    }

    suspend fun apply(preview: ImportPreview, now: Instant): ImportUndo = db.withWriteTransaction {
        require(preview.errors.isEmpty())
        val resolver = Resolver(dao.exercises())
        val undo = ArrayList<suspend () -> Unit>()

        preview.plan.program?.let { program ->
            val active = dao.activeProgram() ?: return@let
            val days = dao.days(active.id)
            val current = programDoc().days
            val oldName = active.name
            dao.renameProgram(active.id, program.name)
            undo += { dao.renameProgram(active.id, oldName) }
            program.days.forEachIndexed { i, newDay ->
                val existing = days.getOrNull(i)
                val dayId = existing?.id ?: db.programDao().insertDay(ProgramDayEntity(programId = active.id, position = i, name = newDay.name))
                val oldRows = existing?.let { db.programDao().dayRows(it.id) }.orEmpty()
                val rows = keptNotes(newDay.exercises, current.getOrNull(i)?.exercises.orEmpty(), resolver).mapIndexed { n, e ->
                    val ex = resolver.findOrCreate(e)
                    val increment = e.incrementGrams ?: ex.incrementGrams
                    val howTo = e.howTo ?: ex.howToUrl
                    if (increment != ex.incrementGrams || howTo != ex.howToUrl) {
                        dao.updateExercise(ex.id, increment, howTo)
                        undo += { dao.updateExercise(ex.id, ex.incrementGrams, ex.howToUrl) }
                    }
                    addTags(ex.id, e.tags, undo)
                    ProgramExerciseEntity(
                        dayId = dayId,
                        exerciseId = ex.id,
                        position = n,
                        repMin = e.repMin,
                        repMax = e.repMax,
                        setTypes = e.setTypes ?: List(e.sets) { SetType.Working },
                        note = e.note?.ifBlank { null },
                    )
                }
                db.programDao().clearDay(dayId)
                db.programDao().insertExercises(rows)
                if (existing != null) {
                    dao.renameDay(dayId, newDay.name)
                    undo += {
                        db.programDao().clearDay(dayId)
                        db.programDao().insertExercises(oldRows)
                        dao.renameDay(dayId, existing.name)
                    }
                } else {
                    undo += { dao.deleteDay(dayId) }
                }
            }
            // Days the import no longer has. Past workouts keep their logs; only their day link clears.
            for (day in days.drop(program.days.size)) {
                val oldRows = db.programDao().dayRows(day.id)
                dao.deleteDay(day.id)
                undo += {
                    val id = db.programDao().insertDay(day.copy(id = 0))
                    db.programDao().insertExercises(oldRows.map { it.copy(id = 0, dayId = id) })
                }
            }
        }

        val dayId = db.programDao().activeDayId()
        for (w in preview.plan.weeks) {
            if (dao.countOn(w.date) > 0) continue
            val workoutId = db.workoutDao().insertWorkout(WorkoutEntity(date = w.date, dayId = dayId, position = 0, feel = w.feel))
            // Markdown has no set times: spread them a minute apart from noon so their order survives.
            var at = w.date.atTime(LocalTime.NOON).atZone(zone()).toInstant()
            w.exercises.forEachIndexed { i, e ->
                val ex = resolver.findOrCreate(e)
                val weId = db.workoutDao().insertExercise(
                    WorkoutExerciseEntity(
                        workoutId = workoutId,
                        exerciseId = ex.id,
                        position = i,
                        repMin = e.repMin,
                        repMax = e.repMax,
                        setTypes = e.logged.map { it.type }.ifEmpty { List(e.sets) { SetType.Working } },
                    )
                )
                db.workoutDao().insertSets(
                    e.logged.mapIndexed { j, s ->
                        at += Duration.ofMinutes(1)
                        SetLogEntity(
                            workoutExerciseId = weId,
                            exerciseId = ex.id,
                            position = j,
                            weightGrams = s.weightGrams,
                            reps = s.reps,
                            type = s.type,
                            completedAt = at,
                        )
                    }
                )
            }
            undo += { db.workoutDao().deleteWorkout(workoutId) }
        }

        val notes = preview.plan.focus.flatMap { it.items }.mapNotNull { n ->
            val ex = resolver.find(n.exercise) ?: return@mapNotNull null
            FocusNoteEntity(exerciseId = ex.id, text = n.text, createdAt = now, expiresAt = now + Duration.ofDays(FocusWeeks * 7))
        }
        if (notes.isNotEmpty()) {
            val ids = dao.insertFocus(notes)
            undo += { dao.deleteFocus(ids) }
        }

        ImportUndo { db.withWriteTransaction { undo.asReversed().forEach { it() } } }
    }

    private suspend fun addTags(exerciseId: Long, names: List<String>, undo: MutableList<suspend () -> Unit>) {
        if (names.isEmpty()) return
        val tags = dao.tags()
        for (name in names) {
            val unavailable = normalizeName(name) in UnavailableNames
            val tag = tags.firstOrNull { if (unavailable) it.kind == TagKind.Unavailable else it.name.equals(name, ignoreCase = true) }
            val tagId = tag?.id ?: dao.insertTag(TagEntity(name = name, kind = if (unavailable) TagKind.Unavailable else TagKind.Custom))
            if (dao.insertExerciseTag(ExerciseTagEntity(exerciseId, tagId)) != -1L) {
                undo += { dao.deleteExerciseTag(exerciseId, tagId) }
            }
        }
    }

    /**
     * An AI rewriting the program often drops notes it didn't mean to delete, so a missing note
     * keeps the current one; "- note:" with nothing after it clears it.
     */
    private fun keptNotes(proposed: List<MdExercise>, current: List<MdExercise>, resolver: Resolver): List<MdExercise> {
        val notes = current.filter { it.note != null }.associate { resolver.find(it.name)?.id to it.note }
        return proposed.map { e -> if (e.note == null) e.copy(note = notes[resolver.find(e.name)?.id]) else e }
    }

    private fun MdExercise.diffRow(resolver: Resolver): DiffRow {
        val known = resolver.find(name)
        val types = setTypes?.joinToString("") { it.code.toString() }.orEmpty()
        val detail = listOfNotNull(types.ifEmpty { null }, note?.takeIf { it.isNotBlank() }).joinToString(", ")
        return DiffRow(known?.id?.toString() ?: "new:${normalizeName(name)}", known?.name ?: name, LiftbookMarkdown.scheme(sets, repMin, repMax), detail)
    }

    /** Matches names and aliases case-insensitively; creates custom exercises on demand. */
    private inner class Resolver(library: List<ExerciseEntity>) {
        private val byKey = HashMap<String, ExerciseEntity>().apply {
            for (e in library) {
                put(normalizeName(e.name), e)
                for (a in e.aliases) putIfAbsent(normalizeName(a), e)
            }
        }

        fun find(name: String): ExerciseEntity? {
            val key = normalizeName(name)
            // "Face Pulls" and "Face Pull" are the same exercise.
            return byKey[key] ?: byKey[key.removeSuffix("s")] ?: byKey[key + "s"]
        }

        suspend fun findOrCreate(e: MdExercise): ExerciseEntity = find(e.name) ?: run {
            val created = ExerciseEntity(
                name = e.name.trim(),
                primaryMuscles = e.muscles,
                equipment = guessEquipment(e.name),
                incrementGrams = e.incrementGrams ?: 1000,
                howToUrl = e.howTo,
                isCustom = true,
            )
            created.copy(id = dao.insertExercise(created)).also { byKey[normalizeName(it.name)] = it }
        }
    }

    companion object {
        private val UnavailableNames = setOf("notinmygym", "unavailable", "notavailable")

        fun weekId(date: LocalDate): String =
            "%d-W%02d".format(date.get(IsoFields.WEEK_BASED_YEAR), date.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR))

        fun weekStart(date: LocalDate): LocalDate = date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

        fun guessEquipment(name: String): Equipment {
            val n = name.lowercase()
            return when {
                "ez" in n -> Equipment.EzBar
                "barbell" in n -> Equipment.Barbell
                "dumbbell" in n -> Equipment.Dumbbell
                "kettlebell" in n -> Equipment.Kettlebell
                "cable" in n -> Equipment.Cable
                "machine" in n || "press" in n && "leg" in n -> Equipment.Machine
                "push-up" in n || "pull-up" in n || "chin-up" in n || "dip" in n || "plank" in n -> Equipment.Bodyweight
                else -> Equipment.Machine
            }
        }
    }
}
