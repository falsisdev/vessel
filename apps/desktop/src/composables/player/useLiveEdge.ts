import type { Ref } from 'vue'
import type Hls from 'hls.js'
import { vesselApi } from '@/api/vessel'

/**
 * Seeks an active live stream (embedded libmpv, hls.js, or native HTML5 video)
 * to its real live edge without using hardcoded fake timestamps.
 */
export function seekLiveEdge(opts: {
  isEmbeddedMpv: boolean
  videoEl: HTMLVideoElement | null
  hlsInstance: Hls | null
  onNotify?: () => void
}): void {
  if (opts.isEmbeddedMpv) {
    void vesselApi.embeddedMpvSeekLiveEdge().catch(() => {})
    opts.onNotify?.()
    return
  }
  const el = opts.videoEl
  if (!el) return
  const livePos = (opts.hlsInstance as (Hls & { liveSyncPosition?: number | null }) | null)?.liveSyncPosition
  if (typeof livePos === 'number' && Number.isFinite(livePos) && livePos > 0) {
    el.currentTime = livePos
  } else if (el.seekable && el.seekable.length > 0) {
    const end = el.seekable.end(el.seekable.length - 1)
    if (Number.isFinite(end) && end > 0) {
      el.currentTime = Math.max(0, end - 0.8)
    }
  }
  opts.onNotify?.()
}

export function attachBeforeUnloadProgressGuard(persistFn: () => void | Promise<void>): () => void {
  const handler = (): void => {
    void persistFn()
  }
  window.addEventListener('beforeunload', handler)
  window.addEventListener('pagehide', handler)
  return () => {
    window.removeEventListener('beforeunload', handler)
    window.removeEventListener('pagehide', handler)
  }
}

export function clearOptionalTimer(timerRef: Ref<number | null>): void {
  if (timerRef.value !== null) {
    window.clearTimeout(timerRef.value)
    timerRef.value = null
  }
}
