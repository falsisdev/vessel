package dev.falsis.vessel.tv.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Text
import dev.falsis.vessel.data.Episode
import dev.falsis.vessel.data.LibraryItem
import dev.falsis.vessel.data.MediaDetail
import dev.falsis.vessel.data.StreamResult
import dev.falsis.vessel.data.VesselRepository
import dev.falsis.vessel.ui.i18n.VesselI18n
import dev.falsis.vessel.ui.theme.LocalVesselPalette
import kotlinx.coroutines.launch

@Composable
fun TvLibraryScreen(
    repo: VesselRepository,
    onOpenDetails: (pluginId: String, nativeId: String) -> Unit,
) {
    val palette = LocalVesselPalette.current
    var filter by remember { mutableStateOf<String?>(null) }
    var items by remember { mutableStateOf<List<LibraryItem>>(emptyList()) }

    LaunchedEffect(filter) {
        runCatching { items = repo.listLibrary(filter) }
    }

    Column(
        modifier = Modifier.fillMaxSize().padding(horizontal = 36.dp, vertical = 22.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        Text(VesselI18n.tr("nav.library"), fontSize = 26.sp, fontWeight = FontWeight.Bold, color = palette.textPrimary)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            val statuses = listOf(
                null to VesselI18n.tr("common.all", "All"),
                "watching" to VesselI18n.tr("library.watching", "Watching"),
                "plan_to_watch" to VesselI18n.tr("library.plan_to_watch", "Plan to Watch"),
                "completed" to VesselI18n.tr("library.completed", "Completed"),
            )
            items(statuses) { (key, label) ->
                if (filter == key) TvPrimaryButton(label = label, onClick = { filter = key })
                else TvSecondaryButton(label = label, onClick = { filter = key })
            }
        }
        if (items.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(VesselI18n.tr("common.empty"), color = palette.textMuted)
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(152.dp),
                horizontalArrangement = Arrangement.spacedBy(18.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp),
                contentPadding = PaddingValues(bottom = 32.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                items(items, key = { "${it.media.pluginId}:${it.media.nativeId}" }) { item ->
                    TvMediaCard(
                        title = item.title,
                        posterUrl = item.posterUrl,
                        subtitle = item.year?.toString(),
                        onClick = { onOpenDetails(item.media.pluginId, item.media.nativeId) },
                    )
                }
            }
        }
    }
}

@Composable
fun TvLiveTvScreen(
    repo: VesselRepository,
    onPlayLive: (pluginId: String, detail: MediaDetail, episode: Episode, streams: StreamResult) -> Unit,
) {
    val palette = LocalVesselPalette.current
    val scope = rememberCoroutineScope()
    val plugins by repo.plugins.collectAsState()
    val livePlugins = remember(plugins) {
        plugins.filter { it.enabled && it.manifest.capabilities.contains("live_tv") }
    }
    var shelves by remember { mutableStateOf<List<dev.falsis.vessel.data.HomeShelfResult>>(emptyList()) }
    var selectedGroup by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(livePlugins) {
        if (livePlugins.isNotEmpty()) {
            runCatching {
                shelves = repo.getHomeFeeds(livePlugins.map { it.manifest.id })
                if (selectedGroup == null) {
                    selectedGroup = shelves.firstOrNull()?.sections?.firstOrNull()?.title
                }
            }
        }
    }

    val allSections = remember(shelves) {
        shelves.flatMap { sh -> sh.sections.map { sec -> Triple(sh.pluginId, sec.title, sec.items) } }
    }
    val groups = remember(allSections) { allSections.map { it.second }.distinct() }
    val activeChannels = remember(allSections, selectedGroup) {
        val target = selectedGroup ?: groups.firstOrNull()
        allSections.filter { it.second == target }.flatMap { (pid, _, items) -> items.map { pid to it } }
    }

    Row(
        modifier = Modifier.fillMaxSize().padding(horizontal = 32.dp, vertical = 22.dp),
        horizontalArrangement = Arrangement.spacedBy(22.dp),
    ) {
        // Left category column
        LazyColumn(
            modifier = Modifier.width(230.dp).fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                Text(VesselI18n.tr("nav.live_tv"), fontSize = 24.sp, fontWeight = FontWeight.Bold, color = palette.textPrimary)
            }
            items(groups) { grp ->
                if (grp == (selectedGroup ?: groups.firstOrNull())) {
                    TvPrimaryButton(label = grp, modifier = Modifier.fillMaxWidth(), onClick = { selectedGroup = grp })
                } else {
                    TvSecondaryButton(label = grp, modifier = Modifier.fillMaxWidth(), onClick = { selectedGroup = grp })
                }
            }
        }

        // Right channel grid
        if (activeChannels.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(VesselI18n.tr("common.empty"), color = palette.textMuted)
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(180.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                contentPadding = PaddingValues(bottom = 32.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                items(activeChannels, key = { (pid, ch) -> "$pid:${ch.nativeId}" }) { (pid, ch) ->
                    TvMediaCard(
                        title = ch.title,
                        posterUrl = ch.poster,
                        width = 180.dp,
                        aspectRatio = 16f / 9f,
                        onClick = {
                            scope.launch {
                                runCatching {
                                    val sr = repo.getStreams(pid, ch.nativeId)
                                    if (sr.streams.isNotEmpty()) {
                                        val detail = MediaDetail(nativeId = ch.nativeId, pluginId = pid, type = "live", title = ch.title, poster = ch.poster)
                                        val ep = Episode(streamId = ch.nativeId, season = 1, episode = 1, title = ch.title)
                                        onPlayLive(pid, detail, ep, sr)
                                    } else {
                                        repo.notify(VesselI18n.tr("details.no_streams"))
                                    }
                                }.onFailure { repo.notifyError(it, "Stream failed") }
                            }
                        },
                    )
                }
            }
        }
    }
}
