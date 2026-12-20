package dev.falsis.vessel.tv.ui

import android.content.Intent
import android.net.Uri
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
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.DownloadDone
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Theaters
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material.icons.filled.ViewStream
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import dev.falsis.vessel.data.BatchMarkEpisodesPayload
import dev.falsis.vessel.data.EnqueueDownloadPayload
import dev.falsis.vessel.data.Episode
import dev.falsis.vessel.data.EpisodeProgressBatchItem
import dev.falsis.vessel.data.EpisodeSubscription
import dev.falsis.vessel.data.LibraryItem
import dev.falsis.vessel.data.LinkedMediaSource
import dev.falsis.vessel.data.MediaDetail
import dev.falsis.vessel.data.MediaRef
import dev.falsis.vessel.data.PlaybackProgress
import dev.falsis.vessel.data.StoredDownload
import dev.falsis.vessel.data.StreamCandidate
import dev.falsis.vessel.data.StreamResult
import dev.falsis.vessel.data.VesselRepository
import dev.falsis.vessel.ui.i18n.VesselI18n
import dev.falsis.vessel.ui.theme.LocalVesselPalette
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TvDetailsScreen(
    repo: VesselRepository,
    pluginId: String,
    nativeId: String,
    onBack: () -> Unit,
    onPlay: (detail: MediaDetail, episode: Episode, streams: StreamResult, selectedIdx: Int, resumePosMs: Long) -> Unit,
) {
    val context = LocalContext.current
    val palette = LocalVesselPalette.current
    val scope = rememberCoroutineScope()
    val prefs by repo.uiPreferences.collectAsState()
    val plugins by repo.plugins.collectAsState()

    var detail by remember { mutableStateOf<MediaDetail?>(null) }
    var loading by remember { mutableStateOf(true) }
    var resolvingAutoPlay by remember { mutableStateOf(false) }
    var selectedSeason by remember { mutableIntStateOf(1) }
    var expandSynopsis by remember { mutableStateOf(false) }
    var libraryStatus by remember { mutableStateOf<String?>(null) }
    var isSubscribed by remember { mutableStateOf(false) }
    var watchProgressList by remember { mutableStateOf<List<PlaybackProgress>>(emptyList()) }
    var linkedSources by remember { mutableStateOf<List<LinkedMediaSource>>(emptyList()) }
    var completedDownloads by remember { mutableStateOf<List<StoredDownload>>(emptyList()) }

    // Sub-overlays & modals
    var showStatusModal by remember { mutableStateOf(false) }
    var showIncludeSources by remember { mutableStateOf(false) }
    var showFixMatch by remember { mutableStateOf(false) }
    var sourcePickerEpisode by remember { mutableStateOf<Episode?>(null) }
    var episodeMenuTarget by remember { mutableStateOf<Episode?>(null) }

    // Batch selection state
    var selectionMode by remember { mutableStateOf(false) }
    var selectedEpKeys by remember { mutableStateOf<Set<String>>(emptySet()) }
    var batchBusy by remember { mutableStateOf(false) }

    val primaryFocus = remember { FocusRequester() }

    fun epKey(ep: Episode): String = "${ep.season}:${ep.episode}:${ep.streamId}"
    fun progressFor(ep: Episode): PlaybackProgress? =
        watchProgressList.firstOrNull { it.season == ep.season && it.episode == ep.episode }
    fun downloadedFor(ep: Episode): StoredDownload? {
        if (completedDownloads.isEmpty()) return null
        if (detail?.type == "movie") return completedDownloads.firstOrNull()
        return completedDownloads.firstOrNull { (it.season ?: 1) == ep.season && (it.episode ?: 1) == ep.episode }
    }

    suspend fun loadAll() {
        loading = true
        runCatching {
            val loaded = repo.getDetails(pluginId, nativeId)
            detail = loaded
            val seasons = loaded.episodes.map { it.season }.distinct().sorted()
            if (seasons.isNotEmpty() && selectedSeason !in seasons) {
                selectedSeason = seasons.first()
            }
        }.onFailure { repo.notifyError(it, VesselI18n.tr("tv.details_load_failed")) }
        runCatching {
            linkedSources = repo.getLinkedSources(pluginId, nativeId)
            libraryStatus = repo.listLibrary().firstOrNull {
                it.media.pluginId == pluginId && it.media.nativeId == nativeId
            }?.status
            watchProgressList = repo.listMediaWatchProgress(pluginId, nativeId)
            isSubscribed = repo.listEpisodeSubscriptions().any { it.enabled && it.pluginId == pluginId && it.nativeId == nativeId }
            completedDownloads = repo.listDownloads().filter {
                it.status == "completed" && it.pluginId == pluginId && it.nativeId == nativeId
            }
        }
        loading = false
        delay(80)
        runCatching { primaryFocus.requestFocus() }
    }

    LaunchedEffect(pluginId, nativeId) { loadAll() }

    LaunchedEffect(pluginId, nativeId) {
        repo.metadataEnriched.collect { ev ->
            if (ev.pluginId == pluginId && ev.nativeId == nativeId) {
                detail = ev.detail
            }
        }
    }

    BackHandler(enabled = sourcePickerEpisode != null || showIncludeSources || showFixMatch || showStatusModal || episodeMenuTarget != null) {
        when {
            sourcePickerEpisode != null -> sourcePickerEpisode = null
            showIncludeSources -> showIncludeSources = false
            showFixMatch -> showFixMatch = false
            showStatusModal -> showStatusModal = false
            episodeMenuTarget != null -> episodeMenuTarget = null
        }
    }

    /**
     * User-requested TV episode click rule:
     *  - "ask_first_then_remember" (DEFAULT on TV): if this episode has a cached last-used source,
     *    fetch streams and auto-play that source (fallback to picker if missing); otherwise open picker!
     *  - "always_ask_source": always open full-screen Source Picker first.
     *  - "quick_start_best": immediately fetch & play the best stream.
     */
    fun handleEpisodeClick(ep: Episode) {
        val d = detail ?: return
        val dl = downloadedFor(ep)
        if (dl != null) {
            scope.launch {
                runCatching { repo.prepareLocalDownloadPlayback(dl.id) }
                    .onSuccess { bundle ->
                        val savedPos = progressFor(ep)?.takeIf { !it.completed }?.positionMs ?: 0L
                        val sr = StreamResult(
                            streams = listOf(
                                StreamCandidate(
                                    label = dl.streamLabel ?: VesselI18n.tr("downloads.offline_badge"),
                                    url = bundle.url,
                                    kind = bundle.kind,
                                    subtitles = bundle.subtitles,
                                ),
                            ),
                            subtitles = bundle.subtitles,
                        )
                        onPlay(d, ep, sr, 0, savedPos)
                    }
                    .onFailure { repo.notifyError(it, VesselI18n.tr("tv.offline_open_failed")) }
            }
            return
        }

        val behavior = prefs.playback.tvClickBehavior
        val savedPos = progressFor(ep)?.takeIf { !it.completed }?.positionMs ?: 0L

        if (behavior == "always_ask_source") {
            sourcePickerEpisode = ep
            return
        }

        if (behavior == "ask_first_then_remember") {
            val cached = if (prefs.playback.rememberLastEpisodeSource) {
                repo.getLastEpisodeSource(pluginId, nativeId, ep.streamId)
            } else null
            if (cached == null) {
                sourcePickerEpisode = ep
                return
            }
            // Cached source exists: fetch streams and automatically launch the last-used one!
            if (resolvingAutoPlay) return
            resolvingAutoPlay = true
            repo.notify(VesselI18n.trf("tv.opening_last_source", "label" to (cached.label ?: "")))
            scope.launch {
                val sr = runCatching {
                    repo.getStreamsWithLinked(
                        pluginId = pluginId,
                        nativeId = nativeId,
                        episodeId = ep.streamId,
                        season = ep.season,
                        episode = ep.episode,
                        absoluteEpisode = ep.absoluteEpisode,
                        isMovie = d.type == "movie",
                    )
                }.getOrNull()
                resolvingAutoPlay = false
                if (sr == null || sr.streams.isEmpty()) {
                    repo.notify(VesselI18n.tr("tv.saved_source_missing"))
                    sourcePickerEpisode = ep
                    return@launch
                }
                val matchIdx = repo.resolveRememberedEpisodeStreamIndex(pluginId, nativeId, ep.streamId, sr.streams)
                if (matchIdx != null) {
                    repo.saveLastEpisodeSource(pluginId, nativeId, ep.streamId, sr.streams[matchIdx], matchIdx)
                    onPlay(d, ep, sr, matchIdx, savedPos)
                } else {
                    sourcePickerEpisode = ep
                }
            }
            return
        }

        // quick_start_best
        if (resolvingAutoPlay) return
        resolvingAutoPlay = true
        scope.launch {
            runCatching {
                repo.getStreamsWithLinked(
                    pluginId = pluginId,
                    nativeId = nativeId,
                    episodeId = ep.streamId,
                    season = ep.season,
                    episode = ep.episode,
                    absoluteEpisode = ep.absoluteEpisode,
                    isMovie = d.type == "movie",
                )
            }.onSuccess { sr ->
                if (sr.streams.isEmpty()) {
                    repo.notify(VesselI18n.tr("tv.no_streams_found"))
                } else {
                    val idx = repo.resolveRememberedEpisodeStreamIndex(pluginId, nativeId, ep.streamId, sr.streams) ?: 0
                    if (prefs.playback.rememberLastEpisodeSource) {
                        repo.saveLastEpisodeSource(pluginId, nativeId, ep.streamId, sr.streams[idx], idx)
                    }
                    onPlay(d, ep, sr, idx, savedPos)
                }
            }.onFailure { repo.notifyError(it, VesselI18n.tr("tv.streams_load_failed")) }
            resolvingAutoPlay = false
        }
    }

    fun toggleWatched(ep: Episode) {
        val d = detail ?: return
        val markCompleted = progressFor(ep)?.completed != true
        scope.launch {
            runCatching {
                repo.recordProgress(
                    PlaybackProgress(
                        media = MediaRef(pluginId, nativeId),
                        streamId = ep.streamId,
                        season = ep.season,
                        episode = ep.episode,
                        absoluteEpisode = ep.absoluteEpisode,
                        title = d.title,
                        posterUrl = d.poster,
                        backdropUrl = d.backdrop,
                        episodeTitle = ep.title,
                        positionMs = if (markCompleted) 1000L else 0L,
                        durationMs = 1000L,
                        completed = markCompleted,
                        lastWatchedAt = java.time.Instant.now().toString(),
                    ),
                )
                watchProgressList = repo.listMediaWatchProgress(pluginId, nativeId)
                repo.refreshContinueWatching()
            }
        }
    }

    fun batchMark(eps: List<Episode>, completed: Boolean) {
        val d = detail ?: return
        if (eps.isEmpty() || batchBusy) return
        batchBusy = true
        scope.launch {
            runCatching {
                repo.batchMarkEpisodesWatched(
                    BatchMarkEpisodesPayload(
                        pluginId = pluginId,
                        nativeId = nativeId,
                        title = d.title,
                        posterUrl = d.poster,
                        backdropUrl = d.backdrop,
                        episodes = eps.map { ep ->
                            EpisodeProgressBatchItem(
                                streamId = ep.streamId,
                                season = ep.season,
                                episode = ep.episode,
                                absoluteEpisode = ep.absoluteEpisode,
                                episodeTitle = ep.title,
                            )
                        },
                        completed = completed,
                    ),
                )
                watchProgressList = repo.listMediaWatchProgress(pluginId, nativeId)
                repo.refreshLibraryStats()
                repo.refreshContinueWatching()
            }.onSuccess {
                selectionMode = false
                selectedEpKeys = emptySet()
                repo.notify(if (completed) VesselI18n.trf("tv.marked_watched_count", "count" to eps.size) else VesselI18n.trf("tv.marked_unwatched_count", "count" to eps.size))
            }.onFailure { repo.notifyError(it, VesselI18n.tr("tv.update_failed")) }
            batchBusy = false
        }
    }

    val d = detail
    Box(modifier = Modifier.fillMaxSize().background(Color(0xFF0A0C12))) {
        TvImmersiveBackdrop(imageUrl = if (prefs.details.showBackdrop) (d?.backdrop ?: d?.poster) else null, vividHero = false)

        if (loading) {
            CircularProgressIndicator(color = palette.accent, modifier = Modifier.align(Alignment.Center).size(34.dp))
            return
        }
        if (d == null) {
            Column(
                modifier = Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(VesselI18n.tr("tv.content_not_found"), color = Color.White)
                TvSecondaryButton(
                    label = VesselI18n.tr("common.back"),
                    icon = Icons.AutoMirrored.Filled.ArrowBack,
                    modifier = Modifier.focusRequester(primaryFocus),
                    onClick = onBack,
                )
            }
            return
        }

        val seasons = remember(d.episodes) { d.episodes.map { it.season }.distinct().sorted() }
        val filteredEps = remember(d.episodes, selectedSeason, seasons) {
            if (seasons.size > 1) d.episodes.filter { it.season == selectedSeason } else d.episodes
        }
        val resumeEp = remember(d.episodes, watchProgressList) {
            d.episodes.firstOrNull { ep ->
                val p = progressFor(ep)
                p != null && !p.completed && p.positionMs > 0
            } ?: d.episodes.firstOrNull { progressFor(it)?.completed != true }
                ?: d.episodes.firstOrNull()
        }
        val overallPct = remember(d.episodes, watchProgressList) {
            if (d.episodes.isEmpty()) 0
            else {
                var total = 0f
                d.episodes.forEach { ep ->
                    val p = progressFor(ep)
                    if (p?.completed == true) total += 1f
                    else if (p != null && p.durationMs > 0L) {
                        total += (p.positionMs.toFloat() / p.durationMs.toFloat()).coerceIn(0f, 1f)
                    }
                }
                ((total / d.episodes.size) * 100f).toInt().coerceIn(0, 100)
            }
        }
        val extBadges = remember(d.externalIds) {
            buildList {
                d.externalIds.tmdb?.let { add("TMDB:$it") }
                d.externalIds.imdb?.let { add(it) }
                d.externalIds.simkl?.let { add("Simkl:$it") }
                d.externalIds.anilist?.let { add("AniList:$it") }
                d.externalIds.mal?.let { add("MAL:$it") }
                d.externalIds.kitsu?.let { add("Kitsu:$it") }
            }
        }

        val hasFullOverlay = sourcePickerEpisode != null || showIncludeSources || showFixMatch
        if (!hasFullOverlay) LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .tvLazyFocusPassThrough(),
            contentPadding = PaddingValues(horizontal = 32.dp, vertical = 22.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Cinematic Hero Header with Poster + Metadata + External IDs + Progress Bar
            item(key = "hero") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(22.dp),
                    verticalAlignment = Alignment.Bottom,
                ) {
                    if (!d.poster.isNullOrBlank()) {
                        AsyncImage(
                            model = d.poster,
                            contentDescription = d.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .width(136.dp)
                                .height(202.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color(0xFF171C2B)),
                        )
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = d.title,
                            fontSize = 30.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            d.year?.let { Text("$it", fontSize = 13.sp, color = Color.White.copy(alpha = 0.82f)) }
                            d.rating?.takeIf { it > 0f }?.let { score ->
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Icon(Icons.Default.Star, contentDescription = null, tint = Color(0xFFFACC15), modifier = Modifier.size(15.dp))
                                    Text("%.1f".format(score), fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color.White)
                                }
                            }
                            d.status?.takeIf { it.isNotBlank() }?.let { st ->
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(Color.White.copy(alpha = 0.14f))
                                        .padding(horizontal = 8.dp, vertical = 2.dp),
                                ) {
                                    Text(st, fontSize = 11.sp, color = Color.White)
                                }
                            }
                            if (d.genres.isNotEmpty()) {
                                Text(
                                    text = d.genres.take(4).joinToString(" · "),
                                    fontSize = 12.sp,
                                    color = Color.White.copy(alpha = 0.72f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }

                        if (extBadges.isNotEmpty()) {
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                extBadges.forEach { b ->
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(Color.Black.copy(alpha = 0.45f))
                                            .padding(horizontal = 7.dp, vertical = 2.dp),
                                    ) {
                                        Text(b, fontSize = 10.sp, color = Color.White.copy(alpha = 0.72f))
                                    }
                                }
                            }
                        }

                        if (overallPct > 0) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.fillMaxWidth(0.7f),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(Color.White.copy(alpha = 0.18f)),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(overallPct / 100f)
                                            .fillMaxHeight()
                                            .background(palette.accent),
                                    )
                                }
                                Text(VesselI18n.trf("details.watched_percent", "pct" to overallPct), fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = palette.accent)
                            }
                        }

                        d.synopsis?.takeIf { it.isNotBlank() }?.let { syn ->
                            TvFocusableSurface(
                                onClick = { expandSynopsis = !expandSynopsis },
                                shape = RoundedCornerShape(10.dp),
                                containerColor = Color.Transparent,
                                focusedContainerColor = Color.White.copy(alpha = 0.08f),
                                borderColor = Color.Transparent,
                                focusedBorderColor = Color.White.copy(alpha = 0.4f),
                                focusedScale = 1.005f,
                            ) {
                                Text(
                                    text = syn,
                                    fontSize = 13.sp,
                                    lineHeight = 19.sp,
                                    color = Color.White.copy(alpha = 0.80f),
                                    maxLines = if (expandSynopsis) Int.MAX_VALUE else 3,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                                )
                            }
                        }
                    }
                }
            }

            // Full Action Toolbar (Watch, Sources, Trailer, Library, Notifications, Include Sources, Fix Match, Back)
            item(key = "actions") {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (resumeEp != null) {
                        val saved = progressFor(resumeEp)
                        val isResume = saved != null && saved.positionMs > 0 && !saved.completed
                        TvPrimaryButton(
                            label = when {
                                resolvingAutoPlay -> VesselI18n.tr("tv.opening")
                                isResume -> "Devam Et"
                                else -> VesselI18n.tr("home.watch_now")
                            },
                            icon = Icons.Default.PlayArrow,
                            modifier = Modifier.focusRequester(primaryFocus),
                            onClick = { handleEpisodeClick(resumeEp) },
                        )
                        TvSecondaryButton(
                            label = VesselI18n.tr("tv.sources_btn"),
                            icon = Icons.AutoMirrored.Filled.List,
                            onClick = { sourcePickerEpisode = resumeEp },
                        )
                    }
                    if (!d.trailerUrl.isNullOrBlank()) {
                        TvSecondaryButton(
                            label = VesselI18n.tr("tv.trailer_btn"),
                            icon = Icons.Default.Theaters,
                            onClick = {
                                runCatching {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(d.trailerUrl)))
                                }.onFailure { repo.notify(VesselI18n.tr("tv.trailer_open_failed")) }
                            },
                        )
                    }
                    TvSecondaryButton(
                        label = libraryStatus?.let { VesselI18n.tr("library.$it") } ?: VesselI18n.tr("tv.add_to_list"),
                        icon = if (libraryStatus != null) Icons.Default.Bookmark else Icons.Default.Add,
                        onClick = { showStatusModal = true },
                    )
                    if (d.type != "movie") {
                        TvSecondaryButton(
                            label = if (isSubscribed) VesselI18n.tr("tv.following") else VesselI18n.tr("tv.new_ep_alert"),
                            icon = if (isSubscribed) Icons.Default.NotificationsActive else Icons.Default.Notifications,
                            onClick = {
                                scope.launch {
                                    runCatching {
                                        val latest = d.episodes.maxWithOrNull(compareBy<Episode>({ it.season }, { it.episode }))
                                        val on = repo.toggleEpisodeSubscription(
                                            EpisodeSubscription(
                                                pluginId = pluginId,
                                                nativeId = nativeId,
                                                title = d.title,
                                                posterUrl = d.poster,
                                                knownEpisodeCount = d.episodes.size,
                                                lastSeason = latest?.season ?: 1,
                                                lastEpisode = latest?.episode ?: 0,
                                            ),
                                        )
                                        isSubscribed = on
                                        repo.notify(if (on) VesselI18n.tr("details.subscribed") else VesselI18n.tr("details.unsubscribed"))
                                    }
                                }
                            },
                        )
                    }
                    TvSecondaryButton(
                        label = if (linkedSources.isNotEmpty()) "${VesselI18n.tr("details.include_btn")} (${linkedSources.size})" else VesselI18n.tr("details.include_btn"),
                        icon = Icons.Default.Layers,
                        onClick = { showIncludeSources = true },
                    )
                    TvSecondaryButton(
                        label = VesselI18n.tr("details.fix_match"),
                        icon = Icons.Default.Edit,
                        onClick = { showFixMatch = true },
                    )
                    TvSecondaryButton(
                        label = VesselI18n.tr("common.back"),
                        icon = Icons.AutoMirrored.Filled.ArrowBack,
                        onClick = onBack,
                    )
                }
            }

            // Linked Sources Pill Summary
            if (linkedSources.isNotEmpty()) {
                item(key = "linked") {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(VesselI18n.tr("tv.linked_sources_label"), fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = palette.accent)
                        linkedSources.forEach { ls ->
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(palette.accent.copy(alpha = 0.16f))
                                    .padding(horizontal = 8.dp, vertical = 3.dp),
                            ) {
                                Text(ls.pluginName ?: ls.pluginId, fontSize = 11.sp, color = Color.White)
                            }
                        }
                    }
                }
            }

            // Season Selector + Episode Layout Switcher + Batch Tools
            if (seasons.size > 1 || d.episodes.isNotEmpty()) {
                item(key = "season_bar") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (seasons.size > 1) {
                            LazyRow(
                                modifier = Modifier.weight(1f).tvLazyFocusPassThrough(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                items(seasons) { s ->
                                    TvFilterChip(
                                        label = VesselI18n.trf("tv.season_n", "n" to s),
                                        selected = selectedSeason == s,
                                        onClick = { selectedSeason = s },
                                    )
                                }
                            }
                        } else {
                            Text(
                                text = "${VesselI18n.tr("details.episodes")} (${filteredEps.size})",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                modifier = Modifier.weight(1f),
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            TvSecondaryButton(
                                label = "",
                                icon = Icons.Default.Checklist,
                                onClick = {
                                    selectionMode = !selectionMode
                                    if (!selectionMode) selectedEpKeys = emptySet()
                                },
                            )
                            TvSecondaryButton(
                                label = "",
                                icon = Icons.Default.DoneAll,
                                onClick = { batchMark(filteredEps, true) },
                            )
                            if (d.episodes.size > 1) {
                                listOf(
                                    "grid_cards" to Icons.Default.GridView,
                                    "detailed_list" to Icons.Default.ViewAgenda,
                                    "compact_rows" to Icons.Default.ViewStream,
                                ).forEach { (layoutKey, icon) ->
                                    TvFilterChip(
                                        label = "",
                                        icon = icon,
                                        selected = prefs.details.episodeLayout == layoutKey,
                                        onClick = {
                                            scope.launch {
                                                repo.updateUiPreferences { it.copy(details = it.details.copy(episodeLayout = layoutKey)) }
                                            }
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Batch Selection Action Bar
            if (selectionMode && filteredEps.isNotEmpty()) {
                item(key = "batch_bar") {
                    Surface(
                        color = Color(0xFF171D2E),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(VesselI18n.trf("tv.selected_eps_count", "count" to selectedEpKeys.size), fontSize = 13.sp, fontWeight = FontWeight.Bold, color = palette.accent)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                TvSecondaryButton(label = VesselI18n.tr("tv.select_season"), icon = Icons.Default.SelectAll, onClick = { selectedEpKeys = selectedEpKeys + filteredEps.map(::epKey) })
                                TvSecondaryButton(label = VesselI18n.tr("tv.watched_short"), icon = Icons.Default.Check, onClick = {
                                    batchMark(d.episodes.filter { epKey(it) in selectedEpKeys }, true)
                                })
                                TvSecondaryButton(label = VesselI18n.tr("tv.unwatched_short"), icon = Icons.Default.RadioButtonUnchecked, onClick = {
                                    batchMark(d.episodes.filter { epKey(it) in selectedEpKeys }, false)
                                })
                                TvSecondaryButton(label = VesselI18n.tr("common.cancel"), icon = Icons.Default.Close, onClick = {
                                    selectionMode = false
                                    selectedEpKeys = emptySet()
                                })
                            }
                        }
                    }
                }
            }

            // Episodes (Grid Cards | Detailed List | Compact Rows)
            when (prefs.details.episodeLayout) {
                "compact_rows" -> {
                    itemsIndexed(filteredEps, key = { idx, ep -> "c:$idx:${ep.streamId}" }) { _, ep ->
                        val prog = progressFor(ep)
                        val dl = downloadedFor(ep)
                        val isSel = epKey(ep) in selectedEpKeys
                        val epTitle = if (prefs.details.hideEpisodeOverviews) VesselI18n.trf("tv.episode_n", "n" to ep.episode) else ep.title?.takeIf { it.isNotBlank() } ?: VesselI18n.trf("tv.episode_n", "n" to ep.episode)
                        val hasCached = repo.getLastEpisodeSource(pluginId, nativeId, ep.streamId) != null
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            TvFocusableSurface(
                                onClick = { if (selectionMode) selectedEpKeys = if (isSel) selectedEpKeys - epKey(ep) else selectedEpKeys + epKey(ep) else handleEpisodeClick(ep) },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(10.dp),
                                containerColor = if (selectionMode && isSel) palette.accent.copy(alpha = 0.2f) else Color(0xFF141824),
                                focusedContainerColor = Color(0xFF21293E),
                                borderColor = if (selectionMode && isSel) palette.accent else Color.White.copy(alpha = 0.08f),
                                focusedBorderColor = Color.White,
                                focusedScale = 1.01f,
                            ) {
                                Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Text("E%02d".format(ep.episode), fontSize = 12.sp, fontWeight = FontWeight.Bold, color = palette.accent)
                                    Text(epTitle, fontSize = 13.sp, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                    if (hasCached) Text(VesselI18n.tr("tv.cached_source"), fontSize = 10.sp, color = palette.accent)
                                    if (dl != null) Icon(Icons.Default.DownloadDone, contentDescription = null, tint = palette.accent, modifier = Modifier.size(16.dp))
                                    Icon(
                                        imageVector = if (prog?.completed == true) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                                        contentDescription = null,
                                        tint = if (prog?.completed == true) Color(0xFF4ADE80) else Color.White.copy(alpha = 0.45f),
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }
                            TvSecondaryButton(label = "", icon = Icons.Default.MoreVert, onClick = { episodeMenuTarget = ep })
                        }
                    }
                }

                "detailed_list" -> {
                    itemsIndexed(filteredEps, key = { idx, ep -> "d:$idx:${ep.streamId}" }) { _, ep ->
                        val prog = progressFor(ep)
                        val dl = downloadedFor(ep)
                        val ratio = if (prog != null && prog.durationMs > 0L) (prog.positionMs.toFloat() / prog.durationMs).coerceIn(0f, 1f) else 0f
                        val isSel = epKey(ep) in selectedEpKeys
                        val epTitle = if (prefs.details.hideEpisodeOverviews) VesselI18n.trf("tv.episode_n", "n" to ep.episode) else ep.title?.takeIf { it.isNotBlank() } ?: VesselI18n.trf("tv.episode_n", "n" to ep.episode)
                        val hasCached = repo.getLastEpisodeSource(pluginId, nativeId, ep.streamId) != null
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            TvFocusableSurface(
                                onClick = { if (selectionMode) selectedEpKeys = if (isSel) selectedEpKeys - epKey(ep) else selectedEpKeys + epKey(ep) else handleEpisodeClick(ep) },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp),
                                containerColor = if (selectionMode && isSel) palette.accent.copy(alpha = 0.2f) else Color(0xFF141824),
                                focusedContainerColor = Color(0xFF21293E),
                                borderColor = if (selectionMode && isSel) palette.accent else Color.White.copy(alpha = 0.08f),
                                focusedBorderColor = Color.White,
                                focusedScale = 1.012f,
                            ) {
                                Column(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                        if (!prefs.details.hideEpisodeThumbnails) {
                                            val thumb = ep.thumbnail ?: d.backdrop ?: d.poster
                                            if (!thumb.isNullOrBlank()) {
                                                AsyncImage(
                                                    model = thumb,
                                                    contentDescription = epTitle,
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier.width(124.dp).height(70.dp).clip(RoundedCornerShape(8.dp)).background(Color(0xFF1B2030)),
                                                )
                                            }
                                        }
                                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                Text("S%02dE%02d · %s".format(ep.season, ep.episode, epTitle), fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                                                if (hasCached) Text(VesselI18n.tr("tv.last_source_ready"), fontSize = 10.sp, color = palette.accent)
                                            }
                                            ep.airDate?.takeIf { it.isNotBlank() }?.let { ad -> Text(ad, fontSize = 11.sp, color = Color.White.copy(alpha = 0.56f)) }
                                            if (!prefs.details.hideEpisodeOverviews) {
                                                ep.overview?.takeIf { it.isNotBlank() }?.let { ov ->
                                                    Text(ov, fontSize = 11.sp, color = Color.White.copy(alpha = 0.72f), maxLines = 2, overflow = TextOverflow.Ellipsis)
                                                }
                                            }
                                        }
                                        if (dl != null) Icon(Icons.Default.DownloadDone, contentDescription = null, tint = palette.accent, modifier = Modifier.size(18.dp))
                                        Icon(
                                            imageVector = if (prog?.completed == true) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                                            contentDescription = null,
                                            tint = if (prog?.completed == true) Color(0xFF4ADE80) else Color.White.copy(alpha = 0.45f),
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                    if (ratio > 0f && prog?.completed != true) {
                                        LinearProgressIndicator(progress = { ratio }, color = palette.accent, trackColor = Color.White.copy(alpha = 0.14f), modifier = Modifier.fillMaxWidth().height(3.dp))
                                    }
                                }
                            }
                            TvSecondaryButton(label = "", icon = Icons.Default.MoreVert, onClick = { episodeMenuTarget = ep })
                        }
                    }
                }

                else -> {
                    // grid_cards (4 per row)
                    item(key = "ep_grid") {
                        val rows = filteredEps.chunked(4)
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            rows.forEach { rowEps ->
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    rowEps.forEach { ep ->
                                        val prog = progressFor(ep)
                                        val dl = downloadedFor(ep)
                                        val frac = if (prog != null && prog.durationMs > 0L) (prog.positionMs.toFloat() / prog.durationMs).coerceIn(0.03f, 1f) else null
                                        val epTitle = if (prefs.details.hideEpisodeOverviews) VesselI18n.trf("tv.episode_n", "n" to ep.episode) else ep.title?.takeIf { it.isNotBlank() } ?: VesselI18n.trf("tv.episode_n", "n" to ep.episode)
                                        val isSel = epKey(ep) in selectedEpKeys
                                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                            TvMediaCard(
                                                title = "S%02d · E%02d  %s".format(ep.season, ep.episode, epTitle),
                                                posterUrl = if (prefs.details.hideEpisodeThumbnails) (d.backdrop ?: d.poster) else (ep.thumbnail ?: d.backdrop ?: d.poster),
                                                subtitle = listOfNotNull(ep.airDate, if (dl != null) VesselI18n.tr("downloads.downloaded_badge") else null).joinToString(" · ").ifBlank { null },
                                                badge = when {
                                                    selectionMode && isSel -> VesselI18n.tr("tv.selected_badge")
                                                    prog?.completed == true -> "✓"
                                                    else -> null
                                                },
                                                progressFraction = frac,
                                                width = 210.dp,
                                                aspectRatio = 16f / 9f,
                                                onClick = {
                                                    if (selectionMode) {
                                                        selectedEpKeys = if (isSel) selectedEpKeys - epKey(ep) else selectedEpKeys + epKey(ep)
                                                    } else {
                                                        handleEpisodeClick(ep)
                                                    }
                                                },
                                            )
                                        }
                                    }
                                    repeat(4 - rowEps.size) { Spacer(Modifier.weight(1f)) }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // FULL-SCREEN SOURCE PICKER OVERLAY
    sourcePickerEpisode?.let { ep ->
        if (d != null) {
            val savedPos = progressFor(ep)?.takeIf { !it.completed }?.positionMs ?: 0L
            TvStreamPickerOverlay(
                repo = repo,
                plugins = plugins,
                pluginId = pluginId,
                detail = d,
                episode = ep,
                rememberedPref = repo.getLastEpisodeSource(pluginId, nativeId, ep.streamId),
                onSelectStream = { sr, idx ->
                    val chosen = sr.streams.getOrNull(idx)
                    if (prefs.playback.rememberLastEpisodeSource && chosen != null) {
                        repo.saveLastEpisodeSource(pluginId, nativeId, ep.streamId, chosen, idx)
                    }
                    sourcePickerEpisode = null
                    onPlay(d, ep, sr, idx, savedPos)
                },
                onDismiss = { sourcePickerEpisode = null },
            )
        }
    }

    // INCLUDE CROSS-PLUGIN SOURCES OVERLAY
    if (showIncludeSources && d != null) {
        TvIncludeSourcesOverlay(
            repo = repo,
            pluginId = pluginId,
            detail = d,
            linkedSources = linkedSources,
            onLinkedChanged = { linkedSources = it },
            onDismiss = { showIncludeSources = false },
        )
    }

    // FIX MATCH (METADATA OVERRIDE) OVERLAY
    if (showFixMatch && d != null) {
        TvFixMatchOverlay(
            repo = repo,
            pluginId = pluginId,
            detail = d,
            onApplied = {
                showFixMatch = false
                scope.launch { loadAll() }
            },
            onDismiss = { showFixMatch = false },
        )
    }

    // EPISODE ACTION MENU MODAL
    episodeMenuTarget?.let { ep ->
        val menuFocus = remember { FocusRequester() }
        LaunchedEffect(ep.streamId) {
            delay(60)
            runCatching { menuFocus.requestFocus() }
        }
        val watched = progressFor(ep)?.completed == true
        TvModalDialog(onDismissRequest = { episodeMenuTarget = null }, maxWidth = 440.dp) {
            Text("S%02dE%02d · %s".format(ep.season, ep.episode, ep.title ?: VesselI18n.trf("tv.episode_n", "n" to ep.episode)), fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Color.White, maxLines = 2)
            TvPrimaryButton(
                label = VesselI18n.tr("tv.play_btn"),
                icon = Icons.Default.PlayArrow,
                modifier = Modifier.fillMaxWidth().focusRequester(menuFocus),
                onClick = {
                    episodeMenuTarget = null
                    handleEpisodeClick(ep)
                },
            )
            TvSecondaryButton(
                label = VesselI18n.tr("tv.select_source_all"),
                icon = Icons.AutoMirrored.Filled.List,
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    episodeMenuTarget = null
                    sourcePickerEpisode = ep
                },
            )
            TvSecondaryButton(
                label = if (watched) VesselI18n.tr("details.mark_unwatched") else VesselI18n.tr("details.mark_watched"),
                icon = if (watched) Icons.Default.RadioButtonUnchecked else Icons.Default.CheckCircle,
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    episodeMenuTarget = null
                    toggleWatched(ep)
                },
            )
            TvSecondaryButton(
                label = VesselI18n.tr("common.close"),
                icon = Icons.Default.Close,
                modifier = Modifier.fillMaxWidth(),
                onClick = { episodeMenuTarget = null },
            )
        }
    }

    // LIBRARY STATUS MODAL
    if (showStatusModal && d != null) {
        val statusFocus = remember { FocusRequester() }
        LaunchedEffect(Unit) {
            delay(60)
            runCatching { statusFocus.requestFocus() }
        }
        TvModalDialog(onDismissRequest = { showStatusModal = false }, maxWidth = 440.dp) {
            Text(VesselI18n.tr("tv.library_status_title"), fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color.White)
            val statuses = listOf(
                "watching" to VesselI18n.tr("library.watching"),
                "plan_to_watch" to VesselI18n.tr("library.plan_to_watch"),
                "completed" to VesselI18n.tr("library.completed"),
                "on_hold" to VesselI18n.tr("library.on_hold"),
                "dropped" to VesselI18n.tr("library.dropped"),
            )
            statuses.forEach { (key, lbl) ->
                TvModalToggleRow(
                    title = lbl,
                    checked = libraryStatus == key,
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
                                        status = key,
                                    ),
                                )
                                libraryStatus = key
                                if (key == "completed" && d.episodes.isNotEmpty()) {
                                    batchMark(d.episodes, true)
                                }
                                repo.refreshLibraryStats()
                                repo.notify("${d.title} · $lbl")
                            }
                            showStatusModal = false
                        }
                    },
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (libraryStatus != null) {
                    TvSecondaryButton(
                        label = VesselI18n.tr("tv.remove_from_list"),
                        modifier = Modifier.focusRequester(statusFocus),
                        onClick = {
                            scope.launch {
                                runCatching { repo.deleteLibraryItem(pluginId, nativeId) }
                                libraryStatus = null
                                repo.refreshLibraryStats()
                                showStatusModal = false
                            }
                        },
                    )
                }
                TvSecondaryButton(
                    label = VesselI18n.tr("common.close"),
                    modifier = if (libraryStatus == null) Modifier.focusRequester(statusFocus) else Modifier,
                    onClick = { showStatusModal = false },
                )
            }
        }
    }
}
