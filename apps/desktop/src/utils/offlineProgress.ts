import type { ContinueWatchingEntry, StoredDownload } from '@/types/vessel'

/**
 * Finds the best matching completed offline download for a Continue Watching entry.
 */
export function findMatchingOfflineDownload(
  downloads: readonly StoredDownload[],
  entry: ContinueWatchingEntry,
): StoredDownload | undefined {
  const byStreamId = downloads.find((dl) => dl.status === 'completed' && dl.id === entry.streamId)
  if (byStreamId) return byStreamId
  const sameMedia = downloads.filter(
    (dl) =>
      dl.status === 'completed' &&
      dl.pluginId === entry.media.pluginId &&
      dl.nativeId === entry.media.nativeId,
  )
  if (!sameMedia.length) return undefined
  if (entry.mediaType === 'movie') return sameMedia[0]
  return sameMedia.find((dl) => dl.season === entry.season && dl.episode === entry.episode)
}

/**
 * Finds the best matching Continue Watching progress entry for an offline download.
 */
export function findProgressForOfflineDownload(
  continueWatching: readonly ContinueWatchingEntry[],
  dl: StoredDownload,
): ContinueWatchingEntry | undefined {
  const byStreamId = continueWatching.find((e) => e.streamId === dl.id)
  if (byStreamId) return byStreamId
  const sameMedia = continueWatching.filter(
    (e) => e.media.pluginId === dl.pluginId && e.media.nativeId === dl.nativeId,
  )
  if (!sameMedia.length) return undefined
  if (dl.season === undefined && dl.episode === undefined) return sameMedia[0]
  return sameMedia.find((e) => e.season === dl.season && e.episode === dl.episode)
}

/**
 * Returns watch completion percentage (0..100) for a given offline download.
 */
export function offlineDownloadPercent(
  continueWatching: readonly ContinueWatchingEntry[],
  dl: StoredDownload,
): number {
  const prog = findProgressForOfflineDownload(continueWatching, dl)
  if (!prog || prog.durationMs <= 0) return 0
  return Math.min(100, Math.max(0, Math.round((prog.positionMs / prog.durationMs) * 100)))
}

/**
 * Evaluates whether playback has reached the user's completion threshold.
 * Respects explicit `completionMode` ('percent' | 'remaining_minutes') without cross-overriding.
 */
export function isPlaybackCompleted(
  positionMs: number,
  durationMs: number,
  completionRemainingMinutes = 2,
  watchedThresholdPercent = 90,
  completionMode: 'percent' | 'remaining_minutes' = 'percent',
): boolean {
  if (durationMs <= 0 || positionMs <= 0) return false
  if (completionMode === 'remaining_minutes' && completionRemainingMinutes > 0) {
    const remainingMs = Math.max(0, durationMs - positionMs)
    const thresholdMs = Math.max(1, completionRemainingMinutes) * 60_000
    return durationMs > thresholdMs && remainingMs <= thresholdMs
  }
  const pct = (positionMs / durationMs) * 100
  const clampedPct = Math.min(100, Math.max(50, watchedThresholdPercent))
  return pct >= clampedPct
}
