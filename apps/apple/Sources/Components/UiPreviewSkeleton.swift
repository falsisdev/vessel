import SwiftUI

/// Compact live preview skeleton for theme, corner style, and Continue Watching card preferences.
struct UiPreviewSkeleton: View {
    let palette: VesselPalette
    let cwStyle: ContinueWatchingStyle
    let cornerStyle: String

    private var radius: CGFloat {
        switch cornerStyle {
        case "sharp": return 4
        case "pill": return 18
        default: return 12
        }
    }

    private var thumbWidth: CGFloat {
        switch cwStyle.cardSize {
        case "compact": return 128
        case "large": return 180
        default: return 154
        }
    }

    var body: some View {
        HStack(spacing: 16) {
            // Card thumbnail preview
            ZStack(alignment: .bottomLeading) {
                RoundedRectangle(cornerRadius: radius, style: .continuous)
                    .fill(
                        LinearGradient(
                            colors: [palette.bgElevated, palette.accent.opacity(0.32)],
                            startPoint: .topLeading,
                            endPoint: .bottomTrailing
                        )
                    )
                    .frame(width: thumbWidth, height: 88)

                VStack(alignment: .leading, spacing: 5) {
                    HStack {
                        if cwStyle.showEpisodeLabel {
                            Text("S1E4")
                                .font(.system(size: 9, weight: .bold))
                                .padding(.horizontal, 6)
                                .padding(.vertical, 2)
                                .background(palette.accent, in: Capsule())
                                .foregroundStyle(.black)
                        }
                        Spacer()
                        if cwStyle.showPercentageBadge {
                            Text("64%")
                                .font(.system(size: 9, weight: .bold))
                                .foregroundStyle(.white)
                                .padding(.horizontal, 5)
                                .padding(.vertical, 2)
                                .background(.black.opacity(0.65), in: Capsule())
                        }
                    }

                    if cwStyle.showProgressBar {
                        ZStack(alignment: .leading) {
                            Capsule()
                                .fill(Color.white.opacity(0.25))
                                .frame(width: thumbWidth - 16, height: 4)
                            Capsule()
                                .fill(palette.accent)
                                .frame(width: (thumbWidth - 16) * 0.64, height: 4)
                        }
                    }
                }
                .padding(8)
                .frame(width: thumbWidth)
            }
            .frame(width: thumbWidth, height: 88)
            .clipShape(RoundedRectangle(cornerRadius: radius, style: .continuous))
            .overlay(
                RoundedRectangle(cornerRadius: radius, style: .continuous)
                    .strokeBorder(palette.border, lineWidth: 0.9)
            )

            VStack(alignment: .leading, spacing: 6) {
                RoundedRectangle(cornerRadius: 4)
                    .fill(palette.textPrimary.opacity(0.88))
                    .frame(width: 140, height: 11)
                RoundedRectangle(cornerRadius: 4)
                    .fill(palette.textMuted.opacity(0.55))
                    .frame(width: 96, height: 8)
                if cwStyle.showTimeRemaining {
                    Text("18 dk")
                        .font(.caption2.weight(.medium))
                        .foregroundStyle(palette.textMuted)
                }
            }

            Spacer()
        }
        .padding(14)
        .background(palette.bgBase.opacity(0.65), in: RoundedRectangle(cornerRadius: radius, style: .continuous))
        .overlay(
            RoundedRectangle(cornerRadius: radius, style: .continuous)
                .strokeBorder(palette.border.opacity(0.6), lineWidth: 0.9)
        )
    }
}
