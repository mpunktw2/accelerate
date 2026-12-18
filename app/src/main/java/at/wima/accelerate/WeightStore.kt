package at.wima.accelerate

import android.content.Context
import at.wima.accelerate.measurement.Weight

/** Remembers the weight of the barbell in 1/100 kg (SharedPreferences "barbell", Story 72). */
class WeightStore(context: Context) {

    sealed class Loaded {
        /** Nothing stored yet (first start). */
        object None : Loaded()
        class Ok(val weight: Weight) : Loaded()

        /** Stored value not usable: [value] for the log. */
        class Invalid(val value: String) : Loaded()
    }

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun load(): Loaded {
        if (!prefs.contains(KEY)) return Loaded.None
        val stored = try {
            prefs.getInt(KEY, 0)
        } catch (e: ClassCastException) {
            return Loaded.Invalid("<wrong type>")
        }
        return Weight.ofStored(stored)?.let { Loaded.Ok(it) } ?: Loaded.Invalid(stored.toString())
    }

    /** Returns false when the system could not write the value. */
    fun save(weight: Weight): Boolean = prefs.edit().putInt(KEY, weight.hundredthsKg).commit()

    companion object {
        const val PREFS_NAME = "barbell"
        const val KEY = "weight_hundredths_kg"
    }
}
