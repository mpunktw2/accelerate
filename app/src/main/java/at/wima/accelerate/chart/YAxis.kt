package at.wima.accelerate.chart

import at.wima.accelerate.measurement.Curve
import at.wima.accelerate.measurement.Recording

/** Visible value range of the y axis, in the unit of the curves (g or m/s). */
data class YRange(val min: Double, val max: Double) {
    fun union(o: YRange) = YRange(minOf(min, o.min), maxOf(max, o.max))
}

/**
 * y axis rules: 10 % margin, at least a range of 2 (g or m/s, symmetric), only visible curves.
 * Live the range only grows ([grow]); toggling a curve or stopping determines it anew ([recompute]).
 * Pure Kotlin.
 */
class YAxis {
    var range: YRange = DEFAULT
        private set

    /** True when [range] is the default because no visible curve has data. */
    var isDefault: Boolean = true
        private set

    fun reset() {
        range = DEFAULT
        isDefault = true
    }

    /** Live: extends the range to the required one, never shrinks. */
    fun grow(rec: Recording?, visible: Set<Curve>) {
        val req = required(rec, visible) ?: return
        range = if (isDefault) req else range.union(req)
        isDefault = false
    }

    /** Toggle or stop: exactly the required range (may shrink); default when nothing visible has data. */
    fun recompute(rec: Recording?, visible: Set<Curve>) {
        val req = required(rec, visible)
        if (req == null) {
            reset()
        } else {
            range = req
            isDefault = false
        }
    }

    companion object {
        const val MARGIN_FRACTION = 0.1
        const val MIN_RANGE = 2.0
        val DEFAULT = YRange(-1.0, 1.0)

        /** Range for the data min/max: 10 % margin; below 2 extended symmetrically to exactly 2 (g or m/s). */
        fun forData(dataMin: Double, dataMax: Double): YRange {
            val span = dataMax - dataMin
            if (span < MIN_RANGE) {
                val pad = (MIN_RANGE - span) / 2
                return YRange(dataMin - pad, dataMax + pad)
            }
            val margin = span * MARGIN_FRACTION
            return YRange(dataMin - margin, dataMax + margin)
        }

        /** Required range over the visible curves; null without visible curves or data. */
        fun required(rec: Recording?, visible: Set<Curve>): YRange? {
            if (rec == null || rec.size == 0 || visible.isEmpty()) return null
            var lo = Double.POSITIVE_INFINITY
            var hi = Double.NEGATIVE_INFINITY
            for (c in visible) {
                lo = minOf(lo, rec.min(c)!!)
                hi = maxOf(hi, rec.max(c)!!)
            }
            return forData(lo, hi)
        }
    }
}
