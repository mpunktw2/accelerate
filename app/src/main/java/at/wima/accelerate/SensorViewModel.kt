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
import at.wima.accelerate.chart.ChartCursor
import at.wima.accelerate.chart.DrawTiming
import at.wima.accelerate.chart.TimeViewport
import at.wima.accelerate.chart.YAxis
import at.wima.accelerate.chart.YRange
import at.wima.accelerate.measurement.Curve
import at.wima.accelerate.measurement.CurveVisibility
import at.wima.accelerate.measurement.CsvExport
import at.wima.accelerate.measurement.ExportInfo
import at.wima.accelerate.measurement.JumpDetector
import at.wima.accelerate.measurement.LastMeasurementStore
import at.wima.accelerate.measurement.Power
import at.wima.accelerate.measurement.Recording
import at.wima.accelerate.measurement.VelocityTracker
import at.wima.accelerate.measurement.View
import at.wima.accelerate.measurement.Weight
import at.wima.accelerate.measurement.WeightEntry
import at.wima.accelerate.measurement.curves
import at.wima.accelerate.sensor.RateResult
import at.wima.accelerate.sensor.RateSetup
import at.wima.accelerate.sensor.SampleRate
import at.wima.accelerate.sensor.SensorSettings
import at.wima.accelerate.sensor.AxisCalibration
import at.wima.accelerate.sensor.CalibrationCalculator
import at.wima.accelerate.sensor.CalibrationProcedure
import at.wima.accelerate.sensor.Rejection
import at.wima.accelerate.sensor.SampleStatistics
import at.wima.accelerate.sensor.SensorReading
import at.wima.accelerate.sensor.StatsSnapshot
import at.wima.accelerate.sensor.Wt901BleClient
import at.wima.accelerate.sensor.Wt901Parser
import at.wima.accelerate.sensor.formatStatsLine
import java.time.Instant
import java.time.ZoneId
import java.io.BufferedWriter
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStreamWriter
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

enum class Phase { IDLE, CONNECTING, CONNECTED }

/** Everything the screen shows. Values of the last connection stay visible after it ended. */
data class UiState(
    val phase: Phase = Phase.IDLE,
    /** Connection status: kind, title and detail (Story 58). */
    val status: ConnectionStatus = ConnectionStatus.disconnected(),
    val stats: StatsSnapshot? = null,
    val disconnects: Int = 0,
    /** "Kalibrierung: keine" or "Kalibriert am … um … (Schwerkraft … g)". */
    val calibrationStatus: String = "Kalibrierung: keine",
    val calibrationRunning: Boolean = false,
    /** Instruction of the running calibration step (with countdown). */
    val calibrationStep: String? = null,
    /** One message line above the chart (measurement and calibration results); newest replaces older. */
    val message: UiMessage? = null,
    val measuring: Boolean = false,
    /** "Start" was tapped without connection: the measurement starts as soon as connected. */
    val startPending: Boolean = false,
    /** Changes whenever the recording or the chart view changes (redraw). */
    val chartVersion: Int = 0,
    val visible: Set<Curve> = DisplayStore.FIRST_START,
    val viewport: TimeViewport = TimeViewport.live(null),
    val yRange: YRange = YAxis.DEFAULT,
    /** Selected view (Story 49). */
    val view: View = View.FIRST_START,
    /** Last raw reading (all nine values, not calibrated); shown in the view "Rohwerte". */
    val lastReading: SensorReading? = null,
    /** Selected sample rate (Story 47); applies to all views. */
    val rate: SampleRate = SampleRate.FIRST_START,
    /** What the sensor confirmed for [rate]. */
    val rateState: RateState = RateState.NotConnected,
    /** A change of rate and bandwidth is being written while connected (Story 47, Story 53). */
    val rateChangeRunning: Boolean = false,
    /** Bandwidth register 0x1F as read back last; null when not read (yet). Shown in "Rohwerte" (Story 53). */
    val bandwidthRead: Int? = null,
    /** Reaktivsprung: jumps of the current or last measurement, in order (Story 53, part B). */
    val jumps: List<JumpDetector.Jump> = emptyList(),
    /** Story 63: value line at this time in s (snapped to a sample, i / rate); null = no line. Not saved. */
    val cursorS: Double? = null,
    /** Story 50: a stopped measurement with a rate (>= 2 samples) can be shared. */
    val shareAvailable: Boolean = false,
    /** The CSV file is being written in the background. */
    val shareRunning: Boolean = false,
    /** Story 72: weight of the barbell (Hanteltraining), kept across restarts. */
    val weight: Weight = Weight.FIRST_START,
    /** Story 72: the number pad is open with this text; null = closed. Never open while measuring. */
    val weightEntry: WeightEntry? = null,
    /** File ready: the activity opens the share dialog and reports back ([SensorViewModel.onShareOpened]). */
    val shareRequest: ShareRequest? = null,
)

/** A written CSV file to share; [subject] goes into the share intent. */
data class ShareRequest(val file: File, val subject: String)

/** State of the selected rate in the sensor (Story 47, R6). */
sealed class RateState {
    object NotConnected : RateState()
    object Pending : RateState()
    object Confirmed : RateState()

    /** The sensor reports another register value than written. */
    data class NotTaken(val sensorRegister: Int) : RateState()

    /** Not confirmed (no reply, write failed, no write access). */
    object NotConfirmed : RateState()
}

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
    /** Last raw reading with angular velocity and angles (view "Rohwerte"). */
    private var lastRawReading: SensorReading? = null

    private val store = CalibrationStore(app)
    private var calibration: AxisCalibration? = null

    /** Reason why the stored calibration was not usable (shown until a new calibration). */
    private var storedInvalidTextDe: String? = null
    private var procedure: CalibrationProcedure? = null
    private var rejectedLogged = 0
    private var lastStatsLogNanos = 0L

    private val displayStore = DisplayStore(app)
    private val connectionStore = ConnectionStore(app)
    private val viewStore = ViewStore(app)
    private val rateStore = RateStore(app)
    private val weightStore = WeightStore(app)

    /** "Trennen" was tapped: no automatic connect until "Verbinden" or "Start" (kept across restarts). */
    var manualDisconnect: Boolean = connectionStore.loadManualDisconnect()
        private set

    /** Samples of the current or last measurement (calibrated as shown); null before the first start. */
    var recording: Recording? = null
        private set

    /** Jump detection of the running Reaktivsprung measurement (Story 53); null in other views. */
    private var jumpDetector: JumpDetector? = null

    /** Velocity of the running Hanteltraining measurement (Story 51); null in other views. */
    private var velocity: VelocityTracker? = null

    /** Head values of [recording] for the CSV export, fixed at start (end text at stop), Story 50. */
    private var exportInfo: ExportInfo? = null

    /** Bandwidth register 0x1F as read back last (on connect or after a change); null when not read. */
    private var bandwidthRegister: Int? = null

    /** Settings last written in this connection (Story 53); null when not connected. */
    private var appliedSettings: SensorSettings? = null

    /** Writes the CSV file off the main thread (Story 50). */
    private val shareExecutor: ExecutorService = Executors.newSingleThreadExecutor()

    /** The last stopped measurement in filesDir (Story 62). */
    private val lastStore = LastMeasurementStore(app.filesDir)

    /** Saving and deleting [lastStore] off the main thread, in the order requested (save before a later delete). */
    private val lastExecutor: ExecutorService = Executors.newSingleThreadExecutor()
    private val yAxis = YAxis()
    private var startPending = false

    private val tick = object : Runnable {
        override fun run() {
            if (ui.phase != Phase.CONNECTED) return
            val now = SystemClock.elapsedRealtimeNanos()
            val s = stats ?: return
            val snapshot = s.snapshot(now)
            procedure?.let { handleStep(it, it.onTime(now)) }
            ui = ui.copy(lastReading = lastRawReading, stats = snapshot)
            if (ui.measuring) updateLiveChart()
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
                    setStatus(Phase.IDLE, ConnectionStatus.bluetoothSwitchedOff())
                    cancelStartPending("Bluetooth wurde ausgeschaltet")
                }
                Phase.CONNECTED -> {
                    client.closeNow("bluetooth off")
                    disconnects++
                    endConnection("bt_off", null, ConnectionStatus.lostBluetoothOff())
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
        loadDisplay()
        loadView()
        // Story 72 (F9): the empty axis fits the shown curves (P: −500 … 2000 W); a restored measurement overrides it
        yAxis.reset(shownCurves(ui.visible))
        ui = ui.copy(yRange = yAxis.range)
        logDefaultY()
        loadRate()
        // Story 62: after view and display, which decide whether and how the measurement is shown
        loadLastMeasurement()
        // Story 72: last, so a message about an unusable stored weight is the one shown
        loadWeight()
    }

    // ------------------------------------------------------------------ actions from the activity

    /** Permissions are granted and Bluetooth is on: start scan and connection. [auto] = app became visible. */
    fun connect(auto: Boolean = false) {
        if (ui.phase != Phase.IDLE) {
            Log.i(LOG_TAG, "connect ignored, phase=${ui.phase}")
            return
        }
        connectionId++
        tapNanos = SystemClock.elapsedRealtimeNanos()
        Log.i(LOG_TAG, "CONN $connectionId connect ${if (auto) "auto" else "tapped"}")
        lastRawReading = null
        ui = ui.copy(lastReading = null, stats = null)
        setStatus(Phase.CONNECTING, ConnectionStatus.scanning())
        ui = ui.copy(rateState = RateState.Pending)
        val settings = wantedSettings()
        appliedSettings = settings
        Log.i(LOG_TAG, "SENSOR connect view=${ui.view.key} settings=$settings")
        client.connect(connectionId, tapNanos, settings)
    }

    fun disconnectByUser() {
        manualDisconnect = true
        val ok = connectionStore.saveManualDisconnect(true)
        Log.i(LOG_TAG, "CONN manual disconnect stored ok=$ok")
        stopConnection("user", ConnectionStatus.manualDisconnect())
    }

    /** "Verbinden" or "Start" tapped: automatic connect is allowed again. [by] = connect|start. */
    fun clearManualDisconnect(by: String) {
        if (!manualDisconnect) return
        manualDisconnect = false
        val ok = connectionStore.saveManualDisconnect(false)
        Log.i(LOG_TAG, "CONN manual disconnect cleared by=$by ok=$ok")
    }

    /** Automatic connect skipped because of a manual disconnect; shows the hint. */
    fun showManualDisconnect() {
        setStatus(Phase.IDLE, ConnectionStatus.manualDisconnect())
    }

    fun onAppBackground() {
        if (ui.phase == Phase.IDLE) return
        Log.i(LOG_TAG, "app went to background, ending connection")
        stopConnection("background", ConnectionStatus.background())
    }

    /** A precondition for connecting is missing (permission, Bluetooth, location); shown as error. */
    fun showError(status: ConnectionStatus) {
        setStatus(Phase.IDLE, status)
        cancelStartPending(status.fullText)
    }

    fun showInfo(status: ConnectionStatus) {
        setStatus(Phase.IDLE, status)
    }

    private fun stopConnection(end: String, status: ConnectionStatus) {
        when (ui.phase) {
            Phase.IDLE -> return
            Phase.CONNECTING -> {
                client.disconnect(end)
                setStatus(Phase.IDLE, status)
                cancelStartPending(if (end == "background") "App im Hintergrund" else "getrennt")
            }
            Phase.CONNECTED -> {
                client.disconnect(end)
                endConnection(end, null, status)
            }
        }
    }

    // ------------------------------------------------------------------ client callbacks

    override fun onSetupStep(step: Wt901BleClient.SetupStep) {
        val status = when (step) {
            Wt901BleClient.SetupStep.SCANNING -> ConnectionStatus.scanning()
            Wt901BleClient.SetupStep.CONNECTING -> ConnectionStatus.connecting()
            Wt901BleClient.SetupStep.RETRYING -> ConnectionStatus.retrying()
            Wt901BleClient.SetupStep.CONFIGURING -> ConnectionStatus.configuring()
        }
        setStatus(Phase.CONNECTING, status)
    }

    override fun onConnected(rate: RateResult, bandwidthRegister: Int?) {
        this.bandwidthRegister = bandwidthRegister
        ui = ui.copy(bandwidthRead = bandwidthRegister)
        applyRateResult(rate)
        appliedSettings?.let { checkBandwidth(it.bandwidth, bandwidthRegister) }
        val now = SystemClock.elapsedRealtimeNanos()
        stats = SampleStatistics(now)
        lastRawReading = null
        rejectedLogged = 0
        lastStatsLogNanos = now
        val snapshot = stats!!.snapshot(now)
        ui = ui.copy(
            phase = Phase.CONNECTED,
            status = ConnectionStatus.connected(),
            lastReading = null,
            stats = snapshot,
        )
        Log.i(
            LOG_TAG,
            formatStatsLine(
                "connected", connectionId, snapshot, disconnects,
                listOf("setup_ms" to ((now - tapNanos) / 1_000_000).toString()),
            ),
        )
        handler.removeCallbacks(tick)
        handler.postDelayed(tick, DISPLAY_INTERVAL_MS)
        // Story 53: the view may have changed while connecting
        applySensorSettings("after_connect")
        if (startPending) {
            startPending = false
            ui = ui.copy(startPending = false)
            startMeasurement()
        }
    }

    override fun onNotification(bytes: ByteArray, timestampNanos: Long) {
        val s = stats ?: return
        s.onNotification(bytes.size)
        val result = Wt901Parser.parse(bytes, timestampNanos)
        for (reading in result.readings) {
            val sample = reading.sample
            s.onSample(sample.timestampNanos)
            lastRawReading = reading
            if (ui.measuring) recordSample(reading)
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

    override fun onSetupFailed(status: ConnectionStatus, logReason: String) {
        setStatus(Phase.IDLE, status)
        cancelStartPending(status.fullText)
    }

    override fun onConnectionLost(status: Int) {
        disconnects++
        // Status 0 on a lost connection: Android reports "success" although the sensor vanished
        val lost = if (status == 0) {
            ConnectionStatus.lostUnreachable()
        } else {
            ConnectionStatus.lostStatus(Wt901BleClient.statusDe(status))
        }
        endConnection("lost", status, lost)
    }

    // ------------------------------------------------------------------ calibration

    fun startCalibration() {
        if (ui.view != View.DEFAULT) {
            Log.i(LOG_TAG, "CALIB start ignored, view=${ui.view.key} (calibration only in default)")
            return
        }
        if (ui.phase != Phase.CONNECTED || procedure != null || ui.measuring || startPending) {
            Log.i(
                LOG_TAG,
                "CALIB start ignored, phase=${ui.phase} running=${procedure != null} measuring=${ui.measuring}",
            )
            return
        }
        val p = CalibrationProcedure(SystemClock.elapsedRealtimeNanos())
        procedure = p
        Log.i(LOG_TAG, "CALIB start conn=$connectionId previous=${if (calibration != null) "calibrated" else "none"}")
        ui = ui.copy(calibrationRunning = true, message = null)
        handleStep(p, p.step())
    }

    fun cancelCalibration() {
        abortCalibration("user")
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
            message = UiMessage.info("Kalibrierung abgebrochen$why${keptSuffix()}"),
        )
        logMessage(ui.message)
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
                "Jetzt zügig mindestens 30 cm in Bewegungsrichtung schieben – flach, nicht anstoßen (noch ${step.secondsLeft} s)"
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
                UiMessage.error("${outcome.rejection.messageDe}${keptSuffix()}")
            }
            is CalibrationProcedure.Outcome.Success -> {
                val c = outcome.calibration(System.currentTimeMillis())
                val invalid = c.validate()
                if (invalid != null) {
                    Log.i(LOG_TAG, "CALIB result reject reason=internal_${invalid.key} ${c.format()}")
                    UiMessage.error("${Rejection.PREFIX_NOT_OK}interner Fehler (${invalid.textDe})${keptSuffix()}")
                } else {
                    calibration = c
                    storedInvalidTextDe = null
                    Log.i(LOG_TAG, "CALIB result ok ${c.format()}")
                    val saved = store.save(c)
                    Log.i(LOG_TAG, "CALIB saved ok=$saved")
                    val text = String.format(DE, "Kalibriert – Schwerkraft %.2f g, Bewegungsrichtung erkannt", c.gravityG)
                    if (saved) {
                        UiMessage.info(text)
                    } else {
                        UiMessage.error("$text (Speichern fehlgeschlagen – gilt nur bis zum Schließen der App)")
                    }
                }
            }
        }
        ui = ui.copy(calibrationRunning = false, calibrationStep = null, message = message)
        logMessage(message)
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
        // Story 58: shown in one line (cut with "…"); the full text goes to the log
        if (status != ui.calibrationStatus) Log.i(LOG_TAG, "calibration status: $status")
        ui = ui.copy(calibrationStatus = status)
    }

    // ------------------------------------------------------------------ measurement

    /** "Start" without connection: remember to start as soon as connected. */
    fun requestStartAfterConnect() {
        if (ui.measuring || procedure != null) {
            Log.i(LOG_TAG, "MEAS start ignored, measuring=${ui.measuring} calibrating=${procedure != null}")
            return
        }
        startPending = true
        Log.i(LOG_TAG, "MEAS start pending_connect phase=${ui.phase}")
        ui = ui.copy(startPending = true, message = null)
    }

    private fun cancelStartPending(reasonDe: String) {
        if (!startPending) return
        startPending = false
        Log.i(LOG_TAG, "MEAS start cancelled, not connected: $reasonDe")
        ui = ui.copy(startPending = false, message = UiMessage.error("Messung nicht gestartet: $reasonDe"))
        logMessage(ui.message)
    }

    fun startMeasurement() {
        if (ui.view.curves.isEmpty()) {
            Log.i(LOG_TAG, "MEAS start ignored, view=${ui.view.key} has no curves")
            return
        }
        if (ui.phase != Phase.CONNECTED || ui.measuring || procedure != null) {
            Log.i(
                LOG_TAG,
                "MEAS start ignored, phase=${ui.phase} measuring=${ui.measuring} calibrating=${procedure != null}",
            )
            return
        }
        // Story 53, A1: rate and bandwidth must be those of this view before recording
        if (ui.rateChangeRunning) {
            Log.i(LOG_TAG, "MEAS start ignored, sensor settings change running")
            return
        }
        // Story 72: the number pad never stays open during a measurement
        closeWeightEntry("start")
        recording = Recording(ui.view.curves)
        val info = newExportInfo()
        exportInfo = info
        // Story 51: dt = 1 / selected rate (deviation 1); the rate state shows whether the sensor confirmed it
        velocity = if (ui.view == View.BARBELL) VelocityTracker(effectiveRate().hz) else null
        // Story 53, part B: live with the selected rate (1/200 s), after the stop with the measured rate
        jumpDetector = if (ui.view == View.JUMP) JumpDetector(effectiveRate().hz.toDouble()) else null
        if (jumpDetector != null) Log.i(LOG_TAG, "JUMP start rate=${effectiveRate().hz}")
        if (velocity != null) Log.i(LOG_TAG, "VEL start rate=${ui.rate.hz} state=\"${info.rateText}\"")
        info.weight?.let { Log.i(LOG_TAG, "WEIGHT measurement weight_kg=${it.logText()}") }
        yAxis.reset(shownCurves(ui.visible))
        val calibrated = when {
            ui.view != View.DEFAULT -> "not_used"
            calibration != null -> "yes"
            else -> "no"
        }
        Log.i(LOG_TAG, "MEAS start conn=$connectionId view=${ui.view.key} calibrated=$calibrated")
        // Story 62, rule 3: the previous measurement disappears from the screen, so also from the file
        deleteLastMeasurement("start")
        DrawTiming.reset()
        clearCursor("start")
        ui = ui.copy(
            measuring = true,
            jumps = emptyList(),
            shareAvailable = false,
            message = null,
            viewport = TimeViewport.live(null),
            yRange = yAxis.range,
            chartVersion = ui.chartVersion + 1,
        )
    }

    /** Ends a running measurement; [reason] = user, disconnect, lost, bt_off, background. The curve stays. */
    fun stopMeasurement(reason: String) {
        if (!ui.measuring) return
        val rec = recording
        val n = rec?.size ?: 0
        val rate = rec?.rateHz()
        val duration = rec?.durationS()
        val maxDiff = rec?.maxIndexVsArrivalMs()
        Log.i(
            LOG_TAG,
            "MEAS stop reason=$reason n=$n dur_s=${fmt(duration, "%.2f")} rate_hz=${fmt(rate, "%.3f")} " +
                "max_index_vs_arrival_ms=${fmt(maxDiff, "%.1f")}",
        )
        Log.i(LOG_TAG, "DRAW ${DrawTiming.summary()}")
        val why = when (reason) {
            "lost" -> " (Verbindung verloren)"
            "bt_off" -> " (Bluetooth ausgeschaltet)"
            "background" -> " (App im Hintergrund)"
            "disconnect" -> " (getrennt)"
            else -> ""
        }
        exportInfo = exportInfo?.copy(endText = endText(reason))
        val message = when {
            n == 0 -> {
                recording = null
                UiMessage.error("Keine Messwerte empfangen" + if (why.isEmpty()) "" else " – Messung beendet$why")
            }
            duration == null -> UiMessage.error(
                "Nur ein Messwert empfangen – keine Kurve" + if (why.isEmpty()) "" else " – Messung beendet$why",
            )
            // Story 58, addendum 1: short form; the reason of an automatic stop stays (in brackets)
            else -> {
                val text = String.format(DE, "%d Werte · %.1f s · %.1f Hz%s", n, duration, rate, why)
                // Story 51, rule 6: without any rest the velocity stayed 0
                if (velocity?.restCount == 0) UiMessage.error("$text – $NO_REST_TEXT") else UiMessage.info(text)
            }
        }
        velocity?.let { Log.i(LOG_TAG, "VEL summary rests=${it.restCount} attitude_uncertain=${it.attitudeUncertain}") }
        velocity = null
        jumpDetector?.let { onJumpEvents(it.finish(), it) }
        jumpDetector = null
        val stopped = recording
        if (ui.view == View.JUMP && stopped != null && rate != null) recomputeJumps(stopped, rate, "stop")
        yAxis.recompute(recording, shownCurves(ui.visible))
        logDefaultY()
        ui = ui.copy(
            measuring = false,
            shareAvailable = recording != null && rate != null,
            message = message,
            viewport = TimeViewport.full(duration ?: 0.0),
            yRange = yAxis.range,
            chartVersion = ui.chartVersion + 1,
        )
        logMessage(message)
        // Story 62: keep the stopped measurement, for every stop reason, when it has a curve (a rate)
        val info = exportInfo
        if (rec != null && n > 0 && rate != null && info != null) {
            saveLastMeasurement(rec, info)
        } else {
            Log.i(LOG_TAG, "LAST save skipped reason=${if (n == 0) "no_samples" else "no_rate"} n=$n")
        }
    }

    // ------------------------------------------------------------------ last measurement (Story 62)

    /** Background thread: writes the file; the result is logged on the main thread. */
    private fun saveLastMeasurement(rec: Recording, info: ExportInfo) {
        // The stopped recording and its info are not changed any more (a new start creates new ones)
        lastExecutor.execute {
            val result = lastStore.save(info, rec)
            handler.post { onLastMeasurementSaved(result, rec.size) }
        }
    }

    private fun onLastMeasurementSaved(result: LastMeasurementStore.SaveResult, samples: Int) {
        when (result) {
            is LastMeasurementStore.SaveResult.Ok ->
                Log.i(LOG_TAG, "LAST save ok n=$samples bytes=${result.bytes} ms=${result.ms}")
            is LastMeasurementStore.SaveResult.Failed -> {
                Log.i(LOG_TAG, "LAST save failed n=$samples detail=${result.detail}")
                ui = ui.copy(message = UiMessage.error("$LAST_NOT_SAVED_TEXT (${result.detail})"))
                logMessage(ui.message)
            }
        }
    }

    /** Background thread, after any pending save; [reason] = start, view_change. */
    private fun deleteLastMeasurement(reason: String) {
        lastExecutor.execute {
            val result = lastStore.delete()
            handler.post { Log.i(LOG_TAG, "LAST delete reason=$reason deleted=${deletedText(result)}") }
        }
    }

    private fun deletedText(result: LastMeasurementStore.DeleteResult) = when (result) {
        LastMeasurementStore.DeleteResult.NoFile -> "no_file"
        is LastMeasurementStore.DeleteResult.Done -> result.deleted.toString()
    }

    /** At creation of the view model (main thread, synchronous): shows the last stopped measurement again. */
    private fun loadLastMeasurement() {
        val loaded = lastStore.load()
        val tmpLeft = loaded.tmpLeft
        if (tmpLeft != null) {
            Log.i(LOG_TAG, "LAST load tmp_left bytes=${tmpLeft.bytes} deleted=${tmpLeft.deleted} (interrupted write)")
        }
        when (val r = loaded.result) {
            LastMeasurementStore.LoadResult.None -> {
                Log.i(LOG_TAG, "LAST load none")
                if (tmpLeft != null) showLastUnreadable()
            }
            is LastMeasurementStore.LoadResult.Unreadable -> {
                Log.i(
                    LOG_TAG,
                    "LAST load unreadable reason=${r.key} detail=${r.detail} bytes=${r.bytes} deleted=${r.deleted}",
                )
                showLastUnreadable()
            }
            is LastMeasurementStore.LoadResult.Ok -> {
                if (r.info.view != ui.view) {
                    // Rule 6: should not happen (a view change deletes the file)
                    val deleted = deletedText(lastStore.delete())
                    Log.i(
                        LOG_TAG,
                        "LAST load discarded reason=view_mismatch file=${r.info.view.key} current=${ui.view.key} " +
                            "deleted=$deleted",
                    )
                    val name = getApplication<Application>().getString(r.info.view.label)
                    ui = ui.copy(message = UiMessage.error("Letzte Messung gehört zum Profil $name – verworfen"))
                    logMessage(ui.message)
                    return
                }
                restoreLastMeasurement(r.info, r.recording)
                Log.i(
                    LOG_TAG,
                    "LAST load ok view=${r.info.view.key} n=${r.recording.size} bytes=${r.bytes} ms=${r.ms}",
                )
                logMessage(ui.message)
            }
        }
    }

    private fun showLastUnreadable() {
        ui = ui.copy(message = UiMessage.error(LAST_UNREADABLE_TEXT))
        logMessage(ui.message)
    }

    /** Same state as right after the stop: whole measurement, y range anew, share available (rule 4). */
    private fun restoreLastMeasurement(info: ExportInfo, rec: Recording) {
        // MeasurementFile only returns recordings with a rate
        val rate = requireNotNull(rec.rateHz()) { "restored recording without rate" }
        val duration = requireNotNull(rec.durationS())
        recording = rec
        exportInfo = info
        if (info.view == View.JUMP) recomputeJumps(rec, rate, "restore")
        yAxis.recompute(rec, shownCurves(ui.visible))
        logDefaultY()
        // Rule 5: start time of the measurement; the reason of an automatic stop in brackets, as in the stop message
        val why = if (info.endText == endText("user")) "" else " (${info.endText})"
        val text = String.format(
            DE, "Letzte Messung %s: %d Werte · %.1f s · %.1f Hz%s",
            info.start.format(LAST_START_FORMAT), rec.size, duration, rate, why,
        )
        ui = ui.copy(
            shareAvailable = true,
            message = UiMessage.info(text),
            viewport = TimeViewport.full(duration),
            yRange = yAxis.range,
            chartVersion = ui.chartVersion + 1,
        )
    }

    /** Default: calibrated ax/ay/az/aRes as before; barbell: vertical and horizontal from the sensor angles. */
    private fun recordSample(reading: SensorReading) {
        val rec = recording ?: return
        val raw = reading.sample
        when (ui.view) {
            View.DEFAULT -> rec.add(reading, calibration?.apply(raw) ?: raw)
            View.BARBELL -> {
                val tracker = velocity ?: return
                val step = tracker.next(reading)
                // Story 72: v, f and P with the weight fixed at the start
                val weight = requireNotNull(exportInfo?.weight) { "Hanteltraining measurement without weight" }
                rec.add(reading, doubleArrayOf(step.v, step.f, Power.of(weight.kg, step.f, step.v)))
                for (e in step.events) onVelocityEvent(e, tracker)
            }
            // Story 53: |a| of the raw accelerations, no calibration, no attitude
            View.JUMP -> {
                // Addendum 1: s = 0 until a jump is detected, then the flight parabola is entered afterwards
                rec.add(reading, doubleArrayOf(raw.aRes, 0.0))
                jumpDetector?.let { onJumpEvents(it.add(raw.aRes), it) }
            }
            View.RAW -> Unit // no measurement in this view (start is refused)
        }
    }

    // ------------------------------------------------------------------ jumps (Story 53, part B)

    /** Live: each jump in the log, in the message line and in the list; rejections in the log with their reason. */
    private fun onJumpEvents(events: List<JumpDetector.Event>, detector: JumpDetector) {
        if (events.isEmpty()) return
        for (e in events) {
            when (e) {
                is JumpDetector.Event.Detected -> {
                    Log.i(LOG_TAG, jumpLogLine("JUMP", e.jump))
                    ui = ui.copy(message = UiMessage.info(jumpText(e.jump)))
                    // Addendum 1: the flight parabola for the values of the flight, with the live rate
                    val rec = recording
                    if (rec != null) {
                        JumpDetector.flightDistance(e.jump, effectiveRate().hz.toDouble(), rec.size) { i, cm ->
                            rec.setValue(Curve.S, i, cm)
                        }
                    }
                }
                is JumpDetector.Event.Rejected ->
                    Log.i(LOG_TAG, String.format(Locale.ROOT, "JUMP reject t_s=%.3f reason=%s", e.atS, e.reason))
            }
        }
        ui = ui.copy(jumps = detector.jumps.toList())
    }

    /** After the stop and after a restart: all jumps again from the recorded |a| with the measured [rateHz]. */
    private fun recomputeJumps(rec: Recording, rateHz: Double, reason: String) {
        val values = DoubleArray(rec.size) { rec.value(Curve.AABS, it) }
        val (jumps, events) = JumpDetector.detectAll(values, rateHz)
        // Addendum 1: s anew with the measured rate (0 outside the flights)
        val distance = JumpDetector.distanceCm(jumps, rec.size, rateHz)
        for (i in distance.indices) rec.setValue(Curve.S, i, distance[i])
        Log.i(
            LOG_TAG,
            String.format(
                Locale.ROOT, "JUMP recompute reason=%s rate_hz=%.3f n=%d jumps=%d rejected=%d",
                reason, rateHz, rec.size, jumps.size, events.count { it is JumpDetector.Event.Rejected },
            ),
        )
        for (j in jumps) Log.i(LOG_TAG, jumpLogLine("JUMP recompute", j))
        ui = ui.copy(jumps = jumps)
    }

    private fun jumpLogLine(prefix: String, j: JumpDetector.Jump): String = String.format(
        Locale.ROOT, "%s n=%d land_s=%.3f takeoff_s=%.3f land2_s=%.3f contact_s=%.3f flight_s=%.3f height_cm=%.1f",
        prefix, j.number, j.landing1S, j.takeoffS, j.landing2S, j.contactS, j.flightS, j.heightCm,
    )

    /** "Sprung 3: Kontakt 320 ms · Flug 320 ms · 12,6 cm" (addendum 2) */
    private fun jumpText(j: JumpDetector.Jump): String = String.format(
        DE, "Sprung %d: Kontakt %d ms · Flug %d ms · %.1f cm",
        j.number, Math.round(j.contactS * 1000), Math.round(j.flightS * 1000), j.heightCm,
    )

    /** Story 51: rests, saturation and the attitude check in the log; an uncertain attitude also on screen (rule 7). */
    private fun onVelocityEvent(e: VelocityTracker.Event, tracker: VelocityTracker) {
        val rate = ui.rate.hz.toDouble()
        when (e) {
            is VelocityTracker.Event.RestStart ->
                Log.i(LOG_TAG, String.format(Locale.ROOT, "VEL rest start t_s=%.2f n=%d", e.startIndex / rate, tracker.restCount))
            is VelocityTracker.Event.RestEnd -> Log.i(
                LOG_TAG,
                String.format(
                    Locale.ROOT, "VEL rest end t_s=%.2f dur_s=%.2f g=%.4f attitude_deg=%.1f",
                    e.index / rate, e.durationS, e.gravityG, e.attitudeDeg,
                ),
            )
            is VelocityTracker.Event.AttitudeChanged -> {
                Log.i(
                    LOG_TAG,
                    String.format(
                        Locale.ROOT, "VEL attitude %s t_s=%.2f angle_deg=%.1f limit_deg=%.1f",
                        if (e.uncertain) "uncertain" else "ok", e.index / rate, e.angleDeg, VelocityTracker.ATTITUDE_MAX_DEG,
                    ),
                )
                if (e.uncertain) {
                    ui = ui.copy(message = UiMessage.error(ATTITUDE_UNCERTAIN_TEXT))
                    logMessage(ui.message)
                } else if (ui.message?.text == ATTITUDE_UNCERTAIN_TEXT) {
                    ui = ui.copy(message = null)
                    Log.i(LOG_TAG, "message: cleared (attitude ok again)")
                }
            }
            is VelocityTracker.Event.Saturated -> Log.i(
                LOG_TAG,
                String.format(
                    Locale.ROOT, "VEL saturated t_s=%.2f w_dps=%.0f limit_dps=%.0f (v = 0 until the next rest)",
                    e.index / rate, e.dps, VelocityTracker.SATURATION_DPS,
                ),
            )
            is VelocityTracker.Event.Resumed ->
                Log.i(LOG_TAG, String.format(Locale.ROOT, "VEL resume t_s=%.2f (rest confirmed)", e.index / rate))
        }
    }

    /** Checked curves that belong to the current view. */
    private fun shownCurves(visible: Set<Curve>): Set<Curve> = visible.filter { it.view == ui.view }.toSet()

    private fun updateLiveChart() {
        val rec = recording ?: return
        yAxis.grow(rec, shownCurves(ui.visible))
        ui = ui.copy(
            viewport = TimeViewport.live(rec.durationS(), ui.viewport.end),
            yRange = yAxis.range,
            chartVersion = ui.chartVersion + 1,
        )
    }

    fun toggleCurve(curve: Curve) {
        // Story 72: Hanteltraining shows exactly one curve (v or P); the toggle selects it
        if (curve.view.exclusiveCurves) {
            selectCurve(curve)
            return
        }
        val visible = when (val t = CurveVisibility.toggle(ui.visible, curve)) {
            is CurveVisibility.Toggle.Changed -> t.visible
            CurveVisibility.Toggle.LastVisible -> {
                // Story 58, addendum 2: at least one curve of the view stays visible
                Log.i(LOG_TAG, "DISPLAY toggle ignored curve=${curve.key} reason=last_visible_of_view")
                ui = ui.copy(message = UiMessage.error(LAST_CURVE_TEXT))
                logMessage(ui.message)
                return
            }
        }
        val saved = displayStore.save(visible)
        Log.i(LOG_TAG, "DISPLAY save visible=${visible.joinToString(",") { it.key }} ok=$saved")
        yAxis.recompute(recording, shownCurves(visible))
        logDefaultY()
        ui = ui.copy(visible = visible, yRange = yAxis.range, chartVersion = ui.chartVersion + 1)
    }

    private fun selectCurve(curve: Curve) {
        val visible = when (val s = CurveVisibility.select(ui.visible, curve)) {
            is CurveVisibility.Select.Changed -> s.visible
            CurveVisibility.Select.AlreadySelected -> {
                Log.i(LOG_TAG, "DISPLAY select ignored curve=${curve.key} reason=already_selected")
                return
            }
        }
        val saved = displayStore.save(visible)
        Log.i(LOG_TAG, "DISPLAY select curve=${curve.key} visible=${visible.joinToString(",") { it.key }} ok=$saved")
        yAxis.recompute(recording, shownCurves(visible))
        logDefaultY()
        ui = ui.copy(visible = visible, yRange = yAxis.range, chartVersion = ui.chartVersion + 1)
    }

    fun zoom(factor: Double, focusS: Double) {
        val duration = stoppedDuration() ?: return
        ui = ui.copy(viewport = ui.viewport.zoom(factor, focusS, duration), chartVersion = ui.chartVersion + 1)
    }

    fun pan(deltaS: Double) {
        val duration = stoppedDuration() ?: return
        ui = ui.copy(viewport = ui.viewport.pan(deltaS, duration), chartVersion = ui.chartVersion + 1)
    }

    fun resetView() {
        val duration = stoppedDuration() ?: return
        ui = ui.copy(viewport = TimeViewport.full(duration), chartVersion = ui.chartVersion + 1)
    }

    // ------------------------------------------------------------------ value line (Story 63)

    /** Tap in the chart: line at the sample nearest to [t]. */
    fun setCursor(t: Double) {
        val i = cursorIndex(t, "set") ?: return
        val ts = i / recording!!.rateHz()!!
        ui = ui.copy(cursorS = ts)
        Log.i(LOG_TAG, String.format(Locale.ROOT, "CURSOR set t=%.3f i=%d", ts, i))
    }

    /** Drag of the line: follows the finger, snapped to samples; logged at the end ([endCursorDrag]). */
    fun moveCursor(t: Double) {
        if (ui.cursorS == null) return
        val i = cursorIndex(t, "move") ?: return
        val ts = i / recording!!.rateHz()!!
        if (ts != ui.cursorS) ui = ui.copy(cursorS = ts)
    }

    fun endCursorDrag() {
        val t = ui.cursorS ?: return
        val rate = recording?.rateHz() ?: return
        Log.i(LOG_TAG, String.format(Locale.ROOT, "CURSOR move t=%.3f i=%d", t, Math.round(t * rate)))
    }

    /** Tap on the line. */
    fun hideCursor() {
        val t = ui.cursorS ?: return
        ui = ui.copy(cursorS = null)
        Log.i(LOG_TAG, String.format(Locale.ROOT, "CURSOR hide t=%.3f", t))
    }

    /** Start of a measurement and change of the view remove the line (rule 4). */
    private fun clearCursor(reason: String) {
        if (ui.cursorS == null) return
        ui = ui.copy(cursorS = null)
        Log.i(LOG_TAG, "CURSOR clear reason=$reason")
    }

    /** Sample index for the line at [t]; null (logged) while measuring or without a stopped curve. */
    private fun cursorIndex(t: Double, action: String): Int? {
        val rec = recording
        val rate = rec?.rateHz()
        val reason = when {
            ui.measuring -> "measuring"
            rec == null || rate == null -> "no_curve"
            else -> null
        }
        if (reason != null) {
            Log.i(LOG_TAG, "CURSOR $action ignored reason=$reason")
            return null
        }
        return ChartCursor.index(t, rate!!, rec!!.size)
    }

    /** Duration of the stopped measurement; null while measuring or without a curve (no zoom then). */
    private fun stoppedDuration(): Double? = if (ui.measuring) null else recording?.durationS()

    private fun logDefaultY() {
        if (!yAxis.isDefault) return
        if (yAxis.range == YAxis.DEFAULT) {
            Log.i(LOG_TAG, "DISPLAY y axis default -1..+1 (no visible curve with data)")
        } else {
            // Story 72 (F9): power axis without data
            Log.i(LOG_TAG, "DISPLAY y axis default ${yAxis.range.min}..${yAxis.range.max} (power, no data)")
        }
    }

    private fun loadDisplay() {
        val loaded = displayStore.load()
        val notStored = if (loaded.notStored.isEmpty()) {
            ""
        } else {
            " (first start: ${loaded.notStored.joinToString(",") { it.key }})"
        }
        Log.i(LOG_TAG, "DISPLAY load visible=${loaded.visible.joinToString(",") { it.key }}$notStored")
        if (loaded.repairedViews.isNotEmpty() || loaded.narrowedViews.isNotEmpty()) {
            // Story 58, addendum 3: save the corrected selection at once, so this happens (and is logged) only once
            val saved = displayStore.save(loaded.visible)
            for (view in loaded.repairedViews) {
                Log.i(LOG_TAG, "DISPLAY load view=${view.key} had no visible curve stored -> first-start curves, saved ok=$saved")
            }
            // Story 72: an exclusive view keeps one curve
            for (view in loaded.narrowedViews) {
                Log.i(LOG_TAG, "DISPLAY load view=${view.key} had several visible curves stored -> first one kept, saved ok=$saved")
            }
        }
        ui = ui.copy(visible = loaded.visible)
    }

    // ------------------------------------------------------------------ view

    /** True while the view must not change: measuring, calibrating or a start waiting for the connection. */
    val viewLocked: Boolean
        get() = ui.measuring || procedure != null || startPending

    /** Switches the view; a stopped curve is discarded, the connection stays. */
    fun selectView(view: View) {
        if (view == ui.view) return
        if (viewLocked) {
            Log.i(
                LOG_TAG,
                "VIEW change to=${view.key} ignored, measuring=${ui.measuring} calibrating=${procedure != null} " +
                    "start_pending=$startPending",
            )
            return
        }
        closeWeightEntry("view_change")
        val discarded = recording != null
        recording = null
        exportInfo = null
        yAxis.reset(ui.visible.filter { it.view == view }.toSet())
        val saved = viewStore.save(view)
        Log.i(
            LOG_TAG,
            "VIEW change from=${ui.view.key} to=${view.key} discarded_curve=${if (discarded) "yes" else "no"} ok=$saved",
        )
        // Story 62, rule 3: the discarded curve must not come back after a restart
        if (discarded) deleteLastMeasurement("view_change")
        clearCursor("view_change")
        ui = ui.copy(
            view = view,
            jumps = emptyList(),
            shareAvailable = false,
            message = if (saved) {
                null
            } else {
                UiMessage.error("Ansicht gewählt, aber Speichern fehlgeschlagen – gilt nur bis zum Schließen der App")
            },
            viewport = TimeViewport.live(null),
            yRange = yAxis.range,
            chartVersion = ui.chartVersion + 1,
        )
        logMessage(ui.message)
        applySensorSettings("view_change")
    }

    private fun loadView() {
        val key = viewStore.loadKey()
        val view = when {
            key == null -> {
                Log.i(LOG_TAG, "VIEW load ${View.FIRST_START.key} (first start)")
                View.FIRST_START
            }
            else -> {
                val v = View.fromKey(key)
                if (v == null) {
                    Log.i(LOG_TAG, "VIEW load unknown value=\"$key\" -> ${View.FIRST_START.key}")
                    View.FIRST_START
                } else {
                    Log.i(LOG_TAG, "VIEW load ${v.key}")
                    v
                }
            }
        }
        ui = ui.copy(view = view)
    }

    private fun fmt(v: Double?, pattern: String) = if (v == null) "na" else String.format(Locale.ROOT, pattern, v)

    // ------------------------------------------------------------------ helpers

    /** Writes the summary line and freezes the last values on screen. */
    private fun endConnection(end: String, status: Int?, connectionStatus: ConnectionStatus) {
        handler.removeCallbacks(tick)
        abortCalibration(if (end == "background") "background" else "connection")
        stopMeasurement(
            when (end) {
                "user" -> "disconnect"
                else -> end // lost, bt_off, background
            },
        )
        val s = stats
        if (s != null) {
            val snapshot = s.snapshot(SystemClock.elapsedRealtimeNanos())
            val extras = mutableListOf(
                "end" to end,
                "status" to (status?.toString() ?: "na"),
                "max_no_sample_ms" to (snapshot.maxNoSampleNanos / 1_000_000).toString(),
            )
            Log.i(LOG_TAG, formatStatsLine("summary", connectionId, snapshot, disconnects, extras))
            ui = ui.copy(stats = snapshot, lastReading = lastRawReading)
        }
        stats = null
        setStatus(Phase.IDLE, connectionStatus)
    }

    private fun setStatus(phase: Phase, status: ConnectionStatus) {
        if (phase == Phase.IDLE && (ui.rateState != RateState.NotConnected || ui.rateChangeRunning)) {
            ui = ui.copy(rateState = RateState.NotConnected, rateChangeRunning = false)
        }
        if (phase == Phase.IDLE) appliedSettings = null
        if (phase == ui.phase && status == ui.status && disconnects == ui.disconnects) return
        Log.i(LOG_TAG, "status: ${status.logText}")
        ui = ui.copy(phase = phase, status = status, disconnects = disconnects)
    }

    // ------------------------------------------------------------------ sample rate (Story 47)

    private fun loadRate() {
        val key = rateStore.loadKey()
        val rate = when {
            key == null -> {
                Log.i(LOG_TAG, "RATE load ${SampleRate.FIRST_START.key} Hz (first start)")
                SampleRate.FIRST_START
            }
            else -> {
                val r = SampleRate.fromKey(key)
                if (r == null) {
                    Log.i(LOG_TAG, "RATE load unknown value=\"$key\" -> ${SampleRate.FIRST_START.key} Hz")
                    SampleRate.FIRST_START
                } else {
                    Log.i(LOG_TAG, "RATE load ${r.key} Hz")
                    r
                }
            }
        }
        ui = ui.copy(rate = rate)
    }

    /** Rate chosen in "Rohwerte": saved at once; written to the sensor at once when connected (R3). */
    fun selectRate(rate: SampleRate) {
        val reason = when {
            ui.measuring -> "measuring"
            procedure != null -> "calibrating"
            ui.startPending -> "start_pending"
            ui.phase == Phase.CONNECTING -> "connecting"
            ui.rateChangeRunning -> "change_running"
            else -> null
        }
        if (reason != null) {
            Log.i(LOG_TAG, "RATE select ${rate.key} Hz ignored reason=$reason")
            return
        }
        // Tapping the selected rate again only writes again when it is not confirmed yet
        val retry = ui.phase == Phase.CONNECTED && ui.rateState != RateState.Confirmed
        if (rate == ui.rate && !retry) return
        val saved = rateStore.save(rate)
        Log.i(LOG_TAG, "RATE select ${rate.key} Hz saved ok=$saved phase=${ui.phase}")
        ui = ui.copy(rate = rate)
        if (!saved) {
            ui = ui.copy(message = UiMessage.error("Rate gewählt, aber Speichern fehlgeschlagen – gilt nur bis zum Schließen der App"))
            logMessage(ui.message)
        }
        // A retry writes again although the settings did not change
        if (retry) appliedSettings = null
        applySensorSettings("rate_select")
    }

    // ------------------------------------------------------------------ sensor settings per view (Story 53)

    /** Settings the current view needs (rate and bandwidth). */
    private fun wantedSettings(): SensorSettings = SensorSettings.of(ui.view, ui.rate)

    /** Rate in effect for the current view: 200 Hz in "Reaktivsprung", else the rate chosen in "Rohwerte". */
    private fun effectiveRate(): SampleRate = wantedSettings().rate

    /**
     * Writes the settings of the current view when connected, no change is running and they differ from those last
     * written. Not confirmed values are not repeated automatically (A2); [reason] for the log.
     */
    private fun applySensorSettings(reason: String) {
        if (ui.phase != Phase.CONNECTED) return
        val wanted = wantedSettings()
        if (ui.rateChangeRunning) {
            Log.i(LOG_TAG, "SENSOR apply deferred reason=$reason wanted=$wanted (change running)")
            return
        }
        if (wanted == appliedSettings) return
        Log.i(LOG_TAG, "SENSOR apply reason=$reason view=${ui.view.key} from=${appliedSettings ?: "-"} to=$wanted")
        if (client.changeSettings(wanted)) {
            appliedSettings = wanted
            ui = ui.copy(rateState = RateState.Pending, rateChangeRunning = true)
        }
    }

    override fun onSettingsChanged(result: RateResult, bandwidthRegister: Int?) {
        this.bandwidthRegister = bandwidthRegister
        ui = ui.copy(rateChangeRunning = false, bandwidthRead = bandwidthRegister)
        applyRateResult(result)
        appliedSettings?.let { checkBandwidth(it.bandwidth, bandwidthRegister) }
        // The view or rate may have changed meanwhile
        applySensorSettings("after_change")
        if (result !is RateResult.Confirmed) return
        // F1: statistics start anew after a confirmed change, so old and new rate do not mix
        val now = SystemClock.elapsedRealtimeNanos()
        stats?.let {
            Log.i(
                LOG_TAG,
                formatStatsLine("summary", connectionId, it.snapshot(now), disconnects, listOf("end" to "rate_change")),
            )
        }
        val fresh = SampleStatistics(now)
        stats = fresh
        ui = ui.copy(stats = fresh.snapshot(now))
    }

    /** Read-back of 0x1F differs from [written] or is missing: error message (no silent path). */
    private fun checkBandwidth(written: Int, read: Int?) {
        val text = when (read) {
            written -> {
                Log.i(LOG_TAG, "SENSOR bandwidth confirmed ${RateSetup.hex(written)}")
                return
            }
            null -> "Bandbreite ${RateSetup.hex(written)} nicht bestätigt – keine Antwort vom Sensor"
            else -> "Bandbreite ${RateSetup.hex(written)} nicht übernommen – Sensor liefert ${RateSetup.hex(read)}"
        }
        ui = ui.copy(message = UiMessage.error(text))
        logMessage(ui.message)
    }

    /** Shows the result of setting the rate: state for "Rate gewählt" and, when not confirmed, a message (R5). */
    private fun applyRateResult(result: RateResult) {
        val hz = result.requested.hz
        when (result) {
            is RateResult.Confirmed -> ui = ui.copy(rateState = RateState.Confirmed)
            is RateResult.NotConfirmed -> {
                val register = result.sensorRegister
                val text = when (result.reason) {
                    RateResult.Reason.WRONG_VALUE -> {
                        val sensor = SampleRate.fromRegister(register ?: -1)?.let { "${it.hz} Hz" }
                            ?: "Register ${RateSetup.hex(register ?: -1)}"
                        "Rate $hz Hz nicht übernommen – Sensor liefert $sensor"
                    }
                    RateResult.Reason.NO_REPLY -> "Rate $hz Hz nicht bestätigt – keine Antwort vom Sensor"
                    RateResult.Reason.WRITE_FAILED -> "Rate $hz Hz nicht bestätigt – Schreiben fehlgeschlagen (${result.detail})"
                    RateResult.Reason.NO_WRITE_ACCESS -> "Rate nicht einstellbar – Sensor ohne Schreibzugang (FFE9)"
                }
                ui = ui.copy(
                    rateState = if (register != null) RateState.NotTaken(register) else RateState.NotConfirmed,
                    message = UiMessage.error(text),
                )
                logMessage(ui.message)
            }
        }
    }

    // ------------------------------------------------------------------ weight of the barbell (Story 72)

    private fun loadWeight() {
        val weight = when (val r = weightStore.load()) {
            WeightStore.Loaded.None -> {
                Log.i(LOG_TAG, "WEIGHT load ${Weight.FIRST_START.logText()} kg (first start)")
                Weight.FIRST_START
            }
            is WeightStore.Loaded.Ok -> {
                Log.i(LOG_TAG, "WEIGHT load ${r.weight.logText()} kg")
                r.weight
            }
            is WeightStore.Loaded.Invalid -> {
                Log.i(LOG_TAG, "WEIGHT load invalid value=${r.value} -> ${Weight.FIRST_START.logText()} kg")
                ui = ui.copy(message = UiMessage.error("$WEIGHT_STORED_INVALID_TEXT – ${Weight.FIRST_START.text()} kg gesetzt"))
                logMessage(ui.message)
                Weight.FIRST_START
            }
        }
        ui = ui.copy(weight = weight)
    }

    /** Reason why the weight must not change now; null when it may. */
    private fun weightLockReason(): String? = when {
        ui.view != View.BARBELL -> "view_${ui.view.key}"
        ui.measuring -> "measuring"
        ui.startPending -> "start_pending"
        else -> null
    }

    /** Tap on the weight button: opens the number pad with the current weight. */
    fun openWeightEntry() {
        val reason = weightLockReason()
        if (reason != null) {
            Log.i(LOG_TAG, "WEIGHT entry ignored reason=$reason")
            return
        }
        if (ui.weightEntry != null) return
        ui = ui.copy(weightEntry = WeightEntry.open(ui.weight))
        Log.i(LOG_TAG, "WEIGHT entry open weight_kg=${ui.weight.logText()}")
    }

    /** One key of the number pad: a digit, [WeightEntry.COMMA] or [KEY_BACKSPACE]. */
    fun weightKey(key: Char) {
        val entry = ui.weightEntry
        val reason = if (entry == null) "closed" else weightLockReason()
        if (entry == null || reason != null) {
            Log.i(LOG_TAG, "WEIGHT key ignored key=$key reason=$reason")
            return
        }
        val result = when (key) {
            KEY_BACKSPACE -> entry.backspace()
            WeightEntry.COMMA -> entry.comma()
            else -> entry.digit(key)
        }
        when (result) {
            is WeightEntry.Key.Changed -> ui = ui.copy(weightEntry = result.entry)
            is WeightEntry.Key.Ignored -> Log.i(LOG_TAG, "WEIGHT key ignored key=$key reason=${result.reason}")
        }
    }

    /** "Abbrechen" or the back key (F5): closes the pad, the weight stays. */
    fun cancelWeightEntry(reason: String) = closeWeightEntry(reason)

    private fun closeWeightEntry(reason: String) {
        if (ui.weightEntry == null) return
        ui = ui.copy(weightEntry = null)
        Log.i(LOG_TAG, "WEIGHT entry closed reason=$reason")
    }

    /** "Übernehmen": invalid → message, the pad stays open; valid → save, then P of the stopped measurement anew. */
    fun confirmWeight() {
        val entry = ui.weightEntry
        val lock = weightLockReason()
        if (entry == null || lock != null) {
            Log.i(LOG_TAG, "WEIGHT confirm ignored reason=${lock ?: "closed"}")
            return
        }
        val weight = when (val p = entry.parse()) {
            is WeightEntry.Parsed.Ok -> p.weight
            is WeightEntry.Parsed.Invalid -> {
                Log.i(LOG_TAG, "WEIGHT entry invalid text=\"${entry.text}\" reason=${p.key}")
                ui = ui.copy(message = UiMessage.error("$WEIGHT_INVALID_TEXT – ${p.reasonDe}"))
                logMessage(ui.message)
                return
            }
        }
        ui = ui.copy(weightEntry = null)
        if (weight == ui.weight) {
            Log.i(LOG_TAG, "WEIGHT unchanged ${weight.logText()} kg")
            return
        }
        val saved = weightStore.save(weight)
        Log.i(LOG_TAG, "WEIGHT set ${weight.logText()} kg saved ok=$saved")
        ui = ui.copy(weight = weight)
        if (!saved) {
            ui = ui.copy(message = UiMessage.error(WEIGHT_NOT_SAVED_TEXT))
            logMessage(ui.message)
        }
        recomputePower(weight)
    }

    /** Story 72, decision 3: P of the stopped measurement with the new weight; shown, saved and shared from now on. */
    private fun recomputePower(weight: Weight) {
        val rec = recording
        val info = exportInfo
        if (rec == null || info == null || info.view != View.BARBELL) {
            Log.i(LOG_TAG, "WEIGHT recompute skipped reason=no_measurement")
            return
        }
        val p = DoubleArray(rec.size) { Power.of(weight.kg, rec.value(Curve.F, it), rec.value(Curve.V, it)) }
        // A new recording: the old one may still be written in the background (last measurement, share)
        val newRec = rec.withValues(Curve.P, p)
        val newInfo = info.copy(weight = weight)
        recording = newRec
        exportInfo = newInfo
        yAxis.recompute(newRec, shownCurves(ui.visible))
        logDefaultY()
        Log.i(
            LOG_TAG,
            String.format(
                Locale.ROOT, "WEIGHT recompute n=%d weight_kg=%s p_min_w=%.1f p_max_w=%.1f",
                newRec.size, weight.logText(), newRec.min(Curve.P), newRec.max(Curve.P),
            ),
        )
        ui = ui.copy(
            message = UiMessage.info("Leistung neu berechnet mit ${weight.text()} kg"),
            yRange = yAxis.range,
            chartVersion = ui.chartVersion + 1,
        )
        logMessage(ui.message)
        saveLastMeasurement(newRec, newInfo)
    }

    // ------------------------------------------------------------------ share (Story 50)

    /** Head values fixed at the start: wall-clock time, profile, rate, calibration (Default), bandwidth. */
    private fun newExportInfo(): ExportInfo {
        val app = getApplication<Application>()
        val view = ui.view
        return ExportInfo(
            appVersion = "Accelerate ${versionLabel(BuildConfig.VERSION_NAME, BuildConfig.BUILD_TYPE)}",
            start = ZonedDateTime.now(),
            view = view,
            profileName = app.getString(view.label),
            rateHz = effectiveRate().hz,
            rateText = rateTextDe(),
            sensorAddress = Wt901BleClient.SENSOR_ADDRESS,
            bandwidthRegister = bandwidthRegister,
            calibration = if (view == View.DEFAULT) calibration else null,
            curveLabels = view.curves.map { app.getString(it.buttonLabel) },
            endText = "läuft",
            // Story 72: fixed for the whole measurement (the weight is locked while measuring)
            weight = if (view == View.BARBELL) ui.weight else null,
        )
    }

    /** "Rate gewählt" as in "Rohwerte" (Story 47, R6). */
    private fun rateTextDe(): String {
        val app = getApplication<Application>()
        val hz = effectiveRate().hz
        return when (val s = ui.rateState) {
            RateState.NotConnected, RateState.Confirmed -> app.getString(R.string.rate_hz, hz)
            RateState.Pending -> app.getString(R.string.rate_pending, hz)
            RateState.NotConfirmed -> app.getString(R.string.rate_not_confirmed, hz)
            is RateState.NotTaken -> {
                val sensor = SampleRate.fromRegister(s.sensorRegister)?.let { app.getString(R.string.rate_hz, it.hz) }
                    ?: app.getString(R.string.rate_register, s.sensorRegister)
                app.getString(R.string.rate_not_taken, hz, sensor)
            }
        }
    }

    /** How the measurement ended, for the CSV head; same wording as the stop message. */
    private fun endText(reason: String): String = when (reason) {
        "user" -> "Stopp"
        "lost" -> "Verbindung verloren"
        "bt_off" -> "Bluetooth ausgeschaltet"
        "background" -> "App im Hintergrund"
        "disconnect" -> "getrennt"
        else -> reason
    }

    /** "Teilen" tapped: writes the CSV of the last stopped measurement in the background, then asks for the dialog. */
    fun shareMeasurement() {
        val rec = recording
        val info = exportInfo
        val reason = when {
            ui.measuring -> "measuring"
            ui.shareRunning -> "share_running"
            ui.shareRequest != null -> "dialog_pending"
            rec == null || info == null -> "no_measurement"
            rec.rateHz() == null -> "fewer_than_2_samples"
            else -> null
        }
        if (reason != null || rec == null || info == null) {
            Log.i(LOG_TAG, "SHARE ignored reason=$reason")
            return
        }
        val dir = File(getApplication<Application>().cacheDir, SHARE_DIR)
        val name = CsvExport.fileName(info)
        Log.i(LOG_TAG, "SHARE start view=${info.view.key} n=${rec.size} file=$name")
        ui = ui.copy(shareRunning = true, message = null)
        // The stopped recording is not changed any more (a new start creates a new one), so the thread may read it
        shareExecutor.execute {
            val result = writeShareFile(dir, name, info, rec)
            handler.post { onShareFileWritten(result, info, rec.size) }
        }
    }

    private sealed class WriteResult {
        abstract val log: List<String>

        class Ok(val file: File, val lines: Int, val nonFinite: Int, val ms: Long, override val log: List<String>) :
            WriteResult()

        class Failed(val detail: String, override val log: List<String>) : WriteResult()
    }

    /** Background thread: empty the share folder, write the file. No UI state and no logging here. */
    private fun writeShareFile(dir: File, name: String, info: ExportInfo, rec: Recording): WriteResult {
        val log = ArrayList<String>()
        val t0 = SystemClock.elapsedRealtime()
        return try {
            if (!dir.isDirectory && !dir.mkdirs()) return WriteResult.Failed("folder not created: ${dir.path}", log)
            for (old in dir.listFiles().orEmpty()) {
                val deleted = old.delete()
                log += "SHARE cleanup ${old.name} deleted=$deleted"
            }
            val file = File(dir, name)
            val csv = BufferedWriter(OutputStreamWriter(FileOutputStream(file), Charsets.UTF_8), WRITE_BUFFER)
                .use { CsvExport.write(it, info, rec) }
            WriteResult.Ok(file, csv.lines, csv.nonFinite, SystemClock.elapsedRealtime() - t0, log)
        } catch (e: Exception) {
            WriteResult.Failed("${e.javaClass.simpleName}: ${e.message}", log)
        }
    }

    private fun onShareFileWritten(result: WriteResult, info: ExportInfo, samples: Int) {
        for (line in result.log) Log.i(LOG_TAG, line)
        when (result) {
            is WriteResult.Ok -> {
                Log.i(
                    LOG_TAG,
                    "SHARE file name=${result.file.name} rows=${result.lines} bytes=${result.file.length()} " +
                        "ms=${result.ms} non_finite=${result.nonFinite}",
                )
                ui = ui.copy(
                    shareRunning = false,
                    shareRequest = ShareRequest(result.file, CsvExport.subject(info, samples)),
                )
            }
            is WriteResult.Failed -> {
                Log.i(LOG_TAG, "SHARE failed reason=write detail=${result.detail}")
                ui = ui.copy(
                    shareRunning = false,
                    message = UiMessage.error(
                        "Teilen nicht möglich – Datei konnte nicht geschrieben werden (${result.detail})",
                    ),
                )
                logMessage(ui.message)
            }
        }
    }

    /** The activity opened the share dialog with [targets] apps to choose from. */
    fun onShareOpened(targets: Int) {
        Log.i(LOG_TAG, "SHARE chooser opened targets=$targets")
        ui = ui.copy(shareRequest = null)
    }

    /** The activity could not open the share dialog; [reasonKey] for the log, [textDe] for the message. */
    fun onShareFailed(reasonKey: String, textDe: String) {
        Log.i(LOG_TAG, "SHARE failed reason=$reasonKey")
        ui = ui.copy(shareRequest = null, message = UiMessage.error("Teilen nicht möglich – $textDe"))
        logMessage(ui.message)
    }

    /** Story 58: the message line shows one line (cut with "…"); the full text goes to the log. */
    private fun logMessage(message: UiMessage?) {
        if (message != null) Log.i(LOG_TAG, "message: ${message.logText}")
    }

    override fun onCleared() {
        handler.removeCallbacks(tick)
        shareExecutor.shutdownNow()
        // Not shutdownNow: a running save of the last measurement must finish
        lastExecutor.shutdown()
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
        const val LAST_CURVE_TEXT = "Mindestens eine Kurve muss sichtbar sein"

        /** Story 51: messages about the velocity in Hanteltraining. */
        const val ATTITUDE_UNCERTAIN_TEXT = "Lage des Sensors unsicher – kurz ganz ruhig ablegen"
        const val NO_REST_TEXT = "keine Ruhe erkannt – vor dem Zug kurz ruhig halten"

        /** Story 62: messages about the stored last measurement. */
        const val LAST_UNREADABLE_TEXT = "Letzte Messung nicht lesbar – verworfen"
        const val LAST_NOT_SAVED_TEXT = "Letzte Messung nicht gespeichert – geht beim Schließen der App verloren"

        /** Story 72: weight of the barbell. */
        const val WEIGHT_INVALID_TEXT = "Ungültiges Gewicht"
        const val WEIGHT_STORED_INVALID_TEXT = "Gespeichertes Gewicht ungültig"
        const val WEIGHT_NOT_SAVED_TEXT =
            "Gewicht übernommen, aber Speichern fehlgeschlagen – gilt nur bis zum Schließen der App"

        /** Key of the number pad that deletes the last character. */
        const val KEY_BACKSPACE = '\b'

        /** Start time in the message after loading, e.g. "24.11. 10:08". */
        private val LAST_START_FORMAT = DateTimeFormatter.ofPattern("dd.MM. HH:mm", DE)

        /** Folder in the app cache for shared files (res/xml/file_paths.xml); emptied before each share. */
        const val SHARE_DIR = "share"
        const val WRITE_BUFFER = 64 * 1024
    }
}
