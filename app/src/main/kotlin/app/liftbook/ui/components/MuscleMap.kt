package app.liftbook.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.PathParser
import app.liftbook.data.model.Muscle
import app.liftbook.data.model.Muscle.Abs
import app.liftbook.data.model.Muscle.Adductors
import app.liftbook.data.model.Muscle.Biceps
import app.liftbook.data.model.Muscle.Calves
import app.liftbook.data.model.Muscle.Chest
import app.liftbook.data.model.Muscle.Forearms
import app.liftbook.data.model.Muscle.FrontDelts
import app.liftbook.data.model.Muscle.Glutes
import app.liftbook.data.model.Muscle.Hamstrings
import app.liftbook.data.model.Muscle.Lats
import app.liftbook.data.model.Muscle.LowerBack
import app.liftbook.data.model.Muscle.Obliques
import app.liftbook.data.model.Muscle.Quads
import app.liftbook.data.model.Muscle.RearDelts
import app.liftbook.data.model.Muscle.SideDelts
import app.liftbook.data.model.Muscle.Traps
import app.liftbook.data.model.Muscle.Triceps
import app.liftbook.data.model.Muscle.UpperBack
import app.liftbook.data.model.Muscle.UpperChest
import app.liftbook.ui.theme.LiftbookColors

enum class BodySide { Front, Back }

/** Width to height of the figure's 100 x 165 drawing grid. */
const val MuscleMapAspect = 100f / 165f

// Light enough to read against the glass sheet, which sits around #2c2c2f.
private val Unlit = Color(0xFF48484E)

/**
 * A schematic body with the exercise's main muscles in their group color and the secondary ones
 * fainter. Shapes are drawn for the left half and mirrored, so both sides always match.
 */
@Composable
fun MuscleMap(side: BodySide, primary: List<Muscle>, secondary: List<Muscle>, modifier: Modifier = Modifier) {
    val shapes = if (side == BodySide.Front) BodyShapes.front else BodyShapes.back
    val colors = remember(shapes, primary, secondary) {
        shapes.map { (muscle, _) ->
            when (muscle) {
                null -> Unlit
                in primary -> LiftbookColors.muscle(muscle.group)
                in secondary -> LiftbookColors.muscle(muscle.group).copy(alpha = 0.45f)
                else -> Unlit
            }
        }
    }
    Canvas(modifier) {
        val s = size.width / 100f
        scale(s, pivot = Offset.Zero) {
            translate(top = -3f) {
                for (half in 0..1) {
                    scale(if (half == 0) 1f else -1f, 1f, pivot = Offset(50f, 0f)) {
                        shapes.forEachIndexed { i, (_, path) ->
                            drawPath(path, colors[i])
                        }
                    }
                }
            }
        }
    }
}

private object BodyShapes {
    private fun p(d: String): Path = PathParser().parsePathString(d).toPath()

    // Never lit: head, neck, hand, pelvis, knee, foot. The head and neck straddle the middle, so
    // mirroring draws them twice in the same place.
    private val silhouette = listOf(
        "M50 5a9 9 0 1 1-0.01 0Z",
        "M45.6 21L54.4 21L55 26L45 26Z",
        "M24.6 81L27.6 81L27.4 88L24.2 88Z",
        "M39.6 119L44.6 119L44.4 123L39.4 123Z",
        "M39.8 153L43 153L44.6 160L38.6 160Z",
    )

    val front: List<Pair<Muscle?, Path>> = silhouette.map { null to p(it) } +
        (null to p("M37.8 75.5L49.4 77.5L49.4 81L44.6 81.6L37.8 78.8Z")) + listOf(
            Traps to "M44.5 25L37 30.5L44.5 31Z",
            SideDelts to "M31 31C26 32 24.5 37 25.5 43L29 42C29 37 30 34 33 32Z",
            FrontDelts to "M33 32C30 34 29 37 29 42L33.5 43L37.5 33.5Z",
            UpperChest to "M37.8 32.5C42 31.5 46 31.5 49.4 32L49.4 38L36.2 38.5Z",
            Chest to "M36.2 38.5L49.4 38L49.4 46.5C45 49 40 48.5 36 45Z",
            Biceps to "M25.5 44.5L29.2 43.5C31 48 31 54 29.5 59L25.8 59C24.2 54 24.3 49 25.5 44.5Z",
            Forearms to "M25.6 61L29.6 61C30 68 28.8 75 27.2 80L24.4 80C23 74 23.6 67 25.6 61Z",
            Abs to "M43.5 49.5L49.4 49.5L49.4 76L45 74C43.8 66 43.4 58 43.5 49.5Z",
            Obliques to "M37 48L42.3 50C42.2 59 42.6 67 43.6 74.5L38.5 70C37 63 36.6 55 37 48Z",
            Quads to "M37.8 79L44 82C46 90 46.3 104 44.4 118L39.5 118C36.5 106 35.6 92 37.8 79Z",
            Adductors to "M45 81.5L49.4 81L49.4 96L46.6 103C46.4 95 46 88 45 81.5Z",
            Calves to "M38.6 124L42.6 124C43.6 132 43.2 142 41.6 152L39.6 152C37.8 142 37.6 132 38.6 124Z",
        ).map { (m, d) -> m to p(d) }

    val back: List<Pair<Muscle?, Path>> = silhouette.map { null to p(it) } + listOf(
        Traps to "M49.4 23.5L49.4 47C46 41 42 35 37 31C41 29 45 27 49.4 23.5Z",
        RearDelts to "M31.5 31C27 32.5 25 37 25.5 43L30 42.5C30.5 37.5 32.5 34.5 36 32Z",
        UpperBack to "M37.6 32.6C41.5 36 45 41 48.6 47.5L42.5 50C40 45 38 40 37.6 32.6Z",
        Lats to "M37 39C38.5 45 41 50 44 52.5L49 49.5L49.4 58L43 66C39.5 60 37 52 37 39Z",
        LowerBack to "M44.4 60.5L49.4 57.8L49.4 76L44.6 76C44.2 70 44 65 44.4 60.5Z",
        Triceps to "M25.5 44.5L30 43.5C31.4 48 31.2 54 29.6 59L25.8 59C24.2 54 24.3 49 25.5 44.5Z",
        Forearms to "M25.6 61L29.6 61C30 68 28.8 75 27.2 80L24.4 80C23 74 23.6 67 25.6 61Z",
        Glutes to "M38.2 77C42 75.5 46 76 49.4 77.5L49.4 90C45 92.5 40.5 92 37.6 89C37 85 37.2 81 38.2 77Z",
        Hamstrings to "M37.8 92C41 94 45 94.5 48.4 93.5C47.8 102 46.6 110 45 118L39.8 118C37.6 109 37 100 37.8 92Z",
        Calves to "M38.2 124L44.8 124C45.6 132 44.8 142 42.6 152L40 152C37.6 142 37.2 132 38.2 124Z",
    ).map { (m, d) -> m to p(d) }
}
