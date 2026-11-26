package at.wima.accelerate.sensor

import at.wima.accelerate.sensor.RateSetup.Action
import at.wima.accelerate.sensor.RateSetup.Step
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RateSetupTest {

    private fun value(register: Int, v: Int) = SensorCommand.Reply.Value(register, IntArray(8).also { it[0] = v })

    /** Sends the write confirmation for [a] and returns the next action. */
    private fun ack(p: RateSetup, a: Action): Action? = p.onWriteResult((a as Action.Send).seq, true, "status=0")

    private fun step(a: Action?) = (a as Action.Send).step

    private fun finished(a: Action?) = (a as Action.Finished).result

    @Test
    fun connectSuccessReadsBeforeWritesReadsBackAndReadsBandwidth() {
        val p = RateSetup(SampleRate.HZ_50, onConnect = true, unlock = false, save = false)
        var a: Action? = p.start()
        assertEquals(Step.READ_BEFORE, step(a))
        assertTrue(ack(p, a!!) is Action.AwaitReply)
        a = p.onReply(value(0x03, 0x06))
        assertEquals(0x06, p.registerBefore)
        assertEquals(Step.WRITE_RATE, step(a))
        assertArrayEquals(SensorCommand.setRate(SampleRate.HZ_50), (a as Action.Send).bytes)
        a = ack(p, a)
        assertEquals(Step.READ_RATE, step(a))
        assertTrue(ack(p, a!!) is Action.AwaitReply)
        a = p.onReply(value(0x03, 0x08))
        assertEquals(Step.READ_BANDWIDTH, step(a))
        ack(p, a!!)
        a = p.onReply(value(0x1F, 0x04))
        assertEquals(RateResult.Confirmed(SampleRate.HZ_50), finished(a))
        assertEquals(0x04, p.bandwidth)
    }

    @Test
    fun changeWithUnlockAndSaveHasNoBeforeAndNoBandwidth() {
        val p = RateSetup(SampleRate.HZ_100, onConnect = false, unlock = true, save = true)
        var a: Action? = p.start()
        assertEquals(Step.UNLOCK, step(a))
        a = ack(p, a!!)
        assertEquals(Step.WRITE_RATE, step(a))
        a = ack(p, a!!)
        assertEquals(Step.SAVE, step(a))
        a = ack(p, a!!)
        assertEquals(Step.READ_RATE, step(a))
        ack(p, a!!)
        assertEquals(RateResult.Confirmed(SampleRate.HZ_100), finished(p.onReply(value(0x03, 0x09))))
    }

    @Test
    fun wrongValueIsNotConfirmedWithSensorRegisterAndBandwidthStillRead() {
        val p = RateSetup(SampleRate.HZ_100, onConnect = true, unlock = false, save = false)
        var a = p.start()
        ack(p, a)
        a = p.onReply(value(0x03, 0x06))!!
        a = ack(p, a)!! // write
        ack(p, a) // read back
        a = p.onReply(value(0x03, 0x06))!!
        assertEquals(Step.READ_BANDWIDTH, step(a))
        ack(p, a)
        val r = finished(p.onReply(value(0x1F, 0x04))) as RateResult.NotConfirmed
        assertEquals(RateResult.Reason.WRONG_VALUE, r.reason)
        assertEquals(0x06, r.sensorRegister)
    }

    @Test
    fun rejectedWriteSkipsReadBackButReadsBandwidth() {
        val p = RateSetup(SampleRate.HZ_50, onConnect = true, unlock = false, save = false)
        var a = p.start()
        ack(p, a)
        a = p.onReply(value(0x03, 0x06))!!
        assertEquals(Step.WRITE_RATE, step(a))
        a = p.onWriteResult((a as Action.Send).seq, false, "status=3")!!
        assertEquals(Step.READ_BANDWIDTH, step(a))
        ack(p, a)
        val r = finished(p.onReply(value(0x1F, 0x04))) as RateResult.NotConfirmed
        assertEquals(RateResult.Reason.WRITE_FAILED, r.reason)
    }

    @Test
    fun missingReplyEndsByTimeoutAsNoReply() {
        val p = RateSetup(SampleRate.HZ_50, onConnect = false, unlock = false, save = false)
        var a = p.start()
        a = ack(p, a)!! // write
        assertEquals(Step.READ_RATE, step(a))
        ack(p, a)
        val r = finished(p.onTimeout()) as RateResult.NotConfirmed
        assertEquals(RateResult.Reason.NO_REPLY, r.reason)
    }

    @Test
    fun missingWriteConfirmationIsWriteFailed() {
        val p = RateSetup(SampleRate.HZ_50, onConnect = false, unlock = false, save = false)
        p.start()
        val r = finished(p.onTimeout()) as RateResult.NotConfirmed
        assertEquals(RateResult.Reason.WRITE_FAILED, r.reason)
    }

    @Test
    fun replyBeforeWriteConfirmationIsAcceptedAndLateConfirmationIgnored() {
        val p = RateSetup(SampleRate.HZ_20, onConnect = false, unlock = false, save = false)
        var a = p.start()
        a = ack(p, a)!! // write
        val readSeq = (a as Action.Send).seq
        val done = p.onReply(value(0x03, 0x07))
        assertEquals(RateResult.Confirmed(SampleRate.HZ_20), finished(done))
        assertNull(p.onWriteResult(readSeq, true, "status=0"))
    }

    @Test
    fun replyForOtherRegisterKeepsWaitingAndDataIsNoReply() {
        val p = RateSetup(SampleRate.HZ_50, onConnect = false, unlock = false, save = false)
        var a = p.start()
        a = ack(p, a)!!
        ack(p, a)
        assertNull(p.onReply(SensorCommand.Reply.WrongRegister(0x3A)))
        assertNull(p.onReply(SensorCommand.Reply.None))
        assertEquals(RateResult.Confirmed(SampleRate.HZ_50), finished(p.onReply(value(0x03, 0x08))))
    }

    @Test
    fun failedReadBeforeIsOnlyLogged() {
        val p = RateSetup(SampleRate.HZ_50, onConnect = true, unlock = false, save = false)
        p.start()
        val a = p.onTimeout() // read before: no confirmation
        assertEquals(Step.WRITE_RATE, step(a))
        assertNull(p.registerBefore)
        assertTrue(p.drainLog().any { it.contains("read_before") })
    }

    // ------------------------------------------------------------------ Story 53: bandwidth 0x1F

    @Test
    fun connectWritesBandwidthAfterTheRateAndReadsItBack() {
        val p = RateSetup(SampleRate.HZ_200, onConnect = true, unlock = false, save = false, bandwidthCode = 0x00)
        var a: Action? = p.start()
        ack(p, a!!)
        a = p.onReply(value(0x03, 0x06))
        a = ack(p, a!!) // write rate
        ack(p, a!!)
        a = p.onReply(value(0x03, 0x0B))
        assertEquals(Step.WRITE_BANDWIDTH, step(a))
        assertArrayEquals(SensorCommand.setBandwidth(0x00), (a as Action.Send).bytes)
        a = ack(p, a)
        assertEquals(Step.READ_BANDWIDTH, step(a))
        ack(p, a!!)
        assertEquals(RateResult.Confirmed(SampleRate.HZ_200), finished(p.onReply(value(0x1F, 0x00))))
        assertEquals(0x00, p.bandwidth)
        assertTrue(p.drainLog().contains("bandwidth reg=0x1F value=0x00 ok"))
    }

    @Test
    fun changeWritesRateAndBandwidthWithoutSave() {
        val p = RateSetup(SampleRate.HZ_50, onConnect = false, unlock = false, save = false, bandwidthCode = 0x04)
        var a: Action? = p.start()
        assertEquals(Step.WRITE_RATE, step(a))
        a = ack(p, a!!)
        assertEquals(Step.READ_RATE, step(a))
        ack(p, a!!)
        a = p.onReply(value(0x03, 0x08))
        assertEquals(Step.WRITE_BANDWIDTH, step(a))
        a = ack(p, a!!)
        assertEquals(Step.READ_BANDWIDTH, step(a))
        ack(p, a!!)
        assertEquals(RateResult.Confirmed(SampleRate.HZ_50), finished(p.onReply(value(0x1F, 0x04))))
        assertEquals(0x04, p.bandwidth)
    }

    @Test
    fun bandwidthMismatchIsLoggedAndTheReadValueKept() {
        val p = RateSetup(SampleRate.HZ_200, onConnect = false, unlock = false, save = false, bandwidthCode = 0x00)
        var a = p.start()
        a = ack(p, a)!!
        ack(p, a)
        a = p.onReply(value(0x03, 0x0B))!!
        a = ack(p, a)!!
        ack(p, a)
        assertEquals(RateResult.Confirmed(SampleRate.HZ_200), finished(p.onReply(value(0x1F, 0x04))))
        assertEquals(0x04, p.bandwidth)
        assertTrue(p.drainLog().any { it.contains("mismatch, written 0x00") })
    }

    @Test
    fun failedRateStillWritesAndReadsTheBandwidth() {
        val p = RateSetup(SampleRate.HZ_200, onConnect = false, unlock = false, save = false, bandwidthCode = 0x00)
        var a = p.start()
        a = p.onWriteResult((a as Action.Send).seq, false, "status=3")!!
        assertEquals(Step.WRITE_BANDWIDTH, step(a))
        a = p.onWriteResult((a as Action.Send).seq, false, "status=3")!!
        assertEquals(Step.READ_BANDWIDTH, step(a))
        ack(p, a)
        val r = finished(p.onReply(value(0x1F, 0x04))) as RateResult.NotConfirmed
        assertEquals(RateResult.Reason.WRITE_FAILED, r.reason)
        assertEquals(0x04, p.bandwidth)
    }
}