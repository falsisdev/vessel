import type { HomeSection, MediaSummary, PluginListEntry } from '@/types/vessel'

export type DiscoverTypeFilter = 'all' | 'movie' | 'series' | 'anime'

export interface DiscoverItem {
  key: string
  pluginId: string
  pluginName: string
  summary: MediaSummary
}

export interface DiscoverCatalogMosaic {
  id: string
  pluginId: string
  pluginName: string
  sectionTitle: string
  previewPosters: string[]
  items: DiscoverItem[]
}

export interface DiscoverLayout {
  spotlights: DiscoverItem[]
  bentoItems: DiscoverItem[]
  top10: DiscoverItem[]
  mosaics: DiscoverCatalogMosaic[]
  roulettePool: DiscoverItem[]
}

export function matchesDiscoverType(summary: MediaSummary, filter: DiscoverTypeFilter): boolean {
  if (filter === 'movie') return summary.type === 'movie' && !summary.isAnime
  if (filter === 'series') return summary.type === 'series' && !summary.isAnime
  if (filter === 'anime') return Boolean(summary.isAnime)
  return summary.type !== 'live'
}

export function buildDiscoverLayout(
  plugins: PluginListEntry[],
  feeds: Record<string, HomeSection[]>,
  selectedPluginId: string | null,
  typeFilter: DiscoverTypeFilter,
): DiscoverLayout {
  const pluginNames = new Map<string, string>()
  for (const p of plugins) {
    pluginNames.set(p.manifest.id, p.manifest.name)
  }

  const activeIds = selectedPluginId
    ? [selectedPluginId]
    : plugins.filter((p) => p.enabled).map((p) => p.manifest.id)

  const uniqueMap = new Map<string, DiscoverItem>()
  const mosaics: DiscoverCatalogMosaic[] = []

  for (const pid of activeIds) {
    const sections = feeds[pid]
    if (!sections?.length) continue
    const pluginName = pluginNames.get(pid) ?? pid
    for (const section of sections) {
      const items: DiscoverItem[] = section.items
        .filter((s) => matchesDiscoverType(s, typeFilter))
        .map((summary) => ({
          key: `${pid}::${summary.nativeId}`,
          pluginId: pid,
          pluginName,
          summary,
        }))
      if (!items.length) continue

      for (const it of items) {
        if (!uniqueMap.has(it.key)) {
          uniqueMap.set(it.key, it)
        }
      }

      const previewPosters = Array.from(
        new Set(items.map((it) => it.summary.poster).filter((u): u is string => Boolean(u))),
      ).slice(0, 3)

      mosaics.push({
        id: `${pid}::${section.id}`,
        pluginId: pid,
        pluginName,
        sectionTitle: section.title,
        previewPosters,
        items,
      })
    }
  }

  const pool = Array.from(uniqueMap.values())
  const withPoster = pool.filter((it) => Boolean(it.summary.poster))
  const ratedDesc = [...(withPoster.length ? withPoster : pool)].sort(
    (a, b) => (b.summary.rating ?? 0) - (a.summary.rating ?? 0),
  )

  const spotlights = ratedDesc.slice(0, 5)
  const spotlightKeys = new Set(spotlights.map((s) => s.key))

  const bentoPool = withPoster.filter((it) => !spotlightKeys.has(it.key))
  const bentoItems = (bentoPool.length >= 5 ? bentoPool : withPoster).slice(0, 5)

  const nonSpotlightRated = ratedDesc.filter((it) => !spotlightKeys.has(it.key))
  const top10 = (nonSpotlightRated.length >= 10 ? nonSpotlightRated : ratedDesc).slice(0, 10)

  return {
    spotlights,
    bentoItems,
    top10,
    mosaics,
    roulettePool: pool,
  }
}
