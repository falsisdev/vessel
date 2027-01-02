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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import dev.falsis.vessel.ui.components.rememberSafeCoroutineScope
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
import dev.falsis.vessel.data.PluginListEntry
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
private val TRENDING_SEARCH_TERMS = listOf(
    "Breaking Bad",
    "Interstellar",
    "Attack on Titan",
    "Dune",
    "Inception",
    "Stranger Things",
    "The Last of Us",
    "One Piece",
)

@Stable
class SearchSessionState {
    var query by mutableStateOf("")
    var selectedType by mutableStateOf("all")
    var selectedPluginId by mutableStateOf<String?>(null)
    var activeSearchId by mutableStateOf<String?>(null)
    var searching by mutableStateOf(false)
    var results by mutableStateOf<List<Pair<String, MediaSummary>>>(emptyList())
    val gridState = LazyGridState()

    fun reset() {
        query = ""
        selectedType = "all"
        selectedPluginId = null
        activeSearchId = null
        searching = false
        results = emptyList()
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SearchScreen(
    repo: VesselRepository,
    state: SearchSessionState = remember { SearchSessionState() },
    searchScope: CoroutineScope = rememberSafeCoroutineScope(repo),
    onOpenDetails: (pluginId: String, nativeId: String) -> Unit,
    onPlayLiveStream: (pluginId: String, detail: MediaDetail, episode: Episode, streams: StreamResult, initialStreamIndex: Int) -> Unit = { _, _, _, _, _ -> },
) {
    val palette = LocalVesselPalette.current
    val context = androidx.compose.ui.platform.LocalContext.current
    var isOffline by rememberIsDeviceOffline()
    if (isOffline) {
        VesselOfflineEmptyScreen(
            onRetry = { isOffline = isDeviceOffline(context) },
        )
        return
    }
    val scope = rememberSafeCoroutineScope(repo)
    val plugins by repo.plugins.collectAsState()
    val prefs by repo.uiPreferences.collectAsState()
    val enabledPlugins = remember(plugins) {
        plugins.filter { it.enabled && !isNonCatalogPlugin(it) }
    }
    val pluginMap = remember(plugins) { plugins.associateBy { it.manifest.id } }
    val pluginNameMap = remember(plugins) { plugins.associate { it.manifest.id to it.manifest.name } }
    var launchingLiveKey by remember { mutableStateOf<String?>(null) }

    var showPluginMenu by remember { mutableStateOf(false) }
    var showSourcesModal by remember { mutableStateOf(false) }
    var libraryStatusMap by remember { mutableStateOf<Map<String, String>>(emptyMap()) }

    val searchPluginOrder = prefs.searchPluginOrder
    val pinTitlesFirst = prefs.crossSource.pinTitlesContainerFirst
    val searchExcludedSet = remember(prefs.searchExcludedPluginIds) { prefs.searchExcludedPluginIds.toSet() }
    val orderedSearchPlugins = remember(enabledPlugins, searchPluginOrder, pinTitlesFirst) {
        val rank = searchPluginOrder.withIndex().associate { it.value to it.index }
        val hasExplicitTitles = "titles-container" in rank
        enabledPlugins.sortedBy { p ->
            val id = p.manifest.id
            if (pinTitlesFirst && !hasExplicitTitles && id == "titles-container") -1
            else rank[id] ?: Int.MAX_VALUE
        }
    }
    val hasCustomSearchOrder = searchPluginOrder.isNotEmpty() || searchExcludedSet.isNotEmpty()

    fun persistSearchSourcePrefs(order: List<String>, excluded: List<String>) {
        searchScope.launch {
            runCatching {
                repo.saveUiPreferences(
                    prefs.copy(
                        searchPluginOrder = order,
                        searchExcludedPluginIds = excluded,
                    ),
                )
            }
        }
    }

    val hasActiveSearch = state.query.isNotBlank() ||
        state.searching ||
        state.results.isNotEmpty() ||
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
        val chosenPluginId = state.selectedPluginId
        val targetPluginIds: List<String>? = when {
            chosenPluginId != null -> listOf(chosenPluginId)
            searchExcludedSet.isNotEmpty() -> orderedSearchPlugins
                .filterNot { it.manifest.id in searchExcludedSet }
                .map { it.manifest.id }
            else -> null
        }
        val canSearch = enabledPlugins.isNotEmpty() && (targetPluginIds == null || targetPluginIds.isNotEmpty())
        state.searching = canSearch
        searchScope.launch {
            runCatching {
                repo.cancelSearch()
                if (canSearch) {
                    state.activeSearchId = repo.searchStreams(
                        query = q,
                        pluginIds = targetPluginIds,
                    )
                } else {
                    state.searching = false
                }
            }.onFailure {
                state.searching = false
                repo.notifyError(it, "Search failed")
            }
        }
    }

    fun stopSearch() {
        state.searching = false
        searchScope.launch { repo.cancelSearch() }
    }

    fun resetToInitialSearch() {
        state.reset()
        searchScope.launch { repo.cancelSearch() }
    }

    val groupedBuckets = remember(state.results, state.selectedType, state.selectedPluginId, searchPluginOrder, searchExcludedSet, pinTitlesFirst) {
        val filtered = state.results.filter { (pid, item) ->
            val pluginMatch = if (state.selectedPluginId != null) {
                pid == state.selectedPluginId
            } else {
                pid !in searchExcludedSet
            }
            val typeMatch = when (state.selectedType) {
                "movie" -> item.type == "movie"
                "series" -> item.type == "series" && !item.isAnime
                "anime" -> item.isAnime
                else -> true
            }
            pluginMatch && typeMatch
        }
        val buckets = filtered.groupBy { it.first }.toList()
        val rank = searchPluginOrder.withIndex().associate { it.value to it.index }
        val hasExplicitTitles = "titles-container" in rank
        buckets.sortedBy { (pid, _) ->
            if (pinTitlesFirst && !hasExplicitTitles && pid == "titles-container") -1
            else rank[pid] ?: Int.MAX_VALUE
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.bgBase),
    ) {
    Column(
        modifier = Modifier
            .fillMaxSize()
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
            if (state.searching) {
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
                        stopSearch()
                    }
                },
                placeholder = VesselI18n.tr("search.placeholder"),
                imeAction = ImeAction.Search,
                onSearch = { triggerSearch() },
                onClear = {
                    state.results = emptyList()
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

        if (state.searching) {
            LinearProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp)
                    .clip(RoundedCornerShape(999.dp)),
                color = palette.accent,
            )
        }

        SearchResultsBody(
            repo = repo,
            scope = scope,
            prefs = prefs,
            palette = palette,
            groupedBuckets = groupedBuckets,
            searching = state.searching,
            pluginNameMap = pluginNameMap,
            pluginMap = pluginMap,
            libraryStatusMap = libraryStatusMap,
            launchingLiveKey = launchingLiveKey,
            onLaunchingLiveKeyChange = { launchingLiveKey = it },
            onLibraryStatusUpdate = { key, status -> libraryStatusMap = libraryStatusMap + (key to status) },
            onTriggerSearch = { term -> triggerSearch(term) },
            onRemoveHistoryItem = ::removeHistoryItem,
            onClearSearchHistory = ::clearSearchHistory,
            onOpenDetails = onOpenDetails,
            onPlayLiveStream = onPlayLiveStream,
        )
    }

    if (enabledPlugins.isNotEmpty()) {
        Surface(
            shape = CircleShape,
            color = palette.bgElevated.copy(alpha = 0.94f),
            border = BorderStroke(
                1.dp,
                if (hasCustomSearchOrder) palette.accent.copy(alpha = 0.85f) else palette.border.copy(alpha = 0.65f),
            ),
            shadowElevation = 10.dp,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 16.dp, bottom = 14.dp + LocalVesselFloatingNavInset.current)
                .size(46.dp)
                .clip(CircleShape)
                .vesselFocusBorder(CircleShape)
                .clickable { showSourcesModal = true },
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    Icons.Default.FilterList,
                    contentDescription = VesselI18n.tr("search.sources_order_btn"),
                    tint = palette.accent,
                    modifier = Modifier.size(21.dp),
                )
            }
        }
    }
    }

    if (showSourcesModal) {
        SearchSourcesOrderDialog(
            plugins = orderedSearchPlugins,
            excludedIds = searchExcludedSet,
            hasCustomOrder = hasCustomSearchOrder,
            onMove = { pluginId, delta ->
                val ids = orderedSearchPlugins.map { it.manifest.id }.toMutableList()
                val idx = ids.indexOf(pluginId)
                val target = idx + delta
                if (idx >= 0 && target in ids.indices) {
                    val item = ids.removeAt(idx)
                    ids.add(target, item)
                    persistSearchSourcePrefs(ids, searchExcludedSet.toList())
                }
            },
            onToggleIncluded = { pluginId, included ->
                val next = searchExcludedSet.toMutableSet()
                if (included) next.remove(pluginId) else next.add(pluginId)
                persistSearchSourcePrefs(searchPluginOrder, next.toList())
            },
            onReset = {
                persistSearchSourcePrefs(emptyList(), emptyList())
            },
            onDismiss = { showSourcesModal = false },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SearchResultsBody(
    repo: VesselRepository,
    scope: CoroutineScope,
    prefs: dev.falsis.vessel.data.UiPreferences,
    palette: dev.falsis.vessel.ui.theme.VesselPalette,
    groupedBuckets: List<Pair<String, List<Pair<String, MediaSummary>>>>,
    searching: Boolean,
    pluginNameMap: Map<String, String>,
    pluginMap: Map<String, PluginListEntry>,
    libraryStatusMap: Map<String, String>,
    launchingLiveKey: String?,
    onLaunchingLiveKeyChange: (String?) -> Unit,
    onLibraryStatusUpdate: (String, String) -> Unit,
    onTriggerSearch: (String) -> Unit,
    onRemoveHistoryItem: (String) -> Unit,
    onClearSearchHistory: () -> Unit,
    onOpenDetails: (pluginId: String, nativeId: String) -> Unit,
    onPlayLiveStream: (
        pluginId: String,
        detail: MediaDetail,
        episode: Episode,
        streams: StreamResult,
        selectedIdx: Int,
    ) -> Unit,
) {
        val showEmpty = groupedBuckets.isEmpty() && !searching
        Box(modifier = Modifier.fillMaxSize()) {
            if (showEmpty) {
                val history = prefs.searchHistory.take(MAX_SEARCH_HISTORY)
                if (history.isNotEmpty() || prefs.showSearchTrends) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(top = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        if (history.isNotEmpty()) {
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
                            VesselTextButton(onClick = { onClearSearchHistory() }, height = 30.dp) {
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
                                                .clickable { onTriggerSearch(term) }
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
                                            onClick = { onRemoveHistoryItem(term) },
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
                        if (prefs.showSearchTrends) {
                            Text(
                                text = VesselI18n.tr("search.trending_title", "Popular Searches"),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                TRENDING_SEARCH_TERMS.forEach { term ->
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = palette.bgSurface,
                                        border = BorderStroke(1.dp, palette.border.copy(alpha = 0.65f)),
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(999.dp))
                                            .vesselFocusBorder(RoundedCornerShape(999.dp))
                                            .clickable { onTriggerSearch(term) },
                                    ) {
                                        Text(
                                            text = term,
                                            style = MaterialTheme.typography.labelMedium,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                        )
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
                                                    onLaunchingLiveKeyChange(itemKey)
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
                                                        onLaunchingLiveKeyChange(null)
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
                                                    onLibraryStatusUpdate(itemKey, status)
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

@Composable
private fun SearchSourcesOrderDialog(
    plugins: List<PluginListEntry>,
    excludedIds: Set<String>,
    hasCustomOrder: Boolean,
    onMove: (pluginId: String, delta: Int) -> Unit,
    onToggleIncluded: (pluginId: String, included: Boolean) -> Unit,
    onReset: () -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = LocalVesselPalette.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.bgElevated,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = VesselI18n.tr("search.sources_order_title"),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = VesselI18n.tr("search.sources_order_desc"),
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textMuted,
                )
            }
        },
        text = {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height((plugins.size * 56).coerceIn(120, 340).dp),
            ) {
                lazyItemsIndexed(plugins, key = { _, p -> p.manifest.id }) { idx, plugin ->
                    val included = plugin.manifest.id !in excludedIds
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = palette.bgSurface,
                        border = BorderStroke(1.dp, palette.border.copy(alpha = 0.55f)),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Switch(
                                checked = included,
                                onCheckedChange = { onToggleIncluded(plugin.manifest.id, it) },
                            )
                            Text(
                                text = plugin.manifest.name,
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (included) palette.textPrimary else palette.textMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            VesselCompactIconButton(
                                size = 28.dp,
                                enabled = idx > 0,
                                containerColor = palette.bgElevated,
                                onClick = { onMove(plugin.manifest.id, -1) },
                            ) {
                                Icon(
                                    Icons.Default.KeyboardArrowUp,
                                    contentDescription = VesselI18n.tr("search.move_up"),
                                    tint = if (idx > 0) palette.textPrimary else palette.textMuted.copy(alpha = 0.35f),
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                            VesselCompactIconButton(
                                size = 28.dp,
                                enabled = idx < plugins.lastIndex,
                                containerColor = palette.bgElevated,
                                onClick = { onMove(plugin.manifest.id, 1) },
                            ) {
                                Icon(
                                    Icons.Default.KeyboardArrowDown,
                                    contentDescription = VesselI18n.tr("search.move_down"),
                                    tint = if (idx < plugins.lastIndex) palette.textPrimary else palette.textMuted.copy(alpha = 0.35f),
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }
            }
        },
        dismissButton = {
            VesselTextButton(
                onClick = onReset,
                enabled = hasCustomOrder,
            ) {
                Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(4.dp))
                Text(VesselI18n.tr("search.reset_order"))
            }
        },
        confirmButton = {
            VesselTextButton(onClick = onDismiss) {
                Text(VesselI18n.tr("common.close"))
            }
        },
    )
}
