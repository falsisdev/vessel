import SwiftUI

/// Native 120fps SwiftUI port of Vessel Desktop's signature `SplashOverlay.vue`:
/// Phase 1: Ship sails smoothly to center on animated ocean waves.
/// Phase 2: 3D bow turn into the iconic Vessel geometric V-hull mark.
/// Phase 3: Centered glow hold with wordmark reveal.
/// Phase 4: Smooth fade-out into the main app shell.
struct VesselSplashView: View {
    let palette: VesselPalette
    let onFinished: () -> Void

    @State private var startDate = Date()
    @State private var didFinish = false

    private let totalDuration: TimeInterval = 2.4

    var body: some View {
        TimelineView(.animation) { timeline in
            let elapsed = timeline.date.timeIntervalSince(startDate)
            let p = max(0.0, min(1.0, elapsed / totalDuration))
            let fadeOut = p > 0.88 ? 1.0 - ((p - 0.88) / 0.12) : 1.0

            ZStack {
                // 100% solid opaque backdrop so underlying UI never bleeds through
                palette.bgBase
                    .ignoresSafeArea()

                // Deep ambient radial background
                RadialGradient(
                    colors: [palette.accent.opacity(0.16), .clear],
                    center: .center,
                    startRadius: 20,
                    endRadius: 440
                )
                .ignoresSafeArea()

                VStack(spacing: 18) {
                    Canvas { ctx, size in
                        drawStage(ctx: &ctx, size: size, p: p)
                    }
                    .frame(width: 340, height: 210)

                    let titleOpacity = clamp01((p - 0.48) / 0.18)
                    VStack(spacing: 4) {
                        Text("VESSEL")
                            .font(.system(size: 22, weight: .heavy, design: .rounded))
                            .tracking(6)
                            .foregroundStyle(palette.textPrimary)
                        Text("LOCAL-FIRST STREAMING ENGINE")
                            .font(.system(size: 10, weight: .semibold))
                            .tracking(2.2)
                            .foregroundStyle(palette.textMuted)
                    }
                    .opacity(titleOpacity)
                    .offset(y: (1 - titleOpacity) * 8)
                }
            }
            .opacity(fadeOut)
            .onChange(of: p >= 1.0) { _, done in
                if done && !didFinish {
                    didFinish = true
                    onFinished()
                }
            }
        }
    }

    private func clamp01(_ v: Double) -> Double { max(0, min(1, v)) }
    private func lerp(_ a: Double, _ b: Double, _ t: Double) -> Double { a + (b - a) * t }
    private func easeOutCubic(_ t: Double) -> Double { 1 - pow(1 - t, 3) }
    private func easeInOutCubic(_ t: Double) -> Double {
        t < 0.5 ? 4 * t * t * t : 1 - pow(-2 * t + 2, 3) / 2
    }

    private func drawStage(ctx: inout GraphicsContext, size: CGSize, p: Double) {
        let cx = size.width / 2
        let cy = size.height / 2

        let sailP = easeOutCubic(clamp01(p / 0.34))
        let turnP = easeInOutCubic(clamp01((p - 0.31) / 0.19))
        let settleP = easeOutCubic(clamp01((p - 0.44) / 0.14))
        let revealP = easeInOutCubic(clamp01((p - 0.78) / 0.22))

        // Glow behind bow
        let glowAlpha = clamp01((p - 0.42) / 0.18) * 0.32
        if glowAlpha > 0.005 {
            let glowRect = CGRect(x: cx - 76, y: cy - 76, width: 152, height: 152)
            ctx.fill(
                Path(ellipseIn: glowRect),
                with: .radialGradient(
                    Gradient(colors: [palette.accent.opacity(glowAlpha), .clear]),
                    center: CGPoint(x: cx, y: cy),
                    startRadius: 4,
                    endRadius: 76
                )
            )
        }

        // Animated waves
        let waveOpacity = clamp01(1 - clamp01((p - 0.35) / 0.22))
        if waveOpacity > 0.01 {
            let waveShift = -26.0 * p
            let waveY = sin(p * .pi * 3.5) * 1.6
            var wCtx = ctx
            wCtx.opacity = waveOpacity
            wCtx.translateBy(x: cx + waveShift, y: cy + waveY)

            var wave1 = Path()
            wave1.move(to: CGPoint(x: -125, y: 22))
            wave1.addQuadCurve(to: CGPoint(x: -55, y: 22), control: CGPoint(x: -90, y: 15))
            wave1.addQuadCurve(to: CGPoint(x: 15, y: 22), control: CGPoint(x: -20, y: 29))
            wave1.addQuadCurve(to: CGPoint(x: 85, y: 22), control: CGPoint(x: 50, y: 15))
            wave1.addQuadCurve(to: CGPoint(x: 155, y: 22), control: CGPoint(x: 120, y: 29))
            wCtx.stroke(wave1, with: .color(palette.accentSecondary.opacity(0.6)), style: StrokeStyle(lineWidth: 2, lineCap: .round))

            var wave2 = Path()
            wave2.move(to: CGPoint(x: -110, y: 31))
            wave2.addQuadCurve(to: CGPoint(x: -40, y: 31), control: CGPoint(x: -75, y: 25))
            wave2.addQuadCurve(to: CGPoint(x: 30, y: 31), control: CGPoint(x: -5, y: 37))
            wave2.addQuadCurve(to: CGPoint(x: 100, y: 31), control: CGPoint(x: 65, y: 25))
            wave2.addQuadCurve(to: CGPoint(x: 170, y: 31), control: CGPoint(x: 135, y: 37))
            wCtx.stroke(wave2, with: .color(palette.accent.opacity(0.4)), style: StrokeStyle(lineWidth: 1.5, lineCap: .round))
        }

        // Side ship sailing in
        let sideOpacity = p < 0.08 ? p / 0.08 : clamp01(1 - clamp01((turnP - 0.3) / 0.4))
        if sideOpacity > 0.01 {
            let sideX = lerp(-92, 0, sailP)
            let sideY = sin(p * .pi * 5.5) * 1.8 * (1 - turnP)
            let sideScaleX = max(0.04, 1 - turnP)

            var sCtx = ctx
            sCtx.opacity = sideOpacity
            sCtx.translateBy(x: cx + sideX, y: cy + sideY)
            sCtx.scaleBy(x: sideScaleX, y: 1)

            sCtx.fill(RoundedRectangle(cornerRadius: 2).path(in: CGRect(x: -28, y: -18, width: 22, height: 10)), with: .color(palette.accent))
            sCtx.fill(RoundedRectangle(cornerRadius: 2).path(in: CGRect(x: -3, y: -18, width: 18, height: 10)), with: .color(palette.accentSecondary))
            sCtx.fill(RoundedRectangle(cornerRadius: 2).path(in: CGRect(x: 18, y: -24, width: 11, height: 16)), with: .color(palette.textPrimary))

            var sideHull = Path()
            sideHull.move(to: CGPoint(x: -42, y: -5))
            sideHull.addLine(to: CGPoint(x: 40, y: -5))
            sideHull.addLine(to: CGPoint(x: 31, y: 12))
            sideHull.addLine(to: CGPoint(x: -33, y: 12))
            sideHull.closeSubpath()
            sCtx.fill(sideHull, with: .color(palette.textPrimary))
        }

        // Bow logo turning to front
        let bowScaleX = clamp01((turnP - 0.32) / 0.68)
        if bowScaleX > 0.01 {
            let settleScale = lerp(0.92, 1.0, settleP)
            let revealZoom = lerp(1.0, 1.06, revealP)

            var bCtx = ctx
            bCtx.opacity = bowScaleX
            bCtx.translateBy(x: cx, y: cy)
            bCtx.scaleBy(x: bowScaleX * settleScale * revealZoom * 3.4, y: settleScale * revealZoom * 3.4)
            bCtx.translateBy(x: -12, y: -12)

            bCtx.fill(RoundedRectangle(cornerRadius: 0.9).path(in: CGRect(x: 8.5, y: 3.5, width: 7.0, height: 3.0)), with: .color(palette.accent))
            bCtx.fill(RoundedRectangle(cornerRadius: 0.9).path(in: CGRect(x: 6.0, y: 7.5, width: 5.5, height: 3.2)), with: .color(palette.accentSecondary))
            bCtx.fill(RoundedRectangle(cornerRadius: 0.9).path(in: CGRect(x: 12.5, y: 7.5, width: 5.5, height: 3.2)), with: .color(palette.textPrimary.opacity(0.92)))

            var hull = Path()
            hull.move(to: CGPoint(x: 3.5, y: 12.0))
            hull.addLine(to: CGPoint(x: 12.0, y: 20.8))
            hull.addLine(to: CGPoint(x: 20.5, y: 12.0))
            hull.addLine(to: CGPoint(x: 16.2, y: 12.0))
            hull.addLine(to: CGPoint(x: 12.0, y: 16.4))
            hull.addLine(to: CGPoint(x: 7.8, y: 12.0))
            hull.closeSubpath()
            bCtx.fill(hull, with: .color(palette.textPrimary))
        }
    }
}
