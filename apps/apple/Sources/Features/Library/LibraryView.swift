import SwiftUI

struct LibraryView: View {
    @EnvironmentObject private var appState: VesselAppState
    let palette: VesselPalette
    let i18n: VesselI18n

    @State private var selectedFilter: String = "all"

    private let filters: [(id: String, label: String)] = [
        ("all", "All"),
        ("watching", "Watching"),
        ("plan_to_watch", "Plan to Watch"),
        ("completed", "Completed"),
        ("on_hold", "On Hold"),
        ("dropped", "Dropped"),
    ]

    private var filteredItems: [LibraryItemModel] {
        if selectedFilter == "all" { return appState.libraryItems }
        return appState.libraryItems.filter { $0.status == selectedFilter }
    }

    var body: some View {
        ScrollView(.vertical, showsIndicators: false) {
            VStack(alignment: .leading, spacing: 22) {
                HStack {
                    VesselPageHeader(
                        title: i18n.t("nav.library", fallback: "Library"),
                        palette: palette
                    )
                    VesselIconCircleButton(systemImage: "arrow.clockwise", palette: palette) {
                        Task { await appState.refreshLibrary() }
                    }
                }

                // Stats strip
                HStack(spacing: 12) {
                    statBox(value: "\(appState.libraryStats.totalItems)", label: "TOTAL", color: palette.accent)
                    statBox(value: "\(appState.libraryStats.watching)", label: "WATCHING", color: palette.accentSecondary)
                    statBox(value: "\(appState.libraryStats.completed)", label: "COMPLETED", color: palette.success)
                    statBox(value: "\(appState.libraryStats.planToWatch)", label: "PLANNED", color: palette.warning)
                }

                // Status filter pills
                ScrollView(.horizontal, showsIndicators: false) {
                    HStack(spacing: 8) {
                        ForEach(filters, id: \.id) { f in
                            let active = selectedFilter == f.id
                            Button {
                                selectedFilter = f.id
                            } label: {
                                Text(f.label)
                                    .font(.caption.weight(.bold))
                                    .foregroundStyle(active ? .black : palette.textPrimary)
                                    .padding(.horizontal, 14)
                                    .padding(.vertical, 7)
                                    .background(active ? palette.accent : palette.bgSurface, in: Capsule())
                                    .overlay(Capsule().strokeBorder(active ? palette.accent : palette.border.opacity(0.6), lineWidth: 1))
                            }
                            .buttonStyle(.plain)
                        }
                    }
                }

                if filteredItems.isEmpty {
                    VesselEmptyStateView(
                        icon: "books.vertical",
                        title: i18n.t("library.emptyTitle", fallback: "Your Library is Empty"),
                        subtitle: i18n.t("library.emptySubtitle", fallback: "Bookmark movies, series, or anime from any detail screen."),
                        palette: palette
                    )
                    .padding(.top, 30)
                } else {
                    LazyVGrid(
                        columns: [GridItem(.adaptive(minimum: 148, maximum: 174), spacing: 18)],
                        spacing: 20
                    ) {
                        ForEach(filteredItems) { lib in
                            let media = MediaItem(
                                pluginId: lib.pluginId,
                                nativeId: lib.nativeId,
                                title: lib.title,
                                mediaType: lib.mediaType,
                                posterUrl: lib.posterUrl,
                                backdropUrl: lib.backdropUrl,
                                year: lib.year,
                                rating: lib.rating
                            )
                            NavigationLink {
                                DetailsView(item: media, palette: palette, i18n: i18n)
                            } label: {
                                MediaPosterCard(
                                    item: media,
                                    palette: palette,
                                    cornerStyle: appState.uiPreferences.cornerStyle,
                                    cardSize: appState.uiPreferences.cardSize,
                                    aspectRatio: appState.uiPreferences.cardAspectRatio,
                                    showRatingChip: appState.uiPreferences.showRatingChip
                                )
                            }
                            .buttonStyle(.plain)
                        }
                    }
                }
            }
            .frame(maxWidth: .infinity, alignment: .leading)
            .padding(.horizontal, 28)
            .padding(.top, 38)
            .padding(.bottom, 36)
        }
        .background(Color.clear)
        .task { await appState.refreshLibrary() }
    }

    private func statBox(value: String, label: String, color: Color) -> some View {
        VStack(alignment: .leading, spacing: 4) {
            Text(label)
                .font(.system(size: 9, weight: .bold))
                .tracking(1.1)
                .foregroundStyle(palette.textMuted)
            Text(value)
                .font(.title2.bold().monospacedDigit())
                .foregroundStyle(color)
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .padding(14)
        .vesselCardSurface(palette: palette, cornerRadius: 14)
    }
}
