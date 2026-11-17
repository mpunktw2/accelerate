package at.wima.accelerate

import android.content.Context
import at.wima.accelerate.sensor.AxisCalibration

/** Keeps the calibration in the app's SharedPreferences (one text line, format see [AxisCalibration.encode]). */
class CalibrationStore(context: Context) {

    sealed class LoadResult {
        object None : LoadResult()
        class Loaded(val calibration: AxisCalibration) : LoadResult()
        class Invalid(val invalid: AxisCalibration.Invalid, val stored: String) : LoadResult()
    }

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun load(): LoadResult {
        val text = try {
            prefs.getString(KEY, null)
        } catch (e: ClassCastException) {
            return LoadResult.Invalid(AxisCalibration.Invalid("wrong_type", "falscher Datentyp"), "?")
        } ?: return LoadResult.None
        return when (val r = AxisCalibration.decode(text)) {
            is AxisCalibration.DecodeResult.Ok -> LoadResult.Loaded(r.calibration)
            is AxisCalibration.DecodeResult.Error -> LoadResult.Invalid(r.invalid, text)
        }
    }

    /** Returns false when the system could not write the value. */
    fun save(calibration: AxisCalibration): Boolean = prefs.edit().putString(KEY, calibration.encode()).commit()

    /** Returns false when the system could not remove the value. */
    fun clear(): Boolean = prefs.edit().remove(KEY).commit()

    companion object {
        const val PREFS_NAME = "calibration"
        const val KEY = "calibration_v1"
    }
}
