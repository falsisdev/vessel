import { ref, shallowRef, watch } from 'vue'
import { isTauriRuntime, vesselApi } from '@/api/vessel'
import { applyCustomCss } from '@/composables/useTheme'
import type { UiPreferences } from '@/types/vessel'

export function defaultUiPreferences(): UiPreferences {
  return {
    shell: {
      layout: 'top_navbar',
      navPosition: 'top',
      mobileNavLayout: 'standard',
      tvNavLayout: 'collapsed_rail',
      startTab: 'home',
      visibleModules: ['home', 'search', 'library', 'live_tv', 'downloads', 'extensions'],
      systemModulesOrder: ['customize', 'settings'],
      systemSectionPlacement: 'end',
      density: 'comfortable',
      fontScalePercent: 100,
      cornerStyle: 'rounded',
      uiStyle: 'classic',
      reducedMotion: false,
    },
    home: {
      preset: 'default',
      heroBanner: 'full',
      heroAutoPlayTrailer: true,
      sectionViewMode: 'rail',
      showContinueWatching: true,
      continueWatchingLimit: 12,
      showRecentIptv: true,
      hiddenSections: [],
      catalogOrder: [],
      selectedPlugins: null,
      heroPlugins: null,
    },
    cards: {
      aspectRatio: 'poster_2x3',
      scalePercent: 100,
      columns: undefined,
      showPluginBadge: true,
      showRating: true,
      showYear: true,
      showContentType: true,
      showWatchedCheck: true,
      showProgressBar: true,
      showHoverActions: true,
      blurNsfwPosters: true,
    },
    details: {
      showBackdrop: true,
      autoPlayTrailer: true,
      backdropDimPercent: 65,
      showExternalIdBadges: true,
      showFixMatch: true,
      showSwitchSource: true,
      episodeLayout: 'grid_cards',
      hideEpisodeThumbnails: false,
      hideEpisodeOverviews: false,
    },
    playback: {
      clickBehavior: 'quick_start_best',
      showLiveControlBar: true,
      autoPlayNext: true,
      autoNextDelaySecs: 10,
      completionMode: 'percent',
      watchedThresholdPercent: 90,
      completionRemainingMinutes: 2,
      autoDeleteWatchedDownloads: false,
      downloadNotificationsEnabled: true,
      newEpisodeNotificationsEnabled: true,
      updateNotificationsEnabled: true,
      episodeCheckIntervalHours: 6,
      episodeCheckWifiOnly: false,
      quietHoursEnabled: false,
      quietHoursStart: '23:00',
      quietHoursEnd: '08:00',
      saveOfflineMetadata: true,
      naturalTouchpadScroll: false,
      defaultAudioLanguage: '',
      defaultSubtitleLanguage: '',
      autoEnableSubtitles: true,
      skipIntroMode: 'button',
      skipRecapMode: 'button',
      skipCreditsMode: 'button',
      skipPreviewMode: 'button',
      seekStepSecs: 10,
      longPressSpeedX100: 200,
      rememberPlaybackSpeed: false,
      lastPlaybackSpeedX100: 100,
      defaultAspectRatio: 'fit',
      wifiMaxResolution: 'auto',
      mobileMaxResolution: '1080',
      externalPlayer: 'internal',
      gestureBrightness: true,
      gestureVolume: true,
      gestureSeek: true,
      gestureDoubleTap: true,
      gesturePinch: true,
      autoPipEnabled: true,
      backgroundAudioEnabled: false,
      hwDecoding: 'auto',
      bufferProfile: 'balanced',
      audioBoostPct: 100,
      nightModeDrc: false,
      audioDelayMs: 0,
      audioPassthrough: false,
      tvFrameRateMatching: false,
      deinterlaceLiveTv: true,
    },
    subtitles: {
      fontSizePx: 28,
      fontFamily: 'system-ui',
      textColor: '#ffffff',
      backgroundOpacity: 72,
      outlineStyle: 'outline',
      bottomOffsetPx: 56,
      bold: false,
    },
    advanced: {
      customCssEnabled: false,
      customCss: '',
    },
    liveTv: {
      pluginOrder: [],
      sectionOrderByPlugin: {},
      favoriteChannels: [],
      viewMode: 'grid',
      density: 'comfortable',
      columns: undefined,
      showLogos: true,
      showCategories: true,
      logoStyle: 'rounded',
      cardAspect: 'auto',
      showChannelNumbers: true,
      showFavoritesBar: true,
      showSectionHeaders: true,
      showActionButtons: true,
      favoritesOnly: false,
      pluginFavoritesOnly: false,
      titleLines: 1,
    },
    searchPluginOrder: [],
    searchExcludedPluginIds: [],
    showSearchTrends: true,
    discover: {
      showSpotlight: true,
      showBento: true,
      showTop10: true,
      showCatalogMosaics: true,
      showRoulette: true,
      showPluginWidgets: true,
      showInNav: true,
    },
    crossSource: {
      enabled: true,
      preMatchOnDetails: true,
      pinTitlesContainerFirst: true,
      pluginOverrides: {},
      disabledPluginIds: [],
    },
  }
}

const uiPreferences = ref<UiPreferences>(defaultUiPreferences())
const preferencesLoaded = shallowRef(false)
const navCustomizeMode = shallowRef(false)
let preferencesPromise: Promise<void> | null = null
let watcherBound = false

function applyRootPreferences(prefs: UiPreferences): void {
  if (typeof document === 'undefined') return
  const scale = Math.min(135, Math.max(85, prefs.shell.fontScalePercent || 100)) / 100
  const cardScale = Math.min(150, Math.max(70, prefs.cards.scalePercent || 100)) / 100
  document.documentElement.style.setProperty('--vessel-font-scale', String(scale))
  document.documentElement.style.setProperty('--vessel-card-scale', String(cardScale))
  document.documentElement.dataset.uiStyle = prefs.shell.uiStyle || 'material3'
  applyCustomCss(prefs.advanced.customCssEnabled, prefs.advanced.customCss)
}

export function useUiPreferences() {
  if (!watcherBound) {
    watcherBound = true
    watch(
      uiPreferences,
      (val) => {
        applyRootPreferences(val)
      },
      { deep: true, immediate: true },
    )
  }

  async function loadPreferences(): Promise<void> {
    if (!isTauriRuntime()) {
      preferencesLoaded.value = true
      return
    }
    if (preferencesPromise) {
      return preferencesPromise
    }
    preferencesPromise = (async () => {
      try {
        const loaded = await vesselApi.getUiPreferences()
        const defaults = defaultUiPreferences()
        uiPreferences.value = {
          ...defaults,
          ...loaded,
          shell: { ...defaults.shell, ...(loaded.shell ?? {}) },
          home: { ...defaults.home, ...(loaded.home ?? {}) },
          cards: { ...defaults.cards, ...(loaded.cards ?? {}) },
          details: { ...defaults.details, ...(loaded.details ?? {}) },
          playback: { ...defaults.playback, ...(loaded.playback ?? {}) },
          subtitles: { ...defaults.subtitles, ...(loaded.subtitles ?? {}) },
          advanced: { ...defaults.advanced, ...(loaded.advanced ?? {}) },
          liveTv: {
            pluginOrder: [...(loaded.liveTv?.pluginOrder ?? defaults.liveTv.pluginOrder)],
            sectionOrderByPlugin: {
              ...defaults.liveTv.sectionOrderByPlugin,
              ...(loaded.liveTv?.sectionOrderByPlugin ?? {}),
            },
            favoriteChannels: [
              ...(loaded.liveTv?.favoriteChannels ?? defaults.liveTv.favoriteChannels),
            ],
            viewMode: loaded.liveTv?.viewMode ?? defaults.liveTv.viewMode,
            density: loaded.liveTv?.density ?? defaults.liveTv.density,
            columns: loaded.liveTv?.columns ?? defaults.liveTv.columns,
            showLogos: loaded.liveTv?.showLogos ?? defaults.liveTv.showLogos,
            showCategories: loaded.liveTv?.showCategories ?? defaults.liveTv.showCategories,
            logoStyle: loaded.liveTv?.logoStyle ?? defaults.liveTv.logoStyle,
            cardAspect: loaded.liveTv?.cardAspect ?? defaults.liveTv.cardAspect,
            showChannelNumbers:
              loaded.liveTv?.showChannelNumbers ?? defaults.liveTv.showChannelNumbers,
            showFavoritesBar: loaded.liveTv?.showFavoritesBar ?? defaults.liveTv.showFavoritesBar,
            showSectionHeaders:
              loaded.liveTv?.showSectionHeaders ?? defaults.liveTv.showSectionHeaders,
            showActionButtons:
              loaded.liveTv?.showActionButtons ?? defaults.liveTv.showActionButtons,
            favoritesOnly: loaded.liveTv?.favoritesOnly ?? defaults.liveTv.favoritesOnly,
            pluginFavoritesOnly:
              loaded.liveTv?.pluginFavoritesOnly ?? defaults.liveTv.pluginFavoritesOnly,
            titleLines: loaded.liveTv?.titleLines ?? defaults.liveTv.titleLines,
          },
          searchPluginOrder: [...(loaded.searchPluginOrder ?? [])],
          searchExcludedPluginIds: [...(loaded.searchExcludedPluginIds ?? [])],
          showSearchTrends: loaded.showSearchTrends ?? true,
          discover: {
            ...defaults.discover!,
            ...(loaded.discover ?? {}),
          },
          crossSource: {
            enabled: loaded.crossSource?.enabled ?? defaults.crossSource!.enabled,
            preMatchOnDetails:
              loaded.crossSource?.preMatchOnDetails ?? defaults.crossSource!.preMatchOnDetails,
            pinTitlesContainerFirst:
              loaded.crossSource?.pinTitlesContainerFirst ??
              defaults.crossSource!.pinTitlesContainerFirst,
            pluginOverrides: { ...(loaded.crossSource?.pluginOverrides ?? {}) },
            disabledPluginIds: [...(loaded.crossSource?.disabledPluginIds ?? [])],
          },
        }
      } finally {
        preferencesLoaded.value = true
      }
    })()
    return preferencesPromise
  }

  async function savePreferences(next: UiPreferences): Promise<void> {
    uiPreferences.value = next
    if (isTauriRuntime()) {
      await vesselApi.setUiPreferences(next)
    }
  }

  async function resetAllPreferences(): Promise<void> {
    await savePreferences(defaultUiPreferences())
  }

  return {
    uiPreferences,
    preferencesLoaded,
    navCustomizeMode,
    loadPreferences,
    savePreferences,
    resetAllPreferences,
  }
}
