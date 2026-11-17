package at.wima.accelerate.chart

/** Visible time range [start, end] in s. Zoom and pan only in time; pure Kotlin. */
data class TimeViewport(val start: Double, val end: Double) {
    val span: Double get() = end - start

    /**
     * Zoom by [factor] (> 1 = zoom in) around [focusS], limited to [MIN_VIEW_SPAN_S] … whole measurement,
     * then kept inside [0, durationS].
     */
    fun zoom(factor: Double, focusS: Double, durationS: Double): TimeViewport {
        if (factor <= 0.0) return this
        val maxSpan = maxOf(durationS, MIN_VIEW_SPAN_S)
        val newSpan = (span / factor).coerceIn(MIN_VIEW_SPAN_S, maxSpan)
        val ratio = if (span > 0) ((focusS - start) / span).coerceIn(0.0, 1.0) else 0.5
        val newStart = focusS - ratio * newSpan
        return clamp(newStart, newSpan, durationS)
    }

    /** Shifts by [deltaS] (positive = later times), kept inside [0, durationS]. */
    fun pan(deltaS: Double, durationS: Double): TimeViewport = clamp(start + deltaS, span, durationS)

    companion object {
        const val MIN_VIEW_SPAN_S = 0.2
        const val LIVE_MIN_END_S = 5.0
        const val LIVE_LEAD_S = 1.0

        /** While measuring: 0 … max(5 s, last time + 1 s); [previousEnd] only grows. */
        fun live(lastTimeS: Double?, previousEnd: Double = LIVE_MIN_END_S): TimeViewport {
            val needed = if (lastTimeS == null) LIVE_MIN_END_S else lastTimeS + LIVE_LEAD_S
            return TimeViewport(0.0, maxOf(previousEnd, LIVE_MIN_END_S, needed))
        }

        /** After stop and on double tap: the whole measurement (at least the minimum span). */
        fun full(durationS: Double): TimeViewport = TimeViewport(0.0, maxOf(durationS, MIN_VIEW_SPAN_S))

        private fun clamp(start: Double, span: Double, durationS: Double): TimeViewport {
            val maxEnd = maxOf(durationS, MIN_VIEW_SPAN_S)
            val s = start.coerceIn(0.0, maxOf(0.0, maxEnd - span))
            return TimeViewport(s, s + span)
        }
    }
}
