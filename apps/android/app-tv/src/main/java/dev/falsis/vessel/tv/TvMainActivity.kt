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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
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
import dev.falsis.vessel.ui.theme.LocalVesselPalette
import dev.falsis.vessel.data.DomainPermissionPrompt
import dev.falsis.vessel.data.VesselRepository
import dev.falsis.vessel.tv.ui.TvDetailsScreen
import dev.falsis.vessel.tv.ui.TvDiscoverSearchScreen
import dev.falsis.vessel.tv.ui.TvExtensionsScreen
import dev.falsis.vessel.tv.ui.TvHomeScreen
import dev.falsis.vessel.tv.ui.TvLibraryScreen
import dev.falsis.vessel.tv.ui.TvLiveTvScreen
import dev.falsis.vessel.tv.ui.TvOnboardingScreen
import dev.falsis.vessel.tv.ui.TvPlaybackRequest
import dev.falsis.vessel.tv.ui.TvPlayerScreen
import dev.falsis.vessel.tv.ui.TvPrimaryButton
import dev.falsis.vessel.tv.ui.TvSecondaryButton
import dev.falsis.vessel.tv.ui.TvSettingsScreen
import dev.falsis.vessel.ui.i18n.VesselI18n
import dev.falsis.vessel.ui.theme.VesselTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

private enum class TvDestination(
    val labelKey: String,
    val fallback: String,
    val icon: ImageVector,
) {
    HOME("nav.home", "Home", Icons.Rounded.Home),
    DISCOVER("nav.discover", "Discover & Search", Icons.Rounded.Explore),
    LIBRARY("nav.library", "Library", Icons.Rounded.Bookmarks),
    LIVE_TV("nav.live_tv", "Live TV", Icons.Rounded.LiveTv),
    EXTENSIONS("nav.extensions", "Extensions", Icons.Rounded.Extension),
    SETTINGS("nav.settings", "Settings", Icons.Rounded.Settings),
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
                        when {
                            !isReady -> TvSplashScreen()
                            initError != null -> TvInitErrorScreen(error = initError!!)
                            else -> TvAppShell(
                                repo = repo,
                                voiceQuery = voiceQuery,
                                onConsumeVoiceQuery = { voiceQueryFlow.value = null },
                                onRequestVoiceSearch = { launchVoiceSearch() },
                            )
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
                putExtra(RecognizerIntent.EXTRA_PROMPT, VesselI18n.tr("search.voicePrompt", "Speak to search"))
            }
            voiceSearchLauncher.launch(intent)
        }
    }
}

@Composable
private fun TvSplashScreen() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0A0C12)),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            Text(
                text = "VESSEL",
                style = MaterialTheme.typography.displayMedium,
                fontWeight = FontWeight.Black,
                color = Color.White,
            )
            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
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
    val scheme = MaterialTheme.colorScheme
    val palette = LocalVesselPalette.current
    val prefs by repo.uiPreferences.collectAsState()
    val domainPrompts by repo.domainPrompts.collectAsState()

    var currentDest by remember { mutableStateOf(TvDestination.HOME) }
    var detailsTarget by remember { mutableStateOf<TvDetailsTarget?>(null) }
    var playbackRequest by remember { mutableStateOf<TvPlaybackRequest?>(null) }
    var showOnboarding by remember { mutableStateOf(false) }
    var toastMessage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(repo) {
        repo.toasts.collect { msg ->
            toastMessage = msg
            delay(3200L)
            if (toastMessage == msg) toastMessage = null
        }
    }

    // Handle Back key cleanly for overlays
    BackHandler(enabled = playbackRequest != null || detailsTarget != null || showOnboarding) {
        when {
            playbackRequest != null -> playbackRequest = null
            detailsTarget != null -> detailsTarget = null
            showOnboarding -> showOnboarding = false
        }
    }

    val openDetails: (String, String) -> Unit = { pluginId, nativeId ->
        detailsTarget = TvDetailsTarget(pluginId = pluginId, nativeId = nativeId)
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // Main Navigation Shell
        val navLayout = prefs.shell.tvNavLayout
        if (navLayout == "top_navbar") {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 44.dp, vertical = 18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(24.dp),
                ) {
                    Text(
                        text = "VESSEL",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Black,
                        color = scheme.primary,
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
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(
                                        imageVector = dest.icon,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    androidx.tv.material3.Text(
                                        text = VesselI18n.tr(dest.labelKey, dest.fallback),
                                        style = MaterialTheme.typography.labelLarge,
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
                        onPlayLive = { pluginId, detail, episode, streams ->
                            playbackRequest = TvPlaybackRequest(
                                pluginId = pluginId,
                                media = detail,
                                episode = episode,
                                title = detail.title,
                                subtitle = episode.title,
                                streams = streams.streams,
                                isLive = true,
                            )
                        },
                    )
                }
            }
        } else {
            val drawerState = rememberDrawerState(
                initialValue = if (navLayout == "expanded_sidebar") DrawerValue.Open else DrawerValue.Closed,
            )
            NavigationDrawer(
                drawerState = drawerState,
                drawerContent = { drawerValue ->
                    Row(modifier = Modifier.fillMaxHeight()) {
                        Column(
                            modifier = Modifier
                                .fillMaxHeight()
                                .background(Color(0xFF0D1019))
                                .padding(horizontal = 12.dp, vertical = 28.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            if (drawerValue == DrawerValue.Open) {
                                Text(
                                    text = "VESSEL TV",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Black,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                )
                            } else {
                                Spacer(modifier = Modifier.height(36.dp))
                            }
                            TvDestination.entries.forEach { dest ->
                                NavigationDrawerItem(
                                    selected = currentDest == dest,
                                    onClick = {
                                        currentDest = dest
                                        if (navLayout != "expanded_sidebar") {
                                            drawerState.setValue(DrawerValue.Closed)
                                        }
                                    },
                                    leadingContent = {
                                        Icon(
                                            imageVector = dest.icon,
                                            contentDescription = VesselI18n.tr(dest.labelKey, dest.fallback),
                                            modifier = Modifier.size(22.dp),
                                        )
                                    },
                                    colors = NavigationDrawerItemDefaults.colors(
                                        containerColor = Color.Transparent,
                                        contentColor = Color.White.copy(alpha = 0.68f),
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
                    onPlayLive = { pluginId, detail, episode, streams ->
                        playbackRequest = TvPlaybackRequest(
                            pluginId = pluginId,
                            media = detail,
                            episode = episode,
                            title = detail.title,
                            subtitle = episode.title,
                            streams = streams.streams,
                            isLive = true,
                        )
                    },
                )
            }
        }

        // Overlay: Details Screen
        detailsTarget?.let { target ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFF0A0C12)),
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
                            repo.notify("No streams found for episode ${nextEp.episode}")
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

        // Overlay: Domain Permission Prompt (TV D-Pad friendly)
        domainPrompts.firstOrNull()?.let { prompt ->
            TvDomainPermissionOverlay(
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
                .padding(bottom = 32.dp),
        ) {
            Surface(
                color = Color(0xEE181C26),
                shape = RoundedCornerShape(999.dp),
            ) {
                Text(
                    text = toastMessage.orEmpty(),
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp),
                )
            }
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
    onPlayLive: (String, dev.falsis.vessel.data.MediaDetail, dev.falsis.vessel.data.Episode, dev.falsis.vessel.data.StreamResult) -> Unit,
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
                onPlayLive = onPlayLive,
            )

            TvDestination.EXTENSIONS -> TvExtensionsScreen(
                repo = repo,
            )

            TvDestination.SETTINGS -> TvSettingsScreen(
                repo = repo,
                onOpenOnboarding = onOpenOnboarding,
            )
        }
    }
}

@Composable
private fun TvDomainPermissionOverlay(
    prompt: DomainPermissionPrompt,
    onAllowOnce: () -> Unit,
    onAllowAlways: () -> Unit,
    onDeny: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.78f)),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            color = Color(0xFF151822),
            shape = RoundedCornerShape(22.dp),
            modifier = Modifier.width(560.dp),
        ) {
            Column(
                modifier = Modifier.padding(28.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Text(
                    text = VesselI18n.tr("domain.permissionTitle", "Domain Access Request"),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                )
                Text(
                    text = "${prompt.pluginId} wants to connect to:\n${prompt.domain}",
                    style = MaterialTheme.typography.bodyLarge,
                    color = Color.White.copy(alpha = 0.85f),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    TvPrimaryButton(
                        label = VesselI18n.tr("domain.allowAlways", "Always Allow"),
                        onClick = onAllowAlways,
                    )
                    TvSecondaryButton(
                        label = VesselI18n.tr("domain.allowOnce", "Allow Once"),
                        onClick = onAllowOnce,
                    )
                    TvSecondaryButton(
                        label = VesselI18n.tr("domain.deny", "Deny"),
                        onClick = onDeny,
                    )
                }
            }
        }
    }
}
