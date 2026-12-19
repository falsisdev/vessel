> 🌐 **English** · [Wiki Home](Home)

# Architecture & Rust Crates

Vessel strictly separates **core domain logic** (pure Rust) from **UI shells** (`Tauri v2` + `Vue 3` on Desktop, and `UniFFI` + **Kotlin Jetpack Compose** on Android). This ensures zero business-logic duplication, deterministic testing, and high performance.

---

## High-Level Dataflow Diagram

```mermaid
flowchart LR
    UI["Desktop UI (Vue 3) & Android (Jetpack Compose)"] <-->|Tauri Commands / UniFFI| Engine["vessel-engine (VesselEngine)"]
    Engine --> Pool["PluginPool (18 warm QuickJS sandboxes)"]
    Pool --> RT["vessel-plugin-rt (rquickjs + oxc)"]
    RT -->|SSRF + DomainPolicy| Net["Remote Sites / APIs"]
    Engine --> Meta["vessel-metadata (AniList, Cinemeta, AniZip, TMDB, Jikan, Kitsu, Simkl)"]
    Engine --> Skip["Skip Resolver (Plugin > TheIntroDB > IntroDB > AniSkip)"]
    Engine --> IPTV["vessel-iptv (M3U+, Xtream, XMLTV)"]
    Engine --> DL["vessel-downloader (HLS AES-128 + Range)"]
    Engine --> DB["vessel-storage (SQLite WAL + FTS5 Actor)"]
    Engine --> MPV["vessel-player-mpv (JSON IPC)"]
    Engine --> Proxy["vessel-proxy (127.0.0.1 axum + HMAC-SHA256)"]
    Proxy -->|"Rewritten HLS / Local Offline"| UI
    DL -->|Saves Media + Audio + Subs| Disk["Downloads Directory"]
    Proxy -->|Serves /local/token/...| Disk
```

---

## Workspace Crates Overview (10 Rust Crates + 2 App Shells)

| Crate / App | Role & Responsibilities |
| :--- | :--- |
| **`vessel-ffi`** | `UniFFI` (`0.29`) native bridge wrapping `VesselEngine`, multi-thread Tokio runtime, and streaming `EngineEventListener` callbacks into Kotlin bindings (`apps/android`). |
| **`apps/android`** | Kotlin **Jetpack Compose + Material 3 Adaptive (`NavigationSuiteScaffold`) + Media3 ExoPlayer** Android app (Phone, Tablet & Chromebook) sharing the exact `ThemeSpec`, 12 locales, Skip Segments, Downloads, IPTV & Extensions core. |
| **`vessel-domain`** | Pure domain models (`MediaSummary`, `MediaDetail`, `Episode`, `StreamCandidate`, `SubtitleTrack`, `SkipSegment`, `PluginManifest`, `DomainSession`, `ThemeSpec`, `UiPreferences`), `VesselError` (including `DomainBlocked` & `ChallengeRequired`), `StoragePort`, `ChallengeResolver`, `ContentProvider`, `EventSink`, `SecretStore`, `VesselPaths`. |
| **`vessel-storage`** | Single-writer SQLite (`rusqlite` `bundled` + `WAL` + `FTS5`) actor thread preventing `SQLITE_BUSY`. Persists library watch statuses, dual-coordinate watch progress, episode snapshots (for next-episode Continue Watching), plugin domain grants, TTL-bound WebView `domain_sessions`, KV store, settings, metadata cache, IPTV channels + EPG, download queue rows, and `.backup.vessel` export/import (`Merge` & `Overwrite`). |
| **`vessel-proxy`** | Ephemeral `127.0.0.1:0` `axum` + `reqwest` (`rustls`) HTTP server. Signs sub-URLs with per-session `HMAC-SHA256` keys to block open-relay abuse, rewrites `.m3u8` playlists (`#EXT-X-KEY`, `#EXT-X-MAP`, `#EXT-X-MEDIA`, `#EXT-X-STREAM-INF`), handles HTTP `206` Range requests, serves seekable P2P torrent streams (`/torrent/<token>/stream`), injects Smart Proxy & persisted `DomainSession` `Cookie`/`User-Agent` headers, and serves local downloaded files (`/local/<token>/...`) with strict path-traversal guards. |
| **`vessel-plugin-rt`** | Sandboxed `rquickjs` (`AsyncRuntime`) + `oxc` TypeScript stripper (`TsCompileCache` persisted in SQLite). Enforces device-RAM-aware heap/stack/timeout limits, `SourceResolver` (`https://`, `gh:`, `gl:`, live Gist registry, `vessel://install`, Dev Mode), `DomainPolicy` with DNS-resolved SSRF checks, single-flight `WebViewCoordinator` for transparent Cloudflare challenge resolution & `{ webview: true }` fetches, full Stremio v3 (`catalog`, `meta`, `stream`, `subtitles`) & Nuvio scraper compatibility shims, and `vessel.*` host SDK bridges. |
| **`vessel-debrid`** | Multi-provider Debrid orchestrator supporting **Real-Debrid**, **TorBox**, **AllDebrid**, **Premiumize**, and community Debrid plugins (bulk instant-cache probe, episode matching, cloud management). |
| **`vessel-torrent`** | Lazy-initialized embedded P2P BitTorrent sequential streaming engine (`librqbit` with `rust-tls`, pre-buffering, independent playback vs. download sessions, and automatic ephemeral cleanup). |
| **`vessel-metadata`** | Background metadata enrichment (AniList GraphQL, Cinemeta IMDb, AniZip episode stills/mappings, optional TMDB key), `(season, episode) ↔ absolute_episode` coordinate translation, placeholder title cleanup, and validated skip-segment resolution (`TheIntroDB`, `IntroDB`, `AniSkip`). |
| **`vessel-iptv`** | M3U+ attribute parser, Xtream Codes API client, XMLTV EPG parser (timezone-aware `Now`/`Next`), deterministic channel IDs, and custom `User-Agent` stream builder. |
| **`vessel-downloader`** | Concurrent offline media downloader. Direct streams probe HTTP `Accept-Ranges` and run parallel chunk transfers; HLS streams parse master playlists, bundle selected video + all audio `EXT-X-MEDIA` + subtitle tracks, decrypt AES-128 segments across **8 workers**, support cooperative `tokio::select!` + `join_set.abort_all()` instant Pause/Delete, and advance queued jobs automatically. |
| **`vessel-player-mpv`** | External native `mpv` JSON IPC socket controller forwarding play/pause, seek, `time-pos`, `eof`, `sub-add`, and `sub-delay` commands. |
| **`vessel-engine`** | Pure-Rust `VesselEngine` facade tying every subsystem together, managing the **18-slot LRU warm `PluginPool` (`5-minute` idle TTL)**, orchestrating parallel streaming search with cancellation, background enrichment, proxy tokens, and local playback resolution. |
| **`apps/desktop`** | Thin **Tauri v2** Rust host (`src-tauri`) + **Vue 3 / TypeScript / Vite** shell (`src/`). Exposes typed Tauri commands, emits `EngineEvent` snapshots (`DownloadProgress`, `DomainPrompt`, `PluginLog`, `SearchResult`), checks GitHub Releases, and renders all 7 screens. |

---

## Systematic Error Taxonomy (`VesselError`)

All backend errors follow a deterministic `[Vessel<Variant>Error]: <message>` convention (matching `vessel-domain/src/error.rs`):

- `[VesselNetworkError]: ...` — Upstream HTTP failures, DNS resolution failures, or socket timeouts
- `[VesselTimeoutError]: ...` — Plugin QuickJS watchdog timeout (`15s`) or stream probe timeout
- `[VesselStorageError]: ...` — SQLite constraint, migration, backup, or JSON deserialization errors
- `[VesselDomainBlockedError]: ...` — Blocked plugin HTTP call requiring user domain grant or rejected SSRF private IP target
- `[VesselChallengeRequiredError]: ...` — Interactive bot/Cloudflare challenge requiring user-initiated browser verification (never opens popups automatically)
- `[VesselPluginRuntimeError]: ...` — JS/TS syntax errors, uncaught plugin exceptions, or QuickJS OOM
- `[VesselCancelledError]: ...` — Cooperative task/download pause or search cancellation
- `[VesselInvalidInputError]: ...` — Malformed manifest, path traversal attempt, or invalid parameter

---

## QuickJS Warm Pool & Concurrency Guarantees

- **Warm Plugin Pool (`PluginPool`):** Keeps up to **18** hot isolated `QuickJsContentProvider` runtimes in memory (`5-minute` idle TTL) so repeated clicks on Details / Search / Home stay instant without re-evaluating modules.
- **SQLite Compile Cache (`TsCompileCache`):** Strips TypeScript via `oxc` once per SHA-256 source hash and persists the compiled JavaScript in SQLite.
- **Search Concurrency Cap:** Parallel streaming searches across installed plugins run bounded concurrently and emit results incrementally as each plugin finishes, with instant `CancellationToken` teardown when the user closes or changes queries.
