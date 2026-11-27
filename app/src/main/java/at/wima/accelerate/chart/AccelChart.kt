package at.wima.accelerate.chart

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import at.wima.accelerate.measurement.Curve
import at.wima.accelerate.measurement.Recording
import at.wima.accelerate.ui.theme.Anthracite
import at.wima.accelerate.ui.theme.ChartGrid
import at.wima.accelerate.ui.theme.ChartLabel
import at.wima.accelerate.ui.theme.ChartZeroLine
import at.wima.accelerate.ui.theme.SurfaceWhite
import at.wima.accelerate.ui.theme.TextSecondary
import at.wima.accelerate.ui.theme.ToggleOffBorder
import at.wima.accelerate.ui.theme.color
import java.util.Locale

/**
 * Line chart of a [Recording]: x = t [s] (index / rate), y = a [g] or v [m/s] (Story 51). Lines only, unsmoothed. White background
 * (Story 58); axis titles [yTitle] and [xTitle] come from strings.xml.
 * Gestures (only when [gesturesEnabled]): pinch = zoom in time, one finger = pan in time, double tap = all.
 * Story 63: a tap sets the value line ([cursorS], time in s) or hides it when the tap is on the line; a one-finger
 * drag that starts on the line moves it. [cursorRows] are the rows of the value box next to the line.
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
    cursorS: Double? = null,
    cursorRows: List<ChartCursor.Row> = emptyList(),
    onCursorSet: (Double) -> Unit = {},
    onCursorMove: (Double) -> Unit = {},
    onCursorDragEnd: () -> Unit = {},
    onCursorHide: () -> Unit = {},
) {
    val textMeasurer = rememberTextMeasurer()
    val currentViewport by rememberUpdatedState(viewport)
    val currentCursor by rememberUpdatedState(cursorS)
    val labelStyle = TextStyle(fontSize = 12.sp, color = ChartLabel)

    val gestureModifier = if (gesturesEnabled) {
        Modifier
            .pointerInput(Unit) {
                // Story 63, V1: own loop (like detectTransformGestures), so the start of a one-finger drag decides
                // between moving the line and panning the time axis
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val left = LEFT_PAD_DP.dp.toPx()
                    val plotW = size.width - left - RIGHT_PAD_DP.dp.toPx()
                    if (plotW <= 0f) return@awaitEachGesture
                    val onLine = isOnLine(
                        down.position.x, currentCursor, currentViewport, left, plotW,
                        ChartCursor.CURSOR_TOUCH_DP.dp.toPx(),
                    )
                    val slop = viewConfiguration.touchSlop
                    var mode = DragMode.NONE
                    var moved = Offset.Zero
                    while (true) {
                        val event = awaitPointerEvent()
                        if (event.changes.any { it.isConsumed }) break
                        val pressed = event.changes.filter { it.pressed }
                        if (pressed.isEmpty()) break
                        if (pressed.size >= 2 && mode != DragMode.ZOOM) {
                            if (mode == DragMode.CURSOR) onCursorDragEnd()
                            mode = DragMode.ZOOM
                        }
                        if (mode == DragMode.NONE) {
                            moved += event.calculatePan()
                            if (moved.getDistance() > slop) mode = if (onLine) DragMode.CURSOR else DragMode.PAN
                        }
                        val vp = currentViewport
                        when (mode) {
                            DragMode.ZOOM -> {
                                val zoom = event.calculateZoom()
                                if (zoom != 1f) {
                                    val centroid = event.calculateCentroid(useCurrent = false)
                                    onZoom(zoom.toDouble(), ChartCursor.timeAt(centroid.x, left, plotW, vp))
                                }
                                val pan = event.calculatePan()
                                if (pan.x != 0f) onPan(-pan.x / plotW * vp.span)
                            }
                            DragMode.PAN -> {
                                val pan = event.calculatePan()
                                if (pan.x != 0f) onPan(-pan.x / plotW * vp.span)
                            }
                            DragMode.CURSOR -> onCursorMove(ChartCursor.timeAt(pressed[0].position.x, left, plotW, vp))
                            DragMode.NONE -> Unit
                        }
                        // Past the touch slop the gesture is a drag: consumed, so the tap detection stops
                        if (mode != DragMode.NONE) event.changes.forEach { if (it.positionChanged()) it.consume() }
                    }
                    if (mode == DragMode.CURSOR) onCursorDragEnd()
                }
            }
            .pointerInput(Unit) {
                // With onDoubleTap, onTap only comes when no second tap follows (≈ 300 ms): the first tap of a
                // double tap neither sets nor hides the line (Story 63, rule 3)
                detectTapGestures(
                    onTap = { pos ->
                        val left = LEFT_PAD_DP.dp.toPx()
                        val plotW = size.width - left - RIGHT_PAD_DP.dp.toPx()
                        if (plotW <= 0f) return@detectTapGestures
                        val vp = currentViewport
                        val tolerance = ChartCursor.CURSOR_TOUCH_DP.dp.toPx()
                        if (isOnLine(pos.x, currentCursor, vp, left, plotW, tolerance)) {
                            onCursorHide()
                        } else {
                            onCursorSet(ChartCursor.timeAt(pos.x, left, plotW, vp))
                        }
                    },
                    onDoubleTap = { onReset() },
                )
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

            // Story 63: value line and box; not drawn while the line is outside the visible range (it stays set)
            val c = cursorS
            if (c != null && c >= vp.start && c <= vp.end) {
                val lineX = xOf(c)
                drawLine(Anthracite, Offset(lineX, top), Offset(lineX, bottom), strokeWidth = CURSOR_LINE_DP.dp.toPx())
                val titleRight = left + 4f + yTitle.size.width + CURSOR_BOX_GAP_DP.dp.toPx()
                drawCursorBox(textMeasurer, cursorRows, lineX, left, right, top, titleRight, yTitle.size.height.toFloat())
            }
        } finally {
            DrawTiming.record(System.nanoTime() - drawStartNanos)
        }
    }
}

/** True when the line is set, visible and [x] is at most [tolerancePx] beside it. */
private fun isOnLine(x: Float, cursorS: Double?, vp: TimeViewport, left: Float, plotW: Float, tolerancePx: Float): Boolean {
    if (cursorS == null || cursorS < vp.start || cursorS > vp.end) return false
    return ChartCursor.isNear(x, ChartCursor.xOf(cursorS, left, plotW, vp), tolerancePx)
}

/**
 * Story 63, rules 6–8: white box with a 1 dp border at the top of the plot area, right of the line (else left).
 * Rows: colour dot (curves), name in the normal font (grey), value in monospace right-aligned (anthracite).
 */
private fun DrawScope.drawCursorBox(
    textMeasurer: TextMeasurer,
    rows: List<ChartCursor.Row>,
    lineX: Float,
    left: Float,
    right: Float,
    top: Float,
    titleRight: Float,
    titleHeight: Float,
) {
    if (rows.isEmpty()) return
    val nameStyle = TextStyle(fontSize = CURSOR_TEXT_SP.sp, color = TextSecondary)
    val valueStyle = TextStyle(fontSize = CURSOR_TEXT_SP.sp, color = Anthracite, fontFamily = FontFamily.Monospace)
    val names = rows.map { textMeasurer.measure(it.name, nameStyle) }
    val values = rows.map { textMeasurer.measure(it.value, valueStyle) }
    val pad = CURSOR_BOX_PAD_DP.dp.toPx()
    val dot = CURSOR_DOT_DP.dp.toPx()
    val dotW = if (rows.any { it.curve != null }) dot + CURSOR_DOT_GAP_DP.dp.toPx() else 0f
    val nameW = dotW + names.maxOf { it.size.width }
    val valueW = values.maxOf { if (it.layoutInput.text.isEmpty()) 0 else it.size.width }.toFloat()
    val rowH = rows.indices.map { maxOf(names[it].size.height, values[it].size.height).toFloat() }
    val boxW = pad + nameW + (if (valueW > 0f) CURSOR_COLUMN_GAP_DP.dp.toPx() + valueW else 0f) + pad
    val boxH = pad + rowH.sum() + pad
    val gap = CURSOR_BOX_GAP_DP.dp.toPx()
    val boxX = ChartCursor.boxLeft(lineX, boxW, left, right, gap)
    val boxY = ChartCursor.boxTop(boxX, top, titleRight, titleHeight, gap)
    val radius = CornerRadius(CURSOR_BOX_RADIUS_DP.dp.toPx())
    drawRoundRect(SurfaceWhite, Offset(boxX, boxY), Size(boxW, boxH), radius)
    drawRoundRect(ToggleOffBorder, Offset(boxX, boxY), Size(boxW, boxH), radius, style = Stroke(CURSOR_BOX_BORDER_DP.dp.toPx()))
    var y = boxY + pad
    for ((k, row) in rows.withIndex()) {
        val x = boxX + pad
        row.curve?.let { drawCircle(it.color(), radius = dot / 2f, center = Offset(x + dot / 2f, y + rowH[k] / 2f)) }
        drawText(names[k], topLeft = Offset(x + dotW, y + (rowH[k] - names[k].size.height) / 2f))
        val vx = boxX + boxW - pad - values[k].size.width
        drawText(values[k], topLeft = Offset(vx, y + (rowH[k] - values[k].size.height) / 2f))
        y += rowH[k]
    }
}

/** A line that only indicates something (not measured): points (t in s, value), drawn lighter in [curve]'s colour. */
class HintLine(val curve: Curve, val points: List<Pair<Double, Double>>)

/** What a gesture does once it is past the touch slop (Story 63). */
private enum class DragMode { NONE, CURSOR, PAN, ZOOM }

private const val HINT_ALPHA = 0.4f
private const val LEFT_PAD_DP = 44
private const val RIGHT_PAD_DP = 8
private const val TOP_PAD_DP = 8
private const val BOTTOM_PAD_DP = 20
private const val Y_TICKS = 6
private const val X_TICK_SPACING_DP = 70
private const val LINE_WIDTH_DP = 1.5f

// Story 63, rule 8 (design guideline "Tartan")
private const val CURSOR_LINE_DP = 1
private const val CURSOR_TEXT_SP = 13
private const val CURSOR_BOX_PAD_DP = 6
private const val CURSOR_BOX_RADIUS_DP = 8
private const val CURSOR_BOX_BORDER_DP = 1
private const val CURSOR_BOX_GAP_DP = 4
private const val CURSOR_DOT_DP = 9
private const val CURSOR_DOT_GAP_DP = 4
private const val CURSOR_COLUMN_GAP_DP = 8
