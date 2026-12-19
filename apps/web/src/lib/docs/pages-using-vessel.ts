import type { DocPage } from './types';

export const USING_VESSEL_DOCS: DocPage[] = [
  {
    slug: 'user-guide',
    section: 'using-vessel',
    title: 'Interface, Home, Library & Backups',
    shortTitle: 'User Guide',
    summary:
      'Navigate Vessel’s Cinema Home, Smart Continue Watching, Progressive Cross-Source Discovery, Fix Match overrides, and portable backups.',
    readTime: '5 min read',
    markdown: `
Vessel is designed around a calm, cinema-first layout that stays consistent across Desktop, Android, and Android TV.

## Cinema Home & Smart Continue Watching

- **Spotlight Hero:** Crossfading spotlight banner with configurable **Full**, **Compact**, or **Hidden** hero modes and source filters.
- **Watch Now vs More Info:** *Watch Now* resolves streams immediately and opens the player; *More Info* opens the full Details page.
- **Smart Continue Watching:** Tracks dual-coordinate watch progress (\`(season, episode)\` and \`absolute_episode\`), advances automatically to the next episode using stored episode snapshots, and supports manual progress editing.
- **VOD Isolation:** Live TV channels are intentionally separated onto the dedicated **Live TV** tab so your Home screen stays focused on movies, series, and anime.

## Details & Progressive Cross-Source Discovery

Opening any title displays its backdrop, overall watch progress bar, episode air dates, and compact season/episode selectors.

When **Include Streams From Other Sources** is enabled, Vessel queries your installed plugins in parallel and **streams results progressively** — each plugin's sources appear the moment they resolve while remaining plugins continue loading within device RAM limits.

## Fix Match (Manual Metadata Override)

If a plugin title doesn't match automatically (for example, regional titles or split anime cours), click **Fix Match** on the Details page to search across **6 metadata providers** (AniList, Cinemeta/IMDb, MyAnimeList/Jikan, Kitsu, TMDB, Simkl) and save a permanent local ID override in SQLite.

## Portable Backups (\`.backup.vessel\`)

Under **Settings → Backups & Data**:

- Export your library, watch progress, episode snapshots, installed repositories, domain grants, IPTV profiles, and settings into a single \`.backup.vessel\` JSON file.
- Import in either **Merge** (preserves existing items and merges newer progress) or **Overwrite** mode.
- Stored plugin secrets (\`type: "secret"\`) are **excluded by default** unless you explicitly opt in.
`,
  },
  {
    slug: 'player-and-subtitles',
    section: 'using-vessel',
    title: 'Player, Dual Subtitles & Skip Segments',
    shortTitle: 'Player & Subtitles',
    summary:
      'Keyboard shortcuts, touchpad gestures, hardware playback engines, simultaneous Dual Subtitles, and multi-source Skip Intro/Recap/Credits.',
    readTime: '5 min read',
    markdown: `
Vessel's full-screen player features an auto-hiding HUD, screen lock, in-player episode/channel switcher, live source switching, multi-track audio, and simultaneous Dual Subtitles.

## Desktop Keyboard & Touchpad Controls

| Action | Keyboard | Touchpad Gesture |
| :--- | :--- | :--- |
| **Play / Pause** | \`Space\` or \`K\` | — |
| **Seek -10s / +10s** | \`←\` / \`J\` and \`→\` / \`L\` | Two-finger horizontal swipe |
| **Volume Up / Down** | \`↑\` / \`↓\` | Two-finger vertical swipe |
| **Mute / Unmute** | \`M\` | — |
| **Fill / Fit Screen** | — | Two-finger pinch (\`Ctrl + wheel\`) |
| **Fullscreen** | \`F\` | — |
| **Close Drawer / Exit** | \`Esc\` | — |

> **macOS Tip:** Enable **Natural Touchpad Scrolling** under **Settings → Playback & Privacy** if horizontal seek or vertical volume feels inverted.

## Playback Engines by Platform

- **Desktop:** Built-in \`hls.js\` + \`mpegts.js\` WebView player with zero-reload **Mini Preview** and **Audio-Only Bar**, plus one-click external **\`mpv\`** JSON IPC handoff.
- **Android & Android TV:** **Media3 ExoPlayer** and hardware-accelerated **\`mpvkit\` (\`libmpv\` + \`libass\`)** for styled \`.ass\`/\`.ssa\` anime subtitles and embedded MKV fonts.

## Dual Subtitles & Timing Sync

- Enable **Primary** and **Secondary** subtitle tracks simultaneously (ideal for language learning or bilingual viewing) with **Top** or **Bottom-Stacked** positioning.
- Adjust subtitle timing live with \`-500ms / +500ms\` sync controls.
- When a stream doesn't include subtitles, the built-in **Subtitles Container** searches OpenSubtitles, SubDL, SubSource, TurkceAltyazi.org, YIFY, Addic7ed, TVSubtitles, and Kitsunekko automatically.

## Multi-Source Skip Segments

Vessel automatically fetches **Intro**, **Recap**, **Credits**, and **Preview** timestamps using a strict priority chain:

\`\`\`text
Plugin-Provided > TheIntroDB > IntroDB > AniSkip
\`\`\`

All segments pass duration, season, confidence, and negative-flag guards before displaying the one-click skip button inside the player HUD.
`,
  },
  {
    slug: 'debrid-and-p2p',
    section: 'using-vessel',
    title: 'Hybrid Debrid & P2P BitTorrent Streaming',
    shortTitle: 'Debrid & P2P',
    summary:
      'Instant cached playback with Real-Debrid, TorBox, AllDebrid, and Premiumize, plus Vessel’s embedded pure-Rust sequential BitTorrent engine.',
    readTime: '4 min read',
    markdown: `
Vessel combines cloud Debrid resolution (\`vessel-debrid\`) with an embedded pure-Rust BitTorrent streaming engine (\`vessel-torrent\`) so magnet links and Stremio torrent addons work seamlessly.

## Supported Debrid Services

Configure your API keys under **Settings → Debrid & Torrents** (stored securely in your OS Keyring / Android Keystore):

- **Real-Debrid**
- **TorBox**
- **AllDebrid**
- **Premiumize**
- **Community Debrid Plugins** (\`capabilities: ["debrid"]\`)

Cached torrents resolve directly to high-speed HTTPS streams with instant seeking and zero local P2P traffic.

## Embedded Pure-Rust P2P Streaming (\`librqbit\`)

When no Debrid provider is configured (or as an automatic fallback), Vessel can stream magnet/torrent sources directly using its embedded sequential BitTorrent engine:

1. Downloads piece headers and sequential playback chunks with automatic pre-buffering.
2. Serves the active file through the local authenticated loopback proxy (\`http://127.0.0.1:<port>/torrent/{token}/stream\`) with full HTTP \`206\` Range seeking.
3. Supports independent **P2P Offline Downloads** alongside regular HTTP/HLS downloads.
4. Performs **ephemeral cache cleanup** automatically when playback stops so temporary pieces never fill up your disk.
`,
  },
  {
    slug: 'live-tv-iptv',
    section: 'using-vessel',
    title: 'Live TV, IPTV & XMLTV EPG',
    shortTitle: 'Live TV & IPTV',
    summary:
      'Stream Live TV plugins, M3U+ playlists, and Xtream Codes portals with XMLTV Now/Next program guides and instant FTS5 channel search.',
    readTime: '4 min read',
    markdown: `
Vessel includes a dedicated **Live TV** workspace (\`vessel-iptv\`) that unifies Live TV plugins and traditional IPTV playlists.

## Supported Sources

- **Live TV Plugins:** Extensions declaring \`capabilities: ["live_tv"]\` appear first with unlimited categories and channels.
- **M3U / M3U+ Playlists:** Load from a remote URL or local file with automatic \`tvg-id\`, \`tvg-logo\`, \`group-title\`, and backup stream parsing.
- **Xtream Codes Portals:** Sign in with server URL, username, and password (credentials are kept inside \`SecretStore\`).
- **Custom User-Agent:** Override the HTTP \`User-Agent\` per IPTV profile when required by your provider.

## XMLTV EPG & Instant Search

- Attach an **XMLTV** guide URL (\`.xml\` or \`.xml.gz\`) to display **Now / Next** program information and progress bars directly on channel cards.
- All imported channels are indexed in SQLite **FTS5** for sub-millisecond search across thousands of channels.

## Live Player Actions & Layout

- **Go Live** jumps immediately back to the live edge if a stream drifts or pauses.
- **Reload Stream** re-initializes stalled HLS/MPEG-TS connections without leaving the player.
- Customize the Live TV view with **Grid**, **Compact List**, or **Large Tiles**, collapsible **Favorites**, and drag-and-drop category ordering.
`,
  },
  {
    slug: 'offline-downloads',
    section: 'using-vessel',
    title: 'Offline Downloads & Queue',
    shortTitle: 'Offline Downloads',
    summary:
      'Download movies, episodes, AES-128 HLS streams, and external subtitles for offline playback with pause/resume and queue priority.',
    readTime: '3 min read',
    markdown: `
Vessel's offline downloader (\`vessel-downloader\`) lets you save streams locally and watch them completely offline from the built-in loopback server.

## Capabilities

- **HTTP Range Multipart Downloads:** Concurrent chunk downloads with automatic resume after interruptions.
- **Parallel HLS Downloader:** 8-worker segment downloader with built-in **AES-128** decryption and local \`master.m3u8\` rewriting.
- **Bundled Audio & Subtitles:** Automatically bundles master \`EXT-X-MEDIA\` audio tracks and selected external subtitles alongside the video.
- **Cooperative Instant Cancel:** Pause, resume, or delete active jobs immediately without leaving orphan files.
- **Queue Priority:** Reorder queued downloads via drag-and-drop.

## 4-Level Downloads Manager

Downloaded media is organized cleanly in a 4-level hierarchy:

\`\`\`text
Content  →  Season  →  Episode  →  Streams
\`\`\`

*(Movies use a compact \`Content → Streams\` hierarchy.)*

You can change the storage directory anytime under **Settings → Download Location**.
`,
  },
  {
    slug: 'sync-and-trackers',
    section: 'using-vessel',
    title: 'Cloud Sync, OAuth & Watch Trackers',
    shortTitle: 'Sync & Trackers',
    summary:
      'Self-hosted OAuth 2.0 setup for Google Drive incremental sync and bidirectional watch tracking with Trakt, Simkl, AniList, MAL, and Kitsu.',
    readTime: '5 min read',
    markdown: `
Vessel stores all OAuth tokens in your OS hardware-backed keyring (**macOS Keychain**, **Windows Credential Manager**, **Linux Secret Service**, or **Android Keystore AES-256-GCM**) and never routes your credentials through third-party Vessel servers.

## Redirect URIs Used by Vessel

| Platform | OAuth Flow | Redirect URI |
| :--- | :--- | :--- |
| **Desktop** (macOS / Windows / Linux) | Loopback PKCE | \`http://127.0.0.1\` *(ephemeral local port)* |
| **Android / Android TV** | App Link PKCE | \`vessel://oauth/callback\` |
| **Android TV** | Device Code / QR | Scan QR code on phone where supported |

## Google Drive Cloud Sync (\`appDataFolder\`)

1. Open [Google Cloud Console — Credentials](https://console.cloud.google.com/apis/credentials) and enable the **Google Drive API**.
2. Configure the OAuth consent screen with scope \`https://www.googleapis.com/auth/drive.appdata\`.
3. Create an **OAuth Client ID** (*Desktop app* for Desktop, or matching \`vessel://oauth/callback\` for Android).
4. Paste the **Client ID** and **Client Secret** in **Settings → Cloud Sync → OAuth Client** and click **Connect Google Drive**.

Vessel syncs library items, watch progress, manual metadata overrides, and **SQLite deletion tombstones** using Last-Write-Wins (LWW) conflict resolution so deletions propagate cleanly across devices.

## Watch Trackers

Vessel supports bidirectional sync and automatic scrobbling with:

- **Trakt** (OAuth 2.0 + TV Device Code)
- **Simkl**
- **AniList**
- **MyAnimeList (MAL)**
- **Kitsu**

If you are offline while watching, scrobble updates are queued locally in SQLite (\`tracker_queue\`) and flushed automatically as soon as connectivity returns.
`,
  },
  {
    slug: 'customization-and-privacy',
    section: 'using-vessel',
    title: 'Themes, Shortcuts & Privacy',
    shortTitle: 'Themes & Privacy',
    summary:
      'Customize appearance with 11 built-in themes, Live Theme Studio, 12 built-in languages, Desktop Command Palette, and zero-telemetry privacy.',
    readTime: '4 min read',
    markdown: `
## Themes & Live Theme Studio

- **11 Built-in Themes:** Shared across Desktop and Android apps (including *Obsidian Gold*, *Catppuccin Mocha*, *Midnight*, and *Dynamic Material You* on Android).
- **Live Theme Studio:** Tweak surfaces, accents, and contrast with color pickers or direct hex input (\`#RRGGBB\`), then export or import \`.theme.vessel\` JSON files.
- **Streamlined Desktop UX:** Persisted collapsible left sidebar (\`Cmd/Ctrl + B\`), global **Command Palette** (\`Cmd/Ctrl + K\`), **2-column Live TV Quick Preview**, full-page **Sources** & **Include Other Sources** views, **drag-and-drop local subtitles**, OS **MediaSession** media keys, plugin health/latency badges, and independent **Shortcuts & Automations**.

## Localization (12 Built-in Languages)

Vessel ships with **12 built-in UI languages**: English, Turkish, Spanish, German, French, Italian, Russian, Japanese, Portuguese, Chinese, Arabic, and Persian.

To test or add a custom translation without rebuilding Vessel, drop a \`<lang>.json\` file into \`<VesselRoot>/locales/\`.

## Privacy & Security Model

- **Zero Telemetry:** Vessel has no analytics SDKs, crash-reporting beacons, or user accounts.
- **Local Loopback Proxy:** The embedded proxy binds strictly to \`127.0.0.1:0\` (never \`0.0.0.0\`) and signs sub-URLs with ephemeral \`HMAC-SHA256\` tokens to prevent open-relay abuse.
- **Isolated WebView Verification:** Optional Cloudflare verification runs in an isolated system WebView (Tauri IPC, popups, and downloads disabled; separated from main UI storage), never opens interactive windows without your click, and can be toggled off or cleared anytime under **Settings → Playback & Privacy**.
- **Strict Plugin Sandboxing:** Plugins cannot read local files, access private LAN IPs, or contact undeclared domains without your explicit approval.
`,
  },
];
