<script setup lang="ts">
defineProps<{
  label: string
}>()
</script>

<template>
  <Transition name="fade-fast">
    <div v-if="label" class="player-osd-pill" aria-live="polite">
      {{ label }}
    </div>
  </Transition>
</template>

<style scoped>
.player-osd-pill {
  position: absolute;
  top: 4.5rem;
  left: 50%;
  transform: translateX(-50%);
  z-index: 28;
  padding: 0.45rem 1.05rem;
  border-radius: 999px;
  background: rgba(12, 13, 20, 0.84);
  border: 1px solid rgba(255, 255, 255, 0.16);
  backdrop-filter: blur(12px);
  -webkit-backdrop-filter: blur(12px);
  color: #fff;
  font-size: 0.92rem;
  font-weight: 700;
  letter-spacing: 0.01em;
  pointer-events: none;
  box-shadow: 0 8px 28px rgba(0, 0, 0, 0.4);
}
</style>
