package dev.falsis.vessel.tv.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.falsis.vessel.data.DiscoverItem
import dev.falsis.vessel.data.DiscoverLayoutEngine
import dev.falsis.vessel.data.MediaSummary
import dev.falsis.vessel.data.VesselRepository
import dev.falsis.vessel.ui.i18n.VesselI18n
import dev.falsis.vessel.ui.theme.LocalVesselPalette
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val TV_TRENDING_SEARCHES = listOf(
    "Breaking Bad",
    "Interstellar",
    "Attack on Titan",
    "Dune",
    "Inception",
    "The Last of Us",
    "One Piece",
)

@Composable
fun TvDiscoverSearchScreen(
    repo: VesselRepository,
    firstFocusRequester: FocusRequester = remember { FocusRequester() },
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
    val discoverPrefs = prefs.discover
    val cardPrefs = prefs.cards

    val vodPlugins = remember(plugins) {
        plugins.filter { p ->
            val caps = p.manifest.capabilities
            val isLiveOnly = caps.isNotEmpty() && caps.all { it == "live_tv" }
            val isSubOnly = caps.isNotEmpty() && caps.all { it == "subtitles" || it == "streams" }
            p.enabled && !isLiveOnly && !isSubOnly
        }
    }
    val pluginNames = remember(plugins) { plugins.associate { it.manifest.id to it.manifest.name } }

    var query by remember { mutableStateOf("") }
    var showKeyboardModal by remember { mutableStateOf(false) }
    var selectedPluginId by remember { mutableStateOf<String?>(null) }
    var typeFilter by remember { mutableStateOf("all") }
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
        val nextHist = (listOf(q) + prefs.searchHistory.filterNot { it.equals(q, ignoreCase = true) }).take(8)
        scope.launch {
            runCatching { repo.saveUiPreferences(prefs.copy(searchHistory = nextHist)) }
            runCatching {
                repo.cancelSearch()
                activeSearchId = repo.searchStreams(
                    query = q,
                    pluginIds = selectedPluginId?.let { listOf(it) },
                )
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
    val layout = remember(vodPlugins, feedsByPlugin, selectedPluginId, typeFilter) {
        DiscoverLayoutEngine.build(vodPlugins, feedsByPlugin, selectedPluginId, typeFilter)
    }

    val showResults = discoverPrefs.showSearchBar && query.isNotBlank() && (searching || buckets.isNotEmpty())

    // Single unified scrollable LazyColumn — every horizontal row is a LazyRow for silky D-Pad navigation!
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0A0C12))
            .tvLazyFocusPassThrough(),
        contentPadding = PaddingValues(horizontal = 26.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item(key = "tv-disc-title") {
            Text(
                text = VesselI18n.tr("discover.title", "Keşfet"),
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White,
            )
        }

        // TV-native Search Bar button (clicking opens keyboard dialog so D-Pad NEVER gets trapped inside a TextField!)
        if (discoverPrefs.showSearchBar) {
            item(key = "tv-disc-search") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    TvPrimaryButton(
                        label = VesselI18n.tr("search.voice", "Sesli Ara"),
                        icon = Icons.Default.Mic,
                        modifier = Modifier.focusRequester(firstFocusRequester),
                        onClick = onRequestVoiceSearch,
                    )
                    TvFocusableSurface(
                        onClick = { showKeyboardModal = true },
                        modifier = Modifier.weight(1f).height(40.dp),
                        shape = RoundedCornerShape(10.dp),
                        containerColor = Color(0xFF141824),
                        focusedContainerColor = Color(0xFF1F2638),
                        contentColor = Color.White,
                        focusedContentColor = Color.White,
                        borderColor = Color.White.copy(alpha = 0.18f),
                        focusedBorderColor = Color.White,
                        focusedScale = 1.015f,
                    ) {
                        Row(
                            modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(Icons.Default.Search, contentDescription = null, tint = palette.accent, modifier = Modifier.size(18.dp))
                            Text(
                                text = query.ifBlank { VesselI18n.tr("search.placeholder", "Film, dizi veya anime ara… (OK ile yaz)") },
                                fontSize = 13.sp,
                                color = if (query.isBlank()) Color.White.copy(alpha = 0.56f) else Color.White,
                                maxLines = 1,
                            )
                        }
                    }
                    if (query.isNotBlank()) {
                        TvSecondaryButton(
                            label = VesselI18n.tr("common.clear", "Temizle"),
                            icon = Icons.Default.Clear,
                            onClick = { triggerSearch("") },
                        )
                    }
                }
            }

            if (!showResults) {
                val history = prefs.searchHistory.take(8)
                if (history.isNotEmpty()) {
                    item(key = "tv-disc-history") {
                        LazyRow(
                            modifier = Modifier.tvLazyFocusPassThrough(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            item {
                                Icon(Icons.Default.History, contentDescription = null, tint = palette.accent, modifier = Modifier.size(16.dp))
                            }
                            items(history) { term ->
                                TvFilterChip(label = term, selected = false, onClick = { triggerSearch(term) })
                            }
                            item {
                                TvFilterChip(
                                    label = VesselI18n.tr("search.clear_history", "Temizle"),
                                    icon = Icons.Default.Clear,
                                    selected = false,
                                    onClick = {
                                        scope.launch { repo.saveUiPreferences(prefs.copy(searchHistory = emptyList())) }
                                    },
                                )
                            }
                        }
                    }
                }
                if (prefs.showSearchTrends) {
                    item(key = "tv-disc-trends") {
                        LazyRow(
                            modifier = Modifier.tvLazyFocusPassThrough(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            item {
                                Text(
                                    text = VesselI18n.tr("search.trending_title", "Popüler:"),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color.White.copy(alpha = 0.65f),
                                )
                            }
                            items(TV_TRENDING_SEARCHES) { term ->
                                TvFilterChip(label = term, selected = false, onClick = { triggerSearch(term) })
                            }
                        }
                    }
                }
            }
        }

        // Plugin & Type Filter LazyRow
        item(key = "tv-disc-filters") {
            LazyRow(modifier = Modifier.tvLazyFocusPassThrough(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                val typeChips = listOf(
                    "all" to VesselI18n.tr("discover.type_all", "Tümü"),
                    "movie" to VesselI18n.tr("discover.type_movie", "Film"),
                    "series" to VesselI18n.tr("discover.type_series", "Dizi"),
                    "anime" to VesselI18n.tr("discover.type_anime", "Anime"),
                )
                items(typeChips) { (k, lbl) ->
                    TvFilterChip(
                        label = lbl,
                        selected = typeFilter == k,
                        modifier = if (!discoverPrefs.showSearchBar && k == "all") Modifier.focusRequester(firstFocusRequester) else Modifier,
                        onClick = { typeFilter = k },
                    )
                }
                item {
                    TvFilterChip(
                        label = VesselI18n.tr("discover.all_plugins", "Tüm Eklentiler"),
                        selected = selectedPluginId == null,
                        onClick = {
                            selectedPluginId = null
                            if (showResults) triggerSearch(query)
                        },
                    )
                }
                items(vodPlugins, key = { it.manifest.id }) { p ->
                    TvFilterChip(
                        label = p.manifest.name,
                        selected = selectedPluginId == p.manifest.id,
                        onClick = {
                            selectedPluginId = if (selectedPluginId == p.manifest.id) null else p.manifest.id
                            if (showResults) triggerSearch(query)
                        },
                    )
                }
            }
        }

        if (showResults) {
            if (searching && buckets.isEmpty()) {
                item(key = "tv-res-loading") {
                    Box(modifier = Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = palette.accent, modifier = Modifier.size(28.dp))
                    }
                }
            } else {
                buckets.forEach { (pid, rawItems) ->
                    val filtered = rawItems.filter { item ->
                        when (typeFilter) {
                            "movie" -> item.type == "movie" && !item.isAnime
                            "series" -> item.type == "series" && !item.isAnime
                            "anime" -> item.isAnime
                            else -> true
                        }
                    }
                    if (filtered.isEmpty()) return@forEach
                    item(key = "tv-res:$pid") {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "${pluginNames[pid] ?: pid} (${filtered.size})",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                            )
                            LazyRow(modifier = Modifier.tvLazyFocusPassThrough(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                items(filtered, key = { "$pid:${it.nativeId}" }) { item ->
                                    TvMediaCard(
                                        title = item.title,
                                        posterUrl = item.poster,
                                        subtitle = item.year?.toString(),
                                        rating = item.rating,
                                        cardPrefs = cardPrefs,
                                        onClick = { onOpenDetails(pid, item.nativeId) },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        } else {
            if (discoverPrefs.showRoulette && layout.roulettePool.isNotEmpty()) {
                item(key = "tv-disc-roulette") {
                    Surface(
                        color = Color(0xFF141824),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.25f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(
                                    text = VesselI18n.tr("discover.roulette_title", "Ne İzlesem?"),
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                )
                                Text(
                                    text = roulettePick?.let { "${it.summary.title} · ${it.pluginName}" }
                                        ?: VesselI18n.tr("discover.roulette_subtitle", "Kurulu kaynaklarından rastgele bir içerik seç"),
                                    fontSize = 12.sp,
                                    color = Color.White.copy(alpha = 0.72f),
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                TvPrimaryButton(
                                    label = VesselI18n.tr("discover.roulette_spin", "Çevir"),
                                    icon = Icons.Default.Casino,
                                    onClick = { roulettePick = layout.roulettePool.random() },
                                )
                                roulettePick?.let { pick ->
                                    TvSecondaryButton(
                                        label = VesselI18n.tr("common.open", "Aç"),
                                        onClick = { onOpenDetails(pick.pluginId, pick.summary.nativeId) },
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (discoverPrefs.showTop10 && layout.top10.isNotEmpty()) {
                item(key = "tv-disc-top10") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = VesselI18n.tr("discover.top10_title", "Öne Çıkan İlk 10"),
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                        )
                        LazyRow(modifier = Modifier.tvLazyFocusPassThrough(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            items(layout.top10, key = { "top:${it.pluginId}:${it.summary.nativeId}" }) { item ->
                                TvMediaCard(
                                    title = item.summary.title,
                                    posterUrl = item.summary.poster,
                                    subtitle = item.pluginName,
                                    rating = item.summary.rating,
                                    badge = "#${layout.top10.indexOf(item) + 1}",
                                    cardPrefs = cardPrefs,
                                    onClick = { onOpenDetails(item.pluginId, item.summary.nativeId) },
                                )
                            }
                        }
                    }
                }
            }

            if (discoverPrefs.showCatalogMosaics) {
                layout.mosaics.take(10).forEach { mosaic ->
                    item(key = "tv-mosaic:${mosaic.id}") {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "${mosaic.sectionTitle} · ${mosaic.pluginName}",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                            )
                            LazyRow(modifier = Modifier.tvLazyFocusPassThrough(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                items(mosaic.items.take(18), key = { "${mosaic.id}:${it.summary.nativeId}" }) { item ->
                                    TvMediaCard(
                                        title = item.summary.title,
                                        posterUrl = item.summary.poster,
                                        subtitle = item.summary.year?.toString(),
                                        rating = item.summary.rating,
                                        cardPrefs = cardPrefs,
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

    // Focus-trapped TV Keyboard Search Modal
    if (showKeyboardModal) {
        var draft by remember { mutableStateOf(query) }
        val inputFocus = remember { FocusRequester() }
        LaunchedEffect(Unit) {
            delay(60)
            runCatching { inputFocus.requestFocus() }
        }
        TvModalDialog(onDismissRequest = { showKeyboardModal = false }, maxWidth = 520.dp) {
            Text(VesselI18n.tr("nav.search", "Ara"), fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Color.White)
            OutlinedTextField(
                value = draft,
                onValueChange = { draft = it },
                singleLine = true,
                placeholder = { Text("Film, dizi veya anime yazın…", fontSize = 13.sp, color = Color.White.copy(alpha = 0.45f)) },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    focusedBorderColor = palette.accent,
                    unfocusedBorderColor = Color.White.copy(alpha = 0.22f),
                ),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(
                    onSearch = {
                        showKeyboardModal = false
                        triggerSearch(draft)
                    },
                ),
                modifier = Modifier.fillMaxWidth().focusRequester(inputFocus),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                TvPrimaryButton(
                    label = VesselI18n.tr("nav.search", "Ara"),
                    icon = Icons.Default.Search,
                    onClick = {
                        showKeyboardModal = false
                        triggerSearch(draft)
                    },
                )
                TvSecondaryButton(label = VesselI18n.tr("common.close", "Kapat"), onClick = { showKeyboardModal = false })
            }
        }
    }
}
