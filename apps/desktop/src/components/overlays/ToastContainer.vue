<script setup lang="ts">
import { onUnmounted, ref, watch } from 'vue'
import { Check, Copy, RotateCcw, X } from 'lucide-vue-next'
import { dismissToast, type ToastItem } from '@/composables/useVesselEvents'
import { useI18n } from '@/composables/useI18n'

const props = defineProps<{
  items: ToastItem[]
}>()

const { currentLang } = useI18n()
const copiedId = ref<number | null>(null)
const timers = new Map<number, number>()
const hovered = new Set<number>()

function schedule(item: ToastItem): void {
  if (timers.has(item.id) || hovered.has(item.id)) return
  const handle = window.setTimeout(() => {
    timers.delete(item.id)
    dismissToast(item.id)
  }, item.durationMs || 4500)
  timers.set(item.id, handle)
}

function pause(id: number): void {
  hovered.add(id)
  const h = timers.get(id)
  if (h !== undefined) {
    window.clearTimeout(h)
    timers.delete(id)
  }
}

function resume(item: ToastItem): void {
  hovered.delete(item.id)
  schedule(item)
}

async function copyDetails(item: ToastItem): Promise<void> {
  if (!item.details) return
  try {
    await navigator.clipboard.writeText(item.details)
    copiedId.value = item.id
    window.setTimeout(() => {
      if (copiedId.value === item.id) copiedId.value = null
    }, 1800)
  } catch {
    // Ignore clipboard failure
  }
}

function handleRetry(item: ToastItem): void {
  const fn = item.onRetry
  dismissToast(item.id)
  fn?.()
}

watch(
  () => props.items,
  (list) => {
    const alive = new Set(list.map((i) => i.id))
    for (const [id, handle] of timers) {
      if (!alive.has(id)) {
        window.clearTimeout(handle)
        timers.delete(id)
        hovered.delete(id)
      }
    }
    for (const item of list) {
      schedule(item)
    }
  },
  { immediate: true, deep: true },
)

onUnmounted(() => {
  for (const handle of timers.values()) {
    window.clearTimeout(handle)
  }
  timers.clear()
})
</script>

<template>
  <Teleport to="body">
    <TransitionGroup
      name="toast-slide"
      tag="div"
      class="toast-stack"
      aria-live="polite"
      aria-atomic="false"
    >
      <div
        v-for="item in items"
        :key="item.id"
        class="v-card toast-item"
        :class="`tone-${item.tone}`"
        role="status"
        @mouseenter="pause(item.id)"
        @mouseleave="resume(item)"
      >
        <div class="toast-body">
          <span class="toast-msg">{{ item.message }}</span>
          <button
            type="button"
            class="toast-close"
            :aria-label="currentLang.startsWith('tr') ? 'Kapat' : 'Dismiss'"
            @click="dismissToast(item.id)"
          >
            <X :size="14" aria-hidden="true" />
          </button>
        </div>
        <div v-if="item.onRetry || item.details" class="toast-actions">
          <button
            v-if="item.onRetry"
            type="button"
            class="toast-action-btn"
            @click="handleRetry(item)"
          >
            <RotateCcw :size="12" aria-hidden="true" />
            <span>{{ currentLang.startsWith('tr') ? 'Tekrar Dene' : 'Retry' }}</span>
          </button>
          <button
            v-if="item.details"
            type="button"
            class="toast-action-btn"
            @click="copyDetails(item)"
          >
            <Check v-if="copiedId === item.id" :size="12" aria-hidden="true" />
            <Copy v-else :size="12" aria-hidden="true" />
            <span>
              {{
                copiedId === item.id
                  ? currentLang.startsWith('tr')
                    ? 'Kopyalandı'
                    : 'Copied'
                  : currentLang.startsWith('tr')
                    ? 'Detayı Kopyala'
                    : 'Copy details'
              }}
            </span>
          </button>
        </div>
      </div>
    </TransitionGroup>
  </Teleport>
</template>

<style scoped>
.toast-stack {
  position: fixed;
  right: 1.15rem;
  bottom: 1.15rem;
  z-index: 300;
  display: flex;
  flex-direction: column;
  gap: 0.55rem;
  max-width: 400px;
}

.toast-item {
  font-size: 0.88rem;
  background: var(--vessel-surface-overlay);
  box-shadow: 0 12px 32px rgba(0, 0, 0, 0.28);
  padding: 0.7rem 0.85rem;
  display: flex;
  flex-direction: column;
  gap: 0.45rem;
}

.toast-body {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 0.6rem;
}

.toast-msg {
  line-height: 1.38;
  word-break: break-word;
}

.toast-close {
  border: none;
  background: transparent;
  color: var(--vessel-text-muted);
  cursor: pointer;
  padding: 2px;
  border-radius: 6px;
  flex-shrink: 0;
}

.toast-close:hover {
  background: var(--vessel-surface-hover);
  color: var(--vessel-text-primary);
}

.toast-actions {
  display: flex;
  align-items: center;
  gap: 0.5rem;
}

.toast-action-btn {
  display: inline-flex;
  align-items: center;
  gap: 0.3rem;
  font-size: 0.76rem;
  padding: 0.22rem 0.55rem;
  border-radius: 6px;
  border: 1px solid var(--vessel-border);
  background: var(--vessel-surface-subtle);
  color: var(--vessel-text-primary);
  cursor: pointer;
}

.toast-action-btn:hover {
  background: var(--vessel-surface-hover);
}

.tone-warn {
  border-color: var(--vessel-warning);
}

.tone-error {
  border-color: var(--vessel-danger);
}
</style>
