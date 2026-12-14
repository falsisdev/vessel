import SwiftUI

struct PlaybackSettingsView: View {
    @EnvironmentObject private var appState: VesselAppState
    @Environment(\.dismiss) private var dismiss
    let palette: VesselPalette
    let i18n: VesselI18n

    @State private var prefs: UiPreferences = UiPreferences()
    @State private var alwaysProxy: Bool = false
    @State private var metadataEnabled: Bool = true
    @State private var tmdbApiKey: String = ""

    var body: some View {
        ScrollView(.vertical, showsIndicators: false) {
            VStack(alignment: .leading, spacing: 20) {
                VesselPageHeader(
                    title: i18n.t("settings.playback_privacy", fallback: "Playback & Privacy"),
                    showBack: true,
                    palette: palette,
                    onBack: { dismiss() }
                )

                VesselSectionCard(
                    title: "AVPlayer / MPVKit",
                    subtitle: i18n.t("settings.player_engine_desc_apple", fallback: "Auto uses AVPlayer and falls back to MPVKit for MKV/ASS streams"),
                    icon: "play.tv.fill",
                    palette: palette
                ) {
                    VStack(spacing: 12) {
                        HStack {
                            Text(i18n.t("settings.play_click", fallback: "Play Click Behavior"))
                                .font(.subheadline.weight(.medium))
                                .foregroundStyle(palette.textPrimary)
                            Spacer()
                            Picker("", selection: $prefs.playClickBehavior) {
                                Text(i18n.t("settings.play_ask_short", fallback: "Ask Source")).tag("ask")
                                Text(i18n.t("settings.play_quick_short", fallback: "Quick Play")).tag("quick")
                            }
                            .pickerStyle(.segmented)
                            .fixedSize()
                        }

                        Divider().overlay(palette.border.opacity(0.35))

                        HStack {
                            Text(i18n.t("player.ui_style", fallback: "Player Interface"))
                                .font(.subheadline.weight(.medium))
                                .foregroundStyle(palette.textPrimary)
                            Spacer()
                            Picker("", selection: $prefs.playerUiStyle) {
                                Text(i18n.t("player.ui_custom", fallback: "Custom HUD")).tag("custom")
                                Text(i18n.t("player.ui_system", fallback: "System Player")).tag("system")
                            }
                            .pickerStyle(.segmented)
                            .fixedSize()
                        }

                        Divider().overlay(palette.border.opacity(0.35))

                        HStack {
                            Text(i18n.t("settings.player_engine_label", fallback: "Playback Engine"))
                                .font(.subheadline.weight(.medium))
                                .foregroundStyle(palette.textPrimary)
                            Spacer()
                            Picker("", selection: $prefs.playerEngine) {
                                Text("Auto").tag("auto")
                                Text("AVPlayer").tag("avplayer")
                                Text("MPVKit").tag("mpvkit")
                            }
                            .pickerStyle(.segmented)
                            .fixedSize()
                        }

                        Divider().overlay(palette.border.opacity(0.35))

                        HStack {
                            Text("\(i18n.t("settings.auto_next_episode", fallback: "Auto-Next Episode")) (\(prefs.autoNextDelaySecs) \(i18n.t("common.seconds_short", fallback: "s")))")
                                .font(.subheadline.weight(.medium))
                                .foregroundStyle(palette.textPrimary)
                            Spacer()
                            Stepper("", value: $prefs.autoNextDelaySecs, in: 0...30, step: 5)
                                .labelsHidden()
                        }

                        HStack {
                            Text("\(i18n.t("settings.watched_threshold", fallback: "Watched Threshold")) (%\(prefs.watchedThresholdPercent))")
                                .font(.subheadline.weight(.medium))
                                .foregroundStyle(palette.textPrimary)
                            Spacer()
                            Stepper("", value: $prefs.watchedThresholdPercent, in: 70...95, step: 5)
                                .labelsHidden()
                        }
                    }
                    .onChange(of: prefs) { _, updated in
                        Task { await appState.savePreferences(updated) }
                    }
                }

                VesselSectionCard(
                    title: i18n.t("settings.subtitles_title", fallback: "Subtitle Customization"),
                    icon: "captions.bubble.fill",
                    palette: palette
                ) {
                    VStack(spacing: 12) {
                        VesselToggleRow(
                            title: i18n.t("settings.tab_subtitles", fallback: "Dual Subtitles"),
                            isOn: $prefs.dualSubtitles.enabled,
                            palette: palette
                        )
                        Divider().overlay(palette.border.opacity(0.35))
                        HStack {
                            Text(i18n.t("settings.pos_top", fallback: "Position"))
                                .font(.subheadline.weight(.medium))
                                .foregroundStyle(palette.textPrimary)
                            Spacer()
                            Picker("", selection: $prefs.dualSubtitles.secondaryPosition) {
                                Text(i18n.t("settings.pos_top", fallback: "Top")).tag("top")
                                Text(i18n.t("settings.pos_bottom", fallback: "Bottom")).tag("bottom_stacked")
                            }
                            .pickerStyle(.segmented)
                            .frame(width: 220)
                        }
                        HStack(spacing: 16) {
                            Text("\(i18n.t("settings.ui_scale", fallback: "Scale")) (\(String(format: "%.1fx", prefs.dualSubtitles.fontScale)))")
                                .font(.subheadline.weight(.medium))
                                .foregroundStyle(palette.textPrimary)
                            Spacer()
                            Slider(value: $prefs.dualSubtitles.fontScale, in: 0.7...1.6, step: 0.1)
                                .tint(palette.accent)
                                .frame(width: 220)
                        }
                    }
                    .onChange(of: prefs.dualSubtitles) { _, _ in
                        Task { await appState.savePreferences(prefs) }
                    }
                }

                VesselSectionCard(
                    title: i18n.t("settings.touchpad_title", fallback: "Touchpad & Right-Click Gestures"),
                    subtitle: i18n.t("settings.touchpad_subtitle", fallback: "Customize 2, 3, and 4-finger trackpad gestures, pinch, and context menus"),
                    icon: "hand.draw.fill",
                    palette: palette
                ) {
                    VStack(spacing: 12) {
                        VesselToggleRow(
                            title: i18n.t("settings.natural_scroll", fallback: "Natural Scroll Direction"),
                            subtitle: i18n.t("settings.natural_scroll_desc", fallback: "Match macOS natural scroll direction for seek and volume"),
                            isOn: $prefs.touchpad.naturalScroll,
                            palette: palette
                        )
                        VesselToggleRow(
                            title: i18n.t("settings.right_click_menus", fallback: "Right-Click Context Menus"),
                            subtitle: i18n.t("settings.right_click_menus_desc", fallback: "Enable quick actions on cards, episodes, and player"),
                            isOn: $prefs.touchpad.rightClickContextMenus,
                            palette: palette
                        )
                        HStack(spacing: 14) {
                            Text("\(i18n.t("settings.touchpad_sensitivity", fallback: "Scroll Sensitivity")) (\(String(format: "%.1fx", prefs.touchpad.scrollSensitivity)))")
                                .font(.subheadline.weight(.medium))
                                .foregroundStyle(palette.textPrimary)
                            Spacer()
                            Slider(value: $prefs.touchpad.scrollSensitivity, in: 0.5...2.0, step: 0.1)
                                .tint(palette.accent)
                                .frame(width: 220)
                        }

                        Divider().overlay(palette.border.opacity(0.35))

                        gesturePickerRow(title: i18n.t("touchpad.two_h", fallback: "2-Finger Horizontal Swipe"), selection: $prefs.touchpad.twoFingerHorizontal, options: [
                            ("seek", i18n.t("touchpad.act_seek", fallback: "Seek Timeline")),
                            ("volume", i18n.t("touchpad.act_volume", fallback: "Volume")),
                            ("none", i18n.t("touchpad.act_none", fallback: "Disabled")),
                        ])
                        gesturePickerRow(title: i18n.t("touchpad.two_v", fallback: "2-Finger Vertical Swipe"), selection: $prefs.touchpad.twoFingerVertical, options: [
                            ("volume", i18n.t("touchpad.act_volume", fallback: "Volume")),
                            ("seek", i18n.t("touchpad.act_seek", fallback: "Seek Timeline")),
                            ("none", i18n.t("touchpad.act_none", fallback: "Disabled")),
                        ])
                        gesturePickerRow(title: i18n.t("touchpad.three_tap", fallback: "3-Finger Tap"), selection: $prefs.touchpad.threeFingerTap, options: [
                            ("play_pause", i18n.t("touchpad.act_play_pause", fallback: "Play / Pause")),
                            ("mute", i18n.t("touchpad.act_mute", fallback: "Mute / Unmute")),
                            ("toggle_fullscreen", i18n.t("touchpad.act_fullscreen", fallback: "Toggle Full Screen")),
                            ("mini_player", i18n.t("touchpad.act_mini_player", fallback: "Mini Player")),
                            ("aspect_ratio", i18n.t("touchpad.act_aspect_ratio", fallback: "Cycle Aspect Ratio")),
                            ("back", i18n.t("touchpad.act_back", fallback: "Navigate Back")),
                            ("none", i18n.t("touchpad.act_none", fallback: "Disabled")),
                        ])
                        gesturePickerRow(title: i18n.t("touchpad.three_left", fallback: "3-Finger Swipe Left"), selection: $prefs.touchpad.threeFingerSwipeLeft, options: [
                            ("back", i18n.t("touchpad.act_back", fallback: "Navigate Back")),
                            ("next_episode", i18n.t("touchpad.act_next_ep", fallback: "Next Episode")),
                            ("seek_back", i18n.t("touchpad.act_seek_back", fallback: "Seek -10s")),
                            ("none", i18n.t("touchpad.act_none", fallback: "Disabled")),
                        ])
                        gesturePickerRow(title: i18n.t("touchpad.three_right", fallback: "3-Finger Swipe Right"), selection: $prefs.touchpad.threeFingerSwipeRight, options: [
                            ("forward", i18n.t("touchpad.act_forward", fallback: "Forward")),
                            ("prev_episode", i18n.t("touchpad.act_prev_ep", fallback: "Previous Episode")),
                            ("seek_forward", i18n.t("touchpad.act_seek_forward", fallback: "Seek +10s")),
                            ("none", i18n.t("touchpad.act_none", fallback: "Disabled")),
                        ])
                        gesturePickerRow(title: i18n.t("touchpad.three_up", fallback: "3-Finger Swipe Up"), selection: $prefs.touchpad.threeFingerSwipeUp, options: [
                            ("fullscreen", i18n.t("touchpad.act_fullscreen", fallback: "Toggle Full Screen")),
                            ("mini_player", i18n.t("touchpad.act_mini_player", fallback: "Mini Player")),
                            ("volume_up", i18n.t("touchpad.act_vol_up", fallback: "Volume Up")),
                            ("none", i18n.t("touchpad.act_none", fallback: "Disabled")),
                        ])
                        gesturePickerRow(title: i18n.t("touchpad.three_down", fallback: "3-Finger Swipe Down"), selection: $prefs.touchpad.threeFingerSwipeDown, options: [
                            ("mini_player", i18n.t("touchpad.act_mini_player", fallback: "Mini Player")),
                            ("exit_fullscreen", i18n.t("touchpad.act_exit_fullscreen", fallback: "Exit Full Screen")),
                            ("volume_down", i18n.t("touchpad.act_vol_down", fallback: "Volume Down")),
                            ("none", i18n.t("touchpad.act_none", fallback: "Disabled")),
                        ])
                        gesturePickerRow(title: i18n.t("touchpad.four_tap", fallback: "4-Finger Tap"), selection: $prefs.touchpad.fourFingerTap, options: [
                            ("toggle_fullscreen", i18n.t("touchpad.act_fullscreen", fallback: "Toggle Full Screen")),
                            ("play_pause", i18n.t("touchpad.act_play_pause", fallback: "Play / Pause")),
                            ("mute", i18n.t("touchpad.act_mute", fallback: "Mute / Unmute")),
                            ("search", i18n.t("touchpad.act_search", fallback: "Open Search")),
                            ("mini_player", i18n.t("touchpad.act_mini_player", fallback: "Mini Player")),
                            ("none", i18n.t("touchpad.act_none", fallback: "Disabled")),
                        ])
                        gesturePickerRow(title: i18n.t("touchpad.four_h", fallback: "4-Finger Horizontal Swipe"), selection: $prefs.touchpad.fourFingerSwipeHorizontal, options: [
                            ("switch_tab", i18n.t("touchpad.act_switch_tab", fallback: "Switch Sidebar Tab")),
                            ("next_prev_episode", i18n.t("touchpad.act_next_prev_ep", fallback: "Prev / Next Episode")),
                            ("none", i18n.t("touchpad.act_none", fallback: "Disabled")),
                        ])
                        gesturePickerRow(title: i18n.t("touchpad.pinch", fallback: "Pinch / Zoom Gesture"), selection: $prefs.touchpad.pinchGesture, options: [
                            ("aspect_ratio", i18n.t("touchpad.act_aspect_ratio", fallback: "Cycle Aspect Ratio")),
                            ("fullscreen", i18n.t("touchpad.act_fullscreen", fallback: "Toggle Full Screen")),
                            ("none", i18n.t("touchpad.act_none", fallback: "Disabled")),
                        ])
                    }
                    .onChange(of: prefs.touchpad) { _, _ in
                        prefs.naturalTouchpadScroll = prefs.touchpad.naturalScroll
                        Task { await appState.savePreferences(prefs) }
                    }
                }

                VesselSectionCard(
                    title: i18n.t("settings.proxy_label", fallback: "Proxy & Metadata"),
                    icon: "network",
                    palette: palette
                ) {
                    VStack(spacing: 12) {
                        VesselToggleRow(
                            title: i18n.t("settings.always_proxy", fallback: "Always Route Streams Through Proxy"),
                            isOn: $alwaysProxy,
                            palette: palette
                        )
                        .onChange(of: alwaysProxy) { _, val in
                            Task { try? await appState.bridge.setAlwaysProxy(val) }
                        }

                        Divider().overlay(palette.border.opacity(0.35))

                        VesselToggleRow(
                            title: i18n.t("settings.metadata_enabled", fallback: "Background Metadata Enrichment"),
                            subtitle: i18n.t("settings.metadata_desc", fallback: "TMDB / AniList / Cinemeta"),
                            isOn: $metadataEnabled,
                            palette: palette
                        )
                        .onChange(of: metadataEnabled) { _, val in
                            Task { try? await appState.bridge.setMetadataEnabled(val) }
                        }

                        Divider().overlay(palette.border.opacity(0.35))

                        HStack(spacing: 10) {
                            VesselTextField(
                                placeholder: i18n.t("settings.tmdb_key", fallback: "Optional TMDB API Key"),
                                text: $tmdbApiKey,
                                isSecure: true,
                                icon: "key.fill",
                                palette: palette
                            )
                            VesselPrimaryButton(title: i18n.t("settings.save_api_key", fallback: "Save"), palette: palette) {
                                Task {
                                    try? await appState.bridge.setTmdbApiKey(tmdbApiKey.isEmpty ? nil : tmdbApiKey)
                                    appState.showToast(i18n.t("settings.tmdb_saved", fallback: "Saved"))
                                }
                            }
                        }

                        HStack {
                            VesselGlassButton(title: i18n.t("settings.clear_cache", fallback: "Clear Cache"), systemImage: "trash", palette: palette) {
                                Task {
                                    await appState.bridge.clearRuntimeCaches()
                                    appState.showToast(i18n.t("settings.caches_cleared", fallback: "Caches cleared"))
                                }
                            }
                            Spacer()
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
        .onAppear {
            prefs = appState.uiPreferences
            alwaysProxy = appState.engineInfo.alwaysProxy
            metadataEnabled = appState.engineInfo.metadataEnabled
        }
    }

    private func gesturePickerRow(title: String, selection: Binding<String>, options: [(String, String)]) -> some View {
        HStack {
            Text(title)
                .font(.subheadline.weight(.medium))
                .foregroundStyle(palette.textPrimary)
            Spacer()
            Picker("", selection: selection) {
                ForEach(options, id: \.0) { opt in
                    Text(opt.1).tag(opt.0)
                }
            }
            .pickerStyle(.menu)
            .frame(width: 210, alignment: .trailing)
        }
    }
}
