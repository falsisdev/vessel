import { shallowRef } from 'vue'
import { isTauriRuntime, vesselApi } from '@/api/vessel'

const YOUTUBE_ID_REGEX =
  /(?:youtube(?:-nocookie)?\.com\/(?:watch\?(?:.*&)?v=|embed\/|shorts\/|live\/)|youtu\.be\/)([A-Za-z0-9_-]{6,20})/i

const cachedProxyBaseUrl = shallowRef<string>('')
let proxyLoadPromise: Promise<string> | null = null

export async function loadTrailerProxyBase(): Promise<string> {
  if (cachedProxyBaseUrl.value) return cachedProxyBaseUrl.value
  if (!isTauriRuntime()) return ''
  if (proxyLoadPromise) return proxyLoadPromise
  proxyLoadPromise = vesselApi
    .getEngineInfo()
    .then((info) => {
      cachedProxyBaseUrl.value = info.proxyBaseUrl.replace(/\/+$/, '')
      return cachedProxyBaseUrl.value
    })
    .catch(() => '')
  return proxyLoadPromise
}

export function useTrailerProxyBase() {
  return cachedProxyBaseUrl
}

export function extractYouTubeVideoId(url?: string | null): string | null {
  const raw = url?.trim()
  if (!raw) return null
  return YOUTUBE_ID_REGEX.exec(raw)?.[1] ?? null
}

export function youtubeAmbientEmbedUrl(
  videoId: string,
  proxyBaseUrl?: string,
  options?: { muted?: boolean; controls?: boolean },
): string {
  const id = encodeURIComponent(videoId)
  const muted = options?.muted === false ? 0 : 1
  const controls = options?.controls ? 1 : 0
  if (proxyBaseUrl) {
    return `${proxyBaseUrl.replace(/\/+$/, '')}/trailer/${id}?muted=${muted}&controls=${controls}`
  }
  return `https://www.youtube-nocookie.com/embed/${id}?autoplay=1&mute=${muted}&controls=${controls}&disablekb=${controls ? 0 : 1}&fs=${controls}&loop=1&playlist=${id}&modestbranding=1&playsinline=1&rel=0&iv_load_policy=3`
}
