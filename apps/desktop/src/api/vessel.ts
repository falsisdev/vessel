import { invoke } from '@tauri-apps/api/core'
import { listen, type UnlistenFn } from '@tauri-apps/api/event'
import type {
  AppUpdateInfo,
  BackupImportMode,
  ContinueWatchingEntry,
  DownloadKind,
  EmbeddedCapabilities,
  EngineEvent,
  EngineInfo,
  EpgNowNext,
  ExternalIds,
  HomeShelfResult,
  IptvKind,
  LibraryItem,
  LibraryStatus,
  LocalPlaybackBundle,
  MediaDetail,
  MediaType,
  PlaybackProgress,
  PluginListEntry,
  PluginUpdateInfo,
  ResolvedSource,
  SkipSegment,
  StoredDownload,
  StoredIptvChannel,
  StoredIptvProfile,
  StreamCandidate,
  StreamResult,
  SubtitlePluginInfo,
  SubtitleQuery,
  SubtitleSearchOutcome,
  SubtitleTrack,
  ThemeSpec,
  UiPreferences,
  UpdateDownloadProgress,
  UpdatePluginResult,
  UpdatePreferences,
  BatchUpdateResult,
} from '@/types/vessel'

export function isTauriRuntime(): boolean {
  return typeof window !== 'undefined' && '__TAURI_INTERNALS__' in window
}

async function call<T>(command: string, args?: Record<string, unknown>): Promise<T> {
  if (!isTauriRuntime()) {
    throw new Error(`[VesselDesktopError]: Tauri runtime unavailable for '${command}'`)
  }
  return invoke<T>(command, args)
}

export async function listenVesselEvents(
  handler: (event: EngineEvent) => void,
): Promise<UnlistenFn> {
  if (!isTauriRuntime()) {
    return () => {}
  }
  return listen<EngineEvent>('vessel://event', (msg) => handler(msg.payload))
}

export const vesselApi = {
  getEngineInfo: () => call<EngineInfo>('get_engine_info'),
  setAlwaysProxy: (enabled: boolean) => call<void>('set_always_proxy', { enabled }),
  setAllowLanProxy: (enabled: boolean) => call<void>('set_allow_lan_proxy', { enabled }),
  setMetadataEnabled: (enabled: boolean) => call<void>('set_metadata_enabled', { enabled }),
  setTmdbApiKey: (apiKey: string) => call<void>('set_tmdb_api_key', { apiKey }),
  setSimklClientId: (clientId: string) => call<void>('set_simkl_client_id', { clientId }),
  setDownloadDirectory: (path?: string | null) =>
    call<string>('set_download_directory', { path: path ?? null }),
  pickDownloadDirectory: () => call<string | null>('pick_download_directory'),

  getUiPreferences: () => call<UiPreferences>('get_ui_preferences'),
  setUiPreferences: (prefs: UiPreferences) => call<void>('set_ui_preferences', { prefs }),
  getAppSetting: (key: string) => call<string | null>('get_app_setting', { key }),
  setAppSetting: (key: string, value: string) => call<void>('set_app_setting', { key, value }),

  listThemes: () => call<ThemeSpec[]>('list_themes'),
  importThemeJson: (json: string) => call<ThemeSpec>('import_theme_json', { json }),
  listCustomLocales: () => call<string[]>('list_custom_locales'),
  loadCustomLocale: (lang: string) =>
    call<Record<string, unknown> | null>('load_custom_locale', { lang }),

  listPlugins: () => call<PluginListEntry[]>('list_plugins'),
  resolveSource: (rawInput: string) => call<ResolvedSource>('resolve_source', { rawInput }),
  installSource: (rawInput: string, repoId?: string) =>
    call<{ pluginId: string; badge: string }>('install_source', { rawInput, repoId }),
  setPluginEnabled: (pluginId: string, enabled: boolean) =>
    call<void>('set_plugin_enabled', { pluginId, enabled }),
  uninstallPlugin: (pluginId: string) => call<void>('uninstall_plugin', { pluginId }),
  checkPluginUpdates: () => call<PluginUpdateInfo[]>('check_plugin_updates'),
  updatePlugin: (pluginId: string) => call<UpdatePluginResult>('update_plugin', { pluginId }),
  updateAllPlugins: () => call<BatchUpdateResult>('update_all_plugins'),
  checkPluginsHealth: () =>
    call<Array<{ pluginId: string; pluginName: string; ok: boolean; latencyMs: number; sectionCount: number; error?: string | null }>>('check_plugins_health'),
  listWebdavDirectory: (baseUrl: string, username?: string, password?: string) =>
    call<Array<{ name: string; url: string; isDir: boolean; sizeBytes?: number | null; contentType?: string | null }>>('list_webdav_directory', { baseUrl, username, password }),
  resolveWebdavStream: (title: string, mediaUrl: string, username?: string, password?: string) =>
    call<string>('resolve_webdav_stream', { title, mediaUrl, username, password }),
  grantPluginDomain: (pluginId: string, domain: string, permanent: boolean) =>
    call<void>('grant_plugin_domain', { pluginId, domain, permanent }),
  revokePluginDomain: (pluginId: string, domain: string) =>
    call<void>('revoke_plugin_domain', { pluginId, domain }),
  exportPluginPack: () => call<string>('export_plugin_pack'),
  discoverCatalog: (query: {
    mediaType: string
    genre?: string | null
    year?: number | null
    sort: string
    language?: string | null
    minRating?: number | null
    page: number
  }) =>
    call<{
      items: Array<{
        canonicalId: string
        nativeId: string
        provider: string
        title: string
        mediaType: 'movie' | 'series' | 'live'
        isAnime: boolean
        poster?: string
        backdrop?: string
        year?: number
        rating?: number
        synopsis?: string
        genres: string[]
      }>
      page: number
      hasMore: boolean
      source: string
    }>('discover_catalog', { query }),
  getAiringSchedule: () =>
    call<
      Array<{
        id: string
        title: string
        mediaType: 'movie' | 'series' | 'live'
        isAnime: boolean
        poster?: string
        episode?: number
        airingAtEpochMs: number
        source: string
        pluginId: string
        nativeId: string
      }>
    >('get_airing_schedule'),
  getPluginSettings: (pluginId: string) =>
    call<Record<string, unknown>>('get_plugin_settings', { pluginId }),
  setPluginSettings: (pluginId: string, values: Record<string, unknown>) =>
    call<void>('set_plugin_settings', { pluginId, values }),

  getHomeFeeds: (pluginIds?: string[] | null) =>
    call<HomeShelfResult[]>('get_home_feeds', {
      pluginIds: pluginIds === null ? undefined : pluginIds,
    }),
  getCachedHomeFeeds: (pluginIds?: string[] | null) =>
    call<import('@/types/vessel').CachedHomeShelf[]>('get_cached_home_feeds', {
      pluginIds: pluginIds === null ? undefined : pluginIds,
    }),
  startHomeFeeds: (pluginIds?: string[] | null) =>
    call<string>('start_home_feeds', {
      pluginIds: pluginIds === null ? undefined : pluginIds,
    }),
  searchAll: (
    query: string,
    filters?: Record<string, string>,
    page = 1,
    pluginIds?: string[],
  ) => call<string>('search_all', { query, filters, page, pluginIds }),
  cancelSearch: () => call<void>('cancel_search'),
  getDetailsWithEnrichment: (pluginId: string, nativeId: string, preferredLang = 'en') =>
    call<MediaDetail>('get_details_with_enrichment', { pluginId, nativeId, preferredLang }),
  getVirtualMetadataDetail: (
    canonicalId: string,
    titleHint?: string,
    mediaTypeHint?: MediaType,
    preferredLang = 'en',
  ) =>
    call<MediaDetail>('get_virtual_metadata_detail', {
      canonicalId,
      titleHint: titleHint ?? null,
      mediaTypeHint: mediaTypeHint ?? null,
      preferredLang,
    }),
  getStreams: (pluginId: string, episodeId: string) =>
    call<StreamResult>('get_streams', { pluginId, episodeId }),
  getStreamsWithLinked: (payload: {
    pluginId: string
    nativeId: string
    episodeId: string
    season: number
    episode: number
    absoluteEpisode?: number
    isMovie: boolean
    externalIds?: ExternalIds
  }) => call<StreamResult>('get_streams_with_linked', payload),
  startStreamsWithLinked: (payload: {
    pluginId: string
    nativeId: string
    episodeId: string
    season: number
    episode: number
    absoluteEpisode?: number
    isMovie: boolean
    externalIds?: ExternalIds
  }) => call<string>('start_streams_with_linked', payload),
  stopActiveTorrentSessions: () => call<void>('stop_active_torrent_sessions'),
  getDebridOverview: () => call<import('@/types/vessel').DebridOverview>('get_debrid_overview'),
  setDebridPreferences: (prefs: import('@/types/vessel').DebridPreferences) =>
    call<import('@/types/vessel').DebridPreferences>('set_debrid_preferences', { prefs }),
  saveDebridApiKey: (provider: string, apiKey: string) =>
    call<void>('save_debrid_api_key', { provider, apiKey }),
  removeDebridCredentials: (provider: string) =>
    call<void>('remove_debrid_credentials', { provider }),
  startRealDebridDeviceAuth: () =>
    call<import('@/types/vessel').RealDebridDeviceAuthStart>('start_real_debrid_device_auth'),
  pollRealDebridDeviceAuth: (deviceCode: string) =>
    call<import('@/types/vessel').RealDebridDeviceAuthPoll>('poll_real_debrid_device_auth', {
      deviceCode,
    }),
  probeTorrentCache: (candidates: StreamCandidate[]) =>
    call<StreamCandidate[]>('probe_torrent_cache', { candidates }),
  resolveTorrentCandidate: (request: {
    url: string
    torrent?: import('@/types/vessel').TorrentMeta
    preferredTarget?: string
    allowUncachedQueue?: boolean
    season?: number
    episode?: number
  }) => call<import('@/types/vessel').DebridResolution>('resolve_torrent_candidate', { request }),
  listDebridCloud: () => call<import('@/types/vessel').DebridCloudItem[]>('list_debrid_cloud'),
  deleteDebridCloud: (target: string, torrentId: string) =>
    call<void>('delete_debrid_cloud', { target, torrentId }),
  unrestrictDebridCloudLink: (target: string, link: string) =>
    call<{ url: string; headers?: Record<string, string>; filename?: string; sizeBytes?: number }>(
      'unrestrict_debrid_cloud_link',
      { target, link },
    ),
  setStreamAddonAutoEnabled: (pluginId: string, enabled: boolean) =>
    call<void>('set_stream_addon_auto_enabled', { pluginId, enabled }),
  getPlaybackStats: () => call<import('@/types/vessel').PlaybackStats>('get_playback_stats'),
  searchPluginSync: (pluginId: string, query: string, page = 1) =>
    call<{ items: import('@/types/vessel').MediaSummary[]; hasMore: boolean }>('search_plugin_sync', {
      pluginId,
      query,
      page,
    }),
  searchMetadata: (
    query: string,
    provider: import('@/types/vessel').MetadataProviderFilter = 'all',
    preferredLang = 'en',
  ) =>
    call<import('@/types/vessel').MetadataSearchResponse>('search_metadata', {
      query,
      provider,
      preferredLang,
    }),
  getLinkedSources: (pluginId: string, nativeId: string) =>
    call<import('@/types/vessel').LinkedMediaSource[]>('get_linked_sources', {
      pluginId,
      nativeId,
    }),
  setLinkedSources: (
    pluginId: string,
    nativeId: string,
    sources: import('@/types/vessel').LinkedMediaSource[],
  ) =>
    call<import('@/types/vessel').LinkedMediaSource[]>('set_linked_sources', {
      pluginId,
      nativeId,
      sources,
    }),
  setMetadataOverride: (
    pluginId: string,
    nativeId: string,
    canonicalId: string | null,
    isDisabled: boolean,
  ) => call<void>('set_metadata_override', { pluginId, nativeId, canonicalId, isDisabled }),

  listLibrary: (status?: LibraryStatus) => call<LibraryItem[]>('list_library', { status }),
  upsertLibrary: (item: LibraryItem) => call<void>('upsert_library', { item }),
  deleteLibraryItem: (pluginId: string, nativeId: string) =>
    call<void>('delete_library_item', { pluginId, nativeId }),
  batchMarkEpisodesWatched: (payload: {
    pluginId: string
    nativeId: string
    canonicalId?: string
    title?: string
    posterUrl?: string
    backdropUrl?: string
    episodes: import('@/types/vessel').EpisodeProgressBatchItem[]
    completed: boolean
  }) => call<void>('batch_mark_episodes_watched', { payload }),
  getLibraryStats: () => call<import('@/types/vessel').LibraryStats>('get_library_stats'),

  preparePlaybackUrl: (candidate: StreamCandidate) =>
    call<string>('prepare_playback_url', { candidate }),
  clearRuntimeCaches: () => call<void>('clear_runtime_caches'),
  fetchSubtitleText: (url: string, headers?: Record<string, string>) =>
    call<string>('fetch_subtitle_text', { url, headers }),
  playCandidate: (payload: {
    pluginId: string
    nativeId: string
    canonicalId?: string
    season: number
    episode: number
    absoluteEpisode?: number
    mediaType: MediaType
    candidate: StreamCandidate
    extraSubtitles?: SubtitleTrack[]
    startPositionMs?: number
    title?: string
  }) => call<string>('play_candidate', { payload }),
  playerPlay: () => call<void>('player_play'),
  playerPause: () => call<void>('player_pause'),
  playerSeek: (positionMs: number) => call<void>('player_seek', { positionMs }),
  playerStop: () => call<void>('player_stop'),
  embeddedMpvCapabilities: () => call<EmbeddedCapabilities>('embedded_mpv_capabilities'),
  embeddedMpvLoad: (payload: { candidate: StreamCandidate; startPositionMs?: number }) =>
    call<string>('embedded_mpv_load', { payload }),
  embeddedMpvPlay: () => call<void>('embedded_mpv_play'),
  embeddedMpvPause: () => call<void>('embedded_mpv_pause'),
  embeddedMpvSeek: (positionMs: number) => call<void>('embedded_mpv_seek', { positionMs }),
  embeddedMpvSeekLiveEdge: () => call<void>('embedded_mpv_seek_live_edge'),
  embeddedMpvSetTlsVerify: (verify: boolean) => call<void>('embedded_mpv_set_tls_verify', { verify }),
  embeddedMpvSetSubtitleDelayMs: (delayMs: number) =>
    call<void>('embedded_mpv_set_subtitle_delay_ms', { delayMs }),
  embeddedMpvSetAudioDelayMs: (delayMs: number) =>
    call<void>('embedded_mpv_set_audio_delay_ms', { delayMs }),
  embeddedMpvSelectSecondarySubtitleTrack: (trackId: number | null) =>
    call<void>('embedded_mpv_select_secondary_subtitle_track', { trackId }),
  cancelStreams: (requestId: string) => call<void>('cancel_streams', { requestId }),
  embeddedMpvSetVolume: (volume: number) => call<void>('embedded_mpv_set_volume', { volume }),
  embeddedMpvSetSpeed: (speed: number) => call<void>('embedded_mpv_set_speed', { speed }),
  embeddedMpvSetFitMode: (mode: 'contain' | 'cover' | 'fill') =>
    call<void>('embedded_mpv_set_fit_mode', { mode }),
  embeddedMpvSelectAudioTrack: (trackId: number) =>
    call<void>('embedded_mpv_select_audio_track', { trackId }),
  embeddedMpvSelectSubtitleTrack: (trackId: number | null) =>
    call<void>('embedded_mpv_select_subtitle_track', { trackId }),
  embeddedMpvStop: (destroy = false) => call<void>('embedded_mpv_stop', { destroy }),
  addSubtitle: (track: SubtitleTrack) => call<void>('add_subtitle', { track }),
  setSubtitleDelay: (delayMs: number) => call<void>('set_subtitle_delay', { delayMs }),
  listSubtitlePlugins: () => call<SubtitlePluginInfo[]>('list_subtitle_plugins'),
  searchSubtitles: (query: SubtitleQuery, targetPlugins?: string[]) =>
    call<SubtitleSearchOutcome>('search_subtitles', { query, targetPlugins: targetPlugins ?? null }),
  resolveSubtitle: (pluginId: string, subtitleId: string, lang: string, label: string) =>
    call<SubtitleTrack>('resolve_subtitle', { pluginId, subtitleId, lang, label }),

  recordProgress: (progress: PlaybackProgress) => call<void>('record_progress', { progress }),
  getWatchProgress: (pluginId: string, nativeId: string, season: number, episode: number) =>
    call<PlaybackProgress | null>('get_watch_progress', { pluginId, nativeId, season, episode }),
  listMediaWatchProgress: (pluginId: string, nativeId: string) =>
    call<PlaybackProgress[]>('list_media_watch_progress', { pluginId, nativeId }),
  listAllWatchProgress: (limit = 200) =>
    call<PlaybackProgress[]>('list_all_watch_progress', { limit }),
  listContinueWatching: (limit = 16) =>
    call<ContinueWatchingEntry[]>('list_continue_watching', { limit }),
  deleteWatchProgress: (pluginId: string, nativeId: string) =>
    call<void>('delete_watch_progress', { pluginId, nativeId }),
  getSkipSegments: (payload: {
    pluginId?: string
    nativeId?: string
    mediaType: MediaType
    isAnime?: boolean
    externalIds?: ExternalIds
    season?: number
    episode?: number
    absoluteEpisode?: number
    durationMs?: number
    pluginSegments?: SkipSegment[]
  }) => call<SkipSegment[]>('get_skip_segments', { payload }),

  listIptvProfiles: () => call<StoredIptvProfile[]>('list_iptv_profiles'),
  upsertIptvProfile: (payload: {
    id: string
    name: string
    kind: IptvKind
    serverUrl: string
    username?: string
    password?: string
    epgUrl?: string
    userAgent?: string
  }) => call<StoredIptvProfile>('upsert_iptv_profile', { payload }),
  deleteIptvProfile: (profileId: string) => call<void>('delete_iptv_profile', { profileId }),
  syncIptvProfile: (profileId: string) => call<number>('sync_iptv_profile', { profileId }),
  syncIptvEpg: (profileId: string) => call<number>('sync_iptv_epg', { profileId }),
  searchIptvChannelsPaged: (params: {
    profileId?: string
    query?: string
    groupTitle?: string
    favoritesOnly?: boolean
    limit?: number
    offset?: number
  }) =>
    call<{ items: import('@/types/vessel').StoredIptvChannel[]; totalCount: number }>(
      'search_iptv_channels_paged',
      params,
    ),
  searchIptvChannels: (params: {
    profileId?: string
    query?: string
    groupTitle?: string
    favoritesOnly?: boolean
    limit?: number
  }) => call<StoredIptvChannel[]>('search_iptv_channels', params),
  listIptvGroups: (profileId: string) => call<string[]>('list_iptv_groups', { profileId }),
  setIptvFavorite: (channelId: number, isFavorite: boolean) =>
    call<void>('set_iptv_favorite', { channelId, isFavorite }),
  getEpgNowNext: (profileId: string, channelTvgId: string, nowTs: number) =>
    call<EpgNowNext>('get_epg_now_next', { profileId, channelTvgId, nowTs }),
  playIptvChannel: (channel: StoredIptvChannel, profileUserAgent?: string) =>
    call<string>('play_iptv_channel', { channel, profileUserAgent }),

  listDownloads: () => call<StoredDownload[]>('list_downloads'),
  enqueueDownload: (payload: {
    pluginId: string
    nativeId: string
    title: string
    season?: number
    episode?: number
    streamLabel?: string
    kind: DownloadKind
    sourceUrl: string
    headers?: Record<string, string>
    subtitles?: SubtitleTrack[]
  }) => call<StoredDownload>('enqueue_download', { payload }),
  reorderDownloads: (orderedIds: string[]) =>
    call<void>('reorder_downloads', { orderedIds }),
  prepareLocalDownloadPlayback: (downloadId: string) =>
    call<LocalPlaybackBundle>('prepare_local_download_playback', { downloadId }),
  pauseDownload: (downloadId: string) => call<void>('pause_download', { downloadId }),
  pauseAllDownloads: () => call<void>('pause_all_downloads'),
  launchExternalPlayer: (player: string, url: string, title?: string) =>
    call<void>('launch_external_player', { player, url, title }),
  resumeDownload: (downloadId: string) => call<StoredDownload>('resume_download', { downloadId }),
  deleteDownload: (downloadId: string) => call<void>('delete_download', { downloadId }),
  getOfflineMediaDetail: (pluginId: string, nativeId: string) =>
    call<MediaDetail | null>('get_offline_media_detail', { pluginId, nativeId }),
  sendOsNotification: (title: string, body: string) =>
    call<void>('send_os_notification', { title, body }),
  listNotifications: () =>
    call<import('@/types/vessel').AppNotification[]>('list_notifications'),
  pushNotification: (payload: import('@/types/vessel').NewAppNotification) =>
    call<import('@/types/vessel').AppNotification>('push_notification', { payload }),
  setNotificationRead: (id: string, read: boolean) =>
    call<boolean>('set_notification_read', { id, read }),
  markAllNotificationsRead: () =>
    call<number>('mark_all_notifications_read'),
  deleteNotification: (id: string) =>
    call<boolean>('delete_notification', { id }),
  clearNotifications: () =>
    call<void>('clear_notifications'),

  exportBackupJson: (includeSecrets: boolean) =>
    call<string>('export_backup_json', { includeSecrets }),
  importBackupJson: (json: string, mode: BackupImportMode) =>
    call<void>('import_backup_json', { json, mode }),

  saveOAuthClientConfig: (
    provider: import('@/types/vessel').OAuthProviderKind,
    clientId: string,
    clientSecret?: string | null,
  ) =>
    call<void>('save_oauth_client_config', {
      provider,
      clientId,
      clientSecret: clientSecret ?? null,
    }),
  startOAuthLoopback: (provider: import('@/types/vessel').OAuthProviderKind) =>
    call<import('@/types/vessel').OAuthStartResult>('start_oauth_loopback', { provider }),
  startOAuthDeviceCode: (provider: import('@/types/vessel').OAuthProviderKind) =>
    call<import('@/types/vessel').OAuthDevicePrompt>('start_oauth_device_code', { provider }),
  pollOAuthDeviceCode: (
    provider: import('@/types/vessel').OAuthProviderKind,
    deviceCode: string,
  ) => call<boolean>('poll_oauth_device_code', { provider, deviceCode }),
  listTrackerAccounts: () =>
    call<import('@/types/vessel').TrackerAccountStatus[]>('list_tracker_accounts'),
  setTrackerPreferences: (
    provider: import('@/types/vessel').TrackerProviderKind,
    autoScrobble: boolean,
    syncLibrary: boolean,
  ) => call<void>('set_tracker_preferences', { provider, autoScrobble, syncLibrary }),
  disconnectTracker: (provider: import('@/types/vessel').TrackerProviderKind) =>
    call<void>('disconnect_tracker', { provider }),
  flushTrackerQueue: () => call<number>('flush_tracker_queue'),
  listFailedTrackerActions: (limit = 50) =>
    call<import('@/types/vessel').FailedTrackerAction[]>('list_failed_tracker_actions', { limit }),
  retryFailedTrackerAction: (id: number) => call<void>('retry_failed_tracker_action', { id }),
  clearFailedTrackerAction: (id: number) => call<void>('clear_failed_tracker_action', { id }),
  importFromTracker: (provider: import('@/types/vessel').TrackerProviderKind) =>
    call<{ provider: string; imported: number; skipped: number }>('import_from_tracker', { provider }),
  getCloudSyncStatus: () =>
    call<import('@/types/vessel').CloudSyncStatus>('get_cloud_sync_status'),
  setCloudSyncAuto: (enabled: boolean) => call<void>('set_cloud_sync_auto', { enabled }),
  syncGoogleDriveNow: () =>
    call<import('@/types/vessel').CloudSyncResult>('sync_google_drive_now'),
  disconnectGoogleDrive: () => call<void>('disconnect_google_drive'),
  vesselCloudCreateKey: () =>
    call<import('@/types/vessel').CloudSyncResult>('vessel_cloud_create_key'),
  vesselCloudGetRecoveryKey: () => call<string>('vessel_cloud_get_recovery_key'),
  vesselCloudConnectKey: (recoveryKey: string) =>
    call<import('@/types/vessel').CloudSyncResult>('vessel_cloud_connect_key', { recoveryKey }),
  vesselCloudStartPairing: () =>
    call<import('@/types/vessel').VesselCloudPairingPrompt>('vessel_cloud_start_pairing'),
  vesselCloudPollPairing: (pin: string) =>
    call<import('@/types/vessel').CloudSyncResult | null>('vessel_cloud_poll_pairing', { pin }),
  vesselCloudApprovePairing: (pin: string) =>
    call<void>('vessel_cloud_approve_pairing', { pin }),
  vesselCloudSyncNow: () =>
    call<import('@/types/vessel').CloudSyncResult>('vessel_cloud_sync_now'),
  vesselCloudDisconnect: () => call<void>('vessel_cloud_disconnect'),

  getUpdatePreferences: () => call<UpdatePreferences>('get_update_preferences'),
  setAutoCheckUpdates: (enabled: boolean) => call<void>('set_auto_check_updates', { enabled }),
  skipAppUpdateVersion: (version?: string | null) =>
    call<void>('skip_app_update_version', { version: version ?? null }),
  checkAppUpdate: () => call<AppUpdateInfo>('check_app_update'),
  downloadAndOpenUpdate: (downloadUrl: string, fileName: string) =>
    call<string>('download_and_open_update', { downloadUrl, fileName }),
  openExternalUrl: (url: string) =>
    isTauriRuntime()
      ? call<void>('open_external_url', { url })
      : Promise.resolve(void window.open(url, '_blank', 'noopener,noreferrer')),
  openDownloadsFolder: () =>
    isTauriRuntime() ? call<void>('open_downloads_folder') : Promise.resolve(),

  getStudioState: () => call<import('@/types/vessel').StudioState>('get_studio_state'),
  saveStudioState: (studio: import('@/types/vessel').StudioState) =>
    call<import('@/types/vessel').StudioState>('save_studio_state', { studio }),
  listEpisodeSubscriptions: () =>
    call<import('@/types/vessel').EpisodeSubscription[]>('list_episode_subscriptions'),
  toggleEpisodeSubscription: (subscription: import('@/types/vessel').EpisodeSubscription) =>
    call<boolean>('toggle_episode_subscription', { subscription }),
  checkNewEpisodes: () =>
    call<import('@/types/vessel').NewEpisodeAlert[]>('check_new_episodes'),
  activateWorkspaceProfile: (profileId: string) =>
    call<import('@/types/vessel').StudioState>('activate_workspace_profile', { profileId }),
  exportStudioPreset: (profileId: string, theme?: ThemeSpec | null) =>
    call<string>('export_studio_preset', { profileId, theme: theme ?? null }),
  importStudioPreset: (json: string) =>
    call<import('@/types/vessel').StudioPresetBundle>('import_studio_preset', { json }),
  listAutomationRules: () =>
    call<import('@/types/vessel').AutomationRule[]>('list_automation_rules'),
  saveAutomationRules: (rules: import('@/types/vessel').AutomationRule[]) =>
    call<void>('save_automation_rules', { rules }),
  saveUserTheme: (theme: ThemeSpec) => call<ThemeSpec>('save_user_theme', { theme }),
  deleteUserTheme: (themeId: string) => call<void>('delete_user_theme', { themeId }),
  listWidgetCatalog: () =>
    call<import('@/types/vessel').WidgetCatalogEntry[]>('list_widget_catalog'),
  listShortcodeStore: () =>
    call<import('@/types/vessel').ShortcodeStoreEntry[]>('list_shortcode_store'),
  discoverCrossSourceMatches: (args: {
    excludePluginId?: string
    title: string
    originalTitle?: string
    year?: number
    mediaType: 'movie' | 'series' | 'live'
  }) =>
    call<import('@/types/vessel').CrossSourceMatch[]>('discover_cross_source_matches', {
      excludePluginId: args.excludePluginId ?? null,
      title: args.title,
      originalTitle: args.originalTitle ?? null,
      year: args.year ?? null,
      mediaType: args.mediaType,
    }),
  startCrossSourceDiscovery: (args: {
    excludePluginId?: string
    title: string
    originalTitle?: string
    year?: number
    mediaType: 'movie' | 'series' | 'live'
  }) =>
    call<string>('start_cross_source_discovery', {
      excludePluginId: args.excludePluginId ?? null,
      title: args.title,
      originalTitle: args.originalTitle ?? null,
      year: args.year ?? null,
      mediaType: args.mediaType,
    }),
  renderPluginUiModule: (
    pluginId: string,
    moduleId: string,
    context?: Record<string, unknown>,
  ) =>
    call<import('@/types/vessel').UiDslDocument>('render_plugin_ui_module', {
      pluginId,
      moduleId,
      context: context ?? {},
    }),
  dispatchPluginUiAction: (
    pluginId: string,
    moduleId: string,
    actionId: string,
    payload?: Record<string, unknown>,
  ) =>
    call<unknown>('dispatch_plugin_ui_action', {
      pluginId,
      moduleId,
      actionId,
      payload: payload ?? {},
    }),
  publishCompanionTvBlueprint: (profileId: string) =>
    call<import('@/types/vessel').CompanionShareOffer>('publish_companion_tv_blueprint', {
      profileId,
    }),
  fetchCompanionTvBlueprint: (url: string) =>
    call<import('@/types/vessel').WorkspaceProfile>('fetch_companion_tv_blueprint', { url }),
  solveChallengeInteractive: (url: string) =>
    call<{ host: string; cookieHeader: string; userAgent: string; createdAt: string; expiresAt: string }>(
      'solve_challenge_interactive',
      { url },
    ),
  clearWebviewSessions: () => call<number>('clear_webview_sessions'),
  getWebviewEnabled: () => call<boolean>('get_webview_enabled'),
  setWebviewEnabled: (enabled: boolean) => call<void>('set_webview_enabled', { enabled }),
}

export interface ParsedChallengeError {
  pluginId: string
  host: string
  url: string
}

const CHALLENGE_ERR_RE =
  /\[VesselChallengeRequiredError\]: plugin '([^']+)' requires browser verification for '([^']+)' \((.+)\)/

export function parseChallengeRequiredError(err: unknown): ParsedChallengeError | null {
  const msg = String(err ?? '')
  const match = CHALLENGE_ERR_RE.exec(msg)
  if (!match || !match[1] || !match[2] || !match[3]) {
    return null
  }
  return {
    pluginId: match[1],
    host: match[2],
    url: match[3],
  }
}

export async function listenUpdateProgress(
  handler: (progress: UpdateDownloadProgress) => void,
): Promise<UnlistenFn> {
  if (!isTauriRuntime()) {
    return () => {}
  }
  return listen<UpdateDownloadProgress>('vessel://update-progress', (msg) => handler(msg.payload))
}
