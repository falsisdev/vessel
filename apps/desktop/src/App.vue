<script setup lang="ts">
import { computed, defineAsyncComponent, onMounted, onUnmounted, shallowRef, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { isTauriRuntime, vesselApi } from '@/api/vessel'
import AppNav from '@/components/layout/AppNav.vue'
import DomainPermissionModal from '@/components/overlays/DomainPermissionModal.vue'
import NowPlayingBar from '@/components/overlays/NowPlayingBar.vue'
import SplashOverlay from '@/components/overlays/SplashOverlay.vue'
import ToastContainer from '@/components/overlays/ToastContainer.vue'
import UpdateModal from '@/components/overlays/UpdateModal.vue'
import { useAppUpdater } from '@/composables/useAppUpdater'
import { useI18n } from '@/composables/useI18n'
import { usePlayerSession } from '@/composables/usePlayerSession'
import { useStudio } from '@/composables/useStudio'
import { useTheme } from '@/composables/useTheme'
import { useUiPreferences } from '@/composables/useUiPreferences'
import { pushToast, useVesselEvents } from '@/composables/useVesselEvents'
import type { StudioScreenKind } from '@/types/vessel'

const PlayerView = defineAsyncComponent(() => import('@/views/PlayerView.vue'))
const ThemeStudioModal = defineAsyncComponent(() => import('@/components/studio/ThemeStudioModal.vue'))
const AutomationRulesModal = defineAsyncComponent(() => import('@/components/studio/AutomationRulesModal.vue'))
const CommandPalette = defineAsyncComponent(() => import('@/components/overlays/CommandPalette.vue'))
const OnboardingModal = defineAsyncComponent(() => import('@/components/overlays/OnboardingModal.vue'))
const ShortcutsModal = defineAsyncComponent(() => import('@/components/overlays/ShortcutsModal.vue'))

const SIDEBAR_COLLAPSED_KEY = 'vessel_sidebar_collapsed'
const ONBOARDING_DONE_KEY = 'vessel_onboarding_done'

const route = useRoute()
const router = useRouter()
const isPlayerRoute = computed(() => route.name === 'player')
const sidebarCollapsed = shallowRef<boolean>(
  typeof localStorage !== 'undefined' && localStorage.getItem(SIDEBAR_COLLAPSED_KEY) === '1',
)
const commandPaletteOpen = shallowRef(false)
const shortcutsModalOpen = shallowRef(false)
const onboardingOpen = shallowRef(false)
const hasPluginUpdate = shallowRef(false)
const mountedPlayer = shallowRef<{
  pluginId: string
  nativeId: string
  routePath: string
} | null>(null)
const showSplash = shallowRef(true)

const { refreshThemes } = useTheme()
const { refreshLocales, currentLang, setLocale } = useI18n()
const { uiPreferences, loadPreferences } = useUiPreferences()
const { activeSession, activePlayableUrl, activePlaybackPositionMs } = usePlayerSession()
const {
  studioLoaded,
  themeStudioOpen,
  automationModalOpen,
  tabSession,
  backgroundPlaybackTab,
  activeStudioScreen,
  pendingNavigateScreen,
  loadStudio,
  evaluateAutomationTrigger,
} = useStudio()
const { updateInfo, autoCheckEnabled, loadUpdatePreferences, checkForUpdates } = useAppUpdater()
const hasAppUpdate = computed(() => Boolean(updateInfo.value?.updateAvailable))
const {
  playerState,
  pendingDomain,
  toasts,
  startListening,
  stopListening,
  resolveDomainPrompt,
} = useVesselEvents()

let updateCheckTimer: number | null = null

function finishOnboarding(openStore: boolean): void {
  onboardingOpen.value = false
  if (typeof localStorage !== 'undefined') localStorage.setItem(ONBOARDING_DONE_KEY, '1')
  if (isTauriRuntime()) void vesselApi.setAppSetting('app_setting:onboarding_done', 'true').catch(() => {})
  if (openStore) {
    void router.push({ path: '/extensions', query: { store: '1' } })
  }
}

function setSidebarCollapsed(value: boolean): void {
  sidebarCollapsed.value = value
  if (typeof localStorage !== 'undefined') {
    localStorage.setItem(SIDEBAR_COLLAPSED_KEY, value ? '1' : '0')
  }
  if (isTauriRuntime()) {
    void vesselApi.setAppSetting('app_setting:sidebar_collapsed', JSON.stringify(value)).catch(() => {})
  }
}

watch(
  () => [route.name, route.params.pluginId, route.params.nativeId, route.fullPath] as const,
  ([name, pid, nid, fullPath], prev) => {
    const prevName = prev?.[0]
    if (name === 'player' && pid && nid) {
      mountedPlayer.value = {
        pluginId: String(pid),
        nativeId: String(nid),
        routePath: fullPath,
      }
      backgroundPlaybackTab.value = null
      return
    }

    if (prevName === 'player' && name !== 'player') {
      const keepMini =
        tabSession.value.backgroundMediaMode !== 'pause' &&
        Boolean(playerState.value?.isPlaying)

      if (keepMini) {
        const ps = activeSession.value
        const activeCand = ps?.streams[ps.activeStreamIndex] ?? ps?.streams[0]
        const realEpisodeSub =
          ps && !ps.detail.type.includes('live') && ps.detail.type !== 'movie'
            ? `S${ps.episode.season}·E${ps.episode.episode}${ps.episode.title ? ` — ${ps.episode.title}` : ''}`
            : ps?.episode.title
        backgroundPlaybackTab.value = {
          tabId: 'player',
          title: ps?.detail.title || 'Vessel',
          subtitle: realEpisodeSub,
          poster: ps?.detail.backdrop || ps?.detail.poster,
          streamUrl: activePlayableUrl.value || undefined,
          kind: activeCand?.kind,
          positionSec: Math.round((activePlaybackPositionMs.value || 0) / 1000),
          route: prev?.[3] || fullPath,
          muted: false,
        }
      } else {
        // Unmount PlayerView completely when leaving playback without active mini-player.
        mountedPlayer.value = null
        backgroundPlaybackTab.value = null
      }
    }
  },
  { immediate: true },
)

const shellClasses = computed(() => [
  `density-${uiPreferences.value.shell.density}`,
  `corners-${uiPreferences.value.shell.cornerStyle}`,
  {
    'reduced-motion': uiPreferences.value.shell.reducedMotion,
  },
])

function focusSearchInput(): void {
  window.setTimeout(() => {
    const input = document.querySelector<HTMLInputElement>(
      '.search-bar input[type="search"], .search-bar input[type="text"], input.search-input',
    )
    if (input) {
      input.focus()
      input.select()
    }
  }, 60)
}

function handleGlobalShortcut(ev: KeyboardEvent): void {
  const mod = ev.metaKey || ev.ctrlKey
  const key = ev.key.toLowerCase()
  const target = ev.target as HTMLElement | null
  const inEditable =
    target?.tagName === 'INPUT' ||
    target?.tagName === 'TEXTAREA' ||
    target?.tagName === 'SELECT' ||
    target?.isContentEditable

  // ? -> toggle Keyboard Shortcuts Cheatsheet
  if (!inEditable && !mod && ev.key === '?' && !isPlayerRoute.value) {
    ev.preventDefault()
    shortcutsModalOpen.value = !shortcutsModalOpen.value
    return
  }

  if (ev.key === 'Escape' && shortcutsModalOpen.value) {
    ev.preventDefault()
    shortcutsModalOpen.value = false
    return
  }

  // Cmd/Ctrl + K -> toggle Global Command Palette (Spotlight overlay)
  if (mod && key === 'k' && !isPlayerRoute.value) {
    ev.preventDefault()
    commandPaletteOpen.value = !commandPaletteOpen.value
    return
  }

  // Cmd/Ctrl + B -> toggle left sidebar collapsed state
  if (mod && key === 'b' && !isPlayerRoute.value) {
    ev.preventDefault()
    setSidebarCollapsed(!sidebarCollapsed.value)
    return
  }

  // Cmd/Ctrl + 1..6 -> quick page navigation
  if (mod && !ev.shiftKey && !ev.altKey && !isPlayerRoute.value) {
    const quickRoutes: Record<string, string> = {
      '1': 'home',
      '2': 'discover',
      '3': 'library',
      '4': 'iptv',
      '5': 'downloads',
      '6': 'extensions',
    }
    const targetRoute = quickRoutes[key]
    if (targetRoute) {
      ev.preventDefault()
      void router.push({ name: targetRoute })
      return
    }
  }

  // History Back/Forward: Alt+ArrowLeft/Right or Cmd+[/]
  if (
    !inEditable &&
    ((ev.altKey && !mod && ev.key === 'ArrowLeft') || (mod && ev.key === '['))
  ) {
    ev.preventDefault()
    router.back()
    return
  }
  if (
    !inEditable &&
    ((ev.altKey && !mod && ev.key === 'ArrowRight') || (mod && ev.key === ']'))
  ) {
    ev.preventDefault()
    router.forward()
  }
}

function handleMouseButton(ev: MouseEvent): void {
  if (ev.button === 3) {
    ev.preventDefault()
    router.back()
  } else if (ev.button === 4) {
    ev.preventDefault()
    router.forward()
  }
}

onMounted(async () => {
  window.addEventListener('keydown', handleGlobalShortcut)
  window.addEventListener('mouseup', handleMouseButton)
  await startListening()
  await Promise.all([
    refreshThemes(),
    refreshLocales().then(() => setLocale(currentLang.value)),
    loadPreferences(),
    loadUpdatePreferences(),
    loadStudio(),
    isTauriRuntime()
      ? vesselApi
          .getAppSetting('app_setting:sidebar_collapsed')
          .then((raw) => {
            if (raw !== null && raw !== undefined) {
              const parsed = JSON.parse(raw) as boolean
              sidebarCollapsed.value = Boolean(parsed)
              if (typeof localStorage !== 'undefined') {
                localStorage.setItem(SIDEBAR_COLLAPSED_KEY, parsed ? '1' : '0')
              }
            }
          })
          .catch(() => {})
      : Promise.resolve(),
  ])
  void evaluateAutomationTrigger('app_launch')
  const localOb = typeof localStorage !== 'undefined' && localStorage.getItem(ONBOARDING_DONE_KEY) === '1'
  if (!localOb) {
    let remoteOb = false
    if (isTauriRuntime()) {
      try {
        const raw = await vesselApi.getAppSetting('app_setting:onboarding_done')
        if (raw) remoteOb = Boolean(JSON.parse(raw))
      } catch {
        // Non-fatal
      }
    }
    if (remoteOb) {
      if (typeof localStorage !== 'undefined') localStorage.setItem(ONBOARDING_DONE_KEY, '1')
    } else {
      onboardingOpen.value = true
    }
  }
  if (route.name === 'home') {
    const startPref = uiPreferences.value.shell.startTab ?? 'home'
    let targetRoute: 'home' | 'discover' | 'library' | 'iptv' = 'home'
    if (startPref === 'search') {
      targetRoute = 'discover'
    } else if (startPref === 'library') {
      targetRoute = 'library'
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
      if (savedTab === 'search' || savedTab === 'discover') targetRoute = 'discover'
      else if (savedTab === 'library') targetRoute = 'library'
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
    const runBackgroundEpisodeCheck = async () => {
      try {
        const pb = uiPreferences.value.playback
        const [alerts, pluginUpdates] = await Promise.all([
          pb.newEpisodeNotificationsEnabled ? vesselApi.checkNewEpisodes().catch(() => []) : Promise.resolve([]),
          pb.updateNotificationsEnabled ? vesselApi.checkPluginUpdates().catch(() => []) : Promise.resolve([]),
        ])
        hasPluginUpdate.value = pb.updateNotificationsEnabled && pluginUpdates.some((u) => u.updateAvailable)
        for (const alert of alerts) {
          const msg = `${alert.title} — S${alert.latestSeason}:E${alert.latestEpisode}`
          pushToast('info', msg)
          void vesselApi.sendOsNotification(alert.title, msg).catch(() => {})
        }
      } catch {
        // Silent background check
      }
    }
    let episodeCheckTimeout: number | null = null
    let episodeCheckInterval: number | null = null
    const scheduleEpisodeChecks = (): void => {
      if (episodeCheckInterval !== null) {
        window.clearInterval(episodeCheckInterval)
        episodeCheckInterval = null
      }
      const intervalMs =
        Math.max(1, Math.min(24, uiPreferences.value.playback.episodeCheckIntervalHours || 6)) *
        3_600_000
      episodeCheckInterval = window.setInterval(() => {
        void runBackgroundEpisodeCheck()
      }, intervalMs)
    }
    episodeCheckTimeout = window.setTimeout(() => {
      episodeCheckTimeout = null
      void runBackgroundEpisodeCheck()
      scheduleEpisodeChecks()
    }, 6500)
    const stopIntervalWatch = watch(
      () => uiPreferences.value.playback.episodeCheckIntervalHours,
      () => {
        if (episodeCheckInterval !== null) {
          scheduleEpisodeChecks()
        }
      },
    )
    onUnmounted(() => {
      stopIntervalWatch()
      if (episodeCheckTimeout !== null) {
        window.clearTimeout(episodeCheckTimeout)
        episodeCheckTimeout = null
      }
      if (episodeCheckInterval !== null) {
        window.clearInterval(episodeCheckInterval)
        episodeCheckInterval = null
      }
    })
  }
})

watch(pendingNavigateScreen, (scr) => {
  if (!scr) return
  pendingNavigateScreen.value = null
  const routeMap: Partial<Record<StudioScreenKind, string>> = {
    home: '/',
    search: '/discover',
    library: '/library',
    live_tv: '/iptv',
    downloads: '/downloads',
    settings: '/settings',
  }
  const target = routeMap[scr]
  if (target) void router.push(target)
})

watch(
  () => route.name,
  (name) => {
    const screenMap: Record<string, StudioScreenKind> = {
      home: 'home',
      discover: 'search',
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
      name === 'home' || name === 'discover' || name === 'search' || name === 'library'
        ? (name === 'discover' ? 'search' : name)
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
  window.removeEventListener('mouseup', handleMouseButton)
  stopListening()
})
</script>

<template>
  <div class="vessel-shell" :class="shellClasses">
    <a href="#main-content" class="skip-link">Skip to content</a>

    <div class="shell-body">
      <AppNav
        v-if="!isPlayerRoute"
        :collapsed="sidebarCollapsed"
        :has-app-update="hasAppUpdate"
        :has-plugin-update="hasPluginUpdate"
        @update:collapsed="setSidebarCollapsed"
      />
      <main id="main-content" class="shell-main" tabindex="-1">
        <RouterView v-slot="{ Component, route: currentRoute }">
          <Transition
            :name="uiPreferences.shell.reducedMotion ? undefined : 'page-fade'"
            :css="!uiPreferences.shell.reducedMotion"
            :duration="uiPreferences.shell.reducedMotion ? 0 : { enter: 120, leave: 60 }"
            mode="out-in"
            appear
          >
            <KeepAlive :include="['HomeView', 'DiscoverView', 'LibraryView', 'ExtensionsView']">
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

    <ThemeStudioModal v-if="themeStudioOpen" />
    <AutomationRulesModal v-if="automationModalOpen" />
    <CommandPalette
      v-if="commandPaletteOpen"
      :open="commandPaletteOpen"
      @close="commandPaletteOpen = false"
      @toggle-sidebar="setSidebarCollapsed(!sidebarCollapsed)"
    />

    <ShortcutsModal v-if="shortcutsModalOpen" @close="shortcutsModalOpen = false" />

    <OnboardingModal
      v-if="onboardingOpen && !showSplash"
      @done="finishOnboarding(false)"
      @open-store="finishOnboarding(true)"
    />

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

.shell-main {
  flex: 1;
  min-width: 0;
  overflow-y: auto;
  overflow-x: hidden;
  overscroll-behavior: contain;
  scrollbar-gutter: stable;
  padding: 0;
}
</style>
