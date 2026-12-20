package dev.falsis.vessel.tv.ui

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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.compose.material3.Icon
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import dev.falsis.vessel.data.PluginListEntry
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

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun TvExtensionsScreen(
    repo: VesselRepository,
) {
    val scope = rememberCoroutineScope()
    val palette = LocalVesselPalette.current
    val plugins by repo.plugins.collectAsState()

    var activeTab by remember { mutableStateOf("installed") } // installed | store
    var updatingAll by remember { mutableStateOf(false) }
    var showLanSetup by remember { mutableStateOf(false) }
    var showAddSourceDialog by remember { mutableStateOf(false) }
    var lanUrl by remember { mutableStateOf<String?>(null) }
    var lanLogs by remember { mutableStateOf<List<String>>(emptyList()) }

    // Store state
    var storeEntries by remember { mutableStateOf<List<ShortcodeStoreEntry>>(emptyList()) }
    var storeLoading by remember { mutableStateOf(false) }
    var inspectingRepo by remember { mutableStateOf<ResolvedSource?>(null) }
    var inspectingTitle by remember { mutableStateOf("") }

    // Plugin settings modal target
    var settingsTarget by remember { mutableStateOf<PluginListEntry?>(null) }

    // Repo group collapse map
    val collapsedGroups = remember { mutableStateMapOf<String, Boolean>() }

    val lanServer = remember { TvLanSetupServer(repo = repo) }
    DisposableEffect(Unit) { onDispose { lanServer.stop() } }

    LaunchedEffect(showLanSetup) {
        if (showLanSetup) {
            lanUrl = lanServer.start { msg -> lanLogs = (listOf(msg) + lanLogs).take(6) }
        } else {
            lanServer.stop()
        }
    }

    LaunchedEffect(activeTab) {
        if (activeTab == "store" && storeEntries.isEmpty()) {
            storeLoading = true
            runCatching { repo.listShortcodeStore() }
                .onSuccess { storeEntries = it }
                .onFailure { repo.notifyError(it, "Eklenti mağazası yüklenemedi") }
            storeLoading = false
        }
    }

    // Group installed plugins by repository
    val groupedPlugins = remember(plugins, storeEntries) {
        val storeNameById = storeEntries.associate { it.primaryShortcode to it.name }
        plugins.groupBy { p ->
            when {
                p.sourceType == "builtin" -> "Yerleşik"
                !p.repoId.isNullOrBlank() -> storeNameById[p.repoId] ?: p.repoId!!
                else -> "Bağımsız Eklentiler"
            }
        }.entries.sortedBy { it.key }.map { it.key to it.value.sortedBy { p -> p.manifest.name } }
    }

    if (showLanSetup) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF0A0C12))
                .padding(horizontal = 36.dp, vertical = 24.dp),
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
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = VesselI18n.tr("nav.extensions", "Eklentiler"),
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                )
                TvFilterChip(
                    label = "${VesselI18n.tr("extensions.installed", "Kurulu")} (${plugins.size})",
                    icon = Icons.Default.Extension,
                    selected = activeTab == "installed",
                    onClick = { activeTab = "installed" },
                )
                TvFilterChip(
                    label = VesselI18n.tr("store.title", "Eklenti Mağazası"),
                    icon = Icons.Default.Storefront,
                    selected = activeTab == "store",
                    onClick = { activeTab = "store" },
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TvPrimaryButton(
                    label = "Kod / URL Ekle",
                    icon = Icons.Default.Add,
                    onClick = { showAddSourceDialog = true },
                )
                TvSecondaryButton(
                    label = "QR Kurulum",
                    icon = Icons.Default.QrCode2,
                    onClick = { showLanSetup = true },
                )
                TvSecondaryButton(
                    label = if (updatingAll) "Güncelleniyor…" else "Tümünü Güncelle",
                    icon = Icons.Default.Refresh,
                    onClick = {
                        if (!updatingAll) {
                            scope.launch {
                                updatingAll = true
                                runCatching { repo.updateAllPlugins() }
                                    .onSuccess { repo.notify("Eklentiler güncellendi") }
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
                            text = "Henüz eklenti kurulmadı. Eklenti Mağazası'ndan veya QR ile depo ekleyebilirsiniz.",
                            fontSize = 14.sp,
                            color = Color.White.copy(alpha = 0.7f),
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            TvPrimaryButton(label = "Eklenti Mağazasını Aç", icon = Icons.Default.Storefront, onClick = { activeTab = "store" })
                            TvSecondaryButton(label = "QR Kurulum", icon = Icons.Default.QrCode2, onClick = { showLanSetup = true })
                        }
                    }
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 28.dp),
                ) {
                    groupedPlugins.forEach { (groupName, groupList) ->
                        val collapsed = collapsedGroups[groupName] == true
                        val enabledCount = groupList.count { it.enabled }

                        // Mobile-style Collapsible Repo Group Card with Repo Icon + Batch Toggle + Count Badge
                        item(key = "grp:$groupName") {
                            val groupIcon = groupList.firstNotNullOfOrNull { it.repoIconUrl?.takeIf { u -> u.isNotBlank() } }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                TvFocusableSurface(
                                    onClick = { collapsedGroups[groupName] = !collapsed },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(12.dp),
                                    containerColor = Color(0xFF171C2B),
                                    focusedContainerColor = Color(0xFF232B42),
                                    contentColor = Color.White,
                                    focusedContentColor = Color.White,
                                    borderColor = palette.accent.copy(alpha = 0.35f),
                                    focusedBorderColor = Color.White,
                                    focusedScale = 1.01f,
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(34.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(palette.accent.copy(alpha = 0.16f)),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            if (!groupIcon.isNullOrBlank()) {
                                                AsyncImage(
                                                    model = groupIcon,
                                                    contentDescription = groupName,
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier.fillMaxSize(),
                                                )
                                            } else {
                                                Icon(
                                                    imageVector = Icons.Default.Storefront,
                                                    contentDescription = null,
                                                    tint = palette.accent,
                                                    modifier = Modifier.size(18.dp),
                                                )
                                            }
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(text = groupName, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color.White)
                                            Text(
                                                text = "$enabledCount / ${groupList.size} eklenti aktif",
                                                fontSize = 11.sp,
                                                color = Color.White.copy(alpha = 0.62f),
                                            )
                                        }
                                        Icon(
                                            imageVector = if (collapsed) Icons.Default.ExpandMore else Icons.Default.ExpandLess,
                                            contentDescription = null,
                                            tint = Color.White.copy(alpha = 0.8f),
                                            modifier = Modifier.size(20.dp),
                                        )
                                    }
                                }
                                TvSecondaryButton(
                                    label = if (enabledCount == groupList.size) "Hepsini Kapat" else "Hepsini Aç",
                                    onClick = {
                                        val nextState = enabledCount != groupList.size
                                        scope.launch {
                                            groupList.forEach { p ->
                                                runCatching { repo.setPluginEnabled(p.manifest.id, nextState) }
                                            }
                                        }
                                    },
                                )
                            }
                        }

                        if (!collapsed) {
                            items(groupList, key = { it.manifest.id }) { plugin ->
                                Box(modifier = Modifier.padding(start = 16.dp)) {
                                    TvCompactPluginRow(
                                        plugin = plugin,
                                        onToggle = { enabled ->
                                            scope.launch { runCatching { repo.setPluginEnabled(plugin.manifest.id, enabled) } }
                                        },
                                        onSettings = if (plugin.manifest.settingsSchema.isNotEmpty()) {
                                            { settingsTarget = plugin }
                                        } else null,
                                        onUpdate = {
                                            scope.launch {
                                                runCatching { repo.updatePlugin(plugin.manifest.id) }
                                                    .onSuccess { repo.notify("${plugin.manifest.name} güncellendi") }
                                                    .onFailure { repo.notifyError(it, "Güncelleme başarısız") }
                                            }
                                        },
                                        onDelete = {
                                            scope.launch { runCatching { repo.uninstallPlugin(plugin.manifest.id) } }
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        } else {
            // Extension Store Tab
            if (storeLoading) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = palette.accent, modifier = Modifier.size(30.dp))
                }
            } else if (storeEntries.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Mağaza deposu bulunamadı", fontSize = 14.sp, color = Color.White.copy(alpha = 0.65f))
                        TvSecondaryButton(
                            label = "Yenile",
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
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 28.dp),
                ) {
                    items(storeEntries, key = { it.primaryShortcode + it.resolvedUrl }) { entry ->
                        Surface(
                            color = Color(0xFF141824),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.10f)),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(Color.White.copy(alpha = 0.08f)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (!entry.iconUrl.isNullOrBlank()) {
                                        AsyncImage(
                                            model = entry.iconUrl,
                                            contentDescription = entry.name,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize(),
                                        )
                                    } else {
                                        Icon(Icons.Default.Storefront, contentDescription = null, tint = palette.accent, modifier = Modifier.size(22.dp))
                                    }
                                }
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Text(entry.name, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color.White)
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
                                        Text(desc, fontSize = 12.sp, color = Color.White.copy(alpha = 0.72f), maxLines = 2, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                                TvPrimaryButton(
                                    label = "İncele & Kur",
                                    icon = Icons.Default.Download,
                                    onClick = {
                                        scope.launch {
                                            repo.notify("${entry.name} açılıyor…")
                                            runCatching { repo.resolveSource(entry.resolvedUrl) }
                                                .onSuccess { res ->
                                                    inspectingTitle = entry.name
                                                    inspectingRepo = res
                                                }
                                                .onFailure { repo.notifyError(it, "Depo açılamadı") }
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

    // Add by Shortcode / URL Modal (focus-trapped!)
    if (showAddSourceDialog) {
        TvAddSourceModal(
            repo = repo,
            onResolved = { title, res ->
                showAddSourceDialog = false
                inspectingTitle = title
                inspectingRepo = res
            },
            onDismiss = { showAddSourceDialog = false },
        )
    }

    // Inspect Repository & Install Plugins Modal (focus-trapped!)
    inspectingRepo?.let { resolved ->
        TvInspectRepoModal(
            repo = repo,
            title = inspectingTitle,
            resolved = resolved,
            installedIds = plugins.map { it.manifest.id }.toSet(),
            onDismiss = { inspectingRepo = null },
        )
    }

    // Dynamic Plugin Settings Modal (focus-trapped!)
    settingsTarget?.let { plug ->
        TvPluginSettingsModal(
            repo = repo,
            plugin = plug,
            onDismiss = { settingsTarget = null },
        )
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun TvCompactPluginRow(
    plugin: PluginListEntry,
    onToggle: (Boolean) -> Unit,
    onSettings: (() -> Unit)?,
    onUpdate: () -> Unit,
    onDelete: () -> Unit,
) {
    val palette = LocalVesselPalette.current
    Surface(
        color = Color(0xFF141824),
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.08f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = Icons.Default.Extension,
                contentDescription = null,
                tint = if (plugin.enabled) palette.accent else Color.White.copy(alpha = 0.30f),
                modifier = Modifier.size(20.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = plugin.manifest.name,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (plugin.enabled) Color.White else Color.White.copy(alpha = 0.55f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "v${plugin.manifest.version} · ${plugin.manifest.id}",
                    fontSize = 10.sp,
                    color = Color.White.copy(alpha = 0.54f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            TvFilterChip(
                label = if (plugin.enabled) "Açık" else "Kapalı",
                selected = plugin.enabled,
                onClick = { onToggle(!plugin.enabled) },
            )
            if (onSettings != null) {
                TvSecondaryButton(label = "Ayarlar", icon = Icons.Default.Settings, onClick = onSettings)
            }
            TvSecondaryButton(label = "", icon = Icons.Default.Refresh, onClick = onUpdate)
            TvSecondaryButton(label = "", icon = Icons.Default.Delete, onClick = onDelete)
        }
    }
}

@Composable
private fun TvAddSourceModal(
    repo: VesselRepository,
    onResolved: (String, ResolvedSource) -> Unit,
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
        Text("Depo veya Eklenti Ekle", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Color.White)
        Text(
            text = "Kısa kod (örn. anthology), GitHub repo veya manifest URL'si girin.",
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
                label = if (busy) "Kontrol ediliyor…" else "İncele & Kur",
                onClick = {
                    val raw = input.trim()
                    if (raw.isEmpty() || busy) return@TvPrimaryButton
                    busy = true
                    scope.launch {
                        runCatching { repo.resolveSource(raw) }
                            .onSuccess { res ->
                                if (res.repo != null) {
                                    onResolved(res.repo!!.name, res)
                                } else {
                                    runCatching { repo.installSource(raw) }
                                        .onSuccess {
                                            repo.notify("Eklenti kuruldu: ${it.pluginId}")
                                            onDismiss()
                                        }
                                        .onFailure { repo.notifyError(it, "Kurulum başarısız") }
                                }
                            }
                            .onFailure { repo.notifyError(it, "Kaynak çözümlenemedi") }
                        busy = false
                    }
                },
            )
            TvSecondaryButton(label = "Kapat", onClick = onDismiss)
        }
    }
}

@Composable
private fun TvInspectRepoModal(
    repo: VesselRepository,
    title: String,
    resolved: ResolvedSource,
    installedIds: Set<String>,
    onDismiss: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val repoIndex = resolved.repo
    val entries = repoIndex?.plugins.orEmpty()
    var installingAll by remember { mutableStateOf(false) }
    var progressText by remember { mutableStateOf<String?>(null) }
    val firstFocus = remember { FocusRequester() }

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
            Column(modifier = Modifier.weight(1f)) {
                Text(title.ifBlank { repoIndex?.name ?: "Depo" }, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Color.White)
                Text("${entries.size} eklenti", fontSize = 12.sp, color = Color.White.copy(alpha = 0.65f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TvPrimaryButton(
                    label = if (installingAll) (progressText ?: "Kuruluyor…") else "Tümünü Kur",
                    icon = Icons.Default.Download,
                    modifier = Modifier.focusRequester(firstFocus),
                    onClick = {
                        if (installingAll || repoIndex == null) return@TvPrimaryButton
                        installingAll = true
                        scope.launch {
                            var ok = 0
                            entries.forEachIndexed { i, p ->
                                progressText = "${i + 1}/${entries.size}"
                                val src = p.sourcePath ?: return@forEachIndexed
                                runCatching { repo.installSource(src, repoId = repoIndex.id) }
                                    .onSuccess { ok++ }
                            }
                            repo.notify("$ok eklenti kuruldu")
                            installingAll = false
                            progressText = null
                        }
                    },
                )
                TvSecondaryButton(label = "Kapat", icon = Icons.Default.Close, onClick = onDismiss)
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxWidth().heightIn(max = 290.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            items(entries, key = { it.id }) { item ->
                val isInstalled = item.id in installedIds
                Surface(
                    color = Color.White.copy(alpha = 0.06f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(item.name, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("v${item.version} · ${item.id}", fontSize = 10.sp, color = Color.White.copy(alpha = 0.56f), maxLines = 1)
                        }
                        if (isInstalled) {
                            TvFilterChip(label = "Kurulu", icon = Icons.Default.Check, selected = true, onClick = {})
                        } else {
                            TvSecondaryButton(
                                label = "Kur",
                                icon = Icons.Default.Download,
                                onClick = {
                                    val src = item.sourcePath ?: return@TvSecondaryButton
                                    scope.launch {
                                        runCatching { repo.installSource(src, repoId = repoIndex?.id) }
                                            .onSuccess { repo.notify("${item.name} kuruldu") }
                                            .onFailure { repo.notifyError(it, "Kurulamadı") }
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
private fun TvPluginSettingsModal(
    repo: VesselRepository,
    plugin: PluginListEntry,
    onDismiss: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val palette = LocalVesselPalette.current
    val values = remember { mutableStateMapOf<String, JsonElement>() }
    var loading by remember { mutableStateOf(true) }
    val firstFocus = remember { FocusRequester() }

    LaunchedEffect(plugin.manifest.id) {
        loading = true
        runCatching { repo.getPluginSettingsMap(plugin.manifest.id) }
            .onSuccess { loaded ->
                values.clear()
                values.putAll(loaded)
                plugin.manifest.settingsSchema.forEach { f ->
                    val def = f.default
                    if (f.key !in values && def != null) values[f.key] = def
                }
            }
        loading = false
        delay(60)
        runCatching { firstFocus.requestFocus() }
    }

    TvModalDialog(onDismissRequest = onDismiss, maxWidth = 560.dp) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("${plugin.manifest.name} Ayarları", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color.White)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TvPrimaryButton(
                    label = "Kaydet",
                    icon = Icons.Default.Check,
                    modifier = Modifier.focusRequester(firstFocus),
                    onClick = {
                        scope.launch {
                            runCatching { repo.setPluginSettingsMap(plugin.manifest.id, values.toMap()) }
                                .onSuccess {
                                    repo.notify("Eklenti ayarları kaydedildi")
                                    onDismiss()
                                }
                                .onFailure { repo.notifyError(it, "Kaydedilemedi") }
                        }
                    },
                )
                TvSecondaryButton(label = "Kapat", onClick = onDismiss)
            }
        }

        if (loading) {
            Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = palette.accent, modifier = Modifier.size(26.dp))
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxWidth().heightIn(max = 290.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(plugin.manifest.settingsSchema, key = { it.key }) { field ->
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
                        val txt = curEl?.jsonPrimitive?.contentOrNull.orEmpty()
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(field.label, fontSize = 12.sp, color = Color.White.copy(alpha = 0.8f))
                            OutlinedTextField(
                                value = txt,
                                onValueChange = { values[field.key] = JsonPrimitive(it) },
                                singleLine = true,
                                placeholder = {
                                    Text(field.placeholder.orEmpty(), fontSize = 11.sp, color = Color.White.copy(alpha = 0.4f))
                                },
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedTextColor = Color.White,
                                    unfocusedTextColor = Color.White,
                                    focusedBorderColor = palette.accent,
                                    unfocusedBorderColor = Color.White.copy(alpha = 0.2f),
                                ),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
            }
        }
    }
}
