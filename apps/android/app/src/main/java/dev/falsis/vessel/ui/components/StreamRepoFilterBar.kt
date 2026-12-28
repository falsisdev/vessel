package dev.falsis.vessel.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.falsis.vessel.data.PluginListEntry
import dev.falsis.vessel.data.StreamCandidate
import dev.falsis.vessel.ui.i18n.VesselI18n
import dev.falsis.vessel.ui.theme.LocalVesselPalette

const val STREAM_FILTER_ALL = "__all__"
const val STREAM_FILTER_TORRENTS = "__torrents__"
const val STREAM_FILTER_OTHER = "__other__"

data class StreamRepoFilterBadge(
    val key: String,
    val label: String,
    val count: Int,
)

data class IndexedStreamCandidate(
    val stream: StreamCandidate,
    val originalIndex: Int,
)

fun isTorrentStreamCandidate(cand: StreamCandidate): Boolean =
    cand.kind.equals("torrent", ignoreCase = true) ||
        cand.torrent != null ||
        cand.url.trim().startsWith("magnet:", ignoreCase = true)

private fun buildPluginRepoMap(plugins: List<PluginListEntry>): Map<String, String> {
    val map = LinkedHashMap<String, String>(plugins.size)
    for (p in plugins) {
        val repo = p.repoId?.trim().orEmpty()
        if (repo.isNotEmpty()) {
            map[p.manifest.id] = repo
        }
    }
    return map
}

fun classifyStreamFilterKey(
    cand: StreamCandidate,
    pluginRepoMap: Map<String, String>,
    fallbackPluginId: String? = null,
): String {
    if (isTorrentStreamCandidate(cand)) {
        return STREAM_FILTER_TORRENTS
    }
    val pid = (cand.pluginId ?: fallbackPluginId).orEmpty().trim()
    val repoId = if (pid.isNotEmpty()) pluginRepoMap[pid] else null
    if (!repoId.isNullOrEmpty()) {
        return "repo:$repoId"
    }
    return STREAM_FILTER_OTHER
}

fun buildStreamRepoBadges(
    streams: List<StreamCandidate>,
    plugins: List<PluginListEntry>,
    fallbackPluginId: String? = null,
): List<StreamRepoFilterBadge> {
    if (streams.isEmpty()) return emptyList()

    val pluginRepoMap = buildPluginRepoMap(plugins)
    val repoOrder = ArrayList<String>()
    val repoCounts = LinkedHashMap<String, Int>()
    var otherCount = 0
    var torrentCount = 0

    for (cand in streams) {
        val key = classifyStreamFilterKey(cand, pluginRepoMap, fallbackPluginId)
        when (key) {
            STREAM_FILTER_TORRENTS -> torrentCount += 1
            STREAM_FILTER_OTHER -> otherCount += 1
            else -> {
                val repoName = key.removePrefix("repo:")
                if (!repoCounts.containsKey(repoName)) {
                    repoOrder.add(repoName)
                }
                repoCounts[repoName] = (repoCounts[repoName] ?: 0) + 1
            }
        }
    }

    val badges = ArrayList<StreamRepoFilterBadge>(repoOrder.size + 3)
    badges.add(
        StreamRepoFilterBadge(
            key = STREAM_FILTER_ALL,
            label = VesselI18n.tr("details.filter_all", "All"),
            count = streams.size,
        ),
    )
    for (repoName in repoOrder) {
        badges.add(
            StreamRepoFilterBadge(
                key = "repo:$repoName",
                label = repoName,
                count = repoCounts[repoName] ?: 0,
            ),
        )
    }
    if (otherCount > 0) {
        badges.add(
            StreamRepoFilterBadge(
                key = STREAM_FILTER_OTHER,
                label = VesselI18n.tr("details.filter_other", "Other"),
                count = otherCount,
            ),
        )
    }
    if (torrentCount > 0) {
        badges.add(
            StreamRepoFilterBadge(
                key = STREAM_FILTER_TORRENTS,
                label = VesselI18n.tr("details.filter_torrents", "Torrents"),
                count = torrentCount,
            ),
        )
    }
    return badges
}

fun filterStreamsByRepoBadge(
    streams: List<StreamCandidate>,
    selectedKey: String,
    plugins: List<PluginListEntry>,
    fallbackPluginId: String? = null,
): List<IndexedStreamCandidate> {
    if (streams.isEmpty()) return emptyList()
    val indexed = streams.mapIndexed { idx, s -> IndexedStreamCandidate(s, idx) }
    if (selectedKey.isBlank() || selectedKey == STREAM_FILTER_ALL) {
        return indexed
    }
    val pluginRepoMap = buildPluginRepoMap(plugins)
    return indexed.filter { classifyStreamFilterKey(it.stream, pluginRepoMap, fallbackPluginId) == selectedKey }
}

@Composable
fun StreamRepoFilterBar(
    badges: List<StreamRepoFilterBadge>,
    selectedKey: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    darkHudStyle: Boolean = false,
    firstBadgeFocus: SafeFocusRequester? = null,
    upTarget: SafeFocusRequester? = null,
    downTarget: SafeFocusRequester? = null,
    onBadgeFocused: (() -> Unit)? = null,
) {
    if (badges.isEmpty()) return
    val palette = LocalVesselPalette.current
    val effectiveKey = if (badges.any { it.key == selectedKey }) selectedKey else STREAM_FILTER_ALL

    Row(
        modifier = modifier
            .fillMaxWidth()
            .focusGroup()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        badges.forEachIndexed { index, badge ->
            val selected = badge.key == effectiveKey
            val bgColor = when {
                selected -> palette.accent
                darkHudStyle -> Color(0x22FFFFFF)
                else -> palette.bgElevated
            }
            val borderColor = when {
                selected -> palette.accent
                darkHudStyle -> Color(0x33FFFFFF)
                else -> palette.border
            }
            val contentColor = when {
                selected -> Color.White
                darkHudStyle -> Color(0xE6FFFFFF)
                else -> palette.textPrimary
            }
            val countColor = when {
                selected -> Color(0xE6FFFFFF)
                darkHudStyle -> Color(0xAAFFFFFF)
                else -> palette.textMuted
            }
            val shape = RoundedCornerShape(999.dp)
            Surface(
                shape = shape,
                color = bgColor,
                border = BorderStroke(1.dp, borderColor),
                modifier = Modifier
                    .clip(shape)
                    .then(if (index == 0 && firstBadgeFocus != null) Modifier.safeFocusRequester(firstBadgeFocus) else Modifier)
                    .vesselFocusBorder(shape)
                    .onFocusChanged { if (it.isFocused) onBadgeFocused?.invoke() }
                    .focusProperties {
                        if (index == 0) left = FocusRequester.Cancel
                        if (index == badges.lastIndex) right = FocusRequester.Cancel
                        if (upTarget != null) up = upTarget.orDefault()
                        if (downTarget != null) down = downTarget.orDefault()
                    }
                    .clickable { onSelect(badge.key) },
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = badge.label,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                        color = contentColor,
                        maxLines = 1,
                    )
                    Text(
                        text = badge.count.toString(),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Medium,
                        color = countColor,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}
