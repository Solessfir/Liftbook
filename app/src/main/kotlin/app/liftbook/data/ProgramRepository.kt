package app.liftbook.data

import app.liftbook.data.db.ExerciseDay
import app.liftbook.data.db.LibraryRow
import app.liftbook.data.db.LiftbookDatabase
import app.liftbook.data.seed.Seeder
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.onStart

class ProgramRepository(
    private val db: LiftbookDatabase,
    private val seeder: Seeder,
) {
    fun library(): Flow<List<LibraryRow>> =
        db.exerciseDao().library().onStart { seeder.ensureSeeded() }

    fun exerciseDays(): Flow<List<ExerciseDay>> = db.exerciseDao().exerciseDays()
}
