<script setup lang="ts">
import { computed, onMounted, onUnmounted, ref, shallowRef, watch } from 'vue'
import {
  Bookmark,
  BookmarkCheck,
  CheckCircle2,
  Clock,
  Film,
  PauseCircle,
  Play,
  Star,
  Trash2,
  XCircle,
} from 'lucide-vue-next'
import { isTauriRuntime, vesselApi } from '@/api/vessel'
import { useI18n } from '@/composables/useI18n'
import { useLibraryState } from '@/composables/useLibraryState'
import { enrichedArtworkByKey, pushToast } from '@/composables/useVesselEvents'
import type { CardPreferences, LibraryStatus, MediaSummary } from '@/types/vessel'

const LANDSCAPE_CACHE_MAX = 300
const LANDSCAPE_NEG_TTL_MS = 60_000
const landscapeArtworkCache = new Map<string, { backdrop?: string; logo?: string; expiresAt?: number }>()
const landscapeArtworkPending = new Map<string, Promise<{ backdrop?: string; logo?: string }>>()
let landscapeActiveCount = 0
const landscapeQueue: Array<() => Promise<void>> = []

function getCachedLandscape(key: string): { backdrop?: string; logo?: string } | null {
  const hit = landscapeArtworkCache.get(key)
  if (!hit) return null
  if (hit.expiresAt !== undefined && Date.now() > hit.expiresAt) {
    landscapeArtworkCache.delete(key)
    return null
  }
  // Refresh LRU recency
  landscapeArtworkCache.delete(key)
  landscapeArtworkCache.set(key, hit)
  return hit
}

function setCachedLandscape(key: string, val: { backdrop?: string; logo?: string }, negative = false): void {
  if (landscapeArtworkCache.has(key)) landscapeArtworkCache.delete(key)
  while (landscapeArtworkCache.size >= LANDSCAPE_CACHE_MAX) {
    const oldest = landscapeArtworkCache.keys().next().value
    if (oldest === undefined) break
    landscapeArtworkCache.delete(oldest)
  }
  landscapeArtworkCache.set(
    key,
    negative ? { ...val, expiresAt: Date.now() + LANDSCAPE_NEG_TTL_MS } : val,
  )
}

function enqueueLandscapeFetch(task: () => Promise<void>): void {
  landscapeQueue.push(task)
  drainLandscapeQueue()
}

function drainLandscapeQueue(): void {
  while (landscapeActiveCount < 3 && landscapeQueue.length > 0) {
    const next = landscapeQueue.shift()!
    landscapeActiveCount += 1
    next().finally(() => {
      landscapeActiveCount -= 1
      drainLandscapeQueue()
    })
  }
}

const props = defineProps<{
  item: MediaSummary
  cards: CardPreferences
}>()

const emit = defineEmits<{
  open: [pluginId: string, nativeId: string]
}>()

const { t, currentLang } = useI18n()
const { getMediaStatus, setMediaStatus, removeMediaStatus } = useLibraryState()

const imgRef = ref<HTMLImageElement | null>(null)
const cardRootRef = ref<HTMLElement | null>(null)
const imgLoaded = shallowRef(false)
const menuOpen = shallowRef(false)
const resolvedBackdrop = shallowRef<string>('')
const resolvedLogo = shallowRef<string>('')
const backdropFailed = shallowRef(false)
const logoFailed = shallowRef(false)
let visibilityObserver: IntersectionObserver | null = null
let isCardMounted = false
let isCardVisible = false
let artworkRequestGen = 0

const isLandscape = computed(() =>
  props.cards.aspectRatio === 'classic_4x3' ||
  props.cards.aspectRatio === 'wide_16x9' ||
  props.cards.aspectRatio === 'cinema_21x9',
)

const artworkKey = computed(() =>
  props.item.pluginId ? `${props.item.pluginId}:${props.item.nativeId}` : '',
)

const liveArtwork = computed(() =>
  artworkKey.value ? enrichedArtworkByKey.value[artworkKey.value] : undefined,
)

const effectiveImageSrc = computed(() => {
  if (!isLandscape.value) return props.item.poster || ''
  if (!backdropFailed.value) {
    const bd = props.item.backdrop || liveArtwork.value?.backdrop || resolvedBackdrop.value
    if (bd) return bd
  }
  return props.item.poster || ''
})

const effectiveLogoSrc = computed(() => {
  if (props.item.type === 'live' || logoFailed.value) return ''
  return props.item.logo || liveArtwork.value?.logo || resolvedLogo.value || ''
})

function handleBackdropError(): void {
  if (isLandscape.value && !backdropFailed.value && props.item.poster && effectiveImageSrc.value !== props.item.poster) {
    backdropFailed.value = true
    return
  }
  imgLoaded.value = true
}

function maybeFetchLandscapeArtwork(): void {
  if (!isCardMounted || !isCardVisible) return
  if (!isTauriRuntime() || !props.item.pluginId || props.item.type === 'live') return
  const hasLogo = Boolean(props.item.logo || liveArtwork.value?.logo)
  const hasBackdrop = Boolean(props.item.backdrop || liveArtwork.value?.backdrop)
  const needsFetch = isLandscape.value ? (!hasBackdrop || !hasLogo) : !hasLogo
  if (!needsFetch) return
  const key = `${props.item.pluginId}:${props.item.nativeId}`
  const cached = getCachedLandscape(key)
  if (cached) {
    if (cached.backdrop && !resolvedBackdrop.value) resolvedBackdrop.value = cached.backdrop
    if (cached.logo && !resolvedLogo.value) resolvedLogo.value = cached.logo
    return
  }
  const gen = artworkRequestGen
  const existing = landscapeArtworkPending.get(key)
  if (existing) {
    void existing.then((entry) => {
      if (!isCardMounted || gen !== artworkRequestGen) return
      if (entry.backdrop) resolvedBackdrop.value = entry.backdrop
      if (entry.logo) resolvedLogo.value = entry.logo
    })
    return
  }
  const promise = new Promise<{ backdrop?: string; logo?: string }>((resolve) => {
    enqueueLandscapeFetch(async () => {
      if (!isCardMounted || gen !== artworkRequestGen) {
        resolve({})
        return
      }
      try {
        const detail = await vesselApi.getDetailsWithEnrichment(
          props.item.pluginId!,
          props.item.nativeId,
          currentLang.value,
        )
        const entry = {
          backdrop: detail.backdrop || undefined,
          logo: detail.logo || undefined,
        }
        setCachedLandscape(key, entry, !entry.backdrop && !entry.logo)
        resolve(entry)
      } catch {
        setCachedLandscape(key, {}, true)
        resolve({})
      } finally {
        landscapeArtworkPending.delete(key)
      }
    })
  })
  landscapeArtworkPending.set(key, promise)
  void promise.then((entry) => {
    if (!isCardMounted || gen !== artworkRequestGen) return
    if (entry.backdrop) resolvedBackdrop.value = entry.backdrop
    if (entry.logo) resolvedLogo.value = entry.logo
  })
}

function attachVisibilityObserver(): void {
  visibilityObserver?.disconnect()
  visibilityObserver = null
  if (props.item.type === 'live' || !cardRootRef.value || typeof IntersectionObserver === 'undefined') return
  visibilityObserver = new IntersectionObserver(
    (entries) => {
      if (entries.some((e) => e.isIntersecting)) {
        isCardVisible = true
        maybeFetchLandscapeArtwork()
        visibilityObserver?.disconnect()
        visibilityObserver = null
      }
    },
    { rootMargin: '180px' },
  )
  visibilityObserver.observe(cardRootRef.value)
}

watch(
  () => [props.item.pluginId, props.item.nativeId, props.item.poster, props.item.backdrop, props.item.logo, props.cards.aspectRatio],
  () => {
    artworkRequestGen += 1
    imgLoaded.value = false
    backdropFailed.value = false
    logoFailed.value = false
    resolvedBackdrop.value = ''
    resolvedLogo.value = ''
    if (isCardVisible) {
      maybeFetchLandscapeArtwork()
    } else {
      attachVisibilityObserver()
    }
  },
)

function handleDocPointerDown(ev: PointerEvent): void {
  const target = ev.target as Node | null
  if (cardRootRef.value && target && !cardRootRef.value.contains(target)) {
    menuOpen.value = false
  }
}

watch(menuOpen, (open) => {
  if (open) {
    window.addEventListener('pointerdown', handleDocPointerDown)
  } else {
    window.removeEventListener('pointerdown', handleDocPointerDown)
  }
})

onMounted(() => {
  isCardMounted = true
  if (imgRef.value?.complete && imgRef.value.naturalWidth > 0) {
    imgLoaded.value = true
  }
  attachVisibilityObserver()
})

onUnmounted(() => {
  isCardMounted = false
  artworkRequestGen += 1
  window.removeEventListener('pointerdown', handleDocPointerDown)
  visibilityObserver?.disconnect()
  visibilityObserver = null
})

const ratioClass = computed(() => {
  switch (props.cards.aspectRatio) {
    case 'portrait_3x4':
      return 'ratio-3x4'
    case 'portrait_4x5':
      return 'ratio-4x5'
    case 'square':
      return 'ratio-square'
    case 'classic_4x3':
      return 'ratio-4x3'
    case 'wide_16x9':
      return 'ratio-wide'
    case 'cinema_21x9':
      return 'ratio-21x9'
    default:
      return 'ratio-poster'
  }
})

const ratingText = computed(() =>
  props.item.rating !== undefined ? props.item.rating.toFixed(1) : null,
)

const currentStatus = computed<LibraryStatus | null>(() =>
  getMediaStatus(props.item.pluginId, props.item.nativeId),
)

const STATUS_OPTIONS: Array<{ value: LibraryStatus; key: string }> = [
  { value: 'watching', key: 'library.watching' },
  { value: 'plan_to_watch', key: 'library.plan_to_watch' },
  { value: 'completed', key: 'library.completed' },
  { value: 'on_hold', key: 'library.on_hold' },
  { value: 'dropped', key: 'library.dropped' },
]

function handleOpen(): void {
  menuOpen.value = false
  if (!props.item.pluginId) return
  emit('open', props.item.pluginId, props.item.nativeId)
}

function handleMiddleClick(): void {
  // Tab strip removed; middle-click no longer opens background tabs.
}

function toggleStatusMenu(): void {
  if (!props.item.pluginId || props.item.type === 'live') return
  menuOpen.value = !menuOpen.value
}

async function pickStatus(status: LibraryStatus): Promise<void> {
  if (!props.item.pluginId) return
  menuOpen.value = false
  try {
    await setMediaStatus({
      pluginId: props.item.pluginId,
      nativeId: props.item.nativeId,
      mediaType: props.item.type,
      isAnime: props.item.isAnime,
      title: props.item.title,
      posterUrl: props.item.poster,
      year: props.item.year,
      status,
    })
    pushToast('info', `${props.item.title} · ${t(`library.${status}`)}`)
  } catch (err) {
    pushToast('error', String(err))
  }
}

async function clearStatus(): Promise<void> {
  if (!props.item.pluginId) return
  menuOpen.value = false
  try {
    await removeMediaStatus(props.item.pluginId, props.item.nativeId)
  } catch (err) {
    pushToast('error', String(err))
  }
}
</script>

<template>
  <div
    ref="cardRootRef"
    role="button"
    tabindex="0"
    class="nuvio-card"
    :class="{ 'has-open-menu': menuOpen }"
    :aria-label="`Open ${item.title}`"
    @click="handleOpen()"
    @contextmenu.prevent="toggleStatusMenu"
    @auxclick.middle.prevent="handleMiddleClick"
    @keydown.enter.self="handleOpen()"
    @keydown.space.prevent.self="handleOpen()"
  >
    <div class="card-stage">
      <div class="poster-frame" :class="ratioClass">
        <div v-if="effectiveImageSrc && !imgLoaded" class="v-skeleton poster-shimmer" aria-hidden="true" />
        <img
          v-if="effectiveImageSrc"
          ref="imgRef"
          :src="effectiveImageSrc"
          :alt="item.title"
          :width="isLandscape ? 480 : 300"
          :height="isLandscape ? 270 : 450"
          loading="lazy"
          decoding="async"
          class="poster-img"
          :class="{ 'is-loaded': imgLoaded }"
          @load="imgLoaded = true"
          @error="handleBackdropError"
        />
        <div v-else class="poster-fallback" aria-hidden="true">
          <Film :size="30" />
        </div>

        <span class="poster-sheen" aria-hidden="true" />

        <div class="landscape-scrim" :class="{ 'is-portrait-scrim': !isLandscape }" aria-hidden="true" />
        <div class="landscape-brand" :class="{ 'is-portrait-brand': !isLandscape }">
          <img
            v-if="effectiveLogoSrc"
            :src="effectiveLogoSrc"
            :alt="item.title"
            class="landscape-logo"
            loading="lazy"
            decoding="async"
            @error="logoFailed = true"
          />
          <span v-else class="landscape-title">{{ item.title }}</span>
        </div>

        <div class="poster-overlay" aria-hidden="true">
          <span class="nuvio-play-pill">
            <Play :size="16" fill="currentColor" />
          </span>
        </div>

        <span v-if="cards.showRating && ratingText" class="rating-chip">
          <Star :size="11" fill="currentColor" aria-hidden="true" /> {{ ratingText }}
        </span>
      </div>

      <div v-if="item.pluginId && item.type !== 'live'" class="quick-status-wrap" @click.stop>
        <button
          type="button"
          class="quick-status-btn"
          :class="{ 'has-status': Boolean(currentStatus), [`status-${currentStatus}`]: Boolean(currentStatus) }"
          :title="currentStatus ? t(`library.${currentStatus}`) : t('media.quick_status')"
          :aria-label="currentStatus ? t(`library.${currentStatus}`) : t('media.quick_status')"
          @click.stop="toggleStatusMenu"
        >
          <CheckCircle2 v-if="currentStatus === 'completed'" :size="14" aria-hidden="true" />
          <BookmarkCheck v-else-if="currentStatus === 'watching'" :size="14" aria-hidden="true" />
          <Clock v-else-if="currentStatus === 'plan_to_watch'" :size="14" aria-hidden="true" />
          <PauseCircle v-else-if="currentStatus === 'on_hold'" :size="14" aria-hidden="true" />
          <XCircle v-else-if="currentStatus === 'dropped'" :size="14" aria-hidden="true" />
          <Bookmark v-else :size="14" aria-hidden="true" />
        </button>

        <Transition name="modal-pop">
          <div v-if="menuOpen" class="quick-status-menu" role="menu">
            <button
              v-for="opt in STATUS_OPTIONS"
              :key="opt.value"
              type="button"
              role="menuitem"
              class="qs-item"
              :class="{ 'is-active': currentStatus === opt.value }"
              @click.stop="pickStatus(opt.value)"
            >
              <span>{{ t(opt.key) }}</span>
            </button>
            <button
              v-if="currentStatus"
              type="button"
              role="menuitem"
              class="qs-item qs-danger"
              @click.stop="clearStatus"
            >
              <Trash2 :size="12" aria-hidden="true" />
              <span>{{ t('common.remove') }}</span>
            </button>
          </div>
        </Transition>
      </div>
    </div>
  </div>
</template>

<style scoped>
/* Nuvio clean frameless poster cards with crisp focus/hover halo */
.nuvio-card {
  position: relative;
  display: flex;
  flex-direction: column;
  gap: 0.55rem;
  width: 100%;
  padding: 0;
  border: none;
  background: transparent;
  text-align: left;
  cursor: pointer;
}

.nuvio-card.has-open-menu {
  z-index: 40;
}

.card-stage {
  position: relative;
  width: 100%;
}

.quick-status-wrap {
  position: absolute;
  top: 0.45rem;
  right: 0.45rem;
  z-index: 6;
}

.quick-status-btn {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 30px;
  height: 30px;
  border-radius: 999px;
  border: 1px solid rgba(255, 255, 255, 0.22);
  background: rgba(10, 11, 16, 0.9);
  color: #f8fafc;
  cursor: pointer;
  opacity: 0.84;
  transition:
    opacity 0.18s ease,
    transform 0.18s ease,
    background 0.18s ease,
    border-color 0.18s ease;
}

.nuvio-card:hover .quick-status-btn,
.quick-status-btn.has-status,
.quick-status-btn:focus-visible {
  opacity: 1;
}

.quick-status-btn:hover {
  transform: scale(1.08);
  border-color: var(--vessel-accent);
}

.quick-status-btn.has-status {
  background: color-mix(in srgb, var(--vessel-accent) 88%, #090b10);
  border-color: rgba(255, 255, 255, 0.35);
}

.quick-status-btn.status-completed {
  background: color-mix(in srgb, var(--vessel-success) 88%, #090b10);
}

.quick-status-btn.status-dropped {
  background: color-mix(in srgb, var(--vessel-danger) 86%, #090b10);
}

.landscape-scrim {
  position: absolute;
  inset: 0;
  pointer-events: none;
  background: linear-gradient(
    180deg,
    rgba(0, 0, 0, 0.06) 0%,
    rgba(0, 0, 0, 0.14) 40%,
    rgba(0, 0, 0, 0.78) 100%
  );
  z-index: 1;
}

.landscape-scrim.is-portrait-scrim {
  background: linear-gradient(
    180deg,
    rgba(0, 0, 0, 0) 42%,
    rgba(0, 0, 0, 0.28) 62%,
    rgba(0, 0, 0, 0.88) 100%
  );
}

.landscape-brand {
  position: absolute;
  left: 0.75rem;
  right: 0.75rem;
  bottom: 0.65rem;
  z-index: 2;
  display: flex;
  align-items: flex-end;
  pointer-events: none;
}

.landscape-brand.is-portrait-brand {
  left: 0.55rem;
  right: 0.55rem;
  bottom: 0.55rem;
}

.landscape-logo {
  display: block;
  max-width: 72%;
  max-height: 44px;
  width: auto;
  height: auto;
  object-fit: contain;
  object-position: left bottom;
  filter: drop-shadow(0 3px 10px rgba(0, 0, 0, 0.7));
}

.landscape-brand.is-portrait-brand .landscape-logo {
  max-width: 86%;
  max-height: 38px;
}

.landscape-title {
  color: #fff;
  font-size: 0.92rem;
  font-weight: 750;
  line-height: 1.18;
  text-shadow: 0 2px 10px rgba(0, 0, 0, 0.8);
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
}

.landscape-brand.is-portrait-brand .landscape-title {
  font-size: 0.82rem;
}

.quick-status-menu {
  position: absolute;
  top: calc(100% + 0.35rem);
  right: 0;
  min-width: 148px;
  padding: 0.32rem;
  border-radius: 12px;
  background: var(--vessel-surface-elevated);
  border: 1px solid var(--vessel-border);
  box-shadow: 0 14px 32px rgba(0, 0, 0, 0.45);
  display: flex;
  flex-direction: column;
  gap: 0.15rem;
  z-index: 60;
}

.qs-item {
  width: 100%;
  display: flex;
  align-items: center;
  gap: 0.4rem;
  padding: 0.38rem 0.55rem;
  border: none;
  border-radius: 8px;
  background: transparent;
  color: var(--vessel-text-primary);
  font-size: 0.78rem;
  font-weight: 550;
  text-align: left;
  cursor: pointer;
}

.qs-item:hover {
  background: color-mix(in srgb, var(--vessel-accent) 16%, transparent);
}

.qs-item.is-active {
  background: color-mix(in srgb, var(--vessel-accent) 26%, transparent);
  color: var(--vessel-accent);
  font-weight: 700;
}

.qs-item.qs-danger {
  color: var(--vessel-danger);
  border-top: 1px solid var(--vessel-border);
  margin-top: 0.1rem;
  padding-top: 0.42rem;
  border-radius: 0 0 8px 8px;
}

.poster-frame {
  position: relative;
  width: 100%;
  overflow: clip;
  border-radius: var(--vessel-radius);
  background: var(--vessel-surface-card);
  border: 1px solid var(--vessel-border);
  transition:
    transform var(--vessel-duration-fast) var(--vessel-ease),
    border-color var(--vessel-duration-fast) ease;
}

.nuvio-card:hover .poster-frame,
.nuvio-card:focus-visible .poster-frame {
  transform: translateY(-4px);
  border-color: color-mix(in srgb, var(--vessel-accent) 72%, var(--vessel-border-strong));
  box-shadow: 0 14px 30px rgba(0, 0, 0, 0.36);
}

.poster-sheen {
  display: none;
}

.ratio-poster {
  aspect-ratio: 2 / 3;
}

.ratio-3x4 {
  aspect-ratio: 3 / 4;
}

.ratio-4x5 {
  aspect-ratio: 4 / 5;
}

.ratio-square {
  aspect-ratio: 1 / 1;
}

.ratio-4x3 {
  aspect-ratio: 4 / 3;
}

.ratio-wide {
  aspect-ratio: 16 / 9;
}

.ratio-21x9 {
  aspect-ratio: 21 / 9;
}

.poster-shimmer {
  position: absolute;
  inset: 0;
  z-index: 1;
  border-radius: 0;
  border: none;
}

.poster-shimmer::after {
  animation: none;
  display: none;
}

.poster-img {
  width: 100%;
  height: 100%;
  object-fit: cover;
  display: block;
  opacity: 0;
  transition:
    opacity 180ms ease,
    transform 240ms var(--vessel-ease);
}

.poster-img.is-loaded {
  opacity: 1;
}

.nuvio-card:hover .poster-img {
  transform: scale(1.03);
}

.poster-fallback {
  width: 100%;
  height: 100%;
  display: flex;
  align-items: center;
  justify-content: center;
  color: var(--vessel-text-muted);
}

.poster-overlay {
  position: absolute;
  inset: 0;
  display: flex;
  align-items: center;
  justify-content: center;
  background: linear-gradient(180deg, transparent 40%, rgba(10, 11, 16, 0.72) 100%);
  opacity: 0;
  transition: opacity 0.2s ease;
}

.nuvio-card:hover .poster-overlay,
.nuvio-card:focus-visible .poster-overlay {
  opacity: 1;
}

.nuvio-play-pill {
  width: 44px;
  height: 44px;
  border-radius: 999px;
  display: flex;
  align-items: center;
  justify-content: center;
  background: var(--vessel-accent);
  color: var(--vessel-btn-primary-fg);
  transform: scale(0.88);
  transition: transform 160ms var(--vessel-ease);
}

.nuvio-card:hover .nuvio-play-pill,
.nuvio-card:focus-visible .nuvio-play-pill {
  transform: scale(1);
}

.rating-chip {
  position: absolute;
  top: 0.45rem;
  left: 0.45rem;
  display: inline-flex;
  align-items: center;
  gap: 0.25rem;
  padding: 0.18rem 0.52rem;
  border-radius: 999px;
  font-size: 0.74rem;
  font-weight: 700;
  color: var(--vessel-warning);
  background: rgba(10, 11, 16, 0.86);
  border: 1px solid rgba(255, 255, 255, 0.12);
  font-variant-numeric: tabular-nums;
}

.card-caption {
  display: flex;
  flex-direction: column;
  gap: 0.15rem;
  padding: 0 0.1rem;
  min-width: 0;
}

.card-title {
  font-size: 0.9rem;
  font-weight: 600;
  line-height: 1.3;
  display: -webkit-box;
  -webkit-line-clamp: 1;
  line-clamp: 1;
  -webkit-box-orient: vertical;
  overflow: clip;
}

.card-meta {
  display: flex;
  gap: 0.3rem;
  font-size: 0.78rem;
  text-transform: capitalize;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
  font-variant-numeric: tabular-nums;
}
</style>
