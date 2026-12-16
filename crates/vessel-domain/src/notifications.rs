//! Cross-platform new-episode subscription and notification models.

use serde::{Deserialize, Serialize};

/// Persisted subscription tracking a series for newly aired/published episodes.
#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
#[serde(default, rename_all = "camelCase")]
pub struct EpisodeSubscription {
    pub plugin_id: String,
    pub native_id: String,
    pub title: String,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub poster_url: Option<String>,
    pub known_episode_count: u32,
    pub last_season: u32,
    pub last_episode: u32,
    pub last_checked_epoch_ms: i64,
    pub enabled: bool,
}

impl Default for EpisodeSubscription {
    fn default() -> Self {
        Self {
            plugin_id: String::new(),
            native_id: String::new(),
            title: String::new(),
            poster_url: None,
            known_episode_count: 0,
            last_season: 0,
            last_episode: 0,
            last_checked_epoch_ms: 0,
            enabled: true,
        }
    }
}

impl EpisodeSubscription {
    /// Canonical composite key (`pluginId::nativeId`).
    pub fn key(&self) -> String {
        format!("{}::{}", self.plugin_id, self.native_id)
    }
}

/// Newly detected episode alert emitted when `check_new_episodes` discovers more episodes.
#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct NewEpisodeAlert {
    pub plugin_id: String,
    pub native_id: String,
    pub title: String,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub poster_url: Option<String>,
    pub previous_episode_count: u32,
    pub current_episode_count: u32,
    pub new_episode_count: u32,
    pub latest_season: u32,
    pub latest_episode: u32,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub latest_episode_title: Option<String>,
    pub detected_at_epoch_ms: i64,
}
