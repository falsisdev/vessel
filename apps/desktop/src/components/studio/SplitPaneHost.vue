<script setup lang="ts">
import { computed } from 'vue'
import { ExternalLink, X } from 'lucide-vue-next'
import { useStudio } from '@/composables/useStudio'
import DetailsView from '@/views/DetailsView.vue'
import DownloadsView from '@/views/DownloadsView.vue'
import ExtensionsView from '@/views/ExtensionsView.vue'
import HomeView from '@/views/HomeView.vue'
import IptvView from '@/views/IptvView.vue'
import LibraryView from '@/views/LibraryView.vue'
import PlayerView from '@/views/PlayerView.vue'
import SearchView from '@/views/SearchView.vue'
import SettingsView from '@/views/SettingsView.vue'

const props = defineProps<{
  paneIndex: number
  routePath: string
}>()

const { splitPaneRoutes, setSplitLayout, mutateActiveProfile } = useStudio()

const views = {
  home: HomeView,
  search: SearchView,
  library: LibraryView,
  iptv: IptvView,
  downloads: DownloadsView,
  extensions: ExtensionsView,
  settings: SettingsView,
  details: DetailsView,
  player: PlayerView,
}

const resolved = computed(() => {
  const path = (props.routePath || '/').split('?')[0] || '/'
  const parts = path.split('/').filter(Boolean)
  if (parts[0] === 'details' && parts[1] && parts[2]) {
    return {
      comp: views.details,
      props: {
        pluginId: decodeURIComponent(parts[1]),
        nativeId: decodeURIComponent(parts[2]),
      },
    }
  }
  if (parts[0] === 'watch' && parts[1] && parts[2]) {
    return {
      comp: views.player,
      props: {
        pluginId: decodeURIComponent(parts[1]),
        nativeId: decodeURIComponent(parts[2]),
      },
    }
  }
  const map: Record<string, keyof typeof views> = {
    '': 'home',
    search: 'search',
    library: 'library',
    iptv: 'iptv',
    downloads: 'downloads',
    extensions: 'extensions',
    settings: 'settings',
  }
  const key = map[parts[0] ?? ''] ?? 'home'
  return { comp: views[key], props: {} }
})

const quickRoutes = [
  { label: 'Ana Sayfa', path: '/' },
  { label: 'Ara', path: '/search' },
  { label: 'Kitaplık', path: '/library' },
  { label: 'Canlı TV', path: '/iptv' },
  { label: 'İndirilenler', path: '/downloads' },
  { label: 'Ayarlar', path: '/settings' },
]

function setPaneRoute(nextPath: string): void {
  splitPaneRoutes.value = { ...splitPaneRoutes.value, [props.paneIndex]: nextPath }
}

function focusPane(): void {
  mutateActiveProfile((p) => ({
    ...p,
    tabSession: { ...p.tabSession, activePaneIndex: props.paneIndex },
  }))
}
</script>

<template>
  <div class="split-pane-box" @pointerdown="focusPane">
    <div class="split-pane-head">
      <span class="split-pane-badge">Bölme {{ paneIndex + 1 }}</span>
      <select
        :value="routePath"
        aria-label="Bölme sayfası"
        class="v-select split-pane-select"
        @change="setPaneRoute(($event.target as HTMLSelectElement).value)"
      >
        <option v-for="r in quickRoutes" :key="r.path" :value="r.path">
          {{ r.label }}
        </option>
        <option
          v-if="!quickRoutes.some((q) => q.path === routePath)"
          :value="routePath"
        >
          {{ routePath }}
        </option>
      </select>
      <div class="split-pane-actions">
        <RouterLink :to="routePath" class="split-pane-btn" title="Ana bölmeye taşı">
          <ExternalLink :size="12" />
        </RouterLink>
        <button
          type="button"
          class="split-pane-btn"
          title="Bölmeyi Kapat"
          @click="setSplitLayout('single')"
        >
          <X :size="12" />
        </button>
      </div>
    </div>
    <div class="split-pane-body">
      <component :is="resolved.comp" v-bind="resolved.props" />
    </div>
  </div>
</template>

<style scoped>
.split-pane-box {
  display: flex;
  flex-direction: column;
  min-width: 0;
  min-height: 0;
  border: 1px solid var(--vessel-border);
  border-radius: var(--vessel-radius);
  overflow: hidden;
  background: var(--vessel-bg-base);
}

.split-pane-head {
  display: flex;
  align-items: center;
  gap: 0.45rem;
  padding: 0.3rem 0.55rem;
  border-bottom: 1px solid var(--vessel-border);
  background: var(--vessel-surface-nav);
}

.split-pane-badge {
  font-size: 0.7rem;
  font-weight: 700;
  color: var(--vessel-accent);
}

.split-pane-select {
  min-height: 24px;
  padding: 0.15rem 0.45rem;
  font-size: 0.74rem;
  flex: 1;
}

.split-pane-actions {
  display: inline-flex;
  gap: 0.2rem;
}

.split-pane-btn {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 22px;
  height: 22px;
  border-radius: 6px;
  border: 1px solid transparent;
  background: transparent;
  color: var(--vessel-text-muted);
  cursor: pointer;
}

.split-pane-btn:hover {
  color: var(--vessel-text-primary);
  background: var(--vessel-surface-hover);
}

.split-pane-body {
  flex: 1;
  min-height: 0;
  overflow-y: auto;
  overflow-x: hidden;
}
</style>
