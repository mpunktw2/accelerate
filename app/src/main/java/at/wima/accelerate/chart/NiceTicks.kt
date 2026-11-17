package at.wima.accelerate.chart

import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.pow

/** Grid/label positions in steps of 1, 2 or 5 × 10ⁿ. Pure Kotlin. */
object NiceTicks {

    /** Step size so that at most about [maxCount] ticks fall into [min, max]. */
    fun step(min: Double, max: Double, maxCount: Int): Double {
        val span = max - min
        if (span <= 0.0 || maxCount < 1) return 1.0
        val raw = span / maxCount
        val magnitude = 10.0.pow(floor(log10(raw)))
        val norm = raw / magnitude
        val nice = when {
            norm <= 1.0 -> 1.0
            norm <= 2.0 -> 2.0
            norm <= 5.0 -> 5.0
            else -> 10.0
        }
        return nice * magnitude
    }

    fun ticks(min: Double, max: Double, maxCount: Int): List<Double> {
        val step = step(min, max, maxCount)
        val first = ceil(min / step - 1e-9) * step
        val result = ArrayList<Double>()
        var k = 0
        while (true) {
            val v = first + k * step
            if (v > max + step * 1e-9) break
            result += if (kotlin.math.abs(v) < step * 1e-9) 0.0 else v
            k++
        }
        return result
    }

    /** Number of decimals needed to show values of this step (0 for steps ≥ 1). */
    fun decimals(step: Double): Int = if (step >= 1.0) 0 else ceil(-log10(step) - 1e-9).toInt()
}
