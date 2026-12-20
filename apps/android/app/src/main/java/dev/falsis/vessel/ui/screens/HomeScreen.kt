package dev.falsis.vessel.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DragIndicator
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Theaters
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.ViewCarousel
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import dev.falsis.vessel.data.PlaybackProgress
import dev.falsis.vessel.ui.components.ChallengePromptBanner
import dev.falsis.vessel.ui.components.parseChallengeRequiredError
import dev.falsis.vessel.ui.isNonCatalogPlugin
import dev.falsis.vessel.ui.theme.LocalIsTvDevice
import dev.falsis.vessel.ui.theme.LocalIsTvLayout
import dev.falsis.vessel.ui.theme.LocalVesselFloatingNavInset
import dev.falsis.vessel.ui.theme.LocalVesselUiTokens
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil3.compose.AsyncImage
import dev.falsis.vessel.data.ContinueWatchingEntry
import dev.falsis.vessel.data.Episode
import dev.falsis.vessel.data.HomeSection
import dev.falsis.vessel.data.HomeShelfResult
import dev.falsis.vessel.data.LibraryItem
import dev.falsis.vessel.data.MediaDetail
import dev.falsis.vessel.data.MediaRef
import dev.falsis.vessel.data.MediaSummary
import dev.falsis.vessel.data.ScreenWidgetPlacement
import dev.falsis.vessel.data.StoredIptvChannel
import dev.falsis.vessel.data.StreamResult
import dev.falsis.vessel.data.UiDslDocument
import dev.falsis.vessel.data.VesselRepository
import dev.falsis.vessel.ui.components.ContinueWatchingCard
import dev.falsis.vessel.ui.components.MediaPosterCard
import dev.falsis.vessel.ui.components.PluginDslComposeRenderer
import dev.falsis.vessel.ui.components.SafeFocusRequester
import dev.falsis.vessel.ui.components.TrailerPlayerDialog
import dev.falsis.vessel.ui.components.VesselPullToRefreshBox
import dev.falsis.vessel.ui.components.VesselButton
import dev.falsis.vessel.ui.components.VesselCompactIconButton
import dev.falsis.vessel.ui.components.VesselFilterChip
import dev.falsis.vessel.ui.components.VesselLogoMark
import dev.falsis.vessel.ui.components.VesselOutlinedButton
import dev.falsis.vessel.ui.components.VesselOutlinedTextField
import dev.falsis.vessel.ui.components.VesselTextButton
import dev.falsis.vessel.ui.components.isLandscapeCardRatio
import dev.falsis.vessel.ui.components.rememberSafeFocusRequester
import dev.falsis.vessel.ui.components.safeFocusRequester
import dev.falsis.vessel.ui.components.scaledAdaptiveCardMinSize
import dev.falsis.vessel.ui.components.vesselDpadInputEscape
import dev.falsis.vessel.ui.components.vesselFocusBorder
import dev.falsis.vessel.ui.i18n.VesselI18n
import dev.falsis.vessel.ui.isLiveTvPlugin
import dev.falsis.vessel.ui.resolveLiveGroupName
import dev.falsis.vessel.ui.theme.LocalFloatingTopBarActive
import dev.falsis.vessel.ui.theme.LocalTopBarEnabled
import dev.falsis.vessel.ui.theme.LocalVesselNestedScroll
import dev.falsis.vessel.ui.theme.LocalVesselPalette
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.util.Locale
import kotlin.math.abs
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.util.Log
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalContext
import dev.falsis.vessel.data.LocalPlaybackBundle
import dev.falsis.vessel.data.StoredDownload
import dev.falsis.vessel.ui.components.vesselTopSafeInset

internal fun isDeviceOffline(context: Context): Boolean {
    val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
    val network = cm.activeNetwork ?: return true
    val caps = cm.getNetworkCapabilities(network) ?: return true
    return !caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
}

@Composable
internal fun rememberIsDeviceOffline(): androidx.compose.runtime.MutableState<Boolean> {
    val context = LocalContext.current
    val state = remember { mutableStateOf(isDeviceOffline(context)) }
    DisposableEffect(context) {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        if (cm == null) {
            onDispose {}
        } else {
            val callback = object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) {
                    state.value = isDeviceOffline(context)
                }

                override fun onLost(network: Network) {
                    state.value = isDeviceOffline(context)
                }

                override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
                    state.value = !networkCapabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                }
            }
            runCatching { cm.registerDefaultNetworkCallback(callback) }
            onDispose {
                runCatching { cm.unregisterNetworkCallback(callback) }
            }
        }
    }
    return state
}

@Composable
internal fun VesselOfflineEmptyScreen(
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalVesselPalette.current
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(palette.bgBase)
            .vesselTopSafeInset()
            .padding(horizontal = 28.dp, vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterVertically),
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = palette.bgElevated,
            border = BorderStroke(1.dp, palette.border.copy(alpha = 0.65f)),
            shadowElevation = 8.dp,
        ) {
            Box(
                modifier = Modifier.padding(18.dp),
                contentAlignment = Alignment.Center,
            ) {
                VesselLogoMark(modifier = Modifier.size(64.dp))
            }
        }
        Text(
            text = VesselI18n.tr("home.offline_title"),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
        )
        Text(
            text = VesselI18n.tr("home.offline_desc"),
            style = MaterialTheme.typography.bodyMedium,
            color = palette.textMuted,
            textAlign = TextAlign.Center,
        )
        VesselButton(onClick = onRetry) {
            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(VesselI18n.tr("common.refresh"))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    repo: VesselRepository,
    isActive: Boolean = true,
    heroEntryFocusRequester: SafeFocusRequester? = null,
    openFeedsSignal: Boolean = false,
    onConsumeFeedsSignal: () -> Unit = {},
    onOpenDetails: (pluginId: String, nativeId: String) -> Unit,
    onResumeEntry: (ContinueWatchingEntry) -> Unit,
    onPlayHero: (
        pluginId: String,
        nativeId: String,
        detail: MediaDetail,
        episode: Episode,
        streamResult: StreamResult,
        streamIndex: Int,
        startPosMs: Long,
    ) -> Unit,
    onOpenExtensions: () -> Unit,
    onOpenSearch: () -> Unit = {},
    onPlayOffline: (StoredDownload, LocalPlaybackBundle, Long) -> Unit = { _, _, _ -> },
) {
    val context = LocalContext.current
    val palette = LocalVesselPalette.current
    val scope = rememberCoroutineScope()
    val nestedScrollConn = LocalVesselNestedScroll.current
    val topBarActive = LocalTopBarEnabled.current
    val floatingTopBarActive = LocalFloatingTopBarActive.current
    val isReady by repo.isReady.collectAsState()
    val initError by repo.initError.collectAsState()
    val plugins by repo.plugins.collectAsState()
    val prefs by repo.uiPreferences.collectAsState()
    val loading by repo.homeFeedLoading.collectAsState()
    val shelves by repo.homeFeedShelves.collectAsState()
    val continueWatching by repo.continueWatching.collectAsState()
    val libraryStats by repo.libraryStats.collectAsState()
    val engineInfo by repo.engineInfo.collectAsState()

    var isOffline by remember { mutableStateOf(isDeviceOffline(context)) }
    var offlineDownloads by remember { mutableStateOf<List<StoredDownload>>(emptyList()) }
    var launchingOfflineId by remember { mutableStateOf<String?>(null) }

    DisposableEffect(context) {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        if (cm == null) {
            onDispose {}
        } else {
            val callback = object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) {
                    isOffline = isDeviceOffline(context)
                }

                override fun onLost(network: Network) {
                    isOffline = isDeviceOffline(context)
                }

                override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
                    isOffline = !networkCapabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                }
            }
            runCatching { cm.registerDefaultNetworkCallback(callback) }
            onDispose {
                runCatching { cm.unregisterNetworkCallback(callback) }
            }
        }
    }

    var launchingHeroKey by remember { mutableStateOf<String?>(null) }
    var showFeedsModal by remember { mutableStateOf(false) }
    var activeHeroTrailer by remember { mutableStateOf<Pair<String, String>?>(null) }
    var recentIptvChannels by remember { mutableStateOf<List<StoredIptvChannel>>(emptyList()) }
    var libraryPool by remember { mutableStateOf<List<LibraryItem>>(emptyList()) }
    var randomPick by remember { mutableStateOf<Pair<String, MediaSummary>?>(null) }

    LaunchedEffect(openFeedsSignal) {
        if (openFeedsSignal) {
            showFeedsModal = true
            onConsumeFeedsSignal()
        }
    }

    val studioState by repo.studioState.collectAsState()
    val isTvStudio = LocalIsTvDevice.current
    val activeStudioProfile = remember(studioState) {
        studioState.profiles.firstOrNull { it.id == studioState.activeProfileId }
            ?: studioState.profiles.firstOrNull()
    }
    val activeStudioWidgets = remember(activeStudioProfile, isTvStudio) {
        val bp = if (isTvStudio) activeStudioProfile?.tvBlueprint else activeStudioProfile?.mobileBlueprint
        bp?.widgets?.filter { it.screen == "home" }?.sortedBy { it.order } ?: emptyList()
    }
    val visibleHomeWidgets = remember(activeStudioWidgets) {
        activeStudioWidgets.filter { it.visible }
    }
    val cardCornerDp = remember(activeStudioProfile) {
        (activeStudioProfile?.appearance?.borderRadiusPx ?: 12).coerceIn(4, 24).dp
    }
    val customPluginHomeWidgets = remember(visibleHomeWidgets) {
        visibleHomeWidgets.filter { it.widgetId.startsWith("plugin:") }
    }
    val studioDslDocs = remember { mutableStateMapOf<String, UiDslDocument>() }
    LaunchedEffect(customPluginHomeWidgets) {
        customPluginHomeWidgets.forEach { w ->
            val parts = w.widgetId.split(":")
            if (parts.size >= 3 && !studioDslDocs.containsKey(w.instanceId)) {
                val pid = parts[1]
                val mid = parts.drop(2).joinToString(":")
                runCatching { repo.renderPluginUiModule(pid, mid) }
                    .getOrNull()
                    ?.let { studioDslDocs[w.instanceId] = it }
            }
        }
    }
    var editingCwEntry by remember { mutableStateOf<ContinueWatchingEntry?>(null) }
    var heroSourceModal by remember {
        mutableStateOf<HeroSourcePromptState?>(null)
    }
    val heroDetails = remember { mutableStateMapOf<String, MediaDetail>() }
    fun cacheHeroDetail(key: String, detail: MediaDetail) {
        if (!heroDetails.containsKey(key) && heroDetails.size >= 24) {
            heroDetails.keys.firstOrNull()?.let { heroDetails.remove(it) }
        }
        heroDetails[key] = detail
    }

    fun watchHeroNow(pluginId: String, nativeId: String) {
        val key = "$pluginId:$nativeId"
        if (launchingHeroKey != null) return
        launchingHeroKey = key
        scope.launch {
            runCatching {
                val loadedDetail = heroDetails[key] ?: repo.getDetails(pluginId, nativeId).also {
                    cacheHeroDetail(key, it)
                }
                val cwEntry = continueWatching.firstOrNull {
                    it.progress.media.pluginId == pluginId && it.progress.media.nativeId == nativeId
                }
                val progRows = runCatching { repo.listMediaWatchProgress(pluginId, nativeId) }.getOrDefault(emptyList())
                val latestInProgress = progRows.filter { !it.completed }.maxByOrNull { it.lastWatchedAt }
                val targetEp = cwEntry?.let { cw ->
                    loadedDetail.episodes.firstOrNull { it.streamId == cw.progress.streamId }
                        ?: loadedDetail.episodes.firstOrNull {
                            it.season == cw.progress.season && it.episode == cw.progress.episode
                        }
                } ?: latestInProgress?.let { p ->
                    loadedDetail.episodes.firstOrNull { it.streamId == p.streamId }
                        ?: loadedDetail.episodes.firstOrNull { it.season == p.season && it.episode == p.episode }
                } ?: loadedDetail.episodes.firstOrNull()
                    ?: if (loadedDetail.type == "movie") {
                        Episode(
                            streamId = loadedDetail.nativeId,
                            season = 1,
                            episode = 1,
                            title = loadedDetail.title,
                        )
                    } else {
                        null
                    }

                if (targetEp == null) {
                    repo.notify(VesselI18n.tr("details.no_episodes"))
                    return@runCatching
                }
                val sr = repo.getStreamsWithLinked(
                    pluginId = pluginId,
                    nativeId = nativeId,
                    episodeId = targetEp.streamId,
                    season = targetEp.season,
                    episode = targetEp.episode,
                    absoluteEpisode = targetEp.absoluteEpisode,
                    isMovie = loadedDetail.type == "movie",
                )
                if (sr.streams.isEmpty()) {
                    repo.notify(VesselI18n.tr("details.no_streams"))
                    return@runCatching
                }
                val resumePos = when {
                    cwEntry != null && !cwEntry.progress.completed && cwEntry.progress.streamId == targetEp.streamId ->
                        cwEntry.progress.positionMs
                    latestInProgress != null && latestInProgress.streamId == targetEp.streamId ->
                        latestInProgress.positionMs
                    else -> 0L
                }
                val defaultPlayable = sr.streams.indexOfFirst { it.isDefault && !it.needsExtractor && it.kind != "embed" }
                val firstPlayable = sr.streams.indexOfFirst { !it.needsExtractor && it.kind != "embed" }
                val bestIdx = if (defaultPlayable >= 0) defaultPlayable else firstPlayable
                val askAlways = prefs.playback.clickBehavior == "always_ask_source" && sr.streams.size > 1
                if (askAlways || bestIdx < 0) {
                    heroSourceModal = HeroSourcePromptState(
                        pluginId = pluginId,
                        nativeId = nativeId,
                        detail = loadedDetail,
                        episode = targetEp,
                        streamResult = sr,
                        resumePosMs = resumePos,
                    )
                } else {
                    onPlayHero(pluginId, nativeId, loadedDetail, targetEp, sr, bestIdx, resumePos)
                }
            }.onFailure {
                repo.notifyError(it, "Failed to start playback")
            }
            launchingHeroKey = null
        }
    }

    val enabledPlugins = remember(plugins) { plugins.filter { it.enabled } }
    val livePluginIds = remember(plugins) { plugins.filter(::isLiveTvPlugin).map { it.manifest.id }.toSet() }
    val homeEligiblePlugins = remember(enabledPlugins) {
        enabledPlugins.filterNot { isLiveTvPlugin(it) || isNonCatalogPlugin(it) }
    }
    val homeEligibleIds = remember(homeEligiblePlugins) { homeEligiblePlugins.map { it.manifest.id } }
    val pluginNameById = remember(plugins) {
        plugins.associate { it.manifest.id to it.manifest.name }
    }
    val effectiveHomeIds = remember(homeEligiblePlugins, prefs.home.selectedPlugins) {
        val eligibleSet = homeEligiblePlugins.map { it.manifest.id }.toSet()
        val explicit = prefs.home.selectedPlugins
        when {
            explicit == null -> pickDefaultStarterPlugins(homeEligiblePlugins)
            explicit.isEmpty() -> emptyList()
            else -> explicit.filter { it in eligibleSet }
        }
    }
    val effectiveHeroIds = remember(homeEligibleIds, prefs.home.heroPlugins) {
        val eligibleSet = homeEligibleIds.toSet()
        prefs.home.heroPlugins?.filter { it in eligibleSet }.orEmpty()
    }
    val orderedShelves = remember(shelves, effectiveHomeIds, livePluginIds) {
        val allowed = effectiveHomeIds.toSet()
        shelves
            .filter { it.pluginId in allowed && it.pluginId !in livePluginIds }
            .map { shelf ->
                shelf.copy(
                    sections = shelf.sections
                        .map { sec -> sec.copy(items = sec.items.filterNot { it.type == "live" }) }
                        .filter { it.items.isNotEmpty() },
                )
            }
            .sortedBy {
                val idx = effectiveHomeIds.indexOf(it.pluginId)
                if (idx == -1) Int.MAX_VALUE else idx
            }
    }
    val orderedCatalogs = remember(
        shelves,
        effectiveHomeIds,
        livePluginIds,
        prefs.home.catalogOrder,
        prefs.home.hiddenSections,
    ) {
        buildOrderedCatalogRows(
            shelves = shelves,
            allowedPluginOrder = effectiveHomeIds,
            livePluginIds = livePluginIds,
            catalogOrder = prefs.home.catalogOrder,
            hiddenSections = prefs.home.hiddenSections,
            includeHidden = false,
        )
    }

    suspend fun loadHome(forceRefresh: Boolean = false) {
        if (initError != null) return
        val currentlyOffline = isDeviceOffline(context)
        isOffline = currentlyOffline
        runCatching { repo.refreshContinueWatching(prefs.home.continueWatchingLimit) }
            .onFailure { Log.e("VesselHome", "listContinueWatching failed", it) }
        runCatching {
            offlineDownloads = repo.listDownloads().filter { it.status == "completed" }
        }
        if (currentlyOffline) return
        if (forceRefresh) {
            runCatching { repo.clearRuntimeCaches() }
        }
        runCatching { repo.refreshLibraryStats() }
        runCatching { libraryPool = repo.listLibrary() }
        runCatching {
            val profiles = repo.listIptvProfiles()
            if (profiles.isNotEmpty()) {
                val favs = repo.searchIptvChannels(profiles.first().id, favoritesOnly = true)
                recentIptvChannels = favs.ifEmpty { repo.searchIptvChannels(profiles.first().id, favoritesOnly = false) }.take(12)
            }
        }
        val targetFeedIds = (effectiveHomeIds + effectiveHeroIds).distinct()
        repo.loadHomeFeedsProgressive(targetFeedIds, forceRefresh = forceRefresh)
    }

    LaunchedEffect(isReady, effectiveHomeIds, effectiveHeroIds, isOffline) {
        if (isReady) loadHome(forceRefresh = false)
    }

    LaunchedEffect(repo) {
        repo.metadataEnriched.collect { ev ->
            val key = "${ev.pluginId}:${ev.nativeId}"
            cacheHeroDetail(key, ev.detail)
        }
    }

    val spotlightPool: List<SpotlightHeroItem> = remember(shelves, orderedShelves, effectiveHeroIds, livePluginIds) {
        val heroFilter = effectiveHeroIds.toSet()
        val nonLiveShelves = shelves.filter { it.pluginId !in livePluginIds }
        val filteredShelves = if (heroFilter.isNotEmpty()) {
            val matched = nonLiveShelves.filter { it.pluginId in heroFilter }
            if (matched.isNotEmpty()) matched else orderedShelves
        } else {
            orderedShelves.ifEmpty { nonLiveShelves }
        }
        val allCandidates = filteredShelves.flatMap { shelf ->
            shelf.sections.flatMap { sec ->
                sec.items.mapNotNull { item ->
                    val pid = item.pluginId ?: shelf.pluginId
                    if (item.type == "live" || pid in livePluginIds) null
                    else SpotlightHeroItem(
                        summary = item,
                        pluginId = pid,
                        pluginName = shelf.pluginName,
                    )
                }
            }
        }
        val withPoster = allCandidates.filter { !it.summary.poster.isNullOrBlank() }
        val pool = withPoster.ifEmpty { allCandidates }
        pool.distinctBy { "${it.pluginId}:${it.summary.nativeId}" }.take(6)
    }

    val visibleContinueWatching = remember(continueWatching, livePluginIds) {
        continueWatching.filterNot {
            it.mediaType == "live" || it.progress.media.pluginId in livePluginIds
        }
    }
    val hasEnabledPlugins = homeEligibleIds.isNotEmpty()

    val heroPlacement = visibleHomeWidgets.firstOrNull { it.widgetId == "core.home.hero" }
    val heroButtonsList = remember(heroPlacement) {
        val obj = heroPlacement?.config as? JsonObject
        obj?.get("buttons")?.let { el ->
            runCatching { el.jsonArray.mapNotNull { it.jsonPrimitive.content } }.getOrNull()
        } ?: listOf("watch", "details", "trailer")
    }
    val showHeroWidget = prefs.home.heroBanner != "hidden"
    // Widgets are permanently removed on Android: always render ONLY the 3 core Home sections
    // regardless of any legacy widget entries remaining in SQLite / StudioState.
    val effectiveHomeLayoutWidgets = remember {
        listOf(
            ScreenWidgetPlacement(instanceId = "core-hero", widgetId = "core.home.hero", order = 0),
            ScreenWidgetPlacement(instanceId = "core-cw", widgetId = "core.home.continue_watching", order = 1),
            ScreenWidgetPlacement(instanceId = "core-cat", widgetId = "core.home.plugin_catalogs", order = 2),
        )
    }
    var isPullRefreshing by remember { mutableStateOf(false) }
    val floatingFeedsFocus = rememberSafeFocusRequester()

    VesselPullToRefreshBox(
        enabled = !LocalIsTvDevice.current && !LocalIsTvLayout.current,
        isRefreshing = isPullRefreshing,
        onRefresh = {
            if (!isPullRefreshing) {
                isPullRefreshing = true
                scope.launch {
                    try {
                        kotlinx.coroutines.withTimeoutOrNull(12_000L) {
                            loadHome(forceRefresh = true)
                        }
                    } finally {
                        isPullRefreshing = false
                    }
                }
            }
        },
        modifier = Modifier
            .fillMaxSize()
            .background(palette.bgBase),
    ) {
        if (isOffline) {
            val offlineCw = visibleContinueWatching.take(prefs.home.continueWatchingLimit.coerceAtLeast(1))
            if (offlineCw.isEmpty() && offlineDownloads.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .vesselTopSafeInset()
                        .padding(horizontal = 28.dp, vertical = 48.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterVertically),
                ) {
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = palette.bgElevated,
                        border = BorderStroke(1.dp, palette.border.copy(alpha = 0.65f)),
                        shadowElevation = 8.dp,
                    ) {
                        Box(
                            modifier = Modifier.padding(18.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            VesselLogoMark(modifier = Modifier.size(64.dp))
                        }
                    }
                    Text(
                        text = VesselI18n.tr("home.offline_title"),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        text = VesselI18n.tr("home.offline_desc"),
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textMuted,
                        textAlign = TextAlign.Center,
                    )
                    VesselButton(
                        onClick = { scope.launch { loadHome(forceRefresh = true) } },
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(VesselI18n.tr("common.refresh"))
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .vesselTopSafeInset()
                        .then(nestedScrollConn?.let { Modifier.nestedScroll(it) } ?: Modifier),
                    contentPadding = PaddingValues(top = 14.dp, bottom = 28.dp + LocalVesselFloatingNavInset.current),
                    verticalArrangement = Arrangement.spacedBy(20.dp),
                ) {
                    item(key = "offline-mode-banner") {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = palette.bgElevated,
                            border = BorderStroke(1.dp, palette.border.copy(alpha = 0.65f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(
                                        Icons.Default.WifiOff,
                                        contentDescription = null,
                                        tint = palette.accent,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Text(
                                        text = VesselI18n.tr("home.offline_mode"),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = palette.accent,
                                    )
                                }
                                VesselTextButton(
                                    onClick = { scope.launch { loadHome(forceRefresh = true) } },
                                    height = 30.dp,
                                ) {
                                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(14.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(VesselI18n.tr("common.refresh"))
                                }
                            }
                        }
                    }

                    if (offlineCw.isNotEmpty()) {
                        item(key = "offline-cw") {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(
                                    text = VesselI18n.tr("home.continue_watching"),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 16.dp),
                                )
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = 16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    items(offlineCw, key = { "${it.progress.media.pluginId}:${it.progress.media.nativeId}" }) { entry ->
                                        val matchedOfflineDl = remember(offlineDownloads, entry) {
                                            dev.falsis.vessel.data.OfflineProgressHelper.findMatchingDownload(offlineDownloads, entry)
                                        }
                                        ContinueWatchingCard(
                                            entry = entry,
                                            cwStyle = prefs.continueWatchingStyle,
                                            onResume = {
                                                if (matchedOfflineDl != null && launchingOfflineId == null) {
                                                    launchingOfflineId = matchedOfflineDl.id
                                                    scope.launch {
                                                        runCatching { repo.prepareLocalDownloadPlayback(matchedOfflineDl.id) }
                                                            .onSuccess { bundle ->
                                                                val resumePos = if (entry.progress.completed) 0L else entry.progress.positionMs
                                                                onPlayOffline(matchedOfflineDl, bundle, resumePos)
                                                            }
                                                            .onFailure { repo.notifyError(it, "Offline playback failed") }
                                                        launchingOfflineId = null
                                                    }
                                                } else if (matchedOfflineDl == null) {
                                                    repo.notify(VesselI18n.tr("home.offline_not_downloaded"))
                                                }
                                            },
                                            onGoToDetails = {
                                                if (matchedOfflineDl != null && launchingOfflineId == null) {
                                                    launchingOfflineId = matchedOfflineDl.id
                                                    scope.launch {
                                                        runCatching { repo.prepareLocalDownloadPlayback(matchedOfflineDl.id) }
                                                            .onSuccess { bundle ->
                                                                val resumePos = if (entry.progress.completed) 0L else entry.progress.positionMs
                                                                onPlayOffline(matchedOfflineDl, bundle, resumePos)
                                                            }
                                                            .onFailure { repo.notifyError(it, "Offline playback failed") }
                                                        launchingOfflineId = null
                                                    }
                                                } else {
                                                    repo.notify(VesselI18n.tr("home.offline_not_downloaded"))
                                                }
                                            },
                                            onEdit = { editingCwEntry = entry },
                                            onRemove = {
                                                scope.launch {
                                                    repo.deleteWatchProgress(
                                                        entry.progress.media.pluginId,
                                                        entry.progress.media.nativeId,
                                                    )
                                                    repo.refreshContinueWatching(prefs.home.continueWatchingLimit)
                                                }
                                            },
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (offlineDownloads.isNotEmpty()) {
                        item(key = "offline-downloads-header") {
                            Text(
                                text = VesselI18n.tr("downloads.title"),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 16.dp),
                            )
                        }
                        items(offlineDownloads, key = { "offline-dl:${it.id}" }) { dl ->
                            val dlProgress = remember(continueWatching, dl) {
                                dev.falsis.vessel.data.OfflineProgressHelper.findProgressForDownload(continueWatching, dl)
                            }
                            val dlPct = remember(continueWatching, dl) {
                                dev.falsis.vessel.data.OfflineProgressHelper.downloadProgressPercent(continueWatching, dl)
                            }
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = palette.bgSurface,
                                border = BorderStroke(1.dp, palette.border.copy(alpha = 0.6f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .vesselFocusBorder(RoundedCornerShape(14.dp))
                                    .clickable(enabled = launchingOfflineId == null) {
                                        onOpenDetails(dl.pluginId, dl.nativeId)
                                    },
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = palette.accent.copy(alpha = 0.16f),
                                        modifier = Modifier.size(40.dp),
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            if (launchingOfflineId == dl.id) {
                                                CircularProgressIndicator(
                                                    modifier = Modifier.size(18.dp),
                                                    strokeWidth = 2.dp,
                                                    color = palette.accent,
                                                )
                                            } else {
                                                Icon(
                                                    Icons.Default.PlayArrow,
                                                    contentDescription = VesselI18n.tr("downloads.play_offline"),
                                                    tint = palette.accent,
                                                    modifier = Modifier.size(22.dp),
                                                )
                                            }
                                        }
                                    }
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text(
                                            text = dl.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        val baseSub = if (dl.season != null && dl.episode != null) {
                                            "S${dl.season} · E${dl.episode}"
                                        } else {
                                            dl.streamLabel ?: VesselI18n.tr("downloads.play_offline")
                                        }
                                        Text(
                                            text = if (dlPct > 0) "$baseSub · $dlPct%" else baseSub,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = palette.textMuted,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        if (dlPct > 0) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(3.dp)
                                                    .clip(RoundedCornerShape(999.dp))
                                                    .background(palette.border.copy(alpha = 0.55f)),
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxWidth(dlPct / 100f)
                                                        .height(3.dp)
                                                        .clip(RoundedCornerShape(999.dp))
                                                        .background(palette.accent),
                                                )
                                            }
                                        }
                                    }
                                    Icon(
                                        Icons.Default.Download,
                                        contentDescription = null,
                                        tint = palette.textMuted,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        } else {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .then(nestedScrollConn?.let { Modifier.nestedScroll(it) } ?: Modifier),
            contentPadding = PaddingValues(bottom = 24.dp + LocalVesselFloatingNavInset.current),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
        // Native FFI warning banner if .so isn't built yet
        initError?.let { err ->
            item {
                Surface(
                    color = palette.danger.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(VesselI18n.tr("home.engine_setup_required"), fontWeight = FontWeight.Bold, color = palette.danger)
                        Text(err, style = MaterialTheme.typography.bodySmall, color = palette.textPrimary)
                    }
                }
            }
        }

        if (hasEnabledPlugins && !showHeroWidget && !topBarActive) {
            item(key = "home-nohero-bar") {
                val topTokens = LocalVesselUiTokens.current
                val feedsBtnFocus = rememberSafeFocusRequester()
                val refreshBtnFocus = rememberSafeFocusRequester()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .windowInsetsPadding(WindowInsets.statusBarsIgnoringVisibility.union(WindowInsets.displayCutout))
                        .padding(start = 16.dp, top = 12.dp, end = 16.dp, bottom = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    VesselOutlinedButton(
                        onClick = { showFeedsModal = true },
                        height = topTokens.smallIconButtonSize,
                        contentPadding = PaddingValues(horizontal = 11.dp, vertical = 0.dp),
                        modifier = Modifier
                            .safeFocusRequester(feedsBtnFocus)
                            .focusProperties { right = refreshBtnFocus.orDefault() },
                    ) {
                        Icon(Icons.Default.Tune, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("${VesselI18n.tr("home.feeds")} (${effectiveHomeIds.size})", style = MaterialTheme.typography.labelMedium)
                    }
                    VesselCompactIconButton(
                        onClick = { scope.launch { loadHome(forceRefresh = true) } },
                        size = topTokens.smallIconButtonSize,
                        containerColor = palette.bgSurface,
                        borderColor = palette.border.copy(alpha = 0.65f),
                        modifier = Modifier
                            .safeFocusRequester(refreshBtnFocus)
                            .focusProperties { left = feedsBtnFocus.orDefault() },
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = VesselI18n.tr("common.refresh"), modifier = Modifier.size(16.dp))
                    }
                }
            }
        }

        if (!hasEnabledPlugins) {
            item(key = "home-no-plugins") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 72.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    VesselLogoMark(modifier = Modifier.size(56.dp))
                    Text(
                        text = VesselI18n.tr("home.hero_title"),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        text = VesselI18n.tr("home.empty_plugins"),
                        color = palette.textMuted,
                        textAlign = TextAlign.Center,
                    )
                    VesselButton(onClick = onOpenExtensions) {
                        Text(VesselI18n.tr("nav.extensions"))
                    }
                }
            }
        }

        effectiveHomeLayoutWidgets.forEach { studioWidget ->
            when (studioWidget.widgetId) {
                "core.home.hero" -> if (hasEnabledPlugins && prefs.home.heroBanner != "hidden") {
            item(key = "spotlight-hero") {
                val isTv = LocalIsTvDevice.current
                val isTvLayout = LocalIsTvLayout.current
                val isMobilePortraitHero = !isTv && !isTvLayout
                val heroHeight = when {
                    prefs.home.heroBanner == "compact" -> if (isMobilePortraitHero) 340.dp else 280.dp
                    isMobilePortraitHero -> 530.dp
                    else -> 400.dp
                }
                val heroTopTokens = LocalVesselUiTokens.current
                val heroPrevFocus = heroEntryFocusRequester ?: rememberSafeFocusRequester()
                val heroNextFocus = rememberSafeFocusRequester()
                val feedsBtnFocus = rememberSafeFocusRequester()
                val refreshBtnFocus = rememberSafeFocusRequester()
                val heroWatchFocus = rememberSafeFocusRequester()
                val heroInfoFocus = rememberSafeFocusRequester()
                var heroNavHasFocus by remember { mutableStateOf(false) }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(heroHeight)
                        .animateContentSize(tween(280, easing = FastOutSlowInEasing))
                        .background(palette.bgSurface),
                ) {
                    if (spotlightPool.isNotEmpty()) {
                        val poolCount = spotlightPool.size
                        val loopEnabled = poolCount > 1
                        val virtualCount = if (loopEnabled) poolCount * 1000 else 1
                        val initialVirtualPage = if (loopEnabled) poolCount * 500 else 0
                        val pagerState = rememberPagerState(
                            initialPage = initialVirtualPage,
                            pageCount = { virtualCount },
                        )

                        // Key ONLY on settledPage & poolCount so starting animateScrollToPage does NOT cancel itself via isScrollInProgress.
                        LaunchedEffect(poolCount, pagerState.settledPage, heroNavHasFocus, prefs.home.heroAutoPlayTrailer, isActive) {
                            if (!loopEnabled || !isActive || heroNavHasFocus) return@LaunchedEffect
                            val activeLogical = ((pagerState.settledPage % poolCount) + poolCount) % poolCount
                            val activeHero = spotlightPool.getOrNull(activeLogical)
                            val activeDetail = activeHero?.let { heroDetails["${it.pluginId}:${it.summary.nativeId}"] }
                            val waitMs = if (prefs.home.heroAutoPlayTrailer && !activeDetail?.trailerUrl.isNullOrBlank()) {
                                12500L
                            } else {
                                5300L
                            }
                            delay(waitMs)
                            while (pagerState.isScrollInProgress) {
                                delay(150)
                            }
                            val next = (pagerState.settledPage + 1).coerceAtMost(virtualCount - 1)
                            pagerState.animateScrollToPage(
                                page = next,
                                animationSpec = tween(durationMillis = 820, easing = FastOutSlowInEasing),
                            )
                        }

                        HorizontalPager(
                            state = pagerState,
                            beyondViewportPageCount = 1,
                            modifier = Modifier.fillMaxSize(),
                        ) { page ->
                            val logicalIdx = ((page % poolCount) + poolCount) % poolCount
                            val hero = spotlightPool[logicalIdx]
                            val detailKey = "${hero.pluginId}:${hero.summary.nativeId}"
                            val detail = heroDetails[detailKey]

                            LaunchedEffect(detailKey) {
                                if (!heroDetails.containsKey(detailKey)) {
                                    runCatching { repo.getDetails(hero.pluginId, hero.summary.nativeId) }
                                        .onSuccess { cacheHeroDetail(detailKey, it) }
                                }
                            }

                            val fallbackUrl = detail?.poster?.takeIf { it.isNotBlank() } ?: hero.summary.poster
                            val backdropUrl = detail?.backdrop?.takeIf { it.isNotBlank() && it != fallbackUrl }

                            // Slow cinematic Ken Burns zoom on the active slide
                            val zoomAnim = remember(page) { Animatable(1.01f) }
                            val isActiveSlide = pagerState.settledPage == page
                            LaunchedEffect(isActiveSlide, page, poolCount, isActive) {
                                if (isActiveSlide && isActive) {
                                    zoomAnim.snapTo(1.01f)
                                    zoomAnim.animateTo(
                                        targetValue = 1.08f,
                                        animationSpec = tween(durationMillis = 5200, easing = LinearEasing),
                                    )
                                } else {
                                    zoomAnim.snapTo(1.01f)
                                }
                            }

                            val pageOffset = ((pagerState.currentPage - page) + pagerState.currentPageOffsetFraction)
                            val slideAlpha = (1f - abs(pageOffset) * 0.42f).coerceIn(0.45f, 1f)

                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(RoundedCornerShape(0.dp))
                                    .then(
                                        if (isTv) Modifier
                                        else Modifier.clickable { onOpenDetails(hero.pluginId, hero.summary.nativeId) },
                                    ),
                            ) {
                                if (!fallbackUrl.isNullOrBlank()) {
                                    AsyncImage(
                                        model = fallbackUrl,
                                        contentDescription = hero.summary.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .graphicsLayer {
                                                scaleX = zoomAnim.value
                                                scaleY = zoomAnim.value
                                                translationX = pageOffset * size.width * 0.14f
                                                alpha = slideAlpha
                                            },
                                    )
                                }
                                AnimatedVisibility(
                                    visible = !backdropUrl.isNullOrBlank(),
                                    enter = fadeIn(tween(500, easing = FastOutSlowInEasing)),
                                    exit = fadeOut(tween(300)),
                                    modifier = Modifier.fillMaxSize(),
                                ) {
                                    if (!backdropUrl.isNullOrBlank()) {
                                        AsyncImage(
                                            model = backdropUrl,
                                            contentDescription = hero.summary.title,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .graphicsLayer {
                                                    scaleX = zoomAnim.value
                                                    scaleY = zoomAnim.value
                                                    translationX = pageOffset * size.width * 0.14f
                                                    alpha = slideAlpha
                                                },
                                        )
                                    }
                                }
                                if (fallbackUrl.isNullOrBlank() && backdropUrl.isNullOrBlank()) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(
                                                Brush.linearGradient(
                                                    listOf(
                                                        palette.accent.copy(alpha = 0.28f),
                                                        palette.bgElevated,
                                                        palette.bgBase,
                                                    ),
                                                ),
                                            ),
                                    )
                                }

                                // Subtle top scrim for floating status / action controls
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(88.dp)
                                        .align(Alignment.TopCenter)
                                        .background(
                                            Brush.verticalGradient(
                                                listOf(Color.Black.copy(alpha = 0.56f), Color.Transparent),
                                            ),
                                        ),
                                )

                                // Seamless bottom gradient dissolving into bgBase
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(
                                            Brush.verticalGradient(
                                                0.0f to Color.Transparent,
                                                0.32f to Color.Transparent,
                                                0.58f to palette.bgBase.copy(alpha = if (!isTv && !isTvLayout) 0.42f else 0.30f),
                                                0.82f to palette.bgBase.copy(alpha = 0.88f),
                                                1.0f to palette.bgBase,
                                            ),
                                        ),
                                )

                                val useCenteredShowcase = !isTv && !isTvLayout
                                Column(
                                    modifier = Modifier
                                        .align(if (useCenteredShowcase) Alignment.BottomCenter else Alignment.BottomStart)
                                        .fillMaxWidth()
                                        .padding(
                                            start = 20.dp,
                                            end = 20.dp,
                                            bottom = if (loopEnabled) (if (useCenteredShowcase) 34.dp else 28.dp) else 16.dp,
                                        ),
                                    horizontalAlignment = if (useCenteredShowcase) Alignment.CenterHorizontally else Alignment.Start,
                                    verticalArrangement = Arrangement.spacedBy(if (useCenteredShowcase) 9.dp else 7.dp),
                                ) {
                                    if (useCenteredShowcase) {
                                        // Centered cinematic title
                                        Text(
                                            text = hero.summary.title,
                                            style = MaterialTheme.typography.headlineLarge.copy(
                                                shadow = androidx.compose.ui.graphics.Shadow(
                                                    color = Color.Black.copy(alpha = 0.65f),
                                                    blurRadius = 14f,
                                                ),
                                            ),
                                            fontWeight = FontWeight.ExtraBold,
                                            color = Color.White,
                                            textAlign = TextAlign.Center,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )

                                        // Clean inline meta line (Type · Genres · Year)
                                        val typeLabel = when {
                                            hero.summary.isAnime -> VesselI18n.tr("discover.type_anime", "Anime")
                                            hero.summary.type == "movie" -> VesselI18n.tr("discover.type_movie", "Movie")
                                            else -> VesselI18n.tr("discover.type_series", "Series")
                                        }
                                        val metaLine = buildList {
                                            add(typeLabel)
                                            detail?.genres?.take(2)?.forEach { add(it) }
                                            (detail?.year ?: hero.summary.year)?.let { add(it.toString()) }
                                        }.joinToString("  •  ")
                                        Text(
                                            text = metaLine,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = Color.White.copy(alpha = 0.86f),
                                            textAlign = TextAlign.Center,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )

                                        // Outlined status/source badge + rating pill
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                                        ) {
                                            Surface(
                                                color = Color.Black.copy(alpha = 0.34f),
                                                shape = RoundedCornerShape(6.dp),
                                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.36f)),
                                            ) {
                                                Text(
                                                    text = (detail?.status?.takeIf { it.isNotBlank() } ?: hero.pluginName).uppercase(Locale.US),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = Color.White.copy(alpha = 0.94f),
                                                    maxLines = 1,
                                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                                                )
                                            }
                                            val rating = detail?.rating ?: hero.summary.rating
                                            if (rating != null && rating > 0f) {
                                                Text("•", color = Color.White.copy(alpha = 0.45f), style = MaterialTheme.typography.labelSmall)
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                                                ) {
                                                    Icon(
                                                        Icons.Default.Star,
                                                        contentDescription = null,
                                                        tint = palette.warning,
                                                        modifier = Modifier.size(14.dp),
                                                    )
                                                    Text(
                                                        text = String.format(Locale.US, "%.1f", rating),
                                                        style = MaterialTheme.typography.labelLarge,
                                                        fontWeight = FontWeight.Bold,
                                                        color = Color.White,
                                                    )
                                                }
                                            }
                                        }
                                    } else {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                                        ) {
                                            Surface(
                                                color = palette.accent.copy(alpha = 0.9f),
                                                shape = RoundedCornerShape(6.dp),
                                            ) {
                                                Text(
                                                    text = if (hero.summary.isAnime) "ANIME" else hero.summary.type.uppercase(Locale.US),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = Color(0xFF11111B),
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                                )
                                            }
                                            val year = detail?.year ?: hero.summary.year
                                            if (year != null) {
                                                Text(
                                                    text = year.toString(),
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = Color.White.copy(alpha = 0.9f),
                                                )
                                            }
                                            val rating = detail?.rating ?: hero.summary.rating
                                            if (rating != null) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                                                ) {
                                                    Icon(
                                                        Icons.Default.Star,
                                                        contentDescription = null,
                                                        tint = palette.warning,
                                                        modifier = Modifier.size(13.dp),
                                                    )
                                                    Text(
                                                        text = String.format(Locale.US, "%.1f", rating),
                                                        style = MaterialTheme.typography.labelMedium,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = Color.White,
                                                    )
                                                }
                                            }
                                            Surface(
                                                color = Color.Black.copy(alpha = 0.45f),
                                                shape = RoundedCornerShape(6.dp),
                                            ) {
                                                Text(
                                                    text = hero.pluginName,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = Color.White.copy(alpha = 0.88f),
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                                )
                                            }
                                        }

                                        Text(
                                            text = hero.summary.title,
                                            style = MaterialTheme.typography.headlineMedium,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = Color.White,
                                            textAlign = TextAlign.Start,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )

                                        val subLine = detail?.genres?.take(3)?.takeIf { it.isNotEmpty() }?.joinToString(" • ")
                                            ?: detail?.synopsis?.takeIf { it.isNotBlank() }
                                        if (!subLine.isNullOrBlank()) {
                                            Text(
                                                text = subLine,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = Color.White.copy(alpha = 0.78f),
                                                textAlign = TextAlign.Start,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }

                                    val isHeroLaunching = launchingHeroKey == detailKey
                                    val homeTokens = LocalVesselUiTokens.current
                                    val isCurrentHeroPage = pagerState.currentPage == page
                                    if (useCenteredShowcase) {
                                        Row(
                                            modifier = Modifier.padding(top = 6.dp),
                                            horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Surface(
                                                shape = RoundedCornerShape(999.dp),
                                                color = palette.accent,
                                                contentColor = Color(0xFF11111B),
                                                shadowElevation = 6.dp,
                                                modifier = Modifier
                                                    .height(46.dp)
                                                    .clip(RoundedCornerShape(999.dp))
                                                    .clickable { onOpenDetails(hero.pluginId, hero.summary.nativeId) },
                                            ) {
                                                Box(
                                                    contentAlignment = Alignment.Center,
                                                    modifier = Modifier.padding(horizontal = 32.dp),
                                                ) {
                                                    Text(
                                                        text = VesselI18n.tr("discover.view_details", "View Details"),
                                                        style = MaterialTheme.typography.titleSmall,
                                                        fontWeight = FontWeight.Bold,
                                                        color = Color(0xFF11111B),
                                                    )
                                                }
                                            }
                                            if (heroButtonsList.contains("watch")) {
                                                Surface(
                                                    shape = CircleShape,
                                                    color = Color.Black.copy(alpha = 0.42f),
                                                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.32f)),
                                                    modifier = Modifier
                                                        .size(46.dp)
                                                        .clip(CircleShape)
                                                        .clickable(enabled = launchingHeroKey == null) {
                                                            watchHeroNow(hero.pluginId, hero.summary.nativeId)
                                                        },
                                                ) {
                                                    Box(contentAlignment = Alignment.Center) {
                                                        if (isHeroLaunching) {
                                                            CircularProgressIndicator(
                                                                modifier = Modifier.size(16.dp),
                                                                strokeWidth = 2.dp,
                                                                color = Color.White,
                                                            )
                                                        } else {
                                                            Icon(
                                                                Icons.Default.PlayArrow,
                                                                contentDescription = VesselI18n.tr("home.watch_now"),
                                                                tint = Color.White,
                                                                modifier = Modifier.size(22.dp),
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                            val trailerUrl = detail?.trailerUrl?.takeIf { it.isNotBlank() }
                                            if (heroButtonsList.contains("trailer") && trailerUrl != null) {
                                                Surface(
                                                    shape = CircleShape,
                                                    color = Color.Black.copy(alpha = 0.42f),
                                                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.32f)),
                                                    modifier = Modifier
                                                        .size(46.dp)
                                                        .clip(CircleShape)
                                                        .clickable { activeHeroTrailer = hero.summary.title to trailerUrl },
                                                ) {
                                                    Box(contentAlignment = Alignment.Center) {
                                                        Icon(
                                                            Icons.Default.Theaters,
                                                            contentDescription = VesselI18n.tr("details.trailer", "Trailer"),
                                                            tint = Color.White,
                                                            modifier = Modifier.size(19.dp),
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    } else {
                                    Row(
                                        modifier = Modifier.padding(top = 4.dp),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.Start),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        if (heroButtonsList.contains("watch")) {
                                            VesselButton(
                                                onClick = { watchHeroNow(hero.pluginId, hero.summary.nativeId) },
                                                enabled = launchingHeroKey == null,
                                                height = homeTokens.compactButtonHeight,
                                                contentPadding = PaddingValues(horizontal = 13.dp, vertical = 0.dp),
                                                modifier = Modifier
                                                    .then(if (isCurrentHeroPage) Modifier.safeFocusRequester(heroWatchFocus) else Modifier)
                                                    .focusProperties {
                                                        up = (if (loopEnabled) heroPrevFocus else feedsBtnFocus).orDefault()
                                                        if (isCurrentHeroPage) {
                                                            right = heroInfoFocus.orDefault()
                                                        }
                                                    },
                                            ) {
                                                if (isHeroLaunching) {
                                                    CircularProgressIndicator(
                                                        modifier = Modifier.size(14.dp),
                                                        strokeWidth = 2.dp,
                                                        color = Color(0xFF11111B),
                                                    )
                                                } else {
                                                    Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                                }
                                                Spacer(Modifier.width(5.dp))
                                                Text(
                                                    text = VesselI18n.tr("home.watch_now"),
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.Bold,
                                                )
                                            }
                                        }
                                        if (heroButtonsList.contains("details")) {
                                            Surface(
                                                shape = RoundedCornerShape(homeTokens.cornerRadius),
                                                color = Color.Black.copy(alpha = 0.44f),
                                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.30f)),
                                                modifier = Modifier
                                                    .height(homeTokens.compactButtonHeight)
                                                    .clip(RoundedCornerShape(homeTokens.cornerRadius))
                                                    .then(if (isCurrentHeroPage) Modifier.safeFocusRequester(heroInfoFocus) else Modifier)
                                                    .focusProperties {
                                                        up = (if (loopEnabled) heroNextFocus else feedsBtnFocus).orDefault()
                                                        if (isCurrentHeroPage) {
                                                            left = heroWatchFocus.orDefault()
                                                        }
                                                    }
                                                    .vesselFocusBorder(RoundedCornerShape(homeTokens.cornerRadius))
                                                    .clickable { onOpenDetails(hero.pluginId, hero.summary.nativeId) },
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    modifier = Modifier.padding(horizontal = 12.dp),
                                                ) {
                                                    Icon(Icons.Default.Info, contentDescription = null, tint = Color.White, modifier = Modifier.size(15.dp))
                                                    Spacer(Modifier.width(5.dp))
                                                    Text(
                                                        text = VesselI18n.tr("home.more_info"),
                                                        style = MaterialTheme.typography.labelMedium,
                                                        color = Color.White,
                                                    )
                                                }
                                            }
                                        }
                                        val trailerUrl = detail?.trailerUrl?.takeIf { it.isNotBlank() }
                                        if (heroButtonsList.contains("trailer") && trailerUrl != null) {
                                            Surface(
                                                shape = RoundedCornerShape(homeTokens.cornerRadius),
                                                color = Color.Black.copy(alpha = 0.44f),
                                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.30f)),
                                                modifier = Modifier
                                                    .height(homeTokens.compactButtonHeight)
                                                    .clip(RoundedCornerShape(homeTokens.cornerRadius))
                                                    .vesselFocusBorder(RoundedCornerShape(homeTokens.cornerRadius))
                                                    .clickable { activeHeroTrailer = hero.summary.title to trailerUrl },
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    modifier = Modifier.padding(horizontal = 11.dp),
                                                ) {
                                                    Icon(Icons.Default.Theaters, contentDescription = null, tint = Color.White, modifier = Modifier.size(15.dp))
                                                    Spacer(Modifier.width(4.dp))
                                                    Text(
                                                        text = "Fragman",
                                                        style = MaterialTheme.typography.labelMedium,
                                                        color = Color.White,
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    }
                                }
                            }
                        }

                        if (loopEnabled) {
                            val activeLogical = ((pagerState.currentPage % poolCount) + poolCount) % poolCount
                            Row(
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .padding(bottom = if (!isTv && !isTvLayout) 14.dp else 10.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                repeat(poolCount) { index ->
                                    val active = activeLogical == index
                                    val barWidth by animateDpAsState(
                                        targetValue = if (active) (if (!isTv && !isTvLayout) 28.dp else 22.dp) else 6.dp,
                                        animationSpec = tween(280, easing = FastOutSlowInEasing),
                                        label = "hero_ind_w",
                                    )
                                    val barColor by animateColorAsState(
                                        targetValue = if (active) (if (!isTv && !isTvLayout) Color.White else palette.accent) else Color.White.copy(alpha = 0.38f),
                                        animationSpec = tween(240),
                                        label = "hero_ind_c",
                                    )
                                    Box(
                                        modifier = Modifier
                                            .height(if (!isTv && !isTvLayout) 5.dp else 4.dp)
                                            .width(barWidth)
                                            .clip(CircleShape)
                                            .background(barColor)
                                            .then(
                                                if (isTv) Modifier
                                                else Modifier.clickable {
                                                    val diff = index - activeLogical
                                                    scope.launch {
                                                        pagerState.animateScrollToPage(
                                                            pagerState.currentPage + diff,
                                                            animationSpec = tween(650, easing = FastOutSlowInEasing),
                                                        )
                                                    }
                                                },
                                            ),
                                    )
                                }
                            }
                            // Hero Prev/Next arrows: move to bottom-center below Details when floating top bar is active (non-TV)
                            val moveHeroArrowsBottom = floatingTopBarActive && !isTv && !isTvLayout
                            Row(
                                modifier = if (moveHeroArrowsBottom) {
                                    Modifier
                                        .align(Alignment.BottomCenter)
                                        .padding(bottom = 26.dp)
                                } else {
                                    Modifier
                                        .align(Alignment.TopStart)
                                        .windowInsetsPadding(WindowInsets.statusBarsIgnoringVisibility.union(WindowInsets.displayCutout))
                                        .padding(horizontal = 12.dp, vertical = 10.dp)
                                },
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                VesselCompactIconButton(
                                    onClick = {
                                        scope.launch {
                                            val prev = (pagerState.currentPage - 1).coerceAtLeast(0)
                                            pagerState.animateScrollToPage(
                                                prev,
                                                animationSpec = tween(520, easing = FastOutSlowInEasing),
                                            )
                                        }
                                    },
                                    size = heroTopTokens.smallIconButtonSize,
                                    containerColor = Color.Black.copy(alpha = 0.52f),
                                    borderColor = Color.White.copy(alpha = 0.22f),
                                    modifier = Modifier
                                        .safeFocusRequester(heroPrevFocus)
                                        .onFocusChanged { heroNavHasFocus = it.isFocused || it.hasFocus }
                                        .focusProperties {
                                            right = heroNextFocus.orDefault()
                                            down = heroWatchFocus.orDefault()
                                        },
                                ) {
                                    Icon(
                                        Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                        contentDescription = VesselI18n.tr("common.previous", "Previous"),
                                        tint = Color.White,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                                VesselCompactIconButton(
                                    onClick = {
                                        scope.launch {
                                            val next = pagerState.currentPage + 1
                                            pagerState.animateScrollToPage(
                                                next,
                                                animationSpec = tween(520, easing = FastOutSlowInEasing),
                                            )
                                        }
                                    },
                                    size = heroTopTokens.smallIconButtonSize,
                                    containerColor = Color.Black.copy(alpha = 0.52f),
                                    borderColor = Color.White.copy(alpha = 0.22f),
                                    modifier = Modifier
                                        .safeFocusRequester(heroNextFocus)
                                        .onFocusChanged { heroNavHasFocus = it.isFocused || it.hasFocus }
                                        .focusProperties {
                                            left = heroPrevFocus.orDefault()
                                            right = (if (isTv || isTvLayout) refreshBtnFocus else floatingFeedsFocus).orDefault()
                                            down = heroWatchFocus.orDefault()
                                        },
                                ) {
                                    Icon(
                                        Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                        contentDescription = VesselI18n.tr("common.next", "Next"),
                                        tint = Color.White,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                            // TV-only Hero Refresh button (touch devices use pull-to-refresh)
                            if (isTv || isTvLayout) {
                                Row(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .windowInsetsPadding(WindowInsets.statusBarsIgnoringVisibility.union(WindowInsets.displayCutout))
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    VesselCompactIconButton(
                                        onClick = { scope.launch { loadHome(forceRefresh = true) } },
                                        size = heroTopTokens.smallIconButtonSize,
                                        containerColor = Color.Black.copy(alpha = 0.52f),
                                        borderColor = Color.White.copy(alpha = 0.22f),
                                        modifier = Modifier
                                            .safeFocusRequester(refreshBtnFocus)
                                            .onFocusChanged { heroNavHasFocus = it.isFocused || it.hasFocus }
                                            .focusProperties {
                                                left = heroNextFocus.orDefault()
                                                down = heroInfoFocus.orDefault()
                                            },
                                    ) {
                                        Icon(
                                            Icons.Default.Refresh,
                                            contentDescription = VesselI18n.tr("common.refresh", "Refresh"),
                                            tint = Color.White,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                            }
                        }
                    } else if (loading) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        listOf(palette.bgElevated, palette.bgBase),
                                    ),
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator(color = palette.accent, modifier = Modifier.size(28.dp), strokeWidth = 2.5.dp)
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        listOf(palette.bgElevated, palette.bgBase),
                                    ),
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Text(
                                    text = VesselI18n.tr("home.empty_selected"),
                                    color = palette.textMuted,
                                    textAlign = TextAlign.Center,
                                )
                                VesselButton(onClick = { showFeedsModal = true }) {
                                    Text(VesselI18n.tr("home.choose_feeds"))
                                }
                            }
                        }
                    }
                }
            }
        }

                "core.home.continue_watching" -> {
                    val cwLimit = (studioWidget.config as? JsonObject)?.get("limit")?.jsonPrimitive?.intOrNull
                        ?: prefs.home.continueWatchingLimit
                    val cwItems = visibleContinueWatching.take(cwLimit.coerceAtLeast(1))
                    if (prefs.home.showContinueWatching && cwItems.isNotEmpty()) {
                        item(key = "widget-cw-${studioWidget.instanceId}") {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(
                                    text = studioWidget.titleOverride ?: VesselI18n.tr("home.continue_watching"),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 16.dp),
                                )
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = 16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    itemsIndexed(cwItems, key = { idx, it -> "${it.progress.media.pluginId}:${it.progress.media.nativeId}:$idx" }) { _, entry ->
                                        ContinueWatchingCard(
                                            entry = entry,
                                            cardScalePercent = prefs.cards.scalePercent,
                                            cwStyle = prefs.continueWatchingStyle,
                                            pluginDisplayName = repo.pluginDisplayName(entry.progress.media.pluginId),
                                            onResume = { onResumeEntry(entry) },
                                            onGoToDetails = {
                                                onOpenDetails(entry.progress.media.pluginId, entry.progress.media.nativeId)
                                            },
                                            onEdit = {
                                                editingCwEntry = entry
                                            },
                                            onRemove = {
                                                scope.launch {
                                                    repo.deleteWatchProgress(
                                                        entry.progress.media.pluginId,
                                                        entry.progress.media.nativeId,
                                                    )
                                                    repo.refreshContinueWatching(prefs.home.continueWatchingLimit)
                                                    repo.refreshLibraryStats()
                                                }
                                            },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                "core.home.library_stats" -> {
                    item(key = "widget-stats-${studioWidget.instanceId}") {
                        val watchMins = (libraryStats.totalWatchTimeMs / 60_000L).coerceAtLeast(0L)
                        val hours = watchMins / 60L
                        val mins = watchMins % 60L
                        val durationLabel = if (hours > 0L) "${hours}s ${mins}dk" else "${mins}dk"
                        ElevatedCard(
                            shape = RoundedCornerShape(cardCornerDp),
                            colors = CardDefaults.elevatedCardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(
                                        Icons.Default.BarChart,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Text(
                                        text = studioWidget.titleOverride ?: "Kütüphane İstatistikleri",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    listOf(
                                        "Toplam" to "${libraryStats.totalItems}",
                                        "İzleniyor" to "${libraryStats.watching}",
                                        "Tamamlandı" to "${libraryStats.completed}",
                                        "Planlandı" to "${libraryStats.planToWatch}",
                                        VesselI18n.tr("home.watched_episodes") to "${libraryStats.watchedEpisodes}",
                                        "Süre" to durationLabel,
                                    ).forEach { (lbl, valText) ->
                                        Surface(
                                            shape = RoundedCornerShape(10.dp),
                                            color = MaterialTheme.colorScheme.surfaceContainer,
                                        ) {
                                            Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                                                Text(
                                                    text = valText,
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = MaterialTheme.colorScheme.primary,
                                                )
                                                Text(
                                                    text = lbl,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                "core.home.quick_random" -> {
                    item(key = "widget-random-${studioWidget.instanceId}") {
                        val srcMode = (studioWidget.config as? JsonObject)?.get("source")?.jsonPrimitive?.content ?: "all"
                        val pool = remember(shelves, libraryPool, srcMode, livePluginIds) {
                            val catPool = if (srcMode == "library") emptyList() else shelves.filter { it.pluginId !in livePluginIds }
                                .flatMap { sh ->
                                    sh.sections.flatMap { sec ->
                                        sec.items.filter { it.type != "live" }.map { (it.pluginId ?: sh.pluginId) to it }
                                    }
                                }
                            val libPool = if (srcMode == "catalog") emptyList() else libraryPool.map {
                                it.media.pluginId to MediaSummary(
                                    nativeId = it.media.nativeId,
                                    pluginId = it.media.pluginId,
                                    type = it.mediaType,
                                    isAnime = it.isAnime,
                                    title = it.title,
                                    year = it.year,
                                    poster = it.posterUrl,
                                )
                            }
                            (catPool + libPool).distinctBy { "${it.first}:${it.second.nativeId}" }
                        }
                        ElevatedCard(
                            shape = RoundedCornerShape(cardCornerDp),
                            colors = CardDefaults.elevatedCardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                val pick = randomPick
                                if (pick != null && !pick.second.poster.isNullOrBlank()) {
                                    AsyncImage(
                                        model = pick.second.poster,
                                        contentDescription = pick.second.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .width(48.dp)
                                            .height(68.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(palette.bgElevated),
                                    )
                                } else {
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = MaterialTheme.colorScheme.primaryContainer,
                                        modifier = Modifier.size(44.dp),
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(Icons.Default.Casino, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
                                        }
                                    }
                                }
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text(
                                        text = pick?.second?.title ?: (studioWidget.titleOverride ?: "Ne İzlesem?"),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = pick?.let {
                                            listOfNotNull(
                                                if (it.second.isAnime) "Anime" else it.second.type.uppercase(Locale.US),
                                                it.second.year?.toString(),
                                            ).joinToString(" · ")
                                        } ?: "Katalog ve kütüphanenden rastgele öneri seç",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                if (pick != null) {
                                    VesselOutlinedButton(
                                        height = 34.dp,
                                        onClick = { onOpenDetails(pick.first, pick.second.nativeId) },
                                    ) {
                                        Text("Aç", style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                                VesselButton(
                                    height = 34.dp,
                                    enabled = pool.isNotEmpty(),
                                    onClick = {
                                        if (pool.isNotEmpty()) {
                                            randomPick = pool.random()
                                        }
                                    },
                                ) {
                                    Icon(Icons.Default.Casino, contentDescription = null, modifier = Modifier.size(15.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Zar At", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }

                "core.home.recent_iptv" -> {
                    if (recentIptvChannels.isNotEmpty()) {
                        item(key = "widget-iptv-${studioWidget.instanceId}") {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = studioWidget.titleOverride ?: "Canlı TV Hızlı Erişim",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 16.dp),
                                )
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = 16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    itemsIndexed(recentIptvChannels, key = { idx, it -> "${it.id}:$idx" }) { _, ch ->
                                        Surface(
                                            shape = RoundedCornerShape(cardCornerDp),
                                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                            modifier = Modifier
                                                .width(148.dp)
                                                .clip(RoundedCornerShape(cardCornerDp))
                                                .vesselFocusBorder(RoundedCornerShape(cardCornerDp))
                                                .clickable {
                                                    repo.notify("${ch.name} — Canlı TV sekmesinden oynatabilirsiniz")
                                                },
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(10.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            ) {
                                                Icon(
                                                    Icons.Default.LiveTv,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(18.dp),
                                                )
                                                Text(
                                                    text = ch.name,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.SemiBold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                "core.home.plugin_catalogs" -> {
                    if (hasEnabledPlugins && loading && orderedCatalogs.isEmpty() && orderedShelves.isEmpty()) {
                        item(key = "home-loading-${studioWidget.instanceId}") {
                            Box(modifier = Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator(modifier = Modifier.size(26.dp), strokeWidth = 2.5.dp)
                            }
                        }
                    } else if (hasEnabledPlugins) {
                        orderedShelves.forEach { result ->
                            if (!result.error.isNullOrBlank()) {
                                val challenge = parseChallengeRequiredError(result.error)
                                item(key = "${result.pluginId}:err") {
                                    if (challenge != null) {
                                        ChallengePromptBanner(
                                            challenge = challenge,
                                            repo = repo,
                                            title = result.pluginName,
                                            onVerified = { scope.launch { loadHome(forceRefresh = true) } },
                                            modifier = Modifier.padding(horizontal = 16.dp),
                                        )
                                    } else {
                                        Surface(
                                            color = palette.danger.copy(alpha = 0.12f),
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 16.dp),
                                        ) {
                                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                                Text(
                                                    text = "${result.pluginName} • ${VesselI18n.tr("home.plugin_error", "Feed error")}",
                                                    style = MaterialTheme.typography.labelLarge,
                                                    fontWeight = FontWeight.Bold,
                                                    color = palette.danger,
                                                )
                                                Text(result.error, style = MaterialTheme.typography.bodySmall, color = palette.textPrimary)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        if (orderedCatalogs.isNotEmpty()) {
                            item(key = "home-section-view-bar") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = VesselI18n.tr("home.section_view_mode", "Section view"),
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textMuted,
                            modifier = Modifier.padding(end = 8.dp),
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(
                                Triple("rail", Icons.Default.ViewCarousel, VesselI18n.tr("home.view_rail", "Rail")),
                                Triple("grid", Icons.Default.GridView, VesselI18n.tr("home.view_grid", "Grid")),
                                Triple("compact_list", Icons.AutoMirrored.Filled.ViewList, VesselI18n.tr("home.view_compact_list", "List")),
                            ).forEach { (mode, iconVec, label) ->
                                val selected = prefs.home.sectionViewMode == mode
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = if (selected) palette.accent.copy(alpha = 0.22f) else palette.bgSurface,
                                    border = BorderStroke(
                                        1.dp,
                                        if (selected) palette.accent.copy(alpha = 0.65f) else palette.border.copy(alpha = 0.55f),
                                    ),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(999.dp))
                                        .vesselFocusBorder(RoundedCornerShape(999.dp))
                                        .clickable {
                                            if (prefs.home.sectionViewMode != mode) {
                                                scope.launch {
                                                    repo.saveUiPreferences(
                                                        prefs.copy(home = prefs.home.copy(sectionViewMode = mode)),
                                                    )
                                                }
                                            }
                                        },
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    ) {
                                        Icon(
                                            imageVector = iconVec,
                                            contentDescription = label,
                                            tint = if (selected) palette.accent else palette.textMuted,
                                            modifier = Modifier.size(14.dp),
                                        )
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                            color = if (selected) palette.accent else palette.textMuted,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
            orderedCatalogs.forEachIndexed { catIdx, cat ->
                val section = cat.section
                item(key = "cat:${cat.key}:$catIdx") {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = section.title,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = cat.pluginName,
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textMuted,
                            )
                        }
                        when (prefs.home.sectionViewMode) {
                            "grid" -> {
                                BoxWithConstraints(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp),
                                ) {
                                    val minCell = scaledAdaptiveCardMinSize(prefs.cards)
                                    val cols = ((maxWidth + 10.dp) / (minCell + 10.dp)).toInt().coerceIn(2, 6)
                                    val rows = section.items.take(18).chunked(cols)
                                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                        rows.forEach { rowItems ->
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                            ) {
                                                rowItems.forEach { item ->
                                                    val pid = item.pluginId ?: cat.pluginId
                                                    MediaPosterCard(
                                                        item = item,
                                                        cards = prefs.cards,
                                                        fillGridWidth = true,
                                                        modifier = Modifier.weight(1f),
                                                        onClick = { onOpenDetails(pid, item.nativeId) },
                                                        onQuickStatus = { status ->
                                                            scope.launch {
                                                                repo.upsertLibrary(
                                                                    LibraryItem(
                                                                        media = MediaRef(pid, item.nativeId),
                                                                        mediaType = item.type,
                                                                        isAnime = item.isAnime,
                                                                        title = item.title,
                                                                        posterUrl = item.poster,
                                                                        status = status,
                                                                    ),
                                                                )
                                                                repo.notify("${item.title} · ${VesselI18n.tr("library.$status")}")
                                                            }
                                                        },
                                                    )
                                                }
                                                repeat(cols - rowItems.size) {
                                                    Spacer(Modifier.weight(1f))
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                            "compact_list" -> {
                                val isWide = isLandscapeCardRatio(prefs.cards.aspectRatio)
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    section.items.take(15).forEach { item ->
                                        val pid = item.pluginId ?: cat.pluginId
                                        Surface(
                                            shape = RoundedCornerShape(10.dp),
                                            color = palette.bgSurface,
                                            border = BorderStroke(1.dp, palette.border.copy(alpha = 0.42f)),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(10.dp))
                                                .vesselFocusBorder(RoundedCornerShape(10.dp))
                                                .clickable { onOpenDetails(pid, item.nativeId) },
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(8.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                            ) {
                                                if (!item.poster.isNullOrBlank()) {
                                                    AsyncImage(
                                                        model = item.poster,
                                                        contentDescription = item.title,
                                                        contentScale = ContentScale.Crop,
                                                        modifier = Modifier
                                                            .width(if (isWide) 84.dp else 46.dp)
                                                            .height(if (isWide) 48.dp else 66.dp)
                                                            .clip(RoundedCornerShape(7.dp))
                                                            .background(palette.bgElevated),
                                                    )
                                                }
                                                Column(
                                                    modifier = Modifier.weight(1f),
                                                    verticalArrangement = Arrangement.spacedBy(3.dp),
                                                ) {
                                                    Text(
                                                        text = item.title,
                                                        style = MaterialTheme.typography.bodyMedium,
                                                        fontWeight = FontWeight.SemiBold,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                    )
                                                    val meta = listOfNotNull(
                                                        if (item.isAnime) "ANIME" else item.type.uppercase(Locale.US),
                                                        item.year?.toString(),
                                                        item.rating?.takeIf { it > 0f }?.let { "★ ${String.format(Locale.US, "%.1f", it)}" },
                                                    ).joinToString(" · ")
                                                    Text(
                                                        text = meta,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = palette.textMuted,
                                                        maxLines = 1,
                                                    )
                                                }
                                                Icon(
                                                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                                    contentDescription = null,
                                                    tint = palette.textMuted,
                                                    modifier = Modifier.size(18.dp),
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                            else -> {
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = 16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    itemsIndexed(section.items, key = { idx, it -> "${cat.pluginId}:${it.nativeId}:$idx" }) { _, item ->
                                        val pid = item.pluginId ?: cat.pluginId
                                        MediaPosterCard(
                                            item = item,
                                            cards = prefs.cards,
                                            onClick = { onOpenDetails(pid, item.nativeId) },
                                            onQuickStatus = { status ->
                                                scope.launch {
                                                    repo.upsertLibrary(
                                                        LibraryItem(
                                                            media = MediaRef(pid, item.nativeId),
                                                            mediaType = item.type,
                                                            isAnime = item.isAnime,
                                                            title = item.title,
                                                            posterUrl = item.poster,
                                                            status = status,
                                                        ),
                                                    )
                                                    repo.notify("${item.title} · ${VesselI18n.tr("library.$status")}")
                                                }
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
                }

                else -> if (studioWidget.widgetId.startsWith("plugin:")) {
                    val parts = studioWidget.widgetId.split(":")
                    if (parts.size >= 3) {
                        val pid = parts[1]
                        val mid = parts.drop(2).joinToString(":")
                        val doc = studioDslDocs[studioWidget.instanceId]
                        if (doc != null) {
                            item(key = "studio-dsl-${studioWidget.instanceId}") {
                                Box(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                                    PluginDslComposeRenderer(
                                        node = doc.root,
                                        onAction = { actionObj ->
                                            val kind = (actionObj["kind"] as? kotlinx.serialization.json.JsonPrimitive)?.content
                                            when (kind) {
                                                "open_details" -> {
                                                    val nid = (actionObj["nativeId"] as? kotlinx.serialization.json.JsonPrimitive)?.content
                                                    if (!nid.isNullOrBlank()) onOpenDetails(pid, nid)
                                                }
                                                "refresh_module" -> {
                                                    scope.launch {
                                                        runCatching { repo.renderPluginUiModule(pid, mid) }
                                                            .getOrNull()?.let { studioDslDocs[studioWidget.instanceId] = it }
                                                    }
                                                }
                                                "show_toast" -> {
                                                    val msg = (actionObj["message"] as? kotlinx.serialization.json.JsonPrimitive)?.content
                                                    if (!msg.isNullOrBlank()) repo.notify(msg)
                                                }
                                            }
                                        },
                                        onInteract = { actionId, payload ->
                                            scope.launch {
                                                repo.dispatchPluginUiAction(pid, mid, actionId, payload.toString())
                                                    ?.let { studioDslDocs[studioWidget.instanceId] = it }
                                            }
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

    // Icon-only Floating Feeds Button at bottom-right (accessible via touch AND TV D-pad!)
    if (hasEnabledPlugins && !isOffline) {
        Surface(
            shape = CircleShape,
            color = palette.bgElevated.copy(alpha = 0.94f),
            border = BorderStroke(1.dp, palette.border.copy(alpha = 0.65f)),
            shadowElevation = 10.dp,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 16.dp, bottom = 14.dp + LocalVesselFloatingNavInset.current)
                .size(46.dp)
                .clip(CircleShape)
                .safeFocusRequester(floatingFeedsFocus)
                .vesselFocusBorder(CircleShape)
                .clickable { showFeedsModal = true },
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    Icons.Default.FilterList,
                    contentDescription = VesselI18n.tr("home.feeds"),
                    tint = palette.accent,
                    modifier = Modifier.size(21.dp),
                )
            }
        }
    }
        }
    }

    activeHeroTrailer?.let { (trailerTitle, trailerUrl) ->
        TrailerPlayerDialog(
            trailerUrl = trailerUrl,
            title = trailerTitle,
            proxyBaseUrl = engineInfo?.proxyBaseUrl,
            onDismiss = { activeHeroTrailer = null },
        )
    }

    // Vessel Studio removed on Android

    if (showFeedsModal) {
        HomeFeedsModal(
            repo = repo,
            prefs = prefs,
            homeEligiblePlugins = homeEligiblePlugins,
            effectiveHomeIds = effectiveHomeIds,
            effectiveHeroIds = effectiveHeroIds,
            shelves = shelves,
            livePluginIds = livePluginIds,
            onDismiss = { showFeedsModal = false },
            onReloadHome = { loadHome(forceRefresh = false) },
        )
    }

    heroSourceModal?.let { modal ->
        HomeHeroSourceDialog(
            modal = modal,
            onDismiss = { heroSourceModal = null },
            onSelectStream = { idx ->
                heroSourceModal = null
                onPlayHero(modal.pluginId, modal.nativeId, modal.detail, modal.episode, modal.streamResult, idx, modal.resumePosMs)
            },
        )
    }

    editingCwEntry?.let { entry ->
        HomeEditContinueWatchingDialog(
            repo = repo,
            entry = entry,
            onDismiss = { editingCwEntry = null },
            onReloadHome = { loadHome(forceRefresh = false) },
        )
    }
}
