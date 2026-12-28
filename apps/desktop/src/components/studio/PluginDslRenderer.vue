<script setup lang="ts">
import { ref } from 'vue'
import { useRouter } from 'vue-router'
import { vesselApi } from '@/api/vessel'
import { pushToast } from '@/composables/useVesselEvents'
import type { UiDslAction, UiDslNode } from '@/types/vessel'

const props = defineProps<{
  node: UiDslNode
  pluginId: string
  moduleId: string
}>()

const emit = defineEmits<{
  (e: 'refresh'): void
}>()

const router = useRouter()
const activeTabs = ref<Record<string, string>>({})
const openAccordions = ref<Record<string, boolean>>({})
const searchInputs = ref<Record<string, string>>({})

async function handleAction(action?: UiDslAction | null): Promise<void> {
  if (!action) return
  switch (action.kind) {
    case 'open_details':
      await router.push(`/details/${encodeURIComponent(props.pluginId)}/${encodeURIComponent(action.nativeId)}`)
      break
    case 'open_search':
      await router.push({ path: '/discover', query: { q: action.query } })
      break
    case 'refresh_module':
      emit('refresh')
      break
    case 'show_toast':
      pushToast('info', action.message)
      break
    case 'run_plugin_action':
      try {
        await vesselApi.dispatchPluginUiAction(
          props.pluginId,
          props.moduleId,
          action.actionId,
          action.payload ?? {},
        )
        emit('refresh')
      } catch (err) {
        pushToast('error', String(err))
      }
      break
    case 'play_stream':
      pushToast('info', action.title || action.streamId)
      break
    case 'navigate_module':
      emit('refresh')
      break
  }
}

function asNodeList(val: unknown): UiDslNode[] {
  return Array.isArray(val) ? (val as UiDslNode[]) : []
}

function asItems(val: unknown): Array<Record<string, unknown>> {
  return Array.isArray(val) ? (val as Array<Record<string, unknown>>) : []
}
</script>

<template>
  <div
    v-if="node.type === 'row'"
    class="dsl-row"
    :style="{
      gap: `${Number(node.gap ?? 10)}px`,
      flexWrap: node.wrap ? 'wrap' : 'nowrap',
    }"
  >
    <PluginDslRenderer
      v-for="(child, idx) in asNodeList(node.children)"
      :key="idx"
      :node="child"
      :plugin-id="pluginId"
      :module-id="moduleId"
      @refresh="emit('refresh')"
    />
  </div>

  <div
    v-else-if="node.type === 'column'"
    class="dsl-col"
    :style="{ gap: `${Number(node.gap ?? 10)}px` }"
  >
    <PluginDslRenderer
      v-for="(child, idx) in asNodeList(node.children)"
      :key="idx"
      :node="child"
      :plugin-id="pluginId"
      :module-id="moduleId"
      @refresh="emit('refresh')"
    />
  </div>

  <div
    v-else-if="node.type === 'grid'"
    class="dsl-grid"
    :style="{
      gridTemplateColumns: `repeat(${Math.min(6, Math.max(1, Number(node.cols ?? 2)))}, minmax(0, 1fr))`,
      gap: `${Number(node.gap ?? 10)}px`,
    }"
  >
    <PluginDslRenderer
      v-for="(child, idx) in asNodeList(node.children)"
      :key="idx"
      :node="child"
      :plugin-id="pluginId"
      :module-id="moduleId"
      @refresh="emit('refresh')"
    />
  </div>

  <div v-else-if="node.type === 'card'" class="dsl-card v-card">
    <div v-if="node.title || node.subtitle" class="dsl-card-head">
      <strong v-if="node.title">{{ node.title }}</strong>
      <span v-if="node.subtitle" class="v-muted">{{ node.subtitle }}</span>
    </div>
    <PluginDslRenderer
      v-if="node.child"
      :node="node.child as UiDslNode"
      :plugin-id="pluginId"
      :module-id="moduleId"
      @refresh="emit('refresh')"
    />
  </div>

  <div v-else-if="node.type === 'tabs'" class="dsl-tabs">
    <div class="dsl-tab-bar">
      <button
        v-for="tab in asItems(node.tabs)"
        :key="String(tab.id)"
        type="button"
        class="v-btn v-btn-sm"
        :class="{
          'v-btn-accent':
            (activeTabs[String(node.activeId ?? 'default')] ?? String(asItems(node.tabs)[0]?.id ?? '')) ===
            String(tab.id),
        }"
        @click="activeTabs[String(node.activeId ?? 'default')] = String(tab.id)"
      >
        {{ tab.label }}
      </button>
    </div>
    <template v-for="tab in asItems(node.tabs)" :key="`body-${String(tab.id)}`">
      <PluginDslRenderer
        v-if="
          (activeTabs[String(node.activeId ?? 'default')] ?? String(asItems(node.tabs)[0]?.id ?? '')) ===
          String(tab.id)
        "
        :node="tab.content as UiDslNode"
        :plugin-id="pluginId"
        :module-id="moduleId"
        @refresh="emit('refresh')"
      />
    </template>
  </div>

  <div v-else-if="node.type === 'accordion'" class="dsl-accordion v-card">
    <button
      type="button"
      class="dsl-acc-head"
      @click="openAccordions[String(node.title)] = !(openAccordions[String(node.title)] ?? Boolean(node.expanded))"
    >
      <strong>{{ node.title }}</strong>
      <span>{{ (openAccordions[String(node.title)] ?? Boolean(node.expanded)) ? '−' : '+' }}</span>
    </button>
    <PluginDslRenderer
      v-if="(openAccordions[String(node.title)] ?? Boolean(node.expanded)) && node.child"
      :node="node.child as UiDslNode"
      :plugin-id="pluginId"
      :module-id="moduleId"
      @refresh="emit('refresh')"
    />
  </div>

  <div v-else-if="node.type === 'stat_tile'" class="dsl-stat v-card">
    <span class="v-muted dsl-stat-label">{{ node.label }}</span>
    <strong class="dsl-stat-val">{{ node.value }}</strong>
    <span v-if="node.delta" class="v-badge v-badge-accent">{{ node.delta }}</span>
  </div>

  <div v-else-if="node.type === 'progress_bar'" class="dsl-progress">
    <div v-if="node.label || node.valueLabel" class="dsl-prog-head">
      <span>{{ node.label }}</span>
      <span class="v-muted">{{ node.valueLabel ?? `${node.percent}%` }}</span>
    </div>
    <div class="dsl-prog-track">
      <div class="dsl-prog-fill" :style="{ width: `${Math.min(100, Math.max(0, Number(node.percent ?? 0)))}%` }" />
    </div>
  </div>

  <div v-else-if="node.type === 'media_card_row'" class="dsl-media-row">
    <strong v-if="node.title" class="dsl-row-title">{{ node.title }}</strong>
    <div class="dsl-scroll-items">
      <button
        v-for="item in asItems(node.items)"
        :key="String(item.nativeId)"
        type="button"
        class="dsl-media-card"
        @click="handleAction((item.action as UiDslAction) ?? { kind: 'open_details', nativeId: String(item.nativeId) })"
      >
        <img v-if="item.poster" :src="String(item.poster)" :alt="String(item.title)" loading="lazy" />
        <span class="dsl-mc-title">{{ item.title }}</span>
        <span v-if="item.subtitle" class="v-muted dsl-mc-sub">{{ item.subtitle }}</span>
      </button>
    </div>
  </div>

  <div v-else-if="node.type === 'timeline' || node.type === 'calendar_grid'" class="dsl-timeline">
    <div
      v-for="(entry, idx) in asItems(node.entries ?? node.days)"
      :key="idx"
      class="dsl-tl-item"
      @click="handleAction(entry.action as UiDslAction)"
    >
      <span class="v-badge" :class="{ 'v-badge-accent': entry.live }">{{ entry.timeLabel }}</span>
      <div class="dsl-tl-copy">
        <strong>{{ entry.title }}</strong>
        <span v-if="entry.subtitle" class="v-muted">{{ entry.subtitle }}</span>
      </div>
    </div>
  </div>

  <div v-else-if="node.type === 'key_value_table'" class="dsl-kv-table">
    <div v-for="(row, idx) in asItems(node.rows)" :key="idx" class="dsl-kv-row">
      <span class="v-muted">{{ row.key }}</span>
      <strong>{{ row.value }}</strong>
    </div>
  </div>

  <span v-else-if="node.type === 'badge'" class="v-badge v-badge-accent">{{ node.text }}</span>

  <span v-else-if="node.type === 'live_dot'" class="dsl-live-dot">
    <span class="dot" />
    <span>{{ node.label }}</span>
  </span>

  <p v-else-if="node.type === 'markdown_text'" class="dsl-md">{{ node.content }}</p>

  <button
    v-else-if="node.type === 'button'"
    type="button"
    class="v-btn v-btn-sm"
    :class="{ 'v-btn-primary': node.variant === 'primary' }"
    @click="handleAction(node.action as UiDslAction)"
  >
    {{ node.label }}
  </button>

  <div v-else-if="node.type === 'search_box'" class="dsl-search">
    <input
      v-model="searchInputs[String(node.actionId)]"
      type="text"
      class="v-input"
      :placeholder="String(node.placeholder ?? 'Ara...')"
      @keydown.enter="
        handleAction({
          kind: 'run_plugin_action',
          actionId: String(node.actionId),
          payload: { query: searchInputs[String(node.actionId)] ?? '' },
        })
      "
    />
  </div>

  <div v-else-if="node.type === 'filter_chips'" class="dsl-row" style="flex-wrap: wrap; gap: 6px">
    <button
      v-for="opt in asItems(node.options)"
      :key="String(opt.value)"
      type="button"
      class="v-btn v-btn-sm"
      :class="{ 'v-btn-accent': node.selected === opt.value }"
      @click="
        handleAction({
          kind: 'run_plugin_action',
          actionId: String(node.actionId),
          payload: { value: opt.value },
        })
      "
    >
      {{ opt.label }}
    </button>
  </div>
</template>

<style scoped>
.dsl-row {
  display: flex;
  align-items: center;
}
.dsl-col {
  display: flex;
  flex-direction: column;
}
.dsl-grid {
  display: grid;
}
.dsl-card {
  padding: 0.75rem 0.9rem;
}
.dsl-card-head {
  display: flex;
  flex-direction: column;
  gap: 0.15rem;
  margin-bottom: 0.5rem;
}
.dsl-tab-bar {
  display: flex;
  flex-wrap: wrap;
  gap: 0.4rem;
  margin-bottom: 0.6rem;
}
.dsl-acc-head {
  width: 100%;
  display: flex;
  justify-content: space-between;
  background: transparent;
  border: none;
  color: inherit;
  cursor: pointer;
}
.dsl-stat {
  display: flex;
  flex-direction: column;
  gap: 0.25rem;
  padding: 0.75rem;
}
.dsl-stat-val {
  font-size: 1.45rem;
}
.dsl-prog-head {
  display: flex;
  justify-content: space-between;
  font-size: 0.8rem;
  margin-bottom: 0.25rem;
}
.dsl-prog-track {
  height: 7px;
  border-radius: 999px;
  background: var(--vessel-bg-elevated);
  overflow: hidden;
}
.dsl-prog-fill {
  height: 100%;
  background: var(--vessel-accent);
}
.dsl-scroll-items {
  display: flex;
  gap: 0.65rem;
  overflow-x: auto;
  padding: 0.25rem 0;
}
.dsl-media-card {
  width: 118px;
  flex-shrink: 0;
  display: flex;
  flex-direction: column;
  gap: 0.3rem;
  background: var(--vessel-bg-elevated);
  border: 1px solid var(--vessel-border);
  border-radius: var(--vessel-radius);
  padding: 0.35rem;
  color: inherit;
  text-align: left;
  cursor: pointer;
}
.dsl-media-card img {
  width: 100%;
  aspect-ratio: 2 / 3;
  object-fit: cover;
  border-radius: 6px;
}
.dsl-mc-title {
  font-size: 0.78rem;
  font-weight: 600;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.dsl-mc-sub {
  font-size: 0.72rem;
}
.dsl-timeline {
  display: flex;
  flex-direction: column;
  gap: 0.45rem;
}
.dsl-tl-item {
  display: flex;
  align-items: center;
  gap: 0.6rem;
  padding: 0.4rem 0.55rem;
  border-radius: 8px;
  background: var(--vessel-bg-elevated);
  cursor: pointer;
}
.dsl-tl-copy {
  display: flex;
  flex-direction: column;
  font-size: 0.82rem;
}
.dsl-kv-table {
  display: flex;
  flex-direction: column;
  gap: 0.35rem;
}
.dsl-kv-row {
  display: flex;
  justify-content: space-between;
  font-size: 0.82rem;
}
.dsl-live-dot {
  display: inline-flex;
  align-items: center;
  gap: 0.35rem;
  font-size: 0.8rem;
  font-weight: 600;
}
.dsl-live-dot .dot {
  width: 8px;
  height: 8px;
  border-radius: 999px;
  background: var(--vessel-danger);
}
.dsl-md {
  margin: 0;
  font-size: 0.86rem;
  line-height: 1.5;
}
</style>
