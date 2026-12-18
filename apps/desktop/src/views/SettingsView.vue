<script setup lang="ts">
import { computed, onMounted, shallowRef } from 'vue'
import { ChevronDown, ChevronRight, Download, ExternalLink, FolderOpen, LayoutPanelLeft, Palette, RefreshCw, RotateCcw, Shield, Sliders, Sparkles, Upload } from 'lucide-vue-next'
import { isTauriRuntime, vesselApi } from '@/api/vessel'
import DebridSettingsSection from '@/components/settings/DebridSettingsSection.vue'
import SyncAndTrackersSection from '@/components/settings/SyncAndTrackersSection.vue'
import UiPreviewSkeleton from '@/components/settings/UiPreviewSkeleton.vue'
import { formatBytes, useAppUpdater } from '@/composables/useAppUpdater'
import { useI18n } from '@/composables/useI18n'
import { useStudio } from '@/composables/useStudio'
import { useTheme } from '@/composables/useTheme'
import { useUiPreferences } from '@/composables/useUiPreferences'
import { pushToast } from '@/composables/useVesselEvents'
import type { EngineInfo, NavPosition } from '@/types/vessel'

const { t, currentLang, availableLocales, getLocaleLabel, setLocale } = useI18n()
const { themes, activeThemeId, selectTheme, importTheme } = useTheme()
const { uiPreferences, navCustomizeMode, savePreferences, resetAllPreferences } = useUiPreferences()
const {
  studioEditMode,
  widgetStoreOpen,
  themeStudioOpen,
  automationModalOpen,
  tabsEnabled,
  tabSession,
  setTabsEnabled,
  setTabBarPosition,
  setBackgroundMediaMode,
} = useStudio()

const activeSettingsTab = shallowRef<'appearance' | 'interface' | 'playback' | 'integrations' | 'system'>('appearance')
const appearanceSectionExpanded = shallowRef(true)
const uiSectionExpanded = shallowRef(true)
const privacySectionExpanded = shallowRef(true)
const themeFileInputRef = shallowRef<HTMLInputElement | null>(null)
const backupFileInputRef = shallowRef<HTMLInputElement | null>(null)
const pendingBackupImportMode = shallowRef<'smart_merge' | 'reset_and_import'>('smart_merge')

const cwStyle = computed(() => ({
  layout: uiPreferences.value.continueWatchingStyle?.layout ?? 'landscape_backdrop',
  cardSize: uiPreferences.value.continueWatchingStyle?.cardSize ?? 'medium',
  progressStyle: uiPreferences.value.continueWatchingStyle?.progressStyle ?? 'thin_line',
  showEpisodeCode: uiPreferences.value.continueWatchingStyle?.showEpisodeCode ?? true,
  showRemainingTime: uiPreferences.value.continueWatchingStyle?.showRemainingTime ?? true,
  showPluginBadge: uiPreferences.value.continueWatchingStyle?.showPluginBadge ?? true,
  showQuickPlayIcon: uiPreferences.value.continueWatchingStyle?.showQuickPlayIcon ?? true,
}))

function patchCwStyle(patch: Partial<import('@/types/vessel').ContinueWatchingStyle>): void {
  uiPreferences.value.continueWatchingStyle = {
    ...cwStyle.value,
    ...patch,
  }
  void persistUi()
}

const effectiveNavPosition = computed<NavPosition>({
  get() {
    if (uiPreferences.value.shell.navPosition) return uiPreferences.value.shell.navPosition
    if (uiPreferences.value.shell.layout === 'top_navbar') return 'top'
    if (uiPreferences.value.shell.layout === 'floating_bottom') return 'bottom'
    return 'left'
  },
  set(pos: NavPosition) {
    uiPreferences.value.shell.navPosition = pos
    const curLayout = uiPreferences.value.shell.layout
    if ((pos === 'left' || pos === 'right') && (curLayout === 'top_navbar' || curLayout === 'floating_bottom')) {
      uiPreferences.value.shell.layout = 'expanded_sidebar'
    } else if (pos === 'top' && curLayout !== 'floating_bottom' && curLayout !== 'hidden') {
      uiPreferences.value.shell.layout = 'top_navbar'
    } else if (pos === 'bottom' && curLayout !== 'floating_bottom' && curLayout !== 'hidden') {
      uiPreferences.value.shell.layout = 'top_navbar'
    }
    void persistUi()
  },
})

function onNavLayoutChange(): void {
  const lay = uiPreferences.value.shell.layout
  if (lay === 'top_navbar') {
    if (effectiveNavPosition.value !== 'bottom') {
      uiPreferences.value.shell.navPosition = 'top'
    }
  } else if (lay === 'floating_bottom') {
    if (effectiveNavPosition.value !== 'top') {
      uiPreferences.value.shell.navPosition = 'bottom'
    }
  } else if (lay === 'expanded_sidebar' || lay === 'pinned_sidebar' || lay === 'collapsed_rail') {
    if (effectiveNavPosition.value !== 'right') {
      uiPreferences.value.shell.navPosition = 'left'
    }
  }
  void persistUi()
}
const {
  updateInfo,
  parsedNotes,
  checkingUpdate,
  downloadingUpdate,
  downloadProgress,
  autoCheckEnabled,
  lastCheckError,
  showUpdateModal,
  loadUpdatePreferences,
  checkForUpdates,
  toggleAutoCheck,
  downloadAndInstallUpdate,
} = useAppUpdater()

const engineInfo = shallowRef<EngineInfo | null>(null)
const alwaysProxy = shallowRef(false)
const metadataEnabled = shallowRef(true)
const tmdbApiKey = shallowRef('')
const simklClientId = shallowRef('')
const downloadDirInput = shallowRef('')
const themeJsonInput = shallowRef('')
const backupJsonInput = shallowRef('')
const includeSecretsInBackup = shallowRef(false)
const confirmResetImport = shallowRef(false)

const subtitlePreviewLineStyle = computed(() => {
  const subs = uiPreferences.value.subtitles
  const alpha = Math.max(0, Math.min(100, subs.backgroundOpacity ?? 72)) / 100
  const scaledSize = Math.round(Math.max(12, Math.min(34, (subs.fontSizePx ?? 28) * 0.68)))
  const fontFamilyMap: Record<string, string> = {
    'system-ui': 'system-ui, -apple-system, BlinkMacSystemFont, "Segoe UI", sans-serif',
    serif: 'Georgia, "Times New Roman", serif',
    monospace: '"JetBrains Mono", "SFMono-Regular", Menlo, monospace',
    rounded: '"Nunito", "SF Pro Rounded", system-ui, sans-serif',
  }
  const family = fontFamilyMap[subs.fontFamily] ?? (subs.fontFamily || fontFamilyMap['system-ui'])
  const outlineStyle = subs.outlineStyle ?? 'outline'
  const textShadow =
    outlineStyle === 'none'
      ? 'none'
      : outlineStyle === 'shadow'
        ? '0 2px 10px rgba(0, 0, 0, 0.95), 0 1px 3px rgba(0, 0, 0, 0.9)'
        : '0 2px 6px rgba(0,0,0,0.95), -1.5px -1.5px 0 rgba(0,0,0,0.88), 1.5px -1.5px 0 rgba(0,0,0,0.88), -1.5px 1.5px 0 rgba(0,0,0,0.88), 1.5px 1.5px 0 rgba(0,0,0,0.88)'
  return {
    fontSize: `${scaledSize}px`,
    fontFamily: family,
    color: subs.textColor || '#ffffff',
    fontWeight: subs.bold ? '700' : '500',
    backgroundColor: outlineStyle === 'none' ? 'transparent' : `rgba(8, 10, 16, ${alpha})`,
    textShadow,
  }
})

const subtitlePreviewStageOffset = computed(() => {
  const raw = uiPreferences.value.subtitles.bottomOffsetPx ?? 56
  return `${Math.max(8, Math.min(54, Math.round(raw * 0.24)))}px`
})

onMounted(async () => {
  if (!isTauriRuntime()) return
  try {
    const [info] = await Promise.all([vesselApi.getEngineInfo(), loadUpdatePreferences()])
    engineInfo.value = info
    alwaysProxy.value = info.alwaysProxy
    metadataEnabled.value = info.metadataEnabled
    downloadDirInput.value = info.downloadsDir
  } catch (err) {
    pushToast('error', String(err))
  }
})

async function chooseDownloadFolder(): Promise<void> {
  try {
    const picked = await vesselApi.pickDownloadDirectory()
    if (!picked) return
    const saved = await vesselApi.setDownloadDirectory(picked)
    downloadDirInput.value = saved
    if (engineInfo.value) {
      engineInfo.value = { ...engineInfo.value, downloadsDir: saved }
    }
    pushToast('info', `${t('settings.download_dir')}: ${saved}`)
  } catch (err) {
    pushToast('error', String(err))
  }
}

async function applyDownloadFolder(reset = false): Promise<void> {
  try {
    const target = reset ? null : downloadDirInput.value.trim() || null
    const saved = await vesselApi.setDownloadDirectory(target)
    downloadDirInput.value = saved
    if (engineInfo.value) {
      engineInfo.value = { ...engineInfo.value, downloadsDir: saved }
    }
    pushToast('info', `${t('settings.download_dir')}: ${saved}`)
  } catch (err) {
    pushToast('error', String(err))
  }
}

async function toggleAlwaysProxy(): Promise<void> {
  alwaysProxy.value = !alwaysProxy.value
  await vesselApi.setAlwaysProxy(alwaysProxy.value)
}

async function toggleMetadataEnabled(): Promise<void> {
  metadataEnabled.value = !metadataEnabled.value
  await vesselApi.setMetadataEnabled(metadataEnabled.value)
}

async function saveTmdbKey(): Promise<void> {
  try {
    await vesselApi.setTmdbApiKey(tmdbApiKey.value)
    tmdbApiKey.value = ''
    pushToast('info', 'Saved TMDB API key to SecretStore')
  } catch (err) {
    pushToast('error', String(err))
  }
}

async function saveSimklClientId(): Promise<void> {
  try {
    await vesselApi.setSimklClientId(simklClientId.value)
    simklClientId.value = ''
    pushToast('info', 'Saved Simkl Client ID to SecretStore')
  } catch (err) {
    pushToast('error', String(err))
  }
}

function triggerImportThemeFile(): void {
  themeFileInputRef.value?.click()
}

async function onThemeFileSelected(ev: Event): Promise<void> {
  const input = ev.target as HTMLInputElement
  const file = input.files?.[0]
  input.value = ''
  if (!file) return
  try {
    const text = await file.text()
    const spec = await importTheme(text)
    pushToast('info', `Tema içe aktarıldı: ${spec.name}`)
  } catch (err) {
    pushToast('error', String(err))
  }
}

async function persistUi(): Promise<void> {
  try {
    await savePreferences({ ...uiPreferences.value })
    pushToast('info', 'UI preferences saved')
  } catch (err) {
    pushToast('error', String(err))
  }
}

async function handleExportBackup(): Promise<void> {
  try {
    const exported = await vesselApi.exportBackupJson(includeSecretsInBackup.value)
    const blob = new Blob([exported], { type: 'application/json' })
    const url = URL.createObjectURL(blob)
    const a = document.createElement('a')
    a.href = url
    a.download = `vessel-backup-${new Date().toISOString().slice(0, 10)}.backup.vessel`
    document.body.appendChild(a)
    a.click()
    document.body.removeChild(a)
    URL.revokeObjectURL(url)
    pushToast('info', 'Yedek dosyası dışa aktarıldı.')
  } catch (err) {
    pushToast('error', String(err))
  }
}

function handleImportBackup(mode: 'smart_merge' | 'reset_and_import'): void {
  if (mode === 'reset_and_import' && !confirmResetImport.value) {
    confirmResetImport.value = true
    setTimeout(() => {
      confirmResetImport.value = false
    }, 3500)
    return
  }
  confirmResetImport.value = false
  pendingBackupImportMode.value = mode
  backupFileInputRef.value?.click()
}

async function onBackupFileSelected(ev: Event): Promise<void> {
  const input = ev.target as HTMLInputElement
  const file = input.files?.[0]
  input.value = ''
  if (!file) return
  try {
    const text = await file.text()
    await vesselApi.importBackupJson(text, pendingBackupImportMode.value)
    pushToast('info', `Yedek içe aktarıldı (${pendingBackupImportMode.value})`)
  } catch (err) {
    pushToast('error', String(err))
  }
}
</script>

<template>
  <div class="settings-shell">
    <section class="vessel-page-hero">
      <div class="vessel-page-hero-inner">
        <div>
          <p class="vessel-eyebrow">{{ t('page_hero.settings_eyebrow') }}</p>
          <h1 class="v-page-title">{{ t('settings.title') }}</h1>
        </div>
        <div style="display: flex; align-items: center; gap: 0.45rem">
          <button type="button" class="v-btn v-btn-sm" @click="resetAllPreferences">
            <RotateCcw :size="14" aria-hidden="true" /> {{ t('settings.reset_ui') }}
          </button>
        </div>
      </div>
    </section>

    <section class="settings-view v-page-container">
      <div class="settings-layout">
        <aside class="settings-sidebar" :aria-label="t('settings.title')">
          <button
            type="button"
            class="settings-tab-btn"
            :class="{ active: activeSettingsTab === 'appearance' }"
            @click="activeSettingsTab = 'appearance'; appearanceSectionExpanded = true"
          >
            <Palette :size="16" aria-hidden="true" />
            <span>{{ t('settings.appearance') }}</span>
          </button>
          <button
            type="button"
            class="settings-tab-btn"
            :class="{ active: activeSettingsTab === 'interface' }"
            @click="activeSettingsTab = 'interface'; uiSectionExpanded = true"
          >
            <Sliders :size="16" aria-hidden="true" />
            <span>{{ t('settings.ui_customization') }}</span>
          </button>
          <button
            type="button"
            class="settings-tab-btn"
            :class="{ active: activeSettingsTab === 'playback' }"
            @click="activeSettingsTab = 'playback'; privacySectionExpanded = true"
          >
            <Shield :size="16" aria-hidden="true" />
            <span>{{ t('settings.playback_privacy') }}</span>
          </button>
          <button
            type="button"
            class="settings-tab-btn"
            :class="{ active: activeSettingsTab === 'integrations' }"
            @click="activeSettingsTab = 'integrations'"
          >
            <Sparkles :size="16" aria-hidden="true" />
            <span>{{ t('settings.sync_integrations') }}</span>
          </button>
          <button
            type="button"
            class="settings-tab-btn"
            :class="{ active: activeSettingsTab === 'system' }"
            @click="activeSettingsTab = 'system'"
          >
            <Download :size="16" aria-hidden="true" />
            <span>{{ t('settings.backup') }} &amp; {{ t('settings.updates_title') }}</span>
          </button>
        </aside>

        <div class="settings-content">
    <div v-show="activeSettingsTab === 'appearance'" class="v-card section-card">
      <button
        type="button"
        class="section-accordion-head"
        :aria-expanded="appearanceSectionExpanded"
        @click="appearanceSectionExpanded = !appearanceSectionExpanded"
      >
        <div class="section-title-row" style="margin-bottom: 0">
          <Palette :size="18" class="section-icon" aria-hidden="true" />
          <h3>{{ t('settings.appearance') }} &amp; {{ t('settings.language') }}</h3>
        </div>
        <span class="accordion-meta">
          <ChevronDown v-if="appearanceSectionExpanded" :size="18" class="accordion-chevron" aria-hidden="true" />
          <ChevronRight v-else :size="18" class="accordion-chevron" aria-hidden="true" />
        </span>
      </button>

      <div v-show="appearanceSectionExpanded" class="section-accordion-body">
      <UiPreviewSkeleton
        mode="appearance"
        :ui-style="uiPreferences.shell.uiStyle || 'material3'"
        :density="uiPreferences.shell.density"
        :corner-style="uiPreferences.shell.cornerStyle"
      />

      <div class="v-setting-row">
        <div class="setting-copy">
          <strong>{{ t('settings.theme_label') }}</strong>
          <span class="v-muted">{{ t('settings.theme_desc') }}</span>
        </div>
        <select
          :aria-label="t('settings.theme_label')"
          :value="activeThemeId"
          class="v-select v-setting-control"
          @change="selectTheme(($event.target as HTMLSelectElement).value)"
        >
          <option v-for="th in themes" :key="th.id" :value="th.id">
            {{ th.name }} ({{ th.author }})
          </option>
        </select>
      </div>

      <div class="v-setting-row">
        <div class="setting-copy">
          <strong>{{ t('settings.locale_label') }}</strong>
          <span class="v-muted">{{ t('settings.locale_desc') }}</span>
        </div>
        <select
          :aria-label="t('settings.locale_label')"
          :value="currentLang"
          class="v-select v-setting-control"
          @change="setLocale(($event.target as HTMLSelectElement).value)"
        >
          <option v-for="code in availableLocales" :key="code" :value="code">
            {{ getLocaleLabel(code) }}
          </option>
        </select>
      </div>

      <input
        ref="themeFileInputRef"
        type="file"
        accept=".vessel,.json,application/json"
        style="display: none"
        @change="onThemeFileSelected"
      />
      <button type="button" class="v-btn v-btn-sm" @click="triggerImportThemeFile">
        <Upload :size="14" aria-hidden="true" /> {{ t('settings.import_theme') }}
      </button>

      <div class="v-setting-row">
        <div class="setting-copy">
          <strong>{{ t('studio.theme_studio') }}</strong>
          <span class="v-muted">
            {{ t('v066.appearance_theme_cards_desc') }}
          </span>
        </div>
        <div style="display: flex; flex-wrap: wrap; gap: 0.4rem">
          <button type="button" class="v-btn v-btn-sm" @click="themeStudioOpen = true">
            <Palette :size="13" aria-hidden="true" /> {{ t('studio.theme_studio') }}
          </button>
        </div>
      </div>

      <div class="v-setting-row">
        <div class="setting-copy">
          <strong>{{ t('v066.cw_style_title') }}</strong>
          <span class="v-muted">{{ t('v066.cw_style_desc') }}</span>
        </div>
      </div>
      <UiPreviewSkeleton mode="continue_watching" :cw-style="cwStyle" :corner-style="uiPreferences.shell.cornerStyle" />
      <div class="v-setting-row">
        <div class="setting-copy"><strong>{{ t('v066.cw_layout') }}</strong></div>
        <select
          :value="cwStyle.layout"
          aria-label="Continue watching layout"
          class="v-select v-setting-control"
          @change="patchCwStyle({ layout: ($event.target as HTMLSelectElement).value as any })"
        >
          <option value="landscape_backdrop">{{ t('v066.cw_layout_landscape') }}</option>
          <option value="portrait_poster">{{ t('v066.cw_layout_portrait') }}</option>
          <option value="compact_strip">{{ t('v066.cw_layout_compact') }}</option>
        </select>
      </div>
      <div class="v-setting-row">
        <div class="setting-copy"><strong>{{ t('v066.cw_size') }}</strong></div>
        <select
          :value="cwStyle.cardSize"
          aria-label="Continue watching size"
          class="v-select v-setting-control"
          @change="patchCwStyle({ cardSize: ($event.target as HTMLSelectElement).value as any })"
        >
          <option value="small">{{ t('v066.cw_size_small') }}</option>
          <option value="medium">{{ t('v066.cw_size_medium') }}</option>
          <option value="large">{{ t('v066.cw_size_large') }}</option>
        </select>
      </div>
      <div class="v-setting-row">
        <div class="setting-copy"><strong>{{ t('v066.cw_progress_style') }}</strong></div>
        <select
          :value="cwStyle.progressStyle"
          aria-label="Continue watching progress style"
          class="v-select v-setting-control"
          @change="patchCwStyle({ progressStyle: ($event.target as HTMLSelectElement).value as any })"
        >
          <option value="thin_line">{{ t('v066.cw_progress_thin') }}</option>
          <option value="thick_bar">{{ t('v066.cw_progress_thick') }}</option>
          <option value="percent_badge">{{ t('v066.cw_progress_badge') }}</option>
        </select>
      </div>
      <div class="v-setting-row">
        <span class="setting-copy"><strong>{{ t('v066.cw_badges_title') }}</strong></span>
        <div style="display: flex; flex-wrap: wrap; gap: 0.75rem; align-items: center;">
          <label class="v-switch"><input :checked="cwStyle.showEpisodeCode" type="checkbox" class="v-switch-input" @change="patchCwStyle({ showEpisodeCode: ($event.target as HTMLInputElement).checked })" /><span class="v-switch-track" /><span>{{ t('v066.cw_badge_episode') }}</span></label>
          <label class="v-switch"><input :checked="cwStyle.showRemainingTime" type="checkbox" class="v-switch-input" @change="patchCwStyle({ showRemainingTime: ($event.target as HTMLInputElement).checked })" /><span class="v-switch-track" /><span>{{ t('v066.cw_badge_remaining') }}</span></label>
          <label class="v-switch"><input :checked="cwStyle.showPluginBadge" type="checkbox" class="v-switch-input" @change="patchCwStyle({ showPluginBadge: ($event.target as HTMLInputElement).checked })" /><span class="v-switch-track" /><span>{{ t('v066.cw_badge_plugin') }}</span></label>
          <label class="v-switch"><input :checked="cwStyle.showQuickPlayIcon" type="checkbox" class="v-switch-input" @change="patchCwStyle({ showQuickPlayIcon: ($event.target as HTMLInputElement).checked })" /><span class="v-switch-track" /><span>{{ t('v066.cw_badge_play') }}</span></label>
        </div>
      </div>

      <div class="v-setting-row">
        <div class="setting-copy">
          <strong>{{ t('settings.ui_style') }}</strong>
          <span class="v-muted">{{ t('settings.ui_style_desc') }}</span>
        </div>
        <select
          :value="uiPreferences.shell.uiStyle || 'material3'"
          :aria-label="t('settings.ui_style')"
          class="v-select v-setting-control"
          @change="
            uiPreferences.shell.uiStyle = ($event.target as HTMLSelectElement).value as 'material3' | 'classic';
            persistUi()
          "
        >
          <option value="material3">{{ t('settings.ui_style_material3') }}</option>
          <option value="classic">{{ t('settings.ui_style_classic') }}</option>
        </select>
      </div>
      </div>
    </div>

    <div v-show="activeSettingsTab === 'interface'" class="v-card section-card">
      <button
        type="button"
        class="section-accordion-head"
        :aria-expanded="uiSectionExpanded"
        @click="uiSectionExpanded = !uiSectionExpanded"
      >
        <div class="section-title-row" style="margin-bottom: 0">
          <Sliders :size="18" class="section-icon" aria-hidden="true" />
          <h3>{{ t('settings.ui_customization') }}</h3>
        </div>
        <span class="accordion-meta">
          <ChevronDown v-if="uiSectionExpanded" :size="18" class="accordion-chevron" aria-hidden="true" />
          <ChevronRight v-else :size="18" class="accordion-chevron" aria-hidden="true" />
        </span>
      </button>

      <div v-show="uiSectionExpanded" class="section-accordion-body">

      <div class="v-setting-row">
        <div class="setting-copy">
          <strong>{{ t('settings.hero_banner') }}</strong>
          <span class="v-muted">{{ t('settings.hero_banner_desc') }}</span>
        </div>
        <select
          v-model="uiPreferences.home.heroBanner"
          :aria-label="t('settings.hero_banner')"
          class="v-select v-setting-control"
          @change="persistUi"
        >
          <option value="full">{{ t('settings.hero_full') }}</option>
          <option value="compact">{{ t('settings.hero_compact') }}</option>
          <option value="hidden">{{ t('settings.hero_hidden') }}</option>
        </select>
      </div>

      <div class="v-setting-row">
        <span class="setting-copy"><strong>{{ t('settings.hero_trailer') }}</strong></span>
        <label class="v-switch">
          <input
            v-model="uiPreferences.home.heroAutoPlayTrailer"
            type="checkbox"
            class="v-switch-input"
            @change="persistUi"
          />
          <span class="v-switch-track" aria-hidden="true" />
        </label>
      </div>

      <div class="v-setting-row">
        <span class="setting-copy"><strong>{{ t('settings.details_trailer') }}</strong></span>
        <label class="v-switch">
          <input
            v-model="uiPreferences.details.autoPlayTrailer"
            type="checkbox"
            class="v-switch-input"
            @change="persistUi"
          />
          <span class="v-switch-track" aria-hidden="true" />
        </label>
      </div>

      <div class="v-setting-row">
        <div class="setting-copy">
          <strong>{{ t('settings.home_section_view') }}</strong>
        </div>
        <select
          v-model="uiPreferences.home.sectionViewMode"
          :aria-label="t('settings.home_section_view')"
          class="v-select v-setting-control"
          @change="persistUi"
        >
          <option value="rail">{{ t('home.view_rail') }}</option>
          <option value="grid">{{ t('home.view_grid') }}</option>
          <option value="compact_list">{{ t('home.view_compact_list') }}</option>
        </select>
      </div>

      <div class="v-setting-row">
        <div class="setting-copy">
          <strong>{{ t('settings.startup_tab') }}</strong>
        </div>
        <select
          v-model="uiPreferences.shell.startTab"
          :aria-label="t('settings.startup_tab')"
          class="v-select v-setting-control"
          @change="persistUi"
        >
          <option value="home">{{ t('nav.home') }}</option>
          <option value="search">{{ t('nav.search') }}</option>
          <option value="library">{{ t('nav.library') }}</option>
          <option value="live_tv">{{ t('nav.live_tv') }}</option>
          <option value="last_visited">{{ t('settings.start_tab_last_visited') }}</option>
        </select>
      </div>

      <div class="v-setting-row">
        <div class="setting-copy">
          <strong>{{ t('settings.nav_position') }}</strong>
          <span class="v-muted">{{ t('settings.nav_position_desc') }}</span>
        </div>
        <select
          v-model="effectiveNavPosition"
          :aria-label="t('settings.nav_position')"
          class="v-select v-setting-control"
        >
          <option value="left">{{ t('settings.pos_left') }}</option>
          <option value="right">{{ t('settings.pos_right') }}</option>
          <option value="top">{{ t('settings.pos_top') }}</option>
          <option value="bottom">{{ t('settings.pos_bottom') }}</option>
        </select>
      </div>

      <UiPreviewSkeleton
        mode="navigation"
        :nav-position="effectiveNavPosition"
        :corner-style="uiPreferences.shell.cornerStyle"
      />

      <div class="v-setting-row">
        <div class="setting-copy">
          <strong>{{ t('settings.nav_layout') }}</strong>
          <span class="v-muted">{{ t('settings.nav_layout_desc') }}</span>
        </div>
        <select
          v-model="uiPreferences.shell.layout"
          :aria-label="t('settings.nav_layout')"
          class="v-select v-setting-control"
          @change="onNavLayoutChange"
        >
          <option value="expanded_sidebar">{{ t('settings.layout_floating') }}</option>
          <option value="pinned_sidebar">{{ t('settings.layout_pinned') }}</option>
          <option value="floating_bottom">{{ t('settings.layout_floating_bottom') }}</option>
          <option value="collapsed_rail">{{ t('settings.layout_compact') }}</option>
          <option value="top_navbar">{{ t('settings.layout_top') }}</option>
          <option value="hidden">{{ t('settings.layout_hidden') }}</option>
        </select>
      </div>

      <div class="v-setting-row">
        <div class="setting-copy">
          <strong>{{ t('settings.customize_navbar') }}</strong>
          <span class="v-muted">{{ t('settings.customize_navbar_desc') }}</span>
        </div>
        <button
          type="button"
          class="v-btn v-btn-sm"
          :class="navCustomizeMode ? 'v-btn-primary' : ''"
          @click="navCustomizeMode = !navCustomizeMode"
        >
          <LayoutPanelLeft :size="14" aria-hidden="true" />
          {{ navCustomizeMode ? t('settings.customize_navbar_done') : t('settings.customize_navbar') }}
        </button>
      </div>

      <div class="v-setting-row">
        <div class="setting-copy">
          <strong>{{ t('studio.bento_studio') }}</strong>
          <span class="v-muted">{{ t('studio.bento_studio_desc') }}</span>
        </div>
        <button
          type="button"
          class="v-btn v-btn-sm"
          :class="studioEditMode ? 'v-btn-primary' : ''"
          @click="studioEditMode = !studioEditMode"
        >
          {{ studioEditMode ? t('studio.edit_mode_on') : t('studio.edit_mode_off') }}
        </button>
      </div>

      <div class="v-setting-row">
        <div class="setting-copy">
          <strong>{{ t('studio.desktop_tabs') }}</strong>
          <span class="v-muted">{{ t('studio.desktop_tabs_desc') }}</span>
        </div>
        <label class="v-switch">
          <input
            :checked="tabsEnabled"
            type="checkbox"
            class="v-switch-input"
            @change="setTabsEnabled(($event.target as HTMLInputElement).checked)"
          />
          <span class="v-switch-track" aria-hidden="true" />
        </label>
      </div>

      <div v-if="tabsEnabled" class="v-setting-row">
        <div class="setting-copy">
          <strong>Sekme Çubuğu Konumu</strong>
          <span class="v-muted">Üst sekme şeridi veya dikey sol çubuk içi yerleşim.</span>
        </div>
        <select
          :value="tabSession.tabBarPosition"
          aria-label="Tab bar position"
          class="v-select v-setting-control"
          @change="setTabBarPosition(($event.target as HTMLSelectElement).value as 'top' | 'vertical_in_nav')"
        >
          <option value="top">Üst Sekme Çubuğu</option>
          <option value="vertical_in_nav">Sol Çubuk İçi (Dikey)</option>
        </select>
      </div>

      <div v-if="tabsEnabled" class="v-setting-row">
        <div class="setting-copy">
          <strong>Arka Plan Sekme Medya Modu</strong>
          <span class="v-muted">Oynatıcıdan başka sekmeye geçildiğinde videonun davranışı.</span>
        </div>
        <select
          :value="tabSession.backgroundMediaMode"
          aria-label="Background media mode"
          class="v-select v-setting-control"
          @change="setBackgroundMediaMode(($event.target as HTMLSelectElement).value as 'mini_preview' | 'music_bar' | 'pause')"
        >
          <option value="mini_preview">Sürüklenebilir Mini Önizleme</option>
          <option value="music_bar">Sadece Ses Yönetim Çubuğu</option>
          <option value="pause">Sekmeden Çıkınca Duraklat</option>
        </select>
      </div>

      <div class="v-setting-row">
        <div class="setting-copy">
          <strong>{{ t('settings.density') }}</strong>
          <span class="v-muted">{{ t('settings.density_desc') }}</span>
        </div>
        <select
          v-model="uiPreferences.shell.density"
          :aria-label="t('settings.density')"
          class="v-select v-setting-control"
        >
          <option value="compact">{{ t('settings.density_compact') }}</option>
          <option value="comfortable">{{ t('settings.density_comfortable') }}</option>
          <option value="spacious">{{ t('settings.density_spacious') }}</option>
        </select>
      </div>

      <div class="v-setting-row">
        <div class="setting-copy">
          <strong>{{ t('settings.corner_style') }}</strong>
          <span class="v-muted">{{ t('settings.corner_desc') }}</span>
        </div>
        <select
          v-model="uiPreferences.shell.cornerStyle"
          :aria-label="t('settings.corner_style')"
          class="v-select v-setting-control"
        >
          <option value="sharp">{{ t('settings.corner_sharp') }}</option>
          <option value="rounded">{{ t('settings.corner_rounded') }}</option>
          <option value="pill">{{ t('settings.corner_pill') }}</option>
        </select>
      </div>

      <div class="v-setting-row">
        <div class="setting-copy">
          <strong>{{ t('settings.play_click') }}</strong>
          <span class="v-muted">{{ t('settings.play_click_desc') }}</span>
        </div>
        <select
          v-model="uiPreferences.playback.clickBehavior"
          :aria-label="t('settings.play_click')"
          class="v-select v-setting-control"
        >
          <option value="quick_start_best">{{ t('settings.play_quick') }}</option>
          <option value="always_ask_source">{{ t('settings.play_ask') }}</option>
        </select>
      </div>

      <div class="v-setting-row">
        <div class="setting-copy">
          <strong>{{ t('settings.completion_remaining_min') }}</strong>
          <span class="v-muted">{{ t('settings.completion_remaining_min_desc') }}</span>
        </div>
        <select
          v-model.number="uiPreferences.playback.completionRemainingMinutes"
          :aria-label="t('settings.completion_remaining_min')"
          class="v-select v-setting-control"
        >
          <option :value="0">{{ t('settings.completion_remaining_off') }}</option>
          <option v-for="m in [1, 2, 3, 4, 5, 8, 10]" :key="m" :value="m">
            {{ m }} {{ t('common.minutes_short') }}
          </option>
        </select>
      </div>

      <div class="v-setting-row">
        <div class="setting-copy">
          <strong>{{ t('settings.auto_delete_watched_downloads') }}</strong>
          <span class="v-muted">{{ t('settings.auto_delete_watched_downloads_desc') }}</span>
        </div>
        <label class="v-switch">
          <input v-model="uiPreferences.playback.autoDeleteWatchedDownloads" type="checkbox" class="v-switch-input" />
          <span class="v-switch-track" aria-hidden="true" />
        </label>
      </div>

      <div class="v-setting-row">
        <div class="setting-copy">
          <strong>{{ t('settings.show_search_trends') }}</strong>
          <span class="v-muted">{{ t('settings.show_search_trends_desc') }}</span>
        </div>
        <label class="v-switch">
          <input v-model="uiPreferences.showSearchTrends" type="checkbox" class="v-switch-input" />
          <span class="v-switch-track" aria-hidden="true" />
        </label>
      </div>

      <div class="v-setting-row">
        <span class="setting-copy"><strong>{{ t('settings.show_plugin_badge') }}</strong></span>
        <label class="v-switch">
          <input v-model="uiPreferences.cards.showPluginBadge" type="checkbox" class="v-switch-input" />
          <span class="v-switch-track" aria-hidden="true" />
        </label>
      </div>

      <div class="v-setting-row">
        <span class="setting-copy"><strong>{{ t('settings.show_rating_chip') }}</strong></span>
        <label class="v-switch">
          <input v-model="uiPreferences.cards.showRating" type="checkbox" class="v-switch-input" />
          <span class="v-switch-track" aria-hidden="true" />
        </label>
      </div>

      <div class="v-setting-row">
        <div class="setting-copy">
          <strong>{{ t('settings.card_aspect_ratio') }}</strong>
          <span class="v-muted">{{ t('settings.card_aspect_ratio_desc') }}</span>
        </div>
        <select
          v-model="uiPreferences.cards.aspectRatio"
          :aria-label="t('settings.card_aspect_ratio')"
          class="v-select v-setting-control"
          @change="persistUi"
        >
          <option value="poster_2x3">{{ t('settings.ratio_2x3') }}</option>
          <option value="portrait_3x4">{{ t('settings.ratio_3x4') }}</option>
          <option value="portrait_4x5">{{ t('settings.ratio_4x5') }}</option>
          <option value="square">{{ t('settings.ratio_1x1') }}</option>
          <option value="classic_4x3">{{ t('settings.ratio_4x3') }}</option>
          <option value="wide_16x9">{{ t('settings.ratio_16x9') }}</option>
          <option value="cinema_21x9">{{ t('settings.ratio_21x9') }}</option>
        </select>
      </div>

      <div class="v-setting-row">
        <div class="setting-copy">
          <strong>{{ t('settings.card_size') }}</strong>
          <span class="v-muted">{{ uiPreferences.cards.scalePercent ?? 100 }}%</span>
        </div>
        <input
          v-model.number="uiPreferences.cards.scalePercent"
          type="range"
          min="70"
          max="150"
          step="5"
          class="v-setting-control sub-range"
          @change="persistUi"
        />
      </div>

      <div class="v-setting-row">
        <span class="setting-copy"><strong>{{ t('settings.spoiler_free') }}</strong></span>
        <label class="v-switch">
          <input
            v-model="uiPreferences.details.hideEpisodeOverviews"
            type="checkbox"
            class="v-switch-input"
          />
          <span class="v-switch-track" aria-hidden="true" />
        </label>
      </div>

      <div class="v-setting-row">
        <div class="setting-copy">
          <strong>{{ t('settings.natural_scroll') }}</strong>
          <span class="v-muted">{{ t('settings.natural_scroll_desc') }}</span>
        </div>
        <label class="v-switch">
          <input
            v-model="uiPreferences.playback.naturalTouchpadScroll"
            type="checkbox"
            class="v-switch-input"
            @change="persistUi"
          />
          <span class="v-switch-track" aria-hidden="true" />
        </label>
      </div>

      <div class="v-setting-row">
        <span class="setting-copy"><strong>{{ t('settings.custom_css') }}</strong></span>
        <label class="v-switch">
          <input
            v-model="uiPreferences.advanced.customCssEnabled"
            type="checkbox"
            class="v-switch-input"
          />
          <span class="v-switch-track" aria-hidden="true" />
        </label>
      </div>

      <textarea
        v-if="uiPreferences.advanced.customCssEnabled"
        v-model="uiPreferences.advanced.customCss"
        aria-label="Custom CSS"
        rows="4"
        class="v-textarea"
        placeholder="/* Custom CSS injected safely on desktop */"
      />

      <div class="sub-prefs-box">
        <h4 class="sub-prefs-title">{{ t('settings.subtitles_title') }}</h4>

        <div class="sub-preview-stage" :style="{ paddingBottom: subtitlePreviewStageOffset }">
          <span class="sub-preview-badge">{{ t('subtitles.preview_title') }}</span>
          <span class="sub-preview-line" :style="subtitlePreviewLineStyle">
            {{ t('subtitles.preview_sample') }}
          </span>
        </div>

        <div class="v-setting-row">
          <div class="setting-copy">
            <strong>{{ t('subtitles.font_size') }}</strong>
            <span class="v-muted">{{ uiPreferences.subtitles.fontSizePx }}px</span>
          </div>
          <input
            v-model.number="uiPreferences.subtitles.fontSizePx"
            type="range"
            min="16"
            max="52"
            step="2"
            class="v-setting-control sub-range"
          />
        </div>

        <div class="v-setting-row">
          <div class="setting-copy">
            <strong>{{ t('subtitles.bottom_offset') }}</strong>
            <span class="v-muted">{{ uiPreferences.subtitles.bottomOffsetPx }}px</span>
          </div>
          <input
            v-model.number="uiPreferences.subtitles.bottomOffsetPx"
            type="range"
            min="16"
            max="220"
            step="4"
            class="v-setting-control sub-range"
          />
        </div>

        <div class="v-setting-row">
          <div class="setting-copy">
            <strong>{{ t('subtitles.bg_opacity') }}</strong>
            <span class="v-muted">{{ uiPreferences.subtitles.backgroundOpacity }}%</span>
          </div>
          <input
            v-model.number="uiPreferences.subtitles.backgroundOpacity"
            type="range"
            min="0"
            max="100"
            step="5"
            class="v-setting-control sub-range"
          />
        </div>

        <div class="v-setting-row">
          <span class="setting-copy"><strong>{{ t('subtitles.font_family') }}</strong></span>
          <select
            v-model="uiPreferences.subtitles.fontFamily"
            :aria-label="t('subtitles.font_family')"
            class="v-select v-setting-control"
          >
            <option value="system-ui">System Sans</option>
            <option value="rounded">Rounded</option>
            <option value="serif">Serif</option>
            <option value="monospace">Monospace</option>
          </select>
        </div>

        <div class="v-setting-row">
          <span class="setting-copy"><strong>{{ t('subtitles.outline_style') }}</strong></span>
          <select
            v-model="uiPreferences.subtitles.outlineStyle"
            :aria-label="t('subtitles.outline_style')"
            class="v-select v-setting-control"
          >
            <option value="outline">{{ t('subtitles.style_outline') }}</option>
            <option value="shadow">{{ t('subtitles.style_shadow') }}</option>
            <option value="box">{{ t('subtitles.style_box') }}</option>
            <option value="none">{{ t('subtitles.style_none') }}</option>
          </select>
        </div>

        <div class="v-setting-row">
          <span class="setting-copy"><strong>{{ t('subtitles.text_color') }}</strong></span>
          <div class="sub-color-row v-setting-control">
            <button
              v-for="clr in ['#ffffff', '#fde047', '#67e8f9', '#f9a8d4', '#a7f3d0']"
              :key="clr"
              type="button"
              class="sub-color-swatch"
              :style="{ backgroundColor: clr }"
              :class="{ active: uiPreferences.subtitles.textColor.toLowerCase() === clr }"
              :aria-label="clr"
              @click="uiPreferences.subtitles.textColor = clr"
            />
          </div>
        </div>

        <div class="v-setting-row">
          <span class="setting-copy"><strong>{{ t('subtitles.bold') }}</strong></span>
          <label class="v-switch">
            <input v-model="uiPreferences.subtitles.bold" type="checkbox" class="v-switch-input" />
            <span class="v-switch-track" aria-hidden="true" />
          </label>
        </div>
      </div>

      <button type="button" class="v-btn v-btn-primary" @click="persistUi">
        {{ t('common.save') }}
      </button>
      </div>
    </div>

    <div v-show="activeSettingsTab === 'playback'" class="v-card section-card">
      <button
        type="button"
        class="section-accordion-head"
        :aria-expanded="privacySectionExpanded"
        @click="privacySectionExpanded = !privacySectionExpanded"
      >
        <div class="section-title-row" style="margin-bottom: 0">
          <Shield :size="18" class="section-icon" aria-hidden="true" />
          <h3>{{ t('settings.playback_privacy') }}</h3>
        </div>
        <span class="accordion-meta">
          <ChevronDown v-if="privacySectionExpanded" :size="18" class="accordion-chevron" aria-hidden="true" />
          <ChevronRight v-else :size="18" class="accordion-chevron" aria-hidden="true" />
        </span>
      </button>

      <div v-show="privacySectionExpanded" class="section-accordion-body">

      <div class="v-setting-row">
        <div class="setting-copy">
          <strong>{{ t('settings.always_proxy') }}</strong>
          <span class="v-muted">Route direct MP4/MKV streams through local 127.0.0.1 proxy</span>
        </div>
        <label class="v-switch">
          <input
            :checked="alwaysProxy"
            type="checkbox"
            class="v-switch-input"
            @change="toggleAlwaysProxy"
          />
          <span class="v-switch-track" aria-hidden="true" />
        </label>
      </div>

      <div class="v-setting-row">
        <div class="setting-copy">
          <strong>{{ t('settings.metadata_enabled') }}</strong>
          <span class="v-muted">{{ t('settings.metadata_desc') }}</span>
        </div>
        <label class="v-switch">
          <input
            :checked="metadataEnabled"
            type="checkbox"
            class="v-switch-input"
            @change="toggleMetadataEnabled"
          />
          <span class="v-switch-track" aria-hidden="true" />
        </label>
      </div>

      <div class="inline-row">
        <input
          v-model="tmdbApiKey"
          type="password"
          name="tmdbApiKey"
          autocomplete="off"
          aria-label="TMDB API Key"
          class="v-input"
          :placeholder="t('settings.tmdb_key')"
        />
        <button type="button" class="v-btn" @click="saveTmdbKey">{{ t('settings.save_api_key') }}</button>
      </div>

      <div class="inline-row">
        <input
          v-model="simklClientId"
          type="password"
          name="simklClientId"
          autocomplete="off"
          aria-label="Simkl Client ID"
          class="v-input"
          :placeholder="t('settings.simkl_client_id')"
        />
        <button type="button" class="v-btn" @click="saveSimklClientId">{{ t('settings.save_api_key') }}</button>
      </div>

      <div class="download-dir-block">
        <div class="setting-copy">
          <strong>{{ t('settings.download_dir') }}</strong>
          <span class="v-muted">{{ t('settings.download_dir_desc') }}</span>
        </div>
        <div class="inline-row">
          <input
            v-model="downloadDirInput"
            type="text"
            name="downloadDir"
            autocomplete="off"
            :aria-label="t('settings.download_dir')"
            class="v-input"
          />
          <button type="button" class="v-btn" @click="chooseDownloadFolder">
            <FolderOpen :size="14" aria-hidden="true" /> {{ t('settings.choose_folder') }}
          </button>
          <button type="button" class="v-btn v-btn-primary" @click="applyDownloadFolder(false)">
            {{ t('common.save') }}
          </button>
          <button type="button" class="v-btn" @click="applyDownloadFolder(true)">
            {{ t('common.reset') }}
          </button>
        </div>
      </div>

      <div v-if="engineInfo" class="v-muted paths-info">
        <span>Root: <code>{{ engineInfo.rootDir }}</code></span> ·
        <span>Proxy: <code>{{ engineInfo.proxyBaseUrl }}</code></span>
      </div>
      </div>
    </div>

    <div v-show="activeSettingsTab === 'integrations'" class="settings-stack-group">
      <DebridSettingsSection />
      <SyncAndTrackersSection />
    </div>

    <div v-show="activeSettingsTab === 'system'" class="settings-stack-group">
    <div class="v-card section-card">
      <div class="section-title-row">
        <Download :size="18" class="section-icon" aria-hidden="true" />
        <h3>{{ t('settings.backup') }}</h3>
      </div>

      <div class="v-setting-row">
        <span class="setting-copy">
          <strong>{{ t('settings.backup_secrets') }}</strong>
          <span class="v-muted">{{ t('settings.backup_secrets_desc') }}</span>
        </span>
        <label class="v-switch">
          <input v-model="includeSecretsInBackup" type="checkbox" class="v-switch-input" />
          <span class="v-switch-track" aria-hidden="true" />
        </label>
      </div>

      <div class="inline-row">
        <button type="button" class="v-btn" @click="handleExportBackup">
          {{ t('settings.export_backup') }}
        </button>
        <button type="button" class="v-btn v-btn-primary" @click="handleImportBackup('smart_merge')">
          <Upload :size="14" aria-hidden="true" /> {{ t('settings.import_smart_merge') }}
        </button>
        <button type="button" class="v-btn v-btn-danger" @click="handleImportBackup('reset_and_import')">
          <Upload :size="14" aria-hidden="true" /> {{ confirmResetImport ? t('common.confirm') : t('settings.import_reset') }}
        </button>
      </div>
      <input
        ref="backupFileInputRef"
        type="file"
        accept=".vessel,.json,application/json"
        style="display: none"
        @change="onBackupFileSelected"
      />
    </div>

    <div class="v-card section-card">
      <div class="section-title-row">
        <Sliders :size="18" class="section-icon" aria-hidden="true" />
        <h3>{{ t('v066.shortcuts_title') }}</h3>
      </div>
      <div class="v-setting-row">
        <div class="setting-copy">
          <strong>{{ t('v066.shortcuts_title') }}</strong>
          <span class="v-muted">{{ t('v066.shortcuts_desc') }}</span>
        </div>
        <button type="button" class="v-btn v-btn-sm v-btn-primary" @click="automationModalOpen = true">
          {{ t('v066.shortcuts_manage') }}
        </button>
      </div>
    </div>

    <div class="v-card section-card">
      <div class="section-title-row">
        <Sparkles :size="18" class="section-icon" aria-hidden="true" />
        <h3>{{ t('settings.updates_title') }}</h3>
      </div>

      <div class="v-setting-row">
        <div class="setting-copy">
          <strong>{{ t('settings.updates_auto') }}</strong>
          <span class="v-muted">{{ t('settings.updates_auto_desc') }}</span>
        </div>
        <label class="v-switch">
          <input
            :checked="autoCheckEnabled"
            type="checkbox"
            class="v-switch-input"
            @change="toggleAutoCheck(!autoCheckEnabled)"
          />
          <span class="v-switch-track" aria-hidden="true" />
        </label>
      </div>

      <div class="inline-row">
        <button
          type="button"
          class="v-btn v-btn-primary"
          :disabled="checkingUpdate"
          @click="checkForUpdates(false)"
        >
          <RefreshCw :size="14" :class="{ spin: checkingUpdate }" aria-hidden="true" />
          {{ checkingUpdate ? t('settings.checking_updates') : t('settings.check_updates') }}
        </button>
        <button
          v-if="updateInfo?.updateAvailable"
          type="button"
          class="v-btn v-btn-accent"
          @click="showUpdateModal = true"
        >
          <Download :size="14" aria-hidden="true" />
          {{ t('v066.open_update_modal') }} (v{{ updateInfo.latestVersion }})
        </button>
        <span class="v-muted update-status-line">
          <template v-if="updateInfo">
            {{ t('settings.current_latest_ver', { current: `v${updateInfo.currentVersion}`, latest: `v${updateInfo.latestVersion}` }) }}
          </template>
          <template v-else>Repository: <code>falsisdev/vessel</code></template>
        </span>
      </div>

      <p v-if="lastCheckError" class="update-error-line">{{ lastCheckError }}</p>

      <div v-if="updateInfo" class="release-notes-box">
        <div class="release-notes-head">
          <strong>
            {{ updateInfo.releaseName || `Vessel ${updateInfo.tagName}` }}
          </strong>
          <span
            class="v-badge"
            :class="updateInfo.updateAvailable ? 'v-badge-accent' : 'v-badge-success'"
          >
            {{ updateInfo.updateAvailable ? t('settings.update_available') : t('settings.up_to_date') }}
          </span>
        </div>

        <p v-if="updateInfo.assetName" class="v-muted update-pending-note">
          <code>{{ updateInfo.assetName }}</code>
        </p>

        <div v-if="downloadingUpdate && downloadProgress" class="update-progress-wrap">
          <div class="inline-row">
            <span class="v-muted">
              {{ t('settings.downloading_update', { file: downloadProgress.fileName, percent: downloadProgress.percent ?? 0 }) }}
            </span>
          </div>
          <div class="update-progress-track">
            <div
              class="update-progress-fill"
              :style="{ width: `${downloadProgress.percent ?? 8}%` }"
            />
          </div>
        </div>

        <p v-if="updateInfo.updateAvailable && !updateInfo.downloadUrl" class="v-muted update-pending-note">
          {{ t('settings.update_asset_pending') }}
        </p>

        <div class="inline-row">
          <button
            v-if="updateInfo.updateAvailable && updateInfo.downloadUrl"
            type="button"
            class="v-btn v-btn-primary v-btn-sm"
            :disabled="downloadingUpdate"
            @click="downloadAndInstallUpdate"
          >
            <Download :size="14" aria-hidden="true" />
            {{ t('settings.install_update', { asset: updateInfo.assetName }) }}
            <template v-if="updateInfo.assetSizeBytes">
              ({{ formatBytes(updateInfo.assetSizeBytes) }})
            </template>
          </button>
          <button
            type="button"
            class="v-btn v-btn-sm"
            @click="vesselApi.openExternalUrl(updateInfo.htmlUrl)"
          >
            <ExternalLink :size="14" aria-hidden="true" />
            {{ t('settings.open_releases') }}
          </button>
        </div>
      </div>
    </div>
    </div>
        </div>
      </div>
  </section>
  </div>
</template>

<style scoped>
.settings-view {
  max-width: 1280px;
}

.settings-layout {
  display: grid;
  grid-template-columns: 244px minmax(0, 1fr);
  gap: 1.5rem;
  align-items: start;
}

.settings-sidebar {
  position: sticky;
  top: 76px;
  display: flex;
  flex-direction: column;
  gap: 0.3rem;
  padding: 0.55rem;
  border-radius: var(--vessel-radius-lg);
  background: var(--vessel-bg-surface);
  border: 1px solid var(--vessel-border);
}

.settings-tab-btn {
  display: flex;
  align-items: center;
  gap: 0.65rem;
  width: 100%;
  padding: 0.62rem 0.85rem;
  border: 1px solid transparent;
  border-radius: var(--vessel-radius);
  background: transparent;
  color: var(--vessel-text-muted);
  font-size: 0.84rem;
  font-weight: 500;
  text-align: left;
  cursor: pointer;
  transition: background 120ms ease, color 120ms ease, border-color 120ms ease;
}

.settings-tab-btn:hover {
  color: var(--vessel-text-primary);
  background: var(--vessel-bg-elevated);
}

.settings-tab-btn.active {
  color: var(--vessel-accent);
  background: color-mix(in srgb, var(--vessel-accent) 12%, transparent);
  border-color: color-mix(in srgb, var(--vessel-accent) 34%, transparent);
  font-weight: 600;
}

.settings-content,
.settings-stack-group {
  display: flex;
  flex-direction: column;
  gap: var(--vessel-gap);
  min-width: 0;
}

@media (max-width: 900px) {
  .settings-layout {
    grid-template-columns: 1fr;
    gap: 1rem;
  }

  .settings-sidebar {
    position: static;
    flex-direction: row;
    flex-wrap: wrap;
    gap: 0.35rem;
  }

  .settings-tab-btn {
    width: auto;
    flex: 1 1 auto;
    justify-content: center;
  }
}

.section-card {
  display: flex;
  flex-direction: column;
  gap: 0.75rem;
  align-items: flex-start;
}

.section-title-row {
  display: flex;
  align-items: center;
  gap: 0.6rem;
  margin-bottom: 0.25rem;
}

.section-title-row h3 {
  margin: 0;
  font-size: 1.08rem;
}

.section-icon {
  color: var(--vessel-accent);
}

.setting-copy {
  display: flex;
  flex-direction: column;
  gap: 0.15rem;
  min-width: 0;
}

.setting-copy span {
  font-size: 0.82rem;
}

.inline-row {
  display: flex;
  flex-wrap: wrap;
  gap: 0.75rem;
  align-items: center;
  width: 100%;
  margin-top: 0.35rem;
}

.inline-row .v-input {
  flex: 1;
  min-width: 220px;
}

.paths-info {
  font-size: 0.82rem;
}

.download-dir-block {
  display: flex;
  flex-direction: column;
  gap: 0.5rem;
  padding-top: 0.35rem;
}

.update-status-line {
  font-size: 0.84rem;
}

.update-error-line {
  margin: 0;
  font-size: 0.82rem;
  color: var(--vessel-danger);
}

.update-pending-note {
  margin: 0;
  font-size: 0.82rem;
}

.release-notes-box {
  width: 100%;
  display: flex;
  flex-direction: column;
  gap: 0.65rem;
  padding: 0.9rem 1rem;
  border-radius: 12px;
  background: var(--vessel-surface-input);
  border: 1px solid var(--vessel-border);
}

.sub-prefs-box {
  width: 100%;
  margin-top: 0.5rem;
  padding-top: 0.85rem;
  border-top: 1px solid var(--vessel-border);
  display: flex;
  flex-direction: column;
  gap: 0.2rem;
}

.sub-prefs-title {
  margin: 0 0 0.5rem;
  font-size: 0.95rem;
  font-weight: 700;
  color: var(--vessel-accent);
}

.sub-preview-stage {
  position: relative;
  min-height: 112px;
  margin-bottom: 0.65rem;
  padding: 2.2rem 1rem 0.85rem;
  border-radius: 12px;
  border: 1px solid var(--vessel-border);
  background:
    radial-gradient(circle at 25% 25%, rgba(203, 166, 247, 0.2), transparent 55%),
    radial-gradient(circle at 80% 35%, rgba(137, 180, 250, 0.16), transparent 50%),
    linear-gradient(180deg, #161829 0%, #090a12 100%);
  display: flex;
  align-items: flex-end;
  justify-content: center;
  text-align: center;
  overflow: hidden;
  transition: padding-bottom 0.15s ease;
}

.sub-preview-badge {
  position: absolute;
  top: 0.5rem;
  left: 0.65rem;
  font-size: 0.7rem;
  font-weight: 700;
  letter-spacing: 0.04em;
  text-transform: uppercase;
  color: rgba(244, 246, 252, 0.68);
}

.sub-preview-line {
  display: inline-block;
  max-width: 92%;
  padding: 0.28em 0.68em;
  border-radius: 8px;
  line-height: 1.35;
}

.sub-range {
  accent-color: var(--vessel-accent);
  cursor: pointer;
}

.sub-color-row {
  display: flex;
  align-items: center;
  justify-content: flex-end;
  gap: 0.5rem;
}

.sub-color-swatch {
  width: 24px;
  height: 24px;
  border-radius: 999px;
  border: 2px solid var(--vessel-border-strong);
  cursor: pointer;
  transition: transform 0.16s ease, border-color 0.16s ease;
}

.sub-color-swatch.active {
  transform: scale(1.18);
  border-color: var(--vessel-accent);
  box-shadow: 0 0 0 2px color-mix(in srgb, var(--vessel-accent) 35%, transparent);
}

.release-notes-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 0.75rem;
}

.release-notes-list {
  display: flex;
  flex-direction: column;
  gap: 0.32rem;
  max-height: 200px;
  overflow-y: auto;
}

.release-note-h {
  margin: 0.25rem 0 0;
  font-size: 0.88rem;
  color: var(--vessel-accent);
}

.release-note-li,
.release-note-p {
  margin: 0;
  font-size: 0.84rem;
  color: var(--vessel-text-muted);
}

.update-progress-wrap {
  display: flex;
  flex-direction: column;
  gap: 0.35rem;
}

.update-progress-track {
  width: 100%;
  height: 6px;
  border-radius: 999px;
  background: rgba(255, 255, 255, 0.14);
  overflow: hidden;
}

.update-progress-fill {
  height: 100%;
  border-radius: 999px;
  background: linear-gradient(90deg, var(--vessel-accent-secondary), var(--vessel-accent));
  transition: width 0.18s ease;
}

.spin {
  animation: v-spin 0.9s linear infinite;
}

@keyframes v-spin {
  to {
    transform: rotate(360deg);
  }
}
</style>
