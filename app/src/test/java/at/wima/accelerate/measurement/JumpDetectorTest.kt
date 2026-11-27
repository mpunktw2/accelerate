package at.wima.accelerate.measurement

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.sqrt

/**
 * Jump detection against recorded CSVs (test resources "jumps/", source claude/daten/). Expected times from the
 * design chat (addendum 5: takeoff = last local maximum >= 2.0 g), ±5 ms; time axis = t_s of the CSV (measured rate).
 */
class JumpDetectorTest {

    private class Csv(val rateHz: Double, val aAbs: DoubleArray)

    /** Reads "Rate gemessen" and |a| from the raw columns ax_g, ay_g, az_g. */
    private fun load(name: String): Csv {
        val stream = requireNotNull(javaClass.classLoader!!.getResourceAsStream("jumps/$name")) { "missing resource $name" }
        val lines = stream.bufferedReader(Charsets.UTF_8).readLines().map { it.removePrefix("﻿") }
        val empty = lines.indexOf("")
        val head = lines.subList(0, empty).associate { it.substringBefore(';') to it.substringAfter(';') }
        val rate = head.getValue("Rate gemessen").removeSuffix(" Hz").replace(',', '.').toDouble()
        val columns = lines[empty + 1].split(';')
        val ax = columns.indexOf("ax_g")
        val values = lines.drop(empty + 2).filter { it.isNotEmpty() }.map { line ->
            val c = line.split(';')
            val x = c[ax].replace(',', '.').toDouble()
            val y = c[ax + 1].replace(',', '.').toDouble()
            val z = c[ax + 2].replace(',', '.').toDouble()
            sqrt(x * x + y * y + z * z)
        }
        return Csv(rate, values.toDoubleArray())
    }

    private fun jumps(name: String): List<JumpDetector.Jump> {
        val csv = load(name)
        return JumpDetector.detectAll(csv.aAbs, csv.rateHz).first
    }

    private fun assertJumps(expected: List<Triple<Double, Double, Double>>, actual: List<JumpDetector.Jump>) {
        assertEquals("number of jumps: $actual", expected.size, actual.size)
        for ((k, e) in expected.withIndex()) {
            val j = actual[k]
            assertEquals("jump ${k + 1} number", k + 1, j.number)
            assertEquals("jump ${k + 1} landing", e.first, j.landing1S, TOLERANCE_S)
            assertEquals("jump ${k + 1} takeoff", e.second, j.takeoffS, TOLERANCE_S)
            assertEquals("jump ${k + 1} landing 2", e.third, j.landing2S, TOLERANCE_S)
        }
    }

    @Test
    fun timBandwidth00ThreeJumpsWithContactFlightHeight() {
        val j = jumps("accelerate_2026-11-26_18-51-18_reaktivsprung_200Hz.csv")
        assertJumps(
            listOf(Triple(16.365, 16.579, 16.962), Triple(23.905, 24.121, 24.551), Triple(31.678, 31.890, 32.278)),
            j,
        )
        val contact = listOf(0.214, 0.216, 0.213)
        val flight = listOf(0.383, 0.430, 0.388)
        val height = listOf(18.0, 22.6, 18.5)
        for (k in 0..2) {
            assertEquals("contact ${k + 1}", contact[k], j[k].contactS, TOLERANCE_S)
            assertEquals("flight ${k + 1}", flight[k], j[k].flightS, TOLERANCE_S)
            assertEquals("height ${k + 1}", height[k], j[k].heightCm, 0.05)
        }
    }

    @Test
    fun manfredBandwidth00ThreeJumps() {
        assertJumps(
            listOf(Triple(4.783, 5.048, 5.316), Triple(29.447, 29.718, 30.017), Triple(53.774, 54.081, 54.364)),
            jumps("accelerate_2026-11-26_11-23-52_default_200Hz.csv"),
        )
    }

    @Test
    fun takeoffIsASampleAtTheLastPeakOfTwoG() {
        val csv = load("accelerate_2026-11-26_18-51-18_reaktivsprung_200Hz.csv")
        for (j in JumpDetector.detectAll(csv.aAbs, csv.rateHz).first) {
            val i = j.takeoffS * csv.rateHz
            val k = Math.round(i).toInt()
            assertEquals("takeoff of jump ${j.number} on a sample", k.toDouble(), i, 1e-6)
            assertTrue("jump ${j.number}: >= 2.0 g", csv.aAbs[k] >= JumpDetector.CONTACT_G)
            assertTrue("jump ${j.number}: local maximum", csv.aAbs[k] > csv.aAbs[k - 1] && csv.aAbs[k] >= csv.aAbs[k + 1])
            // after the peak no further rise to a value >= 2.0 g until the flight (fall below 1.0 g)
            var m = k + 1
            while (csv.aAbs[m] >= JumpDetector.TAKEOFF_G) {
                val rise = csv.aAbs[m] >= JumpDetector.CONTACT_G && csv.aAbs[m] > csv.aAbs[m - 1]
                assertTrue("jump ${j.number}: later maximum >= 2.0 g at $m", !rise)
                m++
            }
        }
    }

    @Test
    fun bandwidth04FilesKeepTheirNumberOfJumps() {
        // 0x04: times move more with the new takeoff (known), only the number is checked
        assertEquals(3, jumps("accelerate_2026-11-26_11-21-37_default_200Hz.csv").size)
        assertEquals(3, jumps("accelerate_2026-11-23_17-24-10_hanteltraining_200Hz.csv").size)
    }

    @Test
    fun restAndKnockingGiveNoJump() {
        for (name in listOf(
            "accelerate_2026-11-26_11-20-15_default_200Hz.csv", // rest 0x04
            "accelerate_2026-11-26_11-23-08_default_200Hz.csv", // rest 0x00
            "accelerate_2026-11-26_11-20-47_default_200Hz.csv", // knocking 0x04
            "accelerate_2026-11-26_11-23-26_default_200Hz.csv", // knocking 0x00
        )) {
            assertEquals(name, emptyList<JumpDetector.Jump>(), jumps(name))
        }
    }

    @Test
    fun knockingIsRejectedByTheFlightMedian() {
        val csv = load("accelerate_2026-11-26_11-23-26_default_200Hz.csv")
        val events = JumpDetector.detectAll(csv.aAbs, csv.rateHz).second
        assertTrue(
            events.joinToString("\n") { (it as? JumpDetector.Event.Rejected)?.reason ?: "detected" },
            events.any { it is JumpDetector.Event.Rejected && it.reason.contains("flight median") },
        )
    }

    @Test
    fun valueByValueGivesTheSameJumpsAsAllAtOnce() {
        val csv = load("accelerate_2026-11-26_11-23-52_default_200Hz.csv")
        val d = JumpDetector(csv.rateHz)
        val live = ArrayList<JumpDetector.Jump>()
        for (v in csv.aAbs) {
            for (e in d.add(v)) if (e is JumpDetector.Event.Detected) live += e.jump
        }
        for (e in d.finish()) if (e is JumpDetector.Event.Detected) live += e.jump
        assertEquals(JumpDetector.detectAll(csv.aAbs, csv.rateHz).first, live)
    }

    @Test
    fun distanceIsZeroOutsideTheFlightAndPeaksWithTheHeight() {
        val csv = load("accelerate_2026-11-26_11-23-52_default_200Hz.csv")
        val jumps = JumpDetector.detectAll(csv.aAbs, csv.rateHz).first
        val s = JumpDetector.distanceCm(jumps, csv.aAbs.size, csv.rateHz)
        val j = jumps[0] // takeoff 5.048 s, landing 5.316 s
        val takeoff = (j.takeoffS * csv.rateHz).toInt()
        val landing = Math.ceil(j.landing2S * csv.rateHz).toInt()
        for (i in 0..takeoff) assertEquals("before takeoff $i", 0.0, s[i], 0.0)
        for (i in landing until (jumps[1].takeoffS * csv.rateHz).toInt()) assertEquals("after landing $i", 0.0, s[i], 0.0)
        for (i in takeoff + 1 until landing) assertTrue("in flight $i", s[i] > 0.0)
        val middle = Math.round((j.takeoffS + j.landing2S) / 2 * csv.rateHz).toInt()
        assertEquals(j.heightCm, s[middle], 0.1)
        assertEquals(j.heightCm, s.slice(takeoff..landing).max(), 0.01)
    }

    @Test
    fun dropPhaseFallsFromTenCmToZeroAtTheFirstLanding() {
        val p = JumpDetector.dropPhase(4.783)
        val fall = sqrt(2.0 * 0.10 / JumpDetector.G) // 0.143 s
        assertEquals(0.143, fall, 0.0005)
        assertEquals(4.783 - fall, p.first().first, 1e-9)
        assertEquals(JumpDetector.JUMP_DROP_HEIGHT_CM, p.first().second, 1e-9)
        assertEquals(4.783, p.last().first, 1e-9)
        assertEquals(0.0, p.last().second, 1e-9)
        for (k in 1 until p.size) {
            assertTrue("time rises at $k", p[k].first > p[k - 1].first)
            assertTrue("height falls at $k", p[k].second < p[k - 1].second)
        }
        // parabola: half the fall time → 3/4 of the height
        val mid = p[JumpDetector.DROP_SEGMENTS / 2]
        assertEquals(7.5, mid.second, 1e-9)
    }

    @Test
    fun phaseOfAJumpAtATime() {
        // Tim 18-51-18: 16.365/16.579/16.962 · 23.905/24.121/24.551
        val jumps = jumps("accelerate_2026-11-26_18-51-18_reaktivsprung_200Hz.csv")
        val j1 = jumps[0]
        val j2 = jumps[1]
        val fall = JumpDetector.dropFallS()
        assertEquals("before the first jump", null, JumpDetector.phaseAt(jumps, 10.0))
        assertEquals("just before the drop phase", null, JumpDetector.phaseAt(jumps, j1.landing1S - fall - 0.001))
        val drop = JumpDetector.phaseAt(jumps, j1.landing1S - 0.05)
        assertTrue("drop phase: $drop", drop is JumpDetector.Phase.Drop && drop.jump.number == 1)
        val contactStart = JumpDetector.phaseAt(jumps, j1.landing1S) as JumpDetector.Phase.Contact
        assertEquals(0.0, contactStart.sinceS, 1e-9)
        assertEquals(j1.contactS, contactStart.durationS, 0.0)
        val contactMiddle = JumpDetector.phaseAt(jumps, j1.landing1S + 0.1) as JumpDetector.Phase.Contact
        assertEquals(0.1, contactMiddle.sinceS, 1e-9)
        val flightStart = JumpDetector.phaseAt(jumps, j1.takeoffS) as JumpDetector.Phase.Flight
        assertEquals("flight starts with the takeoff", 0.0, flightStart.sinceS, 0.0)
        assertEquals(0.383, flightStart.durationS, TOLERANCE_S)
        val flightEnd = JumpDetector.phaseAt(jumps, j1.landing2S) as JumpDetector.Phase.Flight
        assertEquals(flightEnd.durationS, flightEnd.sinceS, 1e-9)
        assertEquals("after the jump", null, JumpDetector.phaseAt(jumps, j1.landing2S + 0.001))
        assertEquals("between two jumps", null, JumpDetector.phaseAt(jumps, 20.0))
        val second = JumpDetector.phaseAt(jumps, j2.takeoffS + 0.2)
        assertTrue("flight of jump 2: $second", second is JumpDetector.Phase.Flight && second.jump.number == 2)
    }

    @Test
    fun heightFromFlightTime() {
        // g · t² / 8 with t = 0.4 s: 9.81 · 0.16 / 8 = 0.1962 m
        assertEquals(19.62, JumpDetector.Jump(1, 0.0, 0.3, 0.7).heightCm, 1e-9)
    }

    companion object {
        const val TOLERANCE_S = 0.005
    }
}
