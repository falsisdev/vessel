<script setup lang="ts">
import { computed, onBeforeUnmount, shallowRef } from 'vue'
import { useRouter } from 'vue-router'
import { ExternalLink, GripHorizontal, Pause, Play, Volume2, VolumeX, X } from 'lucide-vue-next'
import { useStudio } from '@/composables/useStudio'

const router = useRouter()
const { tabSession, backgroundPlaybackTab, setBackgroundMediaMode, mutateActiveProfile } = useStudio()

const paused = shallowRef(false)
const posX = shallowRef(24)
const posY = shallowRef(24)
let dragOffsetX = 0
let dragOffsetY = 0
let dragging = false

const mode = computed(() => tabSession.value.backgroundMediaMode)
const visible = computed(() => Boolean(backgroundPlaybackTab.value) && mode.value !== 'pause')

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
  posX.value = Math.max(12, Math.min(window.innerWidth - 320, dragOffsetX - ev.clientX))
  posY.value = Math.max(12, Math.min(window.innerHeight - 190, dragOffsetY - ev.clientY))
}

function stopDrag(): void {
  dragging = false
  window.removeEventListener('pointermove', onMove)
  window.removeEventListener('pointerup', stopDrag)
}

onBeforeUnmount(stopDrag)

function toggleMute(): void {
  if (!backgroundPlaybackTab.value) return
  const nextMuted = !backgroundPlaybackTab.value.muted
  backgroundPlaybackTab.value = { ...backgroundPlaybackTab.value, muted: nextMuted }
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
  const route = backgroundPlaybackTab.value.route
  backgroundPlaybackTab.value = null
  void router.push(route)
}

function dismiss(): void {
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
          <strong>{{ backgroundPlaybackTab.title }}</strong>
        </span>
        <div class="mini-actions">
          <button type="button" class="mini-btn" title="Müzik Çubuğuna Geç" @click="setBackgroundMediaMode('music_bar')">
            Bar
          </button>
          <button type="button" class="mini-btn" title="Oynatıcı Sekmesine Dön" @click="returnToPlayerTab">
            <ExternalLink :size="13" />
          </button>
          <button type="button" class="mini-btn" title="Kapat" @click="dismiss">
            <X :size="13" />
          </button>
        </div>
      </div>
      <div class="mini-stage">
        <span class="v-badge v-badge-accent">{{ paused ? 'Duraklatıldı' : 'Arka Planda Oynuyor' }}</span>
        <div class="mini-controls">
          <button type="button" class="v-btn v-btn-sm v-btn-primary" @click="paused = !paused">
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
        <span class="v-badge v-badge-accent">{{ paused ? 'Duraklatıldı' : 'Çalıyor' }}</span>
        <strong>{{ backgroundPlaybackTab.title }}</strong>
      </div>
      <div class="mc-controls">
        <button type="button" class="v-btn v-btn-sm v-btn-primary" @click="paused = !paused">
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
          <ExternalLink :size="13" /> Sekmeye Dön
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
  width: 300px;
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
  padding: 0.45rem 0.65rem;
  background: var(--vessel-bg-elevated);
  cursor: grab;
  user-select: none;
}
.mini-grip {
  display: flex;
  align-items: center;
  gap: 0.35rem;
  font-size: 0.8rem;
  min-width: 0;
}
.mini-grip strong {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.mini-actions,
.mini-controls {
  display: flex;
  align-items: center;
  gap: 0.35rem;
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
.mini-stage {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 0.9rem 0.85rem;
  background: radial-gradient(circle at top left, color-mix(in srgb, var(--vessel-accent) 18%, transparent), var(--vessel-bg-base));
}
.music-control-bar {
  position: fixed;
  left: 50%;
  bottom: 0.85rem;
  transform: translateX(-50%);
  width: min(820px, calc(100vw - 2rem));
  z-index: 95;
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 0.75rem;
  padding: 0.6rem 1rem;
  box-shadow: 0 20px 56px rgba(0, 0, 0, 0.5);
  border: 1px solid color-mix(in srgb, var(--vessel-accent) 45%, var(--vessel-border));
}
.mc-left,
.mc-controls {
  display: flex;
  align-items: center;
  gap: 0.5rem;
}
</style>
