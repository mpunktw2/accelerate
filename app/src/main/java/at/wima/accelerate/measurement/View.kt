package at.wima.accelerate.measurement

import androidx.annotation.StringRes
import at.wima.accelerate.R

/**
 * The views ("Profile") of the screen, in the order of the selection. [key] is used in logs and preferences,
 * [label] is the name shown on screen (strings.xml).
 */
enum class View(val key: String, @StringRes val label: Int) {
    DEFAULT("default", R.string.view_default),
    BARBELL("barbell", R.string.view_barbell),
    JUMP("jump", R.string.view_jump),
    RAW("raw", R.string.view_raw),
    ;

    companion object {
        val FIRST_START = DEFAULT

        /** View with this [key]; null for an unknown key (the caller logs it). */
        fun fromKey(key: String): View? = entries.firstOrNull { it.key == key }
    }
}
