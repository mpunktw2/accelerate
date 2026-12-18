package at.wima.accelerate.measurement

import at.wima.accelerate.sensor.Sample
import at.wima.accelerate.sensor.SensorReading

/**
 * Raw readings of a recorded Hanteltraining CSV (test resources "barbell/", source claude/daten/): the nine raw columns
 * as [SensorReading]s, receive times from "empfang_s".
 */
object BarbellCsv {
    const val STOSSEN_675 = "accelerate_2026-11-25_19-24-21_hanteltraining_100Hz.csv"

    fun lines(name: String): List<String> {
        val stream = requireNotNull(javaClass.classLoader!!.getResourceAsStream("barbell/$name")) { "missing resource $name" }
        return stream.bufferedReader(Charsets.UTF_8).readLines().map { it.removePrefix("\uFEFF") }
    }

    fun readings(name: String): List<SensorReading> {
        val lines = lines(name)
        val empty = lines.indexOf("")
        val columns = lines[empty + 1].split(';')
        fun col(key: String) = columns.indexOf(key).also { require(it >= 0) { "column $key missing" } }
        val e = col("empfang_s")
        val ax = col("ax_g")
        return lines.drop(empty + 2).filter { it.isNotEmpty() }.map { line ->
            val c = line.split(';').map { it.replace(',', '.').toDouble() }
            SensorReading(
                Sample((c[e] * 1e9).toLong(), c[ax], c[ax + 1], c[ax + 2]),
                c[ax + 3], c[ax + 4], c[ax + 5], c[ax + 6], c[ax + 7], c[ax + 8],
            )
        }
    }
}
