package at.wima.accelerate

import android.content.Context

/** Remembers a manual disconnect across restarts (SharedPreferences "connection"). */
class ConnectionStore(context: Context) {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadManualDisconnect(): Boolean = prefs.getBoolean(KEY_MANUAL_DISCONNECT, false)

    /** Returns false when the system could not write the value. */
    fun saveManualDisconnect(value: Boolean): Boolean =
        prefs.edit().putBoolean(KEY_MANUAL_DISCONNECT, value).commit()

    companion object {
        const val PREFS_NAME = "connection"
        const val KEY_MANUAL_DISCONNECT = "manual_disconnect"
    }
}
