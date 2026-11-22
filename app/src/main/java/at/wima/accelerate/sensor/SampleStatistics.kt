package at.wima.accelerate.sensor

import java.util.Locale
import java.util.SortedMap
import java.util.TreeMap

/** Values of [SampleStatistics] at one moment. Null means "not available yet" (too few samples). */
data class StatsSnapshot(
    val durationNanos: Long,
    val samples: Long,
    val rateLastSecondHz: Double,
    val rateAverageHz: Double?,
    val intervalMinMs: Double?,
    val intervalMeanMs: Double?,
    val intervalMaxMs: Double?,
    val gaps: Int,
    val rejectedTotal: Int,
    val rejectedByReason: Map<RejectReason, Int>,
    val notifications: Long,
    val notificationLengths: SortedMap<Int, Int>,
    val lastSampleAgeNanos: Long?,
    val maxNoSampleNanos: Long,
)

/**
 * Statistics of one connection, starting at [connectedAtNanos] (time the connection became usable).
 * All timestamps are SystemClock.elapsedRealtimeNanos() values; no Android dependency here.
 *
 * Story 47: running values over the whole connection (count, first/last time, min/max interval, gaps) instead of
 * all intervals, so memory and work do not grow with the connection; the time stamps of the last
 * [GAP_WINDOW_NANOS] are only kept as reference for the gap rule.
 */
class SampleStatistics(private val connectedAtNanos: Long) {
    private var sampleCount = 0L
    private var firstSampleNanos = NO_TIME
    private var lastSampleNanos = NO_TIME
    private var intervalCount = 0L
    private var intervalMin = Long.MAX_VALUE
    private var intervalMax = Long.MIN_VALUE
    private var gaps = 0
    private val window = ArrayDeque<Long>()
    private val lastSecond = ArrayDeque<Long>()
    private val rejected = IntArray(RejectReason.entries.size)
    private var notificationCount = 0L
    private val notificationLengths = TreeMap<Int, Int>()

    fun onNotification(length: Int) {
        notificationCount++
        notificationLengths[length] = (notificationLengths[length] ?: 0) + 1
    }

    fun onSample(timestampNanos: Long) {
        if (lastSampleNanos != NO_TIME) {
            val interval = timestampNanos - lastSampleNanos
            intervalCount++
            if (interval < intervalMin) intervalMin = interval
            if (interval > intervalMax) intervalMax = interval
            if (isGap(interval)) gaps++
        } else {
            firstSampleNanos = timestampNanos
        }
        lastSampleNanos = timestampNanos
        sampleCount++
        window.addLast(timestampNanos)
        while (window.size > 2 && window.first() < timestampNanos - GAP_WINDOW_NANOS) window.removeFirst()
        lastSecond.addLast(timestampNanos)
        pruneLastSecond(timestampNanos)
    }

    /**
     * Gap rule (Story 47, R7): longer than [GAP_FACTOR] times the mean interval of the window and at least
     * [GAP_MIN_NANOS]. The mean comes from count and span, so values arriving in bundles do not count as gaps.
     */
    private fun isGap(intervalNanos: Long): Boolean {
        val meanInWindow = if (window.size >= 2) (window.last() - window.first()).toDouble() / (window.size - 1) else null
        val limit = maxOf(meanInWindow?.let { GAP_FACTOR * it } ?: 0.0, GAP_MIN_NANOS.toDouble())
        return intervalNanos > limit
    }

    fun onRejected(reason: RejectReason) {
        rejected[reason.ordinal]++
    }

    fun snapshot(nowNanos: Long): StatsSnapshot {
        pruneLastSecond(nowNanos)
        val hasIntervals = intervalCount > 0
        val mean = if (hasIntervals) (lastSampleNanos - firstSampleNanos).toDouble() / intervalCount else null

        val rateAverage = if (sampleCount >= 2 && lastSampleNanos > firstSampleNanos) {
            (sampleCount - 1) / ((lastSampleNanos - firstSampleNanos) / NANOS_PER_SECOND)
        } else {
            null
        }

        val maxNoSample = if (firstSampleNanos == NO_TIME) {
            nowNanos - connectedAtNanos
        } else {
            maxOf(
                firstSampleNanos - connectedAtNanos,
                if (hasIntervals) intervalMax else 0L,
                nowNanos - lastSampleNanos,
            )
        }

        return StatsSnapshot(
            durationNanos = nowNanos - connectedAtNanos,
            samples = sampleCount,
            rateLastSecondHz = lastSecond.size.toDouble(),
            rateAverageHz = rateAverage,
            intervalMinMs = if (hasIntervals) intervalMin / NANOS_PER_MILLI else null,
            intervalMeanMs = mean?.let { it / NANOS_PER_MILLI },
            intervalMaxMs = if (hasIntervals) intervalMax / NANOS_PER_MILLI else null,
            gaps = gaps,
            rejectedTotal = rejected.sum(),
            rejectedByReason = RejectReason.entries.associateWith { rejected[it.ordinal] },
            notifications = notificationCount,
            notificationLengths = TreeMap(notificationLengths),
            lastSampleAgeNanos = if (lastSampleNanos == NO_TIME) null else nowNanos - lastSampleNanos,
            maxNoSampleNanos = maxNoSample,
        )
    }

    /** Keeps only samples within the last second (timestamp > now - 1 s). */
    private fun pruneLastSecond(nowNanos: Long) {
        while (lastSecond.isNotEmpty() && lastSecond.first() <= nowNanos - ONE_SECOND_NANOS) {
            lastSecond.removeFirst()
        }
    }

    companion object {
        /** A gap is an interval longer than this factor times the mean interval of the window ... */
        const val GAP_FACTOR = 3.0

        /** ... and at least this long (Story 47: bundled arrivals at high rates are no gaps). */
        const val GAP_MIN_NANOS = 250_000_000L

        /** Time span of the reference window for the gap rule. */
        const val GAP_WINDOW_NANOS = 10_000_000_000L

        private const val NO_TIME = Long.MIN_VALUE
        private const val ONE_SECOND_NANOS = 1_000_000_000L
        private const val NANOS_PER_SECOND = 1_000_000_000.0
        private const val NANOS_PER_MILLI = 1_000_000.0
    }
}

/**
 * One machine-readable statistics line: "STATS key=value ...", fixed key order, '.' as decimal separator,
 * "na" for values not available yet. [extras] are appended in the given order.
 */
fun formatStatsLine(
    kind: String,
    connection: Int,
    s: StatsSnapshot,
    disconnects: Int,
    extras: List<Pair<String, String>> = emptyList(),
): String {
    fun d1(v: Double?) = if (v == null) "na" else String.format(Locale.ROOT, "%.1f", v)
    fun d2(v: Double?) = if (v == null) "na" else String.format(Locale.ROOT, "%.2f", v)

    val lengths = if (s.notificationLengths.isEmpty()) {
        "none"
    } else {
        s.notificationLengths.entries.joinToString(",") { "${it.key}:${it.value}" }
    }
    val parts = mutableListOf(
        "kind" to kind,
        "conn" to connection.toString(),
        "t_s" to d1(s.durationNanos / 1_000_000_000.0),
        "samples" to s.samples.toString(),
        "rate_1s_hz" to d2(s.rateLastSecondHz),
        "rate_avg_hz" to d2(s.rateAverageHz),
        "int_min_ms" to d1(s.intervalMinMs),
        "int_mean_ms" to d1(s.intervalMeanMs),
        "int_max_ms" to d1(s.intervalMaxMs),
        "gaps" to s.gaps.toString(),
        "rejected" to s.rejectedTotal.toString(),
    )
    for (reason in RejectReason.entries) {
        parts += "rej_${reason.key}" to (s.rejectedByReason[reason] ?: 0).toString()
    }
    parts += "notifs" to s.notifications.toString()
    parts += "notif_len" to lengths
    parts += "disconnects" to disconnects.toString()
    parts += extras
    return "STATS " + parts.joinToString(" ") { "${it.first}=${it.second}" }
}
