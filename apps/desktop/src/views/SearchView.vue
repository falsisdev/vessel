<script setup lang="ts">
import { computed, onActivated, onMounted, onUnmounted, ref, shallowRef, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ArrowLeft, ChevronDown, ChevronUp, History, Loader2, RefreshCw, RotateCcw, Search as SearchIcon, SlidersHorizontal, Trash2, X } from 'lucide-vue-next'
import { isTauriRuntime, vesselApi } from '@/api/vessel'
import VesselLogo from '@/components/brand/VesselLogo.vue'
import MediaCard from '@/components/media/MediaCard.vue'
import { useI18n } from '@/composables/useI18n'
import { useLibraryState } from '@/composables/useLibraryState'
import { usePlayerSession } from '@/composables/usePlayerSession'
import { useUiPreferences } from '@/composables/useUiPreferences'
import { pushToast, useVesselEvents } from '@/composables/useVesselEvents'
import { isLiveMediaSummary, isLiveTvPlugin, isNonCatalogPlugin } from '@/utils/liveTv'
import type { MediaSummary, PluginListEntry } from '@/types/vessel'

defineOptions({ name: 'SearchView' })

const route = useRoute()
const router = useRouter()
const { t } = useI18n()
const { uiPreferences, savePreferences } = useUiPreferences()
const { refreshLibraryState } = useLibraryState()
const { setSession } = usePlayerSession()
const { isSearching, searchBuckets, startSearch, resetSearch } = useVesselEvents()

const MAX_SEARCH_HISTORY = 10
const TRENDING_SEARCH_TERMS = [
  'Breaking Bad',
  'Interstellar',
  'Attack on Titan',
  'Dune',
  'Inception',
  'Stranger Things',
  'The Last of Us',
  'One Piece',
]
const query = shallowRef('')
const mediaTypeFilter = shallowRef('')
const selectedPluginId = shallowRef('')
const plugins = ref<PluginListEntry[]>([])
const launchingLiveKey = shallowRef('')
const showSourcesModal = shallowRef(false)
const isOffline = shallowRef(typeof navigator !== 'undefined' ? !navigator.onLine : false)

function handleSearchOffline(): void {
  isOffline.value = true
}

function handleSearchOnline(): void {
  isOffline.value = false
  void refreshPlugins()
}

function retrySearchConnection(): void {
  isOffline.value = typeof navigator !== 'undefined' ? !navigator.onLine : false
  if (!isOffline.value) {
    void refreshPlugins()
  }
}

const hasActiveSearch = computed(
  () =>
    query.value.trim().length > 0 ||
    isSearching.value ||
    Object.keys(searchBuckets.value).length > 0 ||
    mediaTypeFilter.value.length > 0 ||
    selectedPluginId.value.length > 0,
)

function resetToInitialSearch(): void {
  query.value = ''
  mediaTypeFilter.value = ''
  selectedPluginId.value = ''
  resetSearch()
}

function handleSearchInputEvent(): void {
  if (!query.value.trim()) {
    resetSearch()
  }
}

const searchHistory = computed(() => (uiPreferences.value.searchHistory ?? []).slice(0, MAX_SEARCH_HISTORY))

function recordSearchHistory(term: string): void {
  const clean = term.trim()
  if (!clean) return
  const prev = uiPreferences.value.searchHistory ?? []
  const next = [clean, ...prev.filter((item) => item.toLowerCase() !== clean.toLowerCase())].slice(
    0,
    MAX_SEARCH_HISTORY,
  )
  uiPreferences.value = { ...uiPreferences.value, searchHistory: next }
  void savePreferences(uiPreferences.value)
}

function removeHistoryItem(term: string): void {
  const next = (uiPreferences.value.searchHistory ?? []).filter((item) => item !== term)
  uiPreferences.value = { ...uiPreferences.value, searchHistory: next }
  void savePreferences(uiPreferences.value)
}

function clearSearchHistory(): void {
  uiPreferences.value = { ...uiPreferences.value, searchHistory: [] }
  void savePreferences(uiPreferences.value)
}

function applyHistorySearch(term: string): void {
  query.value = term
  void runSearch()
}

const enabledPlugins = computed(() =>
  plugins.value.filter((p) => p.enabled && !isNonCatalogPlugin(p)),
)
const searchPluginOrder = computed(() => uiPreferences.value.searchPluginOrder ?? [])
const searchExcludedSet = computed(() => new Set(uiPreferences.value.searchExcludedPluginIds ?? []))

const orderedSearchPlugins = computed(() => {
  const order = searchPluginOrder.value
  if (!order.length) return enabledPlugins.value
  const rank = new Map<string, number>()
  order.forEach((id, idx) => rank.set(id, idx))
  return [...enabledPlugins.value].sort((a, b) => {
    const ra = rank.get(a.manifest.id) ?? Number.MAX_SAFE_INTEGER
    const rb = rank.get(b.manifest.id) ?? Number.MAX_SAFE_INTEGER
    return ra - rb
  })
})

const hasCustomSearchOrder = computed(
  () => searchPluginOrder.value.length > 0 || searchExcludedSet.value.size > 0,
)

function persistSearchOrderPrefs(order: string[], excluded: string[]): void {
  uiPreferences.value = {
    ...uiPreferences.value,
    searchPluginOrder: order,
    searchExcludedPluginIds: excluded,
  }
  void savePreferences(uiPreferences.value)
}

function moveSearchPlugin(pluginId: string, delta: -1 | 1): void {
  const ids = orderedSearchPlugins.value.map((p) => p.manifest.id)
  const idx = ids.indexOf(pluginId)
  const target = idx + delta
  if (idx < 0 || target < 0 || target >= ids.length) return
  const swapped = [...ids]
  ;[swapped[idx], swapped[target]] = [swapped[target]!, swapped[idx]!]
  persistSearchOrderPrefs(swapped, [...searchExcludedSet.value])
}

function toggleSearchPluginIncluded(pluginId: string, included: boolean): void {
  const next = new Set(searchExcludedSet.value)
  if (included) {
    next.delete(pluginId)
  } else {
    next.add(pluginId)
  }
  persistSearchOrderPrefs([...searchPluginOrder.value], [...next])
}

function resetSearchSourcePrefs(): void {
  persistSearchOrderPrefs([], [])
}

const pluginMap = computed(() => {
  const m = new Map<string, PluginListEntry>()
  for (const p of plugins.value) {
    m.set(p.manifest.id, p)
  }
  return m
})

const TYPE_PILLS = [
  { value: '', labelKey: 'search.filter_all' },
  { value: 'movie', labelKey: 'search.filter_movies' },
  { value: 'series', labelKey: 'search.filter_series' },
  { value: 'anime', labelKey: 'search.filter_anime' },
]

const pluginNameMap = computed(() => {
  const m = new Map<string, string>()
  for (const p of plugins.value) {
    m.set(p.manifest.id, p.manifest.name)
  }
  return m
})

const bucketEntries = computed(() => {
  const filter = mediaTypeFilter.value
  const targetPlugin = selectedPluginId.value
  const excluded = searchExcludedSet.value
  const order = searchPluginOrder.value
  const entries = Object.entries(searchBuckets.value)
    .filter(([pluginId]) => {
      if (targetPlugin) return pluginId === targetPlugin
      return !excluded.has(pluginId)
    })
    .map(([pluginId, items]) => {
      const filtered = !filter
        ? items
        : items.filter((item) => {
            if (filter === 'movie') return item.type === 'movie'
            if (filter === 'anime') return item.isAnime === true
            if (filter === 'series') return item.type === 'series' && !item.isAnime
            return true
          })
      return [pluginId, filtered] as const
    })
    .filter(([, items]) => items.length > 0)

  if (!order.length) return entries
  const rank = new Map<string, number>()
  order.forEach((id, idx) => rank.set(id, idx))
  return [...entries].sort(([a], [b]) => {
    const ra = rank.get(a) ?? Number.MAX_SAFE_INTEGER
    const rb = rank.get(b) ?? Number.MAX_SAFE_INTEGER
    return ra - rb
  })
})

async function refreshPlugins(): Promise<void> {
  if (!isTauriRuntime()) return
  try {
    plugins.value = await vesselApi.listPlugins()
    if (
      selectedPluginId.value &&
      !plugins.value.some((p) => p.enabled && p.manifest.id === selectedPluginId.value)
    ) {
      selectedPluginId.value = ''
    }
  } catch {
    // Non-fatal
  }
}

function onPluginFilterChange(): void {
  if (query.value.trim()) {
    void runSearch()
  }
}

async function runSearch(): Promise<void> {
  const trimmed = query.value.trim()
  if (!trimmed) return
  recordSearchHistory(trimmed)
  try {
    const filters = mediaTypeFilter.value ? { mediaType: mediaTypeFilter.value } : undefined
    let targetPlugins: string[] | undefined
    if (selectedPluginId.value) {
      targetPlugins = [selectedPluginId.value]
    } else if (searchExcludedSet.value.size > 0) {
      const included = orderedSearchPlugins.value
        .filter((p) => !searchExcludedSet.value.has(p.manifest.id))
        .map((p) => p.manifest.id)
      if (!included.length) {
        resetSearch()
        return
      }
      targetPlugins = included
    }
    await startSearch(trimmed, filters, targetPlugins)
  } catch (err) {
    pushToast('error', String(err))
  }
}

function applyRouteQuerySearch(): void {
  const qParam = typeof route.query.q === 'string' ? route.query.q.trim() : ''
  if (qParam && qParam !== query.value.trim()) {
    query.value = qParam
    void runSearch()
  }
}

watch(() => route.query.q, () => {
  applyRouteQuerySearch()
})

onMounted(() => {
  void refreshPlugins()
  void refreshLibraryState()
  applyRouteQuerySearch()
  window.addEventListener('online', handleSearchOnline)
  window.addEventListener('offline', handleSearchOffline)
})

onActivated(() => {
  isOffline.value = typeof navigator !== 'undefined' ? !navigator.onLine : false
  void refreshPlugins()
  void refreshLibraryState()
  applyRouteQuerySearch()
})

onUnmounted(() => {
  window.removeEventListener('online', handleSearchOnline)
  window.removeEventListener('offline', handleSearchOffline)
})

function scrollSliderBy(el: Element | null, delta: number): void {
  if (!el) return
  el.scrollBy({ left: delta, behavior: 'smooth' })
}

async function stopSearch(): Promise<void> {
  try {
    await vesselApi.cancelSearch()
    isSearching.value = false
  } catch (err) {
    pushToast('error', String(err))
  }
}

async function handleCardOpen(pluginId: string, nativeId: string): Promise<void> {
  const items = searchBuckets.value[pluginId] ?? []
  const matched = items.find((it) => it.nativeId === nativeId)
  const plug = pluginMap.value.get(pluginId)
  const isLive = (plug ? isLiveTvPlugin(plug) : false) || (matched ? isLiveMediaSummary(matched, plug) : false)
  if (!isLive) {
    void router.push({ name: 'details', params: { pluginId, nativeId } })
    return
  }
  const key = `${pluginId}:${nativeId}`
  if (launchingLiveKey.value) return
  launchingLiveKey.value = key
  try {
    const detail = await vesselApi.getDetailsWithEnrichment(pluginId, nativeId, 'en')
    const ep = detail.episodes[0] ?? {
      streamId: nativeId,
      season: 1,
      episode: 1,
      title: matched?.title ?? detail.title,
      thumbnail: matched?.poster ?? detail.poster,
      tags: [],
    }
    const streamRes = await vesselApi.getStreams(pluginId, ep.streamId)
    if (!streamRes.streams.length) {
      pushToast('warn', t('details.no_streams'))
      return
    }
    setSession({
      pluginId,
      nativeId,
      detail: {
        ...detail,
        type: 'live',
        title: detail.title || matched?.title || nativeId,
        poster: detail.poster ?? matched?.poster,
        backdrop: detail.backdrop ?? matched?.poster,
      },
      episode: ep,
      streams: streamRes.streams,
      subtitles: streamRes.subtitles ?? [],
      activeStreamIndex: 0,
    })
    await router.push({
      name: 'player',
      params: { pluginId, nativeId },
      query: { streamId: ep.streamId },
    })
  } catch (err) {
    pushToast('error', String(err))
  } finally {
    launchingLiveKey.value = ''
  }
}

function cardItemFor(pluginId: string, item: MediaSummary): MediaSummary {
  const plug = pluginMap.value.get(pluginId)
  const forceLive = plug ? isLiveTvPlugin(plug) : false
  const nextType = forceLive ? 'live' : item.type
  if (item.pluginId === pluginId && item.type === nextType) {
    return item
  }
  return {
    ...item,
    pluginId: item.pluginId ?? pluginId,
    type: nextType,
  }
}
</script>

<template>
  <div class="search-shell">
    <div v-if="isOffline" class="offline-screen-state">
      <div class="offline-logo-wrap">
        <VesselLogo :size="72" />
      </div>
      <h1 class="offline-screen-title">{{ t('home.offline_title') }}</h1>
      <p class="v-muted offline-screen-desc">{{ t('home.offline_desc') }}</p>
      <button type="button" class="v-btn v-btn-primary" @click="retrySearchConnection">
        <RefreshCw :size="15" aria-hidden="true" />
        <span>{{ t('common.refresh') }}</span>
      </button>
    </div>

    <template v-else>
    <section class="vessel-page-hero">
      <div class="vessel-page-hero-inner">
        <div>
          <p class="vessel-eyebrow">{{ t('page_hero.search_eyebrow') }}</p>
          <h1 class="v-page-title">{{ t('search.title') }}</h1>
        </div>
        <div style="display: flex; align-items: center; gap: 0.5rem">
          <span v-if="isSearching" class="v-badge v-badge-accent searching-pill">
            <Loader2 :size="13" class="spin" aria-hidden="true" />
            <span>{{ t('search.searching') }}</span>
          </span>
        </div>
      </div>
    </section>

    <section class="search-view v-page-container">

    <form class="v-card search-bar" @submit.prevent="runSearch">
      <button
        v-if="hasActiveSearch"
        type="button"
        class="v-btn search-back-btn"
        :aria-label="t('common.back')"
        :title="t('common.back')"
        @click="resetToInitialSearch"
      >
        <ArrowLeft :size="16" aria-hidden="true" />
        <span>{{ t('common.back') }}</span>
      </button>
      <input
        v-model="query"
        type="search"
        name="searchQuery"
        autocomplete="off"
        aria-label="Search media"
        class="v-input"
        :placeholder="t('search.placeholder')"
        @search="handleSearchInputEvent"
      />
      <select
        v-if="enabledPlugins.length"
        v-model="selectedPluginId"
        aria-label="Filter by plugin"
        class="v-select search-plugin-select"
        @change="onPluginFilterChange"
      >
        <option value="">{{ t('search.all_plugins') }}</option>
        <option v-for="p in enabledPlugins" :key="p.manifest.id" :value="p.manifest.id">
          {{ p.manifest.name }}
        </option>
      </select>
      <button type="submit" class="v-btn v-btn-primary" :disabled="isSearching">
        <Loader2 v-if="isSearching" :size="15" class="spin" aria-hidden="true" />
        <SearchIcon v-else :size="15" aria-hidden="true" />
        <span>{{ isSearching ? t('search.searching') : t('common.search') }}</span>
      </button>
      <button v-if="isSearching" type="button" class="v-btn" @click="stopSearch">
        <X :size="15" aria-hidden="true" /> {{ t('common.cancel') }}
      </button>
    </form>

    <div v-if="isSearching" class="search-progress-bar" aria-hidden="true" />

    <div class="type-pills" role="group" aria-label="Filter by media type">
      <button
        v-for="pill in TYPE_PILLS"
        :key="pill.value"
        type="button"
        class="v-btn v-btn-sm"
        :class="{ 'v-btn-primary': mediaTypeFilter === pill.value }"
        @click="mediaTypeFilter = pill.value"
      >
        {{ t(pill.labelKey) }}
      </button>
    </div>

    <div v-if="searchHistory.length && !bucketEntries.length && !isSearching" class="v-card history-card">
      <div class="history-head">
        <span class="history-title">
          <History :size="15" aria-hidden="true" />
          {{ t('search.recent_searches') }}
        </span>
        <button type="button" class="v-btn v-btn-sm" @click="clearSearchHistory">
          <Trash2 :size="13" aria-hidden="true" /> {{ t('search.clear_history') }}
        </button>
      </div>
      <div class="history-chips">
        <div v-for="term in searchHistory" :key="term" class="history-chip">
          <button type="button" class="history-chip-trigger" @click="applyHistorySearch(term)">
            {{ term }}
          </button>
          <button
            type="button"
            class="history-chip-remove"
            :aria-label="t('common.remove')"
            @click="removeHistoryItem(term)"
          >
            <X :size="12" aria-hidden="true" />
          </button>
        </div>
      </div>
    </div>

    <div
      v-if="uiPreferences.showSearchTrends !== false && !bucketEntries.length && !isSearching"
      class="v-card history-card"
    >
      <div class="history-head">
        <span class="history-title">
          <SearchIcon :size="15" aria-hidden="true" />
          {{ t('search.trending_title') }}
        </span>
      </div>
      <div class="history-chips">
        <div v-for="term in TRENDING_SEARCH_TERMS" :key="`trend-${term}`" class="history-chip">
          <button type="button" class="history-chip-trigger" @click="applyHistorySearch(term)">
            {{ term }}
          </button>
        </div>
      </div>
    </div>

    <div v-if="isSearching && !bucketEntries.length" class="v-grid">
      <div v-for="n in 8" :key="n" class="search-skeleton-card">
        <div class="v-skeleton search-skeleton" />
        <div class="v-skeleton search-skeleton-line" />
        <div class="v-skeleton search-skeleton-line short" />
      </div>
    </div>

    <div v-else-if="!bucketEntries.length" class="v-card v-muted">
      {{ t('search.empty') }}
    </div>

    <div v-for="[pluginId, items] in bucketEntries" :key="pluginId" class="bucket">
      <div class="bucket-head">
        <h2 class="bucket-title">{{ pluginNameMap.get(pluginId) ?? pluginId }}</h2>
        <span class="v-badge">{{ items.length }}</span>
        <div class="slider-arrows">
          <button
            type="button"
            class="v-btn v-btn-ghost slider-arrow-btn"
            aria-label="Scroll left"
            @click="scrollSliderBy(($event.currentTarget as HTMLElement)?.closest('.bucket')?.querySelector('.search-slider') ?? null, -480)"
          >‹</button>
          <button
            type="button"
            class="v-btn v-btn-ghost slider-arrow-btn"
            aria-label="Scroll right"
            @click="scrollSliderBy(($event.currentTarget as HTMLElement)?.closest('.bucket')?.querySelector('.search-slider') ?? null, 480)"
          >›</button>
        </div>
      </div>
      <div class="search-slider">
        <MediaCard
          v-for="item in items"
          :key="`${pluginId}:${item.nativeId}`"
          :item="cardItemFor(pluginId, item)"
          :cards="uiPreferences.cards"
          class="search-slider-card"
          @open="handleCardOpen"
        />
      </div>
    </div>
  </section>

    <button
      v-if="enabledPlugins.length"
      type="button"
      class="search-sources-fab"
      :class="{ 'is-customized': hasCustomSearchOrder }"
      :title="t('search.sources_order_btn')"
      :aria-label="t('search.sources_order_btn')"
      @click="showSourcesModal = true"
    >
      <SlidersHorizontal :size="19" aria-hidden="true" />
    </button>

    <Teleport to="body">
      <div
        v-if="showSourcesModal"
        class="search-sources-backdrop"
        @click.self="showSourcesModal = false"
      >
        <div class="v-card search-sources-modal" role="dialog" aria-modal="true" :aria-label="t('search.sources_order_title')">
          <div class="search-sources-modal-head">
            <div>
              <h3 class="search-sources-modal-title">{{ t('search.sources_order_title') }}</h3>
              <p class="v-muted search-sources-modal-desc">{{ t('search.sources_order_desc') }}</p>
            </div>
            <button
              type="button"
              class="v-btn v-btn-ghost v-btn-sm"
              :aria-label="t('common.close')"
              @click="showSourcesModal = false"
            >
              <X :size="16" aria-hidden="true" />
            </button>
          </div>

          <div class="search-sources-list">
            <div
              v-for="(plugin, idx) in orderedSearchPlugins"
              :key="plugin.manifest.id"
              class="search-sources-row"
              :class="{ 'is-excluded': searchExcludedSet.has(plugin.manifest.id) }"
            >
              <label class="v-switch search-sources-toggle">
                <input
                  type="checkbox"
                  class="v-switch-input"
                  :checked="!searchExcludedSet.has(plugin.manifest.id)"
                  :aria-label="`${t('search.include_in_search')}: ${plugin.manifest.name}`"
                  @change="toggleSearchPluginIncluded(plugin.manifest.id, ($event.target as HTMLInputElement).checked)"
                />
                <span class="v-switch-track" />
              </label>
              <span class="search-sources-name">{{ plugin.manifest.name }}</span>
              <div class="search-sources-arrows">
                <button
                  type="button"
                  class="v-btn v-btn-ghost v-btn-sm"
                  :disabled="idx === 0"
                  :title="t('search.move_up')"
                  :aria-label="t('search.move_up')"
                  @click="moveSearchPlugin(plugin.manifest.id, -1)"
                >
                  <ChevronUp :size="15" aria-hidden="true" />
                </button>
                <button
                  type="button"
                  class="v-btn v-btn-ghost v-btn-sm"
                  :disabled="idx === orderedSearchPlugins.length - 1"
                  :title="t('search.move_down')"
                  :aria-label="t('search.move_down')"
                  @click="moveSearchPlugin(plugin.manifest.id, 1)"
                >
                  <ChevronDown :size="15" aria-hidden="true" />
                </button>
              </div>
            </div>
          </div>

          <div class="search-sources-modal-foot">
            <button
              type="button"
              class="v-btn v-btn-sm"
              :disabled="!hasCustomSearchOrder"
              @click="resetSearchSourcePrefs"
            >
              <RotateCcw :size="14" aria-hidden="true" />
              <span>{{ t('search.reset_order') }}</span>
            </button>
            <button
              type="button"
              class="v-btn v-btn-primary v-btn-sm"
              @click="showSourcesModal = false"
            >
              {{ t('common.close') }}
            </button>
          </div>
        </div>
      </div>
    </Teleport>
    </template>
  </div>
</template>

<style scoped>
.search-view,
.bucket {
  display: flex;
  flex-direction: column;
  gap: var(--vessel-gap);
}

.bucket {
  content-visibility: auto;
  contain-intrinsic-size: auto 360px;
  contain: layout style;
}

.search-bar {
  display: flex;
  align-items: center;
  gap: 0.6rem;
  flex-wrap: wrap;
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

.type-pills {
  display: flex;
  gap: 0.45rem;
  flex-wrap: wrap;
}

.bucket-head {
  display: flex;
  align-items: center;
  gap: 0.55rem;
}

.slider-arrows {
  margin-left: auto;
  display: inline-flex;
  align-items: center;
  gap: 0.3rem;
}

.slider-arrow-btn {
  width: 28px;
  height: 28px;
  padding: 0;
  border-radius: 999px;
  font-size: 1.05rem;
  line-height: 1;
}

.search-slider {
  display: flex;
  flex-direction: row;
  gap: var(--vessel-gap);
  overflow-x: auto;
  overflow-y: hidden;
  overscroll-behavior-x: contain;
  scroll-snap-type: x proximity;
  padding-bottom: 0.45rem;
  scrollbar-width: thin;
}

.search-slider-card {
  flex: 0 0 164px;
  scroll-snap-align: start;
}

.search-skeleton-card {
  display: flex;
  flex-direction: column;
  gap: 0.45rem;
}

.search-skeleton {
  aspect-ratio: 2 / 3;
  min-height: 240px;
}

.search-skeleton-line {
  width: 80%;
  height: 13px;
  border-radius: 6px;
}

.search-skeleton-line.short {
  width: 48%;
  height: 11px;
}

.searching-pill {
  display: inline-flex;
  align-items: center;
  gap: 0.4rem;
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
  animation: searchProgressSlide 1.05s linear infinite;
}

.spin {
  animation: searchSpin 0.85s linear infinite;
}

@keyframes searchSpin {
  to {
    transform: rotate(360deg);
  }
}

@keyframes searchProgressSlide {
  0% {
    background-position: 120% 0;
  }
  100% {
    background-position: -80% 0;
  }
}

.bucket-title {
  margin: 0;
  font-size: 1.1rem;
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
}

.history-chips {
  display: flex;
  flex-wrap: wrap;
  gap: 0.45rem;
}

.history-chip {
  display: inline-flex;
  align-items: center;
  border: 1px solid var(--vessel-border);
  background: var(--vessel-bg-elevated, var(--vessel-surface-input));
  border-radius: 999px;
  overflow: hidden;
}

.history-chip-trigger {
  border: 0;
  background: transparent;
  color: var(--vessel-text-primary);
  padding: 0.32rem 0.55rem 0.32rem 0.75rem;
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
  padding: 0.32rem 0.55rem 0.32rem 0.25rem;
  cursor: pointer;
}

.history-chip-remove:hover {
  color: var(--vessel-danger);
}

.search-sources-fab {
  position: fixed;
  right: 1.4rem;
  bottom: 1.4rem;
  z-index: 40;
  width: 46px;
  height: 46px;
  border-radius: 999px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  border: 1px solid var(--vessel-border);
  background: var(--vessel-bg-elevated, var(--vessel-surface));
  color: var(--vessel-accent);
  box-shadow: 0 10px 26px rgba(0, 0, 0, 0.35);
  cursor: pointer;
  transition: transform 0.16s ease, border-color 0.16s ease, box-shadow 0.16s ease;
}

.search-sources-fab:hover {
  transform: translateY(-2px);
  border-color: var(--vessel-accent);
}

.search-sources-fab.is-customized {
  border-color: var(--vessel-accent);
}

.search-sources-backdrop {
  position: fixed;
  inset: 0;
  z-index: 1200;
  background: rgba(0, 0, 0, 0.62);
  backdrop-filter: blur(4px);
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 1rem;
}

.search-sources-modal {
  width: min(500px, 94vw);
  max-height: 82vh;
  display: flex;
  flex-direction: column;
  gap: 0.9rem;
  padding: 1.15rem;
}

.search-sources-modal-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 0.75rem;
}

.search-sources-modal-title {
  margin: 0;
  font-size: 1.05rem;
}

.search-sources-modal-desc {
  margin: 0.25rem 0 0;
  font-size: 0.82rem;
  line-height: 1.4;
}

.search-sources-list {
  display: flex;
  flex-direction: column;
  gap: 0.45rem;
  overflow-y: auto;
  max-height: 48vh;
  padding-right: 0.15rem;
}

.search-sources-row {
  display: flex;
  align-items: center;
  gap: 0.65rem;
  padding: 0.5rem 0.65rem;
  border-radius: var(--vessel-radius-sm, 10px);
  border: 1px solid var(--vessel-border);
  background: var(--vessel-bg-elevated, var(--vessel-surface-input));
}

.search-sources-row.is-excluded {
  opacity: 0.58;
}

.search-sources-toggle {
  flex-shrink: 0;
}

.search-sources-name {
  flex: 1;
  min-width: 0;
  font-size: 0.9rem;
  font-weight: 500;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.search-sources-arrows {
  display: inline-flex;
  align-items: center;
  gap: 0.2rem;
}

.search-sources-modal-foot {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 0.5rem;
  padding-top: 0.25rem;
}

.offline-screen-state {
  min-height: calc(100vh - 96px);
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

.offline-screen-title {
  margin: 0.25rem 0 0;
  font-size: 1.45rem;
}

.offline-screen-desc {
  margin: 0;
  max-width: 440px;
  line-height: 1.5;
}
</style>
