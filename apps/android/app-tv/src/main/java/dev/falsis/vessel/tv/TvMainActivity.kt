package dev.falsis.vessel.tv

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.speech.RecognizerIntent
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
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
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.tv.material3.LocalContentColor as TvLocalContentColor
import androidx.tv.material3.MaterialTheme as TvMaterialTheme
import androidx.tv.material3.darkColorScheme as tvDarkColorScheme
import dev.falsis.vessel.data.DomainPermissionPrompt
import dev.falsis.vessel.data.Episode
import dev.falsis.vessel.data.MediaDetail
import dev.falsis.vessel.data.StreamResult
import dev.falsis.vessel.data.VesselRepository
import dev.falsis.vessel.tv.ui.TvDetailsScreen
import dev.falsis.vessel.tv.ui.TvDiscoverSearchScreen
import dev.falsis.vessel.tv.ui.TvExtensionsScreen
import dev.falsis.vessel.tv.ui.TvFilterChip
import dev.falsis.vessel.tv.ui.TvFocusableSurface
import dev.falsis.vessel.tv.ui.TvHomeScreen
import dev.falsis.vessel.tv.ui.TvLibraryScreen
import dev.falsis.vessel.tv.ui.TvLiveTvScreen
import dev.falsis.vessel.tv.ui.TvLiveZapChannel
import dev.falsis.vessel.tv.ui.TvModalDialog
import dev.falsis.vessel.tv.ui.TvNotificationsScreen
import dev.falsis.vessel.tv.ui.TvOnboardingScreen
import dev.falsis.vessel.tv.ui.TvPlaybackRequest
import dev.falsis.vessel.tv.ui.TvPlayerScreen
import dev.falsis.vessel.tv.ui.TvPrimaryButton
import dev.falsis.vessel.tv.ui.TvSecondaryButton
import dev.falsis.vessel.tv.ui.TvSettingsScreen
import dev.falsis.vessel.tv.ui.TvVesselLogoMark
import dev.falsis.vessel.ui.components.VesselSplashOverlay
import dev.falsis.vessel.ui.i18n.VesselI18n
import dev.falsis.vessel.ui.theme.LocalVesselPalette
import dev.falsis.vessel.ui.theme.VesselTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

private enum class TvDestination(
    val key: String,
    val labelKey: String,
    val icon: ImageVector,
) {
    HOME("home", "nav.home", Icons.Rounded.Home),
    DISCOVER("discover", "nav.discover", Icons.Rounded.Explore),
    LIBRARY("library", "nav.library", Icons.Rounded.Bookmarks),
    LIVE_TV("live_tv", "nav.live_tv", Icons.Rounded.LiveTv),
    EXTENSIONS("extensions", "nav.extensions", Icons.Rounded.Extension),
    NOTIFICATIONS("notifications", "notifications.title", Icons.Rounded.Notifications),
    SETTINGS("settings", "nav.settings", Icons.Rounded.Settings),
}

private data class TvDetailsTarget(
    val pluginId: String,
    val nativeId: String,
)

class TvMainActivity : ComponentActivity() {
    private val voiceQueryFlow = MutableStateFlow<String?>(null)

    private val voiceSearchLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val matches = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            val spoken = matches?.firstOrNull()?.trim()
            if (!spoken.isNullOrEmpty()) {
                voiceQueryFlow.value = spoken
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val repo = VesselRepository.get(applicationContext)

        setContent {
            val activeTheme by repo.activeTheme.collectAsState()
            val activeLocale by repo.locale.collectAsState()
            @Suppress("UNUSED_VARIABLE")
            val i18nRevision = VesselI18n.revision
            val isReady by repo.isReady.collectAsState()
            val initError by repo.initError.collectAsState()
            val voiceQuery by voiceQueryFlow.collectAsState()
            var splashAnimDone by remember { mutableStateOf(false) }

            LaunchedEffect(Unit) {
                repo.initialize()
                if (repo.autoCheckUpdates.value) {
                    runCatching { repo.checkForAppUpdates(silent = true) }
                }
            }

            VesselTheme(themeSpec = activeTheme) {
                val palette = LocalVesselPalette.current
                TvMaterialTheme(
                    colorScheme = tvDarkColorScheme(
                        primary = palette.accent,
                        onPrimary = Color.White,
                        primaryContainer = palette.accent.copy(alpha = 0.24f),
                        onPrimaryContainer = Color.White,
                        secondary = palette.accent,
                        onSecondary = Color.White,
                        background = Color(0xFF0A0C12),
                        onBackground = Color.White,
                        surface = Color(0xFF121622),
                        onSurface = Color.White,
                        surfaceVariant = Color(0xFF1A2030),
                        onSurfaceVariant = Color.White.copy(alpha = 0.78f),
                        border = Color.White.copy(alpha = 0.16f),
                        error = Color(0xFFEF4444),
                        onError = Color.White,
                    ),
                ) {
                    Surface(
                        color = Color(0xFF0A0C12),
                        contentColor = Color.White,
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        val layoutDir = if (VesselI18n.isRtl(activeLocale)) LayoutDirection.Rtl else LayoutDirection.Ltr
                        CompositionLocalProvider(
                            LocalContentColor provides Color.White,
                            TvLocalContentColor provides Color.White,
                            LocalLayoutDirection provides layoutDir,
                        ) {
                        Box(modifier = Modifier.fillMaxSize()) {
                            when {
                                initError != null -> TvInitErrorScreen(error = initError!!)
                                isReady -> TvAppShell(
                                    repo = repo,
                                    splashFinished = splashAnimDone,
                                    voiceQuery = voiceQuery,
                                    onConsumeVoiceQuery = { voiceQueryFlow.value = null },
                                    onRequestVoiceSearch = { launchVoiceSearch() },
                                )
                            }

                            AnimatedVisibility(
                                visible = !splashAnimDone || (!isReady && initError == null),
                                enter = fadeIn(),
                                exit = fadeOut(),
                                modifier = Modifier.fillMaxSize(),
                            ) {
                                VesselSplashOverlay(onDone = { splashAnimDone = true })
                            }
                        }
                        }
                    }
                }
            }
        }
    }

    private fun launchVoiceSearch() {
        runCatching {
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_PROMPT, VesselI18n.tr("search.voicePrompt"))
            }
            voiceSearchLauncher.launch(intent)
        }
    }
}

@Composable
private fun TvInitErrorScreen(error: String) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0A0C12))
            .padding(48.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = VesselI18n.tr("tv.init_error_title"),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.error,
            )
            Text(
                text = error,
                style = MaterialTheme.typography.bodyLarge,
                color = Color.White.copy(alpha = 0.8f),
            )
        }
    }
}

@Composable
private fun TvAppShell(
    repo: VesselRepository,
    splashFinished: Boolean,
    voiceQuery: String?,
    onConsumeVoiceQuery: () -> Unit,
    onRequestVoiceSearch: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val palette = LocalVesselPalette.current
    val prefs by repo.uiPreferences.collectAsState()
    val domainPrompts by repo.domainPrompts.collectAsState()
    val notifications by repo.notifications.collectAsState()
    val unreadNotifs = remember(notifications) { notifications.count { !it.read } }

    val initialDest = remember(prefs.shell.startTab) {
        val targetKey = if (prefs.shell.startTab == "last_visited") repo.lastVisitedTab.value else prefs.shell.startTab
        TvDestination.entries.firstOrNull { it.key == targetKey } ?: TvDestination.HOME
    }

    var currentDest by remember { mutableStateOf(initialDest) }
    var detailsTarget by remember { mutableStateOf<TvDetailsTarget?>(null) }
    var playbackRequest by remember { mutableStateOf<TvPlaybackRequest?>(null) }
    var showOnboarding by remember { mutableStateOf(false) }
    var toastMessage by remember { mutableStateOf<String?>(null) }
    var railHasFocus by remember { mutableStateOf(false) }

    val navFocusRequesters = remember { TvDestination.entries.associateWith { FocusRequester() } }
    val contentFocusRequester = remember { FocusRequester() }
    var focusContentSignal by remember { mutableStateOf(0) }

    val hasFullOverlay = playbackRequest != null || detailsTarget != null || showOnboarding

    // Guarantee initial focus after splash finishes
    LaunchedEffect(splashFinished, hasFullOverlay) {
        if (splashFinished && !hasFullOverlay) {
            delay(80)
            runCatching { navFocusRequesters[currentDest]?.requestFocus() }
        }
    }

    // Whenever user explicitly clicks a destination or presses RIGHT from rail, move focus directly into the active screen!
    LaunchedEffect(focusContentSignal, currentDest) {
        if (focusContentSignal > 0 && !hasFullOverlay) {
            delay(70)
            runCatching { contentFocusRequester.requestFocus() }
        }
    }

    LaunchedEffect(currentDest) {
        repo.setLastVisitedTab(currentDest.key)
    }

    LaunchedEffect(repo) {
        repo.toasts.collect { msg ->
            toastMessage = msg
            delay(3200L)
            if (toastMessage == msg) toastMessage = null
        }
    }

    // Back key: closes overlays first; if inside screen content, moves focus back to the left nav rail;
    // if on the rail on a non-Home tab, returns to Home instead of exiting immediately.
    BackHandler(enabled = hasFullOverlay || !railHasFocus || currentDest != TvDestination.HOME) {
        when {
            playbackRequest != null -> playbackRequest = null
            detailsTarget != null -> detailsTarget = null
            showOnboarding -> showOnboarding = false
            !railHasFocus -> runCatching { navFocusRequesters[currentDest]?.requestFocus() }
            currentDest != TvDestination.HOME -> {
                currentDest = TvDestination.HOME
                runCatching { navFocusRequesters[TvDestination.HOME]?.requestFocus() }
            }
        }
    }

    val openDetails: (String, String) -> Unit = { pluginId, nativeId ->
        detailsTarget = TvDetailsTarget(pluginId = pluginId, nativeId = nativeId)
    }

    val playLiveCallback: (String, MediaDetail, Episode, StreamResult, List<TvLiveZapChannel>, Int, Int) -> Unit =
        { pluginId, detail, episode, streams, zapList, zapIdx, preferredStreamIdx ->
            playbackRequest = TvPlaybackRequest(
                pluginId = pluginId,
                media = detail,
                episode = episode,
                title = detail.title,
                subtitle = episode.overview?.takeIf { it.isNotBlank() } ?: episode.title,
                streams = streams.streams,
                initialStreamIndex = preferredStreamIdx,
                isLive = true,
                liveChannels = zapList,
                initialLiveIndex = zapIdx,
            )
        }

    val activeNavFocus = navFocusRequesters[currentDest] ?: FocusRequester()

    Box(modifier = Modifier.fillMaxSize()) {
        // Main Navigation Shell — disabled from D-Pad focus while a fullscreen overlay is open
        Box(
            modifier = Modifier
                .fillMaxSize()
                .focusProperties { canFocus = !hasFullOverlay },
        ) {
            val navLayout = prefs.shell.tvNavLayout
            if (navLayout == "top_navbar") {
                Column(modifier = Modifier.fillMaxSize()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color(0xFF0D1019))
                            .onFocusChanged { railHasFocus = it.hasFocus }
                            .padding(horizontal = 24.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            TvVesselLogoMark(modifier = Modifier.size(26.dp))
                            Text(
                                text = "Vessel",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            TvDestination.entries.forEach { dest ->
                                val req = navFocusRequesters[dest] ?: FocusRequester()
                                TvFilterChip(
                                    label = VesselI18n.tr(dest.labelKey),
                                    icon = dest.icon,
                                    selected = dest == currentDest,
                                    modifier = Modifier
                                        .focusRequester(req)
                                        .focusProperties { down = contentFocusRequester },
                                    onClick = {
                                        currentDest = dest
                                        focusContentSignal++
                                    },
                                )
                            }
                        }
                    }
                    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        TvDestinationContent(
                            dest = currentDest,
                            repo = repo,
                            contentFocusRequester = contentFocusRequester,
                            navFocusRequester = activeNavFocus,
                            voiceQuery = voiceQuery,
                            onConsumeVoiceQuery = onConsumeVoiceQuery,
                            onRequestVoiceSearch = onRequestVoiceSearch,
                            onOpenDetails = openDetails,
                            onOpenOnboarding = { showOnboarding = true },
                            onPlayLive = playLiveCallback,
                        )
                    }
                }
            } else {
                // Overlay Side Rail: content NEVER shifts horizontally when collapsed_rail expands!
                // This guarantees rock-solid D-Pad geometry and zero focus jumps.
                val isExpanded = when (navLayout) {
                    "pinned_rail" -> false
                    "expanded_sidebar" -> true
                    else -> railHasFocus
                }
                val contentStartInset = if (navLayout == "expanded_sidebar") 190.dp else 64.dp
                val railWidth by animateDpAsState(
                    targetValue = if (isExpanded) 190.dp else 64.dp,
                    animationSpec = tween(durationMillis = 160),
                    label = "tv_rail_width",
                )

                Box(modifier = Modifier.fillMaxSize()) {
                    // Main Screen Content (fixed start margin so it NEVER shifts during rail animation)
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(start = contentStartInset),
                    ) {
                        TvDestinationContent(
                            dest = currentDest,
                            repo = repo,
                            contentFocusRequester = contentFocusRequester,
                            navFocusRequester = activeNavFocus,
                            voiceQuery = voiceQuery,
                            onConsumeVoiceQuery = onConsumeVoiceQuery,
                            onRequestVoiceSearch = onRequestVoiceSearch,
                            onOpenDetails = openDetails,
                            onOpenOnboarding = { showOnboarding = true },
                            onPlayLive = playLiveCallback,
                        )
                    }

                    // Dim scrim behind expanded overlay drawer (only in collapsible mode)
                    if (navLayout != "expanded_sidebar" && isExpanded) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .zIndex(4f)
                                .background(
                                    Brush.horizontalGradient(
                                        0.0f to Color.Black.copy(alpha = 0.65f),
                                        0.38f to Color.Black.copy(alpha = 0.25f),
                                        1.0f to Color.Transparent,
                                    ),
                                ),
                        )
                    }

                    // Pixel-aligned Overlay Side Rail
                    Row(
                        modifier = Modifier
                            .fillMaxHeight()
                            .zIndex(5f)
                            .onFocusChanged { railHasFocus = it.hasFocus },
                    ) {
                        Column(
                            modifier = Modifier
                                .width(railWidth)
                                .fillMaxHeight()
                                .background(Color(0xF50D1019))
                                .padding(vertical = 18.dp, horizontal = 11.dp),
                            horizontalAlignment = Alignment.Start,
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            // Vessel Cargo Ship Logo
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(42.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    modifier = Modifier.size(42.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    TvVesselLogoMark(modifier = Modifier.size(28.dp))
                                }
                                if (isExpanded) {
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Vessel",
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Clip,
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(6.dp))

                            val destinations = TvDestination.entries
                            destinations.forEachIndexed { idx, dest ->
                                val selected = currentDest == dest
                                val req = navFocusRequesters[dest] ?: FocusRequester()
                                val upReq = if (idx > 0) navFocusRequesters[destinations[idx - 1]] else null
                                val downReq = if (idx < destinations.lastIndex) navFocusRequesters[destinations[idx + 1]] else null
                                TvFocusableSurface(
                                    onClick = {
                                        currentDest = dest
                                        focusContentSignal++
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(42.dp)
                                        .focusRequester(req)
                                        .focusProperties {
                                            // Explicit right handoff: DPAD_RIGHT from ANY nav item ALWAYS enters active screen content!
                                            right = contentFocusRequester
                                            if (upReq != null) up = upReq else up = FocusRequester.Cancel
                                            if (downReq != null) down = downReq else down = FocusRequester.Cancel
                                        },
                                    shape = if (isExpanded) RoundedCornerShape(10.dp) else CircleShape,
                                    containerColor = if (selected) palette.accent.copy(alpha = 0.24f) else Color.Transparent,
                                    focusedContainerColor = Color.White,
                                    contentColor = if (selected) Color.White else Color.White.copy(alpha = 0.68f),
                                    focusedContentColor = Color(0xFF0A0C12),
                                    borderColor = Color.Transparent,
                                    focusedBorderColor = Color.White,
                                    focusedScale = 1.04f,
                                    onFocusedChange = { focused ->
                                        // Smoothly preview/switch tab or keep explicit click — switch on focus ONLY if user moves?
                                        // Keep click-to-open + right-to-enter so scrolling rail doesn't cause heavy reloads!
                                        if (focused && currentDest == dest) {
                                            // already active
                                        }
                                    },
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxSize(),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Box(
                                            modifier = Modifier.size(42.dp),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            NavDestIcon(dest, unreadNotifs, size = 20.dp)
                                        }
                                        if (isExpanded) {
                                            Text(
                                                text = VesselI18n.tr(dest.labelKey),
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.padding(end = 10.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .width(1.dp)
                                .background(Color.White.copy(alpha = 0.09f)),
                        )
                    }
                }
            }
        }

        // Overlay: Details Screen
        detailsTarget?.let { target ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFF0A0C12))
                    .focusProperties { canFocus = playbackRequest == null && !showOnboarding },
            ) {
                TvDetailsScreen(
                    repo = repo,
                    pluginId = target.pluginId,
                    nativeId = target.nativeId,
                    onBack = { detailsTarget = null },
                    onPlay = { detail, episode, streamResult, selectedIdx, resumePosMs ->
                        playbackRequest = TvPlaybackRequest(
                            pluginId = target.pluginId,
                            media = detail,
                            episode = episode,
                            episodes = detail.episodes,
                            title = detail.title,
                            subtitle = episode.title?.ifBlank { null }
                                ?: "S%02d • E%02d".format(episode.season, episode.episode),
                            streams = streamResult.streams,
                            initialStreamIndex = selectedIdx,
                            startPositionMs = resumePosMs,
                            isLive = detail.type.equals("live", ignoreCase = true),
                        )
                    },
                )
            }
        }

        // Overlay: Fullscreen TV Player
        playbackRequest?.let { req ->
            TvPlayerScreen(
                repo = repo,
                request = req,
                onSelectEpisode = { nextEp ->
                    scope.launch {
                        val res = runCatching {
                            if (req.media != null) {
                                repo.getStreamsWithLinked(
                                    pluginId = req.pluginId,
                                    nativeId = req.media.nativeId,
                                    episodeId = nextEp.streamId,
                                    season = nextEp.season,
                                    episode = nextEp.episode,
                                    absoluteEpisode = nextEp.absoluteEpisode,
                                    isMovie = req.media.type == "movie",
                                )
                            } else {
                                repo.getStreams(req.pluginId, nextEp.streamId)
                            }
                        }.getOrNull()
                        if (res != null && res.streams.isNotEmpty()) {
                            val idx = if (req.media != null && prefs.playback.rememberLastEpisodeSource) {
                                repo.resolveRememberedEpisodeStreamIndex(req.pluginId, req.media.nativeId, nextEp.streamId, res.streams) ?: 0
                            } else 0
                            playbackRequest = req.copy(
                                episode = nextEp,
                                subtitle = nextEp.title?.ifBlank { null }
                                    ?: "S%02d • E%02d".format(nextEp.season, nextEp.episode),
                                streams = res.streams,
                                initialStreamIndex = idx,
                                startPositionMs = 0L,
                            )
                        } else {
                            repo.notify(VesselI18n.tr("tv.no_streams_found"))
                        }
                    }
                },
                onBack = { playbackRequest = null },
            )
        }

        // Overlay: Onboarding / QR Setup Wizard
        if (showOnboarding) {
            TvOnboardingScreen(
                repo = repo,
                onComplete = { showOnboarding = false },
            )
        }

        // TRUE Android Window Dialog: Domain Permission Prompt with automatic D-Pad focus lock!
        domainPrompts.firstOrNull()?.let { prompt ->
            TvDomainPermissionDialog(
                prompt = prompt,
                onAllowOnce = {
                    scope.launch { repo.respondDomainPrompt(prompt, allow = true, permanent = false) }
                },
                onAllowAlways = {
                    scope.launch { repo.respondDomainPrompt(prompt, allow = true, permanent = true) }
                },
                onDeny = {
                    scope.launch { repo.respondDomainPrompt(prompt, allow = false, permanent = false) }
                },
            )
        }

        // Toast Pill
        AnimatedVisibility(
            visible = toastMessage != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 24.dp),
        ) {
            Surface(
                color = Color(0xEE181C26),
                shape = RoundedCornerShape(999.dp),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
            ) {
                Text(
                    text = toastMessage.orEmpty(),
                    fontSize = 12.sp,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 9.dp),
                )
            }
        }
    }
}

@Composable
private fun NavDestIcon(
    dest: TvDestination,
    unreadNotifs: Int,
    size: Dp,
) {
    Box {
        Icon(
            imageVector = dest.icon,
            contentDescription = VesselI18n.tr(dest.labelKey),
            modifier = Modifier.size(size),
        )
        if (dest == TvDestination.NOTIFICATIONS && unreadNotifs > 0) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(Color(0xFFEF4444)),
            )
        }
    }
}

@Composable
private fun TvDestinationContent(
    dest: TvDestination,
    repo: VesselRepository,
    contentFocusRequester: FocusRequester,
    navFocusRequester: FocusRequester,
    voiceQuery: String?,
    onConsumeVoiceQuery: () -> Unit,
    onRequestVoiceSearch: () -> Unit,
    onOpenDetails: (String, String) -> Unit,
    onOpenOnboarding: () -> Unit,
    onPlayLive: (String, MediaDetail, Episode, StreamResult, List<TvLiveZapChannel>, Int, Int) -> Unit,
) {
    // Direct switch (no AnimatedContent overlapping 2 focus trees at once!)
    when (dest) {
        TvDestination.HOME -> TvHomeScreen(
            repo = repo,
            firstFocusRequester = contentFocusRequester,
            onOpenDetails = onOpenDetails,
            onOpenOnboarding = onOpenOnboarding,
        )

        TvDestination.DISCOVER -> TvDiscoverSearchScreen(
            repo = repo,
            firstFocusRequester = contentFocusRequester,
            voiceQuery = voiceQuery,
            onConsumeVoiceQuery = onConsumeVoiceQuery,
            onRequestVoiceSearch = onRequestVoiceSearch,
            onOpenDetails = onOpenDetails,
        )

        TvDestination.LIBRARY -> TvLibraryScreen(
            repo = repo,
            firstFocusRequester = contentFocusRequester,
            onOpenDetails = onOpenDetails,
        )

        TvDestination.LIVE_TV -> TvLiveTvScreen(
            repo = repo,
            firstFocusRequester = contentFocusRequester,
            onOpenOnboarding = onOpenOnboarding,
            onPlayLive = onPlayLive,
        )

        TvDestination.EXTENSIONS -> TvExtensionsScreen(
            repo = repo,
            firstFocusRequester = contentFocusRequester,
        )

        TvDestination.NOTIFICATIONS -> TvNotificationsScreen(
            repo = repo,
            firstFocusRequester = contentFocusRequester,
            onOpenDetails = onOpenDetails,
        )

        TvDestination.SETTINGS -> TvSettingsScreen(
            repo = repo,
            firstFocusRequester = contentFocusRequester,
            onOpenOnboarding = onOpenOnboarding,
        )
    }
}

@Composable
private fun TvDomainPermissionDialog(
    prompt: DomainPermissionPrompt,
    onAllowOnce: () -> Unit,
    onAllowAlways: () -> Unit,
    onDeny: () -> Unit,
) {
    val firstFocus = remember { FocusRequester() }
    LaunchedEffect(prompt.requestId, prompt.domain) {
        delay(60)
        runCatching { firstFocus.requestFocus() }
    }

    TvModalDialog(
        onDismissRequest = onDeny,
        maxWidth = 500.dp,
    ) {
        Text(
            text = VesselI18n.tr("domain.title"),
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White,
        )
        Text(
            text = VesselI18n.trf("domain.desc", "plugin" to prompt.pluginId),
            fontSize = 13.sp,
            color = Color.White.copy(alpha = 0.78f),
        )
        Surface(
            color = Color.White.copy(alpha = 0.08f),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = prompt.domain,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = LocalVesselPalette.current.accent,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            )
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(top = 4.dp),
        ) {
            TvPrimaryButton(
                label = VesselI18n.tr("domain.allow_always"),
                modifier = Modifier.focusRequester(firstFocus),
                onClick = onAllowAlways,
            )
            TvSecondaryButton(
                label = VesselI18n.tr("domain.allow_once"),
                onClick = onAllowOnce,
            )
            TvSecondaryButton(
                label = VesselI18n.tr("domain.deny"),
                onClick = onDeny,
            )
        }
    }
}
