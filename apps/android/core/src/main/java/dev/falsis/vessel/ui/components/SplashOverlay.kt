package dev.falsis.vessel.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.falsis.vessel.ui.theme.LocalVesselPalette
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin

private fun clamp01(v: Float): Float = v.coerceIn(0f, 1f)
private fun lerpF(a: Float, b: Float, t: Float): Float = a + (b - a) * t
private fun easeOutCubic(t: Float): Float = 1f - (1f - t).pow(3)
private fun easeInOutCubic(t: Float): Float =
    if (t < 0.5f) 4f * t * t * t else 1f - (-2f * t + 2f).pow(3) / 2f

@Composable
fun VesselSplashOverlay(
    onDone: () -> Unit,
) {
    val palette = LocalVesselPalette.current
    val progress = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 2800, easing = LinearEasing),
        )
        onDone()
    }

    val p = progress.value
    val hullIn = easeOutCubic(clamp01(p / 0.14f))
    val drop1 = easeOutCubic(clamp01((p - 0.10f) / 0.15f))
    val drop2 = easeOutCubic(clamp01((p - 0.23f) / 0.15f))
    val drop3 = easeOutCubic(clamp01((p - 0.36f) / 0.15f))
    val sailP = easeOutCubic(clamp01((p - 0.54f) / 0.32f))
    val exitP = easeInOutCubic(clamp01((p - 0.88f) / 0.12f))
    val wordAlpha = easeOutCubic(clamp01((p - 0.66f) / 0.16f)) * (1f - exitP)
    val wordSpacing = lerpF(7.5f, 3.8f, clamp01((p - 0.66f) / 0.18f))

    fun dip(t0: Float, unit: Float): Float {
        val dt = p - t0
        if (dt < 0f || dt > 0.15f) return 0f
        return (sin((dt / 0.15f) * PI).toFloat() * exp(-dt * 14f) * 3.4f * unit)
    }

    // Fully opaque solid base layer + subtle accent glow so underlying UI is never visible during splash
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.bgBase)
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        palette.accent.copy(alpha = 0.10f),
                        Color.Transparent,
                    ),
                ),
            )
            .pointerInput(Unit) {},
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Canvas(modifier = Modifier.size(340.dp, 210.dp)) {
                val unit = minOf(size.width / 360f, size.height / 230f)
                val cx = size.width / 2f
                val cy = size.height / 2f - 4f * unit
                val s = 3.5f * unit

                val bobY = dip(0.24f, unit) + dip(0.37f, unit) + dip(0.50f, unit) +
                    sin(p * PI * 8.0).toFloat() * 1.1f * unit * (1f - exitP)

                val shipScale = lerpF(0.92f, 1.06f, sailP) * lerpF(1f, 1.08f, exitP)
                val keelY = cy + bobY + 8.8f * s * shipScale

                // Calm waterline during crane loading -> moving V-wake once loaded & departing
                val waterFade = hullIn * (1f - clamp01((p - 0.80f) / 0.16f))
                if (waterFade > 0.01f) {
                    val calmA = waterFade * (1f - sailP * 0.7f)
                    if (calmA > 0.01f) {
                        val halfW = 95f * unit
                        drawLine(
                            brush = Brush.horizontalGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    palette.accentSecondary.copy(alpha = 0.45f * calmA),
                                    Color.Transparent,
                                ),
                                startX = cx - halfW,
                                endX = cx + halfW,
                            ),
                            start = Offset(cx - halfW, keelY),
                            end = Offset(cx + halfW, keelY),
                            strokeWidth = 1.4f * unit,
                            cap = StrokeCap.Round,
                        )
                    }

                    // Landing ripples for each container touchdown
                    listOf(0.24f, 0.37f, 0.50f).forEach { t0 ->
                        val rt = (p - t0) / 0.20f
                        if (rt > 0f && rt < 1f) {
                            val rx = lerpF(10f, 62f, easeOutCubic(rt)) * unit
                            val ry = lerpF(2f, 4.5f, rt) * unit
                            drawOval(
                                color = palette.accent.copy(alpha = (1f - rt) * 0.38f),
                                topLeft = Offset(cx - rx, keelY - ry),
                                size = Size(rx * 2f, ry * 2f),
                                style = Stroke(width = 1.2f * unit),
                            )
                        }
                    }

                    // 3-layer V-shaped moving wake once ship is loaded and sailing toward the user
                    if (sailP > 0.01f) {
                        for (i in 0 until 3) {
                            val cycle = (((p - 0.54f) * 3.0f + i * 0.33f) % 1f + 1f) % 1f
                            val spread = lerpF(16f, 132f, cycle) * unit
                            val backY = lerpF(keelY, keelY + 24f * unit, cycle)
                            val wa = (1f - cycle) * sailP * waterFade * 0.58f
                            val col = if (i % 2 == 0) palette.accentSecondary else palette.accent
                            val wakePath = Path().apply {
                                moveTo(cx - spread, backY)
                                quadraticTo(cx - spread * 0.45f, keelY + 2f * unit, cx, keelY)
                                quadraticTo(cx + spread * 0.45f, keelY + 2f * unit, cx + spread, backY)
                            }
                            drawPath(
                                path = wakePath,
                                color = col.copy(alpha = wa),
                                style = Stroke(width = lerpF(2.0f, 0.9f, cycle) * unit, cap = StrokeCap.Round),
                            )
                        }
                    }
                }

                // Full-scale Vessel V Hull + Crane-lowered containers
                val shipAlpha = hullIn * (1f - exitP * 0.3f)
                withTransform({
                    translate(cx, cy + bobY)
                    scale(shipScale, shipScale, pivot = Offset.Zero)
                    translate(-12f * s, -12f * s)
                }) {
                    // Exact canonical Bow "V" hull
                    val bowPath = Path().apply {
                        moveTo(3.5f * s, 12.0f * s)
                        lineTo(12.0f * s, 20.8f * s)
                        lineTo(20.5f * s, 12.0f * s)
                        lineTo(16.2f * s, 12.0f * s)
                        lineTo(12.0f * s, 16.4f * s)
                        lineTo(7.8f * s, 12.0f * s)
                        close()
                    }
                    drawPath(path = bowPath, color = palette.textPrimary.copy(alpha = shipAlpha))

                    fun DrawScope.drawLowered(
                        dropP: Float,
                        tStart: Float,
                        xCenter: Float,
                        x: Float,
                        y: Float,
                        cw: Float,
                        ch: Float,
                        color: Color,
                    ) {
                        if (p < tStart) return
                        val yOff = lerpF(-24f * s, 0f, dropP)
                        if (dropP < 0.99f) {
                            val ca = (1f - clamp01((dropP - 0.86f) / 0.14f)) * 0.55f
                            drawLine(
                                color = palette.textMuted.copy(alpha = ca),
                                start = Offset(xCenter * s, -36f * s),
                                end = Offset(xCenter * s, y * s + yOff),
                                strokeWidth = 1.1f * unit,
                            )
                            drawCircle(
                                color = palette.accent.copy(alpha = clamp01(ca * 1.4f)),
                                radius = 1.8f * unit,
                                center = Offset(xCenter * s, y * s + yOff),
                            )
                        }
                        val cAlpha = clamp01(dropP * 3f) * shipAlpha
                        if (cAlpha > 0.01f) {
                            drawRoundRect(
                                color = color.copy(alpha = cAlpha),
                                topLeft = Offset(x * s, y * s + yOff),
                                size = Size(cw * s, ch * s),
                                cornerRadius = CornerRadius(0.9f * s, 0.9f * s),
                            )
                        }
                    }

                    drawLowered(drop1, 0.10f, 8.75f, 6.0f, 7.5f, 5.5f, 3.2f, palette.accentSecondary)
                    drawLowered(drop2, 0.23f, 15.25f, 12.5f, 7.5f, 5.5f, 3.2f, palette.textPrimary.copy(alpha = 0.92f))
                    drawLowered(drop3, 0.36f, 12.0f, 8.5f, 3.5f, 7.0f, 3.0f, palette.accent)
                }
            }

            Text(
                text = "VESSEL",
                color = palette.textPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = wordSpacing.sp,
                modifier = Modifier.alpha(wordAlpha),
            )
        }
    }
}
