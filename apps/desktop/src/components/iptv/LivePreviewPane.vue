<script setup lang="ts">
import { onBeforeUnmount, ref, shallowRef, watch } from 'vue'
import { Maximize2, RefreshCw, Tv, Volume2, VolumeX, X } from 'lucide-vue-next'
import { vesselApi } from '@/api/vessel'
import { useI18n } from '@/composables/useI18n'
import type { StreamCandidate } from '@/types/vessel'

const props = defineProps<{
  title: string
  category?: string
  logo?: string
  streams: StreamCandidate[]
  activeStreamIndex: number
}>()

const emit = defineEmits<{
  'select-stream': [index: number]
  'open-full': []
  close: []
}>()

const { t } = useI18n()
const videoRef = ref<HTMLVideoElement | null>(null)
const isMuted = shallowRef(false)
const isLoading = shallowRef(false)
const errorMsg = shallowRef('')

let hlsInstance: { destroy: () => void } | null = null
let loadToken = 0

function destroyHls(): void {
  if (hlsInstance) {
    try {
      hlsInstance.destroy()
    } catch {
      // Ignore teardown errors
    }
    hlsInstance = null
  }
}

async function attachActiveStream(): Promise<void> {
  const token = ++loadToken
  const stream = props.streams[props.activeStreamIndex] ?? props.streams[0]
  const el = videoRef.value
  destroyHls()
  errorMsg.value = ''
  if (!stream || !el) return

  isLoading.value = true
  try {
    const playableUrl = await vesselApi.preparePlaybackUrl(stream)
    if (token !== loadToken || !videoRef.value) return

    const isHls = stream.kind === 'hls' || playableUrl.toLowerCase().includes('.m3u8')
    if (isHls) {
      const HlsMod = await import('hls.js')
      if (token !== loadToken || !videoRef.value) return
      const HlsCtor = HlsMod.default
      if (HlsCtor.isSupported()) {
        const hls = new HlsCtor({
          enableWorker: true,
          lowLatencyMode: true,
          backBufferLength: 30,
        })
        hlsInstance = hls
        hls.on(HlsCtor.Events.ERROR, (_ev, data) => {
          if (data.fatal && token === loadToken) {
            errorMsg.value = t('iptv.preview_error')
            isLoading.value = false
          }
        })
        hls.loadSource(playableUrl)
        hls.attachMedia(videoRef.value)
        videoRef.value.play().catch(() => {})
        return
      }
    }
    videoRef.value.src = playableUrl
    videoRef.value.play().catch(() => {})
  } catch (err) {
    if (token === loadToken) {
      errorMsg.value = String(err)
      isLoading.value = false
    }
  }
}

function toggleMute(): void {
  isMuted.value = !isMuted.value
  if (videoRef.value) {
    videoRef.value.muted = isMuted.value
  }
}

watch(
  () => [props.title, props.activeStreamIndex, props.streams] as const,
  () => {
    void attachActiveStream()
  },
  { immediate: true },
)

onBeforeUnmount(() => {
  loadToken += 1
  destroyHls()
})
</script>

<template>
  <aside class="live-preview-pane v-card">
    <div class="lp-stage">
      <video
        ref="videoRef"
        class="lp-video"
        playsinline
        autoplay
        :muted="isMuted"
        @playing="isLoading = false; errorMsg = ''"
        @waiting="isLoading = true"
        @error="errorMsg = t('iptv.preview_error'); isLoading = false"
      />
      <div v-if="isLoading" class="lp-overlay">
        <RefreshCw :size="22" class="spin" aria-hidden="true" />
      </div>
      <div v-else-if="errorMsg" class="lp-overlay is-error">
        <Tv :size="24" aria-hidden="true" />
        <span>{{ errorMsg }}</span>
        <button type="button" class="v-btn v-btn-sm" @click="attachActiveStream">
          <RefreshCw :size="13" aria-hidden="true" /> {{ t('common.retry') }}
        </button>
      </div>
    </div>

    <div class="lp-meta">
      <div class="lp-info">
        <img v-if="logo" :src="logo" :alt="title" class="lp-logo" loading="lazy" decoding="async" />
        <div v-else class="lp-logo lp-logo-fallback">
          <Tv :size="16" aria-hidden="true" />
        </div>
        <div class="lp-text">
          <strong class="lp-title">{{ title }}</strong>
          <span v-if="category" class="v-muted lp-cat">{{ category }}</span>
        </div>
      </div>

      <div class="lp-actions">
        <button
          type="button"
          class="v-btn v-btn-icon v-btn-sm"
          :title="isMuted ? t('player.unmute') : t('player.mute')"
          @click="toggleMute"
        >
          <VolumeX v-if="isMuted" :size="15" aria-hidden="true" />
          <Volume2 v-else :size="15" aria-hidden="true" />
        </button>
        <button
          type="button"
          class="v-btn v-btn-icon v-btn-sm"
          :title="t('common.refresh')"
          @click="attachActiveStream"
        >
          <RefreshCw :size="15" aria-hidden="true" />
        </button>
        <button
          type="button"
          class="v-btn v-btn-primary v-btn-sm"
          :title="t('iptv.open_fullscreen_player')"
          @click="emit('open-full')"
        >
          <Maximize2 :size="14" aria-hidden="true" />
          <span>{{ t('iptv.open_fullscreen_player') }}</span>
        </button>
        <button
          type="button"
          class="v-btn v-btn-icon v-btn-sm"
          :title="t('common.close')"
          @click="emit('close')"
        >
          <X :size="15" aria-hidden="true" />
        </button>
      </div>
    </div>

    <div v-if="streams.length > 1" class="lp-sources">
      <button
        v-for="(s, idx) in streams"
        :key="idx"
        type="button"
        class="v-btn v-btn-sm"
        :class="{ 'v-btn-accent': idx === activeStreamIndex }"
        @click="emit('select-stream', idx)"
      >
        {{ s.label || `Stream ${idx + 1}` }}
      </button>
    </div>
  </aside>
</template>

<style scoped>
.live-preview-pane {
  position: sticky;
  top: 4.4rem;
  display: flex;
  flex-direction: column;
  gap: 0.7rem;
  padding: 0.75rem;
  align-self: start;
}

.lp-stage {
  position: relative;
  width: 100%;
  aspect-ratio: 16 / 9;
  border-radius: calc(var(--vessel-radius) - 2px);
  overflow: hidden;
  background: #000;
}

.lp-video {
  width: 100%;
  height: 100%;
  object-fit: contain;
  display: block;
}

.lp-overlay {
  position: absolute;
  inset: 0;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 0.55rem;
  background: rgba(8, 9, 14, 0.72);
  color: #fff;
  font-size: 0.85rem;
  text-align: center;
  padding: 1rem;
}

.lp-meta {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 0.75rem;
  flex-wrap: wrap;
}

.lp-info {
  display: flex;
  align-items: center;
  gap: 0.65rem;
  min-width: 0;
  flex: 1;
}

.lp-logo {
  width: 36px;
  height: 36px;
  border-radius: 8px;
  object-fit: contain;
  background: var(--vessel-bg-elevated);
  flex-shrink: 0;
}

.lp-logo-fallback {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  color: var(--vessel-text-muted);
}

.lp-text {
  display: flex;
  flex-direction: column;
  min-width: 0;
}

.lp-title {
  font-size: 0.96rem;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.lp-cat {
  font-size: 0.76rem;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.lp-actions {
  display: flex;
  align-items: center;
  gap: 0.4rem;
  flex-shrink: 0;
}

.lp-sources {
  display: flex;
  flex-wrap: wrap;
  gap: 0.4rem;
}
</style>
