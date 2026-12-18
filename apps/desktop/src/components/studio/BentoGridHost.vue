<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, shallowRef, watch } from 'vue'
import { useRouter } from 'vue-router'
import {
  ArrowDown,
  ArrowUp,
  ChevronRight,
  Dices,
  GripVertical,
  Layers,
  Plus,
  Settings2,
  Sparkles,
  Trash2,
} from 'lucide-vue-next'
import { isTauriRuntime, vesselApi } from '@/api/vessel'
import MediaCard from '@/components/media/MediaCard.vue'
import PluginDslRenderer from '@/components/studio/PluginDslRenderer.vue'
import { useHomeCache } from '@/composables/useHomeCache'
import { useI18n } from '@/composables/useI18n'
import { useLibraryState } from '@/composables/useLibraryState'
import { useStudio } from '@/composables/useStudio'
import { useUiPreferences } from '@/composables/useUiPreferences'
import { pushToast } from '@/composables/useVesselEvents'
import type { ContinueWatchingEntry, ScreenWidgetPlacement, StudioScreenKind, UiDslDocument } from '@/types/vessel'

const props = defineProps<{
  screen: StudioScreenKind
}>()

const router = useRouter()
const { t } = useI18n()
const {
  studioEditMode,
  widgetStoreOpen,
  getScreenWidgets,
  setScreenWidgets,
  removeWidgetFromScreen,
  widgetCatalog,
} = useStudio()

const { libraryMap } = useLibraryState()
const { cachedShelves, cachedPlugins, cachedContinueWatching } = useHomeCache()
const { uiPreferences } = useUiPreferences()

const dslDocs = shallowRef<Record<string, UiDslDocument>>({})
const loadingModules = shallowRef<Record<string, boolean>>({})
const localCwList = shallowRef<ContinueWatchingEntry[]>([])
const libraryStats = shallowRef<import('@/types/vessel').LibraryStats | null>(null)

async function refreshStats(): Promise<void> {
  if (!isTauriRuntime()) return
  try {
    libraryStats.value = await vesselApi.getLibraryStats()
  } catch {
    // Non-fatal
  }
}

watch(libraryMap, () => {
  void refreshStats()
})

const effectiveCwList = computed(() =>
  cachedContinueWatching.value.length > 0 ? cachedContinueWatching.value : localCwList.value,
)

const widgets = computed(() =>
  getScreenWidgets(props.screen).filter((w) => w.visible),
)

// Pointer Drag-and-Drop Reorder for Bento Cards
const draggingInstanceId = shallowRef<string | null>(null)
const dragOverInstanceId = shallowRef<string | null>(null)

function onWidgetDragStart(w: ScreenWidgetPlacement, ev: PointerEvent): void {
  if (!studioEditMode.value || ev.button !== 0) return
  ev.preventDefault()
  draggingInstanceId.value = w.instanceId
  dragOverInstanceId.value = w.instanceId
  window.addEventListener('pointermove', onWidgetDragMove)
  window.addEventListener('pointerup', onWidgetDragEnd)
}

function onWidgetDragMove(ev: PointerEvent): void {
  if (!draggingInstanceId.value) return
  const el = document.elementFromPoint(ev.clientX, ev.clientY) as HTMLElement | null
  const cell = el?.closest<HTMLElement>('[data-bento-instance]')
  const hoveredId = cell?.dataset.bentoInstance
  if (hoveredId) {
    dragOverInstanceId.value = hoveredId
  }
}

function onWidgetDragEnd(): void {
  window.removeEventListener('pointermove', onWidgetDragMove)
  window.removeEventListener('pointerup', onWidgetDragEnd)
  const fromId = draggingInstanceId.value
  const toId = dragOverInstanceId.value
  draggingInstanceId.value = null
  dragOverInstanceId.value = null
  if (!fromId || !toId || fromId === toId) return
  const list = [...getScreenWidgets(props.screen)]
  const fromIdx = list.findIndex((item) => item.instanceId === fromId)
  const toIdx = list.findIndex((item) => item.instanceId === toId)
  if (fromIdx < 0 || toIdx < 0) return
  const moved = list.splice(fromIdx, 1)[0]!
  list.splice(toIdx, 0, moved)
  setScreenWidgets(props.screen, list)
}

onBeforeUnmount(() => {
  window.removeEventListener('pointermove', onWidgetDragMove)
  window.removeEventListener('pointerup', onWidgetDragEnd)
})

function parsePluginWidgetId(widgetId: string): { pluginId: string; moduleId: string } | null {
  if (!widgetId.startsWith('plugin:')) return null
  const parts = widgetId.split(':')
  if (parts.length < 3) return null
  return { pluginId: parts[1]!, moduleId: parts.slice(2).join(':') }
}

function resolveCatalogWidget(widgetId: string) {
  if (widgetId.startsWith('plugin_catalog_all::')) {
    const pid = widgetId.slice('plugin_catalog_all::'.length)
    const shelf = cachedShelves.value.find((s) => s.pluginId === pid)
    const pluginName =
      shelf?.pluginName ??
      cachedPlugins.value.find((p) => p.manifest.id === pid)?.manifest.name ??
      pid
    return {
      kind: 'all' as const,
      pluginId: pid,
      title: `${pluginName} · Tüm Raflar`,
      sections: shelf?.sections.filter((s) => s.items.length > 0) ?? [],
    }
  }
  if (widgetId.startsWith('plugin_catalog::')) {
    const rest = widgetId.slice('plugin_catalog::'.length)
    const sep = rest.indexOf('::')
    if (sep > 0) {
      const pid = rest.slice(0, sep)
      const secId = rest.slice(sep + 2)
      const shelf = cachedShelves.value.find((s) => s.pluginId === pid)
      const sec = shelf?.sections.find((s) => s.id === secId)
      return {
        kind: 'section' as const,
        pluginId: pid,
        title: sec ? `${shelf?.pluginName ?? pid} · ${sec.title}` : widgetId,
        sections: sec && sec.items.length ? [sec] : [],
      }
    }
  }
  return null
}

async function refreshPluginWidget(w: ScreenWidgetPlacement): Promise<void> {
  if (!isTauriRuntime()) return
  const parsed = parsePluginWidgetId(w.widgetId)
  if (!parsed) return
  loadingModules.value = { ...loadingModules.value, [w.instanceId]: true }
  try {
    const doc = await vesselApi.renderPluginUiModule(parsed.pluginId, parsed.moduleId, {
      screen: props.screen,
      colSpan: w.colSpan,
      rowSpan: w.rowSpan ?? 1,
    })
    dslDocs.value = { ...dslDocs.value, [w.instanceId]: doc }
  } catch {
    // Keep silent on widget load error
  } finally {
    loadingModules.value = { ...loadingModules.value, [w.instanceId]: false }
  }
}

watch(
  widgets,
  (list) => {
    for (const w of list) {
      if (w.visible && parsePluginWidgetId(w.widgetId) && !dslDocs.value[w.instanceId]) {
        void refreshPluginWidget(w)
      }
    }
  },
  { immediate: true },
)

onMounted(async () => {
  void refreshStats()
  for (const w of widgets.value) {
    if (w.visible && parsePluginWidgetId(w.widgetId)) {
      void refreshPluginWidget(w)
    }
  }
  if (
    isTauriRuntime() &&
    !cachedContinueWatching.value.length &&
    widgets.value.some((w) => w.widgetId === 'core.home.continue_watching')
  ) {
    try {
      const cw = await vesselApi.listContinueWatching(uiPreferences.value.home.continueWatchingLimit || 12)
      localCwList.value = cw
      if (!cachedContinueWatching.value.length) {
        cachedContinueWatching.value = cw
      }
    } catch {
      // Non-fatal
    }
  }
})

function moveWidget(w: ScreenWidgetPlacement, delta: -1 | 1): void {
  const list = [...getScreenWidgets(props.screen)]
  const idx = list.findIndex((item) => item.instanceId === w.instanceId)
  const targetIdx = idx + delta
  if (idx < 0 || targetIdx < 0 || targetIdx >= list.length) return
  const item = list.splice(idx, 1)[0]!
  list.splice(targetIdx, 0, item)
  setScreenWidgets(props.screen, list)
}

function setColSpan(w: ScreenWidgetPlacement, cols: number): void {
  const list = getScreenWidgets(props.screen).map((item) =>
    item.instanceId === w.instanceId ? { ...item, colSpan: cols } : item,
  )
  setScreenWidgets(props.screen, list)
}

function setRowSpan(w: ScreenWidgetPlacement, rows: number): void {
  const list = getScreenWidgets(props.screen).map((item) =>
    item.instanceId === w.instanceId ? { ...item, rowSpan: rows } : item,
  )
  setScreenWidgets(props.screen, list)
}

function updateWidgetConfig(w: ScreenWidgetPlacement, patch: Record<string, unknown>): void {
  const list = getScreenWidgets(props.screen).map((item) =>
    item.instanceId === w.instanceId
      ? { ...item, config: { ...(item.config ?? {}), ...patch } }
      : item,
  )
  setScreenWidgets(props.screen, list)
}

function removeWidget(w: ScreenWidgetPlacement): void {
  removeWidgetFromScreen(props.screen, w.instanceId)
}

function widgetTitle(w: ScreenWidgetPlacement): string {
  if (w.titleOverride) return w.titleOverride
  const cat = resolveCatalogWidget(w.widgetId)
  if (cat) return cat.title
  return widgetCatalog.value.find((c) => c.widgetId === w.widgetId)?.title ?? w.widgetId
}

const libraryCounts = computed(() => {
  const s = libraryStats.value
  const items = Object.values(libraryMap.value)
  const watchedHours = s ? Math.round((s.totalWatchTimeMs / 3_600_000) * 10) / 10 : 0
  return {
    total: s?.totalItems ?? items.length,
    watching: s?.watching ?? items.filter((i) => i.status === 'watching').length,
    completed: s?.completed ?? items.filter((i) => i.status === 'completed').length,
    planned: s?.planToWatch ?? items.filter((i) => i.status === 'plan_to_watch').length,
    watchedEpisodes: s?.watchedEpisodes ?? 0,
    watchHoursLabel: watchedHours > 0 ? `${watchedHours} sa` : '0 sa',
  }
})

// "Ne İzlesem?" Interactive Dice State
interface DicePick {
  pluginId: string
  nativeId: string
  title: string
  poster?: string
  subtitle: string
}

const dicePicks = shallowRef<Record<string, DicePick>>({})
const diceRolling = shallowRef<Record<string, boolean>>({})

function getDiceMode(w: ScreenWidgetPlacement): 'card' | 'instant' {
  return w.config?.diceMode === 'instant' ? 'instant' : 'card'
}

function getDiceSourceMode(w: ScreenWidgetPlacement): 'all' | 'planned' | 'catalog' {
  const val = w.config?.sourceMode
  if (val === 'planned' || val === 'catalog') return val
  return 'all'
}

function rollDice(w: ScreenWidgetPlacement): void {
  const sourceMode = getDiceSourceMode(w)
  const pool: DicePick[] = []

  if (sourceMode === 'all' || sourceMode === 'planned') {
    for (const entry of Object.values(libraryMap.value)) {
      if (sourceMode === 'planned' && entry.status !== 'plan_to_watch') continue
      pool.push({
        pluginId: entry.media.pluginId,
        nativeId: entry.media.nativeId,
        title: entry.title,
        poster: entry.posterUrl,
        subtitle: entry.mediaType === 'movie' ? 'Film · Kitaplık' : 'Dizi · Kitaplık',
      })
    }
  }
  if (sourceMode === 'all' || sourceMode === 'catalog') {
    for (const shelf of cachedShelves.value) {
      for (const sec of shelf.sections) {
        for (const it of sec.items) {
          if (it.type === 'live') continue
          pool.push({
            pluginId: it.pluginId ?? shelf.pluginId,
            nativeId: it.nativeId,
            title: it.title,
            poster: it.poster,
            subtitle: `${shelf.pluginName} · ${it.isAnime ? 'Anime' : it.type === 'movie' ? 'Film' : 'Dizi'}`,
          })
        }
      }
    }
  }

  if (!pool.length) {
    pushToast('info', 'Zar atmak için önce ana sayfa kataloglarını veya kitaplığını yükle.')
    return
  }

  const chosen = pool[Math.floor(Math.random() * pool.length)]!
  diceRolling.value = { ...diceRolling.value, [w.instanceId]: true }
  window.setTimeout(() => {
    diceRolling.value = { ...diceRolling.value, [w.instanceId]: false }
    if (getDiceMode(w) === 'instant') {
      void router.push({
        name: 'details',
        params: { pluginId: chosen.pluginId, nativeId: chosen.nativeId },
      })
    } else {
      dicePicks.value = { ...dicePicks.value, [w.instanceId]: chosen }
    }
  }, 420)
}

function openMediaDetails(pluginId: string, nativeId: string): void {
  void router.push({ name: 'details', params: { pluginId, nativeId } })
}
</script>

<template>
  <div
    v-if="widgets.length || studioEditMode"
    class="bento-grid-host"
    :class="{ 'is-editing': studioEditMode, 'is-home-screen': screen === 'home' }"
  >
    <div v-if="studioEditMode" class="bento-toolbar v-card">
      <div class="bt-left">
        <Settings2 :size="15" />
        <strong>Görsel Stüdyo Modu — {{ screen.toUpperCase() }}</strong>
        <span class="v-muted">Yoğun Bento Izgara (12 Sütun · Satır Yükseklik &amp; Tut-Sürükle)</span>
      </div>
      <div class="bt-actions">
        <button type="button" class="v-btn v-btn-sm v-btn-primary" @click="widgetStoreOpen = true">
          <Plus :size="13" /> Widget Store'dan Ekle
        </button>
        <button type="button" class="v-btn v-btn-sm" @click="studioEditMode = false">
          Düzenlemeyi Bitir
        </button>
      </div>
    </div>

    <div class="bento-12-grid">
      <template v-for="w in widgets" :key="w.instanceId">
        <div
          :data-bento-instance="w.instanceId"
          class="bento-cell"
          :class="{
            'is-editing': studioEditMode,
            'is-hero-bleed': screen === 'home' && w.widgetId === 'core.home.hero',
            'is-drag-target': studioEditMode && dragOverInstanceId === w.instanceId && draggingInstanceId !== w.instanceId,
          }"
          :style="{
            gridColumn: `span ${Math.min(12, Math.max(1, w.colSpan))} / span ${Math.min(12, Math.max(1, w.colSpan))}`,
            gridRow: `span ${Math.min(4, Math.max(1, w.rowSpan ?? 1))} / span ${Math.min(4, Math.max(1, w.rowSpan ?? 1))}`,
          }"
        >
          <div v-if="studioEditMode" class="bento-cell-chrome">
            <button
              type="button"
              class="chrome-drag-handle"
              title="Sıralamak için tut ve sürükle"
              @pointerdown="onWidgetDragStart(w, $event)"
            >
              <GripVertical :size="14" aria-hidden="true" />
              <span class="chrome-title">{{ widgetTitle(w) }}</span>
            </button>
            <div class="chrome-controls">
              <button
                v-for="spanOpt in [3, 4, 6, 9, 12]"
                :key="spanOpt"
                type="button"
                class="span-pill"
                :class="{ active: w.colSpan === spanOpt }"
                title="Genişlik (Sütun)"
                @click="setColSpan(w, spanOpt)"
              >
                {{ spanOpt }}c
              </button>
              <span class="chrome-sep" aria-hidden="true">|</span>
              <button
                v-for="rowOpt in [1, 2, 3]"
                :key="`r-${rowOpt}`"
                type="button"
                class="span-pill"
                :class="{ active: (w.rowSpan ?? 1) === rowOpt }"
                title="Yükseklik (Satır)"
                @click="setRowSpan(w, rowOpt)"
              >
                {{ rowOpt }}r
              </button>
              <button type="button" class="span-pill" title="Yukarı Taşı" @click="moveWidget(w, -1)">
                <ArrowUp :size="12" />
              </button>
              <button type="button" class="span-pill" title="Aşağı Taşı" @click="moveWidget(w, 1)">
                <ArrowDown :size="12" />
              </button>
              <button
                type="button"
                class="span-pill danger-pill"
                title="Widget'ı Kaldır"
                @click="removeWidget(w)"
              >
                <Trash2 :size="12" />
              </button>
            </div>
          </div>

          <!-- Core Slots -->
          <slot v-if="w.widgetId.startsWith('core.') && $slots[w.widgetId]" :name="w.widgetId" :widget="w" />

          <div
            v-else-if="w.widgetId === 'core.home.continue_watching'"
            class="v-card catalog-widget-card"
          >
            <div class="cw-head">
              <div style="display: flex; align-items: center; gap: 0.45rem">
                <Sparkles :size="15" />
                <strong>{{ t('home.continue_watching') }}</strong>
                <span class="v-badge">{{ effectiveCwList.length }}</span>
              </div>
              <RouterLink v-if="!effectiveCwList.length" to="/" class="v-btn v-btn-sm">Ana Sayfa</RouterLink>
            </div>
            <div v-if="effectiveCwList.length" class="cw-rail-strip">
              <button
                v-for="entry in effectiveCwList"
                :key="`bento-cw-${entry.media.pluginId}-${entry.media.nativeId}`"
                type="button"
                class="cw-mini-tile"
                @click="openMediaDetails(entry.media.pluginId, entry.media.nativeId)"
              >
                <img
                  v-if="entry.backdrop || entry.poster"
                  :src="entry.backdrop || entry.poster"
                  :alt="entry.title"
                  class="cw-mini-img"
                />
                <div class="cw-mini-meta">
                  <strong>{{ entry.title }}</strong>
                  <span class="v-muted">
                    {{ entry.mediaType !== 'movie' ? `S${entry.season} · E${entry.episode}` : 'Film' }}
                  </span>
                </div>
                <div v-if="entry.durationMs > 0" class="cw-mini-prog">
                  <div
                    class="cw-mini-prog-fill"
                    :style="{ width: `${Math.min(100, Math.max(4, Math.round((entry.positionMs / entry.durationMs) * 100)))}%` }"
                  />
                </div>
              </button>
            </div>
            <p v-else class="v-muted core-inline-sub">Henüz yarıda kalan içerik bulunmuyor.</p>
          </div>

          <div v-else-if="w.widgetId === 'core.home.library_stats'" class="v-card core-stats-widget">
            <strong>Kütüphane Özeti</strong>
            <div class="stats-mini-grid">
              <div class="sm-tile"><span class="v-muted">Toplam</span><strong>{{ libraryCounts.total }}</strong></div>
              <div class="sm-tile"><span class="v-muted">İzleniyor</span><strong>{{ libraryCounts.watching }}</strong></div>
              <div class="sm-tile"><span class="v-muted">Tamamlanan</span><strong>{{ libraryCounts.completed }}</strong></div>
              <div class="sm-tile"><span class="v-muted">Planlanan</span><strong>{{ libraryCounts.planned }}</strong></div>
              <div class="sm-tile"><span class="v-muted">{{ t('home.watched_episodes') }}</span><strong>{{ libraryCounts.watchedEpisodes }}</strong></div>
              <div class="sm-tile"><span class="v-muted">İzleme Süresi</span><strong>{{ libraryCounts.watchHoursLabel }}</strong></div>
            </div>
          </div>

          <div v-else-if="w.widgetId === 'core.home.recent_iptv'" class="v-card core-stats-widget">
            <div class="core-inline-row">
              <div>
                <strong>Canlı TV Hızlı Geçiş</strong>
                <p class="v-muted core-inline-sub">Kanallarına ve favori yayınlarına tek tıkla geç.</p>
              </div>
              <RouterLink to="/iptv" class="v-btn v-btn-sm v-btn-primary">
                Kanalları Aç <ChevronRight :size="14" />
              </RouterLink>
            </div>
          </div>

          <!-- Interactive "Ne İzlesem?" Dice Widget -->
          <div v-else-if="w.widgetId === 'core.home.quick_random'" class="v-card core-stats-widget dice-widget-card">
            <div class="dice-head">
              <div class="dice-title-wrap">
                <span class="dice-icon-badge" :class="{ 'is-rolling': diceRolling[w.instanceId] }">
                  <Dices :size="20" aria-hidden="true" />
                </span>
                <div>
                  <strong>Ne İzlesem?</strong>
                  <p class="v-muted core-inline-sub">Kararsızsan zar at, rastgele öneri gelsin</p>
                </div>
              </div>
              <button
                type="button"
                class="v-btn v-btn-sm v-btn-primary"
                @click="rollDice(w)"
              >
                <Dices :size="14" :class="{ 'dice-spin': diceRolling[w.instanceId] }" />
                Zar At
              </button>
            </div>

            <div class="dice-pills-row">
              <div class="dice-pill-group">
                <button
                  type="button"
                  class="span-pill"
                  :class="{ active: getDiceMode(w) === 'card' }"
                  @click="updateWidgetConfig(w, { diceMode: 'card' })"
                >
                  Öneri Kartı
                </button>
                <button
                  type="button"
                  class="span-pill"
                  :class="{ active: getDiceMode(w) === 'instant' }"
                  @click="updateWidgetConfig(w, { diceMode: 'instant' })"
                >
                  Hızlı Aç
                </button>
              </div>
              <div class="dice-pill-group">
                <button
                  v-for="srcOpt in ([
                    { k: 'all', label: 'Tümü' },
                    { k: 'planned', label: 'Planlanan' },
                    { k: 'catalog', label: 'Katalog' },
                  ] as const)"
                  :key="srcOpt.k"
                  type="button"
                  class="span-pill"
                  :class="{ active: getDiceSourceMode(w) === srcOpt.k }"
                  @click="updateWidgetConfig(w, { sourceMode: srcOpt.k })"
                >
                  {{ srcOpt.label }}
                </button>
              </div>
            </div>

            <div v-if="getDiceMode(w) === 'card' && dicePicks[w.instanceId]" class="dice-pick-box">
              <img
                v-if="dicePicks[w.instanceId]!.poster"
                :src="dicePicks[w.instanceId]!.poster"
                :alt="dicePicks[w.instanceId]!.title"
                class="dice-pick-poster"
              />
              <div class="dice-pick-meta">
                <strong>{{ dicePicks[w.instanceId]!.title }}</strong>
                <span class="v-muted">{{ dicePicks[w.instanceId]!.subtitle }}</span>
                <div style="display: flex; gap: 0.45rem; margin-top: 0.35rem">
                  <button
                    type="button"
                    class="v-btn v-btn-sm v-btn-primary"
                    @click="openMediaDetails(dicePicks[w.instanceId]!.pluginId, dicePicks[w.instanceId]!.nativeId)"
                  >
                    <Sparkles :size="13" /> {{ t('home.go_to_details') }}
                  </button>
                  <button type="button" class="v-btn v-btn-sm" @click="rollDice(w)">
                    Tekrar At
                  </button>
                </div>
              </div>
            </div>
          </div>

          <!-- Dynamic Plugin Catalog Widgets -->
          <div v-else-if="resolveCatalogWidget(w.widgetId)" class="v-card catalog-widget-card">
            <template v-for="cw in [resolveCatalogWidget(w.widgetId)!]" :key="cw.title">
              <div class="cw-head">
                <div style="display: flex; align-items: center; gap: 0.45rem">
                  <Layers :size="15" />
                  <strong>{{ cw.title }}</strong>
                </div>
                <RouterLink v-if="!cw.sections.length" to="/" class="v-btn v-btn-sm">
                  Ana Sayfadan Yükle
                </RouterLink>
              </div>
              <div v-if="cw.sections.length" class="cw-sections">
                <div v-for="sec in cw.sections" :key="sec.id" class="cw-section-block">
                  <div v-if="cw.kind === 'all'" class="v-muted cw-sub-heading">{{ sec.title }}</div>
                  <div class="cw-rail-strip">
                    <div
                      v-for="item in sec.items.slice(0, 14)"
                      :key="`${cw.pluginId}:${item.nativeId}`"
                      class="cw-slot-card"
                    >
                      <MediaCard
                        :item="{ ...item, pluginId: item.pluginId ?? cw.pluginId }"
                        :cards="uiPreferences.cards"
                        @open="openMediaDetails"
                      />
                    </div>
                  </div>
                </div>
              </div>
            </template>
          </div>

          <!-- Plugin DSL Widget -->
          <div v-else-if="parsePluginWidgetId(w.widgetId)" class="v-card plugin-dsl-box">
            <PluginDslRenderer
              v-if="dslDocs[w.instanceId]"
              :node="dslDocs[w.instanceId]!.root"
              :plugin-id="parsePluginWidgetId(w.widgetId)!.pluginId"
              :module-id="parsePluginWidgetId(w.widgetId)!.moduleId"
              @refresh="refreshPluginWidget(w)"
            />
            <span v-else-if="loadingModules[w.instanceId]" class="v-muted">Modül yükleniyor…</span>
          </div>
        </div>
      </template>
    </div>
  </div>
</template>

<style scoped>
.bento-toolbar {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 0.75rem;
  margin: 0.75rem 2.5rem;
  padding: 0.65rem 0.9rem;
  border-color: var(--vessel-accent);
}
.bento-grid-host:not(.is-home-screen) .bento-toolbar {
  margin-inline: 0;
}
.bt-left,
.bt-actions {
  display: flex;
  align-items: center;
  gap: 0.55rem;
}
.bento-12-grid {
  display: grid;
  grid-template-columns: repeat(12, minmax(0, 1fr));
  grid-auto-flow: row dense;
  grid-auto-rows: minmax(72px, auto);
  gap: 1rem;
  align-items: stretch;
}
.bento-grid-host.is-home-screen .bento-12-grid {
  padding: 0 2.5rem 2.5rem;
}
.bento-cell {
  min-width: 0;
  display: flex;
  flex-direction: column;
}
.bento-cell.is-hero-bleed {
  margin-inline: -2.5rem;
}
.bento-cell.is-editing {
  outline: 1.5px dashed color-mix(in srgb, var(--vessel-accent) 55%, transparent);
  border-radius: var(--vessel-radius);
  padding: 0.35rem;
}
.bento-cell.is-drag-target {
  outline: 2px solid var(--vessel-accent);
  background: color-mix(in srgb, var(--vessel-accent) 10%, transparent);
}
.bento-cell-chrome {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 0.4rem;
  padding: 0.25rem 0.4rem 0.45rem;
  font-size: 0.76rem;
}
.chrome-drag-handle {
  display: inline-flex;
  align-items: center;
  gap: 0.35rem;
  border: none;
  background: transparent;
  padding: 2px 4px;
  color: var(--vessel-accent);
  cursor: grab;
}
.chrome-title {
  font-weight: 700;
  color: var(--vessel-accent);
}
.chrome-controls {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 0.25rem;
}
.chrome-sep {
  color: var(--vessel-border);
  font-size: 0.75rem;
}
.span-pill {
  border: 1px solid var(--vessel-border);
  background: var(--vessel-bg-surface);
  color: var(--vessel-text-muted);
  border-radius: 6px;
  font-size: 0.7rem;
  padding: 2px 6px;
  cursor: pointer;
}
.span-pill.active {
  background: var(--vessel-accent);
  color: #0b0b12;
  font-weight: 700;
  border-color: transparent;
}
.span-pill.danger-pill:hover {
  border-color: var(--vessel-danger);
  color: var(--vessel-danger);
}
.core-stats-widget,
.catalog-widget-card,
.plugin-dsl-box {
  padding: 1rem;
  flex: 1;
}
.core-inline-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 0.75rem;
  flex-wrap: wrap;
}
.core-inline-sub {
  margin: 0.15rem 0 0;
  font-size: 0.78rem;
}
.stats-mini-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 0.55rem;
  margin-top: 0.6rem;
}
.sm-tile {
  display: flex;
  flex-direction: column;
  padding: 0.5rem 0.65rem;
  border-radius: 8px;
  background: var(--vessel-bg-elevated);
}
.dice-widget-card {
  display: flex;
  flex-direction: column;
  gap: 0.65rem;
}
.dice-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 0.75rem;
}
.dice-title-wrap {
  display: flex;
  align-items: center;
  gap: 0.6rem;
}
.dice-icon-badge {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 38px;
  height: 38px;
  border-radius: 10px;
  background: color-mix(in srgb, var(--vessel-accent) 18%, var(--vessel-bg-elevated));
  color: var(--vessel-accent);
  border: 1px solid color-mix(in srgb, var(--vessel-accent) 45%, var(--vessel-border));
}
.dice-icon-badge.is-rolling,
.dice-spin {
  animation: dice-tumble 0.42s cubic-bezier(0.22, 1, 0.36, 1);
}
@keyframes dice-tumble {
  0% { transform: rotate(0deg) scale(1); }
  45% { transform: rotate(190deg) scale(1.18); }
  100% { transform: rotate(360deg) scale(1); }
}
.dice-pills-row {
  display: flex;
  flex-wrap: wrap;
  justify-content: space-between;
  gap: 0.45rem;
}
.dice-pill-group {
  display: flex;
  gap: 0.25rem;
}
.dice-pick-box {
  display: flex;
  align-items: center;
  gap: 0.75rem;
  padding: 0.55rem;
  border-radius: 10px;
  background: var(--vessel-bg-elevated);
  border: 1px solid var(--vessel-border);
}
.dice-pick-poster {
  width: 52px;
  height: 76px;
  object-fit: cover;
  border-radius: 7px;
  flex-shrink: 0;
}
.dice-pick-meta {
  display: flex;
  flex-direction: column;
  gap: 0.15rem;
  min-width: 0;
}
.cw-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 0.5rem;
  margin-bottom: 0.65rem;
}
.cw-sub-heading {
  font-size: 0.78rem;
  font-weight: 600;
  margin-bottom: 0.4rem;
}
.cw-rail-strip {
  display: flex;
  gap: 0.8rem;
  overflow-x: auto;
  padding-bottom: 0.25rem;
}
.cw-slot-card {
  width: 148px;
  flex-shrink: 0;
}
.cw-mini-tile {
  position: relative;
  display: flex;
  flex-direction: column;
  width: 210px;
  flex-shrink: 0;
  border-radius: 10px;
  overflow: hidden;
  border: 1px solid var(--vessel-border);
  background: var(--vessel-bg-elevated);
  padding: 0;
  color: inherit;
  text-align: left;
  cursor: pointer;
}
.cw-mini-tile:hover {
  border-color: var(--vessel-accent);
}
.cw-mini-img {
  width: 100%;
  height: 112px;
  object-fit: cover;
  display: block;
}
.cw-mini-meta {
  display: flex;
  flex-direction: column;
  gap: 0.15rem;
  padding: 0.45rem 0.6rem;
  font-size: 0.78rem;
}
.cw-mini-meta strong {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.cw-mini-prog {
  height: 3px;
  width: 100%;
  background: rgba(255, 255, 255, 0.14);
}
.cw-mini-prog-fill {
  height: 100%;
  background: var(--vessel-accent);
}
@media (max-width: 900px) {
  .bento-12-grid {
    grid-template-columns: repeat(6, minmax(0, 1fr));
  }
  .bento-grid-host.is-home-screen .bento-12-grid {
    padding: 0 1.25rem 2rem;
  }
  .bento-cell.is-hero-bleed {
    margin-inline: -1.25rem;
  }
}
</style>
