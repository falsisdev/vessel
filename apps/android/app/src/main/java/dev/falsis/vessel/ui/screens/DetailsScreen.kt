package dev.falsis.vessel.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsNone
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.CheckBoxOutlineBlank
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.DownloadDone
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Theaters
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material.icons.filled.ViewStream
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import dev.falsis.vessel.data.BatchMarkEpisodesPayload
import dev.falsis.vessel.data.DebridResolution
import dev.falsis.vessel.data.EnqueueDownloadPayload
import dev.falsis.vessel.data.Episode
import dev.falsis.vessel.data.EpisodeProgressBatchItem
import dev.falsis.vessel.data.LibraryItem
import dev.falsis.vessel.data.LinkedMediaSource
import dev.falsis.vessel.data.MediaDetail
import dev.falsis.vessel.data.MediaRef
import dev.falsis.vessel.data.MediaSummary
import dev.falsis.vessel.data.MetadataSearchHit
import dev.falsis.vessel.data.PlaybackProgress
import dev.falsis.vessel.data.PluginListEntry
import dev.falsis.vessel.data.ResolveDebridRequest
import dev.falsis.vessel.data.StreamCandidate
import dev.falsis.vessel.data.StreamResult
import dev.falsis.vessel.data.VesselRepository
import dev.falsis.vessel.ui.components.formatSizeBytes
import dev.falsis.vessel.ui.components.STREAM_FILTER_ALL
import dev.falsis.vessel.ui.components.StreamRepoFilterBar
import dev.falsis.vessel.ui.components.buildStreamRepoBadges
import dev.falsis.vessel.ui.components.filterStreamsByRepoBadge
import dev.falsis.vessel.ui.components.TrailerPlayerDialog
import dev.falsis.vessel.ui.components.VesselButton
import dev.falsis.vessel.ui.components.ChallengePromptBanner
import dev.falsis.vessel.ui.components.ParsedChallengeError
import dev.falsis.vessel.ui.components.VesselCompactIconButton
import dev.falsis.vessel.ui.components.parseChallengeRequiredError
import dev.falsis.vessel.ui.components.VesselFilterChip
import dev.falsis.vessel.ui.components.VesselOutlinedButton
import dev.falsis.vessel.ui.components.VesselOutlinedTextField
import dev.falsis.vessel.ui.components.VesselTextButton
import dev.falsis.vessel.ui.components.rememberSafeFocusRequester
import dev.falsis.vessel.ui.components.safeFocusRequester
import dev.falsis.vessel.ui.components.vesselDpadInputEscape
import dev.falsis.vessel.ui.components.vesselDpadLongPress
import dev.falsis.vessel.ui.components.vesselFocusBorder
import dev.falsis.vessel.ui.i18n.VesselI18n
import dev.falsis.vessel.ui.isLiveMediaIdentifier
import dev.falsis.vessel.ui.isLiveTvPlugin
import dev.falsis.vessel.ui.theme.LocalIsTvDevice
import dev.falsis.vessel.ui.theme.LocalVesselPalette
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

private data class PendingUncachedAction(
    val detail: MediaDetail,
    val episode: Episode,
    val streamResult: StreamResult,
    val index: Int,
    val savedPosMs: Long,
    val candidate: StreamCandidate,
    val resolution: DebridResolution,
    val isDownload: Boolean,
)

private fun isTorrentCandidate(cand: StreamCandidate): Boolean =
    cand.kind.equals("torrent", ignoreCase = true) ||
        cand.torrent != null ||
        cand.url.startsWith("magnet:", ignoreCase = true)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
fun DetailsScreen(
    repo: VesselRepository,
    pluginId: String,
    nativeId: String,
    isActive: Boolean = true,
    onBack: () -> Unit,
    onOpenDebridSettings: () -> Unit = {},
    onOpenPluginStore: () -> Unit = {},
    onPlayStream: (detail: MediaDetail, episode: Episode, streams: StreamResult?, selectedIdx: Int, resumePosMs: Long) -> Unit,
    onPlayLiveReplace: ((detail: MediaDetail, episode: Episode, streams: StreamResult, selectedIdx: Int) -> Unit)? = null,
) {
    val palette = LocalVesselPalette.current
    val isTv = LocalIsTvDevice.current
    val localContext = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    val plugins by repo.plugins.collectAsState()
    val prefs by repo.uiPreferences.collectAsState()
    val engineInfo by repo.engineInfo.collectAsState()
    val episodeSubscriptions by repo.episodeSubscriptions.collectAsState()
    val isSubscribedNewEp = remember(episodeSubscriptions, pluginId, nativeId) {
        episodeSubscriptions.any { it.enabled && it.pluginId == pluginId && it.nativeId == nativeId }
    }
    var longPressedEpisode by remember { mutableStateOf<Episode?>(null) }
    val activePlugin = remember(plugins, pluginId) { plugins.firstOrNull { it.manifest.id == pluginId } }

    var loading by remember { mutableStateOf(true) }
    var detail by remember { mutableStateOf<MediaDetail?>(null) }
    var detailChallenge by remember { mutableStateOf<ParsedChallengeError?>(null) }
    var streamChallenge by remember { mutableStateOf<ParsedChallengeError?>(null) }
    var progressList by remember { mutableStateOf<List<PlaybackProgress>>(emptyList()) }
    var currentLibraryStatus by remember { mutableStateOf<String?>(null) }
    var selectedSeason by remember { mutableIntStateOf(1) }
    var expandSynopsis by remember { mutableStateOf(false) }
    var showFixMatch by remember { mutableStateOf(false) }
    var showStatusMenu by remember { mutableStateOf(false) }
    var showIncludeSources by remember { mutableStateOf(false) }
    var showTrailerDialog by remember { mutableStateOf(false) }
    var selectionMode by remember { mutableStateOf(false) }
    var selectedEpisodeKeys by remember { mutableStateOf<Set<String>>(emptySet()) }
    var lastSelectedEpKey by remember { mutableStateOf<String?>(null) }
    var batchMarking by remember { mutableStateOf(false) }
    var linkedSources by remember { mutableStateOf<List<LinkedMediaSource>>(emptyList()) }
    var completedDownloads by remember { mutableStateOf<List<dev.falsis.vessel.data.StoredDownload>>(emptyList()) }
    var isOfflineMode by remember { mutableStateOf(false) }
    var offlineOnlyFilter by remember { mutableStateOf(false) }
    var downloadedMenuTarget by remember { mutableStateOf<Pair<Episode, dev.falsis.vessel.data.StoredDownload>?>(null) }
    val context = androidx.compose.ui.platform.LocalContext.current

    suspend fun refreshCompletedDownloads() {
        completedDownloads = runCatching {
            repo.listDownloads().filter {
                it.status == "completed" && it.pluginId == pluginId && it.nativeId == nativeId
            }
        }.getOrDefault(emptyList())
    }

    fun downloadedForEpisode(ep: Episode): dev.falsis.vessel.data.StoredDownload? {
        if (completedDownloads.isEmpty()) return null
        val isMovie = detail?.type == "movie"
        if (isMovie) return completedDownloads.firstOrNull()
        return completedDownloads.firstOrNull {
            (it.season ?: 1) == ep.season && (it.episode ?: 1) == ep.episode
        }
    }

    fun playLocalDownload(ep: Episode, dl: dev.falsis.vessel.data.StoredDownload) {
        val d = detail ?: return
        scope.launch {
            runCatching { repo.prepareLocalDownloadPlayback(dl.id) }
                .onSuccess { bundle ->
                    val savedPos = progressList
                        .firstOrNull { it.season == ep.season && it.episode == ep.episode }
                        ?.takeIf { !it.completed }
                        ?.positionMs ?: 0L
                    val sr = StreamResult(
                        streams = listOf(
                            StreamCandidate(
                                label = dl.streamLabel ?: VesselI18n.tr("downloads.offline_badge", "Offline"),
                                url = bundle.url,
                                kind = bundle.kind,
                                subtitles = bundle.subtitles,
                            ),
                        ),
                        subtitles = bundle.subtitles,
                    )
                    onPlayStream(d, ep, sr, 0, savedPos)
                }
                .onFailure { err -> repo.notifyError(err, "Failed to open offline download") }
        }
    }

    var activeEpisodeForSources by remember { mutableStateOf<Episode?>(null) }
    var loadingStreams by remember { mutableStateOf(false) }
    var resolvedStreamResult by remember { mutableStateOf<StreamResult?>(null) }
    var reviewCandidates by remember { mutableStateOf<List<dev.falsis.vessel.data.CrossSourceMatch>>(emptyList()) }
    var activeStreamsReqId by remember { mutableStateOf<String?>(null) }
    var startStreamsJob by remember { mutableStateOf<Job?>(null) }
    var includeDiscoveryJob by remember { mutableStateOf<Job?>(null) }
    var includeDiscoveryGen by remember { mutableIntStateOf(0) }
    var streamsCompletedCount by remember { mutableIntStateOf(0) }
    var streamsTotalCount by remember { mutableIntStateOf(0) }
    var selectedStreamFilter by remember { mutableStateOf(STREAM_FILTER_ALL) }
    var quickStartingStreamId by remember { mutableStateOf<String?>(null) }
    var resolvingTorrent by remember { mutableStateOf(false) }
    var uncachedPrompt by remember { mutableStateOf<PendingUncachedAction?>(null) }
    var showNoDebridDialog by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        onDispose {
            val prevReqId = activeStreamsReqId
            activeStreamsReqId = null
            startStreamsJob?.cancel()
            startStreamsJob = null
            prevReqId?.let { repo.cancelStreams(it) }
            includeDiscoveryJob?.cancel()
            includeDiscoveryJob = null
        }
    }

    suspend fun loadAll() {
        loading = true
        refreshCompletedDownloads()
        val offlineNow = isDeviceOffline(context)
        val isVirtual = pluginId == "vessel.metadata"
        if (!isVirtual && offlineNow) {
            val off = repo.getOfflineMediaDetail(pluginId, nativeId)
            if (off != null) {
                detail = off
                isOfflineMode = true
                detailChallenge = null
                val seasons = off.episodes.map { it.season }.distinct().sorted()
                if (seasons.isNotEmpty() && selectedSeason !in seasons) {
                    selectedSeason = seasons.first()
                }
                progressList = runCatching { repo.listMediaWatchProgress(pluginId, nativeId) }.getOrDefault(emptyList())
                currentLibraryStatus = runCatching {
                    repo.listLibrary().firstOrNull { it.media.pluginId == pluginId && it.media.nativeId == nativeId }?.status
                }.getOrNull()
                loading = false
                return
            }
        }
        runCatching {
            val loaded = if (isVirtual) {
                repo.getVirtualMetadataDetail(nativeId)
            } else {
                repo.getDetails(pluginId, nativeId)
            }
            isOfflineMode = false
            val isLiveRedirect = !isVirtual && isLiveMediaIdentifier(
                mediaType = loaded.type,
                pluginId = pluginId,
                streamId = loaded.episodes.firstOrNull()?.streamId,
                nativeId = nativeId,
                plugin = activePlugin,
            )
            if (isLiveRedirect) {
                val ep = loaded.episodes.firstOrNull() ?: Episode(
                    streamId = nativeId,
                    season = 1,
                    episode = 1,
                    title = loaded.title,
                    thumbnail = loaded.poster,
                )
                val sr = repo.getStreams(pluginId, ep.streamId)
                if (sr.streams.isEmpty()) {
                    repo.notify(VesselI18n.tr("details.no_streams"))
                    onBack()
                } else {
                    val preferredIdx = repo.getPreferredLiveStreamIndex(pluginId, loaded.nativeId, ep.streamId, sr.streams)
                    if (onPlayLiveReplace != null) {
                        onPlayLiveReplace(loaded.copy(type = "live"), ep, sr, preferredIdx)
                    } else {
                        onPlayStream(loaded.copy(type = "live"), ep, sr, preferredIdx, 0L)
                    }
                }
                return@runCatching
            }
            detail = loaded
            detailChallenge = null
            linkedSources = if (isVirtual) emptyList() else runCatching { repo.getLinkedSources(pluginId, nativeId) }.getOrDefault(emptyList())
            val seasons = loaded.episodes.map { it.season }.distinct().sorted()
            if (seasons.isNotEmpty() && selectedSeason !in seasons) {
                selectedSeason = seasons.first()
            }
            progressList = repo.listMediaWatchProgress(pluginId, nativeId)
            currentLibraryStatus = repo.listLibrary()
                .firstOrNull { it.media.pluginId == pluginId && it.media.nativeId == nativeId }
                ?.status
            runCatching { repo.listEpisodeSubscriptions() }
        }.onFailure { err ->
            val off = if (pluginId != "vessel.metadata") repo.getOfflineMediaDetail(pluginId, nativeId) else null
            if (off != null) {
                detail = off
                isOfflineMode = true
                detailChallenge = null
                val seasons = off.episodes.map { it.season }.distinct().sorted()
                if (seasons.isNotEmpty() && selectedSeason !in seasons) {
                    selectedSeason = seasons.first()
                }
                progressList = runCatching { repo.listMediaWatchProgress(pluginId, nativeId) }.getOrDefault(emptyList())
            } else {
                val parsed = parseChallengeRequiredError(err.message ?: err.toString())
                if (parsed != null) {
                    detailChallenge = parsed
                } else {
                    repo.notifyError(err, "Failed to load details")
                }
            }
        }
        loading = false
    }

    LaunchedEffect(pluginId, nativeId) { loadAll() }

    LaunchedEffect(pluginId, nativeId) {
        repo.downloadsChanged.collect { refreshCompletedDownloads() }
    }

    LaunchedEffect(pluginId, nativeId) {
        repo.metadataEnriched.collect { ev ->
            if (ev.pluginId == pluginId && ev.nativeId == nativeId) {
                detail = ev.detail
            }
        }
    }

    fun epSelKey(ep: Episode): String = "${ep.season}:${ep.episode}:${ep.streamId}"

    fun progressFor(ep: Episode): PlaybackProgress? =
        progressList.firstOrNull { it.season == ep.season && it.episode == ep.episode }

    fun toggleEpisodeSelection(ep: Episode) {
        val k = epSelKey(ep)
        val next = selectedEpisodeKeys.toMutableSet()
        if (k in next) {
            next.remove(k)
        } else {
            next.add(k)
            lastSelectedEpKey = k
        }
        selectedEpisodeKeys = next
    }

    fun enterSelectionWithEpisode(ep: Episode) {
        val k = epSelKey(ep)
        selectionMode = true
        selectedEpisodeKeys = selectedEpisodeKeys + k
        lastSelectedEpKey = k
    }

    fun markEpisodesBatch(episodes: List<Episode>, completed: Boolean) {
        val d = detail ?: return
        if (episodes.isEmpty() || batchMarking) return
        batchMarking = true
        scope.launch {
            runCatching {
                repo.batchMarkEpisodesWatched(
                    BatchMarkEpisodesPayload(
                        pluginId = pluginId,
                        nativeId = nativeId,
                        title = d.title,
                        posterUrl = d.poster,
                        backdropUrl = d.backdrop,
                        episodes = episodes.map { ep ->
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
                progressList = repo.listMediaWatchProgress(pluginId, nativeId)
                repo.refreshLibraryStats()
                repo.refreshContinueWatching()
            }.onSuccess {
                selectionMode = false
                selectedEpisodeKeys = emptySet()
                repo.notify(
                    if (completed) {
                        "${episodes.size} bölüm izlendi olarak işaretlendi"
                    } else {
                        "${episodes.size} bölüm izlenmedi olarak işaretlendi"
                    },
                )
            }.onFailure { err ->
                repo.notifyError(err, VesselI18n.tr("details.episodes_update_failed"))
            }
            batchMarking = false
        }
    }

    suspend fun resolveAndLaunchCandidate(
        d: MediaDetail,
        ep: Episode,
        sr: StreamResult,
        idx: Int,
        savedPos: Long,
        allowUncachedQueue: Boolean = false,
    ) {
        val cand = sr.streams.getOrNull(idx) ?: return
        // Open PlayerScreen immediately for both direct and torrent candidates;
        // PlayerScreen handles Debrid/P2P resolution and shows live peer pre-buffering status.
        if (!allowUncachedQueue) {
            activeEpisodeForSources = null
            onPlayStream(d, ep, sr, idx, savedPos)
            return
        }
        resolvingTorrent = true
        try {
            val res = repo.resolveTorrentCandidate(
                ResolveDebridRequest(
                    url = cand.url,
                    torrent = cand.torrent,
                    preferredTarget = cand.debridCache?.takeIf { it.state == "cached" }?.target,
                    allowUncachedQueue = allowUncachedQueue,
                    season = if (d.type == "movie") null else ep.season,
                    episode = if (d.type == "movie") null else ep.episode,
                ),
            )
            when (res.status) {
                "ready" -> {
                    val resolvedUrl = res.url ?: run {
                        repo.notify("Debrid returned an empty URL")
                        return
                    }
                    val updatedStreams = sr.streams.mapIndexed { i, item ->
                        if (i == idx) {
                            item.copy(
                                url = resolvedUrl,
                                kind = "auto",
                                headers = res.headers,
                                flags = if (res.headers.isNotEmpty()) (item.flags + "requires_proxy").distinct() else item.flags,
                            )
                        } else {
                            item
                        }
                    }
                    activeEpisodeForSources = null
                    onPlayStream(d, ep, sr.copy(streams = updatedStreams), idx, savedPos)
                }
                "needs_confirmation" -> {
                    if (allowUncachedQueue) {
                        val pct = res.progressPct?.toInt() ?: 0
                        repo.notify("${res.providerLabel ?: "Debrid"}: ${res.cloudStatus ?: "queued"} ($pct%)")
                    } else {
                        uncachedPrompt = PendingUncachedAction(
                            detail = d,
                            episode = ep,
                            streamResult = sr,
                            index = idx,
                            savedPosMs = savedPos,
                            candidate = cand,
                            resolution = res,
                            isDownload = false,
                        )
                    }
                }
                "no_provider_configured" -> showNoDebridDialog = true
                else -> repo.notify(res.message ?: "Failed to resolve torrent")
            }
        } catch (err: Throwable) {
            repo.notifyError(err, "Failed to resolve torrent")
        } finally {
            resolvingTorrent = false
        }
    }

    suspend fun resolveAndDownloadCandidate(
        d: MediaDetail,
        ep: Episode,
        sr: StreamResult,
        idx: Int,
        allowUncachedQueue: Boolean = false,
    ) {
        val cand = sr.streams.getOrNull(idx) ?: return
        var targetUrl = cand.url
        var targetHeaders = cand.headers
        val targetKind = if (cand.kind.equals("hls", ignoreCase = true) || cand.url.contains(".m3u8", ignoreCase = true)) "hls" else "direct"
        if (isTorrentCandidate(cand)) {
            // Pass magnet/torrent directly to engine's `enqueue_download`, which uses Debrid if
            // configured or opens an independent P2P download session that survives playback changes.
            resolvingTorrent = true
            try {
                repo.notify("Torrent indirme başlatılıyor…")
                repo.enqueueDownload(
                    EnqueueDownloadPayload(
                        pluginId = pluginId,
                        nativeId = nativeId,
                        title = d.title,
                        season = if (d.type == "movie") null else ep.season,
                        episode = if (d.type == "movie") null else ep.episode,
                        streamLabel = cand.label,
                        kind = "direct",
                        sourceUrl = cand.url,
                        headers = cand.headers,
                        subtitles = cand.subtitles + sr.subtitles,
                    ),
                )
                repo.notify("${VesselI18n.tr("details.download_episode")}: ${cand.label}")
            } catch (err: Throwable) {
                repo.notifyError(err, "Torrent indirilemedi")
            } finally {
                resolvingTorrent = false
            }
            return
        }

        runCatching {
            repo.enqueueDownload(
                EnqueueDownloadPayload(
                    pluginId = pluginId,
                    nativeId = nativeId,
                    title = d.title,
                    season = if (d.type == "movie") null else ep.season,
                    episode = if (d.type == "movie") null else ep.episode,
                    streamLabel = cand.label,
                    kind = targetKind,
                    sourceUrl = targetUrl,
                    headers = targetHeaders,
                    subtitles = cand.subtitles + sr.subtitles,
                ),
            )
        }.onSuccess {
            repo.notify("${VesselI18n.tr("details.download_episode")}: ${cand.label}")
        }.onFailure {
            repo.notifyError(it, "Download failed")
        }
    }

    fun closeEpisodeSources() {
        val prevReqId = activeStreamsReqId
        activeStreamsReqId = null
        startStreamsJob?.cancel()
        startStreamsJob = null
        prevReqId?.let { repo.cancelStreams(it) }
        streamChallenge = null
        activeEpisodeForSources = null
        resolvedStreamResult = null
        reviewCandidates = emptyList()
        loadingStreams = false
        streamsCompletedCount = 0
        streamsTotalCount = 0
        selectedStreamFilter = STREAM_FILTER_ALL
    }

    LaunchedEffect(activeStreamsReqId) {
        val reqId = activeStreamsReqId ?: return@LaunchedEffect
        repo.streamEvents.collect { ev ->
            if (!isActive || activeStreamsReqId != reqId) return@collect
            if (ev.requestId != reqId) return@collect
            if (ev.reviewCandidates.isNotEmpty()) {
                val merged = reviewCandidates.toMutableList()
                for (c in ev.reviewCandidates) {
                    if (merged.none { it.pluginId == c.pluginId && it.nativeId == c.nativeId }) {
                        merged.add(c)
                    }
                }
                reviewCandidates = merged.sortedByDescending { it.score }
            }
            if (ev.done) {
                streamsCompletedCount = ev.totalCount
                streamsTotalCount = ev.totalCount
                loadingStreams = false
                val curSr = resolvedStreamResult
                if (curSr != null && curSr.streams.any(::isTorrentCandidate)) {
                    scope.launch {
                        runCatching { repo.probeTorrentCache(curSr.streams) }
                            .onSuccess { probed ->
                                if (activeStreamsReqId == reqId) {
                                    resolvedStreamResult = (resolvedStreamResult ?: curSr).copy(streams = probed)
                                }
                            }
                    }
                }
            } else {
                streamsCompletedCount = ev.completedCount
                streamsTotalCount = ev.totalCount
                if (ev.streams.isNotEmpty() || ev.subtitles.isNotEmpty() || ev.skipSegments.isNotEmpty()) {
                    val prev = resolvedStreamResult ?: StreamResult()
                    val existingKeys = prev.streams.mapTo(HashSet(prev.streams.size)) { "${it.pluginId}:${it.url}:${it.label}" }
                    val newStreams = ev.streams.filter { existingKeys.add("${it.pluginId}:${it.url}:${it.label}") }
                    resolvedStreamResult = StreamResult(
                        streams = prev.streams + newStreams,
                        subtitles = prev.subtitles + ev.subtitles,
                        skipSegments = prev.skipSegments + ev.skipSegments,
                    )
                }
            }
        }
    }

    fun openEpisodeSources(ep: Episode) {
        activeStreamsReqId?.let { repo.cancelStreams(it) }
        startStreamsJob?.cancel()
        activeEpisodeForSources = ep
        resolvedStreamResult = StreamResult()
        reviewCandidates = emptyList()
        loadingStreams = true
        streamsCompletedCount = 0
        streamsTotalCount = 0
        selectedStreamFilter = STREAM_FILTER_ALL
        activeStreamsReqId = null
        streamChallenge = null
        startStreamsJob = scope.launch {
            try {
                val reqId = repo.startStreamsWithLinked(
                    pluginId = pluginId,
                    nativeId = nativeId,
                    episodeId = ep.streamId,
                    season = ep.season,
                    episode = ep.episode,
                    absoluteEpisode = ep.absoluteEpisode,
                    isMovie = detail?.type == "movie",
                    externalIds = detail?.externalIds,
                )
                if (isActive && activeEpisodeForSources?.streamId == ep.streamId) {
                    activeStreamsReqId = reqId
                } else {
                    repo.cancelStreams(reqId)
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (err: Throwable) {
                if (!isActive || activeEpisodeForSources?.streamId != ep.streamId) return@launch
                loadingStreams = false
                val parsed = parseChallengeRequiredError(err.message ?: err.toString())
                if (parsed != null) {
                    streamChallenge = parsed
                } else {
                    repo.notifyError(err, "Failed to resolve streams")
                }
            }
        }
    }

    fun handleEpisodePlayClick(ep: Episode) {
        val d = detail ?: return
        val localDl = downloadedForEpisode(ep)
        if (localDl != null) {
            playLocalDownload(ep, localDl)
            return
        }
        if (isOfflineMode) {
            repo.notify(VesselI18n.tr("downloads.not_downloaded_offline", "This episode is not downloaded for offline playback"))
            return
        }
        if (prefs.playback.clickBehavior == "always_ask_source") {
            openEpisodeSources(ep)
            return
        }
        // CloudStream-style instant-open: open PlayerScreen immediately without waiting for stream search!
        val savedPos = progressFor(ep)?.takeIf { !it.completed }?.positionMs ?: 0L
        onPlayStream(d, ep, null, 0, savedPos)
    }

    fun toggleEpisodeWatched(ep: Episode) {
        val d = detail ?: return
        val existing = progressFor(ep)
        val markCompleted = existing?.completed != true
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
                progressList = repo.listMediaWatchProgress(pluginId, nativeId)
            }
        }
    }

    if (loading) {
        Box(modifier = Modifier.fillMaxSize().background(palette.bgBase), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }

    val d = detail ?: run {
        Box(modifier = Modifier.fillMaxSize().background(palette.bgBase), contentAlignment = Alignment.Center) {
            val ch = detailChallenge
            if (ch != null) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(24.dp),
                ) {
                    ChallengePromptBanner(
                        challenge = ch,
                        repo = repo,
                        onVerified = { scope.launch { loadAll() } },
                    )
                    VesselButton(onClick = onBack) { Text(VesselI18n.tr("common.back")) }
                }
            } else {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(VesselI18n.tr("common.empty"))
                    VesselButton(onClick = onBack) { Text(VesselI18n.tr("common.back")) }
                }
            }
        }
        return
    }

    val seasons = d.episodes.map { it.season }.distinct().sorted()
    val seasonFilteredEpisodes = if (seasons.size > 1) {
        d.episodes.filter { it.season == selectedSeason }
    } else {
        d.episodes
    }
    val filteredEpisodes = if (isOfflineMode && offlineOnlyFilter) {
        seasonFilteredEpisodes.filter { downloadedForEpisode(it) != null }
    } else {
        seasonFilteredEpisodes
    }
    val resumeCandidateEp = d.episodes.firstOrNull { ep ->
        val p = progressFor(ep)
        p != null && !p.completed && p.positionMs > 0
    } ?: d.episodes.firstOrNull { ep ->
        progressFor(ep)?.completed != true
    } ?: d.episodes.firstOrNull()

    val watchButtonFocus = rememberSafeFocusRequester()
    val sourcesTriggerFocus = rememberSafeFocusRequester()
    val includeSourcesTriggerFocus = rememberSafeFocusRequester()
    val firstLayoutFocus = rememberSafeFocusRequester()
    val firstSeasonFocus = rememberSafeFocusRequester()
    var lastOverlayKind by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(isTv, isActive, loading, d.nativeId, resumeCandidateEp?.streamId) {
        if (isTv && isActive && !loading && resumeCandidateEp != null) {
            delay(80)
            watchButtonFocus.requestFocusSafely()
        }
    }

    val hasFullscreenOverlay = activeEpisodeForSources != null || showIncludeSources
    var prevHasFullscreenOverlay by remember { mutableStateOf(false) }
    LaunchedEffect(activeEpisodeForSources, showIncludeSources) {
        when {
            activeEpisodeForSources != null -> lastOverlayKind = "sources"
            showIncludeSources -> lastOverlayKind = "include"
        }
        if (prevHasFullscreenOverlay && !hasFullscreenOverlay && isTv) {
            delay(60)
            val restored = when (lastOverlayKind) {
                "sources" -> sourcesTriggerFocus.requestFocusSafely()
                "include" -> sourcesTriggerFocus.requestFocusSafely()
                else -> false
            }
            if (!restored) {
                watchButtonFocus.requestFocusSafely()
            }
        }
        prevHasFullscreenOverlay = hasFullscreenOverlay
    }
    Box(modifier = Modifier.fillMaxSize()) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.bgBase)
            .focusProperties { canFocus = !hasFullscreenOverlay },
        contentPadding = PaddingValues(bottom = 32.dp),
    ) {
        // Hero Backdrop Header + Poster
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(320.dp)
                    .background(palette.bgSurface),
            ) {
                if (prefs.details.showBackdrop && !(d.backdrop ?: d.poster).isNullOrBlank()) {
                    AsyncImage(
                        model = d.backdrop ?: d.poster,
                        contentDescription = d.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                0.0f to Color.Black.copy(alpha = 0.45f),
                                0.55f to palette.bgBase.copy(alpha = 0.72f),
                                1.0f to palette.bgBase,
                            ),
                        ),
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .windowInsetsPadding(WindowInsets.statusBarsIgnoringVisibility.union(WindowInsets.displayCutout))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    VesselCompactIconButton(
                        onClick = onBack,
                        size = 34.dp,
                        containerColor = Color.Black.copy(alpha = 0.45f),
                        borderColor = Color.White.copy(alpha = 0.16f),
                        modifier = if (resumeCandidateEp != null) {
                            Modifier.focusProperties { down = watchButtonFocus.orDefault() }
                        } else {
                            Modifier
                        },
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = VesselI18n.tr("common.back"),
                            tint = Color.White,
                            modifier = Modifier.size(18.dp),
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        if (isOfflineMode) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = palette.bgElevated.copy(alpha = 0.88f),
                                border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.55f)),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                ) {
                                    Icon(
                                        Icons.Default.CloudOff,
                                        contentDescription = null,
                                        tint = palette.accent,
                                        modifier = Modifier.size(13.dp),
                                    )
                                    Text(
                                        text = VesselI18n.tr("downloads.offline_badge", "Offline"),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = palette.accent,
                                    )
                                }
                            }
                        }
                        if (d.type != "movie") {
                            VesselCompactIconButton(
                                onClick = {
                                    scope.launch {
                                        val latestEp = d.episodes.maxWithOrNull(compareBy<Episode>({ it.season }, { it.episode }))
                                        val sub = dev.falsis.vessel.data.EpisodeSubscription(
                                            pluginId = pluginId,
                                            nativeId = nativeId,
                                            title = d.title,
                                            posterUrl = d.poster,
                                            knownEpisodeCount = d.episodes.size,
                                            lastSeason = latestEp?.season ?: 1,
                                            lastEpisode = latestEp?.episode ?: 0,
                                        )
                                        val on = repo.toggleEpisodeSubscription(sub)
                                        repo.notify(
                                            if (on) VesselI18n.tr("notifications.subscribed", "New episode alerts enabled")
                                            else VesselI18n.tr("notifications.unsubscribed", "New episode alerts disabled"),
                                        )
                                    }
                                },
                                size = 34.dp,
                                containerColor = if (isSubscribedNewEp) palette.accent.copy(alpha = 0.25f) else Color.Black.copy(alpha = 0.45f),
                                borderColor = if (isSubscribedNewEp) palette.accent.copy(alpha = 0.7f) else Color.White.copy(alpha = 0.16f),
                                modifier = if (resumeCandidateEp != null) {
                                    Modifier.focusProperties { down = watchButtonFocus.orDefault() }
                                } else {
                                    Modifier
                                },
                            ) {
                                Icon(
                                    imageVector = if (isSubscribedNewEp) Icons.Default.Notifications else Icons.Default.NotificationsNone,
                                    contentDescription = VesselI18n.tr("notifications.new_episode_bell", "New episode notifications"),
                                    tint = if (isSubscribedNewEp) palette.accent else Color.White,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }

                        VesselCompactIconButton(
                            onClick = { showFixMatch = true },
                            size = 34.dp,
                            containerColor = Color.Black.copy(alpha = 0.45f),
                            borderColor = Color.White.copy(alpha = 0.16f),
                            modifier = if (resumeCandidateEp != null) {
                                Modifier.focusProperties { down = watchButtonFocus.orDefault() }
                            } else {
                                Modifier
                            },
                        ) {
                            Icon(
                                Icons.Default.Edit,
                                contentDescription = VesselI18n.tr("details.fix_match"),
                                tint = Color.White,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 18.dp),
                    verticalAlignment = Alignment.Bottom,
                ) {
                    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        val detailLogoUrl = d.logo?.takeIf { it.isNotBlank() }
                        var detailLogoFailed by remember(detailLogoUrl) { mutableStateOf(false) }
                        if (detailLogoUrl != null && !detailLogoFailed) {
                            AsyncImage(
                                model = detailLogoUrl,
                                contentDescription = d.title,
                                contentScale = ContentScale.Fit,
                                alignment = Alignment.BottomStart,
                                onError = { detailLogoFailed = true },
                                modifier = Modifier
                                    .fillMaxWidth(0.78f)
                                    .heightIn(max = 104.dp),
                            )
                        } else {
                            Text(
                                text = d.title,
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            d.year?.let { Text("$it", color = palette.textMuted, style = MaterialTheme.typography.labelMedium) }
                            d.rating?.takeIf { it > 0f }?.let { score ->
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Icon(Icons.Default.Star, contentDescription = null, tint = palette.warning, modifier = Modifier.size(14.dp))
                                    Text(String.format("%.1f", score), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                }
                            }
                            d.status?.takeIf { it.isNotBlank() }?.let { st ->
                                Surface(color = palette.bgElevated, shape = RoundedCornerShape(6.dp)) {
                                    Text(st, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                                }
                            }
                        }
                        if (d.genres.isNotEmpty()) {
                            Text(
                                text = d.genres.take(3).joinToString(" · "),
                                color = palette.textMuted,
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        val overallPct = remember(d.episodes, progressList) {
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
                        if (overallPct > 0) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(5.dp)
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(Color.White.copy(alpha = 0.16f)),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(overallPct / 100f)
                                            .fillMaxHeight()
                                            .background(palette.accent),
                                    )
                                }
                                Text(
                                    text = "%$overallPct izlendi",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textMuted,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                    }
                }
            }
        }

        // Actions Row (Watch/Resume + Source Picker + Library Status + Fix Match)
        val downFromHeroTarget = when {
            d.episodes.size > 1 -> firstLayoutFocus
            seasons.size > 1 -> firstSeasonFocus
            else -> null
        }
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (resumeCandidateEp != null) {
                    val saved = progressFor(resumeCandidateEp)
                    val isBusy = quickStartingStreamId == resumeCandidateEp.streamId
                    VesselButton(
                        enabled = !isBusy,
                        onClick = { handleEpisodePlayClick(resumeCandidateEp) },
                        modifier = Modifier
                            .safeFocusRequester(watchButtonFocus)
                            .then(
                                if (downFromHeroTarget != null) {
                                    Modifier.focusProperties { down = downFromHeroTarget.orDefault() }
                                } else {
                                    Modifier
                                },
                            ),
                    ) {
                        if (isBusy) {
                            CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp, color = palette.bgBase)
                        } else {
                            Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                        }
                        Spacer(Modifier.width(4.dp))
                        Text(
                            if (saved != null && saved.positionMs > 0 && !saved.completed) {
                                VesselI18n.tr("details.resume")
                            } else {
                                VesselI18n.tr("details.watch")
                            },
                        )
                    }
                    VesselOutlinedButton(
                        onClick = { openEpisodeSources(resumeCandidateEp) },
                        modifier = Modifier
                            .safeFocusRequester(sourcesTriggerFocus)
                            .then(
                                if (downFromHeroTarget != null) {
                                    Modifier.focusProperties { down = downFromHeroTarget.orDefault() }
                                } else {
                                    Modifier
                                },
                            ),
                    ) {
                        Icon(Icons.AutoMirrored.Filled.List, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(VesselI18n.tr("details.sources"))
                    }
                }

                if (!d.trailerUrl.isNullOrBlank()) {
                    VesselOutlinedButton(
                        onClick = { showTrailerDialog = true },
                        modifier = if (downFromHeroTarget != null) {
                            Modifier.focusProperties { down = downFromHeroTarget.orDefault() }
                        } else {
                            Modifier
                        },
                    ) {
                        Icon(Icons.Default.Theaters, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(VesselI18n.tr("details.trailer"))
                    }
                }

                Box {
                    VesselOutlinedButton(
                        onClick = { showStatusMenu = true },
                        modifier = if (downFromHeroTarget != null) {
                            Modifier.focusProperties { down = downFromHeroTarget.orDefault() }
                        } else {
                            Modifier
                        },
                    ) {
                        Icon(Icons.Default.Bookmark, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(
                            currentLibraryStatus?.let { VesselI18n.tr("library.$it") }
                                ?: VesselI18n.tr("details.library_status"),
                        )
                    }
                    DropdownMenu(expanded = showStatusMenu, onDismissRequest = { showStatusMenu = false }) {
                        listOf("watching", "plan_to_watch", "completed", "on_hold", "dropped").forEach { status ->
                            DropdownMenuItem(
                                text = { Text(VesselI18n.tr("library.$status")) },
                                onClick = {
                                    showStatusMenu = false
                                    scope.launch {
                                        repo.upsertLibrary(
                                            LibraryItem(
                                                media = MediaRef(pluginId, nativeId),
                                                mediaType = d.type,
                                                isAnime = d.isAnime,
                                                title = d.title,
                                                posterUrl = d.poster,
                                                year = d.year,
                                                status = status,
                                            ),
                                        )
                                        currentLibraryStatus = status
                                        if (status == "completed") {
                                            if (d.episodes.isNotEmpty()) {
                                                repo.batchMarkEpisodesWatched(
                                                    BatchMarkEpisodesPayload(
                                                        pluginId = pluginId,
                                                        nativeId = nativeId,
                                                        title = d.title,
                                                        posterUrl = d.poster,
                                                        backdropUrl = d.backdrop,
                                                        episodes = d.episodes.map { ep ->
                                                            EpisodeProgressBatchItem(
                                                                streamId = ep.streamId,
                                                                season = ep.season,
                                                                episode = ep.episode,
                                                                absoluteEpisode = ep.absoluteEpisode,
                                                                episodeTitle = ep.title,
                                                            )
                                                        },
                                                        completed = true,
                                                    ),
                                                )
                                            }
                                            progressList = repo.listMediaWatchProgress(pluginId, nativeId)
                                        }
                                        repo.refreshLibraryStats()
                                        repo.refreshContinueWatching()
                                        repo.notify("${d.title} · ${VesselI18n.tr("library.$status")}")
                                    }
                                },
                            )
                        }
                        if (currentLibraryStatus != null) {
                            DropdownMenuItem(
                                text = { Text(VesselI18n.tr("library.remove_item"), color = palette.danger) },
                                onClick = {
                                    showStatusMenu = false
                                    scope.launch {
                                        repo.deleteLibraryItem(pluginId, nativeId)
                                        currentLibraryStatus = null
                                    }
                                },
                            )
                        }
                    }
                }
            }
        }

        // External IDs Badges (matching Desktop DetailsView)
        val extBadges = buildList {
            d.externalIds.tmdb?.let { add("TMDB:$it") }
            d.externalIds.imdb?.let { add(it) }
            d.externalIds.simkl?.let { add("Simkl:$it") }
            d.externalIds.anilist?.let { add("AniList:$it") }
            d.externalIds.mal?.let { add("MAL:$it") }
            d.externalIds.kitsu?.let { add("Kitsu:$it") }
        }
        if (extBadges.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    extBadges.forEach { badge ->
                        Surface(color = palette.bgSurface, shape = RoundedCornerShape(6.dp)) {
                            Text(
                                text = badge,
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textMuted,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            )
                        }
                    }
                }
            }
        }

        // Synopsis (tap to expand/collapse with smooth height animation)
        d.synopsis?.takeIf { it.isNotBlank() }?.let { syn ->
            item {
                Text(
                    text = syn,
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textMuted,
                    maxLines = if (expandSynopsis) Int.MAX_VALUE else 4,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .fillMaxWidth()
                        .animateContentSize(tween(240))
                        .clickable { expandSynopsis = !expandSynopsis }
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }
        }

        // Season Selector + Episode Layout Switcher + Batch Selection
        if (seasons.size > 1 || d.episodes.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (seasons.size > 1) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            seasons.forEachIndexed { seasonIdx, s ->
                                VesselFilterChip(
                                    selected = selectedSeason == s,
                                    onClick = { selectedSeason = s },
                                    label = "${VesselI18n.tr("details.season")} $s",
                                    modifier = if (seasonIdx == 0) {
                                        Modifier.safeFocusRequester(firstSeasonFocus)
                                    } else {
                                        Modifier
                                    },
                                )
                            }
                        }
                    } else {
                        Text(
                            text = "${VesselI18n.tr("details.episodes")} (${filteredEpisodes.size})",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(start = 8.dp),
                    ) {
                        if (filteredEpisodes.isNotEmpty()) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = if (selectionMode) palette.accent.copy(alpha = 0.24f) else palette.bgSurface,
                                border = BorderStroke(
                                    1.dp,
                                    if (selectionMode) palette.accent.copy(alpha = 0.7f) else palette.border.copy(alpha = 0.5f),
                                ),
                                modifier = Modifier
                                    .size(if (isTv) 36.dp else 32.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .vesselFocusBorder(RoundedCornerShape(8.dp))
                                    .clickable {
                                        selectionMode = !selectionMode
                                        if (!selectionMode) {
                                            selectedEpisodeKeys = emptySet()
                                            lastSelectedEpKey = null
                                        }
                                    },
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.Checklist,
                                        contentDescription = VesselI18n.tr("details.select_episodes"),
                                        tint = if (selectionMode) palette.accent else palette.textMuted,
                                        modifier = Modifier.size(17.dp),
                                    )
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = palette.bgSurface,
                                border = BorderStroke(1.dp, palette.border.copy(alpha = 0.5f)),
                                modifier = Modifier
                                    .size(if (isTv) 36.dp else 32.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .vesselFocusBorder(RoundedCornerShape(8.dp))
                                    .clickable(enabled = !batchMarking) {
                                        markEpisodesBatch(filteredEpisodes, true)
                                    },
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.DoneAll,
                                        contentDescription = VesselI18n.tr("detail.mark_season_watched"),
                                        tint = palette.success,
                                        modifier = Modifier.size(17.dp),
                                    )
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = palette.bgSurface,
                                border = BorderStroke(1.dp, palette.border.copy(alpha = 0.5f)),
                                modifier = Modifier
                                    .size(if (isTv) 36.dp else 32.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .vesselFocusBorder(RoundedCornerShape(8.dp))
                                    .clickable(enabled = !batchMarking) {
                                        scope.launch {
                                            var queued = 0
                                            val existing = runCatching { repo.listDownloads() }.getOrDefault(emptyList())
                                            val existingKeys = existing
                                                .filter { it.pluginId == pluginId && it.nativeId == nativeId }
                                                .map { "${it.season ?: 0}:${it.episode ?: 0}" }
                                                .toSet()
                                            for (ep in filteredEpisodes) {
                                                if ("${ep.season}:${ep.episode}" in existingKeys) continue
                                                runCatching {
                                                    val sr = repo.getStreams(pluginId, ep.streamId)
                                                    val best = sr.streams.firstOrNull { it.kind != "torrent" }
                                                    if (best != null) {
                                                        repo.enqueueDownload(
                                                            EnqueueDownloadPayload(
                                                                pluginId = pluginId,
                                                                nativeId = nativeId,
                                                                title = "${d.title} — S${ep.season}E${ep.episode}",
                                                                season = ep.season,
                                                                episode = ep.episode,
                                                                streamLabel = best.label,
                                                                kind = if (best.kind == "hls") "hls" else "direct",
                                                                sourceUrl = best.url,
                                                                headers = best.headers,
                                                                subtitles = best.subtitles + sr.subtitles,
                                                            ),
                                                        )
                                                        queued += 1
                                                    }
                                                }
                                            }
                                            if (queued > 0) {
                                                repo.notify(
                                                    VesselI18n.tr("details.season_queued", "Queued {count} episodes")
                                                        .replace("{count}", "$queued"),
                                                )
                                            } else {
                                                repo.notify(VesselI18n.tr("details.no_streams"))
                                            }
                                        }
                                    },
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.Download,
                                        contentDescription = VesselI18n.tr("details.download_season", "Download Season"),
                                        tint = palette.accent,
                                        modifier = Modifier.size(17.dp),
                                    )
                                }
                            }
                        }
                        if (isOfflineMode && d.episodes.size > 1) {
                            VesselFilterChip(
                                selected = offlineOnlyFilter,
                                onClick = { offlineOnlyFilter = !offlineOnlyFilter },
                                label = if (offlineOnlyFilter) {
                                    VesselI18n.tr("downloads.filter_downloaded", "Downloaded")
                                } else {
                                    VesselI18n.tr("common.all", "All")
                                },
                            )
                        }
                        if (d.episodes.size > 1) {
                            listOf(
                                Triple("grid_cards", Icons.Default.GridView, VesselI18n.tr("details.layout_grid", "Grid")),
                                Triple("detailed_list", Icons.Default.ViewAgenda, VesselI18n.tr("details.layout_detailed", "Detailed")),
                                Triple("compact_rows", Icons.Default.ViewStream, VesselI18n.tr("details.layout_compact", "Compact")),
                            ).forEachIndexed { layoutIdx, (layoutKey, iconVec, desc) ->
                                val isSelected = prefs.details.episodeLayout == layoutKey
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (isSelected) palette.accent.copy(alpha = 0.22f) else palette.bgSurface,
                                    border = BorderStroke(
                                        1.dp,
                                        if (isSelected) palette.accent.copy(alpha = 0.65f) else palette.border.copy(alpha = 0.5f),
                                    ),
                                    modifier = Modifier
                                        .size(if (isTv) 36.dp else 32.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .then(if (layoutIdx == 0) Modifier.safeFocusRequester(firstLayoutFocus) else Modifier)
                                        .then(
                                            if (resumeCandidateEp != null) {
                                                Modifier.focusProperties { up = watchButtonFocus.orDefault() }
                                            } else {
                                                Modifier
                                            },
                                        )
                                        .vesselFocusBorder(RoundedCornerShape(8.dp))
                                        .clickable {
                                            if (prefs.details.episodeLayout != layoutKey) {
                                                scope.launch {
                                                    repo.saveUiPreferences(
                                                        prefs.copy(details = prefs.details.copy(episodeLayout = layoutKey)),
                                                    )
                                                }
                                            }
                                        },
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = iconVec,
                                            contentDescription = desc,
                                            tint = if (isSelected) palette.accent else palette.textMuted,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (selectionMode && filteredEpisodes.isNotEmpty()) {
            item(key = "episode-selection-bar") {
                val anchorIdx = remember(lastSelectedEpKey, selectedEpisodeKeys, filteredEpisodes) {
                    val lastIdx = lastSelectedEpKey?.let { lk -> filteredEpisodes.indexOfFirst { epSelKey(it) == lk } } ?: -1
                    if (lastIdx >= 0) lastIdx
                    else filteredEpisodes.indexOfFirst { epSelKey(it) in selectedEpisodeKeys }
                }
                val selectedEpisodesList = remember(d.episodes, selectedEpisodeKeys) {
                    d.episodes.filter { epSelKey(it) in selectedEpisodeKeys }
                }
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "${selectedEpisodeKeys.size} bölüm seçildi",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            VesselTextButton(
                                onClick = {
                                    selectionMode = false
                                    selectedEpisodeKeys = emptySet()
                                    lastSelectedEpKey = null
                                },
                            ) {
                                Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("İptal")
                            }
                        }
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            // Standard icon-only episode selection controls
                            VesselCompactIconButton(
                                size = 34.dp,
                                containerColor = if (filteredEpisodes.all { epSelKey(it) in selectedEpisodeKeys }) palette.accent.copy(alpha = 0.25f) else palette.bgElevated,
                                onClick = { selectedEpisodeKeys = selectedEpisodeKeys + filteredEpisodes.map(::epSelKey) },
                            ) {
                                Icon(Icons.Default.SelectAll, contentDescription = "Sezonu Seç", modifier = Modifier.size(17.dp))
                            }
                            VesselCompactIconButton(
                                size = 34.dp,
                                containerColor = if (d.episodes.all { epSelKey(it) in selectedEpisodeKeys }) palette.accent.copy(alpha = 0.25f) else palette.bgElevated,
                                onClick = { selectedEpisodeKeys = d.episodes.map(::epSelKey).toSet() },
                            ) {
                                Icon(Icons.Default.DoneAll, contentDescription = "Tüm Sezonları Seç", modifier = Modifier.size(17.dp))
                            }
                            if (anchorIdx >= 0) {
                                VesselCompactIconButton(
                                    size = 34.dp,
                                    containerColor = palette.bgElevated,
                                    onClick = {
                                        val tail = filteredEpisodes.subList(anchorIdx, filteredEpisodes.size).map(::epSelKey)
                                        selectedEpisodeKeys = selectedEpisodeKeys + tail
                                    },
                                ) {
                                    Icon(Icons.Default.KeyboardArrowDown, contentDescription = "Sonrasını Seç", modifier = Modifier.size(17.dp))
                                }
                                VesselCompactIconButton(
                                    size = 34.dp,
                                    containerColor = palette.bgElevated,
                                    onClick = {
                                        val head = filteredEpisodes.subList(0, anchorIdx + 1).map(::epSelKey)
                                        selectedEpisodeKeys = selectedEpisodeKeys + head
                                    },
                                ) {
                                    Icon(Icons.Default.KeyboardArrowUp, contentDescription = "Öncesini Seç", modifier = Modifier.size(17.dp))
                                }
                            }
                            VesselCompactIconButton(
                                size = 34.dp,
                                containerColor = palette.bgElevated,
                                onClick = {
                                    val seasonKeys = filteredEpisodes.map(::epSelKey).toSet()
                                    val inverted = seasonKeys - selectedEpisodeKeys
                                    selectedEpisodeKeys = (selectedEpisodeKeys - seasonKeys) + inverted
                                },
                            ) {
                                Icon(Icons.Default.SwapHoriz, contentDescription = "Seçimi Ters Çevir", modifier = Modifier.size(17.dp))
                            }
                            VesselCompactIconButton(
                                size = 34.dp,
                                containerColor = palette.accent.copy(alpha = 0.25f),
                                onClick = {
                                    if (selectedEpisodesList.isNotEmpty() && !batchMarking) {
                                        markEpisodesBatch(selectedEpisodesList, true)
                                    }
                                },
                            ) {
                                Icon(Icons.Default.Check, contentDescription = "İzlendi İşaretle", tint = palette.accent, modifier = Modifier.size(17.dp))
                            }
                            VesselCompactIconButton(
                                size = 34.dp,
                                containerColor = palette.bgElevated,
                                onClick = {
                                    if (selectedEpisodesList.isNotEmpty() && !batchMarking) {
                                        markEpisodesBatch(selectedEpisodesList, false)
                                    }
                                },
                            ) {
                                Icon(Icons.Default.RadioButtonUnchecked, contentDescription = "İzlenmedi İşaretle", modifier = Modifier.size(17.dp))
                            }
                        }
                    }
                }
            }
        }

        // Episodes List / Grid
        when (prefs.details.episodeLayout) {
            "grid_cards" -> {
                item(key = "episodes-grid") {
                    BoxWithConstraints(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                    ) {
                        val cols = (maxWidth / 220.dp).toInt().coerceIn(1, 4)
                        val epRows = filteredEpisodes.chunked(cols)
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            epRows.forEach { rowEps ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    rowEps.forEach { ep ->
                                        val prog = progressFor(ep)
                                        val ratio = if (prog != null && prog.durationMs > 0) {
                                            (prog.positionMs.toFloat() / prog.durationMs).coerceIn(0f, 1f)
                                        } else 0f
                                        val epLabel = ep.title?.takeIf { it.isNotBlank() }
                                            ?: "${VesselI18n.tr("downloads.episode_label")} ${ep.episode}"
                                        val isQuickBusy = quickStartingStreamId == ep.streamId

                                        val isEpSelected = epSelKey(ep) in selectedEpisodeKeys
                                        val localDl = downloadedForEpisode(ep)
                                        val isDimmedOffline = isOfflineMode && localDl == null

                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = if (selectionMode && isEpSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f) else palette.bgSurface,
                                            border = if (selectionMode && isEpSelected) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null,
                                            modifier = Modifier
                                                .weight(1f)
                                                .alpha(if (isDimmedOffline) 0.45f else 1f)
                                                .clip(RoundedCornerShape(12.dp))
                                                .vesselFocusBorder(RoundedCornerShape(12.dp))
                                                .vesselDpadLongPress(
                                                    enabled = true,
                                                    onShortClick = {
                                                        if (selectionMode) toggleEpisodeSelection(ep) else handleEpisodePlayClick(ep)
                                                    },
                                                ) {
                                                    longPressedEpisode = ep
                                                }
                                                .combinedClickable(
                                                    onClick = {
                                                        if (selectionMode) toggleEpisodeSelection(ep) else handleEpisodePlayClick(ep)
                                                    },
                                                    onLongClick = { longPressedEpisode = ep },
                                                ),
                                        ) {
                                            Column {
                                                if (!prefs.details.hideEpisodeThumbnails) {
                                                    val thumbUrl = ep.thumbnail ?: d.backdrop ?: d.poster
                                                    Box(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .height(108.dp)
                                                            .background(palette.bgElevated),
                                                    ) {
                                                        if (!thumbUrl.isNullOrBlank()) {
                                                            AsyncImage(
                                                                model = thumbUrl,
                                                                contentDescription = epLabel,
                                                                contentScale = ContentScale.Crop,
                                                                modifier = Modifier.fillMaxSize(),
                                                            )
                                                        }
                                                        Surface(
                                                            color = Color.Black.copy(alpha = 0.68f),
                                                            shape = RoundedCornerShape(6.dp),
                                                            modifier = Modifier
                                                                .align(Alignment.TopStart)
                                                                .padding(6.dp),
                                                        ) {
                                                            Text(
                                                                text = "B${ep.episode}",
                                                                style = MaterialTheme.typography.labelSmall,
                                                                fontWeight = FontWeight.Bold,
                                                                color = Color.White,
                                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                                            )
                                                        }
                                                        if (ratio > 0f && prog?.completed != true) {
                                                            LinearProgressIndicator(
                                                                progress = { ratio },
                                                                color = palette.accent,
                                                                modifier = Modifier
                                                                    .fillMaxWidth()
                                                                    .height(3.dp)
                                                                    .align(Alignment.BottomCenter),
                                                            )
                                                        }
                                                    }
                                                }
                                                Column(
                                                    modifier = Modifier.padding(10.dp),
                                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                                ) {
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                                    ) {
                                                        Text(
                                                            text = "${ep.episode}. $epLabel",
                                                            style = MaterialTheme.typography.bodySmall,
                                                            fontWeight = FontWeight.SemiBold,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis,
                                                            modifier = Modifier.weight(1f),
                                                        )
                                                        if (localDl != null) {
                                                            VesselCompactIconButton(onClick = { downloadedMenuTarget = ep to localDl }, size = 24.dp) {
                                                                Icon(
                                                                    imageVector = Icons.Default.DownloadDone,
                                                                    contentDescription = VesselI18n.tr("downloads.downloaded_badge", "Downloaded"),
                                                                    tint = palette.accent,
                                                                    modifier = Modifier.size(15.dp),
                                                                )
                                                            }
                                                        }
                                                        if (isQuickBusy) {
                                                            CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                                                        } else {
                                                            VesselCompactIconButton(onClick = { toggleEpisodeWatched(ep) }, size = 24.dp) {
                                                                Icon(
                                                                    imageVector = if (prog?.completed == true) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                                                                    contentDescription = VesselI18n.tr("details.watched_badge"),
                                                                    tint = if (prog?.completed == true) palette.success else palette.textMuted,
                                                                    modifier = Modifier.size(15.dp),
                                                                )
                                                            }
                                                        }
                                                    }
                                                    ep.airDate?.takeIf { it.isNotBlank() }?.let { ad ->
                                                        Text(
                                                            text = ad,
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = palette.textMuted,
                                                            maxLines = 1,
                                                        )
                                                    }
                                                    if (!prefs.details.hideEpisodeOverviews) {
                                                        ep.overview?.takeIf { it.isNotBlank() }?.let { ov ->
                                                            Text(
                                                                text = ov,
                                                                style = MaterialTheme.typography.labelSmall,
                                                                color = palette.textMuted,
                                                                maxLines = 2,
                                                                overflow = TextOverflow.Ellipsis,
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                    repeat(cols - rowEps.size) {
                                        Spacer(Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }
                }
            }
            "compact_rows" -> {
                itemsIndexed(filteredEpisodes, key = { idx, ep -> "${idx}:${ep.streamId}" }) { _, ep ->
                    val prog = progressFor(ep)
                    val ratio = if (prog != null && prog.durationMs > 0) {
                        (prog.positionMs.toFloat() / prog.durationMs).coerceIn(0f, 1f)
                    } else 0f
                    val epLabel = ep.title?.takeIf { it.isNotBlank() }
                        ?: "${VesselI18n.tr("downloads.episode_label")} ${ep.episode}"
                    val isQuickBusy = quickStartingStreamId == ep.streamId
                    val isEpSelected = epSelKey(ep) in selectedEpisodeKeys
                    val localDl = downloadedForEpisode(ep)
                    val isDimmedOffline = isOfflineMode && localDl == null

                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (selectionMode && isEpSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f) else palette.bgSurface,
                        border = if (selectionMode && isEpSelected) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 3.dp)
                            .alpha(if (isDimmedOffline) 0.45f else 1f)
                            .clip(RoundedCornerShape(10.dp))
                            .vesselFocusBorder(RoundedCornerShape(10.dp))
                            .vesselDpadLongPress(
                                enabled = true,
                                onShortClick = {
                                    if (selectionMode) toggleEpisodeSelection(ep) else handleEpisodePlayClick(ep)
                                },
                            ) {
                                longPressedEpisode = ep
                            }
                            .combinedClickable(
                                onClick = {
                                    if (selectionMode) toggleEpisodeSelection(ep) else handleEpisodePlayClick(ep)
                                },
                                onLongClick = { longPressedEpisode = ep },
                            ),
                    ) {
                        Column {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                if (selectionMode) {
                                    Icon(
                                        imageVector = if (isEpSelected) Icons.Default.CheckBox else Icons.Default.CheckBoxOutlineBlank,
                                        contentDescription = null,
                                        tint = if (isEpSelected) MaterialTheme.colorScheme.primary else palette.textMuted,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                                Surface(
                                    color = palette.bgElevated,
                                    shape = RoundedCornerShape(6.dp),
                                ) {
                                    Text(
                                        text = "${ep.episode}",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = palette.accent,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    )
                                }
                                Text(
                                    text = epLabel,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    if (localDl != null) {
                                        VesselCompactIconButton(onClick = { downloadedMenuTarget = ep to localDl }, size = 28.dp) {
                                            Icon(
                                                imageVector = Icons.Default.DownloadDone,
                                                contentDescription = VesselI18n.tr("downloads.downloaded_badge", "Downloaded"),
                                                tint = palette.accent,
                                                modifier = Modifier.size(16.dp),
                                            )
                                        }
                                    }
                                    if (isQuickBusy) {
                                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                    }
                                    VesselCompactIconButton(onClick = { toggleEpisodeWatched(ep) }, size = 28.dp) {
                                        Icon(
                                            imageVector = if (prog?.completed == true) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                                            contentDescription = VesselI18n.tr("details.watched_badge"),
                                            tint = if (prog?.completed == true) palette.success else palette.textMuted,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    }
                                    VesselCompactIconButton(onClick = { openEpisodeSources(ep) }, size = 28.dp) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.List,
                                            contentDescription = VesselI18n.tr("details.select_stream"),
                                            tint = palette.textMuted,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    }
                                }
                            }
                            if (ratio > 0f && prog?.completed != true) {
                                LinearProgressIndicator(
                                    progress = { ratio },
                                    color = palette.accent,
                                    modifier = Modifier.fillMaxWidth().height(2.5.dp),
                                )
                            }
                        }
                    }
                }
            }
            else -> {
                itemsIndexed(filteredEpisodes, key = { idx, ep -> "${idx}:${ep.streamId}" }) { _, ep ->
                    val prog = progressFor(ep)
                    val ratio = if (prog != null && prog.durationMs > 0) {
                        (prog.positionMs.toFloat() / prog.durationMs).coerceIn(0f, 1f)
                    } else 0f
                    val epLabel = ep.title?.takeIf { it.isNotBlank() }
                        ?: "${VesselI18n.tr("downloads.episode_label")} ${ep.episode}"
                    val isQuickBusy = quickStartingStreamId == ep.streamId
                    val isEpSelected = epSelKey(ep) in selectedEpisodeKeys
                    val localDl = downloadedForEpisode(ep)
                    val isDimmedOffline = isOfflineMode && localDl == null

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (selectionMode && isEpSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f) else palette.bgSurface,
                        border = if (selectionMode && isEpSelected) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 5.dp)
                            .alpha(if (isDimmedOffline) 0.45f else 1f)
                            .clip(RoundedCornerShape(12.dp))
                            .vesselFocusBorder(RoundedCornerShape(12.dp))
                            .vesselDpadLongPress(
                                enabled = true,
                                onShortClick = {
                                    if (selectionMode) toggleEpisodeSelection(ep) else handleEpisodePlayClick(ep)
                                },
                            ) {
                                longPressedEpisode = ep
                            }
                            .combinedClickable(
                                onClick = {
                                    if (selectionMode) toggleEpisodeSelection(ep) else handleEpisodePlayClick(ep)
                                },
                                onLongClick = { longPressedEpisode = ep },
                            ),
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                if (selectionMode) {
                                    Icon(
                                        imageVector = if (isEpSelected) Icons.Default.CheckBox else Icons.Default.CheckBoxOutlineBlank,
                                        contentDescription = null,
                                        tint = if (isEpSelected) MaterialTheme.colorScheme.primary else palette.textMuted,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                                if (!prefs.details.hideEpisodeThumbnails) {
                                    val thumbUrl = ep.thumbnail?.takeIf { it.isNotBlank() } ?: d.backdrop ?: d.poster
                                    if (!thumbUrl.isNullOrBlank()) {
                                        AsyncImage(
                                            model = thumbUrl,
                                            contentDescription = null,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .width(104.dp)
                                                .height(60.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(palette.bgElevated),
                                        )
                                    }
                                }
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    ep.airDate?.takeIf { it.isNotBlank() }?.let { ad ->
                                        Text(
                                            text = ad,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = palette.textMuted,
                                            maxLines = 1,
                                        )
                                    }
                                    Text(
                                        text = "${ep.episode}. $epLabel",
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    if (!prefs.details.hideEpisodeOverviews) {
                                        ep.overview?.takeIf { it.isNotBlank() }?.let { ov ->
                                            Text(
                                                text = ov,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = palette.textMuted,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                }
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    if (localDl != null) {
                                        VesselCompactIconButton(onClick = { downloadedMenuTarget = ep to localDl }, size = 30.dp) {
                                            Icon(
                                                imageVector = Icons.Default.DownloadDone,
                                                contentDescription = VesselI18n.tr("downloads.downloaded_badge", "Downloaded"),
                                                tint = palette.accent,
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                    }
                                    if (isQuickBusy) {
                                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                    }
                                    VesselCompactIconButton(onClick = { toggleEpisodeWatched(ep) }, size = 30.dp) {
                                        Icon(
                                            imageVector = if (prog?.completed == true) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                                            contentDescription = VesselI18n.tr("details.watched_badge"),
                                            tint = if (prog?.completed == true) palette.success else palette.textMuted,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                    VesselCompactIconButton(onClick = { openEpisodeSources(ep) }, size = 30.dp) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.List,
                                            contentDescription = VesselI18n.tr("details.select_stream"),
                                            tint = palette.textMuted,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                            }
                            if (ratio > 0f && prog?.completed != true) {
                                LinearProgressIndicator(
                                    progress = { ratio },
                                    color = palette.accent,
                                    modifier = Modifier.fillMaxWidth().height(3.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showTrailerDialog && !d.trailerUrl.isNullOrBlank()) {
        TrailerPlayerDialog(
            trailerUrl = d.trailerUrl,
            title = d.title,
            proxyBaseUrl = engineInfo?.proxyBaseUrl,
            onDismiss = { showTrailerDialog = false },
        )
    }

    // Full-screen Source Picker Page (in-window overlay, dismisses cleanly on Back)
    val epSheet = activeEpisodeForSources
    if (epSheet != null) {
        val sr = resolvedStreamResult ?: StreamResult()
        val repoBadges = remember(sr.streams, plugins, pluginId) {
            buildStreamRepoBadges(sr.streams, plugins, fallbackPluginId = pluginId)
        }
        val effectiveFilter = remember(repoBadges, selectedStreamFilter) {
            if (selectedStreamFilter == STREAM_FILTER_ALL || repoBadges.any { it.key == selectedStreamFilter }) {
                selectedStreamFilter
            } else {
                STREAM_FILTER_ALL
            }
        }
        val filteredStreams = remember(sr.streams, effectiveFilter, plugins, pluginId) {
            filterStreamsByRepoBadge(sr.streams, effectiveFilter, plugins, fallbackPluginId = pluginId)
        }
        val isLiveMedia = isLiveMediaIdentifier(
            mediaType = d.type,
            pluginId = pluginId,
            streamId = epSheet.streamId,
            nativeId = nativeId,
            plugin = activePlugin,
        )

        val sourcesBackFocus = rememberSafeFocusRequester()
        val sourcesRefreshFocus = rememberSafeFocusRequester()
        val sourcesFilterFocus = rememberSafeFocusRequester()
        val sourcesFirstItemFocus = rememberSafeFocusRequester()
        val sourcesRetryFocus = rememberSafeFocusRequester()
        var autoFocusedFirstStream by remember(epSheet.streamId) { mutableStateOf(false) }
        var userInteractedWithSources by remember(epSheet.streamId) { mutableStateOf(false) }

        LaunchedEffect(epSheet.streamId) {
            if (isTv) {
                delay(60)
                sourcesBackFocus.requestFocusSafely()
            }
        }
        LaunchedEffect(epSheet.streamId, filteredStreams.isNotEmpty()) {
            if (isTv && filteredStreams.isNotEmpty() && !autoFocusedFirstStream && !userInteractedWithSources) {
                delay(60)
                if (sourcesFirstItemFocus.requestFocusSafely()) {
                    autoFocusedFirstStream = true
                }
            }
        }
        LaunchedEffect(epSheet.streamId, loadingStreams, sr.streams.isEmpty()) {
            if (isTv && !loadingStreams && sr.streams.isEmpty() && !userInteractedWithSources) {
                delay(60)
                sourcesRetryFocus.requestFocusSafely()
            }
        }

        val sourcesDownFromTopBar = when {
            repoBadges.isNotEmpty() -> sourcesFilterFocus
            filteredStreams.isNotEmpty() -> sourcesFirstItemFocus
            !loadingStreams && sr.streams.isEmpty() -> sourcesRetryFocus
            else -> null
        }
        val overlayHorizontalPad = if (isTv) 28.dp else 16.dp

        BackHandler(enabled = true) { closeEpisodeSources() }
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) {
                            awaitPointerEvent()
                        }
                    }
                }
                .focusGroup(),
            color = palette.bgBase,
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                    // Subtle Nuvio-style backdrop gradient at top
                    val headerImage = epSheet.thumbnail?.takeIf { it.isNotBlank() }
                        ?: d.backdrop?.takeIf { it.isNotBlank() }
                        ?: d.poster?.takeIf { it.isNotBlank() }
                    if (!headerImage.isNullOrBlank()) {
                        AsyncImage(
                            model = headerImage,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            alpha = 0.22f,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(220.dp)
                                .align(Alignment.TopCenter),
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(220.dp)
                                .align(Alignment.TopCenter)
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(
                                            palette.bgBase.copy(alpha = 0.45f),
                                            palette.bgBase,
                                        ),
                                    ),
                                ),
                        )
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .statusBarsPadding()
                            .navigationBarsPadding(),
                    ) {
                        // Top bar with Back, Title/Episode info, and Refresh
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .focusGroup()
                                .padding(horizontal = if (isTv) 24.dp else 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            VesselCompactIconButton(
                                size = 40.dp,
                                onClick = { closeEpisodeSources() },
                                modifier = Modifier
                                    .safeFocusRequester(sourcesBackFocus)
                                    .focusProperties {
                                        up = FocusRequester.Cancel
                                        left = FocusRequester.Cancel
                                        right = if (!loadingStreams) sourcesRefreshFocus.orDefault() else FocusRequester.Cancel
                                        down = sourcesDownFromTopBar?.orDefault() ?: FocusRequester.Cancel
                                    },
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = VesselI18n.tr("common.back"),
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Text(
                                    text = d.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                val epSubtitle = if (d.type == "movie") {
                                    VesselI18n.tr("details.select_stream")
                                } else {
                                    val code = "S${epSheet.season}E${epSheet.episode}"
                                    val epName = epSheet.title?.takeIf { it.isNotBlank() }
                                    if (epName != null) "$code · $epName" else code
                                }
                                Text(
                                    text = epSubtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.textMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            VesselCompactIconButton(
                                size = 40.dp,
                                onClick = { showIncludeSources = true },
                            ) {
                                Icon(
                                    Icons.Default.Layers,
                                    contentDescription = VesselI18n.tr("details.manage_source_matches", "Manage Matches"),
                                    modifier = Modifier.size(19.dp),
                                )
                            }
                            VesselCompactIconButton(
                                size = 40.dp,
                                enabled = !loadingStreams,
                                onClick = { openEpisodeSources(epSheet) },
                                modifier = Modifier
                                    .safeFocusRequester(sourcesRefreshFocus)
                                    .onFocusChanged { if (it.isFocused) userInteractedWithSources = true }
                                    .focusProperties {
                                        up = FocusRequester.Cancel
                                        right = FocusRequester.Cancel
                                        left = sourcesBackFocus.orDefault()
                                        down = sourcesDownFromTopBar?.orDefault() ?: FocusRequester.Cancel
                                    },
                            ) {
                                Icon(
                                    Icons.Default.Refresh,
                                    contentDescription = VesselI18n.tr("common.refresh", "Refresh"),
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }

                        // Progressive search progress indicator
                        if (loadingStreams) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = overlayHorizontalPad, vertical = 4.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(14.dp),
                                        strokeWidth = 2.dp,
                                        color = palette.accent,
                                    )
                                    val statusText = if (streamsTotalCount > 0) {
                                        "${VesselI18n.tr("details.searching_streams")} ($streamsCompletedCount/$streamsTotalCount · ${sr.streams.size})"
                                    } else {
                                        VesselI18n.tr("details.searching_streams")
                                    }
                                    Text(
                                        text = statusText,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = palette.textMuted,
                                    )
                                }
                                if (streamsTotalCount > 0) {
                                    LinearProgressIndicator(
                                        progress = { (streamsCompletedCount.toFloat() / streamsTotalCount.toFloat()).coerceIn(0f, 1f) },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(3.dp)
                                            .clip(RoundedCornerShape(999.dp)),
                                        color = palette.accent,
                                        trackColor = palette.bgElevated,
                                    )
                                } else {
                                    LinearProgressIndicator(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(3.dp)
                                            .clip(RoundedCornerShape(999.dp)),
                                        color = palette.accent,
                                        trackColor = palette.bgElevated,
                                    )
                                }
                            }
                        }

                        // Repository filter badges ("Tümü", repo names, "Diğer", "Torrentler")
                        if (repoBadges.isNotEmpty()) {
                            StreamRepoFilterBar(
                                badges = repoBadges,
                                selectedKey = effectiveFilter,
                                onSelect = { selectedStreamFilter = it },
                                modifier = Modifier.padding(horizontal = overlayHorizontalPad, vertical = 8.dp),
                                firstBadgeFocus = sourcesFilterFocus,
                                upTarget = sourcesBackFocus,
                                downTarget = if (filteredStreams.isNotEmpty()) sourcesFirstItemFocus else sourcesRetryFocus,
                                onBadgeFocused = { userInteractedWithSources = true },
                            )
                        }

                        // Progressive stream list
                        if (sr.streams.isEmpty() && loadingStreams) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f),
                                contentAlignment = Alignment.Center,
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    CircularProgressIndicator(color = palette.accent)
                                    Text(
                                        text = VesselI18n.tr("details.searching_streams"),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = palette.textMuted,
                                    )
                                }
                            }
                        } else if (sr.streams.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f),
                                contentAlignment = Alignment.Center,
                            ) {
                                val sch = streamChallenge
                                if (sch != null) {
                                    ChallengePromptBanner(
                                        challenge = sch,
                                        repo = repo,
                                        onVerified = { openEpisodeSources(epSheet) },
                                        modifier = Modifier.padding(24.dp),
                                    )
                                } else {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(12.dp),
                                        modifier = Modifier.padding(24.dp),
                                    ) {
                                        Text(
                                            text = VesselI18n.tr("details.no_streams"),
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                        Text(
                                            text = VesselI18n.tr("details.no_streams_cta_desc"),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = palette.textMuted,
                                        )
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            modifier = Modifier.focusGroup(),
                                        ) {
                                            VesselButton(
                                                onClick = { onOpenPluginStore() },
                                                modifier = Modifier.focusProperties { up = sourcesBackFocus.orDefault() },
                                            ) {
                                                Text(VesselI18n.tr("details.open_plugin_store"))
                                            }
                                            VesselOutlinedButton(
                                                onClick = { openEpisodeSources(epSheet) },
                                                modifier = Modifier
                                                    .safeFocusRequester(sourcesRetryFocus)
                                                    .focusProperties { up = sourcesBackFocus.orDefault() },
                                            ) {
                                                Text(VesselI18n.tr("common.retry", "Retry"))
                                            }
                                        }
                                    }
                                }
                            }
                        } else {
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f)
                                    .focusGroup(),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                contentPadding = PaddingValues(start = overlayHorizontalPad, end = overlayHorizontalPad, top = 6.dp, bottom = 28.dp),
                            ) {
                                itemsIndexed(
                                    items = filteredStreams,
                                    key = { _, it -> "${it.originalIndex}:${it.stream.url}:${it.stream.label}" },
                                ) { rowIdx, item ->
                                    val idx = item.originalIndex
                                    val candidate = item.stream
                                    val ownPlayFocus = rememberSafeFocusRequester()
                                    val playFocus = if (rowIdx == 0) sourcesFirstItemFocus else ownPlayFocus
                                    val dlFocus = rememberSafeFocusRequester()
                                    val topUpFromPlay = if (repoBadges.isNotEmpty()) sourcesFilterFocus else sourcesBackFocus
                                    val topUpFromDl = if (repoBadges.isNotEmpty()) sourcesFilterFocus else sourcesRefreshFocus

                                    // Sibling Row (never nested focusables): Up/Down glides smoothly across
                                    // source cards; Right moves to that row's Download button, Left returns.
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .focusGroup(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = palette.bgElevated,
                                            border = BorderStroke(1.dp, palette.border.copy(alpha = 0.5f)),
                                            modifier = Modifier
                                                .weight(1f)
                                                .clip(RoundedCornerShape(12.dp))
                                                .safeFocusRequester(playFocus)
                                                .vesselFocusBorder(RoundedCornerShape(12.dp))
                                                .onFocusChanged { if (it.isFocused) userInteractedWithSources = true }
                                                .focusProperties {
                                                    left = FocusRequester.Cancel
                                                    right = if (!isLiveMedia) dlFocus.orDefault() else FocusRequester.Cancel
                                                    if (rowIdx == 0) {
                                                        up = topUpFromPlay.orDefault()
                                                    }
                                                }
                                                .clickable(enabled = !resolvingTorrent) {
                                                    val savedPos = progressFor(epSheet)?.takeIf { !it.completed }?.positionMs ?: 0L
                                                    scope.launch {
                                                        resolveAndLaunchCandidate(d, epSheet, sr, idx, savedPos)
                                                    }
                                                },
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(14.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                            ) {
                                                Surface(
                                                    shape = RoundedCornerShape(10.dp),
                                                    color = palette.accent.copy(alpha = 0.16f),
                                                    modifier = Modifier.size(38.dp),
                                                ) {
                                                    Box(contentAlignment = Alignment.Center) {
                                                        Icon(
                                                            Icons.Default.PlayArrow,
                                                            contentDescription = null,
                                                            tint = palette.accent,
                                                            modifier = Modifier.size(20.dp),
                                                        )
                                                    }
                                                }
                                                Column(
                                                    modifier = Modifier.weight(1f),
                                                    verticalArrangement = Arrangement.spacedBy(5.dp),
                                                ) {
                                                    Text(
                                                        text = candidate.label,
                                                        style = MaterialTheme.typography.bodyMedium,
                                                        fontWeight = FontWeight.SemiBold,
                                                    )
                                                    Text(
                                                        text = listOfNotNull(
                                                            candidate.pluginName ?: candidate.pluginId,
                                                            candidate.quality,
                                                            candidate.kind.uppercase(Locale.US),
                                                            candidate.audioType,
                                                        ).joinToString(" · "),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = palette.textMuted,
                                                    )
                                                    if (candidate.torrent != null || candidate.debridCache != null) {
                                                        FlowRow(
                                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                            verticalArrangement = Arrangement.spacedBy(4.dp),
                                                        ) {
                                                            candidate.debridCache?.let { cache ->
                                                                val isCached = cache.state == "cached"
                                                                val isUncached = cache.state == "uncached"
                                                                Surface(
                                                                    shape = RoundedCornerShape(6.dp),
                                                                    color = when {
                                                                        isCached -> Color(0x2822C55E)
                                                                        isUncached -> Color(0x28F59E0B)
                                                                        else -> palette.bgSurface
                                                                    },
                                                                ) {
                                                                    Text(
                                                                        text = when {
                                                                            isCached -> "⚡ ${cache.label}"
                                                                            isUncached -> "☁️ ${cache.label}"
                                                                            else -> cache.label
                                                                        },
                                                                        style = MaterialTheme.typography.labelSmall,
                                                                        color = when {
                                                                            isCached -> Color(0xFF4ADE80)
                                                                            isUncached -> Color(0xFFFBBF24)
                                                                            else -> palette.textMuted
                                                                        },
                                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                                                    )
                                                                }
                                                            }
                                                            candidate.torrent?.sizeBytes?.takeIf { it > 0L }?.let { bytes ->
                                                                Surface(shape = RoundedCornerShape(6.dp), color = palette.bgSurface) {
                                                                    Text(
                                                                        text = formatSizeBytes(bytes),
                                                                        style = MaterialTheme.typography.labelSmall,
                                                                        color = palette.textMuted,
                                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                                                    )
                                                                }
                                                            }
                                                            candidate.torrent?.seeders?.let { seeders ->
                                                                Surface(shape = RoundedCornerShape(6.dp), color = palette.bgSurface) {
                                                                    Text(
                                                                        text = "👤 $seeders",
                                                                        style = MaterialTheme.typography.labelSmall,
                                                                        color = palette.textMuted,
                                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                                                    )
                                                                }
                                                            }
                                                            candidate.torrent?.trackerSource?.takeIf { it.isNotBlank() }?.let { tr ->
                                                                Surface(shape = RoundedCornerShape(6.dp), color = palette.bgSurface) {
                                                                    Text(
                                                                        text = tr,
                                                                        style = MaterialTheme.typography.labelSmall,
                                                                        color = palette.textMuted,
                                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                                                    )
                                                                }
                                                            }
                                                            candidate.torrent?.hdr?.takeIf { it.isNotBlank() }?.let { hdr ->
                                                                Surface(shape = RoundedCornerShape(6.dp), color = palette.accent.copy(alpha = 0.16f)) {
                                                                    Text(
                                                                        text = hdr,
                                                                        style = MaterialTheme.typography.labelSmall,
                                                                        color = palette.accent,
                                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                                                    )
                                                                }
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                        if (!isLiveMedia) {
                                            VesselCompactIconButton(
                                                size = 42.dp,
                                                containerColor = palette.bgElevated,
                                                borderColor = palette.border.copy(alpha = 0.5f),
                                                enabled = !resolvingTorrent,
                                                onClick = {
                                                    scope.launch {
                                                        resolveAndDownloadCandidate(d, epSheet, sr, idx)
                                                    }
                                                },
                                                modifier = Modifier
                                                    .safeFocusRequester(dlFocus)
                                                    .onFocusChanged { if (it.isFocused) userInteractedWithSources = true }
                                                    .focusProperties {
                                                        left = playFocus.orDefault()
                                                        right = FocusRequester.Cancel
                                                        if (rowIdx == 0) {
                                                            up = topUpFromDl.orDefault()
                                                        }
                                                    },
                                            ) {
                                                Icon(
                                                    Icons.Default.Download,
                                                    contentDescription = VesselI18n.tr("details.download_episode"),
                                                    modifier = Modifier.size(18.dp),
                                                )
                                            }
                                        }
                                    }
                                }
                                if (reviewCandidates.isNotEmpty()) {
                                    item(key = "review-candidates-section") {
                                        Surface(
                                            shape = RoundedCornerShape(14.dp),
                                            color = palette.bgSurface,
                                            border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.35f)),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(top = 8.dp),
                                        ) {
                                            Column(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(12.dp),
                                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                            ) {
                                                Text(
                                                    text = VesselI18n.tr("details.review_candidates_title")
                                                        .replace("{count}", "${reviewCandidates.size}"),
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.SemiBold,
                                                )
                                                Text(
                                                    text = VesselI18n.tr("details.review_candidates_desc"),
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = palette.textMuted,
                                                )
                                                reviewCandidates.forEach { cand ->
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        horizontalArrangement = Arrangement.SpaceBetween,
                                                        verticalAlignment = Alignment.CenterVertically,
                                                    ) {
                                                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                                            Text(
                                                                cand.pluginName,
                                                                style = MaterialTheme.typography.bodyMedium,
                                                                fontWeight = FontWeight.SemiBold,
                                                                maxLines = 1,
                                                                overflow = TextOverflow.Ellipsis,
                                                            )
                                                            Text(
                                                                "${cand.matchedTitle}${cand.year?.let { " ($it)" } ?: ""}",
                                                                style = MaterialTheme.typography.bodySmall,
                                                                color = palette.textMuted,
                                                                maxLines = 1,
                                                                overflow = TextOverflow.Ellipsis,
                                                            )
                                                        }
                                                        VesselButton(
                                                            onClick = {
                                                                scope.launch {
                                                                    val next = linkedSources.filterNot { it.pluginId == cand.pluginId } + LinkedMediaSource(
                                                                        pluginId = cand.pluginId,
                                                                        pluginName = cand.pluginName,
                                                                        nativeId = cand.nativeId,
                                                                        title = cand.matchedTitle,
                                                                        poster = cand.poster,
                                                                        excluded = false,
                                                                    )
                                                                    linkedSources = repo.setLinkedSources(pluginId, nativeId, next)
                                                                    reviewCandidates = reviewCandidates.filterNot { it.pluginId == cand.pluginId }
                                                                    openEpisodeSources(epSheet)
                                                                }
                                                            },
                                                        ) {
                                                            Text(VesselI18n.tr("details.include_btn"))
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
                }
            }
    }

    uncachedPrompt?.let { pending ->
        AlertDialog(
            onDismissRequest = { uncachedPrompt = null },
            title = { Text(VesselI18n.tr("debrid.uncached_title")) },
            text = {
                Text(
                    VesselI18n.trf(
                        "debrid.uncached_desc",
                        "provider" to (pending.resolution.providerLabel ?: "Debrid"),
                    ),
                )
            },
            confirmButton = {
                VesselButton(onClick = {
                    val act = pending
                    uncachedPrompt = null
                    scope.launch {
                        if (act.isDownload) {
                            resolveAndDownloadCandidate(act.detail, act.episode, act.streamResult, act.index, allowUncachedQueue = true)
                        } else {
                            resolveAndLaunchCandidate(act.detail, act.episode, act.streamResult, act.index, act.savedPosMs, allowUncachedQueue = true)
                        }
                    }
                }) {
                    Text(VesselI18n.tr("debrid.queue_cloud"))
                }
            },
            dismissButton = {
                VesselTextButton(onClick = { uncachedPrompt = null }) {
                    Text(VesselI18n.tr("common.cancel"))
                }
            },
        )
    }

    if (showNoDebridDialog) {
        AlertDialog(
            onDismissRequest = { showNoDebridDialog = false },
            title = { Text(VesselI18n.tr("debrid.no_provider_title")) },
            text = { Text(VesselI18n.tr("debrid.no_provider_desc")) },
            confirmButton = {
                VesselButton(onClick = {
                    showNoDebridDialog = false
                    activeEpisodeForSources = null
                    onOpenDebridSettings()
                }) {
                    Text(VesselI18n.tr("debrid.open_debrid_settings"))
                }
            },
            dismissButton = {
                VesselTextButton(onClick = { showNoDebridDialog = false }) {
                    Text(VesselI18n.tr("common.close"))
                }
            },
        )
    }

    if (showFixMatch) {
        val initialProvider = remember(showFixMatch, d.externalIds, d.type, d.isAnime) {
            when {
                d.externalIds.tmdb != null -> if (d.type == "movie") "tmdb_movie" else "tmdb_tv"
                d.externalIds.anilist != null -> "anilist"
                d.externalIds.mal != null -> "mal"
                d.externalIds.kitsu != null -> "kitsu"
                d.externalIds.simkl != null -> "simkl"
                d.externalIds.imdb != null -> "imdb"
                d.isAnime -> "anilist"
                d.type == "movie" -> "tmdb_movie"
                else -> "tmdb_tv"
            }
        }
        val initialId = remember(showFixMatch, d.externalIds) {
            d.externalIds.tmdb?.toString()
                ?: d.externalIds.anilist?.toString()
                ?: d.externalIds.mal?.toString()
                ?: d.externalIds.kitsu?.toString()
                ?: d.externalIds.simkl?.toString()
                ?: d.externalIds.imdb
                ?: ""
        }
        var fixProvider by remember(showFixMatch) { mutableStateOf(initialProvider) }
        var fixIdInput by remember(showFixMatch) { mutableStateOf(initialId) }
        var disableMeta by remember(showFixMatch) { mutableStateOf(false) }
        var searchQuery by remember(showFixMatch) { mutableStateOf(d.title) }
        var searchFilter by remember(showFixMatch) { mutableStateOf("all") }
        var searchingMeta by remember(showFixMatch) { mutableStateOf(false) }
        var hits by remember(showFixMatch) { mutableStateOf<List<MetadataSearchHit>>(emptyList()) }
        var notes by remember(showFixMatch) { mutableStateOf<List<String>>(emptyList()) }
        var showManual by remember(showFixMatch) { mutableStateOf(false) }

        fun runSearch() {
            val q = searchQuery.trim()
            if (q.isEmpty()) {
                hits = emptyList()
                notes = emptyList()
                return
            }
            searchingMeta = true
            scope.launch {
                runCatching { repo.searchMetadata(q, searchFilter) }
                    .onSuccess {
                        hits = it.hits
                        notes = it.notes
                    }
                    .onFailure { notes = listOf(it.message ?: "Search failed") }
                searchingMeta = false
            }
        }

        LaunchedEffect(showFixMatch) {
            if (showFixMatch && searchQuery.isNotBlank()) runSearch()
        }

        fun buildCanonicalId(): String? {
            val raw = fixIdInput.trim()
            if (raw.isEmpty()) return null
            if (':' in raw) return raw
            return when (fixProvider) {
                "anilist" -> "anilist:$raw"
                "mal" -> "mal:$raw"
                "kitsu" -> "kitsu:$raw"
                "simkl" -> "simkl:$raw"
                "tmdb_movie" -> "tmdb:movie:$raw"
                "imdb" -> "imdb:$raw"
                else -> "tmdb:tv:$raw"
            }
        }

        AlertDialog(
            onDismissRequest = { showFixMatch = false },
            title = { Text(VesselI18n.tr("details.fix_match"), style = MaterialTheme.typography.titleLarge) },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 460.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(VesselI18n.tr("details.fix_match_desc"), style = MaterialTheme.typography.bodySmall, color = palette.textMuted)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        VesselOutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text(VesselI18n.tr("details.match_search_placeholder")) },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .vesselDpadInputEscape(isTextEmpty = searchQuery.isEmpty(), onSubmit = { runSearch() }),
                        )
                        VesselCompactIconButton(
                            onClick = { runSearch() },
                            size = 40.dp,
                            containerColor = palette.accent,
                        ) {
                            Icon(Icons.Default.Search, contentDescription = VesselI18n.tr("common.search"), tint = Color(0xFF11111B), modifier = Modifier.size(18.dp))
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        listOf(
                            "all" to VesselI18n.tr("common.all"),
                            "tmdb" to "TMDB",
                            "imdb" to "IMDb",
                            "simkl" to "Simkl",
                            "anilist" to "AniList",
                            "mal" to "MyAnimeList",
                            "kitsu" to "Kitsu",
                        ).forEach { (key, label) ->
                            VesselFilterChip(
                                selected = searchFilter == key,
                                onClick = {
                                    searchFilter = key
                                    runSearch()
                                },
                                label = label,
                            )
                        }
                    }

                    notes.forEach { note ->
                        Text(note, style = MaterialTheme.typography.labelSmall, color = palette.textMuted)
                    }

                    if (searchingMeta) {
                        Box(modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                        }
                    } else if (hits.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            hits.forEach { hit ->
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = palette.bgElevated,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable {
                                            showFixMatch = false
                                            scope.launch {
                                                runCatching {
                                                    repo.setMetadataOverride(pluginId, nativeId, hit.canonicalId, false)
                                                    loadAll()
                                                }.onSuccess {
                                                    repo.notify("${VesselI18n.tr("details.match_updated")}: ${hit.title}")
                                                }.onFailure {
                                                    repo.notifyError(it, "Failed to update match")
                                                }
                                            }
                                        },
                                ) {
                                    Row(
                                        modifier = Modifier.padding(8.dp),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        if (!hit.poster.isNullOrBlank()) {
                                            AsyncImage(
                                                model = hit.poster,
                                                contentDescription = hit.title,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier
                                                    .width(40.dp)
                                                    .height(58.dp)
                                                    .clip(RoundedCornerShape(6.dp))
                                                    .background(palette.bgSurface),
                                            )
                                        }
                                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Text(hit.title, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text(
                                                listOfNotNull(
                                                    hit.provider.uppercase(Locale.US),
                                                    hit.year?.toString(),
                                                    hit.mediaType,
                                                    hit.canonicalId,
                                                ).joinToString(" · "),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = palette.textMuted,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        Text(VesselI18n.tr("details.match_no_hits"), style = MaterialTheme.typography.bodySmall, color = palette.textMuted)
                    }

                    VesselTextButton(onClick = { showManual = !showManual }) {
                        Text(VesselI18n.tr("details.match_manual_toggle"))
                    }

                    if (showManual) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            listOf(
                                "tmdb_tv" to "TMDB TV",
                                "tmdb_movie" to "TMDB Movie",
                                "imdb" to "IMDb",
                                "simkl" to "Simkl",
                                "anilist" to "AniList",
                                "mal" to "MyAnimeList",
                                "kitsu" to "Kitsu",
                            ).forEach { (key, label) ->
                                VesselFilterChip(
                                    selected = fixProvider == key,
                                    onClick = { fixProvider = key },
                                    label = label,
                                )
                            }
                        }
                        VesselOutlinedTextField(
                            value = fixIdInput,
                            onValueChange = { fixIdInput = it },
                            placeholder = { Text(VesselI18n.tr("details.match_id_placeholder")) },
                            enabled = !disableMeta,
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .vesselDpadInputEscape(isTextEmpty = fixIdInput.isEmpty()),
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { disableMeta = !disableMeta }
                            .padding(vertical = 2.dp),
                    ) {
                        Checkbox(checked = disableMeta, onCheckedChange = { disableMeta = it })
                        Text(VesselI18n.tr("details.fix_match_disable"), style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                if (showManual || disableMeta) {
                    VesselButton(onClick = {
                        showFixMatch = false
                        val canonical = if (disableMeta) null else buildCanonicalId()
                        scope.launch {
                            runCatching {
                                repo.setMetadataOverride(pluginId, nativeId, canonical, disableMeta)
                                loadAll()
                            }.onSuccess {
                                repo.notify(
                                    if (disableMeta) VesselI18n.tr("details.match_disabled")
                                    else VesselI18n.tr("details.match_updated"),
                                )
                            }.onFailure {
                                repo.notifyError(it, "Failed to update match")
                            }
                        }
                    }) {
                        Text(VesselI18n.tr("details.fix_match_apply"))
                    }
                }
            },
            dismissButton = {
                VesselTextButton(onClick = { showFixMatch = false }) { Text(VesselI18n.tr("common.cancel")) }
            },
        )
    }

    if (showIncludeSources) {
        val isTvDevice = LocalIsTvDevice.current
        var targetQuery by remember(showIncludeSources) { mutableStateOf(d.title) }
        var discovering by remember(showIncludeSources) { mutableStateOf(true) }
        var discoveredMatches by remember(showIncludeSources) { mutableStateOf<List<dev.falsis.vessel.data.CrossSourceMatch>>(emptyList()) }
        var discoveryProgress by remember(showIncludeSources) { mutableStateOf(0 to 0) }

        fun closeIncludeSources() {
            includeDiscoveryGen += 1
            includeDiscoveryJob?.cancel()
            includeDiscoveryJob = null
            showIncludeSources = false
        }

        fun runAutoDiscovery() {
            val q = targetQuery.trim()
            if (q.isEmpty()) return
            includeDiscoveryJob?.cancel()
            val gen = ++includeDiscoveryGen
            discovering = true
            discoveredMatches = emptyList()
            discoveryProgress = 0 to 0
            includeDiscoveryJob = scope.launch {
                try {
                    val result = repo.discoverCrossSourceMatches(
                        excludePluginId = pluginId,
                        title = q,
                        originalTitle = d.originalTitle,
                        year = d.year,
                        mediaType = d.type,
                        isTvOrLowRam = isTvDevice,
                        onPartialMatch = { match, done, total ->
                            scope.launch(Dispatchers.Main.immediate) {
                                if (!showIncludeSources || gen != includeDiscoveryGen) return@launch
                                discoveryProgress = done to total
                                if (match != null) {
                                    val updated = (discoveredMatches.filterNot { it.pluginId == match.pluginId && it.nativeId == match.nativeId } + match)
                                        .sortedWith(compareByDescending<dev.falsis.vessel.data.CrossSourceMatch> { it.score }.thenBy { it.pluginName })
                                    discoveredMatches = updated
                                }
                            }
                        },
                    )
                    if (isActive && showIncludeSources && gen == includeDiscoveryGen) {
                        discoveredMatches = result.distinctBy { "${it.pluginId}:${it.nativeId}" }
                    }
                } catch (ce: CancellationException) {
                    throw ce
                } catch (err: Throwable) {
                    if (showIncludeSources && gen == includeDiscoveryGen) {
                        repo.notifyError(err, "Discovery failed")
                    }
                } finally {
                    if (showIncludeSources && gen == includeDiscoveryGen) {
                        discovering = false
                    }
                }
            }
        }

        DisposableEffect(showIncludeSources) {
            runAutoDiscovery()
            onDispose {
                includeDiscoveryGen += 1
                includeDiscoveryJob?.cancel()
                includeDiscoveryJob = null
            }
        }

        val incBackFocus = rememberSafeFocusRequester()
        val incRefreshFocus = rememberSafeFocusRequester()
        val incSearchFieldFocus = rememberSafeFocusRequester()
        val incScanBtnFocus = rememberSafeFocusRequester()
        val incFirstMatchFocus = rememberSafeFocusRequester()
        var autoFocusedFirstMatch by remember(showIncludeSources) { mutableStateOf(false) }
        var userInteractedWithInclude by remember(showIncludeSources) { mutableStateOf(false) }
        val uniqueDiscoveredMatches = remember(discoveredMatches) {
            discoveredMatches.distinctBy { "${it.pluginId}:${it.nativeId}" }
        }
        val includeHorizontalPad = if (isTvDevice) 28.dp else 16.dp

        LaunchedEffect(showIncludeSources) {
            if (isTvDevice) {
                delay(60)
                incBackFocus.requestFocusSafely()
            }
        }
        LaunchedEffect(showIncludeSources, uniqueDiscoveredMatches.isNotEmpty()) {
            if (isTvDevice && uniqueDiscoveredMatches.isNotEmpty() && !autoFocusedFirstMatch && !userInteractedWithInclude) {
                delay(60)
                if (incFirstMatchFocus.requestFocusSafely()) {
                    autoFocusedFirstMatch = true
                }
            }
        }

        BackHandler(enabled = true) { closeIncludeSources() }
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) {
                            awaitPointerEvent()
                        }
                    }
                }
                .focusGroup(),
            color = palette.bgBase,
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                    val headerImage = d.backdrop?.takeIf { it.isNotBlank() }
                        ?: d.poster?.takeIf { it.isNotBlank() }
                    if (!headerImage.isNullOrBlank()) {
                        AsyncImage(
                            model = headerImage,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            alpha = 0.22f,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(220.dp)
                                .align(Alignment.TopCenter),
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(220.dp)
                                .align(Alignment.TopCenter)
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(
                                            palette.bgBase.copy(alpha = 0.45f),
                                            palette.bgBase,
                                        ),
                                    ),
                                ),
                        )
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .statusBarsPadding()
                            .navigationBarsPadding(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .focusGroup()
                                .padding(horizontal = if (isTvDevice) 24.dp else 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            VesselCompactIconButton(
                                size = 40.dp,
                                onClick = { closeIncludeSources() },
                                modifier = Modifier
                                    .safeFocusRequester(incBackFocus)
                                    .focusProperties {
                                        up = FocusRequester.Cancel
                                        left = FocusRequester.Cancel
                                        right = incRefreshFocus.orDefault()
                                        down = incSearchFieldFocus.orDefault()
                                    },
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = VesselI18n.tr("common.back"),
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Text(
                                    text = d.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = VesselI18n.tr("details.include_sources"),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.textMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            VesselCompactIconButton(
                                size = 40.dp,
                                onClick = { runAutoDiscovery() },
                                modifier = Modifier
                                    .safeFocusRequester(incRefreshFocus)
                                    .onFocusChanged { if (it.isFocused) userInteractedWithInclude = true }
                                    .focusProperties {
                                        up = FocusRequester.Cancel
                                        right = FocusRequester.Cancel
                                        left = incBackFocus.orDefault()
                                        down = incScanBtnFocus.orDefault()
                                    },
                            ) {
                                Icon(
                                    Icons.Default.Refresh,
                                    contentDescription = VesselI18n.tr("common.retry"),
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = includeHorizontalPad, vertical = 4.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                VesselI18n.tr(
                                    "details.include_sources_desc",
                                    "Tüm etkin kaynaklarda başlık otomatik aranır; yalnızca eşleşen kaynaklar seçilebilir.",
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textMuted,
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .focusGroup(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                VesselOutlinedTextField(
                                    value = targetQuery,
                                    onValueChange = { targetQuery = it },
                                    placeholder = { Text(VesselI18n.tr("details.include_search_placeholder")) },
                                    singleLine = true,
                                    modifier = Modifier
                                        .weight(1f)
                                        .safeFocusRequester(incSearchFieldFocus)
                                        .onFocusChanged { if (it.isFocused) userInteractedWithInclude = true }
                                        .focusProperties {
                                            up = incBackFocus.orDefault()
                                            left = FocusRequester.Cancel
                                            right = incScanBtnFocus.orDefault()
                                            down = if (uniqueDiscoveredMatches.isNotEmpty()) incFirstMatchFocus.orDefault() else FocusRequester.Cancel
                                        }
                                        .vesselDpadInputEscape(isTextEmpty = targetQuery.isEmpty()),
                                )
                                VesselCompactIconButton(
                                    size = 44.dp,
                                    onClick = { runAutoDiscovery() },
                                    modifier = Modifier
                                        .safeFocusRequester(incScanBtnFocus)
                                        .onFocusChanged { if (it.isFocused) userInteractedWithInclude = true }
                                        .focusProperties {
                                            up = incRefreshFocus.orDefault()
                                            left = incSearchFieldFocus.orDefault()
                                            right = FocusRequester.Cancel
                                            down = if (uniqueDiscoveredMatches.isNotEmpty()) incFirstMatchFocus.orDefault() else FocusRequester.Cancel
                                        },
                                ) {
                                    Icon(Icons.Default.Search, contentDescription = "Tara", modifier = Modifier.size(18.dp))
                                }
                            }
                        }

                        Spacer(Modifier.height(8.dp))

                        if (discovering && uniqueDiscoveredMatches.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f),
                                contentAlignment = Alignment.Center,
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    CircularProgressIndicator(modifier = Modifier.size(28.dp), strokeWidth = 2.5.dp)
                                    val (done, total) = discoveryProgress
                                    val progressLabel = if (total > 0) {
                                        VesselI18n.tr("details.scanning_sources_progress")
                                            .replace("{done}", "$done")
                                            .replace("{total}", "$total")
                                    } else {
                                        VesselI18n.tr("details.scanning_all_sources")
                                    }
                                    Text(progressLabel, style = MaterialTheme.typography.bodyMedium, color = palette.textMuted)
                                }
                            }
                        } else if (!discovering && uniqueDiscoveredMatches.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f)
                                    .padding(24.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    "Başka hiçbir kaynakta eşleşen başlık bulunamadı.",
                                    color = palette.textMuted,
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                            }
                        } else {
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f)
                                    .focusGroup(),
                                contentPadding = PaddingValues(horizontal = includeHorizontalPad, vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                if (discovering) {
                                    item(key = "discovering-header") {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            modifier = Modifier.padding(bottom = 4.dp),
                                        ) {
                                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                            val (done, total) = discoveryProgress
                                            val progressLabel = if (total > 0) {
                                                VesselI18n.tr("details.scanning_sources_progress")
                                                    .replace("{done}", "$done")
                                                    .replace("{total}", "$total")
                                            } else {
                                                VesselI18n.tr("details.scanning_all_sources")
                                            }
                                            Text(progressLabel, style = MaterialTheme.typography.bodySmall, color = palette.textMuted)
                                        }
                                    }
                                }
                                itemsIndexed(
                                    items = uniqueDiscoveredMatches,
                                    key = { _, m -> "${m.pluginId}:${m.nativeId}" },
                                ) { matchIdx, m ->
                                    val linked = linkedSources.firstOrNull { it.pluginId == m.pluginId && !it.excluded }
                                    // Single focusable row card (non-focusable visual status badge on right)
                                    // so D-pad Up/Down never traps on a duplicate inner button.
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = palette.bgSurface,
                                        border = BorderStroke(
                                            1.dp,
                                            if (linked != null) palette.accent.copy(alpha = 0.55f) else palette.border,
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(12.dp))
                                            .then(if (matchIdx == 0) Modifier.safeFocusRequester(incFirstMatchFocus) else Modifier)
                                            .vesselFocusBorder(RoundedCornerShape(12.dp))
                                            .onFocusChanged { if (it.isFocused) userInteractedWithInclude = true }
                                            .focusProperties {
                                                left = FocusRequester.Cancel
                                                right = FocusRequester.Cancel
                                                if (matchIdx == 0) {
                                                    up = incSearchFieldFocus.orDefault()
                                                }
                                            }
                                            .clickable {
                                                scope.launch {
                                                    val next = if (linked != null) {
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
                                                    linkedSources = repo.setLinkedSources(pluginId, nativeId, next)
                                                }
                                            },
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 14.dp, vertical = 12.dp),
                                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Column(
                                                modifier = Modifier.weight(1f),
                                                verticalArrangement = Arrangement.spacedBy(3.dp),
                                            ) {
                                                Text(
                                                    m.pluginName,
                                                    fontWeight = FontWeight.SemiBold,
                                                    style = MaterialTheme.typography.titleSmall,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                                val confLabel = when (m.confidence) {
                                                    "verified" -> VesselI18n.tr("details.match_verified", "ID Verified")
                                                    "high" -> VesselI18n.tr("details.match_high", "Strict Match")
                                                    else -> VesselI18n.tr("details.match_needs_review", "Needs Review")
                                                }
                                                Text(
                                                    "${m.matchedTitle}${m.year?.let { " ($it)" } ?: ""} · $confLabel (${m.score}%)",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = if (linked != null) palette.accent else palette.textMuted,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                            Surface(
                                                shape = CircleShape,
                                                color = if (linked != null) palette.danger.copy(alpha = 0.16f) else palette.accent.copy(alpha = 0.2f),
                                                modifier = Modifier.size(36.dp),
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    if (linked != null) {
                                                        Icon(
                                                            Icons.Default.Delete,
                                                            contentDescription = VesselI18n.tr("common.remove"),
                                                            tint = palette.danger,
                                                            modifier = Modifier.size(16.dp),
                                                        )
                                                    } else {
                                                        Icon(
                                                            Icons.Default.Check,
                                                            contentDescription = VesselI18n.tr("details.include_btn"),
                                                            tint = palette.accent,
                                                            modifier = Modifier.size(16.dp),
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
            }
    }

    // CloudStream-style Episode Long-Press Action ModalBottomSheet (Görsel 3 — full D-pad support!)
    val sheetEp = longPressedEpisode
    val sheetDetail = detail
    if (sheetEp != null && sheetDetail != null) {
        val isEpWatched = progressFor(sheetEp)?.completed == true
        val epHeader = buildString {
            if (sheetDetail.type != "movie") {
                append("S${sheetEp.season}:B${sheetEp.episode}")
                sheetEp.title?.takeIf { it.isNotBlank() }?.let { append(" $it") }
            } else {
                append(sheetEp.title?.takeIf { it.isNotBlank() } ?: sheetDetail.title)
            }
        }
        androidx.compose.material3.ModalBottomSheet(
            onDismissRequest = { longPressedEpisode = null },
            containerColor = palette.bgSurface,
            contentColor = palette.textPrimary,
        ) {
            @Composable
            fun SheetActionRow(label: String, onClick: () -> Unit) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .vesselFocusBorder(RoundedCornerShape(8.dp))
                        .clickable {
                            longPressedEpisode = null
                            onClick()
                        }
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.bodyLarge,
                        color = palette.textPrimary,
                    )
                }
            }

            fun resolveBestStreamThen(action: (StreamResult, StreamCandidate) -> Unit) {
                scope.launch {
                    runCatching {
                        repo.getStreamsWithExternalIds(
                            pluginId = pluginId,
                            nativeId = nativeId,
                            episodeId = sheetEp.streamId,
                            season = sheetEp.season,
                            episode = sheetEp.episode,
                            absoluteEpisode = sheetEp.absoluteEpisode,
                            isMovie = sheetDetail.type == "movie",
                            externalIds = sheetDetail.externalIds,
                        )
                    }.onSuccess { sr ->
                        val best = sr.streams.firstOrNull { it.isDefault } ?: sr.streams.firstOrNull()
                        if (best == null) {
                            repo.notify(VesselI18n.tr("details.no_streams"))
                        } else {
                            action(sr, best)
                        }
                    }.onFailure { repo.notifyError(it, "Failed to resolve streams") }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = 28.dp),
            ) {
                Text(
                    text = epHeader,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = palette.textPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
                )
                SheetActionRow(VesselI18n.tr("ep_menu.play_here", "Play")) {
                    val savedPos = progressFor(sheetEp)?.takeIf { !it.completed }?.positionMs ?: 0L
                    onPlayStream(sheetDetail, sheetEp, null, 0, savedPos)
                }
                SheetActionRow(VesselI18n.tr("ep_menu.download_subs", "Download subtitles")) {
                    openEpisodeSources(sheetEp)
                }
                SheetActionRow(VesselI18n.tr("ep_menu.reload_links", "Reload links")) {
                    scope.launch {
                        runCatching { repo.clearRuntimeCaches() }
                        val savedPos = progressFor(sheetEp)?.takeIf { !it.completed }?.positionMs ?: 0L
                        onPlayStream(sheetDetail, sheetEp, null, 0, savedPos)
                    }
                }
                SheetActionRow(VesselI18n.tr("ep_menu.play_browser", "Play in browser")) {
                    resolveBestStreamThen { _, best ->
                        runCatching {
                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(best.url))
                            localContext.startActivity(intent)
                        }.onFailure { repo.notifyError(it, "Cannot open browser") }
                    }
                }
                SheetActionRow(VesselI18n.tr("ep_menu.copy_link", "Copy to clipboard")) {
                    resolveBestStreamThen { _, best ->
                        val cm = localContext.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        cm?.setPrimaryClip(ClipData.newPlainText("Vessel Stream URL", best.url))
                        repo.notify(VesselI18n.tr("common.copied", "Copied"))
                    }
                }
                SheetActionRow(VesselI18n.tr("ep_menu.play_external", "Play in external player")) {
                    resolveBestStreamThen { _, best ->
                        runCatching {
                            val intent = Intent(Intent.ACTION_VIEW).apply {
                                setDataAndType(Uri.parse(best.url), "video/*")
                            }
                            localContext.startActivity(intent)
                        }.onFailure { repo.notifyError(it, "No external player found") }
                    }
                }
                SheetActionRow(VesselI18n.tr("ep_menu.mark_up_to_here", "Mark watched up to this episode")) {
                    scope.launch {
                        val upTo = sheetDetail.episodes.filter {
                            it.season < sheetEp.season || (it.season == sheetEp.season && it.episode <= sheetEp.episode)
                        }
                        if (upTo.isNotEmpty()) {
                            runCatching {
                                repo.batchMarkEpisodesWatched(
                                    dev.falsis.vessel.data.BatchMarkEpisodesPayload(
                                        pluginId = pluginId,
                                        nativeId = nativeId,
                                        title = sheetDetail.title,
                                        posterUrl = sheetDetail.poster,
                                        backdropUrl = sheetDetail.backdrop,
                                        episodes = upTo.map {
                                            dev.falsis.vessel.data.EpisodeProgressBatchItem(
                                                streamId = it.streamId,
                                                season = it.season,
                                                episode = it.episode,
                                                absoluteEpisode = it.absoluteEpisode,
                                                episodeTitle = it.title,
                                            )
                                        },
                                        completed = true,
                                    ),
                                )
                                progressList = repo.listMediaWatchProgress(pluginId, nativeId)
                            }.onFailure { repo.notifyError(it, "Failed to mark episodes") }
                        }
                    }
                }
            }
        }
    }

    val dlMenu = downloadedMenuTarget
    if (dlMenu != null) {
        val (dlEp, dlRecord) = dlMenu
        AlertDialog(
            onDismissRequest = { downloadedMenuTarget = null },
            title = {
                Text(
                    dlEp.title?.takeIf { it.isNotBlank() }
                        ?: "${VesselI18n.tr("downloads.episode_label")} ${dlEp.episode}",
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    VesselButton(
                        onClick = {
                            downloadedMenuTarget = null
                            playLocalDownload(dlEp, dlRecord)
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(VesselI18n.tr("downloads.play_offline", "Play Offline"))
                    }
                    if (!isOfflineMode) {
                        VesselOutlinedButton(
                            onClick = {
                                downloadedMenuTarget = null
                                openEpisodeSources(dlEp)
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(VesselI18n.tr("downloads.choose_online_source", "Choose Online Source"))
                        }
                    }
                    VesselOutlinedButton(
                        onClick = {
                            downloadedMenuTarget = null
                            scope.launch {
                                runCatching { repo.deleteDownload(dlRecord.id) }
                                    .onSuccess {
                                        refreshCompletedDownloads()
                                        repo.notify(VesselI18n.tr("downloads.deleted", "Download removed"))
                                    }
                                    .onFailure { repo.notifyError(it, "Delete failed") }
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(VesselI18n.tr("downloads.delete_download", "Delete Download"), color = palette.danger)
                    }
                }
            },
            confirmButton = {
                VesselTextButton(onClick = { downloadedMenuTarget = null }) {
                    Text(VesselI18n.tr("common.close", "Close"))
                }
            },
        )
    }
    }
}
