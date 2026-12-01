<script setup lang="ts">
import { computed, nextTick, onBeforeUnmount, ref, shallowRef, watch } from 'vue'
import { useRouter } from 'vue-router'
import Hls from 'hls.js'
import { ExternalLink, GripHorizontal, Pause, Play, Volume2, VolumeX, X } from 'lucide-vue-next'
import { usePlayerSession } from '@/composables/usePlayerSession'
import { useStudio } from '@/composables/useStudio'

const router = useRouter()
const { tabSession, backgroundPlaybackTab, setBackgroundMediaMode, mutateActiveProfile } = useStudio()
const { activeSession } = usePlayerSession()

const miniVideoRef = ref<HTMLVideoElement | null>(null)
const paused = shallowRef(false)
const posX = shallowRef(24)
const posY = shallowRef(24)
let dragOffsetX = 0
let dragOffsetY = 0
let dragging = false
let miniHls: Hls | null = null

const mode = computed(() => tabSession.value.backgroundMediaMode)
const visible = computed(() => Boolean(backgroundPlaybackTab.value) && mode.value !== 'pause')
const hasLiveVideo = computed(() => Boolean(backgroundPlaybackTab.value?.streamUrl))

function destroyMiniHls(): void {
  if (miniHls) {
    miniHls.destroy()
    miniHls = null
  }
}

async function attachMiniVideo(): Promise<void> {
  destroyMiniHls()
  await nextTick()
  const el = miniVideoRef.value
  const tab = backgroundPlaybackTab.value
  if (!el || !tab?.streamUrl || mode.value !== 'mini_preview') return

  const src = tab.streamUrl
  const startSec = Math.max(0, tab.positionSec ?? 0)
  el.muted = tab.muted

  const looksHls = tab.kind === 'hls' || src.toLowerCase().includes('.m3u8')
  if (looksHls && Hls.isSupported()) {
    const hls = new Hls({
      enableWorker: false,
      startPosition: startSec > 2 ? startSec : -1,
    })
    miniHls = hls
    hls.on(Hls.Events.MANIFEST_PARSED, () => {
      if (!paused.value) void el.play().catch(() => {})
    })
    hls.on(Hls.Events.ERROR, (_evt, data) => {
      if (data.fatal) {
        destroyMiniHls()
        el.src = src
        void el.play().catch(() => {})
      }
    })
    hls.loadSource(src)
    hls.attachMedia(el)
    return
  }

  el.src = src
  el.addEventListener(
    'loadedmetadata',
    () => {
      if (startSec > 2 && Number.isFinite(el.duration) && el.duration > startSec) {
        el.currentTime = startSec
      }
      if (!paused.value) void el.play().catch(() => {})
    },
    { once: true },
  )
}

watch(
  [visible, mode, () => backgroundPlaybackTab.value?.streamUrl],
  ([isVis, m, url]) => {
    if (isVis && m === 'mini_preview' && url) {
      paused.value = false
      void attachMiniVideo()
    } else {
      destroyMiniHls()
    }
  },
  { immediate: true },
)

function toggleMiniPlayPause(): void {
  paused.value = !paused.value
  const el = miniVideoRef.value
  if (!el) return
  if (paused.value) {
    el.pause()
  } else {
    void el.play().catch(() => {})
  }
}

function startDrag(ev: PointerEvent): void {
  if (mode.value !== 'mini_preview') return
  dragging = true
  dragOffsetX = ev.clientX + posX.value
  dragOffsetY = ev.clientY + posY.value
  window.addEventListener('pointermove', onMove)
  window.addEventListener('pointerup', stopDrag)
}

function onMove(ev: PointerEvent): void {
  if (!dragging) return
  posX.value = Math.max(12, Math.min(window.innerWidth - 340, dragOffsetX - ev.clientX))
  posY.value = Math.max(12, Math.min(window.innerHeight - 240, dragOffsetY - ev.clientY))
}

function stopDrag(): void {
  dragging = false
  window.removeEventListener('pointermove', onMove)
  window.removeEventListener('pointerup', stopDrag)
}

onBeforeUnmount(() => {
  stopDrag()
  destroyMiniHls()
})

function toggleMute(): void {
  if (!backgroundPlaybackTab.value) return
  const nextMuted = !backgroundPlaybackTab.value.muted
  backgroundPlaybackTab.value = { ...backgroundPlaybackTab.value, muted: nextMuted }
  if (miniVideoRef.value) {
    miniVideoRef.value.muted = nextMuted
  }
  mutateActiveProfile((p) => ({
    ...p,
    tabSession: {
      ...p.tabSession,
      tabs: p.tabSession.tabs.map((t) =>
        t.id === backgroundPlaybackTab.value?.tabId ? { ...t, muted: nextMuted } : t,
      ),
    },
  }))
}

function returnToPlayerTab(): void {
  if (!backgroundPlaybackTab.value) return
  const curPosMs =
    miniVideoRef.value && Number.isFinite(miniVideoRef.value.currentTime)
      ? Math.round(miniVideoRef.value.currentTime * 1000)
      : Math.round((backgroundPlaybackTab.value.positionSec ?? 0) * 1000)
  if (activeSession.value && curPosMs > 0) {
    activeSession.value = {
      ...activeSession.value,
      startPositionMs: curPosMs,
    }
  }
  const route = backgroundPlaybackTab.value.route
  destroyMiniHls()
  backgroundPlaybackTab.value = null
  void router.push(route)
}

function dismiss(): void {
  destroyMiniHls()
  backgroundPlaybackTab.value = null
}
</script>

<template>
  <Teleport to="body">
    <div
      v-if="visible && backgroundPlaybackTab && mode === 'mini_preview'"
      class="v-card mini-preview-floating"
      :style="{ right: `${posX}px`, bottom: `${posY}px` }"
    >
      <div class="mini-head" @pointerdown="startDrag">
        <span class="mini-grip">
          <GripHorizontal :size="14" />
          <div class="mini-titles">
            <strong>{{ backgroundPlaybackTab.title }}</strong>
            <span v-if="backgroundPlaybackTab.subtitle" class="mini-sub">
              {{ backgroundPlaybackTab.subtitle }}
            </span>
          </div>
        </span>
        <div class="mini-actions">
          <button type="button" class="mini-btn" title="Çubuk Görünümüne Geç" @click="setBackgroundMediaMode('music_bar')">
            Bar
          </button>
          <button type="button" class="mini-btn" title="Tam Oynatıcıya Dön" @click="returnToPlayerTab">
            <ExternalLink :size="13" />
          </button>
          <button type="button" class="mini-btn" title="Kapat" @click="dismiss">
            <X :size="13" />
          </button>
        </div>
      </div>

      <div v-if="hasLiveVideo" class="mini-video-wrap" @click="toggleMiniPlayPause">
        <video
          ref="miniVideoRef"
          class="mini-video-el"
          :poster="backgroundPlaybackTab.poster"
          playsinline
        />
        <div class="mini-video-controls" @click.stop>
          <button type="button" class="v-btn v-btn-sm v-btn-primary" @click="toggleMiniPlayPause">
            <Play v-if="paused" :size="13" />
            <Pause v-else :size="13" />
          </button>
          <button type="button" class="v-btn v-btn-sm" @click="toggleMute">
            <VolumeX v-if="backgroundPlaybackTab.muted" :size="13" />
            <Volume2 v-else :size="13" />
          </button>
        </div>
      </div>

      <div v-else class="mini-stage">
        <img
          v-if="backgroundPlaybackTab.poster"
          :src="backgroundPlaybackTab.poster"
          :alt="backgroundPlaybackTab.title"
          class="mini-poster-thumb"
        />
        <div class="mini-controls">
          <button type="button" class="v-btn v-btn-sm v-btn-primary" @click="toggleMiniPlayPause">
            <Play v-if="paused" :size="14" />
            <Pause v-else :size="14" />
          </button>
          <button type="button" class="v-btn v-btn-sm" @click="toggleMute">
            <VolumeX v-if="backgroundPlaybackTab.muted" :size="14" />
            <Volume2 v-else :size="14" />
          </button>
        </div>
      </div>
    </div>

    <div
      v-else-if="visible && backgroundPlaybackTab && mode === 'music_bar'"
      class="v-card music-control-bar"
    >
      <div class="mc-left">
        <img
          v-if="backgroundPlaybackTab.poster"
          :src="backgroundPlaybackTab.poster"
          :alt="backgroundPlaybackTab.title"
          class="mc-poster-thumb"
        />
        <div class="mc-title-col">
          <strong>{{ backgroundPlaybackTab.title }}</strong>
          <span v-if="backgroundPlaybackTab.subtitle" class="v-muted mc-sub">
            {{ backgroundPlaybackTab.subtitle }}
          </span>
        </div>
      </div>
      <div class="mc-controls">
        <button type="button" class="v-btn v-btn-sm v-btn-primary" @click="toggleMiniPlayPause">
          <Play v-if="paused" :size="14" />
          <Pause v-else :size="14" />
          {{ paused ? 'Devam Et' : 'Duraklat' }}
        </button>
        <button type="button" class="v-btn v-btn-sm" @click="toggleMute">
          <VolumeX v-if="backgroundPlaybackTab.muted" :size="14" />
          <Volume2 v-else :size="14" />
        </button>
        <button type="button" class="v-btn v-btn-sm" @click="setBackgroundMediaMode('mini_preview')">
          Mini Pencere
        </button>
        <button type="button" class="v-btn v-btn-sm" @click="returnToPlayerTab">
          <ExternalLink :size="13" /> Oynatıcıya Dön
        </button>
        <button type="button" class="v-btn v-btn-sm" @click="dismiss">
          <X :size="13" />
        </button>
      </div>
    </div>
  </Teleport>
</template>

<style scoped>
.mini-preview-floating {
  position: fixed;
  width: 330px;
  z-index: 95;
  padding: 0;
  overflow: hidden;
  box-shadow: 0 22px 54px rgba(0, 0, 0, 0.55);
  border: 1px solid color-mix(in srgb, var(--vessel-accent) 45%, var(--vessel-border));
}
.mini-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 0.5rem;
  padding: 0.42rem 0.65rem;
  background: var(--vessel-bg-elevated);
  cursor: grab;
  user-select: none;
}
.mini-grip {
  display: flex;
  align-items: center;
  gap: 0.4rem;
  min-width: 0;
  flex: 1;
}
.mini-titles {
  display: flex;
  flex-direction: column;
  min-width: 0;
}
.mini-titles strong {
  font-size: 0.78rem;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.mini-sub {
  font-size: 0.68rem;
  color: var(--vessel-text-muted);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.mini-actions,
.mini-controls {
  display: flex;
  align-items: center;
  gap: 0.32rem;
}
.mini-btn {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  border: 1px solid var(--vessel-border);
  background: var(--vessel-bg-surface);
  color: var(--vessel-text-primary);
  border-radius: 6px;
  font-size: 0.7rem;
  padding: 0.2rem 0.4rem;
  cursor: pointer;
}
.mini-video-wrap {
  position: relative;
  width: 100%;
  aspect-ratio: 16 / 9;
  background: #000;
  cursor: pointer;
}
.mini-video-el {
  width: 100%;
  height: 100%;
  object-fit: contain;
  display: block;
}
.mini-video-controls {
  position: absolute;
  right: 0.5rem;
  bottom: 0.5rem;
  display: flex;
  gap: 0.3rem;
}
.mini-stage {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 0.75rem;
  padding: 0.75rem 0.85rem;
  background: radial-gradient(circle at top left, color-mix(in srgb, var(--vessel-accent) 18%, transparent), var(--vessel-bg-base));
}
.mini-poster-thumb {
  width: 58px;
  height: 80px;
  object-fit: cover;
  border-radius: 8px;
}
.music-control-bar {
  position: fixed;
  left: 50%;
  bottom: 0.85rem;
  transform: translateX(-50%);
  width: min(860px, calc(100vw - 2rem));
  z-index: 95;
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 0.75rem;
  padding: 0.55rem 0.9rem;
  box-shadow: 0 20px 56px rgba(0, 0, 0, 0.5);
  border: 1px solid color-mix(in srgb, var(--vessel-accent) 45%, var(--vessel-border));
}
.mc-left,
.mc-controls {
  display: flex;
  align-items: center;
  gap: 0.55rem;
}
.mc-poster-thumb {
  width: 36px;
  height: 48px;
  object-fit: cover;
  border-radius: 6px;
  flex-shrink: 0;
}
.mc-title-col {
  display: flex;
  flex-direction: column;
  min-width: 0;
}
.mc-sub {
  font-size: 0.75rem;
}
</style>
