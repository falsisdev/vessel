package dev.falsis.vessel.tv.ui

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import dev.falsis.vessel.data.CrossSourceMatch
import dev.falsis.vessel.data.EnqueueDownloadPayload
import dev.falsis.vessel.data.Episode
import dev.falsis.vessel.data.LinkedMediaSource
import dev.falsis.vessel.data.LiveChannelStreamPref
import dev.falsis.vessel.data.MediaDetail
import dev.falsis.vessel.data.MetadataSearchHit
import dev.falsis.vessel.data.PluginListEntry
import dev.falsis.vessel.data.StreamCandidate
import dev.falsis.vessel.data.StreamResult
import dev.falsis.vessel.data.VesselRepository
import dev.falsis.vessel.ui.i18n.VesselI18n
import dev.falsis.vessel.ui.theme.LocalVesselPalette
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale

private const val TV_STREAM_FILTER_ALL = "__all__"
private const val TV_STREAM_FILTER_TORRENTS = "__torrents__"
private const val TV_STREAM_FILTER_OTHER = "__other__"

private fun tvIsTorrent(c: StreamCandidate): Boolean =
    c.kind.equals("torrent", ignoreCase = true) ||
        c.torrent != null ||
        c.url.trim().startsWith("magnet:", ignoreCase = true)

private fun tvFormatBytes(bytes: Long): String {
    if (bytes <= 0L) return ""
    val gb = bytes / (1024.0 * 1024.0 * 1024.0)
    return if (gb >= 1.0) "%.2f GB".format(Locale.US, gb)
    else "%.0f MB".format(Locale.US, bytes / (1024.0 * 1024.0))
}

/**
 * Full-screen TV-native Stream / Source Picker Page (Nuvio-style, D-Pad perfected).
 * Progressively discovers streams from the primary plugin AND all linked/included sources,
 * highlights the remembered last-used source, filters by repository/torrent badges, and lets
 * the user select a stream to play or download.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TvStreamPickerOverlay(
    repo: VesselRepository,
    plugins: List<PluginListEntry>,
    pluginId: String,
    detail: MediaDetail,
    episode: Episode,
    rememberedPref: LiveChannelStreamPref?,
    onSelectStream: (streamResult: StreamResult, selectedIdx: Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = LocalVesselPalette.current
    val scope = rememberCoroutineScope()

    var result by remember(episode.streamId) { mutableStateOf(StreamResult()) }
    var loading by remember(episode.streamId) { mutableStateOf(true) }
    var completedCount by remember(episode.streamId) { mutableIntStateOf(0) }
    var totalCount by remember(episode.streamId) { mutableIntStateOf(0) }
    var activeReqId by remember(episode.streamId) { mutableStateOf<String?>(null) }
    var selectedFilter by remember(episode.streamId) { mutableStateOf(TV_STREAM_FILTER_ALL) }
    var errorMsg by remember(episode.streamId) { mutableStateOf<String?>(null) }

    val backFocus = remember { FocusRequester() }
    val firstStreamFocus = remember { FocusRequester() }
    val firstFilterFocus = remember { FocusRequester() }
    var didAutoFocusStream by remember(episode.streamId) { mutableStateOf(false) }

    BackHandler(onBack = onDismiss)

    fun startSearch() {
        result = StreamResult()
        loading = true
        completedCount = 0
        totalCount = 0
        errorMsg = null
        didAutoFocusStream = false
        scope.launch {
            runCatching {
                repo.startStreamsWithLinked(
                    pluginId = pluginId,
                    nativeId = detail.nativeId,
                    episodeId = episode.streamId,
                    season = episode.season,
                    episode = episode.episode,
                    absoluteEpisode = episode.absoluteEpisode,
                    isMovie = detail.type == "movie",
                    externalIds = detail.externalIds,
                )
            }.onSuccess { reqId ->
                activeReqId = reqId
            }.onFailure { err ->
                loading = false
                errorMsg = err.message ?: VesselI18n.tr("tv.stream_search_error")
            }
        }
    }

    LaunchedEffect(episode.streamId) {
        delay(50)
        runCatching { backFocus.requestFocus() }
        startSearch()
    }

    LaunchedEffect(activeReqId) {
        val reqId = activeReqId ?: return@LaunchedEffect
        repo.streamEvents.collect { ev ->
            if (ev.requestId != reqId) return@collect
            if (ev.done) {
                completedCount = ev.totalCount
                totalCount = ev.totalCount
                loading = false
                if (result.streams.any(::tvIsTorrent)) {
                    scope.launch {
                        runCatching { repo.probeTorrentCache(result.streams) }
                            .onSuccess { probed ->
                                if (activeReqId == reqId) {
                                    result = result.copy(streams = probed)
                                }
                            }
                    }
                }
            } else {
                completedCount = ev.completedCount
                totalCount = ev.totalCount
                if (ev.streams.isNotEmpty() || ev.subtitles.isNotEmpty() || ev.skipSegments.isNotEmpty()) {
                    val existing = result.streams.mapTo(HashSet(result.streams.size)) { "${it.pluginId}:${it.url}:${it.label}" }
                    val added = ev.streams.filter { existing.add("${it.pluginId}:${it.url}:${it.label}") }
                    result = StreamResult(
                        streams = result.streams + added,
                        subtitles = result.subtitles + ev.subtitles,
                        skipSegments = result.skipSegments + ev.skipSegments,
                    )
                    if (!didAutoFocusStream && result.streams.isNotEmpty()) {
                        didAutoFocusStream = true
                        delay(80)
                        runCatching { firstStreamFocus.requestFocus() }
                    }
                }
            }
        }
    }

    val pluginRepoMap = remember(plugins) {
        plugins.mapNotNull { p -> p.repoId?.trim()?.takeIf { it.isNotEmpty() }?.let { p.manifest.id to it } }.toMap()
    }
    fun classify(c: StreamCandidate): String {
        if (tvIsTorrent(c)) return TV_STREAM_FILTER_TORRENTS
        val pid = (c.pluginId ?: pluginId).trim()
        val rid = pluginRepoMap[pid]
        return if (!rid.isNullOrEmpty()) "repo:$rid" else TV_STREAM_FILTER_OTHER
    }

    val badges = remember(result.streams, pluginRepoMap) {
        val counts = LinkedHashMap<String, Int>()
        var torrents = 0
        var others = 0
        result.streams.forEach { s ->
            when (val k = classify(s)) {
                TV_STREAM_FILTER_TORRENTS -> torrents++
                TV_STREAM_FILTER_OTHER -> others++
                else -> counts[k] = (counts[k] ?: 0) + 1
            }
        }
        buildList {
            if (result.streams.isNotEmpty()) add(Triple(TV_STREAM_FILTER_ALL, VesselI18n.tr("common.all"), result.streams.size))
            counts.forEach { (k, cnt) -> add(Triple(k, k.removePrefix("repo:"), cnt)) }
            if (others > 0) add(Triple(TV_STREAM_FILTER_OTHER, VesselI18n.tr("common.other"), others))
            if (torrents > 0) add(Triple(TV_STREAM_FILTER_TORRENTS, "Torrent", torrents))
        }
    }

    val indexedStreams = remember(result.streams, selectedFilter, pluginRepoMap) {
        result.streams.mapIndexedNotNull { idx, cand ->
            if (selectedFilter == TV_STREAM_FILTER_ALL || classify(cand) == selectedFilter) idx to cand else null
        }
    }

    val headerImage = episode.thumbnail ?: detail.backdrop ?: detail.poster
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0A0C12)),
    ) {
        if (!headerImage.isNullOrBlank()) {
            AsyncImage(
                model = headerImage,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                alpha = 0.22f,
                modifier = Modifier.fillMaxWidth().height(230.dp).align(Alignment.TopCenter),
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(230.dp)
                    .align(Alignment.TopCenter)
                    .background(
                        Brush.verticalGradient(listOf(Color(0x880A0C12), Color(0xFF0A0C12))),
                    ),
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 32.dp, vertical = 22.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .onPreviewKeyEvent { ev ->
                        if (ev.type == KeyEventType.KeyDown && ev.key == Key.DirectionDown) {
                            when {
                                badges.size > 1 -> {
                                    runCatching { firstFilterFocus.requestFocus() }
                                    true
                                }
                                indexedStreams.isNotEmpty() -> {
                                    runCatching { firstStreamFocus.requestFocus() }
                                    true
                                }
                                else -> false
                            }
                        } else false
                    },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                TvSecondaryButton(
                    label = VesselI18n.tr("common.back"),
                    icon = Icons.AutoMirrored.Filled.ArrowBack,
                    modifier = Modifier.focusRequester(backFocus),
                    onClick = onDismiss,
                )
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = detail.title,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val epSub = if (detail.type == "movie") {
                        VesselI18n.tr("tv.select_stream_source")
                    } else {
                        val code = "S%02dE%02d".format(episode.season, episode.episode)
                        val name = episode.title?.takeIf { it.isNotBlank() }
                        if (name != null) "$code · $name — ${VesselI18n.tr("tv.select_stream_source")}" else "$code — ${VesselI18n.tr("tv.select_stream_source")}"
                    }
                    Text(epSub, fontSize = 12.sp, color = Color.White.copy(alpha = 0.72f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                TvSecondaryButton(
                    label = if (loading) VesselI18n.tr("tv.scanning") else VesselI18n.tr("common.refresh"),
                    icon = Icons.Default.Refresh,
                    modifier = Modifier.focusProperties {
                        down = if (badges.size > 1) firstFilterFocus
                        else if (indexedStreams.isNotEmpty()) firstStreamFocus
                        else FocusRequester.Default
                    },
                    onClick = { if (!loading) startSearch() },
                )
            }

            // Progress bar
            if (loading) {
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CircularProgressIndicator(color = palette.accent, strokeWidth = 2.dp, modifier = Modifier.size(14.dp))
                        Text(
                            text = if (totalCount > 0) {
                                VesselI18n.trf(
                                    "tv.scanning_progress",
                                    "done" to completedCount,
                                    "total" to totalCount,
                                    "found" to result.streams.size,
                                )
                            } else {
                                VesselI18n.tr("tv.scanning")
                            },
                            fontSize = 12.sp,
                            color = Color.White.copy(alpha = 0.78f),
                        )
                    }
                    if (totalCount > 0) {
                        LinearProgressIndicator(
                            progress = { (completedCount.toFloat() / totalCount.toFloat()).coerceIn(0f, 1f) },
                            color = palette.accent,
                            trackColor = Color.White.copy(alpha = 0.14f),
                            modifier = Modifier.fillMaxWidth().height(3.dp).clip(RoundedCornerShape(999.dp)),
                        )
                    } else {
                        LinearProgressIndicator(
                            color = palette.accent,
                            trackColor = Color.White.copy(alpha = 0.14f),
                            modifier = Modifier.fillMaxWidth().height(3.dp).clip(RoundedCornerShape(999.dp)),
                        )
                    }
                }
            }

            // Repo / Source filter bar
            if (badges.size > 1) {
                LazyRow(modifier = Modifier.tvLazyFocusPassThrough(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    itemsIndexed(badges, key = { _, it -> it.first }) { bIdx, (key, label, count) ->
                        TvFilterChip(
                            label = "$label ($count)",
                            selected = selectedFilter == key,
                            modifier = Modifier
                                .then(if (bIdx == 0) Modifier.focusRequester(firstFilterFocus) else Modifier)
                                .focusProperties {
                                    up = backFocus
                                    down = if (indexedStreams.isNotEmpty()) firstStreamFocus else FocusRequester.Default
                                },
                            onClick = { selectedFilter = key },
                        )
                    }
                }
            }

            // Stream List
            when {
                result.streams.isEmpty() && loading -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            CircularProgressIndicator(color = palette.accent, modifier = Modifier.size(34.dp))
                            Text(VesselI18n.tr("tv.scanning_all_sources"), fontSize = 14.sp, color = Color.White.copy(alpha = 0.7f))
                        }
                    }
                }
                result.streams.isEmpty() -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text(errorMsg ?: VesselI18n.tr("tv.no_streams_found"), fontSize = 14.sp, color = Color.White.copy(alpha = 0.75f))
                            TvPrimaryButton(label = VesselI18n.tr("common.retry"), icon = Icons.Default.Refresh, onClick = { startSearch() })
                        }
                    }
                }
                else -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxWidth().weight(1f).tvLazyFocusPassThrough(),
                        verticalArrangement = Arrangement.spacedBy(9.dp),
                        contentPadding = PaddingValues(bottom = 28.dp),
                    ) {
                        itemsIndexed(indexedStreams, key = { _, (origIdx, s) -> "$origIdx:${s.url}:${s.label}" }) { listIdx, (origIdx, cand) ->
                            val isRemembered = rememberedPref != null && (
                                (rememberedPref.url.isNotBlank() && cand.url == rememberedPref.url) ||
                                    (!rememberedPref.label.isNullOrBlank() && cand.label.equals(rememberedPref.label, ignoreCase = true))
                                )
                            TvFocusableSurface(
                                onClick = { onSelectStream(result, origIdx) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .then(
                                        if (listIdx == 0) Modifier
                                            .focusRequester(firstStreamFocus)
                                            .focusProperties {
                                                up = if (badges.size > 1) firstFilterFocus else backFocus
                                            }
                                        else Modifier,
                                    ),
                                shape = RoundedCornerShape(13.dp),
                                containerColor = if (isRemembered) palette.accent.copy(alpha = 0.16f) else Color(0xFF141824),
                                focusedContainerColor = Color(0xFF232C44),
                                borderColor = if (isRemembered) palette.accent.copy(alpha = 0.65f) else Color.White.copy(alpha = 0.10f),
                                focusedBorderColor = Color.White,
                                focusedScale = 1.014f,
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 13.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(38.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(palette.accent.copy(alpha = 0.18f)),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(Icons.Default.PlayArrow, contentDescription = null, tint = palette.accent, modifier = Modifier.size(20.dp))
                                    }
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Text(
                                                text = cand.label.ifBlank { VesselI18n.trf("tv.source_n", "n" to (origIdx + 1)) },
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = Color.White,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f, fill = false),
                                            )
                                            if (isRemembered) {
                                                Box(
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(6.dp))
                                                        .background(palette.accent.copy(alpha = 0.25f))
                                                        .padding(horizontal = 7.dp, vertical = 2.dp),
                                                ) {
                                                    Text(VesselI18n.tr("tv.last_used"), fontSize = 10.sp, fontWeight = FontWeight.Bold, color = palette.accent)
                                                }
                                            }
                                        }
                                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            val meta = listOfNotNull(
                                                cand.pluginName ?: cand.pluginId,
                                                cand.quality,
                                                cand.kind.uppercase(Locale.US),
                                                cand.audioType,
                                            ).joinToString(" · ")
                                            if (meta.isNotBlank()) {
                                                Text(meta, fontSize = 11.sp, color = Color.White.copy(alpha = 0.65f))
                                            }
                                            cand.debridCache?.let { cache ->
                                                val cached = cache.state == "cached"
                                                Box(
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(5.dp))
                                                        .background(if (cached) Color(0x2822C55E) else Color(0x28F59E0B))
                                                        .padding(horizontal = 6.dp, vertical = 1.dp),
                                                ) {
                                                    Text(
                                                        text = if (cached) "⚡ ${cache.label}" else "☁ ${cache.label}",
                                                        fontSize = 10.sp,
                                                        color = if (cached) Color(0xFF4ADE80) else Color(0xFFFBBF24),
                                                    )
                                                }
                                            }
                                            cand.torrent?.sizeBytes?.takeIf { it > 0L }?.let { bytes ->
                                                Text(tvFormatBytes(bytes), fontSize = 10.sp, color = Color.White.copy(alpha = 0.62f))
                                            }
                                            cand.torrent?.seeders?.let { s ->
                                                Text("👤 $s", fontSize = 10.sp, color = Color.White.copy(alpha = 0.62f))
                                            }
                                            cand.torrent?.hdr?.takeIf { it.isNotBlank() }?.let { hdr ->
                                                Text(hdr, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = palette.accent)
                                            }
                                        }
                                    }
                                    if (detail.type != "live") {
                                        TvSecondaryButton(
                                            label = "",
                                            icon = Icons.Default.Download,
                                            onClick = {
                                                scope.launch {
                                                    runCatching {
                                                        repo.enqueueDownload(
                                                            EnqueueDownloadPayload(
                                                                pluginId = pluginId,
                                                                nativeId = detail.nativeId,
                                                                title = detail.title,
                                                                season = if (detail.type == "movie") null else episode.season,
                                                                episode = if (detail.type == "movie") null else episode.episode,
                                                                streamLabel = cand.label,
                                                                kind = if (cand.kind.equals("hls", true) || cand.url.contains(".m3u8", true)) "hls" else "direct",
                                                                sourceUrl = cand.url,
                                                                headers = cand.headers,
                                                                subtitles = cand.subtitles + result.subtitles,
                                                            ),
                                                        )
                                                    }.onSuccess { repo.notify(VesselI18n.trf("tv.download_queued", "label" to cand.label)) }
                                                        .onFailure { repo.notifyError(it, VesselI18n.tr("tv.download_failed")) }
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

/**
 * Full-screen TV-native Include / Link Cross-Plugin Sources overlay.
 */
@Composable
fun TvIncludeSourcesOverlay(
    repo: VesselRepository,
    pluginId: String,
    detail: MediaDetail,
    linkedSources: List<LinkedMediaSource>,
    onLinkedChanged: (List<LinkedMediaSource>) -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = LocalVesselPalette.current
    val scope = rememberCoroutineScope()
    var targetQuery by remember { mutableStateOf(detail.title) }
    var discovering by remember { mutableStateOf(true) }
    var matches by remember { mutableStateOf<List<CrossSourceMatch>>(emptyList()) }
    var progress by remember { mutableStateOf(0 to 0) }
    var showSearchModal by remember { mutableStateOf(false) }
    val backFocus = remember { FocusRequester() }
    val searchBtnFocus = remember { FocusRequester() }
    val rescanBtnFocus = remember { FocusRequester() }
    val firstMatchFocus = remember { FocusRequester() }

    BackHandler(onBack = onDismiss)

    fun runScan() {
        val q = targetQuery.trim()
        if (q.isEmpty()) return
        discovering = true
        matches = emptyList()
        progress = 0 to 0
        scope.launch {
            runCatching {
                repo.discoverCrossSourceMatches(
                    excludePluginId = pluginId,
                    title = q,
                    originalTitle = detail.originalTitle,
                    year = detail.year,
                    mediaType = detail.type,
                    isTvOrLowRam = true,
                    onPartialMatch = { match, done, total ->
                        scope.launch {
                            progress = done to total
                            if (match != null) {
                                matches = (matches.filterNot { it.pluginId == match.pluginId && it.nativeId == match.nativeId } + match)
                                    .sortedWith(compareByDescending<CrossSourceMatch> { it.score }.thenBy { it.pluginName })
                            }
                        }
                    },
                )
            }.onSuccess { matches = it }
                .onFailure { repo.notifyError(it, VesselI18n.tr("tv.source_scan_failed")) }
            discovering = false
        }
    }

    LaunchedEffect(Unit) {
        delay(50)
        runCatching { backFocus.requestFocus() }
        runScan()
    }

    Box(modifier = Modifier.fillMaxSize().background(Color(0xFF0A0C12))) {
        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = 32.dp, vertical = 22.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .onPreviewKeyEvent { ev ->
                        if (ev.type == KeyEventType.KeyDown && ev.key == Key.DirectionDown && matches.isNotEmpty()) {
                            runCatching { firstMatchFocus.requestFocus() }.isSuccess
                        } else false
                    },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                TvSecondaryButton(
                    label = VesselI18n.tr("common.back"),
                    icon = Icons.AutoMirrored.Filled.ArrowBack,
                    modifier = Modifier
                        .focusRequester(backFocus)
                        .focusProperties {
                            right = searchBtnFocus
                        },
                    onClick = onDismiss,
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(VesselI18n.trf("tv.include_sources_title", "title" to detail.title), fontSize = 19.sp, fontWeight = FontWeight.Bold, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        text = VesselI18n.trf("tv.include_sources_subtitle", "count" to linkedSources.size),
                        fontSize = 12.sp,
                        color = Color.White.copy(alpha = 0.65f),
                    )
                }
                TvSecondaryButton(
                    label = targetQuery,
                    icon = Icons.Default.Search,
                    modifier = Modifier
                        .focusRequester(searchBtnFocus)
                        .focusProperties {
                            left = backFocus
                            right = rescanBtnFocus
                        },
                    onClick = { showSearchModal = true },
                )
                TvPrimaryButton(
                    label = if (discovering) VesselI18n.tr("tv.scanning") else VesselI18n.tr("tv.rescan"),
                    icon = Icons.Default.Refresh,
                    modifier = Modifier
                        .focusRequester(rescanBtnFocus)
                        .focusProperties {
                            left = searchBtnFocus
                        },
                    onClick = { if (!discovering) runScan() },
                )
            }

            if (discovering) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CircularProgressIndicator(color = palette.accent, strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                    val (done, total) = progress
                    Text(
                        text = if (total > 0) VesselI18n.trf("tv.scanning_short", "done" to done, "total" to total) else VesselI18n.tr("tv.scanning"),
                        fontSize = 12.sp,
                        color = Color.White.copy(alpha = 0.72f),
                    )
                }
            }

            if (!discovering && matches.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(VesselI18n.tr("details.no_cross_matches"), color = Color.White.copy(alpha = 0.65f))
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().weight(1f).tvLazyFocusPassThrough(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 28.dp),
                ) {
                    itemsIndexed(matches, key = { _, it -> "${it.pluginId}:${it.nativeId}" }) { mIdx, m ->
                        val isLinked = linkedSources.any { it.pluginId == m.pluginId }
                        TvFocusableSurface(
                            onClick = {
                                scope.launch {
                                    val next = if (isLinked) {
                                        linkedSources.filterNot { it.pluginId == m.pluginId }
                                    } else {
                                        linkedSources.filterNot { it.pluginId == m.pluginId } + LinkedMediaSource(
                                            pluginId = m.pluginId,
                                            pluginName = m.pluginName,
                                            nativeId = m.nativeId,
                                            title = m.matchedTitle,
                                            poster = m.poster,
                                        )
                                    }
                                    runCatching {
                                        onLinkedChanged(repo.setLinkedSources(pluginId, detail.nativeId, next))
                                    }.onFailure { repo.notifyError(it, VesselI18n.tr("tv.source_link_failed")) }
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .then(
                                    if (mIdx == 0) Modifier
                                        .focusRequester(firstMatchFocus)
                                        .focusProperties { up = backFocus }
                                    else Modifier,
                                ),
                            shape = RoundedCornerShape(12.dp),
                            containerColor = if (isLinked) palette.accent.copy(alpha = 0.16f) else Color(0xFF141824),
                            focusedContainerColor = Color(0xFF232C44),
                            borderColor = if (isLinked) palette.accent.copy(alpha = 0.6f) else Color.White.copy(alpha = 0.09f),
                            focusedBorderColor = Color.White,
                            focusedScale = 1.012f,
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Box(
                                    modifier = Modifier.size(38.dp).clip(RoundedCornerShape(9.dp)).background(Color(0xFF1D2336)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (!m.pluginIconUrl.isNullOrBlank()) {
                                        AsyncImage(model = m.pluginIconUrl, contentDescription = m.pluginName, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize().padding(3.dp))
                                    } else {
                                        Icon(Icons.Default.Layers, contentDescription = null, tint = palette.accent, modifier = Modifier.size(18.dp))
                                    }
                                }
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(m.pluginName, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        text = "${m.matchedTitle}${m.year?.let { " ($it)" } ?: ""} · ${VesselI18n.trf("tv.match_score", "score" to m.score)}",
                                        fontSize = 11.sp,
                                        color = if (isLinked) palette.accent else Color.White.copy(alpha = 0.65f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (isLinked) Color(0xFF431922) else palette.accent.copy(alpha = 0.22f))
                                        .padding(horizontal = 10.dp, vertical = 5.dp),
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Icon(if (isLinked) Icons.Default.Delete else Icons.Default.Check, contentDescription = null, tint = if (isLinked) Color(0xFFFCA5A5) else palette.accent, modifier = Modifier.size(14.dp))
                                        Text(if (isLinked) VesselI18n.tr("common.remove") else VesselI18n.tr("details.include_btn"), fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = if (isLinked) Color(0xFFFCA5A5) else Color.White)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showSearchModal) {
        TvSimpleTextModal(
            title = VesselI18n.tr("tv.source_search_title"),
            initialValue = targetQuery,
            placeholder = detail.title,
            onApply = { q ->
                if (q.isNotBlank()) {
                    targetQuery = q
                    runScan()
                }
                showSearchModal = false
            },
            onDismiss = { showSearchModal = false },
        )
    }
}

/**
 * Full-screen TV-native Fix Match (Metadata Override) overlay.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TvFixMatchOverlay(
    repo: VesselRepository,
    pluginId: String,
    detail: MediaDetail,
    onApplied: () -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = LocalVesselPalette.current
    val scope = rememberCoroutineScope()
    var searchQuery by remember { mutableStateOf(detail.title) }
    var searchFilter by remember { mutableStateOf("all") }
    var searching by remember { mutableStateOf(false) }
    var hits by remember { mutableStateOf<List<MetadataSearchHit>>(emptyList()) }
    var notes by remember { mutableStateOf<List<String>>(emptyList()) }
    var showSearchModal by remember { mutableStateOf(false) }
    val backFocus = remember { FocusRequester() }
    val firstMetaFilterFocus = remember { FocusRequester() }
    val firstHitFocus = remember { FocusRequester() }

    BackHandler(onBack = onDismiss)

    fun runSearch() {
        val q = searchQuery.trim()
        if (q.isEmpty()) return
        searching = true
        scope.launch {
            runCatching { repo.searchMetadata(q, searchFilter) }
                .onSuccess {
                    hits = it.hits
                    notes = it.notes
                }
                .onFailure { notes = listOf(it.message ?: VesselI18n.tr("tv.search_failed")) }
            searching = false
        }
    }

    LaunchedEffect(Unit) {
        delay(50)
        runCatching { backFocus.requestFocus() }
        runSearch()
    }

    Box(modifier = Modifier.fillMaxSize().background(Color(0xFF0A0C12))) {
        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = 32.dp, vertical = 22.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .onPreviewKeyEvent { ev ->
                        if (ev.type == KeyEventType.KeyDown && ev.key == Key.DirectionDown) {
                            runCatching { firstMetaFilterFocus.requestFocus() }.isSuccess
                        } else false
                    },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                TvSecondaryButton(
                    label = VesselI18n.tr("common.back"),
                    icon = Icons.AutoMirrored.Filled.ArrowBack,
                    modifier = Modifier.focusRequester(backFocus),
                    onClick = onDismiss,
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(VesselI18n.trf("tv.fix_match_title", "title" to detail.title), fontSize = 19.sp, fontWeight = FontWeight.Bold, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(VesselI18n.tr("tv.fix_match_subtitle"), fontSize = 12.sp, color = Color.White.copy(alpha = 0.65f))
                }
                TvSecondaryButton(
                    label = searchQuery,
                    icon = Icons.Default.Search,
                    modifier = Modifier.focusProperties { down = firstMetaFilterFocus },
                    onClick = { showSearchModal = true },
                )
                TvSecondaryButton(
                    label = VesselI18n.tr("tv.disable_matching"),
                    modifier = Modifier.focusProperties { down = firstMetaFilterFocus },
                    onClick = {
                        scope.launch {
                            runCatching { repo.setMetadataOverride(pluginId, detail.nativeId, null, true) }
                                .onSuccess {
                                    repo.notify(VesselI18n.tr("tv.matching_disabled"))
                                    onApplied()
                                }
                        }
                    },
                )
            }

            LazyRow(modifier = Modifier.tvLazyFocusPassThrough(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                val filters = listOf(
                    "all" to VesselI18n.tr("common.all"),
                    "tmdb" to "TMDB",
                    "imdb" to "IMDb",
                    "simkl" to "Simkl",
                    "anilist" to "AniList",
                    "mal" to "MyAnimeList",
                    "kitsu" to "Kitsu",
                )
                itemsIndexed(filters) { fIdx, (k, lbl) ->
                    TvFilterChip(
                        label = lbl,
                        selected = searchFilter == k,
                        modifier = Modifier
                            .then(if (fIdx == 0) Modifier.focusRequester(firstMetaFilterFocus) else Modifier)
                            .focusProperties {
                                up = backFocus
                                down = if (hits.isNotEmpty()) firstHitFocus else FocusRequester.Default
                            },
                        onClick = {
                            searchFilter = k
                            runSearch()
                        },
                    )
                }
            }

            notes.forEach { n -> Text(n, fontSize = 11.sp, color = Color.White.copy(alpha = 0.58f)) }

            if (searching) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = palette.accent, modifier = Modifier.size(30.dp))
                }
            } else if (hits.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(VesselI18n.tr("tv.no_matching_results"), color = Color.White.copy(alpha = 0.62f))
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().weight(1f).tvLazyFocusPassThrough(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 28.dp),
                ) {
                    itemsIndexed(hits, key = { _, it -> it.canonicalId }) { hIdx, hit ->
                        TvFocusableSurface(
                            onClick = {
                                scope.launch {
                                    runCatching { repo.setMetadataOverride(pluginId, detail.nativeId, hit.canonicalId, false) }
                                        .onSuccess {
                                            repo.notify(VesselI18n.trf("tv.match_updated", "title" to hit.title))
                                            onApplied()
                                        }
                                        .onFailure { repo.notifyError(it, VesselI18n.tr("tv.match_update_failed")) }
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .then(
                                    if (hIdx == 0) Modifier
                                        .focusRequester(firstHitFocus)
                                        .focusProperties { up = firstMetaFilterFocus }
                                    else Modifier,
                                ),
                            shape = RoundedCornerShape(12.dp),
                            containerColor = Color(0xFF141824),
                            focusedContainerColor = Color(0xFF232C44),
                            borderColor = Color.White.copy(alpha = 0.09f),
                            focusedBorderColor = palette.accent,
                            focusedScale = 1.012f,
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                if (!hit.poster.isNullOrBlank()) {
                                    AsyncImage(
                                        model = hit.poster,
                                        contentDescription = hit.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.width(44.dp).height(64.dp).clip(RoundedCornerShape(7.dp)).background(Color(0xFF1D2336)),
                                    )
                                }
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text(hit.title, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        listOfNotNull(hit.provider.uppercase(Locale.US), hit.year?.toString(), hit.mediaType, hit.canonicalId).joinToString(" · "),
                                        fontSize = 11.sp,
                                        color = Color.White.copy(alpha = 0.65f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showSearchModal) {
        TvSimpleTextModal(
            title = VesselI18n.tr("tv.metadata_search"),
            initialValue = searchQuery,
            placeholder = detail.title,
            onApply = { q ->
                if (q.isNotBlank()) {
                    searchQuery = q
                    runSearch()
                }
                showSearchModal = false
            },
            onDismiss = { showSearchModal = false },
        )
    }
}

@Composable
internal fun TvSimpleTextModal(
    title: String,
    initialValue: String,
    placeholder: String,
    onApply: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = LocalVesselPalette.current
    var text by remember(initialValue) { mutableStateOf(initialValue) }
    val firstFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        delay(60)
        runCatching { firstFocus.requestFocus() }
    }
    TvModalDialog(onDismissRequest = onDismiss, maxWidth = 500.dp) {
        Text(title, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color.White)
        OutlinedTextField(
            value = text,
            onValueChange = { text = it },
            singleLine = true,
            placeholder = { Text(placeholder, color = Color.White.copy(alpha = 0.45f)) },
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = Color.White,
                unfocusedTextColor = Color.White,
                focusedBorderColor = palette.accent,
                unfocusedBorderColor = Color.White.copy(alpha = 0.22f),
            ),
            modifier = Modifier.fillMaxWidth().focusRequester(firstFocus),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            TvPrimaryButton(label = VesselI18n.tr("common.apply"), icon = Icons.Default.Check, onClick = { onApply(text.trim()) })
            TvSecondaryButton(label = VesselI18n.tr("common.cancel"), onClick = onDismiss)
        }
    }
}
