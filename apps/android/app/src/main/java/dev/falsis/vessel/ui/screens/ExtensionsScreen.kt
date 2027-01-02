package dev.falsis.vessel.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SystemUpdateAlt
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.AlertDialog
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import dev.falsis.vessel.data.PluginListEntry
import dev.falsis.vessel.data.PluginManifest
import dev.falsis.vessel.data.PluginUpdateInfo
import dev.falsis.vessel.data.ResolvedSource
import dev.falsis.vessel.data.ShortcodeStoreEntry
import dev.falsis.vessel.data.VesselRepository
import dev.falsis.vessel.ui.components.VesselButton
import dev.falsis.vessel.ui.components.VesselCompactIconButton
import dev.falsis.vessel.ui.components.VesselFilterChip
import dev.falsis.vessel.ui.components.VesselOutlinedButton
import dev.falsis.vessel.ui.components.VesselOutlinedTextField
import dev.falsis.vessel.ui.components.VesselSearchField
import dev.falsis.vessel.ui.components.VesselSwitchRow
import dev.falsis.vessel.ui.components.VesselTextButton
import dev.falsis.vessel.ui.components.rememberSafeFocusRequester
import dev.falsis.vessel.ui.components.safeFocusRequester
import dev.falsis.vessel.ui.components.vesselDpadInputEscape
import dev.falsis.vessel.ui.components.vesselFocusBorder
import dev.falsis.vessel.ui.components.vesselTopSafeInset
import dev.falsis.vessel.ui.i18n.VesselI18n
import dev.falsis.vessel.ui.isNonCatalogPlugin
import dev.falsis.vessel.ui.theme.LocalVesselPalette
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive

private data class PluginGroupUi(
    val name: String,
    val items: List<PluginListEntry>,
    val enabledCount: Int,
    val homeCount: Int,
    val iconUrl: String?,
)

private fun resolveGroupName(entry: PluginListEntry): String {
    if (entry.sourceType == "builtin") return "Built-in"
    val rid = entry.repoId?.trim()
    if (!rid.isNullOrEmpty() && rid != "Stremio & External") return rid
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
        return "Local Dev Plugins"
    }
    return "Standalone Plugins"
}

private fun resolveGroupIcon(items: List<PluginListEntry>): String? {
    return items.firstNotNullOfOrNull { it.repoIconUrl?.trim()?.takeIf { url -> url.isNotEmpty() } }
}

private fun resolveStoreEntryIcon(entry: ShortcodeStoreEntry): String? {
    entry.iconUrl?.trim()?.takeIf { it.isNotEmpty() }?.let { return it }
    return entry.pluginsPreview.firstNotNullOfOrNull { it.iconUrl?.trim()?.takeIf { url -> url.isNotEmpty() } }
}

@Composable
private fun ExtensionLogoBox(
    iconUrl: String?,
    contentDescription: String?,
    size: Dp = 38.dp,
    cornerRadius: Dp = 10.dp,
    statusColor: Color? = null,
) {
    val palette = LocalVesselPalette.current
    Box(modifier = Modifier.size(size)) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(cornerRadius))
                .background(palette.bgElevated),
            contentAlignment = Alignment.Center,
        ) {
            if (!iconUrl.isNullOrBlank()) {
                AsyncImage(
                    model = iconUrl,
                    contentDescription = contentDescription,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Icon(
                    imageVector = Icons.Default.Extension,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(size * 0.54f),
                )
            }
        }
        if (statusColor != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(palette.bgSurface)
                    .padding(1.5.dp)
                    .clip(CircleShape)
                    .background(statusColor),
            )
        }
    }
}

@Composable
private fun SettingsStyleRow(
    title: String,
    subtitle: String? = null,
    leadingContent: @Composable () -> Unit,
    trailingContent: @Composable () -> Unit = {
        Icon(
            Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    },
    onClick: () -> Unit,
) {
    ListItem(
        colors = ListItemDefaults.colors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0f),
        ),
        leadingContent = leadingContent,
        headlineContent = {
            Text(
                text = title,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        supportingContent = if (!subtitle.isNullOrBlank()) {
            {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        } else null,
        trailingContent = trailingContent,
        modifier = Modifier
            .fillMaxWidth()
            .vesselFocusBorder(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
    )
}

@Composable
private fun ExtensionsPageHeader(
    title: String,
    subtitle: String? = null,
    iconUrl: String? = null,
    onBack: (() -> Unit)?,
    trailing: (@Composable () -> Unit)? = null,
) {
    val palette = LocalVesselPalette.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (onBack != null) {
            VesselCompactIconButton(
                onClick = onBack,
                size = 36.dp,
                containerColor = palette.bgSurface,
                borderColor = palette.border.copy(alpha = 0.6f),
            ) {
                Icon(
                    Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = VesselI18n.tr("common.back"),
                    tint = palette.textPrimary,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
        if (!iconUrl.isNullOrBlank()) {
            ExtensionLogoBox(iconUrl = iconUrl, contentDescription = title, size = 34.dp, cornerRadius = 8.dp)
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        trailing?.invoke()
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ExtensionsScreen(
    repo: VesselRepository,
    initialSourceInput: String? = null,
    onBack: (() -> Unit)? = null,
) {
    val palette = LocalVesselPalette.current
    val uriHandler = LocalUriHandler.current
    val scope = rememberSafeCoroutineScope(repo)
    val plugins by repo.plugins.collectAsState()
    val prefs by repo.uiPreferences.collectAsState()
    var disabledStreamAddons by remember { mutableStateOf<Set<String>>(emptySet()) }
    LaunchedEffect(plugins) {
        runCatching { repo.getDebridOverview() }
            .onSuccess { disabledStreamAddons = it.disabledStreamAddons.toSet() }
    }

    var sourceInput by remember(initialSourceInput) { mutableStateOf(initialSourceInput ?: "") }
    var phoneLinkReceiver by remember { mutableStateOf<dev.falsis.vessel.util.PhoneLinkReceiver?>(null) }
    var phoneLinkError by remember { mutableStateOf<String?>(null) }
    var showPhoneLinkDialog by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        onDispose {
            phoneLinkReceiver?.close()
            phoneLinkReceiver = null
        }
    }
    var resolving by remember { mutableStateOf(false) }
    var resolved by remember { mutableStateOf<ResolvedSource?>(null) }
    var repoFilter by remember { mutableStateOf("") }
    var installedFilter by remember { mutableStateOf("") }
    var groupPluginFilter by remember { mutableStateOf("") }
    var installingTarget by remember { mutableStateOf<String?>(null) }
    var batchInstalling by remember { mutableStateOf(false) }
    var batchProgress by remember { mutableStateOf<String?>(null) }
    var updateMap by remember { mutableStateOf<Map<String, PluginUpdateInfo>>(emptyMap()) }
    var checkingUpdates by remember { mutableStateOf(false) }
    var updatingId by remember { mutableStateOf<String?>(null) }
    var updatingAll by remember { mutableStateOf(false) }

    val availableUpdateCount = remember(updateMap) {
        updateMap.values.count { it.updateAvailable }
    }

    fun runCheckUpdates(silent: Boolean) {
        if (checkingUpdates || plugins.isEmpty()) return
        checkingUpdates = true
        scope.launch {
            runCatching { repo.checkPluginUpdates() }
                .onSuccess { list ->
                    updateMap = list.associateBy { it.pluginId }
                    if (!silent) {
                        val count = list.count { it.updateAvailable }
                        repo.notify(
                            if (count > 0) VesselI18n.trf("extensions.updates_found", "count" to count)
                            else VesselI18n.tr("extensions.up_to_date"),
                        )
                    }
                }
                .onFailure {
                    if (!silent) repo.notifyError(it, VesselI18n.tr("extensions.update_failed"))
                }
            checkingUpdates = false
        }
    }

    LaunchedEffect(plugins.size) {
        if (plugins.isNotEmpty() && updateMap.isEmpty()) {
            runCheckUpdates(silent = true)
        }
    }

    // Navigation state inside Extensions
    var activeGroupName by remember { mutableStateOf<String?>(null) }
    var activePluginId by remember { mutableStateOf<String?>(null) }
    var showShortcodeStore by remember { mutableStateOf(false) }
    var activeStoreEntry by remember { mutableStateOf<ShortcodeStoreEntry?>(null) }
    var storeEntries by remember { mutableStateOf<List<ShortcodeStoreEntry>>(emptyList()) }
    var storeLoading by remember { mutableStateOf(false) }
    var storeQuery by remember { mutableStateOf("") }
    var storeCategory by remember { mutableStateOf("all") }
    var storeDetailResolved by remember { mutableStateOf<ResolvedSource?>(null) }
    var storeDetailLoading by remember { mutableStateOf(false) }
    var storeDetailFilter by remember { mutableStateOf("") }
    var confirmRemoveGroup by remember { mutableStateOf<String?>(null) }
    var confirmUninstallId by remember { mutableStateOf<String?>(null) }

    BackHandler(enabled = activePluginId != null || activeGroupName != null || activeStoreEntry != null || showShortcodeStore) {
        when {
            activePluginId != null -> activePluginId = null
            activeGroupName != null -> {
                activeGroupName = null
                groupPluginFilter = ""
            }
            activeStoreEntry != null -> {
                activeStoreEntry = null
                storeDetailResolved = null
                storeDetailFilter = ""
            }
            showShortcodeStore -> showShortcodeStore = false
        }
    }

    LaunchedEffect(confirmRemoveGroup) {
        val target = confirmRemoveGroup ?: return@LaunchedEffect
        delay(3000)
        if (confirmRemoveGroup == target) confirmRemoveGroup = null
    }

    LaunchedEffect(confirmUninstallId) {
        val target = confirmUninstallId ?: return@LaunchedEffect
        delay(3000)
        if (confirmUninstallId == target) confirmUninstallId = null
    }

    LaunchedEffect(activeStoreEntry?.primaryShortcode) {
        val entry = activeStoreEntry ?: return@LaunchedEffect
        storeDetailResolved = null
        storeDetailFilter = ""
        storeDetailLoading = true
        runCatching { repo.resolveSource(entry.primaryShortcode) }
            .onSuccess { storeDetailResolved = it }
            .onFailure { repo.notifyError(it, VesselI18n.tr("store.load_failed", "Failed to load repository details")) }
        storeDetailLoading = false
    }

    val selectedHomeSet = remember(plugins, prefs.home.selectedPlugins) {
        val sel = prefs.home.selectedPlugins
        if (sel != null) {
            sel.toSet()
        } else {
            plugins.filter { it.enabled }.map { it.manifest.id }.toSet()
        }
    }

    val installedIds = remember(plugins) { plugins.map { it.manifest.id }.toSet() }

    val groupedPlugins = remember(plugins, selectedHomeSet) {
        val buckets = LinkedHashMap<String, MutableList<PluginListEntry>>()
        for (entry in plugins) {
            val groupName = resolveGroupName(entry)
            buckets.getOrPut(groupName) { mutableListOf() }.add(entry)
        }
        buckets.entries.map { (name, items) ->
            PluginGroupUi(
                name = name,
                items = items,
                enabledCount = items.count { it.enabled },
                homeCount = items.count { it.enabled && it.manifest.id in selectedHomeSet },
                iconUrl = if (name == "Standalone Plugins") null else resolveGroupIcon(items),
            )
        }
    }

    suspend fun saveHomeSelection(ids: Set<String>) {
        val enabledIds = plugins.filter { it.enabled }.map { it.manifest.id }.toSet()
        val next = if (enabledIds.isNotEmpty() && ids.containsAll(enabledIds) && ids.size == enabledIds.size) {
            null
        } else {
            ids.toList()
        }
        runCatching {
            repo.updateUiPreferences { cur -> cur.copy(home = cur.home.copy(selectedPlugins = next)) }
        }
    }

    fun loadStoreEntries(force: Boolean = false) {
        if (storeLoading) return
        if (!force && storeEntries.isNotEmpty()) return
        storeLoading = true
        scope.launch {
            runCatching { repo.listShortcodeStore() }
                .onSuccess {
                    storeEntries = it
                    runCatching { repo.listPlugins() }
                }
                .onFailure { repo.notifyError(it, VesselI18n.tr("store.load_failed", "Failed to load store")) }
            storeLoading = false
        }
    }

    var backfilledRepoIcons by remember { mutableStateOf(false) }
    LaunchedEffect(plugins) {
        if (
            !backfilledRepoIcons &&
            plugins.any { it.sourceType != "builtin" && !it.repoId.isNullOrBlank() && it.repoIconUrl.isNullOrBlank() }
        ) {
            backfilledRepoIcons = true
            runCatching { repo.listShortcodeStore() }
                .onSuccess {
                    storeEntries = it
                    runCatching { repo.listPlugins() }
                }
        }
    }

    fun inspectSource(overrideRaw: String? = null) {
        val raw = (overrideRaw ?: sourceInput).trim()
        if (raw.isEmpty()) return
        resolving = true
        repoFilter = ""
        scope.launch {
            runCatching { repo.resolveSource(raw) }
                .onSuccess { resolved = it }
                .onFailure { repo.notifyError(it, "Failed to inspect source") }
            resolving = false
        }
    }

    fun installAllFromResolved(res: ResolvedSource, filterText: String) {
        val repoObj = res.repo ?: return
        if (batchInstalling) return
        val q = filterText.trim().lowercase()
        val filtered = if (q.isEmpty()) {
            repoObj.plugins
        } else {
            repoObj.plugins.filter {
                it.name.lowercase().contains(q) ||
                    it.id.lowercase().contains(q) ||
                    (it.description ?: "").lowercase().contains(q)
            }
        }
        val targets = filtered.filter { entry ->
            val target = entry.downloadUrl ?: entry.sourcePath
            !target.isNullOrBlank() && !(entry.description ?: "").startsWith("[Disabled in repo]")
        }
        if (targets.isEmpty()) return
        batchInstalling = true
        scope.launch {
            var okCount = 0
            var failCount = 0
            val repoLabel = repoObj.name.ifBlank { repoObj.id }
            targets.forEachIndexed { idx, entry ->
                val target = entry.downloadUrl ?: entry.sourcePath ?: res.resolvedUrl
                installingTarget = target
                batchProgress = "${idx + 1}/${targets.size}"
                runCatching { repo.installSource(target, repoLabel) }
                    .onSuccess { okCount++ }
                    .onFailure { failCount++ }
            }
            installingTarget = null
            batchProgress = null
            batchInstalling = false
            val msg = if (failCount > 0) {
                "$repoLabel: $okCount ${VesselI18n.tr("extensions.installed_badge", "Installed")} ($failCount ${VesselI18n.tr("common.error")})"
            } else {
                "$repoLabel: $okCount ${VesselI18n.tr("extensions.installed_badge", "Installed")}"
            }
            repo.notify(msg)
        }
    }

    val currentStoreEntry = if (showShortcodeStore) activeStoreEntry else null
    val selectedSinglePlugin = activePluginId?.let { pid -> plugins.firstOrNull { it.manifest.id == pid } }
    val selectedGroup = activeGroupName?.let { name -> groupedPlugins.firstOrNull { it.name == name } }

    val activeViewKey: Pair<Int, String> = when {
        currentStoreEntry != null -> 2 to "store_detail:${currentStoreEntry.primaryShortcode}"
        showShortcodeStore -> 1 to "store_home"
        selectedSinglePlugin != null -> 2 to "plugin_detail:${selectedSinglePlugin.manifest.id}"
        selectedGroup != null -> 1 to "repo_detail:${selectedGroup.name}"
        else -> 0 to "home"
    }

    AnimatedContent(
        targetState = activeViewKey,
        transitionSpec = {
            val forward = targetState.first >= initialState.first
            val enter = slideInHorizontally(tween(240, easing = FastOutSlowInEasing)) { w ->
                if (forward) w / 4 else -w / 4
            } + fadeIn(tween(210, easing = FastOutSlowInEasing))
            val exit = slideOutHorizontally(tween(190, easing = FastOutSlowInEasing)) { w ->
                if (forward) -w / 6 else w / 6
            } + fadeOut(tween(160))
            enter togetherWith exit
        },
        label = "extensions-subpage-transition",
    ) { (_, viewKey) ->
    // -------------------------------------------------------------------------
    // VIEW 5: SHORTCODE STORE REPO DETAIL PAGE (Full App Store Detail Screen)
    // -------------------------------------------------------------------------
    if (viewKey.startsWith("store_detail:") && currentStoreEntry != null) {
        val storeLogo = resolveStoreEntryIcon(currentStoreEntry)
            ?: storeDetailResolved?.repo?.iconUrl
            ?: storeDetailResolved?.manifest?.icon
        val resolvedRepo = storeDetailResolved?.repo
        val resolvedManifest = storeDetailResolved?.manifest
        val installedInEntry = remember(installedIds, resolvedRepo, currentStoreEntry) {
            if (resolvedRepo != null) {
                resolvedRepo.plugins.count { it.id in installedIds }
            } else {
                currentStoreEntry.pluginsPreview.count { it.id in installedIds }
            }
        }
        val totalInEntry = resolvedRepo?.plugins?.size ?: currentStoreEntry.pluginCount.coerceAtLeast(currentStoreEntry.pluginsPreview.size)

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(palette.bgBase)
                .vesselTopSafeInset(),
            contentPadding = PaddingValues(start = 16.dp, top = 14.dp, end = 16.dp, bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                ExtensionsPageHeader(
                    title = currentStoreEntry.name,
                    subtitle = currentStoreEntry.author?.takeIf { it.isNotBlank() },
                    onBack = {
                        activeStoreEntry = null
                        storeDetailResolved = null
                        storeDetailFilter = ""
                    },
                )
            }

            // Store App Hero Card
            item {
                Surface(shape = RoundedCornerShape(14.dp), color = palette.bgSurface) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            ExtensionLogoBox(
                                iconUrl = storeLogo,
                                contentDescription = currentStoreEntry.name,
                                size = 62.dp,
                                cornerRadius = 14.dp,
                            )
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = currentStoreEntry.name,
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    val isVerified = currentStoreEntry.trustBadge.equals("official", ignoreCase = true) ||
                                        currentStoreEntry.trustBadge.equals("verified", ignoreCase = true)
                                    if (isVerified) {
                                        Icon(
                                            Icons.Default.Verified,
                                            contentDescription = null,
                                            tint = palette.accent,
                                            modifier = Modifier.size(15.dp),
                                        )
                                    }
                                    Text(
                                        text = buildString {
                                            currentStoreEntry.author?.takeIf { it.isNotBlank() }?.let {
                                                append(it)
                                                append(" · ")
                                            }
                                            if (currentStoreEntry.targetKind == "repository") {
                                                append(VesselI18n.trf("store.plugins_count", "count" to totalInEntry, fallback = "$totalInEntry plugins"))
                                            } else {
                                                append(VesselI18n.tr("store.single_plugin", "Single plugin"))
                                            }
                                            append(" · ")
                                            append(VesselI18n.trf("store.installed_count", "count" to installedInEntry, fallback = "$installedInEntry installed"))
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.textMuted,
                                    )
                                }
                            }
                        }

                        currentStoreEntry.description?.takeIf { it.isNotBlank() }?.let { desc ->
                            Text(
                                text = desc,
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.textPrimary.copy(alpha = 0.88f),
                            )
                        }

                        // Shortcode & Content Type badges
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            currentStoreEntry.shortcodes.forEach { code ->
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = palette.accent.copy(alpha = 0.16f),
                                ) {
                                    Text(
                                        text = "#$code",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.accent,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                                    )
                                }
                            }
                            currentStoreEntry.contentTypes.forEach { ct ->
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = palette.bgElevated,
                                ) {
                                    Text(
                                        text = ct.uppercase(),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.textMuted,
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                                    )
                                }
                            }
                        }

                        // Primary Install / Install All Action
                        if (resolvedRepo != null) {
                            val enabledTargets = resolvedRepo.plugins.count {
                                val target = it.downloadUrl ?: it.sourcePath
                                !target.isNullOrBlank() && !(it.description ?: "").startsWith("[Disabled in repo]")
                            }
                            VesselButton(
                                onClick = { storeDetailResolved?.let { installAllFromResolved(it, storeDetailFilter) } },
                                enabled = !batchInstalling && enabledTargets > 0,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    if (batchInstalling && batchProgress != null) {
                                        "${VesselI18n.tr("common.loading")} ($batchProgress)"
                                    } else {
                                        VesselI18n.tr("extensions.install_all")
                                    },
                                )
                            }
                        } else if (resolvedManifest != null) {
                            val isInstalled = resolvedManifest.id in installedIds
                            VesselButton(
                                onClick = {
                                    scope.launch {
                                        installingTarget = currentStoreEntry.primaryShortcode
                                        runCatching { repo.installSource(currentStoreEntry.primaryShortcode, null) }
                                            .onSuccess { repo.notify(VesselI18n.trf("extensions.installed_msg", "name" to resolvedManifest.name)) }
                                            .onFailure { repo.notifyError(it, VesselI18n.tr("extensions.install_failed")) }
                                        installingTarget = null
                                    }
                                },
                                enabled = !batchInstalling && installingTarget == null,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    if (isInstalled) VesselI18n.tr("common.reinstall")
                                    else VesselI18n.tr("extensions.install_now"),
                                )
                            }
                        } else if (storeDetailLoading) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                Text(VesselI18n.tr("common.loading"), style = MaterialTheme.typography.bodySmall, color = palette.textMuted)
                            }
                        }
                    }
                }
            }

            // Plugins inside this Store Repo
            if (resolvedRepo != null && resolvedRepo.plugins.isNotEmpty()) {
                if (resolvedRepo.plugins.size > 6) {
                    item {
                        VesselSearchField(
                            value = storeDetailFilter,
                            onValueChange = { storeDetailFilter = it },
                            placeholder = VesselI18n.tr("extensions.filter_repo"),
                            imeAction = ImeAction.Done,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }

                val q = storeDetailFilter.trim().lowercase()
                val filteredStorePlugins = if (q.isEmpty()) {
                    resolvedRepo.plugins
                } else {
                    resolvedRepo.plugins.filter {
                        it.name.lowercase().contains(q) ||
                            it.id.lowercase().contains(q) ||
                            (it.description ?: "").lowercase().contains(q)
                    }
                }

                item {
                    Surface(shape = RoundedCornerShape(14.dp), color = palette.bgSurface) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            filteredStorePlugins.forEachIndexed { idx, entry ->
                                if (idx > 0) {
                                    HorizontalDivider(color = palette.border.copy(alpha = 0.35f))
                                }
                                val installTarget = entry.downloadUrl ?: entry.sourcePath ?: storeDetailResolved?.resolvedUrl ?: ""
                                val isInstalled = entry.id in installedIds
                                val isBusy = batchInstalling || installingTarget == installTarget
                                val hasUpdate = updateMap[entry.id]?.updateAvailable == true
                                ListItem(
                                    colors = ListItemDefaults.colors(
                                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0f),
                                    ),
                                    leadingContent = {
                                        ExtensionLogoBox(
                                            iconUrl = entry.iconUrl,
                                            contentDescription = entry.name,
                                            size = 38.dp,
                                            cornerRadius = 10.dp,
                                        )
                                    },
                                    headlineContent = {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            Text(
                                                text = entry.name,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f, fill = false),
                                            )
                                            Text(
                                                text = "v${entry.version}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = palette.textMuted,
                                            )
                                        }
                                    },
                                    supportingContent = entry.description?.takeIf { it.isNotBlank() }?.let { desc ->
                                        {
                                            Text(
                                                text = desc,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    },
                                    trailingContent = {
                                        if (isInstalled && !hasUpdate) {
                                            VesselOutlinedButton(
                                                enabled = !isBusy,
                                                height = 30.dp,
                                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                                onClick = {
                                                    scope.launch {
                                                        installingTarget = installTarget
                                                        val repoLabel = resolvedRepo.name.ifBlank { resolvedRepo.id }
                                                        runCatching { repo.installSource(installTarget, repoLabel) }
                                                            .onSuccess { repo.notify(VesselI18n.trf("extensions.installed_msg", "name" to entry.name)) }
                                                            .onFailure { repo.notifyError(it, VesselI18n.tr("extensions.install_failed")) }
                                                        installingTarget = null
                                                    }
                                                },
                                            ) {
                                                Icon(Icons.Default.CheckCircle, contentDescription = null, tint = palette.success, modifier = Modifier.size(13.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text(
                                                    VesselI18n.tr("extensions.installed_badge", "Installed"),
                                                    style = MaterialTheme.typography.labelSmall,
                                                )
                                            }
                                        } else {
                                            VesselButton(
                                                enabled = !isBusy && installTarget.isNotBlank(),
                                                height = 30.dp,
                                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                                                onClick = {
                                                    scope.launch {
                                                        installingTarget = installTarget
                                                        val repoLabel = resolvedRepo.name.ifBlank { resolvedRepo.id }
                                                        runCatching { repo.installSource(installTarget, repoLabel) }
                                                            .onSuccess { repo.notify(VesselI18n.trf("extensions.installed_msg", "name" to entry.name)) }
                                                            .onFailure { repo.notifyError(it, VesselI18n.tr("extensions.install_failed")) }
                                                        installingTarget = null
                                                    }
                                                },
                                            ) {
                                                Text(
                                                    when {
                                                        installingTarget == installTarget -> batchProgress ?: "..."
                                                        hasUpdate -> VesselI18n.tr("common.update")
                                                        else -> VesselI18n.tr("extensions.install_now")
                                                    },
                                                    style = MaterialTheme.typography.labelSmall,
                                                )
                                            }
                                        }
                                    },
                                )
                            }
                        }
                    }
                }
            } else if (currentStoreEntry.pluginsPreview.isNotEmpty() && !storeDetailLoading) {
                item {
                    Surface(shape = RoundedCornerShape(14.dp), color = palette.bgSurface) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            currentStoreEntry.pluginsPreview.forEachIndexed { idx, preview ->
                                if (idx > 0) {
                                    HorizontalDivider(color = palette.border.copy(alpha = 0.35f))
                                }
                                ListItem(
                                    colors = ListItemDefaults.colors(
                                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0f),
                                    ),
                                    leadingContent = {
                                        ExtensionLogoBox(
                                            iconUrl = preview.iconUrl,
                                            contentDescription = preview.name,
                                            size = 38.dp,
                                            cornerRadius = 10.dp,
                                        )
                                    },
                                    headlineContent = { Text(preview.name, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                    supportingContent = preview.description?.takeIf { it.isNotBlank() }?.let { desc ->
                                        {
                                            Text(desc, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                        }
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    } else if (viewKey == "store_home") {
        // -------------------------------------------------------------------------
        // VIEW 4: SHORTCODE STORE HOME PAGE (Full-Page Settings-Style App Store)
        // -------------------------------------------------------------------------
        val storeCategories = remember {
            listOf(
                "all" to VesselI18n.tr("common.all", "All"),
                "movie" to VesselI18n.tr("store.cat_movies", "Movies & Series"),
                "anime" to VesselI18n.tr("store.cat_anime", "Anime"),
                "live" to VesselI18n.tr("nav.live_tv"),
                "subtitle" to VesselI18n.tr("store.cat_subtitles", "Subtitles"),
            )
        }
        val filteredStore = remember(storeEntries, storeQuery, storeCategory) {
            val q = storeQuery.trim().lowercase()
            storeEntries.filter { e ->
                val matchesCat = when (storeCategory) {
                    "all" -> true
                    "movie" -> e.contentTypes.any { it.equals("movie", true) || it.equals("series", true) }
                    "anime" -> e.contentTypes.any { it.equals("anime", true) }
                    "live" -> e.contentTypes.any { it.equals("live", true) || it.equals("iptv", true) }
                    "subtitle" -> e.contentTypes.any { it.equals("subtitle", true) || it.equals("subtitles", true) }
                    else -> true
                }
                val matchesQ = q.isEmpty() ||
                    e.name.lowercase().contains(q) ||
                    (e.description ?: "").lowercase().contains(q) ||
                    (e.author ?: "").lowercase().contains(q) ||
                    e.shortcodes.any { it.lowercase().contains(q) } ||
                    e.pluginsPreview.any { it.name.lowercase().contains(q) }
                matchesCat && matchesQ
            }
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(palette.bgBase)
                .vesselTopSafeInset(),
            contentPadding = PaddingValues(start = 16.dp, top = 14.dp, end = 16.dp, bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                ExtensionsPageHeader(
                    title = VesselI18n.tr("store.title", "Shortcode Store"),
                    subtitle = VesselI18n.tr("store.subtitle", "Browse curated repositories and extensions"),
                    onBack = { showShortcodeStore = false },
                    trailing = {
                        VesselCompactIconButton(
                            onClick = { loadStoreEntries(force = true) },
                            enabled = !storeLoading,
                            size = 36.dp,
                            containerColor = palette.bgSurface,
                            borderColor = palette.border.copy(alpha = 0.6f),
                        ) {
                            if (storeLoading) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            } else {
                                Icon(Icons.Default.Refresh, contentDescription = VesselI18n.tr("common.refresh", "Refresh"), modifier = Modifier.size(18.dp))
                            }
                        }
                    },
                )
            }

            item {
                VesselSearchField(
                    value = storeQuery,
                    onValueChange = { storeQuery = it },
                    placeholder = VesselI18n.tr("store.search_placeholder", "Search shortcodes, repos, or plugins…"),
                    imeAction = ImeAction.Done,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    storeCategories.forEach { (catKey, catLabel) ->
                        VesselFilterChip(
                            selected = storeCategory == catKey,
                            onClick = { storeCategory = catKey },
                            label = catLabel,
                        )
                    }
                }
            }

            if (storeLoading && storeEntries.isEmpty()) {
                item {
                    Surface(shape = RoundedCornerShape(14.dp), color = palette.bgSurface) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(20.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            Text(VesselI18n.tr("store.loading", "Loading store…"), style = MaterialTheme.typography.bodyMedium, color = palette.textMuted)
                        }
                    }
                }
            } else if (filteredStore.isEmpty()) {
                item {
                    Surface(shape = RoundedCornerShape(14.dp), color = palette.bgSurface) {
                        Text(
                            text = VesselI18n.tr("common.empty"),
                            color = palette.textMuted,
                            modifier = Modifier.fillMaxWidth().padding(18.dp),
                        )
                    }
                }
            } else {
                item {
                    Surface(shape = RoundedCornerShape(14.dp), color = palette.bgSurface) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            filteredStore.forEachIndexed { idx, entry ->
                                if (idx > 0) {
                                    HorizontalDivider(color = palette.border.copy(alpha = 0.35f))
                                }
                                val entryLogo = resolveStoreEntryIcon(entry)
                                val countSubtitle = buildString {
                                    if (entry.targetKind == "repository") {
                                        append(VesselI18n.trf("store.plugins_count", "count" to entry.pluginCount, fallback = "${entry.pluginCount} plugins"))
                                    } else {
                                        append(VesselI18n.tr("store.single_plugin", "Single plugin"))
                                    }
                                    append(" · ")
                                    append(VesselI18n.trf("store.installed_count", "count" to entry.installedCount, fallback = "${entry.installedCount} installed"))
                                    entry.shortcodes.firstOrNull()?.let { sc ->
                                        append(" · #")
                                        append(sc)
                                    }
                                }
                                ListItem(
                                    colors = ListItemDefaults.colors(
                                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0f),
                                    ),
                                    leadingContent = {
                                        ExtensionLogoBox(
                                            iconUrl = entryLogo,
                                            contentDescription = entry.name,
                                            size = 44.dp,
                                            cornerRadius = 11.dp,
                                        )
                                    },
                                    headlineContent = {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            Text(
                                                text = entry.name,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f, fill = false),
                                            )
                                            if (entry.trustBadge.equals("official", ignoreCase = true) ||
                                                entry.trustBadge.equals("verified", ignoreCase = true)
                                            ) {
                                                Icon(
                                                    Icons.Default.Verified,
                                                    contentDescription = null,
                                                    tint = palette.accent,
                                                    modifier = Modifier.size(14.dp),
                                                )
                                            }
                                        }
                                    },
                                    supportingContent = {
                                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            entry.description?.takeIf { it.isNotBlank() }?.let { desc ->
                                                Text(
                                                    text = desc,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                            Text(
                                                text = countSubtitle,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = palette.accent,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    },
                                    trailingContent = {
                                        Icon(
                                            Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .vesselFocusBorder(RoundedCornerShape(10.dp))
                                        .clickable { activeStoreEntry = entry },
                                )
                            }
                        }
                    }
                }
            }
        }
    } else if (viewKey.startsWith("plugin_detail:") && selectedSinglePlugin != null) {
        // -------------------------------------------------------------------------
        // VIEW 3: DEDICATED SINGLE PLUGIN DETAIL & SETTINGS PAGE
        // -------------------------------------------------------------------------
        val isBuiltin = selectedSinglePlugin.sourceType == "builtin"
        val upd = updateMap[selectedSinglePlugin.manifest.id]
        val hasUpdate = upd?.updateAvailable == true
        val isUpdating = updatingId == selectedSinglePlugin.manifest.id
        val onHome = selectedSinglePlugin.enabled && selectedSinglePlugin.manifest.id in selectedHomeSet
        val autoStreamOn = selectedSinglePlugin.manifest.id !in disabledStreamAddons
        val groupLabel = resolveGroupName(selectedSinglePlugin)

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(palette.bgBase)
                .vesselTopSafeInset(),
            contentPadding = PaddingValues(start = 16.dp, top = 14.dp, end = 16.dp, bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                ExtensionsPageHeader(
                    title = selectedSinglePlugin.manifest.name,
                    subtitle = "v${selectedSinglePlugin.manifest.version} · $groupLabel",
                    onBack = { activePluginId = null },
                )
            }

            // Summary / Hero Card
            item {
                Surface(shape = RoundedCornerShape(14.dp), color = palette.bgSurface) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            ExtensionLogoBox(
                                iconUrl = selectedSinglePlugin.manifest.icon,
                                contentDescription = selectedSinglePlugin.manifest.name,
                                size = 50.dp,
                                cornerRadius = 12.dp,
                                statusColor = if (selectedSinglePlugin.enabled) palette.success else palette.textMuted.copy(alpha = 0.5f),
                            )
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = selectedSinglePlugin.manifest.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = buildString {
                                        append("v${selectedSinglePlugin.manifest.version}")
                                        selectedSinglePlugin.manifest.author?.takeIf { it.isNotBlank() }?.let {
                                            append(" · ")
                                            append(it)
                                        }
                                        append(" · ")
                                        append(if (selectedSinglePlugin.enabled) VesselI18n.tr("common.enabled") else VesselI18n.tr("common.disabled"))
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textMuted,
                                )
                            }
                        }
                        selectedSinglePlugin.manifest.description?.takeIf { it.isNotBlank() }?.let { desc ->
                            Text(desc, style = MaterialTheme.typography.bodySmall, color = palette.textMuted)
                        }
                        if (selectedSinglePlugin.manifest.contentTypes.isNotEmpty() || selectedSinglePlugin.manifest.capabilities.isNotEmpty()) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                selectedSinglePlugin.manifest.contentTypes.forEach { ct ->
                                    Surface(shape = RoundedCornerShape(999.dp), color = palette.accent.copy(alpha = 0.14f)) {
                                        Text(
                                            text = ct.uppercase(),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = palette.accent,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                        )
                                    }
                                }
                                selectedSinglePlugin.manifest.capabilities.forEach { cap ->
                                    Surface(shape = RoundedCornerShape(999.dp), color = palette.bgElevated) {
                                        Text(
                                            text = cap,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = palette.textMuted,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Status & Visibility Group
            item {
                Surface(shape = RoundedCornerShape(14.dp), color = palette.bgSurface) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = VesselI18n.tr("extensions.status_visibility", "Status & Visibility"),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                        )
                        VesselSwitchRow(
                            title = VesselI18n.tr("extensions.enable_plugin", "Enable extension"),
                            checked = selectedSinglePlugin.enabled,
                            onCheckedChange = { enabled ->
                                scope.launch { repo.setPluginEnabled(selectedSinglePlugin.manifest.id, enabled) }
                            },
                        )
                        if (!isNonCatalogPlugin(selectedSinglePlugin)) {
                            HorizontalDivider(color = palette.border.copy(alpha = 0.35f))
                            VesselSwitchRow(
                                title = VesselI18n.tr("extensions.show_on_home", "Show on Home"),
                                subtitle = VesselI18n.tr("extensions.home_label"),
                                checked = onHome,
                                onCheckedChange = { show ->
                                    if (!selectedSinglePlugin.enabled && show) {
                                        scope.launch {
                                            repo.setPluginEnabled(selectedSinglePlugin.manifest.id, true)
                                            saveHomeSelection(selectedHomeSet + selectedSinglePlugin.manifest.id)
                                        }
                                    } else {
                                        val next = selectedHomeSet.toMutableSet()
                                        if (show) next.add(selectedSinglePlugin.manifest.id) else next.remove(selectedSinglePlugin.manifest.id)
                                        scope.launch { saveHomeSelection(next) }
                                    }
                                },
                            )
                        }
                        if ("stream" in selectedSinglePlugin.manifest.capabilities) {
                            HorizontalDivider(color = palette.border.copy(alpha = 0.35f))
                            VesselSwitchRow(
                                title = VesselI18n.tr("extensions.imdb_auto_stream", "Auto-query IMDb Streams"),
                                checked = autoStreamOn,
                                onCheckedChange = { next ->
                                    disabledStreamAddons = if (next) {
                                        disabledStreamAddons - selectedSinglePlugin.manifest.id
                                    } else {
                                        disabledStreamAddons + selectedSinglePlugin.manifest.id
                                    }
                                    scope.launch {
                                        runCatching { repo.setStreamAddonAutoEnabled(selectedSinglePlugin.manifest.id, next) }
                                            .onFailure { repo.notifyError(it, "Failed to toggle stream addon") }
                                    }
                                },
                            )
                        }
                    }
                }
            }

            // Plugin Settings Schema Group
            if (selectedSinglePlugin.manifest.settingsSchema.isNotEmpty()) {
                item {
                    Surface(shape = RoundedCornerShape(14.dp), color = palette.bgSurface) {
                        Box(modifier = Modifier.fillMaxWidth().padding(14.dp)) {
                            InlinePluginSettingsSection(
                                manifest = selectedSinglePlugin.manifest,
                                repo = repo,
                            )
                        }
                    }
                }
            }

            // Actions (Update, External Configure, Uninstall)
            val configureUrl = selectedSinglePlugin.manifest.configureUrl?.takeIf { it.isNotBlank() }
            if (!isBuiltin || configureUrl != null) {
                item {
                    Surface(shape = RoundedCornerShape(14.dp), color = palette.bgSurface) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(
                                text = VesselI18n.tr("extensions.actions", "Actions"),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                if (!isBuiltin) {
                                    VesselButton(
                                        enabled = !isUpdating && !updatingAll,
                                        onClick = {
                                            updatingId = selectedSinglePlugin.manifest.id
                                            scope.launch {
                                                runCatching { repo.updatePlugin(selectedSinglePlugin.manifest.id) }
                                                    .onSuccess { res ->
                                                        updateMap = updateMap - selectedSinglePlugin.manifest.id
                                                        repo.notify(
                                                            VesselI18n.trf(
                                                                "extensions.updated_msg",
                                                                "name" to selectedSinglePlugin.manifest.name,
                                                                "version" to res.version,
                                                            ),
                                                        )
                                                    }
                                                    .onFailure { repo.notifyError(it, VesselI18n.tr("extensions.update_failed")) }
                                                updatingId = null
                                            }
                                        },
                                    ) {
                                        if (isUpdating) {
                                            CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                                        } else {
                                            Icon(
                                                imageVector = if (hasUpdate) Icons.Default.SystemUpdateAlt else Icons.Default.Refresh,
                                                contentDescription = null,
                                                modifier = Modifier.size(15.dp),
                                            )
                                        }
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            if (hasUpdate) "${VesselI18n.tr("common.update")} (v${upd?.latestVersion ?: ""})"
                                            else VesselI18n.tr("common.update"),
                                        )
                                    }
                                }

                                if (configureUrl != null) {
                                    VesselOutlinedButton(
                                        onClick = { runCatching { uriHandler.openUri(configureUrl) } },
                                    ) {
                                        Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(15.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(VesselI18n.tr("debrid.configure_addon"))
                                    }
                                }

                                if (!isBuiltin) {
                                    val confirming = confirmUninstallId == selectedSinglePlugin.manifest.id
                                    VesselOutlinedButton(
                                        onClick = {
                                            if (!confirming) {
                                                confirmUninstallId = selectedSinglePlugin.manifest.id
                                            } else {
                                                confirmUninstallId = null
                                                scope.launch {
                                                    repo.uninstallPlugin(selectedSinglePlugin.manifest.id)
                                                    activePluginId = null
                                                }
                                            }
                                        },
                                    ) {
                                        Icon(
                                            Icons.Default.Delete,
                                            contentDescription = null,
                                            tint = if (confirming) palette.warning else palette.danger,
                                            modifier = Modifier.size(15.dp),
                                        )
                                        Spacer(Modifier.width(5.dp))
                                        Text(
                                            text = if (confirming) VesselI18n.tr("common.confirm") else VesselI18n.tr("common.uninstall"),
                                            color = if (confirming) palette.warning else palette.danger,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Info & Allowed Domains
            item {
                Surface(shape = RoundedCornerShape(14.dp), color = palette.bgSurface) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = VesselI18n.tr("extensions.info_domains", "Info & Allowed Domains"),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "ID: ${selectedSinglePlugin.manifest.id}",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textMuted,
                        )
                        if (selectedSinglePlugin.allowedDomains.isNotEmpty()) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(Icons.Default.Language, contentDescription = null, tint = palette.textMuted, modifier = Modifier.size(14.dp))
                                Text(
                                    text = VesselI18n.trf("extensions.domains_count", "count" to selectedSinglePlugin.allowedDomains.size),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textMuted,
                                )
                            }
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                selectedSinglePlugin.allowedDomains.forEach { domain ->
                                    Surface(shape = RoundedCornerShape(8.dp), color = palette.bgElevated) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.padding(start = 8.dp, end = 4.dp, top = 3.dp, bottom = 3.dp),
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        ) {
                                            Text(
                                                text = domain,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = palette.textMuted,
                                            )
                                            Text(
                                                text = "×",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = palette.danger,
                                                modifier = Modifier
                                                    .clickable {
                                                        scope.launch {
                                                            runCatching { repo.revokePluginDomain(selectedSinglePlugin.manifest.id, domain) }
                                                                .onSuccess { repo.notify("${VesselI18n.tr("extensions.domain_revoked", "Domain revoked")}: $domain") }
                                                                .onFailure { repo.notifyError(it, "Failed to revoke domain") }
                                                        }
                                                    }
                                                    .padding(horizontal = 3.dp),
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
    } else if (viewKey.startsWith("repo_detail:") && selectedGroup != null) {
        // -------------------------------------------------------------------------
        // VIEW 2: INSTALLED REPO DETAIL PAGE (Compact Actions + Settings-Style Plugin Rows)
        // -------------------------------------------------------------------------
        val isBuiltinGroup = selectedGroup.items.any { it.sourceType == "builtin" }
        val hasHomeEligible = selectedGroup.items.any { !isNonCatalogPlugin(it) }
        val groupUpdatesCount = selectedGroup.items.count { updateMap[it.manifest.id]?.updateAvailable == true }
        val qGroup = groupPluginFilter.trim().lowercase()
        val visibleGroupPlugins = remember(selectedGroup.items, qGroup) {
            if (qGroup.isEmpty()) selectedGroup.items
            else selectedGroup.items.filter {
                it.manifest.name.lowercase().contains(qGroup) ||
                    it.manifest.id.lowercase().contains(qGroup) ||
                    (it.manifest.description ?: "").lowercase().contains(qGroup)
            }
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(palette.bgBase)
                .vesselTopSafeInset(),
            contentPadding = PaddingValues(start = 16.dp, top = 14.dp, end = 16.dp, bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                ExtensionsPageHeader(
                    title = selectedGroup.name,
                    subtitle = "${selectedGroup.enabledCount}/${selectedGroup.items.size} ${VesselI18n.tr("home.active_count")} · ${selectedGroup.homeCount} ${VesselI18n.tr("extensions.home_label")}",
                    iconUrl = selectedGroup.iconUrl,
                    onBack = {
                        activeGroupName = null
                        groupPluginFilter = ""
                    },
                )
            }

            // Compact Repo Bulk Actions Bar at Top of Repo Detail Page
            item {
                Surface(shape = RoundedCornerShape(14.dp), color = palette.bgSurface) {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        val enableTarget = selectedGroup.enabledCount < selectedGroup.items.size
                        VesselOutlinedButton(
                            onClick = {
                                scope.launch {
                                    for (item in selectedGroup.items) {
                                        if (item.enabled != enableTarget) {
                                            repo.setPluginEnabled(item.manifest.id, enableTarget)
                                        }
                                    }
                                    repo.notify(
                                        if (enableTarget) VesselI18n.trf("extensions.enabled_group", "name" to selectedGroup.name)
                                        else VesselI18n.trf("extensions.disabled_group", "name" to selectedGroup.name),
                                    )
                                }
                            },
                            height = 32.dp,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                        ) {
                            Text(
                                text = if (enableTarget) VesselI18n.tr("extensions.enable_all") else VesselI18n.tr("extensions.disable_all"),
                                style = MaterialTheme.typography.labelSmall,
                            )
                        }

                        if (!isBuiltinGroup && hasHomeEligible) {
                            VesselOutlinedButton(
                                onClick = {
                                    val next = selectedHomeSet.toMutableSet()
                                    val showAll = selectedGroup.homeCount == 0
                                    for (item in selectedGroup.items) {
                                        if (showAll && item.enabled) next.add(item.manifest.id)
                                        else next.remove(item.manifest.id)
                                    }
                                    scope.launch {
                                        saveHomeSelection(next)
                                        repo.notify(
                                            if (showAll) VesselI18n.trf("extensions.pinned_home", "name" to selectedGroup.name)
                                            else VesselI18n.trf("extensions.cleared_home", "name" to selectedGroup.name),
                                        )
                                    }
                                },
                                height = 32.dp,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                            ) {
                                Icon(Icons.Default.Home, contentDescription = null, modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = if (selectedGroup.homeCount == 0) VesselI18n.tr("extensions.pin_home") else VesselI18n.tr("extensions.clear_home"),
                                    style = MaterialTheme.typography.labelSmall,
                                )
                            }
                        }

                        if (!isBuiltinGroup && groupUpdatesCount > 0) {
                            VesselButton(
                                enabled = !updatingAll,
                                height = 32.dp,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                onClick = {
                                    updatingAll = true
                                    scope.launch {
                                        var updatedCount = 0
                                        for (item in selectedGroup.items) {
                                            if (updateMap[item.manifest.id]?.updateAvailable == true) {
                                                runCatching { repo.updatePlugin(item.manifest.id) }
                                                    .onSuccess {
                                                        updatedCount++
                                                        updateMap = updateMap - item.manifest.id
                                                    }
                                            }
                                        }
                                        if (updatedCount > 0) {
                                            repo.notify(VesselI18n.trf("extensions.batch_updated_msg", "count" to updatedCount))
                                        }
                                        updatingAll = false
                                    }
                                },
                            ) {
                                Icon(Icons.Default.SystemUpdateAlt, contentDescription = null, modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    VesselI18n.trf("extensions.update_all", "count" to groupUpdatesCount),
                                    style = MaterialTheme.typography.labelSmall,
                                )
                            }
                        }

                        if (!isBuiltinGroup) {
                            val confirmingGroup = confirmRemoveGroup == selectedGroup.name
                            VesselTextButton(
                                onClick = {
                                    if (!confirmingGroup) {
                                        confirmRemoveGroup = selectedGroup.name
                                    } else {
                                        confirmRemoveGroup = null
                                        val ids = selectedGroup.items.map { it.manifest.id }.toSet()
                                        scope.launch {
                                            for (id in ids) {
                                                repo.uninstallPlugin(id)
                                            }
                                            if (prefs.home.selectedPlugins != null) {
                                                saveHomeSelection(selectedHomeSet - ids)
                                            }
                                            activeGroupName = null
                                            repo.notify(VesselI18n.trf("extensions.removed_group", "name" to selectedGroup.name))
                                        }
                                    }
                                },
                                height = 32.dp,
                                contentColor = palette.danger,
                            ) {
                                Icon(Icons.Default.Delete, contentDescription = null, tint = palette.danger, modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = if (confirmingGroup) VesselI18n.tr("common.confirm") else VesselI18n.tr("common.remove"),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.danger,
                                )
                            }
                        }
                    }
                }
            }

            if (selectedGroup.items.size > 6) {
                item {
                    VesselSearchField(
                        value = groupPluginFilter,
                        onValueChange = { groupPluginFilter = it },
                        placeholder = VesselI18n.tr("extensions.filter_installed"),
                        imeAction = ImeAction.Done,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            // Settings-Style List of Plugins inside this Repo (NO inline switches/buttons!)
            item {
                Surface(shape = RoundedCornerShape(14.dp), color = palette.bgSurface) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        visibleGroupPlugins.forEachIndexed { idx, plugin ->
                            if (idx > 0) {
                                HorizontalDivider(color = palette.border.copy(alpha = 0.35f))
                            }
                            val hasUpdate = updateMap[plugin.manifest.id]?.updateAvailable == true
                            val statusText = buildString {
                                append("v${plugin.manifest.version}")
                                append(" · ")
                                append(if (plugin.enabled) VesselI18n.tr("common.enabled") else VesselI18n.tr("common.disabled"))
                                plugin.lastHealthStatus?.let { st ->
                                    append(" · ")
                                    append(
                                        when (st) {
                                            "ok" -> "${plugin.lastLatencyMs ?: 0}ms"
                                            "timeout" -> "Timeout"
                                            else -> "Error"
                                        },
                                    )
                                }
                                if (hasUpdate) {
                                    append(" · ")
                                    append(VesselI18n.tr("common.update"))
                                }
                            }
                            SettingsStyleRow(
                                title = plugin.manifest.name,
                                subtitle = statusText,
                                leadingContent = {
                                    ExtensionLogoBox(
                                        iconUrl = plugin.manifest.icon,
                                        contentDescription = plugin.manifest.name,
                                        size = 38.dp,
                                        cornerRadius = 10.dp,
                                        statusColor = if (plugin.enabled) palette.success else palette.textMuted.copy(alpha = 0.45f),
                                    )
                                },
                                onClick = { activePluginId = plugin.manifest.id },
                            )
                        }
                    }
                }
            }
        }
    } else {
    // -------------------------------------------------------------------------
    // VIEW 1: EXTENSIONS HOME (Source Input + Store Entry + Settings-Style Repo List)
    // -------------------------------------------------------------------------
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.bgBase)
            .vesselTopSafeInset(),
        contentPadding = PaddingValues(start = 16.dp, top = 14.dp, end = 16.dp, bottom = 36.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            ExtensionsPageHeader(
                title = VesselI18n.tr("extensions.title"),
                onBack = onBack,
            )
        }

        // Quick Health Check & Export Plugin Pack row
        if (plugins.isNotEmpty()) {
            item {
                var checkingHealth by remember { mutableStateOf(false) }
                val clipboardMgr = androidx.compose.ui.platform.LocalClipboardManager.current
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    VesselOutlinedButton(
                        enabled = !checkingHealth,
                        onClick = {
                            checkingHealth = true
                            scope.launch {
                                runCatching { repo.checkPluginsHealth() }
                                    .onSuccess { reports ->
                                        val okCount = reports.count { it.ok }
                                        repo.notify("${VesselI18n.tr("extensions.health_check", "Health Check")}: $okCount/${reports.size} OK")
                                    }
                                    .onFailure { repo.notifyError(it, "Health check failed") }
                                checkingHealth = false
                            }
                        },
                    ) {
                        Text(
                            if (checkingHealth) VesselI18n.tr("common.loading") else VesselI18n.tr("extensions.health_check", "Health Check"),
                            style = MaterialTheme.typography.labelSmall,
                        )
                    }
                    VesselOutlinedButton(
                        onClick = {
                            scope.launch {
                                runCatching { repo.exportPluginPack() }
                                    .onSuccess { pack ->
                                        clipboardMgr.setText(androidx.compose.ui.text.AnnotatedString(pack))
                                        repo.notify(VesselI18n.tr("extensions.pack_exported", "Plugin pack copied to clipboard"))
                                    }
                                    .onFailure { repo.notifyError(it, "Export failed") }
                            }
                        },
                    ) {
                        Text(VesselI18n.tr("extensions.export_pack", "Export Pack"), style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }

        // Settings-Style Entry for Shortcode Store
        item {
            Surface(shape = RoundedCornerShape(14.dp), color = palette.bgSurface) {
                SettingsStyleRow(
                    title = VesselI18n.tr("store.title", "Shortcode Store"),
                    subtitle = VesselI18n.tr("store.subtitle", "Browse curated repositories and extensions"),
                    leadingContent = {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(palette.accent.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                Icons.Default.AutoAwesome,
                                contentDescription = null,
                                tint = palette.accent,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    },
                    onClick = {
                        showShortcodeStore = true
                        loadStoreEntries(force = true)
                    },
                )
            }
        }

        // Manual Source URL / Shortcode Input
        item {
            val inspectBtnFocus = rememberSafeFocusRequester()
            Surface(shape = RoundedCornerShape(14.dp), color = palette.bgSurface) {
                Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    VesselOutlinedTextField(
                        value = sourceInput,
                        onValueChange = { sourceInput = it },
                        placeholder = { Text(VesselI18n.tr("extensions.source_placeholder")) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusProperties { down = inspectBtnFocus.orDefault() }
                            .onPreviewKeyEvent { ev ->
                                if (ev.type == KeyEventType.KeyDown && ev.key == Key.DirectionDown) {
                                    if (inspectBtnFocus.isAttached) {
                                        runCatching { inspectBtnFocus.requester.requestFocus() }
                                    }
                                    true
                                } else {
                                    false
                                }
                            }
                            .vesselDpadInputEscape(isTextEmpty = sourceInput.isEmpty(), onSubmit = { inspectSource() }),
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        VesselButton(
                            onClick = { inspectSource() },
                            enabled = !resolving && !batchInstalling,
                            modifier = Modifier
                                .safeFocusRequester(inspectBtnFocus)
                                .vesselFocusBorder(RoundedCornerShape(10.dp)),
                        ) {
                            Text(VesselI18n.tr("extensions.resolve"))
                        }
                        VesselOutlinedButton(
                            onClick = {
                                phoneLinkReceiver?.close()
                                phoneLinkError = null
                                showPhoneLinkDialog = true
                                val copy = dev.falsis.vessel.util.PhoneLinkCopy(
                                    lang = VesselI18n.activeLocale.ifBlank { "en" },
                                    pageTitle = VesselI18n.tr("extensions.send_from_phone_title", "Send Plugin Link to Vessel TV"),
                                    heading = VesselI18n.tr("extensions.send_from_phone_title", "Send Plugin Link"),
                                    description = VesselI18n.tr("extensions.send_from_phone_desc", "Paste a configured plugin link, manifest URL, or shortcode below. It will open automatically on your TV."),
                                    placeholder = VesselI18n.tr("extensions.send_from_phone_placeholder", "https://... or shortcode"),
                                    submitLabel = VesselI18n.tr("extensions.send_from_phone_submit", "Send to TV"),
                                    invalidTitle = VesselI18n.tr("extensions.send_from_phone_invalid_title", "Invalid or empty link"),
                                    invalidBody = VesselI18n.tr("extensions.send_from_phone_invalid_body", "Please paste a valid plugin link or shortcode and try again."),
                                    sentTitle = VesselI18n.tr("extensions.send_from_phone_sent_title", "Sent to TV"),
                                    sentBody = VesselI18n.tr("extensions.send_from_phone_sent_body", "The plugin link was sent to your TV screen. You can close this page."),
                                    alreadySentTitle = VesselI18n.tr("extensions.send_from_phone_already_title", "Already Sent"),
                                    alreadySentBody = VesselI18n.tr("extensions.send_from_phone_already_body", "This one-time session is already complete."),
                                )
                                val started = dev.falsis.vessel.util.PhoneLinkReceiver.start(copy = copy) { received ->
                                    sourceInput = received
                                    showPhoneLinkDialog = false
                                    phoneLinkReceiver = null
                                    phoneLinkError = null
                                    inspectSource(received)
                                }
                                started
                                    .onSuccess { phoneLinkReceiver = it }
                                    .onFailure { phoneLinkError = it.message ?: it.toString() }
                            },
                            enabled = !resolving && !batchInstalling,
                            modifier = Modifier.vesselFocusBorder(RoundedCornerShape(10.dp)),
                        ) {
                            Icon(
                                imageVector = Icons.Default.QrCode2,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(VesselI18n.tr("extensions.send_from_phone", "Telefondan Gönder"))
                        }
                        if (resolving) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        }
                    }
                }
            }
        }

        // Resolved Repo / Single Plugin Preview Card
        resolved?.let { res ->
            item {
                Surface(shape = RoundedCornerShape(14.dp), color = palette.bgSurface) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        val repoObj = res.repo
                        val pkgManifest = res.manifest
                        if (repoObj != null) {
                            val q = repoFilter.trim().lowercase()
                            val filteredRepo = remember(repoObj.plugins, q) {
                                if (q.isEmpty()) {
                                    repoObj.plugins
                                } else {
                                    repoObj.plugins.filter {
                                        it.name.lowercase().contains(q) ||
                                            it.id.lowercase().contains(q) ||
                                            (it.description ?: "").lowercase().contains(q)
                                    }
                                }
                            }
                            val enabledTargets = filteredRepo.count {
                                val target = it.downloadUrl ?: it.sourcePath
                                !target.isNullOrBlank() && !(it.description ?: "").startsWith("[Disabled in repo]")
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f).padding(end = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    ExtensionLogoBox(iconUrl = repoObj.iconUrl, contentDescription = repoObj.name, size = 36.dp, cornerRadius = 8.dp)
                                    Column {
                                        Text(
                                            text = "${repoObj.name} (${repoObj.plugins.size})",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                        )
                                        Text(
                                            text = res.badge,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = palette.accent,
                                        )
                                    }
                                }
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    VesselButton(
                                        onClick = { installAllFromResolved(res, repoFilter) },
                                        enabled = !batchInstalling && enabledTargets > 0,
                                        height = 32.dp,
                                    ) {
                                        Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(14.dp))
                                        Spacer(Modifier.width(5.dp))
                                        Text(
                                            if (batchInstalling && batchProgress != null) {
                                                "${VesselI18n.tr("common.loading")} ($batchProgress)"
                                            } else {
                                                VesselI18n.tr("extensions.install_all")
                                            },
                                        )
                                    }
                                    VesselCompactIconButton(onClick = { resolved = null }, enabled = !batchInstalling, size = 30.dp) {
                                        Icon(Icons.Default.Close, contentDescription = VesselI18n.tr("common.close"), modifier = Modifier.size(16.dp))
                                    }
                                }
                            }

                            if (repoObj.plugins.size > 4) {
                                VesselSearchField(
                                    value = repoFilter,
                                    onValueChange = { repoFilter = it },
                                    placeholder = VesselI18n.tr("extensions.filter_repo"),
                                    imeAction = ImeAction.Done,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }

                            HorizontalDivider(color = palette.border.copy(alpha = 0.45f))

                            filteredRepo.forEach { entry ->
                                val installTarget = entry.downloadUrl ?: entry.sourcePath ?: res.resolvedUrl
                                val isInstalled = entry.id in installedIds
                                val isDisabledInRepo = (entry.description ?: "").startsWith("[Disabled in repo]")
                                val isBusy = batchInstalling || installingTarget == installTarget

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Row(
                                        modifier = Modifier.weight(1f).padding(end = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        ExtensionLogoBox(iconUrl = entry.iconUrl, contentDescription = entry.name, size = 32.dp, cornerRadius = 8.dp)
                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            ) {
                                                Text(
                                                    text = "${entry.name} v${entry.version}",
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = if (isDisabledInRepo) palette.textMuted else palette.textPrimary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                                if (isInstalled) {
                                                    Surface(
                                                        color = palette.success.copy(alpha = 0.16f),
                                                        shape = RoundedCornerShape(6.dp),
                                                    ) {
                                                        Text(
                                                            text = VesselI18n.tr("extensions.installed_badge", "Installed"),
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = palette.success,
                                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                                        )
                                                    }
                                                }
                                            }
                                            entry.description?.let {
                                                Text(
                                                    text = it,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = palette.textMuted,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                        }
                                    }
                                    VesselButton(
                                        enabled = !isBusy,
                                        height = 31.dp,
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                        onClick = {
                                            scope.launch {
                                                installingTarget = installTarget
                                                val repoLabel = repoObj.name.ifBlank { repoObj.id }
                                                runCatching { repo.installSource(installTarget, repoLabel) }
                                                    .onSuccess { repo.notify(VesselI18n.trf("extensions.installed_msg", "name" to entry.name)) }
                                                    .onFailure { repo.notifyError(it, VesselI18n.tr("extensions.install_failed")) }
                                                installingTarget = null
                                            }
                                        },
                                    ) {
                                        Text(
                                            when {
                                                installingTarget == installTarget -> batchProgress ?: "..."
                                                updateMap[entry.id]?.updateAvailable == true -> VesselI18n.tr("common.update")
                                                isInstalled -> VesselI18n.tr("common.reinstall")
                                                else -> VesselI18n.tr("extensions.install_now")
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                        )
                                    }
                                }
                            }
                        } else if (pkgManifest != null) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                    Text("${pkgManifest.name} v${pkgManifest.version} (${res.badge})", fontWeight = FontWeight.Bold)
                                    pkgManifest.description?.let {
                                        Text(it, style = MaterialTheme.typography.bodySmall, color = palette.textMuted)
                                    }
                                }
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    VesselButton(
                                        enabled = !batchInstalling && installingTarget == null,
                                        height = 32.dp,
                                        onClick = {
                                            scope.launch {
                                                installingTarget = sourceInput.trim()
                                                runCatching { repo.installSource(sourceInput.trim(), null) }
                                                    .onSuccess {
                                                        repo.notify(VesselI18n.trf("extensions.installed_msg", "name" to pkgManifest.name))
                                                        resolved = null
                                                    }
                                                    .onFailure { repo.notifyError(it, VesselI18n.tr("extensions.install_failed")) }
                                                installingTarget = null
                                            }
                                        },
                                    ) {
                                        Text(VesselI18n.tr("extensions.install_now"))
                                    }
                                    VesselCompactIconButton(onClick = { resolved = null }, size = 30.dp) {
                                        Icon(Icons.Default.Close, contentDescription = VesselI18n.tr("common.close"), modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Installed Plugins Toolbar (Search + Check Updates Icon + Home Counter)
        if (plugins.isNotEmpty()) {
            item {
                val checkUpdatesFocus = rememberSafeFocusRequester()
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        VesselSearchField(
                            value = installedFilter,
                            onValueChange = { installedFilter = it },
                            placeholder = VesselI18n.tr("extensions.filter_installed"),
                            imeAction = ImeAction.Done,
                            modifier = Modifier
                                .weight(1f)
                                .focusProperties { right = checkUpdatesFocus.orDefault() },
                        )
                        VesselCompactIconButton(
                            onClick = {
                                if (!checkingUpdates && !updatingAll) {
                                    runCheckUpdates(silent = false)
                                }
                            },
                            size = 38.dp,
                            containerColor = palette.bgSurface,
                            borderColor = palette.border.copy(alpha = 0.65f),
                            modifier = Modifier
                                .safeFocusRequester(checkUpdatesFocus)
                                .vesselFocusBorder(RoundedCornerShape(10.dp)),
                        ) {
                            if (checkingUpdates) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            } else {
                                Icon(
                                    Icons.Default.Refresh,
                                    contentDescription = VesselI18n.tr("extensions.check_updates"),
                                    tint = palette.textPrimary,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                        Surface(
                            color = palette.accent.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(10.dp),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(Icons.Default.Home, contentDescription = null, tint = palette.accent, modifier = Modifier.size(15.dp))
                                Text(
                                    text = "${selectedHomeSet.size}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = palette.accent,
                                )
                            }
                        }
                    }

                    if (availableUpdateCount > 0) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            VesselButton(
                                onClick = {
                                    if (!updatingAll) {
                                        updatingAll = true
                                        scope.launch {
                                            runCatching { repo.updateAllPlugins() }
                                                .onSuccess { res ->
                                                    if (res.updated.isNotEmpty()) {
                                                        repo.notify(VesselI18n.trf("extensions.batch_updated_msg", "count" to res.updated.size))
                                                    }
                                                    runCheckUpdates(silent = true)
                                                }
                                                .onFailure { repo.notifyError(it, VesselI18n.tr("extensions.update_failed")) }
                                            updatingAll = false
                                        }
                                    }
                                },
                                enabled = !updatingAll && !checkingUpdates,
                                height = 32.dp,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                            ) {
                                if (updatingAll) {
                                    CircularProgressIndicator(modifier = Modifier.size(13.dp), strokeWidth = 2.dp)
                                } else {
                                    Icon(Icons.Default.SystemUpdateAlt, contentDescription = null, modifier = Modifier.size(14.dp))
                                }
                                Spacer(Modifier.width(5.dp))
                                Text(
                                    text = VesselI18n.trf("extensions.update_all", "count" to availableUpdateCount),
                                    style = MaterialTheme.typography.labelSmall,
                                )
                            }
                        }
                    }
                }
            }
        }

        // Empty state
        if (plugins.isEmpty()) {
            item {
                Surface(shape = RoundedCornerShape(14.dp), color = palette.bgSurface) {
                    Text(
                        text = VesselI18n.tr("common.empty", "No plugins installed yet."),
                        color = palette.textMuted,
                        modifier = Modifier.fillMaxWidth().padding(18.dp),
                    )
                }
            }
        }

        // Instant Global Search Results when typing in filter (Settings-style rows, tap opens Plugin Detail)
        val trimmedFilter = installedFilter.trim().lowercase()
        if (trimmedFilter.isNotEmpty()) {
            val flatSearchHits = plugins.filter { p ->
                p.manifest.name.lowercase().contains(trimmedFilter) ||
                    p.manifest.id.lowercase().contains(trimmedFilter) ||
                    resolveGroupName(p).lowercase().contains(trimmedFilter)
            }
            item {
                Surface(shape = RoundedCornerShape(14.dp), color = palette.bgSurface) {
                    if (flatSearchHits.isEmpty()) {
                        Text(
                            text = VesselI18n.tr("common.empty"),
                            color = palette.textMuted,
                            modifier = Modifier.fillMaxWidth().padding(18.dp),
                        )
                    } else {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            flatSearchHits.forEachIndexed { idx, plugin ->
                                if (idx > 0) {
                                    HorizontalDivider(color = palette.border.copy(alpha = 0.35f))
                                }
                                SettingsStyleRow(
                                    title = plugin.manifest.name,
                                    subtitle = buildString {
                                        append("v${plugin.manifest.version} · ${resolveGroupName(plugin)} · ")
                                        append(if (plugin.enabled) VesselI18n.tr("common.enabled") else VesselI18n.tr("common.disabled"))
                                        plugin.lastHealthStatus?.let { st ->
                                            append(" · ")
                                            append(
                                                when (st) {
                                                    "ok" -> "${plugin.lastLatencyMs ?: 0}ms"
                                                    "timeout" -> "Timeout"
                                                    else -> "Error"
                                                },
                                            )
                                        }
                                    },
                                    leadingContent = {
                                        ExtensionLogoBox(
                                            iconUrl = plugin.manifest.icon,
                                            contentDescription = plugin.manifest.name,
                                            size = 38.dp,
                                            cornerRadius = 10.dp,
                                            statusColor = if (plugin.enabled) palette.success else palette.textMuted.copy(alpha = 0.45f),
                                        )
                                    },
                                    onClick = { activePluginId = plugin.manifest.id },
                                )
                            }
                        }
                    }
                }
            }
        } else if (groupedPlugins.isNotEmpty()) {
            // Settings-Style Grouped Repositories List (clean rows, NO inline action buttons!)
            item {
                Surface(shape = RoundedCornerShape(14.dp), color = palette.bgSurface) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        groupedPlugins.forEachIndexed { idx, group ->
                            if (idx > 0) {
                                HorizontalDivider(color = palette.border.copy(alpha = 0.35f))
                            }
                            SettingsStyleRow(
                                title = group.name,
                                subtitle = "${group.enabledCount}/${group.items.size} ${VesselI18n.tr("home.active_count")} · ${group.homeCount} ${VesselI18n.tr("extensions.home_label")}",
                                leadingContent = {
                                    ExtensionLogoBox(
                                        iconUrl = group.iconUrl,
                                        contentDescription = group.name,
                                        size = 38.dp,
                                        cornerRadius = 10.dp,
                                    )
                                },
                                onClick = {
                                    activeGroupName = group.name
                                    groupPluginFilter = ""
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

    if (showPhoneLinkDialog) {
        val activeReceiver = phoneLinkReceiver
        AlertDialog(
            onDismissRequest = {
                showPhoneLinkDialog = false
                phoneLinkReceiver?.close()
                phoneLinkReceiver = null
                phoneLinkError = null
            },
            title = {
                Text(
                    text = VesselI18n.tr("extensions.send_from_phone_title", "Send Plugin Link to Vessel TV"),
                    fontWeight = FontWeight.Bold,
                )
            },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    val errText = phoneLinkError
                    when {
                        errText != null -> {
                            Text(
                                text = errText,
                                color = palette.danger,
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                        activeReceiver != null -> {
                            val qrBitmap by androidx.compose.runtime.produceState<android.graphics.Bitmap?>(
                                initialValue = null,
                                key1 = activeReceiver.url,
                            ) {
                                value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                                    runCatching {
                                        dev.falsis.vessel.util.PhoneLinkReceiver.renderQrBitmap(activeReceiver.url, 480)
                                    }.getOrNull()
                                }
                            }
                            val bmp = qrBitmap
                            if (bmp != null) {
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = Color.White,
                                ) {
                                    androidx.compose.foundation.Image(
                                        bitmap = bmp.asImageBitmap(),
                                        contentDescription = "QR",
                                        modifier = Modifier
                                            .padding(12.dp)
                                            .size(210.dp),
                                    )
                                }
                            } else {
                                CircularProgressIndicator(modifier = Modifier.size(28.dp))
                            }
                            Text(
                                text = VesselI18n.tr(
                                    "extensions.send_from_phone_desc",
                                    "Scan the QR code with your phone camera, paste the plugin link, and send it. It will open here automatically.",
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textMuted,
                            )
                            Text(
                                text = activeReceiver.url,
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.accent,
                            )
                        }
                        else -> {
                            CircularProgressIndicator(modifier = Modifier.size(28.dp))
                        }
                    }
                }
            },
            confirmButton = {
                VesselTextButton(
                    onClick = {
                        showPhoneLinkDialog = false
                        phoneLinkReceiver?.close()
                        phoneLinkReceiver = null
                        phoneLinkError = null
                    },
                ) {
                    Text(VesselI18n.tr("common.close"))
                }
            },
        )
    }
}

@Composable
private fun InlinePluginSettingsSection(
    manifest: PluginManifest,
    repo: VesselRepository,
) {
    val palette = LocalVesselPalette.current
    val scope = rememberSafeCoroutineScope(repo)
    var loading by remember(manifest.id) { mutableStateOf(true) }
    var saving by remember(manifest.id) { mutableStateOf(false) }
    val values = remember(manifest.id) { mutableStateMapOf<String, JsonElement>() }

    LaunchedEffect(manifest.id) {
        loading = true
        runCatching { repo.getPluginSettingsMap(manifest.id) }
            .onSuccess { loaded ->
                values.clear()
                values.putAll(loaded)
                for (field in manifest.settingsSchema) {
                    if (field.key !in values && field.default != null) {
                        values[field.key] = field.default
                    }
                }
            }
        loading = false
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            text = VesselI18n.tr("extensions.settings"),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = palette.textPrimary,
        )
        if (loading) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                Text(VesselI18n.tr("common.loading"), style = MaterialTheme.typography.bodySmall, color = palette.textMuted)
            }
        } else {
            for (field in manifest.settingsSchema) {
                val curVal = values[field.key]
                when (field.type) {
                    "toggle" -> {
                        val checked = curVal?.jsonPrimitive?.booleanOrNull ?: false
                        VesselSwitchRow(
                            title = field.label,
                            checked = checked,
                            onCheckedChange = { values[field.key] = JsonPrimitive(it) },
                        )
                    }
                    "select" -> {
                        val strVal = curVal?.jsonPrimitive?.contentOrNull.orEmpty()
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = field.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.textMuted,
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                field.options.forEach { opt ->
                                    VesselFilterChip(
                                        selected = strVal == opt.value,
                                        onClick = { values[field.key] = JsonPrimitive(opt.value) },
                                        label = opt.label,
                                    )
                                }
                            }
                        }
                    }
                    "secret" -> {
                        val strVal = curVal?.jsonPrimitive?.contentOrNull.orEmpty()
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = field.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.textMuted,
                            )
                            VesselOutlinedTextField(
                                value = strVal,
                                onValueChange = { values[field.key] = JsonPrimitive(it) },
                                placeholder = field.placeholder?.takeIf { it.isNotBlank() }?.let { ph -> { Text(ph) } },
                                singleLine = true,
                                visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                    else -> {
                        val strVal = curVal?.jsonPrimitive?.contentOrNull.orEmpty()
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = field.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.textMuted,
                            )
                            VesselOutlinedTextField(
                                value = strVal,
                                onValueChange = { values[field.key] = JsonPrimitive(it) },
                                placeholder = field.placeholder?.takeIf { it.isNotBlank() }?.let { ph -> { Text(ph) } },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                VesselButton(
                    enabled = !loading && !saving,
                    onClick = {
                        saving = true
                        scope.launch {
                            runCatching { repo.setPluginSettingsMap(manifest.id, values.toMap()) }
                                .onSuccess { repo.notify(VesselI18n.tr("common.save")) }
                                .onFailure { repo.notifyError(it, VesselI18n.tr("common.error")) }
                            saving = false
                        }
                    },
                ) {
                    Text(VesselI18n.tr("common.save"))
                }
            }
        }
    }
}
