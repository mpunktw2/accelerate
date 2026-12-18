package at.wima.accelerate.chart

import at.wima.accelerate.measurement.Curve
import at.wima.accelerate.measurement.JumpDetector
import at.wima.accelerate.measurement.Recording
import at.wima.accelerate.measurement.View
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong

/**
 * Story 63: vertical line in the chart to read the values at one place of a stopped measurement. The line hangs on a
 * time (snapped to a sample, i / rate), not on a pixel. Positions, values and the rows of the value box; pure Kotlin.
 */
object ChartCursor {

    /** Horizontal distance in dp within which a tap or a drag hits the line. */
    const val CURSOR_TOUCH_DP = 24

    /** Shown instead of a value (drop phase: drawn only, no measured value). */
    const val NO_VALUE = "–"

    /**
     * One row of the box: optional colour dot of [curve], [name] (normal font, grey) and [value] (monospace,
     * right-aligned; may be empty).
     */
    data class Row(val curve: Curve?, val name: String, val value: String)

    private val DE = Locale.GERMANY

    /** x in px → time in s, limited to the visible range. */
    fun timeAt(x: Float, left: Float, plotW: Float, viewport: TimeViewport): Double {
        val ratio = ((x - left) / plotW).toDouble().coerceIn(0.0, 1.0)
        return viewport.start + ratio * viewport.span
    }

    /** Time in s → x in px (inverse of [timeAt], not limited). */
    fun xOf(t: Double, left: Float, plotW: Float, viewport: TimeViewport): Float =
        left + ((t - viewport.start) / viewport.span * plotW).toFloat()

    /** Sample index at time [t]: round(t · rate), limited to 0 … size − 1. */
    fun index(t: Double, rateHz: Double, size: Int): Int {
        require(size > 0) { "no samples" }
        return (t * rateHz).roundToLong().coerceIn(0L, (size - 1).toLong()).toInt()
    }

    /** True when [x] is at most [tolerancePx] beside the line at [lineX]. */
    fun isNear(x: Float, lineX: Float, tolerancePx: Float): Boolean = abs(x - lineX) <= tolerancePx

    /** Left edge of the box: right of the line, else left of it; if neither fits, kept inside [left] … [right]. */
    fun boxLeft(lineX: Float, boxW: Float, left: Float, right: Float, gap: Float): Float {
        val rightSide = lineX + gap
        if (rightSide + boxW <= right) return rightSide
        val leftSide = lineX - gap - boxW
        if (leftSide >= left) return leftSide
        return (right - boxW).coerceAtLeast(left)
    }

    /**
     * Top edge of the box: at the top of the plot area; one title line lower when the box overlaps the y title
     * horizontally (the title sits at the top left of the plot area and ends at [titleRight]).
     */
    fun boxTop(boxLeft: Float, top: Float, titleRight: Float, titleHeight: Float, gap: Float): Float =
        if (boxLeft < titleRight) top + titleHeight + gap else top + gap

    /**
     * Rows of the box at time [t]: time, one row per visible curve of the recording, in Reaktivsprung the phase of
     * the jump. [names] are the labels of the curve toggles.
     */
    fun rows(
        t: Double,
        recording: Recording,
        rateHz: Double,
        visible: Set<Curve>,
        view: View,
        jumps: List<JumpDetector.Jump>,
        names: Map<Curve, String>,
    ): List<Row> {
        val i = index(t, rateHz, recording.size)
        val ts = i / rateHz
        val rows = ArrayList<Row>()
        rows += Row(null, "t", String.format(DE, "%.3f s", ts))
        val phase = if (view == View.JUMP) JumpDetector.phaseAt(jumps, ts) else null
        for (curve in recording.curves) {
            if (!curve.inChart || curve !in visible) continue
            val name = names[curve] ?: curve.key
            val value = if (phase is JumpDetector.Phase.Drop) NO_VALUE else format(curve, recording.value(curve, i))
            rows += Row(curve, name, value)
        }
        when (phase) {
            is JumpDetector.Phase.Drop -> rows += Row(null, "Sprung ${phase.jump.number} · Niedersprung", "")
            is JumpDetector.Phase.Contact ->
                rows += Row(null, "Sprung ${phase.jump.number} · Kontakt", ms(phase.sinceS, phase.durationS))
            is JumpDetector.Phase.Flight ->
                rows += Row(null, "Sprung ${phase.jump.number} · Flug", ms(phase.sinceS, phase.durationS))
            null -> Unit
        }
        return rows
    }

    /** Value with unit: axes with sign, magnitudes without; "-0,00" becomes "+0,00" / "0,00". */
    fun format(curve: Curve, v: Double): String = when (curve) {
        Curve.AX, Curve.AY, Curve.AZ -> noNegativeZero(String.format(DE, "%+.2f g", v), "+")
        Curve.ARES, Curve.AABS -> noNegativeZero(String.format(DE, "%.2f g", v), "")
        Curve.V -> noNegativeZero(String.format(DE, "%+.2f m/s", v), "+")
        // Story 72: not drawn, so never in the box; listed for completeness
        Curve.F -> noNegativeZero(String.format(DE, "%+.2f m/s²", v), "+")
        // Story 72: whole watts with sign, e.g. "+1234 W"; a value that rounds to 0 is "+0 W"
        Curve.P -> String.format(DE, "%+d W", Math.round(v))
        Curve.S -> noNegativeZero(String.format(DE, "%.1f cm", v), "")
    }

    /** "120 / 216 ms": time since the start of the phase / duration (same rounding as the table). */
    private fun ms(sinceS: Double, durationS: Double): String =
        "${Math.round(sinceS * 1000)} / ${Math.round(durationS * 1000)} ms"

    /** "-0,00 g" → [sign] + "0,00 g": a value that rounds to zero has no minus sign. */
    private fun noNegativeZero(text: String, sign: String): String {
        if (!text.startsWith("-")) return text
        val number = text.substring(1).substringBefore(' ')
        return if (number.all { it == '0' || it == ',' }) sign + text.substring(1) else text
    }
}
