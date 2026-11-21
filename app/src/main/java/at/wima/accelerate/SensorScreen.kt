package at.wima.accelerate

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import at.wima.accelerate.chart.AccelChart
import at.wima.accelerate.chart.color
import at.wima.accelerate.measurement.Curve
import at.wima.accelerate.measurement.Recording
import at.wima.accelerate.measurement.View
import at.wima.accelerate.sensor.Attitude
import at.wima.accelerate.sensor.SensorReading
import at.wima.accelerate.sensor.StatsSnapshot
import java.util.Locale

private val DE = Locale.GERMANY

/** Lines of the connection status in the right bar (Story 56). */
private const val STATUS_LINES = 2

private fun g(v: Double) = String.format(DE, "%+.2f g", v)
private fun d1(v: Double?) = if (v == null) "–" else String.format(DE, "%.1f", v)
private fun d2(v: Double?) = if (v == null) "–" else String.format(DE, "%.2f", v)
private fun dps(v: Double) = String.format(DE, "%+.1f °/s", v)
private fun deg(v: Double) = String.format(DE, "%+.1f °", v)

private fun duration(nanos: Long): String {
    val totalSeconds = nanos / 1_000_000_000L
    return String.format(DE, "%d:%02d min", totalSeconds / 60, totalSeconds % 60)
}

/** Callbacks of the screen (actions go to the activity or the view model). */
class ScreenActions(
    val onStartStop: () -> Unit,
    val onConnect: () -> Unit,
    val onDisconnect: () -> Unit,
    val onCalibrate: () -> Unit,
    val onCancelCalibration: () -> Unit,
    val onClearCalibration: () -> Unit,
    val onToggleCurve: (Curve) -> Unit,
    val onZoom: (Double, Double) -> Unit,
    val onPan: (Double) -> Unit,
    val onResetView: () -> Unit,
    val onSelectView: (View) -> Unit,
)

/** Landscape layout: chart (large) on the left, narrow bar with status and buttons on the right. */
@Composable
fun SensorScreen(ui: UiState, recording: Recording?, versionName: String, actions: ScreenActions) {
    // Keep the screen on while connecting or connected
    val view = LocalView.current
    val keepOn = ui.phase != Phase.IDLE
    DisposableEffect(keepOn) {
        view.keepScreenOn = keepOn
        onDispose { view.keepScreenOn = false }
    }

    // Android 15+ draws edge-to-edge (targetSdk >= 35): keep the content clear of system bars and camera cutout
    Row(modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(start = 8.dp, top = 4.dp, end = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ViewSelector(ui, actions)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = ui.message ?: "",
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 2,
                        modifier = Modifier.weight(1f),
                    )
                    Text("Accelerate $versionName", style = MaterialTheme.typography.labelSmall)
                }
                when (ui.view) {
                    View.DEFAULT, View.BARBELL -> AccelChart(
                        recording = recording,
                        version = ui.chartVersion,
                        visible = ui.visible,
                        viewport = ui.viewport,
                        yRange = ui.yRange,
                        gesturesEnabled = !ui.measuring && recording?.durationS() != null,
                        onZoom = actions.onZoom,
                        onPan = actions.onPan,
                        onReset = actions.onResetView,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(4.dp),
                    )
                    View.RAW -> RawValuesView(ui, Modifier.fillMaxSize().padding(8.dp))
                }
            }
            val step = ui.calibrationStep
            if (step != null) {
                Card(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .widthIn(max = 520.dp)
                        .padding(16.dp),
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(step, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                        OutlinedButton(onClick = actions.onCancelCalibration) { Text("Abbrechen") }
                    }
                }
            }
        }
        SideBar(ui, actions)
    }
}

/** Selection of the view at the top; locked (visible, not usable) while measuring, calibrating or starting. */
@Composable
private fun ViewSelector(ui: UiState, actions: ScreenActions) {
    var expanded by remember { mutableStateOf(false) }
    val locked = ui.measuring || ui.calibrationRunning || ui.startPending
    Box {
        OutlinedButton(
            onClick = { expanded = true },
            enabled = !locked,
            modifier = Modifier.height(32.dp),
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
        ) { Text("${ui.view.label} ▾") }
        DropdownMenu(expanded = expanded && !locked, onDismissRequest = { expanded = false }) {
            for (v in View.entries) {
                DropdownMenuItem(
                    text = { Text(v.label, fontWeight = if (v == ui.view) FontWeight.Bold else FontWeight.Normal) },
                    onClick = {
                        expanded = false
                        actions.onSelectView(v)
                    },
                )
            }
        }
    }
}

/** View "Rohwerte": last raw values, values calculated from them, statistics. */
@Composable
private fun RawValuesView(ui: UiState, modifier: Modifier) {
    Row(
        modifier = modifier.verticalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        val r = ui.lastReading
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text("Rohwerte vom Sensor", style = MaterialTheme.typography.labelLarge)
            RawLines(r)
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text("Berechnet (aus den Rohwerten)", style = MaterialTheme.typography.labelLarge)
            CalculatedLines(r)
        }
        Column(modifier = Modifier.weight(1f)) {
            StatisticsLines(ui)
        }
    }
}

@Composable
private fun RawLines(r: SensorReading?) {
    val s = r?.sample
    ValueLine("ax", if (s == null) "–" else g(s.ax))
    ValueLine("ay", if (s == null) "–" else g(s.ay))
    ValueLine("az", if (s == null) "–" else g(s.az))
    ValueLine("wx", if (r == null) "–" else dps(r.wx))
    ValueLine("wy", if (r == null) "–" else dps(r.wy))
    ValueLine("wz", if (r == null) "–" else dps(r.wz))
    ValueLine("Roll", if (r == null) "–" else deg(r.roll))
    ValueLine("Pitch", if (r == null) "–" else deg(r.pitch))
    ValueLine("Yaw", if (r == null) "–" else deg(r.yaw))
}

@Composable
private fun CalculatedLines(r: SensorReading?) {
    if (r == null) {
        ValueLine("a vertikal", "–")
        ValueLine("a horizontal", "–")
        ValueLine("aRes", "–")
        return
    }
    val (vertical, horizontal) = Attitude.of(r)
    ValueLine("a vertikal", g(vertical), bold = true)
    ValueLine("a horizontal", String.format(DE, "%.2f g", horizontal), bold = true)
    ValueLine("aRes", String.format(DE, "%.2f g", r.sample.aRes))
}

@Composable
private fun SideBar(ui: UiState, actions: ScreenActions) {
    val small = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
    val buttonModifier = Modifier
        .fillMaxWidth()
        .height(36.dp)
    Column(
        modifier = Modifier
            .width(200.dp)
            .fillMaxHeight()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        // Story 56: fixed height of two lines, cut with "…"; the full text is in the log ("status: …")
        Text(
            ui.statusText,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Bold,
            minLines = STATUS_LINES,
            maxLines = STATUS_LINES,
            overflow = TextOverflow.Ellipsis,
        )
        if (ui.view == View.DEFAULT) Text(ui.calibrationStatus, style = MaterialTheme.typography.bodySmall)
        Spacer(modifier = Modifier.height(2.dp))

        if (ui.view != View.RAW) {
            val startText = when {
                ui.measuring -> "Stopp"
                ui.startPending -> "Start … (verbinde)"
                else -> "Start"
            }
            Button(
                onClick = actions.onStartStop,
                enabled = !ui.calibrationRunning && !ui.startPending,
                modifier = buttonModifier,
                contentPadding = small,
            ) { Text(startText) }
        }
        if (ui.phase == Phase.IDLE) {
            OutlinedButton(onClick = actions.onConnect, modifier = buttonModifier, contentPadding = small) {
                Text("Verbinden")
            }
        } else {
            OutlinedButton(onClick = actions.onDisconnect, modifier = buttonModifier, contentPadding = small) {
                Text("Trennen")
            }
        }
        if (ui.view != View.DEFAULT) {
            if (ui.view == View.BARBELL) {
                CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides 36.dp) {
                    CurveCheck(Curve.AV, ui, actions, Modifier.fillMaxWidth())
                    CurveCheck(Curve.AH, ui, actions, Modifier.fillMaxWidth())
                }
            }
            return@Column
        }
        OutlinedButton(
            onClick = actions.onCalibrate,
            enabled = ui.phase == Phase.CONNECTED && !ui.calibrationRunning && !ui.measuring && !ui.startPending,
            modifier = buttonModifier,
            contentPadding = small,
        ) { Text("Kalibrieren") }
        OutlinedButton(
            onClick = actions.onClearCalibration,
            enabled = ui.calibrated && !ui.calibrationRunning && !ui.measuring,
            modifier = buttonModifier,
            contentPadding = small,
        ) { Text("Kalibrierung löschen") }

        // Compact check boxes so the whole bar fits the landscape height
        CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides 36.dp) {
            Row {
                CurveCheck(Curve.AX, ui, actions, Modifier.weight(1f))
                CurveCheck(Curve.AY, ui, actions, Modifier.weight(1f))
            }
            Row {
                CurveCheck(Curve.AZ, ui, actions, Modifier.weight(1f))
                CurveCheck(Curve.ARES, ui, actions, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun CurveCheck(curve: Curve, ui: UiState, actions: ScreenActions, modifier: Modifier) {
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        Checkbox(checked = curve in ui.visible, onCheckedChange = { actions.onToggleCurve(curve) })
        Text(curve.label, color = curve.color(), fontWeight = FontWeight.Bold)
    }
}

/** Age of the last value, statistics since connecting and disconnects (view "Rohwerte", formerly "Details"). */
@Composable
private fun StatisticsLines(ui: UiState) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        val stats = ui.stats
        if (ui.phase == Phase.CONNECTED && stats != null) {
            val age = stats.lastSampleAgeNanos
            Text(
                if (age == null) {
                    "Noch kein Messwert seit ${d1(stats.durationNanos / 1e9)} s"
                } else {
                    "Letzter Messwert vor ${d1(age / 1e9)} s"
                },
                style = MaterialTheme.typography.bodySmall,
            )
        }
        Text("Statistik seit dem Verbinden", style = MaterialTheme.typography.labelLarge)
        if (stats == null) {
            Text("–")
        } else {
            StatsLines(stats)
        }
        ValueLine("Verbindungsabbrüche seit App-Start", ui.disconnects.toString())
    }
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
        Text(text = label, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
        Text(
            text = value,
            fontFamily = FontFamily.Monospace,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
            style = MaterialTheme.typography.bodySmall,
        )
    }
}
