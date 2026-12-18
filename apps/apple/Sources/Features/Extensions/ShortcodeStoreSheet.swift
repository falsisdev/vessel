import SwiftUI

struct ShortcodeStoreSheet: View {
    @EnvironmentObject private var appState: VesselAppState
    @Environment(\.dismiss) private var dismiss
    let palette: VesselPalette
    let i18n: VesselI18n

    @State private var entries: [ShortcodeStoreEntry] = []
    @State private var isLoading: Bool = true
    @State private var installingCode: String?

    var body: some View {
        VStack(spacing: 0) {
            HStack(spacing: 10) {
                VesselModalHeader(
                    title: i18n.t("extensions.shortcodeStore", fallback: "Shortcode Plugin Store"),
                    subtitle: "Verified Vessel repositories with one-click installation",
                    palette: palette
                ) { dismiss() }
            }
            HStack {
                Spacer()
                Button {
                    Task { await reloadStore() }
                } label: {
                    Label(i18n.t("common.refresh", fallback: "Refresh"), systemImage: "arrow.clockwise")
                        .font(.caption.bold())
                }
                .buttonStyle(.bordered)
                .disabled(isLoading)
            }
            .padding(.horizontal, 20)
            .padding(.bottom, 8)

            ScrollView(.vertical, showsIndicators: false) {
                if isLoading {
                    ProgressView().padding(60)
                } else if entries.isEmpty {
                    VesselEmptyStateView(
                        icon: "bag",
                        title: i18n.t("extensions.storeEmpty", fallback: "No Store Repositories Loaded"),
                        subtitle: i18n.t("extensions.storeEmptyHint", fallback: "Use Add Source to install any shortcode or repo.json URL directly."),
                        palette: palette
                    )
                    .padding(24)
                } else {
                    LazyVStack(spacing: 12) {
                        ForEach(entries) { entry in
                            HStack(spacing: 14) {
                                VStack(alignment: .leading, spacing: 5) {
                                    HStack(spacing: 8) {
                                        Text(entry.name)
                                            .font(.headline.bold())
                                            .foregroundStyle(palette.textPrimary)
                                        VesselBadge(text: entry.shortcode, color: palette.accent)
                                    }
                                    if let desc = entry.description, !desc.isEmpty {
                                        Text(desc)
                                            .font(.caption)
                                            .foregroundStyle(palette.textMuted)
                                            .lineLimit(2)
                                    }
                                    if let count = entry.pluginCount {
                                        Text("\(count) plugins included")
                                            .font(.caption2.bold())
                                            .foregroundStyle(palette.accentSecondary)
                                    }
                                }
                                Spacer()
                                VesselPrimaryButton(
                                    title: i18n.t("common.install", fallback: "Install"),
                                    systemImage: "arrow.down.circle.fill",
                                    palette: palette,
                                    isLoading: installingCode == entry.shortcode
                                ) {
                                    Task { await install(entry) }
                                }
                            }
                            .padding(16)
                            .vesselCardSurface(palette: palette, cornerRadius: 16)
                        }
                    }
                    .padding(20)
                }
            }
        }
        .frame(minWidth: 520, minHeight: 420)
        .background(palette.bgBase)
        .task {
            await reloadStore()
        }
    }

    private func reloadStore() async {
        isLoading = true
        entries = (try? await appState.bridge.listShortcodeStore()) ?? []
        isLoading = false
    }

    private func install(_ entry: ShortcodeStoreEntry) async {
        installingCode = entry.shortcode
        defer { installingCode = nil }
        do {
            let count = try await appState.bridge.installSource(rawInput: entry.shortcode) { progress in
                Task { @MainActor in
                    appState.installProgress = progress
                }
            }
            appState.installProgress = nil
            await appState.refreshPlugins()
            await appState.refreshHomeFeeds()
            appState.showToast("\(entry.name): \(count) eklenti kuruldu")
        } catch {
            appState.installProgress = nil
            appState.handleError(error)
        }
    }
}
