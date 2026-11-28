<script setup lang="ts">
import { computed, shallowRef } from 'vue'
import { useRouter } from 'vue-router'
import {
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
  activateProfile,
  openInNewTab,
  closeTab,
  togglePinTab,
  createTabGroup,
  toggleGroupCollapsed,
  setSplitLayout,
  setTabBarPosition,
  mutateActiveProfile,
} = useStudio()

const contextTabId = shallowRef<string | null>(null)
const splitLayouts: Array<{ mode: SplitLayoutMode; label: string; icon: typeof Columns2 }> = [
  { mode: 'single', label: '1x', icon: Columns2 },
  { mode: 'dual_horizontal', label: '2x Yatay', icon: Columns2 },
  { mode: 'dual_vertical', label: '2x Dikey', icon: Rows2 },
  { mode: 'triple', label: '3x', icon: Columns3 },
  { mode: 'quad', label: '4x', icon: Grid2x2 },
]

const isVertical = computed(() => tabSession.value.tabBarPosition === 'vertical_in_nav')
const pinnedTabs = computed(() => tabSession.value.tabs.filter((t) => t.pinned))
const unpinnedTabs = computed(() => tabSession.value.tabs.filter((t) => !t.pinned))

function selectTab(tab: TabEntry): void {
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
        :title="tab.title"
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
            @click="selectTab(tab)"
            @auxclick.middle.prevent="closeTab(tab.id)"
            @contextmenu.prevent="contextTabId = contextTabId === tab.id ? null : tab.id"
          >
            <span class="tab-title">{{ tab.title }}</span>
            <button type="button" class="tab-close" @click.stop="closeTab(tab.id)">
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
        @click="selectTab(tab)"
        @auxclick.middle.prevent="closeTab(tab.id)"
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
        <button type="button" class="tab-close" @click.stop="closeTab(tab.id)">
          <X :size="12" />
        </button>
      </div>

      <button type="button" class="tab-add-btn" title="Yeni Sekme" @click="addBlankHomeTab">
        <Plus :size="15" aria-hidden="true" />
      </button>
    </div>

    <div class="tab-tools">
      <div class="split-switcher">
        <button
          v-for="sp in splitLayouts"
          :key="sp.mode"
          type="button"
          class="v-btn v-btn-sm"
          :class="{ 'v-btn-accent': tabSession.splitLayout === sp.mode }"
          :title="`Bölünmüş Görünüm: ${sp.label}`"
          @click="setSplitLayout(sp.mode)"
        >
          {{ sp.label }}
        </button>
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
  gap: 0.55rem;
  padding: 0.4rem 0.75rem;
  background: var(--vessel-bg-surface);
  border-bottom: 1px solid var(--vessel-border);
  z-index: 35;
}
.vessel-tab-strip.is-vertical {
  flex-direction: column;
  align-items: stretch;
  width: 240px;
  border-bottom: none;
  border-right: 1px solid var(--vessel-border);
}
.ws-select {
  height: 30px;
  font-size: 0.8rem;
  padding: 0 0.5rem;
}
.tab-scroll {
  display: flex;
  align-items: center;
  gap: 0.35rem;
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
  gap: 0.4rem;
  max-width: 190px;
  min-width: 90px;
  padding: 0.35rem 0.6rem;
  border-radius: 9px;
  background: var(--vessel-bg-elevated);
  border: 1px solid var(--vessel-border);
  color: var(--vessel-text-muted);
  font-size: 0.8rem;
  cursor: pointer;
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
  padding: 0.25rem 0.55rem;
  border-radius: 999px;
  background: transparent;
  border: 1px solid;
  font-size: 0.74rem;
  font-weight: 700;
  cursor: pointer;
}
.grp-dot {
  width: 7px;
  height: 7px;
  border-radius: 999px;
}
.tab-tools,
.split-switcher {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 0.3rem;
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
