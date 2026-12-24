package dev.falsis.vessel.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.BookmarkAdd
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import java.util.concurrent.ConcurrentHashMap
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.KeyInputModifierNode
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.focus.FocusEventModifierNode
import androidx.compose.ui.focus.FocusState
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.size.Precision
import coil3.size.Scale
import dev.falsis.vessel.data.CardPreferences
import dev.falsis.vessel.data.ContinueWatchingEntry
import dev.falsis.vessel.data.DomainPermissionPrompt
import dev.falsis.vessel.data.MediaSummary
import dev.falsis.vessel.ui.i18n.VesselI18n
import dev.falsis.vessel.ui.theme.LocalIsTvDevice
import dev.falsis.vessel.ui.theme.LocalVesselPalette
import dev.falsis.vessel.ui.theme.LocalVesselUiTokens
import java.util.Locale

@Composable
fun rememberSizedImageRequest(
    url: String?,
    maxWidthDp: Int = 360,
    maxHeightDp: Int = 540,
): ImageRequest? {
    if (url.isNullOrBlank()) return null
    val context = LocalContext.current
    val density = LocalDensity.current
    val widthPx = (maxWidthDp * density.density).toInt().coerceIn(96, 1280)
    val heightPx = (maxHeightDp * density.density).toInt().coerceIn(96, 1280)
    return remember(url, widthPx, heightPx) {
        ImageRequest.Builder(context)
            .data(url)
            .size(widthPx, heightPx)
            .precision(Precision.INEXACT)
            .scale(Scale.FILL)
            .build()
    }
}

/**
 * Zero-allocation Modifier.Node focus border for TV remotes and keyboard navigation.
 * Avoids `Modifier.composed` subcomposition overhead on every card inside lazy grids/rows.
 */
fun Modifier.vesselFocusBorder(
    shape: Shape = RoundedCornerShape(12.dp),
    width: Dp = 2.dp,
): Modifier = this.then(VesselFocusBorderElement(shape, width))

private data class VesselFocusBorderElement(
    val shape: Shape,
    val width: Dp,
) : ModifierNodeElement<VesselFocusBorderNode>() {
    override fun create(): VesselFocusBorderNode = VesselFocusBorderNode(shape, width)

    override fun update(node: VesselFocusBorderNode) {
        if (node.shape != shape || node.width != width) {
            node.shape = shape
            node.width = width
            node.invalidateDraw()
        }
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "vesselFocusBorder"
        properties["shape"] = shape
        properties["width"] = width
    }
}

private class VesselFocusBorderNode(
    var shape: Shape,
    var width: Dp,
) : Modifier.Node(), FocusEventModifierNode, DrawModifierNode, CompositionLocalConsumerModifierNode {
    private var focused = false

    override fun onFocusEvent(focusState: FocusState) {
        val next = focusState.isFocused || focusState.hasFocus
        if (next != focused) {
            focused = next
            invalidateDraw()
        }
    }

    override fun ContentDrawScope.draw() {
        drawContent()
        if (!focused) return
        val palette = currentValueOf(LocalVesselPalette)
        val strokePx = width.toPx()
        val outline = shape.createOutline(size, layoutDirection, this)
        drawOutline(
            outline = outline,
            color = palette.accent,
            style = Stroke(width = strokePx),
        )
    }
}

@Composable
fun VesselSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val palette = LocalVesselPalette.current
    var focused by remember { mutableStateOf(false) }
    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(if (focused) palette.accent.copy(alpha = 0.22f) else Color.Transparent)
            .border(2.dp, if (focused) palette.accent else Color.Transparent, CircleShape)
            .padding(horizontal = 4.dp, vertical = 2.dp),
    ) {
        Switch(
            checked = checked,
            enabled = enabled,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.onFocusChanged { focused = it.isFocused || it.hasFocus },
        )
    }
}

@Composable
fun VesselSwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    enabled: Boolean = true,
) {
    val palette = LocalVesselPalette.current
    var focused by remember { mutableStateOf(false) }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .onFocusChanged { focused = it.isFocused || it.hasFocus }
            .background(if (focused) palette.accent.copy(alpha = 0.14f) else Color.Transparent)
            .border(1.5.dp, if (focused) palette.accent else Color.Transparent, RoundedCornerShape(10.dp))
            .clickable(enabled = enabled) { onCheckedChange(!checked) }
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
            Text(title, style = MaterialTheme.typography.bodyMedium)
            if (!subtitle.isNullOrBlank()) {
                Text(subtitle, style = MaterialTheme.typography.labelSmall, color = palette.textMuted)
            }
        }
        Switch(
            checked = checked,
            enabled = enabled,
            onCheckedChange = null,
            modifier = Modifier.focusProperties { canFocus = false },
        )
    }
}

@Composable
fun VesselSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    modifier: Modifier = Modifier,
    steps: Int = 0,
    keyStep: Float = if (steps > 0) (valueRange.endInclusive - valueRange.start) / (steps + 1) else (valueRange.endInclusive - valueRange.start) / 20f,
) {
    val palette = LocalVesselPalette.current
    var focused by remember { mutableStateOf(false) }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .onFocusChanged { focused = it.isFocused || it.hasFocus }
            .background(if (focused) palette.accent.copy(alpha = 0.12f) else Color.Transparent)
            .border(1.5.dp, if (focused) palette.accent else Color.Transparent, RoundedCornerShape(10.dp))
            .focusable()
            .onPreviewKeyEvent { ev ->
                if (ev.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (ev.key) {
                    Key.DirectionLeft, Key.Minus, Key.MediaRewind -> {
                        val next = (value - keyStep).coerceIn(valueRange.start, valueRange.endInclusive)
                        onValueChange(next)
                        true
                    }
                    Key.DirectionRight, Key.Plus, Key.MediaFastForward -> {
                        val next = (value + keyStep).coerceIn(valueRange.start, valueRange.endInclusive)
                        onValueChange(next)
                        true
                    }
                    else -> false
                }
            }
            .padding(horizontal = 6.dp),
    ) {
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
            steps = steps,
            modifier = Modifier
                .fillMaxWidth()
                .focusProperties { canFocus = false },
        )
    }
}

/**
 * Reliable D-Pad click + long-press + Menu key handler for Android TV remotes.
 * Implemented as a zero-allocation `Modifier.Node` so cards inside lazy grids/rows
 * avoid `Modifier.composed` subcomposition, `rememberCoroutineScope`, and `DisposableEffect` overhead.
 */
fun Modifier.vesselDpadLongPress(
    enabled: Boolean = true,
    onShortClick: (() -> Unit)? = null,
    onLongPress: () -> Unit,
): Modifier = this.then(
    VesselDpadLongPressElement(
        enabled = enabled,
        onShortClick = onShortClick,
        onLongPress = onLongPress,
    ),
)

private data class VesselDpadLongPressElement(
    val enabled: Boolean,
    val onShortClick: (() -> Unit)?,
    val onLongPress: () -> Unit,
) : ModifierNodeElement<VesselDpadLongPressNode>() {
    override fun create(): VesselDpadLongPressNode =
        VesselDpadLongPressNode(enabled, onShortClick, onLongPress)

    override fun update(node: VesselDpadLongPressNode) {
        node.enabled = enabled
        node.onShortClick = onShortClick
        node.onLongPress = onLongPress
        if (!enabled) {
            node.cancelPending()
        }
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "vesselDpadLongPress"
        properties["enabled"] = enabled
    }
}

private class VesselDpadLongPressNode(
    var enabled: Boolean,
    var onShortClick: (() -> Unit)?,
    var onLongPress: () -> Unit,
) : Modifier.Node(), FocusEventModifierNode, KeyInputModifierNode, CompositionLocalConsumerModifierNode {
    private var longPressJob: Job? = null
    private var longPressFired = false
    private var pressActive = false

    fun cancelPending() {
        longPressJob?.cancel()
        longPressJob = null
        pressActive = false
    }

    override fun onDetach() {
        cancelPending()
        longPressFired = false
    }

    override fun onFocusEvent(focusState: FocusState) {
        if (!focusState.isFocused && !focusState.hasFocus) {
            cancelPending()
        }
    }

    override fun onKeyEvent(event: KeyEvent): Boolean = false

    override fun onPreKeyEvent(event: KeyEvent): Boolean {
        if (!enabled) return false
        val haptic = currentValueOf(LocalHapticFeedback)
        val isTv = currentValueOf(LocalIsTvDevice)
        return when (event.key) {
            Key.Menu, Key.MediaTopMenu -> {
                if (event.type == KeyEventType.KeyDown && event.nativeKeyEvent.repeatCount == 0) {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onLongPress()
                    true
                } else {
                    event.type == KeyEventType.KeyUp
                }
            }
            Key.DirectionCenter, Key.Enter, Key.NumPadEnter -> {
                when (event.type) {
                    KeyEventType.KeyDown -> {
                        val native = event.nativeKeyEvent
                        if (native.repeatCount == 0 && !native.isLongPress) {
                            pressActive = true
                            longPressFired = false
                            longPressJob?.cancel()
                            longPressJob = if (isAttached) {
                                coroutineScope.launch {
                                    delay(440L)
                                    longPressFired = true
                                    pressActive = false
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onLongPress()
                                }
                            } else {
                                null
                            }
                            isTv && onShortClick != null
                        } else {
                            if (!longPressFired) {
                                longPressJob?.cancel()
                                longPressJob = null
                                longPressFired = true
                                pressActive = false
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onLongPress()
                            }
                            true
                        }
                    }
                    KeyEventType.KeyUp -> {
                        val jobWasRunning = longPressJob?.isActive == true
                        longPressJob?.cancel()
                        longPressJob = null
                        if (longPressFired) {
                            longPressFired = false
                            pressActive = false
                            true
                        } else if (isTv && onShortClick != null && pressActive && jobWasRunning) {
                            pressActive = false
                            onShortClick?.invoke()
                            true
                        } else {
                            pressActive = false
                            false
                        }
                    }
                    else -> false
                }
            }
            else -> false
        }
    }
}

fun Modifier.vesselDpadInputEscape(
    isTextEmpty: Boolean = false,
    onSubmit: (() -> Unit)? = null,
): Modifier = this.then(VesselDpadInputEscapeElement(isTextEmpty, onSubmit))

private data class VesselDpadInputEscapeElement(
    val isTextEmpty: Boolean,
    val onSubmit: (() -> Unit)?,
) : ModifierNodeElement<VesselDpadInputEscapeNode>() {
    override fun create(): VesselDpadInputEscapeNode =
        VesselDpadInputEscapeNode(isTextEmpty, onSubmit)

    override fun update(node: VesselDpadInputEscapeNode) {
        node.isTextEmpty = isTextEmpty
        node.onSubmit = onSubmit
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "vesselDpadInputEscape"
        properties["isTextEmpty"] = isTextEmpty
    }
}

private class VesselDpadInputEscapeNode(
    var isTextEmpty: Boolean,
    var onSubmit: (() -> Unit)?,
) : Modifier.Node(), FocusEventModifierNode, KeyInputModifierNode, CompositionLocalConsumerModifierNode {
    private var hasInputFocus = false

    override fun onFocusEvent(focusState: FocusState) {
        hasInputFocus = focusState.isFocused || focusState.hasFocus
    }

    override fun onKeyEvent(event: KeyEvent): Boolean = false

    override fun onPreKeyEvent(event: KeyEvent): Boolean {
        if (!hasInputFocus || event.type != KeyEventType.KeyDown) return false
        val focusManager = currentValueOf(LocalFocusManager)
        val keyboard = currentValueOf(LocalSoftwareKeyboardController)
        return when (event.key) {
            Key.DirectionDown -> {
                keyboard?.hide()
                if (!focusManager.moveFocus(FocusDirection.Down)) {
                    focusManager.moveFocus(FocusDirection.Next)
                }
                true
            }
            Key.DirectionUp -> {
                keyboard?.hide()
                if (!focusManager.moveFocus(FocusDirection.Up)) {
                    focusManager.moveFocus(FocusDirection.Previous)
                }
                true
            }
            Key.DirectionLeft -> {
                if (isTextEmpty) {
                    keyboard?.hide()
                    focusManager.moveFocus(FocusDirection.Left)
                } else {
                    false
                }
            }
            Key.DirectionRight -> {
                if (isTextEmpty) {
                    keyboard?.hide()
                    focusManager.moveFocus(FocusDirection.Right)
                } else {
                    false
                }
            }
            Key.Escape, Key.Back -> {
                keyboard?.hide()
                if (!focusManager.moveFocus(FocusDirection.Down)) {
                    focusManager.clearFocus(force = true)
                }
                true
            }
            Key.Enter, Key.NumPadEnter -> {
                val submit = onSubmit
                if (submit != null) {
                    submit()
                    keyboard?.hide()
                    focusManager.moveFocus(FocusDirection.Down)
                    true
                } else {
                    false
                }
            }
            else -> false
        }
    }
}

@Composable
fun VesselLogoMark(modifier: Modifier = Modifier) {
    val palette = LocalVesselPalette.current
    Canvas(modifier = modifier) {
        // Exact 24x24 Bow "V" Monolith cargo ship mark from desktop VesselLogo.vue
        val s = minOf(size.width, size.height) / 24f
        drawRoundRect(
            color = palette.accent,
            topLeft = Offset(8.5f * s, 3.5f * s),
            size = Size(7f * s, 3f * s),
            cornerRadius = CornerRadius(0.9f * s, 0.9f * s),
        )
        drawRoundRect(
            color = palette.accentSecondary,
            topLeft = Offset(6f * s, 7.5f * s),
            size = Size(5.5f * s, 3.2f * s),
            cornerRadius = CornerRadius(0.9f * s, 0.9f * s),
        )
        drawRoundRect(
            color = palette.textPrimary.copy(alpha = 0.92f),
            topLeft = Offset(12.5f * s, 7.5f * s),
            size = Size(5.5f * s, 3.2f * s),
            cornerRadius = CornerRadius(0.9f * s, 0.9f * s),
        )
        val hull = Path().apply {
            moveTo(3.5f * s, 12f * s)
            lineTo(12f * s, 20.8f * s)
            lineTo(20.5f * s, 12f * s)
            lineTo(16.2f * s, 12f * s)
            lineTo(12f * s, 16.4f * s)
            lineTo(7.8f * s, 12f * s)
            close()
        }
        drawPath(path = hull, color = palette.textPrimary)
    }
}

@Composable
fun VesselButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    height: Dp = LocalVesselUiTokens.current.buttonHeight,
    containerColor: Color = LocalVesselPalette.current.accent,
    contentColor: Color = if (LocalVesselPalette.current.isDark) Color(0xFF11111B) else Color.White,
    contentPadding: PaddingValues = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
    content: @Composable RowScope.() -> Unit,
) {
    val tokens = LocalVesselUiTokens.current
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(tokens.cornerRadius),
        colors = ButtonDefaults.buttonColors(
            containerColor = containerColor,
            contentColor = contentColor,
            disabledContainerColor = containerColor.copy(alpha = 0.35f),
            disabledContentColor = contentColor.copy(alpha = 0.55f),
        ),
        contentPadding = contentPadding,
        modifier = modifier
            .height(height)
            .defaultMinSize(minWidth = 52.dp, minHeight = height)
            .vesselFocusBorder(RoundedCornerShape(tokens.cornerRadius)),
    ) {
        ProvideTextStyle(
            MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
        ) {
            content()
        }
    }
}

@Composable
fun VesselOutlinedButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    height: Dp = LocalVesselUiTokens.current.buttonHeight,
    contentPadding: PaddingValues = PaddingValues(horizontal = 13.dp, vertical = 0.dp),
    content: @Composable RowScope.() -> Unit,
) {
    val palette = LocalVesselPalette.current
    val tokens = LocalVesselUiTokens.current
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(tokens.cornerRadius),
        border = BorderStroke(1.dp, palette.border.copy(alpha = if (enabled) 0.85f else 0.35f)),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = palette.bgSurface.copy(alpha = 0.72f),
            contentColor = palette.textPrimary,
            disabledContentColor = palette.textMuted.copy(alpha = 0.5f),
        ),
        contentPadding = contentPadding,
        modifier = modifier
            .height(height)
            .defaultMinSize(minWidth = 48.dp, minHeight = height)
            .vesselFocusBorder(RoundedCornerShape(tokens.cornerRadius)),
    ) {
        ProvideTextStyle(
            MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
        ) {
            content()
        }
    }
}

@Composable
fun VesselTextButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    height: Dp = LocalVesselUiTokens.current.textButtonHeight,
    contentColor: Color = LocalVesselPalette.current.accent,
    content: @Composable RowScope.() -> Unit,
) {
    TextButton(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(LocalVesselUiTokens.current.cornerRadius),
        colors = ButtonDefaults.textButtonColors(contentColor = contentColor),
        contentPadding = PaddingValues(horizontal = 11.dp, vertical = 0.dp),
        modifier = modifier
            .height(height)
            .defaultMinSize(minWidth = 40.dp, minHeight = height)
            .vesselFocusBorder(RoundedCornerShape(LocalVesselUiTokens.current.cornerRadius)),
    ) {
        ProvideTextStyle(
            MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
        ) {
            content()
        }
    }
}

@Composable
fun VesselCompactIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    size: Dp = LocalVesselUiTokens.current.iconButtonSize,
    containerColor: Color = Color.Transparent,
    borderColor: Color? = null,
    content: @Composable () -> Unit,
) {
    val shape = CircleShape
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(size)
            .clip(shape)
            .then(if (containerColor != Color.Transparent) Modifier.background(containerColor) else Modifier)
            .then(if (borderColor != null) Modifier.border(1.dp, borderColor, shape) else Modifier)
            .vesselFocusBorder(shape)
            .clickable(enabled = enabled, onClick = onClick),
    ) {
        content()
    }
}

@Composable
fun VesselFilterChip(
    selected: Boolean,
    onClick: () -> Unit,
    label: String,
    modifier: Modifier = Modifier,
) {
    val palette = LocalVesselPalette.current
    val tokens = LocalVesselUiTokens.current
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                maxLines = 1,
            )
        },
        shape = RoundedCornerShape(999.dp),
        colors = FilterChipDefaults.filterChipColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
        ),
        border = FilterChipDefaults.filterChipBorder(
            enabled = true,
            selected = selected,
            borderColor = palette.border.copy(alpha = 0.55f),
            selectedBorderColor = palette.accent.copy(alpha = 0.72f),
        ),
        modifier = modifier
            .height(tokens.chipHeight)
            .vesselFocusBorder(RoundedCornerShape(999.dp)),
    )
}

@Composable
fun VesselSearchField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    imeAction: ImeAction = ImeAction.Search,
    onSearch: (() -> Unit)? = null,
    onClear: (() -> Unit)? = null,
) {
    val palette = LocalVesselPalette.current
    val tokens = LocalVesselUiTokens.current
    val isTv = LocalIsTvDevice.current
    val keyboard = LocalSoftwareKeyboardController.current
    val interactionSource = remember { MutableInteractionSource() }
    var isFieldFocused by remember { mutableStateOf(false) }
    var tvEditing by remember { mutableStateOf(false) }

    LaunchedEffect(isTv, tvEditing) {
        if (isTv && tvEditing) {
            keyboard?.show()
        }
    }
    LaunchedEffect(isTv, isFieldFocused) {
        if (isTv && !isFieldFocused) {
            tvEditing = false
            keyboard?.hide()
        }
    }
    LaunchedEffect(interactionSource, isTv) {
        if (!isTv) return@LaunchedEffect
        interactionSource.interactions.collect { interaction ->
            if (interaction is PressInteraction.Release) {
                tvEditing = true
            }
        }
    }

    Surface(
        shape = RoundedCornerShape(tokens.cornerRadius),
        color = palette.bgSurface,
        border = BorderStroke(
            width = if (isFieldFocused) 2.dp else 1.dp,
            color = if (isFieldFocused) palette.accent else palette.border.copy(alpha = 0.65f),
        ),
        modifier = modifier.height(tokens.searchFieldHeight),
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(9.dp),
        ) {
            Icon(
                imageVector = Icons.Default.Search,
                contentDescription = null,
                tint = palette.textMuted,
                modifier = Modifier.size((18f * tokens.scale).dp),
            )
            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (value.isEmpty()) {
                    Text(
                        text = placeholder,
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textMuted.copy(alpha = 0.72f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    readOnly = isTv && !tvEditing,
                    interactionSource = interactionSource,
                    singleLine = true,
                    textStyle = LocalTextStyle.current.copy(
                        color = palette.textPrimary,
                        fontSize = 13.5.sp,
                    ),
                    cursorBrush = SolidColor(palette.accent),
                    keyboardOptions = KeyboardOptions(imeAction = imeAction),
                    keyboardActions = KeyboardActions(
                        onSearch = {
                            tvEditing = false
                            keyboard?.hide()
                            onSearch?.invoke()
                        },
                        onDone = {
                            tvEditing = false
                            keyboard?.hide()
                            onSearch?.invoke()
                        },
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .onFocusChanged { isFieldFocused = it.isFocused || it.hasFocus }
                        .onPreviewKeyEvent { ev ->
                            if (!isTv || !isFieldFocused || ev.type != KeyEventType.KeyDown) {
                                return@onPreviewKeyEvent false
                            }
                            if (!tvEditing && (ev.key == Key.Enter || ev.key == Key.NumPadEnter || ev.key == Key.DirectionCenter)) {
                                tvEditing = true
                                keyboard?.show()
                                return@onPreviewKeyEvent true
                            }
                            if (tvEditing && (ev.key == Key.Back || ev.key == Key.Escape)) {
                                tvEditing = false
                                keyboard?.hide()
                                return@onPreviewKeyEvent true
                            }
                            false
                        }
                        .vesselDpadInputEscape(isTextEmpty = value.isEmpty(), onSubmit = {
                            tvEditing = false
                            onSearch?.invoke()
                        }),
                )
            }
            if (value.isNotEmpty()) {
                VesselCompactIconButton(
                    onClick = {
                        onValueChange("")
                        onClear?.invoke()
                    },
                    size = 24.dp,
                ) {
                    Icon(
                        imageVector = Icons.Default.Clear,
                        contentDescription = VesselI18n.tr("common.close"),
                        tint = palette.textMuted,
                        modifier = Modifier.size(15.dp),
                    )
                }
            }
        }
    }
}

@Composable
fun VesselOutlinedTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    readOnly: Boolean = false,
    label: (@Composable () -> Unit)? = null,
    placeholder: (@Composable () -> Unit)? = null,
    singleLine: Boolean = false,
    minLines: Int = 1,
    maxLines: Int = if (singleLine) 1 else Int.MAX_VALUE,
    isError: Boolean = false,
    supportingText: (@Composable () -> Unit)? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    visualTransformation: androidx.compose.ui.text.input.VisualTransformation = androidx.compose.ui.text.input.VisualTransformation.None,
    onSubmit: (() -> Unit)? = null,
) {
    val isTv = LocalIsTvDevice.current
    val keyboard = LocalSoftwareKeyboardController.current
    val interactionSource = remember { MutableInteractionSource() }
    var isFieldFocused by remember { mutableStateOf(false) }
    var tvEditing by remember { mutableStateOf(false) }

    LaunchedEffect(isTv, tvEditing) {
        if (isTv && tvEditing) {
            keyboard?.show()
        }
    }
    LaunchedEffect(isTv, isFieldFocused) {
        if (isTv && !isFieldFocused) {
            tvEditing = false
            keyboard?.hide()
        }
    }
    LaunchedEffect(interactionSource, isTv) {
        if (!isTv) return@LaunchedEffect
        interactionSource.interactions.collect { interaction ->
            if (interaction is PressInteraction.Release && enabled && !readOnly) {
                tvEditing = true
            }
        }
    }

    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        visualTransformation = visualTransformation,
        enabled = enabled,
        readOnly = readOnly || (isTv && !tvEditing),
        interactionSource = interactionSource,
        label = label,
        placeholder = placeholder,
        singleLine = singleLine,
        minLines = minLines,
        maxLines = maxLines,
        isError = isError,
        supportingText = supportingText,
        keyboardOptions = keyboardOptions,
        keyboardActions = if (onSubmit != null) {
            KeyboardActions(
                onDone = {
                    tvEditing = false
                    keyboard?.hide()
                    onSubmit()
                },
                onSearch = {
                    tvEditing = false
                    keyboard?.hide()
                    onSubmit()
                },
            )
        } else {
            keyboardActions
        },
        modifier = modifier
            .onFocusChanged { isFieldFocused = it.isFocused || it.hasFocus }
            .onPreviewKeyEvent { ev ->
                if (!isTv || !isFieldFocused || !enabled || readOnly || ev.type != KeyEventType.KeyDown) {
                    return@onPreviewKeyEvent false
                }
                if (!tvEditing && (ev.key == Key.Enter || ev.key == Key.NumPadEnter || ev.key == Key.DirectionCenter)) {
                    tvEditing = true
                    keyboard?.show()
                    return@onPreviewKeyEvent true
                }
                if (tvEditing && (ev.key == Key.Back || ev.key == Key.Escape)) {
                    tvEditing = false
                    keyboard?.hide()
                    return@onPreviewKeyEvent true
                }
                false
            },
    )
}

@Composable
@OptIn(ExperimentalLayoutApi::class)
fun Modifier.vesselTopSafeInset(minTop: Dp = 16.dp): Modifier =
    this.windowInsetsPadding(
        WindowInsets.statusBarsIgnoringVisibility
            .union(WindowInsets.displayCutout)
            .union(WindowInsets(top = minTop)),
    )

fun cardAspectRatioValue(aspectRatio: String): Float = when (aspectRatio) {
    "portrait_3x4" -> 3f / 4f
    "portrait_4x5" -> 4f / 5f
    "square" -> 1f
    "classic_4x3" -> 4f / 3f
    "wide_16x9", "wide16x9" -> 16f / 9f
    "cinema_21x9" -> 21f / 9f
    else -> 2f / 3f
}

fun isLandscapeCardRatio(aspectRatio: String): Boolean =
    cardAspectRatioValue(aspectRatio) >= (4f / 3f - 0.01f)

fun scaledAdaptiveCardMinSize(cards: CardPreferences): Dp {
    val base = if (isLandscapeCardRatio(cards.aspectRatio)) 168.dp else 110.dp
    val scale = cards.scalePercent.coerceIn(70, 150) / 100f
    return base * scale
}

data class LandscapeArtwork(val backdrop: String? = null, val logo: String? = null)

val LocalLandscapeArtworkLoader =
    staticCompositionLocalOf<(suspend (pluginId: String, nativeId: String) -> LandscapeArtwork?)?> { null }

private const val LANDSCAPE_CACHE_MAX = 300
private const val LANDSCAPE_NEG_TTL_MS = 60_000L
private data class CachedLandscapeArtwork(val artwork: LandscapeArtwork, val expiresAtMs: Long = Long.MAX_VALUE)
private val landscapeArtworkCache = ConcurrentHashMap<String, CachedLandscapeArtwork>()
private val landscapeArtworkSemaphore = Semaphore(3)

private fun getCachedLandscapeArtwork(key: String): LandscapeArtwork? {
    val hit = landscapeArtworkCache[key] ?: return null
    if (System.currentTimeMillis() > hit.expiresAtMs) {
        landscapeArtworkCache.remove(key)
        return null
    }
    return hit.artwork
}

private fun putCachedLandscapeArtwork(key: String, artwork: LandscapeArtwork) {
    if (landscapeArtworkCache.size >= LANDSCAPE_CACHE_MAX) {
        val now = System.currentTimeMillis()
        landscapeArtworkCache.entries.removeIf { it.value.expiresAtMs < now }
        if (landscapeArtworkCache.size >= LANDSCAPE_CACHE_MAX) {
            landscapeArtworkCache.keys().takeIf { it.hasMoreElements() }?.nextElement()?.let {
                landscapeArtworkCache.remove(it)
            }
        }
    }
    val isNeg = artwork.backdrop.isNullOrBlank() && artwork.logo.isNullOrBlank()
    landscapeArtworkCache[key] = CachedLandscapeArtwork(
        artwork = artwork,
        expiresAtMs = if (isNeg) System.currentTimeMillis() + LANDSCAPE_NEG_TTL_MS else Long.MAX_VALUE,
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MediaPosterCard(
    item: MediaSummary,
    onClick: () -> Unit,
    onQuickStatus: ((String) -> Unit)? = null,
    cards: CardPreferences = CardPreferences(),
    currentStatus: String? = null,
    fillGridWidth: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val palette = LocalVesselPalette.current
    val tokens = LocalVesselUiTokens.current
    val isTv = LocalIsTvDevice.current
    val artworkLoader = LocalLandscapeArtworkLoader.current
    var showMenu by remember { mutableStateOf(false) }
    val targetAspect = cardAspectRatioValue(cards.aspectRatio)
    val isLandscape = isLandscapeCardRatio(cards.aspectRatio)
    val artworkKey = remember(item.pluginId, item.nativeId) {
        val pid = item.pluginId?.takeIf { it.isNotBlank() }
        if (pid != null) "$pid:${item.nativeId}" else null
    }
    var resolvedArtwork by remember(artworkKey, isLandscape) {
        mutableStateOf(if (artworkKey != null) getCachedLandscapeArtwork(artworkKey) else null)
    }
    LaunchedEffect(isLandscape, artworkKey, item.backdrop, item.logo, item.type, artworkLoader) {
        if (!isLandscape || item.type == "live" || artworkLoader == null || artworkKey == null) return@LaunchedEffect
        val pid = item.pluginId?.takeIf { it.isNotBlank() } ?: return@LaunchedEffect
        if (!item.backdrop.isNullOrBlank() && !item.logo.isNullOrBlank()) return@LaunchedEffect
        val cached = getCachedLandscapeArtwork(artworkKey)
        if (cached != null) {
            resolvedArtwork = cached
            return@LaunchedEffect
        }
        val fetched = landscapeArtworkSemaphore.withPermit {
            getCachedLandscapeArtwork(artworkKey)
                ?: runCatching { artworkLoader(pid, item.nativeId) }.getOrNull()
                    ?.also { putCachedLandscapeArtwork(artworkKey, it) }
        }
        if (fetched != null) {
            resolvedArtwork = fetched
        }
    }
    val effectiveBackdrop = item.backdrop?.takeIf { it.isNotBlank() } ?: resolvedArtwork?.backdrop?.takeIf { it.isNotBlank() }
    val effectiveLogo = item.logo?.takeIf { it.isNotBlank() } ?: resolvedArtwork?.logo?.takeIf { it.isNotBlank() }
    var backdropFailed by remember(effectiveBackdrop, item.poster) { mutableStateOf(false) }
    var logoFailed by remember(effectiveLogo) { mutableStateOf(false) }
    val cardImageUrl = remember(isLandscape, effectiveBackdrop, item.poster, backdropFailed) {
        if (!isLandscape) {
            item.poster
        } else if (!backdropFailed) {
            effectiveBackdrop ?: item.poster
        } else {
            item.poster
        }
    }
    val cardLogoUrl = remember(isLandscape, effectiveLogo, logoFailed) {
        if (!isLandscape || logoFailed) {
            null
        } else {
            effectiveLogo
        }
    }
    val cardScale = cards.scalePercent.coerceIn(70, 150) / 100f
    val rowWidth = when (cards.aspectRatio) {
        "cinema_21x9" -> 220.dp
        "wide_16x9", "wide16x9" -> 196.dp
        "classic_4x3" -> 168.dp
        "square" -> 136.dp
        else -> 124.dp
    } * cardScale
    val posterAspect = if (isTv) {
        targetAspect
    } else {
        animateFloatAsState(
            targetValue = targetAspect,
            animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
            label = "card_aspect",
        ).value
    }

    val widthModifier = if (fillGridWidth) {
        modifier.fillMaxWidth()
    } else {
        modifier.width(rowWidth)
    }

    Box(modifier = widthModifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .vesselFocusBorder(RoundedCornerShape(12.dp))
                .vesselDpadLongPress(enabled = onQuickStatus != null, onShortClick = onClick) { showMenu = true }
                .combinedClickable(
                    onClick = onClick,
                    onLongClick = { if (onQuickStatus != null) showMenu = true },
                ),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(posterAspect)
                    .clip(RoundedCornerShape(12.dp))
                    .background(palette.bgElevated)
                    .border(1.dp, palette.border.copy(alpha = 0.45f), RoundedCornerShape(12.dp)),
            ) {
                if (!cardImageUrl.isNullOrBlank()) {
                    val imgModel = rememberSizedImageRequest(
                        url = cardImageUrl,
                        maxWidthDp = if (fillGridWidth) 360 else (rowWidth.value.toInt() + 60),
                        maxHeightDp = if (fillGridWidth) 320 else ((rowWidth.value / targetAspect).toInt() + 60),
                    )
                    AsyncImage(
                        model = imgModel,
                        contentDescription = item.title,
                        contentScale = ContentScale.Crop,
                        onError = {
                            if (isLandscape && !backdropFailed && !item.poster.isNullOrBlank() && cardImageUrl != item.poster) {
                                backdropFailed = true
                            }
                        },
                        modifier = Modifier.fillMaxSize(),
                    )
                }

                // Subtle top-right & bottom scrims for crisp overlay icons
                if ((!isTv && onQuickStatus != null) || (cards.showRating && (item.rating ?: 0f) > 0f)) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(34.dp)
                            .align(Alignment.TopCenter)
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color.Black.copy(alpha = 0.36f), Color.Transparent),
                                ),
                            ),
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(if (isLandscape) Modifier.fillMaxHeight(0.72f) else Modifier.height(42.dp))
                        .align(Alignment.BottomCenter)
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, Color.Black.copy(alpha = if (isLandscape) 0.84f else 0.72f)),
                            ),
                        ),
                )

                // Rating chip top-left
                if (cards.showRating) {
                    item.rating?.takeIf { it > 0f }?.let { score ->
                        Surface(
                            shape = RoundedCornerShape(7.dp),
                            color = Color.Black.copy(alpha = 0.62f),
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(6.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(
                                    horizontal = tokens.badgeHorizontalPadding,
                                    vertical = tokens.badgeVerticalPadding,
                                ),
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Star,
                                    contentDescription = null,
                                    tint = palette.warning,
                                    modifier = Modifier.size(tokens.badgeIconSize),
                                )
                                Spacer(modifier = Modifier.width(3.dp))
                                Text(
                                    text = String.format(Locale.US, "%.1f", score),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color.White,
                                )
                            }
                        }
                    }
                }

                if (isLandscape) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 9.dp),
                        contentAlignment = Alignment.BottomStart,
                    ) {
                        if (!cardLogoUrl.isNullOrBlank()) {
                            AsyncImage(
                                model = cardLogoUrl,
                                contentDescription = item.title,
                                contentScale = ContentScale.Fit,
                                alignment = Alignment.BottomStart,
                                onError = { logoFailed = true },
                                modifier = Modifier
                                    .fillMaxWidth(0.72f)
                                    .heightIn(max = 42.dp),
                            )
                        } else {
                            Text(
                                text = item.title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                } else if (cards.showContentType) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = Color.Black.copy(alpha = 0.60f),
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(6.dp),
                    ) {
                        Text(
                            text = if (item.isAnime) "ANIME" else item.type.uppercase(Locale.US),
                            style = MaterialTheme.typography.labelSmall,
                            fontSize = (10f * tokens.scale).sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White,
                            modifier = Modifier.padding(
                                horizontal = tokens.badgeHorizontalPadding,
                                vertical = tokens.badgeVerticalPadding,
                            ),
                        )
                    }
                }
            }

            if (!isLandscape) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    color = palette.textPrimary,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 2.dp),
                )
                if (cards.showYear && item.year != null) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = item.year.toString(),
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textMuted,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 2.dp),
                    )
                }
            }
        }

        // Quick status icon at top-right (hidden on Android TV; long-press opens status menu)
        if (onQuickStatus != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(4.dp),
            ) {
                if (!isTv) {
                    val iconTint = when (currentStatus) {
                        "completed" -> palette.success
                        "dropped" -> palette.danger
                        null -> Color.White.copy(alpha = 0.92f)
                        else -> palette.accent
                    }
                    val iconVec = when (currentStatus) {
                        "completed" -> Icons.Default.CheckCircle
                        null -> Icons.Outlined.BookmarkAdd
                        else -> Icons.Default.Bookmark
                    }
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(tokens.smallIconButtonSize)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.42f))
                            .vesselFocusBorder(CircleShape)
                            .clickable { showMenu = true },
                    ) {
                        Icon(
                            imageVector = iconVec,
                            contentDescription = VesselI18n.tr("media.quick_status"),
                            tint = iconTint,
                            modifier = Modifier.size((19f * tokens.scale).dp),
                        )
                    }
                }
                val firstStatusFocus = remember { FocusRequester() }
                var menuOpenedAtMs by remember { mutableStateOf(0L) }
                LaunchedEffect(showMenu) {
                    if (showMenu) {
                        menuOpenedAtMs = android.os.SystemClock.uptimeMillis()
                        delay(160)
                        runCatching { firstStatusFocus.requestFocus() }
                    }
                }
                if (showMenu) {
                    Dialog(onDismissRequest = { showMenu = false }) {
                        Surface(
                            shape = MaterialTheme.shapes.large,
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            border = BorderStroke(1.dp, palette.border.copy(alpha = 0.6f)),
                            shadowElevation = 18.dp,
                            modifier = Modifier
                                .widthIn(min = 250.dp, max = 360.dp)
                                .fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = item.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                HorizontalDivider(color = palette.border.copy(alpha = 0.35f))
                                listOf(
                                    "watching" to VesselI18n.tr("library.watching"),
                                    "plan_to_watch" to VesselI18n.tr("library.plan_to_watch"),
                                    "completed" to VesselI18n.tr("library.completed"),
                                    "on_hold" to VesselI18n.tr("library.on_hold"),
                                    "dropped" to VesselI18n.tr("library.dropped"),
                                ).forEachIndexed { idx, (statusKey, label) ->
                                    val isCurrent = currentStatus == statusKey
                                    Surface(
                                        shape = MaterialTheme.shapes.medium,
                                        color = if (isCurrent) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
                                        border = BorderStroke(
                                            1.dp,
                                            if (isCurrent) palette.accent.copy(alpha = 0.55f) else palette.border.copy(alpha = 0.35f),
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(MaterialTheme.shapes.medium)
                                            .then(if (idx == 0) Modifier.focusRequester(firstStatusFocus) else Modifier)
                                            .vesselFocusBorder(MaterialTheme.shapes.medium)
                                            .clickable {
                                                if (android.os.SystemClock.uptimeMillis() - menuOpenedAtMs >= 260L) {
                                                    showMenu = false
                                                    onQuickStatus(statusKey)
                                                }
                                            },
                                    ) {
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                                            color = if (isCurrent) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
                                        )
                                    }
                                }
                                VesselTextButton(
                                    onClick = { showMenu = false },
                                    modifier = Modifier.align(Alignment.End),
                                ) {
                                    Text(VesselI18n.tr("common.close"))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ContinueWatchingCard(
    entry: ContinueWatchingEntry,
    onResume: () -> Unit,
    onGoToDetails: () -> Unit,
    onEdit: () -> Unit,
    onRemove: () -> Unit,
    cardScalePercent: Int = 100,
    cwStyle: dev.falsis.vessel.data.ContinueWatchingStyle = dev.falsis.vessel.data.ContinueWatchingStyle(),
    pluginDisplayName: String? = null,
    modifier: Modifier = Modifier,
) {
    val palette = LocalVesselPalette.current
    val isTv = LocalIsTvDevice.current
    val cwTokens = LocalVesselUiTokens.current
    var showMenu by remember { mutableStateOf(false) }
    val p = entry.progress
    val ratio = if (p.durationMs > 0) (p.positionMs.toFloat() / p.durationMs).coerceIn(0.04f, 0.99f) else 0.15f
    val remainingMin = ((p.durationMs - p.positionMs).coerceAtLeast(0L) / 60_000L).toInt()
    val subtitleText = if (entry.mediaType == "movie") {
        p.title ?: p.media.nativeId
    } else {
        val prefix = "S${p.season} · E${p.episode}"
        val ep = p.episodeTitle?.takeIf { it.isNotBlank() }
        if (ep != null) "$prefix · $ep" else prefix
    }

    val cardFocus = rememberSafeFocusRequester()
    val editFocus = rememberSafeFocusRequester()
    val firstMenuFocus = remember { FocusRequester() }
    var menuOpenedAtMs by remember { mutableStateOf(0L) }

    LaunchedEffect(showMenu) {
        if (showMenu) {
            menuOpenedAtMs = android.os.SystemClock.uptimeMillis()
            delay(160)
            runCatching { firstMenuFocus.requestFocus() }
        }
    }

    val cwScale = cardScalePercent.coerceIn(70, 150) / 100f
    val sizeMul = when (cwStyle.cardSize) {
        "small" -> 0.80f
        "large" -> 1.22f
        else -> 1.0f
    }
    val baseWidthDp = when (cwStyle.layout) {
        "portrait_poster" -> if (isTv) 124.dp else 138.dp
        "compact_strip" -> if (isTv) 248.dp else 272.dp
        else -> if (isTv) 168.dp else 228.dp
    }
    val thumbAspect = when (cwStyle.layout) {
        "portrait_poster" -> 2f / 3f
        else -> 16f / 9f
    }
    val pctInt = (ratio * 100f).toInt().coerceIn(1, 99)
    val cardShape = RoundedCornerShape(12.dp)
    Box(modifier = modifier.width(baseWidthDp * cwScale * sizeMul)) {
        if (cwStyle.layout == "compact_strip") {
            val stripThumbW = (92.dp * sizeMul).coerceIn(72.dp, 124.dp)
            val stripThumbH = (58.dp * sizeMul).coerceIn(48.dp, 76.dp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(cardShape)
                    .background(palette.bgSurface)
                    .border(1.dp, palette.border.copy(alpha = 0.55f), cardShape)
                    .safeFocusRequester(cardFocus)
                    .focusProperties {
                        up = editFocus.orDefault()
                    }
                    .vesselFocusBorder(cardShape)
                    .vesselDpadLongPress(onShortClick = onResume) { showMenu = true }
                    .combinedClickable(
                        onClick = onResume,
                        onLongClick = { showMenu = true },
                    )
                    .padding(8.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .width(stripThumbW)
                        .height(stripThumbH)
                        .clip(RoundedCornerShape(8.dp))
                        .background(palette.bgElevated),
                ) {
                    val thumb = p.backdropUrl ?: p.posterUrl
                    if (!thumb.isNullOrBlank()) {
                        val thumbModel = rememberSizedImageRequest(
                            url = thumb,
                            maxWidthDp = stripThumbW.value.toInt() + 32,
                            maxHeightDp = stripThumbH.value.toInt() + 32,
                        )
                        AsyncImage(
                            model = thumbModel,
                            contentDescription = p.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                    if (cwStyle.showQuickPlayIcon) {
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.58f))
                                .align(Alignment.Center),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Default.PlayArrow,
                                contentDescription = VesselI18n.tr("details.resume"),
                                tint = Color.White,
                                modifier = Modifier.size(14.dp),
                            )
                        }
                    }
                    if (cwStyle.progressStyle == "percent_badge") {
                        Surface(
                            color = palette.accent,
                            shape = RoundedCornerShape(999.dp),
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(3.dp),
                        ) {
                            Text(
                                text = "$pctInt%",
                                style = MaterialTheme.typography.labelSmall,
                                fontSize = 8.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.Black,
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
                            )
                        }
                    } else {
                        LinearProgressIndicator(
                            progress = { ratio },
                            color = palette.accent,
                            trackColor = Color.White.copy(alpha = 0.25f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(if (cwStyle.progressStyle == "thick_bar") 5.dp else 3.dp)
                                .align(Alignment.BottomCenter),
                        )
                    }
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 22.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    if (cwStyle.showPluginBadge) {
                        Text(
                            text = pluginDisplayName?.takeIf { it.isNotBlank() } ?: p.media.pluginId,
                            style = MaterialTheme.typography.labelSmall,
                            fontSize = 9.sp,
                            color = palette.accent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Text(
                        text = p.title ?: p.media.nativeId,
                        style = MaterialTheme.typography.bodySmall,
                        fontSize = if (isTv) 12.sp else 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        color = palette.textPrimary,
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (cwStyle.showEpisodeCode) {
                            Text(
                                text = subtitleText,
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                color = palette.textMuted,
                                modifier = Modifier.weight(1f, fill = false),
                            )
                        }
                        if (cwStyle.showRemainingTime && remainingMin > 0) {
                            Text(
                                text = "${remainingMin}m",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.accent,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(cardShape)
                    .background(palette.bgSurface)
                    .border(1.dp, palette.border.copy(alpha = 0.5f), cardShape)
                    .safeFocusRequester(cardFocus)
                    .focusProperties {
                        up = editFocus.orDefault()
                    }
                    .vesselFocusBorder(cardShape)
                    .vesselDpadLongPress(onShortClick = onResume) { showMenu = true }
                    .combinedClickable(
                        onClick = onResume,
                        onLongClick = { showMenu = true },
                    )
                    .padding(6.dp),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(thumbAspect)
                        .clip(RoundedCornerShape(8.dp))
                        .background(palette.bgElevated),
                ) {
                    val thumb = if (cwStyle.layout == "portrait_poster") {
                        p.posterUrl ?: p.backdropUrl
                    } else {
                        p.backdropUrl ?: p.posterUrl
                    }
                    if (!thumb.isNullOrBlank()) {
                        val thumbModel = rememberSizedImageRequest(
                            url = thumb,
                            maxWidthDp = (baseWidthDp * cwScale * sizeMul).value.toInt() + 40,
                            maxHeightDp = (((baseWidthDp * cwScale * sizeMul).value / thumbAspect).toInt() + 40),
                        )
                        AsyncImage(
                            model = thumbModel,
                            contentDescription = p.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }

                    if (cwStyle.showPluginBadge) {
                        Surface(
                            color = Color.Black.copy(alpha = 0.72f),
                            shape = RoundedCornerShape(6.dp),
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(if (isTv) 5.dp else 6.dp),
                        ) {
                            Text(
                                text = pluginDisplayName?.takeIf { it.isNotBlank() } ?: p.media.pluginId,
                                style = MaterialTheme.typography.labelSmall,
                                fontSize = 9.5.sp,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                            )
                        }
                    }

                    if (cwStyle.showQuickPlayIcon) {
                        Box(
                            modifier = Modifier
                                .size((if (isTv) 32f else 38f * cwTokens.scale).dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.56f))
                                .align(Alignment.Center),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Default.PlayArrow,
                                contentDescription = VesselI18n.tr("details.resume"),
                                tint = Color.White,
                                modifier = Modifier.size((if (isTv) 17f else 20f * cwTokens.scale).dp),
                            )
                        }
                    }

                    if (cwStyle.showRemainingTime && remainingMin > 0) {
                        Surface(
                            color = Color.Black.copy(alpha = 0.72f),
                            shape = RoundedCornerShape(7.dp),
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(if (isTv) 6.dp else 8.dp),
                        ) {
                            Text(
                                text = "${remainingMin}m",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                modifier = Modifier.padding(
                                    horizontal = cwTokens.badgeHorizontalPadding,
                                    vertical = cwTokens.badgeVerticalPadding,
                                ),
                            )
                        }
                    }

                    if (cwStyle.progressStyle == "percent_badge") {
                        Surface(
                            color = palette.accent,
                            shape = RoundedCornerShape(999.dp),
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(if (isTv) 6.dp else 8.dp),
                        ) {
                            Text(
                                text = "$pctInt%",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color.Black,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                    } else {
                        LinearProgressIndicator(
                            progress = { ratio },
                            color = palette.accent,
                            trackColor = Color.White.copy(alpha = 0.25f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(if (cwStyle.progressStyle == "thick_bar") 6.dp else 3.5.dp)
                                .align(Alignment.BottomCenter),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = p.title ?: p.media.nativeId,
                    style = MaterialTheme.typography.bodySmall,
                    fontSize = if (isTv) 12.sp else 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = palette.textPrimary,
                    modifier = Modifier.padding(horizontal = 2.dp),
                )
                if (cwStyle.showEpisodeCode) {
                    Text(
                        text = subtitleText,
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        color = palette.textMuted,
                        modifier = Modifier.padding(horizontal = 2.dp),
                    )
                }
            }
        }

        // D-Pad accessible Edit button at top-right (reachable via D-Pad Up from card)
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(if (isTv) 4.dp else 6.dp)
                .size(cwTokens.smallIconButtonSize)
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.58f))
                .safeFocusRequester(editFocus)
                .focusProperties {
                    down = cardFocus.orDefault()
                }
                .vesselFocusBorder(CircleShape)
                .clickable { onEdit() },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Default.Edit,
                contentDescription = VesselI18n.tr("home.edit_cw"),
                tint = Color.White,
                modifier = Modifier.size((15f * cwTokens.scale).dp),
            )
        }

        if (showMenu) {
            Dialog(onDismissRequest = { showMenu = false }) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = palette.bgSurface,
                    border = BorderStroke(1.dp, palette.border.copy(alpha = 0.6f)),
                    shadowElevation = 24.dp,
                    modifier = Modifier
                        .widthIn(min = 260.dp, max = 380.dp)
                        .fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                            modifier = Modifier.padding(bottom = 4.dp),
                        ) {
                            Text(
                                text = p.title ?: p.media.nativeId,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = palette.textPrimary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = if (remainingMin > 0) "$subtitleText · ${remainingMin}m" else subtitleText,
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.textMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        HorizontalDivider(color = palette.border.copy(alpha = 0.35f))

                        val resumeLabel = if (p.positionMs > 0L && !p.completed) {
                            VesselI18n.tr("details.resume")
                        } else {
                            VesselI18n.tr("details.watch")
                        }
                        val actionRows = listOf(
                            Triple(resumeLabel, Icons.Default.PlayArrow, true to false) to {
                                showMenu = false
                                onResume()
                            },
                            Triple(VesselI18n.tr("home.go_to_details"), Icons.Default.Info, false to false) to {
                                showMenu = false
                                onGoToDetails()
                            },
                            Triple(VesselI18n.tr("home.edit_cw"), Icons.Default.Edit, false to false) to {
                                showMenu = false
                                onEdit()
                            },
                            Triple(VesselI18n.tr("common.remove"), Icons.Default.Delete, false to true) to {
                                showMenu = false
                                onRemove()
                            },
                            Triple(VesselI18n.tr("common.close"), Icons.Default.Close, false to false) to {
                                showMenu = false
                            },
                        )

                        actionRows.forEachIndexed { idx, (meta, onAction) ->
                            val (label, iconVec, flags) = meta
                            val (isPrimary, isDanger) = flags
                            val rowBg = when {
                                isPrimary -> palette.accent.copy(alpha = 0.16f)
                                isDanger -> palette.danger.copy(alpha = 0.10f)
                                else -> palette.bgElevated.copy(alpha = 0.65f)
                            }
                            val rowTint = when {
                                isPrimary -> palette.accent
                                isDanger -> palette.danger
                                else -> palette.textPrimary
                            }
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = rowBg,
                                border = BorderStroke(
                                    1.dp,
                                    if (isPrimary) palette.accent.copy(alpha = 0.45f) else palette.border.copy(alpha = 0.35f),
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .then(if (idx == 0) Modifier.focusRequester(firstMenuFocus) else Modifier)
                                    .vesselFocusBorder(RoundedCornerShape(12.dp))
                                    .clickable {
                                        if (android.os.SystemClock.uptimeMillis() - menuOpenedAtMs >= 260L) {
                                            onAction()
                                        }
                                    },
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                ) {
                                    Icon(
                                        imageVector = iconVec,
                                        contentDescription = null,
                                        tint = rowTint,
                                        modifier = Modifier.size(19.dp),
                                    )
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = if (isPrimary) FontWeight.Bold else FontWeight.Medium,
                                        color = rowTint,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun DomainPromptDialog(
    prompt: DomainPermissionPrompt,
    onRespond: (allow: Boolean, permanent: Boolean) -> Unit,
) {
    AlertDialog(
        onDismissRequest = { onRespond(false, false) },
        title = { Text(VesselI18n.tr("overlay.domain_title")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("${prompt.pluginId} → ${prompt.domain}", fontWeight = FontWeight.Bold)
                prompt.url?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                VesselOutlinedButton(onClick = { onRespond(true, false) }) {
                    Text(VesselI18n.tr("overlay.allow_once"))
                }
                VesselButton(onClick = { onRespond(true, true) }) {
                    Text(VesselI18n.tr("overlay.allow_always"))
                }
            }
        },
        dismissButton = {
            VesselTextButton(onClick = { onRespond(false, false) }) {
                Text(VesselI18n.tr("overlay.reject"))
            }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VesselPullToRefreshBox(
    enabled: Boolean,
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    if (enabled) {
        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = onRefresh,
            modifier = modifier,
            content = content,
        )
    } else {
        Box(modifier = modifier, content = content)
    }
}
