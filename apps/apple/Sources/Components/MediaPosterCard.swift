import SwiftUI
#if os(macOS)
import AppKit
#else
import UIKit
#endif

struct MediaPosterCard: View {
    @EnvironmentObject private var appState: VesselAppState
    let item: MediaItem
    let palette: VesselPalette
    var cornerStyle: String = "rounded"
    var cardSize: String = "medium"
    var aspectRatio: String = "poster_2x3"
    var showRatingChip: Bool = true
    var width: CGFloat? = nil

    @State private var isHovered = false

    private var resolvedWidth: CGFloat {
        if let width { return width }
        let base: CGFloat = aspectRatio == "wide_16x9" ? 210 : 150
        switch cardSize {
        case "compact": return base * 0.84
        case "large": return base * 1.18
        default: return base
        }
    }

    private var resolvedHeight: CGFloat {
        switch aspectRatio {
        case "portrait_3x4": return resolvedWidth * 1.33
        case "wide_16x9": return resolvedWidth * 0.5625
        case "square": return resolvedWidth
        default: return resolvedWidth * 1.48
        }
    }

    private var cornerRadius: CGFloat {
        switch cornerStyle {
        case "sharp": return 6
        case "pill": return 20
        default: return 14
        }
    }

    var body: some View {
        VStack(alignment: .leading, spacing: 8) {
            ZStack(alignment: .topTrailing) {
                AsyncImage(url: (aspectRatio == "wide_16x9" ? (item.backdropUrl ?? item.posterUrl) : item.posterUrl).flatMap(URL.init(string:))) { phase in
                    switch phase {
                    case .success(let img):
                        img.resizable().scaledToFill()
                    default:
                        ZStack {
                            LinearGradient(
                                colors: [palette.bgElevated, palette.bgSurface],
                                startPoint: .topLeading,
                                endPoint: .bottomTrailing
                            )
                            Image(systemName: item.mediaType == "live" ? "tv" : "film")
                                .font(.title2)
                                .foregroundStyle(palette.textMuted.opacity(0.7))
                        }
                    }
                }
                .frame(width: resolvedWidth, height: resolvedHeight)
                .clipped()
                .overlay(alignment: .bottom) {
                    LinearGradient(
                        colors: [.clear, .black.opacity(isHovered ? 0.55 : 0.2)],
                        startPoint: .center,
                        endPoint: .bottom
                    )
                }
                .clipShape(RoundedRectangle(cornerRadius: cornerRadius, style: .continuous))
                .overlay(
                    RoundedRectangle(cornerRadius: cornerRadius, style: .continuous)
                        .strokeBorder(
                            isHovered ? palette.accent : Color.white.opacity(0.12),
                            lineWidth: isHovered ? 2 : 0.9
                        )
                )
                .shadow(
                    color: isHovered ? palette.accent.opacity(0.28) : .black.opacity(0.32),
                    radius: isHovered ? 16 : 8,
                    y: isHovered ? 8 : 4
                )

                if showRatingChip, let rating = item.rating, rating > 0 {
                    HStack(spacing: 3) {
                        Image(systemName: "star.fill")
                            .font(.system(size: 8))
                            .foregroundStyle(palette.warning)
                        Text(String(format: "%.1f", rating))
                            .font(.caption2.bold())
                            .foregroundStyle(.white)
                    }
                    .padding(.horizontal, 7)
                    .padding(.vertical, 3)
                    .background(.ultraThinMaterial, in: Capsule())
                    .overlay(Capsule().strokeBorder(.white.opacity(0.2), lineWidth: 0.6))
                    .padding(8)
                }
            }
            .scaleEffect(isHovered ? 1.035 : 1.0)
            .animation(.spring(response: 0.28, dampingFraction: 0.74), value: isHovered)

            VStack(alignment: .leading, spacing: 2) {
                Text(item.title)
                    .font(.subheadline.weight(.semibold))
                    .foregroundStyle(isHovered ? palette.accent : palette.textPrimary)
                    .lineLimit(1)
                    .truncationMode(.tail)

                HStack(spacing: 5) {
                    if let year = item.year {
                        Text(String(year))
                            .font(.caption2.weight(.medium))
                            .foregroundStyle(palette.textMuted)
                    }
                    Text("·")
                        .font(.caption2)
                        .foregroundStyle(palette.textMuted.opacity(0.6))
                    Text(item.mediaType.uppercased())
                        .font(.system(size: 9, weight: .bold))
                        .foregroundStyle(palette.textMuted)
                }
            }
        }
        .frame(width: resolvedWidth, alignment: .leading)
        .onHover { isHovered = $0 }
    }
}

extension View {
    /// Attach outside `NavigationLink` so macOS right-click context menus always trigger cleanly.
    @MainActor
    func vesselMediaContextMenu(item: MediaItem, appState: VesselAppState) -> some View {
        self.contextMenu {
            if appState.uiPreferences.touchpad.rightClickContextMenus {
                Button {
                    saveCardToLibrary(item: item, status: "watching", appState: appState)
                } label: {
                    Label(appState.i18n.t("library.watching", fallback: "Watching"), systemImage: "play.circle")
                }
                Button {
                    saveCardToLibrary(item: item, status: "plan_to_watch", appState: appState)
                } label: {
                    Label(appState.i18n.t("library.plan_to_watch", fallback: "Plan to Watch"), systemImage: "bookmark")
                }
                Button {
                    saveCardToLibrary(item: item, status: "completed", appState: appState)
                } label: {
                    Label(appState.i18n.t("library.completed", fallback: "Completed"), systemImage: "checkmark.circle")
                }
                Divider()
                Button {
                    #if os(macOS)
                    NSPasteboard.general.clearContents()
                    NSPasteboard.general.setString(item.title, forType: .string)
                    #else
                    UIPasteboard.general.string = item.title
                    #endif
                    appState.showToast(appState.i18n.t("common.copied", fallback: "Copied to clipboard"))
                } label: {
                    Label(appState.i18n.t("common.copy", fallback: "Copy Title"), systemImage: "doc.on.doc")
                }
            }
        }
    }
}

@MainActor
private func saveCardToLibrary(item: MediaItem, status: String, appState: VesselAppState) {
    let model = LibraryItemModel(
        pluginId: item.pluginId,
        nativeId: item.nativeId,
        title: item.title,
        mediaType: item.mediaType,
        status: status,
        posterUrl: item.posterUrl,
        backdropUrl: item.backdropUrl,
        year: item.year,
        rating: item.rating
    )
    Task {
        do {
            try await appState.bridge.upsertLibraryItem(model)
            await appState.refreshLibrary()
            appState.showToast(appState.i18n.t("details.saved_library", fallback: "Saved to Library"))
        } catch {
            appState.handleError(error)
        }
    }
}

struct ContinueWatchingCard: View {
    let item: WatchProgressItem
    let style: ContinueWatchingStyle
    let palette: VesselPalette
    var i18n: VesselI18n? = nil
    let onTap: () -> Void
    var onEdit: (() -> Void)? = nil
    var onRemove: (() -> Void)? = nil
    var onMarkWatched: (() -> Void)? = nil
    var onOpenDetails: (() -> Void)? = nil

    @State private var isHovered = false

    private var cardWidth: CGFloat {
        switch style.cardSize {
        case "compact": return 226
        case "large": return 316
        default: return 276
        }
    }

    private var cornerRadius: CGFloat {
        switch style.cornerStyle {
        case "sharp": return 6
        case "pill": return 20
        default: return 14
        }
    }

    var body: some View {
        VStack(alignment: .leading, spacing: 7) {
            ZStack(alignment: .bottomLeading) {
                Button(action: onTap) {
                    ZStack(alignment: .bottomLeading) {
                        AsyncImage(url: (item.backdropUrl ?? item.posterUrl).flatMap(URL.init(string:))) { phase in
                            switch phase {
                            case .success(let img):
                                img.resizable().scaledToFill()
                            default:
                                ZStack {
                                    LinearGradient(
                                        colors: [palette.accent.opacity(0.28), palette.bgElevated, palette.bgSurface],
                                        startPoint: .topLeading,
                                        endPoint: .bottomTrailing
                                    )
                                    Image(systemName: "play.rectangle.fill")
                                        .font(.title2)
                                        .foregroundStyle(palette.accent)
                                }
                            }
                        }
                        .frame(width: cardWidth, height: cardWidth * 0.5625)
                        .clipped()

                        LinearGradient(
                            colors: [.clear, .black.opacity(0.84)],
                            startPoint: .center,
                            endPoint: .bottom
                        )

                        if isHovered {
                            Circle()
                                .fill(.ultraThinMaterial)
                                .frame(width: 44, height: 44)
                                .overlay(
                                    Image(systemName: "play.fill")
                                        .font(.subheadline.bold())
                                        .foregroundStyle(.white)
                                )
                                .frame(maxWidth: .infinity, maxHeight: .infinity)
                                .transition(.scale.combined(with: .opacity))
                        }

                        VStack(alignment: .leading, spacing: 5) {
                            HStack {
                                if style.showEpisodeLabel, let s = item.seasonNumber, let e = item.episodeNumber {
                                    Text("S\(s)E\(e)")
                                        .font(.caption2.bold())
                                        .padding(.horizontal, 7)
                                        .padding(.vertical, 2)
                                        .background(palette.accent, in: Capsule())
                                        .foregroundStyle(.black)
                                }
                                Spacer()
                                if style.showPercentageBadge {
                                    Text("\(Int(item.progressRatio * 100))%")
                                        .font(.caption2.bold())
                                        .foregroundStyle(.white)
                                        .padding(.horizontal, 7)
                                        .padding(.vertical, 2)
                                        .background(.ultraThinMaterial, in: Capsule())
                                }
                            }
                            if style.showProgressBar {
                                GeometryReader { geo in
                                    ZStack(alignment: .leading) {
                                        Capsule().fill(.white.opacity(0.28))
                                        Capsule()
                                            .fill(palette.accent)
                                            .frame(width: geo.size.width * item.progressRatio)
                                    }
                                }
                                .frame(height: 4)
                            }
                        }
                        .padding(10)
                    }
                }
                .buttonStyle(.plain)

                // Top-right quick Edit & Remove buttons (visible on hover)
                if isHovered && (onEdit != nil || onRemove != nil) {
                    VStack {
                        HStack(spacing: 6) {
                            Spacer()
                            if let onEdit {
                                Button(action: onEdit) {
                                    Image(systemName: "pencil")
                                        .font(.caption2.bold())
                                        .foregroundStyle(.white)
                                        .frame(width: 26, height: 26)
                                        .background(.ultraThinMaterial, in: Circle())
                                }
                                .buttonStyle(.plain)
                            }
                            if let onRemove {
                                Button(action: onRemove) {
                                    Image(systemName: "xmark")
                                        .font(.caption2.bold())
                                        .foregroundStyle(.white)
                                        .frame(width: 26, height: 26)
                                        .background(.ultraThinMaterial, in: Circle())
                                }
                                .buttonStyle(.plain)
                            }
                        }
                        .padding(8)
                        Spacer()
                    }
                    .transition(.opacity)
                }
            }
            .frame(width: cardWidth, height: cardWidth * 0.5625)
            .clipShape(RoundedRectangle(cornerRadius: cornerRadius, style: .continuous))
            .overlay(
                RoundedRectangle(cornerRadius: cornerRadius, style: .continuous)
                    .strokeBorder(isHovered ? palette.accent : Color.white.opacity(0.14), lineWidth: isHovered ? 2 : 0.9)
            )
            .shadow(color: .black.opacity(0.32), radius: isHovered ? 16 : 8, y: 5)
            .scaleEffect(isHovered ? 1.02 : 1.0)
            .animation(.spring(response: 0.26, dampingFraction: 0.74), value: isHovered)

            HStack {
                Text(item.title)
                    .font(.subheadline.weight(.semibold))
                    .foregroundStyle(palette.textPrimary)
                    .lineLimit(1)
                    .truncationMode(.tail)
                Spacer()
                if style.showTimeRemaining, item.remainingMinutes > 0 {
                    Text("\(item.remainingMinutes)m")
                        .font(.caption2.weight(.medium))
                        .foregroundStyle(palette.textMuted)
                }
            }
        }
        .frame(width: cardWidth, alignment: .leading)
        .onHover { isHovered = $0 }
        .contextMenu {
            Button(action: onTap) {
                Label(i18n?.t("cw.resume", fallback: "Resume Playback") ?? "Resume Playback", systemImage: "play.fill")
            }
            if let onOpenDetails {
                Button(action: onOpenDetails) {
                    Label(i18n?.t("cw.open_details", fallback: "Open Details") ?? "Open Details", systemImage: "info.circle")
                }
            }
            if let onEdit {
                Button(action: onEdit) {
                    Label(i18n?.t("cw.edit_title", fallback: "Edit Progress") ?? "Edit Progress", systemImage: "pencil")
                }
            }
            if let onMarkWatched {
                Button(action: onMarkWatched) {
                    Label(i18n?.t("cw.mark_watched", fallback: "Mark as Watched") ?? "Mark as Watched", systemImage: "checkmark.circle")
                }
            }
            if let onRemove {
                Divider()
                Button(role: .destructive, action: onRemove) {
                    Label(i18n?.t("cw.remove", fallback: "Remove") ?? "Remove", systemImage: "trash")
                }
            }
        }
    }
}
