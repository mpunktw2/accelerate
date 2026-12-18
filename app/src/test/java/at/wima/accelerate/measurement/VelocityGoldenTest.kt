package at.wima.accelerate.measurement

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Story 72: v stays bit-identical. The expected values were written once with the VelocityTracker of version 61 (before
 * Story 72) for a recorded Stoßen set (67,5 kg, 2 repetitions, rests and two gyro saturations), as raw double bits.
 */
class VelocityGoldenTest {

    @Test
    fun velocityIsBitIdenticalToVersion61() {
        val readings = BarbellCsv.readings(BarbellCsv.STOSSEN_675)
        val stream = requireNotNull(javaClass.classLoader!!.getResourceAsStream("barbell/$EXPECTED")) { "missing $EXPECTED" }
        val expected = stream.bufferedReader().readLines().filter { it.isNotEmpty() }
        assertEquals(expected.size, readings.size)
        val tracker = VelocityTracker(RATE_HZ)
        for ((i, r) in readings.withIndex()) {
            val bits = java.lang.Double.doubleToRawLongBits(tracker.next(r).v)
            assertEquals("v at sample $i", java.lang.Long.parseUnsignedLong(expected[i], 16), bits)
        }
    }

    private companion object {
        const val EXPECTED = "accelerate_2026-11-25_19-24-21_v_expected.txt"
        const val RATE_HZ = 100
    }
}
