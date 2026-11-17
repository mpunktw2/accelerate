package at.wima.accelerate.chart

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DecimatorTest {

    @Test
    fun fewerSamplesThanPixelsGivesAllSamples() {
        val p = Decimator.points(51, 10.0, { it.toDouble() }, 0.0, 5.0, 800)
        assertEquals(51, p.size)
        assertEquals(0.0, p.times[0], 1e-12)
        assertEquals(5.0, p.times[50], 1e-12)
        assertEquals(50.0, p.values[50], 1e-12)
    }

    @Test
    fun manySamplesGiveAtMostTwoPerColumnAndKeepPeak() {
        val n = 100_000
        val peakIndex = 54_321
        val value = { i: Int -> if (i == peakIndex) 9.0 else if (i == peakIndex + 7) -7.0 else 0.0 }
        val width = 500
        val p = Decimator.points(n, 100.0, value, 0.0, (n - 1) / 100.0, width)
        assertTrue("size ${p.size}", p.size <= 2 * width + 4)
        assertEquals(9.0, p.values.maxOrNull()!!, 1e-12)
        assertEquals(-7.0, p.values.minOrNull()!!, 1e-12)
        // times stay ordered
        for (i in 1 until p.size) assertTrue(p.times[i] >= p.times[i - 1])
    }

    @Test
    fun onlySamplesInsideViewPlusOneNeighbour() {
        // 10 Hz, 100 samples (0 … 9.9 s), view 2 … 3 s
        val p = Decimator.points(100, 10.0, { it.toDouble() }, 2.0, 3.0, 800)
        assertEquals(1.9, p.times.first(), 1e-9)
        assertEquals(3.1, p.times.last(), 1e-9)
        assertEquals(13, p.size)
    }

    @Test
    fun nothingToDrawWithoutRateOrSamples() {
        assertEquals(0, Decimator.points(1, 10.0, { 0.0 }, 0.0, 5.0, 800).size)
        assertEquals(0, Decimator.points(10, 0.0, { 0.0 }, 0.0, 5.0, 800).size)
        assertEquals(0, Decimator.points(10, 10.0, { 0.0 }, 0.0, 5.0, 0).size)
    }
}
