import type { PluginListEntry, StreamCandidate } from '@/types/vessel'

export const STREAM_FILTER_ALL = '__all__'
export const STREAM_FILTER_TORRENTS = '__torrents__'
export const STREAM_FILTER_OTHER = '__other__'

export interface StreamRepoFilterBadge {
  key: string
  label: string
  count: number
}

export interface IndexedStreamCandidate {
  stream: StreamCandidate
  index: number
}

export function isTorrentStream(cand: StreamCandidate): boolean {
  const kind = (cand.kind ?? '').trim().toLowerCase()
  const url = (cand.url ?? '').trim().toLowerCase()
  return kind === 'torrent' || Boolean(cand.torrent) || url.startsWith('magnet:')
}

function buildPluginRepoMap(plugins: PluginListEntry[]): Map<string, string> {
  const map = new Map<string, string>()
  for (const p of plugins) {
    const repo = p.repoId?.trim()
    if (repo) {
      map.set(p.manifest.id, repo)
    }
  }
  return map
}

export function classifyStreamFilterKey(
  cand: StreamCandidate,
  pluginRepoMap: Map<string, string>,
  fallbackPluginId?: string,
): string {
  if (isTorrentStream(cand)) {
    return STREAM_FILTER_TORRENTS
  }
  const pid = (cand.pluginId ?? fallbackPluginId ?? '').trim()
  const repoId = pid ? pluginRepoMap.get(pid) : undefined
  if (repoId) {
    return `repo:${repoId}`
  }
  return STREAM_FILTER_OTHER
}

export function buildStreamRepoBadges(
  streams: StreamCandidate[],
  plugins: PluginListEntry[],
  labels: { all: string; torrents: string; other: string },
  fallbackPluginId?: string,
): StreamRepoFilterBadge[] {
  if (!streams.length) return []

  const pluginRepoMap = buildPluginRepoMap(plugins)
  const repoOrder: string[] = []
  const repoCounts = new Map<string, number>()
  let otherCount = 0
  let torrentCount = 0

  for (const cand of streams) {
    const key = classifyStreamFilterKey(cand, pluginRepoMap, fallbackPluginId)
    if (key === STREAM_FILTER_TORRENTS) {
      torrentCount += 1
    } else if (key === STREAM_FILTER_OTHER) {
      otherCount += 1
    } else {
      const repoName = key.slice('repo:'.length)
      if (!repoCounts.has(repoName)) {
        repoOrder.push(repoName)
      }
      repoCounts.set(repoName, (repoCounts.get(repoName) ?? 0) + 1)
    }
  }

  const badges: StreamRepoFilterBadge[] = [
    { key: STREAM_FILTER_ALL, label: labels.all, count: streams.length },
  ]
  for (const repoName of repoOrder) {
    badges.push({
      key: `repo:${repoName}`,
      label: repoName,
      count: repoCounts.get(repoName) ?? 0,
    })
  }
  if (otherCount > 0) {
    badges.push({
      key: STREAM_FILTER_OTHER,
      label: labels.other,
      count: otherCount,
    })
  }
  if (torrentCount > 0) {
    badges.push({
      key: STREAM_FILTER_TORRENTS,
      label: labels.torrents,
      count: torrentCount,
    })
  }
  return badges
}

export function filterStreamsByRepoBadge(
  streams: StreamCandidate[],
  selectedKey: string,
  plugins: PluginListEntry[],
  fallbackPluginId?: string,
): IndexedStreamCandidate[] {
  if (!streams.length) return []
  const indexed = streams.map((stream, index) => ({ stream, index }))
  if (!selectedKey || selectedKey === STREAM_FILTER_ALL) {
    return indexed
  }
  const pluginRepoMap = buildPluginRepoMap(plugins)
  const filtered = indexed.filter(
    ({ stream }) => classifyStreamFilterKey(stream, pluginRepoMap, fallbackPluginId) === selectedKey,
  )
  return filtered
}
