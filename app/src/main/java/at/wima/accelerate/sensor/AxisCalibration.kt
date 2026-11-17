package at.wima.accelerate.sensor

import java.util.Locale
import kotlin.math.abs
import kotlin.math.sqrt

/** Simple 3D vector (sensor coordinates, g). */
data class Vec3(val x: Double, val y: Double, val z: Double) {
    operator fun plus(o: Vec3) = Vec3(x + o.x, y + o.y, z + o.z)
    operator fun minus(o: Vec3) = Vec3(x - o.x, y - o.y, z - o.z)
    operator fun times(s: Double) = Vec3(x * s, y * s, z * s)
    operator fun div(s: Double) = Vec3(x / s, y / s, z / s)
    infix fun dot(o: Vec3) = x * o.x + y * o.y + z * o.z
    infix fun cross(o: Vec3) = Vec3(y * o.z - z * o.y, z * o.x - x * o.z, x * o.y - y * o.x)
    val length: Double get() = sqrt(this dot this)

    /** For logs: "(0.0123, -0.9876, 0.1000)". */
    fun format(): String = String.format(Locale.ROOT, "(%.4f, %.4f, %.4f)", x, y, z)

    companion object {
        fun of(s: Sample) = Vec3(s.ax, s.ay, s.az)
    }
}

/**
 * Result of a calibration: axes of the movement-oriented system in sensor coordinates and the gravity magnitude.
 * X' = movement direction, Y' = lateral (left when X' is forward and Z' is up), Z' = up.
 */
class AxisCalibration(
    val xAxis: Vec3,
    val yAxis: Vec3,
    val zAxis: Vec3,
    val gravityG: Double,
    val calibratedAtMillis: Long,
) {
    /** Transforms a raw sample: ax = X'·a, ay = Y'·a, az = Z'·a − |g|. Timestamp unchanged. */
    fun apply(raw: Sample): Sample {
        val a = Vec3.of(raw)
        return Sample(raw.timestampNanos, xAxis dot a, yAxis dot a, (zAxis dot a) - gravityG)
    }

    /** One line for storage: "1;xx;xy;xz;yx;yy;yz;zx;zy;zz;g;epochMillis". */
    fun encode(): String {
        val numbers = listOf(xAxis.x, xAxis.y, xAxis.z, yAxis.x, yAxis.y, yAxis.z, zAxis.x, zAxis.y, zAxis.z, gravityG)
        return (listOf(FORMAT_VERSION) + numbers.map { it.toString() } + calibratedAtMillis.toString())
            .joinToString(SEPARATOR)
    }

    fun format(): String = "X'=${xAxis.format()} Y'=${yAxis.format()} Z'=${zAxis.format()} " +
        String.format(Locale.ROOT, "g_abs=%.4f at_ms=%d", gravityG, calibratedAtMillis)

    /** Why a calibration (e.g. a stored one) is not usable. [key] for logs, [textDe] for the screen. */
    class Invalid(val key: String, val textDe: String)

    sealed class DecodeResult {
        class Ok(val calibration: AxisCalibration) : DecodeResult()
        class Error(val invalid: Invalid) : DecodeResult()
    }

    /** Checks unit length, orthogonality, right-handedness, gravity range and time; null when valid. */
    fun validate(): Invalid? {
        for ((name, axis) in listOf("X'" to xAxis, "Y'" to yAxis, "Z'" to zAxis)) {
            if (abs(axis.length - 1.0) > AXIS_TOLERANCE) {
                return Invalid("axis_not_unit", "Achse $name hat nicht Länge 1")
            }
        }
        if (abs(xAxis dot yAxis) > AXIS_TOLERANCE || abs(xAxis dot zAxis) > AXIS_TOLERANCE ||
            abs(yAxis dot zAxis) > AXIS_TOLERANCE
        ) {
            return Invalid("axes_not_orthogonal", "Achsen stehen nicht senkrecht aufeinander")
        }
        if (((zAxis cross xAxis) - yAxis).length > AXIS_TOLERANCE) {
            return Invalid("not_right_handed", "Achsen nicht rechtshändig")
        }
        if (gravityG < CalibrationCalculator.GRAVITY_MIN_G || gravityG > CalibrationCalculator.GRAVITY_MAX_G) {
            return Invalid("gravity_out_of_range", String.format(Locale.GERMANY, "Schwerkraft %.2f g unplausibel", gravityG))
        }
        if (calibratedAtMillis <= 0) {
            return Invalid("bad_time", "Zeitpunkt ungültig")
        }
        return null
    }

    companion object {
        const val FORMAT_VERSION = "1"
        const val SEPARATOR = ";"
        const val FIELD_COUNT = 12
        const val AXIS_TOLERANCE = 1e-3

        fun decode(text: String): DecodeResult {
            val fields = text.split(SEPARATOR)
            if (fields[0] != FORMAT_VERSION) {
                return error("bad_version", "unbekannte Formatversion „${fields[0]}“")
            }
            if (fields.size != FIELD_COUNT) {
                return error("bad_field_count", "${fields.size} statt $FIELD_COUNT Felder")
            }
            val numbers = ArrayList<Double>()
            for (i in 1..10) {
                val v = fields[i].toDoubleOrNull()
                if (v == null || !v.isFinite()) {
                    return error("bad_number", "Feld ${i + 1} ist keine gültige Zahl („${fields[i]}“)")
                }
                numbers += v
            }
            val millis = fields[11].toLongOrNull()
                ?: return error("bad_time", "Zeitpunkt ist keine gültige Zahl („${fields[11]}“)")
            val calibration = AxisCalibration(
                Vec3(numbers[0], numbers[1], numbers[2]),
                Vec3(numbers[3], numbers[4], numbers[5]),
                Vec3(numbers[6], numbers[7], numbers[8]),
                numbers[9],
                millis,
            )
            val invalid = calibration.validate()
            return if (invalid == null) DecodeResult.Ok(calibration) else DecodeResult.Error(invalid)
        }

        private fun error(key: String, textDe: String) = DecodeResult.Error(Invalid(key, textDe))
    }
}
