package dev.falsis.vessel.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.falsis.vessel.data.TabEntry
import dev.falsis.vessel.ui.theme.LocalVesselPalette

/**
 * Optional browser-style tab strip exclusively rendered on non-TV Tablets when enabled by user.
 * Vessel Studio was removed on Android; Top Bar, Appearance & Theme, and TV settings now live in SettingsScreen.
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
