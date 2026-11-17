package at.wima.accelerate.sensor

import kotlin.math.roundToLong

/** Synthetic data for calibration tests: one full guided run at a fixed sample rate. */
object CalibrationTestData {
    const val S = 1_000_000_000L
    const val T0 = 1000 * S

    val FLAT_G = Vec3(0.0, 0.0, 1.0)

    /** Small fixed noise pattern (± 0.01 g on all axes, alternating). */
    fun noise(i: Int): Vec3 {
        val n = if (i % 2 == 0) 0.01 else -0.01
        return Vec3(n, -n, n)
    }

    /**
     * Runs a procedure from [T0]: samples at [rateHz] during prepare/still (value [still](t)) and movement
     * (value [move](t since movement start)) for [moveDurationS]; afterwards only time passes (100 ms ticks)
     * until the procedure finishes or 10 s more have passed. Each sample also triggers onTime like the app's tick.
     */
    fun run(
        rateHz: Double,
        still: (Int, Double) -> Vec3,
        move: (Double) -> Vec3,
        moveDurationS: Double = 2.0,
        withNoise: Boolean = true,
    ): Pair<CalibrationProcedure, CalibrationProcedure.Step> {
        val p = CalibrationProcedure(T0)
        val stillEndS = CalibrationCalculator.PREPARE_S + CalibrationCalculator.STILL_DURATION_S
        val endS = stillEndS + moveDurationS
        var i = 0
        var step: CalibrationProcedure.Step = p.step()
        while (true) {
            val tS = i / rateHz
            if (tS >= endS) break
            val base = if (tS < stillEndS) still(i, tS) else move(tS - stillEndS)
            val a = if (withNoise) base + noise(i) else base
            val ts = T0 + (tS * S).roundToLong()
            step = p.onSample(Sample(ts, a.x, a.y, a.z))
            if (step is CalibrationProcedure.Step.Finished) return p to step
            step = p.onTime(ts)
            if (step is CalibrationProcedure.Step.Finished) return p to step
            i++
        }
        var t = T0 + (endS * S).roundToLong()
        val limit = t + 10 * S
        while (t <= limit) {
            step = p.onTime(t)
            if (step is CalibrationProcedure.Step.Finished) return p to step
            t += S / 10
        }
        return p to step
    }

    /** Still at [g], then a horizontal push in [direction] (unit) with [accelG] for 0.5 s, then rest. */
    fun push(g: Vec3, direction: Vec3, accelG: Double = 0.3): (Double) -> Vec3 = { t ->
        if (t < 0.5) g + direction * accelG else g
    }

    fun success(step: CalibrationProcedure.Step): CalibrationProcedure.Outcome.Success {
        val finished = step as? CalibrationProcedure.Step.Finished ?: error("not finished: $step")
        return finished.outcome as? CalibrationProcedure.Outcome.Success
            ?: error("rejected: ${(finished.outcome as CalibrationProcedure.Outcome.Rejected).rejection.key}")
    }

    fun rejection(step: CalibrationProcedure.Step): Rejection {
        val finished = step as? CalibrationProcedure.Step.Finished ?: error("not finished: $step")
        return (finished.outcome as? CalibrationProcedure.Outcome.Rejected)?.rejection ?: error("not rejected")
    }
}
