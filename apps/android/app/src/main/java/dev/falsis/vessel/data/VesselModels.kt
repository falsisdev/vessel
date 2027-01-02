package dev.falsis.vessel.data

import androidx.compose.runtime.Immutable
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

@Immutable
@Serializable
data class MediaRef(
    val pluginId: String,
    val nativeId: String,
)

@Serializable
data class ExternalIds(
    val anilist: Long? = null,
    val mal: Long? = null,
    val tmdb: Long? = null,
    val imdb: String? = null,
    val tvdb: Long? = null,
    val kitsu: Long? = null,
    val simkl: Long? = null,
)

@Immutable
@Serializable
data class MediaSummary(
    val nativeId: String,
    val pluginId: String? = null,
    val type: String = "series",
    val isAnime: Boolean = false,
    val title: String,
    val originalTitle: String? = null,
    val year: Int? = null,
    val poster: String? = null,
    val backdrop: String? = null,
    val logo: String? = null,
    val rating: Float? = null,
    val externalIds: ExternalIds? = null,
)

@Immutable
@Serializable
data class SeasonSummary(
    val id: String,
    val season: Int,
    val title: String? = null,
    val episodeCount: Int? = null,
    val poster: String? = null,
)

@Immutable
@Serializable
data class Episode(
    val streamId: String,
    val season: Int,
    val episode: Int,
    val absoluteEpisode: Int? = null,
    val title: String? = null,
    val overview: String? = null,
    val thumbnail: String? = null,
    val airDate: String? = null,
    val tags: List<String> = emptyList(),
)

@Immutable
@Serializable
data class MediaDetail(
    val nativeId: String,
    val pluginId: String? = null,
    val type: String = "series",
    val isAnime: Boolean = false,
    val title: String,
    val originalTitle: String? = null,
    val year: Int? = null,
    val synopsis: String? = null,
    val poster: String? = null,
    val backdrop: String? = null,
    val logo: String? = null,
    val trailerUrl: String? = null,
    val genres: List<String> = emptyList(),
    val rating: Float? = null,
    val status: String? = null,
    val contentRating: String = "sfw",
    val externalIds: ExternalIds = ExternalIds(),
    val seasons: List<SeasonSummary>? = null,
    val episodes: List<Episode> = emptyList(),
)

@Serializable
data class SubtitleSource(
    val kind: String = "url",
    val url: String? = null,
    val headers: Map<String, String> = emptyMap(),
    val content: String? = null,
)

@Serializable
data class SubtitleTrack(
    val id: String? = null,
    val source: SubtitleSource,
    val lang: String,
    val label: String,
    val format: String = "vtt",
    val isDefault: Boolean = false,
)

@Serializable
data class SkipSegment(
    val type: String,
    val startMs: Long,
    val endMs: Long? = null,
    val source: String? = null,
    val confidence: Int? = null,
)

@Serializable
data class StreamCandidate(
    val url: String,
    val kind: String = "auto",
    val quality: String? = null,
    val label: String,
    val language: String? = null,
    val audioType: String? = null,
    val priority: Int? = null,
    val isDefault: Boolean = false,
    val flags: List<String> = emptyList(),
    val headers: Map<String, String> = emptyMap(),
    val needsExtractor: Boolean = false,
    val subtitles: List<SubtitleTrack> = emptyList(),
    val skipSegments: List<SkipSegment> = emptyList(),
    val pluginId: String? = null,
    val pluginName: String? = null,
    val torrent: TorrentMeta? = null,
    val debridCache: DebridCacheInfo? = null,
)

@Serializable
data class MetadataSearchHit(
    val canonicalId: String,
    val provider: String,
    val title: String,
    val originalTitle: String? = null,
    val year: Int? = null,
    val mediaType: String? = null,
    val poster: String? = null,
    val synopsis: String? = null,
    val externalIds: ExternalIds = ExternalIds(),
)

@Serializable
data class MetadataSearchResponse(
    val hits: List<MetadataSearchHit> = emptyList(),
    val notes: List<String> = emptyList(),
)

@Serializable
data class LinkedMediaSource(
    val pluginId: String,
    val pluginName: String? = null,
    val nativeId: String,
    val title: String,
    val poster: String? = null,
    val excluded: Boolean = false,
)

@Serializable
data class SearchPageResult(
    val items: List<MediaSummary> = emptyList(),
    val hasMore: Boolean = false,
)

@Serializable
data class StreamResult(
    val streams: List<StreamCandidate> = emptyList(),
    val subtitles: List<SubtitleTrack> = emptyList(),
    val skipSegments: List<SkipSegment> = emptyList(),
)

@Serializable
data class HomeSection(
    val id: String,
    val title: String,
    val layout: String = "poster",
    val items: List<MediaSummary> = emptyList(),
)

@Serializable
data class HomeShelfResult(
    val pluginId: String,
    val pluginName: String,
    val sections: List<HomeSection> = emptyList(),
    val error: String? = null,
)

@Serializable
data class PlaybackProgress(
    val media: MediaRef,
    val streamId: String,
    val canonicalId: String? = null,
    val season: Int,
    val episode: Int,
    val absoluteEpisode: Int? = null,
    val title: String? = null,
    val posterUrl: String? = null,
    val backdropUrl: String? = null,
    val episodeTitle: String? = null,
    val positionMs: Long,
    val durationMs: Long,
    val completed: Boolean = false,
    val lastWatchedAt: String = "",
)

@Serializable
data class ContinueWatchingEntry(
    val media: MediaRef,
    val title: String,
    val poster: String? = null,
    val backdrop: String? = null,
    val mediaType: String = "series",
    val streamId: String,
    val canonicalId: String? = null,
    val season: Int,
    val episode: Int,
    val absoluteEpisode: Int? = null,
    val episodeTitle: String? = null,
    val positionMs: Long,
    val durationMs: Long,
    val completed: Boolean = false,
    val lastWatchedAt: String = "",
) {
    val progress: PlaybackProgress
        get() = PlaybackProgress(
            media = media,
            streamId = streamId,
            canonicalId = canonicalId,
            season = season,
            episode = episode,
            absoluteEpisode = absoluteEpisode,
            title = title,
            posterUrl = poster,
            backdropUrl = backdrop,
            episodeTitle = episodeTitle,
            positionMs = positionMs,
            durationMs = durationMs,
            completed = completed,
            lastWatchedAt = lastWatchedAt,
        )
}

@Serializable
data class LibraryItem(
    val media: MediaRef,
    val canonicalId: String? = null,
    val mediaType: String = "series",
    val isAnime: Boolean = false,
    val title: String,
    val posterUrl: String? = null,
    val year: Int? = null,
    val status: String = "watching",
    val addedAt: String = "",
    val updatedAt: String = "",
)

@Serializable
data class StoredDownload(
    val id: String,
    val pluginId: String,
    val nativeId: String,
    val title: String,
    val season: Int? = null,
    val episode: Int? = null,
    val streamLabel: String? = null,
    val kind: String = "hls",
    val sourceUrl: String = "",
    val localDir: String = "",
    val localMediaPath: String? = null,
    val localPath: String = "",
    val status: String = "queued",
    val bytesDownloaded: Long = 0,
    val totalBytes: Long? = null,
    val segmentsDone: Int = 0,
    val segmentsTotal: Int = 0,
    val queueOrder: Int = 0,
    val subtitles: List<SubtitleTrack> = emptyList(),
    @SerialName("errorMsg")
    val errorMessage: String? = null,
    val createdAt: String = "",
    val updatedAt: String = "",
)

@Serializable
data class LocalPlaybackBundle(
    val downloadId: String,
    val url: String,
    val kind: String = "hls",
    val subtitles: List<SubtitleTrack> = emptyList(),
)

@Serializable
data class PluginSettingOption(
    val value: String = "",
    val label: String = "",
)

@Serializable
data class PluginSettingField(
    val key: String,
    val label: String,
    val type: String,
    val required: Boolean = false,
    val placeholder: String? = null,
    val default: JsonElement? = null,
    val options: List<PluginSettingOption> = emptyList(),
)

@Serializable
data class PluginUiModuleDecl(
    val id: String = "",
    val slot: String = "",
    val title: String? = null,
)

@Serializable
data class PluginManifest(
    val schemaVersion: Int = 1,
    val id: String,
    val name: String,
    val version: String,
    val author: String? = null,
    val description: String? = null,
    val entry: String = "index.ts",
    val icon: String? = null,
    val capabilities: List<String> = emptyList(),
    val contentTypes: List<String> = emptyList(),
    val languages: List<String> = emptyList(),
    val domains: List<String> = emptyList(),
    val settingsSchema: List<PluginSettingField> = emptyList(),
    val configureUrl: String? = null,
    val uiModules: List<PluginUiModuleDecl> = emptyList(),
    val titlesIntegration: String = "auto",
)

@Serializable
data class PluginListEntry(
    val manifest: PluginManifest,
    val repoId: String? = null,
    val repoIconUrl: String? = null,
    val sourceType: String = "local",
    val sourceUrl: String? = null,
    val localPath: String = "",
    val sha256: String? = null,
    val enabled: Boolean = true,
    val allowDynamicDomains: Boolean = false,
    val allowedDomains: List<String> = emptyList(),
    val lastLatencyMs: Long? = null,
    val lastHealthStatus: String? = null,
    val lastHealthError: String? = null,
)

@Serializable
data class PluginUpdateInfo(
    val pluginId: String,
    val currentVersion: String,
    val latestVersion: String? = null,
    val updateAvailable: Boolean = false,
    val sourceUrl: String? = null,
    val error: String? = null,
)

@Serializable
data class UpdatePluginResult(
    val pluginId: String,
    val badge: String,
    val version: String,
)

@Serializable
data class BatchUpdateFailure(
    val pluginId: String,
    val error: String,
)

@Serializable
data class BatchUpdateResult(
    val checked: Int = 0,
    val updated: List<UpdatePluginResult> = emptyList(),
    val failed: List<BatchUpdateFailure> = emptyList(),
)

@Serializable
data class RepoPluginEntry(
    val id: String,
    val name: String,
    val version: String,
    val description: String? = null,
    val capabilities: List<String> = emptyList(),
    val contentTypes: List<String> = emptyList(),
    val languages: List<String> = emptyList(),
    val iconUrl: String? = null,
    val downloadUrl: String? = null,
    val sourcePath: String? = null,
)

@Serializable
data class RepoIndex(
    val schemaVersion: Int = 1,
    val id: String,
    val name: String,
    val description: String? = null,
    val author: String? = null,
    val iconUrl: String? = null,
    val plugins: List<RepoPluginEntry> = emptyList(),
)

@Serializable
data class ResolvedSource(
    val kind: String,
    val resolvedUrl: String,
    val badge: String = "community",
    val repo: RepoIndex? = null,
    val manifest: PluginManifest? = null,
    val sha256: String? = null,
)

@Serializable
data class InstallResult(
    val pluginId: String,
    val badge: String,
)

@Serializable
data class ThemeColors(
    val bgBase: String = "#1e1e2e",
    val bgSurface: String = "#181825",
    val bgElevated: String = "#313244",
    val textPrimary: String = "#cdd6f4",
    val textMuted: String = "#a6adc8",
    val accent: String = "#cba6f7",
    val accentSecondary: String = "#89b4fa",
    val border: String = "#45475a",
    val success: String = "#a6e3a1",
    val warning: String = "#f9e2af",
    val danger: String = "#f38ba8",
)

@Serializable
data class ThemeSpec(
    val schemaVersion: Int = 1,
    val id: String = "catppuccin-mocha",
    val name: String = "Catppuccin Mocha",
    val author: String = "Vessel",
    val isDark: Boolean = true,
    val colors: ThemeColors = ThemeColors(),
)

@Serializable
data class HomePreferences(
    val heroBanner: String = "full",
    val heroAutoPlayTrailer: Boolean = true,
    val sectionViewMode: String = "rail",
    val showContinueWatching: Boolean = true,
    val continueWatchingLimit: Int = 12,
    val showRecentIptv: Boolean = true,
    val hiddenSections: List<String> = emptyList(),
    val catalogOrder: List<String> = emptyList(),
    val selectedPlugins: List<String>? = null,
    val heroPlugins: List<String>? = null,
)

@Serializable
data class CardPreferences(
    val aspectRatio: String = "poster_2x3",
    val scalePercent: Int = 100,
    val showPluginBadge: Boolean = true,
    val showRating: Boolean = true,
    val showYear: Boolean = true,
    val showContentType: Boolean = true,
)

@Serializable
data class DetailsPreferences(
    val showBackdrop: Boolean = true,
    val autoPlayTrailer: Boolean = true,
    val episodeLayout: String = "grid_cards",
    val hideEpisodeThumbnails: Boolean = false,
    val hideEpisodeOverviews: Boolean = false,
)

@Serializable
data class PlaybackPreferences(
    val clickBehavior: String = "quick_start_best",
    val autoPlayNext: Boolean = true,
    val autoNextDelaySecs: Int = 10,
    val completionMode: String = "percent",
    val watchedThresholdPercent: Int = 90,
    val completionRemainingMinutes: Int = 2,
    val autoDeleteWatchedDownloads: Boolean = false,
    val downloadNotificationsEnabled: Boolean = true,
    val newEpisodeNotificationsEnabled: Boolean = true,
    val updateNotificationsEnabled: Boolean = true,
    val episodeCheckIntervalHours: Int = 6,
    val episodeCheckWifiOnly: Boolean = false,
    val quietHoursEnabled: Boolean = false,
    val quietHoursStart: String = "23:00",
    val quietHoursEnd: String = "08:00",
    val saveOfflineMetadata: Boolean = true,
    val androidPlayerEngine: String = "auto",
    val useDeviceBrightness: Boolean = false,
    val defaultAudioLanguage: String = "",
    val defaultSubtitleLanguage: String = "",
    val autoEnableSubtitles: Boolean = true,
    val skipIntroMode: String = "button",
    val skipRecapMode: String = "button",
    val skipCreditsMode: String = "button",
    val skipPreviewMode: String = "button",
    val seekStepSecs: Int = 10,
    val longPressSpeedX100: Int = 200,
    val rememberPlaybackSpeed: Boolean = false,
    val lastPlaybackSpeedX100: Int = 100,
    val defaultAspectRatio: String = "fit",
    val wifiMaxResolution: String = "auto",
    val mobileMaxResolution: String = "1080",
    val externalPlayer: String = "internal",
    val gestureBrightness: Boolean = true,
    val gestureVolume: Boolean = true,
    val gestureSeek: Boolean = true,
    val gestureDoubleTap: Boolean = true,
    val gesturePinch: Boolean = true,
    val autoPipEnabled: Boolean = true,
    val backgroundAudioEnabled: Boolean = false,
    val hwDecoding: String = "auto",
    val bufferProfile: String = "balanced",
    val audioBoostPct: Int = 100,
    val nightModeDrc: Boolean = false,
    val audioDelayMs: Int = 0,
    val audioPassthrough: Boolean = false,
    val tvFrameRateMatching: Boolean = false,
    val deinterlaceLiveTv: Boolean = true,
)

@Serializable
data class SubtitlePreferences(
    val fontSizePx: Int = 28,
    val fontFamily: String = "system-ui",
    val textColor: String = "#ffffff",
    val backgroundColor: String = "#080a10",
    val backgroundOpacity: Int = 72,
    val boxCornerRadiusPx: Int = 8,
    val boxPaddingXPx: Int = 12,
    val boxPaddingYPx: Int = 6,
    val outlineStyle: String = "outline",
    val outlineSizePx: Int = 2,
    val outlineColor: String = "#000000",
    val shadowBlurPx: Int = 4,
    val shadowOpacity: Int = 80,
    val letterSpacingPct: Int = 0,
    val lineHeightPct: Int = 112,
    val bottomOffsetPx: Int = 56,
    val bold: Boolean = false,
)

@Serializable
data class EpisodeSubscription(
    val pluginId: String = "",
    val nativeId: String = "",
    val title: String = "",
    val posterUrl: String? = null,
    val knownEpisodeCount: Int = 0,
    val lastSeason: Int = 0,
    val lastEpisode: Int = 0,
    val lastCheckedEpochMs: Long = 0L,
    val enabled: Boolean = true,
) {
    fun key(): String = "$pluginId::$nativeId"
}

@Serializable
data class NewEpisodeAlert(
    val pluginId: String,
    val nativeId: String,
    val title: String,
    val posterUrl: String? = null,
    val previousEpisodeCount: Int = 0,
    val currentEpisodeCount: Int = 0,
    val newEpisodeCount: Int = 1,
    val latestSeason: Int = 0,
    val latestEpisode: Int = 0,
    val latestEpisodeTitle: String? = null,
    val detectedAtEpochMs: Long = 0L,
)

@Serializable
data class FavoriteLiveChannel(
    val pluginId: String,
    val nativeId: String,
    val title: String,
    val poster: String? = null,
    val sectionTitle: String? = null,
)

@Serializable
data class LiveTvPreferences(
    val pluginOrder: List<String> = emptyList(),
    val sectionOrderByPlugin: Map<String, List<String>> = emptyMap(),
    val favoriteChannels: List<FavoriteLiveChannel> = emptyList(),
    val viewMode: String = "grid",
    val density: String = "comfortable",
    val columns: Int? = null,
    val showLogos: Boolean = true,
    val showCategories: Boolean = true,
    val logoStyle: String = "rounded",
    val cardAspect: String = "auto",
    val showChannelNumbers: Boolean = true,
    val showFavoritesBar: Boolean = true,
    val showSectionHeaders: Boolean = true,
    val showActionButtons: Boolean = true,
    val favoritesOnly: Boolean = false,
    val pluginFavoritesOnly: Boolean = false,
    val titleLines: Int = 1,
)

@Serializable
data class ShellPreferences(
    val layout: String = "expanded_sidebar",
    val mobileNavLayout: String = "floating_bottom",
    val mobileTopBarLayout: String = "standard",
    val mobileBottomTabs: List<String> = listOf("home", "discover", "library", "live_tv", "settings"),
    val tvNavLayout: String = "collapsed_rail",
    val startTab: String = "home",
    val androidDeviceMode: String = "auto",
    val density: String = "comfortable",
    val fontScalePercent: Int = 100,
    val cornerStyle: String = "rounded",
    val reducedMotion: Boolean = false,
)

@Serializable
data class LiveChannelStreamPref(
    val url: String = "",
    val label: String? = null,
    val index: Int = 0,
    val updatedAtEpochMs: Long = 0L,
)

@Serializable
data class ContinueWatchingStyle(
    val layout: String = "landscape_backdrop",
    val cardSize: String = "medium",
    val progressStyle: String = "thin_line",
    val showEpisodeCode: Boolean = true,
    val showRemainingTime: Boolean = true,
    val showPluginBadge: Boolean = true,
    val showQuickPlayIcon: Boolean = true,
)

@Serializable
data class DualSubtitlePreferences(
    val enabled: Boolean = false,
    val primaryPosition: String = "bottom",
    val secondaryPosition: String = "top",
    val secondaryFontScalePct: Int = 88,
    val secondaryTextColor: String = "#f9e2af",
    val secondaryBackgroundOpacity: Int = 68,
)

@Serializable
data class ShortcodeStorePluginPreview(
    val id: String,
    val name: String,
    val description: String? = null,
    val iconUrl: String? = null,
    val contentTypes: List<String> = emptyList(),
    val installed: Boolean = false,
)

@Serializable
data class ShortcodeStoreEntry(
    val targetSource: String,
    val resolvedUrl: String,
    val shortcodes: List<String>,
    val primaryShortcode: String,
    val targetKind: String = "repository",
    val name: String,
    val description: String? = null,
    val author: String? = null,
    val iconUrl: String? = null,
    val trustBadge: String = "community",
    val pluginCount: Int = 0,
    val installedCount: Int = 0,
    val contentTypes: List<String> = emptyList(),
    val pluginsPreview: List<ShortcodeStorePluginPreview> = emptyList(),
    val reachable: Boolean = true,
)

@Serializable
data class CrossSourceMatch(
    val pluginId: String,
    val pluginName: String,
    val pluginIconUrl: String? = null,
    val nativeId: String,
    val matchedTitle: String,
    val year: Int? = null,
    val poster: String? = null,
    val score: Int = 0,
    val confidence: String = "needs_review",
    val matchReason: String? = null,
)

@Serializable
data class CrossSourcePreferences(
    val enabled: Boolean = true,
    val preMatchOnDetails: Boolean = true,
    val pinTitlesContainerFirst: Boolean = true,
    val pluginOverrides: Map<String, String> = emptyMap(),
    val disabledPluginIds: List<String> = emptyList(),
)

@Serializable
data class UiPreferences(
    val shell: ShellPreferences = ShellPreferences(),
    val home: HomePreferences = HomePreferences(),
    val cards: CardPreferences = CardPreferences(),
    val details: DetailsPreferences = DetailsPreferences(),
    val playback: PlaybackPreferences = PlaybackPreferences(),
    val subtitles: SubtitlePreferences = SubtitlePreferences(),
    val liveTv: LiveTvPreferences = LiveTvPreferences(),
    val continueWatchingStyle: ContinueWatchingStyle = ContinueWatchingStyle(),
    val dualSubtitle: DualSubtitlePreferences = DualSubtitlePreferences(),
    val searchHistory: List<String> = emptyList(),
    val searchPluginOrder: List<String> = emptyList(),
    val searchExcludedPluginIds: List<String> = emptyList(),
    val showSearchTrends: Boolean = true,
    val discover: DiscoverPreferences = DiscoverPreferences(),
    val crossSource: CrossSourcePreferences = CrossSourcePreferences(),
)

@Serializable
data class DiscoverPreferences(
    val showSpotlight: Boolean = true,
    val showBento: Boolean = true,
    val showTop10: Boolean = true,
    val showCatalogMosaics: Boolean = true,
    val showRoulette: Boolean = true,
    val showPluginWidgets: Boolean = true,
    val showInNav: Boolean = true,
    val showSearchBar: Boolean = true,
)

@Serializable
data class EngineInfo(
    val rootDir: String,
    val downloadsDir: String,
    val pluginsDir: String,
    val themesDir: String,
    val localesDir: String,
    val backupsDir: String,
    val proxyBaseUrl: String,
    val alwaysProxy: Boolean = false,
    val metadataEnabled: Boolean = true,
)

@Serializable
data class StoredIptvProfile(
    val id: String,
    val name: String,
    val kind: String = "m3u",
    val serverUrl: String,
    val username: String? = null,
    val epgUrl: String? = null,
    val userAgent: String? = null,
    val lastSyncedAt: String? = null,
)

@Serializable
data class StoredIptvChannel(
    val id: Long,
    val profileId: String,
    val streamId: String = "",
    val tvgId: String? = null,
    val name: String,
    val groupTitle: String? = null,
    val logoUrl: String? = null,
    val streamUrl: String,
    val userAgent: String? = null,
    val isFavorite: Boolean = false,
)

@Serializable
data class EpgProgram(
    val title: String,
    val description: String? = null,
    val startTs: Long,
    val endTs: Long,
)

@Serializable
data class EpgNowNext(
    val now: EpgProgram? = null,
    val next: EpgProgram? = null,
)

@Serializable
data class DomainPermissionPrompt(
    val requestId: String = "",
    val pluginId: String,
    val domain: String,
    val url: String? = null,
)

@Serializable
data class SearchResultEvent(
    val searchId: String,
    val pluginId: String = "",
    val items: List<MediaSummary> = emptyList(),
    val hasMore: Boolean = false,
    val error: String? = null,
    val done: Boolean = false,
)

@Serializable
data class StreamsProgressEvent(
    val requestId: String,
    val pluginId: String = "",
    val pluginName: String = "",
    val streams: List<StreamCandidate> = emptyList(),
    val subtitles: List<SubtitleTrack> = emptyList(),
    val skipSegments: List<SkipSegment> = emptyList(),
    val reviewCandidates: List<CrossSourceMatch> = emptyList(),
    val error: String? = null,
    val completedCount: Int = 0,
    val totalCount: Int = 0,
    val done: Boolean = false,
)

@Serializable
data class MetadataEnrichedEvent(
    val pluginId: String,
    val nativeId: String,
    val detail: MediaDetail,
)

@Serializable
data class AppNotification(
    val id: String,
    val kind: String,
    val title: String,
    val body: String,
    val read: Boolean = false,
    val createdAtEpochMs: Long = 0L,
    val pluginId: String? = null,
    val nativeId: String? = null,
    val downloadId: String? = null,
    val posterUrl: String? = null,
)

@Serializable
data class DownloadProgressSnapshot(
    val downloadId: String,
    val status: String,
    val bytesDownloaded: Long = 0,
    val totalBytes: Long? = null,
    val segmentsDone: Int = 0,
    val segmentsTotal: Int = 0,
    val errorMessage: String? = null,
)

@Serializable
data class GetSkipSegmentsPayload(
    val pluginId: String? = null,
    val nativeId: String? = null,
    val mediaType: String = "series",
    val isAnime: Boolean = false,
    val externalIds: ExternalIds = ExternalIds(),
    val season: Int = 1,
    val episode: Int = 1,
    val absoluteEpisode: Int? = null,
    val durationMs: Long? = null,
    val pluginSegments: List<SkipSegment> = emptyList(),
)

@Serializable
data class PlayCandidatePayload(
    val pluginId: String,
    val nativeId: String,
    val canonicalId: String? = null,
    val season: Int = 1,
    val episode: Int = 1,
    val absoluteEpisode: Int? = null,
    val mediaType: String = "series",
    val candidate: StreamCandidate,
    val extraSubtitles: List<SubtitleTrack> = emptyList(),
    val startPositionMs: Long? = null,
    val title: String? = null,
)

@Serializable
data class EnqueueDownloadPayload(
    val pluginId: String,
    val nativeId: String,
    val title: String,
    val season: Int? = null,
    val episode: Int? = null,
    val streamLabel: String? = null,
    val kind: String = "hls",
    val sourceUrl: String,
    val headers: Map<String, String> = emptyMap(),
    val subtitles: List<SubtitleTrack> = emptyList(),
)

@Serializable
data class UpsertIptvProfilePayload(
    val id: String,
    val name: String,
    val kind: String = "m3u",
    val serverUrl: String,
    val username: String? = null,
    val password: String? = null,
    val epgUrl: String? = null,
    val userAgent: String? = null,
)

@Serializable
data class AppUpdateInfo(
    val currentVersion: String,
    val latestVersion: String,
    val tagName: String,
    val updateAvailable: Boolean,
    val releaseName: String,
    val releaseNotes: String,
    val publishedAt: String? = null,
    val htmlUrl: String,
    val assetName: String? = null,
    val assetSizeBytes: Long? = null,
    val downloadUrl: String? = null,
)

@Serializable
data class SubtitleQueryPayload(
    val title: String,
    val originalTitle: String? = null,
    val year: Int? = null,
    val mediaType: String = "movie",
    val season: Int? = null,
    val episode: Int? = null,
    val externalIds: ExternalIds = ExternalIds(),
    val preferredLanguages: List<String> = emptyList(),
)

@Serializable
data class SubtitleCandidate(
    val id: String,
    val lang: String,
    val label: String,
    val format: String = "srt",
    val releaseName: String? = null,
    val sourceName: String? = null,
    val downloads: Long? = null,
    val hearingImpaired: Boolean? = null,
)

@Serializable
data class SubtitleSearchHit(
    val pluginId: String,
    val pluginName: String,
    val candidate: SubtitleCandidate,
)

@Serializable
data class SubtitleProviderError(
    val pluginId: String,
    val pluginName: String,
    val error: String,
)

@Serializable
data class SubtitleSearchOutcome(
    val hits: List<SubtitleSearchHit> = emptyList(),
    val errors: List<SubtitleProviderError> = emptyList(),
)

@Serializable
data class SubtitlePluginInfo(
    val pluginId: String,
    val name: String,
)

@Serializable
data class OAuthDevicePrompt(
    val provider: String,
    val deviceCode: String,
    val userCode: String,
    val verificationUri: String,
    val verificationUriComplete: String? = null,
    val expiresInSecs: Long,
    val intervalSecs: Long,
)

@Serializable
data class OAuthStartResult(
    val kind: String,
    val provider: String,
    val authUrl: String? = null,
    val state: String? = null,
    val redirectUri: String? = null,
    val deviceCode: String? = null,
    val userCode: String? = null,
    val verificationUri: String? = null,
    val verificationUriComplete: String? = null,
    val expiresInSecs: Long? = null,
    val intervalSecs: Long? = null,
)

@Serializable
data class OAuthCompletedEvent(
    val provider: String,
    val success: Boolean,
    val error: String? = null,
)

@Serializable
data class TrackerAccountStatus(
    val provider: String,
    val displayName: String,
    val implemented: Boolean = false,
    val hasClientConfig: Boolean = false,
    val connected: Boolean = false,
    val username: String? = null,
    val userId: String? = null,
    val autoScrobble: Boolean = true,
    val syncLibrary: Boolean = true,
    val lastSyncedAt: String? = null,
    val pendingQueueCount: Int = 0,
)

@Serializable
data class VesselCloudPairingPrompt(
    val pin: String = "",
    val qrPayload: String = "",
    val qrRows: List<String> = emptyList(),
    val expiresInSecs: Long = 180,
)

@Serializable
data class CloudSyncStatus(
    val activeProvider: String? = null,
    val vesselCloudConnected: Boolean = false,
    val vesselCloudKeyPreview: String? = null,
    val vesselCloudLastSyncedAt: String? = null,
    val vesselCloudLastError: String? = null,
    val connected: Boolean = false,
    val hasClientConfig: Boolean = false,
    val accountEmail: String? = null,
    val deviceId: String = "",
    val autoSync: Boolean = false,
    val lastSyncedAt: String? = null,
    val lastError: String? = null,
    val activeTombstones: Int = 0,
)

@Serializable
data class SyncMergeStatsReport(
    val libraryApplied: Int = 0,
    val progressApplied: Int = 0,
    val overridesApplied: Int = 0,
)

@Serializable
data class CloudSyncResult(
    val uploadedFileId: String,
    val merge: SyncMergeStatsReport = SyncMergeStatsReport(),
    val status: CloudSyncStatus = CloudSyncStatus(),
)

@Serializable
data class AppearanceTokens(
    val borderRadiusPx: Int = 12,
    val surfaceOpacityPct: Int = 92,
    val glassBlurEnabled: Boolean = false,
    val glassBlurPx: Int = 12,
    val adaptiveAccentEnabled: Boolean = false,
    val fontFamily: String = "inter",
    val uiScalePct: Int = 100,
)

@Serializable
data class ScreenWidgetPlacement(
    val instanceId: String,
    val widgetId: String,
    val screen: String = "home",
    val slot: String = "main",
    val visible: Boolean = true,
    val colSpan: Int = 12,
    val rowSpan: Int = 1,
    val heightMode: String = "auto",
    val order: Int = 0,
    val titleOverride: String? = null,
    val config: JsonElement? = null,
)

@Serializable
data class TopBarConfig(
    val enabled: Boolean = false,
    val scrollBehavior: String = "enter_always",
    val actions: List<String> = listOf("search", "downloads", "extensions", "studio"),
    val tabs: List<String> = emptyList(),
    val showProfilePill: Boolean = true,
)

@Serializable
data class ToolbarAppearanceConfig(
    val layout: String = "expanded_sidebar",
    val position: String = "bottom",
    val iconSizePx: Int = 20,
    val barThicknessPx: Int = 64,
    val labelMode: String = "auto",
    val activeStyle: String = "pill",
    val systemSectionPlacement: String = "end",
)

@Serializable
data class PlatformBlueprint(
    val toolbar: ToolbarAppearanceConfig = ToolbarAppearanceConfig(),
    val topBar: TopBarConfig = TopBarConfig(),
    val widgets: List<ScreenWidgetPlacement> = emptyList(),
    val hiddenWidgetIds: List<String> = emptyList(),
)

@Serializable
data class LibraryStats(
    val totalItems: Long = 0L,
    val watching: Long = 0L,
    val completed: Long = 0L,
    val planToWatch: Long = 0L,
    val onHold: Long = 0L,
    val dropped: Long = 0L,
    val completedMovies: Long = 0L,
    val completedSeries: Long = 0L,
    val watchedEpisodes: Long = 0L,
    val totalWatchTimeMs: Long = 0L,
)

@Serializable
data class EpisodeProgressBatchItem(
    val streamId: String,
    val season: Int,
    val episode: Int,
    val absoluteEpisode: Int? = null,
    val episodeTitle: String? = null,
)

@Serializable
data class BatchMarkEpisodesPayload(
    val pluginId: String,
    val nativeId: String,
    val canonicalId: String? = null,
    val title: String? = null,
    val posterUrl: String? = null,
    val backdropUrl: String? = null,
    val episodes: List<EpisodeProgressBatchItem>,
    val completed: Boolean,
)

@Serializable
data class CachedHomeShelf(
    val pluginId: String,
    val pluginName: String,
    val sections: List<HomeSection> = emptyList(),
    val cachedAtEpochMs: Long = 0L,
)

@Serializable
data class AutomationRule(
    val id: String,
    val name: String,
    val enabled: Boolean = true,
    val trigger: JsonElement? = null,
    val conditionLogic: String = "all",
    val conditions: List<JsonElement> = emptyList(),
    val actions: List<JsonElement> = emptyList(),
)

@Serializable
data class PlayerProfileSettings(
    val brightnessPercent: Int? = null,
    val useDeviceBrightness: Boolean? = null,
    val volumePercent: Int? = null,
    val playbackSpeed: Float? = null,
    val aspectMode: String? = null,
    val subtitlesEnabled: Boolean? = null,
    val preferredSubtitleLanguage: String? = null,
    val preferredSubtitleSource: String? = null,
    val preferredAudioLanguage: String? = null,
    val subtitleFontSizePx: Int? = null,
    val subtitleBold: Boolean? = null,
    val subtitleEdgeType: String? = null,
    val autoPlayNext: Boolean? = null,
    val skipIntro: Boolean? = null,
    val alwaysProxy: Boolean? = null,
)

@Serializable
data class PlayerProfile(
    val id: String,
    val name: String,
    val enabled: Boolean = true,
    val conditionLogic: String = "all",
    val conditions: List<JsonElement> = emptyList(),
    val settings: PlayerProfileSettings = PlayerProfileSettings(),
)

data class AutomationEvalContext(
    val mediaType: String? = null,
    val isAnime: Boolean = false,
    val pluginId: String? = null,
    val subtitlesEnabled: Boolean? = null,
    val contentLanguage: String? = null,
    val audioLanguage: String? = null,
    val subtitleLanguage: String? = null,
)

@Serializable
data class TabEntry(
    val id: String,
    val title: String,
    val route: String = "/",
    val pinned: Boolean = false,
)

@Serializable
data class DesktopTabSession(
    val tabsEnabled: Boolean = false,
    val activeTabId: String? = null,
    val tabs: List<TabEntry> = emptyList(),
)

@Serializable
data class WorkspaceProfile(
    val id: String = "standard",
    val name: String = "Standart",
    val icon: String = "layout",
    val accentColor: String = "#cba6f7",
    val isBuiltin: Boolean = false,
    val desktopBlueprint: PlatformBlueprint = PlatformBlueprint(),
    val mobileBlueprint: PlatformBlueprint = PlatformBlueprint(),
    val tvBlueprint: PlatformBlueprint = PlatformBlueprint(),
    val themeId: String = "catppuccin-mocha",
    val appearance: AppearanceTokens = AppearanceTokens(),
    val tabSession: DesktopTabSession = DesktopTabSession(),
)

@Serializable
data class StudioState(
    val schemaVersion: Int = 1,
    val activeProfileId: String = "standard",
    val profiles: List<WorkspaceProfile> = listOf(WorkspaceProfile()),
)

@Serializable
data class HomeFeedPartialEvent(
    val requestId: String,
    val pluginId: String,
    val pluginName: String,
    val sections: List<HomeSection> = emptyList(),
    val error: String? = null,
)

@Serializable
data class WidgetCatalogEntry(
    val widgetId: String,
    val source: String = "core",
    val pluginId: String? = null,
    val moduleId: String? = null,
    val title: String,
    val description: String = "",
    val icon: String = "puzzle",
    val category: String = "general",
    val supportedScreens: List<String> = emptyList(),
    val defaultCols: Int = 6,
    val minCols: Int = 3,
    val maxCols: Int = 12,
    val defaultHeight: String = "auto",
    val resizable: Boolean = true,
    val previewSummary: String? = null,
)

@Serializable
data class UiDslDocument(
    val schemaVersion: Int = 1,
    val title: String? = null,
    val badge: String? = null,
    val refreshSecs: Int? = null,
    val root: kotlinx.serialization.json.JsonObject,
)

@Serializable
data class CompanionShareOffer(
    val hostUrl: String,
    val pin: String,
    val expiresAtEpochMs: Long,
    val profileName: String = "",
)

@Serializable
data class PluginHealthReport(
    val pluginId: String,
    val pluginName: String,
    val ok: Boolean,
    val latencyMs: Long = 0,
    val sectionCount: Int = 0,
    val error: String? = null,
)

@Serializable
data class DiscoverCatalogQuery(
    val mediaType: String = "movie",
    val genre: String? = null,
    val year: Int? = null,
    val sort: String = "popular",
    val language: String? = null,
    val minRating: Int? = null,
    val page: Int = 1,
)

@Serializable
data class DiscoverCatalogItem(
    val canonicalId: String,
    val nativeId: String,
    val provider: String,
    val title: String,
    val mediaType: String = "movie",
    val isAnime: Boolean = false,
    val poster: String? = null,
    val backdrop: String? = null,
    val year: Int? = null,
    val rating: Float? = null,
    val synopsis: String? = null,
    val genres: List<String> = emptyList(),
)

@Serializable
data class DiscoverCatalogPage(
    val items: List<DiscoverCatalogItem> = emptyList(),
    val page: Int = 1,
    val hasMore: Boolean = false,
    val source: String = "",
)

@Serializable
data class AiringScheduleEntry(
    val id: String,
    val title: String,
    val mediaType: String = "series",
    val isAnime: Boolean = true,
    val poster: String? = null,
    val episode: Int? = null,
    val airingAtEpochMs: Long = 0L,
    val source: String = "anilist",
    val pluginId: String = "titles-container",
    val nativeId: String = "",
)

