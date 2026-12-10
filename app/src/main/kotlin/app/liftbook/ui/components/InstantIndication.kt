package app.liftbook.ui.components

import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.invalidateDraw
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Press feedback without the ripple's fade: a flat overlay that appears on press and disappears on
 * release. Draws inside the clickable's bounds, so the clip before the clickable gives it its shape.
 */
object InstantIndication : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): DelegatableNode = Node(interactionSource)
    override fun equals(other: Any?) = other === this
    override fun hashCode() = 0

    private class Node(private val source: InteractionSource) : Modifier.Node(), DrawModifierNode {
        private var pressed = false
        private var pressedAt = 0L
        private var hide: Job? = null

        override fun onAttach() {
            coroutineScope.launch {
                source.interactions.collect { interaction ->
                    when (interaction) {
                        is PressInteraction.Press -> {
                            hide?.cancel()
                            pressedAt = System.nanoTime()
                            show(true)
                        }
                        is PressInteraction.Release, is PressInteraction.Cancel -> {
                            // A quick tap would otherwise press and release within one frame and show nothing.
                            val left = MinVisibleMs - (System.nanoTime() - pressedAt) / 1_000_000
                            hide = coroutineScope.launch {
                                if (left > 0) delay(left)
                                show(false)
                            }
                        }
                    }
                }
            }
        }

        private fun show(value: Boolean) {
            if (pressed != value) {
                pressed = value
                invalidateDraw()
            }
        }

        override fun ContentDrawScope.draw() {
            drawContent()
            if (pressed) drawRect(Overlay)
        }
    }

    private const val MinVisibleMs = 90L
    private val Overlay = Color.White.copy(alpha = 0.10f)
}
