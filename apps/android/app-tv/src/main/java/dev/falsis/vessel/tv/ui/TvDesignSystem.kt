package dev.falsis.vessel.tv.ui

import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.util.Log
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil3.compose.AsyncImage
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import dev.falsis.vessel.data.CardPreferences
import dev.falsis.vessel.ui.i18n.VesselI18n
import dev.falsis.vessel.ui.theme.LocalVesselPalette

/**
 * Prevents Compose 1.8+ LazyRow / LazyColumn / LazyVerticalGrid scrollable containers
 * (which attach an internal scrollingContainer FocusableNode on Android 15+/16) from
 * holding D-Pad focus as an invisible black-hole stop: the instant the container itself
 * receives direct focus (`isFocused == true`), it immediately forwards focus into its
 * first focusable child (`FocusDirection.Enter` / `FocusDirection.Next`).
 */
@Composable
fun Modifier.tvLazyFocusPassThrough(): Modifier {
    val focusManager = LocalFocusManager.current
    return this.onFocusChanged { state ->
        if (state.isFocused) {
            if (!focusManager.moveFocus(FocusDirection.Enter)) {
                focusManager.moveFocus(FocusDirection.Next)
            }
        }
    }
}

/**
 * Rock-solid Compose 1.8+ TV focusable surface.
 * Uses standard Material3 Surface + clickable() (which provides native D-Pad focusability,
 * directional traversal, and DPAD_CENTER/ENTER click handling) without the tv-material 1.0.1
 * ClickableSurface focus bug.
 */
@Composable
fun TvFocusableSurface(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(10.dp),
    containerColor: Color = Color(0xFF141824),
    focusedContainerColor: Color = Color(0xFF1F2638),
    contentColor: Color = Color.White,
    focusedContentColor: Color = Color.White,
    borderColor: Color = Color.White.copy(alpha = 0.10f),
    focusedBorderColor: Color = Color.White,
    borderWidth: Dp = 1.dp,
    focusedBorderWidth: Dp = 2.dp,
    focusedScale: Float = 1.04f,
    onFocusedChange: (Boolean) -> Unit = {},
    content: @Composable BoxScope.(isFocused: Boolean) -> Unit,
) {
    var isFocused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (isFocused) focusedScale else 1f,
        animationSpec = tween(durationMillis = 130),
        label = "tv_focus_scale",
    )
    val bg by animateColorAsState(
        targetValue = if (isFocused) focusedContainerColor else containerColor,
        animationSpec = tween(durationMillis = 130),
        label = "tv_focus_bg",
    )
    val fg by animateColorAsState(
        targetValue = if (isFocused) focusedContentColor else contentColor,
        animationSpec = tween(durationMillis = 130),
        label = "tv_focus_fg",
    )
    val borderStroke = if (isFocused) {
        BorderStroke(focusedBorderWidth, focusedBorderColor)
    } else if (borderColor.alpha > 0f && borderWidth > 0.dp) {
        BorderStroke(borderWidth, borderColor)
    } else {
        null
    }

    Surface(
        shape = shape,
        color = bg,
        contentColor = fg,
        border = borderStroke,
        shadowElevation = if (isFocused) 12.dp else 0.dp,
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            .onFocusChanged {
                val now = it.isFocused
                if (now != isFocused) {
                    isFocused = now
                    onFocusedChange(now)
                }
            }
            .clickable(onClick = onClick),
    ) {
        CompositionLocalProvider(LocalContentColor provides fg) {
            Box(contentAlignment = Alignment.CenterStart) {
                content(isFocused)
            }
        }
    }
}

@Composable
fun TvImmersiveBackdrop(
    imageUrl: String?,
    modifier: Modifier = Modifier,
    vividHero: Boolean = false,
) {
    val palette = LocalVesselPalette.current
    val baseBg = Color(0xFF0A0C12)
    Box(modifier = modifier.fillMaxSize().background(baseBg)) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        0.0f to palette.accent.copy(alpha = 0.14f),
                        0.55f to palette.bgSurface.copy(alpha = 0.22f),
                        1.0f to baseBg,
                    ),
                ),
        )
        Crossfade(
            targetState = imageUrl,
            animationSpec = tween(420),
            label = "tv_backdrop_fade",
        ) { url ->
            if (!url.isNullOrBlank()) {
                AsyncImage(
                    model = url,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    alignment = Alignment.TopCenter,
                    alpha = if (vividHero) 0.88f else 0.56f,
                    onError = { err ->
                        Log.w("TvImage", "Backdrop failed ($url): ${err.result.throwable}")
                    },
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        0.0f to baseBg.copy(alpha = if (vividHero) 0.86f else 0.94f),
                        0.32f to baseBg.copy(alpha = if (vividHero) 0.42f else 0.62f),
                        0.66f to baseBg.copy(alpha = if (vividHero) 0.06f else 0.16f),
                        1.0f to Color.Transparent,
                    ),
                ),
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to Color.Transparent,
                        0.52f to baseBg.copy(alpha = if (vividHero) 0.12f else 0.24f),
                        0.82f to baseBg.copy(alpha = 0.86f),
                        1.0f to baseBg,
                    ),
                ),
        )
    }
}

fun tvCardAspectRatio(prefs: CardPreferences): Float = when (prefs.aspectRatio) {
    "poster_3x4" -> 3f / 4f
    "landscape_16x9" -> 16f / 9f
    "square_1x1" -> 1f
    else -> 2f / 3f
}

fun tvCardBaseWidth(prefs: CardPreferences): Dp {
    val scale = (prefs.scalePercent.coerceIn(75, 130) / 100f)
    val base = when (prefs.aspectRatio) {
        "landscape_16x9" -> 186f
        "square_1x1" -> 132f
        else -> 122f
    }
    return (base * scale).dp
}

@Composable
fun TvMediaCard(
    title: String,
    posterUrl: String?,
    subtitle: String? = null,
    rating: Float? = null,
    badge: String? = null,
    progressFraction: Float? = null,
    cardPrefs: CardPreferences = CardPreferences(),
    width: Dp? = null,
    aspectRatio: Float? = null,
    onFocused: () -> Unit = {},
    onClick: () -> Unit,
) {
    val palette = LocalVesselPalette.current
    val resolvedWidth = width ?: tvCardBaseWidth(cardPrefs)
    val resolvedRatio = aspectRatio ?: tvCardAspectRatio(cardPrefs)
    var isFocused by remember { mutableStateOf(false) }
    var imageFailed by remember(posterUrl) { mutableStateOf(false) }

    Column(
        modifier = Modifier.width(resolvedWidth),
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        TvFocusableSurface(
            onClick = onClick,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(resolvedRatio),
            shape = RoundedCornerShape(10.dp),
            containerColor = Color(0xFF151924),
            focusedContainerColor = Color(0xFF1C2232),
            borderColor = Color.White.copy(alpha = 0.10f),
            focusedBorderColor = Color.White,
            focusedBorderWidth = 2.5.dp,
            focusedScale = 1.06f,
            onFocusedChange = { focused ->
                isFocused = focused
                if (focused) onFocused()
            },
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color(0xFF1A2030), Color(0xFF10131D)),
                            ),
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    if (posterUrl.isNullOrBlank() || imageFailed) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.padding(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Default.Movie,
                                contentDescription = null,
                                tint = Color.White.copy(alpha = 0.28f),
                                modifier = Modifier.size(24.dp),
                            )
                            Text(
                                text = title,
                                fontSize = 10.sp,
                                color = Color.White.copy(alpha = 0.45f),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }

                if (!posterUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = posterUrl,
                        contentDescription = title,
                        contentScale = ContentScale.Crop,
                        onError = { err ->
                            imageFailed = true
                            Log.w("TvImage", "Poster failed ($posterUrl): ${err.result.throwable}")
                        },
                        onSuccess = { imageFailed = false },
                        modifier = Modifier.fillMaxSize(),
                    )
                }

                if (cardPrefs.showRating && rating != null && rating > 0f) {
                    Row(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(5.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(Color.Black.copy(alpha = 0.78f))
                            .padding(horizontal = 5.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Star,
                            contentDescription = null,
                            tint = Color(0xFFFACC15),
                            modifier = Modifier.size(10.dp),
                        )
                        Text(
                            text = String.format("%.1f", rating),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                        )
                    }
                }

                if (!badge.isNullOrBlank()) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(5.dp)
                            .clip(RoundedCornerShape(5.dp))
                            .background(Color.Black.copy(alpha = 0.78f))
                            .padding(horizontal = 5.dp, vertical = 2.dp),
                    ) {
                        Text(
                            text = badge,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1,
                        )
                    }
                }

                if (progressFraction != null && progressFraction > 0f) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .fillMaxWidth()
                            .background(Color.Black.copy(alpha = 0.55f)),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(progressFraction.coerceIn(0.03f, 1f))
                                .padding(vertical = 1.5.dp)
                                .background(palette.accent),
                        )
                    }
                }
            }
        }
        Text(
            text = title,
            fontSize = 12.sp,
            fontWeight = if (isFocused) FontWeight.Bold else FontWeight.Medium,
            color = if (isFocused) Color.White else Color.White.copy(alpha = 0.86f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (!subtitle.isNullOrBlank()) {
            Text(
                text = subtitle,
                fontSize = 10.sp,
                color = Color.White.copy(alpha = 0.56f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun TvPrimaryButton(
    label: String,
    icon: ImageVector? = null,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val palette = LocalVesselPalette.current
    val onAccent = if (palette.accent.luminance() > 0.45f) Color(0xFF0A0C12) else Color.White
    TvFocusableSurface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(999.dp),
        containerColor = palette.accent,
        focusedContainerColor = Color.White,
        contentColor = onAccent,
        focusedContentColor = Color(0xFF0A0C12),
        borderColor = Color.Transparent,
        focusedBorderColor = Color.White,
        focusedBorderWidth = 2.dp,
        focusedScale = 1.05f,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon != null) {
                Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp))
                if (label.isNotBlank()) Spacer(Modifier.width(6.dp))
            }
            if (label.isNotBlank()) {
                Text(label, fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1)
            }
        }
    }
}

@Composable
fun TvSecondaryButton(
    label: String,
    icon: ImageVector? = null,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    TvFocusableSurface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(999.dp),
        containerColor = Color.White.copy(alpha = 0.12f),
        focusedContainerColor = Color.White,
        contentColor = Color.White.copy(alpha = 0.92f),
        focusedContentColor = Color(0xFF0A0C12),
        borderColor = Color.White.copy(alpha = 0.22f),
        focusedBorderColor = Color.White,
        focusedBorderWidth = 2.dp,
        focusedScale = 1.04f,
    ) {
        Row(
            modifier = Modifier.padding(
                horizontal = if (label.isBlank()) 10.dp else 14.dp,
                vertical = 9.dp,
            ),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon != null) {
                Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp))
                if (label.isNotBlank()) Spacer(Modifier.width(6.dp))
            }
            if (label.isNotBlank()) {
                Text(label, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, maxLines = 1)
            }
        }
    }
}

@Composable
fun TvFilterChip(
    label: String,
    selected: Boolean,
    icon: ImageVector? = null,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val palette = LocalVesselPalette.current
    TvFocusableSurface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(999.dp),
        containerColor = if (selected) palette.accent.copy(alpha = 0.24f) else Color.White.copy(alpha = 0.08f),
        focusedContainerColor = Color.White,
        contentColor = if (selected) Color.White else Color.White.copy(alpha = 0.80f),
        focusedContentColor = Color(0xFF0A0C12),
        borderColor = if (selected) palette.accent else Color.White.copy(alpha = 0.14f),
        focusedBorderColor = Color.White,
        focusedBorderWidth = 2.dp,
        focusedScale = 1.04f,
    ) {
        Row(
            modifier = Modifier.padding(
                horizontal = if (label.isBlank()) 9.dp else 12.dp,
                vertical = 6.dp,
            ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            if (icon != null) {
                Icon(icon, contentDescription = null, modifier = Modifier.size(14.dp))
            }
            if (label.isNotBlank()) {
                Text(
                    text = label,
                    fontSize = 12.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
fun TvModalDialog(
    onDismissRequest: () -> Unit,
    maxWidth: Dp = 580.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(
            dismissOnBackPress = true,
            dismissOnClickOutside = true,
            usePlatformDefaultWidth = false,
        ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.72f))
                .padding(28.dp),
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                color = Color(0xFF141824),
                contentColor = Color.White,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
                shadowElevation = 24.dp,
                modifier = Modifier.widthIn(min = 380.dp, max = maxWidth),
            ) {
                Column(
                    modifier = Modifier.padding(22.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    content = content,
                )
            }
        }
    }
}

@Composable
fun TvVesselLogoMark(modifier: Modifier = Modifier) {
    val palette = LocalVesselPalette.current
    Canvas(modifier = modifier) {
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
            color = Color.White.copy(alpha = 0.92f),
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
        drawPath(path = hull, color = Color.White)
    }
}

@Composable
fun TvQrCodeImage(
    content: String,
    size: Dp = 172.dp,
    modifier: Modifier = Modifier,
) {
    val bitmap = remember(content) {
        runCatching {
            val px = 420
            val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, px, px)
            val bmp = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888)
            for (x in 0 until px) {
                for (y in 0 until px) {
                    bmp.setPixel(x, y, if (matrix[x, y]) AndroidColor.BLACK else AndroidColor.WHITE)
                }
            }
            bmp
        }.getOrNull()
    }
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(12.dp))
            .background(Color.White)
            .padding(8.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = VesselI18n.tr("common.qr_code"),
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}
