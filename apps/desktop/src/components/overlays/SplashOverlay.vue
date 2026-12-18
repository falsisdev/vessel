<script setup lang="ts">
import { onMounted, onUnmounted, ref } from 'vue'
import VesselLogo from '@/components/brand/VesselLogo.vue'

const emit = defineEmits<{
  done: []
}>()

const leaving = ref(false)
let leaveTimer: number | null = null
let doneTimer: number | null = null

onMounted(() => {
  const prefersReduced =
    typeof window !== 'undefined' &&
    window.matchMedia?.('(prefers-reduced-motion: reduce)').matches

  const holdMs = prefersReduced ? 180 : 620
  const exitMs = prefersReduced ? 100 : 220

  leaveTimer = window.setTimeout(() => {
    leaving.value = true
  }, holdMs)

  doneTimer = window.setTimeout(() => {
    emit('done')
  }, holdMs + exitMs)
})

onUnmounted(() => {
  if (leaveTimer !== null) window.clearTimeout(leaveTimer)
  if (doneTimer !== null) window.clearTimeout(doneTimer)
})
</script>

<template>
  <div class="vessel-splash" :class="{ 'is-leaving': leaving }" aria-hidden="true">
    <div class="splash-glow" />
    <div class="splash-center">
      <div class="splash-logo-wrap">
        <VesselLogo :size="48" />
      </div>
      <div class="splash-wordmark">Vessel</div>
      <div class="splash-bar">
        <span class="splash-bar-fill" />
      </div>
    </div>
  </div>
</template>

<style scoped>
.vessel-splash {
  position: fixed;
  inset: 0;
  z-index: 400;
  display: grid;
  place-items: center;
  background-color: var(--vessel-bg-base);
  transition: opacity 220ms var(--vessel-ease), transform 220ms var(--vessel-ease);
}

.vessel-splash.is-leaving {
  opacity: 0;
  transform: scale(1.02);
  pointer-events: none;
}

.splash-glow {
  position: absolute;
  inset: 0;
  background:
    radial-gradient(50% 40% at 50% 42%, color-mix(in srgb, var(--vessel-accent) 18%, transparent), transparent 70%),
    radial-gradient(35% 30% at 62% 52%, color-mix(in srgb, var(--vessel-accent-secondary) 12%, transparent), transparent 70%);
  pointer-events: none;
}

.splash-center {
  position: relative;
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 0.85rem;
  animation: splash-in 320ms var(--vessel-ease) both;
}

.splash-logo-wrap {
  width: 72px;
  height: 72px;
  border-radius: 18px;
  display: grid;
  place-items: center;
  background: var(--vessel-bg-surface);
  border: 1px solid var(--vessel-border-strong);
  color: var(--vessel-text-primary);
}

.splash-wordmark {
  font-size: 1.35rem;
  font-weight: 800;
  letter-spacing: -0.03em;
  color: var(--vessel-text-primary);
}

.splash-bar {
  width: 112px;
  height: 3px;
  border-radius: 999px;
  background: var(--vessel-border);
  overflow: clip;
}

.splash-bar-fill {
  display: block;
  height: 100%;
  width: 100%;
  border-radius: 999px;
  background: var(--vessel-accent);
  transform-origin: left center;
  animation: splash-progress 580ms var(--vessel-ease) both;
}

@keyframes splash-in {
  from {
    opacity: 0;
    transform: translateY(8px) scale(0.96);
  }
  to {
    opacity: 1;
    transform: translateY(0) scale(1);
  }
}

@keyframes splash-progress {
  from {
    transform: scaleX(0.15);
  }
  to {
    transform: scaleX(1);
  }
}
</style>
