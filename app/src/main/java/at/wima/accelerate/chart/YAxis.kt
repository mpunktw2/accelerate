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
 * Story 72, power P (W): at least [MIN_RANGE_POWER_W]; the bottom reaches at most as far down as the top is high
 * ([forPower]); without data [DEFAULT_POWER]. Pure Kotlin.
 */
class YAxis {
    var range: YRange = DEFAULT
        private set

    /** True when [range] is the default because no visible curve has data. */
    var isDefault: Boolean = true
        private set

    /** Default range for the [visible] curves: [DEFAULT_POWER] when P is shown (Story 72), else [DEFAULT]. */
    fun reset(visible: Set<Curve> = emptySet()) {
        range = defaultFor(visible)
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
            reset(visible)
        } else {
            range = req
            isDefault = false
        }
    }

    companion object {
        const val MARGIN_FRACTION = 0.1
        const val MIN_RANGE = 2.0
        val DEFAULT = YRange(-1.0, 1.0)

        /** Story 72 (F6): smallest range of the power axis in W. */
        const val MIN_RANGE_POWER_W = 200.0

        /** Story 72 (F9): power axis without data, in W. */
        val DEFAULT_POWER = YRange(-500.0, 2000.0)

        fun defaultFor(visible: Set<Curve>): YRange = if (Curve.P in visible) DEFAULT_POWER else DEFAULT

        /**
         * Range for the data min/max: 10 % margin; below [minRange] extended symmetrically to exactly [minRange]
         * (default 2 g or m/s).
         */
        fun forData(dataMin: Double, dataMax: Double, minRange: Double = MIN_RANGE): YRange {
            val span = dataMax - dataMin
            if (span < minRange) {
                val pad = (minRange - span) / 2
                return YRange(dataMin - pad, dataMax + pad)
            }
            val margin = span * MARGIN_FRACTION
            return YRange(dataMin - margin, dataMax + margin)
        }

        /**
         * Story 72 (F6, Nachtrag 1), power: top = data max + 10 % of the data max (positive part only);
         * bottom = max(bottom of [forData], −top), so strongly negative power (lowering, setting down) runs out at the
         * bottom; below [MIN_RANGE_POWER_W] extended symmetrically. With a data max at or below 0 the rule has no
         * meaning: [forData] unchanged.
         */
        fun forPower(dataMin: Double, dataMax: Double): YRange {
            val r = forData(dataMin, dataMax, MIN_RANGE_POWER_W)
            if (dataMax <= 0.0) return r
            var hi = dataMax + dataMax * MARGIN_FRACTION
            var lo = maxOf(r.min, -hi)
            val width = hi - lo
            if (width < MIN_RANGE_POWER_W) {
                val pad = (MIN_RANGE_POWER_W - width) / 2
                lo -= pad
                hi += pad
            }
            return YRange(lo, hi)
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
            // Story 72: P is the only visible curve of Hanteltraining when shown (exclusive view)
            if (Curve.P in visible) return forPower(lo, hi)
            return forData(lo, hi, visible.maxOf { it.minYRange })
        }
    }
}
