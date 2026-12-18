package at.wima.accelerate.measurement

import at.wima.accelerate.sensor.Sample
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class RecordingTest {

    private val ms = 1_000_000L
    private val t0 = 5_000_000_000L

    private fun rec(arrivalsMs: List<Long>, value: (Int) -> Double = { 0.0 }): Recording {
        val r = Recording()
        arrivalsMs.forEachIndexed { i, a -> r.add(reading(t0 + a * ms), Sample(0L, value(i), 0.0, 1.0)) }
        return r
    }

    @Test
    fun rateFromEvenArrivals() {
        val r = rec((0..100).map { it * 100L })
        assertEquals(10.0, r.rateHz()!!, 1e-9)
        assertEquals(10.0, r.durationS()!!, 1e-9)
        assertEquals(0.0, r.maxIndexVsArrivalMs()!!, 1e-6)
    }

    @Test
    fun rateWithJitterIsAboutTen() {
        // ±50 ms jitter inside, first and last on time
        val arrivals = (0..100).map { i -> i * 100L + if (i in 1..99) (if (i % 2 == 0) 50L else -50L) else 0L }
        val r = rec(arrivals)
        assertEquals(10.0, r.rateHz()!!, 1e-9)
        assertEquals(50.0, r.maxIndexVsArrivalMs()!!, 1e-6)
    }

    @Test
    fun bundledArrivalsDoNotChangeIndexTimes() {
        // samples 4, 5, 6 arrive together at 600 ms
        val arrivals = (0..10).map { i -> if (i in 4..6) 600L else i * 100L }
        val r = rec(arrivals)
        assertEquals(10.0, r.rateHz()!!, 1e-9)
        assertEquals(0.5, 5 / r.rateHz()!!, 1e-9) // t_5 = 0.5 s from the index, not 0.6 s
        assertEquals(200.0, r.maxIndexVsArrivalMs()!!, 1e-6) // sample 4: arrival 600 vs index 400
    }

    @Test
    fun oneDelayedSampleShowsItsDelay() {
        val arrivals = (0..20).map { i -> if (i == 10) 1080L else i * 100L }
        assertEquals(80.0, rec(arrivals).maxIndexVsArrivalMs()!!, 1e-6)
    }

    @Test
    fun noRateWithFewerThanTwoSamples() {
        val empty = Recording()
        assertNull(empty.rateHz())
        assertNull(empty.durationS())
        assertNull(empty.maxIndexVsArrivalMs())
        assertNull(empty.min(Curve.AX))
        val one = rec(listOf(0L))
        assertEquals(1, one.size)
        assertNull(one.rateHz())
        assertNull(one.durationS())
    }

    @Test
    fun runningMinMaxPerCurve() {
        val r = rec((0..4).map { it * 100L }) { listOf(0.1, -0.5, 0.3, 2.0, 0.0)[it] }
        assertEquals(-0.5, r.min(Curve.AX)!!, 1e-12)
        assertEquals(2.0, r.max(Curve.AX)!!, 1e-12)
        assertEquals(1.0, r.min(Curve.AZ)!!, 1e-12)
        assertEquals(1.0, r.max(Curve.AZ)!!, 1e-12)
        // aRes of (2, 0, 1)
        assertEquals(Math.sqrt(5.0), r.max(Curve.ARES)!!, 1e-12)
    }

    @Test
    fun growsBeyondInitialCapacity() {
        val n = Recording.INITIAL_CAPACITY * 3 + 7
        val r = rec((0 until n).map { it * 100L }) { it.toDouble() }
        assertEquals(n, r.size)
        assertEquals((n - 1).toDouble(), r.value(Curve.AX, n - 1), 1e-12)
    }

    @Test
    fun barbellRecordingHoldsTheVelocity() {
        val r = Recording(View.BARBELL.curves)
        // Story 72: v, f, P
        assertEquals(listOf(Curve.V, Curve.F, Curve.P), r.curves)
        r.add(reading(0L), doubleArrayOf(0.5, 9.8, 196.0))
        r.add(reading(100_000_000L), doubleArrayOf(-0.3, 9.8, -117.6))
        assertEquals(-0.3, r.value(Curve.V, 1), 1e-12)
        assertEquals(-0.3, r.min(Curve.V)!!, 1e-12)
        assertEquals(0.5, r.max(Curve.V)!!, 1e-12)
        assertEquals(10.0, r.rateHz()!!, 1e-9)
    }

    @Test
    fun defaultRecordingHasTheFourDefaultCurves() {
        assertEquals(listOf(Curve.AX, Curve.AY, Curve.AZ, Curve.ARES), Recording().curves)
        assertEquals(emptyList<Curve>(), View.RAW.curves)
    }

    @Test(expected = IllegalArgumentException::class)
    fun curveOfAnotherViewIsRefused() {
        val r = rec(listOf(0L, 100L))
        r.value(Curve.V, 0)
    }

    @Test
    fun valueOutsideSizeIsRefused() {
        // 2 samples, capacity INITIAL_CAPACITY: index 2 lies inside the array but outside the measurement
        val r = rec(listOf(0L, 100L))
        for (i in listOf(r.size, -1)) {
            try {
                r.value(Curve.AX, i)
                fail("index $i was accepted")
            } catch (e: IllegalArgumentException) {
                assertTrue(e.message, e.message!!.contains("index $i") && e.message!!.contains("size 2"))
            }
        }
    }

    @Test(expected = IllegalArgumentException::class)
    fun wrongNumberOfValuesIsRefused() {
        Recording(View.BARBELL.curves).add(reading(0L), doubleArrayOf(1.0, 2.0))
    }

    @Test
    fun rateAndDurationAt50And200Hz() {
        for ((hz, stepNanos) in listOf(50 to 20_000_000L, 200 to 5_000_000L)) {
            val r = Recording()
            for (i in 0 until hz * 10) r.add(reading(i * stepNanos), Sample(i * stepNanos, 0.0, 0.0, 1.0))
            assertEquals(hz.toDouble(), r.rateHz()!!, 1e-6)
            assertEquals((hz * 10 - 1).toDouble() / hz, r.durationS()!!, 1e-9)
        }
    }

    // ------------------------------------------------------------------ Story 50: raw values

    @Test
    fun rawValuesKeepOrderAndBelongToTheirCurveValues() {
        val r = Recording(View.BARBELL.curves)
        for (i in 0 until 5) {
            val v = i.toDouble()
            r.add(
                reading(i * 20 * ms, 0.1 * v, -0.2 * v, 1.0 + v, 1.5 * v, -2.5 * v, 3.5 * v, 10.0 + v, -20.0 - v, 179.5 - v),
                doubleArrayOf(v, 0.0, 0.0),
            )
        }
        assertEquals(5, r.size)
        for (i in 0 until 5) {
            val v = i.toDouble()
            val expected = listOf(0.1 * v, -0.2 * v, 1.0 + v, 1.5 * v, -2.5 * v, 3.5 * v, 10.0 + v, -20.0 - v, 179.5 - v)
            for (k in 0 until Recording.RAW_COUNT) assertEquals("i=$i k=$k", expected[k], r.raw(i, k), 1e-4)
            assertEquals(v, r.value(Curve.V, i), 1e-12)
            assertEquals(i * 20 * ms, r.arrivalNanos(i))
        }
    }

    @Test
    fun defaultRecordingKeepsRawAccelerationNotTheShownOne() {
        val r = Recording()
        // shown = calibrated (here: different numbers), raw stays as the sensor sent it
        r.add(reading(0L, ax = 0.5, ay = 0.0, az = 1.0), Sample(0L, 0.0, 0.0, 0.1))
        assertEquals(0.5, r.raw(0, 0), 1e-6)
        assertEquals(1.0, r.raw(0, 2), 1e-6)
        assertEquals(0.0, r.value(Curve.AX, 0), 1e-12)
        assertEquals(0.1, r.value(Curve.AZ, 0), 1e-12)
    }

    @Test
    fun rawValuesSurviveGrowing() {
        val n = Recording.INITIAL_CAPACITY * 2 + 3
        val r = Recording(View.BARBELL.curves)
        for (i in 0 until n) r.add(reading(i * ms, yaw = (i % 360).toDouble()), doubleArrayOf(0.0, 0.0, 0.0))
        assertEquals(n, r.size)
        for (i in listOf(0, Recording.INITIAL_CAPACITY - 1, Recording.INITIAL_CAPACITY, n - 1)) {
            assertEquals((i % 360).toDouble(), r.raw(i, 8), 1e-4)
        }
    }

    @Test(expected = IllegalArgumentException::class)
    fun rawIndexOutsideIsRefused() {
        rec(listOf(0L)).raw(0, Recording.RAW_COUNT)
    }

    // ------------------------------------------------------------------ Story 72: P with another weight

    @Test
    fun withValuesReplacesOnlyThatCurve() {
        val r = Recording(View.BARBELL.curves)
        val n = Recording.INITIAL_CAPACITY + 5
        for (i in 0 until n) {
            r.add(reading(i * 10 * ms, ax = 0.01 * i, yaw = i.toDouble()), doubleArrayOf(0.1 * i, 9.0 + i, 1000.0 * i))
        }
        val p = DoubleArray(n) { 50.0 * it - 10.0 }
        val copy = r.withValues(Curve.P, p)
        assertEquals(n, copy.size)
        for (i in 0 until n) {
            assertEquals(p[i], copy.value(Curve.P, i), 0.0)
            assertEquals(java.lang.Double.doubleToRawLongBits(r.value(Curve.V, i)), java.lang.Double.doubleToRawLongBits(copy.value(Curve.V, i)))
            assertEquals(java.lang.Double.doubleToRawLongBits(r.value(Curve.F, i)), java.lang.Double.doubleToRawLongBits(copy.value(Curve.F, i)))
            for (k in 0 until Recording.RAW_COUNT) assertEquals(r.raw(i, k), copy.raw(i, k), 0.0)
            assertEquals(r.arrivalNanos(i), copy.arrivalNanos(i))
        }
        // min/max exact anew, also smaller than before
        assertEquals(-10.0, copy.min(Curve.P)!!, 0.0)
        assertEquals(50.0 * (n - 1) - 10.0, copy.max(Curve.P)!!, 0.0)
        assertEquals(r.rateHz(), copy.rateHz())
        // the original is unchanged
        assertEquals(1000.0 * (n - 1), r.max(Curve.P)!!, 0.0)
        assertEquals(1000.0, r.value(Curve.P, 1), 0.0)
    }

    @Test(expected = IllegalArgumentException::class)
    fun withValuesOfWrongLengthIsRefused() {
        val r = Recording(View.BARBELL.curves)
        r.add(reading(0L), doubleArrayOf(0.0, 0.0, 0.0))
        r.withValues(Curve.P, DoubleArray(2))
    }
}
