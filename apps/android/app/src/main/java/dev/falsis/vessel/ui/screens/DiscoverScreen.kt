package dev.falsis.vessel.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import dev.falsis.vessel.data.DiscoverCatalogMosaic
import dev.falsis.vessel.data.DiscoverItem
import dev.falsis.vessel.data.DiscoverLayoutEngine
import dev.falsis.vessel.data.HomeSection
import dev.falsis.vessel.data.LibraryItem
import dev.falsis.vessel.data.MediaRef
import dev.falsis.vessel.data.VesselRepository
import dev.falsis.vessel.ui.components.VesselButton
import dev.falsis.vessel.ui.components.VesselCompactIconButton
import dev.falsis.vessel.ui.components.VesselFilterChip
import dev.falsis.vessel.ui.components.VesselOutlinedButton
import dev.falsis.vessel.ui.components.VesselSearchField
import dev.falsis.vessel.ui.components.VesselSwitchRow
import dev.falsis.vessel.ui.components.VesselTextButton
import dev.falsis.vessel.ui.components.vesselFocusBorder
import dev.falsis.vessel.ui.components.vesselTopSafeInset
import dev.falsis.vessel.ui.i18n.VesselI18n
import dev.falsis.vessel.ui.theme.LocalVesselFloatingNavInset
import dev.falsis.vessel.ui.theme.LocalVesselNestedScroll
import dev.falsis.vessel.ui.theme.LocalVesselPalette
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DiscoverScreen(
    repo: VesselRepository,
    initialPluginId: String? = null,
    embedded: Boolean = false,
    onOpenDetails: (pluginId: String, nativeId: String) -> Unit,
) {
    val palette = LocalVesselPalette.current
    val nestedScrollConn = LocalVesselNestedScroll.current
    val scope = rememberCoroutineScope()

    val plugins by repo.plugins.collectAsState()
    val shelves by repo.homeFeedShelves.collectAsState()
    val loadingHome by repo.homeFeedLoading.collectAsState()
    val prefs by repo.uiPreferences.collectAsState()
    val discoverPrefs = prefs.discover

    val vodPlugins = remember(plugins) {
        plugins.filter { p ->
            p.enabled && p.manifest.capabilities.any { it == "vod" || it == "search" } &&
                !p.manifest.capabilities.all { it == "live_tv" }
        }
    }

    var selectedPluginId by remember(initialPluginId) { mutableStateOf(initialPluginId) }
    var typeFilter by remember { mutableStateOf("all") }
    var spotlightIndex by remember { mutableIntStateOf(0) }
    var showBlocksDialog by remember { mutableStateOf(false) }
    var activeMosaic by remember { mutableStateOf<DiscoverCatalogMosaic?>(null) }
    var roulettePick by remember { mutableStateOf<DiscoverItem?>(null) }
    var rouletteSpinning by remember { mutableStateOf(false) }

    val feedsByPlugin = remember(shelves) {
        val map = LinkedHashMap<String, List<HomeSection>>()
        for (shelf in shelves) {
            if (shelf.sections.isNotEmpty()) {
                map[shelf.pluginId] = shelf.sections
            }
        }
        map
    }

    // Trigger SWR load if shelves are still empty
    LaunchedEffect(vodPlugins) {
        if (shelves.isEmpty() && vodPlugins.isNotEmpty()) {
            repo.loadHomeFeedsProgressive(vodPlugins.map { it.manifest.id }, forceRefresh = false)
        }
    }

    val layout = remember(vodPlugins, feedsByPlugin, selectedPluginId, typeFilter) {
        DiscoverLayoutEngine.build(vodPlugins, feedsByPlugin, selectedPluginId, typeFilter)
    }

    LaunchedEffect(layout.spotlights.size) {
        if (spotlightIndex >= layout.spotlights.size) spotlightIndex = 0
    }

    fun addToLibrary(item: DiscoverItem) {
        scope.launch {
            runCatching {
                repo.upsertLibrary(
                    LibraryItem(
                        media = MediaRef(item.pluginId, item.summary.nativeId),
                        mediaType = item.summary.type,
                        isAnime = item.summary.isAnime,
                        title = item.summary.title,
                        posterUrl = item.summary.poster,
                        year = item.summary.year,
                        status = "plan_to_watch",
                    ),
                )
            }.onSuccess {
                repo.notify("${item.summary.title} · ${VesselI18n.tr("discover.added_to_list")}")
            }.onFailure {
                repo.notifyError(it, "Failed to add to list")
            }
        }
    }

    fun spinRoulette() {
        val pool = layout.roulettePool
        if (pool.isEmpty() || rouletteSpinning) return
        rouletteSpinning = true
        scope.launch {
            repeat(5) {
                roulettePick = pool.random()
                delay(75)
            }
            roulettePick = pool.random()
            rouletteSpinning = false
        }
    }

    val pluginDiscoverWidgets = remember(vodPlugins, selectedPluginId) {
        vodPlugins.filter { p ->
            (selectedPluginId == null || p.manifest.id == selectedPluginId) &&
                p.manifest.uiModules.any { m -> m.slot == "discover_widget" }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .then(if (embedded) Modifier else Modifier.background(palette.bgBase).vesselTopSafeInset())
            .then(nestedScrollConn?.let { Modifier.nestedScroll(it) } ?: Modifier),
        contentPadding = PaddingValues(
            start = if (embedded) 0.dp else 16.dp,
            top = if (embedded) 6.dp else 14.dp,
            end = if (embedded) 0.dp else 16.dp,
            bottom = 38.dp + LocalVesselFloatingNavInset.current,
        ),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        // Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = VesselI18n.tr("discover.title"),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = VesselI18n.tr("discover.subtitle"),
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textMuted,
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    VesselCompactIconButton(
                        size = 36.dp,
                        containerColor = palette.bgSurface,
                        borderColor = palette.border.copy(alpha = 0.6f),
                        onClick = {
                            scope.launch {
                                val ids = vodPlugins.map { it.manifest.id }
                                if (ids.isNotEmpty()) repo.loadHomeFeedsProgressive(ids, forceRefresh = true)
                            }
                        },
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null, tint = palette.textPrimary, modifier = Modifier.size(18.dp))
                    }
                    VesselCompactIconButton(
                        size = 36.dp,
                        containerColor = palette.bgSurface,
                        borderColor = palette.border.copy(alpha = 0.6f),
                        onClick = { showBlocksDialog = true },
                    ) {
                        Icon(Icons.Default.Tune, contentDescription = VesselI18n.tr("discover.blocks_settings"), tint = palette.accent, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }

        // Plugin Capsules
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                VesselFilterChip(
                    selected = selectedPluginId == null,
                    onClick = { selectedPluginId = null },
                    label = VesselI18n.tr("discover.all_plugins"),
                )
                vodPlugins.forEach { plug ->
                    VesselFilterChip(
                        selected = selectedPluginId == plug.manifest.id,
                        onClick = {
                            selectedPluginId = if (selectedPluginId == plug.manifest.id) null else plug.manifest.id
                        },
                        label = plug.manifest.name,
                    )
                }
            }
        }

        // Type Filter Chips
        item {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf(
                    "all" to VesselI18n.tr("discover.type_all"),
                    "movie" to VesselI18n.tr("discover.type_movie"),
                    "series" to VesselI18n.tr("discover.type_series"),
                    "anime" to VesselI18n.tr("discover.type_anime"),
                ).forEach { (key, label) ->
                    VesselFilterChip(
                        selected = typeFilter == key,
                        onClick = { typeFilter = key },
                        label = label,
                    )
                }
            }
        }

        if (layout.roulettePool.isEmpty()) {
            item {
                Surface(shape = RoundedCornerShape(16.dp), color = palette.bgSurface) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        if (loadingHome) {
                            CircularProgressIndicator(modifier = Modifier.size(26.dp), strokeWidth = 2.5.dp)
                            Text(VesselI18n.tr("discover.loading"), color = palette.textMuted)
                        } else {
                            Text(VesselI18n.tr("discover.empty"), color = palette.textMuted)
                        }
                    }
                }
            }
        } else {
            // 1. Editorial Spotlight
            if (discoverPrefs.showSpotlight && layout.spotlights.isNotEmpty()) {
                val active = layout.spotlights[spotlightIndex.coerceIn(0, layout.spotlights.lastIndex)]
                item(key = "discover-spotlight") {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = palette.bgSurface,
                        border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.25f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(270.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .vesselFocusBorder(RoundedCornerShape(20.dp))
                            .clickable { onOpenDetails(active.pluginId, active.summary.nativeId) },
                    ) {
                        Box(modifier = Modifier.fillMaxSize()) {
                            if (!active.summary.poster.isNullOrBlank()) {
                                AsyncImage(
                                    model = active.summary.poster,
                                    contentDescription = active.summary.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.verticalGradient(
                                            0.0f to Color.Black.copy(alpha = 0.18f),
                                            0.5f to Color.Black.copy(alpha = 0.58f),
                                            1.0f to Color.Black.copy(alpha = 0.92f),
                                        ),
                                    ),
                            )
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = palette.accent.copy(alpha = 0.9f),
                                modifier = Modifier.align(Alignment.TopStart).padding(14.dp),
                            ) {
                                Text(
                                    text = VesselI18n.tr("discover.spotlight_badge"),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.Black,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                )
                            }
                            Column(
                                modifier = Modifier.align(Alignment.BottomStart).padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = active.summary.title,
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(active.pluginName, style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.85f))
                                    active.summary.year?.let {
                                        Text("· $it", style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.78f))
                                    }
                                    active.summary.rating?.takeIf { it > 0f }?.let { r ->
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                            Icon(Icons.Default.Star, contentDescription = null, tint = Color(0xFFFACC15), modifier = Modifier.size(14.dp))
                                            Text(String.format("%.1f", r), style = MaterialTheme.typography.labelMedium, color = Color.White)
                                        }
                                    }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    VesselButton(onClick = { onOpenDetails(active.pluginId, active.summary.nativeId) }) {
                                        Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(VesselI18n.tr("discover.view_details"))
                                    }
                                    VesselOutlinedButton(onClick = { addToLibrary(active) }) {
                                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(15.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(VesselI18n.tr("discover.add_to_list"))
                                    }
                                    Spacer(Modifier.weight(1f))
                                    if (layout.spotlights.size > 1) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                            layout.spotlights.forEachIndexed { idx, _ ->
                                                Box(
                                                    modifier = Modifier
                                                        .size(if (idx == spotlightIndex) 18.dp else 7.dp, 7.dp)
                                                        .clip(CircleShape)
                                                        .background(if (idx == spotlightIndex) palette.accent else Color.White.copy(alpha = 0.4f))
                                                        .clickable { spotlightIndex = idx },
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

            // 2. Asymmetric Bento Grid
            if (discoverPrefs.showBento && layout.bentoItems.size >= 3) {
                item(key = "discover-bento") {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = VesselI18n.tr("discover.bento_title"),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                            val isWide = maxWidth >= 600.dp
                            val lead = layout.bentoItems[0]
                            val side = layout.bentoItems.drop(1).take(if (isWide) 4 else 2)
                            if (isWide) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().height(250.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    BentoTile(
                                        item = lead,
                                        isLarge = true,
                                        modifier = Modifier.weight(1.25f).fillMaxHeight(),
                                        onClick = { onOpenDetails(lead.pluginId, lead.summary.nativeId) },
                                    )
                                    Column(
                                        modifier = Modifier.weight(1f).fillMaxHeight(),
                                        verticalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        side.chunked(2).forEach { pair ->
                                            Row(
                                                modifier = Modifier.weight(1f).fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                            ) {
                                                pair.forEach { entry ->
                                                    BentoTile(
                                                        item = entry,
                                                        isLarge = false,
                                                        modifier = Modifier.weight(1f).fillMaxHeight(),
                                                        onClick = { onOpenDetails(entry.pluginId, entry.summary.nativeId) },
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            } else {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    BentoTile(
                                        item = lead,
                                        isLarge = true,
                                        modifier = Modifier.fillMaxWidth().height(180.dp),
                                        onClick = { onOpenDetails(lead.pluginId, lead.summary.nativeId) },
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth().height(130.dp),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        side.forEach { entry ->
                                            BentoTile(
                                                item = entry,
                                                isLarge = false,
                                                modifier = Modifier.weight(1f).fillMaxHeight(),
                                                onClick = { onOpenDetails(entry.pluginId, entry.summary.nativeId) },
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 3. Top 10 Ranked Rail
            if (discoverPrefs.showTop10 && layout.top10.isNotEmpty()) {
                item(key = "discover-top10") {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = VesselI18n.tr("discover.top10_title"),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                            itemsIndexed(layout.top10, key = { _, it -> "t10:${it.key}" }) { idx, item ->
                                Box(
                                    modifier = Modifier
                                        .width(152.dp)
                                        .height(178.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .vesselFocusBorder(RoundedCornerShape(14.dp))
                                        .clickable { onOpenDetails(item.pluginId, item.summary.nativeId) },
                                ) {
                                    Text(
                                        text = "${idx + 1}",
                                        fontSize = 86.sp,
                                        fontWeight = FontWeight.Black,
                                        color = palette.accent.copy(alpha = 0.28f),
                                        modifier = Modifier.align(Alignment.BottomStart).padding(start = 2.dp, bottom = 0.dp),
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = palette.bgElevated,
                                        modifier = Modifier
                                            .width(114.dp)
                                            .height(166.dp)
                                            .align(Alignment.CenterEnd),
                                    ) {
                                        Box {
                                            if (!item.summary.poster.isNullOrBlank()) {
                                                AsyncImage(
                                                    model = item.summary.poster,
                                                    contentDescription = item.summary.title,
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier.fillMaxSize(),
                                                )
                                            }
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .background(
                                                        Brush.verticalGradient(
                                                            0.55f to Color.Transparent,
                                                            1.0f to Color.Black.copy(alpha = 0.85f),
                                                        ),
                                                    ),
                                            )
                                            Text(
                                                text = item.summary.title,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = Color.White,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.align(Alignment.BottomStart).padding(6.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 4. Surprise Roulette
            if (discoverPrefs.showRoulette && layout.roulettePool.isNotEmpty()) {
                val pick = roulettePick ?: layout.roulettePool.first()
                item(key = "discover-roulette") {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = palette.bgSurface,
                        border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.35f)),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(palette.accent.copy(alpha = 0.14f), Color.Transparent),
                                    ),
                                )
                                .padding(14.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = palette.bgElevated,
                                modifier = Modifier
                                    .width(74.dp)
                                    .height(106.dp)
                                    .clickable { onOpenDetails(pick.pluginId, pick.summary.nativeId) },
                            ) {
                                if (!pick.summary.poster.isNullOrBlank()) {
                                    AsyncImage(
                                        model = pick.summary.poster,
                                        contentDescription = pick.summary.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize().alpha(if (rouletteSpinning) 0.55f else 1f),
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                    Icon(Icons.Default.Casino, contentDescription = null, tint = palette.accent, modifier = Modifier.size(16.dp))
                                    Text(
                                        text = VesselI18n.tr("discover.roulette_title"),
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = palette.accent,
                                    )
                                }
                                Text(
                                    text = pick.summary.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "${pick.pluginName}${pick.summary.year?.let { " · $it" } ?: ""}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textMuted,
                                )
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    VesselButton(onClick = { spinRoulette() }, enabled = !rouletteSpinning) {
                                        Text(
                                            if (roulettePick == null) VesselI18n.tr("discover.roulette_spin")
                                            else VesselI18n.tr("discover.roulette_again"),
                                            style = MaterialTheme.typography.labelSmall,
                                        )
                                    }
                                    VesselOutlinedButton(onClick = { onOpenDetails(pick.pluginId, pick.summary.nativeId) }) {
                                        Text(VesselI18n.tr("discover.view_details"), style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 5. Glassmorphism Catalog Mosaics
            if (discoverPrefs.showCatalogMosaics && layout.mosaics.isNotEmpty()) {
                item(key = "discover-mosaics") {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = VesselI18n.tr("discover.mosaics_title"),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            itemsIndexed(layout.mosaics, key = { _, m -> m.id }) { _, mosaic ->
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = palette.bgSurface.copy(alpha = 0.85f),
                                    border = BorderStroke(1.dp, palette.border.copy(alpha = 0.65f)),
                                    modifier = Modifier
                                        .width(236.dp)
                                        .height(142.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                        .vesselFocusBorder(RoundedCornerShape(16.dp))
                                        .clickable { activeMosaic = mosaic },
                                ) {
                                    Box(modifier = Modifier.fillMaxSize().padding(12.dp)) {
                                        // Tilted 3-poster collage on right
                                        mosaic.previewPosters.take(3).forEachIndexed { i, url ->
                                            AsyncImage(
                                                model = url,
                                                contentDescription = null,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier
                                                    .size(width = 58.dp, height = 84.dp)
                                                    .align(Alignment.CenterEnd)
                                                    .graphicsLayer {
                                                        translationX = -(i * 22f)
                                                        rotationZ = (i - 1) * -7f
                                                    }
                                                    .clip(RoundedCornerShape(8.dp)),
                                            )
                                        }
                                        Column(
                                            modifier = Modifier.align(Alignment.BottomStart).fillMaxWidth(0.62f),
                                            verticalArrangement = Arrangement.spacedBy(2.dp),
                                        ) {
                                            Text(
                                                text = mosaic.pluginName,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = palette.accent,
                                                maxLines = 1,
                                            )
                                            Text(
                                                text = mosaic.sectionTitle,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            Text(
                                                text = VesselI18n.tr("discover.mosaics_items", "{count} titles")
                                                    .replace("{count}", "${mosaic.items.size}"),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = palette.textMuted,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 6. Plugin Studio UI DSL Discover Widgets slot indicator
            if (discoverPrefs.showPluginWidgets && pluginDiscoverWidgets.isNotEmpty()) {
                item(key = "discover-plugin-widgets") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = VesselI18n.tr("discover.plugin_modules"),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        pluginDiscoverWidgets.forEach { plug ->
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = palette.bgSurface,
                                border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.28f)),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(plug.manifest.name, fontWeight = FontWeight.SemiBold)
                                    Text("discover_widget", style = MaterialTheme.typography.labelSmall, color = palette.accent)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Blocks toggle dialog
    if (showBlocksDialog) {
        AlertDialog(
            onDismissRequest = { showBlocksDialog = false },
            title = { Text(VesselI18n.tr("discover.blocks_settings")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    fun updateDiscover(transform: (dev.falsis.vessel.data.DiscoverPreferences) -> dev.falsis.vessel.data.DiscoverPreferences) {
                        scope.launch {
                            repo.updateUiPreferences { cur -> cur.copy(discover = transform(cur.discover)) }
                        }
                    }
                    VesselSwitchRow(title = VesselI18n.tr("discover.block_spotlight"), checked = discoverPrefs.showSpotlight, onCheckedChange = { v -> updateDiscover { it.copy(showSpotlight = v) } })
                    VesselSwitchRow(title = VesselI18n.tr("discover.block_bento"), checked = discoverPrefs.showBento, onCheckedChange = { v -> updateDiscover { it.copy(showBento = v) } })
                    VesselSwitchRow(title = VesselI18n.tr("discover.block_top10"), checked = discoverPrefs.showTop10, onCheckedChange = { v -> updateDiscover { it.copy(showTop10 = v) } })
                    VesselSwitchRow(title = VesselI18n.tr("discover.block_mosaics"), checked = discoverPrefs.showCatalogMosaics, onCheckedChange = { v -> updateDiscover { it.copy(showCatalogMosaics = v) } })
                    VesselSwitchRow(title = VesselI18n.tr("discover.block_roulette"), checked = discoverPrefs.showRoulette, onCheckedChange = { v -> updateDiscover { it.copy(showRoulette = v) } })
                    VesselSwitchRow(title = VesselI18n.tr("discover.block_plugin_widgets"), checked = discoverPrefs.showPluginWidgets, onCheckedChange = { v -> updateDiscover { it.copy(showPluginWidgets = v) } })
                }
            },
            confirmButton = {
                VesselTextButton(onClick = { showBlocksDialog = false }) {
                    Text(VesselI18n.tr("common.close", "Close"))
                }
            },
        )
    }

    // Full-screen Catalog Grid overlay
    val mosaic = activeMosaic
    if (mosaic != null) {
        var filterQuery by remember(mosaic.id) { mutableStateOf("") }
        var sortMode by remember(mosaic.id) { mutableStateOf("default") }
        val shown = remember(mosaic.items, filterQuery, sortMode) {
            val q = filterQuery.trim().lowercase()
            val base = if (q.isEmpty()) mosaic.items else mosaic.items.filter { it.summary.title.lowercase().contains(q) }
            when (sortMode) {
                "rating" -> base.sortedByDescending { it.summary.rating ?: 0f }
                "year" -> base.sortedByDescending { it.summary.year ?: 0 }
                else -> base
            }
        }
        Surface(modifier = Modifier.fillMaxSize(), color = palette.bgBase) {
            Column(modifier = Modifier.fillMaxSize().vesselTopSafeInset().padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    VesselCompactIconButton(size = 36.dp, onClick = { activeMosaic = null }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = VesselI18n.tr("common.back"))
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(mosaic.sectionTitle, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(mosaic.pluginName, style = MaterialTheme.typography.labelSmall, color = palette.accent)
                    }
                }
                VesselSearchField(
                    value = filterQuery,
                    onValueChange = { filterQuery = it },
                    placeholder = VesselI18n.tr("discover.catalog_filter"),
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        "default" to VesselI18n.tr("discover.sort_default"),
                        "rating" to VesselI18n.tr("discover.sort_rating"),
                        "year" to VesselI18n.tr("discover.sort_year"),
                    ).forEach { (k, lbl) ->
                        VesselFilterChip(selected = sortMode == k, onClick = { sortMode = k }, label = lbl)
                    }
                }
                HorizontalDivider(color = palette.border.copy(alpha = 0.35f))
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 112.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    items(shown, key = { it.key }) { item ->
                        Column(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .vesselFocusBorder(RoundedCornerShape(10.dp))
                                .clickable {
                                    activeMosaic = null
                                    onOpenDetails(item.pluginId, item.summary.nativeId)
                                },
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = palette.bgSurface,
                                modifier = Modifier.fillMaxWidth().aspectRatio(2f / 3f),
                            ) {
                                if (!item.summary.poster.isNullOrBlank()) {
                                    AsyncImage(
                                        model = item.summary.poster,
                                        contentDescription = item.summary.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                }
                            }
                            Text(
                                text = item.summary.title,
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BentoTile(
    item: DiscoverItem,
    isLarge: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val palette = LocalVesselPalette.current
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = palette.bgSurface,
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .vesselFocusBorder(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            if (!item.summary.poster.isNullOrBlank()) {
                AsyncImage(
                    model = item.summary.poster,
                    contentDescription = item.summary.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0.35f to Color.Transparent,
                            1.0f to Color.Black.copy(alpha = 0.88f),
                        ),
                    ),
            )
            Column(
                modifier = Modifier.align(Alignment.BottomStart).padding(if (isLarge) 12.dp else 8.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                if (isLarge) {
                    Text(item.pluginName, style = MaterialTheme.typography.labelSmall, color = palette.accent, maxLines = 1)
                }
                Text(
                    text = item.summary.title,
                    style = if (isLarge) MaterialTheme.typography.titleMedium else MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = if (isLarge) 2 else 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
