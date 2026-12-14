import SwiftUI

struct SearchView: View {
    @EnvironmentObject private var appState: VesselAppState
    let palette: VesselPalette
    let i18n: VesselI18n

    @State private var query: String = ""
    @State private var selectedPluginFilter: String = "all"
    @State private var selectedTypeFilter: String = "all" // all, movie, series, anime

    private var typeFilteredResults: [MediaItem] {
        switch selectedTypeFilter {
        case "movie":
            return appState.searchResults.filter { $0.mediaType.lowercased() == "movie" && $0.isAnime != true }
        case "series":
            return appState.searchResults.filter { $0.mediaType.lowercased() == "series" && $0.isAnime != true }
        case "anime":
            return appState.searchResults.filter { $0.isAnime == true }
        default:
            return appState.searchResults
        }
    }

    private var filteredResults: [MediaItem] {
        if selectedPluginFilter == "all" {
            return typeFilteredResults
        }
        return typeFilteredResults.filter { $0.pluginId == selectedPluginFilter }
    }

    private var availablePluginIds: [String] {
        var seen = Set<String>()
        var ordered: [String] = []
        for item in typeFilteredResults {
            if seen.insert(item.pluginId).inserted {
                ordered.append(item.pluginId)
            }
        }
        return ordered
    }

    private var groupedResults: [(pluginId: String, pluginName: String, items: [MediaItem])] {
        availablePluginIds.compactMap { pid in
            let items = typeFilteredResults.filter { $0.pluginId == pid }
            guard !items.isEmpty else { return nil }
            let name = appState.plugins.first(where: { $0.id == pid })?.name ?? pid
            return (pluginId: pid, pluginName: name, items: items)
        }
    }

    var body: some View {
        VStack(spacing: 0) {
            // Custom Glass Search Header
            VStack(alignment: .leading, spacing: 14) {
                VesselPageHeader(
                    title: i18n.t("nav.search", fallback: "Search"),
                    showBack: !appState.searchResults.isEmpty || !query.isEmpty || selectedPluginFilter != "all" || selectedTypeFilter != "all",
                    palette: palette,
                    onBack: {
                        withAnimation(.spring(response: 0.28, dampingFraction: 0.85)) {
                            if selectedPluginFilter != "all" {
                                selectedPluginFilter = "all"
                            } else {
                                query = ""
                                selectedTypeFilter = "all"
                                appState.searchResults = []
                                appState.isSearching = false
                            }
                        }
                    }
                )

                HStack(spacing: 12) {
                    VesselTextField(
                        placeholder: i18n.t("search.placeholder", fallback: "Search movies, series, anime across all plugins..."),
                        text: $query,
                        icon: "magnifyingglass",
                        palette: palette
                    )
                    .onSubmit { triggerSearch() }

                    if appState.isSearching {
                        VesselGlassButton(title: i18n.t("common.cancel", fallback: "Cancel"), systemImage: "xmark", palette: palette) {
                            Task {
                                await appState.bridge.cancelSearch()
                                appState.isSearching = false
                            }
                        }
                    } else {
                        VesselPrimaryButton(
                            title: i18n.t("common.search", fallback: "Search"),
                            systemImage: "magnifyingglass",
                            palette: palette
                        ) {
                            triggerSearch()
                        }
                    }
                }

                // Type Filter Row (All / Movies / Series / Anime)
                HStack(spacing: 8) {
                    typeChip(id: "all", label: i18n.t("common.all", fallback: "All"))
                    typeChip(id: "movie", label: i18n.t("search.type_movie", fallback: "Movies"))
                    typeChip(id: "series", label: i18n.t("search.type_series", fallback: "Series"))
                    typeChip(id: "anime", label: "Anime")
                    Spacer()
                }

                if !availablePluginIds.isEmpty {
                    ScrollView(.horizontal, showsIndicators: false) {
                        HStack(spacing: 8) {
                            filterChip(id: "all", label: "\(i18n.t("common.all", fallback: "All")) (\(typeFilteredResults.count))")
                            ForEach(availablePluginIds, id: \.self) { pid in
                                let name = appState.plugins.first(where: { $0.id == pid })?.name ?? pid
                                let count = typeFilteredResults.filter { $0.pluginId == pid }.count
                                filterChip(id: pid, label: "\(name) (\(count))")
                            }
                        }
                    }
                }
            }
            .padding(.horizontal, 28)
            .padding(.top, 52)
            .padding(.bottom, 14)

            ScrollView(.vertical, showsIndicators: false) {
                if filteredResults.isEmpty && appState.isSearching {
                    VStack(spacing: 20) {
                        VesselShelfSkeleton(palette: palette)
                        VesselShelfSkeleton(palette: palette)
                    }
                    .padding(.top, 12)
                    .transition(.opacity)
                } else if filteredResults.isEmpty && !appState.isSearching {
                    VesselEmptyStateView(
                        icon: "magnifyingglass",
                        title: i18n.t("search.title", fallback: "Instant Multi-Source Search"),
                        subtitle: i18n.t("search.subtitle", fallback: "Titles Container and all enabled plugins are queried in parallel."),
                        palette: palette
                    )
                    .padding(.top, 40)
                } else if selectedPluginFilter == "all" {
                    // Grouped by Plugin under clear section headers
                    LazyVStack(alignment: .leading, spacing: 26) {
                        ForEach(groupedResults, id: \.pluginId) { group in
                            VStack(alignment: .leading, spacing: 12) {
                                HStack(spacing: 10) {
                                    Text(group.pluginName)
                                        .font(.title3.bold())
                                        .foregroundStyle(palette.textPrimary)
                                    VesselBadge(text: "\(group.items.count)", color: palette.accentSecondary)
                                    Spacer()
                                    Button {
                                        withAnimation(.easeInOut(duration: 0.2)) {
                                            selectedPluginFilter = group.pluginId
                                        }
                                    } label: {
                                        Text(i18n.t("common.see_all", fallback: "See All"))
                                            .font(.caption.weight(.semibold))
                                            .foregroundStyle(palette.accent)
                                    }
                                    .buttonStyle(.plain)
                                }
                                .padding(.horizontal, 28)

                                ScrollView(.horizontal, showsIndicators: false) {
                                    LazyHStack(spacing: 16) {
                                        ForEach(group.items) { item in
                                            NavigationLink {
                                                DetailsView(item: item, palette: palette, i18n: i18n)
                                            } label: {
                                                MediaPosterCard(
                                                    item: item,
                                                    palette: palette,
                                                    cornerStyle: appState.uiPreferences.cornerStyle,
                                                    cardSize: appState.uiPreferences.cardSize,
                                                    aspectRatio: appState.uiPreferences.cardAspectRatio,
                                                    showRatingChip: appState.uiPreferences.showRatingChip
                                                )
                                            }
                                            .buttonStyle(.plain)
                                            .vesselMediaContextMenu(item: item, appState: appState)
                                        }
                                    }
                                    .padding(.horizontal, 28)
                                    .padding(.vertical, 4)
                                }
                            }
                        }
                    }
                    .padding(.vertical, 12)
                } else {
                    LazyVGrid(
                        columns: [GridItem(.adaptive(minimum: 148, maximum: 174), spacing: 18)],
                        spacing: 20
                    ) {
                        ForEach(filteredResults) { item in
                            NavigationLink {
                                DetailsView(item: item, palette: palette, i18n: i18n)
                            } label: {
                                MediaPosterCard(
                                    item: item,
                                    palette: palette,
                                    cornerStyle: appState.uiPreferences.cornerStyle,
                                    cardSize: appState.uiPreferences.cardSize,
                                    aspectRatio: appState.uiPreferences.cardAspectRatio,
                                    showRatingChip: appState.uiPreferences.showRatingChip
                                )
                            }
                            .buttonStyle(.plain)
                            .vesselMediaContextMenu(item: item, appState: appState)
                        }
                    }
                    .padding(.horizontal, 28)
                    .padding(.vertical, 12)
                }
            }
        }
        .background(Color.clear)
    }

    private func typeChip(id: String, label: String) -> some View {
        let active = selectedTypeFilter == id
        return Button {
            withAnimation(.easeInOut(duration: 0.2)) {
                selectedTypeFilter = id
                selectedPluginFilter = "all"
            }
        } label: {
            Text(label)
                .font(.caption.weight(.bold))
                .foregroundStyle(active ? .black : palette.textPrimary)
                .padding(.horizontal, 12)
                .padding(.vertical, 6)
                .background(active ? palette.accentSecondary : palette.bgElevated.opacity(0.7), in: Capsule())
        }
        .buttonStyle(.plain)
    }

    private func filterChip(id: String, label: String) -> some View {
        let active = selectedPluginFilter == id
        return Button {
            withAnimation(.easeInOut(duration: 0.2)) {
                selectedPluginFilter = id
            }
        } label: {
            Text(label)
                .font(.caption.weight(.bold))
                .foregroundStyle(active ? .black : palette.textPrimary)
                .padding(.horizontal, 13)
                .padding(.vertical, 7)
                .background(active ? palette.accent : palette.bgSurface, in: Capsule())
                .overlay(Capsule().strokeBorder(active ? palette.accent : palette.border.opacity(0.6), lineWidth: 1))
        }
        .buttonStyle(.plain)
    }

    private func triggerSearch() {
        let trimmed = query.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !trimmed.isEmpty else { return }
        appState.searchResults = []
        appState.isSearching = true
        selectedPluginFilter = "all"
        Task {
            do {
                try await appState.bridge.searchStreams(query: trimmed)
            } catch {
                appState.isSearching = false
                appState.handleError(error)
            }
        }
    }
}
