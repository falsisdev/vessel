//! AniList GraphQL v2 tracker adapter (`SaveMediaListEntry` + `Viewer`).

use async_trait::async_trait;
use serde::Deserialize;
use vessel_domain::{
    TrackerProviderKind, TrackerSyncAction, TrackerSyncStatus, VesselError, VesselResult,
    http_client_builder,
};

use crate::{TrackerProfile, TrackerProvider};

pub struct AnilistProvider {
    http: reqwest::Client,
    graphql_url: String,
}

impl AnilistProvider {
    pub fn new() -> VesselResult<Self> {
        Self::with_url("https://graphql.anilist.co")
    }

    pub fn with_url(graphql_url: impl Into<String>) -> VesselResult<Self> {
        let http = http_client_builder()
            .connect_timeout(std::time::Duration::from_secs(10))
            .timeout(std::time::Duration::from_secs(20))
            .build()
            .map_err(|err| VesselError::Network(format!("build anilist http client: {err}")))?;
        Ok(Self {
            http,
            graphql_url: graphql_url.into(),
        })
    }
}

fn map_anilist_status(status: TrackerSyncStatus) -> &'static str {
    match status {
        TrackerSyncStatus::Watching => "CURRENT",
        TrackerSyncStatus::Completed => "COMPLETED",
        TrackerSyncStatus::PlanToWatch => "PLANNING",
        TrackerSyncStatus::OnHold => "PAUSED",
        TrackerSyncStatus::Dropped => "DROPPED",
    }
}

fn check_graphql_errors(text: &str, context: &str) -> VesselResult<()> {
    let Ok(val) = serde_json::from_str::<serde_json::Value>(text) else {
        return Ok(());
    };
    if let Some(errors) = val.get("errors").and_then(|v| v.as_array())
        && !errors.is_empty()
    {
        let msgs: Vec<&str> = errors
            .iter()
            .filter_map(|e| e.get("message").and_then(|m| m.as_str()))
            .collect();
        let summary = if msgs.is_empty() {
            "unknown GraphQL error".to_owned()
        } else {
            msgs.join("; ")
        };
        return Err(VesselError::Network(format!(
            "anilist {context} GraphQL error: {summary}"
        )));
    }
    Ok(())
}

#[async_trait]
impl TrackerProvider for AnilistProvider {
    fn kind(&self) -> TrackerProviderKind {
        TrackerProviderKind::Anilist
    }

    fn is_implemented(&self) -> bool {
        true
    }

    async fn fetch_profile(
        &self,
        access_token: &str,
        _client_id: Option<&str>,
    ) -> VesselResult<TrackerProfile> {
        let query = r#"query { Viewer { id name } }"#;
        let resp = self
            .http
            .post(&self.graphql_url)
            .bearer_auth(access_token)
            .json(&serde_json::json!({ "query": query }))
            .send()
            .await
            .map_err(|err| VesselError::Network(format!("anilist viewer request: {err}")))?;

        let status = resp.status();
        let text = resp
            .text()
            .await
            .map_err(|err| VesselError::Network(format!("anilist viewer read: {err}")))?;
        if !status.is_success() {
            return Err(VesselError::Network(format!(
                "anilist viewer HTTP {status}: {}",
                text.trim()
            )));
        }
        check_graphql_errors(&text, "viewer")?;

        #[derive(Deserialize)]
        struct Viewer {
            id: u64,
            name: String,
        }
        #[derive(Deserialize)]
        struct Data {
            #[serde(rename = "Viewer")]
            viewer: Viewer,
        }
        #[derive(Deserialize)]
        struct Envelope {
            data: Data,
        }

        let parsed: Envelope = serde_json::from_str(&text)
            .map_err(|err| VesselError::Network(format!("decode anilist viewer: {err}")))?;
        Ok(TrackerProfile {
            username: parsed.data.viewer.name,
            user_id: Some(parsed.data.viewer.id.to_string()),
        })
    }

    async fn dispatch_action(
        &self,
        access_token: &str,
        _client_id: Option<&str>,
        action: &TrackerSyncAction,
    ) -> VesselResult<()> {
        let (media_id, status_str, progress) = match action {
            TrackerSyncAction::Scrobble {
                external_ids,
                media_type,
                episode,
                absolute_episode,
                progress_pct,
                completed,
                ..
            } => {
                let Some(id) = external_ids.anilist else {
                    return Ok(());
                };
                if !*completed && *progress_pct < 80.0 {
                    return Ok(());
                }
                let ep_num = absolute_episode.unwrap_or(*episode).max(1);
                let target_status = if *completed && *media_type == vessel_domain::MediaType::Movie {
                    "COMPLETED"
                } else {
                    "CURRENT"
                };
                (id, target_status, Some(ep_num))
            }
            TrackerSyncAction::SetLibraryStatus {
                external_ids,
                status,
                ..
            } => {
                let Some(id) = external_ids.anilist else {
                    return Ok(());
                };
                (id, map_anilist_status(*status), None)
            }
        };

        let mutation = r#"
            mutation ($mediaId: Int!, $status: MediaListStatus, $progress: Int) {
                SaveMediaListEntry(mediaId: $mediaId, status: $status, progress: $progress) {
                    id
                    status
                    progress
                }
            }
        "#;
        let mut vars = serde_json::json!({
            "mediaId": media_id,
            "status": status_str,
        });
        if let Some(ep) = progress {
            vars["progress"] = serde_json::Value::Number(ep.into());
        }

        let resp = self
            .http
            .post(&self.graphql_url)
            .bearer_auth(access_token)
            .json(&serde_json::json!({
                "query": mutation,
                "variables": vars,
            }))
            .send()
            .await
            .map_err(|err| VesselError::Network(format!("anilist mutation: {err}")))?;
        let status = resp.status();
        let body = resp.text().await.unwrap_or_default();
        if !status.is_success() {
            return Err(VesselError::Network(format!(
                "anilist mutation HTTP {status}: {}",
                body.trim()
            )));
        }
        check_graphql_errors(&body, "mutation")?;
        Ok(())
    }

    async fn pull_library(
        &self,
        access_token: &str,
        _client_id: Option<&str>,
    ) -> VesselResult<Vec<crate::ImportedTrackerItem>> {
        let profile = self.fetch_profile(access_token, None).await?;
        let user_id: u64 = profile
            .user_id
            .as_deref()
            .and_then(|s| s.parse().ok())
            .ok_or_else(|| VesselError::Network("anilist viewer id missing".into()))?;
        let query = r#"
            query ($userId: Int!) {
                MediaListCollection(userId: $userId, type: ANIME) {
                    lists {
                        status
                        entries {
                            status
                            media {
                                id
                                idMal
                                format
                                seasonYear
                                title { romaji english }
                                coverImage { large }
                            }
                        }
                    }
                }
            }
        "#;
        let resp = self
            .http
            .post(&self.graphql_url)
            .bearer_auth(access_token)
            .json(&serde_json::json!({ "query": query, "variables": { "userId": user_id } }))
            .send()
            .await
            .map_err(|err| VesselError::Network(format!("anilist pull library: {err}")))?;
        let status = resp.status();
        let text = resp
            .text()
            .await
            .map_err(|err| VesselError::Network(format!("read anilist library: {err}")))?;
        if !status.is_success() {
            return Err(VesselError::Network(format!(
                "anilist pull HTTP {status}: {}",
                text.trim()
            )));
        }
        check_graphql_errors(&text, "pull library")?;
        let val: serde_json::Value = serde_json::from_str(&text)
            .map_err(|err| VesselError::Network(format!("decode anilist library: {err}")))?;
        let mut out = Vec::new();
        if let Some(lists) = val
            .pointer("/data/MediaListCollection/lists")
            .and_then(|v| v.as_array())
        {
            for list in lists {
                let Some(entries) = list.get("entries").and_then(|v| v.as_array()) else {
                    continue;
                };
                for entry in entries {
                    let Some(media) = entry.get("media") else {
                        continue;
                    };
                    let Some(al_id) = media.get("id").and_then(|v| v.as_u64()) else {
                        continue;
                    };
                    let title = media
                        .pointer("/title/english")
                        .and_then(|v| v.as_str())
                        .or_else(|| media.pointer("/title/romaji").and_then(|v| v.as_str()))
                        .unwrap_or("Anime")
                        .to_owned();
                    let fmt = media.get("format").and_then(|v| v.as_str()).unwrap_or("");
                    let media_type = if fmt == "MOVIE" {
                        vessel_domain::MediaType::Movie
                    } else {
                        vessel_domain::MediaType::Series
                    };
                    let st = match entry.get("status").and_then(|v| v.as_str()).unwrap_or("") {
                        "CURRENT" | "REPEATING" => vessel_domain::LibraryStatus::Watching,
                        "COMPLETED" => vessel_domain::LibraryStatus::Completed,
                        "PAUSED" => vessel_domain::LibraryStatus::OnHold,
                        "DROPPED" => vessel_domain::LibraryStatus::Dropped,
                        _ => vessel_domain::LibraryStatus::PlanToWatch,
                    };
                    out.push(crate::ImportedTrackerItem {
                        title,
                        media_type,
                        is_anime: true,
                        status: st,
                        external_ids: vessel_domain::ExternalIds {
                            anilist: Some(al_id),
                            mal: media.get("idMal").and_then(|v| v.as_u64()),
                            ..Default::default()
                        },
                        poster_url: media
                            .pointer("/coverImage/large")
                            .and_then(|v| v.as_str())
                            .map(str::to_owned),
                        year: media
                            .get("seasonYear")
                            .and_then(|v| v.as_u64())
                            .and_then(|y| u16::try_from(y).ok()),
                    });
                }
            }
        }
        Ok(out)
    }
}
