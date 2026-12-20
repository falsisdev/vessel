package dev.falsis.vessel.tv.ui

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
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Text
import dev.falsis.vessel.data.Episode
import dev.falsis.vessel.data.EpisodeSubscription
import dev.falsis.vessel.data.LibraryItem
import dev.falsis.vessel.data.MediaDetail
import dev.falsis.vessel.data.MediaRef
import dev.falsis.vessel.data.PlaybackProgress
import dev.falsis.vessel.data.StreamResult
import dev.falsis.vessel.data.VesselRepository
import dev.falsis.vessel.ui.i18n.VesselI18n
import dev.falsis.vessel.ui.theme.LocalVesselPalette
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun TvDetailsScreen(
    repo: VesselRepository,
    pluginId: String,
    nativeId: String,
    onBack: () -> Unit,
    onPlay: (detail: MediaDetail, episode: Episode, streams: StreamResult) -> Unit,
) {
    val palette = LocalVesselPalette.current
    val scope = rememberCoroutineScope()
    val prefs by repo.uiPreferences.collectAsState()
    var detail by remember { mutableStateOf<MediaDetail?>(null) }
    var loading by remember { mutableStateOf(true) }
    var resolving by remember { mutableStateOf(false) }
    var selectedSeason by remember { mutableIntStateOf(1) }
    var libraryStatus by remember { mutableStateOf<String?>(null) }
    var showStatusModal by remember { mutableStateOf(false) }
    var isSubscribed by remember { mutableStateOf(false) }
    var watchProgressMap by remember { mutableStateOf<Map<String, PlaybackProgress>>(emptyMap()) }
    val primaryFocus = remember { FocusRequester() }

    LaunchedEffect(pluginId, nativeId) {
        loading = true
        runCatching { repo.getDetails(pluginId, nativeId) }
            .onSuccess { d ->
                detail = d
                val firstSeason = d.episodes.minOfOrNull { it.season }
                if (firstSeason != null) selectedSeason = firstSeason
            }
            .onFailure { repo.notifyError(it, "Detaylar yüklenemedi") }
        runCatching {
            libraryStatus = repo.listLibrary().firstOrNull {
                it.media.pluginId == pluginId && it.media.nativeId == nativeId
            }?.status
            watchProgressMap = repo.listMediaWatchProgress(pluginId, nativeId).associateBy { it.streamId }
            isSubscribed = repo.listEpisodeSubscriptions().any { it.pluginId == pluginId && it.nativeId == nativeId }
        }
        loading = false
        delay(80)
        runCatching { primaryFocus.requestFocus() }
    }

    fun playEpisode(ep: Episode) {
        val d = detail ?: return
        if (resolving) return
        resolving = true
        scope.launch {
            runCatching { repo.getStreams(pluginId, ep.streamId) }
                .onSuccess { sr ->
                    if (sr.streams.isEmpty()) {
                        repo.notify(VesselI18n.tr("details.no_streams", "Akış bulunamadı"))
                    } else {
                        onPlay(d, ep, sr)
                    }
                }
                .onFailure { repo.notifyError(it, "Akışlar yüklenemedi") }
            resolving = false
        }
    }

    val d = detail
    Box(modifier = Modifier.fillMaxSize()) {
        TvImmersiveBackdrop(imageUrl = if (prefs.details.showBackdrop) (d?.backdrop ?: d?.poster) else null)

        if (loading) {
            CircularProgressIndicator(
                color = palette.accent,
                modifier = Modifier.align(Alignment.Center).size(32.dp),
            )
            return
        }
        if (d == null) {
            Column(
                modifier = Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(VesselI18n.tr("common.empty", "İçerik bulunamadı"), color = Color.White)
                TvSecondaryButton(
                    label = VesselI18n.tr("common.back", "Geri"),
                    icon = Icons.AutoMirrored.Filled.ArrowBack,
                    modifier = Modifier.focusRequester(primaryFocus),
                    onClick = onBack,
                )
            }
            return
        }

        val seasons = remember(d.episodes) { d.episodes.map { it.season }.distinct().sorted() }
        val filteredEps = remember(d.episodes, selectedSeason, seasons) {
            if (seasons.size > 1) d.episodes.filter { it.season == selectedSeason } else d.episodes
        }
        val firstEp = filteredEps.firstOrNull() ?: d.episodes.firstOrNull()

        LazyColumn(
            modifier = Modifier.fillMaxSize().tvLazyFocusPassThrough(),
            contentPadding = PaddingValues(horizontal = 32.dp, vertical = 22.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                Column(modifier = Modifier.fillMaxWidth(0.74f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = d.title,
                        fontSize = 28.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val meta = listOfNotNull(
                        d.year?.toString(),
                        d.rating?.takeIf { it > 0f }?.let { "★ %.1f".format(it) },
                        d.genres.take(4).joinToString(", ").takeIf { it.isNotBlank() },
                    ).joinToString(" · ")
                    if (meta.isNotBlank()) {
                        Text(meta, fontSize = 13.sp, color = Color.White.copy(alpha = 0.80f))
                    }
                    d.synopsis?.takeIf { it.isNotBlank() }?.let { syn ->
                        Text(
                            text = syn,
                            fontSize = 13.sp,
                            lineHeight = 19.sp,
                            color = Color.White.copy(alpha = 0.78f),
                            maxLines = 4,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(top = 4.dp),
                    ) {
                        if (firstEp != null) {
                            TvPrimaryButton(
                                label = if (resolving) VesselI18n.tr("common.loading", "Yükleniyor…") else VesselI18n.tr("home.watch_now", "Şimdi İzle"),
                                icon = Icons.Default.PlayArrow,
                                modifier = Modifier.focusRequester(primaryFocus),
                                onClick = { playEpisode(firstEp) },
                            )
                        }
                        TvSecondaryButton(
                            label = if (libraryStatus != null) VesselI18n.tr("library.$libraryStatus", "Listede") else VesselI18n.tr("discover.add_to_list", "Listeye Ekle"),
                            icon = if (libraryStatus != null) Icons.Default.Check else Icons.Default.Add,
                            onClick = { showStatusModal = true },
                        )
                        if (d.type != "movie") {
                            TvSecondaryButton(
                                label = if (isSubscribed) "Takipte" else "Yeni Bölüm Bildirimi",
                                icon = if (isSubscribed) Icons.Default.NotificationsActive else Icons.Default.Notifications,
                                onClick = {
                                    scope.launch {
                                        runCatching {
                                            val next = repo.toggleEpisodeSubscription(
                                                EpisodeSubscription(
                                                    pluginId = pluginId,
                                                    nativeId = nativeId,
                                                    title = d.title,
                                                    posterUrl = d.poster,
                                                    knownEpisodeCount = d.episodes.size,
                                                ),
                                            )
                                            isSubscribed = next
                                            repo.notify(if (next) "Yeni bölüm bildirimleri açıldı" else "Takip bırakıldı")
                                        }
                                    }
                                },
                            )
                        }
                        TvSecondaryButton(
                            label = VesselI18n.tr("common.back", "Geri"),
                            icon = Icons.AutoMirrored.Filled.ArrowBack,
                            onClick = onBack,
                        )
                    }
                }
            }

            if (seasons.size > 1) {
                item {
                    LazyRow(modifier = Modifier.tvLazyFocusPassThrough(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(seasons) { s ->
                            TvFilterChip(
                                label = "${VesselI18n.tr("details.season", "Sezon")} $s",
                                selected = selectedSeason == s,
                                onClick = { selectedSeason = s },
                            )
                        }
                    }
                }
            }

            if (filteredEps.isNotEmpty()) {
                item {
                    Text(
                        text = "${VesselI18n.tr("details.episodes", "Bölümler")} (${filteredEps.size})",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                    )
                }
                item {
                    LazyRow(modifier = Modifier.tvLazyFocusPassThrough(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(filteredEps, key = { it.streamId }) { ep ->
                            val prog = watchProgressMap[ep.streamId]
                            val frac = if (prog != null && prog.durationMs > 0L) {
                                (prog.positionMs.toFloat() / prog.durationMs.toFloat()).coerceIn(0.03f, 1f)
                            } else null
                            val epTitle = if (prefs.details.hideEpisodeOverviews) {
                                "Bölüm ${ep.episode}"
                            } else {
                                ep.title?.takeIf { it.isNotBlank() } ?: "Bölüm ${ep.episode}"
                            }
                            TvMediaCard(
                                title = "S%02d · E%02d  %s".format(ep.season, ep.episode, epTitle),
                                posterUrl = if (prefs.details.hideEpisodeThumbnails) (d.backdrop ?: d.poster) else (ep.thumbnail ?: d.backdrop ?: d.poster),
                                subtitle = ep.airDate,
                                badge = if (prog?.completed == true) "✓" else null,
                                progressFraction = frac,
                                width = 186.dp,
                                aspectRatio = 16f / 9f,
                                onClick = { playEpisode(ep) },
                            )
                        }
                    }
                }
            }
        }
    }

    if (showStatusModal && d != null) {
        val statusFocus = remember { FocusRequester() }
        LaunchedEffect(Unit) {
            delay(60)
            runCatching { statusFocus.requestFocus() }
        }
        TvModalDialog(onDismissRequest = { showStatusModal = false }, maxWidth = 440.dp) {
            Text(
                text = VesselI18n.tr("library.select_status", "Kütüphane Durumu"),
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White,
            )
            val statuses = listOf(
                "watching" to VesselI18n.tr("library.watching", "İzleniyor"),
                "plan_to_watch" to VesselI18n.tr("library.plan_to_watch", "İzlenecek"),
                "completed" to VesselI18n.tr("library.completed", "Tamamlandı"),
                "on_hold" to VesselI18n.tr("library.on_hold", "Beklemede"),
                "dropped" to VesselI18n.tr("library.dropped", "Bırakıldı"),
            )
            statuses.forEachIndexed { idx, (key, lbl) ->
                TvModalToggleRow(
                    title = lbl,
                    checked = libraryStatus == key,
                    onClick = {
                        scope.launch {
                            runCatching {
                                repo.upsertLibrary(
                                    LibraryItem(
                                        media = MediaRef(pluginId, nativeId),
                                        mediaType = d.type,
                                        isAnime = d.isAnime,
                                        title = d.title,
                                        posterUrl = d.poster,
                                        year = d.year,
                                        status = key,
                                    ),
                                )
                                libraryStatus = key
                                repo.notify("${d.title} · $lbl")
                            }
                            showStatusModal = false
                        }
                    },
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (libraryStatus != null) {
                    TvSecondaryButton(
                        label = VesselI18n.tr("common.remove", "Listeden Kaldır"),
                        modifier = Modifier.focusRequester(statusFocus),
                        onClick = {
                            scope.launch {
                                runCatching { repo.deleteLibraryItem(pluginId, nativeId) }
                                libraryStatus = null
                                showStatusModal = false
                            }
                        },
                    )
                }
                TvSecondaryButton(
                    label = VesselI18n.tr("common.close", "Kapat"),
                    modifier = if (libraryStatus == null) Modifier.focusRequester(statusFocus) else Modifier,
                    onClick = { showStatusModal = false },
                )
            }
        }
    }
}
