package at.wima.accelerate

import android.util.Log
import androidx.annotation.StringRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import at.wima.accelerate.MainActivity.Companion.LOG_TAG
import at.wima.accelerate.chart.AccelChart
import at.wima.accelerate.chart.ChartCursor
import at.wima.accelerate.chart.HintLine
import at.wima.accelerate.chart.YAxis
import at.wima.accelerate.measurement.Curve
import at.wima.accelerate.measurement.JumpDetector
import at.wima.accelerate.measurement.JumpTable
import at.wima.accelerate.measurement.Recording
import at.wima.accelerate.measurement.View
import at.wima.accelerate.measurement.WeightEntry
import at.wima.accelerate.measurement.chartCurves
import at.wima.accelerate.sensor.Attitude
import at.wima.accelerate.sensor.SampleRate
import at.wima.accelerate.sensor.SensorReading
import at.wima.accelerate.sensor.StatsSnapshot
import at.wima.accelerate.ui.ChoiceToggle
import at.wima.accelerate.ui.CurveToggle
import at.wima.accelerate.ui.CurvesHeading
import at.wima.accelerate.ui.CutText
import at.wima.accelerate.ui.PrimaryButton
import at.wima.accelerate.ui.ProfileButton
import at.wima.accelerate.ui.InfoTooltip
import at.wima.accelerate.ui.SecondaryButton
import at.wima.accelerate.ui.NumberPadKey
import at.wima.accelerate.ui.ShareButton
import at.wima.accelerate.ui.StatusBlock
import at.wima.accelerate.ui.WeightButton
import at.wima.accelerate.ui.theme.Anthracite
import at.wima.accelerate.ui.theme.Divider
import at.wima.accelerate.ui.theme.Muted
import at.wima.accelerate.ui.theme.Scrim
import at.wima.accelerate.ui.theme.SurfaceWhite
import at.wima.accelerate.ui.theme.TextSecondary
import at.wima.accelerate.ui.theme.color
import java.util.Locale

private val DE = Locale.GERMANY

/** Width of the right bar (Story 58: stays 200 dp, D1 not approved). */
private val SIDE_BAR_WIDTH = 200.dp

/** Gap around the dotted leader and its minimum width in one line ("Rohwerte"). */
private val LEADER_GAP = 2.dp
private val MIN_LEADER = 8.dp

/** Dotted leader between label and value; cut to the free width. */
private val LEADER = ".".repeat(80)

private const val NO_VALUE = "–"

/** Rate toggles per row in "Rohwerte" (Story 47, F3). */
private const val RATES_PER_ROW = 3

/** Visible rows of the jump table in "Reaktivsprung" (Story 53, A3, addendum 3: more rows scroll inside). */
private const val JUMP_ROWS = 5

/**
 * Addendum 1 (Story 47): line height 16 -> 14 sp and no extra gap between the lines of the three columns, so the
 * statistics column fits without scrolling; every line is 14 sp high, single or wrapped.
 */
private val MonoStyle = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 12.sp, lineHeight = 14.sp)
private val MonoBold = MonoStyle.copy(fontWeight = FontWeight.Bold)

/** Message line, kind error or hint: same style as the status title. */
private val MessageErrorStyle = TextStyle(fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold)

private fun g(v: Double) = String.format(DE, "%+.2f g", v)
private fun d1(v: Double?) = if (v == null) NO_VALUE else String.format(DE, "%.1f", v)
private fun d2(v: Double?) = if (v == null) NO_VALUE else String.format(DE, "%.2f", v)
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
    val onToggleCurve: (Curve) -> Unit,
    val onZoom: (Double, Double) -> Unit,
    val onPan: (Double) -> Unit,
    val onResetView: () -> Unit,
    val onCursorSet: (Double) -> Unit,
    val onCursorMove: (Double) -> Unit,
    val onCursorDragEnd: () -> Unit,
    val onCursorHide: () -> Unit,
    val onSelectView: (View) -> Unit,
    val onSelectRate: (SampleRate) -> Unit,
    val onShare: () -> Unit,
    /** Story 72: weight of the barbell and its number pad. */
    val onOpenWeight: () -> Unit,
    val onWeightKey: (Char) -> Unit,
    val onConfirmWeight: () -> Unit,
    val onCancelWeight: () -> Unit,
)

/** Landscape layout: chart (large) on the left, narrow bar with status and buttons on the right. */
@Composable
fun SensorScreen(ui: UiState, recording: Recording?, versionLabel: String, actions: ScreenActions) {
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
                Header(ui, versionLabel, actions)
                // Story 72: the number pad covers the chart area below the header
                Box(modifier = Modifier.fillMaxSize()) {
                    when (ui.view) {
                        View.DEFAULT, View.BARBELL, View.JUMP -> AccelChart(
                            recording = recording,
                            version = ui.chartVersion,
                            visible = ui.visible,
                            viewport = ui.viewport,
                            // Story 53, addendum 5: room for the drop phase (h0) above lower jumps
                            yRange = if (ui.view == View.JUMP && ui.jumps.isNotEmpty()) {
                                ui.yRange.union(YAxis.forData(0.0, JumpDetector.JUMP_DROP_HEIGHT_CM))
                            } else {
                                ui.yRange
                            },
                            yTitle = stringResource(
                                when (ui.view) {
                                    // Story 72: title of the selected curve (v or P)
                                    View.BARBELL -> if (Curve.P in ui.visible) R.string.axis_power else R.string.axis_velocity
                                    View.JUMP -> R.string.axis_distance
                                    else -> R.string.axis_acceleration
                                },
                            ),
                            xTitle = stringResource(R.string.axis_time),
                            // Story 72: no zoom, pan or value line while the number pad is open
                            gesturesEnabled = !ui.measuring && recording?.durationS() != null && ui.weightEntry == null,
                            onZoom = actions.onZoom,
                            onPan = actions.onPan,
                            onReset = actions.onResetView,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(start = 8.dp, top = 4.dp, end = 8.dp, bottom = 8.dp),
                            // Story 53, addendum 5: indicated drop from the box before each first landing
                            hints = if (ui.view == View.JUMP) {
                                ui.jumps.map { HintLine(Curve.S, JumpDetector.dropPhase(it.landing1S)) }
                            } else {
                                emptyList()
                            },
                            cursorS = ui.cursorS,
                            cursorRows = cursorRows(ui, recording),
                            onCursorSet = actions.onCursorSet,
                            onCursorMove = actions.onCursorMove,
                            onCursorDragEnd = actions.onCursorDragEnd,
                            onCursorHide = actions.onCursorHide,
                        )
                        View.RAW -> RawValuesView(ui, Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 8.dp))
                    }
                    val entry = ui.weightEntry
                    if (ui.view == View.BARBELL && entry != null) NumberPad(entry, actions)
                }
            }
            val step = ui.calibrationStep
            if (step != null) {
                Card(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .widthIn(max = 520.dp)
                        .padding(16.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = SurfaceWhite, contentColor = Anthracite),
                    elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(step, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                        SecondaryButton(stringResource(R.string.button_cancel), actions.onCancelCalibration)
                    }
                }
            }
        }
        SideBar(ui, actions)
    }
}

/** Story 63: rows of the value box; empty without a line or a stopped curve. Names as on the curve toggles. */
@Composable
private fun cursorRows(ui: UiState, recording: Recording?): List<ChartCursor.Row> {
    val names = ui.view.chartCurves.associateWith { stringResource(it.buttonLabel) }
    val t = ui.cursorS ?: return emptyList()
    val rec = recording ?: return emptyList()
    val rate = rec.rateHz() ?: return emptyList()
    if (ui.measuring || rec.size == 0) return emptyList()
    return ChartCursor.rows(t, rec, rate, ui.visible, ui.view, ui.jumps, names)
}

/** Header (all views): profile button, message line (one line, "…"), logo (tooltip with name and version). */
@Composable
private fun Header(ui: UiState, versionLabel: String, actions: ScreenActions) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 8.dp, top = 4.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Locked (visible, not usable) while measuring, calibrating or starting
        val locked = ui.measuring || ui.calibrationRunning || ui.startPending
        ProfileButton(current = ui.view, enabled = !locked, onSelect = actions.onSelectView)
        Spacer(modifier = Modifier.width(8.dp))
        // Story 58, addenda 3 and 4: info grey 13 sp; error or hint like the status title (15 sp, semi-bold, dark)
        val error = ui.message?.kind == MessageKind.ERROR
        CutText(
            text = ui.message?.text ?: "",
            style = if (error) MessageErrorStyle else MaterialTheme.typography.bodySmall,
            color = if (error) Anthracite else TextSecondary,
            modifier = Modifier.weight(1f),
        )
        Spacer(modifier = Modifier.width(8.dp))
        val about = stringResource(R.string.about_app, versionLabel)
        InfoTooltip(text = about) {
            Image(
                painter = painterResource(R.drawable.ic_logo_small),
                contentDescription = about,
                modifier = Modifier.size(26.dp),
            )
        }
    }
}

/** View "Rohwerte": last raw values, values calculated from them, statistics. Monospace, dotted leaders, no cards. */
@Composable
private fun RawValuesView(ui: UiState, modifier: Modifier) {
    Row(
        modifier = modifier.verticalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        val r = ui.lastReading
        Column(modifier = Modifier.weight(1f)) {
            Text(stringResource(R.string.raw_heading_sensor), style = MonoBold, color = Anthracite)
            RawLines(r)
        }
        Column(modifier = Modifier.weight(1.1f)) {
            Text(stringResource(R.string.raw_heading_calculated), style = MonoBold, color = Anthracite)
            CalculatedLines(r)
        }
        // The statistics have the longest labels and values
        Column(modifier = Modifier.weight(1.3f)) {
            StatisticsLines(ui)
        }
    }
}

@Composable
private fun RawLines(r: SensorReading?) {
    val s = r?.sample
    ValueLine(R.string.raw_ax, if (s == null) NO_VALUE else g(s.ax))
    ValueLine(R.string.raw_ay, if (s == null) NO_VALUE else g(s.ay))
    ValueLine(R.string.raw_az, if (s == null) NO_VALUE else g(s.az))
    ValueLine(R.string.raw_wx, if (r == null) NO_VALUE else dps(r.wx))
    ValueLine(R.string.raw_wy, if (r == null) NO_VALUE else dps(r.wy))
    ValueLine(R.string.raw_wz, if (r == null) NO_VALUE else dps(r.wz))
    ValueLine(R.string.raw_roll, if (r == null) NO_VALUE else deg(r.roll))
    ValueLine(R.string.raw_pitch, if (r == null) NO_VALUE else deg(r.pitch))
    ValueLine(R.string.raw_yaw, if (r == null) NO_VALUE else deg(r.yaw))
}

@Composable
private fun CalculatedLines(r: SensorReading?) {
    if (r == null) {
        ValueLine(R.string.raw_vertical, NO_VALUE)
        ValueLine(R.string.raw_horizontal, NO_VALUE)
        ValueLine(R.string.raw_ares, NO_VALUE)
        return
    }
    val (vertical, horizontal) = Attitude.of(r)
    ValueLine(R.string.raw_vertical, g(vertical), bold = true)
    ValueLine(R.string.raw_horizontal, String.format(DE, "%.2f g", horizontal), bold = true)
    ValueLine(R.string.raw_ares, String.format(DE, "%.2f g", r.sample.aRes))
}

@Composable
private fun SideBar(ui: UiState, actions: ScreenActions) {
    val scroll = rememberScrollState()
    // Story 56: the bar must fit without scrolling; scrolling is only a safety net and is logged
    LaunchedEffect(scroll.maxValue) {
        if (scroll.maxValue > 0) Log.i(LOG_TAG, "UI side bar does not fit, scrolls by ${scroll.maxValue} px")
    }
    BoxWithConstraints(
        modifier = Modifier
            .width(SIDE_BAR_WIDTH)
            .fillMaxHeight()
            .background(SurfaceWhite)
            .drawBehind { drawLine(Divider, Offset(0f, 0f), Offset(0f, size.height), strokeWidth = 1.dp.toPx()) },
    ) {
        val minHeight = maxHeight
        CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides 44.dp) {
            Column(
                modifier = Modifier
                    .verticalScroll(scroll)
                    .heightIn(min = minHeight)
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                SideBarContent(ui, actions)
            }
        }
    }
}

@Composable
private fun ColumnScope.SideBarContent(ui: UiState, actions: ScreenActions) {
    val full = Modifier.fillMaxWidth()
    StatusBlock(ui.status)
    if (ui.view == View.DEFAULT) {
        CutText(ui.calibrationStatus, MaterialTheme.typography.bodySmall, TextSecondary, full)
    }

    if (ui.view != View.RAW) {
        // Story 50, F2: always "Start" / "Stopp"; while the start waits for the connection the status above shows it
        val startText = if (ui.measuring) R.string.button_stop else R.string.button_start
        Row(modifier = full, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            PrimaryButton(
                stringResource(startText),
                actions.onStartStop,
                // Story 53, A1: no start while rate and bandwidth of the view are being written
                enabled = !ui.calibrationRunning && !ui.startPending && !(ui.rateChangeRunning && !ui.measuring),
                modifier = Modifier.weight(1f),
            )
            ShareButton(
                onClick = actions.onShare,
                enabled = ui.shareAvailable && !ui.measuring && !ui.shareRunning && ui.shareRequest == null,
            )
        }
    }
    // Addendum 1: in Default and Hanteltraining no button while connected; "Rohwerte" as before
    if (ui.view == View.RAW || ui.phase != Phase.CONNECTED) {
        if (ui.phase == Phase.IDLE) {
            SecondaryButton(stringResource(R.string.button_connect), actions.onConnect, modifier = full)
        } else {
            SecondaryButton(stringResource(R.string.button_disconnect), actions.onDisconnect, modifier = full)
        }
    }
    if (ui.view == View.DEFAULT) {
        SecondaryButton(
            stringResource(R.string.button_calibrate),
            actions.onCalibrate,
            enabled = ui.phase == Phase.CONNECTED && !ui.calibrationRunning && !ui.measuring && !ui.startPending,
            modifier = full,
        )
    }
    if (ui.view == View.RAW) RateSelection(ui, actions)
    if (ui.view == View.JUMP) JumpList(ui.jumps)
    val curves = ui.view.chartCurves
    if (curves.isEmpty()) return
    // Flexible space: the toggles sit at the bottom of the bar
    Spacer(modifier = Modifier.weight(1f))
    if (ui.view == View.BARBELL) {
        // Story 72: weight block in the middle of the free space
        WeightBlock(ui, actions)
        Spacer(modifier = Modifier.weight(1f))
    }
    CurvesHeading(
        stringResource(
            when (ui.view) {
                // Story 72: heading of the selected curve (v or P)
                View.BARBELL -> if (Curve.P in ui.visible) R.string.curves_heading_power else R.string.curves_heading_velocity
                View.JUMP -> R.string.curves_heading_distance
                else -> R.string.curves_heading_acceleration
            },
        ),
    )
    // Addendum 1: Default in two rows (X Y Z, then XYZ over the full width); Hanteltraining one row (v P, Story 72)
    val rows = if (ui.view == View.DEFAULT) listOf(curves.filter { it != Curve.ARES }, listOf(Curve.ARES)) else listOf(curves)
    // Story 51: the only curve of a view is always shown; its button is fixed (checked, no reaction)
    val fixed = curves.size == 1
    for (row in rows) {
        Row(modifier = full, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            for (curve in row) {
                CurveToggle(
                    label = stringResource(curve.buttonLabel),
                    color = curve.color(),
                    checked = fixed || curve in ui.visible,
                    onToggle = if (fixed) null else ({ actions.onToggleCurve(curve) }),
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

/** Story 72: "Gewicht der Hantel" and the weight button; locked while measuring or starting. */
@Composable
private fun WeightBlock(ui: UiState, actions: ScreenActions) {
    Text(
        stringResource(R.string.weight_heading),
        fontSize = 13.sp,
        color = TextSecondary,
        maxLines = 1,
        modifier = Modifier.fillMaxWidth().padding(bottom = 2.dp),
    )
    WeightButton(
        text = stringResource(R.string.weight_value, ui.weight.text()),
        onClick = actions.onOpenWeight,
        enabled = !ui.measuring && !ui.startPending,
        modifier = Modifier.fillMaxWidth(),
    )
}

/** Rows of the number pad (Story 72). */
private val PAD_ROWS = listOf("789", "456", "123", ",0" + SensorViewModel.KEY_BACKSPACE)

/**
 * Story 72: number pad over the chart. The cover takes every pointer event (a tap beside the card does nothing, F4),
 * so nothing reaches the chart.
 */
@Composable
private fun NumberPad(entry: WeightEntry, actions: ScreenActions) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Scrim)
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) awaitPointerEvent().changes.forEach { it.consume() }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Card(
            modifier = Modifier.width(300.dp),
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = SurfaceWhite, contentColor = Anthracite),
            elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
        ) {
            CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides 44.dp) {
                Row(modifier = Modifier.padding(10.dp).height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        for (row in PAD_ROWS) {
                            Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                for (key in row) {
                                    val back = key == SensorViewModel.KEY_BACKSPACE
                                    NumberPadKey(
                                        label = if (back) stringResource(R.string.key_backspace_symbol) else key.toString(),
                                        onClick = { actions.onWeightKey(key) },
                                        description = if (back) stringResource(R.string.key_backspace) else null,
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }
                        }
                    }
                    Column(modifier = Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(stringResource(R.string.weight_heading), fontSize = 13.sp, color = TextSecondary, maxLines = 1)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(44.dp)
                                .border(2.dp, Anthracite, RoundedCornerShape(10.dp))
                                .padding(horizontal = 10.dp),
                            contentAlignment = Alignment.CenterStart,
                        ) {
                            Text(
                                stringResource(R.string.weight_value, entry.text),
                                fontSize = 19.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                        Spacer(modifier = Modifier.weight(1f))
                        PrimaryButton(stringResource(R.string.button_apply), actions.onConfirmWeight, enabled = true, modifier = Modifier.fillMaxWidth())
                        SecondaryButton(stringResource(R.string.button_cancel), actions.onCancelWeight, modifier = Modifier.fillMaxWidth())
                    }
                }
            }
        }
    }
}

/**
 * Story 53, addenda 2 and 3: table of all jumps, newest on top. Head in two lines (name, unit) stays; the rows
 * scroll inside an area of [JUMP_ROWS] lines (the rest of the bar does not move). A new jump, the stop and a restore
 * bring the list back to the top. Nothing before the first jump.
 */
@Composable
private fun JumpList(jumps: List<JumpDetector.Jump>) {
    if (jumps.isEmpty()) return
    Spacer(modifier = Modifier.height(8.dp))
    JumpRow(listOf("Nr", "Kontakt", "Flug", "Höhe"), MonoBold)
    JumpRow(listOf("", "[ms]", "[ms]", "[cm]"), MonoStyle)
    Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(Divider))
    val scroll = rememberScrollState()
    // New list (live jump, recompute after stop or restore): newest on top again
    LaunchedEffect(jumps.size, jumps.last()) { scroll.scrollTo(0) }
    val areaHeight = with(LocalDensity.current) { (MonoStyle.lineHeight * JUMP_ROWS).toDp() }
    Column(modifier = Modifier.fillMaxWidth().height(areaHeight).verticalScroll(scroll)) {
        for (row in JumpTable.rows(jumps)) {
            JumpRow(listOf(row.nr, row.contactMs, row.flightMs, row.heightCm), MonoStyle)
        }
    }
}

/** Column weights of the jump table: Nr, Kontakt, Flug, Höhe. */
private val JUMP_COLUMNS = floatArrayOf(0.6f, 1.2f, 1.0f, 1.0f)

@Composable
private fun JumpRow(cells: List<String>, style: TextStyle) {
    Row(modifier = Modifier.fillMaxWidth()) {
        for ((k, text) in cells.withIndex()) {
            Text(
                text, style = style, color = Anthracite, maxLines = 1, softWrap = false,
                textAlign = TextAlign.End, modifier = Modifier.weight(JUMP_COLUMNS[k]),
            )
        }
    }
}

/** Story 47: choice of the sample rate in "Rohwerte", two rows of at most 3; locked while it must not change (R1). */
@Composable
private fun RateSelection(ui: UiState, actions: ScreenActions) {
    val locked = ui.measuring || ui.calibrationRunning || ui.startPending || ui.phase == Phase.CONNECTING ||
        ui.rateChangeRunning
    Spacer(modifier = Modifier.height(8.dp))
    CurvesHeading(stringResource(R.string.rate_heading))
    for (row in SampleRate.entries.chunked(RATES_PER_ROW)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            for (rate in row) {
                ChoiceToggle(
                    label = stringResource(R.string.rate_hz, rate.hz),
                    selected = rate == ui.rate,
                    enabled = !locked,
                    onClick = { actions.onSelectRate(rate) },
                    modifier = Modifier.weight(1f),
                )
            }
            // Keep the width of a full row in a shorter last row
            repeat(RATES_PER_ROW - row.size) { Spacer(modifier = Modifier.weight(1f)) }
        }
    }
}

/** "50 Hz", "50 Hz …" while setting, or with the reason when the sensor did not confirm it (R6). */
@Composable
private fun rateText(ui: UiState): String {
    val hz = ui.rate.hz
    return when (val s = ui.rateState) {
        RateState.NotConnected, RateState.Confirmed -> stringResource(R.string.rate_hz, hz)
        RateState.Pending -> stringResource(R.string.rate_pending, hz)
        RateState.NotConfirmed -> stringResource(R.string.rate_not_confirmed, hz)
        is RateState.NotTaken -> {
            val sensor = SampleRate.fromRegister(s.sensorRegister)?.let { stringResource(R.string.rate_hz, it.hz) }
                ?: stringResource(R.string.rate_register, s.sensorRegister)
            stringResource(R.string.rate_not_taken, hz, sensor)
        }
    }
}

/** Age of the last value, statistics since connecting and disconnects (view "Rohwerte", formerly "Details"). */
@Composable
private fun StatisticsLines(ui: UiState) {
    Column {
        val stats = ui.stats
        if (ui.phase == Phase.CONNECTED && stats != null) {
            val age = stats.lastSampleAgeNanos
            Text(
                if (age == null) {
                    stringResource(R.string.raw_no_value_since, d1(stats.durationNanos / 1e9))
                } else {
                    stringResource(R.string.raw_last_value_ago, d1(age / 1e9))
                },
                style = MonoStyle,
                color = TextSecondary,
            )
        }
        Text(stringResource(R.string.raw_heading_statistics), style = MonoBold, color = Anthracite)
        ValueLine(R.string.rate_selected, rateText(ui), bold = ui.rateState is RateState.NotTaken || ui.rateState == RateState.NotConfirmed)
        // Story 53: 0x1F as read back last (display only)
        ValueLine(R.string.raw_bandwidth, ui.bandwidthRead?.let { String.format(Locale.ROOT, "0x%02X", it) } ?: NO_VALUE)
        if (stats == null) {
            Text(NO_VALUE, style = MonoStyle, color = Anthracite)
        } else {
            StatsLines(stats)
        }
        ValueLine(R.string.raw_disconnects, ui.disconnects.toString())
    }
}

@Composable
private fun StatsLines(s: StatsSnapshot) {
    ValueLine(R.string.raw_duration, duration(s.durationNanos))
    ValueLine(R.string.raw_samples, s.samples.toString())
    ValueLine(R.string.raw_rate_last_second, "${d1(s.rateLastSecondHz)} Hz")
    ValueLine(R.string.raw_rate_total, "${d2(s.rateAverageHz)} Hz")
    ValueLine(
        R.string.raw_interval,
        "${d1(s.intervalMinMs)} / ${d1(s.intervalMeanMs)} / ${d1(s.intervalMaxMs)} ms",
    )
    ValueLine(R.string.raw_gaps, s.gaps.toString())
    ValueLine(R.string.raw_rejected, s.rejectedTotal.toString())
}

/**
 * "ax ........... +0,01 g": label, dotted leader, value in one line. When label and value do not fit in one line,
 * the label takes the full width (wrapping) and leader and value follow in the next line; the value never wraps.
 */
@Composable
private fun ValueLine(@StringRes label: Int, value: String, bold: Boolean = false) {
    Layout(
        content = {
            Text(stringResource(label), style = MonoStyle, color = Anthracite)
            Text(LEADER, style = MonoStyle, color = Muted, maxLines = 1, softWrap = false, overflow = TextOverflow.Clip)
            Text(value, style = if (bold) MonoBold else MonoStyle, color = Anthracite, maxLines = 1, softWrap = false)
        },
        modifier = Modifier.fillMaxWidth(),
    ) { measurables, constraints ->
        val width = constraints.maxWidth
        val gap = LEADER_GAP.roundToPx()
        val minLeader = MIN_LEADER.roundToPx()
        val valueP = measurables[2].measure(Constraints(maxWidth = width))
        val oneLine = measurables[0].maxIntrinsicWidth(constraints.maxHeight) <= width - valueP.width - minLeader
        val labelP = measurables[0].measure(
            Constraints(maxWidth = if (oneLine) width - valueP.width - minLeader else width),
        )
        val leaderStart = if (oneLine) labelP.width + gap else 0
        val leaderWidth = (width - valueP.width - gap - leaderStart).coerceAtLeast(0)
        val leaderP = measurables[1].measure(Constraints.fixed(leaderWidth, valueP.height))
        // Leader and value sit on the last line (bottom), in both cases
        val height = if (oneLine) maxOf(labelP.height, valueP.height) else labelP.height + valueP.height
        layout(width, height) {
            labelP.place(0, 0)
            leaderP.place(leaderStart, height - leaderP.height)
            valueP.place(width - valueP.width, height - valueP.height)
        }
    }
}
