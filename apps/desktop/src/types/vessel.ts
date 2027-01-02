export type MediaType = 'movie' | 'series' | 'live'
export type ContentRating = 'sfw' | 'nsfw'
export type LibraryStatus = 'watching' | 'plan_to_watch' | 'completed' | 'on_hold' | 'dropped'
export type DownloadStatus = 'queued' | 'downloading' | 'paused' | 'completed' | 'failed'
export type DownloadKind = 'direct' | 'hls'
export type StreamKind = 'hls' | 'dash' | 'mpeg_ts' | 'mp4' | 'mkv' | 'webm' | 'auto' | 'embed' | 'torrent'
export type StreamFlag = 'subtitled' | 'dubbed' | 'multi_audio' | 'hdr' | 'direct' | 'requires_proxy'
export type AudioType = 'sub' | 'dub' | 'original'
export type SubtitleFormat = 'srt' | 'ass' | 'ssa' | 'vtt'
export type SkipSegmentType = 'intro' | 'recap' | 'credits' | 'preview'
export type PluginCapability = 'vod' | 'search' | 'live_tv' | 'subtitles' | 'extractor' | 'stream' | 'debrid'
export type SettingFieldType = 'text' | 'secret' | 'toggle' | 'select'
export type IptvKind = 'xtream' | 'm3u'
export type BackupImportMode = 'smart_merge' | 'reset_and_import'

export type NavLayout =
  | 'expanded_sidebar'
  | 'pinned_sidebar'
  | 'floating_bottom'
  | 'collapsed_rail'
  | 'top_navbar'
  | 'hidden'
export type NavPosition = 'left' | 'right' | 'top' | 'bottom'
export type NavSystemModule = 'customize' | 'settings'
export type NavSystemPlacement = 'end' | 'start'
export type SubtitleOutlineStyle = 'outline' | 'shadow' | 'box' | 'none'
export type NavModule = 'home' | 'discover' | 'search' | 'library' | 'live_tv' | 'downloads' | 'extensions'
export type UiDensity = 'compact' | 'comfortable' | 'spacious'
export type CornerStyle = 'sharp' | 'rounded' | 'pill'
export type HomePreset = 'default' | 'minimal_focus' | 'anime_first' | 'iptv_hub'
export type HeroBannerMode = 'full' | 'compact' | 'hidden'
export type HomeSectionViewMode = 'rail' | 'grid' | 'compact_list'
export type StartupTab = 'home' | 'search' | 'library' | 'live_tv' | 'last_visited'
export type CardAspectRatio =
  | 'poster_2x3'
  | 'portrait_3x4'
  | 'portrait_4x5'
  | 'square'
  | 'classic_4x3'
  | 'wide_16x9'
  | 'cinema_21x9'
export type EpisodeListLayout = 'grid_cards' | 'detailed_list' | 'compact_rows'
export type PlayClickBehavior = 'quick_start_best' | 'always_ask_source'

export interface ExternalIds {
  anilist?: number
  mal?: number
  tmdb?: number
  imdb?: string
  tvdb?: number
  kitsu?: number
  simkl?: number
}

export interface MediaSummary {
  nativeId: string
  pluginId?: string
  type: MediaType
  isAnime: boolean
  title: string
  originalTitle?: string
  year?: number
  poster?: string
  backdrop?: string
  logo?: string
  rating?: number
  externalIds?: ExternalIds
}

export interface Episode {
  streamId: string
  season: number
  episode: number
  absoluteEpisode?: number
  title?: string
  overview?: string
  thumbnail?: string
  airDate?: string
  tags: string[]
}

export interface SeasonSummary {
  id: string
  season: number
  title?: string
  episodeCount?: number
  poster?: string
}

export interface MediaDetail {
  nativeId: string
  pluginId?: string
  type: MediaType
  isAnime: boolean
  title: string
  originalTitle?: string
  year?: number
  synopsis?: string
  poster?: string
  backdrop?: string
  logo?: string
  trailerUrl?: string
  genres: string[]
  rating?: number
  status?: string
  contentRating?: ContentRating
  externalIds: ExternalIds
  seasons?: SeasonSummary[]
  episodes: Episode[]
}

export type SubtitleSource =
  | { kind: 'url'; url: string; headers?: Record<string, string> }
  | { kind: 'inline_content'; content: string }

export interface SubtitleTrack {
  id?: string
  source: SubtitleSource
  lang: string
  label: string
  format: SubtitleFormat
  isDefault?: boolean
}

export interface SubtitleQuery {
  title: string
  originalTitle?: string
  year?: number
  mediaType: MediaType
  season?: number
  episode?: number
  externalIds?: ExternalIds
  preferredLanguages?: string[]
}

export interface SubtitleCandidate {
  id: string
  lang: string
  label: string
  format: SubtitleFormat
  releaseName?: string
  sourceName?: string
  downloads?: number
  hearingImpaired?: boolean
}

export interface SubtitleSearchHit {
  pluginId: string
  pluginName: string
  candidate: SubtitleCandidate
}

export interface SubtitleProviderError {
  pluginId: string
  pluginName: string
  error: string
}

export interface SubtitleSearchOutcome {
  hits: SubtitleSearchHit[]
  errors: SubtitleProviderError[]
}

export interface SubtitlePluginInfo {
  pluginId: string
  name: string
}

export interface SkipSegment {
  type: SkipSegmentType
  startMs: number
  endMs?: number
  source?: string
  confidence?: number
}

export type DebridProviderKind = 'real_debrid' | 'tor_box' | 'all_debrid' | 'premiumize' | 'debrid_link'
export type DebridCacheState = 'cached' | 'uncached' | 'unknown'
export type DebridCloudStatus = 'queued' | 'downloading' | 'uploading' | 'ready' | 'error'

export interface DebridCacheInfo {
  target: string
  label: string
  state: DebridCacheState
}

export interface TorrentMeta {
  infoHash?: string
  fileIndex?: number
  filename?: string
  season?: number
  episode?: number
  seeders?: number
  sizeBytes?: number
  trackerSource?: string
  codecs?: string[]
  hdr?: string
  trackers?: string[]
}

export interface DebridAccountStatus {
  target: string
  label: string
  isBuiltin: boolean
  supportsBulkCacheCheck: boolean
  enabled: boolean
  authenticated: boolean
  username?: string
  email?: string
  isPremium: boolean
  expiresAt?: string
  pointsOrQuota?: string
  error?: string
}

export interface DebridCloudItem {
  id: string
  target: string
  providerLabel: string
  filename: string
  infoHash?: string
  sizeBytes?: number
  downloadedBytes?: number
  status: DebridCloudStatus
  progressPct: number
  speedBps?: number
  seeders?: number
  etaSeconds?: number
  links: string[]
  addedAt?: string
}

export interface DebridPreferences {
  priorityOrder: string[]
  onlyCached: boolean
  autoFallback: boolean
}

export interface DebridOverview {
  preferences: DebridPreferences
  accounts: DebridAccountStatus[]
  disabledStreamAddons: string[]
}

export interface RealDebridDeviceAuthStart {
  deviceCode: string
  userCode: string
  verificationUrl: string
  directVerificationUrl?: string
  intervalSeconds: number
  expiresInSeconds: number
}

export interface RealDebridDeviceAuthPoll {
  authorized: boolean
  pending: boolean
  username?: string
  error?: string
}

export type DebridResolution =
  | {
      status: 'ready'
      target: string
      providerLabel: string
      url: string
      headers: Record<string, string>
      filename?: string
      sizeBytes?: number
      expiresAt?: string
    }
  | {
      status: 'needs_confirmation'
      target: string
      providerLabel: string
      infoHash: string
      cloudStatus: DebridCloudStatus
      progressPct: number
      speedBps?: number
      seeders?: number
      torrentId?: string
    }
  | {
      status: 'no_provider_configured'
      message: string
    }

export interface PlaybackStats {
  networkSpeedBps: number
  totalBytesTransferred: number
  bufferSeconds?: number
  cacheSpeedBps?: number
  videoBitrateBps?: number
  audioBitrateBps?: number
  width?: number
  height?: number
  fps?: number
  videoCodec?: string
  audioCodec?: string
  fileSizeBytes?: number
  isDebridStream: boolean
}

export interface StreamCandidate {
  url: string
  kind: StreamKind
  quality?: string
  label: string
  language?: string
  audioType?: AudioType
  priority?: number
  isDefault?: boolean
  flags: StreamFlag[]
  headers: Record<string, string>
  needsExtractor?: boolean
  subtitles: SubtitleTrack[]
  skipSegments?: SkipSegment[]
  pluginId?: string
  pluginName?: string
  torrent?: TorrentMeta
  debridCache?: DebridCacheInfo
}

export type MetadataProviderFilter =
  | 'all'
  | 'tmdb'
  | 'imdb'
  | 'simkl'
  | 'anilist'
  | 'mal'
  | 'kitsu'

export interface MetadataSearchHit {
  canonicalId: string
  provider: string
  title: string
  originalTitle?: string
  year?: number
  mediaType?: string
  poster?: string
  synopsis?: string
  externalIds: ExternalIds
}

export interface MetadataSearchResponse {
  hits: MetadataSearchHit[]
  notes: string[]
}

export interface LinkedMediaSource {
  pluginId: string
  pluginName?: string
  nativeId: string
  title: string
  poster?: string
  excluded?: boolean
}

export interface SearchPage {
  items: MediaSummary[]
  hasMore: boolean
}

export interface StreamResult {
  streams: StreamCandidate[]
  subtitles: SubtitleTrack[]
  skipSegments?: SkipSegment[]
  pluginId?: string
  pluginName?: string
}

export interface HomeSection {
  id: string
  title: string
  layout: 'poster' | 'landscape'
  items: MediaSummary[]
  nextCursor?: string
}

export interface HomeShelfResult {
  pluginId: string
  pluginName: string
  sections: HomeSection[]
  error?: string
}

export interface MediaRef {
  pluginId: string
  nativeId: string
}

export interface PlaybackProgress {
  media: MediaRef
  streamId: string
  canonicalId?: string
  season: number
  episode: number
  absoluteEpisode?: number
  title?: string
  posterUrl?: string
  backdropUrl?: string
  episodeTitle?: string
  positionMs: number
  durationMs: number
  completed: boolean
  lastWatchedAt: string
}

export interface ContinueWatchingEntry {
  media: MediaRef
  title: string
  poster?: string
  backdrop?: string
  mediaType: MediaType
  streamId: string
  canonicalId?: string
  season: number
  episode: number
  absoluteEpisode?: number
  episodeTitle?: string
  positionMs: number
  durationMs: number
  completed: boolean
  lastWatchedAt: string
}

export interface PluginSettingField {
  key: string
  label: string
  type: SettingFieldType
  default?: boolean | string
  required?: boolean
  placeholder?: string
  options: Array<{ label: string; value: string }>
}

export interface PluginUiModuleDecl {
  id: string
  slot: string
  title?: string
}

export type TitlesIntegrationMode = 'auto' | 'merge' | 'standalone' | 'exclude'
export type CrossSourceConfidence = 'verified' | 'high' | 'needs_review'

export interface PluginManifest {
  schemaVersion: number
  id: string
  name: string
  version: string
  author?: string
  description?: string
  entry: string
  icon?: string
  capabilities: PluginCapability[]
  contentTypes: string[]
  languages: string[]
  domains: string[]
  allowAnyHttps?: boolean
  isAdult?: boolean
  settingsSchema: PluginSettingField[]
  configureUrl?: string
  uiModules?: PluginUiModuleDecl[]
  titlesIntegration?: TitlesIntegrationMode
}

export interface PluginListEntry {
  manifest: PluginManifest
  repoId?: string
  repoIconUrl?: string
  sourceType: string
  sourceUrl?: string
  localPath: string
  sha256?: string
  enabled: boolean
  allowDynamicDomains: boolean
  allowedDomains: string[]
  lastLatencyMs?: number | null
  lastHealthStatus?: 'ok' | 'error' | 'timeout' | null
  lastHealthError?: string | null
}

export interface PluginUpdateInfo {
  pluginId: string
  currentVersion: string
  latestVersion?: string
  updateAvailable: boolean
  sourceUrl?: string
  error?: string
}

export interface UpdatePluginResult {
  pluginId: string
  badge: string
  version: string
}

export interface BatchUpdateResult {
  checked: number
  updated: UpdatePluginResult[]
  failed: Array<{ pluginId: string; error: string }>
}

export interface RepoPluginEntry {
  id: string
  name: string
  version: string
  description?: string
  capabilities: PluginCapability[]
  iconUrl?: string
  downloadUrl?: string
  sourcePath?: string
  sha256?: string
}

export interface RepoIndex {
  schemaVersion: number
  id: string
  name: string
  description?: string
  author?: string
  website?: string
  iconUrl?: string
  pluginLists: string[]
  plugins: RepoPluginEntry[]
}

export type ResolvedSource =
  | {
      kind: 'repository'
      resolvedUrl: string
      badge: 'official' | 'community'
      repo: RepoIndex
    }
  | {
      kind: 'package'
      resolvedUrl: string
      badge: 'official' | 'community'
      manifest: PluginManifest
      sha256: string
    }

export interface MediaRef {
  pluginId: string
  nativeId: string
}

export interface LibraryItem {
  media: MediaRef
  canonicalId?: string
  mediaType: MediaType
  isAnime: boolean
  title: string
  posterUrl?: string
  year?: number
  status: LibraryStatus
  addedAt: string
  updatedAt: string
}

export interface StoredIptvProfile {
  id: string
  name: string
  kind: IptvKind
  serverUrl: string
  username?: string
  secretRef?: string
  epgUrl?: string
  userAgent?: string
  lastSyncedAt?: string
}

export interface StoredIptvChannel {
  id: number
  profileId: string
  streamId: string
  name: string
  groupTitle: string
  logoUrl?: string
  streamUrl: string
  tvgId?: string
  isFavorite: boolean
}

export interface EpgProgram {
  channelTvgId: string
  title: string
  description?: string
  startTs: number
  endTs: number
}

export interface EpgNowNext {
  now?: EpgProgram
  next?: EpgProgram
}

export interface StoredDownload {
  id: string
  pluginId: string
  nativeId: string
  title: string
  season?: number
  episode?: number
  streamLabel?: string
  queueOrder: number
  kind: DownloadKind
  sourceUrl: string
  localDir: string
  localMediaPath?: string
  status: DownloadStatus
  bytesDownloaded: number
  totalBytes?: number
  segmentsDone: number
  segmentsTotal: number
  errorMsg?: string
  createdAt: string
  updatedAt: string
}

export interface LocalPlaybackBundle {
  downloadId: string
  url: string
  kind: StreamKind
  subtitles: SubtitleTrack[]
}

export interface ThemeColors {
  bgBase: string
  bgSurface: string
  bgElevated: string
  textPrimary: string
  textMuted: string
  accent: string
  accentSecondary: string
  border: string
  success: string
  warning: string
  danger: string
}

export interface ThemeSpec {
  schemaVersion: number
  id: string
  name: string
  author: string
  isDark: boolean
  colors: ThemeColors
}

export interface ContinueWatchingStyle {
  layout: 'landscape_backdrop' | 'portrait_poster' | 'compact_strip'
  cardSize: 'small' | 'medium' | 'large'
  progressStyle: 'thin_line' | 'thick_bar' | 'percent_badge'
  showEpisodeCode: boolean
  showRemainingTime: boolean
  showPluginBadge: boolean
  showQuickPlayIcon: boolean
}

export interface DualSubtitlePreferences {
  enabled: boolean
  primaryPosition: 'bottom' | 'top'
  secondaryPosition: 'top' | 'bottom_stacked'
  secondaryFontScalePct: number
  secondaryTextColor: string
  secondaryBackgroundOpacity: number
}

export interface ShortcodeStorePluginPreview {
  id: string
  name: string
  description?: string
  iconUrl?: string
  contentTypes: string[]
  installed: boolean
}

export interface ShortcodeStoreEntry {
  targetSource: string
  resolvedUrl: string
  shortcodes: string[]
  primaryShortcode: string
  targetKind: 'repository' | 'plugin'
  name: string
  description?: string
  author?: string
  iconUrl?: string
  trustBadge: 'official' | 'community'
  pluginCount: number
  installedCount: number
  contentTypes: string[]
  pluginsPreview: ShortcodeStorePluginPreview[]
  reachable: boolean
}

export interface CrossSourceMatch {
  pluginId: string
  pluginName: string
  pluginIconUrl?: string
  nativeId: string
  matchedTitle: string
  year?: number
  poster?: string
  score: number
  confidence?: CrossSourceConfidence
  matchReason?: string
}

export interface CrossSourcePreferences {
  enabled: boolean
  preMatchOnDetails: boolean
  pinTitlesContainerFirst: boolean
  pluginOverrides: Record<string, TitlesIntegrationMode>
  disabledPluginIds: string[]
}

export interface DiscoverPreferences {
  showSpotlight: boolean
  showBento: boolean
  showTop10: boolean
  showCatalogMosaics: boolean
  showRoulette: boolean
  showPluginWidgets: boolean
  showInNav: boolean
  showSearchBar?: boolean
}

export interface UiPreferences {
  shell: {
    layout: NavLayout
    navPosition?: NavPosition
    mobileNavLayout?: 'standard' | 'floating_bottom'
    tvNavLayout?: 'expanded_sidebar' | 'collapsed_rail' | 'pinned_sidebar' | 'top_navbar'
    startTab?: StartupTab
    visibleModules: NavModule[]
    systemModulesOrder?: NavSystemModule[]
    systemSectionPlacement?: NavSystemPlacement
    density: UiDensity
    fontScalePercent: number
    cornerStyle: CornerStyle
    uiStyle?: 'material3' | 'classic'
    reducedMotion: boolean
  }
  home: {
    preset: HomePreset
    heroBanner: HeroBannerMode
    heroAutoPlayTrailer?: boolean
    sectionViewMode?: HomeSectionViewMode
    showContinueWatching: boolean
    continueWatchingLimit: number
    showRecentIptv: boolean
    hiddenSections: string[]
    catalogOrder: string[]
    selectedPlugins?: string[] | null
    heroPlugins?: string[] | null
  }
  cards: {
    aspectRatio: CardAspectRatio
    scalePercent?: number
    columns?: number
    showPluginBadge: boolean
    showRating: boolean
    showYear: boolean
    showContentType: boolean
    showWatchedCheck: boolean
    showProgressBar: boolean
    showHoverActions: boolean
    blurNsfwPosters: boolean
  }
  details: {
    showBackdrop: boolean
    autoPlayTrailer?: boolean
    backdropDimPercent: number
    showExternalIdBadges: boolean
    showFixMatch: boolean
    showSwitchSource: boolean
    episodeLayout: EpisodeListLayout
    hideEpisodeThumbnails: boolean
    hideEpisodeOverviews: boolean
  }
  playback: {
    clickBehavior: PlayClickBehavior
    showLiveControlBar: boolean
    autoPlayNext: boolean
    autoNextDelaySecs: number
    completionMode: 'percent' | 'remaining_minutes'
    watchedThresholdPercent: number
    completionRemainingMinutes: number
    autoDeleteWatchedDownloads: boolean
    downloadNotificationsEnabled: boolean
    newEpisodeNotificationsEnabled: boolean
    updateNotificationsEnabled: boolean
    episodeCheckIntervalHours: number
    episodeCheckWifiOnly: boolean
    quietHoursEnabled: boolean
    quietHoursStart: string
    quietHoursEnd: string
    saveOfflineMetadata: boolean
    naturalTouchpadScroll: boolean
    defaultAudioLanguage: string
    defaultSubtitleLanguage: string
    autoEnableSubtitles: boolean
    skipIntroMode: 'button' | 'auto' | 'off'
    skipRecapMode: 'button' | 'auto' | 'off'
    skipCreditsMode: 'button' | 'auto' | 'off'
    skipPreviewMode: 'button' | 'auto' | 'off'
    seekStepSecs: number
    longPressSpeedX100: number
    rememberPlaybackSpeed: boolean
    lastPlaybackSpeedX100: number
    defaultAspectRatio: 'fit' | 'fill' | 'stretch'
    wifiMaxResolution: string
    mobileMaxResolution: string
    externalPlayer: 'internal' | 'chooser' | 'vlc' | 'mx' | 'mpv' | 'iina'
    gestureBrightness: boolean
    gestureVolume: boolean
    gestureSeek: boolean
    gestureDoubleTap: boolean
    gesturePinch: boolean
    autoPipEnabled: boolean
    backgroundAudioEnabled: boolean
    hwDecoding: 'auto' | 'hw' | 'hw_plus' | 'sw'
    bufferProfile: 'low' | 'balanced' | 'large'
    audioBoostPct: number
    nightModeDrc: boolean
    audioDelayMs: number
    audioPassthrough: boolean
    tvFrameRateMatching: boolean
    deinterlaceLiveTv: boolean
  }
  subtitles: {
    fontSizePx: number
    fontFamily: string
    textColor: string
    backgroundOpacity: number
    outlineStyle: SubtitleOutlineStyle
    bottomOffsetPx: number
    bold: boolean
  }
  advanced: {
    customCssEnabled: boolean
    customCss: string
  }
  liveTv: {
    pluginOrder: string[]
    sectionOrderByPlugin: Record<string, string[]>
    favoriteChannels: FavoriteLiveChannel[]
    viewMode: LiveTvViewMode
    density: UiDensity
    columns?: number
    showLogos: boolean
    showCategories: boolean
    logoStyle: LiveTvLogoStyle
    cardAspect: LiveTvCardAspect
    showChannelNumbers: boolean
    showFavoritesBar: boolean
    showSectionHeaders: boolean
    showActionButtons: boolean
    favoritesOnly?: boolean
    pluginFavoritesOnly?: boolean
    titleLines: number
  }
  continueWatchingStyle?: ContinueWatchingStyle
  dualSubtitle?: DualSubtitlePreferences
  searchHistory?: string[]
  searchPluginOrder?: string[]
  searchExcludedPluginIds?: string[]
  showSearchTrends?: boolean
  discover?: DiscoverPreferences
  crossSource?: CrossSourcePreferences
}

export type LiveTvViewMode =
  | 'grid'
  | 'compact_list'
  | 'showcase_tiles'
  | 'guide_rows'
  | 'logo_wall'
  | 'split_directory'

export type LiveTvLogoStyle = 'rounded' | 'circle' | 'square' | 'plain'
export type LiveTvCardAspect = 'auto' | 'square' | 'wide_16x9' | 'classic_4x3'

export interface FavoriteLiveChannel {
  pluginId: string
  nativeId: string
  title: string
  poster?: string
  sectionTitle?: string
}

export type CardPreferences = UiPreferences['cards']

export interface EngineInfo {
  rootDir: string
  downloadsDir: string
  pluginsDir: string
  themesDir: string
  localesDir: string
  backupsDir: string
  proxyBaseUrl: string
  alwaysProxy: boolean
  metadataEnabled: boolean
}

export interface PlayerStateSnapshot {
  isPlaying: boolean
  isPaused: boolean
  isBuffering: boolean
  positionMs: number
  durationMs: number
  currentStreamUrl?: string
  subtitleDelayMs: number
}

export interface AppNotification {
  id: string
  kind: 'download_completed' | 'download_failed' | 'new_episode' | 'plugin_update' | 'app_update' | 'system' | string
  title: string
  body: string
  read: boolean
  createdAtEpochMs: number
  pluginId?: string
  nativeId?: string
  downloadId?: string
  posterUrl?: string
}

export interface NewAppNotification {
  kind: string
  title: string
  body: string
  pluginId?: string
  nativeId?: string
  downloadId?: string
  posterUrl?: string
}

export interface DownloadProgressSnapshot {
  downloadId: string
  status: DownloadStatus
  bytesDownloaded: number
  totalBytes?: number
  segmentsDone: number
  segmentsTotal: number
}

export type EngineEvent =
  | {
      type: 'search_partial_result'
      searchId: string
      pluginId: string
      items: MediaSummary[]
    }
  | { type: 'search_completed'; searchId: string }
  | {
      type: 'home_feed_partial_result'
      requestId: string
      pluginId: string
      pluginName: string
      sections: HomeSection[]
      error?: string
    }
  | { type: 'home_feed_completed'; requestId: string }
  | {
      type: 'metadata_enriched'
      pluginId: string
      nativeId: string
      detail: MediaDetail
    }
  | ({ type: 'player_state_changed' } & PlayerStateSnapshot)
  | {
      type: 'domain_permission_requested'
      requestId: string
      pluginId: string
      domain: string
    }
  | ({ type: 'download_progress' } & DownloadProgressSnapshot)
  | {
      type: 'plugin_update_available'
      pluginId: string
      currentVersion: string
      latestVersion: string
    }
  | {
      type: 'plugin_log'
      pluginId: string
      level: 'debug' | 'info' | 'warn' | 'error'
      message: string
    }
  | {
      type: 'oauth_completed'
      provider: OAuthProviderKind
      success: boolean
      error?: string
    }
  | {
      type: 'cross_source_partial_match'
      requestId: string
      matchItem: CrossSourceMatch
      completedCount: number
      totalCount: number
    }
  | {
      type: 'cross_source_completed'
      requestId: string
      totalCount: number
    }
  | {
      type: 'streams_partial_result'
      requestId: string
      pluginId: string
      pluginName: string
      streams: StreamCandidate[]
      subtitles: SubtitleTrack[]
      skipSegments: SkipSegment[]
      error?: string
      completedCount: number
      totalCount: number
    }
  | {
      type: 'streams_review_candidates'
      requestId: string
      candidates: CrossSourceMatch[]
    }
  | {
      type: 'streams_completed'
      requestId: string
      totalCount: number
    }

export type OAuthProviderKind =
  | 'google_drive'
  | 'trakt'
  | 'simkl'
  | 'anilist'
  | 'myanimelist'
  | 'kitsu'

export type TrackerProviderKind = 'trakt' | 'simkl' | 'anilist' | 'myanimelist' | 'kitsu'

export interface OAuthDevicePrompt {
  provider: OAuthProviderKind
  deviceCode: string
  userCode: string
  verificationUri: string
  verificationUriComplete?: string
  expiresInSecs: number
  intervalSecs: number
}

export type OAuthStartResult =
  | {
      kind: 'browser_url'
      provider: OAuthProviderKind
      authUrl: string
      state: string
      redirectUri: string
    }
  | ({ kind: 'device_prompt' } & OAuthDevicePrompt)

export interface TrackerAccountStatus {
  provider: TrackerProviderKind
  displayName: string
  implemented: boolean
  hasClientConfig: boolean
  connected: boolean
  username?: string
  userId?: string
  autoScrobble: boolean
  syncLibrary: boolean
  lastSyncedAt?: string
  pendingQueueCount: number
}

export interface FailedTrackerAction {
  id: number
  provider: string
  attempts: number
  lastError?: string
  createdAt: string
}

export type CloudSyncProviderKind = 'vessel_cloud' | 'google_drive'

export interface VesselCloudPairingPrompt {
  pin: string
  qrPayload: string
  qrRows: string[]
  expiresInSecs: number
}

export interface CloudSyncStatus {
  activeProvider?: CloudSyncProviderKind
  vesselCloudConnected: boolean
  vesselCloudKeyPreview?: string
  vesselCloudLastSyncedAt?: string
  vesselCloudLastError?: string
  connected: boolean
  hasClientConfig: boolean
  accountEmail?: string
  deviceId: string
  autoSync: boolean
  lastSyncedAt?: string
  lastError?: string
  activeTombstones: number
}

export interface CloudSyncResult {
  uploadedFileId: string
  merge: {
    libraryApplied: number
    progressApplied: number
    overridesApplied: number
  }
  status: CloudSyncStatus
}

export interface AppUpdateInfo {
  currentVersion: string
  latestVersion: string
  tagName: string
  updateAvailable: boolean
  releaseName?: string
  releaseNotes: string
  publishedAt?: string
  htmlUrl: string
  assetName?: string
  assetSizeBytes?: number
  downloadUrl?: string
  autoCheckEnabled: boolean
  skippedVersion?: string
}

export interface EmbeddedCapabilities {
  available: boolean
  libraryPath?: string
}

export interface EmbeddedTrackInfo {
  id: number
  trackType: string
  title?: string
  lang?: string
  codec?: string
  channels?: string
  selected: boolean
  external: boolean
}

export interface EmbeddedPlayerState {
  active: boolean
  isPlaying: boolean
  isPaused: boolean
  isBuffering: boolean
  positionMs: number
  durationMs: number
  volume: number
  speed: number
  eofReached: boolean
  audioTracks: EmbeddedTrackInfo[]
  subtitleTracks: EmbeddedTrackInfo[]
  error?: string
}

export interface UpdatePreferences {
  autoCheckEnabled: boolean
  skippedVersion?: string
}

export interface UpdateDownloadProgress {
  fileName: string
  downloadedBytes: number
  totalBytes?: number
  percent?: number
}

export interface AppearanceTokens {
  borderRadiusPx: number
  surfaceOpacityPct: number
  glassBlurEnabled: boolean
  glassBlurPx: number
  adaptiveAccentEnabled: boolean
  fontFamily: string
  uiScalePct: number
}

export type NavItemKind =
  | 'core_tab'
  | 'system_action'
  | 'divider'
  | 'fixed_space'
  | 'flexible_space'
  | 'section_label'
  | 'plugin_page'
  | 'plugin_popover'
  | 'plugin_category_pin'
  | 'plugin_live_channel'

export interface NavItemEntry {
  id: string
  kind: NavItemKind
  section: 'main' | 'system'
  label?: string
  iconName?: string
  accentOverride?: string
  target?: string
  visible: boolean
}

export interface ToolbarAppearanceConfig {
  layout: NavLayout
  position: NavPosition
  iconSizePx: number
  barThicknessPx: number
  labelMode: string
  activeStyle: string
  systemSectionPlacement: string
}

export type StudioScreenKind =
  | 'home'
  | 'details'
  | 'player_hud'
  | 'search'
  | 'library'
  | 'live_tv'
  | 'downloads'
  | 'settings'
  | 'navbar'

export interface ScreenWidgetPlacement {
  instanceId: string
  widgetId: string
  screen: StudioScreenKind
  slot: string
  visible: boolean
  colSpan: number
  rowSpan?: number
  heightMode: string
  order: number
  titleOverride?: string
  config: Record<string, unknown>
}

export interface TopBarConfig {
  enabled: boolean
  scrollBehavior: 'enter_always' | 'pinned' | 'hidden'
  actions: string[]
  tabs: string[]
  showProfilePill: boolean
}

export interface LibraryStats {
  totalItems: number
  watching: number
  completed: number
  planToWatch: number
  onHold: number
  dropped: number
  completedMovies: number
  completedSeries: number
  watchedEpisodes: number
  totalWatchTimeMs: number
}

export interface EpisodeProgressBatchItem {
  streamId: string
  season: number
  episode: number
  absoluteEpisode?: number
  episodeTitle?: string
}

export interface CachedHomeShelf {
  pluginId: string
  pluginName: string
  sections: HomeSection[]
  cachedAtEpochMs: number
}

export interface PlatformBlueprint {
  toolbar: ToolbarAppearanceConfig
  topBar?: TopBarConfig
  navItems: NavItemEntry[]
  widgets: ScreenWidgetPlacement[]
  hiddenWidgetIds: string[]
}

export type SplitLayoutMode = 'single' | 'dual_horizontal' | 'dual_vertical' | 'triple' | 'quad'
export type TabBarPosition = 'top' | 'vertical_in_nav'
export type BackgroundMediaMode = 'mini_preview' | 'music_bar' | 'pause'

export interface TabGroup {
  id: string
  title: string
  color: string
  collapsed: boolean
}

export interface TabEntry {
  id: string
  title: string
  route: string
  iconName?: string
  pinned: boolean
  groupId?: string
  paneIndex: number
  isPlayingMedia: boolean
  muted: boolean
}

export interface DesktopTabSession {
  tabsEnabled: boolean
  tabBarPosition: TabBarPosition
  splitLayout: SplitLayoutMode
  backgroundMediaMode: BackgroundMediaMode
  restoreSession: boolean
  activeTabId?: string
  activePaneIndex: number
  tabs: TabEntry[]
  groups: TabGroup[]
}

export interface WorkspaceProfile {
  id: string
  name: string
  icon: string
  accentColor: string
  isBuiltin: boolean
  desktopBlueprint: PlatformBlueprint
  mobileBlueprint: PlatformBlueprint
  tvBlueprint: PlatformBlueprint
  themeId: string
  appearance: AppearanceTokens
  customCss?: string
  tabSession: DesktopTabSession
}

export interface StudioState {
  activeProfileId: string
  profiles: WorkspaceProfile[]
}

export type StudioPlatformKind = 'desktop' | 'android_mobile' | 'android_tablet' | 'android_tv'

export type RuleTrigger =
  | { type: 'app_launch' }
  | { type: 'time_schedule'; timeHhmm: string; days: number[] }
  | { type: 'screen_enter'; screen: StudioScreenKind }
  | { type: 'playback_start'; mediaType?: string; pluginId?: string }
  | { type: 'playback_end' }
  | { type: 'fullscreen_changed'; fullscreen: boolean }
  | { type: 'manual' }

export type RuleCondition =
  | { type: 'time_between'; startHhmm: string; endHhmm: string }
  | { type: 'time_range'; startHour: number; endHour: number }
  | { type: 'active_profile_is'; profileId: string }
  | { type: 'platform_is'; platform: StudioPlatformKind }
  | { type: 'media_type_is'; mediaType: string }
  | { type: 'plugin_is'; pluginId: string }
  | { type: 'is_fullscreen'; value: boolean }
  | { type: 'subtitles_enabled'; enabled: boolean }
  | { type: 'content_language'; language: string }
  | { type: 'audio_language'; language: string }
  | { type: 'subtitle_language'; language: string }
  | { type: 'network_type'; network: string }
  | { type: 'device_mode'; mode: string }
  | { type: 'is_charging'; charging: boolean }
  | { type: 'battery_below'; percent: number }
  | { type: 'orientation'; mode: string }

export type RuleAction =
  | { type: 'switch_workspace_profile'; profileId: string }
  | { type: 'apply_theme'; themeId: string }
  | { type: 'set_nav_layout'; layout: NavLayout; position?: NavPosition }
  | { type: 'toggle_browser_tabs'; enabled: boolean }
  | { type: 'navigate_screen'; screen: StudioScreenKind }
  | { type: 'open_plugin_module'; pluginId: string; moduleId: string }
  | { type: 'show_notification'; title: string; message: string }
  | { type: 'set_brightness'; percent: number }
  | { type: 'set_device_brightness'; enabled: boolean }
  | { type: 'set_volume'; percent: number }
  | { type: 'set_playback_speed'; speed: number }
  | { type: 'set_aspect_mode'; mode: string }
  | { type: 'set_subtitles_enabled'; enabled: boolean }
  | { type: 'set_subtitle_size'; fontSizePx: number; bold?: boolean }
  | { type: 'set_subtitle_language'; language: string }
  | { type: 'set_subtitle_source'; source: string }
  | { type: 'set_audio_language'; language: string }
  | { type: 'set_auto_play_next'; enabled: boolean }
  | { type: 'apply_player_profile'; profileId: string }
  | { type: 'clear_cache' }
  | { type: 'check_new_episodes' }

export interface PlayerProfileSettings {
  brightnessPercent?: number | null
  useDeviceBrightness?: boolean | null
  volumePercent?: number | null
  playbackSpeed?: number | null
  aspectMode?: string | null
  subtitlesEnabled?: boolean | null
  preferredSubtitleLanguage?: string | null
  preferredSubtitleSource?: string | null
  preferredAudioLanguage?: string | null
  subtitleFontSizePx?: number | null
  subtitleBold?: boolean | null
  autoPlayNext?: boolean | null
}

export interface PlayerProfile {
  id: string
  name: string
  enabled: boolean
  conditionLogic: 'all' | 'any'
  conditions: RuleCondition[]
  settings: PlayerProfileSettings
}

export interface AutomationRule {
  id: string
  name: string
  enabled: boolean
  trigger: RuleTrigger
  conditionLogic: 'all' | 'any'
  conditions: RuleCondition[]
  actions: RuleAction[]
}

export interface StudioPresetBundle {
  schemaVersion: number
  profile: WorkspaceProfile
  theme?: ThemeSpec
  rules: AutomationRule[]
}

export interface WidgetCatalogEntry {
  widgetId: string
  source: string
  pluginId?: string
  moduleId?: string
  title: string
  description: string
  category: string
  icon: string
  supportedScreens: StudioScreenKind[]
  defaultCols: number
  minCols: number
  maxCols: number
  defaultHeight: string
  resizable: boolean
  configurable: boolean
  removable: boolean
}

export type UiDslAction =
  | { kind: 'open_details'; nativeId: string }
  | { kind: 'play_stream'; streamId: string; title?: string }
  | { kind: 'open_search'; query: string; filters?: Record<string, string> }
  | { kind: 'navigate_module'; moduleId: string }
  | { kind: 'run_plugin_action'; actionId: string; payload?: Record<string, unknown> }
  | { kind: 'refresh_module' }
  | { kind: 'show_toast'; message: string }

export type UiDslNode = { type: string; [key: string]: unknown }

export interface UiDslDocument {
  schemaVersion: number
  title?: string
  badge?: string
  refreshSecs?: number
  root: UiDslNode
}

export interface CompanionShareOffer {
  url: string
  pin: string
  expiresSecs: number
}

export interface EpisodeSubscription {
  pluginId: string
  nativeId: string
  title: string
  posterUrl?: string
  knownEpisodeCount: number
  lastSeason: number
  lastEpisode: number
  lastCheckedEpochMs: number
  enabled: boolean
}

export interface NewEpisodeAlert {
  pluginId: string
  nativeId: string
  title: string
  posterUrl?: string
  previousEpisodeCount: number
  currentEpisodeCount: number
  newEpisodeCount: number
  latestSeason: number
  latestEpisode: number
  latestEpisodeTitle?: string
  detectedAtEpochMs: number
}
