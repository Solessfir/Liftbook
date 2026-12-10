package app.liftbook.data

import androidx.room3.withWriteTransaction
import app.liftbook.data.db.DaySummary
import app.liftbook.data.db.DoneWorkout
import app.liftbook.data.db.ExerciseDay
import app.liftbook.data.db.LibraryRow
import app.liftbook.data.db.LiftbookDatabase
import app.liftbook.data.db.ProgramDayEntity
import app.liftbook.data.db.ProgramEntity
import app.liftbook.data.db.ProgramExerciseEntity
import app.liftbook.data.seed.Seeder
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.onStart

data class ProgramSummary(val id: Long, val name: String, val active: Boolean, val days: List<DaySummary>)

/** What a delete removed, so undo can put it back with the same ids and history links. */
class ProgramSnapshot internal constructor(
    internal val program: ProgramEntity?,
    internal val days: List<ProgramDayEntity>,
    internal val rows: List<ProgramExerciseEntity>,
    internal val workouts: List<DoneWorkout>,
)

class ProgramRepository(
    private val db: LiftbookDatabase,
    private val seeder: Seeder,
) {
    private val dao get() = db.programDao()

    fun library(): Flow<List<LibraryRow>> =
        db.exerciseDao().library().onStart { seeder.ensureSeeded() }

    fun exerciseDays(): Flow<List<ExerciseDay>> = db.exerciseDao().exerciseDays()

    fun programs(): Flow<List<ProgramSummary>> =
        combine(dao.programs(), dao.daySummaries()) { programs, days ->
            val byProgram = days.groupBy { it.programId }
            programs.map { ProgramSummary(it.id, it.name, it.isActive, byProgram[it.id].orEmpty()) }
        }.onStart { seeder.ensureSeeded() }

    suspend fun activate(id: Long) = dao.activate(id)

    /** A new active program: a copy of [copyFrom]'s days, or one empty day named [firstDay]. */
    suspend fun create(name: String, copyFrom: Long?, firstDay: String): Long = db.withWriteTransaction {
        val id = dao.insertProgram(ProgramEntity(name = name, isActive = false))
        val source = copyFrom?.let { dao.days(it) }.orEmpty()
        if (source.isEmpty()) {
            dao.insertDay(ProgramDayEntity(programId = id, position = 0, name = firstDay))
        } else {
            val rows = dao.rowsOf(source.map { it.id }).groupBy { it.dayId }
            for (day in source) {
                val dayId = dao.insertDay(ProgramDayEntity(programId = id, position = day.position, name = day.name))
                dao.insertExercises(rows[day.id].orEmpty().map { it.copy(id = 0, dayId = dayId) })
            }
        }
        dao.activate(id)
        id
    }

    suspend fun rename(id: Long, name: String) = dao.renameProgram(id, name)

    suspend fun renameDay(id: Long, name: String) = dao.renameDay(id, name)

    /** Appends an empty day, or returns the empty one already there; [name] gets the day's letter (0 for A). */
    suspend fun addDay(programId: Long, name: (Int) -> String): Long = db.withWriteTransaction {
        dao.emptyDays(programId).firstOrNull()?.let { return@withWriteTransaction it }
        val position = dao.nextDayPosition(programId)
        dao.insertDay(ProgramDayEntity(programId = programId, position = position, name = name(dao.days(programId).size)))
    }

    /** Past workouts keep their exercises; they only lose the link to the day. */
    suspend fun delete(id: Long): ProgramSnapshot = db.withWriteTransaction {
        val days = dao.days(id)
        val snapshot = snapshot(dao.program(id), days)
        dao.deleteProgram(id)
        snapshot
    }

    suspend fun deleteDay(id: Long): ProgramSnapshot = db.withWriteTransaction {
        val snapshot = snapshot(null, listOfNotNull(dao.day(id)))
        dao.deleteDay(id)
        snapshot
    }

    private suspend fun snapshot(program: ProgramEntity?, days: List<ProgramDayEntity>): ProgramSnapshot {
        val ids = days.map { it.id }
        return ProgramSnapshot(program, days, dao.rowsOf(ids), dao.workoutsOf(ids))
    }

    suspend fun restore(snapshot: ProgramSnapshot) = db.withWriteTransaction {
        snapshot.program?.let { dao.insertProgram(it) }
        dao.insertDays(snapshot.days)
        dao.insertExercises(snapshot.rows)
        for ((dayId, workouts) in snapshot.workouts.groupBy { it.dayId }) {
            if (dayId != null) dao.relinkWorkouts(workouts.map { it.id }, dayId)
        }
    }
}
