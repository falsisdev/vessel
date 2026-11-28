<script setup lang="ts">
import { computed, shallowRef, watch } from 'vue'
import { Dices, Layers, Plus, Puzzle, Search, X } from 'lucide-vue-next'
import { useHomeCache } from '@/composables/useHomeCache'
import { useStudio } from '@/composables/useStudio'
import { isLiveTvPlugin, isNonCatalogPlugin } from '@/utils/liveTv'
import type { StudioScreenKind, WidgetCatalogEntry } from '@/types/vessel'

const {
  widgetStoreOpen,
  widgetCatalog,
  activeStudioScreen,
  addWidgetToScreen,
  refreshWidgetCatalog,
} = useStudio()

const { cachedShelves, cachedPlugins } = useHomeCache()

const searchQuery = shallowRef('')
const selectedCategory = shallowRef('all')
const selectedScreen = shallowRef<StudioScreenKind>('home')

const SCREEN_OPTIONS: Array<{ id: StudioScreenKind; label: string }> = [
  { id: 'home', label: 'Ana Sayfa' },
  { id: 'search', label: 'Ara' },
  { id: 'library', label: 'Kitaplık' },
  { id: 'details', label: 'İçerik Detayı' },
  { id: 'live_tv', label: 'Canlı TV' },
  { id: 'downloads', label: 'İndirilenler' },
  { id: 'settings', label: 'Ayarlar' },
]

watch(
  widgetStoreOpen,
  (open) => {
    if (open) {
      selectedScreen.value = activeStudioScreen.value || 'home'
    }
  },
  { immediate: true },
)

const dynamicCatalogEntries = computed<WidgetCatalogEntry[]>(() => {
  const entries: WidgetCatalogEntry[] = []
  const vodPlugins = cachedPlugins.value.filter(
    (p) => p.enabled && !isLiveTvPlugin(p) && !isNonCatalogPlugin(p),
  )

  for (const p of vodPlugins) {
    entries.push({
      widgetId: `plugin_catalog_all::${p.manifest.id}`,
      source: 'plugin',
      pluginId: p.manifest.id,
      title: `${p.manifest.name} · Tüm Raflar`,
      description: `${p.manifest.name} eklentisinden gelen tüm katalog kategorilerini tek widget içinde gösterir.`,
      category: 'catalogs',
      icon: 'layers',
      supportedScreens: ['home', 'search', 'library'],
      defaultCols: 12,
      minCols: 4,
      maxCols: 12,
      defaultHeight: 'standard',
      resizable: true,
      configurable: true,
      removable: true,
    })
  }

  for (const shelf of cachedShelves.value) {
    const plug = vodPlugins.find((p) => p.manifest.id === shelf.pluginId)
    if (!plug) continue
    for (const sec of shelf.sections) {
      if (!sec.items.length) continue
      entries.push({
        widgetId: `plugin_catalog::${shelf.pluginId}::${sec.id}`,
        source: 'plugin',
        pluginId: shelf.pluginId,
        moduleId: sec.id,
        title: `${shelf.pluginName} · ${sec.title}`,
        description: `"${sec.title}" katalog akışını istediğin sayfaya ayrı widget olarak ekle (${sec.items.length} içerik).`,
        category: 'catalogs',
        icon: 'layers',
        supportedScreens: ['home', 'search', 'library'],
        defaultCols: 12,
        minCols: 4,
        maxCols: 12,
        defaultHeight: 'standard',
        resizable: true,
        configurable: true,
        removable: true,
      })
    }
  }
  return entries
})

const mergedCatalog = computed<WidgetCatalogEntry[]>(() => [
  ...widgetCatalog.value,
  ...dynamicCatalogEntries.value,
])

const filtered = computed(() => {
  const q = searchQuery.value.trim().toLowerCase()
  return mergedCatalog.value.filter((item) => {
    if (selectedCategory.value !== 'all' && item.category !== selectedCategory.value) {
      return false
    }
    if (!q) return true
    return (
      item.title.toLowerCase().includes(q) ||
      item.description.toLowerCase().includes(q) ||
      (item.pluginId ?? '').toLowerCase().includes(q)
    )
  })
})

function addEntry(entry: WidgetCatalogEntry): void {
  addWidgetToScreen(entry, selectedScreen.value)
}

function screenLabel(id: StudioScreenKind): string {
  return SCREEN_OPTIONS.find((s) => s.id === id)?.label ?? id
}
</script>

<template>
  <Teleport to="body">
    <Transition name="modal-pop">
      <div v-if="widgetStoreOpen" class="studio-backdrop" @click.self="widgetStoreOpen = false">
        <div class="v-card widget-store-modal">
          <div class="ws-head">
            <div>
              <strong>Vessel Widget Store</strong>
              <p class="v-muted" style="margin: 0.2rem 0 0; font-size: 0.82rem">
                Yerleşik blokları, eklenti katalog raflarını ve eklentilerin sunduğu UI DSL modüllerini aktif sayfaya ekle.
              </p>
            </div>
            <button type="button" class="v-btn v-btn-sm" @click="widgetStoreOpen = false">
              <X :size="14" /> Kapat
            </button>
          </div>

          <div class="ws-target-bar">
            <span class="v-muted" style="font-size: 0.8rem; font-weight: 600">Hedef Sayfa:</span>
            <select v-model="selectedScreen" aria-label="Hedef sayfa" class="v-select ws-screen-select">
              <option v-for="opt in SCREEN_OPTIONS" :key="opt.id" :value="opt.id">
                {{ opt.label }}
              </option>
            </select>
            <span class="v-badge v-badge-accent">Eklenen en başa yerleşir</span>
          </div>

          <div class="ws-filters">
            <div class="ws-search">
              <Search :size="14" />
              <input v-model="searchQuery" type="text" class="v-input" placeholder="Widget, eklenti veya katalog ara..." />
            </div>
            <div class="ws-cats">
              <button
                v-for="cat in [
                  { k: 'all', label: 'Tümü' },
                  { k: 'catalogs', label: 'Katalog Akışları' },
                  { k: 'home', label: 'Temel Bloklar' },
                  { k: 'plugin', label: 'DSL Modülleri' },
                  { k: 'stats', label: 'İstatistik' },
                  { k: 'tools', label: 'Araçlar' },
                ]"
                :key="cat.k"
                type="button"
                class="v-btn v-btn-sm"
                :class="{ 'v-btn-accent': selectedCategory === cat.k }"
                @click="selectedCategory = cat.k"
              >
                {{ cat.label }}
              </button>
              <button type="button" class="v-btn v-btn-sm" @click="refreshWidgetCatalog">Yenile</button>
            </div>
          </div>

          <div class="ws-grid">
            <div v-for="entry in filtered" :key="entry.widgetId" class="v-card ws-item">
              <div class="ws-item-head">
                <div class="ws-item-title">
                  <Dices v-if="entry.icon === 'dices'" :size="15" />
                  <Layers v-else-if="entry.category === 'catalogs'" :size="15" />
                  <Puzzle v-else :size="15" />
                  <strong>{{ entry.title }}</strong>
                </div>
                <span class="v-badge" :class="{ 'v-badge-accent': entry.source === 'plugin' }">
                  {{ entry.source === 'plugin' ? entry.pluginId : 'Yerleşik' }}
                </span>
              </div>
              <p class="v-muted ws-desc">{{ entry.description }}</p>
              <div class="ws-meta">
                <span class="v-badge">{{ entry.defaultCols }} Sütun</span>
                <span v-if="entry.resizable" class="v-badge">Boyutlandırılabilir</span>
              </div>
              <div class="ws-actions">
                <button
                  type="button"
                  class="v-btn v-btn-sm v-btn-primary"
                  @click="addEntry(entry)"
                >
                  <Plus :size="13" /> {{ screenLabel(selectedScreen) }} Başına Ekle
                </button>
              </div>
            </div>
          </div>
        </div>
      </div>
    </Transition>
  </Teleport>
</template>

<style scoped>
.studio-backdrop {
  position: fixed;
  inset: 0;
  background: rgba(5, 6, 12, 0.72);
  display: flex;
  align-items: center;
  justify-content: center;
  z-index: 120;
  padding: 1rem;
}
.widget-store-modal {
  width: min(940px, 100%);
  max-height: 86vh;
  display: flex;
  flex-direction: column;
  gap: 0.75rem;
  overflow: hidden;
}
.ws-head {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  gap: 1rem;
}
.ws-target-bar {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 0.55rem;
  padding: 0.45rem 0.65rem;
  border-radius: 10px;
  background: var(--vessel-bg-elevated);
  border: 1px solid var(--vessel-border);
}
.ws-screen-select {
  height: 30px;
  font-size: 0.82rem;
  padding: 0 0.55rem;
}
.ws-filters {
  display: flex;
  flex-wrap: wrap;
  gap: 0.65rem;
  align-items: center;
}
.ws-search {
  display: flex;
  align-items: center;
  gap: 0.4rem;
  flex: 1 1 220px;
}
.ws-cats {
  display: flex;
  flex-wrap: wrap;
  gap: 0.35rem;
}
.ws-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(255px, 1fr));
  gap: 0.75rem;
  overflow-y: auto;
  padding-right: 0.25rem;
}
.ws-item {
  display: flex;
  flex-direction: column;
  gap: 0.45rem;
  background: var(--vessel-bg-elevated);
}
.ws-item-head,
.ws-item-title,
.ws-meta,
.ws-actions {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 0.4rem;
}
.ws-meta,
.ws-actions {
  justify-content: flex-start;
}
.ws-desc {
  margin: 0;
  font-size: 0.8rem;
  flex: 1;
}
</style>
