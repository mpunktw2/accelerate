package at.wima.accelerate

import android.Manifest
import android.app.Activity
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.content.Intent
import android.content.pm.PackageManager
import android.location.LocationManager
import android.os.Build
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.fillMaxSize
import androidx.lifecycle.ViewModelProvider

class MainActivity : ComponentActivity() {

    private lateinit var viewModel: SensorViewModel

    /** True when the permission dialog was opened by "Verbinden" (connect after granting). */
    private var connectAfterPermission = false

    private val permissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
            for ((permission, granted) in result) {
                Log.i(LOG_TAG, "PERMISSION ${permission.substringAfterLast('.')} granted=$granted")
            }
            val connect = connectAfterPermission
            connectAfterPermission = false
            if (missingPermissions().isNotEmpty()) {
                showPermissionMissing()
                return@registerForActivityResult
            }
            if (connect) onConnectClicked() else viewModel.showInfo("Getrennt")
        }

    private val enableBluetoothLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            val enabled = result.resultCode == Activity.RESULT_OK
            Log.i(LOG_TAG, "bluetooth enable dialog result: enabled=$enabled")
            if (enabled) {
                viewModel.showInfo("Getrennt (Bluetooth eingeschaltet – bitte „Verbinden“ tippen)")
            } else {
                viewModel.showError("Bluetooth ist aus – Einschalten abgelehnt")
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // onCreate also runs on every rotation; log the start only once per process
        if (!startLogged) {
            startLogged = true
            Log.i(LOG_TAG, "App started, version ${BuildConfig.VERSION_NAME}, SDK ${Build.VERSION.SDK_INT}")
        }
        viewModel = ViewModelProvider(this)[SensorViewModel::class.java]

        // First start: ask for the Bluetooth permissions right away (not again after rotation)
        if (savedInstanceState == null) {
            val missing = missingPermissions()
            if (missing.isNotEmpty()) {
                Log.i(LOG_TAG, "permissions missing at start: ${missing.joinToString { it.substringAfterLast('.') }}")
                permissionLauncher.launch(missing.toTypedArray())
            }
        }

        setContent {
            MaterialTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    SensorScreen(
                        ui = viewModel.ui,
                        versionName = BuildConfig.VERSION_NAME,
                        onConnect = ::onConnectClicked,
                        onDisconnect = viewModel::disconnectByUser,
                        onCalibrate = viewModel::startCalibration,
                        onCancelCalibration = viewModel::cancelCalibration,
                        onClearCalibration = viewModel::clearCalibration,
                    )
                }
            }
        }
    }

    override fun onStop() {
        super.onStop()
        // Rotation also stops the activity; only a real background/exit ends the connection
        if (!isChangingConfigurations) {
            viewModel.onAppBackground()
        }
    }

    /** Checks permissions, Bluetooth and (Android 11) location, then connects. */
    private fun onConnectClicked() {
        val missing = missingPermissions()
        if (missing.isNotEmpty()) {
            Log.i(LOG_TAG, "connect: permissions missing: ${missing.joinToString { it.substringAfterLast('.') }}")
            connectAfterPermission = true
            permissionLauncher.launch(missing.toTypedArray())
            return
        }
        val adapter = getSystemService(BluetoothManager::class.java)?.adapter
        if (adapter == null) {
            Log.i(LOG_TAG, "connect: no bluetooth adapter")
            viewModel.showError("Kein Bluetooth auf diesem Gerät")
            return
        }
        if (!adapter.isEnabled) {
            Log.i(LOG_TAG, "connect: bluetooth is off, offering the system dialog")
            viewModel.showError("Bluetooth ist aus")
            try {
                enableBluetoothLauncher.launch(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE))
            } catch (e: SecurityException) {
                Log.i(LOG_TAG, "bluetooth enable dialog not allowed: ${e.message}")
                viewModel.showError("Bluetooth ist aus – bitte in den Einstellungen einschalten")
            }
            return
        }
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
            val location = getSystemService(LocationManager::class.java)
            if (location != null && !location.isLocationEnabled) {
                Log.i(LOG_TAG, "connect: location is off (needed for BLE scan on Android 11)")
                viewModel.showError("Standort ist aus – unter Android 11 für die Bluetooth-Suche nötig")
                return
            }
        }
        viewModel.connect()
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
        val text = if (blocked) {
            "Berechtigung $name fehlt – bitte in den App-Einstellungen erlauben"
        } else {
            "Berechtigung $name fehlt – bei „Verbinden“ bitte zulassen"
        }
        Log.i(LOG_TAG, "permissions still missing: ${missing.joinToString { it.substringAfterLast('.') }}, blocked=$blocked")
        viewModel.showError(text)
    }

    companion object {
        const val LOG_TAG = "Accelerate"

        /** Process-wide: companion state lives as long as the app process. */
        private var startLogged = false
    }
}
