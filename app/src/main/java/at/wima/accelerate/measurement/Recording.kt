package at.wima.accelerate.measurement

import androidx.annotation.StringRes
import at.wima.accelerate.R
import at.wima.accelerate.sensor.Sample
import kotlin.math.abs
import kotlin.math.sqrt

/**
 * The curves of the chart and the view they belong to. [key] is used in logs and preferences. [buttonLabel] is the
 * text of the curve toggle (Story 58, R11): one letter = one axis, several letters = magnitude of these axes.
 */
enum class Curve(val key: String, @StringRes val buttonLabel: Int, val view: View) {
    AX("ax", R.string.curve_x, View.DEFAULT),
    AY("ay", R.string.curve_y, View.DEFAULT),
    AZ("az", R.string.curve_z, View.DEFAULT),
    ARES("ares", R.string.curve_xyz, View.DEFAULT),
    AV("av", R.string.curve_z, View.BARBELL),
    AH("ah", R.string.curve_xy, View.BARBELL),
}

/** Curves of this view, in the order of [Curve]. */
val View.curves: List<Curve>
    get() = Curve.entries.filter { it.view == this }

/**
 * Samples of one measurement (start to stop) for the [curves] of one view; Default values are already transformed
 * with the active calibration. Time of sample i is i / rate; the rate comes from the arrival times over the whole
 * measurement (Story 40: no losses, but arrival times jitter and come bundled). Pure Kotlin.
 */
class Recording(val curves: List<Curve> = View.DEFAULT.curves) {
    private var data = Array(curves.size) { DoubleArray(INITIAL_CAPACITY) }
    private var arrival = LongArray(INITIAL_CAPACITY)
    private val min = DoubleArray(curves.size) { Double.POSITIVE_INFINITY }
    private val max = DoubleArray(curves.size) { Double.NEGATIVE_INFINITY }

    var size = 0
        private set

    /** Default view: ax, ay, az and aRes = √(ax² + ay² + az²) of [s]. */
    fun add(arrivalNanos: Long, s: Sample) {
        add(arrivalNanos, doubleArrayOf(s.ax, s.ay, s.az, sqrt(s.ax * s.ax + s.ay * s.ay + s.az * s.az)))
    }

    /** One value per curve of this recording, in the order of [curves]. */
    fun add(arrivalNanos: Long, values: DoubleArray) {
        require(values.size == curves.size) { "expected ${curves.size} values for $curves, got ${values.size}" }
        if (size == arrival.size) grow()
        for (k in curves.indices) {
            val v = values[k]
            data[k][size] = v
            if (v < min[k]) min[k] = v
            if (v > max[k]) max[k] = v
        }
        arrival[size] = arrivalNanos
        size++
    }

    fun value(curve: Curve, i: Int): Double = data[index(curve)][i]

    /** Smallest value of [curve] so far; null without samples. */
    fun min(curve: Curve): Double? = if (size == 0) null else min[index(curve)]

    fun max(curve: Curve): Double? = if (size == 0) null else max[index(curve)]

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

    /** Position of [curve] in this recording; a curve of another view is a programming error. */
    private fun index(curve: Curve): Int {
        val k = curves.indexOf(curve)
        require(k >= 0) { "curve ${curve.key} is not part of this recording ($curves)" }
        return k
    }

    private fun grow() {
        val n = arrival.size * 2
        data = Array(curves.size) { data[it].copyOf(n) }
        arrival = arrival.copyOf(n)
    }

    companion object {
        const val INITIAL_CAPACITY = 1024
    }
}
