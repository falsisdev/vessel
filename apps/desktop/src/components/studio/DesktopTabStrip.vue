<script setup lang="ts">
import { computed, onBeforeUnmount, shallowRef } from 'vue'
import { useRouter } from 'vue-router'
import {
  ChevronDown,
  Columns2,
  Columns3,
  FolderPlus,
  Grid2x2,
  Pin,
  PinOff,
  Plus,
  Rows2,
  SlidersHorizontal,
  Volume2,
  VolumeX,
  X,
} from 'lucide-vue-next'
import { useStudio } from '@/composables/useStudio'
import type { SplitLayoutMode, TabEntry } from '@/types/vessel'

const router = useRouter()
const {
  activeProfile,
  studioState,
  tabSession,
  studioEditMode,
  widgetStoreOpen,
  themeStudioOpen,
  automationModalOpen,
  draggingTabId,
  draggingTabPos,
  activeSnapZone,
  activateProfile,
  openInNewTab,
  closeTab,
  commitTabSnap,
  togglePinTab,
  createTabGroup,
  toggleGroupCollapsed,
  setSplitLayout,
  setTabBarPosition,
  mutateActiveProfile,
} = useStudio()

const contextTabId = shallowRef<string | null>(null)
const splitMenuOpen = shallowRef(false)
const splitLayouts: Array<{ mode: SplitLayoutMode; label: string; icon: typeof Columns2 }> = [
  { mode: 'single', label: '1x Tek Pencere', icon: Columns2 },
  { mode: 'dual_horizontal', label: '2x Yatay Bölünmüş', icon: Columns2 },
  { mode: 'dual_vertical', label: '2x Dikey Bölünmüş', icon: Rows2 },
  { mode: 'triple', label: '3x Üçlü Düzen', icon: Columns3 },
  { mode: 'quad', label: '4x Dörtlü Izgara', icon: Grid2x2 },
]

const currentSplitIcon = computed(() => {
  switch (tabSession.value.splitLayout) {
    case 'dual_vertical':
      return Rows2
    case 'triple':
      return Columns3
    case 'quad':
      return Grid2x2
    default:
      return Columns2
  }
})

const currentSplitBadge = computed(() => {
  switch (tabSession.value.splitLayout) {
    case 'dual_horizontal':
    case 'dual_vertical':
      return '2'
    case 'triple':
      return '3'
    case 'quad':
      return '4'
    default:
      return ''
  }
})

const isVertical = computed(() => tabSession.value.tabBarPosition === 'vertical_in_nav')
const pinnedTabs = computed(() => tabSession.value.tabs.filter((t) => t.pinned))
const unpinnedTabs = computed(() => tabSession.value.tabs.filter((t) => !t.pinned))

let dragStartX = 0
let dragStartY = 0
let pendingDragTabId: string | null = null
let suppressClick = false

function clearDragSelection(): void {
  document.body.classList.remove('is-dragging-tab')
}

function onTabPointerDown(tab: TabEntry, ev: PointerEvent): void {
  if (ev.button !== 0) return
  const target = ev.target as HTMLElement | null
  if (target?.closest('button')) return
  ev.preventDefault()
  window.getSelection()?.removeAllRanges()
  dragStartX = ev.clientX
  dragStartY = ev.clientY
  pendingDragTabId = tab.id
  suppressClick = false
  window.addEventListener('pointermove', onTabPointerMove)
  window.addEventListener('pointerup', onTabPointerUp)
  window.addEventListener('pointercancel', onTabPointerUp)
  window.addEventListener('blur', onTabPointerUp)
}

function resolveSnapZoneFromClient(x: number, y: number): typeof activeSnapZone.value {
  const mainEl = document.getElementById('main-content')
  if (!mainEl) return null
  const rect = mainEl.getBoundingClientRect()
  if (x < rect.left || x > rect.right || y < rect.top || y > rect.bottom) return null
  const rx = (x - rect.left) / Math.max(1, rect.width)
  const ry = (y - rect.top) / Math.max(1, rect.height)
  const edge = 0.24
  if (rx < edge && ry < edge) return 'top_left'
  if (rx > 1 - edge && ry < edge) return 'top_right'
  if (rx < edge && ry > 1 - edge) return 'bottom_left'
  if (rx > 1 - edge && ry > 1 - edge) return 'bottom_right'
  if (rx < edge) return 'left'
  if (rx > 1 - edge) return 'right'
  if (ry < edge) return 'top'
  if (ry > 1 - edge) return 'bottom'
  return 'center'
}

function onTabPointerMove(ev: PointerEvent): void {
  if (!pendingDragTabId) return
  const dist = Math.hypot(ev.clientX - dragStartX, ev.clientY - dragStartY)
  if (!draggingTabId.value && dist > 6) {
    draggingTabId.value = pendingDragTabId
    suppressClick = true
    document.body.classList.add('is-dragging-tab')
    window.getSelection()?.removeAllRanges()
  }
  if (draggingTabId.value) {
    ev.preventDefault()
    draggingTabPos.value = { x: ev.clientX, y: ev.clientY }
    activeSnapZone.value = resolveSnapZoneFromClient(ev.clientX, ev.clientY)
  }
}

function onTabPointerUp(): void {
  window.removeEventListener('pointermove', onTabPointerMove)
  window.removeEventListener('pointerup', onTabPointerUp)
  window.removeEventListener('pointercancel', onTabPointerUp)
  window.removeEventListener('blur', onTabPointerUp)
  clearDragSelection()
  const tabId = draggingTabId.value
  const zone = activeSnapZone.value
  pendingDragTabId = null
  draggingTabId.value = null
  draggingTabPos.value = null
  activeSnapZone.value = null
  if (tabId && zone) {
    const navRoute = commitTabSnap(tabId, zone)
    if (navRoute) {
      void router.push(navRoute)
    }
  }
  if (suppressClick) {
    window.setTimeout(() => {
      suppressClick = false
    }, 60)
  }
}

onBeforeUnmount(() => {
  window.removeEventListener('pointermove', onTabPointerMove)
  window.removeEventListener('pointerup', onTabPointerUp)
  window.removeEventListener('pointercancel', onTabPointerUp)
  window.removeEventListener('blur', onTabPointerUp)
  clearDragSelection()
})

function selectTab(tab: TabEntry): void {
  if (suppressClick) return
  const paneIdx = tabSession.value.activePaneIndex || 0
  mutateActiveProfile((p) => ({
    ...p,
    tabSession: {
      ...p.tabSession,
      activeTabId: tab.id,
      tabs: p.tabSession.tabs.map((t) => (t.id === tab.id ? { ...t, paneIndex: paneIdx } : t)),
    },
  }))
  void router.push(tab.route)
}

function handleCloseTab(tabId: string): void {
  const nextRoute = closeTab(tabId)
  if (nextRoute) {
    void router.push(nextRoute)
  }
}

function addBlankHomeTab(): void {
  const created = openInNewTab('/', 'Ana Sayfa', 'home', true)
  void router.push(created.route)
}

function toggleTabMute(tab: TabEntry): void {
  mutateActiveProfile((p) => ({
    ...p,
    tabSession: {
      ...p.tabSession,
      tabs: p.tabSession.tabs.map((t) => (t.id === tab.id ? { ...t, muted: !t.muted } : t)),
    },
  }))
}

function handleCreateGroupPrompt(tab: TabEntry): void {
  const colors = ['#89b4fa', '#cba6f7', '#a6e3a1', '#f9e2af', '#f38ba8']
  const color = colors[tabSession.value.groups.length % colors.length] ?? '#cba6f7'
  createTabGroup(`Grup ${tabSession.value.groups.length + 1}`, color, tab.id)
  contextTabId.value = null
}

function assignGroup(tab: TabEntry, groupId: string | undefined): void {
  mutateActiveProfile((p) => ({
    ...p,
    tabSession: {
      ...p.tabSession,
      tabs: p.tabSession.tabs.map((t) => (t.id === tab.id ? { ...t, groupId } : t)),
    },
  }))
  contextTabId.value = null
}
</script>

<template>
  <div v-if="tabSession.tabsEnabled" class="vessel-tab-strip" :class="{ 'is-vertical': isVertical }">
    <div class="tab-workspaces">
      <select
        :value="activeProfile.id"
        class="v-select ws-select"
        aria-label="Çalışma Alanı Profili"
        @change="activateProfile(($event.target as HTMLSelectElement).value)"
      >
        <option v-for="p in studioState.profiles" :key="p.id" :value="p.id">
          {{ p.name }}
        </option>
      </select>
    </div>

    <div class="tab-scroll">
      <!-- Pinned Tabs -->
      <div
        v-for="tab in pinnedTabs"
        :key="tab.id"
        class="browser-tab is-pinned"
        :class="{ 'is-active': tabSession.activeTabId === tab.id }"
        :title="`${tab.title} — Bölünmüş görünüm için sürükle`"
        @pointerdown="onTabPointerDown(tab, $event)"
        @click="selectTab(tab)"
        @contextmenu.prevent="contextTabId = contextTabId === tab.id ? null : tab.id"
      >
        <Pin :size="13" aria-hidden="true" />
        <span class="tab-title">{{ tab.title }}</span>
        <button
          v-if="tab.isPlayingMedia"
          type="button"
          class="tab-audio-dot"
          @click.stop="toggleTabMute(tab)"
        >
          <VolumeX v-if="tab.muted" :size="12" />
          <Volume2 v-else :size="12" />
        </button>
      </div>

      <!-- Collapsible Color Tab Groups -->
      <template v-for="grp in tabSession.groups" :key="grp.id">
        <button
          type="button"
          class="tab-group-pill"
          :style="{ borderColor: grp.color, color: grp.color }"
          @click="toggleGroupCollapsed(grp.id)"
        >
          <span class="grp-dot" :style="{ backgroundColor: grp.color }" />
          <span>{{ grp.title }}</span>
        </button>
        <template v-if="!grp.collapsed">
          <div
            v-for="tab in unpinnedTabs.filter((t) => t.groupId === grp.id)"
            :key="tab.id"
            class="browser-tab"
            :style="{ borderBottomColor: grp.color }"
            :class="{ 'is-active': tabSession.activeTabId === tab.id }"
            :title="`${tab.title} — Bölmek için sahneye sürükle`"
            @pointerdown="onTabPointerDown(tab, $event)"
            @click="selectTab(tab)"
            @auxclick.middle.prevent="handleCloseTab(tab.id)"
            @contextmenu.prevent="contextTabId = contextTabId === tab.id ? null : tab.id"
          >
            <span class="tab-title">{{ tab.title }}</span>
            <button type="button" class="tab-close" @click.stop="handleCloseTab(tab.id)">
              <X :size="12" />
            </button>
          </div>
        </template>
      </template>

      <!-- Ungrouped Tabs -->
      <div
        v-for="tab in unpinnedTabs.filter((t) => !t.groupId)"
        :key="tab.id"
        class="browser-tab"
        :class="{ 'is-active': tabSession.activeTabId === tab.id }"
        :title="`${tab.title} — Bölmek için ekrana sürükle`"
        @pointerdown="onTabPointerDown(tab, $event)"
        @click="selectTab(tab)"
        @auxclick.middle.prevent="handleCloseTab(tab.id)"
        @contextmenu.prevent="contextTabId = contextTabId === tab.id ? null : tab.id"
      >
        <button
          v-if="tab.isPlayingMedia"
          type="button"
          class="tab-audio-dot"
          @click.stop="toggleTabMute(tab)"
        >
          <VolumeX v-if="tab.muted" :size="12" />
          <Volume2 v-else :size="12" />
        </button>
        <span class="tab-title">{{ tab.title }}</span>
        <button type="button" class="tab-close" @click.stop="handleCloseTab(tab.id)">
          <X :size="12" />
        </button>
      </div>

      <button type="button" class="tab-add-btn" title="Yeni Sekme" @click="addBlankHomeTab">
        <Plus :size="15" aria-hidden="true" />
      </button>
    </div>

    <div class="tab-tools">
      <div class="split-dropdown-wrap">
        <button
          type="button"
          class="v-btn v-btn-sm split-compact-btn"
          :class="{ 'v-btn-accent': tabSession.splitLayout !== 'single' }"
          title="Bölünmüş Görünüm (veya sekmeyi sürükleyip bırakın)"
          @click="splitMenuOpen = !splitMenuOpen"
        >
          <component :is="currentSplitIcon" :size="13" />
          <span v-if="currentSplitBadge" class="split-badge-num">{{ currentSplitBadge }}</span>
          <ChevronDown :size="11" />
        </button>
        <div v-if="splitMenuOpen" class="v-card split-popover">
          <button
            v-for="sp in splitLayouts"
            :key="sp.mode"
            type="button"
            class="v-btn v-btn-sm"
            :class="{ 'v-btn-accent': tabSession.splitLayout === sp.mode }"
            @click="setSplitLayout(sp.mode); splitMenuOpen = false"
          >
            <component :is="sp.icon" :size="13" />
            <span>{{ sp.label }}</span>
          </button>
        </div>
      </div>

      <button
        type="button"
        class="v-btn v-btn-sm"
        :title="isVertical ? 'Üst Yatay Sekmeler' : 'Dikey Arc Sekmeler'"
        @click="setTabBarPosition(isVertical ? 'top' : 'vertical_in_nav')"
      >
        {{ isVertical ? 'Yatay' : 'Dikey' }}
      </button>

      <button
        type="button"
        class="v-btn v-btn-sm"
        :class="{ 'v-btn-primary': studioEditMode }"
        title="Görsel Arayüz Düzenleyici"
        @click="studioEditMode = !studioEditMode"
      >
        <SlidersHorizontal :size="13" /> Stüdyo
      </button>
      <button type="button" class="v-btn v-btn-sm" @click="widgetStoreOpen = true">Widgetler</button>
      <button type="button" class="v-btn v-btn-sm" @click="themeStudioOpen = true">Tema</button>
      <button type="button" class="v-btn v-btn-sm" @click="automationModalOpen = true">Kurallar</button>
    </div>

    <!-- Simple Tab Context Popover -->
    <div v-if="contextTabId" class="v-card tab-context-pop">
      <template v-for="tItem in tabSession.tabs.filter((x) => x.id === contextTabId)" :key="tItem.id">
        <button type="button" class="v-btn v-btn-sm" @click="togglePinTab(tItem.id); contextTabId = null">
          <PinOff v-if="tItem.pinned" :size="13" />
          <Pin v-else :size="13" />
          {{ tItem.pinned ? 'Sabitlemeyi Kaldır' : 'Sekmeyi Sabitle' }}
        </button>
        <button type="button" class="v-btn v-btn-sm" @click="handleCreateGroupPrompt(tItem)">
          <FolderPlus :size="13" /> Yeni Renkli Grup Oluştur
        </button>
        <button
          v-for="grp in tabSession.groups"
          :key="grp.id"
          type="button"
          class="v-btn v-btn-sm"
          @click="assignGroup(tItem, grp.id)"
        >
          Gruba Ekle: {{ grp.title }}
        </button>
        <button
          v-if="tItem.groupId"
          type="button"
          class="v-btn v-btn-sm"
          @click="assignGroup(tItem, undefined)"
        >
          Gruptan Çıkar
        </button>
        <button type="button" class="v-btn v-btn-sm" @click="contextTabId = null">Kapat</button>
      </template>
    </div>
  </div>
</template>

<style scoped>
.vessel-tab-strip {
  position: relative;
  display: flex;
  align-items: center;
  gap: 0.5rem;
  padding: 0.36rem 0.7rem;
  background: var(--vessel-bg-surface);
  border-bottom: 1px solid var(--vessel-border);
  z-index: 35;
}
.vessel-tab-strip.is-vertical {
  flex-direction: column;
  align-items: stretch;
  width: 230px;
  border-bottom: none;
  border-right: 1px solid var(--vessel-border);
}
.ws-select {
  height: 28px;
  font-size: 0.78rem;
  padding: 0 0.45rem;
}
.tab-scroll {
  display: flex;
  align-items: center;
  gap: 0.32rem;
  flex: 1;
  min-width: 0;
  overflow-x: auto;
}
.vessel-tab-strip.is-vertical .tab-scroll {
  flex-direction: column;
  align-items: stretch;
  overflow-y: auto;
}
.browser-tab {
  display: inline-flex;
  align-items: center;
  gap: 0.38rem;
  max-width: 185px;
  min-width: 88px;
  padding: 0.3rem 0.55rem;
  border-radius: 9px;
  background: var(--vessel-bg-elevated);
  border: 1px solid var(--vessel-border);
  color: var(--vessel-text-muted);
  font-size: 0.78rem;
  cursor: grab;
  user-select: none;
}
.browser-tab.is-pinned {
  min-width: auto;
  max-width: 120px;
}
.browser-tab.is-active {
  background: color-mix(in srgb, var(--vessel-accent) 18%, var(--vessel-bg-elevated));
  border-color: var(--vessel-accent);
  color: var(--vessel-text-primary);
  font-weight: 600;
}
.tab-title {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  flex: 1;
}
.tab-close,
.tab-audio-dot,
.tab-add-btn {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  border: none;
  background: transparent;
  color: inherit;
  cursor: pointer;
  padding: 2px;
  border-radius: 6px;
}
.tab-close:hover,
.tab-add-btn:hover {
  background: color-mix(in srgb, var(--vessel-accent) 20%, transparent);
}
.tab-group-pill {
  display: inline-flex;
  align-items: center;
  gap: 0.35rem;
  padding: 0.22rem 0.5rem;
  border-radius: 999px;
  background: transparent;
  border: 1px solid;
  font-size: 0.72rem;
  font-weight: 700;
  cursor: pointer;
}
.grp-dot {
  width: 7px;
  height: 7px;
  border-radius: 999px;
}
.tab-tools {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 0.28rem;
}
.split-dropdown-wrap {
  position: relative;
}
.split-compact-btn {
  gap: 0.25rem;
  padding-inline: 0.45rem;
}
.split-badge-num {
  font-size: 0.7rem;
  font-weight: 800;
}
.split-popover {
  position: absolute;
  top: calc(100% + 4px);
  right: 0;
  z-index: 95;
  display: flex;
  flex-direction: column;
  gap: 0.28rem;
  padding: 0.45rem;
  min-width: 175px;
}
.tab-context-pop {
  position: absolute;
  top: calc(100% + 4px);
  left: 1rem;
  z-index: 90;
  display: flex;
  flex-direction: column;
  gap: 0.35rem;
  padding: 0.6rem;
  min-width: 210px;
}
</style>
