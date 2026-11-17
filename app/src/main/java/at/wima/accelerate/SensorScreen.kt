package at.wima.accelerate

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import at.wima.accelerate.sensor.StatsSnapshot
import java.util.Locale

private val DE = Locale.GERMANY

private fun g(v: Double) = String.format(DE, "%+.2f g", v)
private fun d1(v: Double?) = if (v == null) "–" else String.format(DE, "%.1f", v)
private fun d2(v: Double?) = if (v == null) "–" else String.format(DE, "%.2f", v)

private fun duration(nanos: Long): String {
    val totalSeconds = nanos / 1_000_000_000L
    return String.format(DE, "%d:%02d min", totalSeconds / 60, totalSeconds % 60)
}

@Composable
fun SensorScreen(
    ui: UiState,
    versionName: String,
    onConnect: () -> Unit,
    onDisconnect: () -> Unit,
    onCalibrate: () -> Unit,
    onCancelCalibration: () -> Unit,
    onClearCalibration: () -> Unit,
) {
    // Keep the screen on while connecting or connected
    val view = LocalView.current
    val keepOn = ui.phase != Phase.IDLE
    DisposableEffect(keepOn) {
        view.keepScreenOn = keepOn
        onDispose { view.keepScreenOn = false }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(text = ui.statusText, style = MaterialTheme.typography.titleLarge)

        Row(modifier = Modifier.fillMaxWidth()) {
            Button(onClick = onConnect, enabled = ui.phase == Phase.IDLE) { Text("Verbinden") }
            Spacer(modifier = Modifier.width(12.dp))
            OutlinedButton(onClick = onDisconnect, enabled = ui.phase != Phase.IDLE) { Text("Trennen") }
        }

        Spacer(modifier = Modifier.height(8.dp))
        val sample = ui.lastSample
        if (sample == null) {
            ValueLine("ax / ay / az", "–")
            ValueLine("aRes", "–")
        } else {
            ValueLine("ax", g(sample.ax))
            ValueLine("ay", g(sample.ay))
            ValueLine("az", g(sample.az))
            ValueLine("aRes", String.format(DE, "%.2f g", sample.aRes), bold = true)
        }

        val stats = ui.stats
        if (ui.phase == Phase.CONNECTED && stats != null) {
            val age = stats.lastSampleAgeNanos
            Text(
                if (age == null) {
                    "Noch kein Messwert seit ${d1(stats.durationNanos / 1e9)} s"
                } else {
                    "Letzter Messwert vor ${d1(age / 1e9)} s"
                },
            )
        }

        Spacer(modifier = Modifier.height(8.dp))
        CalibrationBlock(ui, onCalibrate, onCancelCalibration, onClearCalibration)

        Spacer(modifier = Modifier.height(8.dp))
        Text("Statistik seit dem Verbinden", style = MaterialTheme.typography.titleMedium)
        if (stats == null) {
            Text("–")
        } else {
            StatsLines(stats)
        }
        ValueLine("Verbindungsabbrüche seit App-Start", ui.disconnects.toString())

        Spacer(modifier = Modifier.height(16.dp))
        Text("Accelerate $versionName", style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun CalibrationBlock(
    ui: UiState,
    onCalibrate: () -> Unit,
    onCancel: () -> Unit,
    onClear: () -> Unit,
) {
    Text(ui.calibrationStatus, style = MaterialTheme.typography.titleMedium)
    val step = ui.calibrationStep
    if (step != null) {
        Text(step, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
    }
    val message = ui.calibrationMessage
    if (message != null) {
        Text(message)
    }
    Row(modifier = Modifier.fillMaxWidth()) {
        Button(
            onClick = onCalibrate,
            enabled = ui.phase == Phase.CONNECTED && !ui.calibrationRunning,
        ) { Text("Kalibrieren") }
        Spacer(modifier = Modifier.width(12.dp))
        OutlinedButton(onClick = onCancel, enabled = ui.calibrationRunning) { Text("Abbrechen") }
    }
    OutlinedButton(
        onClick = onClear,
        enabled = ui.calibrated && !ui.calibrationRunning,
    ) { Text("Kalibrierung löschen") }
}

@Composable
private fun StatsLines(s: StatsSnapshot) {
    ValueLine("Dauer", duration(s.durationNanos))
    ValueLine("Messwerte", s.samples.toString())
    ValueLine("Rate letzte Sekunde", "${d1(s.rateLastSecondHz)} Hz")
    ValueLine("Rate gesamt", "${d2(s.rateAverageHz)} Hz")
    ValueLine(
        "Abstand min / Mittel / max",
        "${d1(s.intervalMinMs)} / ${d1(s.intervalMeanMs)} / ${d1(s.intervalMaxMs)} ms",
    )
    ValueLine("Lücken (> 3 × Mittel)", s.gaps.toString())
    ValueLine("Verworfene Blöcke", s.rejectedTotal.toString())
}

@Composable
private fun ValueLine(label: String, value: String, bold: Boolean = false) {
    Row(modifier = Modifier.fillMaxWidth()) {
        Text(text = label, modifier = Modifier.weight(1f))
        Text(
            text = value,
            fontFamily = FontFamily.Monospace,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
        )
    }
}
