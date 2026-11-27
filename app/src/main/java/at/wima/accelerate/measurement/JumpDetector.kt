package at.wima.accelerate.measurement

import java.util.Locale
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Detects drop jumps in |a| (Story 53, Reaktivsprung): landing from the box → ground contact → takeoff → flight →
 * landing. Rules from the briefing (story53_4) with the two changes of the approval (story53_5): median of |a| in the
 * flight, and a value >= [CONTACT_G] right before a landing does not discard the takeoff. Addendum 5: the reported
 * takeoff is the last local maximum of |a| >= [CONTACT_G] before the flight (sample time, not interpolated); the fall
 * below [TAKEOFF_G] stays the condition that a flight begins (flight window for the median and the 0.10–0.80 s check).
 *
 * Values come one by one ([add], live) or all at once ([detectAll], after the stop and after a restart). Time of
 * value i is i / [rateHz]; landing times are interpolated linearly between two values. A value is evaluated once
 * the values up to two landing windows later are there, so live results come about 60 ms late. Pure Kotlin.
 */
class JumpDetector(private val rateHz: Double) {

    /** One valid jump; times in s from the start of the measurement. */
    data class Jump(val number: Int, val landing1S: Double, val takeoffS: Double, val landing2S: Double) {
        val contactS: Double get() = takeoffS - landing1S
        val flightS: Double get() = landing2S - takeoffS

        /** Height from the flight time: g · t² / 8, in cm. */
        val heightCm: Double get() = G * flightS * flightS / 8.0 * 100.0
    }

    /** Phase of a jump at a time (Story 63); [sinceS] from the start of the phase, the duration is the table value. */
    sealed class Phase {
        abstract val jump: Jump

        class Drop(override val jump: Jump) : Phase()

        class Contact(override val jump: Jump, val sinceS: Double) : Phase() {
            val durationS: Double get() = jump.contactS
        }

        class Flight(override val jump: Jump, val sinceS: Double) : Phase() {
            val durationS: Double get() = jump.flightS
        }
    }

    sealed class Event {
        class Detected(val jump: Jump) : Event()

        /** Something was rejected; [atS] is the time it refers to, [reason] for the log (English). */
        class Rejected(val atS: Double, val reason: String) : Event()
    }

    private enum class State { WAIT_LANDING, CONTACT }

    private val window = (LANDING_PEAK_WINDOW_S * rateHz).roundToInt()
    private var values = DoubleArray(1024)
    private var size = 0
    private var next = 1
    private var finished = false

    private var state = State.WAIT_LANDING
    private var lockUntilS = Double.NEGATIVE_INFINITY
    private var lockLogged = false
    private var landing1 = 0.0
    private var seenContact = false

    /** Fall below [TAKEOFF_G] (start of the flight) as fractional index; null when there is none. */
    private var takeoff: Double? = null

    /** Reported takeoff of [takeoff]: index of the last local maximum >= [CONTACT_G] before it (addendum 5). */
    private var takeoffPeak = 0

    private val found = ArrayList<Jump>()

    /** All valid jumps so far, in order. */
    val jumps: List<Jump> get() = found

    init {
        require(rateHz > 0.0) { "rate must be positive: $rateHz" }
    }

    /** Next |a| value in g; returns what was decided with it (usually nothing). */
    fun add(aG: Double): List<Event> {
        check(!finished) { "add after finish" }
        if (size == values.size) values = values.copyOf(size * 2)
        values[size++] = aG
        val events = ArrayList<Event>()
        // Index i needs the values up to i + 2 windows (landing check of the following window)
        while (next + 2 * window < size) step(next++, events)
        return events
    }

    /** End of the data: evaluates the last values with the windows cut at the end. */
    fun finish(): List<Event> {
        if (finished) return emptyList()
        finished = true
        val events = ArrayList<Event>()
        while (next < size) step(next++, events)
        return events
    }

    private fun t(i: Double) = i / rateHz

    private fun isLanding(i: Int): Boolean {
        if (i < 1 || i >= size) return false
        if (!(values[i - 1] <= LANDING_G && values[i] > LANDING_G)) return false
        val end = minOf(i + window, size - 1)
        for (k in i..end) if (values[k] >= LANDING_PEAK_G) return true
        return false
    }

    /** Fractional index where the line from value i−1 to value i crosses [threshold]. */
    private fun crossing(i: Int, threshold: Double): Double {
        val a0 = values[i - 1]
        val a1 = values[i]
        return i - 1 + (threshold - a0) / (a1 - a0)
    }

    private fun step(i: Int, events: MutableList<Event>) {
        val now = t(i.toDouble())
        if (state == State.WAIT_LANDING) {
            if (!isLanding(i)) return
            if (now < lockUntilS) {
                if (!lockLogged) {
                    events += Event.Rejected(now, fmt("landing ignored, lock after jump ${found.size} until %.3f s", lockUntilS))
                    lockLogged = true
                }
                return
            }
            landing1 = t(crossing(i, LANDING_G))
            state = State.CONTACT
            seenContact = false
            takeoff = null
            return
        }

        // CONTACT
        if (now - landing1 > CONTACT_TIMEOUT_S) {
            events += Event.Rejected(landing1, fmt("no valid jump within %.1f s after the landing at %.3f s", CONTACT_TIMEOUT_S, landing1))
            state = State.WAIT_LANDING
            return
        }
        val tk = takeoff
        if (tk != null && isLanding(i)) {
            val l2 = crossing(i, LANDING_G)
            val flight = t(l2) - t(tk)
            val median = medianBetween(tk, l2)
            val reason = when {
                flight < FLIGHT_MIN_S || flight > FLIGHT_MAX_S ->
                    fmt("flight %.3f s outside %.2f–%.2f s", flight, FLIGHT_MIN_S, FLIGHT_MAX_S)
                median == null -> "flight without values"
                median >= JUMP_FLIGHT_MEDIAN_MAX_G -> fmt("flight median %.2f g >= %.2f", median, JUMP_FLIGHT_MEDIAN_MAX_G)
                else -> null
            }
            if (reason == null) {
                val jump = Jump(found.size + 1, landing1, t(takeoffPeak.toDouble()), t(l2))
                found += jump
                events += Event.Detected(jump)
                state = State.WAIT_LANDING
                lockUntilS = jump.landing2S + LOCK_AFTER_JUMP_S
                lockLogged = false
                return
            }
            // Counts like a value >= CONTACT_G in the contact: takeoff discarded, a new one is searched
            events += Event.Rejected(t(l2), fmt("landing at %.3f s not a jump landing: %s, takeoff %.3f s discarded", t(l2), reason, t(takeoffPeak.toDouble())))
            takeoff = null
            seenContact = true
            return
        }
        if (values[i] >= CONTACT_G) {
            // Exception: a rise right before a landing does not discard the takeoff
            if (tk != null && (i + 1..i + window).any { isLanding(it) }) return
            takeoff = null
            seenContact = true
            return
        }
        if (seenContact && tk == null && values[i - 1] >= TAKEOFF_G && values[i] < TAKEOFF_G) {
            takeoff = crossing(i, TAKEOFF_G)
            takeoffPeak = lastPeakBefore(i)
        }
    }

    /**
     * Index of the last local maximum >= [CONTACT_G] before index [i]: from the last value >= [CONTACT_G] back up the
     * rising flank (a plateau gives its last sample). There is one, because a value >= [CONTACT_G] was seen in the
     * contact (the landing itself is above [LANDING_G]).
     */
    private fun lastPeakBefore(i: Int): Int {
        var k = i - 1
        while (k > 0 && values[k] < CONTACT_G) k--
        while (k > 0 && values[k - 1] > values[k]) k--
        return k
    }

    private fun fmt(pattern: String, vararg args: Any): String = String.format(Locale.ROOT, pattern, *args)

    /** Median of the values strictly between the fractional indices [from] and [to]; null without values. */
    private fun medianBetween(from: Double, to: Double): Double? {
        val first = floor(from).toInt() + 1
        val last = ceil(to).toInt() - 1
        if (last < first) return null
        val sorted = values.copyOfRange(first, last + 1).also { it.sort() }
        val n = sorted.size
        return if (n % 2 == 1) sorted[n / 2] else (sorted[n / 2 - 1] + sorted[n / 2]) / 2.0
    }

    companion object {
        /** Landing: |a| rises above this … */
        const val LANDING_G = 3.0

        /** … and reaches this within [LANDING_PEAK_WINDOW_S]. */
        const val LANDING_PEAK_G = 4.0
        const val LANDING_PEAK_WINDOW_S = 0.030

        /**
         * In the contact: a flight begins with the first fall below [TAKEOFF_G] after the last value >= this; the
         * takeoff is the last local maximum >= this before it (addendum 5).
         */
        const val CONTACT_G = 2.0
        const val TAKEOFF_G = 1.0

        /** Valid flight time. */
        const val FLIGHT_MIN_S = 0.10
        const val FLIGHT_MAX_S = 0.80

        /** Median of |a| in the flight must be below this (approval story53_5, F1). */
        const val JUMP_FLIGHT_MEDIAN_MAX_G = 0.7

        /** No valid jump within this time after the first landing: discarded. */
        const val CONTACT_TIMEOUT_S = 1.8

        /** No new first landing within this time after a valid jump. */
        const val LOCK_AFTER_JUMP_S = 1.0

        /** For the height. */
        const val G = 9.81

        /** Height of the indicated drop from the box before each first landing, drawing only (addendum 5). */
        const val JUMP_DROP_HEIGHT_CM = 10.0

        /** Number of line segments of the drawn drop phase. */
        const val DROP_SEGMENTS = 20

        /**
         * Drop phase before the first landing at [landingS] (addendum 5): falling parabola s(τ) = h0 − g/2 · τ² from
         * s = h0 ([JUMP_DROP_HEIGHT_CM]) to s = 0 exactly at the landing, fall time sqrt(2·h0/g). Points (t in s,
         * s in cm) for the chart only; not in the table, the message line or the CSV.
         */
        fun dropPhase(landingS: Double): List<Pair<Double, Double>> {
            val h0 = JUMP_DROP_HEIGHT_CM / 100.0
            val fall = dropFallS()
            return (0..DROP_SEGMENTS).map { k ->
                val tau = fall * k / DROP_SEGMENTS
                landingS - fall + tau to (h0 - G / 2.0 * tau * tau) * 100.0
            }
        }

        /**
         * Height in cm of the samples in the flight of [jump] at [rateHz] (Story 53, addendum 1): trajectory parabola
         * s(τ) = g/2 · τ · (T − τ), τ from the takeoff, T = flight time; peak g·T²/8 = [Jump.heightCm]. Calls [set]
         * for each sample index strictly inside the flight and below [size].
         */
        fun flightDistance(jump: Jump, rateHz: Double, size: Int, set: (index: Int, cm: Double) -> Unit) {
            val first = maxOf(0, floor(jump.takeoffS * rateHz).toInt() + 1)
            val last = minOf(size - 1, ceil(jump.landing2S * rateHz).toInt() - 1)
            val flight = jump.flightS
            for (i in first..last) {
                val tau = i / rateHz - jump.takeoffS
                set(i, G / 2.0 * tau * (flight - tau) * 100.0)
            }
        }

        /** Fall time of the drawn drop phase: sqrt(2·h0/g) ≈ 0.143 s for [JUMP_DROP_HEIGHT_CM]. */
        fun dropFallS(): Double = sqrt(2.0 * JUMP_DROP_HEIGHT_CM / 100.0 / G)

        /**
         * Phase of a jump at time [t] in s (Story 63): drop phase `landing1 − fall ≤ t < landing1` (drawn only),
         * contact `landing1 ≤ t < takeoff`, flight `takeoff ≤ t ≤ landing2`; null outside all jumps. The first jump
         * that matches wins (jumps are at least the lock time apart, so they do not overlap).
         */
        fun phaseAt(jumps: List<Jump>, t: Double): Phase? {
            val fall = dropFallS()
            for (j in jumps) {
                when {
                    t >= j.landing1S - fall && t < j.landing1S -> return Phase.Drop(j)
                    t >= j.landing1S && t < j.takeoffS -> return Phase.Contact(j, t - j.landing1S)
                    t >= j.takeoffS && t <= j.landing2S -> return Phase.Flight(j, t - j.takeoffS)
                }
            }
            return null
        }

        /** Height in cm for all [size] samples: 0 outside the flights of [jumps]. */
        fun distanceCm(jumps: List<Jump>, size: Int, rateHz: Double): DoubleArray {
            val s = DoubleArray(size)
            for (j in jumps) flightDistance(j, rateHz, size) { i, cm -> s[i] = cm }
            return s
        }

        /** All jumps in [values] (|a| in g) at [rateHz]; the events for the log. */
        fun detectAll(values: DoubleArray, rateHz: Double): Pair<List<Jump>, List<Event>> {
            val d = JumpDetector(rateHz)
            val events = ArrayList<Event>()
            for (v in values) events += d.add(v)
            events += d.finish()
            return d.jumps to events
        }
    }
}
