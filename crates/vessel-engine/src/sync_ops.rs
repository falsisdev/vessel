//! OAuth 2.0, media tracker scrobbling, Vessel Cloud, and Google Drive cloud sync orchestration on `VesselEngine`.

use std::sync::Arc;
use std::time::Duration;

use tokio::sync::Notify;
use tokio::task::JoinHandle;
use vessel_domain::{
    CloudSyncProviderKind, CloudSyncStatus, EngineEvent, ExternalIds, LibraryItem, MediaType,
    OAuthClientConfig, OAuthDevicePrompt, OAuthFlowKind, OAuthProviderKind, OAuthStartResult,
    PlaybackProgress, TrackerAccountStatus, TrackerProviderKind, TrackerSyncAction,
    TrackerSyncStatus, VesselCloudPairingPrompt, VesselError, VesselResult,
};
use vessel_storage::SqliteStorage;

use crate::VesselEngine;
use crate::drive_sync::{CloudSyncResult, GoogleDriveSyncClient};
use crate::vessel_cloud_sync::VesselCloudSyncClient;

#[derive(Debug, Clone, serde::Serialize)]
#[serde(rename_all = "camelCase")]
pub struct FailedTrackerActionDto {
    pub id: i64,
    pub provider: String,
    pub attempts: u32,
    pub last_error: Option<String>,
    pub created_at: String,
}

impl VesselEngine {
    /// Stores OAuth 2.0 client credentials (`client_id` / optional `client_secret`) in `SecretStore`.
    pub async fn save_oauth_client_config(
        &self,
        provider: OAuthProviderKind,
        config: OAuthClientConfig,
    ) -> VesselResult<()> {
        self.oauth.save_client_config(provider, config).await
    }

    /// Returns `true` when `provider` has saved or built-in OAuth client credentials.
    pub async fn has_oauth_client_config(&self, provider: OAuthProviderKind) -> VesselResult<bool> {
        self.oauth.has_client_config(provider).await
    }

    /// Starts a Desktop loopback HTTP OAuth + PKCE browser login session and refreshes profile on finish.
    pub async fn start_oauth_loopback_session(
        &self,
        provider: OAuthProviderKind,
    ) -> VesselResult<OAuthStartResult> {
        if provider == OAuthProviderKind::Trakt {
            let prompt = self.oauth.start_device_code_flow(provider).await?;
            return Ok(OAuthStartResult::DevicePrompt(prompt));
        }
        let (start, rx) = self.oauth.start_loopback_pkce_session(provider).await?;
        let trackers = Arc::clone(&self.trackers);
        let drive_sync = Arc::clone(&self.drive_sync);
        let sink = Arc::clone(&self.event_sink);

        tokio::spawn(async move {
            match rx.await {
                Ok(Ok(_bundle)) => {
                    post_auth_refresh(provider, &trackers, &drive_sync).await;
                    sink.emit(EngineEvent::OAuthCompleted {
                        provider,
                        success: true,
                        error: None,
                    });
                }
                Ok(Err(err)) => {
                    sink.emit(EngineEvent::OAuthCompleted {
                        provider,
                        success: false,
                        error: Some(err.to_string()),
                    });
                }
                Err(_) => {}
            }
        });

        Ok(start)
    }

    /// Starts an Android App Link / browser OAuth flow for `provider`.
    pub async fn start_oauth_browser_flow(
        &self,
        provider: OAuthProviderKind,
        flow: OAuthFlowKind,
        redirect_uri: &str,
    ) -> VesselResult<OAuthStartResult> {
        if provider == OAuthProviderKind::Trakt {
            let prompt = self.oauth.start_device_code_flow(provider).await?;
            return Ok(OAuthStartResult::DevicePrompt(prompt));
        }
        self.oauth
            .start_browser_flow(provider, flow, redirect_uri)
            .await
    }

    /// Completes an Android `vessel://oauth/<provider>?code=...&state=...` redirect URI.
    pub async fn complete_oauth_callback_uri(
        &self,
        callback_uri: &str,
    ) -> VesselResult<OAuthProviderKind> {
        let provider = parse_oauth_provider_from_uri(callback_uri)?;
        let res = self.oauth.complete_callback_uri(callback_uri).await;
        match res {
            Ok(_) => {
                post_auth_refresh(provider, &self.trackers, &self.drive_sync).await;
                self.event_sink.emit(EngineEvent::OAuthCompleted {
                    provider,
                    success: true,
                    error: None,
                });
                Ok(provider)
            }
            Err(err) => {
                self.event_sink.emit(EngineEvent::OAuthCompleted {
                    provider,
                    success: false,
                    error: Some(err.to_string()),
                });
                Err(err)
            }
        }
    }

    /// Starts an OAuth 2.0 Device Code flow (TV / QR login).
    pub async fn start_oauth_device_code(
        &self,
        provider: OAuthProviderKind,
    ) -> VesselResult<OAuthDevicePrompt> {
        self.oauth.start_device_code_flow(provider).await
    }

    /// Polls an OAuth 2.0 Device Code once; returns `true` when authorization completes.
    pub async fn poll_oauth_device_code(
        &self,
        provider: OAuthProviderKind,
        device_code: &str,
    ) -> VesselResult<bool> {
        let Some(_bundle) = self.oauth.poll_device_code(provider, device_code).await? else {
            return Ok(false);
        };
        post_auth_refresh(provider, &self.trackers, &self.drive_sync).await;
        self.event_sink.emit(EngineEvent::OAuthCompleted {
            provider,
            success: true,
            error: None,
        });
        Ok(true)
    }

    /// Lists connection and sync status for all 5 media trackers.
    pub async fn list_tracker_accounts(&self) -> VesselResult<Vec<TrackerAccountStatus>> {
        self.trackers.list_accounts_status().await
    }

    /// Updates auto-scrobble / library sync preferences for a tracker.
    pub async fn set_tracker_preferences(
        &self,
        provider: TrackerProviderKind,
        auto_scrobble: bool,
        sync_library: bool,
    ) -> VesselResult<()> {
        self.trackers
            .set_preferences(provider, auto_scrobble, sync_library)
            .await
    }

    /// Disconnects a tracker account and deletes its OAuth tokens & sync queue.
    pub async fn disconnect_tracker(&self, provider: TrackerProviderKind) -> VesselResult<()> {
        self.trackers.disconnect(provider).await
    }

    /// Retries any queued offline tracker scrobble/library actions.
    pub async fn flush_tracker_queue(&self) -> VesselResult<usize> {
        self.trackers.flush_queue().await
    }

    /// Lists permanently failed / exhausted tracker actions (`attempts >= 6`).
    pub async fn list_failed_tracker_actions(
        &self,
        limit: usize,
    ) -> VesselResult<Vec<FailedTrackerActionDto>> {
        let rows = self.trackers.list_failed_actions(limit).await?;
        Ok(rows
            .into_iter()
            .map(|r| FailedTrackerActionDto {
                id: r.id,
                provider: r.provider,
                attempts: r.attempts,
                last_error: r.last_error,
                created_at: r.created_at,
            })
            .collect())
    }

    /// Resets a failed tracker action back to pending for immediate retry.
    pub async fn retry_failed_tracker_action(&self, id: i64) -> VesselResult<()> {
        self.trackers.retry_failed_action(id).await
    }

    /// Removes a failed tracker action from the dead-letter list.
    pub async fn clear_failed_tracker_action(&self, id: i64) -> VesselResult<()> {
        self.trackers.clear_failed_action(id).await
    }

    /// Reads combined Vessel Cloud + Google Drive sync status and tombstone count.
    pub async fn get_cloud_sync_status(&self) -> VesselResult<CloudSyncStatus> {
        let base = self.drive_sync.status().await?;
        self.enrich_cloud_status(base).await
    }

    /// Enables or disables automatic background cloud sync (Vessel Cloud & Google Drive).
    pub async fn set_cloud_sync_auto(&self, enabled: bool) -> VesselResult<()> {
        self.drive_sync.set_auto_sync(enabled).await?;
        if enabled {
            self.trigger_auto_cloud_sync();
        }
        Ok(())
    }

    /// Creates a new Vessel Cloud recovery key and runs an initial encrypted sync.
    pub async fn vessel_cloud_create_key(&self) -> VesselResult<CloudSyncResult> {
        let mut res = self.vessel_cloud.create_new_cloud().await?;
        res.status = self.get_cloud_sync_status().await?;
        Ok(res)
    }

    /// Returns the raw Vessel Cloud recovery key stored on this device.
    pub async fn vessel_cloud_get_recovery_key(&self) -> VesselResult<String> {
        self.vessel_cloud.get_recovery_key().await
    }

    /// Connects this device to Vessel Cloud using an existing recovery key and syncs immediately.
    pub async fn vessel_cloud_connect_key(&self, raw_key: &str) -> VesselResult<CloudSyncResult> {
        let mut res = self.vessel_cloud.connect_with_recovery_key(raw_key).await?;
        res.status = self.get_cloud_sync_status().await?;
        Ok(res)
    }

    /// Starts a 6-digit temporary pairing PIN + QR prompt on a new device.
    pub fn vessel_cloud_start_pairing(&self) -> VesselResult<VesselCloudPairingPrompt> {
        self.vessel_cloud.start_pairing_pin()
    }

    /// Polls once for a paired Vessel Cloud key; returns `Some(result)` when paired and synced.
    pub async fn vessel_cloud_poll_pairing(
        &self,
        pin: &str,
    ) -> VesselResult<Option<CloudSyncResult>> {
        let Some(mut res) = self.vessel_cloud.poll_pairing_pin(pin).await? else {
            return Ok(None);
        };
        res.status = self.get_cloud_sync_status().await?;
        Ok(Some(res))
    }

    /// Approves a 6-digit pairing PIN from an already-connected Vessel Cloud device.
    pub async fn vessel_cloud_approve_pairing(&self, pin: &str) -> VesselResult<()> {
        self.vessel_cloud.approve_pairing_pin(pin).await
    }

    /// Executes an immediate two-way encrypted sync with Vessel Cloud.
    pub async fn vessel_cloud_sync_now(&self) -> VesselResult<CloudSyncResult> {
        let mut res = self.vessel_cloud.sync_now().await?;
        res.status = self.get_cloud_sync_status().await?;
        Ok(res)
    }

    /// Disconnects Vessel Cloud on this device.
    pub async fn vessel_cloud_disconnect(&self) -> VesselResult<()> {
        self.vessel_cloud.disconnect().await
    }

    /// Executes an immediate two-way LWW + tombstone sync with Google Drive `appDataFolder`.
    pub async fn sync_google_drive_now(&self) -> VesselResult<CloudSyncResult> {
        let mut res = self.drive_sync.sync_now().await?;
        res.status = self.enrich_cloud_status(res.status).await?;
        Ok(res)
    }

    /// Disconnects Google Drive sync and deletes its OAuth tokens.
    pub async fn disconnect_google_drive(&self) -> VesselResult<()> {
        self.drive_sync.disconnect().await
    }

    /// Signals the background auto-sync worker after local library/progress/settings mutations.
    pub(crate) fn trigger_auto_cloud_sync(&self) {
        self.cloud_sync_notify.notify_one();
    }

    async fn enrich_cloud_status(
        &self,
        mut status: CloudSyncStatus,
    ) -> VesselResult<CloudSyncStatus> {
        let vc = self.vessel_cloud.local_status().await?;
        status.vessel_cloud_connected = vc.connected;
        status.vessel_cloud_key_preview = vc.key_preview;
        status.vessel_cloud_last_synced_at = vc.last_synced_at;
        status.vessel_cloud_last_error = vc.last_error;
        status.active_provider = if vc.connected {
            Some(CloudSyncProviderKind::VesselCloud)
        } else if status.connected {
            Some(CloudSyncProviderKind::GoogleDrive)
        } else {
            None
        };
        Ok(status)
    }

    pub(crate) fn spawn_progress_tracker_dispatch(&self, progress: &PlaybackProgress) {
        if progress.media_type_is_live() {
            return;
        }
        let pct = if progress.duration_ms > 0 {
            ((progress.position_ms as f64 / progress.duration_ms as f64) * 100.0) as f32
        } else {
            0.0
        };
        if !progress.completed && pct < 1.0 {
            return;
        }

        let trackers = Arc::clone(&self.trackers);
        let storage = Arc::clone(&self.storage);
        let canonical = progress.canonical_id.clone();
        let plugin_id = progress.media.plugin_id.as_str().to_owned();
        let native_id = progress.media.native_id.clone();
        let title = progress
            .title
            .clone()
            .unwrap_or_else(|| progress.media.native_id.clone());
        let season = progress.season;
        let episode = progress.episode;
        let absolute_episode = progress.absolute_episode;
        let completed = progress.completed;

        tokio::spawn(async move {
            let mut ids = parse_external_ids_from_canonical(canonical.as_deref());
            let meta_key = format!("episodes:{plugin_id}:{native_id}");
            let mut is_anime = ids.anilist.is_some() || ids.mal.is_some();
            let mut media_type = MediaType::Series;
            if let Ok(Some(raw)) = storage.get_metadata_cache(&meta_key).await
                && let Ok(val) = serde_json::from_str::<serde_json::Value>(&raw)
            {
                if val.get("type").and_then(|v| v.as_str()) == Some("movie") {
                    media_type = MediaType::Movie;
                }
                if let Some(ext) = val.get("externalIds")
                    && let Ok(parsed) = serde_json::from_value::<ExternalIds>(ext.clone())
                {
                    merge_external_ids(&mut ids, &parsed);
                    is_anime = is_anime || ids.anilist.is_some() || ids.mal.is_some();
                }
            }
            if ids.is_empty() {
                return;
            }
            let action = TrackerSyncAction::Scrobble {
                external_ids: ids,
                title,
                media_type,
                is_anime,
                season,
                episode,
                absolute_episode,
                progress_pct: pct,
                completed,
            };
            trackers.dispatch_or_enqueue(&action).await;
        });
    }

    /// Pulls watchlist/history items from a connected tracker into Vessel's local library.
    pub async fn import_from_tracker(
        &self,
        provider: TrackerProviderKind,
    ) -> VesselResult<vessel_trackers::TrackerImportReport> {
        let report = self.trackers.import_from_tracker(provider).await?;
        if report.imported > 0 {
            self.trigger_auto_cloud_sync();
        }
        Ok(report)
    }

    pub(crate) fn spawn_library_tracker_dispatch(&self, item: &LibraryItem) {
        if item.media_type == MediaType::Live {
            return;
        }
        let mut ids = parse_external_ids_from_canonical(item.canonical_id.as_deref());
        let plugin_id = item.media.plugin_id.as_str().to_owned();
        let native_id = item.media.native_id.clone();
        let title = item.title.clone();
        let media_type = item.media_type;
        let is_anime = item.is_anime;
        let status = TrackerSyncStatus::from(item.status);
        let trackers = Arc::clone(&self.trackers);
        let storage = Arc::clone(&self.storage);
        tokio::spawn(async move {
            let meta_key = format!("episodes:{plugin_id}:{native_id}");
            if let Ok(Some(raw)) = storage.get_metadata_cache(&meta_key).await
                && let Ok(val) = serde_json::from_str::<serde_json::Value>(&raw)
                && let Some(ext) = val.get("externalIds")
                && let Ok(parsed) = serde_json::from_value::<ExternalIds>(ext.clone())
            {
                merge_external_ids(&mut ids, &parsed);
            }
            if ids.is_empty() {
                return;
            }
            let eff_anime = is_anime || ids.anilist.is_some() || ids.mal.is_some();
            let action = TrackerSyncAction::SetLibraryStatus {
                external_ids: ids,
                title,
                media_type,
                is_anime: eff_anime,
                status,
            };
            trackers.dispatch_or_enqueue(&action).await;
        });
    }
}

trait ProgressLiveExt {
    fn media_type_is_live(&self) -> bool;
}

impl ProgressLiveExt for PlaybackProgress {
    fn media_type_is_live(&self) -> bool {
        self.stream_id.starts_with("tv:")
            || self.stream_id.starts_with("tv_")
            || self.stream_id.starts_with("iptv_")
            || self.stream_id.starts_with("vns::tv::")
    }
}

async fn post_auth_refresh(
    provider: OAuthProviderKind,
    trackers: &vessel_trackers::TrackerManager,
    drive_sync: &crate::drive_sync::GoogleDriveSyncClient,
) {
    match provider {
        OAuthProviderKind::GoogleDrive => {
            let _ = drive_sync.refresh_account_email().await;
        }
        OAuthProviderKind::Trakt => {
            let _ = trackers.refresh_profile(TrackerProviderKind::Trakt).await;
        }
        OAuthProviderKind::Anilist => {
            let _ = trackers.refresh_profile(TrackerProviderKind::Anilist).await;
        }
        OAuthProviderKind::Simkl => {
            let _ = trackers.refresh_profile(TrackerProviderKind::Simkl).await;
        }
        OAuthProviderKind::MyAnimeList => {
            let _ = trackers
                .refresh_profile(TrackerProviderKind::MyAnimeList)
                .await;
        }
        OAuthProviderKind::Kitsu => {
            let _ = trackers.refresh_profile(TrackerProviderKind::Kitsu).await;
        }
    }
}

fn parse_oauth_provider_from_uri(uri: &str) -> VesselResult<OAuthProviderKind> {
    let parsed = url::Url::parse(uri)
        .map_err(|err| VesselError::InvalidInput(format!("invalid oauth callback uri: {err}")))?;
    let candidate = parsed
        .path_segments()
        .and_then(|mut s| s.next())
        .filter(|seg| !seg.is_empty())
        .or_else(|| parsed.host_str());
    match candidate.unwrap_or_default().to_ascii_lowercase().as_str() {
        "google_drive" | "google-drive" | "gdrive" | "drive" => Ok(OAuthProviderKind::GoogleDrive),
        "trakt" => Ok(OAuthProviderKind::Trakt),
        "simkl" => Ok(OAuthProviderKind::Simkl),
        "anilist" => Ok(OAuthProviderKind::Anilist),
        "myanimelist" | "mal" => Ok(OAuthProviderKind::MyAnimeList),
        "kitsu" => Ok(OAuthProviderKind::Kitsu),
        other => Err(VesselError::InvalidInput(format!(
            "unknown OAuth provider in callback URI: '{other}'"
        ))),
    }
}

fn merge_external_ids(dst: &mut ExternalIds, src: &ExternalIds) {
    dst.tmdb = dst.tmdb.or(src.tmdb);
    if dst.imdb.is_none() {
        dst.imdb.clone_from(&src.imdb);
    }
    dst.tvdb = dst.tvdb.or(src.tvdb);
    dst.anilist = dst.anilist.or(src.anilist);
    dst.kitsu = dst.kitsu.or(src.kitsu);
    dst.mal = dst.mal.or(src.mal);
    dst.simkl = dst.simkl.or(src.simkl);
}

fn parse_external_ids_from_canonical(canonical_id: Option<&str>) -> ExternalIds {
    let mut ids = ExternalIds::default();
    let Some(raw) = canonical_id else {
        return ids;
    };
    if let Some(rest) = raw.strip_prefix("imdb:") {
        ids.imdb = Some(rest.to_owned());
    } else if let Some(rest) = raw.strip_prefix("tmdb:movie:") {
        ids.tmdb = rest.parse().ok();
    } else if let Some(rest) = raw.strip_prefix("tmdb:tv:") {
        ids.tmdb = rest.parse().ok();
    } else if let Some(rest) = raw.strip_prefix("anilist:") {
        ids.anilist = rest.parse().ok();
    } else if let Some(rest) = raw.strip_prefix("mal:") {
        ids.mal = rest.parse().ok();
    } else if let Some(rest) = raw.strip_prefix("kitsu:") {
        ids.kitsu = rest.parse().ok();
    } else if let Some(rest) = raw.strip_prefix("simkl:") {
        ids.simkl = rest.parse().ok();
    }
    ids
}

pub(crate) fn spawn_auto_cloud_sync_worker(
    storage: Arc<SqliteStorage>,
    vessel_cloud: Arc<VesselCloudSyncClient>,
    drive_sync: Arc<GoogleDriveSyncClient>,
    notify: Arc<Notify>,
) -> Option<JoinHandle<()>> {
    if tokio::runtime::Handle::try_current().is_err() {
        return None;
    }
    Some(tokio::spawn(async move {
        // Initial startup sync after 4s settle delay.
        tokio::time::sleep(Duration::from_secs(4)).await;
        run_auto_sync_once(&storage, &vessel_cloud, &drive_sync).await;

        loop {
            tokio::select! {
                () = notify.notified() => {
                    // Coalesce bursts of progress/library mutations using a 12-second debounce window.
                    loop {
                        let timer = tokio::time::sleep(Duration::from_secs(12));
                        tokio::pin!(timer);
                        tokio::select! {
                            () = &mut timer => break,
                            () = notify.notified() => {}
                        }
                    }
                }
                // Periodic 15-minute background pull so open sessions stay in sync with other devices.
                () = tokio::time::sleep(Duration::from_secs(900)) => {}
            }
            run_auto_sync_once(&storage, &vessel_cloud, &drive_sync).await;
        }
    }))
}

async fn run_auto_sync_once(
    storage: &SqliteStorage,
    vessel_cloud: &VesselCloudSyncClient,
    drive_sync: &GoogleDriveSyncClient,
) {
    let auto_enabled = storage
        .get_sync_state("google_drive_auto_sync")
        .await
        .ok()
        .flatten()
        .is_none_or(|v| v != "false");
    if !auto_enabled {
        return;
    }
    if vessel_cloud.is_connected().await.unwrap_or(false) {
        let _ = vessel_cloud.sync_now().await;
    }
    if drive_sync
        .status()
        .await
        .map(|s| s.connected)
        .unwrap_or(false)
    {
        let _ = drive_sync.sync_now().await;
    }
}
