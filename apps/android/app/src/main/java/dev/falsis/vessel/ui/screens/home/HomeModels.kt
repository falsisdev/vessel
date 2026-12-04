package dev.falsis.vessel.ui.screens

import dev.falsis.vessel.data.HomeSection
import dev.falsis.vessel.data.HomeShelfResult
import dev.falsis.vessel.data.MediaDetail
import dev.falsis.vessel.data.MediaSummary
import dev.falsis.vessel.data.PluginListEntry
import dev.falsis.vessel.data.Episode
import dev.falsis.vessel.data.StreamResult

internal data class SpotlightHeroItem(
    val summary: MediaSummary,
    val pluginId: String,
    val pluginName: String,
)

internal data class HeroSourcePromptState(
    val pluginId: String,
    val nativeId: String,
    val detail: MediaDetail,
    val episode: Episode,
    val streamResult: StreamResult,
    val resumePosMs: Long,
)

internal data class HomeCatalogRow(
    val key: String,
    val pluginId: String,
    val pluginName: String,
    val section: HomeSection,
)

internal fun catalogSectionKey(pluginId: String, sectionId: String): String = "$pluginId::$sectionId"

internal fun buildOrderedCatalogRows(
    shelves: List<HomeShelfResult>,
    allowedPluginOrder: List<String>,
    livePluginIds: Set<String>,
    catalogOrder: List<String>,
    hiddenSections: List<String>,
    includeHidden: Boolean = false,
): List<HomeCatalogRow> {
    val allowed = allowedPluginOrder.toSet()
    val hidden = hiddenSections.toSet()
    val orderRank = HashMap<String, Int>(catalogOrder.size)
    catalogOrder.forEachIndexed { i, k -> orderRank[k] = i }
    val pluginRank = HashMap<String, Int>(allowedPluginOrder.size)
    allowedPluginOrder.forEachIndexed { i, pid -> pluginRank[pid] = i }

    val rows = mutableListOf<Pair<HomeCatalogRow, Pair<Int, Int>>>()
    shelves
        .filter { it.pluginId in allowed && it.pluginId !in livePluginIds }
        .forEach { shelf ->
            val pRank = pluginRank[shelf.pluginId] ?: 9999
            shelf.sections.forEachIndexed { secIdx, sec ->
                val filteredItems = sec.items.filterNot { it.type == "live" }
                if (filteredItems.isEmpty()) return@forEachIndexed
                val cKey = catalogSectionKey(shelf.pluginId, sec.id)
                if (!includeHidden && (cKey in hidden || sec.id in hidden)) return@forEachIndexed
                val row = HomeCatalogRow(
                    key = cKey,
                    pluginId = shelf.pluginId,
                    pluginName = shelf.pluginName,
                    section = sec.copy(items = filteredItems),
                )
                val explicitRank = orderRank[cKey] ?: Int.MAX_VALUE
                rows.add(row to (explicitRank to (pRank * 1000 + secIdx)))
            }
        }
    return rows
        .sortedWith(compareBy<Pair<HomeCatalogRow, Pair<Int, Int>>> { it.second.first }.thenBy { it.second.second })
        .map { it.first }
}

internal fun pickDefaultStarterPlugins(homeEligible: List<PluginListEntry>): List<String> {
    // Same smart curated <= 5 VOD/anime starter selection as Desktop HomeView.vue
    val preferred = listOf("anizium", "diziwatch", "yabancidizi", "animecix", "seicode")
    val vodIds = homeEligible.map { it.manifest.id }.toSet()
    val picked = mutableListOf<String>()
    for (id in preferred) {
        if (id in vodIds && picked.size < 5) picked += id
    }
    for (p in homeEligible) {
        if (p.manifest.id !in picked && picked.size < 5) picked += p.manifest.id
    }
    return picked
}
