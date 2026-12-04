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
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DragIndicator
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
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
import dev.falsis.vessel.ui.components.StudioCenterDialog
import dev.falsis.vessel.ui.components.TrailerBackgroundLayer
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
import dev.falsis.vessel.ui.components.scaledAdaptiveCardMinSize
import dev.falsis.vessel.ui.components.vesselDpadInputEscape
import dev.falsis.vessel.ui.components.vesselFocusBorder
import dev.falsis.vessel.ui.i18n.VesselI18n
import dev.falsis.vessel.ui.isLiveTvPlugin
import dev.falsis.vessel.ui.resolveLiveGroupName
import dev.falsis.vessel.ui.theme.LocalOpenStudio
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
import android.util.Log

private data class SpotlightHeroItem(
    val summary: MediaSummary,
    val pluginId: String,
    val pluginName: String,
)

private data class HeroSourcePromptState(
    val pluginId: String,
    val nativeId: String,
    val detail: MediaDetail,
    val episode: Episode,
    val streamResult: StreamResult,
    val resumePosMs: Long,
)

private data class HomeCatalogRow(
    val key: String,
    val pluginId: String,
    val pluginName: String,
    val section: HomeSection,
)

private fun catalogSectionKey(pluginId: String, sectionId: String): String = "$pluginId::$sectionId"

private fun buildOrderedCatalogRows(
    shelves: List<HomeShelfResult>,
    allowedPluginOrder: List<String>,
    livePluginIds: Set<String>,
    catalogOrder: List<String>,
    hiddenSections: List<String>,
    includeHidden: Boolean = false,
): List<HomeCatalogRow> {
    val allowed = allowedPluginOrder.toSet()
    val hidden = hiddenSections.toSet()
    val orderRank = HashMap<String, Int>(catalogOrder.size)
    catalogOrder.forEachIndexed { i, k -> orderRank[k] = i }
    val pluginRank = HashMap<String, Int>(allowedPluginOrder.size)
    allowedPluginOrder.forEachIndexed { i, pid -> pluginRank[pid] = i }

    val rows = mutableListOf<Pair<HomeCatalogRow, Pair<Int, Int>>>()
    shelves
        .filter { it.pluginId in allowed && it.pluginId !in livePluginIds }
        .forEach { shelf ->
            val pRank = pluginRank[shelf.pluginId] ?: 9999
            shelf.sections.forEachIndexed { secIdx, sec ->
                val filteredItems = sec.items.filterNot { it.type == "live" }
                if (filteredItems.isEmpty()) return@forEachIndexed
                val cKey = catalogSectionKey(shelf.pluginId, sec.id)
                if (!includeHidden && (cKey in hidden || sec.id in hidden)) return@forEachIndexed
                val row = HomeCatalogRow(
                    key = cKey,
                    pluginId = shelf.pluginId,
                    pluginName = shelf.pluginName,
                    section = sec.copy(items = filteredItems),
                )
                val explicitRank = orderRank[cKey] ?: Int.MAX_VALUE
                rows.add(row to (explicitRank to (pRank * 1000 + secIdx)))
            }
        }
    return rows
        .sortedWith(compareBy<Pair<HomeCatalogRow, Pair<Int, Int>>> { it.second.first }.thenBy { it.second.second })
        .map { it.first }
}

private fun pickDefaultStarterPlugins(homeEligible: List<dev.falsis.vessel.data.PluginListEntry>): List<String> {
    // Same smart curated <= 5 VOD/anime starter selection as Desktop HomeView.vue
    val preferred = listOf("anizium", "diziwatch", "yabancidizi", "animecix", "seicode")
    val vodIds = homeEligible.map { it.manifest.id }.toSet()
    val picked = mutableListOf<String>()
    for (id in preferred) {
        if (id in vodIds && picked.size < 5) picked += id
    }
    for (p in homeEligible) {
        if (p.manifest.id !in picked && picked.size < 5) picked += p.manifest.id
    }
    return picked
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    repo: VesselRepository,
    isActive: Boolean = true,
    heroEntryFocusRequester: FocusRequester? = null,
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
) {
    val palette = LocalVesselPalette.current
    val scope = rememberCoroutineScope()
    val openStudio = LocalOpenStudio.current
    val nestedScrollConn = LocalVesselNestedScroll.current
    val topBarActive = LocalTopBarEnabled.current
    val isReady by repo.isReady.collectAsState()
    val initError by repo.initError.collectAsState()
    val plugins by repo.plugins.collectAsState()
    val prefs by repo.uiPreferences.collectAsState()
    val loading by repo.homeFeedLoading.collectAsState()
    val shelves by repo.homeFeedShelves.collectAsState()
    val continueWatching by repo.continueWatching.collectAsState()
    val libraryStats by repo.libraryStats.collectAsState()
    val engineInfo by repo.engineInfo.collectAsState()

    var launchingHeroKey by remember { mutableStateOf<String?>(null) }
    var showFeedsModal by remember { mutableStateOf(false) }
    var showStudioDialog by remember { mutableStateOf(false) }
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
        if (forceRefresh) {
            runCatching { repo.clearRuntimeCaches() }
        }
        runCatching { repo.refreshContinueWatching(prefs.home.continueWatchingLimit) }
            .onFailure { Log.e("VesselHome", "listContinueWatching failed", it) }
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

    LaunchedEffect(isReady, effectiveHomeIds, effectiveHeroIds) {
        if (isReady) loadHome()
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
    val showHeroWidget = (heroPlacement != null || visibleHomeWidgets.isEmpty()) && prefs.home.heroBanner != "hidden"
    val effectiveHomeLayoutWidgets = remember(visibleHomeWidgets) {
        if (visibleHomeWidgets.isNotEmpty()) visibleHomeWidgets
        else listOf(
            ScreenWidgetPlacement(instanceId = "fb-hero", widgetId = "core.home.hero", order = 0),
            ScreenWidgetPlacement(instanceId = "fb-cw", widgetId = "core.home.continue_watching", order = 1),
            ScreenWidgetPlacement(instanceId = "fb-cat", widgetId = "core.home.plugin_catalogs", order = 2),
        )
    }

    VesselPullToRefreshBox(
        enabled = !LocalIsTvDevice.current && !LocalIsTvLayout.current,
        isRefreshing = loading && shelves.isNotEmpty(),
        onRefresh = { scope.launch { loadHome(forceRefresh = true) } },
        modifier = Modifier
            .fillMaxSize()
            .background(palette.bgBase),
    ) {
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
                val feedsBtnFocus = remember { FocusRequester() }
                val studioBtnFocus = remember { FocusRequester() }
                val refreshBtnFocus = remember { FocusRequester() }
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
                            .focusRequester(feedsBtnFocus)
                            .focusProperties { right = studioBtnFocus },
                    ) {
                        Icon(Icons.Default.Tune, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("${VesselI18n.tr("home.feeds")} (${effectiveHomeIds.size})", style = MaterialTheme.typography.labelMedium)
                    }
                    VesselCompactIconButton(
                        onClick = { openStudio?.invoke() ?: run { showStudioDialog = true } },
                        size = topTokens.smallIconButtonSize,
                        containerColor = palette.bgSurface,
                        borderColor = palette.border.copy(alpha = 0.65f),
                        modifier = Modifier
                            .focusRequester(studioBtnFocus)
                            .focusProperties {
                                left = feedsBtnFocus
                                right = refreshBtnFocus
                            },
                    ) {
                        Icon(Icons.Default.Palette, contentDescription = "Vessel Studio", modifier = Modifier.size(15.dp))
                    }
                    VesselCompactIconButton(
                        onClick = { scope.launch { loadHome(forceRefresh = true) } },
                        size = topTokens.smallIconButtonSize,
                        containerColor = palette.bgSurface,
                        borderColor = palette.border.copy(alpha = 0.65f),
                        modifier = Modifier
                            .focusRequester(refreshBtnFocus)
                            .focusProperties { left = studioBtnFocus },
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
            val heroHeight = if (prefs.home.heroBanner == "compact") 280.dp else 400.dp
            item(key = "spotlight-hero") {
                val isTv = LocalIsTvDevice.current
                val heroTopTokens = LocalVesselUiTokens.current
                val heroPrevFocus = heroEntryFocusRequester ?: remember { FocusRequester() }
                val heroNextFocus = remember { FocusRequester() }
                val feedsBtnFocus = remember { FocusRequester() }
                val studioBtnFocus = remember { FocusRequester() }
                val refreshBtnFocus = remember { FocusRequester() }
                val heroWatchFocus = remember { FocusRequester() }
                val heroInfoFocus = remember { FocusRequester() }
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

                                // Seamless CloudStream-style bottom gradient dissolving into bgBase
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(
                                            Brush.verticalGradient(
                                                0.0f to Color.Transparent,
                                                0.38f to Color.Black.copy(alpha = 0.22f),
                                                0.74f to palette.bgBase.copy(alpha = 0.84f),
                                                1.0f to palette.bgBase,
                                            ),
                                        ),
                                )

                                Column(
                                    modifier = Modifier
                                        .align(Alignment.BottomStart)
                                        .fillMaxWidth()
                                        .padding(start = 16.dp, end = 16.dp, bottom = if (loopEnabled) 28.dp else 14.dp),
                                    verticalArrangement = Arrangement.spacedBy(7.dp),
                                ) {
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
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }

                                    val isHeroLaunching = launchingHeroKey == detailKey
                                    val homeTokens = LocalVesselUiTokens.current
                                    val isCurrentHeroPage = pagerState.currentPage == page
                                    Row(
                                        modifier = Modifier.padding(top = 4.dp),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        if (heroButtonsList.contains("watch")) {
                                            VesselButton(
                                                onClick = { watchHeroNow(hero.pluginId, hero.summary.nativeId) },
                                                enabled = launchingHeroKey == null,
                                                height = homeTokens.compactButtonHeight,
                                                contentPadding = PaddingValues(horizontal = 13.dp, vertical = 0.dp),
                                                modifier = Modifier
                                                    .then(if (isCurrentHeroPage) Modifier.focusRequester(heroWatchFocus) else Modifier)
                                                    .focusProperties {
                                                        up = if (loopEnabled) heroPrevFocus else feedsBtnFocus
                                                        if (isCurrentHeroPage) {
                                                            right = heroInfoFocus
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
                                                    .then(if (isCurrentHeroPage) Modifier.focusRequester(heroInfoFocus) else Modifier)
                                                    .focusProperties {
                                                        up = if (loopEnabled) heroNextFocus else feedsBtnFocus
                                                        if (isCurrentHeroPage) {
                                                            left = heroWatchFocus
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

                        if (loopEnabled) {
                            val activeLogical = ((pagerState.currentPage % poolCount) + poolCount) % poolCount
                            Row(
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .padding(bottom = 10.dp),
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                repeat(poolCount) { index ->
                                    val active = activeLogical == index
                                    val barWidth by animateDpAsState(
                                        targetValue = if (active) 22.dp else 6.dp,
                                        animationSpec = tween(280, easing = FastOutSlowInEasing),
                                        label = "hero_ind_w",
                                    )
                                    val barColor by animateColorAsState(
                                        targetValue = if (active) palette.accent else Color.White.copy(alpha = 0.38f),
                                        animationSpec = tween(240),
                                        label = "hero_ind_c",
                                    )
                                    Box(
                                        modifier = Modifier
                                            .height(4.dp)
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
                            // Floating top-left Prev/Next Hero arrows (especially for TV D-Pad navigation)
                            Row(
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .windowInsetsPadding(WindowInsets.statusBarsIgnoringVisibility.union(WindowInsets.displayCutout))
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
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
                                        .focusRequester(heroPrevFocus)
                                        .onFocusChanged { heroNavHasFocus = it.isFocused || it.hasFocus }
                                        .focusProperties {
                                            right = heroNextFocus
                                            down = heroWatchFocus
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
                                        .focusRequester(heroNextFocus)
                                        .onFocusChanged { heroNavHasFocus = it.isFocused || it.hasFocus }
                                        .focusProperties {
                                            left = heroPrevFocus
                                            right = feedsBtnFocus
                                            down = heroWatchFocus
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

                    // Floating compact Source & Refresh controls over top-right of Hero with safe top cutout inset
                    Row(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .windowInsetsPadding(WindowInsets.statusBarsIgnoringVisibility.union(WindowInsets.displayCutout))
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = Color.Black.copy(alpha = 0.48f),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.18f)),
                            modifier = Modifier
                                .height(heroTopTokens.smallIconButtonSize)
                                .clip(RoundedCornerShape(999.dp))
                                .focusRequester(feedsBtnFocus)
                                .focusProperties {
                                    if (spotlightPool.size > 1) {
                                        left = heroNextFocus
                                    }
                                    right = studioBtnFocus
                                    if (spotlightPool.isNotEmpty()) {
                                        down = heroWatchFocus
                                    }
                                }
                                .vesselFocusBorder(RoundedCornerShape(999.dp))
                                .clickable { showFeedsModal = true },
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 11.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Icon(Icons.Default.Tune, contentDescription = VesselI18n.tr("home.choose_feeds"), tint = Color.White, modifier = Modifier.size(15.dp))
                                Text(
                                    text = "${VesselI18n.tr("home.feeds")} (${effectiveHomeIds.size})",
                                    color = Color.White,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                        VesselCompactIconButton(
                            onClick = { openStudio?.invoke() ?: run { showStudioDialog = true } },
                            size = heroTopTokens.smallIconButtonSize,
                            containerColor = Color.Black.copy(alpha = 0.48f),
                            borderColor = Color.White.copy(alpha = 0.18f),
                            modifier = Modifier
                                .focusRequester(studioBtnFocus)
                                .focusProperties {
                                    left = feedsBtnFocus
                                    right = refreshBtnFocus
                                    if (spotlightPool.isNotEmpty()) {
                                        down = heroWatchFocus
                                    }
                                },
                        ) {
                            Icon(
                                Icons.Default.Palette,
                                contentDescription = "Vessel Studio",
                                tint = Color.White,
                                modifier = Modifier.size(15.dp),
                            )
                        }
                        VesselCompactIconButton(
                            onClick = { scope.launch { loadHome(forceRefresh = true) } },
                            size = heroTopTokens.smallIconButtonSize,
                            containerColor = Color.Black.copy(alpha = 0.48f),
                            borderColor = Color.White.copy(alpha = 0.18f),
                            modifier = Modifier
                                .focusRequester(refreshBtnFocus)
                                .focusProperties {
                                    left = studioBtnFocus
                                    if (spotlightPool.isNotEmpty()) {
                                        down = heroWatchFocus
                                    }
                                },
                        ) {
                            Icon(
                                Icons.Default.Refresh,
                                contentDescription = VesselI18n.tr("common.refresh"),
                                tint = Color.White,
                                modifier = Modifier.size(16.dp),
                            )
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
                                    items(cwItems, key = { "${it.progress.media.pluginId}:${it.progress.media.nativeId}" }) { entry ->
                                        ContinueWatchingCard(
                                            entry = entry,
                                            cardScalePercent = prefs.cards.scalePercent,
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
                                        "İzlenen Bölüm" to "${libraryStats.watchedEpisodes}",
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
                                    items(recentIptvChannels, key = { it.id }) { ch ->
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
                                item(key = "${result.pluginId}:err") {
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
            orderedCatalogs.forEach { cat ->
                val section = cat.section
                item(key = "cat:${cat.key}") {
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
                                    items(section.items, key = { "${cat.pluginId}:${it.nativeId}" }) { item ->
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
    }

    activeHeroTrailer?.let { (trailerTitle, trailerUrl) ->
        TrailerPlayerDialog(
            trailerUrl = trailerUrl,
            title = trailerTitle,
            proxyBaseUrl = engineInfo?.proxyBaseUrl,
            onDismiss = { activeHeroTrailer = null },
        )
    }

    if (showStudioDialog) {
        StudioCenterDialog(repo = repo, onDismiss = { showStudioDialog = false })
    }

    if (showFeedsModal) {
        val grouped = remember(homeEligiblePlugins) {
            homeEligiblePlugins.groupBy(::resolveLiveGroupName).toList()
        }
        var draftSelection by remember(showFeedsModal) { mutableStateOf(effectiveHomeIds) }
        var draftHeroPlugins by remember(showFeedsModal) {
            mutableStateOf(effectiveHeroIds)
        }
        var draftHeroBanner by remember(showFeedsModal) {
            mutableStateOf(prefs.home.heroBanner)
        }
        var draftCatalogOrder by remember(showFeedsModal) {
            mutableStateOf(prefs.home.catalogOrder)
        }
        var draftHiddenSections by remember(showFeedsModal) {
            mutableStateOf(prefs.home.hiddenSections)
        }
        var modalShelves by remember(showFeedsModal) {
            mutableStateOf(shelves)
        }
        var draggingIndex by remember { mutableIntStateOf(-1) }
        var dragAccumY by remember { mutableFloatStateOf(0f) }
        var rowHeightPx by remember { mutableIntStateOf(120) }
        val catalogFocusRequesters = remember(showFeedsModal) { mutableMapOf<String, Pair<FocusRequester, FocusRequester>>() }
        var pendingCatalogFocus by remember { mutableStateOf<Pair<String, Boolean>?>(null) }

        LaunchedEffect(showFeedsModal, draftSelection) {
            val loadedIds = modalShelves.map { it.pluginId }.toSet()
            val missing = draftSelection.filter { it !in loadedIds }
            if (missing.isNotEmpty()) {
                runCatching { repo.getHomeFeeds(missing) }
                    .onSuccess { fetched ->
                        val byPid = modalShelves.associateBy { it.pluginId }.toMutableMap()
                        fetched.forEach { byPid[it.pluginId] = it }
                        modalShelves = byPid.values.toList()
                    }
            }
        }

        val draftCatalogItems = remember(modalShelves, draftSelection, livePluginIds, draftCatalogOrder) {
            buildOrderedCatalogRows(
                shelves = modalShelves,
                allowedPluginOrder = draftSelection,
                livePluginIds = livePluginIds,
                catalogOrder = draftCatalogOrder,
                hiddenSections = emptyList(),
                includeHidden = true,
            )
        }

        LaunchedEffect(pendingCatalogFocus, draftCatalogItems) {
            val target = pendingCatalogFocus ?: return@LaunchedEffect
            delay(16)
            val pair = catalogFocusRequesters[target.first]
            if (pair != null) {
                runCatching { (if (target.second) pair.first else pair.second).requestFocus() }
            }
            pendingCatalogFocus = null
        }

        fun moveCatalogItem(from: Int, to: Int) {
            val keys = draftCatalogItems.map { it.key }.toMutableList()
            if (from == to || from !in keys.indices || to !in keys.indices) return
            val movedKey = keys.removeAt(from)
            keys.add(to, movedKey)
            draftCatalogOrder = keys
            pendingCatalogFocus = movedKey to (if (to < from) to > 0 else to >= keys.lastIndex)
        }

        fun toggleCatalogVisibility(cat: HomeCatalogRow) {
            val cur = draftHiddenSections.toMutableList()
            if (cat.key in cur || cat.section.id in cur) {
                cur.removeAll { it == cat.key || it == cat.section.id }
            } else {
                cur.add(cat.key)
            }
            draftHiddenSections = cur
        }

        fun toggleDraftHome(pid: String) {
            draftSelection = if (pid in draftSelection) {
                draftSelection.filterNot { it == pid }
            } else {
                draftSelection + pid
            }
        }

        fun toggleDraftHero(pid: String) {
            draftHeroPlugins = if (pid in draftHeroPlugins) {
                draftHeroPlugins.filterNot { it == pid }
            } else {
                draftHeroPlugins + pid
            }
        }

        fun toggleGroup(items: List<dev.falsis.vessel.data.PluginListEntry>, enable: Boolean) {
            val ids = items.map { it.manifest.id }
            draftSelection = if (enable) {
                val cur = draftSelection.toMutableList()
                for (id in ids) {
                    if (id !in cur) cur.add(id)
                }
                cur
            } else {
                val removeSet = ids.toSet()
                draftSelection.filterNot { it in removeSet }
            }
        }

        Dialog(
            onDismissRequest = { showFeedsModal = false },
            properties = DialogProperties(usePlatformDefaultWidth = false),
        ) {
            val isTvModal = LocalIsTvLayout.current
            Surface(
                shape = RoundedCornerShape(if (isTvModal) 14.dp else 18.dp),
                color = palette.bgSurface,
                border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.30f)),
                shadowElevation = 24.dp,
                modifier = Modifier
                    .widthIn(max = if (isTvModal) 540.dp else 680.dp)
                    .fillMaxWidth(if (isTvModal) 0.78f else 0.94f)
                    .fillMaxHeight(if (isTvModal) 0.80f else 0.86f),
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    // Modal Header (Desktop .picker-head)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(
                                horizontal = if (isTvModal) 14.dp else 18.dp,
                                vertical = if (isTvModal) 10.dp else 14.dp,
                            ),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top,
                    ) {
                        Column(
                            modifier = Modifier.weight(1f).padding(end = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(if (isTvModal) 2.dp else 4.dp),
                        ) {
                            Text(
                                text = VesselI18n.tr("home.modal_title"),
                                style = if (isTvModal) MaterialTheme.typography.titleSmall else MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = palette.textPrimary,
                            )
                            Text(
                                text = VesselI18n.tr("home.modal_subtitle"),
                                style = if (isTvModal) MaterialTheme.typography.labelSmall else MaterialTheme.typography.bodySmall,
                                color = palette.textMuted,
                            )
                        }
                        Surface(
                            shape = CircleShape,
                            color = palette.bgElevated,
                            modifier = Modifier
                                .size(if (isTvModal) 28.dp else 34.dp)
                                .clip(CircleShape)
                                .vesselFocusBorder(CircleShape)
                                .clickable { showFeedsModal = false },
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.Default.Close,
                                    contentDescription = VesselI18n.tr("common.close"),
                                    tint = palette.textPrimary,
                                    modifier = Modifier.size(if (isTvModal) 15.dp else 18.dp),
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = palette.border.copy(alpha = 0.45f))

                    // Scrollable Body (Desktop .picker-groups)
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState())
                            .padding(
                                horizontal = if (isTvModal) 12.dp else 16.dp,
                                vertical = if (isTvModal) 10.dp else 14.dp,
                            ),
                        verticalArrangement = Arrangement.spacedBy(if (isTvModal) 10.dp else 14.dp),
                    ) {
                        // 1. Spotlight Hero Source Section (Desktop .hero-source-section)
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = palette.accent.copy(alpha = 0.06f),
                            border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.22f)),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(if (isTvModal) 10.dp else 12.dp),
                                verticalArrangement = Arrangement.spacedBy(if (isTvModal) 6.dp else 8.dp),
                            ) {
                                Text(
                                    text = VesselI18n.tr("settings.hero_banner"),
                                    fontWeight = FontWeight.Bold,
                                    style = if (isTvModal) MaterialTheme.typography.labelMedium else MaterialTheme.typography.labelLarge,
                                    color = palette.textPrimary,
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    listOf("full", "compact", "hidden").forEach { mode ->
                                        VesselFilterChip(
                                            selected = draftHeroBanner == mode,
                                            onClick = { draftHeroBanner = mode },
                                            label = VesselI18n.tr("settings.hero_$mode"),
                                        )
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = VesselI18n.tr("home.hero_source_title", "Öne Çıkan Vitrin Kaynağı"),
                                        fontWeight = FontWeight.Bold,
                                        style = if (isTvModal) MaterialTheme.typography.labelMedium else MaterialTheme.typography.labelLarge,
                                        color = palette.textPrimary,
                                        modifier = Modifier.weight(1f).padding(end = 8.dp),
                                    )
                                    VesselOutlinedButton(
                                        enabled = draftHeroPlugins.isNotEmpty(),
                                        onClick = { draftHeroPlugins = emptyList() },
                                        height = if (isTvModal) 26.dp else 28.dp,
                                        contentPadding = PaddingValues(horizontal = 9.dp, vertical = 0.dp),
                                    ) {
                                        Text(
                                            text = VesselI18n.tr("home.hero_source_auto"),
                                            style = MaterialTheme.typography.labelSmall,
                                        )
                                    }
                                }
                                Text(
                                    text = VesselI18n.tr("home.hero_source_hint"),
                                    style = if (isTvModal) MaterialTheme.typography.labelSmall else MaterialTheme.typography.bodySmall,
                                    color = palette.textMuted,
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    homeEligiblePlugins.forEach { entry ->
                                        val pid = entry.manifest.id
                                        val selected = pid in draftHeroPlugins
                                        Surface(
                                            shape = RoundedCornerShape(999.dp),
                                            color = if (selected) palette.accent.copy(alpha = 0.20f) else palette.bgElevated,
                                            border = BorderStroke(
                                                width = 1.dp,
                                                color = if (selected) palette.accent else palette.border.copy(alpha = 0.7f),
                                            ),
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(999.dp))
                                                .vesselFocusBorder(RoundedCornerShape(999.dp))
                                                .clickable { toggleDraftHero(pid) },
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(
                                                    horizontal = if (isTvModal) 8.dp else 10.dp,
                                                    vertical = if (isTvModal) 4.dp else 6.dp,
                                                ),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                            ) {
                                                Icon(
                                                    Icons.Default.AutoAwesome,
                                                    contentDescription = null,
                                                    tint = if (selected) palette.accent else palette.textMuted,
                                                    modifier = Modifier.size(12.dp),
                                                )
                                                Text(
                                                    text = entry.manifest.name,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = if (selected) palette.textPrimary else palette.textMuted,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // 2. Independent Catalog Order & Visibility Section
                        if (draftCatalogItems.isNotEmpty()) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = palette.accent.copy(alpha = 0.06f),
                                border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.22f)),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(
                                            text = VesselI18n.tr("home.catalog_order_title"),
                                            fontWeight = FontWeight.Bold,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = palette.textPrimary,
                                        )
                                        Text(
                                            text = VesselI18n.tr("home.catalog_order_hint"),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = palette.textMuted,
                                        )
                                    }

                                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        draftCatalogItems.forEachIndexed { idx, cat ->
                                            key(cat.key) {
                                            val isDragging = draggingIndex == idx
                                            val isHidden = cat.key in draftHiddenSections || cat.section.id in draftHiddenSections
                                            val (upReq, downReq) = catalogFocusRequesters.getOrPut(cat.key) { FocusRequester() to FocusRequester() }
                                            Surface(
                                                shape = RoundedCornerShape(9.dp),
                                                color = if (isDragging) palette.accent.copy(alpha = 0.16f) else palette.bgElevated,
                                                border = BorderStroke(
                                                    width = 1.dp,
                                                    color = if (isDragging) palette.accent else palette.border.copy(alpha = 0.7f),
                                                ),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .onSizeChanged { sz ->
                                                        if (sz.height > 0) rowHeightPx = sz.height
                                                    },
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                ) {
                                                    Icon(
                                                        Icons.Default.DragIndicator,
                                                        contentDescription = VesselI18n.tr("home.catalog_order_hint"),
                                                        tint = palette.textMuted,
                                                        modifier = Modifier
                                                            .size(22.dp)
                                                            .pointerInput(cat.key) {
                                                                detectVerticalDragGestures(
                                                                    onDragStart = {
                                                                        draggingIndex = draftCatalogItems.indexOfFirst { it.key == cat.key }
                                                                        dragAccumY = 0f
                                                                    },
                                                                    onDragEnd = {
                                                                        draggingIndex = -1
                                                                        dragAccumY = 0f
                                                                    },
                                                                    onDragCancel = {
                                                                        draggingIndex = -1
                                                                        dragAccumY = 0f
                                                                    },
                                                                    onVerticalDrag = { _, dragAmount ->
                                                                        val cur = draftCatalogItems.indexOfFirst { it.key == cat.key }
                                                                        if (cur == -1) return@detectVerticalDragGestures
                                                                        dragAccumY += dragAmount
                                                                        val stepPx = (rowHeightPx + 12).coerceAtLeast(60)
                                                                        if (dragAccumY > stepPx * 0.55f && cur < draftCatalogItems.lastIndex) {
                                                                            moveCatalogItem(cur, cur + 1)
                                                                            draggingIndex = cur + 1
                                                                            dragAccumY -= stepPx
                                                                        } else if (dragAccumY < -stepPx * 0.55f && cur > 0) {
                                                                            moveCatalogItem(cur, cur - 1)
                                                                            draggingIndex = cur - 1
                                                                            dragAccumY += stepPx
                                                                        }
                                                                    },
                                                                )
                                                            },
                                                    )
                                                    Box(
                                                        modifier = Modifier
                                                            .size(22.dp)
                                                            .clip(RoundedCornerShape(6.dp))
                                                            .background(palette.accent.copy(alpha = 0.18f)),
                                                        contentAlignment = Alignment.Center,
                                                    ) {
                                                        Text(
                                                            text = "${idx + 1}",
                                                            color = palette.accent,
                                                            style = MaterialTheme.typography.labelSmall,
                                                            fontWeight = FontWeight.Bold,
                                                        )
                                                    }
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text(
                                                            text = cat.section.title,
                                                            color = if (isHidden) palette.textMuted else palette.textPrimary,
                                                            style = MaterialTheme.typography.bodySmall,
                                                            fontWeight = FontWeight.SemiBold,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis,
                                                        )
                                                        Text(
                                                            text = cat.pluginName,
                                                            color = palette.textMuted,
                                                            style = MaterialTheme.typography.labelSmall,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis,
                                                        )
                                                    }
                                                    VesselCompactIconButton(
                                                        enabled = idx > 0,
                                                        size = 26.dp,
                                                        modifier = Modifier.focusRequester(upReq),
                                                        onClick = { moveCatalogItem(idx, idx - 1) },
                                                    ) {
                                                        Icon(
                                                            Icons.Default.KeyboardArrowUp,
                                                            contentDescription = VesselI18n.tr("iptv.move_up"),
                                                            tint = if (idx > 0) palette.textPrimary else palette.textMuted.copy(alpha = 0.35f),
                                                            modifier = Modifier.size(18.dp),
                                                        )
                                                    }
                                                    VesselCompactIconButton(
                                                        enabled = idx < draftCatalogItems.lastIndex,
                                                        size = 26.dp,
                                                        modifier = Modifier.focusRequester(downReq),
                                                        onClick = { moveCatalogItem(idx, idx + 1) },
                                                    ) {
                                                        Icon(
                                                            Icons.Default.KeyboardArrowDown,
                                                            contentDescription = VesselI18n.tr("iptv.move_down"),
                                                            tint = if (idx < draftCatalogItems.lastIndex) palette.textPrimary else palette.textMuted.copy(alpha = 0.35f),
                                                            modifier = Modifier.size(18.dp),
                                                        )
                                                    }
                                                    VesselCompactIconButton(
                                                        size = 26.dp,
                                                        onClick = { toggleCatalogVisibility(cat) },
                                                    ) {
                                                        Icon(
                                                            if (isHidden) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                                            contentDescription = VesselI18n.tr(if (isHidden) "home.show_catalog" else "home.hide_catalog"),
                                                            tint = if (isHidden) palette.textMuted.copy(alpha = 0.5f) else palette.accent,
                                                            modifier = Modifier.size(15.dp),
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

                        // 3. Grouped Enabled Plugins (Desktop .picker-group + .picker-grid)
                        grouped.forEach { (groupName, groupItems) ->
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = groupName,
                                        fontWeight = FontWeight.Bold,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = palette.textPrimary,
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        VesselOutlinedButton(
                                            onClick = { toggleGroup(groupItems, true) },
                                            height = 26.dp,
                                            contentPadding = PaddingValues(horizontal = 9.dp, vertical = 0.dp),
                                        ) {
                                            Text(VesselI18n.tr("common.all"), style = MaterialTheme.typography.labelSmall)
                                        }
                                        VesselOutlinedButton(
                                            onClick = { toggleGroup(groupItems, false) },
                                            height = 26.dp,
                                            contentPadding = PaddingValues(horizontal = 9.dp, vertical = 0.dp),
                                        ) {
                                            Text(VesselI18n.tr("common.none"), style = MaterialTheme.typography.labelSmall)
                                        }
                                    }
                                }

                                val cols = if (isTvModal) 3 else 2
                                groupItems.chunked(cols).forEach { rowItems ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(if (isTvModal) 6.dp else 8.dp),
                                    ) {
                                        rowItems.forEach { entry ->
                                            val pid = entry.manifest.id
                                            val checked = pid in draftSelection
                                            Surface(
                                                shape = RoundedCornerShape(if (isTvModal) 8.dp else 10.dp),
                                                color = if (checked) palette.accent.copy(alpha = 0.14f) else palette.bgElevated,
                                                border = BorderStroke(
                                                    width = 1.dp,
                                                    color = if (checked) palette.accent else palette.border.copy(alpha = 0.7f),
                                                ),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .clip(RoundedCornerShape(if (isTvModal) 8.dp else 10.dp))
                                                    .vesselFocusBorder(RoundedCornerShape(if (isTvModal) 8.dp else 10.dp))
                                                    .clickable { toggleDraftHome(pid) },
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(
                                                        horizontal = if (isTvModal) 6.dp else 8.dp,
                                                        vertical = if (isTvModal) 4.dp else 6.dp,
                                                    ),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                ) {
                                                    Checkbox(
                                                        checked = checked,
                                                        onCheckedChange = { toggleDraftHome(pid) },
                                                        modifier = Modifier.size(if (isTvModal) 24.dp else 32.dp),
                                                    )
                                                    Spacer(Modifier.width(4.dp))
                                                    Text(
                                                        text = entry.manifest.name,
                                                        style = if (isTvModal) MaterialTheme.typography.labelSmall else MaterialTheme.typography.bodySmall,
                                                        fontWeight = FontWeight.Medium,
                                                        color = palette.textPrimary,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                        modifier = Modifier.weight(1f),
                                                    )
                                                }
                                            }
                                        }
                                        repeat(cols - rowItems.size) {
                                            Spacer(Modifier.weight(1f))
                                        }
                                    }
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = palette.border.copy(alpha = 0.45f))

                    // Modal Footer (Desktop .picker-foot)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(
                                horizontal = if (isTvModal) 14.dp else 16.dp,
                                vertical = if (isTvModal) 8.dp else 12.dp,
                            ),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "${draftSelection.size} ${VesselI18n.tr("home.active_count", "aktif")}",
                            style = if (isTvModal) MaterialTheme.typography.labelSmall else MaterialTheme.typography.labelMedium,
                            color = palette.textMuted,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            VesselTextButton(
                                height = if (isTvModal) 30.dp else LocalVesselUiTokens.current.textButtonHeight,
                                onClick = { showFeedsModal = false },
                            ) {
                                Text(VesselI18n.tr("common.cancel"))
                            }
                            VesselButton(
                                height = if (isTvModal) 30.dp else 34.dp,
                                onClick = {
                                    showFeedsModal = false
                                    val nextSelected = draftSelection.toList()
                                    val nextHero = draftHeroPlugins.toList().takeIf { it.isNotEmpty() }
                                    scope.launch {
                                        repo.saveUiPreferences(
                                            prefs.copy(
                                                home = prefs.home.copy(
                                                    heroBanner = draftHeroBanner,
                                                    selectedPlugins = nextSelected,
                                                    heroPlugins = nextHero,
                                                    catalogOrder = draftCatalogItems.map { it.key },
                                                    hiddenSections = draftHiddenSections,
                                                ),
                                            ),
                                        )
                                        loadHome(forceRefresh = false)
                                    }
                                },
                            ) {
                                Text(VesselI18n.tr("common.save"))
                            }
                        }
                    }
                }
            }
        }
    }

    heroSourceModal?.let { modal ->
        AlertDialog(
            onDismissRequest = { heroSourceModal = null },
            title = {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(VesselI18n.tr("details.select_stream"), fontWeight = FontWeight.Bold)
                    Text(
                        text = if (modal.detail.type == "movie") {
                            modal.detail.title
                        } else {
                            "${modal.detail.title} · S${modal.episode.season}:E${modal.episode.episode}"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.textMuted,
                    )
                }
            },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    modal.streamResult.streams.forEachIndexed { idx, cand ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = palette.bgElevated,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .vesselFocusBorder(RoundedCornerShape(10.dp))
                                .clickable {
                                    heroSourceModal = null
                                    onPlayHero(modal.pluginId, modal.nativeId, modal.detail, modal.episode, modal.streamResult, idx, modal.resumePosMs)
                                },
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(cand.label, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                                    Text(
                                        listOfNotNull(cand.pluginName ?: cand.pluginId, cand.quality, cand.kind.uppercase(Locale.US), cand.audioType)
                                            .joinToString(" · "),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.textMuted,
                                    )
                                }
                                Icon(Icons.Default.PlayArrow, contentDescription = null, tint = palette.accent, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            },
            confirmButton = {
                VesselTextButton(onClick = { heroSourceModal = null }) {
                    Text(VesselI18n.tr("common.close"))
                }
            },
        )
    }

    editingCwEntry?.let { entry ->
        var episodesList by remember(entry) { mutableStateOf<List<Episode>>(emptyList()) }
        var progressRows by remember(entry) { mutableStateOf<List<PlaybackProgress>>(emptyList()) }
        var loadingEps by remember(entry) { mutableStateOf(entry.mediaType != "movie") }
        var savingEdit by remember(entry) { mutableStateOf(false) }
        var showEpMenu by remember(entry) { mutableStateOf(false) }
        var seasonText by remember(entry) { mutableStateOf((if (entry.season > 0) entry.season else 1).toString()) }
        var episodeText by remember(entry) { mutableStateOf((if (entry.episode > 0) entry.episode else 1).toString()) }
        var streamIdState by remember(entry) { mutableStateOf(entry.streamId) }
        var epTitleState by remember(entry) { mutableStateOf(entry.episodeTitle ?: "") }
        val defaultDur = (entry.durationMs.takeIf { it > 60_000L }
            ?: if (entry.mediaType == "movie") 110L * 60_000L else 24L * 60_000L)
        var durMs by remember(entry) { mutableStateOf(defaultDur) }
        val maxMin = (durMs / 60_000L).toInt().coerceAtLeast(1)
        var watchedMinText by remember(entry) {
            mutableStateOf(((entry.positionMs / 60_000L).toInt().coerceIn(0, maxMin)).toString())
        }
        var progressPct by remember(entry) {
            mutableFloatStateOf(
                if (durMs > 0L) ((entry.positionMs.toFloat() / durMs.toFloat()) * 100f).coerceIn(0f, 95f) else 0f,
            )
        }

        fun syncTimingFor(seasonNum: Int, episodeNum: Int, sid: String) {
            val matched = progressRows.firstOrNull { sid.isNotBlank() && it.streamId == sid }
                ?: progressRows.firstOrNull { it.season == seasonNum && it.episode == episodeNum }
            val fallbackDur = progressRows.firstOrNull { it.durationMs > 60_000L }?.durationMs
                ?: entry.durationMs.takeIf { it > 60_000L }
                ?: if (entry.mediaType == "movie") 110L * 60_000L else 24L * 60_000L
            val nextDur = matched?.durationMs?.takeIf { it > 60_000L } ?: fallbackDur
            val pos = matched?.positionMs ?: if (sid == entry.streamId) entry.positionMs else 0L
            durMs = nextDur
            val curMax = (nextDur / 60_000L).toInt().coerceAtLeast(1)
            watchedMinText = ((pos / 60_000L).toInt().coerceIn(0, curMax)).toString()
            progressPct = ((pos.toFloat() / nextDur.toFloat()) * 100f).coerceIn(0f, 95f)
        }

        LaunchedEffect(entry) {
            runCatching {
                val pRows = runCatching { repo.listMediaWatchProgress(entry.media.pluginId, entry.media.nativeId) }.getOrDefault(emptyList())
                progressRows = pRows
                if (entry.mediaType != "movie") {
                    val det = runCatching { repo.getDetails(entry.media.pluginId, entry.media.nativeId) }.getOrNull()
                    if (det != null) {
                        episodesList = det.episodes
                    }
                }
                syncTimingFor(seasonText.toIntOrNull() ?: 1, episodeText.toIntOrNull() ?: 1, streamIdState)
            }
            loadingEps = false
        }

        AlertDialog(
            onDismissRequest = { if (!savingEdit) editingCwEntry = null },
            title = {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(VesselI18n.tr("home.edit_cw"), fontWeight = FontWeight.Bold)
                    Text(entry.title, style = MaterialTheme.typography.bodySmall, color = palette.textMuted)
                }
            },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (entry.mediaType != "movie") {
                        if (episodesList.isNotEmpty()) {
                            Box {
                                val selectedEp = episodesList.firstOrNull { it.streamId == streamIdState }
                                val epLabel = selectedEp?.let {
                                    "S${it.season} · E${it.episode}${it.title?.takeIf { t -> t.isNotBlank() }?.let { t -> " — $t" } ?: ""}"
                                } ?: "S$seasonText · E$episodeText"
                                VesselOutlinedButton(onClick = { showEpMenu = true }, modifier = Modifier.fillMaxWidth()) {
                                    Text(epLabel, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                    Icon(Icons.Default.KeyboardArrowDown, contentDescription = null, modifier = Modifier.size(16.dp))
                                }
                                DropdownMenu(expanded = showEpMenu, onDismissRequest = { showEpMenu = false }) {
                                    episodesList.forEach { epItem ->
                                        DropdownMenuItem(
                                            text = {
                                                Text("S${epItem.season} · E${epItem.episode}${epItem.title?.takeIf { t -> t.isNotBlank() }?.let { t -> " — $t" } ?: ""}")
                                            },
                                            onClick = {
                                                showEpMenu = false
                                                streamIdState = epItem.streamId
                                                seasonText = epItem.season.toString()
                                                episodeText = epItem.episode.toString()
                                                epTitleState = epItem.title ?: ""
                                                syncTimingFor(epItem.season, epItem.episode, epItem.streamId)
                                            },
                                        )
                                    }
                                }
                            }
                        } else if (loadingEps) {
                            Text(VesselI18n.tr("common.loading"), style = MaterialTheme.typography.labelSmall, color = palette.textMuted)
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            VesselOutlinedTextField(
                                value = seasonText,
                                onValueChange = { v ->
                                    val clean = v.filter { it.isDigit() }
                                    seasonText = clean
                                    val s = clean.toIntOrNull() ?: 1
                                    val e = episodeText.toIntOrNull() ?: 1
                                    episodesList.firstOrNull { it.season == s && it.episode == e }?.let { m ->
                                        streamIdState = m.streamId
                                        epTitleState = m.title ?: ""
                                        syncTimingFor(s, e, m.streamId)
                                    }
                                },
                                label = { Text(VesselI18n.tr("home.cw_season")) },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.weight(1f).vesselDpadInputEscape(isTextEmpty = seasonText.isEmpty()),
                            )
                            VesselOutlinedTextField(
                                value = episodeText,
                                onValueChange = { v ->
                                    val clean = v.filter { it.isDigit() }
                                    episodeText = clean
                                    val s = seasonText.toIntOrNull() ?: 1
                                    val e = clean.toIntOrNull() ?: 1
                                    episodesList.firstOrNull { it.season == s && it.episode == e }?.let { m ->
                                        streamIdState = m.streamId
                                        epTitleState = m.title ?: ""
                                        syncTimingFor(s, e, m.streamId)
                                    }
                                },
                                label = { Text(VesselI18n.tr("home.cw_ep_num")) },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.weight(1f).vesselDpadInputEscape(isTextEmpty = episodeText.isEmpty()),
                            )
                        }
                    }

                    val curDurMin = (durMs / 60_000L).toInt().coerceAtLeast(1)
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(VesselI18n.tr("home.cw_progress"), style = MaterialTheme.typography.labelMedium, color = palette.textMuted)
                            Text("${progressPct.toInt()}%", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        }
                        Slider(
                            value = progressPct,
                            onValueChange = { pct ->
                                progressPct = pct
                                watchedMinText = ((curDurMin * pct) / 100f).toInt().toString()
                            },
                            valueRange = 0f..95f,
                            modifier = Modifier
                                .vesselFocusBorder(RoundedCornerShape(8.dp))
                                .onPreviewKeyEvent { ev ->
                                    if (ev.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                                    when (ev.key) {
                                        Key.DirectionLeft -> {
                                            val next = (progressPct - 5f).coerceIn(0f, 95f)
                                            progressPct = next
                                            watchedMinText = ((curDurMin * next) / 100f).toInt().toString()
                                            true
                                        }
                                        Key.DirectionRight -> {
                                            val next = (progressPct + 5f).coerceIn(0f, 95f)
                                            progressPct = next
                                            watchedMinText = ((curDurMin * next) / 100f).toInt().toString()
                                            true
                                        }
                                        else -> false
                                    }
                                },
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        VesselOutlinedTextField(
                            value = watchedMinText,
                            onValueChange = { v ->
                                val clean = v.filter { it.isDigit() }
                                watchedMinText = clean
                                val mins = (clean.toIntOrNull() ?: 0).coerceIn(0, curDurMin)
                                progressPct = ((mins.toFloat() / curDurMin.toFloat()) * 100f).coerceIn(0f, 99f)
                            },
                            label = { Text(VesselI18n.tr("home.cw_watched_min")) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f).vesselDpadInputEscape(isTextEmpty = watchedMinText.isEmpty()),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(VesselI18n.tr("home.cw_duration_min"), style = MaterialTheme.typography.labelSmall, color = palette.textMuted)
                            Text("$curDurMin min", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        VesselTextButton(
                            enabled = !savingEdit,
                            onClick = {
                                scope.launch {
                                    repo.deleteWatchProgress(entry.media.pluginId, entry.media.nativeId)
                                    editingCwEntry = null
                                    loadHome()
                                }
                            },
                        ) {
                            Icon(Icons.Default.Delete, contentDescription = null, tint = palette.danger, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(VesselI18n.tr("common.remove"), color = palette.danger)
                        }
                        VesselOutlinedButton(
                            enabled = !savingEdit,
                            onClick = {
                                savingEdit = true
                                scope.launch {
                                    val s = if (entry.mediaType == "movie") entry.season else (seasonText.toIntOrNull() ?: 1).coerceAtLeast(0)
                                    val e = if (entry.mediaType == "movie") entry.episode else (episodeText.toIntOrNull() ?: 1).coerceAtLeast(0)
                                    val matchedEp = episodesList.firstOrNull { it.streamId == streamIdState || (it.season == s && it.episode == e) }
                                    val safeDur = durMs.coerceAtLeast(60_000L)
                                    runCatching {
                                        repo.recordProgress(
                                            PlaybackProgress(
                                                media = entry.media,
                                                streamId = matchedEp?.streamId ?: streamIdState,
                                                canonicalId = entry.canonicalId,
                                                season = s,
                                                episode = e,
                                                absoluteEpisode = matchedEp?.absoluteEpisode ?: entry.absoluteEpisode,
                                                title = entry.title,
                                                posterUrl = entry.poster,
                                                backdropUrl = entry.backdrop,
                                                episodeTitle = matchedEp?.title ?: epTitleState.ifBlank { entry.episodeTitle },
                                                positionMs = safeDur,
                                                durationMs = safeDur,
                                                completed = true,
                                            ),
                                        )
                                        loadHome()
                                        editingCwEntry = null
                                    }.onFailure { repo.notifyError(it, "Failed to update progress") }
                                    savingEdit = false
                                }
                            },
                        ) {
                            Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(VesselI18n.tr("home.cw_mark_done"), style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            },
            confirmButton = {
                VesselButton(
                    enabled = !savingEdit,
                    onClick = {
                        savingEdit = true
                        scope.launch {
                            val s = if (entry.mediaType == "movie") entry.season else (seasonText.toIntOrNull() ?: 1).coerceAtLeast(0)
                            val e = if (entry.mediaType == "movie") entry.episode else (episodeText.toIntOrNull() ?: 1).coerceAtLeast(0)
                            val matchedEp = episodesList.firstOrNull { it.streamId == streamIdState || (it.season == s && it.episode == e) }
                            val safeDur = durMs.coerceAtLeast(60_000L)
                            val posMs = ((safeDur * progressPct) / 100f).toLong().coerceIn(10_000L, safeDur)
                            runCatching {
                                repo.recordProgress(
                                    PlaybackProgress(
                                        media = entry.media,
                                        streamId = matchedEp?.streamId ?: streamIdState,
                                        canonicalId = entry.canonicalId,
                                        season = s,
                                        episode = e,
                                        absoluteEpisode = matchedEp?.absoluteEpisode ?: entry.absoluteEpisode,
                                        title = entry.title,
                                        posterUrl = entry.poster,
                                        backdropUrl = entry.backdrop,
                                        episodeTitle = matchedEp?.title ?: epTitleState.ifBlank { entry.episodeTitle },
                                        positionMs = posMs,
                                        durationMs = safeDur,
                                        completed = false,
                                    ),
                                )
                                loadHome()
                                editingCwEntry = null
                                repo.notify("${entry.title} · ${VesselI18n.tr("common.save")}")
                            }.onFailure { repo.notifyError(it, "Failed to update progress") }
                            savingEdit = false
                        }
                    },
                ) {
                    Text(VesselI18n.tr("common.save"))
                }
            },
            dismissButton = {
                VesselTextButton(enabled = !savingEdit, onClick = { editingCwEntry = null }) {
                    Text(VesselI18n.tr("common.cancel"))
                }
            },
        )
    }
}
