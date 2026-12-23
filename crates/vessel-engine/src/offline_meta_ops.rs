//! Offline media metadata snapshots, local artwork caching, and cleanup lifecycle.

use std::path::{Path, PathBuf};
use std::time::Duration;

use vessel_domain::{Episode, MediaDetail, MediaType, PluginId, VesselResult};
use vessel_storage::{OfflineEpisodeDetail, OfflineEpisodeSkeleton, OfflineMediaMetadata};

use crate::VesselEngine;

const MAX_ARTWORK_BYTES: usize = 8 * 1024 * 1024;
const ARTWORK_TIMEOUT_SECS: u64 = 12;

fn sanitize_path_segment(raw: &str) -> String {
    let mut out = String::with_capacity(raw.len());
    for ch in raw.chars() {
        if ch.is_ascii_alphanumeric() || ch == '-' || ch == '_' || ch == '.' {
            out.push(ch);
        } else {
            out.push('_');
        }
    }
    if out.is_empty() {
        "item".to_owned()
    } else if out.len() > 80 {
        out[..80].to_owned()
    } else {
        out
    }
}

fn image_ext_from_url_or_type(url: &str, content_type: Option<&str>) -> &'static str {
    if let Some(ct) = content_type {
        let lower = ct.to_ascii_lowercase();
        if lower.contains("png") {
            return "png";
        }
        if lower.contains("webp") {
            return "webp";
        }
        if lower.contains("avif") {
            return "avif";
        }
        if lower.contains("jpeg") || lower.contains("jpg") {
            return "jpg";
        }
    }
    let clean = url
        .split(['?', '#'])
        .next()
        .unwrap_or(url)
        .to_ascii_lowercase();
    if clean.ends_with(".png") {
        "png"
    } else if clean.ends_with(".webp") {
        "webp"
    } else if clean.ends_with(".avif") {
        "avif"
    } else {
        "jpg"
    }
}

async fn download_artwork_best_effort(
    client: &reqwest::Client,
    url: &str,
    dest_dir: &Path,
    stem: &str,
) -> Option<String> {
    let trimmed = url.trim();
    if !trimmed.starts_with("http://") && !trimmed.starts_with("https://") {
        return None;
    }
    if tokio::fs::create_dir_all(dest_dir).await.is_err() {
        return None;
    }
    let resp = client.get(trimmed).send().await.ok()?;
    if !resp.status().is_success() {
        return None;
    }
    let ct = resp
        .headers()
        .get(reqwest::header::CONTENT_TYPE)
        .and_then(|v| v.to_str().ok())
        .map(ToOwned::to_owned);
    if let Some(len) = resp.content_length()
        && len > MAX_ARTWORK_BYTES as u64
    {
        return None;
    }
    let bytes = resp.bytes().await.ok()?;
    if bytes.is_empty() || bytes.len() > MAX_ARTWORK_BYTES {
        return None;
    }
    let ext = image_ext_from_url_or_type(trimmed, ct.as_deref());
    let file_name = format!("{stem}.{ext}");
    let full_path = dest_dir.join(&file_name);
    tokio::fs::write(&full_path, &bytes).await.ok()?;
    Some(file_name)
}

fn media_type_str(mt: MediaType) -> &'static str {
    match mt {
        MediaType::Movie => "movie",
        MediaType::Series => "series",
        MediaType::Live => "live",
    }
}

fn parse_media_type(raw: &str) -> MediaType {
    match raw {
        "movie" => MediaType::Movie,
        "live" => MediaType::Live,
        _ => MediaType::Series,
    }
}

impl VesselEngine {
    fn offline_meta_dir(&self, plugin_id: &str, native_id: &str) -> PathBuf {
        self.downloader
            .downloads_root()
            .join(".offline_meta")
            .join(format!(
                "{}__{}",
                sanitize_path_segment(plugin_id),
                sanitize_path_segment(native_id)
            ))
    }

    /// Best-effort capture of base media metadata, episode skeletons, full metadata for the
    /// downloaded episode, and local artwork files under `<downloads_root>/.offline_meta/`.
    pub async fn cache_offline_media_metadata(
        &self,
        plugin_id: &str,
        native_id: &str,
        season: Option<u32>,
        episode: Option<u32>,
        fallback_title: &str,
    ) {
        let save_enabled = self
            .storage
            .get_ui_preferences()
            .await
            .map(|p| p.playback.save_offline_metadata)
            .unwrap_or(true);
        if !save_enabled {
            return;
        }

        let pid_parsed = PluginId::new(plugin_id).ok();
        let detail_opt: Option<MediaDetail> = match &pid_parsed {
            Some(pid) => {
                let cached = {
                    let guard = self.details_cache.lock().await;
                    guard
                        .get(&(pid.clone(), native_id.to_owned()))
                        .map(|(_, d)| d.clone())
                };
                if cached.is_some() {
                    cached
                } else {
                    self.details(pid, native_id).await.ok()
                }
            }
            None => None,
        };

        let existing = self
            .storage
            .get_offline_media_metadata(plugin_id, native_id)
            .await
            .ok()
            .flatten();

        let meta_dir = existing
            .as_ref()
            .map(|e| PathBuf::from(&e.meta_dir))
            .unwrap_or_else(|| self.offline_meta_dir(plugin_id, native_id));

        let http_client = reqwest::Client::builder()
            .timeout(Duration::from_secs(ARTWORK_TIMEOUT_SECS))
            .build()
            .ok();

        let (
            media_type,
            is_anime,
            title,
            original_title,
            year,
            synopsis,
            genres,
            rating,
            status,
            poster_url,
            backdrop_url,
            episodes_skeleton,
            target_ep,
        ) = if let Some(d) = &detail_opt {
            let skeleton = d
                .episodes
                .iter()
                .map(|ep| OfflineEpisodeSkeleton {
                    stream_id: ep.stream_id.clone(),
                    season: ep.season,
                    episode: ep.episode,
                    absolute_episode: ep.absolute_episode,
                    title: ep.title.clone(),
                })
                .collect::<Vec<_>>();
            let matched = match (season, episode) {
                (Some(s), Some(e)) => d
                    .episodes
                    .iter()
                    .find(|ep| ep.season == s && ep.episode == e)
                    .cloned(),
                _ => None,
            };
            (
                media_type_str(d.media_type).to_owned(),
                d.is_anime,
                if d.title.trim().is_empty() {
                    fallback_title.to_owned()
                } else {
                    d.title.clone()
                },
                d.original_title.clone(),
                d.year,
                d.synopsis.clone(),
                d.genres.clone(),
                d.rating,
                d.status.clone(),
                d.poster.clone(),
                d.backdrop.clone(),
                skeleton,
                matched,
            )
        } else if let Some(prev) = &existing {
            (
                prev.media_type.clone(),
                prev.is_anime,
                prev.title.clone(),
                prev.original_title.clone(),
                prev.year,
                prev.synopsis.clone(),
                prev.genres.clone(),
                prev.rating,
                prev.status.clone(),
                prev.poster_url.clone(),
                prev.backdrop_url.clone(),
                prev.episodes_skeleton.clone(),
                None,
            )
        } else {
            (
                if season.is_some() || episode.is_some() {
                    "series".to_owned()
                } else {
                    "movie".to_owned()
                },
                false,
                fallback_title.to_owned(),
                None,
                None,
                None,
                Vec::new(),
                None,
                None,
                None,
                None,
                Vec::new(),
                None,
            )
        };

        // Keep existing local artwork if file is still on disk.
        let mut local_poster_path = existing.as_ref().and_then(|e| {
            let p = e.local_poster_path.as_deref()?;
            meta_dir.join(p).is_file().then(|| p.to_owned())
        });
        let mut local_backdrop_path = existing.as_ref().and_then(|e| {
            let p = e.local_backdrop_path.as_deref()?;
            meta_dir.join(p).is_file().then(|| p.to_owned())
        });

        if let Some(client) = &http_client {
            if local_poster_path.is_none()
                && let Some(url) = poster_url.as_deref()
            {
                local_poster_path =
                    download_artwork_best_effort(client, url, &meta_dir, "poster").await;
            }
            if local_backdrop_path.is_none()
                && let Some(url) = backdrop_url.as_deref()
            {
                local_backdrop_path =
                    download_artwork_best_effort(client, url, &meta_dir, "backdrop").await;
            }
        }

        let mut downloaded_episodes = existing.map(|e| e.downloaded_episodes).unwrap_or_default();

        if let Some(ep) = target_ep {
            let existing_idx = downloaded_episodes
                .iter()
                .position(|x| x.season == ep.season && x.episode == ep.episode);
            let mut local_thumb = existing_idx.and_then(|idx| {
                let p = downloaded_episodes[idx].local_thumbnail_path.as_deref()?;
                meta_dir.join(p).is_file().then(|| p.to_owned())
            });
            if local_thumb.is_none()
                && let (Some(client), Some(url)) = (&http_client, ep.thumbnail.as_deref())
            {
                let stem = format!("ep_S{:02}E{:02}", ep.season, ep.episode);
                local_thumb = download_artwork_best_effort(client, url, &meta_dir, &stem).await;
            }

            let entry = OfflineEpisodeDetail {
                stream_id: ep.stream_id,
                season: ep.season,
                episode: ep.episode,
                absolute_episode: ep.absolute_episode,
                title: ep.title,
                overview: ep.overview,
                air_date: ep.air_date,
                thumbnail_url: ep.thumbnail,
                local_thumbnail_path: local_thumb,
            };
            if let Some(idx) = existing_idx {
                downloaded_episodes[idx] = entry;
            } else {
                downloaded_episodes.push(entry);
            }
        }

        let snapshot = OfflineMediaMetadata {
            plugin_id: plugin_id.to_owned(),
            native_id: native_id.to_owned(),
            media_type,
            is_anime,
            title,
            original_title,
            year,
            synopsis,
            genres,
            rating,
            status,
            poster_url,
            backdrop_url,
            local_poster_path,
            local_backdrop_path,
            meta_dir: meta_dir.to_string_lossy().into_owned(),
            episodes_skeleton,
            downloaded_episodes,
            updated_at: String::new(),
        };

        let _ = self.storage.upsert_offline_media_metadata(&snapshot).await;
    }

    /// Removes episode-level metadata (or the entire snapshot and `.offline_meta` directory when
    /// the last download for `(plugin_id, native_id)` is removed).
    pub async fn cleanup_offline_metadata_after_delete(
        &self,
        plugin_id: &str,
        native_id: &str,
        season: Option<u32>,
        episode: Option<u32>,
    ) {
        let remaining = self
            .downloader
            .list()
            .await
            .unwrap_or_default()
            .into_iter()
            .filter(|d| d.plugin_id == plugin_id && d.native_id == native_id)
            .collect::<Vec<_>>();

        let Some(mut meta) = self
            .storage
            .get_offline_media_metadata(plugin_id, native_id)
            .await
            .ok()
            .flatten()
        else {
            return;
        };

        let meta_dir = PathBuf::from(&meta.meta_dir);

        if remaining.is_empty() {
            let _ = self
                .storage
                .delete_offline_media_metadata(plugin_id, native_id)
                .await;
            if tokio::fs::metadata(&meta_dir).await.is_ok() {
                let _ = tokio::fs::remove_dir_all(&meta_dir).await;
            }
            return;
        }

        if let (Some(s), Some(e)) = (season, episode) {
            let still_has_ep = remaining
                .iter()
                .any(|d| d.season == Some(s) && d.episode == Some(e));
            if !still_has_ep
                && let Some(pos) = meta
                    .downloaded_episodes
                    .iter()
                    .position(|x| x.season == s && x.episode == e)
            {
                let removed = meta.downloaded_episodes.remove(pos);
                if let Some(rel) = removed.local_thumbnail_path {
                    let _ = tokio::fs::remove_file(meta_dir.join(rel)).await;
                }
                let _ = self.storage.upsert_offline_media_metadata(&meta).await;
            }
        }
    }

    /// Reconstructs a `MediaDetail` from offline metadata storage, serving local artwork via
    /// the loopback HTTP proxy so both Android and Desktop can render images fully offline.
    pub async fn get_offline_media_detail(
        &self,
        plugin_id: &str,
        native_id: &str,
    ) -> VesselResult<Option<MediaDetail>> {
        let Some(meta) = self
            .storage
            .get_offline_media_metadata(plugin_id, native_id)
            .await?
        else {
            return Ok(None);
        };

        let meta_dir = PathBuf::from(&meta.meta_dir);
        let base_url = if meta_dir.is_dir() {
            self.proxy.register_local_dir(&meta_dir).ok()
        } else {
            None
        };

        let resolve_art = |local_rel: &Option<String>, remote: &Option<String>| -> Option<String> {
            if let (Some(base), Some(rel)) = (&base_url, local_rel.as_deref())
                && meta_dir.join(rel).is_file()
            {
                return Some(format!("{base}/{rel}"));
            }
            remote.clone()
        };

        let poster = resolve_art(&meta.local_poster_path, &meta.poster_url);
        let backdrop = resolve_art(&meta.local_backdrop_path, &meta.backdrop_url);

        let mut episodes: Vec<Episode> = Vec::with_capacity(
            meta.episodes_skeleton
                .len()
                .max(meta.downloaded_episodes.len()),
        );

        for sk in &meta.episodes_skeleton {
            if let Some(full) = meta
                .downloaded_episodes
                .iter()
                .find(|d| d.season == sk.season && d.episode == sk.episode)
            {
                episodes.push(Episode {
                    stream_id: full.stream_id.clone(),
                    season: full.season,
                    episode: full.episode,
                    absolute_episode: full.absolute_episode,
                    title: full.title.clone().or_else(|| sk.title.clone()),
                    overview: full.overview.clone(),
                    thumbnail: resolve_art(&full.local_thumbnail_path, &full.thumbnail_url),
                    air_date: full.air_date.clone(),
                    tags: Vec::new(),
                });
            } else {
                episodes.push(Episode {
                    stream_id: sk.stream_id.clone(),
                    season: sk.season,
                    episode: sk.episode,
                    absolute_episode: sk.absolute_episode,
                    title: sk.title.clone(),
                    overview: None,
                    thumbnail: None,
                    air_date: None,
                    tags: Vec::new(),
                });
            }
        }

        // Ensure any downloaded episode not present in the skeleton is still surfaced.
        for full in &meta.downloaded_episodes {
            if !episodes
                .iter()
                .any(|e| e.season == full.season && e.episode == full.episode)
            {
                episodes.push(Episode {
                    stream_id: full.stream_id.clone(),
                    season: full.season,
                    episode: full.episode,
                    absolute_episode: full.absolute_episode,
                    title: full.title.clone(),
                    overview: full.overview.clone(),
                    thumbnail: resolve_art(&full.local_thumbnail_path, &full.thumbnail_url),
                    air_date: full.air_date.clone(),
                    tags: Vec::new(),
                });
            }
        }

        Ok(Some(MediaDetail {
            native_id: meta.native_id,
            plugin_id: PluginId::new(&meta.plugin_id).ok(),
            media_type: parse_media_type(&meta.media_type),
            is_anime: meta.is_anime,
            title: meta.title,
            original_title: meta.original_title,
            year: meta.year,
            synopsis: meta.synopsis,
            poster,
            backdrop,
            logo: None,
            trailer_url: None,
            genres: meta.genres,
            rating: meta.rating,
            status: meta.status,
            episodes,
            seasons: None,
            relations: Vec::new(),
            external_ids: Default::default(),
            content_rating: Default::default(),
        }))
    }
}
