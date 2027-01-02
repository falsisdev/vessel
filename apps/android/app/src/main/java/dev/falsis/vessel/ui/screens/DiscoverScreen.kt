package dev.falsis.vessel.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.foundation.border
import androidx.compose.ui.draw.blur
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import dev.falsis.vessel.ui.components.rememberSafeCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import dev.falsis.vessel.data.AiringScheduleEntry
import dev.falsis.vessel.data.DiscoverCatalogItem
import dev.falsis.vessel.data.DiscoverCatalogMosaic
import dev.falsis.vessel.data.DiscoverCatalogQuery
import dev.falsis.vessel.data.DiscoverItem
import dev.falsis.vessel.data.DiscoverLayoutEngine
import dev.falsis.vessel.data.Episode
import dev.falsis.vessel.data.HomeSection
import dev.falsis.vessel.data.LibraryItem
import dev.falsis.vessel.data.MediaDetail
import dev.falsis.vessel.data.MediaRef
import dev.falsis.vessel.data.MediaSummary
import dev.falsis.vessel.data.StreamResult
import dev.falsis.vessel.data.UiDslDocument
import dev.falsis.vessel.data.VesselRepository
import dev.falsis.vessel.ui.components.MediaPosterCard
import dev.falsis.vessel.ui.components.VesselButton
import dev.falsis.vessel.ui.components.VesselCompactIconButton
import dev.falsis.vessel.ui.components.VesselFilterChip
import dev.falsis.vessel.ui.components.VesselOutlinedButton
import dev.falsis.vessel.ui.components.VesselSearchField
import dev.falsis.vessel.ui.components.VesselSwitchRow
import dev.falsis.vessel.ui.components.VesselTextButton
import dev.falsis.vessel.ui.components.vesselFocusBorder
import dev.falsis.vessel.ui.components.vesselTopSafeInset
import dev.falsis.vessel.ui.i18n.VesselI18n
import dev.falsis.vessel.ui.isLiveMediaSummary
import dev.falsis.vessel.ui.isLiveTvPlugin
import dev.falsis.vessel.ui.isNonCatalogPlugin
import dev.falsis.vessel.ui.theme.LocalVesselFloatingNavInset
import dev.falsis.vessel.ui.theme.LocalVesselNestedScroll
import dev.falsis.vessel.ui.theme.LocalVesselPalette
import dev.falsis.vessel.ui.theme.LocalVesselUiTokens
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val DISCOVER_TRENDING_SEARCHES = listOf(
    "Breaking Bad",
    "Interstellar",
    "Attack on Titan",
    "Dune",
    "Inception",
    "Stranger Things",
    "The Last of Us",
    "One Piece",
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DiscoverScreen(
    repo: VesselRepository,
    initialPluginId: String? = null,
    searchState: SearchSessionState = remember { SearchSessionState() },
    searchScope: CoroutineScope = rememberSafeCoroutineScope(repo),
    onOpenDetails: (pluginId: String, nativeId: String) -> Unit,
    onPlayLiveStream: (pluginId: String, detail: MediaDetail, episode: Episode, streams: StreamResult, initialStreamIndex: Int) -> Unit = { _, _, _, _, _ -> },
) {
    val palette = LocalVesselPalette.current
    val nestedScrollConn = LocalVesselNestedScroll.current
    val scope = rememberSafeCoroutineScope(repo)

    val plugins by repo.plugins.collectAsState()
    val shelves by repo.homeFeedShelves.collectAsState()
    val loadingHome by repo.homeFeedLoading.collectAsState()
    val prefs by repo.uiPreferences.collectAsState()
    val discoverPrefs = prefs.discover

    val vodPlugins = remember(plugins) {
        plugins.filter { p ->
            p.enabled && p.manifest.capabilities.any { it == "vod" || it == "search" } &&
                !p.manifest.capabilities.all { it == "live_tv" }
        }
    }
    val searchablePlugins = remember(plugins) {
        plugins.filter { it.enabled && !isNonCatalogPlugin(it) }
    }
    val pluginMap = remember(plugins) { plugins.associateBy { it.manifest.id } }
    val pluginNameMap = remember(plugins) { plugins.associate { it.manifest.id to it.manifest.name } }
    val searchExcludedSet = remember(prefs.searchExcludedPluginIds) { prefs.searchExcludedPluginIds.toSet() }
    val orderedSearchPlugins = remember(searchablePlugins, prefs.searchPluginOrder, prefs.crossSource.pinTitlesContainerFirst) {
        val rank = prefs.searchPluginOrder.withIndex().associate { it.value to it.index }
        val hasExplicitTitles = "titles-container" in rank
        val pinFirst = prefs.crossSource.pinTitlesContainerFirst
        searchablePlugins.sortedBy { p ->
            val id = p.manifest.id
            if (pinFirst && !hasExplicitTitles && id == "titles-container") -1
            else rank[id] ?: Int.MAX_VALUE
        }
    }

    var selectedPluginId by remember(initialPluginId) { mutableStateOf(initialPluginId) }
    var typeFilter by remember { mutableStateOf("all") }
    var activeMode by remember { mutableStateOf("editorial") }
    var catalogMediaType by remember { mutableStateOf("movie") }
    var catalogGenre by remember { mutableStateOf("") }
    var catalogSort by remember { mutableStateOf("popular") }
    var catalogMinRating by remember { mutableIntStateOf(0) }
    var catalogPage by remember { mutableIntStateOf(1) }
    var catalogHasMore by remember { mutableStateOf(false) }
    var catalogSource by remember { mutableStateOf("") }
    var catalogLoading by remember { mutableStateOf(false) }
    var catalogItems by remember { mutableStateOf<List<DiscoverCatalogItem>>(emptyList()) }
    var calendarLoading by remember { mutableStateOf(false) }
    var calendarEntries by remember { mutableStateOf<List<AiringScheduleEntry>>(emptyList()) }
    val widgetDocs = remember { mutableStateMapOf<String, UiDslDocument>() }
    var spotlightIndex by remember { mutableIntStateOf(0) }
    var showBlocksDialog by remember { mutableStateOf(false) }
    var activeMosaic by remember { mutableStateOf<DiscoverCatalogMosaic?>(null) }
    var roulettePick by remember { mutableStateOf<DiscoverItem?>(null) }
    var rouletteSpinning by remember { mutableStateOf(false) }
    var libraryStatusMap by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var launchingLiveKey by remember { mutableStateOf<String?>(null) }

    val showSearchBar = discoverPrefs.showSearchBar
    val hasActiveSearch = showSearchBar && (
        searchState.query.isNotBlank() ||
            searchState.searching ||
            searchState.results.isNotEmpty()
        )

    LaunchedEffect(Unit) {
        runCatching {
            libraryStatusMap = repo.listLibrary().associate {
                "${it.media.pluginId}:${it.media.nativeId}" to it.status
            }
        }
    }

    LaunchedEffect(repo, searchState) {
        repo.searchEvents.collect { ev ->
            if (ev.searchId != searchState.activeSearchId) return@collect
            if (ev.done) {
                searchState.searching = false
            } else if (ev.items.isNotEmpty()) {
                val incoming = ev.items.map { ev.pluginId to it }
                val existingKeys = searchState.results.mapTo(HashSet()) { "${it.first}:${it.second.nativeId}" }
                val uniqueNew = incoming.filter { existingKeys.add("${it.first}:${it.second.nativeId}") }
                if (uniqueNew.isNotEmpty()) {
                    searchState.results = searchState.results + uniqueNew
                }
            }
        }
    }

    fun recordSearchHistory(term: String) {
        val clean = term.trim()
        if (clean.isEmpty()) return
        val next = (listOf(clean) + prefs.searchHistory.filterNot { it.equals(clean, ignoreCase = true) }).take(10)
        searchScope.launch { runCatching { repo.saveUiPreferences(prefs.copy(searchHistory = next)) } }
    }

    fun removeHistoryItem(term: String) {
        val next = prefs.searchHistory.filterNot { it == term }
        searchScope.launch { runCatching { repo.saveUiPreferences(prefs.copy(searchHistory = next)) } }
    }

    fun clearSearchHistory() {
        searchScope.launch { runCatching { repo.saveUiPreferences(prefs.copy(searchHistory = emptyList())) } }
    }

    fun stopSearch() {
        searchState.searching = false
        searchState.activeSearchId = null
        searchScope.launch { runCatching { repo.cancelSearch() } }
    }

    fun resetSearch() {
        stopSearch()
        searchState.reset()
    }

    fun triggerSearch(overrideQuery: String? = null) {
        val q = (overrideQuery ?: searchState.query).trim()
        if (q.isEmpty()) return
        if (overrideQuery != null) searchState.query = q
        recordSearchHistory(q)
        searchState.results = emptyList()
        val chosenPluginId = selectedPluginId
        val targetPluginIds: List<String>? = when {
            chosenPluginId != null -> listOf(chosenPluginId)
            searchExcludedSet.isNotEmpty() -> orderedSearchPlugins
                .filterNot { it.manifest.id in searchExcludedSet }
                .map { it.manifest.id }
            else -> null
        }
        val canSearch = searchablePlugins.isNotEmpty() && (targetPluginIds == null || targetPluginIds.isNotEmpty())
        searchState.searching = canSearch
        searchScope.launch {
            runCatching {
                repo.cancelSearch()
                if (canSearch) {
                    searchState.activeSearchId = repo.searchStreams(query = q, pluginIds = targetPluginIds)
                } else {
                    searchState.searching = false
                }
            }.onFailure {
                searchState.searching = false
                repo.notifyError(it, "Search failed")
            }
        }
    }

    val filteredSearchBuckets = remember(searchState.results, typeFilter, selectedPluginId, pluginNameMap, orderedSearchPlugins) {
        val filtered = searchState.results.filter { (pid, item) ->
            val typeOk = when (typeFilter) {
                "movie" -> item.type == "movie" && !item.isAnime
                "series" -> item.type == "series" && !item.isAnime
                "anime" -> item.isAnime
                else -> true
            }
            val plugOk = selectedPluginId == null || pid == selectedPluginId
            typeOk && plugOk
        }
        val orderRank = orderedSearchPlugins.withIndex().associate { it.value.manifest.id to it.index }
        filtered.groupBy { it.first }
            .entries
            .sortedBy { orderRank[it.key] ?: Int.MAX_VALUE }
            .map { (pid, pairs) -> Triple(pid, pluginNameMap[pid] ?: pid, pairs.map { it.second }) }
    }

    val feedsByPlugin = remember(shelves) {
        val map = LinkedHashMap<String, List<HomeSection>>()
        for (shelf in shelves) {
            if (shelf.sections.isNotEmpty()) {
                map[shelf.pluginId] = shelf.sections
            }
        }
        map
    }

    // Trigger SWR load if shelves are still empty
    LaunchedEffect(vodPlugins) {
        if (shelves.isEmpty() && vodPlugins.isNotEmpty()) {
            repo.loadHomeFeedsProgressive(vodPlugins.map { it.manifest.id }, forceRefresh = false)
        }
    }

    val layout = remember(vodPlugins, feedsByPlugin, selectedPluginId, typeFilter) {
        DiscoverLayoutEngine.build(vodPlugins, feedsByPlugin, selectedPluginId, typeFilter)
    }

    LaunchedEffect(layout.spotlights.size) {
        if (spotlightIndex >= layout.spotlights.size) spotlightIndex = 0
    }

    fun loadExternalCatalog(reset: Boolean = true) {
        if (reset) {
            catalogPage = 1
            catalogItems = emptyList()
        }
        val targetPage = catalogPage
        catalogLoading = true
        scope.launch {
            runCatching {
                repo.discoverCatalog(
                    DiscoverCatalogQuery(
                        mediaType = catalogMediaType,
                        genre = catalogGenre.takeIf { it.isNotBlank() },
                        sort = catalogSort,
                        minRating = catalogMinRating.takeIf { it > 0 },
                        page = targetPage,
                    ),
                )
            }.onSuccess { res ->
                catalogSource = res.source
                catalogHasMore = res.hasMore
                catalogItems = if (reset) {
                    res.items
                } else {
                    val seen = catalogItems.map { it.canonicalId }.toSet()
                    catalogItems + res.items.filter { it.canonicalId !in seen }
                }
            }.onFailure {
                repo.notifyError(it, "Catalog load failed")
            }
            catalogLoading = false
        }
    }

    fun loadAiringCalendar() {
        calendarLoading = true
        scope.launch {
            runCatching { repo.getAiringSchedule() }
                .onSuccess { calendarEntries = it }
                .onFailure { repo.notifyError(it, "Calendar load failed") }
            calendarLoading = false
        }
    }

    LaunchedEffect(activeMode) {
        if (activeMode == "catalog" && catalogItems.isEmpty()) loadExternalCatalog(reset = true)
        if (activeMode == "calendar" && calendarEntries.isEmpty()) loadAiringCalendar()
    }

    fun addToLibrary(item: DiscoverItem) {
        scope.launch {
            runCatching {
                repo.upsertLibrary(
                    LibraryItem(
                        media = MediaRef(item.pluginId, item.summary.nativeId),
                        mediaType = item.summary.type,
                        isAnime = item.summary.isAnime,
                        title = item.summary.title,
                        posterUrl = item.summary.poster,
                        year = item.summary.year,
                        status = "plan_to_watch",
                    ),
                )
            }.onSuccess {
                repo.notify("${item.summary.title} · ${VesselI18n.tr("discover.added_to_list")}")
            }.onFailure {
                repo.notifyError(it, "Failed to add to list")
            }
        }
    }

    fun spinRoulette() {
        val pool = layout.roulettePool
        if (pool.isEmpty() || rouletteSpinning) return
        rouletteSpinning = true
        scope.launch {
            repeat(5) {
                roulettePick = pool.random()
                delay(75)
            }
            roulettePick = pool.random()
            rouletteSpinning = false
        }
    }

    val pluginDiscoverWidgets = remember(vodPlugins, selectedPluginId) {
        vodPlugins.filter { p ->
            (selectedPluginId == null || p.manifest.id == selectedPluginId) &&
                p.manifest.uiModules.any { m -> m.slot == "discover_widget" }
        }
    }

    LaunchedEffect(pluginDiscoverWidgets) {
        pluginDiscoverWidgets.forEach { plug ->
            val mod = plug.manifest.uiModules.firstOrNull { it.slot == "discover_widget" } ?: return@forEach
            val key = "${plug.manifest.id}::${mod.id}"
            if (key !in widgetDocs) {
                runCatching { repo.renderPluginUiModule(plug.manifest.id, mod.id) }
                    .getOrNull()?.let { doc -> widgetDocs[key] = doc }
            }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.bgBase)
            .vesselTopSafeInset()
            .then(nestedScrollConn?.let { Modifier.nestedScroll(it) } ?: Modifier),
        contentPadding = PaddingValues(
            start = 16.dp,
            top = 14.dp,
            end = 16.dp,
            bottom = 38.dp + LocalVesselFloatingNavInset.current,
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Single unified Header
        item(key = "discover-header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = VesselI18n.tr("discover.title"),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = VesselI18n.tr("discover.subtitle"),
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textMuted,
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (searchState.searching) {
                        VesselTextButton(onClick = { stopSearch() }, height = 32.dp) {
                            Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(3.dp))
                            Text(VesselI18n.tr("common.cancel"))
                        }
                    } else {
                        VesselCompactIconButton(
                            size = 36.dp,
                            containerColor = palette.bgSurface,
                            borderColor = palette.border.copy(alpha = 0.6f),
                            onClick = {
                                scope.launch {
                                    val ids = vodPlugins.map { it.manifest.id }
                                    if (ids.isNotEmpty()) repo.loadHomeFeedsProgressive(ids, forceRefresh = true)
                                }
                            },
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = null, tint = palette.textPrimary, modifier = Modifier.size(18.dp))
                        }
                        VesselCompactIconButton(
                            size = 36.dp,
                            containerColor = palette.bgSurface,
                            borderColor = palette.border.copy(alpha = 0.6f),
                            onClick = { showBlocksDialog = true },
                        ) {
                            Icon(Icons.Default.Tune, contentDescription = VesselI18n.tr("discover.blocks_settings"), tint = palette.accent, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }

        // Media Type Filter Chips (previously missing UI for `typeFilter`!)
        if (activeMode == "editorial" || hasActiveSearch) {
            item(key = "discover-type-chips") {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf(
                        "all" to VesselI18n.tr("discover.type_all", "All"),
                        "movie" to VesselI18n.tr("discover.type_movie", "Movies"),
                        "series" to VesselI18n.tr("discover.type_series", "Series"),
                        "anime" to VesselI18n.tr("discover.type_anime", "Anime"),
                    ).forEach { (tf, label) ->
                        VesselFilterChip(
                            selected = typeFilter == tf,
                            onClick = { typeFilter = tf },
                            label = label,
                        )
                    }
                }
            }
        }

        // Scrollable Search Bar + History + Trending (all inside the SAME LazyColumn!)
        if (showSearchBar) {
            item(key = "discover-search-bar") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (hasActiveSearch) {
                            VesselOutlinedButton(
                                onClick = { resetSearch() },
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
                            value = searchState.query,
                            onValueChange = { next ->
                                searchState.query = next
                                if (next.isBlank()) {
                                    searchState.results = emptyList()
                                    stopSearch()
                                }
                            },
                            placeholder = VesselI18n.tr("search.placeholder"),
                            imeAction = ImeAction.Search,
                            onSearch = { triggerSearch() },
                            onClear = {
                                searchState.results = emptyList()
                                stopSearch()
                            },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    if (searchState.searching) {
                        LinearProgressIndicator(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(2.dp)
                                .clip(RoundedCornerShape(999.dp)),
                            color = palette.accent,
                        )
                    }
                }
            }

            if (!hasActiveSearch) {
                val history = prefs.searchHistory.take(10)
                if (history.isNotEmpty()) {
                    item(key = "discover-search-history") {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
                                VesselTextButton(onClick = { clearSearchHistory() }, height = 28.dp) {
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
                    }
                }
                if (prefs.showSearchTrends) {
                    item(key = "discover-search-trends") {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = VesselI18n.tr("search.trending_title", "Popular Searches"),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                DISCOVER_TRENDING_SEARCHES.forEach { term ->
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = palette.bgSurface,
                                        border = BorderStroke(1.dp, palette.border.copy(alpha = 0.65f)),
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(999.dp))
                                            .vesselFocusBorder(RoundedCornerShape(999.dp))
                                            .clickable { triggerSearch(term) },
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
                }
            }
        }

        if (!hasActiveSearch) {
            item(key = "discover-mode-icon-bar") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = palette.bgSurface,
                        border = BorderStroke(1.dp, palette.border.copy(alpha = 0.55f)),
                    ) {
                        Row(
                            modifier = Modifier.padding(2.dp),
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            listOf(
                                Triple("editorial", Icons.Default.AutoAwesome, VesselI18n.tr("discover.mode_editorial", "Editorial")),
                                Triple("catalog", Icons.Default.GridView, VesselI18n.tr("discover.mode_catalog", "Catalog")),
                                Triple("calendar", Icons.Default.CalendarMonth, VesselI18n.tr("discover.mode_calendar", "Calendar")),
                            ).forEach { (mode, icon, label) ->
                                val selected = activeMode == mode
                                VesselCompactIconButton(
                                    size = 30.dp,
                                    containerColor = if (selected) palette.accent else Color.Transparent,
                                    borderColor = Color.Transparent,
                                    onClick = { activeMode = mode },
                                ) {
                                    Icon(
                                        imageVector = icon,
                                        contentDescription = label,
                                        tint = if (selected) {
                                            if (palette.isDark) Color(0xFF11111B) else Color.White
                                        } else {
                                            palette.textMuted
                                        },
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (!hasActiveSearch && activeMode == "catalog") {
            item(key = "discover-catalog-filters") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            "movie" to VesselI18n.tr("discover.type_movie", "Movies"),
                            "series" to VesselI18n.tr("discover.type_series", "Series"),
                            "anime" to VesselI18n.tr("discover.type_anime", "Anime"),
                        ).forEach { (mt, lbl) ->
                            VesselFilterChip(
                                selected = catalogMediaType == mt,
                                onClick = { catalogMediaType = mt; loadExternalCatalog(reset = true) },
                                label = lbl,
                            )
                        }
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            "popular" to VesselI18n.tr("discover.sort_popular", "Popular"),
                            "rating" to VesselI18n.tr("discover.sort_rating", "Top Rated"),
                            "latest" to VesselI18n.tr("discover.sort_latest", "Latest"),
                        ).forEach { (s, lbl) ->
                            VesselFilterChip(
                                selected = catalogSort == s,
                                onClick = { catalogSort = s; loadExternalCatalog(reset = true) },
                                label = lbl,
                            )
                        }
                        if (catalogSource.isNotBlank()) {
                            Surface(shape = RoundedCornerShape(999.dp), color = palette.bgElevated) {
                                Text(
                                    catalogSource.uppercase(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.accent,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                )
                            }
                        }
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("", "Action", "Adventure", "Comedy", "Drama", "Fantasy", "Horror", "Romance", "Sci-Fi", "Thriller").forEach { g ->
                            VesselFilterChip(
                                selected = catalogGenre == g,
                                onClick = { catalogGenre = g; loadExternalCatalog(reset = true) },
                                label = if (g.isEmpty()) VesselI18n.tr("discover.all_genres", "All Genres") else g,
                            )
                        }
                    }
                }
            }
            if (catalogLoading && catalogItems.isEmpty()) {
                item(key = "discover-catalog-loading") {
                    Box(modifier = Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(modifier = Modifier.size(28.dp), strokeWidth = 2.5.dp)
                    }
                }
            } else {
                val rows = catalogItems.chunked(3)
                items(rows.size, key = { "cat-row-$it" }) { idx ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        rows[idx].forEach { item ->
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { onOpenDetails("titles-container", item.nativeId) },
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(2f / 3f)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(palette.bgSurface),
                                ) {
                                    if (!item.poster.isNullOrBlank()) {
                                        AsyncImage(
                                            model = item.poster,
                                            contentDescription = item.title,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize(),
                                        )
                                    }
                                    item.rating?.takeIf { it > 0f }?.let { r ->
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = Color.Black.copy(alpha = 0.72f),
                                            modifier = Modifier.align(Alignment.TopEnd).padding(5.dp),
                                        ) {
                                            Text(
                                                "★ ${String.format("%.1f", r)}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color(0xFFFACC15),
                                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                                            )
                                        }
                                    }
                                }
                                Text(item.title, style = MaterialTheme.typography.labelSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            }
                        }
                        repeat((3 - rows[idx].size).coerceAtLeast(0)) { Spacer(Modifier.weight(1f)) }
                    }
                }
                if (catalogHasMore) {
                    item(key = "discover-catalog-more") {
                        Box(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                            VesselButton(
                                enabled = !catalogLoading,
                                onClick = {
                                    catalogPage += 1
                                    loadExternalCatalog(reset = false)
                                },
                            ) {
                                Text(VesselI18n.tr("discover.load_more", "Load More"))
                            }
                        }
                    }
                }
            }
        } else if (!hasActiveSearch && activeMode == "calendar") {
            if (calendarLoading) {
                item(key = "discover-cal-loading") {
                    Box(modifier = Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(modifier = Modifier.size(28.dp), strokeWidth = 2.5.dp)
                    }
                }
            } else if (calendarEntries.isEmpty()) {
                item(key = "discover-cal-empty") {
                    Surface(shape = RoundedCornerShape(16.dp), color = palette.bgSurface) {
                        Box(modifier = Modifier.fillMaxWidth().padding(28.dp), contentAlignment = Alignment.Center) {
                            Text(VesselI18n.tr("common.empty"), color = palette.textMuted)
                        }
                    }
                }
            } else {
                items(calendarEntries, key = { it.id }) { entry ->
                    val formatted = remember(entry.airingAtEpochMs) {
                        val sdf = java.text.SimpleDateFormat("EEE, MMM d · HH:mm", java.util.Locale.getDefault())
                        sdf.format(java.util.Date(entry.airingAtEpochMs))
                    }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = palette.bgSurface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenDetails(entry.pluginId, entry.nativeId) },
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            if (!entry.poster.isNullOrBlank()) {
                                AsyncImage(
                                    model = entry.poster,
                                    contentDescription = entry.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.size(width = 48.dp, height = 68.dp).clip(RoundedCornerShape(8.dp)),
                                )
                            }
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(entry.title, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    entry.episode?.let { ep ->
                                        Text("EP $ep", style = MaterialTheme.typography.labelSmall, color = palette.accent, fontWeight = FontWeight.Bold)
                                    }
                                    Text(formatted, style = MaterialTheme.typography.labelSmall, color = palette.textMuted)
                                }
                            }
                        }
                    }
                }
            }
        } else if (hasActiveSearch) {
            // Search Results mode inside the same scrollable LazyColumn
            if (filteredSearchBuckets.isEmpty() && !searchState.searching) {
                item(key = "discover-search-empty") {
                    Surface(shape = RoundedCornerShape(16.dp), color = palette.bgSurface) {
                        Box(
                            modifier = Modifier.fillMaxWidth().padding(32.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(VesselI18n.tr("search.no_results", "No results found"), color = palette.textMuted)
                        }
                    }
                }
            } else {
                filteredSearchBuckets.forEach { (pluginId, pluginName, itemsList) ->
                    item(key = "search-bucket-$pluginId") {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = pluginName,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = "${itemsList.size}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = palette.textMuted,
                                )
                            }
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                itemsIndexed(itemsList, key = { idx, it -> "$pluginId:${it.nativeId}:$idx" }) { _, media: MediaSummary ->
                                    val libKey = "$pluginId:${media.nativeId}"
                                    val plug = pluginMap[pluginId]
                                    val isLiveItem = isLiveMediaSummary(media) || (plug != null && isLiveTvPlugin(plug))
                                    MediaPosterCard(
                                        item = if (isLiveItem) media.copy(type = "live") else media,
                                        cards = prefs.cards,
                                        currentStatus = if (isLiveItem) null else libraryStatusMap[libKey],
                                        fillGridWidth = false,
                                        onClick = {
                                            if (isLiveItem) {
                                                if (launchingLiveKey == libKey) return@MediaPosterCard
                                                launchingLiveKey = libKey
                                                scope.launch {
                                                    runCatching {
                                                        val detail = repo.getDetails(pluginId, media.nativeId)
                                                        val ep = detail.episodes.firstOrNull() ?: Episode(
                                                            streamId = media.nativeId,
                                                            season = 0,
                                                            episode = 0,
                                                            title = detail.title,
                                                        )
                                                        val sr = repo.getStreams(pluginId, ep.streamId)
                                                        if (sr.streams.isNotEmpty()) {
                                                            onPlayLiveStream(pluginId, detail, ep, sr, 0)
                                                        } else {
                                                            onOpenDetails(pluginId, media.nativeId)
                                                        }
                                                    }.onFailure {
                                                        onOpenDetails(pluginId, media.nativeId)
                                                    }
                                                    launchingLiveKey = null
                                                }
                                            } else {
                                                onOpenDetails(pluginId, media.nativeId)
                                            }
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        } else if (layout.roulettePool.isEmpty()) {
            item {
                Surface(shape = RoundedCornerShape(16.dp), color = palette.bgSurface) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        if (loadingHome) {
                            CircularProgressIndicator(modifier = Modifier.size(26.dp), strokeWidth = 2.5.dp)
                            Text(VesselI18n.tr("discover.loading"), color = palette.textMuted)
                        } else {
                            Text(VesselI18n.tr("discover.empty"), color = palette.textMuted)
                        }
                    }
                }
            }
        } else {
            // 1. Editorial Spotlight
            if (discoverPrefs.showSpotlight && layout.spotlights.isNotEmpty()) {
                val active = layout.spotlights[spotlightIndex.coerceIn(0, layout.spotlights.lastIndex)]
                item(key = "discover-spotlight") {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = palette.bgSurface,
                        border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.25f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(270.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .vesselFocusBorder(RoundedCornerShape(20.dp))
                            .clickable { onOpenDetails(active.pluginId, active.summary.nativeId) },
                    ) {
                        Box(modifier = Modifier.fillMaxSize()) {
                            if (!active.summary.poster.isNullOrBlank()) {
                                AsyncImage(
                                    model = dev.falsis.vessel.ui.components.rememberSizedImageRequest(active.summary.poster, 960, 540),
                                    contentDescription = active.summary.title,
                                    contentScale = ContentScale.Crop,
                                    alignment = Alignment.TopCenter,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.horizontalGradient(
                                            0.0f to Color.Black.copy(alpha = 0.82f),
                                            0.52f to Color.Black.copy(alpha = 0.42f),
                                            1.0f to Color.Black.copy(alpha = 0.12f),
                                        ),
                                    ),
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.verticalGradient(
                                            0.0f to Color.Black.copy(alpha = 0.12f),
                                            0.45f to Color.Transparent,
                                            1.0f to Color.Black.copy(alpha = 0.88f),
                                        ),
                                    ),
                            )
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = palette.accent.copy(alpha = 0.9f),
                                modifier = Modifier.align(Alignment.TopStart).padding(14.dp),
                            ) {
                                Text(
                                    text = VesselI18n.tr("discover.spotlight_badge"),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.Black,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                )
                            }
                            Column(
                                modifier = Modifier.align(Alignment.BottomStart).padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = active.summary.title,
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(active.pluginName, style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.85f))
                                    active.summary.year?.let {
                                        Text("· $it", style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.78f))
                                    }
                                    active.summary.rating?.takeIf { it > 0f }?.let { r ->
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                            Icon(Icons.Default.Star, contentDescription = null, tint = Color(0xFFFACC15), modifier = Modifier.size(14.dp))
                                            Text(String.format("%.1f", r), style = MaterialTheme.typography.labelMedium, color = Color.White)
                                        }
                                    }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    VesselButton(onClick = { onOpenDetails(active.pluginId, active.summary.nativeId) }) {
                                        Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(VesselI18n.tr("discover.view_details"))
                                    }
                                    VesselOutlinedButton(onClick = { addToLibrary(active) }) {
                                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(15.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(VesselI18n.tr("discover.add_to_list"))
                                    }
                                    Spacer(Modifier.weight(1f))
                                    if (layout.spotlights.size > 1) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                            layout.spotlights.forEachIndexed { idx, _ ->
                                                Box(
                                                    modifier = Modifier
                                                        .size(if (idx == spotlightIndex) 18.dp else 7.dp, 7.dp)
                                                        .clip(CircleShape)
                                                        .background(if (idx == spotlightIndex) palette.accent else Color.White.copy(alpha = 0.4f))
                                                        .clickable { spotlightIndex = idx },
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

            // 2. Asymmetric Bento Grid
            if (discoverPrefs.showBento && layout.bentoItems.size >= 3) {
                item(key = "discover-bento") {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = VesselI18n.tr("discover.bento_title"),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                            val isWide = maxWidth >= 600.dp
                            val lead = layout.bentoItems[0]
                            val side = layout.bentoItems.drop(1).take(if (isWide) 4 else 2)
                            if (isWide) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().height(250.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    BentoTile(
                                        item = lead,
                                        isLarge = true,
                                        modifier = Modifier.weight(1.25f).fillMaxHeight(),
                                        onClick = { onOpenDetails(lead.pluginId, lead.summary.nativeId) },
                                    )
                                    Column(
                                        modifier = Modifier.weight(1f).fillMaxHeight(),
                                        verticalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        side.chunked(2).forEach { pair ->
                                            Row(
                                                modifier = Modifier.weight(1f).fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                            ) {
                                                pair.forEach { entry ->
                                                    BentoTile(
                                                        item = entry,
                                                        isLarge = false,
                                                        modifier = Modifier.weight(1f).fillMaxHeight(),
                                                        onClick = { onOpenDetails(entry.pluginId, entry.summary.nativeId) },
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            } else {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    BentoTile(
                                        item = lead,
                                        isLarge = true,
                                        modifier = Modifier.fillMaxWidth().height(180.dp),
                                        onClick = { onOpenDetails(lead.pluginId, lead.summary.nativeId) },
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth().height(130.dp),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        side.forEach { entry ->
                                            BentoTile(
                                                item = entry,
                                                isLarge = false,
                                                modifier = Modifier.weight(1f).fillMaxHeight(),
                                                onClick = { onOpenDetails(entry.pluginId, entry.summary.nativeId) },
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 3. Top 10 Ranked Rail
            if (discoverPrefs.showTop10 && layout.top10.isNotEmpty()) {
                item(key = "discover-top10") {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = VesselI18n.tr("discover.top10_title"),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                            itemsIndexed(layout.top10, key = { _, it -> "t10:${it.key}" }) { idx, item ->
                                Box(
                                    modifier = Modifier
                                        .width(152.dp)
                                        .height(178.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .vesselFocusBorder(RoundedCornerShape(14.dp))
                                        .clickable { onOpenDetails(item.pluginId, item.summary.nativeId) },
                                ) {
                                    Text(
                                        text = "${idx + 1}",
                                        fontSize = 86.sp,
                                        fontWeight = FontWeight.Black,
                                        color = palette.accent.copy(alpha = 0.28f),
                                        modifier = Modifier.align(Alignment.BottomStart).padding(start = 2.dp, bottom = 0.dp),
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = palette.bgElevated,
                                        modifier = Modifier
                                            .width(114.dp)
                                            .height(166.dp)
                                            .align(Alignment.CenterEnd),
                                    ) {
                                        Box {
                                            if (!item.summary.poster.isNullOrBlank()) {
                                                AsyncImage(
                                                    model = dev.falsis.vessel.ui.components.rememberSizedImageRequest(item.summary.poster, 320, 480),
                                                    contentDescription = item.summary.title,
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier.fillMaxSize(),
                                                )
                                            }
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .background(
                                                        Brush.verticalGradient(
                                                            0.55f to Color.Transparent,
                                                            1.0f to Color.Black.copy(alpha = 0.85f),
                                                        ),
                                                    ),
                                            )
                                            Text(
                                                text = item.summary.title,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = Color.White,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.align(Alignment.BottomStart).padding(6.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 4. Surprise Roulette
            val pick = roulettePick ?: layout.roulettePool.firstOrNull()
            if (discoverPrefs.showRoulette && pick != null) {
                item(key = "discover-roulette") {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = palette.bgSurface,
                        border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.35f)),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(palette.accent.copy(alpha = 0.14f), Color.Transparent),
                                    ),
                                )
                                .padding(14.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = palette.bgElevated,
                                modifier = Modifier
                                    .width(74.dp)
                                    .height(106.dp)
                                    .clickable { onOpenDetails(pick.pluginId, pick.summary.nativeId) },
                            ) {
                                if (!pick.summary.poster.isNullOrBlank()) {
                                    AsyncImage(
                                        model = dev.falsis.vessel.ui.components.rememberSizedImageRequest(pick.summary.poster, 360, 540),
                                        contentDescription = pick.summary.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize().alpha(if (rouletteSpinning) 0.55f else 1f),
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                    Icon(Icons.Default.Casino, contentDescription = null, tint = palette.accent, modifier = Modifier.size(16.dp))
                                    Text(
                                        text = VesselI18n.tr("discover.roulette_title"),
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = palette.accent,
                                    )
                                }
                                Text(
                                    text = pick.summary.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "${pick.pluginName}${pick.summary.year?.let { " · $it" } ?: ""}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textMuted,
                                )
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    VesselButton(onClick = { spinRoulette() }, enabled = !rouletteSpinning) {
                                        Text(
                                            if (roulettePick == null) VesselI18n.tr("discover.roulette_spin")
                                            else VesselI18n.tr("discover.roulette_again"),
                                            style = MaterialTheme.typography.labelSmall,
                                        )
                                    }
                                    VesselOutlinedButton(onClick = { onOpenDetails(pick.pluginId, pick.summary.nativeId) }) {
                                        Text(VesselI18n.tr("discover.view_details"), style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 5. Glassmorphism Catalog Mosaics
            if (discoverPrefs.showCatalogMosaics && layout.mosaics.isNotEmpty()) {
                item(key = "discover-mosaics") {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = VesselI18n.tr("discover.mosaics_title"),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            itemsIndexed(layout.mosaics, key = { _, m -> m.id }) { _, mosaic ->
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = palette.bgSurface.copy(alpha = 0.85f),
                                    border = BorderStroke(1.dp, palette.border.copy(alpha = 0.65f)),
                                    modifier = Modifier
                                        .width(236.dp)
                                        .height(142.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                        .vesselFocusBorder(RoundedCornerShape(16.dp))
                                        .clickable { activeMosaic = mosaic },
                                ) {
                                    Box(modifier = Modifier.fillMaxSize().padding(12.dp)) {
                                        // Tilted 3-poster collage on right
                                        mosaic.previewPosters.take(3).forEachIndexed { i, url ->
                                            AsyncImage(
                                                model = dev.falsis.vessel.ui.components.rememberSizedImageRequest(url, 220, 320),
                                                contentDescription = null,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier
                                                    .size(width = 58.dp, height = 84.dp)
                                                    .align(Alignment.CenterEnd)
                                                    .graphicsLayer {
                                                        translationX = -(i * 22f)
                                                        rotationZ = (i - 1) * -7f
                                                    }
                                                    .clip(RoundedCornerShape(8.dp)),
                                            )
                                        }
                                        Column(
                                            modifier = Modifier.align(Alignment.BottomStart).fillMaxWidth(0.62f),
                                            verticalArrangement = Arrangement.spacedBy(2.dp),
                                        ) {
                                            Text(
                                                text = mosaic.pluginName,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = palette.accent,
                                                maxLines = 1,
                                            )
                                            Text(
                                                text = mosaic.sectionTitle,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            Text(
                                                text = VesselI18n.tr("discover.mosaics_items", "{count} titles")
                                                    .replace("{count}", "${mosaic.items.size}"),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = palette.textMuted,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 6. Plugin Studio UI DSL Discover Widgets slot indicator
            if (discoverPrefs.showPluginWidgets && pluginDiscoverWidgets.isNotEmpty()) {
                item(key = "discover-plugin-widgets") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = VesselI18n.tr("discover.plugin_modules"),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        pluginDiscoverWidgets.forEach { plug ->
                            val mod = plug.manifest.uiModules.firstOrNull { it.slot == "discover_widget" }
                            val key = mod?.let { "${plug.manifest.id}::${it.id}" }
                            val doc = key?.let { widgetDocs[it] }
                            if (doc != null && mod != null) {
                                dev.falsis.vessel.ui.components.PluginDslComposeRenderer(
                                    node = doc.root,
                                    onAction = { actionObj ->
                                        val kind = (actionObj["kind"] as? kotlinx.serialization.json.JsonPrimitive)?.content
                                        when (kind) {
                                            "open_details" -> {
                                                val nid = (actionObj["nativeId"] as? kotlinx.serialization.json.JsonPrimitive)?.content
                                                if (!nid.isNullOrBlank()) onOpenDetails(plug.manifest.id, nid)
                                            }
                                            "show_toast" -> {
                                                val msg = (actionObj["message"] as? kotlinx.serialization.json.JsonPrimitive)?.content
                                                if (!msg.isNullOrBlank()) repo.notify(msg)
                                            }
                                        }
                                    },
                                    onInteract = { actionId, payload ->
                                        scope.launch {
                                            repo.dispatchPluginUiAction(plug.manifest.id, mod.id, actionId, payload.toString())
                                                ?.let { updated -> widgetDocs[key] = updated }
                                        }
                                    },
                                )
                            } else {
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = palette.bgSurface,
                                    border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.28f)),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Text(plug.manifest.name, fontWeight = FontWeight.SemiBold)
                                        Text(mod?.title ?: "discover_widget", style = MaterialTheme.typography.labelSmall, color = palette.accent)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Blocks toggle dialog
    if (showBlocksDialog) {
        AlertDialog(
            onDismissRequest = { showBlocksDialog = false },
            title = { Text(VesselI18n.tr("discover.blocks_settings")) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    fun updateDiscover(transform: (dev.falsis.vessel.data.DiscoverPreferences) -> dev.falsis.vessel.data.DiscoverPreferences) {
                        scope.launch {
                            repo.updateUiPreferences { cur -> cur.copy(discover = transform(cur.discover)) }
                        }
                    }
                    if (vodPlugins.isNotEmpty()) {
                        Text(
                            text = VesselI18n.tr("search.all_plugins", "Source Plugin"),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.accent,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            VesselFilterChip(
                                selected = selectedPluginId == null,
                                onClick = {
                                    selectedPluginId = null
                                    if (hasActiveSearch && searchState.query.isNotBlank()) triggerSearch()
                                },
                                label = VesselI18n.tr("discover.all_plugins"),
                            )
                            vodPlugins.forEach { plug ->
                                VesselFilterChip(
                                    selected = selectedPluginId == plug.manifest.id,
                                    onClick = {
                                        selectedPluginId = if (selectedPluginId == plug.manifest.id) null else plug.manifest.id
                                        if (hasActiveSearch && searchState.query.isNotBlank()) triggerSearch()
                                    },
                                    label = plug.manifest.name,
                                )
                            }
                        }
                        HorizontalDivider(color = palette.border.copy(alpha = 0.4f), modifier = Modifier.padding(vertical = 4.dp))
                    }
                    VesselSwitchRow(title = VesselI18n.tr("settings.discover_show_search_bar", "Show search bar in Discover"), checked = discoverPrefs.showSearchBar, onCheckedChange = { v -> updateDiscover { it.copy(showSearchBar = v) } })
                    VesselSwitchRow(title = VesselI18n.tr("discover.block_spotlight"), checked = discoverPrefs.showSpotlight, onCheckedChange = { v -> updateDiscover { it.copy(showSpotlight = v) } })
                    VesselSwitchRow(title = VesselI18n.tr("discover.block_bento"), checked = discoverPrefs.showBento, onCheckedChange = { v -> updateDiscover { it.copy(showBento = v) } })
                    VesselSwitchRow(title = VesselI18n.tr("discover.block_top10"), checked = discoverPrefs.showTop10, onCheckedChange = { v -> updateDiscover { it.copy(showTop10 = v) } })
                    VesselSwitchRow(title = VesselI18n.tr("discover.block_mosaics"), checked = discoverPrefs.showCatalogMosaics, onCheckedChange = { v -> updateDiscover { it.copy(showCatalogMosaics = v) } })
                    VesselSwitchRow(title = VesselI18n.tr("discover.block_roulette"), checked = discoverPrefs.showRoulette, onCheckedChange = { v -> updateDiscover { it.copy(showRoulette = v) } })
                    VesselSwitchRow(title = VesselI18n.tr("discover.block_plugin_widgets"), checked = discoverPrefs.showPluginWidgets, onCheckedChange = { v -> updateDiscover { it.copy(showPluginWidgets = v) } })
                }
            },
            confirmButton = {
                VesselTextButton(onClick = { showBlocksDialog = false }) {
                    Text(VesselI18n.tr("common.close", "Close"))
                }
            },
        )
    }

    // Full-screen Catalog Grid overlay
    val mosaic = activeMosaic
    if (mosaic != null) {
        var filterQuery by remember(mosaic.id) { mutableStateOf("") }
        var sortMode by remember(mosaic.id) { mutableStateOf("default") }
        val shown = remember(mosaic.items, filterQuery, sortMode) {
            val q = filterQuery.trim().lowercase()
            val base = if (q.isEmpty()) mosaic.items else mosaic.items.filter { it.summary.title.lowercase().contains(q) }
            when (sortMode) {
                "rating" -> base.sortedByDescending { it.summary.rating ?: 0f }
                "year" -> base.sortedByDescending { it.summary.year ?: 0 }
                else -> base
            }
        }
        Surface(modifier = Modifier.fillMaxSize(), color = palette.bgBase) {
            Column(modifier = Modifier.fillMaxSize().vesselTopSafeInset().padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    VesselCompactIconButton(size = 36.dp, onClick = { activeMosaic = null }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = VesselI18n.tr("common.back"))
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(mosaic.sectionTitle, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(mosaic.pluginName, style = MaterialTheme.typography.labelSmall, color = palette.accent)
                    }
                }
                VesselSearchField(
                    value = filterQuery,
                    onValueChange = { filterQuery = it },
                    placeholder = VesselI18n.tr("discover.catalog_filter"),
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        "default" to VesselI18n.tr("discover.sort_default"),
                        "rating" to VesselI18n.tr("discover.sort_rating"),
                        "year" to VesselI18n.tr("discover.sort_year"),
                    ).forEach { (k, lbl) ->
                        VesselFilterChip(selected = sortMode == k, onClick = { sortMode = k }, label = lbl)
                    }
                }
                HorizontalDivider(color = palette.border.copy(alpha = 0.35f))
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 112.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    items(shown, key = { it.key }) { item ->
                        Column(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .vesselFocusBorder(RoundedCornerShape(10.dp))
                                .clickable {
                                    activeMosaic = null
                                    onOpenDetails(item.pluginId, item.summary.nativeId)
                                },
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = palette.bgSurface,
                                modifier = Modifier.fillMaxWidth().aspectRatio(2f / 3f),
                            ) {
                                if (!item.summary.poster.isNullOrBlank()) {
                                    AsyncImage(
                                        model = dev.falsis.vessel.ui.components.rememberSizedImageRequest(item.summary.poster, 260, 390),
                                        contentDescription = item.summary.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                }
                            }
                            Text(
                                text = item.summary.title,
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BentoTile(
    item: DiscoverItem,
    isLarge: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val palette = LocalVesselPalette.current
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = palette.bgSurface,
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .vesselFocusBorder(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            if (!item.summary.poster.isNullOrBlank()) {
                AsyncImage(
                    model = dev.falsis.vessel.ui.components.rememberSizedImageRequest(item.summary.poster, 260, 390),
                    contentDescription = item.summary.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0.35f to Color.Transparent,
                            1.0f to Color.Black.copy(alpha = 0.88f),
                        ),
                    ),
            )
            Column(
                modifier = Modifier.align(Alignment.BottomStart).padding(if (isLarge) 12.dp else 8.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                if (isLarge) {
                    Text(item.pluginName, style = MaterialTheme.typography.labelSmall, color = palette.accent, maxLines = 1)
                }
                Text(
                    text = item.summary.title,
                    style = if (isLarge) MaterialTheme.typography.titleMedium else MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = if (isLarge) 2 else 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
