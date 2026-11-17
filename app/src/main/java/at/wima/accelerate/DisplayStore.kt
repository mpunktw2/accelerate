package at.wima.accelerate

import android.content.Context
import at.wima.accelerate.measurement.Curve

/** Remembers which curves are shown (SharedPreferences "display", one Boolean per curve). */
class DisplayStore(context: Context) {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    /** Stored visible curves; null when nothing is stored yet (first start). */
    fun load(): Set<Curve>? {
        if (Curve.entries.none { prefs.contains(key(it)) }) return null
        return Curve.entries.filter { prefs.getBoolean(key(it), false) }.toSet()
    }

    /** Returns false when the system could not write the values. */
    fun save(visible: Set<Curve>): Boolean {
        val editor = prefs.edit()
        for (c in Curve.entries) editor.putBoolean(key(c), c in visible)
        return editor.commit()
    }

    private fun key(c: Curve) = "show_${c.key}"

    companion object {
        const val PREFS_NAME = "display"
        val FIRST_START = setOf(Curve.ARES)
    }
}
