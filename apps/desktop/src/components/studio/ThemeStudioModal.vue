<script setup lang="ts">
import { onMounted, onUnmounted, reactive, ref, watch } from 'vue'
import { Palette, Save, X } from 'lucide-vue-next'
import { isTauriRuntime, vesselApi } from '@/api/vessel'
import { applyThemeCssVars, useTheme } from '@/composables/useTheme'
import { useI18n } from '@/composables/useI18n'
import { useStudio } from '@/composables/useStudio'
import { pushToast } from '@/composables/useVesselEvents'
import type { ThemeColors, ThemeSpec } from '@/types/vessel'

const { t } = useI18n()
const { activeTheme, refreshThemes, selectTheme } = useTheme()
const { themeStudioOpen, activeProfile, mutateActiveProfile } = useStudio()

const themeName = ref(t('theme_studio.default_name'))
const isDark = ref(true)
const colors = reactive<ThemeColors>({ ...activeTheme.value.colors })

const savedOnSave = ref(false)

function closeWithoutSaving(): void {
  if (!savedOnSave.value) {
    // Restore active persisted theme so unsaved live color tweaks don't leak.
    applyThemeCssVars(activeTheme.value)
  }
  themeStudioOpen.value = false
}

function handleThemeStudioKeydown(ev: KeyboardEvent): void {
  if (ev.key === 'Escape' && themeStudioOpen.value) {
    ev.stopPropagation()
    closeWithoutSaving()
  }
}

onMounted(() => {
  window.addEventListener('keydown', handleThemeStudioKeydown)
})

onUnmounted(() => {
  window.removeEventListener('keydown', handleThemeStudioKeydown)
})

watch(
  themeStudioOpen,
  (open) => {
    if (!open) return
    savedOnSave.value = false
    themeName.value = `${activeTheme.value.name} (Özel)`
    isDark.value = activeTheme.value.isDark
    Object.assign(colors, activeTheme.value.colors)
  },
  { immediate: true },
)

function previewLive(): void {
  applyThemeCssVars({
    schemaVersion: 1,
    id: activeTheme.value.id,
    name: themeName.value,
    author: 'User',
    isDark: isDark.value,
    colors: { ...colors },
  })
}

function handleHexInput(key: keyof ThemeColors, raw: string): void {
  const trimmed = raw.trim()
  const withHash = trimmed.startsWith('#') ? trimmed : `#${trimmed}`
  if (/^#[0-9a-fA-F]{6}$/.test(withHash)) {
    colors[key] = withHash.toLowerCase()
    previewLive()
  } else if (/^#[0-9a-fA-F]{3}$/.test(withHash)) {
    const [, r, g, b] = withHash
    colors[key] = `#${r}${r}${g}${g}${b}${b}`.toLowerCase()
    previewLive()
  }
}

async function saveAsTheme(): Promise<void> {
  const id =
    themeName.value
      .trim()
      .toLowerCase()
      .replace(/[^a-z0-9-]+/g, '-')
      .replace(/^-|-$/g, '') || `custom-${Date.now()}`
  const spec: ThemeSpec = {
    schemaVersion: 1,
    id,
    name: themeName.value.trim() || 'Özel Tema',
    author: 'Vessel User',
    isDark: isDark.value,
    colors: { ...colors },
  }
  try {
    if (isTauriRuntime()) {
      await vesselApi.saveUserTheme(spec)
      await refreshThemes()
    }
    selectTheme(spec.id)
    mutateActiveProfile((p) => ({ ...p, themeId: spec.id }))
    pushToast('info', `Tema kaydedildi: ${spec.name}`)
    savedOnSave.value = true
    themeStudioOpen.value = false
  } catch (err) {
    pushToast('error', String(err))
  }
}

const colorKeys: Array<{ key: keyof ThemeColors; labelKey: string }> = [
  { key: 'bgBase', labelKey: 'theme_studio.bg_base' },
  { key: 'bgSurface', labelKey: 'theme_studio.bg_surface' },
  { key: 'bgElevated', labelKey: 'theme_studio.bg_elevated' },
  { key: 'textPrimary', labelKey: 'theme_studio.text_primary' },
  { key: 'textMuted', labelKey: 'theme_studio.text_muted' },
  { key: 'accent', labelKey: 'theme_studio.accent' },
  { key: 'accentSecondary', labelKey: 'theme_studio.accent_secondary' },
  { key: 'border', labelKey: 'theme_studio.border' },
  { key: 'success', labelKey: 'theme_studio.success' },
  { key: 'warning', labelKey: 'theme_studio.warning' },
  { key: 'danger', labelKey: 'theme_studio.danger' },
]
</script>

<template>
  <Teleport to="body">
    <Transition name="modal-pop">
      <div v-if="themeStudioOpen" class="studio-backdrop" @click.self="closeWithoutSaving">
        <div class="v-card theme-studio-modal">
          <div class="ts-head">
            <div class="ts-title">
              <Palette :size="18" />
              <strong>{{ t('studio.theme_studio') }}</strong>
            </div>
            <button type="button" class="v-btn v-btn-sm" @click="closeWithoutSaving">
              <X :size="14" /> {{ t('common.close') }}
            </button>
          </div>

          <div class="ts-top-row">
            <input v-model="themeName" type="text" class="v-input" :placeholder="t('theme_studio.name_placeholder')" />
            <label class="ts-check">
              <input v-model="isDark" type="checkbox" @change="previewLive" />
              <span>{{ t('theme_studio.dark_mode') }}</span>
            </label>
          </div>

          <div class="ts-colors-grid">
            <label v-for="item in colorKeys" :key="item.key" class="ts-color-cell">
              <span>{{ t(item.labelKey) }}</span>
              <div class="color-pair">
                <input v-model="colors[item.key]" type="color" @input="previewLive" />
                <input
                  :value="colors[item.key]"
                  type="text"
                  maxlength="7"
                  spellcheck="false"
                  class="v-input ts-hex-input"
                  placeholder="#000000"
                  @input="handleHexInput(item.key, ($event.target as HTMLInputElement).value)"
                />
              </div>
            </label>
          </div>

          <div class="ts-appearance-box">
            <strong>{{ t('theme_studio.effects_title') }}</strong>
            <div class="ts-sliders">
              <label>
                {{ t('theme_studio.border_radius') }} ({{ activeProfile.appearance.borderRadiusPx }}px)
                <input
                  :value="activeProfile.appearance.borderRadiusPx"
                  type="range"
                  min="0"
                  max="24"
                  @input="
                    mutateActiveProfile((p) => ({
                      ...p,
                      appearance: { ...p.appearance, borderRadiusPx: Number(($event.target as HTMLInputElement).value) },
                    }))
                  "
                />
              </label>
              <label>
                {{ t('theme_studio.ui_scale') }} ({{ activeProfile.appearance.uiScalePct }}%)
                <input
                  :value="activeProfile.appearance.uiScalePct"
                  type="range"
                  min="85"
                  max="125"
                  @input="
                    mutateActiveProfile((p) => ({
                      ...p,
                      appearance: { ...p.appearance, uiScalePct: Number(($event.target as HTMLInputElement).value) },
                    }))
                  "
                />
              </label>
            </div>
            <div class="ts-optins">
              <label class="ts-check">
                <input
                  :checked="activeProfile.appearance.glassBlurEnabled"
                  type="checkbox"
                  @change="
                    mutateActiveProfile((p) => ({
                      ...p,
                      appearance: { ...p.appearance, glassBlurEnabled: ($event.target as HTMLInputElement).checked },
                    }))
                  "
                />
                <span>{{ t('theme_studio.glass_blur') }}</span>
              </label>
              <label class="ts-check">
                <input
                  :checked="activeProfile.appearance.adaptiveAccentEnabled"
                  type="checkbox"
                  @change="
                    mutateActiveProfile((p) => ({
                      ...p,
                      appearance: { ...p.appearance, adaptiveAccentEnabled: ($event.target as HTMLInputElement).checked },
                    }))
                  "
                />
                <span>{{ t('theme_studio.adaptive_accent') }}</span>
              </label>
            </div>
          </div>

          <div class="ts-foot">
            <button type="button" class="v-btn v-btn-primary" @click="saveAsTheme">
              <Save :size="14" /> {{ t('theme_studio.save_apply') }}
            </button>
          </div>
        </div>
      </div>
    </Transition>
  </Teleport>
</template>

<style scoped>
.studio-backdrop {
  position: fixed;
  inset: 0;
  background: rgba(5, 6, 12, 0.72);
  display: flex;
  align-items: center;
  justify-content: center;
  z-index: 120;
  padding: 1rem;
}
.theme-studio-modal {
  width: min(760px, 100%);
  max-height: 88vh;
  overflow-y: auto;
  display: flex;
  flex-direction: column;
  gap: 0.9rem;
}
.ts-head,
.ts-title,
.ts-top-row,
.ts-foot {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 0.75rem;
}
.ts-colors-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(195px, 1fr));
  gap: 0.55rem;
}
.ts-color-cell {
  display: flex;
  flex-direction: column;
  gap: 0.25rem;
  font-size: 0.78rem;
  padding: 0.45rem 0.6rem;
  border-radius: 8px;
  background: var(--vessel-bg-elevated);
}
.color-pair {
  display: flex;
  align-items: center;
  gap: 0.45rem;
}
.ts-hex-input {
  flex: 1;
  min-width: 0;
  height: 28px;
  padding: 0 0.45rem;
  font-family: ui-monospace, SFMono-Regular, Menlo, monospace;
  font-size: 0.78rem;
}
.ts-appearance-box {
  display: flex;
  flex-direction: column;
  gap: 0.55rem;
  padding: 0.75rem;
  border-radius: var(--vessel-radius);
  background: var(--vessel-bg-elevated);
}
.ts-sliders {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 0.75rem;
  font-size: 0.8rem;
}
.ts-sliders label {
  display: flex;
  flex-direction: column;
  gap: 0.25rem;
}
.ts-optins {
  display: flex;
  flex-wrap: wrap;
  gap: 1rem;
}
.ts-check {
  display: inline-flex;
  align-items: center;
  gap: 0.4rem;
  font-size: 0.82rem;
  cursor: pointer;
}
.ts-foot {
  justify-content: flex-end;
}
</style>
