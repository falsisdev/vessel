<script setup lang="ts">
import { computed, nextTick, onMounted, onUnmounted, ref, shallowRef, useTemplateRef, watch } from 'vue'
import {
  ArrowDown,
  ArrowUp,
  Eye,
  EyeOff,
  GripVertical,
  Sparkles,
  X,
} from 'lucide-vue-next'
import { isTauriRuntime, vesselApi } from '@/api/vessel'
import { useI18n } from '@/composables/useI18n'
import { useUiPreferences } from '@/composables/useUiPreferences'
import { resolveLiveGroupName } from '@/utils/liveTv'
import type {
  HeroBannerMode,
  HomeSection,
  HomeShelfResult,
  MediaSummary,
  PluginListEntry,
} from '@/types/vessel'

export interface HomeCatalogEntry {
  key: string
  pluginId: string
  pluginName: string
  section: HomeSection
  isHidden: boolean
}

const props = defineProps<{
  open: boolean
  eligiblePlugins: PluginListEntry[]
  activeHomePluginIds: string[]
  activeHeroPluginIds: string[]
  shelves: HomeShelfResult[]
  livePluginIdSet: ReadonlySet<string>
}>()

const emit = defineEmits<{
  close: []
  apply: []
  softRefresh: []
  resetHeroIndex: []
}>()

const { t } = useI18n()
const { uiPreferences, savePreferences } = useUiPreferences()

const orderListRef = useTemplateRef<HTMLElement>('orderListRef')
const draggingCatalogIndex = shallowRef<number | null>(null)
const modalFetchedShelves = ref<Record<string, HomeShelfResult>>({})

function normalizeShelfItem(item: MediaSummary, pluginId: string): MediaSummary {
  if (item.pluginId === pluginId) return item
  return { ...item, pluginId }
}

function catalogSectionKey(pluginId: string, sectionId: string): string {
  return `${pluginId}::${sectionId}`
}

function buildCatalogEntries(
  sourceShelves: HomeShelfResult[],
  allowedIds: string[],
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
    if (!allowed.has(shelf.pluginId) || props.livePluginIdSet.has(shelf.pluginId)) continue
    const pRank = pluginRank.get(shelf.pluginId) ?? 9999
    shelf.sections.forEach((sec, secIdx) => {
      const items = sec.items
        .filter((it) => it.type !== 'live')
        .map((it) => normalizeShelfItem(it, shelf.pluginId))
      if (!items.length) return
      const key = catalogSectionKey(shelf.pluginId, sec.id)
      const isHidden = hiddenSet.has(key) || hiddenSet.has(sec.id)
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

const groupedEnabledPlugins = computed(() => {
  const buckets = new Map<string, PluginListEntry[]>()
  for (const p of props.eligiblePlugins) {
    const group = resolveLiveGroupName(p)
    const arr = buckets.get(group)
    if (arr) arr.push(p)
    else buckets.set(group, [p])
  }
  return Array.from(buckets.entries()).map(([name, items]) => ({ name, items }))
})

const modalCombinedShelves = computed<HomeShelfResult[]>(() => {
  const byPid = new Map<string, HomeShelfResult>()
  for (const s of props.shelves) byPid.set(s.pluginId, s)
  for (const [pid, s] of Object.entries(modalFetchedShelves.value)) {
    if (!byPid.has(pid)) byPid.set(pid, s)
  }
  return Array.from(byPid.values())
})

const modalCatalogItems = computed<HomeCatalogEntry[]>(() =>
  buildCatalogEntries(modalCombinedShelves.value, props.activeHomePluginIds),
)

const hiddenCatalogCount = computed(
  () => modalCatalogItems.value.filter((c) => c.isHidden).length,
)

watch(
  [() => props.open, () => props.activeHomePluginIds],
  async ([isOpen, ids]) => {
    if (!isOpen || !isTauriRuntime()) return
    const loaded = new Set([
      ...props.shelves.map((s) => s.pluginId),
      ...Object.keys(modalFetchedShelves.value),
    ])
    const missing = ids.filter((id) => !loaded.has(id))
    if (!missing.length) return
    try {
      const fetched = await vesselApi.getHomeFeeds(missing)
      const next = { ...modalFetchedShelves.value }
      for (const f of fetched) next[f.pluginId] = f
      modalFetchedShelves.value = next
    } catch {
      // Non-fatal
    }
  },
  { immediate: true },
)

function isHomeSelected(pluginId: string): boolean {
  return props.activeHomePluginIds.includes(pluginId)
}

function isHeroSelected(pluginId: string): boolean {
  return props.activeHeroPluginIds.includes(pluginId)
}

async function toggleHomePlugin(pluginId: string): Promise<void> {
  const next = props.activeHomePluginIds.slice()
  const idx = next.indexOf(pluginId)
  if (idx >= 0) next.splice(idx, 1)
  else next.push(pluginId)
  uiPreferences.value.home.selectedPlugins = next
  await savePreferences(uiPreferences.value)
  emit('softRefresh')
}

async function toggleGroupOnHome(items: PluginListEntry[], enable: boolean): Promise<void> {
  const next = new Set(props.activeHomePluginIds)
  for (const item of items) {
    if (enable) next.add(item.manifest.id)
    else next.delete(item.manifest.id)
  }
  uiPreferences.value.home.selectedPlugins = Array.from(next)
  await savePreferences(uiPreferences.value)
  emit('softRefresh')
}

async function toggleHeroPlugin(pluginId: string): Promise<void> {
  const next = props.activeHeroPluginIds.slice()
  const idx = next.indexOf(pluginId)
  if (idx >= 0) next.splice(idx, 1)
  else next.push(pluginId)
  uiPreferences.value.home.heroPlugins = next.length > 0 ? next : null
  emit('resetHeroIndex')
  await savePreferences(uiPreferences.value)
  emit('softRefresh')
}

async function clearHeroPlugins(): Promise<void> {
  uiPreferences.value.home.heroPlugins = null
  emit('resetHeroIndex')
  await savePreferences(uiPreferences.value)
  emit('softRefresh')
}

async function setHeroBannerMode(mode: HeroBannerMode): Promise<void> {
  uiPreferences.value.home.heroBanner = mode
  await savePreferences(uiPreferences.value)
}

async function setSectionViewMode(mode: 'rail' | 'grid' | 'compact_list'): Promise<void> {
  uiPreferences.value.home.sectionViewMode = mode
  await savePreferences(uiPreferences.value)
}

function moveCatalogItem(key: string, delta: -1 | 1): void {
  const keys = modalCatalogItems.value.map((c) => c.key)
  const curIdx = keys.indexOf(key)
  const targetIdx = curIdx + delta
  if (curIdx < 0 || targetIdx < 0 || targetIdx >= keys.length) return
  const [moved] = keys.splice(curIdx, 1)
  if (!moved) return
  keys.splice(targetIdx, 0, moved)
  uiPreferences.value.home.catalogOrder = keys
  void savePreferences(uiPreferences.value)
  const preferDir = delta === -1 ? (targetIdx > 0 ? 'up' : 'down') : (targetIdx < keys.length - 1 ? 'down' : 'up')
  void nextTick(() => {
    const el = orderListRef.value?.querySelector(
      `[data-catalog-key="${CSS.escape(key)}"] [data-move-dir="${preferDir}"]`,
    )
    if (el instanceof HTMLElement) el.focus()
  })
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

function startOrderDrag(index: number, ev: PointerEvent): void {
  if (ev.button !== 0) return
  ev.preventDefault()
  draggingCatalogIndex.value = index

  const onMove = (moveEv: PointerEvent) => {
    const listEl = orderListRef.value
    const curIdx = draggingCatalogIndex.value
    if (!listEl || curIdx === null) return
    const rows = Array.from(listEl.children) as HTMLElement[]
    let targetIdx = curIdx
    for (let i = 0; i < rows.length; i++) {
      const row = rows[i]
      if (!row) continue
      const rect = row.getBoundingClientRect()
      const midY = rect.top + rect.height / 2
      if (moveEv.clientY < midY) {
        targetIdx = i
        break
      }
      targetIdx = i
    }
    if (targetIdx !== curIdx) {
      const next = modalCatalogItems.value.map((c) => c.key)
      const [moved] = next.splice(curIdx, 1)
      if (!moved) return
      next.splice(targetIdx, 0, moved)
      uiPreferences.value.home.catalogOrder = next
      draggingCatalogIndex.value = targetIdx
    }
  }

  const onUp = () => {
    window.removeEventListener('pointermove', onMove)
    window.removeEventListener('pointerup', onUp)
    window.removeEventListener('pointercancel', onUp)
    draggingCatalogIndex.value = null
    void savePreferences(uiPreferences.value)
  }

  window.addEventListener('pointermove', onMove)
  window.addEventListener('pointerup', onUp)
  window.addEventListener('pointercancel', onUp)
}

function handleKeydown(ev: KeyboardEvent): void {
  if (!props.open) return
  if (ev.key === 'Escape') {
    ev.stopPropagation()
    emit('close')
  }
}

onMounted(() => {
  window.addEventListener('keydown', handleKeydown)
})

onUnmounted(() => {
  window.removeEventListener('keydown', handleKeydown)
})
</script>

<template>
  <Teleport to="body">
    <Transition name="modal-pop">
      <div
        v-if="open"
        class="home-modal-backdrop"
        role="dialog"
        aria-modal="true"
        :aria-label="t('home.modal_title')"
        @click.self="emit('close')"
      >
        <div class="v-card home-picker-modal">
          <div class="picker-head">
            <div>
              <h3 class="picker-title">{{ t('home.modal_title') }}</h3>
              <p class="v-muted picker-sub">
                {{ t('home.modal_subtitle') }}
              </p>
            </div>
            <button
              type="button"
              class="v-btn v-btn-icon"
              :aria-label="t('common.close')"
              @click="emit('close')"
            >
              <X :size="16" aria-hidden="true" />
            </button>
          </div>

          <div class="picker-groups">
            <div class="hero-source-section">
              <div class="picker-group-head">
                <strong>{{ t('settings.hero_banner') }}</strong>
              </div>
              <div class="hero-chip-grid">
                <button
                  v-for="modeOpt in (['full', 'compact', 'hidden'] as const)"
                  :key="`hero-mode-${modeOpt}`"
                  type="button"
                  class="hero-source-chip"
                  :class="{ checked: uiPreferences.home.heroBanner === modeOpt }"
                  @click="setHeroBannerMode(modeOpt)"
                >
                  <span>{{ t(`settings.hero_${modeOpt}`) }}</span>
                </button>
              </div>

              <div class="picker-group-head" style="margin-top: 0.35rem">
                <strong>{{ t('home.section_view_mode') }}</strong>
              </div>
              <div class="hero-chip-grid">
                <button
                  v-for="vm in (['rail', 'grid', 'compact_list'] as const)"
                  :key="`sec-vm-${vm}`"
                  type="button"
                  class="hero-source-chip"
                  :class="{ checked: uiPreferences.home.sectionViewMode === vm }"
                  @click="setSectionViewMode(vm)"
                >
                  <span>{{ t(`home.view_${vm}`) }}</span>
                </button>
              </div>

              <div class="picker-group-head" style="margin-top: 0.35rem">
                <strong>{{ t('home.hero_source_title') }}</strong>
                <button
                  type="button"
                  class="v-btn v-btn-sm"
                  :disabled="!activeHeroPluginIds.length"
                  @click="clearHeroPlugins"
                >
                  {{ t('home.hero_source_auto') }}
                </button>
              </div>
              <p class="v-muted picker-hero-sub">
                {{ t('home.hero_source_hint') }}
              </p>
              <div class="hero-chip-grid">
                <button
                  v-for="p in eligiblePlugins"
                  :key="`hero-${p.manifest.id}`"
                  type="button"
                  class="hero-source-chip"
                  :class="{ checked: isHeroSelected(p.manifest.id) }"
                  @click="toggleHeroPlugin(p.manifest.id)"
                >
                  <Sparkles :size="12" aria-hidden="true" />
                  <span>{{ p.manifest.name }}</span>
                </button>
              </div>
            </div>

            <div v-if="modalCatalogItems.length" class="order-section">
              <div class="picker-group-head">
                <div>
                  <strong>{{ t('home.catalog_order_title') }}</strong>
                  <div class="v-muted group-hint">{{ t('home.catalog_order_hint') }}</div>
                </div>
                <button
                  v-if="hiddenCatalogCount"
                  type="button"
                  class="v-btn v-btn-sm"
                  @click="restoreHiddenCatalogs"
                >
                  {{ t('home.show_catalog') }} ({{ hiddenCatalogCount }})
                </button>
              </div>
              <div ref="orderListRef" class="order-list">
                <div
                  v-for="(cat, idx) in modalCatalogItems"
                  :key="cat.key"
                  :data-catalog-key="cat.key"
                  class="order-row"
                  :class="{ 'is-dragging': draggingCatalogIndex === idx, 'is-hidden-cat': cat.isHidden }"
                >
                  <button
                    type="button"
                    class="drag-handle"
                    :title="t('home.catalog_order_hint')"
                    :aria-label="t('home.catalog_order_hint')"
                    @pointerdown="startOrderDrag(idx, $event)"
                  >
                    <GripVertical :size="15" aria-hidden="true" />
                  </button>
                  <span class="order-index">{{ idx + 1 }}</span>
                  <div class="order-name-col">
                    <span class="order-name">{{ cat.section.title }}</span>
                    <span class="v-muted order-plugin-sub">{{ cat.pluginName }}</span>
                  </div>
                  <div class="order-btns">
                    <button
                      type="button"
                      class="v-btn v-btn-icon v-btn-sm"
                      data-move-dir="up"
                      :disabled="idx === 0"
                      :aria-label="t('iptv.move_up')"
                      @click="moveCatalogItem(cat.key, -1)"
                    >
                      <ArrowUp :size="13" aria-hidden="true" />
                    </button>
                    <button
                      type="button"
                      class="v-btn v-btn-icon v-btn-sm"
                      data-move-dir="down"
                      :disabled="idx === modalCatalogItems.length - 1"
                      :aria-label="t('iptv.move_down')"
                      @click="moveCatalogItem(cat.key, 1)"
                    >
                      <ArrowDown :size="13" aria-hidden="true" />
                    </button>
                    <button
                      type="button"
                      class="v-btn v-btn-icon v-btn-sm"
                      :title="cat.isHidden ? t('home.show_catalog') : t('home.hide_catalog')"
                      :aria-label="cat.isHidden ? t('home.show_catalog') : t('home.hide_catalog')"
                      @click="toggleCatalogHidden(cat)"
                    >
                      <EyeOff v-if="cat.isHidden" :size="14" aria-hidden="true" />
                      <Eye v-else :size="14" aria-hidden="true" />
                    </button>
                  </div>
                </div>
              </div>
            </div>

            <div v-for="group in groupedEnabledPlugins" :key="group.name" class="picker-group">
              <div class="picker-group-head">
                <strong>{{ group.name }}</strong>
                <div class="picker-group-btns">
                  <button
                    type="button"
                    class="v-btn v-btn-sm"
                    @click="toggleGroupOnHome(group.items, true)"
                  >
                    {{ t('common.all') }}
                  </button>
                  <button
                    type="button"
                    class="v-btn v-btn-sm"
                    @click="toggleGroupOnHome(group.items, false)"
                  >
                    {{ t('common.none') }}
                  </button>
                </div>
              </div>

              <div class="picker-grid">
                <label
                  v-for="p in group.items"
                  :key="p.manifest.id"
                  class="picker-item"
                  :class="{ checked: isHomeSelected(p.manifest.id) }"
                >
                  <input
                    type="checkbox"
                    :checked="isHomeSelected(p.manifest.id)"
                    @change="toggleHomePlugin(p.manifest.id)"
                  />
                  <span class="picker-item-name">{{ p.manifest.name }}</span>
                </label>
              </div>
            </div>
          </div>

          <div class="picker-foot">
            <span class="v-muted">{{ activeHomePluginIds.length }} / {{ eligiblePlugins.length }}</span>
            <button type="button" class="v-btn v-btn-primary" @click="emit('apply')">
              {{ t('common.save') }}
            </button>
          </div>
        </div>
      </div>
    </Transition>
  </Teleport>
</template>

<style scoped>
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

.order-row.is-hidden-cat {
  opacity: 0.56;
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
</style>
