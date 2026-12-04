//! Vessel Studio data models: workspace profiles, 12-column Bento blueprints,
//! desktop browser tabs / split view, appearance tokens, widget catalog, and automation rules.

use serde::{Deserialize, Serialize};

use crate::ui::{NavLayout, NavPosition, ThemeSpec};
use crate::{VesselError, VesselResult};

fn deserialize_or_default<'de, D, T>(deserializer: D) -> Result<T, D::Error>
where
    D: serde::Deserializer<'de>,
    T: Default + serde::Deserialize<'de>,
{
    let val = serde_json::Value::deserialize(deserializer)?;
    Ok(T::deserialize(val).unwrap_or_default())
}

fn default_true() -> bool {
    true
}

fn default_border_radius() -> u8 {
    12
}

fn default_surface_opacity() -> u8 {
    100
}

fn default_ui_scale() -> u8 {
    100
}

fn default_font_family() -> String {
    "system".into()
}

fn default_col_span() -> u8 {
    12
}

fn default_row_span() -> u8 {
    1
}

fn default_height_mode() -> String {
    "standard".into()
}

fn default_schema_version() -> u32 {
    1
}

/// Fine-grained visual appearance tokens attached to each workspace profile.
#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
#[serde(default, rename_all = "camelCase")]
pub struct AppearanceTokens {
    pub border_radius_px: u8,
    pub surface_opacity_pct: u8,
    /// Performance-sensitive effect: disabled by default (opt-in).
    pub glass_blur_enabled: bool,
    pub glass_blur_px: u8,
    /// Performance-sensitive effect: disabled by default (opt-in).
    pub adaptive_accent_enabled: bool,
    pub font_family: String,
    pub ui_scale_pct: u8,
}

impl Default for AppearanceTokens {
    fn default() -> Self {
        Self {
            border_radius_px: default_border_radius(),
            surface_opacity_pct: default_surface_opacity(),
            glass_blur_enabled: false,
            glass_blur_px: 12,
            adaptive_accent_enabled: false,
            font_family: default_font_family(),
            ui_scale_pct: default_ui_scale(),
        }
    }
}

/// Kind of navigation bar or toolbar item (never allows arbitrary external HTTP URLs).
#[derive(Debug, Clone, Copy, PartialEq, Eq, Hash, Serialize, Deserialize)]
#[serde(rename_all = "snake_case")]
pub enum NavItemKind {
    CoreTab,
    SystemAction,
    Divider,
    FixedSpace,
    FlexibleSpace,
    SectionLabel,
    PluginPage,
    PluginPopover,
    PluginCategoryPin,
    PluginLiveChannel,
}

/// Navigation bar region where the item lives.
#[derive(Debug, Clone, Copy, Default, PartialEq, Eq, Hash, Serialize, Deserialize)]
#[serde(rename_all = "snake_case")]
pub enum NavItemSection {
    #[default]
    Main,
    System,
}

/// Configurable entry inside the modular navigation bar / toolbar.
#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct NavItemEntry {
    pub id: String,
    pub kind: NavItemKind,
    #[serde(default)]
    pub section: NavItemSection,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub label: Option<String>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub icon_name: Option<String>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub accent_override: Option<String>,
    /// Safe internal target (`route://...` or `plugin://<id>/...`); never external URLs.
    #[serde(skip_serializing_if = "Option::is_none")]
    pub target: Option<String>,
    #[serde(default = "default_true")]
    pub visible: bool,
}

/// Configurable Material 3 top bar layout, scroll behavior, and pinned sections/actions (primarily mobile/tablet).
#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
#[serde(default, rename_all = "camelCase")]
pub struct TopBarConfig {
    pub enabled: bool,
    /// `"enter_always" | "pinned" | "hidden"`
    pub scroll_behavior: String,
    /// Pinned quick actions (`"search" | "downloads" | "extensions" | "feeds" | "studio" | "refresh"`).
    pub actions: Vec<String>,
    /// Core tabs moved into the Top Bar (`"home" | "search" | "library" | "live_tv" | "settings"`).
    pub tabs: Vec<String>,
    pub show_profile_pill: bool,
}

impl Default for TopBarConfig {
    fn default() -> Self {
        Self {
            enabled: true,
            scroll_behavior: "enter_always".into(),
            actions: vec![
                "search".into(),
                "downloads".into(),
                "extensions".into(),
                "studio".into(),
            ],
            tabs: Vec::new(),
            show_profile_pill: true,
        }
    }
}

/// Visual styling controls for the toolbar / navigation bar.
#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
#[serde(default, rename_all = "camelCase")]
pub struct ToolbarAppearanceConfig {
    #[serde(deserialize_with = "deserialize_or_default")]
    pub layout: NavLayout,
    #[serde(deserialize_with = "deserialize_or_default")]
    pub position: NavPosition,
    pub icon_size_px: u8,
    pub bar_thickness_px: u16,
    /// `"auto" | "icon_only" | "side_label" | "bottom_label"`
    pub label_mode: String,
    /// `"pill" | "underline" | "glow"`
    pub active_style: String,
    /// `"end" | "start"`
    pub system_section_placement: String,
}

impl Default for ToolbarAppearanceConfig {
    fn default() -> Self {
        Self {
            layout: NavLayout::ExpandedSidebar,
            position: NavPosition::Left,
            icon_size_px: 19,
            bar_thickness_px: 72,
            label_mode: "auto".into(),
            active_style: "pill".into(),
            system_section_placement: "end".into(),
        }
    }
}

/// Screens supporting Visual Studio Mode modular customization.
#[derive(Debug, Clone, Copy, PartialEq, Eq, Hash, Serialize, Deserialize)]
#[serde(rename_all = "snake_case")]
pub enum StudioScreenKind {
    Home,
    Details,
    PlayerHud,
    Search,
    Library,
    LiveTv,
    Downloads,
    Settings,
    Navbar,
}

/// Standardized Bento width presets on desktop's 12-column grid.
#[derive(Debug, Clone, Copy, PartialEq, Eq, Hash, Serialize, Deserialize)]
#[serde(rename_all = "snake_case")]
pub enum WidgetSizePreset {
    Quarter,
    Third,
    Half,
    ThreeQuarter,
    Full,
}

impl WidgetSizePreset {
    pub fn cols(self) -> u8 {
        match self {
            Self::Quarter => 3,
            Self::Third => 4,
            Self::Half => 6,
            Self::ThreeQuarter => 9,
            Self::Full => 12,
        }
    }
}

/// Placed widget instance inside a screen slot (`12`-column responsive Bento grid on desktop).
#[derive(Debug, Clone, PartialEq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct ScreenWidgetPlacement {
    pub instance_id: String,
    pub widget_id: String,
    pub screen: StudioScreenKind,
    #[serde(default = "default_main_slot")]
    pub slot: String,
    #[serde(default = "default_true")]
    pub visible: bool,
    #[serde(default = "default_col_span")]
    pub col_span: u8,
    #[serde(default = "default_row_span")]
    pub row_span: u8,
    #[serde(default = "default_height_mode")]
    pub height_mode: String,
    #[serde(default)]
    pub order: u32,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub title_override: Option<String>,
    #[serde(default)]
    pub config: serde_json::Value,
}

fn default_main_slot() -> String {
    "main".into()
}

/// Per-platform (`desktop` / `mobile` / `tv`) blueprint isolated cleanly inside a profile.
#[derive(Debug, Clone, PartialEq, Serialize, Deserialize)]
#[serde(default, rename_all = "camelCase")]
pub struct PlatformBlueprint {
    pub toolbar: ToolbarAppearanceConfig,
    pub top_bar: TopBarConfig,
    pub nav_items: Vec<NavItemEntry>,
    pub widgets: Vec<ScreenWidgetPlacement>,
    pub hidden_widget_ids: Vec<String>,
}

impl Default for PlatformBlueprint {
    fn default() -> Self {
        Self {
            toolbar: ToolbarAppearanceConfig::default(),
            top_bar: TopBarConfig::default(),
            nav_items: default_nav_items(),
            widgets: default_home_widgets(),
            hidden_widget_ids: Vec::new(),
        }
    }
}

/// Desktop / large-tablet split pane layout supporting up to 4 concurrent panes.
#[derive(Debug, Clone, Copy, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "snake_case")]
pub enum SplitLayoutMode {
    #[default]
    Single,
    DualHorizontal,
    DualVertical,
    Triple,
    Quad,
}

/// Position of desktop browser tab strip (`top` classic strip or `vertical_in_nav` Arc style).
#[derive(Debug, Clone, Copy, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "snake_case")]
pub enum TabBarPosition {
    #[default]
    Top,
    VerticalInNav,
}

/// Behavior when navigating away from a tab actively playing audio/video.
#[derive(Debug, Clone, Copy, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "snake_case")]
pub enum BackgroundMediaMode {
    #[default]
    MiniPreview,
    MusicBar,
    Pause,
}

/// Collapsible color-coded browser tab group.
#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct TabGroup {
    pub id: String,
    pub title: String,
    pub color: String,
    #[serde(default)]
    pub collapsed: bool,
}

/// Single open tab inside the desktop/large-tablet browser tab strip.
#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct TabEntry {
    pub id: String,
    pub title: String,
    pub route: String,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub icon_name: Option<String>,
    #[serde(default)]
    pub pinned: bool,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub group_id: Option<String>,
    #[serde(default)]
    pub pane_index: u8,
    #[serde(default)]
    pub is_playing_media: bool,
    #[serde(default)]
    pub muted: bool,
}

/// Persistent desktop/large-tablet tab session and 4-pane split-view state.
#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
#[serde(default, rename_all = "camelCase")]
pub struct DesktopTabSession {
    pub tabs_enabled: bool,
    #[serde(deserialize_with = "deserialize_or_default")]
    pub tab_bar_position: TabBarPosition,
    #[serde(deserialize_with = "deserialize_or_default")]
    pub split_layout: SplitLayoutMode,
    #[serde(deserialize_with = "deserialize_or_default")]
    pub background_media_mode: BackgroundMediaMode,
    #[serde(default = "default_true")]
    pub restore_session: bool,
    pub active_tab_id: Option<String>,
    pub active_pane_index: u8,
    pub tabs: Vec<TabEntry>,
    pub groups: Vec<TabGroup>,
}

impl Default for DesktopTabSession {
    fn default() -> Self {
        Self {
            tabs_enabled: false,
            tab_bar_position: TabBarPosition::Top,
            split_layout: SplitLayoutMode::Single,
            background_media_mode: BackgroundMediaMode::MiniPreview,
            restore_session: true,
            active_tab_id: Some("tab-home".into()),
            active_pane_index: 0,
            tabs: vec![TabEntry {
                id: "tab-home".into(),
                title: "Home".into(),
                route: "/".into(),
                icon_name: Some("home".into()),
                pinned: false,
                group_id: None,
                pane_index: 0,
                is_playing_media: false,
                muted: false,
            }],
            groups: Vec::new(),
        }
    }
}

/// Full-context workspace profile (Opera Workspaces style) bundling layouts, theme, appearance & tabs.
#[derive(Debug, Clone, PartialEq, Serialize, Deserialize)]
#[serde(default, rename_all = "camelCase")]
pub struct WorkspaceProfile {
    pub id: String,
    pub name: String,
    pub icon: String,
    pub accent_color: String,
    pub is_builtin: bool,
    pub desktop_blueprint: PlatformBlueprint,
    pub mobile_blueprint: PlatformBlueprint,
    pub tv_blueprint: PlatformBlueprint,
    pub theme_id: String,
    pub appearance: AppearanceTokens,
    pub custom_css: Option<String>,
    pub tab_session: DesktopTabSession,
}

impl Default for WorkspaceProfile {
    fn default() -> Self {
        Self {
            id: "standard".into(),
            name: "Standard".into(),
            icon: "layout".into(),
            accent_color: "#cba6f7".into(),
            is_builtin: true,
            desktop_blueprint: PlatformBlueprint {
                top_bar: TopBarConfig {
                    enabled: false,
                    ..TopBarConfig::default()
                },
                ..PlatformBlueprint::default()
            },
            mobile_blueprint: PlatformBlueprint {
                toolbar: ToolbarAppearanceConfig {
                    layout: NavLayout::ExpandedSidebar,
                    position: NavPosition::Bottom,
                    icon_size_px: 20,
                    bar_thickness_px: 64,
                    label_mode: "auto".into(),
                    active_style: "pill".into(),
                    system_section_placement: "end".into(),
                },
                top_bar: TopBarConfig::default(),
                ..PlatformBlueprint::default()
            },
            tv_blueprint: PlatformBlueprint {
                toolbar: ToolbarAppearanceConfig {
                    layout: NavLayout::CollapsedRail,
                    position: NavPosition::Left,
                    ..ToolbarAppearanceConfig::default()
                },
                top_bar: TopBarConfig {
                    enabled: false,
                    ..TopBarConfig::default()
                },
                ..PlatformBlueprint::default()
            },
            theme_id: "catppuccin-mocha".into(),
            appearance: AppearanceTokens::default(),
            custom_css: None,
            tab_session: DesktopTabSession::default(),
        }
    }
}

/// Root persisted container for workspace profiles.
#[derive(Debug, Clone, PartialEq, Serialize, Deserialize)]
#[serde(default, rename_all = "camelCase")]
pub struct StudioState {
    pub active_profile_id: String,
    pub profiles: Vec<WorkspaceProfile>,
}

impl Default for StudioState {
    fn default() -> Self {
        Self {
            active_profile_id: "standard".into(),
            profiles: builtin_studio_profiles(),
        }
    }
}

/// Portable `.layout.vessel` / `.vessel-studio` export package.
#[derive(Debug, Clone, PartialEq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct StudioPresetBundle {
    #[serde(default = "default_schema_version")]
    pub schema_version: u32,
    pub profile: WorkspaceProfile,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub theme: Option<ThemeSpec>,
    #[serde(default)]
    pub rules: Vec<AutomationRule>,
}

impl StudioPresetBundle {
    pub fn validate(&self) -> VesselResult<()> {
        if self.schema_version != 1 {
            return Err(VesselError::InvalidInput(format!(
                "unsupported studio preset schemaVersion: {}",
                self.schema_version
            )));
        }
        if self.profile.id.trim().is_empty() || self.profile.name.trim().is_empty() {
            return Err(VesselError::InvalidInput(
                "studio preset profile id and name cannot be empty".into(),
            ));
        }
        for placement in &self.profile.desktop_blueprint.widgets {
            if placement.col_span == 0 || placement.col_span > 12 {
                return Err(VesselError::InvalidInput(format!(
                    "widget '{}' colSpan {} must be within 1..=12",
                    placement.widget_id, placement.col_span
                )));
            }
        }
        if let Some(theme) = &self.theme {
            theme.validate()?;
        }
        Ok(())
    }
}

/// Platform category used by automation conditions and blueprints.
#[derive(Debug, Clone, Copy, PartialEq, Eq, Hash, Serialize, Deserialize)]
#[serde(rename_all = "snake_case")]
pub enum StudioPlatformKind {
    Desktop,
    AndroidMobile,
    AndroidTablet,
    AndroidTv,
}

/// Apple Shortcuts-style rule trigger event.
#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
#[serde(tag = "type", rename_all = "snake_case")]
pub enum RuleTrigger {
    AppLaunch,
    TimeSchedule {
        time_hhmm: String,
        days: Vec<u8>,
    },
    ScreenEnter {
        screen: StudioScreenKind,
    },
    PlaybackStart {
        media_type: Option<String>,
        plugin_id: Option<String>,
    },
    PlaybackEnd,
    FullscreenChanged {
        fullscreen: bool,
    },
    Manual,
}

#[derive(Debug, Clone, Copy, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "snake_case")]
pub enum ConditionLogic {
    #[default]
    All,
    Any,
}

/// Rule condition evaluated before firing chained actions.
#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
#[serde(tag = "type", rename_all = "snake_case")]
pub enum RuleCondition {
    TimeBetween {
        start_hhmm: String,
        end_hhmm: String,
    },
    ActiveProfileIs {
        profile_id: String,
    },
    PlatformIs {
        platform: StudioPlatformKind,
    },
    MediaTypeIs {
        media_type: String,
    },
    PluginIs {
        plugin_id: String,
    },
    IsFullscreen {
        value: bool,
    },
}

/// Chained shortcut action executed in sequence.
#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
#[serde(tag = "type", rename_all = "snake_case")]
pub enum RuleAction {
    SwitchWorkspaceProfile {
        profile_id: String,
    },
    ApplyTheme {
        theme_id: String,
    },
    SetNavLayout {
        layout: NavLayout,
        position: Option<NavPosition>,
    },
    ToggleBrowserTabs {
        enabled: bool,
    },
    NavigateScreen {
        screen: StudioScreenKind,
    },
    OpenPluginModule {
        plugin_id: String,
        module_id: String,
    },
    ShowNotification {
        title: String,
        message: String,
    },
}

/// Complete Apple Shortcuts-style user automation rule.
#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct AutomationRule {
    pub id: String,
    pub name: String,
    #[serde(default = "default_true")]
    pub enabled: bool,
    pub trigger: RuleTrigger,
    #[serde(default)]
    pub condition_logic: ConditionLogic,
    #[serde(default)]
    pub conditions: Vec<RuleCondition>,
    #[serde(default)]
    pub actions: Vec<RuleAction>,
}

/// Runtime descriptor exposed to the Widget Store UI (`core` + installed plugin `uiModules`).
#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct WidgetCatalogEntry {
    pub widget_id: String,
    pub source: String, // "core" | "plugin"
    #[serde(skip_serializing_if = "Option::is_none")]
    pub plugin_id: Option<String>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub module_id: Option<String>,
    pub title: String,
    pub description: String,
    pub category: String,
    pub icon: String,
    pub supported_screens: Vec<StudioScreenKind>,
    pub default_cols: u8,
    pub min_cols: u8,
    pub max_cols: u8,
    pub default_height: String,
    pub resizable: bool,
    pub configurable: bool,
    pub removable: bool,
}

pub fn default_nav_items() -> Vec<NavItemEntry> {
    vec![
        NavItemEntry {
            id: "core-home".into(),
            kind: NavItemKind::CoreTab,
            section: NavItemSection::Main,
            label: None,
            icon_name: Some("home".into()),
            accent_override: None,
            target: Some("route:///".into()),
            visible: true,
        },
        NavItemEntry {
            id: "core-search".into(),
            kind: NavItemKind::CoreTab,
            section: NavItemSection::Main,
            label: None,
            icon_name: Some("search".into()),
            accent_override: None,
            target: Some("route:///search".into()),
            visible: true,
        },
        NavItemEntry {
            id: "core-library".into(),
            kind: NavItemKind::CoreTab,
            section: NavItemSection::Main,
            label: None,
            icon_name: Some("library".into()),
            accent_override: None,
            target: Some("route:///library".into()),
            visible: true,
        },
        NavItemEntry {
            id: "core-live-tv".into(),
            kind: NavItemKind::CoreTab,
            section: NavItemSection::Main,
            label: None,
            icon_name: Some("tv".into()),
            accent_override: None,
            target: Some("route:///iptv".into()),
            visible: true,
        },
        NavItemEntry {
            id: "core-downloads".into(),
            kind: NavItemKind::CoreTab,
            section: NavItemSection::Main,
            label: None,
            icon_name: Some("download".into()),
            accent_override: None,
            target: Some("route:///downloads".into()),
            visible: true,
        },
        NavItemEntry {
            id: "core-extensions".into(),
            kind: NavItemKind::CoreTab,
            section: NavItemSection::Main,
            label: None,
            icon_name: Some("puzzle".into()),
            accent_override: None,
            target: Some("route:///extensions".into()),
            visible: true,
        },
        NavItemEntry {
            id: "sys-customize".into(),
            kind: NavItemKind::SystemAction,
            section: NavItemSection::System,
            label: None,
            icon_name: Some("pencil".into()),
            accent_override: None,
            target: Some("action://customize".into()),
            visible: true,
        },
        NavItemEntry {
            id: "sys-settings".into(),
            kind: NavItemKind::SystemAction,
            section: NavItemSection::System,
            label: None,
            icon_name: Some("settings".into()),
            accent_override: None,
            target: Some("route:///settings".into()),
            visible: true,
        },
    ]
}

pub fn default_home_widgets() -> Vec<ScreenWidgetPlacement> {
    vec![
        ScreenWidgetPlacement {
            instance_id: "home-hero".into(),
            widget_id: "core.home.hero".into(),
            screen: StudioScreenKind::Home,
            slot: "main".into(),
            visible: true,
            col_span: 12,
            row_span: 1,
            height_mode: "standard".into(),
            order: 0,
            title_override: None,
            config: serde_json::json!({ "showWatch": true, "showDetails": true, "showTrailer": true, "showAddList": true }),
        },
        ScreenWidgetPlacement {
            instance_id: "home-cw".into(),
            widget_id: "core.home.continue_watching".into(),
            screen: StudioScreenKind::Home,
            slot: "main".into(),
            visible: true,
            col_span: 12,
            row_span: 1,
            height_mode: "standard".into(),
            order: 1,
            title_override: None,
            config: serde_json::json!({}),
        },
        ScreenWidgetPlacement {
            instance_id: "home-recent-iptv".into(),
            widget_id: "core.home.recent_iptv".into(),
            screen: StudioScreenKind::Home,
            slot: "main".into(),
            visible: true,
            col_span: 12,
            row_span: 1,
            height_mode: "compact".into(),
            order: 2,
            title_override: None,
            config: serde_json::json!({}),
        },
        ScreenWidgetPlacement {
            instance_id: "home-catalogs".into(),
            widget_id: "core.home.plugin_catalogs".into(),
            screen: StudioScreenKind::Home,
            slot: "main".into(),
            visible: true,
            col_span: 12,
            row_span: 1,
            height_mode: "standard".into(),
            order: 3,
            title_override: None,
            config: serde_json::json!({}),
        },
    ]
}

/// Returns the 5 built-in Vessel Studio workspace presets.
#[allow(clippy::field_reassign_with_default)]
pub fn builtin_studio_profiles() -> Vec<WorkspaceProfile> {
    let standard = WorkspaceProfile::default();

    let mut cinema = WorkspaceProfile::default();
    cinema.id = "cinema_minimal".into();
    cinema.name = "Cinema Minimal".into();
    cinema.icon = "film".into();
    cinema.accent_color = "#f38ba8".into();
    cinema.desktop_blueprint.toolbar = ToolbarAppearanceConfig {
        layout: NavLayout::FloatingBottom,
        position: NavPosition::Bottom,
        icon_size_px: 20,
        bar_thickness_px: 56,
        label_mode: "icon_only".into(),
        active_style: "pill".into(),
        system_section_placement: "end".into(),
    };
    cinema.desktop_blueprint.widgets[0].config = serde_json::json!({
        "showWatch": true,
        "showDetails": true,
        "showTrailer": true,
        "showAddList": false
    });
    cinema.mobile_blueprint.toolbar = ToolbarAppearanceConfig {
        layout: NavLayout::FloatingBottom,
        position: NavPosition::Bottom,
        icon_size_px: 20,
        bar_thickness_px: 58,
        label_mode: "icon_only".into(),
        active_style: "pill".into(),
        system_section_placement: "end".into(),
    };
    cinema.mobile_blueprint.top_bar = TopBarConfig {
        enabled: true,
        scroll_behavior: "enter_always".into(),
        actions: vec!["search".into(), "studio".into()],
        tabs: Vec::new(),
        show_profile_pill: false,
    };
    cinema.mobile_blueprint.widgets = vec![
        ScreenWidgetPlacement {
            instance_id: "cinema-m-hero".into(),
            widget_id: "core.home.hero".into(),
            screen: StudioScreenKind::Home,
            slot: "main".into(),
            visible: true,
            col_span: 12,
            row_span: 1,
            height_mode: "standard".into(),
            order: 0,
            title_override: None,
            config: serde_json::json!({ "showWatch": true, "showDetails": true, "showTrailer": true, "showAddList": false }),
        },
        ScreenWidgetPlacement {
            instance_id: "cinema-m-cw".into(),
            widget_id: "core.home.continue_watching".into(),
            screen: StudioScreenKind::Home,
            slot: "main".into(),
            visible: true,
            col_span: 12,
            row_span: 1,
            height_mode: "standard".into(),
            order: 1,
            title_override: None,
            config: serde_json::json!({}),
        },
        ScreenWidgetPlacement {
            instance_id: "cinema-m-catalogs".into(),
            widget_id: "core.home.plugin_catalogs".into(),
            screen: StudioScreenKind::Home,
            slot: "main".into(),
            visible: true,
            col_span: 12,
            row_span: 1,
            height_mode: "standard".into(),
            order: 2,
            title_override: None,
            config: serde_json::json!({}),
        },
    ];
    cinema.tv_blueprint.widgets = cinema.mobile_blueprint.widgets.clone();
    cinema.tab_session.tabs_enabled = false;
    cinema.tab_session.background_media_mode = BackgroundMediaMode::Pause;

    let mut arc = WorkspaceProfile::default();
    arc.id = "arc_station".into();
    arc.name = "Arc Media Station".into();
    arc.icon = "layout-grid".into();
    arc.accent_color = "#89b4fa".into();
    arc.desktop_blueprint.toolbar = ToolbarAppearanceConfig {
        layout: NavLayout::PinnedSidebar,
        position: NavPosition::Left,
        icon_size_px: 18,
        bar_thickness_px: 228,
        label_mode: "side_label".into(),
        active_style: "pill".into(),
        system_section_placement: "end".into(),
    };
    arc.mobile_blueprint.toolbar = ToolbarAppearanceConfig {
        layout: NavLayout::ExpandedSidebar,
        position: NavPosition::Bottom,
        icon_size_px: 19,
        bar_thickness_px: 68,
        label_mode: "auto".into(),
        active_style: "pill".into(),
        system_section_placement: "end".into(),
    };
    arc.mobile_blueprint.top_bar = TopBarConfig {
        enabled: true,
        scroll_behavior: "pinned".into(),
        actions: vec![
            "search".into(),
            "downloads".into(),
            "extensions".into(),
            "feeds".into(),
            "studio".into(),
        ],
        tabs: Vec::new(),
        show_profile_pill: true,
    };
    arc.tv_blueprint.toolbar = ToolbarAppearanceConfig {
        layout: NavLayout::PinnedSidebar,
        position: NavPosition::Left,
        icon_size_px: 20,
        bar_thickness_px: 204,
        label_mode: "side_label".into(),
        active_style: "pill".into(),
        system_section_placement: "end".into(),
    };
    arc.tab_session.tabs_enabled = true;
    arc.tab_session.tab_bar_position = TabBarPosition::VerticalInNav;
    arc.tab_session.background_media_mode = BackgroundMediaMode::MusicBar;

    let mut bento = WorkspaceProfile::default();
    bento.id = "bento_power".into();
    bento.name = "Bento Power".into();
    bento.icon = "sparkles".into();
    bento.accent_color = "#a6e3a1".into();
    let bento_widgets = vec![
        ScreenWidgetPlacement {
            instance_id: "bento-hero".into(),
            widget_id: "core.home.hero".into(),
            screen: StudioScreenKind::Home,
            slot: "main".into(),
            visible: true,
            col_span: 12,
            row_span: 1,
            height_mode: "compact".into(),
            order: 0,
            title_override: None,
            config: serde_json::json!({ "showWatch": true, "showDetails": true, "showTrailer": true, "showAddList": true }),
        },
        ScreenWidgetPlacement {
            instance_id: "bento-cw".into(),
            widget_id: "core.home.continue_watching".into(),
            screen: StudioScreenKind::Home,
            slot: "main".into(),
            visible: true,
            col_span: 8,
            row_span: 1,
            height_mode: "standard".into(),
            order: 1,
            title_override: None,
            config: serde_json::json!({}),
        },
        ScreenWidgetPlacement {
            instance_id: "bento-stats".into(),
            widget_id: "core.home.library_stats".into(),
            screen: StudioScreenKind::Home,
            slot: "main".into(),
            visible: true,
            col_span: 4,
            row_span: 1,
            height_mode: "standard".into(),
            order: 2,
            title_override: None,
            config: serde_json::json!({}),
        },
        ScreenWidgetPlacement {
            instance_id: "bento-random".into(),
            widget_id: "core.home.quick_random".into(),
            screen: StudioScreenKind::Home,
            slot: "main".into(),
            visible: true,
            col_span: 6,
            row_span: 1,
            height_mode: "compact".into(),
            order: 3,
            title_override: None,
            config: serde_json::json!({ "diceMode": "card" }),
        },
        ScreenWidgetPlacement {
            instance_id: "bento-catalogs".into(),
            widget_id: "core.home.plugin_catalogs".into(),
            screen: StudioScreenKind::Home,
            slot: "main".into(),
            visible: true,
            col_span: 12,
            row_span: 1,
            height_mode: "standard".into(),
            order: 4,
            title_override: None,
            config: serde_json::json!({}),
        },
    ];
    bento.desktop_blueprint.widgets = bento_widgets.clone();
    bento.mobile_blueprint.toolbar = ToolbarAppearanceConfig {
        layout: NavLayout::FloatingBottom,
        position: NavPosition::Bottom,
        icon_size_px: 20,
        bar_thickness_px: 64,
        label_mode: "auto".into(),
        active_style: "pill".into(),
        system_section_placement: "end".into(),
    };
    bento.mobile_blueprint.top_bar = TopBarConfig {
        enabled: true,
        scroll_behavior: "enter_always".into(),
        actions: vec![
            "search".into(),
            "downloads".into(),
            "extensions".into(),
            "feeds".into(),
            "studio".into(),
            "refresh".into(),
        ],
        tabs: Vec::new(),
        show_profile_pill: true,
    };
    bento.mobile_blueprint.widgets = bento_widgets.clone();
    bento.tv_blueprint.widgets = bento_widgets;
    bento.tab_session.tabs_enabled = true;
    bento.tab_session.tab_bar_position = TabBarPosition::Top;
    bento.tab_session.split_layout = SplitLayoutMode::DualHorizontal;
    bento.tab_session.background_media_mode = BackgroundMediaMode::MiniPreview;

    let mut kodi = WorkspaceProfile::default();
    kodi.id = "kodi_dashboard".into();
    kodi.name = "Kodi Dashboard".into();
    kodi.icon = "tv".into();
    kodi.accent_color = "#f9e2af".into();
    kodi.desktop_blueprint.toolbar = ToolbarAppearanceConfig {
        layout: NavLayout::TopNavbar,
        position: NavPosition::Top,
        icon_size_px: 19,
        bar_thickness_px: 58,
        label_mode: "side_label".into(),
        active_style: "underline".into(),
        system_section_placement: "end".into(),
    };
    kodi.mobile_blueprint.toolbar = ToolbarAppearanceConfig {
        layout: NavLayout::ExpandedSidebar,
        position: NavPosition::Bottom,
        icon_size_px: 20,
        bar_thickness_px: 62,
        label_mode: "auto".into(),
        active_style: "pill".into(),
        system_section_placement: "end".into(),
    };
    kodi.mobile_blueprint.top_bar = TopBarConfig {
        enabled: true,
        scroll_behavior: "pinned".into(),
        actions: vec!["search".into(), "studio".into()],
        tabs: vec!["live_tv".into()],
        show_profile_pill: true,
    };
    kodi.mobile_blueprint.widgets = vec![
        ScreenWidgetPlacement {
            instance_id: "kodi-iptv".into(),
            widget_id: "core.home.recent_iptv".into(),
            screen: StudioScreenKind::Home,
            slot: "main".into(),
            visible: true,
            col_span: 12,
            row_span: 1,
            height_mode: "compact".into(),
            order: 0,
            title_override: None,
            config: serde_json::json!({}),
        },
        ScreenWidgetPlacement {
            instance_id: "kodi-cw".into(),
            widget_id: "core.home.continue_watching".into(),
            screen: StudioScreenKind::Home,
            slot: "main".into(),
            visible: true,
            col_span: 12,
            row_span: 1,
            height_mode: "standard".into(),
            order: 1,
            title_override: None,
            config: serde_json::json!({}),
        },
        ScreenWidgetPlacement {
            instance_id: "kodi-stats".into(),
            widget_id: "core.home.library_stats".into(),
            screen: StudioScreenKind::Home,
            slot: "main".into(),
            visible: true,
            col_span: 12,
            row_span: 1,
            height_mode: "standard".into(),
            order: 2,
            title_override: None,
            config: serde_json::json!({}),
        },
        ScreenWidgetPlacement {
            instance_id: "kodi-catalogs".into(),
            widget_id: "core.home.plugin_catalogs".into(),
            screen: StudioScreenKind::Home,
            slot: "main".into(),
            visible: true,
            col_span: 12,
            row_span: 1,
            height_mode: "standard".into(),
            order: 3,
            title_override: None,
            config: serde_json::json!({}),
        },
    ];
    kodi.tv_blueprint.toolbar = ToolbarAppearanceConfig {
        layout: NavLayout::TopNavbar,
        position: NavPosition::Top,
        icon_size_px: 19,
        bar_thickness_px: 58,
        label_mode: "side_label".into(),
        active_style: "underline".into(),
        system_section_placement: "end".into(),
    };
    kodi.tv_blueprint.widgets = kodi.mobile_blueprint.widgets.clone();
    kodi.tab_session.tabs_enabled = false;

    vec![standard, cinema, arc, bento, kodi]
}

/// Evaluates whether `rule` conditions pass given current runtime context.
#[allow(clippy::too_many_arguments)]
pub fn evaluate_rule_conditions(
    logic: ConditionLogic,
    conditions: &[RuleCondition],
    now_hhmm: &str,
    active_profile_id: &str,
    platform: StudioPlatformKind,
    media_type: Option<&str>,
    plugin_id: Option<&str>,
    is_fullscreen: bool,
) -> bool {
    if conditions.is_empty() {
        return true;
    }
    let check = |cond: &RuleCondition| -> bool {
        match cond {
            RuleCondition::TimeBetween {
                start_hhmm,
                end_hhmm,
            } => {
                if start_hhmm <= end_hhmm {
                    now_hhmm >= start_hhmm.as_str() && now_hhmm <= end_hhmm.as_str()
                } else {
                    // Overnight window e.g. 22:00 .. 06:00
                    now_hhmm >= start_hhmm.as_str() || now_hhmm <= end_hhmm.as_str()
                }
            }
            RuleCondition::ActiveProfileIs { profile_id } => profile_id == active_profile_id,
            RuleCondition::PlatformIs { platform: expected } => *expected == platform,
            RuleCondition::MediaTypeIs {
                media_type: expected,
            } => media_type
                .map(|m| m.eq_ignore_ascii_case(expected))
                .unwrap_or(false),
            RuleCondition::PluginIs {
                plugin_id: expected,
            } => plugin_id.map(|p| p == expected).unwrap_or(false),
            RuleCondition::IsFullscreen { value } => *value == is_fullscreen,
        }
    };
    match logic {
        ConditionLogic::All => conditions.iter().all(check),
        ConditionLogic::Any => conditions.iter().any(check),
    }
}

/// Built-in core widgets registered in the Widget Store catalog.
pub fn builtin_core_widget_catalog() -> Vec<WidgetCatalogEntry> {
    vec![
        WidgetCatalogEntry {
            widget_id: "core.home.hero".into(),
            source: "core".into(),
            plugin_id: None,
            module_id: None,
            title: "Hero Vitrin".into(),
            description: "Otomatik fragman, şimdi izle/detay aksiyonları ve vitrin slaytları."
                .into(),
            category: "home".into(),
            icon: "sparkles".into(),
            supported_screens: vec![StudioScreenKind::Home],
            default_cols: 12,
            min_cols: 6,
            max_cols: 12,
            default_height: "standard".into(),
            resizable: true,
            configurable: true,
            removable: true,
        },
        WidgetCatalogEntry {
            widget_id: "core.home.continue_watching".into(),
            source: "core".into(),
            plugin_id: None,
            module_id: None,
            title: "İzlemeye Devam Et".into(),
            description: "Kaldığın dizi ve filmlere kaldığın saniyeden tek tıkla devam et.".into(),
            category: "home".into(),
            icon: "play".into(),
            supported_screens: vec![StudioScreenKind::Home],
            default_cols: 12,
            min_cols: 4,
            max_cols: 12,
            default_height: "standard".into(),
            resizable: true,
            configurable: true,
            removable: true,
        },
        WidgetCatalogEntry {
            widget_id: "core.home.recent_iptv".into(),
            source: "core".into(),
            plugin_id: None,
            module_id: None,
            title: "Son Canlı TV Kanalları".into(),
            description: "Favori ve son izlenen canlı TV kanallarına hızlı erişim şeridi.".into(),
            category: "live_tv".into(),
            icon: "tv".into(),
            supported_screens: vec![StudioScreenKind::Home, StudioScreenKind::LiveTv],
            default_cols: 12,
            min_cols: 4,
            max_cols: 12,
            default_height: "compact".into(),
            resizable: true,
            configurable: false,
            removable: true,
        },
        WidgetCatalogEntry {
            widget_id: "core.home.library_stats".into(),
            source: "core".into(),
            plugin_id: None,
            module_id: None,
            title: "Kütüphane & İzleme Özeti".into(),
            description: "İzlenenler, planlananlar ve devam edilenlerin özet istatistik kartı."
                .into(),
            category: "stats".into(),
            icon: "bar-chart".into(),
            supported_screens: vec![StudioScreenKind::Home, StudioScreenKind::Library],
            default_cols: 4,
            min_cols: 3,
            max_cols: 12,
            default_height: "standard".into(),
            resizable: true,
            configurable: true,
            removable: true,
        },
        WidgetCatalogEntry {
            widget_id: "core.home.quick_random".into(),
            source: "core".into(),
            plugin_id: None,
            module_id: None,
            title: "Ne İzlesem? (Zar At)".into(),
            description:
                "Planlananlar veya kataloglar arasından animasyonlu zar ile rastgele içerik seçer."
                    .into(),
            category: "tools".into(),
            icon: "dices".into(),
            supported_screens: vec![
                StudioScreenKind::Home,
                StudioScreenKind::Library,
                StudioScreenKind::Search,
                StudioScreenKind::Navbar,
            ],
            default_cols: 4,
            min_cols: 3,
            max_cols: 12,
            default_height: "compact".into(),
            resizable: true,
            configurable: true,
            removable: true,
        },
        WidgetCatalogEntry {
            widget_id: "core.home.plugin_catalogs".into(),
            source: "core".into(),
            plugin_id: None,
            module_id: None,
            title: "Eklenti Katalog Rafları".into(),
            description: "Aktif kaynak eklentilerinden gelen film/dizi/anime katalog akışları."
                .into(),
            category: "home".into(),
            icon: "layers".into(),
            supported_screens: vec![StudioScreenKind::Home],
            default_cols: 12,
            min_cols: 6,
            max_cols: 12,
            default_height: "standard".into(),
            resizable: true,
            configurable: true,
            removable: false,
        },
        WidgetCatalogEntry {
            widget_id: "core.player.hud_bar".into(),
            source: "core".into(),
            plugin_id: None,
            module_id: None,
            title: "Oynatıcı HUD Düzeni".into(),
            description:
                "Oynatıcıdaki butonların sırasını, konumunu ve scrubber stilini özelleştir.".into(),
            category: "player".into(),
            icon: "sliders".into(),
            supported_screens: vec![StudioScreenKind::PlayerHud],
            default_cols: 12,
            min_cols: 12,
            max_cols: 12,
            default_height: "compact".into(),
            resizable: false,
            configurable: true,
            removable: false,
        },
    ]
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn builtin_studio_profiles_include_all_five_presets_and_validate() {
        let state = StudioState::default();
        assert_eq!(state.profiles.len(), 5);
        for profile in &state.profiles {
            let bundle = StudioPresetBundle {
                schema_version: 1,
                profile: profile.clone(),
                theme: None,
                rules: Vec::new(),
            };
            bundle.validate().expect("builtin preset should validate");
            assert!(!profile.appearance.glass_blur_enabled);
            assert!(!profile.appearance.adaptive_accent_enabled);
        }
    }

    #[test]
    fn overnight_time_condition_and_all_logic_evaluate_cleanly() {
        let conds = vec![
            RuleCondition::TimeBetween {
                start_hhmm: "22:00".into(),
                end_hhmm: "06:00".into(),
            },
            RuleCondition::PlatformIs {
                platform: StudioPlatformKind::Desktop,
            },
        ];
        assert!(evaluate_rule_conditions(
            ConditionLogic::All,
            &conds,
            "23:30",
            "standard",
            StudioPlatformKind::Desktop,
            None,
            None,
            false
        ));
        assert!(!evaluate_rule_conditions(
            ConditionLogic::All,
            &conds,
            "14:00",
            "standard",
            StudioPlatformKind::Desktop,
            None,
            None,
            false
        ));
    }
}
