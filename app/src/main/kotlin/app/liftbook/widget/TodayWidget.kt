package app.liftbook.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.items
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import app.liftbook.LiftbookApp
import app.liftbook.MainActivity
import app.liftbook.R
import app.liftbook.data.model.SetType
import app.liftbook.ui.workout.target
import kotlinx.coroutines.flow.first
import java.time.LocalDate

private data class Row(val id: Long, val name: String, val target: String, val done: Boolean)

/** Today's exercises at a glance; tapping anywhere opens the app. Read-only, so it never logs by accident. */
class TodayWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val rows = load(context)
        provideContent { Content(context, rows) }
    }

    private suspend fun load(context: Context): List<Row> {
        val repo = (context.applicationContext as LiftbookApp).container.workoutRepository
        val today = LocalDate.now()
        val page = repo.pages { today }.first().lastOrNull { it.date == today } ?: return emptyList()
        val data = repo.page(page).first()
        val logged = data.logs.groupingBy { it.workoutExerciseId }.eachCount()
        return data.exercises.map { e ->
            val needed = e.setTypes.count { it != SetType.WarmUp }.coerceAtLeast(1)
            val done = e.workoutExerciseId?.let { (logged[it] ?: 0) >= needed } ?: false
            Row(e.exerciseId * 100 + e.position, e.name, e.target(), done)
        }
    }

    companion object {
        suspend fun refresh(context: Context) = runCatching { TodayWidget().updateAll(context) }
    }
}

class TodayWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = TodayWidget()
}

private val Surface = ColorProvider(Color(0xFF1B1B1D))
private val TextPrimary = ColorProvider(Color(0xFFECECEE))
private val TextSecondary = ColorProvider(Color(0xFF8E8E93))

@Composable
private fun Content(context: Context, rows: List<Row>) {
    val doneCount = rows.count { it.done }
    Column(
        GlanceModifier
            .fillMaxSize()
            .background(Surface)
            .cornerRadius(24.dp)
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .clickable(actionStartActivity<MainActivity>()),
    ) {
        Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                context.getString(R.string.today),
                style = TextStyle(color = TextSecondary, fontSize = 13.sp),
                modifier = GlanceModifier.defaultWeight(),
            )
            if (rows.isNotEmpty()) Text("$doneCount / ${rows.size}", style = TextStyle(color = TextSecondary, fontSize = 13.sp))
        }
        Spacer(GlanceModifier.height(6.dp))
        LazyColumn {
            items(rows, itemId = { it.id }) { r ->
                Row(GlanceModifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        r.name,
                        maxLines = 1,
                        style = TextStyle(
                            color = if (r.done) TextSecondary else TextPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium,
                        ),
                        modifier = GlanceModifier.defaultWeight(),
                    )
                    Text(if (r.done) "✓" else r.target, style = TextStyle(color = TextSecondary, fontSize = 14.sp))
                }
            }
        }
    }
}
