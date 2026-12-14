import SwiftUI

struct ExtensionDetailView: View {
    @EnvironmentObject private var appState: VesselAppState
    @Environment(\.dismiss) private var dismiss

    let plugin: InstalledPlugin
    let palette: VesselPalette
    let i18n: VesselI18n

    @State private var isEnabled: Bool = true
    @State private var settingValues: [String: String] = [:]
    @State private var isSaving: Bool = false

    var body: some View {
        ScrollView(.vertical, showsIndicators: false) {
            VStack(alignment: .leading, spacing: 20) {
                VesselPageHeader(
                    title: plugin.name,
                    subtitle: "v\(plugin.version) · \(plugin.id)",
                    showBack: true,
                    palette: palette,
                    onBack: { dismiss() }
                )

                // Header card
                HStack(spacing: 16) {
                    AsyncImage(url: plugin.icon.flatMap(URL.init(string:))) { phase in
                        if case .success(let img) = phase {
                            img.resizable().scaledToFit()
                        } else {
                            Image(systemName: "puzzlepiece.extension.fill")
                                .font(.title)
                                .foregroundStyle(palette.accent)
                        }
                    }
                    .frame(width: 60, height: 60)
                    .background(palette.bgElevated, in: RoundedRectangle(cornerRadius: 14, style: .continuous))

                    VStack(alignment: .leading, spacing: 4) {
                        HStack(spacing: 8) {
                            Text(plugin.name)
                                .font(.title2.bold())
                                .foregroundStyle(palette.textPrimary)
                            if plugin.isBuiltin == true {
                                VesselBadge(text: "BUILT-IN", color: palette.accentSecondary)
                            }
                        }
                        Text("v\(plugin.version) · \(plugin.author ?? "Community") · \(plugin.id)")
                            .font(.caption.monospaced())
                            .foregroundStyle(palette.textMuted)
                        if let desc = plugin.description, !desc.isEmpty {
                            Text(desc)
                                .font(.subheadline)
                                .foregroundStyle(palette.textMuted)
                        }
                    }
                    Spacer()
                    Toggle("", isOn: $isEnabled)
                        .labelsHidden()
                        .toggleStyle(.switch)
                        .tint(palette.accent)
                        .onChange(of: isEnabled) { _, newValue in
                            Task {
                                do {
                                    try await appState.bridge.setPluginEnabled(id: plugin.id, enabled: newValue)
                                    await appState.refreshPlugins()
                                } catch {
                                    appState.handleError(error)
                                }
                            }
                        }
                }
                .padding(20)
                .vesselCardSurface(palette: palette, cornerRadius: 18)

                if let schema = plugin.settingsSchema, !schema.isEmpty {
                    VesselSectionCard(
                        title: i18n.t("extensions.pluginSettings", fallback: "Plugin Settings"),
                        subtitle: "Stored locally in SQLite / Keychain",
                        icon: "slider.horizontal.3",
                        palette: palette
                    ) {
                        VStack(spacing: 14) {
                            ForEach(schema) { field in
                                settingRow(field)
                            }
                            HStack {
                                Spacer()
                                VesselPrimaryButton(
                                    title: i18n.t("common.save", fallback: "Save Settings"),
                                    systemImage: "checkmark",
                                    palette: palette,
                                    isLoading: isSaving
                                ) {
                                    Task { await savePluginSettings() }
                                }
                            }
                        }
                    }
                }

                if let domains = plugin.domains, !domains.isEmpty {
                    VesselSectionCard(
                        title: i18n.t("extensions.allowedDomains", fallback: "Declared Network Domains"),
                        subtitle: "SSRF-protected allowlist for this plugin",
                        icon: "shield.lefthalf.filled",
                        palette: palette
                    ) {
                        LazyVGrid(columns: [GridItem(.adaptive(minimum: 180), spacing: 8)], spacing: 8) {
                            ForEach(domains, id: \.self) { domain in
                                Text(domain)
                                    .font(.caption.monospaced())
                                    .foregroundStyle(palette.textPrimary)
                                    .padding(.horizontal, 10)
                                    .padding(.vertical, 6)
                                    .frame(maxWidth: .infinity, alignment: .leading)
                                    .background(palette.bgElevated.opacity(0.65), in: RoundedRectangle(cornerRadius: 8, style: .continuous))
                            }
                        }
                    }
                }

                if plugin.isBuiltin != true {
                    HStack {
                        Spacer()
                        Button(role: .destructive) {
                            Task {
                                do {
                                    try await appState.bridge.uninstallPlugin(id: plugin.id)
                                    await appState.refreshPlugins()
                                    dismiss()
                                } catch {
                                    appState.handleError(error)
                                }
                            }
                        } label: {
                            Label(i18n.t("extensions.uninstall", fallback: "Uninstall Plugin"), systemImage: "trash")
                                .font(.subheadline.bold())
                                .foregroundStyle(palette.danger)
                                .padding(.horizontal, 16)
                                .padding(.vertical, 10)
                                .background(palette.danger.opacity(0.14), in: Capsule())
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
        .task {
            isEnabled = plugin.enabled
            settingValues = (try? await appState.bridge.getPluginSettings(pluginId: plugin.id)) ?? [:]
        }
    }

    @ViewBuilder
    private func settingRow(_ field: PluginSettingField) -> some View {
        let binding = Binding<String>(
            get: { settingValues[field.key] ?? field.defaultValue ?? "" },
            set: { settingValues[field.key] = $0 }
        )

        switch field.kind {
        case "toggle":
            VesselToggleRow(
                title: field.label,
                subtitle: field.description,
                isOn: Binding<Bool>(
                    get: { (settingValues[field.key] ?? field.defaultValue ?? "false").lowercased() == "true" },
                    set: { settingValues[field.key] = $0 ? "true" : "false" }
                ),
                palette: palette
            )
        case "password":
            VStack(alignment: .leading, spacing: 5) {
                Text(field.label).font(.caption.bold()).foregroundStyle(palette.textMuted)
                VesselTextField(placeholder: field.label, text: binding, isSecure: true, palette: palette)
            }
        case "select":
            HStack {
                Text(field.label).font(.subheadline.weight(.semibold)).foregroundStyle(palette.textPrimary)
                Spacer()
                Picker("", selection: binding) {
                    ForEach(field.options ?? [], id: \.self) { opt in
                        Text(opt).tag(opt)
                    }
                }
                .labelsHidden()
            }
        default:
            VStack(alignment: .leading, spacing: 5) {
                Text(field.label).font(.caption.bold()).foregroundStyle(palette.textMuted)
                VesselTextField(placeholder: field.label, text: binding, palette: palette)
            }
        }
    }

    private func savePluginSettings() async {
        isSaving = true
        defer { isSaving = false }
        var payload: [String: Any] = [:]
        for (k, v) in settingValues {
            if v == "true" { payload[k] = true }
            else if v == "false" { payload[k] = false }
            else { payload[k] = v }
        }
        do {
            try await appState.bridge.setPluginSettings(pluginId: plugin.id, values: payload)
            appState.showToast("Settings saved")
        } catch {
            appState.handleError(error)
        }
    }
}
