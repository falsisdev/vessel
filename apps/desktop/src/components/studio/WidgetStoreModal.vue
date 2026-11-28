<script setup lang="ts">
import { computed, shallowRef } from 'vue'
import { Plus, Puzzle, Search, X } from 'lucide-vue-next'
import { useStudio } from '@/composables/useStudio'
import type { StudioScreenKind, WidgetCatalogEntry } from '@/types/vessel'

const {
  widgetStoreOpen,
  widgetCatalog,
  addWidgetToScreen,
  refreshWidgetCatalog,
} = useStudio()

const searchQuery = shallowRef('')
const selectedCategory = shallowRef('all')

const filtered = computed(() => {
  const q = searchQuery.value.trim().toLowerCase()
  return widgetCatalog.value.filter((item) => {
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

function addEntry(entry: WidgetCatalogEntry, targetScreen?: StudioScreenKind): void {
  const screen = targetScreen ?? entry.supportedScreens[0] ?? 'home'
  addWidgetToScreen(entry, screen)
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
                Yerleşik blokları ve eklentilerin sunduğu özel DSL widget modüllerini ekranına ekle.
              </p>
            </div>
            <button type="button" class="v-btn v-btn-sm" @click="widgetStoreOpen = false">
              <X :size="14" /> Kapat
            </button>
          </div>

          <div class="ws-filters">
            <div class="ws-search">
              <Search :size="14" />
              <input v-model="searchQuery" type="text" class="v-input" placeholder="Widget veya eklenti ara..." />
            </div>
            <div class="ws-cats">
              <button
                v-for="cat in [
                  { k: 'all', label: 'Tümü' },
                  { k: 'home', label: 'Ana Sayfa' },
                  { k: 'plugin', label: 'Eklenti Modülleri' },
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
                  <Puzzle :size="15" />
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
                  <Plus :size="13" /> Ekrana Ekle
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
  width: min(900px, 100%);
  max-height: 86vh;
  display: flex;
  flex-direction: column;
  gap: 0.9rem;
  overflow: hidden;
}
.ws-head {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  gap: 1rem;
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
  grid-template-columns: repeat(auto-fill, minmax(250px, 1fr));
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
