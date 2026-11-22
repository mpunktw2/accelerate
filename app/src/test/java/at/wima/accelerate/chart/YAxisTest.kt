package at.wima.accelerate.chart

import at.wima.accelerate.measurement.Curve
import at.wima.accelerate.measurement.Recording
import at.wima.accelerate.measurement.reading
import at.wima.accelerate.sensor.Sample
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class YAxisTest {

    private val eps = 1e-9

    private fun rec(vararg ax: Double): Recording {
        val r = Recording()
        ax.forEachIndexed { i, v -> r.add(reading(i * 100_000_000L), Sample(0L, v, 0.0, 0.0)) }
        return r
    }

    @Test
    fun tenPercentMargin() {
        val r = YAxis.forData(-1.0, 4.0)
        assertEquals(-1.5, r.min, eps)
        assertEquals(4.5, r.max, eps)
    }

    @Test
    fun smallRangeExtendedSymmetricallyToTwoG() {
        val rest = YAxis.forData(-0.02, 0.02)
        assertEquals(-1.0, rest.min, eps)
        assertEquals(1.0, rest.max, eps)
        val offset = YAxis.forData(0.5, 1.5)
        assertEquals(0.0, offset.min, eps)
        assertEquals(2.0, offset.max, eps)
    }

    @Test
    fun liveOnlyGrows() {
        val y = YAxis()
        val r = rec(0.0, 3.0)
        y.grow(r, setOf(Curve.AX))
        val big = y.range
        assertEquals(-0.3, big.min, eps)
        assertEquals(3.3, big.max, eps)
        // a recording with smaller values must not shrink the live range
        y.grow(rec(0.5, 2.0), setOf(Curve.AX)) // required 0.25 … 2.25 lies inside
        assertEquals(big, y.range)
        // larger values extend it
        y.grow(rec(-5.0, 3.0), setOf(Curve.AX))
        assertEquals(-5.8, y.range.min, eps)
    }

    @Test
    fun toggleRecomputesAndMayShrink() {
        val y = YAxis()
        val r = rec(0.0, 3.0) // ax 0…3, ay/az 0
        y.grow(r, setOf(Curve.AX, Curve.AY))
        y.recompute(r, setOf(Curve.AY))
        assertEquals(-1.0, y.range.min, eps)
        assertEquals(1.0, y.range.max, eps)
    }

    @Test
    fun stoppedRangeStaysFixedUntilRecompute() {
        val y = YAxis()
        val r = rec(0.0, 3.0)
        y.recompute(r, setOf(Curve.AX)) // at stop
        val fixed = y.range
        r.add(reading(1_000_000_000L), Sample(0L, 10.0, 0.0, 0.0)) // nothing calls grow after stop
        assertEquals(fixed, y.range)
        y.recompute(r, setOf(Curve.AX)) // toggle after stop
        assertEquals(11.0, y.range.max, eps)
    }

    @Test
    fun noVisibleCurveGivesDefault() {
        val y = YAxis()
        y.grow(rec(0.0, 3.0), setOf(Curve.AX))
        assertFalse(y.isDefault)
        y.recompute(rec(0.0, 3.0), emptySet())
        assertTrue(y.isDefault)
        assertEquals(YAxis.DEFAULT, y.range)
        y.recompute(null, setOf(Curve.AX))
        assertTrue(y.isDefault)
    }
}
