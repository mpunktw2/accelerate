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
 */
class SampleStatistics(private val connectedAtNanos: Long) {
    private var sampleCount = 0L
    private var firstSampleNanos = NO_TIME
    private var lastSampleNanos = NO_TIME
    private var intervals = LongArray(INITIAL_CAPACITY)
    private var intervalCount = 0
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
            addInterval(timestampNanos - lastSampleNanos)
        } else {
            firstSampleNanos = timestampNanos
        }
        lastSampleNanos = timestampNanos
        sampleCount++
        lastSecond.addLast(timestampNanos)
        pruneLastSecond(timestampNanos)
    }

    fun onRejected(reason: RejectReason) {
        rejected[reason.ordinal]++
    }

    fun snapshot(nowNanos: Long): StatsSnapshot {
        pruneLastSecond(nowNanos)

        var min = Long.MAX_VALUE
        var max = Long.MIN_VALUE
        var sum = 0L
        for (i in 0 until intervalCount) {
            val v = intervals[i]
            if (v < min) min = v
            if (v > max) max = v
            sum += v
        }
        val mean = if (intervalCount > 0) sum.toDouble() / intervalCount else null
        var gaps = 0
        if (mean != null) {
            for (i in 0 until intervalCount) {
                if (intervals[i] > GAP_FACTOR * mean) gaps++
            }
        }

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
                if (intervalCount > 0) max else 0L,
                nowNanos - lastSampleNanos,
            )
        }

        return StatsSnapshot(
            durationNanos = nowNanos - connectedAtNanos,
            samples = sampleCount,
            rateLastSecondHz = lastSecond.size.toDouble(),
            rateAverageHz = rateAverage,
            intervalMinMs = if (intervalCount > 0) min / NANOS_PER_MILLI else null,
            intervalMeanMs = mean?.let { it / NANOS_PER_MILLI },
            intervalMaxMs = if (intervalCount > 0) max / NANOS_PER_MILLI else null,
            gaps = gaps,
            rejectedTotal = rejected.sum(),
            rejectedByReason = RejectReason.entries.associateWith { rejected[it.ordinal] },
            notifications = notificationCount,
            notificationLengths = TreeMap(notificationLengths),
            lastSampleAgeNanos = if (lastSampleNanos == NO_TIME) null else nowNanos - lastSampleNanos,
            maxNoSampleNanos = maxNoSample,
        )
    }

    private fun addInterval(intervalNanos: Long) {
        if (intervalCount == intervals.size) {
            intervals = intervals.copyOf(intervals.size * 2)
        }
        intervals[intervalCount++] = intervalNanos
    }

    /** Keeps only samples within the last second (timestamp > now - 1 s). */
    private fun pruneLastSecond(nowNanos: Long) {
        while (lastSecond.isNotEmpty() && lastSecond.first() <= nowNanos - ONE_SECOND_NANOS) {
            lastSecond.removeFirst()
        }
    }

    companion object {
        /** A gap is an interval longer than this factor times the mean interval of the connection. */
        const val GAP_FACTOR = 3.0
        private const val NO_TIME = Long.MIN_VALUE
        private const val INITIAL_CAPACITY = 1024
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
