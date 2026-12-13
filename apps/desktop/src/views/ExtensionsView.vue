<script setup lang="ts">
import { computed, onMounted, ref, shallowRef } from 'vue'
import {
  Activity,
  ArrowLeft,
  Check,
  ChevronRight,
  Download,
  ExternalLink,
  Globe,
  Home,
  Loader2,
  Package,
  RefreshCw,
  Settings2,
  ShieldCheck,
  Sparkles,
  Trash2,
  X,
} from 'lucide-vue-next'
import { isTauriRuntime, vesselApi } from '@/api/vessel'
import PluginSettingsDrawer from '@/components/extensions/PluginSettingsDrawer.vue'
import ShortcodeStoreModal from '@/components/extensions/ShortcodeStoreModal.vue'
import { useHomeCache } from '@/composables/useHomeCache'
import { useI18n } from '@/composables/useI18n'
import { useUiPreferences } from '@/composables/useUiPreferences'
import { pushToast } from '@/composables/useVesselEvents'
import { isNonCatalogPlugin, isSubtitleOnlyPlugin } from '@/utils/liveTv'
import type { PluginListEntry, PluginManifest, PluginUpdateInfo, ResolvedSource } from '@/types/vessel'

defineOptions({ name: 'ExtensionsView' })

const showShortcodeStore = shallowRef(false)
const activeGroupName = shallowRef<string | null>(null)
const activePluginId = shallowRef<string | null>(null)
const activeGroup = computed(() =>
  activeGroupName.value ? groupedPlugins.value.find((g) => g.name === activeGroupName.value) ?? null : null,
)
const activePluginEntry = computed(() =>
  activePluginId.value ? plugins.value.find((p) => p.manifest.id === activePluginId.value) ?? null : null,
)

function openStoreSource(code: string): void {
  sourceInput.value = code
  void inspectSource()
}

const { t } = useI18n()
const { uiPreferences, savePreferences } = useUiPreferences()
const { invalidateHomeCache } = useHomeCache()

const sourceInput = shallowRef('')
const resolving = shallowRef(false)
const resolvedPreview = ref<ResolvedSource | null>(null)
const repoFilter = shallowRef('')
const installedFilter = shallowRef('')
const installingTarget = shallowRef('')
const batchInstalling = shallowRef(false)
const batchProgress = shallowRef('')
const plugins = ref<PluginListEntry[]>([])
const loadingPlugins = shallowRef(isTauriRuntime())
const expandedGroups = ref<Record<string, boolean>>({})
const activeSettingsManifest = ref<PluginManifest | null>(null)
const checkingHealth = shallowRef(false)
const healthMap = ref<Record<string, { ok: boolean; latencyMs: number; sectionCount: number; error?: string | null }>>({})

async function runHealthCheck(): Promise<void> {
  if (!isTauriRuntime() || checkingHealth.value || !plugins.value.length) return
  checkingHealth.value = true
  try {
    const list = await vesselApi.checkPluginsHealth()
    const next: typeof healthMap.value = {}
    for (const item of list) {
      next[item.pluginId] = item
    }
    healthMap.value = next
    const okCount = list.filter((i) => i.ok).length
    pushToast('info', `Health check complete: ${okCount}/${list.length} active plugins healthy`)
  } catch (err) {
    pushToast('error', String(err))
  } finally {
    checkingHealth.value = false
  }
}
const confirmUninstallId = shallowRef<string>('')
const confirmRemoveGroup = shallowRef<string>('')
const failedImageUrls = ref<Record<string, boolean>>({})
const updateMap = ref<Record<string, PluginUpdateInfo>>({})
const checkingUpdates = shallowRef(false)
const updatingId = shallowRef('')
const updatingAll = shallowRef(false)
const disabledStreamAddons = ref<string[]>([])

const availableUpdates = computed(() =>
  Object.values(updateMap.value).filter((item) => item.updateAvailable),
)

function markImageFailed(url?: string): void {
  if (!url) return
  failedImageUrls.value = { ...failedImageUrls.value, [url]: true }
}

function canShowImage(url?: string): url is string {
  return Boolean(url && !failedImageUrls.value[url])
}

const installedPluginIds = computed(() => new Set(plugins.value.map((p) => p.manifest.id)))

const selectedHomeSet = computed<Set<string>>(() => {
  const sel = uiPreferences.value.home.selectedPlugins
  if (sel) return new Set(sel)
  return new Set(plugins.value.filter((p) => p.enabled).slice(0, 5).map((p) => p.manifest.id))
})

function resolveGroupName(entry: PluginListEntry): string {
  if (entry.sourceType === 'builtin') return 'Built-in'
  if (entry.repoId?.trim()) return entry.repoId.trim()
  // Backwards-compatible grouping for plugins installed before repoId persistence
  const domains = entry.allowedDomains ?? []
  if (
    domains.includes('raw.githubusercontent.com') &&
    (entry.manifest.author === 'falsisdev' ||
      entry.manifest.author === 'metemel' ||
      entry.manifest.id.startsWith('anthology') ||
      entry.manifest.id === 'm3u.anthology.addon')
  ) {
    return 'Anthology'
  }
  if (entry.manifest.id.startsWith('community.anthology')) {
    return 'Anthology'
  }
  if (entry.sourceType === 'dev_dir') {
    return 'Local Dev Plugins'
  }
  return 'Standalone Plugins'
}

interface PluginGroup {
  name: string
  items: PluginListEntry[]
  enabledCount: number
  homeCount: number
  iconUrl?: string
}

function resolveGroupIcon(items: PluginListEntry[]): string | undefined {
  const brandMatch = items.find((item) => {
    const icon = item.manifest.icon?.trim()
    return icon && (icon.includes('logo_1_transparent') || item.manifest.id === 'community.anthology.plus')
  })
  if (brandMatch?.manifest.icon) return brandMatch.manifest.icon.trim()

  const counts = new Map<string, number>()
  for (const item of items) {
    const icon = item.manifest.icon?.trim()
    if (!icon) continue
    counts.set(icon, (counts.get(icon) ?? 0) + 1)
  }
  let bestUrl: string | undefined
  let bestCount = 0
  for (const [url, count] of counts.entries()) {
    if (count > bestCount) {
      bestUrl = url
      bestCount = count
    }
  }
  return bestUrl
}

const groupedPlugins = computed<PluginGroup[]>(() => {
  const q = installedFilter.value.trim().toLowerCase()
  const buckets = new Map<string, PluginListEntry[]>()
  for (const entry of plugins.value) {
    const groupName = resolveGroupName(entry)
    if (
      q &&
      !entry.manifest.name.toLowerCase().includes(q) &&
      !entry.manifest.id.toLowerCase().includes(q) &&
      !groupName.toLowerCase().includes(q)
    ) {
      continue
    }
    const arr = buckets.get(groupName)
    if (arr) arr.push(entry)
    else buckets.set(groupName, [entry])
  }

  const out: PluginGroup[] = []
  for (const [name, items] of buckets.entries()) {
    out.push({
      name,
      items,
      enabledCount: items.filter((i) => i.enabled).length,
      homeCount: items.filter((i) => i.enabled && selectedHomeSet.value.has(i.manifest.id)).length,
      iconUrl: resolveGroupIcon(items),
    })
  }
  return out
})

const filteredRepoPlugins = computed(() => {
  if (resolvedPreview.value?.kind !== 'repository') return []
  const q = repoFilter.value.trim().toLowerCase()
  const list = resolvedPreview.value.repo.plugins
  if (!q) return list
  return list.filter(
    (p) =>
      p.name.toLowerCase().includes(q) ||
      p.id.toLowerCase().includes(q) ||
      (p.description ?? '').toLowerCase().includes(q),
  )
})

function isBuiltinGroup(group: PluginGroup): boolean {
  return group.items.some((item) => item.sourceType === 'builtin')
}

function isGroupExpanded(group: PluginGroup): boolean {
  if (installedFilter.value.trim().length > 0) return true
  if (Object.prototype.hasOwnProperty.call(expandedGroups.value, group.name)) {
    return expandedGroups.value[group.name]
  }
  // Start multi-plugin repositories collapsed under their single clean Plugin Repo header
  return group.items.length === 1
}

function toggleGroupExpanded(groupName: string, current: boolean): void {
  expandedGroups.value = { ...expandedGroups.value, [groupName]: !current }
}

async function saveHomeSelection(ids: string[]): Promise<void> {
  uiPreferences.value.home.selectedPlugins = Array.from(new Set(ids))
  invalidateHomeCache()
  await savePreferences(uiPreferences.value)
}

async function togglePluginHome(pluginId: string): Promise<void> {
  const next = new Set(selectedHomeSet.value)
  if (next.has(pluginId)) next.delete(pluginId)
  else next.add(pluginId)
  await saveHomeSelection(Array.from(next))
}

async function toggleGroupHome(group: PluginGroup, showAll: boolean): Promise<void> {
  const next = new Set(selectedHomeSet.value)
  for (const entry of group.items) {
    if (showAll && entry.enabled) next.add(entry.manifest.id)
    else next.delete(entry.manifest.id)
  }
  await saveHomeSelection(Array.from(next))
  pushToast('info', showAll ? `Pinned ${group.name} to Home` : `Cleared ${group.name} from Home`)
}

async function setGroupEnabled(group: PluginGroup, enabled: boolean): Promise<void> {
  for (const entry of group.items) {
    if (entry.enabled !== enabled) {
      await vesselApi.setPluginEnabled(entry.manifest.id, enabled)
    }
  }
  invalidateHomeCache()
  await refreshPlugins()
  pushToast('info', `${enabled ? 'Enabled' : 'Disabled'} all plugins in ${group.name}`)
}

async function removeGroup(group: PluginGroup): Promise<void> {
  if (confirmRemoveGroup.value !== group.name) {
    confirmRemoveGroup.value = group.name
    setTimeout(() => {
      if (confirmRemoveGroup.value === group.name) confirmRemoveGroup.value = ''
    }, 3000)
    return
  }
  confirmRemoveGroup.value = ''
  const nextHome = new Set(selectedHomeSet.value)
  for (const entry of group.items) {
    nextHome.delete(entry.manifest.id)
    await vesselApi.uninstallPlugin(entry.manifest.id)
  }
  if (uiPreferences.value.home.selectedPlugins) {
    await saveHomeSelection(Array.from(nextHome))
  } else {
    invalidateHomeCache()
  }
  await refreshPlugins()
  pushToast('info', `Removed '${group.name}'`)
}

async function refreshPlugins(): Promise<void> {
  if (!isTauriRuntime()) {
    loadingPlugins.value = false
    return
  }
  loadingPlugins.value = true
  try {
    const [list, debridOv] = await Promise.all([
      vesselApi.listPlugins(),
      vesselApi.getDebridOverview().catch(() => null),
    ])
    plugins.value = list
    if (debridOv) {
      disabledStreamAddons.value = debridOv.disabledStreamAddons
    }
  } catch (err) {
    pushToast('error', String(err))
  } finally {
    loadingPlugins.value = false
  }
}

async function toggleAutoStreamAddon(pluginId: string): Promise<void> {
  const currentlyEnabled = !disabledStreamAddons.value.includes(pluginId)
  try {
    await vesselApi.setStreamAddonAutoEnabled(pluginId, !currentlyEnabled)
    if (currentlyEnabled) {
      disabledStreamAddons.value = [...disabledStreamAddons.value, pluginId]
    } else {
      disabledStreamAddons.value = disabledStreamAddons.value.filter((x) => x !== pluginId)
    }
  } catch (err) {
    pushToast('error', String(err))
  }
}

async function inspectSource(): Promise<void> {
  const raw = sourceInput.value.trim()
  if (!raw) return
  resolving.value = true
  repoFilter.value = ''
  try {
    resolvedPreview.value = await vesselApi.resolveSource(raw)
  } catch (err) {
    pushToast('error', String(err))
  } finally {
    resolving.value = false
  }
}

async function installSourceTarget(target: string, keepPreview = false, repoName?: string): Promise<void> {
  installingTarget.value = target
  try {
    const res = await vesselApi.installSource(target, repoName)
    if (!keepPreview) {
      resolvedPreview.value = null
      sourceInput.value = ''
    }
    const nextHome = new Set(selectedHomeSet.value)
    nextHome.add(res.pluginId)
    await saveHomeSelection(Array.from(nextHome))
    await refreshPlugins()
    pushToast('info', `Installed ${res.pluginId} (${res.badge})`)
  } catch (err) {
    pushToast('error', String(err))
  } finally {
    installingTarget.value = ''
  }
}

async function installAllRepoPlugins(): Promise<void> {
  if (resolvedPreview.value?.kind !== 'repository' || batchInstalling.value) return
  const repoName = resolvedPreview.value.repo.name
  const targets = filteredRepoPlugins.value.filter(
    (rp) => (rp.downloadUrl || rp.sourcePath) && !(rp.description ?? '').startsWith('[Disabled in repo]'),
  )
  if (!targets.length) return
  batchInstalling.value = true
  let okCount = 0
  let failCount = 0
  const starterHome: string[] = []

  for (let i = 0; i < targets.length; i++) {
    const rp = targets[i]
    const target = (rp.downloadUrl ?? rp.sourcePath)!
    installingTarget.value = target
    batchProgress.value = `${i + 1}/${targets.length}`
    try {
      const res = await vesselApi.installSource(target, repoName)
      okCount += 1
      if (starterHome.length < 5) {
        starterHome.push(res.pluginId)
      }
    } catch {
      failCount += 1
    }
  }
  installingTarget.value = ''
  batchProgress.value = ''
  batchInstalling.value = false

  const existingSel = uiPreferences.value.home.selectedPlugins
  if (!existingSel || existingSel.length === 0) {
    await saveHomeSelection(starterHome)
  } else {
    invalidateHomeCache()
  }
  await refreshPlugins()
  pushToast(
    failCount > 0 ? 'warn' : 'info',
    `Installed ${okCount} provider(s) under ${repoName}${failCount > 0 ? ` (${failCount} failed/blocked)` : ''}.`,
  )
}

async function toggleEnabled(entry: PluginListEntry): Promise<void> {
  try {
    await vesselApi.setPluginEnabled(entry.manifest.id, !entry.enabled)
    invalidateHomeCache()
    await refreshPlugins()
  } catch (err) {
    pushToast('error', String(err))
  }
}

async function removePlugin(pluginId: string): Promise<void> {
  if (confirmUninstallId.value !== pluginId) {
    confirmUninstallId.value = pluginId
    setTimeout(() => {
      if (confirmUninstallId.value === pluginId) confirmUninstallId.value = ''
    }, 3000)
    return
  }
  confirmUninstallId.value = ''
  try {
    await vesselApi.uninstallPlugin(pluginId)
    if (activeSettingsManifest.value?.id === pluginId) {
      activeSettingsManifest.value = null
    }
    const nextHome = new Set(selectedHomeSet.value)
    nextHome.delete(pluginId)
    if (uiPreferences.value.home.selectedPlugins) {
      await saveHomeSelection(Array.from(nextHome))
    } else {
      invalidateHomeCache()
    }
    await refreshPlugins()
  } catch (err) {
    pushToast('error', String(err))
  }
}

async function checkUpdates(silent = false): Promise<void> {
  if (!isTauriRuntime() || checkingUpdates.value || !plugins.value.length) return
  checkingUpdates.value = true
  try {
    const list = await vesselApi.checkPluginUpdates()
    const next: Record<string, PluginUpdateInfo> = {}
    for (const item of list) {
      next[item.pluginId] = item
    }
    updateMap.value = next
    if (!silent) {
      const count = list.filter((i) => i.updateAvailable).length
      pushToast(
        'info',
        count > 0
          ? t('extensions.updates_found', { count })
          : t('extensions.up_to_date'),
      )
    }
  } catch (err) {
    if (!silent) pushToast('error', String(err))
  } finally {
    checkingUpdates.value = false
  }
}

async function updateSinglePlugin(entry: PluginListEntry): Promise<void> {
  if (updatingId.value || updatingAll.value) return
  updatingId.value = entry.manifest.id
  try {
    const res = await vesselApi.updatePlugin(entry.manifest.id)
    invalidateHomeCache()
    await refreshPlugins()
    const nextMap = { ...updateMap.value }
    delete nextMap[entry.manifest.id]
    updateMap.value = nextMap
    pushToast(
      'info',
      t('extensions.updated_msg', { name: entry.manifest.name, version: res.version }),
    )
  } catch (err) {
    pushToast('error', String(err))
  } finally {
    updatingId.value = ''
  }
}

async function updateAllOutdated(): Promise<void> {
  if (updatingAll.value || !availableUpdates.value.length) return
  updatingAll.value = true
  try {
    const res = await vesselApi.updateAllPlugins()
    invalidateHomeCache()
    await refreshPlugins()
    await checkUpdates(true)
    if (res.updated.length > 0) {
      pushToast('info', t('extensions.batch_updated_msg', { count: res.updated.length }))
    }
    if (res.failed.length > 0) {
      pushToast('warn', `${res.failed.length} plugin(s) failed to update`)
    }
  } catch (err) {
    pushToast('error', String(err))
  } finally {
    updatingAll.value = false
  }
}

onMounted(() => {
  void refreshPlugins().then(() => checkUpdates(true))
})
</script>

<template>
  <section class="extensions-view v-page-container">
    <header class="v-page-header">
      <div>
        <h1 class="v-page-title">{{ t('extensions.title') }}</h1>
        <p class="v-muted header-sub">
          Installed repositories and plugins. Click a plugin bundle to expand or manage individual providers.
        </p>
      </div>
      <div class="header-actions">
        <button
          v-if="availableUpdates.length > 0"
          class="v-btn v-btn-primary"
          :disabled="updatingAll || checkingUpdates"
          @click="updateAllOutdated"
        >
          <Loader2 v-if="updatingAll" :size="15" class="spin" />
          <Download v-else :size="15" />
          {{ t('extensions.update_all', { count: availableUpdates.length }) }}
        </button>
        <button
          class="v-btn"
          :disabled="checkingUpdates || !plugins.length"
          @click="checkUpdates(false)"
        >
          <Loader2 v-if="checkingUpdates" :size="15" class="spin" />
          <RefreshCw v-else :size="15" />
          {{ checkingUpdates ? t('extensions.checking_updates') : t('extensions.check_updates') }}
        </button>
        <button type="button" class="v-btn v-btn-primary" @click="showShortcodeStore = true">
          <Sparkles :size="15" /> {{ t('v066.shortcode_store') }}
        </button>
        <button class="v-btn" @click="refreshPlugins">
          <RefreshCw :size="15" /> {{ t('common.refresh') }}
        </button>
      </div>
    </header>

    <ShortcodeStoreModal
      v-if="showShortcodeStore"
      @close="showShortcodeStore = false"
      @open-source="openStoreSource"
    />

    <form class="source-bar" @submit.prevent="inspectSource">
      <input
        v-model="sourceInput"
        name="pluginSource"
        autocomplete="off"
        spellcheck="false"
        aria-label="Plugin or repository source"
        class="v-input"
        placeholder="gh:falsisdev/anthology, stremio://..., https://.../manifest.json, or local folder path"
      />
      <button type="submit" class="v-btn v-btn-primary" :disabled="resolving">
        <Loader2 v-if="resolving" :size="15" class="spin" aria-hidden="true" />
        <span>{{ resolving ? t('common.loading') : t('extensions.resolve') }}</span>
      </button>
    </form>

    <div v-if="resolving" class="v-card preview-loading-card">
      <Loader2 :size="18" class="spin accent-icon" aria-hidden="true" />
      <span>{{ t('common.loading') }}</span>
    </div>

    <div v-else-if="resolvedPreview" class="v-card preview-card">
      <div class="preview-head">
        <div class="preview-title-wrap">
          <img
            v-if="
              resolvedPreview.kind === 'repository' && canShowImage(resolvedPreview.repo.iconUrl)
            "
            :src="resolvedPreview.repo.iconUrl"
            alt=""
            class="preview-repo-logo"
            @error="markImageFailed(resolvedPreview.repo.iconUrl)"
          />
          <img
            v-else-if="
              resolvedPreview.kind === 'package' && canShowImage(resolvedPreview.manifest.icon)
            "
            :src="resolvedPreview.manifest.icon"
            alt=""
            class="preview-repo-logo"
            @error="markImageFailed(resolvedPreview.manifest.icon)"
          />
          <strong>
            {{
              resolvedPreview.kind === 'repository'
                ? `${resolvedPreview.repo.name} (${resolvedPreview.repo.plugins.length})`
                : resolvedPreview.manifest.name
            }}
          </strong>
        </div>
        <div class="preview-head-actions">
          <span
            class="v-badge"
            :class="resolvedPreview.badge === 'official' ? 'v-badge-success' : 'v-badge-accent'"
          >
            <ShieldCheck :size="12" />
            {{ resolvedPreview.badge === 'official' ? t('extensions.official') : t('extensions.community') }}
          </span>
          <button
            type="button"
            class="v-btn v-btn-icon"
            aria-label="Close preview"
            @click="resolvedPreview = null"
          >
            <X :size="14" />
          </button>
        </div>
      </div>

      <template v-if="resolvedPreview.kind === 'package'">
        <p class="v-muted preview-meta">
          v{{ resolvedPreview.manifest.version }} · SHA-256:
          <code>{{ resolvedPreview.sha256.slice(0, 12) }}...</code>
        </p>
        <button
          class="v-btn v-btn-primary"
          :disabled="installingTarget !== ''"
          @click="installSourceTarget(sourceInput.trim(), false)"
        >
          <Download :size="15" /> {{ t('extensions.install_now') }}
        </button>
      </template>

      <template v-else>
        <div class="repo-toolbar">
          <input
            v-model="repoFilter"
            type="search"
            class="v-input repo-filter-input"
            :placeholder="t('extensions.filter_repo')"
          />
          <button
            type="button"
            class="v-btn v-btn-primary"
            :disabled="batchInstalling || !filteredRepoPlugins.length"
            @click="installAllRepoPlugins"
          >
            <Download :size="14" />
            {{ batchInstalling ? `${t('common.loading')} (${batchProgress})` : t('extensions.install_all') }}
          </button>
        </div>

        <div class="repo-list">
          <div
            v-for="rp in filteredRepoPlugins"
            :key="rp.id"
            class="repo-plugin-row"
          >
            <div class="repo-plugin-info">
              <div class="repo-plugin-title">
                <strong>{{ rp.name }}</strong>
                <span class="v-muted">v{{ rp.version }}</span>
                <span v-if="installedPluginIds.has(rp.id)" class="v-badge v-badge-success">
                  <Check :size="11" /> {{ t('extensions.installed_badge') }}
                </span>
              </div>
              <p v-if="rp.description" class="v-muted repo-plugin-desc">{{ rp.description }}</p>
            </div>
            <button
              v-if="rp.downloadUrl || rp.sourcePath"
              class="v-btn v-btn-primary v-btn-sm"
              :disabled="installingTarget === (rp.downloadUrl ?? rp.sourcePath) || batchInstalling"
              @click="
                installSourceTarget(
                  (rp.downloadUrl ?? rp.sourcePath)!,
                  true,
                  resolvedPreview.kind === 'repository' ? resolvedPreview.repo.name : undefined,
                )
              "
            >
              {{
                installingTarget === (rp.downloadUrl ?? rp.sourcePath)
                  ? t('common.loading')
                  : updateMap[rp.id]?.updateAvailable
                    ? t('common.update')
                    : installedPluginIds.has(rp.id)
                      ? t('common.reinstall')
                      : t('common.install')
              }}
            </button>
          </div>
        </div>
      </template>
    </div>

    <PluginSettingsDrawer
      v-if="activeSettingsManifest"
      :manifest="activeSettingsManifest"
      @close="activeSettingsManifest = null"
    />

    <div v-if="loadingPlugins && !plugins.length" class="v-card preview-loading-card">
      <Loader2 :size="18" class="spin accent-icon" />
      <span>{{ t('common.loading') }}</span>
    </div>

    <div v-else-if="!plugins.length" class="v-card v-muted">{{ t('common.empty') }}</div>

    <template v-else>
      <div class="installed-toolbar">
        <input
          v-model="installedFilter"
          type="search"
          class="v-input"
          :placeholder="t('extensions.filter_installed')"
        />
        <button
          type="button"
          class="v-btn v-btn-sm"
          :disabled="checkingHealth || !plugins.length"
          @click="runHealthCheck"
        >
          <Activity :size="13" :class="{ spin: checkingHealth }" />
          {{ checkingHealth ? t('common.loading') : 'Health Check' }}
        </button>
        <span class="v-badge v-badge-accent">
          <Home :size="12" /> {{ selectedHomeSet.size }} on Home
        </span>
      </div>

      <!-- Level 3: Single Plugin Full Detail & Settings Page -->
      <div v-if="activePluginEntry" class="v-card repo-group-card plugin-detail-page">
        <div class="repo-group-head plugin-detail-head">
          <div class="repo-group-title" style="min-width: 0; flex: 1;">
            <button type="button" class="v-btn v-btn-sm" @click="activePluginId = null">
              <ArrowLeft :size="14" /> {{ t('v066.back') }}
            </button>
            <img
              v-if="canShowImage(activePluginEntry.manifest.icon)"
              :src="activePluginEntry.manifest.icon"
              alt=""
              class="group-logo-img"
              style="width: 38px; height: 38px; border-radius: 9px;"
              @error="markImageFailed(activePluginEntry.manifest.icon)"
            />
            <div class="group-title-text" style="min-width: 0; flex: 1;">
              <strong class="ext-truncate-name" :title="activePluginEntry.manifest.name">{{ activePluginEntry.manifest.name }}</strong>
              <span class="v-muted group-meta">
                v{{ activePluginEntry.manifest.version }} · {{ activePluginEntry.enabled ? t('common.enabled') : t('common.disabled') }}
              </span>
            </div>
          </div>
        </div>
        <div style="padding: 1rem; display: flex; flex-direction: column; gap: 0.85rem;">
          <p v-if="activePluginEntry.manifest.description" class="v-muted" style="margin: 0;">
            {{ activePluginEntry.manifest.description }}
          </p>
          <div v-if="activePluginEntry.allowedDomains.length" style="display: flex; flex-wrap: wrap; gap: 0.35rem;">
            <span v-for="dom in activePluginEntry.allowedDomains" :key="dom" class="v-badge">
              <Globe :size="11" /> {{ dom }}
            </span>
          </div>
          <div style="display: flex; flex-wrap: wrap; gap: 0.5rem;">
            <button
              v-if="activePluginEntry.sourceType !== 'builtin' && !isNonCatalogPlugin(activePluginEntry)"
              type="button"
              class="v-btn v-btn-sm"
              :class="{ 'v-btn-primary': selectedHomeSet.has(activePluginEntry.manifest.id) }"
              @click="togglePluginHome(activePluginEntry.manifest.id)"
            >
              <Home :size="13" /> {{ selectedHomeSet.has(activePluginEntry.manifest.id) ? t('extensions.clear_home') : t('extensions.pin_home') }}
            </button>
            <button
              v-if="activePluginEntry.manifest.settingsSchema.length"
              type="button"
              class="v-btn v-btn-sm"
              @click="activeSettingsManifest = activePluginEntry.manifest"
            >
              <Settings2 :size="13" /> {{ t('extensions.settings') }}
            </button>
            <button
              v-if="activePluginEntry.sourceType !== 'builtin'"
              type="button"
              class="v-btn v-btn-sm"
              :disabled="updatingId === activePluginEntry.manifest.id"
              @click="updateSinglePlugin(activePluginEntry)"
            >
              <RefreshCw :size="13" :class="{ spin: updatingId === activePluginEntry.manifest.id }" /> {{ t('common.update') }}
            </button>
            <button type="button" class="v-btn v-btn-sm" @click="toggleEnabled(activePluginEntry)">
              {{ activePluginEntry.enabled ? t('common.disable') : t('common.enable') }}
            </button>
            <button
              v-if="activePluginEntry.sourceType !== 'builtin'"
              type="button"
              class="v-btn v-btn-sm v-btn-danger"
              @click="removePlugin(activePluginEntry.manifest.id); activePluginId = null"
            >
              <Trash2 :size="13" /> {{ t('common.uninstall') }}
            </button>
          </div>
        </div>
      </div>

      <!-- Level 2: Repository Group Plugins Page (clean rows: name + switch + chevron, click opens Level 3) -->
      <div v-else-if="activeGroup" class="v-card repo-group-card plugin-detail-page">
        <div class="repo-group-head plugin-detail-head">
          <div class="repo-group-title" style="min-width: 0; flex: 1;">
            <button type="button" class="v-btn v-btn-sm" @click="activeGroupName = null">
              <ArrowLeft :size="14" /> Geri
            </button>
            <span class="group-icon-box" :class="{ 'has-logo': canShowImage(activeGroup.iconUrl) }">
              <img
                v-if="canShowImage(activeGroup.iconUrl)"
                :src="activeGroup.iconUrl"
                alt=""
                loading="lazy"
                decoding="async"
                class="group-logo-img"
                @error="markImageFailed(activeGroup.iconUrl)"
              />
              <Package v-else :size="17" class="group-icon" />
            </span>
            <div class="group-title-text" style="min-width: 0; flex: 1;">
              <strong class="ext-truncate-name" :title="activeGroup.name">{{ activeGroup.name }}</strong>
              <span class="v-muted group-meta">
                {{ activeGroup.enabledCount }} / {{ activeGroup.items.length }} active · {{ activeGroup.homeCount }} on Home
              </span>
            </div>
          </div>

          <div class="repo-group-actions" style="flex-shrink: 0;">
            <button
              v-if="!isBuiltinGroup(activeGroup) && activeGroup.items.some((i) => !isNonCatalogPlugin(i))"
              type="button"
              class="v-btn v-btn-sm"
              @click="toggleGroupHome(activeGroup, activeGroup.homeCount === 0)"
            >
              <Home :size="13" />
              {{ activeGroup.homeCount === 0 ? t('extensions.pin_home') : t('extensions.clear_home') }}
            </button>
            <button
              type="button"
              class="v-btn v-btn-sm"
              @click="setGroupEnabled(activeGroup, activeGroup.enabledCount < activeGroup.items.length)"
            >
              {{ activeGroup.enabledCount < activeGroup.items.length ? t('extensions.enable_all') : t('extensions.disable_all') }}
            </button>
            <button
              v-if="!isBuiltinGroup(activeGroup)"
              type="button"
              class="v-btn v-btn-sm v-btn-danger"
              @click="removeGroup(activeGroup); activeGroupName = null"
            >
              <Trash2 :size="13" />
              {{ confirmRemoveGroup === activeGroup.name ? t('common.confirm') : t('common.remove') }}
            </button>
          </div>
        </div>

        <div class="plugin-sublist">
          <div
            v-for="entry in activeGroup.items"
            :key="entry.manifest.id"
            class="plugin-subrow repo-group-nav-card"
            role="button"
            tabindex="0"
            @click="activePluginId = entry.manifest.id"
            @keydown.enter="activePluginId = entry.manifest.id"
          >
            <div class="plugin-info" style="min-width: 0; flex: 1;">
              <div class="plugin-head" style="min-width: 0; flex-wrap: nowrap;">
                <img
                  v-if="canShowImage(entry.manifest.icon)"
                  :src="entry.manifest.icon"
                  alt=""
                  loading="lazy"
                  decoding="async"
                  class="plugin-mini-logo"
                  @error="markImageFailed(entry.manifest.icon)"
                />
                <strong class="ext-truncate-name" :title="entry.manifest.name">{{ entry.manifest.name }}</strong>
                <span class="sub-ver v-muted" style="flex-shrink: 0;">v{{ entry.manifest.version }}</span>
                <span
                  class="status-dot"
                  :class="{ active: entry.enabled }"
                  :title="entry.enabled ? t('common.enabled') : t('common.disabled')"
                />
              </div>
            </div>
            <div class="plugin-actions" style="flex-shrink: 0; display: flex; align-items: center; gap: 0.5rem;" @click.stop>
              <label class="v-switch">
                <input
                  :checked="entry.enabled"
                  type="checkbox"
                  class="v-switch-input"
                  @change="toggleEnabled(entry)"
                />
                <span class="v-switch-track" aria-hidden="true" />
              </label>
              <ChevronRight :size="16" class="v-muted" @click="activePluginId = entry.manifest.id" />
            </div>
          </div>
        </div>
      </div>

      <!-- Legacy row block removed -->
      <div v-if="false">
        <div>
          <div v-for="entry in activeGroup?.items || []" :key="`unused-${entry.manifest.id}`">
            <div>
              <div>
                <span
                  v-if="entry.allowedDomains.length"
                  class="domain-chip v-muted"
                  :title="entry.allowedDomains.join(', ')"
                >
                  <Globe :size="11" /> {{ entry.allowedDomains.length }} domain(s)
                </span>
                <span
                  v-if="healthMap[entry.manifest.id]"
                  class="domain-chip"
                  :style="{
                    color: healthMap[entry.manifest.id]!.ok ? 'var(--vessel-success, #a6e3a1)' : 'var(--vessel-danger, #f38ba8)',
                  }"
                  :title="healthMap[entry.manifest.id]!.error || `${healthMap[entry.manifest.id]!.sectionCount} sections`"
                >
                    <Activity :size="11" />
                    {{
                      healthMap[entry.manifest.id]!.ok
                        ? `${healthMap[entry.manifest.id]!.latencyMs}ms`
                        : 'ERR'
                    }}
                  </span>
                </div>
                <p v-if="entry.manifest.description" class="v-muted plugin-desc">
                  {{ entry.manifest.description }}
                </p>
              </div>

              <div class="plugin-actions">
                <label
                  v-if="!isNonCatalogPlugin(entry)"
                  class="v-switch"
                  :title="`Show ${entry.manifest.name} on Home screen`"
                >
                  <input
                    type="checkbox"
                    class="v-switch-input"
                    :checked="selectedHomeSet.has(entry.manifest.id)"
                    :disabled="!entry.enabled"
                    @change="togglePluginHome(entry.manifest.id)"
                  />
                  <span class="v-switch-track" />
                  <span class="home-toggle-label">Home</span>
                </label>

                <label
                  v-if="entry.manifest.capabilities.includes('stream')"
                  class="v-switch"
                  :title="t('debrid.auto_stream_addon')"
                >
                  <input
                    type="checkbox"
                    class="v-switch-input"
                    :checked="!disabledStreamAddons.includes(entry.manifest.id)"
                    :disabled="!entry.enabled"
                    @change="toggleAutoStreamAddon(entry.manifest.id)"
                  />
                  <span class="v-switch-track" />
                  <span class="home-toggle-label">{{ t('debrid.auto_stream_addon') }}</span>
                </label>

                <button
                  v-if="entry.manifest.configureUrl"
                  type="button"
                  class="v-btn v-btn-sm"
                  @click="vesselApi.openExternalUrl(entry.manifest.configureUrl)"
                >
                  <ExternalLink :size="13" /> {{ t('debrid.configure_addon') }}
                </button>

                <span v-if="entry.sourceType === 'builtin'" class="domain-chip v-muted">
                  Built-in
                </span>
                <button
                  v-else-if="entry.sourceType === 'dev_dir'"
                  class="v-btn v-btn-sm"
                  @click="installSourceTarget(entry.localPath, false)"
                >
                  <RefreshCw :size="13" /> Reload
                </button>
                <button
                  v-else
                  type="button"
                  class="v-btn v-btn-sm"
                  :class="{ 'v-btn-primary': updateMap[entry.manifest.id]?.updateAvailable }"
                  :disabled="updatingId === entry.manifest.id || updatingAll"
                  :title="
                    updateMap[entry.manifest.id]?.updateAvailable
                      ? `${t('common.update')} → v${updateMap[entry.manifest.id]?.latestVersion}`
                      : t('common.update')
                  "
                  @click="updateSinglePlugin(entry)"
                >
                  <Loader2 v-if="updatingId === entry.manifest.id" :size="13" class="spin" />
                  <Download v-else-if="updateMap[entry.manifest.id]?.updateAvailable" :size="13" />
                  <RefreshCw v-else :size="13" />
                  <span v-if="updateMap[entry.manifest.id]?.updateAvailable">
                    {{ t('common.update') }} v{{ updateMap[entry.manifest.id]?.latestVersion }}
                  </span>
                </button>
                <button
                  v-if="entry.manifest.settingsSchema.length"
                  class="v-btn v-btn-sm"
                  @click="activeSettingsManifest = entry.manifest"
                >
                  <Settings2 :size="13" />
                </button>
                <button class="v-btn v-btn-sm" @click="toggleEnabled(entry)">
                  {{ entry.enabled ? t('common.disable') : t('common.enable') }}
                </button>
                <button
                  v-if="entry.sourceType !== 'builtin'"
                  type="button"
                  class="v-btn v-btn-icon v-btn-danger"
                  :title="confirmUninstallId === entry.manifest.id ? 'Confirm uninstall' : t('common.uninstall')"
                  @click="removePlugin(entry.manifest.id)"
                >
                  <Trash2 :size="13" aria-hidden="true" />
                </button>
              </div>
            </div>
          </div>
      </div>

      <div v-else-if="!activeGroup && !activePluginEntry" class="group-stack">
        <div
          v-for="group in groupedPlugins"
          :key="group.name"
          class="v-card repo-group-card repo-group-nav-card"
          role="button"
          tabindex="0"
          @click="activeGroupName = group.name"
          @keydown.enter="activeGroupName = group.name"
        >
          <div class="repo-group-head">
            <div class="repo-group-title" style="min-width: 0; flex: 1;">
              <span class="group-icon-box" :class="{ 'has-logo': canShowImage(group.iconUrl) }">
                <img
                  v-if="canShowImage(group.iconUrl)"
                  :src="group.iconUrl"
                  alt=""
                  loading="lazy"
                  decoding="async"
                  class="group-logo-img"
                  @error="markImageFailed(group.iconUrl)"
                />
                <Package v-else :size="17" class="group-icon" />
              </span>
              <div class="group-title-text" style="min-width: 0; flex: 1;">
                <strong class="ext-truncate-name" :title="group.name">{{ group.name }}</strong>
                <span class="v-muted group-meta">
                  {{ group.enabledCount }} / {{ group.items.length }} active · {{ group.homeCount }} on Home
                </span>
              </div>
            </div>
            <div class="repo-group-actions" style="flex-shrink: 0;">
              <ChevronRight :size="18" class="v-muted" />
            </div>
          </div>
        </div>
      </div>
    </template>
  </section>
</template>

<style scoped>
.ext-truncate-name {
  display: block;
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.plugin-subrow {
  gap: 0.75rem;
}

.plugin-actions {
  flex-shrink: 0 !important;
  flex-wrap: nowrap !important;
}

.repo-group-nav-card {
  cursor: pointer;
  transition: border-color 140ms ease, transform 140ms ease;
}

.repo-group-nav-card:hover {
  border-color: var(--vessel-accent);
  transform: translateY(-1px);
}
.extensions-view,
.group-stack {
  display: flex;
  flex-direction: column;
  gap: var(--vessel-gap);
}

.header-sub {
  margin: 0.25rem 0 0;
  font-size: 0.9rem;
}

.header-actions {
  display: flex;
  align-items: center;
  gap: 0.5rem;
  flex-wrap: wrap;
}

.source-bar,
.installed-toolbar {
  display: flex;
  gap: 0.65rem;
  align-items: center;
  flex-wrap: wrap;
}

.source-bar .v-input,
.installed-toolbar .v-input {
  flex: 1;
  min-width: 240px;
}

.preview-card {
  display: flex;
  flex-direction: column;
  gap: 0.75rem;
  border-color: var(--vessel-accent);
}

.preview-head {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 0.75rem;
  width: 100%;
}

.preview-title-wrap {
  display: flex;
  align-items: center;
  gap: 0.65rem;
  min-width: 0;
}

.preview-repo-logo {
  width: 34px;
  height: 34px;
  border-radius: 9px;
  object-fit: contain;
  background: var(--vessel-surface-input);
  border: 1px solid var(--vessel-border);
  padding: 2px;
  flex-shrink: 0;
}

.preview-head-actions {
  display: flex;
  align-items: center;
  gap: 0.5rem;
}

.preview-meta {
  margin: 0;
}

.repo-toolbar {
  display: flex;
  gap: 0.65rem;
  align-items: center;
  width: 100%;
}

.repo-filter-input {
  flex: 1;
}

.repo-list {
  display: flex;
  flex-direction: column;
  gap: 0.55rem;
  width: 100%;
  max-height: 360px;
  overflow-y: auto;
  padding-right: 0.25rem;
}

.repo-plugin-row {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 0.75rem;
  padding: 0.55rem 0.75rem;
  border-radius: 10px;
  background: rgba(255, 255, 255, 0.03);
  border: 1px solid rgba(255, 255, 255, 0.06);
}

.repo-plugin-info {
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 0.15rem;
}

.repo-plugin-title {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 0.45rem;
}

.repo-plugin-desc {
  margin: 0;
  font-size: 0.8rem;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.repo-group-card {
  display: flex;
  flex-direction: column;
  gap: 0.75rem;
}

.repo-group-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 1rem;
  flex-wrap: wrap;
  cursor: pointer;
  user-select: none;
}

.repo-group-title {
  display: flex;
  align-items: center;
  gap: 0.7rem;
}

.group-chevron {
  color: var(--vessel-text-muted);
}

.group-icon-box {
  width: 38px;
  height: 38px;
  border-radius: 10px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  background: rgba(203, 166, 247, 0.14);
  border: 1px solid rgba(203, 166, 247, 0.28);
  color: var(--vessel-accent);
  overflow: hidden;
  flex-shrink: 0;
}

.group-icon-box.has-logo {
  background: var(--vessel-surface-input);
  border-color: var(--vessel-border-strong);
  padding: 3px;
}

.group-logo-img {
  width: 100%;
  height: 100%;
  object-fit: contain;
  border-radius: 6px;
}

.plugin-mini-logo {
  width: 22px;
  height: 22px;
  border-radius: 6px;
  object-fit: contain;
  background: var(--vessel-surface-input);
  border: 1px solid var(--vessel-border);
  padding: 1px;
  flex-shrink: 0;
}

.group-title-text {
  display: flex;
  flex-direction: column;
  gap: 0.1rem;
}

.group-meta {
  font-size: 0.78rem;
  font-variant-numeric: tabular-nums;
}

.repo-group-actions {
  display: flex;
  align-items: center;
  gap: 0.45rem;
  flex-wrap: wrap;
}

.plugin-sublist {
  display: flex;
  flex-direction: column;
  gap: 0.45rem;
  margin-left: 1rem;
  padding-left: 1rem;
  border-left: 2px solid rgba(203, 166, 247, 0.22);
}

.plugin-subrow {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 0.9rem;
  flex-wrap: wrap;
  padding: 0.55rem 0.8rem;
  border-radius: 10px;
  background: var(--vessel-surface-input);
  border: 1px solid var(--vessel-border);
}

.plugin-info {
  display: flex;
  flex-direction: column;
  gap: 0.18rem;
  min-width: 0;
  flex: 1;
}

.plugin-head {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 0.5rem;
}

.sub-ver {
  font-size: 0.78rem;
}

.status-dot {
  width: 8px;
  height: 8px;
  border-radius: 999px;
  background: rgba(255, 255, 255, 0.2);
}

.status-dot.active {
  background: var(--vessel-success);
  box-shadow: 0 0 8px rgba(166, 227, 161, 0.55);
}

.domain-chip {
  display: inline-flex;
  align-items: center;
  gap: 0.25rem;
  font-size: 0.74rem;
}

.plugin-desc {
  margin: 0;
  font-size: 0.8rem;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.plugin-actions {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 0.45rem;
}

.home-toggle-label {
  font-size: 0.76rem;
  font-weight: 600;
  color: var(--vessel-text-muted);
}

.preview-loading-card {
  display: flex;
  align-items: center;
  gap: 0.65rem;
  font-weight: 600;
}

.accent-icon {
  color: var(--vessel-accent);
}

.spin {
  animation: extSpin 0.85s linear infinite;
}

@keyframes extSpin {
  to {
    transform: rotate(360deg);
  }
}
</style>
