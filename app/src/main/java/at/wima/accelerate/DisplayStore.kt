package at.wima.accelerate

import android.content.Context
import at.wima.accelerate.measurement.Curve
import at.wima.accelerate.measurement.CurveVisibility
import at.wima.accelerate.measurement.View

/** Remembers which curves are shown (SharedPreferences "display", one Boolean per curve). */
class DisplayStore(context: Context) {

    /**
     * Visible curves; [notStored] are the curves without stored value, they got their first-start value;
     * [repairedViews] had no visible curve stored and got their first-start curves (Story 58, addendum 2);
     * [narrowedViews] are exclusive views that had more than one visible curve stored (Story 72).
     */
    class Loaded(
        val visible: Set<Curve>,
        val notStored: List<Curve>,
        val repairedViews: List<View>,
        val narrowedViews: List<View> = emptyList(),
    )

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun load(): Loaded = resolve { c -> if (prefs.contains(key(c))) prefs.getBoolean(key(c), false) else null }

    /** Returns false when the system could not write the values. */
    fun save(visible: Set<Curve>): Boolean {
        val editor = prefs.edit()
        for (c in Curve.entries) editor.putBoolean(key(c), c in visible)
        return editor.commit()
    }

    private fun key(c: Curve) = "show_${c.key}"

    companion object {
        const val PREFS_NAME = "display"
        val FIRST_START = setOf(Curve.ARES, Curve.V, Curve.S)

        /**
         * Visible curves from the stored values ([stored] null = no value): a curve without stored value gets its
         * [FIRST_START] value; a view without any visible curve gets its [FIRST_START] curves; an exclusive view with
         * several keeps the first (Story 72). Pure function.
         */
        fun resolve(stored: (Curve) -> Boolean?): Loaded {
            val notStored = Curve.entries.filter { stored(it) == null }
            // Curves outside the chart are never visible (Story 53, addendum 1)
            val visible = Curve.entries.filter { it.inChart && (stored(it) ?: (it in FIRST_START)) }.toSet()
            val repaired = CurveVisibility.repair(visible, FIRST_START)
            return Loaded(repaired.visible, notStored, repaired.repairedViews, repaired.narrowedViews)
        }
    }
}
