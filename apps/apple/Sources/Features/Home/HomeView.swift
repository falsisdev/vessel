import Combine
import SwiftUI

struct HomeView: View {
    @EnvironmentObject private var appState: VesselAppState
    let palette: VesselPalette
    let i18n: VesselI18n

    @State private var heroIndex: Int = 0
    @State private var selectedHeroDetail: MediaItem?
    @State private var showHomeCustomizer: Bool = false
    @State private var customizerTab: String = "catalogs" // catalogs, plugins, hero
    @State private var editingContinueWatching: WatchProgressItem? = nil
    @State private var editProgressPercent: Double = 50
    @State private var editSeason: Int = 1
    @State private var editEpisode: Int = 1

    private let heroTimer = Timer.publish(every: 7.0, on: .main, in: .common).autoconnect()

    private var nonLiveHomeSections: [HomeSection] {
        appState.homeSections.filter {
            !appState.isLiveTvPlugin($0.pluginId) && !$0.items.allSatisfy { $0.mediaType.lowercased() == "live" }
        }
    }

    private var visibleHomeSections: [HomeSection] {
        let hiddenPlugins = Set(appState.uiPreferences.hiddenHomePluginIds)
        let hiddenSections = Set(appState.uiPreferences.hiddenHomeSectionIds)
        let filtered = nonLiveHomeSections.filter {
            !hiddenPlugins.contains($0.pluginId) && !hiddenSections.contains($0.id)
        }
        let order = appState.uiPreferences.homeSectionOrder
        guard !order.isEmpty else { return filtered }
        let orderMap = Dictionary(uniqueKeysWithValues: order.enumerated().map { ($1, $0) })
        return filtered.sorted { a, b in
            (orderMap[a.id] ?? Int.max) < (orderMap[b.id] ?? Int.max)
        }
    }

    private var shelfSpacing: CGFloat {
        switch appState.uiPreferences.density {
        case "compact": return 16
        case "spacious": return 36
        default: return 26
        }
    }

    private var heroItems: [MediaItem] {
        let heroAllowed = Set(appState.uiPreferences.heroPluginIds)
        let sourceSections = heroAllowed.isEmpty
            ? visibleHomeSections
            : visibleHomeSections.filter { heroAllowed.contains($0.pluginId) }
        let candidates = sourceSections
            .flatMap(\.items)
            .filter { ($0.backdropUrl ?? $0.posterUrl) != nil }
        return Array(candidates.prefix(10))
    }

    var body: some View {
        VStack(spacing: 0) {
            // Fixed Top Page Header (outside ScrollView so macOS titlebar/scroll gestures never swallow button clicks)
            HStack(alignment: .center, spacing: 10) {
                VesselPageHeader(
                    title: i18n.t("nav.home", fallback: "Home"),
                    subtitle: i18n.t("app.tagline", fallback: "Local-First Streaming & Media Center"),
                    palette: palette
                )
                Button {
                    showHomeCustomizer = true
                } label: {
                    HStack(spacing: 7) {
                        Image(systemName: "slider.horizontal.3")
                            .font(.subheadline.weight(.semibold))
                        Text(i18n.t("home.choose_feeds", fallback: "Choose Home Feeds"))
                            .font(.subheadline.weight(.semibold))
                            .lineLimit(1)
                    }
                    .foregroundStyle(palette.textPrimary)
                    .padding(.horizontal, 15)
                    .padding(.vertical, 9)
                    .background(palette.bgElevated.opacity(0.82), in: Capsule())
                    .overlay(Capsule().strokeBorder(.white.opacity(0.16), lineWidth: 1))
                    .contentShape(Capsule())
                }
                .buttonStyle(.plain)

                VesselIconCircleButton(
                    systemImage: appState.isLoadingHome ? "hourglass" : "arrow.clockwise",
                    palette: palette
                ) {
                    Task { await appState.refreshHomeFeeds() }
                }
            }
            .padding(.horizontal, 28)
            .padding(.top, 52)
            .padding(.bottom, 12)
            .zIndex(10)

            ScrollView(.vertical, showsIndicators: false) {
                LazyVStack(alignment: .leading, spacing: shelfSpacing) {
                    // Cinematic Hero Banner Showcase (respects uiPreferences.heroBannerMode)
                    if !heroItems.isEmpty && appState.uiPreferences.heroBannerMode != "hidden" {
                        heroShowcase(items: heroItems, isCompact: appState.uiPreferences.heroBannerMode == "compact")
                            .padding(.horizontal, 28)
                            .padding(.top, 4)
                    }

                // Continue Watching Shelf
                if !appState.continueWatching.isEmpty {
                    continueWatchingShelf
                }

                // Shimmer Loading Skeletons while Home Feeds stream in
                if appState.homeSections.isEmpty && appState.isLoadingHome {
                    VesselShimmerBlock(palette: palette, cornerRadius: 24)
                        .frame(height: 360)
                        .padding(.horizontal, 28)
                    VesselShelfSkeleton(palette: palette)
                    VesselShelfSkeleton(palette: palette)
                }

                // Empty State
                if appState.homeSections.isEmpty && !appState.isLoadingHome {
                    VesselEmptyStateView(
                        icon: "sparkles.tv",
                        title: i18n.t("home.emptyTitle", fallback: "Ready to Explore"),
                        subtitle: i18n.t("home.emptySubtitle", fallback: "Enable Titles Container or add repositories from Extensions to fill your home shelves."),
                        palette: palette,
                        actionTitle: i18n.t("common.refresh", fallback: "Refresh Catalogs"),
                        action: { Task { await appState.refreshHomeFeeds() } }
                    )
                    .padding(.horizontal, 24)
                }

                // Plugin Catalog Shelves
                ForEach(visibleHomeSections) { section in
                    VStack(alignment: .leading, spacing: 12) {
                        HStack(spacing: 10) {
                            Text(section.title)
                                .font(.title3.bold())
                                .foregroundStyle(palette.textPrimary)
                            if let pName = section.pluginName {
                                VesselBadge(text: pName, color: palette.accentSecondary)
                            }
                            Spacer()
                            Text("\(section.items.count)")
                                .font(.caption2.bold().monospacedDigit())
                                .foregroundStyle(palette.textMuted)
                        }
                        .padding(.horizontal, 24)

                        if appState.uiPreferences.homeSectionViewMode == "grid" {
                            LazyVGrid(
                                columns: [GridItem(.adaptive(minimum: 148, maximum: 174), spacing: 16)],
                                spacing: 18
                            ) {
                                ForEach(section.items) { item in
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
                            .padding(.horizontal, 24)
                            .padding(.vertical, 6)
                        } else {
                            ScrollView(.horizontal, showsIndicators: false) {
                                LazyHStack(spacing: 16) {
                                    ForEach(section.items) { item in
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
                                    }
                                }
                                .padding(.horizontal, 24)
                                .padding(.vertical, 6)
                            }
                        }
                    }
                }
            }
            .padding(.bottom, 42)
            }
        }
        .background(Color.clear)
        #if os(iOS)
        .navigationBarTitleDisplayMode(.inline)
        #endif
        .navigationDestination(item: $selectedHeroDetail) { item in
            DetailsView(item: item, palette: palette, i18n: i18n)
        }
        .sheet(isPresented: $showHomeCustomizer) {
            homeCustomizerSheet
        }
        .sheet(item: $editingContinueWatching) { cw in
            continueWatchingEditSheet(cw)
        }
        .onReceive(heroTimer) { _ in
            guard heroItems.count > 1, !appState.uiPreferences.reducedMotion else { return }
            withAnimation(.easeInOut(duration: 0.55)) {
                heroIndex = (heroIndex + 1) % heroItems.count
            }
        }
        .refreshable {
            await appState.refreshHomeFeeds()
        }
    }

    // MARK: - Apple TV+ Style Cinematic Hero Banner

    private func heroShowcase(items: [MediaItem], isCompact: Bool) -> some View {
        let safeIdx = min(heroIndex, max(0, items.count - 1))
        let active = items[safeIdx]
        let bannerHeight: CGFloat = isCompact ? 280 : 460

        return ZStack(alignment: .bottomLeading) {
            AsyncImage(url: (active.backdropUrl ?? active.posterUrl).flatMap(URL.init(string:))) { phase in
                switch phase {
                case .success(let img):
                    img.resizable().scaledToFill()
                default:
                    LinearGradient(
                        colors: [palette.bgElevated, palette.bgSurface],
                        startPoint: .topLeading,
                        endPoint: .bottomTrailing
                    )
                }
            }
            .frame(height: bannerHeight)
            .clipped()

            // Cinematic Vignette Gradients
            LinearGradient(
                colors: [.clear, palette.bgBase.opacity(0.65), palette.bgBase.opacity(0.96)],
                startPoint: .top,
                endPoint: .bottom
            )
            LinearGradient(
                colors: [palette.bgBase.opacity(0.82), .clear],
                startPoint: .leading,
                endPoint: .center
            )

            // Hero Content & Controls
            HStack(alignment: .bottom) {
                VStack(alignment: .leading, spacing: 10) {
                    HStack(spacing: 8) {
                        VesselBadge(text: active.mediaType.uppercased(), color: palette.accent)
                        if let year = active.year {
                            VesselBadge(text: String(year), color: palette.textMuted)
                        }
                        if let rating = active.rating, rating > 0 {
                            VesselBadge(text: String(format: "★ %.1f", rating), color: palette.warning)
                        }
                    }

                    Text(active.title)
                        .font(.system(size: 32, weight: .heavy, design: .rounded))
                        .foregroundStyle(.white)
                        .lineLimit(2)
                        .shadow(color: .black.opacity(0.5), radius: 8, y: 2)

                    if let overview = active.overview, !overview.isEmpty {
                        Text(overview)
                            .font(.subheadline)
                            .foregroundStyle(.white.opacity(0.84))
                            .lineLimit(2)
                            .frame(maxWidth: 560, alignment: .leading)
                    }

                    HStack(spacing: 12) {
                        VesselPrimaryButton(
                            title: i18n.t("details.play", fallback: "Watch Now"),
                            systemImage: "play.fill",
                            palette: palette
                        ) {
                            selectedHeroDetail = active
                        }

                        VesselGlassButton(
                            title: i18n.t("details.moreInfo", fallback: "Details"),
                            systemImage: "info.circle",
                            palette: palette
                        ) {
                            selectedHeroDetail = active
                        }
                    }
                    .padding(.top, 4)
                }

                Spacer()

                // Slide Indicators + Prev/Next
                if items.count > 1 {
                    VStack(alignment: .trailing, spacing: 10) {
                        HStack(spacing: 8) {
                            VesselIconCircleButton(systemImage: "chevron.left", palette: palette, size: 34) {
                                withAnimation(.spring(response: 0.35, dampingFraction: 0.8)) {
                                    heroIndex = (safeIdx - 1 + items.count) % items.count
                                }
                            }
                            VesselIconCircleButton(systemImage: "chevron.right", palette: palette, size: 34) {
                                withAnimation(.spring(response: 0.35, dampingFraction: 0.8)) {
                                    heroIndex = (safeIdx + 1) % items.count
                                }
                            }
                        }

                        HStack(spacing: 5) {
                            ForEach(0..<items.count, id: \.self) { idx in
                                Capsule()
                                    .fill(idx == safeIdx ? palette.accent : Color.white.opacity(0.32))
                                    .frame(width: idx == safeIdx ? 22 : 6, height: 6)
                                    .animation(.spring(response: 0.3, dampingFraction: 0.78), value: safeIdx)
                            }
                        }
                    }
                }
            }
            .padding(28)
        }
        .frame(height: bannerHeight)
        .overlay(alignment: .leading) {
            LinearGradient(
                colors: [palette.bgBase.opacity(0.65), .clear],
                startPoint: .leading,
                endPoint: .trailing
            )
            .frame(width: 90)
            .allowsHitTesting(false)
        }
        .clipShape(RoundedRectangle(cornerRadius: 22, style: .continuous))
        .overlay(
            RoundedRectangle(cornerRadius: 22, style: .continuous)
                .strokeBorder(
                    LinearGradient(
                        colors: [.white.opacity(0.22), palette.accent.opacity(0.18), .clear],
                        startPoint: .topLeading,
                        endPoint: .bottomTrailing
                    ),
                    lineWidth: 1
                )
        )
        .shadow(color: .black.opacity(0.45), radius: 26, y: 12)
        .vesselMediaContextMenu(item: active, appState: appState)
    }

    private var continueWatchingShelf: some View {
        VStack(alignment: .leading, spacing: 12) {
            Text(i18n.t("home.continue_watching", fallback: "Continue Watching"))
                .font(.title3.bold())
                .foregroundStyle(palette.textPrimary)
                .padding(.horizontal, 24)

            ScrollView(.horizontal, showsIndicators: false) {
                LazyHStack(spacing: 16) {
                    ForEach(appState.continueWatching) { cw in
                        let media = MediaItem(
                            pluginId: cw.pluginId,
                            nativeId: cw.nativeId,
                            title: cw.title,
                            mediaType: cw.mediaType,
                            posterUrl: cw.posterUrl,
                            backdropUrl: cw.backdropUrl
                        )
                        ContinueWatchingCard(
                            item: cw,
                            style: appState.uiPreferences.continueWatching,
                            palette: palette,
                            i18n: i18n,
                            onTap: {
                                Task { await resumeContinueWatching(media: media, cw: cw) }
                            },
                            onEdit: {
                                editProgressPercent = cw.progressRatio * 100
                                editSeason = cw.seasonNumber ?? 1
                                editEpisode = cw.episodeNumber ?? 1
                                editingContinueWatching = cw
                            },
                            onRemove: {
                                Task { await removeContinueWatching(cw) }
                            },
                            onMarkWatched: {
                                Task { await markContinueWatchingCompleted(cw) }
                            },
                            onOpenDetails: {
                                selectedHeroDetail = media
                            }
                        )
                    }
                }
                .padding(.horizontal, 24)
                .padding(.vertical, 6)
            }
        }
    }

    private func continueWatchingEditSheet(_ cw: WatchProgressItem) -> some View {
        VStack(spacing: 0) {
            VesselModalHeader(
                title: i18n.t("cw.edit_title", fallback: "Edit Continue Watching"),
                subtitle: cw.title,
                palette: palette
            ) { editingContinueWatching = nil }

            VStack(alignment: .leading, spacing: 18) {
                if cw.mediaType.lowercased() == "series" {
                    HStack(spacing: 16) {
                        HStack {
                            Text("\(i18n.t("details.season_short", fallback: "Season")): \(editSeason)")
                                .font(.subheadline.weight(.semibold))
                                .foregroundStyle(palette.textPrimary)
                            Stepper("", value: $editSeason, in: 1...99).labelsHidden()
                        }
                        Spacer()
                        HStack {
                            Text("\(i18n.t("details.episode_short", fallback: "Episode")): \(editEpisode)")
                                .font(.subheadline.weight(.semibold))
                                .foregroundStyle(palette.textPrimary)
                            Stepper("", value: $editEpisode, in: 1...999).labelsHidden()
                        }
                    }
                    .padding(14)
                    .vesselCardSurface(palette: palette, cornerRadius: 14)
                }

                VStack(alignment: .leading, spacing: 8) {
                    HStack {
                        Text(i18n.t("cw.progress", fallback: "Progress"))
                            .font(.subheadline.weight(.semibold))
                            .foregroundStyle(palette.textPrimary)
                        Spacer()
                        Text("\(Int(editProgressPercent))%")
                            .font(.subheadline.bold().monospacedDigit())
                            .foregroundStyle(palette.accent)
                    }
                    Slider(value: $editProgressPercent, in: 0...100, step: 5)
                        .tint(palette.accent)
                }
                .padding(14)
                .vesselCardSurface(palette: palette, cornerRadius: 14)

                HStack(spacing: 10) {
                    VesselGlassButton(title: i18n.t("cw.remove", fallback: "Remove"), systemImage: "trash", palette: palette) {
                        editingContinueWatching = nil
                        Task { await removeContinueWatching(cw) }
                    }
                    Spacer()
                    VesselGlassButton(title: i18n.t("cw.mark_watched", fallback: "Mark Watched"), systemImage: "checkmark.circle", palette: palette) {
                        editingContinueWatching = nil
                        Task { await markContinueWatchingCompleted(cw) }
                    }
                    VesselPrimaryButton(title: i18n.t("common.save", fallback: "Save"), systemImage: "checkmark", palette: palette) {
                        var updated = cw
                        let dur = max(cw.durationMs, 3_600_000)
                        updated.durationMs = dur
                        updated.positionMs = UInt64(Double(dur) * (editProgressPercent / 100.0))
                        if cw.mediaType.lowercased() == "series" {
                            updated.seasonNumber = editSeason
                            updated.episodeNumber = editEpisode
                        }
                        editingContinueWatching = nil
                        Task {
                            try? await appState.bridge.recordProgress(updated)
                            await appState.refreshLibrary()
                        }
                    }
                }
            }
            .padding(20)
            Spacer(minLength: 0)
        }
        .frame(width: 460, height: 310)
        .background(palette.bgBase)
    }

    private func removeContinueWatching(_ cw: WatchProgressItem) async {
        do {
            try await appState.bridge.deleteWatchProgress(pluginId: cw.pluginId, nativeId: cw.nativeId)
            await appState.refreshLibrary()
        } catch {
            appState.handleError(error)
        }
    }

    private func markContinueWatchingCompleted(_ cw: WatchProgressItem) async {
        var updated = cw
        let dur = max(cw.durationMs, 3_600_000)
        updated.durationMs = dur
        updated.positionMs = dur
        do {
            try await appState.bridge.recordProgress(updated)
            await appState.refreshLibrary()
        } catch {
            appState.handleError(error)
        }
    }

    private func resumeContinueWatching(media: MediaItem, cw: WatchProgressItem) async {
        do {
            let streams = try await appState.bridge.getStreams(
                pluginId: cw.pluginId,
                nativeId: cw.nativeId,
                episodeNativeId: cw.episodeNativeId
            )
            if let first = streams.first {
                await appState.playerController.play(
                    candidate: first,
                    allCandidates: streams,
                    title: cw.title,
                    subtitle: cw.episodeTitle,
                    media: media,
                    episodeNativeId: cw.episodeNativeId,
                    seasonNumber: cw.seasonNumber,
                    episodeNumber: cw.episodeNumber,
                    resumePositionMs: cw.positionMs,
                    bridge: appState.bridge
                )
            } else {
                appState.showToast("No playable streams found")
            }
        } catch {
            appState.handleError(error)
        }
    }

    private var homeCustomizerSheet: some View {
        let nonLiveEnabledPlugins = appState.plugins.filter { $0.enabled && !appState.isLiveTvPlugin($0.id) }
        let ordered = orderedAllSections()
        let hiddenCount = ordered.filter { appState.uiPreferences.hiddenHomeSectionIds.contains($0.id) }.count

        return VStack(spacing: 0) {
            VesselModalHeader(
                title: i18n.t("home.modal_title", fallback: "Choose Home Feeds"),
                subtitle: i18n.t("home.modal_subtitle", fallback: "Customize Hero showcase, catalog order, visibility, and active plugins"),
                palette: palette
            ) { showHomeCustomizer = false }

            // Top Quick Controls: Hero Mode + Shelf Layout (mirroring Android HomeDialogs.kt & Desktop HomeFeedsModal.vue)
            VStack(spacing: 12) {
                HStack(spacing: 12) {
                    Text(i18n.t("settings.hero_banner", fallback: "Hero Banner"))
                        .font(.caption.bold())
                        .foregroundStyle(palette.textMuted)
                    Spacer()
                    Picker("", selection: Binding(
                        get: { appState.uiPreferences.heroBannerMode },
                        set: { val in
                            var u = appState.uiPreferences
                            u.heroBannerMode = val
                            Task { await appState.savePreferences(u) }
                        }
                    )) {
                        Text(i18n.t("settings.hero_full", fallback: "Full")).tag("full")
                        Text(i18n.t("settings.hero_compact", fallback: "Compact")).tag("compact")
                        Text(i18n.t("settings.hero_hidden", fallback: "Hidden")).tag("hidden")
                    }
                    .pickerStyle(.segmented)
                    .frame(width: 240)
                }

                HStack(spacing: 12) {
                    Text(i18n.t("home.section_layout", fallback: "Catalog View"))
                        .font(.caption.bold())
                        .foregroundStyle(palette.textMuted)
                    Spacer()
                    Picker("", selection: Binding(
                        get: { appState.uiPreferences.homeSectionViewMode },
                        set: { val in
                            var u = appState.uiPreferences
                            u.homeSectionViewMode = val
                            Task { await appState.savePreferences(u) }
                        }
                    )) {
                        Text(i18n.t("home.view_rail", fallback: "Rail")).tag("rail")
                        Text(i18n.t("home.view_grid", fallback: "Grid")).tag("grid")
                    }
                    .pickerStyle(.segmented)
                    .frame(width: 240)
                }

                Picker("", selection: $customizerTab) {
                    Text("\(i18n.t("home.catalogs", fallback: "Catalogs")) (\(ordered.count))").tag("catalogs")
                    Text("\(i18n.t("nav.extensions", fallback: "Plugins")) (\(nonLiveEnabledPlugins.count))").tag("plugins")
                    Text("Hero (\(appState.uiPreferences.heroPluginIds.isEmpty ? i18n.t("common.all", fallback: "All") : "\(appState.uiPreferences.heroPluginIds.count)"))").tag("hero")
                }
                .pickerStyle(.segmented)
            }
            .padding(.horizontal, 20)
            .padding(.vertical, 14)
            .background(palette.bgSurface.opacity(0.6))

            ScrollView {
                VStack(spacing: 10) {
                    if customizerTab == "catalogs" {
                        if hiddenCount > 0 {
                            HStack {
                                Text("\(hiddenCount) \(i18n.t("home.hidden_catalogs", fallback: "hidden catalogs"))")
                                    .font(.caption)
                                    .foregroundStyle(palette.textMuted)
                                Spacer()
                                Button {
                                    var u = appState.uiPreferences
                                    u.hiddenHomeSectionIds = []
                                    Task { await appState.savePreferences(u) }
                                } label: {
                                    Text(i18n.t("home.show_all", fallback: "Show All"))
                                        .font(.caption.bold())
                                        .foregroundStyle(palette.accent)
                                }
                                .buttonStyle(.plain)
                            }
                            .padding(.horizontal, 4)
                        }

                        ForEach(Array(ordered.enumerated()), id: \.element.id) { idx, sec in
                            let isShown = !appState.uiPreferences.hiddenHomeSectionIds.contains(sec.id)
                            HStack(spacing: 12) {
                                VStack(spacing: 4) {
                                    Button {
                                        moveSection(id: sec.id, direction: -1, in: ordered)
                                    } label: {
                                        Image(systemName: "chevron.up")
                                            .font(.caption.bold())
                                            .frame(width: 24, height: 18)
                                    }
                                    .buttonStyle(.plain)
                                    .disabled(idx == 0)

                                    Button {
                                        moveSection(id: sec.id, direction: 1, in: ordered)
                                    } label: {
                                        Image(systemName: "chevron.down")
                                            .font(.caption.bold())
                                            .frame(width: 24, height: 18)
                                    }
                                    .buttonStyle(.plain)
                                    .disabled(idx == ordered.count - 1)
                                }
                                .foregroundStyle(palette.textMuted)

                                VStack(alignment: .leading, spacing: 2) {
                                    Text(sec.title)
                                        .font(.subheadline.weight(.semibold))
                                        .foregroundStyle(isShown ? palette.textPrimary : palette.textMuted)
                                    Text("\(sec.pluginName ?? sec.pluginId) · \(sec.items.count)")
                                        .font(.caption)
                                        .foregroundStyle(palette.textMuted)
                                }

                                Spacer()

                                Button {
                                    var updated = appState.uiPreferences
                                    if isShown {
                                        if !updated.hiddenHomeSectionIds.contains(sec.id) {
                                            updated.hiddenHomeSectionIds.append(sec.id)
                                        }
                                    } else {
                                        updated.hiddenHomeSectionIds.removeAll { $0 == sec.id }
                                    }
                                    Task { await appState.savePreferences(updated) }
                                } label: {
                                    Image(systemName: isShown ? "eye.fill" : "eye.slash")
                                        .font(.subheadline)
                                        .foregroundStyle(isShown ? palette.accent : palette.textMuted)
                                        .frame(width: 34, height: 34)
                                        .background(palette.bgElevated, in: Circle())
                                }
                                .buttonStyle(.plain)
                            }
                            .padding(.horizontal, 14)
                            .padding(.vertical, 10)
                            .vesselCardSurface(palette: palette, cornerRadius: 12)
                            .opacity(isShown ? 1.0 : 0.58)
                        }
                    } else if customizerTab == "plugins" {
                        HStack(spacing: 10) {
                            VesselGlassButton(title: i18n.t("home.enable_all", fallback: "Enable All"), palette: palette) {
                                var u = appState.uiPreferences
                                u.hiddenHomePluginIds = []
                                Task { await appState.savePreferences(u) }
                            }
                            VesselGlassButton(title: i18n.t("home.disable_all", fallback: "Hide All"), palette: palette) {
                                var u = appState.uiPreferences
                                u.hiddenHomePluginIds = nonLiveEnabledPlugins.map(\.id)
                                Task { await appState.savePreferences(u) }
                            }
                            Spacer()
                        }
                        .padding(.bottom, 4)

                        ForEach(nonLiveEnabledPlugins) { plugin in
                            let isShown = !appState.uiPreferences.hiddenHomePluginIds.contains(plugin.id)
                            VesselToggleRow(
                                title: plugin.name,
                                subtitle: plugin.id,
                                isOn: Binding(
                                    get: { isShown },
                                    set: { show in
                                        var updated = appState.uiPreferences
                                        if show {
                                            updated.hiddenHomePluginIds.removeAll { $0 == plugin.id }
                                        } else if !updated.hiddenHomePluginIds.contains(plugin.id) {
                                            updated.hiddenHomePluginIds.append(plugin.id)
                                        }
                                        Task { await appState.savePreferences(updated) }
                                    }
                                ),
                                palette: palette
                            )
                            .padding(.horizontal, 14)
                            .padding(.vertical, 6)
                            .vesselCardSurface(palette: palette, cornerRadius: 12)
                        }
                    } else {
                        HStack {
                            Text(i18n.t("home.hero_sources_hint", fallback: "Select specific plugins for Hero Banner (empty = all visible plugins)"))
                                .font(.caption)
                                .foregroundStyle(palette.textMuted)
                            Spacer()
                            if !appState.uiPreferences.heroPluginIds.isEmpty {
                                Button {
                                    var u = appState.uiPreferences
                                    u.heroPluginIds = []
                                    heroIndex = 0
                                    Task { await appState.savePreferences(u) }
                                } label: {
                                    Text(i18n.t("common.reset", fallback: "Reset"))
                                        .font(.caption.bold())
                                        .foregroundStyle(palette.accent)
                                }
                                .buttonStyle(.plain)
                            }
                        }
                        .padding(.bottom, 4)

                        ForEach(nonLiveEnabledPlugins) { plugin in
                            let selected = appState.uiPreferences.heroPluginIds.contains(plugin.id)
                            VesselToggleRow(
                                title: plugin.name,
                                subtitle: plugin.id,
                                isOn: Binding(
                                    get: { selected },
                                    set: { on in
                                        var u = appState.uiPreferences
                                        if on {
                                            if !u.heroPluginIds.contains(plugin.id) { u.heroPluginIds.append(plugin.id) }
                                        } else {
                                            u.heroPluginIds.removeAll { $0 == plugin.id }
                                        }
                                        heroIndex = 0
                                        Task { await appState.savePreferences(u) }
                                    }
                                ),
                                palette: palette
                            )
                            .padding(.horizontal, 14)
                            .padding(.vertical, 6)
                            .vesselCardSurface(palette: palette, cornerRadius: 12)
                        }
                    }
                }
                .padding(20)
            }
        }
        .frame(width: 520, height: 500)
        .background(palette.bgBase)
    }

    private func orderedAllSections() -> [HomeSection] {
        let order = appState.uiPreferences.homeSectionOrder
        guard !order.isEmpty else { return nonLiveHomeSections }
        let map = Dictionary(uniqueKeysWithValues: order.enumerated().map { ($1, $0) })
        return nonLiveHomeSections.sorted { (map[$0.id] ?? Int.max) < (map[$1.id] ?? Int.max) }
    }

    private func moveSection(id: String, direction: Int, in list: [HomeSection]) {
        var ids = list.map(\.id)
        guard let idx = ids.firstIndex(of: id) else { return }
        let target = idx + direction
        guard target >= 0 && target < ids.count else { return }
        ids.swapAt(idx, target)
        var updated = appState.uiPreferences
        updated.homeSectionOrder = ids
        Task { await appState.savePreferences(updated) }
    }
}
