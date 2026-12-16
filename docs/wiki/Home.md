> 🌐 **Languages:** **English** · [Türkçe](Home-tr) · [Español](Home-es) · [Deutsch](Home-de) · [Français](Home-fr) · [Italiano](Home-it) · [Русский](Home-ru) · [日本語](Home-ja) · [Português](Home-pt) · [中文](Home-zh) · [العربية](Home-ar) · [فارسی](Home-fa)

# Welcome to the Vessel Wiki

**Vessel** is a **local-first, privacy-respecting, cross-platform streaming and media center** written in **Rust**, powered by **Tauri v2** and **Vue 3 / TypeScript**.

> *"Most ships dread Rust. This cargo vessel runs on it — shipped with Cargo, engineered not to rust, docking plugins by manifest at local ports."*

Unlike cloud-reliant streaming hubs or closed-source scrapers, Vessel executes **every component locally on your hardware**: TypeScript/JavaScript extensions inside isolated QuickJS sandboxes, an `HMAC-SHA256` authenticated HTTP/HLS loopback proxy (`127.0.0.1`), single-writer SQLite (`WAL` + `FTS5`) persistence, concurrent offline HLS/Range downloads, IPTV + XMLTV EPG indexing, multi-provider skip segments (`Intro`, `Recap`, `Credits`, `Preview`), and native `mpv` handoff.

---

## Core Architectural Principles

1. **Local-First & Zero Server Cost:** Zero central servers, zero accounts, zero telemetry. Everything runs offline-capable on localhost.
2. **Replaceable Shell, Permanent Brain:** 100% of core logic sits inside UI-agnostic Rust crates (`vessel-engine` + workspace crates). Desktop (`Tauri v2`) and future `UniFFI` Android / Android TV shells stay thin.
3. **Self-Contained Plugins + Optional Metadata Enrichment:** Every plugin can browse, search, list episodes, and play streams independently—even when external metadata APIs are disabled in Settings.
4. **Domain-Level Security by Default:** Extensions are sandboxed (`32 MiB` heap limit, `512 KiB` stack limit, `15s` execution watchdog), have no filesystem read access, pass DNS-resolved SSRF checks, and prompt the user (`Allow Once` / `Always Allow` / `Reject`) before contacting unapproved domains.

---

## Quick Navigation

| Guide | What You Will Learn |
| :--- | :--- |
| **[Installation & Setup](Installation-and-Setup)** | Prebuilt macOS (`.dmg`) & Windows (`.exe`) installers, Gatekeeper `xattr -cr` fix, `<VesselRoot>` directory tree, Auto-Updater, Building from Source |
| **[Desktop App User Guide](Desktop-App-User-Guide)** | Spotlight Hero, **Smart Continue Watching** & Manual Editor, Search filters, Details layouts & **Fix Match**, Quick Watch Statuses, `.backup.vessel` backups |
| **[Player & Skip Segments](Player-Controls-and-Skip-Segments)** | CloudStream-style `/watch` HUD, Audio track switcher, Subtitle styling & sync, Keyboard shortcuts, Touchpad gestures, **Skip Intro/Recap/Credits/Preview** |
| **[Offline Downloads & Queue](Offline-Downloads-and-Queue)** | 8-worker AES-128 HLS & Range multipart downloads, audio+subtitle bundling, instant Pause/Delete, Drag-and-Drop Queue, **4-Level Hierarchy** |
| **[Live TV, IPTV & EPG](Live-TV-IPTV-and-EPG)** | M3U+ & Xtream Codes, XMLTV Now/Next EPG, SQLite FTS5 search, Favorites, Custom User-Agent, Live TV Plugins |
| **[Metadata & Episode Sync](Metadata-and-Episode-Sync)** | AniList, Cinemeta, AniZip, optional TMDB, Privacy Opt-Out, Fix Match, `(season, episode) ↔ absolute_episode` alignment |
| **[Extensions & Repositories](Extensions-and-Repositories)** | `gh:`, `gl:`, shortcodes, `vessel://install`, Dev Mode, Trust Badges, Nuvio scraper compatibility, Domain permissions |
| **[Plugin Development SDK](Plugin-Development-SDK)** | Sandbox security model, overview, and compatibility shims |
| **[Step-by-Step Plugin Guide](Plugin-Development-Guide)** | End-to-end tutorial from empty folder to Dev Mode testing & `repo.json` publishing ([TR](Plugin-Development-Guide-tr) · [ES](Plugin-Development-Guide-es) · [DE](Plugin-Development-Guide-de) · [FR](Plugin-Development-Guide-fr) · [RU](Plugin-Development-Guide-ru) · [JA](Plugin-Development-Guide-ja) · [ZH](Plugin-Development-Guide-zh)) |
| **[Complete Plugin API Reference](Plugin-API-Reference)** | Full `manifest.json` spec, every enum & lifecycle hook, `vessel.*` (`http`, `html`, `crypto`, `storage`, `archive`, `unpack`), UI DSL, and copy-paste `vessel.d.ts` ([TR](Plugin-API-Reference-tr)) |
| **[Architecture & Crates](Architecture-and-Crates)** | All 10 Rust workspace crates, Mermaid dataflow diagram, SQLite actor, Proxy HMAC signing, `[Vessel<Variant>Error]` taxonomy |
| **[Themes, i18n & Privacy](Themes-Localization-and-Privacy)** | 5 built-in themes, `.theme.vessel` tokens, Modular Nav layouts, Custom CSS, 12 Languages, Privacy switches |
| **[Vessel Studio, Widgets & Tabs](Studio-Customization-and-Widgets)** | 12-col Bento grids, Widget Store, 5 Workspace Profiles, Live Theme Studio, Browser Tabs + 4-Pane Split View, Automations, and LAN PIN TV Sync |
| **[OAuth, Cloud Sync & Trackers](OAuth-Sync-and-Trackers-Setup)** | Google Drive `appDataFolder`, Loopback/App Link Redirect URIs, Trakt, AniList, Simkl, MyAnimeList & Kitsu setup guides |

---

## Feature Matrix (`v0.5.0`)

| Area | Implemented Capabilities |
| :--- | :--- |
| **Plugin Runtime** | `rquickjs` + `oxc` TypeScript stripper, SQLite bytecode/JS cache, ES6 modules, 18-slot LRU warm pool (5m TTL), Nuvio shims (`cheerio`, `axios`, `CryptoJS`, `fetch`) |
| **Streaming & Proxy** | Local `127.0.0.1` `axum` server, `HMAC-SHA256` sub-URLs, Smart Proxy header injection, `.m3u8` AES-128 key/segment rewriting, `206 Partial Content` local offline server |
| **Playback (`/watch`)** | In-app HLS (`hls.js`) + MPEG-TS (`mpegts.js`) + native WebKit + external `mpv` JSON IPC, multi-track Audio, Subtitles (`srt/vtt/ass/ssa`) + sync, Gestures, Skip button |
| **Skip Segments** | Priority cascade **`Plugin > TheIntroDB > IntroDB > AniSkip`** (`AniZip` ID resolution, AniSkip season/duration sanity guards, IntroDB confidence/negative flags) |
| **Continue Watching** | Smart series auto-advance on completion, hides completed movies/finales, right-click/long-press *Go to Details*, Manual Progress Editor, per-episode bars |
| **Offline Library** | 4-level **`Content → Season → Episode → Streams`** tree (`Content → Streams` for movies), parallel audio/subtitle downloads, instant cancel, draggable Queue |
| **IPTV** | Xtream Codes + M3U+, XMLTV EPG, FTS5 search, Favorites, dedicated **Live TV Plugins** tab |
| **Customization** | 5 built-in themes + `.theme.vessel` JSON, 6 nav layouts (incl. `Floating Bottom Dock`), 3 densities, 12 languages + custom `<VesselRoot>/locales`, Custom CSS |

---

## Roadmap (Milestone 6+)

- **Milestone 6.1 — Production Ecosystem & Desktop v1.0:** Real-world community plugins, Windows `OsKeyringSecretStore`, optional embedded `MpvEmbeddedBackend`, stable signed `.dmg` / `.msi` / `.exe` releases.
- **Milestone 6.2 — Android & Android TV (`UniFFI`):** Shared Rust `vessel-engine` via `crates/vessel-ffi` powering Kotlin Jetpack Compose + Compose for TV (`mpvkit` / `Media3 ExoPlayer`).
- **Milestone 6.1–6.2 (Current `v0.1.46`):** Cross-platform **Desktop (Tauri v2 + Vue 3)** & **Android (`apps/android` Kotlin Jetpack Compose + Media3 ExoPlayer via `vessel-ffi`)**, universal third-party Nuvio/Stremio/ESM/TS runtime compatibility, 6-provider Fix Match title search, cross-source stream linking, Live TV customization & favorites, and true edge-to-edge Android Floating Bottom Navbar.
- **Milestone 6.3+ — Roadmap:**
  1. Unified OAuth (Loopback / Deep Link / TV Device Code) + `OsKeyringSecretStore` token security.
  2. SQLite deletion tombstones + Google Drive sync ↔ **Simkl / Trakt / AniList / MAL / Kitsu** library/scrobble sync + external subtitle providers (**OpenSubtitles / SubDL**).
  3. Memory/cache optimizations, **Android TV (`Compose for TV`)**, and optional Android `mpvkit` (`libass`) / Desktop embedded `libmpv` HUD.
  4. **iOS & iPadOS** (`SwiftUI` + `vessel-ffi` + `MPVKit`), Torrent/Debrid/Magnet, and optional Desktop `ffmpeg -c copy` `.mp4` export.

---

## What's New in v0.6.5
- **Built-in `Titles Container`:** Key-free Cinemeta (IMDb) catalog & metadata provider with episode air dates and optional TMDB localization.
- **Shortcode Plugin Store & Plugin Detail Pages:** Dedicated plugin detail views (replacing accordions) and a Shortcode Store enforcing 1 shortcode → 1 target uniqueness while supporting multiple shortcodes per plugin/repository.
- **Dual Subtitles & Live TV Player Actions:** Simultaneous primary + secondary subtitles (Top / Bottom-Stacked) and Live TV **Go Live** + **Reload Stream** buttons across Desktop and Android.
- **Seamless Desktop Mini-Player & Audio-Only Strip:** Zero-reload transition between Fullscreen, draggable Mini Preview, and working Audio-Only control strip; fixed tab drag text selection and Live TV empty favorites box.
- **Focused Studio & Android TV Stability:** Removed Workspace Profiles across all platforms, scoped Desktop Studio to Home/Library/Search, removed Android Studio (moving Top Bar, Theme, and TV settings directly into Settings with live UI Preview Skeletons), fixed all Android TV D-Pad Left/Right sliders, and tightened RAM/Coil/ExoPlayer/QuickJS pool limits for low-RAM Android TV devices.
