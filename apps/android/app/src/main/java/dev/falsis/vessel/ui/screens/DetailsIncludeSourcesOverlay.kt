package dev.falsis.vessel.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import dev.falsis.vessel.data.CrossSourceMatch
import dev.falsis.vessel.data.LinkedMediaSource
import dev.falsis.vessel.data.MediaDetail
import dev.falsis.vessel.data.VesselRepository
import dev.falsis.vessel.ui.components.VesselCompactIconButton
import dev.falsis.vessel.ui.components.VesselOutlinedTextField
import dev.falsis.vessel.ui.components.rememberSafeCoroutineScope
import dev.falsis.vessel.ui.components.rememberSafeFocusRequester
import dev.falsis.vessel.ui.components.safeFocusRequester
import dev.falsis.vessel.ui.components.vesselDpadInputEscape
import dev.falsis.vessel.ui.components.vesselFocusBorder
import dev.falsis.vessel.ui.i18n.VesselI18n
import dev.falsis.vessel.ui.theme.LocalIsTvDevice
import dev.falsis.vessel.ui.theme.LocalVesselPalette
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Full-screen overlay extracted from [DetailsScreen] to keep its DEX register budget low.
 */
@Composable
internal fun IncludeSourcesOverlay(
    repo: VesselRepository,
    pluginId: String,
    nativeId: String,
    detail: MediaDetail,
    linkedSources: List<LinkedMediaSource>,
    onLinkedSourcesChanged: (List<LinkedMediaSource>) -> Unit,
    onClose: () -> Unit,
) {
    val palette = LocalVesselPalette.current
    val isTvDevice = LocalIsTvDevice.current
    val scope = rememberSafeCoroutineScope(repo)

    var includeDiscoveryJob by remember { mutableStateOf<Job?>(null) }
    var includeDiscoveryGen by remember { mutableIntStateOf(0) }
    var targetQuery by remember(detail.nativeId) { mutableStateOf(detail.title) }
    var discovering by remember(detail.nativeId) { mutableStateOf(true) }
    var discoveredMatches by remember(detail.nativeId) { mutableStateOf<List<CrossSourceMatch>>(emptyList()) }
    var discoveryProgress by remember(detail.nativeId) { mutableStateOf(0 to 0) }
    var active by remember { mutableStateOf(true) }

    fun closeOverlay() {
        active = false
        includeDiscoveryGen += 1
        includeDiscoveryJob?.cancel()
        includeDiscoveryJob = null
        onClose()
    }

    fun runAutoDiscovery() {
        val q = targetQuery.trim()
        if (q.isEmpty()) return
        includeDiscoveryJob?.cancel()
        val gen = ++includeDiscoveryGen
        discovering = true
        discoveredMatches = emptyList()
        discoveryProgress = 0 to 0
        includeDiscoveryJob = scope.launch {
            try {
                val result = repo.discoverCrossSourceMatches(
                    excludePluginId = pluginId,
                    title = q,
                    originalTitle = detail.originalTitle,
                    year = detail.year,
                    mediaType = detail.type,
                    isTvOrLowRam = isTvDevice,
                    onPartialMatch = { match, done, total ->
                        scope.launch(Dispatchers.Main.immediate) {
                            if (!active || gen != includeDiscoveryGen) return@launch
                            discoveryProgress = done to total
                            if (match != null) {
                                val updated = (discoveredMatches.filterNot { it.pluginId == match.pluginId && it.nativeId == match.nativeId } + match)
                                    .sortedWith(compareByDescending<CrossSourceMatch> { it.score }.thenBy { it.pluginName })
                                discoveredMatches = updated
                            }
                        }
                    },
                )
                if (isActive && active && gen == includeDiscoveryGen) {
                    discoveredMatches = result.distinctBy { "${it.pluginId}:${it.nativeId}" }
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (err: Throwable) {
                if (active && gen == includeDiscoveryGen) {
                    repo.notifyError(err, "Discovery failed")
                }
            } finally {
                if (active && gen == includeDiscoveryGen) {
                    discovering = false
                }
            }
        }
    }

    DisposableEffect(Unit) {
        runAutoDiscovery()
        onDispose {
            active = false
            includeDiscoveryGen += 1
            includeDiscoveryJob?.cancel()
            includeDiscoveryJob = null
        }
    }

    val incBackFocus = rememberSafeFocusRequester()
    val incRefreshFocus = rememberSafeFocusRequester()
    val incSearchFieldFocus = rememberSafeFocusRequester()
    val incScanBtnFocus = rememberSafeFocusRequester()
    val incFirstMatchFocus = rememberSafeFocusRequester()
    var autoFocusedFirstMatch by remember { mutableStateOf(false) }
    var userInteractedWithInclude by remember { mutableStateOf(false) }
    val uniqueDiscoveredMatches = remember(discoveredMatches) {
        discoveredMatches.distinctBy { "${it.pluginId}:${it.nativeId}" }
    }
    val includeHorizontalPad = if (isTvDevice) 28.dp else 16.dp

    LaunchedEffect(Unit) {
        if (isTvDevice) {
            delay(60)
            incBackFocus.requestFocusSafely()
        }
    }
    LaunchedEffect(uniqueDiscoveredMatches.isNotEmpty()) {
        if (isTvDevice && uniqueDiscoveredMatches.isNotEmpty() && !autoFocusedFirstMatch && !userInteractedWithInclude) {
            delay(60)
            if (incFirstMatchFocus.requestFocusSafely()) {
                autoFocusedFirstMatch = true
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
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusGroup()
                        .padding(horizontal = if (isTvDevice) 24.dp else 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    VesselCompactIconButton(
                        size = 40.dp,
                        onClick = { closeOverlay() },
                        modifier = Modifier
                            .safeFocusRequester(incBackFocus)
                            .focusProperties {
                                up = FocusRequester.Cancel
                                left = FocusRequester.Cancel
                                right = incRefreshFocus.orDefault()
                                down = incSearchFieldFocus.orDefault()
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
                            text = VesselI18n.tr("details.include_sources"),
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    VesselCompactIconButton(
                        size = 40.dp,
                        onClick = { runAutoDiscovery() },
                        modifier = Modifier
                            .safeFocusRequester(incRefreshFocus)
                            .onFocusChanged { if (it.isFocused) userInteractedWithInclude = true }
                            .focusProperties {
                                up = FocusRequester.Cancel
                                right = FocusRequester.Cancel
                                left = incBackFocus.orDefault()
                                down = incScanBtnFocus.orDefault()
                            },
                    ) {
                        Icon(
                            Icons.Default.Refresh,
                            contentDescription = VesselI18n.tr("common.retry"),
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = includeHorizontalPad, vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        VesselI18n.tr(
                            "details.include_sources_desc",
                            "Tüm etkin kaynaklarda başlık otomatik aranır; yalnızca eşleşen kaynaklar seçilebilir.",
                        ),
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
                            value = targetQuery,
                            onValueChange = { targetQuery = it },
                            placeholder = { Text(VesselI18n.tr("details.include_search_placeholder")) },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .safeFocusRequester(incSearchFieldFocus)
                                .onFocusChanged { if (it.isFocused) userInteractedWithInclude = true }
                                .focusProperties {
                                    up = incBackFocus.orDefault()
                                    left = FocusRequester.Cancel
                                    right = incScanBtnFocus.orDefault()
                                    down = if (uniqueDiscoveredMatches.isNotEmpty()) incFirstMatchFocus.orDefault() else FocusRequester.Cancel
                                }
                                .vesselDpadInputEscape(isTextEmpty = targetQuery.isEmpty()),
                        )
                        VesselCompactIconButton(
                            size = 44.dp,
                            onClick = { runAutoDiscovery() },
                            modifier = Modifier
                                .safeFocusRequester(incScanBtnFocus)
                                .onFocusChanged { if (it.isFocused) userInteractedWithInclude = true }
                                .focusProperties {
                                    up = incRefreshFocus.orDefault()
                                    left = incSearchFieldFocus.orDefault()
                                    right = FocusRequester.Cancel
                                    down = if (uniqueDiscoveredMatches.isNotEmpty()) incFirstMatchFocus.orDefault() else FocusRequester.Cancel
                                },
                        ) {
                            Icon(Icons.Default.Search, contentDescription = "Tara", modifier = Modifier.size(18.dp))
                        }
                    }
                }

                Spacer(Modifier.height(8.dp))

                if (discovering && uniqueDiscoveredMatches.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(28.dp), strokeWidth = 2.5.dp)
                            val (done, total) = discoveryProgress
                            val progressLabel = if (total > 0) {
                                VesselI18n.tr("details.scanning_sources_progress")
                                    .replace("{done}", "$done")
                                    .replace("{total}", "$total")
                            } else {
                                VesselI18n.tr("details.scanning_all_sources")
                            }
                            Text(progressLabel, style = MaterialTheme.typography.bodyMedium, color = palette.textMuted)
                        }
                    }
                } else if (!discovering && uniqueDiscoveredMatches.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .padding(24.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            "Başka hiçbir kaynakta eşleşen başlık bulunamadı.",
                            color = palette.textMuted,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .focusGroup(),
                        contentPadding = PaddingValues(horizontal = includeHorizontalPad, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        if (discovering) {
                            item(key = "discovering-header") {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.padding(bottom = 4.dp),
                                ) {
                                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                    val (done, total) = discoveryProgress
                                    val progressLabel = if (total > 0) {
                                        VesselI18n.tr("details.scanning_sources_progress")
                                            .replace("{done}", "$done")
                                            .replace("{total}", "$total")
                                    } else {
                                        VesselI18n.tr("details.scanning_all_sources")
                                    }
                                    Text(progressLabel, style = MaterialTheme.typography.bodySmall, color = palette.textMuted)
                                }
                            }
                        }
                        itemsIndexed(
                            items = uniqueDiscoveredMatches,
                            key = { _, m -> "${m.pluginId}:${m.nativeId}" },
                        ) { matchIdx, m ->
                            val linked = linkedSources.firstOrNull { it.pluginId == m.pluginId && !it.excluded }
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = palette.bgSurface,
                                border = BorderStroke(
                                    1.dp,
                                    if (linked != null) palette.accent.copy(alpha = 0.55f) else palette.border,
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .then(if (matchIdx == 0) Modifier.safeFocusRequester(incFirstMatchFocus) else Modifier)
                                    .vesselFocusBorder(RoundedCornerShape(12.dp))
                                    .onFocusChanged { if (it.isFocused) userInteractedWithInclude = true }
                                    .focusProperties {
                                        left = FocusRequester.Cancel
                                        right = FocusRequester.Cancel
                                        if (matchIdx == 0) {
                                            up = incSearchFieldFocus.orDefault()
                                        }
                                    }
                                    .clickable {
                                        scope.launch {
                                            val next = if (linked != null) {
                                                linkedSources.filterNot { it.pluginId == m.pluginId }
                                            } else {
                                                linkedSources.filterNot { it.pluginId == m.pluginId } + LinkedMediaSource(
                                                    pluginId = m.pluginId,
                                                    pluginName = m.pluginName,
                                                    nativeId = m.nativeId,
                                                    title = m.matchedTitle,
                                                    poster = m.poster,
                                                )
                                            }
                                            val saved = repo.setLinkedSources(pluginId, nativeId, next)
                                            onLinkedSourcesChanged(saved)
                                        }
                                    },
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(3.dp),
                                    ) {
                                        Text(
                                            m.pluginName,
                                            fontWeight = FontWeight.SemiBold,
                                            style = MaterialTheme.typography.titleSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        val confLabel = when (m.confidence) {
                                            "verified" -> VesselI18n.tr("details.match_verified", "ID Verified")
                                            "high" -> VesselI18n.tr("details.match_high", "Strict Match")
                                            else -> VesselI18n.tr("details.match_needs_review", "Needs Review")
                                        }
                                        Text(
                                            "${m.matchedTitle}${m.year?.let { " ($it)" } ?: ""} · $confLabel (${m.score}%)",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = if (linked != null) palette.accent else palette.textMuted,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    Surface(
                                        shape = CircleShape,
                                        color = if (linked != null) palette.danger.copy(alpha = 0.16f) else palette.accent.copy(alpha = 0.2f),
                                        modifier = Modifier.size(36.dp),
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            if (linked != null) {
                                                Icon(
                                                    Icons.Default.Delete,
                                                    contentDescription = VesselI18n.tr("common.remove"),
                                                    tint = palette.danger,
                                                    modifier = Modifier.size(16.dp),
                                                )
                                            } else {
                                                Icon(
                                                    Icons.Default.Check,
                                                    contentDescription = VesselI18n.tr("details.include_btn"),
                                                    tint = palette.accent,
                                                    modifier = Modifier.size(16.dp),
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
    }
}
