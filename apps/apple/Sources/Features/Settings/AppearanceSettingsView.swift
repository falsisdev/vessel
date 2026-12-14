import SwiftUI
import UniformTypeIdentifiers

struct AppearanceSettingsView: View {
    @EnvironmentObject private var appState: VesselAppState
    @Environment(\.dismiss) private var dismiss
    let palette: VesselPalette
    let i18n: VesselI18n

    @State private var showThemeImporter: Bool = false

    private var prefsBinding: Binding<UiPreferences> {
        Binding(
            get: { appState.uiPreferences },
            set: { updated in
                Task { await appState.savePreferences(updated) }
            }
        )
    }

    var body: some View {
        ScrollView(.vertical, showsIndicators: false) {
            VStack(alignment: .leading, spacing: 20) {
                VesselPageHeader(
                    title: i18n.t("settings.appearance", fallback: "Appearance & Theme"),
                    subtitle: i18n.t("settings.theme_desc", fallback: "Choose a palette or import .theme.vessel JSON"),
                    showBack: true,
                    palette: palette,
                    onBack: { dismiss() }
                )

                VesselSectionCard(
                    title: i18n.t("settings.theme_label", fallback: "Theme"),
                    subtitle: i18n.t("settings.theme_desc", fallback: "11 unified palettes"),
                    icon: "paintpalette.fill",
                    palette: palette
                ) {
                    VStack(alignment: .leading, spacing: 14) {
                        LazyVGrid(columns: [GridItem(.adaptive(minimum: 155), spacing: 10)], spacing: 10) {
                            ForEach(appState.themeManager.availableThemes) { theme in
                                let selected = appState.uiPreferences.themeId == theme.id
                                Button {
                                    var updated = appState.uiPreferences
                                    updated.themeId = theme.id
                                    Task { await appState.savePreferences(updated) }
                                } label: {
                                    HStack(spacing: 9) {
                                        ZStack {
                                            Circle().fill(Color(vesselHex: theme.colors.bgBase)).frame(width: 22, height: 22)
                                            Circle().fill(Color(vesselHex: theme.colors.accent)).frame(width: 11, height: 11)
                                        }
                                        Text(theme.name)
                                            .font(.caption.weight(.semibold))
                                            .foregroundStyle(Color(vesselHex: theme.colors.textPrimary))
                                            .lineLimit(1)
                                        Spacer()
                                        if selected {
                                            Image(systemName: "checkmark.circle.fill")
                                                .foregroundStyle(Color(vesselHex: theme.colors.accent))
                                        }
                                    }
                                    .padding(10)
                                    .background(Color(vesselHex: theme.colors.bgSurface), in: RoundedRectangle(cornerRadius: 11, style: .continuous))
                                    .overlay(
                                        RoundedRectangle(cornerRadius: 11, style: .continuous)
                                            .strokeBorder(
                                                selected ? Color(vesselHex: theme.colors.accent) : Color(vesselHex: theme.colors.border),
                                                lineWidth: selected ? 2 : 1
                                            )
                                    )
                                }
                                .buttonStyle(.plain)
                            }
                        }

                        VesselGlassButton(
                            title: i18n.t("settings.import_theme", fallback: "Import .theme.vessel"),
                            systemImage: "doc.badge.plus",
                            palette: palette
                        ) {
                            showThemeImporter = true
                        }
                    }
                }

                VesselSectionCard(
                    title: i18n.t("settings.language", fallback: "Language & Localization"),
                    subtitle: i18n.t("settings.locale_desc", fallback: "Choose interface language & card geometry"),
                    icon: "globe",
                    palette: palette
                ) {
                    VStack(spacing: 14) {
                        HStack {
                            Text(i18n.t("settings.locale_label", fallback: "Language"))
                                .font(.subheadline.weight(.medium))
                                .foregroundStyle(palette.textPrimary)
                            Spacer()
                            Picker("", selection: prefsBinding.language) {
                                ForEach(VesselI18n.supportedLanguages, id: \.code) { lang in
                                    Text(lang.name).tag(lang.code)
                                }
                            }
                            .labelsHidden()
                            .frame(width: 190)
                        }

                        Divider().overlay(palette.border.opacity(0.4))

                        HStack {
                            VStack(alignment: .leading, spacing: 2) {
                                Text(i18n.t("settings.corner_style", fallback: "Corner Style"))
                                    .font(.subheadline.weight(.medium))
                                    .foregroundStyle(palette.textPrimary)
                                Text(i18n.t("settings.corner_desc", fallback: "Poster and card roundness"))
                                    .font(.caption)
                                    .foregroundStyle(palette.textMuted)
                            }
                            Spacer()
                            Picker("", selection: prefsBinding.cornerStyle) {
                                Text(i18n.t("settings.corner_sharp", fallback: "Sharp")).tag("sharp")
                                Text(i18n.t("settings.corner_rounded", fallback: "Rounded")).tag("rounded")
                                Text(i18n.t("settings.corner_pill", fallback: "Pill")).tag("pill")
                            }
                            .pickerStyle(.segmented)
                            .frame(width: 240)
                        }
                    }
                }

                VesselSectionCard(
                    title: i18n.t("settings.ui_customization", fallback: "Modular UI Preferences"),
                    subtitle: i18n.t("settings.card_aspect_ratio_desc", fallback: "Hero banner, card size, aspect ratio & badges"),
                    icon: "square.grid.2x2.fill",
                    palette: palette
                ) {
                    VStack(spacing: 12) {
                        HStack {
                            Text(i18n.t("settings.hero_banner", fallback: "Hero Banner"))
                                .font(.subheadline.weight(.medium))
                                .foregroundStyle(palette.textPrimary)
                            Spacer()
                            Picker("", selection: prefsBinding.heroBannerMode) {
                                Text(i18n.t("settings.hero_full", fallback: "Full")).tag("full")
                                Text(i18n.t("settings.hero_compact", fallback: "Compact")).tag("compact")
                                Text(i18n.t("settings.hero_hidden", fallback: "Hidden")).tag("hidden")
                            }
                            .pickerStyle(.segmented)
                            .frame(width: 240)
                        }

                        Divider().overlay(palette.border.opacity(0.35))

                        HStack {
                            Text(i18n.t("settings.card_size", fallback: "Card Size"))
                                .font(.subheadline.weight(.medium))
                                .foregroundStyle(palette.textPrimary)
                            Spacer()
                            Picker("", selection: prefsBinding.cardSize) {
                                Text(i18n.t("settings.density_compact", fallback: "Compact")).tag("compact")
                                Text(i18n.t("settings.density_comfortable", fallback: "Comfortable")).tag("medium")
                                Text(i18n.t("settings.density_spacious", fallback: "Spacious")).tag("large")
                            }
                            .pickerStyle(.segmented)
                            .frame(width: 260)
                        }

                        Divider().overlay(palette.border.opacity(0.35))

                        HStack {
                            Text(i18n.t("settings.card_aspect_ratio", fallback: "Card Aspect Ratio"))
                                .font(.subheadline.weight(.medium))
                                .foregroundStyle(palette.textPrimary)
                            Spacer()
                            Picker("", selection: prefsBinding.cardAspectRatio) {
                                Text(i18n.t("settings.ratio_2x3", fallback: "Poster (2:3)")).tag("poster_2x3")
                                Text(i18n.t("settings.ratio_3x4", fallback: "Portrait (3:4)")).tag("portrait_3x4")
                                Text(i18n.t("settings.ratio_16x9", fallback: "Wide (16:9)")).tag("wide_16x9")
                                Text(i18n.t("settings.ratio_1x1", fallback: "Square (1:1)")).tag("square")
                            }
                            .labelsHidden()
                            .frame(width: 190)
                        }

                        Divider().overlay(palette.border.opacity(0.35))

                        VesselToggleRow(
                            title: i18n.t("settings.show_rating_chip", fallback: "Show Rating Badge"),
                            isOn: prefsBinding.showRatingChip,
                            palette: palette
                        )
                        VesselToggleRow(
                            title: i18n.t("settings.spoiler_free", fallback: "Spoiler-Free Episode Summaries"),
                            isOn: prefsBinding.spoilerFreeEpisodes,
                            palette: palette
                        )

                        Divider().overlay(palette.border.opacity(0.35))

                        HStack {
                            Text(i18n.t("settings.nav_position", fallback: "Menü Çubuğu Konumu"))
                                .font(.subheadline.weight(.medium))
                                .foregroundStyle(palette.textPrimary)
                            Spacer()
                            Picker("", selection: prefsBinding.navPosition) {
                                Text(i18n.t("settings.pos_left", fallback: "Sol")).tag("left")
                                Text(i18n.t("settings.pos_right", fallback: "Sağ")).tag("right")
                            }
                            .pickerStyle(.segmented)
                            .frame(width: 180)
                        }

                        VesselToggleRow(
                            title: i18n.t("settings.layout_compact", fallback: "Sadece Simge Çubuğu"),
                            isOn: prefsBinding.sidebarCompact,
                            palette: palette
                        )

                        Divider().overlay(palette.border.opacity(0.35))

                        HStack {
                            Text(i18n.t("settings.density", fallback: "Arayüz Yoğunluğu"))
                                .font(.subheadline.weight(.medium))
                                .foregroundStyle(palette.textPrimary)
                            Spacer()
                            Picker("", selection: prefsBinding.density) {
                                Text(i18n.t("settings.density_compact", fallback: "Sıkı")).tag("compact")
                                Text(i18n.t("settings.density_comfortable", fallback: "Rahat")).tag("comfortable")
                                Text(i18n.t("settings.density_spacious", fallback: "Geniş")).tag("spacious")
                            }
                            .pickerStyle(.segmented)
                            .frame(width: 240)
                        }

                        HStack {
                            Text(i18n.t("settings.startup_tab", fallback: "Başlangıç Sekmesi"))
                                .font(.subheadline.weight(.medium))
                                .foregroundStyle(palette.textPrimary)
                            Spacer()
                            Picker("", selection: prefsBinding.startupTab) {
                                Text(i18n.t("nav.home", fallback: "Ana Sayfa")).tag("home")
                                Text(i18n.t("nav.live_tv", fallback: "Canlı TV")).tag("live_tv")
                                Text(i18n.t("nav.search", fallback: "Ara")).tag("search")
                                Text(i18n.t("nav.library", fallback: "Kütüphane")).tag("library")
                            }
                            .labelsHidden()
                            .frame(width: 190)
                        }

                        HStack {
                            Text(i18n.t("settings.episode_layout", fallback: "Bölüm Listesi Görünümü"))
                                .font(.subheadline.weight(.medium))
                                .foregroundStyle(palette.textPrimary)
                            Spacer()
                            Picker("", selection: prefsBinding.episodeLayout) {
                                Text(i18n.t("details.layout_detailed", fallback: "Detaylı")).tag("detailed")
                                Text(i18n.t("details.layout_compact", fallback: "Kompakt")).tag("compact")
                                Text(i18n.t("details.layout_grid", fallback: "Izgara")).tag("grid")
                            }
                            .pickerStyle(.segmented)
                            .frame(width: 240)
                        }

                        HStack {
                            VesselGlassButton(title: i18n.t("settings.reset_ui", fallback: "Varsayılanlara Sıfırla"), systemImage: "arrow.counterclockwise", palette: palette) {
                                Task { await appState.savePreferences(UiPreferences()) }
                            }
                            Spacer()
                        }
                    }
                }

                VesselSectionCard(
                    title: i18n.t("home.continue_watching", fallback: "Continue Watching"),
                    subtitle: i18n.t("settings.card_size", fallback: "Card Size & Badges"),
                    icon: "rectangle.stack.fill",
                    palette: palette
                ) {
                    VStack(spacing: 12) {
                        UiPreviewSkeleton(
                            palette: appState.themeManager.palette,
                            cwStyle: appState.uiPreferences.continueWatching,
                            cornerStyle: appState.uiPreferences.cornerStyle
                        )

                        Divider().overlay(palette.border.opacity(0.35))

                        HStack {
                            Text(i18n.t("settings.card_size", fallback: "Card Size"))
                                .font(.subheadline.weight(.medium))
                                .foregroundStyle(palette.textPrimary)
                            Spacer()
                            Picker("", selection: prefsBinding.continueWatching.cardSize) {
                                Text(i18n.t("settings.density_compact", fallback: "Compact")).tag("compact")
                                Text(i18n.t("settings.density_comfortable", fallback: "Comfortable")).tag("medium")
                                Text(i18n.t("settings.density_spacious", fallback: "Spacious")).tag("large")
                            }
                            .pickerStyle(.segmented)
                            .frame(width: 260)
                        }

                        Divider().overlay(palette.border.opacity(0.35))
                        VesselToggleRow(title: i18n.t("home.cw_progress", fallback: "Progress Bar"), isOn: prefsBinding.continueWatching.showProgressBar, palette: palette)
                        VesselToggleRow(title: "%", isOn: prefsBinding.continueWatching.showPercentageBadge, palette: palette)
                        VesselToggleRow(title: i18n.t("home.cw_episode", fallback: "Episode Badge"), isOn: prefsBinding.continueWatching.showEpisodeLabel, palette: palette)
                        VesselToggleRow(title: i18n.t("home.cw_duration_min", fallback: "Remaining Time"), isOn: prefsBinding.continueWatching.showTimeRemaining, palette: palette)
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
        .fileImporter(
            isPresented: $showThemeImporter,
            allowedContentTypes: [.json, .data],
            allowsMultipleSelection: false
        ) { result in
            if case .success(let urls) = result, let url = urls.first {
                let accessed = url.startAccessingSecurityScopedResource()
                defer { if accessed { url.stopAccessingSecurityScopedResource() } }
                if let raw = try? String(contentsOf: url, encoding: .utf8) {
                    Task {
                        do {
                            let imported = try await appState.bridge.importTheme(json: raw)
                            appState.themeManager.mergeRemoteThemes([imported])
                            var updated = appState.uiPreferences
                            updated.themeId = imported.id
                            await appState.savePreferences(updated)
                            appState.showToast(i18n.t("settings.theme_imported", fallback: "Theme imported", args: ["name": imported.name]))
                        } catch {
                            appState.handleError(error)
                        }
                    }
                }
            }
        }
    }
}
