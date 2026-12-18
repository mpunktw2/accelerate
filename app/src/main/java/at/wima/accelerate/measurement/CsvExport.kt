package at.wima.accelerate.measurement

import at.wima.accelerate.sensor.AxisCalibration
import at.wima.accelerate.sensor.Vec3
import java.time.Instant
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs

/**
 * Everything the CSV head needs besides the recording itself (Story 50, R4). Fixed when the measurement starts,
 * except [endText] (when it stops).
 */
data class ExportInfo(
    /** e.g. "Accelerate 53 (Dev)". */
    val appVersion: String,
    /** Wall-clock time of the start, with its zone. */
    val start: ZonedDateTime,
    val view: View,
    /** Name of the profile as shown in the app, e.g. "Hanteltraining". */
    val profileName: String,
    /** Selected rate in Hz (file name). */
    val rateHz: Int,
    /** Selected rate as shown under "Rate gewählt", e.g. "50 Hz" or "50 Hz – nicht bestätigt". */
    val rateText: String,
    val sensorAddress: String,
    /** Bandwidth register 0x1F as read back last before the start; null when it was not read. */
    val bandwidthRegister: Int?,
    /** Calibration used for the Default curves; ignored in other views. */
    val calibration: AxisCalibration?,
    /** Labels of the recording's curves as shown in the app, e.g. "Z", "XY". */
    val curveLabels: List<String>,
    /** How the measurement ended, e.g. "Stopp" or "Verbindung verloren". */
    val endText: String,
    /** Weight of the barbell (Story 72); only in Hanteltraining, null in other views. */
    val weight: Weight? = null,
)

/** Result of [CsvExport.write]: lines written (head included) and values that were not finite (written as "NaN"). */
data class CsvResult(val lines: Int, val nonFinite: Int)

/**
 * CSV file of one measurement for German Excel (Story 50, R4/R5): ';' separated, decimal comma, UTF-8 with BOM,
 * "\r\n". Head lines "key;value", an empty line, the column line, one line per sample. Pure Kotlin.
 */
object CsvExport {
    const val SEP = ';'
    const val EOL = "\r\n"
    const val BOM = '﻿'

    const val TIME_DECIMALS = 4
    const val ACCEL_DECIMALS = 5
    const val RATE_DECIMALS = 3
    const val ANGLE_DECIMALS = 3
    const val CALIBRATION_DECIMALS = 4

    /** Fixed profile names in the file name (F1: German and readable). */
    private fun fileKey(view: View): String = when (view) {
        View.DEFAULT -> "default"
        View.BARBELL -> "hanteltraining"
        View.JUMP -> "reaktivsprung"
        View.RAW -> throw IllegalArgumentException("no measurement in view ${view.key}")
    }

    val RAW_COLUMNS = listOf(
        "ax_g", "ay_g", "az_g", "wx_dps", "wy_dps", "wz_dps", "roll_deg", "pitch_deg", "yaw_deg",
    )

    /** Decimals of the raw values, in the order of [RAW_COLUMNS]. */
    private val RAW_DECIMALS = intArrayOf(
        ACCEL_DECIMALS, ACCEL_DECIMALS, ACCEL_DECIMALS,
        ANGLE_DECIMALS, ANGLE_DECIMALS, ANGLE_DECIMALS,
        ANGLE_DECIMALS, ANGLE_DECIMALS, ANGLE_DECIMALS,
    )

    private val FILE_DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss", Locale.ROOT)
    private val HEAD_DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss xxx", Locale.ROOT)
    private val SUBJECT_DATE = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm:ss", Locale.ROOT)
    private val CALIBRATION_DATE = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm", Locale.ROOT)

    /** e.g. "accelerate_2026-11-22_10-15-30_hanteltraining_50Hz.csv". */
    fun fileName(info: ExportInfo): String =
        "accelerate_${info.start.format(FILE_DATE)}_${fileKey(info.view)}_${info.rateHz}Hz.csv"

    /** Subject of the share intent, e.g. "Accelerate – Hanteltraining 22.11.2026 10:15:30 (50 Hz, 1003 Werte)". */
    fun subject(info: ExportInfo, samples: Int): String =
        "Accelerate – ${info.profileName} ${info.start.format(SUBJECT_DATE)} (${info.rateHz} Hz, $samples Werte)"

    /** Writes the whole file; the recording needs at least 2 samples with a time span (a rate). */
    fun write(out: Appendable, info: ExportInfo, rec: Recording): CsvResult {
        val rate = requireNotNull(rec.rateHz()) { "no rate: ${rec.size} samples" }
        val duration = requireNotNull(rec.durationS())
        require(info.curveLabels.size == rec.curves.size) {
            "expected ${rec.curves.size} curve labels for ${rec.curves}, got ${info.curveLabels.size}"
        }
        var lines = 0
        var nonFinite = 0
        val sb = StringBuilder(256)

        fun line(text: CharSequence) {
            out.append(text).append(EOL)
            lines++
        }

        fun head(key: String, value: String) = line("$key$SEP$value")

        out.append(BOM)
        head("App", info.appVersion)
        head("Start", "${info.start.format(HEAD_DATE)} (${info.start.zone.id})")
        head("Profil", info.profileName)
        head("Rate gewählt", info.rateText)
        head("Rate gemessen", "${fixed(rate, RATE_DECIMALS)} Hz")
        head("Werte", rec.size.toString())
        head("Dauer", "${fixed(duration, RATE_DECIMALS)} s")
        head("Sensor", info.sensorAddress)
        head(
            "Bandbreite (Register 0x1F)",
            info.bandwidthRegister?.let { String.format(Locale.ROOT, "0x%02X", it) } ?: "nicht gelesen",
        )
        when (info.view) {
            View.DEFAULT -> {
                val c = info.calibration
                if (c == null) {
                    head("Kalibrierung", "keine (Rohachsen)")
                } else {
                    val at = ZonedDateTime.ofInstant(Instant.ofEpochMilli(c.calibratedAtMillis), info.start.zone)
                    head(
                        "Kalibrierung",
                        "vom ${at.format(CALIBRATION_DATE)}, Schwerkraft ${fixed(c.gravityG, CALIBRATION_DECIMALS)} g",
                    )
                    head("Kalibrierung X'", vec(c.xAxis))
                    head("Kalibrierung Y'", vec(c.yAxis))
                    head("Kalibrierung Z'", vec(c.zAxis))
                }
            }
            View.BARBELL -> {
                head("Kalibrierung", "nicht verwendet")
                // Story 72: weight after "Kalibrierung", formula of P after the one of v
                val w = requireNotNull(info.weight) { "Hanteltraining without weight" }
                head("Gewicht", "${w.text()} kg")
                head("Geschwindigkeit", velocityText())
                head("Leistung", powerText())
            }
            View.JUMP -> head("Kalibrierung", "nicht verwendet")
            View.RAW -> throw IllegalArgumentException("no measurement in view ${info.view.key}")
        }
        head("Ende", info.endText)
        line("")
        line(
            (listOf("i", "t_s", "empfang_s") + RAW_COLUMNS + rec.curves.map { it.csvColumn })
                .joinToString(SEP.toString()),
        )

        val first = rec.arrivalNanos(0)
        for (i in 0 until rec.size) {
            sb.setLength(0)
            sb.append(i)
            sb.append(SEP)
            appendFixed(sb, i / rate, TIME_DECIMALS)
            sb.append(SEP)
            appendFixed(sb, (rec.arrivalNanos(i) - first) / 1e9, TIME_DECIMALS)
            for (k in 0 until Recording.RAW_COUNT) {
                sb.append(SEP)
                val v = rec.raw(i, k)
                if (!v.isFinite()) nonFinite++
                appendFixed(sb, v, RAW_DECIMALS[k])
            }
            for (curve in rec.curves) {
                sb.append(SEP)
                val v = rec.value(curve, i)
                if (!v.isFinite()) nonFinite++
                appendFixed(sb, v, curve.csvDecimals)
            }
            line(sb)
        }
        return CsvResult(lines, nonFinite)
    }

    /** Story 51: how v is computed, in one sentence (no [SEP] inside), numbers from [VelocityTracker]. */
    private fun velocityText(): String {
        val t = VelocityTracker
        return "v senkrecht = Summe (a·u − g_Ruhe) · ${fixed(t.STANDARD_GRAVITY, 5)} m/s² · Δt mit Δt = 1/Rate gewählt, " +
            "0 in jeder Ruhe und vor der ersten Ruhe, 0 ab Drehrate ≥ ${fixed(t.SATURATION_DPS, 0)} °/s auf einer Achse " +
            "bis zur nächsten Ruhe, u aus Roll/Pitch (Z-Y-X), " +
            "Ruhe = |w| < ${fixed(t.REST_GYRO_DPS, 0)} °/s und ||a| − 1 g| < ${fixed(t.REST_ACCEL_G, 2)} g " +
            "für mindestens ${fixed(t.REST_MIN_S, 2)} s, g_Ruhe = Mittel von a·u über die letzte Ruhe"
    }

    /** Story 72: how P is computed, in one sentence (no [SEP] inside). */
    private fun powerText(): String {
        val g0 = fixed(VelocityTracker.STANDARD_GRAVITY, 5)
        return "P = m · f · v mit m = Gewicht, f = $g0 m/s² · (a·u − g_Ruhe + 1), " +
            "vor der ersten Ruhe f = $g0 m/s² · a·u; P = 0, wo v = 0"
    }

    private fun vec(v: Vec3): String = listOf(v.x, v.y, v.z).joinToString(SEP.toString()) {
        fixed(it, CALIBRATION_DECIMALS)
    }

    /** [v] with [decimals] decimals and a decimal comma; no exponent, no grouping, "-0" becomes "0". */
    fun fixed(v: Double, decimals: Int): String = StringBuilder(16).also { appendFixed(it, v, decimals) }.toString()

    private val POW10 = LongArray(10).also { p -> p[0] = 1; for (i in 1 until p.size) p[i] = p[i - 1] * 10 }

    /** See [fixed]; not finite → "NaN" (counted by the caller). */
    fun appendFixed(sb: StringBuilder, v: Double, decimals: Int) {
        require(decimals in 0 until POW10.size) { "decimals $decimals outside 0..${POW10.size - 1}" }
        if (!v.isFinite()) {
            sb.append("NaN")
            return
        }
        val scale = POW10[decimals]
        val scaled = Math.round(abs(v) * scale)
        if (v < 0 && scaled != 0L) sb.append('-')
        sb.append(scaled / scale)
        if (decimals == 0) return
        sb.append(',')
        val frac = scaled % scale
        // leading zeros of the fraction
        var p = scale / 10
        while (p > 1 && frac < p) {
            sb.append('0')
            p /= 10
        }
        sb.append(frac)
    }
}
