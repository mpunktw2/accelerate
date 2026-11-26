package at.wima.accelerate.measurement

import at.wima.accelerate.sensor.Sample
import at.wima.accelerate.sensor.SensorReading
import org.junit.Ignore
import org.junit.Test
import java.io.File
import java.util.Locale

/**
 * Measurement evaluation (Story 51, V1): runs [VelocityTracker] over the raw values of the CSV files in
 * `claude/daten/` and writes `claude/daten/story51_auswertung.csv` (rests and humps per file). Not a unit test:
 * only on request (remove @Ignore locally, run `gradlew test --tests *VelocityEvaluation`, put @Ignore back).
 */
@Ignore("Nur auf Anforderung")
class VelocityEvaluation {

    private class Rest(val startS: Double, val durationS: Double, val gravityG: Double, val attitudeDeg: Double)
    private class Hump(val startS: Double, var peak: Double = 0.0, var peakS: Double = 0.0)

    @Test
    fun evaluate() {
        val dir = File("../claude/daten")
        val files = dir.listFiles { f -> f.name.startsWith("accelerate_") && f.name.endsWith(".csv") }!!.sortedBy { it.name }
        val out = StringBuilder()
        out.append("datei;art;beginn_s;dauer_s;g_ruhe;lage_grad;spitze_m_s;spitze_s\n")
        for (file in files) {
            val (rate, readings) = read(file)
            val tracker = VelocityTracker(rate)
            val rests = ArrayList<Rest>()
            val humps = ArrayList<Hump>()
            var hump: Hump? = null
            var restStart = 0
            val attitude = ArrayList<String>()
            val saturation = ArrayList<String>()
            var minV = 0.0
            for ((i, r) in readings.withIndex()) {
                val step = tracker.next(r)
                for (e in step.events) {
                    when (e) {
                        is VelocityTracker.Event.RestStart -> restStart = e.startIndex
                        is VelocityTracker.Event.RestEnd -> {
                            rests += Rest(restStart.toDouble() / rate, e.durationS, e.gravityG, e.attitudeDeg)
                            hump = Hump(i.toDouble() / rate).also { humps += it }
                        }
                        is VelocityTracker.Event.AttitudeChanged ->
                            attitude += String.format(Locale.ROOT, "%.2f:%s", i.toDouble() / rate, if (e.uncertain) "UNSICHER" else "ok")
                        is VelocityTracker.Event.Saturated -> saturation += String.format(Locale.ROOT, "%.2f", i.toDouble() / rate)
                        is VelocityTracker.Event.Resumed -> saturation[saturation.size - 1] += String.format(Locale.ROOT, "-%.2f", i.toDouble() / rate)
                    }
                }
                if (step.v < minV) minV = step.v
                val h = hump
                if (h != null && step.v > h.peak) {
                    h.peak = step.v
                    h.peakS = i.toDouble() / rate
                }
            }
            val name = file.name.removePrefix("accelerate_").substringBefore("_hanteltraining")
            println("== $name rate=$rate rests=${rests.size} attitude=${attitude.joinToString(" ")} " +
                String.format(Locale.ROOT, "min_v=%.2f saturated=%s", minV, saturation.joinToString(" ")))
            for (r in rests) {
                out.append(String.format(Locale.ROOT, "%s;ruhe;%.2f;%.2f;%.4f;%.1f;;\n", name, r.startS, r.durationS, r.gravityG, r.attitudeDeg))
            }
            for (h in humps.filter { it.peak > HUMP_MIN }) {
                println(String.format(Locale.ROOT, "   %.1f -> %.2f @ %.1f", h.startS, h.peak, h.peakS))
                out.append(String.format(Locale.ROOT, "%s;buckel;%.2f;;;;%.2f;%.2f\n", name, h.startS, h.peak, h.peakS))
            }
        }
        File(dir, "story51_auswertung.csv").writeText(out.toString())
    }

    /** Selected rate and the readings (raw columns) of one CSV file of the app. */
    private fun read(file: File): Pair<Int, List<SensorReading>> {
        val lines = file.readLines(Charsets.UTF_8).map { it.removePrefix("﻿") }
        val blank = lines.indexOfFirst { it.isBlank() }
        val head = lines.subList(0, blank).associate { it.substringBefore(';') to it.substringAfter(';') }
        val rate = head.getValue("Rate gewählt").substringBefore(' ').toInt()
        val columns = lines[blank + 1].split(';')
        fun col(name: String) = columns.indexOf(name).also { require(it >= 0) { "column $name missing in ${file.name}" } }
        val idx = listOf("ax_g", "ay_g", "az_g", "wx_dps", "wy_dps", "wz_dps", "roll_deg", "pitch_deg", "yaw_deg").map(::col)
        val readings = lines.drop(blank + 2).filter { it.isNotBlank() }.map { line ->
            val f = line.split(';')
            val v = idx.map { f[it].replace(',', '.').toDouble() }
            SensorReading(Sample(0L, v[0], v[1], v[2]), v[3], v[4], v[5], v[6], v[7], v[8])
        }
        return rate to readings
    }

    private companion object {
        const val HUMP_MIN = 1.2
    }
}
