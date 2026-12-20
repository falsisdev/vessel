package dev.falsis.vessel.data

/**
 * Pure, zero-IO layout engine that turns existing SWR `homeFeed()` sections into
 * editorial Discover blocks (Spotlight, Bento Grid, Top 10, Catalog Mosaics, Roulette Pool).
 */
data class DiscoverItem(
    val pluginId: String,
    val pluginName: String,
    val summary: MediaSummary,
) {
    val key: String get() = "$pluginId::${summary.nativeId}"
}

data class DiscoverCatalogMosaic(
    val id: String,
    val pluginId: String,
    val pluginName: String,
    val sectionTitle: String,
    val previewPosters: List<String>,
    val items: List<DiscoverItem>,
)

data class DiscoverLayout(
    val spotlights: List<DiscoverItem>,
    val bentoItems: List<DiscoverItem>,
    val top10: List<DiscoverItem>,
    val mosaics: List<DiscoverCatalogMosaic>,
    val roulettePool: List<DiscoverItem>,
)

object DiscoverLayoutEngine {
    fun matchesTypeFilter(item: MediaSummary, typeFilter: String): Boolean = when (typeFilter) {
        "movie" -> item.type == "movie" && !item.isAnime
        "series" -> item.type == "series" && !item.isAnime
        "anime" -> item.isAnime
        else -> item.type != "live"
    }

    fun build(
        plugins: List<PluginListEntry>,
        feeds: Map<String, List<HomeSection>>,
        selectedPluginId: String?,
        typeFilter: String,
    ): DiscoverLayout {
        val pluginNames = plugins.associate { it.manifest.id to it.manifest.name }
        val activeIds = if (!selectedPluginId.isNullOrBlank()) {
            listOf(selectedPluginId)
        } else {
            plugins.filter { it.enabled }.map { it.manifest.id }
        }

        val allUnique = LinkedHashMap<String, DiscoverItem>()
        val mosaics = mutableListOf<DiscoverCatalogMosaic>()

        for (pid in activeIds) {
            val sections = feeds[pid] ?: continue
            val pName = pluginNames[pid] ?: pid
            for (section in sections) {
                val filteredItems = section.items
                    .filter { matchesTypeFilter(it, typeFilter) }
                    .map { DiscoverItem(pluginId = pid, pluginName = pName, summary = it) }
                if (filteredItems.isEmpty()) continue

                for (entry in filteredItems) {
                    if (entry.key !in allUnique) {
                        allUnique[entry.key] = entry
                    }
                }

                val posters = filteredItems
                    .mapNotNull { it.summary.poster?.takeIf { url -> url.isNotBlank() } }
                    .distinct()
                    .take(3)
                mosaics += DiscoverCatalogMosaic(
                    id = "$pid::${section.id}",
                    pluginId = pid,
                    pluginName = pName,
                    sectionTitle = section.title,
                    previewPosters = posters,
                    items = filteredItems,
                )
            }
        }

        val pool = allUnique.values.toList()
        val withPoster = pool.filter { !it.summary.poster.isNullOrBlank() }
        val ratedDesc = withPoster.sortedByDescending { it.summary.rating ?: 0f }

        val spotlights = (if (ratedDesc.isNotEmpty()) ratedDesc else pool).take(5)
        val spotlightKeys = spotlights.map { it.key }.toSet()

        val bentoPool = pool.filter { it.key !in spotlightKeys && !it.summary.poster.isNullOrBlank() }
        val bentoItems = (if (bentoPool.size >= 5) bentoPool else withPoster).take(5)

        val nonSpotlightRated = ratedDesc.filter { it.key !in spotlightKeys }
        val top10 = (if (nonSpotlightRated.size >= 10) nonSpotlightRated else if (ratedDesc.isNotEmpty()) ratedDesc else pool).take(10)

        return DiscoverLayout(
            spotlights = spotlights,
            bentoItems = bentoItems,
            top10 = top10,
            mosaics = mosaics,
            roulettePool = pool,
        )
    }
}
