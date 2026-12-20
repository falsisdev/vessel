//! Cross-platform new-episode subscription management and update checker.

use std::sync::atomic::{AtomicU64, Ordering};
use std::time::{SystemTime, UNIX_EPOCH};

use serde::{Deserialize, Serialize};
use vessel_domain::{EpisodeSubscription, NewEpisodeAlert, PluginId, VesselResult};

use crate::VesselEngine;

const EPISODE_SUBSCRIPTIONS_KEY: &str = "episode_subscriptions_v1";
const APP_NOTIFICATIONS_KEY: &str = "app_notifications_v1";
const MAX_STORED_NOTIFICATIONS: usize = 200;

static NOTIF_SEQ: AtomicU64 = AtomicU64::new(1);

/// Persistent notification entry stored in the in-app Notification Center.
#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct AppNotification {
    pub id: String,
    /// `"download_completed" | "download_failed" | "new_episode" | "plugin_update" | "app_update" | "system"`
    pub kind: String,
    pub title: String,
    pub body: String,
    #[serde(default)]
    pub read: bool,
    pub created_at_epoch_ms: i64,
    #[serde(default, skip_serializing_if = "Option::is_none")]
    pub plugin_id: Option<String>,
    #[serde(default, skip_serializing_if = "Option::is_none")]
    pub native_id: Option<String>,
    #[serde(default, skip_serializing_if = "Option::is_none")]
    pub download_id: Option<String>,
    #[serde(default, skip_serializing_if = "Option::is_none")]
    pub poster_url: Option<String>,
}

/// Input payload for appending a new notification entry.
#[derive(Debug, Clone, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct NewAppNotification {
    pub kind: String,
    pub title: String,
    pub body: String,
    #[serde(default)]
    pub plugin_id: Option<String>,
    #[serde(default)]
    pub native_id: Option<String>,
    #[serde(default)]
    pub download_id: Option<String>,
    #[serde(default)]
    pub poster_url: Option<String>,
}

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
        let enabled = self
            .storage
            .get_ui_preferences()
            .await
            .map(|p| p.playback.new_episode_notifications_enabled)
            .unwrap_or(true);
        if !enabled {
            return Ok(Vec::new());
        }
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
                let diff = current_count.saturating_sub(sub.known_episode_count).max(1);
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

        if !alerts.is_empty() {
            for alert in &alerts {
                let body = format!(
                    "{} · S{:02}E{:02} (+{})",
                    alert.title, alert.latest_season, alert.latest_episode, alert.new_episode_count
                );
                let _ = self
                    .push_notification(NewAppNotification {
                        kind: "new_episode".into(),
                        title: alert.title.clone(),
                        body,
                        plugin_id: Some(alert.plugin_id.clone()),
                        native_id: Some(alert.native_id.clone()),
                        download_id: None,
                        poster_url: alert.poster_url.clone(),
                    })
                    .await;
            }
        }

        Ok(alerts)
    }

    /// Lists persisted notification history ordered newest-first (capped at 200 items).
    pub async fn list_notifications(&self) -> VesselResult<Vec<AppNotification>> {
        let mut items = self
            .storage
            .get_json_setting::<Vec<AppNotification>>(APP_NOTIFICATIONS_KEY)
            .await?
            .unwrap_or_default();
        items.sort_by_key(|a| std::cmp::Reverse(a.created_at_epoch_ms));
        Ok(items)
    }

    /// Appends a notification to the persistent history and prunes oldest entries above 200.
    pub async fn push_notification(
        &self,
        input: NewAppNotification,
    ) -> VesselResult<AppNotification> {
        let mut items = self.list_notifications().await?;
        let now = now_epoch_ms();
        let seq = NOTIF_SEQ.fetch_add(1, Ordering::Relaxed);
        let entry = AppNotification {
            id: format!("ntf-{now}-{seq}"),
            kind: input.kind,
            title: input.title,
            body: input.body,
            read: false,
            created_at_epoch_ms: now,
            plugin_id: input.plugin_id,
            native_id: input.native_id,
            download_id: input.download_id,
            poster_url: input.poster_url,
        };
        items.insert(0, entry.clone());
        if items.len() > MAX_STORED_NOTIFICATIONS {
            items.truncate(MAX_STORED_NOTIFICATIONS);
        }
        self.storage
            .set_json_setting(APP_NOTIFICATIONS_KEY, &items)
            .await?;
        Ok(entry)
    }

    /// Sets the read state of one notification by ID.
    pub async fn set_notification_read(&self, id: &str, read: bool) -> VesselResult<bool> {
        let mut items = self.list_notifications().await?;
        let mut updated = false;
        for item in &mut items {
            if item.id == id {
                item.read = read;
                updated = true;
                break;
            }
        }
        if updated {
            self.storage
                .set_json_setting(APP_NOTIFICATIONS_KEY, &items)
                .await?;
        }
        Ok(updated)
    }

    /// Marks every stored notification as read.
    pub async fn mark_all_notifications_read(&self) -> VesselResult<usize> {
        let mut items = self.list_notifications().await?;
        let mut count = 0usize;
        for item in &mut items {
            if !item.read {
                item.read = true;
                count += 1;
            }
        }
        if count > 0 {
            self.storage
                .set_json_setting(APP_NOTIFICATIONS_KEY, &items)
                .await?;
        }
        Ok(count)
    }

    /// Deletes a single notification by ID.
    pub async fn delete_notification(&self, id: &str) -> VesselResult<bool> {
        let mut items = self.list_notifications().await?;
        let before = items.len();
        items.retain(|item| item.id != id);
        let removed = items.len() != before;
        if removed {
            self.storage
                .set_json_setting(APP_NOTIFICATIONS_KEY, &items)
                .await?;
        }
        Ok(removed)
    }

    /// Clears the entire notification history.
    pub async fn clear_notifications(&self) -> VesselResult<()> {
        self.storage
            .set_json_setting::<Vec<AppNotification>>(APP_NOTIFICATIONS_KEY, &Vec::new())
            .await
    }
}
