package at.wima.accelerate.sensor

import kotlin.math.sqrt

/** One acceleration sample in g (raw sensor axes). The timestamp is the receive time of its notification. */
data class Sample(
    val timestampNanos: Long,
    val ax: Double,
    val ay: Double,
    val az: Double,
) {
    val aRes: Double
        get() = sqrt(ax * ax + ay * ay + az * az)
}

/** Why a block of a notification was not used as a sample. [key] is used in logs and STATS lines. */
enum class RejectReason(val key: String) {
    /** Remaining bytes shorter than one block. */
    INCOMPLETE("incomplete"),

    /** First byte is not the header 0x55. */
    BAD_HEADER("bad_header"),

    /** Header 0x55, but a frame id other than 0x61 (e.g. 0x71 register reply). */
    OTHER_FRAME("other_frame"),
}

/**
 * All values of one 0x61 block: [sample] (time and acceleration in g, raw sensor axes), angular velocity in °/s
 * and the attitude angles roll (about X), pitch (about Y), yaw (about Z) in °, as computed by the sensor.
 */
data class SensorReading(
    val sample: Sample,
    val wx: Double,
    val wy: Double,
    val wz: Double,
    val roll: Double,
    val pitch: Double,
    val yaw: Double,
)

class RejectedBlock(val reason: RejectReason, val bytes: ByteArray)

class ParseResult(val readings: List<SensorReading>, val rejected: List<RejectedBlock>) {
    /** Acceleration part of [readings]. */
    val samples: List<Sample> get() = readings.map { it.sample }
}

/**
 * Splits WT901BLE notifications into 20-byte blocks and converts 0x55 0x61 blocks into readings.
 *
 * Block layout: 0x55, 0x61, ax, ay, az, wx, wy, wz, roll, pitch, yaw; each value signed 16 bit little endian.
 * Acceleration value / 32768 * 16 g, angular velocity value / 32768 * 2000 °/s, angle value / 32768 * 180 °.
 */
object Wt901Parser {
    const val BLOCK_SIZE = 20
    const val HEADER: Byte = 0x55
    const val FRAME_ID_ACC_GYRO_ANGLE: Byte = 0x61
    const val ACCELERATION_RANGE_G = 16.0
    const val GYRO_RANGE_DPS = 2000.0
    const val ANGLE_RANGE_DEG = 180.0
    private const val SIGNED_16_BIT_FULL_SCALE = 32768.0

    fun parse(bytes: ByteArray, timestampNanos: Long): ParseResult {
        val readings = ArrayList<SensorReading>()
        val rejected = ArrayList<RejectedBlock>()
        var offset = 0
        while (offset < bytes.size) {
            val end = minOf(offset + BLOCK_SIZE, bytes.size)
            val block = bytes.copyOfRange(offset, end)
            offset = end
            if (block.size < BLOCK_SIZE) {
                rejected += RejectedBlock(RejectReason.INCOMPLETE, block)
                continue
            }
            if (block[0] != HEADER) {
                rejected += RejectedBlock(RejectReason.BAD_HEADER, block)
                continue
            }
            if (block[1] != FRAME_ID_ACC_GYRO_ANGLE) {
                rejected += RejectedBlock(RejectReason.OTHER_FRAME, block)
                continue
            }
            readings += SensorReading(
                sample = Sample(
                    timestampNanos = timestampNanos,
                    ax = toG(block[2], block[3]),
                    ay = toG(block[4], block[5]),
                    az = toG(block[6], block[7]),
                ),
                wx = scaled(block[8], block[9], GYRO_RANGE_DPS),
                wy = scaled(block[10], block[11], GYRO_RANGE_DPS),
                wz = scaled(block[12], block[13], GYRO_RANGE_DPS),
                roll = scaled(block[14], block[15], ANGLE_RANGE_DEG),
                pitch = scaled(block[16], block[17], ANGLE_RANGE_DEG),
                yaw = scaled(block[18], block[19], ANGLE_RANGE_DEG),
            )
        }
        return ParseResult(readings, rejected)
    }

    /** Signed 16 bit little endian (low byte first) to acceleration in g. */
    fun toG(low: Byte, high: Byte): Double = scaled(low, high, ACCELERATION_RANGE_G)

    /** Signed 16 bit little endian (low byte first) scaled to ±[range]: value / 32768 * range. */
    fun scaled(low: Byte, high: Byte, range: Double): Double {
        val raw = (((high.toInt() and 0xFF) shl 8) or (low.toInt() and 0xFF)).toShort()
        return raw.toDouble() / SIGNED_16_BIT_FULL_SCALE * range
    }

    /** Bytes as upper-case hex separated by spaces, e.g. "55 61 00 08". */
    fun toHex(bytes: ByteArray): String =
        bytes.joinToString(" ") { "%02X".format(it.toInt() and 0xFF) }
}
