package dev.falsis.vessel.ui.screens

import androidx.activity.compose.BackHandler
import dev.falsis.vessel.data.PlaybackPreferences
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Layers
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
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
import dev.falsis.vessel.ui.components.rememberSafeCoroutineScope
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
import dev.falsis.vessel.ui.components.DetailsEpisodesPreviewSkeleton
import dev.falsis.vessel.ui.components.HomeAppearancePreviewSkeleton
import dev.falsis.vessel.ui.components.TvNavPreviewSkeleton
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
    PLAYBACK_MEDIA,
    PLAYBACK_PRIVACY,
    BACKUPS_UPDATES,
    NOTIFICATIONS,
    DEBRID,
    CLOUD_SYNC,
    WATCH_TRACKERS,
}

@Composable
private fun SettingsGroupHeader(title: String) {
    val palette = LocalVesselPalette.current
    Text(
        text = title.uppercase(),
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.Bold,
        color = palette.accent,
        letterSpacing = 0.8.sp,
        modifier = Modifier.padding(start = 6.dp, top = 4.dp, bottom = 2.dp),
    )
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
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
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

@Composable
private fun ThemeSwatchesPreview() {
    val palette = LocalVesselPalette.current
    Surface(shape = RoundedCornerShape(12.dp), color = palette.bgElevated) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            listOf(palette.bgBase, palette.bgSurface, palette.accent, palette.success, palette.danger).forEach { c ->
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(c)
                        .border(1.dp, palette.border.copy(alpha = 0.6f), CircleShape),
                )
            }
            Spacer(Modifier.weight(1f))
            Surface(shape = RoundedCornerShape(999.dp), color = palette.accent.copy(alpha = 0.18f)) {
                Text(
                    text = "Aa 123",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = palette.accent,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                )
            }
        }
    }
}

@Composable
private fun NavBarPreviewMini(isFloatingBottom: Boolean, topBarEnabled: Boolean) {
    val palette = LocalVesselPalette.current
    Surface(shape = RoundedCornerShape(12.dp), color = palette.bgElevated) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (topBarEnabled) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(20.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(palette.bgSurface)
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Box(Modifier.width(44.dp).height(6.dp).clip(RoundedCornerShape(3.dp)).background(palette.accent.copy(alpha = 0.65f)))
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        repeat(3) {
                            Box(Modifier.size(8.dp).clip(CircleShape).background(palette.textMuted.copy(alpha = 0.5f)))
                        }
                    }
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(34.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(palette.bgBase.copy(alpha = 0.55f)),
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = if (isFloatingBottom) 24.dp else 0.dp)
                    .height(22.dp)
                    .clip(RoundedCornerShape(if (isFloatingBottom) 999.dp else 6.dp))
                    .background(palette.bgSurface)
                    .border(1.dp, palette.accent.copy(alpha = 0.35f), RoundedCornerShape(if (isFloatingBottom) 999.dp else 6.dp)),
            ) {
                Row(
                    modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Box(Modifier.size(width = 18.dp, height = 6.dp).clip(RoundedCornerShape(3.dp)).background(palette.accent))
                    repeat(3) {
                        Box(Modifier.size(width = 12.dp, height = 6.dp).clip(RoundedCornerShape(3.dp)).background(palette.textMuted.copy(alpha = 0.4f)))
                    }
                }
            }
        }
    }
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
    val scope = rememberSafeCoroutineScope(repo)
    val activeTheme by repo.activeTheme.collectAsState()
    val activeLocale by repo.locale.collectAsState()
    val plugins by repo.plugins.collectAsState()
    val prefs by repo.uiPreferences.collectAsState()
    val updateInfo by repo.updateInfo.collectAsState()
    val notifications by repo.notifications.collectAsState()
    val unreadNotifCount = remember(notifications) { notifications.count { !it.read } }
    val notifSummary = if (unreadNotifCount > 0) {
        VesselI18n.tr("notifications.unread_count", "{count} unread").replace("{count}", "$unreadNotifCount")
    } else {
        VesselI18n.tr("notifications.all_read", "All caught up")
    }

    var searchQuery by remember { mutableStateOf("") }
    val q = searchQuery.trim().lowercase()
    fun matches(vararg terms: String): Boolean =
        q.isEmpty() || terms.any { it.lowercase().contains(q) }

    val appearanceSummary = "${activeTheme.name} • ${VesselI18n.tr("languages.$activeLocale", activeLocale)}"
    val mediaSummary = buildString {
        append(if (prefs.playback.clickBehavior == "always_ask_source") VesselI18n.tr("settings.play_ask") else VesselI18n.tr("settings.play_quick"))
        if (prefs.playback.downloadNotificationsEnabled) append(" • ").append(VesselI18n.tr("settings.download_notifications"))
    }
    val updateBadge = if (updateInfo?.updateAvailable == true) {
        "${VesselI18n.tr("settings.update_available")} (v${updateInfo?.latestVersion})"
    } else {
        "v${BuildConfig.VERSION_NAME}"
    }

    data class SearchJump(val icon: ImageVector, val title: String, val subtitle: String, val keywords: String, val action: () -> Unit)
    val searchTargets = listOf(
        SearchJump(Icons.Default.Extension, VesselI18n.tr("nav.extensions"), "${plugins.count { it.enabled }} / ${plugins.size}", "eklenti extension plugin repo", onOpenExtensions),
        SearchJump(Icons.Default.Download, VesselI18n.tr("nav.downloads"), VesselI18n.tr("nav.downloads"), "indirme download offline çevrimdışı", onOpenDownloads),
        SearchJump(Icons.Default.Notifications, VesselI18n.tr("notifications.title"), notifSummary, "bildirim geçmiş notification history okundu okunmadı unread", { onOpenSubSection(SettingsSubSection.NOTIFICATIONS) }),
        SearchJump(Icons.Default.Palette, VesselI18n.tr("v066.appearance_theme_cards"), appearanceSummary, "görünüm tema dil theme locale material kart card devam continue altyazı subtitle hero", { onOpenSubSection(SettingsSubSection.UI_CUSTOMIZATION) }),
        SearchJump(Icons.Default.Language, VesselI18n.tr("settings.sub_theme_language"), appearanceSummary, "tema dil theme language json material you", { onOpenSubSection(SettingsSubSection.UI_CUSTOMIZATION) }),
        SearchJump(Icons.Default.Subtitles, VesselI18n.tr("settings.sub_subtitles"), "${prefs.subtitles.fontSizePx}px", "altyazı subtitle font renk kontur outline", { onOpenSubSection(SettingsSubSection.UI_CUSTOMIZATION) }),
        SearchJump(Icons.Default.Tune, VesselI18n.tr("v066.top_bar_nav"), VesselI18n.tr("v066.top_bar_nav_desc"), "gezinme çubuk üst bar alt bar nav top bar bottom bar sekme tab tv başlangıç", { onOpenSubSection(SettingsSubSection.TOP_BAR_NAV) }),
        SearchJump(Icons.Default.AutoAwesome, VesselI18n.tr("v066.shortcuts_title"), VesselI18n.tr("v066.shortcuts_desc"), "kestirme otomasyon shortcut automation", { onOpenSubSection(SettingsSubSection.SHORTCUTS_TV) }),
        SearchJump(Icons.Default.PlayArrow, VesselI18n.tr("settings.playback_downloads"), mediaSummary, "oynatma indirme bildirim çevrimdışı metadata playback notification offline auto delete", { onOpenSubSection(SettingsSubSection.PLAYBACK_MEDIA) }),
        SearchJump(Icons.Default.Notifications, VesselI18n.tr("settings.sub_downloads_notifs"), VesselI18n.tr("settings.sub_downloads_notifs_desc"), "bildirim notification indirme çevrimdışı metadata otomatik sil", { onOpenSubSection(SettingsSubSection.PLAYBACK_MEDIA) }),
        SearchJump(Icons.Default.CloudDownload, VesselI18n.tr("debrid.title"), VesselI18n.tr("debrid.subtitle"), "debrid real-debrid torbox alldebrid torrent", { onOpenSubSection(SettingsSubSection.DEBRID) }),
        SearchJump(Icons.Default.Cloud, VesselI18n.tr("sync.drive_title"), VesselI18n.tr("sync.drive_title"), "drive cloud sync bulut senkron", { onOpenSubSection(SettingsSubSection.CLOUD_SYNC) }),
        SearchJump(Icons.Default.Bookmark, VesselI18n.tr("sync.trackers_title"), VesselI18n.tr("sync.trackers_title"), "trakt anilist simkl tracker izleme", { onOpenSubSection(SettingsSubSection.WATCH_TRACKERS) }),
        SearchJump(Icons.Default.Security, VesselI18n.tr("settings.privacy_network"), VesselI18n.tr("settings.privacy_network_desc"), "gizlilik ağ proxy webview metadata tmdb simkl api önbellek cache", { onOpenSubSection(SettingsSubSection.PLAYBACK_PRIVACY) }),
        SearchJump(Icons.Default.SystemUpdate, VesselI18n.tr("settings.backups_updates_tab"), updateBadge, "yedek güncelleme backup restore export import update apk sürüm", { onOpenSubSection(SettingsSubSection.BACKUPS_UPDATES) }),
    )

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.bgBase)
            .vesselTopSafeInset()
            .then(nestedScrollConn?.let { Modifier.nestedScroll(it) } ?: Modifier),
        contentPadding = PaddingValues(start = 16.dp, top = 14.dp, end = 16.dp, bottom = 36.dp + LocalVesselFloatingNavInset.current),
        verticalArrangement = Arrangement.spacedBy(12.dp),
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

        if (q.isNotEmpty()) {
            val hits = searchTargets.filter {
                it.title.lowercase().contains(q) || it.subtitle.lowercase().contains(q) || it.keywords.lowercase().contains(q)
            }
            item {
                Surface(shape = RoundedCornerShape(14.dp), color = palette.bgSurface) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        if (hits.isEmpty()) {
                            Text(
                                text = VesselI18n.tr("common.empty"),
                                color = palette.textMuted,
                                modifier = Modifier.padding(16.dp),
                            )
                        } else {
                            hits.forEachIndexed { idx, hit ->
                                SettingsMenuRow(
                                    icon = hit.icon,
                                    title = hit.title,
                                    subtitle = hit.subtitle,
                                    onClick = hit.action,
                                )
                                if (idx < hits.lastIndex) {
                                    HorizontalDivider(color = palette.border.copy(alpha = 0.35f))
                                }
                            }
                        }
                    }
                }
            }
        } else {
            // 1. Quick Tools
            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    SettingsGroupHeader(VesselI18n.tr("settings.group_quick_tools"))
                    Surface(shape = RoundedCornerShape(14.dp), color = palette.bgSurface) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            SettingsMenuRow(
                                icon = Icons.Default.Extension,
                                title = VesselI18n.tr("nav.extensions"),
                                subtitle = "${plugins.count { it.enabled }} / ${plugins.size}",
                                onClick = onOpenExtensions,
                            )
                            HorizontalDivider(color = palette.border.copy(alpha = 0.35f))
                            SettingsMenuRow(
                                icon = Icons.Default.Download,
                                title = VesselI18n.tr("nav.downloads"),
                                onClick = onOpenDownloads,
                            )
                            HorizontalDivider(color = palette.border.copy(alpha = 0.35f))
                            SettingsMenuRow(
                                icon = Icons.Default.Notifications,
                                title = VesselI18n.tr("notifications.title"),
                                subtitle = notifSummary,
                                onClick = { onOpenSubSection(SettingsSubSection.NOTIFICATIONS) },
                            )
                        }
                    }
                }
            }

            // 2. Personalization
            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    SettingsGroupHeader(VesselI18n.tr("settings.group_personalization"))
                    Surface(shape = RoundedCornerShape(14.dp), color = palette.bgSurface) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            SettingsMenuRow(
                                icon = Icons.Default.Palette,
                                title = VesselI18n.tr("v066.appearance_theme_cards"),
                                subtitle = appearanceSummary,
                                onClick = { onOpenSubSection(SettingsSubSection.UI_CUSTOMIZATION) },
                            )
                            HorizontalDivider(color = palette.border.copy(alpha = 0.35f))
                            SettingsMenuRow(
                                icon = Icons.Default.Tune,
                                title = VesselI18n.tr("v066.top_bar_nav"),
                                subtitle = VesselI18n.tr("v066.top_bar_nav_desc"),
                                onClick = { onOpenSubSection(SettingsSubSection.TOP_BAR_NAV) },
                            )
                            HorizontalDivider(color = palette.border.copy(alpha = 0.35f))
                            SettingsMenuRow(
                                icon = Icons.Default.AutoAwesome,
                                title = VesselI18n.tr("v066.shortcuts_title"),
                                subtitle = VesselI18n.tr("v066.shortcuts_desc"),
                                onClick = { onOpenSubSection(SettingsSubSection.SHORTCUTS_TV) },
                            )
                        }
                    }
                }
            }

            // 3. Media
            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    SettingsGroupHeader(VesselI18n.tr("settings.group_media"))
                    Surface(shape = RoundedCornerShape(14.dp), color = palette.bgSurface) {
                        SettingsMenuRow(
                            icon = Icons.Default.PlayArrow,
                            title = VesselI18n.tr("settings.playback_downloads"),
                            subtitle = mediaSummary,
                            onClick = { onOpenSubSection(SettingsSubSection.PLAYBACK_MEDIA) },
                        )
                    }
                }
            }

            // 4. Accounts & Sync
            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    SettingsGroupHeader(VesselI18n.tr("settings.group_accounts"))
                    Surface(shape = RoundedCornerShape(14.dp), color = palette.bgSurface) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            SettingsMenuRow(
                                icon = Icons.Default.CloudDownload,
                                title = VesselI18n.tr("debrid.title"),
                                subtitle = VesselI18n.tr("debrid.subtitle"),
                                onClick = { onOpenSubSection(SettingsSubSection.DEBRID) },
                            )
                            HorizontalDivider(color = palette.border.copy(alpha = 0.35f))
                            SettingsMenuRow(
                                icon = Icons.Default.Cloud,
                                title = VesselI18n.tr("sync.drive_title"),
                                onClick = { onOpenSubSection(SettingsSubSection.CLOUD_SYNC) },
                            )
                            HorizontalDivider(color = palette.border.copy(alpha = 0.35f))
                            SettingsMenuRow(
                                icon = Icons.Default.Bookmark,
                                title = VesselI18n.tr("sync.trackers_title"),
                                onClick = { onOpenSubSection(SettingsSubSection.WATCH_TRACKERS) },
                            )
                        }
                    }
                }
            }

            // 5. System
            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    SettingsGroupHeader(VesselI18n.tr("settings.group_system"))
                    Surface(shape = RoundedCornerShape(14.dp), color = palette.bgSurface) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            SettingsMenuRow(
                                icon = Icons.Default.Security,
                                title = VesselI18n.tr("settings.privacy_network"),
                                subtitle = VesselI18n.tr("settings.privacy_network_desc"),
                                onClick = { onOpenSubSection(SettingsSubSection.PLAYBACK_PRIVACY) },
                            )
                            HorizontalDivider(color = palette.border.copy(alpha = 0.35f))
                            SettingsMenuRow(
                                icon = Icons.Default.SystemUpdate,
                                title = VesselI18n.tr("settings.backups_updates_tab"),
                                subtitle = updateBadge,
                                onClick = { onOpenSubSection(SettingsSubSection.BACKUPS_UPDATES) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsSubPageScreen(
    repo: VesselRepository,
    section: SettingsSubSection,
    onBack: () -> Unit,
    onOpenDetails: ((pluginId: String, nativeId: String) -> Unit)? = null,
    onOpenDownloads: (() -> Unit)? = null,
    onOpenSubSection: ((SettingsSubSection) -> Unit)? = null,
) {
    val palette = LocalVesselPalette.current
    val tokens = LocalVesselUiTokens.current
    val scope = rememberSafeCoroutineScope(repo)
    val engineInfo by repo.engineInfo.collectAsState()
    val prefs by repo.uiPreferences.collectAsState()
    val themes by repo.themes.collectAsState()
    val activeTheme by repo.activeTheme.collectAsState()
    val activeLocale by repo.locale.collectAsState()
    val autoCheckUpdates by repo.autoCheckUpdates.collectAsState()
    val updateInfo by repo.updateInfo.collectAsState()
    val checkingUpdate by repo.checkingUpdate.collectAsState()
    val downloadingUpdate by repo.downloadingUpdate.collectAsState()
    val updatePercent by repo.updateDownloadPercent.collectAsState()
    val updateError by repo.updateError.collectAsState()
    val uriHandler = LocalUriHandler.current
    val localContext = androidx.compose.ui.platform.LocalContext.current

    fun copyToClipboard(label: String, text: String) {
        val cm = localContext.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as? android.content.ClipboardManager
        cm?.setPrimaryClip(android.content.ClipData.newPlainText(label, text))
    }

    var localSub by remember(section) { mutableStateOf<String?>(null) }
    BackHandler(enabled = localSub != null) { localSub = null }

    var showThemeMenu by remember { mutableStateOf(false) }
    var showLocaleMenu by remember { mutableStateOf(false) }
    var showThemeImporter by remember { mutableStateOf(false) }
    var themeJsonInput by remember { mutableStateOf("") }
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
    var includeSecretsInBackup by remember { mutableStateOf(false) }
    var confirmResetBackup by remember { mutableStateOf(false) }
    var pendingBackupOverwrite by remember { mutableStateOf(false) }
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

    LaunchedEffect(confirmResetBackup) {
        if (!confirmResetBackup) return@LaunchedEffect
        delay(3500)
        confirmResetBackup = false
    }

    val backupExportLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        contract = androidx.activity.result.contract.ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    val exported = repo.exportBackupJson(includeSecretsInBackup)
                    localContext.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(exported.toByteArray(Charsets.UTF_8))
                    } ?: error("Cannot write backup file")
                }.onSuccess {
                    repo.notify(VesselI18n.tr("settings.backup_exported"))
                }.onFailure {
                    repo.notifyError(it, "Export failed")
                }
            }
        }
    }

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

    val pageTitle = when {
        localSub == "theme_language" -> VesselI18n.tr("settings.sub_theme_language")
        localSub == "cards_ui" -> VesselI18n.tr("settings.sub_cards_ui")
        localSub == "continue_watching" -> VesselI18n.tr("settings.sub_continue_watching")
        localSub == "home_view" -> VesselI18n.tr("settings.sub_home_view")
        localSub == "other_appearance" -> VesselI18n.tr("settings.sub_other_appearance")
        localSub == "subtitles" -> VesselI18n.tr("settings.sub_subtitles")
        localSub == "bars" -> VesselI18n.tr("settings.sub_bars")
        localSub == "startup_tv" -> VesselI18n.tr("settings.sub_startup_tv")
        localSub == "playback_behavior" -> VesselI18n.tr("settings.sub_playback_behavior")
        localSub == "cross_source" -> VesselI18n.tr("settings.cross_source_title")
        localSub == "downloads_notifs" -> VesselI18n.tr("settings.sub_downloads_notifs")
        localSub == "network_proxy" -> VesselI18n.tr("settings.sub_network_proxy")
        localSub == "metadata_api" -> VesselI18n.tr("settings.sub_metadata_api")
        localSub == "backup_restore" -> VesselI18n.tr("settings.sub_backup_restore")
        localSub == "updates_about" -> VesselI18n.tr("settings.sub_updates_about")
        section == SettingsSubSection.TOP_BAR_NAV -> VesselI18n.tr("v066.top_bar_nav")
        section == SettingsSubSection.UI_CUSTOMIZATION -> VesselI18n.tr("v066.appearance_theme_cards")
        section == SettingsSubSection.SHORTCUTS_TV -> VesselI18n.tr("v066.shortcuts_title")
        section == SettingsSubSection.PLAYBACK_MEDIA -> VesselI18n.tr("settings.playback_downloads")
        section == SettingsSubSection.PLAYBACK_PRIVACY -> VesselI18n.tr("settings.privacy_network")
        section == SettingsSubSection.BACKUPS_UPDATES -> VesselI18n.tr("settings.backups_updates_tab")
        section == SettingsSubSection.NOTIFICATIONS -> VesselI18n.tr("notifications.title")
        section == SettingsSubSection.DEBRID -> VesselI18n.tr("debrid.title")
        section == SettingsSubSection.CLOUD_SYNC -> VesselI18n.tr("sync.drive_title")
        else -> VesselI18n.tr("sync.trackers_title")
    }

    AnimatedContent(
        targetState = localSub,
        transitionSpec = {
            val goingDeeper = targetState != null && initialState == null
            if (goingDeeper) {
                (slideInHorizontally(tween(240)) { it / 4 } + fadeIn(tween(200))) togetherWith
                    (slideOutHorizontally(tween(200)) { -it / 6 } + fadeOut(tween(150)))
            } else {
                (slideInHorizontally(tween(240)) { -it / 6 } + fadeIn(tween(200))) togetherWith
                    (slideOutHorizontally(tween(200)) { it / 4 } + fadeOut(tween(150)))
            }
        },
        label = "settings_sub_transition",
    ) { animatedSub ->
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
                    onClick = { if (animatedSub != null) localSub = null else onBack() },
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
                when (animatedSub) {
                    null -> {
                        item {
                            Surface(shape = RoundedCornerShape(14.dp), color = palette.bgSurface) {
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    SettingsMenuRow(
                                        icon = Icons.Default.Language,
                                        title = VesselI18n.tr("settings.sub_theme_language"),
                                        subtitle = "${activeTheme.name} • ${VesselI18n.tr("languages.$activeLocale", activeLocale)}",
                                        onClick = { localSub = "theme_language" },
                                    )
                                    HorizontalDivider(color = palette.border.copy(alpha = 0.35f))
                                    SettingsMenuRow(
                                        icon = Icons.Default.GridView,
                                        title = VesselI18n.tr("settings.sub_cards_ui"),
                                        subtitle = "${VesselI18n.tr("settings.density_${prefs.shell.density}")} • ${prefs.cards.scalePercent}%",
                                        onClick = { localSub = "cards_ui" },
                                    )
                                    HorizontalDivider(color = palette.border.copy(alpha = 0.35f))
                                    SettingsMenuRow(
                                        icon = Icons.Default.ViewAgenda,
                                        title = VesselI18n.tr("settings.sub_continue_watching"),
                                        subtitle = prefs.continueWatchingStyle.layout.replace('_', ' '),
                                        onClick = { localSub = "continue_watching" },
                                    )
                                    HorizontalDivider(color = palette.border.copy(alpha = 0.35f))
                                    SettingsMenuRow(
                                        icon = Icons.Default.Home,
                                        title = VesselI18n.tr("settings.sub_home_view"),
                                        subtitle = VesselI18n.tr("settings.sub_home_view_desc"),
                                        onClick = { localSub = "home_view" },
                                    )
                                    HorizontalDivider(color = palette.border.copy(alpha = 0.35f))
                                    SettingsMenuRow(
                                        icon = Icons.Default.Tune,
                                        title = VesselI18n.tr("settings.sub_other_appearance"),
                                        subtitle = VesselI18n.tr("settings.sub_other_appearance_desc"),
                                        onClick = { localSub = "other_appearance" },
                                    )
                                    HorizontalDivider(color = palette.border.copy(alpha = 0.35f))
                                    SettingsMenuRow(
                                        icon = Icons.Default.Subtitles,
                                        title = VesselI18n.tr("settings.sub_subtitles"),
                                        subtitle = "${prefs.subtitles.fontSizePx}px • ${prefs.subtitles.outlineStyle}",
                                        onClick = { localSub = "subtitles" },
                                    )
                                }
                            }
                        }
                    }
                    "theme_language" -> {
                        item { ThemeSwatchesPreview() }
                        item {
                            Surface(shape = RoundedCornerShape(14.dp), color = palette.bgSurface) {
                                Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
                                }
                            }
                        }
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
                    "cards_ui" -> {
                        item {
                            Surface(shape = RoundedCornerShape(14.dp), color = palette.bgSurface) {
                                Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            UiAppearancePreviewSkeleton(
                                cornerStyle = prefs.shell.cornerStyle,
                                density = prefs.shell.density,
                                aspectRatioKey = prefs.cards.aspectRatio,
                                scalePercent = prefs.cards.scalePercent,
                                showRating = prefs.cards.showRating,
                            )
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
                            VesselSwitchRow(
                                title = VesselI18n.tr("settings.show_rating_chip"),
                                checked = prefs.cards.showRating,
                                onCheckedChange = { v ->
                                    scope.launch { repo.updateUiPreferences { cur -> cur.copy(cards = cur.cards.copy(showRating = v)) } }
                                },
                            )
                                }
                            }
                        }
                    }
                    "continue_watching" -> {
                        item {
                            Surface(shape = RoundedCornerShape(14.dp), color = palette.bgSurface) {
                                Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            VesselSwitchRow(
                                title = VesselI18n.tr("home.continue_watching"),
                                checked = prefs.home.showContinueWatching,
                                onCheckedChange = { v ->
                                    scope.launch { repo.updateUiPreferences { cur -> cur.copy(home = cur.home.copy(showContinueWatching = v)) } }
                                },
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
                                }
                            }
                        }
                    }
                    "home_view" -> {
                        item {
                            HomeAppearancePreviewSkeleton(
                                heroMode = prefs.home.heroBanner,
                                heroTrailer = prefs.home.heroAutoPlayTrailer,
                                sectionViewMode = prefs.home.sectionViewMode,
                            )
                        }
                        item {
                            Surface(shape = RoundedCornerShape(14.dp), color = palette.bgSurface) {
                                Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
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
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(VesselI18n.tr("settings.home_section_view", "Home shelf view"), modifier = Modifier.weight(1f))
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
                                }
                            }
                        }
                    }
                    "other_appearance" -> {
                        item {
                            DetailsEpisodesPreviewSkeleton(
                                episodeLayout = prefs.details.episodeLayout,
                                hideOverviews = prefs.details.hideEpisodeOverviews,
                                autoPlayTrailer = prefs.details.autoPlayTrailer,
                            )
                        }
                        item {
                            Surface(shape = RoundedCornerShape(14.dp), color = palette.bgSurface) {
                                Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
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
                                    HorizontalDivider(color = palette.border.copy(alpha = 0.35f))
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
                                    HorizontalDivider(color = palette.border.copy(alpha = 0.35f))
                            VesselSwitchRow(
                                title = VesselI18n.tr("settings.discover_show_search_bar", "Show search bar in Discover"),
                                subtitle = VesselI18n.tr("settings.discover_show_search_bar_desc", "Show the search bar, recent history, and popular searches at the top of Discover"),
                                checked = prefs.discover.showSearchBar,
                                onCheckedChange = { enabled ->
                                    scope.launch {
                                        repo.updateUiPreferences { cur ->
                                            cur.copy(discover = cur.discover.copy(showSearchBar = enabled))
                                        }
                                    }
                                },
                            )
                                }
                            }
                        }
                    }

                    "subtitles" -> {
                        item {
                            Surface(shape = RoundedCornerShape(14.dp), color = palette.bgSurface) {
                                Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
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

                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                listOf(
                                    Triple("Netflix", "#FFFFFF", Pair("shadow", 0)),
                                    Triple(VesselI18n.tr("subtitles.preset_cinema", "Yellow Cinema"), "#FFE500", Pair("outline", 0)),
                                    Triple(VesselI18n.tr("subtitles.preset_contrast", "High Contrast"), "#FFFFFF", Pair("box", 75)),
                                    Triple(VesselI18n.tr("subtitles.preset_minimal", "Minimal"), "#E5E7EB", Pair("none", 0)),
                                ).forEach { (presetLabel, presetColor, styleAndBg) ->
                                    VesselFilterChip(
                                        selected = sub.textColor.equals(presetColor, ignoreCase = true) && sub.outlineStyle == styleAndBg.first,
                                        onClick = {
                                            scope.launch {
                                                repo.updateUiPreferences { cur ->
                                                    cur.copy(
                                                        subtitles = cur.subtitles.copy(
                                                            textColor = presetColor,
                                                            outlineStyle = styleAndBg.first,
                                                            backgroundOpacity = styleAndBg.second,
                                                            bold = presetLabel != VesselI18n.tr("subtitles.preset_minimal", "Minimal"),
                                                        ),
                                                    )
                                                }
                                            }
                                        },
                                        label = presetLabel,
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
                }
            }

            SettingsSubSection.TOP_BAR_NAV -> {
                when (animatedSub) {
                    null -> {
                        item {
                            NavBarPreviewMini(
                                isFloatingBottom = prefs.shell.mobileNavLayout == "floating_bottom",
                                topBarEnabled = topBar.enabled,
                            )
                        }
                        item {
                            Surface(shape = RoundedCornerShape(14.dp), color = palette.bgSurface) {
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    SettingsMenuRow(
                                        icon = Icons.Default.Tune,
                                        title = VesselI18n.tr("settings.sub_bars"),
                                        subtitle = VesselI18n.tr("settings.sub_bars_desc"),
                                        onClick = { localSub = "bars" },
                                    )
                                    HorizontalDivider(color = palette.border.copy(alpha = 0.35f))
                                    SettingsMenuRow(
                                        icon = Icons.Default.Tv,
                                        title = VesselI18n.tr("settings.sub_startup_tv"),
                                        subtitle = VesselI18n.tr("settings.sub_startup_tv_desc"),
                                        onClick = { localSub = "startup_tv" },
                                    )
                                }
                            }
                        }
                    }
                    "bars" -> {
                        item {
                            NavBarPreviewMini(
                                isFloatingBottom = prefs.shell.mobileNavLayout == "floating_bottom",
                                topBarEnabled = topBar.enabled,
                            )
                        }
                        item {
                            Surface(shape = RoundedCornerShape(14.dp), color = palette.bgSurface) {
                                Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Text(
                                        text = VesselI18n.tr("settings.top_bar_section"),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = palette.accent,
                                    )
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
                                            "notifications" to VesselI18n.tr("topbar.action_notifications", "Notifications"),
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
                                    Text(
                                        VesselI18n.tr("settings.top_bar_layout", "Top Bar Layout"),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = palette.textMuted,
                                    )
                                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
                            }
                        }
                        item {
                            Surface(shape = RoundedCornerShape(14.dp), color = palette.bgSurface) {
                                Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Text(
                                        text = VesselI18n.tr("settings.bottom_bar_section"),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = palette.accent,
                                    )
                                    Text(
                                        VesselI18n.tr("settings.nav_layout"),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = palette.textMuted,
                                    )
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
                                    HorizontalDivider(color = palette.border.copy(alpha = 0.35f))
                                    Text(
                                        VesselI18n.tr("settings.bottom_bar_tabs"),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = palette.textMuted,
                                    )
                                    Text(
                                        VesselI18n.tr("settings.bottom_bar_tabs_desc"),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.textMuted,
                                    )
                                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        val activeTabs = prefs.shell.mobileBottomTabs.ifEmpty {
                                            listOf("home", "discover", "library", "live_tv", "settings")
                                        }
                                        listOf(
                                            "discover" to VesselI18n.tr("nav.discover"),
                                            "search" to VesselI18n.tr("nav.search"),
                                            "library" to VesselI18n.tr("nav.library"),
                                            "live_tv" to VesselI18n.tr("nav.live_tv"),
                                        ).forEach { (key, label) ->
                                            val enabled = activeTabs.contains(key)
                                            VesselFilterChip(
                                                selected = enabled,
                                                onClick = {
                                                    val next = if (enabled) activeTabs.filterNot { it == key } else (activeTabs + key)
                                                    scope.launch {
                                                        repo.updateUiPreferences { cur ->
                                                            cur.copy(
                                                                shell = cur.shell.copy(mobileBottomTabs = next),
                                                                discover = if (key == "discover") cur.discover.copy(showInNav = !enabled) else cur.discover,
                                                            )
                                                        }
                                                    }
                                                },
                                                label = label,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                    "startup_tv" -> {
                        item {
                            TvNavPreviewSkeleton(tvNavLayout = prefs.shell.tvNavLayout)
                        }
                        item {
                            Surface(shape = RoundedCornerShape(14.dp), color = palette.bgSurface) {
                                Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Text(VesselI18n.tr("settings.startup_tab", "Startup tab"), modifier = Modifier.weight(1f))
                                        Box {
                                            val startTabOptions = listOf(
                                                "home" to VesselI18n.tr("nav.home"),
                                                "discover" to VesselI18n.tr("nav.discover"),
                                                "search" to VesselI18n.tr("nav.search"),
                                                "library" to VesselI18n.tr("nav.library"),
                                                "live_tv" to VesselI18n.tr("nav.live_tv"),
                                                "last_visited" to VesselI18n.tr("settings.start_tab_last_visited"),
                                            )
                                            val startLabel = startTabOptions.firstOrNull { it.first == prefs.shell.startTab }?.second
                                                ?: VesselI18n.tr("nav.home")
                                            VesselOutlinedButton(onClick = { showStartTabMenu = true }, height = tokens.compactButtonHeight) {
                                                Text(startLabel, style = MaterialTheme.typography.labelMedium)
                                            }
                                            DropdownMenu(expanded = showStartTabMenu, onDismissRequest = { showStartTabMenu = false }) {
                                                startTabOptions.forEach { (tabKey, lbl) ->
                                                    DropdownMenuItem(
                                                        text = { Text(lbl) },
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
                                }
                            }
                        }
                    }
                }
            }


            SettingsSubSection.PLAYBACK_MEDIA -> {
                when (animatedSub) {
                    null -> {
                        item {
                            Surface(shape = RoundedCornerShape(14.dp), color = palette.bgSurface) {
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    SettingsMenuRow(
                                        icon = Icons.Default.PlayArrow,
                                        title = VesselI18n.tr("settings.sub_playback_behavior"),
                                        subtitle = if (prefs.playback.clickBehavior == "always_ask_source") VesselI18n.tr("settings.play_ask") else VesselI18n.tr("settings.play_quick"),
                                        onClick = { localSub = "playback_behavior" },
                                    )
                                    HorizontalDivider(color = palette.border.copy(alpha = 0.35f))
                                    SettingsMenuRow(
                                        icon = Icons.Default.Layers,
                                        title = VesselI18n.tr("settings.cross_source_title"),
                                        subtitle = if (prefs.crossSource.enabled) VesselI18n.tr("settings.cross_source_enabled") else VesselI18n.tr("common.disabled", "Disabled"),
                                        onClick = { localSub = "cross_source" },
                                    )
                                    HorizontalDivider(color = palette.border.copy(alpha = 0.35f))
                                    SettingsMenuRow(
                                        icon = Icons.Default.Notifications,
                                        title = VesselI18n.tr("settings.sub_downloads_notifs"),
                                        subtitle = VesselI18n.tr("settings.sub_downloads_notifs_desc"),
                                        onClick = { localSub = "downloads_notifs" },
                                    )
                                }
                            }
                        }
                    }
                    "cross_source" -> {
                        item {
                            dev.falsis.vessel.ui.components.CrossSourceSettingsSection(repo = repo)
                        }
                    }
                    "playback_behavior" -> {
                        item {
                            var showAdvancedPlayback by remember { mutableStateOf(false) }
                            val pb = prefs.playback
                            fun updatePb(transform: (PlaybackPreferences) -> PlaybackPreferences) {
                                scope.launch {
                                    repo.updateUiPreferences { cur ->
                                        cur.copy(playback = transform(cur.playback))
                                    }
                                }
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                // Tier 1: Basic Playback Settings
                                Surface(shape = RoundedCornerShape(14.dp), color = palette.bgSurface) {
                                    Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                        Text(
                                            VesselI18n.tr("settings.playback_basic", "Basic Playback"),
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = palette.accent,
                                        )
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                        ) {
                                            Text(VesselI18n.tr("settings.android_player_engine"), modifier = Modifier.weight(1f))
                                            Box {
                                                val engineLabel = when (pb.androidPlayerEngine) {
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
                                                                updatePb { it.copy(androidPlayerEngine = key) }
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
                                                val label = if (pb.clickBehavior == "always_ask_source") {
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
                                                                updatePb { it.copy(clickBehavior = key) }
                                                            },
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                        HorizontalDivider(color = palette.border.copy(alpha = 0.3f))
                                        // Completion Threshold Mode (Percent OR Remaining Minutes)
                                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Text(
                                                text = VesselI18n.tr("settings.completion_threshold", "Episode completion threshold"),
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.Medium,
                                            )
                                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                                VesselFilterChip(
                                                    selected = pb.completionMode != "remaining_minutes",
                                                    onClick = { updatePb { it.copy(completionMode = "percent") } },
                                                    label = VesselI18n.tr("settings.completion_mode_percent", "Percentage (%)"),
                                                )
                                                VesselFilterChip(
                                                    selected = pb.completionMode == "remaining_minutes",
                                                    onClick = { updatePb { it.copy(completionMode = "remaining_minutes") } },
                                                    label = VesselI18n.tr("settings.completion_mode_minutes", "Remaining minutes"),
                                                )
                                            }
                                            if (pb.completionMode == "remaining_minutes") {
                                                Text(
                                                    text = "${pb.completionRemainingMinutes} ${VesselI18n.tr("common.minutes_short", "m")}",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = palette.accent,
                                                )
                                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                                    listOf(1, 2, 3, 4, 5, 8, 10, 15).forEach { mins ->
                                                        VesselFilterChip(
                                                            selected = pb.completionRemainingMinutes == mins,
                                                            onClick = { updatePb { it.copy(completionRemainingMinutes = mins) } },
                                                            label = "$mins ${VesselI18n.tr("common.minutes_short", "m")}",
                                                        )
                                                    }
                                                }
                                            } else {
                                                Text(
                                                    text = "${pb.watchedThresholdPercent}%",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = palette.accent,
                                                )
                                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                                    listOf(75, 80, 85, 90, 95, 98).forEach { pct ->
                                                        VesselFilterChip(
                                                            selected = pb.watchedThresholdPercent == pct,
                                                            onClick = { updatePb { it.copy(watchedThresholdPercent = pct) } },
                                                            label = "$pct%",
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                        HorizontalDivider(color = palette.border.copy(alpha = 0.3f))
                                        // Auto-Play Next Episode + Countdown
                                        VesselSwitchRow(
                                            title = VesselI18n.tr("settings.auto_next_episode", "Auto-play next episode"),
                                            subtitle = VesselI18n.tr("settings.auto_next_episode_desc", "Automatically start the next episode when the current one ends."),
                                            checked = pb.autoPlayNext,
                                            onCheckedChange = { enabled -> updatePb { it.copy(autoPlayNext = enabled) } },
                                        )
                                        if (pb.autoPlayNext) {
                                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                                listOf(3, 5, 10, 15, 20).forEach { secs ->
                                                    VesselFilterChip(
                                                        selected = pb.autoNextDelaySecs == secs,
                                                        onClick = { updatePb { it.copy(autoNextDelaySecs = secs) } },
                                                        label = "${secs}s",
                                                    )
                                                }
                                            }
                                        }
                                        HorizontalDivider(color = palette.border.copy(alpha = 0.3f))
                                        // Default Audio & Subtitle Languages
                                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Text(VesselI18n.tr("settings.default_audio_lang", "Default audio language"), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                                listOf("" to VesselI18n.tr("common.auto", "Auto"), "tr" to "Türkçe", "en" to "English", "ja" to "日本語").forEach { (code, lbl) ->
                                                    VesselFilterChip(
                                                        selected = pb.defaultAudioLanguage == code,
                                                        onClick = { updatePb { it.copy(defaultAudioLanguage = code) } },
                                                        label = lbl,
                                                    )
                                                }
                                            }
                                        }
                                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Text(VesselI18n.tr("settings.default_subtitle_lang", "Default subtitle language"), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                                listOf("" to VesselI18n.tr("common.auto", "Auto"), "tr" to "Türkçe", "en" to "English", "off" to VesselI18n.tr("common.off", "Off")).forEach { (code, lbl) ->
                                                    VesselFilterChip(
                                                        selected = pb.defaultSubtitleLanguage == code,
                                                        onClick = { updatePb { it.copy(defaultSubtitleLanguage = code, autoEnableSubtitles = code != "off") } },
                                                        label = lbl,
                                                    )
                                                }
                                            }
                                        }
                                        HorizontalDivider(color = palette.border.copy(alpha = 0.3f))
                                        // Skip Intro / Outro Behavior
                                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Text(VesselI18n.tr("settings.skip_intro_behavior", "Intro & credits skip"), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                                listOf(
                                                    "button" to VesselI18n.tr("settings.skip_mode_button", "Show Button"),
                                                    "auto" to VesselI18n.tr("settings.skip_mode_auto", "Auto-Skip"),
                                                    "off" to VesselI18n.tr("common.off", "Off"),
                                                ).forEach { (mode, lbl) ->
                                                    VesselFilterChip(
                                                        selected = pb.skipIntroMode == mode,
                                                        onClick = {
                                                            updatePb {
                                                                it.copy(
                                                                    skipIntroMode = mode,
                                                                    skipRecapMode = mode,
                                                                    skipCreditsMode = mode,
                                                                    skipPreviewMode = mode,
                                                                )
                                                            }
                                                        },
                                                        label = lbl,
                                                    )
                                                }
                                            }
                                        }
                                        HorizontalDivider(color = palette.border.copy(alpha = 0.3f))
                                        // Seek Step & Long-Press Speed
                                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Text(VesselI18n.tr("settings.seek_step", "Seek step"), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                                listOf(5, 10, 15, 30).forEach { s ->
                                                    VesselFilterChip(
                                                        selected = pb.seekStepSecs == s,
                                                        onClick = { updatePb { it.copy(seekStepSecs = s) } },
                                                        label = "${s}s",
                                                    )
                                                }
                                            }
                                        }
                                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Text(VesselI18n.tr("settings.long_press_speed", "Long-press speed"), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                                listOf(150 to "1.5x", 200 to "2.0x", 250 to "2.5x").forEach { (spd, lbl) ->
                                                    VesselFilterChip(
                                                        selected = pb.longPressSpeedX100 == spd,
                                                        onClick = { updatePb { it.copy(longPressSpeedX100 = spd) } },
                                                        label = lbl,
                                                    )
                                                }
                                            }
                                        }
                                        VesselSwitchRow(
                                            title = VesselI18n.tr("settings.remember_speed", "Remember playback speed"),
                                            subtitle = VesselI18n.tr("settings.remember_speed_desc", "Keep your last selected playback speed across episodes."),
                                            checked = pb.rememberPlaybackSpeed,
                                            onCheckedChange = { enabled -> updatePb { it.copy(rememberPlaybackSpeed = enabled) } },
                                        )
                                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Text(VesselI18n.tr("settings.default_aspect", "Default aspect ratio"), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                                listOf(
                                                    "fit" to VesselI18n.tr("player.fit_contain", "Fit"),
                                                    "fill" to VesselI18n.tr("player.fit_fill", "Fill"),
                                                    "stretch" to VesselI18n.tr("player.fit_stretch", "Stretch"),
                                                ).forEach { (mode, lbl) ->
                                                    VesselFilterChip(
                                                        selected = pb.defaultAspectRatio == mode,
                                                        onClick = { updatePb { it.copy(defaultAspectRatio = mode) } },
                                                        label = lbl,
                                                    )
                                                }
                                            }
                                        }
                                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Text(VesselI18n.tr("settings.wifi_max_res", "Max resolution (Wi-Fi / Mobile)"), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                                listOf("auto" to "Auto", "2160" to "4K", "1080" to "1080p", "720" to "720p").forEach { (res, lbl) ->
                                                    VesselFilterChip(
                                                        selected = pb.wifiMaxResolution == res,
                                                        onClick = { updatePb { it.copy(wifiMaxResolution = res) } },
                                                        label = "Wi-Fi: $lbl",
                                                    )
                                                }
                                            }
                                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                                listOf("auto" to "Auto", "1080" to "1080p", "720" to "720p", "480" to "480p").forEach { (res, lbl) ->
                                                    VesselFilterChip(
                                                        selected = pb.mobileMaxResolution == res,
                                                        onClick = { updatePb { it.copy(mobileMaxResolution = res) } },
                                                        label = "Mobile: $lbl",
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                // Tier 2: Expandable Advanced Pro Playback Settings
                                Surface(shape = RoundedCornerShape(14.dp), color = palette.bgSurface) {
                                    Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable { showAdvancedPlayback = !showAdvancedPlayback },
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    VesselI18n.tr("settings.playback_advanced", "Advanced Playback & Engine"),
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = palette.accent,
                                                )
                                                Text(
                                                    VesselI18n.tr("settings.playback_advanced_desc", "External player, gestures, PiP, hardware decoding, buffer & audio"),
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = palette.textMuted,
                                                )
                                            }
                                            Icon(
                                                if (showAdvancedPlayback) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                                contentDescription = null,
                                            )
                                        }
                                        if (showAdvancedPlayback) {
                                            HorizontalDivider(color = palette.border.copy(alpha = 0.3f))
                                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                                Text(VesselI18n.tr("settings.external_player", "External player"), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                                    listOf(
                                                        "internal" to VesselI18n.tr("settings.player_internal", "Built-in"),
                                                        "chooser" to VesselI18n.tr("settings.player_chooser", "Ask Android"),
                                                        "vlc" to "VLC",
                                                        "mx" to "MX Player",
                                                        "mpv" to "mpv-android",
                                                    ).forEach { (key, lbl) ->
                                                        VesselFilterChip(
                                                            selected = pb.externalPlayer == key,
                                                            onClick = { updatePb { it.copy(externalPlayer = key) } },
                                                            label = lbl,
                                                        )
                                                    }
                                                }
                                            }
                                            VesselSwitchRow(
                                                title = VesselI18n.tr("settings.auto_pip", "Auto Picture-in-Picture"),
                                                subtitle = VesselI18n.tr("settings.auto_pip_desc", "Enter PiP automatically when leaving the app during playback."),
                                                checked = pb.autoPipEnabled,
                                                onCheckedChange = { v -> updatePb { it.copy(autoPipEnabled = v) } },
                                            )
                                            VesselSwitchRow(
                                                title = VesselI18n.tr("settings.background_audio", "Background audio playback"),
                                                subtitle = VesselI18n.tr("settings.background_audio_desc", "Keep playing audio when minimized."),
                                                checked = pb.backgroundAudioEnabled,
                                                onCheckedChange = { v -> updatePb { it.copy(backgroundAudioEnabled = v) } },
                                            )
                                            VesselSwitchRow(
                                                title = VesselI18n.tr("settings.gesture_brightness", "Brightness swipe gesture"),
                                                checked = pb.gestureBrightness,
                                                onCheckedChange = { v -> updatePb { it.copy(gestureBrightness = v) } },
                                            )
                                            VesselSwitchRow(
                                                title = VesselI18n.tr("settings.gesture_volume", "Volume swipe gesture"),
                                                checked = pb.gestureVolume,
                                                onCheckedChange = { v -> updatePb { it.copy(gestureVolume = v) } },
                                            )
                                            VesselSwitchRow(
                                                title = VesselI18n.tr("settings.gesture_seek", "Horizontal seek gesture"),
                                                checked = pb.gestureSeek,
                                                onCheckedChange = { v -> updatePb { it.copy(gestureSeek = v) } },
                                            )
                                            VesselSwitchRow(
                                                title = VesselI18n.tr("settings.gesture_double_tap", "Double-tap to seek"),
                                                checked = pb.gestureDoubleTap,
                                                onCheckedChange = { v -> updatePb { it.copy(gestureDoubleTap = v) } },
                                            )
                                            VesselSwitchRow(
                                                title = VesselI18n.tr("settings.gesture_pinch", "Pinch to zoom"),
                                                checked = pb.gesturePinch,
                                                onCheckedChange = { v -> updatePb { it.copy(gesturePinch = v) } },
                                            )
                                            HorizontalDivider(color = palette.border.copy(alpha = 0.3f))
                                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                                Text(VesselI18n.tr("settings.hw_decoding", "Hardware decoding"), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                                    listOf("auto" to "Auto", "hw" to "HW", "hw_plus" to "HW+", "sw" to "SW").forEach { (k, lbl) ->
                                                        VesselFilterChip(
                                                            selected = pb.hwDecoding == k,
                                                            onClick = { updatePb { it.copy(hwDecoding = k) } },
                                                            label = lbl,
                                                        )
                                                    }
                                                }
                                            }
                                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                                Text(VesselI18n.tr("settings.buffer_profile", "Buffer / cache size"), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                                    listOf(
                                                        "low" to VesselI18n.tr("settings.buffer_low", "Low"),
                                                        "balanced" to VesselI18n.tr("settings.buffer_balanced", "Balanced"),
                                                        "large" to VesselI18n.tr("settings.buffer_large", "Large"),
                                                    ).forEach { (k, lbl) ->
                                                        VesselFilterChip(
                                                            selected = pb.bufferProfile == k,
                                                            onClick = { updatePb { it.copy(bufferProfile = k) } },
                                                            label = lbl,
                                                        )
                                                    }
                                                }
                                            }
                                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                                Text("${VesselI18n.tr("settings.audio_boost", "Audio boost")}: ${pb.audioBoostPct}%", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                                    listOf(100, 125, 150, 175, 200).forEach { pct ->
                                                        VesselFilterChip(
                                                            selected = pb.audioBoostPct == pct,
                                                            onClick = { updatePb { it.copy(audioBoostPct = pct) } },
                                                            label = "$pct%",
                                                        )
                                                    }
                                                }
                                            }
                                            VesselSwitchRow(
                                                title = VesselI18n.tr("settings.night_mode_drc", "Night mode / Volume normalization"),
                                                checked = pb.nightModeDrc,
                                                onCheckedChange = { v -> updatePb { it.copy(nightModeDrc = v) } },
                                            )
                                            VesselSwitchRow(
                                                title = VesselI18n.tr("settings.audio_passthrough", "Audio passthrough (AC3 / DTS)"),
                                                checked = pb.audioPassthrough,
                                                onCheckedChange = { v -> updatePb { it.copy(audioPassthrough = v) } },
                                            )
                                            VesselSwitchRow(
                                                title = VesselI18n.tr("settings.tv_frame_rate", "TV Frame-Rate Matching"),
                                                checked = pb.tvFrameRateMatching,
                                                onCheckedChange = { v -> updatePb { it.copy(tvFrameRateMatching = v) } },
                                            )
                                            VesselSwitchRow(
                                                title = VesselI18n.tr("settings.deinterlace_live", "Deinterlace Live TV"),
                                                checked = pb.deinterlaceLiveTv,
                                                onCheckedChange = { v -> updatePb { it.copy(deinterlaceLiveTv = v) } },
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                    "downloads_notifs" -> {
                        item {
                            Surface(shape = RoundedCornerShape(14.dp), color = palette.bgSurface) {
                                Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    VesselSwitchRow(
                                        title = VesselI18n.tr("settings.save_offline_metadata"),
                                        subtitle = VesselI18n.tr("settings.save_offline_metadata_desc"),
                                        checked = prefs.playback.saveOfflineMetadata,
                                        onCheckedChange = { enabled ->
                                            scope.launch {
                                                repo.updateUiPreferences { cur ->
                                                    cur.copy(playback = cur.playback.copy(saveOfflineMetadata = enabled))
                                                }
                                            }
                                        },
                                    )
                                    HorizontalDivider(color = palette.border.copy(alpha = 0.35f))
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
                                }
                            }
                        }
                    }
                }
            }

            SettingsSubSection.PLAYBACK_PRIVACY -> {
                engineInfo?.let { info ->
                    when (animatedSub) {
                        null -> {
                            item {
                                Surface(shape = RoundedCornerShape(14.dp), color = palette.bgSurface) {
                                    Column(modifier = Modifier.fillMaxWidth()) {
                                        SettingsMenuRow(
                                            icon = Icons.Default.Security,
                                            title = VesselI18n.tr("settings.sub_network_proxy"),
                                            subtitle = VesselI18n.tr("settings.sub_network_proxy_desc"),
                                            onClick = { localSub = "network_proxy" },
                                        )
                                        HorizontalDivider(color = palette.border.copy(alpha = 0.35f))
                                        SettingsMenuRow(
                                            icon = Icons.Default.Tune,
                                            title = VesselI18n.tr("settings.sub_metadata_api"),
                                            subtitle = VesselI18n.tr("settings.sub_metadata_api_desc"),
                                            onClick = { localSub = "metadata_api" },
                                        )
                                    }
                                }
                            }
                        }
                        "network_proxy" -> {
                            item {
                                var webviewEnabled by remember { mutableStateOf(repo.isWebviewEnabled()) }
                                Surface(shape = RoundedCornerShape(14.dp), color = palette.bgSurface) {
                                    Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                VesselSwitchRow(
                                    title = VesselI18n.tr("settings.always_proxy"),
                                    checked = info.alwaysProxy,
                                    onCheckedChange = { scope.launch { repo.setAlwaysProxy(it) } },
                                )

                                VesselSwitchRow(
                                    title = VesselI18n.tr("settings.webview_verification"),
                                    subtitle = VesselI18n.tr("settings.webview_verification_desc"),
                                    checked = webviewEnabled,
                                    onCheckedChange = { next ->
                                        webviewEnabled = next
                                        scope.launch {
                                            runCatching { repo.setWebviewEnabled(next) }
                                                .onFailure {
                                                    webviewEnabled = !next
                                                    repo.notify(it.message ?: it.toString())
                                                }
                                        }
                                    },
                                )

                                VesselOutlinedButton(onClick = {
                                    scope.launch {
                                        val count = runCatching { repo.clearWebviewSessions() }.getOrDefault(0uL)
                                        repo.notify(
                                            VesselI18n.tr("settings.webview_sessions_cleared")
                                                .replace("{count}", count.toString()),
                                        )
                                    }
                                }) {
                                    Text(VesselI18n.tr("settings.clear_webview_sessions"))
                                }
                                    }
                                }
                            }
                        }
                        "metadata_api" -> {
                            item {
                                Surface(shape = RoundedCornerShape(14.dp), color = palette.bgSurface) {
                                    Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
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
                                            if (tmdbKey.isNotBlank()) {
                                                repo.setTmdbApiKey(tmdbKey.trim())
                                                tmdbKey = ""
                                            }
                                            if (simklClientId.isNotBlank()) {
                                                repo.setSimklClientId(simklClientId.trim())
                                                simklClientId = ""
                                            }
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
                }
            }

            SettingsSubSection.BACKUPS_UPDATES -> {
                when (animatedSub) {
                    null -> {
                        item {
                            Surface(shape = RoundedCornerShape(14.dp), color = palette.bgSurface) {
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    SettingsMenuRow(
                                        icon = Icons.Default.Backup,
                                        title = VesselI18n.tr("settings.sub_backup_restore"),
                                        subtitle = VesselI18n.tr("settings.sub_backup_restore_desc"),
                                        onClick = { localSub = "backup_restore" },
                                    )
                                    HorizontalDivider(color = palette.border.copy(alpha = 0.35f))
                                    SettingsMenuRow(
                                        icon = Icons.Default.SystemUpdate,
                                        title = VesselI18n.tr("settings.sub_updates_about"),
                                        subtitle = "v${BuildConfig.VERSION_NAME}",
                                        onClick = { localSub = "updates_about" },
                                    )
                                }
                            }
                        }
                    }
                    "backup_restore" -> {
                        item {
                            Surface(shape = RoundedCornerShape(14.dp), color = palette.bgSurface) {
                                Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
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
                            backupExportLauncher.launch("vessel-backup.backup.vessel")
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
                    "updates_about" -> {
                        item {
                            Surface(shape = RoundedCornerShape(14.dp), color = palette.bgSurface) {
                                Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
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
            }

            SettingsSubSection.SHORTCUTS_TV -> {
                item {
                    dev.falsis.vessel.ui.components.AutomationBuilderSection(repo = repo)
                }
            }

            SettingsSubSection.NOTIFICATIONS -> {
                item {
                    dev.falsis.vessel.ui.components.NotificationsSection(
                        repo = repo,
                        onOpenDetails = onOpenDetails,
                        onOpenDownloads = onOpenDownloads,
                        onOpenUpdates = { onOpenSubSection?.invoke(SettingsSubSection.BACKUPS_UPDATES) },
                    )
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
}
