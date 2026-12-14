import SwiftUI

struct DetailsView: View {
    @EnvironmentObject private var appState: VesselAppState
    @Environment(\.dismiss) private var dismiss
    @Environment(\.openURL) private var openURL
    let item: MediaItem
    let palette: VesselPalette
    let i18n: VesselI18n

    @State private var details: MediaDetails?
    @State private var isLoading: Bool = true
    @State private var selectedSeasonNumber: Int = 1
    @State private var episodeProgress: [String: WatchProgressItem] = [:]
    @State private var crossSourceMatches: [CrossSourceMatch] = []
    @State private var crossSourceQuery: String = ""
    @State private var isScanningCrossSources: Bool = false
    @State private var showCrossSourcesSheet: Bool = false
    @State private var streams: [StreamCandidate] = []
    @State private var showStreamPicker: Bool = false
    @State private var activeEpisode: EpisodeItem?
    @State private var libraryStatus: String?
    @State private var episodeSearchQuery: String = ""
    @State private var reverseEpisodeOrder: Bool = false
    @State private var showFullOverview: Bool = false
    @State private var loadingStreamId: String? = nil
    @State private var showFixMatchSheet: Bool = false
    @State private var fixMatchQuery: String = ""
    @State private var fixMatchProvider: String = "all"
    @State private var fixMatchHits: [VesselCoreBridge.MetadataSearchHitModel] = []
    @State private var isSearchingFixMatch: Bool = false
    @State private var linkedSources: [LinkedSourceModel] = []

    private func formattedAirDate(_ raw: String) -> String {
        let trimmed = raw.trimmingCharacters(in: .whitespacesAndNewlines)
        let prefix = String(trimmed.prefix(10))
        let inFmt = DateFormatter()
        inFmt.locale = Locale(identifier: "en_US_POSIX")
        inFmt.dateFormat = "yyyy-MM-dd"
        guard let date = inFmt.date(from: prefix) else { return trimmed }
        let outFmt = DateFormatter()
        outFmt.locale = Locale(identifier: i18n.locale)
        outFmt.dateStyle = .medium
        outFmt.timeStyle = .none
        return outFmt.string(from: date)
    }

    private var effectiveDetails: MediaDetails? {
        appState.enrichedDetails[item.id] ?? details
    }

    private var allEpisodes: [EpisodeItem] {
        effectiveDetails?.seasons?.flatMap(\.episodes) ?? []
    }

    private var overallWatchedPercent: Double {
        if !allEpisodes.isEmpty {
            let watchedCount = allEpisodes.filter { ep in
                (episodeProgress[ep.nativeId]?.progressRatio ?? 0) >= 0.85
            }.count
            return Double(watchedCount) / Double(allEpisodes.count)
        }
        return episodeProgress.values.first?.progressRatio ?? 0
    }

    private var localizedMediaType: String {
        let raw = (effectiveDetails?.mediaType ?? item.mediaType).lowercased()
        switch raw {
        case "movie": return i18n.t("search.type_movie", fallback: "Movie")
        case "series": return i18n.t("search.type_series", fallback: "Series")
        case "live": return i18n.t("nav.live_tv", fallback: "Live TV")
        default: return raw.uppercased()
        }
    }

    private func localizedLibraryStatus(_ status: String) -> String {
        switch status {
        case "watching": return i18n.t("library.watching", fallback: "Watching")
        case "plan_to_watch": return i18n.t("library.plan_to_watch", fallback: "Plan to Watch")
        case "completed": return i18n.t("library.completed", fallback: "Completed")
        case "on_hold": return i18n.t("library.on_hold", fallback: "On Hold")
        case "dropped": return i18n.t("library.dropped", fallback: "Dropped")
        default: return status.replacingOccurrences(of: "_", with: " ").capitalized
        }
    }

    var body: some View {
        ScrollView(.vertical, showsIndicators: false) {
            VStack(alignment: .leading, spacing: 24) {
                heroHeader

                VStack(alignment: .leading, spacing: 22) {
                    // Action Row
                    HStack(spacing: 12) {
                        VesselPrimaryButton(
                            title: loadingStreamId == "__primary__"
                                ? i18n.t("details.scanning_sources", fallback: "Scanning...")
                                : i18n.t("details.play", fallback: "Play"),
                            systemImage: loadingStreamId == "__primary__" ? "hourglass" : "play.fill",
                            palette: palette
                        ) {
                            Task { await loadStreams(episode: allEpisodes.first, forcePicker: false) }
                        }
                        .disabled(loadingStreamId != nil)

                        Menu {
                            ForEach(["watching", "plan_to_watch", "completed", "on_hold", "dropped"], id: \.self) { status in
                                Button {
                                    Task { await setLibraryStatus(status) }
                                } label: {
                                    if libraryStatus == status {
                                        Label(localizedLibraryStatus(status), systemImage: "checkmark")
                                    } else {
                                        Text(localizedLibraryStatus(status))
                                    }
                                }
                            }
                            if libraryStatus != nil {
                                Divider()
                                Button(i18n.t("details.remove_library", fallback: "Remove from Library"), role: .destructive) {
                                    Task { await removeLibraryStatus() }
                                }
                            }
                        } label: {
                            HStack(spacing: 7) {
                                Image(systemName: libraryStatus == nil ? "bookmark" : "bookmark.fill")
                                Text(libraryStatus.map(localizedLibraryStatus) ?? i18n.t("details.add_library", fallback: "Add to Library"))
                                    .lineLimit(1)
                            }
                            .font(.subheadline.weight(.semibold))
                            .foregroundStyle(palette.textPrimary)
                            .padding(.horizontal, 15)
                            .padding(.vertical, 10)
                            .background(palette.bgElevated.opacity(0.75), in: Capsule())
                            .overlay(Capsule().strokeBorder(Color.white.opacity(0.14), lineWidth: 1))
                        }
                        .menuStyle(.borderlessButton)
                        .fixedSize()

                        VesselGlassButton(
                            title: isScanningCrossSources
                                ? i18n.t("details.scanning_sources", fallback: "Scanning...")
                                : i18n.t("details.other_sources", fallback: "Other Sources"),
                            systemImage: "square.stack.3d.up",
                            badgeCount: crossSourceMatches.count,
                            palette: palette
                        ) {
                            showCrossSourcesSheet = true
                        }

                        VesselGlassButton(
                            title: i18n.t("detail.fix_match", fallback: "Fix Match"),
                            systemImage: "wand.and.stars",
                            palette: palette
                        ) {
                            fixMatchQuery = effectiveDetails?.title ?? item.title
                            showFixMatchSheet = true
                            Task { await runFixMatchSearch() }
                        }

                        if let trailerStr = effectiveDetails?.trailerUrl, let url = URL(string: trailerStr) {
                            VesselGlassButton(
                                title: i18n.t("details.trailer", fallback: "Trailer"),
                                systemImage: "film",
                                palette: palette
                            ) {
                                openURL(url)
                            }
                        }

                        Spacer(minLength: 0)
                    }

                    // Rich Metadata Strip (External IDs + Status + Plugin Source)
                    metadataStrip

                    // Watch Progress Card
                    if overallWatchedPercent > 0 {
                        VStack(alignment: .leading, spacing: 7) {
                            HStack {
                                Text(i18n.t("details.overall_progress", fallback: "Overall Watched Progress"))
                                    .font(.caption.bold())
                                    .foregroundStyle(palette.textMuted)
                                Spacer()
                                Text("\(Int(overallWatchedPercent * 100))%")
                                    .font(.caption.bold().monospacedDigit())
                                    .foregroundStyle(palette.accent)
                            }
                            GeometryReader { geo in
                                ZStack(alignment: .leading) {
                                    Capsule().fill(palette.bgElevated)
                                    Capsule().fill(palette.accent)
                                        .frame(width: geo.size.width * overallWatchedPercent)
                                }
                            }
                            .frame(height: 6)
                        }
                        .padding(14)
                        .vesselCardSurface(palette: palette, cornerRadius: 14)
                    }

                    // Synopsis
                    if let overview = effectiveDetails?.overview ?? item.overview, !overview.isEmpty {
                        VStack(alignment: .leading, spacing: 8) {
                            Text(overview)
                                .font(.body)
                                .foregroundStyle(palette.textPrimary.opacity(0.88))
                                .lineSpacing(5)
                                .lineLimit(showFullOverview ? nil : 4)
                            if overview.count > 260 {
                                Button {
                                    withAnimation(.easeInOut(duration: 0.2)) {
                                        showFullOverview.toggle()
                                    }
                                } label: {
                                    Text(showFullOverview
                                         ? i18n.t("common.show_less", fallback: "Show Less")
                                         : i18n.t("common.show_more", fallback: "Show More"))
                                        .font(.caption.weight(.bold))
                                        .foregroundStyle(palette.accent)
                                }
                                .buttonStyle(.plain)
                            }
                        }
                        .padding(16)
                        .frame(maxWidth: .infinity, alignment: .leading)
                        .vesselCardSurface(palette: palette, cornerRadius: 16)
                    } else if isLoading {
                        VesselShimmerBlock(palette: palette, cornerRadius: 14)
                            .frame(height: 84)
                    }

                    // Episodes Section
                    if let seasons = effectiveDetails?.seasons, !seasons.isEmpty {
                        episodesSection(seasons: seasons)
                    } else if isLoading && item.mediaType.lowercased() == "series" {
                        VStack(spacing: 12) {
                            ForEach(0..<3, id: \.self) { _ in
                                VesselShimmerBlock(palette: palette, cornerRadius: 16)
                                    .frame(height: 112)
                            }
                        }
                    }
                }
                .padding(.horizontal, 28)
                .padding(.bottom, 40)
            }
        }
        .background(Color.clear)
        .navigationBarBackButtonHidden(true)
        .overlay(alignment: .topLeading) {
            VesselIconCircleButton(systemImage: "chevron.left", palette: palette, size: 36) {
                dismiss()
            }
            .padding(.leading, 22)
            .padding(.top, 42)
        }
        .animation(.easeInOut(duration: 0.3), value: effectiveDetails?.overview)
        .animation(.easeInOut(duration: 0.3), value: effectiveDetails?.seasons?.count)
        .task { await loadDetailsAndCrossSources() }
        .onChange(of: appState.enrichedDetails[item.id]) { _, updated in
            if let updated, details?.seasons == nil, let firstS = updated.seasons?.first?.seasonNumber {
                selectedSeasonNumber = firstS
            }
        }
        .sheet(isPresented: $showStreamPicker) { streamPickerSheet }
        .sheet(isPresented: $showCrossSourcesSheet) { crossSourcesSheet }
        .sheet(isPresented: $showFixMatchSheet) { fixMatchSheet }
    }

    // MARK: - Cinematic Soft-Blended Hero Header

    private var heroHeader: some View {
        ZStack(alignment: .bottomLeading) {
            // Backdrop artwork with soft edge blending on left, top, right, and bottom
            AsyncImage(url: (effectiveDetails?.backdropUrl ?? item.backdropUrl ?? effectiveDetails?.posterUrl ?? item.posterUrl).flatMap(URL.init(string:))) { phase in
                if case .success(let img) = phase {
                    img.resizable().scaledToFill()
                } else {
                    LinearGradient(
                        colors: [palette.bgElevated, palette.bgSurface],
                        startPoint: .topLeading,
                        endPoint: .bottomTrailing
                    )
                }
            }
            .frame(height: 440)
            .clipped()
            .overlay {
                // Soft vertical fade into page canvas
                LinearGradient(
                    colors: [palette.bgBase.opacity(0.35), .clear, palette.bgBase.opacity(0.72), palette.bgBase],
                    startPoint: .top,
                    endPoint: .bottom
                )
            }
            .overlay {
                // Soft leading edge blend so sidebar never creates a harsh vertical cut
                HStack(spacing: 0) {
                    LinearGradient(
                        colors: [palette.bgBase, palette.bgBase.opacity(0.78), palette.bgBase.opacity(0.32), .clear],
                        startPoint: .leading,
                        endPoint: .trailing
                    )
                    .frame(width: 150)
                    Spacer()
                }
            }
            .overlay {
                // Subtle trailing vignette for balanced cinema framing
                HStack(spacing: 0) {
                    Spacer()
                    LinearGradient(
                        colors: [.clear, palette.bgBase.opacity(0.45)],
                        startPoint: .leading,
                        endPoint: .trailing
                    )
                    .frame(width: 90)
                }
            }

            HStack(alignment: .bottom, spacing: 24) {
                // Sharp Poster Artwork
                AsyncImage(url: (effectiveDetails?.posterUrl ?? item.posterUrl).flatMap(URL.init(string:))) { phase in
                    if case .success(let img) = phase {
                        img.resizable().scaledToFill()
                    } else {
                        ZStack {
                            palette.bgElevated
                            Image(systemName: "film")
                                .font(.title)
                                .foregroundStyle(palette.textMuted)
                        }
                    }
                }
                .frame(width: 156, height: 232)
                .clipShape(RoundedRectangle(cornerRadius: 16, style: .continuous))
                .overlay(RoundedRectangle(cornerRadius: 16, style: .continuous).strokeBorder(.white.opacity(0.2), lineWidth: 1))
                .shadow(color: .black.opacity(0.55), radius: 22, y: 10)

                VStack(alignment: .leading, spacing: 10) {
                    // Metadata Pills Row
                    HStack(spacing: 8) {
                        VesselBadge(text: localizedMediaType, color: palette.accent)
                        if let year = effectiveDetails?.year ?? item.year {
                            VesselBadge(text: String(year), color: palette.textMuted)
                        }
                        if let rating = effectiveDetails?.rating ?? item.rating, rating > 0 {
                            VesselBadge(text: String(format: "★ %.1f", rating), color: palette.warning)
                        }
                        if let status = effectiveDetails?.status, !status.isEmpty {
                            VesselBadge(text: status, color: palette.success)
                        }
                        if let seasons = effectiveDetails?.seasons, !seasons.isEmpty {
                            let sLabel = i18n.t("details.season_short", fallback: "Season")
                            let eLabel = i18n.t("details.episodes", fallback: "Episodes")
                            VesselBadge(text: "\(seasons.count) \(sLabel) · \(allEpisodes.count) \(eLabel)", color: palette.accentSecondary)
                        }
                    }

                    Text(effectiveDetails?.title ?? item.title)
                        .font(.system(size: 36, weight: .heavy, design: .rounded))
                        .foregroundStyle(palette.textPrimary)
                        .lineLimit(2)
                        .shadow(color: .black.opacity(0.35), radius: 8, y: 2)

                    if let orig = effectiveDetails?.originalTitle,
                       !orig.isEmpty,
                       orig.caseInsensitiveCompare(effectiveDetails?.title ?? item.title) != .orderedSame {
                        Text(orig)
                            .font(.subheadline.weight(.medium))
                            .foregroundStyle(palette.textMuted)
                    }

                    if let genres = effectiveDetails?.genres, !genres.isEmpty {
                        ScrollView(.horizontal, showsIndicators: false) {
                            HStack(spacing: 6) {
                                ForEach(genres.prefix(6), id: \.self) { genre in
                                    Text(genre)
                                        .font(.caption.weight(.semibold))
                                        .foregroundStyle(palette.textPrimary.opacity(0.9))
                                        .padding(.horizontal, 10)
                                        .padding(.vertical, 4)
                                        .background(palette.bgElevated.opacity(0.75), in: Capsule())
                                        .overlay(Capsule().strokeBorder(.white.opacity(0.1), lineWidth: 0.75))
                                }
                            }
                        }
                    }
                }
                Spacer(minLength: 0)
            }
            .padding(.horizontal, 28)
            .padding(.bottom, 22)
        }
    }

    // MARK: - Enriched Metadata Strip

    @ViewBuilder
    private var metadataStrip: some View {
        let ext = effectiveDetails?.externalIds ?? item.externalIds
        let pluginName = appState.plugins.first(where: { $0.id == item.pluginId })?.name ?? item.pluginId
        let hasIds = ext?.imdbId != nil || ext?.tmdbId != nil || ext?.anilistId != nil || ext?.malId != nil

        if hasIds || !pluginName.isEmpty {
            ScrollView(.horizontal, showsIndicators: false) {
                HStack(spacing: 8) {
                    VesselBadge(text: pluginName, color: palette.accentSecondary)
                    if let imdb = ext?.imdbId, !imdb.isEmpty {
                        VesselBadge(text: "IMDb · \(imdb)", color: palette.warning)
                    }
                    if let tmdb = ext?.tmdbId, !tmdb.isEmpty {
                        VesselBadge(text: "TMDB · #\(tmdb)", color: palette.accent)
                    }
                    if let ani = ext?.anilistId, !ani.isEmpty {
                        VesselBadge(text: "AniList · #\(ani)", color: palette.success)
                    }
                    if let mal = ext?.malId, !mal.isEmpty {
                        VesselBadge(text: "MAL · #\(mal)", color: palette.textMuted)
                    }
                }
            }
        }
    }

    // MARK: - Episodes Section

    private func episodesSection(seasons: [SeasonItem]) -> some View {
        VStack(alignment: .leading, spacing: 16) {
            HStack(spacing: 10) {
                Label(i18n.t("details.episodes", fallback: "Episodes"), systemImage: "list.bullet.rectangle")
                    .font(.title3.bold())
                    .foregroundStyle(palette.textPrimary)
                Spacer()
                Menu {
                    Button {
                        let seasonEps = seasons.first(where: { $0.seasonNumber == selectedSeasonNumber })?.episodes ?? []
                        Task { await batchMarkWatched(episodes: seasonEps, completed: true) }
                    } label: {
                        Label(i18n.t("detail.mark_season_watched", fallback: "Mark Season Watched"), systemImage: "checkmark.circle.fill")
                    }
                    Button {
                        let seasonEps = seasons.first(where: { $0.seasonNumber == selectedSeasonNumber })?.episodes ?? []
                        Task { await batchMarkWatched(episodes: seasonEps, completed: false) }
                    } label: {
                        Label(i18n.t("detail.mark_season_unwatched", fallback: "Mark Season Unwatched"), systemImage: "circle")
                    }
                } label: {
                    Image(systemName: "checkmark.circle")
                        .font(.subheadline.weight(.semibold))
                        .foregroundStyle(palette.textPrimary)
                        .frame(width: 34, height: 34)
                        .background(palette.bgSurface.opacity(0.85), in: Circle())
                        .overlay(Circle().strokeBorder(.white.opacity(0.14), lineWidth: 1))
                }
                .menuStyle(.borderlessButton)
                .fixedSize()
                VesselTextField(
                    placeholder: i18n.t("details.search_episodes", fallback: "Search episodes..."),
                    text: $episodeSearchQuery,
                    icon: "magnifyingglass",
                    palette: palette
                )
                .frame(width: 210)
                VesselIconCircleButton(
                    systemImage: reverseEpisodeOrder ? "arrow.up" : "arrow.down",
                    palette: palette,
                    size: 34,
                    active: reverseEpisodeOrder
                ) {
                    withAnimation(.easeInOut(duration: 0.2)) {
                        reverseEpisodeOrder.toggle()
                    }
                }
            }

            // Season selector pills
            ScrollView(.horizontal, showsIndicators: false) {
                HStack(spacing: 8) {
                    ForEach(seasons) { s in
                        let active = selectedSeasonNumber == s.seasonNumber
                        let seasonTitle = s.name ?? "\(i18n.t("details.season_short", fallback: "Season")) \(s.seasonNumber)"
                        Button {
                            withAnimation(.easeInOut(duration: 0.2)) {
                                selectedSeasonNumber = s.seasonNumber
                            }
                        } label: {
                            Text("\(seasonTitle) (\(s.episodes.count))")
                                .font(.caption.bold())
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

            let baseEpisodes = seasons.first(where: { $0.seasonNumber == selectedSeasonNumber })?.episodes ?? []
            let filteredEpisodes: [EpisodeItem] = {
                let q = episodeSearchQuery.trimmingCharacters(in: .whitespacesAndNewlines).lowercased()
                let list = q.isEmpty ? baseEpisodes : baseEpisodes.filter {
                    ($0.title ?? "").lowercased().contains(q) || "\($0.episodeNumber)".contains(q)
                }
                return reverseEpisodeOrder ? list.reversed() : list
            }()
            LazyVStack(spacing: appState.uiPreferences.episodeLayout == "compact" ? 8 : 12) {
                ForEach(filteredEpisodes) { ep in
                    let prog = episodeProgress[ep.nativeId]
                    let epFallback = "\(i18n.t("details.episode_short", fallback: "Episode")) \(ep.episodeNumber)"
                    let isThisLoading = loadingStreamId == ep.nativeId
                    HStack(spacing: 16) {
                        Button {
                            Task { await loadStreams(episode: ep, forcePicker: false) }
                        } label: {
                            HStack(spacing: 16) {
                                ZStack(alignment: .bottomLeading) {
                                    AsyncImage(url: (ep.thumbnailUrl ?? effectiveDetails?.backdropUrl ?? item.posterUrl).flatMap(URL.init(string:))) { phase in
                                        if case .success(let img) = phase {
                                            img.resizable().scaledToFill()
                                        } else {
                                            ZStack {
                                                palette.bgElevated
                                                Image(systemName: "play.circle.fill")
                                                    .font(.title2)
                                                    .foregroundStyle(palette.accent)
                                            }
                                        }
                                    }
                                    .frame(width: 176, height: 99)
                                    .clipped()

                                    if isThisLoading {
                                        ZStack {
                                            Color.black.opacity(0.62)
                                            VStack(spacing: 6) {
                                                ProgressView()
                                                    .tint(palette.accent)
                                                    .scaleEffect(0.95)
                                                Text(i18n.t("details.scanning_sources", fallback: "Scanning..."))
                                                    .font(.caption2.bold())
                                                    .foregroundStyle(.white)
                                            }
                                        }
                                        .frame(width: 176, height: 99)
                                        .transition(.opacity)
                                    }

                                    if let ratio = prog?.progressRatio, ratio > 0 {
                                        GeometryReader { geo in
                                            ZStack(alignment: .leading) {
                                                Rectangle().fill(.black.opacity(0.55))
                                                Rectangle().fill(palette.accent)
                                                    .frame(width: geo.size.width * min(1, ratio))
                                            }
                                        }
                                        .frame(height: 3.5)
                                    }
                                }
                                .frame(width: 176, height: 99)
                                .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))

                                VStack(alignment: .leading, spacing: 6) {
                                    HStack {
                                        Text("\(ep.episodeNumber). \(ep.title ?? epFallback)")
                                            .font(.headline.weight(.bold))
                                            .foregroundStyle(palette.textPrimary)
                                            .lineLimit(1)
                                        Spacer()
                                        if let airDate = ep.airDate, !airDate.isEmpty {
                                            VesselBadge(text: formattedAirDate(airDate), color: palette.textMuted)
                                        }
                                    }
                                    if !appState.uiPreferences.spoilerFreeEpisodes, let ov = ep.overview, !ov.isEmpty {
                                        Text(ov)
                                            .font(.subheadline)
                                            .foregroundStyle(palette.textMuted)
                                            .lineLimit(2)
                                    }
                                }
                            }
                            .contentShape(Rectangle())
                        }
                        .buttonStyle(.plain)
                        .disabled(loadingStreamId != nil)

                        // Quick per-episode Play & Find Sources buttons
                        HStack(spacing: 8) {
                            VesselIconCircleButton(
                                systemImage: isThisLoading ? "hourglass" : "play.fill",
                                palette: palette,
                                size: 36,
                                active: isThisLoading
                            ) {
                                Task { await loadStreams(episode: ep, forcePicker: false) }
                            }
                            .disabled(loadingStreamId != nil)

                            VesselIconCircleButton(
                                systemImage: "server.rack",
                                palette: palette,
                                size: 36
                            ) {
                                Task { await loadStreams(episode: ep, forcePicker: true) }
                            }
                            .disabled(loadingStreamId != nil)
                        }
                    }
                    .padding(14)
                    .vesselCardSurface(palette: palette, cornerRadius: 16)
                    .overlay(
                        RoundedRectangle(cornerRadius: 16, style: .continuous)
                            .strokeBorder(isThisLoading ? palette.accent : .clear, lineWidth: 1.5)
                    )
                    .animation(.easeInOut(duration: 0.2), value: isThisLoading)
                }
            }
        }
    }

    // MARK: - Stream Picker Sheet

    private var streamPickerSheet: some View {
        VStack(spacing: 0) {
            VesselModalHeader(
                title: i18n.t("details.select_stream", fallback: "Select Stream"),
                subtitle: "\(streams.count) \(i18n.t("details.sources_available", fallback: "sources available"))",
                palette: palette
            ) {
                showStreamPicker = false
            }
            ScrollView {
                LazyVStack(spacing: 10) {
                    ForEach(streams) { candidate in
                        Button {
                            showStreamPicker = false
                            Task {
                                await appState.playerController.play(
                                    candidate: candidate,
                                    allCandidates: streams,
                                    title: effectiveDetails?.title ?? item.title,
                                    subtitle: activeEpisode.map { "S\($0.seasonNumber)E\($0.episodeNumber) · \($0.title ?? "")" },
                                    media: item,
                                    episodeNativeId: activeEpisode?.nativeId,
                                    seasonNumber: activeEpisode?.seasonNumber,
                                    episodeNumber: activeEpisode?.episodeNumber,
                                    resumePositionMs: activeEpisode.flatMap { episodeProgress[$0.nativeId]?.positionMs } ?? 0,
                                    bridge: appState.bridge
                                )
                            }
                        } label: {
                            HStack {
                                VStack(alignment: .leading, spacing: 3) {
                                    Text(candidate.label).font(.subheadline.bold()).foregroundStyle(palette.textPrimary)
                                    Text(candidate.url).font(.caption2.monospaced()).foregroundStyle(palette.textMuted).lineLimit(1)
                                }
                                Spacer()
                                if let q = candidate.quality {
                                    VesselBadge(text: q, color: palette.accent)
                                }
                                if candidate.requiresMpvKit {
                                    VesselBadge(text: "MPV", color: palette.warning)
                                }
                            }
                            .padding(14)
                            .vesselCardSurface(palette: palette, cornerRadius: 14)
                        }
                        .buttonStyle(.plain)
                    }
                }
                .padding(18)
            }
        }
        .frame(minWidth: 480, minHeight: 360)
        .background(palette.bgBase)
    }

    // MARK: - Cross Sources Sheet (Auto-search + Editable Custom Query)

    private var crossSourcesSheet: some View {
        VStack(spacing: 0) {
            VesselModalHeader(
                title: i18n.t("details.other_sources", fallback: "Other Sources"),
                subtitle: i18n.t("details.other_sources_subtitle", fallback: "Matched across installed plugins — edit title to search manually"),
                palette: palette
            ) {
                showCrossSourcesSheet = false
            }

            // Editable search bar so user can override title (e.g. "Simpsonlar" -> "The Simpsons")
            HStack(spacing: 10) {
                VesselTextField(
                    placeholder: i18n.t("details.custom_source_query", fallback: "Edit title to search alternate sources..."),
                    text: $crossSourceQuery,
                    icon: "magnifyingglass",
                    palette: palette
                )
                .onSubmit {
                    Task { await runCrossSourceScan(customTitle: crossSourceQuery) }
                }

                VesselPrimaryButton(
                    title: isScanningCrossSources
                        ? i18n.t("common.loading", fallback: "Loading...")
                        : i18n.t("common.search", fallback: "Search"),
                    systemImage: "magnifyingglass",
                    palette: palette
                ) {
                    Task { await runCrossSourceScan(customTitle: crossSourceQuery) }
                }
                .disabled(isScanningCrossSources)
            }
            .padding(.horizontal, 18)
            .padding(.vertical, 12)

            ScrollView {
                if isScanningCrossSources {
                    VStack(spacing: 10) {
                        ForEach(0..<3, id: \.self) { _ in
                            VesselShimmerBlock(palette: palette, cornerRadius: 14)
                                .frame(height: 62)
                        }
                    }
                    .padding(18)
                } else if crossSourceMatches.isEmpty {
                    VesselEmptyStateView(
                        icon: "square.stack.3d.up.slash",
                        title: i18n.t("details.no_other_sources", fallback: "No Other Sources Matched"),
                        subtitle: i18n.t("details.no_other_sources_hint", fallback: "Try editing the search title above (e.g. original English title) or install more plugins."),
                        palette: palette
                    )
                    .padding(24)
                } else {
                    LazyVStack(spacing: 10) {
                        ForEach(crossSourceMatches) { match in
                            let isLinked = linkedSources.contains(where: { $0.pluginId == match.pluginId && $0.nativeId == match.nativeId })
                            HStack(spacing: 12) {
                                NavigationLink {
                                    DetailsView(
                                        item: MediaItem(
                                            pluginId: match.pluginId,
                                            nativeId: match.nativeId,
                                            title: match.title,
                                            mediaType: match.mediaType,
                                            posterUrl: match.posterUrl,
                                            year: match.year
                                        ),
                                        palette: palette,
                                        i18n: i18n
                                    )
                                } label: {
                                    HStack(spacing: 12) {
                                        if let pUrl = match.posterUrl.flatMap(URL.init(string:)) {
                                            AsyncImage(url: pUrl) { phase in
                                                if case .success(let img) = phase {
                                                    img.resizable().scaledToFill()
                                                } else {
                                                    palette.bgElevated
                                                }
                                            }
                                            .frame(width: 40, height: 56)
                                            .clipShape(RoundedRectangle(cornerRadius: 8, style: .continuous))
                                        }
                                        VStack(alignment: .leading, spacing: 3) {
                                            Text(match.title).font(.subheadline.bold()).foregroundStyle(palette.textPrimary)
                                            Text(match.pluginName).font(.caption).foregroundStyle(palette.accentSecondary)
                                        }
                                        Spacer()
                                        if let yr = match.year {
                                            VesselBadge(text: String(yr), color: palette.textMuted)
                                        }
                                    }
                                    .contentShape(Rectangle())
                                }
                                .buttonStyle(.plain)

                                Button {
                                    Task { await toggleLinkedSource(match) }
                                } label: {
                                    Label(
                                        isLinked ? i18n.t("detail.linked", fallback: "Linked") : i18n.t("detail.link_source", fallback: "Link"),
                                        systemImage: isLinked ? "link.circle.fill" : "plus.circle"
                                    )
                                    .font(.caption.bold())
                                    .foregroundStyle(isLinked ? .black : palette.textPrimary)
                                    .padding(.horizontal, 10)
                                    .padding(.vertical, 6)
                                    .background(isLinked ? palette.accent : palette.bgElevated, in: Capsule())
                                }
                                .buttonStyle(.plain)
                            }
                            .padding(12)
                            .vesselCardSurface(palette: palette, cornerRadius: 14)
                        }
                    }
                    .padding(18)
                }
            }
        }
        .frame(minWidth: 520, minHeight: 420)
        .background(palette.bgBase)
    }

    // MARK: - Fix Match Sheet

    private var fixMatchSheet: some View {
        VStack(spacing: 0) {
            VesselModalHeader(
                title: i18n.t("detail.fix_match", fallback: "Fix Match"),
                subtitle: i18n.t("detail.fix_match_subtitle", fallback: "Bind this title to the exact TMDB, IMDb, AniList, MAL or Kitsu entry"),
                palette: palette
            ) {
                showFixMatchSheet = false
            }

            VStack(spacing: 10) {
                HStack(spacing: 10) {
                    VesselTextField(
                        placeholder: i18n.t("search.placeholder", fallback: "Search title..."),
                        text: $fixMatchQuery,
                        icon: "magnifyingglass",
                        palette: palette
                    )
                    .onSubmit { Task { await runFixMatchSearch() } }

                    VesselPrimaryButton(
                        title: i18n.t("common.search", fallback: "Search"),
                        systemImage: "magnifyingglass",
                        palette: palette
                    ) {
                        Task { await runFixMatchSearch() }
                    }
                    .disabled(isSearchingFixMatch)
                }

                ScrollView(.horizontal, showsIndicators: false) {
                    HStack(spacing: 8) {
                        ForEach(["all", "tmdb", "imdb", "anilist", "mal", "kitsu", "simkl"], id: \.self) { prov in
                            let active = fixMatchProvider == prov
                            Button {
                                fixMatchProvider = prov
                                Task { await runFixMatchSearch() }
                            } label: {
                                Text(prov == "all" ? i18n.t("common.all", fallback: "All") : prov.uppercased())
                                    .font(.caption.bold())
                                    .foregroundStyle(active ? .black : palette.textPrimary)
                                    .padding(.horizontal, 12)
                                    .padding(.vertical, 6)
                                    .background(active ? palette.accent : palette.bgSurface, in: Capsule())
                            }
                            .buttonStyle(.plain)
                        }
                        Spacer()
                        Button {
                            Task { await applyFixMatch(canonicalId: nil) }
                        } label: {
                            Text(i18n.t("common.reset", fallback: "Reset"))
                                .font(.caption.bold())
                                .foregroundStyle(palette.danger)
                        }
                        .buttonStyle(.plain)
                    }
                }
            }
            .padding(.horizontal, 18)
            .padding(.vertical, 12)

            ScrollView {
                if isSearchingFixMatch {
                    VStack(spacing: 10) {
                        ForEach(0..<4, id: \.self) { _ in
                            VesselShimmerBlock(palette: palette, cornerRadius: 14)
                                .frame(height: 76)
                        }
                    }
                    .padding(18)
                } else if fixMatchHits.isEmpty {
                    VesselEmptyStateView(
                        icon: "wand.and.stars",
                        title: i18n.t("search.no_results", fallback: "No Matches Found"),
                        subtitle: i18n.t("details.no_other_sources_hint", fallback: "Try another title or provider filter."),
                        palette: palette
                    )
                    .padding(24)
                } else {
                    LazyVStack(spacing: 10) {
                        ForEach(fixMatchHits) { hit in
                            Button {
                                Task { await applyFixMatch(canonicalId: hit.canonicalId) }
                            } label: {
                                HStack(spacing: 12) {
                                    AsyncImage(url: hit.posterUrl.flatMap(URL.init(string:))) { phase in
                                        if case .success(let img) = phase {
                                            img.resizable().scaledToFill()
                                        } else {
                                            palette.bgElevated
                                        }
                                    }
                                    .frame(width: 44, height: 64)
                                    .clipShape(RoundedRectangle(cornerRadius: 8, style: .continuous))

                                    VStack(alignment: .leading, spacing: 4) {
                                        Text(hit.title)
                                            .font(.subheadline.bold())
                                            .foregroundStyle(palette.textPrimary)
                                            .lineLimit(1)
                                        HStack(spacing: 6) {
                                            VesselBadge(text: hit.provider.uppercased(), color: palette.accent)
                                            if let yr = hit.year {
                                                VesselBadge(text: String(yr), color: palette.textMuted)
                                            }
                                            Text(hit.canonicalId)
                                                .font(.caption2.monospaced())
                                                .foregroundStyle(palette.textMuted)
                                        }
                                    }
                                    Spacer()
                                    Image(systemName: "checkmark.circle")
                                        .foregroundStyle(palette.accent)
                                }
                                .padding(12)
                                .vesselCardSurface(palette: palette, cornerRadius: 14)
                            }
                            .buttonStyle(.plain)
                        }
                    }
                    .padding(18)
                }
            }
        }
        .frame(minWidth: 540, minHeight: 460)
        .background(palette.bgBase)
    }

    private func runFixMatchSearch() async {
        let q = fixMatchQuery.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !q.isEmpty else { return }
        isSearchingFixMatch = true
        defer { isSearchingFixMatch = false }
        fixMatchHits = (try? await appState.bridge.searchMetadata(
            query: q,
            provider: fixMatchProvider,
            preferredLang: i18n.locale
        )) ?? []
    }

    private func applyFixMatch(canonicalId: String?) async {
        do {
            try await appState.bridge.setMetadataOverride(
                pluginId: item.pluginId,
                nativeId: item.nativeId,
                canonicalId: canonicalId,
                isDisabled: false
            )
            showFixMatchSheet = false
            appState.enrichedDetails.removeValue(forKey: item.id)
            await loadDetailsAndCrossSources()
            appState.showToast(i18n.t("detail.fix_match_saved", fallback: "Metadata match updated"))
        } catch {
            appState.handleError(error)
        }
    }

    // MARK: - Data Loading

    private func loadDetailsAndCrossSources() async {
        isLoading = true
        defer { isLoading = false }
        crossSourceQuery = item.title
        do {
            let loaded = try await appState.bridge.getDetails(
                pluginId: item.pluginId,
                nativeId: item.nativeId,
                preferredLang: i18n.locale
            )
            details = loaded
            crossSourceQuery = loaded.title
            if let firstSeason = loaded.seasons?.first?.seasonNumber {
                selectedSeasonNumber = firstSeason
            }
            let progressList = (try? await appState.bridge.listMediaWatchProgress(pluginId: item.pluginId, nativeId: item.nativeId)) ?? []
            var map: [String: WatchProgressItem] = [:]
            for p in progressList { map[p.episodeNativeId ?? "movie"] = p }
            episodeProgress = map
            let lib = (try? await appState.bridge.listLibrary()) ?? []
            libraryStatus = lib.first(where: { $0.pluginId == item.pluginId && $0.nativeId == item.nativeId })?.status
            linkedSources = (try? await appState.bridge.getLinkedSources(pluginId: item.pluginId, nativeId: item.nativeId)) ?? []

            await runCrossSourceScan(customTitle: loaded.title)
        } catch {
            appState.handleError(error)
        }
    }

    private func runCrossSourceScan(customTitle: String) async {
        let q = customTitle.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !q.isEmpty else { return }
        isScanningCrossSources = true
        defer { isScanningCrossSources = false }
        let isCustomOverride = q.caseInsensitiveCompare(effectiveDetails?.title ?? item.title) != .orderedSame
        let matches = (try? await appState.bridge.discoverCrossSourceMatches(
            title: q,
            originalTitle: isCustomOverride ? nil : effectiveDetails?.originalTitle,
            mediaType: effectiveDetails?.mediaType ?? item.mediaType,
            year: isCustomOverride ? nil : (effectiveDetails?.year ?? item.year),
            excludePluginId: item.pluginId,
            externalIds: isCustomOverride ? nil : (effectiveDetails?.externalIds ?? item.externalIds)
        )) ?? []
        crossSourceMatches = matches
    }

    private func loadStreams(episode: EpisodeItem?, forcePicker: Bool = false) async {
        let loadKey = episode?.nativeId ?? "__primary__"
        loadingStreamId = loadKey
        defer { loadingStreamId = nil }

        activeEpisode = episode
        appState.playerController.allEpisodes = allEpisodes
        if let ep = episode {
            appState.playerController.currentEpisodeIndex = allEpisodes.firstIndex(where: { $0.id == ep.id })
        } else {
            appState.playerController.currentEpisodeIndex = nil
        }
        let isMovie = (effectiveDetails?.mediaType ?? item.mediaType).lowercased() == "movie"
        do {
            let found = try await appState.bridge.getStreams(
                pluginId: item.pluginId,
                nativeId: item.nativeId,
                episodeNativeId: episode?.nativeId,
                season: episode?.seasonNumber ?? 1,
                episode: episode?.episodeNumber ?? 1,
                isMovie: isMovie,
                externalIds: effectiveDetails?.externalIds ?? item.externalIds
            )
            if found.isEmpty {
                appState.showToast(i18n.t("details.no_streams", fallback: "No streams found"))
            } else if !forcePicker && (found.count == 1 || appState.uiPreferences.playClickBehavior == "quick"), let only = found.first {
                await appState.playerController.play(
                    candidate: only,
                    allCandidates: found,
                    title: effectiveDetails?.title ?? item.title,
                    subtitle: episode.map { "S\($0.seasonNumber)E\($0.episodeNumber) · \($0.title ?? "")" },
                    media: item,
                    episodeNativeId: episode?.nativeId,
                    seasonNumber: episode?.seasonNumber,
                    episodeNumber: episode?.episodeNumber,
                    resumePositionMs: episode.flatMap { episodeProgress[$0.nativeId]?.positionMs } ?? 0,
                    bridge: appState.bridge
                )
            } else {
                streams = found
                showStreamPicker = true
            }
        } catch {
            appState.handleError(error)
        }
    }

    private func setLibraryStatus(_ status: String) async {
        let model = LibraryItemModel(
            pluginId: item.pluginId,
            nativeId: item.nativeId,
            title: effectiveDetails?.title ?? item.title,
            mediaType: effectiveDetails?.mediaType ?? item.mediaType,
            status: status,
            posterUrl: effectiveDetails?.posterUrl ?? item.posterUrl,
            backdropUrl: effectiveDetails?.backdropUrl ?? item.backdropUrl,
            year: effectiveDetails?.year ?? item.year,
            rating: effectiveDetails?.rating ?? item.rating
        )
        do {
            try await appState.bridge.upsertLibraryItem(model)
            libraryStatus = status
            await appState.refreshLibrary()
            appState.showToast(i18n.t("details.saved_library", fallback: "Saved to Library"))
        } catch {
            appState.handleError(error)
        }
    }

    private func removeLibraryStatus() async {
        do {
            try await appState.bridge.deleteLibraryItem(pluginId: item.pluginId, nativeId: item.nativeId)
            libraryStatus = nil
            await appState.refreshLibrary()
        } catch {
            appState.handleError(error)
        }
    }

    private func toggleLinkedSource(_ match: CrossSourceMatch) async {
        var next = linkedSources
        if let idx = next.firstIndex(where: { $0.pluginId == match.pluginId && $0.nativeId == match.nativeId }) {
            next.remove(at: idx)
        } else {
            next.append(LinkedSourceModel(
                pluginId: match.pluginId,
                pluginName: match.pluginName,
                nativeId: match.nativeId,
                title: match.title,
                posterUrl: match.posterUrl
            ))
        }
        do {
            linkedSources = try await appState.bridge.setLinkedSources(pluginId: item.pluginId, nativeId: item.nativeId, sources: next)
            appState.showToast(i18n.t("detail.linked_updated", fallback: "Linked sources updated"))
        } catch {
            appState.handleError(error)
        }
    }

    private func batchMarkWatched(episodes: [EpisodeItem], completed: Bool) async {
        guard !episodes.isEmpty else { return }
        do {
            try await appState.bridge.batchMarkEpisodesWatched(
                pluginId: item.pluginId,
                nativeId: item.nativeId,
                title: effectiveDetails?.title ?? item.title,
                posterUrl: effectiveDetails?.posterUrl ?? item.posterUrl,
                backdropUrl: effectiveDetails?.backdropUrl ?? item.backdropUrl,
                episodes: episodes,
                completed: completed
            )
            let progressList = (try? await appState.bridge.listMediaWatchProgress(pluginId: item.pluginId, nativeId: item.nativeId)) ?? []
            var map: [String: WatchProgressItem] = [:]
            for p in progressList { map[p.episodeNativeId ?? "movie"] = p }
            episodeProgress = map
            await appState.refreshLibrary()
            appState.showToast(completed ? i18n.t("detail.mark_season_watched", fallback: "Marked watched") : i18n.t("detail.mark_season_unwatched", fallback: "Marked unwatched"))
        } catch {
            appState.handleError(error)
        }
    }
}
