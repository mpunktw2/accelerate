package at.wima.accelerate.chart

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import at.wima.accelerate.measurement.Curve
import at.wima.accelerate.measurement.Recording
import at.wima.accelerate.ui.theme.ChartGrid
import at.wima.accelerate.ui.theme.ChartLabel
import at.wima.accelerate.ui.theme.ChartZeroLine
import at.wima.accelerate.ui.theme.SurfaceWhite
import at.wima.accelerate.ui.theme.color
import java.util.Locale

/**
 * Line chart of a [Recording]: x = t [s] (index / rate), y = a [g] or v [m/s] (Story 51). Lines only, unsmoothed. White background
 * (Story 58); axis titles [yTitle] and [xTitle] come from strings.xml.
 * Gestures (only when [gesturesEnabled]): pinch = zoom in time, one finger = pan in time, double tap = all.
 * [version] changes whenever the recording or the view changes, so the chart is redrawn.
 * [hints] are drawn lighter in the colour of their curve (only an indication, e.g. the drop phase, Story 53, addendum 5).
 */
@Composable
fun AccelChart(
    recording: Recording?,
    version: Int,
    visible: Set<Curve>,
    viewport: TimeViewport,
    yRange: YRange,
    yTitle: String,
    xTitle: String,
    gesturesEnabled: Boolean,
    onZoom: (factor: Double, focusS: Double) -> Unit,
    onPan: (deltaS: Double) -> Unit,
    onReset: () -> Unit,
    modifier: Modifier = Modifier,
    hints: List<HintLine> = emptyList(),
) {
    val textMeasurer = rememberTextMeasurer()
    val currentViewport by rememberUpdatedState(viewport)
    val labelStyle = TextStyle(fontSize = 12.sp, color = ChartLabel)

    val gestureModifier = if (gesturesEnabled) {
        Modifier
            .pointerInput(Unit) {
                detectTransformGestures { centroid, pan, zoom, _ ->
                    val left = LEFT_PAD_DP.dp.toPx()
                    val plotW = size.width - left - RIGHT_PAD_DP.dp.toPx()
                    if (plotW <= 0f) return@detectTransformGestures
                    val vp = currentViewport
                    if (zoom != 1f) {
                        val focus = vp.start + ((centroid.x - left) / plotW).coerceIn(0f, 1f) * vp.span
                        onZoom(zoom.toDouble(), focus)
                    }
                    if (pan.x != 0f) onPan(-pan.x / plotW * vp.span)
                }
            }
            .pointerInput(Unit) {
                detectTapGestures(onDoubleTap = { onReset() })
            }
    } else {
        Modifier
    }

    Canvas(modifier = modifier.background(SurfaceWhite).then(gestureModifier)) {
        // Story 47 (R7): drawing time per frame, summarised in the log at the stop of a measurement
        val drawStartNanos = System.nanoTime()
        try {
            @Suppress("UNUSED_VARIABLE")
            val redraw = version
            val left = LEFT_PAD_DP.dp.toPx()
            val right = size.width - RIGHT_PAD_DP.dp.toPx()
            val top = TOP_PAD_DP.dp.toPx()
            val bottom = size.height - BOTTOM_PAD_DP.dp.toPx()
            val plotW = right - left
            val plotH = bottom - top
            if (plotW <= 0f || plotH <= 0f) return@Canvas

            val vp = viewport
            fun xOf(t: Double) = left + ((t - vp.start) / vp.span * plotW).toFloat()
            fun yOf(v: Double) = bottom - ((v - yRange.min) / (yRange.max - yRange.min) * plotH).toFloat()

            // y grid and labels
            val yStep = NiceTicks.step(yRange.min, yRange.max, Y_TICKS)
            val yDecimals = NiceTicks.decimals(yStep)
            for (v in NiceTicks.ticks(yRange.min, yRange.max, Y_TICKS)) {
                val y = yOf(v)
                drawLine(if (v == 0.0) ChartZeroLine else ChartGrid, Offset(left, y), Offset(right, y), strokeWidth = 1f)
                val text = String.format(Locale.GERMANY, "%.${yDecimals}f", v)
                val layout = textMeasurer.measure(text, labelStyle)
                drawText(layout, topLeft = Offset(left - layout.size.width - 4f, y - layout.size.height / 2f))
            }
            // x grid and labels
            val xCount = maxOf(2, (plotW / X_TICK_SPACING_DP.dp.toPx()).toInt())
            val xStep = NiceTicks.step(vp.start, vp.end, xCount)
            val xDecimals = NiceTicks.decimals(xStep)
            for (t in NiceTicks.ticks(vp.start, vp.end, xCount)) {
                val x = xOf(t)
                drawLine(ChartGrid, Offset(x, top), Offset(x, bottom), strokeWidth = 1f)
                val text = String.format(Locale.GERMANY, "%.${xDecimals}f", t)
                val layout = textMeasurer.measure(text, labelStyle)
                drawText(layout, topLeft = Offset(x - layout.size.width / 2f, bottom + 2f))
            }
            drawLine(ChartLabel, Offset(left, top), Offset(left, bottom), strokeWidth = 1f)
            drawLine(ChartLabel, Offset(left, bottom), Offset(right, bottom), strokeWidth = 1f)
            val yTitle = textMeasurer.measure(yTitle, labelStyle)
            drawText(yTitle, topLeft = Offset(left + 4f, top))
            val xTitle = textMeasurer.measure(xTitle, labelStyle)
            drawText(xTitle, topLeft = Offset(right - xTitle.size.width - 4f, bottom - xTitle.size.height - 2f))

            // curves
            val rec = recording ?: return@Canvas
            val rate = rec.rateHz() ?: return@Canvas
            val stroke = Stroke(width = LINE_WIDTH_DP.dp.toPx())
            clipRect(left, top, right, bottom) {
                // Only the curves of the recording's view; checked curves of other views are not drawn
                for (curve in rec.curves) {
                    if (curve !in visible) continue
                    val pts = Decimator.points(rec.size, rate, { rec.value(curve, it) }, vp.start, vp.end, plotW.toInt())
                    if (pts.size < 2) continue
                    val path = Path()
                    path.moveTo(xOf(pts.times[0]), yOf(pts.values[0]))
                    for (i in 1 until pts.size) path.lineTo(xOf(pts.times[i]), yOf(pts.values[i]))
                    drawPath(path, curve.color(), style = stroke)
                }
                for (hint in hints) {
                    if (hint.curve !in visible || hint.points.size < 2) continue
                    val path = Path()
                    path.moveTo(xOf(hint.points[0].first), yOf(hint.points[0].second))
                    for (i in 1 until hint.points.size) path.lineTo(xOf(hint.points[i].first), yOf(hint.points[i].second))
                    drawPath(path, hint.curve.color().copy(alpha = HINT_ALPHA), style = stroke)
                }
            }
        } finally {
            DrawTiming.record(System.nanoTime() - drawStartNanos)
        }
    }
}

/** A line that only indicates something (not measured): points (t in s, value), drawn lighter in [curve]'s colour. */
class HintLine(val curve: Curve, val points: List<Pair<Double, Double>>)

private const val HINT_ALPHA = 0.4f
private const val LEFT_PAD_DP = 44
private const val RIGHT_PAD_DP = 8
private const val TOP_PAD_DP = 8
private const val BOTTOM_PAD_DP = 20
private const val Y_TICKS = 6
private const val X_TICK_SPACING_DP = 70
private const val LINE_WIDTH_DP = 1.5f
