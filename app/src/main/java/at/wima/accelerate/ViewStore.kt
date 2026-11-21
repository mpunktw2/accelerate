package at.wima.accelerate

import android.content.Context
import at.wima.accelerate.measurement.View

/** Remembers the selected view (SharedPreferences "view"). */
class ViewStore(context: Context) {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    /** Stored key; null when nothing is stored yet (first start). Unknown keys are handled by the caller. */
    fun loadKey(): String? = try {
        prefs.getString(KEY, null)
    } catch (e: ClassCastException) {
        WRONG_TYPE
    }

    /** Returns false when the system could not write the value. */
    fun save(view: View): Boolean = prefs.edit().putString(KEY, view.key).commit()

    companion object {
        const val PREFS_NAME = "view"
        const val KEY = "view"

        /** Returned by [loadKey] when the stored value is not a string; not a valid view key. */
        const val WRONG_TYPE = "<wrong type>"
    }
}
