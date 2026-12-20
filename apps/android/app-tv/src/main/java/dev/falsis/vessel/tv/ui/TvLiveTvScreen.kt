package dev.falsis.vessel.tv.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import dev.falsis.vessel.data.EpgNowNext
import dev.falsis.vessel.data.Episode
import dev.falsis.vessel.data.FavoriteLiveChannel
import dev.falsis.vessel.data.HomeSection
import dev.falsis.vessel.data.LiveTvPreferences
import dev.falsis.vessel.data.MediaDetail
import dev.falsis.vessel.data.MediaSummary
import dev.falsis.vessel.data.PluginListEntry
import dev.falsis.vessel.data.StoredIptvChannel
import dev.falsis.vessel.data.StoredIptvProfile
import dev.falsis.vessel.data.StreamCandidate
import dev.falsis.vessel.data.StreamResult
import dev.falsis.vessel.data.UpsertIptvProfilePayload
import dev.falsis.vessel.data.VesselRepository
import dev.falsis.vessel.ui.i18n.VesselI18n
import dev.falsis.vessel.ui.theme.LocalVesselPalette
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private fun <T> orderByIds(items: List<T>, savedOrder: List<String>, getId: (T) -> String): List<T> {
    if (savedOrder.isEmpty() || items.size < 2) return items
    val rank = HashMap<String, Int>(savedOrder.size)
    savedOrder.forEachIndexed { idx, id -> rank[id] = idx }
    return items.withIndex()
        .sortedWith(compareBy<IndexedValue<T>> { rank[getId(it.value)] ?: Int.MAX_VALUE }.thenBy { it.index })
        .map { it.value }
}

private fun tvLiveLogoShape(style: String): Shape = when (style) {
    "circle" -> CircleShape
    "square" -> RoundedCornerShape(2.dp)
    else -> RoundedCornerShape(9.dp)
}

private fun tvLiveAspectModifier(aspect: String): Modifier = when (aspect) {
    "square" -> Modifier.aspectRatio(1f)
    "wide_16x9" -> Modifier.aspectRatio(16f / 9f)
    "classic_4x3" -> Modifier.aspectRatio(4f / 3f)
    else -> Modifier
}

private fun isTvLivePlugin(p: PluginListEntry): Boolean {
    if (!p.enabled) return false
    val caps = p.manifest.capabilities.map { it.lowercase() }
    val types = p.manifest.contentTypes.map { it.lowercase() }
    return "live_tv" in caps || "live" in caps || "live" in types
}

@Composable
fun TvLiveTvScreen(
    repo: VesselRepository,
    firstFocusRequester: FocusRequester = remember { FocusRequester() },
    onOpenOnboarding: () -> Unit,
    onPlayLive: (
        pluginId: String,
        detail: MediaDetail,
        episode: Episode,
        streams: StreamResult,
        zapList: List<TvLiveZapChannel>,
        zapIdx: Int,
        preferredStreamIdx: Int,
    ) -> Unit,
) {
    val palette = LocalVesselPalette.current
    val scope = rememberCoroutineScope()
    val plugins by repo.plugins.collectAsState()
    val prefs by repo.uiPreferences.collectAsState()
    val livePrefs = prefs.liveTv

    var mode by remember { mutableStateOf("plugins") } // plugins | iptv
    val livePlugins = remember(plugins, livePrefs.pluginOrder) {
        orderByIds(plugins.filter(::isTvLivePlugin), livePrefs.pluginOrder) { it.manifest.id }
    }
    var selectedPluginId by remember(livePlugins) {
        mutableStateOf(livePlugins.firstOrNull()?.manifest?.id)
    }
    var sections by remember { mutableStateOf<List<HomeSection>>(emptyList()) }
    var selectedSectionId by remember { mutableStateOf<String?>(null) }
    var pluginFilterQuery by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var launchingChannelId by remember { mutableStateOf<String?>(null) }

    // IPTV State
    var iptvProfiles by remember { mutableStateOf<List<StoredIptvProfile>>(emptyList()) }
    var activeProfileId by remember { mutableStateOf<String?>(null) }
    var iptvGroups by remember { mutableStateOf<List<String>>(emptyList()) }
    var activeGroup by remember { mutableStateOf<String?>(null) }
    var iptvQuery by remember { mutableStateOf("") }
    var iptvChannels by remember { mutableStateOf<List<StoredIptvChannel>>(emptyList()) }
    var favoriteIptvChannels by remember { mutableStateOf<List<StoredIptvChannel>>(emptyList()) }
    var syncingProfileId by remember { mutableStateOf<String?>(null) }
    var confirmDeleteProfileId by remember { mutableStateOf<String?>(null) }
    var selectedEpgChannel by remember { mutableStateOf<StoredIptvChannel?>(null) }
    var epgNowNext by remember { mutableStateOf<EpgNowNext?>(null) }

    // Dialog states
    var showViewDialog by remember { mutableStateOf(false) }
    var showReorderDialog by remember { mutableStateOf(false) }
    var showAddProfileDialog by remember { mutableStateOf(false) }
    var showSearchDialog by remember { mutableStateOf(false) }

    val pluginFavorites = livePrefs.favoriteChannels
    val favoriteKeySet = remember(pluginFavorites) {
        pluginFavorites.mapTo(HashSet()) { "${it.pluginId}::${it.nativeId}" }
    }
    fun isPluginFavorite(pid: String, nid: String): Boolean = "$pid::$nid" in favoriteKeySet

    fun saveLivePrefs(updated: LiveTvPreferences) {
        scope.launch {
            repo.updateUiPreferences { cur -> cur.copy(liveTv = updated) }
        }
    }

    fun togglePluginFavorite(item: MediaSummary, sectionTitle: String?) {
        val pid = item.pluginId ?: selectedPluginId ?: return
        val current = livePrefs.favoriteChannels
        val exists = current.any { it.pluginId == pid && it.nativeId == item.nativeId }
        val next = if (exists) {
            current.filterNot { it.pluginId == pid && it.nativeId == item.nativeId }
        } else {
            listOf(
                FavoriteLiveChannel(
                    pluginId = pid,
                    nativeId = item.nativeId,
                    title = item.title,
                    poster = item.poster,
                    sectionTitle = sectionTitle,
                ),
            ) + current
        }
        saveLivePrefs(livePrefs.copy(favoriteChannels = next))
    }

    suspend fun reloadIptv() {
        runCatching { iptvProfiles = repo.listIptvProfiles() }
        if (activeProfileId == null || iptvProfiles.none { it.id == activeProfileId }) {
            activeProfileId = iptvProfiles.firstOrNull()?.id
        }
        val pid = activeProfileId
        iptvGroups = if (pid != null) runCatching { repo.listIptvGroups(pid) }.getOrDefault(emptyList()) else emptyList()
        if (activeGroup != null && activeGroup !in iptvGroups) activeGroup = null
        runCatching {
            iptvChannels = repo.searchIptvChannels(
                profileId = pid,
                query = iptvQuery.ifBlank { null },
                groupTitle = activeGroup,
                favoritesOnly = livePrefs.favoritesOnly,
            )
        }
        runCatching {
            favoriteIptvChannels = repo.searchIptvChannels(
                profileId = null,
                favoritesOnly = true,
            )
        }
    }

    LaunchedEffect(confirmDeleteProfileId) {
        val t = confirmDeleteProfileId ?: return@LaunchedEffect
        delay(3500L)
        if (confirmDeleteProfileId == t) confirmDeleteProfileId = null
    }

    LaunchedEffect(selectedPluginId, mode) {
        if (mode == "plugins") {
            val pid = selectedPluginId ?: return@LaunchedEffect
            loading = true
            runCatching { repo.getHomeFeeds(listOf(pid)) }
                .onSuccess { res ->
                    val feed = res.firstOrNull()
                    if (!feed?.error.isNullOrBlank()) {
                        repo.notify("${feed?.pluginName ?: pid}: ${feed?.error}")
                    }
                    sections = feed?.sections.orEmpty()
                    if (selectedSectionId != null && sections.none { it.id == selectedSectionId }) {
                        selectedSectionId = null
                    }
                }
                .onFailure {
                    sections = emptyList()
                    repo.notifyError(it, VesselI18n.tr("tv.live_load_failed"))
                }
            loading = false
        }
    }

    LaunchedEffect(activeProfileId, activeGroup, iptvQuery, livePrefs.favoritesOnly, mode) {
        reloadIptv()
    }

    val orderedSections = remember(sections, selectedPluginId, livePrefs.sectionOrderByPlugin) {
        val pid = selectedPluginId
        val saved = if (pid != null) livePrefs.sectionOrderByPlugin[pid].orEmpty() else emptyList()
        orderByIds(sections, saved) { it.id }
    }

    var pendingDomainRetry by remember { mutableStateOf<Triple<MediaSummary, String, List<Pair<String, MediaSummary>>>?>(null) }

    fun launchPluginLiveChannel(
        ch: MediaSummary,
        sectionTitle: String,
        siblings: List<Pair<String, MediaSummary>>,
    ) {
        val pid = ch.pluginId ?: selectedPluginId ?: return
        if (launchingChannelId != null) return
        launchingChannelId = ch.nativeId
        scope.launch {
            runCatching {
                val detail = repo.getDetails(pid, ch.nativeId)
                val siblingEps = siblings.mapIndexed { idx, (st, sCh) ->
                    Episode(
                        streamId = sCh.nativeId,
                        season = 1,
                        episode = idx + 1,
                        title = sCh.title,
                        overview = st,
                        thumbnail = sCh.poster,
                    )
                }
                val ep = siblingEps.firstOrNull { it.streamId == ch.nativeId }
                    ?: detail.episodes.firstOrNull()
                    ?: Episode(
                        streamId = ch.nativeId,
                        season = 1,
                        episode = 1,
                        title = ch.title,
                        overview = sectionTitle,
                        thumbnail = ch.poster,
                    )
                val finalEpisodes = when {
                    siblingEps.any { it.streamId == ep.streamId } -> siblingEps
                    detail.episodes.isNotEmpty() -> detail.episodes
                    else -> listOf(ep)
                }
                val streams = repo.getStreams(pid, ep.streamId)
                if (streams.streams.isEmpty()) {
                    repo.notify(VesselI18n.trf("tv.player_no_channel_stream", "title" to ch.title))
                } else {
                    val preferredIdx = repo.getPreferredLiveStreamIndex(pid, detail.nativeId, ep.streamId, streams.streams)
                    val zapList = siblings.map { (st, sCh) ->
                        TvLiveZapChannel(
                            title = sCh.title,
                            url = "",
                            pluginId = sCh.pluginId ?: pid,
                            nativeId = sCh.nativeId,
                            subtitle = st,
                        )
                    }
                    val zapIdx = zapList.indexOfFirst { it.nativeId == ch.nativeId }.coerceAtLeast(0)
                    onPlayLive(
                        pid,
                        detail.copy(
                            type = "live",
                            title = detail.title.ifBlank { ch.title },
                            poster = detail.poster ?: ch.poster,
                            backdrop = detail.backdrop ?: ch.poster,
                            episodes = finalEpisodes,
                        ),
                        ep,
                        streams,
                        zapList,
                        zapIdx,
                        preferredIdx,
                    )
                }
            }.onFailure { err ->
                if (repo.enqueueDomainPromptFromError(err)) {
                    pendingDomainRetry = Triple(ch, sectionTitle, siblings)
                } else {
                    repo.notifyError(err, VesselI18n.trf("tv.live_open_failed", "title" to ch.title))
                }
            }
            launchingChannelId = null
        }
    }

    LaunchedEffect(Unit) {
        repo.domainGranted.collect {
            val retry = pendingDomainRetry ?: return@collect
            pendingDomainRetry = null
            launchPluginLiveChannel(retry.first, retry.second, retry.third)
        }
    }

    fun launchIptvChannel(ch: StoredIptvChannel, siblings: List<StoredIptvChannel>) {
        selectedEpgChannel = ch
        scope.launch {
            val tvg = ch.tvgId
            epgNowNext = if (!tvg.isNullOrBlank()) {
                runCatching { repo.getEpgNowNext(ch.profileId, tvg) }.getOrNull()
            } else null

            fun buildCandidates(item: StoredIptvChannel): List<StreamCandidate> {
                val prof = iptvProfiles.firstOrNull { it.id == item.profileId }
                val ua = prof?.userAgent?.takeIf { it.isNotBlank() } ?: item.userAgent?.takeIf { it.isNotBlank() }
                val headers = if (ua != null) mapOf("User-Agent" to ua) else emptyMap()
                val rawUrl = item.streamUrl
                val lowerUrl = rawUrl.lowercase()
                val isXtreamLive = item.streamId.startsWith("xtream-") && lowerUrl.contains("/live/")
                return when {
                    isXtreamLive && lowerUrl.endsWith(".ts") -> listOf(
                        StreamCandidate(
                            url = rawUrl.dropLast(3) + ".m3u8",
                            kind = "hls",
                            label = "${item.name} (HLS)",
                            isDefault = true,
                            flags = listOf("requires_proxy"),
                            headers = headers,
                        ),
                        StreamCandidate(
                            url = rawUrl,
                            kind = "mpeg_ts",
                            label = "${item.name} (MPEG-TS)",
                            flags = listOf("requires_proxy"),
                            headers = headers,
                        ),
                    )
                    isXtreamLive && lowerUrl.endsWith(".m3u8") -> listOf(
                        StreamCandidate(
                            url = rawUrl,
                            kind = "hls",
                            label = "${item.name} (HLS)",
                            isDefault = true,
                            flags = listOf("requires_proxy"),
                            headers = headers,
                        ),
                        StreamCandidate(
                            url = rawUrl.dropLast(5) + ".ts",
                            kind = "mpeg_ts",
                            label = "${item.name} (MPEG-TS)",
                            flags = listOf("requires_proxy"),
                            headers = headers,
                        ),
                    )
                    else -> {
                        val kind = when {
                            lowerUrl.contains(".m3u8") -> "hls"
                            lowerUrl.contains(".ts") -> "mpeg_ts"
                            else -> "auto"
                        }
                        listOf(
                            StreamCandidate(
                                url = rawUrl,
                                kind = kind,
                                label = when (kind) {
                                    "hls" -> "${item.name} (HLS)"
                                    "mpeg_ts" -> "${item.name} (MPEG-TS)"
                                    else -> item.name
                                },
                                isDefault = true,
                                flags = listOf("requires_proxy"),
                                headers = headers,
                            ),
                        )
                    }
                }
            }

            val targetSid = ch.streamId.ifBlank { ch.streamUrl }
            val candidates = buildCandidates(ch)
            val preferredIdx = repo.getPreferredLiveStreamIndex("iptv", targetSid, targetSid, candidates)
            val episodes = siblings.mapIndexed { idx, item ->
                Episode(
                    streamId = item.streamId.ifBlank { item.streamUrl },
                    season = 1,
                    episode = idx + 1,
                    title = item.name,
                    overview = item.groupTitle,
                    thumbnail = item.logoUrl,
                )
            }
            val activeEp = episodes.firstOrNull { it.streamId == targetSid }
                ?: Episode(streamId = targetSid, season = 1, episode = 1, title = ch.name, overview = ch.groupTitle, thumbnail = ch.logoUrl)
            val zapList = siblings.map { item ->
                val cands = buildCandidates(item)
                TvLiveZapChannel(
                    title = item.name,
                    url = cands.first().url,
                    headers = cands.first().headers,
                    candidates = cands,
                    subtitle = item.groupTitle,
                )
            }
            val zapIdx = siblings.indexOfFirst { it.id == ch.id }.coerceAtLeast(0)
            val detail = MediaDetail(
                nativeId = targetSid,
                pluginId = "iptv",
                type = "live",
                title = ch.name,
                poster = ch.logoUrl,
                backdrop = ch.logoUrl,
                synopsis = epgNowNext?.now?.let { VesselI18n.trf("tv.live_now", "title" to it.title) } ?: ch.groupTitle,
                genres = listOfNotNull(ch.groupTitle?.takeIf { it.isNotBlank() } ?: VesselI18n.tr("nav.live_tv")),
                episodes = episodes,
            )
            onPlayLive("iptv", detail, activeEp, StreamResult(streams = candidates), zapList, zapIdx, preferredIdx)
        }
    }

    val effectiveMode = livePrefs.viewMode.ifBlank { "grid" }
    val isRowMode = effectiveMode == "compact_list" || effectiveMode == "guide_rows"
    val prefCols = livePrefs.columns
    val gridCols = when {
        isRowMode -> GridCells.Fixed(1)
        prefCols != null && prefCols >= 1 -> GridCells.Fixed(prefCols.coerceIn(1, 5))
        effectiveMode == "showcase_tiles" -> GridCells.Adaptive(minSize = 188.dp)
        effectiveMode == "logo_wall" -> GridCells.Adaptive(minSize = 120.dp)
        else -> GridCells.Adaptive(minSize = 166.dp)
    }
    val spacing = when (livePrefs.density) {
        "compact" -> 6.dp
        "spacious" -> 14.dp
        else -> 9.dp
    }
    val cardPad = when (livePrefs.density) {
        "compact" -> 7.dp
        "spacious" -> 13.dp
        else -> 10.dp
    }
    val logoShape = tvLiveLogoShape(livePrefs.logoStyle)
    val titleMaxLines = livePrefs.titleLines.coerceIn(1, 2)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0A0C12))
            .padding(horizontal = 24.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // Header + Tabs + Action Toolbar (Search, Favorites, Reorder, Customize View)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = VesselI18n.tr("nav.live_tv"),
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                )
                TvFilterChip(
                    label = VesselI18n.tr("iptv.tab_plugins"),
                    selected = mode == "plugins",
                    modifier = Modifier.focusRequester(firstFocusRequester),
                    onClick = { mode = "plugins" },
                )
                TvFilterChip(
                    label = "${VesselI18n.tr("iptv.tab_playlists")} (${iptvProfiles.size})",
                    selected = mode == "iptv",
                    onClick = { mode = "iptv" },
                )
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val activeQuery = if (mode == "plugins") pluginFilterQuery else iptvQuery
                TvSecondaryButton(
                    label = activeQuery.ifBlank { VesselI18n.tr("nav.search") },
                    icon = Icons.Default.Search,
                    onClick = { showSearchDialog = true },
                )
                if (activeQuery.isNotBlank()) {
                    TvSecondaryButton(
                        label = "",
                        icon = Icons.Default.Clear,
                        onClick = {
                            if (mode == "plugins") pluginFilterQuery = "" else iptvQuery = ""
                        },
                    )
                }
                val favOnly = if (mode == "plugins") livePrefs.pluginFavoritesOnly else livePrefs.favoritesOnly
                TvFilterChip(
                    label = VesselI18n.tr("tv.live_fav"),
                    icon = if (favOnly) Icons.Default.Star else Icons.Default.StarBorder,
                    selected = favOnly,
                    onClick = {
                        saveLivePrefs(
                            if (mode == "plugins") {
                                livePrefs.copy(pluginFavoritesOnly = !livePrefs.pluginFavoritesOnly)
                            } else {
                                livePrefs.copy(favoritesOnly = !livePrefs.favoritesOnly)
                            },
                        )
                    },
                )
                if (mode == "plugins" && (livePlugins.size > 1 || orderedSections.size > 1)) {
                    TvSecondaryButton(
                        label = VesselI18n.tr("tv.live_reorder"),
                        icon = Icons.Default.SwapVert,
                        onClick = { showReorderDialog = true },
                    )
                }
                TvPrimaryButton(
                    label = VesselI18n.tr("common.options"),
                    icon = Icons.Default.Tune,
                    onClick = { showViewDialog = true },
                )
            }
        }

        // Top Favorites Bar (mirrors mobile LiveTvScreen Favorites bar!)
        val totalFavs = pluginFavorites.size + favoriteIptvChannels.size
        if (livePrefs.showFavoritesBar && totalFavs > 0) {
            Surface(
                color = Color(0xFF141824),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, Color(0xFFFACC15).copy(alpha = 0.25f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(Icons.Default.Star, contentDescription = null, tint = Color(0xFFFACC15), modifier = Modifier.size(15.dp))
                        Text(
                            text = "${VesselI18n.tr("iptv.favorites_section")} ($totalFavs)",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                        )
                    }
                    LazyRow(
                        modifier = Modifier.tvLazyFocusPassThrough(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        val pluginFavSiblings = pluginFavorites.map { f ->
                            (f.sectionTitle ?: f.pluginId) to MediaSummary(
                                nativeId = f.nativeId,
                                pluginId = f.pluginId,
                                type = "live",
                                title = f.title,
                                poster = f.poster,
                            )
                        }
                        itemsIndexed(pluginFavorites, key = { idx, it -> "fp:${it.pluginId}:${it.nativeId}:$idx" }) { _, fav ->
                            TvFocusableSurface(
                                onClick = {
                                    launchPluginLiveChannel(
                                        MediaSummary(
                                            nativeId = fav.nativeId,
                                            pluginId = fav.pluginId,
                                            type = "live",
                                            title = fav.title,
                                            poster = fav.poster,
                                        ),
                                        fav.sectionTitle ?: fav.pluginId,
                                        pluginFavSiblings.filter { it.second.pluginId == fav.pluginId },
                                    )
                                },
                                shape = RoundedCornerShape(9.dp),
                                containerColor = Color(0xFF1B2030),
                                focusedContainerColor = Color(0xFF283049),
                                borderColor = Color.White.copy(alpha = 0.08f),
                                focusedBorderColor = Color.White,
                                focusedScale = 1.04f,
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                                ) {
                                    if (livePrefs.showLogos) {
                                        Box(
                                            modifier = Modifier
                                                .size(24.dp)
                                                .clip(logoShape)
                                                .then(if (livePrefs.logoStyle == "plain") Modifier else Modifier.background(Color.White.copy(alpha = 0.08f))),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            if (!fav.poster.isNullOrBlank()) {
                                                AsyncImage(model = fav.poster, contentDescription = fav.title, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize().padding(2.dp))
                                            } else {
                                                Icon(Icons.Default.LiveTv, contentDescription = null, tint = palette.accent, modifier = Modifier.size(13.dp))
                                            }
                                        }
                                    }
                                    Text(fav.title, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = Color.White, maxLines = 1)
                                }
                            }
                        }
                        itemsIndexed(favoriteIptvChannels, key = { idx, it -> "fi:${it.id}:$idx" }) { _, ch ->
                            TvFocusableSurface(
                                onClick = { launchIptvChannel(ch, favoriteIptvChannels) },
                                shape = RoundedCornerShape(9.dp),
                                containerColor = Color(0xFF1B2030),
                                focusedContainerColor = Color(0xFF283049),
                                borderColor = Color.White.copy(alpha = 0.08f),
                                focusedBorderColor = Color.White,
                                focusedScale = 1.04f,
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                                ) {
                                    if (livePrefs.showLogos) {
                                        Box(
                                            modifier = Modifier
                                                .size(24.dp)
                                                .clip(logoShape)
                                                .then(if (livePrefs.logoStyle == "plain") Modifier else Modifier.background(Color.White.copy(alpha = 0.08f))),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            if (!ch.logoUrl.isNullOrBlank()) {
                                                AsyncImage(model = ch.logoUrl, contentDescription = ch.name, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize().padding(2.dp))
                                            } else {
                                                Icon(Icons.Default.LiveTv, contentDescription = null, tint = palette.accent, modifier = Modifier.size(13.dp))
                                            }
                                        }
                                    }
                                    Text(ch.name, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = Color.White, maxLines = 1)
                                }
                            }
                        }
                    }
                }
            }
        }

        if (mode == "plugins") {
            if (livePlugins.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = VesselI18n.tr("iptv.no_live_plugins"),
                        fontSize = 14.sp,
                        color = Color.White.copy(alpha = 0.65f),
                    )
                }
            } else {
                val filterQ = pluginFilterQuery.trim().lowercase()
                val filteredSections = remember(orderedSections, selectedSectionId, filterQ, livePrefs.pluginFavoritesOnly, favoriteKeySet, selectedPluginId) {
                    orderedSections
                        .filter { selectedSectionId == null || it.id == selectedSectionId }
                        .map { sec ->
                            val items = sec.items.filter { item ->
                                val matchQ = filterQ.isEmpty() || item.title.lowercase().contains(filterQ)
                                val resolvedPid = item.pluginId ?: selectedPluginId.orEmpty()
                                val matchFav = !livePrefs.pluginFavoritesOnly || isPluginFavorite(resolvedPid, item.nativeId)
                                matchQ && matchFav
                            }
                            sec.copy(items = items)
                        }
                        .filter { it.items.isNotEmpty() }
                }
                val siblingPairs = remember(filteredSections) {
                    filteredSections.flatMap { sec -> sec.items.map { sec.title to it } }
                }

                if (livePlugins.size > 1) {
                    LazyRow(modifier = Modifier.tvLazyFocusPassThrough(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(livePlugins, key = { it.manifest.id }) { p ->
                            TvFilterChip(
                                label = p.manifest.name,
                                selected = p.manifest.id == selectedPluginId,
                                onClick = {
                                    val switched = selectedPluginId != p.manifest.id
                                    selectedPluginId = p.manifest.id
                                    if (switched) selectedSectionId = null
                                },
                            )
                        }
                    }
                }

                // Category chips (hidden in split_directory mode)
                if (orderedSections.size > 1 && effectiveMode != "split_directory") {
                    LazyRow(modifier = Modifier.tvLazyFocusPassThrough(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        item(key = "sec:all") {
                            TvFilterChip(
                                label = VesselI18n.tr("common.all"),
                                selected = selectedSectionId == null,
                                onClick = { selectedSectionId = null },
                            )
                        }
                        items(orderedSections, key = { it.id }) { sec ->
                            TvFilterChip(
                                label = "${sec.title} (${sec.items.size})",
                                selected = sec.id == selectedSectionId,
                                onClick = { selectedSectionId = sec.id },
                            )
                        }
                    }
                }

                if (loading) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = palette.accent, modifier = Modifier.size(32.dp))
                    }
                } else if (filteredSections.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(
                            text = VesselI18n.tr("common.empty"),
                            fontSize = 14.sp,
                            color = Color.White.copy(alpha = 0.6f),
                        )
                    }
                } else {
                    @Composable
                    fun PluginChannelsGrid(modifier: Modifier = Modifier) {
                        LazyVerticalGrid(
                            columns = gridCols,
                            modifier = modifier.tvLazyFocusPassThrough(),
                            horizontalArrangement = Arrangement.spacedBy(spacing),
                            verticalArrangement = Arrangement.spacedBy(spacing),
                            contentPadding = PaddingValues(bottom = 28.dp),
                        ) {
                            var runningNum = 0
                            filteredSections.forEachIndexed { secIdx, sec ->
                                if (livePrefs.showSectionHeaders) {
                                    item(key = "hdr:${sec.id}:$secIdx", span = { GridItemSpan(maxLineSpan) }) {
                                        Text(
                                            text = "${sec.title} (${sec.items.size})",
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White.copy(alpha = 0.92f),
                                            modifier = Modifier.padding(top = if (secIdx == 0) 2.dp else 8.dp),
                                        )
                                    }
                                }
                                val startNum = runningNum
                                runningNum += sec.items.size
                                itemsIndexed(sec.items, key = { idx, it -> "${sec.id}:$secIdx:$idx:${it.nativeId}" }) { idx, ch ->
                                    val chNum = startNum + idx + 1
                                    val resolvedPid = ch.pluginId ?: selectedPluginId.orEmpty()
                                    val isFav = isPluginFavorite(resolvedPid, ch.nativeId)
                                    TvLiveChannelCard(
                                        mode = effectiveMode,
                                        channelNum = chNum,
                                        name = ch.title,
                                        category = sec.title,
                                        logoUrl = ch.poster,
                                        isFavorite = isFav,
                                        isLaunching = launchingChannelId == ch.nativeId,
                                        livePrefs = livePrefs,
                                        logoShape = logoShape,
                                        cardPad = cardPad,
                                        titleMaxLines = titleMaxLines,
                                        onToggleFav = { togglePluginFavorite(ch, sec.title) },
                                        onClick = { launchPluginLiveChannel(ch, sec.title, siblingPairs) },
                                    )
                                }
                            }
                        }
                    }

                    if (effectiveMode == "split_directory" && orderedSections.size > 1) {
                        Row(modifier = Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Surface(
                                color = Color(0xFF141824),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.10f)),
                                modifier = Modifier.width(205.dp).fillMaxHeight(),
                            ) {
                                LazyColumn(
                                    modifier = Modifier.tvLazyFocusPassThrough(),
                                    contentPadding = PaddingValues(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    item(key = "sp:all") {
                                        TvSplitCategoryRow(
                                            title = VesselI18n.tr("common.all"),
                                            count = orderedSections.sumOf { it.items.size },
                                            selected = selectedSectionId == null,
                                            onClick = { selectedSectionId = null },
                                        )
                                    }
                                    itemsIndexed(orderedSections, key = { idx, s -> "sp:${s.id}:$idx" }) { _, sec ->
                                        TvSplitCategoryRow(
                                            title = sec.title,
                                            count = sec.items.size,
                                            selected = selectedSectionId == sec.id,
                                            onClick = { selectedSectionId = sec.id },
                                        )
                                    }
                                }
                            }
                            PluginChannelsGrid(modifier = Modifier.weight(1f).fillMaxHeight())
                        }
                    } else {
                        PluginChannelsGrid(modifier = Modifier.fillMaxSize())
                    }
                }
            }
        } else {
            // IPTV Playlists Tab (Full Mobile Parity!)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LazyRow(
                    modifier = Modifier.weight(1f).tvLazyFocusPassThrough(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    item(key = "iptv:add") {
                        TvPrimaryButton(
                            label = VesselI18n.tr("tv.live_add_profile"),
                            icon = Icons.Default.Add,
                            onClick = { showAddProfileDialog = true },
                        )
                    }
                    item(key = "iptv:qr") {
                        TvSecondaryButton(
                            label = VesselI18n.tr("tv.live_add_qr"),
                            icon = Icons.Default.QrCode2,
                            onClick = onOpenOnboarding,
                        )
                    }
                    items(iptvProfiles, key = { it.id }) { prof ->
                        TvFilterChip(
                            label = prof.name,
                            selected = prof.id == activeProfileId,
                            onClick = {
                                activeProfileId = prof.id
                                activeGroup = null
                            },
                        )
                    }
                }
                activeProfileId?.let { pid ->
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        TvSecondaryButton(
                            label = if (syncingProfileId == pid) VesselI18n.tr("tv.live_syncing") else VesselI18n.tr("tv.live_sync"),
                            icon = Icons.Default.Refresh,
                            onClick = {
                                if (syncingProfileId != null) return@TvSecondaryButton
                                syncingProfileId = pid
                                scope.launch {
                                    runCatching {
                                        val count = repo.syncIptvProfile(pid)
                                        runCatching { repo.syncIptvEpg(pid) }
                                        reloadIptv()
                                        repo.notify(VesselI18n.trf("tv.live_synced_count", "count" to count))
                                    }.onFailure { repo.notifyError(it, VesselI18n.tr("tv.live_sync_failed")) }
                                    syncingProfileId = null
                                }
                            },
                        )
                        val confirming = confirmDeleteProfileId == pid
                        TvSecondaryButton(
                            label = if (confirming) VesselI18n.tr("tv.live_confirm_delete") else VesselI18n.tr("common.delete"),
                            icon = Icons.Default.Delete,
                            onClick = {
                                if (!confirming) {
                                    confirmDeleteProfileId = pid
                                } else {
                                    confirmDeleteProfileId = null
                                    scope.launch {
                                        repo.deleteIptvProfile(pid)
                                        activeProfileId = null
                                        reloadIptv()
                                        repo.notify(VesselI18n.tr("tv.live_profile_deleted"))
                                    }
                                }
                            },
                        )
                    }
                }
            }

            if (iptvProfiles.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(VesselI18n.tr("tv.live_no_profiles"), fontSize = 15.sp, color = Color.White.copy(alpha = 0.72f))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            TvPrimaryButton(label = VesselI18n.tr("tv.live_add_m3u"), icon = Icons.Default.Add, onClick = { showAddProfileDialog = true })
                            TvSecondaryButton(label = VesselI18n.tr("tv.live_add_phone_qr"), icon = Icons.Default.QrCode2, onClick = onOpenOnboarding)
                        }
                    }
                }
            } else {
                // EPG Now/Next Bar
                selectedEpgChannel?.let { ch ->
                    epgNowNext?.takeIf { it.now != null || it.next != null }?.let { guide ->
                        Surface(
                            color = Color(0xFF141824),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.28f)),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(ch.name, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White)
                                guide.now?.let {
                                    Text(VesselI18n.trf("tv.live_now", "title" to it.title), fontSize = 11.sp, color = palette.accent, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                guide.next?.let {
                                    Text(VesselI18n.trf("tv.live_next", "title" to it.title), fontSize = 11.sp, color = Color.White.copy(alpha = 0.62f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }

                if (iptvGroups.isNotEmpty() && effectiveMode != "split_directory") {
                    LazyRow(modifier = Modifier.tvLazyFocusPassThrough(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        item(key = "grp:all") {
                            TvFilterChip(
                                label = VesselI18n.tr("common.all"),
                                selected = activeGroup == null,
                                onClick = { activeGroup = null },
                            )
                        }
                        items(iptvGroups) { grp ->
                            TvFilterChip(
                                label = grp,
                                selected = activeGroup == grp,
                                onClick = { activeGroup = grp },
                            )
                        }
                    }
                }

                if (iptvChannels.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(VesselI18n.tr("common.empty"), color = Color.White.copy(alpha = 0.62f))
                    }
                } else {
                    @Composable
                    fun IptvChannelsGrid(modifier: Modifier = Modifier) {
                        LazyVerticalGrid(
                            columns = gridCols,
                            modifier = modifier.tvLazyFocusPassThrough(),
                            horizontalArrangement = Arrangement.spacedBy(spacing),
                            verticalArrangement = Arrangement.spacedBy(spacing),
                            contentPadding = PaddingValues(bottom = 28.dp),
                        ) {
                            itemsIndexed(iptvChannels, key = { idx, c -> "${c.id}:$idx" }) { idx, ch ->
                                TvLiveChannelCard(
                                    mode = effectiveMode,
                                    channelNum = idx + 1,
                                    name = ch.name,
                                    category = ch.groupTitle ?: "IPTV",
                                    logoUrl = ch.logoUrl,
                                    isFavorite = ch.isFavorite,
                                    isLaunching = false,
                                    livePrefs = livePrefs,
                                    logoShape = logoShape,
                                    cardPad = cardPad,
                                    titleMaxLines = titleMaxLines,
                                    onToggleFav = {
                                        scope.launch {
                                            repo.setIptvFavorite(ch.id, !ch.isFavorite)
                                            reloadIptv()
                                        }
                                    },
                                    onClick = { launchIptvChannel(ch, iptvChannels) },
                                )
                            }
                        }
                    }

                    if (effectiveMode == "split_directory" && iptvGroups.isNotEmpty()) {
                        Row(modifier = Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Surface(
                                color = Color(0xFF141824),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.10f)),
                                modifier = Modifier.width(205.dp).fillMaxHeight(),
                            ) {
                                LazyColumn(
                                    modifier = Modifier.tvLazyFocusPassThrough(),
                                    contentPadding = PaddingValues(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    item(key = "isp:all") {
                                        TvSplitCategoryRow(
                                            title = VesselI18n.tr("common.all"),
                                            count = null,
                                            selected = activeGroup == null,
                                            onClick = { activeGroup = null },
                                        )
                                    }
                                    itemsIndexed(iptvGroups, key = { idx, g -> "isp:$g:$idx" }) { _, g ->
                                        TvSplitCategoryRow(
                                            title = g,
                                            count = null,
                                            selected = activeGroup == g,
                                            onClick = { activeGroup = g },
                                        )
                                    }
                                }
                            }
                            IptvChannelsGrid(modifier = Modifier.weight(1f).fillMaxHeight())
                        }
                    } else {
                        IptvChannelsGrid(modifier = Modifier.fillMaxSize())
                    }
                }
            }
        }
    }

    // View Customization Dialog (100% Mobile Parity!)
    if (showViewDialog) {
        TvLiveTvCustomizeDialog(
            livePrefs = livePrefs,
            onSave = ::saveLivePrefs,
            onDismiss = { showViewDialog = false },
        )
    }

    // Reorder Dialog (Plugins + Sections)
    if (showReorderDialog) {
        TvLiveTvReorderDialog(
            livePrefs = livePrefs,
            livePlugins = livePlugins,
            orderedSections = orderedSections,
            activePluginId = selectedPluginId,
            onSave = ::saveLivePrefs,
            onDismiss = { showReorderDialog = false },
        )
    }

    // Add IPTV Profile Dialog (M3U+ / Xtream)
    if (showAddProfileDialog) {
        TvAddIptvProfileDialog(
            onDismiss = { showAddProfileDialog = false },
            onSave = { payload ->
                showAddProfileDialog = false
                scope.launch {
                    runCatching {
                        val created = repo.upsertIptvProfile(payload)
                        activeProfileId = created.id
                        val count = repo.syncIptvProfile(created.id)
                        runCatching { repo.syncIptvEpg(created.id) }
                        reloadIptv()
                        repo.notify(VesselI18n.trf("tv.live_profile_added", "name" to created.name, "count" to count))
                    }.onFailure { repo.notifyError(it, VesselI18n.tr("tv.live_profile_add_failed")) }
                }
            },
        )
    }

    // TV-safe Channel Search Modal
    if (showSearchDialog) {
        TvLiveChannelSearchDialog(
            initialQuery = if (mode == "plugins") pluginFilterQuery else iptvQuery,
            onApply = { q ->
                if (mode == "plugins") pluginFilterQuery = q else iptvQuery = q
                showSearchDialog = false
            },
            onDismiss = { showSearchDialog = false },
        )
    }
}

@Composable
private fun TvSplitCategoryRow(
    title: String,
    count: Int?,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val palette = LocalVesselPalette.current
    TvFocusableSurface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(9.dp),
        containerColor = if (selected) palette.accent.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.04f),
        focusedContainerColor = Color(0xFF283049),
        borderColor = if (selected) palette.accent.copy(alpha = 0.55f) else Color.Transparent,
        focusedBorderColor = Color.White,
        focusedScale = 1.02f,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 9.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = title,
                fontSize = 12.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) palette.accent else Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (count != null) {
                Text(text = "$count", fontSize = 10.sp, color = Color.White.copy(alpha = 0.55f))
            }
        }
    }
}

@Composable
private fun TvLiveChannelCard(
    mode: String,
    channelNum: Int,
    name: String,
    category: String,
    logoUrl: String?,
    isFavorite: Boolean,
    isLaunching: Boolean,
    livePrefs: LiveTvPreferences,
    logoShape: Shape,
    cardPad: androidx.compose.ui.unit.Dp,
    titleMaxLines: Int,
    onToggleFav: () -> Unit,
    onClick: () -> Unit,
) {
    val palette = LocalVesselPalette.current
    val logoBoxMod = Modifier
        .clip(logoShape)
        .then(if (livePrefs.logoStyle == "plain") Modifier else Modifier.background(Color.White.copy(alpha = 0.08f)))

    when (mode) {
        "compact_list", "guide_rows" -> {
            val isGuide = mode == "guide_rows"
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                TvFocusableSurface(
                    onClick = onClick,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(10.dp),
                    containerColor = Color(0xFF141824),
                    focusedContainerColor = Color(0xFF21293E),
                    borderColor = Color.White.copy(alpha = 0.08f),
                    focusedBorderColor = Color.White,
                    focusedScale = 1.015f,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(if (isGuide) cardPad + 2.dp else cardPad),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        if (livePrefs.showChannelNumbers) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(palette.accent.copy(alpha = 0.16f))
                                    .padding(horizontal = 7.dp, vertical = 3.dp),
                            ) {
                                Text(
                                    text = channelNum.toString().padStart(2, '0'),
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = palette.accent,
                                )
                            }
                        }
                        if (livePrefs.showLogos) {
                            Box(
                                modifier = Modifier.size(if (isGuide) 46.dp else 38.dp).then(logoBoxMod),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (!logoUrl.isNullOrBlank()) {
                                    AsyncImage(model = logoUrl, contentDescription = name, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize().padding(4.dp))
                                } else {
                                    Icon(Icons.Default.LiveTv, contentDescription = null, tint = palette.accent, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = name,
                                fontSize = if (isGuide) 14.sp else 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White,
                                maxLines = titleMaxLines,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (livePrefs.showCategories) {
                                Text(category, fontSize = 10.sp, color = Color.White.copy(alpha = 0.58f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                        if (isLaunching) {
                            CircularProgressIndicator(color = palette.accent, strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                        } else if (livePrefs.showActionButtons) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null, tint = palette.accent, modifier = Modifier.size(18.dp))
                        }
                    }
                }
                if (livePrefs.showActionButtons) {
                    TvSecondaryButton(
                        label = "",
                        icon = if (isFavorite) Icons.Default.Star else Icons.Default.StarBorder,
                        onClick = onToggleFav,
                    )
                }
            }
        }

        "logo_wall" -> {
            TvFocusableSurface(
                onClick = onClick,
                modifier = Modifier.fillMaxWidth().then(tvLiveAspectModifier(livePrefs.cardAspect)),
                shape = RoundedCornerShape(12.dp),
                containerColor = Color(0xFF141824),
                focusedContainerColor = Color(0xFF21293E),
                borderColor = Color.White.copy(alpha = 0.09f),
                focusedBorderColor = Color.White,
                focusedScale = 1.06f,
            ) {
                Box(modifier = Modifier.fillMaxWidth().padding(cardPad)) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Box(
                            modifier = Modifier.fillMaxWidth().height(64.dp).then(logoBoxMod),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (!logoUrl.isNullOrBlank()) {
                                AsyncImage(model = logoUrl, contentDescription = name, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize().padding(6.dp))
                            } else {
                                Icon(Icons.Default.LiveTv, contentDescription = null, tint = palette.accent, modifier = Modifier.size(24.dp))
                            }
                            if (isLaunching) {
                                CircularProgressIndicator(color = palette.accent, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
                            }
                        }
                        Text(
                            text = if (livePrefs.showChannelNumbers) "$channelNum · $name" else name,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White,
                            textAlign = TextAlign.Center,
                            maxLines = titleMaxLines,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (isFavorite) {
                        Icon(Icons.Default.Star, contentDescription = null, tint = Color(0xFFFACC15), modifier = Modifier.align(Alignment.TopEnd).size(13.dp))
                    }
                }
            }
        }

        else -> {
            // "grid" or "showcase_tiles"
            val isShowcase = mode == "showcase_tiles"
            TvFocusableSurface(
                onClick = onClick,
                modifier = Modifier.fillMaxWidth().then(tvLiveAspectModifier(livePrefs.cardAspect)),
                shape = RoundedCornerShape(12.dp),
                containerColor = Color(0xFF141824),
                focusedContainerColor = Color(0xFF21293E),
                borderColor = Color.White.copy(alpha = 0.09f),
                focusedBorderColor = Color.White,
                focusedScale = 1.045f,
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(cardPad),
                    verticalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    if (livePrefs.showLogos) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(if (isShowcase) 82.dp else if (livePrefs.density == "compact") 50.dp else 64.dp)
                                .then(logoBoxMod),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (!logoUrl.isNullOrBlank()) {
                                AsyncImage(model = logoUrl, contentDescription = name, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize().padding(6.dp))
                            } else {
                                Icon(Icons.Default.LiveTv, contentDescription = null, tint = palette.accent, modifier = Modifier.size(22.dp))
                            }
                            if (livePrefs.showChannelNumbers) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopStart)
                                        .padding(4.dp)
                                        .clip(RoundedCornerShape(5.dp))
                                        .background(Color.Black.copy(alpha = 0.72f))
                                        .padding(horizontal = 5.dp, vertical = 1.dp),
                                ) {
                                    Text("$channelNum", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = palette.accent)
                                }
                            }
                            if (isShowcase) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(4.dp)
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(Color(0xFFEF4444).copy(alpha = 0.85f))
                                        .padding(horizontal = 6.dp, vertical = 1.dp),
                                ) {
                                    Text(VesselI18n.tr("tv.live_badge"), fontSize = 8.sp, fontWeight = FontWeight.Bold, color = Color.White)
                                }
                            }
                            if (isLaunching) {
                                Box(
                                    modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.55f)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    CircularProgressIndicator(color = palette.accent, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
                                }
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                            Text(
                                text = if (!livePrefs.showLogos && livePrefs.showChannelNumbers) "$channelNum. $name" else name,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White,
                                maxLines = titleMaxLines,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (livePrefs.showCategories) {
                                Text(category, fontSize = 10.sp, color = Color.White.copy(alpha = 0.56f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                        if (isFavorite) {
                            Icon(Icons.Default.Star, contentDescription = null, tint = Color(0xFFFACC15), modifier = Modifier.size(13.dp))
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TvLiveTvCustomizeDialog(
    livePrefs: LiveTvPreferences,
    onSave: (LiveTvPreferences) -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = LocalVesselPalette.current
    val firstFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        delay(60)
        runCatching { firstFocus.requestFocus() }
    }

    TvModalDialog(onDismissRequest = onDismiss, maxWidth = 680.dp) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(VesselI18n.tr("tv.live_customize_title"), fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Color.White)
            TvSecondaryButton(
                label = VesselI18n.tr("common.close"),
                icon = Icons.Default.Close,
                modifier = Modifier.focusRequester(firstFocus),
                onClick = onDismiss,
            )
        }

        LazyColumn(
            modifier = Modifier.fillMaxWidth().heightIn(max = 380.dp).tvLazyFocusPassThrough(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(VesselI18n.tr("tv.live_layout_label"), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = palette.accent)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(
                            "grid" to VesselI18n.tr("iptv.layout_grid"),
                            "compact_list" to VesselI18n.tr("iptv.layout_compact_list"),
                            "showcase_tiles" to VesselI18n.tr("iptv.layout_showcase_tiles"),
                            "guide_rows" to VesselI18n.tr("iptv.layout_guide_rows"),
                            "logo_wall" to VesselI18n.tr("iptv.layout_logo_wall"),
                            "split_directory" to VesselI18n.tr("iptv.layout_split_directory"),
                        ).forEach { (k, lbl) ->
                            TvFilterChip(label = lbl, selected = livePrefs.viewMode == k, onClick = { onSave(livePrefs.copy(viewMode = k)) })
                        }
                    }
                }
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(VesselI18n.tr("tv.live_density_label"), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = palette.accent)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("compact" to VesselI18n.tr("tv.live_density_compact"), "comfortable" to VesselI18n.tr("tv.live_density_comfortable"), "spacious" to VesselI18n.tr("tv.live_density_spacious")).forEach { (k, lbl) ->
                            TvFilterChip(label = lbl, selected = livePrefs.density == k, onClick = { onSave(livePrefs.copy(density = k)) })
                        }
                    }
                }
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(VesselI18n.tr("tv.live_columns_label"), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = palette.accent)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        TvFilterChip(label = VesselI18n.tr("tv.live_columns_auto"), selected = livePrefs.columns == null, onClick = { onSave(livePrefs.copy(columns = null)) })
                        listOf(2, 3, 4, 5).forEach { c ->
                            TvFilterChip(label = VesselI18n.trf("tv.live_columns_n", "n" to c), selected = livePrefs.columns == c, onClick = { onSave(livePrefs.copy(columns = c)) })
                        }
                    }
                }
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(VesselI18n.tr("tv.live_logo_style"), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = palette.accent)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("rounded" to VesselI18n.tr("tv.live_logo_rounded"), "circle" to VesselI18n.tr("tv.live_logo_circle"), "square" to VesselI18n.tr("tv.live_logo_square"), "plain" to VesselI18n.tr("tv.live_logo_plain")).forEach { (k, lbl) ->
                            TvFilterChip(label = lbl, selected = livePrefs.logoStyle == k, onClick = { onSave(livePrefs.copy(logoStyle = k)) })
                        }
                    }
                }
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(VesselI18n.tr("tv.live_aspect_label"), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = palette.accent)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("auto" to VesselI18n.tr("tv.live_columns_auto"), "square" to VesselI18n.tr("tv.live_aspect_square"), "wide_16x9" to VesselI18n.tr("tv.live_aspect_wide"), "classic_4x3" to VesselI18n.tr("tv.live_aspect_classic")).forEach { (k, lbl) ->
                            TvFilterChip(label = lbl, selected = livePrefs.cardAspect == k, onClick = { onSave(livePrefs.copy(cardAspect = k)) })
                        }
                    }
                }
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(VesselI18n.tr("tv.live_title_lines"), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = palette.accent)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(1 to VesselI18n.trf("tv.live_lines_n", "n" to 1), 2 to VesselI18n.trf("tv.live_lines_n", "n" to 2)).forEach { (n, lbl) ->
                            TvFilterChip(label = lbl, selected = livePrefs.titleLines == n, onClick = { onSave(livePrefs.copy(titleLines = n)) })
                        }
                    }
                }
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(VesselI18n.tr("tv.live_visibility"), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = palette.accent)
                    TvModalToggleRow(VesselI18n.tr("iptv.show_logos"), checked = livePrefs.showLogos) { onSave(livePrefs.copy(showLogos = !livePrefs.showLogos)) }
                    TvModalToggleRow(VesselI18n.tr("iptv.show_categories"), checked = livePrefs.showCategories) { onSave(livePrefs.copy(showCategories = !livePrefs.showCategories)) }
                    TvModalToggleRow(VesselI18n.tr("iptv.show_channel_numbers"), checked = livePrefs.showChannelNumbers) { onSave(livePrefs.copy(showChannelNumbers = !livePrefs.showChannelNumbers)) }
                    TvModalToggleRow(VesselI18n.tr("iptv.show_favorites_bar"), checked = livePrefs.showFavoritesBar) { onSave(livePrefs.copy(showFavoritesBar = !livePrefs.showFavoritesBar)) }
                    TvModalToggleRow(VesselI18n.tr("iptv.show_section_headers"), checked = livePrefs.showSectionHeaders) { onSave(livePrefs.copy(showSectionHeaders = !livePrefs.showSectionHeaders)) }
                    TvModalToggleRow(VesselI18n.tr("iptv.show_action_buttons"), checked = livePrefs.showActionButtons) { onSave(livePrefs.copy(showActionButtons = !livePrefs.showActionButtons)) }
                }
            }
        }
    }
}

@Composable
private fun TvLiveTvReorderDialog(
    livePrefs: LiveTvPreferences,
    livePlugins: List<PluginListEntry>,
    orderedSections: List<HomeSection>,
    activePluginId: String?,
    onSave: (LiveTvPreferences) -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = LocalVesselPalette.current
    var pluginDraft by remember(livePlugins) { mutableStateOf(livePlugins.map { it.manifest.id }) }
    var sectionDraft by remember(orderedSections) { mutableStateOf(orderedSections.map { it.id }) }
    val pluginMap = remember(livePlugins) { livePlugins.associateBy { it.manifest.id } }
    val sectionMap = remember(orderedSections) { orderedSections.associateBy { it.id } }
    val firstFocus = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        delay(60)
        runCatching { firstFocus.requestFocus() }
    }

    TvModalDialog(onDismissRequest = onDismiss, maxWidth = 580.dp) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(VesselI18n.tr("tv.live_reorder_title"), fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Color.White)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TvSecondaryButton(
                    label = VesselI18n.tr("common.reset"),
                    icon = Icons.Default.RestartAlt,
                    onClick = {
                        val map = livePrefs.sectionOrderByPlugin.toMutableMap()
                        if (activePluginId != null) map.remove(activePluginId)
                        onSave(livePrefs.copy(pluginOrder = emptyList(), sectionOrderByPlugin = map))
                        onDismiss()
                    },
                )
                TvPrimaryButton(label = VesselI18n.tr("common.close"), modifier = Modifier.focusRequester(firstFocus), onClick = onDismiss)
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxWidth().heightIn(max = 350.dp).tvLazyFocusPassThrough(),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (pluginDraft.size > 1) {
                item { Text(VesselI18n.tr("tv.live_plugins_header"), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = palette.accent) }
                itemsIndexed(pluginDraft, key = { _, id -> "p:$id" }) { idx, pid ->
                    TvReorderRow(
                        title = pluginMap[pid]?.manifest?.name ?: pid,
                        canUp = idx > 0,
                        canDown = idx < pluginDraft.lastIndex,
                        onUp = {
                            val next = pluginDraft.toMutableList().apply { add(idx - 1, removeAt(idx)) }
                            pluginDraft = next
                            onSave(livePrefs.copy(pluginOrder = next))
                        },
                        onDown = {
                            val next = pluginDraft.toMutableList().apply { add(idx + 1, removeAt(idx)) }
                            pluginDraft = next
                            onSave(livePrefs.copy(pluginOrder = next))
                        },
                    )
                }
            }
            if (sectionDraft.size > 1 && activePluginId != null) {
                if (pluginDraft.size > 1) item { HorizontalDivider(color = Color.White.copy(alpha = 0.12f)) }
                item { Text(VesselI18n.tr("tv.live_categories_header"), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = palette.accent) }
                itemsIndexed(sectionDraft, key = { _, id -> "s:$id" }) { idx, sid ->
                    TvReorderRow(
                        title = sectionMap[sid]?.title ?: sid,
                        canUp = idx > 0,
                        canDown = idx < sectionDraft.lastIndex,
                        onUp = {
                            val next = sectionDraft.toMutableList().apply { add(idx - 1, removeAt(idx)) }
                            sectionDraft = next
                            val map = livePrefs.sectionOrderByPlugin.toMutableMap().apply { put(activePluginId, next) }
                            onSave(livePrefs.copy(sectionOrderByPlugin = map))
                        },
                        onDown = {
                            val next = sectionDraft.toMutableList().apply { add(idx + 1, removeAt(idx)) }
                            sectionDraft = next
                            val map = livePrefs.sectionOrderByPlugin.toMutableMap().apply { put(activePluginId, next) }
                            onSave(livePrefs.copy(sectionOrderByPlugin = map))
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun TvReorderRow(
    title: String,
    canUp: Boolean,
    canDown: Boolean,
    onUp: () -> Unit,
    onDown: () -> Unit,
) {
    Surface(
        color = Color.White.copy(alpha = 0.06f),
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(title, fontSize = 13.sp, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            if (canUp) TvSecondaryButton(label = "", icon = Icons.Default.ArrowUpward, onClick = onUp)
            if (canDown) TvSecondaryButton(label = "", icon = Icons.Default.ArrowDownward, onClick = onDown)
        }
    }
}

@Composable
private fun TvAddIptvProfileDialog(
    onDismiss: () -> Unit,
    onSave: (UpsertIptvProfilePayload) -> Unit,
) {
    val palette = LocalVesselPalette.current
    var isXtream by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }
    var serverUrl by remember { mutableStateOf("") }
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var epgUrl by remember { mutableStateOf("") }
    val firstFocus = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        delay(60)
        runCatching { firstFocus.requestFocus() }
    }

    TvModalDialog(onDismissRequest = onDismiss, maxWidth = 540.dp) {
        Text(VesselI18n.tr("tv.live_add_profile_title"), fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Color.White)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TvFilterChip(label = "M3U+", selected = !isXtream, modifier = Modifier.focusRequester(firstFocus), onClick = { isXtream = false })
            TvFilterChip(label = "Xtream Codes", selected = isXtream, onClick = { isXtream = true })
        }
        val tfColors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = Color.White,
            unfocusedTextColor = Color.White,
            focusedBorderColor = palette.accent,
            unfocusedBorderColor = Color.White.copy(alpha = 0.22f),
        )
        OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text(VesselI18n.tr("tv.live_profile_name")) }, singleLine = true, colors = tfColors, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = serverUrl, onValueChange = { serverUrl = it }, label = { Text(if (isXtream) VesselI18n.tr("tv.live_server_url") else VesselI18n.tr("tv.live_m3u_url")) }, singleLine = true, colors = tfColors, modifier = Modifier.fillMaxWidth())
        if (isXtream) {
            OutlinedTextField(value = username, onValueChange = { username = it }, label = { Text(VesselI18n.tr("tv.live_username")) }, singleLine = true, colors = tfColors, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = password, onValueChange = { password = it }, label = { Text(VesselI18n.tr("tv.live_password")) }, singleLine = true, colors = tfColors, modifier = Modifier.fillMaxWidth())
        }
        OutlinedTextField(value = epgUrl, onValueChange = { epgUrl = it }, label = { Text(VesselI18n.tr("tv.live_epg_optional")) }, singleLine = true, colors = tfColors, modifier = Modifier.fillMaxWidth())
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            TvPrimaryButton(
                label = VesselI18n.tr("tv.live_save_sync"),
                onClick = {
                    if (name.isBlank() || serverUrl.isBlank()) return@TvPrimaryButton
                    onSave(
                        UpsertIptvProfilePayload(
                            id = "iptv-${System.currentTimeMillis()}",
                            name = name.trim(),
                            kind = if (isXtream) "xtream" else "m3u",
                            serverUrl = serverUrl.trim(),
                            username = username.ifBlank { null },
                            password = password.ifBlank { null },
                            epgUrl = epgUrl.ifBlank { null },
                        ),
                    )
                },
            )
            TvSecondaryButton(label = VesselI18n.tr("common.cancel"), onClick = onDismiss)
        }
    }
}

@Composable
private fun TvLiveChannelSearchDialog(
    initialQuery: String,
    onApply: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = LocalVesselPalette.current
    var text by remember(initialQuery) { mutableStateOf(initialQuery) }
    val firstFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        delay(60)
        runCatching { firstFocus.requestFocus() }
    }
    TvModalDialog(onDismissRequest = onDismiss, maxWidth = 480.dp) {
        Text(VesselI18n.tr("tv.live_search_title"), fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color.White)
        OutlinedTextField(
            value = text,
            onValueChange = { text = it },
            singleLine = true,
            placeholder = { Text(VesselI18n.tr("tv.live_search_hint"), color = Color.White.copy(alpha = 0.45f)) },
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = Color.White,
                unfocusedTextColor = Color.White,
                focusedBorderColor = palette.accent,
                unfocusedBorderColor = Color.White.copy(alpha = 0.22f),
            ),
            modifier = Modifier.fillMaxWidth().focusRequester(firstFocus),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            TvPrimaryButton(label = VesselI18n.tr("nav.search"), icon = Icons.Default.Search, onClick = { onApply(text.trim()) })
            TvSecondaryButton(label = VesselI18n.tr("common.clear"), onClick = { onApply("") })
            TvSecondaryButton(label = VesselI18n.tr("common.close"), onClick = onDismiss)
        }
    }
}
