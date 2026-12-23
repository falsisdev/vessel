<script setup lang="ts">
import { computed, onMounted, ref, shallowRef } from 'vue'
import { useRouter } from 'vue-router'
import {
  AlertCircle,
  Bell,
  CheckCheck,
  CheckCircle2,
  Download,
  Mail,
  MailOpen,
  SlidersHorizontal,
  Trash2,
} from 'lucide-vue-next'
import { isTauriRuntime, vesselApi } from '@/api/vessel'
import { useI18n } from '@/composables/useI18n'
import { useUiPreferences } from '@/composables/useUiPreferences'
import { pushToast } from '@/composables/useVesselEvents'
import type { AppNotification } from '@/types/vessel'

const emit = defineEmits<{
  (e: 'unread-change', count: number): void
}>()

const router = useRouter()
const { t } = useI18n()
const { uiPreferences, savePreferences } = useUiPreferences()

const items = ref<AppNotification[]>([])
const filter = shallowRef<'all' | 'unread' | 'downloads' | 'episodes' | 'system'>('all')
const showPrefs = shallowRef(false)
const confirmClear = shallowRef(false)
let clearTimer: number | null = null

const unreadCount = computed(() => items.value.filter((i) => !i.read).length)

const filtered = computed(() => {
  switch (filter.value) {
    case 'unread':
      return items.value.filter((i) => !i.read)
    case 'downloads':
      return items.value.filter((i) => i.kind === 'download_completed' || i.kind === 'download_failed')
    case 'episodes':
      return items.value.filter((i) => i.kind === 'new_episode')
    case 'system':
      return items.value.filter((i) => i.kind === 'plugin_update' || i.kind === 'app_update' || i.kind === 'system')
    default:
      return items.value
  }
})

function syncUnread(): void {
  emit('unread-change', unreadCount.value)
}

async function reload(): Promise<void> {
  if (!isTauriRuntime()) return
  try {
    items.value = await vesselApi.listNotifications()
    syncUnread()
  } catch (err) {
    pushToast('error', String(err))
  }
}

async function toggleRead(item: AppNotification): Promise<void> {
  const next = !item.read
  item.read = next
  syncUnread()
  try {
    await vesselApi.setNotificationRead(item.id, next)
  } catch (err) {
    item.read = !next
    syncUnread()
    pushToast('error', String(err))
  }
}

async function markAllRead(): Promise<void> {
  items.value = items.value.map((i) => ({ ...i, read: true }))
  syncUnread()
  try {
    await vesselApi.markAllNotificationsRead()
  } catch (err) {
    pushToast('error', String(err))
    await reload()
  }
}

async function removeOne(id: string): Promise<void> {
  items.value = items.value.filter((i) => i.id !== id)
  syncUnread()
  try {
    await vesselApi.deleteNotification(id)
  } catch (err) {
    pushToast('error', String(err))
    await reload()
  }
}

async function handleClearAll(): Promise<void> {
  if (!confirmClear.value) {
    confirmClear.value = true
    if (clearTimer !== null) window.clearTimeout(clearTimer)
    clearTimer = window.setTimeout(() => {
      confirmClear.value = false
    }, 3500)
    return
  }
  confirmClear.value = false
  items.value = []
  syncUnread()
  try {
    await vesselApi.clearNotifications()
  } catch (err) {
    pushToast('error', String(err))
    await reload()
  }
}

async function openItem(item: AppNotification): Promise<void> {
  if (!item.read) {
    await toggleRead(item)
  }
  if (item.pluginId && item.nativeId) {
    await router.push({ name: 'details', params: { pluginId: item.pluginId, nativeId: item.nativeId } })
  } else if (item.kind === 'download_completed' || item.kind === 'download_failed') {
    await router.push({ name: 'downloads' })
  }
}

async function persistPrefs(): Promise<void> {
  try {
    await savePreferences(uiPreferences.value)
  } catch (err) {
    pushToast('error', String(err))
  }
}

function formatAgo(ms: number): string {
  const diff = Math.max(0, Math.floor((Date.now() - ms) / 1000))
  if (diff < 60) return `${diff}s`
  if (diff < 3600) return `${Math.floor(diff / 60)}m`
  if (diff < 86400) return `${Math.floor(diff / 3600)}h`
  return `${Math.floor(diff / 86400)}d`
}

onMounted(() => {
  void reload()
})

defineExpose({ reload, unreadCount })
</script>

<template>
  <div class="v-card section-card notifications-center">
    <div class="notif-head-row">
      <div class="section-title-row" style="margin-bottom: 0">
        <Bell :size="18" class="section-icon" aria-hidden="true" />
        <h3>{{ t('notifications.title') }}</h3>
        <span class="notif-status-pill" :class="{ 'has-unread': unreadCount > 0 }">
          {{
            unreadCount > 0
              ? t('notifications.unread_count', { count: String(unreadCount) })
              : t('notifications.all_read')
          }}
        </span>
      </div>
      <div class="notif-actions">
        <button
          v-if="unreadCount > 0"
          type="button"
          class="v-btn v-btn-sm"
          @click="markAllRead"
        >
          <CheckCheck :size="14" aria-hidden="true" />
          {{ t('notifications.mark_all_read') }}
        </button>
        <button
          v-if="items.length"
          type="button"
          class="v-btn v-btn-sm"
          :class="{ 'is-danger': confirmClear }"
          @click="handleClearAll"
        >
          <Trash2 :size="14" aria-hidden="true" />
          {{ confirmClear ? t('notifications.clear_confirm') : t('notifications.clear_all') }}
        </button>
        <button
          type="button"
          class="v-btn v-btn-sm"
          :class="{ 'is-active': showPrefs }"
          :title="t('notifications.preferences')"
          @click="showPrefs = !showPrefs"
        >
          <SlidersHorizontal :size="14" aria-hidden="true" />
          {{ t('notifications.preferences') }}
        </button>
      </div>
    </div>

    <div v-if="showPrefs" class="notif-prefs-panel">
      <div class="v-setting-row">
        <div class="setting-copy">
          <strong>{{ t('settings.download_notifications') }}</strong>
          <span class="v-muted">{{ t('settings.download_notifications_desc') }}</span>
        </div>
        <label class="v-switch">
          <input
            v-model="uiPreferences.playback.downloadNotificationsEnabled"
            type="checkbox"
            class="v-switch-input"
            @change="persistPrefs"
          />
          <span class="v-switch-track" aria-hidden="true" />
        </label>
      </div>
      <div class="v-setting-row">
        <div class="setting-copy">
          <strong>{{ t('notifications.new_episode_pref') }}</strong>
          <span class="v-muted">{{ t('notifications.new_episode_pref_desc') }}</span>
        </div>
        <label class="v-switch">
          <input
            v-model="uiPreferences.playback.newEpisodeNotificationsEnabled"
            type="checkbox"
            class="v-switch-input"
            @change="persistPrefs"
          />
          <span class="v-switch-track" aria-hidden="true" />
        </label>
      </div>
      <div class="v-setting-row">
        <div class="setting-copy">
          <strong>{{ t('notifications.update_pref') }}</strong>
          <span class="v-muted">{{ t('notifications.update_pref_desc') }}</span>
        </div>
        <label class="v-switch">
          <input
            v-model="uiPreferences.playback.updateNotificationsEnabled"
            type="checkbox"
            class="v-switch-input"
            @change="persistPrefs"
          />
          <span class="v-switch-track" aria-hidden="true" />
        </label>
      </div>
      <div class="v-setting-row">
        <div class="setting-copy">
          <strong>{{ t('notifications.check_interval') }}</strong>
        </div>
        <select
          v-model.number="uiPreferences.playback.episodeCheckIntervalHours"
          class="v-select v-setting-control"
          @change="persistPrefs"
        >
          <option v-for="h in [3, 6, 12, 24]" :key="h" :value="h">{{ h }}h</option>
        </select>
      </div>
      <div class="v-setting-row">
        <div class="setting-copy">
          <strong>{{ t('notifications.quiet_hours') }}</strong>
          <span class="v-muted">{{ t('notifications.quiet_hours_desc') }}</span>
        </div>
        <label class="v-switch">
          <input
            v-model="uiPreferences.playback.quietHoursEnabled"
            type="checkbox"
            class="v-switch-input"
            @change="persistPrefs"
          />
          <span class="v-switch-track" aria-hidden="true" />
        </label>
      </div>
    </div>

    <div class="notif-filter-row" role="tablist">
      <button
        v-for="tab in (['all', 'unread', 'downloads', 'episodes', 'system'] as const)"
        :key="tab"
        type="button"
        class="notif-filter-chip"
        :class="{ active: filter === tab }"
        @click="filter = tab"
      >
        {{ t(`notifications.filter_${tab}`) }}
      </button>
    </div>

    <div v-if="!filtered.length" class="notif-empty v-muted">
      {{ t('notifications.empty') }}
    </div>

    <ul v-else class="notif-list">
      <li
        v-for="item in filtered"
        :key="item.id"
        class="notif-row"
        :class="{ unread: !item.read }"
        @click="openItem(item)"
      >
        <div class="notif-icon-wrap" :class="item.kind">
          <Download v-if="item.kind === 'download_completed'" :size="16" aria-hidden="true" />
          <AlertCircle v-else-if="item.kind === 'download_failed'" :size="16" aria-hidden="true" />
          <Bell v-else-if="item.kind === 'new_episode'" :size="16" aria-hidden="true" />
          <CheckCircle2 v-else :size="16" aria-hidden="true" />
        </div>
        <div class="notif-copy">
          <div class="notif-title-line">
            <span v-if="!item.read" class="notif-dot" aria-hidden="true" />
            <strong class="notif-title">{{ item.title }}</strong>
            <span class="notif-time v-muted">{{ formatAgo(item.createdAtEpochMs) }}</span>
          </div>
          <p class="notif-body v-muted">{{ item.body }}</p>
        </div>
        <div class="notif-row-actions" @click.stop>
          <button
            type="button"
            class="v-btn v-btn-sm"
            :title="item.read ? t('notifications.mark_unread') : t('notifications.mark_read')"
            @click="toggleRead(item)"
          >
            <Mail v-if="item.read" :size="14" aria-hidden="true" />
            <MailOpen v-else :size="14" aria-hidden="true" />
          </button>
          <button
            type="button"
            class="v-btn v-btn-sm is-danger"
            :title="t('common.delete')"
            @click="removeOne(item.id)"
          >
            <Trash2 :size="14" aria-hidden="true" />
          </button>
        </div>
      </li>
    </ul>
  </div>
</template>

<style scoped>
.notifications-center {
  display: flex;
  flex-direction: column;
  gap: 14px;
}
.notif-head-row {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
}
.notif-actions {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
}
.notif-status-pill {
  font-size: 12px;
  padding: 2px 9px;
  border-radius: 999px;
  background: var(--vessel-bg-elevated);
  color: var(--vessel-text-muted);
}
.notif-status-pill.has-unread {
  background: color-mix(in srgb, var(--vessel-accent) 18%, transparent);
  color: var(--vessel-accent);
  font-weight: 600;
}
.notif-prefs-panel {
  border-top: 1px solid var(--vessel-border);
  border-bottom: 1px solid var(--vessel-border);
  padding: 10px 0;
  display: flex;
  flex-direction: column;
  gap: 8px;
}
.notif-filter-row {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
}
.notif-filter-chip {
  padding: 5px 12px;
  border-radius: 999px;
  border: 1px solid var(--vessel-border);
  background: transparent;
  color: var(--vessel-text-muted);
  font-size: 12px;
  cursor: pointer;
}
.notif-filter-chip.active {
  background: color-mix(in srgb, var(--vessel-accent) 18%, transparent);
  border-color: var(--vessel-accent);
  color: var(--vessel-accent);
  font-weight: 600;
}
.notif-empty {
  text-align: center;
  padding: 28px 12px;
}
.notif-list {
  list-style: none;
  margin: 0;
  padding: 0;
  display: flex;
  flex-direction: column;
  gap: 6px;
}
.notif-row {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 10px 12px;
  border-radius: 10px;
  border: 1px solid var(--vessel-border);
  background: var(--vessel-bg-elevated);
  cursor: pointer;
}
.notif-row.unread {
  border-color: color-mix(in srgb, var(--vessel-accent) 45%, var(--vessel-border));
  background: color-mix(in srgb, var(--vessel-accent) 7%, var(--vessel-bg-elevated));
}
.notif-icon-wrap {
  width: 34px;
  height: 34px;
  border-radius: 50%;
  display: grid;
  place-items: center;
  background: color-mix(in srgb, var(--vessel-accent) 15%, transparent);
  color: var(--vessel-accent);
  flex-shrink: 0;
}
.notif-icon-wrap.download_failed {
  background: color-mix(in srgb, var(--vessel-danger) 15%, transparent);
  color: var(--vessel-danger);
}
.notif-copy {
  flex: 1;
  min-width: 0;
}
.notif-title-line {
  display: flex;
  align-items: center;
  gap: 6px;
}
.notif-dot {
  width: 7px;
  height: 7px;
  border-radius: 50%;
  background: var(--vessel-accent);
  flex-shrink: 0;
}
.notif-title {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.notif-time {
  margin-left: auto;
  font-size: 11px;
}
.notif-body {
  margin: 2px 0 0;
  font-size: 12.5px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.notif-row-actions {
  display: flex;
  gap: 4px;
  flex-shrink: 0;
}
.is-danger {
  color: var(--vessel-danger);
}
</style>
