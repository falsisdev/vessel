package dev.falsis.vessel.tv.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import dev.falsis.vessel.data.AppNotification
import dev.falsis.vessel.data.LibraryItem
import dev.falsis.vessel.data.VesselRepository
import dev.falsis.vessel.ui.i18n.VesselI18n
import dev.falsis.vessel.ui.theme.LocalVesselPalette

@Composable
fun TvLibraryScreen(
    repo: VesselRepository,
    firstFocusRequester: FocusRequester = remember { FocusRequester() },
    onOpenDetails: (pluginId: String, nativeId: String) -> Unit,
) {
    val palette = LocalVesselPalette.current
    val prefs by repo.uiPreferences.collectAsState()
    val stats by repo.libraryStats.collectAsState()
    var filter by remember { mutableStateOf<String?>(null) }
    var items by remember { mutableStateOf<List<LibraryItem>>(emptyList()) }

    LaunchedEffect(filter) {
        runCatching {
            repo.refreshLibraryStats()
            items = repo.listLibrary(filter)
        }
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
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = VesselI18n.tr("nav.library", "Kütüphane"),
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("${VesselI18n.tr("common.all", "Tümü")}: ${stats.totalItems}", fontSize = 12.sp, color = Color.White.copy(alpha = 0.68f))
                Text("${VesselI18n.tr("library.watching", "İzleniyor")}: ${stats.watching}", fontSize = 12.sp, color = palette.accent)
                Text("${VesselI18n.tr("library.completed", "Tamamlandı")}: ${stats.completed}", fontSize = 12.sp, color = Color(0xFF4ADE80))
            }
        }

        LazyRow(modifier = Modifier.tvLazyFocusPassThrough(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val libFilters = listOf(
                null to VesselI18n.tr("common.all", "Tümü"),
                "watching" to VesselI18n.tr("library.watching", "İzleniyor"),
                "plan_to_watch" to VesselI18n.tr("library.plan_to_watch", "İzlenecek"),
                "completed" to VesselI18n.tr("library.completed", "Tamamlandı"),
                "on_hold" to VesselI18n.tr("library.on_hold", "Beklemede"),
                "dropped" to VesselI18n.tr("library.dropped", "Bırakıldı"),
            )
            items(libFilters) { (key, label) ->
                TvFilterChip(
                    label = label,
                    selected = filter == key,
                    modifier = if (key == null) Modifier.focusRequester(firstFocusRequester) else Modifier,
                    onClick = { filter = key },
                )
            }
        }

        if (items.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = VesselI18n.tr("library.empty", "Kütüphaneniz boş"),
                    fontSize = 14.sp,
                    color = Color.White.copy(alpha = 0.6f),
                )
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = tvCardBaseWidth(prefs.cards) + 8.dp),
                modifier = Modifier.tvLazyFocusPassThrough(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                contentPadding = PaddingValues(bottom = 28.dp),
            ) {
                items(items, key = { "${it.media.pluginId}:${it.media.nativeId}" }) { item ->
                    TvMediaCard(
                        title = item.title,
                        posterUrl = item.posterUrl,
                        subtitle = item.year?.toString(),
                        cardPrefs = prefs.cards,
                        onClick = { onOpenDetails(item.media.pluginId, item.media.nativeId) },
                    )
                }
            }
        }
    }
}

@Composable
fun TvNotificationsScreen(
    repo: VesselRepository,
    firstFocusRequester: FocusRequester = remember { FocusRequester() },
    onOpenDetails: (pluginId: String, nativeId: String) -> Unit,
) {
    val palette = LocalVesselPalette.current
    val notifications by repo.notifications.collectAsState()
    var filter by remember { mutableStateOf("all") } // all | unread | episodes | updates

    val filtered = remember(notifications, filter) {
        when (filter) {
            "unread" -> notifications.filter { !it.read }
            "episodes" -> notifications.filter { it.kind == "new_episode" }
            "updates" -> notifications.filter { it.kind == "app_update" || it.kind == "plugin_update" }
            else -> notifications
        }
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
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = VesselI18n.tr("notifications.title", "Bildirimler"),
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TvSecondaryButton(
                    label = VesselI18n.tr("notifications.mark_all_read", "Tümünü Okundu Yap"),
                    icon = Icons.Default.DoneAll,
                    onClick = { repo.markAllNotificationsRead() },
                )
                TvSecondaryButton(
                    label = VesselI18n.tr("notifications.clear_all", "Temizle"),
                    icon = Icons.Default.Delete,
                    onClick = { repo.clearNotifications() },
                )
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(
                "all" to "${VesselI18n.tr("common.all", "Tümü")} (${notifications.size})",
                "unread" to "${VesselI18n.tr("notifications.unread", "Okunmamış")} (${notifications.count { !it.read }})",
                "episodes" to VesselI18n.tr("notifications.filter_episodes", "Yeni Bölümler"),
                "updates" to VesselI18n.tr("notifications.filter_updates", "Güncellemeler"),
            ).forEach { (k, lbl) ->
                TvFilterChip(
                    label = lbl,
                    selected = filter == k,
                    modifier = if (k == "all") Modifier.focusRequester(firstFocusRequester) else Modifier,
                    onClick = { filter = k },
                )
            }
        }

        if (filtered.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.Default.Notifications, contentDescription = null, tint = Color.White.copy(alpha = 0.25f), modifier = Modifier.size(36.dp))
                    Text(
                        text = VesselI18n.tr("notifications.empty", "Bildirim bulunmuyor"),
                        fontSize = 14.sp,
                        color = Color.White.copy(alpha = 0.6f),
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.tvLazyFocusPassThrough(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 28.dp),
            ) {
                items(filtered, key = { it.id }) { item: AppNotification ->
                    Surface(
                        color = if (item.read) Color.White.copy(alpha = 0.04f) else palette.accent.copy(alpha = 0.12f),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, if (item.read) Color.White.copy(alpha = 0.08f) else palette.accent.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(item.title, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(item.body, fontSize = 11.sp, color = Color.White.copy(alpha = 0.72f), maxLines = 2, overflow = TextOverflow.Ellipsis)
                            }
                            if (!item.pluginId.isNullOrBlank() && !item.nativeId.isNullOrBlank()) {
                                TvPrimaryButton(
                                    label = VesselI18n.tr("common.open", "Aç"),
                                    onClick = {
                                        repo.setNotificationRead(item.id, true)
                                        onOpenDetails(item.pluginId!!, item.nativeId!!)
                                    },
                                )
                            }
                            TvSecondaryButton(
                                label = if (item.read) "Okunmadı" else "Okundu",
                                icon = Icons.Default.Check,
                                onClick = { repo.setNotificationRead(item.id, !item.read) },
                            )
                            TvSecondaryButton(
                                label = "",
                                icon = Icons.Default.Delete,
                                onClick = { repo.deleteNotification(item.id) },
                            )
                        }
                    }
                }
            }
        }
    }
}
