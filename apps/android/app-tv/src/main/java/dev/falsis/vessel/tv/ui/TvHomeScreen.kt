package dev.falsis.vessel.tv.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Text
import dev.falsis.vessel.data.ContinueWatchingEntry
import dev.falsis.vessel.data.MediaSummary
import dev.falsis.vessel.data.VesselRepository
import dev.falsis.vessel.ui.i18n.VesselI18n
import dev.falsis.vessel.ui.theme.LocalVesselPalette
import kotlinx.coroutines.launch

private data class FocusedHero(
    val pluginId: String,
    val nativeId: String,
    val title: String,
    val subtitle: String,
    val backdrop: String?,
    val rating: Float? = null,
)

@Composable
fun TvHomeScreen(
    repo: VesselRepository,
    onOpenDetails: (pluginId: String, nativeId: String) -> Unit,
    onOpenOnboarding: () -> Unit,
) {
    val palette = LocalVesselPalette.current
    val scope = rememberCoroutineScope()
    val plugins by repo.plugins.collectAsState()
    val shelves by repo.homeFeedShelves.collectAsState()
    val loading by repo.homeFeedLoading.collectAsState()
    val continueWatching by repo.continueWatching.collectAsState()

    val vodPlugins = remember(plugins) {
        plugins.filter { p ->
            p.enabled && (p.manifest.capabilities.contains("vod") || p.manifest.capabilities.contains("search")) &&
                !p.manifest.capabilities.all { it == "live_tv" }
        }
    }

    LaunchedEffect(vodPlugins) {
        if (shelves.isEmpty() && vodPlugins.isNotEmpty()) {
            repo.loadHomeFeedsProgressive(vodPlugins.map { it.manifest.id }, forceRefresh = false)
        }
    }

    val defaultHero = remember(shelves, continueWatching) {
        continueWatching.firstOrNull()?.let { cw ->
            FocusedHero(
                pluginId = cw.progress.media.pluginId,
                nativeId = cw.progress.media.nativeId,
                title = cw.title.ifBlank { cw.progress.title ?: "" },
                subtitle = "S%02d · E%02d".format(cw.progress.season, cw.progress.episode),
                backdrop = cw.backdrop ?: cw.poster,
            )
        } ?: shelves.firstOrNull()?.sections?.firstOrNull()?.items?.firstOrNull()?.let { item ->
            val shelf = shelves.first()
            FocusedHero(
                pluginId = shelf.pluginId,
                nativeId = item.nativeId,
                title = item.title,
                subtitle = listOfNotNull(shelf.pluginName, item.year?.toString()).joinToString(" · "),
                backdrop = item.poster,
                rating = item.rating,
            )
        }
    }

    var focusedHero by remember { mutableStateOf<FocusedHero?>(null) }
    val hero = focusedHero ?: defaultHero

    Box(modifier = Modifier.fillMaxSize()) {
        TvImmersiveBackdrop(imageUrl = hero?.backdrop)

        if (vodPlugins.isEmpty()) {
            Column(
                modifier = Modifier.align(Alignment.Center).padding(36.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Text(
                    text = VesselI18n.tr("home.no_plugins", "No plugins installed yet"),
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    color = palette.textPrimary,
                )
                TvPrimaryButton(label = "QR / LAN Kurulumu", onClick = onOpenOnboarding)
            }
            return
        }

        Column(modifier = Modifier.fillMaxSize()) {
            // Top Immersive Hero Header (updates smoothly as D-Pad focuses any card)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(220.dp)
                    .padding(horizontal = 36.dp, vertical = 22.dp),
            ) {
                if (hero != null) {
                    Column(
                        modifier = Modifier.align(Alignment.BottomStart).fillMaxWidth(0.68f),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = hero.title,
                            fontSize = 32.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            if (hero.subtitle.isNotBlank()) {
                                Text(hero.subtitle, fontSize = 14.sp, color = Color.White.copy(alpha = 0.82f))
                            }
                            hero.rating?.takeIf { it > 0f }?.let { r ->
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Icon(Icons.Default.Star, contentDescription = null, tint = Color(0xFFFACC15), modifier = Modifier.size(16.dp))
                                    Text(String.format("%.1f", r), fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color.White)
                                }
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            TvPrimaryButton(
                                label = VesselI18n.tr("details.watch_now", "Watch Now"),
                                icon = Icons.Default.PlayArrow,
                                onClick = { onOpenDetails(hero.pluginId, hero.nativeId) },
                            )
                            TvSecondaryButton(
                                label = VesselI18n.tr("common.refresh", "Refresh"),
                                icon = Icons.Default.Refresh,
                                onClick = {
                                    scope.launch {
                                        repo.loadHomeFeedsProgressive(vodPlugins.map { it.manifest.id }, forceRefresh = true)
                                    }
                                },
                            )
                        }
                    }
                } else if (loading) {
                    CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                }
            }

            // Shelves
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 36.dp),
                verticalArrangement = Arrangement.spacedBy(22.dp),
            ) {
                if (continueWatching.isNotEmpty()) {
                    item(key = "tv-cw") {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = VesselI18n.tr("home.continue_watching", "Continue Watching"),
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                color = palette.textPrimary,
                                modifier = Modifier.padding(horizontal = 36.dp),
                            )
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 36.dp),
                                horizontalArrangement = Arrangement.spacedBy(18.dp),
                            ) {
                                items(continueWatching, key = { "cw:${it.progress.media.pluginId}:${it.progress.media.nativeId}" }) { cw: ContinueWatchingEntry ->
                                    val epText = if (cw.progress.episode > 0) "S%02d · E%02d".format(cw.progress.season, cw.progress.episode) else ""
                                    TvMediaCard(
                                        title = cw.title.ifBlank { cw.progress.title ?: "" },
                                        posterUrl = cw.backdrop ?: cw.poster,
                                        subtitle = epText,
                                        width = 236.dp,
                                        aspectRatio = 16f / 9f,
                                        onFocused = {
                                            focusedHero = FocusedHero(
                                                pluginId = cw.progress.media.pluginId,
                                                nativeId = cw.progress.media.nativeId,
                                                title = cw.title.ifBlank { cw.progress.title ?: "" },
                                                subtitle = epText,
                                                backdrop = cw.backdrop ?: cw.poster,
                                            )
                                        },
                                        onClick = { onOpenDetails(cw.progress.media.pluginId, cw.progress.media.nativeId) },
                                    )
                                }
                            }
                        }
                    }
                }

                for (shelf in shelves) {
                    for (section in shelf.sections) {
                        val vodItems = section.items.filter { it.type != "live" }
                        if (vodItems.isEmpty()) continue
                        item(key = "tv-shelf:${shelf.pluginId}:${section.id}") {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(
                                    text = "${section.title} · ${shelf.pluginName}",
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = palette.textPrimary,
                                    modifier = Modifier.padding(horizontal = 36.dp),
                                )
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = 36.dp),
                                    horizontalArrangement = Arrangement.spacedBy(18.dp),
                                ) {
                                    items(vodItems, key = { "${shelf.pluginId}:${it.nativeId}" }) { item: MediaSummary ->
                                        TvMediaCard(
                                            title = item.title,
                                            posterUrl = item.poster,
                                            subtitle = item.year?.toString(),
                                            rating = item.rating,
                                            onFocused = {
                                                focusedHero = FocusedHero(
                                                    pluginId = shelf.pluginId,
                                                    nativeId = item.nativeId,
                                                    title = item.title,
                                                    subtitle = listOfNotNull(shelf.pluginName, item.year?.toString()).joinToString(" · "),
                                                    backdrop = item.poster,
                                                    rating = item.rating,
                                                )
                                            },
                                            onClick = { onOpenDetails(shelf.pluginId, item.nativeId) },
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
}
