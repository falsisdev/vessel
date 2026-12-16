import SwiftUI

struct SettingsView: View {
    @EnvironmentObject private var appState: VesselAppState
    let palette: VesselPalette
    let i18n: VesselI18n
    let showEmbeddedExtensionsAndDownloads: Bool

    @State private var hoveredTileId: String? = nil

    private var gridColumns: [GridItem] {
        #if os(iOS)
        return [GridItem(.adaptive(minimum: 300), spacing: 16)]
        #else
        return [GridItem(.flexible(), spacing: 16), GridItem(.flexible(), spacing: 16)]
        #endif
    }

    var body: some View {
        ScrollView(.vertical, showsIndicators: false) {
            VStack(alignment: .leading, spacing: 24) {
                VesselPageHeader(
                    title: i18n.t("settings.title", fallback: "Settings"),
                    subtitle: i18n.t("app.tagline", fallback: "Local-First Streaming & Media Center"),
                    palette: palette
                )

                if showEmbeddedExtensionsAndDownloads {
                    VesselSectionCard(
                        title: i18n.t("nav.extensions", fallback: "Extensions"),
                        icon: "puzzlepiece.extension.fill",
                        palette: palette
                    ) {
                        LazyVGrid(columns: gridColumns, spacing: 14) {
                            settingsTile(
                                id: "extensions",
                                icon: "puzzlepiece.extension.fill",
                                color: palette.accent,
                                title: i18n.t("nav.extensions", fallback: "Extensions"),
                                subtitle: "\(appState.plugins.count) \(i18n.t("nav.extensions", fallback: "Extensions"))"
                            ) {
                                ExtensionsView(palette: palette, i18n: i18n)
                            }

                            settingsTile(
                                id: "downloads",
                                icon: "arrow.down.circle.fill",
                                color: palette.accentSecondary,
                                title: i18n.t("nav.downloads", fallback: "Downloads"),
                                subtitle: "\(appState.downloads.count) \(i18n.t("nav.downloads", fallback: "Downloads"))"
                            ) {
                                DownloadsView(palette: palette, i18n: i18n)
                            }
                        }
                    }
                }

                VesselSectionCard(
                    title: i18n.t("settings.ui_customization", fallback: "Preferences"),
                    subtitle: i18n.t("settings.subtitle", fallback: "Themes, subtitles, playback engine, cloud sync & backups"),
                    icon: "slider.horizontal.3",
                    palette: palette
                ) {
                    LazyVGrid(columns: gridColumns, spacing: 16) {
                        settingsTile(
                            id: "appearance",
                            icon: "paintbrush.fill",
                            color: palette.accent,
                            title: i18n.t("settings.appearance", fallback: "Appearance & Theme"),
                            subtitle: "\(appState.themeManager.activeTheme.name) · \(i18n.locale.uppercased())"
                        ) {
                            AppearanceSettingsView(palette: palette, i18n: i18n)
                        }

                        settingsTile(
                            id: "subtitles",
                            icon: "captions.bubble.fill",
                            color: palette.warning,
                            title: i18n.t("settings.subtitles_title", fallback: "Subtitle Customization"),
                            subtitle: "\(Int(appState.uiPreferences.subtitleStyle.fontSizePx))pt · \(appState.uiPreferences.dualSubtitles.enabled ? i18n.t("settings.tab_subtitles", fallback: "Dual Subtitles") : i18n.t("settings.subtitles_title", fallback: "Subtitles"))"
                        ) {
                            SubtitleSettingsView(palette: palette, i18n: i18n)
                        }

                        settingsTile(
                            id: "playback",
                            icon: "play.rectangle.on.rectangle.fill",
                            color: palette.accentSecondary,
                            title: i18n.t("settings.playback_privacy", fallback: "Playback & Privacy"),
                            subtitle: "\(appState.uiPreferences.playerEngine.uppercased()) · \(appState.uiPreferences.playerUiStyle == "system" ? i18n.t("player.ui_system", fallback: "System Player") : i18n.t("player.ui_custom", fallback: "Custom HUD"))"
                        ) {
                            PlaybackSettingsView(palette: palette, i18n: i18n)
                        }

                        settingsTile(
                            id: "integrations",
                            icon: "icloud.and.arrow.up.fill",
                            color: palette.success,
                            title: i18n.t("settings.sync_integrations", fallback: "Cloud Sync, Debrid & Trackers"),
                            subtitle: "Vessel Cloud QR · Real-Debrid · TorBox · Simkl · Trakt"
                        ) {
                            IntegrationsSettingsView(palette: palette, i18n: i18n)
                        }

                        settingsTile(
                            id: "automation",
                            icon: "sparkles",
                            color: palette.accent,
                            title: i18n.t("shortcuts.title", fallback: "Shortcuts & Automation"),
                            subtitle: "\(appState.automationRules.count) \(i18n.t("shortcuts.tab_rules", fallback: "Shortcuts")) · \(appState.playerProfiles.count) \(i18n.t("shortcuts.tab_profiles", fallback: "Player Profiles"))"
                        ) {
                            AutomationSettingsView(palette: palette, i18n: i18n)
                        }

                        settingsTile(
                            id: "backup",
                            icon: "externaldrive.fill.badge.timemachine",
                            color: palette.warning,
                            title: i18n.t("settings.backup_title", fallback: "Backup & Restore"),
                            subtitle: i18n.t("settings.backup", fallback: "Portable Backup (.backup.vessel)")
                        ) {
                            BackupSettingsView(palette: palette, i18n: i18n)
                        }
                    }
                }

                VesselSectionCard(
                    title: i18n.t("app.name", fallback: "Vessel"),
                    icon: "cpu.fill",
                    palette: palette
                ) {
                    HStack(spacing: 14) {
                        diagnosticChip(label: "VERSION", value: "v\(appState.engineInfo.version)", color: palette.accent)
                        diagnosticChip(
                            label: "RUST CORE",
                            value: appState.bridge.isNativeCoreLinked ? "ACTIVE" : "PREVIEW",
                            color: appState.bridge.isNativeCoreLinked ? palette.success : palette.warning
                        )
                        diagnosticChip(
                            label: "ENGINE",
                            value: MPVKitSurfaceView.isAvailable ? "AVPLAYER + MPV" : "AVPLAYER",
                            color: palette.accentSecondary
                        )
                    }
                }
            }
            .frame(maxWidth: .infinity, alignment: .leading)
            .padding(.horizontal, 32)
            .padding(.top, 52)
            .padding(.bottom, 44)
        }
        .background(Color.clear)
    }

    private func settingsTile<Destination: View>(
        id: String,
        icon: String,
        color: Color,
        title: String,
        subtitle: String,
        @ViewBuilder destination: () -> Destination
    ) -> some View {
        let isHovered = hoveredTileId == id
        return NavigationLink(destination: destination) {
            HStack(spacing: 16) {
                Image(systemName: icon)
                    .font(.system(size: 19, weight: .semibold))
                    .foregroundStyle(color)
                    .frame(width: 48, height: 48)
                    .background(color.opacity(0.16), in: RoundedRectangle(cornerRadius: 13, style: .continuous))
                    .overlay(RoundedRectangle(cornerRadius: 13, style: .continuous).strokeBorder(color.opacity(0.28), lineWidth: 0.9))

                VStack(alignment: .leading, spacing: 4) {
                    Text(title)
                        .font(.headline.weight(.semibold))
                        .foregroundStyle(palette.textPrimary)
                        .lineLimit(1)
                    Text(subtitle)
                        .font(.caption)
                        .foregroundStyle(palette.textMuted)
                        .lineLimit(2)
                }

                Spacer(minLength: 8)

                Image(systemName: "chevron.right")
                    .font(.caption.bold())
                    .foregroundStyle(isHovered ? palette.accent : palette.textMuted)
                    .offset(x: isHovered ? 2 : 0)
            }
            .padding(18)
            .frame(maxWidth: .infinity, alignment: .leading)
            .background(
                palette.bgElevated.opacity(isHovered ? 0.85 : 0.62),
                in: RoundedRectangle(cornerRadius: 16, style: .continuous)
            )
            .overlay(
                RoundedRectangle(cornerRadius: 16, style: .continuous)
                    .strokeBorder(isHovered ? color.opacity(0.5) : palette.border.opacity(0.55), lineWidth: isHovered ? 1.2 : 0.9)
            )
            .scaleEffect(isHovered ? 1.01 : 1.0)
            .animation(.spring(response: 0.25, dampingFraction: 0.82), value: isHovered)
            .contentShape(RoundedRectangle(cornerRadius: 16, style: .continuous))
        }
        .buttonStyle(.plain)
        .onHover { inside in
            hoveredTileId = inside ? id : (hoveredTileId == id ? nil : hoveredTileId)
        }
    }

    private func diagnosticChip(label: String, value: String, color: Color) -> some View {
        VStack(alignment: .leading, spacing: 4) {
            Text(label)
                .font(.system(size: 10, weight: .bold))
                .tracking(1.1)
                .foregroundStyle(palette.textMuted)
            Text(value)
                .font(.subheadline.bold().monospaced())
                .foregroundStyle(color)
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .padding(14)
        .background(palette.bgElevated.opacity(0.65), in: RoundedRectangle(cornerRadius: 13, style: .continuous))
        .overlay(RoundedRectangle(cornerRadius: 13, style: .continuous).strokeBorder(palette.border.opacity(0.5), lineWidth: 0.8))
    }
}
