package app.liftbook.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp
import app.liftbook.data.model.Equipment

/** The app's few line icons, drawn on a 24 dp grid. Avoids pulling in an icon library. */
object LiftbookIcons {
    val Workout = stroke("Workout", "M6.5 7v10M17.5 7v10M3.5 9.5v5M20.5 9.5v5M6.5 12h11")
    val Stats = stroke("Stats", "M5 20V12M12 20V5M19 20v-9")
    val Exercises = stroke("Exercises", "M5 6h14M5 12h14M5 18h9")
    val Back = stroke("Back", "M15 5l-7 7 7 7")
    val Thumb = stroke("Thumb", "M7 11v9H4v-9zM7 11l4-7c1.2 0 2.2 1 2 2.2L12.5 10H18a2 2 0 0 1 2 2.3l-1.2 6A2 2 0 0 1 16.8 20H7", width = 1.8f)
    val Search = stroke("Search", "M10.5 17a6.5 6.5 0 1 0 0-13 6.5 6.5 0 0 0 0 13zM15.5 15.5L20 20", width = 1.8f)
    val Check = stroke("Check", "M5 12.5l4.5 4.5L19 7.5")
    val Swap = stroke("Swap", "M4 8h15M15 4l4 4-4 4M20 16H5M9 12l-4 4 4 4", width = 1.8f)
    val Video = stroke("Video", "M9 7.5v9l7.5-4.5zM7 4.5h10a4 4 0 0 1 4 4v7a4 4 0 0 1-4 4H7a4 4 0 0 1-4-4v-7a4 4 0 0 1 4-4z", width = 1.8f)
    val External = stroke("External", "M8 6h10v10M18 6L6 18", width = 1.8f)
    val Start = fill("Start", "M8 5.5v13a1 1 0 0 0 1.5.9l10-6.5a1 1 0 0 0 0-1.7l-10-6.6A1 1 0 0 0 8 5.5z")
    val Stop = fill("Stop", "M8 6h8a2 2 0 0 1 2 2v8a2 2 0 0 1-2 2H8a2 2 0 0 1-2-2V8a2 2 0 0 1 2-2z")
    val More = fill(
        "More",
        "M12 3.2a1.8 1.8 0 1 1 0 3.6a1.8 1.8 0 1 1 0-3.6z" +
            "M12 10.2a1.8 1.8 0 1 1 0 3.6a1.8 1.8 0 1 1 0-3.6z" +
            "M12 17.2a1.8 1.8 0 1 1 0 3.6a1.8 1.8 0 1 1 0-3.6z",
    )

    private val equipment = mapOf(
        Equipment.Barbell to stroke("Barbell", "M2 12h20M5 7.5v9M8 9v6M19 7.5v9M16 9v6", width = 1.8f),
        Equipment.Dumbbell to stroke("Dumbbell", "M7 12h10M7 8.5v7M4.5 10v4M17 8.5v7M19.5 10v4", width = 1.8f),
        Equipment.EzBar to stroke("EzBar", "M2 12h4.5l1.5-1.8 1.5 1.8h5l1.5-1.8 1.5 1.8H22M4 8.5v7M20 8.5v7", width = 1.8f),
        Equipment.Machine to stroke("Machine", "M5 3v18M19 3v18M8 14h8M8 17h8M8 20h8M12 3v11M5 3h14", width = 1.8f),
        Equipment.Cable to stroke("Cable", "M10 5a2 2 0 1 0 4 0a2 2 0 1 0-4 0M12 7v8M8.5 19.5l3.5-4.5 3.5 4.5z", width = 1.8f),
        Equipment.Bodyweight to stroke(
            "Bodyweight",
            "M10.5 4.5a1.5 1.5 0 1 0 3 0a1.5 1.5 0 1 0-3 0M12 8v6M7.5 10.5l4.5-1.5 4.5 1.5M9.5 21l2.5-7 2.5 7",
            width = 1.8f,
        ),
        Equipment.Kettlebell to stroke("Kettlebell", "M7 15a5 5 0 1 0 10 0a5 5 0 1 0-10 0M9.5 10.7V8a2.5 2.5 0 0 1 5 0v2.7", width = 1.8f),
    )

    fun of(equipment: Equipment): ImageVector = this.equipment.getValue(equipment)

    private fun stroke(name: String, path: String, width: Float = 2.2f) = ImageVector.Builder(
        name = name,
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).addPath(
        pathData = PathParser().parsePathString(path).toNodes(),
        stroke = SolidColor(Color.Black),
        strokeLineWidth = width,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round,
    ).build()

    private fun fill(name: String, path: String) = ImageVector.Builder(
        name = name,
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).addPath(
        pathData = PathParser().parsePathString(path).toNodes(),
        fill = SolidColor(Color.Black),
    ).build()
}
