<script setup lang="ts">
import { computed, onMounted, ref, shallowRef, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import {
  ArrowLeft,
  Calendar,
  Compass,
  Dices,
  History,
  LayoutGrid,
  Loader2,
  Play,
  Plus,
  RefreshCw,
  Search,
  SlidersHorizontal,
  Sparkles,
  Star,
  Trash2,
  X,
} from 'lucide-vue-next'
import { isTauriRuntime, vesselApi } from '@/api/vessel'
import MediaCard from '@/components/media/MediaCard.vue'
import PluginDslRenderer from '@/components/studio/PluginDslRenderer.vue'
import { useI18n } from '@/composables/useI18n'
import { useLibraryState } from '@/composables/useLibraryState'
import { useUiPreferences } from '@/composables/useUiPreferences'
import { pushToast, useVesselEvents } from '@/composables/useVesselEvents'
import {
  buildDiscoverLayout,
  type DiscoverCatalogMosaic,
  type DiscoverItem,
  type DiscoverTypeFilter,
} from '@/utils/discoverLayout'
import type { HomeSection, PluginListEntry, UiDslDocument } from '@/types/vessel'

defineOptions({ name: 'DiscoverView' })

type DiscoverMode = 'editorial' | 'catalog' | 'calendar'

const CATALOG_GENRES = [
  'Action',
  'Adventure',
  'Animation',
  'Comedy',
  'Crime',
  'Documentary',
  'Drama',
  'Family',
  'Fantasy',
  'Horror',
  'Mystery',
  'Romance',
  'Sci-Fi',
  'Thriller',
]

const route = useRoute()
const router = useRouter()
const { t } = useI18n()
const { setMediaStatus } = useLibraryState()
const { uiPreferences, savePreferences } = useUiPreferences()
const { searchBuckets, isSearching, startSearch, resetSearch } = useVesselEvents()

const TRENDING_TERMS = [
  'Breaking Bad',
  'Interstellar',
  'Attack on Titan',
  'Dune',
  'Inception',
  'Stranger Things',
  'The Last of Us',
  'One Piece',
]
const searchInput = shallowRef('')
const activeSearchQuery = shallowRef('')
const showSearchResults = computed(() => activeSearchQuery.value.trim().length > 0 || isSearching.value)
const searchBucketEntries = computed(() => {
  const excluded = new Set(uiPreferences.value.searchExcludedPluginIds ?? [])
  const order = uiPreferences.value.searchPluginOrder ?? []
  const pinTitlesFirst = uiPreferences.value.crossSource?.pinTitlesContainerFirst !== false
  const hasExplicitTitlesOrder = order.includes('titles-container')
  const rank = new Map(order.map((id, i) => [id, i]))
  const rankFor = (pid: string): number => {
    if (pinTitlesFirst && !hasExplicitTitlesOrder && pid === 'titles-container') return -1
    return rank.get(pid) ?? 9999
  }
  return Object.entries(searchBuckets.value)
    .filter(([pid]) => (selectedPluginId.value ? pid === selectedPluginId.value : !excluded.has(pid)))
    .sort(([a], [b]) => rankFor(a) - rankFor(b))
    .map(([pid, list]) => {
      const tf = typeFilter.value
      const filtered = tf === 'all'
        ? list
        : list.filter((item) => {
            if (tf === 'movie') return item.type === 'movie' && !item.isAnime
            if (tf === 'anime') return item.isAnime === true
            if (tf === 'series') return item.type === 'series' && !item.isAnime
            return true
          })
      return [pid, filtered] as const
    })
    .filter(([, list]) => list.length > 0)
})

async function stopDiscoverSearch(): Promise<void> {
  try {
    await vesselApi.cancelSearch()
    isSearching.value = false
  } catch (err) {
    pushToast('error', String(err))
  }
}

function onPluginSelectChange(event: Event): void {
  const val = (event.target as HTMLSelectElement).value
  selectedPluginId.value = val || null
  if (showSearchResults.value && activeSearchQuery.value.trim()) {
    void runDiscoverSearch(activeSearchQuery.value)
  }
}

function pluginNameFor(pid: string): string {
  return plugins.value.find((p) => p.manifest.id === pid)?.manifest.name ?? pid
}

async function runDiscoverSearch(override?: string): Promise<void> {
  const q = (override ?? searchInput.value).trim()
  if (!q) {
    clearDiscoverSearch()
    return
  }
  searchInput.value = q
  activeSearchQuery.value = q
  const nextHistory = [
    q,
    ...(uiPreferences.value.searchHistory ?? []).filter((t) => t.toLowerCase() !== q.toLowerCase()),
  ].slice(0, 12)
  uiPreferences.value.searchHistory = nextHistory
  void savePreferences(uiPreferences.value).catch(() => {})
  try {
    await startSearch(q, undefined, selectedPluginId.value ? [selectedPluginId.value] : undefined)
  } catch (err) {
    pushToast('error', String(err))
  }
}

function onSearchInput(): void {
  if (!searchInput.value.trim() && activeSearchQuery.value) {
    clearDiscoverSearch()
  }
}

function clearDiscoverSearch(): void {
  searchInput.value = ''
  activeSearchQuery.value = ''
  resetSearch()
}

function removeHistoryTerm(term: string): void {
  uiPreferences.value.searchHistory = (uiPreferences.value.searchHistory ?? []).filter((t) => t !== term)
  void savePreferences(uiPreferences.value).catch(() => {})
}

function clearHistoryTerms(): void {
  uiPreferences.value.searchHistory = []
  void savePreferences(uiPreferences.value).catch(() => {})
}

const plugins = ref<PluginListEntry[]>([])
const feedsByPlugin = ref<Record<string, HomeSection[]>>({})
const loading = shallowRef(false)
const selectedPluginId = shallowRef<string | null>(
  typeof route.query.plugin === 'string' ? route.query.plugin : null,
)
const typeFilter = shallowRef<DiscoverTypeFilter>('all')
const spotlightIndex = shallowRef(0)
const showBlocksModal = shallowRef(false)
const activeMosaic = ref<DiscoverCatalogMosaic | null>(null)
const catalogQuery = shallowRef('')
const catalogSort = shallowRef<'default' | 'rating' | 'year'>('default')
const activeMode = shallowRef<DiscoverMode>('editorial')
const catalogMediaType = shallowRef<'movie' | 'series' | 'anime'>('movie')
const catalogGenre = shallowRef('')
const catalogYear = shallowRef<string>('')
const extCatalogSort = shallowRef<'popular' | 'rating' | 'latest'>('popular')
const catalogMinRating = shallowRef<number>(0)
const catalogPage = shallowRef(1)
const catalogHasMore = shallowRef(false)
const catalogSource = shallowRef('')
const catalogLoading = shallowRef(false)
const catalogItems = ref<
  Array<{
    canonicalId: string
    nativeId: string
    provider: string
    title: string
    mediaType: 'movie' | 'series' | 'live'
    isAnime: boolean
    poster?: string
    backdrop?: string
    year?: number
    rating?: number
    synopsis?: string
    genres: string[]
  }>
>([])
const calendarLoading = shallowRef(false)
const calendarEntries = ref<
  Array<{
    id: string
    title: string
    mediaType: 'movie' | 'series' | 'live'
    isAnime: boolean
    poster?: string
    episode?: number
    airingAtEpochMs: number
    source: string
    pluginId: string
    nativeId: string
  }>
>([])
const widgetDocs = ref<Record<string, UiDslDocument | null>>({})

const roulettePick = ref<DiscoverItem | null>(null)
const rouletteSpinning = shallowRef(false)

const discoverPrefs = computed(() => ({
  showSearchBar: uiPreferences.value.discover?.showSearchBar ?? true,
  showSpotlight: uiPreferences.value.discover?.showSpotlight ?? true,
  showBento: uiPreferences.value.discover?.showBento ?? true,
  showTop10: uiPreferences.value.discover?.showTop10 ?? true,
  showCatalogMosaics: uiPreferences.value.discover?.showCatalogMosaics ?? true,
  showRoulette: uiPreferences.value.discover?.showRoulette ?? true,
  showPluginWidgets: uiPreferences.value.discover?.showPluginWidgets ?? true,
  showInNav: uiPreferences.value.discover?.showInNav ?? true,
}))

const vodPlugins = computed(() =>
  plugins.value.filter(
    (p) =>
      p.enabled &&
      (p.manifest.capabilities.includes('vod') || p.manifest.capabilities.includes('search')) &&
      !p.manifest.capabilities.every((c) => c === 'live_tv'),
  ),
)

const layout = computed(() =>
  buildDiscoverLayout(vodPlugins.value, feedsByPlugin.value, selectedPluginId.value, typeFilter.value),
)

const activeSpotlight = computed(
  () => layout.value.spotlights[Math.min(spotlightIndex.value, Math.max(0, layout.value.spotlights.length - 1))] ?? null,
)

const pluginDiscoverWidgets = computed(() =>
  vodPlugins.value.filter(
    (p) =>
      (!selectedPluginId.value || p.manifest.id === selectedPluginId.value) &&
      (p.manifest.uiModules ?? []).some((m) => m.slot === 'discover_widget'),
  ),
)

const filteredMosaicItems = computed(() => {
  const m = activeMosaic.value
  if (!m) return []
  const q = catalogQuery.value.trim().toLowerCase()
  const base = q ? m.items.filter((i) => i.summary.title.toLowerCase().includes(q)) : m.items
  if (catalogSort.value === 'rating') {
    return [...base].sort((a, b) => (b.summary.rating ?? 0) - (a.summary.rating ?? 0))
  }
  if (catalogSort.value === 'year') {
    return [...base].sort((a, b) => (b.summary.year ?? 0) - (a.summary.year ?? 0))
  }
  return base
})

watch(
  () => layout.value.spotlights.length,
  (len) => {
    if (spotlightIndex.value >= len) spotlightIndex.value = 0
  },
)

watch(
  () => route.query.plugin,
  (p) => {
    if (typeof p === 'string' && p.trim()) {
      selectedPluginId.value = p
    }
  },
)

watch(
  () => route.query.q,
  (q) => {
    if (typeof q === 'string' && q.trim() && q.trim() !== activeSearchQuery.value) {
      void runDiscoverSearch(q.trim())
    }
  },
)

async function loadExternalCatalog(reset = true): Promise<void> {
  if (!isTauriRuntime()) return
  if (reset) {
    catalogPage.value = 1
    catalogItems.value = []
  }
  catalogLoading.value = true
  try {
    const parsedYear = catalogYear.value.trim() ? Number(catalogYear.value.trim()) : null
    const res = await vesselApi.discoverCatalog({
      mediaType: catalogMediaType.value,
      genre: catalogGenre.value || null,
      year: parsedYear && Number.isFinite(parsedYear) ? parsedYear : null,
      sort: extCatalogSort.value,
      minRating: catalogMinRating.value > 0 ? catalogMinRating.value : null,
      page: catalogPage.value,
    })
    catalogSource.value = res.source
    catalogHasMore.value = res.hasMore
    if (reset) {
      catalogItems.value = res.items
    } else {
      const seen = new Set(catalogItems.value.map((i) => i.canonicalId))
      catalogItems.value = [...catalogItems.value, ...res.items.filter((i) => !seen.has(i.canonicalId))]
    }
  } catch (err) {
    pushToast('error', String(err))
  } finally {
    catalogLoading.value = false
  }
}

async function loadAiringCalendar(): Promise<void> {
  if (!isTauriRuntime()) return
  calendarLoading.value = true
  try {
    calendarEntries.value = await vesselApi.getAiringSchedule()
  } catch (err) {
    pushToast('error', String(err))
  } finally {
    calendarLoading.value = false
  }
}

async function loadDiscoverWidgets(): Promise<void> {
  if (!isTauriRuntime()) return
  for (const plug of pluginDiscoverWidgets.value) {
    const mod = (plug.manifest.uiModules ?? []).find((m) => m.slot === 'discover_widget')
    if (!mod) continue
    const key = `${plug.manifest.id}::${mod.id}`
    if (widgetDocs.value[key]) continue
    try {
      const doc = await vesselApi.renderPluginUiModule(plug.manifest.id, mod.id)
      widgetDocs.value = { ...widgetDocs.value, [key]: doc }
    } catch {
      widgetDocs.value = { ...widgetDocs.value, [key]: null }
    }
  }
}

function handleWidgetAction(pluginId: string, action: Record<string, unknown>): void {
  const kind = String(action.kind ?? '')
  if (kind === 'open_details' && typeof action.nativeId === 'string') {
    void router.push({ name: 'details', params: { pluginId, nativeId: action.nativeId } })
  } else if (kind === 'show_toast' && typeof action.message === 'string') {
    pushToast('info', action.message)
  }
}

function openExternalItem(nativeId: string): void {
  void router.push({
    name: 'details',
    params: { pluginId: 'titles-container', nativeId },
  })
}

function formatAiringTime(epochMs: number): string {
  const d = new Date(epochMs)
  return d.toLocaleString(undefined, { weekday: 'short', month: 'short', day: 'numeric', hour: '2-digit', minute: '2-digit' })
}

watch(activeMode, (mode) => {
  if (mode === 'catalog' && catalogItems.value.length === 0) {
    void loadExternalCatalog(true)
  } else if (mode === 'calendar' && calendarEntries.value.length === 0) {
    void loadAiringCalendar()
  }
})

async function loadData(force = false): Promise<void> {
  if (!isTauriRuntime()) return
  loading.value = true
  try {
    plugins.value = await vesselApi.listPlugins()
    const ids = vodPlugins.value.map((p) => p.manifest.id)
    if (!ids.length) return
    if (!force) {
      const cached = await vesselApi.getCachedHomeFeeds(ids).catch(() => [])
      const next: Record<string, HomeSection[]> = { ...feedsByPlugin.value }
      for (const shelf of cached) {
        if (shelf.sections?.length) next[shelf.pluginId] = shelf.sections
      }
      feedsByPlugin.value = next
    }
    const missingIds = ids.filter((id) => !feedsByPlugin.value[id]?.length)
    if (force || missingIds.length > 0) {
      const fetchIds = force ? ids : missingIds
      const fresh = await vesselApi.getHomeFeeds(fetchIds)
      const next: Record<string, HomeSection[]> = { ...feedsByPlugin.value }
      for (const shelf of fresh) {
        if (shelf.sections?.length) next[shelf.pluginId] = shelf.sections
      }
      feedsByPlugin.value = next
    }
    void loadDiscoverWidgets()
  } catch (err) {
    pushToast('error', String(err))
  } finally {
    loading.value = false
  }
}

function openDetails(item: DiscoverItem): void {
  activeMosaic.value = null
  void router.push({
    name: 'details',
    params: { pluginId: item.pluginId, nativeId: item.summary.nativeId },
  })
}

async function addToList(item: DiscoverItem): Promise<void> {
  try {
    await setMediaStatus({
      pluginId: item.pluginId,
      nativeId: item.summary.nativeId,
      mediaType: item.summary.type,
      isAnime: Boolean(item.summary.isAnime),
      title: item.summary.title,
      posterUrl: item.summary.poster,
      year: item.summary.year,
      status: 'plan_to_watch',
    })
    pushToast('info', `${item.summary.title} · ${t('discover.added_to_list')}`)
  } catch (err) {
    pushToast('error', String(err))
  }
}

function spinRoulette(): void {
  const pool = layout.value.roulettePool
  if (!pool.length || rouletteSpinning.value) return
  rouletteSpinning.value = true
  let steps = 0
  const tick = () => {
    roulettePick.value = pool[Math.floor(Math.random() * pool.length)] ?? null
    steps += 1
    if (steps < 6) {
      window.setTimeout(tick, 75)
    } else {
      rouletteSpinning.value = false
    }
  }
  tick()
}

async function patchDiscover(key: keyof typeof discoverPrefs.value, value: boolean): Promise<void> {
  uiPreferences.value.discover = {
    ...discoverPrefs.value,
    [key]: value,
  }
  try {
    await savePreferences(uiPreferences.value)
  } catch (err) {
    pushToast('error', String(err))
  }
}

onMounted(() => {
  void loadData(false)
  if (typeof route.query.q === 'string' && route.query.q.trim()) {
    void runDiscoverSearch(route.query.q.trim())
  }
})
</script>

<template>
  <div class="discover-page v-page-container">
    <header class="discover-header">
      <div>
        <h1 class="v-page-title">
          <Compass :size="24" aria-hidden="true" />
          {{ t('discover.title') }}
        </h1>
        <p class="v-muted">{{ t('discover.subtitle') }}</p>
      </div>
      <div class="discover-header-actions">
        <button type="button" class="v-btn v-btn-sm" :disabled="loading" @click="loadData(true)">
          <RefreshCw :size="14" :class="{ spin: loading }" aria-hidden="true" />
        </button>
        <button type="button" class="v-btn v-btn-sm" @click="showBlocksModal = true">
          <SlidersHorizontal :size="14" aria-hidden="true" />
          {{ t('discover.blocks_settings') }}
        </button>
      </div>
    </header>

    <!-- Unified Search Bar -->
    <template v-if="discoverPrefs.showSearchBar">
      <form class="v-card search-bar" @submit.prevent="runDiscoverSearch()">
        <button
          v-if="showSearchResults"
          type="button"
          class="v-btn search-back-btn"
          :aria-label="t('common.back')"
          :title="t('common.back')"
          @click="clearDiscoverSearch"
        >
          <ArrowLeft :size="16" aria-hidden="true" />
          <span>{{ t('common.back') }}</span>
        </button>
        <input
          v-model="searchInput"
          type="search"
          name="searchQuery"
          autocomplete="off"
          :aria-label="t('common.search')"
          class="v-input"
          :placeholder="t('search.placeholder')"
          @input="onSearchInput"
        />
        <select
          v-if="vodPlugins.length"
          :value="selectedPluginId ?? ''"
          aria-label="Filter by plugin"
          class="v-select search-plugin-select"
          @change="onPluginSelectChange"
        >
          <option value="">{{ t('search.all_plugins') }}</option>
          <option v-for="p in vodPlugins" :key="p.manifest.id" :value="p.manifest.id">
            {{ p.manifest.name }}
          </option>
        </select>
        <button type="submit" class="v-btn v-btn-primary" :disabled="isSearching">
          <Loader2 v-if="isSearching" :size="15" class="spin" aria-hidden="true" />
          <Search v-else :size="15" aria-hidden="true" />
          <span>{{ isSearching ? t('search.searching') : t('common.search') }}</span>
        </button>
        <button v-if="isSearching" type="button" class="v-btn" @click="stopDiscoverSearch">
          <X :size="15" aria-hidden="true" /> {{ t('common.cancel') }}
        </button>
      </form>

      <div v-if="isSearching" class="search-progress-bar" aria-hidden="true" />

      <!-- Recent Searches card -->
      <div
        v-if="!showSearchResults && (uiPreferences.searchHistory?.length ?? 0) > 0"
        class="v-card history-card"
      >
        <div class="history-head">
          <span class="history-title">
            <History :size="15" aria-hidden="true" />
            {{ t('search.recent_searches') }}
          </span>
          <button type="button" class="v-btn v-btn-sm" @click="clearHistoryTerms">
            <Trash2 :size="13" aria-hidden="true" /> {{ t('search.clear_history') }}
          </button>
        </div>
        <div class="history-chips">
          <div v-for="term in (uiPreferences.searchHistory ?? []).slice(0, 10)" :key="term" class="history-chip">
            <button type="button" class="history-chip-trigger" @click="runDiscoverSearch(term)">
              {{ term }}
            </button>
            <button
              type="button"
              class="history-chip-remove"
              :aria-label="t('common.remove')"
              @click="removeHistoryTerm(term)"
            >
              <X :size="12" aria-hidden="true" />
            </button>
          </div>
        </div>
      </div>

      <!-- Popular Searches card -->
      <div
        v-if="!showSearchResults && uiPreferences.showSearchTrends !== false"
        class="v-card history-card"
      >
        <div class="history-head">
          <span class="history-title">
            <Search :size="15" aria-hidden="true" />
            {{ t('search.trending_title') }}
          </span>
        </div>
        <div class="history-chips">
          <div v-for="term in TRENDING_TERMS" :key="`trend-${term}`" class="history-chip">
            <button type="button" class="history-chip-trigger" @click="runDiscoverSearch(term)">
              {{ term }}
            </button>
          </div>
        </div>
      </div>
    </template>

    <!-- Type filters + compact right-aligned mode icon switcher below Popular Searches -->
    <div class="discover-controls-row">
      <div
        v-if="activeMode === 'editorial' || showSearchResults"
        class="type-pills"
        role="group"
        aria-label="Filter by media type"
      >
        <button
          v-for="tf in (['all', 'movie', 'series', 'anime'] as const)"
          :key="tf"
          type="button"
          class="v-btn v-btn-sm"
          :class="{ 'v-btn-primary': typeFilter === tf }"
          @click="typeFilter = tf"
        >
          {{ t(`discover.type_${tf}`) }}
        </button>
      </div>
      <div v-else />

      <div v-if="!showSearchResults" class="discover-mode-icons" role="tablist" :aria-label="t('discover.title')">
        <button
          type="button"
          role="tab"
          class="mode-icon-btn"
          :class="{ 'is-active': activeMode === 'editorial' }"
          :aria-selected="activeMode === 'editorial'"
          :aria-label="t('discover.mode_editorial')"
          :title="t('discover.mode_editorial')"
          @click="activeMode = 'editorial'"
        >
          <Sparkles :size="15" aria-hidden="true" />
        </button>
        <button
          type="button"
          role="tab"
          class="mode-icon-btn"
          :class="{ 'is-active': activeMode === 'catalog' }"
          :aria-selected="activeMode === 'catalog'"
          :aria-label="t('discover.mode_catalog')"
          :title="t('discover.mode_catalog')"
          @click="activeMode = 'catalog'"
        >
          <LayoutGrid :size="15" aria-hidden="true" />
        </button>
        <button
          type="button"
          role="tab"
          class="mode-icon-btn"
          :class="{ 'is-active': activeMode === 'calendar' }"
          :aria-selected="activeMode === 'calendar'"
          :aria-label="t('discover.mode_calendar')"
          :title="t('discover.mode_calendar')"
          @click="activeMode = 'calendar'"
        >
          <Calendar :size="15" aria-hidden="true" />
        </button>
      </div>
    </div>

    <!-- Mode 2: External Filtered Catalog (TMDB / Cinemeta / AniList) -->
    <section v-if="!showSearchResults && activeMode === 'catalog'" class="discover-block">
      <div class="v-card catalog-filter-bar">
        <select v-model="catalogMediaType" class="v-select" @change="loadExternalCatalog(true)">
          <option value="movie">{{ t('discover.type_movie') }}</option>
          <option value="series">{{ t('discover.type_series') }}</option>
          <option value="anime">{{ t('discover.type_anime') }}</option>
        </select>
        <select v-model="catalogGenre" class="v-select" @change="loadExternalCatalog(true)">
          <option value="">{{ t('discover.all_genres') }}</option>
          <option v-for="g in CATALOG_GENRES" :key="g" :value="g">{{ g }}</option>
        </select>
        <select v-model="extCatalogSort" class="v-select" @change="loadExternalCatalog(true)">
          <option value="popular">{{ t('discover.sort_popular') }}</option>
          <option value="rating">{{ t('discover.sort_rating') }}</option>
          <option value="latest">{{ t('discover.sort_latest') }}</option>
        </select>
        <input
          v-model="catalogYear"
          type="number"
          min="1950"
          max="2030"
          class="v-input"
          style="max-width: 110px;"
          :placeholder="t('discover.filter_year')"
          @change="loadExternalCatalog(true)"
        />
        <select v-model.number="catalogMinRating" class="v-select" @change="loadExternalCatalog(true)">
          <option :value="0">{{ t('discover.any_rating') }}</option>
          <option v-for="r in [5, 6, 7, 8]" :key="r" :value="r">{{ r }}+ ★</option>
        </select>
        <span v-if="catalogSource" class="v-badge">{{ catalogSource.toUpperCase() }}</span>
      </div>
      <div v-if="catalogLoading && !catalogItems.length" class="discover-empty v-card">
        <Loader2 :size="20" class="spin" />
        <p class="v-muted">{{ t('common.loading') }}</p>
      </div>
      <div v-else class="catalog-grid">
        <MediaCard
          v-for="item in catalogItems"
          :key="item.canonicalId"
          :item="{
            nativeId: item.nativeId,
            pluginId: 'titles-container',
            title: item.title,
            type: item.mediaType,
            isAnime: item.isAnime,
            poster: item.poster,
            year: item.year,
            rating: item.rating,
          }"
          :cards="uiPreferences.cards"
          :on-open="() => openExternalItem(item.nativeId)"
        />
      </div>
      <div v-if="catalogHasMore" style="display: flex; justify-content: center; margin-top: 12px;">
        <button
          type="button"
          class="v-btn v-btn-primary"
          :disabled="catalogLoading"
          @click="catalogPage += 1; loadExternalCatalog(false)"
        >
          <Loader2 v-if="catalogLoading" :size="14" class="spin" />
          {{ t('discover.load_more') }}
        </button>
      </div>
    </section>

    <!-- Mode 3: Weekly Airing Calendar -->
    <section v-if="!showSearchResults && activeMode === 'calendar'" class="discover-block">
      <div v-if="calendarLoading" class="discover-empty v-card">
        <Loader2 :size="20" class="spin" />
        <p class="v-muted">{{ t('common.loading') }}</p>
      </div>
      <div v-else-if="!calendarEntries.length" class="discover-empty v-card">
        <Calendar :size="28" class="v-muted" />
        <p class="v-muted">{{ t('common.empty') }}</p>
      </div>
      <div v-else class="calendar-grid">
        <article
          v-for="entry in calendarEntries"
          :key="entry.id"
          class="v-card calendar-card"
          @click="openExternalItem(entry.nativeId)"
        >
          <img v-if="entry.poster" :src="entry.poster" :alt="entry.title" loading="lazy" class="calendar-poster" />
          <div class="calendar-meta">
            <strong>{{ entry.title }}</strong>
            <span v-if="entry.episode" class="v-badge v-badge-accent">EP {{ entry.episode }}</span>
            <span class="v-muted" style="font-size: 0.78rem;">{{ formatAiringTime(entry.airingAtEpochMs) }}</span>
          </div>
        </article>
      </div>
    </section>

    <!-- Live Search Results (replaces Discover while searching) -->
    <div v-if="showSearchResults" class="discover-search-results">
      <div v-if="isSearching && !searchBucketEntries.length" class="v-card discover-empty">
        <Loader2 :size="22" class="spin" aria-hidden="true" />
        <p class="v-muted">{{ t('search.searching') }}</p>
      </div>
      <div v-else-if="!searchBucketEntries.length" class="v-card discover-empty">
        <p class="v-muted">{{ t('search.empty') }}</p>
      </div>
      <section v-for="[pid, items] in searchBucketEntries" :key="pid" class="discover-block">
        <h3>{{ pluginNameFor(pid) }} ({{ items.length }})</h3>
        <div class="catalog-grid">
          <MediaCard
            v-for="item in items"
            :key="`${pid}:${item.nativeId}`"
            :item="{ ...item, pluginId: item.pluginId ?? pid }"
            :cards="uiPreferences.cards"
            :on-open="() => router.push({ name: 'details', params: { pluginId: pid, nativeId: item.nativeId } })"
          />
        </div>
      </section>
    </div>

    <template v-else-if="activeMode === 'editorial'">
    <div v-if="!layout.roulettePool.length" class="v-card discover-empty">
      <Loader2 v-if="loading" :size="24" class="spin" aria-hidden="true" />
      <p class="v-muted">{{ loading ? t('discover.loading') : t('discover.empty') }}</p>
    </div>

    <template v-else>
      <!-- 1. Editorial Spotlight (Clean modern backdrop) -->
      <section
        v-if="discoverPrefs.showSpotlight && activeSpotlight"
        class="spotlight-card"
        @click="openDetails(activeSpotlight)"
      >
        <img
          v-if="activeSpotlight.summary.poster"
          :src="activeSpotlight.summary.poster"
          :alt="activeSpotlight.summary.title"
          class="spotlight-bg spotlight-bg-ambient"
        />
        <div class="spotlight-scrim" aria-hidden="true" />
        <span class="spotlight-badge">{{ t('discover.spotlight_badge') }}</span>
        <div class="spotlight-body">
          <h2>{{ activeSpotlight.summary.title }}</h2>
          <div class="spotlight-meta">
            <span>{{ activeSpotlight.pluginName }}</span>
            <span v-if="activeSpotlight.summary.year">· {{ activeSpotlight.summary.year }}</span>
            <span v-if="activeSpotlight.summary.rating" class="meta-rating">
              <Star :size="13" fill="currentColor" aria-hidden="true" />
              {{ activeSpotlight.summary.rating.toFixed(1) }}
            </span>
          </div>
          <div class="spotlight-actions" @click.stop>
            <button type="button" class="v-btn v-btn-primary" @click="openDetails(activeSpotlight)">
              <Play :size="15" fill="currentColor" aria-hidden="true" />
              {{ t('discover.view_details') }}
            </button>
            <button type="button" class="v-btn" @click="addToList(activeSpotlight)">
              <Plus :size="15" aria-hidden="true" />
              {{ t('discover.add_to_list') }}
            </button>
            <div v-if="layout.spotlights.length > 1" class="spotlight-dots">
              <button
                v-for="(_, idx) in layout.spotlights"
                :key="idx"
                type="button"
                class="dot-btn"
                :class="{ active: idx === spotlightIndex }"
                :aria-label="`Spotlight ${idx + 1}`"
                @click="spotlightIndex = idx"
              />
            </div>
          </div>
        </div>
      </section>

      <!-- 2. Asymmetric Bento Grid -->
      <section v-if="discoverPrefs.showBento && layout.bentoItems.length >= 3" class="discover-block">
        <h3>{{ t('discover.bento_title') }}</h3>
        <div class="bento-grid">
          <article
            v-for="(item, idx) in layout.bentoItems"
            :key="item.key"
            class="bento-tile"
            :class="{ 'is-lead': idx === 0 }"
            @click="openDetails(item)"
          >
            <img v-if="item.summary.poster" :src="item.summary.poster" :alt="item.summary.title" loading="lazy" />
            <div class="bento-scrim" aria-hidden="true" />
            <div class="bento-copy">
              <span v-if="idx === 0" class="bento-plugin">{{ item.pluginName }}</span>
              <strong>{{ item.summary.title }}</strong>
            </div>
          </article>
        </div>
      </section>

      <!-- 3. Top 10 Ranked Rail -->
      <section v-if="discoverPrefs.showTop10 && layout.top10.length" class="discover-block">
        <h3>{{ t('discover.top10_title') }}</h3>
        <div class="top10-rail">
          <article
            v-for="(item, idx) in layout.top10"
            :key="item.key"
            class="top10-card"
            @click="openDetails(item)"
          >
            <span class="top10-rank">{{ idx + 1 }}</span>
            <div class="top10-poster">
              <img v-if="item.summary.poster" :src="item.summary.poster" :alt="item.summary.title" loading="lazy" />
              <div class="top10-scrim" aria-hidden="true" />
              <strong class="top10-title">{{ item.summary.title }}</strong>
            </div>
          </article>
        </div>
      </section>

      <!-- 4. Surprise Roulette -->
      <section v-if="discoverPrefs.showRoulette && layout.roulettePool.length" class="roulette-card">
        <img
          v-if="(roulettePick ?? layout.roulettePool[0])?.summary.poster"
          :src="(roulettePick ?? layout.roulettePool[0]).summary.poster"
          :alt="(roulettePick ?? layout.roulettePool[0]).summary.title"
          class="roulette-poster"
          :class="{ spinning: rouletteSpinning }"
          @click="openDetails(roulettePick ?? layout.roulettePool[0])"
        />
        <div class="roulette-copy">
          <span class="roulette-eyebrow">
            <Dices :size="15" aria-hidden="true" />
            {{ t('discover.roulette_title') }}
          </span>
          <h3>{{ (roulettePick ?? layout.roulettePool[0]).summary.title }}</h3>
          <p class="v-muted">
            {{ (roulettePick ?? layout.roulettePool[0]).pluginName }}
            <template v-if="(roulettePick ?? layout.roulettePool[0]).summary.year">
              · {{ (roulettePick ?? layout.roulettePool[0]).summary.year }}
            </template>
          </p>
          <div class="roulette-actions">
            <button type="button" class="v-btn v-btn-primary" :disabled="rouletteSpinning" @click="spinRoulette">
              <Dices :size="15" aria-hidden="true" />
              {{ roulettePick ? t('discover.roulette_again') : t('discover.roulette_spin') }}
            </button>
            <button type="button" class="v-btn" @click="openDetails(roulettePick ?? layout.roulettePool[0])">
              {{ t('discover.view_details') }}
            </button>
            <button type="button" class="v-btn" @click="addToList(roulettePick ?? layout.roulettePool[0])">
              <Plus :size="15" aria-hidden="true" />
              {{ t('discover.add_to_list') }}
            </button>
          </div>
        </div>
      </section>

      <!-- 5. Glassmorphism Catalog Mosaics -->
      <section v-if="discoverPrefs.showCatalogMosaics && layout.mosaics.length" class="discover-block">
        <h3>{{ t('discover.mosaics_title') }}</h3>
        <div class="mosaic-rail">
          <article
            v-for="mosaic in layout.mosaics"
            :key="mosaic.id"
            class="mosaic-card"
            @click="activeMosaic = mosaic; catalogQuery = ''; catalogSort = 'default'"
          >
            <div class="mosaic-copy">
              <span class="mosaic-plugin">{{ mosaic.pluginName }}</span>
              <strong>{{ mosaic.sectionTitle }}</strong>
              <span class="v-muted">{{ t('discover.mosaics_items', { count: String(mosaic.items.length) }) }}</span>
            </div>
            <div class="mosaic-collage" aria-hidden="true">
              <img
                v-for="(url, i) in mosaic.previewPosters"
                :key="url"
                :src="url"
                alt=""
                loading="lazy"
                :style="{ transform: `translateX(-${i * 18}px) rotate(${(i - 1) * -7}deg)` }"
              />
            </div>
          </article>
        </div>
      </section>

      <!-- 6. Plugin Studio UI DSL Discover Widgets -->
      <section v-if="discoverPrefs.showPluginWidgets && pluginDiscoverWidgets.length" class="discover-block">
        <h3>{{ t('discover.plugin_modules') }}</h3>
        <div class="widget-list">
          <template v-for="plug in pluginDiscoverWidgets" :key="plug.manifest.id">
            <template v-for="mod in (plug.manifest.uiModules ?? []).filter((m) => m.slot === 'discover_widget')" :key="mod.id">
              <div class="v-card widget-item">
                <PluginDslRenderer
                  v-if="widgetDocs[`${plug.manifest.id}::${mod.id}`]"
                  :node="widgetDocs[`${plug.manifest.id}::${mod.id}`]!.root"
                  :plugin-id="plug.manifest.id"
                  :module-id="mod.id"
                  @refresh="loadDiscoverWidgets"
                />
                <template v-else>
                  <strong>{{ plug.manifest.name }}</strong>
                  <span class="widget-tag">{{ mod.title || mod.id }}</span>
                </template>
              </div>
            </template>
          </template>
        </div>
      </section>
    </template>
    </template>

    <!-- Blocks Toggle Modal -->
    <div v-if="showBlocksModal" class="discover-modal-backdrop" @click.self="showBlocksModal = false">
      <div class="discover-modal-card" role="dialog" aria-modal="true">
        <div class="modal-head">
          <h3>{{ t('discover.blocks_settings') }}</h3>
          <button type="button" class="v-btn v-btn-sm" @click="showBlocksModal = false">
            <X :size="15" aria-hidden="true" />
          </button>
        </div>
        <div class="v-setting-row" v-for="row in ([
          ['showSearchBar', 'settings.discover_show_search_bar'],
          ['showSpotlight', 'discover.block_spotlight'],
          ['showBento', 'discover.block_bento'],
          ['showTop10', 'discover.block_top10'],
          ['showCatalogMosaics', 'discover.block_mosaics'],
          ['showRoulette', 'discover.block_roulette'],
          ['showPluginWidgets', 'discover.block_plugin_widgets'],
        ] as const)" :key="row[0]">
          <span>{{ t(row[1]) }}</span>
          <label class="v-switch">
            <input
              type="checkbox"
              class="v-switch-input"
              :checked="discoverPrefs[row[0]]"
              @change="patchDiscover(row[0], ($event.target as HTMLInputElement).checked)"
            />
            <span class="v-switch-track" aria-hidden="true" />
          </label>
        </div>
      </div>
    </div>

    <!-- Catalog Full Grid Modal -->
    <div v-if="activeMosaic" class="discover-modal-backdrop" @click.self="activeMosaic = null">
      <div class="catalog-modal-card" role="dialog" aria-modal="true">
        <div class="modal-head">
          <div style="display: flex; align-items: center; gap: 10px;">
            <button type="button" class="v-btn v-btn-sm" @click="activeMosaic = null">
              <ArrowLeft :size="15" aria-hidden="true" />
            </button>
            <div>
              <h3 style="margin: 0">{{ activeMosaic.sectionTitle }}</h3>
              <span class="v-muted" style="font-size: 12px">{{ activeMosaic.pluginName }}</span>
            </div>
          </div>
          <button type="button" class="v-btn v-btn-sm" @click="activeMosaic = null">
            <X :size="15" aria-hidden="true" />
          </button>
        </div>
        <div class="catalog-controls">
          <input
            v-model="catalogQuery"
            type="search"
            class="v-input"
            :placeholder="t('discover.catalog_filter')"
          />
          <div class="chip-strip">
            <button
              v-for="s in (['default', 'rating', 'year'] as const)"
              :key="s"
              type="button"
              class="capsule-chip small"
              :class="{ active: catalogSort === s }"
              @click="catalogSort = s"
            >
              {{ t(`discover.sort_${s}`) }}
            </button>
          </div>
        </div>
        <div class="catalog-grid">
          <article
            v-for="item in filteredMosaicItems"
            :key="item.key"
            class="catalog-tile"
            @click="openDetails(item)"
          >
            <div class="catalog-poster">
              <img v-if="item.summary.poster" :src="item.summary.poster" :alt="item.summary.title" loading="lazy" />
            </div>
            <span class="catalog-title">{{ item.summary.title }}</span>
          </article>
        </div>
      </div>
    </div>
  </div>
</template>

<style scoped>
.discover-page {
  display: flex;
  flex-direction: column;
  gap: 18px;
  padding-bottom: 42px;
}
.discover-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
}
.discover-header h1 {
  display: flex;
  align-items: center;
  gap: 10px;
  margin: 0;
}
.discover-header-actions {
  display: flex;
  gap: 8px;
}
.discover-controls-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  flex-wrap: wrap;
}
.discover-mode-icons {
  display: inline-flex;
  align-items: center;
  gap: 2px;
  padding: 2px;
  margin-left: auto;
  border-radius: 10px;
  background: var(--vessel-bg-surface);
  border: 1px solid color-mix(in srgb, var(--vessel-border) 65%, transparent);
}
.mode-icon-btn {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 30px;
  height: 30px;
  padding: 0;
  border: none;
  border-radius: 8px;
  background: transparent;
  color: var(--vessel-text-muted);
  cursor: pointer;
  transition: background-color 140ms ease, color 140ms ease;
}
.mode-icon-btn:hover {
  color: var(--vessel-text-primary);
  background: color-mix(in srgb, var(--vessel-text-primary) 8%, transparent);
}
.mode-icon-btn.is-active {
  color: var(--vessel-btn-primary-fg);
  background: var(--vessel-btn-primary-bg);
}
.catalog-filter-bar {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  align-items: center;
  padding: 12px;
}
.calendar-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(260px, 1fr));
  gap: 12px;
}
.calendar-card {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 10px;
  cursor: pointer;
}
.calendar-poster {
  width: 52px;
  height: 76px;
  object-fit: cover;
  border-radius: 8px;
  flex-shrink: 0;
}
.calendar-meta {
  display: flex;
  flex-direction: column;
  gap: 4px;
  min-width: 0;
}
.spotlight-bg-ambient {
  object-position: center 22%;
  filter: brightness(0.86) saturate(1.1);
  transform: scale(1.02);
  transition: transform 0.6s ease, filter 0.35s ease;
}
.spotlight-card:hover .spotlight-bg-ambient {
  transform: scale(1.04);
  filter: brightness(0.92) saturate(1.15);
}
.search-bar {
  display: flex;
  flex-wrap: wrap;
  gap: 0.6rem;
  align-items: center;
}
.search-bar .v-input {
  flex: 1;
  min-width: 240px;
}
.search-plugin-select {
  width: auto;
  min-width: 175px;
  max-width: 240px;
}
.search-progress-bar {
  height: 2.5px;
  border-radius: 999px;
  background: linear-gradient(
    90deg,
    transparent 0%,
    var(--vessel-accent) 45%,
    var(--vessel-accent-secondary) 75%,
    transparent 100%
  );
  background-size: 200% 100%;
  animation: discoverProgressSlide 1.05s linear infinite;
}
@keyframes discoverProgressSlide {
  0% { background-position: 120% 0; }
  100% { background-position: -80% 0; }
}
.type-pills {
  display: flex;
  gap: 0.45rem;
  flex-wrap: wrap;
}
.history-card {
  display: flex;
  flex-direction: column;
  gap: 0.7rem;
}
.history-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 0.75rem;
}
.history-title {
  display: inline-flex;
  align-items: center;
  gap: 0.45rem;
  font-weight: 600;
  font-size: 0.92rem;
  color: var(--vessel-text-primary);
}
.history-chips {
  display: flex;
  flex-wrap: wrap;
  gap: 0.45rem;
}
.history-chip {
  display: inline-flex;
  align-items: center;
  border: 1px solid var(--vessel-border-strong);
  background: var(--vessel-bg-elevated);
  border-radius: 999px;
  overflow: hidden;
  transition: border-color 0.15s ease, background 0.15s ease;
}
.history-chip:hover {
  border-color: var(--vessel-accent);
  background: color-mix(in srgb, var(--vessel-accent) 12%, var(--vessel-bg-elevated));
}
.history-chip-trigger {
  border: 0;
  background: transparent;
  color: var(--vessel-text-primary);
  padding: 0.34rem 0.6rem 0.34rem 0.8rem;
  font-size: 0.84rem;
  cursor: pointer;
}
.history-chip-trigger:hover {
  color: var(--vessel-accent);
}
.history-chip-remove {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  border: 0;
  background: transparent;
  color: var(--vessel-text-muted);
  padding: 0.34rem 0.6rem 0.34rem 0.25rem;
  cursor: pointer;
}
.history-chip-remove:hover {
  color: var(--vessel-danger);
}
.chip-strip {
  display: flex;
  flex-wrap: nowrap;
  gap: 8px;
  overflow-x: auto;
  padding-bottom: 4px;
}
.capsule-chip {
  flex-shrink: 0;
  padding: 7px 14px;
  border-radius: 999px;
  border: 1px solid var(--vessel-border-strong);
  background: var(--vessel-bg-elevated);
  color: var(--vessel-text-primary);
  font-size: 13px;
  font-weight: 500;
  cursor: pointer;
  transition: border-color 0.15s ease, background 0.15s ease, color 0.15s ease;
}
.capsule-chip:hover {
  border-color: var(--vessel-accent);
}
.capsule-chip.small {
  padding: 5px 12px;
  font-size: 12px;
}
.capsule-chip.active {
  background: color-mix(in srgb, var(--vessel-accent) 22%, var(--vessel-bg-surface));
  border-color: var(--vessel-accent);
  color: var(--vessel-accent);
  font-weight: 600;
}
.discover-empty {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 10px;
  padding: 40px;
}
.spotlight-card {
  position: relative;
  height: 320px;
  border-radius: 20px;
  overflow: hidden;
  border: 1px solid color-mix(in srgb, var(--vessel-accent) 28%, var(--vessel-border));
  cursor: pointer;
}
.spotlight-bg {
  position: absolute;
  inset: 0;
  width: 100%;
  height: 100%;
  object-fit: cover;
}
.spotlight-scrim {
  position: absolute;
  inset: 0;
  background:
    linear-gradient(90deg, rgba(9, 9, 11, 0.88) 0%, rgba(9, 9, 11, 0.54) 44%, rgba(9, 9, 11, 0.14) 76%, rgba(9, 9, 11, 0.06) 100%),
    linear-gradient(180deg, rgba(9, 9, 11, 0.16) 0%, rgba(9, 9, 11, 0.06) 44%, rgba(9, 9, 11, 0.86) 100%);
}
.spotlight-badge {
  position: absolute;
  top: 16px;
  left: 16px;
  padding: 5px 12px;
  border-radius: 999px;
  background: var(--vessel-accent);
  color: #09090b;
  font-size: 11px;
  font-weight: 800;
}
.spotlight-body {
  position: absolute;
  inset-inline: 22px;
  bottom: 20px;
  display: flex;
  flex-direction: column;
  gap: 8px;
  color: #fff;
}
.spotlight-body h2 {
  margin: 0;
  font-size: 28px;
  font-weight: 800;
}
.spotlight-meta {
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 13px;
  color: rgba(255, 255, 255, 0.85);
}
.meta-rating {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  color: #facc15;
  font-weight: 600;
}
.spotlight-actions {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-top: 4px;
}
.spotlight-dots {
  margin-left: auto;
  display: flex;
  gap: 6px;
}
.dot-btn {
  width: 8px;
  height: 8px;
  border-radius: 999px;
  border: none;
  background: rgba(255, 255, 255, 0.4);
  cursor: pointer;
  padding: 0;
}
.dot-btn.active {
  width: 22px;
  background: var(--vessel-accent);
}
.discover-block h3 {
  margin: 0 0 10px;
  font-size: 17px;
  font-weight: 700;
}
.bento-grid {
  display: grid;
  grid-template-columns: 1.4fr 1fr 1fr;
  grid-template-rows: 155px 155px;
  gap: 12px;
}
.bento-tile {
  position: relative;
  border-radius: 16px;
  overflow: hidden;
  background: var(--vessel-bg-surface);
  cursor: pointer;
}
.bento-tile.is-lead {
  grid-row: 1 / span 2;
}
.bento-tile img {
  width: 100%;
  height: 100%;
  object-fit: cover;
  transition: transform 0.25s ease;
}
.bento-tile:hover img {
  transform: scale(1.04);
}
.bento-scrim {
  position: absolute;
  inset: 0;
  background: linear-gradient(180deg, transparent 35%, rgba(0, 0, 0, 0.88) 100%);
}
.bento-copy {
  position: absolute;
  inset-inline: 12px;
  bottom: 10px;
  display: flex;
  flex-direction: column;
  gap: 2px;
  color: #fff;
}
.bento-plugin {
  font-size: 11px;
  color: var(--vessel-accent);
  font-weight: 600;
}
.top10-rail {
  display: flex;
  gap: 16px;
  overflow-x: auto;
  padding-bottom: 6px;
}
.top10-card {
  position: relative;
  width: 184px;
  height: 204px;
  flex-shrink: 0;
  cursor: pointer;
}
.top10-rank {
  position: absolute;
  left: 0;
  bottom: -6px;
  font-size: 98px;
  font-weight: 900;
  line-height: 1;
  color: color-mix(in srgb, var(--vessel-accent) 30%, transparent);
  user-select: none;
}
.top10-poster {
  position: absolute;
  right: 0;
  top: 0;
  width: 132px;
  height: 196px;
  border-radius: 12px;
  overflow: hidden;
  background: var(--vessel-bg-elevated);
}
.top10-poster img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}
.top10-scrim {
  position: absolute;
  inset: 0;
  background: linear-gradient(180deg, transparent 55%, rgba(0, 0, 0, 0.88) 100%);
}
.top10-title {
  position: absolute;
  inset-inline: 8px;
  bottom: 8px;
  font-size: 12px;
  color: #fff;
}
.roulette-card {
  display: flex;
  align-items: center;
  gap: 18px;
  padding: 18px;
  border-radius: 18px;
  border: 1px solid color-mix(in srgb, var(--vessel-accent) 35%, var(--vessel-border));
  background: linear-gradient(90deg, color-mix(in srgb, var(--vessel-accent) 14%, var(--vessel-bg-surface)), var(--vessel-bg-surface));
}
.roulette-poster {
  width: 96px;
  height: 138px;
  object-fit: cover;
  border-radius: 10px;
  cursor: pointer;
  flex-shrink: 0;
  transition: opacity 0.12s ease;
}
.roulette-poster.spinning {
  opacity: 0.5;
}
.roulette-copy {
  display: flex;
  flex-direction: column;
  gap: 6px;
}
.roulette-eyebrow {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  font-size: 12px;
  font-weight: 700;
  color: var(--vessel-accent);
}
.roulette-copy h3 {
  margin: 0;
  font-size: 20px;
}
.roulette-actions {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  margin-top: 4px;
}
.mosaic-rail {
  display: flex;
  gap: 14px;
  overflow-x: auto;
  padding-bottom: 6px;
}
.mosaic-card {
  display: flex;
  align-items: center;
  justify-content: space-between;
  width: 300px;
  height: 152px;
  padding: 16px;
  border-radius: 18px;
  flex-shrink: 0;
  border: 1px solid var(--vessel-border-strong);
  background: color-mix(in srgb, var(--vessel-bg-surface) 92%, var(--vessel-bg-elevated));
  backdrop-filter: blur(12px);
  cursor: pointer;
  overflow: hidden;
}
.mosaic-copy {
  display: flex;
  flex-direction: column;
  gap: 4px;
  max-width: 58%;
}
.mosaic-plugin {
  font-size: 11px;
  color: var(--vessel-accent);
  font-weight: 600;
}
.mosaic-collage {
  position: relative;
  width: 90px;
  height: 100px;
}
.mosaic-collage img {
  position: absolute;
  right: 0;
  top: 6px;
  width: 62px;
  height: 90px;
  object-fit: cover;
  border-radius: 8px;
  box-shadow: 0 6px 18px rgba(0, 0, 0, 0.45);
}
.widget-list {
  display: flex;
  flex-direction: column;
  gap: 8px;
}
.widget-item {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding: 12px 16px;
}
.widget-tag {
  font-size: 11px;
  color: var(--vessel-accent);
}
.discover-modal-backdrop {
  position: fixed;
  inset: 0;
  z-index: 95;
  background: rgba(0, 0, 0, 0.72);
  backdrop-filter: blur(8px);
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 20px;
}
.discover-modal-card {
  width: min(460px, 94vw);
  border-radius: 18px;
  background: var(--vessel-bg-elevated);
  border: 1px solid var(--vessel-border-strong);
  box-shadow: 0 24px 64px rgba(0, 0, 0, 0.65);
  color: var(--vessel-text-primary);
  padding: 20px;
  display: flex;
  flex-direction: column;
  gap: 12px;
}
.catalog-modal-card {
  width: min(960px, 96vw);
  max-height: 88vh;
  border-radius: 18px;
  background: var(--vessel-bg-surface);
  border: 1px solid var(--vessel-border-strong);
  box-shadow: 0 24px 64px rgba(0, 0, 0, 0.65);
  color: var(--vessel-text-primary);
  padding: 20px;
  display: flex;
  flex-direction: column;
  gap: 14px;
}
.modal-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
}
.modal-head h3 {
  margin: 0;
  font-size: 17px;
  font-weight: 700;
}
.catalog-controls {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
  align-items: center;
}
.catalog-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(144px, 1fr));
  gap: 14px;
  overflow-y: auto;
  padding-right: 4px;
}
.catalog-tile {
  display: flex;
  flex-direction: column;
  gap: 6px;
  cursor: pointer;
}
.catalog-poster {
  aspect-ratio: 2 / 3;
  border-radius: 10px;
  overflow: hidden;
  background: var(--vessel-bg-elevated);
}
.catalog-poster img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}
.catalog-title {
  font-size: 12.5px;
  font-weight: 500;
  color: var(--vessel-text-primary);
}
.spin {
  animation: discover-spin 0.9s linear infinite;
}
@keyframes discover-spin {
  to {
    transform: rotate(360deg);
  }
}
.discover-search-results {
  display: flex;
  flex-direction: column;
  gap: 18px;
}
@media (max-width: 820px) {
  .bento-grid {
    grid-template-columns: 1fr 1fr;
    grid-template-rows: 200px 140px;
  }
  .bento-tile.is-lead {
    grid-column: 1 / span 2;
    grid-row: 1;
  }
}
</style>
