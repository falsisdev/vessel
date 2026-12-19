//! Isolated Tauri v2 WebView challenge resolver for macOS (WKWebView), Windows (WebView2), and Linux (WebKitGTK).
//!
//! External verification windows use labels prefixed with `cf-verify-`, which do NOT match
//! `capabilities/default.json` (`"windows": ["main"]`), so untrusted pages have zero Tauri IPC access.

use std::sync::atomic::{AtomicBool, AtomicU64, Ordering};
use std::sync::{Arc, Mutex};
use std::time::{Duration, Instant};

use async_trait::async_trait;
use base64::Engine as _;
use tauri::webview::{NewWindowResponse, WebviewWindowBuilder};
use tauri::{AppHandle, Manager, WebviewUrl, WindowEvent};
use tokio::sync::oneshot;
use url::Url;
use vessel_domain::{
    ChallengeResolver, DomainSession, VesselError, VesselResult, WebViewFetchOutcome,
    normalize_session_host,
};
use vessel_plugin_rt::{DEFAULT_SESSION_TTL_SECS, build_domain_session};

static WINDOW_COUNTER: AtomicU64 = AtomicU64::new(1);
const MAX_TRANSFER_BYTES: usize = 2 * 1024 * 1024;
const CHUNK_PREFIX: &str = "__VESSEL_WV_C__";
const UA_PREFIX: &str = "__VESSEL_WV_UA__";
const TITLE_CHALLENGE_MARKERS: &[&str] = &[
    "just a moment",
    "bir dakika",
    "attention required",
    "checking your browser",
    "ddos-guard",
];

fn next_window_label() -> String {
    let id = WINDOW_COUNTER.fetch_add(1, Ordering::Relaxed);
    let nanos = std::time::SystemTime::now()
        .duration_since(std::time::UNIX_EPOCH)
        .map(|d| d.subsec_nanos())
        .unwrap_or(0);
    format!("cf-verify-{id}-{nanos}")
}

fn is_challenge_title(title: &str) -> bool {
    let lower = title.trim().to_ascii_lowercase();
    TITLE_CHALLENGE_MARKERS.iter().any(|m| lower.contains(m))
}

/// Returns the last two labels for standard domain matching (e.g. `sub.example.com` -> `example.com`).
fn parent_domain_suffix(host: &str) -> String {
    let clean = normalize_session_host(host);
    let parts: Vec<&str> = clean.split('.').collect();
    if parts.len() >= 2 {
        format!("{}.{}", parts[parts.len() - 2], parts[parts.len() - 1])
    } else {
        clean
    }
}

fn is_allowed_navigation(target: &Url, allowed_suffix: &str) -> bool {
    match target.scheme() {
        "about" | "data" | "blob" => return true,
        "http" | "https" => {}
        _ => return false,
    }
    let Some(raw_host) = target.host_str() else {
        return false;
    };
    let host = normalize_session_host(raw_host);
    host == allowed_suffix
        || host.ends_with(&format!(".{allowed_suffix}"))
        || host == "cloudflare.com"
        || host.ends_with(".cloudflare.com")
        || host.ends_with(".cloudflareinsights.com")
}

fn read_cookie_header(window: &tauri::WebviewWindow, url: &Url) -> (String, bool) {
    let Ok(cookies) = window.cookies_for_url(url.clone()) else {
        return (String::new(), false);
    };
    let mut has_cf_clearance = false;
    let mut pairs = Vec::with_capacity(cookies.len());
    for cookie in cookies {
        let name = cookie.name().trim();
        let value = cookie.value().trim();
        if name.eq_ignore_ascii_case("cf_clearance") && !value.is_empty() {
            has_cf_clearance = true;
        }
        if !name.is_empty() {
            pairs.push(format!("{name}={value}"));
        }
    }
    (pairs.join("; "), has_cf_clearance)
}

struct WindowDestroyGuard {
    app: AppHandle,
    label: String,
    destroyed: bool,
}

impl WindowDestroyGuard {
    fn destroy_now(&mut self) {
        if !self.destroyed {
            self.destroyed = true;
            if let Some(win) = self.app.get_webview_window(&self.label) {
                let _ = win.destroy();
            }
        }
    }
}

impl Drop for WindowDestroyGuard {
    fn drop(&mut self) {
        self.destroy_now();
    }
}

#[derive(Default)]
struct ChunkCollector {
    total: usize,
    parts: Vec<Option<String>>,
    received: usize,
    done: bool,
}

impl ChunkCollector {
    fn ingest_chunk(&mut self, payload: &str) -> Option<String> {
        if self.done {
            return None;
        }
        // Format: "<i>/<n>:<base64_slice>"
        let (meta, data) = payload.split_once(':')?;
        let (idx_str, total_str) = meta.split_once('/')?;
        let idx: usize = idx_str.parse().ok()?;
        let total: usize = total_str.parse().ok()?;
        if total == 0 || idx >= total || total > 512 {
            return None;
        }
        if self.total != total {
            self.total = total;
            self.parts = vec![None; total];
            self.received = 0;
        }
        if self.parts[idx].is_none() {
            self.parts[idx] = Some(data.to_owned());
            self.received += 1;
        }
        if self.received == self.total {
            self.done = true;
            let joined: String = self.parts.iter().filter_map(|p| p.as_deref()).collect();
            return Some(joined);
        }
        None
    }
}

fn decode_snapshot_b64(b64: &str) -> Option<(String, String, String, String)> {
    let bytes = base64::engine::general_purpose::STANDARD.decode(b64).ok()?;
    let val: serde_json::Value = serde_json::from_slice(&bytes).ok()?;
    let ua = val.get("ua")?.as_str()?.to_owned();
    let html = val.get("html")?.as_str()?.to_owned();
    let url = val.get("url")?.as_str()?.to_owned();
    let ct = val
        .get("ct")
        .and_then(|v| v.as_str())
        .unwrap_or("text/html")
        .to_owned();
    Some((ua, html, url, ct))
}

/// Platform `ChallengeResolver` backed by isolated Tauri v2 `WebviewWindow` instances.
pub struct TauriChallengeResolver {
    app: AppHandle,
    #[cfg(not(target_os = "macos"))]
    data_dir: Option<std::path::PathBuf>,
}

impl TauriChallengeResolver {
    pub fn new(app: AppHandle) -> Self {
        #[cfg(not(target_os = "macos"))]
        let data_dir = app
            .path()
            .app_cache_dir()
            .ok()
            .map(|dir| dir.join("cf_webview"));
        Self {
            app,
            #[cfg(not(target_os = "macos"))]
            data_dir,
        }
    }

    fn apply_isolation<'a, M: tauri::Manager<tauri::Wry>>(
        &self,
        mut builder: WebviewWindowBuilder<'a, tauri::Wry, M>,
    ) -> WebviewWindowBuilder<'a, tauri::Wry, M> {
        #[cfg(not(target_os = "macos"))]
        if let Some(ref dir) = self.data_dir {
            let _ = std::fs::create_dir_all(dir);
            builder = builder.data_directory(dir.clone());
        }
        #[cfg(target_os = "macos")]
        {
            // Dedicated 16-byte identifier isolates cookies/storage from the main Vessel UI window.
            builder = builder.data_store_identifier(*b"vessel_cf_verify");
        }
        builder
    }

    fn build_probe_script() -> String {
        let max_bytes = MAX_TRANSFER_BYTES;
        format!(
            r#"(function() {{
  try {{
    if (document.readyState !== 'complete') return;
    var t = (document.title || '').toLowerCase();
    var h = (document.documentElement && document.documentElement.outerHTML) || '';
    var hl = h.slice(0, 32768).toLowerCase();
    var inChallenge =
      t.indexOf('just a moment') !== -1 ||
      t.indexOf('bir dakika') !== -1 ||
      t.indexOf('attention required') !== -1 ||
      t.indexOf('checking your browser') !== -1 ||
      hl.indexOf('/cdn-cgi/challenge-platform/') !== -1 ||
      hl.indexOf('window._cf_chl_opt') !== -1 ||
      hl.indexOf('challenges.cloudflare.com/turnstile') !== -1 ||
      hl.indexOf('id="challenge-running"') !== -1 ||
      hl.indexOf('id="cf-challenge-running"') !== -1;
    if (inChallenge) return;
    if (window.__vesselSnapshotSent) return;
    window.__vesselSnapshotSent = true;
    var ct = (document.contentType || 'text/html');
    var payload = JSON.stringify({{
      ua: navigator.userAgent || '',
      url: String(location.href || ''),
      ct: ct,
      html: h.length > {max_bytes} ? h.slice(0, {max_bytes}) : h
    }});
    var bytes = new TextEncoder().encode(payload);
    var bin = '';
    for (var i = 0; i < bytes.length; i += 8192) {{
      bin += String.fromCharCode.apply(null, bytes.subarray(i, i + 8192));
    }}
    var b64 = btoa(bin);
    var chunkSize = 8192;
    var total = Math.max(1, Math.ceil(b64.length / chunkSize));
    for (var idx = 0; idx < total; idx++) {{
      document.title = '{CHUNK_PREFIX}' + idx + '/' + total + ':' + b64.slice(idx * chunkSize, (idx + 1) * chunkSize);
    }}
  }} catch (_) {{}}
}})();"#
        )
    }

    fn build_ua_script() -> String {
        format!(
            r#"(function() {{ try {{ document.title = '{UA_PREFIX}' + (navigator.userAgent || ''); }} catch (_) {{}} }})();"#
        )
    }
}

#[async_trait]
impl ChallengeResolver for TauriChallengeResolver {
    fn is_available(&self) -> bool {
        true
    }

    fn supports_interactive(&self) -> bool {
        true
    }

    async fn resolve_silent(
        &self,
        url: &str,
        timeout_ms: u64,
    ) -> VesselResult<WebViewFetchOutcome> {
        let parsed = Url::parse(url)
            .map_err(|err| VesselError::InvalidInput(format!("invalid WebView URL: {err}")))?;
        let target_host = normalize_session_host(parsed.host_str().unwrap_or_default());
        let allowed_suffix = parent_domain_suffix(&target_host);
        let label = next_window_label();

        let collector = Arc::new(Mutex::new(ChunkCollector::default()));
        let (done_tx, mut done_rx) = oneshot::channel::<(String, String, String, String)>();
        let done_tx = Arc::new(Mutex::new(Some(done_tx)));
        let collector_cb = Arc::clone(&collector);
        let done_tx_cb = Arc::clone(&done_tx);

        let builder =
            WebviewWindowBuilder::new(&self.app, &label, WebviewUrl::External(parsed.clone()))
                .title("Vessel Background Check")
                .visible(false)
                .focused(false)
                .skip_taskbar(true)
                .inner_size(1024.0, 720.0)
                .on_new_window(|_, _| NewWindowResponse::Deny)
                .on_download(|_, _| false)
                .on_navigation(move |nav_url| is_allowed_navigation(nav_url, &allowed_suffix))
                .on_document_title_changed(move |_win, title| {
                    if let Some(rest) = title.strip_prefix(CHUNK_PREFIX) {
                        let completed = collector_cb
                            .lock()
                            .ok()
                            .and_then(|mut c| c.ingest_chunk(rest));
                        if let Some(b64) = completed
                            && let Some(snapshot) = decode_snapshot_b64(&b64)
                            && let Some(tx) = done_tx_cb.lock().ok().and_then(|mut g| g.take())
                        {
                            let _ = tx.send(snapshot);
                        }
                    }
                });
        let window = self
            .apply_isolation(builder)
            .build()
            .map_err(|err| VesselError::Network(format!("create hidden webview: {err}")))?;

        let mut destroy_guard = WindowDestroyGuard {
            app: self.app.clone(),
            label,
            destroyed: false,
        };

        let deadline = Instant::now() + Duration::from_millis(timeout_ms.clamp(1_000, 15_000));
        let probe_script = Self::build_probe_script();

        loop {
            if let Ok(snapshot) = done_rx.try_recv() {
                let (ua, html, final_url, content_type) = snapshot;
                let (cookie_header, _) = read_cookie_header(&window, &parsed);
                let session =
                    build_domain_session(&target_host, cookie_header, ua, DEFAULT_SESSION_TTL_SECS);
                destroy_guard.destroy_now();
                return Ok(WebViewFetchOutcome::Solved {
                    session,
                    status: 200,
                    final_url,
                    body: html.into_bytes(),
                    content_type: Some(content_type),
                });
            }

            if Instant::now() >= deadline {
                destroy_guard.destroy_now();
                return Ok(WebViewFetchOutcome::NeedsInteractive);
            }

            let _ = window.eval(&probe_script);
            tokio::time::sleep(Duration::from_millis(300)).await;
        }
    }

    async fn resolve_interactive(&self, url: &str, timeout_ms: u64) -> VesselResult<DomainSession> {
        let parsed = Url::parse(url)
            .map_err(|err| VesselError::InvalidInput(format!("invalid WebView URL: {err}")))?;
        let target_host = normalize_session_host(parsed.host_str().unwrap_or_default());
        let allowed_suffix = parent_domain_suffix(&target_host);
        let label = next_window_label();

        let closed = Arc::new(AtomicBool::new(false));
        let last_title = Arc::new(Mutex::new(String::new()));
        let ua_state = Arc::new(Mutex::new(None::<String>));

        let last_title_cb = Arc::clone(&last_title);
        let ua_cb = Arc::clone(&ua_state);

        let builder =
            WebviewWindowBuilder::new(&self.app, &label, WebviewUrl::External(parsed.clone()))
                .title(format!("Vessel — Cloudflare Verification ({target_host})"))
                .visible(true)
                .focused(true)
                .center()
                .inner_size(520.0, 680.0)
                .on_new_window(|_, _| NewWindowResponse::Deny)
                .on_download(|_, _| false)
                .on_navigation(move |nav_url| is_allowed_navigation(nav_url, &allowed_suffix))
                .on_document_title_changed(move |_win, title| {
                    if let Some(ua) = title.strip_prefix(UA_PREFIX) {
                        if let Ok(mut g) = ua_cb.lock() {
                            *g = Some(ua.trim().to_owned());
                        }
                        return;
                    }
                    if let Ok(mut g) = last_title_cb.lock() {
                        *g = title;
                    }
                });
        let window = self
            .apply_isolation(builder)
            .build()
            .map_err(|err| VesselError::Network(format!("create verification webview: {err}")))?;

        let closed_ev = Arc::clone(&closed);
        window.on_window_event(move |event| {
            if matches!(
                event,
                WindowEvent::CloseRequested { .. } | WindowEvent::Destroyed
            ) {
                closed_ev.store(true, Ordering::Release);
            }
        });

        let mut destroy_guard = WindowDestroyGuard {
            app: self.app.clone(),
            label,
            destroyed: false,
        };

        let deadline = Instant::now() + Duration::from_millis(timeout_ms.clamp(5_000, 120_000));
        let start = Instant::now();
        let mut saw_challenge = false;
        let mut non_challenge_ticks = 0u32;

        loop {
            if closed.load(Ordering::Acquire) {
                destroy_guard.destroy_now();
                return Err(VesselError::Cancelled);
            }
            if Instant::now() >= deadline {
                destroy_guard.destroy_now();
                return Err(VesselError::Timeout);
            }

            let title = last_title.lock().map(|g| g.clone()).unwrap_or_default();
            if is_challenge_title(&title) {
                saw_challenge = true;
                non_challenge_ticks = 0;
            } else if !title.trim().is_empty() {
                non_challenge_ticks += 1;
            }

            let (cookie_header, has_cf_clearance) = read_cookie_header(&window, &parsed);
            let cleared_after_challenge =
                saw_challenge && non_challenge_ticks >= 3 && !is_challenge_title(&title);
            let ready_with_cookie =
                has_cf_clearance && start.elapsed() >= Duration::from_millis(1200);

            if ready_with_cookie || cleared_after_challenge {
                // Capture the exact platform WebView User-Agent before destroying the window.
                let _ = window.eval(Self::build_ua_script());
                for _ in 0..10 {
                    if ua_state.lock().ok().and_then(|g| g.clone()).is_some() {
                        break;
                    }
                    tokio::time::sleep(Duration::from_millis(50)).await;
                }
                let (final_cookies, _) = read_cookie_header(&window, &parsed);
                let final_ua = ua_state
                    .lock()
                    .ok()
                    .and_then(|g| g.clone())
                    .filter(|s| !s.is_empty())
                    .unwrap_or_else(|| {
                        "Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36".into()
                    });
                let cookies_to_store = if !final_cookies.is_empty() {
                    final_cookies
                } else {
                    cookie_header
                };
                destroy_guard.destroy_now();
                return Ok(build_domain_session(
                    &target_host,
                    cookies_to_store,
                    final_ua,
                    DEFAULT_SESSION_TTL_SECS,
                ));
            }

            tokio::time::sleep(Duration::from_millis(350)).await;
        }
    }

    async fn clear_cookies(&self) -> VesselResult<()> {
        let label = next_window_label();
        let blank = Url::parse("about:blank").expect("valid about:blank");
        let builder = WebviewWindowBuilder::new(&self.app, &label, WebviewUrl::External(blank))
            .visible(false)
            .focused(false)
            .skip_taskbar(true);
        if let Ok(win) = self.apply_isolation(builder).build() {
            let mut guard = WindowDestroyGuard {
                app: self.app.clone(),
                label,
                destroyed: false,
            };
            let _ = win.clear_all_browsing_data();
            guard.destroy_now();
        }
        #[cfg(not(target_os = "macos"))]
        if let Some(ref dir) = self.data_dir {
            let _ = std::fs::remove_dir_all(dir);
        }
        Ok(())
    }
}
