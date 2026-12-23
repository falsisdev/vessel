<script setup lang="ts">
import { computed, ref } from 'vue'
import {
  ArrowLeft,
  ArrowRight,
  Check,
  Globe,
  Palette,
  Puzzle,
  Sparkles,
} from 'lucide-vue-next'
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

const visibleThemes = computed(() => {
  const picked = themes.value.filter((x) => quickThemeIds.includes(x.id))
  return (picked.length > 0 ? picked : themes.value).slice(0, 4)
})

function pickTheme(id: string): void {
  const match = themes.value.find((th) => th.id === id)
  if (match) {
    selectTheme(match.id)
  }
}

function goNext(): void {
  if (step.value < 3) {
    step.value = (step.value + 1) as 1 | 2 | 3
  } else {
    emit('done')
  }
}

function goBack(): void {
  if (step.value > 1) {
    step.value = (step.value - 1) as 1 | 2 | 3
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
    <div
      class="ob-fullscreen"
      role="dialog"
      aria-modal="true"
      :aria-label="t('onboarding.welcome_title')"
    >
      <!-- Ambient atmospheric glow -->
      <div class="ob-ambient" aria-hidden="true">
        <div class="ob-glow ob-glow-primary" />
        <div class="ob-glow ob-glow-secondary" />
        <div class="ob-grid-overlay" />
      </div>

      <!-- Top Bar -->
      <header class="ob-topbar">
        <div class="ob-brand">
          <VesselLogo :size="32" />
          <span class="ob-brand-name">Vessel</span>
        </div>

        <div class="ob-progress" aria-hidden="true">
          <span
            v-for="idx in 3"
            :key="idx"
            class="ob-segment"
            :class="{ active: step >= idx, current: step === idx }"
          />
        </div>

        <button type="button" class="ob-skip-btn" @click="finish">
          {{ t('onboarding.skip') }}
        </button>
      </header>

      <!-- Main Stage -->
      <main class="ob-stage">
        <Transition name="ob-step" mode="out-in">
          <!-- Step 1: Welcome, Language & Theme -->
          <section v-if="step === 1" key="step-1" class="ob-content">
            <div class="ob-hero-head">
              <div class="ob-pill-badge">
                <Sparkles :size="13" aria-hidden="true" />
                <span>Vessel</span>
              </div>
              <h1 class="ob-title">{{ t('onboarding.welcome_title') }}</h1>
              <p class="ob-subtitle">{{ t('onboarding.welcome_desc') }}</p>
            </div>

            <div class="ob-panels">
              <div class="ob-panel">
                <div class="ob-panel-label">
                  <Globe :size="16" aria-hidden="true" />
                  <span>{{ t('settings.language') }}</span>
                </div>
                <div class="ob-lang-grid">
                  <button
                    v-for="code in availableLocales"
                    :key="code"
                    type="button"
                    class="ob-lang-pill"
                    :class="{ active: currentLang === code }"
                    @click="setLocale(code)"
                  >
                    <span>{{ getLocaleLabel(code) }}</span>
                    <Check v-if="currentLang === code" :size="14" aria-hidden="true" />
                  </button>
                </div>
              </div>

              <div class="ob-panel">
                <div class="ob-panel-label">
                  <Palette :size="16" aria-hidden="true" />
                  <span>{{ t('settings.theme_label') }}</span>
                </div>
                <div class="ob-theme-grid">
                  <button
                    v-for="th in visibleThemes"
                    :key="th.id"
                    type="button"
                    class="ob-theme-card"
                    :class="{ active: activeTheme.id === th.id }"
                    :style="{
                      background: th.colors.bgSurface,
                      borderColor: activeTheme.id === th.id ? th.colors.accent : th.colors.border,
                    }"
                    @click="pickTheme(th.id)"
                  >
                    <div class="ob-theme-preview" :style="{ background: th.colors.bgBase }">
                      <span class="ob-preview-bar" :style="{ background: th.colors.accent }" />
                      <span class="ob-preview-line" :style="{ background: th.colors.textMuted }" />
                      <span class="ob-preview-line short" :style="{ background: th.colors.textMuted }" />
                    </div>
                    <div class="ob-theme-footer">
                      <span class="ob-theme-dot" :style="{ background: th.colors.accent }" />
                      <span class="ob-theme-name" :style="{ color: th.colors.textPrimary }">
                        {{ th.name }}
                      </span>
                      <span
                        v-if="activeTheme.id === th.id"
                        class="ob-theme-check"
                        :style="{ background: th.colors.accent }"
                      >
                        <Check :size="11" stroke-width="3" aria-hidden="true" />
                      </span>
                    </div>
                  </button>
                </div>
              </div>
            </div>
          </section>

          <!-- Step 2: Plugins / Sources -->
          <section v-else-if="step === 2" key="step-2" class="ob-content ob-content-centered">
            <div class="ob-orb accent">
              <Puzzle :size="38" stroke-width="1.8" aria-hidden="true" />
            </div>

            <div class="ob-hero-head centered">
              <h1 class="ob-title">{{ t('onboarding.plugins_title') }}</h1>
              <p class="ob-subtitle">{{ t('onboarding.plugins_desc') }}</p>
            </div>

            <div class="ob-action-card">
              <button type="button" class="ob-store-btn" @click="finishAndOpenStore">
                <Sparkles :size="18" aria-hidden="true" />
                <span>{{ t('details.open_plugin_store') }}</span>
                <ArrowRight :size="16" aria-hidden="true" />
              </button>
              <p class="ob-action-hint">{{ t('onboarding.plugins_hint') }}</p>
            </div>
          </section>

          <!-- Step 3: Ready -->
          <section v-else key="step-3" class="ob-content ob-content-centered">
            <div class="ob-orb success">
              <Check :size="40" stroke-width="2.2" aria-hidden="true" />
            </div>

            <div class="ob-hero-head centered">
              <h1 class="ob-title">{{ t('onboarding.ready_title') }}</h1>
              <p class="ob-subtitle">{{ t('onboarding.ready_desc') }}</p>
            </div>

            <div class="ob-shortcuts-grid">
              <div class="ob-shortcut-card">
                <kbd>⌘ / Ctrl + K</kbd>
                <span>{{ t('shortcuts.command_palette') }}</span>
              </div>
              <div class="ob-shortcut-card">
                <kbd>?</kbd>
                <span>{{ t('shortcuts.open_help') }}</span>
              </div>
              <div class="ob-shortcut-card">
                <kbd>⌘ / Ctrl + 1–6</kbd>
                <span>{{ t('shortcuts.switch_tabs') }}</span>
              </div>
            </div>
          </section>
        </Transition>
      </main>

      <!-- Bottom Navigation -->
      <footer class="ob-bottombar">
        <div class="ob-bottom-inner">
          <button
            v-if="step > 1"
            type="button"
            class="ob-nav-btn secondary"
            @click="goBack"
          >
            <ArrowLeft :size="16" aria-hidden="true" />
            <span>{{ t('common.back') }}</span>
          </button>
          <span v-else />

          <button type="button" class="ob-nav-btn primary" @click="goNext">
            <span>{{ step < 3 ? t('onboarding.next') : t('onboarding.start_exploring') }}</span>
            <ArrowRight :size="16" aria-hidden="true" />
          </button>
        </div>
      </footer>
    </div>
  </Teleport>
</template>

<style scoped>
.ob-fullscreen {
  position: fixed;
  inset: 0;
  z-index: 300;
  display: flex;
  flex-direction: column;
  background: var(--vessel-bg-base, var(--v-bg-base, #0b0d14));
  color: var(--vessel-text-primary, var(--v-text-primary, #f5f5f7));
  overflow: hidden;
}

.ob-ambient {
  position: absolute;
  inset: 0;
  pointer-events: none;
  overflow: hidden;
}

.ob-glow {
  position: absolute;
  border-radius: 50%;
  filter: blur(110px);
  opacity: 0.28;
}

.ob-glow-primary {
  width: 58vw;
  height: 58vw;
  max-width: 760px;
  max-height: 760px;
  top: -22%;
  left: -10%;
  background: var(--vessel-accent, var(--v-accent, #cba6f7));
}

.ob-glow-secondary {
  width: 48vw;
  height: 48vw;
  max-width: 640px;
  max-height: 640px;
  bottom: -24%;
  right: -8%;
  background: color-mix(in srgb, var(--vessel-accent, var(--v-accent, #cba6f7)) 55%, #38bdf8);
  opacity: 0.2;
}

.ob-grid-overlay {
  position: absolute;
  inset: 0;
  background-image:
    radial-gradient(rgba(255, 255, 255, 0.045) 1px, transparent 1px);
  background-size: 28px 28px;
  mask-image: radial-gradient(ellipse at center, rgba(0, 0, 0, 0.55) 0%, transparent 72%);
}

.ob-topbar {
  position: relative;
  z-index: 2;
  display: grid;
  grid-template-columns: 1fr auto 1fr;
  align-items: center;
  padding: 1.5rem clamp(1.5rem, 4vw, 3.25rem);
}

.ob-brand {
  display: inline-flex;
  align-items: center;
  gap: 0.65rem;
}

.ob-brand-name {
  font-size: 1.05rem;
  font-weight: 800;
  letter-spacing: -0.02em;
}

.ob-progress {
  display: flex;
  align-items: center;
  gap: 0.5rem;
}

.ob-segment {
  width: 28px;
  height: 4px;
  border-radius: 999px;
  background: color-mix(in srgb, var(--vessel-text-muted, #9ca3af) 28%, transparent);
  transition: width 0.28s ease, background 0.28s ease;
}

.ob-segment.active {
  background: color-mix(in srgb, var(--vessel-accent, var(--v-accent, #cba6f7)) 75%, transparent);
}

.ob-segment.current {
  width: 48px;
  background: var(--vessel-accent, var(--v-accent, #cba6f7));
}

.ob-skip-btn {
  justify-self: end;
  padding: 0.48rem 0.95rem;
  border-radius: 999px;
  border: 1px solid transparent;
  background: transparent;
  color: var(--vessel-text-muted, var(--v-text-muted, #a1a1aa));
  font-size: 0.88rem;
  font-weight: 600;
  cursor: pointer;
  transition: color 0.18s ease, background 0.18s ease, border-color 0.18s ease;
}

.ob-skip-btn:hover {
  color: var(--vessel-text-primary, #fff);
  background: color-mix(in srgb, var(--vessel-bg-surface, #181b25) 75%, transparent);
  border-color: var(--vessel-border, rgba(255, 255, 255, 0.1));
}

.ob-stage {
  position: relative;
  z-index: 2;
  flex: 1;
  min-height: 0;
  overflow-y: auto;
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 1rem clamp(1.5rem, 4vw, 3.25rem) 2rem;
}

.ob-content {
  width: min(920px, 100%);
  display: flex;
  flex-direction: column;
  gap: 2.25rem;
}

.ob-content-centered {
  align-items: center;
  text-align: center;
  max-width: 680px;
}

.ob-hero-head {
  display: flex;
  flex-direction: column;
  gap: 0.7rem;
}

.ob-hero-head.centered {
  align-items: center;
}

.ob-pill-badge {
  align-self: flex-start;
  display: inline-flex;
  align-items: center;
  gap: 0.4rem;
  padding: 0.34rem 0.78rem;
  border-radius: 999px;
  font-size: 0.76rem;
  font-weight: 700;
  letter-spacing: 0.06em;
  text-transform: uppercase;
  color: var(--vessel-accent, var(--v-accent, #cba6f7));
  background: color-mix(in srgb, var(--vessel-accent, var(--v-accent, #cba6f7)) 14%, transparent);
  border: 1px solid color-mix(in srgb, var(--vessel-accent, var(--v-accent, #cba6f7)) 28%, transparent);
}

.ob-title {
  margin: 0;
  font-size: clamp(2.1rem, 4.2vw, 3.25rem);
  font-weight: 850;
  letter-spacing: -0.035em;
  line-height: 1.06;
  text-wrap: balance;
}

.ob-subtitle {
  margin: 0;
  font-size: clamp(0.98rem, 1.35vw, 1.12rem);
  line-height: 1.55;
  color: var(--vessel-text-muted, var(--v-text-muted, #a1a1aa));
  max-width: 56ch;
}

.ob-panels {
  display: grid;
  grid-template-columns: minmax(0, 0.95fr) minmax(0, 1.05fr);
  gap: 1.25rem;
}

.ob-panel {
  display: flex;
  flex-direction: column;
  gap: 0.95rem;
  padding: 1.35rem;
  border-radius: 20px;
  background: color-mix(in srgb, var(--vessel-bg-surface, var(--v-bg-surface, #161822)) 78%, transparent);
  border: 1px solid var(--vessel-border, rgba(255, 255, 255, 0.09));
  backdrop-filter: blur(18px);
}

.ob-panel-label {
  display: inline-flex;
  align-items: center;
  gap: 0.5rem;
  font-size: 0.88rem;
  font-weight: 700;
  color: var(--vessel-text-muted, #a1a1aa);
}

.ob-lang-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 0.55rem;
}

.ob-lang-pill {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 0.45rem;
  padding: 0.65rem 0.9rem;
  border-radius: 12px;
  border: 1px solid var(--vessel-border, rgba(255, 255, 255, 0.09));
  background: color-mix(in srgb, var(--vessel-bg-elevated, #1f2230) 68%, transparent);
  color: var(--vessel-text-primary, #f5f5f7);
  font-size: 0.88rem;
  font-weight: 600;
  cursor: pointer;
  transition: transform 0.14s ease, border-color 0.18s ease, background 0.18s ease;
}

.ob-lang-pill:hover {
  transform: translateY(-1px);
  border-color: color-mix(in srgb, var(--vessel-accent, #cba6f7) 45%, transparent);
}

.ob-lang-pill.active {
  background: color-mix(in srgb, var(--vessel-accent, #cba6f7) 18%, transparent);
  border-color: var(--vessel-accent, #cba6f7);
  color: var(--vessel-accent, #cba6f7);
}

.ob-theme-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 0.7rem;
}

.ob-theme-card {
  display: flex;
  flex-direction: column;
  gap: 0.6rem;
  padding: 0.65rem;
  border-radius: 14px;
  border: 1.5px solid transparent;
  cursor: pointer;
  text-align: left;
  transition: transform 0.16s ease, box-shadow 0.18s ease, border-color 0.18s ease;
}

.ob-theme-card:hover {
  transform: translateY(-2px);
  box-shadow: 0 12px 26px rgba(0, 0, 0, 0.28);
}

.ob-theme-preview {
  height: 54px;
  border-radius: 9px;
  padding: 0.55rem;
  display: flex;
  flex-direction: column;
  justify-content: center;
  gap: 0.34rem;
  border: 1px solid rgba(255, 255, 255, 0.06);
}

.ob-preview-bar {
  width: 42%;
  height: 6px;
  border-radius: 999px;
}

.ob-preview-line {
  width: 78%;
  height: 4px;
  border-radius: 999px;
  opacity: 0.32;
}

.ob-preview-line.short {
  width: 55%;
  opacity: 0.2;
}

.ob-theme-footer {
  display: flex;
  align-items: center;
  gap: 0.45rem;
  padding: 0 0.15rem 0.1rem;
}

.ob-theme-dot {
  width: 10px;
  height: 10px;
  border-radius: 999px;
  flex-shrink: 0;
}

.ob-theme-name {
  font-size: 0.82rem;
  font-weight: 650;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.ob-theme-check {
  margin-left: auto;
  width: 18px;
  height: 18px;
  border-radius: 999px;
  color: #09090b;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}

.ob-orb {
  width: 92px;
  height: 92px;
  border-radius: 28px;
  display: flex;
  align-items: center;
  justify-content: center;
}

.ob-orb.accent {
  background: color-mix(in srgb, var(--vessel-accent, #cba6f7) 18%, transparent);
  color: var(--vessel-accent, #cba6f7);
  border: 1px solid color-mix(in srgb, var(--vessel-accent, #cba6f7) 35%, transparent);
  box-shadow: 0 20px 60px color-mix(in srgb, var(--vessel-accent, #cba6f7) 26%, transparent);
}

.ob-orb.success {
  background: color-mix(in srgb, var(--vessel-success, #4ade80) 18%, transparent);
  color: var(--vessel-success, #4ade80);
  border: 1px solid color-mix(in srgb, var(--vessel-success, #4ade80) 35%, transparent);
  box-shadow: 0 20px 60px color-mix(in srgb, var(--vessel-success, #4ade80) 24%, transparent);
}

.ob-action-card {
  width: min(440px, 100%);
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 0.85rem;
  padding: 1.5rem;
  border-radius: 22px;
  background: color-mix(in srgb, var(--vessel-bg-surface, #161822) 82%, transparent);
  border: 1px solid var(--vessel-border, rgba(255, 255, 255, 0.1));
  backdrop-filter: blur(18px);
}

.ob-store-btn {
  width: 100%;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 0.65rem;
  padding: 0.95rem 1.4rem;
  border-radius: 14px;
  border: none;
  background: var(--vessel-accent, #cba6f7);
  color: #09090b;
  font-size: 0.98rem;
  font-weight: 750;
  cursor: pointer;
  transition: transform 0.16s ease, filter 0.16s ease;
}

.ob-store-btn:hover {
  transform: translateY(-1px);
  filter: brightness(1.06);
}

.ob-action-hint {
  margin: 0;
  font-size: 0.84rem;
  color: var(--vessel-text-muted, #a1a1aa);
}

.ob-shortcuts-grid {
  width: 100%;
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 0.9rem;
}

.ob-shortcut-card {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 0.6rem;
  padding: 1.2rem 1rem;
  border-radius: 18px;
  background: color-mix(in srgb, var(--vessel-bg-surface, #161822) 80%, transparent);
  border: 1px solid var(--vessel-border, rgba(255, 255, 255, 0.09));
  font-size: 0.86rem;
  color: var(--vessel-text-muted, #a1a1aa);
}

.ob-shortcut-card kbd {
  padding: 0.34rem 0.7rem;
  border-radius: 9px;
  background: color-mix(in srgb, var(--vessel-bg-elevated, #232635) 90%, transparent);
  border: 1px solid var(--vessel-border, rgba(255, 255, 255, 0.12));
  color: var(--vessel-text-primary, #f5f5f7);
  font-family: inherit;
  font-size: 0.82rem;
  font-weight: 700;
}

.ob-bottombar {
  position: relative;
  z-index: 2;
  padding: 1.25rem clamp(1.5rem, 4vw, 3.25rem) 1.75rem;
}

.ob-bottom-inner {
  width: min(920px, 100%);
  margin: 0 auto;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 1rem;
}

.ob-nav-btn {
  display: inline-flex;
  align-items: center;
  gap: 0.5rem;
  padding: 0.82rem 1.45rem;
  border-radius: 999px;
  font-size: 0.94rem;
  font-weight: 700;
  cursor: pointer;
  transition: transform 0.14s ease, filter 0.16s ease, background 0.16s ease;
}

.ob-nav-btn:hover {
  transform: translateY(-1px);
}

.ob-nav-btn.primary {
  border: none;
  background: var(--vessel-accent, #cba6f7);
  color: #09090b;
  padding-inline: 1.8rem;
  box-shadow: 0 10px 28px color-mix(in srgb, var(--vessel-accent, #cba6f7) 30%, transparent);
}

.ob-nav-btn.primary:hover {
  filter: brightness(1.06);
}

.ob-nav-btn.secondary {
  border: 1px solid var(--vessel-border, rgba(255, 255, 255, 0.12));
  background: color-mix(in srgb, var(--vessel-bg-surface, #161822) 82%, transparent);
  color: var(--vessel-text-primary, #f5f5f7);
}

.ob-step-enter-active,
.ob-step-leave-active {
  transition: opacity 0.24s ease, transform 0.24s ease;
}

.ob-step-enter-from {
  opacity: 0;
  transform: translateY(14px);
}

.ob-step-leave-to {
  opacity: 0;
  transform: translateY(-10px);
}

@media (max-width: 780px) {
  .ob-panels {
    grid-template-columns: 1fr;
  }
  .ob-shortcuts-grid {
    grid-template-columns: 1fr;
  }
}
</style>
