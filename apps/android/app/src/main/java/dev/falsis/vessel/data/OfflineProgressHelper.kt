package dev.falsis.vessel.data

/**
 * Shared matching helpers between [StoredDownload] and [ContinueWatchingEntry] / playback completion.
 */
object OfflineProgressHelper {
    fun findMatchingDownload(
        downloads: List<StoredDownload>,
        entry: ContinueWatchingEntry,
    ): StoredDownload? {
        val completed = downloads.filter { it.status == "completed" }
        completed.firstOrNull { it.id == entry.progress.streamId }?.let { return it }
        return completed.firstOrNull { dl ->
            dl.pluginId == entry.progress.media.pluginId &&
                dl.nativeId == entry.progress.media.nativeId &&
                (entry.progress.season <= 0 ||
                    (dl.season == entry.progress.season && dl.episode == entry.progress.episode))
        }
    }

    fun findProgressForDownload(
        continueWatching: List<ContinueWatchingEntry>,
        dl: StoredDownload,
    ): ContinueWatchingEntry? {
        continueWatching.firstOrNull { it.progress.streamId == dl.id }?.let { return it }
        return continueWatching.firstOrNull { cw ->
            cw.progress.media.pluginId == dl.pluginId &&
                cw.progress.media.nativeId == dl.nativeId &&
                ((dl.season == null && dl.episode == null) ||
                    (cw.progress.season == dl.season && cw.progress.episode == dl.episode))
        }
    }

    fun downloadProgressPercent(
        continueWatching: List<ContinueWatchingEntry>,
        dl: StoredDownload,
    ): Int {
        val p = findProgressForDownload(continueWatching, dl)?.progress ?: return 0
        if (p.durationMs <= 0L) return 0
        return ((p.positionMs.toFloat() / p.durationMs.toFloat()) * 100f).toInt().coerceIn(0, 100)
    }

    fun isPlaybackCompleted(
        positionMs: Long,
        durationMs: Long,
        completionRemainingMinutes: Int = 2,
        watchedThresholdPercent: Int = 90,
    ): Boolean {
        if (durationMs <= 0L || positionMs <= 0L) return false
        val remainingMs = (durationMs - positionMs).coerceAtLeast(0L)
        val thresholdMs = completionRemainingMinutes.coerceAtLeast(0) * 60_000L
        if (thresholdMs > 0L && durationMs > thresholdMs && remainingMs <= thresholdMs) {
            return true
        }
        val pct = (positionMs.toDouble() / durationMs.toDouble()) * 100.0
        return pct >= watchedThresholdPercent
    }
}
