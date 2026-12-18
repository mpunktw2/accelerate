package at.wima.accelerate.measurement

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Story 72: weight of the barbell and the keys of the number pad. */
class WeightTest {

    private fun ok(text: String): Int = (WeightEntry.parse(text) as WeightEntry.Parsed.Ok).weight.hundredthsKg
    private fun invalid(text: String): String = (WeightEntry.parse(text) as WeightEntry.Parsed.Invalid).key

    @Test
    fun parseValid() {
        assertEquals(4250, ok("42,5"))
        assertEquals(125, ok("1,25"))
        assertEquals(50, ok(",5")) // F7: 0,5 kg
        assertEquals(50, ok("0,5"))
        assertEquals(1200, ok("12,"))
        assertEquals(1, ok("0,01"))
        assertEquals(30_000, ok("300"))
    }

    @Test
    fun parseInvalid() {
        assertEquals("empty", invalid(""))
        assertEquals("empty", invalid(","))
        assertEquals("not_positive", invalid("0"))
        assertEquals("not_positive", invalid("0,00"))
        assertEquals("too_heavy", invalid("300,01"))
        assertEquals("too_many_decimals", invalid("1,255"))
        assertEquals("not_a_number", invalid("1,2,3"))
    }

    @Test
    fun textWithOneOrTwoDecimals() {
        assertEquals("42,5", Weight(4250).text())
        assertEquals("1,25", Weight(125).text())
        assertEquals("85,0", Weight(8500).text())
        assertEquals("300,0", Weight(30_000).text())
        assertEquals("0,05", Weight(5).text())
        assertEquals("42.50", Weight(4250).logText())
        assertEquals("40,0", Weight.FIRST_START.text())
    }

    @Test
    fun storedValueOutsideTheRangeIsNull() {
        assertNull(Weight.ofStored(0))
        assertNull(Weight.ofStored(30_001))
        assertEquals(Weight(7), Weight.ofStored(7))
    }

    private fun WeightEntry.Key.entry() = (this as WeightEntry.Key.Changed).entry
    private fun WeightEntry.Key.ignored() = (this as WeightEntry.Key.Ignored).reason

    @Test
    fun firstDigitReplacesTheShownWeight() {
        // F8
        val open = WeightEntry.open(Weight(4000))
        assertEquals("40,0", open.text)
        assertTrue(open.fresh)
        val e = open.digit('6').entry()
        assertEquals("6", e.text)
        assertFalse(e.fresh)
        assertEquals("0,", WeightEntry.open(Weight(4000)).comma().entry().text) // F7
        // ⌫ edits the shown value
        assertEquals("40,", WeightEntry.open(Weight(4000)).backspace().entry().text)
    }

    @Test
    fun keyRules() {
        var e = WeightEntry("", false)
        e = e.digit('0').entry()
        e = e.digit('7').entry() // a leading 0 is replaced
        assertEquals("7", e.text)
        e = e.comma().entry()
        assertEquals("comma_present", e.comma().ignored())
        e = e.digit('2').entry().digit('5').entry()
        assertEquals("7,25", e.text)
        assertEquals("max_decimals", e.digit('1').ignored()) // F8: third decimal has no effect
        assertEquals("7,2", e.backspace().entry().text)
        assertEquals("empty", WeightEntry("", false).backspace().ignored())
    }

    @Test
    fun atMostSixCharacters() {
        var e = WeightEntry("", false)
        for (d in "12345,") e = e.digit(d.takeIf { it != ',' } ?: '6').entry()
        assertEquals("123456", e.text)
        assertEquals("max_length", e.digit('7').ignored())
        assertEquals("max_length", e.comma().ignored())
        assertEquals("too_heavy", (e.parse() as WeightEntry.Parsed.Invalid).key)
    }
}
