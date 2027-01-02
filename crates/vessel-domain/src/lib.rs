//! Core domain types, errors, and port traits for Vessel.

pub mod auth;
pub mod debrid;
pub mod error;
pub mod event;
pub mod ids;
pub mod magnet;
pub mod media;
#[cfg(feature = "http-client")]
pub mod net;
pub mod net_guard;
pub mod notifications;
pub mod paths;
pub mod plugin;
pub mod ports;
pub mod stream;
pub mod studio;
pub mod ui;
pub mod ui_dsl;

pub use auth::{
    CloudSyncProviderKind, CloudSyncStatus, OAuthClientConfig, OAuthDevicePrompt, OAuthFlowKind,
    OAuthProviderKind, OAuthStartResult, OAuthTokenBundle, TrackerAccountStatus,
    TrackerProviderKind, TrackerSyncAction, TrackerSyncStatus, VesselCloudPairingPrompt,
};
pub use debrid::{
    DebridAccountStatus, DebridCacheInfo, DebridCacheState, DebridCloudItem, DebridCloudStatus,
    DebridPreferences, DebridProvider, DebridProviderKind, DebridResolution, DebridResolveOutcome,
    RealDebridDeviceAuthPoll, RealDebridDeviceAuthStart, ResolveDebridRequest, ResolvedHttpLink,
    TorrentTarget,
};
pub use error::{VesselError, VesselResult, format_error_chain};
pub use event::{
    DownloadProgressSnapshot, DownloadStatus, EngineEvent, LogLevel, PlayerStateSnapshot,
};
pub use ids::{ExternalIds, MediaRef, PluginId};
pub use magnet::{
    ParsedMagnet, build_magnet_uri, extract_info_hash, normalize_info_hash, parse_magnet_uri,
};
pub use media::{
    ContentRating, Episode, EpisodeProgressBatchItem, EpisodeTag, LibraryStats, LinkedMediaSource,
    MediaDetail, MediaRelation, MediaSummary, MediaType, PlaybackProgress, RelationKind,
    SeasonSummary,
};
#[cfg(feature = "http-client")]
pub use net::http_client_builder;
pub use net_guard::{is_forbidden_hostname, is_forbidden_ip};
pub use notifications::{EpisodeSubscription, NewEpisodeAlert};
pub use paths::VesselPaths;
pub use plugin::{
    ContentCategory, CrossSourceConfidence, CrossSourceMatch, PluginCapability, PluginManifest,
    PluginSettingField, PluginUiModuleDecl, PluginUiModuleSurface, PluginWidgetPermissions,
    RegistryIndex, RepoIndex, RepoPluginEntry, SettingDefault, SettingFieldType,
    SettingSelectOption, SharedExtractorsRef, ShortcodeStoreEntry, ShortcodeStorePluginPreview,
    TitlesIntegrationMode,
};
pub use ports::{
    ChallengeResolver, ContentProvider, DomainGrantSource, DomainSession, EventSink, HomeFeed,
    HomeSection, HomeSectionLayout, LibraryItem, LibraryStatus, PlaybackRequest, PlayerBackend,
    ResolvedSubtitle, SearchPage, SecretStore, StoragePort, SubtitleCandidate, SubtitleProvider,
    SubtitleQuery, WebViewFetchOutcome, normalize_session_host,
};
pub use stream::{
    AudioPriority, AudioType, PlaybackStats, SkipSegment, SkipSegmentType, StreamCandidate,
    StreamFlag, StreamKind, StreamResult, SubtitleFormat, SubtitleSource, SubtitleTrack,
    TorrentMeta,
};
pub use studio::{
    AppearanceTokens, AutomationRule, BackgroundMediaMode, ConditionLogic, DesktopTabSession,
    NavItemEntry, NavItemKind, NavItemSection, PlatformBlueprint, PlayerProfile,
    PlayerProfileSettings, RuleAction, RuleCondition, RuleTrigger, ScreenWidgetPlacement,
    SplitLayoutMode, StudioPlatformKind, StudioPresetBundle, StudioScreenKind, StudioState,
    TabBarPosition, TabEntry, TabGroup, ToolbarAppearanceConfig, TopBarConfig, WidgetCatalogEntry,
    WidgetSizePreset, WorkspaceProfile, builtin_core_widget_catalog, builtin_studio_profiles,
    evaluate_rule_conditions,
};
pub use ui::{
    AdvancedUiPreferences, AndroidDeviceMode, AndroidPlayerEngine, CardAspectRatio,
    CardPreferences, ContinueWatchingStyle, CornerStyle, CrossSourcePreferences,
    DetailsPreferences, DualSubtitlePreferences, EpisodeListLayout, FavoriteLiveChannel,
    HeroBannerMode, HomePreferences, HomePreset, LiveTvCardAspect, LiveTvLogoStyle,
    LiveTvPreferences, LiveTvViewMode, MobileNavLayout, NavLayout, NavModule, NavPosition,
    NavSystemModule, NavSystemPlacement, PlayClickBehavior, PlaybackPreferences, ShellPreferences,
    ThemeColors, ThemeSpec, TvNavLayout, UiDensity, UiPreferences, builtin_themes,
};
pub use ui_dsl::{
    UiDslAction, UiDslDocument, UiDslKeyValue, UiDslMediaItem, UiDslNode, UiDslSelectOption,
    UiDslTab, UiDslTimelineEntry,
};

/// Returns the crate version embedded at compile time from `Cargo.toml`.
pub fn domain_version() -> &'static str {
    env!("CARGO_PKG_VERSION")
}

#[cfg(test)]
mod tests {
    use crate::domain_version;

    #[test]
    fn domain_version_matches_workspace() {
        assert!(!domain_version().is_empty());
        assert_eq!(domain_version(), env!("CARGO_PKG_VERSION"));
    }
}
