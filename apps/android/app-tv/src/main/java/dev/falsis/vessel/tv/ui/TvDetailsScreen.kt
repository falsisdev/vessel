package dev.falsis.vessel.tv.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import dev.falsis.vessel.data.Episode
import dev.falsis.vessel.data.LibraryItem
import dev.falsis.vessel.data.MediaDetail
import dev.falsis.vessel.data.MediaRef
import dev.falsis.vessel.data.StreamResult
import dev.falsis.vessel.data.VesselRepository
import dev.falsis.vessel.ui.i18n.VesselI18n
import dev.falsis.vessel.ui.theme.LocalVesselPalette
import kotlinx.coroutines.launch

@Composable
fun TvDetailsScreen(
    repo: VesselRepository,
    pluginId: String,
    nativeId: String,
    onBack: () -> Unit,
    onPlay: (detail: MediaDetail, episode: Episode, streams: StreamResult) -> Unit,
) {
    val palette = LocalVesselPalette.current
    val scope = rememberCoroutineScope()
    var detail by remember { mutableStateOf<MediaDetail?>(null) }
    var loading by remember { mutableStateOf(true) }
    var resolving by remember { mutableStateOf(false) }
    var selectedSeason by remember { mutableIntStateOf(1) }

    LaunchedEffect(pluginId, nativeId) {
        loading = true
        runCatching { repo.getDetails(pluginId, nativeId) }
            .onSuccess { d ->
                detail = d
                val firstSeason = d.episodes.minOfOrNull { it.season }
                if (firstSeason != null) selectedSeason = firstSeason
            }
            .onFailure { repo.notifyError(it, "Failed to load details") }
        loading = false
    }

    fun playEpisode(ep: Episode) {
        val d = detail ?: return
        if (resolving) return
        resolving = true
        scope.launch {
            runCatching { repo.getStreams(pluginId, ep.streamId) }
                .onSuccess { sr ->
                    if (sr.streams.isEmpty()) {
                        repo.notify(VesselI18n.tr("details.no_streams", "No streams found"))
                    } else {
                        onPlay(d, ep, sr)
                    }
                }
                .onFailure { repo.notifyError(it, "Failed to load streams") }
            resolving = false
        }
    }

    val d = detail
    Box(modifier = Modifier.fillMaxSize()) {
        TvImmersiveBackdrop(imageUrl = d?.backdrop ?: d?.poster)

        if (loading) {
            CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
            return
        }
        if (d == null) {
            Column(modifier = Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(VesselI18n.tr("common.empty"), color = palette.textPrimary)
                TvSecondaryButton(label = VesselI18n.tr("common.back"), icon = Icons.AutoMirrored.Filled.ArrowBack, onClick = onBack)
            }
            return
        }

        val seasons = remember(d.episodes) { d.episodes.map { it.season }.distinct().sorted() }
        val filteredEps = remember(d.episodes, selectedSeason, seasons) {
            if (seasons.size > 1) d.episodes.filter { it.season == selectedSeason } else d.episodes
        }
        val firstEp = filteredEps.firstOrNull() ?: d.episodes.firstOrNull()

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 42.dp, vertical = 28.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            item {
                Column(modifier = Modifier.fillMaxWidth(0.72f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = d.title,
                        fontSize = 34.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val meta = listOfNotNull(
                        d.year?.toString(),
                        d.rating?.takeIf { it > 0f }?.let { "★ %.1f".format(it) },
                        d.genres.take(3).joinToString(", ").takeIf { it.isNotBlank() },
                    ).joinToString(" · ")
                    if (meta.isNotBlank()) {
                        Text(meta, fontSize = 14.sp, color = Color.White.copy(alpha = 0.8f))
                    }
                    d.synopsis?.takeIf { it.isNotBlank() }?.let { syn ->
                        Text(syn, fontSize = 14.sp, color = Color.White.copy(alpha = 0.78f), maxLines = 4, overflow = TextOverflow.Ellipsis)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        if (firstEp != null) {
                            TvPrimaryButton(
                                label = if (resolving) VesselI18n.tr("common.loading", "Loading…") else VesselI18n.tr("details.watch_now", "Watch Now"),
                                icon = Icons.Default.PlayArrow,
                                onClick = { playEpisode(firstEp) },
                            )
                        }
                        TvSecondaryButton(
                            label = VesselI18n.tr("discover.add_to_list", "Add to List"),
                            icon = Icons.Default.Add,
                            onClick = {
                                scope.launch {
                                    runCatching {
                                        repo.upsertLibrary(
                                            LibraryItem(
                                                media = MediaRef(pluginId, nativeId),
                                                mediaType = d.type,
                                                isAnime = d.isAnime,
                                                title = d.title,
                                                posterUrl = d.poster,
                                                year = d.year,
                                                status = "plan_to_watch",
                                            ),
                                        )
                                    }.onSuccess { repo.notify("${d.title} · ${VesselI18n.tr("discover.added_to_list")}") }
                                }
                            },
                        )
                        TvSecondaryButton(
                            label = VesselI18n.tr("common.back", "Back"),
                            icon = Icons.AutoMirrored.Filled.ArrowBack,
                            onClick = onBack,
                        )
                    }
                }
            }

            if (seasons.size > 1) {
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(seasons) { s ->
                            if (s == selectedSeason) {
                                TvPrimaryButton(label = "${VesselI18n.tr("details.season", "Season")} $s", onClick = { selectedSeason = s })
                            } else {
                                TvSecondaryButton(label = "${VesselI18n.tr("details.season", "Season")} $s", onClick = { selectedSeason = s })
                            }
                        }
                    }
                }
            }

            if (filteredEps.isNotEmpty() && d.type != "movie") {
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                        items(filteredEps, key = { it.streamId }) { ep ->
                            TvMediaCard(
                                title = "${ep.episode}. ${ep.title?.takeIf { it.isNotBlank() } ?: "Episode ${ep.episode}"}",
                                posterUrl = ep.thumbnail ?: d.backdrop ?: d.poster,
                                subtitle = ep.airDate,
                                width = 236.dp,
                                aspectRatio = 16f / 9f,
                                onClick = { playEpisode(ep) },
                            )
                        }
                    }
                }
            }
        }
    }
}
