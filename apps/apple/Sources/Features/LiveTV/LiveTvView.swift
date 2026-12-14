import SwiftUI

/// Unified Live TV screen combining Live TV plugins (e.g. `anthology-tv`) and M3U/Xtream IPTV profiles.
struct LiveTvView: View {
    @EnvironmentObject private var appState: VesselAppState
    let palette: VesselPalette
    let i18n: VesselI18n

    @State private var sourceMode: String = "plugins" // plugins, playlists
    @State private var pluginSections: [HomeSection] = []
    @State private var selectedPluginCategory: String?
    @State private var isLoadingPlugins: Bool = false

    @State private var selectedProfileId: String?
    @State private var groups: [String] = []
    @State private var selectedGroup: String?
    @State private var channels: [IptvChannelModel] = []
    @State private var searchQuery: String = ""
    @State private var favoritesOnly: Bool = false
    @State private var isSyncing: Bool = false
    @State private var showAddProfileSheet: Bool = false
    @State private var showLiveCustomizer: Bool = false

    @State private var newName: String = ""
    @State private var newKind: String = "m3u"
    @State private var newUrl: String = ""
    @State private var newUsername: String = ""
    @State private var newPassword: String = ""
    @State private var newEpgUrl: String = ""

    private var livePlugins: [InstalledPlugin] {
        appState.plugins.filter { p in
            guard p.enabled else { return false }
            let types = (p.contentTypes ?? []).map { $0.lowercased() }
            if types.contains("live") { return true }
            let idLower = p.id.lowercased()
            return idLower.hasSuffix("-tv") || idLower.contains("canli") || idLower.contains("iptv")
        }
    }

    private var filteredPluginSections: [HomeSection] {
        let q = searchQuery.trimmingCharacters(in: .whitespacesAndNewlines).lowercased()
        return pluginSections.compactMap { sec in
            if let cat = selectedPluginCategory, sec.title != cat { return nil }
            let items = q.isEmpty ? sec.items : sec.items.filter { $0.title.lowercased().contains(q) }
            guard !items.isEmpty else { return nil }
            return HomeSection(id: sec.id, pluginId: sec.pluginId, pluginName: sec.pluginName, title: sec.title, items: items)
        }
    }

    var body: some View {
        VStack(spacing: 0) {
            VStack(alignment: .leading, spacing: 14) {
                HStack {
                    VesselPageHeader(
                        title: i18n.t("nav.live_tv", fallback: "Canlı TV"),
                        subtitle: sourceMode == "plugins"
                            ? "\(livePlugins.count) canlı eklenti · \(filteredPluginSections.reduce(0) { $0 + $1.items.count }) kanal"
                            : "\(appState.iptvProfiles.count) liste · \(channels.count) kanal",
                        palette: palette
                    )

                    HStack(spacing: 10) {
                        Picker("", selection: $sourceMode) {
                            Text("Canlı Eklentiler").tag("plugins")
                            Text("M3U / Xtream").tag("playlists")
                        }
                        .pickerStyle(.segmented)
                        .frame(width: 240)

                        VesselIconCircleButton(systemImage: "slider.horizontal.3", palette: palette) {
                            showLiveCustomizer = true
                        }

                        VesselIconCircleButton(
                            systemImage: (isLoadingPlugins || isSyncing) ? "hourglass" : "arrow.triangle.2.circlepath",
                            palette: palette
                        ) {
                            Task {
                                if sourceMode == "plugins" {
                                    await loadLivePlugins()
                                } else {
                                    await syncSelectedProfile()
                                }
                            }
                        }

                        if sourceMode == "playlists" {
                            VesselPrimaryButton(title: "Liste Ekle", systemImage: "plus", palette: palette) {
                                showAddProfileSheet = true
                            }
                        }
                    }
                }

                VesselTextField(
                    placeholder: "Kanal ara...",
                    text: $searchQuery,
                    icon: "magnifyingglass",
                    palette: palette
                )
                .onChange(of: searchQuery) { _, _ in
                    if sourceMode == "playlists" {
                        Task { await reloadChannels() }
                    }
                }

                if sourceMode == "plugins" && !pluginSections.isEmpty {
                    ScrollView(.horizontal, showsIndicators: false) {
                        HStack(spacing: 8) {
                            categoryChip(nil, label: i18n.t("common.all", fallback: "Tümü"))
                            ForEach(pluginSections) { sec in
                                categoryChip(sec.title, label: "\(sec.title) (\(sec.items.count))")
                            }
                        }
                    }
                } else if sourceMode == "playlists" && !appState.iptvProfiles.isEmpty {
                    ScrollView(.horizontal, showsIndicators: false) {
                        HStack(spacing: 8) {
                            ForEach(appState.iptvProfiles) { profile in
                                let active = selectedProfileId == profile.id
                                Button {
                                    selectedProfileId = profile.id
                                    selectedGroup = nil
                                    Task { await loadGroupsAndChannels() }
                                } label: {
                                    Text(profile.name)
                                        .font(.caption.bold())
                                        .foregroundStyle(active ? .black : palette.textPrimary)
                                        .padding(.horizontal, 13)
                                        .padding(.vertical, 7)
                                        .background(active ? palette.accent : palette.bgSurface, in: Capsule())
                                }
                                .buttonStyle(.plain)
                            }
                        }
                    }
                }
            }
            .padding(.horizontal, 28)
            .padding(.top, 52)
            .padding(.bottom, 12)

            ScrollView(.vertical, showsIndicators: false) {
                if sourceMode == "plugins" {
                    pluginChannelsContent
                } else {
                    playlistChannelsContent
                }
            }
        }
        .background(Color.clear)
        .task {
            if selectedProfileId == nil {
                selectedProfileId = appState.iptvProfiles.first?.id
            }
            if livePlugins.isEmpty && !appState.iptvProfiles.isEmpty {
                sourceMode = "playlists"
                await loadGroupsAndChannels()
            } else {
                await loadLivePlugins()
            }
        }
        .sheet(isPresented: $showAddProfileSheet) { addProfileSheet }
        .sheet(isPresented: $showLiveCustomizer) { liveCustomizerSheet }
    }

    private var liveCustomizerSheet: some View {
        VStack(spacing: 0) {
            VesselModalHeader(title: "Canlı TV Görünümü", subtitle: "Kanal kartları ve kategori başlıkları", palette: palette) {
                showLiveCustomizer = false
            }
            VStack(spacing: 14) {
                HStack {
                    Text("Görünüm Modu")
                        .font(.subheadline.weight(.medium))
                        .foregroundStyle(palette.textPrimary)
                    Spacer()
                    Picker("", selection: Binding(
                        get: { appState.uiPreferences.liveTvViewMode },
                        set: { val in
                            var p = appState.uiPreferences
                            p.liveTvViewMode = val
                            Task { await appState.savePreferences(p) }
                        }
                    )) {
                        Text("Izgara").tag("grid")
                        Text("Kompakt Liste").tag("compact_list")
                    }
                    .pickerStyle(.segmented)
                    .frame(width: 220)
                }

                VesselToggleRow(
                    title: "Kategori Başlıklarını Göster",
                    isOn: Binding(
                        get: { appState.uiPreferences.liveTvShowCategories },
                        set: { val in
                            var p = appState.uiPreferences
                            p.liveTvShowCategories = val
                            Task { await appState.savePreferences(p) }
                        }
                    ),
                    palette: palette
                )

                VesselToggleRow(
                    title: "Kanal Logolarını Göster",
                    isOn: Binding(
                        get: { appState.uiPreferences.liveTvShowLogos },
                        set: { val in
                            var p = appState.uiPreferences
                            p.liveTvShowLogos = val
                            Task { await appState.savePreferences(p) }
                        }
                    ),
                    palette: palette
                )

                Spacer()
            }
            .padding(20)
        }
        .frame(minWidth: 420, minHeight: 260)
        .background(palette.bgBase)
    }

    @ViewBuilder
    private var pluginChannelsContent: some View {
        if isLoadingPlugins && pluginSections.isEmpty {
            ProgressView("Canlı kanallar yükleniyor...")
                .padding(60)
        } else if filteredPluginSections.isEmpty {
            VesselEmptyStateView(
                icon: "tv.badge.wifi",
                title: "Canlı TV Eklentisi Bulunamadı",
                subtitle: "Eklentiler bölümünden Anthology (tr) paketini kurun veya M3U/Xtream sekmesinden liste ekleyin.",
                palette: palette,
                actionTitle: i18n.t("common.refresh", fallback: "Yenile"),
                action: { Task { await loadLivePlugins() } }
            )
            .padding(.top, 40)
        } else {
            let isCompact = appState.uiPreferences.liveTvViewMode == "compact_list"
            let columns = isCompact
                ? [GridItem(.flexible())]
                : [GridItem(.adaptive(minimum: 240), spacing: 12)]
            LazyVStack(alignment: .leading, spacing: 24) {
                ForEach(filteredPluginSections) { sec in
                    VStack(alignment: .leading, spacing: 12) {
                        if appState.uiPreferences.liveTvShowCategories {
                            HStack(spacing: 8) {
                                Text(sec.title)
                                    .font(.title3.bold())
                                    .foregroundStyle(palette.textPrimary)
                                VesselBadge(text: "\(sec.items.count)", color: palette.accentSecondary)
                                Spacer()
                            }
                        }

                        LazyVGrid(columns: columns, spacing: isCompact ? 8 : 12) {
                            ForEach(sec.items) { item in
                                Button {
                                    Task { await playLivePluginItem(item) }
                                } label: {
                                    HStack(spacing: 12) {
                                        if appState.uiPreferences.liveTvShowLogos {
                                            AsyncImage(url: item.posterUrl.flatMap(URL.init(string:))) { phase in
                                                if case .success(let img) = phase {
                                                    img.resizable().scaledToFit()
                                                } else {
                                                    Image(systemName: "tv")
                                                        .foregroundStyle(palette.accent)
                                                }
                                            }
                                            .frame(width: 48, height: 34)
                                            .background(palette.bgElevated, in: RoundedRectangle(cornerRadius: 8, style: .continuous))
                                        }

                                        VStack(alignment: .leading, spacing: 2) {
                                            Text(item.title)
                                                .font(.subheadline.weight(.bold))
                                                .foregroundStyle(palette.textPrimary)
                                                .lineLimit(1)
                                            Text(sec.title)
                                                .font(.caption2)
                                                .foregroundStyle(palette.textMuted)
                                                .lineLimit(1)
                                        }
                                        Spacer()
                                        Image(systemName: "play.circle.fill")
                                            .font(.title3)
                                            .foregroundStyle(palette.accent)
                                    }
                                    .padding(12)
                                    .vesselCardSurface(palette: palette, cornerRadius: 14)
                                }
                                .buttonStyle(.plain)
                            }
                        }
                    }
                }
            }
            .padding(.horizontal, 28)
            .padding(.bottom, 32)
        }
    }

    @ViewBuilder
    private var playlistChannelsContent: some View {
        if appState.iptvProfiles.isEmpty {
            VesselEmptyStateView(
                icon: "tv.badge.wifi",
                title: "M3U / Xtream Listesi Yok",
                subtitle: "Canlı TV ve EPG için bir M3U/M3U8 veya Xtream Codes sunucusu ekleyin.",
                palette: palette,
                actionTitle: "Liste Ekle",
                action: { showAddProfileSheet = true }
            )
            .padding(.top, 40)
        } else if channels.isEmpty {
            VesselEmptyStateView(
                icon: "antenna.radiowaves.left.and.right",
                title: "Kanal bulunamadı",
                subtitle: "Kanalları yüklemek için yenile butonuna basın.",
                palette: palette,
                actionTitle: i18n.t("common.refresh", fallback: "Yenile"),
                action: { Task { await syncSelectedProfile() } }
            )
            .padding(.top, 40)
        } else {
            LazyVGrid(columns: [GridItem(.adaptive(minimum: 240), spacing: 12)], spacing: 12) {
                ForEach(channels) { channel in
                    HStack(spacing: 12) {
                        AsyncImage(url: channel.logoUrl.flatMap(URL.init(string:))) { phase in
                            if case .success(let img) = phase {
                                img.resizable().scaledToFit()
                            } else {
                                Image(systemName: "tv").foregroundStyle(palette.accent)
                            }
                        }
                        .frame(width: 48, height: 34)
                        .background(palette.bgElevated, in: RoundedRectangle(cornerRadius: 8, style: .continuous))

                        VStack(alignment: .leading, spacing: 2) {
                            Text(channel.name)
                                .font(.subheadline.weight(.bold))
                                .foregroundStyle(palette.textPrimary)
                                .lineLimit(1)
                            if let grp = channel.groupTitle {
                                Text(grp).font(.caption2).foregroundStyle(palette.textMuted).lineLimit(1)
                            }
                        }
                        Spacer()
                        Button {
                            Task { await toggleFavorite(channel) }
                        } label: {
                            Image(systemName: channel.isFavorite ? "star.fill" : "star")
                                .foregroundStyle(channel.isFavorite ? palette.warning : palette.textMuted)
                        }
                        .buttonStyle(.plain)
                    }
                    .padding(12)
                    .vesselCardSurface(palette: palette, cornerRadius: 14)
                    .contentShape(Rectangle())
                    .onTapGesture { playChannel(channel) }
                }
            }
            .padding(.horizontal, 28)
            .padding(.bottom, 32)
        }
    }

    private func categoryChip(_ cat: String?, label: String) -> some View {
        let active = selectedPluginCategory == cat
        return Button {
            selectedPluginCategory = cat
        } label: {
            Text(label)
                .font(.caption.weight(.bold))
                .foregroundStyle(active ? .black : palette.textPrimary)
                .padding(.horizontal, 12)
                .padding(.vertical, 6)
                .background(active ? palette.accent : palette.bgSurface, in: Capsule())
        }
        .buttonStyle(.plain)
    }

    private var addProfileSheet: some View {
        VStack(spacing: 0) {
            VesselModalHeader(title: "Canlı TV Listesi Ekle", subtitle: "M3U / M3U8 veya Xtream Codes", palette: palette) {
                showAddProfileSheet = false
            }
            ScrollView {
                VStack(alignment: .leading, spacing: 14) {
                    Picker("", selection: $newKind) {
                        Text("M3U / M3U8").tag("m3u")
                        Text("Xtream Codes").tag("xtream")
                    }
                    .pickerStyle(.segmented)

                    VesselTextField(placeholder: "Liste Adı", text: $newName, icon: "tv", palette: palette)
                    VesselTextField(placeholder: "URL", text: $newUrl, icon: "link", palette: palette)
                    if newKind == "xtream" {
                        VesselTextField(placeholder: "Kullanıcı Adı", text: $newUsername, icon: "person", palette: palette)
                        VesselTextField(placeholder: "Şifre", text: $newPassword, isSecure: true, icon: "lock", palette: palette)
                    }
                    VesselTextField(placeholder: "İsteğe Bağlı XMLTV EPG URL", text: $newEpgUrl, icon: "calendar", palette: palette)

                    HStack {
                        Spacer()
                        VesselGlassButton(title: i18n.t("common.cancel", fallback: "İptal"), palette: palette) { showAddProfileSheet = false }
                        VesselPrimaryButton(title: "Kaydet ve Eşitle", systemImage: "checkmark", palette: palette) {
                            guard !newName.trimmingCharacters(in: .whitespaces).isEmpty,
                                  !newUrl.trimmingCharacters(in: .whitespaces).isEmpty else { return }
                            Task { await createProfile() }
                        }
                    }
                }
                .padding(20)
            }
        }
        .frame(minWidth: 460, minHeight: 360)
        .background(palette.bgBase)
    }

    private func loadLivePlugins() async {
        let ids = livePlugins.map(\.id)
        guard !ids.isEmpty else {
            pluginSections = []
            return
        }
        isLoadingPlugins = true
        defer { isLoadingPlugins = false }
        do {
            pluginSections = try await appState.bridge.getHomeFeeds(pluginIds: ids)
        } catch {
            appState.handleError(error)
        }
    }

    private func playLivePluginItem(_ item: MediaItem) async {
        do {
            let streams = try await appState.bridge.getStreams(pluginId: item.pluginId, nativeId: item.nativeId, episodeNativeId: nil)
            if var first = streams.first {
                first.isLive = true
                await appState.playerController.play(
                    candidate: first,
                    allCandidates: streams,
                    title: item.title,
                    subtitle: "Canlı TV",
                    media: item,
                    episodeNativeId: nil,
                    seasonNumber: nil,
                    episodeNumber: nil,
                    resumePositionMs: 0,
                    bridge: appState.bridge
                )
            } else {
                appState.showToast("Yayın akışı bulunamadı")
            }
        } catch {
            appState.handleError(error)
        }
    }

    private func createProfile() async {
        do {
            let created = try await appState.bridge.upsertIptvProfile(
                name: newName, kind: newKind, url: newUrl,
                username: newUsername.isEmpty ? nil : newUsername,
                password: newPassword.isEmpty ? nil : newPassword,
                epgUrl: newEpgUrl.isEmpty ? nil : newEpgUrl
            )
            appState.iptvProfiles = (try? await appState.bridge.listIptvProfiles()) ?? appState.iptvProfiles
            selectedProfileId = created.id
            showAddProfileSheet = false
            newName = ""; newUrl = ""; newUsername = ""; newPassword = ""; newEpgUrl = ""
            await syncSelectedProfile()
        } catch {
            appState.handleError(error)
        }
    }

    private func syncSelectedProfile() async {
        guard let pid = selectedProfileId else { return }
        isSyncing = true
        defer { isSyncing = false }
        do {
            let count = try await appState.bridge.syncIptvProfile(id: pid)
            appState.showToast("\(count) kanal eşitlendi")
            await loadGroupsAndChannels()
        } catch {
            appState.handleError(error)
        }
    }

    private func loadGroupsAndChannels() async {
        guard let pid = selectedProfileId else { return }
        groups = (try? await appState.bridge.listIptvGroups(profileId: pid)) ?? []
        await reloadChannels()
    }

    private func reloadChannels() async {
        guard let pid = selectedProfileId else { return }
        let q = searchQuery.trimmingCharacters(in: .whitespacesAndNewlines)
        channels = (try? await appState.bridge.searchIptvChannels(
            profileId: pid, query: q.isEmpty ? nil : q, group: selectedGroup, favoritesOnly: favoritesOnly
        )) ?? []
    }

    private func toggleFavorite(_ channel: IptvChannelModel) async {
        do {
            try await appState.bridge.setIptvFavorite(channelId: channel.id, isFavorite: !channel.isFavorite)
            await reloadChannels()
        } catch {
            appState.handleError(error)
        }
    }

    private func playChannel(_ channel: IptvChannelModel) {
        let candidate = StreamCandidate(url: channel.streamUrl, label: channel.name, quality: "LIVE", format: "hls", isLive: true)
        Task {
            await appState.playerController.play(
                candidate: candidate, allCandidates: [candidate],
                title: channel.name, subtitle: channel.groupTitle,
                media: nil, episodeNativeId: nil, seasonNumber: nil, episodeNumber: nil,
                resumePositionMs: 0, bridge: appState.bridge
            )
        }
    }
}
