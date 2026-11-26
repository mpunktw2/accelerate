package at.wima.accelerate.sensor

/**
 * Commands to the WT901BLE (written to FFE9) and the evaluation of register replies (0x55 0x71 over FFE4).
 * Sources: WitMotion BLE 5.0 protocol and SDK (claude/story47_1_auszug.md, section 1). Pure Kotlin.
 */
object SensorCommand {
    const val REG_SAVE = 0x00
    const val REG_RATE = 0x03
    const val REG_BANDWIDTH = 0x1F
    const val REG_UNLOCK = 0x69
    private const val CMD_READ = 0x27
    private const val REPLY_ID: Byte = 0x71
    private const val REPLY_WORDS = 8

    /** Unlock: FF AA 69 88 B5. */
    val UNLOCK: ByteArray = command(REG_UNLOCK, 0x88, 0xB5)

    /** Save the current configuration in the sensor: FF AA 00 00 00. */
    val SAVE: ByteArray = command(REG_SAVE, 0x00, 0x00)

    /** Set the output rate: FF AA 03 <register> 00. */
    fun setRate(rate: SampleRate): ByteArray = command(REG_RATE, rate.register, 0x00)

    /** TEMP Story 53: set the bandwidth: FF AA 1F <code> 00 (never followed by a save). */
    fun setBandwidth(code: Int): ByteArray = command(REG_BANDWIDTH, code, 0x00)

    /** Read 8 registers starting at [register]: FF AA 27 <register> 00. */
    fun readRegister(register: Int): ByteArray = command(CMD_READ, register, 0x00)

    private fun command(register: Int, low: Int, high: Int): ByteArray =
        byteArrayOf(0xFF.toByte(), 0xAA.toByte(), register.toByte(), low.toByte(), high.toByte())

    sealed class Reply {
        /** Reply for the expected register; [words] are the 8 register values (unsigned 16 bit, low byte first). */
        class Value(val register: Int, val words: IntArray) : Reply() {
            val first: Int get() = words[0]
        }

        /** A 0x55 0x71 block for another start register. */
        class WrongRegister(val register: Int) : Reply()

        /** A 0x55 0x71 block shorter than 20 bytes. */
        object TooShort : Reply()

        /** No 0x55 0x71 block in this notification. */
        object None : Reply()
    }

    /** Looks for a 0x55 0x71 block in the 20-byte blocks of a notification and checks its start register. */
    fun parseReply(bytes: ByteArray, expectedRegister: Int): Reply {
        var offset = 0
        var result: Reply = Reply.None
        while (offset < bytes.size) {
            val end = minOf(offset + Wt901Parser.BLOCK_SIZE, bytes.size)
            val isReply = end - offset >= 2 && bytes[offset] == Wt901Parser.HEADER && bytes[offset + 1] == REPLY_ID
            if (isReply) {
                if (end - offset < Wt901Parser.BLOCK_SIZE) return Reply.TooShort
                val register = word(bytes, offset + 2)
                if (register != expectedRegister) {
                    result = Reply.WrongRegister(register)
                } else {
                    return Reply.Value(register, IntArray(REPLY_WORDS) { word(bytes, offset + 4 + 2 * it) })
                }
            }
            offset = end
        }
        return result
    }

    /**
     * The notification without its 0x55 0x71 blocks (Story 47: the sensor sends a reply together with a data block
     * in one notification); the remaining blocks go to the parser as usual.
     */
    fun withoutReplies(bytes: ByteArray): ByteArray {
        val out = java.io.ByteArrayOutputStream(bytes.size)
        var offset = 0
        while (offset < bytes.size) {
            val end = minOf(offset + Wt901Parser.BLOCK_SIZE, bytes.size)
            val isReply = end - offset >= 2 && bytes[offset] == Wt901Parser.HEADER && bytes[offset + 1] == REPLY_ID
            if (!isReply) out.write(bytes, offset, end - offset)
            offset = end
        }
        return out.toByteArray()
    }

    /** Unsigned 16 bit, low byte first. */
    private fun word(bytes: ByteArray, at: Int): Int = (bytes[at].toInt() and 0xFF) or ((bytes[at + 1].toInt() and 0xFF) shl 8)
}
