import Foundation

// MARK: - Core Engine Info & Preferences

struct EngineInfo: Codable, Equatable {
    var version: String = "0.7.21"
    var proxyBaseUrl: String = "http://127.0.0.1:0"
    var alwaysProxy: Bool = false
    var metadataEnabled: Bool = true
    var hasTmdbApiKey: Bool = false
    var hasSimklClientId: Bool = false
    var downloadDirectory: String = ""
    var installedPluginCount: Int = 0
}

struct ThemeColors: Codable, Equatable, Hashable {
    var bgBase: String
    var bgSurface: String
    var bgElevated: String
    var textPrimary: String
    var textMuted: String
    var accent: String
    var accentSecondary: String
    var border: String
    var success: String
    var warning: String
    var danger: String
}

struct ThemeSpec: Codable, Identifiable, Equatable, Hashable {
    var schemaVersion: Int = 1
    var id: String
    var name: String
    var author: String = "Vessel"
    var isDark: Bool = true
    var colors: ThemeColors
}

struct ContinueWatchingStyle: Codable, Equatable {
    var cardSize: String = "medium" // compact, medium, large
    var showProgressBar: Bool = true
    var showPercentageBadge: Bool = true
    var showEpisodeLabel: Bool = true
    var showTimeRemaining: Bool = true
    var cornerStyle: String = "rounded"
}

struct DualSubtitlePreferences: Codable, Equatable {
    var enabled: Bool = false
    var primaryLanguage: String = "tr"
    var secondaryLanguage: String = "en"
    var secondaryPosition: String = "top" // top, bottom_stacked
    var fontScale: Double = 1.0
    var secondaryOpacity: Double = 0.85
}

struct SubtitleStylePreferences: Codable, Equatable {
    var fontSizePx: Double = 24
    var fontFamily: String = "system"     // system, serif, monospace, rounded
    var textColor: String = "#ffffff"
    var backgroundColor: String = "#080a10"
    var backgroundOpacity: Double = 70    // 0...100
    var boxCornerRadiusPx: Double = 8     // 0...24
    var boxPaddingXPx: Double = 12        // 0...32
    var boxPaddingYPx: Double = 6         // 0...20
    var outlineStyle: String = "outline"  // outline, shadow, box, none
    var outlineSizePx: Double = 2         // 0...8
    var outlineColor: String = "#000000"
    var shadowBlurPx: Double = 4          // 0...16
    var shadowOpacity: Double = 80        // 0...100
    var letterSpacingPct: Double = 0      // -5...20
    var lineHeightPct: Double = 125       // 100...180
    var bottomOffsetPx: Double = 42       // 12...120
    var bold: Bool = true
}

struct EpisodeSubscription: Codable, Equatable, Identifiable {
    var pluginId: String
    var nativeId: String
    var title: String
    var posterUrl: String?
    var knownEpisodeCount: Int = 0
    var lastSeason: Int = 0
    var lastEpisode: Int = 0
    var lastCheckedEpochMs: Int64 = 0
    var enabled: Bool = true

    var id: String { "\(pluginId)::\(nativeId)" }
}

struct NewEpisodeAlert: Codable, Equatable, Identifiable {
    var pluginId: String
    var nativeId: String
    var title: String
    var posterUrl: String?
    var previousEpisodeCount: Int = 0
    var currentEpisodeCount: Int = 0
    var newEpisodeCount: Int = 1
    var latestSeason: Int = 0
    var latestEpisode: Int = 0
    var latestEpisodeTitle: String?
    var detectedAtEpochMs: Int64 = 0

    var id: String { "\(pluginId)::\(nativeId)::\(latestSeason):\(latestEpisode)" }
}

/// Full macOS/iPadOS touchpad & right-click gesture customization preferences.
struct TouchpadPreferences: Codable, Equatable {
    var naturalScroll: Bool = false
    var rightClickContextMenus: Bool = true
    var scrollSensitivity: Double = 1.0           // 0.5 ... 2.0
    var twoFingerHorizontal: String = "seek"      // seek, volume, navigate, none
    var twoFingerVertical: String = "volume"      // volume, seek, none
    var threeFingerTap: String = "play_pause"     // play_pause, mute, toggle_fullscreen, toggle_hud, toggle_drawer, aspect_ratio, back, none
    var threeFingerSwipeLeft: String = "back"     // back, next_episode, seek_back, drawer, none
    var threeFingerSwipeRight: String = "forward" // forward, prev_episode, seek_forward, drawer, none
    var threeFingerSwipeUp: String = "fullscreen" // fullscreen, mini_player, volume_up, none
    var threeFingerSwipeDown: String = "mini_player" // mini_player, exit_fullscreen, volume_down, none
    var fourFingerTap: String = "toggle_fullscreen" // toggle_fullscreen, play_pause, mute, search, mini_player, none
    var fourFingerSwipeHorizontal: String = "switch_tab" // switch_tab, next_prev_episode, none
    var pinchGesture: String = "aspect_ratio"     // aspect_ratio, fullscreen, none
}

struct LinkedSourceModel: Codable, Identifiable, Equatable, Hashable {
    var pluginId: String
    var pluginName: String?
    var nativeId: String
    var title: String
    var posterUrl: String?

    var id: String { "\(pluginId)::\(nativeId)" }
}

struct UiPreferences: Codable, Equatable {
    var themeId: String = "catppuccin-mocha"
    var language: String = "tr"
    var startupTab: String = "home"            // home, live_tv, search, library
    var navPosition: String = "left"           // left, right
    var sidebarCompact: Bool = false
    var hiddenNavModules: [String] = []        // liveTv, downloads, library, extensions
    var hiddenHomePluginIds: [String] = []     // plugins hidden from Home shelves
    var hiddenHomeSectionIds: [String] = []    // individual catalog/shelf IDs hidden from Home
    var homeSectionOrder: [String] = []        // ordered catalog/shelf IDs
    var heroPluginIds: [String] = []           // plugins chosen specifically for Home Hero (empty = all)
    var homeSectionViewMode: String = "rail"   // rail, grid, compact_list
    var liveTvViewMode: String = "grid"        // grid, compact_list
    var liveTvShowCategories: Bool = true
    var liveTvShowLogos: Bool = true
    var density: String = "comfortable"        // compact, comfortable, spacious
    var cornerStyle: String = "rounded"        // sharp, rounded, pill
    var fontScalePercent: Double = 100         // 85...125
    var reducedMotion: Bool = false
    var heroBannerMode: String = "full"        // full, compact, hidden
    var cardSize: String = "medium"            // compact, medium, large
    var cardAspectRatio: String = "poster_2x3" // poster_2x3, portrait_3x4, wide_16x9, square
    var showRatingChip: Bool = true
    var showPluginBadge: Bool = false
    var episodeLayout: String = "detailed"     // detailed, compact, grid
    var spoilerFreeEpisodes: Bool = false
    var playerEngine: String = "auto"          // auto, avplayer, mpvkit
    var playerUiStyle: String = "custom"       // custom, system
    var playClickBehavior: String = "ask"      // ask, quick
    var autoNextDelaySecs: Int = 10
    var watchedThresholdPercent: Int = 90
    var showLiveControlBar: Bool = true
    var naturalTouchpadScroll: Bool = false
    var touchpad: TouchpadPreferences = TouchpadPreferences()
    var continueWatching: ContinueWatchingStyle = ContinueWatchingStyle()
    var subtitleStyle: SubtitleStylePreferences = SubtitleStylePreferences()
    var dualSubtitles: DualSubtitlePreferences = DualSubtitlePreferences()

    init() {}

    init(from decoder: Decoder) throws {
        let c = try decoder.container(keyedBy: CodingKeys.self)
        let d = UiPreferences()
        themeId = (try? c.decodeIfPresent(String.self, forKey: .themeId)) ?? d.themeId
        language = (try? c.decodeIfPresent(String.self, forKey: .language)) ?? d.language
        startupTab = (try? c.decodeIfPresent(String.self, forKey: .startupTab)) ?? d.startupTab
        navPosition = (try? c.decodeIfPresent(String.self, forKey: .navPosition)) ?? d.navPosition
        sidebarCompact = (try? c.decodeIfPresent(Bool.self, forKey: .sidebarCompact)) ?? d.sidebarCompact
        hiddenNavModules = (try? c.decodeIfPresent([String].self, forKey: .hiddenNavModules)) ?? d.hiddenNavModules
        hiddenHomePluginIds = (try? c.decodeIfPresent([String].self, forKey: .hiddenHomePluginIds)) ?? d.hiddenHomePluginIds
        hiddenHomeSectionIds = (try? c.decodeIfPresent([String].self, forKey: .hiddenHomeSectionIds)) ?? d.hiddenHomeSectionIds
        homeSectionOrder = (try? c.decodeIfPresent([String].self, forKey: .homeSectionOrder)) ?? d.homeSectionOrder
        heroPluginIds = (try? c.decodeIfPresent([String].self, forKey: .heroPluginIds)) ?? d.heroPluginIds
        homeSectionViewMode = (try? c.decodeIfPresent(String.self, forKey: .homeSectionViewMode)) ?? d.homeSectionViewMode
        liveTvViewMode = (try? c.decodeIfPresent(String.self, forKey: .liveTvViewMode)) ?? d.liveTvViewMode
        liveTvShowCategories = (try? c.decodeIfPresent(Bool.self, forKey: .liveTvShowCategories)) ?? d.liveTvShowCategories
        liveTvShowLogos = (try? c.decodeIfPresent(Bool.self, forKey: .liveTvShowLogos)) ?? d.liveTvShowLogos
        density = (try? c.decodeIfPresent(String.self, forKey: .density)) ?? d.density
        cornerStyle = (try? c.decodeIfPresent(String.self, forKey: .cornerStyle)) ?? d.cornerStyle
        fontScalePercent = (try? c.decodeIfPresent(Double.self, forKey: .fontScalePercent)) ?? d.fontScalePercent
        reducedMotion = (try? c.decodeIfPresent(Bool.self, forKey: .reducedMotion)) ?? d.reducedMotion
        heroBannerMode = (try? c.decodeIfPresent(String.self, forKey: .heroBannerMode)) ?? d.heroBannerMode
        cardSize = (try? c.decodeIfPresent(String.self, forKey: .cardSize)) ?? d.cardSize
        cardAspectRatio = (try? c.decodeIfPresent(String.self, forKey: .cardAspectRatio)) ?? d.cardAspectRatio
        showRatingChip = (try? c.decodeIfPresent(Bool.self, forKey: .showRatingChip)) ?? d.showRatingChip
        showPluginBadge = (try? c.decodeIfPresent(Bool.self, forKey: .showPluginBadge)) ?? d.showPluginBadge
        episodeLayout = (try? c.decodeIfPresent(String.self, forKey: .episodeLayout)) ?? d.episodeLayout
        spoilerFreeEpisodes = (try? c.decodeIfPresent(Bool.self, forKey: .spoilerFreeEpisodes)) ?? d.spoilerFreeEpisodes
        playerEngine = (try? c.decodeIfPresent(String.self, forKey: .playerEngine)) ?? d.playerEngine
        playerUiStyle = (try? c.decodeIfPresent(String.self, forKey: .playerUiStyle)) ?? d.playerUiStyle
        playClickBehavior = (try? c.decodeIfPresent(String.self, forKey: .playClickBehavior)) ?? d.playClickBehavior
        autoNextDelaySecs = (try? c.decodeIfPresent(Int.self, forKey: .autoNextDelaySecs)) ?? d.autoNextDelaySecs
        watchedThresholdPercent = (try? c.decodeIfPresent(Int.self, forKey: .watchedThresholdPercent)) ?? d.watchedThresholdPercent
        showLiveControlBar = (try? c.decodeIfPresent(Bool.self, forKey: .showLiveControlBar)) ?? d.showLiveControlBar
        naturalTouchpadScroll = (try? c.decodeIfPresent(Bool.self, forKey: .naturalTouchpadScroll)) ?? d.naturalTouchpadScroll
        touchpad = (try? c.decodeIfPresent(TouchpadPreferences.self, forKey: .touchpad)) ?? d.touchpad
        continueWatching = (try? c.decodeIfPresent(ContinueWatchingStyle.self, forKey: .continueWatching)) ?? d.continueWatching
        subtitleStyle = (try? c.decodeIfPresent(SubtitleStylePreferences.self, forKey: .subtitleStyle)) ?? d.subtitleStyle
        dualSubtitles = (try? c.decodeIfPresent(DualSubtitlePreferences.self, forKey: .dualSubtitles)) ?? d.dualSubtitles
    }
}

// MARK: - Media Catalog, Details & Streams

struct ExternalIds: Codable, Equatable, Hashable {
    var imdbId: String?
    var tmdbId: String?
    var anilistId: String?
    var malId: String?
    var tvdbId: String?
}

struct MediaItem: Codable, Identifiable, Equatable, Hashable {
    var pluginId: String
    var nativeId: String
    var title: String
    var mediaType: String // movie, series, live
    var posterUrl: String?
    var backdropUrl: String?
    var year: Int?
    var rating: Double?
    var overview: String?
    var isAnime: Bool?
    var externalIds: ExternalIds?

    var id: String { "\(pluginId)::\(nativeId)" }
}

struct HomeSection: Codable, Identifiable, Equatable {
    var id: String
    var pluginId: String
    var pluginName: String?
    var title: String
    var items: [MediaItem]
    var hasMore: Bool?
}

struct EpisodeItem: Codable, Identifiable, Equatable, Hashable {
    var nativeId: String
    var seasonNumber: Int
    var episodeNumber: Int
    var title: String?
    var overview: String?
    var thumbnailUrl: String?
    var airDate: String?
    var durationMinutes: Int?

    var id: String { "\(seasonNumber)x\(episodeNumber)::\(nativeId)" }
}

struct SeasonItem: Codable, Identifiable, Equatable, Hashable {
    var seasonNumber: Int
    var name: String?
    var episodes: [EpisodeItem]

    var id: Int { seasonNumber }
}

struct MediaDetails: Codable, Identifiable, Equatable {
    var pluginId: String
    var nativeId: String
    var title: String
    var originalTitle: String? = nil
    var mediaType: String
    var isAnime: Bool? = nil
    var posterUrl: String?
    var backdropUrl: String?
    var trailerUrl: String? = nil
    var status: String? = nil
    var overview: String?
    var year: Int?
    var rating: Double?
    var genres: [String]?
    var cast: [String]?
    var seasons: [SeasonItem]?
    var externalIds: ExternalIds?

    var id: String { "\(pluginId)::\(nativeId)" }
}

struct StreamSubtitle: Codable, Identifiable, Equatable, Hashable {
    var url: String
    var language: String
    var label: String
    var format: String?

    var id: String { "\(language)::\(url)" }
}

struct StreamCandidate: Codable, Identifiable, Equatable, Hashable {
    var url: String
    var label: String
    var quality: String?
    var format: String? // hls, mp4, mkv, dash
    var headers: [String: String]?
    var flags: [String]?
    var subtitles: [StreamSubtitle]?
    var isLive: Bool?
    var pluginId: String?

    var id: String { "\(label)::\(url)" }

    var requiresMpvKit: Bool {
        let lowerUrl = url.lowercased()
        let lowerFmt = (format ?? "").lowercased()
        if lowerFmt == "mkv" || lowerUrl.contains(".mkv") { return true }
        if lowerUrl.contains(".avi") || lowerUrl.contains(".flv") { return true }
        if let subs = subtitles, subs.contains(where: {
            let f = ($0.format ?? $0.url).lowercased()
            return f.contains(".ass") || f.contains(".ssa") || f == "ass" || f == "ssa"
        }) {
            return true
        }
        return false
    }
}

struct CrossSourceMatch: Codable, Identifiable, Equatable {
    var pluginId: String
    var pluginName: String
    var nativeId: String
    var title: String
    var year: Int?
    var posterUrl: String?
    var mediaType: String
    var confidence: Double?

    var id: String { "\(pluginId)::\(nativeId)" }
}

struct SkipSegment: Codable, Identifiable, Equatable {
    var kind: String // intro, outro, recap
    var startMs: UInt64
    var endMs: UInt64

    var id: String { "\(kind)-\(startMs)-\(endMs)" }
}

// MARK: - Progress, Library & Downloads

struct WatchProgressItem: Codable, Identifiable, Equatable {
    var pluginId: String
    var nativeId: String
    var episodeNativeId: String?
    var title: String
    var episodeTitle: String?
    var seasonNumber: Int?
    var episodeNumber: Int?
    var posterUrl: String?
    var backdropUrl: String?
    var mediaType: String
    var positionMs: UInt64
    var durationMs: UInt64
    var updatedAt: Int64?

    var id: String { "\(pluginId)::\(nativeId)::\(episodeNativeId ?? "movie")" }

    var progressRatio: Double {
        guard durationMs > 0 else { return 0 }
        return min(1.0, max(0.0, Double(positionMs) / Double(durationMs)))
    }

    var remainingMinutes: Int {
        guard durationMs > positionMs else { return 0 }
        return Int((durationMs - positionMs) / 60_000)
    }
}

struct LibraryItemModel: Codable, Identifiable, Equatable {
    var pluginId: String
    var nativeId: String
    var title: String
    var mediaType: String
    var status: String // watching, completed, plan_to_watch, dropped, on_hold
    var posterUrl: String?
    var backdropUrl: String?
    var year: Int?
    var rating: Double?
    var updatedAt: Int64?

    var id: String { "\(pluginId)::\(nativeId)" }
}

struct LibraryStats: Codable, Equatable {
    var totalItems: Int = 0
    var watching: Int = 0
    var completed: Int = 0
    var planToWatch: Int = 0
    var totalWatchMinutes: Int = 0
}

struct DownloadItemModel: Codable, Identifiable, Equatable {
    var id: String
    var pluginId: String
    var nativeId: String
    var title: String
    var subtitle: String?
    var posterUrl: String?
    var status: String // queued, downloading, paused, completed, failed
    var progress: Double
    var downloadedBytes: UInt64
    var totalBytes: UInt64?
    var localPath: String?
    var errorMessage: String?
}

// MARK: - Live TV / IPTV

struct IptvProfileModel: Codable, Identifiable, Equatable {
    var id: String
    var name: String
    var kind: String // m3u, xtream
    var url: String
    var username: String?
    var epgUrl: String?
    var channelCount: Int?
    var lastSyncedAt: Int64?
}

struct IptvChannelModel: Codable, Identifiable, Equatable {
    var id: Int64
    var profileId: String
    var name: String
    var groupTitle: String?
    var logoUrl: String?
    var streamUrl: String
    var tvgId: String?
    var isFavorite: Bool
}

struct EpgNowNext: Codable, Equatable {
    var nowTitle: String?
    var nowStart: Int64?
    var nowEnd: Int64?
    var nextTitle: String?
}

// MARK: - Plugins & Shortcode Store

struct SettingSelectOption: Codable, Equatable, Hashable {
    var label: String
    var value: String
}

struct PluginSettingField: Codable, Identifiable, Equatable {
    var key: String
    var label: String
    var kind: String // text, password, toggle, select, number
    var description: String?
    var defaultValue: String?
    var options: [String]?

    var id: String { key }
}

struct ResolvedRepoPlugin: Identifiable, Equatable {
    var id: String
    var name: String
    var version: String
    var description: String?
    var iconUrl: String?
    var installTarget: String
}

struct ResolvedSourceResult: Equatable {
    var isRepository: Bool
    var repoId: String?
    var name: String
    var description: String?
    var resolvedUrl: String
    var badge: String
    var plugins: [ResolvedRepoPlugin]
}

struct InstalledPlugin: Codable, Identifiable, Equatable {
    var id: String
    var name: String
    var version: String
    var description: String?
    var author: String?
    var icon: String?
    var language: String?
    var contentTypes: [String]?
    var capabilities: [String]?
    var domains: [String]?
    var enabled: Bool
    var isBuiltin: Bool?
    var repoId: String?
    var repoIconUrl: String?
    var repoUrl: String?
    var settingsSchema: [PluginSettingField]?
}

struct InstallProgressState: Equatable {
    var sourceName: String
    var completed: Int
    var total: Int
    var currentPluginName: String
}

struct ShortcodeStorePluginPreview: Codable, Identifiable, Equatable {
    var id: String
    var name: String
    var description: String?
    var icon: String?
    var version: String?
    var contentTypes: [String]?
}

struct ShortcodeStoreEntry: Codable, Identifiable, Equatable {
    var shortcode: String
    var name: String
    var description: String?
    var sourceUrl: String
    var trustBadge: String?
    var pluginCount: Int?
    var plugins: [ShortcodeStorePluginPreview]?

    var id: String { shortcode }
}

// MARK: - Debrid, Trackers & Cloud Sync

struct DebridOverview: Codable, Equatable {
    var realDebridConnected: Bool = false
    var torBoxConnected: Bool = false
    var allDebridConnected: Bool = false
    var autoResolveEnabled: Bool = true
    var preferredProvider: String?
}

struct TrackerAccountModel: Codable, Identifiable, Equatable {
    var provider: String // simkl, trakt, anilist, mal, kitsu
    var connected: Bool
    var username: String?
    var autoScrobble: Bool
    var lastSyncedAt: Int64?

    var id: String { provider }
}

struct CloudSyncStatusModel: Codable, Equatable {
    var vesselCloudConnected: Bool = false
    var googleDriveConnected: Bool = false
    var autoSyncEnabled: Bool = false
    var lastSyncedAt: Int64?
    var lastError: String?
}

// MARK: - Domain Permission Prompt

struct DomainPermissionRequest: Identifiable, Equatable {
    var id: String { "\(pluginId)::\(domain)" }
    var pluginId: String
    var pluginName: String
    var domain: String
    var message: String
}

// MARK: - Shortcuts, Automations & Player Profiles

struct AppleAutomationCondition: Identifiable, Codable, Equatable {
    var id: String = UUID().uuidString
    var type: String // media_type_is, plugin_is, subtitles_enabled, content_language, audio_language, subtitle_language, time_range, network_type
    var stringValue: String = ""
    var boolValue: Bool = true
    var intValue: Int = 22
    var intEndValue: Int = 7
}

struct AppleAutomationAction: Identifiable, Codable, Equatable {
    var id: String = UUID().uuidString
    var type: String // set_brightness, set_device_brightness, set_volume, set_playback_speed, set_aspect_mode, set_subtitles_enabled, set_subtitle_language, set_audio_language, apply_player_profile, show_notification
    var intValue: Int = 50
    var floatValue: Double = 1.0
    var boolValue: Bool = true
    var stringValue: String = ""
}

struct AppleAutomationRule: Identifiable, Codable, Equatable {
    var id: String = UUID().uuidString
    var name: String
    var enabled: Bool = true
    var triggerType: String = "playback_start"
    var conditionLogic: String = "all"
    var conditions: [AppleAutomationCondition] = []
    var actions: [AppleAutomationAction] = []
}

struct ApplePlayerProfileSettings: Codable, Equatable {
    var brightnessPercent: Int? = nil // -100...100
    var useDeviceBrightness: Bool? = nil
    var volumePercent: Int? = nil // 0...100
    var playbackSpeed: Double? = nil
    var aspectMode: String? = nil
    var subtitlesEnabled: Bool? = nil
    var preferredSubtitleLanguage: String? = nil
    var preferredSubtitleSource: String? = nil
    var preferredAudioLanguage: String? = nil
    var subtitleFontSizePx: Int? = nil
    var subtitleBold: Bool? = nil
    var autoPlayNext: Bool? = nil
}

struct ApplePlayerProfile: Identifiable, Codable, Equatable {
    var id: String = UUID().uuidString
    var name: String
    var enabled: Bool = true
    var conditionLogic: String = "all"
    var conditions: [AppleAutomationCondition] = []
    var settings: ApplePlayerProfileSettings = ApplePlayerProfileSettings()
}
