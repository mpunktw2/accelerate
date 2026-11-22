package at.wima.accelerate.sensor

import at.wima.accelerate.sensor.CalibrationTestData.FLAT_G
import at.wima.accelerate.sensor.CalibrationTestData.S
import at.wima.accelerate.sensor.CalibrationTestData.T0
import at.wima.accelerate.sensor.CalibrationTestData.push
import at.wima.accelerate.sensor.CalibrationTestData.rejection
import at.wima.accelerate.sensor.CalibrationTestData.run
import at.wima.accelerate.sensor.CalibrationTestData.success
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

class CalibrationCalculatorTest {

    private val tol = 0.02
    private val forward = Vec3(1.0, 0.0, 0.0)

    private fun assertVec(expected: Vec3, actual: Vec3, tolerance: Double = tol) {
        assertTrue("expected ${expected.format()} but was ${actual.format()}", (expected - actual).length < tolerance)
    }

    private fun calibrate(step: CalibrationProcedure.Step) = success(step).calibration(1L)

    /** Gravity vector of a sensor tilted 30° about x, then 45° about z. */
    private val tiltedG: Vec3 = tilted()

    private fun tilted(): Vec3 {
        val ax = Math.toRadians(30.0)
        val az = Math.toRadians(45.0)
        val r = Vec3(0.0, -sin(ax), cos(ax))
        return Vec3(r.x * cos(az) - r.y * sin(az), r.x * sin(az) + r.y * cos(az), r.z)
    }

    // ------------------------------------------------------------------ 1, 2: flat and tilted

    @Test
    fun flatSensorPushForward() {
        val (_, step) = run(10.0, { _, _ -> FLAT_G }, push(FLAT_G, forward))
        val c = calibrate(step)
        assertVec(Vec3(0.0, 0.0, 1.0), c.zAxis)
        assertVec(Vec3(1.0, 0.0, 0.0), c.xAxis)
        assertVec(Vec3(0.0, 1.0, 0.0), c.yAxis)
        assertEquals(1.0, c.gravityG, tol)
        assertNull(c.validate())
    }

    @Test
    fun tiltedSensorPushInHorizontalDirection() {
        val horizontal = (tiltedG cross Vec3(0.0, 0.0, 1.0)).let { it / it.length }
        val (_, step) = run(10.0, { _, _ -> tiltedG }, push(tiltedG, horizontal))
        val c = calibrate(step)
        assertVec(tiltedG, c.zAxis)
        assertVec(horizontal, c.xAxis)
        assertNull("axes must be orthonormal and right-handed", c.validate())
    }

    // ------------------------------------------------------------------ 3: braking stronger than accelerating

    @Test
    fun strongerBrakingKeepsDirectionForward() {
        val move: (Double) -> Vec3 = { t ->
            when {
                t < 0.4 -> FLAT_G + forward * 0.3
                t < 0.6 -> FLAT_G + forward * -0.8
                else -> FLAT_G
            }
        }
        val (_, step) = run(10.0, { _, _ -> FLAT_G }, move)
        val c = calibrate(step)
        assertTrue("X' must point forward, was ${c.xAxis.format()}", c.xAxis.x > 0.99)
    }

    // ------------------------------------------------------------------ 4: shaking while still

    @Test
    fun shakingWhileStillIsRejected() {
        // one still sample (t = 3.5 s, inside the still phase) 0.15 g off
        val still: (Int, Double) -> Vec3 = { _, t -> if (abs(t - 3.5) < 1e-6) FLAT_G + forward * 0.15 else FLAT_G }
        val (_, step) = run(10.0, still, push(FLAT_G, forward))
        val r = rejection(step)
        assertEquals("still_moved", r.key)
        assertEquals("Zu viel Bewegung – bitte still halten", r.textDe)
    }

    @Test
    fun smallDeviationWhileStillIsAccepted() {
        val still: (Int, Double) -> Vec3 = { _, t -> if (abs(t - 3.5) < 1e-6) FLAT_G + forward * 0.08 else FLAT_G }
        val (_, step) = run(10.0, still, push(FLAT_G, forward))
        success(step)
    }

    // ------------------------------------------------------------------ 5, 6: no movement, only vertical

    @Test
    fun noMovementIsRejectedAfterTimeout() {
        val (_, step) = run(10.0, { _, _ -> FLAT_G }, { FLAT_G }, moveDurationS = 6.0)
        val r = rejection(step)
        assertEquals("no_movement", r.key)
        assertEquals("Keine Bewegung erkannt", r.textDe)
    }

    @Test
    fun onlyVerticalMovementIsRejected() {
        val (_, step) = run(10.0, { _, _ -> FLAT_G }, push(FLAT_G, Vec3(0.0, 0.0, 1.0), 0.5))
        val r = rejection(step)
        assertEquals("movement_weak", r.key)
        assertEquals("Kalibrierung: zu schwach – zügig ≥ 30 cm schieben", r.messageDe)
    }

    // ------------------------------------------------------------------ Story 47, addendum 3: message fits the line

    /** Characters the one-line message shows on the S20 before it is cut with "…" (measured 22.11.2026). */
    private val visibleChars = 52

    @Test
    fun movementMessagesFitTheMessageLine() {
        val weak = rejection(run(10.0, { _, _ -> FLAT_G }, push(FLAT_G, Vec3(0.0, 0.0, 1.0), 0.5)).second)
        val vertical = CalibrationCalculator.evaluateMovement(
            Vec3(0.0063, 0.1515, 1.0019), 1.21,
            listOf(
                Sample(T0, 0.291, -0.151, 1.512),
                Sample(T0 + S / 10, -0.045, -0.071, 1.341),
                Sample(T0 + S / 5, -0.020, 0.252, 0.904),
            ),
        ).rejection!!
        for (r in listOf(weak, vertical)) {
            assertTrue("${r.key}: \"${r.messageDe}\" has ${r.messageDe.length} chars", r.messageDe.length <= visibleChars)
        }
        assertTrue(weak.messageDe.endsWith("schieben"))
        assertTrue(vertical.messageDe.endsWith("schieben"))
    }

    // ------------------------------------------------------------------ N1: more vertical than horizontal

    @Test
    fun liftWithSlightHorizontalPartIsRejected() {
        // real values from the axis test 17.11.2026 (step g): still g and the 3 window samples
        val g = Vec3(0.0063, 0.1515, 1.0019)
        val window = listOf(
            Sample(T0, 0.291, -0.151, 1.512),
            Sample(T0 + S / 10, -0.045, -0.071, 1.341),
            Sample(T0 + S / 5, -0.020, 0.252, 0.904),
        )
        val ev = CalibrationCalculator.evaluateMovement(g, 1.21, window)
        assertEquals("movement_vertical", ev.rejection?.key)
        assertEquals("Kalibrierung: zu senkrecht – flach schieben", ev.rejection?.messageDe)
        assertEquals(0.19, ev.meanHorizontalG, 0.005)
        assertEquals(0.227, ev.meanVerticalG, 0.005)
    }

    @Test
    fun fastHorizontalPushWithSmallVerticalPartIsAccepted() {
        val (_, step) = run(10.0, { _, _ -> FLAT_G }, push(FLAT_G, Vec3(0.3, 0.0, 0.05) / 0.3, 0.3))
        val c = calibrate(step)
        assertTrue(c.xAxis.x > 0.99)
    }

    @Test
    fun horizontalJustStrongerThanVerticalIsAccepted() {
        val window = (0..2).map { Sample(T0 + it * S / 10, 0.20, 0.0, 1.0 + 0.19) }
        val ev = CalibrationCalculator.evaluateMovement(FLAT_G, 1.0, window)
        assertNull(ev.rejection)
        assertEquals(0.19, ev.meanVerticalG, 1e-9)
    }

    // ------------------------------------------------------------------ 7: implausible gravity

    @Test
    fun gravityTooLowOrTooHighIsRejected() {
        for ((g, text) in listOf(0.7 to "Schwerkraft unplausibel (0,70 g)", 1.3 to "Schwerkraft unplausibel (1,30 g)")) {
            val gv = Vec3(0.0, 0.0, g)
            val (_, step) = run(10.0, { _, _ -> gv }, push(gv, forward), withNoise = false)
            val r = rejection(step)
            assertEquals("gravity_implausible", r.key)
            assertEquals(text, r.textDe)
        }
    }

    @Test
    fun gravityJustInsideLimitsIsAccepted() {
        for (g in listOf(0.801, 1.199)) {
            val gv = Vec3(0.0, 0.0, g)
            val (_, step) = run(10.0, { _, _ -> gv }, push(gv, forward))
            assertEquals(g, calibrate(step).gravityG, 0.005)
        }
    }

    // ------------------------------------------------------------------ 8, 9: too few samples

    @Test
    fun tooFewStillDataIsRejected() {
        val samples = (0..10).map { Sample(T0 + it * S / 10, 0.0, 0.0, 1.0) } // 1.0 s
        val ev = CalibrationCalculator.evaluateStill(samples)
        assertEquals("still_too_few_data", ev.rejection?.key)
        assertEquals("still_too_few_data", CalibrationCalculator.evaluateStill(emptyList()).rejection?.key)
        assertEquals(
            "still_too_few_data",
            CalibrationCalculator.evaluateStill(listOf(Sample(T0, 0.0, 0.0, 1.0))).rejection?.key,
        )
        val enough = (0..15).map { Sample(T0 + it * S / 10, 0.0, 0.0, 1.0) } // 1.5 s
        assertNull(CalibrationCalculator.evaluateStill(enough).rejection)
    }

    @Test
    fun stillWithGapIsRejectedWhenDataTooShort() {
        // samples only during the first 1.0 s of the still phase
        val still: (Int, Double) -> Vec3 = { _, _ -> FLAT_G }
        val p = CalibrationProcedure(T0)
        for (i in 0..10) {
            val ts = T0 + 2 * S + i * S / 10
            p.onSample(Sample(ts, still(i, 0.0).x, 0.0, 1.0))
        }
        val r = rejection(p.onTime(T0 + 5 * S))
        assertEquals("still_too_few_data", r.key)
    }

    @Test
    fun windowWithOneSampleIsRejected() {
        val ev = CalibrationCalculator.evaluateMovement(FLAT_G, 0.5, listOf(Sample(T0, 0.3, 0.0, 1.0)))
        assertEquals("window_too_few", ev.rejection?.key)
    }

    // ------------------------------------------------------------------ 10: transformation at rest

    @Test
    fun transformationAtRestIsZero() {
        val horizontal = (tiltedG cross Vec3(0.0, 0.0, 1.0)).let { it / it.length }
        for ((g, dir) in listOf(FLAT_G to forward, tiltedG to horizontal)) {
            val (_, step) = run(10.0, { _, _ -> g }, push(g, dir))
            val c = calibrate(step)
            val t = c.apply(Sample(0L, g.x, g.y, g.z))
            assertTrue("ax=${t.ax} ay=${t.ay} az=${t.az}", t.aRes < 0.01)
        }
    }

    // ------------------------------------------------------------------ 11: rate independence

    @Test
    fun sameResultAt10HzAnd100Hz() {
        val horizontal = (tiltedG cross Vec3(0.0, 0.0, 1.0)).let { it / it.length }
        val c10 = calibrate(run(10.0, { _, _ -> tiltedG }, push(tiltedG, horizontal)).second)
        val c100 = calibrate(run(100.0, { _, _ -> tiltedG }, push(tiltedG, horizontal)).second)
        assertVec(c10.xAxis, c100.xAxis)
        assertVec(c10.yAxis, c100.yAxis)
        assertVec(c10.zAxis, c100.zAxis)
        assertEquals(c10.gravityG, c100.gravityG, tol)

        // and the same rejection at both rates
        for (rate in listOf(10.0, 50.0, 100.0, 200.0)) {
            val (_, step) = run(rate, { _, _ -> FLAT_G }, { FLAT_G }, moveDurationS = 6.0)
            assertEquals("no_movement", rejection(step).key)
        }
    }

    // ------------------------------------------------------------------ 12: signs (V5)

    @Test
    fun signsForwardLeftUp() {
        val c = calibrate(run(10.0, { _, _ -> FLAT_G }, push(FLAT_G, forward)).second)
        val fwd = c.apply(Sample(0L, 0.3, 0.0, 1.0))
        val brake = c.apply(Sample(0L, -0.8, 0.0, 1.0))
        val left = c.apply(Sample(0L, 0.0, 0.3, 1.0))
        val up = c.apply(Sample(0L, 0.0, 0.0, 1.3))
        assertEquals(0.3, fwd.ax, tol)
        assertEquals(-0.8, brake.ax, tol)
        assertEquals(0.3, left.ay, tol)
        assertEquals(0.3, up.az, tol)
        assertEquals(0.0, fwd.ay, tol)
        assertEquals(0.0, fwd.az, tol)
    }

    @Test
    fun sameResultAt50And200Hz() {
        val horizontal = (tiltedG cross Vec3(0.0, 0.0, 1.0)).let { it / it.length }
        val c10 = calibrate(run(10.0, { _, _ -> tiltedG }, push(tiltedG, horizontal)).second)
        for (rate in listOf(50.0, 200.0)) {
            val c = calibrate(run(rate, { _, _ -> tiltedG }, push(tiltedG, horizontal)).second)
            assertVec(c10.xAxis, c.xAxis)
            assertVec(c10.yAxis, c.yAxis)
            assertVec(c10.zAxis, c.zAxis)
            assertEquals(c10.gravityG, c.gravityG, tol)
        }
    }
}
