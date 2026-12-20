<script setup lang="ts">
import { computed, nextTick, onMounted, onUnmounted, ref, shallowRef, watch } from 'vue'
import { useRouter } from 'vue-router'
import {
  Download,
  Film,
  Home,
  Library,
  Palette,
  PanelLeft,
  Puzzle,
  Search,
  Settings,
  Tv,
  Zap,
} from 'lucide-vue-next'
import { isTauriRuntime, vesselApi } from '@/api/vessel'
import { useI18n } from '@/composables/useI18n'
import { useStudio } from '@/composables/useStudio'
import type { LibraryItem } from '@/types/vessel'

const props = defineProps<{
  open: boolean
}>()

const emit = defineEmits<{
  close: []
  'toggle-sidebar': []
}>()

const router = useRouter()
const { t } = useI18n()
const { themeStudioOpen, automationModalOpen } = useStudio()

const inputRef = ref<HTMLInputElement | null>(null)
const query = shallowRef('')
const selectedIndex = shallowRef(0)
const libraryItems = ref<LibraryItem[]>([])
let loadedLibraryOnce = false

interface PaletteEntry {
  id: string
  label: string
  subtitle?: string
  group: 'action' | 'library' | 'search'
  icon: typeof Home
  run: () => void
}

async function ensureLibraryLoaded(): Promise<void> {
  if (loadedLibraryOnce || !isTauriRuntime()) return
  loadedLibraryOnce = true
  try {
    libraryItems.value = await vesselApi.listLibrary()
  } catch {
    // Non-fatal
  }
}

watch(
  () => props.open,
  async (isOpen) => {
    if (!isOpen) return
    query.value = ''
    selectedIndex.value = 0
    void ensureLibraryLoaded()
    await nextTick()
    inputRef.value?.focus()
  },
)

const staticCommands = computed<PaletteEntry[]>(() => [
  { id: 'nav-home', label: t('nav.home'), subtitle: 'Cmd+1', group: 'action', icon: Home, run: () => void router.push({ name: 'home' }) },
  { id: 'nav-search', label: t('nav.discover'), subtitle: 'Cmd+2', group: 'action', icon: Search, run: () => void router.push({ name: 'discover' }) },
  { id: 'nav-library', label: t('nav.library'), subtitle: 'Cmd+3', group: 'action', icon: Library, run: () => void router.push({ name: 'library' }) },
  { id: 'nav-iptv', label: t('nav.live_tv'), subtitle: 'Cmd+4', group: 'action', icon: Tv, run: () => void router.push({ name: 'iptv' }) },
  { id: 'nav-downloads', label: t('nav.downloads'), subtitle: 'Cmd+5', group: 'action', icon: Download, run: () => void router.push({ name: 'downloads' }) },
  { id: 'nav-extensions', label: t('nav.extensions'), subtitle: 'Cmd+6', group: 'action', icon: Puzzle, run: () => void router.push({ name: 'extensions' }) },
  { id: 'nav-settings', label: t('nav.settings'), group: 'action', icon: Settings, run: () => void router.push({ name: 'settings' }) },
  { id: 'act-theme', label: t('studio.theme_studio'), group: 'action', icon: Palette, run: () => { themeStudioOpen.value = true } },
  { id: 'act-auto', label: t('v066.shortcuts_title'), group: 'action', icon: Zap, run: () => { automationModalOpen.value = true } },
  { id: 'act-sidebar', label: `${t('nav.collapse')} / ${t('nav.expand')}`, subtitle: 'Cmd+B', group: 'action', icon: PanelLeft, run: () => emit('toggle-sidebar') },
])

const entries = computed<PaletteEntry[]>(() => {
  const q = query.value.trim().toLowerCase()
  const out: PaletteEntry[] = []

  if (q) {
    out.push({
      id: 'global-search',
      label: `${t('nav.search')}: "${query.value.trim()}"`,
      subtitle: t('search.title'),
      group: 'search',
      icon: Search,
      run: () => {
        void router.push({ name: 'discover', query: { q: query.value.trim() } })
      },
    })

    for (const item of libraryItems.value) {
      if (item.title.toLowerCase().includes(q)) {
        out.push({
          id: `lib-${item.media.pluginId}-${item.media.nativeId}`,
          label: item.title,
          subtitle: `${t('nav.library')} · ${item.year ?? item.media.pluginId}`,
          group: 'library',
          icon: Film,
          run: () => {
            void router.push({
              name: 'details',
              params: { pluginId: item.media.pluginId, nativeId: item.media.nativeId },
            })
          },
        })
        if (out.length >= 12) break
      }
    }
  }

  for (const cmd of staticCommands.value) {
    if (!q || cmd.label.toLowerCase().includes(q)) {
      out.push(cmd)
    }
  }

  return out
})

watch(entries, () => {
  selectedIndex.value = 0
})

function runEntry(entry: PaletteEntry): void {
  emit('close')
  entry.run()
}

function handleKeydown(ev: KeyboardEvent): void {
  if (!props.open) return
  if (ev.key === 'Escape') {
    ev.preventDefault()
    ev.stopPropagation()
    emit('close')
  } else if (ev.key === 'ArrowDown') {
    ev.preventDefault()
    if (entries.value.length) {
      selectedIndex.value = (selectedIndex.value + 1) % entries.value.length
    }
  } else if (ev.key === 'ArrowUp') {
    ev.preventDefault()
    if (entries.value.length) {
      selectedIndex.value = (selectedIndex.value - 1 + entries.value.length) % entries.value.length
    }
  } else if (ev.key === 'Enter') {
    ev.preventDefault()
    const chosen = entries.value[selectedIndex.value]
    if (chosen) runEntry(chosen)
  }
}

onMounted(() => {
  window.addEventListener('keydown', handleKeydown, true)
})

onUnmounted(() => {
  window.removeEventListener('keydown', handleKeydown, true)
})
</script>

<template>
  <Teleport to="body">
    <Transition name="modal-pop">
      <div
        v-if="open"
        class="cp-backdrop"
        role="dialog"
        aria-modal="true"
        :aria-label="t('nav.search')"
        @click.self="emit('close')"
      >
        <div class="v-card cp-modal">
          <div class="cp-input-row">
            <Search :size="17" class="cp-search-icon" aria-hidden="true" />
            <input
              ref="inputRef"
              v-model="query"
              type="search"
              class="cp-input"
              :placeholder="t('search.placeholder')"
              autocomplete="off"
              spellcheck="false"
            />
            <kbd class="cp-kbd">ESC</kbd>
          </div>

          <div class="cp-list" role="listbox">
            <button
              v-for="(entry, idx) in entries"
              :key="entry.id"
              type="button"
              role="option"
              :aria-selected="idx === selectedIndex"
              class="cp-item"
              :class="{ 'is-selected': idx === selectedIndex }"
              @mouseenter="selectedIndex = idx"
              @click="runEntry(entry)"
            >
              <component :is="entry.icon" :size="16" class="cp-item-icon" aria-hidden="true" />
              <span class="cp-item-label">{{ entry.label }}</span>
              <span v-if="entry.subtitle" class="cp-item-sub v-muted">{{ entry.subtitle }}</span>
            </button>
          </div>
        </div>
      </div>
    </Transition>
  </Teleport>
</template>

<style scoped>
.cp-backdrop {
  position: fixed;
  inset: 0;
  z-index: 160;
  background: rgba(6, 7, 12, 0.62);
  backdrop-filter: blur(8px);
  -webkit-backdrop-filter: blur(8px);
  display: flex;
  align-items: flex-start;
  justify-content: center;
  padding-top: 13vh;
  padding-inline: 1rem;
}

.cp-modal {
  width: min(560px, 100%);
  padding: 0;
  overflow: hidden;
  background: var(--vessel-surface-overlay);
  border: 1px solid var(--vessel-border-strong);
  box-shadow: 0 24px 64px rgba(0, 0, 0, 0.55);
}

.cp-input-row {
  display: flex;
  align-items: center;
  gap: 0.65rem;
  padding: 0.85rem 1rem;
  border-bottom: 1px solid var(--vessel-border);
}

.cp-search-icon {
  color: var(--vessel-text-muted);
  flex-shrink: 0;
}

.cp-input {
  flex: 1;
  min-width: 0;
  border: none;
  background: transparent;
  color: var(--vessel-text-primary);
  font-size: 0.98rem;
  outline: none;
}

.cp-kbd {
  font-size: 0.68rem;
  font-family: ui-monospace, SFMono-Regular, Menlo, monospace;
  padding: 0.16rem 0.42rem;
  border-radius: 6px;
  background: var(--vessel-bg-elevated);
  border: 1px solid var(--vessel-border);
  color: var(--vessel-text-muted);
}

.cp-list {
  max-height: 360px;
  overflow-y: auto;
  padding: 0.4rem;
  display: flex;
  flex-direction: column;
  gap: 0.14rem;
}

.cp-item {
  display: flex;
  align-items: center;
  gap: 0.7rem;
  width: 100%;
  padding: 0.58rem 0.75rem;
  border: none;
  border-radius: 9px;
  background: transparent;
  color: var(--vessel-text-primary);
  font-size: 0.9rem;
  font-family: inherit;
  text-align: left;
  cursor: pointer;
  transition: background-color 110ms ease;
}

.cp-item.is-selected {
  background: color-mix(in srgb, var(--vessel-accent) 16%, transparent);
  color: var(--vessel-accent);
}

.cp-item-icon {
  flex-shrink: 0;
  opacity: 0.85;
}

.cp-item-label {
  flex: 1;
  min-width: 0;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.cp-item-sub {
  font-size: 0.76rem;
  white-space: nowrap;
}
</style>
