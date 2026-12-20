package dev.falsis.vessel.tv.ui

import android.net.Uri
import android.view.KeyEvent as AndroidKeyEvent
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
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
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.ClosedCaption
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlaylistPlay
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.ui.PlayerView
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.ExperimentalTvMaterial3Api
import dev.falsis.vessel.data.Episode
import dev.falsis.vessel.data.MediaDetail
import dev.falsis.vessel.data.MediaRef
import dev.falsis.vessel.data.PlaybackProgress
import dev.falsis.vessel.data.StreamCandidate
import dev.falsis.vessel.data.SubtitleTrack
import dev.falsis.vessel.data.VesselRepository
import dev.falsis.vessel.ui.i18n.VesselI18n
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.max

data class TvLiveZapChannel(
    val title: String,
    val url: String,
    val headers: Map<String, String> = emptyMap(),
)

data class TvPlaybackRequest(
    val pluginId: String,
    val media: MediaDetail? = null,
    val episode: Episode? = null,
    val episodes: List<Episode> = emptyList(),
    val title: String,
    val subtitle: String? = null,
    val streams: List<StreamCandidate> = emptyList(),
    val directUrl: String? = null,
    val isLive: Boolean = false,
    val startPositionSec: Long = 0L,
    val liveChannels: List<TvLiveZapChannel> = emptyList(),
    val initialLiveIndex: Int = 0,
)

private enum class TvPlayerDrawerTab {
    NONE,
    SOURCES,
    SUBTITLES,
    AUDIO,
    EPISODES,
    LIVE_CHANNELS,
}

@OptIn(UnstableApi::class)
@kotlin.OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun TvPlayerScreen(
    repo: VesselRepository,
    request: TvPlaybackRequest,
    onSelectEpisode: (Episode) -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val scheme = MaterialTheme.colorScheme

    var activeStreamIndex by remember(request) { mutableIntStateOf(0) }
    var activeLiveIndex by remember(request) { mutableIntStateOf(request.initialLiveIndex.coerceAtLeast(0)) }
    var activeSubtitleIndex by remember(request) { mutableIntStateOf(-1) } // -1 = Off
    var resolvedUrl by remember(request) { mutableStateOf<String?>(request.directUrl) }
    var resolving by remember(request) { mutableStateOf(request.directUrl == null) }
    var errorMessage by remember(request) { mutableStateOf<String?>(null) }

    var isPlaying by remember { mutableStateOf(false) }
    var isBuffering by remember { mutableStateOf(true) }
    var positionMs by remember { mutableLongStateOf(request.startPositionSec * 1000L) }
    var durationMs by remember { mutableLongStateOf(0L) }
    var audioTracks by remember { mutableStateOf<List<Pair<Int, String>>>(emptyList()) }
    var activeAudioTrackIndex by remember { mutableIntStateOf(0) }

    var hudVisible by remember { mutableStateOf(true) }
    var drawerTab by remember { mutableStateOf(TvPlayerDrawerTab.NONE) }
    var seekBadgeText by remember { mutableStateOf<String?>(null) }
    var seekInteractionTick by remember { mutableIntStateOf(0) }
    var hudInteractionTick by remember { mutableIntStateOf(0) }

    val rootFocusRequester = remember { FocusRequester() }
    val drawerFocusRequester = remember { FocusRequester() }

    val trackSelector = remember { DefaultTrackSelector(context) }
    val exoPlayer = remember {
        ExoPlayer.Builder(context)
            .setTrackSelector(trackSelector)
            .build()
            .apply {
                playWhenReady = true
            }
    }

    val currentStream: StreamCandidate? = request.streams.getOrNull(activeStreamIndex)
    val availableSubtitles: List<SubtitleTrack> = remember(currentStream) {
        currentStream?.subtitles ?: emptyList()
    }
    val currentTitle = remember(request, activeLiveIndex) {
        if (request.isLive && request.liveChannels.isNotEmpty()) {
            request.liveChannels.getOrNull(activeLiveIndex)?.title ?: request.title
        } else {
            request.title
        }
    }

    // Resolve stream URL via Rust proxy when needed
    LaunchedEffect(request, activeStreamIndex, activeLiveIndex) {
        errorMessage = null
        resolving = true
        val url = runCatching {
            if (request.isLive && request.liveChannels.isNotEmpty()) {
                val ch = request.liveChannels.getOrNull(activeLiveIndex)
                if (ch != null) {
                    if (ch.headers.isNotEmpty()) {
                        repo.preparePlaybackUrl(
                            StreamCandidate(
                                url = ch.url,
                                label = ch.title,
                                headers = ch.headers,
                            ),
                        )
                    } else {
                        ch.url
                    }
                } else {
                    request.directUrl
                }
            } else if (currentStream != null) {
                repo.preparePlaybackUrl(currentStream)
            } else {
                request.directUrl
            }
        }.getOrElse { err ->
            errorMessage = err.message ?: "Stream resolution failed"
            null
        }
        resolvedUrl = url
        resolving = false
    }

    // Load resolved URL + optional external subtitle into ExoPlayer
    LaunchedEffect(resolvedUrl, activeSubtitleIndex) {
        val url = resolvedUrl ?: return@LaunchedEffect
        val builder = MediaItem.Builder().setUri(Uri.parse(url))
        val sub = availableSubtitles.getOrNull(activeSubtitleIndex)
        val subUrl = sub?.source?.url
        if (sub != null && !subUrl.isNullOrBlank()) {
            val mime = when {
                subUrl.contains(".vtt", ignoreCase = true) || sub.format.equals("vtt", ignoreCase = true) -> MimeTypes.TEXT_VTT
                subUrl.contains(".ass", ignoreCase = true) || subUrl.contains(".ssa", ignoreCase = true) -> MimeTypes.TEXT_SSA
                else -> MimeTypes.APPLICATION_SUBRIP
            }
            val subConfig = MediaItem.SubtitleConfiguration.Builder(Uri.parse(subUrl))
                .setMimeType(mime)
                .setLanguage(sub.lang.ifBlank { "und" })
                .setLabel(sub.label.ifBlank { sub.lang })
                .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
                .build()
            builder.setSubtitleConfigurations(listOf(subConfig))
        }
        val resumeAt = if (exoPlayer.currentPosition > 2000L) exoPlayer.currentPosition else request.startPositionSec * 1000L
        exoPlayer.setMediaItem(builder.build())
        exoPlayer.prepare()
        if (!request.isLive && resumeAt > 0L) {
            exoPlayer.seekTo(resumeAt)
        }
        exoPlayer.playWhenReady = true
    }

    // Player listener
    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }

            override fun onPlaybackStateChanged(state: Int) {
                isBuffering = state == Player.STATE_BUFFERING
                if (state == Player.STATE_READY) {
                    durationMs = max(0L, exoPlayer.duration)
                }
            }

            override fun onTracksChanged(tracks: Tracks) {
                val found = mutableListOf<Pair<Int, String>>()
                var idx = 0
                tracks.groups.forEach { group ->
                    if (group.type == C.TRACK_TYPE_AUDIO) {
                        for (i in 0 until group.length) {
                            val fmt = group.getTrackFormat(i)
                            val label = listOfNotNull(
                                fmt.label?.takeIf { it.isNotBlank() },
                                fmt.language?.takeIf { it.isNotBlank() }?.uppercase(),
                                if (fmt.channelCount > 0) "${fmt.channelCount}ch" else null,
                            ).joinToString(" • ").ifBlank { "Audio ${idx + 1}" }
                            if (group.isTrackSelected(i)) activeAudioTrackIndex = idx
                            found += idx to label
                            idx++
                        }
                    }
                }
                audioTracks = found
            }

            override fun onPlayerError(error: PlaybackException) {
                errorMessage = error.localizedMessage ?: "Playback error (${error.errorCodeName})"
                hudVisible = true
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            // Save final watch progress before releasing
            val finalPosMs = max(0L, exoPlayer.currentPosition)
            val finalDurMs = max(0L, exoPlayer.duration)
            val media = request.media
            if (!request.isLive && media != null && finalPosMs >= 5000L) {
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
                                positionMs = finalPosMs,
                                durationMs = finalDurMs,
                                completed = finalDurMs > 0L && finalPosMs.toFloat() / finalDurMs.toFloat() >= 0.92f,
                            ),
                        )
                    }
                }
            }
            exoPlayer.removeListener(listener)
            exoPlayer.release()
        }
    }

    // Periodic position ticker & progress save
    LaunchedEffect(exoPlayer) {
        var ticks = 0
        while (true) {
            delay(1000L)
            positionMs = max(0L, exoPlayer.currentPosition)
            val d = exoPlayer.duration
            if (d > 0L) durationMs = d
            ticks++
            if (!request.isLive && ticks % 12 == 0 && request.media != null && positionMs >= 5000L) {
                val posMs = positionMs
                val durMs = durationMs
                runCatching {
                    repo.recordProgress(
                        PlaybackProgress(
                            media = MediaRef(request.pluginId, request.media.nativeId),
                            streamId = request.episode?.streamId ?: request.media.nativeId,
                            season = request.episode?.season ?: 0,
                            episode = request.episode?.episode ?: 0,
                            title = request.media.title,
                            posterUrl = request.media.poster,
                            backdropUrl = request.media.backdrop,
                            episodeTitle = request.episode?.title,
                            positionMs = posMs,
                            durationMs = durMs,
                            completed = durMs > 0L && posMs.toFloat() / durMs.toFloat() >= 0.92f,
                        ),
                    )
                }
            }
        }
    }

    // Auto-hide HUD after 4.5 seconds when playing & no drawer open
    LaunchedEffect(hudVisible, hudInteractionTick, drawerTab, isPlaying) {
        if (hudVisible && drawerTab == TvPlayerDrawerTab.NONE && isPlaying) {
            delay(4500L)
            hudVisible = false
        }
    }

    // Auto-hide seek pill
    LaunchedEffect(seekInteractionTick) {
        if (seekBadgeText != null) {
            delay(1200L)
            seekBadgeText = null
        }
    }

    // Focus management: root receives D-Pad when drawer is closed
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
        seekInteractionTick++
        hudVisible = true
        hudInteractionTick++
    }

    fun togglePlayPause() {
        if (exoPlayer.isPlaying) {
            exoPlayer.pause()
        } else {
            exoPlayer.play()
        }
        hudVisible = true
        hudInteractionTick++
    }

    fun zapLive(delta: Int) {
        if (!request.isLive || request.liveChannels.size <= 1) return
        val size = request.liveChannels.size
        activeLiveIndex = ((activeLiveIndex + delta) % size + size) % size
        hudVisible = true
        hudInteractionTick++
    }

    val nextEpisode = remember(request.episode, request.episodes) {
        val cur = request.episode ?: return@remember null
        val idx = request.episodes.indexOfFirst { it.streamId == cur.streamId }
        if (idx >= 0 && idx + 1 < request.episodes.size) request.episodes[idx + 1] else null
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
                    // Let Compose focus traversal handle keys inside the open drawer
                    false
                } else {
                    when (code) {
                        AndroidKeyEvent.KEYCODE_DPAD_LEFT,
                        AndroidKeyEvent.KEYCODE_MEDIA_REWIND,
                        -> {
                            seekBy(-10_000L)
                            true
                        }
                        AndroidKeyEvent.KEYCODE_DPAD_RIGHT,
                        AndroidKeyEvent.KEYCODE_MEDIA_FAST_FORWARD,
                        -> {
                            seekBy(10_000L)
                            true
                        }
                        AndroidKeyEvent.KEYCODE_DPAD_CENTER,
                        AndroidKeyEvent.KEYCODE_ENTER,
                        AndroidKeyEvent.KEYCODE_MEDIA_PLAY_PAUSE,
                        AndroidKeyEvent.KEYCODE_SPACE,
                        -> {
                            togglePlayPause()
                            true
                        }
                        AndroidKeyEvent.KEYCODE_MEDIA_PLAY -> {
                            exoPlayer.play()
                            hudVisible = true
                            hudInteractionTick++
                            true
                        }
                        AndroidKeyEvent.KEYCODE_MEDIA_PAUSE -> {
                            exoPlayer.pause()
                            hudVisible = true
                            hudInteractionTick++
                            true
                        }
                        AndroidKeyEvent.KEYCODE_DPAD_DOWN -> {
                            hudVisible = true
                            drawerTab = when {
                                request.isLive && request.liveChannels.isNotEmpty() -> TvPlayerDrawerTab.LIVE_CHANNELS
                                request.streams.size > 1 -> TvPlayerDrawerTab.SOURCES
                                availableSubtitles.isNotEmpty() -> TvPlayerDrawerTab.SUBTITLES
                                request.episodes.isNotEmpty() -> TvPlayerDrawerTab.EPISODES
                                else -> TvPlayerDrawerTab.SOURCES
                            }
                            true
                        }
                        AndroidKeyEvent.KEYCODE_DPAD_UP -> {
                            if (request.isLive && request.liveChannels.isNotEmpty()) {
                                hudVisible = true
                                drawerTab = TvPlayerDrawerTab.LIVE_CHANNELS
                            } else {
                                hudVisible = !hudVisible
                                hudInteractionTick++
                            }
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
        // Video surface
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    player = exoPlayer
                    useController = false
                    keepScreenOn = true
                }
            },
            modifier = Modifier.fillMaxSize(),
        )

        // Buffering / Resolving spinner
        if (resolving || isBuffering) {
            CircularProgressIndicator(
                color = scheme.primary,
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(56.dp),
            )
        }

        // Seek badge pill (-10s / +10s)
        AnimatedVisibility(
            visible = seekBadgeText != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.Center),
        ) {
            Surface(
                color = Color.Black.copy(alpha = 0.78f),
                shape = RoundedCornerShape(999.dp),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = if (seekBadgeText?.startsWith("-") == true) {
                            Icons.Rounded.FastRewind
                        } else {
                            Icons.Rounded.FastForward
                        },
                        contentDescription = null,
                        tint = Color.White,
                    )
                    Text(
                        text = seekBadgeText.orEmpty(),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                    )
                }
            }
        }

        // Error overlay
        if (errorMessage != null) {
            Surface(
                color = Color(0xDD14161D),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(32.dp),
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = VesselI18n.tr("player.error", "Playback Error"),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = scheme.error,
                    )
                    Text(
                        text = errorMessage.orEmpty(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.85f),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        if (request.streams.size > 1) {
                            TvPrimaryButton(
                                label = VesselI18n.tr("player.sources", "Switch Source"),
                                icon = Icons.Rounded.Settings,
                                onClick = { drawerTab = TvPlayerDrawerTab.SOURCES },
                            )
                        }
                        TvSecondaryButton(
                            label = VesselI18n.tr("common.back", "Back"),
                            icon = Icons.Rounded.ArrowBack,
                            onClick = onBack,
                        )
                    }
                }
            }
        }

        // Top + Bottom Cinematic HUD
        AnimatedVisibility(
            visible = hudVisible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize(),
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                // Top gradient & title
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Black.copy(alpha = 0.85f), Color.Transparent),
                            ),
                        )
                        .padding(horizontal = 48.dp, vertical = 28.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = currentTitle,
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            val sub = request.subtitle
                                ?: currentStream?.label?.takeIf { it.isNotBlank() }
                            if (!sub.isNullOrBlank()) {
                                Text(
                                    text = sub,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Color.White.copy(alpha = 0.75f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        if (request.isLive) {
                            Surface(
                                color = Color(0xFFE53935),
                                shape = RoundedCornerShape(999.dp),
                            ) {
                                Text(
                                    text = "LIVE",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                                )
                            }
                        }
                    }
                }

                // Bottom gradient & progress + D-Pad hints
                if (drawerTab == TvPlayerDrawerTab.NONE) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.BottomCenter)
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color.Transparent, Color.Black.copy(alpha = 0.9f)),
                                ),
                            )
                            .padding(horizontal = 48.dp, vertical = 28.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        if (!request.isLive && durationMs > 0L) {
                            val progress = (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
                            LinearProgressIndicator(
                                progress = { progress },
                                color = scheme.primary,
                                trackColor = Color.White.copy(alpha = 0.25f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp),
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = formatPlayerTime(positionMs),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = Color.White,
                                )
                                Text(
                                    text = formatPlayerTime(durationMs),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = Color.White.copy(alpha = 0.72f),
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Surface(
                                    color = Color.White.copy(alpha = 0.16f),
                                    shape = CircleShape,
                                ) {
                                    Icon(
                                        imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.padding(10.dp),
                                    )
                                }
                                Text(
                                    text = if (request.isLive) {
                                        "CH+/CH- • ▲/▼ ${VesselI18n.tr("live.channels", "Channels")}"
                                    } else {
                                        "◄/► ±10s  •  OK ${VesselI18n.tr("player.playPause", "Play/Pause")}  •  ▼ ${VesselI18n.tr("player.options", "Options")}"
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color.White.copy(alpha = 0.8f),
                                )
                            }

                            if (nextEpisode != null) {
                                Text(
                                    text = "${VesselI18n.tr("player.nextEpisode", "Next")}: E${nextEpisode.episode} ${nextEpisode.title.orEmpty()}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = scheme.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }

        // Bottom Quick Drawer (Sources / Subtitles / Audio / Episodes / Live Channels)
        AnimatedVisibility(
            visible = drawerTab != TvPlayerDrawerTab.NONE,
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth(),
        ) {
            Surface(
                color = Color(0xF011131A),
                shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 44.dp, vertical = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    // Drawer tab pills
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (request.streams.isNotEmpty()) {
                            TvDrawerTabChip(
                                label = "${VesselI18n.tr("player.sources", "Sources")} (${request.streams.size})",
                                icon = Icons.Rounded.Settings,
                                selected = drawerTab == TvPlayerDrawerTab.SOURCES,
                                onClick = { drawerTab = TvPlayerDrawerTab.SOURCES },
                            )
                        }
                        TvDrawerTabChip(
                            label = "${VesselI18n.tr("player.subtitles", "Subtitles")} (${availableSubtitles.size})",
                            icon = Icons.Rounded.Subtitles,
                            selected = drawerTab == TvPlayerDrawerTab.SUBTITLES,
                            onClick = { drawerTab = TvPlayerDrawerTab.SUBTITLES },
                        )
                        if (audioTracks.isNotEmpty()) {
                            TvDrawerTabChip(
                                label = "${VesselI18n.tr("player.audio", "Audio")} (${audioTracks.size})",
                                icon = Icons.Rounded.Audiotrack,
                                selected = drawerTab == TvPlayerDrawerTab.AUDIO,
                                onClick = { drawerTab = TvPlayerDrawerTab.AUDIO },
                            )
                        }
                        if (request.episodes.isNotEmpty()) {
                            TvDrawerTabChip(
                                label = "${VesselI18n.tr("details.episodes", "Episodes")} (${request.episodes.size})",
                                icon = Icons.Rounded.PlaylistPlay,
                                selected = drawerTab == TvPlayerDrawerTab.EPISODES,
                                onClick = { drawerTab = TvPlayerDrawerTab.EPISODES },
                            )
                        }
                        if (request.isLive && request.liveChannels.isNotEmpty()) {
                            TvDrawerTabChip(
                                label = "${VesselI18n.tr("live.channels", "Channels")} (${request.liveChannels.size})",
                                icon = Icons.Rounded.LiveTv,
                                selected = drawerTab == TvPlayerDrawerTab.LIVE_CHANNELS,
                                onClick = { drawerTab = TvPlayerDrawerTab.LIVE_CHANNELS },
                            )
                        }
                        Spacer(modifier = Modifier.weight(1f))
                        if (nextEpisode != null) {
                            TvPrimaryButton(
                                label = VesselI18n.tr("player.nextEpisode", "Next Episode"),
                                icon = Icons.Rounded.SkipNext,
                                onClick = {
                                    drawerTab = TvPlayerDrawerTab.NONE
                                    onSelectEpisode(nextEpisode)
                                },
                            )
                        }
                    }

                    // Drawer body
                    when (drawerTab) {
                        TvPlayerDrawerTab.SOURCES -> {
                            LazyRow(
                                modifier = Modifier.focusRequester(drawerFocusRequester),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                contentPadding = PaddingValues(vertical = 4.dp),
                            ) {
                                itemsIndexed(request.streams) { idx, stream ->
                                    TvDrawerOptionCard(
                                        title = stream.label.ifBlank { "Source ${idx + 1}" },
                                        subtitle = listOfNotNull(
                                            stream.quality?.takeIf { it.isNotBlank() },
                                            stream.language?.takeIf { it.isNotBlank() },
                                        ).joinToString(" • "),
                                        selected = idx == activeStreamIndex,
                                        onClick = {
                                            activeStreamIndex = idx
                                            activeSubtitleIndex = -1
                                            drawerTab = TvPlayerDrawerTab.NONE
                                        },
                                    )
                                }
                            }
                        }

                        TvPlayerDrawerTab.SUBTITLES -> {
                            LazyRow(
                                modifier = Modifier.focusRequester(drawerFocusRequester),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                contentPadding = PaddingValues(vertical = 4.dp),
                            ) {
                                item {
                                    TvDrawerOptionCard(
                                        title = VesselI18n.tr("common.off", "Off"),
                                        subtitle = VesselI18n.tr("player.noSubtitles", "Disable subtitles"),
                                        selected = activeSubtitleIndex == -1,
                                        onClick = {
                                            activeSubtitleIndex = -1
                                            drawerTab = TvPlayerDrawerTab.NONE
                                        },
                                    )
                                }
                                itemsIndexed(availableSubtitles) { idx, sub ->
                                    TvDrawerOptionCard(
                                        title = sub.label.ifBlank { sub.lang.uppercase() },
                                        subtitle = sub.lang.uppercase(),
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
                            LazyRow(
                                modifier = Modifier.focusRequester(drawerFocusRequester),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                contentPadding = PaddingValues(vertical = 4.dp),
                            ) {
                                itemsIndexed(audioTracks) { _, (trackIdx, label) ->
                                    TvDrawerOptionCard(
                                        title = label,
                                        subtitle = "Track ${trackIdx + 1}",
                                        selected = trackIdx == activeAudioTrackIndex,
                                        onClick = {
                                            activeAudioTrackIndex = trackIdx
                                            drawerTab = TvPlayerDrawerTab.NONE
                                        },
                                    )
                                }
                            }
                        }

                        TvPlayerDrawerTab.EPISODES -> {
                            LazyRow(
                                modifier = Modifier.focusRequester(drawerFocusRequester),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                contentPadding = PaddingValues(vertical = 4.dp),
                            ) {
                                itemsIndexed(request.episodes) { _, ep ->
                                    val isCurrent = ep.streamId == request.episode?.streamId
                                    TvDrawerOptionCard(
                                        title = "S${ep.season} • E${ep.episode}",
                                        subtitle = ep.title?.ifBlank { null } ?: "Episode ${ep.episode}",
                                        selected = isCurrent,
                                        onClick = {
                                            drawerTab = TvPlayerDrawerTab.NONE
                                            if (!isCurrent) onSelectEpisode(ep)
                                        },
                                    )
                                }
                            }
                        }

                        TvPlayerDrawerTab.LIVE_CHANNELS -> {
                            LazyColumn(
                                modifier = Modifier
                                    .focusRequester(drawerFocusRequester)
                                    .height(220.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                itemsIndexed(request.liveChannels) { idx, ch ->
                                    TvDrawerOptionCard(
                                        title = ch.title,
                                        subtitle = if (idx == activeLiveIndex) "Now Playing" else "Channel ${idx + 1}",
                                        selected = idx == activeLiveIndex,
                                        modifier = Modifier.fillMaxWidth(),
                                        onClick = {
                                            activeLiveIndex = idx
                                            drawerTab = TvPlayerDrawerTab.NONE
                                        },
                                    )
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

@kotlin.OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun TvDrawerTabChip(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    androidx.tv.material3.Surface(
        onClick = onClick,
        shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(999.dp)),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = if (selected) scheme.primary else Color.White.copy(alpha = 0.12f),
            contentColor = if (selected) scheme.onPrimary else Color.White,
            focusedContainerColor = scheme.primary,
            focusedContentColor = scheme.onPrimary,
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.05f),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(18.dp))
            Text(text = label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
        }
    }
}

@kotlin.OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun TvDrawerOptionCard(
    title: String,
    subtitle: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    androidx.tv.material3.Surface(
        onClick = onClick,
        modifier = modifier.width(240.dp),
        shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(14.dp)),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = if (selected) scheme.primary.copy(alpha = 0.24f) else Color.White.copy(alpha = 0.08f),
            contentColor = Color.White,
            focusedContainerColor = Color.White.copy(alpha = 0.18f),
            focusedContentColor = Color.White,
        ),
        border = ClickableSurfaceDefaults.border(
            border = if (selected) Border(androidx.compose.foundation.BorderStroke(1.5.dp, scheme.primary)) else Border.None,
            focusedBorder = Border(androidx.compose.foundation.BorderStroke(2.5.dp, scheme.primary)),
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.03f),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (subtitle.isNotBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.72f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

private fun formatPlayerTime(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val h = totalSec / 3600L
    val m = (totalSec % 3600L) / 60L
    val s = totalSec % 60L
    return if (h > 0L) {
        "%d:%02d:%02d".format(h, m, s)
    } else {
        "%02d:%02d".format(m, s)
    }
}
