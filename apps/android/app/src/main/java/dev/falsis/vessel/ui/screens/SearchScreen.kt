package dev.falsis.vessel.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed as lazyItemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.History
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.falsis.vessel.data.Episode
import dev.falsis.vessel.data.LibraryItem
import dev.falsis.vessel.data.MediaDetail
import dev.falsis.vessel.data.MediaRef
import dev.falsis.vessel.data.MediaSummary
import dev.falsis.vessel.data.MetadataSearchHit
import dev.falsis.vessel.data.StreamResult
import dev.falsis.vessel.data.VesselRepository
import dev.falsis.vessel.ui.components.MediaPosterCard
import dev.falsis.vessel.ui.components.VesselCompactIconButton
import dev.falsis.vessel.ui.components.VesselFilterChip
import dev.falsis.vessel.ui.components.VesselOutlinedButton
import dev.falsis.vessel.ui.components.VesselSearchField
import dev.falsis.vessel.ui.components.VesselTextButton
import dev.falsis.vessel.ui.components.vesselFocusBorder
import dev.falsis.vessel.ui.theme.LocalVesselFloatingNavInset
import dev.falsis.vessel.ui.theme.LocalVesselNestedScroll
import dev.falsis.vessel.ui.theme.LocalVesselUiTokens
import dev.falsis.vessel.ui.components.scaledAdaptiveCardMinSize
import dev.falsis.vessel.ui.components.vesselTopSafeInset
import dev.falsis.vessel.ui.i18n.VesselI18n
import dev.falsis.vessel.ui.isLiveMediaSummary
import dev.falsis.vessel.ui.isLiveTvPlugin
import dev.falsis.vessel.ui.isNonCatalogPlugin
import dev.falsis.vessel.ui.theme.LocalVesselPalette
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

private const val MAX_SEARCH_HISTORY = 10

@Stable
class SearchSessionState {
    var query by mutableStateOf("")
    var selectedType by mutableStateOf("all")
    var selectedPluginId by mutableStateOf<String?>(null)
    var activeSearchId by mutableStateOf<String?>(null)
    var searching by mutableStateOf(false)
    var searchingGlobal by mutableStateOf(false)
    var results by mutableStateOf<List<Pair<String, MediaSummary>>>(emptyList())
    var globalHits by mutableStateOf<List<MetadataSearchHit>>(emptyList())
    val gridState = LazyGridState()

    fun reset() {
        query = ""
        selectedType = "all"
        selectedPluginId = null
        activeSearchId = null
        searching = false
        searchingGlobal = false
        results = emptyList()
        globalHits = emptyList()
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SearchScreen(
    repo: VesselRepository,
    state: SearchSessionState = remember { SearchSessionState() },
    searchScope: CoroutineScope = rememberCoroutineScope(),
    onOpenDetails: (pluginId: String, nativeId: String) -> Unit,
    onPlayLiveStream: (pluginId: String, detail: MediaDetail, episode: Episode, streams: StreamResult, initialStreamIndex: Int) -> Unit = { _, _, _, _, _ -> },
) {
    val palette = LocalVesselPalette.current
    val scope = rememberCoroutineScope()
    val plugins by repo.plugins.collectAsState()
    val prefs by repo.uiPreferences.collectAsState()
    val enabledPlugins = remember(plugins) {
        plugins.filter { it.enabled && !isNonCatalogPlugin(it) }
    }
    val pluginMap = remember(plugins) { plugins.associateBy { it.manifest.id } }
    val pluginNameMap = remember(plugins) { plugins.associate { it.manifest.id to it.manifest.name } }
    var launchingLiveKey by remember { mutableStateOf<String?>(null) }

    var showPluginMenu by remember { mutableStateOf(false) }
    var libraryStatusMap by remember { mutableStateOf<Map<String, String>>(emptyMap()) }

    val hasActiveSearch = state.query.isNotBlank() ||
        state.searching ||
        state.searchingGlobal ||
        state.results.isNotEmpty() ||
        state.globalHits.isNotEmpty() ||
        state.selectedType != "all" ||
        state.selectedPluginId != null

    LaunchedEffect(Unit) {
        runCatching {
            libraryStatusMap = repo.listLibrary().associate {
                "${it.media.pluginId}:${it.media.nativeId}" to it.status
            }
        }
    }

    fun recordSearchHistory(term: String) {
        val clean = term.trim()
        if (clean.isEmpty()) return
        val next = (listOf(clean) + prefs.searchHistory.filterNot { it.equals(clean, ignoreCase = true) })
            .take(MAX_SEARCH_HISTORY)
        searchScope.launch {
            runCatching { repo.saveUiPreferences(prefs.copy(searchHistory = next)) }
        }
    }

    fun removeHistoryItem(term: String) {
        val next = prefs.searchHistory.filterNot { it == term }
        searchScope.launch {
            runCatching { repo.saveUiPreferences(prefs.copy(searchHistory = next)) }
        }
    }

    fun clearSearchHistory() {
        searchScope.launch {
            runCatching { repo.saveUiPreferences(prefs.copy(searchHistory = emptyList())) }
        }
    }

    fun triggerSearch(overrideQuery: String? = null) {
        val q = (overrideQuery ?: state.query).trim()
        if (q.isEmpty()) return
        if (overrideQuery != null) state.query = q
        recordSearchHistory(q)
        state.results = emptyList()
        state.globalHits = emptyList()
        state.searching = enabledPlugins.isNotEmpty()
        state.searchingGlobal = state.selectedPluginId == null
        searchScope.launch {
            runCatching {
                repo.cancelSearch()
                if (enabledPlugins.isNotEmpty()) {
                    state.activeSearchId = repo.searchStreams(
                        query = q,
                        pluginIds = state.selectedPluginId?.let { listOf(it) },
                    )
                } else {
                    state.searching = false
                }
            }.onFailure {
                state.searching = false
                repo.notifyError(it, "Search failed")
            }
        }
        if (state.selectedPluginId == null) {
            searchScope.launch {
                runCatching { repo.searchMetadata(q, "all") }
                    .onSuccess { state.globalHits = it.hits }
                state.searchingGlobal = false
            }
        }
    }

    fun stopSearch() {
        state.searching = false
        state.searchingGlobal = false
        searchScope.launch { repo.cancelSearch() }
    }

    fun resetToInitialSearch() {
        state.reset()
        searchScope.launch { repo.cancelSearch() }
    }

    val filteredGlobalHits = remember(state.globalHits, state.selectedType, state.selectedPluginId) {
        if (state.selectedPluginId != null) {
            emptyList()
        } else {
            state.globalHits.filter { hit ->
                val isAnime = hit.mediaType == "anime" ||
                    hit.externalIds.anilist != null ||
                    hit.externalIds.mal != null ||
                    hit.externalIds.kitsu != null
                when (state.selectedType) {
                    "movie" -> hit.mediaType == "movie"
                    "series" -> hit.mediaType != "movie" && !isAnime
                    "anime" -> isAnime
                    else -> true
                }
            }
        }
    }

    val groupedBuckets = remember(state.results, state.selectedType, state.selectedPluginId) {
        val filtered = state.results.filter { (pid, item) ->
            val pluginMatch = state.selectedPluginId == null || pid == state.selectedPluginId
            val typeMatch = when (state.selectedType) {
                "movie" -> item.type == "movie"
                "series" -> item.type == "series" && !item.isAnime
                "anime" -> item.isAnime
                else -> true
            }
            pluginMatch && typeMatch
        }
        filtered.groupBy { it.first }.toList()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.bgBase)
            .vesselTopSafeInset()
            .padding(start = 16.dp, top = 14.dp, end = 16.dp, bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(VesselI18n.tr("search.title"), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            if (state.searching || state.searchingGlobal) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Surface(shape = RoundedCornerShape(999.dp), color = palette.accent.copy(alpha = 0.16f)) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(11.dp), strokeWidth = 2.dp, color = palette.accent)
                            Text(VesselI18n.tr("search.searching"), style = MaterialTheme.typography.labelSmall, color = palette.accent)
                        }
                    }
                    VesselTextButton(onClick = { stopSearch() }, height = 28.dp) {
                        Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(3.dp))
                        Text(VesselI18n.tr("common.cancel"))
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (hasActiveSearch) {
                VesselOutlinedButton(
                    onClick = { resetToInitialSearch() },
                    height = LocalVesselUiTokens.current.searchFieldHeight,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = VesselI18n.tr("common.back"),
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = VesselI18n.tr("common.back"),
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                    )
                }
            }
            VesselSearchField(
                value = state.query,
                onValueChange = { next ->
                    state.query = next
                    if (next.isBlank()) {
                        state.results = emptyList()
                        state.globalHits = emptyList()
                        stopSearch()
                    }
                },
                placeholder = VesselI18n.tr("search.placeholder"),
                imeAction = ImeAction.Search,
                onSearch = { triggerSearch() },
                onClear = {
                    state.results = emptyList()
                    state.globalHits = emptyList()
                    stopSearch()
                },
                modifier = Modifier.weight(1f),
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            listOf(
                "all" to VesselI18n.tr("search.filter_all"),
                "movie" to VesselI18n.tr("search.filter_movies"),
                "series" to VesselI18n.tr("search.filter_series"),
                "anime" to VesselI18n.tr("search.filter_anime"),
            ).forEach { (key, label) ->
                VesselFilterChip(
                    selected = state.selectedType == key,
                    onClick = { state.selectedType = key },
                    label = label,
                )
            }

            Box {
                val pluginLabel = enabledPlugins.firstOrNull { it.manifest.id == state.selectedPluginId }?.manifest?.name
                    ?: VesselI18n.tr("search.all_plugins")
                VesselOutlinedButton(
                    onClick = { showPluginMenu = true },
                    height = 30.dp,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                ) {
                    Text(
                        text = pluginLabel,
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.width(3.dp))
                    Icon(Icons.Default.ExpandMore, contentDescription = null, modifier = Modifier.size(15.dp))
                }
                DropdownMenu(expanded = showPluginMenu, onDismissRequest = { showPluginMenu = false }) {
                    DropdownMenuItem(
                        text = { Text(VesselI18n.tr("search.all_plugins")) },
                        onClick = {
                            state.selectedPluginId = null
                            showPluginMenu = false
                            if (state.query.isNotBlank()) triggerSearch()
                        },
                    )
                    enabledPlugins.forEach { p ->
                        DropdownMenuItem(
                            text = { Text(p.manifest.name) },
                            onClick = {
                                state.selectedPluginId = p.manifest.id
                                showPluginMenu = false
                                if (state.query.isNotBlank()) triggerSearch()
                            },
                        )
                    }
                }
            }
        }

        if (state.searching || state.searchingGlobal) {
            LinearProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp)
                    .clip(RoundedCornerShape(999.dp)),
                color = palette.accent,
            )
        }

        val showEmpty = groupedBuckets.isEmpty() && filteredGlobalHits.isEmpty() && !state.searching && !state.searchingGlobal
        Box(modifier = Modifier.fillMaxSize()) {
            if (showEmpty) {
                val history = prefs.searchHistory.take(MAX_SEARCH_HISTORY)
                if (history.isNotEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(top = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(Icons.Default.History, contentDescription = null, tint = palette.accent, modifier = Modifier.size(16.dp))
                                Text(
                                    text = VesselI18n.tr("search.recent_searches"),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                            VesselTextButton(onClick = { clearSearchHistory() }, height = 30.dp) {
                                Text(VesselI18n.tr("search.clear_history"))
                            }
                        }
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            history.forEach { term ->
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = palette.bgSurface,
                                    border = BorderStroke(1.dp, palette.border.copy(alpha = 0.65f)),
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(start = 2.dp, end = 4.dp),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(999.dp))
                                                .vesselFocusBorder(RoundedCornerShape(999.dp))
                                                .clickable { triggerSearch(term) }
                                                .padding(horizontal = 10.dp, vertical = 6.dp),
                                        ) {
                                            Text(
                                                text = term,
                                                style = MaterialTheme.typography.labelMedium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                        VesselCompactIconButton(
                                            onClick = { removeHistoryItem(term) },
                                            size = 24.dp,
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Close,
                                                contentDescription = VesselI18n.tr("common.remove"),
                                                tint = palette.textMuted,
                                                modifier = Modifier.size(13.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(VesselI18n.tr("search.empty"), color = palette.textMuted)
                    }
                }
            } else {
                val searchNestedScroll = LocalVesselNestedScroll.current
                LazyColumn(
                    contentPadding = PaddingValues(top = 4.dp, bottom = 28.dp + LocalVesselFloatingNavInset.current),
                    verticalArrangement = Arrangement.spacedBy(18.dp),
                    modifier = Modifier
                        .fillMaxSize()
                        .then(searchNestedScroll?.let { Modifier.nestedScroll(it) } ?: Modifier),
                ) {
                    if (filteredGlobalHits.isNotEmpty()) {
                        item(key = "bucket:vessel.metadata") {
                            val globalRowState = rememberLazyListState()
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(
                                        text = VesselI18n.tr("search.global_catalog", "Global Catalog (Cinemeta / TMDB)"),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.weight(1f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Surface(color = palette.bgSurface, shape = RoundedCornerShape(999.dp)) {
                                        Text(
                                            text = "${filteredGlobalHits.size}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = palette.textMuted,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                        )
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        VesselCompactIconButton(
                                            size = 28.dp,
                                            enabled = globalRowState.canScrollBackward,
                                            containerColor = palette.bgSurface,
                                            onClick = {
                                                scope.launch {
                                                    globalRowState.animateScrollToItem((globalRowState.firstVisibleItemIndex - 2).coerceAtLeast(0))
                                                }
                                            },
                                        ) {
                                            Icon(
                                                Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                                contentDescription = VesselI18n.tr("common.previous", "Previous"),
                                                tint = if (globalRowState.canScrollBackward) palette.textPrimary else palette.textMuted.copy(alpha = 0.35f),
                                                modifier = Modifier.size(17.dp),
                                            )
                                        }
                                        VesselCompactIconButton(
                                            size = 28.dp,
                                            enabled = globalRowState.canScrollForward,
                                            containerColor = palette.bgSurface,
                                            onClick = {
                                                scope.launch {
                                                    globalRowState.animateScrollToItem((globalRowState.firstVisibleItemIndex + 2).coerceAtMost((filteredGlobalHits.size - 1).coerceAtLeast(0)))
                                                }
                                            },
                                        ) {
                                            Icon(
                                                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                                contentDescription = VesselI18n.tr("common.next", "Next"),
                                                tint = if (globalRowState.canScrollForward) palette.textPrimary else palette.textMuted.copy(alpha = 0.35f),
                                                modifier = Modifier.size(17.dp),
                                            )
                                        }
                                    }
                                }
                                LazyRow(
                                    state = globalRowState,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    contentPadding = PaddingValues(end = 8.dp),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    lazyItemsIndexed(filteredGlobalHits, key = { idx, it -> "global:${it.canonicalId}:$idx" }) { _, hit ->
                                        val hitAnime = hit.mediaType == "anime" ||
                                            hit.externalIds.anilist != null ||
                                            hit.externalIds.mal != null ||
                                            hit.externalIds.kitsu != null
                                        val summary = MediaSummary(
                                            pluginId = "vessel.metadata",
                                            nativeId = hit.canonicalId,
                                            title = hit.title,
                                            poster = hit.poster,
                                            year = hit.year,
                                            type = if (hit.mediaType == "movie") "movie" else "series",
                                            isAnime = hitAnime,
                                        )
                                        MediaPosterCard(
                                            item = summary,
                                            cards = prefs.cards,
                                            currentStatus = libraryStatusMap["vessel.metadata:${hit.canonicalId}"],
                                            fillGridWidth = false,
                                            onClick = { onOpenDetails("vessel.metadata", hit.canonicalId) },
                                        )
                                    }
                                }
                            }
                        }
                    }

                    groupedBuckets.forEach { (pluginId, bucketItems) ->
                        item(key = "bucket:$pluginId") {
                            val rowState = rememberLazyListState()
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(
                                        text = pluginNameMap[pluginId] ?: pluginId,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.weight(1f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Surface(color = palette.bgSurface, shape = RoundedCornerShape(999.dp)) {
                                        Text(
                                            text = "${bucketItems.size}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = palette.textMuted,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                        )
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        VesselCompactIconButton(
                                            size = 28.dp,
                                            enabled = rowState.canScrollBackward,
                                            containerColor = palette.bgSurface,
                                            onClick = {
                                                scope.launch {
                                                    rowState.animateScrollToItem((rowState.firstVisibleItemIndex - 2).coerceAtLeast(0))
                                                }
                                            },
                                        ) {
                                            Icon(
                                                Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                                contentDescription = VesselI18n.tr("common.previous", "Previous"),
                                                tint = if (rowState.canScrollBackward) palette.textPrimary else palette.textMuted.copy(alpha = 0.35f),
                                                modifier = Modifier.size(17.dp),
                                            )
                                        }
                                        VesselCompactIconButton(
                                            size = 28.dp,
                                            enabled = rowState.canScrollForward,
                                            containerColor = palette.bgSurface,
                                            onClick = {
                                                scope.launch {
                                                    rowState.animateScrollToItem((rowState.firstVisibleItemIndex + 2).coerceAtMost((bucketItems.size - 1).coerceAtLeast(0)))
                                                }
                                            },
                                        ) {
                                            Icon(
                                                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                                contentDescription = VesselI18n.tr("common.next", "Next"),
                                                tint = if (rowState.canScrollForward) palette.textPrimary else palette.textMuted.copy(alpha = 0.35f),
                                                modifier = Modifier.size(17.dp),
                                            )
                                        }
                                    }
                                }
                                LazyRow(
                                    state = rowState,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    contentPadding = PaddingValues(end = 8.dp),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    lazyItemsIndexed(bucketItems, key = { idx, it -> "${it.first}:${it.second.nativeId}:$idx" }) { _, (pid, item) ->
                                        val itemKey = "$pid:${item.nativeId}"
                                        val plug = pluginMap[pid]
                                        val isLiveItem = (plug != null && isLiveTvPlugin(plug)) || isLiveMediaSummary(item, plug)
                                        MediaPosterCard(
                                            item = if (isLiveItem) item.copy(type = "live") else item,
                                            cards = prefs.cards,
                                            currentStatus = if (isLiveItem) null else libraryStatusMap[itemKey],
                                            fillGridWidth = false,
                                            onClick = {
                                                if (!isLiveItem) {
                                                    onOpenDetails(pid, item.nativeId)
                                                } else if (launchingLiveKey == null) {
                                                    launchingLiveKey = itemKey
                                                    scope.launch {
                                                        runCatching {
                                                            val detail = repo.getDetails(pid, item.nativeId)
                                                            val ep = detail.episodes.firstOrNull() ?: Episode(
                                                                streamId = item.nativeId,
                                                                season = 1,
                                                                episode = 1,
                                                                title = item.title,
                                                                thumbnail = item.poster,
                                                            )
                                                            val sr = repo.getStreams(pid, ep.streamId)
                                                            if (sr.streams.isEmpty()) {
                                                                repo.notify(VesselI18n.tr("details.no_streams"))
                                                            } else {
                                                                onPlayLiveStream(
                                                                    pid,
                                                                    detail.copy(
                                                                        type = "live",
                                                                        title = detail.title.ifBlank { item.title },
                                                                        poster = detail.poster ?: item.poster,
                                                                        backdrop = detail.backdrop ?: item.poster,
                                                                    ),
                                                                    ep,
                                                                    sr,
                                                                    repo.getPreferredLiveStreamIndex(pid, detail.nativeId, ep.streamId, sr.streams),
                                                                )
                                                            }
                                                        }.onFailure {
                                                            repo.notifyError(it, "Failed to play ${item.title}")
                                                        }
                                                        launchingLiveKey = null
                                                    }
                                                }
                                            },
                                            onQuickStatus = if (isLiveItem) null else { status ->
                                                scope.launch {
                                                    repo.upsertLibrary(
                                                        LibraryItem(
                                                            media = MediaRef(pid, item.nativeId),
                                                            mediaType = item.type,
                                                            isAnime = item.isAnime,
                                                            title = item.title,
                                                            posterUrl = item.poster,
                                                            status = status,
                                                        ),
                                                    )
                                                    libraryStatusMap = libraryStatusMap + (itemKey to status)
                                                    repo.notify("${item.title} · ${VesselI18n.tr("library.$status")}")
                                                }
                                            },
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
