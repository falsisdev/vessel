//! Vessel Studio engine operations: workspace profiles, 12-col Bento blueprints,
//! Widget Store catalog, Declarative Plugin UI DSL execution, user themes,
//! Apple Shortcuts-style automation rules, and ephemeral LAN TV companion sync.

use std::net::UdpSocket;
use std::time::{Duration, SystemTime, UNIX_EPOCH};

use tokio::io::{AsyncReadExt, AsyncWriteExt};
use tokio::net::TcpListener;
use vessel_domain::{
    AutomationRule, PlayerProfile, PluginId, PluginUiModuleSurface, StudioPresetBundle,
    StudioScreenKind, StudioState, ThemeSpec, UiDslDocument, VesselError, VesselResult,
    WidgetCatalogEntry, WorkspaceProfile, builtin_core_widget_catalog,
};

use crate::VesselEngine;

const STUDIO_STATE_KEY: &str = "studio_state";
const STUDIO_RULES_KEY: &str = "studio_automation_rules";
const STUDIO_PLAYER_PROFILES_KEY: &str = "studio_player_profiles";
const STUDIO_USER_THEMES_KEY: &str = "studio_user_themes";

#[derive(Debug, Clone, serde::Serialize, serde::Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct CompanionShareOffer {
    pub url: String,
    pub pin: String,
    pub expires_secs: u64,
}

fn surface_to_screen(surface: PluginUiModuleSurface) -> StudioScreenKind {
    match surface {
        PluginUiModuleSurface::NavbarPage | PluginUiModuleSurface::NavbarPopover => {
            StudioScreenKind::Navbar
        }
        PluginUiModuleSurface::HomeWidget => StudioScreenKind::Home,
        PluginUiModuleSurface::DetailsWidget => StudioScreenKind::Details,
        PluginUiModuleSurface::LiveTvWidget => StudioScreenKind::LiveTv,
    }
}

fn detect_local_lan_ip() -> String {
    if let Ok(sock) = UdpSocket::bind("0.0.0.0:0")
        && sock.connect("8.8.8.8:80").is_ok()
        && let Ok(addr) = sock.local_addr()
    {
        return addr.ip().to_string();
    }
    "127.0.0.1".into()
}

fn random_six_digit_pin() -> String {
    let nanos = SystemTime::now()
        .duration_since(UNIX_EPOCH)
        .map(|d| d.as_nanos())
        .unwrap_or(123456);
    let pin = (nanos % 900_000) + 100_000;
    pin.to_string()
}

impl VesselEngine {
    /// Loads persistent `StudioState`, collapsing any legacy multi-profile list into a single
    /// standard layout configuration and stripping non-Studio screens (keeping only Home/Library/Search).
    pub async fn get_studio_state(&self) -> VesselResult<StudioState> {
        let Some(mut state) = self
            .storage
            .get_json_setting::<StudioState>(STUDIO_STATE_KEY)
            .await?
        else {
            return Ok(StudioState::default());
        };
        let mut active = state
            .profiles
            .iter()
            .find(|p| p.id == state.active_profile_id)
            .or_else(|| state.profiles.first())
            .cloned()
            .unwrap_or_default();
        let needs_collapse = state.profiles.len() != 1
            || active.id != "standard"
            || !active.mobile_blueprint.top_bar.tabs.is_empty();
        active.id = "standard".into();
        active.name = "Standard".into();
        active.is_builtin = true;
        // Strip Studio-only actions from mobile top bar, remove profile pill,
        // and ignore legacy pinned top-bar tabs so bottom-bar tabs (e.g. Search) stay put.
        active
            .mobile_blueprint
            .top_bar
            .actions
            .retain(|a| a != "studio");
        active.mobile_blueprint.top_bar.tabs.clear();
        active.mobile_blueprint.top_bar.show_profile_pill = false;
        // Scope Bento widgets strictly to Home, Library, Search
        let allowed = |s: StudioScreenKind| {
            matches!(
                s,
                StudioScreenKind::Home | StudioScreenKind::Library | StudioScreenKind::Search
            )
        };
        active
            .desktop_blueprint
            .widgets
            .retain(|w| allowed(w.screen));
        active
            .mobile_blueprint
            .widgets
            .retain(|w| allowed(w.screen));
        active.tv_blueprint.widgets.retain(|w| allowed(w.screen));

        state.active_profile_id = "standard".into();
        state.profiles = vec![active];
        if needs_collapse {
            let _ = self
                .storage
                .set_json_setting(STUDIO_STATE_KEY, &state)
                .await;
        }
        Ok(state)
    }

    /// Saves `StudioState` atomically to SQLite settings (always enforcing single layout, no profiles).
    pub async fn save_studio_state(&self, mut state: StudioState) -> VesselResult<StudioState> {
        let mut active = state
            .profiles
            .iter()
            .find(|p| p.id == state.active_profile_id)
            .or_else(|| state.profiles.first())
            .cloned()
            .unwrap_or_default();
        active.id = "standard".into();
        active.name = "Standard".into();
        active.is_builtin = true;
        active
            .mobile_blueprint
            .top_bar
            .actions
            .retain(|a| a != "studio");
        active.mobile_blueprint.top_bar.tabs.clear();
        active.mobile_blueprint.top_bar.show_profile_pill = false;
        let allowed = |s: StudioScreenKind| {
            matches!(
                s,
                StudioScreenKind::Home | StudioScreenKind::Library | StudioScreenKind::Search
            )
        };
        active
            .desktop_blueprint
            .widgets
            .retain(|w| allowed(w.screen));
        active
            .mobile_blueprint
            .widgets
            .retain(|w| allowed(w.screen));
        active.tv_blueprint.widgets.retain(|w| allowed(w.screen));

        state.active_profile_id = "standard".into();
        state.profiles = vec![active];
        self.storage
            .set_json_setting(STUDIO_STATE_KEY, &state)
            .await?;
        self.trigger_auto_cloud_sync();
        Ok(state)
    }

    /// Switches active workspace profile and mirrors core shell preferences where appropriate.
    pub async fn activate_workspace_profile(&self, profile_id: &str) -> VesselResult<StudioState> {
        let mut state = self.get_studio_state().await?;
        if !state.profiles.iter().any(|p| p.id == profile_id) {
            return Err(VesselError::NotFound(format!(
                "workspace profile '{profile_id}'"
            )));
        }
        state.active_profile_id = profile_id.to_owned();
        self.storage
            .set_json_setting(STUDIO_STATE_KEY, &state)
            .await?;
        self.trigger_auto_cloud_sync();
        Ok(state)
    }

    /// Exports one workspace profile (+ optional theme + matching rules) as `.layout.vessel` JSON.
    pub async fn export_studio_preset(
        &self,
        profile_id: &str,
        theme: Option<ThemeSpec>,
    ) -> VesselResult<String> {
        let state = self.get_studio_state().await?;
        let profile = state
            .profiles
            .into_iter()
            .find(|p| p.id == profile_id)
            .ok_or_else(|| VesselError::NotFound(format!("workspace profile '{profile_id}'")))?;
        let rules = self.list_automation_rules().await.unwrap_or_default();
        let bundle = StudioPresetBundle {
            schema_version: 1,
            profile,
            theme,
            rules,
        };
        bundle.validate()?;
        serde_json::to_string_pretty(&bundle)
            .map_err(|err| VesselError::InvalidInput(format!("encode studio preset: {err}")))
    }

    /// Validates and imports a `.layout.vessel` / `.vessel-studio` bundle.
    pub async fn import_studio_preset(&self, raw_json: &str) -> VesselResult<StudioPresetBundle> {
        let bundle: StudioPresetBundle = serde_json::from_str(raw_json)
            .map_err(|err| VesselError::InvalidInput(format!("parse studio preset: {err}")))?;
        bundle.validate()?;

        if let Some(theme) = &bundle.theme {
            let _ = self.save_user_theme(theme.clone()).await;
        }
        let mut state = self.get_studio_state().await?;
        if let Some(slot) = state
            .profiles
            .iter_mut()
            .find(|p| p.id == bundle.profile.id)
        {
            *slot = bundle.profile.clone();
        } else {
            state.profiles.push(bundle.profile.clone());
        }
        state.active_profile_id = bundle.profile.id.clone();
        self.save_studio_state(state).await?;

        if !bundle.rules.is_empty() {
            let mut existing_rules = self.list_automation_rules().await.unwrap_or_default();
            for rule in &bundle.rules {
                if let Some(slot) = existing_rules.iter_mut().find(|r| r.id == rule.id) {
                    *slot = rule.clone();
                } else {
                    existing_rules.push(rule.clone());
                }
            }
            self.save_automation_rules(existing_rules).await?;
        }
        Ok(bundle)
    }

    pub async fn list_automation_rules(&self) -> VesselResult<Vec<AutomationRule>> {
        Ok(self
            .storage
            .get_json_setting::<Vec<AutomationRule>>(STUDIO_RULES_KEY)
            .await?
            .unwrap_or_default())
    }

    pub async fn save_automation_rules(&self, rules: Vec<AutomationRule>) -> VesselResult<()> {
        self.storage
            .set_json_setting(STUDIO_RULES_KEY, &rules)
            .await
    }

    pub async fn list_player_profiles(&self) -> VesselResult<Vec<PlayerProfile>> {
        Ok(self
            .storage
            .get_json_setting::<Vec<PlayerProfile>>(STUDIO_PLAYER_PROFILES_KEY)
            .await?
            .unwrap_or_default())
    }

    pub async fn save_player_profiles(&self, profiles: Vec<PlayerProfile>) -> VesselResult<()> {
        self.storage
            .set_json_setting(STUDIO_PLAYER_PROFILES_KEY, &profiles)
            .await
    }

    pub async fn list_user_themes(&self) -> VesselResult<Vec<ThemeSpec>> {
        Ok(self
            .storage
            .get_json_setting::<Vec<ThemeSpec>>(STUDIO_USER_THEMES_KEY)
            .await?
            .unwrap_or_default())
    }

    pub async fn save_user_theme(&self, spec: ThemeSpec) -> VesselResult<ThemeSpec> {
        spec.validate()?;
        let mut list = self.list_user_themes().await?;
        if let Some(slot) = list.iter_mut().find(|t| t.id == spec.id) {
            *slot = spec.clone();
        } else {
            list.push(spec.clone());
        }
        self.storage
            .set_json_setting(STUDIO_USER_THEMES_KEY, &list)
            .await?;
        Ok(spec)
    }

    pub async fn delete_user_theme(&self, theme_id: &str) -> VesselResult<()> {
        let mut list = self.list_user_themes().await?;
        list.retain(|t| t.id != theme_id);
        self.storage
            .set_json_setting(STUDIO_USER_THEMES_KEY, &list)
            .await
    }

    /// Aggregates built-in Vessel Studio widgets + `uiModules` advertised by installed plugins.
    pub async fn list_widget_catalog(&self) -> VesselResult<Vec<WidgetCatalogEntry>> {
        let mut catalog = builtin_core_widget_catalog();
        let plugins = self.storage.list_plugins().await?;
        for stored in plugins.into_iter().filter(|p| p.enabled) {
            for decl in &stored.manifest.ui_modules {
                let screen = surface_to_screen(decl.surface);
                if !matches!(
                    screen,
                    StudioScreenKind::Home | StudioScreenKind::Library | StudioScreenKind::Search
                ) {
                    continue;
                }
                catalog.push(WidgetCatalogEntry {
                    widget_id: format!("plugin:{}:{}", stored.manifest.id, decl.id),
                    source: "plugin".into(),
                    plugin_id: Some(stored.manifest.id.to_string()),
                    module_id: Some(decl.id.clone()),
                    title: decl.title.clone(),
                    description: decl
                        .description
                        .clone()
                        .unwrap_or_else(|| stored.manifest.name.clone()),
                    category: "plugin".into(),
                    icon: decl.icon.clone().unwrap_or_else(|| "puzzle".into()),
                    supported_screens: vec![screen],
                    default_cols: decl.default_cols.clamp(3, 12),
                    min_cols: decl.min_cols.clamp(3, 12),
                    max_cols: decl.max_cols.clamp(3, 12),
                    default_height: decl.default_height.clone(),
                    resizable: decl.permissions.resizable,
                    configurable: decl.permissions.allow_style_override,
                    removable: decl.permissions.removable,
                });
            }
        }
        Ok(catalog)
    }

    /// Renders a plugin UI module using its warm/lazy QuickJS sandbox and validates DSL bounds.
    pub async fn render_plugin_ui_module(
        &self,
        plugin_id: &PluginId,
        module_id: &str,
        context: serde_json::Value,
    ) -> VesselResult<UiDslDocument> {
        let provider = self.pool.get_or_load(plugin_id).await?;
        provider.render_ui_module(module_id, &context).await
    }

    /// Dispatches an interactive DSL intent to the owning plugin sandbox.
    pub async fn dispatch_plugin_ui_action(
        &self,
        plugin_id: &PluginId,
        module_id: &str,
        action_id: &str,
        payload: serde_json::Value,
    ) -> VesselResult<serde_json::Value> {
        let provider = self.pool.get_or_load(plugin_id).await?;
        provider
            .on_ui_module_action(module_id, action_id, &payload)
            .await
    }

    /// Spins up a short-lived (180s) single-use PIN-protected LAN endpoint so Desktop/Mobile
    /// can push a TV blueprint straight to Android TV via QR or PIN entry.
    pub async fn publish_companion_tv_blueprint(
        &self,
        profile_id: &str,
    ) -> VesselResult<CompanionShareOffer> {
        let state = self.get_studio_state().await?;
        let profile = state
            .profiles
            .into_iter()
            .find(|p| p.id == profile_id)
            .ok_or_else(|| VesselError::NotFound(format!("workspace profile '{profile_id}'")))?;
        let payload_json = serde_json::to_string(&profile)
            .map_err(|err| VesselError::InvalidInput(format!("encode tv companion: {err}")))?;

        let listener = TcpListener::bind("0.0.0.0:0")
            .await
            .map_err(|err| VesselError::Network(format!("bind lan companion listener: {err}")))?;
        let port = listener
            .local_addr()
            .map_err(|err| VesselError::Network(format!("read local addr: {err}")))?
            .port();
        let ip = detect_local_lan_ip();
        let pin = random_six_digit_pin();
        let url = format!("http://{ip}:{port}/companion/tv/{pin}");
        let expected_path = format!("/companion/tv/{pin}");

        tokio::spawn(async move {
            let deadline = tokio::time::sleep(Duration::from_secs(180));
            tokio::pin!(deadline);
            loop {
                tokio::select! {
                    _ = &mut deadline => break,
                    accepted = listener.accept() => {
                        let Ok((mut stream, _)) = accepted else { break };
                        let mut buf = [0u8; 2048];
                        let n = stream.read(&mut buf).await.unwrap_or(0);
                        let req_text = String::from_utf8_lossy(&buf[..n]);
                        let first_line = req_text.lines().next().unwrap_or("");
                        let path = first_line.split_whitespace().nth(1).unwrap_or("");
                        if path == expected_path {
                            let body = payload_json.as_bytes();
                            let header = format!(
                                "HTTP/1.1 200 OK\r\nContent-Type: application/json\r\nContent-Length: {}\r\nAccess-Control-Allow-Origin: *\r\nConnection: close\r\n\r\n",
                                body.len()
                            );
                            let _ = stream.write_all(header.as_bytes()).await;
                            let _ = stream.write_all(body).await;
                            let _ = stream.flush().await;
                            break;
                        } else {
                            let _ = stream
                                .write_all(b"HTTP/1.1 404 Not Found\r\nContent-Length: 0\r\nConnection: close\r\n\r\n")
                                .await;
                        }
                    }
                }
            }
        });

        Ok(CompanionShareOffer {
            url,
            pin,
            expires_secs: 180,
        })
    }

    /// Fetches a TV blueprint pushed from Desktop/Mobile over LAN and applies its `tv_blueprint`.
    pub async fn fetch_companion_tv_blueprint(&self, url: &str) -> VesselResult<WorkspaceProfile> {
        let trimmed = url.trim();
        if !(trimmed.starts_with("http://") || trimmed.starts_with("https://")) {
            return Err(VesselError::InvalidInput(
                "companion blueprint URL must start with http:// or https://".into(),
            ));
        }
        let client = vessel_domain::http_client_builder()
            .timeout(Duration::from_secs(10))
            .build()
            .map_err(|err| VesselError::Network(format!("build companion client: {err}")))?;
        let resp = client
            .get(trimmed)
            .send()
            .await
            .map_err(|err| VesselError::Network(format!("fetch companion blueprint: {err}")))?;
        if !resp.status().is_success() {
            return Err(VesselError::Network(format!(
                "companion server returned HTTP {}",
                resp.status()
            )));
        }
        let incoming: WorkspaceProfile = resp
            .json()
            .await
            .map_err(|err| VesselError::InvalidInput(format!("decode companion profile: {err}")))?;

        let mut state = self.get_studio_state().await?;
        if let Some(slot) = state.profiles.iter_mut().find(|p| p.id == incoming.id) {
            *slot = incoming.clone();
        } else {
            state.profiles.push(incoming.clone());
        }
        state.active_profile_id = incoming.id.clone();
        self.save_studio_state(state).await?;
        Ok(incoming)
    }
}
