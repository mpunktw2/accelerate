package at.wima.accelerate.measurement

import at.wima.accelerate.sensor.Sample
import kotlin.math.abs
import kotlin.math.sqrt

/** The four curves of the chart. [key] is used in logs and preferences. */
enum class Curve(val key: String, val label: String) {
    AX("ax", "ax"),
    AY("ay", "ay"),
    AZ("az", "az"),
    ARES("ares", "aRes"),
}

/**
 * Samples of one measurement (start to stop), already transformed with the active calibration.
 * Time of sample i is i / rate; the rate comes from the arrival times over the whole measurement
 * (Story 40: no losses, but arrival times jitter and come bundled). Pure Kotlin.
 */
class Recording {
    private var ax = DoubleArray(INITIAL_CAPACITY)
    private var ay = DoubleArray(INITIAL_CAPACITY)
    private var az = DoubleArray(INITIAL_CAPACITY)
    private var ares = DoubleArray(INITIAL_CAPACITY)
    private var arrival = LongArray(INITIAL_CAPACITY)
    private val min = DoubleArray(Curve.entries.size) { Double.POSITIVE_INFINITY }
    private val max = DoubleArray(Curve.entries.size) { Double.NEGATIVE_INFINITY }

    var size = 0
        private set

    fun add(arrivalNanos: Long, s: Sample) {
        if (size == arrival.size) grow()
        ax[size] = s.ax
        ay[size] = s.ay
        az[size] = s.az
        ares[size] = sqrt(s.ax * s.ax + s.ay * s.ay + s.az * s.az)
        arrival[size] = arrivalNanos
        for (c in Curve.entries) {
            val v = value(c, size)
            if (v < min[c.ordinal]) min[c.ordinal] = v
            if (v > max[c.ordinal]) max[c.ordinal] = v
        }
        size++
    }

    fun value(curve: Curve, i: Int): Double = when (curve) {
        Curve.AX -> ax[i]
        Curve.AY -> ay[i]
        Curve.AZ -> az[i]
        Curve.ARES -> ares[i]
    }

    /** Smallest value of [curve] so far; null without samples. */
    fun min(curve: Curve): Double? = if (size == 0) null else min[curve.ordinal]

    fun max(curve: Curve): Double? = if (size == 0) null else max[curve.ordinal]

    fun arrivalNanos(i: Int): Long = arrival[i]

    /** (n − 1) / (last arrival − first arrival); null with fewer than 2 samples or no time span. */
    fun rateHz(): Double? {
        if (size < 2) return null
        val spanNanos = arrival[size - 1] - arrival[0]
        if (spanNanos <= 0) return null
        return (size - 1) / (spanNanos / 1e9)
    }

    /** Index time of the last sample, (n − 1) / rate; null when the rate is unknown. */
    fun durationS(): Double? {
        val rate = rateHz() ?: return null
        return (size - 1) / rate
    }

    /** Largest |i / rate − (arrival_i − arrival_0)| in ms; null when the rate is unknown. */
    fun maxIndexVsArrivalMs(): Double? {
        val rate = rateHz() ?: return null
        var maxDiff = 0.0
        for (i in 0 until size) {
            val diffS = abs(i / rate - (arrival[i] - arrival[0]) / 1e9)
            if (diffS > maxDiff) maxDiff = diffS
        }
        return maxDiff * 1000.0
    }

    private fun grow() {
        val n = arrival.size * 2
        ax = ax.copyOf(n)
        ay = ay.copyOf(n)
        az = az.copyOf(n)
        ares = ares.copyOf(n)
        arrival = arrival.copyOf(n)
    }

    companion object {
        const val INITIAL_CAPACITY = 1024
    }
}
