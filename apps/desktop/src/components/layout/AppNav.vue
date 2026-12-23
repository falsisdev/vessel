<script setup lang="ts">
import { computed } from 'vue'
import { useRoute } from 'vue-router'
import {
  Compass,
  Download,
  Home,
  Library,
  Palette,
  PanelLeftClose,
  PanelLeftOpen,
  Puzzle,
  Search,
  Settings,
  Tv,
} from 'lucide-vue-next'
import VesselLogo from '@/components/brand/VesselLogo.vue'
import { useI18n } from '@/composables/useI18n'
import { useStudio } from '@/composables/useStudio'

const props = defineProps<{
  collapsed: boolean
  hasAppUpdate?: boolean
  hasPluginUpdate?: boolean
}>()

const emit = defineEmits<{
  'update:collapsed': [value: boolean]
}>()

const route = useRoute()
const { t } = useI18n()
const { themeStudioOpen } = useStudio()
const isMac = typeof navigator !== 'undefined' && /mac/i.test(navigator.platform || navigator.userAgent)

const mainItems = computed(() => [
  { key: 'home', path: '/', label: t('nav.home'), icon: Home },
  { key: 'search', path: '/discover?focus=1', label: t('common.search'), icon: Search },
  { key: 'discover', path: '/discover', label: t('nav.discover'), icon: Compass },
  { key: 'library', path: '/library', label: t('nav.library'), icon: Library },
  { key: 'iptv', path: '/iptv', label: t('nav.live_tv'), icon: Tv },
  { key: 'downloads', path: '/downloads', label: t('nav.downloads'), icon: Download },
])

function isActive(key: string): boolean {
  if (key === 'home') return route.name === 'home' || route.name === 'details'
  if (key === 'search') return route.name === 'discover' && route.query.focus === '1'
  if (key === 'discover') return route.name === 'discover' && route.query.focus !== '1'
  return route.name === key
}

function toggleCollapsed(): void {
  emit('update:collapsed', !props.collapsed)
}
</script>

<template>
  <aside
    class="vessel-sidebar"
    :class="{ 'is-collapsed': collapsed, 'is-mac': isMac }"
    :aria-label="t('nav.home')"
  >
    <div class="sidebar-top" data-tauri-drag-region>
      <RouterLink to="/" class="sidebar-brand" :title="collapsed ? 'Vessel' : undefined">
        <VesselLogo :size="26" />
        <span v-if="!collapsed" class="sidebar-brand-name">Vessel</span>
      </RouterLink>
    </div>

    <nav class="sidebar-nav">
      <RouterLink
        v-for="item in mainItems"
        :key="item.key"
        :to="item.path"
        class="sidebar-item"
        :class="{ 'is-active': isActive(item.key) }"
        :title="collapsed ? item.label : undefined"
        :aria-label="item.label"
        :aria-current="isActive(item.key) ? 'page' : undefined"
      >
        <span class="sidebar-icon-wrap" aria-hidden="true">
          <component :is="item.icon" :size="19" />
        </span>
        <span v-if="!collapsed" class="sidebar-label">{{ item.label }}</span>
      </RouterLink>
    </nav>

    <div class="sidebar-footer">
      <div class="sidebar-divider" aria-hidden="true" />

      <RouterLink
        to="/extensions"
        class="sidebar-item"
        :class="{ 'is-active': route.name === 'extensions' }"
        :title="collapsed ? t('nav.extensions') : undefined"
        :aria-label="t('nav.extensions')"
      >
        <span class="sidebar-icon-wrap" aria-hidden="true">
          <Puzzle :size="19" />
          <span v-if="hasPluginUpdate" class="sidebar-dot-badge" />
        </span>
        <span v-if="!collapsed" class="sidebar-label">{{ t('nav.extensions') }}</span>
      </RouterLink>

      <button
        type="button"
        class="sidebar-item sidebar-btn"
        :title="collapsed ? t('studio.theme_studio') : undefined"
        :aria-label="t('studio.theme_studio')"
        @click="themeStudioOpen = !themeStudioOpen"
      >
        <span class="sidebar-icon-wrap" aria-hidden="true">
          <Palette :size="19" />
        </span>
        <span v-if="!collapsed" class="sidebar-label">{{ t('studio.theme_studio') }}</span>
      </button>

      <RouterLink
        to="/settings"
        class="sidebar-item"
        :class="{ 'is-active': route.name === 'settings' }"
        :title="collapsed ? t('nav.settings') : undefined"
        :aria-label="t('nav.settings')"
      >
        <span class="sidebar-icon-wrap" aria-hidden="true">
          <Settings :size="19" />
          <span v-if="hasAppUpdate" class="sidebar-dot-badge" />
        </span>
        <span v-if="!collapsed" class="sidebar-label">{{ t('nav.settings') }}</span>
      </RouterLink>

      <button
        type="button"
        class="sidebar-item sidebar-btn sidebar-collapse-btn"
        :title="collapsed ? t('nav.expand') : t('nav.collapse')"
        :aria-label="collapsed ? t('nav.expand') : t('nav.collapse')"
        @click="toggleCollapsed"
      >
        <span class="sidebar-icon-wrap" aria-hidden="true">
          <PanelLeftOpen v-if="collapsed" :size="18" />
          <PanelLeftClose v-else :size="18" />
        </span>
        <span v-if="!collapsed" class="sidebar-label">{{ t('nav.collapse') }}</span>
      </button>
    </div>
  </aside>
</template>

<style scoped>
.vessel-sidebar {
  width: 224px;
  flex: 0 0 224px;
  height: 100%;
  display: flex;
  flex-direction: column;
  gap: 0.5rem;
  padding: 0.9rem 0.7rem 0.8rem;
  box-sizing: border-box;
  background: color-mix(in srgb, var(--vessel-bg-surface) 92%, var(--vessel-bg-base));
  border-right: 1px solid var(--vessel-border);
  transition: width 180ms cubic-bezier(0.22, 1, 0.36, 1), flex-basis 180ms cubic-bezier(0.22, 1, 0.36, 1);
  user-select: none;
  z-index: 20;
}

.vessel-sidebar.is-collapsed {
  width: 68px;
  flex: 0 0 68px;
  padding: 0.9rem 0.55rem 0.8rem;
}

.vessel-sidebar.is-mac {
  padding-top: 2.35rem;
}

.sidebar-top {
  display: flex;
  align-items: center;
  padding: 0.25rem 0.35rem 0.75rem;
  min-height: 40px;
}

.vessel-sidebar.is-collapsed .sidebar-top {
  justify-content: center;
  padding-inline: 0;
}

.sidebar-brand {
  display: flex;
  align-items: center;
  gap: 0.65rem;
  text-decoration: none;
  color: var(--vessel-text-primary);
  min-width: 0;
}

.sidebar-brand-name {
  font-size: 1.08rem;
  font-weight: 800;
  letter-spacing: -0.02em;
  white-space: nowrap;
}

.sidebar-nav {
  flex: 1;
  min-height: 0;
  overflow-y: auto;
  display: flex;
  flex-direction: column;
  gap: 0.22rem;
}

.sidebar-footer {
  display: flex;
  flex-direction: column;
  gap: 0.22rem;
  flex-shrink: 0;
}

.sidebar-divider {
  height: 1px;
  margin: 0.35rem 0.4rem;
  background: var(--vessel-border);
  opacity: 0.7;
}

.sidebar-item {
  position: relative;
  display: flex;
  align-items: center;
  gap: 0.75rem;
  width: 100%;
  height: 42px;
  padding: 0 0.75rem;
  box-sizing: border-box;
  border-radius: calc(var(--vessel-radius) - 2px);
  color: var(--vessel-text-muted);
  text-decoration: none;
  font-size: 0.92rem;
  font-weight: 500;
  border: 1px solid transparent;
  background: transparent;
  cursor: pointer;
  transition: background-color 140ms ease, color 140ms ease, border-color 140ms ease;
}

.vessel-sidebar.is-collapsed .sidebar-item {
  justify-content: center;
  padding: 0;
}

.sidebar-item:hover {
  color: var(--vessel-text-primary);
  background: color-mix(in srgb, var(--vessel-text-primary) 7%, transparent);
}

.sidebar-item.is-active {
  color: var(--vessel-accent);
  background: color-mix(in srgb, var(--vessel-accent) 14%, transparent);
  border-color: color-mix(in srgb, var(--vessel-accent) 28%, transparent);
  font-weight: 600;
}

.sidebar-icon-wrap {
  position: relative;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
  width: 22px;
  height: 22px;
}

.sidebar-dot-badge {
  position: absolute;
  top: -2px;
  right: -3px;
  width: 7px;
  height: 7px;
  border-radius: 999px;
  background: var(--vessel-accent);
  box-shadow: 0 0 0 2px var(--vessel-bg-surface);
}

.sidebar-label {
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.sidebar-btn {
  font-family: inherit;
  text-align: left;
}

.sidebar-collapse-btn {
  opacity: 0.75;
}

.sidebar-collapse-btn:hover {
  opacity: 1;
}
</style>
