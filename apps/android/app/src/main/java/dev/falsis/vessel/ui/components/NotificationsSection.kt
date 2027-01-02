package dev.falsis.vessel.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.DownloadDone
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.MarkEmailRead
import androidx.compose.material.icons.filled.MarkEmailUnread
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.falsis.vessel.data.AppNotification
import dev.falsis.vessel.data.VesselRepository
import dev.falsis.vessel.ui.i18n.VesselI18n
import dev.falsis.vessel.ui.theme.LocalVesselPalette
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private fun formatRelativeTime(epochMs: Long): String {
    val diffSec = ((System.currentTimeMillis() - epochMs) / 1000L).coerceAtLeast(0L)
    return when {
        diffSec < 60L -> "${diffSec}s"
        diffSec < 3600L -> "${diffSec / 60L}m"
        diffSec < 86400L -> "${diffSec / 3600L}h"
        else -> "${diffSec / 86400L}d"
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NotificationsSection(
    repo: VesselRepository,
    onOpenDetails: ((pluginId: String, nativeId: String) -> Unit)? = null,
    onOpenDownloads: (() -> Unit)? = null,
    onOpenUpdates: (() -> Unit)? = null,
) {
    val palette = LocalVesselPalette.current
    val scope = rememberSafeCoroutineScope(repo)
    val items by repo.notifications.collectAsState()
    val prefs by repo.uiPreferences.collectAsState()

    var filter by remember { mutableStateOf("all") }
    var showPrefs by remember { mutableStateOf(false) }
    var confirmClear by remember { mutableStateOf(false) }

    LaunchedEffect(confirmClear) {
        if (!confirmClear) return@LaunchedEffect
        delay(3500)
        confirmClear = false
    }

    val filtered = remember(items, filter) {
        when (filter) {
            "unread" -> items.filter { !it.read }
            "downloads" -> items.filter { it.kind == "download_completed" || it.kind == "download_failed" }
            "episodes" -> items.filter { it.kind == "new_episode" }
            "system" -> items.filter { it.kind == "plugin_update" || it.kind == "app_update" || it.kind == "system" }
            else -> items
        }
    }
    val unreadCount = remember(items) { items.count { !it.read } }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Action toolbar
        Surface(shape = RoundedCornerShape(14.dp), color = palette.bgSurface) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = if (unreadCount > 0) {
                            VesselI18n.tr("notifications.unread_count", "{count} unread").replace("{count}", "$unreadCount")
                        } else {
                            VesselI18n.tr("notifications.all_read", "All caught up")
                        },
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = if (unreadCount > 0) palette.accent else palette.textMuted,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (unreadCount > 0) {
                            VesselCompactIconButton(size = 32.dp, onClick = { repo.markAllNotificationsRead() }) {
                                Icon(
                                    Icons.Default.DoneAll,
                                    contentDescription = VesselI18n.tr("notifications.mark_all_read"),
                                    tint = palette.accent,
                                    modifier = Modifier.size(17.dp),
                                )
                            }
                        }
                        if (items.isNotEmpty()) {
                            VesselOutlinedButton(
                                onClick = {
                                    if (!confirmClear) {
                                        confirmClear = true
                                    } else {
                                        confirmClear = false
                                        repo.clearNotifications()
                                    }
                                },
                            ) {
                                Icon(Icons.Default.DeleteSweep, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = if (confirmClear) {
                                        VesselI18n.tr("notifications.clear_confirm")
                                    } else {
                                        VesselI18n.tr("notifications.clear_all")
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (confirmClear) palette.danger else palette.textPrimary,
                                )
                            }
                        }
                        VesselCompactIconButton(
                            size = 32.dp,
                            containerColor = if (showPrefs) palette.accent.copy(alpha = 0.2f) else palette.bgElevated,
                            onClick = { showPrefs = !showPrefs },
                        ) {
                            Icon(
                                Icons.Default.Tune,
                                contentDescription = VesselI18n.tr("notifications.preferences"),
                                tint = if (showPrefs) palette.accent else palette.textMuted,
                                modifier = Modifier.size(17.dp),
                            )
                        }
                    }
                }

                AnimatedVisibility(visible = showPrefs) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        HorizontalDivider(color = palette.border.copy(alpha = 0.35f))
                        VesselSwitchRow(
                            title = VesselI18n.tr("settings.download_notifications"),
                            subtitle = VesselI18n.tr("settings.download_notifications_desc"),
                            checked = prefs.playback.downloadNotificationsEnabled,
                            onCheckedChange = { enabled ->
                                if (enabled) repo.requestNotificationPermissionIfNeeded()
                                scope.launch {
                                    repo.updateUiPreferences { cur ->
                                        cur.copy(playback = cur.playback.copy(downloadNotificationsEnabled = enabled))
                                    }
                                }
                            },
                        )
                        VesselSwitchRow(
                            title = VesselI18n.tr("notifications.new_episode_pref"),
                            subtitle = VesselI18n.tr("notifications.new_episode_pref_desc"),
                            checked = prefs.playback.newEpisodeNotificationsEnabled,
                            onCheckedChange = { enabled ->
                                if (enabled) repo.requestNotificationPermissionIfNeeded()
                                scope.launch {
                                    repo.updateUiPreferences { cur ->
                                        cur.copy(playback = cur.playback.copy(newEpisodeNotificationsEnabled = enabled))
                                    }
                                }
                            },
                        )
                        VesselSwitchRow(
                            title = VesselI18n.tr("notifications.update_pref"),
                            subtitle = VesselI18n.tr("notifications.update_pref_desc"),
                            checked = prefs.playback.updateNotificationsEnabled,
                            onCheckedChange = { enabled ->
                                scope.launch {
                                    repo.updateUiPreferences { cur ->
                                        cur.copy(playback = cur.playback.copy(updateNotificationsEnabled = enabled))
                                    }
                                }
                            },
                        )
                        HorizontalDivider(color = palette.border.copy(alpha = 0.25f))
                        val ctx = androidx.compose.ui.platform.LocalContext.current
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                VesselI18n.tr("notifications.check_interval", "New episode check interval"),
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium,
                            )
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(3, 6, 12, 24).forEach { hrs ->
                                    VesselFilterChip(
                                        selected = prefs.playback.episodeCheckIntervalHours == hrs,
                                        onClick = {
                                            scope.launch {
                                                repo.updateUiPreferences { cur ->
                                                    cur.copy(playback = cur.playback.copy(episodeCheckIntervalHours = hrs))
                                                }
                                                dev.falsis.vessel.service.NewEpisodeCheckWorker.schedule(
                                                    ctx,
                                                    intervalHours = hrs,
                                                    wifiOnly = prefs.playback.episodeCheckWifiOnly,
                                                )
                                            }
                                        },
                                        label = "${hrs}h",
                                    )
                                }
                                VesselOutlinedButton(
                                    onClick = {
                                        scope.launch {
                                            runCatching { repo.checkNewEpisodes() }
                                            runCatching { repo.refreshNotifications() }
                                        }
                                    },
                                ) {
                                    Text(VesselI18n.tr("notifications.check_now", "Check Now"), style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                        VesselSwitchRow(
                            title = VesselI18n.tr("notifications.wifi_only", "Check on Wi-Fi only"),
                            checked = prefs.playback.episodeCheckWifiOnly,
                            onCheckedChange = { wifiOnly ->
                                scope.launch {
                                    repo.updateUiPreferences { cur ->
                                        cur.copy(playback = cur.playback.copy(episodeCheckWifiOnly = wifiOnly))
                                    }
                                    dev.falsis.vessel.service.NewEpisodeCheckWorker.schedule(
                                        ctx,
                                        intervalHours = prefs.playback.episodeCheckIntervalHours,
                                        wifiOnly = wifiOnly,
                                    )
                                }
                            },
                        )
                        VesselSwitchRow(
                            title = VesselI18n.tr("notifications.quiet_hours", "Quiet hours (23:00 – 08:00)"),
                            subtitle = VesselI18n.tr("notifications.quiet_hours_desc", "Silence new-episode system alerts during night hours."),
                            checked = prefs.playback.quietHoursEnabled,
                            onCheckedChange = { q ->
                                scope.launch {
                                    repo.updateUiPreferences { cur ->
                                        cur.copy(playback = cur.playback.copy(quietHoursEnabled = q))
                                    }
                                }
                            },
                        )
                    }
                }

                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        "all" to VesselI18n.tr("notifications.filter_all"),
                        "unread" to VesselI18n.tr("notifications.filter_unread"),
                        "downloads" to VesselI18n.tr("notifications.filter_downloads"),
                        "episodes" to VesselI18n.tr("notifications.filter_episodes"),
                        "system" to VesselI18n.tr("notifications.filter_system"),
                    ).forEach { (key, label) ->
                        VesselFilterChip(
                            selected = filter == key,
                            onClick = { filter = key },
                            label = label,
                        )
                    }
                }
            }
        }

        if (filtered.isEmpty()) {
            Surface(shape = RoundedCornerShape(14.dp), color = palette.bgSurface) {
                Box(
                    modifier = Modifier.fillMaxWidth().padding(28.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(VesselI18n.tr("notifications.empty"), color = palette.textMuted)
                }
            }
        } else {
            Surface(shape = RoundedCornerShape(14.dp), color = palette.bgSurface) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    filtered.forEachIndexed { idx, item ->
                        NotificationItemRow(
                            item = item,
                            onClick = {
                                if (!item.read) repo.setNotificationRead(item.id, true)
                                when {
                                    !item.pluginId.isNullOrBlank() && !item.nativeId.isNullOrBlank() && onOpenDetails != null ->
                                        onOpenDetails(item.pluginId, item.nativeId)
                                    (item.kind == "download_completed" || item.kind == "download_failed") && onOpenDownloads != null ->
                                        onOpenDownloads()
                                    (item.kind == "app_update" || item.kind == "plugin_update") && onOpenUpdates != null ->
                                        onOpenUpdates()
                                }
                            },
                            onToggleRead = { repo.setNotificationRead(item.id, !item.read) },
                            onDelete = { repo.deleteNotification(item.id) },
                        )
                        if (idx < filtered.lastIndex) {
                            HorizontalDivider(color = palette.border.copy(alpha = 0.35f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NotificationItemRow(
    item: AppNotification,
    onClick: () -> Unit,
    onToggleRead: () -> Unit,
    onDelete: () -> Unit,
) {
    val palette = LocalVesselPalette.current
    val (icon, tint) = when (item.kind) {
        "download_completed" -> Icons.Default.DownloadDone to palette.success
        "download_failed" -> Icons.Default.ErrorOutline to palette.danger
        "new_episode" -> Icons.Default.Notifications to palette.accent
        "app_update", "plugin_update" -> Icons.Default.SystemUpdate to palette.accent
        else -> Icons.Default.CheckCircle to palette.textMuted
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(if (!item.read) palette.accent.copy(alpha = 0.07f) else palette.bgSurface)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(tint.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (!item.read) {
                    Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(palette.accent))
                }
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (!item.read) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = formatRelativeTime(item.createdAtEpochMs),
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textMuted,
                )
            }
            Text(
                text = item.body,
                style = MaterialTheme.typography.bodySmall,
                color = palette.textMuted,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
            VesselCompactIconButton(size = 28.dp, onClick = onToggleRead) {
                Icon(
                    imageVector = if (item.read) Icons.Default.MarkEmailUnread else Icons.Default.MarkEmailRead,
                    contentDescription = if (item.read) VesselI18n.tr("notifications.mark_unread") else VesselI18n.tr("notifications.mark_read"),
                    tint = palette.textMuted,
                    modifier = Modifier.size(16.dp),
                )
            }
            VesselCompactIconButton(size = 28.dp, onClick = onDelete) {
                Icon(
                    imageVector = Icons.Default.Delete,
                    contentDescription = VesselI18n.tr("common.delete"),
                    tint = palette.danger.copy(alpha = 0.85f),
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}
