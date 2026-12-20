package dev.falsis.vessel.tv.ui

import android.util.Log
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.compose.material3.Text
import coil3.compose.AsyncImage
import dev.falsis.vessel.data.PluginListEntry
import dev.falsis.vessel.data.PluginSettingField
import dev.falsis.vessel.data.ResolvedSource
import dev.falsis.vessel.data.ShortcodeStoreEntry
import dev.falsis.vessel.data.VesselRepository
import dev.falsis.vessel.tv.lan.TvLanSetupServer
import dev.falsis.vessel.ui.i18n.VesselI18n
import dev.falsis.vessel.ui.theme.LocalVesselPalette
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive

private data class TvPluginGroupUi(
    val name: String,
    val items: List<PluginListEntry>,
    val enabledCount: Int,
    val iconUrl: String?,
)

private fun tvResolveGroupName(entry: PluginListEntry, storeNameById: Map<String, String>): String {
    if (entry.sourceType == "builtin") return VesselI18n.tr("tv.ext_builtin")
    val rid = entry.repoId?.trim()
    if (!rid.isNullOrEmpty() && rid != "Stremio & External") {
        return storeNameById[rid.lowercase()] ?: rid
    }
    val domains = entry.allowedDomains
    if (
        "raw.githubusercontent.com" in domains &&
        (entry.manifest.author == "falsisdev" ||
            entry.manifest.author == "metemel" ||
            entry.manifest.id.startsWith("anthology") ||
            entry.manifest.id == "m3u.anthology.addon")
    ) {
        return "Anthology"
    }
    if (entry.manifest.id.startsWith("community.anthology")) {
        return "Anthology"
    }
    if (entry.sourceType == "dev_dir") {
        return VesselI18n.tr("tv.ext_local_dev")
    }
    return VesselI18n.tr("tv.ext_standalone")
}

private fun tvResolveStoreEntryIcon(entry: ShortcodeStoreEntry): String? {
    entry.iconUrl?.trim()?.takeIf { it.isNotEmpty() }?.let { return it }
    return entry.pluginsPreview.firstNotNullOfOrNull { it.iconUrl?.trim()?.takeIf { url -> url.isNotEmpty() } }
}

private fun tvResolveGroupIcon(
    groupName: String,
    items: List<PluginListEntry>,
    storeEntries: List<ShortcodeStoreEntry>,
): String? {
    if (groupName == VesselI18n.tr("tv.ext_standalone") || groupName == VesselI18n.tr("tv.ext_builtin")) return null
    items.firstNotNullOfOrNull { it.repoIconUrl?.trim()?.takeIf { u -> u.isNotEmpty() } }?.let { return it }
    val normalized = groupName.trim().lowercase()
    val repoIds = items.mapNotNull { it.repoId?.trim()?.lowercase() }.toSet()
    val matchedStore = storeEntries.firstOrNull { entry ->
        entry.name.trim().lowercase() == normalized ||
            entry.primaryShortcode.trim().lowercase() == normalized ||
            entry.primaryShortcode.trim().lowercase() in repoIds ||
            entry.shortcodes.any { sc -> sc.trim().lowercase() == normalized || sc.trim().lowercase() in repoIds }
    }
    if (matchedStore != null) {
        tvResolveStoreEntryIcon(matchedStore)?.let { return it }
    }
    return items.firstNotNullOfOrNull { it.manifest.icon?.trim()?.takeIf { u -> u.isNotEmpty() } }
}

private fun capabilityLabelTr(cap: String): String = when (cap.lowercase()) {
    "home_feed" -> "Ana Sayfa"
    "search" -> "Arama"
    "catalog" -> "Katalog"
    "vod" -> "Film/Dizi"
    "stream" -> VesselI18n.tr("tv.ext_cap_stream")
    "live" -> VesselI18n.tr("nav.live_tv")
    "subtitle", "subtitles" -> VesselI18n.tr("tv.ext_cap_subtitle")
    "details" -> "Detay"
    else -> cap
}

@Composable
private fun TvExtensionLogoBox(
    iconUrl: String?,
    contentDescription: String?,
    fallbackIcon: ImageVector = Icons.Default.Extension,
    size: Dp = 40.dp,
    cornerRadius: Dp = 10.dp,
    statusColor: Color? = null,
) {
    val palette = LocalVesselPalette.current
    var imageFailed by remember(iconUrl) { mutableStateOf(false) }
    var imageLoaded by remember(iconUrl) { mutableStateOf(false) }
    Box(modifier = Modifier.size(size)) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(cornerRadius))
                .background(Color(0xFF1D2336)),
            contentAlignment = Alignment.Center,
        ) {
            if (iconUrl.isNullOrBlank() || imageFailed || !imageLoaded) {
                Icon(
                    imageVector = fallbackIcon,
                    contentDescription = null,
                    tint = palette.accent.copy(alpha = if (iconUrl.isNullOrBlank() || imageFailed) 1f else 0.45f),
                    modifier = Modifier.size(size * 0.50f),
                )
            }
            if (!iconUrl.isNullOrBlank() && !imageFailed) {
                AsyncImage(
                    model = iconUrl,
                    contentDescription = contentDescription,
                    contentScale = ContentScale.Fit,
                    onSuccess = { imageLoaded = true },
                    onError = { err ->
                        imageFailed = true
                        Log.w("TvLogo", "Logo failed ($iconUrl): ${err.result.throwable}")
                    },
                    modifier = Modifier.fillMaxSize().padding(3.dp),
                )
            }
        }
        if (statusColor != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(11.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF0A0C12))
                    .padding(1.5.dp)
                    .clip(CircleShape)
                    .background(statusColor),
            )
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun TvExtensionsScreen(
    repo: VesselRepository,
    firstFocusRequester: FocusRequester = remember { FocusRequester() },
) {
    val scope = rememberCoroutineScope()
    val palette = LocalVesselPalette.current
    val plugins by repo.plugins.collectAsState()

    var activeTab by remember { mutableStateOf("installed") } // installed | store
    var activeGroupName by remember { mutableStateOf<String?>(null) }
    var activePluginId by remember { mutableStateOf<String?>(null) }
    var activeStoreResolved by remember { mutableStateOf<ResolvedSource?>(null) }
    var activeStoreTitle by remember { mutableStateOf("") }
    var activeStoreIcon by remember { mutableStateOf<String?>(null) }

    var updatingAll by remember { mutableStateOf(false) }
    var showLanSetup by remember { mutableStateOf(false) }
    var showAddSourceDialog by remember { mutableStateOf(false) }
    var lanUrl by remember { mutableStateOf<String?>(null) }
    var lanLogs by remember { mutableStateOf<List<String>>(emptyList()) }

    var storeEntries by remember { mutableStateOf<List<ShortcodeStoreEntry>>(emptyList()) }
    var storeLoading by remember { mutableStateOf(false) }
    var resolvingStoreKey by remember { mutableStateOf<String?>(null) }

    val lanServer = remember { TvLanSetupServer(repo = repo) }
    DisposableEffect(Unit) { onDispose { lanServer.stop() } }

    LaunchedEffect(showLanSetup) {
        if (showLanSetup) {
            lanUrl = lanServer.start { msg -> lanLogs = (listOf(msg) + lanLogs).take(6) }
        } else {
            lanServer.stop()
        }
    }

    // Eagerly fetch shortcode store so repository logos are backfilled even on the Installed tab
    LaunchedEffect(Unit) {
        storeLoading = true
        runCatching { repo.listShortcodeStore() }
            .onSuccess { entries ->
                storeEntries = entries
                runCatching { repo.listPlugins() }
            }
        storeLoading = false
    }

    val groupedPlugins = remember(plugins, storeEntries) {
        val storeNameById = buildMap {
            storeEntries.forEach { entry ->
                put(entry.primaryShortcode.trim().lowercase(), entry.name)
                entry.shortcodes.forEach { sc -> put(sc.trim().lowercase(), entry.name) }
            }
        }
        val buckets = LinkedHashMap<String, MutableList<PluginListEntry>>()
        for (p in plugins) {
            val g = tvResolveGroupName(p, storeNameById)
            buckets.getOrPut(g) { mutableListOf() }.add(p)
        }
        buckets.entries
            .sortedBy { it.key.lowercase() }
            .map { (name, list) ->
                val sorted = list.sortedBy { it.manifest.name.lowercase() }
                TvPluginGroupUi(
                    name = name,
                    items = sorted,
                    enabledCount = sorted.count { it.enabled },
                    iconUrl = tvResolveGroupIcon(name, sorted, storeEntries),
                )
            }
    }

    val activePlugin = remember(plugins, activePluginId) {
        activePluginId?.let { id -> plugins.firstOrNull { it.manifest.id == id } }
    }
    val activeGroup = remember(groupedPlugins, activeGroupName) {
        activeGroupName?.let { name -> groupedPlugins.firstOrNull { it.name == name } }
    }

    // Subpage Back navigation (pops one level before letting TvMainActivity return to sidebar)
    val inSubPage = showLanSetup || activePlugin != null || activeGroup != null || activeStoreResolved != null
    BackHandler(enabled = inSubPage) {
        when {
            showLanSetup -> showLanSetup = false
            activePlugin != null -> activePluginId = null
            activeGroup != null -> activeGroupName = null
            activeStoreResolved != null -> {
                activeStoreResolved = null
                activeStoreTitle = ""
                activeStoreIcon = null
            }
        }
    }

    // Re-focus root tab when returning from subpage so focus never drops
    var prevInSubPage by remember { mutableStateOf(false) }
    LaunchedEffect(inSubPage) {
        if (prevInSubPage && !inSubPage) {
            delay(60)
            runCatching { firstFocusRequester.requestFocus() }
        }
        prevInSubPage = inSubPage
    }

    if (showLanSetup) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF0A0C12))
                .padding(horizontal = 32.dp, vertical = 22.dp),
        ) {
            TvLanSetupPanel(
                lanUrl = lanUrl,
                logs = lanLogs,
                onDone = {
                    showLanSetup = false
                    scope.launch { repo.listPlugins() }
                },
                onBack = { showLanSetup = false },
            )
        }
        return
    }

    // LEVEL 3: Single-Page Plugin Detail & Inline Settings
    if (activePlugin != null) {
        TvPluginDetailPage(
            repo = repo,
            plugin = activePlugin,
            onBack = { activePluginId = null },
            onUninstalled = { activePluginId = null },
        )
        return
    }

    // LEVEL 2B: Store Repository Single-Page Preview & Install
    val resolvedStore = activeStoreResolved
    if (resolvedStore != null) {
        TvStoreRepoDetailPage(
            repo = repo,
            title = activeStoreTitle,
            iconUrl = activeStoreIcon,
            resolved = resolvedStore,
            installedIds = remember(plugins) { plugins.map { it.manifest.id }.toSet() },
            onBack = {
                activeStoreResolved = null
                activeStoreTitle = ""
                activeStoreIcon = null
            },
        )
        return
    }

    // LEVEL 2A: Installed Repository Group Single-Page Content View
    if (activeGroup != null) {
        TvInstalledGroupPage(
            repo = repo,
            group = activeGroup,
            onBack = { activeGroupName = null },
            onOpenPlugin = { plugin -> activePluginId = plugin.manifest.id },
        )
        return
    }

    // LEVEL 1: Extensions Root (Installed Repositories | Store)
    val firstListItemFocus = remember { FocusRequester() }
    val hasListItems = (activeTab == "installed" && groupedPlugins.isNotEmpty()) ||
        (activeTab == "store" && storeEntries.isNotEmpty())

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0A0C12))
            .padding(horizontal = 26.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Header + Tabs + Actions
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = VesselI18n.tr("nav.extensions"),
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                )
                TvFilterChip(
                    label = "${VesselI18n.tr("extensions.installed")} (${plugins.size})",
                    icon = Icons.Default.Extension,
                    selected = activeTab == "installed",
                    modifier = Modifier
                        .focusRequester(firstFocusRequester)
                        .focusProperties {
                            if (hasListItems) down = firstListItemFocus
                        },
                    onClick = { activeTab = "installed" },
                )
                TvFilterChip(
                    label = VesselI18n.tr("store.title"),
                    icon = Icons.Default.Storefront,
                    selected = activeTab == "store",
                    modifier = Modifier.focusProperties {
                        if (hasListItems) down = firstListItemFocus
                    },
                    onClick = {
                        activeTab = "store"
                        if (storeEntries.isEmpty() && !storeLoading) {
                            scope.launch {
                                storeLoading = true
                                runCatching { repo.listShortcodeStore() }
                                    .onSuccess { storeEntries = it }
                                    .onFailure { repo.notifyError(it, VesselI18n.tr("store.load_failed")) }
                                storeLoading = false
                            }
                        }
                    },
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TvPrimaryButton(
                    label = VesselI18n.tr("tv.ext_code_url"),
                    icon = Icons.Default.Add,
                    onClick = { showAddSourceDialog = true },
                )
                TvSecondaryButton(
                    label = VesselI18n.tr("tv.ext_qr_setup"),
                    icon = Icons.Default.QrCode2,
                    onClick = { showLanSetup = true },
                )
                TvSecondaryButton(
                    label = if (updatingAll) VesselI18n.tr("tv.ext_updating") else VesselI18n.tr("tv.ext_update"),
                    icon = Icons.Default.Refresh,
                    onClick = {
                        if (!updatingAll) {
                            scope.launch {
                                updatingAll = true
                                runCatching { repo.updateAllPlugins() }
                                    .onSuccess { repo.notify(VesselI18n.tr("tv.ext_all_updated")) }
                                    .onFailure { repo.notifyError(it, VesselI18n.tr("tv.update_failed")) }
                                updatingAll = false
                            }
                        }
                    },
                )
            }
        }

        if (activeTab == "installed") {
            if (plugins.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = VesselI18n.tr("tv.ext_empty_hint"),
                            fontSize = 14.sp,
                            color = Color.White.copy(alpha = 0.72f),
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            TvPrimaryButton(
                                label = VesselI18n.tr("tv.ext_open_store"),
                                icon = Icons.Default.Storefront,
                                onClick = { activeTab = "store" },
                            )
                            TvSecondaryButton(
                                label = VesselI18n.tr("tv.ext_qr_setup"),
                                icon = Icons.Default.QrCode2,
                                onClick = { showLanSetup = true },
                            )
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.tvLazyFocusPassThrough(),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 32.dp),
                ) {
                    items(groupedPlugins.size, key = { idx -> "grp:${groupedPlugins[idx].name}" }) { idx ->
                        val group = groupedPlugins[idx]
                        val previewIcons = remember(group.items) {
                            group.items.mapNotNull { it.manifest.icon?.trim()?.takeIf { u -> u.isNotEmpty() } }
                                .distinct()
                                .take(6)
                        }
                        TvFocusableSurface(
                            onClick = { activeGroupName = group.name },
                            modifier = Modifier
                                .fillMaxWidth()
                                .then(if (idx == 0) Modifier.focusRequester(firstListItemFocus) else Modifier),
                            shape = RoundedCornerShape(14.dp),
                            containerColor = Color(0xFF141824),
                            focusedContainerColor = Color(0xFF21283F),
                            contentColor = Color.White,
                            focusedContentColor = Color.White,
                            borderColor = Color.White.copy(alpha = 0.10f),
                            focusedBorderColor = palette.accent,
                            focusedScale = 1.012f,
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                            ) {
                                TvExtensionLogoBox(
                                    iconUrl = group.iconUrl,
                                    contentDescription = group.name,
                                    fallbackIcon = Icons.Default.Storefront,
                                    size = 44.dp,
                                    cornerRadius = 11.dp,
                                    statusColor = if (group.enabledCount > 0) Color(0xFF22C55E) else Color(0xFF64748B),
                                )
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(3.dp),
                                ) {
                                    Text(
                                        text = group.name,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = VesselI18n.trf("tv.ext_group_summary", "enabled" to group.enabledCount, "total" to group.items.size),
                                        fontSize = 11.sp,
                                        color = Color.White.copy(alpha = 0.62f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                if (previewIcons.isNotEmpty()) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        previewIcons.forEach { url ->
                                            AsyncImage(
                                                model = url,
                                                contentDescription = null,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier
                                                    .size(22.dp)
                                                    .clip(RoundedCornerShape(6.dp))
                                                    .background(Color(0xFF1E2436)),
                                            )
                                        }
                                    }
                                }
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                    contentDescription = null,
                                    tint = Color.White.copy(alpha = 0.75f),
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                        }
                    }
                }
            }
        } else {
            // Extension Store Tab
            if (storeLoading && storeEntries.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = palette.accent, modifier = Modifier.size(30.dp))
                }
            } else if (storeEntries.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(VesselI18n.tr("tv.ext_store_empty"), fontSize = 14.sp, color = Color.White.copy(alpha = 0.65f))
                        TvSecondaryButton(
                            label = VesselI18n.tr("common.refresh"),
                            icon = Icons.Default.Refresh,
                            onClick = {
                                scope.launch {
                                    storeLoading = true
                                    runCatching { repo.listShortcodeStore() }.onSuccess { storeEntries = it }
                                    storeLoading = false
                                }
                            },
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.tvLazyFocusPassThrough(),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 32.dp),
                ) {
                    items(storeEntries.size, key = { idx -> storeEntries[idx].primaryShortcode + storeEntries[idx].resolvedUrl }) { idx ->
                        val entry = storeEntries[idx]
                        val entryIcon = remember(entry) { tvResolveStoreEntryIcon(entry) }
                        val entryKey = entry.primaryShortcode + entry.resolvedUrl
                        val isResolving = resolvingStoreKey == entryKey
                        TvFocusableSurface(
                            onClick = {
                                if (resolvingStoreKey != null) return@TvFocusableSurface
                                resolvingStoreKey = entryKey
                                scope.launch {
                                    runCatching { repo.resolveSource(entry.resolvedUrl) }
                                        .onSuccess { res ->
                                            activeStoreTitle = entry.name
                                            activeStoreIcon = entryIcon ?: res.repo?.iconUrl
                                            activeStoreResolved = res
                                        }
                                        .onFailure { repo.notifyError(it, VesselI18n.tr("tv.ext_repo_open_failed")) }
                                    resolvingStoreKey = null
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .then(if (idx == 0) Modifier.focusRequester(firstListItemFocus) else Modifier),
                            shape = RoundedCornerShape(14.dp),
                            containerColor = Color(0xFF141824),
                            focusedContainerColor = Color(0xFF21283F),
                            contentColor = Color.White,
                            focusedContentColor = Color.White,
                            borderColor = Color.White.copy(alpha = 0.10f),
                            focusedBorderColor = palette.accent,
                            focusedScale = 1.012f,
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                            ) {
                                TvExtensionLogoBox(
                                    iconUrl = entryIcon,
                                    contentDescription = entry.name,
                                    fallbackIcon = Icons.Default.Storefront,
                                    size = 46.dp,
                                    cornerRadius = 11.dp,
                                )
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(3.dp),
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Text(
                                            text = entry.name,
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = "Kod: ${entry.primaryShortcode}",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = palette.accent,
                                        )
                                        Text(
                                            text = "${entry.installedCount}/${entry.pluginCount} kurulu",
                                            fontSize = 11.sp,
                                            color = Color.White.copy(alpha = 0.58f),
                                        )
                                    }
                                    entry.description?.takeIf { it.isNotBlank() }?.let { desc ->
                                        Text(
                                            text = desc,
                                            fontSize = 12.sp,
                                            color = Color.White.copy(alpha = 0.72f),
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                                if (isResolving) {
                                    CircularProgressIndicator(
                                        color = palette.accent,
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(20.dp),
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                        contentDescription = null,
                                        tint = Color.White.copy(alpha = 0.78f),
                                        modifier = Modifier.size(22.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddSourceDialog) {
        TvAddSourceModal(
            repo = repo,
            onResolved = { title, icon, res ->
                showAddSourceDialog = false
                activeStoreTitle = title
                activeStoreIcon = icon
                activeStoreResolved = res
            },
            onDismiss = { showAddSourceDialog = false },
        )
    }
}

// ---------------------------------------------------------------------------
// LEVEL 2A: Installed Repository Group Single-Page View
// ---------------------------------------------------------------------------
@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun TvInstalledGroupPage(
    repo: VesselRepository,
    group: TvPluginGroupUi,
    onBack: () -> Unit,
    onOpenPlugin: (PluginListEntry) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val palette = LocalVesselPalette.current
    val firstFocus = remember { FocusRequester() }
    val firstPluginFocus = remember { FocusRequester() }
    var updatingGroup by remember { mutableStateOf(false) }

    LaunchedEffect(group.name) {
        delay(60)
        runCatching { firstFocus.requestFocus() }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0A0C12))
            .padding(horizontal = 26.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Page Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            TvSecondaryButton(
                label = VesselI18n.tr("common.back"),
                icon = Icons.AutoMirrored.Filled.ArrowBack,
                modifier = Modifier
                    .focusRequester(firstFocus)
                    .focusProperties {
                        if (group.items.isNotEmpty()) down = firstPluginFocus
                    },
                onClick = onBack,
            )
            TvExtensionLogoBox(
                iconUrl = group.iconUrl,
                contentDescription = group.name,
                fallbackIcon = Icons.Default.Storefront,
                size = 40.dp,
                cornerRadius = 10.dp,
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = group.name,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${group.enabledCount} / ${group.items.size} eklenti aktif",
                    fontSize = 12.sp,
                    color = Color.White.copy(alpha = 0.65f),
                )
            }
            TvSecondaryButton(
                label = if (group.enabledCount == group.items.size) VesselI18n.tr("tv.ext_disable_all") else VesselI18n.tr("tv.ext_enable_all"),
                onClick = {
                    val nextState = group.enabledCount != group.items.size
                    scope.launch {
                        group.items.forEach { p ->
                            runCatching { repo.setPluginEnabled(p.manifest.id, nextState) }
                        }
                    }
                },
            )
            TvSecondaryButton(
                label = if (updatingGroup) VesselI18n.tr("tv.ext_updating") else VesselI18n.tr("tv.ext_update_repo"),
                icon = Icons.Default.Refresh,
                onClick = {
                    if (updatingGroup) return@TvSecondaryButton
                    updatingGroup = true
                    scope.launch {
                        var ok = 0
                        group.items.forEach { p ->
                            runCatching { repo.updatePlugin(p.manifest.id) }.onSuccess { ok++ }
                        }
                        repo.notify(VesselI18n.trf("tv.ext_repo_updated", "repo" to group.name, "count" to ok))
                        updatingGroup = false
                    }
                },
            )
        }

        // Plugin List with REAL custom icons
        LazyColumn(
            modifier = Modifier.tvLazyFocusPassThrough(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(bottom = 32.dp),
        ) {
            items(group.items.size, key = { idx -> group.items[idx].manifest.id }) { idx ->
                val plugin = group.items[idx]
                val capsText = remember(plugin.manifest.capabilities) {
                    plugin.manifest.capabilities.take(3).joinToString(" · ") { capabilityLabelTr(it) }
                }
                TvFocusableSurface(
                    onClick = { onOpenPlugin(plugin) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(if (idx == 0) Modifier.focusRequester(firstPluginFocus) else Modifier),
                    shape = RoundedCornerShape(12.dp),
                    containerColor = Color(0xFF141824),
                    focusedContainerColor = Color(0xFF21283F),
                    contentColor = Color.White,
                    focusedContentColor = Color.White,
                    borderColor = Color.White.copy(alpha = 0.08f),
                    focusedBorderColor = palette.accent,
                    focusedScale = 1.012f,
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        TvExtensionLogoBox(
                            iconUrl = plugin.manifest.icon,
                            contentDescription = plugin.manifest.name,
                            fallbackIcon = Icons.Default.Extension,
                            size = 40.dp,
                            cornerRadius = 10.dp,
                            statusColor = if (plugin.enabled) Color(0xFF22C55E) else Color(0xFF64748B),
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = plugin.manifest.name,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (plugin.enabled) Color.White else Color.White.copy(alpha = 0.56f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "v${plugin.manifest.version}",
                                    fontSize = 11.sp,
                                    color = Color.White.copy(alpha = 0.52f),
                                )
                            }
                            Text(
                                text = listOfNotNull(
                                    capsText.takeIf { it.isNotBlank() },
                                    plugin.manifest.description?.takeIf { it.isNotBlank() },
                                ).joinToString(" — ").ifBlank { plugin.manifest.id },
                                fontSize = 11.sp,
                                color = Color.White.copy(alpha = 0.62f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (plugin.manifest.settingsSchema.isNotEmpty()) {
                            Icon(
                                imageVector = Icons.Default.Settings,
                                contentDescription = VesselI18n.tr("tv.ext_has_settings"),
                                tint = palette.accent.copy(alpha = 0.85f),
                                modifier = Modifier.size(16.dp),
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(
                                    if (plugin.enabled) Color(0xFF153827) else Color.White.copy(alpha = 0.08f),
                                )
                                .padding(horizontal = 9.dp, vertical = 4.dp),
                        ) {
                            Text(
                                text = if (plugin.enabled) VesselI18n.tr("tv.ext_on") else VesselI18n.tr("tv.ext_off"),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (plugin.enabled) Color(0xFF4ADE80) else Color.White.copy(alpha = 0.6f),
                            )
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.72f),
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// LEVEL 3: Single-Page Plugin Detail & Inline Settings View
// ---------------------------------------------------------------------------
@OptIn(ExperimentalTvMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun TvPluginDetailPage(
    repo: VesselRepository,
    plugin: PluginListEntry,
    onBack: () -> Unit,
    onUninstalled: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val palette = LocalVesselPalette.current
    val firstFocus = remember { FocusRequester() }

    val values = remember(plugin.manifest.id) { mutableStateMapOf<String, JsonElement>() }
    var loadingSettings by remember(plugin.manifest.id) { mutableStateOf(plugin.manifest.settingsSchema.isNotEmpty()) }
    var savingSettings by remember { mutableStateOf(false) }
    var updating by remember { mutableStateOf(false) }
    var editingTextField by remember { mutableStateOf<PluginSettingField?>(null) }

    LaunchedEffect(plugin.manifest.id) {
        if (plugin.manifest.settingsSchema.isNotEmpty()) {
            loadingSettings = true
            runCatching { repo.getPluginSettingsMap(plugin.manifest.id) }
                .onSuccess { loaded ->
                    values.clear()
                    values.putAll(loaded)
                    plugin.manifest.settingsSchema.forEach { f ->
                        val def = f.default
                        if (f.key !in values && def != null) values[f.key] = def
                    }
                }
            loadingSettings = false
        }
        delay(60)
        runCatching { firstFocus.requestFocus() }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0A0C12))
            .padding(horizontal = 26.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Header with Back + Real Custom Logo + Primary Actions
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            TvSecondaryButton(
                label = VesselI18n.tr("common.back"),
                icon = Icons.AutoMirrored.Filled.ArrowBack,
                modifier = Modifier.focusRequester(firstFocus),
                onClick = onBack,
            )
            TvExtensionLogoBox(
                iconUrl = plugin.manifest.icon,
                contentDescription = plugin.manifest.name,
                fallbackIcon = Icons.Default.Extension,
                size = 50.dp,
                cornerRadius = 12.dp,
                statusColor = if (plugin.enabled) Color(0xFF22C55E) else Color(0xFF64748B),
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = plugin.manifest.name,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = listOfNotNull(
                        "v${plugin.manifest.version}",
                        plugin.manifest.author?.takeIf { it.isNotBlank() },
                        plugin.manifest.id,
                    ).joinToString(" · "),
                    fontSize = 11.sp,
                    color = Color.White.copy(alpha = 0.62f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            TvPrimaryButton(
                label = if (plugin.enabled) VesselI18n.tr("common.disable") else VesselI18n.tr("common.enable"),
                icon = Icons.Default.Check,
                onClick = {
                    scope.launch { runCatching { repo.setPluginEnabled(plugin.manifest.id, !plugin.enabled) } }
                },
            )
            TvSecondaryButton(
                label = if (updating) VesselI18n.tr("tv.ext_updating") else VesselI18n.tr("tv.ext_update"),
                icon = Icons.Default.Refresh,
                onClick = {
                    if (updating) return@TvSecondaryButton
                    updating = true
                    scope.launch {
                        runCatching { repo.updatePlugin(plugin.manifest.id) }
                            .onSuccess { repo.notify(VesselI18n.trf("tv.ext_updated_one", "name" to plugin.manifest.name)) }
                            .onFailure { repo.notifyError(it, VesselI18n.tr("tv.update_failed")) }
                        updating = false
                    }
                },
            )
            if (plugin.sourceType != "builtin") {
                TvSecondaryButton(
                    label = VesselI18n.tr("common.remove"),
                    icon = Icons.Default.Delete,
                    onClick = {
                        scope.launch {
                            runCatching { repo.uninstallPlugin(plugin.manifest.id) }
                                .onSuccess {
                                    repo.notify(VesselI18n.trf("tv.ext_removed_one", "name" to plugin.manifest.name))
                                    onUninstalled()
                                }
                                .onFailure { repo.notifyError(it, VesselI18n.tr("tv.ext_remove_failed")) }
                        }
                    },
                )
            }
        }

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .tvLazyFocusPassThrough(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(bottom = 32.dp),
        ) {
            // Plugin Metadata Card
            item(key = "meta") {
                Surface(
                    color = Color(0xFF141824),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.09f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        plugin.manifest.description?.takeIf { it.isNotBlank() }?.let { desc ->
                            Text(
                                text = desc,
                                fontSize = 13.sp,
                                color = Color.White.copy(alpha = 0.85f),
                                lineHeight = 18.sp,
                            )
                        }
                        if (plugin.manifest.capabilities.isNotEmpty() || plugin.manifest.contentTypes.isNotEmpty()) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                plugin.manifest.capabilities.forEach { cap ->
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(palette.accent.copy(alpha = 0.16f))
                                            .padding(horizontal = 9.dp, vertical = 4.dp),
                                    ) {
                                        Text(
                                            text = capabilityLabelTr(cap),
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = palette.accent,
                                        )
                                    }
                                }
                                plugin.manifest.contentTypes.forEach { ct ->
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(Color.White.copy(alpha = 0.08f))
                                            .padding(horizontal = 9.dp, vertical = 4.dp),
                                    ) {
                                        Text(
                                            text = ct,
                                            fontSize = 11.sp,
                                            color = Color.White.copy(alpha = 0.78f),
                                        )
                                    }
                                }
                            }
                        }
                        val domains = (plugin.manifest.domains + plugin.allowedDomains).distinct()
                        if (domains.isNotEmpty()) {
                            Text(
                                text = VesselI18n.trf("tv.ext_allowed_domains", "count" to domains.size, "list" to (domains.take(8).joinToString(", ") + if (domains.size > 8) "…" else "")),
                                fontSize = 11.sp,
                                color = Color.White.copy(alpha = 0.54f),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }

            // Inline Plugin Settings Section (matching Android mobile single-page plugin screen)
            if (plugin.manifest.settingsSchema.isNotEmpty()) {
                item(key = "settings_hdr") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Default.Settings,
                                contentDescription = null,
                                tint = palette.accent,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = VesselI18n.tr("tv.ext_settings_title"),
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                            )
                        }
                        TvPrimaryButton(
                            label = if (savingSettings) VesselI18n.tr("tv.ext_saving") else VesselI18n.tr("tv.ext_save_settings"),
                            icon = Icons.Default.Check,
                            onClick = {
                                if (savingSettings) return@TvPrimaryButton
                                savingSettings = true
                                scope.launch {
                                    runCatching { repo.setPluginSettingsMap(plugin.manifest.id, values.toMap()) }
                                        .onSuccess { repo.notify(VesselI18n.tr("tv.ext_settings_saved")) }
                                        .onFailure { repo.notifyError(it, VesselI18n.tr("tv.ext_settings_failed")) }
                                    savingSettings = false
                                }
                            },
                        )
                    }
                }

                if (loadingSettings) {
                    item(key = "settings_loading") {
                        Box(
                            modifier = Modifier.fillMaxWidth().padding(20.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator(color = palette.accent, modifier = Modifier.size(26.dp))
                        }
                    }
                } else {
                    items(plugin.manifest.settingsSchema, key = { "sf:${it.key}" }) { field ->
                        val curEl = values[field.key]
                        if (field.type == "toggle" || field.type == "boolean") {
                            val checked = curEl?.jsonPrimitive?.booleanOrNull ?: false
                            TvModalToggleRow(
                                title = field.label,
                                subtitle = field.key,
                                checked = checked,
                                onClick = { values[field.key] = JsonPrimitive(!checked) },
                            )
                        } else {
                            val rawTxt = curEl?.jsonPrimitive?.contentOrNull.orEmpty()
                            val isSecret = field.type == "secret" || field.type == "password"
                            val displayTxt = when {
                                rawTxt.isBlank() -> field.placeholder?.takeIf { it.isNotBlank() } ?: VesselI18n.tr("tv.ext_unset")
                                isSecret -> "••••••••"
                                else -> rawTxt
                            }
                            TvFocusableSurface(
                                onClick = { editingTextField = field },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp),
                                containerColor = Color(0xFF141824),
                                focusedContainerColor = Color(0xFF21283F),
                                contentColor = Color.White,
                                focusedContentColor = Color.White,
                                borderColor = Color.White.copy(alpha = 0.10f),
                                focusedBorderColor = palette.accent,
                                focusedScale = 1.01f,
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(
                                            text = field.label,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = Color.White,
                                        )
                                        Text(
                                            text = displayTxt,
                                            fontSize = 12.sp,
                                            color = if (rawTxt.isBlank()) Color.White.copy(alpha = 0.45f) else palette.accent,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    Icon(
                                        imageVector = Icons.Default.Edit,
                                        contentDescription = VesselI18n.tr("common.edit"),
                                        tint = Color.White.copy(alpha = 0.72f),
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Focus-trapped TV text input dialog for string/secret plugin settings
    editingTextField?.let { field ->
        val curTxt = values[field.key]?.jsonPrimitive?.contentOrNull.orEmpty()
        TvSettingTextInputModal(
            title = field.label,
            placeholder = field.placeholder.orEmpty(),
            initialValue = curTxt,
            onSave = { next ->
                values[field.key] = JsonPrimitive(next)
                editingTextField = null
            },
            onDismiss = { editingTextField = null },
        )
    }
}

// ---------------------------------------------------------------------------
// LEVEL 2B: Store Repository Single-Page Preview & Install
// ---------------------------------------------------------------------------
@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun TvStoreRepoDetailPage(
    repo: VesselRepository,
    title: String,
    iconUrl: String?,
    resolved: ResolvedSource,
    installedIds: Set<String>,
    onBack: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val palette = LocalVesselPalette.current
    val repoIndex = resolved.repo
    val entries = repoIndex?.plugins.orEmpty()
    var installingAll by remember { mutableStateOf(false) }
    var installingId by remember { mutableStateOf<String?>(null) }
    var progressText by remember { mutableStateOf<String?>(null) }
    val firstFocus = remember { FocusRequester() }

    LaunchedEffect(resolved.resolvedUrl) {
        delay(60)
        runCatching { firstFocus.requestFocus() }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0A0C12))
            .padding(horizontal = 26.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            TvSecondaryButton(
                label = VesselI18n.tr("common.back"),
                icon = Icons.AutoMirrored.Filled.ArrowBack,
                modifier = Modifier.focusRequester(firstFocus),
                onClick = onBack,
            )
            TvExtensionLogoBox(
                iconUrl = iconUrl ?: repoIndex?.iconUrl,
                contentDescription = title,
                fallbackIcon = Icons.Default.Storefront,
                size = 42.dp,
                cornerRadius = 10.dp,
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title.ifBlank { repoIndex?.name ?: "Depo" },
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${entries.count { it.id in installedIds }} / ${entries.size} eklenti kurulu",
                    fontSize = 12.sp,
                    color = Color.White.copy(alpha = 0.65f),
                )
            }
            TvPrimaryButton(
                label = if (installingAll) (progressText ?: VesselI18n.tr("tv.ext_installing")) else VesselI18n.tr("tv.ext_install_all"),
                icon = Icons.Default.Download,
                onClick = {
                    if (installingAll || repoIndex == null) return@TvPrimaryButton
                    installingAll = true
                    scope.launch {
                        var ok = 0
                        entries.forEachIndexed { i, p ->
                            progressText = "${i + 1}/${entries.size}"
                            val src = p.sourcePath ?: p.downloadUrl ?: return@forEachIndexed
                            runCatching { repo.installSource(src, repoId = repoIndex.id) }
                                .onSuccess { ok++ }
                        }
                        repo.notify(VesselI18n.trf("tv.ext_installed_count", "count" to ok))
                        installingAll = false
                        progressText = null
                    }
                },
            )
        }

        LazyColumn(
            modifier = Modifier.tvLazyFocusPassThrough(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(bottom = 32.dp),
        ) {
            items(entries, key = { it.id }) { item ->
                val isInstalled = item.id in installedIds
                val isInstalling = installingId == item.id
                TvFocusableSurface(
                    onClick = {
                        if (isInstalled || isInstalling || installingAll) return@TvFocusableSurface
                        val src = item.sourcePath ?: item.downloadUrl ?: return@TvFocusableSurface
                        installingId = item.id
                        scope.launch {
                            runCatching { repo.installSource(src, repoId = repoIndex?.id) }
                                .onSuccess { repo.notify(VesselI18n.trf("tv.ext_installed_one", "name" to item.name)) }
                                .onFailure { repo.notifyError(it, VesselI18n.tr("tv.ext_install_failed")) }
                            installingId = null
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    containerColor = Color(0xFF141824),
                    focusedContainerColor = Color(0xFF21283F),
                    contentColor = Color.White,
                    focusedContentColor = Color.White,
                    borderColor = Color.White.copy(alpha = 0.08f),
                    focusedBorderColor = palette.accent,
                    focusedScale = 1.012f,
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        TvExtensionLogoBox(
                            iconUrl = item.iconUrl,
                            contentDescription = item.name,
                            fallbackIcon = Icons.Default.Extension,
                            size = 40.dp,
                            cornerRadius = 10.dp,
                            statusColor = if (isInstalled) Color(0xFF22C55E) else null,
                        )
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = item.name,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "v${item.version}",
                                    fontSize = 11.sp,
                                    color = Color.White.copy(alpha = 0.52f),
                                )
                            }
                            Text(
                                text = item.description?.takeIf { it.isNotBlank() } ?: item.id,
                                fontSize = 11.sp,
                                color = Color.White.copy(alpha = 0.62f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (isInstalling) {
                            CircularProgressIndicator(
                                color = palette.accent,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(18.dp),
                            )
                        } else if (isInstalled) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color(0xFF153827))
                                    .padding(horizontal = 10.dp, vertical = 5.dp),
                            ) {
                                Text(
                                    text = "Kurulu",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color(0xFF4ADE80),
                                )
                            }
                        } else {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(palette.accent.copy(alpha = 0.22f))
                                    .padding(horizontal = 10.dp, vertical = 5.dp),
                            ) {
                                Text(
                                    text = "Kur",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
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

// ---------------------------------------------------------------------------
// Focus-Trapped Modals (Add Source & Plugin Setting Text Input)
// ---------------------------------------------------------------------------
@Composable
private fun TvAddSourceModal(
    repo: VesselRepository,
    onResolved: (String, String?, ResolvedSource) -> Unit,
    onDismiss: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val palette = LocalVesselPalette.current
    var input by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    val firstFocus = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        delay(60)
        runCatching { firstFocus.requestFocus() }
    }

    TvModalDialog(onDismissRequest = onDismiss, maxWidth = 520.dp) {
        Text(VesselI18n.tr("tv.ext_add_source_title"), fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Color.White)
        Text(
            text = VesselI18n.tr("tv.ext_add_source_desc"),
            fontSize = 12.sp,
            color = Color.White.copy(alpha = 0.70f),
        )
        OutlinedTextField(
            value = input,
            onValueChange = { input = it },
            singleLine = true,
            placeholder = { Text("anthology veya https://...", fontSize = 12.sp, color = Color.White.copy(alpha = 0.45f)) },
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = Color.White,
                unfocusedTextColor = Color.White,
                focusedBorderColor = palette.accent,
                unfocusedBorderColor = Color.White.copy(alpha = 0.22f),
            ),
            modifier = Modifier.fillMaxWidth().focusRequester(firstFocus),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            TvPrimaryButton(
                label = if (busy) VesselI18n.tr("tv.ext_checking") else VesselI18n.tr("tv.ext_inspect_install"),
                onClick = {
                    val raw = input.trim()
                    if (raw.isEmpty() || busy) return@TvPrimaryButton
                    busy = true
                    scope.launch {
                        runCatching { repo.resolveSource(raw) }
                            .onSuccess { res ->
                                if (res.repo != null) {
                                    onResolved(res.repo!!.name, res.repo!!.iconUrl, res)
                                } else {
                                    runCatching { repo.installSource(raw) }
                                        .onSuccess {
                                            repo.notify(VesselI18n.trf("tv.ext_installed_one", "name" to it.pluginId))
                                            onDismiss()
                                        }
                                        .onFailure { repo.notifyError(it, VesselI18n.tr("tv.ext_install_failed")) }
                                }
                            }
                            .onFailure { repo.notifyError(it, VesselI18n.tr("tv.ext_resolve_failed")) }
                        busy = false
                    }
                },
            )
            TvSecondaryButton(label = VesselI18n.tr("common.close"), onClick = onDismiss)
        }
    }
}

@Composable
private fun TvSettingTextInputModal(
    title: String,
    placeholder: String,
    initialValue: String,
    onSave: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = LocalVesselPalette.current
    var text by remember(initialValue) { mutableStateOf(initialValue) }
    val firstFocus = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        delay(60)
        runCatching { firstFocus.requestFocus() }
    }

    TvModalDialog(onDismissRequest = onDismiss, maxWidth = 520.dp) {
        Text(title, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color.White)
        OutlinedTextField(
            value = text,
            onValueChange = { text = it },
            singleLine = true,
            placeholder = {
                if (placeholder.isNotBlank()) {
                    Text(placeholder, fontSize = 12.sp, color = Color.White.copy(alpha = 0.45f))
                }
            },
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = Color.White,
                unfocusedTextColor = Color.White,
                focusedBorderColor = palette.accent,
                unfocusedBorderColor = Color.White.copy(alpha = 0.22f),
            ),
            modifier = Modifier.fillMaxWidth().focusRequester(firstFocus),
        )
        Spacer(Modifier.height(2.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            TvPrimaryButton(label = VesselI18n.tr("common.apply"), icon = Icons.Default.Check, onClick = { onSave(text.trim()) })
            TvSecondaryButton(label = VesselI18n.tr("common.cancel"), onClick = onDismiss)
        }
    }
}
