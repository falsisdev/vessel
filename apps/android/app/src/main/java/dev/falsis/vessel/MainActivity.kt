package dev.falsis.vessel

import android.app.PictureInPictureParams
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import android.util.Rational
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.lifecycleScope
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmarks
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.runtime.mutableFloatStateOf
import kotlin.math.roundToInt
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RssFeed
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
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
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import dev.falsis.vessel.data.Episode
import dev.falsis.vessel.data.MediaDetail
import dev.falsis.vessel.data.StreamCandidate
import dev.falsis.vessel.data.StreamResult
import dev.falsis.vessel.data.VesselRepository
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.FlowRow
import dev.falsis.vessel.ui.components.DomainPromptDialog
import dev.falsis.vessel.ui.components.VesselButton
import dev.falsis.vessel.ui.components.VesselFilterChip
import dev.falsis.vessel.ui.components.VesselOutlinedButton
import dev.falsis.vessel.ui.components.VesselSplashOverlay
import dev.falsis.vessel.ui.components.VesselTextButton
import dev.falsis.vessel.ui.components.rememberSafeCoroutineScope
import dev.falsis.vessel.ui.components.rememberSafeFocusRequester
import dev.falsis.vessel.ui.components.safeFocusRequester
import dev.falsis.vessel.ui.components.vesselFocusBorder
import dev.falsis.vessel.ui.i18n.VesselI18n
import dev.falsis.vessel.ui.theme.LocalIsTvDevice
import dev.falsis.vessel.ui.screens.DetailsScreen
import dev.falsis.vessel.ui.screens.DownloadsScreen
import dev.falsis.vessel.ui.screens.ExtensionsScreen
import dev.falsis.vessel.ui.theme.toPalette
import dev.falsis.vessel.ui.screens.HomeScreen
import dev.falsis.vessel.ui.screens.LibraryScreen
import dev.falsis.vessel.ui.screens.LiveTvScreen
import dev.falsis.vessel.ui.screens.LiveTvSessionState
import dev.falsis.vessel.ui.screens.PlayerScreen
import dev.falsis.vessel.ui.screens.SearchScreen
import dev.falsis.vessel.ui.screens.SearchSessionState
import dev.falsis.vessel.ui.screens.SettingsScreen
import dev.falsis.vessel.ui.screens.SettingsSubPageScreen
import dev.falsis.vessel.ui.screens.SettingsSubSection
import dev.falsis.vessel.ui.theme.LocalIsTvLayout
import dev.falsis.vessel.ui.theme.LocalFloatingTopBarActive
import dev.falsis.vessel.ui.theme.LocalTopBarEnabled
import dev.falsis.vessel.ui.theme.LocalVesselFloatingNavInset
import dev.falsis.vessel.ui.theme.LocalVesselNestedScroll
import dev.falsis.vessel.ui.theme.LocalVesselPalette
import dev.falsis.vessel.ui.theme.VesselTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

enum class TopTab(val key: String, val icon: ImageVector) {
    HOME("nav.home", Icons.Default.Home),
    DISCOVER("nav.discover", Icons.Default.Explore),
    SEARCH("nav.search", Icons.Default.Search),
    LIBRARY("nav.library", Icons.Default.Bookmarks),
    LIVE_TV("nav.live_tv", Icons.Default.LiveTv),
    SETTINGS("nav.settings", Icons.Default.Settings),
}

sealed interface OverlayRoute {
    data object Downloads : OverlayRoute
    data class Extensions(val initialSource: String? = null) : OverlayRoute
    data class SettingsSubPage(val section: SettingsSubSection) : OverlayRoute
    data class Details(val pluginId: String, val nativeId: String) : OverlayRoute
    data class Player(
        val pluginId: String,
        val nativeId: String,
        val detail: MediaDetail,
        val episode: Episode,
        val streamResult: StreamResult? = null,
        val streamIndex: Int = 0,
        val positionMs: Long = 0L,
        val channelStreams: Map<String, List<StreamCandidate>> = emptyMap(),
    ) : OverlayRoute
}

class MainActivity : ComponentActivity() {
    private var deepLinkSource by mutableStateOf<String?>(null)
    private var pendingOpenDownloads by mutableStateOf(false)
    private var pendingOpenDetails by mutableStateOf<Pair<String, String>?>(null)
    private var pendingPlayDownloadId by mutableStateOf<String?>(null)
    private var playerActiveForPip by mutableStateOf(false)
    private var inPipMode by mutableStateOf(false)

    private val notificationPermissionLauncher =
        registerForActivityResult(androidx.activity.result.contract.ActivityResultContracts.RequestPermission()) { _ -> }

    private fun maybeRequestNotificationPermission() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        val granted = androidx.core.content.ContextCompat.checkSelfPermission(
            this,
            android.Manifest.permission.POST_NOTIFICATIONS,
        ) == PackageManager.PERMISSION_GRANTED
        if (!granted) {
            runCatching {
                notificationPermissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    private fun tryEnterPipMode() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O || !playerActiveForPip) return
        if (!VesselRepository.get(applicationContext).uiPreferences.value.playback.autoPipEnabled) return
        if (!packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)) return
        runCatching {
            val params = PictureInPictureParams.Builder()
                .setAspectRatio(Rational(16, 9))
                .build()
            enterPictureInPictureMode(params)
        }
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        tryEnterPipMode()
    }

    @Deprecated("Deprecated in Java")
    override fun onPictureInPictureModeChanged(isInPictureInPictureMode: Boolean) {
        @Suppress("DEPRECATION")
        super.onPictureInPictureModeChanged(isInPictureInPictureMode)
        inPipMode = isInPictureInPictureMode
    }

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: Configuration,
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        inPipMode = isInPictureInPictureMode
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            window.attributes = window.attributes.apply {
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
        handleIntent(intent)

        val repo = VesselRepository.get(this)
        lifecycleScope.launch {
            repo.notificationPermissionRequests.collect {
                maybeRequestNotificationPermission()
            }
        }
        setContent {
            VesselAndroidApp(
                repo = repo,
                deepLinkSource = deepLinkSource,
                onClearDeepLink = { deepLinkSource = null },
                pendingOpenDownloads = pendingOpenDownloads,
                onClearOpenDownloads = { pendingOpenDownloads = false },
                pendingOpenDetails = pendingOpenDetails,
                onClearOpenDetails = { pendingOpenDetails = null },
                pendingPlayDownloadId = pendingPlayDownloadId,
                onClearPlayDownloadId = { pendingPlayDownloadId = null },
                isInPipMode = inPipMode,
                onEnterPipMode = ::tryEnterPipMode,
                onPlayerActiveChanged = { playerActiveForPip = it },
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        if (intent != null) {
            if (intent.getBooleanExtra(dev.falsis.vessel.service.DownloadForegroundService.EXTRA_OPEN_DOWNLOADS, false)) {
                pendingOpenDownloads = true
            }
            val dPlugin = intent.getStringExtra(dev.falsis.vessel.service.DownloadForegroundService.EXTRA_OPEN_DETAILS_PLUGIN)
            val dNative = intent.getStringExtra(dev.falsis.vessel.service.DownloadForegroundService.EXTRA_OPEN_DETAILS_NATIVE)
            if (!dPlugin.isNullOrBlank() && !dNative.isNullOrBlank()) {
                pendingOpenDetails = dPlugin to dNative
            }
            val playId = intent.getStringExtra(dev.falsis.vessel.service.DownloadForegroundService.EXTRA_PLAY_DOWNLOAD_ID)
            if (!playId.isNullOrBlank()) {
                pendingPlayDownloadId = playId
            }
        }
        val uri = intent?.data ?: return
        if (uri.scheme.equals("stremio", ignoreCase = true)) {
            deepLinkSource = uri.toString()
        } else if (uri.scheme == "vessel" && uri.host == "install") {
            deepLinkSource = uri.getQueryParameter("src") ?: uri.toString()
        } else if (uri.scheme == "vessel" && uri.host == "pair") {
            val pin = uri.getQueryParameter("pin").orEmpty().trim()
            if (pin.length == 6 && pin.all { it.isDigit() }) {
                lifecycleScope.launch {
                    val repo = VesselRepository.get(this@MainActivity)
                    runCatching { repo.vesselCloudApprovePairing(pin) }
                        .onSuccess { repo.notify(VesselI18n.tr("sync.vessel_cloud_pin_approved")) }
                        .onFailure { err -> repo.notifyError(err, "Vessel Cloud pairing failed") }
                }
            }
        } else if (uri.scheme == "vessel" && uri.host == "oauth") {
            val rawUri = uri.toString()
            lifecycleScope.launch {
                val repo = VesselRepository.get(this@MainActivity)
                runCatching { repo.completeOAuthCallbackUri(rawUri) }
                    .onSuccess { ok ->
                        if (ok) {
                            repo.notify(VesselI18n.tr("sync.oauth_success"))
                        }
                    }
                    .onFailure { err ->
                        repo.notifyError(err, "OAuth authorization failed")
                    }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun VesselAndroidApp(
    repo: VesselRepository,
    deepLinkSource: String?,
    onClearDeepLink: () -> Unit,
    pendingOpenDownloads: Boolean = false,
    onClearOpenDownloads: () -> Unit = {},
    pendingOpenDetails: Pair<String, String>? = null,
    onClearOpenDetails: () -> Unit = {},
    pendingPlayDownloadId: String? = null,
    onClearPlayDownloadId: () -> Unit = {},
    isInPipMode: Boolean = false,
    onEnterPipMode: () -> Unit = {},
    onPlayerActiveChanged: (Boolean) -> Unit = {},
) {
    val scope = rememberSafeCoroutineScope(repo)
    val uriHandler = LocalUriHandler.current
    val theme by repo.activeTheme.collectAsState()
    val locale by repo.locale.collectAsState()
    val studioState by repo.studioState.collectAsState()
    val prompts by repo.domainPrompts.collectAsState()
    val prefs by repo.uiPreferences.collectAsState()
    val isReady by repo.isReady.collectAsState()
    val onboardingDone by repo.onboardingDone.collectAsState()
    var onboardingStep by remember { mutableIntStateOf(1) }
    val initError by repo.initError.collectAsState()
    val autoCheckUpdates by repo.autoCheckUpdates.collectAsState()
    val showUpdateDialog by repo.showUpdateDialog.collectAsState()
    val updateInfo by repo.updateInfo.collectAsState()
    val downloadingUpdate by repo.downloadingUpdate.collectAsState()
    val updatePercent by repo.updateDownloadPercent.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(isReady, autoCheckUpdates) {
        if (isReady && autoCheckUpdates && repo.updateInfo.value == null) {
            delay(1800)
            repo.checkForAppUpdates(silent = true)
        }
    }

    var selectedTab by remember { mutableIntStateOf(0) }
    val lastVisitedTab by repo.lastVisitedTab.collectAsState()
    var startupTabApplied by remember { mutableStateOf(false) }
    val homeHeroEntryFocus = rememberSafeFocusRequester()
    val tabStateHolder = androidx.compose.runtime.saveable.rememberSaveableStateHolder()
    var overlayStack by remember { mutableStateOf<List<OverlayRoute>>(emptyList()) }

    val isTvDevice = LocalIsTvDevice.current
    val isHardwareTablet = LocalConfiguration.current.smallestScreenWidthDp >= 600
    val tvLayoutActive = when (prefs.shell.androidDeviceMode) {
        "tv", "tablet" -> true
        "phone" -> false
        else -> isTvDevice || isHardwareTablet
    }
    LaunchedEffect(isReady, tvLayoutActive) {
        if (isReady && !startupTabApplied) {
            startupTabApplied = true
            val targetKey = when (prefs.shell.startTab) {
                "last_visited" -> lastVisitedTab
                else -> prefs.shell.startTab
            }
            val targetTab = when (targetKey) {
                "discover" -> if (tvLayoutActive) TopTab.SEARCH else TopTab.DISCOVER
                "search" -> TopTab.SEARCH
                "library" -> TopTab.LIBRARY
                "live_tv", "iptv" -> TopTab.LIVE_TV
                else -> TopTab.HOME
            }
            selectedTab = targetTab.ordinal
        } else if (tvLayoutActive && selectedTab == TopTab.DISCOVER.ordinal) {
            selectedTab = TopTab.SEARCH.ordinal
        }
    }

    LaunchedEffect(selectedTab, startupTabApplied, isReady) {
        if (!startupTabApplied) return@LaunchedEffect
        val key = when (TopTab.entries.getOrNull(selectedTab)) {
            TopTab.HOME -> "home"
            TopTab.DISCOVER -> "discover"
            TopTab.SEARCH -> "search"
            TopTab.LIBRARY -> "library"
            TopTab.LIVE_TV -> "live_tv"
            TopTab.SETTINGS -> "settings"
            else -> null
        }
        if (key != null) {
            if (key != "settings") repo.setLastVisitedTab(key)
            if (isReady) {
                repo.evaluateStudioAutomations("screen_enter", screen = key)
            }
        }
    }

    LaunchedEffect(isReady) {
        if (isReady) {
            repo.evaluateStudioAutomations("app_launch")
            repo.refreshLibraryStats()
        }
    }

    val searchSessionState = remember { SearchSessionState() }
    val liveTvSessionState = remember { LiveTvSessionState() }
    var splashAnimDone by remember { mutableStateOf(false) }
    val showSplash = !splashAnimDone || (!isReady && initError == null)
    var pendingOpenFeedsModal by remember { mutableStateOf(false) }

    // Keep collecting streaming search results even when navigating to Details and returning back
    LaunchedEffect(repo, searchSessionState) {
        repo.searchEvents.collect { ev ->
            if (ev.searchId != searchSessionState.activeSearchId) return@collect
            if (ev.items.isNotEmpty()) {
                val mapped = ev.items.map { item -> (item.pluginId ?: ev.pluginId) to item }
                searchSessionState.results = (searchSessionState.results + mapped)
                    .distinctBy { "${it.first}:${it.second.nativeId}" }
            }
            if (ev.done) searchSessionState.searching = false
        }
    }

    val overlay = overlayStack.lastOrNull()
    var prevOverlay by remember { mutableStateOf<OverlayRoute?>(null) }
    LaunchedEffect(overlay) {
        onPlayerActiveChanged(overlay is OverlayRoute.Player)
    }
    LaunchedEffect(overlay, isReady) {
        if (!isReady) {
            prevOverlay = overlay
            return@LaunchedEffect
        }
        val prev = prevOverlay
        if (overlay is OverlayRoute.Player && prev !is OverlayRoute.Player) {
            repo.evaluateStudioAutomations(
                triggerType = "playback_start",
                mediaType = overlay.detail.type,
                pluginId = overlay.pluginId,
            )
        } else if (prev is OverlayRoute.Player && overlay !is OverlayRoute.Player) {
            repo.evaluateStudioAutomations("playback_end")
            repo.refreshContinueWatching()
            repo.refreshLibraryStats()
        } else if (prev is OverlayRoute.Details && overlay == null) {
            repo.refreshContinueWatching()
            repo.refreshLibraryStats()
        }
        prevOverlay = overlay
    }

    val activeStudioProfile = studioState.profiles.firstOrNull { it.id == studioState.activeProfileId }
        ?: studioState.profiles.firstOrNull()

    fun pushOverlay(route: OverlayRoute) {
        overlayStack = overlayStack + route
    }

    fun popOverlay() {
        if (overlayStack.isNotEmpty()) {
            overlayStack = overlayStack.dropLast(1)
        }
    }

    BackHandler(enabled = overlayStack.isNotEmpty()) {
        popOverlay()
    }
    BackHandler(enabled = overlayStack.isEmpty() && selectedTab != TopTab.HOME.ordinal) {
        selectedTab = TopTab.HOME.ordinal
    }

    LaunchedEffect(deepLinkSource) {
        if (!deepLinkSource.isNullOrBlank()) {
            pushOverlay(OverlayRoute.Extensions(deepLinkSource))
            onClearDeepLink()
        }
    }

    LaunchedEffect(pendingOpenDownloads, isReady) {
        if (pendingOpenDownloads && isReady) {
            pushOverlay(OverlayRoute.Downloads)
            onClearOpenDownloads()
        }
    }

    LaunchedEffect(pendingOpenDetails, isReady) {
        val target = pendingOpenDetails
        if (target != null && isReady) {
            pushOverlay(OverlayRoute.Details(target.first, target.second))
            onClearOpenDetails()
        }
    }

    LaunchedEffect(pendingPlayDownloadId, isReady) {
        val dlId = pendingPlayDownloadId
        if (!dlId.isNullOrBlank() && isReady) {
            val dl = runCatching { repo.listDownloads().firstOrNull { it.id == dlId } }.getOrNull()
            if (dl != null) {
                val bundle = runCatching { repo.prepareLocalDownloadPlayback(dlId) }.getOrNull()
                if (bundle != null) {
                    val offDetail = dev.falsis.vessel.data.MediaDetail(
                        nativeId = dl.nativeId,
                        pluginId = dl.pluginId,
                        type = if (dl.season != null || dl.episode != null) "series" else "movie",
                        title = dl.title,
                    )
                    val offEp = dev.falsis.vessel.data.Episode(
                        streamId = "offline:${dl.id}",
                        season = dl.season ?: 1,
                        episode = dl.episode ?: 1,
                        title = dl.streamLabel ?: dl.title,
                    )
                    val offStreams = StreamResult(
                        streams = listOf(
                            StreamCandidate(
                                label = dl.streamLabel ?: "Offline",
                                url = bundle.url,
                                kind = bundle.kind,
                                subtitles = bundle.subtitles,
                            ),
                        ),
                        subtitles = bundle.subtitles,
                    )
                    pushOverlay(
                        OverlayRoute.Player(dl.pluginId, dl.nativeId, offDetail, offEp, offStreams, 0, 0L),
                    )
                } else {
                    pushOverlay(OverlayRoute.Downloads)
                }
            }
            onClearPlayDownloadId()
        }
    }

    LaunchedEffect(Unit) {
        repo.toasts.collect { msg -> snackbarHostState.showSnackbar(msg) }
    }

    LaunchedEffect(repo) {
        repo.metadataEnriched.collect { ev ->
            if (!ev.detail.logo.isNullOrBlank() || !ev.detail.backdrop.isNullOrBlank()) {
                dev.falsis.vessel.ui.components.publishEnrichedArtwork(
                    key = "${ev.pluginId}:${ev.nativeId}",
                    backdrop = ev.detail.backdrop,
                    logo = ev.detail.logo,
                )
            }
        }
    }

    val dir = if (VesselI18n.isRtl(locale)) LayoutDirection.Rtl else LayoutDirection.Ltr

    VesselTheme(themeSpec = theme, shell = prefs.shell, appearance = activeStudioProfile?.appearance) {
        CompositionLocalProvider(
            LocalLayoutDirection provides dir,
            dev.falsis.vessel.ui.theme.LocalIsInPipMode provides isInPipMode,
            dev.falsis.vessel.ui.theme.LocalEnterPipMode provides onEnterPipMode,
            dev.falsis.vessel.ui.components.LocalLandscapeArtworkLoader provides remember(repo) {
                { pid, nid ->
                    val d = repo.getDetails(pid, nid)
                    dev.falsis.vessel.ui.components.LandscapeArtwork(
                        backdrop = d.backdrop,
                        logo = d.logo,
                    )
                }
            },
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                val onboardingVisible = isReady && !showSplash && !onboardingDone
                Scaffold(
                    modifier = if (onboardingVisible) {
                        Modifier.focusProperties { canFocus = false }
                    } else {
                        Modifier
                    },
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    contentWindowInsets = WindowInsets(0, 0, 0, 0),
                ) { innerPadding ->
                    val contentModifier = if (overlay is OverlayRoute.Player) {
                        Modifier.fillMaxSize()
                    } else {
                        Modifier.fillMaxSize().padding(innerPadding)
                    }
                    Box(modifier = contentModifier) {
                        AnimatedContent(
                            targetState = overlay,
                            transitionSpec = {
                                val easing = FastOutSlowInEasing
                                when {
                                    targetState is OverlayRoute.Player -> {
                                        (fadeIn(tween(260, easing = easing)) + scaleIn(initialScale = 0.96f, animationSpec = tween(260, easing = easing)))
                                            .togetherWith(fadeOut(tween(200)))
                                    }
                                    initialState is OverlayRoute.Player -> {
                                        fadeIn(tween(240, easing = easing))
                                            .togetherWith(fadeOut(tween(220)) + scaleOut(targetScale = 0.97f, animationSpec = tween(220)))
                                    }
                                    targetState != null -> {
                                        (slideInHorizontally(tween(260, easing = easing)) { (it * 0.28f).toInt() } + fadeIn(tween(240)))
                                            .togetherWith(slideOutHorizontally(tween(220, easing = easing)) { -(it * 0.14f).toInt() } + fadeOut(tween(180)))
                                    }
                                    else -> {
                                        (slideInHorizontally(tween(240, easing = easing)) { -(it * 0.14f).toInt() } + fadeIn(tween(220)))
                                            .togetherWith(slideOutHorizontally(tween(240, easing = easing)) { (it * 0.28f).toInt() } + fadeOut(tween(200)))
                                    }
                                }
                            },
                            label = "overlay_nav_transition",
                        ) { activeOverlay ->
                            when (activeOverlay) {
                                is OverlayRoute.Player -> PlayerScreen(
                                    repo = repo,
                                    pluginId = activeOverlay.pluginId,
                                    nativeId = activeOverlay.nativeId,
                                    detail = activeOverlay.detail,
                                    episode = activeOverlay.episode,
                                    streamResult = activeOverlay.streamResult,
                                    initialStreamIndex = activeOverlay.streamIndex,
                                    initialPositionMs = activeOverlay.positionMs,
                                    channelStreams = activeOverlay.channelStreams,
                                    onBack = { popOverlay() },
                                    onGoToDetails = {
                                        val detailsRoute = OverlayRoute.Details(activeOverlay.pluginId, activeOverlay.nativeId)
                                        val prevIsSameDetails = overlayStack.dropLast(1).lastOrNull() == detailsRoute
                                        if (prevIsSameDetails) {
                                            popOverlay()
                                        } else {
                                            overlayStack = overlayStack.dropLast(1) + detailsRoute
                                        }
                                    },
                                )
                                is OverlayRoute.Details -> DetailsScreen(
                                    repo = repo,
                                    pluginId = activeOverlay.pluginId,
                                    nativeId = activeOverlay.nativeId,
                                    isActive = activeOverlay == overlay,
                                    onBack = { popOverlay() },
                                    onOpenDebridSettings = {
                                        pushOverlay(OverlayRoute.SettingsSubPage(SettingsSubSection.DEBRID))
                                    },
                                    onOpenPluginStore = {
                                        pushOverlay(OverlayRoute.Extensions())
                                    },
                                    onPlayStream = { detail, ep, streams, idx, posMs ->
                                        pushOverlay(
                                            OverlayRoute.Player(
                                                pluginId = activeOverlay.pluginId,
                                                nativeId = activeOverlay.nativeId,
                                                detail = detail,
                                                episode = ep,
                                                streamResult = streams,
                                                streamIndex = idx,
                                                positionMs = posMs,
                                            ),
                                        )
                                    },
                                    onPlayLiveReplace = { detail, ep, streams, idx ->
                                        overlayStack = overlayStack.dropLast(1) + OverlayRoute.Player(
                                            pluginId = activeOverlay.pluginId,
                                            nativeId = activeOverlay.nativeId,
                                            detail = detail,
                                            episode = ep,
                                            streamResult = streams,
                                            streamIndex = idx,
                                            positionMs = 0L,
                                        )
                                    },
                                )
                                is OverlayRoute.Downloads -> DownloadsScreen(
                                    repo = repo,
                                    onOpenDetails = { pid, nid -> pushOverlay(OverlayRoute.Details(pid, nid)) },
                                    onPlayOffline = { dl, bundle ->
                                        val offDetail = MediaDetail(
                                            nativeId = dl.nativeId,
                                            type = if (dl.season == null) "movie" else "series",
                                            title = dl.title,
                                        )
                                        val offEp = Episode(
                                            streamId = dl.id,
                                            season = dl.season ?: 0,
                                            episode = dl.episode ?: 0,
                                            title = dl.streamLabel,
                                        )
                                        val offStreams = StreamResult(
                                            streams = listOf(
                                                StreamCandidate(
                                                    url = bundle.url,
                                                    kind = bundle.kind,
                                                    label = dl.streamLabel ?: dl.title,
                                                    isDefault = true,
                                                    subtitles = bundle.subtitles,
                                                ),
                                            ),
                                        )
                                        pushOverlay(
                                            OverlayRoute.Player(dl.pluginId, dl.nativeId, offDetail, offEp, offStreams, 0, 0L),
                                        )
                                    },
                                    onBack = { popOverlay() },
                                )
                                is OverlayRoute.Extensions -> ExtensionsScreen(
                                    repo = repo,
                                    initialSourceInput = activeOverlay.initialSource,
                                    onBack = { popOverlay() },
                                )
                                is OverlayRoute.SettingsSubPage -> SettingsSubPageScreen(
                                    repo = repo,
                                    section = activeOverlay.section,
                                    onBack = { popOverlay() },
                                    onOpenDetails = { pid, nid -> pushOverlay(OverlayRoute.Details(pid, nid)) },
                                    onOpenDownloads = { pushOverlay(OverlayRoute.Downloads) },
                                    onOpenSubSection = { target -> pushOverlay(OverlayRoute.SettingsSubPage(target)) },
                                )
                                null -> {
                                    val palette = LocalVesselPalette.current
                                    val isTvLayout = LocalIsTvLayout.current
                                    val renderTabContent: @Composable (Int) -> Unit = { tabIdx ->
                                        tabStateHolder.SaveableStateProvider(key = tabIdx) {
                                            when (TopTab.entries[tabIdx]) {
                                                TopTab.HOME -> HomeScreen(
                                                    repo = repo,
                                                    isActive = overlayStack.isEmpty() && TopTab.entries[selectedTab] == TopTab.HOME,
                                                    heroEntryFocusRequester = homeHeroEntryFocus,
                                                    openFeedsSignal = pendingOpenFeedsModal,
                                                    onConsumeFeedsSignal = { pendingOpenFeedsModal = false },
                                                    onOpenDetails = { pid, nid -> pushOverlay(OverlayRoute.Details(pid, nid)) },
                                                    onResumeEntry = { entry ->
                                                        scope.launch {
                                                            runCatching {
                                                                val detail = repo.getDetails(entry.progress.media.pluginId, entry.progress.media.nativeId)
                                                                val sr = repo.getStreams(entry.progress.media.pluginId, entry.progress.streamId)
                                                                val ep = detail.episodes.firstOrNull { it.streamId == entry.progress.streamId }
                                                                    ?: Episode(
                                                                        streamId = entry.progress.streamId,
                                                                        season = entry.progress.season,
                                                                        episode = entry.progress.episode,
                                                                        title = entry.progress.episodeTitle,
                                                                    )
                                                                pushOverlay(
                                                                    OverlayRoute.Player(
                                                                        pluginId = entry.progress.media.pluginId,
                                                                        nativeId = entry.progress.media.nativeId,
                                                                        detail = detail,
                                                                        episode = ep,
                                                                        streamResult = sr,
                                                                        streamIndex = 0,
                                                                        positionMs = if (entry.progress.completed) 0L else entry.progress.positionMs,
                                                                    ),
                                                                )
                                                            }.onFailure {
                                                                pushOverlay(OverlayRoute.Details(entry.progress.media.pluginId, entry.progress.media.nativeId))
                                                            }
                                                        }
                                                    },
                                                    onPlayHero = { pid, nid, detail, ep, sr, idx, posMs ->
                                                        pushOverlay(
                                                            OverlayRoute.Player(
                                                                pluginId = pid,
                                                                nativeId = nid,
                                                                detail = detail,
                                                                episode = ep,
                                                                streamResult = sr,
                                                                streamIndex = idx,
                                                                positionMs = posMs,
                                                            ),
                                                        )
                                                    },
                                                    onOpenExtensions = { pushOverlay(OverlayRoute.Extensions(null)) },
                                                    onOpenSearch = { selectedTab = TopTab.SEARCH.ordinal },
                                                    onPlayOffline = { dl, bundle, startPosMs ->
                                                        val offDetail = MediaDetail(
                                                            nativeId = dl.nativeId,
                                                            type = if (dl.season == null) "movie" else "series",
                                                            title = dl.title,
                                                        )
                                                        val offEp = Episode(
                                                            streamId = dl.id,
                                                            season = dl.season ?: 0,
                                                            episode = dl.episode ?: 0,
                                                            title = dl.streamLabel,
                                                        )
                                                        val offStreams = StreamResult(
                                                            streams = listOf(
                                                                StreamCandidate(
                                                                    url = bundle.url,
                                                                    kind = bundle.kind,
                                                                    label = dl.streamLabel ?: dl.title,
                                                                    isDefault = true,
                                                                    subtitles = bundle.subtitles,
                                                                ),
                                                            ),
                                                        )
                                                        pushOverlay(
                                                            OverlayRoute.Player(dl.pluginId, dl.nativeId, offDetail, offEp, offStreams, 0, startPosMs),
                                                        )
                                                    },
                                                )
                                                TopTab.DISCOVER -> if (isTvLayout) {
                                                    SearchScreen(
                                                        repo = repo,
                                                        state = searchSessionState,
                                                        searchScope = scope,
                                                        onOpenDetails = { pid, nid -> pushOverlay(OverlayRoute.Details(pid, nid)) },
                                                        onPlayLiveStream = { pid, detail, ep, sr, idx ->
                                                            pushOverlay(OverlayRoute.Player(pid, detail.nativeId, detail, ep, sr, idx, 0L))
                                                        },
                                                    )
                                                } else {
                                                    dev.falsis.vessel.ui.screens.DiscoverScreen(
                                                        repo = repo,
                                                        searchState = searchSessionState,
                                                        searchScope = scope,
                                                        onOpenDetails = { pid, nid -> pushOverlay(OverlayRoute.Details(pid, nid)) },
                                                        onPlayLiveStream = { pid, detail, ep, streams, idx ->
                                                            pushOverlay(
                                                                OverlayRoute.Player(
                                                                    pluginId = pid,
                                                                    nativeId = detail.nativeId,
                                                                    detail = detail,
                                                                    episode = ep,
                                                                    streamResult = streams,
                                                                    streamIndex = idx,
                                                                    positionMs = 0L,
                                                                ),
                                                            )
                                                        },
                                                    )
                                                }
                                                TopTab.SEARCH -> SearchScreen(
                                                    repo = repo,
                                                    state = searchSessionState,
                                                    searchScope = scope,
                                                    onOpenDetails = { pid, nid -> pushOverlay(OverlayRoute.Details(pid, nid)) },
                                                    onPlayLiveStream = { pid, detail, ep, sr, idx ->
                                                        pushOverlay(OverlayRoute.Player(pid, detail.nativeId, detail, ep, sr, idx, 0L))
                                                    },
                                                )
                                                TopTab.LIBRARY -> LibraryScreen(
                                                    repo = repo,
                                                    onOpenDetails = { pid, nid -> pushOverlay(OverlayRoute.Details(pid, nid)) },
                                                )
                                                TopTab.LIVE_TV -> LiveTvScreen(
                                                    repo = repo,
                                                    state = liveTvSessionState,
                                                    onPlayUrl = { title, url ->
                                                        val liveDetail = MediaDetail(
                                                            nativeId = url,
                                                            type = "live",
                                                            title = title,
                                                        )
                                                        val liveEp = Episode(streamId = url, season = 0, episode = 0, title = title)
                                                        val liveStreams = StreamResult(
                                                            streams = listOf(StreamCandidate(url = url, kind = "auto", label = title, isDefault = true)),
                                                        )
                                                        pushOverlay(OverlayRoute.Player("iptv", url, liveDetail, liveEp, liveStreams, 0, 0L))
                                                    },
                                                    onPlayLiveStream = { pid, detail, ep, sr, channelStreams, streamIdx ->
                                                        pushOverlay(OverlayRoute.Player(pid, detail.nativeId, detail, ep, sr, streamIdx, 0L, channelStreams))
                                                    },
                                                    onOpenDetails = { pid, nid -> pushOverlay(OverlayRoute.Details(pid, nid)) },
                                                )
                                                TopTab.SETTINGS -> SettingsScreen(
                                                    repo = repo,
                                                    onOpenDownloads = { pushOverlay(OverlayRoute.Downloads) },
                                                    onOpenExtensions = { pushOverlay(OverlayRoute.Extensions(null)) },
                                                    onOpenSubSection = { sec -> pushOverlay(OverlayRoute.SettingsSubPage(sec)) },
                                                )
                                            }
                                        }
                                    }
                                    val tabBody: @Composable (Modifier) -> Unit = { bodyMod ->
                                        Box(modifier = bodyMod.fillMaxSize()) {
                                            if (isTvLayout) {
                                                // Direct switch on TV avoids 200ms dual-tab focus tree overlap and LazyGridState conflicts
                                                renderTabContent(selectedTab)
                                            } else {
                                                Crossfade(
                                                    targetState = selectedTab,
                                                    animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing),
                                                    label = "top_tab_crossfade",
                                                ) { tabIdx ->
                                                    renderTabContent(tabIdx)
                                                }
                                            }
                                        }
                                    }

                                    val activeMobileBp = activeStudioProfile?.mobileBlueprint
                                    val topBarCfg = activeMobileBp?.topBar
                                    val showMobileTopBar = !isTvLayout && topBarCfg != null && topBarCfg.enabled && topBarCfg.scrollBehavior != "hidden"
                                    val topBarScrollBehavior = if (showMobileTopBar) {
                                        if (topBarCfg?.scrollBehavior == "pinned") {
                                            TopAppBarDefaults.pinnedScrollBehavior()
                                        } else {
                                            TopAppBarDefaults.enterAlwaysScrollBehavior()
                                        }
                                    } else null

                                    // Ignore legacy persisted topBarCfg.tabs so core tabs (e.g. Search)
                                    // never get moved out of the bottom bar when Top Bar is enabled.
                                    val pinnedTopTabs = emptyList<TopTab>()
                                    val configuredBottomKeys = prefs.shell.mobileBottomTabs
                                        .ifEmpty { listOf("home", "discover", "library", "live_tv", "settings") }
                                    val bottomBarTabs = TopTab.entries.filter { tab ->
                                        val tabKey = when (tab) {
                                            TopTab.HOME -> "home"
                                            TopTab.DISCOVER -> "discover"
                                            TopTab.SEARCH -> "search"
                                            TopTab.LIBRARY -> "library"
                                            TopTab.LIVE_TV -> "live_tv"
                                            TopTab.SETTINGS -> "settings"
                                        }
                                        if (tab == TopTab.HOME || tab == TopTab.SETTINGS) return@filter true
                                        if (tab == TopTab.DISCOVER && !prefs.discover.showInNav) return@filter false
                                        configuredBottomKeys.contains(tabKey)
                                    }

                                    @Composable
                                    fun MobileTopBarHost(content: @Composable (Modifier) -> Unit) {
                                        if (!showMobileTopBar || topBarScrollBehavior == null) {
                                            CompositionLocalProvider(
                                                LocalVesselNestedScroll provides null,
                                                LocalTopBarEnabled provides false,
                                                LocalFloatingTopBarActive provides false,
                                            ) {
                                                content(Modifier.fillMaxSize())
                                            }
                                        } else {
                                            val curTab = TopTab.entries.getOrNull(selectedTab) ?: TopTab.HOME
                                            val floatingTopBar = prefs.shell.mobileTopBarLayout == "floating"
                                            val topBarContent: @Composable () -> Unit = {
                                                Box(
                                                    modifier = if (floatingTopBar) {
                                                        Modifier
                                                            .fillMaxWidth()
                                                            .windowInsetsPadding(WindowInsets.statusBarsIgnoringVisibility.union(WindowInsets.displayCutout))
                                                            .padding(horizontal = 12.dp, vertical = 6.dp)
                                                    } else {
                                                        Modifier.fillMaxWidth()
                                                    },
                                                ) {
                                                    Surface(
                                                        shape = if (floatingTopBar) RoundedCornerShape(22.dp) else RoundedCornerShape(0.dp),
                                                        color = if (floatingTopBar) palette.bgSurface.copy(alpha = 0.88f) else Color.Transparent,
                                                        border = if (floatingTopBar) BorderStroke(1.dp, palette.border.copy(alpha = 0.72f)) else null,
                                                        shadowElevation = if (floatingTopBar) 10.dp else 0.dp,
                                                        modifier = Modifier.fillMaxWidth(),
                                                    ) {
                                                        TopAppBar(
                                                            windowInsets = if (floatingTopBar) WindowInsets(0, 0, 0, 0) else WindowInsets.statusBarsIgnoringVisibility.union(WindowInsets.displayCutout),
                                                            scrollBehavior = topBarScrollBehavior,
                                                            colors = TopAppBarDefaults.topAppBarColors(
                                                                containerColor = if (floatingTopBar) Color.Transparent else MaterialTheme.colorScheme.surfaceContainerLow,
                                                                scrolledContainerColor = if (floatingTopBar) Color.Transparent else MaterialTheme.colorScheme.surfaceContainer,
                                                                titleContentColor = MaterialTheme.colorScheme.onSurface,
                                                            ),
                                                            title = {
                                                                if (pinnedTopTabs.isNotEmpty()) {
                                                                    Row(
                                                                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                                                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                                        verticalAlignment = Alignment.CenterVertically,
                                                                    ) {
                                                                        pinnedTopTabs.forEach { pt ->
                                                                            val active = curTab == pt
                                                                            FilterChip(
                                                                                selected = active,
                                                                                onClick = { selectedTab = pt.ordinal },
                                                                                leadingIcon = {
                                                                                    Icon(pt.icon, contentDescription = null, modifier = Modifier.size(16.dp))
                                                                                },
                                                                                label = {
                                                                                    Text(VesselI18n.tr(pt.key), maxLines = 1, softWrap = false)
                                                                                },
                                                                            )
                                                                        }
                                                                    }
                                                                } else {
                                                                    Row(
                                                                        verticalAlignment = Alignment.CenterVertically,
                                                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                                    ) {
                                                                        Text(
                                                                            text = VesselI18n.tr(curTab.key),
                                                                            style = MaterialTheme.typography.titleMedium,
                                                                            fontWeight = FontWeight.Bold,
                                                                            maxLines = 1,
                                                                            overflow = TextOverflow.Ellipsis,
                                                                        )
                                                                    }
                                                                }
                                                            },
                                                            actions = {
                                                                if (topBarCfg.actions.contains("search")) {
                                                                    IconButton(onClick = { selectedTab = TopTab.DISCOVER.ordinal }) {
                                                                        Icon(Icons.Default.Search, contentDescription = VesselI18n.tr("nav.search"))
                                                                    }
                                                                }
                                                                if (topBarCfg.actions.contains("feeds")) {
                                                                    IconButton(onClick = {
                                                                        selectedTab = TopTab.HOME.ordinal
                                                                        pendingOpenFeedsModal = true
                                                                    }) {
                                                                        Icon(Icons.Default.RssFeed, contentDescription = VesselI18n.tr("topbar.action_feeds", "Feeds"))
                                                                    }
                                                                }
                                                                if (topBarCfg.actions.contains("downloads")) {
                                                                    IconButton(onClick = { pushOverlay(OverlayRoute.Downloads) }) {
                                                                        Icon(Icons.Default.Download, contentDescription = VesselI18n.tr("downloads.title"))
                                                                    }
                                                                }
                                                                if (topBarCfg.actions.contains("notifications")) {
                                                                    val notifList by repo.notifications.collectAsState()
                                                                    val unread = notifList.count { !it.read }
                                                                    IconButton(onClick = { pushOverlay(OverlayRoute.SettingsSubPage(SettingsSubSection.NOTIFICATIONS)) }) {
                                                                        Box {
                                                                            Icon(Icons.Default.Notifications, contentDescription = VesselI18n.tr("notifications.title"))
                                                                            if (unread > 0) {
                                                                                Box(
                                                                                    modifier = Modifier
                                                                                        .align(Alignment.TopEnd)
                                                                                        .size(8.dp)
                                                                                        .clip(androidx.compose.foundation.shape.CircleShape)
                                                                                        .background(LocalVesselPalette.current.accent),
                                                                                )
                                                                            }
                                                                        }
                                                                    }
                                                                }
                                                                if (topBarCfg.actions.contains("extensions")) {
                                                                    IconButton(onClick = { pushOverlay(OverlayRoute.Extensions(null)) }) {
                                                                        Icon(Icons.Default.Extension, contentDescription = VesselI18n.tr("extensions.title"))
                                                                    }
                                                                }
                                                                if (topBarCfg.actions.contains("refresh")) {
                                                                    IconButton(onClick = {
                                                                        scope.launch {
                                                                            val ids = repo.plugins.value.filter { it.enabled }.map { it.manifest.id }
                                                                            repo.loadHomeFeedsProgressive(ids, forceRefresh = true)
                                                                        }
                                                                    }) {
                                                                        Icon(Icons.Default.Refresh, contentDescription = VesselI18n.tr("common.refresh", "Refresh"))
                                                                    }
                                                                }
                                                            },
                                                        )
                                                    }
                                                }
                                            }
                                            if (floatingTopBar) {
                                                // True floating overlay: content scrolls completely underneath the bar.
                                                Box(modifier = Modifier.fillMaxSize()) {
                                                    CompositionLocalProvider(
                                                        LocalVesselNestedScroll provides topBarScrollBehavior.nestedScrollConnection,
                                                        LocalTopBarEnabled provides true,
                                                        LocalFloatingTopBarActive provides true,
                                                    ) {
                                                        content(Modifier.fillMaxSize())
                                                    }
                                                    Box(modifier = Modifier.align(Alignment.TopCenter).fillMaxWidth()) {
                                                        topBarContent()
                                                    }
                                                }
                                            } else {
                                                Scaffold(
                                                    containerColor = MaterialTheme.colorScheme.background,
                                                    contentWindowInsets = WindowInsets(0, 0, 0, 0),
                                                    topBar = topBarContent,
                                                ) { topInner ->
                                                    CompositionLocalProvider(
                                                        LocalVesselNestedScroll provides topBarScrollBehavior.nestedScrollConnection,
                                                        LocalTopBarEnabled provides true,
                                                        LocalFloatingTopBarActive provides false,
                                                    ) {
                                                        content(
                                                            Modifier
                                                                .fillMaxSize()
                                                                .padding(topInner),
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    if (isTvLayout) {
                                        CompositionLocalProvider(LocalTopBarEnabled provides false) {
                                            val tvLayout = prefs.shell.tvNavLayout
                                        if (tvLayout == "top_navbar") {
                                            Column(modifier = Modifier.fillMaxSize()) {
                                                Surface(
                                                    color = palette.bgSurface,
                                                    border = BorderStroke(1.dp, palette.border.copy(alpha = 0.45f)),
                                                    modifier = Modifier.fillMaxWidth(),
                                                ) {
                                                    Row(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .padding(horizontal = 24.dp, vertical = 10.dp),
                                                        horizontalArrangement = Arrangement.Center,
                                                        verticalAlignment = Alignment.CenterVertically,
                                                    ) {
                                                        val tvTopTabs = TopTab.entries.filter { it != TopTab.DISCOVER }
                                                        tvTopTabs.forEachIndexed { idx, tab ->
                                                            val realIdx = tab.ordinal
                                                            val isSelected = selectedTab == realIdx
                                                            val pillColor by animateColorAsState(
                                                                targetValue = if (isSelected) palette.accent.copy(alpha = 0.22f) else palette.bgSurface.copy(alpha = 0f),
                                                                animationSpec = tween(180),
                                                                label = "tv_top_nav_bg",
                                                            )
                                                            val contentTint by animateColorAsState(
                                                                targetValue = if (isSelected) palette.accent else palette.textMuted,
                                                                animationSpec = tween(180),
                                                                label = "tv_top_nav_tint",
                                                            )
                                                            Row(
                                                                verticalAlignment = Alignment.CenterVertically,
                                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                                modifier = Modifier
                                                                    .padding(horizontal = 6.dp)
                                                                    .clip(RoundedCornerShape(999.dp))
                                                                    .background(pillColor)
                                                                    .vesselFocusBorder(RoundedCornerShape(999.dp))
                                                                    .clickable { selectedTab = realIdx }
                                                                    .padding(horizontal = 16.dp, vertical = 9.dp),
                                                            ) {
                                                                Icon(
                                                                    imageVector = tab.icon,
                                                                    contentDescription = VesselI18n.tr(tab.key),
                                                                    tint = contentTint,
                                                                    modifier = Modifier.size(19.dp),
                                                                )
                                                                Text(
                                                                    text = VesselI18n.tr(tab.key),
                                                                    color = contentTint,
                                                                    maxLines = 1,
                                                                    softWrap = false,
                                                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                                                    style = MaterialTheme.typography.labelLarge,
                                                                )
                                                            }
                                                        }
                                                    }
                                                }
                                                tabBody(Modifier.weight(1f).fillMaxWidth())
                                            }
                                        } else {
                                            var railHasFocus by remember { mutableStateOf(false) }
                                            val showLabels = tvLayout == "pinned_sidebar" ||
                                                (tvLayout == "expanded_sidebar" && railHasFocus)
                                            val railWidth by animateDpAsState(
                                                targetValue = if (showLabels) 204.dp else 72.dp,
                                                animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
                                                label = "tv_rail_width",
                                            )
                                            Row(modifier = Modifier.fillMaxSize()) {
                                                Surface(
                                                    color = palette.bgSurface,
                                                    border = BorderStroke(1.dp, palette.border.copy(alpha = 0.45f)),
                                                    modifier = Modifier
                                                        .width(railWidth)
                                                        .fillMaxHeight()
                                                        .onFocusChanged { railHasFocus = it.hasFocus },
                                                ) {
                                                    Box(
                                                        modifier = Modifier
                                                            .fillMaxSize()
                                                            .padding(horizontal = 10.dp, vertical = 16.dp),
                                                        contentAlignment = Alignment.Center,
                                                    ) {
                                                        Column(
                                                            verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically),
                                                            horizontalAlignment = Alignment.CenterHorizontally,
                                                            modifier = Modifier.fillMaxWidth(),
                                                        ) {
                                                            val tvRailTabs = TopTab.entries.filter { it != TopTab.DISCOVER }
                                                            tvRailTabs.forEachIndexed { idx, tab ->
                                                                val realIdx = tab.ordinal
                                                                val isSelected = selectedTab == realIdx
                                                                val pillColor by animateColorAsState(
                                                                    targetValue = if (isSelected) palette.accent.copy(alpha = 0.22f) else palette.bgSurface.copy(alpha = 0f),
                                                                    animationSpec = tween(180),
                                                                    label = "tv_rail_bg",
                                                                )
                                                                val contentTint by animateColorAsState(
                                                                    targetValue = if (isSelected) palette.accent else palette.textMuted,
                                                                    animationSpec = tween(180),
                                                                    label = "tv_rail_tint",
                                                                )
                                                                Row(
                                                                    verticalAlignment = Alignment.CenterVertically,
                                                                    horizontalArrangement = if (showLabels) Arrangement.Start else Arrangement.Center,
                                                                    modifier = Modifier
                                                                        .fillMaxWidth()
                                                                        .height(46.dp)
                                                                        .clip(RoundedCornerShape(12.dp))
                                                                        .background(pillColor)
                                                                        .focusProperties {
                                                                            if (selectedTab == TopTab.HOME.ordinal) {
                                                                                right = homeHeroEntryFocus.orDefault()
                                                                            }
                                                                        }
                                                                        .vesselFocusBorder(RoundedCornerShape(12.dp))
                                                                        .clickable { selectedTab = realIdx }
                                                                        .padding(horizontal = if (showLabels) 12.dp else 0.dp),
                                                                ) {
                                                                    Icon(
                                                                        imageVector = tab.icon,
                                                                        contentDescription = VesselI18n.tr(tab.key),
                                                                        tint = contentTint,
                                                                        modifier = Modifier.size(21.dp),
                                                                    )
                                                                    AnimatedVisibility(
                                                                        visible = showLabels,
                                                                        enter = fadeIn(tween(180)) + expandHorizontally(tween(200)),
                                                                        exit = fadeOut(tween(120)) + shrinkHorizontally(tween(160)),
                                                                    ) {
                                                                        Text(
                                                                            text = VesselI18n.tr(tab.key),
                                                                            color = contentTint,
                                                                            maxLines = 1,
                                                                            softWrap = false,
                                                                            overflow = TextOverflow.Ellipsis,
                                                                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                                                            style = MaterialTheme.typography.labelLarge,
                                                                            modifier = Modifier.padding(start = 12.dp),
                                                                        )
                                                                    }
                                                                }
                                                            }
                                                        }
                                                    }
                                                }
                                                tabBody(Modifier.weight(1f).fillMaxHeight())
                                            }
                                        }
                                        }
                                    } else if (prefs.shell.mobileNavLayout == "floating_bottom") {
                                        CompositionLocalProvider(LocalVesselFloatingNavInset provides 78.dp) {
                                            MobileTopBarHost { hostMod ->
                                                Box(modifier = hostMod) {
                                                    tabBody(Modifier.fillMaxSize())
                                                    // Liquid Glass sliding-lens floating dock (icon-only, tap & horizontal drag scrubbing)
                                                    val tabCount = bottomBarTabs.size.coerceAtLeast(1)
                                                    val selectedSlotIdx = bottomBarTabs.indexOfFirst { it.ordinal == selectedTab }.coerceAtLeast(0)
                                                    var isDraggingDock by remember { mutableStateOf(false) }
                                                    var dragSlotPos by remember { mutableFloatStateOf(selectedSlotIdx.toFloat()) }
                                                    var dockBouncePulse by remember { mutableStateOf(false) }

                                                    LaunchedEffect(selectedSlotIdx) {
                                                        if (!isDraggingDock) {
                                                            dragSlotPos = selectedSlotIdx.toFloat()
                                                            dockBouncePulse = true
                                                            kotlinx.coroutines.delay(170L)
                                                            dockBouncePulse = false
                                                        }
                                                    }

                                                    val activeSlotFloat by animateFloatAsState(
                                                        targetValue = if (isDraggingDock) dragSlotPos else selectedSlotIdx.toFloat(),
                                                        animationSpec = if (isDraggingDock) {
                                                            spring(dampingRatio = 0.85f, stiffness = 900f)
                                                        } else {
                                                            spring(dampingRatio = 0.68f, stiffness = 420f)
                                                        },
                                                        label = "dock_lens_pos",
                                                    )
                                                    val lensScale by animateFloatAsState(
                                                        targetValue = when {
                                                            isDraggingDock -> 1.18f
                                                            dockBouncePulse -> 1.11f
                                                            else -> 1.0f
                                                        },
                                                        animationSpec = spring(dampingRatio = 0.62f, stiffness = 520f),
                                                        label = "dock_lens_scale",
                                                    )
                                                    val lensGlowAlpha by animateFloatAsState(
                                                        targetValue = if (isDraggingDock || dockBouncePulse) 0.34f else 0.18f,
                                                        animationSpec = tween(180),
                                                        label = "dock_lens_glow",
                                                    )

                                                    Surface(
                                                        shape = RoundedCornerShape(999.dp),
                                                        color = palette.bgSurface.copy(alpha = 0.84f),
                                                        border = BorderStroke(
                                                            1.dp,
                                                            Brush.verticalGradient(
                                                                listOf(
                                                                    Color.White.copy(alpha = 0.24f),
                                                                    palette.border.copy(alpha = 0.45f),
                                                                    Color.White.copy(alpha = 0.08f),
                                                                ),
                                                            ),
                                                        ),
                                                        shadowElevation = 22.dp,
                                                        tonalElevation = 10.dp,
                                                        modifier = Modifier
                                                            .align(Alignment.BottomCenter)
                                                            .navigationBarsPadding()
                                                            .padding(horizontal = 24.dp, vertical = 12.dp)
                                                            .widthIn(max = 360.dp)
                                                            .fillMaxWidth(),
                                                    ) {
                                                        BoxWithConstraints(
                                                            modifier = Modifier
                                                                .fillMaxWidth()
                                                                .padding(horizontal = 6.dp, vertical = 5.dp)
                                                                .pointerInput(bottomBarTabs) {
                                                                    detectHorizontalDragGestures(
                                                                        onDragStart = { offset ->
                                                                            if (size.width > 0) {
                                                                                isDraggingDock = true
                                                                                val slotW = size.width.toFloat() / tabCount
                                                                                dragSlotPos = ((offset.x / slotW) - 0.5f).coerceIn(0f, (tabCount - 1).toFloat())
                                                                            }
                                                                        },
                                                                        onHorizontalDrag = { change, _ ->
                                                                            if (size.width > 0) {
                                                                                val slotW = size.width.toFloat() / tabCount
                                                                                dragSlotPos = ((change.position.x / slotW) - 0.5f).coerceIn(0f, (tabCount - 1).toFloat())
                                                                                val hoveredIdx = dragSlotPos.roundToInt().coerceIn(0, tabCount - 1)
                                                                                val targetTab = bottomBarTabs[hoveredIdx]
                                                                                if (selectedTab != targetTab.ordinal) {
                                                                                    selectedTab = targetTab.ordinal
                                                                                }
                                                                            }
                                                                        },
                                                                        onDragEnd = {
                                                                            val finalIdx = dragSlotPos.roundToInt().coerceIn(0, tabCount - 1)
                                                                            selectedTab = bottomBarTabs[finalIdx].ordinal
                                                                            isDraggingDock = false
                                                                        },
                                                                        onDragCancel = {
                                                                            isDraggingDock = false
                                                                        },
                                                                    )
                                                                },
                                                        ) {
                                                            val slotWidth = maxWidth / tabCount
                                                            val lensOffset = slotWidth * activeSlotFloat

                                                            // Sliding Liquid Glass Lens Pill
                                                            Box(
                                                                modifier = Modifier
                                                                    .offset(x = lensOffset)
                                                                    .width(slotWidth)
                                                                    .height(44.dp)
                                                                    .graphicsLayer {
                                                                        scaleX = lensScale
                                                                        scaleY = if (isDraggingDock) 1.14f else lensScale
                                                                    }
                                                                    .clip(RoundedCornerShape(999.dp))
                                                                    .background(
                                                                        Brush.verticalGradient(
                                                                            listOf(
                                                                                Color.White.copy(alpha = lensGlowAlpha),
                                                                                palette.accent.copy(alpha = 0.24f),
                                                                                Color.White.copy(alpha = 0.08f),
                                                                            ),
                                                                        ),
                                                                    )
                                                                    .border(
                                                                        width = 1.dp,
                                                                        brush = Brush.verticalGradient(
                                                                            listOf(
                                                                                Color.White.copy(alpha = if (isDraggingDock) 0.55f else 0.32f),
                                                                                palette.accent.copy(alpha = 0.35f),
                                                                                Color.White.copy(alpha = 0.12f),
                                                                            ),
                                                                        ),
                                                                        shape = RoundedCornerShape(999.dp),
                                                                    ),
                                                            )

                                                            // Icon-Only Tab Buttons
                                                            Row(
                                                                modifier = Modifier.fillMaxWidth().height(44.dp),
                                                                horizontalArrangement = Arrangement.SpaceEvenly,
                                                                verticalAlignment = Alignment.CenterVertically,
                                                            ) {
                                                                bottomBarTabs.forEachIndexed { idx, tab ->
                                                                    val dist = kotlin.math.abs(activeSlotFloat - idx)
                                                                    val proximity = (1f - dist).coerceIn(0f, 1f)
                                                                    val isSelected = selectedTab == tab.ordinal
                                                                    val contentTint by animateColorAsState(
                                                                        targetValue = if (isSelected || proximity > 0.5f) palette.accent else palette.textMuted,
                                                                        animationSpec = tween(160),
                                                                        label = "float_nav_tint",
                                                                    )
                                                                    val iconScale by animateFloatAsState(
                                                                        targetValue = 1f + (proximity * if (isDraggingDock) 0.22f else 0.12f),
                                                                        animationSpec = spring(dampingRatio = 0.65f, stiffness = 500f),
                                                                        label = "float_nav_icon_scale",
                                                                    )
                                                                    val interactionSource = remember { MutableInteractionSource() }
                                                                    Box(
                                                                        contentAlignment = Alignment.Center,
                                                                        modifier = Modifier
                                                                            .weight(1f)
                                                                            .fillMaxHeight()
                                                                            .clip(RoundedCornerShape(999.dp))
                                                                            .vesselFocusBorder(RoundedCornerShape(999.dp))
                                                                            .clickable(
                                                                                interactionSource = interactionSource,
                                                                                indication = null,
                                                                            ) { selectedTab = tab.ordinal },
                                                                    ) {
                                                                        Icon(
                                                                            imageVector = tab.icon,
                                                                            contentDescription = VesselI18n.tr(tab.key),
                                                                            tint = contentTint,
                                                                            modifier = Modifier
                                                                                .size(22.dp)
                                                                                .graphicsLayer {
                                                                                    scaleX = iconScale
                                                                                    scaleY = iconScale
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
                                    } else {
                                        NavigationSuiteScaffold(
                                            navigationSuiteItems = {
                                                bottomBarTabs.forEach { tab ->
                                                    item(
                                                        selected = selectedTab == tab.ordinal,
                                                        onClick = { selectedTab = tab.ordinal },
                                                        icon = { Icon(tab.icon, contentDescription = VesselI18n.tr(tab.key)) },
                                                        label = {
                                                            Text(
                                                                text = VesselI18n.tr(tab.key),
                                                                maxLines = 1,
                                                                softWrap = false,
                                                                overflow = TextOverflow.Ellipsis,
                                                                textAlign = TextAlign.Center,
                                                                style = MaterialTheme.typography.labelSmall,
                                                            )
                                                        },
                                                    )
                                                }
                                            },
                                        ) {
                                            MobileTopBarHost { hostMod ->
                                                Column(modifier = hostMod) {
                                                    tabBody(Modifier.weight(1f).fillMaxWidth())
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (showSplash) {
                    VesselSplashOverlay(onDone = { splashAnimDone = true })
                }
            }

            if (isReady && !showSplash && !onboardingDone) {
                val palette = LocalVesselPalette.current
                val isTv = LocalIsTvDevice.current
                val themes by repo.themes.collectAsState()
                val visibleThemes = remember(themes) { themes.take(4) }
                val langOptions = remember {
                    listOf(
                        "en" to "English",
                        "tr" to "Türkçe",
                        "es" to "Español",
                        "de" to "Deutsch",
                        "fr" to "Français",
                        "ar" to "العربية",
                    )
                }

                val obSkipFocus = rememberSafeFocusRequester()
                val obBackFocus = rememberSafeFocusRequester()
                val obNextFocus = rememberSafeFocusRequester()
                val obStoreFocus = rememberSafeFocusRequester()
                val obLangFocuses = remember { List(6) { dev.falsis.vessel.ui.components.SafeFocusRequester() } }
                val obThemeFocuses = remember { List(4) { dev.falsis.vessel.ui.components.SafeFocusRequester() } }

                val firstThemeRef = obThemeFocuses.getOrNull(0)
                val bottomThemeRef = obThemeFocuses.getOrNull(2) ?: firstThemeRef
                val selectedLangIdx = langOptions.indexOfFirst { it.first == locale }.coerceAtLeast(0)
                val preferredLangFocus = obLangFocuses.getOrNull(selectedLangIdx) ?: obLangFocuses.firstOrNull() ?: obNextFocus

                BackHandler(enabled = true) {
                    if (onboardingStep > 1) {
                        onboardingStep--
                    } else {
                        repo.markOnboardingDone()
                    }
                }

                LaunchedEffect(onboardingStep) {
                    delay(80)
                    obNextFocus.requestFocusSafely()
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(palette.bgBase)
                        .focusGroup(),
                ) {
                    // Ambient radial glow backdrop
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.radialGradient(
                                    colors = listOf(
                                        palette.accent.copy(alpha = 0.22f),
                                        palette.bgBase.copy(alpha = 0.0f),
                                    ),
                                    radius = 950f,
                                ),
                            ),
                    )

                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .systemBarsPadding()
                            .padding(horizontal = if (isTv) 48.dp else 24.dp, vertical = 20.dp),
                        verticalArrangement = Arrangement.SpaceBetween,
                    ) {
                        // Top bar: brand + progress segments + Skip
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = palette.accent.copy(alpha = 0.16f),
                                    border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.32f)),
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.AutoAwesome,
                                        contentDescription = null,
                                        tint = palette.accent,
                                        modifier = Modifier.padding(6.dp).size(18.dp),
                                    )
                                }
                                Text(
                                    text = "Vessel",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = palette.textPrimary,
                                )
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                for (idx in 1..3) {
                                    val isCurrent = onboardingStep == idx
                                    val isActive = onboardingStep >= idx
                                    Box(
                                        modifier = Modifier
                                            .height(4.dp)
                                            .width(if (isCurrent) 34.dp else 18.dp)
                                            .clip(CircleShape)
                                            .background(
                                                when {
                                                    isCurrent -> palette.accent
                                                    isActive -> palette.accent.copy(alpha = 0.55f)
                                                    else -> palette.textMuted.copy(alpha = 0.25f)
                                                },
                                            ),
                                    )
                                }
                            }

                            VesselTextButton(
                                onClick = { repo.markOnboardingDone() },
                                modifier = Modifier
                                    .safeFocusRequester(obSkipFocus)
                                    .focusProperties {
                                        up = FocusRequester.Cancel
                                        left = FocusRequester.Cancel
                                        right = FocusRequester.Cancel
                                        down = when (onboardingStep) {
                                            1 -> preferredLangFocus.orDefault()
                                            2 -> obStoreFocus.orDefault()
                                            else -> obNextFocus.orDefault()
                                        }
                                    },
                            ) {
                                Text(
                                    text = VesselI18n.tr("onboarding.skip"),
                                    color = palette.textMuted,
                                )
                            }
                        }

                        // Center stage — keyed by step so focus attaches deterministically on TV
                        androidx.compose.runtime.key(onboardingStep) {
                            val step = onboardingStep
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                                    .padding(vertical = 16.dp)
                                    .verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.Center,
                                horizontalAlignment = if (step == 1) Alignment.Start else Alignment.CenterHorizontally,
                            ) {
                                when (step) {
                                    1 -> {
                                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                            Text(
                                                text = VesselI18n.tr("onboarding.welcome_title"),
                                                style = MaterialTheme.typography.headlineLarge,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = palette.textPrimary,
                                            )
                                            Text(
                                                text = VesselI18n.tr("onboarding.welcome_desc"),
                                                style = MaterialTheme.typography.bodyLarge,
                                                color = palette.textMuted,
                                            )
                                        }
                                        Spacer(Modifier.height(if (isTv) 18.dp else 24.dp))

                                        Surface(
                                            shape = RoundedCornerShape(20.dp),
                                            color = palette.bgSurface.copy(alpha = 0.86f),
                                            border = BorderStroke(1.dp, palette.border),
                                            modifier = Modifier.fillMaxWidth(),
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(18.dp),
                                                verticalArrangement = Arrangement.spacedBy(12.dp),
                                            ) {
                                                Text(
                                                    text = VesselI18n.tr("settings.language"),
                                                    style = MaterialTheme.typography.labelLarge,
                                                    fontWeight = FontWeight.Bold,
                                                    color = palette.textMuted,
                                                )
                                                FlowRow(
                                                    modifier = Modifier.focusGroup(),
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                                ) {
                                                    langOptions.forEachIndexed { idx, (code, label) ->
                                                        val chipFocus = obLangFocuses[idx]
                                                        VesselFilterChip(
                                                            selected = locale == code,
                                                            onClick = { scope.launch { repo.setLocale(code) } },
                                                            label = label,
                                                            modifier = Modifier
                                                                .safeFocusRequester(chipFocus)
                                                                .focusProperties {
                                                                    up = obSkipFocus.orDefault()
                                                                    if (visibleThemes.isNotEmpty()) {
                                                                        down = firstThemeRef?.orDefault() ?: obNextFocus.orDefault()
                                                                    } else {
                                                                        down = obNextFocus.orDefault()
                                                                    }
                                                                },
                                                        )
                                                    }
                                                }
                                            }
                                        }

                                        Spacer(Modifier.height(14.dp))

                                        Surface(
                                            shape = RoundedCornerShape(20.dp),
                                            color = palette.bgSurface.copy(alpha = 0.86f),
                                            border = BorderStroke(1.dp, palette.border),
                                            modifier = Modifier.fillMaxWidth(),
                                        ) {
                                            Column(
                                                modifier = Modifier
                                                    .padding(18.dp)
                                                    .focusGroup(),
                                                verticalArrangement = Arrangement.spacedBy(12.dp),
                                            ) {
                                                Text(
                                                    text = VesselI18n.tr("settings.theme"),
                                                    style = MaterialTheme.typography.labelLarge,
                                                    fontWeight = FontWeight.Bold,
                                                    color = palette.textMuted,
                                                )
                                                val themeRows = visibleThemes.chunked(2)
                                                themeRows.forEachIndexed { rowIdx, rowThemes ->
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                                    ) {
                                                        rowThemes.forEachIndexed { colIdx, th ->
                                                            val flatIdx = rowIdx * 2 + colIdx
                                                            val cardFocus = obThemeFocuses.getOrNull(flatIdx)
                                                            val isSelected = theme.id == th.id
                                                            val upTarget = if (rowIdx > 0) {
                                                                obThemeFocuses.getOrNull(flatIdx - 2)?.orDefault() ?: preferredLangFocus.orDefault()
                                                            } else {
                                                                preferredLangFocus.orDefault()
                                                            }
                                                            val downTarget = if (rowIdx + 1 < themeRows.size && flatIdx + 2 < visibleThemes.size) {
                                                                obThemeFocuses.getOrNull(flatIdx + 2)?.orDefault() ?: obNextFocus.orDefault()
                                                            } else {
                                                                obNextFocus.orDefault()
                                                            }
                                                            val leftTarget = if (colIdx > 0) {
                                                                obThemeFocuses.getOrNull(flatIdx - 1)?.orDefault() ?: FocusRequester.Cancel
                                                            } else {
                                                                FocusRequester.Cancel
                                                            }
                                                            val rightTarget = if (colIdx + 1 < rowThemes.size && flatIdx + 1 < visibleThemes.size) {
                                                                obThemeFocuses.getOrNull(flatIdx + 1)?.orDefault() ?: FocusRequester.Cancel
                                                            } else {
                                                                FocusRequester.Cancel
                                                            }
                                                            Surface(
                                                                shape = RoundedCornerShape(14.dp),
                                                                color = th.toPalette().bgSurface,
                                                                border = BorderStroke(
                                                                    if (isSelected) 2.dp else 1.dp,
                                                                    if (isSelected) th.toPalette().accent else th.toPalette().border,
                                                                ),
                                                                modifier = Modifier
                                                                    .weight(1f)
                                                                    .clip(RoundedCornerShape(14.dp))
                                                                    .then(cardFocus?.let { Modifier.safeFocusRequester(it) } ?: Modifier)
                                                                    .vesselFocusBorder(RoundedCornerShape(14.dp))
                                                                    .focusProperties {
                                                                        up = upTarget
                                                                        down = downTarget
                                                                        left = leftTarget
                                                                        right = rightTarget
                                                                    }
                                                                    .clickable { repo.selectTheme(th.id) },
                                                            ) {
                                                                Row(
                                                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 14.dp),
                                                                    verticalAlignment = Alignment.CenterVertically,
                                                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                                ) {
                                                                    Box(
                                                                        modifier = Modifier
                                                                            .size(12.dp)
                                                                            .clip(CircleShape)
                                                                            .background(th.toPalette().accent),
                                                                    )
                                                                    Text(
                                                                        text = th.name,
                                                                        style = MaterialTheme.typography.labelLarge,
                                                                        fontWeight = FontWeight.SemiBold,
                                                                        color = th.toPalette().textPrimary,
                                                                        maxLines = 1,
                                                                        overflow = TextOverflow.Ellipsis,
                                                                    )
                                                                }
                                                            }
                                                        }
                                                        if (rowThemes.size == 1) {
                                                            Spacer(Modifier.weight(1f))
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    2 -> {
                                        Surface(
                                            shape = RoundedCornerShape(28.dp),
                                            color = palette.accent.copy(alpha = 0.16f),
                                            border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.34f)),
                                            modifier = Modifier.size(88.dp),
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(
                                                    imageVector = Icons.Default.Extension,
                                                    contentDescription = null,
                                                    tint = palette.accent,
                                                    modifier = Modifier.size(40.dp),
                                                )
                                            }
                                        }
                                        Spacer(Modifier.height(22.dp))
                                        Text(
                                            text = VesselI18n.tr("onboarding.plugins_title"),
                                            style = MaterialTheme.typography.headlineLarge,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = palette.textPrimary,
                                            textAlign = TextAlign.Center,
                                        )
                                        Spacer(Modifier.height(10.dp))
                                        Text(
                                            text = VesselI18n.tr("onboarding.plugins_desc"),
                                            style = MaterialTheme.typography.bodyLarge,
                                            color = palette.textMuted,
                                            textAlign = TextAlign.Center,
                                        )
                                        Spacer(Modifier.height(26.dp))
                                        Surface(
                                            shape = RoundedCornerShape(22.dp),
                                            color = palette.bgSurface.copy(alpha = 0.88f),
                                            border = BorderStroke(1.dp, palette.border),
                                            modifier = Modifier.fillMaxWidth(),
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(18.dp),
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                            ) {
                                                VesselButton(
                                                    onClick = {
                                                        repo.markOnboardingDone()
                                                        pushOverlay(OverlayRoute.Extensions())
                                                    },
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .safeFocusRequester(obStoreFocus)
                                                        .focusProperties {
                                                            up = obSkipFocus.orDefault()
                                                            down = obNextFocus.orDefault()
                                                            left = FocusRequester.Cancel
                                                            right = FocusRequester.Cancel
                                                        },
                                                ) {
                                                    Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                                                    Spacer(Modifier.width(8.dp))
                                                    Text(VesselI18n.tr("details.open_plugin_store"))
                                                }
                                                Text(
                                                    text = VesselI18n.tr("onboarding.plugins_hint"),
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = palette.textMuted,
                                                    textAlign = TextAlign.Center,
                                                )
                                            }
                                        }
                                    }

                                    else -> {
                                        Surface(
                                            shape = RoundedCornerShape(28.dp),
                                            color = palette.success.copy(alpha = 0.16f),
                                            border = BorderStroke(1.dp, palette.success.copy(alpha = 0.34f)),
                                            modifier = Modifier.size(88.dp),
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(
                                                    imageVector = Icons.Default.Check,
                                                    contentDescription = null,
                                                    tint = palette.success,
                                                    modifier = Modifier.size(42.dp),
                                                )
                                            }
                                        }
                                        Spacer(Modifier.height(22.dp))
                                        Text(
                                            text = VesselI18n.tr("onboarding.ready_title"),
                                            style = MaterialTheme.typography.headlineLarge,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = palette.textPrimary,
                                            textAlign = TextAlign.Center,
                                        )
                                        Spacer(Modifier.height(10.dp))
                                        Text(
                                            text = VesselI18n.tr("onboarding.ready_desc"),
                                            style = MaterialTheme.typography.bodyLarge,
                                            color = palette.textMuted,
                                            textAlign = TextAlign.Center,
                                        )
                                    }
                                }
                            }
                        }

                        // Bottom bar: Back & Next / Start
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            if (onboardingStep > 1) {
                                VesselOutlinedButton(
                                    onClick = { onboardingStep-- },
                                    modifier = Modifier
                                        .safeFocusRequester(obBackFocus)
                                        .focusProperties {
                                            left = FocusRequester.Cancel
                                            down = FocusRequester.Cancel
                                            right = obNextFocus.orDefault()
                                            up = if (onboardingStep == 2) obStoreFocus.orDefault() else obSkipFocus.orDefault()
                                        },
                                ) {
                                    Text(VesselI18n.tr("common.back"))
                                }
                            } else {
                                Spacer(Modifier.width(1.dp))
                            }
                            VesselButton(
                                onClick = {
                                    if (onboardingStep < 3) onboardingStep++ else repo.markOnboardingDone()
                                },
                                modifier = Modifier
                                    .safeFocusRequester(obNextFocus)
                                    .focusProperties {
                                        right = FocusRequester.Cancel
                                        down = FocusRequester.Cancel
                                        left = if (onboardingStep > 1) obBackFocus.orDefault() else FocusRequester.Cancel
                                        up = when (onboardingStep) {
                                            1 -> bottomThemeRef?.orDefault() ?: preferredLangFocus.orDefault()
                                            2 -> obStoreFocus.orDefault()
                                            else -> obSkipFocus.orDefault()
                                        }
                                    },
                            ) {
                                Text(
                                    if (onboardingStep < 3) VesselI18n.tr("onboarding.next")
                                    else VesselI18n.tr("onboarding.start_exploring"),
                                )
                            }
                        }
                    }
                }
            }

            prompts.firstOrNull()?.let { prompt ->
                DomainPromptDialog(
                    prompt = prompt,
                    onRespond = { allow, permanent ->
                        scope.launch { repo.respondDomainPrompt(prompt, allow, permanent) }
                    },
                )
            }

            val pendingUpdate = updateInfo
            if (showUpdateDialog && pendingUpdate != null && pendingUpdate.updateAvailable) {
                val palette = LocalVesselPalette.current
                AlertDialog(
                    onDismissRequest = { repo.dismissUpdateDialog() },
                    title = {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = VesselI18n.tr("settings.update_available"),
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.accent,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = pendingUpdate.releaseName,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = "v${pendingUpdate.currentVersion} → v${pendingUpdate.latestVersion}",
                                style = MaterialTheme.typography.labelLarge,
                                color = palette.textPrimary,
                                fontWeight = FontWeight.SemiBold,
                            )
                            pendingUpdate.assetName?.let { asset ->
                                Text(
                                    text = asset,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.textMuted,
                                )
                            }
                            if (downloadingUpdate) {
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        text = VesselI18n.trf(
                                            "settings.downloading_update",
                                            "file" to (pendingUpdate.assetName ?: "vessel.apk"),
                                            "percent" to (updatePercent ?: 0),
                                        ),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.textMuted,
                                    )
                                    if (updatePercent != null) {
                                        LinearProgressIndicator(
                                            progress = { (updatePercent ?: 0) / 100f },
                                            modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(999.dp)),
                                        )
                                    } else {
                                        LinearProgressIndicator(
                                            modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(999.dp)),
                                        )
                                    }
                                }
                            } else if (pendingUpdate.downloadUrl == null) {
                                Text(
                                    text = VesselI18n.tr("settings.update_asset_pending"),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textMuted,
                                )
                            } else {
                                Text(
                                    text = VesselI18n.tr("settings.play_protect_hint"),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textMuted,
                                )
                            }
                        }
                    },
                    confirmButton = {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            VesselOutlinedButton(
                                height = 32.dp,
                                onClick = { runCatching { uriHandler.openUri(pendingUpdate.htmlUrl) } },
                            ) {
                                Text(VesselI18n.tr("settings.open_releases"), style = MaterialTheme.typography.labelSmall)
                            }
                            if (pendingUpdate.downloadUrl != null) {
                                VesselButton(
                                    height = 32.dp,
                                    enabled = !downloadingUpdate,
                                    onClick = { scope.launch { repo.downloadAndInstallUpdate(pendingUpdate) } },
                                ) {
                                    Text(
                                        text = if (downloadingUpdate) {
                                            VesselI18n.tr("settings.downloading_short")
                                        } else {
                                            VesselI18n.trf("settings.install_update", "asset" to (pendingUpdate.assetName ?: "APK"))
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                    )
                                }
                            }
                        }
                    },
                    dismissButton = {
                        VesselTextButton(onClick = { repo.skipUpdateVersion(pendingUpdate.latestVersion) }) {
                            Text(VesselI18n.trf("settings.skip_version", "version" to "v${pendingUpdate.latestVersion}"))
                        }
                    },
                )
            }
        }
    }
}
