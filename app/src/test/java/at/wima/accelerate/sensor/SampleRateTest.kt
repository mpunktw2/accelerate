package at.wima.accelerate.sensor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SampleRateTest {

    @Test
    fun keyRoundTrip() {
        for (r in SampleRate.entries) assertEquals(r, SampleRate.fromKey(r.key))
    }

    @Test
    fun unknownKeyGivesNull() {
        assertNull(SampleRate.fromKey("15"))
        assertNull(SampleRate.fromKey(""))
        assertNull(SampleRate.fromKey("10 Hz"))
    }

    @Test
    fun registerRoundTripAndUnknownRegister() {
        for (r in SampleRate.entries) assertEquals(r, SampleRate.fromRegister(r.register))
        assertNull(SampleRate.fromRegister(0x01))
    }

    @Test
    fun firstStartIsTenHertz() {
        assertEquals(SampleRate.HZ_10, SampleRate.FIRST_START)
        assertEquals(0x06, SampleRate.HZ_10.register)
    }
}
