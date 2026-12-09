package app.liftbook.data

import app.liftbook.data.db.BodyWeightEntity
import app.liftbook.data.db.SessionEntity
import app.liftbook.data.db.StatExercise
import app.liftbook.data.db.StatSet
import app.liftbook.data.model.BodyWeightSource
import app.liftbook.data.model.Equipment
import app.liftbook.data.model.Muscle
import app.liftbook.data.model.MuscleGroup
import app.liftbook.data.model.SessionSource
import app.liftbook.data.model.SetType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

class StatsTest {
    private val zone = ZoneOffset.UTC
    private val today = LocalDate.of(2026, 12, 10) // Thursday, week of Dec 7
    private val squat = StatExercise(1, "Barbell Squat", listOf(Muscle.Quads), Equipment.Barbell)
    private val bench = StatExercise(2, "Bench Press", listOf(Muscle.Chest), Equipment.Barbell)
    private val exercises = mapOf(1L to squat, 2L to bench)

    private fun set(workout: Long, date: LocalDate, exercise: Long, kg: Int, reps: Int, minute: Int = 0, feel: Int? = null, type: SetType = SetType.Working) =
        StatSet(workout, date, feel, exercise, kg * 1000, reps, type, date.atTime(18, minute).toInstant(zone))

    private fun stats(sets: List<StatSet>, range: StatsRange = StatsRange.Weeks4, sessions: List<SessionEntity> = emptyList(), weights: List<BodyWeightEntity> = emptyList()) =
        computeStats(StatsInput(today, range, zone, sets, sessions, exercises, listOf(1L, 2L), weights))

    @Test fun visitsStreakAndAverageSkipWeeksBeforeTheFirstWorkout() {
        val s = stats(listOf(
            set(1, LocalDate.of(2026, 11, 30), 1, 100, 8),
            set(2, LocalDate.of(2026, 12, 2), 1, 100, 8),
            set(3, LocalDate.of(2026, 12, 7), 1, 100, 8, feel = 7),
        ))
        assertEquals(listOf(0, 0, 2, 1), s.workoutsPerWeek)
        assertEquals(2, s.streakWeeks)
        assertEquals(1.5f, s.averagePerWeek)
        assertEquals(7f, s.averageFeel)
        // Dec 7 is the first cell of the last column.
        assertEquals(7, s.grid[21])
        assertEquals(0, s.grid[14])
    }

    @Test fun warmUpsDontCountTowardVolume() {
        val d = LocalDate.of(2026, 12, 7)
        val s = stats(listOf(set(1, d, 1, 60, 5, type = SetType.WarmUp), set(1, d, 1, 100, 8), set(1, d, 2, 80, 10)))
        val week = s.setsPerWeek.last()
        assertEquals(1, week[MuscleGroup.Legs.ordinal])
        assertEquals(1, week[MuscleGroup.Chest.ordinal])
        assertEquals(100_000L * 8 + 80_000L * 10, s.tonnagePerWeek.last())
    }

    @Test fun recordsSkipTheFirstSessionAndPreferWeight() {
        val sets = listOf(
            set(1, LocalDate.of(2026, 11, 30), 1, 100, 8),
            set(2, LocalDate.of(2026, 12, 2), 1, 100, 10),
            set(3, LocalDate.of(2026, 12, 7), 1, 102, 6),
        )
        val r = records(sets, exercises)
        assertEquals(listOf(RecordKind.Weight, RecordKind.E1rm), r.map { it.kind })
        assertEquals(102_000, r.first().weightGrams)
    }

    @Test fun bulkLoggedSessionHasNoDuration() {
        val d = LocalDate.of(2026, 12, 7)
        val start = d.atTime(18, 0).toInstant(zone)
        val auto = SessionEntity(1, 1, start, start.plusSeconds(120), SessionSource.Auto, SessionSource.Auto)
        assertNull(stats(listOf(set(1, d, 1, 100, 8, 0), set(1, d, 1, 100, 8, 1)), sessions = listOf(auto)).averageMinutes)
        val button = auto.copy(endedAt = start.plusSeconds(3600), startSource = SessionSource.Button)
        assertEquals(60, stats(listOf(set(1, d, 1, 100, 8)), sessions = listOf(button)).averageMinutes)
    }

    @Test fun bodyWeightAveragesTheLastSevenDays() {
        val w = listOf(
            BodyWeightEntity(1, LocalDate.of(2026, 12, 1), 80_000, BodyWeightSource.Manual),
            BodyWeightEntity(2, LocalDate.of(2026, 12, 7), 82_000, BodyWeightSource.Manual),
            BodyWeightEntity(3, LocalDate.of(2026, 12, 9), 84_000, BodyWeightSource.Manual),
        )
        assertEquals(listOf(80_000, 81_000, 83_000), stats(emptyList(), weights = w).bodyWeight.map { it.averageGrams })
    }
}
