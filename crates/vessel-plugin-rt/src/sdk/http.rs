//! `vessel.http` SSRF-safe HTTP client bridged from Tokio `reqwest` (`rustls`) into QuickJS Promises.

use std::collections::BTreeMap;
use std::sync::Arc;
use std::time::Duration;

use reqwest::Method;
use reqwest::header::{COOKIE, HeaderMap, HeaderName, HeaderValue, LOCATION, USER_AGENT};
use rquickjs::function::{IntoJsFunc, Opt, ParamRequirement, Params};
use rquickjs::prelude::Async;
use rquickjs::{
    CatchResultExt, Ctx, Function, IntoJs, Object, Result as QjsResult, TypedArray, Value,
};
use url::Url;
use vessel_domain::{VesselError, VesselResult, WebViewFetchOutcome, normalize_session_host};

use super::{HostResult, HostServices};
use crate::cloudflare::{
    CoordinatedSilentResult, SILENT_CHALLENGE_TIMEOUT_MS, WEBVIEW_FETCH_TIMEOUT_MS,
    is_cloudflare_challenge, merge_cookie_headers,
};

const DEFAULT_HTTP_TIMEOUT_MS: u64 = 15_000;
const MAX_HTTP_TIMEOUT_MS: u64 = 30_000;
const MAX_REDIRECTS: usize = 10;

const HTTP_WRAPPER_JS: &str = r#"
(() => {
    const rawReq = globalThis.__vessel_http_request;
    if (typeof rawReq !== "function") {
        throw new Error("missing __vessel_http_request binding");
    }
    const normalizeOpts = (opts) => (opts && typeof opts === "object") ? opts : {};
    const send = (method, url, body, opts) => {
        const o = normalizeOpts(opts);
        const headers = (o.headers && typeof o.headers === "object") ? { ...o.headers } : {};
        let payload = null;
        if (body !== undefined && body !== null) {
            if (typeof body === "string") {
                payload = body;
            } else {
                payload = JSON.stringify(body);
                const hasCt = Object.keys(headers).some((k) => k.toLowerCase() === "content-type");
                if (!hasCt) headers["Content-Type"] = "application/json";
            }
        }
        const timeoutMs = typeof o.timeoutMs === "number" ? o.timeoutMs : 15000;
        const followRedirects = o.followRedirects !== false;
        const useWebview = o.webview === true;
        return rawReq(method, String(url), JSON.stringify(headers), payload, timeoutMs, followRedirects, useWebview);
    };
    globalThis.vessel.http = {
        get: (url, opts) => send("GET", url, null, opts),
        post: (url, body, opts) => send("POST", url, body, opts),
        request: (opts) => {
            const o = normalizeOpts(opts);
            return send(String(o.method || "GET"), o.url, o.body, o);
        },
    };
})();
"#;

struct ExecutedResponse {
    status: u16,
    final_url: String,
    headers: BTreeMap<String, String>,
    body: Vec<u8>,
}

struct ResponseBytesFn(Arc<Vec<u8>>);

impl<'js> IntoJsFunc<'js, ()> for ResponseBytesFn {
    fn param_requirements() -> ParamRequirement {
        ParamRequirement::none()
    }

    fn call(&self, params: Params<'_, 'js>) -> QjsResult<Value<'js>> {
        let ctx = params.ctx().clone();
        TypedArray::new_copy(ctx.clone(), self.0.as_slice())?.into_js(&ctx)
    }
}

fn parse_json_str<'js>(ctx: Ctx<'js>, raw: String) -> QjsResult<Value<'js>> {
    ctx.json_parse(raw)
}

fn extract_charset(content_type: Option<&str>) -> Option<String> {
    let ct = content_type?;
    for part in ct.split(';').skip(1) {
        let trimmed = part.trim();
        if let Some((k, v)) = trimmed.split_once('=')
            && k.trim().eq_ignore_ascii_case("charset")
        {
            let clean = v.trim().trim_matches('"').trim_matches('\'');
            if !clean.is_empty() {
                return Some(clean.to_owned());
            }
        }
    }
    None
}

impl<'js> IntoJs<'js> for ExecutedResponse {
    fn into_js(self, ctx: &Ctx<'js>) -> QjsResult<Value<'js>> {
        let obj = Object::new(ctx.clone())?;
        obj.set("status", self.status)?;
        obj.set("url", self.final_url)?;

        let header_charset = extract_charset(self.headers.get("content-type").map(String::as_str));

        let headers_obj = Object::new(ctx.clone())?;
        for (k, v) in self.headers {
            headers_obj.set(k, v)?;
        }
        obj.set("headers", headers_obj)?;

        let body = Arc::new(self.body);
        {
            let body = Arc::clone(&body);
            obj.set(
                "text",
                Function::new(ctx.clone(), move |encoding: Opt<String>| -> String {
                    let hint = encoding.0.as_deref().or(header_charset.as_deref());
                    super::archive::decode_text_bytes(&body, hint)
                })?,
            )?;
        }
        {
            let body = Arc::clone(&body);
            let parse_fn = Function::new(ctx.clone(), parse_json_str)?;
            obj.set(
                "json",
                Function::new(ctx.clone(), move || -> QjsResult<Value<'_>> {
                    let text = std::str::from_utf8(&body).map_err(|err| {
                        rquickjs::Error::new_from_js_message("bytes", "utf8", err.to_string())
                    })?;
                    parse_fn.call((text,))
                })?,
            )?;
        }
        obj.set("bytes", Function::new(ctx.clone(), ResponseBytesFn(body))?)?;

        Ok(obj.into_value())
    }
}

async fn validate_dns_target(host: &HostServices, url: &Url) -> VesselResult<()> {
    let Some(hostname) = url.host_str() else {
        return Err(VesselError::InvalidInput("URL missing host".into()));
    };
    let port = url.port_or_known_default().unwrap_or(80);
    if hostname
        .trim_start_matches('[')
        .trim_end_matches(']')
        .parse::<std::net::IpAddr>()
        .is_ok()
    {
        return Ok(());
    }

    let resolved: Vec<std::net::SocketAddr> = tokio::net::lookup_host((hostname, port))
        .await
        .map_err(|err| VesselError::Network(format!("DNS lookup failed for '{hostname}': {err}")))?
        .collect();
    host.domain_policy
        .validate_resolved_addrs(hostname, &resolved)
}

fn executed_from_webview(outcome: WebViewFetchOutcome) -> Option<ExecutedResponse> {
    match outcome {
        WebViewFetchOutcome::Solved {
            status,
            final_url,
            body,
            content_type,
            ..
        } => {
            let mut headers = BTreeMap::new();
            if let Some(ct) = content_type {
                headers.insert("content-type".to_owned(), ct);
            }
            Some(ExecutedResponse {
                status,
                final_url,
                headers,
                body,
            })
        }
        WebViewFetchOutcome::NeedsInteractive => None,
    }
}

async fn apply_domain_session_headers(
    host: &HostServices,
    base_headers: &HeaderMap,
    hostname: &str,
) -> (HeaderMap, bool) {
    let mut headers = base_headers.clone();
    let norm_host = normalize_session_host(hostname);
    let mut applied = false;
    if let Ok(Some(session)) = host.storage.get_domain_session(&norm_host).await {
        let existing_cookie = headers.get(COOKIE).and_then(|v| v.to_str().ok());
        let merged = merge_cookie_headers(existing_cookie, &session.cookie_header);
        if !merged.is_empty()
            && let Ok(val) = HeaderValue::from_str(&merged)
        {
            headers.insert(COOKIE, val);
            applied = true;
        }
        if applied
            && !session.user_agent.trim().is_empty()
            && let Ok(ua) = HeaderValue::from_str(session.user_agent.trim())
        {
            headers.insert(USER_AGENT, ua);
        }
    }
    if !headers.contains_key(USER_AGENT) {
        headers.insert(
            USER_AGENT,
            HeaderValue::from_static(
                "Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36",
            ),
        );
    }
    (headers, applied)
}

async fn send_once_with_redirects(
    host: &HostServices,
    mut method: Method,
    mut current_url: Url,
    base_headers: &HeaderMap,
    mut body: Option<String>,
    timeout: Duration,
    follow_redirects: bool,
) -> VesselResult<(ExecutedResponse, Url, bool)> {
    for hop in 0..=MAX_REDIRECTS {
        if host.is_interrupted() {
            return Err(VesselError::Cancelled);
        }
        validate_dns_target(host, &current_url).await?;
        let hostname = current_url.host_str().unwrap_or_default().to_owned();
        let (hop_headers, used_session) =
            apply_domain_session_headers(host, base_headers, &hostname).await;

        let mut req = host
            .http_client
            .request(method.clone(), current_url.clone())
            .headers(hop_headers)
            .timeout(timeout);
        if let Some(ref payload) = body {
            req = req.body(payload.clone());
        }

        let interrupt = host.interrupt_state();
        let send_res = match interrupt.as_ref() {
            Some(st) => {
                tokio::select! {
                    biased;
                    () = st.wait_interrupted() => return Err(VesselError::Cancelled),
                    res = req.send() => res,
                }
            }
            None => req.send().await,
        };
        let resp = send_res.map_err(|err| {
            VesselError::Network(format!(
                "http request to {current_url}: {}",
                vessel_domain::format_error_chain(&err)
            ))
        })?;

        if follow_redirects && resp.status().is_redirection() {
            if hop == MAX_REDIRECTS {
                return Err(VesselError::Network(format!(
                    "too many HTTP redirects (> {MAX_REDIRECTS})"
                )));
            }
            let Some(location) = resp.headers().get(LOCATION).and_then(|v| v.to_str().ok()) else {
                return Err(VesselError::Network(
                    "redirect response missing Location header".into(),
                ));
            };
            let next_url = current_url.join(location).map_err(|err| {
                VesselError::InvalidInput(format!("invalid redirect target '{location}': {err}"))
            })?;
            current_url = host.domain_policy.authorize_url(next_url.as_str())?;

            if matches!(resp.status().as_u16(), 301..=303) && method == Method::POST {
                method = Method::GET;
                body = None;
            }
            continue;
        }

        let status = resp.status().as_u16();
        let mut resp_headers = BTreeMap::new();
        for (k, v) in resp.headers() {
            if let Ok(text) = v.to_str() {
                let key = k.as_str().to_ascii_lowercase();
                let is_set_cookie = key == "set-cookie";
                resp_headers
                    .entry(key)
                    .and_modify(|existing: &mut String| {
                        if !existing.is_empty() {
                            if is_set_cookie {
                                existing.push('\n');
                            } else {
                                existing.push_str(", ");
                            }
                        }
                        existing.push_str(text);
                    })
                    .or_insert_with(|| text.to_owned());
            }
        }
        let bytes_res = match interrupt.as_ref() {
            Some(st) => {
                tokio::select! {
                    biased;
                    () = st.wait_interrupted() => return Err(VesselError::Cancelled),
                    res = resp.bytes() => res,
                }
            }
            None => resp.bytes().await,
        };
        let bytes = bytes_res
            .map_err(|err| VesselError::Network(format!("read response body: {err}")))?
            .to_vec();

        return Ok((
            ExecutedResponse {
                status,
                final_url: current_url.to_string(),
                headers: resp_headers,
                body: bytes,
            },
            current_url,
            used_session,
        ));
    }

    unreachable!("redirect loop always returns or errors by MAX_REDIRECTS")
}

#[allow(clippy::too_many_arguments)]
async fn execute_http_request(
    host: Arc<HostServices>,
    method_raw: String,
    url_raw: String,
    headers_json: String,
    body: Option<String>,
    timeout_ms: u64,
    follow_redirects: bool,
    use_webview: bool,
) -> VesselResult<ExecutedResponse> {
    let method = Method::from_bytes(method_raw.trim().to_ascii_uppercase().as_bytes())
        .map_err(|err| VesselError::InvalidInput(format!("invalid HTTP method: {err}")))?;
    let current_url = host.domain_policy.authorize_url(&url_raw)?;
    let headers_map: BTreeMap<String, String> = serde_json::from_str(&headers_json)
        .map_err(|err| VesselError::InvalidInput(format!("invalid request headers: {err}")))?;

    let mut base_headers = HeaderMap::new();
    for (name, val) in &headers_map {
        let header_name = HeaderName::from_bytes(name.as_bytes()).map_err(|err| {
            VesselError::InvalidInput(format!("invalid request header '{name}': {err}"))
        })?;
        let header_value = HeaderValue::from_str(val).map_err(|err| {
            VesselError::InvalidInput(format!("invalid value for header '{name}': {err}"))
        })?;
        base_headers.insert(header_name, header_value);
    }

    let timeout = Duration::from_millis(timeout_ms.clamp(1, MAX_HTTP_TIMEOUT_MS).max(
        if timeout_ms == 0 {
            DEFAULT_HTTP_TIMEOUT_MS
        } else {
            1
        },
    ));

    // Explicit `{ webview: true }` path (SPA / JS-rendered pages). Still enforces SSRF & domain policy.
    if use_webview {
        validate_dns_target(&host, &current_url).await?;
        let target_host = normalize_session_host(current_url.host_str().unwrap_or_default());
        let Some(ref coordinator) = host.webview else {
            return Err(VesselError::ChallengeRequired {
                plugin_id: host.plugin_id.to_string(),
                host: target_host,
                url: current_url.to_string(),
            });
        };
        let fetch_timeout = timeout_ms.clamp(1_000, WEBVIEW_FETCH_TIMEOUT_MS);
        let outcome = coordinator
            .fetch_direct(
                &host.storage,
                &target_host,
                current_url.as_str(),
                fetch_timeout,
            )
            .await
            .map_err(|_| VesselError::ChallengeRequired {
                plugin_id: host.plugin_id.to_string(),
                host: target_host.clone(),
                url: current_url.to_string(),
            })?;
        return executed_from_webview(outcome).ok_or_else(|| VesselError::ChallengeRequired {
            plugin_id: host.plugin_id.to_string(),
            host: target_host,
            url: current_url.to_string(),
        });
    }

    // Default fast path: reqwest (+ any persisted session cookies/UA for the host).
    let (response, final_url, used_session) = send_once_with_redirects(
        &host,
        method.clone(),
        current_url,
        &base_headers,
        body.clone(),
        timeout,
        follow_redirects,
    )
    .await?;

    if !is_cloudflare_challenge(response.status, &response.headers, &response.body) {
        return Ok(response);
    }
    if host.is_interrupted() {
        return Err(VesselError::Cancelled);
    }

    let challenge_host = normalize_session_host(final_url.host_str().unwrap_or_default());
    if used_session {
        let _ = host.storage.delete_domain_session(&challenge_host).await;
    }

    let Some(ref coordinator) = host.webview else {
        return Err(VesselError::ChallengeRequired {
            plugin_id: host.plugin_id.to_string(),
            host: challenge_host,
            url: final_url.to_string(),
        });
    };

    let silent_result = coordinator
        .resolve_silent_single_flight(
            &host.storage,
            &challenge_host,
            final_url.as_str(),
            SILENT_CHALLENGE_TIMEOUT_MS,
        )
        .await;

    let leader_fallback = match silent_result {
        Ok(CoordinatedSilentResult::SolvedLeader(outcome)) => executed_from_webview(outcome),
        Ok(CoordinatedSilentResult::SolvedFollower) => None,
        Ok(CoordinatedSilentResult::NeedsInteractive)
        | Ok(CoordinatedSilentResult::Unavailable)
        | Err(_) => {
            return Err(VesselError::ChallengeRequired {
                plugin_id: host.plugin_id.to_string(),
                host: challenge_host,
                url: final_url.to_string(),
            });
        }
    };

    // Re-try the original request via reqwest using the freshly stored session cookies + UA.
    let (retry_resp, retry_final_url, _) = send_once_with_redirects(
        &host,
        method.clone(),
        final_url.clone(),
        &base_headers,
        body,
        timeout,
        follow_redirects,
    )
    .await?;

    if !is_cloudflare_challenge(retry_resp.status, &retry_resp.headers, &retry_resp.body) {
        return Ok(retry_resp);
    }

    // Strict JA3/JA4 TLS fingerprint mismatch: fall back to the silent WebView response body for GET.
    if method == Method::GET {
        if let Some(wv_resp) = leader_fallback {
            return Ok(wv_resp);
        }
        if let Ok(outcome) = coordinator
            .fetch_direct(
                &host.storage,
                &challenge_host,
                retry_final_url.as_str(),
                WEBVIEW_FETCH_TIMEOUT_MS,
            )
            .await
            && let Some(wv_resp) = executed_from_webview(outcome)
        {
            return Ok(wv_resp);
        }
    }

    Err(VesselError::ChallengeRequired {
        plugin_id: host.plugin_id.to_string(),
        host: challenge_host,
        url: retry_final_url.to_string(),
    })
}

/// Attaches `vessel.http` (`get`, `post`, `request`) to `globalThis.vessel`.
pub(crate) fn attach_http<'js>(
    ctx: &Ctx<'js>,
    host: Arc<HostServices>,
    _vessel_obj: &Object<'js>,
) -> QjsResult<()> {
    ctx.globals().set(
        "__vessel_http_request",
        Function::new(
            ctx.clone(),
            Async(
                move |method: String,
                      url: String,
                      headers_json: String,
                      body: Option<String>,
                      timeout_ms: u64,
                      follow_redirects: bool,
                      use_webview: Opt<bool>| {
                    let host = Arc::clone(&host);
                    async move {
                        HostResult(
                            execute_http_request(
                                host,
                                method,
                                url,
                                headers_json,
                                body,
                                timeout_ms,
                                follow_redirects,
                                use_webview.0.unwrap_or(false),
                            )
                            .await
                            .map_err(|err| err.to_string()),
                        )
                    }
                },
            ),
        )?,
    )?;

    ctx.eval::<(), _>(HTTP_WRAPPER_JS)
        .catch(ctx)
        .map_err(|err| err.throw(ctx))?;

    Ok(())
}

#[cfg(test)]
mod tests {
    use std::collections::BTreeMap;
    use std::sync::Arc;
    use std::sync::atomic::{AtomicUsize, Ordering};

    use async_trait::async_trait;
    use axum::Router;
    use axum::http::{StatusCode, header};
    use axum::response::IntoResponse;
    use axum::routing::get;
    use tokio::net::TcpListener;
    use tokio::sync::Mutex;
    use vessel_domain::{
        ChallengeResolver, DomainGrantSource, DomainSession, LibraryItem, LibraryStatus, MediaRef,
        PlaybackProgress, PluginId, StoragePort, VesselError, VesselResult, WebViewFetchOutcome,
        normalize_session_host,
    };

    use super::execute_http_request;
    use crate::cloudflare::{WebViewCoordinator, build_domain_session};
    use crate::sdk::HostServices;
    use crate::security::DomainPolicy;
    use crate::ts_strip::TsCompileCache;

    #[derive(Default)]
    struct TestStorage {
        sessions: Mutex<BTreeMap<String, DomainSession>>,
    }

    #[async_trait]
    impl StoragePort for TestStorage {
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
    }

    struct StubResolver {
        calls: AtomicUsize,
        interactive_needed: bool,
    }

    #[async_trait]
    impl ChallengeResolver for StubResolver {
        fn is_available(&self) -> bool {
            true
        }
        fn supports_interactive(&self) -> bool {
            true
        }
        async fn resolve_silent(
            &self,
            url: &str,
            _timeout_ms: u64,
        ) -> VesselResult<WebViewFetchOutcome> {
            self.calls.fetch_add(1, Ordering::SeqCst);
            if self.interactive_needed {
                return Ok(WebViewFetchOutcome::NeedsInteractive);
            }
            Ok(WebViewFetchOutcome::Solved {
                session: build_domain_session(
                    "127.0.0.1",
                    "cf_clearance=fresh".into(),
                    "VesselTestWebView/1.0".into(),
                    3600,
                ),
                status: 200,
                final_url: url.to_owned(),
                body: b"<html>rendered-by-webview</html>".to_vec(),
                content_type: Some("text/html; charset=utf-8".into()),
            })
        }
        async fn resolve_interactive(
            &self,
            _url: &str,
            _timeout_ms: u64,
        ) -> VesselResult<DomainSession> {
            Ok(build_domain_session(
                "127.0.0.1",
                "cf_clearance=interactive".into(),
                "VesselTestWebView/1.0".into(),
                3600,
            ))
        }
        async fn clear_cookies(&self) -> VesselResult<()> {
            Ok(())
        }
    }

    async fn spawn_cf_server() -> (String, tokio::task::JoinHandle<()>) {
        let app = Router::new().route(
            "/cf",
            get(|| async {
                (
                    StatusCode::FORBIDDEN,
                    [(header::HeaderName::from_static("cf-mitigated"), "challenge")],
                    "<html><title>Just a moment...</title><script src=\"/cdn-cgi/challenge-platform/\"></script></html>",
                )
                    .into_response()
            }),
        );
        let listener = TcpListener::bind("127.0.0.1:0").await.expect("bind");
        let addr = listener.local_addr().expect("addr");
        let handle = tokio::spawn(async move {
            let _ = axum::serve(listener, app).await;
        });
        (format!("http://{addr}/cf"), handle)
    }

    #[tokio::test]
    async fn falls_back_to_webview_body_on_strict_tls_mismatch() {
        let (url, server) = spawn_cf_server().await;
        let plugin_id = PluginId::new("anthology").expect("valid id");
        let policy = Arc::new(
            DomainPolicy::new(plugin_id.clone(), vec!["127.0.0.1".into()], false)
                .with_loopback_for_tests(),
        );
        let storage: Arc<dyn StoragePort> = Arc::new(TestStorage::default());
        let coordinator = Arc::new(WebViewCoordinator::new());
        let resolver = Arc::new(StubResolver {
            calls: AtomicUsize::new(0),
            interactive_needed: false,
        });
        coordinator.set_resolver(resolver.clone()).await;

        let host = Arc::new(
            HostServices::new(
                plugin_id,
                policy,
                Arc::clone(&storage),
                None,
                Arc::new(TsCompileCache::default()),
            )
            .expect("host")
            .with_webview(coordinator),
        );

        let resp = execute_http_request(
            host,
            "GET".into(),
            url,
            "{}".into(),
            None,
            5_000,
            true,
            false,
        )
        .await
        .expect("should fall back to webview body");

        assert_eq!(resp.status, 200);
        assert_eq!(resp.body, b"<html>rendered-by-webview</html>");
        assert_eq!(resolver.calls.load(Ordering::SeqCst), 1);
        assert!(
            storage
                .get_domain_session("127.0.0.1")
                .await
                .expect("read")
                .is_some()
        );
        server.abort();
    }

    #[tokio::test]
    async fn returns_challenge_required_when_interactive_needed() {
        let (url, server) = spawn_cf_server().await;
        let plugin_id = PluginId::new("anthology").expect("valid id");
        let policy = Arc::new(
            DomainPolicy::new(plugin_id.clone(), vec!["127.0.0.1".into()], false)
                .with_loopback_for_tests(),
        );
        let storage: Arc<dyn StoragePort> = Arc::new(TestStorage::default());
        let coordinator = Arc::new(WebViewCoordinator::new());
        let resolver = Arc::new(StubResolver {
            calls: AtomicUsize::new(0),
            interactive_needed: true,
        });
        coordinator.set_resolver(resolver).await;

        let host = Arc::new(
            HostServices::new(
                plugin_id,
                policy,
                storage,
                None,
                Arc::new(TsCompileCache::default()),
            )
            .expect("host")
            .with_webview(coordinator),
        );

        let err = execute_http_request(
            host,
            "GET".into(),
            url.clone(),
            "{}".into(),
            None,
            5_000,
            true,
            false,
        )
        .await
        .err()
        .expect("must return ChallengeRequired");

        assert_eq!(
            err,
            VesselError::ChallengeRequired {
                plugin_id: "anthology".into(),
                host: "127.0.0.1".into(),
                url,
            }
        );
        server.abort();
    }

    #[tokio::test]
    async fn blocks_unapproved_domain_even_when_webview_requested() {
        let plugin_id = PluginId::new("anthology").expect("valid id");
        let policy = Arc::new(DomainPolicy::new(plugin_id.clone(), Vec::new(), false));
        let coordinator = Arc::new(WebViewCoordinator::new());
        let resolver = Arc::new(StubResolver {
            calls: AtomicUsize::new(0),
            interactive_needed: false,
        });
        coordinator.set_resolver(resolver.clone()).await;

        let host = Arc::new(
            HostServices::new(
                plugin_id,
                policy,
                Arc::new(TestStorage::default()),
                None,
                Arc::new(TsCompileCache::default()),
            )
            .expect("host")
            .with_webview(coordinator),
        );

        let err = execute_http_request(
            host,
            "GET".into(),
            "https://blocked.example.com/page".into(),
            "{}".into(),
            None,
            5_000,
            true,
            true,
        )
        .await
        .err()
        .expect("must reject blocked domain");

        assert!(matches!(err, VesselError::DomainBlocked { .. }));
        assert_eq!(resolver.calls.load(Ordering::SeqCst), 0);
    }
}
