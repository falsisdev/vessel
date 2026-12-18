<script setup lang="ts">
import { computed, nextTick, onActivated, onDeactivated, onMounted, onUnmounted, ref, shallowRef, watch } from 'vue'
import { useRouter } from 'vue-router'
import {
  ArrowDown,
  ArrowUp,
  CheckCircle2,
  ChevronLeft,
  ChevronRight,
  Download,
  Eye,
  EyeOff,
  GripVertical,
  Info,
  Layers,
  Pencil,
  Play,
  RefreshCw,
  SlidersHorizontal,
  Sparkles,
  Star,
  Trash2,
  WifiOff,
  X,
} from 'lucide-vue-next'
import { isTauriRuntime, vesselApi } from '@/api/vessel'
import VesselLogo from '@/components/brand/VesselLogo.vue'
import MediaCard from '@/components/media/MediaCard.vue'
import ContinueWatchingEditModal from '@/components/home/ContinueWatchingEditModal.vue'
import BentoGridHost from '@/components/studio/BentoGridHost.vue'
import { useHomeCache } from '@/composables/useHomeCache'
import { useI18n } from '@/composables/useI18n'
import { useLibraryState } from '@/composables/useLibraryState'
import { usePlayerSession } from '@/composables/usePlayerSession'
import { useStudio } from '@/composables/useStudio'
import { useUiPreferences } from '@/composables/useUiPreferences'
import { pushToast, useVesselEvents } from '@/composables/useVesselEvents'
import { isLiveMediaIdentifier, isLiveTvPlugin, isNonCatalogPlugin, resolveLiveGroupName } from '@/utils/liveTv'
import { extractYouTubeVideoId, loadTrailerProxyBase, useTrailerProxyBase, youtubeAmbientEmbedUrl } from '@/utils/trailer'
import type {
  ContinueWatchingEntry,
  Episode,
  HeroBannerMode,
  HomeSection,
  HomeShelfResult,
  MediaDetail,
  MediaSummary,
  PlaybackProgress,
  PluginListEntry,
  StoredDownload,
} from '@/types/vessel'

const router = useRouter()
const { t, currentLang } = useI18n()
const { refreshLibraryState } = useLibraryState()
const { setSession } = usePlayerSession()
const { uiPreferences, preferencesLoaded, loadPreferences, savePreferences } = useUiPreferences()
const {
  studioEditMode,
  widgetStoreOpen,
  getScreenWidgets,
  setScreenWidgets,
  extractAdaptiveAccentFromUrl,
} = useStudio()
const {
  cachedShelves: shelves,
  cachedContinueWatching: continueWatching,
  cachedPlugins: allPlugins,
  cachedFilterKey,
  hasLoadedOnce,
} = useHomeCache()
const {
  activeHomeRequestId,
  isLoadingHome,
  homeStreamShelves,
  startListening,
  startHomeFeedsStream,
} = useVesselEvents()

const pendingFilterKey = shallowRef('')

const loading = shallowRef(false)
const isOffline = shallowRef(typeof navigator !== 'undefined' ? !navigator.onLine : false)
const offlineDownloads = ref<StoredDownload[]>([])
const launchingDownloadId = shallowRef('')
const resumingKey = shallowRef<string | null>(null)
const heroIndex = shallowRef(0)
const heroDetails = ref<Record<string, MediaDetail>>({})
const heroSourceModal = ref<{
  pluginId: string
  nativeId: string
  detail: MediaDetail
  episode: Episode
  streams: import('@/types/vessel').StreamCandidate[]
  subtitles: import('@/types/vessel').SubtitleTrack[]
  skipSegments?: import('@/types/vessel').SkipSegment[]
  startPositionMs?: number
} | null>(null)

const editingCwEntry = ref<ContinueWatchingEntry | null>(null)
const cwEditEpisodes = ref<Episode[]>([])
const cwEditProgressRows = ref<PlaybackProgress[]>([])
const cwEditLoadingEps = shallowRef(false)
const cwEditSaving = shallowRef(false)
const cwEditSeason = shallowRef(1)
const cwEditEpisode = shallowRef(1)
const cwEditStreamId = shallowRef('')
const cwEditEpTitle = shallowRef('')
const cwEditWatchedMin = shallowRef(0)
const cwEditDurationMs = shallowRef(24 * 60_000)
const cwEditDurationMin = computed(() => Math.max(1, Math.round(cwEditDurationMs.value / 60_000)))
const cwEditPercent = shallowRef(0)

const cwContextMenu = ref<{ entry: ContinueWatchingEntry; x: number; y: number } | null>(null)
let cwLongPressTimer: number | null = null
let cwLongPressFired = false
let cwPressStartX = 0
let cwPressStartY = 0

let heroAutoTimer: number | null = null

defineOptions({ name: 'HomeView' })

const enabledPlugins = computed(() => allPlugins.value.filter((p) => p.enabled))
const livePluginIdSet = computed(
  () => new Set(allPlugins.value.filter(isLiveTvPlugin).map((p) => p.manifest.id)),
)
const homeEligiblePlugins = computed(() =>
  enabledPlugins.value.filter((p) => !isLiveTvPlugin(p) && !isNonCatalogPlugin(p)),
)

const activeHomePluginIds = computed<string[]>(() => {
  const eligibleSet = new Set(homeEligiblePlugins.value.map((p) => p.manifest.id))
  const sel = uiPreferences.value.home.selectedPlugins
  if (sel && sel.length > 0) {
    return sel.filter((id) => eligibleSet.has(id))
  }
  if (sel && sel.length === 0) {
    return []
  }
  // Default when user hasn't picked explicitly yet: smart curated starter set <= 5 VOD/anime plugins
  const vodEnabled = homeEligiblePlugins.value
  const vodSet = new Set(vodEnabled.map((p) => p.manifest.id))
  const preferred = ['anizium', 'diziwatch', 'yabancidizi', 'animecix', 'seicode']
  const picked: string[] = []
  for (const id of preferred) {
    if (vodSet.has(id) && picked.length < 5) picked.push(id)
  }
  for (const p of vodEnabled) {
    if (!picked.includes(p.manifest.id) && picked.length < 5) {
      picked.push(p.manifest.id)
    }
  }
  return picked
})

const activeHeroPluginIds = computed<string[]>(() => {
  const eligibleSet = new Set(homeEligiblePlugins.value.map((p) => p.manifest.id))
  const sel = uiPreferences.value.home.heroPlugins
  if (!sel || sel.length === 0) return []
  return sel.filter((id) => eligibleSet.has(id))
})

const groupedEnabledPlugins = computed(() => {
  const buckets = new Map<string, PluginListEntry[]>()
  for (const p of homeEligiblePlugins.value) {
    const group = resolveLiveGroupName(p)
    const arr = buckets.get(group)
    if (arr) arr.push(p)
    else buckets.set(group, [p])
  }
  return Array.from(buckets.entries()).map(([name, items]) => ({ name, items }))
})

const visibleContinueWatching = computed(() =>
  continueWatching.value.filter(
    (entry) =>
      entry.mediaType !== 'live' && !livePluginIdSet.value.has(entry.media.pluginId),
  ),
)

const pluginNameById = computed(() => {
  const map = new Map<string, string>()
  for (const p of allPlugins.value) {
    map.set(p.manifest.id, p.manifest.name)
  }
  return map
})

function normalizeShelfItem(item: MediaSummary, pluginId: string): MediaSummary {
  if (item.pluginId === pluginId) return item
  return { ...item, pluginId }
}

const orderedShelves = computed(() => {
  const order = activeHomePluginIds.value
  const allowed = new Set(order)
  return shelves.value
    .filter((s) => allowed.has(s.pluginId) && !livePluginIdSet.value.has(s.pluginId))
    .map((shelf) => ({
      ...shelf,
      sections: shelf.sections
        .map((sec) => ({
          ...sec,
          items: sec.items
            .filter((it) => it.type !== 'live')
            .map((it) => normalizeShelfItem(it, shelf.pluginId)),
        }))
        .filter((sec) => sec.items.length > 0),
    }))
    .slice()
    .sort((a, b) => {
      const ia = order.indexOf(a.pluginId)
      const ib = order.indexOf(b.pluginId)
      return (ia === -1 ? 999 : ia) - (ib === -1 ? 999 : ib)
    })
})

interface HomeCatalogEntry {
  key: string
  pluginId: string
  pluginName: string
  section: HomeSection
  isHidden: boolean
}

function catalogSectionKey(pluginId: string, sectionId: string): string {
  return `${pluginId}::${sectionId}`
}

function buildOrderedCatalogEntries(
  sourceShelves: HomeShelfResult[],
  allowedIds: string[],
  includeHidden: boolean,
): HomeCatalogEntry[] {
  const allowed = new Set(allowedIds)
  const hiddenSet = new Set(uiPreferences.value.home.hiddenSections ?? [])
  const explicitOrder = uiPreferences.value.home.catalogOrder ?? []
  const orderRank = new Map<string, number>()
  explicitOrder.forEach((k, i) => orderRank.set(k, i))
  const pluginRank = new Map<string, number>()
  allowedIds.forEach((pid, i) => pluginRank.set(pid, i))

  const rows: Array<{ entry: HomeCatalogEntry; explicit: number; fallback: number }> = []
  for (const shelf of sourceShelves) {
    if (!allowed.has(shelf.pluginId) || livePluginIdSet.value.has(shelf.pluginId)) continue
    const pRank = pluginRank.get(shelf.pluginId) ?? 9999
    shelf.sections.forEach((sec, secIdx) => {
      const items = sec.items
        .filter((it) => it.type !== 'live')
        .map((it) => normalizeShelfItem(it, shelf.pluginId))
      if (!items.length) return
      const key = catalogSectionKey(shelf.pluginId, sec.id)
      const isHidden = hiddenSet.has(key) || hiddenSet.has(sec.id)
      if (!includeHidden && isHidden) return
      rows.push({
        entry: {
          key,
          pluginId: shelf.pluginId,
          pluginName: shelf.pluginName,
          section: { ...sec, items },
          isHidden,
        },
        explicit: orderRank.get(key) ?? Number.MAX_SAFE_INTEGER,
        fallback: pRank * 1000 + secIdx,
      })
    })
  }

  return rows
    .sort((a, b) => (a.explicit !== b.explicit ? a.explicit - b.explicit : a.fallback - b.fallback))
    .map((r) => r.entry)
}

const orderedCatalogs = computed<HomeCatalogEntry[]>(() =>
  buildOrderedCatalogEntries(shelves.value, activeHomePluginIds.value, false),
)

const allHomeCatalogItems = computed<HomeCatalogEntry[]>(() =>
  buildOrderedCatalogEntries(shelves.value, activeHomePluginIds.value, true),
)

const hiddenCatalogCount = computed(
  () => allHomeCatalogItems.value.filter((c) => c.isHidden).length,
)

const spotlightPool = computed<Array<MediaSummary & { resolvedPluginId: string }>>(() => {
  const heroIds = activeHeroPluginIds.value
  const nonLiveShelves = shelves.value.filter((s) => !livePluginIdSet.value.has(s.pluginId))
  const sourceShelves =
    heroIds.length > 0
      ? nonLiveShelves.filter((s) => heroIds.includes(s.pluginId))
      : orderedShelves.value
  const candidateShelves = sourceShelves.length > 0 ? sourceShelves : nonLiveShelves

  const collected: Array<MediaSummary & { resolvedPluginId: string }> = []
  for (const shelf of candidateShelves) {
    for (const section of shelf.sections) {
      for (const item of section.items) {
        const pid = item.pluginId ?? shelf.pluginId
        if (!item.poster || item.type === 'live' || livePluginIdSet.value.has(pid)) continue
        collected.push({
          ...item,
          resolvedPluginId: pid,
        })
        if (collected.length >= 6) return collected
      }
    }
  }
  if (!collected.length) {
    for (const shelf of candidateShelves) {
      for (const section of shelf.sections) {
        for (const item of section.items) {
          const pid = item.pluginId ?? shelf.pluginId
          if (item.type === 'live' || livePluginIdSet.value.has(pid)) continue
          collected.push({
            ...item,
            resolvedPluginId: pid,
          })
          if (collected.length >= 6) return collected
        }
      }
    }
  }
  return collected
})

const featuredItem = computed(() => {
  if (!spotlightPool.value.length) return null
  const idx = heroIndex.value % spotlightPool.value.length
  return spotlightPool.value[idx]
})

const featuredDetail = computed<MediaDetail | null>(() => {
  const item = featuredItem.value
  if (!item) return null
  return heroDetails.value[`${item.resolvedPluginId}:${item.nativeId}`] ?? null
})

const heroTrailerReady = shallowRef(false)
const showHeroTrailerModal = shallowRef(false)
const trailerProxyBase = useTrailerProxyBase()
const featuredTrailerVideoId = computed(() => {
  return extractYouTubeVideoId(featuredDetail.value?.trailerUrl) ?? ''
})
const featuredTrailerAmbientVideoId = computed(() => {
  if (uiPreferences.value.home.heroAutoPlayTrailer === false || showHeroTrailerModal.value) return ''
  return featuredTrailerVideoId.value
})
const featuredTrailerEmbedUrl = computed(() => {
  const id = featuredTrailerAmbientVideoId.value
  return id ? youtubeAmbientEmbedUrl(id, trailerProxyBase.value) : ''
})
const heroTrailerModalUrl = computed(() => {
  const id = featuredTrailerVideoId.value
  if (!id || !showHeroTrailerModal.value) return ''
  return youtubeAmbientEmbedUrl(id, trailerProxyBase.value, { muted: false, controls: true })
})
watch(featuredTrailerEmbedUrl, () => {
  heroTrailerReady.value = false
  startHeroTimer()
})

function handleHeroTrailerMessage(ev: MessageEvent): void {
  const data = ev.data as { type?: string; videoId?: string; playing?: boolean } | null
  if (!data || data.type !== 'vessel-trailer-state') return
  if (data.videoId && data.videoId === featuredTrailerVideoId.value && data.playing) {
    heroTrailerReady.value = true
  }
}

function onHeroTrailerFrameLoad(): void {
  // For non-Tauri fallback (no local proxy postMessage), reveal smoothly after load
  if (!trailerProxyBase.value) {
    heroTrailerReady.value = true
  }
}

watch(
  () => featuredDetail.value?.backdrop || featuredItem.value?.poster,
  (artUrl) => {
    void extractAdaptiveAccentFromUrl(artUrl)
  },
  { immediate: true },
)

const heroVisibleButtons = computed<string[]>(() => {
  const heroWidget = getScreenWidgets('home').find((w) => w.widgetId === 'core.home.hero')
  const raw = heroWidget?.config?.buttons
  if (Array.isArray(raw) && raw.length) return raw.map(String)
  return ['watch', 'details']
})

function toggleHeroButton(btnKey: string): void {
  const list = getScreenWidgets('home')
  const updated = list.map((w) => {
    if (w.widgetId !== 'core.home.hero') return w
    const current = Array.isArray(w.config?.buttons)
      ? w.config.buttons.map(String)
      : ['watch', 'details']
    const next = current.includes(btnKey)
      ? current.filter((k) => k !== btnKey)
      : [...current, btnKey]
    return {
      ...w,
      config: { ...w.config, buttons: next.length ? next : ['watch'] },
    }
  })
  setScreenWidgets('home', updated)
}

function showHeroButton(btnKey: string): boolean {
  return heroVisibleButtons.value.includes(btnKey)
}

watch(
  featuredItem,
  async (item) => {
    if (!item || !isTauriRuntime()) return
    const key = `${item.resolvedPluginId}:${item.nativeId}`
    if (heroDetails.value[key]) return
    try {
      const det = await vesselApi.getDetailsWithEnrichment(
        item.resolvedPluginId,
        item.nativeId,
        currentLang.value,
      )
      heroDetails.value = { ...heroDetails.value, [key]: det }
      if (det.backdrop) {
        const pre = new Image()
        pre.decoding = 'async'
        pre.src = det.backdrop
      }
    } catch {
      // Non-fatal
    }
  },
  { immediate: true },
)

watch(
  spotlightPool,
  (pool) => {
    for (const item of pool) {
      if (item.poster) {
        const pre = new Image()
        pre.decoding = 'async'
        pre.src = item.poster
      }
    }
  },
  { immediate: true },
)

function stepHero(delta: -1 | 1): void {
  const len = spotlightPool.value.length
  if (len <= 1) return
  heroIndex.value = (heroIndex.value + delta + len) % len
  startHeroTimer()
}

watch(homeStreamShelves, (next) => {
  if (!activeHomeRequestId.value) return
  const allowed = new Set([...activeHomePluginIds.value, ...activeHeroPluginIds.value])
  const merged = new Map<string, HomeShelfResult>()
  for (const s of shelves.value) {
    if (allowed.has(s.pluginId)) merged.set(s.pluginId, s)
  }
  for (const s of next) {
    if (allowed.has(s.pluginId)) merged.set(s.pluginId, s)
  }
  shelves.value = Array.from(merged.values())
  if (shelves.value.some((s) => s.sections.length > 0)) {
    loading.value = false
  }
})

watch(isLoadingHome, (busy) => {
  if (!busy && activeHomeRequestId.value) {
    loading.value = false
    if (pendingFilterKey.value) {
      cachedFilterKey.value = pendingFilterKey.value
    }
    hasLoadedOnce.value = true
  }
})

async function loadOfflineDownloads(): Promise<void> {
  if (!isTauriRuntime()) return
  try {
    const all = await vesselApi.listDownloads()
    offlineDownloads.value = all.filter((d) => d.status === 'completed')
  } catch {
    // Non-fatal
  }
}

async function playOfflineDownload(dl: StoredDownload, startPositionMs?: number): Promise<void> {
  if (dl.status !== 'completed' || launchingDownloadId.value) return
  launchingDownloadId.value = dl.id
  try {
    const bundle = await vesselApi.prepareLocalDownloadPlayback(dl.id)
    const isMovie = dl.season === undefined && dl.episode === undefined
    const epSeason = dl.season ?? 0
    const epEpisode = dl.episode ?? 0
    const epObj: Episode = {
      streamId: dl.id,
      season: epSeason,
      episode: epEpisode,
      title: isMovie ? dl.title : dl.streamLabel || `${dl.title} S${epSeason}·E${epEpisode}`,
      tags: ['offline'],
    }
    const detailStub: MediaDetail = {
      nativeId: dl.nativeId,
      pluginId: dl.pluginId,
      type: isMovie ? 'movie' : 'series',
      isAnime: false,
      title: dl.title,
      genres: [],
      externalIds: {},
      episodes: [epObj],
    }
    setSession({
      pluginId: dl.pluginId,
      nativeId: dl.nativeId,
      detail: detailStub,
      episode: epObj,
      streams: [
        {
          label: dl.streamLabel || t('downloads.stream_default'),
          url: bundle.url,
          kind: bundle.kind,
          headers: {},
          flags: [],
          subtitles: bundle.subtitles,
          needsExtractor: false,
          isDefault: true,
        },
      ],
      subtitles: bundle.subtitles,
      activeStreamIndex: 0,
      startPositionMs: startPositionMs && startPositionMs > 0 ? startPositionMs : undefined,
    })
    await router.push({
      name: 'player',
      params: { pluginId: dl.pluginId, nativeId: dl.nativeId },
      query: { streamId: dl.id },
    })
  } catch (err) {
    pushToast('error', String(err))
  } finally {
    launchingDownloadId.value = ''
  }
}

function findProgressForOfflineDownload(dl: StoredDownload): ContinueWatchingEntry | undefined {
  const byStreamId = continueWatching.value.find((e) => e.streamId === dl.id)
  if (byStreamId) return byStreamId
  const sameMedia = continueWatching.value.filter(
    (e) => e.media.pluginId === dl.pluginId && e.media.nativeId === dl.nativeId,
  )
  if (!sameMedia.length) return undefined
  if (dl.season === undefined && dl.episode === undefined) return sameMedia[0]
  return sameMedia.find((e) => e.season === dl.season && e.episode === dl.episode)
}

function offlineDownloadPercent(dl: StoredDownload): number {
  const prog = findProgressForOfflineDownload(dl)
  if (!prog || prog.durationMs <= 0) return 0
  return Math.min(100, Math.max(0, Math.round((prog.positionMs / prog.durationMs) * 100)))
}

function handleOfflineDownloadClick(dl: StoredDownload): void {
  const prog = findProgressForOfflineDownload(dl)
  const startMs = prog && !prog.completed && prog.positionMs > 0 ? prog.positionMs : 0
  void playOfflineDownload(dl, startMs)
}

function findMatchingOfflineDownload(entry: ContinueWatchingEntry): StoredDownload | undefined {
  const byStreamId = offlineDownloads.value.find((dl) => dl.id === entry.streamId)
  if (byStreamId) return byStreamId
  const sameMedia = offlineDownloads.value.filter(
    (dl) => dl.pluginId === entry.media.pluginId && dl.nativeId === entry.media.nativeId,
  )
  if (!sameMedia.length) return undefined
  if (entry.mediaType === 'movie') return sameMedia[0]
  return sameMedia.find((dl) => dl.season === entry.season && dl.episode === entry.episode)
}

function handleOfflineCwClick(entry: ContinueWatchingEntry): void {
  const match = findMatchingOfflineDownload(entry)
  if (match) {
    void playOfflineDownload(match, entry.completed ? 0 : entry.positionMs)
  } else {
    pushToast('info', t('home.offline_not_downloaded'))
  }
}

function handleNetworkOffline(): void {
  isOffline.value = true
  void loadOfflineDownloads()
}

function handleNetworkOnline(): void {
  isOffline.value = false
  void loadHome(true)
}

function retryOfflineHome(): void {
  isOffline.value = typeof navigator !== 'undefined' ? !navigator.onLine : false
  if (!isOffline.value) {
    void loadHome(true)
  } else {
    void loadHome(false)
  }
}

async function loadHome(forceRefresh = false): Promise<void> {
  if (!isTauriRuntime()) return
  if (!preferencesLoaded.value) {
    await loadPreferences()
  }
  try {
    allPlugins.value = await vesselApi.listPlugins()
  } catch {
    // Non-fatal
  }

  const targetIds = Array.from(new Set([...activeHomePluginIds.value, ...activeHeroPluginIds.value]))
  const targetSet = new Set(targetIds)
  const targetKey = `${activeHomePluginIds.value.slice().sort().join(',')}|${activeHeroPluginIds.value.slice().sort().join(',')}`

  // Always silently refresh Continue Watching, downloads & library status so Home return feels instant and accurate
  void refreshLibraryState()
  const downloadsPromise = loadOfflineDownloads()
  const cwPromise = vesselApi
    .listContinueWatching(uiPreferences.value.home.continueWatchingLimit || 12)
    .then((cw) => {
      continueWatching.value = cw
    })
    .catch((err) => {
      console.warn('Continue Watching failed:', err)
    })

  if (typeof navigator !== 'undefined' && !navigator.onLine) {
    isOffline.value = true
  }
  if (isOffline.value) {
    loading.value = false
    await Promise.all([cwPromise, downloadsPromise])
    return
  }

  if (!forceRefresh && hasLoadedOnce.value && cachedFilterKey.value === targetKey) {
    await cwPromise
    return
  }

  if (targetIds.length === 0) {
    shelves.value = []
    cachedFilterKey.value = targetKey
    hasLoadedOnce.value = true
    loading.value = false
    await cwPromise
    return
  }

  // Prune deselected plugins immediately without blanking already-loaded catalogs
  shelves.value = shelves.value.filter((s) => targetSet.has(s.pluginId))

  if (!forceRefresh && shelves.value.length === 0) {
    try {
      const cached = await vesselApi.getCachedHomeFeeds(targetIds)
      if (cached.length > 0) {
        shelves.value = cached.map((c) => ({
          pluginId: c.pluginId,
          pluginName: c.pluginName,
          sections: c.sections,
        }))
        homeStreamShelves.value = shelves.value.slice()
      }
    } catch {
      // Non-fatal
    }
  }

  const existingIds = new Set(
    shelves.value.filter((s) => s.sections.length > 0).map((s) => s.pluginId),
  )
  const idsToFetch = forceRefresh
    ? targetIds
    : !hasLoadedOnce.value
      ? targetIds
      : targetIds.filter((id) => !existingIds.has(id))

  if (idsToFetch.length === 0) {
    cachedFilterKey.value = targetKey
    hasLoadedOnce.value = true
    loading.value = false
    await cwPromise
    return
  }

  loading.value = shelves.value.length === 0
  pendingFilterKey.value = targetKey
  try {
    await startListening()
    if (forceRefresh) {
      await vesselApi.clearRuntimeCaches().catch(() => {})
    }
    await Promise.all([
      startHomeFeedsStream(idsToFetch, { resetExisting: forceRefresh }),
      cwPromise,
    ])
    if (forceRefresh) {
      heroIndex.value = 0
    }
  } catch (err) {
    const msg = String(err)
    if (
      /VesselNetworkError|Failed to fetch|network|dns|connect|timed out|offline/i.test(msg) &&
      shelves.value.every((s) => s.sections.length === 0)
    ) {
      isOffline.value = true
      await loadOfflineDownloads()
    } else {
      pushToast('error', msg)
    }
    loading.value = false
  }
}

watch(isLoadingHome, (busy, wasBusy) => {
  if (wasBusy && !busy && !isOffline.value) {
    const streamed = homeStreamShelves.value
    const hasAnyContent = shelves.value.some((s) => s.sections.length > 0)
    const allFailedNetwork =
      streamed.length > 0 &&
      streamed.every(
        (s) =>
          s.sections.length === 0 &&
          typeof s.error === 'string' &&
          /VesselNetworkError|network|dns|connect|timed out|fetch|socket/i.test(s.error),
      )
    if (!hasAnyContent && allFailedNetwork) {
      isOffline.value = true
      void loadOfflineDownloads()
    }
  }
})

function isHomeSelected(pluginId: string): boolean {
  return activeHomePluginIds.value.includes(pluginId)
}

function isHeroSelected(pluginId: string): boolean {
  return activeHeroPluginIds.value.includes(pluginId)
}

async function toggleHomePlugin(pluginId: string): Promise<void> {
  const next = activeHomePluginIds.value.slice()
  const idx = next.indexOf(pluginId)
  if (idx >= 0) next.splice(idx, 1)
  else next.push(pluginId)
  uiPreferences.value.home.selectedPlugins = next
  await savePreferences(uiPreferences.value)
  void loadHome(false)
}

async function toggleHeroPlugin(pluginId: string): Promise<void> {
  const next = activeHeroPluginIds.value.slice()
  const idx = next.indexOf(pluginId)
  if (idx >= 0) next.splice(idx, 1)
  else next.push(pluginId)
  uiPreferences.value.home.heroPlugins = next.length > 0 ? next : null
  heroIndex.value = 0
  await savePreferences(uiPreferences.value)
  void loadHome(false)
}

async function clearHeroPlugins(): Promise<void> {
  uiPreferences.value.home.heroPlugins = null
  heroIndex.value = 0
  await savePreferences(uiPreferences.value)
  void loadHome(false)
}

async function setHeroBannerMode(mode: HeroBannerMode): Promise<void> {
  uiPreferences.value.home.heroBanner = mode
  await savePreferences(uiPreferences.value)
}

function moveCatalogItem(key: string, delta: -1 | 1): void {
  const keys = allHomeCatalogItems.value.map((c) => c.key)
  const curIdx = keys.indexOf(key)
  const targetIdx = curIdx + delta
  if (curIdx < 0 || targetIdx < 0 || targetIdx >= keys.length) return
  const [moved] = keys.splice(curIdx, 1)
  if (!moved) return
  keys.splice(targetIdx, 0, moved)
  uiPreferences.value.home.catalogOrder = keys
  void savePreferences(uiPreferences.value)
}

async function toggleCatalogHidden(entry: HomeCatalogEntry): Promise<void> {
  const cur = new Set(uiPreferences.value.home.hiddenSections ?? [])
  if (cur.has(entry.key) || cur.has(entry.section.id)) {
    cur.delete(entry.key)
    cur.delete(entry.section.id)
  } else {
    cur.add(entry.key)
  }
  uiPreferences.value.home.hiddenSections = Array.from(cur)
  await savePreferences(uiPreferences.value)
}

async function restoreHiddenCatalogs(): Promise<void> {
  uiPreferences.value.home.hiddenSections = []
  await savePreferences(uiPreferences.value)
}

async function setHomeSectionViewMode(mode: 'rail' | 'grid' | 'compact_list'): Promise<void> {
  uiPreferences.value.home.sectionViewMode = mode
  await savePreferences(uiPreferences.value)
}

async function toggleHeroTrailer(): Promise<void> {
  uiPreferences.value.home.heroAutoPlayTrailer = !uiPreferences.value.home.heroAutoPlayTrailer
  await savePreferences(uiPreferences.value)
}

function progressPercent(entry: ContinueWatchingEntry): number {
  if (!entry.positionMs || entry.positionMs <= 0) return 0
  if (!entry.durationMs || entry.durationMs <= 0) return 15
  return Math.min(100, Math.max(4, Math.round((entry.positionMs / entry.durationMs) * 100)))
}

function formatRemaining(entry: ContinueWatchingEntry): string {
  if (!entry.positionMs || entry.positionMs <= 0) return t('home.up_next')
  if (!entry.durationMs || entry.durationMs <= entry.positionMs) return t('details.resume')
  const remSec = Math.max(0, Math.floor((entry.durationMs - entry.positionMs) / 1000))
  const mins = Math.floor(remSec / 60)
  if (mins >= 60) {
    const hrs = Math.floor(mins / 60)
    return `${hrs}h ${mins % 60}m left`
  }
  if (mins >= 1) return `${mins}m left`
  return `${remSec}s left`
}

async function resumeContinueWatching(entry: ContinueWatchingEntry): Promise<void> {
  const key = `${entry.media.pluginId}:${entry.media.nativeId}`
  if (resumingKey.value) return
  resumingKey.value = key
  try {
    const [detail, streamRes] = await Promise.all([
      vesselApi.getDetailsWithEnrichment(entry.media.pluginId, entry.media.nativeId, currentLang.value),
      vesselApi.getStreams(entry.media.pluginId, entry.streamId),
    ])
    const ep =
      detail.episodes.find((item) => item.streamId === entry.streamId) ??
      detail.episodes.find((item) => item.season === entry.season && item.episode === entry.episode) ??
      detail.episodes[0]

    const playableIdx = streamRes.streams.findIndex((s) => !s.needsExtractor && s.kind !== 'embed')
    if (!ep || playableIdx < 0) {
      if (streamRes.streams.length > 0 && playableIdx < 0) {
        pushToast('info', t('details.select_stream'))
      }
      openDetails(entry.media.pluginId, entry.media.nativeId)
      return
    }

    setSession({
      pluginId: entry.media.pluginId,
      nativeId: entry.media.nativeId,
      detail,
      episode: ep,
      streams: streamRes.streams,
      subtitles: streamRes.subtitles,
      skipSegments: streamRes.skipSegments,
      activeStreamIndex: playableIdx,
      startPositionMs: entry.positionMs > 2000 ? entry.positionMs : undefined,
    })

    await router.push({
      name: 'player',
      params: {
        pluginId: entry.media.pluginId,
        nativeId: entry.media.nativeId,
      },
      query: {
        streamId: ep.streamId,
        streamIndex: String(playableIdx),
      },
    })
  } catch (err) {
    pushToast('warn', String(err))
    openDetails(entry.media.pluginId, entry.media.nativeId)
  } finally {
    resumingKey.value = null
  }
}

async function launchHeroStream(
  modalState: NonNullable<typeof heroSourceModal.value>,
  streamIndex: number,
): Promise<void> {
  const { pluginId, nativeId, detail, episode, streams, subtitles, skipSegments, startPositionMs } = modalState
  heroSourceModal.value = null
  setSession({
    pluginId,
    nativeId,
    detail,
    episode,
    streams,
    subtitles,
    skipSegments,
    activeStreamIndex: streamIndex,
    startPositionMs,
  })
  await router.push({
    name: 'player',
    params: { pluginId, nativeId },
    query: { streamId: episode.streamId, streamIndex: String(streamIndex) },
  })
}

async function watchHeroFeatured(pluginId: string, nativeId: string): Promise<void> {
  const key = `hero:${pluginId}:${nativeId}`
  if (resumingKey.value) return
  resumingKey.value = key
  try {
    const cachedDetail = heroDetails.value[`${pluginId}:${nativeId}`]
    const [detail, progRows] = await Promise.all([
      cachedDetail ? Promise.resolve(cachedDetail) : vesselApi.getDetailsWithEnrichment(pluginId, nativeId, currentLang.value),
      vesselApi.listMediaWatchProgress(pluginId, nativeId).catch(() => []),
    ])
    const cw = continueWatching.value.find(
      (c) => c.media.pluginId === pluginId && c.media.nativeId === nativeId,
    )
    const activeProg = progRows
      .filter((p) => !p.completed)
      .sort((a, b) => b.lastWatchedAt.localeCompare(a.lastWatchedAt))[0]
    const ep =
      (cw && detail.episodes.find((e) => e.streamId === cw.streamId)) ??
      (activeProg && detail.episodes.find((e) => e.streamId === activeProg.streamId)) ??
      detail.episodes[0] ??
      (detail.type === 'movie'
        ? {
            streamId: detail.nativeId,
            season: 1,
            episode: 1,
            title: detail.title,
            tags: [],
          }
        : null)

    if (!ep) {
      pushToast('warn', t('details.no_episodes'))
      return
    }
    const streamRes = await vesselApi.getStreamsWithLinked({
      pluginId,
      nativeId,
      episodeId: ep.streamId,
      season: ep.season,
      episode: ep.episode,
      absoluteEpisode: ep.absoluteEpisode,
      isMovie: detail.type === 'movie',
    })
    if (!streamRes.streams.length) {
      pushToast('warn', t('details.no_streams'))
      return
    }
    const startPos =
      cw && !cw.completed && cw.streamId === ep.streamId
        ? cw.positionMs
        : activeProg && activeProg.streamId === ep.streamId
          ? activeProg.positionMs
          : 0

    const playableDefaultIdx = streamRes.streams.findIndex(
      (s) => s.isDefault && !s.needsExtractor && s.kind !== 'embed',
    )
    const firstPlayableIdx = streamRes.streams.findIndex(
      (s) => !s.needsExtractor && s.kind !== 'embed',
    )
    const bestIdx = playableDefaultIdx >= 0 ? playableDefaultIdx : firstPlayableIdx

    const modalData = {
      pluginId,
      nativeId,
      detail,
      episode: ep,
      streams: streamRes.streams,
      subtitles: streamRes.subtitles,
      skipSegments: streamRes.skipSegments,
      startPositionMs: startPos > 2000 ? startPos : undefined,
    }

    const askAlways =
      uiPreferences.value.playback.clickBehavior === 'always_ask_source' &&
      streamRes.streams.length > 1
    if (askAlways || bestIdx < 0) {
      heroSourceModal.value = modalData
      return
    }

    await launchHeroStream(modalData, bestIdx)
  } catch (err) {
    pushToast('warn', String(err))
  } finally {
    resumingKey.value = null
  }
}

async function openCwEditor(entry: ContinueWatchingEntry): Promise<void> {
  editingCwEntry.value = entry
}

function formatCwEpisodeLine(entry: ContinueWatchingEntry): string {
  const prefix = `S${entry.season} · E${entry.episode}`
  const rawEp = entry.episodeTitle?.trim()
  if (!rawEp) return prefix
  // Strip redundant show-title prefix if the plugin included it in episode title
  const normShow = entry.title.trim().toLowerCase()
  let cleaned = rawEp
  if (normShow && rawEp.toLowerCase().startsWith(normShow)) {
    cleaned = rawEp.slice(entry.title.trim().length).replace(/^[\s:\-–—·]+/, '').trim()
  }
  if (!cleaned || cleaned.toLowerCase() === normShow) return prefix
  const full = `${prefix} · ${cleaned}`
  return full.length > 38 ? `${full.slice(0, 35).trimEnd()}...` : full
}

function openCwContextMenuAt(entry: ContinueWatchingEntry, clientX: number, clientY: number): void {
  const menuW = 210
  const menuH = 178
  const x = Math.max(8, Math.min(clientX, window.innerWidth - menuW - 10))
  const y = Math.max(8, Math.min(clientY, window.innerHeight - menuH - 10))
  cwContextMenu.value = { entry, x, y }
}

function openCwContextMenu(entry: ContinueWatchingEntry, ev: MouseEvent): void {
  openCwContextMenuAt(entry, ev.clientX, ev.clientY)
}

function startCwPointerPress(entry: ContinueWatchingEntry, ev: PointerEvent): void {
  if (ev.button !== 0) return
  cancelCwLongPress()
  cwLongPressFired = false
  cwPressStartX = ev.clientX
  cwPressStartY = ev.clientY
  cwLongPressTimer = window.setTimeout(() => {
    cwLongPressFired = true
    openCwContextMenuAt(entry, ev.clientX, ev.clientY)
  }, 520)
}

function moveCwPointerPress(ev: PointerEvent): void {
  if (cwLongPressTimer === null) return
  if (Math.abs(ev.clientX - cwPressStartX) > 10 || Math.abs(ev.clientY - cwPressStartY) > 10) {
    cancelCwLongPress()
  }
}

function cancelCwLongPress(): void {
  if (cwLongPressTimer !== null) {
    window.clearTimeout(cwLongPressTimer)
    cwLongPressTimer = null
  }
}

function handleCwCardClick(entry: ContinueWatchingEntry): void {
  if (cwLongPressFired) {
    cwLongPressFired = false
    return
  }
  if (cwContextMenu.value) {
    cwContextMenu.value = null
    return
  }
  void resumeContinueWatching(entry)
}

function closeCwContextOnDoc(ev: PointerEvent | KeyboardEvent): void {
  if (ev instanceof KeyboardEvent) {
    if (ev.key === 'Escape') cwContextMenu.value = null
    return
  }
  if (!cwContextMenu.value) return
  const target = ev.target as HTMLElement | null
  if (!target?.closest('.cw-context-menu')) {
    cwContextMenu.value = null
  }
}

async function dismissContinueWatching(entry: ContinueWatchingEntry): Promise<void> {
  try {
    await vesselApi.deleteWatchProgress(entry.media.pluginId, entry.media.nativeId)
    continueWatching.value = continueWatching.value.filter(
      (item) =>
        !(
          item.media.pluginId === entry.media.pluginId &&
          item.media.nativeId === entry.media.nativeId
        ),
    )
  } catch (err) {
    pushToast('error', String(err))
  }
}

function openDetails(pluginId: string, nativeId: string): void {
  if (isLiveMediaIdentifier(undefined, pluginId, nativeId, nativeId, allPlugins.value.find((p) => p.manifest.id === pluginId))) {
    void watchHeroFeatured(pluginId, nativeId)
    return
  }
  void router.push({ name: 'details', params: { pluginId, nativeId } })
}

function scrollRail(railId: string, dir: -1 | 1): void {
  const el = document.getElementById(railId)
  if (el) {
    el.scrollBy({ left: dir * 640, behavior: 'smooth' })
  }
}

function startHeroTimer(): void {
  if (heroAutoTimer !== null) window.clearInterval(heroAutoTimer)
  const intervalMs = featuredTrailerEmbedUrl.value ? 15000 : 7000
  heroAutoTimer = window.setInterval(() => {
    if (spotlightPool.value.length > 1 && !heroSourceModal.value) {
      heroIndex.value = (heroIndex.value + 1) % spotlightPool.value.length
    }
  }, intervalMs)
}

onMounted(() => {
  void loadTrailerProxyBase()
  void loadHome(false)
  startHeroTimer()
  window.addEventListener('message', handleHeroTrailerMessage)
  window.addEventListener('pointerdown', closeCwContextOnDoc)
  window.addEventListener('keydown', closeCwContextOnDoc)
  window.addEventListener('online', handleNetworkOnline)
  window.addEventListener('offline', handleNetworkOffline)
})

onActivated(() => {
  isOffline.value = typeof navigator !== 'undefined' ? !navigator.onLine : false
  void loadTrailerProxyBase()
  void loadHome(false)
  startHeroTimer()
})

onDeactivated(() => {
  cancelCwLongPress()
  cwContextMenu.value = null
  if (heroAutoTimer !== null) {
    window.clearInterval(heroAutoTimer)
    heroAutoTimer = null
  }
})

onUnmounted(() => {
  cancelCwLongPress()
  window.removeEventListener('message', handleHeroTrailerMessage)
  window.removeEventListener('pointerdown', closeCwContextOnDoc)
  window.removeEventListener('keydown', closeCwContextOnDoc)
  window.removeEventListener('online', handleNetworkOnline)
  window.removeEventListener('offline', handleNetworkOffline)
  if (heroAutoTimer !== null) window.clearInterval(heroAutoTimer)
})
</script>

<template>
  <section class="nuvio-home">
    <div v-if="isOffline" class="offline-home-shell">
      <div v-if="!visibleContinueWatching.length && !offlineDownloads.length" class="offline-empty-state">
        <div class="offline-logo-wrap">
          <VesselLogo :size="76" />
        </div>
        <h1 class="offline-empty-title">{{ t('home.offline_title') }}</h1>
        <p class="v-muted offline-empty-desc">{{ t('home.offline_desc') }}</p>
        <button type="button" class="v-btn v-btn-primary" @click="retryOfflineHome">
          <RefreshCw :size="15" aria-hidden="true" />
          <span>{{ t('common.refresh') }}</span>
        </button>
      </div>

      <div v-else class="home-rails-body offline-rails-body">
        <div class="offline-banner">
          <div class="offline-banner-copy">
            <WifiOff :size="16" aria-hidden="true" />
            <strong>{{ t('home.offline_mode') }}</strong>
          </div>
          <button type="button" class="v-btn v-btn-sm" @click="retryOfflineHome">
            <RefreshCw :size="13" aria-hidden="true" />
            <span>{{ t('common.refresh') }}</span>
          </button>
        </div>

        <section v-if="visibleContinueWatching.length" class="nuvio-rail continue-rail">
          <div class="rail-head">
            <div class="rail-title-wrap">
              <h2 class="rail-title">{{ t('home.continue_watching') }}</h2>
              <span class="rail-source v-muted">{{ visibleContinueWatching.length }} {{ t('home.active_count') }}</span>
            </div>
          </div>
          <div id="rail-offline-cw" class="rail-track">
            <article
              v-for="entry in visibleContinueWatching"
              :key="`off-cw-${entry.media.pluginId}:${entry.media.nativeId}`"
              class="cw-card"
              :class="[
                `cw-layout-${uiPreferences.continueWatchingStyle?.layout || 'landscape_backdrop'}`,
                `cw-size-${uiPreferences.continueWatchingStyle?.cardSize || 'medium'}`,
                `cw-prog-${uiPreferences.continueWatchingStyle?.progressStyle || 'thin_line'}`,
              ]"
              @click="handleOfflineCwClick(entry)"
            >
              <div class="cw-thumb">
                <img
                  v-if="entry.backdrop ?? entry.poster"
                  :src="entry.backdrop ?? entry.poster"
                  :alt="entry.title"
                  loading="lazy"
                  class="cw-img"
                />
                <div v-else class="cw-fallback">{{ entry.title.slice(0, 2).toUpperCase() }}</div>
                <span v-if="uiPreferences.continueWatchingStyle?.showRemainingTime !== false" class="cw-remaining">{{ formatRemaining(entry) }}</span>
                <div
                  v-if="entry.positionMs > 0"
                  class="cw-progress-track"
                  :class="{ 'is-thick': uiPreferences.continueWatchingStyle?.progressStyle === 'thick_bar' }"
                >
                  <div class="cw-progress-fill" :style="{ width: `${progressPercent(entry)}%` }" />
                </div>
              </div>
              <div class="cw-meta">
                <div class="cw-title" :title="entry.title">{{ entry.title }}</div>
                <div v-if="entry.mediaType !== 'movie'" class="cw-sub" :title="entry.episodeTitle">
                  {{ formatCwEpisodeLine(entry) }}
                </div>
              </div>
            </article>
          </div>
        </section>

        <section v-if="offlineDownloads.length" class="nuvio-rail offline-downloads-rail">
          <div class="rail-head">
            <div class="rail-title-wrap">
              <h2 class="rail-title">{{ t('downloads.title') }}</h2>
              <span class="rail-source v-muted">{{ offlineDownloads.length }}</span>
            </div>
          </div>
          <div class="offline-downloads-grid">
            <button
              v-for="dl in offlineDownloads"
              :key="dl.id"
              type="button"
              class="v-card offline-dl-card"
              :disabled="launchingDownloadId === dl.id"
              @click="handleOfflineDownloadClick(dl)"
            >
              <div class="offline-dl-icon">
                <Play v-if="launchingDownloadId !== dl.id" :size="18" fill="currentColor" aria-hidden="true" />
                <RefreshCw v-else :size="16" class="spin" aria-hidden="true" />
              </div>
              <div class="offline-dl-copy">
                <strong class="offline-dl-title">{{ dl.title }}</strong>
                <span class="v-muted offline-dl-sub">
                  {{ dl.season != null && dl.episode != null ? `S${dl.season} · E${dl.episode}` : (dl.streamLabel || t('downloads.play_offline')) }}
                  <template v-if="offlineDownloadPercent(dl) > 0"> · {{ offlineDownloadPercent(dl) }}%</template>
                </span>
                <div v-if="offlineDownloadPercent(dl) > 0" class="offline-dl-progress">
                  <div class="offline-dl-progress-fill" :style="{ width: `${offlineDownloadPercent(dl)}%` }" />
                </div>
              </div>
              <Download :size="15" class="v-muted" aria-hidden="true" />
            </button>
          </div>
        </section>
      </div>
    </div>

    <BentoGridHost v-else screen="home">
      <template #['core.home.hero']>
        <!-- Full-bleed Netflix-style Cinema Spotlight Hero with Ken Burns Zoom & Crossfade -->
        <div
          v-if="uiPreferences.home.heroBanner === 'hidden' && homeEligiblePlugins.length"
          class="home-hidden-hero-bar"
        >
          <button
            type="button"
            class="v-btn v-btn-sm"
            :class="{ 'v-btn-accent': studioEditMode }"
            @click="studioEditMode = !studioEditMode"
          >
            <Pencil :size="14" aria-hidden="true" />
            {{ t('studio.short_label') }}
          </button>
          <button
            type="button"
            class="v-btn v-btn-icon v-btn-sm"
            :aria-label="t('common.refresh')"
            :disabled="loading"
            @click="loadHome(true)"
          >
            <RefreshCw :size="14" :class="{ spin: loading }" aria-hidden="true" />
          </button>
        </div>

        <header
          v-if="uiPreferences.home.heroBanner !== 'hidden'"
          class="nuvio-hero"
          :class="{
            'is-compact': uiPreferences.home.heroBanner === 'compact',
            'is-reduced-motion': uiPreferences.shell.reducedMotion,
          }"
        >
          <div class="hero-top-actions">
            <button
              type="button"
              class="v-btn v-btn-sm hero-top-btn"
              :class="{ 'v-btn-accent': studioEditMode }"
              @click="studioEditMode = !studioEditMode"
            >
              <Pencil :size="14" aria-hidden="true" />
              {{ t('studio.short_label') }}
            </button>
            <button
              type="button"
              class="v-btn v-btn-icon v-btn-sm hero-top-btn"
              :aria-label="t('common.refresh')"
              :disabled="loading"
              @click="loadHome(true)"
            >
              <RefreshCw :size="14" :class="{ spin: loading }" aria-hidden="true" />
            </button>
          </div>

      <div class="hero-stage-stack">
        <Transition name="hero-crossfade">
          <div
            v-if="featuredItem"
            :key="`${featuredItem.resolvedPluginId}:${featuredItem.nativeId}`"
            class="hero-stage"
          >
              <img
                v-if="featuredDetail?.backdrop || featuredItem.poster"
                :src="featuredDetail?.backdrop || featuredItem.poster"
                :alt="featuredItem.title"
                width="1440"
                height="680"
                fetchpriority="high"
                decoding="async"
                class="hero-art"
              />
            <div class="hero-vignette" aria-hidden="true" />

            <div class="hero-content">
              <div class="hero-meta-line">
                <span class="type-pill">
                  <Sparkles :size="11" aria-hidden="true" />
                  {{ featuredItem.isAnime ? 'ANIME' : featuredItem.type.toUpperCase() }}
                </span>
                <span v-if="featuredDetail?.year ?? featuredItem.year">{{ featuredDetail?.year ?? featuredItem.year }}</span>
                <span v-if="(featuredDetail?.rating ?? featuredItem.rating) !== undefined" class="hero-rating">
                  <Star :size="13" fill="currentColor" aria-hidden="true" />
                  {{ (featuredDetail?.rating ?? featuredItem.rating)!.toFixed(1) }}
                </span>
                <span class="source-tag">{{ pluginNameById.get(featuredItem.resolvedPluginId) ?? featuredItem.resolvedPluginId }}</span>
              </div>

              <h1 class="hero-title">{{ featuredItem.title }}</h1>
              <p class="hero-sub">
                {{
                  featuredDetail?.genres?.length
                    ? featuredDetail.genres.slice(0, 3).join(' • ')
                    : (featuredDetail?.synopsis || t('home.hero_subtitle'))
                }}
              </p>

              <div class="hero-actions">
                <button
                  v-if="showHeroButton('watch')"
                  type="button"
                  class="v-btn v-btn-primary"
                  :disabled="resumingKey === `hero:${featuredItem.resolvedPluginId}:${featuredItem.nativeId}`"
                  @click="watchHeroFeatured(featuredItem.resolvedPluginId, featuredItem.nativeId)"
                >
                  <RefreshCw
                    v-if="resumingKey === `hero:${featuredItem.resolvedPluginId}:${featuredItem.nativeId}`"
                    :size="16"
                    class="spin"
                    aria-hidden="true"
                  />
                  <Play v-else :size="16" fill="currentColor" aria-hidden="true" />
                  {{ t('home.watch_now') }}
                </button>
                <button
                  v-if="showHeroButton('details')"
                  type="button"
                  class="v-btn"
                  @click="openDetails(featuredItem.resolvedPluginId, featuredItem.nativeId)"
                >
                  <Info :size="16" aria-hidden="true" /> {{ t('home.more_info') }}
                </button>
                <button
                  v-if="showHeroButton('trailer') && featuredTrailerVideoId"
                  type="button"
                  class="v-btn"
                  @click="showHeroTrailerModal = true"
                >
                  <Play :size="16" aria-hidden="true" /> Fragman
                </button>
                <template v-if="studioEditMode">
                  <button
                    v-for="bKey in ['watch', 'details', 'trailer']"
                    :key="`hero-cfg-${bKey}`"
                    type="button"
                    class="v-btn v-btn-sm"
                    :class="{ 'v-btn-accent': showHeroButton(bKey) }"
                    @click="toggleHeroButton(bKey)"
                  >
                    {{ showHeroButton(bKey) ? '✓' : '+' }} {{ bKey === 'watch' ? t('home.watch_now') : bKey === 'details' ? t('home.details') : t('details.trailer') }}
                  </button>
                </template>
              </div>
            </div>
          </div>

          <div v-else-if="loading" key="loading-hero" class="hero-stage">
            <div class="hero-vignette" aria-hidden="true" />
            <div class="hero-content">
              <div class="hero-meta-line">
                <span class="v-skeleton hero-sk-pill" />
                <span class="v-skeleton hero-sk-tag" />
              </div>
              <div class="v-skeleton hero-sk-title" />
              <div class="v-skeleton hero-sk-sub" />
              <div class="hero-actions">
                <span class="v-skeleton hero-sk-btn" />
                <span class="v-skeleton hero-sk-btn secondary" />
              </div>
            </div>
          </div>

          <div v-else key="empty-hero" class="hero-stage">
            <div class="hero-vignette" aria-hidden="true" />
            <div class="hero-content">
              <h1 class="hero-title">{{ t('home.hero_title') }}</h1>
              <p class="hero-sub">{{ t('home.hero_subtitle') }}</p>
              <div class="hero-actions">
                <RouterLink to="/extensions" class="v-btn v-btn-primary">
                  {{ t('nav.extensions') }}
                </RouterLink>
              </div>
            </div>
          </div>
        </Transition>
      </div>

      <div v-if="spotlightPool.length > 1" class="hero-controls-row">
        <div class="hero-indicators">
          <button
            v-for="(item, idx) in spotlightPool"
            :key="`${item.resolvedPluginId}:${item.nativeId}`"
            type="button"
            class="indicator-bar"
            :class="{ 'is-active': idx === heroIndex }"
            :aria-label="`Spotlight ${item.title}`"
            @click="heroIndex = idx; startHeroTimer()"
          />
        </div>
        <div class="hero-step-arrows">
          <button
            type="button"
            class="v-btn v-btn-icon v-btn-sm"
            aria-label="Previous featured item"
            @click="stepHero(-1)"
          >
            <ChevronLeft :size="15" aria-hidden="true" />
          </button>
          <button
            type="button"
            class="v-btn v-btn-icon v-btn-sm"
            aria-label="Next featured item"
            @click="stepHero(1)"
          >
            <ChevronRight :size="15" aria-hidden="true" />
          </button>
        </div>
      </div>
    </header>
        <div v-if="studioEditMode" class="v-card studio-inline-panel" style="margin: 0.65rem 2.5rem 0">
          <div class="studio-inline-row">
            <strong>Hero Stüdyo Ayarları</strong>
            <div class="studio-inline-chips">
              <button
                v-for="modeOpt in (['full', 'compact', 'hidden'] as const)"
                :key="`hero-m-${modeOpt}`"
                type="button"
                class="v-btn v-btn-sm"
                :class="{ 'v-btn-accent': uiPreferences.home.heroBanner === modeOpt }"
                @click="setHeroBannerMode(modeOpt)"
              >
                {{ t(`settings.hero_${modeOpt}`) }}
              </button>
              <button
                type="button"
                class="v-btn v-btn-sm"
                :class="{ 'v-btn-accent': uiPreferences.home.heroAutoPlayTrailer !== false }"
                @click="toggleHeroTrailer"
              >
                {{ t('home.trailer_label') }}: {{ uiPreferences.home.heroAutoPlayTrailer === false ? t('home.trailer_off') : t('home.trailer_on') }}
              </button>
            </div>
          </div>
          <div v-if="homeEligiblePlugins.length" class="studio-inline-row">
            <span class="v-muted" style="font-size: 0.78rem">{{ t('home.hero_sources_label') }}</span>
            <div class="studio-inline-chips">
              <button
                type="button"
                class="v-btn v-btn-sm"
                :class="{ 'v-btn-accent': !activeHeroPluginIds.length }"
                @click="clearHeroPlugins"
              >
                {{ t('home.hero_source_auto') }}
              </button>
              <button
                v-for="p in homeEligiblePlugins"
                :key="`hsrc-${p.manifest.id}`"
                type="button"
                class="v-btn v-btn-sm"
                :class="{ 'v-btn-accent': isHeroSelected(p.manifest.id) }"
                @click="toggleHeroPlugin(p.manifest.id)"
              >
                {{ p.manifest.name }}
              </button>
            </div>
          </div>
        </div>
      </template>

      <template #['core.home.continue_watching']>
        <!-- Continue Watching Rail -->
        <div
          v-if="uiPreferences.home.showContinueWatching && visibleContinueWatching.length"
          class="home-rails-body is-bento-slot"
        >
          <section class="nuvio-rail continue-rail">
        <div class="rail-head">
          <div class="rail-title-wrap">
            <h2 class="rail-title">{{ t('home.continue_watching') }}</h2>
            <span class="rail-source v-muted">{{ visibleContinueWatching.length }} {{ t('home.active_count') }}</span>
          </div>
          <div class="rail-arrows">
            <button
              type="button"
              class="v-btn v-btn-icon"
              aria-label="Scroll continue watching left"
              @click="scrollRail('rail-continue-watching', -1)"
            >
              <ChevronLeft :size="16" aria-hidden="true" />
            </button>
            <button
              type="button"
              class="v-btn v-btn-icon"
              aria-label="Scroll continue watching right"
              @click="scrollRail('rail-continue-watching', 1)"
            >
              <ChevronRight :size="16" aria-hidden="true" />
            </button>
          </div>
        </div>

        <div id="rail-continue-watching" class="rail-track">
          <article
            v-for="entry in visibleContinueWatching"
            :key="`${entry.media.pluginId}:${entry.media.nativeId}`"
            class="cw-card"
            :class="[
              `cw-layout-${uiPreferences.continueWatchingStyle?.layout || 'landscape_backdrop'}`,
              `cw-size-${uiPreferences.continueWatchingStyle?.cardSize || 'medium'}`,
              `cw-prog-${uiPreferences.continueWatchingStyle?.progressStyle || 'thin_line'}`,
              { 'is-loading': resumingKey === `${entry.media.pluginId}:${entry.media.nativeId}` },
            ]"
            @click="handleCwCardClick(entry)"
            @contextmenu.prevent="openCwContextMenu(entry, $event)"
            @pointerdown="startCwPointerPress(entry, $event)"
            @pointermove="moveCwPointerPress"
            @pointerup="cancelCwLongPress"
            @pointercancel="cancelCwLongPress"
            @pointerleave="cancelCwLongPress"
          >
            <div class="cw-thumb">
              <div
                v-if="entry.backdrop ?? entry.poster"
                class="v-skeleton cw-thumb-skeleton"
                aria-hidden="true"
              />
              <img
                v-if="entry.backdrop ?? entry.poster"
                :src="
                  uiPreferences.continueWatchingStyle?.layout === 'portrait_poster'
                    ? (entry.poster ?? entry.backdrop)
                    : (entry.backdrop ?? entry.poster)
                "
                :alt="entry.title"
                loading="eager"
                decoding="async"
                class="cw-img"
              />
              <div class="cw-shade" />
              <span
                v-if="uiPreferences.continueWatchingStyle?.showPluginBadge !== false"
                class="cw-plugin-pill"
              >
                {{ entry.media.pluginId }}
              </span>
              <span v-if="uiPreferences.continueWatchingStyle?.showQuickPlayIcon !== false" class="cw-play-badge">
                <Play :size="18" fill="currentColor" aria-hidden="true" />
              </span>
              <div class="cw-top-actions" @click.stop>
                <button
                  type="button"
                  class="cw-action-btn cw-edit"
                  :title="t('home.edit_cw')"
                  :aria-label="t('home.edit_cw')"
                  @click.stop="openCwEditor(entry)"
                >
                  <Pencil :size="13" aria-hidden="true" />
                </button>
                <button
                  type="button"
                  class="cw-action-btn cw-dismiss"
                  title="Remove from Continue Watching"
                  aria-label="Remove from Continue Watching"
                  @click.stop="dismissContinueWatching(entry)"
                >
                  <X :size="14" aria-hidden="true" />
                </button>
              </div>
              <span v-if="uiPreferences.continueWatchingStyle?.showRemainingTime !== false" class="cw-remaining">{{ formatRemaining(entry) }}</span>
              <span
                v-if="entry.positionMs > 0 && uiPreferences.continueWatchingStyle?.progressStyle === 'percent_badge'"
                class="cw-pct-badge"
              >
                {{ progressPercent(entry) }}%
              </span>
              <div
                v-else-if="entry.positionMs > 0"
                class="cw-progress-track"
                :class="{ 'is-thick': uiPreferences.continueWatchingStyle?.progressStyle === 'thick_bar' }"
              >
                <div class="cw-progress-fill" :style="{ width: `${progressPercent(entry)}%` }" />
              </div>
            </div>
            <div class="cw-meta">
              <div class="cw-title" :title="entry.title">{{ entry.title }}</div>
              <div
                v-if="entry.mediaType !== 'movie' && uiPreferences.continueWatchingStyle?.showEpisodeCode !== false"
                class="cw-sub"
                :title="entry.episodeTitle"
              >
                {{ formatCwEpisodeLine(entry) }}
              </div>
              <div
                v-else-if="entry.episodeTitle && entry.episodeTitle !== entry.title"
                class="cw-sub"
                :title="entry.episodeTitle"
              >
                {{ entry.episodeTitle }}
              </div>
            </div>
          </article>
        </div>
      </section>
        </div>
      </template>

      <template #['core.home.plugin_catalogs']>
        <div class="home-rails-body is-bento-slot">
      <div v-if="loading && !shelves.length" class="shelf-stack">
        <div v-for="rowIdx in 3" :key="rowIdx" class="nuvio-rail">
          <div class="rail-head">
            <div class="v-skeleton rail-title-skeleton" />
          </div>
          <div class="rail-track">
            <div v-for="n in 7" :key="n" class="rail-skeleton-card">
              <div class="v-skeleton rail-skeleton" />
              <div class="v-skeleton rail-skeleton-line" />
              <div class="v-skeleton rail-skeleton-line short" />
            </div>
          </div>
        </div>
      </div>

      <div v-else-if="!shelves.length" class="v-card empty-box">
        <p class="v-muted empty-text">
          {{
            homeEligiblePlugins.length
              ? t('home.empty_selected')
              : t('home.empty_plugins')
          }}
        </p>
        <div class="hero-actions">
          <button
            v-if="homeEligiblePlugins.length"
            type="button"
            class="v-btn v-btn-primary"
            @click="studioEditMode = true; widgetStoreOpen = true"
          >
            <Layers :size="15" /> {{ t('home.select_sources') }}
          </button>
          <RouterLink v-else to="/extensions" class="v-btn v-btn-primary">
            {{ t('nav.extensions') }}
          </RouterLink>
        </div>
      </div>

      <div v-else class="shelf-stack">
        <div v-if="studioEditMode" class="v-card studio-inline-panel">
          <div class="studio-inline-row">
            <strong>Katalog &amp; Kaynak Stüdyosu</strong>
            <div class="studio-inline-chips">
              <button
                v-for="vm in (['rail', 'grid', 'compact_list'] as const)"
                :key="`vm-${vm}`"
                type="button"
                class="v-btn v-btn-sm"
                :class="{ 'v-btn-accent': uiPreferences.home.sectionViewMode === vm }"
                @click="setHomeSectionViewMode(vm)"
              >
                {{ vm === 'rail' ? 'Şerit' : vm === 'grid' ? 'Izgara' : 'Kompakt Liste' }}
              </button>
              <button type="button" class="v-btn v-btn-sm v-btn-primary" @click="widgetStoreOpen = true">
                + Ayrı Katalog Widget’ı Ekle
              </button>
              <button v-if="hiddenCatalogCount" type="button" class="v-btn v-btn-sm" @click="restoreHiddenCatalogs">
                Gizlenenleri Göster ({{ hiddenCatalogCount }})
              </button>
            </div>
          </div>
          <div v-if="homeEligiblePlugins.length" class="studio-inline-row">
            <span class="v-muted" style="font-size: 0.78rem">Ana Sayfa Eklentileri:</span>
            <div class="studio-inline-chips">
              <button
                v-for="p in homeEligiblePlugins"
                :key="`catplug-${p.manifest.id}`"
                type="button"
                class="v-btn v-btn-sm"
                :class="{ 'v-btn-accent': isHomeSelected(p.manifest.id) }"
                @click="toggleHomePlugin(p.manifest.id).then(() => loadHome(true))"
              >
                {{ isHomeSelected(p.manifest.id) ? '✓' : '+' }} {{ p.manifest.name }}
              </button>
            </div>
          </div>
        </div>

        <template v-for="shelf in orderedShelves" :key="`err-${shelf.pluginId}`">
          <div v-if="shelf.error" class="v-card error-shelf">
            <strong>{{ shelf.pluginName }}</strong> — {{ t('home.plugin_error') }}:
            <span class="v-muted">{{ shelf.error }}</span>
          </div>
        </template>

        <section
          v-for="cat in orderedCatalogs"
          :key="cat.key"
          class="nuvio-rail"
        >
          <div class="rail-head">
            <div class="rail-title-wrap">
              <h2 class="rail-title">{{ cat.section.title }}</h2>
              <span class="rail-source v-muted">{{ cat.pluginName }}</span>
            </div>
            <div class="rail-arrows">
              <template v-if="studioEditMode">
                <button type="button" class="v-btn v-btn-icon v-btn-sm" title="Yukarı Taşı" @click="moveCatalogItem(cat.key, -1)">
                  <ArrowUp :size="14" aria-hidden="true" />
                </button>
                <button type="button" class="v-btn v-btn-icon v-btn-sm" title="Aşağı Taşı" @click="moveCatalogItem(cat.key, 1)">
                  <ArrowDown :size="14" aria-hidden="true" />
                </button>
                <button type="button" class="v-btn v-btn-icon v-btn-sm" title="Kataloğu Gizle" @click="toggleCatalogHidden(cat)">
                  <EyeOff :size="14" aria-hidden="true" />
                </button>
              </template>
              <button
                type="button"
                class="v-btn v-btn-icon"
                aria-label="Scroll shelf left"
                @click="scrollRail(`rail-${cat.pluginId}-${cat.section.id}`, -1)"
              >
                <ChevronLeft :size="16" aria-hidden="true" />
              </button>
              <button
                type="button"
                class="v-btn v-btn-icon"
                aria-label="Scroll shelf right"
                @click="scrollRail(`rail-${cat.pluginId}-${cat.section.id}`, 1)"
              >
                <ChevronRight :size="16" aria-hidden="true" />
              </button>
            </div>
          </div>

          <div
            v-if="uiPreferences.home.sectionViewMode === 'grid'"
            class="v-grid"
          >
            <MediaCard
              v-for="item in cat.section.items"
              :key="`${cat.pluginId}:${item.nativeId}`"
              :item="item"
              :cards="uiPreferences.cards"
              @open="openDetails"
            />
          </div>
          <div
            v-else-if="uiPreferences.home.sectionViewMode === 'compact_list'"
            class="home-compact-list"
          >
            <button
              v-for="item in cat.section.items.slice(0, 15)"
              :key="`${cat.pluginId}:${item.nativeId}`"
              type="button"
              class="home-compact-row"
              @click="openDetails(item.pluginId ?? cat.pluginId, item.nativeId)"
            >
              <img
                v-if="item.poster"
                :src="item.poster"
                :alt="item.title"
                loading="lazy"
                class="home-compact-thumb"
              />
              <div class="home-compact-meta">
                <strong>{{ item.title }}</strong>
                <span class="v-muted">
                  {{ [item.isAnime ? 'ANIME' : item.type.toUpperCase(), item.year].filter(Boolean).join(' · ') }}
                </span>
              </div>
            </button>
          </div>
          <div v-else :id="`rail-${cat.pluginId}-${cat.section.id}`" class="rail-track">
            <div
              v-for="item in cat.section.items"
              :key="`${cat.pluginId}:${item.nativeId}`"
              class="rail-card-slot"
            >
              <MediaCard
                :item="item"
                :cards="uiPreferences.cards"
                @open="openDetails"
              />
            </div>
          </div>
        </section>
      </div>
        </div>
      </template>
    </BentoGridHost>

    <!-- Hero Quick Source Resolver Modal -->
    <Teleport to="body">
      <Transition name="modal-pop">
        <div
          v-if="heroSourceModal"
          class="home-modal-backdrop"
          role="dialog"
          aria-modal="true"
          :aria-label="t('details.select_stream')"
          @click.self="heroSourceModal = null"
        >
          <div class="v-card home-picker-modal" style="max-width: 500px;">
            <div class="picker-head">
              <div>
                <h3 class="picker-title">{{ t('details.select_stream') }}</h3>
                <p class="v-muted picker-sub">
                  {{ heroSourceModal.detail.title }}
                  <template v-if="heroSourceModal.detail.type !== 'movie'">
                    · S{{ heroSourceModal.episode.season }}:E{{ heroSourceModal.episode.episode }}
                  </template>
                </p>
              </div>
              <button
                type="button"
                class="v-btn v-btn-icon"
                :aria-label="t('common.close')"
                @click="heroSourceModal = null"
              >
                <X :size="16" />
              </button>
            </div>
            <div class="picker-groups">
              <button
                v-for="(cand, sIdx) in heroSourceModal.streams"
                :key="`${cand.url}-${sIdx}`"
                type="button"
                class="order-row"
                style="justify-content: space-between; cursor: pointer; text-align: left;"
                @click="launchHeroStream(heroSourceModal!, sIdx)"
              >
                <div style="display: flex; flex-direction: column; gap: 0.15rem; min-width: 0;">
                  <strong style="font-size: 0.9rem; overflow: hidden; text-overflow: ellipsis; white-space: nowrap;">{{ cand.label }}</strong>
                  <span class="v-muted" style="font-size: 0.78rem;">
                    {{ [cand.pluginName || cand.pluginId, cand.quality, cand.kind.toUpperCase(), cand.audioType].filter(Boolean).join(' · ') }}
                  </span>
                </div>
                <Play :size="15" fill="currentColor" style="color: var(--vessel-accent); flex-shrink: 0;" aria-hidden="true" />
              </button>
            </div>
          </div>
        </div>
      </Transition>
    </Teleport>

    <!-- Manual Continue Watching Editor Modal -->
    <ContinueWatchingEditModal
      :entry="editingCwEntry"
      @close="editingCwEntry = null"
      @saved="(entries) => { continueWatching = entries; editingCwEntry = null }"
      @remove="async (entry) => { await dismissContinueWatching(entry); editingCwEntry = null }"
    />

    <!-- Continue Watching Context Menu (Right-click or Long-press) -->
    <Teleport to="body">
      <Transition name="modal-pop">
        <div
          v-if="cwContextMenu"
          class="cw-context-menu"
          role="menu"
          :style="{ left: `${cwContextMenu.x}px`, top: `${cwContextMenu.y}px` }"
          @click.stop
        >
          <button
            type="button"
            role="menuitem"
            class="cw-ctx-item"
            @click="() => { const e = cwContextMenu!.entry; cwContextMenu = null; void resumeContinueWatching(e) }"
          >
            <Play :size="14" aria-hidden="true" />
            <span>{{ t('common.play') }}</span>
          </button>
          <button
            type="button"
            role="menuitem"
            class="cw-ctx-item"
            @click="() => { const e = cwContextMenu!.entry; cwContextMenu = null; openDetails(e.media.pluginId, e.media.nativeId) }"
          >
            <Info :size="14" aria-hidden="true" />
            <span>{{ t('home.go_to_details') }}</span>
          </button>
          <button
            type="button"
            role="menuitem"
            class="cw-ctx-item"
            @click="() => { const e = cwContextMenu!.entry; cwContextMenu = null; void openCwEditor(e) }"
          >
            <Pencil :size="14" aria-hidden="true" />
            <span>{{ t('home.edit_cw') }}</span>
          </button>
          <button
            type="button"
            role="menuitem"
            class="cw-ctx-item is-danger"
            @click="() => { const e = cwContextMenu!.entry; cwContextMenu = null; void dismissContinueWatching(e) }"
          >
            <Trash2 :size="14" aria-hidden="true" />
            <span>{{ t('common.remove') }}</span>
          </button>
        </div>
      </Transition>
    </Teleport>

    <!-- Watch Trailer Modal -->
    <Teleport to="body">
      <Transition name="modal-pop">
        <div
          v-if="showHeroTrailerModal && heroTrailerModalUrl"
          class="trailer-modal-backdrop"
          @click="showHeroTrailerModal = false"
        >
          <div class="v-card trailer-modal-card" @click.stop>
            <div class="trailer-modal-head">
              <strong>{{ featuredItem?.title || 'Fragman' }} · Fragman</strong>
              <button
                type="button"
                class="v-btn v-btn-icon v-btn-sm"
                aria-label="Kapat"
                @click="showHeroTrailerModal = false"
              >
                <X :size="15" aria-hidden="true" />
              </button>
            </div>
            <div class="trailer-modal-frame-wrap">
              <iframe
                :key="heroTrailerModalUrl"
                :src="heroTrailerModalUrl"
                title="Trailer Player"
                allow="autoplay; encrypted-media; fullscreen; picture-in-picture"
                allowfullscreen
                referrerpolicy="strict-origin-when-cross-origin"
                class="trailer-modal-frame"
              />
            </div>
          </div>
        </div>
      </Transition>
    </Teleport>
  </section>
</template>

<style scoped>
.nuvio-home {
  width: 100%;
  display: flex;
  flex-direction: column;
  gap: 0.5rem;
}

.nuvio-hero {
  position: relative;
  width: 100%;
  min-height: clamp(500px, 62vh, 660px);
  display: flex;
  flex-direction: column;
  justify-content: flex-end;
  padding: 0;
  overflow: clip;
  flex-shrink: 0;
}

.nuvio-hero.is-compact {
  min-height: 320px;
}

.hero-stage-stack {
  position: relative;
  flex: 1;
  display: grid;
  grid-template-areas: 'stage';
}

.hero-stage {
  grid-area: stage;
  position: relative;
  display: flex;
  flex-direction: column;
  justify-content: flex-end;
  padding: 2.5rem 2.5rem 4.25rem;
  min-height: clamp(500px, 62vh, 660px);
}

.nuvio-hero.is-compact .hero-stage {
  min-height: 320px;
  padding: 1.75rem 2.5rem 3.5rem;
}

.hero-art {
  position: absolute;
  inset: 0;
  width: 100%;
  height: 100%;
  object-fit: cover;
  object-position: center 22%;
  opacity: 0.92;
  pointer-events: none;
}

.hero-art.hero-ken-burns {
  animation: hero-ken-burns 7.2s linear forwards;
}

.hero-top-actions {
  position: absolute;
  top: 1.15rem;
  right: 2rem;
  z-index: 6;
  display: flex;
  align-items: center;
  gap: 0.45rem;
}

.hero-top-btn {
  background: color-mix(in srgb, var(--vessel-bg-surface) 84%, transparent);
  border-color: var(--vessel-border-strong);
  backdrop-filter: blur(8px);
}

.hero-trailer-wrap {
  position: absolute;
  inset: 0;
  overflow: hidden;
  container-type: size;
  pointer-events: none;
}

.hero-trailer-frame {
  position: absolute;
  top: 50%;
  left: 50%;
  width: max(100cqw, 177.78cqh);
  height: max(100cqh, 56.25cqw);
  transform: translate(-50%, -50%) scale(1.24);
  border: 0;
  pointer-events: none;
  opacity: 0;
  transition: opacity 0.65s ease;
}

.hero-trailer-frame.is-ready {
  opacity: 0.94;
}

.nuvio-hero.is-reduced-motion .hero-art.hero-ken-burns {
  animation: none;
  transform: scale(1.02);
}

@keyframes hero-ken-burns {
  0% {
    transform: scale(1.01);
  }
  100% {
    transform: scale(1.09);
  }
}

.home-hidden-hero-bar {
  width: 100%;
  max-width: 1360px;
  margin-inline: auto;
  display: flex;
  align-items: center;
  justify-content: flex-end;
  gap: 0.5rem;
  padding: 1rem 2rem 0;
}

.hero-vignette {
  position: absolute;
  inset: 0;
  background:
    linear-gradient(
      90deg,
      color-mix(in srgb, var(--vessel-bg-base) 92%, transparent) 0%,
      color-mix(in srgb, var(--vessel-bg-base) 65%, transparent) 38%,
      color-mix(in srgb, var(--vessel-bg-base) 16%, transparent) 68%,
      transparent 100%
    ),
    linear-gradient(
      180deg,
      color-mix(in srgb, var(--vessel-bg-base) 14%, transparent) 0%,
      color-mix(in srgb, var(--vessel-bg-base) 22%, transparent) 54%,
      var(--vessel-bg-base) 100%
    );
  pointer-events: none;
}

.hero-content {
  position: relative;
  z-index: 2;
  display: flex;
  flex-direction: column;
  gap: 0.95rem;
  max-width: 760px;
}

.hero-meta-line {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 0.7rem;
  font-size: 0.85rem;
  font-weight: 600;
  letter-spacing: 0.02em;
  font-variant-numeric: tabular-nums;
}

.type-pill {
  display: inline-flex;
  align-items: center;
  gap: 0.35rem;
  padding: 0.18rem 0.6rem;
  border-radius: 999px;
  background: color-mix(in srgb, var(--vessel-accent) 18%, transparent);
  border: 1px solid color-mix(in srgb, var(--vessel-accent) 42%, transparent);
  color: var(--vessel-accent);
  font-size: 0.72rem;
  letter-spacing: 0.08em;
}

.source-tag {
  padding: 0.14rem 0.5rem;
  border-radius: 6px;
  background: var(--vessel-surface-subtle);
  color: var(--vessel-text-muted);
  font-size: 0.76rem;
}

.hero-rating {
  display: inline-flex;
  align-items: center;
  gap: 0.28rem;
  color: var(--vessel-warning);
}

.hero-title {
  margin: 0;
  font-size: clamp(2.35rem, 3.8vw, 3.45rem);
  font-weight: 850;
  letter-spacing: -0.035em;
  line-height: 1.05;
  text-wrap: balance;
}

.hero-sub {
  margin: 0;
  color: var(--vessel-text-muted);
  font-size: 0.98rem;
  max-width: 54ch;
}

.hero-actions {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 0.7rem;
  margin-top: 0.35rem;
}

.hero-controls-row {
  position: absolute;
  left: 2rem;
  right: 2rem;
  bottom: 1rem;
  z-index: 4;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 1rem;
}

.hero-sk-pill {
  width: 72px;
  height: 22px;
  border-radius: 999px;
}

.hero-sk-tag {
  width: 96px;
  height: 20px;
  border-radius: 6px;
}

.hero-sk-title {
  width: min(440px, 72vw);
  height: 44px;
  border-radius: 10px;
}

.hero-sk-sub {
  width: min(520px, 84vw);
  height: 18px;
  border-radius: 6px;
}

.hero-sk-btn {
  width: 138px;
  height: 40px;
  border-radius: 999px;
}

.hero-sk-btn.secondary {
  width: 118px;
}

.hero-indicators {
  display: flex;
  align-items: center;
  gap: 0.45rem;
}

.hero-step-arrows {
  display: flex;
  align-items: center;
  gap: 0.45rem;
}

.indicator-bar {
  width: 18px;
  height: 4px;
  padding: 0;
  border: none;
  border-radius: 999px;
  background: color-mix(in srgb, var(--vessel-text-muted) 40%, transparent);
  cursor: pointer;
  transition: width 0.28s cubic-bezier(0.22, 1, 0.36, 1), background-color 0.24s ease;
}

.indicator-bar.is-active {
  width: 34px;
  background: var(--vessel-accent);
}

.hero-crossfade-enter-active {
  z-index: 2;
  transition:
    opacity 360ms var(--vessel-ease),
    transform 380ms var(--vessel-ease);
}

.hero-crossfade-leave-active {
  z-index: 1;
  pointer-events: none;
  transition: opacity 280ms ease-out;
}

.hero-crossfade-enter-from {
  opacity: 0;
  transform: translateY(4px);
}

.hero-crossfade-leave-to {
  opacity: 0;
}

.home-rails-body {
  width: 100%;
  max-width: 1360px;
  margin-inline: auto;
  padding: 0.25rem 2rem 2.5rem;
  display: flex;
  flex-direction: column;
  gap: 1.85rem;
}

.shelf-stack,
.plugin-block {
  display: flex;
  flex-direction: column;
  gap: 1.65rem;
}

/* Skip layout/paint for off-screen horizontal rails without promoting 30+ composited layers */
.nuvio-rail {
  display: flex;
  flex-direction: column;
  gap: 0.85rem;
  content-visibility: auto;
  contain-intrinsic-size: auto 360px;
  contain: layout style;
}

.rail-title-skeleton {
  width: 210px;
  height: 22px;
  border-radius: 8px;
}

.rail-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 0.75rem;
}

.rail-title-wrap {
  display: flex;
  align-items: baseline;
  gap: 0.75rem;
}

.rail-title {
  margin: 0;
  font-size: 1.25rem;
  font-weight: 750;
  letter-spacing: -0.02em;
}

.rail-source {
  font-size: 0.78rem;
  text-transform: uppercase;
  letter-spacing: 0.06em;
}

.rail-arrows {
  display: flex;
  gap: 0.4rem;
}

.rail-track {
  display: flex;
  gap: var(--vessel-gap);
  overflow-x: auto;
  overflow-y: visible;
  overscroll-behavior-x: contain;
  -webkit-overflow-scrolling: touch;
  padding: 0.65rem 0.35rem 1rem;
}

.home-compact-list {
  display: grid;
  gap: 0.65rem;
  grid-template-columns: repeat(auto-fill, minmax(260px, 1fr));
}

.home-compact-row {
  display: flex;
  align-items: center;
  gap: 0.75rem;
  padding: 0.5rem 0.75rem;
  border-radius: var(--vessel-radius);
  border: 1px solid var(--vessel-border);
  background: var(--vessel-bg-surface);
  color: var(--vessel-text-primary);
  text-align: left;
  cursor: pointer;
}

.home-compact-row:hover {
  border-color: var(--vessel-accent);
  background: var(--vessel-bg-elevated);
}

.home-compact-thumb {
  width: 44px;
  height: 62px;
  object-fit: cover;
  border-radius: 6px;
  flex-shrink: 0;
}

.home-compact-meta {
  display: flex;
  flex-direction: column;
  gap: 0.2rem;
  min-width: 0;
}

.home-compact-meta strong {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.rail-card-slot,
.rail-skeleton-card {
  flex: 0 0 calc(186px * var(--vessel-card-scale, 1));
  display: flex;
  flex-direction: column;
  gap: 0.45rem;
}

.rail-skeleton {
  width: 100%;
  aspect-ratio: 2 / 3;
}

.rail-skeleton-line {
  width: 82%;
  height: 13px;
  border-radius: 6px;
}

.rail-skeleton-line.short {
  width: 48%;
  height: 11px;
}

/* Continue Watching Landscape Cards */
.cw-card {
  flex: 0 0 calc(280px * var(--vessel-card-scale, 1));
  display: flex;
  flex-direction: column;
  gap: 0.55rem;
  cursor: pointer;
  transition: transform 0.22s cubic-bezier(0.22, 1, 0.36, 1), opacity 0.2s ease;
}

.cw-card:hover {
  transform: translate3d(0, -4px, 0);
}

.cw-card.is-loading {
  opacity: 0.65;
  pointer-events: none;
}

.cw-thumb {
  position: relative;
  width: 280px;
  height: 158px;
  flex-shrink: 0;
  border-radius: var(--vessel-radius);
  overflow: hidden;
  background: linear-gradient(135deg, color-mix(in srgb, var(--vessel-accent) 18%, transparent), var(--vessel-bg-surface));
  border: 1px solid var(--vessel-border);
}

.cw-card:hover .cw-thumb {
  border-color: var(--vessel-accent);
}

.cw-img {
  position: absolute;
  inset: 0;
  z-index: 1;
  width: 100%;
  height: 100%;
  object-fit: cover;
  display: block;
}

.cw-thumb-skeleton {
  position: absolute;
  inset: 0;
  z-index: 0;
  border-radius: 0;
  border: none;
}

.cw-shade {
  position: absolute;
  inset: 0;
  z-index: 2;
  background: linear-gradient(180deg, rgba(0, 0, 0, 0.08) 35%, rgba(0, 0, 0, 0.85) 100%);
}

.cw-play-badge {
  position: absolute;
  top: 50%;
  left: 50%;
  z-index: 4;
  transform: translate(-50%, -50%) scale(0.92);
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 46px;
  height: 46px;
  border-radius: 999px;
  background: rgba(12, 13, 22, 0.82);
  border: 1px solid rgba(255, 255, 255, 0.24);
  color: #fff;
  transition: transform 0.2s cubic-bezier(0.34, 1.56, 0.64, 1), background-color 0.18s ease;
}

.cw-card:hover .cw-play-badge {
  transform: translate(-50%, -50%) scale(1.06);
  background: linear-gradient(135deg, #fff, var(--vessel-accent));
  color: #0b0b12;
  border-color: transparent;
}

.cw-top-actions {
  position: absolute;
  top: 0.45rem;
  right: 0.45rem;
  z-index: 5;
  display: flex;
  align-items: center;
  gap: 0.3rem;
}

.cw-action-btn {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 26px;
  height: 26px;
  border-radius: 999px;
  border: 1px solid rgba(255, 255, 255, 0.26);
  background: rgba(10, 10, 18, 0.84);
  color: #fff;
  opacity: 0.78;
  cursor: pointer;
  transition: opacity 0.16s ease, background-color 0.16s ease, transform 0.16s ease;
}

.cw-card:hover .cw-action-btn,
.cw-action-btn:focus-visible {
  opacity: 1;
}

.cw-action-btn:hover {
  transform: scale(1.08);
}

.cw-edit:hover {
  background: var(--vessel-accent);
  color: #0b0b12;
}

.cw-dismiss:hover {
  background: rgba(239, 68, 68, 0.9);
}

.cw-remaining {
  position: absolute;
  left: 0.65rem;
  bottom: 0.6rem;
  z-index: 4;
  padding: 0.14rem 0.48rem;
  border-radius: 6px;
  background: rgba(10, 11, 16, 0.72);
  font-size: 0.73rem;
  font-weight: 700;
  color: rgba(255, 255, 255, 0.96);
}

.cw-progress-track {
  position: absolute;
  inset: auto 0 0 0;
  z-index: 4;
  height: 5px;
  background: rgba(255, 255, 255, 0.28);
}

.cw-progress-fill {
  height: 100%;
  background: linear-gradient(90deg, var(--vessel-accent-secondary), var(--vessel-accent));
}

.cw-meta {
  display: flex;
  flex-direction: column;
  width: 280px;
  min-width: 0;
  gap: 0.15rem;
  padding: 0 0.15rem;
}

.cw-title {
  width: 100%;
  font-size: 0.92rem;
  font-weight: 700;
  color: var(--vessel-text-primary);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.cw-sub {
  width: 100%;
  font-size: 0.78rem;
  color: var(--vessel-text-muted);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.cw-context-menu {
  position: fixed;
  z-index: 120;
  min-width: 196px;
  padding: 0.35rem;
  border-radius: 12px;
  background: var(--vessel-bg-surface);
  border: 1px solid var(--vessel-border-strong);
  box-shadow: 0 18px 40px rgba(0, 0, 0, 0.55);
  display: flex;
  flex-direction: column;
  gap: 0.15rem;
}

.cw-ctx-item {
  width: 100%;
  display: flex;
  align-items: center;
  gap: 0.5rem;
  padding: 0.48rem 0.65rem;
  border: none;
  border-radius: 8px;
  background: transparent;
  color: var(--vessel-text-primary);
  font-size: 0.84rem;
  font-weight: 550;
  text-align: left;
  cursor: pointer;
}

.cw-ctx-item:hover {
  background: color-mix(in srgb, var(--vessel-accent) 18%, transparent);
}

.cw-ctx-item.is-danger {
  color: var(--vessel-danger);
  border-top: 1px solid var(--vessel-border);
  margin-top: 0.1rem;
  padding-top: 0.52rem;
  border-radius: 0 0 8px 8px;
}

.empty-box {
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  gap: 0.85rem;
}

.empty-text {
  margin: 0;
}

.error-shelf {
  border-color: var(--vessel-danger);
}

/* Home Feed Source Picker Modal */
.home-modal-backdrop {
  position: fixed;
  inset: 0;
  z-index: 95;
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 1.5rem;
  background: rgba(6, 7, 12, 0.86);
}

.home-picker-modal {
  width: min(680px, 100%);
  max-height: 82vh;
  display: flex;
  flex-direction: column;
  gap: 1rem;
  border-color: rgba(203, 166, 247, 0.3);
}

.picker-head,
.picker-foot {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 1rem;
}

.picker-title {
  margin: 0;
  font-size: 1.12rem;
}

.picker-sub {
  margin: 0.2rem 0 0;
  font-size: 0.84rem;
}

.picker-groups {
  display: flex;
  flex-direction: column;
  gap: 1rem;
  overflow-y: auto;
  padding-right: 0.25rem;
}

.picker-group {
  display: flex;
  flex-direction: column;
  gap: 0.55rem;
}

.order-section,
.hero-source-section {
  display: flex;
  flex-direction: column;
  gap: 0.55rem;
  padding: 0.85rem;
  border-radius: 12px;
  background: rgba(203, 166, 247, 0.06);
  border: 1px solid rgba(203, 166, 247, 0.22);
}

.picker-hero-sub {
  margin: 0;
  font-size: 0.78rem;
}

.hero-chip-grid {
  display: flex;
  flex-wrap: wrap;
  gap: 0.45rem;
}

.hero-source-chip {
  display: inline-flex;
  align-items: center;
  gap: 0.35rem;
  padding: 0.35rem 0.7rem;
  border-radius: 999px;
  border: 1px solid var(--vessel-border);
  background: var(--vessel-surface-input);
  color: var(--vessel-text-muted);
  font-size: 0.8rem;
  font-weight: 600;
  cursor: pointer;
  transition: border-color 0.2s ease, background-color 0.2s ease, color 0.2s ease;
}

.hero-source-chip.checked {
  border-color: var(--vessel-accent);
  background: color-mix(in srgb, var(--vessel-accent) 20%, transparent);
  color: var(--vessel-text-primary);
}

.group-hint {
  font-size: 0.78rem;
}

.order-list {
  display: flex;
  flex-direction: column;
  gap: 0.4rem;
}

.order-row {
  display: flex;
  align-items: center;
  gap: 0.55rem;
  padding: 0.42rem 0.65rem;
  border-radius: 9px;
  background: var(--vessel-surface-input);
  border: 1px solid var(--vessel-border);
  user-select: none;
  transition: border-color 0.18s ease, background-color 0.18s ease, transform 0.18s ease;
}

.order-row.is-dragging {
  border-color: var(--vessel-accent);
  background: rgba(203, 166, 247, 0.16);
  transform: scale(1.015);
  box-shadow: 0 8px 24px rgba(0, 0, 0, 0.45);
}

.drag-handle {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 26px;
  height: 26px;
  padding: 0;
  border: none;
  border-radius: 6px;
  background: transparent;
  color: var(--vessel-text-muted);
  cursor: grab;
  touch-action: none;
}

.drag-handle:hover {
  color: var(--vessel-text-primary);
  background: rgba(255, 255, 255, 0.08);
}

.drag-handle:active {
  cursor: grabbing;
}

.order-index {
  width: 22px;
  height: 22px;
  border-radius: 6px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  font-size: 0.76rem;
  font-weight: 700;
  background: rgba(203, 166, 247, 0.18);
  color: var(--vessel-accent);
  font-variant-numeric: tabular-nums;
  flex-shrink: 0;
}

.order-name-col {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 0.08rem;
}

.order-name {
  font-size: 0.86rem;
  font-weight: 600;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.order-plugin-sub {
  font-size: 0.72rem;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.order-row.is-hidden-cat {
  opacity: 0.56;
}

.order-btns {
  display: flex;
  gap: 0.3rem;
}

.picker-group-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 0.5rem;
}

.picker-group-btns {
  display: flex;
  gap: 0.4rem;
}

.picker-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(180px, 1fr));
  gap: 0.5rem;
}

.picker-item {
  display: flex;
  align-items: center;
  gap: 0.55rem;
  padding: 0.55rem 0.75rem;
  border-radius: 10px;
  border: 1px solid var(--vessel-border);
  background: var(--vessel-surface-input);
  cursor: pointer;
  font-size: 0.86rem;
  font-weight: 500;
  transition: border-color 0.18s ease, background-color 0.18s ease;
}

.picker-item.checked {
  border-color: var(--vessel-accent);
  background: rgba(203, 166, 247, 0.14);
}

.picker-item input {
  accent-color: var(--vessel-accent);
}

.picker-item-name {
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.cw-editor-modal {
  width: min(500px, 100%);
  display: flex;
  flex-direction: column;
  gap: 1rem;
  background: var(--vessel-bg-surface);
}

.cw-edit-body {
  display: flex;
  flex-direction: column;
  gap: 0.85rem;
}

.cw-row-2 {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 0.75rem;
}

.cw-field {
  display: flex;
  flex-direction: column;
  gap: 0.35rem;
}

.cw-label-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.cw-label {
  font-size: 0.8rem;
  font-weight: 650;
  color: var(--vessel-text-muted);
}

.cw-slider {
  width: 100%;
  accent-color: var(--vessel-accent);
  cursor: pointer;
}

.cw-readonly-dur {
  display: flex;
  align-items: center;
  color: var(--vessel-text-muted);
  cursor: default;
  opacity: 0.85;
}

.cw-edit-foot {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 0.75rem;
  flex-wrap: wrap;
  padding-top: 0.75rem;
  border-top: 1px solid var(--vessel-border);
}

.cw-foot-right {
  display: flex;
  align-items: center;
  gap: 0.5rem;
}

.trailer-modal-backdrop {
  position: fixed;
  inset: 0;
  z-index: 260;
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 1.5rem;
  background: rgba(5, 6, 12, 0.82);
  backdrop-filter: blur(8px);
}

.trailer-modal-card {
  width: min(920px, 94vw);
  display: flex;
  flex-direction: column;
  gap: 0.75rem;
  padding: 0.9rem 1rem 1rem;
}

.trailer-modal-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 0.75rem;
}

.trailer-modal-frame-wrap {
  position: relative;
  width: 100%;
  aspect-ratio: 16 / 9;
  border-radius: 10px;
  overflow: hidden;
  background: #000;
}

.trailer-modal-frame {
  position: absolute;
  inset: 0;
  width: 100%;
  height: 100%;
  border: 0;
}

.spin {
  animation: v-spin 0.9s linear infinite;
}

.offline-home-shell {
  min-height: calc(100vh - 64px);
  display: flex;
  flex-direction: column;
}

.offline-empty-state {
  flex: 1;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  text-align: center;
  gap: 0.85rem;
  padding: 2.5rem 1.5rem;
}

.offline-logo-wrap {
  width: 96px;
  height: 96px;
  border-radius: 24px;
  display: flex;
  align-items: center;
  justify-content: center;
  background: var(--vessel-bg-elevated, var(--vessel-surface));
  border: 1px solid var(--vessel-border);
  box-shadow: 0 12px 32px rgba(0, 0, 0, 0.28);
}

.offline-empty-title {
  margin: 0.25rem 0 0;
  font-size: 1.45rem;
}

.offline-empty-desc {
  margin: 0;
  max-width: 440px;
  line-height: 1.5;
}

.offline-rails-body {
  padding-top: 1.25rem;
  display: flex;
  flex-direction: column;
  gap: 1.25rem;
}

.offline-banner {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 0.75rem;
  padding: 0.7rem 1rem;
  border-radius: var(--vessel-radius, 14px);
  border: 1px solid var(--vessel-border);
  background: var(--vessel-bg-elevated, var(--vessel-surface));
}

.offline-banner-copy {
  display: inline-flex;
  align-items: center;
  gap: 0.5rem;
  color: var(--vessel-accent);
}

.offline-downloads-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(260px, 1fr));
  gap: 0.75rem;
}

.offline-dl-card {
  display: flex;
  align-items: center;
  gap: 0.75rem;
  text-align: left;
  cursor: pointer;
  padding: 0.85rem 1rem;
  border: 1px solid var(--vessel-border);
  transition: border-color 0.16s ease, transform 0.16s ease;
}

.offline-dl-card:hover {
  border-color: var(--vessel-accent);
  transform: translateY(-1px);
}

.offline-dl-icon {
  width: 38px;
  height: 38px;
  border-radius: 10px;
  flex-shrink: 0;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  background: color-mix(in srgb, var(--vessel-accent) 16%, transparent);
  color: var(--vessel-accent);
}

.offline-dl-copy {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 0.15rem;
}

.offline-dl-title {
  font-size: 0.92rem;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.offline-dl-sub {
  font-size: 0.78rem;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.offline-dl-progress {
  margin-top: 0.25rem;
  height: 3px;
  border-radius: 999px;
  background: color-mix(in srgb, var(--vessel-border) 70%, transparent);
  overflow: hidden;
}

.offline-dl-progress-fill {
  height: 100%;
  border-radius: 999px;
  background: var(--vessel-accent);
}

@keyframes v-spin {
  to {
    transform: rotate(360deg);
  }
}
</style>
