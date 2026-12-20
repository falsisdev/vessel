package dev.falsis.vessel.tv.ui

import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.util.Log
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Star
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Border
import androidx.tv.material3.Button
import androidx.tv.material3.ButtonDefaults
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Glow
import androidx.tv.material3.Icon
import androidx.tv.material3.OutlinedButton
import androidx.tv.material3.OutlinedButtonDefaults
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import dev.falsis.vessel.ui.theme.LocalVesselPalette

@Composable
fun TvImmersiveBackdrop(
    imageUrl: String?,
    modifier: Modifier = Modifier,
) {
    val palette = LocalVesselPalette.current
    val baseBg = Color(0xFF0A0C12)
    Box(modifier = modifier.fillMaxSize().background(baseBg)) {
        // Subtle ambient radial accent glow so even when a backdrop is missing, it feels deep and cinematic
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        0.0f to palette.accent.copy(alpha = 0.14f),
                        0.55f to palette.bgSurface.copy(alpha = 0.25f),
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
                    alpha = 0.62f,
                    onError = { err ->
                        Log.w("TvImage", "Backdrop failed ($url): ${err.result.throwable}")
                    },
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
        // Left-to-right cinematic vignette: crisp text on the left, vivid artwork on the right
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        0.0f to baseBg.copy(alpha = 0.94f),
                        0.32f to baseBg.copy(alpha = 0.64f),
                        0.62f to baseBg.copy(alpha = 0.16f),
                        1.0f to Color.Transparent,
                    ),
                ),
        )
        // Bottom vignette for crystal-clear shelf titles and posters
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to Color.Transparent,
                        0.38f to baseBg.copy(alpha = 0.14f),
                        0.72f to baseBg.copy(alpha = 0.88f),
                        1.0f to baseBg,
                    ),
                ),
        )
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun TvMediaCard(
    title: String,
    posterUrl: String?,
    subtitle: String? = null,
    rating: Float? = null,
    width: Dp = 156.dp,
    aspectRatio: Float = 2f / 3f,
    onFocused: () -> Unit = {},
    onClick: () -> Unit,
) {
    val palette = LocalVesselPalette.current
    var isFocused by remember { mutableStateOf(false) }
    var imageFailed by remember(posterUrl) { mutableStateOf(false) }

    Column(
        modifier = Modifier.width(width),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Surface(
            onClick = onClick,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(aspectRatio)
                .onFocusChanged {
                    isFocused = it.isFocused
                    if (it.isFocused) onFocused()
                },
            scale = ClickableSurfaceDefaults.scale(focusedScale = 1.07f),
            border = ClickableSurfaceDefaults.border(
                border = Border(
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.10f)),
                    shape = RoundedCornerShape(14.dp),
                ),
                focusedBorder = Border(
                    border = BorderStroke(2.5.dp, Color.White),
                    shape = RoundedCornerShape(14.dp),
                ),
            ),
            glow = ClickableSurfaceDefaults.glow(
                focusedGlow = Glow(
                    elevationColor = palette.accent.copy(alpha = 0.60f),
                    elevation = 16.dp,
                ),
            ),
            shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(14.dp)),
            colors = ClickableSurfaceDefaults.colors(
                containerColor = Color(0xFF151924),
                focusedContainerColor = Color(0xFF1C2232),
            ),
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                // Styled placeholder behind the image (visible while loading or if missing)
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
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(12.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Default.Movie,
                                contentDescription = null,
                                tint = Color.White.copy(alpha = 0.30f),
                                modifier = Modifier.size(32.dp),
                            )
                            Text(
                                text = title,
                                fontSize = 11.sp,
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

                if (rating != null && rating > 0f) {
                    Row(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(8.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(Color.Black.copy(alpha = 0.78f))
                            .padding(horizontal = 7.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Star,
                            contentDescription = null,
                            tint = Color(0xFFFACC15),
                            modifier = Modifier.size(11.dp),
                        )
                        Text(
                            text = String.format("%.1f", rating),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                        )
                    }
                }
            }
        }
        Text(
            text = title,
            fontSize = 13.sp,
            fontWeight = if (isFocused) FontWeight.Bold else FontWeight.Medium,
            color = if (isFocused) Color.White else Color.White.copy(alpha = 0.85f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (!subtitle.isNullOrBlank()) {
            Text(
                text = subtitle,
                fontSize = 11.sp,
                color = Color.White.copy(alpha = 0.56f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun TvPrimaryButton(
    label: String,
    icon: ImageVector? = null,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val palette = LocalVesselPalette.current
    val onAccent = if (palette.accent.luminance() > 0.45f) Color(0xFF0A0C12) else Color.White
    Button(
        onClick = onClick,
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 22.dp, vertical = 11.dp),
        colors = ButtonDefaults.colors(
            containerColor = palette.accent,
            contentColor = onAccent,
            focusedContainerColor = Color.White,
            focusedContentColor = Color(0xFF0A0C12),
        ),
        glow = ButtonDefaults.glow(
            focusedGlow = Glow(
                elevationColor = Color.White.copy(alpha = 0.35f),
                elevation = 12.dp,
            ),
        ),
        scale = ButtonDefaults.scale(focusedScale = 1.05f),
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(label, fontWeight = FontWeight.Bold, fontSize = 14.sp)
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun TvSecondaryButton(
    label: String,
    icon: ImageVector? = null,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 11.dp),
        colors = OutlinedButtonDefaults.colors(
            containerColor = Color.White.copy(alpha = 0.10f),
            contentColor = Color.White.copy(alpha = 0.92f),
            focusedContainerColor = Color.White.copy(alpha = 0.22f),
            focusedContentColor = Color.White,
        ),
        border = OutlinedButtonDefaults.border(
            border = Border(BorderStroke(1.dp, Color.White.copy(alpha = 0.22f))),
            focusedBorder = Border(BorderStroke(2.dp, Color.White)),
        ),
        scale = OutlinedButtonDefaults.scale(focusedScale = 1.04f),
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(label, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
    }
}

@Composable
fun TvQrCodeImage(
    content: String,
    size: Dp = 180.dp,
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
            .clip(RoundedCornerShape(14.dp))
            .background(Color.White)
            .padding(10.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = "QR Code",
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}
