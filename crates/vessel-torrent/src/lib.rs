//! Embedded P2P BitTorrent sequential streaming engine (`librqbit`) with ephemeral disk cleanup.

use std::path::PathBuf;
#[cfg(not(target_os = "ios"))]
use std::sync::Arc;
#[cfg(not(target_os = "ios"))]
use std::time::Duration;

#[cfg(not(target_os = "ios"))]
use librqbit::api::TorrentIdOrHash;
#[cfg(not(target_os = "ios"))]
use librqbit::{
    AddTorrent, AddTorrentOptions, AddTorrentResponse, DhtSessionConfig, ManagedTorrent, Session,
    SessionOptions,
};
#[cfg(not(target_os = "ios"))]
use tokio::io::AsyncReadExt;
#[cfg(not(target_os = "ios"))]
use tokio::sync::{Mutex, OnceCell};
#[cfg(not(target_os = "ios"))]
use vessel_debrid::episode_matcher::{TorrentFileCandidate, select_best_file};
#[cfg(not(target_os = "ios"))]
use vessel_domain::TorrentTarget;
use vessel_domain::{VesselError, VesselResult};
#[cfg(not(target_os = "ios"))]
use vessel_proxy::{TorrentByteStream, TorrentStreamSource};
use vessel_proxy::ProxyServer;

#[cfg(not(target_os = "ios"))]
const METADATA_TIMEOUT: Duration = Duration::from_secs(35);
#[cfg(not(target_os = "ios"))]
const PREBUFFER_TIMEOUT: Duration = Duration::from_secs(25);
#[cfg(not(target_os = "ios"))]
const PREBUFFER_BYTES: usize = 512 * 1024;

/// Whether a P2P torrent session is serving live playback or an independent offline download.
#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum TorrentSessionPurpose {
    Playback,
    Download,
}

/// Live telemetry snapshot for the currently active P2P playback torrent.
#[derive(Debug, Clone, Default)]
pub struct TorrentLiveStats {
    pub peers: u32,
    pub download_speed_bps: u64,
    pub downloaded_bytes: u64,
    pub total_bytes: u64,
}

const DEFAULT_PUBLIC_TRACKERS: &[&str] = &[
    "udp://tracker.opentrackr.org:1337/announce",
    "udp://open.stealth.si:80/announce",
    "udp://tracker.torrent.eu.org:451/announce",
    "udp://exodus.desync.com:6969/announce",
    "udp://tracker.openbittorrent.com:6969/announce",
    "http://tracker.opentrackr.org:1337/announce",
    "https://tracker.tamersunion.org:443/announce",
    "http://tracker.gbitt.info:80/announce",
];

/// Request parameters for opening a P2P torrent stream via `TorrentStreamEngine`.
#[derive(Debug, Clone)]
pub struct TorrentStreamRequest {
    pub magnet_or_hash: String,
    pub file_index: Option<u32>,
    pub filename: Option<String>,
    pub season: Option<u32>,
    pub episode: Option<u32>,
    pub trackers: Vec<String>,
}

/// Playable local HTTP stream handle backed by an active P2P torrent session.
#[derive(Debug, Clone)]
pub struct OpenedTorrentStream {
    pub local_url: String,
    pub proxy_token: String,
    pub filename: String,
    pub size_bytes: u64,
    pub content_type: String,
}

#[cfg(not(target_os = "ios"))]
struct ActiveTorrent {
    torrent_id: usize,
    proxy_token: String,
    purpose: TorrentSessionPurpose,
    handle: Arc<ManagedTorrent>,
    total_bytes: u64,
}

#[cfg(not(target_os = "ios"))]
struct RqbitStreamSource {
    handle: Arc<ManagedTorrent>,
    file_id: usize,
    filename: String,
    content_type: String,
    total_bytes: u64,
}

#[cfg(not(target_os = "ios"))]
#[async_trait::async_trait]
impl TorrentStreamSource for RqbitStreamSource {
    fn filename(&self) -> String {
        self.filename.clone()
    }

    fn content_type(&self) -> String {
        self.content_type.clone()
    }

    fn total_bytes(&self) -> u64 {
        self.total_bytes
    }

    async fn open_reader(&self) -> VesselResult<Box<dyn TorrentByteStream>> {
        let stream = self
            .handle
            .clone()
            .stream(self.file_id)
            .await
            .map_err(|err| VesselError::Network(format!("open librqbit file stream: {err}")))?;
        Ok(Box::new(stream))
    }
}

/// Lazy-initialized embedded BitTorrent streaming engine.
///
/// Consumes zero sockets and zero background tasks until a user plays a P2P torrent.
/// Temporary piece files live inside `cache_root` and are deleted automatically when
/// playback stops or a new torrent starts.
pub struct TorrentStreamEngine {
    cache_root: PathBuf,
    #[cfg(not(target_os = "ios"))]
    session: OnceCell<Arc<Session>>,
    #[cfg(not(target_os = "ios"))]
    active: Mutex<Vec<ActiveTorrent>>,
}

impl std::fmt::Debug for TorrentStreamEngine {
    fn fmt(&self, f: &mut std::fmt::Formatter<'_>) -> std::fmt::Result {
        #[cfg(not(target_os = "ios"))]
        let initialized = self.session.initialized();
        #[cfg(target_os = "ios")]
        let initialized = false;
        f.debug_struct("TorrentStreamEngine")
            .field("cache_root", &self.cache_root)
            .field("initialized", &initialized)
            .finish()
    }
}

impl TorrentStreamEngine {
    pub fn new(cache_root: PathBuf) -> Self {
        Self {
            cache_root,
            #[cfg(not(target_os = "ios"))]
            session: OnceCell::new(),
            #[cfg(not(target_os = "ios"))]
            active: Mutex::new(Vec::new()),
        }
    }

    /// Removes any leftover temporary torrent files from previous runs.
    pub fn cleanup_stale_files(&self) {
        if self.cache_root.exists() {
            let _ = std::fs::remove_dir_all(&self.cache_root);
        }
    }

    #[cfg(not(target_os = "ios"))]
    async fn get_or_init_session(&self) -> VesselResult<Arc<Session>> {
        let root = self.cache_root.clone();
        let session = self
            .session
            .get_or_try_init(|| async move {
                std::fs::create_dir_all(&root).map_err(|err| {
                    VesselError::Storage(format!(
                        "create torrent cache dir '{}': {err}",
                        root.display()
                    ))
                })?;
                let opts = SessionOptions {
                    // CRITICAL: disable DHT persistence so mobile platforms (Android) never fail
                    // trying to write DHT state into a non-writable $HOME directory.
                    dht: Some(DhtSessionConfig {
                        bootstrap_addrs: None,
                        port: None,
                        persistence: None,
                    }),
                    // Disable incoming listener & UPnP to avoid port conflicts and NAT hangs on mobile.
                    listen: None,
                    fastresume: false,
                    persistence: None,
                    ..Default::default()
                };
                Session::new_with_opts(root, opts).await.map_err(|err| {
                    VesselError::Network(format!("initialize embedded BitTorrent engine: {err}"))
                })
            })
            .await?;
        Ok(Arc::clone(session))
    }

    /// Stops active P2P playback sessions, unregisters their proxy tokens, and deletes ephemeral files.
    /// Independent `TorrentSessionPurpose::Download` sessions are preserved so offline downloads keep running.
    pub async fn stop_all_sessions(&self, proxy: &ProxyServer) {
        #[cfg(not(target_os = "ios"))]
        {
            let to_stop: Vec<ActiveTorrent> = {
                let mut guard = self.active.lock().await;
                let mut remaining = Vec::with_capacity(guard.len());
                let mut stopped = Vec::new();
                for entry in guard.drain(..) {
                    if entry.purpose == TorrentSessionPurpose::Playback {
                        stopped.push(entry);
                    } else {
                        remaining.push(entry);
                    }
                }
                *guard = remaining;
                stopped
            };
            for entry in &to_stop {
                proxy.unregister_torrent_stream(&entry.proxy_token);
            }
            if let Some(session) = self.session.get() {
                for entry in to_stop {
                    let _ = session
                        .delete(TorrentIdOrHash::Id(entry.torrent_id), true)
                        .await;
                }
            }
        }
        #[cfg(target_os = "ios")]
        {
            let _ = proxy;
        }
    }

    /// Returns live peer & download speed telemetry for the active P2P playback torrent, if any.
    pub async fn active_playback_stats(&self) -> Option<TorrentLiveStats> {
        #[cfg(not(target_os = "ios"))]
        {
            let guard = self.active.lock().await;
            let entry = guard
                .iter()
                .rev()
                .find(|e| e.purpose == TorrentSessionPurpose::Playback)?;
            let st = entry.handle.stats();
            let (peers, speed_bps) = if let Some(ref live) = st.live {
                let peer_count = live.snapshot.peer_stats.live as u32;
                let bps = (live.download_speed.mbps * 1_000_000.0 / 8.0) as u64;
                (peer_count, bps)
            } else {
                (0, 0)
            };
            Some(TorrentLiveStats {
                peers,
                download_speed_bps: speed_bps,
                downloaded_bytes: st.progress_bytes,
                total_bytes: entry.total_bytes,
            })
        }
        #[cfg(target_os = "ios")]
        {
            None
        }
    }

    /// Opens a magnet URI or info-hash for sequential P2P streaming through `proxy`.
    #[cfg(target_os = "ios")]
    pub async fn open_stream(
        &self,
        _proxy: &ProxyServer,
        _req: &TorrentStreamRequest,
    ) -> VesselResult<OpenedTorrentStream> {
        Err(VesselError::InvalidInput(
            "Embedded P2P BitTorrent streaming is not supported on iOS; configure a Debrid provider in Settings to play torrent streams on iOS."
                .into(),
        ))
    }

    /// Opens a magnet URI or info-hash for an independent offline download session through `proxy`.
    #[cfg(target_os = "ios")]
    pub async fn open_download_stream(
        &self,
        _proxy: &ProxyServer,
        _req: &TorrentStreamRequest,
    ) -> VesselResult<OpenedTorrentStream> {
        Err(VesselError::InvalidInput(
            "Embedded P2P BitTorrent downloads are not supported on iOS; configure a Debrid provider in Settings."
                .into(),
        ))
    }

    /// Opens a magnet URI or info-hash for sequential P2P streaming through `proxy`.
    #[cfg(not(target_os = "ios"))]
    pub async fn open_stream(
        &self,
        proxy: &ProxyServer,
        req: &TorrentStreamRequest,
    ) -> VesselResult<OpenedTorrentStream> {
        self.open_stream_with_purpose(proxy, req, TorrentSessionPurpose::Playback)
            .await
    }

    /// Opens a magnet URI or info-hash for an independent offline download session through `proxy`.
    #[cfg(not(target_os = "ios"))]
    pub async fn open_download_stream(
        &self,
        proxy: &ProxyServer,
        req: &TorrentStreamRequest,
    ) -> VesselResult<OpenedTorrentStream> {
        self.open_stream_with_purpose(proxy, req, TorrentSessionPurpose::Download)
            .await
    }

    #[cfg(not(target_os = "ios"))]
    async fn open_stream_with_purpose(
        &self,
        proxy: &ProxyServer,
        req: &TorrentStreamRequest,
        purpose: TorrentSessionPurpose,
    ) -> VesselResult<OpenedTorrentStream> {
        if purpose == TorrentSessionPurpose::Playback {
            self.stop_all_sessions(proxy).await;
        }

        let magnet = normalize_magnet_uri(&req.magnet_or_hash, req.filename.as_deref(), &req.trackers)?;
        let session = self.get_or_init_session().await?;

        let add_opts = AddTorrentOptions {
            overwrite: true,
            ..Default::default()
        };

        let added = tokio::time::timeout(
            METADATA_TIMEOUT,
            session.add_torrent(AddTorrent::from_url(&magnet), Some(add_opts)),
        )
        .await
        .map_err(|_| {
            VesselError::Network(
                "Timed out waiting for torrent peers and metadata (35s). Try another source with more seeders."
                    .into(),
            )
        })?
        .map_err(|err| VesselError::Network(format!("add P2P torrent: {err}")))?;

        let (torrent_id, handle) = match added {
            AddTorrentResponse::Added(id, h) | AddTorrentResponse::AlreadyManaged(id, h) => (id, h),
            AddTorrentResponse::ListOnly(_) => {
                return Err(VesselError::Network(
                    "torrent resolved in list-only mode".into(),
                ));
            }
        };

        tokio::time::timeout(METADATA_TIMEOUT, handle.wait_until_initialized())
            .await
            .map_err(|_| {
                VesselError::Network(
                    "Timed out initializing torrent metadata (35s). Try a torrent with more seeders."
                        .into(),
                )
            })?
            .map_err(|err| VesselError::Network(format!("initialize torrent metadata: {err}")))?;

        let file_candidates: Vec<TorrentFileCandidate> = handle
            .with_metadata(|meta| {
                meta.file_infos
                    .iter()
                    .enumerate()
                    .map(|(idx, info)| TorrentFileCandidate {
                        id: idx.to_string(),
                        index: idx,
                        path: info.relative_filename.to_string_lossy().into_owned(),
                        size_bytes: info.len,
                    })
                    .collect()
            })
            .map_err(|err| VesselError::Network(format!("read torrent file list: {err}")))?;

        if file_candidates.is_empty() {
            let _ = session.delete(TorrentIdOrHash::Id(torrent_id), true).await;
            return Err(VesselError::NotFound(
                "torrent contains no playable files".into(),
            ));
        }

        let target = TorrentTarget {
            info_hash: None,
            file_index: req.file_index,
            filename: req.filename.clone(),
            season: req.season,
            episode: req.episode,
        };
        let picked = select_best_file(&file_candidates, &target)
            .or_else(|| file_candidates.iter().max_by_key(|f| f.size_bytes))
            .ok_or_else(|| VesselError::NotFound("no playable video file in torrent".into()))?
            .clone();

        // Restrict download to the selected video file to avoid wasting bandwidth/disk on season packs.
        let _ = session
            .update_only_files(&handle, &std::collections::HashSet::from([picked.index]))
            .await;

        // Pre-buffer the initial bytes for Playback so ExoPlayer/MPV never hits an immediate read timeout.
        if purpose == TorrentSessionPurpose::Playback && picked.size_bytes > 0 {
            let target_prebuf = (picked.size_bytes as usize).min(PREBUFFER_BYTES);
            if let Ok(mut pre_stream) = handle.clone().stream(picked.index).await {
                let mut buf = vec![0u8; 64 * 1024];
                let mut got = 0usize;
                let _ = tokio::time::timeout(PREBUFFER_TIMEOUT, async {
                    while got < target_prebuf {
                        let want = (target_prebuf - got).min(buf.len());
                        match pre_stream.read(&mut buf[..want]).await {
                            Ok(0) => break,
                            Ok(n) => got += n,
                            Err(_) => break,
                        }
                    }
                })
                .await;
            }
        }

        let content_type = infer_video_content_type(&picked.path).to_owned();
        let source = Arc::new(RqbitStreamSource {
            handle: Arc::clone(&handle),
            file_id: picked.index,
            filename: picked.path.clone(),
            content_type: content_type.clone(),
            total_bytes: picked.size_bytes,
        });

        let (proxy_token, local_url) = proxy.register_torrent_stream(source)?;

        self.active.lock().await.push(ActiveTorrent {
            torrent_id,
            proxy_token: proxy_token.clone(),
            purpose,
            handle,
            total_bytes: picked.size_bytes,
        });

        Ok(OpenedTorrentStream {
            local_url,
            proxy_token,
            filename: picked.path,
            size_bytes: picked.size_bytes,
            content_type,
        })
    }
}

pub fn normalize_magnet_uri(
    raw: &str,
    filename: Option<&str>,
    trackers: &[String],
) -> VesselResult<String> {
    let trimmed = raw.trim();
    if trimmed.is_empty() {
        return Err(VesselError::InvalidInput(
            "empty torrent magnet or info-hash".into(),
        ));
    }

    let mut magnet = if trimmed.to_ascii_lowercase().starts_with("magnet:?") {
        trimmed.to_owned()
    } else if trimmed.len() == 40 && trimmed.bytes().all(|b| b.is_ascii_hexdigit()) {
        format!("magnet:?xt=urn:btih:{}", trimmed.to_ascii_lowercase())
    } else {
        return Err(VesselError::InvalidInput(format!(
            "unsupported torrent reference '{trimmed}'"
        )));
    };

    if let Some(name) = filename.map(str::trim).filter(|s| !s.is_empty())
        && !magnet.contains("&dn=")
    {
        magnet.push_str("&dn=");
        magnet.push_str(&percent_encode_component(name));
    }

    let has_any_tracker = magnet.contains("&tr=");
    if !trackers.is_empty() {
        for tr in trackers {
            let clean = tr.trim().strip_prefix("tracker:").unwrap_or(tr.trim());
            if !clean.is_empty() && !magnet.contains(clean) {
                magnet.push_str("&tr=");
                magnet.push_str(&percent_encode_component(clean));
            }
        }
    } else if !has_any_tracker {
        for tr in DEFAULT_PUBLIC_TRACKERS {
            magnet.push_str("&tr=");
            magnet.push_str(&percent_encode_component(tr));
        }
    }

    Ok(magnet)
}

fn percent_encode_component(input: &str) -> String {
    let mut out = String::with_capacity(input.len());
    for b in input.bytes() {
        if b.is_ascii_alphanumeric() || matches!(b, b'-' | b'_' | b'.' | b'~') {
            out.push(b as char);
        } else {
            out.push_str(&format!("%{b:02X}"));
        }
    }
    out
}

pub fn infer_video_content_type(path: &str) -> &'static str {
    let lower = path.to_ascii_lowercase();
    if lower.ends_with(".mp4") || lower.ends_with(".m4v") {
        "video/mp4"
    } else if lower.ends_with(".mkv") {
        "video/x-matroska"
    } else if lower.ends_with(".webm") {
        "video/webm"
    } else if lower.ends_with(".avi") {
        "video/x-msvideo"
    } else if lower.ends_with(".mov") {
        "video/quicktime"
    } else if lower.ends_with(".ts") {
        "video/mp2t"
    } else {
        "application/octet-stream"
    }
}

#[cfg(test)]
mod tests {
    use super::{infer_video_content_type, normalize_magnet_uri};

    #[test]
    fn normalizes_raw_info_hash_and_appends_trackers() {
        let hash = "ABCDEF0123456789ABCDEF0123456789ABCDEF01";
        let magnet = normalize_magnet_uri(hash, Some("Show.S01E01.mkv"), &[]).expect("magnet");
        assert!(magnet.starts_with("magnet:?xt=urn:btih:abcdef0123456789abcdef0123456789abcdef01"));
        assert!(magnet.contains("&dn=Show.S01E01.mkv"));
        assert!(magnet.contains("&tr=udp%3A%2F%2Ftracker.opentrackr.org"));
    }

    #[test]
    fn infers_standard_video_mime_types() {
        assert_eq!(infer_video_content_type("movie.mkv"), "video/x-matroska");
        assert_eq!(infer_video_content_type("movie.mp4"), "video/mp4");
        assert_eq!(infer_video_content_type("clip.webm"), "video/webm");
    }
}
