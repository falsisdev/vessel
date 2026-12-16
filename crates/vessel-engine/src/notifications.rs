//! Cross-platform new-episode subscription management and update checker.

use std::time::{SystemTime, UNIX_EPOCH};

use vessel_domain::{EpisodeSubscription, NewEpisodeAlert, PluginId, VesselResult};

use crate::VesselEngine;

const EPISODE_SUBSCRIPTIONS_KEY: &str = "episode_subscriptions_v1";

fn now_epoch_ms() -> i64 {
    SystemTime::now()
        .duration_since(UNIX_EPOCH)
        .map(|d| d.as_millis() as i64)
        .unwrap_or(0)
}

impl VesselEngine {
    /// Lists all persisted new-episode subscriptions.
    pub async fn list_episode_subscriptions(&self) -> VesselResult<Vec<EpisodeSubscription>> {
        Ok(self
            .storage
            .get_json_setting::<Vec<EpisodeSubscription>>(EPISODE_SUBSCRIPTIONS_KEY)
            .await?
            .unwrap_or_default())
    }

    /// Returns whether `(plugin_id, native_id)` is currently subscribed for new episode alerts.
    pub async fn is_subscribed_new_episodes(
        &self,
        plugin_id: &str,
        native_id: &str,
    ) -> VesselResult<bool> {
        let list = self.list_episode_subscriptions().await?;
        Ok(list
            .iter()
            .any(|s| s.enabled && s.plugin_id == plugin_id && s.native_id == native_id))
    }

    /// Toggles new-episode notifications for `sub`. Returns `true` if now subscribed, `false` if removed.
    pub async fn toggle_episode_subscription(
        &self,
        mut sub: EpisodeSubscription,
    ) -> VesselResult<bool> {
        let mut list = self.list_episode_subscriptions().await?;
        let key = sub.key();
        if let Some(idx) = list.iter().position(|s| s.key() == key) {
            list.remove(idx);
            self.storage
                .set_json_setting(EPISODE_SUBSCRIPTIONS_KEY, &list)
                .await?;
            return Ok(false);
        }
        sub.enabled = true;
        if sub.last_checked_epoch_ms == 0 {
            sub.last_checked_epoch_ms = now_epoch_ms();
        }
        list.push(sub);
        self.storage
            .set_json_setting(EPISODE_SUBSCRIPTIONS_KEY, &list)
            .await?;
        Ok(true)
    }

    /// Checks all subscribed series for newly published episodes and updates stored episode counts.
    pub async fn check_new_episodes(&self) -> VesselResult<Vec<NewEpisodeAlert>> {
        let mut list = self.list_episode_subscriptions().await?;
        if list.is_empty() {
            return Ok(Vec::new());
        }

        let now = now_epoch_ms();
        let mut alerts = Vec::new();
        let mut changed = false;

        for sub in &mut list {
            if !sub.enabled || sub.plugin_id.is_empty() || sub.native_id.is_empty() {
                continue;
            }
            let Ok(pid) = PluginId::new(&sub.plugin_id) else {
                continue;
            };
            {
                let mut cache = self.details_cache.lock().await;
                cache.remove(&(pid.clone(), sub.native_id.clone()));
            }
            let Ok(detail) = self.details(&pid, &sub.native_id).await else {
                continue;
            };
            let current_count = detail.episodes.len() as u32;
            let latest_ep = detail
                .episodes
                .iter()
                .max_by_key(|ep| (ep.season, ep.episode));
            let latest_season = latest_ep.map(|e| e.season).unwrap_or(sub.last_season);
            let latest_episode = latest_ep.map(|e| e.episode).unwrap_or(sub.last_episode);
            let latest_title = latest_ep.and_then(|e| e.title.clone());

            let has_more_episodes = sub.known_episode_count > 0
                && (current_count > sub.known_episode_count
                    || (latest_season, latest_episode) > (sub.last_season, sub.last_episode));

            if has_more_episodes {
                let diff = current_count
                    .saturating_sub(sub.known_episode_count)
                    .max(1);
                alerts.push(NewEpisodeAlert {
                    plugin_id: sub.plugin_id.clone(),
                    native_id: sub.native_id.clone(),
                    title: if detail.title.is_empty() {
                        sub.title.clone()
                    } else {
                        detail.title.clone()
                    },
                    poster_url: detail.poster.clone().or_else(|| sub.poster_url.clone()),
                    previous_episode_count: sub.known_episode_count,
                    current_episode_count: current_count,
                    new_episode_count: diff,
                    latest_season,
                    latest_episode,
                    latest_episode_title: latest_title,
                    detected_at_epoch_ms: now,
                });
            }

            if current_count != sub.known_episode_count
                || latest_season != sub.last_season
                || latest_episode != sub.last_episode
                || now != sub.last_checked_epoch_ms
            {
                sub.known_episode_count = current_count;
                sub.last_season = latest_season;
                sub.last_episode = latest_episode;
                sub.last_checked_epoch_ms = now;
                changed = true;
            }
        }

        if changed {
            let _ = self
                .storage
                .set_json_setting(EPISODE_SUBSCRIPTIONS_KEY, &list)
                .await;
        }

        Ok(alerts)
    }
}
