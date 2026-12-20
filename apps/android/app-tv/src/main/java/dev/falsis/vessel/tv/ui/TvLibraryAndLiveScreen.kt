package dev.falsis.vessel.tv.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Surface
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
import dev.falsis.vessel.data.AppNotification
import dev.falsis.vessel.data.Episode
import dev.falsis.vessel.data.HomeSection
import dev.falsis.vessel.data.LibraryItem
import dev.falsis.vessel.data.MediaDetail
import dev.falsis.vessel.data.MediaSummary
import dev.falsis.vessel.data.StoredIptvChannel
import dev.falsis.vessel.data.StoredIptvProfile
import dev.falsis.vessel.data.StreamCandidate
import dev.falsis.vessel.data.StreamResult
import dev.falsis.vessel.data.VesselRepository
import dev.falsis.vessel.ui.i18n.VesselI18n
import dev.falsis.vessel.ui.theme.LocalVesselPalette
import kotlinx.coroutines.launch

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
fun TvLiveTvScreen(
    repo: VesselRepository,
    firstFocusRequester: FocusRequester = remember { FocusRequester() },
    onOpenOnboarding: () -> Unit,
    onPlayLive: (
        pluginId: String,
        detail: MediaDetail,
        episode: Episode,
        streams: StreamResult,
        zapList: List<TvLiveZapChannel>,
        zapIdx: Int,
    ) -> Unit,
) {
    val palette = LocalVesselPalette.current
    val scope = rememberCoroutineScope()
    val plugins by repo.plugins.collectAsState()
    val prefs by repo.uiPreferences.collectAsState()
    val liveViewMode = prefs.liveTv.viewMode.ifBlank { "compact_cards" }
    val livePlugins = remember(plugins) {
        plugins.filter { it.enabled && it.manifest.capabilities.contains("live_tv") }
    }

    var mode by remember { mutableStateOf("plugins") } // plugins | iptv
    var selectedPluginId by remember(livePlugins) { mutableStateOf(livePlugins.firstOrNull()?.manifest?.id) }
    var sections by remember { mutableStateOf<List<HomeSection>>(emptyList()) }
    var selectedSectionId by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(false) }

    // IPTV State
    var iptvProfiles by remember { mutableStateOf<List<StoredIptvProfile>>(emptyList()) }
    var activeProfileId by remember { mutableStateOf<String?>(null) }
    var iptvGroups by remember { mutableStateOf<List<String>>(emptyList()) }
    var activeGroup by remember { mutableStateOf<String?>(null) }
    var favoritesOnly by remember { mutableStateOf(false) }
    var iptvChannels by remember { mutableStateOf<List<StoredIptvChannel>>(emptyList()) }

    LaunchedEffect(selectedPluginId, mode) {
        if (mode == "plugins") {
            val pid = selectedPluginId ?: return@LaunchedEffect
            loading = true
            runCatching { repo.getHomeFeeds(listOf(pid)) }
                .onSuccess { res ->
                    sections = res.firstOrNull()?.sections.orEmpty()
                    selectedSectionId = sections.firstOrNull()?.id
                }
            loading = false
        } else {
            loading = true
            runCatching {
                val profs = repo.listIptvProfiles()
                iptvProfiles = profs
                if (activeProfileId == null || profs.none { it.id == activeProfileId }) {
                    activeProfileId = profs.firstOrNull()?.id
                }
            }
            loading = false
        }
    }

    LaunchedEffect(activeProfileId, activeGroup, favoritesOnly, mode) {
        if (mode != "iptv") return@LaunchedEffect
        val pid = activeProfileId ?: return@LaunchedEffect
        runCatching {
            iptvGroups = repo.listIptvGroups(pid)
            iptvChannels = repo.searchIptvChannels(
                profileId = pid,
                query = "",
                groupTitle = activeGroup,
                favoritesOnly = favoritesOnly,
            )
        }
    }

    val activeItems: List<MediaSummary> = remember(sections, selectedSectionId) {
        sections.firstOrNull { it.id == selectedSectionId }?.items
            ?: sections.firstOrNull()?.items.orEmpty()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0A0C12))
            .padding(horizontal = 26.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = VesselI18n.tr("nav.live_tv", "Canlı TV"),
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                )
                TvFilterChip(
                    label = VesselI18n.tr("live.plugin_channels", "Eklenti Kanalları"),
                    selected = mode == "plugins",
                    modifier = Modifier.focusRequester(firstFocusRequester),
                    onClick = { mode = "plugins" },
                )
                TvFilterChip(
                    label = "IPTV (${iptvProfiles.size})",
                    selected = mode == "iptv",
                    onClick = { mode = "iptv" },
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                listOf(
                    "compact_cards" to "Kartlar",
                    "showcase_tiles" to "Karolar",
                    "logo_wall" to "Logo Duvarı",
                    "compact_list" to "Liste",
                ).forEach { (vmKey, vmLabel) ->
                    TvFilterChip(
                        label = vmLabel,
                        selected = liveViewMode == vmKey,
                        onClick = {
                            scope.launch {
                                repo.updateUiPreferences { cur ->
                                    cur.copy(liveTv = cur.liveTv.copy(viewMode = vmKey))
                                }
                            }
                        },
                    )
                }
                if (mode == "iptv") {
                    TvSecondaryButton(
                        label = "M3U (QR)",
                        icon = Icons.Default.QrCode2,
                        onClick = onOpenOnboarding,
                    )
                    activeProfileId?.let { pid ->
                        TvSecondaryButton(
                            label = VesselI18n.tr("common.refresh", "Eşitle"),
                            icon = Icons.Default.Refresh,
                            onClick = {
                                scope.launch {
                                    loading = true
                                    runCatching {
                                        repo.syncIptvProfile(pid)
                                        iptvGroups = repo.listIptvGroups(pid)
                                        iptvChannels = repo.searchIptvChannels(pid, "", activeGroup, favoritesOnly)
                                    }
                                    loading = false
                                }
                            },
                        )
                    }
                }
            }
        }

        if (mode == "plugins") {
            if (livePlugins.size > 1) {
                LazyRow(modifier = Modifier.tvLazyFocusPassThrough(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(livePlugins, key = { it.manifest.id }) { p ->
                        TvFilterChip(
                            label = p.manifest.name,
                            selected = p.manifest.id == selectedPluginId,
                            onClick = { selectedPluginId = p.manifest.id },
                        )
                    }
                }
            }

            if (sections.isNotEmpty()) {
                LazyRow(modifier = Modifier.tvLazyFocusPassThrough(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(sections, key = { it.id }) { sec ->
                        TvFilterChip(
                            label = "${sec.title} (${sec.items.size})",
                            selected = sec.id == selectedSectionId,
                            onClick = { selectedSectionId = sec.id },
                        )
                    }
                }
            }

            if (loading) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = palette.accent, modifier = Modifier.size(30.dp))
                }
            } else if (activeItems.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = VesselI18n.tr("live.empty", "Canlı TV kanalı bulunamadı"),
                        fontSize = 14.sp,
                        color = Color.White.copy(alpha = 0.6f),
                    )
                }
            } else {
                val gridCols = when (liveViewMode) {
                    "compact_list" -> GridCells.Fixed(1)
                    "showcase_tiles" -> GridCells.Adaptive(minSize = 196.dp)
                    "logo_wall" -> GridCells.Adaptive(minSize = 112.dp)
                    else -> GridCells.Adaptive(minSize = 164.dp)
                }
                LazyVerticalGrid(
                    columns = gridCols,
                    modifier = Modifier.tvLazyFocusPassThrough(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 28.dp),
                ) {
                    itemsIndexed(activeItems, key = { idx, it -> "${it.nativeId}:$idx" }) { _, ch ->
                        TvChannelTileByMode(
                            viewMode = liveViewMode,
                            name = ch.title,
                            category = sections.firstOrNull { it.id == selectedSectionId }?.title ?: "Canlı",
                            logoUrl = ch.poster,
                            isFavorite = false,
                            onClick = {
                                val pid = selectedPluginId ?: return@TvChannelTileByMode
                                scope.launch {
                                    runCatching {
                                        val detail = repo.getDetails(pid, ch.nativeId)
                                        val ep = detail.episodes.firstOrNull()
                                            ?: Episode(streamId = ch.nativeId, season = 0, episode = 0, title = ch.title)
                                        val streams = repo.getStreams(pid, ep.streamId)
                                        if (streams.streams.isNotEmpty()) {
                                            onPlayLive(pid, detail, ep, streams, emptyList(), 0)
                                        } else {
                                            repo.notify("Bu kanal için yayın akışı bulunamadı")
                                        }
                                    }.onFailure { repo.notifyError(it, "Canlı yayın açılamadı") }
                                }
                            },
                        )
                    }
                }
            }
        } else {
            // IPTV Profiles + Groups + Favorites + Channel Zapping
            if (iptvProfiles.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text("Henüz IPTV (M3U) profili eklenmedi", fontSize = 15.sp, color = Color.White.copy(alpha = 0.72f))
                        TvPrimaryButton(label = "Telefonla M3U Ekle (QR)", icon = Icons.Default.QrCode2, onClick = onOpenOnboarding)
                    }
                }
            } else {
                LazyRow(modifier = Modifier.tvLazyFocusPassThrough(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(iptvProfiles, key = { it.id }) { prof ->
                        TvFilterChip(
                            label = prof.name,
                            selected = prof.id == activeProfileId,
                            onClick = {
                                activeProfileId = prof.id
                                activeGroup = null
                            },
                        )
                    }
                    item {
                        TvFilterChip(
                            label = VesselI18n.tr("live.favorites", "Favoriler"),
                            icon = Icons.Default.Star,
                            selected = favoritesOnly,
                            onClick = { favoritesOnly = !favoritesOnly },
                        )
                    }
                }

                if (iptvGroups.isNotEmpty()) {
                    LazyRow(modifier = Modifier.tvLazyFocusPassThrough(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        item {
                            TvFilterChip(
                                label = VesselI18n.tr("common.all", "Tümü"),
                                selected = activeGroup == null,
                                onClick = { activeGroup = null },
                            )
                        }
                        items(iptvGroups.take(24)) { grp ->
                            TvFilterChip(
                                label = grp,
                                selected = activeGroup == grp,
                                onClick = { activeGroup = grp },
                            )
                        }
                    }
                }

                val iptvGridCols = when (liveViewMode) {
                    "compact_list" -> GridCells.Fixed(1)
                    "showcase_tiles" -> GridCells.Adaptive(minSize = 196.dp)
                    "logo_wall" -> GridCells.Adaptive(minSize = 112.dp)
                    else -> GridCells.Adaptive(minSize = 164.dp)
                }
                LazyVerticalGrid(
                    columns = iptvGridCols,
                    modifier = Modifier.tvLazyFocusPassThrough(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 28.dp),
                ) {
                    itemsIndexed(iptvChannels, key = { _, c -> c.id }) { idx, ch ->
                        TvChannelTileByMode(
                            viewMode = liveViewMode,
                            name = ch.name,
                            category = ch.groupTitle ?: "IPTV",
                            logoUrl = ch.logoUrl,
                            isFavorite = ch.isFavorite,
                            onClick = {
                                scope.launch {
                                    runCatching {
                                        val playUrl = repo.playIptvChannel(ch, ch.userAgent)
                                        val detail = MediaDetail(nativeId = ch.streamUrl, type = "live", title = ch.name, poster = ch.logoUrl)
                                        val ep = Episode(streamId = ch.streamUrl, season = 0, episode = 0, title = ch.groupTitle)
                                        val sr = StreamResult(streams = listOf(StreamCandidate(url = playUrl, label = ch.name, isDefault = true)))
                                        val zapList = iptvChannels.map {
                                            TvLiveZapChannel(
                                                title = it.name,
                                                url = it.streamUrl,
                                                headers = if (!it.userAgent.isNullOrBlank()) mapOf("User-Agent" to it.userAgent!!) else emptyMap(),
                                            )
                                        }
                                        onPlayLive("iptv", detail, ep, sr, zapList, idx)
                                    }.onFailure { repo.notifyError(it, "Kanal açılamadı") }
                                }
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TvChannelTileByMode(
    viewMode: String,
    name: String,
    category: String,
    logoUrl: String?,
    isFavorite: Boolean,
    onClick: () -> Unit,
) {
    val palette = LocalVesselPalette.current
    when (viewMode) {
        "logo_wall" -> {
            TvFocusableSurface(
                onClick = onClick,
                modifier = Modifier.fillMaxWidth().height(104.dp),
                shape = RoundedCornerShape(12.dp),
                containerColor = Color(0xFF141824),
                focusedContainerColor = Color(0xFF1F2638),
                borderColor = Color.White.copy(alpha = 0.09f),
                focusedBorderColor = Color.White,
                focusedScale = 1.06f,
            ) {
                Column(
                    modifier = Modifier.fillMaxSize().padding(8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Box(
                        modifier = Modifier.size(54.dp).clip(RoundedCornerShape(8.dp)).background(Color.White.copy(alpha = 0.06f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (!logoUrl.isNullOrBlank()) {
                            AsyncImage(model = logoUrl, contentDescription = name, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize().padding(5.dp))
                        } else {
                            Icon(Icons.Default.LiveTv, contentDescription = null, tint = palette.accent, modifier = Modifier.size(24.dp))
                        }
                    }
                    Spacer(Modifier.height(5.dp))
                    Text(name, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }

        "showcase_tiles" -> {
            TvFocusableSurface(
                onClick = onClick,
                modifier = Modifier.fillMaxWidth().height(114.dp),
                shape = RoundedCornerShape(12.dp),
                containerColor = Color(0xFF141824),
                focusedContainerColor = Color(0xFF1F2638),
                borderColor = Color.White.copy(alpha = 0.10f),
                focusedBorderColor = Color.White,
                focusedScale = 1.04f,
            ) {
                Column(
                    modifier = Modifier.fillMaxSize().padding(12.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier.size(48.dp).clip(RoundedCornerShape(10.dp)).background(Color.White.copy(alpha = 0.08f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (!logoUrl.isNullOrBlank()) {
                                AsyncImage(model = logoUrl, contentDescription = name, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize().padding(5.dp))
                            } else {
                                Icon(Icons.Default.LiveTv, contentDescription = null, tint = palette.accent, modifier = Modifier.size(22.dp))
                            }
                        }
                        Box(
                            modifier = Modifier.clip(RoundedCornerShape(999.dp)).background(Color(0xFFEF4444).copy(alpha = 0.22f)).padding(horizontal = 7.dp, vertical = 2.dp),
                        ) {
                            Text("CANLI", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = Color(0xFFFCA5A5))
                        }
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(name, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(category, fontSize = 10.sp, color = Color.White.copy(alpha = 0.58f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }

        "compact_list" -> {
            TvFocusableSurface(
                onClick = onClick,
                modifier = Modifier.fillMaxWidth().height(54.dp),
                shape = RoundedCornerShape(10.dp),
                containerColor = Color(0xFF141824),
                focusedContainerColor = Color(0xFF1F2638),
                borderColor = Color.White.copy(alpha = 0.08f),
                focusedBorderColor = Color.White,
                focusedScale = 1.015f,
            ) {
                Row(
                    modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        modifier = Modifier.size(36.dp).clip(RoundedCornerShape(7.dp)).background(Color.White.copy(alpha = 0.07f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (!logoUrl.isNullOrBlank()) {
                            AsyncImage(model = logoUrl, contentDescription = name, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize().padding(4.dp))
                        } else {
                            Icon(Icons.Default.LiveTv, contentDescription = null, tint = palette.accent, modifier = Modifier.size(18.dp))
                        }
                    }
                    Text(name, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    Text(category, fontSize = 11.sp, color = Color.White.copy(alpha = 0.58f), maxLines = 1)
                    if (isFavorite) {
                        Icon(Icons.Default.Star, contentDescription = null, tint = Color(0xFFFACC15), modifier = Modifier.size(14.dp))
                    }
                }
            }
        }

        else -> {
            TvFocusableSurface(
                onClick = onClick,
                modifier = Modifier.fillMaxWidth().height(68.dp),
                shape = RoundedCornerShape(10.dp),
                containerColor = Color(0xFF141824),
                focusedContainerColor = Color(0xFF1F2638),
                borderColor = Color.White.copy(alpha = 0.09f),
                focusedBorderColor = Color.White,
                focusedScale = 1.04f,
            ) {
                Row(
                    modifier = Modifier.fillMaxSize().padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        modifier = Modifier.size(44.dp).clip(RoundedCornerShape(8.dp)).background(Color.White.copy(alpha = 0.08f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (!logoUrl.isNullOrBlank()) {
                            AsyncImage(model = logoUrl, contentDescription = name, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize().padding(4.dp))
                        } else {
                            Icon(Icons.Default.LiveTv, contentDescription = null, tint = palette.accent, modifier = Modifier.size(20.dp))
                        }
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(name, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            Box(modifier = Modifier.size(5.dp).clip(CircleShape).background(Color(0xFFEF4444)))
                            Text(category, fontSize = 10.sp, color = Color.White.copy(alpha = 0.56f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    if (isFavorite) {
                        Icon(Icons.Default.Star, contentDescription = null, tint = Color(0xFFFACC15), modifier = Modifier.size(14.dp))
                    }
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
