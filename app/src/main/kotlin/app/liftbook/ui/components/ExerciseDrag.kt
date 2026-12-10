package app.liftbook.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.liftbook.data.model.Equipment
import app.liftbook.data.model.MuscleGroup
import app.liftbook.ui.theme.Dimens
import app.liftbook.ui.theme.LiftbookColors

@Immutable
data class DragItem(val exerciseId: Long, val name: String, val muscles: String, val group: MuscleGroup, val equipment: Equipment)

/**
 * An exercise carried from the Exercises tab to a workout. The press that started it outlives the
 * Exercises screen (the tab switches under the finger), so the root follows the pointer, not the row.
 */
@Stable
class ExerciseDrag {
    var item by mutableStateOf<DragItem?>(null)
        private set

    /** Pointer position in root coordinates; read it in layout or draw lambdas only. */
    var position by mutableStateOf(Offset.Zero)
        private set

    /** Set by the workout page under the finger; called on release. */
    var onDrop: ((DragItem) -> Unit)? = null

    private var lastPointer = Offset.Zero

    fun start(item: DragItem) {
        position = lastPointer
        this.item = item
    }

    internal fun track(pointer: Offset) {
        lastPointer = pointer
        if (item != null) position = pointer
    }

    internal fun release() {
        val dropped = item ?: return
        // While still carried: the target works out its slot from the carried item.
        onDrop?.invoke(dropped)
        item = null
    }
}

val LocalExerciseDrag = staticCompositionLocalOf { ExerciseDrag() }

/** On the root: follows the pointer for [drag] and keeps the press from reaching anything else while carrying. */
fun Modifier.carryExercises(drag: ExerciseDrag): Modifier = pointerInput(drag) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        drag.track(down.position)
        while (true) {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            val change = event.changes.firstOrNull { it.id == down.id } ?: break
            drag.track(change.position)
            val carrying = drag.item != null
            if (carrying) change.consume()
            if (!change.pressed) {
                if (carrying) drag.release()
                break
            }
        }
    }
}

/** The card under the finger while carrying. */
@Composable
fun CarriedExercise(drag: ExerciseDrag) {
    val item = drag.item ?: return
    var height by remember { mutableIntStateOf(0) }
    Row(
        Modifier
            .onSizeChanged { height = it.height }
            .graphicsLayer {
                // Centered on the finger, which is where the gap opens, so the card sits over it.
                translationY = drag.position.y - height / 2f
            }
            .padding(horizontal = Dimens.Gutter)
            .fillMaxWidth()
            .shadow(12.dp, RoundedCornerShape(Dimens.CardRadius))
            .clip(RoundedCornerShape(Dimens.CardRadius))
            .background(LiftbookColors.Surface3)
            .heightIn(min = 68.dp)
            .padding(horizontal = Dimens.Inset, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        EquipmentIcon(item.equipment)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(item.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Row(verticalAlignment = Alignment.CenterVertically) {
                MuscleDot(item.group)
                Spacer(Modifier.width(6.dp))
                Text(item.muscles, style = MaterialTheme.typography.bodyMedium, color = LiftbookColors.TextSecondary, maxLines = 1)
            }
        }
    }
}
