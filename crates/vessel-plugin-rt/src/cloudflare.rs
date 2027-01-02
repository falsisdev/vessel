//! Cloudflare challenge detection, cookie merging, and single-flight WebView coordination.

use std::collections::{BTreeMap, HashMap};
use std::sync::Arc;
use std::sync::atomic::{AtomicBool, Ordering};
use std::time::{Duration, SystemTime, UNIX_EPOCH};

use tokio::sync::{Mutex, RwLock, Semaphore, watch};
use vessel_domain::{
    ChallengeResolver, DomainSession, StoragePort, VesselError, VesselResult, WebViewFetchOutcome,
    normalize_session_host,
};

/// Default timeout for silent background Cloudflare challenge resolution (6 s).
pub const SILENT_CHALLENGE_TIMEOUT_MS: u64 = 6_000;
/// Upper timeout bound for explicit `{ webview: true }` JS-rendered fetches (15 s).
pub const WEBVIEW_FETCH_TIMEOUT_MS: u64 = 15_000;
/// Timeout for user-initiated visible interactive verification (120 s).
pub const INTERACTIVE_CHALLENGE_TIMEOUT_MS: u64 = 120_000;
/// Default persisted session TTL when cookie expiry metadata is unavailable (4 h).
pub const DEFAULT_SESSION_TTL_SECS: u64 = 4 * 60 * 60;
/// Maximum allowed TTL cap for persisted sessions (24 h).
pub const MAX_SESSION_TTL_SECS: u64 = 24 * 60 * 60;

const CHALLENGE_BODY_SCAN_LIMIT: usize = 32 * 1024;

const CHALLENGE_BODY_MARKERS: &[&str] = &[
    "/cdn-cgi/challenge-platform/",
    "window._cf_chl_opt",
    "challenges.cloudflare.com/turnstile",
    "id=\"challenge-running\"",
    "id=\"cf-challenge-running\"",
    "id='challenge-running'",
    "id='cf-challenge-running'",
    "<title>just a moment...</title>",
    "<title>bir dakika lütfen...</title>",
    "<title>attention required! | cloudflare</title>",
    "checking your browser before accessing",
];

/// Returns `true` when an HTTP response matches Cloudflare bot/challenge signatures.
pub fn is_cloudflare_challenge(
    status: u16,
    headers: &BTreeMap<String, String>,
    body: &[u8],
) -> bool {
    if let Some(mitigated) = headers.get("cf-mitigated")
        && mitigated.to_ascii_lowercase().contains("challenge")
    {
        return true;
    }

    if !matches!(status, 403 | 429 | 503) {
        return false;
    }

    let is_cf_server = headers
        .get("server")
        .is_some_and(|v| v.to_ascii_lowercase().contains("cloudflare"));
    let has_cf_ray = headers.contains_key("cf-ray");
    let has_cf_cookie = headers
        .get("set-cookie")
        .is_some_and(|v| v.to_ascii_lowercase().contains("__cf_bm"));

    if !(is_cf_server || has_cf_ray || has_cf_cookie) {
        return false;
    }

    let scan_len = body.len().min(CHALLENGE_BODY_SCAN_LIMIT);
    let snippet = String::from_utf8_lossy(&body[..scan_len]).to_ascii_lowercase();
    CHALLENGE_BODY_MARKERS
        .iter()
        .any(|marker| snippet.contains(marker))
}

/// Formats a `SystemTime` as canonical ISO-8601 UTC (`YYYY-MM-DDTHH:MM:SSZ`) without extra deps.
pub fn format_utc_iso8601(time: SystemTime) -> String {
    let secs = time
        .duration_since(UNIX_EPOCH)
        .map(|d| d.as_secs())
        .unwrap_or(0);
    let days = (secs / 86_400) as i64;
    let sod = secs % 86_400;
    let hour = sod / 3_600;
    let minute = (sod % 3_600) / 60;
    let second = sod % 60;

    // Howard Hinnant civil-from-days algorithm.
    let z = days + 719_468;
    let era = if z >= 0 { z } else { z - 146_096 } / 146_097;
    let doe = (z - era * 146_097) as u64;
    let yoe = (doe - doe / 1_460 + doe / 36_524 - doe / 146_096) / 365;
    let y = yoe as i64 + era * 400;
    let doy = doe - (365 * yoe + yoe / 4 - yoe / 100);
    let mp = (5 * doy + 2) / 153;
    let day = doy - (153 * mp + 2) / 5 + 1;
    let month = if mp < 10 { mp + 3 } else { mp - 9 };
    let year = if month <= 2 { y + 1 } else { y };

    format!("{year:04}-{month:02}-{day:02}T{hour:02}:{minute:02}:{second:02}Z")
}

/// Builds a `DomainSession` bounded to `DEFAULT_SESSION_TTL_SECS..=MAX_SESSION_TTL_SECS`.
pub fn build_domain_session(
    host: &str,
    cookie_header: String,
    user_agent: String,
    ttl_secs: u64,
) -> DomainSession {
    let now = SystemTime::now();
    let clamped_ttl = ttl_secs.clamp(60, MAX_SESSION_TTL_SECS);
    let expires = now + Duration::from_secs(clamped_ttl);
    DomainSession {
        host: normalize_session_host(host),
        cookie_header,
        user_agent,
        created_at: format_utc_iso8601(now),
        expires_at: format_utc_iso8601(expires),
    }
}

/// Merges session cookies into an existing `Cookie` header without overwriting caller-set keys.
pub fn merge_cookie_headers(existing: Option<&str>, session_cookies: &str) -> String {
    let session_clean = session_cookies.trim();
    let Some(existing_raw) = existing.map(str::trim).filter(|s| !s.is_empty()) else {
        return session_clean.to_owned();
    };
    if session_clean.is_empty() {
        return existing_raw.to_owned();
    }

    let mut pairs: Vec<(String, String)> = Vec::new();
    let mut keys: Vec<String> = Vec::new();

    for part in existing_raw.split(';') {
        let trimmed = part.trim();
        if let Some((k, v)) = trimmed.split_once('=') {
            let key = k.trim();
            if !key.is_empty() {
                keys.push(key.to_ascii_lowercase());
                pairs.push((key.to_owned(), v.trim().to_owned()));
            }
        }
    }

    for part in session_clean.split(';') {
        let trimmed = part.trim();
        if let Some((k, v)) = trimmed.split_once('=') {
            let key = k.trim();
            if !key.is_empty() && !keys.iter().any(|ek| ek.eq_ignore_ascii_case(key)) {
                keys.push(key.to_ascii_lowercase());
                pairs.push((key.to_owned(), v.trim().to_owned()));
            }
        }
    }

    pairs
        .into_iter()
        .map(|(k, v)| format!("{k}={v}"))
        .collect::<Vec<_>>()
        .join("; ")
}

#[derive(Debug, Clone)]
enum InFlightOutcome {
    Pending,
    Resolved,
    NeedsInteractive,
    Failed(String),
}

struct InFlightGuard {
    host: String,
    map: Arc<Mutex<HashMap<String, watch::Receiver<InFlightOutcome>>>>,
    tx: Option<watch::Sender<InFlightOutcome>>,
    finished: bool,
}

impl InFlightGuard {
    fn complete(mut self, outcome: InFlightOutcome) {
        if let Some(tx) = self.tx.take() {
            let _ = tx.send(outcome);
        }
        self.finished = true;
        let map = Arc::clone(&self.map);
        let host = self.host.clone();
        tokio::spawn(async move {
            map.lock().await.remove(&host);
        });
    }
}

impl Drop for InFlightGuard {
    fn drop(&mut self) {
        if !self.finished {
            if let Some(tx) = self.tx.take() {
                let _ = tx.send(InFlightOutcome::Failed(
                    "webview resolution cancelled".into(),
                ));
            }
            let map = Arc::clone(&self.map);
            let host = self.host.clone();
            tokio::spawn(async move {
                map.lock().await.remove(&host);
            });
        }
    }
}

/// Process-wide outcome of a silent single-flight attempt.
#[derive(Debug, Clone)]
pub enum CoordinatedSilentResult {
    /// This caller led the WebView navigation and received the full rendered response + session.
    SolvedLeader(WebViewFetchOutcome),
    /// Another concurrent caller for the same host already solved and persisted the session.
    SolvedFollower,
    /// Interactive verification is required (never auto-opens a visible window).
    NeedsInteractive,
    /// WebView is disabled or unavailable on the current platform/device.
    Unavailable,
}

/// Coordinates platform `ChallengeResolver` access with a global 1-permit quota and per-host single-flight.
pub struct WebViewCoordinator {
    enabled: AtomicBool,
    resolver: RwLock<Option<Arc<dyn ChallengeResolver>>>,
    semaphore: Arc<Semaphore>,
    in_flight: Arc<Mutex<HashMap<String, watch::Receiver<InFlightOutcome>>>>,
}

impl Default for WebViewCoordinator {
    fn default() -> Self {
        Self::new()
    }
}

impl std::fmt::Debug for WebViewCoordinator {
    fn fmt(&self, f: &mut std::fmt::Formatter<'_>) -> std::fmt::Result {
        f.debug_struct("WebViewCoordinator")
            .field("enabled", &self.enabled.load(Ordering::Relaxed))
            .finish_non_exhaustive()
    }
}

impl WebViewCoordinator {
    /// Creates an empty coordinator (enabled by default, no platform resolver attached yet).
    pub fn new() -> Self {
        Self {
            enabled: AtomicBool::new(true),
            resolver: RwLock::new(None),
            semaphore: Arc::new(Semaphore::new(1)),
            in_flight: Arc::new(Mutex::new(HashMap::new())),
        }
    }

    /// Attaches or replaces the platform `ChallengeResolver`.
    pub async fn set_resolver(&self, resolver: Arc<dyn ChallengeResolver>) {
        *self.resolver.write().await = Some(resolver);
    }

    /// Returns whether WebView resolution is globally enabled by user settings.
    pub fn is_enabled(&self) -> bool {
        self.enabled.load(Ordering::Acquire)
    }

    /// Enables or disables WebView resolution globally.
    pub fn set_enabled(&self, enabled: bool) {
        self.enabled.store(enabled, Ordering::Release);
    }

    /// Returns whether a resolver is attached, enabled, and available on this device.
    pub async fn is_ready(&self) -> bool {
        if !self.is_enabled() {
            return false;
        }
        self.resolver
            .read()
            .await
            .as_ref()
            .is_some_and(|r| r.is_available())
    }

    /// Returns whether interactive visible verification is supported on this device.
    pub async fn supports_interactive(&self) -> bool {
        if !self.is_enabled() {
            return false;
        }
        self.resolver
            .read()
            .await
            .as_ref()
            .is_some_and(|r| r.is_available() && r.supports_interactive())
    }

    /// Resolves a silent Cloudflare challenge using per-host single-flight deduplication and a global quota of 1.
    pub async fn resolve_silent_single_flight(
        &self,
        storage: &Arc<dyn StoragePort>,
        host: &str,
        url: &str,
        timeout_ms: u64,
    ) -> VesselResult<CoordinatedSilentResult> {
        if !self.is_enabled() {
            return Ok(CoordinatedSilentResult::Unavailable);
        }
        let resolver = {
            let guard = self.resolver.read().await;
            match guard.as_ref() {
                Some(r) if r.is_available() => Arc::clone(r),
                _ => return Ok(CoordinatedSilentResult::Unavailable),
            }
        };

        let norm_host = normalize_session_host(host);
        let maybe_rx = {
            let mut map = self.in_flight.lock().await;
            if let Some(existing) = map.get(&norm_host) {
                Some(existing.clone())
            } else {
                let (tx, rx) = watch::channel(InFlightOutcome::Pending);
                map.insert(norm_host.clone(), rx);
                drop(map);
                let guard = InFlightGuard {
                    host: norm_host.clone(),
                    map: Arc::clone(&self.in_flight),
                    tx: Some(tx),
                    finished: false,
                };
                let bounded_timeout = timeout_ms.clamp(1_000, WEBVIEW_FETCH_TIMEOUT_MS);
                let _permit = self
                    .semaphore
                    .acquire()
                    .await
                    .map_err(|_| VesselError::Cancelled)?;

                let outcome = resolver.resolve_silent(url, bounded_timeout).await;
                return match outcome {
                    Ok(WebViewFetchOutcome::Solved {
                        session,
                        status,
                        final_url,
                        body,
                        content_type,
                    }) => {
                        let stored_session = if session.host.is_empty() {
                            DomainSession {
                                host: norm_host.clone(),
                                ..session
                            }
                        } else {
                            DomainSession {
                                host: normalize_session_host(&session.host),
                                ..session
                            }
                        };
                        let _ = storage.upsert_domain_session(&stored_session).await;
                        guard.complete(InFlightOutcome::Resolved);
                        Ok(CoordinatedSilentResult::SolvedLeader(
                            WebViewFetchOutcome::Solved {
                                session: stored_session,
                                status,
                                final_url,
                                body,
                                content_type,
                            },
                        ))
                    }
                    Ok(WebViewFetchOutcome::NeedsInteractive) => {
                        guard.complete(InFlightOutcome::NeedsInteractive);
                        Ok(CoordinatedSilentResult::NeedsInteractive)
                    }
                    Err(err) => {
                        let msg = err.to_string();
                        guard.complete(InFlightOutcome::Failed(msg));
                        Err(err)
                    }
                };
            }
        };

        // Follower path: wait for the leader's result on the same host.
        let Some(mut rx) = maybe_rx else {
            return Ok(CoordinatedSilentResult::NeedsInteractive);
        };
        while matches!(*rx.borrow(), InFlightOutcome::Pending) {
            if rx.changed().await.is_err() {
                return Ok(CoordinatedSilentResult::NeedsInteractive);
            }
        }
        let result = rx.borrow().clone();
        match result {
            InFlightOutcome::Resolved => Ok(CoordinatedSilentResult::SolvedFollower),
            InFlightOutcome::NeedsInteractive => Ok(CoordinatedSilentResult::NeedsInteractive),
            InFlightOutcome::Failed(msg) => Err(VesselError::Network(msg)),
            InFlightOutcome::Pending => Ok(CoordinatedSilentResult::NeedsInteractive),
        }
    }

    /// Executes a direct WebView fetch for explicit `{ webview: true }` requests or TLS-fallback retries.
    pub async fn fetch_direct(
        &self,
        storage: &Arc<dyn StoragePort>,
        host: &str,
        url: &str,
        timeout_ms: u64,
    ) -> VesselResult<WebViewFetchOutcome> {
        if !self.is_enabled() {
            return Err(VesselError::Network(
                "WebView verification is disabled in settings".into(),
            ));
        }
        let resolver = {
            let guard = self.resolver.read().await;
            match guard.as_ref() {
                Some(r) if r.is_available() => Arc::clone(r),
                _ => {
                    return Err(VesselError::Network(
                        "WebView is not available on this device".into(),
                    ));
                }
            }
        };
        let bounded_timeout = timeout_ms.clamp(1_000, WEBVIEW_FETCH_TIMEOUT_MS);
        let _permit = self
            .semaphore
            .acquire()
            .await
            .map_err(|_| VesselError::Cancelled)?;

        let outcome = resolver.resolve_silent(url, bounded_timeout).await?;
        if let WebViewFetchOutcome::Solved { ref session, .. } = outcome {
            let norm_session = DomainSession {
                host: if session.host.is_empty() {
                    normalize_session_host(host)
                } else {
                    normalize_session_host(&session.host)
                },
                ..session.clone()
            };
            let _ = storage.upsert_domain_session(&norm_session).await;
        }
        Ok(outcome)
    }

    /// Launches interactive visible verification (only when explicitly triggered by the user).
    pub async fn resolve_interactive(
        &self,
        storage: &Arc<dyn StoragePort>,
        host: &str,
        url: &str,
        timeout_ms: u64,
    ) -> VesselResult<DomainSession> {
        if !self.is_enabled() {
            return Err(VesselError::Network(
                "WebView verification is disabled in settings".into(),
            ));
        }
        let resolver = {
            let guard = self.resolver.read().await;
            match guard.as_ref() {
                Some(r) if r.is_available() => Arc::clone(r),
                _ => {
                    return Err(VesselError::Network(
                        "WebView is not available on this device".into(),
                    ));
                }
            }
        };
        if !resolver.supports_interactive() {
            return Err(VesselError::Network(
                "Interactive browser verification is not supported on this device".into(),
            ));
        }
        let _permit = self
            .semaphore
            .acquire()
            .await
            .map_err(|_| VesselError::Cancelled)?;
        let session = resolver
            .resolve_interactive(
                url,
                timeout_ms.clamp(5_000, INTERACTIVE_CHALLENGE_TIMEOUT_MS),
            )
            .await?;
        let norm_session = DomainSession {
            host: if session.host.is_empty() {
                normalize_session_host(host)
            } else {
                normalize_session_host(&session.host)
            },
            ..session
        };
        storage.upsert_domain_session(&norm_session).await?;
        Ok(norm_session)
    }

    /// Clears persisted SQLite domain sessions and asks the platform WebView cookie store to clear cookies.
    pub async fn clear_all_sessions(&self, storage: &Arc<dyn StoragePort>) -> VesselResult<u64> {
        let deleted = storage.clear_domain_sessions().await?;
        let resolver = self.resolver.read().await.clone();
        if let Some(r) = resolver
            && r.is_available()
        {
            let _ = r.clear_cookies().await;
        }
        Ok(deleted)
    }
}

#[cfg(test)]
mod tests {
    use std::collections::BTreeMap;
    use std::sync::Arc;
    use std::sync::atomic::{AtomicUsize, Ordering};
    use std::time::Duration;

    use async_trait::async_trait;
    use tokio::sync::Mutex as AsyncMutex;
    use vessel_domain::{
        ChallengeResolver, DomainGrantSource, DomainSession, LibraryItem, LibraryStatus, MediaRef,
        PlaybackProgress, PluginId, StoragePort, VesselResult, WebViewFetchOutcome,
        normalize_session_host,
    };

    use super::{
        CoordinatedSilentResult, WebViewCoordinator, build_domain_session, format_utc_iso8601,
        is_cloudflare_challenge, merge_cookie_headers,
    };

    #[derive(Default)]
    struct MockStorage {
        sessions: AsyncMutex<BTreeMap<String, DomainSession>>,
    }

    #[async_trait]
    impl StoragePort for MockStorage {
        async fn get_setting(&self, _: &str) -> VesselResult<Option<String>> {
            Ok(None)
        }
        async fn set_setting(&self, _: &str, _: &str) -> VesselResult<()> {
            Ok(())
        }
        async fn get_plugin_kv(&self, _: &PluginId, _: &str) -> VesselResult<Option<String>> {
            Ok(None)
        }
        async fn set_plugin_kv(&self, _: &PluginId, _: &str, _: &str) -> VesselResult<()> {
            Ok(())
        }
        async fn remove_plugin_kv(&self, _: &PluginId, _: &str) -> VesselResult<()> {
            Ok(())
        }
        async fn is_domain_allowed(&self, _: &PluginId, _: &str) -> VesselResult<bool> {
            Ok(true)
        }
        async fn grant_domain(
            &self,
            _: &PluginId,
            _: &str,
            _: DomainGrantSource,
        ) -> VesselResult<()> {
            Ok(())
        }
        async fn get_progress(
            &self,
            _: &MediaRef,
            _: u32,
            _: u32,
        ) -> VesselResult<Option<PlaybackProgress>> {
            Ok(None)
        }
        async fn upsert_progress(&self, _: &PlaybackProgress) -> VesselResult<()> {
            Ok(())
        }
        async fn list_library(&self, _: Option<LibraryStatus>) -> VesselResult<Vec<LibraryItem>> {
            Ok(Vec::new())
        }
        async fn upsert_library_item(&self, _: &LibraryItem) -> VesselResult<()> {
            Ok(())
        }
        async fn remove_library_item(&self, _: &MediaRef) -> VesselResult<()> {
            Ok(())
        }
        async fn get_domain_session(&self, host: &str) -> VesselResult<Option<DomainSession>> {
            Ok(self
                .sessions
                .lock()
                .await
                .get(&normalize_session_host(host))
                .cloned())
        }
        async fn upsert_domain_session(&self, session: &DomainSession) -> VesselResult<()> {
            self.sessions
                .lock()
                .await
                .insert(normalize_session_host(&session.host), session.clone());
            Ok(())
        }
        async fn delete_domain_session(&self, host: &str) -> VesselResult<()> {
            self.sessions
                .lock()
                .await
                .remove(&normalize_session_host(host));
            Ok(())
        }
        async fn clear_domain_sessions(&self) -> VesselResult<u64> {
            let mut g = self.sessions.lock().await;
            let count = g.len() as u64;
            g.clear();
            Ok(count)
        }
    }

    struct MockResolver {
        calls: AtomicUsize,
        interactive: bool,
    }

    #[async_trait]
    impl ChallengeResolver for MockResolver {
        fn is_available(&self) -> bool {
            true
        }
        fn supports_interactive(&self) -> bool {
            self.interactive
        }
        async fn resolve_silent(
            &self,
            url: &str,
            _timeout_ms: u64,
        ) -> VesselResult<WebViewFetchOutcome> {
            self.calls.fetch_add(1, Ordering::SeqCst);
            tokio::time::sleep(Duration::from_millis(60)).await;
            Ok(WebViewFetchOutcome::Solved {
                session: build_domain_session(
                    "cf.example.com",
                    "cf_clearance=ok123".into(),
                    "Mozilla/5.0 MockWebView".into(),
                    3600,
                ),
                status: 200,
                final_url: url.to_owned(),
                body: b"<html>ok</html>".to_vec(),
                content_type: Some("text/html".into()),
            })
        }
        async fn resolve_interactive(
            &self,
            _url: &str,
            _timeout_ms: u64,
        ) -> VesselResult<DomainSession> {
            Ok(build_domain_session(
                "cf.example.com",
                "cf_clearance=interactive".into(),
                "Mozilla/5.0 Interactive".into(),
                3600,
            ))
        }
        async fn clear_cookies(&self) -> VesselResult<()> {
            Ok(())
        }
    }

    #[test]
    fn detects_cloudflare_challenge_without_false_positives() {
        let mut h = BTreeMap::new();
        h.insert("cf-mitigated".into(), "challenge".into());
        assert!(is_cloudflare_challenge(403, &h, b""));

        let mut h2 = BTreeMap::new();
        h2.insert("server".into(), "cloudflare".into());
        assert!(is_cloudflare_challenge(
            503,
            &h2,
            b"<html><title>Just a moment...</title><script src=\"/cdn-cgi/challenge-platform/h/g/orchestrate\"></script></html>"
        ));

        // Regular 403 without Cloudflare markers must NOT trigger WebView.
        let h3 = BTreeMap::new();
        assert!(!is_cloudflare_challenge(403, &h3, b"Forbidden"));

        // Cloudflare 403 API error without challenge body/header must NOT trigger WebView.
        let mut h4 = BTreeMap::new();
        h4.insert("server".into(), "cloudflare".into());
        assert!(!is_cloudflare_challenge(
            403,
            &h4,
            b"{\"error\":\"bad key\"}"
        ));
    }

    #[test]
    fn merges_cookies_and_preserves_caller_values() {
        assert_eq!(
            merge_cookie_headers(
                Some("session=user; theme=dark"),
                "cf_clearance=abc; session=old"
            ),
            "session=user; theme=dark; cf_clearance=abc"
        );
        assert_eq!(
            merge_cookie_headers(None, "cf_clearance=abc"),
            "cf_clearance=abc"
        );
    }

    #[test]
    fn formats_unix_epoch_iso8601() {
        assert_eq!(
            format_utc_iso8601(std::time::UNIX_EPOCH),
            "1970-01-01T00:00:00Z"
        );
    }

    #[tokio::test]
    async fn deduplicates_concurrent_silent_challenges_for_same_host() {
        let storage: Arc<dyn StoragePort> = Arc::new(MockStorage::default());
        let resolver = Arc::new(MockResolver {
            calls: AtomicUsize::new(0),
            interactive: true,
        });
        let coordinator = Arc::new(WebViewCoordinator::new());
        coordinator.set_resolver(resolver.clone()).await;

        let mut handles = Vec::new();
        for _ in 0..6 {
            let c = Arc::clone(&coordinator);
            let s = Arc::clone(&storage);
            handles.push(tokio::spawn(async move {
                c.resolve_silent_single_flight(
                    &s,
                    "cf.example.com",
                    "https://cf.example.com/",
                    5_000,
                )
                .await
                .expect("single-flight resolve")
            }));
        }

        let mut leaders = 0;
        let mut followers = 0;
        for h in handles {
            match h.await.expect("join") {
                CoordinatedSilentResult::SolvedLeader(_) => leaders += 1,
                CoordinatedSilentResult::SolvedFollower => followers += 1,
                other => panic!("unexpected result: {other:?}"),
            }
        }

        assert_eq!(resolver.calls.load(Ordering::SeqCst), 1);
        assert_eq!(leaders, 1);
        assert_eq!(followers, 5);
        assert!(
            storage
                .get_domain_session("cf.example.com")
                .await
                .expect("read stored session")
                .is_some()
        );
    }
}
