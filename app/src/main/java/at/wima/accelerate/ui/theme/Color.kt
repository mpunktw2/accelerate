package at.wima.accelerate.ui.theme

import androidx.compose.ui.graphics.Color
import at.wima.accelerate.measurement.Curve

// Colours of the design "Tartan" (claude/story58_3_briefing.md, section "Richtlinie"). The only place for colours.

val TartanOrange = Color(0xFFC2410C)
val Anthracite = Color(0xFF1F2933)
val TextSecondary = Color(0xFF52606D)
val Background = Color(0xFFFAF7F5)
val SurfaceWhite = Color(0xFFFFFFFF)
val Divider = Color(0xFFEFE6E0)
val ToggleOffBorder = Color(0xFFDDD0C7)
val Muted = Color(0xFFA39185)
val DisabledBackground = Color(0xFFF5EFEB)
val DisabledText = Color(0xFFA39185)
val StatusError = Color(0xFFB91C1C)
val StatusConnected = Color(0xFF2B8A3E)
val StatusIdle = Color(0xFFA39185)
val MenuActiveBackground = Color(0xFFFBEFE8)

// Chart
val ChartGrid = Color(0xFFEFE6E0)
val ChartZeroLine = Color(0xFFA39185)
val ChartLabel = Color(0xFF52606D)

/** Story 72: power curve P (Hanteltraining); change here only. */
val PowerGreen = Color(0xFF2B8A3E)

/** Story 72: cover over the chart behind the number pad (anthracite, 28 %). */
val Scrim = Color(0x471F2933)

/** Curve colours (fixed, used nowhere else): X orange, Y green, Z blue, XYZ anthracite; v (Hanteltraining) blue, P green. */
fun Curve.color(): Color = when (this) {
    Curve.AX -> Color(0xFFC2410C)
    Curve.AY -> Color(0xFF2B8A3E)
    Curve.AZ -> Color(0xFF1D4ED8)
    Curve.ARES -> Color(0xFF1F2933)
    Curve.V -> Color(0xFF1D4ED8)
    Curve.F -> Color(0xFF1D4ED8) // Hanteltraining specific force: not drawn (Story 72)
    Curve.P -> PowerGreen
    Curve.AABS -> Color(0xFF1F2933) // Reaktivsprung |a|: not drawn (Story 53, addendum 1)
    Curve.S -> Color(0xFF1D4ED8) // Reaktivsprung distance: like Z
}
