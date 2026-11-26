package at.wima.accelerate.sensor

/** Result of setting the rate (Story 47). */
sealed class RateResult {
    abstract val requested: SampleRate

    data class Confirmed(override val requested: SampleRate) : RateResult()

    /** Not confirmed; [sensorRegister] is the register value read back (null when there is none). */
    data class NotConfirmed(
        override val requested: SampleRate,
        val reason: Reason,
        val detail: String,
        val sensorRegister: Int? = null,
    ) : RateResult()

    enum class Reason(val key: String) {
        /** FFE9 is missing: the sensor offers no write access. */
        NO_WRITE_ACCESS("no_write_access"),

        /** A write could not be started or was answered with an error status, or its confirmation did not come. */
        WRITE_FAILED("write_failed"),

        /** No reply to the read-back within the deadline (or an unusable reply). */
        NO_REPLY("no_reply"),

        /** The sensor reports another value than the one written. */
        WRONG_VALUE("wrong_value"),
    }
}

/**
 * Sequence of commands for setting the rate, as a state machine; the BLE client executes the actions (one GATT
 * operation at a time) and reports confirmations, replies and deadlines. Pure Kotlin (pattern [ConnectRetry]).
 *
 * On connect: read rate before (log only) → (unlock) → write rate → (save) → read rate back → [write bandwidth] →
 * read bandwidth. On a change while connected: (unlock) → write rate → (save) → read rate back.
 * TEMP (Story 53, branch mess-0x1f): with [bandwidth] the code is written to 0x1F before it is read back, never
 * saved; with [rateSteps] false only the bandwidth is written and read back (change of the bandwidth alone).
 * A failed rate step ends the rate part; the bandwidth steps still follow (R4). It always ends with [Action.Finished].
 */
class RateSetup(
    private val rate: SampleRate,
    onConnect: Boolean,
    unlock: Boolean = RATE_UNLOCK,
    save: Boolean = RATE_SAVE,
    /** TEMP Story 53: bandwidth code to write to 0x1F; null = only read. */
    val bandwidthCode: Int? = null,
    /** TEMP Story 53: false = bandwidth change only (no rate steps, [Action.Finished] without rate result). */
    private val rateSteps: Boolean = true,
    bandwidthUnlock: Boolean = BANDWIDTH_UNLOCK,
) {
    enum class Step(val key: String, val rateStep: Boolean) {
        READ_BEFORE("read_before", false),
        UNLOCK("unlock", true),
        WRITE_RATE("write_rate", true),
        SAVE("save", true),
        READ_RATE("read_rate", true),
        UNLOCK_BANDWIDTH("unlock_bandwidth", false),
        WRITE_BANDWIDTH("write_bandwidth", false),
        READ_BANDWIDTH("read_bandwidth", false),
    }

    sealed class Action {
        /**
         * Write [bytes] to FFE9 and report the confirmation with [onWriteResult] and [seq]. For a read the reply may
         * come before the confirmation; it is accepted from now on.
         */
        class Send(val step: Step, val bytes: ByteArray, val seq: Int) : Action()

        /** Wait for a 0x55 0x71 reply with start register [register], report it with [onReply]. */
        data class AwaitReply(val step: Step, val register: Int) : Action()

        /** [result] is null for a bandwidth change only (TEMP Story 53). */
        data class Finished(val result: RateResult?) : Action()
    }

    init {
        require(rateSteps || bandwidthCode != null) { "a setup without rate steps needs a bandwidth code" }
    }

    private val steps: List<Step> = buildList {
        if (rateSteps) {
            if (onConnect) add(Step.READ_BEFORE)
            if (unlock) add(Step.UNLOCK)
            add(Step.WRITE_RATE)
            if (save) add(Step.SAVE)
            add(Step.READ_RATE)
        }
        if (bandwidthCode != null) {
            if (bandwidthUnlock) add(Step.UNLOCK_BANDWIDTH)
            add(Step.WRITE_BANDWIDTH)
        }
        if (onConnect || bandwidthCode != null) add(Step.READ_BANDWIDTH)
    }
    private var index = 0
    private var seq = 0
    private var awaitingReply = false
    private var writeConfirmed = false
    private var result: RateResult? = null
    private val logLines = ArrayList<String>()

    /** Register value read before writing (log only), null when not read. */
    var registerBefore: Int? = null
        private set

    /** Bandwidth register as read back (after writing it, TEMP Story 53), null when not read. */
    var bandwidth: Int? = null
        private set

    /** Log lines produced since the last call (without prefix). */
    fun drainLog(): List<String> {
        val lines = ArrayList(logLines)
        logLines.clear()
        return lines
    }

    fun start(): Action = actionForCurrent()

    /**
     * Confirmation of the write with [writeSeq]; [ok] false = not started or error status. Returns null for the
     * confirmation of an earlier step (its reply already came) - nothing to do then.
     */
    fun onWriteResult(writeSeq: Int, ok: Boolean, detail: String): Action? {
        if (writeSeq != seq || index >= steps.size) return null
        val step = steps[index]
        if (!ok) {
            logLines += "rate step=${step.key} write failed: $detail"
            awaitingReply = false
            return failStep(step, RateResult.Reason.WRITE_FAILED, "$detail (${step.key})")
        }
        writeConfirmed = true
        if (step.awaitsReply()) {
            return if (awaitingReply) Action.AwaitReply(step, step.register()) else null
        }
        logLines += "rate step=${step.key} ok"
        return next()
    }

    /** A notification while a reply is awaited; returns null when it contains no reply (keep waiting). */
    fun onReply(reply: SensorCommand.Reply): Action? {
        if (!awaitingReply) return null
        val step = steps[index]
        return when (reply) {
            SensorCommand.Reply.None -> null
            SensorCommand.Reply.TooShort -> {
                logLines += "rate step=${step.key} reply too short"
                awaitingReply = false
                failStep(step, RateResult.Reason.NO_REPLY, "reply too short")
            }
            is SensorCommand.Reply.WrongRegister -> {
                logLines += "rate step=${step.key} reply for register ${hex(reply.register)} ignored, waiting"
                null
            }
            is SensorCommand.Reply.Value -> {
                awaitingReply = false
                onValue(step, reply.first)
            }
        }
    }

    /** The deadline of the current step expired (confirmation or reply missing). */
    fun onTimeout(): Action {
        if (index >= steps.size) return actionForCurrent()
        val step = steps[index]
        val noReply = writeConfirmed && awaitingReply
        val what = if (noReply) "no reply" else "no write confirmation"
        logLines += "rate step=${step.key} timeout: $what"
        awaitingReply = false
        return if (noReply) {
            failStep(step, RateResult.Reason.NO_REPLY, what)
        } else {
            failStep(step, RateResult.Reason.WRITE_FAILED, what)
        }
    }

    private fun onValue(step: Step, value: Int): Action {
        when (step) {
            Step.READ_BEFORE -> {
                registerBefore = value
                logLines += "rate before write reg=${hex(SensorCommand.REG_RATE)} value=${hex(value)} (${describe(value)})"
            }
            Step.READ_RATE -> {
                if (value != rate.register) {
                    logLines += "rate readback reg=${hex(SensorCommand.REG_RATE)} value=${hex(value)} (${describe(value)}) " +
                        "mismatch, written ${hex(rate.register)}"
                    return failStep(step, RateResult.Reason.WRONG_VALUE, "sensor ${describe(value)}", value)
                }
                logLines += "rate readback reg=${hex(SensorCommand.REG_RATE)} value=${hex(value)} (${describe(value)}) ok"
                result = RateResult.Confirmed(rate)
            }
            Step.READ_BANDWIDTH -> {
                bandwidth = value
                val check = when (bandwidthCode) {
                    null -> ""
                    value -> " ok"
                    else -> " mismatch, written ${hex(bandwidthCode)}"
                }
                logLines += "bandwidth reg=${hex(SensorCommand.REG_BANDWIDTH)} value=${hex(value)}$check"
            }
            Step.UNLOCK, Step.WRITE_RATE, Step.SAVE, Step.UNLOCK_BANDWIDTH, Step.WRITE_BANDWIDTH -> Unit // no reply expected
        }
        return next()
    }

    /** A failed rate step ends the rate part; other steps are only logged. Then on with the next step. */
    private fun failStep(step: Step, reason: RateResult.Reason, detail: String, register: Int? = null): Action {
        if (step.rateStep) {
            result = RateResult.NotConfirmed(rate, reason, detail, register)
            // Skip the remaining rate steps, keep the others (bandwidth)
            while (index + 1 < steps.size && steps[index + 1].rateStep) index++
        }
        return next()
    }

    private fun next(): Action {
        index++
        return actionForCurrent()
    }

    private fun actionForCurrent(): Action {
        if (index >= steps.size) {
            if (!rateSteps) return Action.Finished(null)
            val r = result ?: RateResult.NotConfirmed(rate, RateResult.Reason.NO_REPLY, "no read-back")
            return Action.Finished(r)
        }
        val step = steps[index]
        seq++
        awaitingReply = step.awaitsReply()
        writeConfirmed = false
        return Action.Send(step, step.bytes(), seq)
    }

    private fun Step.awaitsReply() = this == Step.READ_BEFORE || this == Step.READ_RATE || this == Step.READ_BANDWIDTH

    private fun Step.register() = if (this == Step.READ_BANDWIDTH) SensorCommand.REG_BANDWIDTH else SensorCommand.REG_RATE

    private fun Step.bytes(): ByteArray = when (this) {
        Step.READ_BEFORE, Step.READ_RATE -> SensorCommand.readRegister(SensorCommand.REG_RATE)
        Step.UNLOCK -> SensorCommand.UNLOCK
        Step.WRITE_RATE -> SensorCommand.setRate(rate)
        Step.SAVE -> SensorCommand.SAVE
        Step.READ_BANDWIDTH -> SensorCommand.readRegister(SensorCommand.REG_BANDWIDTH)
        Step.UNLOCK_BANDWIDTH -> SensorCommand.UNLOCK
        Step.WRITE_BANDWIDTH -> SensorCommand.setBandwidth(requireNotNull(bandwidthCode))
    }

    companion object {
        /** TEMP Story 53: unlock (FF AA 69 88 B5) before writing 0x1F; never saved. */
        const val BANDWIDTH_UNLOCK = false

        /** TEMP Story 53: bandwidth codes to choose from (WitMotion standard protocol: 0x00 = 256 Hz … 0x06 = 5 Hz). */
        val BANDWIDTH_CODES: List<Int> = (0x00..0x06).toList()

        /** TEMP Story 53: bandwidth written on connect after the app starts (value the sensor had before). */
        const val BANDWIDTH_START = 0x04

        /** Unlock (FF AA 69 88 B5) before writing; set by the experiment (Story 47, V5). */
        const val RATE_UNLOCK = false

        /** Save (FF AA 00 00 00) after writing; set by the experiment (Story 47, V5, R3). */
        const val RATE_SAVE = false

        fun hex(v: Int) = "0x%02X".format(v)

        /** "10 Hz" for a known register value, else "unknown rate". */
        fun describe(register: Int): String = SampleRate.fromRegister(register)?.let { "${it.hz} Hz" } ?: "unknown rate"
    }
}
