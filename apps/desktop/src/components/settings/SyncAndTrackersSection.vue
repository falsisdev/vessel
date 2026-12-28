<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref, shallowRef, watch } from 'vue'
import {
  Check,
  ChevronDown,
  ChevronRight,
  Cloud,
  Copy,
  ExternalLink,
  Eye,
  EyeOff,
  KeyRound,
  Link2Off,
  Loader2,
  PlusCircle,
  QrCode,
  RefreshCw,
  Send,
  Sparkles,
} from 'lucide-vue-next'
import { isTauriRuntime, vesselApi } from '@/api/vessel'
import { useI18n } from '@/composables/useI18n'
import { lastOAuthEvent, pushToast } from '@/composables/useVesselEvents'
import type {
  CloudSyncStatus,
  FailedTrackerAction,
  OAuthDevicePrompt,
  OAuthProviderKind,
  TrackerAccountStatus,
  TrackerProviderKind,
  VesselCloudPairingPrompt,
} from '@/types/vessel'

const { t } = useI18n()

const driveExpanded = shallowRef(false)
const advancedDriveExpanded = shallowRef(false)
const trackersExpanded = shallowRef(false)
const loading = shallowRef(false)
const syncingCloud = shallowRef(false)
const syncingDrive = shallowRef(false)
const flushingQueue = shallowRef(false)
const busyProvider = shallowRef<string | null>(null)
const cloudStatus = shallowRef<CloudSyncStatus | null>(null)
const trackers = shallowRef<TrackerAccountStatus[]>([])
const failedActions = ref<FailedTrackerAction[]>([])
const showClientConfig = ref<Record<string, boolean>>({})
const clientIds = ref<Record<string, string>>({})
const clientSecrets = ref<Record<string, string>>({})
const devicePrompt = shallowRef<OAuthDevicePrompt | null>(null)

// Vessel Cloud state
const pairingPrompt = shallowRef<VesselCloudPairingPrompt | null>(null)
const showRecoveryConnect = shallowRef(false)
const recoveryInput = shallowRef('')
const showApprovePin = shallowRef(false)
const approvePinInput = shallowRef('')
const revealedRecoveryKey = shallowRef<string | null>(null)
const loadingRecoveryKey = shallowRef(false)

let devicePollTimer: ReturnType<typeof setInterval> | null = null
let pairingPollTimer: ReturnType<typeof setInterval> | null = null

const totalPendingQueue = computed(() =>
  trackers.value.reduce((sum, item) => sum + (item.pendingQueueCount || 0), 0),
)

const cloudHeaderBadge = computed(() => {
  const st = cloudStatus.value
  if (!st) return t('debrid.not_configured')
  if (st.vesselCloudConnected) return `${t('sync.vessel_cloud_title')} · ${t('debrid.connected')}`
  if (st.connected) return st.accountEmail || t('debrid.connected')
  return t('debrid.not_configured')
})

const isAnyCloudConnected = computed(() =>
  Boolean(cloudStatus.value?.vesselCloudConnected || cloudStatus.value?.connected),
)

function formatPinSpaced(pin: string): string {
  return pin.length === 6 ? `${pin.slice(0, 3)} ${pin.slice(3)}` : pin
}

async function refreshAll(): Promise<void> {
  if (!isTauriRuntime()) return
  loading.value = true
  try {
    const [cloud, list, failed] = await Promise.all([
      vesselApi.getCloudSyncStatus(),
      vesselApi.listTrackerAccounts(),
      vesselApi.listFailedTrackerActions(50).catch(() => []),
    ])
    cloudStatus.value = cloud
    trackers.value = list
    failedActions.value = failed
  } catch (err) {
    pushToast('error', String(err))
  } finally {
    loading.value = false
  }
}

async function retryFailedAction(id: number): Promise<void> {
  try {
    await vesselApi.retryFailedTrackerAction(id)
    failedActions.value = failedActions.value.filter((x) => x.id !== id)
    await vesselApi.flushTrackerQueue()
    await refreshAll()
  } catch (err) {
    pushToast('error', String(err))
  }
}

async function clearFailedAction(id: number): Promise<void> {
  try {
    await vesselApi.clearFailedTrackerAction(id)
    failedActions.value = failedActions.value.filter((x) => x.id !== id)
  } catch (err) {
    pushToast('error', String(err))
  }
}

function toggleClientConfig(provider: OAuthProviderKind): void {
  showClientConfig.value = {
    ...showClientConfig.value,
    [provider]: !showClientConfig.value[provider],
  }
}

async function saveClientConfig(provider: OAuthProviderKind): Promise<void> {
  const clientId = (clientIds.value[provider] ?? '').trim()
  const clientSecret = (clientSecrets.value[provider] ?? '').trim()
  if (!clientId) {
    pushToast('error', t('sync.client_id_required'))
    return
  }
  busyProvider.value = provider
  try {
    await vesselApi.saveOAuthClientConfig(
      provider,
      clientId,
      clientSecret.length > 0 ? clientSecret : undefined,
    )
    clientIds.value[provider] = ''
    clientSecrets.value[provider] = ''
    showClientConfig.value[provider] = false
    pushToast('info', t('sync.client_config_saved'))
    await refreshAll()
  } catch (err) {
    pushToast('error', String(err))
  } finally {
    busyProvider.value = null
  }
}

const oauthGuide = computed(() => ({
  google_drive: {
    portalUrl: 'https://console.cloud.google.com/apis/credentials',
    redirectUri: null as string | null,
    steps: [
      t('sync.guide_google_drive_desktop_1'),
      t('sync.guide_google_drive_desktop_2'),
      t('sync.guide_google_drive_desktop_3'),
    ],
  },
  anilist: {
    portalUrl: 'https://anilist.co/settings/developer',
    redirectUri: 'http://127.0.0.1:48921/callback' as string | null,
    steps: [
      t('sync.guide_anilist_desktop_1'),
      t('sync.guide_anilist_desktop_2'),
      t('sync.guide_anilist_desktop_3'),
    ],
  },
}))

function getGuideFor(provider: OAuthProviderKind) {
  if (provider === 'google_drive') return oauthGuide.value.google_drive
  if (provider === 'anilist') return oauthGuide.value.anilist
  return null
}

function handleOAuthFailure(provider: OAuthProviderKind, err: unknown): void {
  const msg = String(err)
  if (msg.toLowerCase().includes('clientid is not configured')) {
    showClientConfig.value = { ...showClientConfig.value, [provider]: true }
    pushToast('error', `${t('sync.missing_client_hint')} (${msg})`)
  } else {
    pushToast('error', msg)
  }
}

async function copyText(text: string, successMessage: string): Promise<void> {
  try {
    await navigator.clipboard.writeText(text)
    pushToast('info', successMessage)
  } catch (err) {
    pushToast('error', String(err))
  }
}

async function handleCreateVesselCloud(): Promise<void> {
  busyProvider.value = 'vessel_cloud'
  try {
    const res = await vesselApi.vesselCloudCreateKey()
    cloudStatus.value = res.status
    const total = res.merge.libraryApplied + res.merge.progressApplied + res.merge.overridesApplied
    pushToast('info', t('sync.drive_synced', { count: total }))
  } catch (err) {
    pushToast('error', String(err))
  } finally {
    busyProvider.value = null
  }
}

function stopPairingPolling(): void {
  if (pairingPollTimer) {
    clearInterval(pairingPollTimer)
    pairingPollTimer = null
  }
  pairingPrompt.value = null
}

async function handleStartPairingPin(): Promise<void> {
  busyProvider.value = 'vessel_cloud_pair'
  try {
    stopPairingPolling()
    const prompt = await vesselApi.vesselCloudStartPairing()
    pairingPrompt.value = prompt
    const startedAt = Date.now()
    const maxMs = Math.max(30_000, prompt.expiresInSecs * 1000)

    pairingPollTimer = setInterval(async () => {
      const active = pairingPrompt.value
      if (!active || Date.now() - startedAt > maxMs) {
        stopPairingPolling()
        return
      }
      try {
        const res = await vesselApi.vesselCloudPollPairing(active.pin)
        if (res) {
          stopPairingPolling()
          cloudStatus.value = res.status
          pushToast('info', t('sync.vessel_cloud_paired'))
          await refreshAll()
        }
      } catch (err) {
        stopPairingPolling()
        pushToast('error', String(err))
      }
    }, 2500)
  } catch (err) {
    pushToast('error', String(err))
  } finally {
    busyProvider.value = null
  }
}

async function handleConnectRecoveryKey(): Promise<void> {
  const key = recoveryInput.value.trim()
  if (!key) return
  busyProvider.value = 'vessel_cloud_connect'
  try {
    const res = await vesselApi.vesselCloudConnectKey(key)
    cloudStatus.value = res.status
    recoveryInput.value = ''
    showRecoveryConnect.value = false
    const total = res.merge.libraryApplied + res.merge.progressApplied + res.merge.overridesApplied
    pushToast('info', t('sync.drive_synced', { count: total }))
  } catch (err) {
    pushToast('error', String(err))
  } finally {
    busyProvider.value = null
  }
}

async function handleImportTracker(provider: TrackerProviderKind): Promise<void> {
  busyProvider.value = provider
  try {
    const res = await vesselApi.importFromTracker(provider)
    pushToast('info', t('sync.tracker_imported', { count: res.imported }))
    await refreshAll()
  } catch (err) {
    pushToast('error', String(err))
  } finally {
    busyProvider.value = null
  }
}

async function handleApprovePin(): Promise<void> {
  const pin = approvePinInput.value.trim()
  if (!pin) return
  busyProvider.value = 'vessel_cloud_approve'
  try {
    await vesselApi.vesselCloudApprovePairing(pin)
    approvePinInput.value = ''
    showApprovePin.value = false
    pushToast('info', t('sync.vessel_cloud_pin_approved'))
  } catch (err) {
    pushToast('error', String(err))
  } finally {
    busyProvider.value = null
  }
}

async function handleToggleRevealRecoveryKey(): Promise<void> {
  if (revealedRecoveryKey.value) {
    revealedRecoveryKey.value = null
    return
  }
  loadingRecoveryKey.value = true
  try {
    revealedRecoveryKey.value = await vesselApi.vesselCloudGetRecoveryKey()
  } catch (err) {
    pushToast('error', String(err))
  } finally {
    loadingRecoveryKey.value = false
  }
}

async function handleSyncVesselCloudNow(): Promise<void> {
  syncingCloud.value = true
  try {
    const res = await vesselApi.vesselCloudSyncNow()
    cloudStatus.value = res.status
    const total = res.merge.libraryApplied + res.merge.progressApplied + res.merge.overridesApplied
    pushToast('info', t('sync.drive_synced', { count: total }))
  } catch (err) {
    pushToast('error', String(err))
  } finally {
    syncingCloud.value = false
  }
}

async function handleDisconnectVesselCloud(): Promise<void> {
  busyProvider.value = 'vessel_cloud'
  try {
    await vesselApi.vesselCloudDisconnect()
    revealedRecoveryKey.value = null
    showApprovePin.value = false
    pushToast('info', t('sync.disconnected'))
    await refreshAll()
  } catch (err) {
    pushToast('error', String(err))
  } finally {
    busyProvider.value = null
  }
}

async function startBrowserOAuth(provider: OAuthProviderKind): Promise<void> {
  busyProvider.value = provider
  try {
    const res = await vesselApi.startOAuthLoopback(provider)
    if (res.kind === 'browser_url') {
      await vesselApi.openExternalUrl(res.authUrl)
      pushToast('info', t('sync.browser_auth_opened'))
    } else if (res.kind === 'device_prompt') {
      beginDevicePromptPolling(res)
    }
  } catch (err) {
    handleOAuthFailure(provider, err)
  } finally {
    busyProvider.value = null
  }
}

function stopDevicePolling(): void {
  if (devicePollTimer) {
    clearInterval(devicePollTimer)
    devicePollTimer = null
  }
  devicePrompt.value = null
}

function beginDevicePromptPolling(prompt: OAuthDevicePrompt): void {
  stopDevicePolling()
  devicePrompt.value = prompt
  const intervalMs = Math.max(3000, (prompt.intervalSecs || 5) * 1000)
  devicePollTimer = setInterval(async () => {
    const active = devicePrompt.value
    if (!active) {
      stopDevicePolling()
      return
    }
    try {
      const done = await vesselApi.pollOAuthDeviceCode(active.provider, active.deviceCode)
      if (done) {
        stopDevicePolling()
        pushToast('info', t('sync.oauth_success'))
        await refreshAll()
      }
    } catch (err) {
      const msg = String(err)
      if (!msg.toLowerCase().includes('pending') && !msg.toLowerCase().includes('slow_down')) {
        stopDevicePolling()
        pushToast('error', msg)
      }
    }
  }, intervalMs)
}

async function toggleCloudAutoSync(): Promise<void> {
  if (!cloudStatus.value) return
  const next = !cloudStatus.value.autoSync
  try {
    await vesselApi.setCloudSyncAuto(next)
    await refreshAll()
  } catch (err) {
    pushToast('error', String(err))
  }
}

async function handleSyncDriveNow(): Promise<void> {
  syncingDrive.value = true
  try {
    const res = await vesselApi.syncGoogleDriveNow()
    cloudStatus.value = res.status
    const total = res.merge.libraryApplied + res.merge.progressApplied + res.merge.overridesApplied
    pushToast('info', t('sync.drive_synced', { count: total }))
  } catch (err) {
    pushToast('error', String(err))
  } finally {
    syncingDrive.value = false
  }
}

async function handleDisconnectDrive(): Promise<void> {
  busyProvider.value = 'google_drive'
  try {
    await vesselApi.disconnectGoogleDrive()
    pushToast('info', t('sync.disconnected'))
    await refreshAll()
  } catch (err) {
    pushToast('error', String(err))
  } finally {
    busyProvider.value = null
  }
}

async function handleDisconnectTracker(provider: TrackerProviderKind): Promise<void> {
  busyProvider.value = provider
  try {
    await vesselApi.disconnectTracker(provider)
    pushToast('info', t('sync.disconnected'))
    await refreshAll()
  } catch (err) {
    pushToast('error', String(err))
  } finally {
    busyProvider.value = null
  }
}

async function toggleTrackerPref(
  acc: TrackerAccountStatus,
  field: 'autoScrobble' | 'syncLibrary',
): Promise<void> {
  const autoScrobble = field === 'autoScrobble' ? !acc.autoScrobble : acc.autoScrobble
  const syncLibrary = field === 'syncLibrary' ? !acc.syncLibrary : acc.syncLibrary
  try {
    await vesselApi.setTrackerPreferences(acc.provider, autoScrobble, syncLibrary)
    await refreshAll()
  } catch (err) {
    pushToast('error', String(err))
  }
}

async function handleFlushQueue(): Promise<void> {
  flushingQueue.value = true
  try {
    const sent = await vesselApi.flushTrackerQueue()
    pushToast('info', t('sync.queue_flushed', { count: sent }))
    await refreshAll()
  } catch (err) {
    pushToast('error', String(err))
  } finally {
    flushingQueue.value = false
  }
}

watch(lastOAuthEvent, (evt) => {
  if (!evt) return
  if (evt.success) {
    pushToast('info', t('sync.oauth_success'))
  } else if (evt.error) {
    pushToast('error', evt.error)
  }
  void refreshAll()
})

onMounted(() => {
  void refreshAll()
})

onBeforeUnmount(() => {
  stopDevicePolling()
  stopPairingPolling()
})
</script>

<template>
  <div class="v-card section-card sync-section">
    <button
      type="button"
      class="section-accordion-head"
      :aria-expanded="driveExpanded"
      @click="driveExpanded = !driveExpanded"
    >
      <div class="section-title-row" style="margin-bottom: 0">
        <Cloud :size="18" class="section-icon" aria-hidden="true" />
        <h3>{{ t('sync.drive_title') }}</h3>
      </div>
      <span class="accordion-meta">
        <span class="v-badge" :class="isAnyCloudConnected ? 'v-badge-success' : ''">
          {{ cloudHeaderBadge }}
        </span>
        <ChevronDown v-if="driveExpanded" :size="18" class="accordion-chevron" aria-hidden="true" />
        <ChevronRight v-else :size="18" class="accordion-chevron" aria-hidden="true" />
      </span>
    </button>

    <div v-show="driveExpanded" class="section-accordion-body">
      <p class="v-muted sync-sub">{{ t('sync.drive_subtitle') }}</p>

      <div v-if="loading && !cloudStatus" class="v-muted inline-row">
        <Loader2 :size="15" class="spin" /> {{ t('sync.loading') }}
      </div>

      <template v-else-if="cloudStatus">
        <!-- Primary Card: Vessel Cloud -->
        <div class="sync-status-card vessel-cloud-card">
          <div class="sync-card-head">
            <div class="sync-meta-row">
              <strong>{{ t('sync.vessel_cloud_title') }}</strong>
              <span
                class="v-badge"
                :class="cloudStatus.vesselCloudConnected ? 'v-badge-success' : ''"
              >
                {{
                  cloudStatus.vesselCloudConnected
                    ? t('sync.vessel_cloud_connected_badge')
                    : t('debrid.not_configured')
                }}
              </span>
              <span v-if="cloudStatus.vesselCloudKeyPreview" class="v-badge v-badge-accent">
                <code>{{ cloudStatus.vesselCloudKeyPreview }}</code>
              </span>
              <span class="v-badge">
                {{ t('sync.tombstones_count', { count: cloudStatus.activeTombstones }) }}
              </span>
            </div>

            <div class="inline-row">
              <template v-if="!cloudStatus.vesselCloudConnected">
                <button
                  type="button"
                  class="v-btn v-btn-sm v-btn-primary"
                  :disabled="busyProvider === 'vessel_cloud'"
                  @click="handleCreateVesselCloud"
                >
                  <PlusCircle :size="13" /> {{ t('sync.vessel_cloud_create') }}
                </button>
                <button
                  type="button"
                  class="v-btn v-btn-sm"
                  :disabled="busyProvider === 'vessel_cloud_pair'"
                  @click="handleStartPairingPin"
                >
                  <QrCode :size="13" /> {{ t('sync.vessel_cloud_pair_pin') }}
                </button>
                <button
                  type="button"
                  class="v-btn v-btn-sm"
                  @click="showRecoveryConnect = !showRecoveryConnect"
                >
                  <KeyRound :size="13" /> {{ t('sync.vessel_cloud_connect_key') }}
                </button>
              </template>
              <template v-else>
                <button
                  type="button"
                  class="v-btn v-btn-sm v-btn-primary"
                  :disabled="syncingCloud"
                  @click="handleSyncVesselCloudNow"
                >
                  <RefreshCw :size="13" :class="{ spin: syncingCloud }" />
                  {{ t('sync.sync_now') }}
                </button>
                <button
                  type="button"
                  class="v-btn v-btn-sm"
                  @click="showApprovePin = !showApprovePin"
                >
                  <QrCode :size="13" /> {{ t('sync.vessel_cloud_approve_pin') }}
                </button>
                <button
                  type="button"
                  class="v-btn v-btn-sm"
                  :disabled="loadingRecoveryKey"
                  @click="handleToggleRevealRecoveryKey"
                >
                  <EyeOff v-if="revealedRecoveryKey" :size="13" />
                  <Eye v-else :size="13" />
                  {{
                    revealedRecoveryKey
                      ? t('sync.vessel_cloud_hide_key')
                      : t('sync.vessel_cloud_show_key')
                  }}
                </button>
                <button
                  type="button"
                  class="v-btn v-btn-sm v-btn-danger"
                  :disabled="busyProvider === 'vessel_cloud'"
                  @click="handleDisconnectVesselCloud"
                >
                  <Link2Off :size="13" /> {{ t('debrid.disconnect') }}
                </button>
              </template>
            </div>
          </div>

          <p class="v-muted sync-details" style="margin: 0">
            {{ t('sync.vessel_cloud_subtitle') }}
          </p>

          <div class="v-muted sync-details">
            <span>{{ t('sync.device_label') }}: <code>{{ cloudStatus.deviceId || '—' }}</code></span>
            <span v-if="cloudStatus.vesselCloudLastSyncedAt">
              · {{ t('sync.last_synced') }}: {{ cloudStatus.vesselCloudLastSyncedAt }}
            </span>
            <span v-if="cloudStatus.vesselCloudLastError" class="sync-err">
              · {{ cloudStatus.vesselCloudLastError }}
            </span>
          </div>

          <!-- 6-digit PIN + QR pairing view on new device -->
          <div v-if="pairingPrompt" class="oauth-device-box pairing-box">
            <div class="pairing-content">
              <div class="pairing-copy">
                <span>{{ t('sync.vessel_cloud_pin_prompt') }}</span>
                <strong class="oauth-user-code">{{ formatPinSpaced(pairingPrompt.pin) }}</strong>
                <div class="inline-row">
                  <span class="v-muted">
                    <Loader2 :size="13" class="spin" /> {{ t('sync.vessel_cloud_pin_waiting') }}
                  </span>
                  <button type="button" class="v-btn v-btn-sm" @click="stopPairingPolling">
                    {{ t('common.cancel') }}
                  </button>
                </div>
              </div>
              <svg
                v-if="pairingPrompt.qrRows.length > 0"
                class="pairing-qr-svg"
                :viewBox="`0 0 ${pairingPrompt.qrRows.length + 4} ${pairingPrompt.qrRows.length + 4}`"
                role="img"
                :aria-label="t('sync.vessel_cloud_qr_alt')"
              >
                <rect
                  x="0"
                  y="0"
                  :width="pairingPrompt.qrRows.length + 4"
                  :height="pairingPrompt.qrRows.length + 4"
                  fill="#ffffff"
                />
                <template v-for="(row, y) in pairingPrompt.qrRows" :key="y">
                  <template v-for="(cell, x) in row" :key="x">
                    <rect
                      v-if="cell === '1'"
                      :x="x + 2"
                      :y="y + 2"
                      width="1"
                      height="1"
                      fill="#11111b"
                    />
                  </template>
                </template>
              </svg>
            </div>
          </div>

          <!-- Manual recovery key entry -->
          <div v-if="showRecoveryConnect && !cloudStatus.vesselCloudConnected" class="client-config-box">
            <input
              v-model="recoveryInput"
              type="password"
              autocomplete="off"
              class="v-input"
              :placeholder="t('sync.vessel_cloud_key_placeholder')"
            />
            <button
              type="button"
              class="v-btn v-btn-sm v-btn-primary"
              :disabled="busyProvider === 'vessel_cloud_connect'"
              @click="handleConnectRecoveryKey"
            >
              {{ t('sync.vessel_cloud_connect_btn') }}
            </button>
          </div>

          <!-- Approve another device by 6-digit PIN -->
          <div v-if="showApprovePin && cloudStatus.vesselCloudConnected" class="client-config-box">
            <span class="v-muted sync-details" style="flex: 1 1 100%">
              {{ t('sync.vessel_cloud_approve_pin_hint') }}
            </span>
            <input
              v-model="approvePinInput"
              type="text"
              inputmode="numeric"
              maxlength="7"
              autocomplete="off"
              class="v-input"
              :placeholder="t('sync.vessel_cloud_pin_placeholder')"
            />
            <button
              type="button"
              class="v-btn v-btn-sm v-btn-primary"
              :disabled="busyProvider === 'vessel_cloud_approve'"
              @click="handleApprovePin"
            >
              <Check :size="13" /> {{ t('sync.vessel_cloud_approve_btn') }}
            </button>
          </div>

          <!-- Revealed recovery key box -->
          <div v-if="revealedRecoveryKey" class="oauth-device-box">
            <span class="v-muted sync-details">{{ t('sync.vessel_cloud_recovery_key') }}</span>
            <code class="recovery-key-code">{{ revealedRecoveryKey }}</code>
            <div class="inline-row">
              <button
                type="button"
                class="v-btn v-btn-sm"
                @click="copyText(revealedRecoveryKey, t('sync.vessel_cloud_key_copied'))"
              >
                <Copy :size="13" /> {{ t('sync.vessel_cloud_copy_key') }}
              </button>
            </div>
          </div>
        </div>

        <!-- Unified Auto Background Sync Toggle -->
        <div class="v-setting-row">
          <div class="setting-copy">
            <strong>{{ t('sync.auto_sync') }}</strong>
            <span class="v-muted">{{ t('sync.auto_sync_desc') }}</span>
          </div>
          <label class="v-switch">
            <input
              :checked="cloudStatus.autoSync"
              type="checkbox"
              class="v-switch-input"
              @change="toggleCloudAutoSync"
            />
            <span class="v-switch-track" aria-hidden="true" />
          </label>
        </div>

        <!-- Collapsible Advanced Section: Google Drive -->
        <div class="advanced-drive-wrap">
          <button
            type="button"
            class="advanced-drive-toggle"
            :aria-expanded="advancedDriveExpanded"
            @click="advancedDriveExpanded = !advancedDriveExpanded"
          >
            <div class="inline-row">
              <ChevronDown v-if="advancedDriveExpanded" :size="15" aria-hidden="true" />
              <ChevronRight v-else :size="15" aria-hidden="true" />
              <strong>{{ t('sync.advanced_google_drive') }}</strong>
            </div>
            <span class="v-badge" :class="cloudStatus.connected ? 'v-badge-success' : ''">
              {{
                cloudStatus.connected
                  ? cloudStatus.accountEmail || t('debrid.connected')
                  : t('debrid.not_configured')
              }}
            </span>
          </button>

          <div v-if="advancedDriveExpanded" class="sync-status-card">
            <div class="sync-card-head">
              <div class="sync-meta-row">
                <strong>Google Drive (appDataFolder)</strong>
                <span class="v-badge" :class="cloudStatus.connected ? 'v-badge-success' : ''">
                  {{
                    cloudStatus.connected
                      ? cloudStatus.accountEmail || t('debrid.connected')
                      : t('debrid.not_configured')
                  }}
                </span>
                <span v-if="cloudStatus.hasClientConfig" class="v-badge v-badge-accent">OAuth Client</span>
              </div>
              <div class="inline-row">
                <button
                  type="button"
                  class="v-btn v-btn-sm"
                  @click="toggleClientConfig('google_drive')"
                >
                  <KeyRound :size="13" /> {{ t('sync.configure_oauth') }}
                </button>
                <button
                  type="button"
                  class="v-btn v-btn-sm v-btn-primary"
                  :disabled="busyProvider === 'google_drive'"
                  @click="startBrowserOAuth('google_drive')"
                >
                  <ExternalLink :size="13" />
                  {{ cloudStatus.connected ? t('sync.reconnect') : t('sync.connect_google_drive') }}
                </button>
                <button
                  v-if="cloudStatus.connected"
                  type="button"
                  class="v-btn v-btn-sm"
                  :disabled="syncingDrive"
                  @click="handleSyncDriveNow"
                >
                  <RefreshCw :size="13" :class="{ spin: syncingDrive }" /> {{ t('sync.sync_now') }}
                </button>
                <button
                  v-if="cloudStatus.connected"
                  type="button"
                  class="v-btn v-btn-sm v-btn-danger"
                  :disabled="busyProvider === 'google_drive'"
                  @click="handleDisconnectDrive"
                >
                  <Link2Off :size="13" /> {{ t('debrid.disconnect') }}
                </button>
              </div>
            </div>

            <div v-if="cloudStatus.lastSyncedAt || cloudStatus.lastError" class="v-muted sync-details">
              <span v-if="cloudStatus.lastSyncedAt">
                {{ t('sync.last_synced') }}: {{ cloudStatus.lastSyncedAt }}
              </span>
              <span v-if="cloudStatus.lastError" class="sync-err">· {{ cloudStatus.lastError }}</span>
            </div>

            <div v-if="showClientConfig['google_drive']" class="client-config-box">
              <div class="oauth-guide-card">
                <div class="oauth-guide-head">
                  <strong>{{ t('sync.oauth_setup_guide') }}</strong>
                  <div class="inline-row">
                    <button
                      type="button"
                      class="v-btn v-btn-sm"
                      @click="vesselApi.openExternalUrl(oauthGuide.google_drive.portalUrl)"
                    >
                      <ExternalLink :size="12" /> {{ t('sync.open_dev_portal') }}
                    </button>
                  </div>
                </div>
                <p
                  v-for="step in oauthGuide.google_drive.steps"
                  :key="step"
                  class="v-muted oauth-guide-step"
                >
                  {{ step }}
                </p>
              </div>
              <input
                v-model="clientIds['google_drive']"
                type="text"
                autocomplete="off"
                class="v-input"
                :placeholder="t('sync.client_id_placeholder')"
              />
              <input
                v-model="clientSecrets['google_drive']"
                type="password"
                autocomplete="off"
                class="v-input"
                :placeholder="t('sync.client_secret_placeholder')"
              />
              <button
                type="button"
                class="v-btn v-btn-sm v-btn-primary"
                :disabled="busyProvider === 'google_drive'"
                @click="saveClientConfig('google_drive')"
              >
                {{ t('common.save') }}
              </button>
            </div>
          </div>
        </div>
      </template>
    </div>
  </div>

  <div class="v-card section-card sync-section">
    <button
      type="button"
      class="section-accordion-head"
      :aria-expanded="trackersExpanded"
      @click="trackersExpanded = !trackersExpanded"
    >
      <div class="section-title-row" style="margin-bottom: 0">
        <Sparkles :size="18" class="section-icon" aria-hidden="true" />
        <h3>{{ t('sync.trackers_title') }}</h3>
      </div>
      <span class="accordion-meta">
        <span class="v-muted accordion-summary">{{ trackers.filter((a) => a.connected).length }}/{{ trackers.filter((a) => a.implemented).length }}</span>
        <ChevronDown v-if="trackersExpanded" :size="18" class="accordion-chevron" aria-hidden="true" />
        <ChevronRight v-else :size="18" class="accordion-chevron" aria-hidden="true" />
      </span>
    </button>

    <div v-show="trackersExpanded" class="section-accordion-body">
      <div class="inline-row" style="justify-content: space-between; margin-top: 0">
        <p class="v-muted sync-sub" style="margin: 0; flex: 1">{{ t('sync.trackers_subtitle') }}</p>
        <button
          type="button"
          class="v-btn v-btn-sm"
          :disabled="flushingQueue"
          @click="handleFlushQueue"
        >
          <Send :size="13" :class="{ spin: flushingQueue }" />
          {{ t('sync.flush_queue') }}
          <span v-if="totalPendingQueue > 0" class="v-badge v-badge-accent">{{ totalPendingQueue }}</span>
        </button>
      </div>

      <div v-if="devicePrompt" class="oauth-device-box">
        <span>{{ t('debrid.device_auth_prompt', { url: devicePrompt.verificationUri }) }}</span>
        <strong class="oauth-user-code">{{ devicePrompt.userCode }}</strong>
        <div class="inline-row">
          <button
            type="button"
            class="v-btn v-btn-sm v-btn-primary"
            @click="
              vesselApi.openExternalUrl(
                devicePrompt.verificationUriComplete || devicePrompt.verificationUri,
              )
            "
          >
            <ExternalLink :size="13" /> {{ devicePrompt.verificationUri }}
          </button>
          <span class="v-muted"><Loader2 :size="13" class="spin" /> {{ t('debrid.device_auth_waiting') }}</span>
          <button type="button" class="v-btn v-btn-sm" @click="stopDevicePolling">
            {{ t('common.cancel') }}
          </button>
        </div>
      </div>

      <div v-if="failedActions.length > 0" class="v-card" style="padding: 12px; margin-bottom: 12px; border-color: color-mix(in srgb, var(--vessel-danger) 45%, var(--vessel-border));">
        <div style="display: flex; align-items: center; justify-content: space-between; margin-bottom: 8px;">
          <strong style="color: var(--vessel-danger); font-size: 0.88rem;">
            Failed Sync Actions ({{ failedActions.length }})
          </strong>
        </div>
        <div style="display: flex; flex-direction: column; gap: 6px;">
          <div
            v-for="item in failedActions"
            :key="item.id"
            style="display: flex; align-items: center; justify-content: space-between; gap: 8px; padding: 6px 8px; border-radius: 8px; background: var(--vessel-surface-subtle);"
          >
            <div style="min-width: 0;">
              <div style="font-size: 0.82rem; font-weight: 600;">
                {{ item.provider }} · {{ item.attempts }} attempts
              </div>
              <div v-if="item.lastError" class="v-muted" style="font-size: 0.76rem; overflow: hidden; text-overflow: ellipsis; white-space: nowrap;">
                {{ item.lastError }}
              </div>
            </div>
            <div style="display: flex; gap: 6px; flex-shrink: 0;">
              <button type="button" class="v-btn v-btn-sm" @click="retryFailedAction(item.id)">Retry</button>
              <button type="button" class="v-btn v-btn-sm" @click="clearFailedAction(item.id)">Clear</button>
            </div>
          </div>
        </div>
      </div>

      <div class="tracker-list">
        <div
          v-for="acc in trackers.filter((x) => x.implemented)"
          :key="acc.provider"
          class="sync-status-card"
        >
          <div class="sync-card-head">
            <div class="sync-meta-row">
              <strong>{{ acc.displayName }}</strong>
              <span class="v-badge" :class="acc.connected ? 'v-badge-success' : ''">
                {{
                  acc.connected
                    ? acc.username || t('debrid.connected')
                    : acc.implemented
                      ? t('debrid.not_configured')
                      : t('sync.coming_soon_slot')
                }}
              </span>
              <span v-if="acc.implemented && acc.hasClientConfig" class="v-badge v-badge-accent">
                {{ t('sync.builtin_ready') }}
              </span>
              <span v-if="acc.pendingQueueCount > 0" class="v-badge v-badge-accent">
                {{ t('sync.pending_count', { count: acc.pendingQueueCount }) }}
              </span>
            </div>

            <div v-if="acc.implemented" class="inline-row">
              <button
                type="button"
                class="v-btn v-btn-sm v-btn-primary"
                :disabled="busyProvider === acc.provider"
                @click="startBrowserOAuth(acc.provider)"
              >
                <ExternalLink :size="13" />
                {{ acc.connected ? t('sync.reconnect') : t('sync.connect_oauth', { provider: acc.displayName }) }}
              </button>
              <button
                type="button"
                class="v-btn v-btn-sm"
                @click="toggleClientConfig(acc.provider)"
              >
                <KeyRound :size="13" /> {{ t('sync.configure_oauth') }}
              </button>
              <button
                v-if="acc.connected"
                type="button"
                class="v-btn v-btn-sm"
                :disabled="busyProvider === acc.provider"
                @click="handleImportTracker(acc.provider)"
              >
                <RefreshCw :size="13" /> {{ t('sync.import_library') }}
              </button>
              <button
                v-if="acc.connected"
                type="button"
                class="v-btn v-btn-sm v-btn-danger"
                :disabled="busyProvider === acc.provider"
                @click="handleDisconnectTracker(acc.provider)"
              >
                <Link2Off :size="13" /> {{ t('debrid.disconnect') }}
              </button>
            </div>
          </div>

          <div
            v-if="acc.implemented && showClientConfig[acc.provider] && getGuideFor(acc.provider)"
            class="client-config-box"
          >
            <div class="oauth-guide-card">
              <div class="oauth-guide-head">
                <strong>{{ t('sync.oauth_setup_guide') }} ({{ acc.displayName }})</strong>
                <div class="inline-row">
                  <button
                    v-if="getGuideFor(acc.provider)?.redirectUri"
                    type="button"
                    class="v-btn v-btn-sm"
                    @click="
                      copyText(
                        getGuideFor(acc.provider)!.redirectUri!,
                        `${t('sync.copied_redirect_uri')}: ${getGuideFor(acc.provider)!.redirectUri!}`,
                      )
                    "
                  >
                    <Copy :size="12" /> {{ t('sync.copy_redirect_uri') }}
                  </button>
                  <button
                    type="button"
                    class="v-btn v-btn-sm"
                    @click="vesselApi.openExternalUrl(getGuideFor(acc.provider)!.portalUrl)"
                  >
                    <ExternalLink :size="12" /> {{ t('sync.open_dev_portal') }}
                  </button>
                </div>
              </div>
              <p
                v-for="step in getGuideFor(acc.provider)!.steps"
                :key="step"
                class="v-muted oauth-guide-step"
              >
                {{ step }}
              </p>
            </div>
            <input
              v-model="clientIds[acc.provider]"
              type="text"
              autocomplete="off"
              class="v-input"
              :placeholder="t('sync.client_id_placeholder')"
            />
            <input
              v-model="clientSecrets[acc.provider]"
              type="password"
              autocomplete="off"
              class="v-input"
              :placeholder="t('sync.client_secret_placeholder')"
            />
            <button
              type="button"
              class="v-btn v-btn-sm v-btn-primary"
              :disabled="busyProvider === acc.provider"
              @click="saveClientConfig(acc.provider)"
            >
              {{ t('common.save') }}
            </button>
          </div>

          <div v-if="acc.implemented" class="tracker-toggles">
            <label class="tracker-toggle-chip">
              <input
                :checked="acc.autoScrobble"
                type="checkbox"
                @change="toggleTrackerPref(acc, 'autoScrobble')"
              />
              <span>{{ t('sync.auto_scrobble') }}</span>
            </label>
            <label class="tracker-toggle-chip">
              <input
                :checked="acc.syncLibrary"
                type="checkbox"
                @change="toggleTrackerPref(acc, 'syncLibrary')"
              />
              <span>{{ t('sync.sync_library') }}</span>
            </label>
            <span v-if="acc.lastSyncedAt" class="v-muted sync-details">
              {{ t('sync.last_synced') }}: {{ acc.lastSyncedAt }}
            </span>
          </div>
        </div>
      </div>
    </div>
  </div>
</template>

<style scoped>
.sync-sub {
  margin: -0.25rem 0 0.5rem;
  font-size: 0.84rem;
}
.sync-status-card {
  display: flex;
  flex-direction: column;
  gap: 0.55rem;
  padding: 0.75rem 0.9rem;
  border-radius: var(--vessel-radius);
  background: var(--vessel-bg-elevated);
  border: 1px solid var(--vessel-border);
}
.tracker-disabled {
  opacity: 0.62;
}
.sync-card-head {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 0.65rem;
}
.sync-meta-row {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 0.45rem;
}
.sync-details {
  font-size: 0.78rem;
}
.sync-err {
  color: var(--vessel-danger);
}
.client-config-box {
  display: flex;
  flex-wrap: wrap;
  gap: 0.5rem;
  padding-top: 0.35rem;
}
.client-config-box .v-input {
  flex: 1 1 200px;
}
.oauth-guide-card {
  flex: 1 1 100%;
  padding: 0.6rem 0.75rem;
  border-radius: var(--vessel-radius);
  background: var(--vessel-bg-surface);
  border: 1px dashed var(--vessel-border-strong);
  display: flex;
  flex-direction: column;
  gap: 0.25rem;
}
.oauth-guide-head {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 0.5rem;
  margin-bottom: 0.2rem;
}
.oauth-guide-step {
  margin: 0;
  font-size: 0.78rem;
  line-height: 1.4;
}
.tracker-list {
  display: flex;
  flex-direction: column;
  gap: 0.6rem;
}
.tracker-toggles {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 1rem;
  font-size: 0.82rem;
}
.tracker-toggle-chip {
  display: inline-flex;
  align-items: center;
  gap: 0.4rem;
  cursor: pointer;
}
.oauth-device-box {
  padding: 0.65rem 0.75rem;
  border-radius: var(--vessel-radius);
  background: var(--vessel-bg-surface);
  border: 1px dashed var(--vessel-accent);
  display: flex;
  flex-direction: column;
  gap: 0.4rem;
}
.oauth-user-code {
  font-size: 1.35rem;
  letter-spacing: 0.14em;
  color: var(--vessel-accent);
}
.pairing-content {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 1rem;
}
.pairing-copy {
  flex: 1 1 220px;
  display: flex;
  flex-direction: column;
  gap: 0.45rem;
}
.pairing-qr-svg {
  width: 116px;
  height: 116px;
  border-radius: 8px;
  flex-shrink: 0;
}
.recovery-key-code {
  word-break: break-all;
  font-size: 0.82rem;
  padding: 0.35rem 0.5rem;
  border-radius: 6px;
  background: var(--vessel-bg-elevated);
}
.advanced-drive-wrap {
  display: flex;
  flex-direction: column;
  gap: 0.5rem;
  margin-top: 0.25rem;
}
.advanced-drive-toggle {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 0.5rem;
  padding: 0.55rem 0.75rem;
  border-radius: var(--vessel-radius);
  background: var(--vessel-bg-surface);
  border: 1px solid var(--vessel-border);
  color: inherit;
  cursor: pointer;
  font-size: 0.84rem;
}
</style>
