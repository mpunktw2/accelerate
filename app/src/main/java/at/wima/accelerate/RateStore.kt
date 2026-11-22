package at.wima.accelerate

import android.content.Context
import at.wima.accelerate.sensor.SampleRate

/** Remembers the selected sample rate (SharedPreferences "sensor", Story 47). */
class RateStore(context: Context) {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    /** Stored key; null when nothing is stored yet (first start). Unknown keys are handled by the caller. */
    fun loadKey(): String? = try {
        prefs.getString(KEY, null)
    } catch (e: ClassCastException) {
        WRONG_TYPE
    }

    /** Returns false when the system could not write the value. */
    fun save(rate: SampleRate): Boolean = prefs.edit().putString(KEY, rate.key).commit()

    companion object {
        const val PREFS_NAME = "sensor"
        const val KEY = "rate"

        /** Returned by [loadKey] when the stored value is not a string; not a valid rate key. */
        const val WRONG_TYPE = "<wrong type>"
    }
}
