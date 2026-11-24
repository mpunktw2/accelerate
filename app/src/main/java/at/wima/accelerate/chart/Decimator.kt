package at.wima.accelerate.chart

import kotlin.math.ceil
import kotlin.math.floor

/** Points to draw: times in s and values, same length. */
class PlotPoints(val times: DoubleArray, val values: DoubleArray) {
    val size: Int get() = times.size
}

/**
 * Thins out the points of one curve for drawing (the data itself stays complete). Only samples inside the visible
 * time range (plus one neighbour on each side, so the line reaches the border) are used. With more samples than
 * pixel columns, each column contributes its minimum and maximum, so peaks stay visible. At most 2 points per
 * column plus the two neighbours. Pure Kotlin.
 */
object Decimator {

    fun points(
        n: Int,
        rateHz: Double,
        value: (Int) -> Double,
        start: Double,
        end: Double,
        widthPx: Int,
    ): PlotPoints {
        if (n < 2 || rateHz <= 0.0 || end <= start || widthPx <= 0) return PlotPoints(DoubleArray(0), DoubleArray(0))
        // t_i = i / rate, so the index range follows directly from the time range
        val first = (floor(start * rateHz).toInt() - 1).coerceIn(0, n - 1)
        val last = (ceil(end * rateHz).toInt() + 1).coerceIn(0, n - 1)
        val count = last - first + 1
        if (count <= widthPx) {
            val t = DoubleArray(count) { (first + it) / rateHz }
            val v = DoubleArray(count) { value(first + it) }
            return PlotPoints(t, v)
        }
        val times = ArrayList<Double>(2 * widthPx + 2)
        val values = ArrayList<Double>(2 * widthPx + 2)
        val span = end - start
        // No real column has this value (columns are -1..widthPx), so the first sample always starts a new column
        var column = Int.MIN_VALUE
        var minI = -1
        var maxI = -1
        fun flush() {
            if (minI < 0) return
            val (a, b) = if (minI <= maxI) minI to maxI else maxI to minI
            times += a / rateHz
            values += value(a)
            if (b != a) {
                times += b / rateHz
                values += value(b)
            }
        }
        for (i in first..last) {
            val t = i / rateHz
            val c = floor((t - start) / span * widthPx).toInt().coerceIn(-1, widthPx)
            if (c != column) {
                flush()
                column = c
                minI = i
                maxI = i
            } else {
                if (value(i) < value(minI)) minI = i
                if (value(i) > value(maxI)) maxI = i
            }
        }
        flush()
        return PlotPoints(times.toDoubleArray(), values.toDoubleArray())
    }
}
