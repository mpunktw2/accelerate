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
import at.wima.accelerate.sensor.AxisCalibration
import at.wima.accelerate.sensor.CalibrationCalculator
import at.wima.accelerate.sensor.CalibrationProcedure
import at.wima.accelerate.sensor.SampleStatistics
import at.wima.accelerate.sensor.Sample
import at.wima.accelerate.sensor.StatsSnapshot
import at.wima.accelerate.sensor.Wt901BleClient
import at.wima.accelerate.sensor.Wt901Parser
import at.wima.accelerate.sensor.formatStatsLine
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

enum class Phase { IDLE, CONNECTING, CONNECTED }

/**
 * Everything the screen shows. Values of the last connection stay visible after it ended.
 * [lastSample] is already transformed with the active calibration (raw when there is none).
 */
data class UiState(
    val phase: Phase = Phase.IDLE,
    val statusText: String = "Getrennt",
    val lastSample: Sample? = null,
    val stats: StatsSnapshot? = null,
    val disconnects: Int = 0,
    /** "Kalibrierung: keine" or "Kalibriert am … um … (Schwerkraft … g)". */
    val calibrationStatus: String = "Kalibrierung: keine",
    val calibrated: Boolean = false,
    val calibrationRunning: Boolean = false,
    /** Instruction of the running calibration step (with countdown). */
    val calibrationStep: String? = null,
    /** Result of the last calibration action (success, rejection, abort, cleared). */
    val calibrationMessage: String? = null,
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
    /** Last raw sample; shown transformed with the active calibration. */
    private var lastRawSample: Sample? = null

    private val store = CalibrationStore(app)
    private var calibration: AxisCalibration? = null

    /** Reason why the stored calibration was not usable (shown until a new calibration). */
    private var storedInvalidTextDe: String? = null
    private var procedure: CalibrationProcedure? = null
    private var rejectedLogged = 0
    private var lastStatsLogNanos = 0L

    private val tick = object : Runnable {
        override fun run() {
            if (ui.phase != Phase.CONNECTED) return
            val now = SystemClock.elapsedRealtimeNanos()
            val s = stats ?: return
            val snapshot = s.snapshot(now)
            procedure?.let { handleStep(it, it.onTime(now)) }
            ui = ui.copy(lastSample = displayedSample(), stats = snapshot)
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
        loadCalibration()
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
        lastRawSample = null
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
        lastRawSample = null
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
            lastRawSample = sample
            procedure?.let { handleStep(it, it.onSample(sample)) }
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

    // ------------------------------------------------------------------ calibration

    fun startCalibration() {
        if (ui.phase != Phase.CONNECTED || procedure != null) {
            Log.i(LOG_TAG, "CALIB start ignored, phase=${ui.phase} running=${procedure != null}")
            return
        }
        val p = CalibrationProcedure(SystemClock.elapsedRealtimeNanos())
        procedure = p
        Log.i(LOG_TAG, "CALIB start conn=$connectionId previous=${if (calibration != null) "calibrated" else "none"}")
        ui = ui.copy(calibrationRunning = true, calibrationMessage = null)
        handleStep(p, p.step())
    }

    fun cancelCalibration() {
        abortCalibration("user")
    }

    fun clearCalibration() {
        if (procedure != null || calibration == null) {
            Log.i(LOG_TAG, "CALIB clear ignored, running=${procedure != null} calibrated=${calibration != null}")
            return
        }
        val removed = store.clear()
        calibration = null
        Log.i(LOG_TAG, "CALIB cleared stored_removed=$removed")
        val message = if (removed) {
            "Kalibrierung gelöscht – Rohwerte"
        } else {
            "Kalibrierung gelöscht, aber der gespeicherte Eintrag ließ sich nicht entfernen (kommt nach Neustart wieder)"
        }
        ui = ui.copy(calibrationMessage = message)
        refreshCalibrationUi()
    }

    /** Ends a running calibration without result; the previous calibration stays. */
    private fun abortCalibration(reason: String) {
        if (procedure == null) return
        procedure = null
        Log.i(LOG_TAG, "CALIB abort reason=$reason, previous calibration kept")
        val why = when (reason) {
            "connection" -> " (Verbindung beendet)"
            "background" -> " (App im Hintergrund)"
            else -> ""
        }
        ui = ui.copy(
            calibrationRunning = false,
            calibrationStep = null,
            calibrationMessage = "Kalibrierung abgebrochen$why${keptSuffix()}",
        )
    }

    private fun handleStep(p: CalibrationProcedure, step: CalibrationProcedure.Step) {
        for (line in p.drainLog()) Log.i(LOG_TAG, line)
        val text = when (step) {
            is CalibrationProcedure.Step.Prepare -> String.format(
                DE, "Sensor so anbringen, wie er verwendet wird. Gleich %.0f Sekunden still halten … %d",
                CalibrationCalculator.STILL_DURATION_S, step.secondsLeft,
            )
            is CalibrationProcedure.Step.Still -> "Still halten … ${step.secondsLeft}"
            is CalibrationProcedure.Step.Move ->
                "Jetzt zügig in Bewegungsrichtung anschieben (noch ${step.secondsLeft} s)"
            is CalibrationProcedure.Step.Finished -> {
                finishCalibration(step.outcome)
                return
            }
        }
        if (text != ui.calibrationStep) ui = ui.copy(calibrationStep = text)
    }

    private fun finishCalibration(outcome: CalibrationProcedure.Outcome) {
        procedure = null
        val message = when (outcome) {
            is CalibrationProcedure.Outcome.Rejected -> {
                Log.i(LOG_TAG, "CALIB result reject reason=${outcome.rejection.key}")
                "Kalibrierung nicht übernommen: ${outcome.rejection.textDe}${keptSuffix()}"
            }
            is CalibrationProcedure.Outcome.Success -> {
                val c = outcome.calibration(System.currentTimeMillis())
                val invalid = c.validate()
                if (invalid != null) {
                    Log.i(LOG_TAG, "CALIB result reject reason=internal_${invalid.key} ${c.format()}")
                    "Kalibrierung nicht übernommen: interner Fehler (${invalid.textDe})${keptSuffix()}"
                } else {
                    calibration = c
                    storedInvalidTextDe = null
                    Log.i(LOG_TAG, "CALIB result ok ${c.format()}")
                    val saved = store.save(c)
                    Log.i(LOG_TAG, "CALIB saved ok=$saved")
                    String.format(DE, "Kalibriert – Schwerkraft %.2f g, Bewegungsrichtung erkannt", c.gravityG) +
                        if (saved) "" else " (Speichern fehlgeschlagen – gilt nur bis zum Schließen der App)"
                }
            }
        }
        ui = ui.copy(calibrationRunning = false, calibrationStep = null, calibrationMessage = message)
        refreshCalibrationUi()
    }

    private fun keptSuffix() =
        if (calibration != null) " – vorige Kalibrierung bleibt" else " – weiterhin keine Kalibrierung"

    private fun loadCalibration() {
        when (val r = store.load()) {
            is CalibrationStore.LoadResult.None -> Log.i(LOG_TAG, "CALIB load none")
            is CalibrationStore.LoadResult.Loaded -> {
                calibration = r.calibration
                Log.i(LOG_TAG, "CALIB load ok ${r.calibration.format()}")
            }
            is CalibrationStore.LoadResult.Invalid -> {
                storedInvalidTextDe = r.invalid.textDe
                Log.i(LOG_TAG, "CALIB load invalid reason=${r.invalid.key} stored=${r.stored}")
            }
        }
        refreshCalibrationUi()
    }

    private fun refreshCalibrationUi() {
        val c = calibration
        val status = if (c != null) {
            val time = Instant.ofEpochMilli(c.calibratedAtMillis).atZone(ZoneId.systemDefault())
            String.format(
                DE, "Kalibriert am %s um %s (Schwerkraft %.2f g)",
                DAY_FORMAT.format(time), TIME_FORMAT.format(time), c.gravityG,
            )
        } else {
            "Kalibrierung: keine" + (storedInvalidTextDe?.let { " (gespeicherte Kalibrierung unlesbar: $it)" } ?: "")
        }
        ui = ui.copy(
            calibrationStatus = status,
            calibrated = c != null,
            lastSample = displayedSample() ?: ui.lastSample,
        )
    }

    /** Last raw sample transformed with the active calibration; raw without calibration. */
    private fun displayedSample(): Sample? {
        val raw = lastRawSample ?: return null
        return calibration?.apply(raw) ?: raw
    }

    // ------------------------------------------------------------------ helpers

    /** Writes the summary line and freezes the last values on screen. */
    private fun endConnection(end: String, status: Int?, statusText: String) {
        handler.removeCallbacks(tick)
        abortCalibration(if (end == "background") "background" else "connection")
        val s = stats
        if (s != null) {
            val snapshot = s.snapshot(SystemClock.elapsedRealtimeNanos())
            val extras = mutableListOf(
                "end" to end,
                "status" to (status?.toString() ?: "na"),
                "max_no_sample_ms" to (snapshot.maxNoSampleNanos / 1_000_000).toString(),
            )
            Log.i(LOG_TAG, formatStatsLine("summary", connectionId, snapshot, disconnects, extras))
            ui = ui.copy(stats = snapshot, lastSample = displayedSample())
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
        abortCalibration("viewmodel_cleared")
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
        private val DE = Locale.GERMANY
        private val DAY_FORMAT = DateTimeFormatter.ofPattern("dd.MM.", DE)
        private val TIME_FORMAT = DateTimeFormatter.ofPattern("HH:mm", DE)
        const val DISPLAY_INTERVAL_MS = 100L
        const val STATS_LOG_INTERVAL_NANOS = 10_000_000_000L
        const val MAX_REJECTED_LOGGED = 20
    }
}
