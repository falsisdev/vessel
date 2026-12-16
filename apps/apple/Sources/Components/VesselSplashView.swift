import SwiftUI

/// Native 120fps SwiftUI port of Vessel's "Load & Depart" splash animation:
/// Phase 1: Full-scale canonical V-bow floats on calm water as 3 containers lower by crane with buoyancy dips & ripples.
/// Phase 2: Once loaded, a 3-layer V-wake parts symmetrically as the loaded Vessel glides forward toward the user.
/// Phase 3: Clean VESSEL wordmark reveal and smooth fade-out into the main app shell.
struct VesselSplashView: View {
    let palette: VesselPalette
    let onFinished: () -> Void

    @State private var startDate = Date()
    @State private var didFinish = false

    private let totalDuration: TimeInterval = 2.8

    var body: some View {
        TimelineView(.animation) { timeline in
            let elapsed = timeline.date.timeIntervalSince(startDate)
            let p = max(0.0, min(1.0, elapsed / totalDuration))
            let exitP = easeInOutCubic(clamp01((p - 0.88) / 0.12))
            let fadeOut = p > 0.88 ? 1.0 - ((p - 0.88) / 0.12) : 1.0

            ZStack {
                // 100% solid opaque backdrop so underlying UI never bleeds through
                palette.bgBase
                    .ignoresSafeArea()

                RadialGradient(
                    colors: [palette.accent.opacity(0.14), .clear],
                    center: .center,
                    startRadius: 20,
                    endRadius: 420
                )
                .ignoresSafeArea()

                VStack(spacing: 4) {
                    Canvas { ctx, size in
                        drawStage(ctx: &ctx, size: size, p: p, exitP: exitP)
                    }
                    .frame(width: 340, height: 210)

                    let wordAlpha = easeOutCubic(clamp01((p - 0.66) / 0.16)) * (1.0 - exitP)
                    let wordTracking = lerp(7.5, 3.8, clamp01((p - 0.66) / 0.18))
                    Text("VESSEL")
                        .font(.system(size: 13, weight: .semibold))
                        .tracking(wordTracking)
                        .foregroundStyle(palette.textPrimary)
                        .opacity(wordAlpha)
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

    private func drawStage(ctx: inout GraphicsContext, size: CGSize, p: Double, exitP: Double) {
        let unit = min(size.width / 360.0, size.height / 230.0)
        let cx = size.width / 2
        let cy = size.height / 2 - 4 * unit
        let s = 3.5 * unit

        let hullIn = easeOutCubic(clamp01(p / 0.14))
        let drop1 = easeOutCubic(clamp01((p - 0.10) / 0.15))
        let drop2 = easeOutCubic(clamp01((p - 0.23) / 0.15))
        let drop3 = easeOutCubic(clamp01((p - 0.36) / 0.15))
        let sailP = easeOutCubic(clamp01((p - 0.54) / 0.32))

        func dip(_ t0: Double) -> Double {
            let dt = p - t0
            guard dt >= 0 && dt <= 0.15 else { return 0 }
            return sin((dt / 0.15) * .pi) * exp(-dt * 14.0) * 3.4 * unit
        }
        let bobY = dip(0.24) + dip(0.37) + dip(0.50) + sin(p * .pi * 8.0) * 1.1 * unit * (1.0 - exitP)

        let shipScale = lerp(0.92, 1.06, sailP) * lerp(1.0, 1.08, exitP)
        let keelY = cy + bobY + 8.8 * s * shipScale

        // Calm waterline during loading -> 3-layer V-wake on departure
        let waterFade = hullIn * (1.0 - clamp01((p - 0.80) / 0.16))
        if waterFade > 0.01 {
            let calmA = waterFade * (1.0 - sailP * 0.7)
            if calmA > 0.01 {
                let halfW = 95.0 * unit
                var line = Path()
                line.move(to: CGPoint(x: cx - halfW, y: keelY))
                line.addLine(to: CGPoint(x: cx + halfW, y: keelY))
                ctx.stroke(
                    line,
                    with: .linearGradient(
                        Gradient(colors: [.clear, palette.accentSecondary.opacity(0.45 * calmA), .clear]),
                        startPoint: CGPoint(x: cx - halfW, y: keelY),
                        endPoint: CGPoint(x: cx + halfW, y: keelY)
                    ),
                    style: StrokeStyle(lineWidth: 1.4 * unit, lineCap: .round)
                )
            }

            for t0 in [0.24, 0.37, 0.50] {
                let rt = (p - t0) / 0.20
                if rt > 0 && rt < 1 {
                    let rx = lerp(10.0, 62.0, easeOutCubic(rt)) * unit
                    let ry = lerp(2.0, 4.5, rt) * unit
                    let rect = CGRect(x: cx - rx, y: keelY - ry, width: rx * 2, height: ry * 2)
                    ctx.stroke(
                        Path(ellipseIn: rect),
                        with: .color(palette.accent.opacity((1.0 - rt) * 0.38)),
                        style: StrokeStyle(lineWidth: 1.2 * unit)
                    )
                }
            }

            if sailP > 0.01 {
                for i in 0..<3 {
                    let rawCycle = (p - 0.54) * 3.0 + Double(i) * 0.33
                    let cycle = rawCycle - floor(rawCycle)
                    let spread = lerp(16.0, 132.0, cycle) * unit
                    let backY = lerp(keelY, keelY + 24.0 * unit, cycle)
                    let wa = (1.0 - cycle) * sailP * waterFade * 0.58
                    let col = i % 2 == 0 ? palette.accentSecondary : palette.accent

                    var wake = Path()
                    wake.move(to: CGPoint(x: cx - spread, y: backY))
                    wake.addQuadCurve(to: CGPoint(x: cx, y: keelY), control: CGPoint(x: cx - spread * 0.45, y: keelY + 2.0 * unit))
                    wake.addQuadCurve(to: CGPoint(x: cx + spread, y: backY), control: CGPoint(x: cx + spread * 0.45, y: keelY + 2.0 * unit))
                    ctx.stroke(
                        wake,
                        with: .color(col.opacity(wa)),
                        style: StrokeStyle(lineWidth: lerp(2.0, 0.9, cycle) * unit, lineCap: .round)
                    )
                }
            }
        }

        // Canonical Vessel V-hull + crane-lowered containers
        let shipAlpha = hullIn * (1.0 - exitP * 0.3)
        var bCtx = ctx
        bCtx.translateBy(x: cx, y: cy + bobY)
        bCtx.scaleBy(x: shipScale, y: shipScale)
        bCtx.translateBy(x: -12.0 * s, y: -12.0 * s)

        var hull = Path()
        hull.move(to: CGPoint(x: 3.5 * s, y: 12.0 * s))
        hull.addLine(to: CGPoint(x: 12.0 * s, y: 20.8 * s))
        hull.addLine(to: CGPoint(x: 20.5 * s, y: 12.0 * s))
        hull.addLine(to: CGPoint(x: 16.2 * s, y: 12.0 * s))
        hull.addLine(to: CGPoint(x: 12.0 * s, y: 16.4 * s))
        hull.addLine(to: CGPoint(x: 7.8 * s, y: 12.0 * s))
        hull.closeSubpath()
        bCtx.fill(hull, with: .color(palette.textPrimary.opacity(shipAlpha)))

        func drawLowered(
            dropP: Double,
            tStart: Double,
            xCenter: Double,
            x: Double,
            y: Double,
            cw: Double,
            ch: Double,
            color: Color
        ) {
            guard p >= tStart else { return }
            let yOff = lerp(-24.0 * s, 0.0, dropP)
            if dropP < 0.99 {
                let ca = (1.0 - clamp01((dropP - 0.86) / 0.14)) * 0.55
                var cable = Path()
                cable.move(to: CGPoint(x: xCenter * s, y: -36.0 * s))
                cable.addLine(to: CGPoint(x: xCenter * s, y: y * s + yOff))
                bCtx.stroke(cable, with: .color(palette.textMuted.opacity(ca)), style: StrokeStyle(lineWidth: 1.1 * unit))

                let dotR = 1.8 * unit
                let dotRect = CGRect(x: xCenter * s - dotR, y: y * s + yOff - dotR, width: dotR * 2, height: dotR * 2)
                bCtx.fill(Path(ellipseIn: dotRect), with: .color(palette.accent.opacity(clamp01(ca * 1.4))))
            }
            let cAlpha = clamp01(dropP * 3.0) * shipAlpha
            if cAlpha > 0.01 {
                let rect = CGRect(x: x * s, y: y * s + yOff, width: cw * s, height: ch * s)
                bCtx.fill(RoundedRectangle(cornerRadius: 0.9 * s).path(in: rect), with: .color(color.opacity(cAlpha)))
            }
        }

        drawLowered(dropP: drop1, tStart: 0.10, xCenter: 8.75, x: 6.0, y: 7.5, cw: 5.5, ch: 3.2, color: palette.accentSecondary)
        drawLowered(dropP: drop2, tStart: 0.23, xCenter: 15.25, x: 12.5, y: 7.5, cw: 5.5, ch: 3.2, color: palette.textPrimary.opacity(0.92))
        drawLowered(dropP: drop3, tStart: 0.36, xCenter: 12.0, x: 8.5, y: 3.5, cw: 7.0, ch: 3.0, color: palette.accent)
    }
}
