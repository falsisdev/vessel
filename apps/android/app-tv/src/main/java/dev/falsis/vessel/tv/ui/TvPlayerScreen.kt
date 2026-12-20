package dev.falsis.vessel.tv.ui

import android.net.Uri
import android.graphics.Color as AndroidColor
import android.util.TypedValue
import android.view.KeyEvent as AndroidKeyEvent
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackGroup
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.extractor.DefaultExtractorsFactory
import androidx.media3.extractor.ts.DefaultTsPayloadReaderFactory
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.CaptionStyleCompat
import androidx.media3.ui.PlayerView
import dev.falsis.vessel.data.Episode
import dev.falsis.vessel.data.MediaDetail
import dev.falsis.vessel.data.MediaRef
import dev.falsis.vessel.data.PlaybackProgress
import dev.falsis.vessel.data.StreamCandidate
import dev.falsis.vessel.data.SubtitleTrack
import dev.falsis.vessel.data.VesselRepository
import dev.falsis.vessel.ui.i18n.VesselI18n
import dev.falsis.vessel.ui.theme.LocalVesselPalette
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.max

private const val TV_DEFAULT_UA =
    "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"

data class TvLiveZapChannel(
    val title: String,
    val url: String = "",
    val headers: Map<String, String> = emptyMap(),
    val pluginId: String? = null,
    val nativeId: String? = null,
    val subtitle: String? = null,
    val candidates: List<StreamCandidate> = emptyList(),
)

data class TvPlaybackRequest(
    val pluginId: String,
    val media: MediaDetail? = null,
    val episode: Episode? = null,
    val episodes: List<Episode> = emptyList(),
    val title: String,
    val subtitle: String? = null,
    val streams: List<StreamCandidate> = emptyList(),
    val initialStreamIndex: Int = 0,
    val directUrl: String? = null,
    val isLive: Boolean = false,
    val startPositionMs: Long = 0L,
    val liveChannels: List<TvLiveZapChannel> = emptyList(),
    val initialLiveIndex: Int = 0,
)

private data class TvAudioTrackOption(
    val id: Int,
    val label: String,
    val group: TrackGroup,
    val trackIndex: Int,
)

private enum class TvPlayerDrawerTab {
    NONE,
    SOURCES,
    SUBTITLES,
    AUDIO,
    EPISODES,
    LIVE_CHANNELS,
    SETTINGS,
}

@OptIn(UnstableApi::class)
@Composable
fun TvPlayerScreen(
    repo: VesselRepository,
    request: TvPlaybackRequest,
    onSelectEpisode: (Episode) -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val palette = LocalVesselPalette.current
    val scope = rememberCoroutineScope()
    val prefs by repo.uiPreferences.collectAsState()

    var activeStreams by remember(request) { mutableStateOf(request.streams) }
    var activeStreamIndex by remember(request) {
        mutableIntStateOf(
            request.initialStreamIndex.coerceIn(0, (request.streams.size - 1).coerceAtLeast(0)),
        )
    }
    var activeLiveIndex by remember(request) {
        mutableIntStateOf(
            request.initialLiveIndex.coerceIn(0, (request.liveChannels.size - 1).coerceAtLeast(0)),
        )
    }
    var activeSubtitleIndex by remember(request) { mutableIntStateOf(-1) }
    var forceProxyRetry by remember(request, activeStreamIndex, activeLiveIndex) { mutableStateOf(false) }
    var retryNonce by remember { mutableIntStateOf(0) }
    val attemptedStreamIndices = remember(request, activeLiveIndex, retryNonce) { mutableSetOf<Int>() }
    var switchingStatus by remember(request, activeLiveIndex) { mutableStateOf<String?>(null) }

    var resolvedUrl by remember { mutableStateOf<String?>(null) }
    var resolvedHeaders by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var resolvedKind by remember { mutableStateOf("auto") }
    var resolving by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var loadGeneration by remember { mutableIntStateOf(0) }
    var lastLoadedMediaKey by remember { mutableStateOf("") }

    var isPlaying by remember { mutableStateOf(false) }
    var isBuffering by remember { mutableStateOf(true) }
    var positionMs by remember { mutableLongStateOf(request.startPositionMs.coerceAtLeast(0L)) }
    var durationMs by remember { mutableLongStateOf(0L) }
    var bufferedMs by remember { mutableLongStateOf(0L) }
    var audioTracks by remember { mutableStateOf<List<TvAudioTrackOption>>(emptyList()) }
    var activeAudioTrackId by remember { mutableIntStateOf(0) }
    var playbackSpeed by remember { mutableFloatStateOf(1.0f) }
    var resizeMode by remember { mutableIntStateOf(AspectRatioFrameLayout.RESIZE_MODE_FIT) }
    var playerViewRef by remember { mutableStateOf<PlayerView?>(null) }

    var hudVisible by remember { mutableStateOf(true) }
    var drawerTab by remember { mutableStateOf(TvPlayerDrawerTab.NONE) }

    fun failOverOrShowError(errMsg: String) {
        if (request.isLive && activeStreams.size > 1) {
            attemptedStreamIndices.add(activeStreamIndex)
            val nextIdx = (
                (activeStreamIndex + 1 until activeStreams.size) +
                    (0 until activeStreamIndex)
                ).firstOrNull { it !in attemptedStreamIndices }
            if (nextIdx != null) {
                val failedNum = activeStreamIndex + 1
                switchingStatus = VesselI18n.trf(
                    "tv.live_trying_backup",
                    "n" to failedNum,
                    "next" to (attemptedStreamIndices.size + 1),
                    "total" to activeStreams.size,
                )
                forceProxyRetry = false
                errorMessage = null
                isBuffering = true
                activeStreamIndex = nextIdx
                return
            }
            isBuffering = false
            resolving = false
            switchingStatus = null
            errorMessage = VesselI18n.tr("tv.live_all_sources_failed")
            hudVisible = true
            return
        }
        isBuffering = false
        resolving = false
        switchingStatus = null
        errorMessage = if (request.isLive) VesselI18n.tr("tv.live_all_sources_failed") else errMsg
        hudVisible = true
    }

    // Auto-retry live playback if the user approves a Domain Access Request from inside the player
    LaunchedEffect(Unit) {
        repo.domainGranted.collect {
            if (request.isLive) {
                attemptedStreamIndices.clear()
                switchingStatus = null
                errorMessage = null
                retryNonce++
            }
        }
    }
    var seekBadgeText by remember { mutableStateOf<String?>(null) }
    var seekTick by remember { mutableIntStateOf(0) }
    var hudTick by remember { mutableIntStateOf(0) }
    var autoNextCountdown by remember { mutableStateOf<Int?>(null) }

    val rootFocusRequester = remember { FocusRequester() }
    val drawerFocusRequester = remember { FocusRequester() }

    // Hardened HTTP DataSource with cross-protocol redirects & generous timeouts (mirrors mobile ExoPlayerController!)
    val httpFactory = remember {
        DefaultHttpDataSource.Factory()
            .setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(15_000)
            .setReadTimeoutMs(60_000)
            .setUserAgent(TV_DEFAULT_UA)
    }

    val exoPlayer = remember {
        val extractorsFactory = DefaultExtractorsFactory()
            .setTsExtractorFlags(
                DefaultTsPayloadReaderFactory.FLAG_ALLOW_NON_IDR_KEYFRAMES or
                    DefaultTsPayloadReaderFactory.FLAG_DETECT_ACCESS_UNITS,
            )
            .setTsExtractorTimestampSearchBytes(4000 * 188)
        val renderersFactory = DefaultRenderersFactory(context)
            .setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON)
        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(10_000, 24_000, 1_500, 3_000)
            .setTargetBufferBytes(16 * 1024 * 1024)
            .setPrioritizeTimeOverSizeThresholds(false)
            .build()
        ExoPlayer.Builder(context, renderersFactory)
            .setLoadControl(loadControl)
            .setMediaSourceFactory(DefaultMediaSourceFactory(httpFactory, extractorsFactory))
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                    .build(),
                true,
            )
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .build()
            .apply { playWhenReady = true }
    }

    val currentStream: StreamCandidate? = activeStreams.getOrNull(activeStreamIndex)
    val availableSubtitles: List<SubtitleTrack> = remember(currentStream) {
        currentStream?.subtitles ?: emptyList()
    }
    val currentLiveChannel = remember(request, activeLiveIndex) {
        if (request.isLive) request.liveChannels.getOrNull(activeLiveIndex) else null
    }
    val currentTitle = currentLiveChannel?.title?.takeIf { it.isNotBlank() } ?: request.title
    val currentSubtitle = currentLiveChannel?.subtitle?.takeIf { it.isNotBlank() }
        ?: request.subtitle
        ?: currentStream?.label?.takeIf { it.isNotBlank() }

    val nextEpisode = remember(request.episode, request.episodes, request.isLive) {
        if (request.isLive) return@remember null
        val cur = request.episode ?: return@remember null
        val idx = request.episodes.indexOfFirst { it.streamId == cur.streamId }
        if (idx >= 0 && idx + 1 < request.episodes.size) request.episodes[idx + 1] else null
    }

    fun saveProgressNow() {
        val media = request.media ?: return
        if (request.isLive) return
        val pos = max(0L, exoPlayer.currentPosition)
        val dur = max(0L, exoPlayer.duration)
        if (pos < 5000L) return
        val threshold = (prefs.playback.watchedThresholdPercent.coerceIn(70, 99)) / 100f
        scope.launch {
            runCatching {
                repo.recordProgress(
                    PlaybackProgress(
                        media = MediaRef(request.pluginId, media.nativeId),
                        streamId = request.episode?.streamId ?: media.nativeId,
                        season = request.episode?.season ?: 0,
                        episode = request.episode?.episode ?: 0,
                        title = media.title,
                        posterUrl = media.poster,
                        backdropUrl = media.backdrop,
                        episodeTitle = request.episode?.title,
                        positionMs = pos,
                        durationMs = dur,
                        completed = dur > 0L && pos.toFloat() / dur.toFloat() >= threshold,
                    ),
                )
            }
        }
    }

    // Lifecycle: pause & persist progress on background
    DisposableEffect(lifecycleOwner, exoPlayer) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE || event == Lifecycle.Event.ON_STOP) {
                saveProgressNow()
                exoPlayer.pause()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Apply subtitle styling preferences to ExoPlayer SubtitleView
    LaunchedEffect(playerViewRef, prefs.subtitles) {
        val view = playerViewRef ?: return@LaunchedEffect
        val sp = prefs.subtitles
        val fgColor = runCatching { AndroidColor.parseColor(sp.textColor) }.getOrDefault(AndroidColor.WHITE)
        val bgAlpha = ((sp.backgroundOpacity.coerceIn(0, 100) / 100f) * 255).toInt().coerceIn(0, 255)
        val bgColor = AndroidColor.argb(bgAlpha, 8, 10, 16)
        view.subtitleView?.apply {
            setFixedTextSize(TypedValue.COMPLEX_UNIT_SP, (sp.fontSizePx * 0.72f).coerceIn(14f, 34f))
            setStyle(
                CaptionStyleCompat(
                    fgColor,
                    bgColor,
                    AndroidColor.TRANSPARENT,
                    CaptionStyleCompat.EDGE_TYPE_OUTLINE,
                    AndroidColor.BLACK,
                    null,
                ),
            )
            setBottomPaddingFraction(0.06f)
        }
    }

    // Step 1: Resolve candidate URL cleanly with generation guard (zero race conditions!)
    LaunchedEffect(request, activeStreamIndex, activeLiveIndex, forceProxyRetry, retryNonce) {
        val gen = ++loadGeneration
        errorMessage = null
        resolving = true
        isBuffering = true
        autoNextCountdown = null

        val outcome = runCatching {
            val zappedToDifferentChannel = request.isLive &&
                request.liveChannels.isNotEmpty() &&
                activeLiveIndex != request.initialLiveIndex

            val targetCandidate: StreamCandidate? = when {
                zappedToDifferentChannel -> {
                    val ch = request.liveChannels[activeLiveIndex]
                    if (ch.candidates.isNotEmpty()) {
                        activeStreams = ch.candidates
                        val pref = repo.getPreferredLiveStreamIndex(
                            ch.pluginId ?: request.pluginId,
                            ch.nativeId ?: ch.url,
                            ch.nativeId ?: ch.url,
                            ch.candidates,
                        )
                        activeStreamIndex = pref
                        ch.candidates.getOrNull(pref) ?: ch.candidates.first()
                    } else if (!ch.pluginId.isNullOrBlank() && !ch.nativeId.isNullOrBlank()) {
                        val sr = repo.getStreams(ch.pluginId, ch.nativeId)
                        if (sr.streams.isEmpty()) throw IllegalStateException(VesselI18n.trf("tv.player_no_channel_stream", "title" to ch.title))
                        activeStreams = sr.streams
                        val pref = repo.getPreferredLiveStreamIndex(ch.pluginId, ch.nativeId, ch.nativeId, sr.streams)
                        activeStreamIndex = pref
                        sr.streams.getOrNull(pref) ?: sr.streams.first()
                    } else {
                        StreamCandidate(url = ch.url, label = ch.title, headers = ch.headers)
                    }
                }
                activeStreams.isNotEmpty() -> activeStreams.getOrNull(activeStreamIndex) ?: activeStreams.first()
                !request.directUrl.isNullOrBlank() -> StreamCandidate(url = request.directUrl, label = request.title)
                else -> null
            }

            if (targetCandidate == null || targetCandidate.url.isBlank()) {
                throw IllegalStateException(VesselI18n.tr("tv.player_no_playable_url"))
            }

            val shouldProxy = forceProxyRetry ||
                targetCandidate.headers.isNotEmpty() ||
                "requires_proxy" in targetCandidate.flags

            val finalCand = if (shouldProxy && "requires_proxy" !in targetCandidate.flags) {
                targetCandidate.copy(flags = targetCandidate.flags + "requires_proxy")
            } else {
                targetCandidate
            }

            val playUrl = if (shouldProxy) {
                repo.preparePlaybackUrl(finalCand)
            } else {
                runCatching { repo.preparePlaybackUrl(finalCand) }.getOrDefault(finalCand.url)
            }
            Triple(playUrl, if (shouldProxy) emptyMap() else finalCand.headers, finalCand.kind)
        }

        if (gen != loadGeneration) return@LaunchedEffect

        outcome.onSuccess { (url, headers, kind) ->
            resolvedUrl = url
            resolvedHeaders = headers
            resolvedKind = kind
            resolving = false
        }.onFailure { err ->
            if (repo.enqueueDomainPromptFromError(err)) {
                resolving = false
                isBuffering = false
                hudVisible = true
            } else {
                failOverOrShowError(err.message ?: VesselI18n.tr("tv.player_prepare_failed"))
            }
        }
    }

    // Smart stall watchdog for Live TV: NEVER cut off a stream that is already receiving data or READY!
    // Real HTTP/DNS/format errors already fail over instantly via onPlayerError.
    LaunchedEffect(request.isLive, resolvedUrl, resolving, activeStreamIndex, activeLiveIndex, forceProxyRetry, retryNonce) {
        if (!request.isLive || resolving || resolvedUrl == null || errorMessage != null) return@LaunchedEffect
        val targetUrl = resolvedUrl
        val targetIdx = activeStreamIndex
        delay(14_000L)
        val hasReceivedAnyData = exoPlayer.playbackState == Player.STATE_READY ||
            exoPlayer.isPlaying ||
            exoPlayer.bufferedPosition > 0L ||
            exoPlayer.totalBufferedDuration > 0L
        if (!hasReceivedAnyData && resolvedUrl == targetUrl && activeStreamIndex == targetIdx && errorMessage == null) {
            val curCand = activeStreams.getOrNull(activeStreamIndex)
            val alreadyProxied = forceProxyRetry || curCand?.headers?.isNotEmpty() == true || (curCand != null && "requires_proxy" in curCand.flags)
            if (!alreadyProxied) {
                forceProxyRetry = true
            } else {
                failOverOrShowError(VesselI18n.tr("tv.live_all_sources_failed"))
            }
        }
    }

    // Step 2: Load into ExoPlayer cleanly (preserve position ONLY when toggling subtitles on the same media!)
    LaunchedEffect(resolvedUrl, activeSubtitleIndex, resolvedKind, retryNonce) {
        val url = resolvedUrl ?: return@LaunchedEffect
        val mediaKey = if (request.isLive) {
            "live:$activeLiveIndex:$url"
        } else {
            "vod:${request.episode?.streamId ?: request.title}:$url"
        }
        val sameMedia = mediaKey == lastLoadedMediaKey
        val resumeAt = when {
            request.isLive -> 0L
            sameMedia && exoPlayer.currentPosition > 2000L -> exoPlayer.currentPosition
            else -> request.startPositionMs.coerceAtLeast(0L)
        }
        lastLoadedMediaKey = mediaKey

        if (resolvedHeaders.isNotEmpty()) {
            val ua = resolvedHeaders.entries.firstOrNull { it.key.equals("user-agent", ignoreCase = true) }?.value ?: TV_DEFAULT_UA
            httpFactory.setUserAgent(ua)
            httpFactory.setDefaultRequestProperties(resolvedHeaders.filterKeys { !it.equals("user-agent", ignoreCase = true) })
        } else {
            httpFactory.setUserAgent(TV_DEFAULT_UA)
            httpFactory.setDefaultRequestProperties(emptyMap())
        }

        val lower = url.lowercase(Locale.US)
        val mimeType = when {
            resolvedKind.equals("hls", true) || lower.contains(".m3u8") -> MimeTypes.APPLICATION_M3U8
            resolvedKind.equals("dash", true) || lower.contains(".mpd") -> MimeTypes.APPLICATION_MPD
            else -> null
        }

        val builder = MediaItem.Builder().setUri(Uri.parse(url))
        if (mimeType != null) builder.setMimeType(mimeType)

        val sub = availableSubtitles.getOrNull(activeSubtitleIndex)
        val subUrl = sub?.source?.url
        if (sub != null && !subUrl.isNullOrBlank()) {
            val subMime = when {
                subUrl.contains(".vtt", true) || sub.format.equals("vtt", true) -> MimeTypes.TEXT_VTT
                subUrl.contains(".ass", true) || subUrl.contains(".ssa", true) -> MimeTypes.TEXT_SSA
                else -> MimeTypes.APPLICATION_SUBRIP
            }
            builder.setSubtitleConfigurations(
                listOf(
                    MediaItem.SubtitleConfiguration.Builder(Uri.parse(subUrl))
                        .setMimeType(subMime)
                        .setLanguage(sub.lang.ifBlank { "und" })
                        .setLabel(sub.label.ifBlank { sub.lang })
                        .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
                        .build(),
                ),
            )
        }

        isBuffering = true
        errorMessage = null
        exoPlayer.stop()
        if (!request.isLive && resumeAt > 2000L) {
            exoPlayer.setMediaItem(builder.build(), resumeAt)
        } else {
            exoPlayer.setMediaItem(builder.build())
        }
        exoPlayer.prepare()
        exoPlayer.playbackParameters = exoPlayer.playbackParameters.withSpeed(if (request.isLive) 1.0f else playbackSpeed)
        exoPlayer.playWhenReady = true
    }

    // Player Listener with Live Window Recovery + Automatic Proxy Fallback + Clean Buffering State
    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
                if (playing) {
                    isBuffering = false
                    errorMessage = null
                }
            }

            override fun onPlaybackStateChanged(state: Int) {
                when (state) {
                    Player.STATE_BUFFERING -> isBuffering = !isPlaying || exoPlayer.bufferedPosition <= exoPlayer.currentPosition + 250L
                    Player.STATE_READY -> {
                        isBuffering = false
                        errorMessage = null
                        switchingStatus = null
                        if (request.isLive && activeStreams.isNotEmpty()) {
                            attemptedStreamIndices.clear()
                            val curCand = activeStreams.getOrNull(activeStreamIndex)
                            val ch = request.liveChannels.getOrNull(activeLiveIndex)
                            repo.savePreferredLiveStream(
                                pluginId = ch?.pluginId ?: request.pluginId,
                                nativeId = ch?.nativeId ?: request.media?.nativeId,
                                streamId = request.episode?.streamId ?: ch?.nativeId,
                                candidate = curCand,
                                index = activeStreamIndex,
                            )
                        }
                        val d = exoPlayer.duration
                        if (d > 0L) durationMs = d
                    }
                    Player.STATE_ENDED -> {
                        isBuffering = false
                        if (!request.isLive && nextEpisode != null && prefs.playback.autoNextDelaySecs > 0) {
                            autoNextCountdown = prefs.playback.autoNextDelaySecs
                        }
                    }
                    else -> Unit
                }
            }

            override fun onTracksChanged(tracks: Tracks) {
                val found = mutableListOf<TvAudioTrackOption>()
                var idx = 0
                tracks.groups.forEach { group ->
                    if (group.type == C.TRACK_TYPE_AUDIO) {
                        for (i in 0 until group.length) {
                            if (!group.isTrackSupported(i)) continue
                            val fmt = group.getTrackFormat(i)
                            val label = listOfNotNull(
                                fmt.label?.takeIf { it.isNotBlank() },
                                fmt.language?.takeIf { it.isNotBlank() && it != "und" }?.uppercase(Locale.US),
                                if (fmt.channelCount > 0) "${fmt.channelCount}ch" else null,
                            ).joinToString(" • ").ifBlank { VesselI18n.trf("tv.player_audio_track", "n" to (idx + 1)) }
                            if (group.isTrackSelected(i)) activeAudioTrackId = idx
                            found += TvAudioTrackOption(idx, label, group.mediaTrackGroup, i)
                            idx++
                        }
                    }
                }
                audioTracks = found
            }

            override fun onPlayerError(error: PlaybackException) {
                if (error.errorCode == PlaybackException.ERROR_CODE_BEHIND_LIVE_WINDOW) {
                    isBuffering = true
                    errorMessage = null
                    exoPlayer.seekToDefaultPosition()
                    exoPlayer.prepare()
                    exoPlayer.playWhenReady = true
                    return
                }
                // Automatic 1-shot proxy fallback ONLY if stream wasn't already proxied
                val curCand = activeStreams.getOrNull(activeStreamIndex)
                val alreadyProxied = forceProxyRetry || curCand?.headers?.isNotEmpty() == true || (curCand != null && "requires_proxy" in curCand.flags)
                if (!alreadyProxied && activeStreams.isNotEmpty()) {
                    forceProxyRetry = true
                    return
                }
                failOverOrShowError(
                    VesselI18n.trf("tv.player_error_prefix", "msg" to (error.localizedMessage ?: error.errorCodeName)),
                )
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            saveProgressNow()
            exoPlayer.removeListener(listener)
            playerViewRef?.player = null
            exoPlayer.release()
        }
    }

    // Periodic position / buffer ticker + progress save
    LaunchedEffect(exoPlayer) {
        var ticks = 0
        while (true) {
            delay(500L)
            positionMs = max(0L, exoPlayer.currentPosition)
            bufferedMs = max(positionMs, exoPlayer.bufferedPosition)
            val d = exoPlayer.duration
            if (d > 0L) durationMs = d
            ticks++
            if (!request.isLive && ticks % 24 == 0) {
                saveProgressNow()
            }
        }
    }

    // Auto-next countdown
    LaunchedEffect(autoNextCountdown) {
        val c = autoNextCountdown ?: return@LaunchedEffect
        if (c <= 0) {
            autoNextCountdown = null
            nextEpisode?.let { onSelectEpisode(it) }
        } else {
            delay(1000L)
            if (autoNextCountdown == c) autoNextCountdown = c - 1
        }
    }

    // Auto-hide HUD
    LaunchedEffect(hudVisible, hudTick, drawerTab, isPlaying, errorMessage) {
        if (hudVisible && drawerTab == TvPlayerDrawerTab.NONE && isPlaying && errorMessage == null) {
            delay(4500L)
            hudVisible = false
        }
    }

    LaunchedEffect(seekTick) {
        if (seekBadgeText != null) {
            delay(1100L)
            seekBadgeText = null
        }
    }

    LaunchedEffect(drawerTab) {
        if (drawerTab == TvPlayerDrawerTab.NONE) {
            runCatching { rootFocusRequester.requestFocus() }
        } else {
            delay(80)
            runCatching { drawerFocusRequester.requestFocus() }
        }
    }

    fun seekBy(deltaMs: Long) {
        if (request.isLive) return
        val target = (exoPlayer.currentPosition + deltaMs).coerceIn(0L, max(exoPlayer.duration, 0L))
        exoPlayer.seekTo(target)
        positionMs = target
        val sec = deltaMs / 1000L
        seekBadgeText = if (sec > 0) "+${sec}s" else "${sec}s"
        seekTick++
        hudVisible = true
        hudTick++
    }

    fun togglePlayPause() {
        if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
        hudVisible = true
        hudTick++
    }

    fun zapLive(delta: Int) {
        if (!request.isLive || request.liveChannels.size <= 1) return
        val size = request.liveChannels.size
        activeLiveIndex = ((activeLiveIndex + delta) % size + size) % size
        hudVisible = true
        hudTick++
    }

    BackHandler(enabled = true) {
        when {
            autoNextCountdown != null -> autoNextCountdown = null
            drawerTab != TvPlayerDrawerTab.NONE -> {
                drawerTab = TvPlayerDrawerTab.NONE
                hudVisible = true
                hudTick++
            }
            hudVisible && errorMessage == null -> hudVisible = false
            else -> onBack()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .focusRequester(rootFocusRequester)
            .focusable()
            .onPreviewKeyEvent { keyEvent ->
                if (keyEvent.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                val code = keyEvent.nativeKeyEvent.keyCode

                if (code == AndroidKeyEvent.KEYCODE_BACK || code == AndroidKeyEvent.KEYCODE_ESCAPE) {
                    when {
                        autoNextCountdown != null -> {
                            autoNextCountdown = null
                            true
                        }
                        drawerTab != TvPlayerDrawerTab.NONE -> {
                            drawerTab = TvPlayerDrawerTab.NONE
                            true
                        }
                        hudVisible -> {
                            hudVisible = false
                            true
                        }
                        else -> {
                            onBack()
                            true
                        }
                    }
                } else if (drawerTab != TvPlayerDrawerTab.NONE) {
                    false
                } else {
                    when (code) {
                        AndroidKeyEvent.KEYCODE_DPAD_LEFT, AndroidKeyEvent.KEYCODE_MEDIA_REWIND -> {
                            if (request.isLive) zapLive(-1) else seekBy(-10_000L)
                            true
                        }
                        AndroidKeyEvent.KEYCODE_DPAD_RIGHT, AndroidKeyEvent.KEYCODE_MEDIA_FAST_FORWARD -> {
                            if (request.isLive) zapLive(1) else seekBy(10_000L)
                            true
                        }
                        AndroidKeyEvent.KEYCODE_DPAD_CENTER, AndroidKeyEvent.KEYCODE_ENTER,
                        AndroidKeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, AndroidKeyEvent.KEYCODE_SPACE,
                        -> {
                            if (autoNextCountdown != null) {
                                autoNextCountdown = null
                                nextEpisode?.let { onSelectEpisode(it) }
                            } else {
                                togglePlayPause()
                            }
                            true
                        }
                        AndroidKeyEvent.KEYCODE_DPAD_DOWN -> {
                            hudVisible = true
                            hudTick++
                            drawerTab = when {
                                request.isLive && request.liveChannels.isNotEmpty() -> TvPlayerDrawerTab.LIVE_CHANNELS
                                activeStreams.size > 1 -> TvPlayerDrawerTab.SOURCES
                                availableSubtitles.isNotEmpty() -> TvPlayerDrawerTab.SUBTITLES
                                request.episodes.isNotEmpty() -> TvPlayerDrawerTab.EPISODES
                                else -> TvPlayerDrawerTab.SETTINGS
                            }
                            true
                        }
                        AndroidKeyEvent.KEYCODE_DPAD_UP -> {
                            hudVisible = !hudVisible
                            hudTick++
                            true
                        }
                        AndroidKeyEvent.KEYCODE_CHANNEL_UP -> {
                            zapLive(1)
                            true
                        }
                        AndroidKeyEvent.KEYCODE_CHANNEL_DOWN -> {
                            zapLive(-1)
                            true
                        }
                        else -> false
                    }
                }
            },
    ) {
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    player = exoPlayer
                    useController = false
                    keepScreenOn = true
                    this.resizeMode = resizeMode
                    playerViewRef = this
                }
            },
            update = { view ->
                view.resizeMode = resizeMode
                if (view.player !== exoPlayer) view.player = exoPlayer
            },
            modifier = Modifier.fillMaxSize(),
        )

        // Buffering / Resolving indicator (keep centered when drawer is closed; don't hide behind drawer)
        if ((resolving || isBuffering) && errorMessage == null && drawerTab == TvPlayerDrawerTab.NONE) {
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color.Black.copy(alpha = 0.52f))
                    .padding(horizontal = 22.dp, vertical = 16.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    CircularProgressIndicator(color = palette.accent, strokeWidth = 3.dp, modifier = Modifier.size(26.dp))
                    Text(
                        text = switchingStatus ?: if (resolving) VesselI18n.tr("tv.player_preparing") else VesselI18n.tr("common.loading"),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = Color.White,
                    )
                }
            }
        }

        // Seek pill (-10s / +10s)
        AnimatedVisibility(
            visible = seekBadgeText != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.Center),
        ) {
            Surface(color = Color.Black.copy(alpha = 0.80f), shape = RoundedCornerShape(999.dp)) {
                Row(
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = if (seekBadgeText?.startsWith("-") == true) Icons.Rounded.FastRewind else Icons.Rounded.FastForward,
                        contentDescription = null,
                        tint = Color.White,
                    )
                    Text(seekBadgeText.orEmpty(), fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Color.White)
                }
            }
        }

        // Auto-next countdown banner
        autoNextCountdown?.let { sec ->
            nextEpisode?.let { nextEp ->
                Surface(
                    color = Color(0xEE111420),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.6f)),
                    modifier = Modifier.align(Alignment.BottomEnd).padding(40.dp),
                ) {
                    Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(VesselI18n.trf("tv.next_ep_countdown", "sec" to sec), fontSize = 12.sp, fontWeight = FontWeight.Bold, color = palette.accent)
                        Text("S%02dE%02d · %s".format(nextEp.season, nextEp.episode, nextEp.title ?: VesselI18n.trf("tv.episode_n", "n" to nextEp.episode)), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
                        Text(VesselI18n.tr("tv.next_ep_hint"), fontSize = 11.sp, color = Color.White.copy(alpha = 0.65f))
                    }
                }
            }
        }

        // Error overlay
        if (errorMessage != null) {
            Surface(
                color = Color(0xF0131622),
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, Color(0xFFEF4444).copy(alpha = 0.45f)),
                modifier = Modifier.align(Alignment.Center).padding(32.dp),
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(VesselI18n.tr("tv.player_error_title"), fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Color(0xFFFCA5A5))
                    Text(errorMessage.orEmpty(), fontSize = 13.sp, color = Color.White.copy(alpha = 0.82f))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        TvPrimaryButton(
                            label = VesselI18n.tr("common.retry"),
                            icon = Icons.Rounded.Refresh,
                            onClick = {
                                forceProxyRetry = true
                                retryNonce++
                            },
                        )
                        if (activeStreams.size > 1) {
                            TvSecondaryButton(
                                label = VesselI18n.tr("tv.switch_source"),
                                icon = Icons.Rounded.Settings,
                                onClick = { drawerTab = TvPlayerDrawerTab.SOURCES },
                            )
                        }
                        TvSecondaryButton(
                            label = VesselI18n.tr("common.back"),
                            icon = Icons.AutoMirrored.Rounded.ArrowBack,
                            onClick = onBack,
                        )
                    }
                }
            }
        }

        // Cinematic Top + Bottom HUD
        AnimatedVisibility(
            visible = hudVisible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize(),
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                // Top Bar
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.88f), Color.Transparent)))
                        .padding(horizontal = 42.dp, vertical = 24.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(currentTitle, fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            if (!currentSubtitle.isNullOrBlank()) {
                                Text(currentSubtitle, fontSize = 13.sp, color = Color.White.copy(alpha = 0.74f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                        Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .onPreviewKeyEvent { ev ->
                                if (ev.type == KeyEventType.KeyDown && ev.nativeKeyEvent.keyCode == AndroidKeyEvent.KEYCODE_DPAD_UP) {
                                    drawerTab = TvPlayerDrawerTab.NONE
                                    hudVisible = true
                                    hudTick++
                                    true
                                } else false
                            },
                    ) {
                            currentStream?.quality?.takeIf { it.isNotBlank() }?.let { q ->
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(Color.White.copy(alpha = 0.16f))
                                        .padding(horizontal = 9.dp, vertical = 4.dp),
                                ) {
                                    Text(q, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White)
                                }
                            }
                            if (request.isLive) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(Color(0xFFDC2626))
                                        .padding(horizontal = 12.dp, vertical = 5.dp),
                                ) {
                                    Text("● ${VesselI18n.tr("tv.live_badge")}", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White)
                                }
                            }
                        }
                    }
                }

                // Bottom Bar (when drawer is closed)
                if (drawerTab == TvPlayerDrawerTab.NONE) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.BottomCenter)
                            .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.92f))))
                            .padding(horizontal = 42.dp, vertical = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        if (!request.isLive && durationMs > 0L) {
                            val prog = (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
                            val buf = (bufferedMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
                            Box(modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(999.dp)).background(Color.White.copy(alpha = 0.2f))) {
                                Box(modifier = Modifier.fillMaxWidth(buf).height(6.dp).background(Color.White.copy(alpha = 0.35f)))
                                Box(modifier = Modifier.fillMaxWidth(prog).height(6.dp).background(palette.accent))
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(formatPlayerTime(positionMs), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
                                Text(formatPlayerTime(durationMs), fontSize = 12.sp, color = Color.White.copy(alpha = 0.7f))
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Box(
                                    modifier = Modifier.size(38.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.18f)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(22.dp),
                                    )
                                }
                                Text(
                                    text = if (request.isLive) {
                                        VesselI18n.tr("tv.live_hud_hint")
                                    } else {
                                        VesselI18n.tr("tv.vod_hud_hint")
                                    },
                                    fontSize = 12.sp,
                                    color = Color.White.copy(alpha = 0.80f),
                                )
                            }
                            if (nextEpisode != null) {
                                Text(
                                    text = VesselI18n.trf("tv.live_next", "title" to "E${nextEpisode.episode} ${nextEpisode.title.orEmpty()}"),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = palette.accent,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }

        // Bottom Cinematic Drawer
        AnimatedVisibility(
            visible = drawerTab != TvPlayerDrawerTab.NONE,
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth(),
        ) {
            Surface(
                color = Color(0xF510131D),
                shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.10f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 40.dp, vertical = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .onPreviewKeyEvent { ev ->
                                if (ev.type == KeyEventType.KeyDown && ev.nativeKeyEvent.keyCode == AndroidKeyEvent.KEYCODE_DPAD_UP) {
                                    drawerTab = TvPlayerDrawerTab.NONE
                                    hudVisible = true
                                    hudTick++
                                    true
                                } else false
                            },
                    ) {
                        if (activeStreams.isNotEmpty()) {
                            TvFilterChip("${VesselI18n.tr("tv.sources_btn")} (${activeStreams.size})", drawerTab == TvPlayerDrawerTab.SOURCES, Icons.Rounded.Settings) { drawerTab = TvPlayerDrawerTab.SOURCES }
                        }
                        if (!request.isLive) {
                            TvFilterChip(VesselI18n.trf("tv.player_subtitles_tab", "count" to availableSubtitles.size), drawerTab == TvPlayerDrawerTab.SUBTITLES, Icons.Rounded.Subtitles) { drawerTab = TvPlayerDrawerTab.SUBTITLES }
                        }
                        if (audioTracks.isNotEmpty()) {
                            TvFilterChip(VesselI18n.trf("tv.player_audio_tab", "count" to audioTracks.size), drawerTab == TvPlayerDrawerTab.AUDIO, Icons.Rounded.Audiotrack) { drawerTab = TvPlayerDrawerTab.AUDIO }
                        }
                        if (request.episodes.isNotEmpty() && !request.isLive) {
                            TvFilterChip(VesselI18n.trf("tv.player_episodes_tab", "count" to request.episodes.size), drawerTab == TvPlayerDrawerTab.EPISODES, Icons.AutoMirrored.Rounded.PlaylistPlay) { drawerTab = TvPlayerDrawerTab.EPISODES }
                        }
                        if (request.isLive && request.liveChannels.isNotEmpty()) {
                            TvFilterChip(VesselI18n.trf("tv.player_channels_tab", "count" to request.liveChannels.size), drawerTab == TvPlayerDrawerTab.LIVE_CHANNELS, Icons.Rounded.LiveTv) { drawerTab = TvPlayerDrawerTab.LIVE_CHANNELS }
                        }
                        TvFilterChip(VesselI18n.tr("tv.player_view_speed"), drawerTab == TvPlayerDrawerTab.SETTINGS, Icons.Rounded.AspectRatio) { drawerTab = TvPlayerDrawerTab.SETTINGS }
                        Spacer(Modifier.weight(1f))
                        if (nextEpisode != null) {
                            TvPrimaryButton(VesselI18n.tr("tv.player_next_ep"), Icons.Rounded.SkipNext) {
                                drawerTab = TvPlayerDrawerTab.NONE
                                onSelectEpisode(nextEpisode)
                            }
                        }
                        TvSecondaryButton(
                            label = VesselI18n.tr("common.close"),
                            icon = Icons.Rounded.Close,
                            onClick = {
                                drawerTab = TvPlayerDrawerTab.NONE
                                hudVisible = true
                                hudTick++
                            },
                        )
                    }

                    when (drawerTab) {
                        TvPlayerDrawerTab.SOURCES -> {
                            LazyRow(modifier = Modifier.tvLazyFocusPassThrough(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                itemsIndexed(activeStreams) { idx, stream ->
                                    TvDrawerOptionCard(
                                        title = stream.label.ifBlank { VesselI18n.trf("tv.source_n", "n" to (idx + 1)) },
                                        subtitle = listOfNotNull(stream.pluginName, stream.quality, stream.kind.uppercase(Locale.US)).joinToString(" • "),
                                        selected = idx == activeStreamIndex,
                                        modifier = if (idx == 0) Modifier.focusRequester(drawerFocusRequester) else Modifier,
                                        onClick = {
                                            attemptedStreamIndices.clear()
                                            switchingStatus = null
                                            forceProxyRetry = false
                                            errorMessage = null
                                            activeStreamIndex = idx
                                            activeSubtitleIndex = -1
                                            if (request.isLive) {
                                                val mediaId = currentLiveChannel?.nativeId ?: request.media?.nativeId ?: request.title
                                                repo.savePreferredLiveStream(request.pluginId, mediaId, mediaId, stream, idx)
                                            } else if (request.media != null && request.episode != null && prefs.playback.rememberLastEpisodeSource) {
                                                repo.saveLastEpisodeSource(request.pluginId, request.media.nativeId, request.episode.streamId, stream, idx)
                                            }
                                            drawerTab = TvPlayerDrawerTab.NONE
                                        },
                                    )
                                }
                            }
                        }

                        TvPlayerDrawerTab.SUBTITLES -> {
                            LazyRow(modifier = Modifier.tvLazyFocusPassThrough(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                item {
                                    TvDrawerOptionCard(
                                        title = VesselI18n.tr("tv.banner_off"),
                                        subtitle = VesselI18n.tr("tv.player_hide_subs"),
                                        selected = activeSubtitleIndex == -1,
                                        modifier = Modifier.focusRequester(drawerFocusRequester),
                                        onClick = {
                                            activeSubtitleIndex = -1
                                            drawerTab = TvPlayerDrawerTab.NONE
                                        },
                                    )
                                }
                                itemsIndexed(availableSubtitles) { idx, sub ->
                                    TvDrawerOptionCard(
                                        title = sub.label.ifBlank { sub.lang.uppercase(Locale.US) },
                                        subtitle = sub.lang.uppercase(Locale.US),
                                        selected = idx == activeSubtitleIndex,
                                        onClick = {
                                            activeSubtitleIndex = idx
                                            drawerTab = TvPlayerDrawerTab.NONE
                                        },
                                    )
                                }
                            }
                        }

                        TvPlayerDrawerTab.AUDIO -> {
                            LazyRow(modifier = Modifier.tvLazyFocusPassThrough(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                itemsIndexed(audioTracks) { idx, tr ->
                                    TvDrawerOptionCard(
                                        title = tr.label,
                                        subtitle = VesselI18n.trf("tv.player_audio_track", "n" to (tr.id + 1)),
                                        selected = tr.id == activeAudioTrackId,
                                        modifier = if (idx == 0) Modifier.focusRequester(drawerFocusRequester) else Modifier,
                                        onClick = {
                                            activeAudioTrackId = tr.id
                                            exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
                                                .buildUpon()
                                                .setOverrideForType(TrackSelectionOverride(tr.group, tr.trackIndex))
                                                .build()
                                            drawerTab = TvPlayerDrawerTab.NONE
                                        },
                                    )
                                }
                            }
                        }

                        TvPlayerDrawerTab.EPISODES -> {
                            LazyRow(modifier = Modifier.tvLazyFocusPassThrough(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                itemsIndexed(request.episodes) { idx, ep ->
                                    val isCur = ep.streamId == request.episode?.streamId
                                    TvDrawerOptionCard(
                                        title = "S%02d · E%02d".format(ep.season, ep.episode),
                                        subtitle = ep.title?.ifBlank { null } ?: VesselI18n.trf("tv.episode_n", "n" to ep.episode),
                                        selected = isCur,
                                        modifier = if (idx == 0) Modifier.focusRequester(drawerFocusRequester) else Modifier,
                                        onClick = {
                                            drawerTab = TvPlayerDrawerTab.NONE
                                            if (!isCur) onSelectEpisode(ep)
                                        },
                                    )
                                }
                            }
                        }

                        TvPlayerDrawerTab.LIVE_CHANNELS -> {
                            LazyColumn(
                                modifier = Modifier.tvLazyFocusPassThrough().height(210.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                itemsIndexed(request.liveChannels) { idx, ch ->
                                    TvDrawerOptionCard(
                                        title = ch.title,
                                        subtitle = if (idx == activeLiveIndex) VesselI18n.tr("tv.player_now_playing") else (ch.subtitle ?: VesselI18n.trf("tv.channel_n", "n" to (idx + 1))),
                                        selected = idx == activeLiveIndex,
                                        modifier = Modifier.fillMaxWidth().then(if (idx == 0) Modifier.focusRequester(drawerFocusRequester) else Modifier),
                                        onClick = {
                                            activeLiveIndex = idx
                                            drawerTab = TvPlayerDrawerTab.NONE
                                        },
                                    )
                                }
                            }
                        }

                        TvPlayerDrawerTab.SETTINGS -> {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .onPreviewKeyEvent { ev ->
                                if (ev.type == KeyEventType.KeyDown && ev.nativeKeyEvent.keyCode == AndroidKeyEvent.KEYCODE_DPAD_UP) {
                                    drawerTab = TvPlayerDrawerTab.NONE
                                    hudVisible = true
                                    hudTick++
                                    true
                                } else false
                            },
                    ) {
                                    Text(VesselI18n.tr("tv.player_aspect_label"), fontSize = 12.sp, color = Color.White.copy(alpha = 0.72f), modifier = Modifier.width(100.dp))
                                    listOf(
                                        AspectRatioFrameLayout.RESIZE_MODE_FIT to VesselI18n.tr("tv.player_aspect_fit"),
                                        AspectRatioFrameLayout.RESIZE_MODE_FILL to VesselI18n.tr("tv.player_aspect_fill"),
                                        AspectRatioFrameLayout.RESIZE_MODE_ZOOM to VesselI18n.tr("tv.player_aspect_zoom"),
                                    ).forEachIndexed { idx, (mode, lbl) ->
                                        TvFilterChip(
                                            label = lbl,
                                            selected = resizeMode == mode,
                                            modifier = if (idx == 0) Modifier.focusRequester(drawerFocusRequester) else Modifier,
                                            onClick = { resizeMode = mode },
                                        )
                                    }
                                }
                                if (!request.isLive) {
                                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .onPreviewKeyEvent { ev ->
                                if (ev.type == KeyEventType.KeyDown && ev.nativeKeyEvent.keyCode == AndroidKeyEvent.KEYCODE_DPAD_UP) {
                                    drawerTab = TvPlayerDrawerTab.NONE
                                    hudVisible = true
                                    hudTick++
                                    true
                                } else false
                            },
                    ) {
                                        Text(VesselI18n.tr("tv.player_speed_label"), fontSize = 12.sp, color = Color.White.copy(alpha = 0.72f), modifier = Modifier.width(100.dp))
                                        listOf(0.75f, 1.0f, 1.25f, 1.5f, 2.0f).forEach { spd ->
                                            TvFilterChip(
                                                label = "${spd}x",
                                                selected = playbackSpeed == spd,
                                                onClick = {
                                                    playbackSpeed = spd
                                                    exoPlayer.playbackParameters = exoPlayer.playbackParameters.withSpeed(spd)
                                                },
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        TvPlayerDrawerTab.NONE -> Unit
                    }
                }
            }
        }
    }
}

@Composable
private fun TvDrawerOptionCard(
    title: String,
    subtitle: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val palette = LocalVesselPalette.current
    TvFocusableSurface(
        onClick = onClick,
        modifier = modifier.width(236.dp),
        shape = RoundedCornerShape(12.dp),
        containerColor = if (selected) palette.accent.copy(alpha = 0.24f) else Color.White.copy(alpha = 0.08f),
        focusedContainerColor = Color.White.copy(alpha = 0.20f),
        contentColor = Color.White,
        focusedContentColor = Color.White,
        borderColor = if (selected) palette.accent else Color.Transparent,
        focusedBorderColor = Color.White,
        focusedScale = 1.03f,
    ) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(title, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (subtitle.isNotBlank()) {
                Text(subtitle, fontSize = 11.sp, color = Color.White.copy(alpha = 0.68f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

private fun formatPlayerTime(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val h = totalSec / 3600L
    val m = (totalSec % 3600L) / 60L
    val s = totalSec % 60L
    return if (h > 0L) "%d:%02d:%02d".format(h, m, s) else "%02d:%02d".format(m, s)
}
