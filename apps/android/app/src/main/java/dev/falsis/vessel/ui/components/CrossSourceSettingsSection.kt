package dev.falsis.vessel.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.falsis.vessel.data.CrossSourcePreferences
import dev.falsis.vessel.data.PluginListEntry
import dev.falsis.vessel.data.VesselRepository
import dev.falsis.vessel.ui.i18n.VesselI18n
import dev.falsis.vessel.ui.theme.LocalVesselPalette
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CrossSourceSettingsSection(repo: VesselRepository) {
    val palette = LocalVesselPalette.current
    val prefs by repo.uiPreferences.collectAsState()
    val cross = prefs.crossSource
    val scope = rememberSafeCoroutineScope(repo)
    var plugins by remember { mutableStateOf<List<PluginListEntry>>(emptyList()) }

    LaunchedEffect(Unit) {
        plugins = runCatching { repo.listPlugins() }.getOrDefault(emptyList())
    }

    fun updateCross(transform: (CrossSourcePreferences) -> CrossSourcePreferences) {
        scope.launch {
            runCatching {
                repo.saveUiPreferences(prefs.copy(crossSource = transform(cross)))
            }
        }
    }

    val configurable = remember(plugins) {
        plugins.filter { p ->
            val id = p.manifest.id
            id != "titles-container" &&
                id != "subtitles-container" &&
                p.manifest.capabilities.any { it == "vod" || it == "search" || it == "stream" }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = palette.bgSurface,
            border = BorderStroke(1.dp, palette.border.copy(alpha = 0.4f)),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                        Text(
                            VesselI18n.tr("settings.cross_source_enabled"),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            VesselI18n.tr("settings.cross_source_enabled_desc"),
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textMuted,
                        )
                    }
                    Switch(
                        checked = cross.enabled,
                        onCheckedChange = { v -> updateCross { it.copy(enabled = v) } },
                    )
                }

                HorizontalDivider(color = palette.border.copy(alpha = 0.3f))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                        Text(
                            VesselI18n.tr("settings.cross_source_prematch"),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            VesselI18n.tr("settings.cross_source_prematch_desc"),
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textMuted,
                        )
                    }
                    Switch(
                        checked = cross.preMatchOnDetails,
                        enabled = cross.enabled,
                        onCheckedChange = { v -> updateCross { it.copy(preMatchOnDetails = v) } },
                    )
                }

                HorizontalDivider(color = palette.border.copy(alpha = 0.3f))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                        Text(
                            VesselI18n.tr("settings.cross_source_pin_titles"),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            VesselI18n.tr("settings.cross_source_pin_titles_desc"),
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textMuted,
                        )
                    }
                    Switch(
                        checked = cross.pinTitlesContainerFirst,
                        onCheckedChange = { v -> updateCross { it.copy(pinTitlesContainerFirst = v) } },
                    )
                }
            }
        }

        if (configurable.isNotEmpty()) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = palette.bgSurface,
                border = BorderStroke(1.dp, palette.border.copy(alpha = 0.4f)),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        VesselI18n.tr("settings.cross_source_plugins_title"),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        VesselI18n.tr("settings.cross_source_plugins_desc"),
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textMuted,
                    )

                    val modeOptions = listOf(
                        "default" to VesselI18n.tr("settings.cross_source_mode_default"),
                        "merge" to VesselI18n.tr("settings.cross_source_mode_merge"),
                        "standalone" to VesselI18n.tr("settings.cross_source_mode_standalone"),
                        "exclude" to VesselI18n.tr("settings.cross_source_mode_exclude"),
                    )

                    configurable.forEachIndexed { idx, plugin ->
                        if (idx > 0) HorizontalDivider(color = palette.border.copy(alpha = 0.25f))
                        val pid = plugin.manifest.id
                        val isAutoOn = pid !in cross.disabledPluginIds
                        val curMode = cross.pluginOverrides[pid] ?: "default"

                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                    Text(
                                        plugin.manifest.name,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        pid,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.textMuted,
                                    )
                                }
                                Switch(
                                    checked = isAutoOn,
                                    enabled = cross.enabled,
                                    onCheckedChange = { enabled ->
                                        updateCross { cur ->
                                            val next = if (enabled) cur.disabledPluginIds - pid
                                            else (cur.disabledPluginIds + pid).distinct()
                                            cur.copy(disabledPluginIds = next)
                                        }
                                    },
                                )
                            }
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                modeOptions.forEach { (modeKey, label) ->
                                    VesselFilterChip(
                                        selected = curMode == modeKey,
                                        onClick = {
                                            updateCross { cur ->
                                                val nextOverrides = cur.pluginOverrides.toMutableMap()
                                                if (modeKey == "default") nextOverrides.remove(pid)
                                                else nextOverrides[pid] = modeKey
                                                cur.copy(pluginOverrides = nextOverrides)
                                            }
                                        },
                                        label = label,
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
