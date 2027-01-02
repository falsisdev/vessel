<script setup lang="ts">
import { computed, onMounted, ref, shallowRef } from 'vue'
import { ChevronDown, ChevronRight, Layers } from 'lucide-vue-next'
import { isTauriRuntime, vesselApi } from '@/api/vessel'
import { useI18n } from '@/composables/useI18n'
import { useUiPreferences } from '@/composables/useUiPreferences'
import { pushToast } from '@/composables/useVesselEvents'
import type {
  CrossSourcePreferences,
  PluginListEntry,
  TitlesIntegrationMode,
} from '@/types/vessel'

const { t } = useI18n()
const { uiPreferences, savePreferences } = useUiPreferences()

const expanded = shallowRef(true)
const plugins = ref<PluginListEntry[]>([])
const loadingPlugins = shallowRef(false)

const crossPrefs = computed<CrossSourcePreferences>(() => ({
  enabled: uiPreferences.value.crossSource?.enabled ?? true,
  preMatchOnDetails: uiPreferences.value.crossSource?.preMatchOnDetails ?? true,
  pinTitlesContainerFirst: uiPreferences.value.crossSource?.pinTitlesContainerFirst ?? true,
  pluginOverrides: { ...(uiPreferences.value.crossSource?.pluginOverrides ?? {}) },
  disabledPluginIds: [...(uiPreferences.value.crossSource?.disabledPluginIds ?? [])],
}))

const configurablePlugins = computed(() =>
  plugins.value.filter((p) => {
    const id = p.manifest.id
    if (id === 'titles-container' || id === 'subtitles-container') return false
    const caps = p.manifest.capabilities ?? []
    return caps.includes('vod') || caps.includes('search') || caps.includes('stream')
  }),
)

async function patchCrossPrefs(patch: Partial<CrossSourcePreferences>): Promise<void> {
  const next: CrossSourcePreferences = {
    ...crossPrefs.value,
    ...patch,
  }
  uiPreferences.value.crossSource = next
  try {
    await savePreferences(uiPreferences.value)
  } catch (err) {
    pushToast('error', String(err))
  }
}

function isPluginAutoEnabled(pluginId: string): boolean {
  return !crossPrefs.value.disabledPluginIds.includes(pluginId)
}

async function togglePluginAuto(pluginId: string, enabled: boolean): Promise<void> {
  const set = new Set(crossPrefs.value.disabledPluginIds)
  if (enabled) {
    set.delete(pluginId)
  } else {
    set.add(pluginId)
  }
  await patchCrossPrefs({ disabledPluginIds: Array.from(set) })
}

function pluginIntegrationValue(plugin: PluginListEntry): TitlesIntegrationMode | 'default' {
  return crossPrefs.value.pluginOverrides[plugin.manifest.id] ?? 'default'
}

async function setPluginIntegration(pluginId: string, raw: string): Promise<void> {
  const nextOverrides = { ...crossPrefs.value.pluginOverrides }
  if (raw === 'default') {
    delete nextOverrides[pluginId]
  } else {
    nextOverrides[pluginId] = raw as TitlesIntegrationMode
  }
  await patchCrossPrefs({ pluginOverrides: nextOverrides })
}

onMounted(async () => {
  if (!isTauriRuntime()) return
  loadingPlugins.value = true
  try {
    plugins.value = await vesselApi.listPlugins()
  } catch {
    // Non-fatal in settings
  } finally {
    loadingPlugins.value = false
  }
})
</script>

<template>
  <div class="v-card section-card">
    <button
      type="button"
      class="section-collapse-head"
      @click="expanded = !expanded"
    >
      <div class="section-title-row">
        <Layers :size="18" class="section-icon" aria-hidden="true" />
        <h3>{{ t('settings.cross_source_title') }}</h3>
      </div>
      <ChevronDown v-if="expanded" :size="16" aria-hidden="true" />
      <ChevronRight v-else :size="16" aria-hidden="true" />
    </button>

    <div v-show="expanded" class="cross-source-body">
      <div class="v-setting-row">
        <span class="setting-copy">
          <strong>{{ t('settings.cross_source_enabled') }}</strong>
          <span class="v-muted">{{ t('settings.cross_source_enabled_desc') }}</span>
        </span>
        <label class="v-switch">
          <input
            :checked="crossPrefs.enabled"
            type="checkbox"
            class="v-switch-input"
            @change="patchCrossPrefs({ enabled: ($event.target as HTMLInputElement).checked })"
          />
          <span class="v-switch-track" aria-hidden="true" />
        </label>
      </div>

      <div class="v-setting-row">
        <span class="setting-copy">
          <strong>{{ t('settings.cross_source_prematch') }}</strong>
          <span class="v-muted">{{ t('settings.cross_source_prematch_desc') }}</span>
        </span>
        <label class="v-switch">
          <input
            :checked="crossPrefs.preMatchOnDetails"
            :disabled="!crossPrefs.enabled"
            type="checkbox"
            class="v-switch-input"
            @change="patchCrossPrefs({ preMatchOnDetails: ($event.target as HTMLInputElement).checked })"
          />
          <span class="v-switch-track" aria-hidden="true" />
        </label>
      </div>

      <div class="v-setting-row">
        <span class="setting-copy">
          <strong>{{ t('settings.cross_source_pin_titles') }}</strong>
          <span class="v-muted">{{ t('settings.cross_source_pin_titles_desc') }}</span>
        </span>
        <label class="v-switch">
          <input
            :checked="crossPrefs.pinTitlesContainerFirst"
            type="checkbox"
            class="v-switch-input"
            @change="patchCrossPrefs({ pinTitlesContainerFirst: ($event.target as HTMLInputElement).checked })"
          />
          <span class="v-switch-track" aria-hidden="true" />
        </label>
      </div>

      <div v-if="configurablePlugins.length > 0" class="cross-source-plugins">
        <div class="cross-source-subhead">
          <strong>{{ t('settings.cross_source_plugins_title') }}</strong>
          <span class="v-muted">{{ t('settings.cross_source_plugins_desc') }}</span>
        </div>

        <div
          v-for="plugin in configurablePlugins"
          :key="plugin.manifest.id"
          class="cross-source-plugin-row"
        >
          <div class="cross-source-plugin-meta">
            <strong>{{ plugin.manifest.name }}</strong>
            <span class="v-muted">{{ plugin.manifest.id }}</span>
          </div>

          <div class="cross-source-plugin-controls">
            <select
              class="v-select v-select-sm"
              :value="pluginIntegrationValue(plugin)"
              :aria-label="`${plugin.manifest.name} Titles Container mode`"
              @change="setPluginIntegration(plugin.manifest.id, ($event.target as HTMLSelectElement).value)"
            >
              <option value="default">{{ t('settings.cross_source_mode_default') }}</option>
              <option value="merge">{{ t('settings.cross_source_mode_merge') }}</option>
              <option value="standalone">{{ t('settings.cross_source_mode_standalone') }}</option>
              <option value="exclude">{{ t('settings.cross_source_mode_exclude') }}</option>
            </select>

            <label class="v-switch" :title="t('settings.cross_source_enabled')">
              <input
                :checked="isPluginAutoEnabled(plugin.manifest.id)"
                :disabled="!crossPrefs.enabled"
                type="checkbox"
                class="v-switch-input"
                @change="togglePluginAuto(plugin.manifest.id, ($event.target as HTMLInputElement).checked)"
              />
              <span class="v-switch-track" aria-hidden="true" />
            </label>
          </div>
        </div>
      </div>
    </div>
  </div>
</template>

<style scoped>
.section-collapse-head {
  width: 100%;
  display: flex;
  align-items: center;
  justify-content: space-between;
  background: transparent;
  border: 0;
  color: inherit;
  padding: 0;
  cursor: pointer;
}
.cross-source-body {
  display: flex;
  flex-direction: column;
  gap: 12px;
  margin-top: 12px;
}
.cross-source-plugins {
  display: flex;
  flex-direction: column;
  gap: 8px;
  padding-top: 10px;
  border-top: 1px solid var(--vessel-border);
}
.cross-source-subhead {
  display: flex;
  flex-direction: column;
  gap: 2px;
  font-size: 13px;
}
.cross-source-plugin-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 8px 10px;
  border-radius: 10px;
  background: color-mix(in srgb, var(--vessel-bg-elevated) 65%, transparent);
}
.cross-source-plugin-meta {
  display: flex;
  flex-direction: column;
  min-width: 0;
  font-size: 13px;
}
.cross-source-plugin-controls {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-shrink: 0;
}
.v-select-sm {
  min-width: 170px;
  padding: 5px 8px;
  font-size: 12px;
}
</style>
