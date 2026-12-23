//! MyAnimeList API v2 tracker adapter (`users/@me`, `anime/{id}/my_list_status`).

use async_trait::async_trait;
use serde::Deserialize;
use vessel_domain::{
    TrackerProviderKind, TrackerSyncAction, TrackerSyncStatus, VesselError, VesselResult,
    http_client_builder,
};

use crate::{TrackerProfile, TrackerProvider};

pub struct MalProvider {
    http: reqwest::Client,
    api_base: String,
}

impl MalProvider {
    pub fn new() -> VesselResult<Self> {
        Self::with_base("https://api.myanimelist.net/v2")
    }

    pub fn with_base(api_base: impl Into<String>) -> VesselResult<Self> {
        let http = http_client_builder()
            .connect_timeout(std::time::Duration::from_secs(10))
            .timeout(std::time::Duration::from_secs(20))
            .build()
            .map_err(|err| VesselError::Network(format!("build mal http client: {err}")))?;
        Ok(Self {
            http,
            api_base: api_base.into().trim_end_matches('/').to_owned(),
        })
    }
}

fn map_mal_status(status: TrackerSyncStatus) -> &'static str {
    match status {
        TrackerSyncStatus::Watching => "watching",
        TrackerSyncStatus::Completed => "completed",
        TrackerSyncStatus::PlanToWatch => "plan_to_watch",
        TrackerSyncStatus::OnHold => "on_hold",
        TrackerSyncStatus::Dropped => "dropped",
    }
}

#[async_trait]
impl TrackerProvider for MalProvider {
    fn kind(&self) -> TrackerProviderKind {
        TrackerProviderKind::MyAnimeList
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
            .get(format!("{}/users/@me", self.api_base))
            .bearer_auth(access_token)
            .send()
            .await
            .map_err(|err| VesselError::Network(format!("mal profile request: {err}")))?;
        let status = resp.status();
        let text = resp
            .text()
            .await
            .map_err(|err| VesselError::Network(format!("mal profile read: {err}")))?;
        if !status.is_success() {
            return Err(VesselError::Network(format!(
                "mal profile HTTP {status}: {}",
                text.trim()
            )));
        }

        #[derive(Deserialize)]
        struct MalUser {
            id: u64,
            name: String,
        }

        let parsed: MalUser = serde_json::from_str(&text)
            .map_err(|err| VesselError::Network(format!("decode mal profile: {err}")))?;
        Ok(TrackerProfile {
            username: parsed.name,
            user_id: Some(parsed.id.to_string()),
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
                let Some(mal_id) = external_ids.mal else {
                    return Ok(());
                };
                if !*completed && *progress_pct < 80.0 {
                    return Ok(());
                }
                let ep_num = absolute_episode.unwrap_or(*episode).max(1);
                let mal_status = if *completed { "completed" } else { "watching" };
                let form_body = format!("status={mal_status}&num_watched_episodes={ep_num}");
                let resp = self
                    .http
                    .patch(format!("{}/anime/{mal_id}/my_list_status", self.api_base))
                    .bearer_auth(access_token)
                    .header("Content-Type", "application/x-www-form-urlencoded")
                    .body(form_body)
                    .send()
                    .await
                    .map_err(|err| VesselError::Network(format!("mal scrobble: {err}")))?;
                if !resp.status().is_success() {
                    let st = resp.status();
                    let body = resp.text().await.unwrap_or_default();
                    return Err(VesselError::Network(format!(
                        "mal scrobble HTTP {st}: {}",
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
                let Some(mal_id) = external_ids.mal else {
                    return Ok(());
                };
                let form_body = format!("status={}", map_mal_status(*status));
                let resp = self
                    .http
                    .patch(format!("{}/anime/{mal_id}/my_list_status", self.api_base))
                    .bearer_auth(access_token)
                    .header("Content-Type", "application/x-www-form-urlencoded")
                    .body(form_body)
                    .send()
                    .await
                    .map_err(|err| VesselError::Network(format!("mal list status: {err}")))?;
                if !resp.status().is_success() {
                    let st = resp.status();
                    let body = resp.text().await.unwrap_or_default();
                    return Err(VesselError::Network(format!(
                        "mal list status HTTP {st}: {}",
                        body.trim()
                    )));
                }
                Ok(())
            }
        }
    }
}
