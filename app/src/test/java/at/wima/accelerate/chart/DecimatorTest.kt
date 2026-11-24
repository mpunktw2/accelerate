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
    fun decimationWithViewNotStartingAtZeroDoesNotTouchIndexMinusOne() {
        // Story 61: zoomed view (start > 0) with more samples than pixel columns crashed with index -1
        val n = 6000
        val p = Decimator.points(n, 100.0, checkedValue(n) { Math.sin(it / 10.0) }, 5.0, 55.0, 800)
        assertTrue("size ${p.size}", p.size > 0)
        assertTimesAscending(p)
        assertEquals(4.99, p.times.first(), 1e-9) // left neighbour
        assertEquals(55.01, p.times.last(), 1e-9) // right neighbour
    }

    @Test
    fun decimationAtRightEdgeReachesLastSample() {
        // 6000 samples at 100 Hz: duration 59.99 s; view 30 s … end of measurement
        val n = 6000
        val p = Decimator.points(n, 100.0, checkedValue(n) { Math.cos(it / 7.0) }, 30.0, 59.99, 800)
        assertTimesAscending(p)
        assertEquals(29.99, p.times.first(), 1e-9) // left neighbour
        assertEquals(59.99, p.times.last(), 1e-9) // last sample
        assertEquals(Math.cos(5999 / 7.0), p.values.last(), 1e-12)
    }

    @Test
    fun decimationKeepsMinAndMaxOfEveryColumnIncludingFirst() {
        val n = 6000
        val rate = 100.0
        val start = 5.0
        val end = 55.0
        val width = 800
        // spikes; index 500 (t = 5.00 s) lies in column 0
        val spikes = mapOf(500 to 9.0, 502 to -8.0, 3000 to 7.0, 3001 to -6.0, 5499 to 5.0)
        val f = { i: Int -> spikes[i] ?: Math.sin(i / 3.0) }
        val p = Decimator.points(n, rate, checkedValue(n, f), start, end, width)
        val drawn = p.times.indices.map { Math.round(p.times[it] * rate).toInt() }.toSet()
        // reference: group the samples per column with the same formula and check min and max of each column
        val first = Math.floor(start * rate).toInt() - 1
        val last = Math.ceil(end * rate).toInt() + 1
        val columns = (first..last).groupBy {
            Math.floor((it / rate - start) / (end - start) * width).toInt().coerceIn(-1, width)
        }
        assertTrue("column 0 contains index 500", 500 in columns.getValue(0))
        for ((c, idx) in columns) {
            val minI = idx.minByOrNull(f)!!
            val maxI = idx.maxByOrNull(f)!!
            assertTrue("column $c: min index $minI missing", minI in drawn)
            assertTrue("column $c: max index $maxI missing", maxI in drawn)
        }
        assertEquals(9.0, p.values.maxOrNull()!!, 1e-12)
        assertEquals(-8.0, p.values.minOrNull()!!, 1e-12)
    }

    @Test
    fun nothingToDrawWithoutRateOrSamples() {
        assertEquals(0, Decimator.points(1, 10.0, { 0.0 }, 0.0, 5.0, 800).size)
        assertEquals(0, Decimator.points(10, 0.0, { 0.0 }, 0.0, 5.0, 800).size)
        assertEquals(0, Decimator.points(10, 10.0, { 0.0 }, 0.0, 5.0, 0).size)
    }

    /** Value function that fails loudly for an index outside 0 until [n], like [Recording.value]. */
    private fun checkedValue(n: Int, f: (Int) -> Double): (Int) -> Double = { i ->
        require(i in 0 until n) { "sample index $i outside 0..${n - 1}" }
        f(i)
    }

    private fun assertTimesAscending(p: PlotPoints) {
        for (i in 1 until p.size) assertTrue("times not ascending at $i", p.times[i] >= p.times[i - 1])
    }
}
