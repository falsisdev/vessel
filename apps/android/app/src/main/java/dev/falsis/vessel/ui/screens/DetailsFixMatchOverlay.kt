package dev.falsis.vessel.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import dev.falsis.vessel.data.MediaDetail
import dev.falsis.vessel.data.MetadataSearchHit
import dev.falsis.vessel.data.VesselRepository
import dev.falsis.vessel.ui.components.VesselButton
import dev.falsis.vessel.ui.components.VesselCompactIconButton
import dev.falsis.vessel.ui.components.VesselFilterChip
import dev.falsis.vessel.ui.components.VesselOutlinedTextField
import dev.falsis.vessel.ui.components.VesselTextButton
import dev.falsis.vessel.ui.components.rememberSafeCoroutineScope
import dev.falsis.vessel.ui.components.rememberSafeFocusRequester
import dev.falsis.vessel.ui.components.safeFocusRequester
import dev.falsis.vessel.ui.components.vesselDpadInputEscape
import dev.falsis.vessel.ui.components.vesselFocusBorder
import dev.falsis.vessel.ui.i18n.VesselI18n
import dev.falsis.vessel.ui.theme.LocalIsTvDevice
import dev.falsis.vessel.ui.theme.LocalVesselPalette
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Full-screen Fix Match overlay matching the Streams & Include Sources full-page design,
 * extracted from [DetailsScreen] to keep DEX register counts low and give full TV D-Pad support.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun FixMatchOverlay(
    repo: VesselRepository,
    pluginId: String,
    nativeId: String,
    detail: MediaDetail,
    onMatchUpdated: suspend () -> Unit,
    onClose: () -> Unit,
) {
    val palette = LocalVesselPalette.current
    val isTv = LocalIsTvDevice.current
    val scope = rememberSafeCoroutineScope(repo)

    val initialProvider = remember(detail.externalIds, detail.type, detail.isAnime) {
        when {
            detail.externalIds.tmdb != null -> if (detail.type == "movie") "tmdb_movie" else "tmdb_tv"
            detail.externalIds.anilist != null -> "anilist"
            detail.externalIds.mal != null -> "mal"
            detail.externalIds.kitsu != null -> "kitsu"
            detail.externalIds.simkl != null -> "simkl"
            detail.externalIds.imdb != null -> "imdb"
            detail.isAnime -> "anilist"
            detail.type == "movie" -> "tmdb_movie"
            else -> "tmdb_tv"
        }
    }
    val initialId = remember(detail.externalIds) {
        detail.externalIds.tmdb?.toString()
            ?: detail.externalIds.anilist?.toString()
            ?: detail.externalIds.mal?.toString()
            ?: detail.externalIds.kitsu?.toString()
            ?: detail.externalIds.simkl?.toString()
            ?: detail.externalIds.imdb
            ?: ""
    }

    var fixProvider by remember(detail.nativeId) { mutableStateOf(initialProvider) }
    var fixIdInput by remember(detail.nativeId) { mutableStateOf(initialId) }
    var disableMeta by remember(detail.nativeId) { mutableStateOf(false) }
    var searchQuery by remember(detail.nativeId) { mutableStateOf(detail.title) }
    var searchFilter by remember(detail.nativeId) { mutableStateOf("all") }
    var searchingMeta by remember(detail.nativeId) { mutableStateOf(false) }
    var savingMatch by remember(detail.nativeId) { mutableStateOf(false) }
    var hits by remember(detail.nativeId) { mutableStateOf<List<MetadataSearchHit>>(emptyList()) }
    var notes by remember(detail.nativeId) { mutableStateOf<List<String>>(emptyList()) }
    var showManual by remember(detail.nativeId) { mutableStateOf(false) }
    var searchJob by remember { mutableStateOf<Job?>(null) }
    var searchGen by remember { mutableIntStateOf(0) }

    fun closeOverlay() {
        searchGen += 1
        searchJob?.cancel()
        searchJob = null
        onClose()
    }

    fun runSearch(overrideFilter: String = searchFilter) {
        val q = searchQuery.trim()
        searchJob?.cancel()
        val gen = ++searchGen
        if (q.isEmpty()) {
            hits = emptyList()
            notes = emptyList()
            searchingMeta = false
            return
        }
        searchingMeta = true
        searchJob = scope.launch {
            try {
                val res = repo.searchMetadata(q, overrideFilter)
                if (gen == searchGen) {
                    hits = res.hits
                    notes = res.notes
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (err: Throwable) {
                if (gen == searchGen) {
                    notes = listOf(err.message ?: "Search failed")
                }
            } finally {
                if (gen == searchGen) {
                    searchingMeta = false
                }
            }
        }
    }

    fun buildCanonicalId(): String? {
        val raw = fixIdInput.trim()
        if (raw.isEmpty()) return null
        if (':' in raw) return raw
        return when (fixProvider) {
            "anilist" -> "anilist:$raw"
            "mal" -> "mal:$raw"
            "kitsu" -> "kitsu:$raw"
            "simkl" -> "simkl:$raw"
            "tmdb_movie" -> "tmdb:movie:$raw"
            "imdb" -> "imdb:$raw"
            else -> "tmdb:tv:$raw"
        }
    }

    DisposableEffect(Unit) {
        if (searchQuery.isNotBlank()) runSearch()
        onDispose {
            searchGen += 1
            searchJob?.cancel()
            searchJob = null
        }
    }

    val backFocus = rememberSafeFocusRequester()
    val refreshFocus = rememberSafeFocusRequester()
    val searchFieldFocus = rememberSafeFocusRequester()
    val searchBtnFocus = rememberSafeFocusRequester()
    val firstFilterFocus = rememberSafeFocusRequester()
    val firstHitFocus = rememberSafeFocusRequester()
    var autoFocusedFirstHit by remember { mutableStateOf(false) }
    var userInteracted by remember { mutableStateOf(false) }

    val horizontalPad = if (isTv) 28.dp else 16.dp

    LaunchedEffect(Unit) {
        if (isTv) {
            delay(60)
            backFocus.requestFocusSafely()
        }
    }
    LaunchedEffect(hits.isNotEmpty()) {
        if (isTv && hits.isNotEmpty() && !autoFocusedFirstHit && !userInteracted) {
            delay(60)
            if (firstHitFocus.requestFocusSafely()) {
                autoFocusedFirstHit = true
            }
        }
    }

    BackHandler(enabled = true) { closeOverlay() }
    Surface(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        awaitPointerEvent()
                    }
                }
            }
            .focusGroup(),
        color = palette.bgBase,
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            val headerImage = detail.backdrop?.takeIf { it.isNotBlank() }
                ?: detail.poster?.takeIf { it.isNotBlank() }
            if (!headerImage.isNullOrBlank()) {
                AsyncImage(
                    model = headerImage,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    alpha = 0.22f,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp)
                        .align(Alignment.TopCenter),
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp)
                        .align(Alignment.TopCenter)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    palette.bgBase.copy(alpha = 0.45f),
                                    palette.bgBase,
                                ),
                            ),
                        ),
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding(),
            ) {
                // Top Bar (matches Streams & Include Sources full-screen header)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusGroup()
                        .padding(horizontal = if (isTv) 24.dp else 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    VesselCompactIconButton(
                        size = 40.dp,
                        onClick = { closeOverlay() },
                        modifier = Modifier
                            .safeFocusRequester(backFocus)
                            .focusProperties {
                                up = FocusRequester.Cancel
                                left = FocusRequester.Cancel
                                right = refreshFocus.orDefault()
                                down = searchFieldFocus.orDefault()
                            },
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = VesselI18n.tr("common.back"),
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = detail.title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = VesselI18n.tr("details.fix_match"),
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    VesselCompactIconButton(
                        size = 40.dp,
                        onClick = { runSearch() },
                        modifier = Modifier
                            .safeFocusRequester(refreshFocus)
                            .onFocusChanged { if (it.isFocused) userInteracted = true }
                            .focusProperties {
                                up = FocusRequester.Cancel
                                right = FocusRequester.Cancel
                                left = backFocus.orDefault()
                                down = searchBtnFocus.orDefault()
                            },
                    ) {
                        Icon(
                            Icons.Default.Refresh,
                            contentDescription = VesselI18n.tr("common.retry"),
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }

                // Controls: Description + Search Bar + 6-Provider Filter Chips
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = horizontalPad, vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = VesselI18n.tr("details.fix_match_desc"),
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textMuted,
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusGroup(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        VesselOutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text(VesselI18n.tr("details.match_search_placeholder")) },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .safeFocusRequester(searchFieldFocus)
                                .onFocusChanged { if (it.isFocused) userInteracted = true }
                                .focusProperties {
                                    up = backFocus.orDefault()
                                    left = FocusRequester.Cancel
                                    right = searchBtnFocus.orDefault()
                                    down = firstFilterFocus.orDefault()
                                }
                                .vesselDpadInputEscape(
                                    isTextEmpty = searchQuery.isEmpty(),
                                    onSubmit = { runSearch() },
                                ),
                        )
                        VesselCompactIconButton(
                            onClick = { runSearch() },
                            size = 44.dp,
                            containerColor = palette.accent,
                            modifier = Modifier
                                .safeFocusRequester(searchBtnFocus)
                                .onFocusChanged { if (it.isFocused) userInteracted = true }
                                .focusProperties {
                                    up = refreshFocus.orDefault()
                                    left = searchFieldFocus.orDefault()
                                    right = FocusRequester.Cancel
                                    down = firstFilterFocus.orDefault()
                                },
                        ) {
                            Icon(
                                Icons.Default.Search,
                                contentDescription = VesselI18n.tr("common.search"),
                                tint = Color(0xFF11111B),
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusGroup()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        val filters = listOf(
                            "all" to VesselI18n.tr("common.all"),
                            "tmdb" to "TMDB",
                            "imdb" to "IMDb",
                            "simkl" to "Simkl",
                            "anilist" to "AniList",
                            "mal" to "MyAnimeList",
                            "kitsu" to "Kitsu",
                        )
                        filters.forEachIndexed { idx, (key, label) ->
                            VesselFilterChip(
                                selected = searchFilter == key,
                                onClick = {
                                    searchFilter = key
                                    runSearch(key)
                                },
                                label = label,
                                modifier = Modifier
                                    .then(if (idx == 0) Modifier.safeFocusRequester(firstFilterFocus) else Modifier)
                                    .onFocusChanged { if (it.isFocused) userInteracted = true }
                                    .focusProperties {
                                        up = searchFieldFocus.orDefault()
                                        if (hits.isNotEmpty()) {
                                            down = firstHitFocus.orDefault()
                                        }
                                    },
                            )
                        }
                    }
                }

                Spacer(Modifier.height(6.dp))

                // Main Scrollable Body: Notes + Search Results + Manual ID / Disable Controls
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .focusGroup(),
                    contentPadding = PaddingValues(horizontal = horizontalPad, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (notes.isNotEmpty()) {
                        item(key = "fix-notes") {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = palette.bgSurface,
                                border = BorderStroke(1.dp, palette.border.copy(alpha = 0.6f)),
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    notes.forEach { note ->
                                        Text(
                                            text = note,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = palette.textMuted,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (searchingMeta) {
                        item(key = "fix-loading") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 36.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(28.dp),
                                        strokeWidth = 2.5.dp,
                                    )
                                    Text(
                                        text = VesselI18n.tr("search.searching"),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = palette.textMuted,
                                    )
                                }
                            }
                        }
                    } else if (hits.isEmpty()) {
                        item(key = "fix-empty") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 32.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = VesselI18n.tr("details.match_no_hits"),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.textMuted,
                                )
                            }
                        }
                    } else {
                        itemsIndexed(
                            items = hits,
                            key = { idx, hit -> "${hit.canonicalId}:$idx" },
                        ) { idx, hit ->
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = palette.bgSurface,
                                border = BorderStroke(1.dp, palette.border.copy(alpha = 0.7f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .then(if (idx == 0) Modifier.safeFocusRequester(firstHitFocus) else Modifier)
                                    .vesselFocusBorder(RoundedCornerShape(14.dp))
                                    .onFocusChanged { if (it.isFocused) userInteracted = true }
                                    .focusProperties {
                                        left = FocusRequester.Cancel
                                        right = FocusRequester.Cancel
                                        if (idx == 0) {
                                            up = firstFilterFocus.orDefault()
                                        }
                                    }
                                    .clickable(enabled = !savingMatch) {
                                        savingMatch = true
                                        scope.launch {
                                            runCatching {
                                                repo.setMetadataOverride(pluginId, nativeId, hit.canonicalId, false)
                                                onMatchUpdated()
                                            }.onSuccess {
                                                repo.notify("${VesselI18n.tr("details.match_updated")}: ${hit.title}")
                                                closeOverlay()
                                            }.onFailure {
                                                savingMatch = false
                                                repo.notifyError(it, "Failed to update match")
                                            }
                                        }
                                    },
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(10.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    if (!hit.poster.isNullOrBlank()) {
                                        AsyncImage(
                                            model = hit.poster,
                                            contentDescription = hit.title,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .width(54.dp)
                                                .height(80.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(palette.bgElevated),
                                        )
                                    } else {
                                        Box(
                                            modifier = Modifier
                                                .width(54.dp)
                                                .height(80.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(palette.bgElevated),
                                        )
                                    }
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            Text(
                                                text = hit.title,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f),
                                            )
                                            Surface(
                                                shape = RoundedCornerShape(999.dp),
                                                color = palette.accent.copy(alpha = 0.18f),
                                            ) {
                                                Text(
                                                    text = hit.provider.uppercase(Locale.US),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = palette.accent,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                                )
                                            }
                                        }
                                        Text(
                                            text = listOfNotNull(
                                                hit.year?.toString(),
                                                hit.mediaType,
                                                hit.canonicalId,
                                            ).joinToString(" · "),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = palette.textMuted,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        hit.synopsis?.takeIf { it.isNotBlank() }?.let { syn ->
                                            Text(
                                                text = syn,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = palette.textMuted,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Manual ID Entry & Disable Enrichment Controls
                    item(key = "fix-manual-section") {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = palette.bgSurface,
                            border = BorderStroke(1.dp, palette.border.copy(alpha = 0.6f)),
                            modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                VesselTextButton(onClick = { showManual = !showManual }) {
                                    Text(VesselI18n.tr("details.match_manual_toggle"))
                                }

                                if (showManual) {
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        listOf(
                                            "tmdb_tv" to "TMDB TV",
                                            "tmdb_movie" to "TMDB Movie",
                                            "imdb" to "IMDb",
                                            "simkl" to "Simkl",
                                            "anilist" to "AniList",
                                            "mal" to "MyAnimeList",
                                            "kitsu" to "Kitsu",
                                        ).forEach { (key, label) ->
                                            VesselFilterChip(
                                                selected = fixProvider == key,
                                                onClick = { fixProvider = key },
                                                label = label,
                                            )
                                        }
                                    }
                                    VesselOutlinedTextField(
                                        value = fixIdInput,
                                        onValueChange = { fixIdInput = it },
                                        placeholder = { Text(VesselI18n.tr("details.match_id_placeholder")) },
                                        enabled = !disableMeta,
                                        singleLine = true,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .vesselDpadInputEscape(isTextEmpty = fixIdInput.isEmpty()),
                                    )
                                }

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .vesselFocusBorder(RoundedCornerShape(8.dp))
                                        .clickable { disableMeta = !disableMeta }
                                        .padding(vertical = 2.dp),
                                ) {
                                    Checkbox(checked = disableMeta, onCheckedChange = { disableMeta = it })
                                    Text(
                                        text = VesselI18n.tr("details.fix_match_disable"),
                                        style = MaterialTheme.typography.bodySmall,
                                    )
                                }

                                if (showManual || disableMeta) {
                                    VesselButton(
                                        enabled = !savingMatch,
                                        onClick = {
                                            savingMatch = true
                                            val canonical = if (disableMeta) null else buildCanonicalId()
                                            scope.launch {
                                                runCatching {
                                                    repo.setMetadataOverride(pluginId, nativeId, canonical, disableMeta)
                                                    onMatchUpdated()
                                                }.onSuccess {
                                                    repo.notify(
                                                        if (disableMeta) VesselI18n.tr("details.match_disabled")
                                                        else VesselI18n.tr("details.match_updated"),
                                                    )
                                                    closeOverlay()
                                                }.onFailure {
                                                    savingMatch = false
                                                    repo.notifyError(it, "Failed to update match")
                                                }
                                            }
                                        },
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Text(
                                            if (savingMatch) VesselI18n.tr("common.loading")
                                            else VesselI18n.tr("details.fix_match_apply"),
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
}
