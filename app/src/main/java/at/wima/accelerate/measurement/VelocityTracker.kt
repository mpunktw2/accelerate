package at.wima.accelerate.measurement

import at.wima.accelerate.sensor.Attitude
import at.wima.accelerate.sensor.SensorReading
import at.wima.accelerate.sensor.Vec3
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.ceil
import kotlin.math.sqrt

/**
 * Vertical velocity of the barbell in m/s for one measurement (Story 51). Pure Kotlin, causal: each value is computed
 * once when its reading arrives and never changed afterwards.
 *
 * Rest: every value of at least [REST_MIN_S] fulfils |w| < [REST_GYRO_DPS] and ||a| − 1| < [REST_ACCEL_G]; it ends with
 * the first value that does not. From the confirmation of a rest on, v = 0; the values before the confirmation keep
 * their integrated value. Outside a rest v(i) = v(i−1) + (a·u − g_rest) · [STANDARD_GRAVITY] / rate, with g_rest the
 * mean of a·u over the last rest (u = "up" from roll and pitch, [Attitude.up]). Before the first rest v = 0.
 * Attitude check: in a running rest the angle between u and the direction of a, both summed over the last
 * [REST_MIN_S], is compared with [ATTITUDE_MAX_DEG] (Story 51, deviation 2).
 * Saturation (Story 51, addendum 4): once one gyro axis reaches [SATURATION_DPS], the attitude is no longer reliable;
 * v = 0 from that value on, without integration, until the next confirmed rest.
 */
class VelocityTracker(private val rateHz: Int) {

    init {
        require(rateHz > 0) { "rate must be positive, got $rateHz" }
    }

    sealed class Event {
        /** A rest was confirmed; it started at sample [startIndex]. */
        class RestStart(val startIndex: Int) : Event()

        /** A rest ended at sample [index]: its length, g_rest (mean a·u) and the attitude angle over the whole rest. */
        class RestEnd(val index: Int, val durationS: Double, val gravityG: Double, val attitudeDeg: Double) : Event()

        /** The attitude check changed its verdict at sample [index]. */
        class AttitudeChanged(val index: Int, val uncertain: Boolean, val angleDeg: Double) : Event()

        /** One gyro axis reached [SATURATION_DPS] at sample [index] ([dps] = largest axis); v = 0 until the next rest. */
        class Saturated(val index: Int, val dps: Double) : Event()

        /** The rest confirmed at sample [index] ends a saturation: v is computed again. */
        class Resumed(val index: Int) : Event()
    }

    /**
     * Velocity of one sample, its specific force [f] in m/s² (Story 72, [Power.specificForce]) and what happened at
     * this sample (usually nothing).
     */
    class Step(val v: Double, val f: Double, val events: List<Event>)

    /** Number of values a rest needs before it is confirmed. */
    val restSamples: Int = ceil(REST_MIN_S * rateHz - 1e-9).toInt()

    /** Confirmed rests so far (including a running one). */
    var restCount = 0
        private set

    /** Verdict of the last attitude check (false before the first rest). */
    var attitudeUncertain = false
        private set

    private var index = -1
    private var v = 0.0
    private var gravity: Double? = null
    private var inRest = false
    private var saturated = false
    private var candidate = 0
    private var sumAu = 0.0
    private var sumA = ZERO
    private var sumU = ZERO
    private val windowA = arrayOfNulls<Vec3>(restSamples)
    private val windowU = arrayOfNulls<Vec3>(restSamples)

    fun next(reading: SensorReading): Step {
        index++
        val events = ArrayList<Event>(1)
        val u = Attitude.up(reading.roll, reading.pitch)
        val a = Vec3.of(reading.sample)
        val au = a dot u
        val w = sqrt(reading.wx * reading.wx + reading.wy * reading.wy + reading.wz * reading.wz)
        val calm = w < REST_GYRO_DPS && abs(a.length - 1.0) < REST_ACCEL_G
        val wAxis = maxOf(abs(reading.wx), abs(reading.wy), abs(reading.wz))
        if (wAxis >= SATURATION_DPS && !saturated) {
            saturated = true
            events += Event.Saturated(index, wAxis)
        }
        if (calm) {
            if (candidate == 0) {
                sumAu = 0.0
                sumA = ZERO
                sumU = ZERO
            }
            windowA[candidate % restSamples] = a
            windowU[candidate % restSamples] = u
            candidate++
            sumAu += au
            sumA += a
            sumU += u
        } else {
            if (inRest) {
                val g = sumAu / candidate
                gravity = g
                events += Event.RestEnd(index, candidate.toDouble() / rateHz, g, angleDeg(sumA, sumU))
                inRest = false
            }
            candidate = 0
        }
        if (calm && candidate >= restSamples) {
            if (!inRest) {
                inRest = true
                restCount++
                events += Event.RestStart(index - candidate + 1)
            }
            if (saturated) {
                saturated = false
                events += Event.Resumed(index)
            }
            v = 0.0
            checkAttitude(events)
        } else if (saturated) {
            v = 0.0
        } else {
            val g = gravity
            if (g != null) v += (au - g) * STANDARD_GRAVITY / rateHz
        }
        // Story 72: f with the g_rest in effect for this sample (the same one v used); v itself is not touched
        return Step(v, Power.specificForce(au, gravity), events)
    }

    /** Angle between the summed directions of a and u over the last [restSamples] values. */
    private fun checkAttitude(events: MutableList<Event>) {
        var sa = ZERO
        var su = ZERO
        for (k in 0 until restSamples) {
            sa += windowA[k]!!
            su += windowU[k]!!
        }
        val angle = angleDeg(sa, su)
        val uncertain = angle > ATTITUDE_MAX_DEG
        if (uncertain != attitudeUncertain) {
            attitudeUncertain = uncertain
            events += Event.AttitudeChanged(index, uncertain, angle)
        }
    }

    companion object {
        /** Rest: angular velocity |w| below this (°/s). */
        const val REST_GYRO_DPS = 100.0

        /** Rest: ||a| − 1 g| below this (g). */
        const val REST_ACCEL_G = 0.1

        /** Rest: minimum length (s). */
        const val REST_MIN_S = 0.25

        /** Attitude check: largest accepted angle between u and the direction of a in a rest (°). */
        const val ATTITUDE_MAX_DEG = 10.0

        /** Saturation: one gyro axis at or above this (°/s) makes v not computable until the next rest. */
        const val SATURATION_DPS = 1990.0

        /** m/s² per g. */
        const val STANDARD_GRAVITY = 9.80665

        private val ZERO = Vec3(0.0, 0.0, 0.0)

        fun angleDeg(a: Vec3, b: Vec3): Double {
            val c = (a dot b) / (a.length * b.length)
            return Math.toDegrees(acos(c.coerceIn(-1.0, 1.0)))
        }
    }
}
