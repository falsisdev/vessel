import SwiftUI

// MARK: - Vessel Brand Logo Mark (Matches SplashOverlay.vue & Desktop Icon)

struct VesselLogoMark: View {
    let palette: VesselPalette
    var size: CGFloat = 28

    var body: some View {
        Canvas { ctx, canvasSize in
            let s = min(canvasSize.width, canvasSize.height) / 24.0
            ctx.scaleBy(x: s, y: s)

            // Top container (accent)
            let topRect = RoundedRectangle(cornerRadius: 0.9)
                .path(in: CGRect(x: 8.5, y: 3.5, width: 7.0, height: 3.0))
            ctx.fill(topRect, with: .color(palette.accent))

            // Left middle container (accentSecondary)
            let leftRect = RoundedRectangle(cornerRadius: 0.9)
                .path(in: CGRect(x: 6.0, y: 7.5, width: 5.5, height: 3.2))
            ctx.fill(leftRect, with: .color(palette.accentSecondary))

            // Right middle container (textPrimary)
            let rightRect = RoundedRectangle(cornerRadius: 0.9)
                .path(in: CGRect(x: 12.5, y: 7.5, width: 5.5, height: 3.2))
            ctx.fill(rightRect, with: .color(palette.textPrimary.opacity(0.92)))

            // Bow V-hull
            var hull = Path()
            hull.move(to: CGPoint(x: 3.5, y: 12.0))
            hull.addLine(to: CGPoint(x: 12.0, y: 20.8))
            hull.addLine(to: CGPoint(x: 20.5, y: 12.0))
            hull.addLine(to: CGPoint(x: 16.2, y: 12.0))
            hull.addLine(to: CGPoint(x: 12.0, y: 16.4))
            hull.addLine(to: CGPoint(x: 7.8, y: 12.0))
            hull.closeSubpath()
            ctx.fill(hull, with: .color(palette.textPrimary))
        }
        .frame(width: size, height: size)
    }
}

// MARK: - Liquid Glass Surface & Elevation Modifiers

struct VesselGlassSurface: ViewModifier {
    let palette: VesselPalette
    var cornerRadius: CGFloat = 18
    var elevation: CGFloat = 1.0

    func body(content: Content) -> some View {
        let shape = RoundedRectangle(cornerRadius: cornerRadius, style: .continuous)
        if #available(macOS 26.0, iOS 26.0, *) {
            content
                .background(palette.bgSurface.opacity(palette.spec.isDark ? 0.38 : 0.45), in: shape)
                .glassEffect(.regular, in: shape)
                .overlay {
                    shape.strokeBorder(palette.border.opacity(0.35), lineWidth: 0.75)
                }
        } else {
            content
                .background {
                    ZStack {
                        shape.fill(.ultraThinMaterial)
                        shape.fill(palette.bgSurface.opacity(palette.spec.isDark ? 0.68 : 0.78))
                    }
                }
                .overlay {
                    shape.strokeBorder(
                        LinearGradient(
                            colors: [
                                Color.white.opacity(palette.spec.isDark ? 0.22 : 0.55),
                                palette.border.opacity(0.45),
                                Color.white.opacity(palette.spec.isDark ? 0.06 : 0.2),
                            ],
                            startPoint: .topLeading,
                            endPoint: .bottomTrailing
                        ),
                        lineWidth: 1
                    )
                }
                .shadow(color: .black.opacity(palette.spec.isDark ? 0.34 * elevation : 0.1 * elevation), radius: 16 * elevation, y: 8 * elevation)
        }
    }
}

extension View {
    func vesselGlass(palette: VesselPalette, cornerRadius: CGFloat = 18, elevation: CGFloat = 1.0) -> some View {
        modifier(VesselGlassSurface(palette: palette, cornerRadius: cornerRadius, elevation: elevation))
    }

    func vesselCardSurface(palette: VesselPalette, cornerRadius: CGFloat = 16) -> some View {
        self
            .background(
                RoundedRectangle(cornerRadius: cornerRadius, style: .continuous)
                    .fill(palette.bgSurface.opacity(0.9))
            )
            .overlay(
                RoundedRectangle(cornerRadius: cornerRadius, style: .continuous)
                    .strokeBorder(
                        LinearGradient(
                            colors: [Color.white.opacity(palette.spec.isDark ? 0.14 : 0.4), palette.border.opacity(0.55)],
                            startPoint: .topLeading,
                            endPoint: .bottomTrailing
                        ),
                        lineWidth: 0.9
                    )
            )
    }
}

// MARK: - Interactive Buttons (Apple TV+ / Liquid Glass Style)

struct VesselPrimaryButton: View {
    let title: String
    var systemImage: String? = nil
    let palette: VesselPalette
    var isLoading: Bool = false
    let action: () -> Void

    var body: some View {
        if #available(macOS 26.0, iOS 26.0, *) {
            Button(action: action) {
                HStack(spacing: 7) {
                    if isLoading {
                        ProgressView().controlSize(.small)
                    } else if let systemImage {
                        Image(systemName: systemImage)
                    }
                    Text(title)
                }
            }
            .buttonStyle(.glassProminent)
            .tint(palette.accent)
            .controlSize(.large)
        } else {
            Button(action: action) {
                HStack(spacing: 8) {
                    if isLoading {
                        ProgressView().controlSize(.small).tint(.black)
                    } else if let systemImage {
                        Image(systemName: systemImage)
                            .font(.subheadline.weight(.bold))
                    }
                    Text(title)
                        .font(.subheadline.weight(.bold))
                }
                .foregroundStyle(Color.black.opacity(0.92))
                .padding(.horizontal, 18)
                .padding(.vertical, 10)
                .background(palette.accent, in: Capsule())
            }
            .buttonStyle(.plain)
        }
    }
}

struct VesselGlassButton: View {
    let title: String
    var systemImage: String? = nil
    var badgeCount: Int? = nil
    let palette: VesselPalette
    let action: () -> Void

    var body: some View {
        if #available(macOS 26.0, iOS 26.0, *) {
            Button(action: action) {
                HStack(spacing: 7) {
                    if let systemImage {
                        Image(systemName: systemImage)
                    }
                    Text(title).lineLimit(1)
                    if let badgeCount, badgeCount > 0 {
                        Text("\(badgeCount)")
                            .font(.caption2.bold())
                            .foregroundStyle(.black)
                            .padding(.horizontal, 6)
                            .padding(.vertical, 2)
                            .background(palette.accent, in: Capsule())
                    }
                }
            }
            .buttonStyle(.glass)
            .controlSize(.large)
        } else {
            Button(action: action) {
                HStack(spacing: 7) {
                    if let systemImage {
                        Image(systemName: systemImage)
                            .font(.subheadline.weight(.semibold))
                    }
                    Text(title)
                        .font(.subheadline.weight(.semibold))
                        .lineLimit(1)
                    if let badgeCount, badgeCount > 0 {
                        Text("\(badgeCount)")
                            .font(.caption2.bold())
                            .foregroundStyle(.black)
                            .padding(.horizontal, 6)
                            .padding(.vertical, 2)
                            .background(palette.accent, in: Capsule())
                    }
                }
                .foregroundStyle(palette.textPrimary)
                .padding(.horizontal, 14)
                .padding(.vertical, 9)
                .background(Capsule().fill(palette.bgElevated.opacity(0.75)))
                .overlay(Capsule().strokeBorder(Color.white.opacity(0.14), lineWidth: 1))
            }
            .buttonStyle(.plain)
        }
    }
}

struct VesselIconCircleButton: View {
    let systemImage: String
    let palette: VesselPalette
    var size: CGFloat = 36
    var active: Bool = false
    let action: () -> Void

    @State private var isHovered = false

    var body: some View {
        Button(action: action) {
            Image(systemName: systemImage)
                .font(.system(size: size * 0.42, weight: .semibold))
                .foregroundStyle(active ? .black : palette.textPrimary)
                .frame(width: size, height: size)
                .background(
                    Circle().fill(
                        active ? palette.accent : (isHovered ? palette.bgElevated : palette.bgSurface.opacity(0.85))
                    )
                )
                .overlay(
                    Circle().strokeBorder(
                        active ? palette.accent : Color.white.opacity(isHovered ? 0.25 : 0.12),
                        lineWidth: 1
                    )
                )
                .scaleEffect(isHovered ? 1.06 : 1.0)
                .animation(.spring(response: 0.22, dampingFraction: 0.72), value: isHovered)
        }
        .buttonStyle(.plain)
        .onHover { isHovered = $0 }
    }
}

// MARK: - Custom Settings / Section Containers (Replaces Ugly Default Forms)

struct VesselSectionCard<Content: View>: View {
    let title: String
    var subtitle: String? = nil
    var icon: String? = nil
    let palette: VesselPalette
    @ViewBuilder let content: Content

    var body: some View {
        VStack(alignment: .leading, spacing: 14) {
            HStack(spacing: 10) {
                if let icon {
                    Image(systemName: icon)
                        .font(.subheadline.weight(.bold))
                        .foregroundStyle(palette.accent)
                        .frame(width: 30, height: 30)
                        .background(palette.accent.opacity(0.15), in: RoundedRectangle(cornerRadius: 8, style: .continuous))
                }
                VStack(alignment: .leading, spacing: 2) {
                    Text(title)
                        .font(.headline.weight(.bold))
                        .foregroundStyle(palette.textPrimary)
                    if let subtitle {
                        Text(subtitle)
                            .font(.caption)
                            .foregroundStyle(palette.textMuted)
                    }
                }
                Spacer()
            }

            content
        }
        .padding(18)
        .vesselCardSurface(palette: palette, cornerRadius: 18)
    }
}

struct VesselModalHeader: View {
    let title: String
    var subtitle: String? = nil
    let palette: VesselPalette
    let onClose: () -> Void

    var body: some View {
        HStack(alignment: .center, spacing: 12) {
            VStack(alignment: .leading, spacing: 2) {
                Text(title)
                    .font(.title3.bold())
                    .foregroundStyle(palette.textPrimary)
                if let subtitle {
                    Text(subtitle)
                        .font(.caption)
                        .foregroundStyle(palette.textMuted)
                }
            }
            Spacer()
            VesselIconCircleButton(systemImage: "xmark", palette: palette, size: 32, action: onClose)
        }
        .padding(.horizontal, 20)
        .padding(.vertical, 16)
        .background(palette.bgSurface.opacity(0.95))
        .overlay(alignment: .bottom) {
            Rectangle().fill(palette.border.opacity(0.5)).frame(height: 1)
        }
    }
}

struct VesselTextField: View {
    let placeholder: String
    @Binding var text: String
    var isSecure: Bool = false
    var icon: String? = nil
    let palette: VesselPalette

    var body: some View {
        HStack(spacing: 10) {
            if let icon {
                Image(systemName: icon)
                    .font(.subheadline)
                    .foregroundStyle(palette.textMuted)
            }
            if isSecure {
                SecureField(placeholder, text: $text)
                    .textFieldStyle(.plain)
                    .foregroundStyle(palette.textPrimary)
            } else {
                TextField(placeholder, text: $text)
                    .textFieldStyle(.plain)
                    .foregroundStyle(palette.textPrimary)
            }
            if !text.isEmpty {
                Button {
                    text = ""
                } label: {
                    Image(systemName: "xmark.circle.fill")
                        .font(.caption)
                        .foregroundStyle(palette.textMuted)
                }
                .buttonStyle(.plain)
            }
        }
        .padding(.horizontal, 14)
        .padding(.vertical, 10)
        .background(palette.bgElevated.opacity(0.85), in: RoundedRectangle(cornerRadius: 12, style: .continuous))
        .overlay(
            RoundedRectangle(cornerRadius: 12, style: .continuous)
                .strokeBorder(palette.border.opacity(0.75), lineWidth: 1)
        )
    }
}

/// Clean macOS/iOS toggle row: left-aligned label + optional description, right-aligned switch.
struct VesselToggleRow: View {
    let title: String
    var subtitle: String? = nil
    @Binding var isOn: Bool
    let palette: VesselPalette

    var body: some View {
        HStack(alignment: .center, spacing: 14) {
            VStack(alignment: .leading, spacing: 2) {
                Text(title)
                    .font(.subheadline.weight(.medium))
                    .foregroundStyle(palette.textPrimary)
                if let subtitle, !subtitle.isEmpty {
                    Text(subtitle)
                        .font(.caption)
                        .foregroundStyle(palette.textMuted)
                }
            }
            Spacer(minLength: 16)
            Toggle("", isOn: $isOn)
                .labelsHidden()
                .toggleStyle(.switch)
                .tint(palette.accent)
        }
        .padding(.vertical, 4)
    }
}

/// Clean in-page header for subpages with an inline back button aligned to the sidebar top edge.
struct VesselPageHeader: View {
    let title: String
    var subtitle: String? = nil
    var showBack: Bool = false
    let palette: VesselPalette
    var onBack: (() -> Void)? = nil

    var body: some View {
        HStack(alignment: .center, spacing: 12) {
            if showBack, let onBack {
                VesselIconCircleButton(systemImage: "chevron.left", palette: palette, size: 32, action: onBack)
            }
            VStack(alignment: .leading, spacing: 2) {
                Text(title)
                    .font(.system(size: 24, weight: .bold))
                    .foregroundStyle(palette.textPrimary)
                if let subtitle, !subtitle.isEmpty {
                    Text(subtitle)
                        .font(.caption)
                        .foregroundStyle(palette.textMuted)
                }
            }
            Spacer()
        }
    }
}

/// Animated shimmer skeleton block for dynamic loading states (replaces static empty screens).
struct VesselShimmerBlock: View {
    let palette: VesselPalette
    var cornerRadius: CGFloat = 12
    @State private var phase: CGFloat = -1.0

    var body: some View {
        RoundedRectangle(cornerRadius: cornerRadius, style: .continuous)
            .fill(palette.bgSurface)
            .overlay {
                GeometryReader { geo in
                    LinearGradient(
                        colors: [.clear, palette.textPrimary.opacity(0.08), .clear],
                        startPoint: .leading,
                        endPoint: .trailing
                    )
                    .frame(width: geo.size.width * 0.7)
                    .offset(x: phase * geo.size.width * 1.4)
                }
                .clipShape(RoundedRectangle(cornerRadius: cornerRadius, style: .continuous))
            }
            .onAppear {
                withAnimation(.linear(duration: 1.35).repeatForever(autoreverses: false)) {
                    phase = 1.2
                }
            }
    }
}

struct VesselShelfSkeleton: View {
    let palette: VesselPalette

    var body: some View {
        VStack(alignment: .leading, spacing: 14) {
            VesselShimmerBlock(palette: palette, cornerRadius: 6)
                .frame(width: 180, height: 18)
                .padding(.horizontal, 28)

            ScrollView(.horizontal, showsIndicators: false) {
                HStack(spacing: 16) {
                    ForEach(0..<7, id: \.self) { _ in
                        VStack(alignment: .leading, spacing: 8) {
                            VesselShimmerBlock(palette: palette, cornerRadius: 14)
                                .frame(width: 150, height: 222)
                            VesselShimmerBlock(palette: palette, cornerRadius: 4)
                                .frame(width: 112, height: 11)
                        }
                    }
                }
                .padding(.horizontal, 28)
            }
        }
    }
}
