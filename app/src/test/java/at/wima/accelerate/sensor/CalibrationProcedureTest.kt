package at.wima.accelerate.sensor

import at.wima.accelerate.sensor.CalibrationProcedure.Step
import at.wima.accelerate.sensor.CalibrationTestData.FLAT_G
import at.wima.accelerate.sensor.CalibrationTestData.S
import at.wima.accelerate.sensor.CalibrationTestData.T0
import at.wima.accelerate.sensor.CalibrationTestData.rejection
import at.wima.accelerate.sensor.CalibrationTestData.success
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CalibrationProcedureTest {

    private fun at(seconds: Double) = T0 + (seconds * S).toLong()

    private fun sample(seconds: Double, a: Vec3) = Sample(at(seconds), a.x, a.y, a.z)

    @Test
    fun stepsAndCountdownsComeAtTheRightTime() {
        val p = CalibrationProcedure(T0)
        assertEquals(Step.Prepare(2), p.onTime(at(0.0)))
        assertEquals(Step.Prepare(1), p.onTime(at(1.5)))
        assertEquals(Step.Still(3), p.onTime(at(2.0)))
        assertEquals(Step.Still(2), p.onTime(at(3.1)))
        assertEquals(Step.Still(1), p.onTime(at(4.5)))
    }

    @Test
    fun fullRunWithSuccess() {
        val p = CalibrationProcedure(T0)
        var t = 0.0
        while (t < 5.0) {
            p.onSample(sample(t, FLAT_G))
            p.onTime(at(t))
            t += 0.1
        }
        assertEquals(Step.Move(5), p.onTime(at(5.0)))
        p.onSample(sample(5.5, FLAT_G))
        // push forward from 6.0 s
        for (k in 0..5) p.onSample(sample(6.0 + k * 0.1, FLAT_G + Vec3(0.3, 0.0, 0.0)))
        val c = success(p.step()).calibration(42L)
        assertTrue(c.xAxis.x > 0.99)
        assertEquals(42L, c.calibratedAtMillis)
        val log = p.drainLog()
        assertTrue(log.toString(), log.any { it.startsWith("CALIB still ") && it.endsWith("result=ok") })
        assertTrue(log.toString(), log.any { it.startsWith("CALIB move ") && it.contains("onset_s=1.00") && it.contains("mean_v=") })
    }

    @Test
    fun samplesDuringPrepareAreDropped() {
        val p = CalibrationProcedure(T0)
        // wild movement during prepare must not count for the still phase
        for (k in 0..19) p.onSample(sample(k * 0.1, Vec3(2.0, -1.0, 0.0)))
        for (k in 0..29) p.onSample(sample(2.0 + k * 0.1, FLAT_G))
        assertEquals(Step.Move(5), p.onTime(at(5.0)))
        val log = p.drainLog()
        assertTrue(log.toString(), log.contains("CALIB prepare done dropped_samples=20"))
    }

    @Test
    fun noSamplesAfterMovePromptEndsByTimeAlone() {
        val p = CalibrationProcedure(T0)
        for (k in 0..29) p.onSample(sample(2.0 + k * 0.1, FLAT_G))
        assertEquals(Step.Move(5), p.onTime(at(5.0)))
        assertEquals(Step.Move(1), p.onTime(at(9.9)))
        assertEquals("no_movement", rejection(p.onTime(at(10.0))).key)
    }

    @Test
    fun onsetWithoutFurtherSamplesGivesTooFewInWindow() {
        val p = CalibrationProcedure(T0)
        for (k in 0..29) p.onSample(sample(2.0 + k * 0.1, FLAT_G))
        p.onSample(sample(6.0, FLAT_G + Vec3(0.3, 0.0, 0.0)))
        assertTrue(p.onTime(at(6.3)) is Step.Move)
        assertEquals("window_too_few", rejection(p.onTime(at(6.4))).key)
    }

    @Test
    fun samplesAfterFinishAreIgnored() {
        val p = CalibrationProcedure(T0)
        val finished = p.onTime(at(5.0)) // no still samples at all
        assertEquals("still_too_few_data", rejection(finished).key)
        assertEquals(finished, p.onSample(sample(5.1, FLAT_G)))
    }
}
