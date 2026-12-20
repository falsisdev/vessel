<p align="center">
  <img src="assets/banners/vessel-banner-12-cargo-manifest.png" alt="Vessel — Local-First Streaming & Media Center" width="100%" />
</p>

<p align="center">
  <em>Most <strong>ships</strong> dread <strong>Rust</strong>. This <strong>cargo vessel</strong> runs on it — <strong>shipped</strong> with <strong>Cargo</strong>, engineered not to <strong>rust</strong>, <strong>docking</strong> plugins by <strong>manifest</strong> at local <strong>ports</strong>.</em>
</p>

<p align="center">
  <a href="https://github.com/falsisdev/vessel/releases">Releases</a> ·
  <a href="https://github.com/falsisdev/vessel/wiki">Documentation Wiki</a> ·
  <a href="https://github.com/falsisdev/vessel/wiki/Home-tr">Türkçe Wiki</a> ·
  <a href="docs/wiki/Home.md">Offline Docs (<code>docs/wiki/</code>)</a> ·
  <a href="LICENSE">GPL-3.0 License</a>
</p>

**Vessel** is a local-first, cross-platform streaming and media center built from the ground up in **Rust**, **Tauri v2**, **Vue 3 / TypeScript**, and **Kotlin Jetpack Compose (`UniFFI`)**.

---

## Core Principles

- **Local-First & Zero Server Cost:** Plugin execution, SQLite library state, watch progress, metadata caching, skip-segment lookup, offline downloads, and the local HTTP/HLS proxy (`127.0.0.1`) all run directly on your device. Zero telemetry.
- **Replaceable Shell, Permanent Brain:** All business logic lives inside UI-agnostic Rust crates (`vessel-engine` and workspace crates), keeping UI shells thin and portable across Desktop and Android.
- **Self-Contained Plugins + Optional Metadata Enrichment:** Community TypeScript/JavaScript plugins (`rquickjs` + `oxc`) work without external IDs (TMDB/IMDb/AniList) to list episodes or resolve streams, while optional background enrichment adds artwork, synopses, AniZip episode stills/titles, skip segments, and `(season, episode) ↔ absolute_episode` alignment.
- **Modern Cinema UX:** Source resolution before playback, full-screen HUD player with skip buttons and gestures, Smart Continue Watching, Fix Match manual ID overrides, built-in IPTV + XMLTV EPG, and concurrent offline HLS/range downloads.

---

## Implemented Features

### Core Engine & Runtime (Rust)
- **Isolated JS/TS Plugin Runtime & Addon Protocol Support (`vessel-plugin-rt`):** Powered by `rquickjs` + `oxc` TypeScript stripping with SQLite compile caching, ES6 module loading (local Dev Mode directories & `.plugin.vessel` zip packages), device-RAM-aware sandbox limits (`12 MiB` / `1` warm slot / `30s` idle TTL on Android TV & low-RAM devices; `28 MiB` / `6` warm slots / `2-minute` idle TTL on desktop), **JSON HTTP manifest addon compatibility** (`catalog`, `meta`, `stream`, and `subtitles` resources), built-in JS scraper shims (`cheerio`, `axios`, `CryptoJS`, `fetch`), and parallel streaming search with cancellation.
- **Hybrid Debrid & Embedded P2P BitTorrent Streaming (`vessel-debrid` + `vessel-torrent`):** Instant cached playback via **Real-Debrid**, **TorBox**, **AllDebrid**, **Premiumize**, and community Debrid plugins, with automatic fallback to an **embedded pure-Rust P2P BitTorrent sequential streaming engine (`librqbit`)** served over the local HTTP `206` Range proxy with automatic pre-buffering, independent P2P offline downloads, and ephemeral cache cleanup when playback stops (macOS, Windows, Linux, Android).
- **Built-in Plugin SDK (`vessel.*`):** `vessel.http` (with DNS-resolved SSRF protection, per-domain user permission prompts, automatic Cloudflare challenge resolution, and optional `{ webview: true }` JS-rendered fetches), `vessel.html.parse` (`scraper` CSS selectors), `vessel.crypto` (AES-CBC/GCM/CTR/ECB, HMAC-SHA256, MD5/SHA1/SHA256, RC4, Hex/Base64), `vessel.archive` (`unzipEntries`, `gunzip`, and `decodeText` with UTF-8 / `windows-1254` / `iso-8859-9` detection), `vessel.storage` (isolated KV + `settingsSchema` values), `vessel.unpack` (Dean Edwards P.A.C.K.E.R), and `vessel.evalWithEnv`.
- **Hybrid WebView & Cloudflare Session Management (`ChallengeResolver` + `domain_sessions`):** All native Vessel plugins and external manifest addons stay on fast `reqwest` by default and only invoke an isolated system WebView (global quota `1`, per-host single-flight deduplication, popups/downloads/IPC blocked) when a `403/503` Cloudflare challenge is detected or `{ webview: true }` is requested. Solved sessions (`Cookie` + `User-Agent` with TTL) persist in SQLite and are automatically shared with `vessel-proxy` for HLS/media streams; interactive Turnstile/CAPTCHA challenges never steal focus and instead surface a user-triggered **Verify in Browser** banner (`[VesselChallengeRequiredError]`) on Desktop & Android Phone/Tablet (with RAM/feature guards and a clean notice on Android TV).
- **Built-in Containers (`subtitles-container` & `titles-container`):** Ship pre-installed out of the box (can be disabled, never uninstalled):
  - **Titles Container (`titles-container`):** Key-free catalog & metadata provider powered by **Cinemeta (IMDb)** with episode air dates and optional **TMDB** localization.
  - **Subtitles Container (`subtitles-container`):** Multi-language external subtitle search across **OpenSubtitles** (REST API v1 + key-free catalog), **SubDL**, **SubSource**, **TurkceAltyazi.org**, **YIFY Subtitles**, **Addic7ed**, **TVSubtitles.net**, and **Kitsunekko**.
- **Local HTTP / HLS / Torrent Proxy (`vessel-proxy`):** Binds `127.0.0.1:0` using `axum` + `reqwest` (`rustls`), ephemeral stream tokens, `HMAC-SHA256` signed sub-URLs (open-relay protected), HTTP `206` Range pass-through, `.m3u8` playlist rewriting (`#EXT-X-KEY`, `#EXT-X-MAP`, `#EXT-X-MEDIA`), `/torrent/{token}/stream` seekable P2P video streaming, offline loopback file serving with path-traversal guards, and Smart Proxy header injection.
- **Metadata & Skip-Segment Engine (`vessel-metadata`):** Zero-key **AniList**, **Cinemeta (IMDb)**, **MyAnimeList (Jikan)**, **Kitsu**, and **AniZip** enrichment plus optional **TMDB** API key & **Simkl** Client ID support, interactive 6-provider **Fix Match** title search & manual ID overrides, `(season, episode) ↔ absolute_episode` coordinate translation, and multi-source skip segments (**`Plugin > TheIntroDB > IntroDB > AniSkip`**) supporting **Intro**, **Recap**, **Credits**, and **Preview** with duration, season, confidence, and negative-flag guards.
- **Persistence & Backups (`vessel-storage`):** `rusqlite` (`bundled` + `WAL` + `FTS5`) single-writer actor managing library watch statuses, dual-coordinate watch progress, episode snapshots for automatic next-episode advancement, settings, domain grants, metadata cache, IPTV channels, and `.backup.vessel` JSON export/import (`Merge` & `Overwrite`).
- **IPTV & EPG (`vessel-iptv`):** Xtream Codes & M3U+ playlist ingestion, XMLTV EPG parsing (Now/Next), custom per-profile `User-Agent`, and instant SQLite `FTS5` channel search.
- **Offline Downloader (`vessel-downloader`):** Concurrent HTTP `Range` multipart chunk downloads + resume, 8-worker parallel HLS segment downloader with AES-128 decryption, master `EXT-X-MEDIA` audio & subtitle playlist bundling, parallel external subtitle downloads, cooperative instant `pause` / `delete` cancellation, drag-and-drop queue priority reordering, and configurable download folder.
- **External `mpv` Backend (`vessel-player-mpv`):** JSON IPC controller (`time-pos`, `eof`, `sub-add`, `sub-delay`) for native `mpv` handoff when `mpv` is installed.

### Desktop (`apps/desktop`) & Android (`apps/android`) Applications
- **Cinema Home & Editorial Discover:** Opaque cargo-ship-to-bow-logo splash reveal, crossfading spotlight hero with smooth **Ken Burns zoom**, customizable Hero mode (`Full` / `Compact` / `Hidden`) & sources, distinct **Watch Now** vs **More Info** actions, hover edge shelf arrows (`Shift + Wheel` horizontal scroll), drag-and-drop shelf ordering via **Home Feeds**, **Smart Continue Watching** with manual progress editor, and VOD-only Home isolation.
- **Clean Adaptive Player:** Auto-hiding minimal HUD (clean circular top icons, centered transport controls, volume slider + fullscreen on Desktop), OS **MediaSession** integration (hardware media keys + Now Playing artwork), **drag-and-drop local subtitles** (`.srt` / `.vtt` / `.ass`), hover timeline **skip-segment tooltips** (`Intro` / `Recap` / `Credits` / `Preview`), screen lock, one-click skip buttons, in-player **Episodes / Channels**, live **Sources** switcher, multi-track **Audio**, **Dual Subtitles** & **Sync** (`-500ms / +500ms`), Live TV **Go Live** & **Reload Stream** actions, seamless **Mini Preview** & **Audio-Only Bar** on Desktop, external **MPV** handoff, and landscape **Media3 ExoPlayer** + hardware-accelerated **mpvkit (`libmpv` + `libass`)** on Android & Android TV.
- **Rich Details, Full-Page Sources & Live Shortcode Store:** Atmospheric backdrop, inline **overall watch progress bar**, **episode air dates**, **new-episode notification bell**, top-right icon-only **Include Other Sources** & **Fix Match** actions, full-page backdrop **Sources** and **Include Streams From Other Sources** screens on both Desktop and Android, right-click episode context menus, **Live Gist-backed Shortcode Plugin Store**, and **Standalone Plugins** grouping.
- **4-Level Offline Downloads Manager:** Hierarchical **`Content → Season → Episode → Streams`** tree (`Content → Streams` for movies), dedicated offline **Continue Watching** rail, drag-and-drop **Download Queue** reordering, one-click **Open Folder** (Finder / Explorer) & **Clear Finished**, instant Pause/Resume/Delete, and configurable storage directory.
- **Live TV (`Live TV Plugins` + `M3U/Xtream` + `EPG`):** Live TV Plugins tab first with unlimited channels/categories, collapsible **Favorites** bar, widescreen Desktop **2-column Quick Preview** zap player alongside the channel list, configurable Live TV layout, drag-and-drop plugin & category ordering, and direct-to-player streaming with **Go Live** & **Reload**.
- **Streamlined Desktop & Android Customization:** **12 built-in languages**, **11 built-in themes** (+ **Live Theme Studio** with editable hex color inputs, **Dynamic Material You** on Android, `.theme.vessel` file import), native macOS overlay title bar & persisted collapsible left sidebar, **Global Command Palette (`Cmd/Ctrl+K`)**, in-library search & sorting, subtle sidebar update dot badges, independent **Shortcuts & Automations**, TV D-Pad **VesselSlider** controls, built-in **GitHub Release auto-updater**, and `.backup.vessel` file export/import.

---

## Player Shortcuts & Touchpad Controls

| Action | Keyboard | Touchpad Gesture |
| :--- | :--- | :--- |
| Play / Pause | `Space` or `K` | — |
| Seek `-10s` / `+10s` | `←` / `J` and `→` / `L` | Two-finger horizontal swipe |
| Volume Up / Down | `↑` / `↓` | Two-finger vertical swipe |
| Mute / Unmute | `M` | — |
| Subtitles Drawer | `S` | — |
| Next Episode | `N` | — |
| Fill / Fit Screen | — | Two-finger pinch (`Ctrl + wheel`) |
| Fullscreen | `F` or Double-click | — |
| Command Palette | `Cmd/Ctrl + K` | — |
| Toggle Sidebar | `Cmd/Ctrl + B` | — |
| Close Drawer / Unlock / Exit | `Esc` | — |

> **macOS Tip:** Enable **Natural Touchpad Scrolling** under **Settings → Playback & Privacy** if horizontal seek or vertical volume feels inverted on your trackpad.

---

## Documentation & Multilingual Wiki

Comprehensive user guides, architecture internals, keyboard shortcuts, and Plugin SDK manuals are available in the **GitHub Wiki** and mirrored inside [`docs/wiki/`](docs/wiki/Home.md):

- **English (Primary):** [Wiki Home](https://github.com/falsisdev/vessel/wiki) · [Installation](https://github.com/falsisdev/vessel/wiki/Installation-and-Setup) · [User Guide](https://github.com/falsisdev/vessel/wiki/Desktop-App-User-Guide) · [Vessel Studio & Widgets](https://github.com/falsisdev/vessel/wiki/Studio-Customization-and-Widgets) · [OAuth Sync & Trackers](https://github.com/falsisdev/vessel/wiki/OAuth-Sync-and-Trackers-Setup) · [Player & Skip Segments](https://github.com/falsisdev/vessel/wiki/Player-Controls-and-Skip-Segments) · [Offline Downloads](https://github.com/falsisdev/vessel/wiki/Offline-Downloads-and-Queue) · [Live TV & EPG](https://github.com/falsisdev/vessel/wiki/Live-TV-IPTV-and-EPG) · [Metadata & Episode Sync](https://github.com/falsisdev/vessel/wiki/Metadata-and-Episode-Sync) · [Extensions & Repos](https://github.com/falsisdev/vessel/wiki/Extensions-and-Repositories) · [Plugin Development SDK](https://github.com/falsisdev/vessel/wiki/Plugin-Development-SDK) · [Architecture](https://github.com/falsisdev/vessel/wiki/Architecture-and-Crates) · [Themes, i18n & Privacy](https://github.com/falsisdev/vessel/wiki/Themes-Localization-and-Privacy)
- **Multilingual Hubs:** [Türkçe](https://github.com/falsisdev/vessel/wiki/Home-tr) · [Español](https://github.com/falsisdev/vessel/wiki/Home-es) · [Deutsch](https://github.com/falsisdev/vessel/wiki/Home-de) · [Français](https://github.com/falsisdev/vessel/wiki/Home-fr) · [Italiano](https://github.com/falsisdev/vessel/wiki/Home-it) · [Русский](https://github.com/falsisdev/vessel/wiki/Home-ru) · [日本語](https://github.com/falsisdev/vessel/wiki/Home-ja) · [Português](https://github.com/falsisdev/vessel/wiki/Home-pt) · [中文](https://github.com/falsisdev/vessel/wiki/Home-zh) · [العربية](https://github.com/falsisdev/vessel/wiki/Home-ar) · [فارسی](https://github.com/falsisdev/vessel/wiki/Home-fa)

---

## Workspace Layout

```text
vessel/
├── crates/
│   ├── vessel-domain       # Core models, VesselError, ports, SkipSegment, ThemeSpec, UiPreferences
│   ├── vessel-storage      # SQLite (WAL + FTS5) actor, watch progress, episode snapshots, backups, secrets
│   ├── vessel-auth         # Unified OAuth (loopback / deep-link / TV Device Code) & OS Keyring SecretStore
│   ├── vessel-proxy        # Local 127.0.0.1 HTTP/HLS, P2P torrent Range & offline file proxy with HMAC-SHA256
│   ├── vessel-plugin-rt    # QuickJS + oxc TS runtime, SDK bridges, manifest/scraper shims, Gist SourceResolver
│   ├── vessel-debrid       # Real-Debrid, TorBox, AllDebrid, Premiumize & community Debrid orchestration
│   ├── vessel-torrent      # Embedded librqbit P2P BitTorrent sequential streaming & ephemeral cache cleanup
│   ├── vessel-metadata     # AniList / TMDB / Cinemeta / AniZip + TheIntroDB/IntroDB/AniSkip skip segments
│   ├── vessel-trackers     # Bidirectional scrobbling & sync (Trakt, Simkl, AniList, MyAnimeList, Kitsu)
│   ├── vessel-iptv         # Xtream Codes, M3U+, XMLTV EPG, FTS5 channel search
│   ├── vessel-downloader   # Range resume & parallel AES-128 HLS/P2P offline downloader with instant cancel
│   ├── vessel-player-mpv   # mpv JSON IPC playback backend
│   ├── vessel-engine       # Pure-Rust VesselEngine facade orchestrating all subsystems
│   └── vessel-ffi          # UniFFI library powering Android Kotlin bindings
├── apps/
│   ├── desktop/            # Tauri v2 + Vue 3 / TypeScript desktop application (Windows / Linux / macOS)
│   ├── android/            # Kotlin Jetpack Compose + Media3 ExoPlayer / mpvkit Android & Android TV app
│   └── web/                # Astro + Vue 3 + Turso website, live downloads & Addon/Shortcode Store
└── docs/
    └── wiki/               # Multilingual GitHub Wiki sources (English-first + 11 languages)
```

---

## Installation & Download Guide

All official prebuilt installers are published on the [**GitHub Releases**](https://github.com/falsisdev/vessel/releases/latest) page.

### Which Build Should I Download?

| Platform & Device | Download From | File / Package |
| :--- | :--- | :--- |
| **macOS Apple Silicon (M1 / M2 / M3 / M4+)** | [GitHub Releases](https://github.com/falsisdev/vessel/releases/latest) | `*_aarch64.dmg` *(desktop app)* |
| **Windows 10 / 11 (64-bit Intel / AMD)** | [GitHub Releases](https://github.com/falsisdev/vessel/releases/latest) | `*_x64-setup.exe` *(recommended for most PCs)* |
| **Windows 11 ARM64 (Snapdragon / Surface)** | [GitHub Releases](https://github.com/falsisdev/vessel/releases/latest) | `*_arm64-setup.exe` |
| **Windows (32-bit legacy)** | [GitHub Releases](https://github.com/falsisdev/vessel/releases/latest) | `*_x86-setup.exe` |
| **Linux (Any distro — portable)** | [GitHub Releases](https://github.com/falsisdev/vessel/releases/latest) | `*.AppImage` |
| **Ubuntu, Debian, Mint, Pop!\_OS** | [GitHub Releases](https://github.com/falsisdev/vessel/releases/latest) | `*.deb` |
| **Fedora, RHEL, openSUSE, AlmaLinux** | [GitHub Releases](https://github.com/falsisdev/vessel/releases/latest) | `*.rpm` |
| **Steam Deck, Silverblue, Bazzite (Flatpak)** | [GitHub Releases](https://github.com/falsisdev/vessel/releases/latest) | `*.flatpak` |
| **Modern Android Phones, Tablets & Newer Android TV (64-bit ARM)** | [GitHub Releases](https://github.com/falsisdev/vessel/releases/latest) | `*_android_arm64-v8a.apk` *(recommended)* |
| **Older 32-bit Android Phones & Budget Android TV Sticks/Boxes** | [GitHub Releases](https://github.com/falsisdev/vessel/releases/latest) | `*_android_armeabi-v7a.apk` |
| **Intel / AMD Chromebooks & x86\_64 Emulators** | [GitHub Releases](https://github.com/falsisdev/vessel/releases/latest) | `*_android_x86_64.apk` |
| **Unsure which Android ABI?** | [GitHub Releases](https://github.com/falsisdev/vessel/releases/latest) | `*_android_universal.apk` *(works on all Android devices)* |

> **Note:** Intel Macs (`x86_64`) are no longer supported. Release assets are uploaded incrementally as each platform build finishes.

### Android Note (Google Play Protect)
- Because release APKs are distributed outside Google Play, Google Play Protect may scan a newly released APK on the first install/update attempt and briefly show *"App not installed"*. If this happens, simply tap **Install** a second time — it succeeds immediately once the scan completes.

### Linux Note (`.AppImage` & `.flatpak`)
- **AppImage:** Make executable with `chmod +x Vessel_*.AppImage` and launch directly.
- **Flatpak:** Install the downloaded bundle locally via `flatpak install --user Vessel_*.flatpak` and run `flatpak run dev.falsis.vessel`.
- **Debian / Ubuntu / Fedora:** Install `.deb` via `sudo apt install ./Vessel_*.deb` or `.rpm` via `sudo dnf install ./Vessel-*.rpm`.

### macOS Note ("Vessel is damaged and can't be opened")
Because Vessel is an open-source app distributed without a paid Apple Developer ID notarization certificate, macOS Gatekeeper flags downloaded `.dmg` apps with a quarantine attribute. After dragging **Vessel.app** into **Applications**, run this once in Terminal:

```bash
xattr -cr /Applications/Vessel.app
```

Then launch **Vessel** normally.

### Windows Note (SmartScreen)
If Windows SmartScreen shows *"Windows protected your PC"* on unsigned alpha/beta installers, click **More info → Run anyway**.

> See the [Installation & Setup Wiki](https://github.com/falsisdev/vessel/wiki/Installation-and-Setup) ([Türkçe Kurulum Rehberi](https://github.com/falsisdev/vessel/wiki/Installation-and-Setup-tr)) for step-by-step instructions.

---

## Building from Source

### Prerequisites
- **Rust** (`1.89+`, `stable` toolchain via `rustup`)
- **Node.js** (`v20+`, tested with `v22`) & **pnpm** (`v10+`)
- **Tauri v2 system dependencies** (Xcode Command Line Tools on macOS; WebView2 + MSVC build tools on Windows; WebKitGTK on Linux)
- **Optional:** [`mpv`](https://mpv.io/) (`brew install mpv` on macOS) if you want to hand off playback from the built-in player to native external `mpv`.

### Run the Desktop App (Development)
```bash
pnpm install
pnpm --filter @vessel/desktop tauri dev
```

### Run Tests & Checks
```bash
# Check formatting
cargo fmt --all -- --check

# Run Clippy with strict warnings
cargo clippy --workspace --all-targets -- -D warnings

# Run all Rust workspace tests
cargo test --workspace

# Typecheck and build the Vue frontend
pnpm --filter @vessel/desktop build
```

---

## Plugin Development (Quick Overview)

Vessel loads **Dev Mode** plugins directly from a local folder (`manifest.json` + `index.ts`) via **Extensions → Inspect Source**, `.plugin.vessel` zip packages, `gh:owner/repo` / `gl:owner/repo`, remote JSON `manifest.json` addon URLs, live GitHub Gist shortcodes ([official registry Gist](https://gist.github.com/falsisdev/d0926b19aef13683263c4a0ff5fea9e0) — e.g. `beacon`, `anthology`, `tr`, `cinemata`), and `vessel://install?src=…` deep links.

A plugin exports an object (default export or `vessel.definePlugin(...)`):
- `getHomeFeed(cursor?)` — returns categorized `poster` or `landscape` shelves
- `search(query, filters, page)` — returns matching `MediaSummary` items
- `getDetails(nativeId)` — returns `MediaDetail`, optional `seasons`, and `episodes`
- `getSeasonEpisodes(nativeId, seasonId)` — optional lazy season loader
- `getStreams(streamId)` — returns playable `StreamCandidate[]`, `SubtitleTrack[]`, and optional `SkipSegment[]`
- `searchSubtitles(query)` & `resolveSubtitle(subtitleId)` — optional `SubtitleProvider` contract for external subtitle plugins (`capabilities: ["subtitles"]`)

See the full [Plugin Development SDK](https://github.com/falsisdev/vessel/wiki/Plugin-Development-SDK) guide ([offline copy](docs/wiki/Plugin-Development-SDK.md)) for TypeScript types, `manifest.json` schemas, `vessel.*` APIs, and packaging instructions.

---

## Third-Party Notices & Privacy

- **Trakt:** Vessel uses Trakt but is not endorsed or certified by Trakt.
- **Privacy Policy:** Vessel is local-first and does not collect telemetry or personal data. See [PRIVACY.md](PRIVACY.md) for details.

---

## License

Vessel is licensed under the **GNU General Public License v3.0 (GPL-3.0)**. See [LICENSE](LICENSE) for the full license text.
