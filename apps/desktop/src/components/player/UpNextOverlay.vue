<script setup lang="ts">
import { onUnmounted, ref, watch } from 'vue'
import { Play, X } from 'lucide-vue-next'
import { useI18n } from '@/composables/useI18n'
import type { Episode } from '@/types/vessel'

const props = defineProps<{
  visible: boolean
  episode: Episode | null
  delaySeconds: number
}>()

const emit = defineEmits<{
  playNow: []
  dismiss: []
}>()

const { t } = useI18n()
const remainingSecs = ref(10)
let timer: number | null = null

function clearCountdown(): void {
  if (timer !== null) {
    window.clearInterval(timer)
    timer = null
  }
}

watch(
  () => [props.visible, props.episode?.streamId, props.delaySeconds] as const,
  ([vis, sid, delay]) => {
    clearCountdown()
    if (!vis || !sid) return
    const start = Math.max(5, Math.min(30, Math.round(delay || 10)))
    remainingSecs.value = start
    timer = window.setInterval(() => {
      remainingSecs.value -= 1
      if (remainingSecs.value <= 0) {
        clearCountdown()
        emit('playNow')
      }
    }, 1000)
  },
  { immediate: true },
)

onUnmounted(() => {
  clearCountdown()
})
</script>

<template>
  <Transition name="upnext-fade">
    <div v-if="visible && episode" class="upnext-card" role="status" aria-live="polite">
      <div class="upnext-meta">
        <span class="upnext-eyebrow">
          {{ t('player.next_episode') }} · {{ remainingSecs }}s
        </span>
        <strong class="upnext-title">
          S{{ episode.season }}E{{ episode.episode }}
          <template v-if="episode.title"> — {{ episode.title }}</template>
        </strong>
      </div>
      <div class="upnext-actions">
        <button type="button" class="v-btn v-btn-primary v-btn-sm" @click="emit('playNow')">
          <Play :size="14" fill="currentColor" aria-hidden="true" />
          <span>{{ t('home.watch_now') }}</span>
        </button>
        <button
          type="button"
          class="v-btn v-btn-ghost v-btn-sm"
          :aria-label="t('common.cancel')"
          @click="emit('dismiss')"
        >
          <X :size="14" aria-hidden="true" />
        </button>
      </div>
    </div>
  </Transition>
</template>

<style scoped>
.upnext-card {
  position: absolute;
  right: 1.5rem;
  bottom: 5.5rem;
  z-index: 35;
  display: flex;
  align-items: center;
  gap: 0.9rem;
  max-width: min(380px, 86vw);
  padding: 0.8rem 1rem;
  border-radius: 14px;
  border: 1px solid rgba(255, 255, 255, 0.16);
  background: rgba(14, 16, 24, 0.9);
  backdrop-filter: blur(12px);
  box-shadow: 0 14px 36px rgba(0, 0, 0, 0.5);
  color: #fff;
}

.upnext-meta {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 0.2rem;
}

.upnext-eyebrow {
  font-size: 0.74rem;
  font-weight: 700;
  color: var(--vessel-accent);
  text-transform: uppercase;
  letter-spacing: 0.04em;
}

.upnext-title {
  font-size: 0.9rem;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.upnext-actions {
  display: inline-flex;
  align-items: center;
  gap: 0.35rem;
  flex-shrink: 0;
}

.upnext-fade-enter-active,
.upnext-fade-leave-active {
  transition: opacity 0.2s ease, transform 0.2s ease;
}

.upnext-fade-enter-from,
.upnext-fade-leave-to {
  opacity: 0;
  transform: translateY(10px);
}
</style>
