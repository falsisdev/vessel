package dev.falsis.vessel.tv

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.speech.RecognizerIntent
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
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
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.DrawerValue
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme as TvMaterialTheme
import androidx.tv.material3.NavigationDrawer
import androidx.tv.material3.NavigationDrawerItem
import androidx.tv.material3.NavigationDrawerItemDefaults
import androidx.tv.material3.Tab
import androidx.tv.material3.TabDefaults
import androidx.tv.material3.TabRow
import androidx.tv.material3.darkColorScheme as tvDarkColorScheme
import androidx.tv.material3.rememberDrawerState
import dev.falsis.vessel.data.DomainPermissionPrompt
import dev.falsis.vessel.data.Episode
import dev.falsis.vessel.data.MediaDetail
import dev.falsis.vessel.data.StreamResult
import dev.falsis.vessel.data.VesselRepository
import dev.falsis.vessel.tv.ui.TvDetailsScreen
import dev.falsis.vessel.tv.ui.TvDiscoverSearchScreen
import dev.falsis.vessel.tv.ui.TvExtensionsScreen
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
    val fallback: String,
    val icon: ImageVector,
) {
    HOME("home", "nav.home", "Ana Sayfa", Icons.Rounded.Home),
    DISCOVER("discover", "nav.discover", "Keşfet", Icons.Rounded.Explore),
    LIBRARY("library", "nav.library", "Kütüphane", Icons.Rounded.Bookmarks),
    LIVE_TV("live_tv", "nav.live_tv", "Canlı TV", Icons.Rounded.LiveTv),
    EXTENSIONS("extensions", "nav.extensions", "Eklentiler", Icons.Rounded.Extension),
    NOTIFICATIONS("notifications", "notifications.title", "Bildirimler", Icons.Rounded.Notifications),
    SETTINGS("settings", "nav.settings", "Ayarlar", Icons.Rounded.Settings),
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
                        Box(modifier = Modifier.fillMaxSize()) {
                            when {
                                initError != null -> TvInitErrorScreen(error = initError!!)
                                isReady -> TvAppShell(
                                    repo = repo,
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

    private fun launchVoiceSearch() {
        runCatching {
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_PROMPT, VesselI18n.tr("search.voicePrompt", "Aramak için konuşun"))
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
                text = "Vessel TV Initialization Error",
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

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun TvAppShell(
    repo: VesselRepository,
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

    val hasFullOverlay = playbackRequest != null || detailsTarget != null || showOnboarding

    BackHandler(enabled = hasFullOverlay) {
        when {
            playbackRequest != null -> playbackRequest = null
            detailsTarget != null -> detailsTarget = null
            showOnboarding -> showOnboarding = false
        }
    }

    val openDetails: (String, String) -> Unit = { pluginId, nativeId ->
        detailsTarget = TvDetailsTarget(pluginId = pluginId, nativeId = nativeId)
    }

    val playLiveCallback: (String, MediaDetail, Episode, StreamResult, List<TvLiveZapChannel>, Int) -> Unit =
        { pluginId, detail, episode, streams, zapList, zapIdx ->
            playbackRequest = TvPlaybackRequest(
                pluginId = pluginId,
                media = detail,
                episode = episode,
                title = detail.title,
                subtitle = episode.title,
                streams = streams.streams,
                isLive = true,
                liveChannels = zapList,
                initialLiveIndex = zapIdx,
            )
        }

    Box(modifier = Modifier.fillMaxSize()) {
        // Main Navigation Shell — disabled from D-Pad focus while a fullscreen overlay is open
        Box(
            modifier = Modifier
                .fillMaxSize()
                .focusProperties { canFocus = !hasFullOverlay },
        ) {
            val navLayout = prefs.shell.tvNavLayout
            when (navLayout) {
                "top_navbar" -> {
                    Column(modifier = Modifier.fillMaxSize()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Color(0xFF0D1019))
                                .padding(horizontal = 28.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(18.dp),
                        ) {
                            Text(
                                text = "VESSEL",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Black,
                                letterSpacing = 1.5.sp,
                                color = palette.accent,
                            )
                            TabRow(
                                selectedTabIndex = TvDestination.entries.indexOf(currentDest),
                            ) {
                                TvDestination.entries.forEach { dest ->
                                    Tab(
                                        selected = dest == currentDest,
                                        onFocus = { currentDest = dest },
                                        onClick = { currentDest = dest },
                                        colors = TabDefaults.pillIndicatorTabColors(
                                            contentColor = Color.White.copy(alpha = 0.72f),
                                            selectedContentColor = Color.White,
                                            focusedContentColor = Color(0xFF0A0C12),
                                            focusedSelectedContentColor = Color(0xFF0A0C12),
                                        ),
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            NavDestIcon(dest, unreadNotifs, size = 16.dp)
                                            androidx.tv.material3.Text(
                                                text = VesselI18n.tr(dest.labelKey, dest.fallback),
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.SemiBold,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        Box(modifier = Modifier.weight(1f)) {
                            TvDestinationContent(
                                dest = currentDest,
                                repo = repo,
                                voiceQuery = voiceQuery,
                                onConsumeVoiceQuery = onConsumeVoiceQuery,
                                onRequestVoiceSearch = onRequestVoiceSearch,
                                onOpenDetails = openDetails,
                                onOpenOnboarding = { showOnboarding = true },
                                onPlayLive = playLiveCallback,
                            )
                        }
                    }
                }

                "pinned_rail" -> {
                    // Fixed closed icon-only rail (never expands on focus — maximum screen space!)
                    Row(modifier = Modifier.fillMaxSize()) {
                        Column(
                            modifier = Modifier
                                .width(58.dp)
                                .fillMaxHeight()
                                .background(Color(0xFF0D1019))
                                .padding(vertical = 18.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = "V",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Black,
                                color = palette.accent,
                                modifier = Modifier.padding(bottom = 8.dp),
                            )
                            TvDestination.entries.forEach { dest ->
                                val selected = currentDest == dest
                                androidx.tv.material3.Surface(
                                    onClick = { currentDest = dest },
                                    modifier = Modifier.size(40.dp),
                                    shape = ClickableSurfaceDefaults.shape(CircleShape),
                                    colors = ClickableSurfaceDefaults.colors(
                                        containerColor = if (selected) palette.accent.copy(alpha = 0.25f) else Color.Transparent,
                                        contentColor = if (selected) Color.White else Color.White.copy(alpha = 0.65f),
                                        focusedContainerColor = Color.White,
                                        focusedContentColor = Color(0xFF0A0C12),
                                    ),
                                    border = ClickableSurfaceDefaults.border(
                                        focusedBorder = Border(BorderStroke(2.dp, Color.White), shape = CircleShape),
                                    ),
                                    scale = ClickableSurfaceDefaults.scale(focusedScale = 1.08f),
                                ) {
                                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                        NavDestIcon(dest, unreadNotifs, size = 19.dp)
                                    }
                                }
                            }
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .width(1.dp)
                                .background(Color.White.copy(alpha = 0.08f)),
                        )
                        Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                            TvDestinationContent(
                                dest = currentDest,
                                repo = repo,
                                voiceQuery = voiceQuery,
                                onConsumeVoiceQuery = onConsumeVoiceQuery,
                                onRequestVoiceSearch = onRequestVoiceSearch,
                                onOpenDetails = openDetails,
                                onOpenOnboarding = { showOnboarding = true },
                                onPlayLive = playLiveCallback,
                            )
                        }
                    }
                }

                "expanded_sidebar" -> {
                    // Always-open slim labeled sidebar
                    Row(modifier = Modifier.fillMaxSize()) {
                        Column(
                            modifier = Modifier
                                .width(178.dp)
                                .fillMaxHeight()
                                .background(Color(0xFF0D1019))
                                .padding(horizontal = 10.dp, vertical = 18.dp),
                            verticalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Text(
                                text = "VESSEL TV",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Black,
                                letterSpacing = 1.2.sp,
                                color = palette.accent,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            )
                            TvDestination.entries.forEach { dest ->
                                val selected = currentDest == dest
                                androidx.tv.material3.Surface(
                                    onClick = { currentDest = dest },
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(10.dp)),
                                    colors = ClickableSurfaceDefaults.colors(
                                        containerColor = if (selected) palette.accent.copy(alpha = 0.24f) else Color.Transparent,
                                        contentColor = if (selected) Color.White else Color.White.copy(alpha = 0.72f),
                                        focusedContainerColor = Color.White,
                                        focusedContentColor = Color(0xFF0A0C12),
                                    ),
                                    scale = ClickableSurfaceDefaults.scale(focusedScale = 1.03f),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        NavDestIcon(dest, unreadNotifs, size = 18.dp)
                                        androidx.tv.material3.Text(
                                            text = VesselI18n.tr(dest.labelKey, dest.fallback),
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .width(1.dp)
                                .background(Color.White.copy(alpha = 0.08f)),
                        )
                        Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                            TvDestinationContent(
                                dest = currentDest,
                                repo = repo,
                                voiceQuery = voiceQuery,
                                onConsumeVoiceQuery = onConsumeVoiceQuery,
                                onRequestVoiceSearch = onRequestVoiceSearch,
                                onOpenDetails = openDetails,
                                onOpenOnboarding = { showOnboarding = true },
                                onPlayLive = playLiveCallback,
                            )
                        }
                    }
                }

                else -> {
                    // Default: Collapsible Left Drawer (expands when focused, collapses to icon rail)
                    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
                    NavigationDrawer(
                        drawerState = drawerState,
                        drawerContent = { drawerValue ->
                            Row(modifier = Modifier.fillMaxHeight()) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxHeight()
                                        .background(Color(0xFF0D1019))
                                        .padding(horizontal = 8.dp, vertical = 18.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    if (drawerValue == DrawerValue.Open) {
                                        Text(
                                            text = "VESSEL TV",
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Black,
                                            letterSpacing = 1.2.sp,
                                            color = palette.accent,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                        )
                                    } else {
                                        Box(
                                            modifier = Modifier
                                                .size(40.dp)
                                                .padding(bottom = 4.dp),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Text(
                                                text = "V",
                                                fontSize = 16.sp,
                                                fontWeight = FontWeight.Black,
                                                color = palette.accent,
                                            )
                                        }
                                    }
                                    TvDestination.entries.forEach { dest ->
                                        NavigationDrawerItem(
                                            selected = currentDest == dest,
                                            onClick = {
                                                currentDest = dest
                                                drawerState.setValue(DrawerValue.Closed)
                                            },
                                            leadingContent = {
                                                NavDestIcon(dest, unreadNotifs, size = 19.dp)
                                            },
                                            colors = NavigationDrawerItemDefaults.colors(
                                                containerColor = Color.Transparent,
                                                contentColor = Color.White.copy(alpha = 0.70f),
                                                selectedContainerColor = palette.accent.copy(alpha = 0.24f),
                                                selectedContentColor = Color.White,
                                                focusedContainerColor = Color.White,
                                                focusedContentColor = Color(0xFF0A0C12),
                                                focusedSelectedContainerColor = Color.White,
                                                focusedSelectedContentColor = Color(0xFF0A0C12),
                                            ),
                                        ) {
                                            androidx.tv.material3.Text(
                                                text = VesselI18n.tr(dest.labelKey, dest.fallback),
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                }
                                Box(
                                    modifier = Modifier
                                        .fillMaxHeight()
                                        .width(1.dp)
                                        .background(Color.White.copy(alpha = 0.08f)),
                                )
                            }
                        },
                    ) {
                        TvDestinationContent(
                            dest = currentDest,
                            repo = repo,
                            voiceQuery = voiceQuery,
                            onConsumeVoiceQuery = onConsumeVoiceQuery,
                            onRequestVoiceSearch = onRequestVoiceSearch,
                            onOpenDetails = openDetails,
                            onOpenOnboarding = { showOnboarding = true },
                            onPlayLive = playLiveCallback,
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
                    onPlay = { detail, episode, streamResult ->
                        playbackRequest = TvPlaybackRequest(
                            pluginId = target.pluginId,
                            media = detail,
                            episode = episode,
                            episodes = detail.episodes,
                            title = detail.title,
                            subtitle = episode.title?.ifBlank { null }
                                ?: "S${episode.season} • E${episode.episode}",
                            streams = streamResult.streams,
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
                        val res = runCatching { repo.getStreams(req.pluginId, nextEp.streamId) }.getOrNull()
                        if (res != null && res.streams.isNotEmpty()) {
                            playbackRequest = req.copy(
                                episode = nextEp,
                                subtitle = nextEp.title?.ifBlank { null }
                                    ?: "S${nextEp.season} • E${nextEp.episode}",
                                streams = res.streams,
                                startPositionSec = 0L,
                            )
                        } else {
                            repo.notify("Bölüm ${nextEp.episode} için akış bulunamadı")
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

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun NavDestIcon(
    dest: TvDestination,
    unreadNotifs: Int,
    size: androidx.compose.ui.unit.Dp,
) {
    Box {
        Icon(
            imageVector = dest.icon,
            contentDescription = VesselI18n.tr(dest.labelKey, dest.fallback),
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
    voiceQuery: String?,
    onConsumeVoiceQuery: () -> Unit,
    onRequestVoiceSearch: () -> Unit,
    onOpenDetails: (String, String) -> Unit,
    onOpenOnboarding: () -> Unit,
    onPlayLive: (String, MediaDetail, Episode, StreamResult, List<TvLiveZapChannel>, Int) -> Unit,
) {
    AnimatedContent(
        targetState = dest,
        transitionSpec = { fadeIn() togetherWith fadeOut() },
        label = "tv_destination",
    ) { target ->
        when (target) {
            TvDestination.HOME -> TvHomeScreen(
                repo = repo,
                onOpenDetails = onOpenDetails,
                onOpenOnboarding = onOpenOnboarding,
            )

            TvDestination.DISCOVER -> TvDiscoverSearchScreen(
                repo = repo,
                voiceQuery = voiceQuery,
                onConsumeVoiceQuery = onConsumeVoiceQuery,
                onRequestVoiceSearch = onRequestVoiceSearch,
                onOpenDetails = onOpenDetails,
            )

            TvDestination.LIBRARY -> TvLibraryScreen(
                repo = repo,
                onOpenDetails = onOpenDetails,
            )

            TvDestination.LIVE_TV -> TvLiveTvScreen(
                repo = repo,
                onOpenOnboarding = onOpenOnboarding,
                onPlayLive = onPlayLive,
            )

            TvDestination.EXTENSIONS -> TvExtensionsScreen(
                repo = repo,
            )

            TvDestination.NOTIFICATIONS -> TvNotificationsScreen(
                repo = repo,
                onOpenDetails = onOpenDetails,
            )

            TvDestination.SETTINGS -> TvSettingsScreen(
                repo = repo,
                onOpenOnboarding = onOpenOnboarding,
            )
        }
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
            text = VesselI18n.tr("domain.title", "Alan Adı Erişim İsteği"),
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White,
        )
        Text(
            text = "${prompt.pluginId} eklentisi şu alan adına bağlanmak istiyor:",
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
                label = VesselI18n.tr("domain.allow_always", "Her Zaman İzin Ver"),
                modifier = Modifier.focusRequester(firstFocus),
                onClick = onAllowAlways,
            )
            TvSecondaryButton(
                label = VesselI18n.tr("domain.allow_once", "Bir Kez İzin Ver"),
                onClick = onAllowOnce,
            )
            TvSecondaryButton(
                label = VesselI18n.tr("domain.deny", "Reddet"),
                onClick = onDeny,
            )
        }
    }
}
