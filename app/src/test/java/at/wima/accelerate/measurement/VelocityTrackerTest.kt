package at.wima.accelerate.measurement

import at.wima.accelerate.measurement.VelocityTracker.Event
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.cos
import kotlin.math.sin

class VelocityTrackerTest {

    private val rate = 100
    private val g = VelocityTracker.STANDARD_GRAVITY

    /** Sensor flat (u = up = sensor Z): a = (ax, 0, az) in g, angular velocity [w] about X. */
    private fun flat(az: Double, ax: Double = 0.0, w: Double = 0.0) = reading(0L, ax = ax, az = az, wx = w)

    private fun VelocityTracker.feed(n: Int, r: () -> at.wima.accelerate.sensor.SensorReading): List<VelocityTracker.Step> =
        List(n) { next(r()) }

    @Test
    fun restGivesZero() {
        val t = VelocityTracker(rate)
        val steps = t.feed(100) { flat(1.0) }
        assertTrue(steps.all { it.v == 0.0 })
        assertEquals(1, t.restCount)
        assertEquals(25, t.restSamples)
    }

    @Test
    fun beforeTheFirstRestVelocityIsZero() {
        val t = VelocityTracker(rate)
        // Moving the whole time: 1.3 g is no rest
        val steps = t.feed(200) { flat(1.3) }
        assertTrue(steps.all { it.v == 0.0 })
        assertEquals(0, t.restCount)
    }

    @Test
    fun constantAccelerationGivesLinearVelocity() {
        val t = VelocityTracker(rate)
        t.feed(50) { flat(1.0) }
        val steps = t.feed(20) { flat(1.2) }
        for ((k, s) in steps.withIndex()) assertEquals("k=$k", (k + 1) * 0.2 * g / rate, s.v, 1e-9)
    }

    @Test
    fun gravityOtherThanOneGInRestGivesNoDrift() {
        val t = VelocityTracker(rate)
        t.feed(50) { flat(1.05) }
        // Same acceleration, but turning fast: no rest, and a·u − g_rest = 0
        val steps = t.feed(100) { flat(1.05, w = 150.0) }
        assertTrue(steps.all { kotlin.math.abs(it.v) < 1e-12 })
    }

    @Test
    fun restShorterThanTheMinimumIsNoRest() {
        val t = VelocityTracker(rate)
        t.feed(24) { flat(1.0) }
        t.next(flat(1.5))
        assertEquals(0, t.restCount)
        t.feed(25) { flat(1.0) }
        assertEquals(1, t.restCount)
    }

    @Test
    fun valuesBeforeTheConfirmationKeepTheirIntegratedValue() {
        val t = VelocityTracker(rate)
        t.feed(50) { flat(1.0) }
        val up = t.feed(10) { flat(1.5) }.last().v
        assertEquals(10 * 0.5 * g / rate, up, 1e-9)
        // Calm but 0.95 g: the first 24 values still integrate (−0.05 g each), the 25th confirms the rest
        val calm = t.feed(25) { flat(0.95) }
        for (k in 0 until 24) assertEquals("k=$k", up - (k + 1) * 0.05 * g / rate, calm[k].v, 1e-9)
        assertEquals(0.0, calm[24].v, 0.0)
    }

    @Test
    fun shortRestBetweenTwoMovementsResetsTheVelocity() {
        val t = VelocityTracker(rate)
        t.feed(50) { flat(1.0) }
        t.feed(20) { flat(1.3) }
        val rest = t.feed(30) { flat(1.0) }
        assertEquals(0.0, rest.last().v, 0.0)
        assertEquals(2, t.restCount)
        // The second movement starts from 0 with g_rest of the short rest
        val second = t.feed(5) { flat(1.3) }
        assertEquals(5 * 0.3 * g / rate, second.last().v, 1e-9)
    }

    @Test
    fun restEndReportsDurationGravityAndAttitude() {
        val t = VelocityTracker(rate)
        t.feed(40) { flat(1.02) }
        val end = t.next(flat(1.5)).events.single() as Event.RestEnd
        assertEquals(0.40, end.durationS, 1e-9)
        assertEquals(1.02, end.gravityG, 1e-12)
        assertEquals(0.0, end.attitudeDeg, 1e-6)
    }

    @Test
    fun attitudeAboveTheLimitIsUncertainBelowIsNot() {
        val small = VelocityTracker(rate)
        val r5 = Math.toRadians(5.0)
        val ok = small.feed(50) { flat(cos(r5), ax = sin(r5)) }
        assertTrue(ok.none { s -> s.events.any { it is Event.AttitudeChanged } })
        assertFalse(small.attitudeUncertain)

        val big = VelocityTracker(rate)
        val r20 = Math.toRadians(20.0)
        val events = big.feed(50) { flat(cos(r20), ax = sin(r20)) }.flatMap { it.events }
        val changed = events.filterIsInstance<Event.AttitudeChanged>().single()
        assertTrue(changed.uncertain)
        assertEquals(20.0, changed.angleDeg, 1e-6)
        assertTrue(big.attitudeUncertain)
    }

    @Test
    fun attitudeRecoveringInARunningRestClearsTheWarning() {
        val t = VelocityTracker(rate)
        val r30 = Math.toRadians(30.0)
        t.feed(40) { flat(cos(r30), ax = sin(r30)) }
        assertTrue(t.attitudeUncertain)
        // The sensor catches itself while lying still: same rest, attitude now right
        val events = t.feed(40) { flat(1.0) }.flatMap { it.events }
        val back = events.filterIsInstance<Event.AttitudeChanged>().single()
        assertFalse(back.uncertain)
        assertEquals(1, t.restCount)
        assertFalse(t.attitudeUncertain)
    }
}
