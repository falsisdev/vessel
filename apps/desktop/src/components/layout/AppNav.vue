<script setup lang="ts">
import { computed, onBeforeUnmount, shallowRef } from 'vue'
import { useRoute } from 'vue-router'
import {
  Check,
  Download,
  GripVertical,
  Home,
  Library,
  Minus,
  Pencil,
  Plus,
  Puzzle,
  RotateCcw,
  Search,
  Settings,
  Tv,
} from 'lucide-vue-next'
import VesselLogo from '@/components/brand/VesselLogo.vue'
import { useI18n } from '@/composables/useI18n'
import { useStudio } from '@/composables/useStudio'
import type { NavLayout, NavModule, NavPosition, NavSystemModule, NavSystemPlacement } from '@/types/vessel'

const ALL_MODULES: NavModule[] = ['home', 'search', 'library', 'live_tv', 'downloads', 'extensions']
const ALL_SYSTEM_MODULES: NavSystemModule[] = ['customize', 'settings']

const props = defineProps<{
  layout: NavLayout
  position: NavPosition
  visibleModules: NavModule[]
  systemModulesOrder: NavSystemModule[]
  systemPlacement: NavSystemPlacement
  customizing: boolean
}>()

const emit = defineEmits<{
  (e: 'update:customizing', value: boolean): void
  (e: 'update:position', value: NavPosition): void
  (e: 'update:layout', value: NavLayout): void
  (e: 'update:visibleModules', value: NavModule[]): void
  (e: 'update:systemModulesOrder', value: NavSystemModule[]): void
  (e: 'update:systemPlacement', value: NavSystemPlacement): void
  (e: 'reset'): void
}>()

const route = useRoute()
const { t } = useI18n()
const { studioEditMode, widgetStoreOpen, themeStudioOpen, automationModalOpen, tabsEnabled, setTabsEnabled } =
  useStudio()
const hovering = shallowRef(false)

type DragGroup = 'main' | 'system'
interface ActivePointerDrag {
  group: DragGroup
  itemKey: string
  fromTray: boolean
  label: string
  icon: typeof Home
  startX: number
  startY: number
  currentX: number
  currentY: number
  active: boolean
}

const pointerDrag = shallowRef<ActivePointerDrag | null>(null)
const dragOverTarget = shallowRef<string | null>(null)
const dragOverGroup = shallowRef<DragGroup | null>(null)
let suppressNextClickUntil = 0

const MODULE_META: Record<NavModule, { path: string; labelKey: string; icon: typeof Home }> = {
  home: { path: '/', labelKey: 'nav.home', icon: Home },
  search: { path: '/search', labelKey: 'nav.search', icon: Search },
  library: { path: '/library', labelKey: 'nav.library', icon: Library },
  live_tv: { path: '/iptv', labelKey: 'nav.live_tv', icon: Tv },
  downloads: { path: '/downloads', labelKey: 'nav.downloads', icon: Download },
  extensions: { path: '/extensions', labelKey: 'nav.extensions', icon: Puzzle },
}

const SYSTEM_META: Record<NavSystemModule, { labelKey: string; icon: typeof Settings }> = {
  customize: { labelKey: 'settings.customize_navbar', icon: Pencil },
  settings: { labelKey: 'nav.settings', icon: Settings },
}

const isHorizontal = computed(() => props.position === 'top' || props.position === 'bottom')
const isVertical = computed(() => !isHorizontal.value)
const isFloating = computed(() => props.layout === 'floating_bottom')
const isPinned = computed(() => props.layout === 'pinned_sidebar')
const isExpanded = computed(
  () =>
    isVertical.value &&
    (isPinned.value ||
      (props.layout === 'expanded_sidebar' && (hovering.value || props.customizing))),
)
const showLabels = computed(
  () => (isHorizontal.value && !isFloating.value) || isExpanded.value,
)

const showFooterExtensions = computed(
  () => !props.customizing && isVertical.value && props.visibleModules.includes('extensions'),
)

const mainNavItems = computed(() => {
  const list = props.visibleModules
    .filter((mod) => ALL_MODULES.includes(mod))
    .map((mod) => ({
      key: mod,
      ...MODULE_META[mod],
    }))
  if (showFooterExtensions.value) {
    return list.filter((item) => item.key !== 'extensions')
  }
  return list
})

const systemNavItems = computed(() => {
  const ordered: NavSystemModule[] = []
  for (const mod of props.systemModulesOrder) {
    if (ALL_SYSTEM_MODULES.includes(mod) && !ordered.includes(mod)) {
      ordered.push(mod)
    }
  }
  for (const fallback of ALL_SYSTEM_MODULES) {
    if (!ordered.includes(fallback)) ordered.push(fallback)
  }
  return ordered.map((key) => ({
    key,
    ...SYSTEM_META[key],
  }))
})

const hiddenModules = computed(() => {
  const active = new Set(props.visibleModules)
  return ALL_MODULES.filter((mod) => !active.has(mod)).map((mod) => ({
    key: mod,
    ...MODULE_META[mod],
  }))
})

const styleOptions = computed<Array<{ value: NavLayout; labelKey: string }>>(() => {
  if (isVertical.value) {
    return [
      { value: 'expanded_sidebar', labelKey: 'settings.layout_floating' },
      { value: 'pinned_sidebar', labelKey: 'settings.layout_pinned' },
      { value: 'collapsed_rail', labelKey: 'settings.layout_compact' },
      { value: 'hidden', labelKey: 'settings.layout_hidden' },
    ]
  }
  return [
    { value: 'top_navbar', labelKey: 'settings.layout_top' },
    { value: 'floating_bottom', labelKey: 'settings.layout_floating_bottom' },
    { value: 'hidden', labelKey: 'settings.layout_hidden' },
  ]
})

function startPointerDrag(
  group: DragGroup,
  itemKey: string,
  fromTray: boolean,
  ev: PointerEvent,
): void {
  if (!props.customizing || ev.button !== 0) return
  const targetEl = ev.target as HTMLElement | null
  if (targetEl?.closest('.pill-hide-btn')) return

  const meta =
    group === 'main'
      ? MODULE_META[itemKey as NavModule]
      : {
          labelKey: itemKey === 'customize' ? 'settings.customize_navbar_done' : 'nav.settings',
          icon: SYSTEM_META[itemKey as NavSystemModule].icon,
        }

  pointerDrag.value = {
    group,
    itemKey,
    fromTray,
    label: t(meta.labelKey),
    icon: meta.icon,
    startX: ev.clientX,
    startY: ev.clientY,
    currentX: ev.clientX,
    currentY: ev.clientY,
    active: false,
  }
  window.addEventListener('pointermove', onWindowPointerMove, true)
  window.addEventListener('pointerup', onWindowPointerUp, true)
  window.addEventListener('pointercancel', cleanupPointerDrag, true)
}

function hitTestTarget(group: DragGroup, clientX: number, clientY: number): string | null {
  const el = document.elementFromPoint(clientX, clientY) as HTMLElement | null
  if (!el) return null
  const attr = group === 'main' ? 'data-nav-main-target' : 'data-nav-sys-target'
  const direct = el.closest(`[${attr}]`) as HTMLElement | null
  if (direct) return direct.getAttribute(attr)
  if (group === 'main' && el.closest('[data-nav-main-list]')) return 'end'
  if (group === 'system' && el.closest('[data-nav-sys-list]')) return 'end'
  return null
}

function onWindowPointerMove(ev: PointerEvent): void {
  const cur = pointerDrag.value
  if (!cur) return
  const dx = ev.clientX - cur.startX
  const dy = ev.clientY - cur.startY
  const isNowActive = cur.active || Math.hypot(dx, dy) >= 4
  if (isNowActive) {
    ev.preventDefault()
    dragOverGroup.value = cur.group
    dragOverTarget.value = hitTestTarget(cur.group, ev.clientX, ev.clientY)
  }
  pointerDrag.value = {
    ...cur,
    currentX: ev.clientX,
    currentY: ev.clientY,
    active: isNowActive,
  }
}

function onWindowPointerUp(ev: PointerEvent): void {
  const cur = pointerDrag.value
  const hit = cur?.active ? hitTestTarget(cur.group, ev.clientX, ev.clientY) : null
  const wasActive = Boolean(cur?.active)
  cleanupPointerDrag()
  if (!cur || !wasActive) return

  suppressNextClickUntil = performance.now() + 250
  if (!hit) return

  if (cur.group === 'main') {
    const raw = cur.itemKey as NavModule
    if (!ALL_MODULES.includes(raw)) return
    const next = props.visibleModules.filter((m) => m !== raw)
    if (hit === 'end') {
      next.push(raw)
    } else {
      const idx = next.indexOf(hit as NavModule)
      if (idx >= 0) next.splice(idx, 0, raw)
      else next.push(raw)
    }
    emit('update:visibleModules', next)
  } else {
    const raw = cur.itemKey as NavSystemModule
    if (!ALL_SYSTEM_MODULES.includes(raw)) return
    const next = systemNavItems.value.map((s) => s.key).filter((m) => m !== raw)
    if (hit === 'end') {
      next.push(raw)
    } else {
      const idx = next.indexOf(hit as NavSystemModule)
      if (idx >= 0) next.splice(idx, 0, raw)
      else next.push(raw)
    }
    emit('update:systemModulesOrder', next)
  }
}

function cleanupPointerDrag(): void {
  pointerDrag.value = null
  dragOverTarget.value = null
  dragOverGroup.value = null
  window.removeEventListener('pointermove', onWindowPointerMove, true)
  window.removeEventListener('pointerup', onWindowPointerUp, true)
  window.removeEventListener('pointercancel', cleanupPointerDrag, true)
}

onBeforeUnmount(() => {
  cleanupPointerDrag()
})

function hideModule(mod: NavModule): void {
  if (performance.now() < suppressNextClickUntil) return
  emit(
    'update:visibleModules',
    props.visibleModules.filter((m) => m !== mod),
  )
}

function showModule(mod: NavModule): void {
  if (performance.now() < suppressNextClickUntil) return
  if (props.visibleModules.includes(mod)) return
  emit('update:visibleModules', [...props.visibleModules, mod])
}

function handleCustomizeToggle(): void {
  if (performance.now() < suppressNextClickUntil) return
  emit('update:customizing', !props.customizing)
}

function handleBarContextMenu(): void {
  emit('update:customizing', !props.customizing)
}
</script>

<template>
  <aside
    v-if="layout !== 'hidden' || customizing"
    class="nuvio-nav"
    :class="[
      `pos-${position}`,
      `sys-${systemPlacement}`,
      {
        'is-horizontal': isHorizontal,
        'is-vertical': isVertical,
        'is-floating': isFloating,
        'is-expanded': isExpanded,
        'is-pinned': isPinned,
        'is-customizing': customizing,
      },
    ]"
    aria-label="Primary navigation"
    @mouseenter="hovering = true"
    @mouseleave="hovering = false"
    @contextmenu.prevent="handleBarContextMenu"
  >
    <div v-if="!isFloating" class="brand" translate="no">
      <div class="brand-mark" aria-hidden="true">
        <VesselLogo :size="30" />
      </div>
      <span v-if="showLabels" class="brand-name">{{ t('app.name') }}</span>
    </div>

    <div
      v-if="systemPlacement === 'start'"
      class="nav-footer is-start"
      :class="{ 'is-system-customizing': customizing }"
      data-nav-sys-list="true"
    >
      <template v-for="sys in systemNavItems" :key="sys.key">
        <div
          v-if="customizing"
          class="nav-pill is-draggable"
          :class="{
            'is-active': sys.key === 'customize' ? customizing : route.path === '/settings',
            'is-drag-over': dragOverGroup === 'system' && dragOverTarget === sys.key,
            'is-dragging': pointerDrag?.active && pointerDrag.group === 'system' && pointerDrag.itemKey === sys.key,
          }"
          :data-nav-sys-target="sys.key"
          :title="sys.key === 'customize' ? t('settings.customize_navbar_done') : t('nav.settings')"
          @pointerdown="startPointerDrag('system', sys.key, false, $event)"
          @click="sys.key === 'customize' && handleCustomizeToggle()"
        >
          <GripVertical v-if="showLabels" :size="14" class="drag-grip" aria-hidden="true" />
          <Check v-if="sys.key === 'customize'" :size="17" class="nav-icon" aria-hidden="true" />
          <Settings v-else :size="19" class="nav-icon" aria-hidden="true" />
          <span v-if="showLabels" class="nav-label">
            {{ sys.key === 'customize' ? t('settings.customize_navbar_done') : t('nav.settings') }}
          </span>
        </div>
        <button
          v-else-if="sys.key === 'customize'"
          type="button"
          class="nav-pill nav-customize-trigger"
          :aria-label="t('settings.customize_navbar')"
          :title="t('settings.customize_navbar')"
          @click="handleCustomizeToggle"
        >
          <Pencil :size="16" class="nav-icon" aria-hidden="true" />
          <span v-if="showLabels" class="nav-label">{{ t('settings.customize_navbar') }}</span>
        </button>
        <RouterLink
          v-else
          to="/settings"
          class="nav-pill"
          :class="{ 'is-active': route.path === '/settings' }"
          :aria-label="t('nav.settings')"
          :title="t('nav.settings')"
        >
          <Settings :size="19" class="nav-icon" aria-hidden="true" />
          <span v-if="showLabels" class="nav-label">{{ t('nav.settings') }}</span>
        </RouterLink>
      </template>
    </div>

    <nav class="nav-list" data-nav-main-list="true">
      <template v-for="item in mainNavItems" :key="item.key">
        <div
          v-if="customizing"
          class="nav-pill is-draggable"
          :class="{
            'is-active': route.path === item.path,
            'is-drag-over': dragOverGroup === 'main' && dragOverTarget === item.key,
            'is-dragging': pointerDrag?.active && pointerDrag.group === 'main' && pointerDrag.itemKey === item.key,
          }"
          :data-nav-main-target="item.key"
          :title="t(item.labelKey)"
          @pointerdown="startPointerDrag('main', item.key, false, $event)"
        >
          <GripVertical v-if="showLabels" :size="14" class="drag-grip" aria-hidden="true" />
          <component :is="item.icon" :size="19" class="nav-icon" aria-hidden="true" />
          <span v-if="showLabels" class="nav-label">{{ t(item.labelKey) }}</span>
          <button
            type="button"
            class="pill-hide-btn"
            :aria-label="`Hide ${t(item.labelKey)}`"
            @click.stop="hideModule(item.key)"
          >
            <Minus :size="11" aria-hidden="true" />
          </button>
        </div>

        <RouterLink
          v-else
          :to="item.path"
          class="nav-pill"
          :class="{ 'is-active': route.path === item.path }"
          :aria-label="t(item.labelKey)"
          :title="t(item.labelKey)"
        >
          <component :is="item.icon" :size="19" class="nav-icon" aria-hidden="true" />
          <span v-if="showLabels" class="nav-label">{{ t(item.labelKey) }}</span>
        </RouterLink>
      </template>
      <div
        v-if="customizing"
        class="nav-drop-tail"
        :class="{ 'is-drag-over': dragOverGroup === 'main' && dragOverTarget === 'end' }"
        data-nav-main-target="end"
      />
    </nav>

    <div
      v-if="systemPlacement !== 'start'"
      class="nav-footer"
      :class="{ 'is-system-customizing': customizing }"
      data-nav-sys-list="true"
    >
      <RouterLink
        v-if="showFooterExtensions"
        to="/extensions"
        class="nav-pill"
        :class="{ 'is-active': route.path === '/extensions' }"
        :aria-label="t('nav.extensions')"
        :title="t('nav.extensions')"
      >
        <Puzzle :size="19" class="nav-icon" aria-hidden="true" />
        <span v-if="showLabels" class="nav-label">{{ t('nav.extensions') }}</span>
      </RouterLink>

      <template v-for="sys in systemNavItems" :key="sys.key">
        <div
          v-if="customizing"
          class="nav-pill is-draggable"
          :class="{
            'is-active': sys.key === 'customize' ? customizing : route.path === '/settings',
            'is-drag-over': dragOverGroup === 'system' && dragOverTarget === sys.key,
            'is-dragging': pointerDrag?.active && pointerDrag.group === 'system' && pointerDrag.itemKey === sys.key,
          }"
          :data-nav-sys-target="sys.key"
          :title="sys.key === 'customize' ? t('settings.customize_navbar_done') : t('nav.settings')"
          @pointerdown="startPointerDrag('system', sys.key, false, $event)"
          @click="sys.key === 'customize' && handleCustomizeToggle()"
        >
          <GripVertical v-if="showLabels" :size="14" class="drag-grip" aria-hidden="true" />
          <Check v-if="sys.key === 'customize'" :size="17" class="nav-icon" aria-hidden="true" />
          <Settings v-else :size="19" class="nav-icon" aria-hidden="true" />
          <span v-if="showLabels" class="nav-label">
            {{ sys.key === 'customize' ? t('settings.customize_navbar_done') : t('nav.settings') }}
          </span>
        </div>
        <button
          v-else-if="sys.key === 'customize'"
          type="button"
          class="nav-pill nav-customize-trigger"
          :aria-label="t('settings.customize_navbar')"
          :title="t('settings.customize_navbar')"
          @click="handleCustomizeToggle"
        >
          <Pencil :size="16" class="nav-icon" aria-hidden="true" />
          <span v-if="showLabels" class="nav-label">{{ t('settings.customize_navbar') }}</span>
        </button>
        <RouterLink
          v-else
          to="/settings"
          class="nav-pill"
          :class="{ 'is-active': route.path === '/settings' }"
          :aria-label="t('nav.settings')"
          :title="t('nav.settings')"
        >
          <Settings :size="19" class="nav-icon" aria-hidden="true" />
          <span v-if="showLabels" class="nav-label">{{ t('nav.settings') }}</span>
        </RouterLink>
      </template>
    </div>
  </aside>

  <Teleport to="body">
    <div
      v-if="pointerDrag?.active"
      class="nav-pointer-ghost"
      :style="{
        left: `${pointerDrag.currentX + 12}px`,
        top: `${pointerDrag.currentY - 16}px`,
      }"
    >
      <component :is="pointerDrag.icon" :size="16" aria-hidden="true" />
      <span>{{ pointerDrag.label }}</span>
    </div>

    <Transition name="modal-pop">
      <div
        v-if="customizing"
        class="v-card nav-customize-palette"
        role="dialog"
        aria-label="Customize navigation bar"
      >
        <div class="palette-head">
          <div>
            <strong>{{ t('settings.customize_navbar') }}</strong>
            <p class="v-muted palette-hint">{{ t('settings.customize_navbar_hint') }}</p>
          </div>
          <button
            type="button"
            class="v-btn v-btn-sm v-btn-primary"
            @click="emit('update:customizing', false)"
          >
            <Check :size="14" aria-hidden="true" />
            {{ t('settings.customize_navbar_done') }}
          </button>
        </div>

        <div class="palette-row">
          <span class="palette-label">{{ t('settings.nav_position') }}</span>
          <div class="palette-chips">
            <button
              v-for="pos in (['left', 'right', 'top', 'bottom'] as const)"
              :key="pos"
              type="button"
              class="v-btn v-btn-sm"
              :class="{ 'v-btn-accent': position === pos }"
              @click="emit('update:position', pos)"
            >
              {{ t(`settings.pos_${pos}`) }}
            </button>
          </div>
        </div>

        <div class="palette-row">
          <span class="palette-label">{{ t('settings.nav_layout') }}</span>
          <div class="palette-chips">
            <button
              v-for="opt in styleOptions"
              :key="opt.value"
              type="button"
              class="v-btn v-btn-sm"
              :class="{ 'v-btn-accent': layout === opt.value }"
              @click="emit('update:layout', opt.value)"
            >
              {{ t(opt.labelKey) }}
            </button>
          </div>
        </div>

        <div class="palette-row">
          <span class="palette-label">{{ t('settings.system_section') }}</span>
          <div class="palette-chips">
            <button
              type="button"
              class="v-btn v-btn-sm"
              :class="{ 'v-btn-accent': systemPlacement === 'end' }"
              @click="emit('update:systemPlacement', 'end')"
            >
              {{ t('settings.sys_pos_end') }}
            </button>
            <button
              type="button"
              class="v-btn v-btn-sm"
              :class="{ 'v-btn-accent': systemPlacement === 'start' }"
              @click="emit('update:systemPlacement', 'start')"
            >
              {{ t('settings.sys_pos_start') }}
            </button>
          </div>
          <div class="palette-hidden-tray" data-nav-sys-list="true">
            <div
              v-for="sys in systemNavItems"
              :key="`sys-tray-${sys.key}`"
              class="tray-chip"
              :data-nav-sys-target="sys.key"
              @pointerdown="startPointerDrag('system', sys.key, true, $event)"
            >
              <GripVertical :size="13" aria-hidden="true" />
              <component :is="sys.icon" :size="15" aria-hidden="true" />
              <span>{{ sys.key === 'customize' ? t('settings.customize_navbar_done') : t('nav.settings') }}</span>
            </div>
          </div>
        </div>

        <div class="palette-row">
          <span class="palette-label">{{ t('settings.customize_navbar_hidden') }}</span>
          <div class="palette-hidden-tray">
            <span v-if="!hiddenModules.length" class="v-muted palette-empty">
              {{ t('common.none') }}
            </span>
            <div
              v-for="mod in hiddenModules"
              :key="mod.key"
              class="tray-chip"
              @pointerdown="startPointerDrag('main', mod.key, true, $event)"
              @click="showModule(mod.key)"
            >
              <component :is="mod.icon" :size="15" aria-hidden="true" />
              <span>{{ t(mod.labelKey) }}</span>
              <Plus :size="13" aria-hidden="true" />
            </div>
          </div>
        </div>

        <div class="palette-row">
          <span class="palette-label">Vessel Studio</span>
          <div class="palette-chips">
            <button
              type="button"
              class="v-btn v-btn-sm"
              :class="{ 'v-btn-primary': studioEditMode }"
              @click="studioEditMode = !studioEditMode"
            >
              <Pencil :size="13" aria-hidden="true" />
              {{ studioEditMode ? 'Studio Düzenleme: Açık' : 'Studio Düzenleme Modu' }}
            </button>
            <button
              type="button"
              class="v-btn v-btn-sm"
              @click="widgetStoreOpen = true; emit('update:customizing', false)"
            >
              <Plus :size="13" aria-hidden="true" />
              Widget Store
            </button>
            <button
              type="button"
              class="v-btn v-btn-sm"
              @click="themeStudioOpen = true; emit('update:customizing', false)"
            >
              Tema Stüdyosu
            </button>
            <button
              type="button"
              class="v-btn v-btn-sm"
              @click="automationModalOpen = true; emit('update:customizing', false)"
            >
              Çalışma Alanı &amp; Kestirmeler
            </button>
            <button
              type="button"
              class="v-btn v-btn-sm"
              :class="{ 'v-btn-accent': tabsEnabled }"
              @click="setTabsEnabled(!tabsEnabled)"
            >
              {{ tabsEnabled ? 'Sekmeler: Açık' : 'Sekmeler: Kapalı' }}
            </button>
          </div>
        </div>

        <div class="palette-foot">
          <button type="button" class="v-btn v-btn-sm" @click="emit('reset')">
            <RotateCcw :size="13" aria-hidden="true" />
            {{ t('settings.customize_navbar_reset') }}
          </button>
        </div>
      </div>
    </Transition>
  </Teleport>
</template>

<style scoped>
.nuvio-nav {
  position: relative;
  display: flex;
  flex-direction: column;
  align-items: center;
  width: 72px;
  flex-shrink: 0;
  background: var(--vessel-surface-nav);
  border-right: 1px solid var(--vessel-border);
  padding: 1.15rem 0.65rem;
  gap: 1.25rem;
  z-index: 30;
  transition: width 0.28s cubic-bezier(0.22, 1, 0.36, 1);
  user-select: none;
}

.nuvio-nav.pos-right {
  border-right: none;
  border-left: 1px solid var(--vessel-border);
}

.nuvio-nav.is-expanded {
  width: 224px;
  align-items: stretch;
  padding: 1.15rem 0.85rem;
}

.nuvio-nav.is-horizontal {
  width: 100%;
  flex-direction: row;
  align-items: center;
  border-right: none;
  border-left: none;
  border-bottom: 1px solid var(--vessel-border);
  padding: 0.65rem 1.5rem;
}

.nuvio-nav.is-horizontal.pos-bottom {
  border-bottom: none;
  border-top: 1px solid var(--vessel-border);
}

.nuvio-nav.is-horizontal.is-floating {
  position: fixed;
  left: 50%;
  bottom: 1.1rem;
  transform: translateX(-50%);
  width: auto;
  max-width: calc(100vw - 2rem);
  flex-direction: row;
  align-items: center;
  gap: 0.45rem;
  padding: 0.45rem 0.7rem;
  border-radius: 999px;
  border: 1px solid var(--vessel-border-strong);
  background: rgba(14, 15, 24, 0.96);
  box-shadow: 0 18px 44px rgba(0, 0, 0, 0.36);
  z-index: 45;
}

.nuvio-nav.is-horizontal.is-floating.pos-top {
  top: 1rem;
  bottom: auto;
}

.nuvio-nav.is-customizing {
  outline: 2px dashed color-mix(in srgb, var(--vessel-accent) 72%, transparent);
  outline-offset: -2px;
}

.brand {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 0.7rem;
  padding: 0.25rem;
  font-weight: 800;
  font-size: 1.12rem;
  letter-spacing: -0.025em;
}

.nuvio-nav.is-expanded .brand,
.nuvio-nav.is-horizontal .brand {
  justify-content: flex-start;
  padding-left: 0.45rem;
}

.brand-mark {
  display: flex;
  align-items: center;
  justify-content: center;
  color: var(--vessel-text-primary);
  flex-shrink: 0;
}

.nav-list {
  display: flex;
  flex-direction: column;
  gap: 0.45rem;
  flex: 1;
}

.nuvio-nav.is-horizontal .nav-list {
  flex-direction: row;
  flex: 1;
  overflow-x: auto;
}

.nav-drop-tail {
  min-height: 16px;
  min-width: 16px;
  border-radius: 8px;
  transition: background-color 0.15s ease;
}

.nav-drop-tail.is-drag-over {
  background: color-mix(in srgb, var(--vessel-accent) 26%, transparent);
  outline: 1px dashed var(--vessel-accent);
}

.nav-pill {
  position: relative;
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 0.75rem;
  height: 44px;
  min-width: 44px;
  padding: 0 0.75rem;
  border-radius: 13px;
  border: none;
  background: transparent;
  color: var(--vessel-text-muted);
  font-weight: 500;
  cursor: pointer;
  transition:
    background-color 0.18s ease,
    color 0.18s ease,
    transform 0.18s cubic-bezier(0.22, 1, 0.36, 1);
  white-space: nowrap;
}

.nuvio-nav.is-expanded .nav-pill,
.nuvio-nav.is-horizontal .nav-pill {
  justify-content: flex-start;
  padding: 0 0.9rem;
}

.nuvio-nav.is-floating .nav-pill {
  height: 40px;
  min-width: 40px;
  padding: 0 0.65rem;
  border-radius: 999px;
}

.nav-pill:hover {
  background: var(--vessel-surface-hover);
  color: var(--vessel-text-primary);
  transform: translateX(2px);
}

.nuvio-nav.pos-right .nav-pill:hover {
  transform: translateX(-2px);
}

.nuvio-nav.is-horizontal .nav-pill:hover {
  transform: translateY(-1px);
}

.nuvio-nav.is-floating .nav-pill:hover {
  transform: translateY(-2px);
}

.nav-pill.is-active {
  background: linear-gradient(90deg, color-mix(in srgb, var(--vessel-accent) 22%, transparent), color-mix(in srgb, var(--vessel-accent-secondary) 10%, transparent));
  color: var(--vessel-text-primary);
  font-weight: 600;
  box-shadow: inset 0 0 0 1px color-mix(in srgb, var(--vessel-accent) 34%, transparent);
}

.nav-pill.is-active::before {
  content: '';
  position: absolute;
  left: -4px;
  top: 10px;
  bottom: 10px;
  width: 3px;
  border-radius: 999px;
  background: var(--vessel-accent);
  box-shadow: 0 0 14px var(--vessel-accent);
}

.nuvio-nav.pos-right .nav-pill.is-active::before {
  left: auto;
  right: -4px;
}

.nuvio-nav.is-horizontal .nav-pill.is-active::before {
  left: 12px;
  right: 12px;
  top: auto;
  bottom: -2px;
  width: auto;
  height: 3px;
}

.nuvio-nav.is-horizontal.pos-bottom .nav-pill.is-active::before {
  top: -2px;
  bottom: auto;
}

.nuvio-nav.is-floating .nav-pill.is-active::before {
  left: 12px;
  right: 12px;
  top: auto;
  bottom: 2px;
  width: auto;
  height: 3px;
}

.nav-pill.is-draggable {
  cursor: grab;
  border: 1px dashed color-mix(in srgb, var(--vessel-accent) 40%, transparent);
  touch-action: none;
}

.nav-pill.is-draggable:active {
  cursor: grabbing;
}

.nav-pill.is-drag-over {
  outline: 2px solid var(--vessel-accent);
  background: color-mix(in srgb, var(--vessel-accent) 18%, transparent);
}

.nav-pill.is-dragging {
  opacity: 0.4;
}

.drag-grip {
  color: var(--vessel-text-muted);
  flex-shrink: 0;
}

.pill-hide-btn {
  margin-left: auto;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 18px;
  height: 18px;
  border-radius: 999px;
  border: 1px solid var(--vessel-border-strong);
  background: var(--vessel-bg-surface);
  color: var(--vessel-text-primary);
  cursor: pointer;
  padding: 0;
}

.nuvio-nav:not(.is-expanded):not(.is-horizontal) .pill-hide-btn {
  position: absolute;
  top: -4px;
  right: -4px;
}

.pill-hide-btn:hover {
  background: var(--vessel-danger);
  color: #0a0b10;
  border-color: transparent;
}

.nav-icon {
  flex-shrink: 0;
}

.nav-footer {
  display: flex;
  flex-direction: column;
  gap: 0.45rem;
  padding-top: 0.65rem;
  border-top: 1px solid var(--vessel-border);
}

.nav-footer.is-start {
  padding-top: 0;
  padding-bottom: 0.65rem;
  border-top: none;
  border-bottom: 1px solid var(--vessel-border);
}

.nuvio-nav.is-horizontal .nav-footer {
  flex-direction: row;
  align-items: center;
  padding-top: 0;
  padding-bottom: 0;
  padding-left: 0.55rem;
  border-top: none;
  border-bottom: none;
  border-left: 1px solid var(--vessel-border);
}

.nuvio-nav.is-horizontal .nav-footer.is-start {
  padding-left: 0;
  padding-right: 0.55rem;
  border-left: none;
  border-right: 1px solid var(--vessel-border);
}

.nav-footer.is-system-customizing {
  background: color-mix(in srgb, var(--vessel-accent) 6%, transparent);
  border-radius: 12px;
  padding: 0.45rem;
}

.nav-customize-trigger {
  opacity: 0.72;
}

.nav-customize-trigger:hover,
.nav-customize-trigger.is-active {
  opacity: 1;
}

.nav-pointer-ghost {
  position: fixed;
  z-index: 9999;
  pointer-events: none;
  display: inline-flex;
  align-items: center;
  gap: 0.45rem;
  padding: 0.45rem 0.85rem;
  border-radius: 999px;
  background: var(--vessel-bg-elevated);
  border: 1.5px solid var(--vessel-accent);
  color: var(--vessel-text-primary);
  font-size: 0.85rem;
  font-weight: 600;
  box-shadow: 0 12px 32px rgba(0, 0, 0, 0.5);
}

.nav-customize-palette {
  position: fixed;
  left: 50%;
  top: 50%;
  transform: translate(-50%, -50%);
  width: min(580px, calc(100vw - 2rem));
  max-height: calc(100vh - 3rem);
  overflow-y: auto;
  z-index: 110;
  display: flex;
  flex-direction: column;
  gap: 0.9rem;
  box-shadow: 0 24px 64px rgba(0, 0, 0, 0.55);
  border-color: color-mix(in srgb, var(--vessel-accent) 45%, transparent);
}

.palette-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 1rem;
}

.palette-hint {
  margin: 0.25rem 0 0;
  font-size: 0.8rem;
}

.palette-row {
  display: flex;
  flex-direction: column;
  gap: 0.45rem;
}

.palette-label {
  font-size: 0.8rem;
  font-weight: 700;
  color: var(--vessel-text-muted);
  text-transform: uppercase;
  letter-spacing: 0.05em;
}

.palette-chips {
  display: flex;
  flex-wrap: wrap;
  gap: 0.45rem;
}

.palette-hidden-tray {
  display: flex;
  flex-wrap: wrap;
  gap: 0.5rem;
  min-height: 44px;
  padding: 0.6rem;
  border-radius: var(--vessel-radius);
  border: 1px dashed var(--vessel-border-strong);
  background: var(--vessel-surface-input);
  align-items: center;
}

.palette-empty {
  font-size: 0.82rem;
}

.tray-chip {
  display: inline-flex;
  align-items: center;
  gap: 0.45rem;
  padding: 0.35rem 0.75rem;
  border-radius: 999px;
  background: var(--vessel-bg-elevated);
  border: 1px solid var(--vessel-border-strong);
  font-size: 0.84rem;
  font-weight: 600;
  cursor: grab;
  user-select: none;
  touch-action: none;
}

.tray-chip:hover {
  border-color: var(--vessel-accent);
  color: var(--vessel-accent);
}

.palette-foot {
  display: flex;
  justify-content: flex-end;
  padding-top: 0.35rem;
  border-top: 1px solid var(--vessel-border);
}
</style>
