package dev.falsis.vessel.tv.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.ExperimentalTvMaterial3Api
import dev.falsis.vessel.data.CloudSyncStatus
import dev.falsis.vessel.data.PluginListEntry
import dev.falsis.vessel.data.VesselCloudPairingPrompt
import dev.falsis.vessel.data.VesselRepository
import dev.falsis.vessel.tv.lan.TvLanSetupServer
import dev.falsis.vessel.ui.i18n.VesselI18n
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class TvOnboardingMode {
    CHOICE,
    CLOUD_PAIRING,
    LAN_SETUP,
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun TvOnboardingScreen(
    repo: VesselRepository,
    onComplete: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val scheme = MaterialTheme.colorScheme
    var mode by remember { mutableStateOf(TvOnboardingMode.CHOICE) }
    var pairingPrompt by remember { mutableStateOf<VesselCloudPairingPrompt?>(null) }
    var pairingStatus by remember { mutableStateOf<String?>(null) }
    var lanUrl by remember { mutableStateOf<String?>(null) }
    var lanLogs by remember { mutableStateOf<List<String>>(emptyList()) }

    val lanServer = remember { TvLanSetupServer(repo = repo) }

    DisposableEffect(Unit) {
        onDispose { lanServer.stop() }
    }

    LaunchedEffect(mode) {
        if (mode == TvOnboardingMode.LAN_SETUP) {
            lanUrl = lanServer.start { msg -> lanLogs = (listOf(msg) + lanLogs).take(6) }
        } else {
            lanServer.stop()
        }
        if (mode == TvOnboardingMode.CLOUD_PAIRING) {
            pairingStatus = VesselI18n.tr("cloud.generatingPin", "Generating pairing code...")
            val prompt = runCatching { repo.vesselCloudStartPairing() }.getOrElse { err ->
                pairingStatus = err.message ?: "Pairing failed"
                null
            }
            pairingPrompt = prompt
            if (prompt != null) {
                pairingStatus = VesselI18n.tr("cloud.waitingApproval", "Waiting for approval from your phone or PC...")
                while (mode == TvOnboardingMode.CLOUD_PAIRING) {
                    delay(3000L)
                    val res = runCatching { repo.vesselCloudPollPairing(prompt.pin) }.getOrNull()
                    if (res != null) {
                        pairingStatus = VesselI18n.tr("cloud.pairedSuccess", "Connected & synced!")
                        delay(800L)
                        onComplete()
                        break
                    }
                }
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0A0C12))
            .padding(horizontal = 64.dp, vertical = 48.dp),
    ) {
        when (mode) {
            TvOnboardingMode.CHOICE -> {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.Start,
                ) {
                    Text(
                        text = "Vessel TV",
                        style = MaterialTheme.typography.displaySmall,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = VesselI18n.tr(
                            "tv.onboardingSubtitle",
                            "Set up plugins, IPTV, and your library without typing long URLs on a remote.",
                        ),
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White.copy(alpha = 0.72f),
                    )
                    Spacer(modifier = Modifier.height(36.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(20.dp),
                    ) {
                        TvOnboardingOptionCard(
                            title = VesselI18n.tr("tv.onboardingCloudTitle", "Vessel Cloud Sync"),
                            description = VesselI18n.tr(
                                "tv.onboardingCloudDesc",
                                "Pair with a 6-digit PIN or QR code from Vessel Mobile/Desktop to restore everything.",
                            ),
                            icon = Icons.Rounded.CloudSync,
                            modifier = Modifier.weight(1f),
                            onClick = { mode = TvOnboardingMode.CLOUD_PAIRING },
                        )
                        TvOnboardingOptionCard(
                            title = VesselI18n.tr("tv.onboardingLanTitle", "Setup from Phone / PC"),
                            description = VesselI18n.tr(
                                "tv.onboardingLanDesc",
                                "Scan a QR code on your local Wi-Fi to paste plugin repos, IPTV M3U, and API keys.",
                            ),
                            icon = Icons.Rounded.Wifi,
                            modifier = Modifier.weight(1f),
                            onClick = { mode = TvOnboardingMode.LAN_SETUP },
                        )
                        TvOnboardingOptionCard(
                            title = VesselI18n.tr("tv.onboardingSkipTitle", "Start Exploring"),
                            description = VesselI18n.tr(
                                "tv.onboardingSkipDesc",
                                "Skip for now and configure extensions or sync later from Settings.",
                            ),
                            icon = Icons.Rounded.Tv,
                            modifier = Modifier.weight(1f),
                            onClick = onComplete,
                        )
                    }
                }
            }

            TvOnboardingMode.CLOUD_PAIRING -> {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(48.dp),
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        Text(
                            text = VesselI18n.tr("tv.onboardingCloudTitle", "Vessel Cloud Sync"),
                            style = MaterialTheme.typography.headlineLarge,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                        )
                        Text(
                            text = VesselI18n.tr(
                                "tv.onboardingCloudInstructions",
                                "Open Vessel on your phone or computer → Settings → Sync → Approve TV PIN.",
                            ),
                            style = MaterialTheme.typography.bodyLarge,
                            color = Color.White.copy(alpha = 0.78f),
                        )
                        if (pairingPrompt != null) {
                            Surface(
                                color = scheme.primary.copy(alpha = 0.18f),
                                shape = RoundedCornerShape(18.dp),
                            ) {
                                Text(
                                    text = pairingPrompt!!.pin.chunked(3).joinToString(" "),
                                    style = MaterialTheme.typography.displayMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = 6.sp,
                                    color = scheme.primary,
                                    modifier = Modifier.padding(horizontal = 28.dp, vertical = 16.dp),
                                )
                            }
                        } else {
                            CircularProgressIndicator(color = scheme.primary)
                        }
                        if (!pairingStatus.isNullOrBlank()) {
                            Text(
                                text = pairingStatus.orEmpty(),
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.White.copy(alpha = 0.7f),
                            )
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        TvSecondaryButton(
                            label = VesselI18n.tr("common.back", "Back"),
                            onClick = { mode = TvOnboardingMode.CHOICE },
                        )
                    }
                    pairingPrompt?.let { prompt ->
                        TvQrCodeImage(
                            content = "vessel://pair?pin=${prompt.pin}",
                            size = 240.dp,
                        )
                    }
                }
            }

            TvOnboardingMode.LAN_SETUP -> {
                TvLanSetupPanel(
                    lanUrl = lanUrl,
                    logs = lanLogs,
                    onDone = {
                        scope.launch { repo.refreshCoreState() }
                        onComplete()
                    },
                    onBack = { mode = TvOnboardingMode.CHOICE },
                )
            }
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun TvOnboardingOptionCard(
    title: String,
    description: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    androidx.tv.material3.Surface(
        onClick = onClick,
        modifier = modifier.height(230.dp),
        shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(22.dp)),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = Color.White.copy(alpha = 0.06f),
            contentColor = Color.White,
            focusedContainerColor = Color.White.copy(alpha = 0.14f),
            focusedContentColor = Color.White,
        ),
        border = ClickableSurfaceDefaults.border(
            border = Border(BorderStroke(1.dp, Color.White.copy(alpha = 0.12f))),
            focusedBorder = Border(BorderStroke(2.5.dp, scheme.primary)),
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.04f),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = scheme.primary,
                modifier = Modifier.size(38.dp),
            )
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.72f),
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
fun TvLanSetupPanel(
    lanUrl: String?,
    logs: List<String>,
    onDone: () -> Unit,
    onBack: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxSize(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(48.dp),
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                text = VesselI18n.tr("tv.lanSetupTitle", "Web Setup on Local Network"),
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.Bold,
                color = Color.White,
            )
            Text(
                text = VesselI18n.tr(
                    "tv.lanSetupSubtitle",
                    "Scan the QR code with your phone or open the address below in any browser on the same Wi-Fi.",
                ),
                style = MaterialTheme.typography.bodyLarge,
                color = Color.White.copy(alpha = 0.78f),
            )
            Surface(
                color = Color.White.copy(alpha = 0.08f),
                shape = RoundedCornerShape(14.dp),
            ) {
                Text(
                    text = lanUrl ?: "Starting local server...",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = scheme.primary,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
                )
            }
            if (logs.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    logs.forEach { entry ->
                        Text(
                            text = "• $entry",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color(0xFF7CE38B),
                        )
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                TvPrimaryButton(
                    label = VesselI18n.tr("common.done", "Done"),
                    icon = Icons.Rounded.Check,
                    onClick = onDone,
                )
                TvSecondaryButton(
                    label = VesselI18n.tr("common.back", "Back"),
                    onClick = onBack,
                )
            }
        }
        if (lanUrl != null) {
            TvQrCodeImage(content = lanUrl, size = 250.dp)
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun TvExtensionsScreen(
    repo: VesselRepository,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val scheme = MaterialTheme.colorScheme
    val plugins by repo.plugins.collectAsState()
    var updatingAll by remember { mutableStateOf(false) }
    var showLanSetup by remember { mutableStateOf(false) }
    var lanUrl by remember { mutableStateOf<String?>(null) }
    var lanLogs by remember { mutableStateOf<List<String>>(emptyList()) }

    val lanServer = remember { TvLanSetupServer(repo = repo) }

    DisposableEffect(Unit) {
        onDispose { lanServer.stop() }
    }

    LaunchedEffect(showLanSetup) {
        if (showLanSetup) {
            lanUrl = lanServer.start { msg -> lanLogs = (listOf(msg) + lanLogs).take(6) }
        } else {
            lanServer.stop()
        }
    }

    if (showLanSetup) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 48.dp, vertical = 32.dp),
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
            .padding(horizontal = 44.dp, vertical = 28.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column {
                Text(
                    text = VesselI18n.tr("nav.extensions", "Extensions"),
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                )
                Text(
                    text = "${plugins.size} ${VesselI18n.tr("extensions.installed", "installed")}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.65f),
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                TvPrimaryButton(
                    label = VesselI18n.tr("tv.addViaPhone", "Add via Phone (QR)"),
                    icon = Icons.Rounded.QrCode2,
                    onClick = { showLanSetup = true },
                )
                TvSecondaryButton(
                    label = if (updatingAll) {
                        VesselI18n.tr("common.updating", "Updating...")
                    } else {
                        VesselI18n.tr("extensions.updateAll", "Update All")
                    },
                    icon = Icons.Rounded.Refresh,
                    onClick = {
                        if (!updatingAll) {
                            scope.launch {
                                updatingAll = true
                                runCatching { repo.updateAllPlugins() }
                                updatingAll = false
                            }
                        }
                    },
                )
            }
        }

        if (plugins.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = VesselI18n.tr("extensions.empty", "No extensions installed. Use Phone QR Setup to add a repository."),
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White.copy(alpha = 0.7f),
                )
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(bottom = 32.dp),
            ) {
                items(plugins, key = { it.manifest.id }) { plugin ->
                    TvPluginRow(
                        plugin = plugin,
                        onToggle = { enabled ->
                            scope.launch { runCatching { repo.setPluginEnabled(plugin.manifest.id, enabled) } }
                        },
                        onUpdate = {
                            scope.launch { runCatching { repo.updatePlugin(plugin.manifest.id) } }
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

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun TvPluginRow(
    plugin: PluginListEntry,
    onToggle: (Boolean) -> Unit,
    onUpdate: () -> Unit,
    onDelete: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        color = Color.White.copy(alpha = 0.06f),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Extension,
                contentDescription = null,
                tint = if (plugin.enabled) scheme.primary else Color.White.copy(alpha = 0.35f),
                modifier = Modifier.size(28.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = plugin.manifest.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "v${plugin.manifest.version} • ${plugin.manifest.id}",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.65f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            TvSecondaryButton(
                label = if (plugin.enabled) {
                    VesselI18n.tr("common.enabled", "Enabled")
                } else {
                    VesselI18n.tr("common.disabled", "Disabled")
                },
                onClick = { onToggle(!plugin.enabled) },
            )
            TvSecondaryButton(
                label = VesselI18n.tr("common.update", "Update"),
                icon = Icons.Rounded.Refresh,
                onClick = onUpdate,
            )
            TvSecondaryButton(
                label = VesselI18n.tr("common.remove", "Remove"),
                icon = Icons.Rounded.Delete,
                onClick = onDelete,
            )
        }
    }
}

private enum class TvSettingsSection(val labelKey: String, val fallback: String, val icon: ImageVector) {
    APPEARANCE("settings.appearance", "Appearance & Language", Icons.Rounded.Palette),
    PLAYBACK("settings.playback", "Playback & Subtitles", Icons.Rounded.PlayCircle),
    NAVIGATION("settings.tvNavigation", "TV Navigation", Icons.Rounded.Tv),
    SYNC("settings.sync", "Cloud Sync & Setup", Icons.Rounded.CloudSync),
    UPDATES("settings.updates", "Updates & About", Icons.Rounded.SystemUpdate),
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun TvSettingsScreen(
    repo: VesselRepository,
    onOpenOnboarding: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val scheme = MaterialTheme.colorScheme
    val prefs by repo.uiPreferences.collectAsState()
    val themes by repo.themes.collectAsState()
    val activeTheme by repo.activeTheme.collectAsState()
    val locale by repo.locale.collectAsState()
    val updateInfo by repo.updateInfo.collectAsState()
    val checkingUpdate by repo.checkingUpdate.collectAsState()
    val downloadingUpdate by repo.downloadingUpdate.collectAsState()
    val updatePercent by repo.updateDownloadPercent.collectAsState()

    var activeSection by remember { mutableStateOf(TvSettingsSection.APPEARANCE) }
    var cloudStatus by remember { mutableStateOf<CloudSyncStatus?>(null) }

    LaunchedEffect(activeSection) {
        if (activeSection == TvSettingsSection.SYNC) {
            cloudStatus = runCatching { repo.getCloudSyncStatus() }.getOrNull()
        }
    }

    Row(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 44.dp, vertical = 28.dp),
        horizontalArrangement = Arrangement.spacedBy(28.dp),
    ) {
        // Left category rail
        Column(
            modifier = Modifier
                .width(270.dp)
                .fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = VesselI18n.tr("nav.settings", "Settings"),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                modifier = Modifier.padding(bottom = 10.dp),
            )
            TvSettingsSection.entries.forEach { section ->
                val selected = section == activeSection
                androidx.tv.material3.Surface(
                    onClick = { activeSection = section },
                    modifier = Modifier.fillMaxWidth(),
                    shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(14.dp)),
                    colors = ClickableSurfaceDefaults.colors(
                        containerColor = if (selected) scheme.primary.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.05f),
                        contentColor = if (selected) scheme.primary else Color.White.copy(alpha = 0.85f),
                        focusedContainerColor = scheme.primary,
                        focusedContentColor = scheme.onPrimary,
                    ),
                    scale = ClickableSurfaceDefaults.scale(focusedScale = 1.03f),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(imageVector = section.icon, contentDescription = null, modifier = Modifier.size(22.dp))
                        Text(
                            text = VesselI18n.tr(section.labelKey, section.fallback),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }

        // Right detail panel
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            contentPadding = PaddingValues(bottom = 32.dp),
        ) {
            when (activeSection) {
                TvSettingsSection.APPEARANCE -> {
                    item {
                        TvSettingsGroupTitle(VesselI18n.tr("settings.theme", "Theme"))
                    }
                    items(themes, key = { it.id }) { theme ->
                        TvSettingsChoiceRow(
                            title = theme.name,
                            subtitle = theme.author ?: "",
                            selected = theme.id == activeTheme.id,
                            onClick = { repo.selectTheme(theme.id) },
                        )
                    }
                    item {
                        Spacer(modifier = Modifier.height(8.dp))
                        TvSettingsGroupTitle(VesselI18n.tr("settings.language", "Language"))
                    }
                    val languages = listOf(
                        "tr" to "Türkçe",
                        "en" to "English",
                        "de" to "Deutsch",
                        "es" to "Español",
                        "fr" to "Français",
                        "ru" to "Русский",
                    )
                    items(languages, key = { it.first }) { (code, name) ->
                        TvSettingsChoiceRow(
                            title = name,
                            subtitle = code.uppercase(),
                            selected = locale.equals(code, ignoreCase = true),
                            onClick = { repo.setLocale(code) },
                        )
                    }
                }

                TvSettingsSection.PLAYBACK -> {
                    item {
                        TvSettingsGroupTitle(VesselI18n.tr("settings.subtitles", "Subtitle Preview"))
                        Spacer(modifier = Modifier.height(8.dp))
                        Surface(
                            color = Color(0xFF151923),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(110.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Surface(
                                    color = Color.Black.copy(alpha = 0.72f),
                                    shape = RoundedCornerShape(8.dp),
                                ) {
                                    val sizeSp = when {
                                        prefs.subtitles.fontSizePx <= 22 -> 16.sp
                                        prefs.subtitles.fontSizePx >= 40 -> 32.sp
                                        prefs.subtitles.fontSizePx >= 32 -> 26.sp
                                        else -> 21.sp
                                    }
                                    Text(
                                        text = VesselI18n.tr("settings.subtitleSample", "Sample subtitle text on TV"),
                                        fontSize = sizeSp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                                    )
                                }
                            }
                        }
                    }
                    val sizes = listOf(20 to "Small", 28 to "Medium", 36 to "Large", 44 to "Extra Large")
                    items(sizes, key = { it.first }) { (px, label) ->
                        TvSettingsChoiceRow(
                            title = label,
                            subtitle = VesselI18n.tr("settings.subtitleSize", "Subtitle Size"),
                            selected = prefs.subtitles.fontSizePx == px,
                            onClick = {
                                scope.launch {
                                    repo.updateUiPreferences { it.copy(subtitles = it.subtitles.copy(fontSizePx = px)) }
                                }
                            },
                        )
                    }
                    item {
                        TvSettingsToggleRow(
                            title = VesselI18n.tr("settings.autoPlayNext", "Auto-play Next Episode"),
                            checked = prefs.playback.autoNextDelaySecs > 0,
                            onToggle = { next ->
                                scope.launch {
                                    repo.updateUiPreferences {
                                        it.copy(playback = it.playback.copy(autoNextDelaySecs = if (next) 10 else 0))
                                    }
                                }
                            },
                        )
                    }
                }

                TvSettingsSection.NAVIGATION -> {
                    item {
                        TvSettingsGroupTitle(VesselI18n.tr("settings.tvNavLayout", "TV Navigation Layout"))
                    }
                    val layouts = listOf(
                        Triple("collapsed_rail", "Collapsible Left Drawer", "Icon rail that expands on focus (Recommended)"),
                        Triple("expanded_sidebar", "Always-Expanded Sidebar", "Permanent left sidebar with labels"),
                        Triple("top_navbar", "Top Navigation Bar", "Horizontal tabs across the top of the screen"),
                    )
                    items(layouts, key = { it.first }) { (id, title, desc) ->
                        TvSettingsChoiceRow(
                            title = title,
                            subtitle = desc,
                            selected = prefs.shell.tvNavLayout == id,
                            onClick = {
                                scope.launch {
                                    repo.updateUiPreferences { it.copy(shell = it.shell.copy(tvNavLayout = id)) }
                                }
                            },
                        )
                    }
                }

                TvSettingsSection.SYNC -> {
                    item {
                        TvSettingsGroupTitle(VesselI18n.tr("settings.vesselCloud", "Vessel Cloud & TV Setup"))
                        Spacer(modifier = Modifier.height(8.dp))
                        Surface(
                            color = Color.White.copy(alpha = 0.06f),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(20.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Text(
                                    text = if (cloudStatus?.vesselCloudConnected == true) {
                                        VesselI18n.tr("cloud.connected", "Vessel Cloud Connected")
                                    } else {
                                        VesselI18n.tr("cloud.notConnected", "Not connected to Vessel Cloud")
                                    },
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    if (cloudStatus?.vesselCloudConnected == true) {
                                        TvPrimaryButton(
                                            label = VesselI18n.tr("cloud.syncNow", "Sync Now"),
                                            icon = Icons.Rounded.CloudSync,
                                            onClick = {
                                                scope.launch {
                                                    runCatching { repo.vesselCloudSyncNow() }
                                                    cloudStatus = runCatching { repo.getCloudSyncStatus() }.getOrNull()
                                                }
                                            },
                                        )
                                    }
                                    TvSecondaryButton(
                                        label = VesselI18n.tr("tv.openSetupWizard", "Open QR / Phone Setup"),
                                        icon = Icons.Rounded.QrCode2,
                                        onClick = onOpenOnboarding,
                                    )
                                }
                            }
                        }
                    }
                }

                TvSettingsSection.UPDATES -> {
                    item {
                        TvSettingsGroupTitle(VesselI18n.tr("settings.updates", "App Updates"))
                        Spacer(modifier = Modifier.height(8.dp))
                        Surface(
                            color = Color.White.copy(alpha = 0.06f),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(20.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Text(
                                    text = "Vessel TV v${repo.appVersionName}",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                )
                                if (updateInfo != null && updateInfo!!.updateAvailable) {
                                    Text(
                                        text = "New version available: v${updateInfo!!.latestVersion}",
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = scheme.primary,
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    TvPrimaryButton(
                                        label = if (checkingUpdate) {
                                            VesselI18n.tr("updates.checking", "Checking...")
                                        } else {
                                            VesselI18n.tr("updates.checkNow", "Check for Updates")
                                        },
                                        icon = Icons.Rounded.Refresh,
                                        onClick = {
                                            if (!checkingUpdate) {
                                                scope.launch { repo.checkForAppUpdates(silent = false) }
                                            }
                                        },
                                    )
                                    if (updateInfo?.updateAvailable == true && !downloadingUpdate) {
                                        TvSecondaryButton(
                                            label = VesselI18n.tr("updates.downloadInstall", "Download & Install"),
                                            icon = Icons.Rounded.SystemUpdate,
                                            onClick = {
                                                updateInfo?.let { info ->
                                                    scope.launch { repo.downloadAndInstallUpdate(info) }
                                                }
                                            },
                                        )
                                    }
                                    if (downloadingUpdate) {
                                        Text(
                                            text = "${updatePercent ?: 0}%",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = scheme.primary,
                                            modifier = Modifier.align(Alignment.CenterVertically),
                                        )
                                    }
                                }
                                TvSecondaryButton(
                                    label = VesselI18n.tr("settings.clearCache", "Clear Runtime Caches"),
                                    onClick = {
                                        scope.launch {
                                            runCatching { repo.clearRuntimeCaches() }
                                            repo.notify("Caches cleared")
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

@Composable
private fun TvSettingsGroupTitle(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.Bold,
        color = Color.White,
    )
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun TvSettingsChoiceRow(
    title: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    androidx.tv.material3.Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(14.dp)),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = if (selected) scheme.primary.copy(alpha = 0.2f) else Color.White.copy(alpha = 0.06f),
            contentColor = Color.White,
            focusedContainerColor = Color.White.copy(alpha = 0.16f),
            focusedContentColor = Color.White,
        ),
        border = ClickableSurfaceDefaults.border(
            border = if (selected) Border(BorderStroke(1.5.dp, scheme.primary)) else Border.None,
            focusedBorder = Border(BorderStroke(2.5.dp, scheme.primary)),
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.015f),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(text = title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                if (subtitle.isNotBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.68f),
                    )
                }
            }
            if (selected) {
                Icon(imageVector = Icons.Rounded.Check, contentDescription = null, tint = scheme.primary)
            }
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun TvSettingsToggleRow(
    title: String,
    checked: Boolean,
    onToggle: (Boolean) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    androidx.tv.material3.Surface(
        onClick = { onToggle(!checked) },
        modifier = Modifier.fillMaxWidth(),
        shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(14.dp)),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = Color.White.copy(alpha = 0.06f),
            contentColor = Color.White,
            focusedContainerColor = Color.White.copy(alpha = 0.16f),
            focusedContentColor = Color.White,
        ),
        border = ClickableSurfaceDefaults.border(
            focusedBorder = Border(BorderStroke(2.5.dp, scheme.primary)),
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.015f),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(text = title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Switch(checked = checked, onCheckedChange = null)
        }
    }
}
