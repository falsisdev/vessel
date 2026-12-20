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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Text
import dev.falsis.vessel.data.DiscoverItem
import dev.falsis.vessel.data.DiscoverLayoutEngine
import dev.falsis.vessel.data.HomeSection
import dev.falsis.vessel.data.MediaSummary
import dev.falsis.vessel.data.VesselRepository
import dev.falsis.vessel.ui.i18n.VesselI18n
import dev.falsis.vessel.ui.theme.LocalVesselPalette
import kotlinx.coroutines.launch

@Composable
fun TvDiscoverSearchScreen(
    repo: VesselRepository,
    voiceQuery: String?,
    onConsumeVoiceQuery: () -> Unit,
    onRequestVoiceSearch: () -> Unit,
    onOpenDetails: (pluginId: String, nativeId: String) -> Unit,
) {
    val palette = LocalVesselPalette.current
    val scope = rememberCoroutineScope()
    val plugins by repo.plugins.collectAsState()
    val shelves by repo.homeFeedShelves.collectAsState()
    val prefs by repo.uiPreferences.collectAsState()

    val vodPlugins = remember(plugins) {
        plugins.filter { p ->
            p.enabled && (p.manifest.capabilities.contains("vod") || p.manifest.capabilities.contains("search")) &&
                !p.manifest.capabilities.all { it == "live_tv" }
        }
    }
    val pluginNames = remember(plugins) { plugins.associate { it.manifest.id to it.manifest.name } }

    var query by remember { mutableStateOf("") }
    var searching by remember { mutableStateOf(false) }
    var activeSearchId by remember { mutableStateOf<String?>(null) }
    var buckets by remember { mutableStateOf<Map<String, List<MediaSummary>>>(emptyMap()) }
    var roulettePick by remember { mutableStateOf<DiscoverItem?>(null) }

    fun triggerSearch(qRaw: String) {
        val q = qRaw.trim()
        if (q.isEmpty()) {
            query = ""
            buckets = emptyMap()
            searching = false
            return
        }
        query = q
        buckets = emptyMap()
        searching = true
        scope.launch {
            runCatching {
                repo.cancelSearch()
                activeSearchId = repo.searchStreams(query = q, pluginIds = null)
            }.onFailure { searching = false }
        }
    }

    LaunchedEffect(voiceQuery) {
        if (!voiceQuery.isNullOrBlank()) {
            triggerSearch(voiceQuery)
            onConsumeVoiceQuery()
        }
    }

    LaunchedEffect(Unit) {
        repo.searchEvents.collect { ev ->
            if (activeSearchId != null && ev.searchId != activeSearchId) return@collect
            if (ev.items.isNotEmpty()) {
                buckets = buckets + (ev.pluginId to ev.items)
            }
            if (ev.done) searching = false
        }
    }

    val feedsByPlugin = remember(shelves) {
        shelves.associate { it.pluginId to it.sections }
    }
    val layout = remember(vodPlugins, feedsByPlugin) {
        DiscoverLayoutEngine.build(vodPlugins, feedsByPlugin, null, "all")
    }

    val showResults = query.isNotBlank() && (searching || buckets.isNotEmpty())

    Column(
        modifier = Modifier.fillMaxSize().padding(horizontal = 36.dp, vertical = 22.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        // Search + Voice Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            TvPrimaryButton(
                label = VesselI18n.tr("search.voice", "Voice"),
                icon = Icons.Default.Mic,
                onClick = onRequestVoiceSearch,
            )
            OutlinedTextField(
                value = query,
                onValueChange = {
                    query = it
                    if (it.isBlank()) {
                        buckets = emptyMap()
                        searching = false
                    }
                },
                placeholder = { Text(VesselI18n.tr("search.placeholder", "Search movies, series, anime…")) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { triggerSearch(query) }),
                modifier = Modifier.weight(1f),
            )
            TvSecondaryButton(
                label = VesselI18n.tr("nav.search", "Search"),
                icon = Icons.Default.Search,
                onClick = { triggerSearch(query) },
            )
            if (query.isNotBlank()) {
                TvSecondaryButton(
                    label = VesselI18n.tr("common.clear", "Clear"),
                    icon = Icons.Default.Clear,
                    onClick = { triggerSearch("") },
                )
            }
        }

        if (showResults) {
            if (searching && buckets.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 32.dp),
                    verticalArrangement = Arrangement.spacedBy(20.dp),
                ) {
                    buckets.forEach { (pid, items) ->
                        item(key = "tv-res:$pid") {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(
                                    text = "${pluginNames[pid] ?: pid} (${items.size})",
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = palette.textPrimary,
                                )
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                                    items(items, key = { "$pid:${it.nativeId}" }) { item ->
                                        TvMediaCard(
                                            title = item.title,
                                            posterUrl = item.poster,
                                            subtitle = item.year?.toString(),
                                            rating = item.rating,
                                            onClick = { onOpenDetails(pid, item.nativeId) },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                if (prefs.searchHistory.isNotEmpty()) {
                    item(key = "tv-history") {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(VesselI18n.tr("search.recent_searches"), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = palette.textMuted)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                items(prefs.searchHistory.take(8)) { term ->
                                    TvSecondaryButton(label = term, onClick = { triggerSearch(term) })
                                }
                            }
                        }
                    }
                }
                if (layout.roulettePool.isNotEmpty()) {
                    item(key = "tv-roulette") {
                        val pick = roulettePick ?: layout.roulettePool.first()
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                        ) {
                            TvPrimaryButton(
                                label = VesselI18n.tr("discover.roulette_title"),
                                icon = Icons.Default.Casino,
                                onClick = { roulettePick = layout.roulettePool.random() },
                            )
                            Text(
                                text = "${pick.summary.title} · ${pick.pluginName}",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = palette.textPrimary,
                                modifier = Modifier.weight(1f),
                            )
                            TvSecondaryButton(
                                label = VesselI18n.tr("discover.view_details"),
                                onClick = { onOpenDetails(pick.pluginId, pick.summary.nativeId) },
                            )
                        }
                    }
                }
                if (layout.top10.isNotEmpty()) {
                    item(key = "tv-discover-top10") {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(VesselI18n.tr("discover.top10_title"), fontSize = 18.sp, fontWeight = FontWeight.Bold, color = palette.textPrimary)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                                items(layout.top10, key = { "t10:${it.key}" }) { item ->
                                    TvMediaCard(
                                        title = item.summary.title,
                                        posterUrl = item.summary.poster,
                                        subtitle = item.pluginName,
                                        rating = item.summary.rating,
                                        onClick = { onOpenDetails(item.pluginId, item.summary.nativeId) },
                                    )
                                }
                            }
                        }
                    }
                }
                for (mosaic in layout.mosaics.take(8)) {
                    item(key = "tv-mosaic:${mosaic.id}") {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("${mosaic.sectionTitle} · ${mosaic.pluginName}", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = palette.textPrimary)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                                items(mosaic.items.take(15), key = { it.key }) { item ->
                                    TvMediaCard(
                                        title = item.summary.title,
                                        posterUrl = item.summary.poster,
                                        subtitle = item.summary.year?.toString(),
                                        rating = item.summary.rating,
                                        onClick = { onOpenDetails(item.pluginId, item.summary.nativeId) },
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
