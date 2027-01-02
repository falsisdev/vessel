//! Tauri IPC command handlers delegating cleanly to `VesselEngine`.

use std::collections::BTreeMap;
use std::fs;
use std::sync::Arc;

use serde::{Deserialize, Serialize};
use tauri::{AppHandle, State};
use tokio::task::JoinSet;
use vessel_player_mpv::embedded::{EmbeddedFitMode, MpvEmbeddedPlayer};

use crate::embedded_player::EmbeddedPlayerHost;
use vessel_domain::{
    AutomationRule, CloudSyncStatus, DebridAccountStatus, DebridCloudItem, DebridPreferences,
    DebridProviderKind, DebridResolution, ExternalIds, HomeSection, LibraryItem, LibraryStatus,
    LinkedMediaSource, MediaDetail, MediaRef, MediaType, OAuthClientConfig, OAuthDevicePrompt,
    OAuthProviderKind, OAuthStartResult, PlaybackProgress, PlaybackStats, PluginId, PluginManifest,
    RealDebridDeviceAuthPoll, RealDebridDeviceAuthStart, RepoIndex, ResolveDebridRequest,
    ResolvedHttpLink, SearchPage, SkipSegment, StreamCandidate, StreamResult, StudioPresetBundle,
    StudioState, SubtitleQuery, SubtitleTrack, ThemeSpec, TrackerAccountStatus,
    TrackerProviderKind, UiDslDocument, UiPreferences, VesselCloudPairingPrompt, VesselError,
    VesselPaths, VesselResult, WidgetCatalogEntry, WorkspaceProfile,
};
use vessel_engine::{
    CloudSyncResult, CompanionShareOffer, DownloadRequest, EpgNowNext, IptvKind, IptvProfile,
    LocalPlaybackBundle, MetadataProviderFilter, MetadataSearchResponse, PlayCandidateRequest,
    SIMKL_CLIENT_ID_SECRET, SkipQuery, SubtitlePluginInfo, SubtitleSearchOutcome,
    TMDB_API_KEY_SECRET, VesselEngine,
};
use vessel_plugin_rt::{ResolvedSource, SourceTrustBadge};
use vessel_storage::{
    BackupImportMode, ContinueWatchingEntry, DownloadKind, StoredDownload, StoredIptvChannel,
    StoredIptvProfile,
};

/// Shared Tauri managed state wrapping the pure-Rust engine and path layout.
pub struct AppState {
    pub engine: Arc<VesselEngine>,
    pub paths: VesselPaths,
    pub embedded_host: Arc<EmbeddedPlayerHost>,
}

fn map_err<T>(res: VesselResult<T>) -> Result<T, String> {
    res.map_err(|err| err.to_string())
}

#[derive(Debug, Clone, Serialize)]
#[serde(rename_all = "camelCase")]
pub struct EngineInfoDto {
    pub root_dir: String,
    pub downloads_dir: String,
    pub plugins_dir: String,
    pub themes_dir: String,
    pub locales_dir: String,
    pub backups_dir: String,
    pub proxy_base_url: String,
    pub always_proxy: bool,
    pub metadata_enabled: bool,
}

#[derive(Debug, Clone, Serialize)]
#[serde(rename_all = "camelCase")]
pub struct PluginListEntryDto {
    pub manifest: PluginManifest,
    pub repo_id: Option<String>,
    pub repo_icon_url: Option<String>,
    pub source_type: String,
    pub source_url: Option<String>,
    pub local_path: String,
    pub sha256: Option<String>,
    pub enabled: bool,
    pub allow_dynamic_domains: bool,
    pub allowed_domains: Vec<String>,
    pub last_latency_ms: Option<u64>,
    pub last_health_status: Option<String>,
    pub last_health_error: Option<String>,
}

#[derive(Debug, Clone, Serialize)]
#[serde(tag = "kind", rename_all = "snake_case")]
pub enum ResolvedSourceDto {
    #[serde(rename_all = "camelCase")]
    Repository {
        resolved_url: String,
        badge: String,
        repo: RepoIndex,
    },
    #[serde(rename_all = "camelCase")]
    Package {
        resolved_url: String,
        badge: String,
        manifest: PluginManifest,
        sha256: String,
    },
}

#[derive(Debug, Clone, Serialize)]
#[serde(rename_all = "camelCase")]
pub struct HomeShelfResultDto {
    pub plugin_id: String,
    pub plugin_name: String,
    pub sections: Vec<HomeSection>,
    pub error: Option<String>,
}

#[derive(Debug, Clone, Serialize)]
#[serde(rename_all = "camelCase")]
pub struct InstallResultDto {
    pub plugin_id: String,
    pub badge: String,
}

#[derive(Debug, Clone, Serialize)]
#[serde(rename_all = "camelCase")]
pub struct UpdatePluginResultDto {
    pub plugin_id: String,
    pub badge: String,
    pub version: String,
}

#[derive(Debug, Clone, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct PlayCandidatePayload {
    pub plugin_id: String,
    pub native_id: String,
    pub canonical_id: Option<String>,
    pub season: u32,
    pub episode: u32,
    pub absolute_episode: Option<u32>,
    pub media_type: MediaType,
    pub candidate: StreamCandidate,
    #[serde(default)]
    pub extra_subtitles: Vec<SubtitleTrack>,
    pub start_position_ms: Option<u64>,
    pub title: Option<String>,
}

#[derive(Debug, Clone, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct EnqueueDownloadPayload {
    pub plugin_id: String,
    pub native_id: String,
    pub title: String,
    pub season: Option<u32>,
    pub episode: Option<u32>,
    pub stream_label: Option<String>,
    pub kind: DownloadKind,
    pub source_url: String,
    #[serde(default)]
    pub headers: BTreeMap<String, String>,
    #[serde(default)]
    pub subtitles: Vec<SubtitleTrack>,
}

#[derive(Debug, Clone, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct UpsertIptvProfilePayload {
    pub id: String,
    pub name: String,
    pub kind: IptvKind,
    pub server_url: String,
    pub username: Option<String>,
    pub password: Option<String>,
    pub epg_url: Option<String>,
    pub user_agent: Option<String>,
}

fn badge_label(badge: SourceTrustBadge) -> &'static str {
    match badge {
        SourceTrustBadge::Official => "official",
        SourceTrustBadge::Community => "community",
    }
}

fn builtin_themes() -> Vec<ThemeSpec> {
    vessel_domain::builtin_themes()
}

#[tauri::command]
pub async fn get_engine_info(state: State<'_, AppState>) -> Result<EngineInfoDto, String> {
    Ok(EngineInfoDto {
        root_dir: state.paths.root().to_string_lossy().into_owned(),
        downloads_dir: state.engine.downloads_dir().to_string_lossy().into_owned(),
        plugins_dir: state.paths.plugins_dir().to_string_lossy().into_owned(),
        themes_dir: state.paths.themes_dir().to_string_lossy().into_owned(),
        locales_dir: state.paths.locales_dir().to_string_lossy().into_owned(),
        backups_dir: state.paths.backups_dir().to_string_lossy().into_owned(),
        proxy_base_url: state.engine.proxy().base_url(),
        always_proxy: state.engine.always_proxy(),
        metadata_enabled: state.engine.metadata_enabled(),
    })
}

#[tauri::command]
pub async fn set_download_directory(
    state: State<'_, AppState>,
    path: Option<String>,
) -> Result<String, String> {
    let trimmed = path.as_deref().map(str::trim).unwrap_or("");
    let target = if trimmed.is_empty() {
        state.paths.downloads_dir()
    } else {
        std::path::PathBuf::from(trimmed)
    };
    map_err(state.engine.set_downloads_dir(target.clone()))?;
    let persisted = if trimmed.is_empty() {
        String::new()
    } else {
        target.to_string_lossy().into_owned()
    };
    map_err(
        state
            .engine
            .storage()
            .set_json_setting("custom_download_dir", &persisted)
            .await,
    )?;
    Ok(state.engine.downloads_dir().to_string_lossy().into_owned())
}

#[tauri::command]
pub async fn pick_download_directory() -> Result<Option<String>, String> {
    #[cfg(target_os = "macos")]
    {
        let output = tokio::process::Command::new("osascript")
            .args([
                "-e",
                "POSIX path of (choose folder with prompt \"Select Vessel Download Directory\")",
            ])
            .output()
            .await
            .map_err(|err| format!("Failed to open folder picker: {err}"))?;
        if !output.status.success() {
            return Ok(None);
        }
        let chosen = String::from_utf8_lossy(&output.stdout).trim().to_owned();
        if chosen.is_empty() {
            Ok(None)
        } else {
            Ok(Some(chosen.trim_end_matches('/').to_owned()))
        }
    }
    #[cfg(target_os = "windows")]
    {
        let script = r#"
Add-Type -AssemblyName System.Windows.Forms
$dlg = New-Object System.Windows.Forms.FolderBrowserDialog
$dlg.Description = 'Select Vessel Download Directory'
if ($dlg.ShowDialog() -eq [System.Windows.Forms.DialogResult]::OK) {
  Write-Output $dlg.SelectedPath
}
"#;
        let output = tokio::process::Command::new("powershell")
            .args(["-NoProfile", "-Command", script])
            .output()
            .await
            .map_err(|err| format!("Failed to open folder picker: {err}"))?;
        if !output.status.success() {
            return Ok(None);
        }
        let chosen = String::from_utf8_lossy(&output.stdout).trim().to_owned();
        if chosen.is_empty() {
            Ok(None)
        } else {
            Ok(Some(chosen))
        }
    }
    #[cfg(all(unix, not(target_os = "macos")))]
    {
        let output = tokio::process::Command::new("zenity")
            .args([
                "--file-selection",
                "--directory",
                "--title=Select Vessel Download Directory",
            ])
            .output()
            .await
            .map_err(|err| format!("Failed to open folder picker: {err}"))?;
        if !output.status.success() {
            return Ok(None);
        }
        let chosen = String::from_utf8_lossy(&output.stdout).trim().to_owned();
        if chosen.is_empty() {
            Ok(None)
        } else {
            Ok(Some(chosen))
        }
    }
}

#[tauri::command]
pub async fn set_always_proxy(state: State<'_, AppState>, enabled: bool) -> Result<(), String> {
    state.engine.set_always_proxy(enabled);
    map_err(
        state
            .engine
            .storage()
            .set_json_setting("always_proxy", &enabled)
            .await,
    )
}

#[tauri::command]
pub async fn set_allow_lan_proxy(state: State<'_, AppState>, enabled: bool) -> Result<(), String> {
    state.engine.set_allow_lan_proxy(enabled);
    map_err(
        state
            .engine
            .storage()
            .set_json_setting("allow_lan_proxy", &enabled)
            .await,
    )
}

#[tauri::command]
pub async fn set_metadata_enabled(state: State<'_, AppState>, enabled: bool) -> Result<(), String> {
    state.engine.set_metadata_enabled(enabled);
    map_err(
        state
            .engine
            .storage()
            .set_json_setting("metadata_enabled", &enabled)
            .await,
    )
}

#[tauri::command]
pub async fn set_tmdb_api_key(state: State<'_, AppState>, api_key: String) -> Result<(), String> {
    let trimmed = api_key.trim();
    if trimmed.is_empty() {
        map_err(state.engine.secrets().delete(TMDB_API_KEY_SECRET).await)
    } else {
        map_err(
            state
                .engine
                .secrets()
                .set(TMDB_API_KEY_SECRET, trimmed)
                .await,
        )
    }
}

#[tauri::command]
pub async fn set_simkl_client_id(
    state: State<'_, AppState>,
    client_id: String,
) -> Result<(), String> {
    let trimmed = client_id.trim();
    if trimmed.is_empty() {
        map_err(state.engine.secrets().delete(SIMKL_CLIENT_ID_SECRET).await)
    } else {
        map_err(
            state
                .engine
                .secrets()
                .set(SIMKL_CLIENT_ID_SECRET, trimmed)
                .await,
        )
    }
}

#[tauri::command]
pub async fn get_ui_preferences(state: State<'_, AppState>) -> Result<UiPreferences, String> {
    map_err(state.engine.get_ui_preferences().await)
}

#[tauri::command]
pub async fn set_ui_preferences(
    state: State<'_, AppState>,
    prefs: UiPreferences,
) -> Result<(), String> {
    map_err(state.engine.set_ui_preferences(&prefs).await)
}

#[tauri::command]
pub async fn get_app_setting(
    state: State<'_, AppState>,
    key: String,
) -> Result<Option<String>, String> {
    map_err(state.engine.get_app_setting(&key).await)
}

#[tauri::command]
pub async fn set_app_setting(
    state: State<'_, AppState>,
    key: String,
    value: String,
) -> Result<(), String> {
    map_err(state.engine.set_app_setting(&key, &value).await)
}

#[tauri::command]
pub async fn list_themes(state: State<'_, AppState>) -> Result<Vec<ThemeSpec>, String> {
    let mut themes = builtin_themes();
    let themes_dir = state.paths.themes_dir();
    if let Ok(entries) = fs::read_dir(&themes_dir) {
        for entry in entries.flatten() {
            let path = entry.path();
            if path
                .file_name()
                .and_then(|n| n.to_str())
                .is_some_and(|name| name.ends_with(".theme.vessel"))
                && let Ok(raw) = fs::read_to_string(&path)
                && let Ok(spec) = serde_json::from_str::<ThemeSpec>(&raw)
                && spec.validate().is_ok()
            {
                if let Some(slot) = themes.iter_mut().find(|t| t.id == spec.id) {
                    *slot = spec;
                } else {
                    themes.push(spec);
                }
            }
        }
    }
    if let Ok(user_themes) = state.engine.list_user_themes().await {
        for spec in user_themes {
            if let Some(slot) = themes.iter_mut().find(|t| t.id == spec.id) {
                *slot = spec;
            } else {
                themes.push(spec);
            }
        }
    }
    Ok(themes)
}

#[tauri::command]
pub async fn import_theme_json(
    state: State<'_, AppState>,
    json: String,
) -> Result<ThemeSpec, String> {
    let spec: ThemeSpec =
        serde_json::from_str(&json).map_err(|err| format!("[VesselInvalidInputError]: {err}"))?;
    map_err(spec.validate())?;
    let themes_dir = state.paths.themes_dir();
    fs::create_dir_all(&themes_dir)
        .map_err(|err| format!("[VesselStorageError]: create themes dir: {err}"))?;
    let target = themes_dir.join(format!("{}.theme.vessel", spec.id.trim()));
    fs::write(&target, json.as_bytes())
        .map_err(|err| format!("[VesselStorageError]: write theme file: {err}"))?;
    Ok(spec)
}

#[tauri::command]
pub async fn list_custom_locales(state: State<'_, AppState>) -> Result<Vec<String>, String> {
    let mut codes = Vec::new();
    let locales_dir = state.paths.locales_dir();
    if let Ok(entries) = fs::read_dir(&locales_dir) {
        for entry in entries.flatten() {
            let path = entry.path();
            if let Some(name) = path.file_name().and_then(|n| n.to_str())
                && let Some(code) = name.strip_suffix(".json")
            {
                codes.push(code.to_string());
            }
        }
    }
    codes.sort();
    Ok(codes)
}

#[tauri::command]
pub async fn load_custom_locale(
    state: State<'_, AppState>,
    lang: String,
) -> Result<Option<BTreeMap<String, serde_json::Value>>, String> {
    let safe_lang: String = lang
        .chars()
        .filter(|c| c.is_ascii_alphanumeric() || *c == '-' || *c == '_')
        .collect();
    let path = state.paths.locales_dir().join(format!("{safe_lang}.json"));
    if !path.is_file() {
        return Ok(None);
    }
    let raw = fs::read_to_string(&path).map_err(|err| {
        format!(
            "[VesselStorageError]: read locale '{}': {err}",
            path.display()
        )
    })?;
    let parsed: BTreeMap<String, serde_json::Value> = serde_json::from_str(&raw)
        .map_err(|err| format!("[VesselInvalidInputError]: invalid locale JSON: {err}"))?;
    Ok(Some(parsed))
}

#[tauri::command]
pub async fn list_plugins(state: State<'_, AppState>) -> Result<Vec<PluginListEntryDto>, String> {
    let stored = map_err(state.engine.list_plugins().await)?;
    let mut out = Vec::with_capacity(stored.len());
    for item in stored {
        let allowed_domains = map_err(state.engine.list_allowed_domains(&item.manifest.id).await)?;
        let health = state.engine.plugin_health(item.manifest.id.as_str());
        out.push(PluginListEntryDto {
            manifest: item.manifest,
            repo_id: item.repo_id,
            repo_icon_url: item.repo_icon_url,
            source_type: item.source_type,
            source_url: item.source_url,
            local_path: item.local_path,
            sha256: item.sha256,
            enabled: item.enabled,
            allow_dynamic_domains: item.allow_dynamic_domains,
            allowed_domains,
            last_latency_ms: health.as_ref().map(|h| h.last_latency_ms),
            last_health_status: health.as_ref().map(|h| h.last_status.clone()),
            last_health_error: health.and_then(|h| h.last_error),
        });
    }
    Ok(out)
}

#[tauri::command]
pub async fn resolve_source(
    state: State<'_, AppState>,
    raw_input: String,
) -> Result<ResolvedSourceDto, String> {
    let resolved = map_err(state.engine.resolve_source(&raw_input).await)?;
    Ok(match resolved {
        ResolvedSource::Repository {
            resolved_url,
            repo,
            badge,
            ..
        } => ResolvedSourceDto::Repository {
            resolved_url,
            badge: badge_label(badge).into(),
            repo,
        },
        ResolvedSource::Package {
            resolved_url,
            package,
            badge,
        } => ResolvedSourceDto::Package {
            resolved_url,
            badge: badge_label(badge).into(),
            manifest: package.manifest,
            sha256: package.sha256,
        },
    })
}

#[tauri::command]
pub async fn install_source(
    state: State<'_, AppState>,
    raw_input: String,
    repo_id: Option<String>,
) -> Result<InstallResultDto, String> {
    let plugins_dir = state.paths.plugins_dir();
    let (id, badge) = map_err(
        state
            .engine
            .install_package_persisted_with_repo(&plugins_dir, &raw_input, repo_id)
            .await,
    )?;
    Ok(InstallResultDto {
        plugin_id: id.to_string(),
        badge: badge_label(badge).into(),
    })
}

#[tauri::command]
pub async fn set_plugin_enabled(
    state: State<'_, AppState>,
    plugin_id: String,
    enabled: bool,
) -> Result<(), String> {
    let pid = map_err(PluginId::new(plugin_id))?;
    map_err(state.engine.set_plugin_enabled(&pid, enabled).await)
}

#[tauri::command]
pub async fn uninstall_plugin(state: State<'_, AppState>, plugin_id: String) -> Result<(), String> {
    let pid = map_err(PluginId::new(plugin_id))?;
    map_err(state.engine.uninstall_plugin(&pid).await)
}

#[tauri::command]
pub async fn check_plugin_updates(
    state: State<'_, AppState>,
) -> Result<Vec<vessel_engine::PluginUpdateInfo>, String> {
    map_err(state.engine.check_plugin_updates().await)
}

#[tauri::command]
pub async fn update_plugin(
    state: State<'_, AppState>,
    plugin_id: String,
) -> Result<UpdatePluginResultDto, String> {
    let pid = map_err(PluginId::new(plugin_id))?;
    let plugins_dir = state.paths.plugins_dir();
    let (id, badge, version) = map_err(state.engine.update_plugin(&plugins_dir, &pid).await)?;
    Ok(UpdatePluginResultDto {
        plugin_id: id.to_string(),
        badge: badge_label(badge).into(),
        version,
    })
}

#[tauri::command]
pub async fn update_all_plugins(
    state: State<'_, AppState>,
) -> Result<vessel_engine::BatchUpdateResult, String> {
    let plugins_dir = state.paths.plugins_dir();
    map_err(state.engine.update_all_plugins(&plugins_dir).await)
}

#[tauri::command]
pub async fn check_plugins_health(
    state: State<'_, AppState>,
) -> Result<Vec<vessel_engine::PluginHealthReport>, String> {
    Ok(state.engine.check_plugins_health().await)
}

#[tauri::command]
pub async fn list_webdav_directory(
    base_url: String,
    username: Option<String>,
    password: Option<String>,
) -> Result<Vec<vessel_engine::WebDavEntry>, String> {
    map_err(
        vessel_engine::list_webdav_directory(&base_url, username.as_deref(), password.as_deref())
            .await,
    )
}

#[tauri::command]
pub async fn resolve_webdav_stream(
    state: State<'_, AppState>,
    title: String,
    media_url: String,
    username: Option<String>,
    password: Option<String>,
) -> Result<String, String> {
    let cand = vessel_engine::build_webdav_stream_candidate(
        &title,
        &media_url,
        username.as_deref(),
        password.as_deref(),
    );
    map_err(state.engine.prepare_playback_url(&cand))
}

#[tauri::command]
pub async fn grant_plugin_domain(
    state: State<'_, AppState>,
    plugin_id: String,
    domain: String,
    permanent: bool,
) -> Result<(), String> {
    let pid = map_err(PluginId::new(plugin_id))?;
    map_err(
        state
            .engine
            .grant_plugin_domain(&pid, &domain, permanent)
            .await,
    )
}

#[tauri::command]
pub async fn revoke_plugin_domain(
    state: State<'_, AppState>,
    plugin_id: String,
    domain: String,
) -> Result<(), String> {
    let pid = map_err(PluginId::new(plugin_id))?;
    map_err(state.engine.revoke_plugin_domain(&pid, &domain).await)
}

#[tauri::command]
pub async fn export_plugin_pack(state: State<'_, AppState>) -> Result<String, String> {
    map_err(state.engine.export_plugin_pack().await)
}

#[tauri::command]
pub async fn discover_catalog(
    state: State<'_, AppState>,
    query: vessel_engine::DiscoverCatalogQuery,
) -> Result<vessel_engine::DiscoverCatalogPage, String> {
    map_err(state.engine.discover_catalog(&query).await)
}

#[tauri::command]
pub async fn get_airing_schedule(
    state: State<'_, AppState>,
) -> Result<Vec<vessel_engine::AiringScheduleEntry>, String> {
    map_err(state.engine.get_airing_schedule().await)
}

#[tauri::command]
pub async fn get_plugin_settings(
    state: State<'_, AppState>,
    plugin_id: String,
) -> Result<BTreeMap<String, serde_json::Value>, String> {
    let pid = map_err(PluginId::new(plugin_id))?;
    map_err(state.engine.get_plugin_settings(&pid).await)
}

#[tauri::command]
pub async fn set_plugin_settings(
    state: State<'_, AppState>,
    plugin_id: String,
    values: BTreeMap<String, serde_json::Value>,
) -> Result<(), String> {
    let pid = map_err(PluginId::new(plugin_id))?;
    map_err(state.engine.set_plugin_settings(&pid, values).await)
}

#[tauri::command]
pub async fn get_home_feeds(
    state: State<'_, AppState>,
    plugin_ids: Option<Vec<String>>,
) -> Result<Vec<HomeShelfResultDto>, String> {
    let plugins = map_err(state.engine.list_plugins().await)?;
    let filter_set: Option<std::collections::HashSet<String>> =
        plugin_ids.map(|ids| ids.into_iter().collect());
    // Cap concurrent home scrapes to 6 across the 18-slot QuickJS LRU pool.
    let sem = Arc::new(tokio::sync::Semaphore::new(6));
    let mut set = JoinSet::new();

    for stored in plugins.into_iter().filter(|p| {
        p.enabled
            && filter_set
                .as_ref()
                .is_none_or(|allowed| allowed.contains(p.manifest.id.as_str()))
    }) {
        let engine = Arc::clone(&state.engine);
        let sem = Arc::clone(&sem);
        set.spawn(async move {
            let _permit = sem.acquire_owned().await;
            let pid = stored.manifest.id.clone();
            let pname = stored.manifest.name.clone();
            match engine.home_feed(&pid, None).await {
                Ok(feed) => HomeShelfResultDto {
                    plugin_id: pid.to_string(),
                    plugin_name: pname,
                    sections: feed.sections,
                    error: None,
                },
                Err(err) => HomeShelfResultDto {
                    plugin_id: pid.to_string(),
                    plugin_name: pname,
                    sections: Vec::new(),
                    error: Some(err.to_string()),
                },
            }
        });
    }

    let mut shelves = Vec::new();
    while let Some(res) = set.join_next().await {
        if let Ok(shelf) = res {
            shelves.push(shelf);
        }
    }
    shelves.sort_by(|a, b| a.plugin_name.cmp(&b.plugin_name));
    Ok(shelves)
}

#[tauri::command]
pub async fn get_cached_home_feeds(
    state: State<'_, AppState>,
    plugin_ids: Option<Vec<String>>,
) -> Result<Vec<vessel_engine::CachedHomeShelf>, String> {
    let parsed_plugins = match plugin_ids {
        Some(ids) if !ids.is_empty() => Some(
            ids.into_iter()
                .map(PluginId::new)
                .collect::<Result<Vec<_>, _>>()
                .map_err(|e| e.to_string())?,
        ),
        _ => None,
    };
    map_err(state.engine.get_cached_home_feeds(parsed_plugins).await)
}

#[tauri::command]
pub async fn start_home_feeds(
    state: State<'_, AppState>,
    plugin_ids: Option<Vec<String>>,
) -> Result<String, String> {
    let parsed_plugins = match plugin_ids {
        Some(ids) if !ids.is_empty() => Some(
            ids.into_iter()
                .map(PluginId::new)
                .collect::<Result<Vec<_>, _>>()
                .map_err(|e| e.to_string())?,
        ),
        _ => None,
    };
    map_err(state.engine.start_home_feeds_stream(parsed_plugins).await)
}

#[tauri::command]
pub async fn search_all(
    state: State<'_, AppState>,
    query: String,
    filters: Option<BTreeMap<String, String>>,
    page: Option<u32>,
    plugin_ids: Option<Vec<String>>,
) -> Result<String, String> {
    let parsed_plugins = match plugin_ids {
        Some(ids) if !ids.is_empty() => Some(
            ids.into_iter()
                .map(PluginId::new)
                .collect::<Result<Vec<_>, _>>()
                .map_err(|e| e.to_string())?,
        ),
        _ => None,
    };
    let handle = state
        .engine
        .search_selected(
            &query,
            filters.unwrap_or_default(),
            page.unwrap_or(1),
            parsed_plugins,
        )
        .await;
    Ok(handle.search_id)
}

#[tauri::command]
pub async fn cancel_search(state: State<'_, AppState>) -> Result<(), String> {
    state.engine.cancel_active_search().await;
    Ok(())
}

#[tauri::command]
pub async fn get_details_with_enrichment(
    state: State<'_, AppState>,
    plugin_id: String,
    native_id: String,
    preferred_lang: Option<String>,
) -> Result<MediaDetail, String> {
    let pid = map_err(PluginId::new(plugin_id))?;
    let lang = preferred_lang.unwrap_or_else(|| "en".to_string());
    let (detail, _bg) = map_err(
        state
            .engine
            .details_with_enrichment(&pid, &native_id, &lang)
            .await,
    )?;
    Ok(detail)
}

#[tauri::command]
pub async fn get_streams(
    state: State<'_, AppState>,
    plugin_id: String,
    episode_id: String,
) -> Result<StreamResult, String> {
    let pid = map_err(PluginId::new(plugin_id))?;
    map_err(state.engine.streams(&pid, &episode_id).await)
}

#[tauri::command]
#[allow(clippy::too_many_arguments)]
pub async fn get_streams_with_linked(
    state: State<'_, AppState>,
    plugin_id: String,
    native_id: String,
    episode_id: String,
    season: u32,
    episode: u32,
    absolute_episode: Option<u32>,
    is_movie: bool,
    external_ids: Option<ExternalIds>,
) -> Result<StreamResult, String> {
    let pid = map_err(PluginId::new(plugin_id))?;
    let media = map_err(MediaRef::new(pid, native_id))?;
    map_err(
        state
            .engine
            .streams_with_external_ids(
                &media,
                &episode_id,
                season,
                episode,
                absolute_episode,
                is_movie,
                external_ids.as_ref(),
            )
            .await,
    )
}

#[tauri::command]
#[allow(clippy::too_many_arguments)]
pub async fn start_streams_with_linked(
    state: State<'_, AppState>,
    plugin_id: String,
    native_id: String,
    episode_id: String,
    season: u32,
    episode: u32,
    absolute_episode: Option<u32>,
    is_movie: bool,
    external_ids: Option<ExternalIds>,
) -> Result<String, String> {
    let pid = map_err(PluginId::new(plugin_id))?;
    let media = map_err(MediaRef::new(pid, native_id))?;
    map_err(
        state
            .engine
            .start_streams_with_linked(
                media,
                episode_id,
                season,
                episode,
                absolute_episode,
                is_movie,
                external_ids,
            )
            .await,
    )
}

#[tauri::command]
pub async fn stop_active_torrent_sessions(state: State<'_, AppState>) -> Result<(), String> {
    state.engine.stop_active_torrent_sessions().await;
    Ok(())
}

#[tauri::command]
pub async fn get_virtual_metadata_detail(
    state: State<'_, AppState>,
    canonical_id: String,
    title_hint: Option<String>,
    media_type_hint: Option<MediaType>,
    preferred_lang: Option<String>,
) -> Result<MediaDetail, String> {
    let lang = preferred_lang.unwrap_or_else(|| "en".into());
    map_err(
        state
            .engine
            .get_virtual_metadata_detail(
                &canonical_id,
                title_hint.as_deref(),
                media_type_hint,
                &lang,
            )
            .await,
    )
}

#[derive(Debug, Clone, Serialize)]
#[serde(rename_all = "camelCase")]
pub struct DebridOverviewDto {
    pub preferences: DebridPreferences,
    pub accounts: Vec<DebridAccountStatus>,
    pub disabled_stream_addons: Vec<String>,
}

#[tauri::command]
pub async fn get_debrid_overview(state: State<'_, AppState>) -> Result<DebridOverviewDto, String> {
    let preferences = map_err(state.engine.get_debrid_preferences().await)?;
    let accounts = map_err(state.engine.get_debrid_accounts_status().await)?;
    let disabled_stream_addons = map_err(state.engine.list_disabled_stream_addons().await)?;
    Ok(DebridOverviewDto {
        preferences,
        accounts,
        disabled_stream_addons,
    })
}

#[tauri::command]
pub async fn set_debrid_preferences(
    state: State<'_, AppState>,
    prefs: DebridPreferences,
) -> Result<DebridPreferences, String> {
    map_err(state.engine.set_debrid_preferences(prefs).await)
}

#[tauri::command]
pub async fn save_debrid_api_key(
    state: State<'_, AppState>,
    provider: String,
    api_key: String,
) -> Result<(), String> {
    let kind = DebridProviderKind::parse_id(&provider).ok_or_else(|| {
        VesselError::InvalidInput(format!("unknown Debrid provider '{provider}'")).to_string()
    })?;
    map_err(state.engine.save_debrid_api_key(kind, &api_key).await)
}

#[tauri::command]
pub async fn remove_debrid_credentials(
    state: State<'_, AppState>,
    provider: String,
) -> Result<(), String> {
    let kind = DebridProviderKind::parse_id(&provider).ok_or_else(|| {
        VesselError::InvalidInput(format!("unknown Debrid provider '{provider}'")).to_string()
    })?;
    map_err(state.engine.remove_debrid_credentials(kind).await)
}

#[tauri::command]
pub async fn start_real_debrid_device_auth(
    state: State<'_, AppState>,
) -> Result<RealDebridDeviceAuthStart, String> {
    map_err(state.engine.start_real_debrid_device_auth().await)
}

#[tauri::command]
pub async fn poll_real_debrid_device_auth(
    state: State<'_, AppState>,
    device_code: String,
) -> Result<RealDebridDeviceAuthPoll, String> {
    map_err(
        state
            .engine
            .poll_real_debrid_device_auth(&device_code)
            .await,
    )
}

#[tauri::command]
pub async fn probe_torrent_cache(
    state: State<'_, AppState>,
    candidates: Vec<StreamCandidate>,
) -> Result<Vec<StreamCandidate>, String> {
    map_err(state.engine.probe_torrent_cache(candidates).await)
}

#[tauri::command]
pub async fn resolve_torrent_candidate(
    state: State<'_, AppState>,
    request: ResolveDebridRequest,
) -> Result<DebridResolution, String> {
    map_err(state.engine.resolve_torrent_candidate(request).await)
}

#[tauri::command]
pub async fn list_debrid_cloud(state: State<'_, AppState>) -> Result<Vec<DebridCloudItem>, String> {
    map_err(state.engine.list_debrid_cloud().await)
}

#[tauri::command]
pub async fn delete_debrid_cloud(
    state: State<'_, AppState>,
    target: String,
    torrent_id: String,
) -> Result<(), String> {
    map_err(state.engine.delete_debrid_cloud(&target, &torrent_id).await)
}

#[tauri::command]
pub async fn unrestrict_debrid_cloud_link(
    state: State<'_, AppState>,
    target: String,
    link: String,
) -> Result<ResolvedHttpLink, String> {
    map_err(
        state
            .engine
            .unrestrict_debrid_cloud_link(&target, &link)
            .await,
    )
}

#[tauri::command]
pub async fn set_stream_addon_auto_enabled(
    state: State<'_, AppState>,
    plugin_id: String,
    enabled: bool,
) -> Result<(), String> {
    let pid = map_err(PluginId::new(plugin_id))?;
    map_err(
        state
            .engine
            .set_stream_addon_auto_enabled(&pid, enabled)
            .await,
    )
}

#[tauri::command]
pub async fn get_playback_stats(state: State<'_, AppState>) -> Result<PlaybackStats, String> {
    let mut stats = state.engine.get_playback_stats().await;
    if let Some(mpv_stats) = state.embedded_host.player.playback_stats() {
        if stats.network_speed_bps == 0 {
            stats.network_speed_bps = mpv_stats.network_speed_bps;
        }
        stats.buffer_seconds = mpv_stats.buffer_seconds.or(stats.buffer_seconds);
        stats.cache_speed_bps = mpv_stats.cache_speed_bps.or(stats.cache_speed_bps);
        stats.video_bitrate_bps = mpv_stats.video_bitrate_bps.or(stats.video_bitrate_bps);
        stats.audio_bitrate_bps = mpv_stats.audio_bitrate_bps.or(stats.audio_bitrate_bps);
        stats.width = mpv_stats.width.or(stats.width);
        stats.height = mpv_stats.height.or(stats.height);
        stats.fps = mpv_stats.fps.or(stats.fps);
        stats.video_codec = mpv_stats.video_codec.or(stats.video_codec);
        stats.audio_codec = mpv_stats.audio_codec.or(stats.audio_codec);
        stats.file_size_bytes = mpv_stats.file_size_bytes.or(stats.file_size_bytes);
    }
    Ok(stats)
}

#[tauri::command]
pub async fn search_plugin_sync(
    state: State<'_, AppState>,
    plugin_id: String,
    query: String,
    page: Option<u32>,
) -> Result<SearchPage, String> {
    let pid = map_err(PluginId::new(plugin_id))?;
    map_err(
        state
            .engine
            .search_plugin_sync(&pid, &query, page.unwrap_or(1))
            .await,
    )
}

#[tauri::command]
pub async fn search_metadata(
    state: State<'_, AppState>,
    query: String,
    provider: Option<String>,
    preferred_lang: Option<String>,
) -> Result<MetadataSearchResponse, String> {
    let filter = match provider.as_deref().map(str::trim).unwrap_or("all") {
        "tmdb" | "tmdb_tv" | "tmdb_movie" => MetadataProviderFilter::Tmdb,
        "imdb" => MetadataProviderFilter::Imdb,
        "simkl" => MetadataProviderFilter::Simkl,
        "anilist" => MetadataProviderFilter::Anilist,
        "mal" => MetadataProviderFilter::Mal,
        "kitsu" => MetadataProviderFilter::Kitsu,
        _ => MetadataProviderFilter::All,
    };
    let lang = preferred_lang.unwrap_or_else(|| "en".to_string());
    map_err(state.engine.search_metadata(&query, filter, &lang).await)
}

#[tauri::command]
pub async fn get_linked_sources(
    state: State<'_, AppState>,
    plugin_id: String,
    native_id: String,
) -> Result<Vec<LinkedMediaSource>, String> {
    let pid = map_err(PluginId::new(plugin_id))?;
    let media = map_err(MediaRef::new(pid, native_id))?;
    map_err(state.engine.get_linked_sources(&media).await)
}

#[tauri::command]
pub async fn set_linked_sources(
    state: State<'_, AppState>,
    plugin_id: String,
    native_id: String,
    sources: Vec<LinkedMediaSource>,
) -> Result<Vec<LinkedMediaSource>, String> {
    let pid = map_err(PluginId::new(plugin_id))?;
    let media = map_err(MediaRef::new(pid, native_id))?;
    map_err(state.engine.set_linked_sources(&media, sources).await)
}

#[tauri::command]
pub async fn set_metadata_override(
    state: State<'_, AppState>,
    plugin_id: String,
    native_id: String,
    canonical_id: Option<String>,
    is_disabled: bool,
) -> Result<(), String> {
    let pid = map_err(PluginId::new(plugin_id))?;
    let media = map_err(MediaRef::new(pid, native_id))?;
    map_err(
        state
            .engine
            .set_metadata_override(&media, canonical_id.as_deref(), is_disabled)
            .await,
    )
}

#[tauri::command]
pub async fn list_library(
    state: State<'_, AppState>,
    status: Option<LibraryStatus>,
) -> Result<Vec<LibraryItem>, String> {
    map_err(state.engine.list_library(status).await)
}

#[tauri::command]
pub async fn upsert_library(state: State<'_, AppState>, item: LibraryItem) -> Result<(), String> {
    map_err(state.engine.upsert_library(&item).await)
}

#[tauri::command]
pub async fn delete_library_item(
    state: State<'_, AppState>,
    plugin_id: String,
    native_id: String,
) -> Result<(), String> {
    let pid = map_err(PluginId::new(plugin_id))?;
    let media = map_err(MediaRef::new(pid, native_id))?;
    map_err(state.engine.delete_library_item(&media).await)
}

#[derive(Debug, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct BatchMarkEpisodesPayload {
    pub plugin_id: String,
    pub native_id: String,
    pub canonical_id: Option<String>,
    pub title: Option<String>,
    pub poster_url: Option<String>,
    pub backdrop_url: Option<String>,
    pub episodes: Vec<vessel_domain::EpisodeProgressBatchItem>,
    pub completed: bool,
}

#[tauri::command]
pub async fn batch_mark_episodes_watched(
    state: State<'_, AppState>,
    payload: BatchMarkEpisodesPayload,
) -> Result<(), String> {
    let pid = map_err(PluginId::new(payload.plugin_id))?;
    let media = map_err(MediaRef::new(pid, payload.native_id))?;
    map_err(
        state
            .engine
            .batch_mark_episodes_watched(
                &media,
                payload.canonical_id.as_deref(),
                payload.title.as_deref(),
                payload.poster_url.as_deref(),
                payload.backdrop_url.as_deref(),
                &payload.episodes,
                payload.completed,
            )
            .await,
    )
}

#[tauri::command]
pub async fn get_library_stats(
    state: State<'_, AppState>,
) -> Result<vessel_domain::LibraryStats, String> {
    map_err(state.engine.get_library_stats().await)
}

#[tauri::command]
pub async fn clear_runtime_caches(state: State<'_, AppState>) -> Result<(), String> {
    state.engine.clear_runtime_caches().await;
    Ok(())
}

fn decode_subtitle_bytes(bytes: &[u8]) -> String {
    if let Ok(utf8) = std::str::from_utf8(bytes) {
        return utf8.trim_start_matches('\u{feff}').to_owned();
    }
    // Windows-1254 (Turkish) fallback for legacy SRT/ASS files
    let mut out = String::with_capacity(bytes.len());
    for &b in bytes {
        let ch = match b {
            0x80..=0x9F => match b {
                0x80 => '€',
                0x85 => '…',
                0x91 | 0x92 => '\'',
                0x93 | 0x94 => '"',
                0x96 | 0x97 => '-',
                _ => ' ',
            },
            0xD0 => 'Ğ',
            0xDD => 'İ',
            0xDE => 'Ş',
            0xF0 => 'ğ',
            0xFD => 'ı',
            0xFE => 'ş',
            _ => char::from(b),
        };
        out.push(ch);
    }
    out
}

#[tauri::command]
pub async fn fetch_subtitle_text(
    state: State<'_, AppState>,
    url: String,
    headers: Option<BTreeMap<String, String>>,
) -> Result<String, String> {
    let parsed = url::Url::parse(url.trim())
        .map_err(|err| format!("[VesselInvalidInputError]: invalid subtitle URL: {err}"))?;
    if !matches!(parsed.scheme(), "http" | "https") {
        return Err("[VesselSecurityError]: unsupported subtitle URL scheme".into());
    }

    let proxy_base = state.engine.proxy().base_url();
    let is_local_proxy = url.starts_with(&proxy_base);
    if !is_local_proxy && let Some(host) = parsed.host_str() {
        if let Ok(ip) = host.parse::<std::net::IpAddr>()
            && vessel_plugin_rt::security::is_forbidden_ip(ip)
        {
            return Err(format!(
                "[VesselSecurityError]: blocked private subtitle host '{host}'"
            ));
        }
        if let Ok(addrs) =
            tokio::net::lookup_host((host, parsed.port_or_known_default().unwrap_or(443))).await
        {
            for addr in addrs {
                if vessel_plugin_rt::security::is_forbidden_ip(addr.ip()) {
                    return Err(format!(
                        "[VesselSecurityError]: blocked resolved private subtitle IP for '{host}'"
                    ));
                }
            }
        }
    }

    let client = reqwest::Client::builder()
        .timeout(std::time::Duration::from_secs(12))
        .user_agent("Vessel-Desktop/1.0")
        .build()
        .map_err(|err| format!("[VesselNetworkError]: build subtitle client: {err}"))?;

    let mut req = client.get(parsed);
    if let Some(hdrs) = headers {
        for (k, v) in hdrs {
            if let (Ok(name), Ok(val)) = (
                reqwest::header::HeaderName::from_bytes(k.as_bytes()),
                reqwest::header::HeaderValue::from_str(&v),
            ) {
                req = req.header(name, val);
            }
        }
    }

    let resp = req
        .send()
        .await
        .map_err(|err| format!("[VesselNetworkError]: fetch subtitle failed: {err}"))?;
    if !resp.status().is_success() {
        return Err(format!(
            "[VesselNetworkError]: subtitle server returned HTTP {}",
            resp.status()
        ));
    }

    let bytes = resp
        .bytes()
        .await
        .map_err(|err| format!("[VesselNetworkError]: read subtitle payload: {err}"))?;
    Ok(decode_subtitle_bytes(&bytes))
}

#[tauri::command]
pub async fn prepare_playback_url(
    state: State<'_, AppState>,
    candidate: StreamCandidate,
) -> Result<String, String> {
    map_err(state.engine.prepare_playback_url_async(&candidate).await)
}

#[tauri::command]
pub async fn play_candidate(
    state: State<'_, AppState>,
    payload: PlayCandidatePayload,
) -> Result<String, String> {
    let pid = map_err(PluginId::new(payload.plugin_id))?;
    let media = map_err(MediaRef::new(pid, payload.native_id))?;
    map_err(
        state
            .engine
            .play_candidate(PlayCandidateRequest {
                media,
                canonical_id: payload.canonical_id,
                season: payload.season,
                episode: payload.episode,
                absolute_episode: payload.absolute_episode,
                media_type: payload.media_type,
                candidate: payload.candidate,
                extra_subtitles: payload.extra_subtitles,
                start_position_ms: payload.start_position_ms,
                title: payload.title,
            })
            .await,
    )
}

#[tauri::command]
pub async fn record_progress(
    state: State<'_, AppState>,
    progress: PlaybackProgress,
) -> Result<(), String> {
    map_err(state.engine.record_progress(&progress).await)
}

#[tauri::command]
pub async fn get_watch_progress(
    state: State<'_, AppState>,
    plugin_id: String,
    native_id: String,
    season: u32,
    episode: u32,
) -> Result<Option<PlaybackProgress>, String> {
    let media = MediaRef {
        plugin_id: map_err(PluginId::new(plugin_id))?,
        native_id,
    };
    map_err(
        state
            .engine
            .get_watch_progress(&media, season, episode)
            .await,
    )
}

#[tauri::command]
pub async fn list_continue_watching(
    state: State<'_, AppState>,
    limit: Option<usize>,
) -> Result<Vec<ContinueWatchingEntry>, String> {
    map_err(
        state
            .engine
            .list_continue_watching(limit.unwrap_or(20))
            .await,
    )
}

#[tauri::command]
pub async fn list_media_watch_progress(
    state: State<'_, AppState>,
    plugin_id: String,
    native_id: String,
) -> Result<Vec<PlaybackProgress>, String> {
    let media = MediaRef {
        plugin_id: map_err(PluginId::new(plugin_id))?,
        native_id,
    };
    map_err(state.engine.list_media_watch_progress(&media).await)
}

#[tauri::command]
pub async fn list_all_watch_progress(
    state: State<'_, AppState>,
    limit: Option<usize>,
) -> Result<Vec<PlaybackProgress>, String> {
    map_err(
        state
            .engine
            .list_all_watch_progress(limit.unwrap_or(200))
            .await,
    )
}

#[derive(Debug, Clone, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct GetSkipSegmentsPayload {
    pub plugin_id: Option<String>,
    pub native_id: Option<String>,
    pub media_type: MediaType,
    #[serde(default)]
    pub is_anime: bool,
    #[serde(default)]
    pub external_ids: ExternalIds,
    #[serde(default)]
    pub season: u32,
    #[serde(default)]
    pub episode: u32,
    pub absolute_episode: Option<u32>,
    pub duration_ms: Option<u64>,
    #[serde(default)]
    pub plugin_segments: Vec<SkipSegment>,
}

#[tauri::command]
pub async fn get_skip_segments(
    state: State<'_, AppState>,
    payload: GetSkipSegmentsPayload,
) -> Result<Vec<SkipSegment>, String> {
    let media = match (payload.plugin_id, payload.native_id) {
        (Some(p), Some(n)) if !p.trim().is_empty() && !n.trim().is_empty() => Some(MediaRef {
            plugin_id: map_err(PluginId::new(p))?,
            native_id: n,
        }),
        _ => None,
    };
    Ok(state
        .engine
        .get_skip_segments(
            media.as_ref(),
            SkipQuery {
                media_type: payload.media_type,
                is_anime: payload.is_anime,
                external_ids: payload.external_ids,
                season: payload.season,
                episode: payload.episode,
                absolute_episode: payload.absolute_episode,
                duration_ms: payload.duration_ms,
                plugin_segments: payload.plugin_segments,
            },
        )
        .await)
}

#[tauri::command]
pub async fn delete_watch_progress(
    state: State<'_, AppState>,
    plugin_id: String,
    native_id: String,
) -> Result<(), String> {
    let pid = map_err(PluginId::new(plugin_id))?;
    map_err(state.engine.delete_watch_progress(&pid, &native_id).await)
}

#[tauri::command]
pub async fn player_play(state: State<'_, AppState>) -> Result<(), String> {
    map_err(state.engine.play().await)
}

#[tauri::command]
pub async fn player_pause(state: State<'_, AppState>) -> Result<(), String> {
    map_err(state.engine.pause().await)
}

#[tauri::command]
pub async fn player_seek(state: State<'_, AppState>, position_ms: u64) -> Result<(), String> {
    map_err(state.engine.seek(position_ms).await)
}

#[tauri::command]
pub async fn player_stop(state: State<'_, AppState>) -> Result<(), String> {
    map_err(state.engine.stop().await)
}

#[tauri::command]
pub async fn add_subtitle(state: State<'_, AppState>, track: SubtitleTrack) -> Result<(), String> {
    map_err(state.engine.add_subtitle(track).await)
}

#[tauri::command]
pub async fn set_subtitle_delay(state: State<'_, AppState>, delay_ms: i64) -> Result<(), String> {
    map_err(state.engine.set_subtitle_delay(delay_ms).await)
}

#[tauri::command]
pub async fn list_subtitle_plugins(
    state: State<'_, AppState>,
) -> Result<Vec<SubtitlePluginInfo>, String> {
    Ok(state.engine.list_subtitle_plugins().await)
}

#[tauri::command]
pub async fn search_subtitles(
    state: State<'_, AppState>,
    query: SubtitleQuery,
    target_plugins: Option<Vec<String>>,
) -> Result<SubtitleSearchOutcome, String> {
    let parsed_targets = match target_plugins {
        Some(list) => Some(
            list.into_iter()
                .map(PluginId::new)
                .collect::<VesselResult<Vec<_>>>()
                .map_err(|err| err.to_string())?,
        ),
        None => None,
    };
    map_err(state.engine.search_subtitles(query, parsed_targets).await)
}

#[tauri::command]
pub async fn resolve_subtitle(
    state: State<'_, AppState>,
    plugin_id: String,
    subtitle_id: String,
    lang: String,
    label: String,
) -> Result<SubtitleTrack, String> {
    let pid = PluginId::new(plugin_id).map_err(|err| err.to_string())?;
    map_err(
        state
            .engine
            .resolve_subtitle(&pid, &subtitle_id, &lang, &label)
            .await,
    )
}

#[tauri::command]
pub async fn list_iptv_profiles(
    state: State<'_, AppState>,
) -> Result<Vec<StoredIptvProfile>, String> {
    map_err(state.engine.list_iptv_profiles().await)
}

#[tauri::command]
pub async fn upsert_iptv_profile(
    state: State<'_, AppState>,
    payload: UpsertIptvProfilePayload,
) -> Result<StoredIptvProfile, String> {
    let profile = IptvProfile {
        id: payload.id,
        name: payload.name,
        kind: payload.kind,
        server_url: payload.server_url,
        username: payload.username,
        secret_ref: None,
        epg_url: payload.epg_url,
        user_agent: payload.user_agent,
        last_synced_at: None,
    };
    map_err(
        state
            .engine
            .upsert_iptv_profile(profile, payload.password.as_deref())
            .await,
    )
}

#[tauri::command]
pub async fn delete_iptv_profile(
    state: State<'_, AppState>,
    profile_id: String,
) -> Result<(), String> {
    map_err(state.engine.delete_iptv_profile(&profile_id).await)
}

#[tauri::command]
pub async fn sync_iptv_profile(
    state: State<'_, AppState>,
    profile_id: String,
) -> Result<usize, String> {
    map_err(state.engine.sync_iptv_profile(&profile_id).await)
}

#[tauri::command]
pub async fn sync_iptv_epg(
    state: State<'_, AppState>,
    profile_id: String,
) -> Result<usize, String> {
    map_err(state.engine.sync_iptv_epg(&profile_id).await)
}

#[tauri::command]
pub async fn search_iptv_channels(
    state: State<'_, AppState>,
    profile_id: Option<String>,
    query: Option<String>,
    group_title: Option<String>,
    favorites_only: Option<bool>,
    limit: Option<usize>,
) -> Result<Vec<StoredIptvChannel>, String> {
    map_err(
        state
            .engine
            .search_iptv_channels(
                profile_id.as_deref(),
                query.as_deref(),
                group_title.as_deref(),
                favorites_only.unwrap_or(false),
                limit.unwrap_or(200),
            )
            .await,
    )
}

#[derive(Debug, Clone, serde::Serialize)]
#[serde(rename_all = "camelCase")]
pub struct PagedIptvChannelsDto {
    pub items: Vec<StoredIptvChannel>,
    pub total_count: u64,
}

#[tauri::command]
pub async fn search_iptv_channels_paged(
    state: State<'_, AppState>,
    profile_id: Option<String>,
    query: Option<String>,
    group_title: Option<String>,
    favorites_only: Option<bool>,
    limit: Option<usize>,
    offset: Option<usize>,
) -> Result<PagedIptvChannelsDto, String> {
    let (items, total_count) = map_err(
        state
            .engine
            .search_iptv_channels_paged(
                profile_id.as_deref(),
                query.as_deref(),
                group_title.as_deref(),
                favorites_only.unwrap_or(false),
                limit.unwrap_or(200),
                offset.unwrap_or(0),
            )
            .await,
    )?;
    Ok(PagedIptvChannelsDto { items, total_count })
}

#[tauri::command]
pub async fn list_iptv_groups(
    state: State<'_, AppState>,
    profile_id: String,
) -> Result<Vec<String>, String> {
    map_err(state.engine.list_iptv_groups(&profile_id).await)
}

#[tauri::command]
pub async fn set_iptv_favorite(
    state: State<'_, AppState>,
    channel_id: i64,
    is_favorite: bool,
) -> Result<(), String> {
    map_err(
        state
            .engine
            .set_iptv_favorite(channel_id, is_favorite)
            .await,
    )
}

#[tauri::command]
pub async fn get_epg_now_next(
    state: State<'_, AppState>,
    profile_id: String,
    channel_tvg_id: String,
    now_ts: i64,
) -> Result<EpgNowNext, String> {
    map_err(
        state
            .engine
            .get_epg_now_next(&profile_id, &channel_tvg_id, now_ts)
            .await,
    )
}

#[tauri::command]
pub async fn play_iptv_channel(
    state: State<'_, AppState>,
    channel: StoredIptvChannel,
    profile_user_agent: Option<String>,
) -> Result<String, String> {
    map_err(
        state
            .engine
            .play_iptv_channel(&channel, profile_user_agent.as_deref())
            .await,
    )
}

#[tauri::command]
pub async fn list_downloads(state: State<'_, AppState>) -> Result<Vec<StoredDownload>, String> {
    map_err(state.engine.list_downloads().await)
}

#[tauri::command]
pub async fn enqueue_download(
    state: State<'_, AppState>,
    payload: EnqueueDownloadPayload,
) -> Result<StoredDownload, String> {
    map_err(
        state
            .engine
            .enqueue_download(DownloadRequest {
                id: None,
                plugin_id: payload.plugin_id,
                native_id: payload.native_id,
                title: payload.title,
                season: payload.season,
                episode: payload.episode,
                stream_label: payload.stream_label,
                kind: payload.kind,
                source_url: payload.source_url,
                headers: payload.headers,
                subtitles: payload.subtitles,
            })
            .await,
    )
}

#[tauri::command]
pub async fn reorder_downloads(
    state: State<'_, AppState>,
    ordered_ids: Vec<String>,
) -> Result<(), String> {
    map_err(state.engine.reorder_downloads(&ordered_ids).await)
}

#[tauri::command]
pub async fn prepare_local_download_playback(
    state: State<'_, AppState>,
    download_id: String,
) -> Result<LocalPlaybackBundle, String> {
    map_err(
        state
            .engine
            .prepare_local_download_playback(&download_id)
            .await,
    )
}

#[tauri::command]
pub async fn pause_download(state: State<'_, AppState>, download_id: String) -> Result<(), String> {
    map_err(state.engine.pause_download(&download_id).await)
}

#[tauri::command]
pub async fn pause_all_downloads(state: State<'_, AppState>) -> Result<(), String> {
    map_err(state.engine.pause_all_downloads().await)
}

#[tauri::command]
pub async fn launch_external_player(
    player: String,
    url: String,
    title: Option<String>,
) -> Result<(), String> {
    let trimmed_url = url.trim();
    if trimmed_url.is_empty() {
        return Err("[VesselInvalidInputError]: stream URL cannot be empty".into());
    }
    let choice = player.trim().to_ascii_lowercase();
    let title_str = title.unwrap_or_default();

    #[cfg(target_os = "macos")]
    {
        let mut cmd = match choice.as_str() {
            "iina" => {
                let mut c = tokio::process::Command::new("open");
                c.args(["-a", "IINA", trimmed_url]);
                c
            }
            "vlc" => {
                let mut c = tokio::process::Command::new("open");
                c.args(["-a", "VLC", trimmed_url]);
                c
            }
            "mpv" => {
                let mut c = tokio::process::Command::new("mpv");
                if !title_str.is_empty() {
                    c.arg(format!("--force-media-title={title_str}"));
                }
                c.arg(trimmed_url);
                c
            }
            _ => {
                let mut c = tokio::process::Command::new("open");
                c.arg(trimmed_url);
                c
            }
        };
        cmd.spawn()
            .map_err(|e| format!("[VesselExternalPlayerError]: failed to launch {choice}: {e}"))?;
        return Ok(());
    }

    #[cfg(target_os = "windows")]
    {
        let mut cmd = match choice.as_str() {
            "vlc" => {
                let mut c = tokio::process::Command::new("vlc");
                if !title_str.is_empty() {
                    c.args(["--meta-title", &title_str]);
                }
                c.arg(trimmed_url);
                c
            }
            "mpv" => {
                let mut c = tokio::process::Command::new("mpv");
                if !title_str.is_empty() {
                    c.arg(format!("--force-media-title={title_str}"));
                }
                c.arg(trimmed_url);
                c
            }
            _ => {
                let mut c = tokio::process::Command::new("cmd");
                c.args(["/C", "start", "", trimmed_url]);
                c
            }
        };
        cmd.spawn()
            .map_err(|e| format!("[VesselExternalPlayerError]: failed to launch {choice}: {e}"))?;
        return Ok(());
    }

    #[cfg(all(not(target_os = "macos"), not(target_os = "windows")))]
    {
        let mut cmd = match choice.as_str() {
            "vlc" => {
                let mut c = tokio::process::Command::new("vlc");
                if !title_str.is_empty() {
                    c.args(["--meta-title", &title_str]);
                }
                c.arg(trimmed_url);
                c
            }
            "mpv" => {
                let mut c = tokio::process::Command::new("mpv");
                if !title_str.is_empty() {
                    c.arg(format!("--force-media-title={title_str}"));
                }
                c.arg(trimmed_url);
                c
            }
            _ => {
                let mut c = tokio::process::Command::new("xdg-open");
                c.arg(trimmed_url);
                c
            }
        };
        cmd.spawn()
            .map_err(|e| format!("[VesselExternalPlayerError]: failed to launch {choice}: {e}"))?;
        Ok(())
    }
}

#[tauri::command]
pub async fn resume_download(
    state: State<'_, AppState>,
    download_id: String,
) -> Result<StoredDownload, String> {
    map_err(state.engine.resume_download(&download_id).await)
}

#[tauri::command]
pub async fn delete_download(
    state: State<'_, AppState>,
    download_id: String,
) -> Result<(), String> {
    map_err(state.engine.delete_download(&download_id).await)
}

#[tauri::command]
pub async fn get_offline_media_detail(
    state: State<'_, AppState>,
    plugin_id: String,
    native_id: String,
) -> Result<Option<MediaDetail>, String> {
    map_err(
        state
            .engine
            .get_offline_media_detail(&plugin_id, &native_id)
            .await,
    )
}

#[tauri::command]
pub async fn send_os_notification(title: String, body: String) -> Result<(), String> {
    let clean_title = title.trim().to_owned();
    let clean_body = body.trim().to_owned();
    if clean_title.is_empty() && clean_body.is_empty() {
        return Ok(());
    }
    #[cfg(target_os = "macos")]
    {
        let esc_title = clean_title.replace('\\', "\\\\").replace('"', "\\\"");
        let esc_body = clean_body.replace('\\', "\\\\").replace('"', "\\\"");
        let script = format!("display notification \"{esc_body}\" with title \"{esc_title}\"");
        let _ = tokio::process::Command::new("osascript")
            .arg("-e")
            .arg(script)
            .status()
            .await;
    }
    #[cfg(target_os = "linux")]
    {
        let _ = tokio::process::Command::new("notify-send")
            .arg(&clean_title)
            .arg(&clean_body)
            .status()
            .await;
    }
    #[cfg(target_os = "windows")]
    {
        let esc_title = clean_title.replace('\'', "''");
        let esc_body = clean_body.replace('\'', "''");
        let ps = format!(
            "[Windows.UI.Notifications.ToastNotificationManager, Windows.UI.Notifications, ContentType = WindowsRuntime] > $null; \
             $t = [Windows.UI.Notifications.ToastNotificationManager]::GetTemplateContent([Windows.UI.Notifications.ToastTemplateType]::ToastText02); \
             $x = $t.GetElementsByTagName('text'); $x.Item(0).AppendChild($t.CreateTextNode('{esc_title}')) > $null; \
             $x.Item(1).AppendChild($t.CreateTextNode('{esc_body}')) > $null; \
             [Windows.UI.Notifications.ToastNotificationManager]::CreateToastNotifier('Vessel').Show([Windows.UI.Notifications.ToastNotification]::new($t))"
        );
        let _ = tokio::process::Command::new("powershell")
            .args(["-NoProfile", "-WindowStyle", "Hidden", "-Command", &ps])
            .status()
            .await;
    }
    Ok(())
}

#[tauri::command]
pub async fn export_backup_json(
    state: State<'_, AppState>,
    include_secrets: bool,
) -> Result<String, String> {
    map_err(state.engine.export_backup_json(include_secrets).await)
}

#[tauri::command]
pub async fn import_backup_json(
    state: State<'_, AppState>,
    json: String,
    mode: BackupImportMode,
) -> Result<(), String> {
    map_err(state.engine.import_backup_json(&json, mode).await)
}

#[tauri::command]
pub async fn save_oauth_client_config(
    state: State<'_, AppState>,
    provider: OAuthProviderKind,
    client_id: String,
    client_secret: Option<String>,
) -> Result<(), String> {
    map_err(
        state
            .engine
            .save_oauth_client_config(
                provider,
                OAuthClientConfig {
                    client_id,
                    client_secret,
                },
            )
            .await,
    )
}

#[tauri::command]
pub async fn start_oauth_loopback(
    state: State<'_, AppState>,
    provider: OAuthProviderKind,
) -> Result<OAuthStartResult, String> {
    map_err(state.engine.start_oauth_loopback_session(provider).await)
}

#[tauri::command]
pub async fn start_oauth_device_code(
    state: State<'_, AppState>,
    provider: OAuthProviderKind,
) -> Result<OAuthDevicePrompt, String> {
    map_err(state.engine.start_oauth_device_code(provider).await)
}

#[tauri::command]
pub async fn poll_oauth_device_code(
    state: State<'_, AppState>,
    provider: OAuthProviderKind,
    device_code: String,
) -> Result<bool, String> {
    map_err(
        state
            .engine
            .poll_oauth_device_code(provider, &device_code)
            .await,
    )
}

#[tauri::command]
pub async fn list_tracker_accounts(
    state: State<'_, AppState>,
) -> Result<Vec<TrackerAccountStatus>, String> {
    map_err(state.engine.list_tracker_accounts().await)
}

#[tauri::command]
pub async fn set_tracker_preferences(
    state: State<'_, AppState>,
    provider: TrackerProviderKind,
    auto_scrobble: bool,
    sync_library: bool,
) -> Result<(), String> {
    map_err(
        state
            .engine
            .set_tracker_preferences(provider, auto_scrobble, sync_library)
            .await,
    )
}

#[tauri::command]
pub async fn disconnect_tracker(
    state: State<'_, AppState>,
    provider: TrackerProviderKind,
) -> Result<(), String> {
    map_err(state.engine.disconnect_tracker(provider).await)
}

#[tauri::command]
pub async fn flush_tracker_queue(state: State<'_, AppState>) -> Result<usize, String> {
    map_err(state.engine.flush_tracker_queue().await)
}

#[tauri::command]
pub async fn list_failed_tracker_actions(
    state: State<'_, AppState>,
    limit: Option<usize>,
) -> Result<Vec<vessel_engine::sync_ops::FailedTrackerActionDto>, String> {
    map_err(
        state
            .engine
            .list_failed_tracker_actions(limit.unwrap_or(50))
            .await,
    )
}

#[tauri::command]
pub async fn retry_failed_tracker_action(
    state: State<'_, AppState>,
    id: i64,
) -> Result<(), String> {
    map_err(state.engine.retry_failed_tracker_action(id).await)
}

#[tauri::command]
pub async fn clear_failed_tracker_action(
    state: State<'_, AppState>,
    id: i64,
) -> Result<(), String> {
    map_err(state.engine.clear_failed_tracker_action(id).await)
}

#[tauri::command]
pub async fn import_from_tracker(
    state: State<'_, AppState>,
    provider: vessel_domain::TrackerProviderKind,
) -> Result<vessel_engine::TrackerImportReport, String> {
    map_err(state.engine.import_from_tracker(provider).await)
}

#[tauri::command]
pub async fn get_cloud_sync_status(state: State<'_, AppState>) -> Result<CloudSyncStatus, String> {
    map_err(state.engine.get_cloud_sync_status().await)
}

#[tauri::command]
pub async fn set_cloud_sync_auto(state: State<'_, AppState>, enabled: bool) -> Result<(), String> {
    map_err(state.engine.set_cloud_sync_auto(enabled).await)
}

#[tauri::command]
pub async fn sync_google_drive_now(state: State<'_, AppState>) -> Result<CloudSyncResult, String> {
    map_err(state.engine.sync_google_drive_now().await)
}

#[tauri::command]
pub async fn disconnect_google_drive(state: State<'_, AppState>) -> Result<(), String> {
    map_err(state.engine.disconnect_google_drive().await)
}

#[tauri::command]
pub async fn vessel_cloud_create_key(
    state: State<'_, AppState>,
) -> Result<CloudSyncResult, String> {
    map_err(state.engine.vessel_cloud_create_key().await)
}

#[tauri::command]
pub async fn vessel_cloud_get_recovery_key(state: State<'_, AppState>) -> Result<String, String> {
    map_err(state.engine.vessel_cloud_get_recovery_key().await)
}

#[tauri::command]
pub async fn vessel_cloud_connect_key(
    state: State<'_, AppState>,
    recovery_key: String,
) -> Result<CloudSyncResult, String> {
    map_err(state.engine.vessel_cloud_connect_key(&recovery_key).await)
}

#[tauri::command]
pub async fn vessel_cloud_start_pairing(
    state: State<'_, AppState>,
) -> Result<VesselCloudPairingPrompt, String> {
    map_err(state.engine.vessel_cloud_start_pairing())
}

#[tauri::command]
pub async fn vessel_cloud_poll_pairing(
    state: State<'_, AppState>,
    pin: String,
) -> Result<Option<CloudSyncResult>, String> {
    map_err(state.engine.vessel_cloud_poll_pairing(&pin).await)
}

#[tauri::command]
pub async fn vessel_cloud_approve_pairing(
    state: State<'_, AppState>,
    pin: String,
) -> Result<(), String> {
    map_err(state.engine.vessel_cloud_approve_pairing(&pin).await)
}

#[tauri::command]
pub async fn vessel_cloud_sync_now(state: State<'_, AppState>) -> Result<CloudSyncResult, String> {
    map_err(state.engine.vessel_cloud_sync_now().await)
}

#[tauri::command]
pub async fn vessel_cloud_disconnect(state: State<'_, AppState>) -> Result<(), String> {
    map_err(state.engine.vessel_cloud_disconnect().await)
}

#[tauri::command]
pub async fn open_external_url(url: String) -> Result<(), String> {
    let trimmed = url.trim();
    if !(trimmed.starts_with("https://") || trimmed.starts_with("http://")) {
        return Err("[VesselInvalidInputError]: only http(s) URLs can be opened externally".into());
    }

    #[cfg(target_os = "macos")]
    let status = std::process::Command::new("open").arg(trimmed).spawn();
    #[cfg(target_os = "windows")]
    let status = std::process::Command::new("cmd")
        .args(["/C", "start", "", trimmed])
        .spawn();
    #[cfg(target_os = "linux")]
    let status = std::process::Command::new("xdg-open").arg(trimmed).spawn();

    status.map_err(|err| format!("[VesselSystemError]: failed to open external URL: {err}"))?;
    Ok(())
}

#[tauri::command]
pub async fn open_downloads_folder(state: State<'_, AppState>) -> Result<(), String> {
    let dir = state.engine.downloads_dir();
    let _ = std::fs::create_dir_all(&dir);
    let path_str = dir.to_string_lossy().to_string();

    #[cfg(target_os = "macos")]
    let status = std::process::Command::new("open").arg(&path_str).spawn();
    #[cfg(target_os = "windows")]
    let status = std::process::Command::new("explorer")
        .arg(&path_str)
        .spawn();
    #[cfg(target_os = "linux")]
    let status = std::process::Command::new("xdg-open")
        .arg(&path_str)
        .spawn();

    status.map_err(|err| format!("[VesselSystemError]: failed to open downloads folder: {err}"))?;
    Ok(())
}

#[derive(Debug, Clone, Serialize)]
#[serde(rename_all = "camelCase")]
pub struct EmbeddedCapabilitiesDto {
    pub available: bool,
    pub library_path: Option<String>,
}

#[derive(Debug, Clone, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct EmbeddedMpvLoadPayload {
    pub candidate: StreamCandidate,
    pub start_position_ms: Option<u64>,
}

#[tauri::command]
pub async fn embedded_mpv_capabilities() -> Result<EmbeddedCapabilitiesDto, String> {
    #[cfg(target_os = "linux")]
    if std::env::var_os("VESSEL_ENABLE_LINUX_EMBEDDED_MPV").is_none() {
        return Ok(EmbeddedCapabilitiesDto {
            available: false,
            library_path: None,
        });
    }
    let library_path = MpvEmbeddedPlayer::probe_availability();
    Ok(EmbeddedCapabilitiesDto {
        available: library_path.is_some(),
        library_path,
    })
}

#[tauri::command]
pub async fn embedded_mpv_load(
    app: AppHandle,
    state: State<'_, AppState>,
    payload: EmbeddedMpvLoadPayload,
) -> Result<String, String> {
    let is_local = payload.candidate.url.starts_with("http://127.0.0.1:")
        && payload.candidate.url.contains("/local/");
    let resolved_url = if is_local {
        payload.candidate.url.clone()
    } else {
        map_err(
            state
                .engine
                .prepare_playback_url_async(&payload.candidate)
                .await,
        )?
    };
    let proxied = resolved_url != payload.candidate.url;
    let headers = if proxied {
        BTreeMap::new()
    } else {
        payload.candidate.headers.clone()
    };

    map_err(state.embedded_host.set_surface_visible(&app, true))?;
    if let Err(err) = state.embedded_host.player.load(
        &resolved_url,
        &headers,
        payload.start_position_ms.unwrap_or(0),
    ) {
        let _ = state.embedded_host.set_surface_visible(&app, false);
        return Err(err.to_string());
    }
    Ok(resolved_url)
}

#[tauri::command]
pub async fn embedded_mpv_play(state: State<'_, AppState>) -> Result<(), String> {
    map_err(state.embedded_host.player.play())
}

#[tauri::command]
pub async fn embedded_mpv_pause(state: State<'_, AppState>) -> Result<(), String> {
    map_err(state.embedded_host.player.pause())
}

#[tauri::command]
pub async fn embedded_mpv_seek(state: State<'_, AppState>, position_ms: u64) -> Result<(), String> {
    map_err(state.embedded_host.player.seek(position_ms))
}

#[tauri::command]
pub async fn embedded_mpv_seek_live_edge(state: State<'_, AppState>) -> Result<(), String> {
    map_err(state.embedded_host.player.seek_to_live_edge())
}

#[tauri::command]
pub async fn embedded_mpv_set_tls_verify(
    state: State<'_, AppState>,
    verify: bool,
) -> Result<(), String> {
    map_err(state.embedded_host.player.set_tls_verify(verify))
}

#[tauri::command]
pub async fn embedded_mpv_set_subtitle_delay_ms(
    state: State<'_, AppState>,
    delay_ms: i64,
) -> Result<(), String> {
    map_err(state.embedded_host.player.set_subtitle_delay_ms(delay_ms))
}

#[tauri::command]
pub async fn embedded_mpv_set_audio_delay_ms(
    state: State<'_, AppState>,
    delay_ms: i64,
) -> Result<(), String> {
    map_err(state.embedded_host.player.set_audio_delay_ms(delay_ms))
}

#[tauri::command]
pub async fn embedded_mpv_select_secondary_subtitle_track(
    state: State<'_, AppState>,
    track_id: Option<i64>,
) -> Result<(), String> {
    map_err(
        state
            .embedded_host
            .player
            .select_secondary_subtitle_track(track_id),
    )
}

#[tauri::command]
pub async fn cancel_streams(
    state: State<'_, AppState>,
    request_id: String,
) -> Result<(), String> {
    state.engine.cancel_streams(&request_id).await;
    Ok(())
}

#[tauri::command]
pub async fn embedded_mpv_set_volume(
    state: State<'_, AppState>,
    volume: f64,
) -> Result<(), String> {
    map_err(state.embedded_host.player.set_volume(volume))
}

#[tauri::command]
pub async fn embedded_mpv_set_speed(state: State<'_, AppState>, speed: f64) -> Result<(), String> {
    map_err(state.embedded_host.player.set_speed(speed))
}

#[tauri::command]
pub async fn embedded_mpv_set_fit_mode(
    state: State<'_, AppState>,
    mode: EmbeddedFitMode,
) -> Result<(), String> {
    map_err(state.embedded_host.player.set_fit_mode(mode))
}

#[tauri::command]
pub async fn embedded_mpv_select_audio_track(
    state: State<'_, AppState>,
    track_id: i64,
) -> Result<(), String> {
    map_err(state.embedded_host.player.select_audio_track(track_id))
}

#[tauri::command]
pub async fn embedded_mpv_select_subtitle_track(
    state: State<'_, AppState>,
    track_id: Option<i64>,
) -> Result<(), String> {
    map_err(state.embedded_host.player.select_subtitle_track(track_id))
}

#[tauri::command]
pub async fn embedded_mpv_stop(
    app: AppHandle,
    state: State<'_, AppState>,
    destroy: Option<bool>,
) -> Result<(), String> {
    if destroy.unwrap_or(false) {
        state.embedded_host.teardown(&app);
        return Ok(());
    }
    let _ = state.embedded_host.set_surface_visible(&app, false);
    let _ = state.embedded_host.player.stop();
    Ok(())
}

#[tauri::command]
pub async fn get_studio_state(state: State<'_, AppState>) -> Result<StudioState, String> {
    map_err(state.engine.get_studio_state().await)
}

#[tauri::command]
pub async fn save_studio_state(
    state: State<'_, AppState>,
    studio: StudioState,
) -> Result<StudioState, String> {
    map_err(state.engine.save_studio_state(studio).await)
}

#[tauri::command]
pub async fn list_episode_subscriptions(
    state: State<'_, AppState>,
) -> Result<Vec<vessel_domain::EpisodeSubscription>, String> {
    map_err(state.engine.list_episode_subscriptions().await)
}

#[tauri::command]
pub async fn list_notifications(
    state: State<'_, AppState>,
) -> Result<Vec<vessel_engine::notifications::AppNotification>, String> {
    map_err(state.engine.list_notifications().await)
}

#[tauri::command]
pub async fn push_notification(
    state: State<'_, AppState>,
    payload: vessel_engine::notifications::NewAppNotification,
) -> Result<vessel_engine::notifications::AppNotification, String> {
    map_err(state.engine.push_notification(payload).await)
}

#[tauri::command]
pub async fn set_notification_read(
    state: State<'_, AppState>,
    id: String,
    read: bool,
) -> Result<bool, String> {
    map_err(state.engine.set_notification_read(&id, read).await)
}

#[tauri::command]
pub async fn mark_all_notifications_read(state: State<'_, AppState>) -> Result<usize, String> {
    map_err(state.engine.mark_all_notifications_read().await)
}

#[tauri::command]
pub async fn delete_notification(state: State<'_, AppState>, id: String) -> Result<bool, String> {
    map_err(state.engine.delete_notification(&id).await)
}

#[tauri::command]
pub async fn clear_notifications(state: State<'_, AppState>) -> Result<(), String> {
    map_err(state.engine.clear_notifications().await)
}

#[tauri::command]
pub async fn toggle_episode_subscription(
    state: State<'_, AppState>,
    subscription: vessel_domain::EpisodeSubscription,
) -> Result<bool, String> {
    map_err(state.engine.toggle_episode_subscription(subscription).await)
}

#[tauri::command]
pub async fn check_new_episodes(
    state: State<'_, AppState>,
) -> Result<Vec<vessel_domain::NewEpisodeAlert>, String> {
    map_err(state.engine.check_new_episodes().await)
}

#[tauri::command]
pub async fn activate_workspace_profile(
    state: State<'_, AppState>,
    profile_id: String,
) -> Result<StudioState, String> {
    map_err(state.engine.activate_workspace_profile(&profile_id).await)
}

#[tauri::command]
pub async fn export_studio_preset(
    state: State<'_, AppState>,
    profile_id: String,
    theme: Option<ThemeSpec>,
) -> Result<String, String> {
    map_err(state.engine.export_studio_preset(&profile_id, theme).await)
}

#[tauri::command]
pub async fn import_studio_preset(
    state: State<'_, AppState>,
    json: String,
) -> Result<StudioPresetBundle, String> {
    map_err(state.engine.import_studio_preset(&json).await)
}

#[tauri::command]
pub async fn list_automation_rules(
    state: State<'_, AppState>,
) -> Result<Vec<AutomationRule>, String> {
    map_err(state.engine.list_automation_rules().await)
}

#[tauri::command]
pub async fn save_automation_rules(
    state: State<'_, AppState>,
    rules: Vec<AutomationRule>,
) -> Result<(), String> {
    map_err(state.engine.save_automation_rules(rules).await)
}

#[tauri::command]
pub async fn save_user_theme(
    state: State<'_, AppState>,
    theme: ThemeSpec,
) -> Result<ThemeSpec, String> {
    map_err(state.engine.save_user_theme(theme).await)
}

#[tauri::command]
pub async fn delete_user_theme(state: State<'_, AppState>, theme_id: String) -> Result<(), String> {
    map_err(state.engine.delete_user_theme(&theme_id).await)
}

#[tauri::command]
pub async fn list_widget_catalog(
    state: State<'_, AppState>,
) -> Result<Vec<WidgetCatalogEntry>, String> {
    map_err(state.engine.list_widget_catalog().await)
}

#[tauri::command]
pub async fn list_shortcode_store(
    state: State<'_, AppState>,
) -> Result<Vec<vessel_domain::ShortcodeStoreEntry>, String> {
    map_err(state.engine.list_shortcode_store().await)
}

#[tauri::command]
pub async fn discover_cross_source_matches(
    state: State<'_, AppState>,
    exclude_plugin_id: Option<String>,
    title: String,
    original_title: Option<String>,
    year: Option<u16>,
    media_type: String,
) -> Result<Vec<vessel_domain::CrossSourceMatch>, String> {
    let mt = match media_type.trim().to_ascii_lowercase().as_str() {
        "series" => MediaType::Series,
        "live" => MediaType::Live,
        _ => MediaType::Movie,
    };
    map_err(
        state
            .engine
            .discover_cross_source_matches(
                exclude_plugin_id.as_deref(),
                &title,
                original_title.as_deref(),
                year,
                mt,
            )
            .await,
    )
}

#[tauri::command]
pub async fn start_cross_source_discovery(
    state: State<'_, AppState>,
    exclude_plugin_id: Option<String>,
    title: String,
    original_title: Option<String>,
    year: Option<u16>,
    media_type: String,
) -> Result<String, String> {
    let mt = match media_type.trim().to_ascii_lowercase().as_str() {
        "series" => MediaType::Series,
        "live" => MediaType::Live,
        _ => MediaType::Movie,
    };
    map_err(
        state
            .engine
            .start_cross_source_discovery(exclude_plugin_id, title, original_title, year, mt)
            .await,
    )
}

#[tauri::command]
pub async fn render_plugin_ui_module(
    state: State<'_, AppState>,
    plugin_id: String,
    module_id: String,
    context: Option<serde_json::Value>,
) -> Result<UiDslDocument, String> {
    let pid = map_err(PluginId::new(plugin_id))?;
    map_err(
        state
            .engine
            .render_plugin_ui_module(
                &pid,
                &module_id,
                context.unwrap_or_else(|| serde_json::json!({})),
            )
            .await,
    )
}

#[tauri::command]
pub async fn dispatch_plugin_ui_action(
    state: State<'_, AppState>,
    plugin_id: String,
    module_id: String,
    action_id: String,
    payload: Option<serde_json::Value>,
) -> Result<serde_json::Value, String> {
    let pid = map_err(PluginId::new(plugin_id))?;
    map_err(
        state
            .engine
            .dispatch_plugin_ui_action(
                &pid,
                &module_id,
                &action_id,
                payload.unwrap_or_else(|| serde_json::json!({})),
            )
            .await,
    )
}

#[tauri::command]
pub async fn publish_companion_tv_blueprint(
    state: State<'_, AppState>,
    profile_id: String,
) -> Result<CompanionShareOffer, String> {
    map_err(
        state
            .engine
            .publish_companion_tv_blueprint(&profile_id)
            .await,
    )
}

#[tauri::command]
pub async fn fetch_companion_tv_blueprint(
    state: State<'_, AppState>,
    url: String,
) -> Result<WorkspaceProfile, String> {
    map_err(state.engine.fetch_companion_tv_blueprint(&url).await)
}

#[tauri::command]
pub async fn solve_challenge_interactive(
    state: State<'_, AppState>,
    url: String,
) -> Result<vessel_domain::DomainSession, String> {
    map_err(state.engine.solve_challenge_interactive(&url).await)
}

#[tauri::command]
pub async fn clear_webview_sessions(state: State<'_, AppState>) -> Result<u64, String> {
    map_err(state.engine.clear_webview_sessions().await)
}

#[tauri::command]
pub async fn get_webview_enabled(state: State<'_, AppState>) -> Result<bool, String> {
    Ok(state.engine.is_webview_enabled())
}

#[tauri::command]
pub async fn set_webview_enabled(state: State<'_, AppState>, enabled: bool) -> Result<(), String> {
    map_err(state.engine.set_webview_enabled(enabled).await)
}
