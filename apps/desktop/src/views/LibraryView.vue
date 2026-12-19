<script setup lang="ts">
import { computed, onActivated, onMounted, shallowRef } from 'vue'
import { useRouter } from 'vue-router'
import { X } from 'lucide-vue-next'
import { isTauriRuntime, vesselApi } from '@/api/vessel'
import MediaCard from '@/components/media/MediaCard.vue'
import { useI18n } from '@/composables/useI18n'
import { useLibraryState } from '@/composables/useLibraryState'
import { useUiPreferences } from '@/composables/useUiPreferences'
import { pushToast } from '@/composables/useVesselEvents'
import type { LibraryItem, LibraryStatus, MediaSummary } from '@/types/vessel'

const router = useRouter()
const { t } = useI18n()
const { uiPreferences } = useUiPreferences()
const { refreshLibraryState } = useLibraryState()

const activeFilter = shallowRef<LibraryStatus | 'all'>('all')
const libraryQuery = shallowRef('')
const librarySort = shallowRef<'recent' | 'title' | 'year'>('recent')
const items = shallowRef<LibraryItem[]>([])
const newEpisodeKeys = shallowRef<Set<string>>(new Set())
const libraryStats = shallowRef<import('@/types/vessel').LibraryStats | null>(null)
const loading = shallowRef(isTauriRuntime())

const mappedEntries = computed<Array<{ entry: LibraryItem; card: MediaSummary }>>(() => {
  const q = libraryQuery.value.trim().toLowerCase()
  const filtered = q
    ? items.value.filter(
        (entry) =>
          entry.title.toLowerCase().includes(q) ||
          entry.media.pluginId.toLowerCase().includes(q),
      )
    : items.value
  const sorted = [...filtered].sort((a, b) => {
    if (librarySort.value === 'title') {
      return a.title.localeCompare(b.title)
    }
    if (librarySort.value === 'year') {
      return (b.year ?? 0) - (a.year ?? 0)
    }
    return 0
  })
  return sorted.map((entry) => ({
    entry,
    card: {
      pluginId: entry.media.pluginId,
      nativeId: entry.media.nativeId,
      type: entry.mediaType,
      isAnime: entry.isAnime,
      title: entry.title,
      poster: entry.posterUrl,
      year: entry.year,
    },
  }))
})

defineOptions({ name: 'LibraryView' })

const FILTERS: Array<{ value: LibraryStatus | 'all'; key: string }> = [
  { value: 'all', key: 'library.all' },
  { value: 'watching', key: 'library.watching' },
  { value: 'plan_to_watch', key: 'library.plan_to_watch' },
  { value: 'completed', key: 'library.completed' },
  { value: 'on_hold', key: 'library.on_hold' },
  { value: 'dropped', key: 'library.dropped' },
]

async function loadLibrary(filter = activeFilter.value): Promise<void> {
  activeFilter.value = filter
  if (!isTauriRuntime()) {
    loading.value = false
    return
  }
  loading.value = true
  try {
    const [list, stats] = await Promise.all([
      vesselApi.listLibrary(filter === 'all' ? undefined : filter),
      vesselApi.getLibraryStats().catch(() => null),
    ])
    items.value = list
    if (stats) libraryStats.value = stats
    void checkNewEpisodesForWatching(list)
    if (filter === 'all') {
      void refreshLibraryState()
    }
  } catch (err) {
    pushToast('error', String(err))
  } finally {
    loading.value = false
  }
}

function hasRecentAirDate(episodes: Array<{ airDate?: string }>): boolean {
  const now = Date.now()
  const fourteenDaysMs = 14 * 24 * 60 * 60 * 1000
  return episodes.some((ep) => {
    if (!ep.airDate) return false
    const ts = Date.parse(ep.airDate)
    return Number.isFinite(ts) && ts <= now && now - ts <= fourteenDaysMs
  })
}

async function checkNewEpisodesForWatching(list: LibraryItem[]): Promise<void> {
  if (!isTauriRuntime() || (typeof navigator !== 'undefined' && !navigator.onLine)) return
  const candidates = list
    .filter((it) => it.status === 'watching' && it.mediaType !== 'movie')
    .slice(0, 8)
  if (!candidates.length) return
  const found = new Set<string>(newEpisodeKeys.value)
  await Promise.all(
    candidates.map(async (it) => {
      const key = `${it.media.pluginId}:${it.media.nativeId}`
      try {
        const detail = await vesselApi.getDetailsWithEnrichment(it.media.pluginId, it.media.nativeId, 'en')
        if (hasRecentAirDate(detail.episodes ?? [])) {
          found.add(key)
        }
      } catch {
        // Non-fatal background check
      }
    }),
  )
  newEpisodeKeys.value = found
}

function openDetails(pluginId: string, nativeId: string): void {
  void router.push({ name: 'details', params: { pluginId, nativeId } })
}

async function removeEntry(entry: LibraryItem): Promise<void> {
  try {
    await vesselApi.deleteLibraryItem(entry.media.pluginId, entry.media.nativeId)
    void refreshLibraryState()
    items.value = items.value.filter(
      (i) => !(i.media.pluginId === entry.media.pluginId && i.media.nativeId === entry.media.nativeId),
    )
  } catch (err) {
    pushToast('error', String(err))
  }
}

onMounted(() => {
  void loadLibrary('all')
})

onActivated(() => {
  void loadLibrary(activeFilter.value)
})
</script>

<template>
  <div class="library-shell">
    <section class="vessel-page-hero">
      <div class="vessel-page-hero-inner">
        <div>
          <p class="vessel-eyebrow">{{ t('page_hero.library_eyebrow') }}</p>
          <h1 class="v-page-title">{{ t('library.title') }}</h1>
        </div>
        <div class="library-toolbar-controls">
          <div class="tab-row">
            <button
              v-for="tab in FILTERS"
              :key="tab.value"
              class="v-btn v-btn-sm"
              :class="{ 'v-btn-primary': activeFilter === tab.value }"
              @click="loadLibrary(tab.value)"
            >
              {{ t(tab.key) }}
            </button>
          </div>
          <div class="library-filter-row">
            <input
              v-model="libraryQuery"
              type="search"
              class="v-input library-search-input"
              :placeholder="t('search.placeholder')"
              :aria-label="t('search.placeholder')"
            />
            <select
              v-model="librarySort"
              class="v-select library-sort-select"
              :aria-label="t('library.sort_label')"
            >
              <option value="recent">{{ t('library.sort_recent') }}</option>
              <option value="title">{{ t('library.sort_title') }}</option>
              <option value="year">{{ t('library.sort_year') }}</option>
            </select>
          </div>
        </div>
      </div>
    </section>

    <section class="library-view v-page-container">

    <div v-if="libraryStats" class="v-card lib-stats-strip">
      <div class="lib-stat-pill">
        <span class="v-muted">{{ t('library.all') }}</span>
        <strong>{{ libraryStats.totalItems }}</strong>
      </div>
      <div class="lib-stat-pill">
        <span class="v-muted">{{ t('library.watching') }}</span>
        <strong>{{ libraryStats.watching }}</strong>
      </div>
      <div class="lib-stat-pill">
        <span class="v-muted">{{ t('library.completed') }}</span>
        <strong>{{ libraryStats.completed }}</strong>
      </div>
      <div class="lib-stat-pill">
        <span class="v-muted">{{ t('library.plan_to_watch') }}</span>
        <strong>{{ libraryStats.planToWatch }}</strong>
      </div>
      <div class="lib-stat-pill is-accent">
        <span class="v-muted">{{ t('library.watched_episodes') }}</span>
        <strong>{{ libraryStats.watchedEpisodes }}</strong>
      </div>
      <div class="lib-stat-pill">
        <span class="v-muted">{{ t('library.watch_time') }}</span>
        <strong>{{ Math.round((libraryStats.totalWatchTimeMs / 3_600_000) * 10) / 10 }}h</strong>
      </div>
    </div>

    <div v-if="loading && !items.length" class="v-grid">
      <div v-for="n in 8" :key="n" class="lib-skeleton-card">
        <div class="v-skeleton lib-skeleton-poster" />
        <div class="v-skeleton lib-skeleton-line" />
        <div class="v-skeleton lib-skeleton-line short" />
      </div>
    </div>

    <div v-else-if="!items.length" class="v-card v-muted">{{ t('common.empty') }}</div>

    <div v-else class="v-grid">
      <div
        v-for="{ entry, card } in mappedEntries"
        :key="`${entry.media.pluginId}:${entry.media.nativeId}`"
        class="lib-card-wrap"
      >
        <MediaCard
          :item="card"
          :cards="uiPreferences.cards"
          @open="openDetails"
        />
        <span
          v-if="newEpisodeKeys.has(`${entry.media.pluginId}:${entry.media.nativeId}`)"
          class="lib-new-ep-badge"
        >
          {{ t('library.new_episode') }}
        </span>
        <button
          type="button"
          class="lib-remove-btn"
          :title="t('library.remove_item')"
          :aria-label="t('library.remove_item')"
          @click.stop="removeEntry(entry)"
        >
          <X :size="14" aria-hidden="true" />
        </button>
      </div>
    </div>
  </section>
  </div>
</template>

<style scoped>
.library-view {
  display: flex;
  flex-direction: column;
  gap: var(--vessel-gap);
}

.library-toolbar-controls {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 0.65rem;
}

.library-filter-row {
  display: flex;
  align-items: center;
  gap: 0.45rem;
}

.library-search-input {
  width: 210px;
  height: 34px;
  font-size: 0.85rem;
  padding-inline: 0.7rem;
}

.library-sort-select {
  height: 34px;
  font-size: 0.84rem;
  padding-block: 0;
}

.tab-row {
  display: flex;
  gap: 0.45rem;
  flex-wrap: wrap;
}

.lib-card-wrap {
  position: relative;
}

.lib-new-ep-badge {
  position: absolute;
  top: 8px;
  left: 8px;
  z-index: 4;
  padding: 0.16rem 0.48rem;
  border-radius: 999px;
  font-size: 0.68rem;
  font-weight: 700;
  background: var(--vessel-accent);
  color: var(--vessel-btn-primary-fg, #0a0b10);
  box-shadow: 0 4px 12px rgba(0, 0, 0, 0.35);
  pointer-events: none;
}

.lib-stats-strip {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(120px, 1fr));
  gap: 0.55rem;
  padding: 0.7rem 0.85rem;
}

.lib-stat-pill {
  display: flex;
  flex-direction: column;
  gap: 0.15rem;
  padding: 0.5rem 0.7rem;
  border-radius: var(--vessel-radius-sm);
  border: 1px solid var(--vessel-border);
  background: var(--vessel-bg-elevated);
  font-size: 0.82rem;
}

.lib-stat-pill.is-accent strong {
  color: var(--vessel-accent);
}

.lib-skeleton-card {
  display: flex;
  flex-direction: column;
  gap: 0.45rem;
}

.lib-skeleton-poster {
  aspect-ratio: 2 / 3;
}

.lib-skeleton-line {
  width: 82%;
  height: 13px;
  border-radius: 6px;
}

.lib-skeleton-line.short {
  width: 50%;
  height: 11px;
}

.lib-remove-btn {
  position: absolute;
  top: 0.45rem;
  left: 0.45rem;
  z-index: 6;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 26px;
  height: 26px;
  border-radius: 999px;
  border: 1px solid rgba(255, 255, 255, 0.22);
  background: rgba(10, 11, 18, 0.84);
  color: #ffffff;
  opacity: 0;
  cursor: pointer;
  transition: opacity 0.18s ease, background-color 0.18s ease;
}

.lib-card-wrap:hover .lib-remove-btn {
  opacity: 1;
}

.lib-remove-btn:hover {
  background: rgba(239, 68, 68, 0.92);
}
</style>
