package dev.falsis.vessel.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import dev.falsis.vessel.ui.components.rememberSafeCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import dev.falsis.vessel.data.LibraryItem
import dev.falsis.vessel.data.MediaSummary
import dev.falsis.vessel.data.UiDslDocument
import dev.falsis.vessel.data.VesselRepository
import dev.falsis.vessel.ui.components.MediaPosterCard
import dev.falsis.vessel.ui.components.VesselPullToRefreshBox
import dev.falsis.vessel.ui.components.PluginDslComposeRenderer
import dev.falsis.vessel.ui.components.VesselFilterChip
import dev.falsis.vessel.ui.components.VesselSearchField
import dev.falsis.vessel.ui.components.scaledAdaptiveCardMinSize
import dev.falsis.vessel.ui.components.vesselFocusBorder
import dev.falsis.vessel.ui.components.vesselTopSafeInset
import dev.falsis.vessel.ui.i18n.VesselI18n
import dev.falsis.vessel.ui.theme.LocalIsTvDevice
import dev.falsis.vessel.ui.theme.LocalVesselFloatingNavInset
import dev.falsis.vessel.ui.theme.LocalVesselNestedScroll
import dev.falsis.vessel.ui.theme.LocalVesselPalette
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonPrimitive

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun LibraryScreen(
    repo: VesselRepository,
    onOpenDetails: (pluginId: String, nativeId: String) -> Unit,
) {
    val palette = LocalVesselPalette.current
    val isTv = LocalIsTvDevice.current
    val nestedScrollConn = LocalVesselNestedScroll.current
    val scope = rememberSafeCoroutineScope(repo)
    val prefs by repo.uiPreferences.collectAsState()
    val libraryStats by repo.libraryStats.collectAsState()
    val studioState by repo.studioState.collectAsState()
    var selectedFilter by remember { mutableStateOf<String?>(null) }
    var searchText by remember { mutableStateOf("") }
    var itemsList by remember { mutableStateOf<List<LibraryItem>>(emptyList()) }
    var newEpisodeKeys by remember { mutableStateOf<Set<String>>(emptySet()) }
    var refreshing by remember { mutableStateOf(false) }

    val customLibraryWidgets = remember(studioState, isTv) {
        val prof = studioState.profiles.firstOrNull { it.id == studioState.activeProfileId }
        val bp = if (isTv) prof?.tvBlueprint else prof?.mobileBlueprint
        bp?.widgets?.filter { it.screen == "library" && it.visible && it.widgetId.startsWith("plugin:") }
            ?.sortedBy { it.order } ?: emptyList()
    }
    val dslDocs = remember { mutableStateMapOf<String, UiDslDocument>() }
    LaunchedEffect(customLibraryWidgets) {
        customLibraryWidgets.forEach { w ->
            val parts = w.widgetId.split(":")
            if (parts.size >= 3 && !dslDocs.containsKey(w.instanceId)) {
                runCatching { repo.renderPluginUiModule(parts[1], parts.drop(2).joinToString(":")) }
                    .getOrNull()?.let { dslDocs[w.instanceId] = it }
            }
        }
    }

    suspend fun reload() {
        runCatching {
            itemsList = repo.listLibrary(selectedFilter)
            repo.refreshLibraryStats()
        }
    }

    LaunchedEffect(selectedFilter) { reload() }

    LaunchedEffect(itemsList) {
        val watchingSeries = itemsList.filter { it.status == "watching" && it.mediaType != "movie" }.take(8)
        if (watchingSeries.isEmpty()) return@LaunchedEffect
        val nowMs = System.currentTimeMillis()
        val fourteenDaysMs = 14L * 24L * 60L * 60L * 1000L
        val found = newEpisodeKeys.toMutableSet()
        watchingSeries.forEach { it ->
            val key = "${it.media.pluginId}:${it.media.nativeId}"
            if (key in found) return@forEach
            runCatching {
                val detail = repo.getDetails(it.media.pluginId, it.media.nativeId)
                val hasNew = detail.episodes.any { ep ->
                    val raw = ep.airDate?.trim()?.take(10) ?: return@any false
                    runCatching {
                        val ms = java.time.LocalDate.parse(raw)
                            .atStartOfDay(java.time.ZoneOffset.UTC)
                            .toInstant()
                            .toEpochMilli()
                        ms <= nowMs && (nowMs - ms) <= fourteenDaysMs
                    }.getOrDefault(false)
                }
                if (hasNew) found.add(key)
            }
        }
        if (found.size != newEpisodeKeys.size) {
            newEpisodeKeys = found
        }
    }

    val filteredItems = remember(itemsList, searchText) {
        val q = searchText.trim().lowercase()
        if (q.isEmpty()) itemsList else itemsList.filter { it.title.lowercase().contains(q) }
    }

    val watchMins = (libraryStats.totalWatchTimeMs / 60_000L).coerceAtLeast(0L)
    val watchHours = watchMins / 60L
    val watchRemMins = watchMins % 60L
    val minShort = VesselI18n.tr("common.minutes_short", "m")
    val watchDurationText = if (watchHours > 0L) "${watchHours}h ${watchRemMins}$minShort" else "${watchRemMins}$minShort"

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.bgBase)
            .vesselTopSafeInset()
            .padding(start = 16.dp, top = 14.dp, end = 16.dp, bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(VesselI18n.tr("library.title"), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Surface(color = palette.bgSurface, shape = RoundedCornerShape(999.dp)) {
                Text(
                    text = "${filteredItems.size}",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textMuted,
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                )
            }
        }

        ElevatedCard(
            colors = CardDefaults.elevatedCardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            ),
            modifier = Modifier.fillMaxWidth(),
        ) {
            FlowRow(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = "${VesselI18n.tr("library.all")}: ${libraryStats.totalItems}",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = "${VesselI18n.tr("library.watching")}: ${libraryStats.watching}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = "${VesselI18n.tr("library.completed")}: ${libraryStats.completed}",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.success,
                )
                Text(
                    text = "${VesselI18n.tr("library.watched_episodes")}: ${libraryStats.watchedEpisodes}",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.secondary,
                )
                Text(
                    text = "${VesselI18n.tr("library.watch_time")}: $watchDurationText",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            listOf(
                null to VesselI18n.tr("library.all"),
                "watching" to VesselI18n.tr("library.watching"),
                "plan_to_watch" to VesselI18n.tr("library.plan_to_watch"),
                "completed" to VesselI18n.tr("library.completed"),
                "on_hold" to VesselI18n.tr("library.on_hold"),
                "dropped" to VesselI18n.tr("library.dropped"),
            ).forEach { (status, label) ->
                VesselFilterChip(
                    selected = selectedFilter == status,
                    onClick = { selectedFilter = status },
                    label = label,
                )
            }
        }

        if (itemsList.isNotEmpty()) {
            VesselSearchField(
                value = searchText,
                onValueChange = { searchText = it },
                placeholder = VesselI18n.tr("common.search"),
                imeAction = ImeAction.Done,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        VesselPullToRefreshBox(
            enabled = !isTv,
            isRefreshing = refreshing,
            onRefresh = {
                scope.launch {
                    refreshing = true
                    reload()
                    refreshing = false
                }
            },
            modifier = Modifier.fillMaxSize(),
        ) {
            AnimatedContent(
                targetState = filteredItems.isEmpty() && dslDocs.isEmpty(),
                transitionSpec = { fadeIn(tween(200)).togetherWith(fadeOut(tween(150))) },
                label = "library_grid_transition",
                modifier = Modifier.fillMaxSize(),
            ) { isEmpty ->
                if (isEmpty) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(VesselI18n.tr("common.empty"), color = palette.textMuted)
                    }
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = scaledAdaptiveCardMinSize(prefs.cards)),
                        contentPadding = PaddingValues(top = 2.dp, bottom = 24.dp + LocalVesselFloatingNavInset.current),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                        modifier = Modifier
                            .fillMaxSize()
                            .then(nestedScrollConn?.let { Modifier.nestedScroll(it) } ?: Modifier),
                    ) {
                        itemsIndexed(filteredItems, key = { idx, it -> "${it.media.pluginId}:${it.media.nativeId}:$idx" }) { _, item ->
                            Box(modifier = Modifier.fillMaxWidth()) {
                                MediaPosterCard(
                                    item = MediaSummary(
                                        nativeId = item.media.nativeId,
                                        pluginId = item.media.pluginId,
                                        type = item.mediaType,
                                        isAnime = item.isAnime,
                                        title = item.title,
                                        poster = item.posterUrl,
                                        year = item.year,
                                    ),
                                    cards = prefs.cards,
                                    currentStatus = item.status,
                                    fillGridWidth = true,
                                    onClick = { onOpenDetails(item.media.pluginId, item.media.nativeId) },
                                    onQuickStatus = { newStatus ->
                                        scope.launch {
                                            repo.upsertLibrary(item.copy(status = newStatus))
                                            reload()
                                        }
                                    },
                                )
                                // D-Pad accessible remove icon at top-left
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .align(Alignment.TopStart)
                                        .padding(4.dp)
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .background(Color.Black.copy(alpha = 0.45f))
                                        .vesselFocusBorder(CircleShape)
                                        .clickable {
                                            scope.launch {
                                                repo.deleteLibraryItem(item.media.pluginId, item.media.nativeId)
                                                reload()
                                            }
                                        },
                                ) {
                                    Icon(
                                        Icons.Default.Close,
                                        contentDescription = VesselI18n.tr("library.remove_item"),
                                        tint = Color.White.copy(alpha = 0.88f),
                                        modifier = Modifier.size(14.dp),
                                    )
                                }
                                if ("${item.media.pluginId}:${item.media.nativeId}" in newEpisodeKeys) {
                                    Surface(
                                        color = palette.accent,
                                        shape = RoundedCornerShape(999.dp),
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(6.dp),
                                    ) {
                                        Text(
                                            text = VesselI18n.tr("library.new_episode", "New Episode"),
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.Black,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                        )
                                    }
                                }
                            }
                        }

                        customLibraryWidgets.forEach { w ->
                            val doc = dslDocs[w.instanceId]
                            val parts = w.widgetId.split(":")
                            if (doc != null && parts.size >= 3) {
                                val pid = parts[1]
                                val mid = parts.drop(2).joinToString(":")
                                item(key = "lib-dsl-${w.instanceId}", span = { GridItemSpan(maxLineSpan) }) {
                                    PluginDslComposeRenderer(
                                        node = doc.root,
                                        onAction = { act ->
                                            val kind = (act["kind"] as? JsonPrimitive)?.content
                                            when (kind) {
                                                "open_details" -> (act["nativeId"] as? JsonPrimitive)?.content?.let { nid ->
                                                    onOpenDetails(pid, nid)
                                                }
                                                "refresh_module" -> scope.launch {
                                                    runCatching { repo.renderPluginUiModule(pid, mid) }
                                                        .getOrNull()?.let { dslDocs[w.instanceId] = it }
                                                }
                                                "show_toast" -> (act["message"] as? JsonPrimitive)?.content?.let { repo.notify(it) }
                                            }
                                        },
                                        onInteract = { actionId, payload ->
                                            scope.launch {
                                                repo.dispatchPluginUiAction(pid, mid, actionId, payload.toString())
                                                    ?.let { dslDocs[w.instanceId] = it }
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
