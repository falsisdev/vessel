import SwiftUI

struct VesselEmptyStateView: View {
    let icon: String
    let title: String
    let subtitle: String
    let palette: VesselPalette
    var actionTitle: String? = nil
    var action: (() -> Void)? = nil

    @State private var floatPhase: Bool = false

    var body: some View {
        VStack(spacing: 16) {
            // Layered animated scene illustration (ambient halo + floating tilted glass cards + hero emblem)
            ZStack {
                Circle()
                    .fill(
                        RadialGradient(
                            colors: [palette.accent.opacity(0.24), palette.accentSecondary.opacity(0.08), .clear],
                            center: .center,
                            startRadius: 10,
                            endRadius: 82
                        )
                    )
                    .frame(width: 164, height: 164)
                    .scaleEffect(floatPhase ? 1.06 : 0.94)

                // Back tilted decorative glass cards
                RoundedRectangle(cornerRadius: 14, style: .continuous)
                    .fill(palette.bgElevated.opacity(0.65))
                    .overlay(RoundedRectangle(cornerRadius: 14, style: .continuous).strokeBorder(.white.opacity(0.1), lineWidth: 0.8))
                    .frame(width: 68, height: 88)
                    .rotationEffect(.degrees(-14))
                    .offset(x: -44, y: floatPhase ? -6 : 2)

                RoundedRectangle(cornerRadius: 14, style: .continuous)
                    .fill(palette.bgElevated.opacity(0.65))
                    .overlay(RoundedRectangle(cornerRadius: 14, style: .continuous).strokeBorder(.white.opacity(0.1), lineWidth: 0.8))
                    .frame(width: 68, height: 88)
                    .rotationEffect(.degrees(14))
                    .offset(x: 44, y: floatPhase ? 4 : -4)

                // Center elevated glass emblem
                ZStack {
                    RoundedRectangle(cornerRadius: 22, style: .continuous)
                        .fill(
                            LinearGradient(
                                colors: [palette.bgElevated, palette.bgSurface],
                                startPoint: .topLeading,
                                endPoint: .bottomTrailing
                            )
                        )
                        .overlay(
                            RoundedRectangle(cornerRadius: 22, style: .continuous)
                                .strokeBorder(
                                    LinearGradient(
                                        colors: [palette.accent.opacity(0.55), .white.opacity(0.12)],
                                        startPoint: .topLeading,
                                        endPoint: .bottomTrailing
                                    ),
                                    lineWidth: 1.2
                                )
                        )
                        .shadow(color: palette.accent.opacity(0.22), radius: 22, y: 8)
                        .frame(width: 84, height: 84)

                    Image(systemName: icon)
                        .font(.system(size: 34, weight: .semibold))
                        .foregroundStyle(
                            LinearGradient(
                                colors: [palette.accent, palette.accentSecondary],
                                startPoint: .topLeading,
                                endPoint: .bottomTrailing
                            )
                        )
                }
                .offset(y: floatPhase ? -4 : 4)
            }
            .animation(.easeInOut(duration: 2.6).repeatForever(autoreverses: true), value: floatPhase)
            .onAppear { floatPhase = true }

            VStack(spacing: 6) {
                Text(title)
                    .font(.title3.bold())
                    .foregroundStyle(palette.textPrimary)
                Text(subtitle)
                    .font(.subheadline)
                    .foregroundStyle(palette.textMuted)
                    .multilineTextAlignment(.center)
                    .frame(maxWidth: 420)
            }

            if let actionTitle, let action {
                VesselPrimaryButton(title: actionTitle, systemImage: "sparkles", palette: palette, action: action)
                    .padding(.top, 4)
            }
        }
        .frame(maxWidth: .infinity, minHeight: 280)
        .padding(24)
    }
}

struct VesselBadge: View {
    let text: String
    let color: Color

    var body: some View {
        Text(text)
            .font(.caption2.bold())
            .foregroundStyle(color)
            .padding(.horizontal, 8)
            .padding(.vertical, 3)
            .background(color.opacity(0.16), in: Capsule())
    }
}

struct PluginDomainPromptSheet: View {
    let request: DomainPermissionRequest
    let palette: VesselPalette
    let onAllow: () -> Void
    let onDeny: () -> Void

    var body: some View {
        VStack(spacing: 16) {
            Image(systemName: "shield.lefthalf.filled.badge.checkmark")
                .font(.system(size: 40))
                .foregroundStyle(palette.warning)
            Text("Domain Access Request")
                .font(.title3.bold())
                .foregroundStyle(palette.textPrimary)
            Text(request.domain)
                .font(.headline.monospaced())
                .foregroundStyle(palette.accent)
                .padding(.horizontal, 12)
                .padding(.vertical, 6)
                .background(palette.bgElevated, in: RoundedRectangle(cornerRadius: 8))
            Text(request.message)
                .font(.caption)
                .foregroundStyle(palette.textMuted)
                .multilineTextAlignment(.center)
            HStack(spacing: 12) {
                VesselGlassButton(title: "Deny", palette: palette, action: onDeny)
                VesselPrimaryButton(title: "Allow Domain", systemImage: "checkmark.shield", palette: palette, action: onAllow)
            }
        }
        .padding(28)
        .background(palette.bgBase)
    }
}
