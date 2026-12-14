import SwiftUI

struct SubtitleSettingsView: View {
    @EnvironmentObject private var appState: VesselAppState
    @Environment(\.dismiss) private var dismiss
    let palette: VesselPalette
    let i18n: VesselI18n

    @State private var prefs: UiPreferences = UiPreferences()

    private let presetColors: [(name: String, hex: String)] = [
        ("Beyaz", "#ffffff"),
        ("Sarı", "#f9e2af"),
        ("Buz Mavisi", "#89b4fa"),
        ("Yeşil", "#a6e3a1"),
        ("Lavanta", "#cba6f7"),
    ]

    var body: some View {
        ScrollView(.vertical, showsIndicators: false) {
            VStack(alignment: .leading, spacing: 20) {
                VesselPageHeader(
                    title: i18n.t("settings.subtitles_title", fallback: "Altyazı Özelleştirme"),
                    showBack: true,
                    palette: palette,
                    onBack: { dismiss() }
                )

                // Live Subtitle Preview Box
                VesselSectionCard(
                    title: i18n.t("settings.tab_subtitles", fallback: "Altyazılar"),
                    icon: "captions.bubble.fill",
                    palette: palette
                ) {
                    ZStack {
                        LinearGradient(
                            colors: [Color(vesselHex: "#0f172a"), Color(vesselHex: "#1e1b4b"), Color(vesselHex: "#090a10")],
                            startPoint: .topLeading,
                            endPoint: .bottomTrailing
                        )
                        .frame(height: 170)
                        .clipShape(RoundedRectangle(cornerRadius: 14, style: .continuous))

                        VStack {
                            if prefs.dualSubtitles.enabled && prefs.dualSubtitles.secondaryPosition == "top" {
                                previewCue("We sail beyond the horizon tonight.", isSecondary: true)
                                    .padding(.top, 14)
                            }
                            Spacer()
                            VStack(spacing: 5) {
                                if prefs.dualSubtitles.enabled && prefs.dualSubtitles.secondaryPosition != "top" {
                                    previewCue("We sail beyond the horizon tonight.", isSecondary: true)
                                }
                                previewCue("Bu gece ufkun ötesine yelken açıyoruz.", isSecondary: false)
                            }
                            .padding(.bottom, max(8, min(64, prefs.subtitleStyle.bottomOffsetPx * 0.45)))
                        }
                        .frame(height: 170)
                    }
                }

                // Primary Subtitle Styling
                VesselSectionCard(
                    title: i18n.t("settings.subtitles_title", fallback: "Altyazı Stili"),
                    icon: "textformat.size",
                    palette: palette
                ) {
                    VStack(spacing: 14) {
                        HStack {
                            Text("Yazı Boyutu (\(Int(prefs.subtitleStyle.fontSizePx)) pt)")
                                .font(.subheadline.weight(.medium))
                                .foregroundStyle(palette.textPrimary)
                            Spacer()
                            Slider(value: $prefs.subtitleStyle.fontSizePx, in: 14...44, step: 1)
                                .tint(palette.accent)
                                .frame(width: 220)
                        }

                        Divider().overlay(palette.border.opacity(0.35))

                        HStack {
                            Text("Yazı Tipi")
                                .font(.subheadline.weight(.medium))
                                .foregroundStyle(palette.textPrimary)
                            Spacer()
                            Picker("", selection: $prefs.subtitleStyle.fontFamily) {
                                Text("Sistem").tag("system")
                                Text("Serif").tag("serif")
                                Text("Monospace").tag("monospace")
                                Text("Yuvarlak").tag("rounded")
                            }
                            .pickerStyle(.segmented)
                            .frame(width: 280)
                        }

                        Divider().overlay(palette.border.opacity(0.35))

                        HStack {
                            Text("Metin Rengi")
                                .font(.subheadline.weight(.medium))
                                .foregroundStyle(palette.textPrimary)
                            Spacer()
                            HStack(spacing: 8) {
                                ForEach(presetColors, id: \.hex) { c in
                                    Button {
                                        prefs.subtitleStyle.textColor = c.hex
                                    } label: {
                                        Circle()
                                            .fill(Color(vesselHex: c.hex))
                                            .frame(width: 24, height: 24)
                                            .overlay(
                                                Circle().strokeBorder(
                                                    prefs.subtitleStyle.textColor == c.hex ? palette.accent : Color.white.opacity(0.25),
                                                    lineWidth: prefs.subtitleStyle.textColor == c.hex ? 2.5 : 1
                                                )
                                            )
                                    }
                                    .buttonStyle(.plain)
                                }
                            }
                        }

                        Divider().overlay(palette.border.opacity(0.35))

                        HStack {
                            Text("Arka Plan Opaklığı (%\(Int(prefs.subtitleStyle.backgroundOpacity)))")
                                .font(.subheadline.weight(.medium))
                                .foregroundStyle(palette.textPrimary)
                            Spacer()
                            Slider(value: $prefs.subtitleStyle.backgroundOpacity, in: 0...100, step: 5)
                                .tint(palette.accent)
                                .frame(width: 220)
                        }

                        Divider().overlay(palette.border.opacity(0.35))

                        HStack {
                            Text("Alt Boşluk (\(Int(prefs.subtitleStyle.bottomOffsetPx)) px)")
                                .font(.subheadline.weight(.medium))
                                .foregroundStyle(palette.textPrimary)
                            Spacer()
                            Slider(value: $prefs.subtitleStyle.bottomOffsetPx, in: 12...120, step: 4)
                                .tint(palette.accent)
                                .frame(width: 220)
                        }

                        Divider().overlay(palette.border.opacity(0.35))

                        HStack {
                            Text("Kenarlık / Gölge Stili")
                                .font(.subheadline.weight(.medium))
                                .foregroundStyle(palette.textPrimary)
                            Spacer()
                            Picker("", selection: $prefs.subtitleStyle.outlineStyle) {
                                Text("Dış Hat").tag("outline")
                                Text("Gölge").tag("shadow")
                                Text("Kutu").tag("box")
                                Text("Yok").tag("none")
                            }
                            .pickerStyle(.segmented)
                            .frame(width: 260)
                        }

                        Divider().overlay(palette.border.opacity(0.35))

                        VesselToggleRow(title: "Kalın Yazı Tipi (Bold)", isOn: $prefs.subtitleStyle.bold, palette: palette)
                    }
                }

                // Dual Subtitles
                VesselSectionCard(
                    title: "Çift Altyazı (Dual Subtitles)",
                    icon: "rectangle.split.1x2.fill",
                    palette: palette
                ) {
                    VStack(spacing: 12) {
                        VesselToggleRow(
                            title: "İkincil Altyazıyı Varsayılan Olarak Aç",
                            isOn: $prefs.dualSubtitles.enabled,
                            palette: palette
                        )
                        Divider().overlay(palette.border.opacity(0.35))
                        HStack {
                            Text("İkincil Altyazı Konumu")
                                .font(.subheadline.weight(.medium))
                                .foregroundStyle(palette.textPrimary)
                            Spacer()
                            Picker("", selection: $prefs.dualSubtitles.secondaryPosition) {
                                Text(i18n.t("settings.pos_top", fallback: "Üst")).tag("top")
                                Text(i18n.t("settings.pos_bottom", fallback: "Alt")).tag("bottom_stacked")
                            }
                            .pickerStyle(.segmented)
                            .frame(width: 200)
                        }
                        HStack {
                            Text("İkincil Opaklık (%\(Int(prefs.dualSubtitles.secondaryOpacity * 100)))")
                                .font(.subheadline.weight(.medium))
                                .foregroundStyle(palette.textPrimary)
                            Spacer()
                            Slider(value: $prefs.dualSubtitles.secondaryOpacity, in: 0.4...1.0, step: 0.05)
                                .tint(palette.accent)
                                .frame(width: 220)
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
        .navigationBarBackButtonHidden(true)
        .onAppear { prefs = appState.uiPreferences }
        .onChange(of: prefs) { _, updated in
            Task { await appState.savePreferences(updated) }
        }
    }

    private func previewCue(_ text: String, isSecondary: Bool) -> some View {
        let size = CGFloat(prefs.subtitleStyle.fontSizePx * (isSecondary ? 0.85 : 1.0))
        let design: Font.Design = {
            switch prefs.subtitleStyle.fontFamily {
            case "serif": return .serif
            case "monospace": return .monospaced
            case "rounded": return .rounded
            default: return .default
            }
        }()
        let bgAlpha = prefs.subtitleStyle.outlineStyle == "none" ? 0 : (prefs.subtitleStyle.backgroundOpacity / 100.0)
        return Text(text)
            .font(.system(size: size, weight: prefs.subtitleStyle.bold ? .bold : .regular, design: design))
            .foregroundStyle(Color(vesselHex: prefs.subtitleStyle.textColor).opacity(isSecondary ? prefs.dualSubtitles.secondaryOpacity : 1.0))
            .padding(.horizontal, 12)
            .padding(.vertical, 5)
            .background(Color.black.opacity(bgAlpha), in: RoundedRectangle(cornerRadius: 7, style: .continuous))
            .shadow(color: prefs.subtitleStyle.outlineStyle == "shadow" || prefs.subtitleStyle.outlineStyle == "outline" ? .black : .clear, radius: 3, y: 1)
    }
}
