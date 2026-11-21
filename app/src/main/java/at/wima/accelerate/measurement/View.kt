package at.wima.accelerate.measurement

/** The views of the screen, in the order of the selection. [key] is used in logs and preferences. */
enum class View(val key: String, val label: String) {
    DEFAULT("default", "Default"),
    BARBELL("barbell", "Hanteltraining"),
    RAW("raw", "Rohwerte"),
    ;

    companion object {
        val FIRST_START = DEFAULT

        /** View with this [key]; null for an unknown key (the caller logs it). */
        fun fromKey(key: String): View? = entries.firstOrNull { it.key == key }
    }
}
