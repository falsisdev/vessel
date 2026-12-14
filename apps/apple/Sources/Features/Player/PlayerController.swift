import AVFoundation
import Combine
import Foundation

enum PlayerPresentationMode: Equatable {
    case hidden
    case fullscreen
    case mini
    case audioOnly
}

enum ActivePlaybackEngine: String, Equatable {
    case avPlayer = "AVPlayer"
    case mpvKit = "MPVKit"
}

/// Unified hybrid playback controller shared between fullscreen `PlayerView`,
/// `FloatingMiniPlayerBar`, PiP, and macOS keyboard shortcuts.
@MainActor
final class PlayerController: ObservableObject {
    @Published var presentationMode: PlayerPresentationMode = .hidden
    @Published var activeEngine: ActivePlaybackEngine = .avPlayer
    @Published var preferredEngineMode: String = "auto" // auto, avplayer, mpvkit
    @Published var uiStyle: String = "custom" // custom, system

    @Published var title: String = ""
    @Published var subtitle: String?
    @Published var isLive: Bool = false
    @Published var isPlaying: Bool = false
    @Published var isMuted: Bool = false
    @Published var isBuffering: Bool = false
    @Published var isPiPActive: Bool = false
    @Published var currentTime: TimeInterval = 0
    @Published var duration: TimeInterval = 0
    @Published var playbackRate: Float = 1.0
    @Published var volume: Float = 1.0
    @Published var aspectMode: String = "fit" // fit, fill, stretch
    @Published var errorMessage: String?

    @Published var currentCandidate: StreamCandidate?
    @Published var availableCandidates: [StreamCandidate] = []
    @Published var allEpisodes: [EpisodeItem] = []
    @Published var currentEpisodeIndex: Int? = nil
    @Published var availableSubtitles: [StreamSubtitle] = []
    @Published var selectedPrimarySubtitle: StreamSubtitle?
    @Published var selectedSecondarySubtitle: StreamSubtitle?
    @Published var dualSubPrefs: DualSubtitlePreferences = DualSubtitlePreferences()
    @Published var subtitleDelaySeconds: TimeInterval = 0
    @Published var primarySubtitleText: String?
    @Published var secondarySubtitleText: String?
    @Published var resolvedUrl: URL?

    let avPlayer = AVPlayer()
    let pipBridge = VesselPiPBridge()

    private var timeObserverToken: Any?
    private var statusObserver: NSKeyValueObservation?
    private var primaryCues: [SubtitleCue] = []
    private var secondaryCues: [SubtitleCue] = []
    private var activeMedia: MediaItem?
    private var activeEpisodeNativeId: String?
    private var activeSeasonNumber: Int?
    private var activeEpisodeNumber: Int?
    private var lastSavedProgressTime: TimeInterval = 0
    private weak var activeBridge: VesselCoreBridge?

    var hasActiveSession: Bool {
        presentationMode != .hidden && resolvedUrl != nil
    }

    init() {
        #if os(iOS)
        try? AVAudioSession.sharedInstance().setCategory(.playback, mode: .moviePlayback)
        try? AVAudioSession.sharedInstance().setActive(true)
        #endif

        pipBridge.onPiPStateChanged = { [weak self] active in
            Task { @MainActor [weak self] in
                self?.isPiPActive = active
            }
        }
        setupTimeObserver()
    }

    func play(
        candidate: StreamCandidate,
        allCandidates: [StreamCandidate],
        title: String,
        subtitle: String?,
        media: MediaItem?,
        episodeNativeId: String?,
        seasonNumber: Int?,
        episodeNumber: Int?,
        resumePositionMs: UInt64,
        bridge: VesselCoreBridge
    ) async {
        self.activeBridge = bridge
        self.title = title
        self.subtitle = subtitle
        self.activeMedia = media
        self.activeEpisodeNativeId = episodeNativeId
        self.activeSeasonNumber = seasonNumber
        self.activeEpisodeNumber = episodeNumber
        self.currentCandidate = candidate
        self.availableCandidates = allCandidates
        self.availableSubtitles = candidate.subtitles ?? []
        self.isLive = candidate.isLive ?? false
        self.errorMessage = nil
        self.isBuffering = true
        self.presentationMode = .fullscreen

        // Select engine: Auto prefers AVPlayer unless MKV/ASS or MPVKit forced
        if preferredEngineMode == "mpvkit" && MPVKitSurfaceView.isAvailable {
            activeEngine = .mpvKit
        } else if preferredEngineMode == "auto" && candidate.requiresMpvKit && MPVKitSurfaceView.isAvailable {
            activeEngine = .mpvKit
        } else {
            activeEngine = .avPlayer
        }

        do {
            let finalUrlStr = try await bridge.preparePlaybackUrl(candidate: candidate)
            guard let url = URL(string: finalUrlStr) else {
                errorMessage = "Invalid playback URL"
                isBuffering = false
                return
            }
            resolvedUrl = url
            startEngine(url: url, headers: candidate.headers, resumePositionMs: resumePositionMs)
        } catch {
            errorMessage = error.localizedDescription
            isBuffering = false
        }
    }

    func switchCandidate(_ candidate: StreamCandidate) async {
        guard let bridge = activeBridge else { return }
        let posMs = UInt64(max(0, currentTime) * 1000)
        await play(
            candidate: candidate,
            allCandidates: availableCandidates,
            title: title,
            subtitle: subtitle,
            media: activeMedia,
            episodeNativeId: activeEpisodeNativeId,
            seasonNumber: activeSeasonNumber,
            episodeNumber: activeEpisodeNumber,
            resumePositionMs: isLive ? 0 : posMs,
            bridge: bridge
        )
    }

    func reloadCurrentStream() {
        guard let url = resolvedUrl else { return }
        let posMs = isLive ? 0 : UInt64(max(0, currentTime) * 1000)
        startEngine(url: url, headers: currentCandidate?.headers, resumePositionMs: posMs)
    }

    func seekToLiveEdge() {
        guard isLive, activeEngine == .avPlayer, let item = avPlayer.currentItem else { return }
        if let lastRange = item.seekableTimeRanges.last?.timeRangeValue {
            let liveEdge = CMTimeAdd(lastRange.start, lastRange.duration)
            avPlayer.seek(to: liveEdge, toleranceBefore: .zero, toleranceAfter: .zero)
        } else {
            reloadCurrentStream()
        }
    }

    func togglePlayPause() {
        if isPlaying {
            avPlayer.pause()
            isPlaying = false
        } else {
            avPlayer.play()
            avPlayer.rate = playbackRate
            isPlaying = true
        }
    }

    func toggleMute() {
        isMuted.toggle()
        avPlayer.isMuted = isMuted
    }

    func seek(by deltaSeconds: TimeInterval) {
        let target = max(0, min(duration > 0 ? duration : currentTime + deltaSeconds, currentTime + deltaSeconds))
        seek(to: target)
    }

    func seek(to seconds: TimeInterval) {
        let cm = CMTime(seconds: max(0, seconds), preferredTimescale: 600)
        avPlayer.seek(to: cm)
        currentTime = seconds
        updateSubtitleTexts(at: seconds)
    }

    func setPlaybackRate(_ rate: Float) {
        playbackRate = rate
        if isPlaying {
            avPlayer.rate = rate
        }
    }

    func setVolume(_ val: Float) {
        volume = max(0, min(1, val))
        avPlayer.volume = volume
        if volume > 0 && isMuted {
            isMuted = false
            avPlayer.isMuted = false
        }
    }

    func cycleAspectMode() {
        switch aspectMode {
        case "fit": aspectMode = "fill"
        case "fill": aspectMode = "stretch"
        default: aspectMode = "fit"
        }
    }

    func playEpisode(at index: Int) async {
        guard index >= 0, index < allEpisodes.count, let media = activeMedia, let bridge = activeBridge else { return }
        let ep = allEpisodes[index]
        currentEpisodeIndex = index
        do {
            let streams = try await bridge.getStreams(pluginId: media.pluginId, nativeId: media.nativeId, episodeNativeId: ep.nativeId)
            if let first = streams.first {
                await play(
                    candidate: first,
                    allCandidates: streams,
                    title: title,
                    subtitle: "S\(ep.seasonNumber)E\(ep.episodeNumber) · \(ep.title ?? "")",
                    media: media,
                    episodeNativeId: ep.nativeId,
                    seasonNumber: ep.seasonNumber,
                    episodeNumber: ep.episodeNumber,
                    resumePositionMs: 0,
                    bridge: bridge
                )
            }
        } catch {
            errorMessage = error.localizedDescription
        }
    }

    func minimizeToMiniPlayer() {
        presentationMode = .mini
    }

    func minimizeToAudioBar() {
        presentationMode = .audioOnly
    }

    func expandToFullscreen() {
        presentationMode = .fullscreen
    }

    func stopAndClose() {
        persistProgressIfNeeded(force: true)
        avPlayer.pause()
        avPlayer.replaceCurrentItem(with: nil)
        isPlaying = false
        resolvedUrl = nil
        primaryCues = []
        secondaryCues = []
        primarySubtitleText = nil
        secondarySubtitleText = nil
        presentationMode = .hidden
    }

    // MARK: - Dual Subtitles

    func selectPrimarySubtitle(_ track: StreamSubtitle?) async {
        selectedPrimarySubtitle = track
        primarySubtitleText = nil
        guard let track, let url = URL(string: track.url) else {
            primaryCues = []
            return
        }
        primaryCues = await downloadAndParseSubtitle(url: url)
        updateSubtitleTexts(at: currentTime)
    }

    func selectSecondarySubtitle(_ track: StreamSubtitle?) async {
        selectedSecondarySubtitle = track
        secondarySubtitleText = nil
        guard let track, let url = URL(string: track.url) else {
            secondaryCues = []
            return
        }
        secondaryCues = await downloadAndParseSubtitle(url: url)
        updateSubtitleTexts(at: currentTime)
    }

    private func downloadAndParseSubtitle(url: URL) async -> [SubtitleCue] {
        do {
            let (data, _) = try await URLSession.shared.data(from: url)
            let raw = String(data: data, encoding: .utf8)
                ?? String(data: data, encoding: .windowsCP1254)
                ?? String(data: data, encoding: .isoLatin1)
                ?? ""
            return SubtitleParser.parse(raw)
        } catch {
            return []
        }
    }

    private func updateSubtitleTexts(at time: TimeInterval) {
        let adjusted = time + subtitleDelaySeconds
        primarySubtitleText = primaryCues.isEmpty ? nil : SubtitleParser.activeText(in: primaryCues, at: adjusted)
        if dualSubPrefs.enabled {
            secondarySubtitleText = secondaryCues.isEmpty ? nil : SubtitleParser.activeText(in: secondaryCues, at: adjusted)
        } else {
            secondarySubtitleText = nil
        }
    }

    // MARK: - Engine Setup & Progress Persistence

    private func startEngine(url: URL, headers: [String: String]?, resumePositionMs: UInt64) {
        if activeEngine == .mpvKit {
            avPlayer.pause()
            isPlaying = true
            isBuffering = false
            return
        }

        var options: [String: Any] = [
            AVURLAssetPreferPreciseDurationAndTimingKey: false,
        ]
        if let headers, !headers.isEmpty {
            options["AVURLAssetHTTPHeaderFieldsKey"] = headers
        }
        let asset = AVURLAsset(url: url, options: options)
        let item = AVPlayerItem(asset: asset)
        item.preferredForwardBufferDuration = isLive ? 1.5 : 2.5
        item.canUseNetworkResourcesForLiveStreamingWhilePaused = true

        avPlayer.automaticallyWaitsToMinimizeStalling = false
        avPlayer.isMuted = isMuted

        statusObserver = item.observe(\.status, options: [.new]) { [weak self] item, _ in
            Task { @MainActor [weak self] in
                guard let self else { return }
                switch item.status {
                case .readyToPlay:
                    self.isBuffering = false
                    let dur = item.duration.seconds
                    if dur.isFinite && dur > 0 { self.duration = dur }
                    if resumePositionMs > 2000 && !self.isLive {
                        self.seek(to: Double(resumePositionMs) / 1000.0)
                    }
                    self.avPlayer.playImmediately(atRate: self.playbackRate)
                    self.isPlaying = true
                case .failed:
                    // Automatic fallback to MPVKit if AVPlayer fails and MPVKit is available
                    if self.preferredEngineMode == "auto" && MPVKitSurfaceView.isAvailable {
                        self.activeEngine = .mpvKit
                        self.isBuffering = false
                        self.isPlaying = true
                    } else {
                        self.isBuffering = false
                        self.errorMessage = item.error?.localizedDescription ?? "Playback failed"
                    }
                default:
                    break
                }
            }
        }

        avPlayer.replaceCurrentItem(with: item)
        avPlayer.playImmediately(atRate: playbackRate)
    }

    private func setupTimeObserver() {
        let interval = CMTime(seconds: 0.5, preferredTimescale: 600)
        timeObserverToken = avPlayer.addPeriodicTimeObserver(forInterval: interval, queue: .main) { [weak self] cmTime in
            Task { @MainActor [weak self] in
                guard let self else { return }
                let sec = cmTime.seconds
                guard sec.isFinite else { return }
                self.currentTime = sec
                if let dur = self.avPlayer.currentItem?.duration.seconds, dur.isFinite && dur > 0 {
                    self.duration = dur
                }
                self.updateSubtitleTexts(at: sec)
                if abs(sec - self.lastSavedProgressTime) >= 12 {
                    self.persistProgressIfNeeded(force: false)
                }
            }
        }
    }

    private func persistProgressIfNeeded(force: Bool) {
        guard !isLive, let media = activeMedia, let bridge = activeBridge, duration > 30 else { return }
        if !force && currentTime < 5 { return }
        lastSavedProgressTime = currentTime
        let progress = WatchProgressItem(
            pluginId: media.pluginId,
            nativeId: media.nativeId,
            episodeNativeId: activeEpisodeNativeId,
            title: title,
            episodeTitle: subtitle,
            seasonNumber: activeSeasonNumber,
            episodeNumber: activeEpisodeNumber,
            posterUrl: media.posterUrl,
            backdropUrl: media.backdropUrl,
            mediaType: media.mediaType,
            positionMs: UInt64(max(0, currentTime) * 1000),
            durationMs: UInt64(max(0, duration) * 1000)
        )
        Task {
            try? await bridge.recordProgress(progress)
        }
    }
}
