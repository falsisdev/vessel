package dev.falsis.vessel.ui.screens

import android.app.Activity
import android.content.Context
import android.content.pm.ActivityInfo
import android.graphics.Typeface
import android.media.AudioManager
import android.os.Build
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Audiotrack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ClosedCaption
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import dev.falsis.vessel.ui.components.rememberSafeCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import dev.falsis.vessel.ui.components.VesselOutlinedTextField
import dev.falsis.vessel.ui.components.vesselDpadInputEscape
import dev.falsis.vessel.ui.components.STREAM_FILTER_ALL
import dev.falsis.vessel.ui.components.StreamRepoFilterBar
import dev.falsis.vessel.ui.components.buildStreamRepoBadges
import dev.falsis.vessel.ui.components.filterStreamsByRepoBadge
import dev.falsis.vessel.ui.components.vesselFocusBorder
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.CaptionStyleCompat
import androidx.media3.ui.PlayerView
import coil3.compose.AsyncImage
import dev.falsis.vessel.data.AutomationEvalContext
import dev.falsis.vessel.data.Episode
import dev.falsis.vessel.data.GetSkipSegmentsPayload
import dev.falsis.vessel.data.MediaDetail
import dev.falsis.vessel.data.MediaRef
import dev.falsis.vessel.data.PlaybackProgress
import dev.falsis.vessel.data.PlaybackStats
import dev.falsis.vessel.data.ResolveDebridRequest
import dev.falsis.vessel.data.SkipSegment
import dev.falsis.vessel.data.StreamCandidate
import dev.falsis.vessel.data.StreamResult
import dev.falsis.vessel.data.SubtitleProviderError
import dev.falsis.vessel.data.SubtitleQueryPayload
import dev.falsis.vessel.data.SubtitleSearchHit
import dev.falsis.vessel.data.SubtitleTrack
import dev.falsis.vessel.data.UiPreferences
import dev.falsis.vessel.data.VesselRepository
import dev.falsis.vessel.ui.components.formatSizeBytes
import dev.falsis.vessel.ui.components.rememberSafeFocusRequester
import dev.falsis.vessel.ui.components.safeFocusRequester
import dev.falsis.vessel.ui.i18n.VesselI18n
import dev.falsis.vessel.ui.isLiveMediaIdentifier
import dev.falsis.vessel.ui.screens.player.ExoPlayerController
import dev.falsis.vessel.ui.screens.player.MpvKitController
import dev.falsis.vessel.ui.screens.player.PlayerBackendEngine
import dev.falsis.vessel.ui.screens.player.PlayerTrackItem
import dev.falsis.vessel.ui.screens.player.VesselPlayerController
import dev.falsis.vessel.ui.components.VesselSwitchRow
import dev.falsis.vessel.ui.theme.LocalIsInPipMode
import dev.falsis.vessel.ui.theme.LocalIsTvDevice
import dev.falsis.vessel.ui.theme.LocalVesselPalette
import dev.falsis.vessel.ui.theme.parseHexColor
import dev.falsis.vessel.ui.utils.SubtitleCue
import dev.falsis.vessel.ui.utils.findActiveSubtitleLines
import dev.falsis.vessel.ui.utils.parseSubtitles
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val DEFAULT_PLAYER_USER_AGENT =
    "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"

private val DrawerSurfaceColor = Color(0xF010101A)
private val HudControlBg = Color(0xA612121C)
private val HudBorderColor = Color(0x24FFFFFF)

@kotlin.OptIn(ExperimentalLayoutApi::class)
@OptIn(UnstableApi::class)
@Composable
fun PlayerScreen(
    repo: VesselRepository,
    pluginId: String,
    nativeId: String,
    detail: MediaDetail,
    episode: Episode,
    streamResult: StreamResult? = null,
    initialStreamIndex: Int = 0,
    initialPositionMs: Long = 0L,
    channelStreams: Map<String, List<StreamCandidate>> = emptyMap(),
    onBack: () -> Unit,
    onGoToDetails: () -> Unit,
) {
    val prefs by repo.uiPreferences.collectAsState()
    val state = remember {
        PlayerScreenState(
            initialDetail = detail,
            initialEpisode = episode,
            initialStreamResult = streamResult,
            initialStreamIndex = initialStreamIndex,
            initialPositionMs = initialPositionMs,
            initialSecondarySubPos = prefs.dualSubtitle.secondaryPosition,
        )
    }
    state.syncInputs(
        detail = detail,
        episode = episode,
        streamResult = streamResult,
        initialStreamIndex = initialStreamIndex,
        initialPositionMs = initialPositionMs,
    )
    state.PlayerScreenBody(
        repo = repo,
        pluginId = pluginId,
        nativeId = nativeId,
        channelStreams = channelStreams,
        onBack = onBack,
        onGoToDetails = onGoToDetails,
    )
}

@kotlin.OptIn(ExperimentalLayoutApi::class)
@OptIn(UnstableApi::class)
@Composable
private fun PlayerScreenState.PlayerScreenBody(
    repo: VesselRepository,
    pluginId: String,
    nativeId: String,
    channelStreams: Map<String, List<StreamCandidate>>,
    onBack: () -> Unit,
    onGoToDetails: () -> Unit,
) {
    syncDerivedKeys()
    val context = LocalContext.current
    val view = LocalView.current
    val activity = context as? Activity
    val palette = LocalVesselPalette.current
    val isTv = LocalIsTvDevice.current
    val scope = rememberSafeCoroutineScope(repo)
    val prefs by repo.uiPreferences.collectAsState()
    val appLocale by repo.locale.collectAsState()
    val plugins by repo.plugins.collectAsState()
    val audioManager = remember(context) {
        context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    }

    LaunchedEffect(verticalBarNonce) {
        if (verticalBarType != null) {
            delay(1100)
            verticalBarType = null
        }
    }

    val playerProfiles by repo.playerProfiles.collectAsState()
    val activeSessionProfile by repo.activePlayerSessionProfile.collectAsState()
    val sessionOverrides by repo.sessionPlayerOverrides.collectAsState()
    val effectiveUseDeviceBrightness = sessionOverrides?.useDeviceBrightness ?: prefs.playback.useDeviceBrightness

    LaunchedEffect(effectiveUseDeviceBrightness, activity) {
        if (effectiveUseDeviceBrightness) {
            extraDimAlpha = 0f
            activity?.window?.let { win ->
                val lp = win.attributes
                lp.screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
                win.attributes = lp
            }
        }
    }

    val activePlugin = remember(plugins, pluginId) { plugins.firstOrNull { it.manifest.id == pluginId } }
    val isLive = remember(activeDetail.type, pluginId, nativeId, currentEpisode.streamId, activePlugin) {
        isLiveMediaIdentifier(
            mediaType = activeDetail.type,
            pluginId = pluginId,
            streamId = currentEpisode.streamId,
            nativeId = nativeId,
            plugin = activePlugin,
        )
    }

    LaunchedEffect(isLive) {
        if (isLive && (activeDrawer == PlayerDrawer.AUDIO || activeDrawer == PlayerDrawer.SUBTITLES)) {
            activeDrawer = null
        }
    }

    val activeCandidate =
        activeStreamResult.streams.getOrNull(selectedIndex) ?: activeStreamResult.streams.firstOrNull()

    // CloudStream-style instant-open progressive stream loader:
    // Opens immediately, starts playback as soon as the first stream arrives, and continues discovering
    // additional cross-source streams in the background (spinning Sources icon until done).
    LaunchedEffect(currentEpisode.streamId, discoveryRetryNonce) {
        if (isLive) {
            isDiscoveringStreams = false
            return@LaunchedEffect
        }
        val alreadyHasStreams = activeStreamResult.streams.isNotEmpty()
        isDiscoveringStreams = true
        discoveryError = null
        discoveryCheckedCount = 0
        discoveryTotalCount = 2

        fun isTorrentStream(c: StreamCandidate): Boolean =
            c.kind.equals("torrent", ignoreCase = true) ||
                c.url.trim().startsWith("magnet:?", ignoreCase = true)

        fun pickBestAutoIndex(list: List<StreamCandidate>): Int {
            // 1. Prefer direct HTTP/HLS or Debrid-cached streams first
            val directOrCached = list.indexOfFirst { c ->
                !isTorrentStream(c) || c.debridCache?.state == "cached"
            }
            if (directOrCached >= 0) return directOrCached
            // 2. Otherwise pick the torrent with the highest seeder count
            return list.indices.maxByOrNull { i -> list[i].torrent?.seeders ?: 0 } ?: 0
        }

        if (!alreadyHasStreams) {
            val primaryRes = runCatching {
                repo.getStreamsWithExternalIds(
                    pluginId = pluginId,
                    nativeId = activeDetail.nativeId,
                    episodeId = currentEpisode.streamId,
                    season = currentEpisode.season,
                    episode = currentEpisode.episode,
                    absoluteEpisode = currentEpisode.absoluteEpisode,
                    isMovie = activeDetail.type == "movie",
                    externalIds = activeDetail.externalIds,
                )
            }
            discoveryCheckedCount = 1
            primaryRes.onSuccess { sr ->
                if (sr.streams.isNotEmpty()) {
                    activeStreamResult = sr
                    selectedIndex = pickBestAutoIndex(sr.streams)
                }
            }.onFailure { err ->
                discoveryError = err.message ?: VesselI18n.tr("player.no_streams_found", "No streams found")
            }
        } else {
            discoveryCheckedCount = 1
        }

        // Background cross-source stream discovery (silently appends strict/verified matches to Sources list while playing!)
        if (prefs.crossSource.enabled) {
            runCatching {
                val matches = repo.discoverCrossSourceMatches(
                    excludePluginId = pluginId,
                    title = activeDetail.title,
                    originalTitle = activeDetail.originalTitle,
                    year = activeDetail.year,
                    mediaType = activeDetail.type,
                ).filter { it.confidence != "needs_review" }.take(3)
                discoveryTotalCount = 1 + matches.size
                for (match in matches) {
                    runCatching {
                        val mDetail = repo.getDetails(match.pluginId, match.nativeId)
                        val targetYear = activeDetail.year
                        val candYear = mDetail.year
                        val yearConflict = targetYear != null && candYear != null && kotlin.math.abs(targetYear - candYear) > 1
                        if (mDetail.type != activeDetail.type || yearConflict) return@runCatching
                        val targetEp = if (activeDetail.type == "movie") {
                            mDetail.episodes.firstOrNull()
                        } else {
                            mDetail.episodes.firstOrNull {
                                it.season == currentEpisode.season && it.episode == currentEpisode.episode
                            }
                        }
                        if (targetEp != null) {
                            val extraSr = repo.getStreams(match.pluginId, targetEp.streamId)
                            if (extraSr.streams.isNotEmpty()) {
                                val existingUrls = activeStreamResult.streams.map { it.url }.toSet()
                                val tagged = extraSr.streams
                                    .filter { it.url !in existingUrls }
                                    .map { s ->
                                        s.copy(
                                            pluginId = s.pluginId ?: match.pluginId,
                                            pluginName = s.pluginName ?: match.pluginName,
                                        )
                                    }
                                if (tagged.isNotEmpty()) {
                                    val wasEmpty = activeStreamResult.streams.isEmpty()
                                    activeStreamResult = activeStreamResult.copy(
                                        streams = activeStreamResult.streams + tagged,
                                        subtitles = (activeStreamResult.subtitles + extraSr.subtitles).distinctBy { it.id },
                                    )
                                    if (wasEmpty) {
                                        selectedIndex = 0
                                        discoveryError = null
                                    }
                                }
                            }
                        }
                    }
                    discoveryCheckedCount++
                }
            }
        }

        isDiscoveringStreams = false
        if (activeStreamResult.streams.isEmpty() && discoveryError == null) {
            discoveryError = VesselI18n.tr("player.no_streams_found", "No streams found")
        }
    }

    val availableExternalSubs = remember(activeCandidate, activeStreamResult, extraFetchedSubs) {
        (activeCandidate?.subtitles ?: emptyList()) + activeStreamResult.subtitles + extraFetchedSubs
    }

    val defaultPreferredSubLangs = remember(appLocale) {
        val base = appLocale.lowercase(Locale.US).substringBefore('-')
        if (base.isBlank() || base == "en") listOf("en") else listOf(base, "en")
    }

    fun runExternalSubSearch() {
        if (extSubSearching) return
        val rawInput = extSubQueryText.trim()
        val imdbMatch = Regex("^tt\\d+$", RegexOption.IGNORE_CASE).matches(rawInput)
        val searchTitle = if (imdbMatch) {
            activeDetail.originalTitle?.takeIf { it.isNotBlank() } ?: activeDetail.title
        } else {
            rawInput.ifBlank { activeDetail.originalTitle?.takeIf { it.isNotBlank() } ?: activeDetail.title }
        }
        val langs = when (extSubLangMode) {
            "all" -> emptyList()
            "tr" -> listOf("tr")
            "en" -> listOf("en")
            else -> defaultPreferredSubLangs
        }
        val matchesOriginalTitle = rawInput.isBlank() ||
            rawInput.equals(activeDetail.title.trim(), ignoreCase = true) ||
            (activeDetail.originalTitle?.trim()?.let { rawInput.equals(it, ignoreCase = true) } == true)
        val ids = when {
            imdbMatch -> activeDetail.externalIds.copy(imdb = rawInput.lowercase(Locale.US))
            matchesOriginalTitle -> activeDetail.externalIds
            else -> dev.falsis.vessel.data.ExternalIds()
        }
        extSubSearching = true
        extSubSearchedOnce = true
        extSubErrors = emptyList()
        extSubSourceFilter = "all"
        scope.launch {
            runCatching {
                repo.searchSubtitles(
                    SubtitleQueryPayload(
                        title = searchTitle,
                        originalTitle = if (imdbMatch) activeDetail.originalTitle else rawInput.ifBlank { activeDetail.originalTitle },
                        year = if (matchesOriginalTitle || imdbMatch) activeDetail.year else null,
                        mediaType = activeDetail.type,
                        season = if (activeDetail.type == "series") currentEpisode.season else null,
                        episode = if (activeDetail.type == "series") currentEpisode.episode else null,
                        externalIds = ids,
                        preferredLanguages = langs,
                    ),
                )
            }.onSuccess { outcome ->
                extSubHits = outcome.hits
                extSubErrors = outcome.errors
            }.onFailure { err ->
                extSubHits = emptyList()
                extSubErrors = listOf(
                    SubtitleProviderError("subtitles", "Subtitles", err.message ?: "Subtitle search failed"),
                )
            }
            extSubSearching = false
        }
    }

    val episodes = activeDetail.episodes
    val currentEpIdx = remember(episodes, currentEpisode) {
        episodes.indexOfFirst { it.streamId == currentEpisode.streamId }
    }
    val prevEpisode = remember(episodes, currentEpIdx, isLive) {
        when {
            isLive && episodes.size > 1 && currentEpIdx >= 0 ->
                if (currentEpIdx > 0) episodes.getOrNull(currentEpIdx - 1) else episodes.lastOrNull()
            currentEpIdx > 0 -> episodes.getOrNull(currentEpIdx - 1)
            else -> null
        }
    }
    val nextEpisode = remember(episodes, currentEpIdx, isLive) {
        when {
            isLive && episodes.size > 1 && currentEpIdx >= 0 ->
                if (currentEpIdx + 1 < episodes.size) episodes.getOrNull(currentEpIdx + 1) else episodes.firstOrNull()
            currentEpIdx >= 0 && currentEpIdx + 1 < episodes.size -> episodes.getOrNull(currentEpIdx + 1)
            else -> null
        }
    }

    val candidateNeedsMpvKit = remember(activeCandidate, activeStreamResult) {
        val cand = activeCandidate ?: return@remember false
        val urls = listOfNotNull(
            cand.url,
            cand.torrent?.filename,
        )
        val needsContainer = urls.any { raw ->
            val clean = raw.substringBefore('?').substringBefore('#').lowercase(Locale.US)
            clean.endsWith(".mkv") ||
                clean.endsWith(".avi") ||
                clean.endsWith(".flv") ||
                clean.endsWith(".wmv") ||
                clean.endsWith(".mov")
        }
        val hasAssSub = (cand.subtitles + activeStreamResult.subtitles).any { sub ->
            val fmt = sub.format.lowercase(Locale.US)
            val subUrl = sub.source.url.orEmpty().substringBefore('?').lowercase(Locale.US)
            fmt == "ass" || fmt == "ssa" || subUrl.endsWith(".ass") || subUrl.endsWith(".ssa")
        }
        needsContainer || hasAssSub
    }

    val desiredEngine = remember(
        prefs.playback.androidPlayerEngine,
        isLive,
        candidateNeedsMpvKit,
        autoMpvFallbackForStream,
    ) {
        when (prefs.playback.androidPlayerEngine) {
            "exoplayer" -> PlayerBackendEngine.EXOPLAYER
            "mpvkit" -> PlayerBackendEngine.MPVKIT
            else -> when {
                isLive -> PlayerBackendEngine.EXOPLAYER
                autoMpvFallbackForStream || candidateNeedsMpvKit -> PlayerBackendEngine.MPVKIT
                else -> PlayerBackendEngine.EXOPLAYER
            }
        }
    }

    val controller: VesselPlayerController = remember(desiredEngine) {
        when (desiredEngine) {
            PlayerBackendEngine.MPVKIT -> MpvKitController(context.applicationContext)
            PlayerBackendEngine.EXOPLAYER -> ExoPlayerController(context.applicationContext)
        }
    }
    val controllerState by controller.state.collectAsState()
    val audioTracks by controller.audioTracks.collectAsState()
    val embeddedSubTracks by controller.subtitleTracks.collectAsState()

    LaunchedEffect(isLive, isLocked, activeDrawer) {
        if (longPressSpeedActive && (isLive || isLocked || activeDrawer != null)) {
            longPressSpeedActive = false
            controller.setSpeed(if (isLive) 1.0f else playbackSpeed)
        }
    }

    fun showHud(label: String) {
        gestureHudLabel = label
        gestureHudNonce++
    }

    // Session-scoped Player Profile matching & playback_start automations (cleared on dispose)
    LaunchedEffect(pluginId, activeDetail.type, activeDetail.isAnime, isLive) {
        val ctx = AutomationEvalContext(
            mediaType = if (isLive) "live" else activeDetail.type,
            isAnime = activeDetail.isAnime,
            pluginId = pluginId,
            subtitlesEnabled = !embeddedSubsDisabled,
        )
        val matched = repo.resolveMatchingPlayerProfile(ctx)
        repo.applySessionPlayerProfile(matched)
        if (matched != null) {
            showHud("${VesselI18n.tr("profiles.applied", "Profile")}: ${matched.name}")
        }
        repo.evaluateStudioAutomations(
            triggerType = "playback_start",
            mediaType = ctx.mediaType,
            pluginId = pluginId,
            ctx = ctx,
        )
    }

    LaunchedEffect(sessionOverrides, activity, controller) {
        val ov = sessionOverrides ?: return@LaunchedEffect
        ov.brightnessPercent?.let { pct ->
            val clamped = pct.coerceIn(-100, 100)
            if (clamped < 0) {
                extraDimAlpha = ((-clamped) / 100f * 0.85f).coerceIn(0f, 0.85f)
                activity?.window?.let { win ->
                    val lp = win.attributes
                    lp.screenBrightness = 0.01f
                    win.attributes = lp
                }
            } else {
                extraDimAlpha = 0f
                activity?.window?.let { win ->
                    val lp = win.attributes
                    lp.screenBrightness = (clamped / 100f).coerceIn(0.01f, 1.0f)
                    win.attributes = lp
                }
            }
        }
        ov.volumePercent?.let { pct ->
            runCatching {
                val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
                if (am != null) {
                    val maxVol = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
                    val target = ((pct.coerceIn(0, 100) / 100f) * maxVol).toInt().coerceIn(0, maxVol)
                    am.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0)
                }
            }
        }
        ov.playbackSpeed?.let { spd ->
            if (!isLive) {
                playbackSpeed = spd.coerceIn(0.25f, 3.0f)
                controller.setSpeed(playbackSpeed)
            }
        }
        ov.aspectMode?.let { mode ->
            resizeMode = when (mode.lowercase()) {
                "fill" -> AspectRatioFrameLayout.RESIZE_MODE_FILL
                "zoom" -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                else -> AspectRatioFrameLayout.RESIZE_MODE_FIT
            }
        }
        ov.subtitlesEnabled?.let { enabled ->
            if (!enabled) {
                embeddedSubsDisabled = true
                activeExternalSubIndex = -1
            } else {
                embeddedSubsDisabled = false
            }
        }
    }

    LaunchedEffect(activeCandidate?.url, currentEpisode.streamId, sessionOverrides, isLive) {
        if (isLive) return@LaunchedEffect
        val cand = activeCandidate ?: return@LaunchedEffect
        val ov = sessionOverrides ?: return@LaunchedEffect
        // If subtitles are explicitly disabled by automation/profile, never search.
        if (ov.subtitlesEnabled == false) {
            embeddedSubsDisabled = true
            activeExternalSubIndex = -1
            return@LaunchedEffect
        }
        val reqLang = ov.preferredSubtitleLanguage?.trim()?.takeIf { it.isNotEmpty() && !it.equals("orig", ignoreCase = true) }
        val reqSource = ov.preferredSubtitleSource?.trim()?.takeIf { it.isNotEmpty() }
        // Only run automatic external subtitle search when subtitles are enabled OR source/language is explicitly configured.
        val shouldAutoSearch = ov.subtitlesEnabled == true || reqSource != null || reqLang != null
        if (!shouldAutoSearch) return@LaunchedEffect

        val autoKey = "${currentEpisode.streamId}|${cand.url}|${ov.subtitlesEnabled}|$reqLang|$reqSource"
        if (lastAutoSubKey == autoKey) return@LaunchedEffect
        lastAutoSubKey = autoKey

        isAutoSearchingSubtitles = true
        try {
            val queryLangs = if (reqLang != null) listOf(reqLang) else defaultPreferredSubLangs
            val outcome = runCatching {
                repo.searchSubtitles(
                    SubtitleQueryPayload(
                        title = activeDetail.originalTitle?.takeIf { it.isNotBlank() } ?: activeDetail.title,
                        originalTitle = activeDetail.originalTitle,
                        year = activeDetail.year,
                        mediaType = activeDetail.type,
                        season = if (activeDetail.type == "series") currentEpisode.season else null,
                        episode = if (activeDetail.type == "series") currentEpisode.episode else null,
                        externalIds = activeDetail.externalIds,
                        preferredLanguages = queryLangs,
                    ),
                )
            }.getOrNull()

            val allHits = outcome?.hits.orEmpty()
            if (allHits.isNotEmpty()) {
                extSubHits = allHits
                extSubSearchedOnce = true
            }
            val langFiltered = if (reqLang != null) {
                allHits.filter { hit ->
                    val hl = hit.candidate.lang.trim().lowercase(Locale.US)
                    val rl = reqLang.lowercase(Locale.US)
                    hl == rl || hl.startsWith("$rl-") || hl.startsWith("${rl}_")
                }
            } else {
                allHits
            }

            val chosenHit = if (reqSource != null) {
                val fromPreferredSource = langFiltered.firstOrNull { hit ->
                    val src = (hit.candidate.sourceName ?: hit.pluginName).trim()
                    src.equals(reqSource, ignoreCase = true) || src.contains(reqSource, ignoreCase = true)
                }
                // If not found in preferred source, fall back to all other sources (still respecting reqLang).
                fromPreferredSource ?: langFiltered.firstOrNull()
            } else {
                langFiltered.firstOrNull()
            }

            if (chosenHit != null) {
                val srcTag = chosenHit.candidate.sourceName?.takeIf { it.isNotBlank() } ?: chosenHit.pluginName
                val finalLabel = if (srcTag in chosenHit.candidate.label) {
                    chosenHit.candidate.label
                } else {
                    "[$srcTag] ${chosenHit.candidate.label}"
                }
                runCatching {
                    repo.resolveSubtitle(
                        chosenHit.pluginId,
                        chosenHit.candidate.id,
                        chosenHit.candidate.lang,
                        finalLabel,
                    )
                }.onSuccess { track ->
                    val updated = extraFetchedSubs.toMutableList()
                    val idxExisting = updated.indexOfFirst { it.id == track.id }
                    if (idxExisting >= 0) updated[idxExisting] = track else updated.add(track)
                    extraFetchedSubs = updated
                    val fullList = (activeCandidate?.subtitles ?: emptyList()) + activeStreamResult.subtitles + updated
                    val targetIdx = fullList.indexOfFirst { it.id == track.id }
                    if (targetIdx >= 0) {
                        embeddedSubsDisabled = true
                        activeExternalSubIndex = targetIdx
                    }
                }
            } else if (reqLang != null) {
                // Language was requested but no subtitle matched -> disable subtitles.
                embeddedSubsDisabled = true
                activeExternalSubIndex = -1
            }
        } finally {
            isAutoSearchingSubtitles = false
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            repo.clearPlayerSessionOverrides()
        }
    }

    LaunchedEffect(gestureHudNonce) {
        if (gestureHudLabel != null) {
            delay(950L)
            gestureHudLabel = null
        }
    }

    LaunchedEffect(controlsVisible, isPlaying, activeDrawer, isLocked, playbackError, interactionNonce) {
        if (controlsVisible && isPlaying && activeDrawer == null && !isLocked && playbackError == null) {
            delay(3200L)
            controlsVisible = false
        }
    }

    fun bumpControls() {
        controlsVisible = true
        interactionNonce++
    }

    LaunchedEffect(embeddedSubTracks, activeExternalSubIndex) {
        if (activeExternalSubIndex == -1 && controller is MpvKitController && embeddedSubTracks.any { it.selected }) {
            embeddedSubsDisabled = false
        }
    }

    suspend fun refreshSkipSegments(knownDurationMs: Long) {
        if (isLive) {
            skipSegments = emptyList()
            return
        }
        val seq = ++skipFetchSeq
        val validDur = knownDurationMs.takeIf { it > 10_000L }
        lastSkipFetchDurationMs = validDur ?: 0L
        val pluginSegs = (activeCandidate?.skipSegments ?: emptyList()) + activeStreamResult.skipSegments
        runCatching {
            repo.getSkipSegments(
                GetSkipSegmentsPayload(
                    pluginId = pluginId,
                    nativeId = nativeId,
                    mediaType = activeDetail.type,
                    isAnime = activeDetail.isAnime,
                    externalIds = activeDetail.externalIds,
                    season = currentEpisode.season,
                    episode = currentEpisode.episode,
                    absoluteEpisode = currentEpisode.absoluteEpisode,
                    durationMs = validDur,
                    pluginSegments = pluginSegs,
                ),
            )
        }.onSuccess { resolved ->
            if (seq == skipFetchSeq) {
                skipSegments = resolved
            }
        }.onFailure {
            if (seq == skipFetchSeq && skipSegments.isEmpty() && pluginSegs.isNotEmpty()) {
                skipSegments = pluginSegs
            }
        }
    }

    // Listen for background MetadataEnriched events & fallback refresh so Skip Intro/Recap/Credits load even if entered Player early
    LaunchedEffect(pluginId, nativeId, isLive) {
        if (isLive) return@LaunchedEffect
        repo.metadataEnriched.collect { ev ->
            if (ev.pluginId == pluginId && ev.nativeId == nativeId) {
                activeDetail = ev.detail
                refreshSkipSegments(totalDurMs)
            }
        }
    }

    LaunchedEffect(pluginId, nativeId, currentEpisode.streamId, isLive) {
        if (isLive) return@LaunchedEffect
        val ids = activeDetail.externalIds
        if (ids.tmdb == null && ids.imdb == null && ids.anilist == null && ids.mal == null) {
            delay(1800L)
            runCatching { repo.getDetails(pluginId, nativeId) }
                .onSuccess { fresh ->
                    val fIds = fresh.externalIds
                    if (fIds.tmdb != null || fIds.imdb != null || fIds.anilist != null || fIds.mal != null) {
                        activeDetail = fresh
                        refreshSkipSegments(totalDurMs)
                    }
                }
        }
    }

    // Auto-select default external subtitle when stream changes
    LaunchedEffect(availableExternalSubs) {
        if (availableExternalSubs.isEmpty()) {
            activeExternalSubIndex = -1
            externalCues = emptyList()
            return@LaunchedEffect
        }
        if (activeExternalSubIndex >= availableExternalSubs.size) {
            activeExternalSubIndex = -1
        }
        if (activeExternalSubIndex == -1 && embeddedSubsDisabled) {
            val defIdx = availableExternalSubs.indexOfFirst { it.isDefault }
            if (defIdx >= 0) {
                activeExternalSubIndex = defIdx
            }
        }
    }

    // Load & parse external subtitle cues whenever activeExternalSubIndex changes (supports Sync Delay & full styling)
    LaunchedEffect(activeExternalSubIndex, availableExternalSubs, isLive) {
        subtitleError = null
        if (isLive || activeExternalSubIndex < 0 || activeExternalSubIndex >= availableExternalSubs.size) {
            externalCues = emptyList()
            loadingSubtitle = false
            return@LaunchedEffect
        }
        // Disable embedded text rendering while custom external cue overlay is active
        controller.selectSubtitleTrack(null)
        embeddedSubsDisabled = true

        val track = availableExternalSubs[activeExternalSubIndex]
        if (track.source.kind == "inline_content") {
            val content = track.source.content.orEmpty()
            externalCues = parseSubtitles(content, track.format)
            loadingSubtitle = false
            return@LaunchedEffect
        }
        val rawUrl = track.source.url?.takeIf { it.isNotBlank() }
        if (rawUrl == null) {
            externalCues = emptyList()
            loadingSubtitle = false
            return@LaunchedEffect
        }
        loadingSubtitle = true
        runCatching { repo.fetchTextViaProxy(rawUrl, track.source.headers) }
            .onSuccess { rawText ->
                val parsed = parseSubtitles(rawText, track.format)
                externalCues = parsed
                if (parsed.isEmpty()) {
                    subtitleError = "Subtitle file contained no readable timed cues."
                }
            }
            .onFailure { err ->
                externalCues = emptyList()
                subtitleError = err.message ?: "Failed to load subtitle"
            }
        loadingSubtitle = false
    }

    suspend fun loadCandidate(
        cand: StreamCandidate,
        startPosMs: Long,
        forceHls: Boolean,
        forceProxy: Boolean,
    ) {
        playbackError = null
        isBuffering = true
        torrentStatusLabel = null

        var effectiveCand = cand
        val isTorrent = cand.kind.equals("torrent", ignoreCase = true) ||
            cand.url.trim().startsWith("magnet:?", ignoreCase = true)
        if (isTorrent) {
            val seedersHint = cand.torrent?.seeders?.let { " • 👤 $it peer" }.orEmpty()
            torrentStatusLabel = "Torrent peer'larına bağlanılıyor ve tamponlanıyor…$seedersHint"
            val resolvedRes = runCatching {
                repo.resolveTorrentCandidate(
                    dev.falsis.vessel.data.ResolveDebridRequest(
                        url = cand.url,
                        torrent = cand.torrent,
                        preferredTarget = cand.debridCache?.takeIf { it.state == "cached" }?.target,
                        allowUncachedQueue = false,
                        season = if (activeDetail.type == "movie") null else currentEpisode.season,
                        episode = if (activeDetail.type == "movie") null else currentEpisode.episode,
                    ),
                )
            }
            torrentStatusLabel = null
            val res = resolvedRes.getOrElse { err ->
                isBuffering = false
                playbackError = err.message ?: "Torrent başlatılamadı"
                return
            }
            val directUrl = res.url?.takeIf { it.isNotBlank() }
            if (res.status != "ready" || directUrl == null) {
                isBuffering = false
                playbackError = res.message ?: "Torrent çözümlenemedi (${res.status})"
                return
            }
            effectiveCand = cand.copy(
                url = directUrl,
                kind = "auto",
                headers = res.headers,
                flags = if (res.headers.isNotEmpty()) (cand.flags + "requires_proxy").distinct() else cand.flags,
            )
        }

        val isLocalLoopback =
            effectiveCand.url.startsWith("http://127.0.0.1:") || effectiveCand.url.startsWith("http://localhost:")
        val isYouTubeUrl = effectiveCand.url.lowercase(Locale.US).let { lower ->
            lower.contains("youtube.com/") || lower.contains("youtu.be/") || lower.contains("youtube-nocookie.com/")
        }
        val candidateForProxy = if (!isLocalLoopback && (forceProxy || effectiveCand.url.startsWith("http://", ignoreCase = true))) {
            effectiveCand.copy(flags = (effectiveCand.flags + "requires_proxy").distinct())
        } else {
            effectiveCand
        }
        val resolvedUrl = if (isLocalLoopback) {
            effectiveCand.url
        } else {
            val prepRes = runCatching { repo.preparePlaybackUrl(candidateForProxy) }
            if (prepRes.isFailure && isYouTubeUrl) {
                isBuffering = false
                playbackError = prepRes.exceptionOrNull()?.message ?: "YouTube videosu çözümlenemedi"
                return
            }
            prepRes.getOrElse { effectiveCand.url }
        }
        val proxied = !isLocalLoopback &&
            (resolvedUrl.startsWith("http://127.0.0.1:") || resolvedUrl.startsWith("http://localhost:"))
        lastLoadWasProxied = proxied || isLocalLoopback

        // Only attach upstream headers directly when bypassing the local proxy;
        // when proxied, the Rust loopback proxy injects them cleanly upstream.
        val effectiveHeaders = if (!lastLoadWasProxied) effectiveCand.headers else emptyMap()
        val lowerRaw = effectiveCand.url.lowercase(Locale.US)
        val lowerResolved = resolvedUrl.lowercase(Locale.US)
        val isHls = forceHls ||
            effectiveCand.kind.equals("hls", ignoreCase = true) ||
            lowerRaw.contains(".m3u8") ||
            lowerResolved.contains(".m3u8")
        val isDash = effectiveCand.kind.equals("dash", ignoreCase = true) ||
            lowerRaw.contains(".mpd") ||
            lowerResolved.contains(".mpd")

        if (controller is ExoPlayerController) {
            controller.loadWithOptions(
                url = resolvedUrl,
                headers = effectiveHeaders,
                startPositionMs = startPosMs,
                isLive = isLive,
                forceHlsMime = isHls,
                forceDashMime = isDash,
                disableEmbeddedText = activeExternalSubIndex >= 0 || embeddedSubsDisabled,
            )
        } else {
            controller.load(
                url = resolvedUrl,
                headers = effectiveHeaders,
                startPositionMs = startPosMs,
                isLive = isLive,
            )
        }
        controller.setSpeed(if (isLive) 1.0f else playbackSpeed)
        controller.setVolume(if (isMuted) 0f else playerVolume)
    }

    LaunchedEffect(controller, showStatsHud) {
        controller.setStatsPollingEnabled(showStatsHud)
    }

    LaunchedEffect(showStatsHud, selectedIndex) {
        if (!showStatsHud) return@LaunchedEffect
        while (true) {
            val backend = runCatching { repo.getPlaybackStats() }.getOrDefault(PlaybackStats())
            val snap = controller.stats.value
            val resParts = snap.resolution?.split('x')
            val w = resParts?.getOrNull(0)?.toIntOrNull()
            val h = resParts?.getOrNull(1)?.toIntOrNull()
            val cand = activeCandidate
            playbackStats = backend.copy(
                bufferSeconds = snap.bufferSeconds ?: backend.bufferSeconds,
                width = w ?: backend.width,
                height = h ?: backend.height,
                videoCodec = snap.videoCodec ?: backend.videoCodec,
                audioCodec = snap.audioCodec ?: backend.audioCodec,
                videoBitrateBps = snap.videoBitrateBps ?: backend.videoBitrateBps,
                audioBitrateBps = snap.audioBitrateBps ?: backend.audioBitrateBps,
                fileSizeBytes = cand?.torrent?.sizeBytes ?: backend.fileSizeBytes,
                isDebridStream = backend.isDebridStream || cand?.torrent != null || cand?.debridCache != null,
            )
            delay(1000)
        }
    }

    val isInPipMode = LocalIsInPipMode.current
    val prefetchedNextStreams = remember(pluginId, nativeId) { mutableMapOf<String, StreamResult>() }
    val nextEpPrefetchKey = remember(nextEpisode, isLive) {
        if (!isLive) nextEpisode?.streamId else null
    }
    LaunchedEffect(nextEpPrefetchKey, currentPosMs, totalDurMs) {
        val nextSid = nextEpPrefetchKey ?: return@LaunchedEffect
        if (totalDurMs > 120_000L && (totalDurMs - currentPosMs) in 1L..90_000L && !prefetchedNextStreams.containsKey(nextSid)) {
            runCatching { repo.getStreams(pluginId, nextSid) }
                .onSuccess { sr ->
                    if (sr.streams.isNotEmpty()) {
                        prefetchedNextStreams[nextSid] = sr
                    }
                }
        }
    }

    fun playEpisode(target: Episode) {
        if (switchingEpisode) return
        val directChannelCands = channelStreams[target.streamId]
        if (!directChannelCands.isNullOrEmpty()) {
            currentEpisode = target
            activeDetail = activeDetail.copy(
                title = target.title?.takeIf { it.isNotBlank() } ?: activeDetail.title,
                poster = target.thumbnail ?: activeDetail.poster,
                backdrop = target.thumbnail ?: activeDetail.backdrop,
            )
            activeStreamResult = StreamResult(streams = directChannelCands)
            selectedIndex = if (isLive) {
                repo.getPreferredLiveStreamIndex(pluginId, activeDetail.nativeId, target.streamId, directChannelCands)
            } else {
                directChannelCands.indexOfFirst { it.isDefault }.takeIf { it >= 0 } ?: 0
            }
            currentStartPosMs = 0L
            forceHlsRetry = false
            forceProxyRetry = false
            dismissedSkipKeys = emptySet()
            dismissUpNext = false
            skipSegments = emptyList()
            lastSkipFetchDurationMs = -1L
            playbackError = null
            activeDrawer = null
            if (isLive) showHud(target.title?.takeIf { it.isNotBlank() } ?: activeDetail.title)
            bumpControls()
            return
        }

        val prefetched = prefetchedNextStreams.remove(target.streamId)
        if (prefetched != null && prefetched.streams.isNotEmpty()) {
            currentEpisode = target
            activeStreamResult = prefetched
            selectedIndex = prefetched.streams.indexOfFirst { it.isDefault }.takeIf { it >= 0 } ?: 0
            currentStartPosMs = 0L
            forceHlsRetry = false
            forceProxyRetry = false
            dismissedSkipKeys = emptySet()
            dismissUpNext = false
            skipSegments = emptyList()
            lastSkipFetchDurationMs = -1L
            playbackError = null
            activeDrawer = null
            bumpControls()
            return
        }

        switchingEpisode = true
        scope.launch {
            runCatching { repo.getStreams(pluginId, target.streamId) }
                .onSuccess { sr ->
                    if (sr.streams.isEmpty()) {
                        repo.notify(
                            if (isLive) "No playable streams found for ${target.title ?: "channel"}."
                            else VesselI18n.tr("details.no_streams"),
                        )
                    } else {
                        currentEpisode = target
                        if (isLive) {
                            activeDetail = activeDetail.copy(
                                title = target.title?.takeIf { it.isNotBlank() } ?: activeDetail.title,
                                poster = target.thumbnail ?: activeDetail.poster,
                                backdrop = target.thumbnail ?: activeDetail.backdrop,
                            )
                            showHud(target.title?.takeIf { it.isNotBlank() } ?: activeDetail.title)
                        }
                        activeStreamResult = sr
                        selectedIndex = if (isLive) {
                            repo.getPreferredLiveStreamIndex(pluginId, activeDetail.nativeId, target.streamId, sr.streams)
                        } else {
                            sr.streams.indexOfFirst { it.isDefault }.takeIf { it >= 0 } ?: 0
                        }
                        currentStartPosMs = 0L
                        forceHlsRetry = false
                        forceProxyRetry = false
                        dismissedSkipKeys = emptySet()
                        dismissUpNext = false
                        skipSegments = emptyList()
                        lastSkipFetchDurationMs = -1L
                        playbackError = null
                        activeDrawer = null
                    }
                }
                .onFailure {
                    repo.notifyError(it, "Failed to load episode")
                }
            switchingEpisode = false
        }
    }

    LaunchedEffect(controllerState) {
        isPlaying = controllerState.isPlaying
        isBuffering = controllerState.isBuffering
        val dur = controllerState.durationMs
        if (dur > 0L) {
            totalDurMs = dur
            if (dur > 10_000L && (lastSkipFetchDurationMs <= 0L || abs(dur - lastSkipFetchDurationMs) > 30_000L)) {
                scope.launch { refreshSkipSegments(dur) }
            }
        }
        if (!isScrubbing) {
            currentPosMs = controllerState.positionMs
        }
        bufferedPosMs = controllerState.bufferedPositionMs
    }

    LaunchedEffect(controllerState.error, controllerState.unrecognizedFormat, selectedIndex) {
        val err = controllerState.error ?: return@LaunchedEffect
        val cand = activeStreamResult.streams.getOrNull(selectedIndex)
            ?: activeStreamResult.streams.firstOrNull()

        if (controllerState.unrecognizedFormat && !forceHlsRetry && cand != null) {
            forceHlsRetry = true
            isBuffering = true
            val resumeMs = if (isLive) 0L else controllerState.positionMs.coerceAtLeast(0L)
            loadCandidate(cand, resumeMs, forceHls = true, forceProxy = forceProxyRetry)
            return@LaunchedEffect
        }

        if (!lastLoadWasProxied && !forceProxyRetry && cand != null) {
            forceProxyRetry = true
            forceHlsRetry = false
            isBuffering = true
            val resumeMs = if (isLive) 0L else controllerState.positionMs.coerceAtLeast(0L)
            loadCandidate(cand, resumeMs, forceHls = false, forceProxy = true)
            return@LaunchedEffect
        }

        if (prefs.playback.androidPlayerEngine == "auto" &&
            !isLive &&
            controller is ExoPlayerController &&
            !autoMpvFallbackForStream &&
            controllerState.unrecognizedFormat
        ) {
            val resumeMs = controllerState.positionMs.coerceAtLeast(currentStartPosMs)
            if (resumeMs > 0L) currentStartPosMs = resumeMs
            forceHlsRetry = false
            forceProxyRetry = false
            isBuffering = true
            autoMpvFallbackForStream = true
            return@LaunchedEffect
        }

        if (selectedIndex + 1 < activeStreamResult.streams.size) {
            forceHlsRetry = false
            forceProxyRetry = false
            isBuffering = true
            currentStartPosMs = if (isLive) 0L else controllerState.positionMs.coerceAtLeast(0L)
            selectedIndex += 1
            return@LaunchedEffect
        }

        isBuffering = false
        isPlaying = false
        controlsVisible = true
        playbackError = err
    }

    LaunchedEffect(activeCandidate, currentEpisode, controller) {
        val cand = activeCandidate ?: return@LaunchedEffect
        forceHlsRetry = false
        forceProxyRetry = false
        lastSkipFetchDurationMs = -1L
        totalDurMs = 0L
        currentPosMs = if (isLive) 0L else currentStartPosMs
        bufferedPosMs = 0L
        loadCandidate(cand, currentStartPosMs, forceHls = false, forceProxy = false)
        refreshSkipSegments(0L)
    }

    val autoDeletedDownloadKeys = remember { mutableSetOf<String>() }

    fun buildProgressSnapshot(posMs: Long, durMs: Long): PlaybackProgress? {
        if (isLive || posMs < 2000L) return null
        val completed = dev.falsis.vessel.data.OfflineProgressHelper.isPlaybackCompleted(
            positionMs = posMs,
            durationMs = durMs,
            completionRemainingMinutes = prefs.playback.completionRemainingMinutes,
            watchedThresholdPercent = prefs.playback.watchedThresholdPercent,
            completionMode = prefs.playback.completionMode,
        )
        return PlaybackProgress(
            media = MediaRef(pluginId, nativeId),
            streamId = currentEpisode.streamId,
            season = currentEpisode.season,
            episode = currentEpisode.episode,
            absoluteEpisode = currentEpisode.absoluteEpisode,
            title = activeDetail.title,
            posterUrl = activeDetail.poster,
            backdropUrl = activeDetail.backdrop,
            episodeTitle = currentEpisode.title,
            positionMs = posMs,
            durationMs = durMs,
            completed = completed,
            lastWatchedAt = java.time.Instant.now().toString(),
        )
    }

    suspend fun persistProgress(posMs: Long, durMs: Long) {
        val snap = buildProgressSnapshot(posMs, durMs) ?: return
        runCatching { repo.recordProgress(snap) }
        if (snap.completed && prefs.playback.autoDeleteWatchedDownloads) {
            val key = "$pluginId:$nativeId:${currentEpisode.streamId}"
            if (autoDeletedDownloadKeys.add(key)) {
                runCatching {
                    val match = repo.listDownloads().firstOrNull { dl ->
                        dl.status == "completed" &&
                            (dl.id == currentEpisode.streamId ||
                                (dl.pluginId == pluginId &&
                                    dl.nativeId == nativeId &&
                                    ((dl.season == null && dl.episode == null) ||
                                        (dl.season == currentEpisode.season && dl.episode == currentEpisode.episode))))
                    }
                    if (match != null) {
                        repo.deleteDownload(match.id)
                    }
                }
            }
        }
    }

    LaunchedEffect(controller, currentEpisode) {
        var tick = 0
        while (true) {
            val st = controller.state.value
            val dur = st.durationMs.coerceAtLeast(0L)
            tick++
            if (tick % 10 == 0 && st.isPlaying) {
                persistProgress(st.positionMs.coerceAtLeast(0L), dur)
            }
            delay(250L)
        }
    }

    DisposableEffect(controller) {
        val lifecycleOwner = activity as? androidx.lifecycle.LifecycleOwner
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_PAUSE || event == androidx.lifecycle.Lifecycle.Event.ON_STOP) {
                val st = controller.state.value
                val snap = buildProgressSnapshot(st.positionMs.coerceAtLeast(0L), st.durationMs.coerceAtLeast(0L))
                if (snap != null) {
                    kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO).launch {
                        runCatching { repo.recordProgress(snap) }
                    }
                }
            }
        }
        lifecycleOwner?.lifecycle?.addObserver(observer)
        onDispose {
            lifecycleOwner?.lifecycle?.removeObserver(observer)
            val st = controller.state.value
            val snap = buildProgressSnapshot(st.positionMs.coerceAtLeast(0L), st.durationMs.coerceAtLeast(0L))
            kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO).launch {
                if (snap != null) {
                    runCatching { repo.recordProgress(snap) }
                }
                runCatching { repo.stopActiveTorrentSessions() }
            }
            controller.release()
        }
    }

    DisposableEffect(Unit) {
        val win = activity?.window
        win?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        val insetsController = win?.let { WindowCompat.getInsetsController(it, view) }
        insetsController?.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        insetsController?.hide(WindowInsetsCompat.Type.systemBars())
        // Default to landscape orientation when entering Player
        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE

        onDispose {
            insetsController?.show(WindowInsetsCompat.Type.systemBars())
            win?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    val validSkipSegments = remember(skipSegments, totalDurMs, isLive) {
        if (isLive) {
            emptyList()
        } else {
            val durMs = totalDurMs.takeIf { it > 10_000L } ?: 0L
            skipSegments.filter { seg ->
                if (durMs > 0L && seg.startMs >= durMs - 1500L) return@filter false
                val effectiveEnd = when {
                    seg.endMs != null && durMs > 0L -> minOf(seg.endMs, durMs)
                    seg.endMs != null -> seg.endMs
                    else -> durMs
                }
                if (effectiveEnd > 0L) {
                    val span = effectiveEnd - seg.startMs
                    if (span < 3000L) return@filter false
                    if (durMs > 0L && span > (durMs * 0.85).toLong()) return@filter false
                }
                true
            }
        }
    }

    val activeSkip = remember(validSkipSegments, currentPosMs, totalDurMs, dismissedSkipKeys, playbackError) {
        if (playbackError != null) {
            null
        } else {
            val durMs = totalDurMs.takeIf { it > 10_000L } ?: 0L
            validSkipSegments.firstOrNull { seg ->
                val key = "${seg.type}:${seg.startMs}:${seg.endMs ?: "end"}"
                if (key in dismissedSkipKeys) return@firstOrNull false
                val end = seg.endMs ?: if (durMs > 0L) durMs else Long.MAX_VALUE
                currentPosMs >= seg.startMs && currentPosMs < end - 400L
            }
        }
    }

    val showUpNext = remember(
        nextEpisode,
        totalDurMs,
        currentPosMs,
        dismissUpNext,
        prefs.playback.autoPlayNext,
        prefs.playback.autoNextDelaySecs,
        isLive,
        activeSkip,
    ) {
        if (!prefs.playback.autoPlayNext || isLive || activeSkip != null || nextEpisode == null || dismissUpNext || totalDurMs <= 30_000L) {
            false
        } else {
            val triggerWindowMs = (prefs.playback.autoNextDelaySecs.coerceIn(3, 30)) * 1000L
            (totalDurMs - currentPosMs) in 0..triggerWindowMs
        }
    }

    LaunchedEffect(showUpNext, nextEpisode?.streamId, isLocked, activeDrawer) {
        if (!showUpNext || nextEpisode == null || isLocked || activeDrawer != null) {
            upNextCountdownSecs = 0
            return@LaunchedEffect
        }
        val start = prefs.playback.autoNextDelaySecs.coerceIn(3, 30)
        upNextCountdownSecs = start
        while (upNextCountdownSecs > 0) {
            delay(1000L)
            upNextCountdownSecs -= 1
        }
        if (showUpNext && !dismissUpNext) {
            playEpisode(nextEpisode)
        }
    }

    LaunchedEffect(secondarySubIndex, availableExternalSubs, isLive) {
        if (isLive || secondarySubIndex < 0 || secondarySubIndex >= availableExternalSubs.size) {
            secondaryCues = emptyList()
            return@LaunchedEffect
        }
        val track = availableExternalSubs[secondarySubIndex]
        if (track.source.kind == "inline_content") {
            secondaryCues = parseSubtitles(track.source.content.orEmpty(), track.format)
            return@LaunchedEffect
        }
        val rawUrl = track.source.url?.takeIf { it.isNotBlank() } ?: run {
            secondaryCues = emptyList()
            return@LaunchedEffect
        }
        runCatching { repo.fetchTextViaProxy(rawUrl, track.source.headers) }
            .onSuccess { secondaryCues = parseSubtitles(it, track.format) }
            .onFailure { secondaryCues = emptyList() }
    }

    val activeSecondaryLines = remember(secondaryCues, currentPosMs, subtitleDelayMs, secondarySubIndex, isLive) {
        if (isLive || secondarySubIndex < 0 || secondaryCues.isEmpty()) {
            emptyList()
        } else {
            findActiveSubtitleLines(secondaryCues, currentPosMs - subtitleDelayMs)
        }
    }

    val activeExternalLines = remember(externalCues, currentPosMs, subtitleDelayMs, activeExternalSubIndex, isLive) {
        if (isLive || activeExternalSubIndex < 0 || externalCues.isEmpty()) {
            emptyList()
        } else {
            findActiveSubtitleLines(externalCues, currentPosMs - subtitleDelayMs)
        }
    }

    val fitLabel = when (resizeMode) {
        AspectRatioFrameLayout.RESIZE_MODE_ZOOM -> VesselI18n.tr("player.fit_fill")
        AspectRatioFrameLayout.RESIZE_MODE_FILL -> VesselI18n.tr("player.fit_stretch")
        else -> VesselI18n.tr("player.fit_contain")
    }

    fun togglePlayPause() {
        if (isPlaying) controller.pause() else controller.play()
        bumpControls()
    }

    fun seekByMs(deltaMs: Long) {
        if (isLive) return
        val cap = totalDurMs.takeIf { it > 0L } ?: Long.MAX_VALUE
        val target = (controller.state.value.positionMs + deltaMs).coerceIn(0L, cap)
        controller.seekTo(target)
        currentPosMs = target
        showHud(if (deltaMs < 0) VesselI18n.tr("player.seek_back_10") else VesselI18n.tr("player.seek_fwd_10"))
    }

    LaunchedEffect(activeDrawer) {
        if (activeDrawer == null) {
            subtitleTranscriptOpen = false
            subtitleTranscriptQuery = ""
        }
    }

    LaunchedEffect(controlsVisible, isLocked, activeDrawer, playbackError, subtitleTranscriptOpen, activeSkip, isTv) {
        if (playbackError != null && activeDrawer == null) {
            kotlinx.coroutines.delay(60)
            runCatching { errorRetryFocus.requestFocus() }
        } else if (activeDrawer != null && !isLocked) {
            kotlinx.coroutines.delay(110)
            runCatching { drawerFirstFocusRequester.requestFocus() }
                .onFailure { drawerCloseFocusRequester.requestFocusSafely() }
        } else if (activeDrawer == null) {
            if (!controlsVisible && !isLocked && isTv && activeSkip != null) {
                kotlinx.coroutines.delay(80)
                skipIntroFocusRequester.requestFocusSafely()
            } else if (!controlsVisible || isLocked) {
                runCatching { playerRootFocusRequester.requestFocus() }
            } else {
                kotlinx.coroutines.delay(50)
                playPauseFocusRequester.requestFocusSafely()
            }
        }
    }

    BackHandler(enabled = true) {
        when {
            isLocked -> {
                isLocked = false
                bumpControls()
            }
            activeDrawer == PlayerDrawer.SUBTITLES && subtitleTranscriptOpen -> {
                subtitleTranscriptOpen = false
                subtitleTranscriptQuery = ""
                bumpControls()
            }
            activeDrawer != null -> {
                activeDrawer = null
                bumpControls()
            }
            controlsVisible && playbackError == null -> {
                controlsVisible = false
            }
            isLive -> {
                onBack()
            }
            else -> {
                onGoToDetails()
            }
        }
    }

    fun toggleOrientation() {
        isLandscape = !isLandscape
        activity?.requestedOrientation = if (isLandscape) {
            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        } else {
            ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
        }
        bumpControls()
    }

    fun cycleFitMode() {
        val nextMode = when (resizeMode) {
            AspectRatioFrameLayout.RESIZE_MODE_FIT -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
            AspectRatioFrameLayout.RESIZE_MODE_ZOOM -> AspectRatioFrameLayout.RESIZE_MODE_FILL
            else -> AspectRatioFrameLayout.RESIZE_MODE_FIT
        }
        resizeMode = nextMode
        controller.setResizeMode(nextMode)
        val nextLabel = when (nextMode) {
            AspectRatioFrameLayout.RESIZE_MODE_ZOOM -> VesselI18n.tr("player.fit_fill")
            AspectRatioFrameLayout.RESIZE_MODE_FILL -> VesselI18n.tr("player.fit_stretch")
            else -> VesselI18n.tr("player.fit_contain")
        }
        showHud(nextLabel)
        bumpControls()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .focusRequester(playerRootFocusRequester)
            .focusProperties { canFocus = activeDrawer == null }
            .focusable()
            .onPreviewKeyEvent { ev ->
                if (ev.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                if (playbackError != null) return@onPreviewKeyEvent false
                if (isLocked) {
                    return@onPreviewKeyEvent when (ev.key) {
                        Key.DirectionCenter, Key.Enter, Key.NumPadEnter, Key.Back, Key.Escape -> {
                            isLocked = false
                            bumpControls()
                            true
                        }
                        else -> true
                    }
                }
                if (activeDrawer != null) {
                    if (ev.key == Key.Back || ev.key == Key.Escape) {
                        if (activeDrawer == PlayerDrawer.SUBTITLES && subtitleTranscriptOpen) {
                            subtitleTranscriptOpen = false
                            subtitleTranscriptQuery = ""
                        } else {
                            activeDrawer = null
                        }
                        bumpControls()
                        return@onPreviewKeyEvent true
                    }
                    if (isLive && activeDrawer == PlayerDrawer.EPISODES && ev.key == Key.DirectionRight) {
                        activeDrawer = null
                        return@onPreviewKeyEvent true
                    }
                    bumpControls()
                    return@onPreviewKeyEvent false
                }
                when (ev.nativeKeyEvent.keyCode) {
                    android.view.KeyEvent.KEYCODE_CHANNEL_UP,
                    android.view.KeyEvent.KEYCODE_PAGE_UP -> {
                        if (isLive && nextEpisode != null) {
                            playEpisode(nextEpisode)
                            return@onPreviewKeyEvent true
                        }
                    }
                    android.view.KeyEvent.KEYCODE_CHANNEL_DOWN,
                    android.view.KeyEvent.KEYCODE_PAGE_DOWN -> {
                        if (isLive && prevEpisode != null) {
                            playEpisode(prevEpisode)
                            return@onPreviewKeyEvent true
                        }
                    }
                }
                if (!controlsVisible) {
                    if (isTv && activeSkip != null && (skipIntroHasFocus || skipCloseHasFocus)) {
                        when (ev.key) {
                            Key.DirectionCenter, Key.Enter, Key.NumPadEnter -> return@onPreviewKeyEvent false
                            Key.DirectionRight -> if (skipIntroHasFocus) return@onPreviewKeyEvent false
                            Key.DirectionLeft -> if (skipCloseHasFocus) return@onPreviewKeyEvent false
                            else -> {}
                        }
                    }
                    return@onPreviewKeyEvent when (ev.key) {
                        Key.DirectionLeft -> {
                            val stepMs = (prefs.playback.seekStepSecs.coerceIn(5, 60) * 1000L)
                            if (isLive && episodes.size > 1) {
                                activeDrawer = PlayerDrawer.EPISODES
                                bumpControls()
                            } else if (!isLive) {
                                seekByMs(-stepMs)
                            } else {
                                bumpControls()
                            }
                            true
                        }
                        Key.MediaRewind -> {
                            val stepMs = (prefs.playback.seekStepSecs.coerceIn(5, 60) * 1000L)
                            if (!isLive) seekByMs(-stepMs) else bumpControls()
                            true
                        }
                        Key.DirectionRight, Key.MediaFastForward -> {
                            val stepMs = (prefs.playback.seekStepSecs.coerceIn(5, 60) * 1000L)
                            if (!isLive) seekByMs(stepMs) else bumpControls()
                            true
                        }
                        Key.Spacebar, Key.MediaPlayPause, Key.MediaPlay, Key.MediaPause -> {
                            togglePlayPause()
                            true
                        }
                        Key.Menu -> {
                            controlsVisible = true
                            activeDrawer = if (isLive && episodes.size > 1) PlayerDrawer.EPISODES else PlayerDrawer.SOURCES
                            true
                        }
                        Key.DirectionUp -> {
                            if (isLive && nextEpisode != null) {
                                playEpisode(nextEpisode)
                            } else {
                                bumpControls()
                            }
                            true
                        }
                        Key.DirectionDown -> {
                            if (isLive && prevEpisode != null) {
                                playEpisode(prevEpisode)
                            } else {
                                bumpControls()
                            }
                            true
                        }
                        Key.DirectionCenter, Key.Enter, Key.NumPadEnter -> {
                            bumpControls()
                            true
                        }
                        else -> false
                    }
                }
                when (ev.key) {
                    Key.Spacebar, Key.MediaPlayPause, Key.MediaPlay, Key.MediaPause -> {
                        togglePlayPause()
                        true
                    }
                    Key.MediaRewind -> {
                        seekByMs(-10_000L)
                        bumpControls()
                        true
                    }
                    Key.MediaFastForward -> {
                        seekByMs(10_000L)
                        bumpControls()
                        true
                    }
                    Key.Menu -> {
                        activeDrawer = PlayerDrawer.SOURCES
                        bumpControls()
                        true
                    }
                    Key.DirectionUp, Key.DirectionDown, Key.DirectionLeft, Key.DirectionRight -> {
                        bumpControls()
                        false
                    }
                    else -> false
                }
            },
    ) {
        // Video Surface + Embedded SubtitleView (ExoPlayer or libmpv/libass)
        when (controller) {
            is ExoPlayerController -> {
                AndroidView(
                    factory = { ctx ->
                        PlayerView(ctx).apply {
                            controller.attachPlayerView(this)
                            useController = false
                            this.resizeMode = resizeMode
                            setShowBuffering(PlayerView.SHOW_BUFFERING_NEVER)
                            isFocusable = false
                            isFocusableInTouchMode = false
                            descendantFocusability = ViewGroup.FOCUS_BLOCK_DESCENDANTS
                            layoutParams = FrameLayout.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT,
                            )
                        }
                    },
                    update = { pv ->
                        controller.attachPlayerView(pv)
                        pv.useController = false
                        pv.resizeMode = resizeMode
                        pv.subtitleView?.let { sv ->
                            val sub = prefs.subtitles
                            val fg = parseHexColor(sub.textColor, Color.White).toArgb()
                            val bgAlpha = (sub.backgroundOpacity.coerceIn(0, 100) * 255) / 100
                            val bg = if (sub.outlineStyle == "none") {
                                android.graphics.Color.TRANSPARENT
                            } else {
                                android.graphics.Color.argb(bgAlpha, 8, 10, 16)
                            }
                            val edge = when (sub.outlineStyle) {
                                "shadow" -> CaptionStyleCompat.EDGE_TYPE_DROP_SHADOW
                                "none" -> CaptionStyleCompat.EDGE_TYPE_NONE
                                else -> CaptionStyleCompat.EDGE_TYPE_OUTLINE
                            }
                            sv.setStyle(
                                CaptionStyleCompat(
                                    fg,
                                    bg,
                                    android.graphics.Color.TRANSPARENT,
                                    edge,
                                    android.graphics.Color.BLACK,
                                    if (sub.bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT,
                                ),
                            )
                            sv.setFractionalTextSize((sub.fontSizePx / 520f).coerceIn(0.035f, 0.11f))
                            sv.setBottomPaddingFraction((sub.bottomOffsetPx / 720f).coerceIn(0.02f, 0.30f))
                        }
                    },
                    modifier = Modifier.fillMaxSize(),
                )
            }
            is MpvKitController -> {
                AndroidView(
                    factory = { ctx -> controller.getOrCreateView(ctx) },
                    update = { controller.setResizeMode(resizeMode) },
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }

        // Touch Gesture Surface (Single tap toggle HUD, Double tap -10s/+10s, Long press 2x, Vertical swipe Brightness/Volume)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(isLive, playbackSpeed) {
                    awaitPointerEventScope {
                        while (true) {
                            val ev = awaitPointerEvent(PointerEventPass.Final)
                            if (longPressSpeedActive && ev.changes.none { it.pressed }) {
                                longPressSpeedActive = false
                                controller.setSpeed(if (isLive) 1.0f else playbackSpeed)
                            }
                        }
                    }
                }
                .pointerInput(isLocked, isLive) {
                    detectTapGestures(
                        onTap = {
                            if (activeDrawer != null) {
                                activeDrawer = null
                                bumpControls()
                            } else if (!isLocked) {
                                if (controlsVisible) {
                                    controlsVisible = false
                                } else {
                                    bumpControls()
                                }
                            } else {
                                controlsVisible = true
                            }
                        },
                        onDoubleTap = { offset ->
                            if (isLocked || isLive || !prefs.playback.gestureDoubleTap) return@detectTapGestures
                            val width = size.width.toFloat().coerceAtLeast(1f)
                            val stepSecs = prefs.playback.seekStepSecs.coerceIn(5, 60)
                            val delta = if (offset.x < width * 0.45f) -(stepSecs * 1000L) else (stepSecs * 1000L)
                            val target = (controller.state.value.positionMs + delta).coerceIn(
                                0L,
                                totalDurMs.takeIf { it > 0L } ?: Long.MAX_VALUE,
                            )
                            controller.seekTo(target)
                            currentPosMs = target
                            showHud(if (delta < 0) "-${stepSecs}s" else "+${stepSecs}s")
                            bumpControls()
                        },
                        onLongPress = {
                            if (isLocked || isLive || activeDrawer != null) return@detectTapGestures
                            longPressSpeedActive = true
                            val holdSpd = (prefs.playback.longPressSpeedX100.coerceIn(125, 300) / 100f)
                            controller.setSpeed(holdSpd)
                        },
                    )
                }
                .pointerInput(isLocked, isLive, activeDrawer, prevEpisode, nextEpisode, totalDurMs, effectiveUseDeviceBrightness) {
                    val touchSlop = viewConfiguration.touchSlop
                    awaitEachGesture {
                        val firstDown = awaitFirstDown(requireUnconsumed = false)
                        if (isLocked || activeDrawer != null) return@awaitEachGesture
                        val startX = firstDown.position.x
                        var mode = 0 // 0=undecided, 1=horizontal, 2=vertical, 3=pinch
                        var totalDx = 0f
                        var totalDy = 0f
                        var pinchAccum = 1f

                        while (true) {
                            val event = awaitPointerEvent()
                            val pressed = event.changes.filter { it.pressed }
                            if (pressed.isEmpty()) break

                            if (pressed.size >= 2) {
                                if (!prefs.playback.gesturePinch) continue
                                mode = 3
                                val zoom = event.calculateZoom()
                                if (abs(zoom - 1f) >= 0.01f) {
                                    pinchAccum *= zoom
                                    if (pinchAccum >= 1.22f) {
                                        pinchAccum = 1f
                                        val nextMode = when (resizeMode) {
                                            AspectRatioFrameLayout.RESIZE_MODE_FIT -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                                            AspectRatioFrameLayout.RESIZE_MODE_ZOOM -> AspectRatioFrameLayout.RESIZE_MODE_FILL
                                            else -> AspectRatioFrameLayout.RESIZE_MODE_FILL
                                        }
                                        if (nextMode != resizeMode) {
                                            resizeMode = nextMode
                                            controller.setResizeMode(nextMode)
                                            val lbl = when (nextMode) {
                                                AspectRatioFrameLayout.RESIZE_MODE_ZOOM -> VesselI18n.tr("player.fit_fill")
                                                AspectRatioFrameLayout.RESIZE_MODE_FILL -> VesselI18n.tr("player.fit_stretch")
                                                else -> VesselI18n.tr("player.fit_contain")
                                            }
                                            showHud(lbl)
                                        }
                                    } else if (pinchAccum <= 0.80f) {
                                        pinchAccum = 1f
                                        val nextMode = when (resizeMode) {
                                            AspectRatioFrameLayout.RESIZE_MODE_FILL -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                                            AspectRatioFrameLayout.RESIZE_MODE_ZOOM -> AspectRatioFrameLayout.RESIZE_MODE_FIT
                                            else -> AspectRatioFrameLayout.RESIZE_MODE_FIT
                                        }
                                        if (nextMode != resizeMode) {
                                            resizeMode = nextMode
                                            controller.setResizeMode(nextMode)
                                            val lbl = when (nextMode) {
                                                AspectRatioFrameLayout.RESIZE_MODE_ZOOM -> VesselI18n.tr("player.fit_fill")
                                                AspectRatioFrameLayout.RESIZE_MODE_FILL -> VesselI18n.tr("player.fit_stretch")
                                                else -> VesselI18n.tr("player.fit_contain")
                                            }
                                            showHud(lbl)
                                        }
                                    }
                                }
                                event.changes.forEach { it.consume() }
                                continue
                            }

                            if (mode == 3) continue // wait for all fingers up after pinch

                            val change = pressed.firstOrNull() ?: continue
                            val delta = change.positionChange()
                            if (delta.x == 0f && delta.y == 0f) continue
                            totalDx += delta.x
                            totalDy += delta.y

                            if (mode == 0) {
                                if (abs(totalDx) > touchSlop || abs(totalDy) > touchSlop) {
                                    mode = if (abs(totalDx) > abs(totalDy)) 1 else 2
                                    if (mode == 1 && prefs.playback.gestureSeek && !isLive && totalDurMs > 0L) {
                                        swipeSeekActive = true
                                        swipeSeekBaseMs = controller.state.value.positionMs.coerceAtLeast(0L)
                                        swipeSeekDeltaMs = 0L
                                    }
                                }
                            }

                            if (mode == 1) {
                                if (!prefs.playback.gestureSeek) continue
                                change.consume()
                                if (swipeSeekActive && !isLive && totalDurMs > 0L) {
                                    val width = size.width.toFloat().coerceAtLeast(1f)
                                    val deltaMs = ((totalDx / width) * 90_000f).toLong()
                                    val clampedTarget = (swipeSeekBaseMs + deltaMs).coerceIn(0L, totalDurMs.coerceAtLeast(1L))
                                    swipeSeekDeltaMs = clampedTarget - swipeSeekBaseMs
                                }
                            } else if (mode == 2) {
                                change.consume()
                                val width = size.width.toFloat().coerceAtLeast(1f)
                                val height = size.height.toFloat().coerceAtLeast(1f)
                                val deltaRatio = (-delta.y / height) * 1.45f
                                if (startX < width / 2f) {
                                    if (prefs.playback.gestureBrightness && !effectiveUseDeviceBrightness) {
                                        val win = activity?.window
                                        if (win != null) {
                                            val next = (virtualBrightness + deltaRatio).coerceIn(-0.72f, 1.0f)
                                            virtualBrightness = next
                                            val lp = win.attributes
                                            if (next <= 0f) {
                                                lp.screenBrightness = 0.01f
                                                extraDimAlpha = (-next).coerceIn(0f, 0.72f)
                                            } else {
                                                lp.screenBrightness = next.coerceIn(0.01f, 1.0f)
                                                extraDimAlpha = 0f
                                            }
                                            win.attributes = lp
                                            val normFrac = ((next + 0.72f) / 1.72f).coerceIn(0f, 1f)
                                            verticalBarType = "brightness"
                                            verticalBarFraction = normFrac
                                            verticalBarPercent = if (next < 0f) "-${((-next / 0.72f) * 100f).roundToInt()}%" else "${(next * 100f).roundToInt()}%"
                                            verticalBarNonce++
                                        }
                                    }
                                } else if (prefs.playback.gestureVolume && audioManager != null) {
                                    val maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
                                    val curVol = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
                                    val step = if (abs(deltaRatio) > 0.035f) (if (deltaRatio > 0) 1 else -1) else 0
                                    if (step != 0) {
                                        val nextVol = (curVol + step).coerceIn(0, maxVol)
                                        audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, nextVol, 0)
                                        isMuted = nextVol == 0
                                        val frac = nextVol.toFloat() / maxVol.toFloat()
                                        verticalBarType = "volume"
                                        verticalBarFraction = frac
                                        verticalBarPercent = "${(frac * 100f).roundToInt()}%"
                                        verticalBarNonce++
                                    }
                                }
                            }
                        }

                        // Gesture ended: commit seek or live channel switch
                        if (mode == 1) {
                            if (swipeSeekActive && !isLive) {
                                if (abs(swipeSeekDeltaMs) >= 1_000L) {
                                    val target = (swipeSeekBaseMs + swipeSeekDeltaMs).coerceIn(0L, totalDurMs.coerceAtLeast(1L))
                                    controller.seekTo(target)
                                    currentPosMs = target
                                }
                                swipeSeekActive = false
                                swipeSeekDeltaMs = 0L
                            } else if (isLive) {
                                if (totalDx < -90f && nextEpisode != null) {
                                    playEpisode(nextEpisode)
                                } else if (totalDx > 90f && prevEpisode != null) {
                                    playEpisode(prevEpisode)
                                }
                            }
                        }
                    }
                },
        )

        // Extra-Dim Black Overlay (below HUD, makes brightness genuinely dimmer than device hardware minimum)
        if (!effectiveUseDeviceBrightness && extraDimAlpha > 0.005f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = extraDimAlpha)),
            )
        }

        // Live Player Stats HUD Overlay
        val st = playbackStats
        if (showStatsHud && st != null) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = Color(0xD80C0D14),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .systemBarsPadding()
                    .padding(start = 16.dp, top = 74.dp),
            ) {
                Column(
                    modifier = Modifier.padding(12.dp).widthIn(min = 210.dp, max = 280.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = VesselI18n.tr("stats.title", "Stream Stats"),
                            color = palette.accent,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        Icon(
                            Icons.Default.Close,
                            contentDescription = VesselI18n.tr("common.close"),
                            tint = Color.White.copy(alpha = 0.7f),
                            modifier = Modifier.size(14.dp).clickable { showStatsHud = false },
                        )
                    }
                    Text(
                        text = "${VesselI18n.tr("stats.speed", "Speed")}: ${formatSizeBytes(st.networkSpeedBps)}/s",
                        color = Color.White,
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = FontFamily.Monospace,
                    )
                    Text(
                        text = "${VesselI18n.tr("stats.transferred", "Transferred")}: ${formatSizeBytes(st.totalBytesTransferred)}",
                        color = Color.White.copy(alpha = 0.85f),
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = FontFamily.Monospace,
                    )
                    st.bufferSeconds?.let { buf ->
                        Text(
                            text = "${VesselI18n.tr("stats.buffer", "Buffer")}: ${String.format(Locale.US, "%.1fs", buf)}",
                            color = Color.White.copy(alpha = 0.85f),
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = FontFamily.Monospace,
                        )
                    }
                    if (st.width != null && st.height != null) {
                        val fpsLabel = st.fps?.let { String.format(Locale.US, " · %.0ffps", it) }.orEmpty()
                        Text(
                            text = "${VesselI18n.tr("stats.resolution", "Resolution")}: ${st.width}x${st.height}$fpsLabel",
                            color = Color.White.copy(alpha = 0.85f),
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = FontFamily.Monospace,
                        )
                    }
                    st.videoCodec?.let { vc ->
                        val br = st.videoBitrateBps?.let { " · ${it / 1000} kbps" }.orEmpty()
                        Text(
                            text = "${VesselI18n.tr("stats.video", "Video")}: $vc$br",
                            color = Color.White.copy(alpha = 0.8f),
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = FontFamily.Monospace,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    st.audioCodec?.let { ac ->
                        val br = st.audioBitrateBps?.let { " · ${it / 1000} kbps" }.orEmpty()
                        Text(
                            text = "${VesselI18n.tr("stats.audio", "Audio")}: $ac$br",
                            color = Color.White.copy(alpha = 0.8f),
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = FontFamily.Monospace,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    st.fileSizeBytes?.takeIf { it > 0L }?.let { sz ->
                        Text(
                            text = "${VesselI18n.tr("stats.size", "Size")}: ${formatSizeBytes(sz)}",
                            color = Color.White.copy(alpha = 0.8f),
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = FontFamily.Monospace,
                        )
                    }
                    Text(
                        text = "${VesselI18n.tr("stats.source", "Transport")}: ${if (st.isDebridStream) "Debrid" else if (lastLoadWasProxied) "Proxy" else "Direct"}",
                        color = palette.accent,
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = FontFamily.Monospace,
                    )
                }
            }
        }

        // In-App Styled Subtitle Overlay (Desktop PlayerView .cs-subtitle-overlay parity)
        if (activeSecondaryLines.isNotEmpty() && !isLive) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(
                        top = if (secondarySubPos == "top") 26.dp else 0.dp,
                        bottom = if (secondarySubPos == "bottom_stacked") (prefs.subtitles.bottomOffsetPx + 72).dp else 0.dp,
                        start = 24.dp,
                        end = 24.dp,
                    ),
                contentAlignment = if (secondarySubPos == "top") Alignment.TopCenter else Alignment.BottomCenter,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    activeSecondaryLines.forEach { secLine ->
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = Color.Black.copy(alpha = (prefs.dualSubtitle.secondaryBackgroundOpacity.coerceIn(0, 100) / 100f)),
                        ) {
                            Text(
                                text = secLine,
                                color = Color(0xFFF9E2AF),
                                fontSize = ((prefs.subtitles.fontSizePx * prefs.dualSubtitle.secondaryFontScalePct) / 100f).coerceIn(12f, 44f).sp,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                            )
                        }
                    }
                }
            }
        }

        if (activeExternalLines.isNotEmpty() && !isLive) {
            val sub = prefs.subtitles
            val baseBottomDp = (sub.bottomOffsetPx.coerceIn(12, 220) * 0.45f).dp
            val raisedBottomDp = if (controlsVisible && !isLocked) baseBottomDp + 96.dp else baseBottomDp
            val bgAlpha = (sub.backgroundOpacity.coerceIn(0, 100) / 100f)
            val baseBgColor = parseHexColor(sub.backgroundColor, Color(0xFF080A10))
            val lineBg = if (sub.outlineStyle == "none" || bgAlpha <= 0.01f) Color.Transparent else baseBgColor.copy(alpha = bgAlpha)
            val cornerRadius = sub.boxCornerRadiusPx.coerceIn(0, 24).dp
            val padX = sub.boxPaddingXPx.coerceIn(0, 32).dp
            val padY = sub.boxPaddingYPx.coerceIn(0, 20).dp
            val fontFamily = when (sub.fontFamily) {
                "serif" -> FontFamily.Serif
                "monospace" -> FontFamily.Monospace
                else -> FontFamily.SansSerif
            }
            val outlineColor = parseHexColor(sub.outlineColor, Color.Black)
            val shadowAlpha = (sub.shadowOpacity.coerceIn(0, 100) / 100f)
            val shadowBlur = sub.shadowBlurPx.coerceIn(0, 16).toFloat()
            val outlineSize = sub.outlineSizePx.coerceIn(0, 8).toFloat()
            val textShadow = when (sub.outlineStyle) {
                "none" -> null
                "shadow" -> Shadow(color = outlineColor.copy(alpha = shadowAlpha), offset = Offset(0f, (outlineSize + 1f)), blurRadius = shadowBlur.coerceAtLeast(1f))
                else -> Shadow(color = outlineColor.copy(alpha = shadowAlpha), offset = Offset(outlineSize.coerceAtLeast(1f), outlineSize.coerceAtLeast(1f)), blurRadius = shadowBlur.coerceAtLeast(1f))
            }
            val fontSizeSp = (sub.fontSizePx.coerceIn(14, 52) * 0.68f)
            val lineHeightFactor = (sub.lineHeightPct.coerceIn(95, 160) / 100f)
            val combinedText = activeExternalLines.joinToString("\n")
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 24.dp)
                    .padding(bottom = raisedBottomDp)
                    .clip(RoundedCornerShape(cornerRadius))
                    .background(lineBg)
                    .padding(horizontal = padX, vertical = padY),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = combinedText,
                    textAlign = TextAlign.Center,
                    style = TextStyle(
                        color = parseHexColor(sub.textColor, Color.White),
                        fontSize = fontSizeSp.sp,
                        lineHeight = (fontSizeSp * lineHeightFactor).sp,
                        letterSpacing = (sub.letterSpacingPct.coerceIn(-5, 20) * 0.08f).sp,
                        fontWeight = if (sub.bold) FontWeight.Bold else FontWeight.SemiBold,
                        fontFamily = fontFamily,
                        shadow = textShadow,
                        platformStyle = androidx.compose.ui.text.PlatformTextStyle(includeFontPadding = false),
                    ),
                )
            }
        }

        // Extracted HUD / controls / overlays into a dedicated Composable method to keep
        // PlayerScreenBody DEX register pressure well below ART's 256-register verifier ceiling.
        PlayerControlsOverlay(
            repo = repo,
            pluginId = pluginId,
            scope = scope,
            palette = palette,
            isLive = isLive,
            isTv = isTv,
            isInPipMode = isInPipMode,
            episodes = episodes,
            prevEpisode = prevEpisode,
            nextEpisode = nextEpisode,
            activeCandidate = activeCandidate,
            validSkipSegments = validSkipSegments,
            activeSkip = activeSkip,
            showUpNext = showUpNext,
            controller = controller,
            onBack = onBack,
            onGoToDetails = onGoToDetails,
            playEpisode = ::playEpisode,
            togglePlayPause = ::togglePlayPause,
            toggleOrientation = ::toggleOrientation,
            bumpControls = ::bumpControls,
            showHud = ::showHud,
            onLoadCandidate = { cand, startPos, fHls, fProxy ->
                loadCandidate(cand, startPos, fHls, fProxy)
            },
        )

        // Compact Slide-Over Drawer (extracted to its own Composable method to keep DEX method size & register count low)
        PlayerDrawerOverlay(
            repo = repo,
            pluginId = pluginId,
            scope = scope,
            palette = palette,
            prefs = prefs,
            plugins = plugins,
            isLive = isLive,
            isTv = isTv,
            episodes = episodes,
            currentEpIdx = currentEpIdx,
            activeCandidate = activeCandidate,
            availableExternalSubs = availableExternalSubs,
            audioTracks = audioTracks,
            embeddedSubTracks = embeddedSubTracks,
            controller = controller,
            playerProfiles = playerProfiles,
            activeSessionProfile = activeSessionProfile,
            defaultPreferredSubLangs = defaultPreferredSubLangs,
            playEpisode = ::playEpisode,
            runExternalSubSearch = ::runExternalSubSearch,
            bumpControls = ::bumpControls,
            showHud = ::showHud,
        )
    }
}

@kotlin.OptIn(ExperimentalLayoutApi::class)
@OptIn(UnstableApi::class)
@Composable
private fun PlayerScreenState.PlayerControlsOverlay(
    repo: VesselRepository,
    pluginId: String,
    scope: kotlinx.coroutines.CoroutineScope,
    palette: dev.falsis.vessel.ui.theme.VesselPalette,
    isLive: Boolean,
    isTv: Boolean,
    isInPipMode: Boolean,
    episodes: List<Episode>,
    prevEpisode: Episode?,
    nextEpisode: Episode?,
    activeCandidate: StreamCandidate?,
    validSkipSegments: List<SkipSegment>,
    activeSkip: SkipSegment?,
    showUpNext: Boolean,
    controller: VesselPlayerController,
    onBack: () -> Unit,
    onGoToDetails: () -> Unit,
    playEpisode: (Episode) -> Unit,
    togglePlayPause: () -> Unit,
    toggleOrientation: () -> Unit,
    bumpControls: () -> Unit,
    showHud: (String) -> Unit,
    onLoadCandidate: suspend (StreamCandidate, Long, Boolean, Boolean) -> Unit,
) {
    Box(modifier = Modifier.fillMaxSize()) {
        val showStreamLoadingOverlay =
            !streamLoadingSkipped && activeStreamResult.streams.isEmpty() && (isDiscoveringStreams || discoveryError != null)

        // Top & Bottom Cinematic Vignettes
        AnimatedVisibility(
            visible = controlsVisible && !isLocked && !isInPipMode && !showStreamLoadingOverlay,
            enter = fadeIn(),
            exit = fadeOut(),
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(160.dp)
                        .align(Alignment.TopCenter)
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Black.copy(alpha = 0.82f), Color.Transparent),
                            ),
                        ),
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(200.dp)
                        .align(Alignment.BottomCenter)
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, Color.Black.copy(alpha = 0.88f)),
                            ),
                        ),
                )
            }
        }

        // Opposite-Side CloudStream Vertical Volume Bar (LEFT when dragging right half)
        AnimatedVisibility(
            visible = verticalBarType == "volume",
            enter = fadeIn(tween(120)),
            exit = fadeOut(tween(180)),
            modifier = Modifier
                .align(Alignment.CenterStart)
                .systemBarsPadding()
                .padding(start = 22.dp),
        ) {
            CloudStreamVerticalBar(
                fraction = verticalBarFraction,
                percentText = verticalBarPercent,
                isBrightness = false,
                accentColor = palette.accent,
            )
        }

        // Opposite-Side CloudStream Vertical Brightness Bar (RIGHT when dragging left half)
        AnimatedVisibility(
            visible = verticalBarType == "brightness",
            enter = fadeIn(tween(120)),
            exit = fadeOut(tween(180)),
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .systemBarsPadding()
                .padding(end = 22.dp),
        ) {
            CloudStreamVerticalBar(
                fraction = verticalBarFraction,
                percentText = verticalBarPercent,
                isBrightness = true,
                isExtraDim = virtualBrightness < 0f,
                accentColor = palette.accent,
            )
        }

        // YouTube-style Horizontal Swipe-to-Seek Center Preview
        AnimatedVisibility(
            visible = swipeSeekActive && abs(swipeSeekDeltaMs) >= 500L,
            enter = fadeIn(tween(100)),
            exit = fadeOut(tween(140)),
            modifier = Modifier.align(Alignment.Center),
        ) {
            val targetMs = (swipeSeekBaseMs + swipeSeekDeltaMs).coerceIn(0L, totalDurMs.coerceAtLeast(1L))
            val sign = if (swipeSeekDeltaMs >= 0L) "+" else "-"
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = Color(0xE00C0D16),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.18f)),
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = "$sign${formatClockMs(abs(swipeSeekDeltaMs))}",
                        color = palette.accent,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "${formatClockMs(targetMs)} / ${formatClockMs(totalDurMs)}",
                        color = Color.White.copy(alpha = 0.85f),
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
            }
        }

        // Instant-Open Progressive Stream Loading Screen (hides player HUD until ready or skipped)
        if (showStreamLoadingOverlay) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xF208090F))
                    .systemBarsPadding(),
            ) {
                Row(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    HudCircleIconButton(onClick = onBack, size = 36.dp) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = VesselI18n.tr("common.back"), tint = Color.White, modifier = Modifier.size(18.dp))
                    }
                    Column {
                        Text(activeDetail.title, color = Color.White, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (activeDetail.type != "movie") {
                            Text("S${currentEpisode.season} · E${currentEpisode.episode}", color = Color.White.copy(alpha = 0.7f), style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
                Column(
                    modifier = Modifier.align(Alignment.Center).padding(horizontal = 28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (isDiscoveringStreams) {
                        CircularProgressIndicator(color = palette.accent, strokeWidth = 3.dp)
                        Text(
                            text = VesselI18n.trf(
                                "player.discovering_streams",
                                "found" to activeStreamResult.streams.size,
                                "checked" to discoveryCheckedCount,
                                "total" to discoveryTotalCount,
                                fallback = "Searching streams… (${activeStreamResult.streams.size} found · $discoveryCheckedCount/$discoveryTotalCount)",
                            ),
                            color = Color.White,
                            style = MaterialTheme.typography.bodyMedium,
                            textAlign = TextAlign.Center,
                        )
                        OutlinedButton(
                            onClick = {
                                streamLoadingSkipped = true
                                controlsVisible = true
                                activeDrawer = PlayerDrawer.SOURCES
                            },
                            modifier = Modifier.vesselFocusBorder(RoundedCornerShape(10.dp)),
                        ) {
                            Text(VesselI18n.tr("player.skip_loading", "Skip Loading"), color = Color.White)
                        }
                    } else {
                        Text(
                            text = discoveryError ?: VesselI18n.tr("player.no_streams_found", "No streams found"),
                            color = Color.White,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.Center,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = {
                                    streamLoadingSkipped = false
                                    discoveryRetryNonce++
                                },
                                modifier = Modifier.vesselFocusBorder(RoundedCornerShape(10.dp)),
                            ) {
                                Text(VesselI18n.tr("common.retry", "Retry"))
                            }
                            OutlinedButton(
                                onClick = onBack,
                                modifier = Modifier.vesselFocusBorder(RoundedCornerShape(10.dp)),
                            ) {
                                Text(VesselI18n.tr("common.back"), color = Color.White)
                            }
                        }
                    }
                }
            }
        }

        // Gesture Feedback Pill (for 2x long press & pinch fit mode changes)
        AnimatedVisibility(
            visible = longPressSpeedActive || gestureHudLabel != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .systemBarsPadding()
                .padding(top = 72.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = Color(0xD60A0B12),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.18f)),
            ) {
                Text(
                    text = if (longPressSpeedActive) "2x »" else gestureHudLabel.orEmpty(),
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }
        }

        // Center Buffering / Loading Indicator (always shown during torrent peer connect, or when HUD is hidden)
        if ((isBuffering || switchingEpisode || torrentStatusLabel != null) && playbackError == null && (!controlsVisible || isLocked || torrentStatusLabel != null)) {
            Column(
                modifier = Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                CircularProgressIndicator(color = palette.accent, strokeWidth = 3.dp)
                Text(
                    text = torrentStatusLabel ?: if (switchingEpisode) {
                        VesselI18n.tr("player.loading_episode", "Sonraki bölüm yükleniyor…")
                    } else {
                        VesselI18n.tr("common.loading", "Tamponlanıyor…")
                    },
                    color = Color.White.copy(alpha = 0.92f),
                    style = MaterialTheme.typography.labelMedium,
                )
            }
        }

        // Desktop-Parity Error Overlay
        if (playbackError != null && activeDrawer == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xD905050A))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                    ) {},
                contentAlignment = Alignment.Center,
            ) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = palette.bgSurface,
                    border = BorderStroke(1.dp, palette.border.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .widthIn(max = 440.dp)
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp),
                ) {
                    Column(
                        modifier = Modifier.padding(22.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = VesselI18n.tr("player.error_title", "Oynatma Sorunu"),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = palette.textPrimary,
                        )
                        Text(
                            text = playbackError.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textMuted,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Button(
                                onClick = {
                                    val cand = activeCandidate ?: return@Button
                                    forceHlsRetry = false
                                    forceProxyRetry = false
                                    scope.launch {
                                        onLoadCandidate(
                                            cand,
                                            if (isLive) 0L else currentPosMs,
                                            false,
                                            false,
                                        )
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = palette.accent),
                                modifier = Modifier
                                    .focusRequester(errorRetryFocus)
                                    .vesselFocusBorder(RoundedCornerShape(999.dp)),
                            ) {
                                Text(VesselI18n.tr("common.retry", "Tekrar Dene"), color = Color(0xFF0B0B12))
                            }
                            if (activeStreamResult.streams.size > 1) {
                                OutlinedButton(
                                    onClick = {
                                        playbackError = null
                                        controlsVisible = false
                                        activeDrawer = PlayerDrawer.SOURCES
                                    },
                                    modifier = Modifier.vesselFocusBorder(RoundedCornerShape(999.dp)),
                                ) {
                                    Text("${VesselI18n.tr("details.sources", "Sources")} (${activeStreamResult.streams.size})")
                                }
                            }
                            if (!isLive) {
                                TextButton(
                                    onClick = onGoToDetails,
                                    modifier = Modifier.vesselFocusBorder(RoundedCornerShape(999.dp)),
                                ) {
                                    Text(VesselI18n.tr("player.go_to_details"))
                                }
                            }
                        }
                    }
                }
            }
        }

        // Locked Screen Floating Unlock Pill (Desktop .cs-unlock-pill parity)
        AnimatedVisibility(
            visible = isLocked,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .systemBarsPadding()
                .padding(top = 14.dp, end = 16.dp),
        ) {
                Surface(
                shape = RoundedCornerShape(999.dp),
                color = Color(0xE010101A),
                border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.55f)),
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .vesselFocusBorder(RoundedCornerShape(999.dp))
                    .clickable {
                        isLocked = false
                        bumpControls()
                    },
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                ) {
                    Icon(Icons.Default.Lock, contentDescription = null, tint = Color.White, modifier = Modifier.size(15.dp))
                    Text(
                        text = VesselI18n.tr("player.unlock_hint", "Ekran Kilitli — Açmak için dokun"),
                        color = Color.White,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }

        // Full Desktop-Parity HUD Overlay (hidden while initial stream-loading overlay is active)
        AnimatedVisibility(
            visible = controlsVisible && !isLocked && !showStreamLoadingOverlay,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize(),
        ) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .focusProperties { canFocus = activeDrawer == null }
                    .systemBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
            ) {
                val wideLayout = maxWidth >= 680.dp

                // TOP BAR (Desktop .cs-top-bar)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        HudCircleIconButton(
                            onClick = onBack,
                            size = 34.dp,
                            modifier = Modifier
                                .safeFocusRequester(backBtnFocus)
                                .focusProperties {
                                    down = (if (!wideLayout || isTv) sourcesPillFocus else playPauseFocusRequester).orDefault()
                                },
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = VesselI18n.tr("common.back"), tint = Color.White, modifier = Modifier.size(17.dp))
                        }

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .let { m ->
                                    if (!isLive) {
                                        m.clip(RoundedCornerShape(8.dp))
                                            .vesselFocusBorder(RoundedCornerShape(8.dp))
                                            .clickable { onGoToDetails() }
                                            .padding(horizontal = 4.dp, vertical = 2.dp)
                                    } else m
                                },
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(7.dp),
                            ) {
                                if (isLive) {
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = Color(0x38EF4444),
                                        border = BorderStroke(1.dp, Color(0x8CF87171)),
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(7.dp)
                                                    .clip(CircleShape)
                                                    .background(Color(0xFFEF4444)),
                                            )
                                            Text(
                                                text = "LIVE",
                                                color = Color(0xFFFECACA),
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                            )
                                        }
                                    }
                                    if (isLive) {
                                        Spacer(Modifier.width(4.dp))
                                        Surface(
                                            shape = RoundedCornerShape(999.dp),
                                            color = Color.White.copy(alpha = 0.16f),
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(999.dp))
                                                .vesselFocusBorder(RoundedCornerShape(999.dp))
                                                .clickable {
                                                    val edge = controller.state.value.durationMs
                                                    if (edge > 0L) controller.seekTo(edge)
                                                    controller.play()
                                                    repo.notify("Canlıya alındı")
                                                    bumpControls()
                                                },
                                        ) {
                                            Text(
                                                text = "Canlıya Al",
                                                color = Color.White,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                                            )
                                        }
                                        Surface(
                                            shape = RoundedCornerShape(999.dp),
                                            color = Color.White.copy(alpha = 0.16f),
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(999.dp))
                                                .vesselFocusBorder(RoundedCornerShape(999.dp))
                                                .clickable {
                                                    activeCandidate?.let { cand ->
                                                        scope.launch {
                                                            onLoadCandidate(cand, 0L, false, false)
                                                        }
                                                        repo.notify("Yayın yenileniyor…")
                                                        bumpControls()
                                                    }
                                                },
                                        ) {
                                            Text(
                                                text = "Yenile",
                                                color = Color.White,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                                            )
                                        }
                                    }
                                }
                                Text(
                                    text = if (isLive) (currentEpisode.title ?: activeDetail.title) else activeDetail.title,
                                    color = Color.White,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                val epMeta = buildString {
                                    if (isLive) {
                                        currentEpisode.overview?.takeIf { it.isNotBlank() }?.let { append(it) }
                                            ?: activeDetail.genres.takeIf { it.isNotEmpty() }?.let { append(it.joinToString(" · ")) }
                                    } else if (activeDetail.type != "movie") {
                                        append("S${currentEpisode.season} · E${currentEpisode.episode}")
                                        currentEpisode.title?.takeIf { it.isNotBlank() }?.let { append(" — $it") }
                                    } else {
                                        currentEpisode.title?.takeIf { it.isNotBlank() && it != activeDetail.title }?.let { append(it) }
                                    }
                                }
                                if (epMeta.isNotBlank()) {
                                    Text(
                                        text = epMeta,
                                        color = Color.White.copy(alpha = 0.78f),
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false),
                                    )
                                }
                                activeCandidate?.let { cand ->
                                    val q = cand.quality ?: cand.kind.uppercase(Locale.US)
                                    val srcLabel = cand.pluginName ?: cand.pluginId
                                    val chipText = listOfNotNull(
                                        srcLabel?.takeIf { it.isNotBlank() && it != pluginId },
                                        cand.label,
                                        q.takeIf { it.isNotBlank() },
                                    ).joinToString(" · ")
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = palette.accent.copy(alpha = 0.20f),
                                        border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.42f)),
                                    ) {
                                        Text(
                                            text = chipText,
                                            color = palette.accent.copy(alpha = 0.95f),
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                        )
                                    }
                                }
                            }
                        }

                        TopActionPillsRow(
                            isLive = isLive,
                            isTv = isTv,
                            episodesCount = episodes.size,
                            activeDrawer = activeDrawer,
                            sourcesPillFocus = sourcesPillFocus,
                            backBtnFocus = backBtnFocus,
                            centerFocus = playPauseFocusRequester,
                            onLock = {
                                isLocked = true
                                activeDrawer = null
                            },
                            onToggleDrawer = { d ->
                                activeDrawer = if (activeDrawer == d) null else d
                                bumpControls()
                            },
                        )
                    }
                }

                // CENTER TRANSPORT CONTROLS (Always mounted while HUD is visible so D-pad center focus never drops)
                if (playbackError == null) {
                    val downTargetFromCenter = if (!isLive) scrubberFocus else bottomPlayPauseFocus
                    Row(
                        modifier = Modifier.align(Alignment.Center),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(if (wideLayout) 20.dp else 14.dp),
                    ) {
                        if (!isLive || episodes.size > 1) {
                            HudCircleIconButton(
                                enabled = prevEpisode != null,
                                onClick = { prevEpisode?.let(playEpisode) },
                                size = 40.dp,
                                modifier = Modifier.focusProperties {
                                    up = sourcesPillFocus.orDefault()
                                    down = downTargetFromCenter.orDefault()
                                },
                            ) {
                                Icon(
                                    Icons.Default.SkipPrevious,
                                    contentDescription = "Previous",
                                    tint = if (prevEpisode != null) Color.White else Color.White.copy(alpha = 0.35f),
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                        if (!isLive) {
                            HudCircleIconButton(
                                onClick = {
                                    val target = (controller.state.value.positionMs - 10_000L).coerceAtLeast(0L)
                                    controller.seekTo(target)
                                    currentPosMs = target
                                    bumpControls()
                                },
                                size = 40.dp,
                                modifier = Modifier.focusProperties {
                                    up = sourcesPillFocus.orDefault()
                                    down = downTargetFromCenter.orDefault()
                                },
                            ) {
                                Icon(Icons.Default.Replay10, contentDescription = "-10s", tint = Color.White, modifier = Modifier.size(20.dp))
                            }
                        }
                        Surface(
                            shape = CircleShape,
                            color = palette.accent,
                            shadowElevation = 8.dp,
                            modifier = Modifier
                                .size(54.dp)
                                .clip(CircleShape)
                                .safeFocusRequester(playPauseFocusRequester)
                                .focusProperties {
                                    up = sourcesPillFocus.orDefault()
                                    down = downTargetFromCenter.orDefault()
                                }
                                .vesselFocusBorder(CircleShape, width = 3.dp)
                                .clickable { togglePlayPause() },
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                if (isBuffering || switchingEpisode) {
                                    CircularProgressIndicator(
                                        color = Color(0xFF0B0B12),
                                        strokeWidth = 2.5.dp,
                                        modifier = Modifier.size(24.dp),
                                    )
                                } else {
                                    Icon(
                                        imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                        contentDescription = if (isPlaying) "Pause" else "Play",
                                        tint = Color(0xFF0B0B12),
                                        modifier = Modifier.size(26.dp),
                                    )
                                }
                            }
                        }
                        if (!isLive) {
                            HudCircleIconButton(
                                onClick = {
                                    val cap = totalDurMs.takeIf { it > 0L } ?: Long.MAX_VALUE
                                    val target = (controller.state.value.positionMs + 10_000L).coerceAtMost(cap)
                                    controller.seekTo(target)
                                    currentPosMs = target
                                    bumpControls()
                                },
                                size = 40.dp,
                                modifier = Modifier.focusProperties {
                                    up = sourcesPillFocus.orDefault()
                                    down = downTargetFromCenter.orDefault()
                                },
                            ) {
                                Icon(Icons.Default.Forward10, contentDescription = "+10s", tint = Color.White, modifier = Modifier.size(20.dp))
                            }
                        }
                        if (!isLive || episodes.size > 1) {
                            HudCircleIconButton(
                                enabled = nextEpisode != null,
                                onClick = { nextEpisode?.let(playEpisode) },
                                size = 40.dp,
                                modifier = Modifier.focusProperties {
                                    up = sourcesPillFocus.orDefault()
                                    down = downTargetFromCenter.orDefault()
                                },
                            ) {
                                Icon(
                                    Icons.Default.SkipNext,
                                    contentDescription = "Next",
                                    tint = if (nextEpisode != null) Color.White else Color.White.copy(alpha = 0.35f),
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }
                }

                // BOTTOM BAR (Desktop .cs-bottom-bar)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (!isLive) {
                        val effectiveDur = totalDurMs.coerceAtLeast(1L)
                        val displayPos = if (isScrubbing) scrubPreviewMs else currentPosMs.coerceIn(0L, effectiveDur)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(
                                text = formatClockMs(displayPos),
                                color = Color.White.copy(alpha = 0.9f),
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.widthIn(min = 42.dp),
                            )
                            DesktopScrubberBar(
                                currentMs = displayPos,
                                bufferedMs = bufferedPosMs,
                                durationMs = totalDurMs,
                                skipSegments = validSkipSegments,
                                accentColor = palette.accent,
                                isScrubbing = isScrubbing,
                                onScrubChange = { pos ->
                                    isScrubbing = true
                                    scrubPreviewMs = pos
                                    bumpControls()
                                },
                                onScrubCommit = { pos ->
                                    controller.seekTo(pos)
                                    currentPosMs = pos
                                    isScrubbing = false
                                    bumpControls()
                                },
                                onTogglePlayPause = togglePlayPause,
                                scrubberModifier = Modifier
                                    .safeFocusRequester(scrubberFocus)
                                    .focusProperties {
                                        up = playPauseFocusRequester.orDefault()
                                        down = bottomPlayPauseFocus.orDefault()
                                    },
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = formatClockMs(totalDurMs),
                                color = Color.White.copy(alpha = 0.9f),
                                style = MaterialTheme.typography.labelSmall,
                                textAlign = TextAlign.End,
                                modifier = Modifier.widthIn(min = 42.dp),
                            )
                        }
                    } else {
                        // Desktop .cs-live-bar parity
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = Color(0x38EF4444),
                                border = BorderStroke(1.dp, Color(0x8CF87171)),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(7.dp)
                                            .clip(CircleShape)
                                            .background(Color(0xFFEF4444)),
                                    )
                                    Text(
                                        text = VesselI18n.tr("player.live_broadcast", "CANLI YAYIN"),
                                        color = Color(0xFFFECACA),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(4.dp)
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(
                                        Brush.horizontalGradient(
                                            listOf(Color(0xD9EF4444), palette.accent.copy(alpha = 0.65f)),
                                        ),
                                    ),
                            )
                            val liveMeta = activeCandidate?.quality ?: activeCandidate?.kind?.uppercase(Locale.US)
                            if (!liveMeta.isNullOrBlank()) {
                                Text(
                                    text = liveMeta,
                                    color = Color.White.copy(alpha = 0.82f),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                    }

                    // Bottom Actions Row (Desktop .cs-bottom-actions)
                    val bottomUpTarget = if (!isLive) scrubberFocus else playPauseFocusRequester
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            HudCircleIconButton(
                                onClick = togglePlayPause,
                                size = 36.dp,
                                modifier = Modifier
                                    .safeFocusRequester(bottomPlayPauseFocus)
                                    .focusProperties { up = bottomUpTarget.orDefault() },
                            ) {
                                Icon(
                                    if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                    contentDescription = "Play/Pause",
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                            if (!isLive) {
                                HudCircleIconButton(
                                    onClick = {
                                        activeDrawer = if (activeDrawer == PlayerDrawer.AUDIO) null else PlayerDrawer.AUDIO
                                        bumpControls()
                                    },
                                    size = 36.dp,
                                    active = activeDrawer == PlayerDrawer.AUDIO,
                                    modifier = Modifier.focusProperties { up = bottomUpTarget.orDefault() },
                                ) {
                                    Icon(
                                        Icons.Default.Audiotrack,
                                        contentDescription = VesselI18n.tr("player.audio", "Ses"),
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                                HudCircleIconButton(
                                    onClick = {
                                        activeDrawer = if (activeDrawer == PlayerDrawer.SUBTITLES) null else PlayerDrawer.SUBTITLES
                                        bumpControls()
                                    },
                                    size = 36.dp,
                                    active = activeDrawer == PlayerDrawer.SUBTITLES || activeExternalSubIndex >= 0 || !embeddedSubsDisabled || isAutoSearchingSubtitles || extSubSearching,
                                    modifier = Modifier.focusProperties { up = bottomUpTarget.orDefault() },
                                ) {
                                    if (isAutoSearchingSubtitles || extSubSearching) {
                                        CircularProgressIndicator(
                                            color = palette.accent,
                                            strokeWidth = 2.dp,
                                            modifier = Modifier.size(17.dp),
                                        )
                                    } else {
                                        Icon(
                                            Icons.Default.ClosedCaption,
                                            contentDescription = VesselI18n.tr("settings.tab_subtitles", "Altyazı"),
                                            tint = Color.White,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            if (!isLive && nextEpisode != null) {
                                PlayerHudPill(
                                    icon = { Icon(Icons.Default.SkipNext, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp)) },
                                    label = VesselI18n.trf("player.next_ep_short", "ep" to nextEpisode.episode),
                                    active = true,
                                    modifier = Modifier.focusProperties { up = bottomUpTarget.orDefault() },
                                    onClick = { playEpisode(nextEpisode) },
                                )
                            }
                            // Sources button: spinning loading indicator while discovering more streams in background!
                            HudCircleIconButton(
                                onClick = {
                                    activeDrawer = if (activeDrawer == PlayerDrawer.SOURCES) null else PlayerDrawer.SOURCES
                                    bumpControls()
                                },
                                size = 36.dp,
                                active = activeDrawer == PlayerDrawer.SOURCES || isDiscoveringStreams,
                                modifier = Modifier.focusProperties { up = bottomUpTarget.orDefault() },
                            ) {
                                if (isDiscoveringStreams) {
                                    CircularProgressIndicator(
                                        color = palette.accent,
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(17.dp),
                                    )
                                } else {
                                    Icon(
                                        Icons.Default.Layers,
                                        contentDescription = VesselI18n.tr("details.sources", "Sources"),
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                            if (!isTv) {
                                HudCircleIconButton(
                                    onClick = toggleOrientation,
                                    size = 36.dp,
                                    modifier = Modifier.focusProperties { up = bottomUpTarget.orDefault() },
                                ) {
                                    Icon(
                                        Icons.Default.ScreenRotation,
                                        contentDescription = if (isLandscape) VesselI18n.tr("common.portrait") else VesselI18n.tr("common.landscape"),
                                        tint = Color.White,
                                        modifier = Modifier.size(17.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Floating Verified Skip Segment Button (Desktop .cs-skip-floating parity)
        AnimatedVisibility(
            visible = !isLocked && activeSkip != null && activeDrawer == null,
            enter = fadeIn(tween(220)) + scaleIn(initialScale = 0.94f, animationSpec = tween(220)),
            exit = fadeOut(tween(180)) + scaleOut(targetScale = 0.96f, animationSpec = tween(180)),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .systemBarsPadding()
                .padding(end = 16.dp, bottom = if (controlsVisible) 104.dp else 20.dp),
        ) {
            activeSkip?.let { seg ->
                val durMs = totalDurMs.takeIf { it > 10_000L } ?: 0L
                val nearEnd = seg.endMs == null || (durMs > 0L && seg.endMs >= durMs - 4000L)
                val skipType = seg.type.lowercase(Locale.US)
                val jumpToNext = (skipType == "credits" || skipType == "preview") && nearEnd && nextEpisode != null
                val skipLabel = when {
                    jumpToNext -> VesselI18n.tr("player.next_episode")
                    skipType == "recap" -> VesselI18n.tr("player.skip_recap")
                    skipType == "credits" -> VesselI18n.tr("player.skip_credits")
                    skipType == "preview" -> VesselI18n.tr("player.skip_preview")
                    else -> VesselI18n.tr("player.skip_intro")
                }
                val segKey = "${seg.type}:${seg.startMs}:${seg.endMs ?: "end"}"

                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = Color(0xE60E0F18),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.28f)),
                    shadowElevation = 10.dp,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(topStart = 999.dp, bottomStart = 999.dp))
                                .safeFocusRequester(skipIntroFocusRequester)
                                .onFocusChanged { skipIntroHasFocus = it.isFocused || it.hasFocus }
                                .focusProperties {
                                    right = skipCloseFocusRequester.orDefault()
                                    if (controlsVisible) {
                                        down = (if (!isLive && nextEpisode != null) bottomPlayPauseFocus else if (!isLive) scrubberFocus else playPauseFocusRequester).orDefault()
                                    }
                                }
                                .vesselFocusBorder(RoundedCornerShape(topStart = 999.dp, bottomStart = 999.dp), width = 2.dp)
                                .clickable {
                                    dismissedSkipKeys = dismissedSkipKeys + segKey
                                    if (jumpToNext) {
                                        nextEpisode?.let { playEpisode(it) }
                                    } else {
                                        val targetMs = if (seg.endMs != null) {
                                            if (durMs > 2000L) minOf(durMs - 500L, seg.endMs) else seg.endMs
                                        } else {
                                            (durMs - 500L).coerceAtLeast(0L)
                                        }
                                        if (targetMs > 0L) {
                                            controller.seekTo(targetMs)
                                            currentPosMs = targetMs
                                            showHud(skipLabel)
                                        }
                                    }
                                }
                                .padding(start = 13.dp, end = 10.dp, top = 7.dp, bottom = 7.dp),
                        ) {
                            Icon(Icons.Default.FastForward, contentDescription = null, tint = Color.White, modifier = Modifier.size(15.dp))
                            Text(
                                text = skipLabel,
                                color = Color.White,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        Box(
                            modifier = Modifier
                                .width(1.dp)
                                .height(18.dp)
                                .background(Color.White.copy(alpha = 0.16f)),
                        )
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(topEnd = 999.dp, bottomEnd = 999.dp))
                                .safeFocusRequester(skipCloseFocusRequester)
                                .onFocusChanged { skipCloseHasFocus = it.isFocused || it.hasFocus }
                                .focusProperties {
                                    left = skipIntroFocusRequester.orDefault()
                                    if (controlsVisible) {
                                        down = (if (!isLive && nextEpisode != null) bottomPlayPauseFocus else if (!isLive) scrubberFocus else playPauseFocusRequester).orDefault()
                                    }
                                }
                                .vesselFocusBorder(RoundedCornerShape(topEnd = 999.dp, bottomEnd = 999.dp), width = 2.dp)
                                .clickable { dismissedSkipKeys = dismissedSkipKeys + segKey }
                                .padding(start = 8.dp, end = 11.dp, top = 7.dp, bottom = 7.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Default.Close, contentDescription = VesselI18n.tr("common.close"), tint = Color.White.copy(alpha = 0.78f), modifier = Modifier.size(13.dp))
                        }
                    }
                }
            }
        }

        // Up Next Episode Overlay
        AnimatedVisibility(
            visible = !isLocked && showUpNext && nextEpisode != null && activeDrawer == null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .systemBarsPadding()
                .padding(end = 20.dp, bottom = if (controlsVisible) 128.dp else 28.dp),
        ) {
            nextEpisode?.let { nextEp ->
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color(0xEA0E0F18),
                    border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.45f)),
                    shadowElevation = 12.dp,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(12.dp),
                    ) {
                        Column(modifier = Modifier.widthIn(max = 175.dp)) {
                            Text(
                                text = if (upNextCountdownSecs > 0) {
                                    "${VesselI18n.tr("home.up_next", "Up Next")} · ${upNextCountdownSecs}s"
                                } else {
                                    VesselI18n.tr("home.up_next", "Up Next")
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.accent,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "S${nextEp.season}·E${nextEp.episode} ${nextEp.title ?: ""}".trim(),
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                color = Color.White,
                            )
                        }
                        Button(
                            onClick = { playEpisode(nextEp) },
                            colors = ButtonDefaults.buttonColors(containerColor = palette.accent),
                            modifier = Modifier.vesselFocusBorder(RoundedCornerShape(999.dp)),
                        ) {
                            Icon(Icons.Default.SkipNext, contentDescription = null, tint = Color(0xFF0B0B12), modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(VesselI18n.tr("common.play", "Oynat"), color = Color(0xFF0B0B12), fontWeight = FontWeight.Bold)
                        }
                        TextButton(
                            onClick = { dismissUpNext = true },
                            modifier = Modifier.vesselFocusBorder(RoundedCornerShape(999.dp)),
                        ) {
                            Text("×", color = Color.White.copy(alpha = 0.8f))
                        }
                    }
                }
            }
        }

    }
}

@kotlin.OptIn(ExperimentalLayoutApi::class)
@OptIn(UnstableApi::class)
@Composable
private fun PlayerScreenState.PlayerDrawerOverlay(
    repo: VesselRepository,
    pluginId: String,
    scope: kotlinx.coroutines.CoroutineScope,
    palette: dev.falsis.vessel.ui.theme.VesselPalette,
    prefs: dev.falsis.vessel.data.UiPreferences,
    plugins: List<dev.falsis.vessel.data.PluginListEntry>,
    isLive: Boolean,
    isTv: Boolean,
    episodes: List<Episode>,
    currentEpIdx: Int,
    activeCandidate: StreamCandidate?,
    availableExternalSubs: List<SubtitleTrack>,
    audioTracks: List<PlayerTrackItem>,
    embeddedSubTracks: List<PlayerTrackItem>,
    controller: VesselPlayerController,
    playerProfiles: List<dev.falsis.vessel.data.PlayerProfile>,
    activeSessionProfile: dev.falsis.vessel.data.PlayerProfile?,
    defaultPreferredSubLangs: List<String>,
    playEpisode: (Episode) -> Unit,
    runExternalSubSearch: () -> Unit,
    bumpControls: () -> Unit,
    showHud: (String) -> Unit,
) {
    val isMiniLiveChannelList = isLive && activeDrawer == PlayerDrawer.EPISODES
    AnimatedVisibility(
            visible = activeDrawer != null && !isLocked,
            enter = slideInHorizontally(
                tween(240),
                initialOffsetX = { if (isMiniLiveChannelList) -it else it },
            ) + fadeIn(tween(200)),
            exit = slideOutHorizontally(
                tween(200),
                targetOffsetX = { if (isMiniLiveChannelList) -it else it },
            ) + fadeOut(tween(180)),
            modifier = Modifier.fillMaxSize(),
        ) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        detectTapGestures { activeDrawer = null }
                    },
            ) {
                val drawerWidth = when {
                    isMiniLiveChannelList && maxWidth > 600.dp -> minOf(256.dp, maxWidth * 0.34f)
                    isMiniLiveChannelList -> minOf(244.dp, maxWidth * 0.72f)
                    maxWidth > 600.dp -> minOf(300.dp, maxWidth * 0.44f)
                    else -> minOf(296.dp, maxWidth * 0.84f)
                }
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (isMiniLiveChannelList) Color(0xC90B0C14) else DrawerSurfaceColor,
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
                    shadowElevation = 20.dp,
                    modifier = Modifier
                        .align(if (isMiniLiveChannelList) Alignment.CenterStart else Alignment.CenterEnd)
                        .systemBarsPadding()
                        .padding(8.dp)
                        .width(drawerWidth)
                        .fillMaxHeight(if (isMiniLiveChannelList) 0.84f else 1f)
                        .focusGroup()
                        .pointerInput(Unit) {
                            detectTapGestures { }
                        },
                ) {
                    Column(modifier = Modifier.fillMaxSize()) {
                        // Compact Drawer Header
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 13.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            val drawerTitle = when (activeDrawer) {
                                PlayerDrawer.EPISODES ->
                                    if (isLive) "${VesselI18n.tr("iptv.channels")} (${episodes.size})"
                                    else "${VesselI18n.tr("details.episodes")} (${episodes.size})"
                                PlayerDrawer.SOURCES ->
                                    "${VesselI18n.tr("details.sources")} (${activeStreamResult.streams.size})"
                                PlayerDrawer.AUDIO ->
                                    "${VesselI18n.tr("player.audio_tracks")}${if (audioTracks.isNotEmpty()) " (${audioTracks.size})" else ""}"
                                PlayerDrawer.SUBTITLES ->
                                    if (subtitleTranscriptOpen) VesselI18n.tr("player.sync_transcript", "Transkriptten Eşitle")
                                    else VesselI18n.tr("player.subtitles_sync")
                                PlayerDrawer.SETTINGS ->
                                    VesselI18n.tr("nav.settings")
                                null -> ""
                            }
                            Text(
                                text = drawerTitle,
                                color = Color.White,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                            )
                            HudCircleIconButton(
                                onClick = {
                                    if (activeDrawer == PlayerDrawer.SUBTITLES && subtitleTranscriptOpen) {
                                        subtitleTranscriptOpen = false
                                        subtitleTranscriptQuery = ""
                                    } else {
                                        activeDrawer = null
                                    }
                                },
                                size = 28.dp,
                                modifier = Modifier.safeFocusRequester(drawerCloseFocusRequester),
                            ) {
                                Icon(Icons.Default.Close, contentDescription = VesselI18n.tr("common.close"), tint = Color.White, modifier = Modifier.size(14.dp))
                            }
                        }
                        HorizontalDivider(color = Color.White.copy(alpha = 0.10f))

                        // Drawer Content
                        when (activeDrawer) {
                            PlayerDrawer.EPISODES -> {
                                val initialFocusIdx = if (currentEpIdx >= 0) currentEpIdx else 0
                                val epListState = rememberLazyListState(
                                    initialFirstVisibleItemIndex = initialFocusIdx,
                                )
                                LaunchedEffect(activeDrawer, currentEpIdx) {
                                    if (activeDrawer == PlayerDrawer.EPISODES) {
                                        epListState.scrollToItem(initialFocusIdx)
                                        kotlinx.coroutines.delay(50)
                                        runCatching { drawerFirstFocusRequester.requestFocus() }
                                    }
                                }
                                LazyColumn(
                                    state = epListState,
                                    modifier = Modifier.fillMaxSize().padding(if (isLive) 8.dp else 12.dp),
                                    verticalArrangement = Arrangement.spacedBy(if (isLive) 5.dp else 8.dp),
                                ) {
                                    itemsIndexed(episodes, key = { idx, ep -> "${idx}:${ep.streamId}" }) { idx, ep ->
                                        val isCur = ep.streamId == currentEpisode.streamId
                                        val itemMod = Modifier
                                            .then(if (idx == initialFocusIdx) Modifier.focusRequester(drawerFirstFocusRequester) else Modifier)
                                            .then(if (idx == 0) Modifier.focusProperties { up = drawerCloseFocusRequester.orDefault() } else Modifier)
                                        DrawerItemCard(
                                            active = isCur,
                                            accentColor = palette.accent,
                                            modifier = itemMod,
                                            onClick = {
                                                activeDrawer = null
                                                if (!isCur) playEpisode(ep)
                                            },
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            ) {
                                                val thumb = ep.thumbnail ?: if (!isLive) (activeDetail.backdrop ?: activeDetail.poster) else null
                                                if (!thumb.isNullOrBlank()) {
                                                    AsyncImage(
                                                        model = thumb,
                                                        contentDescription = null,
                                                        contentScale = if (isLive) ContentScale.Fit else ContentScale.Crop,
                                                        modifier = Modifier
                                                            .width(if (isLive) 30.dp else 84.dp)
                                                            .height(if (isLive) 30.dp else 48.dp)
                                                            .clip(RoundedCornerShape(7.dp))
                                                            .background(Color(0xBF0A0B12)),
                                                    )
                                                }
                                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                                    Text(
                                                        text = if (isLive) "CH ${ep.episode}" else "S${ep.season} · E${ep.episode}",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = FontWeight.Bold,
                                                        color = palette.accent,
                                                    )
                                                    Text(
                                                        text = ep.title?.takeIf { it.isNotBlank() } ?: if (isLive) "Channel ${ep.episode}" else "Episode ${ep.episode}",
                                                        color = Color.White,
                                                        style = if (isLive) MaterialTheme.typography.bodySmall else MaterialTheme.typography.bodyMedium,
                                                        fontWeight = FontWeight.SemiBold,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                    )
                                                    if (!isLive) {
                                                        ep.overview?.takeIf { it.isNotBlank() }?.let { ov ->
                                                            Text(
                                                                text = ov,
                                                                style = MaterialTheme.typography.labelSmall,
                                                                color = Color.White.copy(alpha = 0.65f),
                                                                maxLines = 2,
                                                                overflow = TextOverflow.Ellipsis,
                                                            )
                                                        }
                                                    }
                                                }
                                                if (isCur) {
                                                    Icon(Icons.Default.Check, contentDescription = null, tint = palette.accent, modifier = Modifier.size(16.dp))
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            PlayerDrawer.SOURCES -> {
                                val sourceBadges = remember(activeStreamResult.streams, plugins, pluginId) {
                                    buildStreamRepoBadges(activeStreamResult.streams, plugins, fallbackPluginId = pluginId)
                                }
                                val effectiveSourceFilter = remember(sourceBadges, selectedSourceFilter) {
                                    if (selectedSourceFilter == STREAM_FILTER_ALL || sourceBadges.any { it.key == selectedSourceFilter }) {
                                        selectedSourceFilter
                                    } else {
                                        STREAM_FILTER_ALL
                                    }
                                }
                                val filteredDrawerStreams = remember(activeStreamResult.streams, effectiveSourceFilter, plugins, pluginId) {
                                    filterStreamsByRepoBadge(activeStreamResult.streams, effectiveSourceFilter, plugins, fallbackPluginId = pluginId)
                                }
                                val srcListState = rememberLazyListState(
                                    initialFirstVisibleItemIndex = selectedIndex.coerceIn(0, (activeStreamResult.streams.size - 1).coerceAtLeast(0)),
                                )
                                val initialFocusIdx = selectedIndex.coerceIn(0, (activeStreamResult.streams.size - 1).coerceAtLeast(0))
                                LazyColumn(
                                    state = srcListState,
                                    modifier = Modifier.fillMaxSize().padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    if (sourceBadges.isNotEmpty()) {
                                        item(key = "sources-repo-filter-bar") {
                                            StreamRepoFilterBar(
                                                badges = sourceBadges,
                                                selectedKey = effectiveSourceFilter,
                                                onSelect = { selectedSourceFilter = it },
                                                darkHudStyle = true,
                                                modifier = Modifier.padding(bottom = 4.dp),
                                            )
                                        }
                                    }
                                    if (isDiscoveringStreams) {
                                        item(key = "sources-discovering") {
                                            Surface(
                                                shape = RoundedCornerShape(10.dp),
                                                color = palette.accent.copy(alpha = 0.16f),
                                                border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.4f)),
                                                modifier = Modifier.fillMaxWidth(),
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                                ) {
                                                    CircularProgressIndicator(
                                                        color = palette.accent,
                                                        strokeWidth = 2.dp,
                                                        modifier = Modifier.size(16.dp),
                                                    )
                                                    Text(
                                                        text = VesselI18n.trf(
                                                            "player.discovering_more_sources",
                                                            "found" to activeStreamResult.streams.size,
                                                            fallback = "Loading more sources… (${activeStreamResult.streams.size} found)",
                                                        ),
                                                        color = Color.White,
                                                        style = MaterialTheme.typography.labelMedium,
                                                        fontWeight = FontWeight.SemiBold,
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    itemsIndexed(
                                        items = filteredDrawerStreams,
                                        key = { _, entry -> "${entry.originalIndex}:${entry.stream.url}:${entry.stream.label}" },
                                    ) { listPos, entry ->
                                        val idx = entry.originalIndex
                                        val cand = entry.stream
                                        val isCur = idx == selectedIndex
                                        val itemMod = Modifier
                                            .then(if (idx == initialFocusIdx) Modifier.focusRequester(drawerFirstFocusRequester) else Modifier)
                                            .then(if (listPos == 0) Modifier.focusProperties { up = drawerCloseFocusRequester.orDefault() } else Modifier)
                                        DrawerItemCard(
                                            active = isCur,
                                            accentColor = palette.accent,
                                            modifier = itemMod,
                                            onClick = {
                                                val isTorrent = cand.kind.equals("torrent", ignoreCase = true) ||
                                                    cand.torrent != null ||
                                                    cand.url.startsWith("magnet:", ignoreCase = true)
                                                val pos = if (isLive) 0L else controller.state.value.positionMs.coerceAtLeast(0L)
                                                if (!isTorrent) {
                                                    currentStartPosMs = pos
                                                    selectedIndex = idx
                                                    if (isLive) {
                                                        repo.savePreferredLiveStream(pluginId, activeDetail.nativeId, currentEpisode.streamId, cand, idx)
                                                    }
                                                    activeDrawer = null
                                                    bumpControls()
                                                } else {
                                                    scope.launch {
                                                        runCatching {
                                                            repo.resolveTorrentCandidate(
                                                                ResolveDebridRequest(
                                                                    url = cand.url,
                                                                    torrent = cand.torrent,
                                                                    preferredTarget = cand.debridCache?.takeIf { it.state == "cached" }?.target,
                                                                    allowUncachedQueue = false,
                                                                    season = if (activeDetail.type == "movie") null else currentEpisode.season,
                                                                    episode = if (activeDetail.type == "movie") null else currentEpisode.episode,
                                                                ),
                                                            )
                                                        }.onSuccess { res ->
                                                            if (res.status == "ready" && res.url != null) {
                                                                val updated = activeStreamResult.streams.mapIndexed { i, s ->
                                                                    if (i == idx) {
                                                                        s.copy(
                                                                            url = res.url,
                                                                            kind = "auto",
                                                                            headers = res.headers,
                                                                            flags = if (res.headers.isNotEmpty()) (s.flags + "requires_proxy").distinct() else s.flags,
                                                                        )
                                                                    } else s
                                                                }
                                                                activeStreamResult = activeStreamResult.copy(streams = updated)
                                                                currentStartPosMs = pos
                                                                selectedIndex = idx
                                                                activeDrawer = null
                                                                bumpControls()
                                                            } else {
                                                                repo.notify(res.message ?: "${res.providerLabel ?: "Debrid"}: ${res.status}")
                                                            }
                                                        }.onFailure {
                                                            repo.notifyError(it, "Failed to switch torrent source")
                                                        }
                                                    }
                                                }
                                            },
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            ) {
                                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                                    Text(cand.label, color = Color.White, fontWeight = FontWeight.SemiBold)
                                                    FlowRow(
                                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                                    ) {
                                                        (cand.pluginName ?: cand.pluginId)?.takeIf { it.isNotBlank() }?.let { src ->
                                                            DrawerTagBadge(src, accent = true, accentColor = palette.accent)
                                                        }
                                                        DrawerTagBadge(cand.kind.uppercase(Locale.US), accent = false, accentColor = palette.accent)
                                                        cand.quality?.takeIf { it.isNotBlank() }?.let {
                                                            DrawerTagBadge(it, accent = true, accentColor = palette.accent)
                                                        }
                                                        cand.debridCache?.let { c ->
                                                            val tag = when (c.state) {
                                                                "cached" -> "⚡ ${c.label}"
                                                                "uncached" -> "☁️ ${c.label}"
                                                                else -> c.label
                                                            }
                                                            DrawerTagBadge(tag, accent = c.state == "cached", accentColor = palette.accent)
                                                        }
                                                        cand.torrent?.sizeBytes?.takeIf { it > 0L }?.let { sz ->
                                                            DrawerTagBadge(formatSizeBytes(sz), accent = false, accentColor = palette.accent)
                                                        }
                                                        cand.torrent?.seeders?.let { s ->
                                                            DrawerTagBadge("👤 $s", accent = false, accentColor = palette.accent)
                                                        }
                                                        cand.language?.takeIf { it.isNotBlank() }?.let {
                                                            DrawerTagBadge(it.uppercase(Locale.US), accent = false, accentColor = palette.accent)
                                                        }
                                                    }
                                                }
                                                if (isCur) {
                                                    Icon(Icons.Default.Check, contentDescription = null, tint = palette.accent, modifier = Modifier.size(17.dp))
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            PlayerDrawer.AUDIO -> {
                                if (!isLive) Column(
                                    modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    val firstAudioFocusIdx = audioTracks.indexOfFirst { it.selected }.let { if (it >= 0) it else 0 }
                                    audioTracks.forEachIndexed { idx, trk ->
                                        val itemMod = Modifier
                                            .then(if (idx == firstAudioFocusIdx) Modifier.focusRequester(drawerFirstFocusRequester) else Modifier)
                                            .then(if (idx == 0) Modifier.focusProperties { up = drawerCloseFocusRequester.orDefault() } else Modifier)
                                        DrawerItemCard(
                                            active = trk.selected,
                                            accentColor = palette.accent,
                                            modifier = itemMod,
                                            onClick = {
                                                controller.selectAudioTrack(trk.id)
                                                activeDrawer = null
                                                showHud("${VesselI18n.tr("player.audio", "Ses")}: ${trk.label}")
                                            },
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                                    Text(trk.label, color = Color.White, fontWeight = FontWeight.SemiBold)
                                                    if (trk.meta.isNotBlank()) {
                                                        DrawerTagBadge(trk.meta, accent = false, accentColor = palette.accent)
                                                    }
                                                }
                                                if (trk.selected) {
                                                    Icon(Icons.Default.Check, contentDescription = null, tint = palette.accent, modifier = Modifier.size(17.dp))
                                                }
                                            }
                                        }
                                    }
                                    if (audioTracks.isEmpty()) {
                                        Text(
                                            text = VesselI18n.tr("player.audio_default_only"),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = Color.White.copy(alpha = 0.65f),
                                            modifier = Modifier.padding(6.dp),
                                        )
                                    } else if (audioTracks.size == 1) {
                                        Text(
                                            text = VesselI18n.tr("player.audio_single_note"),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = Color.White.copy(alpha = 0.65f),
                                            modifier = Modifier.padding(6.dp),
                                        )
                                    }
                                }
                            }

                            PlayerDrawer.SUBTITLES -> {
                                PlayerSubtitlesDrawerContent(
                                    repo = repo,
                                    pluginId = pluginId,
                                    scope = scope,
                                    palette = palette,
                                    prefs = prefs,
                                    activeCandidate = activeCandidate,
                                    availableExternalSubs = availableExternalSubs,
                                    embeddedSubTracks = embeddedSubTracks,
                                    controller = controller,
                                    defaultPreferredSubLangs = defaultPreferredSubLangs,
                                    runExternalSubSearch = runExternalSubSearch,
                                    showHud = showHud,
                                )
                            }

                            PlayerDrawer.SETTINGS -> {
                                PlayerSettingsDrawerContent(
                                    repo = repo,
                                    scope = scope,
                                    palette = palette,
                                    prefs = prefs,
                                    isLive = isLive,
                                    isTv = isTv,
                                    audioTracks = audioTracks,
                                    controller = controller,
                                    playerProfiles = playerProfiles,
                                    activeSessionProfile = activeSessionProfile,
                                    bumpControls = bumpControls,
                                    showHud = showHud,
                                )
                            }

                            null -> Unit
                        }
                    }
                }
            }
        }
}

@kotlin.OptIn(ExperimentalLayoutApi::class)
@OptIn(UnstableApi::class)
@Composable
private fun PlayerScreenState.PlayerSubtitlesDrawerContent(
    repo: VesselRepository,
    pluginId: String,
    scope: kotlinx.coroutines.CoroutineScope,
    palette: dev.falsis.vessel.ui.theme.VesselPalette,
    prefs: dev.falsis.vessel.data.UiPreferences,
    activeCandidate: StreamCandidate?,
    availableExternalSubs: List<SubtitleTrack>,
    embeddedSubTracks: List<PlayerTrackItem>,
    controller: VesselPlayerController,
    defaultPreferredSubLangs: List<String>,
    runExternalSubSearch: () -> Unit,
    showHud: (String) -> Unit,
) {
    fun saveSubPrefs(transform: (UiPreferences) -> UiPreferences) {
        val next = transform(prefs)
        scope.launch { runCatching { repo.saveUiPreferences(next) } }
    }
                                if (subtitleTranscriptOpen && externalCues.isNotEmpty()) {
                                    val filteredCues = remember(externalCues, subtitleTranscriptQuery) {
                                        val q = subtitleTranscriptQuery.trim().lowercase(Locale.US)
                                        if (q.isEmpty()) externalCues
                                        else externalCues.filter { cue ->
                                            cue.lines.any { it.lowercase(Locale.US).contains(q) }
                                        }
                                    }
                                    val targetTimelineMs = currentPosMs - subtitleDelayMs
                                    val nearestIndex = remember(filteredCues, targetTimelineMs) {
                                        if (filteredCues.isEmpty()) -1
                                        else {
                                            val activeIdx = filteredCues.indexOfFirst {
                                                targetTimelineMs >= it.startMs && targetTimelineMs <= it.endMs
                                            }
                                            if (activeIdx >= 0) activeIdx
                                            else {
                                                val upcoming = filteredCues.indexOfFirst { it.startMs >= targetTimelineMs }
                                                if (upcoming >= 0) upcoming else filteredCues.lastIndex
                                            }
                                        }
                                    }
                                    val transcriptListState = rememberLazyListState()
                                    LaunchedEffect(subtitleTranscriptOpen) {
                                        if (subtitleTranscriptOpen && nearestIndex >= 0) {
                                            transcriptListState.scrollToItem((nearestIndex - 1).coerceAtLeast(0))
                                        }
                                    }
                                    Column(
                                        modifier = Modifier.fillMaxSize().padding(10.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Text(
                                            text = VesselI18n.tr("player.sync_transcript_hint"),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White.copy(alpha = 0.72f),
                                        )
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Text(
                                                text = "${formatClockMs(currentPosMs)} · ${subtitleDelayMs} ms",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = palette.accent,
                                            )
                                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                if (subtitleDelayMs != 0L) {
                                                    PlayerHudPill(
                                                        icon = null,
                                                        label = VesselI18n.tr("player.sync_reset"),
                                                        active = false,
                                                        onClick = { subtitleDelayMs = 0L },
                                                    )
                                                }
                                                PlayerHudPill(
                                                    icon = null,
                                                    label = VesselI18n.tr("common.back"),
                                                    active = false,
                                                    modifier = Modifier.focusRequester(drawerFirstFocusRequester),
                                                    onClick = {
                                                        subtitleTranscriptOpen = false
                                                        subtitleTranscriptQuery = ""
                                                    },
                                                )
                                            }
                                        }
                                        VesselOutlinedTextField(
                                            value = subtitleTranscriptQuery,
                                            onValueChange = { subtitleTranscriptQuery = it },
                                            placeholder = {
                                                Text(
                                                    VesselI18n.tr("player.sync_transcript_search"),
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            },
                                            singleLine = true,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .vesselDpadInputEscape(isTextEmpty = subtitleTranscriptQuery.isEmpty()),
                                        )
                                        LazyColumn(
                                            state = transcriptListState,
                                            modifier = Modifier.weight(1f).fillMaxWidth(),
                                            verticalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            itemsIndexed(filteredCues) { idx, cue ->
                                                val isNearest = idx == nearestIndex
                                                DrawerItemCard(
                                                    active = isNearest,
                                                    accentColor = palette.accent,
                                                    onClick = {
                                                        val newDelay = currentPosMs - cue.startMs
                                                        subtitleDelayMs = newDelay
                                                        subtitleTranscriptOpen = false
                                                        subtitleTranscriptQuery = ""
                                                        showHud(VesselI18n.trf("player.sync_transcript_applied", "delay" to newDelay))
                                                    },
                                                ) {
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                        verticalAlignment = Alignment.Top,
                                                    ) {
                                                        DrawerTagBadge(
                                                            text = formatClockMs(cue.startMs),
                                                            accent = isNearest,
                                                            accentColor = palette.accent,
                                                        )
                                                        Text(
                                                            text = cue.lines.joinToString(" "),
                                                            color = Color.White,
                                                            style = MaterialTheme.typography.bodySmall,
                                                            maxLines = 3,
                                                            overflow = TextOverflow.Ellipsis,
                                                            modifier = Modifier.weight(1f),
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                } else Column(
                                    modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(9.dp),
                                    verticalArrangement = Arrangement.spacedBy(7.dp),
                                ) {
                                    // Subtitle Delay (-500ms / +500ms) + Nuvio-style Transcript Sync
                                    DrawerSettingBlock(title = VesselI18n.tr("player.subtitles_delay")) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            PlayerHudPill(
                                                icon = null,
                                                label = "-500ms",
                                                active = false,
                                                modifier = Modifier
                                                    .focusRequester(drawerFirstFocusRequester)
                                                    .focusProperties { up = drawerCloseFocusRequester.orDefault() },
                                                onClick = { subtitleDelayMs -= 500L },
                                            )
                                            Text(
                                                text = "$subtitleDelayMs ms",
                                                color = Color.White,
                                                fontWeight = FontWeight.Bold,
                                                style = MaterialTheme.typography.labelMedium,
                                            )
                                            PlayerHudPill(
                                                icon = null,
                                                label = "+500ms",
                                                active = false,
                                                onClick = { subtitleDelayMs += 500L },
                                            )
                                        }
                                        if (externalCues.isNotEmpty()) {
                                            Spacer(Modifier.height(4.dp))
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                PlayerHudPill(
                                                    icon = {
                                                        Icon(
                                                            Icons.AutoMirrored.Filled.List,
                                                            contentDescription = null,
                                                            tint = Color.White,
                                                            modifier = Modifier.size(13.dp),
                                                        )
                                                    },
                                                    label = VesselI18n.tr("player.sync_transcript"),
                                                    active = false,
                                                    onClick = { subtitleTranscriptOpen = true },
                                                )
                                                if (subtitleDelayMs != 0L) {
                                                    PlayerHudPill(
                                                        icon = null,
                                                        label = VesselI18n.tr("player.sync_reset"),
                                                        active = false,
                                                        onClick = { subtitleDelayMs = 0L },
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    // Dual Subtitle (Secondary Channel + Position)
                                    if (availableExternalSubs.isNotEmpty()) {
                                        DrawerSettingBlock(title = "Çift Altyazı (İkincil Kanal)") {
                                            Row(
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                            ) {
                                                dev.falsis.vessel.ui.components.VesselFilterChip(
                                                    selected = secondarySubIndex < 0,
                                                    onClick = { secondarySubIndex = -1 },
                                                    label = "Kapalı",
                                                )
                                                availableExternalSubs.forEachIndexed { sIdx, sTrk ->
                                                    dev.falsis.vessel.ui.components.VesselFilterChip(
                                                        selected = secondarySubIndex == sIdx,
                                                        onClick = { secondarySubIndex = sIdx },
                                                        label = sTrk.label.ifBlank { sTrk.lang ?: "#${sIdx + 1}" },
                                                    )
                                                }
                                            }
                                            if (secondarySubIndex >= 0) {
                                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                    dev.falsis.vessel.ui.components.VesselFilterChip(
                                                        selected = secondarySubPos == "top",
                                                        onClick = {
                                                            secondarySubPos = "top"
                                                            saveSubPrefs { it.copy(dualSubtitle = it.dualSubtitle.copy(enabled = true, secondaryPosition = "top")) }
                                                        },
                                                        label = "Üstte Göster",
                                                    )
                                                    dev.falsis.vessel.ui.components.VesselFilterChip(
                                                        selected = secondarySubPos == "bottom_stacked",
                                                        onClick = {
                                                            secondarySubPos = "bottom_stacked"
                                                            saveSubPrefs { it.copy(dualSubtitle = it.dualSubtitle.copy(enabled = true, secondaryPosition = "bottom_stacked")) }
                                                        },
                                                        label = "Altta Yığılı",
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    // Font Size Slider (TV D-Pad friendly)
                                    DrawerSettingBlock(title = "${VesselI18n.tr("subtitles.font_size")} (${prefs.subtitles.fontSizePx}px)") {
                                        dev.falsis.vessel.ui.components.VesselSlider(
                                            value = prefs.subtitles.fontSizePx.toFloat().coerceIn(16f, 52f),
                                            onValueChange = { v ->
                                                val rounded = (v / 2f).roundToInt() * 2
                                                saveSubPrefs { it.copy(subtitles = it.subtitles.copy(fontSizePx = rounded.coerceIn(16, 52))) }
                                            },
                                            valueRange = 16f..52f,
                                            keyStep = 2f,
                                        )
                                    }

                                    // Bottom Offset Slider (TV D-Pad friendly)
                                    DrawerSettingBlock(title = "${VesselI18n.tr("subtitles.bottom_offset")} (${prefs.subtitles.bottomOffsetPx}px)") {
                                        dev.falsis.vessel.ui.components.VesselSlider(
                                            value = prefs.subtitles.bottomOffsetPx.toFloat().coerceIn(16f, 220f),
                                            onValueChange = { v ->
                                                val rounded = (v / 4f).roundToInt() * 4
                                                saveSubPrefs { it.copy(subtitles = it.subtitles.copy(bottomOffsetPx = rounded.coerceIn(16, 220))) }
                                            },
                                            valueRange = 16f..220f,
                                            keyStep = 8f,
                                        )
                                    }

                                    // Background Opacity Slider (TV D-Pad friendly)
                                    DrawerSettingBlock(title = "${VesselI18n.tr("subtitles.bg_opacity")} (${prefs.subtitles.backgroundOpacity}%)") {
                                        dev.falsis.vessel.ui.components.VesselSlider(
                                            value = prefs.subtitles.backgroundOpacity.toFloat().coerceIn(0f, 100f),
                                            onValueChange = { v ->
                                                val rounded = (v / 5f).roundToInt() * 5
                                                saveSubPrefs { it.copy(subtitles = it.subtitles.copy(backgroundOpacity = rounded.coerceIn(0, 100))) }
                                            },
                                            valueRange = 0f..100f,
                                            keyStep = 5f,
                                        )
                                    }

                                    // Font Family Chips
                                    DrawerSettingBlock(title = VesselI18n.tr("subtitles.font_family")) {
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                                            verticalArrangement = Arrangement.spacedBy(5.dp),
                                        ) {
                                            listOf(
                                                "system-ui" to VesselI18n.tr("subtitles.font_sans"),
                                                "rounded" to VesselI18n.tr("subtitles.font_rounded"),
                                                "serif" to VesselI18n.tr("subtitles.font_serif"),
                                                "monospace" to VesselI18n.tr("subtitles.font_mono"),
                                            ).forEach { (id, label) ->
                                                DrawerChipButton(
                                                    label = label,
                                                    active = prefs.subtitles.fontFamily == id,
                                                    accentColor = palette.accent,
                                                    onClick = { saveSubPrefs { it.copy(subtitles = it.subtitles.copy(fontFamily = id)) } },
                                                )
                                            }
                                        }
                                    }

                                    // Outline Style Chips
                                    DrawerSettingBlock(title = VesselI18n.tr("subtitles.outline_style")) {
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                                            verticalArrangement = Arrangement.spacedBy(5.dp),
                                        ) {
                                            listOf(
                                                "outline" to VesselI18n.tr("subtitles.style_outline"),
                                                "shadow" to VesselI18n.tr("subtitles.style_shadow"),
                                                "box" to VesselI18n.tr("subtitles.style_box"),
                                                "none" to VesselI18n.tr("subtitles.style_none"),
                                            ).forEach { (id, label) ->
                                                DrawerChipButton(
                                                    label = label,
                                                    active = prefs.subtitles.outlineStyle == id,
                                                    accentColor = palette.accent,
                                                    onClick = { saveSubPrefs { it.copy(subtitles = it.subtitles.copy(outlineStyle = id)) } },
                                                )
                                            }
                                        }
                                    }

                                    // Text Color Dots + Bold Toggle
                                    DrawerSettingBlock(title = VesselI18n.tr("subtitles.text_color")) {
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            listOf("#ffffff", "#fde047", "#67e8f9", "#f9a8d4", "#a7f3d0").forEach { hex ->
                                                val sel = prefs.subtitles.textColor.equals(hex, ignoreCase = true)
                                                Surface(
                                                    shape = CircleShape,
                                                    color = parseHexColor(hex, Color.White),
                                                    border = BorderStroke(
                                                        width = if (sel) 2.dp else 1.dp,
                                                        color = if (sel) palette.accent else Color.White.copy(alpha = 0.35f),
                                                    ),
                                                    modifier = Modifier
                                                        .size(20.dp)
                                                        .clip(CircleShape)
                                                        .vesselFocusBorder(CircleShape)
                                                        .clickable {
                                                            saveSubPrefs { it.copy(subtitles = it.subtitles.copy(textColor = hex)) }
                                                        },
                                                ) {}
                                            }
                                            DrawerChipButton(
                                                label = "B",
                                                active = prefs.subtitles.bold,
                                                accentColor = palette.accent,
                                                onClick = {
                                                    saveSubPrefs { it.copy(subtitles = it.subtitles.copy(bold = !it.subtitles.bold)) }
                                                },
                                            )
                                        }
                                    }

                                    // Off Option
                                    val allOff = activeExternalSubIndex == -1 && embeddedSubsDisabled
                                    DrawerItemCard(
                                        active = allOff,
                                        accentColor = palette.accent,
                                        onClick = {
                                            activeExternalSubIndex = -1
                                            controller.selectSubtitleTrack(null)
                                            embeddedSubsDisabled = true
                                        },
                                    ) {
                                        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                            Text(VesselI18n.tr("player.subtitles_off"), color = Color.White, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                                            if (allOff) {
                                                Icon(Icons.Default.Check, contentDescription = null, tint = palette.accent, modifier = Modifier.size(15.dp))
                                            }
                                        }
                                    }

                                    // External Subtitle Tracks (with Sync Delay + Full Compose Rendering)
                                    availableExternalSubs.forEachIndexed { idx, sub ->
                                        val isSel = activeExternalSubIndex == idx
                                        DrawerItemCard(
                                            active = isSel,
                                            accentColor = palette.accent,
                                            onClick = { activeExternalSubIndex = idx },
                                        ) {
                                            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(sub.label, color = Color.White, fontWeight = FontWeight.SemiBold)
                                                    Text(
                                                        "${sub.lang.uppercase(Locale.US)} · ${sub.format.uppercase(Locale.US)}",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = Color.White.copy(alpha = 0.65f),
                                                    )
                                                }
                                                if (isSel) {
                                                    Icon(Icons.Default.Check, contentDescription = null, tint = palette.accent, modifier = Modifier.size(17.dp))
                                                }
                                            }
                                        }
                                    }

                                    // Embedded Muxed Subtitles (HLS/MKV)
                                    embeddedSubTracks.forEach { trk ->
                                        val isSel = activeExternalSubIndex == -1 && !embeddedSubsDisabled && trk.selected
                                        DrawerItemCard(
                                            active = isSel,
                                            accentColor = palette.accent,
                                            onClick = {
                                                activeExternalSubIndex = -1
                                                controller.selectSubtitleTrack(trk.id)
                                                embeddedSubsDisabled = false
                                                activeDrawer = null
                                            },
                                        ) {
                                            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(trk.label, color = Color.White, fontWeight = FontWeight.SemiBold)
                                                    if (trk.meta.isNotBlank()) {
                                                        Text(trk.meta, style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.65f))
                                                    }
                                                }
                                                if (isSel) {
                                                    Icon(Icons.Default.Check, contentDescription = null, tint = palette.accent, modifier = Modifier.size(17.dp))
                                                }
                                            }
                                        }
                                    }

                                    if (loadingSubtitle) {
                                        Text(
                                            text = VesselI18n.tr("common.loading", "Altyazı yükleniyor…"),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White.copy(alpha = 0.7f),
                                            modifier = Modifier.padding(4.dp),
                                        )
                                    } else if (subtitleError != null) {
                                        Text(
                                            text = subtitleError.orEmpty(),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color(0xFFFDA4AF),
                                            modifier = Modifier.padding(4.dp),
                                        )
                                    } else if (activeExternalSubIndex >= 0 && externalCues.isNotEmpty()) {
                                        Text(
                                            text = VesselI18n.trf("player.cues_loaded", "count" to externalCues.size),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White.copy(alpha = 0.65f),
                                            modifier = Modifier.padding(4.dp),
                                        )
                                    } else if (availableExternalSubs.isEmpty() && embeddedSubTracks.isEmpty()) {
                                        Text(
                                            text = VesselI18n.tr("player.no_subtitles"),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = Color.White.copy(alpha = 0.65f),
                                            modifier = Modifier.padding(4.dp),
                                        )
                                    }

                                    HorizontalDivider(color = Color.White.copy(alpha = 0.12f), modifier = Modifier.padding(vertical = 4.dp))

                                    DrawerItemCard(
                                        active = extSubOpen,
                                        accentColor = palette.accent,
                                        onClick = {
                                            extSubOpen = !extSubOpen
                                            if (extSubOpen) {
                                                if (extSubQueryText.isBlank()) {
                                                    extSubQueryText = activeDetail.originalTitle?.takeIf { it.isNotBlank() } ?: activeDetail.title
                                                }
                                                if (!extSubSearchedOnce && !extSubSearching) {
                                                    runExternalSubSearch()
                                                }
                                            }
                                        },
                                    ) {
                                        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                            Icon(Icons.Default.Search, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(8.dp))
                                            Text(
                                                text = VesselI18n.tr("player.ext_sub_search"),
                                                color = Color.White,
                                                fontWeight = FontWeight.SemiBold,
                                                modifier = Modifier.weight(1f),
                                            )
                                            if (extSubSearching) {
                                                CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp, color = palette.accent)
                                            }
                                        }
                                    }

                                    if (extSubOpen) {
                                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                VesselOutlinedTextField(
                                                    value = extSubQueryText,
                                                    onValueChange = { extSubQueryText = it },
                                                    placeholder = { Text(VesselI18n.tr("player.ext_sub_placeholder")) },
                                                    singleLine = true,
                                                    onSubmit = { runExternalSubSearch() },
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .vesselDpadInputEscape(
                                                            isTextEmpty = extSubQueryText.isEmpty(),
                                                            onSubmit = { runExternalSubSearch() },
                                                        ),
                                                )
                                                DrawerChipButton(
                                                    label = VesselI18n.tr("common.search"),
                                                    active = false,
                                                    accentColor = palette.accent,
                                                    onClick = { runExternalSubSearch() },
                                                )
                                            }

                                            FlowRow(
                                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                                verticalArrangement = Arrangement.spacedBy(5.dp),
                                            ) {
                                                val prefLabel = VesselI18n.trf(
                                                    "player.ext_sub_lang_pref",
                                                    "langs" to defaultPreferredSubLangs.joinToString(", ") { it.uppercase(Locale.US) },
                                                )
                                                listOf(
                                                    "preferred" to prefLabel,
                                                    "tr" to "TR",
                                                    "en" to "EN",
                                                    "all" to VesselI18n.tr("player.ext_sub_lang_all"),
                                                ).forEach { (id, label) ->
                                                    DrawerChipButton(
                                                        label = label,
                                                        active = extSubLangMode == id,
                                                        accentColor = palette.accent,
                                                        onClick = {
                                                            extSubLangMode = id
                                                            runExternalSubSearch()
                                                        },
                                                    )
                                                }
                                            }

                                            val extSources = extSubHits.map { it.candidate.sourceName ?: it.pluginName }.distinct()
                                            if (extSources.size > 1) {
                                                FlowRow(
                                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                                    verticalArrangement = Arrangement.spacedBy(5.dp),
                                                ) {
                                                    DrawerChipButton(
                                                        label = "All (${extSubHits.size})",
                                                        active = extSubSourceFilter == "all",
                                                        accentColor = palette.accent,
                                                        onClick = { extSubSourceFilter = "all" },
                                                    )
                                                    extSources.forEach { src ->
                                                        DrawerChipButton(
                                                            label = src,
                                                            active = extSubSourceFilter == src,
                                                            accentColor = palette.accent,
                                                            onClick = { extSubSourceFilter = src },
                                                        )
                                                    }
                                                }
                                            }

                                            if (extSubErrors.isNotEmpty()) {
                                                Text(
                                                    text = extSubErrors.joinToString(" · ") { "${it.pluginName}: ${it.error}" },
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = Color(0xFFFDA4AF),
                                                    modifier = Modifier.padding(4.dp),
                                                )
                                            }

                                            val shownHits = if (extSubSourceFilter == "all") {
                                                extSubHits
                                            } else {
                                                extSubHits.filter { (it.candidate.sourceName ?: it.pluginName) == extSubSourceFilter }
                                            }

                                            if (extSubSearching) {
                                                Text(
                                                    text = VesselI18n.tr("player.ext_sub_searching"),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = Color.White.copy(alpha = 0.7f),
                                                    modifier = Modifier.padding(4.dp),
                                                )
                                            } else if (extSubSearchedOnce && shownHits.isEmpty()) {
                                                Text(
                                                    text = VesselI18n.tr("player.ext_sub_empty"),
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = Color.White.copy(alpha = 0.65f),
                                                    modifier = Modifier.padding(4.dp),
                                                )
                                            }

                                            shownHits.forEach { hit ->
                                                val hitKey = "${hit.pluginId}:${hit.candidate.id}"
                                                val isResolving = extSubResolvingKey == hitKey
                                                DrawerItemCard(
                                                    active = false,
                                                    accentColor = palette.accent,
                                                    onClick = {
                                                        if (extSubResolvingKey != null) return@DrawerItemCard
                                                        extSubResolvingKey = hitKey
                                                        scope.launch {
                                                            val srcTag = hit.candidate.sourceName ?: hit.pluginName
                                                            val finalLabel = if (srcTag in hit.candidate.label) {
                                                                hit.candidate.label
                                                            } else {
                                                                "[$srcTag] ${hit.candidate.label}"
                                                            }
                                                            runCatching {
                                                                repo.resolveSubtitle(
                                                                    hit.pluginId,
                                                                    hit.candidate.id,
                                                                    hit.candidate.lang,
                                                                    finalLabel,
                                                                )
                                                            }.onSuccess { track ->
                                                                val updated = extraFetchedSubs.toMutableList()
                                                                val idxExisting = updated.indexOfFirst { it.id == track.id }
                                                                if (idxExisting >= 0) updated[idxExisting] = track else updated.add(track)
                                                                extraFetchedSubs = updated
                                                                val fullList = (activeCandidate?.subtitles ?: emptyList()) + activeStreamResult.subtitles + updated
                                                                val targetIdx = fullList.indexOfFirst { it.id == track.id }
                                                                if (targetIdx >= 0) activeExternalSubIndex = targetIdx
                                                                showHud(VesselI18n.tr("player.ext_sub_loaded"))
                                                            }.onFailure { err ->
                                                                repo.notifyError(err, "Failed to load subtitle")
                                                            }
                                                            extSubResolvingKey = null
                                                        }
                                                    },
                                                ) {
                                                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                                        Column(modifier = Modifier.weight(1f)) {
                                                            Text(
                                                                text = hit.candidate.label,
                                                                color = Color.White,
                                                                fontWeight = FontWeight.SemiBold,
                                                                maxLines = 2,
                                                                overflow = TextOverflow.Ellipsis,
                                                            )
                                                            val meta = buildList {
                                                                add(hit.candidate.sourceName ?: hit.pluginName)
                                                                add(hit.candidate.lang.uppercase(Locale.US))
                                                                add(hit.candidate.format.uppercase(Locale.US))
                                                                if (hit.candidate.hearingImpaired == true) add("HI")
                                                                hit.candidate.downloads?.let { add("$it dl") }
                                                            }.joinToString(" · ")
                                                            Text(
                                                                text = meta,
                                                                style = MaterialTheme.typography.labelSmall,
                                                                color = Color.White.copy(alpha = 0.65f),
                                                            )
                                                        }
                                                        if (isResolving) {
                                                            CircularProgressIndicator(modifier = Modifier.size(15.dp), strokeWidth = 2.dp, color = palette.accent)
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
}

@kotlin.OptIn(ExperimentalLayoutApi::class)
@OptIn(UnstableApi::class)
@Composable
private fun PlayerScreenState.PlayerSettingsDrawerContent(
    repo: VesselRepository,
    scope: kotlinx.coroutines.CoroutineScope,
    palette: dev.falsis.vessel.ui.theme.VesselPalette,
    prefs: dev.falsis.vessel.data.UiPreferences,
    isLive: Boolean,
    isTv: Boolean,
    audioTracks: List<PlayerTrackItem>,
    controller: VesselPlayerController,
    playerProfiles: List<dev.falsis.vessel.data.PlayerProfile>,
    activeSessionProfile: dev.falsis.vessel.data.PlayerProfile?,
    bumpControls: () -> Unit,
    showHud: (String) -> Unit,
) {
                                Column(
                                    modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(9.dp),
                                    verticalArrangement = Arrangement.spacedBy(7.dp),
                                ) {
                                    if (!isLive) {
                                        DrawerSettingBlock(title = VesselI18n.tr("player.audio_subtitles", "Audio & Subtitles")) {
                                            FlowRow(
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                            ) {
                                                DrawerChipButton(
                                                    label = if (audioTracks.size > 1) "${VesselI18n.tr("player.audio", "Ses")} (${audioTracks.size})" else VesselI18n.tr("player.audio", "Ses"),
                                                    active = false,
                                                    accentColor = palette.accent,
                                                    modifier = Modifier
                                                        .focusRequester(drawerFirstFocusRequester)
                                                        .focusProperties { up = drawerCloseFocusRequester.orDefault() },
                                                    onClick = {
                                                        activeDrawer = PlayerDrawer.AUDIO
                                                        bumpControls()
                                                    },
                                                )
                                                DrawerChipButton(
                                                    label = VesselI18n.tr("settings.tab_subtitles", "Altyazı"),
                                                    active = activeExternalSubIndex >= 0 || !embeddedSubsDisabled,
                                                    accentColor = palette.accent,
                                                    modifier = Modifier.focusProperties { up = drawerCloseFocusRequester.orDefault() },
                                                    onClick = {
                                                        activeDrawer = PlayerDrawer.SUBTITLES
                                                        bumpControls()
                                                    },
                                                )
                                            }
                                        }
                                    }

                                    if (playerProfiles.isNotEmpty()) {
                                        DrawerSettingBlock(title = VesselI18n.tr("profiles.title", "Player Profiles")) {
                                            FlowRow(
                                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                                verticalArrangement = Arrangement.spacedBy(5.dp),
                                            ) {
                                                DrawerChipButton(
                                                    label = VesselI18n.tr("common.default", "Default"),
                                                    active = activeSessionProfile == null,
                                                    accentColor = palette.accent,
                                                    onClick = {
                                                        repo.applySessionPlayerProfile(null)
                                                        bumpControls()
                                                    },
                                                )
                                                playerProfiles.forEach { prof ->
                                                    DrawerChipButton(
                                                        label = prof.name,
                                                        active = activeSessionProfile?.id == prof.id,
                                                        accentColor = palette.accent,
                                                        onClick = {
                                                            repo.applySessionPlayerProfile(prof)
                                                            showHud("${VesselI18n.tr("profiles.applied", "Profile")}: ${prof.name}")
                                                            bumpControls()
                                                        },
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    if (!isTv) {
                                        DrawerSettingBlock(title = VesselI18n.tr("player.brightness", "Brightness")) {
                                            VesselSwitchRow(
                                                title = VesselI18n.tr("player.use_device_brightness", "Use device brightness"),
                                                checked = prefs.playback.useDeviceBrightness,
                                                onCheckedChange = { useDevice ->
                                                    scope.launch {
                                                        repo.updateUiPreferences { cur ->
                                                            cur.copy(playback = cur.playback.copy(useDeviceBrightness = useDevice))
                                                        }
                                                    }
                                                },
                                            )
                                        }
                                    }

                                    if (!isLive) {
                                        DrawerSettingBlock(title = VesselI18n.tr("player.playback_speed")) {
                                            FlowRow(
                                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                                verticalArrangement = Arrangement.spacedBy(5.dp),
                                            ) {
                                                listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 1.75f, 2.0f, 2.5f).forEachIndexed { idx, spd ->
                                                    val isSel = playbackSpeed == spd
                                                    DrawerChipButton(
                                                        label = "${spd}x",
                                                        active = isSel,
                                                        accentColor = palette.accent,
                                                        onClick = {
                                                            playbackSpeed = spd
                                                            controller.setSpeed(spd)
                                                            if (prefs.playback.rememberPlaybackSpeed) {
                                                                scope.launch {
                                                                    repo.updateUiPreferences { cur ->
                                                                        cur.copy(playback = cur.playback.copy(lastPlaybackSpeedX100 = (spd * 100).roundToInt()))
                                                                    }
                                                                }
                                                            }
                                                            bumpControls()
                                                        },
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    DrawerSettingBlock(title = VesselI18n.tr("player.aspect_ratio")) {
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                                            verticalArrangement = Arrangement.spacedBy(5.dp),
                                        ) {
                                            listOf(
                                                AspectRatioFrameLayout.RESIZE_MODE_FIT to VesselI18n.tr("player.fit_contain"),
                                                AspectRatioFrameLayout.RESIZE_MODE_ZOOM to VesselI18n.tr("player.fit_fill"),
                                                AspectRatioFrameLayout.RESIZE_MODE_FILL to VesselI18n.tr("player.fit_stretch"),
                                            ).forEachIndexed { idx, (mode, label) ->
                                                val isSel = resizeMode == mode
                                                val chipMod = if (isLive && isSel) {
                                                    Modifier
                                                        .focusRequester(drawerFirstFocusRequester)
                                                        .focusProperties { up = drawerCloseFocusRequester.orDefault() }
                                                } else if (isLive && idx == 0) {
                                                    Modifier.focusProperties { up = drawerCloseFocusRequester.orDefault() }
                                                } else Modifier
                                                DrawerChipButton(
                                                    label = label,
                                                    active = isSel,
                                                    accentColor = palette.accent,
                                                    modifier = chipMod,
                                                    onClick = {
                                                        resizeMode = mode
                                                        controller.setResizeMode(mode)
                                                        showHud(label)
                                                        bumpControls()
                                                    },
                                                )
                                            }
                                        }
                                    }

                                    // Sleep Timer & External Player
                                    LaunchedEffect(sleepTimerMinutes) {
                                        if (sleepTimerMinutes > 0) {
                                            delay(sleepTimerMinutes * 60_000L)
                                            controller.pause()
                                            showHud(VesselI18n.tr("player.sleep_timer_triggered", "Sleep timer paused playback"))
                                            sleepTimerMinutes = 0
                                        }
                                    }
                                    DrawerSettingBlock(title = VesselI18n.tr("player.sleep_timer", "Sleep Timer")) {
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                                            verticalArrangement = Arrangement.spacedBy(5.dp),
                                        ) {
                                            listOf(0, 15, 30, 45, 60).forEach { mins ->
                                                DrawerChipButton(
                                                    label = if (mins == 0) VesselI18n.tr("common.off", "Off") else "${mins}m",
                                                    active = sleepTimerMinutes == mins,
                                                    accentColor = palette.accent,
                                                    onClick = {
                                                        sleepTimerMinutes = mins
                                                        showHud(
                                                            if (mins == 0) VesselI18n.tr("player.sleep_timer_off", "Sleep timer off")
                                                            else "${VesselI18n.tr("player.sleep_timer", "Sleep Timer")}: ${mins}m",
                                                        )
                                                        bumpControls()
                                                    },
                                                )
                                            }
                                        }
                                    }

                                    val currentStreamUrl = activeStreamResult.streams.getOrNull(selectedIndex)?.url.orEmpty()
                                    if (!isTv && currentStreamUrl.isNotBlank()) {
                                        val extCtx = LocalContext.current
                                        DrawerSettingBlock(title = VesselI18n.tr("settings.external_player", "External Player")) {
                                            DrawerChipButton(
                                                label = VesselI18n.tr("player.open_external", "Open in External Player"),
                                                active = false,
                                                accentColor = palette.accent,
                                                onClick = {
                                                    controller.pause()
                                                    val extIntent = android.content.Intent(android.content.Intent.ACTION_VIEW).apply {
                                                        setDataAndType(android.net.Uri.parse(currentStreamUrl), "video/*")
                                                        putExtra("title", activeDetail.title)
                                                        when (prefs.playback.externalPlayer) {
                                                            "vlc" -> setPackage("org.videolan.vlc")
                                                            "mx" -> setPackage("com.mxtech.videoplayer.ad")
                                                            "mpv" -> setPackage("is.xyz.mpv")
                                                        }
                                                    }
                                                    runCatching {
                                                        extCtx.startActivity(
                                                            if (prefs.playback.externalPlayer == "chooser" || prefs.playback.externalPlayer == "internal") {
                                                                android.content.Intent.createChooser(extIntent, VesselI18n.tr("player.open_external", "Open in External Player"))
                                                            } else {
                                                                extIntent
                                                            },
                                                        )
                                                    }.onFailure {
                                                        runCatching {
                                                            extIntent.setPackage(null)
                                                            extCtx.startActivity(android.content.Intent.createChooser(extIntent, VesselI18n.tr("player.open_external", "Open in External Player")))
                                                        }
                                                    }
                                                },
                                            )
                                        }
                                    }
                                }
}

