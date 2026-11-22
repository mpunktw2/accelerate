package at.wima.accelerate.sensor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SampleStatisticsTest {

    private val ms = 1_000_000L
    private val start = 1_000_000_000_000L // arbitrary elapsedRealtimeNanos value

    /** n samples every [stepMs] ms, first one [firstAfterMs] after connect. */
    private fun regular(stats: SampleStatistics, n: Int, stepMs: Long, firstAfterMs: Long = 0): Long {
        var t = start + firstAfterMs * ms
        repeat(n) {
            stats.onNotification(20)
            stats.onSample(t)
            t += stepMs * ms
        }
        return t - stepMs * ms // time of last sample
    }

    @Test
    fun ratesAtTenHertz() {
        val stats = SampleStatistics(start)
        val last = regular(stats, 50, 100) // 5 s at 10 Hz
        val s = stats.snapshot(last)
        assertEquals(50L, s.samples)
        assertEquals(10.0, s.rateAverageHz!!, 1e-9) // 49 intervals in 4.9 s
        assertEquals(10.0, s.rateLastSecondHz, 1e-9) // samples in (last-1s, last]
    }

    @Test
    fun noValuesBeforeEnoughSamples() {
        val stats = SampleStatistics(start)
        val s0 = stats.snapshot(start + 500 * ms)
        assertNull(s0.rateAverageHz)
        assertNull(s0.intervalMeanMs)
        assertNull(s0.lastSampleAgeNanos)
        assertEquals(500 * ms, s0.maxNoSampleNanos)
    }

    @Test
    fun intervalMinMeanMax() {
        val stats = SampleStatistics(start)
        stats.onSample(start)
        stats.onSample(start + 50 * ms)
        stats.onSample(start + 200 * ms)
        stats.onSample(start + 300 * ms)
        val s = stats.snapshot(start + 300 * ms)
        assertEquals(50.0, s.intervalMinMs!!, 1e-9)
        assertEquals(100.0, s.intervalMeanMs!!, 1e-9)
        assertEquals(150.0, s.intervalMaxMs!!, 1e-9)
    }

    @Test
    fun oneLongIntervalIsOneGap() {
        val stats = SampleStatistics(start)
        var t = start
        repeat(20) {
            stats.onSample(t)
            t += 100 * ms
        }
        t += 400 * ms // one interval of 500 ms
        repeat(20) {
            stats.onSample(t)
            t += 100 * ms
        }
        val s = stats.snapshot(t)
        assertEquals(1, s.gaps)
    }

    @Test
    fun maxNoSampleIncludesStartAndEnd() {
        val stats = SampleStatistics(start)
        stats.onSample(start + 300 * ms) // 300 ms until first sample
        stats.onSample(start + 400 * ms) // interval 100 ms
        val s = stats.snapshot(start + 1_400 * ms) // 1000 ms since last sample
        assertEquals(1_000 * ms, s.maxNoSampleNanos)
        assertEquals(1_000 * ms, s.lastSampleAgeNanos)
    }

    @Test
    fun notificationLengthsAreCounted() {
        val stats = SampleStatistics(start)
        stats.onNotification(20)
        stats.onNotification(20)
        stats.onNotification(40)
        stats.onNotification(7)
        val s = stats.snapshot(start)
        assertEquals(4L, s.notifications)
        assertEquals(mapOf(7 to 1, 20 to 2, 40 to 1), s.notificationLengths.toMap())
    }

    @Test
    fun rejectedBlocksAreCountedByReason() {
        val stats = SampleStatistics(start)
        stats.onRejected(RejectReason.OTHER_FRAME)
        stats.onRejected(RejectReason.OTHER_FRAME)
        stats.onRejected(RejectReason.INCOMPLETE)
        val s = stats.snapshot(start)
        assertEquals(3, s.rejectedTotal)
        assertEquals(2, s.rejectedByReason[RejectReason.OTHER_FRAME])
        assertEquals(1, s.rejectedByReason[RejectReason.INCOMPLETE])
        assertEquals(0, s.rejectedByReason[RejectReason.BAD_HEADER])
    }

    @Test
    fun statsLineFormat() {
        val stats = SampleStatistics(start)
        stats.onNotification(20)
        stats.onSample(start + 100 * ms)
        stats.onNotification(20)
        stats.onSample(start + 200 * ms)
        stats.onNotification(25)
        stats.onSample(start + 300 * ms)
        stats.onRejected(RejectReason.INCOMPLETE)
        val line = formatStatsLine(
            "summary", 3, stats.snapshot(start + 300 * ms), 1,
            listOf("end" to "user", "max_no_sample_ms" to "100"),
        )
        assertEquals(
            "STATS kind=summary conn=3 t_s=0.3 samples=3 rate_1s_hz=3.00 rate_avg_hz=10.00 " +
                "int_min_ms=100.0 int_mean_ms=100.0 int_max_ms=100.0 gaps=0 rejected=1 rej_incomplete=1 " +
                "rej_bad_header=0 rej_other_frame=0 notifs=3 notif_len=20:2,25:1 disconnects=1 " +
                "end=user max_no_sample_ms=100",
            line,
        )
    }

    @Test
    fun statsLineWithoutSamplesUsesNa() {
        val line = formatStatsLine("connected", 1, SampleStatistics(start).snapshot(start), 0)
        assertEquals(
            "STATS kind=connected conn=1 t_s=0.0 samples=0 rate_1s_hz=0.00 rate_avg_hz=na " +
                "int_min_ms=na int_mean_ms=na int_max_ms=na gaps=0 rejected=0 rej_incomplete=0 " +
                "rej_bad_header=0 rej_other_frame=0 notifs=0 notif_len=none disconnects=0",
            line,
        )
    }
    // ------------------------------------------------------------------ Story 47: higher rates, gap rule

    @Test
    fun ratesAtFiftyAndTwoHundredHertz() {
        for ((hz, stepMs) in listOf(50 to 20L, 200 to 5L)) {
            val stats = SampleStatistics(start)
            val last = regular(stats, hz * 5, stepMs) // 5 s
            val s = stats.snapshot(last)
            assertEquals(hz.toDouble(), s.rateAverageHz!!, 1e-6)
            assertEquals(hz.toDouble(), s.rateLastSecondHz, 1e-9)
            assertEquals(0, s.gaps)
        }
    }

    @Test
    fun bundledArrivalsAt200HzGiveNoGaps() {
        // 200 Hz, but arriving in bundles of 10 every 50 ms (intervals 0 ms and 50 ms)
        val stats = SampleStatistics(start)
        var t = start
        repeat(200) {
            repeat(10) { stats.onSample(t) }
            t += 50 * ms
        }
        val s = stats.snapshot(t)
        assertEquals(0, s.gaps)
        assertEquals(200.0, s.rateAverageHz!!, 1.0)
    }

    @Test
    fun realGapAt200HzIsFound() {
        val stats = SampleStatistics(start)
        var t = start
        repeat(1000) {
            stats.onSample(t)
            t += 5 * ms
        }
        t += 400 * ms // 405 ms without values
        repeat(100) {
            stats.onSample(t)
            t += 5 * ms
        }
        assertEquals(1, stats.snapshot(t).gaps)
    }

    @Test
    fun shortPauseAt200HzBelowMinimumIsNoGap() {
        val stats = SampleStatistics(start)
        var t = start
        repeat(1000) {
            stats.onSample(t)
            t += 5 * ms
        }
        t += 150 * ms // 155 ms: more than 3 x 5 ms, but below 250 ms
        stats.onSample(t)
        assertEquals(0, stats.snapshot(t).gaps)
    }

    @Test
    fun tenHertzGapRuleAsBefore() {
        // 3 x mean interval (about 100 ms) is the limit: 290 ms no gap, 330 ms gap
        val stats = SampleStatistics(start)
        var t = start
        repeat(50) {
            stats.onSample(t)
            t += 100 * ms
        }
        t += 190 * ms
        stats.onSample(t)
        assertEquals(0, stats.snapshot(t).gaps)
        t += 330 * ms
        stats.onSample(t)
        assertEquals(1, stats.snapshot(t).gaps)
    }
}
