package at.wima.accelerate.sensor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class Wt901ParserTest {

    private val eps = 1e-9

    /** Builds a 20-byte block 55 <frame> with the given raw 16-bit values (low byte first). */
    private fun block(
        ax: Int,
        ay: Int,
        az: Int,
        frame: Int = 0x61,
        header: Int = 0x55,
        wx: Int = 0x1234,
        wy: Int = 0,
        wz: Int = 0,
        roll: Int = 0,
        pitch: Int = 0,
        yaw: Int = 0,
    ): ByteArray {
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
        put(8, wx)
        put(10, wy)
        put(12, wz)
        put(14, roll)
        put(16, pitch)
        put(18, yaw)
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
    fun gyroAndAnglesAreParsedWithTheirScale() {
        // 0x4000 = 16384 = half scale; 0xC000 = -16384
        val r = Wt901Parser.parse(
            block(
                0, 0, 0x0800,
                wx = 0x4000, wy = 0xC000, wz = 0x0001,
                roll = 0x4000, pitch = 0xC000, yaw = 0x7FFF,
            ),
            9L,
        )
        val x = r.readings.single()
        assertEquals(9L, x.sample.timestampNanos)
        assertEquals(1.0, x.sample.az, eps)
        assertEquals(1000.0, x.wx, eps)
        assertEquals(-1000.0, x.wy, eps)
        assertEquals(2000.0 / 32768, x.wz, eps)
        assertEquals(90.0, x.roll, eps)
        assertEquals(-90.0, x.pitch, eps)
        assertEquals(32767 / 32768.0 * 180, x.yaw, eps)
    }

    @Test
    fun gyroAndAngleLimits() {
        val x = Wt901Parser.parse(
            block(0, 0, 0, wx = 0x8000, wy = 0x7FFF, roll = 0x8000, pitch = 0x7FFF, yaw = 0x8000),
            0L,
        ).readings.single()
        assertEquals(-2000.0, x.wx, eps)
        assertEquals(32767 / 32768.0 * 2000, x.wy, eps)
        assertEquals(-180.0, x.roll, eps)
        assertEquals(32767 / 32768.0 * 180, x.pitch, eps)
        assertEquals(-180.0, x.yaw, eps)
    }

    @Test
    fun eachFieldHasItsOwnOffsetLowByteFirst() {
        // Value 0x0008 in exactly one field at a time: only that field is non-zero and small (low byte first)
        val small = 8 / 32768.0
        val fields = listOf<(SensorReading) -> Double>(
            { it.sample.ax }, { it.sample.ay }, { it.sample.az },
            { it.wx }, { it.wy }, { it.wz }, { it.roll }, { it.pitch }, { it.yaw },
        )
        val scales = listOf(16.0, 16.0, 16.0, 2000.0, 2000.0, 2000.0, 180.0, 180.0, 180.0)
        for (k in fields.indices) {
            val v = IntArray(9).also { it[k] = 0x0008 }
            val b = block(
                v[0], v[1], v[2], wx = v[3], wy = v[4], wz = v[5], roll = v[6], pitch = v[7], yaw = v[8],
            )
            val x = Wt901Parser.parse(b, 0L).readings.single()
            for (j in fields.indices) {
                val expected = if (j == k) small * scales[j] else 0.0
                assertEquals("field $k, checking $j", expected, fields[j](x), eps)
            }
        }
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
