package at.wima.accelerate

import android.Manifest
import android.app.Activity
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Intent
import android.content.pm.PackageManager
import android.location.LocationManager
import android.os.Build
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.fillMaxSize
import androidx.core.content.FileProvider
import androidx.lifecycle.ViewModelProvider
import at.wima.accelerate.ui.theme.AccelerateTheme

class MainActivity : ComponentActivity() {

    private lateinit var viewModel: SensorViewModel

    /** "56" (release) or "56 (Dev)" for the start log and the logo tooltip. */
    private val appVersion = versionLabel(BuildConfig.VERSION_NAME, BuildConfig.BUILD_TYPE)

    /** What started the connection checks; decides how far the checks go (system dialogs only on a tap). */
    private enum class Trigger { CONNECT, START, AUTO }

    /** Trigger waiting for the permission or Bluetooth dialog; null = permission dialog at app start. */
    private var pendingTrigger: Trigger? = null
    private var permissionDialogOpen = false

    private val permissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
            permissionDialogOpen = false
            for ((permission, granted) in result) {
                Log.i(LOG_TAG, "PERMISSION ${permission.substringAfterLast('.')} granted=$granted")
            }
            val trigger = pendingTrigger ?: Trigger.AUTO
            pendingTrigger = null
            if (missingPermissions().isNotEmpty()) {
                showPermissionMissing()
                return@registerForActivityResult
            }
            // The app is visible while the dialog is answered, so the start dialog leads to an automatic connect
            connectWithChecks(trigger)
        }

    private val enableBluetoothLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            val enabled = result.resultCode == Activity.RESULT_OK
            val trigger = pendingTrigger
            pendingTrigger = null
            Log.i(LOG_TAG, "bluetooth enable dialog result: enabled=$enabled trigger=$trigger")
            if (!enabled) {
                viewModel.showError(ConnectionStatus.bluetoothEnableDenied())
            } else if (trigger == Trigger.START || trigger == Trigger.CONNECT) {
                connectWithChecks(trigger)
            } else {
                viewModel.showInfo(ConnectionStatus.bluetoothEnabled())
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // onCreate also runs on configuration changes; log the start only once per process
        if (!startLogged) {
            startLogged = true
            Log.i(LOG_TAG, "App started, version $appVersion, SDK ${Build.VERSION.SDK_INT}")
        }
        viewModel = ViewModelProvider(this)[SensorViewModel::class.java]

        // First start: ask for the Bluetooth permissions right away (not again after a configuration change)
        if (savedInstanceState == null) {
            val missing = missingPermissions()
            if (missing.isNotEmpty()) {
                Log.i(LOG_TAG, "permissions missing at start: ${missing.joinToString { it.substringAfterLast('.') }}")
                pendingTrigger = null
                permissionDialogOpen = true
                permissionLauncher.launch(missing.toTypedArray())
            }
        }

        val actions = ScreenActions(
            onStartStop = ::onStartStopClicked,
            onConnect = {
                viewModel.clearManualDisconnect("connect")
                connectWithChecks(Trigger.CONNECT)
            },
            onDisconnect = viewModel::disconnectByUser,
            onCalibrate = viewModel::startCalibration,
            onCancelCalibration = viewModel::cancelCalibration,
            onToggleCurve = viewModel::toggleCurve,
            onZoom = viewModel::zoom,
            onPan = viewModel::pan,
            onResetView = viewModel::resetView,
            onCursorSet = viewModel::setCursor,
            onCursorMove = viewModel::moveCursor,
            onCursorDragEnd = viewModel::endCursorDrag,
            onCursorHide = viewModel::hideCursor,
            onSelectView = viewModel::selectView,
            onSelectRate = viewModel::selectRate,
            onShare = viewModel::shareMeasurement,
            onOpenWeight = viewModel::openWeightEntry,
            onWeightKey = viewModel::weightKey,
            onConfirmWeight = viewModel::confirmWeight,
            onCancelWeight = { viewModel.cancelWeightEntry("cancel") },
        )
        setContent {
            AccelerateTheme {
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    // Story 50: the view model wrote the file; the share dialog needs an activity
                    val shareRequest = viewModel.ui.shareRequest
                    LaunchedEffect(shareRequest) {
                        if (shareRequest != null) openShareDialog(shareRequest)
                    }
                    // Story 72 (F5): the back key closes an open number pad like "Abbrechen"
                    BackHandler(enabled = viewModel.ui.weightEntry != null) {
                        viewModel.cancelWeightEntry("back")
                    }
                    SensorScreen(
                        ui = viewModel.ui,
                        recording = viewModel.recording,
                        versionLabel = appVersion,
                        actions = actions,
                    )
                }
            }
        }
    }

    /** Opens the Android share dialog for the CSV file (Story 50, R1); the result goes back to the view model. */
    private fun openShareDialog(request: ShareRequest) {
        val uri = try {
            FileProvider.getUriForFile(this, "$packageName.fileprovider", request.file)
        } catch (e: IllegalArgumentException) {
            viewModel.onShareFailed("uri detail=${e.message}", "Datei nicht freigegeben (${e.message})")
            return
        }
        val send = Intent(Intent.ACTION_SEND).apply {
            type = CSV_MIME_TYPE
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, request.subject)
            putExtra(Intent.EXTRA_TEXT, "${request.subject}\nCSV im Anhang (Excel: Doppelklick)")
            // The read permission must reach the chosen app through the chooser
            clipData = ClipData.newRawUri(request.file.name, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val targets = packageManager.queryIntentActivities(send, 0).size
        if (targets == 0) {
            viewModel.onShareFailed("no_target", "keine App zum Teilen gefunden")
            return
        }
        try {
            startActivity(Intent.createChooser(send, getString(R.string.share_title)))
            viewModel.onShareOpened(targets)
        } catch (e: ActivityNotFoundException) {
            viewModel.onShareFailed("no_activity detail=${e.message}", "keine App zum Teilen gefunden")
        }
    }

    override fun onStart() {
        super.onStart()
        autoConnect()
    }

    override fun onStop() {
        super.onStop()
        // A configuration change also stops the activity; only a real background/exit ends the connection
        if (!isChangingConfigurations) {
            viewModel.onAppBackground()
        }
    }

    /** App became visible: connect without asking, unless a reason speaks against it (logged). */
    private fun autoConnect() {
        if (viewModel.ui.phase != Phase.IDLE) {
            Log.i(LOG_TAG, "CONN auto skipped: phase=${viewModel.ui.phase}")
            return
        }
        if (permissionDialogOpen) {
            Log.i(LOG_TAG, "CONN auto skipped: permission dialog open")
            return
        }
        connectWithChecks(Trigger.AUTO)
    }

    private fun onStartStopClicked() {
        val ui = viewModel.ui
        when {
            ui.measuring -> viewModel.stopMeasurement("user")
            ui.phase == Phase.CONNECTED -> viewModel.startMeasurement()
            ui.phase == Phase.CONNECTING -> viewModel.requestStartAfterConnect()
            else -> {
                viewModel.clearManualDisconnect("start")
                viewModel.requestStartAfterConnect()
                connectWithChecks(Trigger.START)
            }
        }
    }

    /**
     * Checks permissions, Bluetooth and (Android 11) location, then connects. System dialogs only for a tap
     * ([Trigger.CONNECT], [Trigger.START]); [Trigger.AUTO] only shows the reason.
     */
    private fun connectWithChecks(trigger: Trigger) {
        val auto = trigger == Trigger.AUTO
        if (auto && viewModel.manualDisconnect) {
            Log.i(LOG_TAG, "CONN auto skipped: manual disconnect")
            viewModel.showManualDisconnect()
            return
        }
        val missing = missingPermissions()
        if (missing.isNotEmpty()) {
            if (auto) {
                Log.i(LOG_TAG, "CONN auto skipped: permissions missing")
                showPermissionMissing()
                return
            }
            Log.i(LOG_TAG, "connect: permissions missing: ${missing.joinToString { it.substringAfterLast('.') }}")
            pendingTrigger = trigger
            permissionDialogOpen = true
            permissionLauncher.launch(missing.toTypedArray())
            return
        }
        val adapter = getSystemService(BluetoothManager::class.java)?.adapter
        if (adapter == null) {
            Log.i(LOG_TAG, "connect: no bluetooth adapter (trigger=$trigger)")
            viewModel.showError(ConnectionStatus.noBluetooth())
            return
        }
        if (!adapter.isEnabled) {
            if (auto) {
                Log.i(LOG_TAG, "CONN auto skipped: bluetooth off")
                viewModel.showInfo(ConnectionStatus.bluetoothOffAuto())
                return
            }
            Log.i(LOG_TAG, "connect: bluetooth is off, offering the system dialog (trigger=$trigger)")
            // Not showError for START: that would cancel the pending start before the dialog is answered
            if (trigger == Trigger.START) {
                viewModel.showInfo(ConnectionStatus.bluetoothOffInfo())
            } else {
                viewModel.showError(ConnectionStatus.bluetoothOffError())
            }
            try {
                pendingTrigger = trigger
                enableBluetoothLauncher.launch(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE))
            } catch (e: SecurityException) {
                pendingTrigger = null
                Log.i(LOG_TAG, "bluetooth enable dialog not allowed: ${e.message}")
                viewModel.showError(ConnectionStatus.bluetoothOffUseSettings())
            }
            return
        }
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
            val location = getSystemService(LocationManager::class.java)
            if (location != null && !location.isLocationEnabled) {
                Log.i(LOG_TAG, (if (auto) "CONN auto skipped: " else "connect: ") + "location is off (Android 11)")
                viewModel.showError(ConnectionStatus.locationOff())
                return
            }
        }
        viewModel.connect(auto = auto)
    }

    private fun requiredPermissions(): List<String> =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            listOf(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT)
        } else {
            listOf(Manifest.permission.ACCESS_FINE_LOCATION)
        }

    private fun missingPermissions(): List<String> =
        requiredPermissions().filter { checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED }

    private fun showPermissionMissing() {
        val missing = missingPermissions()
        // After a denial the system shows no dialog any more if the rationale flag is false
        val blocked = missing.any { !shouldShowRequestPermissionRationale(it) }
        val name = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) "„Geräte in der Nähe“" else "„Standort“"
        Log.i(LOG_TAG, "permissions still missing: ${missing.joinToString { it.substringAfterLast('.') }}, blocked=$blocked")
        viewModel.showError(ConnectionStatus.permissionMissing(name, blocked))
    }

    companion object {
        const val LOG_TAG = "Accelerate"

        /** MIME type of the shared measurement (Story 50); also declared in the manifest queries. */
        const val CSV_MIME_TYPE = "text/csv"

        /** Process-wide: companion state lives as long as the app process. */
        private var startLogged = false
    }
}
