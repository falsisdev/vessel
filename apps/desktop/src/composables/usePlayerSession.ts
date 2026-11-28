import { ref, shallowRef } from 'vue'
import type { Episode, MediaDetail, SkipSegment, StreamCandidate, SubtitleTrack } from '@/types/vessel'

export interface PlayerSession {
  pluginId: string
  nativeId: string
  detail: MediaDetail
  episode: Episode
  streams: StreamCandidate[]
  subtitles: SubtitleTrack[]
  skipSegments?: SkipSegment[]
  activeStreamIndex: number
  startPositionMs?: number
  channelStreams?: Record<string, StreamCandidate>
}

const activeSession = ref<PlayerSession | null>(null)
const activePlayableUrl = shallowRef<string>('')
const activePlaybackPositionMs = shallowRef<number>(0)

export function usePlayerSession() {
  function setSession(session: PlayerSession): void {
    activeSession.value = session
    activePlayableUrl.value = ''
    activePlaybackPositionMs.value = session.startPositionMs ?? 0
  }

  function updateEpisodeSession(
    episode: Episode,
    streams: StreamCandidate[],
    subtitles: SubtitleTrack[],
    activeStreamIndex = 0,
    skipSegments?: SkipSegment[],
  ): void {
    if (!activeSession.value) return
    activeSession.value = {
      ...activeSession.value,
      episode,
      streams,
      subtitles,
      skipSegments,
      activeStreamIndex,
      startPositionMs: 0,
    }
    activePlayableUrl.value = ''
    activePlaybackPositionMs.value = 0
  }

  function setActiveStreamIndex(index: number): void {
    if (!activeSession.value) return
    activeSession.value = {
      ...activeSession.value,
      activeStreamIndex: index,
    }
  }

  function clearSession(): void {
    activeSession.value = null
    activePlayableUrl.value = ''
    activePlaybackPositionMs.value = 0
  }

  return {
    activeSession,
    activePlayableUrl,
    activePlaybackPositionMs,
    setSession,
    updateEpisodeSession,
    setActiveStreamIndex,
    clearSession,
  }
}
