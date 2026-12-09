package app.liftbook.data

import app.liftbook.data.model.SetType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PlanEditTest {
    private fun row(id: Long, exerciseId: Long) = PlanRow(id, exerciseId, 8, 12, List(3) { SetType.Working }, null)

    @Test
    fun moveReorders() {
        val rows = mutableListOf(row(1, 10), row(2, 20), row(3, 30))
        rows.apply(PlanEdit.Move(0, 2))
        assertEquals(listOf(20L, 30L, 10L), rows.map { it.exerciseId })
    }

    @Test
    fun swapMakesANewRow() {
        val rows = mutableListOf(row(1, 10), row(2, 20))
        rows.apply(PlanEdit.Swap(1, 99))
        assertEquals(0L, rows[1].id)
        assertEquals(99L, rows[1].exerciseId)
    }

    @Test
    fun addAppendsThreeWorkingSets() {
        val rows = mutableListOf(row(1, 10))
        rows.apply(PlanEdit.Add(42))
        assertEquals(42L, rows.last().exerciseId)
        assertEquals(3, rows.last().setTypes.size)
    }

    @Test
    fun mapsByExerciseAndOccurrence() {
        // The workout has an extra exercise the template lacks, and the template has 10 twice.
        val shown = listOf(10L, 55L, 20L, 10L)
        val template = listOf(10L, 20L, 10L)
        assertEquals(PlanEdit.Remove(2), PlanEdit.Remove(3).mappedTo(shown, template))
        assertEquals(PlanEdit.Remove(1), PlanEdit.Remove(2).mappedTo(shown, template))
        assertNull(PlanEdit.Remove(1).mappedTo(shown, template))
        assertEquals(PlanEdit.Move(1, 0), PlanEdit.Move(2, 0).mappedTo(shown, template))
    }
}
