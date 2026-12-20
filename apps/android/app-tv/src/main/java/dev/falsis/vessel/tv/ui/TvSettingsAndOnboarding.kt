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
            pairingStatus = "Eşleştirme kodu oluşturuluyor…"
            val prompt = runCatching { repo.vesselCloudStartPairing() }.getOrElse { err ->
                pairingStatus = err.message ?: "Eşleştirme başlatılamadı"
                null
            }
            pairingPrompt = prompt
            if (prompt != null) {
                pairingStatus = "Telefon veya bilgisayarınızdan onay bekleniyor…"
                while (mode == TvOnboardingMode.CLOUD_PAIRING) {
                    delay(3000L)
                    val res = runCatching { repo.vesselCloudPollPairing(prompt.pin) }.getOrNull()
                    if (res != null) {
                        pairingStatus = "Bağlandı ve eşitlendi!"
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
                    Text("Vessel TV Kurulumu", fontSize = 28.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Kumandayla uzun adres yazmadan eklenti, IPTV ve kütüphanenizi hızla aktarın.",
                        fontSize = 14.sp,
                        color = Color.White.copy(alpha = 0.72f),
                    )
                    Spacer(modifier = Modifier.height(24.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        TvOnboardingOptionCard(
                            title = "Vessel Cloud ile Eşleştir",
                            description = "Mobil veya Masaüstü Vessel uygulamasından 6 haneli PIN/QR ile her şeyi anında aktar.",
                            icon = Icons.Rounded.CloudSync,
                            modifier = Modifier.weight(1f).focusRequester(firstChoiceFocus),
                            onClick = { mode = TvOnboardingMode.CLOUD_PAIRING },
                        )
                        TvOnboardingOptionCard(
                            title = "Telefon / PC Web Kurulum",
                            description = "Aynı Wi-Fi ağından QR taratıp eklenti deposu, IPTV M3U ve TMDB anahtarı gönder.",
                            icon = Icons.Rounded.Wifi,
                            modifier = Modifier.weight(1f),
                            onClick = { mode = TvOnboardingMode.LAN_SETUP },
                        )
                        TvOnboardingOptionCard(
                            title = "Kapat / Devam Et",
                            description = "Kurulumu kapatıp doğrudan Vessel TV arayüzüne dön.",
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
                        Text("Vessel Cloud Eşleştirme", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = Color.White)
                        Text(
                            text = "Telefon veya bilgisayarınızda Vessel → Ayarlar → Hesaplar & Sync → TV PIN Onayla bölümüne şu kodu girin:",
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
                        TvSecondaryButton(label = "Geri", onClick = { mode = TvOnboardingMode.CHOICE })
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
            Text("Yerel Ağ Web Kurulumu", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = Color.White)
            Text(
                text = "Telefonunuzla QR kodu tarayın veya aynı Wi-Fi ağındaki tarayıcıdan aşağıdaki adresi açıp eklenti, M3U ve TMDB anahtarı gönderin.",
                fontSize = 13.sp,
                color = Color.White.copy(alpha = 0.78f),
            )
            Surface(
                color = Color(0xFF141824),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
            ) {
                Text(
                    text = lanUrl ?: "Yerel sunucu başlatılıyor…",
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
                TvPrimaryButton(label = "Tamam", icon = Icons.Rounded.Check, onClick = onDone)
                TvSecondaryButton(label = "Geri", onClick = onBack)
            }
        }
        if (lanUrl != null) {
            TvQrCodeImage(content = lanUrl, size = 210.dp)
        }
    }
}

private enum class TvSettingsSection(val labelKey: String, val fallback: String, val icon: ImageVector) {
    APPEARANCE("v066.appearance_theme_cards", "Görünüm & Tema", Icons.Rounded.Palette),
    NAVIGATION("v066.top_bar_nav", "TV Gezinme & Başlangıç", Icons.Rounded.Tv),
    PLAYBACK("settings.playback_downloads", "Oynatma & Motor", Icons.Rounded.PlayCircle),
    SUBTITLES("settings.sub_subtitles", "Altyazılar", Icons.Rounded.Subtitles),
    SYNC_DEBRID("settings.accounts_sync", "Hesaplar, Debrid & Sync", Icons.Rounded.CloudSync),
    NETWORK_META("settings.privacy_network", "Ağ, Proxy & Metadata", Icons.Rounded.Dns),
    UPDATES("settings.backups_updates_tab", "Güncelleme & Hakkında", Icons.Rounded.SystemUpdate),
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
                repo.notify("Real-Debrid bağlandı${poll.username?.let { " ($it)" }.orEmpty()}")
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
                text = VesselI18n.tr("nav.settings", "Ayarlar"),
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
                            text = VesselI18n.tr(section.labelKey, section.fallback),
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
                        TvSettingsCard(title = VesselI18n.tr("settings.theme", "Tema")) {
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
                        TvSettingsCard(title = VesselI18n.tr("settings.language", "Dil")) {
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
                        TvSettingsCard(title = VesselI18n.tr("settings.sub_cards_ui", "Kartlar & Arayüz")) {
                            Text("Kart Boyutu", fontSize = 11.sp, color = Color.White.copy(alpha = 0.65f))
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(85 to "Küçük (%85)", 100 to "Orta (%100)", 115 to "Büyük (%115)").forEach { (pct, lbl) ->
                                    TvFilterChip(
                                        label = lbl,
                                        selected = prefs.cards.scalePercent == pct,
                                        onClick = {
                                            scope.launch { repo.updateUiPreferences { it.copy(cards = it.cards.copy(scalePercent = pct)) } }
                                        },
                                    )
                                }
                            }
                            Text("Kart En-Boy Oranı", fontSize = 11.sp, color = Color.White.copy(alpha = 0.65f))
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(
                                    "poster_2x3" to "Poster (2:3)",
                                    "poster_3x4" to "Klasik (3:4)",
                                    "landscape_16x9" to "Yatay (16:9)",
                                    "square_1x1" to "Kare (1:1)",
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
                            TvSettingsToggleRow("Puan Rozetini Göster", prefs.cards.showRating) { v ->
                                scope.launch { repo.updateUiPreferences { it.copy(cards = it.cards.copy(showRating = v)) } }
                            }
                            TvSettingsToggleRow("Yıl Bilgisini Göster", prefs.cards.showYear) { v ->
                                scope.launch { repo.updateUiPreferences { it.copy(cards = it.cards.copy(showYear = v)) } }
                            }
                            TvSettingsToggleRow("Eklenti Rozetini Göster", prefs.cards.showPluginBadge) { v ->
                                scope.launch { repo.updateUiPreferences { it.copy(cards = it.cards.copy(showPluginBadge = v)) } }
                            }
                            TvSettingsToggleRow("İçerik Türünü Göster (Film/Dizi/Anime)", prefs.cards.showContentType) { v ->
                                scope.launch { repo.updateUiPreferences { it.copy(cards = it.cards.copy(showContentType = v)) } }
                            }
                        }
                    }
                    item {
                        TvSettingsCard(title = "Ana Sayfa, Keşfet & Detay") {
                            Text("Vitrin Bannerı", fontSize = 11.sp, color = Color.White.copy(alpha = 0.65f))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf("full" to "Tam", "compact" to "Kompakt", "off" to "Kapalı").forEach { (k, lbl) ->
                                    TvFilterChip(
                                        label = lbl,
                                        selected = prefs.home.heroBanner == k,
                                        onClick = {
                                            scope.launch { repo.updateUiPreferences { it.copy(home = it.home.copy(heroBanner = k)) } }
                                        },
                                    )
                                }
                            }
                            TvSettingsToggleRow("İzlemeye Devam Et Rafını Göster", prefs.home.showContinueWatching) { v ->
                                scope.launch { repo.updateUiPreferences { it.copy(home = it.home.copy(showContinueWatching = v)) } }
                            }
                            TvSettingsToggleRow("Keşfet'te Arama Çubuğunu Göster", prefs.discover.showSearchBar) { v ->
                                scope.launch { repo.updateUiPreferences { it.copy(discover = it.discover.copy(showSearchBar = v)) } }
                            }
                            TvSettingsToggleRow("Popüler Aramaları Göster", prefs.showSearchTrends) { v ->
                                scope.launch { repo.updateUiPreferences { it.copy(showSearchTrends = v) } }
                            }
                            TvSettingsToggleRow("Detay Sayfası Arka Plan Görseli", prefs.details.showBackdrop) { v ->
                                scope.launch { repo.updateUiPreferences { it.copy(details = it.details.copy(showBackdrop = v)) } }
                            }
                            TvSettingsToggleRow("Spoiler Korumalı Bölüm Özetleri", prefs.details.hideEpisodeOverviews) { v ->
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
                        TvSettingsCard(title = "TV Gezinme Düzeni") {
                            val layouts = listOf(
                                Triple("pinned_rail", "Sabit Kapalı İkon Rayı", "Sadece ince ikon şeridi — odaklansa bile açılmaz, maksimum alan"),
                                Triple("collapsed_rail", "Katlanır Sol Çekmece", "Odaklanınca etiketlerle genişleyen sol çekmece"),
                                Triple("expanded_sidebar", "Sabit Geniş Yan Menü", "Her zaman açık, etiketli sol yan menü"),
                                Triple("top_navbar", "Üst Sekme Çubuğu", "Ekranın üstünde yatay sekmeler"),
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
                        TvSettingsCard(title = "Başlangıç Sayfası") {
                            val tabs = listOf(
                                "home" to "Ana Sayfa",
                                "discover" to "Keşfet",
                                "library" to "Kütüphane",
                                "live_tv" to "Canlı TV",
                                "last_visited" to "Son Ziyaret Edilen",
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
                        TvSettingsCard(title = "Bölüm Tıklama & Kaynak Seçimi (TV)") {
                            val behaviors = listOf(
                                Triple("ask_first_then_remember", "İlk Açılışta Sor, Sonra Hatırla", "Önbellekte o bölüm için kayıtlı kaynak yoksa yayın seçme ekranını açar; varsa son kullanılan kaynağı otomatik açar."),
                                Triple("always_ask_source", "Her Zaman Kaynak Sor", "Bölüme her tıklamada önce yayın/kaynak seçme ekranını açar."),
                                Triple("quick_start_best", "Doğrudan En İyiyi Aç", "Kaynak seçme ekranı açmadan doğrudan en iyi yayını başlatır."),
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
                            TvSettingsToggleRow("Son Kullanılan Bölüm Kaynağını Hatırla", prefs.playback.rememberLastEpisodeSource) { v ->
                                scope.launch {
                                    repo.updateUiPreferences { it.copy(playback = it.playback.copy(rememberLastEpisodeSource = v)) }
                                }
                            }
                            TvSecondaryButton(
                                label = "Bölüm Kaynak Önbelleğini Temizle",
                                onClick = {
                                    repo.clearLastEpisodeSourceCache()
                                    repo.notify("Bölüm kaynak önbelleği temizlendi")
                                },
                            )
                        }
                    }
                    item {
                        TvSettingsCard(title = "Detay & Bölüm Görünümü") {
                            Text("Bölüm Listesi Düzeni", fontSize = 11.sp, color = Color.White.copy(alpha = 0.65f))
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf("grid_cards" to "Izgara Kartlar", "detailed_list" to "Detaylı Liste", "compact_rows" to "Kompakt Satırlar").forEach { (k, lbl) ->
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
                            TvSettingsToggleRow("İçerik Arka Plan Görselini Göster", prefs.details.showBackdrop) { v ->
                                scope.launch { repo.updateUiPreferences { it.copy(details = it.details.copy(showBackdrop = v)) } }
                            }
                            TvSettingsToggleRow("Bölüm Kapaklarını Gizle (Spoiler Koruması)", prefs.details.hideEpisodeThumbnails) { v ->
                                scope.launch { repo.updateUiPreferences { it.copy(details = it.details.copy(hideEpisodeThumbnails = v)) } }
                            }
                            TvSettingsToggleRow("Bölüm İsim & Özetlerini Gizle (Spoiler)", prefs.details.hideEpisodeOverviews) { v ->
                                scope.launch { repo.updateUiPreferences { it.copy(details = it.details.copy(hideEpisodeOverviews = v)) } }
                            }
                        }
                    }
                    item {
                        TvSettingsCard(title = "Oynatıcı Motoru & Davranış") {
                            Text("Android Video Motoru", fontSize = 11.sp, color = Color.White.copy(alpha = 0.65f))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf("auto" to "Otomatik (Önerilen)", "exoplayer" to "ExoPlayer", "mpv" to "MPV").forEach { (k, lbl) ->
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
                            Text("Otomatik Sonraki Bölüm Süresi", fontSize = 11.sp, color = Color.White.copy(alpha = 0.65f))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(0 to "Kapalı", 5 to "5 sn", 10 to "10 sn", 15 to "15 sn").forEach { (sec, lbl) ->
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
                            Text("İzlendi Olarak İşaretleme Eşiği", fontSize = 11.sp, color = Color.White.copy(alpha = 0.65f))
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
                            TvSettingsToggleRow("Yeni Bölüm Bildirimleri", prefs.playback.newEpisodeNotificationsEnabled) { v ->
                                scope.launch {
                                    repo.updateUiPreferences { it.copy(playback = it.playback.copy(newEpisodeNotificationsEnabled = v)) }
                                }
                            }
                            TvSettingsToggleRow("Güncelleme Bildirimleri", prefs.playback.updateNotificationsEnabled) { v ->
                                scope.launch {
                                    repo.updateUiPreferences { it.copy(playback = it.playback.copy(updateNotificationsEnabled = v)) }
                                }
                            }
                        }
                    }
                }

                TvSettingsSection.SUBTITLES -> {
                    item {
                        TvSettingsCard(title = "Altyazı Canlı Önizleme") {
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
                                            text = "Özel altyazı stilinizin TV ekranında görünümü.",
                                            fontSize = (prefs.subtitles.fontSizePx * 0.65f).coerceIn(13f, 28f).sp,
                                            fontWeight = if (prefs.subtitles.bold) FontWeight.Bold else FontWeight.Medium,
                                            color = txtColor,
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp),
                                        )
                                    }
                                }
                            }
                            Text("Yazı Boyutu", fontSize = 11.sp, color = Color.White.copy(alpha = 0.65f))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(20 to "Küçük", 28 to "Orta", 34 to "Büyük", 42 to "Çok Büyük").forEach { (px, lbl) ->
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
                            Text("Yazı Rengi", fontSize = 11.sp, color = Color.White.copy(alpha = 0.65f))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf("#ffffff" to "Beyaz", "#facc15" to "Sarı", "#38bdf8" to "Mavi").forEach { (hex, lbl) ->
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
                            Text("Arka Plan Opaklığı", fontSize = 11.sp, color = Color.White.copy(alpha = 0.65f))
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
                            TvSettingsToggleRow("Kalın Yazı Tipi", prefs.subtitles.bold) { v ->
                                scope.launch {
                                    repo.updateUiPreferences { it.copy(subtitles = it.subtitles.copy(bold = v)) }
                                }
                            }
                        }
                    }
                }

                TvSettingsSection.SYNC_DEBRID -> {
                    item {
                        TvSettingsCard(title = "Vessel Cloud Senkronizasyonu") {
                            val connected = cloudStatus?.vesselCloudConnected == true
                            Text(
                                text = if (connected) {
                                    "Bağlı · Son eşitleme: ${cloudStatus?.vesselCloudLastSyncedAt?.take(19) ?: "Yeni"}"
                                } else {
                                    "Vessel Cloud bağlı değil"
                                },
                                fontSize = 12.sp,
                                color = if (connected) Color(0xFF4ADE80) else Color.White.copy(alpha = 0.7f),
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (connected) {
                                    TvPrimaryButton(
                                        label = "Şimdi Eşitle",
                                        icon = Icons.Rounded.CloudSync,
                                        onClick = {
                                            scope.launch {
                                                runCatching { repo.vesselCloudSyncNow() }
                                                    .onSuccess {
                                                        cloudStatus = it.status
                                                        repo.notify("Vessel Cloud eşitlendi")
                                                    }
                                            }
                                        },
                                    )
                                    TvSecondaryButton(
                                        label = "Bağlantıyı Kes",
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
                                    label = "QR / PIN Kurulumu",
                                    icon = Icons.Rounded.QrCode2,
                                    onClick = onOpenOnboarding,
                                )
                            }
                        }
                    }
                    item {
                        TvSettingsCard(title = "Debrid Servisleri (Real-Debrid / AllDebrid / TorBox)") {
                            val ov = debridOverview
                            if (ov != null) {
                                ov.accounts.forEach { acc ->
                                    Text(
                                        text = "${acc.label}: ${if (acc.authenticated) "Bağlı (${acc.username ?: "Aktif"})" else "Bağlı değil"}",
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
                                        Text("Real-Debrid Kodu: ${rdAuth!!.userCode}", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = palette.accent)
                                        Text(rdAuth!!.verificationUrl, fontSize = 12.sp, color = Color.White.copy(alpha = 0.72f))
                                    }
                                    TvQrCodeImage(content = rdAuth!!.directVerificationUrl ?: rdAuth!!.verificationUrl, size = 110.dp)
                                }
                            } else {
                                TvPrimaryButton(
                                    label = "Real-Debrid Cihaz Koduyla Bağla",
                                    icon = Icons.Rounded.QrCode2,
                                    onClick = {
                                        scope.launch {
                                            runCatching { repo.startRealDebridDeviceAuth() }
                                                .onSuccess { rdAuth = it }
                                                .onFailure { repo.notifyError(it, "Real-Debrid başlatılamadı") }
                                        }
                                    },
                                )
                            }
                        }
                    }
                    item {
                        TvSettingsCard(title = "Tracker Hesapları (AniList / MAL / Trakt / Simkl)") {
                            if (trackers.isEmpty()) {
                                Text("Bağlı tracker hesabı yok. Vessel Cloud ile telefon/PC hesaplarınızı aktarabilirsiniz.", fontSize = 12.sp, color = Color.White.copy(alpha = 0.65f))
                            } else {
                                trackers.forEach { tr ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = "${tr.provider.uppercase()} · ${if (tr.connected) (tr.username ?: "Bağlı") else "Bağlı değil"}",
                                            fontSize = 12.sp,
                                            color = if (tr.connected) Color(0xFF4ADE80) else Color.White.copy(alpha = 0.6f),
                                        )
                                        if (tr.connected) {
                                            TvSecondaryButton(
                                                label = "Çıkış",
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
                                    label = "Bekleyen Kuyruğu Gönder",
                                    icon = Icons.Rounded.Refresh,
                                    onClick = {
                                        scope.launch {
                                            val n = runCatching { repo.flushTrackerQueue() }.getOrDefault(0)
                                            repo.notify("$n kayıt eşitlendi")
                                        }
                                    },
                                )
                            }
                        }
                    }
                }

                TvSettingsSection.NETWORK_META -> {
                    item {
                        TvSettingsCard(title = "Ağ, Proxy & Metadata") {
                            TvSettingsToggleRow("Her Zaman Yerel Proxy Kullan", engineInfo?.alwaysProxy == true) { v ->
                                scope.launch { runCatching { repo.setAlwaysProxy(v) } }
                            }
                            TvSettingsToggleRow("WebView Doğrulama Çözücüsü", webviewEnabled) { v ->
                                webviewEnabled = v
                                scope.launch { runCatching { repo.setWebviewEnabled(v) } }
                            }
                            TvSettingsToggleRow("Metadata Zenginleştirme (TMDB / AniList)", engineInfo?.metadataEnabled != false) { v ->
                                scope.launch { runCatching { repo.setMetadataEnabled(v) } }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                TvSecondaryButton(
                                    label = "TMDB Anahtarı Gönder (QR)",
                                    icon = Icons.Rounded.QrCode2,
                                    onClick = onOpenOnboarding,
                                )
                                TvSecondaryButton(
                                    label = "WebView Oturumlarını Temizle",
                                    onClick = {
                                        scope.launch {
                                            runCatching { repo.clearWebviewSessions() }
                                            repo.notify("WebView oturumları temizlendi")
                                        }
                                    },
                                )
                                TvSecondaryButton(
                                    label = "Önbelleği Temizle",
                                    icon = Icons.Rounded.Delete,
                                    onClick = {
                                        scope.launch {
                                            runCatching { repo.clearRuntimeCaches() }
                                            repo.notify("Çalışma önbelleği temizlendi")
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
                            TvSettingsToggleRow("Başlangıçta Güncellemeleri Otomatik Denetle", autoCheckUpdates) { v ->
                                repo.setAutoCheckUpdates(v)
                            }
                            if (updateInfo?.updateAvailable == true) {
                                Text(
                                    text = "Yeni sürüm mevcut: v${updateInfo!!.latestVersion}",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = palette.accent,
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                TvPrimaryButton(
                                    label = if (checkingUpdate) "Denetleniyor…" else "Güncellemeleri Denetle",
                                    icon = Icons.Rounded.Refresh,
                                    onClick = {
                                        if (!checkingUpdate) {
                                            scope.launch { repo.checkForAppUpdates(silent = false) }
                                        }
                                    },
                                )
                                if (updateInfo?.updateAvailable == true && !downloadingUpdate) {
                                    TvSecondaryButton(
                                        label = "İndir ve Kur",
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
                                    text = "Kök Dizin: ${info.rootDir}\nProxy: ${info.proxyBaseUrl}",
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
