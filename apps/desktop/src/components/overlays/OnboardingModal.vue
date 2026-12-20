<script setup lang="ts">
import { ref } from 'vue'
import { Check, ChevronRight, Globe, Palette, Puzzle, Sparkles } from 'lucide-vue-next'
import VesselLogo from '@/components/brand/VesselLogo.vue'
import { useI18n } from '@/composables/useI18n'
import { useTheme } from '@/composables/useTheme'

const emit = defineEmits<{
  (e: 'done'): void
  (e: 'open-store'): void
}>()

const { t, currentLang, availableLocales, getLocaleLabel, setLocale } = useI18n()
const { themes, activeTheme, selectTheme } = useTheme()

const step = ref<1 | 2 | 3>(1)

const quickThemeIds = ['catppuccin-mocha', 'nord', 'amoled-black', 'catppuccin-latte']

function pickTheme(id: string): void {
  const match = themes.value.find((th) => th.id === id)
  if (match) {
    selectTheme(match.id)
  }
}

function finishAndOpenStore(): void {
  emit('open-store')
}

function finish(): void {
  emit('done')
}
</script>

<template>
  <Teleport to="body">
    <div class="ob-backdrop" role="dialog" aria-modal="true" :aria-label="t('onboarding.welcome_title')">
      <div class="v-card ob-modal">
        <div class="ob-header">
          <VesselLogo :size="36" />
          <div class="ob-dots" aria-hidden="true">
            <span class="ob-dot" :class="{ active: step >= 1 }" />
            <span class="ob-dot" :class="{ active: step >= 2 }" />
            <span class="ob-dot" :class="{ active: step >= 3 }" />
          </div>
        </div>

        <!-- Step 1: Language & Theme -->
        <div v-if="step === 1" class="ob-body">
          <h2>{{ t('onboarding.welcome_title') }}</h2>
          <p class="v-muted">{{ t('onboarding.welcome_desc') }}</p>

          <div class="ob-field">
            <label class="ob-label">
              <Globe :size="15" /> {{ t('settings.language') }}
            </label>
            <select
              :value="currentLang"
              class="v-select"
              @change="setLocale(($event.target as HTMLSelectElement).value)"
            >
              <option v-for="code in availableLocales" :key="code" :value="code">
                {{ getLocaleLabel(code) }}
              </option>
            </select>
          </div>

          <div class="ob-field">
            <label class="ob-label">
              <Palette :size="15" /> {{ t('settings.theme') }}
            </label>
            <div class="ob-theme-grid">
              <button
                v-for="th in themes.filter((x) => quickThemeIds.includes(x.id)).slice(0, 4)"
                :key="th.id"
                type="button"
                class="ob-theme-card"
                :class="{ active: activeTheme.id === th.id }"
                :style="{ background: th.colors.bgSurface, borderColor: activeTheme.id === th.id ? th.colors.accent : th.colors.border }"
                @click="pickTheme(th.id)"
              >
                <span class="ob-swatch" :style="{ background: th.colors.accent }" />
                <span :style="{ color: th.colors.textPrimary }">{{ th.name }}</span>
              </button>
            </div>
          </div>

          <div class="ob-footer">
            <button type="button" class="v-btn" @click="finish">{{ t('onboarding.skip') }}</button>
            <button type="button" class="v-btn v-btn-primary" @click="step = 2">
              {{ t('onboarding.next') }} <ChevronRight :size="15" />
            </button>
          </div>
        </div>

        <!-- Step 2: Content & Plugin Store -->
        <div v-else-if="step === 2" class="ob-body">
          <div class="ob-icon-badge"><Puzzle :size="24" /></div>
          <h2>{{ t('onboarding.plugins_title') }}</h2>
          <p class="v-muted">{{ t('onboarding.plugins_desc') }}</p>

          <div class="ob-cta-box">
            <button type="button" class="v-btn v-btn-primary ob-cta-btn" @click="finishAndOpenStore">
              <Sparkles :size="15" /> {{ t('details.open_plugin_store') }}
            </button>
            <p class="v-muted ob-hint">{{ t('onboarding.plugins_hint') }}</p>
          </div>

          <div class="ob-footer">
            <button type="button" class="v-btn" @click="step = 1">{{ t('common.back') }}</button>
            <button type="button" class="v-btn v-btn-primary" @click="step = 3">
              {{ t('onboarding.next') }} <ChevronRight :size="15" />
            </button>
          </div>
        </div>

        <!-- Step 3: Ready -->
        <div v-else class="ob-body">
          <div class="ob-icon-badge success"><Check :size="24" /></div>
          <h2>{{ t('onboarding.ready_title') }}</h2>
          <p class="v-muted">{{ t('onboarding.ready_desc') }}</p>

          <ul class="ob-tips">
            <li><kbd>⌘ / Ctrl + K</kbd> <span>{{ t('shortcuts.command_palette') }}</span></li>
            <li><kbd>?</kbd> <span>{{ t('shortcuts.open_help') }}</span></li>
            <li><kbd>⌘ / Ctrl + 1–6</kbd> <span>{{ t('shortcuts.switch_tabs') }}</span></li>
          </ul>

          <div class="ob-footer">
            <button type="button" class="v-btn" @click="step = 2">{{ t('common.back') }}</button>
            <button type="button" class="v-btn v-btn-primary" @click="finish">
              {{ t('onboarding.start_exploring') }}
            </button>
          </div>
        </div>
      </div>
    </div>
  </Teleport>
</template>

<style scoped>
.ob-backdrop {
  position: fixed;
  inset: 0;
  background: rgba(5, 7, 14, 0.78);
  backdrop-filter: blur(8px);
  display: flex;
  align-items: center;
  justify-content: center;
  z-index: 200;
  padding: 1.25rem;
}
.ob-modal {
  width: min(500px, 100%);
  padding: 1.6rem;
  display: flex;
  flex-direction: column;
  gap: 1.15rem;
}
.ob-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
}
.ob-dots {
  display: flex;
  gap: 0.4rem;
}
.ob-dot {
  width: 24px;
  height: 4px;
  border-radius: 99px;
  background: var(--v-border);
  transition: background 0.2s ease;
}
.ob-dot.active {
  background: var(--v-accent);
}
.ob-body {
  display: flex;
  flex-direction: column;
  gap: 0.9rem;
}
.ob-body h2 {
  margin: 0;
  font-size: 1.3rem;
}
.ob-field {
  display: flex;
  flex-direction: column;
  gap: 0.4rem;
}
.ob-label {
  display: inline-flex;
  align-items: center;
  gap: 0.4rem;
  font-size: 0.85rem;
  font-weight: 600;
}
.ob-theme-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 0.5rem;
}
.ob-theme-card {
  display: flex;
  align-items: center;
  gap: 0.55rem;
  padding: 0.6rem 0.75rem;
  border-radius: 10px;
  border: 1.5px solid var(--v-border);
  cursor: pointer;
  font-size: 0.85rem;
  font-weight: 500;
  text-align: left;
}
.ob-swatch {
  width: 14px;
  height: 14px;
  border-radius: 99px;
  flex-shrink: 0;
}
.ob-icon-badge {
  width: 46px;
  height: 46px;
  border-radius: 12px;
  background: color-mix(in srgb, var(--v-accent) 16%, transparent);
  color: var(--v-accent);
  display: flex;
  align-items: center;
  justify-content: center;
}
.ob-icon-badge.success {
  background: color-mix(in srgb, var(--v-success) 18%, transparent);
  color: var(--v-success);
}
.ob-cta-box {
  display: flex;
  flex-direction: column;
  gap: 0.5rem;
  padding: 0.9rem;
  border-radius: 12px;
  background: var(--v-bg-elevated);
  border: 1px solid var(--v-border);
}
.ob-cta-btn {
  width: 100%;
  justify-content: center;
}
.ob-hint {
  margin: 0;
  font-size: 0.8rem;
}
.ob-tips {
  list-style: none;
  margin: 0;
  padding: 0.8rem 0.95rem;
  border-radius: 12px;
  background: var(--v-bg-elevated);
  border: 1px solid var(--v-border);
  display: flex;
  flex-direction: column;
  gap: 0.55rem;
  font-size: 0.85rem;
}
.ob-tips li {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 0.75rem;
}
.ob-tips kbd {
  padding: 0.18rem 0.45rem;
  border-radius: 6px;
  background: var(--v-bg-surface);
  border: 1px solid var(--v-border);
  font-family: inherit;
  font-size: 0.78rem;
  font-weight: 600;
}
.ob-footer {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-top: 0.4rem;
}
</style>
