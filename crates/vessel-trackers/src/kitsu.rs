//! Kitsu JSON:API tracker adapter (`users?filter[self]=true`, `library-entries`).

use async_trait::async_trait;
use serde::Deserialize;
use vessel_domain::{
    TrackerProviderKind, TrackerSyncAction, TrackerSyncStatus, VesselError, VesselResult,
    http_client_builder,
};

use crate::{TrackerProfile, TrackerProvider};

pub struct KitsuProvider {
    http: reqwest::Client,
    api_base: String,
}

impl KitsuProvider {
    pub fn new() -> VesselResult<Self> {
        Self::with_base("https://kitsu.io/api/edge")
    }

    pub fn with_base(api_base: impl Into<String>) -> VesselResult<Self> {
        let http = http_client_builder()
            .connect_timeout(std::time::Duration::from_secs(10))
            .timeout(std::time::Duration::from_secs(20))
            .build()
            .map_err(|err| VesselError::Network(format!("build kitsu http client: {err}")))?;
        Ok(Self {
            http,
            api_base: api_base.into().trim_end_matches('/').to_owned(),
        })
    }

    async fn fetch_self_user_id(&self, access_token: &str) -> VesselResult<String> {
        let profile = self.fetch_profile(access_token, None).await?;
        profile
            .user_id
            .ok_or_else(|| VesselError::Network("kitsu profile missing user id".into()))
    }
}

fn map_kitsu_status(status: TrackerSyncStatus) -> &'static str {
    match status {
        TrackerSyncStatus::Watching => "current",
        TrackerSyncStatus::Completed => "completed",
        TrackerSyncStatus::PlanToWatch => "planned",
        TrackerSyncStatus::OnHold => "on_hold",
        TrackerSyncStatus::Dropped => "dropped",
    }
}

#[async_trait]
impl TrackerProvider for KitsuProvider {
    fn kind(&self) -> TrackerProviderKind {
        TrackerProviderKind::Kitsu
    }

    fn is_implemented(&self) -> bool {
        false
    }

    async fn fetch_profile(
        &self,
        access_token: &str,
        _client_id: Option<&str>,
    ) -> VesselResult<TrackerProfile> {
        let resp = self
            .http
            .get(format!("{}/users?filter[self]=true", self.api_base))
            .bearer_auth(access_token)
            .header("Accept", "application/vnd.api+json")
            .send()
            .await
            .map_err(|err| VesselError::Network(format!("kitsu profile request: {err}")))?;
        let status = resp.status();
        let text = resp
            .text()
            .await
            .map_err(|err| VesselError::Network(format!("kitsu profile read: {err}")))?;
        if !status.is_success() {
            return Err(VesselError::Network(format!(
                "kitsu profile HTTP {status}: {}",
                text.trim()
            )));
        }

        #[derive(Deserialize)]
        struct Attrs {
            name: String,
        }
        #[derive(Deserialize)]
        struct UserItem {
            id: String,
            attributes: Attrs,
        }
        #[derive(Deserialize)]
        struct Envelope {
            data: Vec<UserItem>,
        }

        let parsed: Envelope = serde_json::from_str(&text)
            .map_err(|err| VesselError::Network(format!("decode kitsu profile: {err}")))?;
        let first =
            parsed.data.into_iter().next().ok_or_else(|| {
                VesselError::Network("kitsu profile returned empty user list".into())
            })?;
        Ok(TrackerProfile {
            username: first.attributes.name,
            user_id: Some(first.id),
        })
    }

    async fn dispatch_action(
        &self,
        access_token: &str,
        _client_id: Option<&str>,
        action: &TrackerSyncAction,
    ) -> VesselResult<()> {
        match action {
            TrackerSyncAction::Scrobble {
                external_ids,
                episode,
                absolute_episode,
                progress_pct,
                completed,
                ..
            } => {
                let Some(kitsu_id) = external_ids.kitsu else {
                    return Ok(());
                };
                if !*completed && *progress_pct < 80.0 {
                    return Ok(());
                }
                let user_id = self.fetch_self_user_id(access_token).await?;
                let ep_num = absolute_episode.unwrap_or(*episode).max(1);
                let kitsu_status = if *completed { "completed" } else { "current" };
                let payload = serde_json::json!({
                    "data": {
                        "type": "libraryEntries",
                        "attributes": {
                            "status": kitsu_status,
                            "progress": ep_num
                        },
                        "relationships": {
                            "user": { "data": { "type": "users", "id": user_id } },
                            "anime": { "data": { "type": "anime", "id": kitsu_id.to_string() } }
                        }
                    }
                });
                let resp = self
                    .http
                    .post(format!("{}/library-entries", self.api_base))
                    .bearer_auth(access_token)
                    .header("Accept", "application/vnd.api+json")
                    .header("Content-Type", "application/vnd.api+json")
                    .json(&payload)
                    .send()
                    .await
                    .map_err(|err| VesselError::Network(format!("kitsu scrobble: {err}")))?;
                if !resp.status().is_success() {
                    let st = resp.status();
                    let body = resp.text().await.unwrap_or_default();
                    return Err(VesselError::Network(format!(
                        "kitsu scrobble HTTP {st}: {}",
                        body.trim()
                    )));
                }
                Ok(())
            }
            TrackerSyncAction::SetLibraryStatus {
                external_ids,
                status,
                ..
            } => {
                let Some(kitsu_id) = external_ids.kitsu else {
                    return Ok(());
                };
                let user_id = self.fetch_self_user_id(access_token).await?;
                let payload = serde_json::json!({
                    "data": {
                        "type": "libraryEntries",
                        "attributes": {
                            "status": map_kitsu_status(*status)
                        },
                        "relationships": {
                            "user": { "data": { "type": "users", "id": user_id } },
                            "anime": { "data": { "type": "anime", "id": kitsu_id.to_string() } }
                        }
                    }
                });
                let resp = self
                    .http
                    .post(format!("{}/library-entries", self.api_base))
                    .bearer_auth(access_token)
                    .header("Accept", "application/vnd.api+json")
                    .header("Content-Type", "application/vnd.api+json")
                    .json(&payload)
                    .send()
                    .await
                    .map_err(|err| VesselError::Network(format!("kitsu list status: {err}")))?;
                if !resp.status().is_success() {
                    let st = resp.status();
                    let body = resp.text().await.unwrap_or_default();
                    return Err(VesselError::Network(format!(
                        "kitsu list status HTTP {st}: {}",
                        body.trim()
                    )));
                }
                Ok(())
            }
        }
    }
}
