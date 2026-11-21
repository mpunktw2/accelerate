package at.wima.accelerate.measurement

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ViewTest {

    @Test
    fun keyRoundTrip() {
        for (v in View.entries) assertEquals(v, View.fromKey(v.key))
    }

    @Test
    fun unknownKeyGivesNull() {
        assertNull(View.fromKey("profile"))
        assertNull(View.fromKey(""))
        assertNull(View.fromKey("Default")) // label, not key
    }

    @Test
    fun orderAndFirstStart() {
        assertEquals(listOf("Default", "Hanteltraining", "Rohwerte"), View.entries.map { it.label })
        assertEquals(View.DEFAULT, View.FIRST_START)
    }
}
