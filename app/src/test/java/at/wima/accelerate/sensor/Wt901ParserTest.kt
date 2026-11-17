package at.wima.accelerate.sensor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class Wt901ParserTest {

    private val eps = 1e-9

    /** Builds a 20-byte block 55 <frame> with the given raw 16-bit values for ax, ay, az; rest zero. */
    private fun block(ax: Int, ay: Int, az: Int, frame: Int = 0x61, header: Int = 0x55): ByteArray {
        val b = ByteArray(20)
        b[0] = header.toByte()
        b[1] = frame.toByte()
        fun put(i: Int, v: Int) {
            b[i] = (v and 0xFF).toByte()
            b[i + 1] = ((v shr 8) and 0xFF).toByte()
        }
        put(2, ax)
        put(4, ay)
        put(6, az)
        put(8, 0x1234) // wx etc. must be ignored
        return b
    }

    private fun bytes(vararg v: Int) = ByteArray(v.size) { v[it].toByte() }

    @Test
    fun validBlockGivesOneSampleWithValues() {
        val r = Wt901Parser.parse(block(0x0800, 0xF800, 0x0000), 123L)
        assertEquals(1, r.samples.size)
        assertEquals(0, r.rejected.size)
        val s = r.samples[0]
        assertEquals(123L, s.timestampNanos)
        assertEquals(1.0, s.ax, eps)
        assertEquals(-1.0, s.ay, eps)
        assertEquals(0.0, s.az, eps)
    }

    @Test
    fun conversionLimits() {
        assertEquals(32767 / 32768.0 * 16, Wt901Parser.toG(0xFF.toByte(), 0x7F), eps) // +15.9995 g
        assertEquals(-16.0, Wt901Parser.toG(0x00, 0x80.toByte()), eps)
        assertEquals(0.0, Wt901Parser.toG(0x00, 0x00), eps)
    }

    @Test
    fun lowByteComesFirst() {
        // 00 08 -> 0x0800 -> +1 g; 08 00 would be 0x0008 -> tiny value
        assertEquals(1.0, Wt901Parser.toG(0x00, 0x08), eps)
        assertEquals(8 / 32768.0 * 16, Wt901Parser.toG(0x08, 0x00), eps)
    }

    @Test
    fun resultantAcceleration() {
        val s = Sample(0L, 0.6, 0.8, 0.0)
        assertEquals(1.0, s.aRes, eps)
    }

    @Test
    fun twoBlocksInOneNotificationShareTimestamp() {
        val r = Wt901Parser.parse(block(0x0800, 0, 0) + block(0, 0x0800, 0), 77L)
        assertEquals(2, r.samples.size)
        assertEquals(77L, r.samples[0].timestampNanos)
        assertEquals(77L, r.samples[1].timestampNanos)
        assertEquals(1.0, r.samples[1].ay, eps)
    }

    @Test
    fun blockPlusRestGivesSampleAndIncomplete() {
        val r = Wt901Parser.parse(block(0, 0, 0x0800) + bytes(0x55, 0x61, 1, 2, 3), 0L)
        assertEquals(1, r.samples.size)
        assertEquals(1, r.rejected.size)
        assertEquals(RejectReason.INCOMPLETE, r.rejected[0].reason)
        assertEquals(5, r.rejected[0].bytes.size)
    }

    @Test
    fun shortNotificationIsIncomplete() {
        val r = Wt901Parser.parse(ByteArray(10) { 0x55 }, 0L)
        assertEquals(0, r.samples.size)
        assertEquals(RejectReason.INCOMPLETE, r.rejected.single().reason)
    }

    @Test
    fun registerReplyIsOtherFrame() {
        val r = Wt901Parser.parse(block(1, 2, 3, frame = 0x71), 0L)
        assertEquals(0, r.samples.size)
        assertEquals(RejectReason.OTHER_FRAME, r.rejected.single().reason)
    }

    @Test
    fun wrongFirstByteIsBadHeader() {
        val r = Wt901Parser.parse(block(1, 2, 3, header = 0x54), 0L)
        assertEquals(0, r.samples.size)
        assertEquals(RejectReason.BAD_HEADER, r.rejected.single().reason)
    }

    @Test
    fun mixedOtherFrameAndValidBlock() {
        val r = Wt901Parser.parse(block(1, 2, 3, frame = 0x71) + block(0x0800, 0, 0), 5L)
        assertEquals(1, r.samples.size)
        assertEquals(1.0, r.samples[0].ax, eps)
        assertEquals(RejectReason.OTHER_FRAME, r.rejected.single().reason)
    }

    @Test
    fun emptyNotificationGivesNothing() {
        val r = Wt901Parser.parse(ByteArray(0), 0L)
        assertTrue(r.samples.isEmpty())
        assertTrue(r.rejected.isEmpty())
    }

    @Test
    fun hexDump() {
        assertEquals("55 61 00 FF 0A", Wt901Parser.toHex(bytes(0x55, 0x61, 0x00, 0xFF, 0x0A)))
        assertEquals("", Wt901Parser.toHex(ByteArray(0)))
    }
}
