package at.wima.accelerate.sensor

import kotlin.math.cos
import kotlin.math.sin

/**
 * Vertical and horizontal acceleration from the attitude angles of the sensor (Story 49). Pure Kotlin.
 *
 * WitMotion: rotation order Z-Y-X, roll φ about X, pitch θ about Y, yaw ψ about Z, so R = Rz(ψ)·Ry(θ)·Rx(φ) maps
 * sensor to room coordinates (assumption A1), positive angles turn right-handed (A2), room Z is up (A3).
 * "Up" in sensor coordinates is the third row of R: u = (−sin θ, sin φ·cos θ, cos φ·cos θ). Yaw drops out.
 * At rest the accelerometer reads +1 g along u (A4, Story 41).
 */
object Attitude {
    /** Gravity in g that is subtracted from the vertical part. */
    const val G = 1.0

    /** Unit vector "up" (opposite to gravity) in sensor coordinates; angles in degrees. */
    fun up(rollDeg: Double, pitchDeg: Double): Vec3 {
        val phi = Math.toRadians(rollDeg)
        val theta = Math.toRadians(pitchDeg)
        return Vec3(-sin(theta), sin(phi) * cos(theta), cos(phi) * cos(theta))
    }

    /** a_vertical = a·u − G (g). Positive = upward acceleration. */
    fun vertical(a: Vec3, u: Vec3): Double = (a dot u) - G

    /** a_horizontal = |a − (a·u)·u| (g), always ≥ 0. */
    fun horizontal(a: Vec3, u: Vec3): Double = (a - u * (a dot u)).length

    /** Vertical and horizontal acceleration of one reading. */
    fun of(r: SensorReading): Pair<Double, Double> {
        val u = up(r.roll, r.pitch)
        val a = Vec3.of(r.sample)
        return vertical(a, u) to horizontal(a, u)
    }
}
