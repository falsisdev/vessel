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

**Vessel** is a local-first, cross-platform streaming and media center built from the ground up in **Rust**, **Tauri v2**, **Vue 3 / TypeScript**, **Kotlin Jetpack Compose (`UniFFI`)**, and **SwiftUI (`MPVKit` + `UniFFI`)**.

---

## Core Principles

- **Local-First & Zero Server Cost:** Plugin execution, SQLite library state, watch progress, metadata caching, skip-segment lookup, offline downloads, and the local HTTP/HLS proxy (`127.0.0.1`) all run directly on your device. Zero telemetry.
- **Replaceable Shell, Permanent Brain:** All business logic lives inside UI-agnostic Rust crates (`vessel-engine` and workspace crates), keeping UI shells thin and portable across Desktop, Android, and iOS.
- **Self-Contained Plugins + Optional Metadata Enrichment:** Community TypeScript/JavaScript plugins (`rquickjs` + `oxc`) work without external IDs (TMDB/IMDb/AniList) to list episodes or resolve streams, while optional background enrichment adds artwork, synopses, AniZip episode stills/titles, skip segments, and `(season, episode) ↔ absolute_episode` alignment.
- **CloudStream / Nuvio-Grade UX:** Source resolution before playback, full-screen HUD player with skip buttons and gestures, Smart Continue Watching, Fix Match manual ID overrides, built-in IPTV + XMLTV EPG, and concurrent offline HLS/range downloads.

---

## Implemented Features

### Core Engine & Runtime (Rust)
- **Isolated JS/TS Plugin Runtime & Full Stremio v3 Compatibility (`vessel-plugin-rt`):** Powered by `rquickjs` + `oxc` TypeScript stripping with SQLite compile caching, ES6 module loading (local Dev Mode directories & `.plugin.vessel` zip packages), device-RAM-aware sandbox limits (`12 MiB` / `1` warm slot / `30s` idle TTL on Android TV & low-RAM devices; `28 MiB` / `6` warm slots / `2-minute` idle TTL on desktop), **full Stremio v3 addon compatibility** (`catalog`, `meta`, `stream`, and `subtitles` resources including Torrentio, TorrentsDB, TVVoo, MediaFusion, Comet, and OpenSubtitles v3), Nuvio scraper compatibility shims (`cheerio`, `axios`, `CryptoJS`, `fetch`), and parallel streaming search with cancellation.
- **Hybrid Debrid & Embedded P2P BitTorrent Streaming (`vessel-debrid` + `vessel-torrent`):** Instant cached playback via **Real-Debrid**, **TorBox**, **AllDebrid**, **Premiumize**, and community Debrid plugins, with automatic fallback to an **embedded pure-Rust P2P BitTorrent sequential streaming engine (`librqbit`)** served over the local HTTP `206` Range proxy with automatic pre-buffering, independent P2P offline downloads, and ephemeral cache cleanup when playback stops (macOS, Windows, Linux, Android; Debrid on iOS).
- **Built-in Plugin SDK (`vessel.*`):** `vessel.http` (with DNS-resolved SSRF protection and per-domain user permission prompts), `vessel.html.parse` (`scraper` CSS selectors), `vessel.crypto` (AES-CBC/GCM/CTR/ECB, HMAC-SHA256, MD5/SHA1/SHA256, RC4, Hex/Base64), `vessel.archive` (`unzipEntries`, `gunzip`, and `decodeText` with UTF-8 / `windows-1254` / `iso-8859-9` detection), `vessel.storage` (isolated KV + `settingsSchema` values), `vessel.unpack` (Dean Edwards P.A.C.K.E.R), and `vessel.evalWithEnv`.
- **Built-in Containers (`subtitles-container` & `titles-container`):** Ship pre-installed out of the box (can be disabled, never uninstalled):
  - **Titles Container (`titles-container`):** Key-free catalog & metadata provider powered by **Cinemeta (IMDb)** with episode air dates and optional **TMDB** localization.
  - **Subtitles Container (`subtitles-container`):** Multi-language external subtitle search across **OpenSubtitles** (REST API v1 + key-free Stremio v3), **SubDL**, **SubSource**, **TurkceAltyazi.org**, **YIFY Subtitles**, **Addic7ed**, **TVSubtitles.net**, and **Kitsunekko**.
- **Local HTTP / HLS / Torrent Proxy (`vessel-proxy`):** Binds `127.0.0.1:0` using `axum` + `reqwest` (`rustls`), ephemeral stream tokens, `HMAC-SHA256` signed sub-URLs (open-relay protected), HTTP `206` Range pass-through, `.m3u8` playlist rewriting (`#EXT-X-KEY`, `#EXT-X-MAP`, `#EXT-X-MEDIA`), `/torrent/{token}/stream` seekable P2P video streaming, offline loopback file serving with path-traversal guards, and Smart Proxy header injection.
- **Metadata & Skip-Segment Engine (`vessel-metadata`):** Zero-key **AniList**, **Cinemeta (IMDb)**, **MyAnimeList (Jikan)**, **Kitsu**, and **AniZip** enrichment plus optional **TMDB** API key & **Simkl** Client ID support, interactive 6-provider **Fix Match** title search & manual ID overrides, `(season, episode) ↔ absolute_episode` coordinate translation, and multi-source skip segments (**`Plugin > TheIntroDB > IntroDB > AniSkip`**) supporting **Intro**, **Recap**, **Credits**, and **Preview** with duration, season, confidence, and negative-flag guards.
- **Persistence & Backups (`vessel-storage`):** `rusqlite` (`bundled` + `WAL` + `FTS5`) single-writer actor managing library watch statuses, dual-coordinate watch progress, episode snapshots for automatic next-episode advancement, settings, domain grants, metadata cache, IPTV channels, and `.backup.vessel` JSON export/import (`Merge` & `Overwrite`).
- **IPTV & EPG (`vessel-iptv`):** Xtream Codes & M3U+ playlist ingestion, XMLTV EPG parsing (Now/Next), custom per-profile `User-Agent`, and instant SQLite `FTS5` channel search.
- **Offline Downloader (`vessel-downloader`):** Concurrent HTTP `Range` multipart chunk downloads + resume, 8-worker parallel HLS segment downloader with AES-128 decryption, master `EXT-X-MEDIA` audio & subtitle playlist bundling, parallel external subtitle downloads, cooperative instant `pause` / `delete` cancellation, drag-and-drop queue priority reordering, and configurable download folder.
- **External `mpv` Backend (`vessel-player-mpv`):** JSON IPC controller (`time-pos`, `eof`, `sub-add`, `sub-delay`) for native `mpv` handoff when `mpv` is installed.

### Desktop (`apps/desktop`), Android (`apps/android`) & Apple (`apps/apple`) Applications
- **Nuvio-Inspired Cinema Home:** Opaque cargo-ship-to-bow-logo splash reveal, crossfading spotlight hero with smooth **Ken Burns zoom**, customizable Hero mode (`Full` / `Compact` / `Hidden`) & sources, distinct **Watch Now** (direct stream resolution) vs **More Info** actions, drag-and-drop shelf ordering, **Smart Continue Watching** with manual progress editor, and VOD-only Home isolation (keeping Live TV dedicated to the Live TV screen).
- **Full-Screen CloudStream-Style Player:** Auto-hiding HUD, screen lock, one-click **Skip Intro / Recap / Credits / Preview**, direct **Go to Details** (automatically omitted for Live TV), in-player **Episodes / Channels**, live **Sources** switcher (including cross-plugin linked sources), multi-track **Audio**, **Dual Subtitles** (simultaneous primary + secondary subtitle channels with Top / Bottom-Stacked positioning) & **Sync** (`-500ms / +500ms`), Live TV **Go Live** & **Reload Stream** actions, seamless zero-reload **Mini Preview** & **Audio-Only Bar** on Desktop, external **MPV** handoff, and landscape **Media3 ExoPlayer** + hardware-accelerated **mpvkit (`libmpv` + `libass`)** with RAM-tuned buffers on Android & Android TV.
- **Rich Details, Progressive Cross-Source Discovery & Live Shortcode Store:** Atmospheric backdrop, **overall watch progress bar**, **episode air dates**, compact icon-only **Episode Selection** bar, **progressive** RAM-safe **Include Streams From Other Sources** (results appear immediately as each plugin resolves while remaining plugins keep loading), **Live Gist-backed Shortcode Plugin Store** (instant updates across all platforms without waiting for app releases), and **Standalone Plugins** grouping for single external/Stremio addons.
- **4-Level Offline Downloads Manager:** Hierarchical **`Content → Season → Episode → Streams`** tree (`Content → Streams` for movies), expandable rows with stream-label offline playback, dedicated offline **Continue Watching** rail, drag-and-drop **Download Queue** reordering, instant Pause/Resume/Delete, and configurable storage directory.
- **Live TV (`Live TV Plugins` + `M3U/Xtream` + `EPG`):** Live TV Plugins tab first with unlimited channels/categories, collapsible **Favorites** bar, configurable Live TV layout (**Grid**, **Compact List**, **Large Tiles**, columns, density, logos/category toggles), drag-and-drop plugin & category ordering, and direct-to-player streaming with **Go Live** & **Reload**.
- **Focused Customization, Live Previews & Shortcuts (`v0.6.5`):** **12 built-in languages**, **5 built-in themes** (+ **Live Theme Studio**, **Dynamic Material You** on Android, `.theme.vessel` file import), live **UI Preview Skeletons** across appearance, navigation, and **Continue Watching** card customization, **Desktop Vessel Studio** scoped strictly to **Home**, **Library**, and **Search** (removed on Android where Top Bar, Theme, and TV controls live directly in Settings), independent **Shortcuts & Automations** (empty by default on fresh installs), TV D-Pad Left/Right **VesselSlider** controls, optional **Desktop Browser Tabs** with **4-pane Split View**, built-in **GitHub Release auto-updater**, and `.backup.vessel` file export/import.

---

## Player Shortcuts & Touchpad Controls

| Action | Keyboard | Touchpad Gesture |
| :--- | :--- | :--- |
| Play / Pause | `Space` or `K` | — |
| Seek `-10s` / `+10s` | `←` / `J` and `→` / `L` | Two-finger horizontal swipe |
| Volume Up / Down | `↑` / `↓` | Two-finger vertical swipe |
| Mute / Unmute | `M` | — |
| Fill / Fit Screen | — | Two-finger pinch (`Ctrl + wheel`) |
| Fullscreen | `F` | — |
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
│   ├── vessel-plugin-rt    # QuickJS + oxc TS runtime, SDK bridges, Stremio v3 & Nuvio shims, Gist SourceResolver
│   ├── vessel-debrid       # Real-Debrid, TorBox, AllDebrid, Premiumize & community Debrid orchestration
│   ├── vessel-torrent      # Embedded librqbit P2P BitTorrent sequential streaming & ephemeral cache cleanup
│   ├── vessel-metadata     # AniList / TMDB / Cinemeta / AniZip + TheIntroDB/IntroDB/AniSkip skip segments
│   ├── vessel-trackers     # Bidirectional scrobbling & sync (Trakt, Simkl, AniList, MyAnimeList, Kitsu)
│   ├── vessel-iptv         # Xtream Codes, M3U+, XMLTV EPG, FTS5 channel search
│   ├── vessel-downloader   # Range resume & parallel AES-128 HLS/P2P offline downloader with instant cancel
│   ├── vessel-player-mpv   # mpv JSON IPC playback backend
│   ├── vessel-engine       # Pure-Rust VesselEngine facade orchestrating all subsystems
│   └── vessel-ffi          # UniFFI library powering Android Kotlin & Apple Swift XCFramework bindings
├── apps/
│   ├── desktop/            # Tauri v2 + Vue 3 / TypeScript desktop application (Windows / Linux / macOS)
│   ├── android/            # Kotlin Jetpack Compose + Media3 ExoPlayer / mpvkit Android & Android TV app
│   └── apple/              # Native SwiftUI + MPVKit / AVPlayer app for iOS 17+, iPadOS 17+ & macOS 14+
└── docs/
    └── wiki/               # Multilingual GitHub Wiki sources (English-first + 11 languages)
```

---

## Installation & Download Guide

All official prebuilt installers are published on the [**GitHub Releases**](https://github.com/falsisdev/vessel/releases/latest) page (and iOS / iPadOS builds are also mirrored via our official SideStore / AltStore Classic source).

### Which Build Should I Download?

| Platform & Device | Download From | File / Package |
| :--- | :--- | :--- |
| **macOS Apple Silicon (M1 / M2 / M3 / M4+)** | [GitHub Releases](https://github.com/falsisdev/vessel/releases/latest) | `*_aarch64.dmg` *(recommended desktop app)* or `*_macos_native_arm64.dmg` *(native SwiftUI build)* |
| **iPhone & iPad (iOS / iPadOS 17+)** | **SideStore / AltStore Classic** *(recommended)* or [GitHub Releases](https://github.com/falsisdev/vessel/releases/latest) | Add `https://raw.githubusercontent.com/falsisdev/vessel/main/altstore-source.json` or download `*-iOS-unsigned.ipa` |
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

### iOS & iPadOS (100% Free via SideStore / AltStore Classic / Direct `.ipa`)
Because Vessel executes user-installed JavaScript/TypeScript plugins locally via QuickJS, it cannot be distributed on the Apple App Store under Guideline 2.5.2. Instead, unsigned `.ipa` builds are published **100% free** on GitHub Releases and served through our official **SideStore / AltStore Classic** source:

- **Official Source URL:** `https://raw.githubusercontent.com/falsisdev/vessel/main/altstore-source.json`
- **SideStore (Recommended — PC-free auto-refresh):** Install [SideStore](https://sidestore.io/) once from a computer, then open **SideStore → Sources → `+`** and paste the Official Source URL above. Tap **Vessel → Free** to install and receive one-tap updates directly from GitHub Releases (SideStore refreshes the 7-day free Apple ID signature automatically over Wi-Fi without a computer).
- **AltStore Classic:** Add the same Source URL inside **AltStore → Browse → Sources → `+`** and install **Vessel** (refreshes every 7 days over Wi-Fi when your computer is running AltServer).
- **TrollStore / Custom Signing (ESign, Feather, etc.):** Download `Vessel-<version>-iOS-unsigned.ipa` directly from [GitHub Releases](https://github.com/falsisdev/vessel/releases) and install permanently.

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

Vessel loads **Dev Mode** plugins directly from a local folder (`manifest.json` + `index.ts`) via **Extensions → Inspect Source**, `.plugin.vessel` zip packages, `gh:owner/repo` / `gl:owner/repo`, **Stremio v3 addon `manifest.json` / `stremio://` URLs**, live GitHub Gist shortcodes ([official registry Gist](https://gist.github.com/falsisdev/d0926b19aef13683263c4a0ff5fea9e0) — e.g. `beacon`, `anthology`, `tr`, `torrentio`, `cinemata`), `vessel://install?src=…`, and Nuvio scraper manifests.

A plugin exports an object (default export or `vessel.definePlugin(...)`):
- `getHomeFeed(cursor?)` — returns categorized `poster` or `landscape` shelves
- `search(query, filters, page)` — returns matching `MediaSummary` items
- `getDetails(nativeId)` — returns `MediaDetail`, optional `seasons`, and `episodes`
- `getSeasonEpisodes(nativeId, seasonId)` — optional lazy season loader
- `getStreams(streamId)` — returns playable `StreamCandidate[]`, `SubtitleTrack[]`, and optional `SkipSegment[]`
- `searchSubtitles(query)` & `resolveSubtitle(subtitleId)` — optional `SubtitleProvider` contract for external subtitle plugins (`capabilities: ["subtitles"]`)

See the full [Plugin Development SDK](https://github.com/falsisdev/vessel/wiki/Plugin-Development-SDK) guide ([offline copy](docs/wiki/Plugin-Development-SDK.md)) for TypeScript types, `manifest.json` schemas, `vessel.*` APIs, and packaging instructions.

---

## License

Vessel is licensed under the **GNU General Public License v3.0 (GPL-3.0)**. See [LICENSE](LICENSE) for the full license text.
