package at.wima.accelerate.sensor

import at.wima.accelerate.sensor.ConnectRetry.Decision
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ConnectRetryTest {

    private fun started() = ConnectRetry().apply { start() }

    @Test
    fun status133InFirstAttemptRetries() {
        val r = started()
        assertEquals(Decision.Retry, r.onSetupFailed(133))
        assertTrue(r.retryDue())
        assertTrue(r.isRetryAttempt)
    }

    @Test
    fun otherStatusFailsWithoutSuffix() {
        for (status in listOf(0, 8, 19, 62, 147)) {
            assertEquals(Decision.Fail(afterRetry = false), started().onSetupFailed(status))
        }
    }

    @Test
    fun noStatusFailsWithoutSuffix() {
        // timeout, sensor not found
        assertEquals(Decision.Fail(afterRetry = false), started().onSetupFailed(null))
    }

    @Test
    fun second133FailsAfterRetry() {
        val r = started()
        r.onSetupFailed(133)
        r.retryDue()
        assertEquals(Decision.Fail(afterRetry = true), r.onSetupFailed(133))
    }

    @Test
    fun otherFailureInSecondAttemptFailsAfterRetry() {
        val r = started()
        r.onSetupFailed(133)
        r.retryDue()
        assertEquals(Decision.Fail(afterRetry = true), r.onSetupFailed(null))
    }

    @Test
    fun abortDuringPauseDropsRetry() {
        val r = started()
        r.onSetupFailed(133)
        r.abort()
        assertFalse(r.retryDue())
        assertFalse(r.isRetryAttempt)
    }

    @Test
    fun newTriggerAllowsOneRetryAgain() {
        val r = started()
        r.onSetupFailed(133)
        r.retryDue()
        r.onSetupFailed(133)
        r.start()
        assertFalse(r.isRetryAttempt)
        assertEquals(Decision.Retry, r.onSetupFailed(133))
    }

    @Test
    fun atMostOneRetryPerTrigger() {
        val r = started()
        r.onSetupFailed(133)
        assertTrue(r.retryDue())
        assertEquals(Decision.Fail(afterRetry = true), r.onSetupFailed(133))
        assertFalse(r.retryDue())
        assertEquals(Decision.Fail(afterRetry = true), r.onSetupFailed(133))
    }
}
