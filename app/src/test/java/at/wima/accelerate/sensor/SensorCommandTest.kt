package at.wima.accelerate.sensor

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class SensorCommandTest {

    private fun bytes(vararg v: Int) = ByteArray(v.size) { v[it].toByte() }

    /** A 0x55 0x71 reply for [register] with first word [value], rest 0. */
    private fun reply(register: Int, value: Int) =
        bytes(0x55, 0x71, register and 0xFF, register shr 8, value and 0xFF, value shr 8) + ByteArray(14)

    private val dataBlock = bytes(0x55, 0x61) + ByteArray(18)

    @Test
    fun setRateBytes() {
        assertArrayEquals(bytes(0xFF, 0xAA, 0x03, 0x06, 0x00), SensorCommand.setRate(SampleRate.HZ_10))
        assertArrayEquals(bytes(0xFF, 0xAA, 0x03, 0x08, 0x00), SensorCommand.setRate(SampleRate.HZ_50))
        for (r in SampleRate.entries) {
            assertArrayEquals(bytes(0xFF, 0xAA, 0x03, r.register, 0x00), SensorCommand.setRate(r))
        }
    }

    @Test
    fun readUnlockSaveBytes() {
        assertArrayEquals(bytes(0xFF, 0xAA, 0x27, 0x03, 0x00), SensorCommand.readRegister(0x03))
        assertArrayEquals(bytes(0xFF, 0xAA, 0x27, 0x1F, 0x00), SensorCommand.readRegister(0x1F))
        // TEMP Story 53
        assertArrayEquals(bytes(0xFF, 0xAA, 0x1F, 0x00, 0x00), SensorCommand.setBandwidth(0x00))
        assertArrayEquals(bytes(0xFF, 0xAA, 0x1F, 0x04, 0x00), SensorCommand.setBandwidth(0x04))
        assertArrayEquals(bytes(0xFF, 0xAA, 0x69, 0x88, 0xB5), SensorCommand.UNLOCK)
        assertArrayEquals(bytes(0xFF, 0xAA, 0x00, 0x00, 0x00), SensorCommand.SAVE)
    }

    @Test
    fun validReplyGivesValue() {
        val r = SensorCommand.parseReply(reply(0x03, 0x08), 0x03)
        assertTrue(r is SensorCommand.Reply.Value)
        r as SensorCommand.Reply.Value
        assertEquals(0x03, r.register)
        assertEquals(0x08, r.first)
        assertEquals(8, r.words.size)
    }

    @Test
    fun valueIsLowByteFirst() {
        val r = SensorCommand.parseReply(reply(0x1F, 0x0102), 0x1F) as SensorCommand.Reply.Value
        assertEquals(0x0102, r.first)
    }

    @Test
    fun otherRegisterIsWrongRegister() {
        val r = SensorCommand.parseReply(reply(0x3A, 0x0168), 0x03)
        assertTrue(r is SensorCommand.Reply.WrongRegister)
        assertEquals(0x3A, (r as SensorCommand.Reply.WrongRegister).register)
    }

    @Test
    fun shortReplyIsTooShort() {
        assertSame(SensorCommand.Reply.TooShort, SensorCommand.parseReply(reply(0x03, 0x08).copyOf(10), 0x03))
    }

    @Test
    fun dataBlockIsNoReply() {
        assertSame(SensorCommand.Reply.None, SensorCommand.parseReply(dataBlock, 0x03))
        assertSame(SensorCommand.Reply.None, SensorCommand.parseReply(ByteArray(0), 0x03))
    }

    @Test
    fun replyAfterDataBlockInOneNotificationIsFound() {
        val r = SensorCommand.parseReply(dataBlock + reply(0x03, 0x09), 0x03) as SensorCommand.Reply.Value
        assertEquals(0x09, r.first)
    }

    @Test
    fun withoutRepliesKeepsDataBlocks() {
        // As seen on the S20: data block and reply in one 40-byte notification
        val both = dataBlock + reply(0x03, 0x06)
        assertArrayEquals(dataBlock, SensorCommand.withoutReplies(both))
        assertEquals(0, SensorCommand.withoutReplies(reply(0x03, 0x06)).size)
        assertArrayEquals(dataBlock, SensorCommand.withoutReplies(dataBlock))
    }
}
