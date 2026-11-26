package at.wima.accelerate.measurement

import java.util.Locale

/**
 * Rows of the jump table in "Reaktivsprung" (Story 53, addenda 2 and 3): all jumps, newest first, without units:
 * Nr, Kontakt and Flug in ms (whole numbers), Höhe in cm with one decimal (decimal comma). Pure Kotlin.
 */
object JumpTable {

    data class Row(val nr: String, val contactMs: String, val flightMs: String, val heightCm: String)

    private val DE = Locale.GERMANY

    fun rows(jumps: List<JumpDetector.Jump>): List<Row> = jumps.asReversed().map { j ->
        Row(
            nr = j.number.toString(),
            contactMs = Math.round(j.contactS * 1000).toString(),
            flightMs = Math.round(j.flightS * 1000).toString(),
            heightCm = String.format(DE, "%.1f", j.heightCm),
        )
    }
}
