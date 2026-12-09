package app.liftbook.ui.stats

import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.liftbook.ui.theme.LiftbookColors
import kotlin.math.max
import kotlin.math.min

// Charts are plain Canvas drawings. Geometry is built once per data change in drawWithCache,
// so drawing a frame allocates nothing.

/** Tap or drag across [count] evenly spaced columns to pick one. */
fun Modifier.chartSelection(count: Int, onSelect: (Int) -> Unit): Modifier =
    if (count == 0) this else this
        .pointerInput(count) {
            detectTapGestures { onSelect((it.x / size.width * count).toInt().coerceIn(0, count - 1)) }
        }
        .pointerInput(count) {
            detectHorizontalDragGestures { change, _ ->
                onSelect((change.position.x / size.width * count).toInt().coerceIn(0, count - 1))
            }
        }

private val Gap = 2.dp
private val MaxBar = 16.dp
private val BarRadius = 4.dp

/** Vertical bars from a shared baseline; only the data end is rounded. */
@Composable
fun BarChart(values: List<Float>, color: Color, selected: Int?, modifier: Modifier = Modifier, height: Dp = 96.dp) {
    Spacer(
        modifier
            .fillMaxWidth()
            .height(height)
            .drawWithCache {
                val n = values.size
                val top = values.maxOrNull()?.takeIf { it > 0f } ?: 1f
                val slot = if (n == 0) 0f else size.width / n
                val barWidth = min(slot - Gap.toPx(), MaxBar.toPx()).coerceAtLeast(1f)
                val radius = min(BarRadius.toPx(), barWidth / 2)
                val corner = CornerRadius(radius)
                val baseline = size.height - 1f
                onDrawBehind {
                    drawLine(LiftbookColors.OutlineVariant, Offset(0f, baseline), Offset(size.width, baseline), 1f)
                    for (i in 0 until n) {
                        val h = values[i] / top * baseline
                        if (h <= 0f) continue
                        val c = if (selected == null || selected == i) color else color.copy(alpha = 0.4f)
                        val left = i * slot + (slot - barWidth) / 2
                        drawRoundRect(c, Offset(left, baseline - h), Size(barWidth, h), corner)
                        if (h > radius) drawRect(c, Offset(left, baseline - min(h, radius * 2) + radius), Size(barWidth, radius))
                    }
                }
            },
    )
}

/** Stacked bars, one segment per series with a 2 dp gap between them; the top segment is rounded. */
@Composable
fun StackedBarChart(values: List<IntArray>, colors: List<Color>, selected: Int?, modifier: Modifier = Modifier, height: Dp = 120.dp) {
    Spacer(
        modifier
            .fillMaxWidth()
            .height(height)
            .drawWithCache {
                val n = values.size
                val top = values.maxOfOrNull { it.sum() }?.takeIf { it > 0 }?.toFloat() ?: 1f
                val slot = if (n == 0) 0f else size.width / n
                val barWidth = min(slot - Gap.toPx(), MaxBar.toPx()).coerceAtLeast(1f)
                val radius = min(BarRadius.toPx(), barWidth / 2)
                val corner = CornerRadius(radius)
                val gap = Gap.toPx()
                val baseline = size.height - 1f
                onDrawBehind {
                    drawLine(LiftbookColors.OutlineVariant, Offset(0f, baseline), Offset(size.width, baseline), 1f)
                    for (i in 0 until n) {
                        val column = values[i]
                        val left = i * slot + (slot - barWidth) / 2
                        val dim = selected != null && selected != i
                        var y = baseline
                        val last = column.indexOfLast { it > 0 }
                        for (s in column.indices) {
                            if (column[s] == 0) continue
                            val h = column[s] / top * baseline
                            val c = if (dim) colors[s].copy(alpha = 0.4f) else colors[s]
                            val segTop = y - h + if (s == last) 0f else gap
                            if (s == last) {
                                drawRoundRect(c, Offset(left, segTop), Size(barWidth, y - segTop), corner)
                                if (y - segTop > radius) drawRect(c, Offset(left, y - radius), Size(barWidth, radius))
                            } else if (y - segTop > 0f) {
                                drawRect(c, Offset(left, segTop), Size(barWidth, y - segTop))
                            }
                            y -= h
                        }
                    }
                }
            },
    )
}

/**
 * A 2 dp line through [values] (nulls break it), placed at [xs] in 0..1 or evenly spaced.
 * [secondary] is drawn first, thinner and dimmer, on the same scale.
 */
@Composable
fun LineChart(
    values: List<Float?>,
    color: Color,
    selected: Int?,
    modifier: Modifier = Modifier,
    height: Dp = 96.dp,
    xs: List<Float>? = null,
    secondary: List<Float?>? = null,
    markers: Boolean = values.size <= 16,
    range: ClosedFloatingPointRange<Float>? = null,
) {
    Spacer(
        modifier
            .fillMaxWidth()
            .height(height)
            .drawWithCache {
                val all = values.filterNotNull() + secondary.orEmpty().filterNotNull()
                var lo = range?.start ?: all.minOrNull() ?: 0f
                var hi = range?.endInclusive ?: all.maxOrNull() ?: 1f
                if (hi - lo < 1e-3f) { lo -= 1f; hi += 1f }
                val pad = 6.dp.toPx()
                val n = values.size
                fun x(i: Int) = pad + (xs?.get(i) ?: if (n <= 1) 0.5f else i / (n - 1f)) * (size.width - 2 * pad)
                fun y(v: Float) = pad + (1f - (v - lo) / (hi - lo)) * (size.height - 2 * pad)
                fun path(series: List<Float?>) = Path().apply {
                    var pen = false
                    for (i in series.indices) {
                        val v = series[i]
                        if (v == null) { pen = false; continue }
                        if (pen) lineTo(x(i), y(v)) else moveTo(x(i), y(v))
                        pen = true
                    }
                }
                val main = path(values)
                val second = secondary?.let(::path)
                val stroke = Stroke(2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                val thin = Stroke(1.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                val dot = 3.dp.toPx()
                val ring = 2.dp.toPx()
                val points = values.indices.filter { values[it] != null }.map { Offset(x(it), y(values[it]!!)) }
                val pointIndex = values.indices.filter { values[it] != null }
                onDrawBehind {
                    if (second != null) drawPath(second, color.copy(alpha = 0.35f), style = thin)
                    drawPath(main, color, style = stroke)
                    // Lone points between gaps would be invisible without a marker.
                    for (k in points.indices) {
                        val i = pointIndex[k]
                        val lone = (i == 0 || values[i - 1] == null) && (i == n - 1 || values[i + 1] == null)
                        if (markers || lone || i == selected) {
                            drawCircle(LiftbookColors.Surface1, dot + ring, points[k])
                            drawCircle(color, dot, points[k])
                        }
                    }
                    if (selected != null && selected in 0 until n) {
                        val sx = x(selected)
                        drawLine(LiftbookColors.Outline, Offset(sx, 0f), Offset(sx, size.height), 1f)
                    }
                }
            },
    )
}

/** Visits grid: one column per week, Monday on top; future days are left empty. */
@Composable
fun VisitGrid(grid: IntArray, futureFrom: Int, color: Color, modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val weeks = max(1, grid.size / 7)
        val gap = if (weeks > 26) 1.5.dp else 3.dp
        val cell = ((maxWidth - gap * (weeks - 1)) / weeks).coerceAtMost(16.dp)
        val height = cell * 7 + gap * 6
        Spacer(
            Modifier
                .size(width = cell * weeks + gap * (weeks - 1), height = height)
                .drawWithCache {
                    val c = cell.toPx()
                    val g = gap.toPx()
                    val corner = CornerRadius(min(c / 4, 4.dp.toPx()))
                    val cellSize = Size(c, c)
                    onDrawBehind {
                        for (i in grid.indices) {
                            if (i >= futureFrom) break
                            val week = i / 7
                            val day = i % 7
                            val v = grid[i]
                            val fill = when {
                                v < 0 -> LiftbookColors.Surface3
                                v == 0 -> color.copy(alpha = 0.6f)
                                else -> color.copy(alpha = 0.3f + 0.7f * v / 10f)
                            }
                            drawRoundRect(fill, Offset(week * (c + g), day * (c + g)), cellSize, corner)
                        }
                    }
                },
        )
    }
}
