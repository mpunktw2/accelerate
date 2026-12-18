package at.wima.accelerate.measurement

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Story 72: specific force f and power P = m · f · v ([Power], [VelocityTracker.Step.f]). */
class PowerTest {

    private val rate = 100
    private val g0 = VelocityTracker.STANDARD_GRAVITY
    private val m = 42.5

    /** Sensor flat (u = sensor Z), a = (0, 0, az) in g, angular velocity [w] about X. */
    private fun flat(az: Double, w: Double = 0.0) = reading(0L, az = az, wx = w)

    private fun VelocityTracker.feed(n: Int, r: () -> at.wima.accelerate.sensor.SensorReading) = List(n) { next(r()) }

    @Test
    fun specificForceWithAndBeforeTheRest() {
        assertEquals(g0 * (1.3 - 1.02 + 1.0), Power.specificForce(1.3, 1.02), 1e-12)
        assertEquals(g0 * 1.3, Power.specificForce(1.3, null), 1e-12)
    }

    @Test
    fun powerIsMassTimesForceTimesVelocity() {
        assertEquals(42.5 * 12.0 * 1.5, Power.of(42.5, 12.0, 1.5), 1e-12)
        assertEquals(0.0, Power.of(42.5, 12.0, 0.0), 0.0)
        assertEquals(0.0, Math.abs(Power.of(42.5, -3.0, 0.0)), 0.0) // −0.0 is shown as "+0 W" and "0,0"
    }

    @Test
    fun atRestFIsOneGAndPIsZero() {
        val t = VelocityTracker(rate)
        val steps = t.feed(100) { flat(1.03) }
        // g_rest is known when the rest ends; during the first rest f = g0 · a·u, P = 0 (v = 0)
        assertEquals(g0 * 1.03, steps.last().f, 1e-9)
        assertTrue(steps.all { Power.of(m, it.f, it.v) == 0.0 })
        // first sample after the rest (turning, same a): g_rest = 1.03 → f = g0 · (1.03 − 1.03 + 1)
        assertEquals(g0, t.next(flat(1.03, w = 150.0)).f, 1e-9)
    }

    @Test
    fun beforeTheFirstRestPIsZero() {
        val t = VelocityTracker(rate)
        val steps = t.feed(200) { flat(1.3) }
        assertTrue(steps.all { it.v == 0.0 && Power.of(m, it.f, it.v) == 0.0 })
        assertEquals(g0 * 1.3, steps.last().f, 1e-12)
    }

    @Test
    fun constantAccelerationGivesConstantForceAndGrowingPower() {
        val t = VelocityTracker(rate)
        t.feed(50) { flat(1.0) }
        val steps = t.feed(20) { flat(1.2) }
        for ((k, s) in steps.withIndex()) {
            assertEquals("f k=$k", 1.2 * g0, s.f, 1e-9)
            val v = (k + 1) * 0.2 * g0 / rate
            assertEquals("P k=$k", m * 1.2 * g0 * v, Power.of(m, s.f, s.v), 1e-9)
        }
    }

    @Test
    fun afterSaturationPIsZeroUntilTheNextRest() {
        val t = VelocityTracker(rate)
        t.feed(50) { flat(1.0) }
        t.feed(10) { flat(1.5) }
        // gyro at its limit: v = 0 and therefore P = 0, also afterwards while moving
        val sat = t.feed(5) { flat(1.5, w = 2000.0) } + t.feed(20) { flat(1.5) }
        assertTrue(sat.all { it.v == 0.0 && Power.of(m, it.f, it.v) == 0.0 })
    }
}
