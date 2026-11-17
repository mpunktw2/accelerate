package at.wima.accelerate

import android.app.Application
import android.bluetooth.BluetoothAdapter
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import at.wima.accelerate.MainActivity.Companion.LOG_TAG
import at.wima.accelerate.sensor.SampleStatistics
import at.wima.accelerate.sensor.Sample
import at.wima.accelerate.sensor.StatsSnapshot
import at.wima.accelerate.sensor.Wt901BleClient
import at.wima.accelerate.sensor.Wt901Parser
import at.wima.accelerate.sensor.formatStatsLine

enum class Phase { IDLE, CONNECTING, CONNECTED }

/** Everything the screen shows. Values of the last connection stay visible after it ended. */
data class UiState(
    val phase: Phase = Phase.IDLE,
    val statusText: String = "Getrennt",
    val lastSample: Sample? = null,
    val stats: StatsSnapshot? = null,
    val disconnects: Int = 0,
)

/**
 * Owns the sensor connection. Lives across rotation (ViewModel); the activity ends the connection when the
 * app goes to the background. Everything runs on the main thread.
 */
class SensorViewModel(app: Application) : AndroidViewModel(app), Wt901BleClient.Listener {

    var ui by mutableStateOf(UiState())
        private set

    private val handler = Handler(Looper.getMainLooper())
    private val client = Wt901BleClient(app, handler, this)

    private var connectionId = 0
    private var disconnects = 0
    private var tapNanos = 0L
    private var stats: SampleStatistics? = null
    private var lastSample: Sample? = null
    private var rejectedLogged = 0
    private var lastStatsLogNanos = 0L

    private val tick = object : Runnable {
        override fun run() {
            if (ui.phase != Phase.CONNECTED) return
            val now = SystemClock.elapsedRealtimeNanos()
            val s = stats ?: return
            val snapshot = s.snapshot(now)
            ui = ui.copy(lastSample = lastSample, stats = snapshot)
            if (now - lastStatsLogNanos >= STATS_LOG_INTERVAL_NANOS) {
                lastStatsLogNanos = now
                Log.i(LOG_TAG, formatStatsLine("periodic", connectionId, snapshot, disconnects))
            }
            handler.postDelayed(this, DISPLAY_INTERVAL_MS)
        }
    }

    private val bluetoothStateReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            val btState = intent.getIntExtra(BluetoothAdapter.EXTRA_STATE, BluetoothAdapter.ERROR)
            Log.i(LOG_TAG, "BT state ${bluetoothStateName(btState)}")
            if (btState != BluetoothAdapter.STATE_TURNING_OFF && btState != BluetoothAdapter.STATE_OFF) return
            when (ui.phase) {
                Phase.IDLE -> Unit
                Phase.CONNECTING -> {
                    client.closeNow("bluetooth off")
                    setStatus(Phase.IDLE, "Fehler (Bluetooth wurde ausgeschaltet)")
                }
                Phase.CONNECTED -> {
                    client.closeNow("bluetooth off")
                    disconnects++
                    endConnection("bt_off", null, "Verbindung verloren (Bluetooth ausgeschaltet)")
                }
            }
        }
    }

    init {
        val filter = IntentFilter(BluetoothAdapter.ACTION_STATE_CHANGED)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            app.registerReceiver(bluetoothStateReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            app.registerReceiver(bluetoothStateReceiver, filter)
        }
    }

    // ------------------------------------------------------------------ actions from the activity

    /** Permissions are granted and Bluetooth is on: start scan and connection. */
    fun connect() {
        if (ui.phase != Phase.IDLE) {
            Log.i(LOG_TAG, "connect ignored, phase=${ui.phase}")
            return
        }
        connectionId++
        tapNanos = SystemClock.elapsedRealtimeNanos()
        Log.i(LOG_TAG, "CONN $connectionId connect tapped")
        ui = ui.copy(lastSample = null, stats = null)
        setStatus(Phase.CONNECTING, "Verbinde … (suche Sensor)")
        client.connect(connectionId, tapNanos)
    }

    fun disconnectByUser() {
        stopConnection("user", "Getrennt")
    }

    fun onAppBackground() {
        if (ui.phase == Phase.IDLE) return
        Log.i(LOG_TAG, "app went to background, ending connection")
        stopConnection("background", "Getrennt (App im Hintergrund)")
    }

    /** A precondition for connecting is missing (permission, Bluetooth, location); shown as error. */
    fun showError(reasonDe: String) {
        setStatus(Phase.IDLE, "Fehler ($reasonDe)")
    }

    fun showInfo(text: String) {
        setStatus(Phase.IDLE, text)
    }

    private fun stopConnection(end: String, statusText: String) {
        when (ui.phase) {
            Phase.IDLE -> return
            Phase.CONNECTING -> {
                client.disconnect(end)
                setStatus(Phase.IDLE, statusText)
            }
            Phase.CONNECTED -> {
                client.disconnect(end)
                endConnection(end, null, statusText)
            }
        }
    }

    // ------------------------------------------------------------------ client callbacks

    override fun onSetupStep(step: Wt901BleClient.SetupStep) {
        val text = when (step) {
            Wt901BleClient.SetupStep.SCANNING -> "Verbinde … (suche Sensor)"
            Wt901BleClient.SetupStep.CONNECTING -> "Verbinde … (baue Verbindung auf)"
        }
        setStatus(Phase.CONNECTING, text)
    }

    override fun onConnected() {
        val now = SystemClock.elapsedRealtimeNanos()
        stats = SampleStatistics(now)
        lastSample = null
        rejectedLogged = 0
        lastStatsLogNanos = now
        val snapshot = stats!!.snapshot(now)
        ui = ui.copy(phase = Phase.CONNECTED, statusText = "Verbunden", lastSample = null, stats = snapshot)
        Log.i(
            LOG_TAG,
            formatStatsLine(
                "connected", connectionId, snapshot, disconnects,
                listOf("setup_ms" to ((now - tapNanos) / 1_000_000).toString()),
            ),
        )
        handler.removeCallbacks(tick)
        handler.postDelayed(tick, DISPLAY_INTERVAL_MS)
    }

    override fun onNotification(bytes: ByteArray, timestampNanos: Long) {
        val s = stats ?: return
        s.onNotification(bytes.size)
        val result = Wt901Parser.parse(bytes, timestampNanos)
        for (sample in result.samples) {
            s.onSample(sample.timestampNanos)
            lastSample = sample
        }
        for (block in result.rejected) {
            s.onRejected(block.reason)
            rejectedLogged++
            if (rejectedLogged <= MAX_REJECTED_LOGGED) {
                Log.i(
                    LOG_TAG,
                    "REJECT conn=$connectionId n=$rejectedLogged reason=${block.reason.key} " +
                        "notif_len=${bytes.size} block_len=${block.bytes.size} hex=${Wt901Parser.toHex(block.bytes)}",
                )
                if (rejectedLogged == MAX_REJECTED_LOGGED) {
                    Log.i(LOG_TAG, "REJECT conn=$connectionId further rejected blocks are only counted")
                }
            }
        }
    }

    override fun onSetupFailed(reasonDe: String, logReason: String) {
        setStatus(Phase.IDLE, "Fehler ($reasonDe)")
    }

    override fun onConnectionLost(status: Int) {
        disconnects++
        // Status 0 on a lost connection: Android reports "success" although the sensor vanished
        val text = if (status == 0) {
            "Verbindung verloren (Sensor nicht mehr erreichbar – außer Reichweite oder abgeschirmt, Status 0)"
        } else {
            "Verbindung verloren (${Wt901BleClient.statusDe(status)})"
        }
        endConnection("lost", status, text)
    }

    // ------------------------------------------------------------------ helpers

    /** Writes the summary line and freezes the last values on screen. */
    private fun endConnection(end: String, status: Int?, statusText: String) {
        handler.removeCallbacks(tick)
        val s = stats
        if (s != null) {
            val snapshot = s.snapshot(SystemClock.elapsedRealtimeNanos())
            val extras = mutableListOf(
                "end" to end,
                "status" to (status?.toString() ?: "na"),
                "max_no_sample_ms" to (snapshot.maxNoSampleNanos / 1_000_000).toString(),
            )
            Log.i(LOG_TAG, formatStatsLine("summary", connectionId, snapshot, disconnects, extras))
            ui = ui.copy(stats = snapshot, lastSample = lastSample)
        }
        stats = null
        setStatus(Phase.IDLE, statusText)
    }

    private fun setStatus(phase: Phase, text: String) {
        if (phase == ui.phase && text == ui.statusText && disconnects == ui.disconnects) return
        Log.i(LOG_TAG, "status: $text")
        ui = ui.copy(phase = phase, statusText = text, disconnects = disconnects)
    }

    override fun onCleared() {
        handler.removeCallbacks(tick)
        client.closeNow("viewmodel cleared")
        getApplication<Application>().unregisterReceiver(bluetoothStateReceiver)
        super.onCleared()
    }

    private fun bluetoothStateName(state: Int) = when (state) {
        BluetoothAdapter.STATE_ON -> "ON"
        BluetoothAdapter.STATE_OFF -> "OFF"
        BluetoothAdapter.STATE_TURNING_ON -> "TURNING_ON"
        BluetoothAdapter.STATE_TURNING_OFF -> "TURNING_OFF"
        else -> "UNKNOWN($state)"
    }

    companion object {
        const val DISPLAY_INTERVAL_MS = 100L
        const val STATS_LOG_INTERVAL_NANOS = 10_000_000_000L
        const val MAX_REJECTED_LOGGED = 20
    }
}
