<script setup lang="ts">
import { computed, onMounted, ref, shallowRef } from 'vue'
import { Check, Download, ExternalLink, Package, RefreshCw, Search, ShieldCheck, Sparkles, Tag, X } from 'lucide-vue-next'
import { vesselApi } from '@/api/vessel'
import { useI18n } from '@/composables/useI18n'
import { pushToast } from '@/composables/useVesselEvents'
import type { ShortcodeStoreEntry } from '@/types/vessel'

const { t } = useI18n()

const emit = defineEmits<{
  (e: 'close'): void
  (e: 'installed'): void
  (e: 'open-source', source: string): void
}>()

const entries = ref<ShortcodeStoreEntry[]>([])
const loading = shallowRef(false)
const query = shallowRef('')
const filterKind = shallowRef<'all' | 'official' | 'community'>('all')
const installingKey = shallowRef<string | null>(null)
const selectedEntry = shallowRef<ShortcodeStoreEntry | null>(null)

async function loadStore(): Promise<void> {
  loading.value = true
  try {
    entries.value = await vesselApi.listShortcodeStore()
  } catch (err) {
    pushToast('error', String(err))
  } finally {
    loading.value = false
  }
}

onMounted(() => {
  void loadStore()
})

const filteredEntries = computed(() => {
  const q = query.value.trim().toLowerCase()
  return entries.value.filter((item) => {
    if (filterKind.value === 'official' && item.trustBadge !== 'official') return false
    if (filterKind.value === 'community' && item.trustBadge !== 'community') return false
    if (!q) return true
    return (
      item.name.toLowerCase().includes(q) ||
      (item.description ?? '').toLowerCase().includes(q) ||
      item.shortcodes.some((c) => c.toLowerCase().includes(q)) ||
      item.pluginsPreview.some((p) => p.name.toLowerCase().includes(q))
    )
  })
})

async function handleInstall(entry: ShortcodeStoreEntry): Promise<void> {
  installingKey.value = entry.targetSource
  try {
    emit('open-source', entry.primaryShortcode)
    emit('close')
  } finally {
    installingKey.value = null
  }
}
</script>

<template>
  <Teleport to="body">
    <div class="sc-backdrop" @click.self="emit('close')">
      <div class="v-card sc-modal">
        <header class="sc-head">
          <div class="sc-head-title">
            <Sparkles :size="18" class="sc-accent" />
            <div>
              <strong>{{ t('shortcode_store.title') }}</strong>
              <p class="v-muted sc-sub">
                {{ t('shortcode_store.subtitle') }}
              </p>
            </div>
          </div>
          <div class="sc-head-actions">
            <button type="button" class="v-btn v-btn-sm" :disabled="loading" @click="loadStore">
              <RefreshCw :size="14" :class="{ spin: loading }" /> {{ t('common.refresh') }}
            </button>
            <button type="button" class="v-btn v-btn-sm" @click="emit('close')">
              <X :size="14" /> {{ t('common.close') }}
            </button>
          </div>
        </header>

        <div class="sc-toolbar">
          <div class="sc-search-wrap">
            <Search :size="14" class="v-muted" />
            <input
              v-model="query"
              type="text"
              class="sc-search-input"
              :placeholder="t('shortcode_store.search_placeholder')"
            />
          </div>
          <div class="sc-chips">
            <button
              type="button"
              class="v-btn v-btn-sm"
              :class="{ 'v-btn-primary': filterKind === 'all' }"
              @click="filterKind = 'all'"
            >
              {{ t('common.all') }} ({{ entries.length }})
            </button>
            <button
              type="button"
              class="v-btn v-btn-sm"
              :class="{ 'v-btn-primary': filterKind === 'official' }"
              @click="filterKind = 'official'"
            >
              {{ t('shortcode_store.official') }}
            </button>
            <button
              type="button"
              class="v-btn v-btn-sm"
              :class="{ 'v-btn-primary': filterKind === 'community' }"
              @click="filterKind = 'community'"
            >
              {{ t('shortcode_store.community') }}
            </button>
          </div>
        </div>

        <div v-if="loading && !entries.length" class="sc-empty v-muted">
          Kısa kod dizini yükleniyor…
        </div>

        <div v-else-if="selectedEntry" class="sc-detail">
          <button type="button" class="v-btn v-btn-sm" @click="selectedEntry = null">
            ← Mağazaya Dön
          </button>
          <div class="sc-detail-hero">
            <img v-if="selectedEntry.iconUrl" :src="selectedEntry.iconUrl" alt="" class="sc-icon-lg" loading="lazy" decoding="async" />
            <div v-else class="sc-icon-lg sc-icon-fallback"><Package :size="24" /></div>
            <div style="flex: 1; min-width: 0;">
              <div class="sc-name-row">
                <h3 style="margin: 0;">{{ selectedEntry.name }}</h3>
                <span v-if="selectedEntry.trustBadge === 'official'" class="v-badge v-badge-accent">
                  <ShieldCheck :size="12" /> Resmi
                </span>
              </div>
              <p v-if="selectedEntry.description" class="v-muted" style="margin: 0.25rem 0;">
                {{ selectedEntry.description }}
              </p>
              <div class="sc-code-list">
                <span v-for="code in selectedEntry.shortcodes" :key="code" class="sc-code-pill">
                  <Tag :size="11" /> {{ code }}
                </span>
              </div>
            </div>
            <button
              type="button"
              class="v-btn v-btn-primary"
              :disabled="installingKey === selectedEntry.targetSource"
              @click="handleInstall(selectedEntry)"
            >
              <Download :size="14" /> Kaynağı Aç / Kur
            </button>
          </div>

          <div v-if="selectedEntry.pluginsPreview.length" class="sc-preview-grid">
            <div v-for="p in selectedEntry.pluginsPreview" :key="p.id" class="sc-preview-item">
              <img v-if="p.iconUrl" :src="p.iconUrl" alt="" class="sc-icon-sm" loading="lazy" decoding="async" />
              <div v-else class="sc-icon-sm sc-icon-fallback"><Package :size="14" /></div>
              <div style="flex: 1; min-width: 0;">
                <strong class="sc-truncate">{{ p.name }}</strong>
                <span v-if="p.description" class="v-muted sc-truncate" style="display: block; font-size: 0.74rem;">
                  {{ p.description }}
                </span>
              </div>
              <span v-if="p.installed" class="v-badge"><Check :size="11" /> Kurulu</span>
            </div>
          </div>
        </div>

        <div v-else class="sc-grid">
          <article
            v-for="entry in filteredEntries"
            :key="entry.targetSource"
            class="sc-card"
            @click="selectedEntry = entry"
          >
            <div class="sc-card-top">
              <img v-if="entry.iconUrl" :src="entry.iconUrl" alt="" class="sc-icon" loading="lazy" decoding="async" />
              <div v-else class="sc-icon sc-icon-fallback"><Package :size="20" /></div>
              <div class="sc-card-title">
                <strong class="sc-truncate">{{ entry.name }}</strong>
                <span class="v-muted" style="font-size: 0.75rem;">
                  {{ entry.targetKind === 'repository' ? `${entry.pluginCount} eklenti` : 'Tekil Eklenti' }}
                  <template v-if="entry.installedCount > 0"> · {{ entry.installedCount }} kurulu</template>
                </span>
              </div>
              <span v-if="entry.trustBadge === 'official'" class="v-badge v-badge-accent">Resmi</span>
            </div>

            <p v-if="entry.description" class="sc-desc v-muted">{{ entry.description }}</p>

            <div class="sc-code-list">
              <span v-for="code in entry.shortcodes" :key="code" class="sc-code-pill">
                <Tag :size="11" /> {{ code }}
              </span>
            </div>

            <div class="sc-card-foot" @click.stop>
              <button type="button" class="v-btn v-btn-sm" @click="selectedEntry = entry">
                <ExternalLink :size="13" /> Detay
              </button>
              <button
                type="button"
                class="v-btn v-btn-sm v-btn-primary"
                @click="handleInstall(entry)"
              >
                <Download :size="13" /> Aç / Kur
              </button>
            </div>
          </article>
        </div>
      </div>
    </div>
  </Teleport>
</template>

<style scoped>
.sc-backdrop {
  position: fixed;
  inset: 0;
  z-index: 1300;
  background: rgba(0, 0, 0, 0.62);
  backdrop-filter: blur(6px);
  display: grid;
  place-items: center;
  padding: 1.25rem;
}

.sc-modal {
  width: min(920px, 100%);
  max-height: min(84vh, 760px);
  display: flex;
  flex-direction: column;
  gap: 0.85rem;
  padding: 1.1rem;
  overflow: hidden;
}

.sc-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 0.75rem;
}

.sc-head-title {
  display: flex;
  align-items: center;
  gap: 0.6rem;
}

.sc-sub {
  margin: 0.15rem 0 0;
  font-size: 0.78rem;
}

.sc-accent {
  color: var(--vessel-accent);
  flex-shrink: 0;
}

.sc-head-actions {
  display: flex;
  gap: 0.4rem;
  flex-shrink: 0;
}

.sc-toolbar {
  display: flex;
  flex-wrap: wrap;
  gap: 0.55rem;
  align-items: center;
}

.sc-search-wrap {
  flex: 1;
  min-width: 220px;
  display: flex;
  align-items: center;
  gap: 0.45rem;
  padding: 0.42rem 0.65rem;
  border-radius: 10px;
  background: var(--vessel-bg-base);
  border: 1px solid var(--vessel-border);
}

.sc-search-input {
  flex: 1;
  border: none;
  background: transparent;
  color: var(--vessel-text-primary);
  outline: none;
  font-size: 0.86rem;
}

.sc-chips {
  display: flex;
  gap: 0.35rem;
}

.sc-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(265px, 1fr));
  gap: 0.75rem;
  overflow-y: auto;
  padding-right: 0.25rem;
}

.sc-card {
  display: flex;
  flex-direction: column;
  gap: 0.6rem;
  padding: 0.85rem;
  border-radius: 12px;
  background: var(--vessel-bg-base);
  border: 1px solid var(--vessel-border);
  cursor: pointer;
  transition: border-color 140ms ease, transform 140ms ease;
}

.sc-card:hover {
  border-color: var(--vessel-accent);
  transform: translateY(-1px);
}

.sc-card-top {
  display: flex;
  align-items: center;
  gap: 0.6rem;
}

.sc-card-title {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
}

.sc-truncate {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.sc-icon,
.sc-icon-lg,
.sc-icon-sm {
  border-radius: 10px;
  object-fit: cover;
  flex-shrink: 0;
}

.sc-icon { width: 38px; height: 38px; }
.sc-icon-lg { width: 52px; height: 52px; }
.sc-icon-sm { width: 28px; height: 28px; border-radius: 7px; }

.sc-icon-fallback {
  display: grid;
  place-items: center;
  background: var(--vessel-bg-elevated);
  color: var(--vessel-accent);
}

.sc-desc {
  margin: 0;
  font-size: 0.8rem;
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
}

.sc-code-list {
  display: flex;
  flex-wrap: wrap;
  gap: 0.35rem;
}

.sc-code-pill {
  display: inline-flex;
  align-items: center;
  gap: 0.25rem;
  padding: 0.16rem 0.5rem;
  border-radius: 999px;
  font-size: 0.74rem;
  font-family: ui-monospace, SFMono-Regular, Menlo, monospace;
  background: color-mix(in srgb, var(--vessel-accent) 16%, transparent);
  color: var(--vessel-accent);
  border: 1px solid color-mix(in srgb, var(--vessel-accent) 32%, transparent);
}

.sc-card-foot {
  margin-top: auto;
  display: flex;
  justify-content: flex-end;
  gap: 0.4rem;
}

.sc-detail {
  display: flex;
  flex-direction: column;
  gap: 0.85rem;
  overflow-y: auto;
}

.sc-detail-hero {
  display: flex;
  align-items: center;
  gap: 0.85rem;
  padding: 0.85rem;
  border-radius: 12px;
  background: var(--vessel-bg-base);
  border: 1px solid var(--vessel-border);
}

.sc-name-row {
  display: flex;
  align-items: center;
  gap: 0.5rem;
}

.sc-preview-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(220px, 1fr));
  gap: 0.5rem;
}

.sc-preview-item {
  display: flex;
  align-items: center;
  gap: 0.55rem;
  padding: 0.55rem 0.65rem;
  border-radius: 10px;
  background: var(--vessel-bg-base);
  border: 1px solid var(--vessel-border);
}

.sc-empty {
  text-align: center;
  padding: 2rem 1rem;
}

.spin {
  animation: spin 1s linear infinite;
}

@keyframes spin {
  to { transform: rotate(360deg); }
}
</style>
