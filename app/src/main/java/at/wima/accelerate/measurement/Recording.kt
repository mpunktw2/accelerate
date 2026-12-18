package at.wima.accelerate.measurement

import androidx.annotation.StringRes
import at.wima.accelerate.R
import at.wima.accelerate.chart.YAxis
import at.wima.accelerate.sensor.Sample
import at.wima.accelerate.sensor.SensorReading
import kotlin.math.abs
import kotlin.math.sqrt

/**
 * The curves of the chart and the view they belong to. [key] is used in logs and preferences. [buttonLabel] is the
 * text of the curve toggle (Story 58, R11): one letter = one axis, several letters = magnitude of these axes.
 * [csvColumn] is the column name in the CSV export with the unit (Story 51: "v_m/s" although the button says "Z").
 */
/**
 * [inChart] false: recorded and exported, but not drawn and without a toggle (Story 53, addendum 1: |a|).
 * [csvDecimals]: decimals of the CSV column (Story 72: P with 1). [minYRange]: smallest y range in the unit of the curve.
 */
enum class Curve(
    val key: String,
    @StringRes val buttonLabel: Int,
    val view: View,
    val csvColumn: String,
    val inChart: Boolean = true,
    val csvDecimals: Int = CsvExport.ACCEL_DECIMALS,
    val minYRange: Double = YAxis.MIN_RANGE,
) {
    AX("ax", R.string.curve_x, View.DEFAULT, "X_g"),
    AY("ay", R.string.curve_y, View.DEFAULT, "Y_g"),
    AZ("az", R.string.curve_z, View.DEFAULT, "Z_g"),
    ARES("ares", R.string.curve_xyz, View.DEFAULT, "XYZ_g"),

    /** Vertical velocity of the barbell in m/s (Story 51, [VelocityTracker]); button "v" since Story 72. */
    V("v", R.string.curve_v, View.BARBELL, "v_m/s"),

    /** Specific force in m/s² (Story 72, [Power.specificForce]): recorded and exported, not drawn. */
    F("f", R.string.curve_f, View.BARBELL, "f_m/s2", inChart = false),

    /** Power in W = weight · f · v (Story 72, [Power.of]). */
    P("p", R.string.curve_p, View.BARBELL, "P_W", csvDecimals = 1, minYRange = YAxis.MIN_RANGE_POWER_W),

    /** Magnitude of the three raw accelerations, no calibration, no attitude (Story 53): input of the jump detection. */
    AABS("aabs", R.string.curve_xyz, View.JUMP, "XYZ_g", inChart = false),

    /** Height over time in cm: 0 outside a flight, the trajectory parabola in the flight of a jump (Story 53, addendum 1). */
    S("s", R.string.curve_z, View.JUMP, "s_cm"),
}

/** Curves of this view, in the order of [Curve]. */
val View.curves: List<Curve>
    get() = Curve.entries.filter { it.view == this }

/** Curves of this view that are drawn and have a toggle. */
val View.chartCurves: List<Curve>
    get() = curves.filter { it.inChart }

/**
 * Samples of one measurement (start to stop) for the [curves] of one view; Default values are already transformed
 * with the active calibration, Hanteltraining values are the velocity of [VelocityTracker]. Time of sample i is i / rate; the rate comes from the arrival times over the whole
 * measurement (Story 40: no losses, but arrival times jitter and come bundled). Story 50: each sample also keeps the
 * nine raw sensor values ([RAW_COUNT], not calibrated) for the CSV export; float is enough for the sensor resolution.
 * Pure Kotlin.
 */
class Recording(val curves: List<Curve> = View.DEFAULT.curves) {
    private var data = Array(curves.size) { DoubleArray(INITIAL_CAPACITY) }
    private var arrival = LongArray(INITIAL_CAPACITY)
    private var raw = FloatArray(INITIAL_CAPACITY * RAW_COUNT)
    private val min = DoubleArray(curves.size) { Double.POSITIVE_INFINITY }
    private val max = DoubleArray(curves.size) { Double.NEGATIVE_INFINITY }

    var size = 0
        private set

    /** Default view: ax, ay, az and aRes = √(ax² + ay² + az²) of [shown] (calibrated or raw, as displayed). */
    fun add(reading: SensorReading, shown: Sample) {
        val aRes = sqrt(shown.ax * shown.ax + shown.ay * shown.ay + shown.az * shown.az)
        add(reading, doubleArrayOf(shown.ax, shown.ay, shown.az, aRes))
    }

    /**
     * One value per curve of this recording, in the order of [curves]; arrival time and raw values come from
     * [reading].
     */
    fun add(reading: SensorReading, values: DoubleArray) {
        require(values.size == curves.size) { "expected ${curves.size} values for $curves, got ${values.size}" }
        if (size == arrival.size) grow()
        for (k in curves.indices) {
            val v = values[k]
            data[k][size] = v
            if (v < min[k]) min[k] = v
            if (v > max[k]) max[k] = v
        }
        arrival[size] = reading.sample.timestampNanos
        val base = size * RAW_COUNT
        val s = reading.sample
        raw[base] = s.ax.toFloat()
        raw[base + 1] = s.ay.toFloat()
        raw[base + 2] = s.az.toFloat()
        raw[base + 3] = reading.wx.toFloat()
        raw[base + 4] = reading.wy.toFloat()
        raw[base + 5] = reading.wz.toFloat()
        raw[base + 6] = reading.roll.toFloat()
        raw[base + 7] = reading.pitch.toFloat()
        raw[base + 8] = reading.yaw.toFloat()
        size++
    }

    /** Raw value [k] of sample [i]: 0..2 ax, ay, az (g), 3..5 wx, wy, wz (°/s), 6..8 roll, pitch, yaw (°). */
    fun raw(i: Int, k: Int): Double {
        require(k in 0 until RAW_COUNT) { "raw index $k outside 0..${RAW_COUNT - 1}" }
        return raw[i * RAW_COUNT + k].toDouble()
    }

    /**
     * Replaces the value of [curve] at sample [i] (Story 53: the flight parabola is entered once the jump is known).
     * Min and max are only widened.
     */
    fun setValue(curve: Curve, i: Int, v: Double) {
        require(i in 0 until size) { "sample index $i outside 0..${size - 1} (size $size)" }
        val k = index(curve)
        data[k][i] = v
        if (v < min[k]) min[k] = v
        if (v > max[k]) max[k] = v
    }

    /**
     * A new recording with the values of [curve] replaced by [values] (Story 72: P with another weight); built with
     * [add] in the original order, so min and max are exact and all other values bit-identical. This one is unchanged.
     */
    fun withValues(curve: Curve, values: DoubleArray): Recording {
        require(values.size == size) { "expected $size values for ${curve.key}, got ${values.size}" }
        val k = index(curve)
        val copy = Recording(curves)
        val row = DoubleArray(curves.size)
        for (i in 0 until size) {
            for (c in curves.indices) row[c] = if (c == k) values[i] else data[c][i]
            val base = i * RAW_COUNT
            val reading = SensorReading(
                Sample(arrival[i], raw[base].toDouble(), raw[base + 1].toDouble(), raw[base + 2].toDouble()),
                raw[base + 3].toDouble(), raw[base + 4].toDouble(), raw[base + 5].toDouble(),
                raw[base + 6].toDouble(), raw[base + 7].toDouble(), raw[base + 8].toDouble(),
            )
            copy.add(reading, row)
        }
        return copy
    }

    /** Value of [curve] at sample [i]; an index outside 0 until [size] is a programming error. */
    fun value(curve: Curve, i: Int): Double {
        require(i in 0 until size) { "sample index $i outside 0..${size - 1} (size $size)" }
        return data[index(curve)][i]
    }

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
        raw = raw.copyOf(n * RAW_COUNT)
    }

    companion object {
        const val INITIAL_CAPACITY = 1024

        /** Raw values per sample: ax, ay, az, wx, wy, wz, roll, pitch, yaw. */
        const val RAW_COUNT = 9
    }
}
