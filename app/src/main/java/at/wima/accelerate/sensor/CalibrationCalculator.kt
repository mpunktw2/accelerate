package at.wima.accelerate.sensor

import java.util.Locale
import kotlin.math.abs

/**
 * Why a calibration was not accepted. [key] for logs, [textDe] for the screen. [messageDe] is the start of the
 * one-line message (prefix + text); it must fit the message line without being cut (Story 47, addendum 3).
 */
class Rejection(val key: String, val textDe: String, private val prefixDe: String = PREFIX_NOT_OK) {
    val messageDe: String get() = prefixDe + textDe

    companion object {
        const val PREFIX_NOT_OK = "Kalibrierung nicht ok: "

        /** Shorter prefix for the movement rejections, so the instruction fits in the line (addendum 3). */
        const val PREFIX_SHORT = "Kalibrierung: "
    }
}

/** Still phase: gravity vector g from the mean of all still samples. */
class StillEvaluation(
    val samples: Int,
    val spanS: Double,
    val gravity: Vec3?,
    val gravityG: Double,
    val maxDeviationG: Double,
    val rejection: Rejection?,
) {
    fun format(): String = String.format(
        Locale.ROOT, "n=%d span_s=%.2f g=%s g_abs=%.4f max_dev=%.4f",
        samples, spanS, gravity?.format() ?: "na", gravityG, maxDeviationG,
    ) + resultSuffix(rejection)
}

/** Movement phase: direction from the mean horizontal part over the acceleration window; vertical mean for the check. */
class MovementEvaluation(
    val onsetS: Double?,
    val windowSamples: Int,
    val meanHorizontal: Vec3?,
    val meanHorizontalG: Double,
    /** Mean of the part along Z' (signed, g). */
    val meanVerticalG: Double,
    val xAxis: Vec3?,
    val yAxis: Vec3?,
    val rejection: Rejection?,
) {
    fun format(): String = String.format(
        Locale.ROOT, "onset_s=%s window_n=%d mean_o=%s mean_abs=%.4f mean_v=%.4f",
        onsetS?.let { String.format(Locale.ROOT, "%.2f", it) } ?: "none",
        windowSamples, meanHorizontal?.format() ?: "na", meanHorizontalG, meanVerticalG,
    ) + resultSuffix(rejection)
}

private fun resultSuffix(rejection: Rejection?) =
    if (rejection == null) " result=ok" else " result=reject reason=${rejection.key}"

/**
 * Calibration math, pure Kotlin. All limits are in seconds or g, never in sample counts (except the explicit
 * minimum of 2 samples), so a different sample rate does not change the behaviour.
 */
object CalibrationCalculator {
    const val PREPARE_S = 2.0
    const val STILL_DURATION_S = 3.0
    const val STILL_MIN_DATA_S = 1.5
    const val MOVEMENT_TIMEOUT_S = 5.0
    const val ACCEL_WINDOW_S = 0.3
    const val MOVEMENT_THRESHOLD_G = 0.1
    const val GRAVITY_MIN_G = 0.8
    const val GRAVITY_MAX_G = 1.2
    const val MIN_SAMPLES = 2

    private val DE = Locale.GERMANY

    fun evaluateStill(samples: List<Sample>): StillEvaluation {
        val n = samples.size
        val spanS = if (n < 2) 0.0 else (samples.last().timestampNanos - samples.first().timestampNanos) / 1e9
        if (n < MIN_SAMPLES || spanS < STILL_MIN_DATA_S) {
            return StillEvaluation(
                n, spanS, null, 0.0, 0.0,
                Rejection(
                    "still_too_few_data",
                    String.format(
                        DE, "Zu wenige Messwerte beim Stillhalten (%.1f s Daten, mindestens %.1f s nötig)",
                        spanS, STILL_MIN_DATA_S,
                    ),
                ),
            )
        }
        var sum = Vec3(0.0, 0.0, 0.0)
        for (s in samples) sum += Vec3.of(s)
        val g = sum / n.toDouble()
        val maxDev = samples.maxOf { (Vec3.of(it) - g).length }
        val gAbs = g.length
        val rejection = when {
            maxDev > MOVEMENT_THRESHOLD_G -> Rejection("still_moved", "Zu viel Bewegung – bitte still halten")
            gAbs < GRAVITY_MIN_G || gAbs > GRAVITY_MAX_G ->
                Rejection("gravity_implausible", String.format(DE, "Schwerkraft unplausibel (%.2f g)", gAbs))
            else -> null
        }
        return StillEvaluation(n, spanS, g, gAbs, maxDev, rejection)
    }

    /** True when the sample deviates more than the threshold from the still gravity vector. */
    fun isMovement(gravity: Vec3, s: Sample): Boolean = (Vec3.of(s) - gravity).length > MOVEMENT_THRESHOLD_G

    fun noMovement(): Rejection = Rejection("no_movement", "Keine Bewegung erkannt")

    /**
     * Direction from the window samples (all within [onset, onset + ACCEL_WINDOW_S]). Horizontal part
     * o = d − (d·Z')·Z' with d = a − g; X' = mean(o) / |mean(o)|; Y' = Z' × X'.
     */
    fun evaluateMovement(gravity: Vec3, onsetS: Double, window: List<Sample>): MovementEvaluation {
        if (window.size < MIN_SAMPLES) {
            return MovementEvaluation(
                onsetS, window.size, null, 0.0, 0.0, null, null,
                Rejection(
                    "window_too_few",
                    "Zu wenige Messwerte beim Anschieben (${window.size}, mindestens $MIN_SAMPLES) – bitte nochmal",
                ),
            )
        }
        val z = gravity / gravity.length
        var sum = Vec3(0.0, 0.0, 0.0)
        var sumVertical = 0.0
        for (s in window) {
            val d = Vec3.of(s) - gravity
            val vertical = d dot z
            sum += d - z * vertical
            sumVertical += vertical
        }
        val mean = sum / window.size.toDouble()
        val meanAbs = mean.length
        val meanVertical = sumVertical / window.size
        if (meanAbs < MOVEMENT_THRESHOLD_G) {
            return MovementEvaluation(
                onsetS, window.size, mean, meanAbs, meanVertical, null, null,
                Rejection("movement_weak", "zu schwach – zügig ≥ 30 cm schieben", Rejection.PREFIX_SHORT),
            )
        }
        if (abs(meanVertical) > meanAbs) {
            return MovementEvaluation(
                onsetS, window.size, mean, meanAbs, meanVertical, null, null,
                Rejection("movement_vertical", "zu senkrecht – flach schieben", Rejection.PREFIX_SHORT),
            )
        }
        val x = mean / meanAbs
        val yRaw = z cross x
        val y = yRaw / yRaw.length
        return MovementEvaluation(onsetS, window.size, mean, meanAbs, meanVertical, x, y, null)
    }
}
