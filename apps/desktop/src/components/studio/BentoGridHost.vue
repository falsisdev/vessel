<script setup lang="ts">
import { computed, onMounted, shallowRef, watch } from 'vue'
import { ArrowDown, ArrowUp, EyeOff, Plus, Settings2 } from 'lucide-vue-next'
import { isTauriRuntime, vesselApi } from '@/api/vessel'
import PluginDslRenderer from '@/components/studio/PluginDslRenderer.vue'
import { useStudio } from '@/composables/useStudio'
import { useLibraryState } from '@/composables/useLibraryState'
import type { ScreenWidgetPlacement, StudioScreenKind, UiDslDocument } from '@/types/vessel'

const props = defineProps<{
  screen: StudioScreenKind
}>()

const {
  studioEditMode,
  widgetStoreOpen,
  getScreenWidgets,
  setScreenWidgets,
  widgetCatalog,
} = useStudio()

const { libraryMap } = useLibraryState()
const dslDocs = shallowRef<Record<string, UiDslDocument>>({})
const loadingModules = shallowRef<Record<string, boolean>>({})

const widgets = computed(() =>
  getScreenWidgets(props.screen).filter((w) => studioEditMode.value || w.visible),
)

function parsePluginWidgetId(widgetId: string): { pluginId: string; moduleId: string } | null {
  if (!widgetId.startsWith('plugin:')) return null
  const parts = widgetId.split(':')
  if (parts.length < 3) return null
  return { pluginId: parts[1]!, moduleId: parts.slice(2).join(':') }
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

onMounted(() => {
  for (const w of widgets.value) {
    if (w.visible && parsePluginWidgetId(w.widgetId)) {
      void refreshPluginWidget(w)
    }
  }
})

function moveWidget(idx: number, delta: -1 | 1): void {
  const list = [...getScreenWidgets(props.screen)]
  const targetIdx = idx + delta
  if (targetIdx < 0 || targetIdx >= list.length) return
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

function toggleVisibility(w: ScreenWidgetPlacement): void {
  const list = getScreenWidgets(props.screen).map((item) =>
    item.instanceId === w.instanceId ? { ...item, visible: !item.visible } : item,
  )
  setScreenWidgets(props.screen, list)
}

function widgetTitle(w: ScreenWidgetPlacement): string {
  if (w.titleOverride) return w.titleOverride
  return widgetCatalog.value.find((c) => c.widgetId === w.widgetId)?.title ?? w.widgetId
}

const libraryCounts = computed(() => {
  const items = Object.values(libraryMap.value)
  return {
    total: items.length,
    watching: items.filter((i) => i.status === 'watching').length,
    completed: items.filter((i) => i.status === 'completed').length,
    planned: items.filter((i) => i.status === 'plan_to_watch').length,
  }
})
</script>

<template>
  <div class="bento-grid-host" :class="{ 'is-editing': studioEditMode }">
    <div v-if="studioEditMode" class="bento-toolbar v-card">
      <div class="bt-left">
        <Settings2 :size="15" />
        <strong>Görsel Stüdyo Modu — {{ screen.toUpperCase() }}</strong>
        <span class="v-muted">12 Sütunlu Bento Düzeni</span>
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
      <template v-for="(w, idx) in widgets" :key="w.instanceId">
        <div
          class="bento-cell"
          :class="{ 'is-hidden-preview': !w.visible, 'is-editing': studioEditMode }"
          :style="{ gridColumn: `span ${Math.min(12, Math.max(1, w.colSpan))} / span ${Math.min(12, Math.max(1, w.colSpan))}` }"
        >
          <div v-if="studioEditMode" class="bento-cell-chrome">
            <span class="chrome-title">{{ widgetTitle(w) }}</span>
            <div class="chrome-controls">
              <button
                v-for="spanOpt in [3, 4, 6, 9, 12]"
                :key="spanOpt"
                type="button"
                class="span-pill"
                :class="{ active: w.colSpan === spanOpt }"
                @click="setColSpan(w, spanOpt)"
              >
                {{ spanOpt }}c
              </button>
              <button type="button" class="span-pill" @click="moveWidget(idx, -1)">
                <ArrowUp :size="12" />
              </button>
              <button type="button" class="span-pill" @click="moveWidget(idx, 1)">
                <ArrowDown :size="12" />
              </button>
              <button type="button" class="span-pill" @click="toggleVisibility(w)">
                <EyeOff :size="12" />
              </button>
            </div>
          </div>

          <!-- Core Slots & Plugin DSL Widgets -->
          <slot v-if="w.widgetId.startsWith('core.') && $slots[w.widgetId]" :name="w.widgetId" :widget="w" />

          <div v-else-if="w.widgetId === 'core.home.library_stats'" class="v-card core-stats-widget">
            <strong>Kütüphane Özeti</strong>
            <div class="stats-mini-grid">
              <div class="sm-tile"><span class="v-muted">Toplam</span><strong>{{ libraryCounts.total }}</strong></div>
              <div class="sm-tile"><span class="v-muted">İzleniyor</span><strong>{{ libraryCounts.watching }}</strong></div>
              <div class="sm-tile"><span class="v-muted">Tamamlanan</span><strong>{{ libraryCounts.completed }}</strong></div>
              <div class="sm-tile"><span class="v-muted">Planlanan</span><strong>{{ libraryCounts.planned }}</strong></div>
            </div>
          </div>

          <div v-else-if="w.widgetId === 'core.home.recent_iptv'" class="v-card core-stats-widget">
            <div style="display: flex; align-items: center; justify-content: space-between; gap: 0.6rem">
              <strong>Canlı TV Hızlı Geçiş</strong>
              <RouterLink to="/iptv" class="v-btn v-btn-sm">Kanalları Aç</RouterLink>
            </div>
          </div>

          <div v-else-if="w.widgetId === 'core.home.quick_random'" class="v-card core-stats-widget">
            <div style="display: flex; align-items: center; justify-content: space-between; gap: 0.6rem">
              <strong>Keşfet / Rastgele</strong>
              <RouterLink to="/search" class="v-btn v-btn-sm v-btn-primary">Katalogda Ara</RouterLink>
            </div>
          </div>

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
  margin-bottom: 0.9rem;
  padding: 0.65rem 0.9rem;
  border-color: var(--vessel-accent);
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
  gap: 1rem;
  align-items: start;
}
.bento-cell {
  min-width: 0;
}
.bento-cell.is-editing {
  outline: 1.5px dashed color-mix(in srgb, var(--vessel-accent) 55%, transparent);
  border-radius: var(--vessel-radius);
  padding: 0.35rem;
}
.bento-cell.is-hidden-preview {
  opacity: 0.4;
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
.chrome-title {
  font-weight: 700;
  color: var(--vessel-accent);
}
.chrome-controls {
  display: flex;
  flex-wrap: wrap;
  gap: 0.25rem;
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
.core-stats-widget {
  padding: 0.9rem;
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
.plugin-dsl-box {
  padding: 0.85rem;
}
@media (max-width: 900px) {
  .bento-12-grid {
    grid-template-columns: repeat(6, minmax(0, 1fr));
  }
}
</style>
