<script setup lang="ts">
import { onMounted, onUnmounted, ref } from 'vue'

const emit = defineEmits<{
  done: []
}>()

const overlayRef = ref<HTMLElement | null>(null)
const canvasRef = ref<HTMLCanvasElement | null>(null)

let rafId = 0

const clamp01 = (v: number): number => Math.max(0, Math.min(1, v))
const lerp = (a: number, b: number, t: number): number => a + (b - a) * t
const easeOutCubic = (t: number): number => 1 - Math.pow(1 - t, 3)
const easeInOutCubic = (t: number): number =>
  t < 0.5 ? 4 * t * t * t : 1 - Math.pow(-2 * t + 2, 3) / 2

function readCssColor(name: string, fallback: string): string {
  if (typeof window === 'undefined') return fallback
  const val = getComputedStyle(document.documentElement).getPropertyValue(name).trim()
  return val || fallback
}

function withAlpha(color: string, alpha: number): string {
  const a = clamp01(alpha)
  if (color.startsWith('#')) {
    const hex = color.slice(1)
    const full = hex.length === 3 ? hex.split('').map((c) => c + c).join('') : hex
    const n = parseInt(full.slice(0, 6), 16)
    if (Number.isFinite(n)) {
      return `rgba(${(n >> 16) & 255}, ${(n >> 8) & 255}, ${n & 255}, ${a})`
    }
  }
  return color
}

onMounted(() => {
  const prefersReduced =
    typeof window !== 'undefined' &&
    window.matchMedia?.('(prefers-reduced-motion: reduce)').matches

  const canvas = canvasRef.value
  const ctx = canvas?.getContext('2d')
  if (!canvas || !ctx) {
    emit('done')
    return
  }

  const dpr = Math.min(window.devicePixelRatio || 1, 2)
  const cssW = 420
  const cssH = 260
  canvas.width = Math.round(cssW * dpr)
  canvas.height = Math.round(cssH * dpr)
  ctx.setTransform(dpr, 0, 0, dpr, 0, 0)

  const accent = readCssColor('--vessel-accent', '#cba6f7')
  const secondary = readCssColor('--vessel-accent-secondary', '#89b4fa')
  const primary = readCssColor('--vessel-text-primary', '#eef1fa')
  const muted = readCssColor('--vessel-text-muted', '#6c7086')

  const duration = prefersReduced ? 550 : 2800
  const start = performance.now()

  const traceExactV = (s: number) => {
    ctx.beginPath()
    ctx.moveTo(3.5 * s, 12.0 * s)
    ctx.lineTo(12.0 * s, 20.8 * s)
    ctx.lineTo(20.5 * s, 12.0 * s)
    ctx.lineTo(16.2 * s, 12.0 * s)
    ctx.lineTo(12.0 * s, 16.4 * s)
    ctx.lineTo(7.8 * s, 12.0 * s)
    ctx.closePath()
  }

  const drawContainer = (s: number, x: number, y: number, cw: number, ch: number, col: string, a: number, dy = 0) => {
    if (a <= 0.01) return
    ctx.save()
    ctx.globalAlpha = clamp01(a)
    ctx.fillStyle = col
    ctx.beginPath()
    ctx.roundRect(x * s, y * s + dy, cw * s, ch * s, 0.9 * s)
    ctx.fill()
    ctx.restore()
  }

  const drawWordmark = (cx: number, cy: number, a: number, tracking: number, unit: number) => {
    if (a <= 0.01) return
    ctx.save()
    ctx.globalAlpha = clamp01(a)
    ctx.fillStyle = primary
    ctx.font = `600 ${Math.round(11.5 * unit)}px ui-sans-serif, system-ui, -apple-system, sans-serif`
    ctx.textAlign = 'center'
    ctx.textBaseline = 'middle'
    const letters = 'VESSEL'.split('')
    const step = (10 + tracking * 7) * unit
    const startX = cx - ((letters.length - 1) * step) / 2
    letters.forEach((ch, i) => ctx.fillText(ch, startX + i * step, cy))
    ctx.restore()
  }

  const frame = (now: number) => {
    const p = clamp01((now - start) / duration)
    ctx.clearRect(0, 0, cssW, cssH)

    const cx = cssW / 2
    const cy = cssH / 2 - 6
    const unit = Math.min(cssW / 360, cssH / 230)
    const s = 3.5 * unit

    if (prefersReduced) {
      const sc = lerp(0.95, 1.06, easeOutCubic(p))
      ctx.save()
      ctx.translate(cx, cy)
      ctx.scale(sc, sc)
      ctx.translate(-12 * s, -12 * s)
      traceExactV(s)
      ctx.fillStyle = primary
      ctx.fill()
      drawContainer(s, 6.0, 7.5, 5.5, 3.2, secondary, 1)
      drawContainer(s, 12.5, 7.5, 5.5, 3.2, primary, 0.92)
      drawContainer(s, 8.5, 3.5, 7.0, 3.0, accent, 1)
      ctx.restore()
      drawWordmark(cx, cy + 58 * unit, 1, 0.25, unit)
    } else {
      const hullIn = easeOutCubic(clamp01(p / 0.14))
      const drop1 = easeOutCubic(clamp01((p - 0.10) / 0.15))
      const drop2 = easeOutCubic(clamp01((p - 0.23) / 0.15))
      const drop3 = easeOutCubic(clamp01((p - 0.36) / 0.15))
      const sailP = easeOutCubic(clamp01((p - 0.54) / 0.32))
      const exitP = easeInOutCubic(clamp01((p - 0.88) / 0.12))

      const dip = (t0: number): number => {
        const dt = p - t0
        if (dt < 0 || dt > 0.15) return 0
        return Math.sin((dt / 0.15) * Math.PI) * Math.exp(-dt * 14) * 3.4 * unit
      }
      const bobY = dip(0.24) + dip(0.37) + dip(0.50) + Math.sin(p * Math.PI * 8) * 1.1 * unit * (1 - exitP)

      const shipScale = lerp(0.92, 1.06, sailP) * lerp(1, 1.08, exitP)
      const keelY = cy + bobY + 8.8 * s * shipScale

      const waterFade = hullIn * (1 - clamp01((p - 0.80) / 0.16))
      if (waterFade > 0.01) {
        const calmA = waterFade * (1 - sailP * 0.7)
        if (calmA > 0.01) {
          const wg = ctx.createLinearGradient(cx - 95 * unit, keelY, cx + 95 * unit, keelY)
          wg.addColorStop(0, 'transparent')
          wg.addColorStop(0.5, withAlpha(secondary, 0.45 * calmA))
          wg.addColorStop(1, 'transparent')
          ctx.strokeStyle = wg
          ctx.lineWidth = 1.4 * unit
          ctx.beginPath()
          ctx.moveTo(cx - 95 * unit, keelY)
          ctx.lineTo(cx + 95 * unit, keelY)
          ctx.stroke()
        }

        for (const t0 of [0.24, 0.37, 0.50]) {
          const rt = (p - t0) / 0.20
          if (rt > 0 && rt < 1) {
            ctx.beginPath()
            ctx.ellipse(cx, keelY, lerp(10, 62, easeOutCubic(rt)) * unit, lerp(2, 4.5, rt) * unit, 0, 0, Math.PI * 2)
            ctx.strokeStyle = withAlpha(accent, (1 - rt) * 0.38)
            ctx.lineWidth = 1.2 * unit
            ctx.stroke()
          }
        }

        if (sailP > 0.01) {
          for (let i = 0; i < 3; i += 1) {
            const cycle = ((p - 0.54) * 3.0 + i * 0.33) % 1
            const spread = lerp(16, 132, cycle) * unit
            const backY = lerp(keelY, keelY + 24 * unit, cycle)
            const wa = (1 - cycle) * sailP * waterFade * 0.58
            ctx.strokeStyle = withAlpha(i % 2 === 0 ? secondary : accent, wa)
            ctx.lineWidth = lerp(2.0, 0.9, cycle) * unit
            ctx.lineCap = 'round'
            ctx.beginPath()
            ctx.moveTo(cx - spread, backY)
            ctx.quadraticCurveTo(cx - spread * 0.45, keelY + 2 * unit, cx, keelY)
            ctx.quadraticCurveTo(cx + spread * 0.45, keelY + 2 * unit, cx + spread, backY)
            ctx.stroke()
          }
        }
      }

      ctx.save()
      ctx.translate(cx, cy + bobY)
      ctx.scale(shipScale, shipScale)
      ctx.translate(-12 * s, -12 * s)

      const alpha = hullIn * (1 - exitP * 0.3)
      ctx.save()
      ctx.globalAlpha = clamp01(alpha)
      traceExactV(s)
      ctx.fillStyle = primary
      ctx.fill()
      ctx.restore()

      const drawLowered = (
        dropP: number,
        tStart: number,
        xC: number,
        x: number,
        y: number,
        cw: number,
        ch: number,
        col: string,
        colAlpha = 1,
      ) => {
        if (p < tStart) return
        const yOff = lerp(-24 * s, 0, dropP)
        if (dropP < 0.99) {
          const ca = (1 - clamp01((dropP - 0.86) / 0.14)) * 0.55
          ctx.strokeStyle = withAlpha(muted, ca)
          ctx.lineWidth = 1.1 * unit
          ctx.beginPath()
          ctx.moveTo(xC * s, -36 * s)
          ctx.lineTo(xC * s, y * s + yOff)
          ctx.stroke()
          ctx.fillStyle = withAlpha(accent, clamp01(ca * 1.4))
          ctx.beginPath()
          ctx.arc(xC * s, y * s + yOff, 1.8 * unit, 0, Math.PI * 2)
          ctx.fill()
        }
        drawContainer(s, x, y, cw, ch, col, clamp01(dropP * 3) * alpha * colAlpha, yOff)
      }

      drawLowered(drop1, 0.10, 8.75, 6.0, 7.5, 5.5, 3.2, secondary, 1)
      drawLowered(drop2, 0.23, 15.25, 12.5, 7.5, 5.5, 3.2, primary, 0.92)
      drawLowered(drop3, 0.36, 12.0, 8.5, 3.5, 7.0, 3.0, accent, 1)
      ctx.restore()

      drawWordmark(
        cx,
        cy + 58 * unit,
        easeOutCubic(clamp01((p - 0.66) / 0.16)) * (1 - exitP),
        lerp(0.8, 0.25, clamp01((p - 0.66) / 0.18)),
        unit,
      )
    }

    if (overlayRef.value) {
      overlayRef.value.style.opacity = '1'
    }

    if (p < 1) {
      rafId = requestAnimationFrame(frame)
    } else {
      emit('done')
    }
  }

  rafId = requestAnimationFrame(frame)
})

onUnmounted(() => {
  if (rafId) cancelAnimationFrame(rafId)
})
</script>

<template>
  <div ref="overlayRef" class="vessel-splash-overlay" aria-hidden="true">
    <canvas ref="canvasRef" class="splash-stage-canvas" />
  </div>
</template>

<style scoped>
.vessel-splash-overlay {
  position: fixed;
  inset: 0;
  z-index: 400;
  display: flex;
  align-items: center;
  justify-content: center;
  background:
    radial-gradient(circle at 50% 48%, rgba(203, 166, 247, 0.08) 0%, transparent 45%),
    var(--vessel-bg-base, #090a10);
  will-change: opacity;
}

.splash-stage-canvas {
  width: min(72vw, 420px);
  height: auto;
  aspect-ratio: 420 / 260;
}
</style>
