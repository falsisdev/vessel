//! Simkl REST v2 tracker adapter (profile, checkin/scrobble, and watchlist sync).

use async_trait::async_trait;
use serde::Deserialize;
use vessel_domain::{
    ExternalIds, MediaType, TrackerProviderKind, TrackerSyncAction, TrackerSyncStatus, VesselError,
    VesselResult, http_client_builder,
};

use crate::{TrackerProfile, TrackerProvider};

pub struct SimklProvider {
    http: reqwest::Client,
    api_base: String,
}

impl SimklProvider {
    pub fn new() -> VesselResult<Self> {
        Self::with_base("https://api.simkl.com")
    }

    pub fn with_base(api_base: impl Into<String>) -> VesselResult<Self> {
        let http = http_client_builder()
            .connect_timeout(std::time::Duration::from_secs(10))
            .timeout(std::time::Duration::from_secs(20))
            .build()
            .map_err(|err| VesselError::Network(format!("build simkl http client: {err}")))?;
        Ok(Self {
            http,
            api_base: api_base.into().trim_end_matches('/').to_owned(),
        })
    }
}

fn simkl_ids(ids: &ExternalIds) -> serde_json::Value {
    let mut obj = serde_json::Map::new();
    if let Some(simkl) = ids.simkl {
        obj.insert("simkl".into(), serde_json::Value::Number(simkl.into()));
    }
    if let Some(ref imdb) = ids.imdb {
        obj.insert("imdb".into(), serde_json::Value::String(imdb.clone()));
    }
    if let Some(tmdb) = ids.tmdb {
        obj.insert("tmdb".into(), serde_json::Value::Number(tmdb.into()));
    }
    if let Some(tvdb) = ids.tvdb {
        obj.insert("tvdb".into(), serde_json::Value::Number(tvdb.into()));
    }
    if let Some(mal) = ids.mal {
        obj.insert("mal".into(), serde_json::Value::Number(mal.into()));
    }
    if let Some(anilist) = ids.anilist {
        obj.insert("anilist".into(), serde_json::Value::Number(anilist.into()));
    }
    serde_json::Value::Object(obj)
}

fn map_simkl_status(status: TrackerSyncStatus) -> &'static str {
    match status {
        TrackerSyncStatus::Watching => "watching",
        TrackerSyncStatus::Completed => "completed",
        TrackerSyncStatus::PlanToWatch => "plantowatch",
        TrackerSyncStatus::OnHold => "hold",
        TrackerSyncStatus::Dropped => "dropped",
    }
}

#[async_trait]
impl TrackerProvider for SimklProvider {
    fn kind(&self) -> TrackerProviderKind {
        TrackerProviderKind::Simkl
    }

    fn is_implemented(&self) -> bool {
        true
    }

    async fn fetch_profile(
        &self,
        access_token: &str,
        client_id: Option<&str>,
    ) -> VesselResult<TrackerProfile> {
        let cid = client_id.unwrap_or_default();
        let resp = self
            .http
            .get(format!("{}/users/settings", self.api_base))
            .bearer_auth(access_token)
            .header("simkl-api-key", cid)
            .send()
            .await
            .map_err(|err| VesselError::Network(format!("simkl profile request: {err}")))?;
        let status = resp.status();
        let text = resp
            .text()
            .await
            .map_err(|err| VesselError::Network(format!("simkl profile read: {err}")))?;
        if !status.is_success() {
            return Err(VesselError::Network(format!(
                "simkl profile HTTP {status}: {}",
                text.trim()
            )));
        }

        #[derive(Deserialize)]
        struct User {
            name: String,
        }
        #[derive(Deserialize)]
        struct Account {
            id: Option<u64>,
        }
        #[derive(Deserialize)]
        struct SettingsResp {
            user: User,
            account: Option<Account>,
        }

        let parsed: SettingsResp = serde_json::from_str(&text)
            .map_err(|err| VesselError::Network(format!("decode simkl profile: {err}")))?;
        Ok(TrackerProfile {
            username: parsed.user.name,
            user_id: parsed.account.and_then(|a| a.id.map(|id| id.to_string())),
        })
    }

    async fn dispatch_action(
        &self,
        access_token: &str,
        client_id: Option<&str>,
        action: &TrackerSyncAction,
    ) -> VesselResult<()> {
        let cid = client_id.unwrap_or_default();
        match action {
            TrackerSyncAction::Scrobble {
                external_ids,
                title,
                media_type,
                is_anime,
                season,
                episode,
                progress_pct,
                completed,
                ..
            } => {
                if external_ids.is_empty() {
                    return Ok(());
                }
                let endpoint = if *completed || *progress_pct >= 80.0 {
                    "scrobble/stop"
                } else {
                    "scrobble/pause"
                };
                let ids = simkl_ids(external_ids);
                let payload = if *media_type == MediaType::Movie {
                    serde_json::json!({
                        "movie": { "title": title, "ids": ids },
                        "progress": (*progress_pct).clamp(0.0, 100.0)
                    })
                } else if *is_anime {
                    serde_json::json!({
                        "show": { "title": title, "ids": ids },
                        "episode": { "number": episode },
                        "progress": (*progress_pct).clamp(0.0, 100.0)
                    })
                } else {
                    serde_json::json!({
                        "show": { "title": title, "ids": ids },
                        "episode": { "season": season, "number": episode },
                        "progress": (*progress_pct).clamp(0.0, 100.0)
                    })
                };
                let resp = self
                    .http
                    .post(format!("{}/{endpoint}", self.api_base))
                    .bearer_auth(access_token)
                    .header("simkl-api-key", cid)
                    .json(&payload)
                    .send()
                    .await
                    .map_err(|err| VesselError::Network(format!("simkl {endpoint}: {err}")))?;
                if !resp.status().is_success() {
                    let st = resp.status();
                    let body = resp.text().await.unwrap_or_default();
                    return Err(VesselError::Network(format!(
                        "simkl {endpoint} HTTP {st}: {}",
                        body.trim()
                    )));
                }
                Ok(())
            }
            TrackerSyncAction::SetLibraryStatus {
                external_ids,
                media_type,
                status,
                ..
            } => {
                if external_ids.is_empty() {
                    return Ok(());
                }
                let ids = simkl_ids(external_ids);
                let to_status = map_simkl_status(*status);
                let payload = if *media_type == MediaType::Movie {
                    serde_json::json!({ "movies": [{ "to": to_status, "ids": ids }] })
                } else if external_ids.anilist.is_some() || external_ids.mal.is_some() {
                    serde_json::json!({ "anime": [{ "to": to_status, "ids": ids }] })
                } else {
                    serde_json::json!({ "shows": [{ "to": to_status, "ids": ids }] })
                };
                let resp = self
                    .http
                    .post(format!("{}/sync/add-to-list", self.api_base))
                    .bearer_auth(access_token)
                    .header("simkl-api-key", cid)
                    .json(&payload)
                    .send()
                    .await
                    .map_err(|err| VesselError::Network(format!("simkl add-to-list: {err}")))?;
                if !resp.status().is_success() {
                    let st = resp.status();
                    let body = resp.text().await.unwrap_or_default();
                    return Err(VesselError::Network(format!(
                        "simkl add-to-list HTTP {st}: {}",
                        body.trim()
                    )));
                }
                Ok(())
            }
        }
    }

    async fn pull_library(
        &self,
        access_token: &str,
        client_id: Option<&str>,
    ) -> VesselResult<Vec<crate::ImportedTrackerItem>> {
        let cid = client_id.unwrap_or_default();
        let resp = self
            .http
            .get(format!("{}/sync/all-items", self.api_base))
            .bearer_auth(access_token)
            .header("simkl-api-key", cid)
            .send()
            .await
            .map_err(|err| VesselError::Network(format!("simkl pull library: {err}")))?;
        if !resp.status().is_success() {
            let st = resp.status();
            let body = resp.text().await.unwrap_or_default();
            return Err(VesselError::Network(format!(
                "simkl all-items HTTP {st}: {}",
                body.trim()
            )));
        }
        let val: serde_json::Value = resp
            .json()
            .await
            .map_err(|err| VesselError::Network(format!("decode simkl all-items: {err}")))?;
        let mut out = Vec::new();
        for (bucket, item_key, media_type, is_anime) in [
            ("movies", "movie", MediaType::Movie, false),
            ("shows", "show", MediaType::Series, false),
            ("anime", "show", MediaType::Series, true),
        ] {
            let Some(arr) = val.get(bucket).and_then(|v| v.as_array()) else {
                continue;
            };
            for row in arr {
                let Some(obj) = row.get(item_key) else {
                    continue;
                };
                let title = obj
                    .get("title")
                    .and_then(|v| v.as_str())
                    .unwrap_or("Untitled")
                    .to_owned();
                let ids = obj.get("ids");
                let imdb = ids
                    .and_then(|i| i.get("imdb"))
                    .and_then(|v| v.as_str())
                    .map(str::to_owned);
                let tmdb = ids
                    .and_then(|i| i.get("tmdb"))
                    .and_then(|v| v.as_u64().or_else(|| v.as_str().and_then(|s| s.parse().ok())));
                let anilist = ids
                    .and_then(|i| i.get("anilist"))
                    .and_then(|v| v.as_u64().or_else(|| v.as_str().and_then(|s| s.parse().ok())));
                if imdb.is_none() && tmdb.is_none() && anilist.is_none() {
                    continue;
                }
                let st = match row.get("status").and_then(|v| v.as_str()).unwrap_or("") {
                    "watching" => vessel_domain::LibraryStatus::Watching,
                    "completed" => vessel_domain::LibraryStatus::Completed,
                    "hold" => vessel_domain::LibraryStatus::OnHold,
                    "dropped" => vessel_domain::LibraryStatus::Dropped,
                    _ => vessel_domain::LibraryStatus::PlanToWatch,
                };
                out.push(crate::ImportedTrackerItem {
                    title,
                    media_type,
                    is_anime,
                    status: st,
                    external_ids: ExternalIds {
                        imdb,
                        tmdb,
                        anilist,
                        ..Default::default()
                    },
                    poster_url: None,
                    year: obj
                        .get("year")
                        .and_then(|v| v.as_u64())
                        .and_then(|y| u16::try_from(y).ok()),
                });
            }
        }
        Ok(out)
    }
}
