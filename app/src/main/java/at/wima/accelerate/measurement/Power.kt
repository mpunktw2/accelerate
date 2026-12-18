package at.wima.accelerate.measurement

/**
 * Power that the athlete brings into the barbell (Story 72): P = m · f · v, with the specific force f in the same frame
 * as v ([VelocityTracker]). Pure Kotlin.
 */
object Power {
    /**
     * f in m/s²: g0 · (a·u − g_rest + 1) with [gravityG] = g_rest of the last rest; before the first rest (null)
     * g0 · a·u. [au] = a·u in g.
     */
    fun specificForce(au: Double, gravityG: Double?): Double =
        if (gravityG == null) au * VelocityTracker.STANDARD_GRAVITY
        else (au - gravityG + 1.0) * VelocityTracker.STANDARD_GRAVITY

    /** P in W for [massKg], f in m/s² and v in m/s; 0 wherever v is 0. */
    fun of(massKg: Double, f: Double, v: Double): Double = massKg * f * v
}
