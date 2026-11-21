package at.wima.accelerate.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val TartanColors = lightColorScheme(
    primary = TartanOrange,
    onPrimary = SurfaceWhite,
    secondary = Anthracite,
    onSecondary = SurfaceWhite,
    background = Background,
    onBackground = Anthracite,
    surface = SurfaceWhite,
    onSurface = Anthracite,
    surfaceVariant = Background,
    onSurfaceVariant = TextSecondary,
    surfaceContainer = SurfaceWhite,
    outline = Anthracite,
    outlineVariant = Divider,
)

private val TartanShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(14.dp),
)

/** Theme "Tartan": always light, no dynamic colour, no dark mode. */
@Composable
fun AccelerateTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = TartanColors, typography = AppTypography, shapes = TartanShapes, content = content)
}
