package dev.falsis.vessel.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DragIndicator
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import dev.falsis.vessel.data.ContinueWatchingEntry
import dev.falsis.vessel.data.Episode
import dev.falsis.vessel.data.HomeShelfResult
import dev.falsis.vessel.data.PlaybackProgress
import dev.falsis.vessel.data.PluginListEntry
import dev.falsis.vessel.data.UiPreferences
import dev.falsis.vessel.data.VesselRepository
import dev.falsis.vessel.ui.components.VesselButton
import dev.falsis.vessel.ui.components.VesselCompactIconButton
import dev.falsis.vessel.ui.components.VesselFilterChip
import dev.falsis.vessel.ui.components.VesselOutlinedButton
import dev.falsis.vessel.ui.components.VesselOutlinedTextField
import dev.falsis.vessel.ui.components.VesselTextButton
import dev.falsis.vessel.ui.components.vesselDpadInputEscape
import dev.falsis.vessel.ui.components.vesselFocusBorder
import dev.falsis.vessel.ui.i18n.VesselI18n
import dev.falsis.vessel.ui.resolveLiveGroupName
import dev.falsis.vessel.ui.theme.LocalIsTvLayout
import dev.falsis.vessel.ui.theme.LocalVesselPalette
import dev.falsis.vessel.ui.theme.LocalVesselUiTokens
import java.util.Locale
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun HomeFeedsModal(
    repo: VesselRepository,
    prefs: UiPreferences,
    homeEligiblePlugins: List<PluginListEntry>,
    effectiveHomeIds: List<String>,
    effectiveHeroIds: List<String>,
    shelves: List<HomeShelfResult>,
    livePluginIds: Set<String>,
    onDismiss: () -> Unit,
    onReloadHome: suspend () -> Unit,
) {
    val palette = LocalVesselPalette.current
    val scope = rememberCoroutineScope()
    val grouped = remember(homeEligiblePlugins) {
        homeEligiblePlugins.groupBy(::resolveLiveGroupName).toList()
    }
    var draftSelection by remember { mutableStateOf(effectiveHomeIds) }
    var draftHeroPlugins by remember { mutableStateOf(effectiveHeroIds) }
    var draftHeroBanner by remember { mutableStateOf(prefs.home.heroBanner) }
    var draftCatalogOrder by remember { mutableStateOf(prefs.home.catalogOrder) }
    var draftHiddenSections by remember { mutableStateOf(prefs.home.hiddenSections) }
    var modalShelves by remember { mutableStateOf(shelves) }
    var draggingIndex by remember { mutableIntStateOf(-1) }
    var dragAccumY by remember { mutableFloatStateOf(0f) }
    var rowHeightPx by remember { mutableIntStateOf(120) }
    val catalogFocusRequesters = remember { mutableMapOf<String, Pair<FocusRequester, FocusRequester>>() }
    var pendingCatalogFocus by remember { mutableStateOf<Pair<String, Boolean>?>(null) }

    LaunchedEffect(draftSelection) {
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

    fun toggleGroup(items: List<PluginListEntry>, enable: Boolean) {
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
        onDismissRequest = onDismiss,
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
                            .clickable(onClick = onDismiss),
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
                            onClick = onDismiss,
                        ) {
                            Text(VesselI18n.tr("common.cancel"))
                        }
                        VesselButton(
                            height = if (isTvModal) 30.dp else 34.dp,
                            onClick = {
                                onDismiss()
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
                                    onReloadHome()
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

@Composable
internal fun HomeHeroSourceDialog(
    modal: HeroSourcePromptState,
    onDismiss: () -> Unit,
    onSelectStream: (streamIndex: Int) -> Unit,
) {
    val palette = LocalVesselPalette.current
    AlertDialog(
        onDismissRequest = onDismiss,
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
                            .clickable { onSelectStream(idx) },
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
            VesselTextButton(onClick = onDismiss) {
                Text(VesselI18n.tr("common.close"))
            }
        },
    )
}

@Composable
internal fun HomeEditContinueWatchingDialog(
    repo: VesselRepository,
    entry: ContinueWatchingEntry,
    onDismiss: () -> Unit,
    onReloadHome: suspend () -> Unit,
) {
    val palette = LocalVesselPalette.current
    val scope = rememberCoroutineScope()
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
        onDismissRequest = { if (!savingEdit) onDismiss() },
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
                                onDismiss()
                                onReloadHome()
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
                                    onReloadHome()
                                    onDismiss()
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
                            onReloadHome()
                            onDismiss()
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
            VesselTextButton(enabled = !savingEdit, onClick = onDismiss) {
                Text(VesselI18n.tr("common.cancel"))
            }
        },
    )
}
