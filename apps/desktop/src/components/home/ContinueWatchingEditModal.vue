<script setup lang="ts">
import { computed, onMounted, onUnmounted, ref, shallowRef, watch } from 'vue'
import { CheckCircle2, Trash2, X } from 'lucide-vue-next'
import { vesselApi } from '@/api/vessel'
import { useI18n } from '@/composables/useI18n'
import { useUiPreferences } from '@/composables/useUiPreferences'
import { pushToast } from '@/composables/useVesselEvents'
import type {
  ContinueWatchingEntry,
  Episode,
  PlaybackProgress,
} from '@/types/vessel'

const props = defineProps<{
  entry: ContinueWatchingEntry | null
}>()

const emit = defineEmits<{
  close: []
  saved: [entries: ContinueWatchingEntry[]]
  remove: [entry: ContinueWatchingEntry]
}>()

const { t, currentLang } = useI18n()
const { uiPreferences } = useUiPreferences()

const cwEditEpisodes = ref<Episode[]>([])
const cwEditProgressRows = ref<PlaybackProgress[]>([])
const cwEditLoadingEps = shallowRef(false)
const cwEditSaving = shallowRef(false)
const cwEditSeason = shallowRef(1)
const cwEditEpisode = shallowRef(1)
const cwEditStreamId = shallowRef('')
const cwEditEpTitle = shallowRef('')
const cwEditWatchedMin = shallowRef(0)
const cwEditDurationMs = shallowRef(24 * 60_000)
const cwEditDurationMin = computed(() => Math.max(1, Math.round(cwEditDurationMs.value / 60_000)))
const cwEditPercent = shallowRef(0)

function applyEpisodeTimingFromProgress(season: number, episode: number, streamId: string): void {
  const entry = props.entry
  if (!entry) return
  const matched =
    cwEditProgressRows.value.find((p) => streamId && p.streamId === streamId) ??
    cwEditProgressRows.value.find((p) => p.season === season && p.episode === episode)

  const fallbackDurMs =
    cwEditProgressRows.value.find((p) => p.durationMs > 60_000)?.durationMs ??
    (entry.durationMs > 60_000 ? entry.durationMs : entry.mediaType === 'movie' ? 110 * 60_000 : 24 * 60_000)

  const durMs = matched && matched.durationMs > 60_000 ? matched.durationMs : fallbackDurMs
  const posMs = matched ? matched.positionMs : streamId === entry.streamId ? entry.positionMs : 0
  cwEditDurationMs.value = durMs
  const maxMin = Math.max(1, Math.round(durMs / 60_000))
  cwEditWatchedMin.value = Math.min(maxMin, Math.max(0, Math.round(posMs / 60_000)))
  cwEditPercent.value =
    durMs > 0 ? Math.min(99, Math.max(0, Math.round((posMs / durMs) * 100))) : 0
}

watch(
  () => props.entry,
  async (entry) => {
    if (!entry) return
    cwEditEpisodes.value = []
    cwEditProgressRows.value = []
    cwEditSeason.value = entry.season || 1
    cwEditEpisode.value = entry.episode || 1
    cwEditStreamId.value = entry.streamId
    cwEditEpTitle.value = entry.episodeTitle ?? ''
    applyEpisodeTimingFromProgress(entry.season, entry.episode, entry.streamId)

    cwEditLoadingEps.value = true
    try {
      const [detail, progRows] = await Promise.all([
        entry.mediaType !== 'movie'
          ? vesselApi.getDetailsWithEnrichment(
              entry.media.pluginId,
              entry.media.nativeId,
              currentLang.value,
            )
          : Promise.resolve(null),
        vesselApi.listMediaWatchProgress(entry.media.pluginId, entry.media.nativeId).catch(() => []),
      ])
      if (
        props.entry?.media.pluginId === entry.media.pluginId &&
        props.entry?.media.nativeId === entry.media.nativeId
      ) {
        cwEditProgressRows.value = progRows
        if (detail) {
          cwEditEpisodes.value = detail.episodes
        }
        applyEpisodeTimingFromProgress(cwEditSeason.value, cwEditEpisode.value, cwEditStreamId.value)
      }
    } catch {
      // Allow manual editing if plugin details fail
    } finally {
      cwEditLoadingEps.value = false
    }
  },
  { immediate: true },
)

function onCwEpisodeSelect(streamId: string): void {
  const picked = cwEditEpisodes.value.find((e) => e.streamId === streamId)
  if (!picked) return
  cwEditStreamId.value = picked.streamId
  cwEditSeason.value = picked.season
  cwEditEpisode.value = picked.episode
  cwEditEpTitle.value = picked.title ?? ''
  applyEpisodeTimingFromProgress(picked.season, picked.episode, picked.streamId)
}

function onCwManualCoordChange(): void {
  const matchedEp = cwEditEpisodes.value.find(
    (e) => e.season === Number(cwEditSeason.value) && e.episode === Number(cwEditEpisode.value),
  )
  if (matchedEp) {
    cwEditStreamId.value = matchedEp.streamId
    cwEditEpTitle.value = matchedEp.title ?? ''
  }
  applyEpisodeTimingFromProgress(
    Number(cwEditSeason.value) || 1,
    Number(cwEditEpisode.value) || 1,
    cwEditStreamId.value,
  )
}

function onCwPercentInput(pct: number): void {
  cwEditPercent.value = pct
  cwEditWatchedMin.value = Math.round((cwEditDurationMin.value * pct) / 100)
}

function onCwMinutesInput(): void {
  const dur = cwEditDurationMin.value
  const watched = Math.max(0, Math.min(dur, Number(cwEditWatchedMin.value) || 0))
  cwEditWatchedMin.value = watched
  cwEditPercent.value = Math.min(99, Math.round((watched / dur) * 100))
}

async function saveCwEdit(markCompleted = false): Promise<void> {
  const entry = props.entry
  if (!entry || cwEditSaving.value) return
  cwEditSaving.value = true
  try {
    const durMs = Math.max(60_000, cwEditDurationMs.value)
    const rawPosMs = markCompleted
      ? durMs
      : Math.min(durMs, Math.max(10_000, Math.round((cwEditDurationMs.value * cwEditPercent.value) / 100)))
    const matchedEp = cwEditEpisodes.value.find(
      (e) =>
        e.streamId === cwEditStreamId.value ||
        (e.season === Number(cwEditSeason.value) && e.episode === Number(cwEditEpisode.value)),
    )
    const season = entry.mediaType === 'movie' ? entry.season : Math.max(0, Number(cwEditSeason.value) || 1)
    const episode = entry.mediaType === 'movie' ? entry.episode : Math.max(0, Number(cwEditEpisode.value) || 1)

    await vesselApi.recordProgress({
      media: entry.media,
      streamId: matchedEp?.streamId ?? cwEditStreamId.value ?? entry.streamId,
      canonicalId: entry.canonicalId,
      season,
      episode,
      absoluteEpisode: matchedEp?.absoluteEpisode ?? entry.absoluteEpisode,
      title: entry.title,
      posterUrl: entry.poster,
      backdropUrl: entry.backdrop,
      episodeTitle: matchedEp?.title ?? (cwEditEpTitle.value || entry.episodeTitle),
      positionMs: rawPosMs,
      durationMs: durMs,
      completed: markCompleted,
      lastWatchedAt: new Date().toISOString(),
    })

    const updated = await vesselApi.listContinueWatching(
      uiPreferences.value.home.continueWatchingLimit || 12,
    )
    emit('saved', updated)
    emit('close')
    pushToast('info', `${entry.title} · ${t('common.save')}`)
  } catch (err) {
    pushToast('error', String(err))
  } finally {
    cwEditSaving.value = false
  }
}

function removeCwFromEditor(): void {
  if (!props.entry) return
  emit('remove', props.entry)
}

function handleKeydown(ev: KeyboardEvent): void {
  if (!props.entry) return
  if (ev.key === 'Escape') {
    ev.stopPropagation()
    emit('close')
  }
}

onMounted(() => {
  window.addEventListener('keydown', handleKeydown)
})

onUnmounted(() => {
  window.removeEventListener('keydown', handleKeydown)
})
</script>

<template>
  <Teleport to="body">
    <Transition name="modal-pop">
      <div
        v-if="entry"
        class="home-modal-backdrop"
        role="dialog"
        aria-modal="true"
        :aria-label="t('home.edit_cw')"
        @click.self="emit('close')"
      >
        <div class="v-card cw-editor-modal">
          <div class="picker-head">
            <div>
              <h3 class="picker-title">{{ t('home.edit_cw') }}</h3>
              <p class="v-muted picker-sub">{{ entry.title }}</p>
            </div>
            <button
              type="button"
              class="v-btn v-btn-icon"
              :aria-label="t('common.close')"
              @click="emit('close')"
            >
              <X :size="16" aria-hidden="true" />
            </button>
          </div>

          <div class="cw-edit-body">
            <template v-if="entry.mediaType !== 'movie'">
              <div v-if="cwEditEpisodes.length" class="cw-field">
                <label class="cw-label">{{ t('home.cw_episode') }}</label>
                <select
                  :value="cwEditStreamId"
                  class="v-select"
                  @change="onCwEpisodeSelect(($event.target as HTMLSelectElement).value)"
                >
                  <option
                    v-for="ep in cwEditEpisodes"
                    :key="ep.streamId"
                    :value="ep.streamId"
                  >
                    S{{ ep.season }} · E{{ ep.episode }}
                    <template v-if="ep.title"> — {{ ep.title }}</template>
                  </option>
                </select>
              </div>

              <div class="cw-row-2">
                <label class="cw-field">
                  <span class="cw-label">{{ t('home.cw_season') }}</span>
                  <input
                    v-model.number="cwEditSeason"
                    type="number"
                    min="0"
                    class="v-input"
                    @change="onCwManualCoordChange"
                  />
                </label>
                <label class="cw-field">
                  <span class="cw-label">{{ t('home.cw_ep_num') }}</span>
                  <input
                    v-model.number="cwEditEpisode"
                    type="number"
                    min="0"
                    class="v-input"
                    @change="onCwManualCoordChange"
                  />
                </label>
              </div>
            </template>

            <div class="cw-field">
              <div class="cw-label-row">
                <span class="cw-label">{{ t('home.cw_progress') }}</span>
                <strong>{{ cwEditPercent }}%</strong>
              </div>
              <input
                type="range"
                min="0"
                max="95"
                step="1"
                :value="cwEditPercent"
                class="cw-slider"
                @input="onCwPercentInput(Number(($event.target as HTMLInputElement).value))"
              />
            </div>

            <div class="cw-row-2 cw-time-row">
              <label class="cw-field">
                <span class="cw-label">{{ t('home.cw_watched_min') }}</span>
                <input
                  v-model.number="cwEditWatchedMin"
                  type="number"
                  min="0"
                  :max="cwEditDurationMin"
                  class="v-input"
                  @input="onCwMinutesInput"
                />
              </label>
              <div class="cw-field">
                <span class="cw-label">{{ t('home.cw_duration_min') }}</span>
                <div class="v-input cw-readonly-dur">{{ cwEditDurationMin }} min</div>
              </div>
            </div>
          </div>

          <div class="cw-edit-foot">
            <button
              type="button"
              class="v-btn v-btn-danger v-btn-sm"
              :disabled="cwEditSaving"
              @click="removeCwFromEditor"
            >
              <Trash2 :size="14" aria-hidden="true" /> {{ t('common.remove') }}
            </button>
            <div class="cw-foot-right">
              <button
                type="button"
                class="v-btn v-btn-sm"
                :disabled="cwEditSaving"
                @click="saveCwEdit(true)"
              >
                <CheckCircle2 :size="14" aria-hidden="true" /> {{ t('home.cw_mark_done') }}
              </button>
              <button
                type="button"
                class="v-btn v-btn-primary v-btn-sm"
                :disabled="cwEditSaving"
                @click="saveCwEdit(false)"
              >
                {{ cwEditSaving ? t('common.loading') : t('common.save') }}
              </button>
            </div>
          </div>
        </div>
      </div>
    </Transition>
  </Teleport>
</template>

<style scoped>
.home-modal-backdrop {
  position: fixed;
  inset: 0;
  z-index: 95;
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 1.5rem;
  background: rgba(6, 7, 12, 0.86);
}

.picker-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 1rem;
}

.picker-title {
  margin: 0;
  font-size: 1.12rem;
}

.picker-sub {
  margin: 0.2rem 0 0;
  font-size: 0.84rem;
}

.cw-editor-modal {
  width: min(500px, 100%);
  display: flex;
  flex-direction: column;
  gap: 1rem;
  background: var(--vessel-bg-surface);
}

.cw-edit-body {
  display: flex;
  flex-direction: column;
  gap: 0.85rem;
}

.cw-row-2 {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 0.75rem;
}

.cw-field {
  display: flex;
  flex-direction: column;
  gap: 0.35rem;
}

.cw-label-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.cw-label {
  font-size: 0.8rem;
  font-weight: 650;
  color: var(--vessel-text-muted);
}

.cw-slider {
  width: 100%;
  accent-color: var(--vessel-accent);
  cursor: pointer;
}

.cw-readonly-dur {
  display: flex;
  align-items: center;
  color: var(--vessel-text-muted);
  cursor: default;
  opacity: 0.85;
}

.cw-edit-foot {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 0.75rem;
  flex-wrap: wrap;
  padding-top: 0.75rem;
  border-top: 1px solid var(--vessel-border);
}

.cw-foot-right {
  display: flex;
  align-items: center;
  gap: 0.5rem;
}
</style>
