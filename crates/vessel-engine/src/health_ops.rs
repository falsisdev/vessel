//! Lightweight per-plugin runtime health & latency telemetry.
//!
//! Tracks the most recent call latency and status (`ok`, `timeout`, `error`) per plugin ID
//! so Extensions views can surface slow or failing plugins at a glance.

use std::collections::HashMap;
use std::sync::{Arc, RwLock};
use std::time::Duration;

use vessel_domain::VesselError;

use crate::VesselEngine;

/// Snapshot of the latest observed plugin invocation outcome.
#[derive(Debug, Clone, PartialEq, Eq)]
pub struct PluginHealthSnapshot {
    pub last_latency_ms: u64,
    pub last_status: String,
    pub last_error: Option<String>,
}

pub(crate) type PluginHealthMap = Arc<RwLock<HashMap<String, PluginHealthSnapshot>>>;

/// Records an invocation outcome into `health_map`.
pub(crate) fn record_health(
    health_map: &PluginHealthMap,
    plugin_id: &str,
    elapsed: Duration,
    result: Result<(), &VesselError>,
) {
    let latency_ms = elapsed.as_millis().min(u64::MAX as u128) as u64;
    let (status, error) = match result {
        Ok(()) => ("ok".to_owned(), None),
        Err(err) => {
            let msg = err.to_string();
            let is_timeout = matches!(err, VesselError::Timeout)
                || msg.to_ascii_lowercase().contains("timeout")
                || msg.to_ascii_lowercase().contains("timed out");
            (
                if is_timeout {
                    "timeout".to_owned()
                } else {
                    "error".to_owned()
                },
                Some(msg.chars().take(180).collect()),
            )
        }
    };
    if let Ok(mut guard) = health_map.write() {
        guard.insert(
            plugin_id.to_owned(),
            PluginHealthSnapshot {
                last_latency_ms: latency_ms,
                last_status: status,
                last_error: error,
            },
        );
    }
}

impl VesselEngine {
    /// Returns the most recent runtime health snapshot for `plugin_id`, if any.
    pub fn plugin_health(&self, plugin_id: &str) -> Option<PluginHealthSnapshot> {
        self.plugin_health
            .read()
            .ok()
            .and_then(|guard| guard.get(plugin_id).cloned())
    }
}
