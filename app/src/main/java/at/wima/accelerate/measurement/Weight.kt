package at.wima.accelerate.measurement

/**
 * Weight of the barbell (Story 72) in whole 1/100 kg, so it is kept and stored exactly. Valid: [MIN] … [MAX]
 * (0,01 … 300,00 kg). Pure Kotlin.
 */
data class Weight(val hundredthsKg: Int) {
    init {
        require(hundredthsKg in MIN..MAX) { "weight $hundredthsKg/100 kg outside $MIN..$MAX" }
    }

    val kg: Double get() = hundredthsKg / 100.0

    /** "42,5", "1,25", "85,0": at least 1, at most 2 decimals, decimal comma. */
    fun text(): String {
        val whole = hundredthsKg / 100
        val frac = hundredthsKg % 100
        return if (frac % 10 == 0) "$whole,${frac / 10}" else "$whole,${frac.toString().padStart(2, '0')}"
    }

    /** "42.50" for logs. */
    fun logText(): String = "${hundredthsKg / 100}.${(hundredthsKg % 100).toString().padStart(2, '0')}"

    companion object {
        const val MIN = 1
        const val MAX = 30_000

        /** First start: 40,0 kg (Manfred, 17.12.2026). */
        val FIRST_START = Weight(4_000)

        /** Stored value → weight; null when outside [MIN] … [MAX]. */
        fun ofStored(hundredthsKg: Int): Weight? = if (hundredthsKg in MIN..MAX) Weight(hundredthsKg) else null
    }
}

/**
 * Text of the number pad (Story 72): digits, one comma, at most [MAX_DECIMALS] decimals and [MAX_LENGTH] characters.
 * [fresh]: the shown text is the current weight; the first digit or comma replaces it, ⌫ edits it (F8). Pure Kotlin.
 */
data class WeightEntry(val text: String, val fresh: Boolean) {

    sealed class Key {
        class Changed(val entry: WeightEntry) : Key()

        /** The key has no effect; [reason] for the log. */
        class Ignored(val reason: String) : Key()
    }

    sealed class Parsed {
        class Ok(val weight: Weight) : Parsed()

        /** [reasonDe] completes "Ungültiges Gewicht – …"; [key] for the log. */
        class Invalid(val key: String, val reasonDe: String) : Parsed()
    }

    fun digit(d: Char): Key {
        require(d in '0'..'9') { "not a digit: $d" }
        val base = if (fresh) "" else text
        if (base == "0") return Key.Changed(WeightEntry(d.toString(), false))
        val comma = base.indexOf(COMMA)
        if (comma >= 0 && base.length - comma - 1 >= MAX_DECIMALS) return Key.Ignored("max_decimals")
        if (base.length >= MAX_LENGTH) return Key.Ignored("max_length")
        return Key.Changed(WeightEntry(base + d, false))
    }

    /** A comma in an empty text gives "0," (F7). */
    fun comma(): Key {
        val base = if (fresh) "" else text
        if (COMMA in base) return Key.Ignored("comma_present")
        if (base.isEmpty()) return Key.Changed(WeightEntry("0$COMMA", false))
        if (base.length >= MAX_LENGTH) return Key.Ignored("max_length")
        return Key.Changed(WeightEntry(base + COMMA, false))
    }

    fun backspace(): Key {
        if (text.isEmpty()) return Key.Ignored("empty")
        return Key.Changed(WeightEntry(text.dropLast(1), false))
    }

    fun parse(): Parsed = parse(text)

    companion object {
        const val COMMA = ','
        const val MAX_DECIMALS = 2
        const val MAX_LENGTH = 6

        /** Opens the pad with [weight] shown. */
        fun open(weight: Weight) = WeightEntry(weight.text(), true)

        /** "42,5", "1,25", ",5" (0,5), "12," (12): valid when > 0 and ≤ 300 kg with at most 2 decimals. */
        fun parse(text: String): Parsed {
            if (text.isEmpty() || text == "$COMMA") return Parsed.Invalid("empty", "Zahl eingeben")
            if (text.any { it != COMMA && it !in '0'..'9' } || text.count { it == COMMA } > 1) {
                return Parsed.Invalid("not_a_number", "Zahl eingeben")
            }
            val whole = text.substringBefore(COMMA).ifEmpty { "0" }
            val frac = if (COMMA in text) text.substringAfter(COMMA) else ""
            if (frac.length > MAX_DECIMALS) return Parsed.Invalid("too_many_decimals", "höchstens 2 Nachkommastellen")
            // Leading zeros and length are limited by the pad; whole.toLong() cannot overflow for 6 characters
            val hundredths = whole.toLong() * 100 + frac.padEnd(MAX_DECIMALS, '0').toLong()
            if (hundredths <= 0) return Parsed.Invalid("not_positive", "größer als 0 kg eingeben")
            if (hundredths > Weight.MAX) return Parsed.Invalid("too_heavy", "höchstens 300 kg")
            return Parsed.Ok(Weight(hundredths.toInt()))
        }
    }
}
