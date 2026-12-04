//! End-to-end encrypted Vessel Cloud sync client (`AES-256-GCM` + `gzip` + 6-digit PIN pairing).

use std::fmt::Write as _;
use std::io::{Read, Write};
use std::sync::Arc;
use std::time::{SystemTime, UNIX_EPOCH};

use aes_gcm::aead::{Aead, KeyInit};
use aes_gcm::{Aes256Gcm, Nonce};
use base64::Engine;
use base64::engine::general_purpose::URL_SAFE_NO_PAD;
use flate2::Compression;
use flate2::read::GzDecoder;
use flate2::write::GzEncoder;
use qrcode::{Color, QrCode};
use sha2::{Digest, Sha256};
use tokio::sync::Mutex;
use vessel_domain::{
    SecretStore, VesselCloudPairingPrompt, VesselError, VesselResult, http_client_builder,
};
use vessel_storage::{CloudSyncSnapshot, SqliteStorage, SyncMergeStats};

use crate::drive_sync::{CloudSyncResult, SyncMergeStatsReport};

pub const DEFAULT_VESSEL_CLOUD_URL: &str = "https://vessel.falsis.workers.dev";
pub const VESSEL_CLOUD_KEY_SECRET: &str = "cloud.vessel.sync_key";
const STATE_VESSEL_LAST_SYNCED: &str = "vessel_cloud_last_synced_at";
const STATE_VESSEL_LAST_ERROR: &str = "vessel_cloud_last_error";

const SNAPSHOT_MAGIC: &[u8; 4] = b"VSL1";
const PAIR_MAGIC: &[u8; 4] = b"VLP1";
const NONCE_LEN: usize = 12;

/// Local snapshot summary for Vessel Cloud status display.
#[derive(Debug, Clone, Default)]
pub struct VesselCloudLocalStatus {
    pub connected: bool,
    pub key_preview: Option<String>,
    pub last_synced_at: Option<String>,
    pub last_error: Option<String>,
}

/// Zero-knowledge encrypted snapshot sync and 6-digit PIN device pairing client.
#[derive(Clone)]
pub struct VesselCloudSyncClient {
    secrets: Arc<dyn SecretStore>,
    storage: Arc<SqliteStorage>,
    http: reqwest::Client,
    base_url: String,
    sync_lock: Arc<Mutex<()>>,
}

impl std::fmt::Debug for VesselCloudSyncClient {
    fn fmt(&self, f: &mut std::fmt::Formatter<'_>) -> std::fmt::Result {
        f.debug_struct("VesselCloudSyncClient")
            .field("base_url", &self.base_url)
            .finish_non_exhaustive()
    }
}

impl VesselCloudSyncClient {
    pub fn new(secrets: Arc<dyn SecretStore>, storage: Arc<SqliteStorage>) -> VesselResult<Self> {
        Self::with_endpoint(secrets, storage, DEFAULT_VESSEL_CLOUD_URL)
    }

    pub fn with_endpoint(
        secrets: Arc<dyn SecretStore>,
        storage: Arc<SqliteStorage>,
        base_url: impl Into<String>,
    ) -> VesselResult<Self> {
        let http = http_client_builder()
            .connect_timeout(std::time::Duration::from_secs(10))
            .timeout(std::time::Duration::from_secs(30))
            .build()
            .map_err(|err| VesselError::Network(format!("build vessel cloud client: {err}")))?;
        Ok(Self {
            secrets,
            storage,
            http,
            base_url: base_url.into().trim_end_matches('/').to_owned(),
            sync_lock: Arc::new(Mutex::new(())),
        })
    }

    pub async fn is_connected(&self) -> VesselResult<bool> {
        Ok(self
            .secrets
            .get(VESSEL_CLOUD_KEY_SECRET)
            .await?
            .is_some_and(|v| !v.trim().is_empty()))
    }

    pub async fn local_status(&self) -> VesselResult<VesselCloudLocalStatus> {
        let key = self
            .secrets
            .get(VESSEL_CLOUD_KEY_SECRET)
            .await?
            .map(|s| s.trim().to_owned())
            .filter(|s| !s.is_empty());
        let connected = key.is_some();
        let key_preview = key.as_deref().map(mask_sync_key);
        let last_synced_at = self
            .storage
            .get_sync_state(STATE_VESSEL_LAST_SYNCED)
            .await?;
        let last_error = self
            .storage
            .get_sync_state(STATE_VESSEL_LAST_ERROR)
            .await?
            .filter(|s| !s.is_empty());

        Ok(VesselCloudLocalStatus {
            connected,
            key_preview,
            last_synced_at,
            last_error,
        })
    }

    /// Generates a fresh 256-bit recovery key, stores it in `SecretStore`, and runs an initial sync.
    pub async fn create_new_cloud(&self) -> VesselResult<CloudSyncResult> {
        let key = generate_sync_key()?;
        self.secrets.set(VESSEL_CLOUD_KEY_SECRET, &key).await?;
        let _ = self
            .storage
            .set_sync_state(STATE_VESSEL_LAST_ERROR, "")
            .await;
        self.sync_now().await
    }

    /// Returns the raw recovery key stored in `SecretStore`.
    pub async fn get_recovery_key(&self) -> VesselResult<String> {
        self.secrets
            .get(VESSEL_CLOUD_KEY_SECRET)
            .await?
            .map(|s| s.trim().to_owned())
            .filter(|s| !s.is_empty())
            .ok_or_else(|| VesselError::NotFound("Vessel Cloud is not connected".into()))
    }

    /// Connects this device using an existing recovery key and performs an immediate two-way sync.
    pub async fn connect_with_recovery_key(&self, raw_key: &str) -> VesselResult<CloudSyncResult> {
        let normalized = normalize_sync_key(raw_key)?;
        let prev = self.secrets.get(VESSEL_CLOUD_KEY_SECRET).await?;
        self.secrets
            .set(VESSEL_CLOUD_KEY_SECRET, &normalized)
            .await?;
        match self.sync_now().await {
            Ok(res) => Ok(res),
            Err(err) => {
                match prev {
                    Some(old) => {
                        let _ = self.secrets.set(VESSEL_CLOUD_KEY_SECRET, &old).await;
                    }
                    None => {
                        let _ = self.secrets.delete(VESSEL_CLOUD_KEY_SECRET).await;
                    }
                }
                Err(err)
            }
        }
    }

    /// Creates a 6-digit temporary pairing PIN + QR payload on a new device.
    pub fn start_pairing_pin(&self) -> VesselResult<VesselCloudPairingPrompt> {
        let pin = generate_six_digit_pin()?;
        let qr_payload = format!("vessel://pair?pin={pin}");
        let qr_rows = encode_qr_rows(&qr_payload);
        Ok(VesselCloudPairingPrompt {
            qr_payload,
            qr_rows,
            pin,
            expires_in_secs: 180,
        })
    }

    /// Approves a waiting device's 6-digit pairing PIN from an already-connected device.
    pub async fn approve_pairing_pin(&self, raw_pin: &str) -> VesselResult<()> {
        let pin = normalize_pairing_pin(raw_pin)?;
        let sync_key = self.get_recovery_key().await?;
        let pair_id = derive_pair_id(&pin);
        let pair_enc_key = derive_pair_encryption_key(&pin);
        let encrypted = encrypt_bytes(PAIR_MAGIC, &pair_enc_key, sync_key.as_bytes())?;

        let resp = self
            .http
            .put(format!("{}/pair", self.base_url))
            .header("X-Pair-Id", &pair_id)
            .header("Content-Type", "application/octet-stream")
            .body(encrypted)
            .send()
            .await
            .map_err(|err| VesselError::Network(format!("vessel cloud approve pair: {err}")))?;
        let status = resp.status();
        if !status.is_success() {
            let text = resp.text().await.unwrap_or_default();
            return Err(VesselError::Network(format!(
                "vessel cloud approve pair HTTP {status}: {}",
                text.trim()
            )));
        }
        Ok(())
    }

    /// Polls the worker once for an encrypted `Sync Key` matching `pin`.
    /// Returns `Ok(None)` while waiting, or `Ok(Some(sync_result))` once paired & synced.
    pub async fn poll_pairing_pin(&self, raw_pin: &str) -> VesselResult<Option<CloudSyncResult>> {
        let pin = normalize_pairing_pin(raw_pin)?;
        let pair_id = derive_pair_id(&pin);
        let resp = self
            .http
            .get(format!("{}/pair", self.base_url))
            .header("X-Pair-Id", &pair_id)
            .send()
            .await
            .map_err(|err| VesselError::Network(format!("vessel cloud poll pair: {err}")))?;

        let status = resp.status();
        if status.as_u16() == 404 {
            return Ok(None);
        }
        if !status.is_success() {
            let text = resp.text().await.unwrap_or_default();
            return Err(VesselError::Network(format!(
                "vessel cloud poll pair HTTP {status}: {}",
                text.trim()
            )));
        }
        let body = resp
            .bytes()
            .await
            .map_err(|err| VesselError::Network(format!("read vessel cloud pair body: {err}")))?;

        let pair_enc_key = derive_pair_encryption_key(&pin);
        let plain = decrypt_bytes(PAIR_MAGIC, &pair_enc_key, &body)?;
        let key_str = String::from_utf8(plain)
            .map_err(|err| VesselError::Storage(format!("decode paired sync key: {err}")))?;
        let normalized = normalize_sync_key(&key_str)?;

        // Delete temporary pairing blob immediately so it stays single-use.
        let _ = self
            .http
            .delete(format!("{}/pair", self.base_url))
            .header("X-Pair-Id", &pair_id)
            .send()
            .await;

        self.secrets
            .set(VESSEL_CLOUD_KEY_SECRET, &normalized)
            .await?;
        let _ = self
            .storage
            .set_sync_state(STATE_VESSEL_LAST_ERROR, "")
            .await;
        let synced = self.sync_now().await?;
        Ok(Some(synced))
    }

    /// Disconnects Vessel Cloud on this device without deleting remote encrypted backups.
    pub async fn disconnect(&self) -> VesselResult<()> {
        self.secrets.delete(VESSEL_CLOUD_KEY_SECRET).await?;
        self.storage
            .set_sync_state(STATE_VESSEL_LAST_ERROR, "")
            .await?;
        Ok(())
    }

    /// Executes an encrypted two-way LWW + SQLite tombstone sync with Vessel Cloud.
    pub async fn sync_now(&self) -> VesselResult<CloudSyncResult> {
        let _guard = self.sync_lock.lock().await;
        let outcome = self.sync_now_inner().await;
        match &outcome {
            Ok(_) => {
                let _ = self
                    .storage
                    .set_sync_state(STATE_VESSEL_LAST_ERROR, "")
                    .await;
                let _ = self
                    .storage
                    .set_sync_state(STATE_VESSEL_LAST_SYNCED, &utc_iso_now())
                    .await;
            }
            Err(err) => {
                let _ = self
                    .storage
                    .set_sync_state(STATE_VESSEL_LAST_ERROR, &err.to_string())
                    .await;
            }
        }
        outcome
    }

    async fn sync_now_inner(&self) -> VesselResult<CloudSyncResult> {
        let sync_key = self.get_recovery_key().await?;
        let sync_id = derive_sync_id(&sync_key);
        let enc_key = derive_sync_encryption_key(&sync_key);

        let remote_snapshot = self.download_encrypted_snapshot(&sync_id, &enc_key).await?;
        let merge_stats = if let Some(remote) = remote_snapshot {
            self.storage.merge_sync_snapshot(remote).await?
        } else {
            SyncMergeStats::default()
        };

        let merged_snapshot = self.storage.export_sync_snapshot().await?;
        self.upload_encrypted_snapshot(&sync_id, &enc_key, &merged_snapshot)
            .await?;

        let _ = self
            .storage
            .set_sync_state(STATE_VESSEL_LAST_SYNCED, &utc_iso_now())
            .await;
        let _ = self
            .storage
            .set_sync_state(STATE_VESSEL_LAST_ERROR, "")
            .await;

        Ok(CloudSyncResult {
            uploaded_file_id: sync_id,
            merge: SyncMergeStatsReport::from(merge_stats),
            status: Default::default(),
        })
    }

    async fn download_encrypted_snapshot(
        &self,
        sync_id: &str,
        enc_key: &[u8; 32],
    ) -> VesselResult<Option<CloudSyncSnapshot>> {
        let resp = self
            .http
            .get(format!("{}/sync", self.base_url))
            .header("X-Sync-Id", sync_id)
            .send()
            .await
            .map_err(|err| VesselError::Network(format!("vessel cloud download: {err}")))?;

        let status = resp.status();
        if status.as_u16() == 404 {
            return Ok(None);
        }
        if !status.is_success() {
            let text = resp.text().await.unwrap_or_default();
            return Err(VesselError::Network(format!(
                "vessel cloud download HTTP {status}: {}",
                text.trim()
            )));
        }

        let encrypted = resp
            .bytes()
            .await
            .map_err(|err| VesselError::Network(format!("read vessel cloud snapshot: {err}")))?;
        let compressed = decrypt_bytes(SNAPSHOT_MAGIC, enc_key, &encrypted)?;

        let mut decoder = GzDecoder::new(&compressed[..]);
        let mut json_bytes = Vec::new();
        decoder.read_to_end(&mut json_bytes).map_err(|err| {
            VesselError::Storage(format!("decompress vessel cloud snapshot: {err}"))
        })?;

        let snapshot: CloudSyncSnapshot = serde_json::from_slice(&json_bytes)
            .map_err(|err| VesselError::Storage(format!("decode vessel cloud snapshot: {err}")))?;
        Ok(Some(snapshot))
    }

    async fn upload_encrypted_snapshot(
        &self,
        sync_id: &str,
        enc_key: &[u8; 32],
        snapshot: &CloudSyncSnapshot,
    ) -> VesselResult<()> {
        let json_bytes = serde_json::to_vec(snapshot)
            .map_err(|err| VesselError::Storage(format!("encode sync snapshot: {err}")))?;
        let mut encoder = GzEncoder::new(Vec::new(), Compression::default());
        encoder
            .write_all(&json_bytes)
            .map_err(|err| VesselError::Storage(format!("compress sync snapshot: {err}")))?;
        let compressed = encoder
            .finish()
            .map_err(|err| VesselError::Storage(format!("finish sync compression: {err}")))?;

        let encrypted = encrypt_bytes(SNAPSHOT_MAGIC, enc_key, &compressed)?;

        let resp = self
            .http
            .put(format!("{}/sync", self.base_url))
            .header("X-Sync-Id", sync_id)
            .header("Content-Type", "application/octet-stream")
            .body(encrypted)
            .send()
            .await
            .map_err(|err| VesselError::Network(format!("vessel cloud upload: {err}")))?;
        let status = resp.status();
        if !status.is_success() {
            let text = resp.text().await.unwrap_or_default();
            return Err(VesselError::Network(format!(
                "vessel cloud upload HTTP {status}: {}",
                text.trim()
            )));
        }
        Ok(())
    }
}

fn generate_sync_key() -> VesselResult<String> {
    let mut bytes = [0u8; 32];
    getrandom::fill(&mut bytes)
        .map_err(|err| VesselError::Storage(format!("generate sync key: {err}")))?;
    Ok(format!("vsl_{}", URL_SAFE_NO_PAD.encode(bytes)))
}

fn normalize_sync_key(raw: &str) -> VesselResult<String> {
    let trimmed = raw.trim();
    let payload = trimmed.strip_prefix("vsl_").ok_or_else(|| {
        VesselError::InvalidInput("Vessel Cloud recovery key must start with 'vsl_'".into())
    })?;
    let decoded = URL_SAFE_NO_PAD.decode(payload).map_err(|err| {
        VesselError::InvalidInput(format!("invalid Vessel Cloud recovery key: {err}"))
    })?;
    if decoded.len() < 16 {
        return Err(VesselError::InvalidInput(
            "Vessel Cloud recovery key is too short".into(),
        ));
    }
    Ok(format!("vsl_{}", URL_SAFE_NO_PAD.encode(decoded)))
}

fn mask_sync_key(key: &str) -> String {
    let trimmed = key.trim();
    if trimmed.len() <= 10 {
        return "vsl_••••".into();
    }
    let suffix = &trimmed[trimmed.len() - 4..];
    format!("vsl_••••{suffix}")
}

fn generate_six_digit_pin() -> VesselResult<String> {
    let mut bytes = [0u8; 4];
    getrandom::fill(&mut bytes)
        .map_err(|err| VesselError::Storage(format!("generate pairing pin: {err}")))?;
    let n = u32::from_le_bytes(bytes) % 1_000_000;
    Ok(format!("{n:06}"))
}

fn encode_qr_rows(payload: &str) -> Vec<String> {
    let Ok(code) = QrCode::new(payload.as_bytes()) else {
        return Vec::new();
    };
    let width = code.width();
    code.to_colors()
        .chunks(width)
        .map(|row| {
            row.iter()
                .map(|c| if *c == Color::Dark { '1' } else { '0' })
                .collect()
        })
        .collect()
}

fn normalize_pairing_pin(raw: &str) -> VesselResult<String> {
    let digits: String = raw.chars().filter(|c| c.is_ascii_digit()).collect();
    if digits.len() != 6 {
        return Err(VesselError::InvalidInput(
            "pairing PIN must be exactly 6 digits".into(),
        ));
    }
    Ok(digits)
}

fn sha256_hex(domain_sep: &str, input: &str) -> String {
    let mut hasher = Sha256::new();
    hasher.update(domain_sep.as_bytes());
    hasher.update(input.as_bytes());
    let digest = hasher.finalize();
    let mut out = String::with_capacity(64);
    for byte in digest {
        let _ = write!(&mut out, "{byte:02x}");
    }
    out
}

fn sha256_key(domain_sep: &str, input: &str) -> [u8; 32] {
    let mut hasher = Sha256::new();
    hasher.update(domain_sep.as_bytes());
    hasher.update(input.as_bytes());
    let digest = hasher.finalize();
    let mut out = [0u8; 32];
    out.copy_from_slice(&digest);
    out
}

fn derive_sync_id(sync_key: &str) -> String {
    sha256_hex("vessel-cloud-id-v1:", sync_key)
}

fn derive_sync_encryption_key(sync_key: &str) -> [u8; 32] {
    sha256_key("vessel-cloud-enc-v1:", sync_key)
}

fn derive_pair_id(pin: &str) -> String {
    sha256_hex("vessel-pair-id-v1:", pin)
}

fn derive_pair_encryption_key(pin: &str) -> [u8; 32] {
    sha256_key("vessel-pair-enc-v1:", pin)
}

fn encrypt_bytes(magic: &[u8; 4], key_bytes: &[u8; 32], plaintext: &[u8]) -> VesselResult<Vec<u8>> {
    let cipher = Aes256Gcm::new_from_slice(key_bytes)
        .map_err(|err| VesselError::Storage(format!("init aes-256-gcm: {err}")))?;
    let mut nonce_bytes = [0u8; NONCE_LEN];
    getrandom::fill(&mut nonce_bytes)
        .map_err(|err| VesselError::Storage(format!("generate aes nonce: {err}")))?;
    let nonce = Nonce::from(nonce_bytes);
    let ciphertext = cipher
        .encrypt(&nonce, plaintext)
        .map_err(|err| VesselError::Storage(format!("encrypt vessel cloud payload: {err}")))?;

    let mut out = Vec::with_capacity(4 + NONCE_LEN + ciphertext.len());
    out.extend_from_slice(magic);
    out.extend_from_slice(&nonce_bytes);
    out.extend_from_slice(&ciphertext);
    Ok(out)
}

fn decrypt_bytes(magic: &[u8; 4], key_bytes: &[u8; 32], payload: &[u8]) -> VesselResult<Vec<u8>> {
    if payload.len() < 4 + NONCE_LEN + 16 || &payload[..4] != magic {
        return Err(VesselError::InvalidInput(
            "invalid or corrupted Vessel Cloud encrypted payload".into(),
        ));
    }
    let nonce = Nonce::try_from(&payload[4..4 + NONCE_LEN])
        .map_err(|_| VesselError::InvalidInput("invalid or corrupted Vessel Cloud nonce".into()))?;
    let ciphertext = &payload[4 + NONCE_LEN..];
    let cipher = Aes256Gcm::new_from_slice(key_bytes)
        .map_err(|err| VesselError::Storage(format!("init aes-256-gcm: {err}")))?;
    cipher
        .decrypt(&nonce, ciphertext)
        .map_err(|_| VesselError::InvalidInput("decryption failed: invalid key or PIN".into()))
}

fn utc_iso_now() -> String {
    let secs = SystemTime::now()
        .duration_since(UNIX_EPOCH)
        .map_or(0, |d| d.as_secs());
    let days = (secs / 86_400) as i64;
    let rem = secs % 86_400;
    let hour = rem / 3_600;
    let min = (rem % 3_600) / 60;
    let sec = rem % 60;
    let z = days + 719_468;
    let era = if z >= 0 { z } else { z - 146_096 } / 146_097;
    let doe = (z - era * 146_097) as u64;
    let yoe = (doe - doe / 1_460 + doe / 36_524 - doe / 146_096) / 365;
    let y = (yoe as i64) + era * 400;
    let doy = doe - (365 * yoe + yoe / 4 - yoe / 100);
    let mp = (5 * doy + 2) / 153;
    let d = doy - (153 * mp + 2) / 5 + 1;
    let m = if mp < 10 { mp + 3 } else { mp - 9 };
    let year = y + i64::from(m <= 2);
    format!("{year:04}-{m:02}-{d:02}T{hour:02}:{min:02}:{sec:02}Z")
}

#[cfg(test)]
mod tests {
    use std::collections::{BTreeMap, HashMap};
    use std::sync::Arc;

    use axum::Router;
    use axum::body::Bytes;
    use axum::http::{HeaderMap, StatusCode};
    use axum::routing::get;
    use tokio::net::TcpListener;
    use tokio::sync::Mutex;
    use vessel_domain::{
        LibraryItem, LibraryStatus, MediaRef, MediaType, PluginId, SecretStore, StoragePort,
        VesselResult,
    };
    use vessel_storage::{SqliteStorage, StorageActor};

    use super::VesselCloudSyncClient;

    #[derive(Default)]
    struct MemSecrets {
        map: Mutex<BTreeMap<String, String>>,
    }

    #[async_trait::async_trait]
    impl SecretStore for MemSecrets {
        async fn get(&self, key: &str) -> VesselResult<Option<String>> {
            Ok(self.map.lock().await.get(key).cloned())
        }

        async fn set(&self, key: &str, value: &str) -> VesselResult<()> {
            self.map
                .lock()
                .await
                .insert(key.to_owned(), value.to_owned());
            Ok(())
        }

        async fn delete(&self, key: &str) -> VesselResult<()> {
            self.map.lock().await.remove(key);
            Ok(())
        }
    }

    async fn spawn_mock_worker() -> String {
        let sync_blobs = Arc::new(Mutex::new(HashMap::<String, Vec<u8>>::new()));
        let pair_blobs = Arc::new(Mutex::new(HashMap::<String, Vec<u8>>::new()));

        let s_get = Arc::clone(&sync_blobs);
        let s_put = Arc::clone(&sync_blobs);
        let p_get = Arc::clone(&pair_blobs);
        let p_put = Arc::clone(&pair_blobs);
        let p_del = Arc::clone(&pair_blobs);

        let app = Router::new()
            .route(
                "/sync",
                get(move |headers: HeaderMap| {
                    let store = Arc::clone(&s_get);
                    async move {
                        let Some(id) = headers.get("x-sync-id").and_then(|v| v.to_str().ok())
                        else {
                            return (StatusCode::BAD_REQUEST, Vec::new());
                        };
                        match store.lock().await.get(id).cloned() {
                            Some(data) => (StatusCode::OK, data),
                            None => (StatusCode::NOT_FOUND, Vec::new()),
                        }
                    }
                })
                .put(move |headers: HeaderMap, body: Bytes| {
                    let store = Arc::clone(&s_put);
                    async move {
                        let Some(id) = headers.get("x-sync-id").and_then(|v| v.to_str().ok())
                        else {
                            return StatusCode::BAD_REQUEST;
                        };
                        store.lock().await.insert(id.to_owned(), body.to_vec());
                        StatusCode::OK
                    }
                }),
            )
            .route(
                "/pair",
                get(move |headers: HeaderMap| {
                    let store = Arc::clone(&p_get);
                    async move {
                        let Some(id) = headers.get("x-pair-id").and_then(|v| v.to_str().ok())
                        else {
                            return (StatusCode::BAD_REQUEST, Vec::new());
                        };
                        match store.lock().await.get(id).cloned() {
                            Some(data) => (StatusCode::OK, data),
                            None => (StatusCode::NOT_FOUND, Vec::new()),
                        }
                    }
                })
                .put(move |headers: HeaderMap, body: Bytes| {
                    let store = Arc::clone(&p_put);
                    async move {
                        let Some(id) = headers.get("x-pair-id").and_then(|v| v.to_str().ok())
                        else {
                            return StatusCode::BAD_REQUEST;
                        };
                        store.lock().await.insert(id.to_owned(), body.to_vec());
                        StatusCode::OK
                    }
                })
                .delete(move |headers: HeaderMap| {
                    let store = Arc::clone(&p_del);
                    async move {
                        let Some(id) = headers.get("x-pair-id").and_then(|v| v.to_str().ok())
                        else {
                            return StatusCode::BAD_REQUEST;
                        };
                        store.lock().await.remove(id);
                        StatusCode::OK
                    }
                }),
            );

        let listener = TcpListener::bind("127.0.0.1:0").await.expect("bind");
        let addr = listener.local_addr().expect("addr");
        tokio::spawn(async move {
            let _ = axum::serve(listener, app).await;
        });
        format!("http://{addr}")
    }

    #[tokio::test]
    async fn e2ee_sync_and_six_digit_pin_pairing_between_two_devices() {
        let endpoint = spawn_mock_worker().await;

        // Device A creates a Vessel Cloud and stores a library item.
        let actor_a = StorageActor::open_in_memory().await.expect("actor a");
        let storage_a = Arc::new(SqliteStorage::new(actor_a));
        let secrets_a: Arc<dyn SecretStore> = Arc::new(MemSecrets::default());
        let client_a = VesselCloudSyncClient::with_endpoint(
            Arc::clone(&secrets_a),
            Arc::clone(&storage_a),
            &endpoint,
        )
        .expect("client a");

        storage_a
            .upsert_library_item(&LibraryItem {
                media: MediaRef {
                    plugin_id: PluginId::new("anthology").expect("pid"),
                    native_id: "dune-2024".into(),
                },
                canonical_id: Some("tmdb:movie:693134".into()),
                media_type: MediaType::Movie,
                is_anime: false,
                title: "Dune: Part Two".into(),
                poster_url: None,
                year: Some(2024),
                status: LibraryStatus::Watching,
                added_at: "2026-12-01T12:00:00Z".into(),
                updated_at: "2026-12-01T12:00:00Z".into(),
            })
            .await
            .expect("upsert a");

        let created = client_a.create_new_cloud().await.expect("create cloud");
        assert!(!created.uploaded_file_id.is_empty());

        // Device B starts 6-digit PIN pairing.
        let actor_b = StorageActor::open_in_memory().await.expect("actor b");
        let storage_b = Arc::new(SqliteStorage::new(actor_b));
        let secrets_b: Arc<dyn SecretStore> = Arc::new(MemSecrets::default());
        let client_b = VesselCloudSyncClient::with_endpoint(
            Arc::clone(&secrets_b),
            Arc::clone(&storage_b),
            &endpoint,
        )
        .expect("client b");

        let prompt = client_b.start_pairing_pin().expect("pin");
        assert_eq!(prompt.pin.len(), 6);
        assert!(
            client_b
                .poll_pairing_pin(&prompt.pin)
                .await
                .expect("poll 1")
                .is_none()
        );

        // Device A approves the PIN.
        client_a
            .approve_pairing_pin(&prompt.pin)
            .await
            .expect("approve");

        // Device B polls, gets encrypted key, deletes blob, and pulls Device A's library.
        let paired = client_b
            .poll_pairing_pin(&prompt.pin)
            .await
            .expect("poll 2")
            .expect("should pair");
        assert_eq!(paired.merge.library_applied, 1);

        let items_b = storage_b.list_library_items(None).await.expect("list b");
        assert_eq!(items_b.len(), 1);
        assert_eq!(items_b[0].title, "Dune: Part Two");

        // Wrong PIN fails cleanly.
        let wrong_pin = if prompt.pin == "000000" {
            "111111"
        } else {
            "000000"
        };
        assert!(
            client_b
                .poll_pairing_pin(wrong_pin)
                .await
                .expect("wrong")
                .is_none()
        );
    }
}
