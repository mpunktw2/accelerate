package at.wima.accelerate.measurement

import at.wima.accelerate.R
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
        assertEquals(listOf("default", "barbell", "jump", "raw"), View.entries.map { it.key })
        assertEquals(listOf(R.string.view_default, R.string.view_barbell, R.string.view_jump, R.string.view_raw), View.entries.map { it.label })
        assertEquals(View.DEFAULT, View.FIRST_START)
    }
}
