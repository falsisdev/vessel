<script setup lang="ts">
import { computed, onMounted, onUnmounted, shallowRef, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { isTauriRuntime, vesselApi } from '@/api/vessel'
import {
  Check,
  Palette,
  Puzzle,
  Sliders,
  Zap,
} from 'lucide-vue-next'
import AppNav from '@/components/layout/AppNav.vue'
import DomainPermissionModal from '@/components/overlays/DomainPermissionModal.vue'
import NowPlayingBar from '@/components/overlays/NowPlayingBar.vue'
import SplashOverlay from '@/components/overlays/SplashOverlay.vue'
import ToastContainer from '@/components/overlays/ToastContainer.vue'
import UpdateModal from '@/components/overlays/UpdateModal.vue'
import AutomationRulesModal from '@/components/studio/AutomationRulesModal.vue'
import DesktopTabStrip from '@/components/studio/DesktopTabStrip.vue'
import FloatingMediaController from '@/components/studio/FloatingMediaController.vue'
import SplitPaneHost from '@/components/studio/SplitPaneHost.vue'
import ThemeStudioModal from '@/components/studio/ThemeStudioModal.vue'
import WidgetStoreModal from '@/components/studio/WidgetStoreModal.vue'
import PlayerView from '@/views/PlayerView.vue'
import { useAppUpdater } from '@/composables/useAppUpdater'
import { useI18n } from '@/composables/useI18n'
import { usePlayerSession } from '@/composables/usePlayerSession'
import { useStudio } from '@/composables/useStudio'
import { useTheme } from '@/composables/useTheme'
import { defaultUiPreferences, useUiPreferences } from '@/composables/useUiPreferences'
import { pushToast, useVesselEvents } from '@/composables/useVesselEvents'
import type { NavLayout, NavModule, NavPosition, NavSystemModule, NavSystemPlacement, StudioScreenKind } from '@/types/vessel'

const route = useRoute()
const router = useRouter()
const isPlayerRoute = computed(() => route.name === 'player')
const isStudioAllowedRoute = computed(() =>
  ['home', 'library', 'search'].includes(String(route.name)),
)
const mountedPlayer = shallowRef<{
  pluginId: string
  nativeId: string
  routePath: string
} | null>(null)
const showSplash = shallowRef(true)
const { refreshThemes } = useTheme()
const { t, refreshLocales, currentLang, setLocale } = useI18n()
const { uiPreferences, navCustomizeMode, loadPreferences, savePreferences } = useUiPreferences()
const { activeSession, activePlayableUrl, activePlaybackPositionMs } = usePlayerSession()
const {
  studioLoaded,
  studioEditMode,
  widgetStoreOpen,
  themeStudioOpen,
  automationModalOpen,
  tabSession,
  tabsEnabled,
  splitPaneRoutes,
  backgroundPlaybackTab,
  activeStudioScreen,
  pendingNavigateScreen,
  draggingTabId,
  activeSnapZone,
  loadStudio,
  updateCurrentTabRoute,
  evaluateAutomationTrigger,
} = useStudio()

watch(
  () => [route.name, route.params.pluginId, route.params.nativeId, route.fullPath] as const,
  ([name, pid, nid, fullPath]) => {
    if (name === 'player' && pid && nid) {
      mountedPlayer.value = {
        pluginId: String(pid),
        nativeId: String(nid),
        routePath: fullPath,
      }
    }
    if (!['home', 'library', 'search'].includes(String(name)) && studioEditMode.value) {
      studioEditMode.value = false
    }
  },
  { immediate: true },
)

const snapZoneStyle = computed(() => {
  switch (activeSnapZone.value) {
    case 'left':
      return { left: '0.5rem', top: '0.5rem', width: 'calc(50% - 0.75rem)', height: 'calc(100% - 1rem)' }
    case 'right':
      return { left: 'calc(50% + 0.25rem)', top: '0.5rem', width: 'calc(50% - 0.75rem)', height: 'calc(100% - 1rem)' }
    case 'top':
      return { left: '0.5rem', top: '0.5rem', width: 'calc(100% - 1rem)', height: 'calc(50% - 0.75rem)' }
    case 'bottom':
      return { left: '0.5rem', top: 'calc(50% + 0.25rem)', width: 'calc(100% - 1rem)', height: 'calc(50% - 0.75rem)' }
    case 'top_left':
      return { left: '0.5rem', top: '0.5rem', width: 'calc(50% - 0.75rem)', height: 'calc(50% - 0.75rem)' }
    case 'top_right':
      return { left: 'calc(50% + 0.25rem)', top: '0.5rem', width: 'calc(50% - 0.75rem)', height: 'calc(50% - 0.75rem)' }
    case 'bottom_left':
      return { left: '0.5rem', top: 'calc(50% + 0.25rem)', width: 'calc(50% - 0.75rem)', height: 'calc(50% - 0.75rem)' }
    case 'bottom_right':
      return { left: 'calc(50% + 0.25rem)', top: 'calc(50% + 0.25rem)', width: 'calc(50% - 0.75rem)', height: 'calc(50% - 0.75rem)' }
    case 'center':
      return { left: '0.5rem', top: '0.5rem', width: 'calc(100% - 1rem)', height: 'calc(100% - 1rem)' }
    default:
      return null
  }
})
const { autoCheckEnabled, loadUpdatePreferences, checkForUpdates } = useAppUpdater()

const secondaryPaneIndices = computed<number[]>(() => {
  if (!tabsEnabled.value || isPlayerRoute.value) return []
  switch (tabSession.value.splitLayout) {
    case 'dual_horizontal':
    case 'dual_vertical':
      return [1]
    case 'triple':
      return [1, 2]
    case 'quad':
      return [1, 2, 3]
    default:
      return []
  }
})

const splitLayoutClass = computed(() =>
  secondaryPaneIndices.value.length ? `layout-${tabSession.value.splitLayout}` : '',
)
let updateCheckTimer: number | null = null
const {
  playerState,
  pendingDomain,
  toasts,
  startListening,
  stopListening,
  resolveDomainPrompt,
} = useVesselEvents()

const effectiveNavPosition = computed<NavPosition>(() => {
  const explicit = uiPreferences.value.shell.navPosition
  if (explicit) return explicit
  if (uiPreferences.value.shell.layout === 'top_navbar') return 'top'
  if (uiPreferences.value.shell.layout === 'floating_bottom') return 'bottom'
  return 'left'
})

const shellClasses = computed(() => [
  `density-${uiPreferences.value.shell.density}`,
  `corners-${uiPreferences.value.shell.cornerStyle}`,
  `is-nav-${effectiveNavPosition.value}`,
  {
    'is-top-nav': effectiveNavPosition.value === 'top' && uiPreferences.value.shell.layout !== 'floating_bottom',
    'is-bottom-nav': effectiveNavPosition.value === 'bottom' && uiPreferences.value.shell.layout !== 'floating_bottom',
    'is-floating-bottom': effectiveNavPosition.value === 'bottom' && uiPreferences.value.shell.layout === 'floating_bottom',
    'is-floating-top': effectiveNavPosition.value === 'top' && uiPreferences.value.shell.layout === 'floating_bottom',
    'reduced-motion': uiPreferences.value.shell.reducedMotion,
  },
])

function updateNavPosition(pos: NavPosition): void {
  const curLayout = uiPreferences.value.shell.layout
  let nextLayout = curLayout
  if ((pos === 'left' || pos === 'right') && (curLayout === 'top_navbar' || curLayout === 'floating_bottom' || curLayout === 'hidden')) {
    nextLayout = 'expanded_sidebar'
  } else if ((pos === 'top' || pos === 'bottom') && curLayout !== 'floating_bottom' && curLayout !== 'top_navbar') {
    nextLayout = 'top_navbar'
  }
  void savePreferences({
    ...uiPreferences.value,
    shell: { ...uiPreferences.value.shell, navPosition: pos, layout: nextLayout },
  })
}

function updateNavLayout(layout: NavLayout): void {
  void savePreferences({
    ...uiPreferences.value,
    shell: { ...uiPreferences.value.shell, layout },
  })
}

function updateVisibleModules(modules: NavModule[]): void {
  void savePreferences({
    ...uiPreferences.value,
    shell: { ...uiPreferences.value.shell, visibleModules: modules },
  })
}

function updateSystemModulesOrder(order: NavSystemModule[]): void {
  void savePreferences({
    ...uiPreferences.value,
    shell: { ...uiPreferences.value.shell, systemModulesOrder: order },
  })
}

function updateSystemPlacement(placement: NavSystemPlacement): void {
  void savePreferences({
    ...uiPreferences.value,
    shell: { ...uiPreferences.value.shell, systemSectionPlacement: placement },
  })
}

function resetNavToolbar(): void {
  const def = defaultUiPreferences().shell
  void savePreferences({
    ...uiPreferences.value,
    shell: {
      ...uiPreferences.value.shell,
      navPosition: def.navPosition,
      layout: def.layout,
      visibleModules: [...def.visibleModules],
      systemModulesOrder: [...(def.systemModulesOrder ?? ['customize', 'settings'])],
      systemSectionPlacement: def.systemSectionPlacement ?? 'end',
    },
  })
}

function handleGlobalShortcut(ev: KeyboardEvent): void {
  if ((ev.metaKey || ev.ctrlKey) && ev.key.toLowerCase() === 'k') {
    ev.preventDefault()
    void router.push({ name: 'search' })
  }
}

onMounted(async () => {
  window.addEventListener('keydown', handleGlobalShortcut)
  await startListening()
  await Promise.all([
    refreshThemes(),
    refreshLocales().then(() => setLocale(currentLang.value)),
    loadPreferences(),
    loadUpdatePreferences(),
    loadStudio(),
  ])
  void evaluateAutomationTrigger('app_launch')
  if (route.name === 'home') {
    const startPref = uiPreferences.value.shell.startTab ?? 'home'
    let targetRoute: 'home' | 'search' | 'library' | 'iptv' = 'home'
    if (startPref === 'search' || startPref === 'library') {
      targetRoute = startPref
    } else if (startPref === 'live_tv') {
      targetRoute = 'iptv'
    } else if (startPref === 'last_visited') {
      let savedTab: string | null = null
      if (isTauriRuntime()) {
        try {
          const raw = await vesselApi.getAppSetting('app_setting:last_visited_tab')
          if (raw) savedTab = JSON.parse(raw) as string
        } catch {
          // Non-fatal
        }
      }
      if (!savedTab && typeof localStorage !== 'undefined') {
        savedTab = localStorage.getItem('vessel_last_visited_tab')
      }
      if (savedTab === 'search' || savedTab === 'library') targetRoute = savedTab
      else if (savedTab === 'live_tv' || savedTab === 'iptv') targetRoute = 'iptv'
    }
    if (targetRoute !== 'home') {
      void router.replace({ name: targetRoute })
    }
  }
  if (autoCheckEnabled.value) {
    updateCheckTimer = window.setTimeout(() => {
      void checkForUpdates(true)
    }, 2500)
  }
  if (isTauriRuntime()) {
    window.setTimeout(async () => {
      try {
        const alerts = await vesselApi.checkNewEpisodes()
        for (const alert of alerts) {
          const msg = `${alert.title} — S${alert.latestSeason}:E${alert.latestEpisode}`
          pushToast('info', msg)
          if (typeof Notification !== 'undefined' && Notification.permission === 'granted') {
            new Notification(alert.title, { body: msg })
          }
        }
      } catch {
        // Silent background check
      }
    }, 6500)
  }
})

watch(pendingNavigateScreen, (scr) => {
  if (!scr) return
  pendingNavigateScreen.value = null
  const routeMap: Partial<Record<StudioScreenKind, string>> = {
    home: '/',
    search: '/search',
    library: '/library',
    live_tv: '/iptv',
    downloads: '/downloads',
    settings: '/settings',
  }
  const target = routeMap[scr]
  if (target) void router.push(target)
})

watch(
  () => [route.fullPath, route.name] as const,
  ([fullPath, name], prev) => {
    const prevName = prev?.[1]
    const ps = activeSession.value
    const realMediaTitle = ps?.detail.title
    const realEpisodeSub =
      ps && !ps.detail.type.includes('live') && ps.detail.type !== 'movie'
        ? `S${ps.episode.season}·E${ps.episode.episode}${ps.episode.title ? ` — ${ps.episode.title}` : ''}`
        : ps?.episode.title

    if (
      prevName === 'player' &&
      name !== 'player' &&
      !backgroundPlaybackTab.value &&
      tabSession.value.backgroundMediaMode !== 'pause' &&
      (playerState.value?.isPlaying || activePlayableUrl.value)
    ) {
      const activeTab = tabSession.value.tabs.find((t) => t.id === tabSession.value.activeTabId)
      const activeCand = ps?.streams[ps.activeStreamIndex] ?? ps?.streams[0]
      backgroundPlaybackTab.value = {
        tabId: tabSession.value.activeTabId || 'tab-player',
        title: realMediaTitle || activeTab?.title || 'Oynatıcı',
        subtitle: realEpisodeSub,
        poster: ps?.detail.backdrop || ps?.detail.poster,
        streamUrl: activePlayableUrl.value || undefined,
        kind: activeCand?.kind,
        positionSec: Math.round((activePlaybackPositionMs.value || 0) / 1000),
        route: prev?.[0] || fullPath,
        muted: false,
      }
    } else if (name === 'player') {
      backgroundPlaybackTab.value = null
    }

    let routeTitle =
      name === 'home'
        ? 'Ana Sayfa'
        : name === 'search'
          ? 'Ara'
          : name === 'library'
            ? 'Kitaplık'
            : name === 'iptv'
              ? 'Canlı TV'
              : name === 'downloads'
                ? 'İndirilenler'
                : name === 'extensions'
                  ? 'Eklentiler'
                  : name === 'settings'
                    ? 'Ayarlar'
                    : String(name || 'Vessel')

    if (name === 'player' && realMediaTitle) {
      routeTitle =
        ps?.detail.type !== 'movie' && ps?.detail.type !== 'live'
          ? `${realMediaTitle} · S${ps.episode.season}E${ps.episode.episode}`
          : realMediaTitle
    } else if (name === 'details' && ps?.detail.title && ps.nativeId === route.params.nativeId) {
      routeTitle = ps.detail.title
    }

    updateCurrentTabRoute(fullPath, routeTitle)
    const screenMap: Record<string, StudioScreenKind> = {
      home: 'home',
      search: 'search',
      details: 'details',
      library: 'library',
      iptv: 'live_tv',
      downloads: 'downloads',
      settings: 'settings',
      player: 'player_hud',
    }
    const mappedScreen = name ? screenMap[String(name)] : undefined
    if (mappedScreen) {
      activeStudioScreen.value = mappedScreen
      void evaluateAutomationTrigger('screen_enter', { screen: mappedScreen })
    }
    const tabKey =
      name === 'home' || name === 'search' || name === 'library'
        ? name
        : name === 'iptv'
          ? 'live_tv'
          : null
    if (!tabKey) return
    if (typeof localStorage !== 'undefined') {
      localStorage.setItem('vessel_last_visited_tab', tabKey)
    }
    if (isTauriRuntime()) {
      void vesselApi.setAppSetting('app_setting:last_visited_tab', JSON.stringify(tabKey)).catch(() => {})
    }
  },
)

onUnmounted(() => {
  if (updateCheckTimer !== null) {
    window.clearTimeout(updateCheckTimer)
  }
  window.removeEventListener('keydown', handleGlobalShortcut)
  stopListening()
})
</script>

<template>
  <div class="vessel-shell" :class="shellClasses">
    <a href="#main-content" class="skip-link">Skip to content</a>

    <DesktopTabStrip v-if="tabsEnabled && tabSession.tabBarPosition === 'top' && !isPlayerRoute" />

    <div class="shell-body">
      <AppNav
        v-if="!isPlayerRoute"
        :layout="uiPreferences.shell.layout"
        :position="effectiveNavPosition"
        :visible-modules="uiPreferences.shell.visibleModules"
        :system-modules-order="uiPreferences.shell.systemModulesOrder ?? ['customize', 'settings']"
        :system-placement="uiPreferences.shell.systemSectionPlacement ?? 'end'"
        :customizing="navCustomizeMode"
        @update:customizing="navCustomizeMode = $event"
        @update:position="updateNavPosition"
        @update:layout="updateNavLayout"
        @update:visible-modules="updateVisibleModules"
        @update:system-modules-order="updateSystemModulesOrder"
        @update:system-placement="updateSystemPlacement"
        @reset="resetNavToolbar"
      />
      <DesktopTabStrip v-if="tabsEnabled && tabSession.tabBarPosition === 'vertical_in_nav' && !isPlayerRoute" />
      <main id="main-content" class="shell-main" tabindex="-1">
        <div
          v-if="draggingTabId && snapZoneStyle"
          class="os-snap-overlay"
          aria-hidden="true"
        >
          <div class="os-snap-preview" :style="snapZoneStyle">
            <span class="os-snap-label">{{ t('studio.snap_drop_label') }}</span>
          </div>
        </div>
        <div v-if="studioEditMode && isStudioAllowedRoute" class="studio-edit-banner">
          <div style="display: flex; align-items: center; gap: 0.5rem">
            <Sliders :size="15" aria-hidden="true" />
            <strong>{{ t('studio.edit_banner_title') }}</strong>
            <span class="v-muted" style="font-size: 0.78rem">
              {{ t('studio.edit_banner_desc') }}
            </span>
          </div>
          <div class="studio-edit-banner-actions">
            <button type="button" class="v-btn v-btn-sm" @click="widgetStoreOpen = true">
              <Puzzle :size="13" aria-hidden="true" /> {{ t('studio.widget_store') }}
            </button>
            <button type="button" class="v-btn v-btn-sm v-btn-primary" @click="studioEditMode = false">
              <Check :size="13" aria-hidden="true" /> {{ t('studio.edit_done') }}
            </button>
          </div>
        </div>

        <div v-if="secondaryPaneIndices.length" class="studio-split-grid" :class="splitLayoutClass">
          <div class="studio-primary-pane">
            <RouterView v-slot="{ Component, route: currentRoute }">
              <Transition
                :name="uiPreferences.shell.reducedMotion ? undefined : 'page-fade'"
                :css="!uiPreferences.shell.reducedMotion"
                :duration="uiPreferences.shell.reducedMotion ? 0 : { enter: 130, leave: 65 }"
                mode="out-in"
                appear
              >
                <KeepAlive :include="['HomeView', 'SearchView', 'LibraryView', 'ExtensionsView']">
                  <component
                    :is="Component"
                    :key="
                      currentRoute.name === 'details' || currentRoute.name === 'player'
                        ? currentRoute.fullPath
                        : String(currentRoute.name)
                    "
                  />
                </KeepAlive>
              </Transition>
            </RouterView>
          </div>
          <SplitPaneHost
            v-for="pIdx in secondaryPaneIndices"
            :key="`pane-${pIdx}`"
            :pane-index="pIdx"
            :route-path="splitPaneRoutes[pIdx] ?? '/search'"
          />
        </div>

        <RouterView v-else v-slot="{ Component, route: currentRoute }">
          <Transition
            :name="uiPreferences.shell.reducedMotion ? undefined : 'page-fade'"
            :css="!uiPreferences.shell.reducedMotion"
            :duration="uiPreferences.shell.reducedMotion ? 0 : { enter: 130, leave: 65 }"
            mode="out-in"
            appear
          >
            <KeepAlive :include="['HomeView', 'SearchView', 'LibraryView', 'ExtensionsView']">
              <component
                :is="Component"
                :key="
                  currentRoute.name === 'details' || currentRoute.name === 'player'
                    ? currentRoute.fullPath
                    : String(currentRoute.name)
                "
              />
            </KeepAlive>
          </Transition>
        </RouterView>
      </main>
    </div>

    <PlayerView
      v-if="mountedPlayer"
      :key="`${mountedPlayer.pluginId}::${mountedPlayer.nativeId}`"
      :plugin-id="mountedPlayer.pluginId"
      :native-id="mountedPlayer.nativeId"
      :mini-mode="isPlayerRoute ? 'full' : tabSession.backgroundMediaMode"
      :return-route="mountedPlayer.routePath"
      @close-mini="mountedPlayer = null"
    />
    <FloatingMediaController />
    <WidgetStoreModal v-if="studioLoaded" />
    <ThemeStudioModal v-if="studioLoaded" />
    <AutomationRulesModal v-if="studioLoaded" />

    <NowPlayingBar
      v-if="!isPlayerRoute"
      :state="playerState"
      :visible="uiPreferences.playback.showLiveControlBar"
    />

    <DomainPermissionModal
      :prompt="pendingDomain"
      @resolve="(allow, permanent) => resolveDomainPrompt(allow, permanent)"
    />

    <UpdateModal />

    <ToastContainer :items="toasts" />

    <SplashOverlay v-if="showSplash" @done="showSplash = false" />
  </div>
</template>

<style scoped>
.vessel-shell {
  display: flex;
  flex-direction: column;
  height: 100%;
  background: var(--vessel-bg-base);
  color: var(--vessel-text-primary);
  overflow: hidden;
}

.shell-body {
  position: relative;
  display: flex;
  flex: 1;
  min-height: 0;
}

.vessel-shell.is-nav-right .shell-body {
  flex-direction: row-reverse;
}

.vessel-shell.is-top-nav .shell-body {
  flex-direction: column;
}

.vessel-shell.is-bottom-nav .shell-body {
  flex-direction: column-reverse;
}

.shell-main {
  flex: 1;
  min-width: 0;
  overflow-y: auto;
  overflow-x: hidden;
  overscroll-behavior: contain;
  scrollbar-gutter: stable;
  padding: 0;
}

.vessel-shell.is-floating-bottom .shell-main {
  padding-bottom: 5.5rem;
}

.vessel-shell.is-floating-top .shell-main {
  padding-top: 4.5rem;
}
</style>
