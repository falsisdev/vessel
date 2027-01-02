//! ThemeSpec tokens and modular UI preferences.

use std::collections::BTreeMap;

use serde::{Deserialize, Deserializer, Serialize};

use crate::plugin::TitlesIntegrationMode;
use crate::{VesselError, VesselResult};

fn deserialize_or_default<'de, D, T>(deserializer: D) -> Result<T, D::Error>
where
    D: Deserializer<'de>,
    T: Default + Deserialize<'de>,
{
    let val = serde_json::Value::deserialize(deserializer)?;
    Ok(T::deserialize(val).unwrap_or_default())
}

/// Eleven core color tokens shared across desktop CSS variables and Android Compose.
#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct ThemeColors {
    pub bg_base: String,
    pub bg_surface: String,
    pub bg_elevated: String,
    pub text_primary: String,
    pub text_muted: String,
    pub accent: String,
    pub accent_secondary: String,
    pub border: String,
    pub success: String,
    pub warning: String,
    pub danger: String,
}

/// Portable `.theme.vessel` color theme specification.
#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct ThemeSpec {
    pub schema_version: u32,
    pub id: String,
    pub name: String,
    pub author: String,
    pub is_dark: bool,
    pub colors: ThemeColors,
}

impl ThemeSpec {
    /// Returns the built-in default `Catppuccin Mocha` theme.
    pub fn catppuccin_mocha() -> Self {
        Self {
            schema_version: 1,
            id: "catppuccin-mocha".into(),
            name: "Catppuccin Mocha".into(),
            author: "Vessel".into(),
            is_dark: true,
            colors: ThemeColors {
                bg_base: "#1e1e2e".into(),
                bg_surface: "#181825".into(),
                bg_elevated: "#313244".into(),
                text_primary: "#cdd6f4".into(),
                text_muted: "#a6adc8".into(),
                accent: "#cba6f7".into(),
                accent_secondary: "#89b4fa".into(),
                border: "#45475a".into(),
                success: "#a6e3a1".into(),
                warning: "#f9e2af".into(),
                danger: "#f38ba8".into(),
            },
        }
    }

    /// Validates basic `.theme.vessel` invariants.
    pub fn validate(&self) -> VesselResult<()> {
        if self.schema_version != 1 {
            return Err(VesselError::InvalidInput(format!(
                "unsupported theme schemaVersion: {}",
                self.schema_version
            )));
        }
        if self.id.trim().is_empty() || self.name.trim().is_empty() {
            return Err(VesselError::InvalidInput(
                "theme id and name cannot be empty".into(),
            ));
        }
        Ok(())
    }
}

impl Default for ThemeSpec {
    fn default() -> Self {
        Self::catppuccin_mocha()
    }
}

/// Returns all built-in Vessel themes shared across Desktop, Android, and Apple apps.
pub fn builtin_themes() -> Vec<ThemeSpec> {
    vec![
        ThemeSpec::catppuccin_mocha(),
        ThemeSpec {
            schema_version: 1,
            id: "catppuccin-latte".into(),
            name: "Catppuccin Latte".into(),
            author: "Vessel".into(),
            is_dark: false,
            colors: ThemeColors {
                bg_base: "#eff1f5".into(),
                bg_surface: "#e6e9ef".into(),
                bg_elevated: "#ccd0da".into(),
                text_primary: "#4c4f69".into(),
                text_muted: "#6c6f85".into(),
                accent: "#8839ef".into(),
                accent_secondary: "#1e66f5".into(),
                border: "#bcc0cc".into(),
                success: "#40a02b".into(),
                warning: "#df8e1d".into(),
                danger: "#d20f39".into(),
            },
        },
        ThemeSpec {
            schema_version: 1,
            id: "oled-black".into(),
            name: "OLED Pitch Black".into(),
            author: "Vessel".into(),
            is_dark: true,
            colors: ThemeColors {
                bg_base: "#000000".into(),
                bg_surface: "#0a0a0f".into(),
                bg_elevated: "#181822".into(),
                text_primary: "#e6e8f0".into(),
                text_muted: "#9499ad".into(),
                accent: "#cba6f7".into(),
                accent_secondary: "#74c7ec".into(),
                border: "#252636".into(),
                success: "#a6e3a1".into(),
                warning: "#f9e2af".into(),
                danger: "#f38ba8".into(),
            },
        },
        ThemeSpec {
            schema_version: 1,
            id: "nord".into(),
            name: "Nord".into(),
            author: "Vessel".into(),
            is_dark: true,
            colors: ThemeColors {
                bg_base: "#2e3440".into(),
                bg_surface: "#272c36".into(),
                bg_elevated: "#3b4252".into(),
                text_primary: "#eceff4".into(),
                text_muted: "#aeb7c8".into(),
                accent: "#88c0d0".into(),
                accent_secondary: "#81a1c1".into(),
                border: "#4c566a".into(),
                success: "#a3be8c".into(),
                warning: "#ebcb8b".into(),
                danger: "#bf616a".into(),
            },
        },
        ThemeSpec {
            schema_version: 1,
            id: "tokyo-night".into(),
            name: "Tokyo Night".into(),
            author: "Vessel".into(),
            is_dark: true,
            colors: ThemeColors {
                bg_base: "#1a1b26".into(),
                bg_surface: "#16161e".into(),
                bg_elevated: "#24283b".into(),
                text_primary: "#c0caf5".into(),
                text_muted: "#787c99".into(),
                accent: "#bb9af7".into(),
                accent_secondary: "#7aa2f7".into(),
                border: "#3b4261".into(),
                success: "#9ece6a".into(),
                warning: "#e0af68".into(),
                danger: "#f7768e".into(),
            },
        },
        ThemeSpec {
            schema_version: 1,
            id: "obsidian-gold".into(),
            name: "Obsidian Gold".into(),
            author: "Vessel".into(),
            is_dark: true,
            colors: ThemeColors {
                bg_base: "#0e0c09".into(),
                bg_surface: "#16130e".into(),
                bg_elevated: "#241f16".into(),
                text_primary: "#f4ead5".into(),
                text_muted: "#b4a58a".into(),
                accent: "#eab308".into(),
                accent_secondary: "#f59e0b".into(),
                border: "#383022".into(),
                success: "#86efac".into(),
                warning: "#fde047".into(),
                danger: "#fb7185".into(),
            },
        },
        ThemeSpec {
            schema_version: 1,
            id: "emerald-noir".into(),
            name: "Emerald Noir".into(),
            author: "Vessel".into(),
            is_dark: true,
            colors: ThemeColors {
                bg_base: "#08100d".into(),
                bg_surface: "#0e1915".into(),
                bg_elevated: "#172822".into(),
                text_primary: "#e3f5ec".into(),
                text_muted: "#8db4a2".into(),
                accent: "#10b981".into(),
                accent_secondary: "#34d399".into(),
                border: "#233d33".into(),
                success: "#6ee7b7".into(),
                warning: "#fcd34d".into(),
                danger: "#fb7185".into(),
            },
        },
        ThemeSpec {
            schema_version: 1,
            id: "crimson-velvet".into(),
            name: "Crimson Velvet".into(),
            author: "Vessel".into(),
            is_dark: true,
            colors: ThemeColors {
                bg_base: "#12090c".into(),
                bg_surface: "#1c0f14".into(),
                bg_elevated: "#2c171f".into(),
                text_primary: "#f9e4ea".into(),
                text_muted: "#be95a2".into(),
                accent: "#f43f5e".into(),
                accent_secondary: "#fb7185".into(),
                border: "#44222e".into(),
                success: "#86efac".into(),
                warning: "#fcd34d".into(),
                danger: "#fda4af".into(),
            },
        },
        ThemeSpec {
            schema_version: 1,
            id: "sapphire-midnight".into(),
            name: "Sapphire Midnight".into(),
            author: "Vessel".into(),
            is_dark: true,
            colors: ThemeColors {
                bg_base: "#080d17".into(),
                bg_surface: "#0f1726".into(),
                bg_elevated: "#1a263d".into(),
                text_primary: "#e4ecfb".into(),
                text_muted: "#8ea3c7".into(),
                accent: "#3b82f6".into(),
                accent_secondary: "#60a5fa".into(),
                border: "#283959".into(),
                success: "#86efac".into(),
                warning: "#fcd34d".into(),
                danger: "#fb7185".into(),
            },
        },
        ThemeSpec {
            schema_version: 1,
            id: "amethyst-dusk".into(),
            name: "Amethyst Dusk".into(),
            author: "Vessel".into(),
            is_dark: true,
            colors: ThemeColors {
                bg_base: "#0e0a16".into(),
                bg_surface: "#171024".into(),
                bg_elevated: "#251b38".into(),
                text_primary: "#efe6fc".into(),
                text_muted: "#a897c4".into(),
                accent: "#a855f7".into(),
                accent_secondary: "#c084fc".into(),
                border: "#392a54".into(),
                success: "#86efac".into(),
                warning: "#fcd34d".into(),
                danger: "#fb7185".into(),
            },
        },
        ThemeSpec {
            schema_version: 1,
            id: "rose-gold".into(),
            name: "Rose Gold".into(),
            author: "Vessel".into(),
            is_dark: true,
            colors: ThemeColors {
                bg_base: "#130c0e".into(),
                bg_surface: "#1d1316".into(),
                bg_elevated: "#2d1e23".into(),
                text_primary: "#faecee".into(),
                text_muted: "#c4a0a6".into(),
                accent: "#e89ca8".into(),
                accent_secondary: "#f3b8a2".into(),
                border: "#462f36".into(),
                success: "#86efac".into(),
                warning: "#fde68a".into(),
                danger: "#fb7185".into(),
            },
        },
    ]
}

/// Primary navigation shell layout options.
#[derive(Debug, Clone, Copy, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "snake_case")]
pub enum NavLayout {
    #[default]
    ExpandedSidebar,
    PinnedSidebar,
    FloatingBottom,
    CollapsedRail,
    TopNavbar,
    Hidden,
}

/// Edge placement of the desktop navigation bar (`left`, `right`, `top`, `bottom`).
#[derive(Debug, Clone, Copy, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "snake_case")]
pub enum NavPosition {
    #[default]
    Left,
    Right,
    Top,
    Bottom,
}

/// Hideable/reorderable top-level navigation modules (`Settings` stays accessible).
#[derive(Debug, Clone, Copy, PartialEq, Eq, Hash, Serialize, Deserialize)]
#[serde(rename_all = "snake_case")]
pub enum NavModule {
    Home,
    Discover,
    Search,
    Library,
    LiveTv,
    Downloads,
    Extensions,
}

/// System utility items placed in the customizable navigation bar footer/header section.
#[derive(Debug, Clone, Copy, PartialEq, Eq, Hash, Serialize, Deserialize)]
#[serde(rename_all = "snake_case")]
pub enum NavSystemModule {
    Customize,
    Settings,
}

/// Placement of the system utility section within the navigation bar.
#[derive(Debug, Clone, Copy, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "snake_case")]
pub enum NavSystemPlacement {
    #[default]
    End,
    Start,
}

fn default_system_modules_order() -> Vec<NavSystemModule> {
    vec![NavSystemModule::Customize, NavSystemModule::Settings]
}

/// Interface spacing density preset.
#[derive(Debug, Clone, Copy, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "snake_case")]
pub enum UiDensity {
    Compact,
    #[default]
    Comfortable,
    Spacious,
}

/// Corner roundness style across cards and controls.
#[derive(Debug, Clone, Copy, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "snake_case")]
pub enum CornerStyle {
    Sharp,
    #[default]
    Rounded,
    Pill,
}

/// Overall visual design language for Desktop UI (`Material 3` expressive or `Classic` Vessel).
#[derive(Debug, Clone, Copy, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "snake_case")]
pub enum UiStyleMode {
    #[default]
    Material3,
    Classic,
}

/// Mobile navigation bar style on Android.
#[derive(Debug, Clone, Copy, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "snake_case")]
pub enum MobileNavLayout {
    Standard,
    #[default]
    FloatingBottom,
}

/// Android TV & Tablet navigation bar style (independent of mobile & desktop layouts).
#[derive(Debug, Clone, Copy, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "snake_case")]
pub enum TvNavLayout {
    ExpandedSidebar,
    #[default]
    CollapsedRail,
    PinnedSidebar,
    TopNavbar,
}

/// Preferred initial tab when launching Vessel.
#[derive(Debug, Clone, Copy, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "snake_case")]
pub enum StartupTab {
    #[default]
    Home,
    Search,
    Library,
    LiveTv,
    LastVisited,
}

/// Android form-factor override mode (`auto` detects hardware TV / Tablet / Phone).
#[derive(Debug, Clone, Copy, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "snake_case")]
pub enum AndroidDeviceMode {
    #[default]
    Auto,
    Phone,
    Tablet,
    Tv,
}

fn default_mobile_top_bar_layout() -> String {
    "standard".into()
}

/// Shell chrome, sidebar module visibility, and density preferences.
#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
#[serde(default, rename_all = "camelCase")]
pub struct ShellPreferences {
    #[serde(deserialize_with = "deserialize_or_default")]
    pub layout: NavLayout,
    #[serde(deserialize_with = "deserialize_or_default")]
    pub nav_position: NavPosition,
    #[serde(deserialize_with = "deserialize_or_default")]
    pub mobile_nav_layout: MobileNavLayout,
    #[serde(default = "default_mobile_top_bar_layout")]
    pub mobile_top_bar_layout: String,
    #[serde(default)]
    pub mobile_bottom_tabs: Vec<String>,
    #[serde(deserialize_with = "deserialize_or_default")]
    pub tv_nav_layout: TvNavLayout,
    #[serde(deserialize_with = "deserialize_or_default")]
    pub android_device_mode: AndroidDeviceMode,
    #[serde(deserialize_with = "deserialize_or_default")]
    pub start_tab: StartupTab,
    pub visible_modules: Vec<NavModule>,
    #[serde(
        default = "default_system_modules_order",
        deserialize_with = "deserialize_or_default"
    )]
    pub system_modules_order: Vec<NavSystemModule>,
    #[serde(default, deserialize_with = "deserialize_or_default")]
    pub system_section_placement: NavSystemPlacement,
    #[serde(deserialize_with = "deserialize_or_default")]
    pub density: UiDensity,
    pub font_scale_percent: u16,
    #[serde(deserialize_with = "deserialize_or_default")]
    pub corner_style: CornerStyle,
    #[serde(default, deserialize_with = "deserialize_or_default")]
    pub ui_style: UiStyleMode,
    pub reduced_motion: bool,
}

impl Default for ShellPreferences {
    fn default() -> Self {
        Self {
            layout: NavLayout::default(),
            nav_position: NavPosition::default(),
            mobile_nav_layout: MobileNavLayout::default(),
            mobile_top_bar_layout: default_mobile_top_bar_layout(),
            mobile_bottom_tabs: vec![
                "home".into(),
                "discover".into(),
                "library".into(),
                "live_tv".into(),
                "settings".into(),
            ],
            tv_nav_layout: TvNavLayout::default(),
            android_device_mode: AndroidDeviceMode::default(),
            start_tab: StartupTab::default(),
            visible_modules: vec![
                NavModule::Home,
                NavModule::Search,
                NavModule::Library,
                NavModule::LiveTv,
                NavModule::Downloads,
                NavModule::Extensions,
            ],
            system_modules_order: default_system_modules_order(),
            system_section_placement: NavSystemPlacement::End,
            density: UiDensity::default(),
            font_scale_percent: 100,
            corner_style: CornerStyle::default(),
            ui_style: UiStyleMode::default(),
            reduced_motion: false,
        }
    }
}

/// Preset home screen focus profiles.
#[derive(Debug, Clone, Copy, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "snake_case")]
pub enum HomePreset {
    #[default]
    Default,
    MinimalFocus,
    AnimeFirst,
    IptvHub,
}

/// Hero banner presentation mode on the home screen.
#[derive(Debug, Clone, Copy, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "snake_case")]
pub enum HeroBannerMode {
    #[default]
    Full,
    Compact,
    Hidden,
}

/// Visual layout preset for Home content catalog sections.
#[derive(Debug, Clone, Copy, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "snake_case")]
pub enum HomeSectionViewMode {
    #[default]
    Rail,
    Grid,
    CompactList,
}

/// Home screen rails and section visibility preferences.
#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
#[serde(default, rename_all = "camelCase")]
pub struct HomePreferences {
    #[serde(deserialize_with = "deserialize_or_default")]
    pub preset: HomePreset,
    #[serde(deserialize_with = "deserialize_or_default")]
    pub hero_banner: HeroBannerMode,
    pub hero_auto_play_trailer: bool,
    #[serde(deserialize_with = "deserialize_or_default")]
    pub section_view_mode: HomeSectionViewMode,
    pub show_continue_watching: bool,
    pub continue_watching_limit: u16,
    pub show_recent_iptv: bool,
    pub hidden_sections: Vec<String>,
    pub catalog_order: Vec<String>,
    pub selected_plugins: Option<Vec<String>>,
    pub hero_plugins: Option<Vec<String>>,
}

impl Default for HomePreferences {
    fn default() -> Self {
        Self {
            preset: HomePreset::default(),
            hero_banner: HeroBannerMode::default(),
            hero_auto_play_trailer: true,
            section_view_mode: HomeSectionViewMode::default(),
            show_continue_watching: true,
            continue_watching_limit: 12,
            show_recent_iptv: true,
            hidden_sections: Vec::new(),
            catalog_order: Vec::new(),
            selected_plugins: None,
            hero_plugins: None,
        }
    }
}

/// Aspect ratio for media poster cards.
#[derive(Debug, Clone, Copy, Default, PartialEq, Eq, Serialize, Deserialize)]
pub enum CardAspectRatio {
    #[default]
    #[serde(rename = "poster_2x3", alias = "poster2x3")]
    Poster2x3,
    #[serde(rename = "portrait_3x4")]
    Portrait3x4,
    #[serde(rename = "portrait_4x5")]
    Portrait4x5,
    #[serde(rename = "square")]
    Square,
    #[serde(rename = "classic_4x3")]
    Classic4x3,
    #[serde(rename = "wide_16x9", alias = "wide16x9")]
    Wide16x9,
    #[serde(rename = "cinema_21x9")]
    Cinema21x9,
}

/// Poster card grid layout and micro-badge toggles.
#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
#[serde(default, rename_all = "camelCase")]
pub struct CardPreferences {
    #[serde(deserialize_with = "deserialize_or_default")]
    pub aspect_ratio: CardAspectRatio,
    pub scale_percent: u16,
    pub columns: Option<u8>,
    pub show_plugin_badge: bool,
    pub show_rating: bool,
    pub show_year: bool,
    pub show_content_type: bool,
    pub show_watched_check: bool,
    pub show_progress_bar: bool,
    pub show_hover_actions: bool,
    pub blur_nsfw_posters: bool,
}

impl Default for CardPreferences {
    fn default() -> Self {
        Self {
            aspect_ratio: CardAspectRatio::default(),
            scale_percent: 100,
            columns: None,
            show_plugin_badge: true,
            show_rating: true,
            show_year: true,
            show_content_type: true,
            show_watched_check: true,
            show_progress_bar: true,
            show_hover_actions: true,
            blur_nsfw_posters: true,
        }
    }
}

/// Episode list visual presentation on the details page.
#[derive(Debug, Clone, Copy, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "snake_case")]
pub enum EpisodeListLayout {
    #[default]
    GridCards,
    DetailedList,
    CompactRows,
}

/// Media details screen and spoiler-free options.
#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
#[serde(default, rename_all = "camelCase")]
pub struct DetailsPreferences {
    pub show_backdrop: bool,
    pub auto_play_trailer: bool,
    pub backdrop_dim_percent: u8,
    pub show_external_id_badges: bool,
    pub show_fix_match: bool,
    pub show_switch_source: bool,
    #[serde(deserialize_with = "deserialize_or_default")]
    pub episode_layout: EpisodeListLayout,
    pub hide_episode_thumbnails: bool,
    pub hide_episode_overviews: bool,
}

impl Default for DetailsPreferences {
    fn default() -> Self {
        Self {
            show_backdrop: true,
            auto_play_trailer: true,
            backdrop_dim_percent: 65,
            show_external_id_badges: true,
            show_fix_match: true,
            show_switch_source: true,
            episode_layout: EpisodeListLayout::default(),
            hide_episode_thumbnails: false,
            hide_episode_overviews: false,
        }
    }
}

/// Action triggered when clicking Play on an episode or movie.
#[derive(Debug, Clone, Copy, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "snake_case")]
pub enum PlayClickBehavior {
    #[default]
    QuickStartBest,
    AlwaysAskSource,
}

/// Android native playback engine routing mode (`auto` picks `mpvkit` for VOD/`.ass` and `exo` for Live IPTV).
#[derive(Debug, Clone, Copy, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "snake_case")]
pub enum AndroidPlayerEngine {
    #[default]
    Auto,
    Mpvkit,
    Exoplayer,
}

fn default_completion_mode() -> String {
    "percent".into()
}

fn default_skip_mode() -> String {
    "button".into()
}

fn default_seek_step_secs() -> u16 {
    10
}

fn default_long_press_speed_x100() -> u16 {
    200
}

fn default_playback_speed_x100() -> u16 {
    100
}

fn default_aspect_ratio() -> String {
    "fit".into()
}

fn default_auto_str() -> String {
    "auto".into()
}

fn default_mobile_max_res() -> String {
    "1080".into()
}

fn default_external_player() -> String {
    "internal".into()
}

fn default_buffer_profile() -> String {
    "balanced".into()
}

fn default_audio_boost_pct() -> u16 {
    100
}

fn default_episode_check_interval_hours() -> u16 {
    6
}

fn default_quiet_hours_start() -> String {
    "23:00".into()
}

fn default_quiet_hours_end() -> String {
    "08:00".into()
}

/// Playback interaction, watched-threshold, Pro player, and notification preferences.
#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
#[serde(default, rename_all = "camelCase")]
pub struct PlaybackPreferences {
    #[serde(deserialize_with = "deserialize_or_default")]
    pub click_behavior: PlayClickBehavior,
    #[serde(deserialize_with = "deserialize_or_default")]
    pub android_player_engine: AndroidPlayerEngine,
    pub show_live_control_bar: bool,
    #[serde(default = "default_true")]
    pub auto_play_next: bool,
    pub auto_next_delay_secs: u16,
    #[serde(default = "default_completion_mode")]
    pub completion_mode: String,
    pub watched_threshold_percent: u8,
    pub completion_remaining_minutes: u16,
    pub auto_delete_watched_downloads: bool,
    #[serde(default = "default_true")]
    pub download_notifications_enabled: bool,
    #[serde(default = "default_true")]
    pub new_episode_notifications_enabled: bool,
    #[serde(default = "default_true")]
    pub update_notifications_enabled: bool,
    #[serde(default = "default_episode_check_interval_hours")]
    pub episode_check_interval_hours: u16,
    #[serde(default)]
    pub episode_check_wifi_only: bool,
    #[serde(default)]
    pub quiet_hours_enabled: bool,
    #[serde(default = "default_quiet_hours_start")]
    pub quiet_hours_start: String,
    #[serde(default = "default_quiet_hours_end")]
    pub quiet_hours_end: String,
    #[serde(default = "default_true")]
    pub save_offline_metadata: bool,
    pub natural_touchpad_scroll: bool,
    pub use_device_brightness: bool,
    #[serde(default)]
    pub default_audio_language: String,
    #[serde(default)]
    pub default_subtitle_language: String,
    #[serde(default = "default_true")]
    pub auto_enable_subtitles: bool,
    #[serde(default = "default_skip_mode")]
    pub skip_intro_mode: String,
    #[serde(default = "default_skip_mode")]
    pub skip_recap_mode: String,
    #[serde(default = "default_skip_mode")]
    pub skip_credits_mode: String,
    #[serde(default = "default_skip_mode")]
    pub skip_preview_mode: String,
    #[serde(default = "default_seek_step_secs")]
    pub seek_step_secs: u16,
    #[serde(default = "default_long_press_speed_x100")]
    pub long_press_speed_x100: u16,
    #[serde(default)]
    pub remember_playback_speed: bool,
    #[serde(default = "default_playback_speed_x100")]
    pub last_playback_speed_x100: u16,
    #[serde(default = "default_aspect_ratio")]
    pub default_aspect_ratio: String,
    #[serde(default = "default_auto_str")]
    pub wifi_max_resolution: String,
    #[serde(default = "default_mobile_max_res")]
    pub mobile_max_resolution: String,
    #[serde(default = "default_external_player")]
    pub external_player: String,
    #[serde(default = "default_true")]
    pub gesture_brightness: bool,
    #[serde(default = "default_true")]
    pub gesture_volume: bool,
    #[serde(default = "default_true")]
    pub gesture_seek: bool,
    #[serde(default = "default_true")]
    pub gesture_double_tap: bool,
    #[serde(default = "default_true")]
    pub gesture_pinch: bool,
    #[serde(default = "default_true")]
    pub auto_pip_enabled: bool,
    #[serde(default)]
    pub background_audio_enabled: bool,
    #[serde(default = "default_auto_str")]
    pub hw_decoding: String,
    #[serde(default = "default_buffer_profile")]
    pub buffer_profile: String,
    #[serde(default = "default_audio_boost_pct")]
    pub audio_boost_pct: u16,
    #[serde(default)]
    pub night_mode_drc: bool,
    #[serde(default)]
    pub audio_delay_ms: i32,
    #[serde(default)]
    pub audio_passthrough: bool,
    #[serde(default)]
    pub tv_frame_rate_matching: bool,
    #[serde(default = "default_true")]
    pub deinterlace_live_tv: bool,
}

impl Default for PlaybackPreferences {
    fn default() -> Self {
        Self {
            click_behavior: PlayClickBehavior::default(),
            android_player_engine: AndroidPlayerEngine::default(),
            show_live_control_bar: true,
            auto_play_next: true,
            auto_next_delay_secs: 10,
            completion_mode: default_completion_mode(),
            watched_threshold_percent: 90,
            completion_remaining_minutes: 2,
            auto_delete_watched_downloads: false,
            download_notifications_enabled: true,
            new_episode_notifications_enabled: true,
            update_notifications_enabled: true,
            episode_check_interval_hours: default_episode_check_interval_hours(),
            episode_check_wifi_only: false,
            quiet_hours_enabled: false,
            quiet_hours_start: default_quiet_hours_start(),
            quiet_hours_end: default_quiet_hours_end(),
            save_offline_metadata: true,
            natural_touchpad_scroll: false,
            use_device_brightness: false,
            default_audio_language: String::new(),
            default_subtitle_language: String::new(),
            auto_enable_subtitles: true,
            skip_intro_mode: default_skip_mode(),
            skip_recap_mode: default_skip_mode(),
            skip_credits_mode: default_skip_mode(),
            skip_preview_mode: default_skip_mode(),
            seek_step_secs: default_seek_step_secs(),
            long_press_speed_x100: default_long_press_speed_x100(),
            remember_playback_speed: false,
            last_playback_speed_x100: default_playback_speed_x100(),
            default_aspect_ratio: default_aspect_ratio(),
            wifi_max_resolution: default_auto_str(),
            mobile_max_resolution: default_mobile_max_res(),
            external_player: default_external_player(),
            gesture_brightness: true,
            gesture_volume: true,
            gesture_seek: true,
            gesture_double_tap: true,
            gesture_pinch: true,
            auto_pip_enabled: true,
            background_audio_enabled: false,
            hw_decoding: default_auto_str(),
            buffer_profile: default_buffer_profile(),
            audio_boost_pct: default_audio_boost_pct(),
            night_mode_drc: false,
            audio_delay_ms: 0,
            audio_passthrough: false,
            tv_frame_rate_matching: false,
            deinterlace_live_tv: true,
        }
    }
}

/// Subtitle outline/background rendering preset.
#[derive(Debug, Clone, Copy, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "snake_case")]
pub enum SubtitleOutlineStyle {
    #[default]
    Outline,
    Shadow,
    Box,
    None,
}

/// Customizable subtitle typography, color, backdrop, and placement settings.
#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
#[serde(default, rename_all = "camelCase")]
pub struct SubtitlePreferences {
    pub font_size_px: u8,
    pub font_family: String,
    pub text_color: String,
    pub background_color: String,
    pub background_opacity: u8,
    pub box_corner_radius_px: u8,
    pub box_padding_x_px: u8,
    pub box_padding_y_px: u8,
    #[serde(deserialize_with = "deserialize_or_default")]
    pub outline_style: SubtitleOutlineStyle,
    pub outline_size_px: u8,
    pub outline_color: String,
    pub shadow_blur_px: u8,
    pub shadow_opacity: u8,
    pub letter_spacing_pct: i8,
    pub line_height_pct: u8,
    pub bottom_offset_px: u16,
    pub bold: bool,
}

impl Default for SubtitlePreferences {
    fn default() -> Self {
        Self {
            font_size_px: 28,
            font_family: "system-ui".into(),
            text_color: "#ffffff".into(),
            background_color: "#080a10".into(),
            background_opacity: 72,
            box_corner_radius_px: 8,
            box_padding_x_px: 12,
            box_padding_y_px: 6,
            outline_style: SubtitleOutlineStyle::Outline,
            outline_size_px: 2,
            outline_color: "#000000".into(),
            shadow_blur_px: 4,
            shadow_opacity: 80,
            letter_spacing_pct: 0,
            line_height_pct: 125,
            bottom_offset_px: 56,
            bold: false,
        }
    }
}

/// Power-user CSS customization preferences.
#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(default, rename_all = "camelCase")]
pub struct AdvancedUiPreferences {
    pub custom_css_enabled: bool,
    pub custom_css: String,
}

/// Visual layout preset for the Live TV directory.
#[derive(Debug, Clone, Copy, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "snake_case")]
pub enum LiveTvViewMode {
    #[default]
    Grid,
    CompactList,
    ShowcaseTiles,
    GuideRows,
    LogoWall,
    SplitDirectory,
}

/// Logo frame style on Live TV channel cards.
#[derive(Debug, Clone, Copy, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "snake_case")]
pub enum LiveTvLogoStyle {
    #[default]
    Rounded,
    Circle,
    Square,
    Plain,
}

/// Card aspect ratio preset for Live TV grid/tile cards.
#[derive(Debug, Clone, Copy, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "snake_case")]
pub enum LiveTvCardAspect {
    #[default]
    Auto,
    Square,
    #[serde(rename = "wide_16x9")]
    Wide16x9,
    #[serde(rename = "classic_4x3")]
    Classic4x3,
}

/// Persisted favorite Live TV plugin channel stored on-device.
#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct FavoriteLiveChannel {
    pub plugin_id: String,
    pub native_id: String,
    pub title: String,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub poster: Option<String>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub section_title: Option<String>,
}

/// Live TV plugins, view appearance, favorites, and per-plugin category section ordering preferences.
#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
#[serde(default, rename_all = "camelCase")]
pub struct LiveTvPreferences {
    pub plugin_order: Vec<String>,
    pub section_order_by_plugin: BTreeMap<String, Vec<String>>,
    pub favorite_channels: Vec<FavoriteLiveChannel>,
    #[serde(deserialize_with = "deserialize_or_default")]
    pub view_mode: LiveTvViewMode,
    #[serde(deserialize_with = "deserialize_or_default")]
    pub density: UiDensity,
    pub columns: Option<u8>,
    pub show_logos: bool,
    pub show_categories: bool,
    #[serde(deserialize_with = "deserialize_or_default")]
    pub logo_style: LiveTvLogoStyle,
    #[serde(deserialize_with = "deserialize_or_default")]
    pub card_aspect: LiveTvCardAspect,
    pub show_channel_numbers: bool,
    pub show_favorites_bar: bool,
    pub show_section_headers: bool,
    pub show_action_buttons: bool,
    pub favorites_only: bool,
    pub plugin_favorites_only: bool,
    pub title_lines: u8,
}

impl Default for LiveTvPreferences {
    fn default() -> Self {
        Self {
            plugin_order: Vec::new(),
            section_order_by_plugin: BTreeMap::new(),
            favorite_channels: Vec::new(),
            view_mode: LiveTvViewMode::default(),
            density: UiDensity::default(),
            columns: None,
            show_logos: true,
            show_categories: true,
            logo_style: LiveTvLogoStyle::default(),
            card_aspect: LiveTvCardAspect::default(),
            show_channel_numbers: true,
            show_favorites_bar: true,
            show_section_headers: true,
            show_action_buttons: true,
            favorites_only: false,
            plugin_favorites_only: false,
            title_lines: 1,
        }
    }
}

/// Visual customization preferences for Continue Watching cards across platforms.
#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
#[serde(default, rename_all = "camelCase")]
pub struct ContinueWatchingStyle {
    /// `"landscape_backdrop"` | `"portrait_poster"` | `"compact_strip"`
    pub layout: String,
    /// `"small"` | `"medium"` | `"large"`
    pub card_size: String,
    /// `"thin_line"` | `"thick_bar"` | `"percent_badge"`
    pub progress_style: String,
    pub show_episode_code: bool,
    pub show_remaining_time: bool,
    pub show_plugin_badge: bool,
    pub show_quick_play_icon: bool,
}

impl Default for ContinueWatchingStyle {
    fn default() -> Self {
        Self {
            layout: "landscape_backdrop".into(),
            card_size: "medium".into(),
            progress_style: "thin_line".into(),
            show_episode_code: true,
            show_remaining_time: true,
            show_plugin_badge: true,
            show_quick_play_icon: true,
        }
    }
}

/// Dual-subtitle configuration for simultaneous primary + secondary subtitle display.
#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
#[serde(default, rename_all = "camelCase")]
pub struct DualSubtitlePreferences {
    pub enabled: bool,
    /// `"bottom"` | `"top"`
    pub primary_position: String,
    /// `"top"` | `"bottom_stacked"`
    pub secondary_position: String,
    /// Secondary subtitle font size percentage relative to primary (`60..=140`).
    pub secondary_font_scale_pct: u8,
    pub secondary_text_color: String,
    pub secondary_background_opacity: u8,
}

impl Default for DualSubtitlePreferences {
    fn default() -> Self {
        Self {
            enabled: false,
            primary_position: "bottom".into(),
            secondary_position: "top".into(),
            secondary_font_scale_pct: 88,
            secondary_text_color: "#f9e2af".into(),
            secondary_background_opacity: 68,
        }
    }
}

fn default_true() -> bool {
    true
}

/// Toggleable visual blocks on the editorial Discover screen.
#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
#[serde(default, rename_all = "camelCase")]
pub struct DiscoverPreferences {
    #[serde(default = "default_true")]
    pub show_spotlight: bool,
    #[serde(default = "default_true")]
    pub show_bento: bool,
    #[serde(default = "default_true")]
    pub show_top10: bool,
    #[serde(default = "default_true")]
    pub show_catalog_mosaics: bool,
    #[serde(default = "default_true")]
    pub show_roulette: bool,
    #[serde(default = "default_true")]
    pub show_plugin_widgets: bool,
    #[serde(default = "default_true")]
    pub show_in_nav: bool,
}

impl Default for DiscoverPreferences {
    fn default() -> Self {
        Self {
            show_spotlight: true,
            show_bento: true,
            show_top10: true,
            show_catalog_mosaics: true,
            show_roulette: true,
            show_plugin_widgets: true,
            show_in_nav: true,
        }
    }
}

/// Automatic cross-source stream aggregation & `Titles Container` search integration settings.
#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
#[serde(default, rename_all = "camelCase")]
pub struct CrossSourcePreferences {
    /// Automatically include verified/strict-matched streams from other enabled plugins.
    #[serde(default = "default_true")]
    pub enabled: bool,
    /// Run lightweight background search pre-matching when opening a Details page (short RAM TTL).
    #[serde(default = "default_true")]
    pub pre_match_on_details: bool,
    /// Pin `Titles Container` to the top of Search results when no custom search order overrides it.
    #[serde(default = "default_true")]
    pub pin_titles_container_first: bool,
    /// Per-plugin override for `TitlesIntegrationMode` (`auto` | `merge` | `standalone` | `exclude`).
    #[serde(default)]
    pub plugin_overrides: BTreeMap<String, TitlesIntegrationMode>,
    /// Plugin IDs explicitly opted out of automatic cross-source stream aggregation.
    #[serde(default)]
    pub disabled_plugin_ids: Vec<String>,
}

impl Default for CrossSourcePreferences {
    fn default() -> Self {
        Self {
            enabled: true,
            pre_match_on_details: true,
            pin_titles_container_first: true,
            plugin_overrides: BTreeMap::new(),
            disabled_plugin_ids: Vec::new(),
        }
    }
}

/// Declarative, portable UI customization configuration backed by SQLite `settings`.
#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
#[serde(default, rename_all = "camelCase")]
pub struct UiPreferences {
    pub shell: ShellPreferences,
    pub home: HomePreferences,
    pub cards: CardPreferences,
    pub details: DetailsPreferences,
    pub playback: PlaybackPreferences,
    pub subtitles: SubtitlePreferences,
    pub advanced: AdvancedUiPreferences,
    pub live_tv: LiveTvPreferences,
    pub continue_watching_style: ContinueWatchingStyle,
    pub dual_subtitle: DualSubtitlePreferences,
    pub discover: DiscoverPreferences,
    pub cross_source: CrossSourcePreferences,
    pub search_history: Vec<String>,
    pub search_plugin_order: Vec<String>,
    pub search_excluded_plugin_ids: Vec<String>,
    #[serde(default = "default_true")]
    pub show_search_trends: bool,
}

impl Default for UiPreferences {
    fn default() -> Self {
        Self {
            shell: ShellPreferences::default(),
            home: HomePreferences::default(),
            cards: CardPreferences::default(),
            details: DetailsPreferences::default(),
            playback: PlaybackPreferences::default(),
            subtitles: SubtitlePreferences::default(),
            advanced: AdvancedUiPreferences::default(),
            live_tv: LiveTvPreferences::default(),
            continue_watching_style: ContinueWatchingStyle::default(),
            dual_subtitle: DualSubtitlePreferences::default(),
            discover: DiscoverPreferences::default(),
            cross_source: CrossSourcePreferences::default(),
            search_history: Vec::new(),
            search_plugin_order: Vec::new(),
            search_excluded_plugin_ids: Vec::new(),
            show_search_trends: true,
        }
    }
}

impl UiPreferences {
    /// Parses `UiPreferences` resiliently from JSON so invalid or unknown fields inside
    /// a single subsection cannot wipe unrelated user settings across upgrades.
    /// Malformed JSON syntax still returns `Err`.
    pub fn from_json_tolerant(raw: &str) -> Result<Self, serde_json::Error> {
        let value: serde_json::Value = serde_json::from_str(raw)?;
        if let Ok(full) = serde_json::from_value::<Self>(value.clone()) {
            return Ok(full);
        }
        let mut prefs = Self::default();
        if let Some(obj) = value.as_object() {
            if let Some(v) = obj.get("shell")
                && let Ok(parsed) = serde_json::from_value::<ShellPreferences>(v.clone())
            {
                prefs.shell = parsed;
            }
            if let Some(v) = obj.get("home")
                && let Ok(parsed) = serde_json::from_value::<HomePreferences>(v.clone())
            {
                prefs.home = parsed;
            }
            if let Some(v) = obj.get("cards")
                && let Ok(parsed) = serde_json::from_value::<CardPreferences>(v.clone())
            {
                prefs.cards = parsed;
            }
            if let Some(v) = obj.get("details")
                && let Ok(parsed) = serde_json::from_value::<DetailsPreferences>(v.clone())
            {
                prefs.details = parsed;
            }
            if let Some(v) = obj.get("playback")
                && let Ok(parsed) = serde_json::from_value::<PlaybackPreferences>(v.clone())
            {
                prefs.playback = parsed;
            }
            if let Some(v) = obj.get("subtitles")
                && let Ok(parsed) = serde_json::from_value::<SubtitlePreferences>(v.clone())
            {
                prefs.subtitles = parsed;
            }
            if let Some(v) = obj.get("advanced")
                && let Ok(parsed) = serde_json::from_value::<AdvancedUiPreferences>(v.clone())
            {
                prefs.advanced = parsed;
            }
            if let Some(v) = obj.get("liveTv")
                && let Ok(parsed) = serde_json::from_value::<LiveTvPreferences>(v.clone())
            {
                prefs.live_tv = parsed;
            }
            if let Some(v) = obj.get("continueWatchingStyle")
                && let Ok(parsed) = serde_json::from_value::<ContinueWatchingStyle>(v.clone())
            {
                prefs.continue_watching_style = parsed;
            }
            if let Some(v) = obj.get("dualSubtitle")
                && let Ok(parsed) = serde_json::from_value::<DualSubtitlePreferences>(v.clone())
            {
                prefs.dual_subtitle = parsed;
            }
            if let Some(v) = obj.get("searchHistory")
                && let Ok(parsed) = serde_json::from_value::<Vec<String>>(v.clone())
            {
                prefs.search_history = parsed;
            }
            if let Some(v) = obj.get("searchPluginOrder")
                && let Ok(parsed) = serde_json::from_value::<Vec<String>>(v.clone())
            {
                prefs.search_plugin_order = parsed;
            }
            if let Some(v) = obj.get("searchExcludedPluginIds")
                && let Ok(parsed) = serde_json::from_value::<Vec<String>>(v.clone())
            {
                prefs.search_excluded_plugin_ids = parsed;
            }
            if let Some(v) = obj.get("showSearchTrends")
                && let Ok(parsed) = serde_json::from_value::<bool>(v.clone())
            {
                prefs.show_search_trends = parsed;
            }
            if let Some(v) = obj.get("discover")
                && let Ok(parsed) = serde_json::from_value::<DiscoverPreferences>(v.clone())
            {
                prefs.discover = parsed;
            }
            if let Some(v) = obj.get("crossSource")
                && let Ok(parsed) = serde_json::from_value::<CrossSourcePreferences>(v.clone())
            {
                prefs.cross_source = parsed;
            }
        }
        Ok(prefs)
    }
}

#[cfg(test)]
mod tests {
    use super::{NavLayout, PlayClickBehavior, ThemeSpec, UiPreferences};
    use crate::VesselError;

    #[test]
    fn validates_default_catppuccin_mocha_theme() {
        let theme = ThemeSpec::default();
        theme.validate().expect("default theme should be valid");
        assert_eq!(theme.id, "catppuccin-mocha");
        assert!(theme.is_dark);
        assert_eq!(theme.colors.accent, "#cba6f7");

        let mut bad = theme;
        bad.id = "  ".into();
        assert_eq!(
            bad.validate(),
            Err(VesselError::InvalidInput(
                "theme id and name cannot be empty".into()
            ))
        );
    }

    #[test]
    fn merges_partial_ui_preferences_with_defaults() {
        let partial = r#"{
            "shell": { "layout": "collapsed_rail" },
            "details": { "hideEpisodeThumbnails": true },
            "playback": { "clickBehavior": "always_ask_source" }
        }"#;

        let prefs: UiPreferences =
            serde_json::from_str(partial).expect("parse partial UiPreferences");
        assert_eq!(prefs.shell.layout, NavLayout::CollapsedRail);
        assert_eq!(prefs.shell.font_scale_percent, 100);
        assert!(prefs.details.hide_episode_thumbnails);
        assert!(!prefs.details.hide_episode_overviews);
        assert_eq!(
            prefs.playback.click_behavior,
            PlayClickBehavior::AlwaysAskSource
        );
        assert_eq!(prefs.playback.watched_threshold_percent, 90);
        assert!(prefs.cards.blur_nsfw_posters);
        assert!(prefs.live_tv.show_logos);
        assert!(prefs.live_tv.show_categories);
        assert_eq!(prefs.live_tv.view_mode, super::LiveTvViewMode::Grid);
        assert_eq!(prefs.shell.tv_nav_layout, super::TvNavLayout::CollapsedRail);
        assert_eq!(prefs.shell.start_tab, super::StartupTab::Home);
        assert!(prefs.home.hero_auto_play_trailer);
        assert_eq!(
            prefs.home.section_view_mode,
            super::HomeSectionViewMode::Rail
        );
        assert_eq!(prefs.cards.scale_percent, 100);
        assert!(prefs.details.auto_play_trailer);
        assert!(prefs.home.catalog_order.is_empty());
        assert!(prefs.live_tv.show_favorites_bar);
        assert!(prefs.live_tv.show_section_headers);
        assert!(prefs.live_tv.show_channel_numbers);
        assert_eq!(prefs.live_tv.title_lines, 1);

        let unknown_enum = r#"{
            "shell": { "tvNavLayout": "future_layout", "startTab": "future_tab", "fontScalePercent": 115 },
            "cards": { "aspectRatio": "future_ratio", "scalePercent": 125 }
        }"#;
        let resilient: UiPreferences =
            serde_json::from_str(unknown_enum).expect("unknown enum must fall back safely");
        assert_eq!(
            resilient.shell.tv_nav_layout,
            super::TvNavLayout::CollapsedRail
        );
        assert_eq!(resilient.shell.start_tab, super::StartupTab::Home);
        assert_eq!(resilient.shell.font_scale_percent, 115);
        assert_eq!(
            resilient.cards.aspect_ratio,
            super::CardAspectRatio::Poster2x3
        );
        assert_eq!(resilient.cards.scale_percent, 125);
    }

    #[test]
    fn round_trips_new_tv_nav_catalog_order_and_live_tv_modes() {
        let raw = r#"{
            "shell": { "tvNavLayout": "pinned_sidebar", "navPosition": "right" },
            "home": { "catalogOrder": ["anizium::latest", "diziwatch::popular"] },
            "liveTv": {
                "viewMode": "guide_rows",
                "logoStyle": "circle",
                "cardAspect": "wide_16x9",
                "showChannelNumbers": false,
                "showFavoritesBar": false,
                "showSectionHeaders": false,
                "showActionButtons": false,
                "titleLines": 2
            }
        }"#;
        let parsed: UiPreferences = serde_json::from_str(raw).expect("parse extended ui prefs");
        assert_eq!(
            parsed.shell.tv_nav_layout,
            super::TvNavLayout::PinnedSidebar
        );
        assert_eq!(parsed.shell.nav_position, super::NavPosition::Right);
        assert_eq!(
            parsed.home.catalog_order,
            vec!["anizium::latest", "diziwatch::popular"]
        );
        assert_eq!(parsed.live_tv.view_mode, super::LiveTvViewMode::GuideRows);
        assert_eq!(parsed.live_tv.logo_style, super::LiveTvLogoStyle::Circle);
        assert_eq!(
            parsed.live_tv.card_aspect,
            super::LiveTvCardAspect::Wide16x9
        );
        assert!(!parsed.live_tv.show_channel_numbers);
        assert!(!parsed.live_tv.show_favorites_bar);
        assert!(!parsed.live_tv.show_section_headers);
        assert!(!parsed.live_tv.show_action_buttons);
        assert_eq!(parsed.live_tv.title_lines, 2);
    }

    #[test]
    fn round_trips_live_tv_preferences_and_favorites() {
        let raw = r#"{
            "liveTv": {
                "pluginOrder": ["anthology_spor"],
                "viewMode": "compact_list",
                "density": "compact",
                "columns": 3,
                "showLogos": false,
                "showCategories": true,
                "favoriteChannels": [
                    {
                        "pluginId": "anthology_spor",
                        "nativeId": "tv:1",
                        "title": "Sports 1",
                        "sectionTitle": "Spor"
                    }
                ]
            }
        }"#;
        let parsed: UiPreferences = serde_json::from_str(raw).expect("parse liveTv prefs");
        assert_eq!(parsed.live_tv.plugin_order, vec!["anthology_spor"]);
        assert_eq!(parsed.live_tv.view_mode, super::LiveTvViewMode::CompactList);
        assert_eq!(parsed.live_tv.density, super::UiDensity::Compact);
        assert_eq!(parsed.live_tv.columns, Some(3));
        assert!(!parsed.live_tv.show_logos);
        assert_eq!(parsed.live_tv.favorite_channels.len(), 1);
        assert_eq!(parsed.live_tv.favorite_channels[0].title, "Sports 1");
    }

    #[test]
    fn round_trips_card_aspect_ratio_canonical_and_legacy_names() {
        use super::CardAspectRatio;

        let wide: UiPreferences =
            serde_json::from_str(r#"{"cards":{"aspectRatio":"wide_16x9"}}"#).expect("wide_16x9");
        assert_eq!(wide.cards.aspect_ratio, CardAspectRatio::Wide16x9);
        let serialized = serde_json::to_string(&wide.cards.aspect_ratio).expect("serialize");
        assert_eq!(serialized, r#""wide_16x9""#);

        let legacy: UiPreferences = serde_json::from_str(r#"{"cards":{"aspectRatio":"wide16x9"}}"#)
            .expect("legacy wide16x9");
        assert_eq!(legacy.cards.aspect_ratio, CardAspectRatio::Wide16x9);

        let poster: UiPreferences =
            serde_json::from_str(r#"{"cards":{"aspectRatio":"poster_2x3"}}"#).expect("poster_2x3");
        assert_eq!(poster.cards.aspect_ratio, CardAspectRatio::Poster2x3);
        assert_eq!(
            serde_json::to_string(&poster.cards.aspect_ratio).expect("serialize poster"),
            r#""poster_2x3""#
        );

        for (raw, expected) in [
            ("portrait_3x4", CardAspectRatio::Portrait3x4),
            ("portrait_4x5", CardAspectRatio::Portrait4x5),
            ("classic_4x3", CardAspectRatio::Classic4x3),
            ("cinema_21x9", CardAspectRatio::Cinema21x9),
            ("square", CardAspectRatio::Square),
        ] {
            let parsed: UiPreferences =
                serde_json::from_str(&format!(r#"{{"cards":{{"aspectRatio":"{raw}"}}}}"#))
                    .expect("parse extended ratio");
            assert_eq!(parsed.cards.aspect_ratio, expected);
        }
    }
}
