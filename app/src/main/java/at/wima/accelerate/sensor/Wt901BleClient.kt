package at.wima.accelerate.sensor

import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.bluetooth.BluetoothStatusCodes
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.os.Build
import android.os.Handler
import android.os.SystemClock
import android.util.Log
import at.wima.accelerate.MainActivity.Companion.LOG_TAG
import java.util.UUID

/**
 * BLE connection to the WT901BLE: scan for the fixed address, connect, enable notifications (CCCD only, no
 * commands are written to the sensor), deliver notifications, disconnect.
 *
 * All [Listener] calls and all internal state changes happen on the thread of [handler] (main thread).
 * GATT callbacks arrive on a binder thread; their receive time is taken there and the work is posted.
 * Permissions are checked by the caller; a SecurityException is reported as a failure.
 */
@SuppressLint("MissingPermission")
class Wt901BleClient(
    private val context: Context,
    private val handler: Handler,
    private val listener: Listener,
) {
    interface Listener {
        /** Setup step changed (scanning or connecting). */
        fun onSetupStep(step: SetupStep)

        /** Notifications are enabled; data flows from now on. */
        fun onConnected()

        /** One notification with its receive time (SystemClock.elapsedRealtimeNanos()). */
        fun onNotification(bytes: ByteArray, timestampNanos: Long)

        /** Setup failed before [onConnected]; [reasonDe] is shown to the user (German). */
        fun onSetupFailed(reasonDe: String, logReason: String)

        /** An established connection was lost (not requested by the app). */
        fun onConnectionLost(status: Int)
    }

    enum class SetupStep { SCANNING, CONNECTING, RETRYING }

    private enum class State { IDLE, SCANNING, CONNECTING, RETRY_WAIT, CONNECTED, DISCONNECTING }

    private var state = State.IDLE
    private var connectionId = 0
    private var tapNanos = 0L
    private var gatt: BluetoothGatt? = null
    private var device: BluetoothDevice? = null
    private val retry = ConnectRetry()
    private var characteristic: BluetoothGattCharacteristic? = null
    private val seenOtherDevices = HashSet<String>()
    private var notificationsBeforeSetupComplete = 0

    private val scanTimeout = Runnable { onScanTimeout() }
    private val setupTimeout = Runnable { onSetupTimeout() }
    private val retryRunnable = Runnable { onRetryDue() }
    private val disconnectTimeout = Runnable {
        log("cccd disable not confirmed within $DISCONNECT_CCCD_TIMEOUT_MS ms, closing anyway")
        finishDisconnect()
    }

    /** Starts scan and connection. [connectionId] numbers the log lines; [tapNanos] is the time of the tap. */
    fun connect(connectionId: Int, tapNanos: Long) {
        if (state != State.IDLE) {
            log("connect requested in state $state, closing previous connection first")
            closeNow("new connect")
        }
        this.connectionId = connectionId
        this.tapNanos = tapNanos
        seenOtherDevices.clear()
        notificationsBeforeSetupComplete = 0
        device = null
        retry.start()

        val adapter = context.getSystemService(BluetoothManager::class.java)?.adapter
        if (adapter == null) {
            fail("Kein Bluetooth auf diesem Gerät", "no bluetooth adapter")
            return
        }
        val scanner = adapter.bluetoothLeScanner
        if (scanner == null) {
            fail("Bluetooth ist nicht bereit", "bluetoothLeScanner is null (bluetooth off?)")
            return
        }
        val settings = ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY).build()
        try {
            // No hardware filter: an address filter may miss a random address type; the address is compared below.
            scanner.startScan(null, settings, scanCallback)
        } catch (e: SecurityException) {
            fail("Berechtigung für die Bluetooth-Suche fehlt", "startScan SecurityException: ${e.message}")
            return
        }
        state = State.SCANNING
        log("scan started, looking for $SENSOR_ADDRESS, timeout $SCAN_TIMEOUT_MS ms")
        handler.postDelayed(scanTimeout, SCAN_TIMEOUT_MS)
        listener.onSetupStep(SetupStep.SCANNING)
    }

    /**
     * Ends the connection on request of the app. When connected, notifications are switched off first
     * (CCCD 00 00), then the GATT connection is closed (at the latest after [DISCONNECT_CCCD_TIMEOUT_MS]).
     */
    fun disconnect(why: String) {
        when (state) {
            State.IDLE -> log("disconnect ($why) requested, already idle")
            State.SCANNING, State.CONNECTING, State.RETRY_WAIT -> {
                log("setup aborted ($why) in state $state")
                closeNow(why)
            }
            State.CONNECTED -> {
                log("disconnect ($why): disabling notifications")
                state = State.DISCONNECTING
                val g = gatt
                val c = characteristic
                if (g == null || c == null || !writeCccd(g, c, BluetoothGattDescriptor.DISABLE_NOTIFICATION_VALUE)) {
                    log("cccd disable could not be started, closing directly")
                    finishDisconnect()
                    return
                }
                handler.postDelayed(disconnectTimeout, DISCONNECT_CCCD_TIMEOUT_MS)
            }
            State.DISCONNECTING -> log("disconnect ($why) requested, already disconnecting")
        }
    }

    /** Closes everything immediately without waiting for the sensor (Bluetooth off, app destroyed). */
    fun closeNow(why: String) {
        handler.removeCallbacks(scanTimeout)
        handler.removeCallbacks(setupTimeout)
        handler.removeCallbacks(disconnectTimeout)
        handler.removeCallbacks(retryRunnable)
        retry.abort()
        if (state == State.SCANNING) stopScan()
        val g = gatt
        if (g != null) {
            try {
                g.disconnect()
                g.close()
            } catch (e: SecurityException) {
                log("close: SecurityException ${e.message}")
            }
            log("gatt closed ($why)")
        }
        gatt = null
        characteristic = null
        state = State.IDLE
    }

    // ------------------------------------------------------------------ scan

    private val scanCallback = object : ScanCallback() {
        override fun onScanResult(callbackType: Int, result: ScanResult) {
            handler.post { onScanResultOnMain(result) }
        }

        override fun onScanFailed(errorCode: Int) {
            handler.post {
                if (state != State.SCANNING) return@post
                handler.removeCallbacks(scanTimeout)
                state = State.IDLE
                fail("Bluetooth-Suche fehlgeschlagen (Code $errorCode)", "scan failed, errorCode=$errorCode")
            }
        }
    }

    private fun onScanResultOnMain(result: ScanResult) {
        if (state != State.SCANNING) return
        val address = result.device.address
        if (!address.equals(SENSOR_ADDRESS, ignoreCase = true)) {
            seenOtherDevices += address
            return
        }
        handler.removeCallbacks(scanTimeout)
        stopScan()
        log("sensor found rssi=${result.rssi} other_devices_seen=${seenOtherDevices.size} ${since()}")
        device = result.device
        startGatt(result.device)
    }

    private fun onScanTimeout() {
        if (state != State.SCANNING) return
        stopScan()
        state = State.IDLE
        val hint = if (seenOtherDevices.isEmpty()) {
            " (no device at all seen: scanning may be throttled by Android after >5 scan starts in 30 s)"
        } else {
            ""
        }
        fail(
            "Sensor nicht gefunden – aus, außer Reichweite oder mit anderem Gerät verbunden",
            "scan timeout after $SCAN_TIMEOUT_MS ms, sensor not seen, other_devices_seen=${seenOtherDevices.size}$hint",
        )
    }

    private fun stopScan() {
        try {
            context.getSystemService(BluetoothManager::class.java)?.adapter?.bluetoothLeScanner?.stopScan(scanCallback)
            log("scan stopped")
        } catch (e: SecurityException) {
            log("stopScan SecurityException: ${e.message}")
        } catch (e: IllegalStateException) {
            log("stopScan not possible (bluetooth off?): ${e.message}")
        }
    }

    // ------------------------------------------------------------------ gatt

    private fun startGatt(device: BluetoothDevice) {
        state = State.CONNECTING
        listener.onSetupStep(if (retry.isRetryAttempt) SetupStep.RETRYING else SetupStep.CONNECTING)
        handler.postDelayed(setupTimeout, SETUP_TIMEOUT_MS)
        log("connecting (autoConnect=false, transport LE), setup timeout $SETUP_TIMEOUT_MS ms")
        try {
            gatt = device.connectGatt(context, false, gattCallback, BluetoothDevice.TRANSPORT_LE)
        } catch (e: SecurityException) {
            closeNow("connectGatt SecurityException")
            fail("Berechtigung für die Bluetooth-Verbindung fehlt", "connectGatt SecurityException: ${e.message}")
            return
        }
        if (gatt == null) {
            closeNow("connectGatt returned null")
            fail("Verbindungsaufbau nicht möglich", "connectGatt returned null")
        }
    }

    /** Pause after a status 133 is over: second attempt with the device from the scan (no new scan). */
    private fun onRetryDue() {
        if (state != State.RETRY_WAIT || !retry.retryDue()) return
        val d = device
        if (d == null) {
            state = State.IDLE
            fail("Verbindungsaufbau nicht möglich", "retry without device from scan")
            return
        }
        log("retry connecting ${since()}")
        startGatt(d)
    }

    private fun onSetupTimeout() {
        if (state != State.CONNECTING) return
        closeNow("setup timeout")
        fail(
            "Verbindungsaufbau: Zeitüberschreitung nach ${SETUP_TIMEOUT_MS / 1000} s",
            "setup timeout after $SETUP_TIMEOUT_MS ms",
        )
    }

    private val gattCallback = object : BluetoothGattCallback() {
        override fun onConnectionStateChange(g: BluetoothGatt, status: Int, newState: Int) {
            handler.post { onConnectionStateChangeOnMain(g, status, newState) }
        }

        override fun onServicesDiscovered(g: BluetoothGatt, status: Int) {
            handler.post { onServicesDiscoveredOnMain(g, status) }
        }

        override fun onDescriptorWrite(g: BluetoothGatt, descriptor: BluetoothGattDescriptor, status: Int) {
            handler.post { onDescriptorWriteOnMain(g, status) }
        }

        // Android 13+ (API 33)
        override fun onCharacteristicChanged(
            g: BluetoothGatt,
            c: BluetoothGattCharacteristic,
            value: ByteArray,
        ) {
            val t = SystemClock.elapsedRealtimeNanos()
            val copy = value.copyOf()
            handler.post { onNotificationOnMain(g, c, copy, t) }
        }

        // Android 11/12 (API 30-32); not called on API 33+ because the override above exists
        @Deprecated("Deprecated in API 33")
        override fun onCharacteristicChanged(g: BluetoothGatt, c: BluetoothGattCharacteristic) {
            val t = SystemClock.elapsedRealtimeNanos()
            @Suppress("DEPRECATION")
            val copy = c.value?.copyOf() ?: ByteArray(0)
            handler.post { onNotificationOnMain(g, c, copy, t) }
        }
    }

    private fun onConnectionStateChangeOnMain(g: BluetoothGatt, status: Int, newState: Int) {
        if (g !== gatt) return
        log("connection state ${stateName(newState)} status=$status (${statusNameEn(status)}) state=$state ${since()}")
        if (newState == BluetoothProfile.STATE_CONNECTED) {
            if (state != State.CONNECTING) return
            if (status != BluetoothGatt.GATT_SUCCESS) {
                closeNow("connected with error status")
                fail("Verbindungsaufbau fehlgeschlagen (${statusDe(status)})", "connected with status=$status", status)
                return
            }
            if (!g.discoverServices()) {
                closeNow("discoverServices failed")
                fail("Dienste des Sensors nicht abrufbar", "discoverServices returned false")
            }
            return
        }
        if (newState != BluetoothProfile.STATE_DISCONNECTED) return
        when (state) {
            State.CONNECTING -> {
                closeNow("disconnected during setup")
                fail("Verbindungsaufbau fehlgeschlagen (${statusDe(status)})", "disconnected during setup, status=$status", status)
            }
            State.CONNECTED -> {
                closeNow("connection lost")
                listener.onConnectionLost(status)
            }
            State.DISCONNECTING -> finishDisconnect()
            State.IDLE, State.SCANNING, State.RETRY_WAIT -> Unit
        }
    }

    private fun onServicesDiscoveredOnMain(g: BluetoothGatt, status: Int) {
        if (g !== gatt || state != State.CONNECTING) return
        if (status != BluetoothGatt.GATT_SUCCESS) {
            closeNow("service discovery failed")
            fail("Dienste des Sensors nicht abrufbar (Status $status)", "service discovery status=$status", status)
            return
        }
        val list = g.services.joinToString("; ") { s ->
            s.uuid.toString() + " [" + s.characteristics.joinToString(", ") { c ->
                c.uuid.toString().substring(4, 8) + " props=0x" + Integer.toHexString(c.properties)
            } + "]"
        }
        log("services discovered: $list")
        val service = g.getService(SERVICE_UUID)
        if (service == null) {
            closeNow("service missing")
            fail("Sensor-Dienst FFE5 fehlt", "service $SERVICE_UUID not found")
            return
        }
        val c = service.getCharacteristic(NOTIFY_CHARACTERISTIC_UUID)
        if (c == null) {
            closeNow("characteristic missing")
            fail("Sensor-Kennwert FFE4 fehlt", "characteristic $NOTIFY_CHARACTERISTIC_UUID not found in $SERVICE_UUID")
            return
        }
        if (!g.setCharacteristicNotification(c, true)) {
            closeNow("setCharacteristicNotification failed")
            fail("Benachrichtigungen nicht einschaltbar", "setCharacteristicNotification returned false")
            return
        }
        characteristic = c
        if (!writeCccd(g, c, BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE)) {
            closeNow("cccd write not started")
            fail("Benachrichtigungen nicht einschaltbar", "cccd enable write could not be started")
        }
    }

    private fun onDescriptorWriteOnMain(g: BluetoothGatt, status: Int) {
        if (g !== gatt) return
        when (state) {
            State.CONNECTING -> {
                log("cccd enable status=$status ${since()}")
                if (status != BluetoothGatt.GATT_SUCCESS) {
                    closeNow("cccd enable failed")
                    fail("Benachrichtigungen nicht einschaltbar (Status $status)", "cccd enable status=$status", status)
                    return
                }
                handler.removeCallbacks(setupTimeout)
                if (retry.isRetryAttempt) log("retry result=ok")
                val accepted = g.requestConnectionPriority(BluetoothGatt.CONNECTION_PRIORITY_HIGH)
                log("connection priority HIGH requested, accepted=$accepted")
                if (notificationsBeforeSetupComplete > 0) {
                    log("$notificationsBeforeSetupComplete notifications arrived before setup was complete and were not evaluated")
                }
                state = State.CONNECTED
                listener.onConnected()
            }
            State.DISCONNECTING -> {
                log("cccd disable status=$status")
                finishDisconnect()
            }
            else -> log("unexpected descriptor write status=$status in state $state")
        }
    }

    private fun onNotificationOnMain(g: BluetoothGatt, c: BluetoothGattCharacteristic, bytes: ByteArray, t: Long) {
        if (g !== gatt) return
        if (c.uuid != NOTIFY_CHARACTERISTIC_UUID) {
            log("notification from unexpected characteristic ${c.uuid} ignored, len=${bytes.size}")
            return
        }
        when (state) {
            State.CONNECTED -> listener.onNotification(bytes, t)
            State.CONNECTING -> notificationsBeforeSetupComplete++
            else -> Unit // disconnecting: data after the user's stop is not evaluated
        }
    }

    private fun finishDisconnect() {
        handler.removeCallbacks(disconnectTimeout)
        closeNow("disconnect finished")
    }

    private fun writeCccd(g: BluetoothGatt, c: BluetoothGattCharacteristic, value: ByteArray): Boolean {
        val descriptor = c.getDescriptor(CCCD_UUID)
        if (descriptor == null) {
            log("cccd descriptor $CCCD_UUID missing")
            return false
        }
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val result = g.writeDescriptor(descriptor, value)
            log("cccd write ${Wt901Parser.toHex(value)} started, result=$result")
            result == BluetoothStatusCodes.SUCCESS
        } else {
            @Suppress("DEPRECATION")
            descriptor.value = value
            @Suppress("DEPRECATION")
            val result = g.writeDescriptor(descriptor)
            log("cccd write ${Wt901Parser.toHex(value)} started, result=$result")
            result
        }
    }

    // ------------------------------------------------------------------ helpers

    /**
     * Setup failed (the GATT is already closed). [status] is the GATT status where there is one, else null.
     * Status 133 in the first attempt leads to one retry after a pause instead of an error (Story 48).
     */
    private fun fail(reasonDe: String, logReason: String, status: Int? = null) {
        log("setup failed: $logReason ${since()}")
        when (val decision = retry.onSetupFailed(status)) {
            ConnectRetry.Decision.Retry -> {
                log("retry reason=$status delay_s=${ConnectRetry.RETRY_DELAY_S}")
                state = State.RETRY_WAIT
                handler.postDelayed(retryRunnable, (ConnectRetry.RETRY_DELAY_S * 1000).toLong())
                listener.onSetupStep(SetupStep.RETRYING)
            }
            is ConnectRetry.Decision.Fail -> {
                if (decision.afterRetry) {
                    log("retry result=failed status=${status ?: "na"}")
                    listener.onSetupFailed(reasonDe + ConnectRetry.AFTER_RETRY_SUFFIX_DE, logReason)
                } else {
                    listener.onSetupFailed(reasonDe, logReason)
                }
            }
        }
    }

    private fun since() = "t=+${(SystemClock.elapsedRealtimeNanos() - tapNanos) / 1_000_000}ms"

    private fun log(message: String) {
        Log.i(LOG_TAG, "CONN $connectionId $message")
    }

    private fun stateName(newState: Int) = when (newState) {
        BluetoothProfile.STATE_CONNECTED -> "CONNECTED"
        BluetoothProfile.STATE_CONNECTING -> "CONNECTING"
        BluetoothProfile.STATE_DISCONNECTED -> "DISCONNECTED"
        BluetoothProfile.STATE_DISCONNECTING -> "DISCONNECTING"
        else -> "UNKNOWN($newState)"
    }

    companion object {
        const val SENSOR_ADDRESS = "E3:17:5F:C3:71:CA"
        val SERVICE_UUID: UUID = UUID.fromString("0000ffe5-0000-1000-8000-00805f9a34fb")
        val NOTIFY_CHARACTERISTIC_UUID: UUID = UUID.fromString("0000ffe4-0000-1000-8000-00805f9a34fb")
        val CCCD_UUID: UUID = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")

        const val SCAN_TIMEOUT_MS = 10_000L
        const val SETUP_TIMEOUT_MS = 10_000L
        const val DISCONNECT_CCCD_TIMEOUT_MS = 1_000L

        /** English name of a GATT/HCI status code for logs. */
        fun statusNameEn(status: Int): String = when (status) {
            0 -> "success"
            8 -> "connection timeout"
            19 -> "terminated by peer"
            22 -> "terminated by local host"
            34 -> "LMP response timeout"
            62 -> "failed to establish"
            133 -> "GATT_ERROR"
            147 -> "connection timeout during setup"
            else -> "unknown"
        }

        /** German text of a GATT/HCI status code for the screen, always with the number. */
        fun statusDe(status: Int): String = when (status) {
            0 -> "Status 0"
            8 -> "Status 8: Zeitüberschreitung der Verbindung"
            19 -> "Status 19: vom Sensor beendet"
            22 -> "Status 22: vom Handy beendet"
            34 -> "Status 34: Sensor antwortet nicht"
            62 -> "Status 62: Aufbau fehlgeschlagen"
            133 -> "Status 133: allgemeiner Bluetooth-Fehler"
            147 -> "Status 147: Zeitüberschreitung beim Aufbau"
            else -> "Status $status"
        }
    }
}
