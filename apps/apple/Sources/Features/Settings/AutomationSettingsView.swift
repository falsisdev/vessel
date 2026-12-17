import SwiftUI

struct AutomationSettingsView: View {
    @EnvironmentObject private var appState: VesselAppState
    let palette: VesselPalette
    let i18n: VesselI18n

    @State private var selectedTab: Int = 0 // 0 = Shortcuts, 1 = Player Profiles
    @State private var newRuleName: String = ""
    @State private var triggerType: String = "playback_start"
    @State private var conditionLogic: String = "all"
    @State private var draftConditions: [AppleAutomationCondition] = []
    @State private var draftActions: [AppleAutomationAction] = []

    @State private var newProfileName: String = ""
    @State private var profMediaType: String = "anime"
    @State private var profBrightness: Double = 50
    @State private var profUseBrightness: Bool = false
    @State private var profVolume: Double = 60
    @State private var profUseVolume: Bool = false
    @State private var profAudioLang: String = "ja"
    @State private var profSubLang: String = "tr"
    @State private var profSubSource: String = ""

    private let subtitleContainerSources = ["OpenSubtitles", "SubDL", "SubSource", "TurkceAltyazi", "YIFY", "Addic7ed", "TVSubtitles", "Kitsunekko"]

    private var subtitlesContainerEnabled: Bool {
        appState.plugins.contains { $0.id == "subtitles-container" && $0.enabled }
    }

    var body: some View {
        ScrollView(.vertical, showsIndicators: false) {
            VStack(alignment: .leading, spacing: 20) {
                VesselPageHeader(
                    title: i18n.t("shortcuts.title", fallback: "Shortcuts & Automation"),
                    subtitle: i18n.t("profiles.subtitle", fallback: "Session-scoped Player Profiles & custom automation rules"),
                    palette: palette
                )

                Picker("", selection: $selectedTab) {
                    Text(i18n.t("shortcuts.tab_rules", fallback: "Shortcuts")).tag(0)
                    Text(i18n.t("shortcuts.tab_profiles", fallback: "Player Profiles")).tag(1)
                }
                .pickerStyle(.segmented)

                if selectedTab == 0 {
                    shortcutsSection
                } else {
                    profilesSection
                }
            }
            .padding(20)
        }
        .background(palette.bgBase.ignoresSafeArea())
    }

    private var shortcutsSection: some View {
        VStack(alignment: .leading, spacing: 16) {
            VesselSectionCard(
                title: i18n.t("shortcuts.new_rule", fallback: "New Rule"),
                icon: "sparkles",
                palette: palette
            ) {
                VStack(alignment: .leading, spacing: 12) {
                    TextField(i18n.t("shortcuts.rule_name_placeholder", fallback: "Rule name"), text: $newRuleName)
                        .textFieldStyle(.roundedBorder)

                    HStack {
                        Text(i18n.t("shortcuts.when_trigger", fallback: "WHEN"))
                            .font(.caption.bold())
                            .foregroundStyle(palette.textMuted)
                        Spacer()
                        Picker("", selection: $triggerType) {
                            Text(i18n.t("shortcuts.trig_playback_start", fallback: "Playback Start")).tag("playback_start")
                            Text(i18n.t("shortcuts.trig_app_launch", fallback: "App Launch")).tag("app_launch")
                            Text(i18n.t("shortcuts.trig_playback_end", fallback: "Playback End")).tag("playback_end")
                            Text(i18n.t("shortcuts.trig_manual", fallback: "Manual")).tag("manual")
                        }
                    }

                    Divider()

                    HStack {
                        Text(i18n.t("shortcuts.if_conditions", fallback: "IF (Conditions)"))
                            .font(.caption.bold())
                            .foregroundStyle(palette.textMuted)
                        Spacer()
                        Menu(i18n.t("shortcuts.add_condition", fallback: "+ Add Condition")) {
                            Button(i18n.t("shortcuts.cond_media_type", fallback: "Media Type")) {
                                draftConditions.append(AppleAutomationCondition(type: "media_type_is", stringValue: "anime"))
                            }
                            Button(i18n.t("shortcuts.cond_subtitles_on", fallback: "Subtitles Enabled")) {
                                draftConditions.append(AppleAutomationCondition(type: "subtitles_enabled", boolValue: true))
                            }
                            Button(i18n.t("shortcuts.cond_content_lang", fallback: "Content Language")) {
                                draftConditions.append(AppleAutomationCondition(type: "content_language", stringValue: "ja"))
                            }
                            Button(i18n.t("shortcuts.cond_audio_lang", fallback: "Audio Language")) {
                                draftConditions.append(AppleAutomationCondition(type: "audio_language", stringValue: "ja"))
                            }
                            Button(i18n.t("shortcuts.cond_sub_lang", fallback: "Subtitle Language")) {
                                draftConditions.append(AppleAutomationCondition(type: "subtitle_language", stringValue: "tr"))
                            }
                            Button(i18n.t("shortcuts.cond_time", fallback: "Time Range")) {
                                draftConditions.append(AppleAutomationCondition(type: "time_range", intValue: 22, intEndValue: 7))
                            }
                        }
                    }

                    ForEach($draftConditions) { $cond in
                        HStack {
                            Text(cond.type).font(.caption.bold())
                            Spacer()
                            if cond.type == "media_type_is" {
                                Picker("", selection: $cond.stringValue) {
                                    Text("Movie").tag("movie")
                                    Text("Series").tag("series")
                                    Text("Anime").tag("anime")
                                    Text("Live").tag("live")
                                }
                            } else if cond.type == "subtitles_enabled" {
                                Toggle("", isOn: $cond.boolValue).labelsHidden()
                            } else if cond.type.hasSuffix("language") {
                                Picker("", selection: $cond.stringValue) {
                                    Text("TR").tag("tr")
                                    Text("EN").tag("en")
                                    Text("JA").tag("ja")
                                    Text("ORIG").tag("orig")
                                }
                            }
                            Button(role: .destructive) {
                                draftConditions.removeAll { $0.id == cond.id }
                            } label: {
                                Image(systemName: "xmark.circle.fill")
                            }
                            .buttonStyle(.plain)
                        }
                        .padding(8)
                        .background(palette.bgElevated, in: RoundedRectangle(cornerRadius: 8))
                    }

                    Divider()

                    HStack {
                        Text(i18n.t("shortcuts.then_actions", fallback: "THEN (Do These)"))
                            .font(.caption.bold())
                            .foregroundStyle(palette.textMuted)
                        Spacer()
                        Menu(i18n.t("shortcuts.add_action", fallback: "+ Add Action")) {
                            Button(i18n.t("shortcuts.act_brightness", fallback: "Set Brightness (-100%..100%)")) {
                                draftActions.append(AppleAutomationAction(type: "set_brightness", intValue: -40))
                            }
                            Button(i18n.t("shortcuts.act_volume", fallback: "Set Volume (0%..100%)")) {
                                draftActions.append(AppleAutomationAction(type: "set_volume", intValue: 50))
                            }
                            Button(i18n.t("shortcuts.act_speed", fallback: "Playback Speed")) {
                                draftActions.append(AppleAutomationAction(type: "set_playback_speed", floatValue: 1.25))
                            }
                            Button(i18n.t("shortcuts.act_subs_toggle", fallback: "Subtitles On/Off")) {
                                draftActions.append(AppleAutomationAction(type: "set_subtitles_enabled", boolValue: true))
                            }
                            Button(i18n.t("shortcuts.act_audio_lang", fallback: "Audio Language")) {
                                draftActions.append(AppleAutomationAction(type: "set_audio_language", stringValue: "ja"))
                            }
                            Button(i18n.t("shortcuts.act_sub_lang", fallback: "Subtitle Language")) {
                                draftActions.append(AppleAutomationAction(type: "set_subtitle_language", stringValue: "tr"))
                            }
                            if subtitlesContainerEnabled {
                                Button(i18n.t("shortcuts.act_sub_source", fallback: "Select Subtitle From Source")) {
                                    draftActions.append(AppleAutomationAction(type: "set_subtitle_source", stringValue: "OpenSubtitles"))
                                }
                            }
                        }
                    }

                    ForEach($draftActions) { $act in
                        VStack(alignment: .leading, spacing: 6) {
                            HStack {
                                Text(act.type).font(.caption.bold())
                                Spacer()
                                if act.type == "set_brightness" {
                                    Text("\(act.intValue)%").font(.caption).foregroundStyle(palette.accent)
                                } else if act.type == "set_volume" {
                                    Text("\(act.intValue)%").font(.caption).foregroundStyle(palette.accent)
                                }
                                Button(role: .destructive) {
                                    draftActions.removeAll { $0.id == act.id }
                                } label: {
                                    Image(systemName: "xmark.circle.fill")
                                }
                                .buttonStyle(.plain)
                            }
                            if act.type == "set_brightness" {
                                Slider(
                                    value: Binding(
                                        get: { Double(act.intValue) },
                                        set: { act.intValue = Int($0.rounded()) }
                                    ),
                                    in: -100...100
                                )
                            } else if act.type == "set_volume" {
                                Slider(
                                    value: Binding(
                                        get: { Double(act.intValue) },
                                        set: { act.intValue = Int($0.rounded()) }
                                    ),
                                    in: 0...100
                                )
                            } else if act.type == "set_subtitle_source" {
                                Picker(i18n.t("shortcuts.act_sub_source", fallback: "Subtitle Source"), selection: $act.stringValue) {
                                    ForEach(subtitleContainerSources, id: \.self) { src in
                                        Text(src).tag(src)
                                    }
                                }
                                .pickerStyle(.menu)
                            }
                        }
                        .padding(8)
                        .background(palette.bgElevated, in: RoundedRectangle(cornerRadius: 8))
                    }

                    Button {
                        let rule = AppleAutomationRule(
                            name: newRuleName.trimmingCharacters(in: .whitespaces).isEmpty ? "Shortcut" : newRuleName,
                            triggerType: triggerType,
                            conditionLogic: conditionLogic,
                            conditions: draftConditions,
                            actions: draftActions
                        )
                        appState.saveAutomationRules(appState.automationRules + [rule])
                        newRuleName = ""
                        draftConditions = []
                        draftActions = []
                    } label: {
                        Text(i18n.t("common.save", fallback: "Save"))
                            .frame(maxWidth: .infinity)
                    }
                    .buttonStyle(.borderedProminent)
                }
            }

            VesselSectionCard(
                title: "\(i18n.t("shortcuts.your_rules", fallback: "Your Rules")) (\(appState.automationRules.count))",
                icon: "bolt.fill",
                palette: palette
            ) {
                if appState.automationRules.isEmpty {
                    Text(i18n.t("shortcuts.empty_hint", fallback: "No rules yet."))
                        .font(.caption)
                        .foregroundStyle(palette.textMuted)
                } else {
                    VStack(spacing: 10) {
                        ForEach(appState.automationRules) { rule in
                            HStack {
                                VStack(alignment: .leading, spacing: 2) {
                                    Text(rule.name).font(.subheadline.bold())
                                    Text("\(rule.triggerType) · \(rule.conditions.count) IF · \(rule.actions.count) THEN")
                                        .font(.caption)
                                        .foregroundStyle(palette.textMuted)
                                }
                                Spacer()
                                Toggle("", isOn: Binding(
                                    get: { rule.enabled },
                                    set: { on in
                                        let next = appState.automationRules.map { r -> AppleAutomationRule in
                                            var copy = r
                                            if copy.id == rule.id { copy.enabled = on }
                                            return copy
                                        }
                                        appState.saveAutomationRules(next)
                                    }
                                ))
                                .labelsHidden()
                                Button(role: .destructive) {
                                    appState.saveAutomationRules(appState.automationRules.filter { $0.id != rule.id })
                                } label: {
                                    Image(systemName: "trash")
                                }
                                .buttonStyle(.plain)
                            }
                        }
                    }
                }
            }
        }
    }

    private var profilesSection: some View {
        VStack(alignment: .leading, spacing: 16) {
            VesselSectionCard(
                title: i18n.t("profiles.new", fallback: "New Player Profile"),
                icon: "slider.horizontal.3",
                palette: palette
            ) {
                VStack(alignment: .leading, spacing: 12) {
                    HStack(spacing: 8) {
                        Button("+ Anime") {
                            let p = ApplePlayerProfile(
                                name: i18n.t("profiles.preset_anime", fallback: "Anime Profile"),
                                conditions: [AppleAutomationCondition(type: "media_type_is", stringValue: "anime")],
                                settings: ApplePlayerProfileSettings(
                                    subtitlesEnabled: true,
                                    preferredSubtitleLanguage: "tr",
                                    preferredAudioLanguage: "ja",
                                    subtitleFontSizePx: 34,
                                    subtitleBold: true
                                )
                            )
                            appState.savePlayerProfiles(appState.playerProfiles + [p])
                        }
                        .buttonStyle(.bordered)

                        Button("+ Night Cinema") {
                            let p = ApplePlayerProfile(
                                name: i18n.t("profiles.preset_night", fallback: "Night Cinema"),
                                conditions: [AppleAutomationCondition(type: "time_range", intValue: 22, intEndValue: 7)],
                                settings: ApplePlayerProfileSettings(
                                    brightnessPercent: -45,
                                    useDeviceBrightness: false,
                                    volumePercent: 40
                                )
                            )
                            appState.savePlayerProfiles(appState.playerProfiles + [p])
                        }
                        .buttonStyle(.bordered)
                    }

                    TextField(i18n.t("profiles.name_placeholder", fallback: "Profile name"), text: $newProfileName)
                        .textFieldStyle(.roundedBorder)

                    Picker(i18n.t("shortcuts.cond_media_type", fallback: "Media Type"), selection: $profMediaType) {
                        Text("Anime").tag("anime")
                        Text("Movie").tag("movie")
                        Text("Series").tag("series")
                        Text("Live").tag("live")
                    }

                    Toggle("\(i18n.t("shortcuts.act_brightness", fallback: "Brightness")): \(Int(profBrightness))%", isOn: $profUseBrightness)
                    if profUseBrightness {
                        Slider(value: $profBrightness, in: -100...100)
                    }

                    Toggle("\(i18n.t("shortcuts.act_volume", fallback: "Volume")): \(Int(profVolume))%", isOn: $profUseVolume)
                    if profUseVolume {
                        Slider(value: $profVolume, in: 0...100)
                    }

                    if subtitlesContainerEnabled {
                        Picker(i18n.t("shortcuts.act_sub_source", fallback: "Subtitle Source"), selection: $profSubSource) {
                            Text(i18n.t("common.all", fallback: "All")).tag("")
                            ForEach(subtitleContainerSources, id: \.self) { src in
                                Text(src).tag(src)
                            }
                        }
                    }

                    Button {
                        var s = ApplePlayerProfileSettings(
                            preferredSubtitleLanguage: profSubLang,
                            preferredSubtitleSource: (subtitlesContainerEnabled && !profSubSource.isEmpty) ? profSubSource : nil,
                            preferredAudioLanguage: profAudioLang
                        )
                        if profUseBrightness { s.brightnessPercent = Int(profBrightness.rounded()) }
                        if profUseVolume { s.volumePercent = Int(profVolume.rounded()) }
                        let p = ApplePlayerProfile(
                            name: newProfileName.trimmingCharacters(in: .whitespaces).isEmpty ? "Player Profile" : newProfileName,
                            conditions: [AppleAutomationCondition(type: "media_type_is", stringValue: profMediaType)],
                            settings: s
                        )
                        appState.savePlayerProfiles(appState.playerProfiles + [p])
                        newProfileName = ""
                    } label: {
                        Text(i18n.t("common.save", fallback: "Save"))
                            .frame(maxWidth: .infinity)
                    }
                    .buttonStyle(.borderedProminent)
                }
            }

            VesselSectionCard(
                title: "\(i18n.t("profiles.list_title", fallback: "Active Priority Order")) (\(appState.playerProfiles.count))",
                icon: "list.number",
                palette: palette
            ) {
                if appState.playerProfiles.isEmpty {
                    Text(i18n.t("profiles.empty_hint", fallback: "No player profiles yet."))
                        .font(.caption)
                        .foregroundStyle(palette.textMuted)
                } else {
                    VStack(spacing: 10) {
                        ForEach(Array(appState.playerProfiles.enumerated()), id: \.element.id) { idx, prof in
                            HStack {
                                VStack(alignment: .leading, spacing: 2) {
                                    Text("#\(idx + 1) \(prof.name)").font(.subheadline.bold())
                                    Text("\(prof.conditions.count) IF")
                                        .font(.caption)
                                        .foregroundStyle(palette.textMuted)
                                }
                                Spacer()
                                if idx > 0 {
                                    Button {
                                        var next = appState.playerProfiles
                                        next.swapAt(idx, idx - 1)
                                        appState.savePlayerProfiles(next)
                                    } label: { Image(systemName: "arrow.up") }
                                    .buttonStyle(.plain)
                                }
                                if idx < appState.playerProfiles.count - 1 {
                                    Button {
                                        var next = appState.playerProfiles
                                        next.swapAt(idx, idx + 1)
                                        appState.savePlayerProfiles(next)
                                    } label: { Image(systemName: "arrow.down") }
                                    .buttonStyle(.plain)
                                }
                                Button(role: .destructive) {
                                    appState.savePlayerProfiles(appState.playerProfiles.filter { $0.id != prof.id })
                                } label: { Image(systemName: "trash") }
                                .buttonStyle(.plain)
                            }
                        }
                    }
                }
            }
        }
    }
}
