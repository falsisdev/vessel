package dev.falsis.vessel.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.falsis.vessel.data.ContinueWatchingStyle
import dev.falsis.vessel.ui.theme.LocalVesselPalette

@Composable
fun UiAppearancePreviewSkeleton(
    cornerStyle: String = "rounded",
    density: String = "comfortable",
    modifier: Modifier = Modifier,
) {
    val palette = LocalVesselPalette.current
    val radius = when (cornerStyle) {
        "sharp" -> 4.dp
        "pill" -> 18.dp
        else -> 10.dp
    }
    val gap = when (density) {
        "compact" -> 4.dp
        "spacious" -> 10.dp
        else -> 7.dp
    }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(radius))
            .background(palette.bgBase)
            .border(1.dp, palette.border.copy(alpha = 0.6f), RoundedCornerShape(radius))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(gap),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(Modifier.size(8.dp).clip(CircleShape).background(palette.accent))
            Box(Modifier.width(72.dp).height(7.dp).clip(RoundedCornerShape(4.dp)).background(palette.textPrimary.copy(alpha = 0.28f)))
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap)) {
            repeat(3) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(radius))
                        .background(palette.bgSurface)
                        .border(1.dp, palette.border.copy(alpha = 0.5f), RoundedCornerShape(radius))
                        .padding(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(34.dp)
                            .clip(RoundedCornerShape((radius.value * 0.6f).dp))
                            .background(palette.accent.copy(alpha = 0.25f)),
                    )
                    Box(Modifier.fillMaxWidth(0.8f).height(6.dp).clip(RoundedCornerShape(3.dp)).background(palette.textPrimary.copy(alpha = 0.26f)))
                    Box(Modifier.fillMaxWidth(0.5f).height(5.dp).clip(RoundedCornerShape(3.dp)).background(palette.textMuted.copy(alpha = 0.22f)))
                }
            }
        }
    }
}

@Composable
fun ContinueWatchingPreviewSkeleton(
    style: ContinueWatchingStyle,
    modifier: Modifier = Modifier,
) {
    val palette = LocalVesselPalette.current
    val shape = RoundedCornerShape(10.dp)
    val thumbHeight = when (style.layout) {
        "portrait_poster" -> 96.dp
        "compact_strip" -> 48.dp
        else -> 68.dp
    }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(palette.bgBase)
            .border(1.dp, palette.border.copy(alpha = 0.6f), shape)
            .padding(10.dp),
    ) {
        val sizeFactor = when (style.cardSize) {
            "small" -> 0.82f
            "large" -> 1.18f
            else -> 1.0f
        }
        val cardWidth = when (style.layout) {
            "portrait_poster" -> (118.dp * sizeFactor)
            "compact_strip" -> (236.dp * sizeFactor).coerceAtMost(290.dp)
            else -> (196.dp * sizeFactor)
        }
        if (style.layout == "compact_strip") {
            Row(
                modifier = Modifier
                    .width(cardWidth)
                    .clip(shape)
                    .background(palette.bgSurface)
                    .border(1.dp, palette.border.copy(alpha = 0.5f), shape)
                    .padding(6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .width(74.dp)
                        .height(thumbHeight)
                        .clip(RoundedCornerShape(7.dp))
                        .background(palette.accent.copy(alpha = 0.28f)),
                ) {
                    if (style.showQuickPlayIcon) {
                        Icon(
                            Icons.Default.PlayArrow,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.align(Alignment.Center).size(18.dp),
                        )
                    }
                    if (style.progressStyle != "percent_badge") {
                        Box(
                            Modifier
                                .align(Alignment.BottomStart)
                                .fillMaxWidth(0.64f)
                                .height(if (style.progressStyle == "thick_bar") 5.dp else 3.dp)
                                .background(palette.accent),
                        )
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Box(Modifier.width(96.dp).height(7.dp).clip(RoundedCornerShape(3.dp)).background(palette.textPrimary.copy(alpha = 0.3f)))
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (style.showEpisodeCode) {
                            Text("S01·B04", fontSize = 9.sp, color = palette.textPrimary)
                        }
                        if (style.showRemainingTime) {
                            Text("18 dk", fontSize = 9.sp, color = palette.textMuted)
                        }
                    }
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .width(cardWidth)
                    .clip(shape)
                    .background(palette.bgSurface)
                    .border(1.dp, palette.border.copy(alpha = 0.5f), shape)
                    .padding(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(thumbHeight)
                        .clip(RoundedCornerShape(7.dp))
                        .background(palette.accent.copy(alpha = 0.28f)),
                ) {
                    if (style.showPluginBadge) {
                        Text(
                            "Anthology+",
                            fontSize = 8.sp,
                            color = Color.White,
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(4.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(Color.Black.copy(alpha = 0.65f))
                                .padding(horizontal = 4.dp, vertical = 1.dp),
                        )
                    }
                    if (style.showQuickPlayIcon) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.Center)
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.55f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                        }
                    }
                    if (style.progressStyle == "percent_badge") {
                        Text(
                            "64%",
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.Black,
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(4.dp)
                                .clip(CircleShape)
                                .background(palette.accent)
                                .padding(horizontal = 5.dp, vertical = 1.dp),
                        )
                    } else {
                        Box(
                            Modifier
                                .align(Alignment.BottomStart)
                                .fillMaxWidth()
                                .height(if (style.progressStyle == "thick_bar") 6.dp else 3.dp)
                                .background(Color.White.copy(alpha = 0.22f)),
                        ) {
                            Box(Modifier.fillMaxWidth(0.64f).height(6.dp).background(palette.accent))
                        }
                    }
                }
                Box(Modifier.fillMaxWidth(0.75f).height(7.dp).clip(RoundedCornerShape(3.dp)).background(palette.textPrimary.copy(alpha = 0.3f)))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (style.showEpisodeCode) {
                        Text("S01 · B04", style = MaterialTheme.typography.labelSmall, fontSize = 9.sp, color = palette.textPrimary)
                    }
                    if (style.showRemainingTime) {
                        Text("18 dk kaldı", style = MaterialTheme.typography.labelSmall, fontSize = 9.sp, color = palette.textMuted)
                    }
                }
            }
        }
    }
}
