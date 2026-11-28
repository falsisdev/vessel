package dev.falsis.vessel.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import dev.falsis.vessel.data.ScreenWidgetPlacement
import dev.falsis.vessel.data.TabEntry
import dev.falsis.vessel.data.ThemeColors
import dev.falsis.vessel.data.ThemeSpec
import dev.falsis.vessel.data.VesselRepository
import dev.falsis.vessel.data.WidgetCatalogEntry
import dev.falsis.vessel.ui.theme.LocalIsTvDevice
import dev.falsis.vessel.ui.theme.LocalVesselPalette
import kotlinx.coroutines.launch

/**
 * Interactive Visual Studio, Widget Store, Theme Studio & LAN Companion TV Sync dialog
 * optimized for both Touch (Phone/Tablet) and Android TV D-Pad (`OK -> Arrows -> OK` reorder).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StudioCenterDialog(
    repo: VesselRepository,
    onDismiss: () -> Unit,
) {
    val palette = LocalVesselPalette.current
    val isTv = LocalIsTvDevice.current
    val scope = rememberCoroutineScope()
    val studioState by repo.studioState.collectAsState()
    val catalog by repo.widgetCatalog.collectAsState()
    val activeTheme by repo.activeTheme.collectAsState()

    val activeProfile = remember(studioState) {
        studioState.profiles.firstOrNull { it.id == studioState.activeProfileId }
            ?: studioState.profiles.firstOrNull()
    }
    val currentWidgets = remember(activeProfile, isTv) {
        if (activeProfile == null) emptyList()
        else if (isTv) activeProfile.tvBlueprint.widgets else activeProfile.mobileBlueprint.widgets
    }

    var activeSection by remember { mutableStateOf("profiles") }
    var movingInstanceId by remember { mutableStateOf<String?>(null) }

    // Theme Studio state
    var themeName by remember { mutableStateOf("${activeTheme.name} (Özel)") }
    var accentHex by remember { mutableStateOf(activeTheme.colors.accent) }
    var secondaryHex by remember { mutableStateOf(activeTheme.colors.accentSecondary) }
    var bgBaseHex by remember { mutableStateOf(activeTheme.colors.bgBase) }
    var bgSurfaceHex by remember { mutableStateOf(activeTheme.colors.bgSurface) }
    var themeIsDark by remember { mutableStateOf(activeTheme.isDark) }

    // Companion LAN TV sync state
    var companionHost by remember { mutableStateOf("") }
    var companionPin by remember { mutableStateOf("") }
    var companionBusy by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = Modifier.fillMaxWidth(if (isTv) 0.86f else 0.94f),
        containerColor = palette.bgSurface,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Vessel Studio", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                VesselOutlinedButton(height = 32.dp, onClick = onDismiss) {
                    Text("Kapat", style = MaterialTheme.typography.labelSmall)
                }
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().heightIn(max = 480.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    listOf(
                        "profiles" to "Profiller & Düzen",
                        "store" to "Widget Store",
                        "theme" to "Tema Stüdyosu",
                        "tv_sync" to "Masaüstünden Aktar (PIN)",
                    ).forEach { (id, label) ->
                        VesselFilterChip(
                            selected = activeSection == id,
                            onClick = { activeSection = id },
                            label = label,
                        )
                    }
                }

                when (activeSection) {
                    "profiles" -> {
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            item {
                                Text(
                                    "Aktif Çalışma Alanı Profili",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Spacer(Modifier.size(6.dp))
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    studioState.profiles.forEach { prof ->
                                        VesselFilterChip(
                                            selected = prof.id == studioState.activeProfileId,
                                            onClick = { scope.launch { repo.activateWorkspaceProfile(prof.id) } },
                                            label = prof.name,
                                        )
                                    }
                                }
                            }

                            item {
                                Text(
                                    if (isTv) {
                                        "TV D-Pad Sıralama Modu: Yukarı / Aşağı veya Gizle ile ekran düzenini ayarla"
                                    } else {
                                        "Ana Sayfa & Ekran Widget Sıralaması"
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = palette.textMuted,
                                )
                            }

                            itemsIndexed(currentWidgets, key = { _, w -> w.instanceId }) { idx, w ->
                                val isMoving = movingInstanceId == w.instanceId
                                val title = w.titleOverride
                                    ?: catalog.firstOrNull { it.widgetId == w.widgetId }?.title
                                    ?: w.widgetId
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (isMoving) palette.accent.copy(alpha = 0.22f) else palette.bgElevated,
                                    border = BorderStroke(
                                        1.dp,
                                        if (isMoving) palette.accent else palette.border.copy(alpha = 0.45f),
                                    ),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(title, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
                                            Text(
                                                "${w.screen} · ${w.colSpan}c" + if (isMoving) " · TAŞINIYOR" else "",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (isMoving) palette.accent else palette.textMuted,
                                            )
                                        }
                                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                                            VesselCompactIconButton(
                                                onClick = { movingInstanceId = if (isMoving) null else w.instanceId },
                                                size = 30.dp,
                                            ) {
                                                Icon(
                                                    Icons.Default.SwapVert,
                                                    contentDescription = "Taşı",
                                                    tint = if (isMoving) palette.accent else palette.textPrimary,
                                                    modifier = Modifier.size(16.dp),
                                                )
                                            }
                                            VesselCompactIconButton(
                                                onClick = {
                                                    if (idx > 0) {
                                                        scope.launch { repo.moveStudioWidget(isTv, idx, idx - 1) }
                                                    }
                                                },
                                                size = 30.dp,
                                            ) {
                                                Icon(Icons.Default.ArrowUpward, contentDescription = "Yukarı", modifier = Modifier.size(16.dp))
                                            }
                                            VesselCompactIconButton(
                                                onClick = {
                                                    if (idx + 1 < currentWidgets.size) {
                                                        scope.launch { repo.moveStudioWidget(isTv, idx, idx + 1) }
                                                    }
                                                },
                                                size = 30.dp,
                                            ) {
                                                Icon(Icons.Default.ArrowDownward, contentDescription = "Aşağı", modifier = Modifier.size(16.dp))
                                            }
                                            VesselCompactIconButton(
                                                onClick = {
                                                    scope.launch { repo.toggleStudioWidgetVisibility(isTv, w.instanceId) }
                                                },
                                                size = 30.dp,
                                            ) {
                                                Icon(
                                                    if (w.visible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                                    contentDescription = "Görünürlük",
                                                    tint = if (w.visible) palette.accent else palette.textMuted,
                                                    modifier = Modifier.size(16.dp),
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    "store" -> {
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            itemsIndexed(catalog, key = { _, item -> item.widgetId }) { _, entry: WidgetCatalogEntry ->
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = palette.bgElevated,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                            Text(entry.title, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
                                            Text(entry.description, style = MaterialTheme.typography.labelSmall, color = palette.textMuted)
                                            Text(
                                                if (entry.pluginId != null) "Eklenti: ${entry.pluginId}" else "Yerleşik Blok",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = palette.accent,
                                            )
                                        }
                                        VesselButton(
                                            height = 34.dp,
                                            contentPadding = PaddingValues(horizontal = 10.dp),
                                            onClick = {
                                                scope.launch {
                                                    repo.addStudioWidget(isTv, entry)
                                                    repo.notify("${entry.title} eklendi")
                                                }
                                            },
                                        ) {
                                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(15.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Ekle", style = MaterialTheme.typography.labelSmall)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    "theme" -> {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            VesselOutlinedTextField(
                                value = themeName,
                                onValueChange = { themeName = it },
                                label = { Text("Tema Adı") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                VesselOutlinedTextField(
                                    value = accentHex,
                                    onValueChange = { accentHex = it },
                                    label = { Text("Ana Vurgu (Hex)") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f),
                                )
                                VesselOutlinedTextField(
                                    value = secondaryHex,
                                    onValueChange = { secondaryHex = it },
                                    label = { Text("İkincil (Hex)") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                VesselOutlinedTextField(
                                    value = bgBaseHex,
                                    onValueChange = { bgBaseHex = it },
                                    label = { Text("Arka Plan (Hex)") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f),
                                )
                                VesselOutlinedTextField(
                                    value = bgSurfaceHex,
                                    onValueChange = { bgSurfaceHex = it },
                                    label = { Text("Yüzey (Hex)") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text("Karanlık Tema", style = MaterialTheme.typography.bodySmall)
                                Switch(checked = themeIsDark, onCheckedChange = { themeIsDark = it })
                            }
                            VesselButton(
                                modifier = Modifier.fillMaxWidth(),
                                onClick = {
                                    val cleanId = themeName.trim().lowercase().replace(Regex("[^a-z0-9-]+"), "-").ifBlank { "custom-${System.currentTimeMillis()}" }
                                    val spec = ThemeSpec(
                                        id = cleanId,
                                        name = themeName.trim().ifBlank { "Özel Tema" },
                                        author = "Vessel Studio",
                                        isDark = themeIsDark,
                                        colors = ThemeColors(
                                            bgBase = bgBaseHex.trim(),
                                            bgSurface = bgSurfaceHex.trim(),
                                            bgElevated = activeTheme.colors.bgElevated,
                                            textPrimary = activeTheme.colors.textPrimary,
                                            textMuted = activeTheme.colors.textMuted,
                                            accent = accentHex.trim(),
                                            accentSecondary = secondaryHex.trim(),
                                            border = activeTheme.colors.border,
                                        ),
                                    )
                                    scope.launch {
                                        repo.saveUserTheme(spec)
                                        repo.notify("Tema kaydedildi ve uygulandı")
                                    }
                                },
                            ) {
                                Icon(Icons.Default.Palette, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Temayı Kaydet & Uygula")
                            }
                        }
                    }

                    "tv_sync" -> {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                "Masaüstü Vessel Studio -> Profiller & Kestirmeler bölümünden başlattığın 180sn LAN PIN sunucusunun adresini ve PIN kodunu gir:",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textMuted,
                            )
                            VesselOutlinedTextField(
                                value = companionHost,
                                onValueChange = { companionHost = it },
                                label = { Text("Sunucu Adresi (ör. http://192.168.1.42:54321)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            VesselOutlinedTextField(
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
        },
        confirmButton = {},
    )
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
