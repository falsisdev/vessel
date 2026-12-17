import SwiftUI
#if os(macOS)
import AppKit
#endif

private enum PlayerDrawerTab: String, CaseIterable, Identifiable {
    case episodes
    case sources
    case subtitles
    case settings

    var id: String { rawValue }

    var label: String {
        switch self {
        case .episodes: return "Bölümler"
        case .sources: return "Kaynaklar"
        case .subtitles: return "Altyazı"
        case .settings: return "Ayarlar"
        }
    }

    var icon: String {
        switch self {
        case .episodes: return "list.bullet"
        case .sources: return "server.rack"
        case .subtitles: return "captions.bubble"
        case .settings: return "slider.horizontal.3"
        }
    }
}

/// Full-featured Vessel Player mirroring Desktop (`PlayerView.vue`) and Android (`PlayerScreen.kt`):
/// - Slide-over right glass drawer (`cs-drawer`: Bölümler | Kaynaklar | Altyazı | Ayarlar)
/// - Auto-hiding 3.5s cinematic HUD + Screen Lock
/// - Aspect ratio toggle (Sığdır / Doldur / Genişlet), Prev/Next Episode, Speed, Volume Slider,
///   macOS native Window Fullscreen, PiP, Mini Player / Audio-Only, Live TV Go Live & Reload, Dual Subtitles.
struct PlayerView: View {
    @ObservedObject var player: PlayerController
    @ObservedObject var appState: VesselAppState
    let palette: VesselPalette
    let i18n: VesselI18n

    @State private var showControls: Bool = true
    @State private var isLocked: Bool = false
    @State private var activeDrawer: PlayerDrawerTab? = nil
    @State private var hideTask: Task<Void, Never>? = nil
    @State private var externalSubQuery: String = ""
    @State private var externalSubs: [StreamSubtitle] = []
    @State private var isSearchingSubs: Bool = false
    @State private var gestureFeedback: String? = nil
    @State private var gestureFeedbackTask: Task<Void, Never>? = nil
    #if os(macOS)
    @State private var scrollMonitor: Any? = nil
    #endif

    private var visibleDrawerTabs: [PlayerDrawerTab] {
        if player.isLive {
            return [.sources, .settings]
        }
        return player.allEpisodes.isEmpty ? [.sources, .subtitles, .settings] : PlayerDrawerTab.allCases
    }

    private var hasPrevEpisode: Bool {
        guard let idx = player.currentEpisodeIndex else { return false }
        return idx > 0
    }

    private var hasNextEpisode: Bool {
        guard let idx = player.currentEpisodeIndex else { return false }
        return idx + 1 < player.allEpisodes.count
    }

    var body: some View {
        ZStack {
            Color.black.ignoresSafeArea()

            if player.uiStyle == "system" && player.activeEngine == .avPlayer {
                NativeSystemPlayerView(player: player.avPlayer)
                    .ignoresSafeArea()

                // Dual Subtitle Overlay even in native system player mode
                subtitleOverlayLayer

                // Minimal floating top bar for closing, drawer access, or switching back to Custom HUD
                VStack {
                    HStack(spacing: 10) {
                        Button {
                            player.stopAndClose()
                        } label: {
                            Image(systemName: "xmark")
                                .font(.subheadline.bold())
                                .foregroundStyle(.white)
                                .frame(width: 34, height: 34)
                                .background(.ultraThinMaterial, in: Circle())
                        }
                        .buttonStyle(.plain)

                        Spacer()

                        Button {
                            withAnimation(.easeInOut(duration: 0.22)) {
                                player.uiStyle = "custom"
                            }
                        } label: {
                            Label(i18n.t("player.ui_custom", fallback: "Custom HUD"), systemImage: "slider.horizontal.3")
                                .font(.caption.bold())
                                .foregroundStyle(.white)
                                .padding(.horizontal, 12)
                                .padding(.vertical, 7)
                                .background(.ultraThinMaterial, in: Capsule())
                        }
                        .buttonStyle(.plain)

                        Button {
                            toggleDrawer(.sources)
                        } label: {
                            Image(systemName: "server.rack")
                                .font(.caption.bold())
                                .foregroundStyle(.white)
                                .frame(width: 34, height: 34)
                                .background(.ultraThinMaterial, in: Circle())
                        }
                        .buttonStyle(.plain)
                    }
                    .padding(.horizontal, 20)
                    .padding(.top, 42)
                    Spacer()
                }
            } else {
                // Video Surface (AVPlayer or MPVKit)
                if player.activeEngine == .mpvKit {
                    MPVKitSurfaceView(
                        url: player.resolvedUrl,
                        isPlaying: player.isPlaying,
                        subtitleUrl: player.selectedPrimarySubtitle.flatMap { URL(string: $0.url) }
                    )
                } else {
                    AVPlayerSurfaceView(player: player.avPlayer, aspectMode: player.aspectMode) { layer in
                        player.pipBridge.attach(layer: layer)
                    }
                }

                // Dual Subtitle Overlay
                subtitleOverlayLayer

                // Tap / Hover / Right-Click Context Menu Layer
                Color.clear
                    .contentShape(Rectangle())
                    .contextMenu {
                        if appState.uiPreferences.touchpad.rightClickContextMenus {
                            Button { player.togglePlayPause() } label: {
                                Label(i18n.t("touchpad.act_play_pause", fallback: "Play / Pause"), systemImage: player.isPlaying ? "pause.fill" : "play.fill")
                            }
                            Button { player.toggleMute() } label: {
                                Label(i18n.t("touchpad.act_mute", fallback: "Mute / Unmute"), systemImage: player.isMuted ? "speaker.wave.2.fill" : "speaker.slash.fill")
                            }
                            Button { player.cycleAspectMode() } label: {
                                Label(i18n.t("touchpad.act_aspect_ratio", fallback: "Cycle Aspect Ratio"), systemImage: "aspectratio")
                            }
                            Divider()
                            Button { toggleDrawer(.sources) } label: {
                                Label(i18n.t("details.other_sources", fallback: "Sources"), systemImage: "server.rack")
                            }
                            if !player.isLive {
                                Button { toggleDrawer(.subtitles) } label: {
                                    Label(i18n.t("settings.tab_subtitles", fallback: "Subtitles"), systemImage: "captions.bubble")
                                }
                            }
                            Button { player.minimizeToMiniPlayer() } label: {
                                Label(i18n.t("touchpad.act_mini_player", fallback: "Mini Player"), systemImage: "pip.enter")
                            }
                            #if os(macOS)
                            Button { toggleMacFullscreen() } label: {
                                Label(i18n.t("touchpad.act_fullscreen", fallback: "Toggle Full Screen"), systemImage: "arrow.up.left.and.arrow.down.right")
                            }
                            #endif
                        }
                    }
                    .onTapGesture {
                        if activeDrawer != nil {
                            withAnimation(.easeOut(duration: 0.2)) { activeDrawer = nil }
                            scheduleAutoHide()
                        } else {
                            withAnimation(.easeInOut(duration: 0.2)) { showControls.toggle() }
                            if showControls { scheduleAutoHide() }
                        }
                    }
                    #if os(macOS)
                    .onContinuousHover { phase in
                        if case .active = phase {
                            if !showControls {
                                withAnimation(.easeInOut(duration: 0.18)) { showControls = true }
                            }
                            scheduleAutoHide()
                        }
                    }
                    #endif

                // Buffering Indicator
                if player.isBuffering {
                    ProgressView()
                        .tint(palette.accent)
                        .scaleEffect(1.35)
                        .padding(18)
                        .background(.ultraThinMaterial, in: Circle())
                }

                // Playback Error Card
                if let err = player.errorMessage {
                    VStack(spacing: 12) {
                        Image(systemName: "exclamationmark.triangle.fill")
                            .font(.largeTitle)
                            .foregroundStyle(palette.danger)
                        Text(err)
                            .font(.subheadline)
                            .foregroundStyle(.white)
                            .multilineTextAlignment(.center)
                        HStack(spacing: 10) {
                            VesselPrimaryButton(title: i18n.t("common.retry", fallback: "Retry"), systemImage: "arrow.clockwise", palette: palette) {
                                player.reloadCurrentStream()
                            }
                            if player.availableCandidates.count > 1 {
                                VesselGlassButton(title: i18n.t("details.other_sources", fallback: "Other Sources"), systemImage: "server.rack", palette: palette) {
                                    activeDrawer = .sources
                                }
                            }
                        }
                    }
                    .padding(22)
                    .frame(maxWidth: 420)
                    .background(Color.black.opacity(0.84), in: RoundedRectangle(cornerRadius: 18, style: .continuous))
                    .overlay(RoundedRectangle(cornerRadius: 18, style: .continuous).strokeBorder(.white.opacity(0.16), lineWidth: 1))
                }

                // Screen Lock Pill or Full HUD
                if showControls {
                    if isLocked {
                        VStack {
                            HStack {
                                Button {
                                    isLocked = false
                                    scheduleAutoHide()
                                } label: {
                                    Label(i18n.t("player.unlock", fallback: "Unlock"), systemImage: "lock.open.fill")
                                        .font(.caption.bold())
                                        .foregroundStyle(.white)
                                        .padding(.horizontal, 14)
                                        .padding(.vertical, 8)
                                        .background(.ultraThinMaterial, in: Capsule())
                                }
                                .buttonStyle(.plain)
                                Spacer()
                            }
                            .padding(24)
                            Spacer()
                        }
                    } else {
                        hudOverlay
                    }
                }
            }

            // Gesture Feedback Pill (Touchpad Volume / Seek)
            if let fb = gestureFeedback {
                Text(fb)
                    .font(.subheadline.bold().monospacedDigit())
                    .foregroundStyle(.white)
                    .padding(.horizontal, 16)
                    .padding(.vertical, 9)
                    .background(.ultraThinMaterial, in: Capsule())
                    .overlay(Capsule().strokeBorder(.white.opacity(0.22), lineWidth: 1))
                    .transition(.scale(scale: 0.92).combined(with: .opacity))
            }

            // Slide-over Right Drawer (`cs-drawer`)
            if let drawer = activeDrawer {
                HStack(spacing: 0) {
                    Spacer()
                    rightDrawerView(activeTab: drawer)
                        .frame(width: 360)
                        .transition(.move(edge: .trailing).combined(with: .opacity))
                }
                .ignoresSafeArea(edges: .vertical)
            }
        }
        .onAppear {
            scheduleAutoHide()
            installTouchpadMonitor()
        }
        .task(id: player.currentCandidate?.url) {
            await runAutomationSubtitleSelection()
        }
        .onDisappear {
            hideTask?.cancel()
            gestureFeedbackTask?.cancel()
            removeTouchpadMonitor()
        }
        #if os(macOS)
        .onKeyPress(.space) { player.togglePlayPause(); scheduleAutoHide(); return .handled }
        .onKeyPress(.leftArrow) { player.seek(by: -10); scheduleAutoHide(); return .handled }
        .onKeyPress(.rightArrow) { player.seek(by: 10); scheduleAutoHide(); return .handled }
        .onKeyPress("m") { player.toggleMute(); return .handled }
        .onKeyPress("c") { toggleDrawer(.subtitles); return .handled }
        .onKeyPress("f") { toggleMacFullscreen(); return .handled }
        .onKeyPress(.escape) {
            if activeDrawer != nil {
                activeDrawer = nil
            } else {
                player.minimizeToMiniPlayer()
            }
            return .handled
        }
        #endif
    }

    // MARK: - Dual Subtitles Layer

    private var subtitleOverlayLayer: some View {
        let style = appState.uiPreferences.subtitleStyle
        return VStack {
            if player.dualSubPrefs.enabled && player.dualSubPrefs.secondaryPosition == "top",
               let sec = player.secondarySubtitleText {
                subtitlePill(sec, opacity: player.dualSubPrefs.secondaryOpacity, scale: player.dualSubPrefs.fontScale * 0.88)
                    .padding(.top, 64)
            }
            Spacer()
            VStack(spacing: 6) {
                if player.dualSubPrefs.enabled && player.dualSubPrefs.secondaryPosition != "top",
                   let sec = player.secondarySubtitleText {
                    subtitlePill(sec, opacity: player.dualSubPrefs.secondaryOpacity, scale: player.dualSubPrefs.fontScale * 0.88)
                }
                if let primary = player.primarySubtitleText {
                    subtitlePill(primary, opacity: 1.0, scale: player.dualSubPrefs.fontScale)
                }
            }
            .padding(.bottom, showControls ? 116 : CGFloat(style.bottomOffsetPx))
        }
        .padding(.horizontal, 28)
        .allowsHitTesting(false)
    }

    private func subtitlePill(_ text: String, opacity: Double, scale: Double) -> some View {
        let style = appState.uiPreferences.subtitleStyle
        let design: Font.Design = {
            switch style.fontFamily {
            case "serif": return .serif
            case "monospace": return .monospaced
            case "rounded": return .rounded
            default: return .default
            }
        }()
        let bgAlpha = style.outlineStyle == "none" ? 0 : (style.backgroundOpacity / 100.0)
        return Text(text)
            .font(.system(size: CGFloat(style.fontSizePx * scale * 0.82), weight: style.bold ? .bold : .regular, design: design))
            .foregroundStyle(Color(vesselHex: style.textColor).opacity(opacity))
            .multilineTextAlignment(.center)
            .padding(.horizontal, 14)
            .padding(.vertical, 6)
            .background(Color.black.opacity(bgAlpha), in: RoundedRectangle(cornerRadius: 8))
            .shadow(color: style.outlineStyle == "shadow" || style.outlineStyle == "outline" ? .black : .clear, radius: 3, y: 1)
    }

    // MARK: - Cinematic HUD Overlay

    private var hudOverlay: some View {
        VStack(spacing: 0) {
            // Top Bar (matches Vessel Desktop & Android HUD pills)
            HStack(spacing: 12) {
                hudCircleBtn("chevron.left") { player.minimizeToMiniPlayer() }

                VStack(alignment: .leading, spacing: 2) {
                    Text(player.title)
                        .font(.headline.bold())
                        .foregroundStyle(.white)
                        .lineLimit(1)
                    if let sub = player.subtitle, !sub.isEmpty {
                        Text(sub)
                            .font(.caption)
                            .foregroundStyle(.white.opacity(0.75))
                            .lineLimit(1)
                    }
                }

                Spacer()

                // Top HUD Pills
                HStack(spacing: 8) {
                    hudPill(icon: "lock", label: i18n.t("player.lock", fallback: "Lock")) { isLocked = true }
                    if !player.isLive && !player.allEpisodes.isEmpty {
                        hudPill(icon: "list.bullet", label: i18n.t("details.episodes", fallback: "Episodes"), active: activeDrawer == .episodes) {
                            toggleDrawer(.episodes)
                        }
                    }
                    hudPill(icon: "server.rack", label: i18n.t("details.other_sources", fallback: "Sources"), active: activeDrawer == .sources) {
                        toggleDrawer(.sources)
                    }
                    if !player.isLive {
                        Button { toggleDrawer(.subtitles) } label: {
                            HStack(spacing: 5) {
                                if isSearchingSubs {
                                    ProgressView().controlSize(.small).tint(.white)
                                } else {
                                    Image(systemName: "captions.bubble").font(.system(size: 12, weight: .semibold))
                                }
                                Text(i18n.t("settings.tab_subtitles", fallback: "Subtitles")).font(.caption.weight(.semibold))
                            }
                            .foregroundStyle((activeDrawer == .subtitles || isSearchingSubs) ? .black : .white)
                            .padding(.horizontal, 10)
                            .padding(.vertical, 6)
                            .background((activeDrawer == .subtitles || isSearchingSubs) ? palette.accent : Color.white.opacity(0.14), in: Capsule())
                        }
                        .buttonStyle(.plain)
                    }
                    hudPill(icon: "slider.horizontal.3", label: i18n.t("nav.settings", fallback: "Settings"), active: activeDrawer == .settings) {
                        toggleDrawer(.settings)
                    }
                    if player.activeEngine == .avPlayer {
                        hudPill(icon: "play.rectangle.on.rectangle", label: i18n.t("player.ui_system", fallback: "System")) {
                            withAnimation(.easeInOut(duration: 0.22)) {
                                player.uiStyle = "system"
                            }
                        }
                    }

                    if player.pipBridge.isSupported && player.activeEngine == .avPlayer {
                        hudCircleBtn("pip.enter") { player.pipBridge.togglePiP() }
                    }
                    hudCircleBtn("headphones") { player.minimizeToAudioBar() }
                    hudCircleBtn("xmark") { player.stopAndClose() }
                }
            }
            .padding(.horizontal, 24)
            .padding(.top, 38)
            .padding(.bottom, 18)
            .background(LinearGradient(colors: [.black.opacity(0.82), .clear], startPoint: .top, endPoint: .bottom))

            Spacer()

            // Center Transport Controls
            HStack(spacing: 42) {
                if hasPrevEpisode, let idx = player.currentEpisodeIndex {
                    hudCircleBtn("backward.end.fill", size: 44) {
                        Task { await player.playEpisode(at: idx - 1) }
                    }
                }
                if !player.isLive {
                    hudCircleBtn("gobackward.10", size: 48) {
                        player.seek(by: -10); scheduleAutoHide()
                    }
                }
                Button {
                    player.togglePlayPause(); scheduleAutoHide()
                } label: {
                    Image(systemName: player.isPlaying ? "pause.fill" : "play.fill")
                        .font(.system(size: 30, weight: .bold))
                        .foregroundStyle(.black)
                        .frame(width: 66, height: 66)
                        .background(palette.accent, in: Circle())
                        .shadow(color: palette.accent.opacity(0.45), radius: 16)
                }
                .buttonStyle(.plain)

                if !player.isLive {
                    hudCircleBtn("goforward.10", size: 48) {
                        player.seek(by: 10); scheduleAutoHide()
                    }
                }
                if hasNextEpisode, let idx = player.currentEpisodeIndex {
                    hudCircleBtn("forward.end.fill", size: 44) {
                        Task { await player.playEpisode(at: idx + 1) }
                    }
                }
            }

            Spacer()

            // Bottom Control Bar
            VStack(spacing: 12) {
                if player.isLive {
                    HStack(spacing: 10) {
                        VesselBadge(text: "● CANLI", color: palette.danger)
                        Button {
                            player.seekToLiveEdge()
                        } label: {
                            Label("Canlıya Al", systemImage: "dot.radiowaves.left.and.right")
                                .font(.caption.bold())
                                .foregroundStyle(.white)
                                .padding(.horizontal, 12)
                                .padding(.vertical, 6)
                                .background(palette.danger, in: Capsule())
                        }
                        .buttonStyle(.plain)

                        Button {
                            player.reloadCurrentStream()
                        } label: {
                            Label("Yenile", systemImage: "arrow.clockwise")
                                .font(.caption.bold())
                                .foregroundStyle(.white)
                                .padding(.horizontal, 12)
                                .padding(.vertical, 6)
                                .background(Color.white.opacity(0.16), in: Capsule())
                        }
                        .buttonStyle(.plain)

                        Spacer()
                    }
                } else {
                    HStack(spacing: 12) {
                        Text(formatTime(player.currentTime))
                            .font(.caption.monospacedDigit().bold())
                            .foregroundStyle(.white)
                            .frame(width: 56, alignment: .leading)

                        Slider(
                            value: Binding(
                                get: { player.currentTime },
                                set: { player.seek(to: $0); scheduleAutoHide() }
                            ),
                            in: 0...max(1, player.duration)
                        )
                        .tint(palette.accent)

                        Text(formatTime(player.duration))
                            .font(.caption.monospacedDigit().bold())
                            .foregroundStyle(.white.opacity(0.8))
                            .frame(width: 56, alignment: .trailing)
                    }
                }

                HStack(spacing: 14) {
                    // Volume control
                    Button { player.toggleMute() } label: {
                        Image(systemName: player.isMuted || player.volume == 0 ? "speaker.slash.fill" : "speaker.wave.2.fill")
                            .foregroundStyle(.white)
                    }
                    .buttonStyle(.plain)

                    #if os(macOS)
                    Slider(
                        value: Binding(
                            get: { Double(player.isMuted ? 0 : player.volume) },
                            set: { player.setVolume(Float($0)) }
                        ),
                        in: 0...1
                    )
                    .tint(palette.accent)
                    .frame(width: 100)
                    #endif

                    VesselBadge(text: player.activeEngine.rawValue, color: palette.accentSecondary)
                    if let q = player.currentCandidate?.quality, !q.isEmpty {
                        VesselBadge(text: q, color: palette.accent)
                    }

                    Spacer()

                    // Aspect Ratio cycle
                    hudPill(icon: "aspectratio", label: aspectLabel) {
                        player.cycleAspectMode()
                    }

                    // Playback Speed
                    Menu {
                        ForEach([Float(0.5), 0.75, 1.0, 1.25, 1.5, 1.75, 2.0], id: \.self) { rate in
                            Button("\(String(format: "%.2gx", rate))") {
                                player.setPlaybackRate(rate)
                            }
                        }
                    } label: {
                        Text("\(String(format: "%.2gx", player.playbackRate))")
                            .font(.caption.bold())
                            .foregroundStyle(.white)
                            .padding(.horizontal, 10)
                            .padding(.vertical, 6)
                            .background(Color.white.opacity(0.14), in: Capsule())
                    }
                    .menuStyle(.borderlessButton)
                    .fixedSize()

                    #if os(macOS)
                    hudCircleBtn("arrow.up.left.and.arrow.down.right") { toggleMacFullscreen() }
                    #endif
                }
            }
            .padding(.horizontal, 24)
            .padding(.bottom, 22)
            .padding(.top, 16)
            .background(LinearGradient(colors: [.clear, .black.opacity(0.88)], startPoint: .top, endPoint: .bottom))
        }
    }

    // MARK: - Slide-over Right Drawer (`cs-drawer`)

    private func rightDrawerView(activeTab: PlayerDrawerTab) -> some View {
        VStack(spacing: 0) {
            // Drawer Header + Tabs
            VStack(spacing: 12) {
                HStack {
                    Text(activeTab.label)
                        .font(.headline.bold())
                        .foregroundStyle(.white)
                    Spacer()
                    hudCircleBtn("xmark", size: 28) {
                        withAnimation(.easeOut(duration: 0.2)) { activeDrawer = nil }
                    }
                }

                HStack(spacing: 6) {
                    ForEach(visibleDrawerTabs) { tab in
                        let selected = tab == activeTab
                        Button {
                            activeDrawer = tab
                        } label: {
                            VStack(spacing: 3) {
                                Image(systemName: tab.icon).font(.caption.bold())
                                Text(tab.label).font(.system(size: 10, weight: .bold))
                            }
                            .foregroundStyle(selected ? .black : .white.opacity(0.75))
                            .frame(maxWidth: .infinity)
                            .padding(.vertical, 7)
                            .background(selected ? palette.accent : Color.white.opacity(0.1), in: RoundedRectangle(cornerRadius: 10, style: .continuous))
                        }
                        .buttonStyle(.plain)
                    }
                }
            }
            .padding(16)
            .padding(.top, 26)
            .background(Color.black.opacity(0.35))

            ScrollView(.vertical, showsIndicators: false) {
                VStack(alignment: .leading, spacing: 10) {
                    switch activeTab {
                    case .episodes:
                        if player.allEpisodes.isEmpty {
                            Text("Bu içerikte bölüm listesi yok.")
                                .font(.caption)
                                .foregroundStyle(.white.opacity(0.65))
                                .padding()
                        } else {
                            ForEach(Array(player.allEpisodes.enumerated()), id: \.element.id) { idx, ep in
                                let active = player.currentEpisodeIndex == idx
                                Button {
                                    Task { await player.playEpisode(at: idx) }
                                } label: {
                                    HStack(spacing: 10) {
                                        Text("S\(ep.seasonNumber)E\(ep.episodeNumber)")
                                            .font(.caption.bold())
                                            .foregroundStyle(active ? .black : palette.accent)
                                            .padding(.horizontal, 7)
                                            .padding(.vertical, 3)
                                            .background(active ? palette.accent : palette.accent.opacity(0.18), in: Capsule())
                                        Text(ep.title ?? "Bölüm \(ep.episodeNumber)")
                                            .font(.subheadline.weight(active ? .bold : .medium))
                                            .foregroundStyle(.white)
                                            .lineLimit(1)
                                        Spacer()
                                        if active { Image(systemName: "waveform").foregroundStyle(palette.accent) }
                                    }
                                    .padding(11)
                                    .background(active ? palette.accent.opacity(0.2) : Color.white.opacity(0.08), in: RoundedRectangle(cornerRadius: 11, style: .continuous))
                                }
                                .buttonStyle(.plain)
                            }
                        }

                    case .sources:
                        ForEach(player.availableCandidates) { cand in
                            let active = cand.id == player.currentCandidate?.id
                            Button {
                                Task { await player.switchCandidate(cand) }
                            } label: {
                                HStack {
                                    VStack(alignment: .leading, spacing: 2) {
                                        Text(cand.label)
                                            .font(.subheadline.bold())
                                            .foregroundStyle(.white)
                                        if let q = cand.quality, !q.isEmpty {
                                            Text(q).font(.caption2).foregroundStyle(palette.accent)
                                        }
                                    }
                                    Spacer()
                                    if active {
                                        Image(systemName: "checkmark.circle.fill").foregroundStyle(palette.accent)
                                    }
                                }
                                .padding(12)
                                .background(active ? palette.accent.opacity(0.22) : Color.white.opacity(0.08), in: RoundedRectangle(cornerRadius: 11, style: .continuous))
                            }
                            .buttonStyle(.plain)
                        }

                    case .subtitles:
                        Text("Birincil Altyazı").font(.caption.bold()).foregroundStyle(.white.opacity(0.7))
                        drawerRow(title: "Kapalı", active: player.selectedPrimarySubtitle == nil) {
                            Task { await player.selectPrimarySubtitle(nil) }
                        }
                        ForEach(player.availableSubtitles + externalSubs) { sub in
                            drawerRow(title: "\(sub.label) (\(sub.language))", active: player.selectedPrimarySubtitle?.id == sub.id) {
                                Task { await player.selectPrimarySubtitle(sub) }
                            }
                        }

                        Divider().overlay(.white.opacity(0.15)).padding(.vertical, 4)

                        Toggle("Çift Altyazı (İkincil)", isOn: $player.dualSubPrefs.enabled)
                            .toggleStyle(.switch)
                            .tint(palette.accent)
                            .foregroundStyle(.white)

                        if player.dualSubPrefs.enabled {
                            Picker("", selection: $player.dualSubPrefs.secondaryPosition) {
                                Text("Üstte Göster").tag("top")
                                Text("Altta Yığılı").tag("bottom_stacked")
                            }
                            .pickerStyle(.segmented)

                            drawerRow(title: "İkincil: Kapalı", active: player.selectedSecondarySubtitle == nil) {
                                Task { await player.selectSecondarySubtitle(nil) }
                            }
                            ForEach(player.availableSubtitles + externalSubs) { sub in
                                drawerRow(title: "\(sub.label) (\(sub.language))", active: player.selectedSecondarySubtitle?.id == sub.id) {
                                    Task { await player.selectSecondarySubtitle(sub) }
                                }
                            }
                        }

                        Divider().overlay(.white.opacity(0.15)).padding(.vertical, 4)

                        HStack {
                            Text("Gecikme: \(String(format: "%+.1fs", player.subtitleDelaySeconds))")
                                .font(.caption.bold())
                                .foregroundStyle(.white)
                            Spacer()
                            Stepper("", value: $player.subtitleDelaySeconds, in: -15...15, step: 0.5)
                                .labelsHidden()
                        }

                        HStack(spacing: 8) {
                            VesselTextField(placeholder: "Harici altyazı ara...", text: $externalSubQuery, icon: "magnifyingglass", palette: palette)
                            Button {
                                Task {
                                    isSearchingSubs = true
                                    let q = externalSubQuery.isEmpty ? player.title : externalSubQuery
                                    externalSubs = (try? await appState.bridge.searchSubtitles(query: q, imdbId: nil, language: nil)) ?? []
                                    isSearchingSubs = false
                                }
                            } label: {
                                if isSearchingSubs { ProgressView().controlSize(.small) }
                                else { Image(systemName: "magnifyingglass").foregroundStyle(.black).padding(9).background(palette.accent, in: Circle()) }
                            }
                            .buttonStyle(.plain)
                        }

                    case .settings:
                        HStack {
                            Text("Görüntü Oranı").font(.subheadline).foregroundStyle(.white)
                            Spacer()
                            hudPill(icon: "aspectratio", label: aspectLabel) { player.cycleAspectMode() }
                        }
                        HStack {
                            Text("Oynatma Hızı").font(.subheadline).foregroundStyle(.white)
                            Spacer()
                            Text("\(String(format: "%.2gx", player.playbackRate))").font(.caption.bold()).foregroundStyle(palette.accent)
                        }
                        HStack(spacing: 6) {
                            ForEach([Float(0.75), 1.0, 1.25, 1.5, 2.0], id: \.self) { r in
                                Button("\(String(format: "%.2gx", r))") { player.setPlaybackRate(r) }
                                    .font(.caption.bold())
                                    .foregroundStyle(player.playbackRate == r ? .black : .white)
                                    .padding(.horizontal, 9)
                                    .padding(.vertical, 5)
                                    .background(player.playbackRate == r ? palette.accent : Color.white.opacity(0.12), in: Capsule())
                                    .buttonStyle(.plain)
                            }
                        }
                    }
                }
                .padding(16)
            }
        }
        .background(Color(vesselHex: "#10101A").opacity(0.94))
        .overlay(alignment: .leading) {
            Rectangle().fill(.white.opacity(0.14)).frame(width: 1)
        }
    }

    private func drawerRow(title: String, active: Bool, action: @escaping () -> Void) -> some View {
        Button(action: action) {
            HStack {
                Text(title).font(.subheadline).foregroundStyle(.white).lineLimit(1)
                Spacer()
                if active { Image(systemName: "checkmark.circle.fill").foregroundStyle(palette.accent) }
            }
            .padding(10)
            .background(active ? palette.accent.opacity(0.22) : Color.white.opacity(0.08), in: RoundedRectangle(cornerRadius: 10, style: .continuous))
        }
        .buttonStyle(.plain)
    }

    // MARK: - HUD Helpers

    private var aspectLabel: String {
        switch player.aspectMode {
        case "fill": return "Doldur"
        case "stretch": return "Genişlet"
        default: return "Sığdır"
        }
    }

    private func hudCircleBtn(_ icon: String, size: CGFloat = 36, action: @escaping () -> Void) -> some View {
        Button(action: action) {
            Image(systemName: icon)
                .font(.system(size: size * 0.42, weight: .semibold))
                .foregroundStyle(.white)
                .frame(width: size, height: size)
                .background(Color.black.opacity(0.5), in: Circle())
                .overlay(Circle().strokeBorder(.white.opacity(0.18), lineWidth: 0.9))
        }
        .buttonStyle(.plain)
    }

    private func hudPill(icon: String, label: String, active: Bool = false, action: @escaping () -> Void) -> some View {
        Button(action: action) {
            HStack(spacing: 6) {
                Image(systemName: icon).font(.caption.bold())
                Text(label).font(.caption.bold())
            }
            .foregroundStyle(active ? .black : .white)
            .padding(.horizontal, 12)
            .padding(.vertical, 7)
            .background(active ? palette.accent : Color.black.opacity(0.5), in: Capsule())
            .overlay(Capsule().strokeBorder(active ? palette.accent : .white.opacity(0.18), lineWidth: 0.9))
        }
        .buttonStyle(.plain)
    }

    private func toggleDrawer(_ tab: PlayerDrawerTab) {
        withAnimation(.spring(response: 0.28, dampingFraction: 0.84)) {
            activeDrawer = (activeDrawer == tab) ? nil : tab
        }
        if activeDrawer == nil { scheduleAutoHide() } else { hideTask?.cancel() }
    }

    private func runAutomationSubtitleSelection() async {
        guard !player.isLive, player.currentCandidate != nil else { return }
        var subsEnabled: Bool? = nil
        var reqLang: String? = nil
        var reqSource: String? = nil

        // Match first enabled player profile
        for prof in appState.playerProfiles where prof.enabled {
            let matches = prof.conditions.isEmpty || prof.conditions.allSatisfy { cond in
                switch cond.type {
                case "media_type_is":
                    return cond.stringValue.lowercased() == (player.isLive ? "live" : "movie") || cond.stringValue.lowercased() == "series" || cond.stringValue.lowercased() == "anime"
                default:
                    return true
                }
            }
            if matches {
                subsEnabled = prof.settings.subtitlesEnabled
                reqLang = prof.settings.preferredSubtitleLanguage
                reqSource = prof.settings.preferredSubtitleSource
                break
            }
        }
        // Apply matching playback_start automation rules
        for rule in appState.automationRules where rule.enabled && rule.triggerType == "playback_start" {
            for act in rule.actions {
                switch act.type {
                case "set_subtitles_enabled": subsEnabled = act.boolValue
                case "set_subtitle_language": reqLang = act.stringValue
                case "set_subtitle_source": reqSource = act.stringValue
                default: break
                }
            }
        }

        if subsEnabled == false {
            await player.selectPrimarySubtitle(nil)
            return
        }
        let cleanLang = reqLang?.trimmingCharacters(in: .whitespacesAndNewlines)
        let effectiveLang = (cleanLang != nil && !cleanLang!.isEmpty && cleanLang!.lowercased() != "orig") ? cleanLang!.lowercased() : nil
        let cleanSrc = reqSource?.trimmingCharacters(in: .whitespacesAndNewlines)
        let effectiveSrc = (cleanSrc != nil && !cleanSrc!.isEmpty) ? cleanSrc! : nil
        guard subsEnabled == true || effectiveLang != nil || effectiveSrc != nil else { return }

        isSearchingSubs = true
        defer { isSearchingSubs = false }
        let results = (try? await appState.bridge.searchSubtitles(query: player.title, imdbId: nil, language: effectiveLang)) ?? []
        if !results.isEmpty {
            externalSubs = results
        }
        let langFiltered: [StreamSubtitle]
        if let lang = effectiveLang {
            langFiltered = results.filter { sub in
                let sl = sub.language.trimmingCharacters(in: .whitespacesAndNewlines).lowercased()
                return sl == lang || sl.hasPrefix("\(lang)-") || sl.hasPrefix("\(lang)_")
            }
        } else {
            langFiltered = results
        }
        let chosen: StreamSubtitle?
        if let src = effectiveSrc {
            chosen = langFiltered.first(where: { $0.label.localizedCaseInsensitiveContains(src) }) ?? langFiltered.first
        } else {
            chosen = langFiltered.first
        }
        if let hit = chosen {
            await player.selectPrimarySubtitle(hit)
        } else if effectiveLang != nil {
            await player.selectPrimarySubtitle(nil)
        }
    }

    private func scheduleAutoHide() {
        hideTask?.cancel()
        guard activeDrawer == nil else { return }
        hideTask = Task {
            try? await Task.sleep(nanoseconds: 3_500_000_000)
            guard !Task.isCancelled, activeDrawer == nil else { return }
            await MainActor.run {
                withAnimation(.easeOut(duration: 0.25)) {
                    showControls = false
                }
            }
        }
    }

    private func showGestureFeedback(_ text: String) {
        withAnimation(.spring(response: 0.22, dampingFraction: 0.85)) {
            gestureFeedback = text
        }
        gestureFeedbackTask?.cancel()
        gestureFeedbackTask = Task {
            try? await Task.sleep(nanoseconds: 950_000_000)
            guard !Task.isCancelled else { return }
            await MainActor.run {
                withAnimation(.easeOut(duration: 0.2)) {
                    gestureFeedback = nil
                }
            }
        }
    }

    private func installTouchpadMonitor() {
        // Handled globally by TouchpadGestureEngine (2/3/4-finger & pinch customizable gestures)
    }

    private func removeTouchpadMonitor() {
        #if os(macOS)
        if let mon = scrollMonitor {
            NSEvent.removeMonitor(mon)
            scrollMonitor = nil
        }
        #endif
    }

    #if os(macOS)
    private func toggleMacFullscreen() {
        NSApp.keyWindow?.toggleFullScreen(nil)
    }
    #endif

    private func formatTime(_ seconds: TimeInterval) -> String {
        guard seconds.isFinite && seconds >= 0 else { return "0:00" }
        let total = Int(seconds)
        let h = total / 3600
        let m = (total % 3600) / 60
        let s = total % 60
        return h > 0 ? String(format: "%d:%02d:%02d", h, m, s) : String(format: "%d:%02d", m, s)
    }
}
