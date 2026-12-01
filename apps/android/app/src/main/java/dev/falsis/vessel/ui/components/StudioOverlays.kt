package dev.falsis.vessel.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.ViewQuilt
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.WebAsset
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import dev.falsis.vessel.data.AppearanceTokens
import dev.falsis.vessel.data.AutomationRule
import dev.falsis.vessel.data.ScreenWidgetPlacement
import dev.falsis.vessel.data.TabEntry
import dev.falsis.vessel.data.ThemeColors
import dev.falsis.vessel.data.ThemeSpec
import dev.falsis.vessel.data.TopBarConfig
import dev.falsis.vessel.data.VesselRepository
import dev.falsis.vessel.data.WidgetCatalogEntry
import dev.falsis.vessel.ui.theme.LocalIsTvDevice
import dev.falsis.vessel.ui.theme.LocalVesselPalette
import dev.falsis.vessel.ui.theme.parseHexColor
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.math.roundToInt

private enum class StudioSection(
    val id: String,
    val label: String,
    val icon: ImageVector,
) {
    PROFILES("profiles", "Profiller", Icons.Default.AutoAwesome),
    WIDGETS("widgets", "Widget'lar", Icons.Default.ViewQuilt),
    TOPBAR("topbar", "Üst Bar & Gezinme", Icons.Default.WebAsset),
    APPEARANCE("appearance", "Görünüm & Tema", Icons.Default.Palette),
    AUTOMATION("automation", "Otomasyon & TV", Icons.Default.Bolt),
}

private val STUDIO_ACCENT_SWATCHES = listOf(
    "#cba6f7" to "Mauve",
    "#89b4fa" to "Mavi",
    "#f38ba8" to "Pembe",
    "#a6e3a1" to "Yeşil",
    "#fab387" to "Şeftali",
    "#f9e2af" to "Altın",
    "#94e2d5" to "Turkuaz",
    "#e50914" to "Sinema Kırmızı",
)

private val TOP_BAR_ACTION_LABELS = listOf(
    "search" to "Arama",
    "downloads" to "İndirmeler",
    "extensions" to "Eklentiler",
    "feeds" to "Kaynaklar",
    "studio" to "Studio",
    "refresh" to "Yenile",
)

private val CORE_TAB_LABELS = listOf(
    "home" to "Ana Sayfa",
    "search" to "Keşfet / Ara",
    "library" to "Kütüphane",
    "live_tv" to "Canlı TV",
    "settings" to "Ayarlar",
)

@Composable
fun StudioCenterDialog(
    repo: VesselRepository,
    onDismiss: () -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        VesselStudioScreen(repo = repo, onBack = onDismiss)
    }
}

/**
 * Full-screen Material 3 Vessel Studio editor for Mobile, Tablet and Android TV.
 * Edits `mobileBlueprint` on phone/tablet and `tvBlueprint` on Android TV.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun VesselStudioScreen(
    repo: VesselRepository,
    onBack: () -> Unit,
) {
    val palette = LocalVesselPalette.current
    val isTv = LocalIsTvDevice.current
    val scope = rememberCoroutineScope()
    val studioState by repo.studioState.collectAsState()
    val catalog by repo.widgetCatalog.collectAsState()
    val themes by repo.themes.collectAsState()
    val activeTheme by repo.activeTheme.collectAsState()
    val automationRules by repo.automationRules.collectAsState()

    val activeProfile = remember(studioState) {
        studioState.profiles.firstOrNull { it.id == studioState.activeProfileId }
            ?: studioState.profiles.firstOrNull()
    }
    val activeBlueprint = remember(activeProfile, isTv) {
        if (activeProfile == null) null
        else if (isTv) activeProfile.tvBlueprint else activeProfile.mobileBlueprint
    }

    var activeSection by remember { mutableStateOf(StudioSection.PROFILES) }
    var screenFilter by remember { mutableStateOf("all") }
    var editingWidget by remember { mutableStateOf<ScreenWidgetPlacement?>(null) }

    // Theme editor state
    var themeName by remember(activeTheme.id) { mutableStateOf("${activeTheme.name} (Özel)") }
    var accentHex by remember(activeTheme.id) { mutableStateOf(activeTheme.colors.accent) }
    var secondaryHex by remember(activeTheme.id) { mutableStateOf(activeTheme.colors.accentSecondary) }
    var bgBaseHex by remember(activeTheme.id) { mutableStateOf(activeTheme.colors.bgBase) }
    var bgSurfaceHex by remember(activeTheme.id) { mutableStateOf(activeTheme.colors.bgSurface) }
    var themeIsDark by remember(activeTheme.id) { mutableStateOf(activeTheme.isDark) }

    // Companion LAN TV sync state
    var companionHost by remember { mutableStateOf("") }
    var companionPin by remember { mutableStateOf("") }
    var companionBusy by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                windowInsets = WindowInsets.statusBarsIgnoringVisibility.union(WindowInsets.displayCutout),
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    titleContentColor = MaterialTheme.colorScheme.onSurface,
                ),
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Geri")
                    }
                },
                title = {
                    Column {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = "Vessel Studio",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                            )
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = MaterialTheme.colorScheme.primaryContainer,
                            ) {
                                Text(
                                    text = if (isTv) "TV Düzeni" else "Mobil Düzen",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                )
                            }
                        }
                        if (activeProfile != null) {
                            Text(
                                text = "Aktif Profil: ${activeProfile.name}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                },
            )
        },
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(StudioSection.entries, key = { it.id }) { sec ->
                    FilterChip(
                        selected = activeSection == sec,
                        onClick = { activeSection = sec },
                        leadingIcon = {
                            Icon(sec.icon, contentDescription = null, modifier = Modifier.size(16.dp))
                        },
                        label = {
                            Text(sec.label, maxLines = 1, softWrap = false)
                        },
                    )
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                when (activeSection) {
                    StudioSection.PROFILES -> {
                        item {
                            Text(
                                text = "Çalışma Alanı Profilleri",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "Her profil kendi ana sayfa düzenini, widget sırasını, üst bar ayarını ve temasını saklar.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        items(studioState.profiles, key = { it.id }) { prof ->
                            val isSelected = prof.id == studioState.activeProfileId
                            val bp = if (isTv) prof.tvBlueprint else prof.mobileBlueprint
                            val profAccent = parseHexColor(prof.accentColor, palette.accent)
                            val scrollText = when (bp.topBar.scrollBehavior) {
                                "pinned" -> "Sabit Üst Bar"
                                "hidden" -> "Gizli Üst Bar"
                                else -> "Kaydırınca Gizlenen Bar"
                            }
                            ElevatedCard(
                                onClick = {
                                    scope.launch {
                                        repo.activateWorkspaceProfile(prof.id)
                                        repo.notify("${prof.name} profili etkinleştirildi")
                                    }
                                },
                                colors = CardDefaults.elevatedCardColors(
                                    containerColor = if (isSelected) {
                                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                                    } else {
                                        MaterialTheme.colorScheme.surfaceContainerHigh
                                    },
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .vesselFocusBorder(RoundedCornerShape(14.dp)),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(CircleShape)
                                            .background(profAccent.copy(alpha = 0.22f)),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(16.dp)
                                                .clip(CircleShape)
                                                .background(profAccent),
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            Text(
                                                text = prof.name,
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold,
                                            )
                                            if (prof.isBuiltin) {
                                                Surface(
                                                    shape = RoundedCornerShape(6.dp),
                                                    color = MaterialTheme.colorScheme.surfaceContainerHighest,
                                                ) {
                                                    Text(
                                                        text = "Hazır",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                                    )
                                                }
                                            }
                                        }
                                        Text(
                                            text = "${bp.widgets.count { it.visible }} görünür widget • $scrollText • ${bp.toolbar.layout}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    if (isSelected) {
                                        Surface(
                                            shape = RoundedCornerShape(999.dp),
                                            color = MaterialTheme.colorScheme.primary,
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                            ) {
                                                Icon(
                                                    Icons.Default.Check,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.onPrimary,
                                                    modifier = Modifier.size(14.dp),
                                                )
                                                Text(
                                                    "Aktif",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onPrimary,
                                                    fontWeight = FontWeight.Bold,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    StudioSection.WIDGETS -> {
                        val allWidgets = activeBlueprint?.widgets.orEmpty()
                        val filteredWidgets = allWidgets.filter { w ->
                            screenFilter == "all" || w.screen == screenFilter
                        }
                        item {
                            Text(
                                text = "Yerleşik & Eklenti Widget'ları",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                            )
                            Spacer(Modifier.height(6.dp))
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                val screens = listOf(
                                    "all" to "Tümü (${allWidgets.size})",
                                    "home" to "Ana Sayfa",
                                    "library" to "Kütüphane",
                                    "live_tv" to "Canlı TV",
                                )
                                items(screens, key = { it.first }) { (key, label) ->
                                    FilterChip(
                                        selected = screenFilter == key,
                                        onClick = { screenFilter = key },
                                        label = { Text(label) },
                                    )
                                }
                            }
                        }

                        items(filteredWidgets, key = { it.instanceId }) { placement ->
                            val fullIdx = allWidgets.indexOfFirst { it.instanceId == placement.instanceId }
                            val meta = catalog.firstOrNull { it.widgetId == placement.widgetId }
                            val screenTitle = when (placement.screen) {
                                "home" -> "Ana Sayfa"
                                "library" -> "Kütüphane"
                                "live_tv" -> "Canlı TV"
                                else -> placement.screen
                            }
                            Card(
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                ),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = placement.titleOverride ?: meta?.title ?: friendlyWidgetName(placement.widgetId),
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                        Text(
                                            text = "$screenTitle • ${placement.widgetId}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    IconButton(
                                        enabled = fullIdx > 0,
                                        onClick = {
                                            if (fullIdx > 0) {
                                                scope.launch { repo.moveStudioWidget(isTv, fullIdx, fullIdx - 1) }
                                            }
                                        },
                                    ) {
                                        Icon(Icons.Default.ArrowUpward, contentDescription = "Yukarı Taşı", modifier = Modifier.size(18.dp))
                                    }
                                    IconButton(
                                        enabled = fullIdx >= 0 && fullIdx < allWidgets.lastIndex,
                                        onClick = {
                                            if (fullIdx in 0 until allWidgets.lastIndex) {
                                                scope.launch { repo.moveStudioWidget(isTv, fullIdx, fullIdx + 1) }
                                            }
                                        },
                                    ) {
                                        Icon(Icons.Default.ArrowDownward, contentDescription = "Aşağı Taşı", modifier = Modifier.size(18.dp))
                                    }
                                    IconButton(
                                        onClick = { editingWidget = placement },
                                    ) {
                                        Icon(Icons.Default.Tune, contentDescription = "Widget Ayarları", modifier = Modifier.size(18.dp))
                                    }
                                    IconButton(
                                        onClick = {
                                            scope.launch { repo.toggleStudioWidgetVisibility(isTv, placement.instanceId) }
                                        },
                                    ) {
                                        Icon(
                                            imageVector = if (placement.visible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                            contentDescription = "Görünürlük",
                                            tint = if (placement.visible) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            scope.launch { repo.deleteStudioWidget(isTv, placement.instanceId) }
                                        },
                                    ) {
                                        Icon(
                                            Icons.Default.Delete,
                                            contentDescription = "Sil",
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                            }
                        }

                        item {
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "Widget Mağazası (Ekle)",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "Aktif düzeninize yeni bileşen veya eklenti modülü ekleyin.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }

                        items(catalog, key = { it.widgetId }) { entry ->
                            ElevatedCard(
                                colors = CardDefaults.elevatedCardColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainer,
                                ),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(entry.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                        if (entry.description.isNotBlank()) {
                                            Text(
                                                entry.description,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        Text(
                                            text = "Ekranlar: ${entry.supportedScreens.joinToString(", ").ifEmpty { "home" }} • ${entry.source}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                    }
                                    VesselButton(
                                        height = 36.dp,
                                        onClick = {
                                            scope.launch {
                                                repo.addStudioWidget(isTv, entry)
                                                repo.notify("${entry.title} düzeninize eklendi")
                                            }
                                        },
                                    ) {
                                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Ekle")
                                    }
                                }
                            }
                        }
                    }

                    StudioSection.TOPBAR -> {
                        val bp = activeBlueprint
                        if (bp != null) {
                            val topBar = bp.topBar
                            val toolbar = bp.toolbar
                            item {
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Column(
                                        modifier = Modifier.padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        Text(
                                            text = "Üst Bar (Material 3 TopAppBar)",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                        )
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text("Üst Barı Göster", fontWeight = FontWeight.SemiBold)
                                                Text(
                                                    "Kapalıysa yalnızca alt gezinme / yan menü gösterilir.",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                            Switch(
                                                checked = topBar.enabled,
                                                onCheckedChange = { checked ->
                                                    scope.launch {
                                                        repo.updateTopBarConfig(isTv, topBar.copy(enabled = checked))
                                                    }
                                                },
                                            )
                                        }

                                        if (topBar.enabled) {
                                            Text("Kaydırma Davranışı", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                                            FlowRow(
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                            ) {
                                                listOf(
                                                    "enter_always" to "Kaydırınca Gizle",
                                                    "pinned" to "Her Zaman Sabit",
                                                    "hidden" to "Gizli",
                                                ).forEach { (mode, label) ->
                                                    FilterChip(
                                                        selected = topBar.scrollBehavior == mode,
                                                        onClick = {
                                                            scope.launch {
                                                                repo.updateTopBarConfig(isTv, topBar.copy(scrollBehavior = mode))
                                                            }
                                                        },
                                                        label = { Text(label) },
                                                    )
                                                }
                                            }

                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text("Aktif Profil Hapı", fontWeight = FontWeight.SemiBold)
                                                    Text(
                                                        "Üst barda hızlı profil değiştirme hapını göster.",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    )
                                                }
                                                Switch(
                                                    checked = topBar.showProfilePill,
                                                    onCheckedChange = { checked ->
                                                        scope.launch {
                                                            repo.updateTopBarConfig(isTv, topBar.copy(showProfilePill = checked))
                                                        }
                                                    },
                                                )
                                            }

                                            Text("Üst Bar Hızlı Eylemleri", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                                            FlowRow(
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                            ) {
                                                TOP_BAR_ACTION_LABELS.forEach { (actionId, label) ->
                                                    val selected = topBar.actions.contains(actionId)
                                                    FilterChip(
                                                        selected = selected,
                                                        onClick = {
                                                            val next = if (selected) {
                                                                topBar.actions.filterNot { it == actionId }
                                                            } else {
                                                                topBar.actions + actionId
                                                            }
                                                            scope.launch {
                                                                repo.updateTopBarConfig(isTv, topBar.copy(actions = next))
                                                            }
                                                        },
                                                        label = { Text(label) },
                                                    )
                                                }
                                            }

                                            Text(
                                                text = "Üst Bara Taşınan Sekmeler (Alt bardan üst bara alınır)",
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.SemiBold,
                                            )
                                            FlowRow(
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                            ) {
                                                CORE_TAB_LABELS.forEach { (tabId, label) ->
                                                    val inTop = topBar.tabs.contains(tabId)
                                                    FilterChip(
                                                        selected = inTop,
                                                        onClick = {
                                                            val next = if (inTop) {
                                                                topBar.tabs.filterNot { it == tabId }
                                                            } else {
                                                                if (topBar.tabs.size >= 4) {
                                                                    repo.notify("Alt gezinmede en az 1 sekme kalmalıdır")
                                                                    topBar.tabs
                                                                } else {
                                                                    topBar.tabs + tabId
                                                                }
                                                            }
                                                            if (next != topBar.tabs) {
                                                                scope.launch {
                                                                    repo.updateTopBarConfig(isTv, topBar.copy(tabs = next))
                                                                }
                                                            }
                                                        },
                                                        label = { Text(label) },
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            item {
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Column(
                                        modifier = Modifier.padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        Text(
                                            text = if (isTv) "TV Gezinme Düzeni" else "Alt Gezinme Çubuğu",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                        )
                                        if (!isTv) {
                                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                listOf(
                                                    "standard" to "Standart Alt Bar",
                                                    "floating_bottom" to "Yüzen Hap (Floating)",
                                                ).forEach { (layoutKey, label) ->
                                                    FilterChip(
                                                        selected = toolbar.layout == layoutKey,
                                                        onClick = {
                                                            scope.launch {
                                                                repo.updateToolbarConfig(isTv, toolbar.copy(layout = layoutKey))
                                                            }
                                                        },
                                                        label = { Text(label) },
                                                    )
                                                }
                                            }
                                        } else {
                                            FlowRow(
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                            ) {
                                                listOf(
                                                    "collapsed_rail" to "Dar Kenar Çubuğu",
                                                    "expanded_sidebar" to "Geniş Kenar Çubuğu",
                                                    "pinned_sidebar" to "Sabit Yan Panel",
                                                    "top_navbar" to "Üst Navbar",
                                                ).forEach { (layoutKey, label) ->
                                                    FilterChip(
                                                        selected = toolbar.layout == layoutKey,
                                                        onClick = {
                                                            scope.launch {
                                                                repo.updateToolbarConfig(isTv, toolbar.copy(layout = layoutKey))
                                                            }
                                                        },
                                                        label = { Text(label) },
                                                    )
                                                }
                                            }
                                        }

                                        Text("Etiket Görünümü", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            listOf(
                                                "auto" to "Otomatik",
                                                "always" to "Her Zaman Göster",
                                                "hidden" to "Gizle",
                                            ).forEach { (mode, label) ->
                                                FilterChip(
                                                    selected = toolbar.labelMode == mode,
                                                    onClick = {
                                                        scope.launch {
                                                            repo.updateToolbarConfig(isTv, toolbar.copy(labelMode = mode))
                                                        }
                                                    },
                                                    label = { Text(label) },
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    StudioSection.APPEARANCE -> {
                        val appearance = activeProfile?.appearance ?: AppearanceTokens()
                        item {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Text("Hazır & Özel Temalar", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        themes.forEach { t ->
                                            val isCur = activeTheme.id == t.id
                                            FilterChip(
                                                selected = isCur,
                                                onClick = {
                                                    repo.selectTheme(t.id)
                                                    if (activeProfile != null) {
                                                        val updated = studioState.copy(
                                                            profiles = studioState.profiles.map { p ->
                                                                if (p.id == activeProfile.id) p.copy(themeId = t.id) else p
                                                            },
                                                        )
                                                        scope.launch { repo.saveStudioState(updated) }
                                                    }
                                                },
                                                label = { Text(t.name) },
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        item {
                            var radiusVal by remember(appearance.borderRadiusPx) { mutableFloatStateOf(appearance.borderRadiusPx.toFloat()) }
                            var scaleVal by remember(appearance.uiScalePct) { mutableFloatStateOf(appearance.uiScalePct.toFloat()) }
                            var opacityVal by remember(appearance.surfaceOpacityPct) { mutableFloatStateOf(appearance.surfaceOpacityPct.toFloat()) }

                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text("Token & Köşe Ölçüleri", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Text("Köşe Yuvarlaklığı: ${radiusVal.roundToInt()} dp", style = MaterialTheme.typography.labelLarge)
                                    Slider(
                                        value = radiusVal,
                                        onValueChange = { radiusVal = it },
                                        onValueChangeFinished = {
                                            scope.launch {
                                                repo.updateActiveProfileAppearance(appearance.copy(borderRadiusPx = radiusVal.roundToInt()))
                                            }
                                        },
                                        valueRange = 4f..24f,
                                        steps = 9,
                                    )

                                    Text("Arayüz Ölçeği: %${scaleVal.roundToInt()}", style = MaterialTheme.typography.labelLarge)
                                    Slider(
                                        value = scaleVal,
                                        onValueChange = { scaleVal = it },
                                        onValueChangeFinished = {
                                            scope.launch {
                                                repo.updateActiveProfileAppearance(appearance.copy(uiScalePct = scaleVal.roundToInt()))
                                            }
                                        },
                                        valueRange = 85f..120f,
                                        steps = 6,
                                    )

                                    Text("Yüzey Opaklığı: %${opacityVal.roundToInt()}", style = MaterialTheme.typography.labelLarge)
                                    Slider(
                                        value = opacityVal,
                                        onValueChange = { opacityVal = it },
                                        onValueChangeFinished = {
                                            scope.launch {
                                                repo.updateActiveProfileAppearance(appearance.copy(surfaceOpacityPct = opacityVal.roundToInt()))
                                            }
                                        },
                                        valueRange = 75f..100f,
                                        steps = 4,
                                    )
                                }
                            }
                        }

                        item {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Text("Özel Renk Paleti Oluştur", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Text("Hızlı Vurgu Rengi Seçimi", style = MaterialTheme.typography.labelMedium)
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        STUDIO_ACCENT_SWATCHES.forEach { (hex, label) ->
                                            val c = parseHexColor(hex, palette.accent)
                                            Surface(
                                                shape = RoundedCornerShape(999.dp),
                                                color = if (accentHex.equals(hex, ignoreCase = true)) c.copy(alpha = 0.25f) else MaterialTheme.colorScheme.surfaceContainer,
                                                border = BorderStroke(1.5.dp, if (accentHex.equals(hex, ignoreCase = true)) c else Color.Transparent),
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(999.dp))
                                                    .clickable { accentHex = hex },
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                ) {
                                                    Box(modifier = Modifier.size(14.dp).clip(CircleShape).background(c))
                                                    Text(label, style = MaterialTheme.typography.labelSmall)
                                                }
                                            }
                                        }
                                    }

                                    OutlinedTextField(
                                        value = themeName,
                                        onValueChange = { themeName = it },
                                        label = { Text("Tema Adı") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedTextField(
                                            value = accentHex,
                                            onValueChange = { accentHex = it },
                                            label = { Text("Ana Vurgu (Hex)") },
                                            singleLine = true,
                                            modifier = Modifier.weight(1f),
                                        )
                                        OutlinedTextField(
                                            value = secondaryHex,
                                            onValueChange = { secondaryHex = it },
                                            label = { Text("İkincil (Hex)") },
                                            singleLine = true,
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedTextField(
                                            value = bgBaseHex,
                                            onValueChange = { bgBaseHex = it },
                                            label = { Text("Arka Plan") },
                                            singleLine = true,
                                            modifier = Modifier.weight(1f),
                                        )
                                        OutlinedTextField(
                                            value = bgSurfaceHex,
                                            onValueChange = { bgSurfaceHex = it },
                                            label = { Text("Yüzey") },
                                            singleLine = true,
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Text("Karanlık Tema", fontWeight = FontWeight.Medium)
                                        Switch(checked = themeIsDark, onCheckedChange = { themeIsDark = it })
                                    }
                                    VesselButton(
                                        modifier = Modifier.fillMaxWidth(),
                                        onClick = {
                                            val cleanId = "custom-${themeName.lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-')}-${System.currentTimeMillis() % 10000}"
                                            val spec = ThemeSpec(
                                                schemaVersion = 1,
                                                id = cleanId,
                                                name = themeName.ifBlank { "Özel Tema" },
                                                author = "Vessel Studio",
                                                isDark = themeIsDark,
                                                colors = ThemeColors(
                                                    bgBase = bgBaseHex.trim(),
                                                    bgSurface = bgSurfaceHex.trim(),
                                                    bgElevated = if (themeIsDark) "#313244" else "#e6e9ef",
                                                    textPrimary = if (themeIsDark) "#cdd6f4" else "#1e2030",
                                                    textMuted = if (themeIsDark) "#a6adc8" else "#5c5f77",
                                                    accent = accentHex.trim(),
                                                    accentSecondary = secondaryHex.trim(),
                                                    border = if (themeIsDark) "#45475a" else "#bcc0cc",
                                                ),
                                            )
                                            scope.launch {
                                                repo.saveUserTheme(spec)
                                                repo.notify("${spec.name} uygulandı ve kaydedildi")
                                            }
                                        },
                                    ) {
                                        Icon(Icons.Default.Palette, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(8.dp))
                                        Text("Özel Temayı Kaydet ve Uygula")
                                    }
                                }
                            }
                        }
                    }

                    StudioSection.AUTOMATION -> {
                        item {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Text("Otomasyon Kuralları", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Text(
                                        text = "Uygulama açılışında, ekran geçişinde veya medya oynatmada profil/tema değiştiren kurallar.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    if (automationRules.isEmpty()) {
                                        Text(
                                            text = "Henüz otomasyon kuralı yok. Hızlı örnek kural ekleyebilirsiniz.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    } else {
                                        automationRules.forEach { rule ->
                                            Surface(
                                                shape = RoundedCornerShape(10.dp),
                                                color = MaterialTheme.colorScheme.surfaceContainer,
                                                modifier = Modifier.fillMaxWidth(),
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(10.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                ) {
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text(rule.name, fontWeight = FontWeight.SemiBold)
                                                        val trigType = (rule.trigger as? JsonObject)?.get("type")?.jsonPrimitive?.content ?: "app_launch"
                                                        Text(
                                                            text = "Tetik: $trigType • ${rule.actions.size} eylem",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        )
                                                    }
                                                    Switch(
                                                        checked = rule.enabled,
                                                        onCheckedChange = { checked ->
                                                            scope.launch {
                                                                val updated = automationRules.map {
                                                                    if (it.id == rule.id) it.copy(enabled = checked) else it
                                                                }
                                                                repo.saveAutomationRules(updated)
                                                            }
                                                        },
                                                    )
                                                    IconButton(
                                                        onClick = {
                                                            scope.launch {
                                                                repo.saveAutomationRules(automationRules.filterNot { it.id == rule.id })
                                                            }
                                                        },
                                                    ) {
                                                        Icon(Icons.Default.Delete, contentDescription = "Kuralı Sil", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        OutlinedButton(
                                            onClick = {
                                                val rule = AutomationRule(
                                                    id = "auto-anime-${System.currentTimeMillis() % 10000}",
                                                    name = "Anime İzlerken Bildirim",
                                                    enabled = true,
                                                    trigger = buildJsonObject {
                                                        put("type", JsonPrimitive("playback_start"))
                                                        put("mediaType", JsonPrimitive("anime"))
                                                    },
                                                    actions = listOf(
                                                        buildJsonObject {
                                                            put("type", JsonPrimitive("show_notification"))
                                                            put("message", JsonPrimitive("Anime oynatma modu etkin"))
                                                        },
                                                    ),
                                                )
                                                scope.launch {
                                                    repo.saveAutomationRules(automationRules + rule)
                                                    repo.notify("Örnek otomasyon kuralı eklendi")
                                                }
                                            },
                                        ) {
                                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Hızlı Kural Ekle")
                                        }
                                    }
                                }
                            }
                        }

                        item {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Text("Masaüstünden TV/Mobil Düzeni Al (PIN)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Text(
                                        text = "Aynı Wi-Fi/LAN ağındaki Vessel Desktop Studio üzerinde oluşturduğunuz paylaşım URL'si ve 6 haneli PIN kodunu girin.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    OutlinedTextField(
                                        value = companionHost,
                                        onValueChange = { companionHost = it },
                                        label = { Text("Masaüstü URL (örn. http://192.168.1.42:49200/studio/companion)") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                    OutlinedTextField(
                                        value = companionPin,
                                        onValueChange = { companionPin = it },
                                        label = { Text("6 Haneli PIN") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                    VesselButton(
                                        enabled = !companionBusy && companionHost.isNotBlank() && companionPin.isNotBlank(),
                                        onClick = {
                                            companionBusy = true
                                            scope.launch {
                                                runCatching {
                                                    val imported = repo.fetchCompanionTvBlueprint(companionHost.trim(), companionPin.trim())
                                                    repo.notify("${imported.name} düzeni başarıyla içe aktarıldı!")
                                                }.onFailure { err ->
                                                    repo.notify(err.message ?: "TV eşleme başarısız")
                                                }
                                                companionBusy = false
                                            }
                                        },
                                    ) {
                                        Icon(Icons.Default.QrCode2, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(if (companionBusy) "Bağlanıyor..." else "Masaüstü Düzenini Al")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    editingWidget?.let { widget ->
        WidgetConfigDialog(
            placement = widget,
            onDismiss = { editingWidget = null },
            onSave = { nextCfg ->
                scope.launch {
                    repo.updateStudioWidgetConfig(isTv, widget.instanceId, nextCfg)
                    repo.notify("Widget ayarları kaydedildi")
                }
                editingWidget = null
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WidgetConfigDialog(
    placement: ScreenWidgetPlacement,
    onDismiss: () -> Unit,
    onSave: (JsonObject) -> Unit,
) {
    val curObj = (placement.config as? JsonObject) ?: buildJsonObject {}
    var heroButtons by remember(placement.instanceId) {
        val raw = curObj["buttons"]?.let { el ->
            runCatching { el.jsonArray.mapNotNull { it.jsonPrimitive.content } }.getOrNull()
        } ?: listOf("watch", "details", "trailer")
        mutableStateOf(raw)
    }
    var limitInt by remember(placement.instanceId) {
        mutableStateOf(curObj["limit"]?.jsonPrimitive?.intOrNull ?: 12)
    }
    var compactBool by remember(placement.instanceId) {
        mutableStateOf(curObj["compact"]?.jsonPrimitive?.booleanOrNull ?: false)
    }
    var randomSource by remember(placement.instanceId) {
        mutableStateOf(curObj["source"]?.jsonPrimitive?.content ?: "all")
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("${friendlyWidgetName(placement.widgetId)} Ayarları") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                when (placement.widgetId) {
                    "core.home.hero" -> {
                        Text("Hero Aksiyon Düğmeleri", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(
                                "watch" to "Hemen İzle",
                                "details" to "Detaylar",
                                "trailer" to "Fragman",
                            ).forEach { (id, label) ->
                                val selected = heroButtons.contains(id)
                                FilterChip(
                                    selected = selected,
                                    onClick = {
                                        heroButtons = if (selected && heroButtons.size > 1) {
                                            heroButtons.filterNot { it == id }
                                        } else if (!selected) {
                                            heroButtons + id
                                        } else heroButtons
                                    },
                                    label = { Text(label) },
                                )
                            }
                        }
                        Text("Hero Slayt Sayısı: $limitInt", style = MaterialTheme.typography.labelMedium)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(6, 10, 12, 18).forEach { v ->
                                FilterChip(
                                    selected = limitInt == v,
                                    onClick = { limitInt = v },
                                    label = { Text("$v") },
                                )
                            }
                        }
                    }

                    "core.home.continue_watching", "core.home.recent_iptv" -> {
                        Text("Gösterilecek Öğe Limiti: $limitInt", style = MaterialTheme.typography.labelLarge)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(6, 10, 16, 24).forEach { v ->
                                FilterChip(
                                    selected = limitInt == v,
                                    onClick = { limitInt = v },
                                    label = { Text("$v") },
                                )
                            }
                        }
                    }

                    "core.home.library_stats" -> {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text("Kompakt Görünüm", fontWeight = FontWeight.Medium)
                            Switch(checked = compactBool, onCheckedChange = { compactBool = it })
                        }
                    }

                    "core.home.quick_random" -> {
                        Text("Rastgele Seçim Kaynağı", style = MaterialTheme.typography.labelLarge)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(
                                "all" to "Tümü (Katalog + Kütüphane)",
                                "catalog" to "Yalnızca Katalog",
                                "library" to "Yalnızca Kütüphane",
                            ).forEach { (src, label) ->
                                FilterChip(
                                    selected = randomSource == src,
                                    onClick = { randomSource = src },
                                    label = { Text(label) },
                                )
                            }
                        }
                    }

                    else -> {
                        Text(
                            "Bu widget için görünürlük ve sıralamayı Studio listesinden değiştirebilirsiniz.",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }
        },
        confirmButton = {
            VesselButton(
                onClick = {
                    val next = buildJsonObject {
                        curObj.forEach { (k, v) -> put(k, v) }
                        when (placement.widgetId) {
                            "core.home.hero" -> {
                                put("buttons", JsonArray(heroButtons.map { JsonPrimitive(it) }))
                                put("limit", JsonPrimitive(limitInt))
                            }
                            "core.home.continue_watching", "core.home.recent_iptv" -> {
                                put("limit", JsonPrimitive(limitInt))
                            }
                            "core.home.library_stats" -> {
                                put("compact", JsonPrimitive(compactBool))
                            }
                            "core.home.quick_random" -> {
                                put("source", JsonPrimitive(randomSource))
                            }
                        }
                    }
                    onSave(next)
                },
            ) {
                Text("Kaydet")
            }
        },
        dismissButton = {
            VesselTextButton(onClick = onDismiss) {
                Text("İptal")
            }
        },
    )
}

private fun friendlyWidgetName(widgetId: String): String = when (widgetId) {
    "core.home.hero" -> "Hero Vitrini"
    "core.home.continue_watching" -> "Kaldığın Yerden Devam Et"
    "core.home.plugin_catalogs" -> "Eklenti Katalogları"
    "core.home.recent_iptv" -> "Son Canlı TV Kanalları"
    "core.home.library_stats" -> "Kütüphane İstatistikleri"
    "core.home.quick_random" -> "Rastgele İçerik Zarı"
    else -> widgetId
}

/**
 * Optional browser-style tab strip exclusively rendered on non-TV Tablets when enabled by user.
 */
@Composable
fun TabletWorkspaceTabBar(
    tabs: List<TabEntry>,
    activeTabId: String?,
    onSelectTab: (TabEntry) -> Unit,
    onAddTab: () -> Unit,
    onCloseTab: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalVesselPalette.current
    Surface(
        color = palette.bgSurface,
        border = BorderStroke(1.dp, palette.border.copy(alpha = 0.4f)),
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            tabs.forEach { tab ->
                val active = tab.id == activeTabId
                Surface(
                    shape = RoundedCornerShape(9.dp),
                    color = if (active) palette.accent.copy(alpha = 0.18f) else palette.bgElevated.copy(alpha = 0.5f),
                    border = BorderStroke(1.dp, if (active) palette.accent.copy(alpha = 0.65f) else palette.border.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .clip(RoundedCornerShape(9.dp))
                        .clickable { onSelectTab(tab) },
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            tab.title,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                            color = if (active) palette.accent else palette.textPrimary,
                        )
                        if (tabs.size > 1 && !tab.pinned) {
                            Icon(
                                Icons.Default.Close,
                                contentDescription = "Sekmeyi Kapat",
                                modifier = Modifier.size(14.dp).clickable { onCloseTab(tab.id) },
                            )
                        }
                    }
                }
            }
            VesselCompactIconButton(onClick = onAddTab, size = 28.dp) {
                Icon(Icons.Default.Add, contentDescription = "Yeni Sekme", modifier = Modifier.size(16.dp))
            }
        }
    }
}
