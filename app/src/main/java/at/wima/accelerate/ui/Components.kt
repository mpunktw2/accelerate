package at.wima.accelerate.ui

import android.util.Log
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import at.wima.accelerate.ConnectionStatus
import at.wima.accelerate.MainActivity.Companion.LOG_TAG
import at.wima.accelerate.R
import at.wima.accelerate.StatusKind
import at.wima.accelerate.measurement.View
import at.wima.accelerate.ui.theme.Anthracite
import at.wima.accelerate.ui.theme.DisabledBackground
import at.wima.accelerate.ui.theme.DisabledText
import at.wima.accelerate.ui.theme.MenuActiveBackground
import at.wima.accelerate.ui.theme.StatusConnected
import at.wima.accelerate.ui.theme.StatusError
import at.wima.accelerate.ui.theme.StatusIdle
import at.wima.accelerate.ui.theme.SurfaceWhite
import at.wima.accelerate.ui.theme.TartanOrange
import at.wima.accelerate.ui.theme.TextSecondary
import at.wima.accelerate.ui.theme.ToggleOffBorder

// Building blocks of the design "Tartan" (Story 58). Sizes from the guideline in claude/story58_3_briefing.md.

private val ButtonShape = RoundedCornerShape(12.dp)
private val ButtonPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)

/** Main action (Start/Stopp): orange, white bold 16 sp, 44 dp high (addendum 1). At most one per screen. */
@Composable
fun PrimaryButton(text: String, onClick: () -> Unit, enabled: Boolean, modifier: Modifier = Modifier) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.height(44.dp),
        shape = ButtonShape,
        contentPadding = ButtonPadding,
        colors = ButtonDefaults.buttonColors(
            containerColor = TartanOrange,
            contentColor = SurfaceWhite,
            disabledContainerColor = DisabledBackground,
            disabledContentColor = DisabledText,
        ),
    ) { Text(text, fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis) }
}

/**
 * Story 50, R2: square share button next to Start/Stopp, 44 x 44 dp, styled like a normal action (white, 2 dp
 * anthracite border; disabled grey without border). Content description "Messung teilen".
 */
@Composable
fun ShareButton(onClick: () -> Unit, enabled: Boolean, modifier: Modifier = Modifier) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.size(SHARE_BUTTON_SIZE),
        shape = ButtonShape,
        contentPadding = PaddingValues(0.dp),
        border = if (enabled) BorderStroke(2.dp, Anthracite) else null,
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = SurfaceWhite,
            contentColor = Anthracite,
            disabledContainerColor = DisabledBackground,
            disabledContentColor = DisabledText,
        ),
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_share),
            contentDescription = stringResource(R.string.button_share),
            modifier = Modifier.size(22.dp),
        )
    }
}

/** Width and height of [ShareButton] (same height as Start). */
val SHARE_BUTTON_SIZE = 44.dp

/** Normal action: white, 2 dp anthracite border, semi-bold 14 sp, 40 dp high (addendum 1); disabled without border. */
@Composable
fun SecondaryButton(text: String, onClick: () -> Unit, enabled: Boolean = true, modifier: Modifier = Modifier) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.height(40.dp),
        shape = ButtonShape,
        contentPadding = ButtonPadding,
        border = if (enabled) BorderStroke(2.dp, Anthracite) else null,
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = SurfaceWhite,
            contentColor = Anthracite,
            disabledContainerColor = DisabledBackground,
            disabledContentColor = DisabledText,
        ),
    ) { Text(text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis) }
}

/**
 * Story 72: weight of the barbell, styled like [SecondaryButton] but 44 dp high: value in monospace bold left, pencil
 * right. Disabled grey without border (while measuring).
 */
@Composable
fun WeightButton(text: String, onClick: () -> Unit, enabled: Boolean, modifier: Modifier = Modifier) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.height(44.dp),
        shape = ButtonShape,
        contentPadding = PaddingValues(start = 12.dp, end = 10.dp),
        border = if (enabled) BorderStroke(2.dp, Anthracite) else null,
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = SurfaceWhite,
            contentColor = Anthracite,
            disabledContainerColor = DisabledBackground,
            disabledContentColor = DisabledText,
        ),
    ) {
        Text(
            text,
            fontSize = 19.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.weight(1f),
        )
        Icon(
            painter = painterResource(R.drawable.ic_edit),
            contentDescription = stringResource(R.string.weight_edit),
            modifier = Modifier.size(18.dp),
        )
    }
}

/** Story 72: key of the number pad, white with light border, 44 dp high, monospace semi-bold 20 sp. */
@Composable
fun NumberPadKey(label: String, onClick: () -> Unit, modifier: Modifier = Modifier, description: String? = null) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier
            .height(44.dp)
            .let { if (description == null) it else it.semantics { contentDescription = description } },
        shape = RoundedCornerShape(10.dp),
        contentPadding = PaddingValues(0.dp),
        border = BorderStroke(1.dp, ToggleOffBorder),
        colors = ButtonDefaults.outlinedButtonColors(containerColor = SurfaceWhite, contentColor = Anthracite),
    ) { Text(label, fontSize = 20.sp, fontWeight = FontWeight.SemiBold, fontFamily = FontFamily.Monospace, maxLines = 1) }
}

/**
 * Curve toggle instead of a check box: colour dot 9 dp; on = anthracite filled, off = white with light border.
 * [onToggle] null = fixed (Story 51: the only curve of a view), shown as on and not clickable.
 */
@Composable
fun CurveToggle(label: String, color: Color, checked: Boolean, onToggle: (() -> Unit)?, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(10.dp)
    val background = if (checked) Anthracite else SurfaceWhite
    val border = if (checked) null else BorderStroke(1.dp, ToggleOffBorder)
    val content: @Composable () -> Unit = {
        Row(
            modifier = Modifier.fillMaxSize().padding(horizontal = 6.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val dot = Modifier.size(9.dp).background(color, CircleShape)
            Box(modifier = if (checked) dot.border(1.5.dp, SurfaceWhite, CircleShape) else dot)
            Spacer(modifier = Modifier.width(3.dp))
            Text(
                label,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (checked) SurfaceWhite else TextSecondary,
                maxLines = 1,
                softWrap = false,
                onTextLayout = { if (it.hasVisualOverflow) Log.i(LOG_TAG, "UI curve toggle label cut: \"$label\"") },
            )
        }
    }
    if (onToggle == null) {
        Surface(modifier = modifier.height(44.dp), shape = shape, color = background, border = border, content = content)
    } else {
        Surface(
            checked = checked,
            onCheckedChange = { onToggle() },
            modifier = modifier.height(44.dp),
            shape = shape,
            color = background,
            border = border,
            content = content,
        )
    }
}

/**
 * Single choice (Story 47, rate): selected = anthracite filled, white text; not selected = white with light border;
 * disabled = light background, grey text. 44 dp high, no colour dot.
 */
@Composable
fun ChoiceToggle(label: String, selected: Boolean, enabled: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val background = when {
        !enabled -> DisabledBackground
        selected -> Anthracite
        else -> SurfaceWhite
    }
    val textColor = when {
        !enabled -> DisabledText
        selected -> SurfaceWhite
        else -> TextSecondary
    }
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.height(44.dp),
        shape = RoundedCornerShape(10.dp),
        color = background,
        border = if (selected || !enabled) null else BorderStroke(1.dp, ToggleOffBorder),
    ) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(
                label,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = textColor,
                maxLines = 1,
                softWrap = false,
                onTextLayout = { if (it.hasVisualOverflow) Log.i(LOG_TAG, "UI choice toggle label cut: \"$label\"") },
            )
        }
    }
}

/** Heading above the curve toggles: like the status title, 15 sp, semi-bold, anthracite (addendum 2). */
@Composable
fun CurvesHeading(text: String) {
    Text(text, fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold, color = Anthracite, maxLines = 1)
}

/** Profile selection as a pill: name (bold) + ▾; open: orange border and ▴ (F3; addendum 3: without "Profil"). */
@Composable
fun ProfileButton(current: View, enabled: Boolean, onSelect: (View) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    val open = expanded && enabled
    Box {
        OutlinedButton(
            onClick = { expanded = true },
            enabled = enabled,
            modifier = Modifier.height(44.dp),
            shape = CircleShape,
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
            border = if (enabled) BorderStroke(1.5.dp, if (open) TartanOrange else Anthracite) else null,
            colors = ButtonDefaults.outlinedButtonColors(
                containerColor = SurfaceWhite,
                contentColor = Anthracite,
                disabledContainerColor = DisabledBackground,
                disabledContentColor = DisabledText,
            ),
        ) {
            val name = stringResource(current.label)
            val arrow = stringResource(if (open) R.string.profile_open else R.string.profile_closed)
            Text(
                buildAnnotatedString {
                    withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(name) }
                    append("  ")
                    append(arrow)
                },
                fontSize = 15.sp,
                maxLines = 1,
            )
        }
        DropdownMenu(
            expanded = open,
            onDismissRequest = { expanded = false },
            shape = RoundedCornerShape(14.dp),
            containerColor = SurfaceWhite,
            shadowElevation = 8.dp,
        ) {
            for (v in View.entries) {
                val active = v == current
                DropdownMenuItem(
                    text = {
                        Text(
                            stringResource(v.label),
                            fontSize = 15.sp,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                            color = Anthracite,
                        )
                    },
                    leadingIcon = {
                        Box(modifier = Modifier.width(16.dp)) {
                            if (active) {
                                Text(stringResource(R.string.menu_active_mark), color = TartanOrange, fontWeight = FontWeight.Bold)
                            }
                        }
                    },
                    onClick = {
                        expanded = false
                        onSelect(v)
                    },
                    modifier = if (active) {
                        Modifier
                            .padding(horizontal = 6.dp)
                            .background(MenuActiveBackground, RoundedCornerShape(8.dp))
                    } else {
                        Modifier.padding(horizontal = 6.dp)
                    },
                )
            }
        }
    }
}

/**
 * Status in the right bar: dot 10 dp + title (semi-bold 15 sp), below the detail (13 sp grey), one line each,
 * cut with "…"; fixed height. When something is cut, tapping or a long press shows the full text.
 */
@Composable
fun StatusBlock(status: ConnectionStatus) {
    var titleCut by remember(status) { mutableStateOf(false) }
    var detailCut by remember(status) { mutableStateOf(false) }
    TooltipHost(fullText = status.fullText, enabled = titleCut || detailCut) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(modifier = Modifier.size(10.dp).background(status.kind.dotColor(), CircleShape))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    status.title,
                    fontSize = 15.sp,
                    lineHeight = 20.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Anthracite,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    onTextLayout = { titleCut = it.hasVisualOverflow },
                )
            }
            Text(
                status.detail ?: "",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
                minLines = 1,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                onTextLayout = { detailCut = it.hasVisualOverflow },
                modifier = Modifier.padding(start = 16.dp),
            )
        }
    }
}

private fun StatusKind.dotColor(): Color = when (this) {
    StatusKind.ERROR -> StatusError
    StatusKind.DISCONNECTED, StatusKind.CONNECTING -> StatusIdle
    StatusKind.CONNECTED -> StatusConnected
}

/** One line of text, cut with "…"; when it is cut, tapping or a long press shows the full text. */
@Composable
fun CutText(text: String, style: TextStyle, color: Color, modifier: Modifier = Modifier) {
    var cut by remember(text) { mutableStateOf(false) }
    TooltipHost(fullText = text, enabled = cut, modifier = modifier) {
        Text(
            text,
            style = style,
            color = color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            onTextLayout = { cut = it.hasVisualOverflow },
        )
    }
}

/** Shows [text] in a small bubble on tap or long press (e.g. name and version on the logo). */
@Composable
fun InfoTooltip(text: String, content: @Composable () -> Unit) {
    TooltipHost(fullText = text, enabled = true, content = content)
}

/** Shows [fullText] in a small bubble on tap or long press, but only when [enabled] (the text is cut). */
@Composable
private fun TooltipHost(
    fullText: String,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    var shown by remember { mutableStateOf(false) }
    Box(
        modifier = modifier.pointerInput(enabled) {
            if (enabled) detectTapGestures(onTap = { shown = true }, onLongPress = { shown = true })
        },
    ) {
        content()
        if (shown && enabled) {
            Popup(
                popupPositionProvider = BelowAnchor,
                onDismissRequest = { shown = false },
                properties = PopupProperties(focusable = true),
            ) {
                Surface(shape = RoundedCornerShape(8.dp), color = Anthracite, shadowElevation = 4.dp) {
                    Text(
                        fullText,
                        style = MaterialTheme.typography.bodySmall,
                        color = SurfaceWhite,
                        modifier = Modifier
                            .widthIn(max = 320.dp)
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                    )
                }
            }
        }
    }
}

/** Below the anchor (above when there is no room), always inside the window. */
private object BelowAnchor : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize,
    ): IntOffset {
        val x = anchorBounds.left.coerceAtMost(windowSize.width - popupContentSize.width).coerceAtLeast(0)
        val below = anchorBounds.bottom
        val y = if (below + popupContentSize.height <= windowSize.height) {
            below
        } else {
            (anchorBounds.top - popupContentSize.height).coerceAtLeast(0)
        }
        return IntOffset(x, y)
    }
}
