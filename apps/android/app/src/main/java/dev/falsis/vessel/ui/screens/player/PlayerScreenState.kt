package dev.falsis.vessel.ui.screens

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.focus.FocusRequester
import androidx.media3.ui.AspectRatioFrameLayout
import dev.falsis.vessel.data.Episode
import dev.falsis.vessel.data.MediaDetail
import dev.falsis.vessel.data.PlaybackStats
import dev.falsis.vessel.data.SkipSegment
import dev.falsis.vessel.data.StreamResult
import dev.falsis.vessel.data.SubtitleProviderError
import dev.falsis.vessel.data.SubtitleSearchHit
import dev.falsis.vessel.data.SubtitleTrack
import dev.falsis.vessel.ui.components.STREAM_FILTER_ALL
import dev.falsis.vessel.ui.components.SafeFocusRequester
import dev.falsis.vessel.ui.utils.SubtitleCue

/**
 * Consolidated Compose state holder for [PlayerScreen].
 *
 * Keeping all snapshot states and focus requesters on a single `@Stable` holder keeps
 * `PlayerScreen`'s DEX register count well below ART's 8-bit register spill threshold
 * (preventing `java.lang.VerifyError: copy-cat1` on Android ART).
 */
@Stable
internal class PlayerScreenState(
    initialDetail: MediaDetail,
    initialEpisode: Episode,
    initialStreamResult: StreamResult?,
    initialStreamIndex: Int,
    initialPositionMs: Long,
    initialSecondarySubPos: String,
) {
    private val initialNonNull = initialStreamResult ?: StreamResult()

    private var lastDetailInput: MediaDetail = initialDetail
    private var lastEpisodeInput: Episode = initialEpisode
    private var lastStreamResultInput: StreamResult? = initialStreamResult
    private var lastCurrentEpisodeForReset: Episode = initialEpisode
    private var lastSelectionKey: Pair<Episode, Int> = Pair(
        initialEpisode,
        initialStreamIndex.coerceIn(0, (initialNonNull.streams.size - 1).coerceAtLeast(0)),
    )

    var activeDetail by mutableStateOf(initialDetail)
    var currentEpisode by mutableStateOf(initialEpisode)
    var activeStreamResult by mutableStateOf(initialNonNull)
    var selectedIndex by mutableIntStateOf(
        initialStreamIndex.coerceIn(0, (initialNonNull.streams.size - 1).coerceAtLeast(0)),
    )
    var currentStartPosMs by mutableLongStateOf(initialPositionMs)

    // Progressive CloudStream-style stream discovery state
    var isDiscoveringStreams by mutableStateOf(
        initialStreamResult == null || initialStreamResult.streams.isEmpty(),
    )
    var streamLoadingSkipped by mutableStateOf(false)
    var discoveryCheckedCount by mutableIntStateOf(0)
    var discoveryTotalCount by mutableIntStateOf(1)
    var discoveryError by mutableStateOf<String?>(null)
    var discoveryRetryNonce by mutableIntStateOf(0)

    // Brightness & opposite-side vertical HUD bars
    var virtualBrightness by mutableFloatStateOf(0.5f)
    var extraDimAlpha by mutableFloatStateOf(0f)
    var verticalBarType by mutableStateOf<String?>(null)
    var verticalBarFraction by mutableFloatStateOf(0.5f)
    var verticalBarPercent by mutableStateOf("50%")
    var verticalBarNonce by mutableIntStateOf(0)

    // Horizontal swipe-to-seek state
    var swipeSeekActive by mutableStateOf(false)
    var swipeSeekDeltaMs by mutableLongStateOf(0L)
    var swipeSeekBaseMs by mutableLongStateOf(0L)

    // Chrome, lock, playback controls & drawer state
    var isLocked by mutableStateOf(false)
    var isLandscape by mutableStateOf(true)
    var controlsVisible by mutableStateOf(true)
    var showStatsHud by mutableStateOf(false)
    var playbackStats by mutableStateOf<PlaybackStats?>(null)
    var interactionNonce by mutableIntStateOf(0)
    var resizeMode by mutableIntStateOf(AspectRatioFrameLayout.RESIZE_MODE_FIT)
    var activeDrawer by mutableStateOf<PlayerDrawer?>(null)
    var playbackSpeed by mutableFloatStateOf(1.0f)
    var longPressSpeedActive by mutableStateOf(false)
    var playerVolume by mutableFloatStateOf(1.0f)
    var isMuted by mutableStateOf(false)

    var isPlaying by mutableStateOf(false)
    var isBuffering by mutableStateOf(true)
    var torrentStatusLabel by mutableStateOf<String?>(null)
    var playbackError by mutableStateOf<String?>(null)
    var switchingEpisode by mutableStateOf(false)
    var forceHlsRetry by mutableStateOf(false)
    var forceProxyRetry by mutableStateOf(false)
    var autoMpvFallbackForStream by mutableStateOf(false)
    var lastLoadWasProxied by mutableStateOf(false)

    // Subtitles & transcript sync state
    var embeddedSubsDisabled by mutableStateOf(true)
    var activeExternalSubIndex by mutableIntStateOf(-1)
    var subtitleDelayMs by mutableLongStateOf(0L)
    var subtitleTranscriptOpen by mutableStateOf(false)
    var subtitleTranscriptQuery by mutableStateOf("")
    var externalCues by mutableStateOf<List<SubtitleCue>>(emptyList())
    var secondarySubIndex by mutableIntStateOf(-1)
    var secondaryCues by mutableStateOf<List<SubtitleCue>>(emptyList())
    var secondarySubPos by mutableStateOf(initialSecondarySubPos)
    var loadingSubtitle by mutableStateOf(false)
    var subtitleError by mutableStateOf<String?>(null)
    var extraFetchedSubs by mutableStateOf<List<SubtitleTrack>>(emptyList())
    var extSubOpen by mutableStateOf(false)
    var extSubQueryText by mutableStateOf("")
    var extSubLangMode by mutableStateOf("preferred")
    var extSubSourceFilter by mutableStateOf("all")
    var extSubSearching by mutableStateOf(false)
    var extSubResolvingKey by mutableStateOf<String?>(null)
    var extSubHits by mutableStateOf<List<SubtitleSearchHit>>(emptyList())
    var extSubErrors by mutableStateOf<List<SubtitleProviderError>>(emptyList())
    var extSubSearchedOnce by mutableStateOf(false)
    var isAutoSearchingSubtitles by mutableStateOf(false)
    var lastAutoSubKey by mutableStateOf<String?>(null)

    // Skip segments & Up Next state
    var skipSegments by mutableStateOf<List<SkipSegment>>(emptyList())
    var skipFetchSeq by mutableIntStateOf(0)
    var lastSkipFetchDurationMs by mutableLongStateOf(-1L)
    var dismissedSkipKeys by mutableStateOf<Set<String>>(emptySet())
    var dismissUpNext by mutableStateOf(false)
    var upNextCountdownSecs by mutableIntStateOf(0)

    // Timeline & scrubber state
    var currentPosMs by mutableLongStateOf(initialPositionMs)
    var bufferedPosMs by mutableLongStateOf(0L)
    var totalDurMs by mutableLongStateOf(0L)
    var isScrubbing by mutableStateOf(false)
    var scrubPreviewMs by mutableLongStateOf(0L)

    // Gesture feedback & drawer sub-states
    var gestureHudLabel by mutableStateOf<String?>(null)
    var gestureHudNonce by mutableIntStateOf(0)
    var skipIntroHasFocus by mutableStateOf(false)
    var skipCloseHasFocus by mutableStateOf(false)
    var selectedSourceFilter by mutableStateOf(STREAM_FILTER_ALL)
    var sleepTimerMinutes by mutableIntStateOf(0)

    // Focus requesters (consolidated out of Composable local register frame)
    val playerRootFocusRequester = FocusRequester()
    val playPauseFocusRequester = SafeFocusRequester()
    val drawerFirstFocusRequester = FocusRequester()
    val drawerCloseFocusRequester = SafeFocusRequester()
    val backBtnFocus = SafeFocusRequester()
    val sourcesPillFocus = SafeFocusRequester()
    val scrubberFocus = SafeFocusRequester()
    val bottomPlayPauseFocus = SafeFocusRequester()
    val errorRetryFocus = FocusRequester()
    val skipIntroFocusRequester = SafeFocusRequester()
    val skipCloseFocusRequester = SafeFocusRequester()

    /** Mirrors the original `remember(key)` reset semantics when route arguments change. */
    fun syncInputs(
        detail: MediaDetail,
        episode: Episode,
        streamResult: StreamResult?,
        initialStreamIndex: Int,
        initialPositionMs: Long,
    ) {
        if (detail != lastDetailInput) {
            lastDetailInput = detail
            activeDetail = detail
        }
        val episodeChanged = episode != lastEpisodeInput
        val streamResultChanged = streamResult != lastStreamResultInput
        if (episodeChanged) {
            lastEpisodeInput = episode
            currentEpisode = episode
            currentStartPosMs = initialPositionMs
        }
        if (streamResultChanged) {
            lastStreamResultInput = streamResult
            val nonNull = streamResult ?: StreamResult()
            activeStreamResult = nonNull
            selectedIndex = initialStreamIndex.coerceIn(0, (nonNull.streams.size - 1).coerceAtLeast(0))
        }
        if (episodeChanged || streamResultChanged) {
            isDiscoveringStreams = streamResult == null || streamResult.streams.isEmpty()
            streamLoadingSkipped = false
            discoveryCheckedCount = 0
            discoveryTotalCount = 1
            discoveryError = null
        }
        syncDerivedKeys()
    }

    /** Mirrors `remember(currentEpisode)` and `remember(currentEpisode, selectedIndex)` resets. */
    fun syncDerivedKeys() {
        if (currentEpisode != lastCurrentEpisodeForReset) {
            lastCurrentEpisodeForReset = currentEpisode
            extraFetchedSubs = emptyList()
            extSubOpen = false
            extSubQueryText = ""
            extSubLangMode = "preferred"
            extSubSourceFilter = "all"
            extSubHits = emptyList()
            extSubErrors = emptyList()
            skipSegments = emptyList()
            skipFetchSeq = 0
            lastSkipFetchDurationMs = -1L
            dismissedSkipKeys = emptySet()
            dismissUpNext = false
            selectedSourceFilter = STREAM_FILTER_ALL
        }
        val selKey = Pair(currentEpisode, selectedIndex)
        if (selKey != lastSelectionKey) {
            lastSelectionKey = selKey
            autoMpvFallbackForStream = false
            activeExternalSubIndex = -1
        }
    }
}
