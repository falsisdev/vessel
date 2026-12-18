import SwiftUI

struct PluginPackageGroup: Identifiable {
    let id: String
    let title: String
    let isBuiltin: Bool
    let iconUrl: String?
    let plugins: [InstalledPlugin]
}

/// 2-level full-page Extensions manager:
/// Level 1: Plugin Packages / Repositories (e.g. Anthology, Built-in)
/// Level 2: Plugins inside selected package -> Full-page ExtensionDetailView
struct ExtensionsView: View {
    @EnvironmentObject private var appState: VesselAppState
    let palette: VesselPalette
    let i18n: VesselI18n

    @State private var searchText: String = ""
    @State private var showStoreSheet: Bool = false
    @State private var showAddModal: Bool = false
    @State private var manualSourceInput: String = ""
    @State private var isUpdatingAll: Bool = false

    private var filteredPlugins: [InstalledPlugin] {
        let q = searchText.trimmingCharacters(in: .whitespacesAndNewlines).lowercased()
        guard !q.isEmpty else { return appState.plugins }
        return appState.plugins.filter {
            $0.name.lowercased().contains(q)
                || $0.id.lowercased().contains(q)
                || ($0.repoId ?? "").lowercased().contains(q)
                || ($0.description ?? "").lowercased().contains(q)
        }
    }

    private var groupedPackages: [PluginPackageGroup] {
        var buckets: [String: [InstalledPlugin]] = [:]
        for p in filteredPlugins {
            let key: String
            if p.isBuiltin == true {
                key = "__builtin__"
            } else if let rid = p.repoId, !rid.isEmpty, rid != "Stremio & External" {
                key = rid
            } else if let url = p.repoUrl, url.contains("anthology") {
                key = "anthology-vessel"
            } else {
                key = "__standalone__"
            }
            buckets[key, default: []].append(p)
        }

        return buckets.map { key, list in
            let sorted = list.sorted { $0.name.localizedCaseInsensitiveCompare($1.name) == .orderedAscending }
            let title: String
            if key == "__builtin__" {
                title = i18n.t("extensions.official", fallback: "Built-in (Vessel)")
            } else if key == "__standalone__" {
                title = i18n.t("extensions.community", fallback: "Standalone Plugins")
            } else {
                title = key
            }
            let repoIconUrl = sorted
                .compactMap { $0.repoIconUrl?.trimmingCharacters(in: .whitespacesAndNewlines) }
                .first { !$0.isEmpty }
            return PluginPackageGroup(id: key, title: title, isBuiltin: key == "__builtin__", iconUrl: repoIconUrl, plugins: sorted)
        }
        .sorted { a, b in
            if a.isBuiltin != b.isBuiltin { return !a.isBuiltin }
            return a.title.localizedCaseInsensitiveCompare(b.title) == .orderedAscending
        }
    }

    var body: some View {
        ScrollView(.vertical, showsIndicators: false) {
            VStack(alignment: .leading, spacing: 20) {
                HStack(alignment: .center) {
                    VesselPageHeader(
                        title: i18n.t("nav.extensions", fallback: "Extensions"),
                        subtitle: "\(groupedPackages.count) paket · \(appState.plugins.count) eklenti",
                        palette: palette
                    )
                    HStack(spacing: 10) {
                        VesselGlassButton(
                            title: isUpdatingAll ? i18n.t("extensions.checking_updates", fallback: "Checking...") : i18n.t("extensions.check_updates", fallback: "Check Updates"),
                            systemImage: "arrow.triangle.2.circlepath",
                            palette: palette
                        ) {
                            Task { await updateAll() }
                        }
                        VesselPrimaryButton(title: i18n.t("extensions.install_now", fallback: "Install"), systemImage: "plus", palette: palette) {
                            showAddModal = true
                        }
                    }
                }

                // Live Installation Progress Banner
                if let prog = appState.installProgress {
                    VStack(alignment: .leading, spacing: 8) {
                        HStack {
                            ProgressView().controlSize(.small)
                            Text("\(prog.sourceName): \(prog.completed) / \(prog.total)")
                                .font(.subheadline.bold())
                                .foregroundStyle(palette.textPrimary)
                            Spacer()
                            if !prog.currentPluginName.isEmpty {
                                Text(prog.currentPluginName)
                                    .font(.caption)
                                    .foregroundStyle(palette.textMuted)
                            }
                        }
                        ProgressView(value: Double(prog.completed), total: Double(max(1, prog.total)))
                            .tint(palette.accent)
                    }
                    .padding(16)
                    .vesselCardSurface(palette: palette, cornerRadius: 16)
                }

                // Shortcode Store Banner
                Button {
                    showStoreSheet = true
                } label: {
                    HStack(spacing: 14) {
                        Image(systemName: "bag.fill")
                            .font(.title3.bold())
                            .foregroundStyle(.black)
                            .frame(width: 44, height: 44)
                            .background(palette.accent, in: RoundedRectangle(cornerRadius: 12, style: .continuous))
                        VStack(alignment: .leading, spacing: 2) {
                            Text(i18n.t("extensions.resolve", fallback: "Kısa Kod Mağazası"))
                                .font(.headline.bold())
                                .foregroundStyle(palette.textPrimary)
                            Text(i18n.t("extensions.filter_repo", fallback: "Doğrulanmış depoları incele ve tek tıkla kur"))
                                .font(.caption)
                                .foregroundStyle(palette.textMuted)
                                .lineLimit(1)
                        }
                        Spacer()
                        Image(systemName: "chevron.right")
                            .font(.subheadline.bold())
                            .foregroundStyle(palette.accent)
                    }
                    .padding(16)
                    .vesselGlass(palette: palette, cornerRadius: 16, elevation: 0.8)
                }
                .buttonStyle(.plain)

                // Search bar
                VesselTextField(
                    placeholder: i18n.t("extensions.filter_installed", fallback: "Filter installed plugins..."),
                    text: $searchText,
                    icon: "magnifyingglass",
                    palette: palette
                )

                // Level 1: Plugin Packages / Repositories Grid
                LazyVGrid(columns: [GridItem(.adaptive(minimum: 300), spacing: 14)], spacing: 14) {
                    ForEach(groupedPackages) { group in
                        NavigationLink {
                            ExtensionGroupDetailView(group: group, palette: palette, i18n: i18n)
                        } label: {
                            HStack(spacing: 14) {
                                ZStack {
                                    RoundedRectangle(cornerRadius: 12, style: .continuous)
                                        .fill(group.isBuiltin ? palette.accentSecondary.opacity(0.18) : palette.accent.opacity(0.18))
                                        .frame(width: 46, height: 46)
                                    if let iconStr = group.iconUrl, let url = URL(string: iconStr) {
                                        AsyncImage(url: url) { phase in
                                            if let img = phase.image {
                                                img
                                                    .resizable()
                                                    .scaledToFit()
                                                    .padding(6)
                                            } else {
                                                Image(systemName: group.isBuiltin ? "cube.box.fill" : "shippingbox.fill")
                                                    .font(.title3)
                                                    .foregroundStyle(group.isBuiltin ? palette.accentSecondary : palette.accent)
                                            }
                                        }
                                        .frame(width: 46, height: 46)
                                        .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
                                    } else {
                                        Image(systemName: group.isBuiltin ? "cube.box.fill" : "shippingbox.fill")
                                            .font(.title3)
                                            .foregroundStyle(group.isBuiltin ? palette.accentSecondary : palette.accent)
                                    }
                                }

                                VStack(alignment: .leading, spacing: 4) {
                                    HStack(spacing: 6) {
                                        Text(group.title)
                                            .font(.headline.bold())
                                            .foregroundStyle(palette.textPrimary)
                                            .lineLimit(1)
                                        if group.isBuiltin {
                                            VesselBadge(text: "BUILT-IN", color: palette.accentSecondary)
                                        }
                                    }
                                    let activeCount = group.plugins.filter(\.enabled).count
                                    Text("\(group.plugins.count) eklenti · \(activeCount) \(i18n.t("home.active_count", fallback: "active"))")
                                        .font(.caption)
                                        .foregroundStyle(palette.textMuted)
                                }
                                Spacer()
                                Image(systemName: "chevron.right")
                                    .font(.caption.bold())
                                    .foregroundStyle(palette.textMuted)
                            }
                            .padding(16)
                            .vesselCardSurface(palette: palette, cornerRadius: 16)
                        }
                        .buttonStyle(.plain)
                    }
                }
            }
            .frame(maxWidth: .infinity, alignment: .leading)
            .padding(.horizontal, 28)
            .padding(.top, 38)
            .padding(.bottom, 36)
        }
        .background(Color.clear)
        .task { await appState.refreshPlugins() }
        .sheet(isPresented: $showStoreSheet) {
            ShortcodeStoreSheet(palette: palette, i18n: i18n)
        }
        .sheet(isPresented: $showAddModal) {
            addSourceSheet
        }
    }

    private var addSourceSheet: some View {
        VStack(spacing: 0) {
            VesselModalHeader(
                title: i18n.t("extensions.install_now", fallback: "Install Plugin or Repository"),
                subtitle: "tr, anthology, gh:user/repo, https://.../repo.json",
                palette: palette
            ) { showAddModal = false }

            VStack(alignment: .leading, spacing: 16) {
                VesselTextField(
                    placeholder: "tr, gh:user/repo, https://...",
                    text: $manualSourceInput,
                    icon: "link",
                    palette: palette
                )

                HStack {
                    Spacer()
                    VesselGlassButton(title: i18n.t("common.cancel", fallback: "Cancel"), palette: palette) { showAddModal = false }
                    VesselPrimaryButton(title: i18n.t("common.install", fallback: "Install"), systemImage: "arrow.down.circle.fill", palette: palette) {
                        let input = manualSourceInput.trimmingCharacters(in: .whitespacesAndNewlines)
                        guard !input.isEmpty else { return }
                        manualSourceInput = ""
                        showAddModal = false
                        Task {
                            do {
                                let count = try await appState.bridge.installSource(rawInput: input) { progress in
                                    Task { @MainActor in
                                        appState.installProgress = progress
                                    }
                                }
                                appState.installProgress = nil
                                await appState.refreshPlugins()
                                await appState.refreshHomeFeeds()
                                appState.showToast("\(count) eklenti kuruldu")
                            } catch {
                                appState.installProgress = nil
                                appState.handleError(error)
                            }
                        }
                    }
                }
            }
            .padding(20)
            Spacer()
        }
        .frame(minWidth: 460, minHeight: 220)
        .background(palette.bgBase)
    }

    private func updateAll() async {
        isUpdatingAll = true
        defer { isUpdatingAll = false }
        do {
            try await appState.bridge.updateAllPlugins()
            await appState.refreshPlugins()
            appState.showToast(i18n.t("extensions.batch_updated_msg", fallback: "Plugins updated", args: ["count": "\(appState.plugins.count)"]))
        } catch {
            appState.handleError(error)
        }
    }
}

/// Level 2: Full-page list of plugins inside a selected Repository/Package group.
struct ExtensionGroupDetailView: View {
    @EnvironmentObject private var appState: VesselAppState
    @Environment(\.dismiss) private var dismiss
    let group: PluginPackageGroup
    let palette: VesselPalette
    let i18n: VesselI18n

    @State private var showRemovePackageAlert: Bool = false
    @State private var isRemovingPackage: Bool = false

    private var livePlugins: [InstalledPlugin] {
        let ids = Set(group.plugins.map(\.id))
        return appState.plugins.filter { ids.contains($0.id) }
            .sorted { $0.name.localizedCaseInsensitiveCompare($1.name) == .orderedAscending }
    }

    var body: some View {
        ScrollView(.vertical, showsIndicators: false) {
            VStack(alignment: .leading, spacing: 20) {
                HStack(alignment: .center, spacing: 10) {
                    VesselPageHeader(
                        title: group.title,
                        subtitle: "\(livePlugins.count) eklenti",
                        showBack: true,
                        palette: palette,
                        onBack: { dismiss() }
                    )

                    VesselGlassButton(title: i18n.t("extensions.enable_all", fallback: "Enable All"), palette: palette) {
                        Task { await setAllEnabled(true) }
                    }
                    VesselGlassButton(title: i18n.t("extensions.disable_all", fallback: "Disable All"), palette: palette) {
                        Task { await setAllEnabled(false) }
                    }

                    if !group.isBuiltin {
                        Button(role: .destructive) {
                            showRemovePackageAlert = true
                        } label: {
                            Label(i18n.t("common.delete", fallback: "Paketi Kaldır"), systemImage: "trash")
                                .font(.subheadline.bold())
                                .foregroundStyle(palette.danger)
                                .padding(.horizontal, 14)
                                .padding(.vertical, 9)
                                .background(palette.danger.opacity(0.15), in: Capsule())
                        }
                        .buttonStyle(.plain)
                        .disabled(isRemovingPackage)
                    }
                }

                LazyVGrid(columns: [GridItem(.adaptive(minimum: 290), spacing: 14)], spacing: 14) {
                    ForEach(livePlugins) { plugin in
                        NavigationLink {
                            ExtensionDetailView(plugin: plugin, palette: palette, i18n: i18n)
                        } label: {
                            HStack(spacing: 14) {
                                AsyncImage(url: plugin.icon.flatMap(URL.init(string:))) { phase in
                                    if case .success(let img) = phase {
                                        img.resizable().scaledToFit()
                                    } else {
                                        Image(systemName: "puzzlepiece.extension.fill")
                                            .font(.title3)
                                            .foregroundStyle(palette.accent)
                                    }
                                }
                                .frame(width: 40, height: 40)
                                .background(palette.bgElevated, in: RoundedRectangle(cornerRadius: 10, style: .continuous))

                                VStack(alignment: .leading, spacing: 3) {
                                    Text(plugin.name)
                                        .font(.subheadline.weight(.bold))
                                        .foregroundStyle(palette.textPrimary)
                                        .lineLimit(1)
                                        .truncationMode(.tail)
                                    Text("v\(plugin.version) · \(plugin.id)")
                                        .font(.caption2.monospaced())
                                        .foregroundStyle(palette.textMuted)
                                        .lineLimit(1)
                                        .truncationMode(.middle)
                                }
                                Spacer()
                                Circle()
                                    .fill(plugin.enabled ? palette.success : palette.textMuted.opacity(0.35))
                                    .frame(width: 9, height: 9)
                                Image(systemName: "chevron.right")
                                    .font(.caption.bold())
                                    .foregroundStyle(palette.textMuted)
                            }
                            .padding(14)
                            .vesselCardSurface(palette: palette, cornerRadius: 14)
                        }
                        .buttonStyle(.plain)
                    }
                }
            }
            .frame(maxWidth: .infinity, alignment: .leading)
            .padding(.horizontal, 28)
            .padding(.top, 38)
            .padding(.bottom, 36)
        }
        .background(Color.clear)
        .navigationBarBackButtonHidden(true)
        .alert("\(group.title) paketini kaldır?", isPresented: $showRemovePackageAlert) {
            Button(i18n.t("common.cancel", fallback: "İptal"), role: .cancel) {}
            Button(i18n.t("common.delete", fallback: "Kaldır"), role: .destructive) {
                Task { await removeEntirePackage() }
            }
        } message: {
            Text("Bu paketteki \(livePlugins.count) eklentinin tamamı cihazınızdan kaldırılacak.")
        }
    }

    private func setAllEnabled(_ enabled: Bool) async {
        for p in livePlugins {
            try? await appState.bridge.setPluginEnabled(id: p.id, enabled: enabled)
        }
        await appState.refreshPlugins()
        appState.showToast(enabled ? i18n.t("extensions.enabled_group", fallback: "Etkinleştirildi", args: ["name": group.title]) : i18n.t("extensions.disabled_group", fallback: "Devre dışı bırakıldı", args: ["name": group.title]))
    }

    private func removeEntirePackage() async {
        isRemovingPackage = true
        defer { isRemovingPackage = false }
        for p in livePlugins where p.isBuiltin != true {
            try? await appState.bridge.uninstallPlugin(id: p.id)
        }
        await appState.refreshPlugins()
        await appState.refreshHomeFeeds()
        appState.showToast(i18n.t("extensions.removed_group", fallback: "Kaldırıldı", args: ["name": group.title]))
        dismiss()
    }
}
