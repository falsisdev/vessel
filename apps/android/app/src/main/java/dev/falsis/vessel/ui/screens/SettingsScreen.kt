package dev.falsis.vessel.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.RotateLeft
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Switch
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.input.ImeAction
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.falsis.vessel.BuildConfig
import dev.falsis.vessel.data.VesselRepository
import dev.falsis.vessel.ui.components.CloudSyncSection
import dev.falsis.vessel.ui.components.DebridSettingsSection
import dev.falsis.vessel.ui.components.ContinueWatchingPreviewSkeleton
import dev.falsis.vessel.ui.components.UiAppearancePreviewSkeleton
import dev.falsis.vessel.ui.components.VesselButton
import dev.falsis.vessel.ui.components.VesselCompactIconButton
import dev.falsis.vessel.ui.components.VesselFilterChip
import dev.falsis.vessel.ui.components.VesselOutlinedButton
import dev.falsis.vessel.ui.components.VesselOutlinedTextField
import dev.falsis.vessel.ui.components.VesselSearchField
import dev.falsis.vessel.ui.components.VesselSlider
import dev.falsis.vessel.ui.components.VesselSwitchRow
import dev.falsis.vessel.ui.components.VesselTextButton
import dev.falsis.vessel.ui.components.WatchTrackersSection
import dev.falsis.vessel.ui.components.vesselDpadInputEscape
import dev.falsis.vessel.ui.components.vesselFocusBorder
import dev.falsis.vessel.ui.components.vesselTopSafeInset
import dev.falsis.vessel.ui.i18n.VesselI18n
import dev.falsis.vessel.ui.theme.DYNAMIC_MATERIAL_THEME_ID
import dev.falsis.vessel.ui.theme.LocalIsTvDevice
import dev.falsis.vessel.ui.theme.LocalIsTvLayout
import dev.falsis.vessel.ui.theme.LocalVesselFloatingNavInset
import dev.falsis.vessel.ui.theme.LocalVesselNestedScroll
import dev.falsis.vessel.ui.theme.LocalVesselPalette
import dev.falsis.vessel.ui.theme.LocalVesselUiTokens
import dev.falsis.vessel.ui.theme.parseHexColor
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

enum class SettingsSubSection {
    TOP_BAR_NAV,
    UI_CUSTOMIZATION,
    SHORTCUTS_TV,
    PLAYBACK_PRIVACY,
    DEBRID,
    CLOUD_SYNC,
    WATCH_TRACKERS,
}

@Composable
private fun SettingsMenuRow(
    icon: ImageVector,
    title: String,
    subtitle: String? = null,
    onClick: () -> Unit,
) {
    ListItem(
        colors = ListItemDefaults.colors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0f),
        ),
        leadingContent = {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
        },
        headlineContent = {
            Text(title, fontWeight = FontWeight.SemiBold)
        },
        supportingContent = if (!subtitle.isNullOrBlank()) {
            {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else null,
        trailingContent = {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        },
        modifier = Modifier
            .fillMaxWidth()
            .vesselFocusBorder(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    repo: VesselRepository,
    onOpenDownloads: () -> Unit = {},
    onOpenExtensions: () -> Unit = {},
    onOpenSubSection: (SettingsSubSection) -> Unit = {},
) {
    val palette = LocalVesselPalette.current
    val tokens = LocalVesselUiTokens.current
    val nestedScrollConn = LocalVesselNestedScroll.current
    val scope = rememberCoroutineScope()
    val settingsContext = androidx.compose.ui.platform.LocalContext.current
    fun copyToClipboard(label: String, text: String) {
        val cm = settingsContext.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as? android.content.ClipboardManager
        cm?.setPrimaryClip(android.content.ClipData.newPlainText(label, text))
    }
    val uriHandler = LocalUriHandler.current
    val themes by repo.themes.collectAsState()
    val activeTheme by repo.activeTheme.collectAsState()
    val activeLocale by repo.locale.collectAsState()
    val plugins by repo.plugins.collectAsState()
    val autoCheckUpdates by repo.autoCheckUpdates.collectAsState()
    val updateInfo by repo.updateInfo.collectAsState()
    val checkingUpdate by repo.checkingUpdate.collectAsState()
    val downloadingUpdate by repo.downloadingUpdate.collectAsState()
    val updatePercent by repo.updateDownloadPercent.collectAsState()
    val updateError by repo.updateError.collectAsState()

    var searchQuery by remember { mutableStateOf("") }
    val q = searchQuery.trim().lowercase()
    fun matches(vararg terms: String): Boolean =
        q.isEmpty() || terms.any { it.lowercase().contains(q) }

    var showThemeMenu by remember { mutableStateOf(false) }
    var showLocaleMenu by remember { mutableStateOf(false) }
    val localContext = androidx.compose.ui.platform.LocalContext.current
    var pendingBackupOverwrite by remember { mutableStateOf(false) }
    val backupFilePicker = androidx.activity.compose.rememberLauncherForActivityResult(
        contract = androidx.activity.result.contract.ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    val raw = localContext.contentResolver.openInputStream(uri)?.bufferedReader()?.use { reader -> reader.readText() }.orEmpty()
                    if (raw.isNotBlank()) {
                        repo.importBackupJson(raw, overwrite = pendingBackupOverwrite)
                    }
                }.onSuccess {
                    repo.notify(
                        if (pendingBackupOverwrite) VesselI18n.tr("settings.backup_restored")
                        else VesselI18n.tr("settings.backup_merged"),
                    )
                }.onFailure { repo.notifyError(it, "Import failed") }
            }
        }
    }
    var themeJsonInput by remember { mutableStateOf("") }
    var showThemeImporter by remember { mutableStateOf(false) }
    var backupJsonInput by remember { mutableStateOf("") }
    var includeSecretsInBackup by remember { mutableStateOf(false) }
    var confirmResetBackup by remember { mutableStateOf(false) }

    LaunchedEffect(confirmResetBackup) {
        if (!confirmResetBackup) return@LaunchedEffect
        delay(3500)
        confirmResetBackup = false
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.bgBase)
            .vesselTopSafeInset()
            .then(nestedScrollConn?.let { Modifier.nestedScroll(it) } ?: Modifier),
        contentPadding = PaddingValues(start = 16.dp, top = 14.dp, end = 16.dp, bottom = 36.dp + LocalVesselFloatingNavInset.current),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(VesselI18n.tr("settings.title"), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                VesselOutlinedButton(
                    height = tokens.compactButtonHeight,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                    onClick = {
                        scope.launch {
                            repo.resetUiPreferences()
                            repo.notify(VesselI18n.tr("settings.reset_ui"))
                        }
                    },
                ) {
                    Icon(Icons.AutoMirrored.Filled.RotateLeft, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(VesselI18n.tr("settings.reset_ui"), style = MaterialTheme.typography.labelSmall)
                }
            }
        }

        item {
            VesselSearchField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = VesselI18n.tr("settings.search_placeholder"),
                imeAction = ImeAction.Done,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        // Quick Tools: Extensions & Downloads
        if (matches("eklenti", "extension", "indirme", "download", VesselI18n.tr("nav.extensions"), VesselI18n.tr("nav.downloads"))) {
            item {
                Surface(shape = RoundedCornerShape(14.dp), color = palette.bgSurface) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        if (matches("eklenti", "extension", VesselI18n.tr("nav.extensions"))) {
                            SettingsMenuRow(
                                icon = Icons.Default.Extension,
                                title = VesselI18n.tr("nav.extensions"),
                                subtitle = "${plugins.count { it.enabled }} / ${plugins.size}",
                                onClick = onOpenExtensions,
                            )
                            HorizontalDivider(color = palette.border.copy(alpha = 0.35f))
                        }
                        if (matches("indirme", "download", VesselI18n.tr("nav.downloads"))) {
                            SettingsMenuRow(
                                icon = Icons.Default.Download,
                                title = VesselI18n.tr("nav.downloads"),
                                onClick = onOpenDownloads,
                            )
                        }
                    }
                }
            }
        }

        // Dedicated Sub-Pages Menu (UI Customization, Playback & Privacy, Debrid, Cloud Sync, Watch Trackers)
        if (matches("studio", "arayüz", "ui", "gizlilik", "oynatma", "debrid", "drive", "cloud", "sync", "trakt", "anilist", "simkl")) {
            item {
                Surface(shape = RoundedCornerShape(14.dp), color = palette.bgSurface) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        if (matches("üst bar", "top bar", "gezinme", "nav", "navigation", "sekme", "tab", "tv", VesselI18n.tr("v066.top_bar_nav"))) {
                            SettingsMenuRow(
                                icon = Icons.Default.Tune,
                                title = VesselI18n.tr("v066.top_bar_nav"),
                                subtitle = VesselI18n.tr("v066.top_bar_nav_desc"),
                                onClick = { onOpenSubSection(SettingsSubSection.TOP_BAR_NAV) },
                            )
                            HorizontalDivider(color = palette.border.copy(alpha = 0.35f))
                        }
                        if (matches("arayüz", "ui", "özelleştir", "tema", "kart", "theme", VesselI18n.tr("v066.appearance_theme_cards"))) {
                            SettingsMenuRow(
                                icon = Icons.Default.Palette,
                                title = VesselI18n.tr("v066.appearance_theme_cards"),
                                subtitle = VesselI18n.tr("v066.appearance_theme_cards_desc"),
                                onClick = { onOpenSubSection(SettingsSubSection.UI_CUSTOMIZATION) },
                            )
                            HorizontalDivider(color = palette.border.copy(alpha = 0.35f))
                        }
                        if (matches("kestirme", "otomasyon", "shortcut", "automation", VesselI18n.tr("v066.shortcuts_title"))) {
                            SettingsMenuRow(
                                icon = Icons.Default.AutoAwesome,
                                title = VesselI18n.tr("v066.shortcuts_title"),
                                subtitle = VesselI18n.tr("v066.shortcuts_desc"),
                                onClick = { onOpenSubSection(SettingsSubSection.SHORTCUTS_TV) },
                            )
                            HorizontalDivider(color = palette.border.copy(alpha = 0.35f))
                        }
                        if (matches("oynatma", "gizlilik", "playback", "privacy", "mpv", "exoplayer", VesselI18n.tr("settings.playback_privacy"))) {
                            SettingsMenuRow(
                                icon = Icons.Default.Security,
                                title = VesselI18n.tr("settings.playback_privacy"),
                                onClick = { onOpenSubSection(SettingsSubSection.PLAYBACK_PRIVACY) },
                            )
                            HorizontalDivider(color = palette.border.copy(alpha = 0.35f))
                        }
                        if (matches("debrid", "real-debrid", "torbox", "alldebrid", "torrent", VesselI18n.tr("debrid.title"))) {
                            SettingsMenuRow(
                                icon = Icons.Default.CloudDownload,
                                title = VesselI18n.tr("debrid.title"),
                                subtitle = VesselI18n.tr("debrid.subtitle"),
                                onClick = { onOpenSubSection(SettingsSubSection.DEBRID) },
                            )
                            HorizontalDivider(color = palette.border.copy(alpha = 0.35f))
                        }
                        if (matches("drive", "cloud", "sync", "senkron", VesselI18n.tr("sync.drive_title"))) {
                            SettingsMenuRow(
                                icon = Icons.Default.Cloud,
                                title = VesselI18n.tr("sync.drive_title"),
                                onClick = { onOpenSubSection(SettingsSubSection.CLOUD_SYNC) },
                            )
                            HorizontalDivider(color = palette.border.copy(alpha = 0.35f))
                        }
                        if (matches("trakt", "anilist", "simkl", "izleme", "tracker", VesselI18n.tr("sync.trackers_title"))) {
                            SettingsMenuRow(
                                icon = Icons.Default.AutoAwesome,
                                title = VesselI18n.tr("sync.trackers_title"),
                                onClick = { onOpenSubSection(SettingsSubSection.WATCH_TRACKERS) },
                            )
                        }
                    }
                }
            }
        }

        // Appearance & Language + Theme JSON Import
        if (matches("görünüm", "tema", "dil", "theme", "locale", "material", VesselI18n.tr("settings.appearance"))) {
            item {
            Surface(shape = RoundedCornerShape(14.dp), color = palette.bgSurface) {
                Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.Palette, contentDescription = null, tint = palette.accent, modifier = Modifier.size(18.dp))
                        Text(VesselI18n.tr("settings.appearance"), fontWeight = FontWeight.Bold)
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text(VesselI18n.tr("settings.theme_label"))
                            if (activeTheme.id == DYNAMIC_MATERIAL_THEME_ID) {
                                Text(
                                    VesselI18n.tr("settings.dynamic_theme_desc"),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textMuted,
                                )
                            }
                        }
                        Box {
                            VesselOutlinedButton(onClick = { showThemeMenu = true }, height = tokens.compactButtonHeight) {
                                Text(activeTheme.name, style = MaterialTheme.typography.labelMedium)
                            }
                            DropdownMenu(expanded = showThemeMenu, onDismissRequest = { showThemeMenu = false }) {
                                themes.forEach { t ->
                                    DropdownMenuItem(
                                        text = { Text(t.name) },
                                        onClick = { repo.selectTheme(t.id); showThemeMenu = false },
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(VesselI18n.tr("settings.locale_label"))
                        Box {
                            VesselOutlinedButton(onClick = { showLocaleMenu = true }, height = tokens.compactButtonHeight) {
                                Text(VesselI18n.tr("languages.$activeLocale", activeLocale), style = MaterialTheme.typography.labelMedium)
                            }
                            DropdownMenu(expanded = showLocaleMenu, onDismissRequest = { showLocaleMenu = false }) {
                                VesselI18n.bundledCodes.forEach { code ->
                                    DropdownMenuItem(
                                        text = { Text(VesselI18n.tr("languages.$code", code)) },
                                        onClick = { repo.setLocale(code); showLocaleMenu = false },
                                    )
                                }
                            }
                        }
                    }

                    VesselTextButton(onClick = { showThemeImporter = !showThemeImporter }) {
                        Text(VesselI18n.tr("settings.import_theme"))
                    }
                    AnimatedVisibility(
                        visible = showThemeImporter,
                        enter = expandVertically(tween(220)) + fadeIn(tween(180)),
                        exit = shrinkVertically(tween(180)) + fadeOut(tween(140)),
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            VesselOutlinedTextField(
                                value = themeJsonInput,
                                onValueChange = { themeJsonInput = it },
                                placeholder = { Text(VesselI18n.tr("settings.theme_paste_hint")) },
                                minLines = 3,
                                modifier = Modifier.fillMaxWidth().vesselDpadInputEscape(isTextEmpty = themeJsonInput.isEmpty()),
                            )
                            VesselButton(onClick = {
                                if (themeJsonInput.isBlank()) return@VesselButton
                                scope.launch {
                                    runCatching { repo.importThemeJson(themeJsonInput) }
                                        .onSuccess {
                                            themeJsonInput = ""
                                            showThemeImporter = false
                                            repo.notify(VesselI18n.trf("settings.theme_imported", "name" to it.name))
                                        }
                                        .onFailure { repo.notifyError(it, "Invalid theme JSON") }
                                }
                            }) {
                                Text(VesselI18n.tr("settings.import_theme"))
                            }
                        }
                    }
                }
            }
        }
        }

        // Backup & Restore
        if (matches("yedek", "backup", "restore", "export", "import", VesselI18n.tr("settings.backup_title"))) {
        item {
            Surface(shape = RoundedCornerShape(14.dp), color = palette.bgSurface) {
                Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.Backup, contentDescription = null, tint = palette.accent, modifier = Modifier.size(18.dp))
                        Text(VesselI18n.tr("settings.backup_title"), fontWeight = FontWeight.Bold)
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .vesselFocusBorder(RoundedCornerShape(10.dp))
                            .clickable { includeSecretsInBackup = !includeSecretsInBackup },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(checked = includeSecretsInBackup, onCheckedChange = { includeSecretsInBackup = it })
                        Text(VesselI18n.tr("settings.backup_include_secrets"), style = MaterialTheme.typography.bodySmall)
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        VesselButton(onClick = {
                            scope.launch {
                                runCatching { repo.exportBackupJson(includeSecretsInBackup) }
                                    .onSuccess { exported ->
                                        copyToClipboard("backup", exported)
                                        repo.notify("${VesselI18n.tr("settings.backup_exported")} (${VesselI18n.tr("common.copied")})")
                                    }
                                    .onFailure { repo.notifyError(it, "Export failed") }
                            }
                        }) {
                            Text(VesselI18n.tr("common.export"))
                        }
                        VesselOutlinedButton(
                            onClick = {
                                pendingBackupOverwrite = false
                                backupFilePicker.launch(arrayOf("application/json", "application/octet-stream", "*/*"))
                            },
                        ) {
                            Text(VesselI18n.tr("settings.backup_merge"))
                        }
                        VesselOutlinedButton(
                            onClick = {
                                if (!confirmResetBackup) {
                                    confirmResetBackup = true
                                } else {
                                    confirmResetBackup = false
                                    pendingBackupOverwrite = true
                                    backupFilePicker.launch(arrayOf("application/json", "application/octet-stream", "*/*"))
                                }
                            },
                        ) {
                            Text(
                                if (confirmResetBackup) {
                                    VesselI18n.tr("common.confirm")
                                } else {
                                    VesselI18n.tr("settings.backup_reset")
                                },
                            )
                        }
                    }
                }
            }
        }
        }

        // Updates & Release Notes
        if (matches("güncelleme", "update", "apk", "sürüm", "github", VesselI18n.tr("settings.updates_title"))) {
        item {
            Surface(shape = RoundedCornerShape(14.dp), color = palette.bgSurface) {
                Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.SystemUpdate, contentDescription = null, tint = palette.accent, modifier = Modifier.size(18.dp))
                        Text(VesselI18n.tr("settings.updates_title"), fontWeight = FontWeight.Bold)
                    }

                    VesselSwitchRow(
                        title = VesselI18n.tr("settings.updates_auto"),
                        subtitle = VesselI18n.tr("settings.updates_auto_mobile_desc"),
                        checked = autoCheckUpdates,
                        onCheckedChange = { repo.setAutoCheckUpdates(it) },
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        VesselButton(
                            height = 34.dp,
                            enabled = !checkingUpdate,
                            onClick = { scope.launch { repo.checkForAppUpdates(silent = false) } },
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = if (checkingUpdate) VesselI18n.tr("settings.checking_updates") else VesselI18n.tr("settings.check_updates"),
                                style = MaterialTheme.typography.labelMedium,
                            )
                        }
                        if (updateInfo?.updateAvailable == true) {
                            VesselOutlinedButton(
                                height = 34.dp,
                                onClick = { repo.openUpdateDialog() },
                            ) {
                                Text(
                                    text = VesselI18n.tr("v066.open_update_modal"),
                                    style = MaterialTheme.typography.labelMedium,
                                )
                            }
                        }
                        Text(
                            text = updateInfo?.let {
                                VesselI18n.trf(
                                    "settings.current_latest_ver",
                                    "current" to "v${it.currentVersion}",
                                    "latest" to "v${it.latestVersion}",
                                )
                            } ?: "v${BuildConfig.VERSION_NAME}",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textMuted,
                            modifier = Modifier.weight(1f),
                        )
                    }

                    updateError?.let { err ->
                        Text(err, style = MaterialTheme.typography.labelSmall, color = palette.danger)
                    }

                    updateInfo?.let { info ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = palette.bgElevated,
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = info.releaseName,
                                        fontWeight = FontWeight.SemiBold,
                                        style = MaterialTheme.typography.bodyMedium,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = if (info.updateAvailable) palette.accent.copy(alpha = 0.2f) else palette.success.copy(alpha = 0.2f),
                                    ) {
                                        Text(
                                            text = if (info.updateAvailable) VesselI18n.tr("settings.update_available") else VesselI18n.tr("settings.up_to_date"),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (info.updateAvailable) palette.accent else palette.success,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                        )
                                    }
                                }

                                info.assetName?.let { asset ->
                                    Text(
                                        text = asset,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.textMuted,
                                    )
                                }

                                if (downloadingUpdate) {
                                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text(
                                            text = VesselI18n.trf(
                                                "settings.downloading_update",
                                                "file" to (info.assetName ?: "vessel.apk"),
                                                "percent" to (updatePercent ?: 0),
                                            ),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = palette.textMuted,
                                        )
                                        if (updatePercent != null) {
                                            LinearProgressIndicator(
                                                progress = { (updatePercent ?: 0) / 100f },
                                                modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(999.dp)),
                                            )
                                        } else {
                                            LinearProgressIndicator(
                                                modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(999.dp)),
                                            )
                                        }
                                    }
                                }

                                if (info.updateAvailable && info.downloadUrl == null) {
                                    Text(
                                        text = VesselI18n.tr("settings.update_asset_pending"),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.textMuted,
                                    )
                                }

                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    if (info.updateAvailable && info.downloadUrl != null) {
                                        VesselButton(
                                            height = tokens.compactButtonHeight,
                                            enabled = !downloadingUpdate,
                                            onClick = { scope.launch { repo.downloadAndInstallUpdate(info) } },
                                        ) {
                                            Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(14.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text(
                                                text = if (downloadingUpdate) {
                                                    VesselI18n.tr("settings.downloading_short")
                                                } else {
                                                    VesselI18n.trf("settings.install_update", "asset" to (info.assetName ?: "APK"))
                                                },
                                                style = MaterialTheme.typography.labelSmall,
                                            )
                                        }
                                    }
                                    VesselOutlinedButton(
                                        height = tokens.compactButtonHeight,
                                        onClick = { runCatching { uriHandler.openUri(info.htmlUrl) } },
                                    ) {
                                        Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(14.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(VesselI18n.tr("settings.open_releases"), style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        }
    }

    // Vessel Studio dialog removed on Android
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsSubPageScreen(
    repo: VesselRepository,
    section: SettingsSubSection,
    onBack: () -> Unit,
) {
    val palette = LocalVesselPalette.current
    val tokens = LocalVesselUiTokens.current
    val scope = rememberCoroutineScope()
    val engineInfo by repo.engineInfo.collectAsState()
    val prefs by repo.uiPreferences.collectAsState()

    var showNavLayoutMenu by remember { mutableStateOf(false) }
    var showStartTabMenu by remember { mutableStateOf(false) }
    var showHeroModeMenu by remember { mutableStateOf(false) }
    var showSectionViewMenu by remember { mutableStateOf(false) }
    var showEpisodeLayoutMenu by remember { mutableStateOf(false) }
    var showPlayClickMenu by remember { mutableStateOf(false) }
    var showPlayerEngineMenu by remember { mutableStateOf(false) }
    var showAspectMenu by remember { mutableStateOf(false) }
    var showSubOutlineMenu by remember { mutableStateOf(false) }
    var showSubFontMenu by remember { mutableStateOf(false) }
    var tmdbKey by remember { mutableStateOf("") }
    var simklClientId by remember { mutableStateOf("") }

    val pageTitle = when (section) {
        SettingsSubSection.TOP_BAR_NAV -> VesselI18n.tr("v066.top_bar_nav")
        SettingsSubSection.UI_CUSTOMIZATION -> VesselI18n.tr("v066.appearance_theme_cards")
        SettingsSubSection.SHORTCUTS_TV -> VesselI18n.tr("v066.shortcuts_title")
        SettingsSubSection.PLAYBACK_PRIVACY -> VesselI18n.tr("settings.playback_privacy")
        SettingsSubSection.DEBRID -> VesselI18n.tr("debrid.title")
        SettingsSubSection.CLOUD_SYNC -> VesselI18n.tr("sync.drive_title")
        SettingsSubSection.WATCH_TRACKERS -> VesselI18n.tr("sync.trackers_title")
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
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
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
                Text(pageTitle, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            }
        }

        when (section) {
            SettingsSubSection.UI_CUSTOMIZATION -> {
                item {
                    Surface(shape = RoundedCornerShape(14.dp), color = palette.bgSurface) {
                        Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(VesselI18n.tr("settings.device_mode"))
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    listOf("auto", "phone", "tablet", "tv").forEach { modeKey ->
                                        VesselFilterChip(
                                            selected = prefs.shell.androidDeviceMode == modeKey,
                                            onClick = {
                                                scope.launch {
                                                    repo.updateUiPreferences { cur ->
                                                        cur.copy(shell = cur.shell.copy(androidDeviceMode = modeKey))
                                                    }
                                                }
                                            },
                                            label = VesselI18n.tr("settings.device_mode_$modeKey"),
                                        )
                                    }
                                }
                            }

                            val isTvLayout = LocalIsTvLayout.current
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    VesselI18n.tr(if (isTvLayout) "settings.tv_nav_layout" else "settings.nav_layout"),
                                    modifier = Modifier.weight(1f),
                                )
                                Box {
                                    if (isTvLayout) {
                                        val tvOptions = listOf(
                                            "expanded_sidebar" to VesselI18n.tr("settings.tv_layout_expanded"),
                                            "collapsed_rail" to VesselI18n.tr("settings.tv_layout_collapsed"),
                                            "pinned_sidebar" to VesselI18n.tr("settings.tv_layout_pinned"),
                                            "top_navbar" to VesselI18n.tr("settings.tv_layout_top"),
                                        )
                                        val tvNavLabel = tvOptions.firstOrNull { it.first == prefs.shell.tvNavLayout }?.second
                                            ?: VesselI18n.tr("settings.tv_layout_collapsed")
                                        VesselOutlinedButton(onClick = { showNavLayoutMenu = true }, height = tokens.compactButtonHeight) {
                                            Text(tvNavLabel, style = MaterialTheme.typography.labelMedium)
                                        }
                                        DropdownMenu(expanded = showNavLayoutMenu, onDismissRequest = { showNavLayoutMenu = false }) {
                                            tvOptions.forEach { (layoutKey, txt) ->
                                                DropdownMenuItem(
                                                    text = { Text(txt) },
                                                    onClick = {
                                                        showNavLayoutMenu = false
                                                        scope.launch {
                                                            repo.updateUiPreferences { cur ->
                                                                cur.copy(shell = cur.shell.copy(tvNavLayout = layoutKey))
                                                            }
                                                        }
                                                    },
                                                )
                                            }
                                        }
                                    } else {
                                        val navLabel = if (prefs.shell.mobileNavLayout == "floating_bottom") {
                                            VesselI18n.tr("settings.layout_floating_bottom")
                                        } else {
                                            VesselI18n.tr("settings.nav_standard")
                                        }
                                        VesselOutlinedButton(onClick = { showNavLayoutMenu = true }, height = tokens.compactButtonHeight) {
                                            Text(navLabel, style = MaterialTheme.typography.labelMedium)
                                        }
                                        DropdownMenu(expanded = showNavLayoutMenu, onDismissRequest = { showNavLayoutMenu = false }) {
                                            listOf(
                                                "standard" to VesselI18n.tr("settings.nav_standard"),
                                                "floating_bottom" to VesselI18n.tr("settings.layout_floating_bottom"),
                                            ).forEach { (layoutKey, txt) ->
                                                DropdownMenuItem(
                                                    text = { Text(txt) },
                                                    onClick = {
                                                        showNavLayoutMenu = false
                                                        scope.launch {
                                                            repo.updateUiPreferences { cur ->
                                                                cur.copy(shell = cur.shell.copy(mobileNavLayout = layoutKey))
                                                            }
                                                        }
                                                    },
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(VesselI18n.tr("settings.startup_tab", "Startup tab"), modifier = Modifier.weight(1f))
                                Box {
                                    val startTabOptions = listOf(
                                        "home" to VesselI18n.tr("nav.home"),
                                        "search" to VesselI18n.tr("nav.search"),
                                        "library" to VesselI18n.tr("nav.library"),
                                        "live_tv" to VesselI18n.tr("nav.live_tv"),
                                        "last_visited" to VesselI18n.tr("settings.start_tab_last_visited", "Last visited tab"),
                                    )
                                    val startLabel = startTabOptions.firstOrNull { it.first == prefs.shell.startTab }?.second
                                        ?: VesselI18n.tr("nav.home")
                                    VesselOutlinedButton(onClick = { showStartTabMenu = true }, height = tokens.compactButtonHeight) {
                                        Text(startLabel, style = MaterialTheme.typography.labelMedium)
                                    }
                                    DropdownMenu(expanded = showStartTabMenu, onDismissRequest = { showStartTabMenu = false }) {
                                        startTabOptions.forEach { (tabKey, txt) ->
                                            DropdownMenuItem(
                                                text = { Text(txt) },
                                                onClick = {
                                                    showStartTabMenu = false
                                                    scope.launch {
                                                        repo.updateUiPreferences { cur ->
                                                            cur.copy(shell = cur.shell.copy(startTab = tabKey))
                                                        }
                                                    }
                                                },
                                            )
                                        }
                                    }
                                }
                            }

                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(VesselI18n.tr("settings.density"))
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    listOf("compact", "comfortable", "spacious").forEach { densityKey ->
                                        VesselFilterChip(
                                            selected = prefs.shell.density == densityKey,
                                            onClick = {
                                                scope.launch {
                                                    repo.updateUiPreferences { cur ->
                                                        cur.copy(shell = cur.shell.copy(density = densityKey))
                                                    }
                                                }
                                            },
                                            label = VesselI18n.tr("settings.density_$densityKey"),
                                        )
                                    }
                                }
                            }

                            UiAppearancePreviewSkeleton(
                                cornerStyle = prefs.shell.cornerStyle,
                                density = prefs.shell.density,
                            )

                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(VesselI18n.tr("v066.cw_style_title"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                ContinueWatchingPreviewSkeleton(style = prefs.continueWatchingStyle)
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf(
                                        "landscape_backdrop" to VesselI18n.tr("v066.cw_layout_landscape"),
                                        "portrait_poster" to VesselI18n.tr("v066.cw_layout_portrait"),
                                        "compact_strip" to VesselI18n.tr("v066.cw_layout_compact"),
                                    ).forEach { (key, label) ->
                                        VesselFilterChip(
                                            selected = prefs.continueWatchingStyle.layout == key,
                                            onClick = {
                                                scope.launch {
                                                    repo.updateUiPreferences { cur ->
                                                        cur.copy(continueWatchingStyle = cur.continueWatchingStyle.copy(layout = key))
                                                    }
                                                }
                                            },
                                            label = label,
                                        )
                                    }
                                }
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf(
                                        "small" to VesselI18n.tr("v066.cw_size_small"),
                                        "medium" to VesselI18n.tr("v066.cw_size_medium"),
                                        "large" to VesselI18n.tr("v066.cw_size_large"),
                                    ).forEach { (key, label) ->
                                        VesselFilterChip(
                                            selected = prefs.continueWatchingStyle.cardSize == key,
                                            onClick = {
                                                scope.launch {
                                                    repo.updateUiPreferences { cur ->
                                                        cur.copy(continueWatchingStyle = cur.continueWatchingStyle.copy(cardSize = key))
                                                    }
                                                }
                                            },
                                            label = label,
                                        )
                                    }
                                }
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf(
                                        "thin_line" to VesselI18n.tr("v066.cw_progress_thin"),
                                        "thick_bar" to VesselI18n.tr("v066.cw_progress_thick"),
                                        "percent_badge" to VesselI18n.tr("v066.cw_progress_badge"),
                                    ).forEach { (key, label) ->
                                        VesselFilterChip(
                                            selected = prefs.continueWatchingStyle.progressStyle == key,
                                            onClick = {
                                                scope.launch {
                                                    repo.updateUiPreferences { cur ->
                                                        cur.copy(continueWatchingStyle = cur.continueWatchingStyle.copy(progressStyle = key))
                                                    }
                                                }
                                            },
                                            label = label,
                                        )
                                    }
                                }
                                VesselSwitchRow(
                                    title = VesselI18n.tr("v066.cw_badge_episode", "Episode"),
                                    checked = prefs.continueWatchingStyle.showEpisodeCode,
                                    onCheckedChange = { show ->
                                        scope.launch {
                                            repo.updateUiPreferences { cur ->
                                                cur.copy(continueWatchingStyle = cur.continueWatchingStyle.copy(showEpisodeCode = show))
                                            }
                                        }
                                    },
                                )
                                VesselSwitchRow(
                                    title = VesselI18n.tr("v066.cw_badge_remaining", "Time"),
                                    checked = prefs.continueWatchingStyle.showRemainingTime,
                                    onCheckedChange = { show ->
                                        scope.launch {
                                            repo.updateUiPreferences { cur ->
                                                cur.copy(continueWatchingStyle = cur.continueWatchingStyle.copy(showRemainingTime = show))
                                            }
                                        }
                                    },
                                )
                                VesselSwitchRow(
                                    title = VesselI18n.tr("settings.cw_show_plugin_badge", "Show plugin badge"),
                                    checked = prefs.continueWatchingStyle.showPluginBadge,
                                    onCheckedChange = { show ->
                                        scope.launch {
                                            repo.updateUiPreferences { cur ->
                                                cur.copy(continueWatchingStyle = cur.continueWatchingStyle.copy(showPluginBadge = show))
                                            }
                                        }
                                    },
                                )
                                VesselSwitchRow(
                                    title = VesselI18n.tr("v066.cw_badge_play", "Play"),
                                    checked = prefs.continueWatchingStyle.showQuickPlayIcon,
                                    onCheckedChange = { show ->
                                        scope.launch {
                                            repo.updateUiPreferences { cur ->
                                                cur.copy(continueWatchingStyle = cur.continueWatchingStyle.copy(showQuickPlayIcon = show))
                                            }
                                        }
                                    },
                                )
                            }

                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        "${VesselI18n.tr("settings.ui_scale")}: ${prefs.shell.fontScalePercent}%",
                                        modifier = Modifier.weight(1f),
                                    )
                                    if (prefs.shell.fontScalePercent != 100) {
                                        VesselTextButton(
                                            onClick = {
                                                scope.launch {
                                                    repo.updateUiPreferences { cur ->
                                                        cur.copy(shell = cur.shell.copy(fontScalePercent = 100))
                                                    }
                                                }
                                            },
                                        ) {
                                            Text("100%")
                                        }
                                    }
                                }
                                VesselSlider(
                                    value = prefs.shell.fontScalePercent.coerceIn(85, 130).toFloat(),
                                    onValueChange = { raw ->
                                        val snapped = ((raw / 5f).toInt() * 5).coerceIn(85, 130)
                                        if (snapped != prefs.shell.fontScalePercent) {
                                            scope.launch {
                                                repo.updateUiPreferences { cur ->
                                                    cur.copy(shell = cur.shell.copy(fontScalePercent = snapped))
                                                }
                                            }
                                        }
                                    },
                                    valueRange = 85f..130f,
                                    steps = 8,
                                    keyStep = 5f,
                                )
                            }

                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(VesselI18n.tr("settings.corner_style"))
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    listOf("sharp", "rounded", "pill").forEach { cKey ->
                                        VesselFilterChip(
                                            selected = prefs.shell.cornerStyle == cKey,
                                            onClick = {
                                                scope.launch {
                                                    repo.updateUiPreferences { cur ->
                                                        cur.copy(shell = cur.shell.copy(cornerStyle = cKey))
                                                    }
                                                }
                                            },
                                            label = VesselI18n.tr("settings.corner_$cKey"),
                                        )
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(VesselI18n.tr("settings.hero_banner"), modifier = Modifier.weight(1f))
                                Box {
                                    val heroModeLabel = when (prefs.home.heroBanner) {
                                        "compact" -> VesselI18n.tr("settings.hero_compact")
                                        "hidden" -> VesselI18n.tr("settings.hero_hidden")
                                        else -> VesselI18n.tr("settings.hero_full")
                                    }
                                    VesselOutlinedButton(onClick = { showHeroModeMenu = true }, height = tokens.compactButtonHeight) {
                                        Text(heroModeLabel, style = MaterialTheme.typography.labelMedium)
                                    }
                                    DropdownMenu(expanded = showHeroModeMenu, onDismissRequest = { showHeroModeMenu = false }) {
                                        listOf(
                                            "full" to VesselI18n.tr("settings.hero_full"),
                                            "compact" to VesselI18n.tr("settings.hero_compact"),
                                            "hidden" to VesselI18n.tr("settings.hero_hidden"),
                                        ).forEach { (mode, label) ->
                                            DropdownMenuItem(
                                                text = { Text(label) },
                                                onClick = {
                                                    showHeroModeMenu = false
                                                    scope.launch { repo.updateUiPreferences { cur -> cur.copy(home = cur.home.copy(heroBanner = mode)) } }
                                                },
                                            )
                                        }
                                    }
                                }
                            }

                            VesselSwitchRow(
                                title = VesselI18n.tr("settings.hero_trailer", "Play trailer in Hero spotlight"),
                                checked = prefs.home.heroAutoPlayTrailer,
                                onCheckedChange = { v ->
                                    scope.launch { repo.updateUiPreferences { cur -> cur.copy(home = cur.home.copy(heroAutoPlayTrailer = v)) } }
                                },
                            )

                            VesselSwitchRow(
                                title = VesselI18n.tr("settings.details_trailer", "Play background trailer on Details"),
                                checked = prefs.details.autoPlayTrailer,
                                onCheckedChange = { v ->
                                    scope.launch { repo.updateUiPreferences { cur -> cur.copy(details = cur.details.copy(autoPlayTrailer = v)) } }
                                },
                            )

                            val studioState by repo.studioState.collectAsState()
                            val isTvForTabs = LocalIsTvDevice.current
                            val isTabletForTabs = LocalConfiguration.current.smallestScreenWidthDp >= 600
                            val activeProfile = studioState.profiles.firstOrNull { it.id == studioState.activeProfileId }
                            if (!isTvForTabs && isTabletForTabs && activeProfile != null) {
                                VesselSwitchRow(
                                    title = VesselI18n.tr("topbar.tablet_tabs", "Tablet Browser Tabs"),
                                    subtitle = VesselI18n.tr("topbar.tablet_tabs_desc", "Multi-tab strip on large tablet screens"),
                                    checked = activeProfile.tabSession.tabsEnabled,
                                    onCheckedChange = { enabled ->
                                        scope.launch {
                                            repo.updateStudioState { st ->
                                                st.copy(
                                                    profiles = st.profiles.map { p ->
                                                        if (p.id != st.activeProfileId) p
                                                        else p.copy(tabSession = p.tabSession.copy(tabsEnabled = enabled))
                                                    },
                                                )
                                            }
                                        }
                                    },
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(VesselI18n.tr("settings.home_section_view", "Home section layout"), modifier = Modifier.weight(1f))
                                Box {
                                    val sectionViewOptions = listOf(
                                        "rail" to VesselI18n.tr("home.view_rail", "Rail"),
                                        "grid" to VesselI18n.tr("home.view_grid", "Grid"),
                                        "compact_list" to VesselI18n.tr("home.view_compact_list", "List"),
                                    )
                                    val sectionViewLabel = sectionViewOptions.firstOrNull { it.first == prefs.home.sectionViewMode }?.second
                                        ?: VesselI18n.tr("home.view_rail", "Rail")
                                    VesselOutlinedButton(onClick = { showSectionViewMenu = true }, height = tokens.compactButtonHeight) {
                                        Text(sectionViewLabel, style = MaterialTheme.typography.labelMedium)
                                    }
                                    DropdownMenu(expanded = showSectionViewMenu, onDismissRequest = { showSectionViewMenu = false }) {
                                        sectionViewOptions.forEach { (key, txt) ->
                                            DropdownMenuItem(
                                                text = { Text(txt) },
                                                onClick = {
                                                    showSectionViewMenu = false
                                                    scope.launch { repo.updateUiPreferences { cur -> cur.copy(home = cur.home.copy(sectionViewMode = key)) } }
                                                },
                                            )
                                        }
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(VesselI18n.tr("settings.episode_layout", "Episode list view"), modifier = Modifier.weight(1f))
                                Box {
                                    val epLayoutOptions = listOf(
                                        "grid_cards" to VesselI18n.tr("details.layout_grid", "Grid"),
                                        "detailed_list" to VesselI18n.tr("details.layout_detailed", "Detailed"),
                                        "compact_rows" to VesselI18n.tr("details.layout_compact", "Compact"),
                                    )
                                    val epLayoutLabel = epLayoutOptions.firstOrNull { it.first == prefs.details.episodeLayout }?.second
                                        ?: VesselI18n.tr("details.layout_grid", "Grid")
                                    VesselOutlinedButton(onClick = { showEpisodeLayoutMenu = true }, height = tokens.compactButtonHeight) {
                                        Text(epLayoutLabel, style = MaterialTheme.typography.labelMedium)
                                    }
                                    DropdownMenu(expanded = showEpisodeLayoutMenu, onDismissRequest = { showEpisodeLayoutMenu = false }) {
                                        epLayoutOptions.forEach { (key, txt) ->
                                            DropdownMenuItem(
                                                text = { Text(txt) },
                                                onClick = {
                                                    showEpisodeLayoutMenu = false
                                                    scope.launch { repo.updateUiPreferences { cur -> cur.copy(details = cur.details.copy(episodeLayout = key)) } }
                                                },
                                            )
                                        }
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(VesselI18n.tr("settings.play_click"), modifier = Modifier.weight(1f))
                                Box {
                                    val label = if (prefs.playback.clickBehavior == "always_ask_source") {
                                        VesselI18n.tr("settings.play_ask")
                                    } else {
                                        VesselI18n.tr("settings.play_quick")
                                    }
                                    VesselOutlinedButton(onClick = { showPlayClickMenu = true }, height = tokens.compactButtonHeight) {
                                        Text(label, style = MaterialTheme.typography.labelMedium)
                                    }
                                    DropdownMenu(expanded = showPlayClickMenu, onDismissRequest = { showPlayClickMenu = false }) {
                                        listOf(
                                            "quick_start_best" to VesselI18n.tr("settings.play_quick"),
                                            "always_ask_source" to VesselI18n.tr("settings.play_ask"),
                                        ).forEach { (key, txt) ->
                                            DropdownMenuItem(
                                                text = { Text(txt) },
                                                onClick = {
                                                    showPlayClickMenu = false
                                                    scope.launch { repo.updateUiPreferences { cur -> cur.copy(playback = cur.playback.copy(clickBehavior = key)) } }
                                                },
                                            )
                                        }
                                    }
                                }
                            }

                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = VesselI18n.tr("settings.completion_remaining_min", "Mark episode watched (remaining min)"),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                )
                                Text(
                                    text = VesselI18n.tr("settings.completion_remaining_min_desc", "Automatically mark an episode as completed when this many minutes remain."),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.textMuted,
                                )
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf(0, 1, 2, 3, 5, 8, 10).forEach { mins ->
                                        val lbl = if (mins == 0) {
                                            VesselI18n.tr("settings.completion_remaining_off", "Off")
                                        } else {
                                            "$mins ${VesselI18n.tr("common.minutes_short", "m")}"
                                        }
                                        VesselFilterChip(
                                            selected = prefs.playback.completionRemainingMinutes == mins,
                                            onClick = {
                                                scope.launch {
                                                    repo.updateUiPreferences { cur ->
                                                        cur.copy(playback = cur.playback.copy(completionRemainingMinutes = mins))
                                                    }
                                                }
                                            },
                                            label = lbl,
                                        )
                                    }
                                }
                            }

                            VesselSwitchRow(
                                title = VesselI18n.tr("settings.auto_delete_watched_downloads", "Auto-delete watched downloads"),
                                subtitle = VesselI18n.tr("settings.auto_delete_watched_downloads_desc", "Automatically remove offline files once marked completed."),
                                checked = prefs.playback.autoDeleteWatchedDownloads,
                                onCheckedChange = { enabled ->
                                    scope.launch {
                                        repo.updateUiPreferences { cur ->
                                            cur.copy(playback = cur.playback.copy(autoDeleteWatchedDownloads = enabled))
                                        }
                                    }
                                },
                            )

                            VesselSwitchRow(
                                title = VesselI18n.tr("settings.show_search_trends", "Show trending chips in Search"),
                                subtitle = VesselI18n.tr("settings.show_search_trends_desc", "Show quick popular suggestions when search is empty."),
                                checked = prefs.showSearchTrends,
                                onCheckedChange = { enabled ->
                                    scope.launch {
                                        repo.updateUiPreferences { cur ->
                                            cur.copy(showSearchTrends = enabled)
                                        }
                                    }
                                },
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(VesselI18n.tr("settings.android_player_engine"), modifier = Modifier.weight(1f))
                                Box {
                                    val engineLabel = when (prefs.playback.androidPlayerEngine) {
                                        "mpvkit" -> VesselI18n.tr("settings.engine_mpvkit")
                                        "exoplayer" -> VesselI18n.tr("settings.engine_exoplayer")
                                        else -> VesselI18n.tr("settings.engine_auto")
                                    }
                                    VesselOutlinedButton(onClick = { showPlayerEngineMenu = true }, height = tokens.compactButtonHeight) {
                                        Text(engineLabel, style = MaterialTheme.typography.labelMedium)
                                    }
                                    DropdownMenu(expanded = showPlayerEngineMenu, onDismissRequest = { showPlayerEngineMenu = false }) {
                                        listOf(
                                            "auto" to VesselI18n.tr("settings.engine_auto"),
                                            "mpvkit" to VesselI18n.tr("settings.engine_mpvkit"),
                                            "exoplayer" to VesselI18n.tr("settings.engine_exoplayer"),
                                        ).forEach { (key, txt) ->
                                            DropdownMenuItem(
                                                text = { Text(txt) },
                                                onClick = {
                                                    showPlayerEngineMenu = false
                                                    scope.launch { repo.updateUiPreferences { cur -> cur.copy(playback = cur.playback.copy(androidPlayerEngine = key)) } }
                                                },
                                            )
                                        }
                                    }
                                }
                            }

                            VesselSwitchRow(
                                title = VesselI18n.tr("home.continue_watching"),
                                checked = prefs.home.showContinueWatching,
                                onCheckedChange = { v ->
                                    scope.launch { repo.updateUiPreferences { cur -> cur.copy(home = cur.home.copy(showContinueWatching = v)) } }
                                },
                            )

                            VesselSwitchRow(
                                title = VesselI18n.tr("settings.show_rating_chip"),
                                checked = prefs.cards.showRating,
                                onCheckedChange = { v ->
                                    scope.launch { repo.updateUiPreferences { cur -> cur.copy(cards = cur.cards.copy(showRating = v)) } }
                                },
                            )

                            VesselSwitchRow(
                                title = VesselI18n.tr("settings.spoiler_free"),
                                checked = prefs.details.hideEpisodeOverviews,
                                onCheckedChange = { v ->
                                    scope.launch {
                                        repo.updateUiPreferences { cur ->
                                            cur.copy(details = cur.details.copy(hideEpisodeOverviews = v, hideEpisodeThumbnails = v))
                                        }
                                    }
                                },
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(VesselI18n.tr("settings.card_aspect_ratio"), modifier = Modifier.weight(1f))
                                Box {
                                    val ratioOptions = listOf(
                                        "poster_2x3" to VesselI18n.tr("settings.ratio_2x3"),
                                        "portrait_3x4" to VesselI18n.tr("settings.ratio_3x4"),
                                        "portrait_4x5" to VesselI18n.tr("settings.ratio_4x5"),
                                        "square" to VesselI18n.tr("settings.ratio_1x1"),
                                        "classic_4x3" to VesselI18n.tr("settings.ratio_4x3"),
                                        "wide_16x9" to VesselI18n.tr("settings.ratio_16x9"),
                                        "cinema_21x9" to VesselI18n.tr("settings.ratio_21x9"),
                                    )
                                    val activeAspectKey = when (prefs.cards.aspectRatio) {
                                        "wide16x9" -> "wide_16x9"
                                        "poster2x3" -> "poster_2x3"
                                        else -> prefs.cards.aspectRatio
                                    }
                                    val label = ratioOptions.firstOrNull { it.first == activeAspectKey }?.second
                                        ?: VesselI18n.tr("settings.ratio_2x3")
                                    VesselOutlinedButton(onClick = { showAspectMenu = true }, height = tokens.compactButtonHeight) {
                                        Text(label, style = MaterialTheme.typography.labelMedium)
                                    }
                                    DropdownMenu(expanded = showAspectMenu, onDismissRequest = { showAspectMenu = false }) {
                                        ratioOptions.forEach { (key, txt) ->
                                            DropdownMenuItem(
                                                text = { Text(txt) },
                                                onClick = {
                                                    showAspectMenu = false
                                                    scope.launch { repo.updateUiPreferences { cur -> cur.copy(cards = cur.cards.copy(aspectRatio = key)) } }
                                                },
                                            )
                                        }
                                    }
                                }
                            }

                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        "${VesselI18n.tr("settings.card_size", "Card size")}: ${prefs.cards.scalePercent.coerceIn(70, 150)}%",
                                        modifier = Modifier.weight(1f),
                                    )
                                    if (prefs.cards.scalePercent != 100) {
                                        VesselTextButton(
                                            onClick = {
                                                scope.launch {
                                                    repo.updateUiPreferences { cur ->
                                                        cur.copy(cards = cur.cards.copy(scalePercent = 100))
                                                    }
                                                }
                                            },
                                        ) {
                                            Text("100%")
                                        }
                                    }
                                }
                                VesselSlider(
                                    value = prefs.cards.scalePercent.coerceIn(70, 150).toFloat(),
                                    onValueChange = { raw ->
                                        val snapped = ((raw / 5f).toInt() * 5).coerceIn(70, 150)
                                        if (snapped != prefs.cards.scalePercent) {
                                            scope.launch {
                                                repo.updateUiPreferences { cur ->
                                                    cur.copy(cards = cur.cards.copy(scalePercent = snapped))
                                                }
                                            }
                                        }
                                    },
                                    valueRange = 70f..150f,
                                    steps = 15,
                                    keyStep = 5f,
                                )
                            }

                            HorizontalDivider(color = palette.border.copy(alpha = 0.35f))

                            // Subtitle Styling + Live Preview Box (with 1-tap Light/Dark background toggle)
                            var subPreviewLight by remember { mutableStateOf(false) }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(VesselI18n.tr("settings.subtitles_title"), fontWeight = FontWeight.Bold)
                                VesselCompactIconButton(
                                    size = 32.dp,
                                    containerColor = palette.bgElevated,
                                    onClick = { subPreviewLight = !subPreviewLight },
                                ) {
                                    Icon(
                                        imageVector = if (subPreviewLight) Icons.Default.DarkMode else Icons.Default.LightMode,
                                        contentDescription = VesselI18n.tr("subtitles.toggle_preview_bg", "Toggle preview background"),
                                        tint = palette.accent,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }
                            val sub = prefs.subtitles
                            val previewColor = parseHexColor(sub.textColor, Color.White)
                            val previewBgBase = parseHexColor(sub.backgroundColor, Color(0xFF080A10))
                            val previewBgAlpha = (sub.backgroundOpacity.coerceIn(0, 100) / 100f)
                            val previewBg = if (sub.outlineStyle == "none" || previewBgAlpha <= 0.01f) Color.Transparent else previewBgBase.copy(alpha = previewBgAlpha)
                            val previewOutlineColor = parseHexColor(sub.outlineColor, Color.Black)
                            val previewShadowAlpha = (sub.shadowOpacity.coerceIn(0, 100) / 100f)
                            val previewShadow = if (sub.outlineStyle == "none") null else androidx.compose.ui.graphics.Shadow(
                                color = previewOutlineColor.copy(alpha = previewShadowAlpha),
                                offset = androidx.compose.ui.geometry.Offset(sub.outlineSizePx.coerceIn(0, 8).toFloat(), sub.outlineSizePx.coerceIn(0, 8).toFloat()),
                                blurRadius = sub.shadowBlurPx.coerceIn(0, 16).toFloat().coerceAtLeast(1f),
                            )
                            val previewFontSp = (sub.fontSizePx.coerceIn(14, 52) * 0.58f).coerceIn(12f, 24f)
                            val previewLineHeightFactor = (sub.lineHeightPct.coerceIn(95, 160) / 100f)
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(104.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (subPreviewLight) Color(0xFFE8ECF5) else Color(0xFF10121A))
                                    .padding(horizontal = 12.dp)
                                    .padding(bottom = (sub.bottomOffsetPx / 12).coerceIn(4, 24).dp),
                                contentAlignment = Alignment.BottomCenter,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(sub.boxCornerRadiusPx.coerceIn(0, 24).dp))
                                        .background(previewBg)
                                        .padding(
                                            horizontal = sub.boxPaddingXPx.coerceIn(0, 32).dp,
                                            vertical = sub.boxPaddingYPx.coerceIn(0, 20).dp,
                                        ),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = "${VesselI18n.tr("subtitles.preview_sample", "Sample Subtitle Line")}\n${VesselI18n.tr("subtitles.preview_sample_2", "Second line preview")}",
                                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                        style = androidx.compose.ui.text.TextStyle(
                                            color = previewColor,
                                            fontSize = previewFontSp.sp,
                                            lineHeight = (previewFontSp * previewLineHeightFactor).sp,
                                            letterSpacing = (sub.letterSpacingPct.coerceIn(-5, 20) * 0.08f).sp,
                                            fontWeight = if (sub.bold) FontWeight.Bold else FontWeight.SemiBold,
                                            fontFamily = when (sub.fontFamily) {
                                                "serif" -> FontFamily.Serif
                                                "monospace" -> FontFamily.Monospace
                                                else -> FontFamily.SansSerif
                                            },
                                            shadow = previewShadow,
                                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                            platformStyle = androidx.compose.ui.text.PlatformTextStyle(includeFontPadding = false),
                                        ),
                                    )
                                }
                            }

                            Text("${VesselI18n.tr("subtitles.font_size")}: ${sub.fontSizePx}px", style = MaterialTheme.typography.labelMedium)
                            VesselSlider(
                                value = sub.fontSizePx.toFloat(),
                                onValueChange = { v ->
                                    scope.launch { repo.updateUiPreferences { cur -> cur.copy(subtitles = cur.subtitles.copy(fontSizePx = v.toInt())) } }
                                },
                                valueRange = 16f..52f,
                                keyStep = 2f,
                            )

                            Text("${VesselI18n.tr("subtitles.bg_opacity")}: ${sub.backgroundOpacity}%", style = MaterialTheme.typography.labelMedium)
                            VesselSlider(
                                value = sub.backgroundOpacity.toFloat(),
                                onValueChange = { v ->
                                    scope.launch { repo.updateUiPreferences { cur -> cur.copy(subtitles = cur.subtitles.copy(backgroundOpacity = v.toInt())) } }
                                },
                                valueRange = 0f..100f,
                                keyStep = 5f,
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(VesselI18n.tr("subtitles.outline_style"))
                                Box {
                                    val styleLabel = when (sub.outlineStyle) {
                                        "shadow" -> VesselI18n.tr("subtitles.style_shadow")
                                        "box" -> VesselI18n.tr("subtitles.style_box")
                                        "none" -> VesselI18n.tr("subtitles.style_none")
                                        else -> VesselI18n.tr("subtitles.style_outline")
                                    }
                                    VesselOutlinedButton(onClick = { showSubOutlineMenu = true }, height = tokens.compactButtonHeight) {
                                        Text(styleLabel, style = MaterialTheme.typography.labelMedium)
                                    }
                                    DropdownMenu(expanded = showSubOutlineMenu, onDismissRequest = { showSubOutlineMenu = false }) {
                                        listOf(
                                            "outline" to VesselI18n.tr("subtitles.style_outline"),
                                            "shadow" to VesselI18n.tr("subtitles.style_shadow"),
                                            "box" to VesselI18n.tr("subtitles.style_box"),
                                            "none" to VesselI18n.tr("subtitles.style_none"),
                                        ).forEach { (styleKey, styleText) ->
                                            DropdownMenuItem(
                                                text = { Text(styleText) },
                                                onClick = {
                                                    showSubOutlineMenu = false
                                                    scope.launch { repo.updateUiPreferences { cur -> cur.copy(subtitles = cur.subtitles.copy(outlineStyle = styleKey)) } }
                                                },
                                            )
                                        }
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(VesselI18n.tr("subtitles.font_family"))
                                Box {
                                    val fontLabel = when (sub.fontFamily) {
                                        "rounded" -> VesselI18n.tr("subtitles.font_rounded")
                                        "serif" -> VesselI18n.tr("subtitles.font_serif")
                                        "monospace" -> VesselI18n.tr("subtitles.font_mono")
                                        else -> VesselI18n.tr("subtitles.font_sans")
                                    }
                                    VesselOutlinedButton(onClick = { showSubFontMenu = true }, height = tokens.compactButtonHeight) {
                                        Text(fontLabel, style = MaterialTheme.typography.labelMedium)
                                    }
                                    DropdownMenu(expanded = showSubFontMenu, onDismissRequest = { showSubFontMenu = false }) {
                                        listOf(
                                            "system-ui" to VesselI18n.tr("subtitles.font_sans"),
                                            "rounded" to VesselI18n.tr("subtitles.font_rounded"),
                                            "serif" to VesselI18n.tr("subtitles.font_serif"),
                                            "monospace" to VesselI18n.tr("subtitles.font_mono"),
                                        ).forEach { (famKey, famLabel) ->
                                            DropdownMenuItem(
                                                text = { Text(famLabel) },
                                                onClick = {
                                                    showSubFontMenu = false
                                                    scope.launch { repo.updateUiPreferences { cur -> cur.copy(subtitles = cur.subtitles.copy(fontFamily = famKey)) } }
                                                },
                                            )
                                        }
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(VesselI18n.tr("subtitles.text_color"))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf("#ffffff", "#fde047", "#67e8f9", "#f9a8d4", "#a7f3d0").forEach { hex ->
                                        val selected = sub.textColor.equals(hex, ignoreCase = true)
                                        Box(
                                            modifier = Modifier
                                                .size(26.dp)
                                                .clip(CircleShape)
                                                .background(parseHexColor(hex, Color.White))
                                                .border(
                                                    width = if (selected) 2.dp else 1.dp,
                                                    color = if (selected) palette.accent else palette.border,
                                                    shape = CircleShape,
                                                )
                                                .vesselFocusBorder(CircleShape)
                                                .clickable {
                                                    scope.launch { repo.updateUiPreferences { cur -> cur.copy(subtitles = cur.subtitles.copy(textColor = hex)) } }
                                                },
                                        )
                                    }
                                }
                            }

                            VesselSwitchRow(
                                title = VesselI18n.tr("subtitles.bold"),
                                checked = sub.bold,
                                onCheckedChange = { b ->
                                    scope.launch { repo.updateUiPreferences { cur -> cur.copy(subtitles = cur.subtitles.copy(bold = b)) } }
                                },
                            )

                            Text("${VesselI18n.tr("subtitles.box_corner_radius", "Box corner radius")}: ${sub.boxCornerRadiusPx}px", style = MaterialTheme.typography.labelMedium)
                            VesselSlider(
                                value = sub.boxCornerRadiusPx.coerceIn(0, 24).toFloat(),
                                onValueChange = { v ->
                                    scope.launch { repo.updateUiPreferences { cur -> cur.copy(subtitles = cur.subtitles.copy(boxCornerRadiusPx = v.toInt())) } }
                                },
                                valueRange = 0f..24f,
                                keyStep = 2f,
                            )

                            Text("${VesselI18n.tr("subtitles.box_padding_x", "Box horizontal padding")}: ${sub.boxPaddingXPx}px", style = MaterialTheme.typography.labelMedium)
                            VesselSlider(
                                value = sub.boxPaddingXPx.coerceIn(0, 32).toFloat(),
                                onValueChange = { v ->
                                    scope.launch { repo.updateUiPreferences { cur -> cur.copy(subtitles = cur.subtitles.copy(boxPaddingXPx = v.toInt())) } }
                                },
                                valueRange = 0f..32f,
                                keyStep = 2f,
                            )

                            Text("${VesselI18n.tr("subtitles.box_padding_y", "Box vertical padding")}: ${sub.boxPaddingYPx}px", style = MaterialTheme.typography.labelMedium)
                            VesselSlider(
                                value = sub.boxPaddingYPx.coerceIn(0, 20).toFloat(),
                                onValueChange = { v ->
                                    scope.launch { repo.updateUiPreferences { cur -> cur.copy(subtitles = cur.subtitles.copy(boxPaddingYPx = v.toInt())) } }
                                },
                                valueRange = 0f..20f,
                                keyStep = 2f,
                            )

                            Text("${VesselI18n.tr("subtitles.outline_size", "Outline / edge size")}: ${sub.outlineSizePx}px", style = MaterialTheme.typography.labelMedium)
                            VesselSlider(
                                value = sub.outlineSizePx.coerceIn(0, 8).toFloat(),
                                onValueChange = { v ->
                                    scope.launch { repo.updateUiPreferences { cur -> cur.copy(subtitles = cur.subtitles.copy(outlineSizePx = v.toInt())) } }
                                },
                                valueRange = 0f..8f,
                                keyStep = 1f,
                            )

                            Text("${VesselI18n.tr("subtitles.shadow_blur", "Shadow softness")}: ${sub.shadowBlurPx}px", style = MaterialTheme.typography.labelMedium)
                            VesselSlider(
                                value = sub.shadowBlurPx.coerceIn(0, 16).toFloat(),
                                onValueChange = { v ->
                                    scope.launch { repo.updateUiPreferences { cur -> cur.copy(subtitles = cur.subtitles.copy(shadowBlurPx = v.toInt())) } }
                                },
                                valueRange = 0f..16f,
                                keyStep = 2f,
                            )

                            Text("${VesselI18n.tr("subtitles.shadow_opacity", "Shadow strength")}: ${sub.shadowOpacity}%", style = MaterialTheme.typography.labelMedium)
                            VesselSlider(
                                value = sub.shadowOpacity.coerceIn(0, 100).toFloat(),
                                onValueChange = { v ->
                                    scope.launch { repo.updateUiPreferences { cur -> cur.copy(subtitles = cur.subtitles.copy(shadowOpacity = v.toInt())) } }
                                },
                                valueRange = 0f..100f,
                                keyStep = 10f,
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(VesselI18n.tr("subtitles.bg_color", "Background color"))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf("#080a10", "#000000", "#1e1e2e", "#1a1625", "#0f172a").forEach { hex ->
                                        val selected = sub.backgroundColor.equals(hex, ignoreCase = true)
                                        Box(
                                            modifier = Modifier
                                                .size(26.dp)
                                                .clip(CircleShape)
                                                .background(parseHexColor(hex, Color.Black))
                                                .border(
                                                    width = if (selected) 2.dp else 1.dp,
                                                    color = if (selected) palette.accent else palette.border,
                                                    shape = CircleShape,
                                                )
                                                .vesselFocusBorder(CircleShape)
                                                .clickable {
                                                    scope.launch { repo.updateUiPreferences { cur -> cur.copy(subtitles = cur.subtitles.copy(backgroundColor = hex)) } }
                                                },
                                        )
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(VesselI18n.tr("subtitles.outline_color", "Outline / shadow color"))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf("#000000", "#1e1e2e", "#ffffff", "#fde047").forEach { hex ->
                                        val selected = sub.outlineColor.equals(hex, ignoreCase = true)
                                        Box(
                                            modifier = Modifier
                                                .size(26.dp)
                                                .clip(CircleShape)
                                                .background(parseHexColor(hex, Color.Black))
                                                .border(
                                                    width = if (selected) 2.dp else 1.dp,
                                                    color = if (selected) palette.accent else palette.border,
                                                    shape = CircleShape,
                                                )
                                                .vesselFocusBorder(CircleShape)
                                                .clickable {
                                                    scope.launch { repo.updateUiPreferences { cur -> cur.copy(subtitles = cur.subtitles.copy(outlineColor = hex)) } }
                                                },
                                        )
                                    }
                                }
                            }

                            Text("${VesselI18n.tr("subtitles.letter_spacing", "Letter spacing")}: ${sub.letterSpacingPct}", style = MaterialTheme.typography.labelMedium)
                            VesselSlider(
                                value = sub.letterSpacingPct.coerceIn(-5, 20).toFloat(),
                                onValueChange = { v ->
                                    scope.launch { repo.updateUiPreferences { cur -> cur.copy(subtitles = cur.subtitles.copy(letterSpacingPct = v.toInt())) } }
                                },
                                valueRange = -5f..20f,
                                keyStep = 1f,
                            )

                            Text("${VesselI18n.tr("subtitles.line_height", "Line spacing")}: ${sub.lineHeightPct}%", style = MaterialTheme.typography.labelMedium)
                            VesselSlider(
                                value = sub.lineHeightPct.coerceIn(95, 160).toFloat(),
                                onValueChange = { v ->
                                    scope.launch { repo.updateUiPreferences { cur -> cur.copy(subtitles = cur.subtitles.copy(lineHeightPct = v.toInt())) } }
                                },
                                valueRange = 95f..160f,
                                keyStep = 5f,
                            )
                        }
                    }
                }
            }

            SettingsSubSection.PLAYBACK_PRIVACY -> {
                engineInfo?.let { info ->
                    item {
                        Surface(shape = RoundedCornerShape(14.dp), color = palette.bgSurface) {
                            Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                VesselSwitchRow(
                                    title = VesselI18n.tr("settings.always_proxy"),
                                    checked = info.alwaysProxy,
                                    onCheckedChange = { scope.launch { repo.setAlwaysProxy(it) } },
                                )

                                VesselSwitchRow(
                                    title = VesselI18n.tr("settings.metadata_enabled"),
                                    subtitle = VesselI18n.tr("settings.metadata_desc"),
                                    checked = info.metadataEnabled,
                                    onCheckedChange = { scope.launch { repo.setMetadataEnabled(it) } },
                                )

                                VesselOutlinedTextField(
                                    value = tmdbKey,
                                    onValueChange = { tmdbKey = it },
                                    label = { Text(VesselI18n.tr("settings.tmdb_key")) },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth().vesselDpadInputEscape(isTextEmpty = tmdbKey.isEmpty()),
                                )
                                VesselOutlinedTextField(
                                    value = simklClientId,
                                    onValueChange = { simklClientId = it },
                                    label = { Text(VesselI18n.tr("settings.simkl_client_id")) },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth().vesselDpadInputEscape(isTextEmpty = simklClientId.isEmpty()),
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    VesselButton(onClick = {
                                        scope.launch {
                                            repo.setTmdbApiKey(tmdbKey.ifBlank { null })
                                            repo.setSimklClientId(simklClientId.ifBlank { null })
                                            tmdbKey = ""
                                            simklClientId = ""
                                            repo.notify(VesselI18n.tr("settings.tmdb_saved"))
                                        }
                                    }) {
                                        Text(VesselI18n.tr("settings.save_api_key"))
                                    }
                                    VesselOutlinedButton(onClick = {
                                        scope.launch {
                                            repo.clearRuntimeCaches()
                                            repo.notify(VesselI18n.tr("settings.caches_cleared"))
                                        }
                                    }) {
                                        Icon(Icons.Default.CleaningServices, contentDescription = null, modifier = Modifier.size(15.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(VesselI18n.tr("settings.clear_cache"))
                                    }
                                }

                                Text("${VesselI18n.tr("settings.root_label")}: ${info.rootDir}", style = MaterialTheme.typography.labelSmall, color = palette.textMuted)
                                Text("${VesselI18n.tr("settings.downloads_label")}: ${info.downloadsDir}", style = MaterialTheme.typography.labelSmall, color = palette.textMuted)
                                Text("${VesselI18n.tr("settings.proxy_label")}: ${info.proxyBaseUrl}", style = MaterialTheme.typography.labelSmall, color = palette.textMuted)
                            }
                        }
                    }
                }
            }

            SettingsSubSection.TOP_BAR_NAV -> {
                item {
                    val studioState by repo.studioState.collectAsState()
                    val activeProf = studioState.profiles.firstOrNull { it.id == studioState.activeProfileId }
                        ?: studioState.profiles.firstOrNull()
                    val topBar = activeProf?.mobileBlueprint?.topBar ?: dev.falsis.vessel.data.TopBarConfig()
                    fun saveTopBar(transform: (dev.falsis.vessel.data.TopBarConfig) -> dev.falsis.vessel.data.TopBarConfig) {
                        scope.launch {
                            repo.updateStudioState { st ->
                                val targetId = st.profiles.firstOrNull { it.id == st.activeProfileId }?.id
                                    ?: st.profiles.firstOrNull()?.id
                                    ?: return@updateStudioState st
                                st.copy(
                                    profiles = st.profiles.map { p ->
                                        if (p.id == targetId) {
                                            p.copy(mobileBlueprint = p.mobileBlueprint.copy(topBar = transform(p.mobileBlueprint.topBar)))
                                        } else p
                                    },
                                )
                            }
                        }
                    }
                    Surface(shape = RoundedCornerShape(14.dp), color = palette.bgSurface) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Text(VesselI18n.tr("v066.top_bar_nav"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            VesselSwitchRow(
                                title = VesselI18n.tr("topbar.title", "Top Bar"),
                                subtitle = VesselI18n.tr("v066.top_bar_nav_desc"),
                                checked = topBar.enabled,
                                onCheckedChange = { enabled -> saveTopBar { it.copy(enabled = enabled) } },
                            )
                            Text(
                                VesselI18n.tr("topbar.scroll_behavior", "Scroll Behavior"),
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.textMuted,
                            )
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(
                                    "enter_always" to VesselI18n.tr("topbar.scroll_auto_hide", "Auto Hide"),
                                    "pinned" to VesselI18n.tr("topbar.scroll_pinned", "Pinned"),
                                    "hidden" to VesselI18n.tr("topbar.scroll_hidden", "Hidden"),
                                ).forEach { (key, label) ->
                                    VesselFilterChip(
                                        selected = topBar.scrollBehavior == key,
                                        onClick = { saveTopBar { it.copy(scrollBehavior = key) } },
                                        label = label,
                                    )
                                }
                            }
                            Text(
                                VesselI18n.tr("topbar.quick_actions", "Quick Actions"),
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.textMuted,
                            )
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(
                                    "search" to VesselI18n.tr("nav.search"),
                                    "feeds" to VesselI18n.tr("topbar.action_feeds", "Feeds"),
                                    "downloads" to VesselI18n.tr("nav.downloads"),
                                    "extensions" to VesselI18n.tr("nav.extensions"),
                                    "refresh" to VesselI18n.tr("common.refresh", "Refresh"),
                                ).forEach { (act, label) ->
                                    val on = topBar.actions.contains(act)
                                    VesselFilterChip(
                                        selected = on,
                                        onClick = {
                                            saveTopBar { cur ->
                                                val nextActs = if (cur.actions.contains(act)) cur.actions - act else cur.actions + act
                                                cur.copy(actions = nextActs)
                                            }
                                        },
                                        label = label,
                                    )
                                }
                            }
                            HorizontalDivider(color = palette.border.copy(alpha = 0.35f))
                            Text(VesselI18n.tr("settings.nav_layout"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(
                                    "standard" to VesselI18n.tr("settings.nav_standard"),
                                    "floating_bottom" to VesselI18n.tr("settings.layout_floating_bottom"),
                                ).forEach { (key, label) ->
                                    VesselFilterChip(
                                        selected = prefs.shell.mobileNavLayout == key,
                                        onClick = {
                                            scope.launch {
                                                repo.updateUiPreferences { cur ->
                                                    cur.copy(shell = cur.shell.copy(mobileNavLayout = key))
                                                }
                                            }
                                        },
                                        label = label,
                                    )
                                }
                            }
                            if (!LocalIsTvDevice.current && !LocalIsTvLayout.current) {
                                Text(
                                    VesselI18n.tr("settings.top_bar_layout", "Top Bar Layout"),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    listOf(
                                        "standard" to VesselI18n.tr("settings.nav_standard", "Standard"),
                                        "floating" to VesselI18n.tr("settings.layout_floating_top", "Floating Top Bar"),
                                    ).forEach { (key, label) ->
                                        VesselFilterChip(
                                            selected = prefs.shell.mobileTopBarLayout == key,
                                            onClick = {
                                                scope.launch {
                                                    repo.updateUiPreferences { cur ->
                                                        cur.copy(shell = cur.shell.copy(mobileTopBarLayout = key))
                                                    }
                                                }
                                            },
                                            label = label,
                                        )
                                    }
                                }
                            }
                            HorizontalDivider(color = palette.border.copy(alpha = 0.35f))
                            Text(VesselI18n.tr("settings.tv_nav_layout"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(
                                    "collapsed_rail" to VesselI18n.tr("settings.tv_layout_collapsed"),
                                    "expanded_sidebar" to VesselI18n.tr("settings.tv_layout_expanded"),
                                    "pinned_sidebar" to VesselI18n.tr("settings.tv_layout_pinned"),
                                    "top_navbar" to VesselI18n.tr("settings.tv_layout_top"),
                                ).forEach { (key, label) ->
                                    VesselFilterChip(
                                        selected = prefs.shell.tvNavLayout == key,
                                        onClick = {
                                            scope.launch {
                                                repo.updateUiPreferences { cur ->
                                                    cur.copy(shell = cur.shell.copy(tvNavLayout = key))
                                                }
                                            }
                                        },
                                        label = label,
                                    )
                                }
                            }
                            if (activeProf != null) {
                                HorizontalDivider(color = palette.border.copy(alpha = 0.35f))
                                VesselSwitchRow(
                                    title = VesselI18n.tr("topbar.tablet_tabs", "Tablet Browser Tabs"),
                                    subtitle = VesselI18n.tr("topbar.tablet_tabs_desc", "Multi-tab strip on large tablet screens"),
                                    checked = activeProf.tabSession.tabsEnabled,
                                    onCheckedChange = { enabled ->
                                        scope.launch {
                                            repo.updateStudioState { st ->
                                                val targetId = st.profiles.firstOrNull { it.id == st.activeProfileId }?.id
                                                    ?: st.profiles.firstOrNull()?.id
                                                    ?: return@updateStudioState st
                                                st.copy(
                                                    profiles = st.profiles.map { p ->
                                                        if (p.id == targetId) p.copy(tabSession = p.tabSession.copy(tabsEnabled = enabled)) else p
                                                    },
                                                )
                                            }
                                        }
                                    },
                                )
                            }
                        }
                    }
                }
            }

            SettingsSubSection.SHORTCUTS_TV -> {
                item {
                    dev.falsis.vessel.ui.components.AutomationBuilderSection(repo = repo)
                }
            }

            SettingsSubSection.DEBRID -> {
                item { DebridSettingsSection(repo = repo) }
            }

            SettingsSubSection.CLOUD_SYNC -> {
                item { CloudSyncSection(repo = repo) }
            }

            SettingsSubSection.WATCH_TRACKERS -> {
                item { WatchTrackersSection(repo = repo) }
            }
        }
    }
}
