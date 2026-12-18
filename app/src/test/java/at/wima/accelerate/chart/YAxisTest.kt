package at.wima.accelerate.chart

import at.wima.accelerate.measurement.Curve
import at.wima.accelerate.measurement.Recording
import at.wima.accelerate.measurement.View
import at.wima.accelerate.measurement.curves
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

    // ------------------------------------------------------------------ Story 72: power P

    /** Hanteltraining recording with the power values [p] (v and f 0). */
    private fun power(vararg p: Double): Recording {
        val r = Recording(View.BARBELL.curves)
        p.forEachIndexed { i, v -> r.add(reading(i * 100_000_000L), doubleArrayOf(0.0, 0.0, v)) }
        return r
    }

    @Test
    fun powerBottomReachesAtMostAsFarDownAsTheTopIsHigh() {
        // F6, Nachtrag 1: data −7000 … +1700 W → top 1700 + 170 = 1870, bottom −1870 instead of −7870
        val y = YAxis()
        y.recompute(power(-7000.0, 0.0, 1700.0), setOf(Curve.P))
        assertEquals(1870.0, y.range.max, eps)
        assertEquals(-1870.0, y.range.min, eps)
        assertEquals(y.range, YAxis.forPower(-7000.0, 1700.0))
    }

    @Test
    fun powerWithSmallNegativePartKeepsTheMargin() {
        // −100 … 1700: bottom −100 − 180 = −280 lies above −top; top 1700 + 170 (positive part only)
        val r = YAxis.forPower(-100.0, 1700.0)
        assertEquals(-280.0, r.min, eps)
        assertEquals(1870.0, r.max, eps)
    }

    @Test
    fun powerHasAtLeast200W() {
        // 0 … 50 W → top 55, bottom −55, 110 W extended symmetrically to −100 … 100; v keeps its 2 m/s
        val y = YAxis()
        y.recompute(power(0.0, 50.0), setOf(Curve.P))
        assertEquals(-100.0, y.range.min, eps)
        assertEquals(100.0, y.range.max, eps)
        val v = YAxis.required(power(0.0, 50.0), setOf(Curve.V))!!
        assertEquals(-1.0, v.min, eps)
        assertEquals(1.0, v.max, eps)
        // top just above 0, much below: top 11, bottom −11, extended to 200 W
        val low = YAxis.forPower(-3000.0, 10.0)
        assertEquals(100.0, low.max, eps)
        assertEquals(-100.0, low.min, eps)
        // tiny top: −top would be narrower than 200 W → 200 W below the top
        val tiny = YAxis.forPower(-1.0, 0.5)
        assertEquals(200.0, tiny.max - tiny.min, eps)
    }

    @Test
    fun powerOnlyNegativeKeepsTheDataRange() {
        // top ≤ 0: the rule has no meaning, the data range as for every curve
        assertEquals(YAxis.forData(-900.0, -500.0, YAxis.MIN_RANGE_POWER_W), YAxis.forPower(-900.0, -500.0))
    }

    @Test
    fun powerWithoutDataIsMinus500To2000() {
        // F9
        val y = YAxis()
        y.recompute(null, setOf(Curve.P))
        assertTrue(y.isDefault)
        assertEquals(YRange(-500.0, 2000.0), y.range)
        y.recompute(null, setOf(Curve.V))
        assertEquals(YAxis.DEFAULT, y.range)
        y.reset(setOf(Curve.P))
        assertEquals(YAxis.DEFAULT_POWER, y.range)
    }

    @Test
    fun powerLiveOnlyGrowsWithTheSameRule() {
        val y = YAxis()
        y.reset(setOf(Curve.P))
        y.grow(power(0.0, 1000.0), setOf(Curve.P))
        assertEquals(-100.0, y.range.min, eps)
        assertEquals(1100.0, y.range.max, eps)
        // −7000 … 1000: top 1100, bottom −1100 (not −7800)
        y.grow(power(-7000.0, 1000.0), setOf(Curve.P))
        assertEquals(-1100.0, y.range.min, eps)
        assertEquals(1100.0, y.range.max, eps)
        // smaller values do not shrink it
        y.grow(power(0.0, 500.0), setOf(Curve.P))
        assertEquals(-1100.0, y.range.min, eps)
        assertEquals(1100.0, y.range.max, eps)
    }
}
