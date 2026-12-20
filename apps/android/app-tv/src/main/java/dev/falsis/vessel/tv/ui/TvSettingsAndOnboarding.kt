package dev.falsis.vessel.tv.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.compose.material3.Icon
import dev.falsis.vessel.data.CloudSyncStatus
import dev.falsis.vessel.data.DebridOverview
import dev.falsis.vessel.data.RealDebridDeviceAuthStart
import dev.falsis.vessel.data.TrackerAccountStatus
import dev.falsis.vessel.data.VesselCloudPairingPrompt
import dev.falsis.vessel.data.VesselRepository
import dev.falsis.vessel.tv.lan.TvLanSetupServer
import dev.falsis.vessel.ui.i18n.VesselI18n
import dev.falsis.vessel.ui.theme.LocalVesselPalette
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
    val scope = rememberCoroutineScope()
    val palette = LocalVesselPalette.current
    var mode by remember { mutableStateOf(TvOnboardingMode.CHOICE) }
    var pairingPrompt by remember { mutableStateOf<VesselCloudPairingPrompt?>(null) }
    var pairingStatus by remember { mutableStateOf<String?>(null) }
    var lanUrl by remember { mutableStateOf<String?>(null) }
    var lanLogs by remember { mutableStateOf<List<String>>(emptyList()) }
    val firstChoiceFocus = remember { FocusRequester() }

    val lanServer = remember { TvLanSetupServer(repo = repo) }
    DisposableEffect(Unit) { onDispose { lanServer.stop() } }

    LaunchedEffect(mode) {
        if (mode == TvOnboardingMode.CHOICE) {
            delay(80)
            runCatching { firstChoiceFocus.requestFocus() }
        }
        if (mode == TvOnboardingMode.LAN_SETUP) {
            lanUrl = lanServer.start { msg -> lanLogs = (listOf(msg) + lanLogs).take(6) }
        } else {
            lanServer.stop()
        }
        if (mode == TvOnboardingMode.CLOUD_PAIRING) {
            pairingStatus = VesselI18n.tr("tv.onb_creating_code")
            val prompt = runCatching { repo.vesselCloudStartPairing() }.getOrElse { err ->
                pairingStatus = err.message ?: VesselI18n.tr("tv.onb_pairing_failed")
                null
            }
            pairingPrompt = prompt
            if (prompt != null) {
                pairingStatus = VesselI18n.tr("tv.onb_waiting_approval")
                while (mode == TvOnboardingMode.CLOUD_PAIRING) {
                    delay(3000L)
                    val res = runCatching { repo.vesselCloudPollPairing(prompt.pin) }.getOrNull()
                    if (res != null) {
                        pairingStatus = VesselI18n.tr("tv.onb_paired_synced")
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
            .padding(horizontal = 44.dp, vertical = 32.dp),
    ) {
        when (mode) {
            TvOnboardingMode.CHOICE -> {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.Start,
                ) {
                    Text(VesselI18n.tr("tv.onb_title"), fontSize = 28.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = VesselI18n.tr("tv.onb_subtitle"),
                        fontSize = 14.sp,
                        color = Color.White.copy(alpha = 0.72f),
                    )
                    Spacer(modifier = Modifier.height(24.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        TvOnboardingOptionCard(
                            title = VesselI18n.tr("tv.onb_cloud_title"),
                            description = VesselI18n.tr("tv.onb_cloud_desc"),
                            icon = Icons.Rounded.CloudSync,
                            modifier = Modifier.weight(1f).focusRequester(firstChoiceFocus),
                            onClick = { mode = TvOnboardingMode.CLOUD_PAIRING },
                        )
                        TvOnboardingOptionCard(
                            title = VesselI18n.tr("tv.onb_lan_title"),
                            description = VesselI18n.tr("tv.onb_lan_desc"),
                            icon = Icons.Rounded.Wifi,
                            modifier = Modifier.weight(1f),
                            onClick = { mode = TvOnboardingMode.LAN_SETUP },
                        )
                        TvOnboardingOptionCard(
                            title = VesselI18n.tr("tv.onb_skip_title"),
                            description = VesselI18n.tr("tv.onb_skip_desc"),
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
                    horizontalArrangement = Arrangement.spacedBy(40.dp),
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Text(VesselI18n.tr("tv.onb_cloud_screen_title"), fontSize = 24.sp, fontWeight = FontWeight.Bold, color = Color.White)
                        Text(
                            text = VesselI18n.tr("tv.onb_cloud_instructions"),
                            fontSize = 14.sp,
                            color = Color.White.copy(alpha = 0.78f),
                        )
                        if (pairingPrompt != null) {
                            Surface(
                                color = palette.accent.copy(alpha = 0.18f),
                                shape = RoundedCornerShape(14.dp),
                            ) {
                                Text(
                                    text = pairingPrompt!!.pin.chunked(3).joinToString(" "),
                                    fontSize = 36.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = 6.sp,
                                    color = palette.accent,
                                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 14.dp),
                                )
                            }
                        } else {
                            CircularProgressIndicator(color = palette.accent, modifier = Modifier.size(28.dp))
                        }
                        pairingStatus?.let { Text(it, fontSize = 13.sp, color = Color.White.copy(alpha = 0.72f)) }
                        TvSecondaryButton(label = VesselI18n.tr("common.back"), onClick = { mode = TvOnboardingMode.CHOICE })
                    }
                    pairingPrompt?.let { prompt ->
                        TvQrCodeImage(content = "vessel://pair?pin=${prompt.pin}", size = 210.dp)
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

@Composable
private fun TvOnboardingOptionCard(
    title: String,
    description: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val palette = LocalVesselPalette.current
    TvFocusableSurface(
        onClick = onClick,
        modifier = modifier.height(186.dp),
        shape = RoundedCornerShape(16.dp),
        containerColor = Color(0xFF141824),
        focusedContainerColor = Color(0xFF1E2538),
        contentColor = Color.White,
        focusedContentColor = Color.White,
        borderColor = Color.White.copy(alpha = 0.12f),
        focusedBorderColor = Color.White,
        focusedBorderWidth = 2.5.dp,
        focusedScale = 1.03f,
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(18.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = palette.accent, modifier = Modifier.size(30.dp))
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(text = title, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                Text(text = description, fontSize = 12.sp, color = Color.White.copy(alpha = 0.70f), maxLines = 3, overflow = TextOverflow.Ellipsis)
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
    val palette = LocalVesselPalette.current
    Row(
        modifier = Modifier.fillMaxSize(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(36.dp),
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(VesselI18n.tr("tv.onb_lan_screen_title"), fontSize = 24.sp, fontWeight = FontWeight.Bold, color = Color.White)
            Text(
                text = VesselI18n.tr("tv.onb_lan_instructions"),
                fontSize = 13.sp,
                color = Color.White.copy(alpha = 0.78f),
            )
            Surface(
                color = Color(0xFF141824),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
            ) {
                Text(
                    text = lanUrl ?: VesselI18n.tr("tv.onb_lan_starting"),
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = palette.accent,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                )
            }
            if (logs.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    logs.forEach { entry ->
                        Text("• $entry", fontSize = 12.sp, color = Color(0xFF4ADE80))
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                TvPrimaryButton(label = VesselI18n.tr("common.ok"), icon = Icons.Rounded.Check, onClick = onDone)
                TvSecondaryButton(label = VesselI18n.tr("common.back"), onClick = onBack)
            }
        }
        if (lanUrl != null) {
            TvQrCodeImage(content = lanUrl, size = 210.dp)
        }
    }
}

private enum class TvSettingsSection(val labelKey: String, val icon: ImageVector) {
    APPEARANCE("tv.set_tab_appearance", Icons.Rounded.Palette),
    NAVIGATION("tv.set_tab_nav", Icons.Rounded.Tv),
    PLAYBACK("settings.playback_downloads", Icons.Rounded.PlayCircle),
    SUBTITLES("settings.sub_subtitles", Icons.Rounded.Subtitles),
    SYNC_DEBRID("settings.group_accounts", Icons.Rounded.CloudSync),
    NETWORK_META("tv.set_tab_network", Icons.Rounded.Dns),
    UPDATES("settings.backups_updates_tab", Icons.Rounded.SystemUpdate),
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TvSettingsScreen(
    repo: VesselRepository,
    firstFocusRequester: FocusRequester = remember { FocusRequester() },
    onOpenOnboarding: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val palette = LocalVesselPalette.current
    val prefs by repo.uiPreferences.collectAsState()
    val themes by repo.themes.collectAsState()
    val activeTheme by repo.activeTheme.collectAsState()
    val locale by repo.locale.collectAsState()
    val engineInfo by repo.engineInfo.collectAsState()
    val autoCheckUpdates by repo.autoCheckUpdates.collectAsState()
    val updateInfo by repo.updateInfo.collectAsState()
    val checkingUpdate by repo.checkingUpdate.collectAsState()
    val downloadingUpdate by repo.downloadingUpdate.collectAsState()
    val updatePercent by repo.updateDownloadPercent.collectAsState()

    var activeSection by remember { mutableStateOf(TvSettingsSection.APPEARANCE) }
    var cloudStatus by remember { mutableStateOf<CloudSyncStatus?>(null) }
    var debridOverview by remember { mutableStateOf<DebridOverview?>(null) }
    var trackers by remember { mutableStateOf<List<TrackerAccountStatus>>(emptyList()) }
    var rdAuth by remember { mutableStateOf<RealDebridDeviceAuthStart?>(null) }
    var webviewEnabled by remember { mutableStateOf(repo.isWebviewEnabled()) }

    LaunchedEffect(activeSection) {
        if (activeSection == TvSettingsSection.SYNC_DEBRID) {
            cloudStatus = runCatching { repo.getCloudSyncStatus() }.getOrNull()
            debridOverview = runCatching { repo.getDebridOverview() }.getOrNull()
            trackers = runCatching { repo.listTrackerAccounts() }.getOrElse { emptyList() }
        }
    }

    // Real-Debrid Device Auth Polling on TV
    LaunchedEffect(rdAuth?.deviceCode) {
        val active = rdAuth ?: return@LaunchedEffect
        val intervalMs = (active.intervalSeconds.coerceAtLeast(5L)) * 1000L
        repeat(40) {
            delay(intervalMs)
            val poll = runCatching { repo.pollRealDebridDeviceAuth(active.deviceCode) }.getOrNull() ?: return@repeat
            if (poll.authorized) {
                rdAuth = null
                repo.notify("${VesselI18n.tr("tv.set_rd_connected")}${poll.username?.let { " ($it)" }.orEmpty()}")
                debridOverview = runCatching { repo.getDebridOverview() }.getOrNull()
                return@LaunchedEffect
            }
            if (!poll.pending && !poll.error.isNullOrBlank()) {
                rdAuth = null
                repo.notify(poll.error!!)
                return@LaunchedEffect
            }
        }
    }

    Row(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0A0C12))
            .padding(horizontal = 24.dp, vertical = 18.dp),
        horizontalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        // Left compact category rail
        Column(
            modifier = Modifier
                .width(214.dp)
                .fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = VesselI18n.tr("nav.settings"),
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                modifier = Modifier.padding(bottom = 6.dp, start = 6.dp),
            )
            TvSettingsSection.entries.forEach { section ->
                val selected = section == activeSection
                TvFocusableSurface(
                    onClick = { activeSection = section },
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(if (section == activeSection) Modifier.focusRequester(firstFocusRequester) else Modifier),
                    shape = RoundedCornerShape(10.dp),
                    containerColor = if (selected) palette.accent.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.04f),
                    focusedContainerColor = Color.White,
                    contentColor = if (selected) Color.White else Color.White.copy(alpha = 0.74f),
                    focusedContentColor = Color(0xFF0A0C12),
                    borderColor = Color.Transparent,
                    focusedBorderColor = Color.White,
                    focusedScale = 1.02f,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(imageVector = section.icon, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text(
                            text = VesselI18n.tr(section.labelKey),
                            fontSize = 12.sp,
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
                .fillMaxHeight()
                .tvLazyFocusPassThrough(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(bottom = 28.dp),
        ) {
            when (activeSection) {
                TvSettingsSection.APPEARANCE -> {
                    item {
                        TvSettingsCard(title = VesselI18n.tr("settings.theme")) {
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                themes.forEach { theme ->
                                    TvFilterChip(
                                        label = theme.name,
                                        selected = theme.id == activeTheme.id,
                                        onClick = { repo.selectTheme(theme.id) },
                                    )
                                }
                            }
                        }
                    }
                    item {
                        TvSettingsCard(title = VesselI18n.tr("settings.language")) {
                            val langs = listOf(
                                "tr" to "Türkçe",
                                "en" to "English",
                                "de" to "Deutsch",
                                "es" to "Español",
                                "fr" to "Français",
                                "it" to "Italiano",
                                "ru" to "Русский",
                                "pt" to "Português",
                                "ja" to "日本語",
                                "zh" to "中文",
                                "ar" to "العربية",
                                "fa" to "فارسی",
                            )
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                langs.forEach { (code, name) ->
                                    TvFilterChip(
                                        label = name,
                                        selected = locale.equals(code, ignoreCase = true),
                                        onClick = { repo.setLocale(code) },
                                    )
                                }
                            }
                        }
                    }
                    item {
                        TvSettingsCard(title = VesselI18n.tr("settings.sub_cards_ui")) {
                            Text(VesselI18n.tr("tv.set_card_size"), fontSize = 11.sp, color = Color.White.copy(alpha = 0.65f))
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(85 to VesselI18n.tr("tv.set_size_small"), 100 to VesselI18n.tr("tv.set_size_medium"), 115 to VesselI18n.tr("tv.set_size_large")).forEach { (pct, lbl) ->
                                    TvFilterChip(
                                        label = lbl,
                                        selected = prefs.cards.scalePercent == pct,
                                        onClick = {
                                            scope.launch { repo.updateUiPreferences { it.copy(cards = it.cards.copy(scalePercent = pct)) } }
                                        },
                                    )
                                }
                            }
                            Text(VesselI18n.tr("tv.set_card_aspect"), fontSize = 11.sp, color = Color.White.copy(alpha = 0.65f))
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(
                                    "poster_2x3" to VesselI18n.tr("tv.set_aspect_2x3"),
                                    "poster_3x4" to VesselI18n.tr("tv.set_aspect_3x4"),
                                    "landscape_16x9" to VesselI18n.tr("tv.set_aspect_16x9"),
                                    "square_1x1" to VesselI18n.tr("tv.set_aspect_1x1"),
                                ).forEach { (key, lbl) ->
                                    TvFilterChip(
                                        label = lbl,
                                        selected = prefs.cards.aspectRatio == key,
                                        onClick = {
                                            scope.launch { repo.updateUiPreferences { it.copy(cards = it.cards.copy(aspectRatio = key)) } }
                                        },
                                    )
                                }
                            }
                            TvSettingsToggleRow(VesselI18n.tr("tv.set_show_rating"), prefs.cards.showRating) { v ->
                                scope.launch { repo.updateUiPreferences { it.copy(cards = it.cards.copy(showRating = v)) } }
                            }
                            TvSettingsToggleRow(VesselI18n.tr("tv.set_show_year"), prefs.cards.showYear) { v ->
                                scope.launch { repo.updateUiPreferences { it.copy(cards = it.cards.copy(showYear = v)) } }
                            }
                            TvSettingsToggleRow(VesselI18n.tr("tv.set_show_plugin_badge"), prefs.cards.showPluginBadge) { v ->
                                scope.launch { repo.updateUiPreferences { it.copy(cards = it.cards.copy(showPluginBadge = v)) } }
                            }
                            TvSettingsToggleRow(VesselI18n.tr("tv.set_show_content_type"), prefs.cards.showContentType) { v ->
                                scope.launch { repo.updateUiPreferences { it.copy(cards = it.cards.copy(showContentType = v)) } }
                            }
                        }
                    }
                    item {
                        TvSettingsCard(title = VesselI18n.tr("tv.set_home_discover_details")) {
                            Text(VesselI18n.tr("settings.hero_banner"), fontSize = 11.sp, color = Color.White.copy(alpha = 0.65f))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf("full" to VesselI18n.tr("tv.banner_full"), "compact" to VesselI18n.tr("tv.banner_compact"), "off" to VesselI18n.tr("tv.banner_off")).forEach { (k, lbl) ->
                                    TvFilterChip(
                                        label = lbl,
                                        selected = prefs.home.heroBanner == k,
                                        onClick = {
                                            scope.launch { repo.updateUiPreferences { it.copy(home = it.home.copy(heroBanner = k)) } }
                                        },
                                    )
                                }
                            }
                            TvSettingsToggleRow(VesselI18n.tr("tv.set_show_cw_shelf"), prefs.home.showContinueWatching) { v ->
                                scope.launch { repo.updateUiPreferences { it.copy(home = it.home.copy(showContinueWatching = v)) } }
                            }
                            TvSettingsToggleRow(VesselI18n.tr("settings.discover_show_search_bar"), prefs.discover.showSearchBar) { v ->
                                scope.launch { repo.updateUiPreferences { it.copy(discover = it.discover.copy(showSearchBar = v)) } }
                            }
                            TvSettingsToggleRow(VesselI18n.tr("tv.set_show_trending"), prefs.showSearchTrends) { v ->
                                scope.launch { repo.updateUiPreferences { it.copy(showSearchTrends = v) } }
                            }
                            TvSettingsToggleRow(VesselI18n.tr("tv.set_show_details_backdrop"), prefs.details.showBackdrop) { v ->
                                scope.launch { repo.updateUiPreferences { it.copy(details = it.details.copy(showBackdrop = v)) } }
                            }
                            TvSettingsToggleRow(VesselI18n.tr("tv.set_spoiler_overviews"), prefs.details.hideEpisodeOverviews) { v ->
                                scope.launch {
                                    repo.updateUiPreferences {
                                        it.copy(details = it.details.copy(hideEpisodeOverviews = v, hideEpisodeThumbnails = v))
                                    }
                                }
                            }
                        }
                    }
                }

                TvSettingsSection.NAVIGATION -> {
                    item {
                        TvSettingsCard(title = VesselI18n.tr("tv.set_nav_layout_title")) {
                            val layouts = listOf(
                                Triple("pinned_rail", VesselI18n.tr("tv.set_nav_pinned_rail"), VesselI18n.tr("tv.set_nav_pinned_rail_desc")),
                                Triple("collapsed_rail", VesselI18n.tr("tv.set_nav_collapsed_rail"), VesselI18n.tr("tv.set_nav_collapsed_rail_desc")),
                                Triple("expanded_sidebar", VesselI18n.tr("tv.set_nav_expanded_sidebar"), VesselI18n.tr("tv.set_nav_expanded_sidebar_desc")),
                                Triple("top_navbar", VesselI18n.tr("tv.set_nav_top_navbar"), VesselI18n.tr("tv.set_nav_top_navbar_desc")),
                            )
                            layouts.forEach { (id, title, desc) ->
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
                    }
                    item {
                        TvSettingsCard(title = VesselI18n.tr("tv.set_startup_page")) {
                            val tabs = listOf(
                                "home" to VesselI18n.tr("nav.home"),
                                "discover" to VesselI18n.tr("nav.discover"),
                                "library" to VesselI18n.tr("nav.library"),
                                "live_tv" to VesselI18n.tr("nav.live_tv"),
                                "last_visited" to VesselI18n.tr("tv.set_last_visited"),
                            )
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                tabs.forEach { (key, lbl) ->
                                    TvFilterChip(
                                        label = lbl,
                                        selected = prefs.shell.startTab == key,
                                        onClick = {
                                            scope.launch {
                                                repo.updateUiPreferences { it.copy(shell = it.shell.copy(startTab = key)) }
                                            }
                                        },
                                    )
                                }
                            }
                        }
                    }
                }

                TvSettingsSection.PLAYBACK -> {
                    item {
                        TvSettingsCard(title = VesselI18n.tr("tv.set_ep_click_title")) {
                            val behaviors = listOf(
                                Triple("ask_first_then_remember", VesselI18n.tr("tv.set_ep_ask_remember"), VesselI18n.tr("tv.set_ep_ask_remember_desc")),
                                Triple("always_ask_source", VesselI18n.tr("tv.set_ep_always_ask"), VesselI18n.tr("tv.set_ep_always_ask_desc")),
                                Triple("quick_start_best", VesselI18n.tr("tv.set_ep_quick_best"), VesselI18n.tr("tv.set_ep_quick_best_desc")),
                            )
                            behaviors.forEach { (key, title, desc) ->
                                TvSettingsChoiceRow(
                                    title = title,
                                    subtitle = desc,
                                    selected = prefs.playback.tvClickBehavior == key,
                                    onClick = {
                                        scope.launch {
                                            repo.updateUiPreferences { it.copy(playback = it.playback.copy(tvClickBehavior = key)) }
                                        }
                                    },
                                )
                            }
                            TvSettingsToggleRow(VesselI18n.tr("tv.set_remember_ep_source"), prefs.playback.rememberLastEpisodeSource) { v ->
                                scope.launch {
                                    repo.updateUiPreferences { it.copy(playback = it.playback.copy(rememberLastEpisodeSource = v)) }
                                }
                            }
                            TvSecondaryButton(
                                label = VesselI18n.tr("tv.set_clear_ep_cache"),
                                onClick = {
                                    repo.clearLastEpisodeSourceCache()
                                    repo.notify(VesselI18n.tr("tv.set_ep_cache_cleared"))
                                },
                            )
                        }
                    }
                    item {
                        TvSettingsCard(title = VesselI18n.tr("tv.set_details_ep_card")) {
                            Text(VesselI18n.tr("tv.set_ep_list_layout"), fontSize = 11.sp, color = Color.White.copy(alpha = 0.65f))
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf("grid_cards" to VesselI18n.tr("tv.set_ep_grid"), "detailed_list" to VesselI18n.tr("tv.set_ep_detailed"), "compact_rows" to VesselI18n.tr("tv.set_ep_compact")).forEach { (k, lbl) ->
                                    TvFilterChip(
                                        label = lbl,
                                        selected = prefs.details.episodeLayout == k,
                                        onClick = {
                                            scope.launch {
                                                repo.updateUiPreferences { it.copy(details = it.details.copy(episodeLayout = k)) }
                                            }
                                        },
                                    )
                                }
                            }
                            TvSettingsToggleRow(VesselI18n.tr("tv.set_show_details_backdrop"), prefs.details.showBackdrop) { v ->
                                scope.launch { repo.updateUiPreferences { it.copy(details = it.details.copy(showBackdrop = v)) } }
                            }
                            TvSettingsToggleRow(VesselI18n.tr("tv.set_hide_ep_thumbs"), prefs.details.hideEpisodeThumbnails) { v ->
                                scope.launch { repo.updateUiPreferences { it.copy(details = it.details.copy(hideEpisodeThumbnails = v)) } }
                            }
                            TvSettingsToggleRow(VesselI18n.tr("tv.set_hide_ep_overviews"), prefs.details.hideEpisodeOverviews) { v ->
                                scope.launch { repo.updateUiPreferences { it.copy(details = it.details.copy(hideEpisodeOverviews = v)) } }
                            }
                        }
                    }
                    item {
                        TvSettingsCard(title = VesselI18n.tr("tv.set_player_engine_card")) {
                            Text(VesselI18n.tr("tv.set_android_engine"), fontSize = 11.sp, color = Color.White.copy(alpha = 0.65f))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf("auto" to VesselI18n.tr("tv.set_auto_recommended"), "exoplayer" to "ExoPlayer", "mpv" to "MPV").forEach { (k, lbl) ->
                                    TvFilterChip(
                                        label = lbl,
                                        selected = prefs.playback.androidPlayerEngine == k,
                                        onClick = {
                                            scope.launch {
                                                repo.updateUiPreferences { it.copy(playback = it.playback.copy(androidPlayerEngine = k)) }
                                            }
                                        },
                                    )
                                }
                            }
                            Text(VesselI18n.tr("tv.set_auto_next_sec"), fontSize = 11.sp, color = Color.White.copy(alpha = 0.65f))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(0 to VesselI18n.tr("tv.banner_off"), 5 to VesselI18n.trf("tv.set_sec_n", "n" to 5), 10 to VesselI18n.trf("tv.set_sec_n", "n" to 10), 15 to VesselI18n.trf("tv.set_sec_n", "n" to 15)).forEach { (sec, lbl) ->
                                    TvFilterChip(
                                        label = lbl,
                                        selected = prefs.playback.autoNextDelaySecs == sec,
                                        onClick = {
                                            scope.launch {
                                                repo.updateUiPreferences { it.copy(playback = it.playback.copy(autoNextDelaySecs = sec)) }
                                            }
                                        },
                                    )
                                }
                            }
                            Text(VesselI18n.tr("tv.set_watched_threshold"), fontSize = 11.sp, color = Color.White.copy(alpha = 0.65f))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(80 to "%80", 90 to "%90", 95 to "%95").forEach { (pct, lbl) ->
                                    TvFilterChip(
                                        label = lbl,
                                        selected = prefs.playback.watchedThresholdPercent == pct,
                                        onClick = {
                                            scope.launch {
                                                repo.updateUiPreferences { it.copy(playback = it.playback.copy(watchedThresholdPercent = pct)) }
                                            }
                                        },
                                    )
                                }
                            }
                            TvSettingsToggleRow(VesselI18n.tr("notifications.new_episode_pref"), prefs.playback.newEpisodeNotificationsEnabled) { v ->
                                scope.launch {
                                    repo.updateUiPreferences { it.copy(playback = it.playback.copy(newEpisodeNotificationsEnabled = v)) }
                                }
                            }
                            TvSettingsToggleRow(VesselI18n.tr("notifications.update_pref"), prefs.playback.updateNotificationsEnabled) { v ->
                                scope.launch {
                                    repo.updateUiPreferences { it.copy(playback = it.playback.copy(updateNotificationsEnabled = v)) }
                                }
                            }
                        }
                    }
                }

                TvSettingsSection.SUBTITLES -> {
                    item {
                        TvSettingsCard(title = VesselI18n.tr("tv.set_sub_preview_title")) {
                            Surface(
                                color = Color(0xFF0E121B),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth().height(88.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    val bgAlpha = (prefs.subtitles.backgroundOpacity.coerceIn(0, 100) / 100f)
                                    val txtColor = when (prefs.subtitles.textColor.lowercase()) {
                                        "#facc15" -> Color(0xFFFACC15)
                                        "#38bdf8" -> Color(0xFF38BDF8)
                                        else -> Color.White
                                    }
                                    Surface(
                                        color = Color.Black.copy(alpha = bgAlpha),
                                        shape = RoundedCornerShape(6.dp),
                                    ) {
                                        Text(
                                            text = VesselI18n.tr("tv.set_sub_preview_sample"),
                                            fontSize = (prefs.subtitles.fontSizePx * 0.65f).coerceIn(13f, 28f).sp,
                                            fontWeight = if (prefs.subtitles.bold) FontWeight.Bold else FontWeight.Medium,
                                            color = txtColor,
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp),
                                        )
                                    }
                                }
                            }
                            Text(VesselI18n.tr("tv.set_font_size"), fontSize = 11.sp, color = Color.White.copy(alpha = 0.65f))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(20 to VesselI18n.tr("tv.set_sz_sm"), 28 to VesselI18n.tr("tv.set_sz_md"), 34 to VesselI18n.tr("tv.set_sz_lg"), 42 to VesselI18n.tr("tv.set_sz_xl")).forEach { (px, lbl) ->
                                    TvFilterChip(
                                        label = lbl,
                                        selected = prefs.subtitles.fontSizePx == px,
                                        onClick = {
                                            scope.launch {
                                                repo.updateUiPreferences { it.copy(subtitles = it.subtitles.copy(fontSizePx = px)) }
                                            }
                                        },
                                    )
                                }
                            }
                            Text(VesselI18n.tr("tv.set_font_color"), fontSize = 11.sp, color = Color.White.copy(alpha = 0.65f))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf("#ffffff" to VesselI18n.tr("tv.set_color_white"), "#facc15" to VesselI18n.tr("tv.set_color_yellow"), "#38bdf8" to VesselI18n.tr("tv.set_color_blue")).forEach { (hex, lbl) ->
                                    TvFilterChip(
                                        label = lbl,
                                        selected = prefs.subtitles.textColor.equals(hex, ignoreCase = true),
                                        onClick = {
                                            scope.launch {
                                                repo.updateUiPreferences { it.copy(subtitles = it.subtitles.copy(textColor = hex)) }
                                            }
                                        },
                                    )
                                }
                            }
                            Text(VesselI18n.tr("tv.set_bg_opacity"), fontSize = 11.sp, color = Color.White.copy(alpha = 0.65f))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(0 to "%0", 50 to "%50", 72 to "%72", 100 to "%100").forEach { (op, lbl) ->
                                    TvFilterChip(
                                        label = lbl,
                                        selected = prefs.subtitles.backgroundOpacity == op,
                                        onClick = {
                                            scope.launch {
                                                repo.updateUiPreferences { it.copy(subtitles = it.subtitles.copy(backgroundOpacity = op)) }
                                            }
                                        },
                                    )
                                }
                            }
                            TvSettingsToggleRow(VesselI18n.tr("tv.set_bold_font"), prefs.subtitles.bold) { v ->
                                scope.launch {
                                    repo.updateUiPreferences { it.copy(subtitles = it.subtitles.copy(bold = v)) }
                                }
                            }
                        }
                    }
                }

                TvSettingsSection.SYNC_DEBRID -> {
                    item {
                        TvSettingsCard(title = VesselI18n.tr("tv.set_cloud_sync_card")) {
                            val connected = cloudStatus?.vesselCloudConnected == true
                            Text(
                                text = if (connected) {
                                    VesselI18n.trf("tv.set_cloud_connected", "time" to (cloudStatus?.vesselCloudLastSyncedAt?.take(19) ?: VesselI18n.tr("tv.set_cloud_new")))
                                } else {
                                    VesselI18n.tr("tv.set_cloud_disconnected")
                                },
                                fontSize = 12.sp,
                                color = if (connected) Color(0xFF4ADE80) else Color.White.copy(alpha = 0.7f),
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (connected) {
                                    TvPrimaryButton(
                                        label = VesselI18n.tr("tv.set_sync_now"),
                                        icon = Icons.Rounded.CloudSync,
                                        onClick = {
                                            scope.launch {
                                                runCatching { repo.vesselCloudSyncNow() }
                                                    .onSuccess {
                                                        cloudStatus = it.status
                                                        repo.notify(VesselI18n.tr("tv.set_cloud_synced"))
                                                    }
                                            }
                                        },
                                    )
                                    TvSecondaryButton(
                                        label = VesselI18n.tr("tv.set_disconnect"),
                                        icon = Icons.Rounded.Delete,
                                        onClick = {
                                            scope.launch {
                                                runCatching { repo.vesselCloudDisconnect() }
                                                cloudStatus = runCatching { repo.getCloudSyncStatus() }.getOrNull()
                                            }
                                        },
                                    )
                                }
                                TvSecondaryButton(
                                    label = VesselI18n.tr("tv.set_qr_pin_setup"),
                                    icon = Icons.Rounded.QrCode2,
                                    onClick = onOpenOnboarding,
                                )
                            }
                        }
                    }
                    item {
                        TvSettingsCard(title = VesselI18n.tr("tv.set_debrid_card")) {
                            val ov = debridOverview
                            if (ov != null) {
                                ov.accounts.forEach { acc ->
                                    Text(
                                        text = "${acc.label}: ${if (acc.authenticated) "${VesselI18n.tr("tv.set_connected")} (${acc.username ?: VesselI18n.tr("tv.set_active")})" else VesselI18n.tr("tv.set_not_connected")}",
                                        fontSize = 12.sp,
                                        color = if (acc.authenticated) Color(0xFF4ADE80) else Color.White.copy(alpha = 0.62f),
                                    )
                                }
                            }
                            if (rdAuth != null) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                                ) {
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text(VesselI18n.trf("tv.set_rd_code", "code" to rdAuth!!.userCode), fontSize = 18.sp, fontWeight = FontWeight.Bold, color = palette.accent)
                                        Text(rdAuth!!.verificationUrl, fontSize = 12.sp, color = Color.White.copy(alpha = 0.72f))
                                    }
                                    TvQrCodeImage(content = rdAuth!!.directVerificationUrl ?: rdAuth!!.verificationUrl, size = 110.dp)
                                }
                            } else {
                                TvPrimaryButton(
                                    label = VesselI18n.tr("tv.set_rd_link_btn"),
                                    icon = Icons.Rounded.QrCode2,
                                    onClick = {
                                        scope.launch {
                                            runCatching { repo.startRealDebridDeviceAuth() }
                                                .onSuccess { rdAuth = it }
                                                .onFailure { repo.notifyError(it, VesselI18n.tr("tv.set_rd_failed")) }
                                        }
                                    },
                                )
                            }
                        }
                    }
                    item {
                        TvSettingsCard(title = VesselI18n.tr("tv.set_trackers_card")) {
                            if (trackers.isEmpty()) {
                                Text(VesselI18n.tr("tv.set_no_trackers"), fontSize = 12.sp, color = Color.White.copy(alpha = 0.65f))
                            } else {
                                trackers.forEach { tr ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = "${tr.provider.uppercase()} · ${if (tr.connected) (tr.username ?: VesselI18n.tr("tv.set_connected")) else VesselI18n.tr("tv.set_not_connected")}",
                                            fontSize = 12.sp,
                                            color = if (tr.connected) Color(0xFF4ADE80) else Color.White.copy(alpha = 0.6f),
                                        )
                                        if (tr.connected) {
                                            TvSecondaryButton(
                                                label = VesselI18n.tr("tv.set_logout"),
                                                onClick = {
                                                    scope.launch {
                                                        runCatching { repo.disconnectTracker(tr.provider) }
                                                        trackers = runCatching { repo.listTrackerAccounts() }.getOrElse { emptyList() }
                                                    }
                                                },
                                            )
                                        }
                                    }
                                }
                                TvSecondaryButton(
                                    label = VesselI18n.tr("tv.set_flush_queue"),
                                    icon = Icons.Rounded.Refresh,
                                    onClick = {
                                        scope.launch {
                                            val n = runCatching { repo.flushTrackerQueue() }.getOrDefault(0)
                                            repo.notify(VesselI18n.trf("tv.set_queue_synced", "count" to n))
                                        }
                                    },
                                )
                            }
                        }
                    }
                }

                TvSettingsSection.NETWORK_META -> {
                    item {
                        TvSettingsCard(title = VesselI18n.tr("tv.set_tab_network")) {
                            TvSettingsToggleRow(VesselI18n.tr("tv.set_always_proxy"), engineInfo?.alwaysProxy == true) { v ->
                                scope.launch { runCatching { repo.setAlwaysProxy(v) } }
                            }
                            TvSettingsToggleRow(VesselI18n.tr("tv.set_webview_solver"), webviewEnabled) { v ->
                                webviewEnabled = v
                                scope.launch { runCatching { repo.setWebviewEnabled(v) } }
                            }
                            TvSettingsToggleRow(VesselI18n.tr("tv.set_metadata_enrich"), engineInfo?.metadataEnabled != false) { v ->
                                scope.launch { runCatching { repo.setMetadataEnabled(v) } }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                TvSecondaryButton(
                                    label = VesselI18n.tr("tv.set_send_tmdb_qr"),
                                    icon = Icons.Rounded.QrCode2,
                                    onClick = onOpenOnboarding,
                                )
                                TvSecondaryButton(
                                    label = VesselI18n.tr("settings.clear_webview_sessions"),
                                    onClick = {
                                        scope.launch {
                                            runCatching { repo.clearWebviewSessions() }
                                            repo.notify(VesselI18n.tr("tv.set_webview_cleared"))
                                        }
                                    },
                                )
                                TvSecondaryButton(
                                    label = VesselI18n.tr("tv.set_clear_cache"),
                                    icon = Icons.Rounded.Delete,
                                    onClick = {
                                        scope.launch {
                                            runCatching { repo.clearRuntimeCaches() }
                                            repo.notify(VesselI18n.tr("tv.set_cache_cleared"))
                                        }
                                    },
                                )
                            }
                        }
                    }
                }

                TvSettingsSection.UPDATES -> {
                    item {
                        TvSettingsCard(title = "Vessel TV v${repo.appVersionName}") {
                            TvSettingsToggleRow(VesselI18n.tr("tv.set_auto_check_updates"), autoCheckUpdates) { v ->
                                repo.setAutoCheckUpdates(v)
                            }
                            if (updateInfo?.updateAvailable == true) {
                                Text(
                                    text = VesselI18n.trf("tv.set_new_version", "ver" to updateInfo!!.latestVersion),
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = palette.accent,
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                TvPrimaryButton(
                                    label = if (checkingUpdate) VesselI18n.tr("tv.set_checking_updates") else VesselI18n.tr("tv.set_check_updates"),
                                    icon = Icons.Rounded.Refresh,
                                    onClick = {
                                        if (!checkingUpdate) {
                                            scope.launch { repo.checkForAppUpdates(silent = false) }
                                        }
                                    },
                                )
                                if (updateInfo?.updateAvailable == true && !downloadingUpdate) {
                                    TvSecondaryButton(
                                        label = VesselI18n.tr("tv.set_download_install"),
                                        icon = Icons.Rounded.SystemUpdate,
                                        onClick = {
                                            updateInfo?.let { info ->
                                                scope.launch { repo.downloadAndInstallUpdate(info) }
                                            }
                                        },
                                    )
                                }
                                if (downloadingUpdate) {
                                    Text("${updatePercent ?: 0}%", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = palette.accent)
                                }
                            }
                            engineInfo?.let { info ->
                                Text(
                                    text = VesselI18n.trf("tv.set_paths_info", "root" to info.rootDir, "proxy" to info.proxyBaseUrl),
                                    fontSize = 11.sp,
                                    color = Color.White.copy(alpha = 0.52f),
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
private fun TvSettingsCard(
    title: String,
    content: @Composable () -> Unit,
) {
    Surface(
        color = Color(0xFF141824),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.09f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(text = title, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Color.White)
            content()
        }
    }
}

@Composable
private fun TvSettingsChoiceRow(
    title: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val palette = LocalVesselPalette.current
    TvFocusableSurface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        containerColor = if (selected) palette.accent.copy(alpha = 0.18f) else Color.White.copy(alpha = 0.05f),
        focusedContainerColor = Color.White.copy(alpha = 0.16f),
        contentColor = Color.White,
        focusedContentColor = Color.White,
        borderColor = if (selected) palette.accent else Color.Transparent,
        focusedBorderColor = Color.White,
        focusedScale = 1.01f,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(text = title, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                if (subtitle.isNotBlank()) {
                    Text(text = subtitle, fontSize = 11.sp, color = Color.White.copy(alpha = 0.64f))
                }
            }
            if (selected) {
                Icon(imageVector = Icons.Rounded.Check, contentDescription = null, tint = palette.accent, modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
private fun TvSettingsToggleRow(
    title: String,
    checked: Boolean,
    onToggle: (Boolean) -> Unit,
) {
    TvFocusableSurface(
        onClick = { onToggle(!checked) },
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        containerColor = Color.White.copy(alpha = 0.05f),
        focusedContainerColor = Color.White.copy(alpha = 0.15f),
        contentColor = Color.White,
        focusedContentColor = Color.White,
        borderColor = Color.Transparent,
        focusedBorderColor = Color.White,
        focusedScale = 1.01f,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(text = title, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            Switch(checked = checked, onCheckedChange = null)
        }
    }
}
