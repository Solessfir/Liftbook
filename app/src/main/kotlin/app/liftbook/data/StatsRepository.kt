package app.liftbook.data

import androidx.room3.withWriteTransaction
import app.liftbook.data.db.BodyWeightEntity
import app.liftbook.data.db.ExerciseEntity
import app.liftbook.data.db.ExerciseTagEntity
import app.liftbook.data.db.LiftbookDatabase
import app.liftbook.data.db.ProgramSetsRow
import app.liftbook.data.db.SessionEntity
import app.liftbook.data.db.StatExercise
import app.liftbook.data.db.StatSet
import app.liftbook.data.db.TagEntity
import app.liftbook.data.db.TagState
import app.liftbook.data.model.BodyWeightSource
import app.liftbook.data.model.TagKind
import app.liftbook.data.seed.Seeder
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart

class StatsRepository(
    private val db: LiftbookDatabase,
    private val seeder: Seeder,
    private val zone: () -> ZoneId = ZoneId::systemDefault,
) {
    private val dao get() = db.statsDao()

    private class Raw(
        val sets: List<StatSet>,
        val sessions: List<SessionEntity>,
        val exercises: Map<Long, StatExercise>,
        val program: List<Long>,
        val weights: List<BodyWeightEntity>,
        val programSets: List<PlanSets>,
    )

    fun stats(range: Flow<StatsRange>): Flow<Stats> {
        val raw = combine(
            dao.sets().onStart { seeder.ensureSeeded() },
            dao.endedSessions(),
            dao.exercises(),
            dao.programExerciseIds(),
            dao.bodyWeights(),
            dao.programSets(),
        ) { args ->
            @Suppress("UNCHECKED_CAST")
            Raw(
                args[0] as List<StatSet>,
                args[1] as List<SessionEntity>,
                (args[2] as List<StatExercise>).associateBy { it.id },
                args[3] as List<Long>,
                args[4] as List<BodyWeightEntity>,
                (args[5] as List<ProgramSetsRow>).map { it.working() },
            )
        }
        return combine(raw, range) { r, selected ->
            val z = zone()
            computeStats(StatsInput(LocalDate.now(z), selected, z, withBodyweight(r.sets, r.exercises, r.weights), r.sessions, r.exercises, r.program, r.weights, r.programSets))
        }.flowOn(Dispatchers.Default)
    }

    fun lastBodyWeight(): Flow<BodyWeightEntity?> = dao.bodyWeights().map { it.maxByOrNull { e -> e.date } }

    /** Saves today's manual entry, replacing an earlier one from the same day; returns the undo. */
    suspend fun saveBodyWeight(date: LocalDate, grams: Int): suspend () -> Unit {
        var replaced: BodyWeightEntity? = null
        var id = 0L
        db.withWriteTransaction {
            replaced = dao.manualWeightOn(date)?.also { dao.deleteBodyWeight(it.id) }
            id = dao.insertBodyWeight(BodyWeightEntity(date = date, grams = grams, source = BodyWeightSource.Manual))
        }
        return {
            db.withWriteTransaction {
                dao.deleteBodyWeight(id)
                replaced?.let { dao.insertBodyWeight(it) }
            }
        }
    }

    suspend fun deleteBodyWeight(entry: BodyWeightEntity): suspend () -> Unit {
        dao.deleteBodyWeight(entry.id)
        return { dao.insertBodyWeight(entry) }
    }

    fun exercise(id: Long): Flow<ExerciseEntity?> = dao.exercise(id)

    fun history(id: Long): Flow<ExerciseHistory> =
        combine(dao.setsOf(id), dao.exercises(), dao.bodyWeights()) { sets, exercises, weights ->
            exerciseHistory(withBodyweight(sets, exercises.associateBy { it.id }, weights))
        }.flowOn(Dispatchers.Default)

    fun tags(exerciseId: Long): Flow<List<TagState>> = dao.tagsFor(exerciseId)

    suspend fun setRating(exerciseId: Long, rating: Int) = dao.setRating(exerciseId, rating)

    suspend fun setTag(exerciseId: Long, tagId: Long, active: Boolean) {
        if (active) dao.link(ExerciseTagEntity(exerciseId, tagId)) else dao.unlink(exerciseId, tagId)
    }

    /** Adds a custom tag by name (reusing one that exists) and puts it on the exercise. */
    suspend fun addTag(exerciseId: Long, name: String) {
        val clean = name.trim().takeIf { it.isNotEmpty() } ?: return
        db.withWriteTransaction {
            val id = dao.tagId(clean) ?: dao.insertTag(TagEntity(name = clean, kind = TagKind.Custom))
            dao.link(ExerciseTagEntity(exerciseId, id))
        }
    }
}
