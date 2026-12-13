<script setup lang="ts">
import { computed } from 'vue'
import { Play } from 'lucide-vue-next'
import type { ContinueWatchingStyle, CornerStyle, NavPosition, UiDensity } from '@/types/vessel'

const props = defineProps<{
  mode: 'appearance' | 'navigation' | 'continue_watching'
  uiStyle?: 'material3' | 'classic'
  density?: UiDensity
  cornerStyle?: CornerStyle
  navPosition?: NavPosition
  cwStyle?: ContinueWatchingStyle
}>()

const radiusPx = computed(() => {
  if (props.cornerStyle === 'sharp') return '3px'
  if (props.cornerStyle === 'pill') return '18px'
  return '10px'
})

const gapPx = computed(() => {
  if (props.density === 'compact') return '4px'
  if (props.density === 'spacious') return '10px'
  return '7px'
})

const cw = computed<ContinueWatchingStyle>(() => ({
  layout: props.cwStyle?.layout ?? 'landscape_backdrop',
  cardSize: props.cwStyle?.cardSize ?? 'medium',
  progressStyle: props.cwStyle?.progressStyle ?? 'thin_line',
  showEpisodeCode: props.cwStyle?.showEpisodeCode ?? true,
  showRemainingTime: props.cwStyle?.showRemainingTime ?? true,
  showPluginBadge: props.cwStyle?.showPluginBadge ?? true,
  showQuickPlayIcon: props.cwStyle?.showQuickPlayIcon ?? true,
}))
</script>

<template>
  <div class="ui-preview-shell" :style="{ '--pv-radius': radiusPx, '--pv-gap': gapPx }">
    <!-- Appearance / Theme / Density / Corner Preview -->
    <div v-if="mode === 'appearance'" class="pv-app-frame">
      <div class="pv-mini-header">
        <span class="pv-dot pv-accent" />
        <span class="pv-bar pv-w-40" />
        <span class="pv-pill" :class="{ 'pv-m3': uiStyle !== 'classic' }" />
      </div>
      <div class="pv-card-grid">
        <div v-for="i in 3" :key="i" class="pv-poster-card">
          <div class="pv-poster-img" />
          <div class="pv-bar pv-w-80" />
          <div class="pv-bar pv-w-50 pv-muted" />
        </div>
      </div>
    </div>

    <!-- Navigation Position Preview -->
    <div
      v-else-if="mode === 'navigation'"
      class="pv-nav-frame"
      :class="`pv-nav-${navPosition || 'left'}`"
    >
      <div class="pv-nav-bar">
        <span class="pv-nav-item pv-accent" />
        <span class="pv-nav-item" />
        <span class="pv-nav-item" />
        <span class="pv-nav-item" />
      </div>
      <div class="pv-nav-body">
        <div class="pv-bar pv-w-50" />
        <div class="pv-card-grid">
          <div class="pv-mini-box" />
          <div class="pv-mini-box" />
          <div class="pv-mini-box" />
        </div>
      </div>
    </div>

    <!-- Continue Watching Card Preview -->
    <div v-else class="pv-cw-wrap">
      <div
        class="pv-cw-card"
        :class="[`pv-cw-${cw.layout}`, `pv-size-${cw.cardSize}`]"
      >
        <div class="pv-cw-thumb">
          <span v-if="cw.showPluginBadge" class="pv-cw-badge">Anthology+</span>
          <span v-if="cw.showQuickPlayIcon" class="pv-cw-play">
            <Play :size="11" fill="currentColor" />
          </span>
          <span v-if="cw.progressStyle === 'percent_badge'" class="pv-cw-pct">64%</span>
          <div
            v-else
            class="pv-cw-progress"
            :class="{ 'pv-cw-thick': cw.progressStyle === 'thick_bar' }"
          >
            <div class="pv-cw-progress-fill" />
          </div>
        </div>
        <div class="pv-cw-meta">
          <div class="pv-bar pv-w-80" />
          <div class="pv-cw-sub">
            <span v-if="cw.showEpisodeCode" class="pv-chip">S01 • B04</span>
            <span v-if="cw.showRemainingTime" class="pv-chip pv-muted-chip">18 dk kaldı</span>
          </div>
        </div>
      </div>
    </div>
  </div>
</template>

<style scoped>
.ui-preview-shell {
  padding: 0.65rem;
  border-radius: var(--pv-radius, 10px);
  background: color-mix(in srgb, var(--vessel-bg-base) 88%, transparent);
  border: 1px solid var(--vessel-border);
  margin: 0.35rem 0 0.5rem;
}

.pv-app-frame {
  display: flex;
  flex-direction: column;
  gap: var(--pv-gap, 7px);
}

.pv-mini-header {
  display: flex;
  align-items: center;
  gap: 0.45rem;
}

.pv-dot {
  width: 9px;
  height: 9px;
  border-radius: 50%;
  background: var(--vessel-border);
}

.pv-accent {
  background: var(--vessel-accent) !important;
}

.pv-bar {
  height: 7px;
  border-radius: 4px;
  background: color-mix(in srgb, var(--vessel-text-primary) 26%, transparent);
}

.pv-muted {
  opacity: 0.55;
}

.pv-w-40 { width: 40%; }
.pv-w-50 { width: 50%; }
.pv-w-80 { width: 80%; }

.pv-pill {
  margin-left: auto;
  width: 34px;
  height: 12px;
  border-radius: 4px;
  background: color-mix(in srgb, var(--vessel-accent) 40%, transparent);
}

.pv-pill.pv-m3 {
  border-radius: 999px;
}

.pv-card-grid {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: var(--pv-gap, 7px);
}

.pv-poster-card {
  display: flex;
  flex-direction: column;
  gap: 4px;
  padding: 5px;
  border-radius: var(--pv-radius, 10px);
  background: var(--vessel-bg-surface);
  border: 1px solid var(--vessel-border);
}

.pv-poster-img {
  height: 36px;
  border-radius: calc(var(--pv-radius, 10px) * 0.65);
  background: linear-gradient(135deg, color-mix(in srgb, var(--vessel-accent) 30%, transparent), var(--vessel-bg-elevated));
}

.pv-nav-frame {
  display: flex;
  gap: 8px;
  min-height: 76px;
}

.pv-nav-left { flex-direction: row; }
.pv-nav-right { flex-direction: row-reverse; }
.pv-nav-top { flex-direction: column; }
.pv-nav-bottom { flex-direction: column-reverse; }

.pv-nav-bar {
  display: flex;
  gap: 5px;
  padding: 5px;
  border-radius: var(--pv-radius, 10px);
  background: var(--vessel-bg-surface);
  border: 1px solid var(--vessel-border);
}

.pv-nav-left .pv-nav-bar,
.pv-nav-right .pv-nav-bar {
  flex-direction: column;
  width: 26px;
  align-items: center;
}

.pv-nav-top .pv-nav-bar,
.pv-nav-bottom .pv-nav-bar {
  flex-direction: row;
  justify-content: center;
}

.pv-nav-item {
  width: 12px;
  height: 12px;
  border-radius: 4px;
  background: var(--vessel-bg-elevated);
}

.pv-nav-body {
  flex: 1;
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.pv-mini-box {
  height: 38px;
  border-radius: var(--pv-radius, 10px);
  background: var(--vessel-bg-surface);
  border: 1px solid var(--vessel-border);
}

.pv-cw-wrap {
  display: flex;
  justify-content: flex-start;
}

.pv-cw-card {
  display: flex;
  flex-direction: column;
  gap: 6px;
  padding: 6px;
  border-radius: var(--pv-radius, 10px);
  background: var(--vessel-bg-surface);
  border: 1px solid var(--vessel-border);
  transition: all 150ms ease;
}

.pv-cw-landscape_backdrop { width: 220px; }
.pv-cw-portrait_poster { width: 128px; }
.pv-cw-compact_strip {
  width: 270px;
  flex-direction: row;
  align-items: center;
}

.pv-size-small { transform: scale(0.9); transform-origin: left center; }
.pv-size-large { transform: scale(1.06); transform-origin: left center; }

.pv-cw-thumb {
  position: relative;
  border-radius: calc(var(--pv-radius, 10px) * 0.7);
  background: linear-gradient(135deg, color-mix(in srgb, var(--vessel-accent) 34%, transparent), var(--vessel-bg-elevated));
  overflow: hidden;
}

.pv-cw-landscape_backdrop .pv-cw-thumb { height: 74px; }
.pv-cw-portrait_poster .pv-cw-thumb { height: 112px; }
.pv-cw-compact_strip .pv-cw-thumb { width: 78px; height: 48px; flex-shrink: 0; }

.pv-cw-badge {
  position: absolute;
  top: 4px;
  left: 4px;
  font-size: 9px;
  padding: 1px 5px;
  border-radius: 4px;
  background: rgba(0, 0, 0, 0.65);
  color: #fff;
}

.pv-cw-play {
  position: absolute;
  inset: 0;
  margin: auto;
  width: 24px;
  height: 24px;
  border-radius: 50%;
  background: rgba(0, 0, 0, 0.6);
  color: #fff;
  display: grid;
  place-items: center;
}

.pv-cw-pct {
  position: absolute;
  right: 4px;
  bottom: 4px;
  font-size: 9px;
  font-weight: 700;
  padding: 1px 5px;
  border-radius: 999px;
  background: var(--vessel-accent);
  color: #111;
}

.pv-cw-progress {
  position: absolute;
  left: 0;
  right: 0;
  bottom: 0;
  height: 3px;
  background: rgba(255, 255, 255, 0.22);
}

.pv-cw-progress.pv-cw-thick {
  height: 6px;
}

.pv-cw-progress-fill {
  width: 64%;
  height: 100%;
  background: var(--vessel-accent);
}

.pv-cw-meta {
  display: flex;
  flex-direction: column;
  gap: 5px;
  flex: 1;
  min-width: 0;
}

.pv-cw-sub {
  display: flex;
  gap: 4px;
  flex-wrap: wrap;
}

.pv-chip {
  font-size: 9.5px;
  padding: 1px 5px;
  border-radius: 4px;
  background: var(--vessel-bg-elevated);
  color: var(--vessel-text-primary);
}

.pv-muted-chip {
  color: var(--vessel-text-muted);
}
</style>
