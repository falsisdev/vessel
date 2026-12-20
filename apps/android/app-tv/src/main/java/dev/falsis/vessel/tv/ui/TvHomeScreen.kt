package dev.falsis.vessel.tv.ui

import android.util.Log
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Surface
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import dev.falsis.vessel.data.ContinueWatchingEntry
import dev.falsis.vessel.data.HomeSection
import dev.falsis.vessel.data.MediaSummary
import dev.falsis.vessel.data.VesselRepository
import dev.falsis.vessel.ui.i18n.VesselI18n
import dev.falsis.vessel.ui.theme.LocalVesselPalette
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private data class FocusedHero(
    val pluginId: String,
    val nativeId: String,
    val title: String,
    val subtitle: String,
    val backdrop: String?,
    val rating: Float? = null,
)

private data class HomeShelfRow(
    val key: String,
    val pluginId: String,
    val pluginName: String,
    val section: HomeSection,
    val items: List<MediaSummary>,
)

@Composable
fun TvHomeScreen(
    repo: VesselRepository,
    firstFocusRequester: FocusRequester = remember { FocusRequester() },
    onOpenDetails: (pluginId: String, nativeId: String) -> Unit,
    onOpenOnboarding: () -> Unit,
) {
    val palette = LocalVesselPalette.current
    val scope = rememberCoroutineScope()
    val plugins by repo.plugins.collectAsState()
    val shelves by repo.homeFeedShelves.collectAsState()
    val loading by repo.homeFeedLoading.collectAsState()
    val continueWatching by repo.continueWatching.collectAsState()
    val prefs by repo.uiPreferences.collectAsState()
    val homePrefs = prefs.home
    val cardPrefs = prefs.cards

    var showEditHomeModal by remember { mutableStateOf(false) }

    val vodPlugins = remember(plugins) {
        plugins.filter { p ->
            val caps = p.manifest.capabilities
            val isLiveOnly = caps.isNotEmpty() && caps.all { it == "live_tv" }
            val isSubOnly = caps.isNotEmpty() && caps.all { it == "subtitles" || it == "streams" }
            p.enabled && !isLiveOnly && !isSubOnly
        }
    }

    val activePluginIds = remember(vodPlugins, homePrefs.selectedPlugins) {
        val sel = homePrefs.selectedPlugins?.takeIf { it.isNotEmpty() }
        val filtered = if (sel == null) {
            vodPlugins.take(6).map { it.manifest.id }
        } else {
            vodPlugins.map { it.manifest.id }.filter { it in sel }
        }
        filtered.ifEmpty { vodPlugins.take(6).map { it.manifest.id } }
    }

    LaunchedEffect(activePluginIds) {
        if (activePluginIds.isNotEmpty() && (shelves.isEmpty() || shelves.none { it.pluginId in activePluginIds && it.sections.isNotEmpty() })) {
            repo.loadHomeFeedsProgressive(activePluginIds, forceRefresh = false)
        }
    }

    val orderedRows = remember(shelves, activePluginIds, homePrefs.hiddenSections, homePrefs.catalogOrder) {
        val raw = mutableListOf<HomeShelfRow>()
        for (shelf in shelves) {
            if (shelf.pluginId !in activePluginIds) continue
            for (section in shelf.sections) {
                val key = "${shelf.pluginId}:${section.id}"
                if (key in homePrefs.hiddenSections) continue
                val vodItems = section.items.filter { it.type != "live" }
                if (vodItems.isEmpty()) continue
                raw += HomeShelfRow(
                    key = key,
                    pluginId = shelf.pluginId,
                    pluginName = shelf.pluginName,
                    section = section,
                    items = vodItems,
                )
            }
        }
        if (homePrefs.catalogOrder.isEmpty()) {
            raw
        } else {
            val rank = homePrefs.catalogOrder.withIndex().associate { it.value to it.index }
            raw.sortedBy { rank[it.key] ?: Int.MAX_VALUE }
        }
    }

    val defaultHero = remember(orderedRows, continueWatching, homePrefs.showContinueWatching) {
        if (homePrefs.showContinueWatching) {
            continueWatching.firstOrNull()?.let { cw ->
                FocusedHero(
                    pluginId = cw.progress.media.pluginId,
                    nativeId = cw.progress.media.nativeId,
                    title = cw.title.ifBlank { cw.progress.title ?: "" },
                    subtitle = if (cw.progress.episode > 0) "S%02d · E%02d".format(cw.progress.season, cw.progress.episode) else "",
                    backdrop = cw.backdrop ?: cw.poster,
                )
            }
        } else {
            null
        } ?: orderedRows.firstOrNull()?.let { row ->
            val item = row.items.first()
            FocusedHero(
                pluginId = row.pluginId,
                nativeId = item.nativeId,
                title = item.title,
                subtitle = listOfNotNull(row.pluginName, item.year?.toString()).joinToString(" · "),
                backdrop = item.poster,
                rating = item.rating,
            )
        }
    }

    var focusedHero by remember { mutableStateOf<FocusedHero?>(null) }
    val hero = focusedHero ?: defaultHero
    val showHero = homePrefs.heroBanner != "off"

    Box(modifier = Modifier.fillMaxSize()) {
        TvImmersiveBackdrop(
            imageUrl = if (showHero) hero?.backdrop else null,
            vividHero = showHero && homePrefs.heroBanner == "full",
        )

        if (vodPlugins.isEmpty()) {
            Column(
                modifier = Modifier.align(Alignment.Center).padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = VesselI18n.tr("home.no_plugins"),
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                )
                TvPrimaryButton(
                    label = VesselI18n.tr("tv.qr_lan_setup"),
                    modifier = Modifier.focusRequester(firstFocusRequester),
                    onClick = onOpenOnboarding,
                )
            }
            return
        }

        // Single scrollable LazyColumn so the full-bleed cinematic Hero Banner scrolls smoothly away as you browse down!
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .tvLazyFocusPassThrough(),
            contentPadding = PaddingValues(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            item(key = "tv-home-hero") {
                if (showHero) {
                    val heroHeight = if (homePrefs.heroBanner == "compact") 200.dp else 355.dp
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(heroHeight)
                            .padding(horizontal = 28.dp, vertical = 18.dp),
                    ) {
                        if (hero != null) {
                            Column(
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .fillMaxWidth(0.62f),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    if (hero.subtitle.isNotBlank()) {
                                        Surface(
                                            color = Color.White.copy(alpha = 0.14f),
                                            shape = RoundedCornerShape(999.dp),
                                        ) {
                                            Text(
                                                text = hero.subtitle,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = Color.White,
                                                maxLines = 1,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                            )
                                        }
                                    }
                                    hero.rating?.takeIf { it > 0f }?.let { r ->
                                        Surface(
                                            color = Color.Black.copy(alpha = 0.55f),
                                            shape = RoundedCornerShape(999.dp),
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                                            ) {
                                                Icon(Icons.Default.Star, contentDescription = null, tint = Color(0xFFFACC15), modifier = Modifier.size(13.dp))
                                                Text(String.format("%.1f", r), fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White)
                                            }
                                        }
                                    }
                                }
                                Text(
                                    text = hero.title,
                                    fontSize = if (homePrefs.heroBanner == "compact") 26.sp else 34.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.padding(top = 4.dp),
                                ) {
                                    TvPrimaryButton(
                                        label = VesselI18n.tr("home.watch_now"),
                                        icon = Icons.Default.PlayArrow,
                                        modifier = Modifier.focusRequester(firstFocusRequester),
                                        onClick = { onOpenDetails(hero.pluginId, hero.nativeId) },
                                    )
                                    TvSecondaryButton(
                                        label = VesselI18n.tr("home.edit_feeds"),
                                        icon = Icons.Default.Tune,
                                        onClick = { showEditHomeModal = true },
                                    )
                                    TvSecondaryButton(
                                        label = VesselI18n.tr("common.refresh"),
                                        icon = Icons.Default.Refresh,
                                        onClick = {
                                            scope.launch {
                                                if (activePluginIds.isNotEmpty()) {
                                                    repo.loadHomeFeedsProgressive(activePluginIds, forceRefresh = true)
                                                }
                                            }
                                        },
                                    )
                                }
                            }
                        } else {
                            val shelfErrors = shelves.filter { !it.error.isNullOrBlank() }
                            Column(
                                modifier = Modifier.align(Alignment.BottomStart),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    if (loading) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(18.dp),
                                            strokeWidth = 2.dp,
                                            color = palette.accent,
                                        )
                                    }
                                    Text(
                                        text = if (loading) {
                                            VesselI18n.tr("common.loading")
                                        } else {
                                            VesselI18n.tr("home.empty_title")
                                        },
                                        fontSize = 18.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White,
                                    )
                                }
                                if (!loading && shelfErrors.isNotEmpty()) {
                                    Text(
                                        text = shelfErrors.take(2).joinToString(" · ") { "${it.pluginName}: ${it.error}" },
                                        fontSize = 11.sp,
                                        color = Color(0xFFFCA5A5),
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    TvPrimaryButton(
                                        label = VesselI18n.tr("common.refresh"),
                                        icon = Icons.Default.Refresh,
                                        modifier = Modifier.focusRequester(firstFocusRequester),
                                        onClick = {
                                            scope.launch {
                                                if (activePluginIds.isNotEmpty()) {
                                                    repo.loadHomeFeedsProgressive(activePluginIds, forceRefresh = true)
                                                }
                                            }
                                        },
                                    )
                                    TvSecondaryButton(
                                        label = VesselI18n.tr("home.edit_feeds"),
                                        icon = Icons.Default.Tune,
                                        onClick = { showEditHomeModal = true },
                                    )
                                }
                            }
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 28.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = VesselI18n.tr("nav.home"),
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TvSecondaryButton(
                                label = VesselI18n.tr("home.edit_feeds"),
                                icon = Icons.Default.Tune,
                                modifier = Modifier.focusRequester(firstFocusRequester),
                                onClick = { showEditHomeModal = true },
                            )
                            TvSecondaryButton(
                                label = VesselI18n.tr("common.refresh"),
                                icon = Icons.Default.Refresh,
                                onClick = {
                                    scope.launch {
                                        if (activePluginIds.isNotEmpty()) {
                                            repo.loadHomeFeedsProgressive(activePluginIds, forceRefresh = true)
                                        }
                                    }
                                },
                            )
                        }
                    }
                }
            }
                if (homePrefs.showContinueWatching && continueWatching.isNotEmpty()) {
                    item(key = "tv-cw") {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = VesselI18n.tr("home.continue_watching"),
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 26.dp),
                            )
                            LazyRow(
                                modifier = Modifier.tvLazyFocusPassThrough(),
                                contentPadding = PaddingValues(horizontal = 26.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                items(
                                    continueWatching.take(homePrefs.continueWatchingLimit.coerceIn(4, 30)),
                                    key = { "cw:${it.progress.media.pluginId}:${it.progress.media.nativeId}" },
                                ) { cw: ContinueWatchingEntry ->
                                    val epText = if (cw.progress.episode > 0) "S%02d · E%02d".format(cw.progress.season, cw.progress.episode) else ""
                                    val frac = if (cw.progress.durationMs > 0L) {
                                        (cw.progress.positionMs.toFloat() / cw.progress.durationMs.toFloat()).coerceIn(0.02f, 1f)
                                    } else null
                                    TvMediaCard(
                                        title = cw.title.ifBlank { cw.progress.title ?: "" },
                                        posterUrl = cw.backdrop ?: cw.poster,
                                        subtitle = epText,
                                        progressFraction = frac,
                                        cardPrefs = cardPrefs,
                                        width = 190.dp,
                                        aspectRatio = 16f / 9f,
                                        onFocused = {
                                            focusedHero = FocusedHero(
                                                pluginId = cw.progress.media.pluginId,
                                                nativeId = cw.progress.media.nativeId,
                                                title = cw.title.ifBlank { cw.progress.title ?: "" },
                                                subtitle = epText,
                                                backdrop = cw.backdrop ?: cw.poster,
                                            )
                                        },
                                        onClick = { onOpenDetails(cw.progress.media.pluginId, cw.progress.media.nativeId) },
                                    )
                                }
                            }
                        }
                    }
                }

                items(orderedRows, key = { "tv-shelf:${it.key}" }) { row ->
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        val shelfHeading = if (row.section.title.contains(row.pluginName, ignoreCase = true)) {
                            row.section.title
                        } else {
                            "${row.section.title} · ${row.pluginName}"
                        }
                        Text(
                            text = shelfHeading,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 26.dp),
                        )
                        LazyRow(
                            modifier = Modifier.tvLazyFocusPassThrough(),
                            contentPadding = PaddingValues(horizontal = 26.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            items(row.items, key = { "${row.pluginId}:${it.nativeId}" }) { item: MediaSummary ->
                                val sub = buildList {
                                    if (cardPrefs.showYear && item.year != null) add(item.year.toString())
                                    if (cardPrefs.showContentType) {
                                        add(
                                            when {
                                                item.isAnime -> "Anime"
                                                item.type == "movie" -> VesselI18n.tr("common.movie")
                                                else -> VesselI18n.tr("common.series")
                                            },
                                        )
                                    }
                                }.joinToString(" · ").ifBlank { null }
                                TvMediaCard(
                                    title = item.title,
                                    posterUrl = item.poster,
                                    subtitle = sub,
                                    rating = item.rating,
                                    badge = if (cardPrefs.showPluginBadge) row.pluginName else null,
                                    cardPrefs = cardPrefs,
                                    onFocused = {
                                        focusedHero = FocusedHero(
                                            pluginId = row.pluginId,
                                            nativeId = item.nativeId,
                                            title = item.title,
                                            subtitle = listOfNotNull(row.pluginName, item.year?.toString()).joinToString(" · "),
                                            backdrop = item.poster,
                                            rating = item.rating,
                                        )
                                    },
                                    onClick = { onOpenDetails(row.pluginId, item.nativeId) },
                                )
                            }
                        }
                    }
            }
        }
    }

    // Home Feed & Shelf Manager Modal (D-Pad focus trapped!)
    if (showEditHomeModal) {
        TvHomeFeedManagerDialog(
            repo = repo,
            vodPlugins = vodPlugins.map { it.manifest.id to it.manifest.name },
            allRows = shelves.flatMap { s ->
                s.sections.filter { sec -> sec.items.any { it.type != "live" } }
                    .map { sec -> "${s.pluginId}:${sec.id}" to "${sec.title} · ${s.pluginName}" }
            },
            onDismiss = { showEditHomeModal = false },
        )
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun TvHomeFeedManagerDialog(
    repo: VesselRepository,
    vodPlugins: List<Pair<String, String>>,
    allRows: List<Pair<String, String>>,
    onDismiss: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val prefs by repo.uiPreferences.collectAsState()
    val home = prefs.home
    val firstFocus = remember { FocusRequester() }
    var tab by remember { mutableStateOf("plugins") } // plugins | shelves | options

    LaunchedEffect(Unit) {
        delay(60)
        runCatching { firstFocus.requestFocus() }
    }

    TvModalDialog(onDismissRequest = onDismiss, maxWidth = 620.dp) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = VesselI18n.tr("home.edit_feeds"),
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White,
            )
            TvSecondaryButton(
                label = VesselI18n.tr("common.close"),
                icon = Icons.Default.Close,
                onClick = onDismiss,
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TvFilterChip(
                label = VesselI18n.tr("nav.extensions"),
                selected = tab == "plugins",
                modifier = Modifier.focusRequester(firstFocus),
                onClick = { tab = "plugins" },
            )
            TvFilterChip(
                label = VesselI18n.tr("home.shelves"),
                selected = tab == "shelves",
                onClick = { tab = "shelves" },
            )
            TvFilterChip(
                label = VesselI18n.tr("common.options"),
                selected = tab == "options",
                onClick = { tab = "options" },
            )
        }

        when (tab) {
            "plugins" -> {
                val activeSet = home.selectedPlugins?.toSet() ?: vodPlugins.map { it.first }.toSet()
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 280.dp).tvLazyFocusPassThrough(),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    items(vodPlugins, key = { it.first }) { (pid, name) ->
                        val enabled = pid in activeSet
                        TvModalToggleRow(
                            title = name,
                            subtitle = pid,
                            checked = enabled,
                            onClick = {
                                val next = if (enabled) (activeSet - pid).toList() else (activeSet + pid).toList()
                                scope.launch {
                                    repo.updateUiPreferences { it.copy(home = it.home.copy(selectedPlugins = next)) }
                                    if (next.isNotEmpty()) repo.loadHomeFeedsProgressive(next, forceRefresh = false)
                                }
                            },
                        )
                    }
                }
            }

            "shelves" -> {
                val ordered = remember(allRows, home.catalogOrder) {
                    if (home.catalogOrder.isEmpty()) allRows
                    else {
                        val rank = home.catalogOrder.withIndex().associate { it.value to it.index }
                        allRows.sortedBy { rank[it.first] ?: Int.MAX_VALUE }
                    }
                }
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 280.dp).tvLazyFocusPassThrough(),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    itemsIndexed(ordered, key = { _, p -> p.first }) { idx, (key, title) ->
                        val hidden = key in home.hiddenSections
                        Surface(
                            color = Color.White.copy(alpha = 0.06f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = title,
                                    fontSize = 12.sp,
                                    color = if (hidden) Color.White.copy(alpha = 0.4f) else Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                TvFilterChip(
                                    label = if (hidden) VesselI18n.tr("common.hidden") else VesselI18n.tr("common.visible"),
                                    selected = !hidden,
                                    onClick = {
                                        val nextHidden = if (hidden) home.hiddenSections - key else home.hiddenSections + key
                                        scope.launch {
                                            repo.updateUiPreferences { it.copy(home = it.home.copy(hiddenSections = nextHidden)) }
                                        }
                                    },
                                )
                                if (idx > 0) {
                                    TvFilterChip(
                                        label = "",
                                        icon = Icons.Default.ArrowUpward,
                                        selected = false,
                                        onClick = {
                                            val keys = ordered.map { it.first }.toMutableList()
                                            val cur = keys.removeAt(idx)
                                            keys.add(idx - 1, cur)
                                            scope.launch {
                                                repo.updateUiPreferences { it.copy(home = it.home.copy(catalogOrder = keys)) }
                                            }
                                        },
                                    )
                                }
                                if (idx < ordered.lastIndex) {
                                    TvFilterChip(
                                        label = "",
                                        icon = Icons.Default.ArrowDownward,
                                        selected = false,
                                        onClick = {
                                            val keys = ordered.map { it.first }.toMutableList()
                                            val cur = keys.removeAt(idx)
                                            keys.add(idx + 1, cur)
                                            scope.launch {
                                                repo.updateUiPreferences { it.copy(home = it.home.copy(catalogOrder = keys)) }
                                            }
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }

            "options" -> {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    TvModalToggleRow(
                        title = VesselI18n.tr("home.continue_watching"),
                        subtitle = VesselI18n.tr("home.continue_watching_desc"),
                        checked = home.showContinueWatching,
                        onClick = {
                            scope.launch {
                                repo.updateUiPreferences { it.copy(home = it.home.copy(showContinueWatching = !home.showContinueWatching)) }
                            }
                        },
                    )
                    Text(
                        text = VesselI18n.tr("settings.hero_banner"),
                        fontSize = 12.sp,
                        color = Color.White.copy(alpha = 0.7f),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            "full" to VesselI18n.tr("tv.banner_full"),
                            "compact" to VesselI18n.tr("tv.banner_compact"),
                            "off" to VesselI18n.tr("tv.banner_off"),
                        ).forEach { (k, lbl) ->
                            TvFilterChip(
                                label = lbl,
                                selected = home.heroBanner == k,
                                onClick = {
                                    scope.launch {
                                        repo.updateUiPreferences { it.copy(home = it.home.copy(heroBanner = k)) }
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

@Composable
fun TvModalToggleRow(
    title: String,
    subtitle: String = "",
    checked: Boolean,
    onClick: () -> Unit,
) {
    val palette = LocalVesselPalette.current
    TvFocusableSurface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        containerColor = if (checked) palette.accent.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.06f),
        focusedContainerColor = Color.White.copy(alpha = 0.18f),
        contentColor = Color.White,
        focusedContentColor = Color.White,
        borderColor = if (checked) palette.accent.copy(alpha = 0.6f) else Color.Transparent,
        focusedBorderColor = Color.White,
        focusedScale = 1.015f,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (subtitle.isNotBlank()) {
                    Text(
                        text = subtitle,
                        fontSize = 11.sp,
                        color = Color.White.copy(alpha = 0.68f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (checked) {
                Icon(Icons.Default.Check, contentDescription = null, tint = palette.accent, modifier = Modifier.size(18.dp))
            }
        }
    }
}
