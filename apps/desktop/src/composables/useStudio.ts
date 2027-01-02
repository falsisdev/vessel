import { computed, ref, shallowRef, watch } from 'vue'
import { isTauriRuntime, vesselApi } from '@/api/vessel'
import { safeJsonParse } from '@/utils/safeJson'
import { useTheme } from '@/composables/useTheme'
import { useUiPreferences } from '@/composables/useUiPreferences'
import { pushToast } from '@/composables/useVesselEvents'
import type {
  AppearanceTokens,
  AutomationRule,
  BackgroundMediaMode,
  PlayerProfile,
  PlayerProfileSettings,
  RuleCondition,
  ScreenWidgetPlacement,
  SplitLayoutMode,
  StudioScreenKind,
  StudioState,
  TabBarPosition,
  TabEntry,
  TabGroup,
  WidgetCatalogEntry,
  WorkspaceProfile,
} from '@/types/vessel'

const LOCAL_STUDIO_KEY = 'vessel_studio_state_v1'
const LOCAL_RULES_KEY = 'vessel_automation_rules_v1'
const LOCAL_PLAYER_PROFILES_KEY = 'vessel_player_profiles_v1'

export function defaultAppearanceTokens(): AppearanceTokens {
  return {
    borderRadiusPx: 12,
    surfaceOpacityPct: 100,
    glassBlurEnabled: false,
    glassBlurPx: 12,
    adaptiveAccentEnabled: false,
    fontFamily: 'system',
    uiScalePct: 100,
  }
}

export function fallbackStudioState(): StudioState {
  return {
    activeProfileId: 'standard',
    profiles: [
      {
        id: 'standard',
        name: 'Standart',
        icon: 'layout',
        accentColor: '#cba6f7',
        isBuiltin: true,
        desktopBlueprint: {
          toolbar: {
            layout: 'expanded_sidebar',
            position: 'left',
            iconSizePx: 19,
            barThicknessPx: 72,
            labelMode: 'auto',
            activeStyle: 'pill',
            systemSectionPlacement: 'end',
          },
          navItems: [],
          widgets: [
            {
              instanceId: 'home-hero',
              widgetId: 'core.home.hero',
              screen: 'home',
              slot: 'main',
              visible: true,
              colSpan: 12,
              heightMode: 'standard',
              order: 0,
              config: { showWatch: true, showDetails: true, showTrailer: true, showAddList: true },
            },
            {
              instanceId: 'home-cw',
              widgetId: 'core.home.continue_watching',
              screen: 'home',
              slot: 'main',
              visible: true,
              colSpan: 12,
              heightMode: 'standard',
              order: 1,
              config: {},
            },
            {
              instanceId: 'home-recent-iptv',
              widgetId: 'core.home.recent_iptv',
              screen: 'home',
              slot: 'main',
              visible: true,
              colSpan: 12,
              heightMode: 'compact',
              order: 2,
              config: {},
            },
            {
              instanceId: 'home-catalogs',
              widgetId: 'core.home.plugin_catalogs',
              screen: 'home',
              slot: 'main',
              visible: true,
              colSpan: 12,
              heightMode: 'standard',
              order: 3,
              config: {},
            },
          ],
          hiddenWidgetIds: [],
        },
        mobileBlueprint: {
          toolbar: {
            layout: 'expanded_sidebar',
            position: 'bottom',
            iconSizePx: 19,
            barThicknessPx: 64,
            labelMode: 'auto',
            activeStyle: 'pill',
            systemSectionPlacement: 'end',
          },
          navItems: [],
          widgets: [],
          hiddenWidgetIds: [],
        },
        tvBlueprint: {
          toolbar: {
            layout: 'collapsed_rail',
            position: 'left',
            iconSizePx: 21,
            barThicknessPx: 72,
            labelMode: 'auto',
            activeStyle: 'pill',
            systemSectionPlacement: 'end',
          },
          navItems: [],
          widgets: [],
          hiddenWidgetIds: [],
        },
        themeId: 'catppuccin-mocha',
        appearance: defaultAppearanceTokens(),
        tabSession: {
          tabsEnabled: false,
          tabBarPosition: 'top',
          splitLayout: 'single',
          backgroundMediaMode: 'mini_preview',
          restoreSession: true,
          activeTabId: 'tab-home',
          activePaneIndex: 0,
          tabs: [
            {
              id: 'tab-home',
              title: 'Ana Sayfa',
              route: '/',
              iconName: 'home',
              pinned: false,
              paneIndex: 0,
              isPlayingMedia: false,
              muted: false,
            },
          ],
          groups: [],
        },
      },
    ],
  }
}

const studioState = ref<StudioState>(fallbackStudioState())
const widgetCatalog = shallowRef<WidgetCatalogEntry[]>([])
const automationRules = ref<AutomationRule[]>([])
const playerProfiles = ref<PlayerProfile[]>(
  (() => {
    try {
      const raw = localStorage.getItem(LOCAL_PLAYER_PROFILES_KEY)
      return safeJsonParse<PlayerProfile[]>(raw, [])
    } catch {
      return []
    }
  })(),
)
const studioLoaded = shallowRef(false)
const studioEditMode = shallowRef(false)
const widgetStoreOpen = shallowRef(false)
const themeStudioOpen = shallowRef(false)
const automationModalOpen = shallowRef(false)
const adaptiveAccentOverride = shallowRef<string | null>(null)
const activeStudioScreen = shallowRef<StudioScreenKind>('home')
const pendingTabRoute = shallowRef<string | null>(null)
const pendingNavigateScreen = shallowRef<StudioScreenKind | null>(null)

export type SnapZone =
  | 'left'
  | 'right'
  | 'top'
  | 'bottom'
  | 'top_left'
  | 'top_right'
  | 'bottom_left'
  | 'bottom_right'
  | 'center'

const draggingTabId = shallowRef<string | null>(null)
const draggingTabPos = shallowRef<{ x: number; y: number } | null>(null)
const activeSnapZone = shallowRef<SnapZone | null>(null)
const splitPaneRoutes = ref<Record<number, string>>({
  0: '/',
  1: '/discover',
  2: '/library',
  3: '/iptv',
})
const backgroundPlaybackTab = ref<{
  tabId: string
  title: string
  subtitle?: string
  route: string
  poster?: string
  streamUrl?: string
  kind?: string
  positionSec?: number
  muted: boolean
} | null>(null)

let saveTimer: number | null = null
let ruleClockTimer: number | null = null
let watcherInitialized = false

export function applyAppearanceTokens(tokens: AppearanceTokens, customAccent?: string | null): void {
  if (typeof document === 'undefined') return
  const root = document.documentElement
  root.style.setProperty('--vessel-radius', `${Math.min(24, Math.max(0, tokens.borderRadiusPx || 12))}px`)
  root.style.setProperty('--vessel-ui-scale', String((Math.min(130, Math.max(85, tokens.uiScalePct || 100))) / 100))
  root.style.setProperty('--vessel-surface-alpha', String((Math.min(100, Math.max(60, tokens.surfaceOpacityPct || 100))) / 100))
  const fontVal =
    tokens.fontFamily === 'inter'
      ? "'Inter', system-ui, -apple-system, sans-serif"
      : tokens.fontFamily === 'jetbrains_mono'
        ? "'JetBrains Mono', ui-monospace, monospace"
        : tokens.fontFamily && tokens.fontFamily !== 'system'
          ? tokens.fontFamily
          : "system-ui, -apple-system, BlinkMacSystemFont, 'Segoe UI', Roboto, sans-serif"
  root.style.setProperty('--vessel-font-family', fontVal)

  if (tokens.glassBlurEnabled) {
    root.dataset.glassBlur = '1'
    root.style.setProperty('--vessel-glass-blur', `${Math.min(24, Math.max(0, tokens.glassBlurPx || 12))}px`)
  } else {
    delete root.dataset.glassBlur
    root.style.setProperty('--vessel-glass-blur', '0px')
  }

  if (tokens.adaptiveAccentEnabled && customAccent) {
    root.style.setProperty('--vessel-accent-dynamic', customAccent)
  } else {
    root.style.removeProperty('--vessel-accent-dynamic')
  }
}

export function extractAdaptiveAccentFromUrl(imageUrl?: string | null): void {
  const active = studioState.value.profiles.find((p) => p.id === studioState.value.activeProfileId)
  if (!active?.appearance.adaptiveAccentEnabled || !imageUrl) {
    adaptiveAccentOverride.value = null
    return
  }
  const run = () => {
    const img = new Image()
    img.crossOrigin = 'anonymous'
    img.onload = () => {
      try {
        const canvas = document.createElement('canvas')
        canvas.width = 16
        canvas.height = 16
        const ctx = canvas.getContext('2d')
        if (!ctx) return
        ctx.drawImage(img, 0, 0, 16, 16)
        const data = ctx.getImageData(0, 0, 16, 16).data
        let r = 0
        let g = 0
        let b = 0
        let count = 0
        for (let i = 0; i < data.length; i += 4) {
          const pr = data[i] ?? 0
          const pg = data[i + 1] ?? 0
          const pb = data[i + 2] ?? 0
          const lum = pr * 0.299 + pg * 0.587 + pb * 0.114
          if (lum > 35 && lum < 225) {
            r += pr
            g += pg
            b += pb
            count++
          }
        }
        if (count > 0) {
          const hex = `#${[r, g, b]
            .map((v) => Math.round(v / count).toString(16).padStart(2, '0'))
            .join('')}`
          adaptiveAccentOverride.value = hex
        }
      } catch {
        // Non-fatal CORS/image errors
      }
    }
    img.src = imageUrl
  }
  if ('requestIdleCallback' in window) {
    window.requestIdleCallback(run, { timeout: 400 })
  } else {
    globalThis.setTimeout(run, 16)
  }
}

export function useStudio() {
  const { selectTheme } = useTheme()
  const { uiPreferences, savePreferences } = useUiPreferences()

  const activeProfile = computed<WorkspaceProfile>(
    () =>
      studioState.value.profiles.find((p) => p.id === studioState.value.activeProfileId) ??
      studioState.value.profiles[0] ??
      fallbackStudioState().profiles[0]!,
  )

  const tabSession = computed(() => activeProfile.value.tabSession)
  const tabsEnabled = computed(() => Boolean(tabSession.value?.tabsEnabled))

  if (!watcherInitialized) {
    watcherInitialized = true
    watch(
      () => [activeProfile.value.appearance, adaptiveAccentOverride.value] as const,
      ([app, dyn]) => {
        applyAppearanceTokens(app, dyn)
      },
      { deep: true, immediate: true },
    )
  }

  function schedulePersistStudio(): void {
    try {
      localStorage.setItem(LOCAL_STUDIO_KEY, JSON.stringify(studioState.value))
    } catch {
      // Ignore quota errors
    }
    if (!isTauriRuntime()) return
    if (saveTimer !== null) window.clearTimeout(saveTimer)
    saveTimer = window.setTimeout(() => {
      void vesselApi.saveStudioState(studioState.value).catch(() => {})
    }, 220)
  }

  async function loadStudio(): Promise<void> {
    if (isTauriRuntime()) {
      try {
        const [st, catalog, rules] = await Promise.all([
          vesselApi.getStudioState(),
          vesselApi.listWidgetCatalog(),
          vesselApi.listAutomationRules(),
        ])
        studioState.value = st
        widgetCatalog.value = catalog
        automationRules.value = rules
      } catch {
        // fallback below
      }
    } else {
      try {
        const raw = localStorage.getItem(LOCAL_STUDIO_KEY)
        if (raw) {
          const parsedStudio = safeJsonParse<StudioState | null>(raw, null)
          if (parsedStudio && Array.isArray(parsedStudio.profiles) && parsedStudio.profiles.length > 0) {
            studioState.value = parsedStudio
          }
        }
        const rawRules = localStorage.getItem(LOCAL_RULES_KEY)
        if (rawRules) {
          const parsedRules = safeJsonParse<AutomationRule[] | null>(rawRules, null)
          if (Array.isArray(parsedRules)) automationRules.value = parsedRules
        }
      } catch {
        // Ignore parse issues
      }
    }
    studioLoaded.value = true
    applyAppearanceTokens(activeProfile.value.appearance, adaptiveAccentOverride.value)
    ensureRuleClock()
  }

  async function refreshWidgetCatalog(): Promise<void> {
    if (!isTauriRuntime()) return
    try {
      widgetCatalog.value = await vesselApi.listWidgetCatalog()
    } catch {
      // Non-fatal
    }
  }

  async function activateProfile(profileId: string): Promise<void> {
    const target = studioState.value.profiles.find((p) => p.id === profileId)
    if (!target) return
    studioState.value = { ...studioState.value, activeProfileId: profileId }
    if (target.themeId) {
      selectTheme(target.themeId)
    }
    const tb = target.desktopBlueprint.toolbar
    await savePreferences({
      ...uiPreferences.value,
      shell: {
        ...uiPreferences.value.shell,
        layout: tb.layout,
        navPosition: tb.position,
        systemSectionPlacement: (tb.systemSectionPlacement as 'start' | 'end') || 'end',
      },
      advanced: {
        ...uiPreferences.value.advanced,
        customCssEnabled: Boolean(target.customCss && target.customCss.trim().length > 0),
        customCss: target.customCss ?? uiPreferences.value.advanced.customCss,
      },
    })
    if (isTauriRuntime()) {
      try {
        studioState.value = await vesselApi.activateWorkspaceProfile(profileId)
      } catch {
        schedulePersistStudio()
      }
    } else {
      schedulePersistStudio()
    }
  }

  function mutateActiveProfile(mutator: (p: WorkspaceProfile) => WorkspaceProfile): void {
    const idx = studioState.value.profiles.findIndex((p) => p.id === activeProfile.value.id)
    if (idx < 0) return
    const nextProfiles = [...studioState.value.profiles]
    nextProfiles[idx] = mutator(nextProfiles[idx]!)
    studioState.value = { ...studioState.value, profiles: nextProfiles }
    schedulePersistStudio()
  }

  function getScreenWidgets(screen: StudioScreenKind): ScreenWidgetPlacement[] {
    return [...activeProfile.value.desktopBlueprint.widgets]
      .filter((w) => w.screen === screen)
      .sort((a, b) => a.order - b.order)
  }

  function setScreenWidgets(screen: StudioScreenKind, nextList: ScreenWidgetPlacement[]): void {
    mutateActiveProfile((p) => {
      const others = p.desktopBlueprint.widgets.filter((w) => w.screen !== screen)
      const normalized = nextList.map((w, idx) => ({ ...w, order: idx }))
      return {
        ...p,
        desktopBlueprint: {
          ...p.desktopBlueprint,
          widgets: [...others, ...normalized],
        },
      }
    })
  }

  function addWidgetToScreen(entry: WidgetCatalogEntry, screen: StudioScreenKind): void {
    const existing = getScreenWidgets(screen)
    const next: ScreenWidgetPlacement = {
      instanceId: `${entry.widgetId}-${Date.now()}`,
      widgetId: entry.widgetId,
      screen,
      slot: 'main',
      visible: true,
      colSpan: entry.defaultCols,
      rowSpan: 1,
      heightMode: entry.defaultHeight,
      order: 0,
      config: entry.widgetId === 'core.home.quick_random' ? { diceMode: 'card', sourceMode: 'all' } : {},
    }
    setScreenWidgets(screen, [next, ...existing])
  }

  function removeWidgetFromScreen(screen: StudioScreenKind, instanceId: string): void {
    const remaining = getScreenWidgets(screen).filter((w) => w.instanceId !== instanceId)
    setScreenWidgets(screen, remaining)
  }

  function setTabsEnabled(enabled: boolean): void {
    mutateActiveProfile((p) => ({
      ...p,
      tabSession: { ...p.tabSession, tabsEnabled: enabled },
    }))
  }

  function setTabBarPosition(pos: TabBarPosition): void {
    mutateActiveProfile((p) => ({
      ...p,
      tabSession: { ...p.tabSession, tabBarPosition: pos },
    }))
  }

  function setSplitLayout(mode: SplitLayoutMode): void {
    mutateActiveProfile((p) => ({
      ...p,
      tabSession: { ...p.tabSession, splitLayout: mode },
    }))
  }

  function setBackgroundMediaMode(mode: BackgroundMediaMode): void {
    mutateActiveProfile((p) => ({
      ...p,
      tabSession: { ...p.tabSession, backgroundMediaMode: mode },
    }))
  }

  function openInNewTab(routePath: string, title: string, iconName?: string, activate = true): TabEntry {
    const tab: TabEntry = {
      id: `tab-${Date.now()}-${Math.random().toString(36).slice(2, 6)}`,
      title,
      route: routePath,
      iconName,
      pinned: false,
      paneIndex: activeProfile.value.tabSession.activePaneIndex || 0,
      isPlayingMedia: routePath.startsWith('/watch/'),
      muted: false,
    }
    mutateActiveProfile((p) => ({
      ...p,
      tabSession: {
        ...p.tabSession,
        tabsEnabled: true,
        activeTabId: activate ? tab.id : p.tabSession.activeTabId,
        tabs: [...p.tabSession.tabs, tab],
      },
    }))
    if (activate) {
      splitPaneRoutes.value = {
        ...splitPaneRoutes.value,
        [tab.paneIndex]: routePath,
      }
    }
    return tab
  }

  function closeTab(tabId: string): string | null {
    const curTabs = activeProfile.value.tabSession.tabs
    const idx = curTabs.findIndex((t) => t.id === tabId)
    const target = idx >= 0 ? curTabs[idx] : undefined
    if (!target || target.pinned) return null
    const wasActive = activeProfile.value.tabSession.activeTabId === tabId
    const nextTabs = curTabs.filter((t) => t.id !== tabId)
    const fallbackTabs = nextTabs.length > 0 ? nextTabs : fallbackStudioState().profiles[0]!.tabSession.tabs
    const nextIdx = Math.min(idx, fallbackTabs.length - 1)
    const nextTab = wasActive ? fallbackTabs[Math.max(0, nextIdx)] : undefined
    const nextActive = wasActive ? nextTab?.id : activeProfile.value.tabSession.activeTabId
    if (wasActive && nextTab?.route) {
      pendingTabRoute.value = nextTab.route
    }
    mutateActiveProfile((p) => ({
      ...p,
      tabSession: {
        ...p.tabSession,
        activeTabId: nextActive,
        tabs: fallbackTabs,
      },
    }))
    return wasActive ? (nextTab?.route ?? '/') : null
  }

  function commitTabSnap(tabId: string, zone: SnapZone): string | null {
    const tab = activeProfile.value.tabSession.tabs.find((t) => t.id === tabId)
    if (!tab) return null
    const curSplit = activeProfile.value.tabSession.splitLayout
    let nextLayout: SplitLayoutMode = 'dual_horizontal'
    let targetPane = 1

    if (zone === 'center') {
      nextLayout = 'single'
      targetPane = 0
    } else if (zone === 'left' || zone === 'right') {
      nextLayout = 'dual_horizontal'
      targetPane = zone === 'left' ? 0 : 1
    } else if (zone === 'top' || zone === 'bottom') {
      nextLayout = 'dual_vertical'
      targetPane = zone === 'top' ? 0 : 1
    } else {
      // Corner snap: 3x or 4x depending on current panes
      const useQuad = curSplit === 'triple' || curSplit === 'quad' || zone === 'bottom_left'
      nextLayout = useQuad ? 'quad' : 'triple'
      targetPane =
        zone === 'top_left'
          ? 0
          : zone === 'top_right'
            ? 1
            : zone === 'bottom_left'
              ? (useQuad ? 2 : 1)
              : (useQuad ? 3 : 2)
    }

    splitPaneRoutes.value = {
      ...splitPaneRoutes.value,
      [targetPane]: tab.route,
    }
    if (targetPane === 0) {
      pendingTabRoute.value = tab.route
    }
    mutateActiveProfile((p) => ({
      ...p,
      tabSession: {
        ...p.tabSession,
        splitLayout: nextLayout,
        activePaneIndex: targetPane,
        activeTabId: targetPane === 0 ? tab.id : p.tabSession.activeTabId,
        tabs: p.tabSession.tabs.map((t) =>
          t.id === tab.id ? { ...t, paneIndex: targetPane } : t,
        ),
      },
    }))
    return targetPane === 0 ? tab.route : null
  }

  function togglePinTab(tabId: string): void {
    mutateActiveProfile((p) => {
      const updated = p.tabSession.tabs.map((t) =>
        t.id === tabId ? { ...t, pinned: !t.pinned } : t,
      )
      updated.sort((a, b) => Number(b.pinned) - Number(a.pinned))
      return { ...p, tabSession: { ...p.tabSession, tabs: updated } }
    })
  }

  function createTabGroup(title: string, color: string, initialTabId?: string): TabGroup {
    const grp: TabGroup = {
      id: `grp-${Date.now()}`,
      title,
      color,
      collapsed: false,
    }
    mutateActiveProfile((p) => ({
      ...p,
      tabSession: {
        ...p.tabSession,
        groups: [...p.tabSession.groups, grp],
        tabs: initialTabId
          ? p.tabSession.tabs.map((t) => (t.id === initialTabId ? { ...t, groupId: grp.id } : t))
          : p.tabSession.tabs,
      },
    }))
    return grp
  }

  function toggleGroupCollapsed(groupId: string): void {
    mutateActiveProfile((p) => ({
      ...p,
      tabSession: {
        ...p.tabSession,
        groups: p.tabSession.groups.map((g) =>
          g.id === groupId ? { ...g, collapsed: !g.collapsed } : g,
        ),
      },
    }))
  }

  function updateCurrentTabRoute(routePath: string, title?: string): void {
    if (pendingTabRoute.value && routePath !== pendingTabRoute.value) {
      return
    }
    pendingTabRoute.value = null
    const activeId = activeProfile.value.tabSession.activeTabId
    if (!activeId) return
    const prev = activeProfile.value.tabSession.tabs.find((t) => t.id === activeId)
    if (routePath.startsWith('/watch/')) {
      backgroundPlaybackTab.value = null
    }
    void prev
    mutateActiveProfile((p) => ({
      ...p,
      tabSession: {
        ...p.tabSession,
        tabs: p.tabSession.tabs.map((t) =>
          t.id === activeId
            ? {
                ...t,
                route: routePath,
                title: title ?? t.title,
                isPlayingMedia: routePath.startsWith('/watch/'),
              }
            : t,
        ),
      },
    }))
  }

  async function savePlayerProfiles(profiles: PlayerProfile[]): Promise<void> {
    playerProfiles.value = profiles
    try {
      localStorage.setItem(LOCAL_PLAYER_PROFILES_KEY, JSON.stringify(profiles))
    } catch {
      // Ignore
    }
  }

  async function saveRules(rules: AutomationRule[]): Promise<void> {
    automationRules.value = rules
    try {
      localStorage.setItem(LOCAL_RULES_KEY, JSON.stringify(rules))
    } catch {
      // Ignore
    }
    if (isTauriRuntime()) {
      await vesselApi.saveAutomationRules(rules)
    }
    ensureRuleClock()
  }

  function matchCondition(cond: RuleCondition, ctx: { screen?: StudioScreenKind; mediaType?: string; pluginId?: string; fullscreen?: boolean }): boolean {
    const now = new Date()
    const hhmm = `${String(now.getHours()).padStart(2, '0')}:${String(now.getMinutes()).padStart(2, '0')}`
    switch (cond.type) {
      case 'time_between':
        return cond.startHhmm <= cond.endHhmm
          ? hhmm >= cond.startHhmm && hhmm <= cond.endHhmm
          : hhmm >= cond.startHhmm || hhmm <= cond.endHhmm
      case 'time_range': {
        const hr = now.getHours()
        return cond.startHour <= cond.endHour
          ? hr >= cond.startHour && hr < cond.endHour
          : hr >= cond.startHour || hr < cond.endHour
      }
      case 'active_profile_is':
        return activeProfile.value.id === cond.profileId
      case 'platform_is':
        return cond.platform === 'desktop'
      case 'media_type_is':
        return (ctx.mediaType ?? '').toLowerCase() === cond.mediaType.toLowerCase()
      case 'plugin_is':
        return ctx.pluginId === cond.pluginId
      case 'subtitles_enabled':
      case 'content_language':
      case 'audio_language':
      case 'subtitle_language':
      case 'network_type':
      case 'device_mode':
      case 'is_charging':
      case 'battery_below':
      case 'orientation':
        return true
      case 'is_fullscreen':
        return Boolean(ctx.fullscreen) === cond.value
      default:
        return true
    }
  }

  const sessionPlayerOverrides = ref<PlayerProfileSettings | null>(null)

  function resolveMatchingPlayerProfile(
    ctx: { screen?: StudioScreenKind; mediaType?: string; pluginId?: string; fullscreen?: boolean } = {},
  ): PlayerProfile | null {
    for (const prof of playerProfiles.value) {
      if (!prof.enabled) continue
      const pass =
        prof.conditions.length === 0 ||
        (prof.conditionLogic === 'all'
          ? prof.conditions.every((c) => matchCondition(c, ctx))
          : prof.conditions.some((c) => matchCondition(c, ctx)))
      if (pass) return prof
    }
    return null
  }

  function mergeSessionPlayerOverrides(patch: Partial<PlayerProfileSettings>): void {
    sessionPlayerOverrides.value = {
      ...(sessionPlayerOverrides.value ?? {}),
      ...patch,
    }
  }

  function clearSessionPlayerOverrides(): void {
    sessionPlayerOverrides.value = null
  }

  async function runRuleActions(rule: AutomationRule): Promise<void> {
    for (const act of rule.actions) {
      if (act.type === 'switch_workspace_profile') {
        await activateProfile(act.profileId)
      } else if (act.type === 'apply_theme') {
        selectTheme(act.themeId)
      } else if (act.type === 'set_nav_layout') {
        await savePreferences({
          ...uiPreferences.value,
          shell: {
            ...uiPreferences.value.shell,
            layout: act.layout,
            navPosition: act.position ?? uiPreferences.value.shell.navPosition,
          },
        })
      } else if (act.type === 'toggle_browser_tabs') {
        setTabsEnabled(act.enabled)
      } else if (act.type === 'navigate_screen') {
        pendingNavigateScreen.value = act.screen
      } else if (act.type === 'show_notification') {
        pushToast('info', `${act.title}: ${act.message}`)
      } else if (act.type === 'set_subtitles_enabled') {
        mergeSessionPlayerOverrides({ subtitlesEnabled: act.enabled })
      } else if (act.type === 'set_subtitle_language') {
        mergeSessionPlayerOverrides({ preferredSubtitleLanguage: act.language })
      } else if (act.type === 'set_subtitle_source') {
        mergeSessionPlayerOverrides({ preferredSubtitleSource: act.source })
      } else if (act.type === 'set_audio_language') {
        mergeSessionPlayerOverrides({ preferredAudioLanguage: act.language })
      } else if (act.type === 'set_playback_speed') {
        mergeSessionPlayerOverrides({ playbackSpeed: act.speed })
      } else if (act.type === 'set_aspect_mode') {
        mergeSessionPlayerOverrides({ aspectMode: act.mode })
      } else if (act.type === 'apply_player_profile') {
        const found = playerProfiles.value.find((p) => p.id === act.profileId)
        if (found) mergeSessionPlayerOverrides(found.settings)
      }
    }
  }

  async function evaluateAutomationTrigger(
    triggerType: AutomationRule['trigger']['type'],
    ctx: { screen?: StudioScreenKind; mediaType?: string; pluginId?: string; fullscreen?: boolean } = {},
  ): Promise<void> {
    if (triggerType === 'playback_start') {
      const matchedProfile = resolveMatchingPlayerProfile(ctx)
      if (matchedProfile) {
        mergeSessionPlayerOverrides(matchedProfile.settings)
      }
    }
    const enabled = automationRules.value.filter((r) => r.enabled && r.trigger.type === triggerType)
    if (enabled.length === 0) return

    for (const rule of enabled) {
      if (rule.trigger.type === 'screen_enter' && rule.trigger.screen !== ctx.screen) continue
      if (rule.trigger.type === 'fullscreen_changed' && rule.trigger.fullscreen !== ctx.fullscreen) continue
      const pass =
        rule.conditions.length === 0 ||
        (rule.conditionLogic === 'all'
          ? rule.conditions.every((c) => matchCondition(c, ctx))
          : rule.conditions.some((c) => matchCondition(c, ctx)))
      if (!pass) continue
      await runRuleActions(rule)
    }
  }

  function ensureRuleClock(): void {
    const hasTimeRules = automationRules.value.some((r) => r.enabled && r.trigger.type === 'time_schedule')
    if (!hasTimeRules) {
      if (ruleClockTimer !== null) {
        window.clearInterval(ruleClockTimer)
        ruleClockTimer = null
      }
      return
    }
    if (ruleClockTimer !== null) return
    ruleClockTimer = window.setInterval(() => {
      const now = new Date()
      const hhmm = `${String(now.getHours()).padStart(2, '0')}:${String(now.getMinutes()).padStart(2, '0')}`
      const day = now.getDay()
      for (const r of automationRules.value) {
        if (!r.enabled || r.trigger.type !== 'time_schedule') continue
        if (r.trigger.timeHhmm === hhmm && (r.trigger.days.length === 0 || r.trigger.days.includes(day))) {
          const pass =
            r.conditions.length === 0 ||
            (r.conditionLogic === 'all'
              ? r.conditions.every((c) => matchCondition(c, {}))
              : r.conditions.some((c) => matchCondition(c, {})))
          if (pass) void runRuleActions(r)
        }
      }
    }, 60_000)
  }

  return {
    studioState,
    activeProfile,
    tabSession,
    tabsEnabled,
    widgetCatalog,
    automationRules,
    playerProfiles,
    savePlayerProfiles,
    studioLoaded,
    studioEditMode,
    runRuleActions,
    widgetStoreOpen,
    themeStudioOpen,
    automationModalOpen,
    splitPaneRoutes,
    backgroundPlaybackTab,
    activeStudioScreen,
    pendingTabRoute,
    pendingNavigateScreen,
    draggingTabId,
    draggingTabPos,
    activeSnapZone,
    loadStudio,
    refreshWidgetCatalog,
    activateProfile,
    mutateActiveProfile,
    getScreenWidgets,
    setScreenWidgets,
    addWidgetToScreen,
    removeWidgetFromScreen,
    setTabsEnabled,
    setTabBarPosition,
    setSplitLayout,
    setBackgroundMediaMode,
    openInNewTab,
    closeTab,
    commitTabSnap,
    togglePinTab,
    createTabGroup,
    toggleGroupCollapsed,
    updateCurrentTabRoute,
    saveRules,
    evaluateAutomationTrigger,
    sessionPlayerOverrides,
    clearSessionPlayerOverrides,
    extractAdaptiveAccentFromUrl,
  }
}
