package app.liftbook.data.seed

import androidx.room3.withWriteTransaction
import app.liftbook.data.db.LiftbookDatabase
import app.liftbook.data.db.ProgramDayEntity
import app.liftbook.data.db.ProgramEntity
import app.liftbook.data.db.ProgramExerciseEntity
import app.liftbook.data.db.TagEntity
import app.liftbook.data.model.SetType
import app.liftbook.data.model.TagKind
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Fills an empty database with the exercise library and the starting program. */
class Seeder(private val db: LiftbookDatabase) {
    private val mutex = Mutex()

    @Volatile
    private var done = false

    suspend fun ensureSeeded() {
        if (done) return
        mutex.withLock {
            if (done) return
            db.withWriteTransaction {
                val exercises = db.exerciseDao()
                if (exercises.count() == 0) {
                    val ids = exercises.insertAll(seedExercises)
                    val idByName = seedExercises.zip(ids) { e, id -> e.name to id }.toMap()
                    db.tagDao().insert(TagEntity(name = "Not in my gym", kind = TagKind.Unavailable))

                    val programs = db.programDao()
                    val programId = programs.insertProgram(ProgramEntity(name = "Full Body", isActive = true))
                    val dayId = programs.insertDay(ProgramDayEntity(programId = programId, position = 0, name = "Full Body"))
                    programs.insertExercises(
                        seedProgram.mapIndexed { i, item ->
                            ProgramExerciseEntity(
                                dayId = dayId,
                                exerciseId = idByName.getValue(item.name),
                                position = i,
                                repMin = item.repMin,
                                repMax = item.repMax,
                                setTypes = List(item.sets) { SetType.Working },
                            )
                        }
                    )
                }
            }
            done = true
        }
    }
}
