//! Persistent offline metadata snapshots for downloaded movies and series.

use rusqlite::OptionalExtension;
use serde::{Deserialize, Serialize};
use vessel_domain::{VesselError, VesselResult};

use crate::{SqliteStorage, map_sql_err};

/// Minimal episode skeleton retained for non-downloaded episodes in offline mode.
#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct OfflineEpisodeSkeleton {
    pub stream_id: String,
    pub season: u32,
    pub episode: u32,
    #[serde(default, skip_serializing_if = "Option::is_none")]
    pub absolute_episode: Option<u32>,
    #[serde(default, skip_serializing_if = "Option::is_none")]
    pub title: Option<String>,
}

/// Full episode metadata retained only for episodes that have been downloaded.
#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct OfflineEpisodeDetail {
    pub stream_id: String,
    pub season: u32,
    pub episode: u32,
    #[serde(default, skip_serializing_if = "Option::is_none")]
    pub absolute_episode: Option<u32>,
    #[serde(default, skip_serializing_if = "Option::is_none")]
    pub title: Option<String>,
    #[serde(default, skip_serializing_if = "Option::is_none")]
    pub overview: Option<String>,
    #[serde(default, skip_serializing_if = "Option::is_none")]
    pub air_date: Option<String>,
    #[serde(default, skip_serializing_if = "Option::is_none")]
    pub thumbnail_url: Option<String>,
    #[serde(default, skip_serializing_if = "Option::is_none")]
    pub local_thumbnail_path: Option<String>,
}

/// Base media metadata snapshot + local image references stored for offline viewing.
#[derive(Debug, Clone, PartialEq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct OfflineMediaMetadata {
    pub plugin_id: String,
    pub native_id: String,
    pub media_type: String,
    #[serde(default)]
    pub is_anime: bool,
    pub title: String,
    #[serde(default, skip_serializing_if = "Option::is_none")]
    pub original_title: Option<String>,
    #[serde(default, skip_serializing_if = "Option::is_none")]
    pub year: Option<u16>,
    #[serde(default, skip_serializing_if = "Option::is_none")]
    pub synopsis: Option<String>,
    #[serde(default)]
    pub genres: Vec<String>,
    #[serde(default, skip_serializing_if = "Option::is_none")]
    pub rating: Option<f32>,
    #[serde(default, skip_serializing_if = "Option::is_none")]
    pub status: Option<String>,
    #[serde(default, skip_serializing_if = "Option::is_none")]
    pub poster_url: Option<String>,
    #[serde(default, skip_serializing_if = "Option::is_none")]
    pub backdrop_url: Option<String>,
    #[serde(default, skip_serializing_if = "Option::is_none")]
    pub local_poster_path: Option<String>,
    #[serde(default, skip_serializing_if = "Option::is_none")]
    pub local_backdrop_path: Option<String>,
    pub meta_dir: String,
    #[serde(default)]
    pub episodes_skeleton: Vec<OfflineEpisodeSkeleton>,
    #[serde(default)]
    pub downloaded_episodes: Vec<OfflineEpisodeDetail>,
    #[serde(default)]
    pub updated_at: String,
}

impl SqliteStorage {
    /// Stores or updates the offline metadata snapshot for `(plugin_id, native_id)`.
    pub async fn upsert_offline_media_metadata(
        &self,
        meta: &OfflineMediaMetadata,
    ) -> VesselResult<()> {
        let plugin_id = meta.plugin_id.clone();
        let native_id = meta.native_id.clone();
        let payload_json = serde_json::to_string(meta)
            .map_err(|err| VesselError::Storage(format!("encode offline metadata: {err}")))?;
        self.actor()
            .execute(move |db| {
                db.conn()
                    .execute(
                        "INSERT INTO offline_media_metadata (plugin_id, native_id, payload_json, updated_at)
                         VALUES (?1, ?2, ?3, strftime('%Y-%m-%dT%H:%M:%SZ', 'now'))
                         ON CONFLICT(plugin_id, native_id) DO UPDATE SET
                             payload_json = excluded.payload_json,
                             updated_at = excluded.updated_at",
                        (&plugin_id, &native_id, &payload_json),
                    )
                    .map_err(map_sql_err)?;
                Ok(())
            })
            .await
    }

    /// Reads the offline metadata snapshot for `(plugin_id, native_id)`, if present.
    pub async fn get_offline_media_metadata(
        &self,
        plugin_id: &str,
        native_id: &str,
    ) -> VesselResult<Option<OfflineMediaMetadata>> {
        let pid = plugin_id.to_owned();
        let nid = native_id.to_owned();
        let row = self
            .actor()
            .execute_read(move |db| {
                db.conn()
                    .query_row(
                        "SELECT payload_json, updated_at FROM offline_media_metadata
                         WHERE plugin_id = ?1 AND native_id = ?2",
                        (&pid, &nid),
                        |r| Ok((r.get::<_, String>(0)?, r.get::<_, String>(1)?)),
                    )
                    .optional()
                    .map_err(map_sql_err)
            })
            .await?;

        let Some((payload_json, updated_at)) = row else {
            return Ok(None);
        };
        let mut parsed: OfflineMediaMetadata = serde_json::from_str(&payload_json)
            .map_err(|err| VesselError::Storage(format!("decode offline metadata: {err}")))?;
        if parsed.updated_at.is_empty() {
            parsed.updated_at = updated_at;
        }
        Ok(Some(parsed))
    }

    /// Deletes the offline metadata snapshot for `(plugin_id, native_id)`.
    pub async fn delete_offline_media_metadata(
        &self,
        plugin_id: &str,
        native_id: &str,
    ) -> VesselResult<()> {
        let pid = plugin_id.to_owned();
        let nid = native_id.to_owned();
        self.actor()
            .execute(move |db| {
                db.conn()
                    .execute(
                        "DELETE FROM offline_media_metadata WHERE plugin_id = ?1 AND native_id = ?2",
                        (&pid, &nid),
                    )
                    .map_err(map_sql_err)?;
                Ok(())
            })
            .await
    }

    /// Lists all stored offline media metadata snapshots.
    pub async fn list_offline_media_metadata(&self) -> VesselResult<Vec<OfflineMediaMetadata>> {
        let rows = self
            .actor()
            .execute_read(|db| {
                let mut stmt = db
                    .conn()
                    .prepare(
                        "SELECT payload_json, updated_at FROM offline_media_metadata ORDER BY updated_at DESC",
                    )
                    .map_err(map_sql_err)?;
                let iter = stmt
                    .query_map([], |r| Ok((r.get::<_, String>(0)?, r.get::<_, String>(1)?)))
                    .map_err(map_sql_err)?;
                let mut out = Vec::new();
                for item in iter {
                    out.push(item.map_err(map_sql_err)?);
                }
                Ok(out)
            })
            .await?;

        let mut out = Vec::with_capacity(rows.len());
        for (payload_json, updated_at) in rows {
            if let Ok(mut parsed) = serde_json::from_str::<OfflineMediaMetadata>(&payload_json) {
                if parsed.updated_at.is_empty() {
                    parsed.updated_at = updated_at;
                }
                out.push(parsed);
            }
        }
        Ok(out)
    }
}

#[cfg(test)]
mod tests {
    use super::{OfflineEpisodeDetail, OfflineEpisodeSkeleton, OfflineMediaMetadata};
    use crate::{SqliteStorage, StorageActor};

    #[tokio::test]
    async fn round_trips_and_deletes_offline_media_metadata() {
        let storage = SqliteStorage::new(
            StorageActor::open_in_memory()
                .await
                .expect("open memory db"),
        );

        let meta = OfflineMediaMetadata {
            plugin_id: "anthology".into(),
            native_id: "show-1".into(),
            media_type: "series".into(),
            is_anime: false,
            title: "Sample Series".into(),
            original_title: Some("Original".into()),
            year: Some(2026),
            synopsis: Some("Base overview".into()),
            genres: vec!["Drama".into()],
            rating: Some(8.5),
            status: Some("Ongoing".into()),
            poster_url: Some("https://example.com/p.jpg".into()),
            backdrop_url: Some("https://example.com/b.jpg".into()),
            local_poster_path: Some("poster.jpg".into()),
            local_backdrop_path: Some("backdrop.jpg".into()),
            meta_dir: "/tmp/offline/anthology__show-1".into(),
            episodes_skeleton: vec![
                OfflineEpisodeSkeleton {
                    stream_id: "ep1".into(),
                    season: 1,
                    episode: 1,
                    absolute_episode: Some(1),
                    title: Some("Pilot".into()),
                },
                OfflineEpisodeSkeleton {
                    stream_id: "ep2".into(),
                    season: 1,
                    episode: 2,
                    absolute_episode: Some(2),
                    title: Some("Second".into()),
                },
            ],
            downloaded_episodes: vec![OfflineEpisodeDetail {
                stream_id: "ep1".into(),
                season: 1,
                episode: 1,
                absolute_episode: Some(1),
                title: Some("Pilot".into()),
                overview: Some("Full ep1 overview".into()),
                air_date: Some("2026-01-01".into()),
                thumbnail_url: Some("https://example.com/e1.jpg".into()),
                local_thumbnail_path: Some("ep_S01E01.jpg".into()),
            }],
            updated_at: String::new(),
        };

        storage
            .upsert_offline_media_metadata(&meta)
            .await
            .expect("upsert");

        let loaded = storage
            .get_offline_media_metadata("anthology", "show-1")
            .await
            .expect("get")
            .expect("exists");
        assert_eq!(loaded.title, "Sample Series");
        assert_eq!(loaded.episodes_skeleton.len(), 2);
        assert_eq!(loaded.downloaded_episodes.len(), 1);
        assert_eq!(
            loaded.downloaded_episodes[0]
                .local_thumbnail_path
                .as_deref(),
            Some("ep_S01E01.jpg")
        );

        let all = storage.list_offline_media_metadata().await.expect("list");
        assert_eq!(all.len(), 1);

        storage
            .delete_offline_media_metadata("anthology", "show-1")
            .await
            .expect("delete");
        assert!(
            storage
                .get_offline_media_metadata("anthology", "show-1")
                .await
                .expect("get after delete")
                .is_none()
        );
    }
}
