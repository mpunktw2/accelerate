package at.wima.accelerate

import android.content.Context
import at.wima.accelerate.measurement.Curve

/** Remembers which curves are shown (SharedPreferences "display", one Boolean per curve). */
class DisplayStore(context: Context) {

    /** Visible curves; [notStored] are the curves without stored value, they got their first-start value. */
    class Loaded(val visible: Set<Curve>, val notStored: List<Curve>)

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    /** Stored value per curve; a curve without stored value (first start, new curve) gets its [FIRST_START] value. */
    fun load(): Loaded {
        val notStored = Curve.entries.filter { !prefs.contains(key(it)) }
        val visible = Curve.entries.filter {
            if (it in notStored) it in FIRST_START else prefs.getBoolean(key(it), false)
        }.toSet()
        return Loaded(visible, notStored)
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
        val FIRST_START = setOf(Curve.ARES, Curve.AV, Curve.AH)
    }
}
