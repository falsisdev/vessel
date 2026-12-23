//! Unified media tracker orchestration (`Trakt`, `AniList`, `Simkl`, `MyAnimeList`, and `Kitsu`).

pub mod anilist;
pub mod kitsu;
pub mod mal;
pub mod simkl;
pub mod trakt;

use std::collections::HashMap;
use std::sync::Arc;

use async_trait::async_trait;
use vessel_auth::OAuthManager;
use vessel_domain::{
    ExternalIds, LibraryItem, LibraryStatus, MediaRef, MediaType, PluginId, TrackerAccountStatus,
    TrackerProviderKind, TrackerSyncAction, VesselError, VesselResult,
};
use vessel_storage::{SqliteStorage, StoredTrackerAccount};

use anilist::AnilistProvider;
use kitsu::KitsuProvider;
use mal::MalProvider;
use simkl::SimklProvider;
use trakt::TraktProvider;

/// Authenticated tracker profile metadata.
#[derive(Debug, Clone, PartialEq, Eq)]
pub struct TrackerProfile {
    pub username: String,
    pub user_id: Option<String>,
}

/// Single media entry pulled from a remote tracker during two-way library import.
#[derive(Debug, Clone, PartialEq, Eq)]
pub struct ImportedTrackerItem {
    pub title: String,
    pub media_type: MediaType,
    pub is_anime: bool,
    pub status: LibraryStatus,
    pub external_ids: ExternalIds,
    pub poster_url: Option<String>,
    pub year: Option<u16>,
}

/// Summary returned after pulling a user's watchlist/history from a tracker into Vessel.
#[derive(Debug, Clone, Default, PartialEq, Eq, serde::Serialize, serde::Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct TrackerImportReport {
    pub provider: String,
    pub imported: usize,
    pub skipped: usize,
}

/// Extensible tracker adapter contract (`Trakt`, `AniList`, `Simkl`, `MyAnimeList`, `Kitsu`).
#[async_trait]
pub trait TrackerProvider: Send + Sync {
    fn kind(&self) -> TrackerProviderKind;
    fn is_implemented(&self) -> bool;
    async fn fetch_profile(
        &self,
        access_token: &str,
        client_id: Option<&str>,
    ) -> VesselResult<TrackerProfile>;
    async fn dispatch_action(
        &self,
        access_token: &str,
        client_id: Option<&str>,
        action: &TrackerSyncAction,
    ) -> VesselResult<()>;
    async fn pull_library(
        &self,
        _access_token: &str,
        _client_id: Option<&str>,
    ) -> VesselResult<Vec<ImportedTrackerItem>> {
        Ok(Vec::new())
    }
}

/// Orchestrates OAuth tokens, preferences, immediate scrobbling, and offline retry queue flushing.
pub struct TrackerManager {
    oauth: Arc<OAuthManager>,
    storage: Arc<SqliteStorage>,
    providers: HashMap<TrackerProviderKind, Arc<dyn TrackerProvider>>,
}

impl std::fmt::Debug for TrackerManager {
    fn fmt(&self, f: &mut std::fmt::Formatter<'_>) -> std::fmt::Result {
        f.debug_struct("TrackerManager").finish_non_exhaustive()
    }
}

impl TrackerManager {
    /// Builds a `TrackerManager` with all 5 production tracker adapters (`Trakt`, `AniList`, `Simkl`, `MyAnimeList`, `Kitsu`).
    pub fn new(oauth: Arc<OAuthManager>, storage: Arc<SqliteStorage>) -> VesselResult<Self> {
        let mut providers: HashMap<TrackerProviderKind, Arc<dyn TrackerProvider>> = HashMap::new();
        providers.insert(TrackerProviderKind::Trakt, Arc::new(TraktProvider::new()?));
        providers.insert(
            TrackerProviderKind::Anilist,
            Arc::new(AnilistProvider::new()?),
        );
        providers.insert(TrackerProviderKind::Simkl, Arc::new(SimklProvider::new()?));
        providers.insert(
            TrackerProviderKind::MyAnimeList,
            Arc::new(MalProvider::new()?),
        );
        providers.insert(TrackerProviderKind::Kitsu, Arc::new(KitsuProvider::new()?));
        Ok(Self {
            oauth,
            storage,
            providers,
        })
    }

    /// Replaces or registers a custom `TrackerProvider` (useful for tests or Phase 2B adapters).
    pub fn with_provider(mut self, provider: Arc<dyn TrackerProvider>) -> Self {
        self.providers.insert(provider.kind(), provider);
        self
    }

    /// Lists account status, client config readiness, and pending queue counts for all 5 trackers.
    pub async fn list_accounts_status(&self) -> VesselResult<Vec<TrackerAccountStatus>> {
        let saved = self.storage.list_tracker_accounts().await?;
        let saved_map: HashMap<String, StoredTrackerAccount> = saved
            .into_iter()
            .map(|row| (row.provider.clone(), row))
            .collect();
        let pending_counts = self.storage.count_pending_tracker_actions().await?;

        let order = [
            TrackerProviderKind::Trakt,
            TrackerProviderKind::Anilist,
            TrackerProviderKind::Simkl,
            TrackerProviderKind::MyAnimeList,
            TrackerProviderKind::Kitsu,
        ];
        let mut out = Vec::with_capacity(order.len());
        for kind in order {
            let oauth_kind = kind.oauth_provider();
            let has_client_config = self.oauth.has_client_config(oauth_kind).await?;
            let implemented = self
                .providers
                .get(&kind)
                .is_some_and(|p| p.is_implemented());
            let connected = implemented && self.oauth.get_token_bundle(oauth_kind).await?.is_some();
            let row = saved_map.get(kind.as_str());

            out.push(TrackerAccountStatus {
                provider: kind,
                display_name: kind.display_name().to_owned(),
                implemented,
                has_client_config,
                connected,
                username: row.and_then(|r| r.username.clone()),
                user_id: row.and_then(|r| r.user_id.clone()),
                auto_scrobble: row.is_none_or(|r| r.auto_scrobble),
                sync_library: row.is_none_or(|r| r.sync_library),
                last_synced_at: row.and_then(|r| r.last_synced_at.clone()),
                pending_queue_count: pending_counts.get(kind.as_str()).copied().unwrap_or(0),
            });
        }
        Ok(out)
    }

    /// Updates auto-scrobble / library sync toggles for `kind`.
    pub async fn set_preferences(
        &self,
        kind: TrackerProviderKind,
        auto_scrobble: bool,
        sync_library: bool,
    ) -> VesselResult<()> {
        let existing = self.storage.get_tracker_account(kind.as_str()).await?;
        let row = StoredTrackerAccount {
            provider: kind.as_str().to_owned(),
            username: existing.as_ref().and_then(|e| e.username.clone()),
            user_id: existing.as_ref().and_then(|e| e.user_id.clone()),
            auto_scrobble,
            sync_library,
            last_synced_at: existing.and_then(|e| e.last_synced_at),
            updated_at: String::new(),
        };
        self.storage.upsert_tracker_account(&row).await
    }

    /// Fetches the remote username/ID for `kind` using its stored OAuth token and persists it.
    pub async fn refresh_profile(&self, kind: TrackerProviderKind) -> VesselResult<TrackerProfile> {
        let provider = self.providers.get(&kind).ok_or_else(|| {
            VesselError::NotFound(format!("tracker '{}' not registered", kind.as_str()))
        })?;
        let oauth_kind = kind.oauth_provider();
        let token = self.oauth.get_valid_access_token(oauth_kind).await?;
        let client_id = self
            .oauth
            .get_default_effective_client_config(oauth_kind)
            .await?
            .map(|c| c.client_id);
        let profile = provider.fetch_profile(&token, client_id.as_deref()).await?;

        let existing = self.storage.get_tracker_account(kind.as_str()).await?;
        self.storage
            .upsert_tracker_account(&StoredTrackerAccount {
                provider: kind.as_str().to_owned(),
                username: Some(profile.username.clone()),
                user_id: profile.user_id.clone(),
                auto_scrobble: existing.as_ref().is_none_or(|e| e.auto_scrobble),
                sync_library: existing.as_ref().is_none_or(|e| e.sync_library),
                last_synced_at: existing.and_then(|e| e.last_synced_at),
                updated_at: String::new(),
            })
            .await?;
        Ok(profile)
    }

    /// Disconnects a tracker account from both OAuth tokens and SQLite metadata.
    pub async fn disconnect(&self, kind: TrackerProviderKind) -> VesselResult<()> {
        self.oauth.disconnect(kind.oauth_provider()).await?;
        self.storage.delete_tracker_account(kind.as_str()).await
    }

    /// Dispatches `action` to all eligible connected trackers; queues failures in SQLite for retry.
    pub async fn dispatch_or_enqueue(&self, action: &TrackerSyncAction) {
        let Ok(accounts) = self.list_accounts_status().await else {
            return;
        };
        let is_scrobble = matches!(action, TrackerSyncAction::Scrobble { .. });
        let Ok(payload_json) = serde_json::to_string(action) else {
            return;
        };

        for acc in accounts {
            if !acc.implemented || !acc.connected {
                continue;
            }
            if is_scrobble && !acc.auto_scrobble {
                continue;
            }
            if !is_scrobble && !acc.sync_library {
                continue;
            }
            if let Err(err) = self.dispatch_single(acc.provider, action).await {
                let _ = self
                    .storage
                    .enqueue_tracker_action(
                        acc.provider.as_str(),
                        &payload_json,
                        Some(&err.to_string()),
                    )
                    .await;
            }
        }
    }

    /// Retries due items in `tracker_sync_queue`, returning the count of flushed actions.
    pub async fn flush_queue(&self) -> VesselResult<usize> {
        let due = self.storage.list_due_tracker_actions(50).await?;
        let mut flushed = 0usize;
        for item in due {
            let Ok(kind) = serde_json::from_value::<TrackerProviderKind>(
                serde_json::Value::String(item.provider.clone()),
            ) else {
                let _ = self.storage.delete_queued_tracker_action(item.id).await;
                continue;
            };
            let Ok(action) = serde_json::from_str::<TrackerSyncAction>(&item.payload_json) else {
                let _ = self.storage.delete_queued_tracker_action(item.id).await;
                continue;
            };

            match self.dispatch_single(kind, &action).await {
                Ok(()) => {
                    self.storage.delete_queued_tracker_action(item.id).await?;
                    flushed += 1;
                }
                Err(err) => {
                    let msg = err.to_string();
                    let is_permanent_auth = msg.contains("401")
                        || msg.contains("403")
                        || msg.to_ascii_lowercase().contains("unauthorized");
                    if is_permanent_auth {
                        self.storage
                            .mark_tracker_action_permanent_failed(item.id, &msg)
                            .await?;
                    } else {
                        self.storage
                            .mark_tracker_action_failed(item.id, item.attempts, &msg)
                            .await?;
                    }
                }
            }
        }
        Ok(flushed)
    }

    /// Lists dead-letter failed tracker actions (`attempts >= 6`) for user review/retry.
    pub async fn list_failed_actions(
        &self,
        limit: usize,
    ) -> VesselResult<Vec<vessel_storage::QueuedTrackerAction>> {
        self.storage.list_failed_tracker_actions(limit).await
    }

    /// Resets a failed tracker action back to pending so the next flush retries it.
    pub async fn retry_failed_action(&self, id: i64) -> VesselResult<()> {
        self.storage.retry_failed_tracker_action(id).await
    }

    /// Deletes a failed tracker action from the dead-letter list.
    pub async fn clear_failed_action(&self, id: i64) -> VesselResult<()> {
        self.storage.clear_failed_tracker_action(id).await
    }

    async fn dispatch_single(
        &self,
        kind: TrackerProviderKind,
        action: &TrackerSyncAction,
    ) -> VesselResult<()> {
        let provider = self.providers.get(&kind).ok_or_else(|| {
            VesselError::NotFound(format!("tracker '{}' not registered", kind.as_str()))
        })?;
        let oauth_kind = kind.oauth_provider();
        let token = self.oauth.get_valid_access_token(oauth_kind).await?;
        let client_id = self
            .oauth
            .get_default_effective_client_config(oauth_kind)
            .await?
            .map(|c| c.client_id);
        provider
            .dispatch_action(&token, client_id.as_deref(), action)
            .await?;

        let _ = self.storage.touch_tracker_last_synced(kind.as_str()).await;
        Ok(())
    }

    /// Pulls watchlist/history entries from a connected tracker and merges them into Vessel's Library.
    pub async fn import_from_tracker(
        &self,
        kind: TrackerProviderKind,
    ) -> VesselResult<TrackerImportReport> {
        let provider = self.providers.get(&kind).ok_or_else(|| {
            VesselError::NotFound(format!("tracker '{}' not registered", kind.as_str()))
        })?;
        let oauth_kind = kind.oauth_provider();
        let token = self.oauth.get_valid_access_token(oauth_kind).await?;
        let client_id = self
            .oauth
            .get_default_effective_client_config(oauth_kind)
            .await?
            .map(|c| c.client_id);

        let pulled = provider.pull_library(&token, client_id.as_deref()).await?;
        let existing = self
            .storage
            .list_library_items(None)
            .await
            .unwrap_or_default();
        let existing_canonicals: std::collections::HashSet<String> = existing
            .iter()
            .filter_map(|item| item.canonical_id.clone())
            .collect();
        let catalog_plugin = PluginId::new("titles-container")?;

        let mut imported = 0usize;
        let mut skipped = 0usize;
        for entry in pulled {
            let (canonical_id, native_id) = if let Some(ref imdb) = entry.external_ids.imdb {
                (
                    format!("imdb:{imdb}"),
                    format!(
                        "{}:{}",
                        if entry.media_type == MediaType::Movie {
                            "movie"
                        } else {
                            "series"
                        },
                        imdb
                    ),
                )
            } else if let Some(tmdb) = entry.external_ids.tmdb {
                (
                    format!("tmdb:{tmdb}"),
                    format!(
                        "tmdb:{}:{}",
                        if entry.media_type == MediaType::Movie {
                            "movie"
                        } else {
                            "tv"
                        },
                        tmdb
                    ),
                )
            } else if let Some(al) = entry.external_ids.anilist {
                (format!("anilist:{al}"), format!("anilist:{al}"))
            } else {
                skipped += 1;
                continue;
            };

            if existing_canonicals.contains(&canonical_id) {
                skipped += 1;
                continue;
            }

            let lib_item = LibraryItem {
                media: MediaRef::new(catalog_plugin.clone(), native_id)?,
                canonical_id: Some(canonical_id),
                title: entry.title,
                media_type: entry.media_type,
                is_anime: entry.is_anime,
                poster_url: entry.poster_url,
                year: entry.year,
                status: entry.status,
                added_at: String::new(),
                updated_at: String::new(),
            };
            if self.storage.upsert_library(&lib_item).await.is_ok() {
                imported += 1;
            } else {
                skipped += 1;
            }
        }
        let _ = self.storage.touch_tracker_last_synced(kind.as_str()).await;
        Ok(TrackerImportReport {
            provider: kind.as_str().to_owned(),
            imported,
            skipped,
        })
    }
}

#[cfg(test)]
mod tests {
    use std::collections::BTreeMap;
    use std::sync::Arc;

    use axum::Router;
    use axum::extract::Json;
    use axum::http::StatusCode;
    use axum::routing::post;
    use tokio::net::TcpListener;
    use tokio::sync::Mutex;
    use vessel_auth::OAuthManager;
    use vessel_domain::{
        ExternalIds, MediaType, OAuthClientConfig, OAuthProviderKind, OAuthTokenBundle,
        SecretStore, TrackerProviderKind, TrackerSyncAction, TrackerSyncStatus, VesselResult,
    };
    use vessel_storage::{SqliteStorage, StorageActor};

    use super::TrackerManager;
    use crate::anilist::AnilistProvider;
    use crate::trakt::TraktProvider;

    #[derive(Default)]
    struct MemSecrets {
        map: Mutex<BTreeMap<String, String>>,
    }

    #[async_trait::async_trait]
    impl SecretStore for MemSecrets {
        async fn get(&self, key: &str) -> VesselResult<Option<String>> {
            Ok(self.map.lock().await.get(key).cloned())
        }

        async fn set(&self, key: &str, value: &str) -> VesselResult<()> {
            self.map
                .lock()
                .await
                .insert(key.to_owned(), value.to_owned());
            Ok(())
        }

        async fn delete(&self, key: &str) -> VesselResult<()> {
            self.map.lock().await.remove(key);
            Ok(())
        }
    }

    #[tokio::test]
    async fn dispatches_scrobble_to_trakt_and_anilist_and_queues_failures() {
        let received = Arc::new(Mutex::new(Vec::<String>::new()));
        let rec_trakt = Arc::clone(&received);
        let rec_anilist = Arc::clone(&received);

        let listener = TcpListener::bind("127.0.0.1:0").await.expect("bind");
        let addr = listener.local_addr().expect("addr");
        let app = Router::new()
            .route(
                "/scrobble/stop",
                post(move |Json(body): Json<serde_json::Value>| {
                    let rec = Arc::clone(&rec_trakt);
                    async move {
                        rec.lock().await.push(format!("trakt:{body}"));
                        StatusCode::OK
                    }
                }),
            )
            .route(
                "/graphql",
                post(move |Json(body): Json<serde_json::Value>| {
                    let rec = Arc::clone(&rec_anilist);
                    async move {
                        rec.lock().await.push(format!("anilist:{body}"));
                        (
                            StatusCode::OK,
                            Json(serde_json::json!({"data": {"SaveMediaListEntry": {"id": 1}}})),
                        )
                    }
                }),
            );
        tokio::spawn(async move {
            let _ = axum::serve(listener, app).await;
        });

        let base = format!("http://{addr}");
        let actor = StorageActor::open_in_memory().await.expect("actor");
        let storage = Arc::new(SqliteStorage::new(actor));
        let secrets: Arc<dyn SecretStore> = Arc::new(MemSecrets::default());
        let oauth = Arc::new(OAuthManager::new(secrets).expect("oauth"));

        for kind in [OAuthProviderKind::Trakt, OAuthProviderKind::Anilist] {
            oauth
                .save_client_config(
                    kind,
                    OAuthClientConfig {
                        client_id: "cid".into(),
                        client_secret: None,
                    },
                )
                .await
                .expect("client cfg");
            oauth
                .save_token_bundle(
                    kind,
                    &OAuthTokenBundle {
                        access_token: "valid-tok".into(),
                        refresh_token: None,
                        token_type: "Bearer".into(),
                        scope: None,
                        expires_at_epoch_secs: Some(9_999_999_999),
                    },
                )
                .await
                .expect("token");
        }

        let mgr = TrackerManager::new(oauth, Arc::clone(&storage))
            .expect("mgr")
            .with_provider(Arc::new(TraktProvider::with_base(&base).expect("trakt")))
            .with_provider(Arc::new(
                AnilistProvider::with_url(format!("{base}/graphql")).expect("anilist"),
            ));

        let action = TrackerSyncAction::Scrobble {
            external_ids: ExternalIds {
                imdb: Some("tt1234567".into()),
                anilist: Some(154587),
                ..Default::default()
            },
            title: "Frieren".into(),
            media_type: MediaType::Series,
            is_anime: true,
            season: 1,
            episode: 4,
            absolute_episode: Some(4),
            progress_pct: 92.0,
            completed: true,
        };
        mgr.dispatch_or_enqueue(&action).await;

        let calls = received.lock().await;
        assert_eq!(calls.len(), 2);
        assert!(calls.iter().any(|c| c.starts_with("trakt:")));
        assert!(calls.iter().any(|c| c.starts_with("anilist:")));

        let accounts = mgr.list_accounts_status().await.expect("accounts");
        assert_eq!(accounts.len(), 5);
        let trakt = accounts
            .iter()
            .find(|a| a.provider == TrackerProviderKind::Trakt)
            .unwrap();
        assert!(trakt.implemented);
        assert!(trakt.connected);
        let anilist = accounts
            .iter()
            .find(|a| a.provider == TrackerProviderKind::Anilist)
            .unwrap();
        assert!(anilist.implemented);
        assert!(anilist.connected);
        assert_eq!(
            TrackerSyncStatus::from(vessel_domain::LibraryStatus::Completed),
            TrackerSyncStatus::Completed
        );
    }

    #[tokio::test]
    async fn core_trackers_are_implemented_while_secondary_wait() {
        let actor = StorageActor::open_in_memory().await.expect("actor");
        let storage = Arc::new(SqliteStorage::new(actor));
        let secrets: Arc<dyn SecretStore> = Arc::new(MemSecrets::default());
        let oauth = Arc::new(OAuthManager::new(secrets).expect("oauth"));
        let mgr = TrackerManager::new(oauth, storage).expect("mgr");

        let accounts = mgr.list_accounts_status().await.expect("accounts");
        assert_eq!(accounts.len(), 5);
        for acc in accounts {
            let expected_implemented = matches!(
                acc.provider,
                TrackerProviderKind::Anilist
                    | TrackerProviderKind::Trakt
                    | TrackerProviderKind::Simkl
            );
            assert_eq!(
                acc.implemented, expected_implemented,
                "{} implemented state mismatch",
                acc.display_name
            );
            if acc.provider == TrackerProviderKind::Anilist {
                let expected_has_cfg = option_env!("VESSEL_ANILIST_LOOPBACK_CLIENT_ID")
                    .is_some_and(|s| !s.trim().is_empty());
                assert_eq!(acc.has_client_config, expected_has_cfg);
            }
        }
    }
}
