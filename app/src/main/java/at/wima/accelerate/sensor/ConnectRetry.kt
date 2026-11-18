package at.wima.accelerate.sensor

/**
 * Decides about the one automatic retry of a connection setup (Story 48): only for status [RETRY_STATUS]
 * before "connected", at most once per connect trigger. Pure Kotlin; the BLE client executes the decision.
 */
class ConnectRetry {

    sealed interface Decision {
        /** Close the GATT, wait [RETRY_DELAY_S], then connect again. */
        data object Retry : Decision

        /** Show the failure; [afterRetry] = the retry was used, the text gets "(nach 2 Versuchen)". */
        data class Fail(val afterRetry: Boolean) : Decision
    }

    private var attempt = 1
    private var pending = false

    /** True while the second (retry) attempt runs. */
    val isRetryAttempt: Boolean
        get() = attempt == 2

    /** New connect trigger (automatic, "Verbinden", "Start"): first attempt, no retry planned. */
    fun start() {
        attempt = 1
        pending = false
    }

    /** Setup failed; [status] is the GATT status or null for failures without status (timeout, not found). */
    fun onSetupFailed(status: Int?): Decision {
        if (attempt == 1 && status == RETRY_STATUS) {
            pending = true
            return Decision.Retry
        }
        pending = false
        return Decision.Fail(afterRetry = attempt >= 2)
    }

    /** Disconnect, background or Bluetooth off: a planned retry is dropped. */
    fun abort() {
        pending = false
    }

    /** The pause is over; returns true only if the retry is still planned (then the second attempt starts). */
    fun retryDue(): Boolean {
        if (!pending) return false
        pending = false
        attempt = 2
        return true
    }

    companion object {
        /** Android's general GATT error (GATT_ERROR). */
        const val RETRY_STATUS = 133

        /** Pause between closing the failed GATT and the second attempt. */
        const val RETRY_DELAY_S = 1.0

        const val AFTER_RETRY_SUFFIX_DE = " (nach 2 Versuchen)"
    }
}
