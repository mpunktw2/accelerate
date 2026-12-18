package at.wima.accelerate.chart

import at.wima.accelerate.measurement.Curve
import at.wima.accelerate.measurement.JumpDetector
import at.wima.accelerate.measurement.Recording
import at.wima.accelerate.measurement.View
import at.wima.accelerate.measurement.curves
import at.wima.accelerate.measurement.reading
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Story 63: value line – positions, snapping, rows of the box. */
class ChartCursorTest {

    private val names = mapOf(
        Curve.AX to "X", Curve.AY to "Y", Curve.AZ to "Z", Curve.ARES to "XYZ", Curve.V to "v", Curve.P to "P",
        Curve.S to "Z",
    )

    /** [n] samples at exactly 100 Hz (arrival every 10 ms) with the values of [value] per curve. */
    private fun recording(view: View, n: Int, value: (i: Int, k: Int) -> Double): Recording {
        val curves = view.curves
        val r = Recording(curves)
        for (i in 0 until n) r.add(reading(i * 10_000_000L), DoubleArray(curves.size) { value(i, it) })
        return r
    }

    @Test
    fun timeAtMapsThePlotAreaToTheViewportAndLimitsIt() {
        val vp = TimeViewport(2.0, 6.0)
        assertEquals(2.0, ChartCursor.timeAt(100f, 100f, 400f, vp), 1e-9)
        assertEquals(6.0, ChartCursor.timeAt(500f, 100f, 400f, vp), 1e-9)
        assertEquals(4.0, ChartCursor.timeAt(300f, 100f, 400f, vp), 1e-9)
        assertEquals("left of the plot", 2.0, ChartCursor.timeAt(20f, 100f, 400f, vp), 1e-9)
        assertEquals("right of the plot", 6.0, ChartCursor.timeAt(900f, 100f, 400f, vp), 1e-9)
        // zoomed: 0.2 s over 400 px
        assertEquals(10.05, ChartCursor.timeAt(200f, 100f, 400f, TimeViewport(10.0, 10.2)), 1e-9)
        assertEquals(300f, ChartCursor.xOf(4.0, 100f, 400f, vp), 1e-3f)
    }

    @Test
    fun indexRoundsAndStaysInsideTheSamples() {
        assertEquals(12, ChartCursor.index(0.124, 100.0, 50))
        assertEquals(13, ChartCursor.index(0.125, 100.0, 50))
        assertEquals(0, ChartCursor.index(-1.0, 100.0, 50))
        assertEquals(49, ChartCursor.index(7.0, 100.0, 50))
    }

    @Test
    fun nearMeansAtMostTheToleranceBesideTheLine() {
        assertTrue(ChartCursor.isNear(124f, 100f, 24f))
        assertTrue(ChartCursor.isNear(76f, 100f, 24f))
        assertFalse(ChartCursor.isNear(125f, 100f, 24f))
    }

    @Test
    fun boxRightOfTheLineElseLeftElseInsideTheArea() {
        assertEquals("right", 304f, ChartCursor.boxLeft(300f, 100f, 0f, 500f, 4f), 1e-3f)
        assertEquals("left at the right edge", 346f, ChartCursor.boxLeft(450f, 100f, 0f, 500f, 4f), 1e-3f)
        assertEquals("neither fits: at the right edge", 240f, ChartCursor.boxLeft(250f, 260f, 0f, 500f, 4f), 1e-3f)
        assertEquals("wider than the area: at the left edge", 0f, ChartCursor.boxLeft(250f, 600f, 0f, 500f, 4f), 1e-3f)
    }

    @Test
    fun boxMovesBelowTheYTitleOnlyWhenItOverlapsIt() {
        assertEquals(10f + 20f + 4f, ChartCursor.boxTop(80f, 10f, 120f, 20f, 4f), 1e-3f)
        assertEquals(14f, ChartCursor.boxTop(130f, 10f, 120f, 20f, 4f), 1e-3f)
    }

    @Test
    fun defaultRowsForTheVisibleCurvesWithSignAndUnit() {
        val r = recording(View.DEFAULT, 200) { i, k -> if (i == 123) listOf(0.123, -0.98, -0.001, 0.994)[k] else 0.0 }
        val all = ChartCursor.rows(1.234, r, 100.0, setOf(Curve.AX, Curve.AY, Curve.AZ, Curve.ARES), View.DEFAULT, emptyList(), names)
        assertEquals(
            listOf(
                ChartCursor.Row(null, "t", "1,230 s"),
                ChartCursor.Row(Curve.AX, "X", "+0,12 g"),
                ChartCursor.Row(Curve.AY, "Y", "-0,98 g"),
                ChartCursor.Row(Curve.AZ, "Z", "+0,00 g"),
                ChartCursor.Row(Curve.ARES, "XYZ", "0,99 g"),
            ),
            all,
        )
        val two = ChartCursor.rows(1.234, r, 100.0, setOf(Curve.AX, Curve.ARES), View.DEFAULT, emptyList(), names)
        assertEquals(listOf("t", "X", "XYZ"), two.map { it.name })
    }

    @Test
    fun barbellAndJumpRows() {
        val v = recording(View.BARBELL, 100) { _, _ -> 1.954 }
        assertEquals(
            listOf(ChartCursor.Row(null, "t", "0,500 s"), ChartCursor.Row(Curve.V, "v", "+1,95 m/s")),
            ChartCursor.rows(0.5, v, 100.0, setOf(Curve.V), View.BARBELL, emptyList(), names),
        )
        // Reaktivsprung: |a| is recorded but not in the box; no jump → no phase row
        val s = recording(View.JUMP, 100) { _, k -> if (k == 0) 1.0 else 17.96 }
        assertEquals(
            listOf(ChartCursor.Row(null, "t", "0,500 s"), ChartCursor.Row(Curve.S, "Z", "18,0 cm")),
            ChartCursor.rows(0.5, s, 100.0, setOf(Curve.S), View.JUMP, emptyList(), names),
        )
    }

    @Test
    fun jumpPhaseRowsAndNoValueInTheDropPhase() {
        val s = recording(View.JUMP, 400) { _, k -> if (k == 0) 1.0 else 5.0 }
        val jump = JumpDetector.Jump(2, 1.0, 1.2, 1.6)
        fun rows(t: Double) = ChartCursor.rows(t, s, 100.0, setOf(Curve.S), View.JUMP, listOf(jump), names)
        assertEquals(
            listOf(
                ChartCursor.Row(null, "t", "0,900 s"),
                ChartCursor.Row(Curve.S, "Z", ChartCursor.NO_VALUE),
                ChartCursor.Row(null, "Sprung 2 · Niedersprung", ""),
            ),
            rows(0.9),
        )
        assertEquals(ChartCursor.Row(null, "Sprung 2 · Kontakt", "120 / 200 ms"), rows(1.12).last())
        assertEquals(ChartCursor.Row(null, "Sprung 2 · Flug", "0 / 400 ms"), rows(1.2).last())
        assertEquals(ChartCursor.Row(null, "Sprung 2 · Flug", "400 / 400 ms"), rows(1.6).last())
        assertEquals(ChartCursor.Row(Curve.S, "Z", "5,0 cm"), rows(1.3)[1])
        assertEquals("after the jump: no phase row", 2, rows(2.0).size)
    }

    // ------------------------------------------------------------------ Story 72: power

    @Test
    fun powerInWholeWattsWithSign() {
        assertEquals("+1234 W", ChartCursor.format(Curve.P, 1234.4))
        assertEquals("+0 W", ChartCursor.format(Curve.P, -0.4))
        assertEquals("+0 W", ChartCursor.format(Curve.P, -0.0))
        assertEquals("-851 W", ChartCursor.format(Curve.P, -850.6))
    }

    @Test
    fun barbellRowShowsTheSelectedCurveOnly() {
        // v, f, P = 1,5 m/s, 12 m/s², 720 W
        val r = recording(View.BARBELL, 100) { _, k -> listOf(1.5, 12.0, 720.0)[k] }
        assertEquals(
            listOf(ChartCursor.Row(null, "t", "0,500 s"), ChartCursor.Row(Curve.P, "P", "+720 W")),
            ChartCursor.rows(0.5, r, 100.0, setOf(Curve.P), View.BARBELL, emptyList(), names),
        )
    }
}
