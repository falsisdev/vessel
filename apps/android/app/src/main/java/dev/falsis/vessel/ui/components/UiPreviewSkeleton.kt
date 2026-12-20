package dev.falsis.vessel.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.falsis.vessel.data.ContinueWatchingStyle
import dev.falsis.vessel.ui.theme.LocalVesselPalette

@Composable
fun UiAppearancePreviewSkeleton(
    cornerStyle: String = "rounded",
    density: String = "comfortable",
    aspectRatioKey: String = "poster_2x3",
    scalePercent: Int = 100,
    showRating: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val palette = LocalVesselPalette.current
    val radius = when (cornerStyle) {
        "sharp" -> 4.dp
        "pill" -> 18.dp
        else -> 11.dp
    }
    val gap = when (density) {
        "compact" -> 5.dp
        "spacious" -> 11.dp
        else -> 8.dp
    }
    val ratio = when (aspectRatioKey) {
        "portrait_3x4" -> 3f / 4f
        "portrait_4x5" -> 4f / 5f
        "square", "square_1x1" -> 1f
        "classic_4x3" -> 4f / 3f
        "wide_16x9", "landscape_16x9" -> 16f / 9f
        "cinema_21x9" -> 21f / 9f
        else -> 2f / 3f
    }
    val factor = (scalePercent.coerceIn(70, 150) / 100f)
    val cardWidth = (92.dp * factor).coerceIn(66.dp, 134.dp)

    val titles = listOf("Dune: Part Two", "Severance", "Arcane")
    val ratings = listOf("8.8", "8.7", "9.0")
    val years = listOf("2024", "2025", "2024")
    val gradients = listOf(
        listOf(Color(0xFF4F46E5), Color(0xFF1E1B4B)),
        listOf(Color(0xFF0E7490), Color(0xFF082F49)),
        listOf(Color(0xFF9333EA), Color(0xFF3B0764)),
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(palette.bgBase)
            .border(1.dp, palette.border.copy(alpha = 0.65f), RoundedCornerShape(14.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(gap),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(Modifier.size(7.dp).clip(CircleShape).background(palette.accent))
            Text(
                text = "Popüler Seçkiler",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = palette.textPrimary,
            )
            Text(
                text = "${scalePercent}%",
                style = MaterialTheme.typography.labelSmall,
                color = palette.accent,
                modifier = Modifier.padding(start = 4.dp),
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
            repeat(3) { idx ->
                Column(
                    modifier = Modifier.width(cardWidth),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(ratio)
                            .clip(RoundedCornerShape(radius))
                            .background(Brush.verticalGradient(gradients[idx]))
                            .border(1.dp, palette.border.copy(alpha = 0.45f), RoundedCornerShape(radius)),
                    ) {
                        if (showRating) {
                            Row(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(5.dp)
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(Color.Black.copy(alpha = 0.72f))
                                    .padding(horizontal = 5.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Icon(Icons.Default.Star, contentDescription = null, tint = Color(0xFFFACC15), modifier = Modifier.size(9.dp))
                                Text(ratings[idx], fontSize = 8.5.sp, fontWeight = FontWeight.Bold, color = Color.White)
                            }
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        0.5f to Color.Transparent,
                                        1f to Color.Black.copy(alpha = 0.65f),
                                    ),
                                ),
                        )
                        Text(
                            text = years[idx],
                            fontSize = 8.sp,
                            color = Color.White.copy(alpha = 0.85f),
                            modifier = Modifier.align(Alignment.BottomStart).padding(5.dp),
                        )
                    }
                    Text(
                        text = titles[idx],
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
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
    val shape = RoundedCornerShape(14.dp)
    val thumbHeight = when (style.layout) {
        "portrait_poster" -> 124.dp
        "compact_strip" -> 58.dp
        else -> 98.dp
    }
    val sizeFactor = when (style.cardSize) {
        "small" -> 0.86f
        "large" -> 1.14f
        else -> 1.0f
    }
    val cardWidth = when (style.layout) {
        "portrait_poster" -> (112.dp * sizeFactor)
        "compact_strip" -> (272.dp * sizeFactor).coerceAtMost(320.dp)
        else -> (218.dp * sizeFactor).coerceAtMost(300.dp)
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(palette.bgBase)
            .border(1.dp, palette.border.copy(alpha = 0.65f), shape)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(Modifier.size(7.dp).clip(CircleShape).background(palette.accent))
            Text("İzlemeye Devam Et", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = palette.textPrimary)
        }
        val artworkBrush = Brush.linearGradient(listOf(Color(0xFF1D4ED8), Color(0xFF4C1D95), Color(0xFF0F172A)))
        if (style.layout == "compact_strip") {
            Row(
                modifier = Modifier
                    .width(cardWidth)
                    .clip(RoundedCornerShape(12.dp))
                    .background(palette.bgSurface)
                    .border(1.dp, palette.border.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
                    .padding(7.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .width(92.dp)
                        .height(thumbHeight)
                        .clip(RoundedCornerShape(8.dp))
                        .background(artworkBrush),
                ) {
                    if (style.showQuickPlayIcon) {
                        Box(
                            modifier = Modifier.align(Alignment.Center).size(26.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.55f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                        }
                    }
                    if (style.progressStyle == "percent_badge") {
                        Text(
                            "64%",
                            fontSize = 8.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.Black,
                            modifier = Modifier.align(Alignment.BottomEnd).padding(4.dp).clip(CircleShape).background(palette.accent).padding(horizontal = 4.dp, vertical = 1.dp),
                        )
                    } else {
                        Box(Modifier.align(Alignment.BottomStart).fillMaxWidth().height(if (style.progressStyle == "thick_bar") 5.dp else 3.dp).background(Color.White.copy(alpha = 0.25f))) {
                            Box(Modifier.fillMaxWidth(0.64f).fillMaxHeight().background(palette.accent))
                        }
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text("Breaking Bad", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, color = palette.textPrimary, maxLines = 1)
                    if (style.showEpisodeCode) Text("S03 · B07 · One Minute", fontSize = 9.5.sp, color = palette.accent, maxLines = 1)
                    if (style.showRemainingTime) Text("18 dk kaldı", fontSize = 9.sp, color = palette.textMuted)
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .width(cardWidth)
                    .clip(RoundedCornerShape(12.dp))
                    .background(palette.bgSurface)
                    .border(1.dp, palette.border.copy(alpha = 0.55f), RoundedCornerShape(12.dp)),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(thumbHeight)
                        .clip(RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp))
                        .background(artworkBrush),
                ) {
                    if (style.showPluginBadge) {
                        Text(
                            "Anthology+",
                            fontSize = 8.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White,
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(7.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(Color.Black.copy(alpha = 0.65f))
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                    if (style.showQuickPlayIcon) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.Center)
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.58f))
                                .border(1.dp, Color.White.copy(alpha = 0.35f), CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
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
                                .padding(7.dp)
                                .clip(CircleShape)
                                .background(palette.accent)
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    } else {
                        Box(
                            Modifier
                                .align(Alignment.BottomStart)
                                .fillMaxWidth()
                                .height(if (style.progressStyle == "thick_bar") 6.dp else 3.dp)
                                .background(Color.White.copy(alpha = 0.24f)),
                        ) {
                            Box(Modifier.fillMaxWidth(0.64f).fillMaxHeight().background(palette.accent))
                        }
                    }
                }
                Column(modifier = Modifier.padding(horizontal = 9.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("Breaking Bad", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, color = palette.textPrimary, maxLines = 1)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (style.showEpisodeCode) Text("S03 · B07", fontSize = 9.5.sp, fontWeight = FontWeight.SemiBold, color = palette.accent)
                        if (style.showRemainingTime) Text("18 dk kaldı", fontSize = 9.5.sp, color = palette.textMuted)
                    }
                }
            }
        }
    }
}

@Composable
fun HomeAppearancePreviewSkeleton(
    heroMode: String,
    heroTrailer: Boolean,
    sectionViewMode: String,
    modifier: Modifier = Modifier,
) {
    val palette = LocalVesselPalette.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(palette.bgBase)
            .border(1.dp, palette.border.copy(alpha = 0.65f), RoundedCornerShape(14.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (heroMode != "hidden") {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (heroMode == "compact") 68.dp else 108.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Brush.linearGradient(listOf(Color(0xFF312E81), Color(0xFF581C87), Color(0xFF09090B)))),
            ) {
                if (heroTrailer) {
                    Row(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(6.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(Color.Black.copy(alpha = 0.6f))
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Icon(Icons.Default.VolumeOff, contentDescription = null, tint = Color.White, modifier = Modifier.size(10.dp))
                        Text("Fragman", fontSize = 8.sp, color = Color.White)
                    }
                }
                Column(modifier = Modifier.align(Alignment.BottomStart).padding(8.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text("Interstellar", fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
                    Box(Modifier.width(42.dp).height(14.dp).clip(RoundedCornerShape(999.dp)).background(palette.accent))
                }
            }
        }
        Text("Trend Filmler", fontSize = 9.5.sp, fontWeight = FontWeight.Bold, color = palette.textPrimary)
        when (sectionViewMode) {
            "grid" -> {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    repeat(3) {
                        Box(Modifier.weight(1f).height(52.dp).clip(RoundedCornerShape(7.dp)).background(palette.bgSurface))
                    }
                }
            }
            "compact_list" -> {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    repeat(2) {
                        Row(
                            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(7.dp)).background(palette.bgSurface).padding(5.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(Modifier.size(width = 34.dp, height = 22.dp).clip(RoundedCornerShape(4.dp)).background(palette.accent.copy(alpha = 0.35f)))
                            Box(Modifier.width(74.dp).height(6.dp).clip(RoundedCornerShape(3.dp)).background(palette.textPrimary.copy(alpha = 0.3f)))
                        }
                    }
                }
            }
            else -> {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    repeat(4) { idx ->
                        Box(
                            Modifier
                                .width(if (idx == 3) 26.dp else 56.dp)
                                .height(64.dp)
                                .clip(RoundedCornerShape(7.dp))
                                .background(palette.accent.copy(alpha = if (idx == 3) 0.14f else 0.28f)),
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun DetailsEpisodesPreviewSkeleton(
    episodeLayout: String,
    hideOverviews: Boolean,
    autoPlayTrailer: Boolean,
    modifier: Modifier = Modifier,
) {
    val palette = LocalVesselPalette.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(palette.bgBase)
            .border(1.dp, palette.border.copy(alpha = 0.65f), RoundedCornerShape(14.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (autoPlayTrailer) {
            Row(
                modifier = Modifier.clip(RoundedCornerShape(999.dp)).background(palette.accent.copy(alpha = 0.16f)).padding(horizontal = 8.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(Icons.Default.VolumeOff, contentDescription = null, tint = palette.accent, modifier = Modifier.size(11.dp))
                Text("Arka plan fragmanı aktif", fontSize = 8.5.sp, color = palette.accent, fontWeight = FontWeight.SemiBold)
            }
        }
        when (episodeLayout) {
            "grid_cards" -> {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    repeat(2) { idx ->
                        Column(
                            modifier = Modifier.weight(1f).clip(RoundedCornerShape(8.dp)).background(palette.bgSurface).padding(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Box(Modifier.fillMaxWidth().height(38.dp).clip(RoundedCornerShape(5.dp)).background(palette.accent.copy(alpha = 0.28f)))
                            Text("${idx + 1}. Bölüm", fontSize = 9.5.sp, fontWeight = FontWeight.SemiBold, color = palette.textPrimary)
                            if (!hideOverviews) {
                                Text("Kısa bölüm özeti…", fontSize = 8.sp, color = palette.textMuted, maxLines = 1)
                            }
                        }
                    }
                }
            }
            "compact_rows" -> {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    repeat(3) { idx ->
                        Row(
                            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(7.dp)).background(palette.bgSurface).padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text("${idx + 1}", fontSize = 9.5.sp, fontWeight = FontWeight.Bold, color = palette.accent)
                            Text("Bölüm ${idx + 1} Başlığı", fontSize = 9.5.sp, color = palette.textPrimary, modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
            else -> {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    repeat(2) { idx ->
                        Row(
                            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(palette.bgSurface).padding(6.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(Modifier.size(width = 58.dp, height = 36.dp).clip(RoundedCornerShape(5.dp)).background(palette.accent.copy(alpha = 0.28f)))
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text("${idx + 1}. Bölüm Başlığı", fontSize = 9.5.sp, fontWeight = FontWeight.SemiBold, color = palette.textPrimary)
                                if (!hideOverviews) {
                                    Text("Spoiler koruması kapalıyken burada özet görünür.", fontSize = 8.sp, color = palette.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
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
fun TvNavPreviewSkeleton(
    tvNavLayout: String,
    modifier: Modifier = Modifier,
) {
    val palette = LocalVesselPalette.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(palette.bgBase)
            .border(1.dp, palette.border.copy(alpha = 0.65f), RoundedCornerShape(14.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text("TV Önizleme (16:9)", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = palette.textMuted)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(92.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(palette.bgSurface)
                .border(1.dp, palette.border.copy(alpha = 0.5f), RoundedCornerShape(9.dp)),
        ) {
            when (tvNavLayout) {
                "top_navbar" -> {
                    Column(Modifier.fillMaxSize().padding(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth().height(16.dp).clip(RoundedCornerShape(999.dp)).background(palette.bgElevated).padding(horizontal = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            repeat(4) { idx ->
                                Box(Modifier.size(width = 22.dp, height = 5.dp).clip(CircleShape).background(if (idx == 0) palette.accent else palette.textMuted.copy(alpha = 0.4f)))
                            }
                        }
                        Box(Modifier.fillMaxSize().clip(RoundedCornerShape(6.dp)).background(palette.accent.copy(alpha = 0.14f)))
                    }
                }
                "expanded_sidebar", "pinned_sidebar" -> {
                    Row(Modifier.fillMaxSize().padding(6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Column(
                            modifier = Modifier.width(if (tvNavLayout == "pinned_sidebar") 64.dp else 54.dp).fillMaxHeight().clip(RoundedCornerShape(7.dp)).background(palette.bgElevated).padding(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            repeat(4) { idx ->
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Box(Modifier.size(6.dp).clip(CircleShape).background(if (idx == 0) palette.accent else palette.textMuted.copy(alpha = 0.4f)))
                                    Box(Modifier.width(26.dp).height(4.dp).clip(CircleShape).background(if (idx == 0) palette.accent else palette.textMuted.copy(alpha = 0.35f)))
                                }
                            }
                        }
                        Box(Modifier.fillMaxSize().clip(RoundedCornerShape(6.dp)).background(palette.accent.copy(alpha = 0.14f)))
                    }
                }
                else -> {
                    // collapsed_rail
                    Row(Modifier.fillMaxSize().padding(6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Column(
                            modifier = Modifier.width(22.dp).fillMaxHeight().clip(RoundedCornerShape(7.dp)).background(palette.bgElevated).padding(vertical = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(7.dp),
                        ) {
                            repeat(4) { idx ->
                                Box(Modifier.size(7.dp).clip(CircleShape).background(if (idx == 0) palette.accent else palette.textMuted.copy(alpha = 0.4f)))
                            }
                        }
                        Box(Modifier.fillMaxSize().clip(RoundedCornerShape(6.dp)).background(palette.accent.copy(alpha = 0.14f)))
                    }
                }
            }
        }
    }
}
