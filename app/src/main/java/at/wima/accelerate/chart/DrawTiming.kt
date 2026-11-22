package at.wima.accelerate.chart

import java.util.Locale

/**
 * Duration of drawing the chart (Story 47, R7/D3): collected per frame, reset at the start of a measurement and
 * written to the log at its stop ("DRAW frames=… mean_ms=… max_ms=…"). Main thread only. Pure Kotlin.
 */
object DrawTiming {
    private var frames = 0L
    private var sumNanos = 0L
    private var maxNanos = 0L

    fun reset() {
        frames = 0
        sumNanos = 0
        maxNanos = 0
    }

    fun record(nanos: Long) {
        frames++
        sumNanos += nanos
        if (nanos > maxNanos) maxNanos = nanos
    }

    /** Log text of the frames since [reset]; "frames=0" when nothing was drawn. */
    fun summary(): String {
        if (frames == 0L) return "frames=0"
        return String.format(
            Locale.ROOT, "frames=%d mean_ms=%.2f max_ms=%.2f", frames, sumNanos / 1e6 / frames, maxNanos / 1e6,
        )
    }
}
