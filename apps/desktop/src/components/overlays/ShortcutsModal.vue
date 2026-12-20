<script setup lang="ts">
import { Keyboard, X } from 'lucide-vue-next'
import { useI18n } from '@/composables/useI18n'

const emit = defineEmits<{
  (e: 'close'): void
}>()

const { t } = useI18n()

const globalShortcuts = [
  { keys: '⌘ / Ctrl + K', labelKey: 'shortcuts.command_palette' },
  { keys: '⌘ / Ctrl + B', labelKey: 'shortcuts.toggle_sidebar' },
  { keys: '⌘ / Ctrl + 1–6', labelKey: 'shortcuts.switch_tabs' },
  { keys: 'Alt + ← / →', labelKey: 'shortcuts.history_nav' },
  { keys: '?', labelKey: 'shortcuts.open_help' },
]

const playerShortcuts = [
  { keys: 'Space', labelKey: 'shortcuts.play_pause' },
  { keys: '← / →', labelKey: 'shortcuts.seek_step' },
  { keys: '↑ / ↓', labelKey: 'shortcuts.volume' },
  { keys: 'M', labelKey: 'shortcuts.mute' },
  { keys: 'F', labelKey: 'shortcuts.fullscreen' },
  { keys: 'C', labelKey: 'shortcuts.subtitles' },
]
</script>

<template>
  <Teleport to="body">
    <div class="sc-help-backdrop" role="dialog" aria-modal="true" :aria-label="t('shortcuts.title')" @click.self="emit('close')">
      <div class="v-card sc-help-modal">
        <header class="sc-help-head">
          <div class="sc-help-title">
            <Keyboard :size="18" />
            <strong>{{ t('shortcuts.title') }}</strong>
          </div>
          <button type="button" class="v-btn v-btn-sm" @click="emit('close')">
            <X :size="14" /> {{ t('common.close') }}
          </button>
        </header>

        <div class="sc-help-grid">
          <section class="sc-help-group">
            <h4>{{ t('shortcuts.group_global') }}</h4>
            <div v-for="item in globalShortcuts" :key="item.keys" class="sc-help-row">
              <span>{{ t(item.labelKey) }}</span>
              <kbd>{{ item.keys }}</kbd>
            </div>
          </section>

          <section class="sc-help-group">
            <h4>{{ t('shortcuts.group_player') }}</h4>
            <div v-for="item in playerShortcuts" :key="item.keys" class="sc-help-row">
              <span>{{ t(item.labelKey) }}</span>
              <kbd>{{ item.keys }}</kbd>
            </div>
          </section>
        </div>
      </div>
    </div>
  </Teleport>
</template>

<style scoped>
.sc-help-backdrop {
  position: fixed;
  inset: 0;
  background: rgba(5, 7, 14, 0.72);
  backdrop-filter: blur(6px);
  display: flex;
  align-items: center;
  justify-content: center;
  z-index: 180;
  padding: 1rem;
}
.sc-help-modal {
  width: min(640px, 100%);
  padding: 1.25rem;
  display: flex;
  flex-direction: column;
  gap: 1rem;
}
.sc-help-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
}
.sc-help-title {
  display: inline-flex;
  align-items: center;
  gap: 0.5rem;
}
.sc-help-grid {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(240px, 1fr));
  gap: 1rem;
}
.sc-help-group {
  display: flex;
  flex-direction: column;
  gap: 0.45rem;
  padding: 0.85rem;
  border-radius: 12px;
  background: var(--v-bg-elevated);
  border: 1px solid var(--v-border);
}
.sc-help-group h4 {
  margin: 0 0 0.25rem;
  font-size: 0.82rem;
  text-transform: uppercase;
  letter-spacing: 0.04em;
  color: var(--v-text-muted);
}
.sc-help-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 0.75rem;
  font-size: 0.85rem;
}
.sc-help-row kbd {
  padding: 0.16rem 0.45rem;
  border-radius: 6px;
  background: var(--v-bg-surface);
  border: 1px solid var(--v-border);
  font-family: inherit;
  font-size: 0.76rem;
  font-weight: 600;
  white-space: nowrap;
}
</style>
