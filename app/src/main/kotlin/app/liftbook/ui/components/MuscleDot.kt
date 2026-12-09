package app.liftbook.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.liftbook.data.model.MuscleGroup
import app.liftbook.ui.theme.LiftbookColors

@Composable
fun MuscleDot(group: MuscleGroup, modifier: Modifier = Modifier) {
    val color = LiftbookColors.muscle(group)
    Canvas(modifier.size(8.dp)) { drawCircle(color) }
}
