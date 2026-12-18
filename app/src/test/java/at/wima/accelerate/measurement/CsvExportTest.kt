package at.wima.accelerate.measurement

import at.wima.accelerate.sensor.AxisCalibration
import at.wima.accelerate.sensor.Sample
import at.wima.accelerate.sensor.Vec3
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class CsvExportTest {

    private val vienna = ZoneId.of("Europe/Vienna")
    private val start = ZonedDateTime.of(2026, 11, 22, 10, 15, 30, 0, vienna)
    private val ms = 1_000_000L

    private fun info(view: View, calibration: AxisCalibration? = null, rateHz: Int = 50) = ExportInfo(
        appVersion = "Accelerate 53 (Dev)",
        start = start,
        view = view,
        profileName = when (view) {
            View.BARBELL -> "Hanteltraining"
            View.JUMP -> "Reaktivsprung"
            else -> "Default"
        },
        rateHz = rateHz,
        rateText = "$rateHz Hz",
        sensorAddress = "E3:17:5F:C3:71:CA",
        bandwidthRegister = 4,
        calibration = calibration,
        curveLabels = when (view) {
            View.BARBELL -> listOf("v", "f", "P")
            View.JUMP -> listOf("XYZ", "Z")
            else -> listOf("X", "Y", "Z", "XYZ")
        },
        endText = "Stopp",
        weight = if (view == View.BARBELL) Weight(4250) else null,
    )

    /** Barbell recording at 50 Hz: sample i has ax = i / 100, v = −i / 1000, f = 10 + 2 i and P = 42,5 kg · f · v. */
    private fun barbell(n: Int): Recording {
        val r = Recording(View.BARBELL.curves)
        for (i in 0 until n) {
            r.add(
                reading(i * 20 * ms, ax = i / 100.0, ay = -0.02, az = 1.0, wx = 0.061, wy = -0.183, wz = 0.0,
                    roll = 1.329, pitch = -0.698, yaw = -126.211),
                doubleArrayOf(-i / 1000.0, 10.0 + 2 * i, Power.of(42.5, 10.0 + 2 * i, -i / 1000.0)),
            )
        }
        return r
    }

    private fun csv(info: ExportInfo, rec: Recording): Pair<String, CsvResult> {
        val sb = StringBuilder()
        val result = CsvExport.write(sb, info, rec)
        return sb.toString() to result
    }

    private val calibration = AxisCalibration(
        Vec3(-0.5212, 0.8532, 0.0196), Vec3(-0.8534, -0.5209, -0.0184), Vec3(-0.0055, -0.0263, 0.9996),
        1.0127, ZonedDateTime.of(2026, 11, 21, 15, 23, 0, 0, vienna).toInstant().toEpochMilli(),
    )

    // ------------------------------------------------------------------ format

    @Test
    fun jumpHeadColumnsAndFileName() {
        val r = Recording(View.JUMP.curves)
        for (i in 0 until 3) {
            r.add(
                reading(i * 5 * ms, ax = 0.6, ay = 0.0, az = 0.8, wx = 0.0, wy = 0.0, wz = 0.0, roll = 0.0, pitch = 0.0, yaw = 0.0),
                doubleArrayOf(1.0, i * 2.5),
            )
        }
        val info = info(View.JUMP, rateHz = 200).copy(bandwidthRegister = 0)
        val (text, _) = csv(info, r)
        val lines = text.substring(1).split("\r\n")
        assertTrue(lines.contains("Profil;Reaktivsprung"))
        assertTrue(lines.contains("Rate gewählt;200 Hz"))
        assertTrue(lines.contains("Bandbreite (Register 0x1F);0x00"))
        assertTrue(lines.contains("Kalibrierung;nicht verwendet"))
        assertTrue(lines.contains("i;t_s;empfang_s;ax_g;ay_g;az_g;wx_dps;wy_dps;wz_dps;roll_deg;pitch_deg;yaw_deg;XYZ_g;s_cm"))
        assertTrue(lines.contains("1;0,0050;0,0050;0,60000;0,00000;0,80000;0,000;0,000;0,000;0,000;0,000;0,000;1,00000;2,50000"))
        assertEquals("accelerate_2026-11-22_10-15-30_reaktivsprung_200Hz.csv", CsvExport.fileName(info))
    }

    @Test
    fun bomOnceAtTheStartAndCrLfLineEnds() {
        val (text, result) = csv(info(View.BARBELL), barbell(3))
        assertEquals('﻿', text[0])
        assertEquals(1, text.count { it == '﻿' })
        assertTrue(text.endsWith("\r\n"))
        assertEquals(result.lines, text.split("\r\n").size - 1)
        assertFalse("bare \\n without \\r", Regex("[^\\r]\\n").containsMatchIn(text))
    }

    @Test
    fun barbellHeadColumnsAndLineCount() {
        val (text, result) = csv(info(View.BARBELL), barbell(3))
        val lines = text.removePrefix("﻿").split("\r\n").dropLast(1)
        assertEquals(
            listOf(
                "App;Accelerate 53 (Dev)",
                "Start;2026-11-22 10:15:30 +01:00 (Europe/Vienna)",
                "Profil;Hanteltraining",
                "Rate gewählt;50 Hz",
                "Rate gemessen;50,000 Hz",
                "Werte;3",
                "Dauer;0,040 s",
                "Sensor;E3:17:5F:C3:71:CA",
                "Bandbreite (Register 0x1F);0x04",
                "Kalibrierung;nicht verwendet",
                "Gewicht;42,5 kg",
                "Geschwindigkeit;v senkrecht = Summe (a·u − g_Ruhe) · 9,80665 m/s² · Δt mit Δt = 1/Rate gewählt, " +
                    "0 in jeder Ruhe und vor der ersten Ruhe, 0 ab Drehrate ≥ 1990 °/s auf einer Achse bis zur nächsten Ruhe, " +
                    "u aus Roll/Pitch (Z-Y-X), " +
                    "Ruhe = |w| < 100 °/s und ||a| − 1 g| < 0,10 g für mindestens 0,25 s, " +
                    "g_Ruhe = Mittel von a·u über die letzte Ruhe",
                "Leistung;P = m · f · v mit m = Gewicht, f = 9,80665 m/s² · (a·u − g_Ruhe + 1), " +
                    "vor der ersten Ruhe f = 9,80665 m/s² · a·u; P = 0, wo v = 0",
                "Ende;Stopp",
                "",
                "i;t_s;empfang_s;ax_g;ay_g;az_g;wx_dps;wy_dps;wz_dps;roll_deg;pitch_deg;yaw_deg;v_m/s;f_m/s2;P_W",
                "0;0,0000;0,0000;0,00000;-0,02000;1,00000;0,061;-0,183;0,000;1,329;-0,698;-126,211;0,00000;10,00000;0,0",
                "1;0,0200;0,0200;0,01000;-0,02000;1,00000;0,061;-0,183;0,000;1,329;-0,698;-126,211;-0,00100;12,00000;-0,5",
                "2;0,0400;0,0400;0,02000;-0,02000;1,00000;0,061;-0,183;0,000;1,329;-0,698;-126,211;-0,00200;14,00000;-1,2",
            ),
            lines,
        )
        // Story 72: two more head lines (Gewicht, Leistung)
        assertEquals(16 + 3, result.lines)
        assertEquals(0, result.nonFinite)
    }

    @Test
    fun defaultWithCalibrationHasMatrixAndFourCurves() {
        val r = Recording()
        r.add(reading(0L, ax = 0.1, az = 1.0), Sample(0L, 0.01, -0.02, 0.003))
        r.add(reading(100 * ms, ax = 0.2, az = 1.0), Sample(0L, 0.02, -0.03, 0.004))
        val (text, result) = csv(info(View.DEFAULT, calibration, rateHz = 10), r)
        val lines = text.removePrefix("﻿").split("\r\n").dropLast(1)
        assertEquals("Profil;Default", lines[2])
        assertEquals("Kalibrierung;vom 21.11.2026 15:23, Schwerkraft 1,0127 g", lines[9])
        assertEquals("Kalibrierung X';-0,5212;0,8532;0,0196", lines[10])
        assertEquals("Kalibrierung Y';-0,8534;-0,5209;-0,0184", lines[11])
        assertEquals("Kalibrierung Z';-0,0055;-0,0263;0,9996", lines[12])
        assertEquals("Ende;Stopp", lines[13])
        assertEquals("", lines[14])
        assertTrue(lines[15].endsWith(";yaw_deg;X_g;Y_g;Z_g;XYZ_g"))
        assertTrue(lines.none { it.startsWith("Geschwindigkeit") })
        // aRes of the shown (calibrated) values, raw ax as sent
        assertTrue(lines[17], lines[17].startsWith("1;0,1000;0,1000;0,20000;0,00000;1,00000;"))
        assertTrue(lines[17], lines[17].endsWith(";0,02000;-0,03000;0,00400;0,03628"))
        assertEquals(16 + 2, result.lines)
    }

    @Test
    fun defaultWithoutCalibration() {
        val r = Recording()
        r.add(reading(0L), Sample(0L, 0.0, 0.0, 1.0))
        r.add(reading(100 * ms), Sample(0L, 0.0, 0.0, 1.0))
        val (text, _) = csv(info(View.DEFAULT, null, rateHz = 10), r)
        assertTrue(text.contains("\r\nKalibrierung;keine (Rohachsen)\r\nEnde;Stopp\r\n"))
    }

    @Test
    fun bandwidthNotRead() {
        val (text, _) = csv(info(View.BARBELL).copy(bandwidthRegister = null), barbell(2))
        assertTrue(text.contains("\r\nBandbreite (Register 0x1F);nicht gelesen\r\n"))
    }

    @Test
    fun indexTimeComesFromTheRateNotFromBundledArrivals() {
        // 4 samples, the middle two arrive together
        val r = Recording(View.BARBELL.curves)
        for (a in listOf(0L, 40L, 40L, 60L)) r.add(reading(a * ms), doubleArrayOf(0.0, 0.0, 0.0))
        val (text, _) = csv(info(View.BARBELL), r)
        val rows = text.split("\r\n").filter { it.matches(Regex("^\\d+;.*")) }
        assertEquals(listOf("0;0,0000;0,0000", "1;0,0200;0,0400", "2;0,0400;0,0400", "3;0,0600;0,0600"),
            rows.map { it.split(";").take(3).joinToString(";") })
    }

    @Test(expected = IllegalArgumentException::class)
    fun fewerThanTwoSamplesAreRefused() {
        csv(info(View.BARBELL), barbell(1))
    }

    // ------------------------------------------------------------------ numbers

    @Test
    fun fixedUsesDecimalCommaAndRounds() {
        assertEquals("1,00000", CsvExport.fixed(1.0, 5))
        assertEquals("-0,02000", CsvExport.fixed(-0.02, 5))
        assertEquals("-126,211", CsvExport.fixed(-126.2114, 3))
        assertEquals("0,0050", CsvExport.fixed(0.005, 4))
        assertEquals("0,001", CsvExport.fixed(0.0005, 3))
        assertEquals("2000,000", CsvExport.fixed(1999.9996, 3))
        assertEquals("12345,6", CsvExport.fixed(12345.6, 1)) // no thousands separator
        assertEquals("7", CsvExport.fixed(7.4, 0))
    }

    @Test
    fun verySmallAndNegativeZeroValues() {
        assertEquals("0,00001", CsvExport.fixed(1e-5, 5)) // not "1.0E-5"
        assertEquals("-0,00001", CsvExport.fixed(-1e-5, 5))
        assertEquals("0,00000", CsvExport.fixed(-1e-9, 5)) // no "-0,00000"
        assertEquals("0,000", CsvExport.fixed(-0.0, 3))
    }

    @Test
    fun notFiniteIsWrittenAsNaNAndCounted() {
        assertEquals("NaN", CsvExport.fixed(Double.NaN, 3))
        assertEquals("NaN", CsvExport.fixed(Double.POSITIVE_INFINITY, 3))
        val r = Recording(View.BARBELL.curves)
        r.add(reading(0L), doubleArrayOf(Double.NaN, 0.0, 0.0))
        r.add(reading(20 * ms), doubleArrayOf(0.0, 0.0, 0.0))
        assertEquals(1, csv(info(View.BARBELL), r).second.nonFinite)
    }

    // ------------------------------------------------------------------ file name and subject

    @Test
    fun fileNameWithSecondsProfileAndRate() {
        assertEquals("accelerate_2026-11-22_10-15-30_hanteltraining_50Hz.csv", CsvExport.fileName(info(View.BARBELL)))
        val name = CsvExport.fileName(info(View.DEFAULT, rateHz = 200))
        assertEquals("accelerate_2026-11-22_10-15-30_default_200Hz.csv", name)
        assertTrue(name.matches(Regex("[A-Za-z0-9_.-]+")))
    }

    @Test(expected = IllegalArgumentException::class)
    fun noFileNameForRawView() {
        CsvExport.fileName(info(View.RAW))
    }

    @Test
    fun subjectNamesProfileTimeRateAndCount() {
        assertEquals(
            "Accelerate – Hanteltraining 22.11.2026 10:15:30 (50 Hz, 1003 Werte)",
            CsvExport.subject(info(View.BARBELL), 1003),
        )
    }
}
