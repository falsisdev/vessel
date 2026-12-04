//! Sandboxed Declarative UI DSL (v1) returned by plugins for custom widgets and pages.
//! Ensures zero arbitrary HTML/JS execution and inherits Vessel's active theme tokens natively.

use std::collections::BTreeMap;

use serde::{Deserialize, Serialize};

use crate::{VesselError, VesselResult};

pub const MAX_DSL_DEPTH: usize = 16;
pub const MAX_DSL_NODES: usize = 500;

fn default_schema_version() -> u32 {
    1
}

/// Top-level document returned by plugin `renderModule(moduleId, context)`.
#[derive(Debug, Clone, PartialEq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct UiDslDocument {
    #[serde(default = "default_schema_version")]
    pub schema_version: u32,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub title: Option<String>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub badge: Option<String>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub refresh_secs: Option<u32>,
    pub root: UiDslNode,
}

/// Safe interactive intent triggered when clicking a DSL element.
/// Deliberately forbids arbitrary HTTP URLs or filesystem commands.
#[derive(Debug, Clone, PartialEq, Serialize, Deserialize)]
#[serde(tag = "kind", rename_all = "snake_case")]
pub enum UiDslAction {
    OpenDetails {
        native_id: String,
    },
    PlayStream {
        stream_id: String,
        title: Option<String>,
    },
    OpenSearch {
        query: String,
        #[serde(default)]
        filters: BTreeMap<String, String>,
    },
    NavigateModule {
        module_id: String,
    },
    RunPluginAction {
        action_id: String,
        #[serde(default)]
        payload: serde_json::Value,
    },
    RefreshModule,
    ShowToast {
        message: String,
    },
}

#[derive(Debug, Clone, PartialEq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct UiDslTab {
    pub id: String,
    pub label: String,
    pub content: UiDslNode,
}

#[derive(Debug, Clone, PartialEq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct UiDslSelectOption {
    pub label: String,
    pub value: String,
}

#[derive(Debug, Clone, PartialEq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct UiDslMediaItem {
    pub native_id: String,
    pub title: String,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub subtitle: Option<String>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub poster: Option<String>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub badge: Option<String>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub action: Option<UiDslAction>,
}

#[derive(Debug, Clone, PartialEq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct UiDslTimelineEntry {
    pub time_label: String,
    pub title: String,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub subtitle: Option<String>,
    #[serde(default)]
    pub live: bool,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub action: Option<UiDslAction>,
}

#[derive(Debug, Clone, PartialEq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct UiDslKeyValue {
    pub key: String,
    pub value: String,
}

/// Complete component vocabulary available to plugin UI modules.
#[derive(Debug, Clone, PartialEq, Serialize, Deserialize)]
#[serde(tag = "type", rename_all = "snake_case")]
pub enum UiDslNode {
    // Layout blocks
    Row {
        #[serde(default)]
        gap: Option<u16>,
        #[serde(default)]
        wrap: bool,
        children: Vec<UiDslNode>,
    },
    Column {
        #[serde(default)]
        gap: Option<u16>,
        children: Vec<UiDslNode>,
    },
    Grid {
        #[serde(default = "default_grid_cols")]
        cols: u8,
        #[serde(default)]
        gap: Option<u16>,
        children: Vec<UiDslNode>,
    },
    Card {
        title: Option<String>,
        subtitle: Option<String>,
        accent: Option<String>,
        child: Box<UiDslNode>,
    },
    Tabs {
        active_id: Option<String>,
        tabs: Vec<UiDslTab>,
    },
    Accordion {
        title: String,
        #[serde(default)]
        expanded: bool,
        child: Box<UiDslNode>,
    },
    SplitPane {
        #[serde(default)]
        ratio_percent: Option<u8>,
        left: Box<UiDslNode>,
        right: Box<UiDslNode>,
    },
    ScrollRow {
        children: Vec<UiDslNode>,
    },

    // Media & Time blocks
    MediaCardRow {
        title: Option<String>,
        items: Vec<UiDslMediaItem>,
    },
    HeroBanner {
        title: String,
        subtitle: Option<String>,
        backdrop: Option<String>,
        cta_label: Option<String>,
        action: Option<UiDslAction>,
    },
    EpisodeRow {
        title: String,
        episode_label: Option<String>,
        thumb: Option<String>,
        progress_pct: Option<u8>,
        action: Option<UiDslAction>,
    },
    LiveChannelChip {
        name: String,
        logo: Option<String>,
        program: Option<String>,
        #[serde(default)]
        live: bool,
        action: Option<UiDslAction>,
    },
    Timeline {
        entries: Vec<UiDslTimelineEntry>,
    },
    CalendarGrid {
        heading: Option<String>,
        days: Vec<UiDslTimelineEntry>,
    },
    Countdown {
        label: String,
        target_epoch_ms: i64,
    },

    // Data & Visualization blocks
    StatTile {
        label: String,
        value: String,
        delta: Option<String>,
        tone: Option<String>,
    },
    ProgressBar {
        label: Option<String>,
        percent: u8,
        value_label: Option<String>,
    },
    Sparkline {
        label: Option<String>,
        values: Vec<f32>,
    },
    KeyValueTable {
        rows: Vec<UiDslKeyValue>,
    },
    Badge {
        text: String,
        tone: Option<String>,
    },
    LiveDot {
        label: String,
    },
    MarkdownText {
        content: String,
    },
    PosterThumb {
        url: String,
        alt: Option<String>,
        aspect: Option<String>,
        action: Option<UiDslAction>,
    },

    // Interactive Controls
    Button {
        label: String,
        icon: Option<String>,
        variant: Option<String>,
        action: UiDslAction,
    },
    ButtonGroup {
        buttons: Vec<UiDslNode>,
    },
    SearchBox {
        placeholder: String,
        value: Option<String>,
        action_id: String,
    },
    FilterChips {
        options: Vec<UiDslSelectOption>,
        selected: Option<String>,
        action_id: String,
    },
    Select {
        label: Option<String>,
        options: Vec<UiDslSelectOption>,
        value: Option<String>,
        action_id: String,
    },
    Toggle {
        label: String,
        checked: bool,
        action_id: String,
    },
    Slider {
        label: String,
        min: f32,
        max: f32,
        step: Option<f32>,
        value: f32,
        action_id: String,
    },
}

fn default_grid_cols() -> u8 {
    2
}

fn is_safe_media_image_url(raw: &str) -> bool {
    let trimmed = raw.trim().to_ascii_lowercase();
    trimmed.starts_with("https://") || trimmed.starts_with("http://127.0.0.1:")
}

impl UiDslDocument {
    /// Validates structural bounds (depth <= 16, nodes <= 500) and safe HTTPS/loopback image URLs.
    pub fn validate(&self) -> VesselResult<()> {
        if self.schema_version != 1 {
            return Err(VesselError::InvalidInput(format!(
                "unsupported UI DSL schemaVersion: {}",
                self.schema_version
            )));
        }
        let mut count = 0usize;
        validate_node_recursive(&self.root, 1, &mut count)?;
        Ok(())
    }
}

fn validate_node_recursive(node: &UiDslNode, depth: usize, count: &mut usize) -> VesselResult<()> {
    if depth > MAX_DSL_DEPTH {
        return Err(VesselError::InvalidInput(format!(
            "UI DSL nesting exceeds max depth ({MAX_DSL_DEPTH})"
        )));
    }
    *count += 1;
    if *count > MAX_DSL_NODES {
        return Err(VesselError::InvalidInput(format!(
            "UI DSL node count exceeds limit ({MAX_DSL_NODES})"
        )));
    }
    match node {
        UiDslNode::Row { children, .. }
        | UiDslNode::Column { children, .. }
        | UiDslNode::Grid { children, .. }
        | UiDslNode::ScrollRow { children } => {
            for child in children {
                validate_node_recursive(child, depth + 1, count)?;
            }
        }
        UiDslNode::ButtonGroup { buttons } => {
            for btn in buttons {
                validate_node_recursive(btn, depth + 1, count)?;
            }
        }
        UiDslNode::Card { child, .. } | UiDslNode::Accordion { child, .. } => {
            validate_node_recursive(child, depth + 1, count)?;
        }
        UiDslNode::Tabs { tabs, .. } => {
            for tab in tabs {
                validate_node_recursive(&tab.content, depth + 1, count)?;
            }
        }
        UiDslNode::SplitPane { left, right, .. } => {
            validate_node_recursive(left, depth + 1, count)?;
            validate_node_recursive(right, depth + 1, count)?;
        }
        UiDslNode::MediaCardRow { items, .. } => {
            for item in items {
                if let Some(p) = &item.poster
                    && !is_safe_media_image_url(p)
                {
                    return Err(VesselError::InvalidInput(format!(
                        "unsafe poster URL in UI DSL: {p}"
                    )));
                }
            }
        }
        UiDslNode::HeroBanner {
            backdrop: Some(url),
            ..
        }
        | UiDslNode::EpisodeRow {
            thumb: Some(url), ..
        }
        | UiDslNode::LiveChannelChip {
            logo: Some(url), ..
        } => {
            if !is_safe_media_image_url(url) {
                return Err(VesselError::InvalidInput(format!(
                    "unsafe media URL in UI DSL: {url}"
                )));
            }
        }
        UiDslNode::PosterThumb { url, .. } if !is_safe_media_image_url(url) => {
            return Err(VesselError::InvalidInput(format!(
                "unsafe poster URL in UI DSL: {url}"
            )));
        }
        _ => {}
    }
    Ok(())
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn validates_rich_declarative_document() {
        let doc = UiDslDocument {
            schema_version: 1,
            title: Some("Anime Calendar".into()),
            badge: Some("LIVE".into()),
            refresh_secs: Some(60),
            root: UiDslNode::Column {
                gap: Some(12),
                children: vec![
                    UiDslNode::StatTile {
                        label: "Today".into(),
                        value: "8 Episodes".into(),
                        delta: Some("+2".into()),
                        tone: Some("accent".into()),
                    },
                    UiDslNode::Button {
                        label: "Open".into(),
                        icon: Some("play".into()),
                        variant: Some("primary".into()),
                        action: UiDslAction::OpenDetails {
                            native_id: "ani-1".into(),
                        },
                    },
                ],
            },
        };
        assert!(doc.validate().is_ok());
    }

    #[test]
    fn rejects_unsafe_image_urls_and_excessive_depth() {
        let unsafe_doc = UiDslDocument {
            schema_version: 1,
            title: None,
            badge: None,
            refresh_secs: None,
            root: UiDslNode::PosterThumb {
                url: "javascript:alert(1)".into(),
                alt: None,
                aspect: None,
                action: None,
            },
        };
        assert!(unsafe_doc.validate().is_err());

        let mut deep = UiDslNode::LiveDot {
            label: "leaf".into(),
        };
        for _ in 0..=MAX_DSL_DEPTH {
            deep = UiDslNode::Column {
                gap: None,
                children: vec![deep],
            };
        }
        let deep_doc = UiDslDocument {
            schema_version: 1,
            title: None,
            badge: None,
            refresh_secs: None,
            root: deep,
        };
        assert!(deep_doc.validate().is_err());
    }
}
