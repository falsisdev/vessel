import type { DocPage } from './types';

export const GETTING_STARTED_DOCS: DocPage[] = [
  {
    slug: 'overview',
    section: 'getting-started',
    title: 'Overview & Core Principles',
    shortTitle: 'Overview',
    summary:
      'What Vessel is, how its local-first Rust architecture works, and what ships built-in across Desktop, Android, Android TV, and iOS.',
    readTime: '4 min read',
    markdown: `
Vessel is a **local-first, open-source, cross-platform streaming and media center** built around a shared **Rust** engine (\`vessel-engine\`). Rather than depending on a central cloud backend, every critical subsystem runs directly on your device.

## Core Design Principles

- **Local-First & Zero Server Cost:** Plugin execution, SQLite library state, watch progress, metadata caching, skip-segment lookup, offline downloads, and the local HTTP/HLS/Torrent proxy (\`127.0.0.1\`) all run locally. Zero telemetry, zero accounts required.
- **Replaceable Shell, Permanent Brain:** Business logic lives inside UI-agnostic Rust crates, keeping platform shells thin and consistent across **Tauri v2 (Desktop)**, **Kotlin Jetpack Compose (Android & Android TV)**, and **Native SwiftUI (iOS, iPadOS & macOS)**.
- **Self-Contained Plugins + Optional Enrichment:** Community TypeScript/JavaScript plugins work out of the box without requiring external IDs, while optional background enrichment adds artwork, synopses, episode stills, air dates, and skip segments.
- **Built-in Containers:** Two first-party containers ship pre-installed (can be disabled, never uninstalled):
  - **Titles Container (\`titles-container\`):** Key-free catalog & metadata powered by Cinemeta (IMDb) with optional TMDB localization.
  - **Subtitles Container (\`subtitles-container\`):** Multi-language subtitle lookup across OpenSubtitles (REST v1 + Stremio v3), SubDL, SubSource, TurkceAltyazi.org, YIFY Subtitles, Addic7ed, TVSubtitles.net, and Kitsunekko.

## Platform Matrix

| Platform | UI Framework | Playback Backends | Distribution |
| :--- | :--- | :--- | :--- |
| **macOS** | Tauri v2 (Vue 3) & Native SwiftUI | WebView (\`hls.js\`), external \`mpv\`, SwiftUI \`MPVKit\` / \`AVPlayer\` | GitHub Releases (\`.dmg\`) |
| **Windows** | Tauri v2 (Vue 3) | WebView2 (\`hls.js\` / \`mpegts.js\`), external \`mpv\` | GitHub Releases (\`-setup.exe\`) |
| **Linux** | Tauri v2 (Vue 3) | WebKitGTK + GStreamer, external \`mpv\` | \`.AppImage\`, \`.deb\`, \`.rpm\`, \`.flatpak\` |
| **Android & TV** | Kotlin Jetpack Compose + TV D-Pad | Media3 \`ExoPlayer\` + hardware \`mpvkit\` (\`libass\`) | GitHub Releases (\`.apk\`) |
| **iOS & iPadOS** | Native SwiftUI (iOS 17+) | \`MPVKit\` (LGPL) & \`AVPlayer\` hybrid | SideStore / AltStore & \`.ipa\` |

## Next Steps

- Ready to install? Head to [Installation & Platform Setup](/docs/installation).
- Looking for sources? Browse the [Addons & Shortcode Store](/addons) or read [Extensions & Shortcodes](/docs/extensions-and-shortcodes).
- Building your own extension? Jump to the [Plugin Development SDK](/docs/plugin-sdk).
`,
  },
  {
    slug: 'installation',
    section: 'getting-started',
    title: 'Installation & Platform Setup',
    shortTitle: 'Installation',
    summary:
      'Choose the right build for macOS, Windows, Linux, Android, Android TV, or iOS, resolve OS security prompts, and locate your local VesselRoot folder.',
    readTime: '6 min read',
    markdown: `
All official prebuilt binaries are published directly on [GitHub Releases](https://github.com/falsisdev/vessel/releases/latest) and mirrored on the [Download Page](/download).

## Choosing the Right Package

| Platform | Recommended File | Notes |
| :--- | :--- | :--- |
| **macOS (Apple Silicon M1–M4+)** | \`*_aarch64.dmg\` | Standard Desktop app. \`*_macos_native_arm64.dmg\` is the native SwiftUI preview. Intel Macs (\`x86_64\`) are no longer supported. |
| **Windows 10 / 11 (64-bit)** | \`*_x64-setup.exe\` | Use \`*_arm64-setup.exe\` for Snapdragon/ARM laptops or \`*_x86-setup.exe\` for legacy 32-bit PCs. |
| **Linux (x86_64)** | \`*.AppImage\` | Also available as \`.deb\` (Debian/Ubuntu), \`.rpm\` (Fedora/RHEL), and \`.flatpak\` (Steam Deck / Silverblue). |
| **Android & Android TV** | \`*_android_arm64-v8a.apk\` | Use \`armeabi-v7a\` for 32-bit budget TV sticks, \`x86_64\` for Chromebooks, or \`universal\` if unsure. |
| **iOS & iPadOS 17+** | SideStore / AltStore Source | Add \`altstore-source.json\` from the [Download Page](/download) for automatic updates, or sideload \`*-iOS-unsigned.ipa\`. |

## Platform-Specific Setup Notes

### macOS Gatekeeper ("Vessel is damaged and can't be opened")

Because Vessel is distributed without a paid Apple Developer notarization certificate, macOS adds a quarantine flag to browser downloads.

1. Open the \`.dmg\` and drag **Vessel.app** into **Applications**.
2. Run once in Terminal:

\`\`\`bash
xattr -cr /Applications/Vessel.app
\`\`\`

3. Launch **Vessel** normally from Applications or Spotlight.

### Windows SmartScreen

On unsigned Windows installers, SmartScreen may show *"Windows protected your PC"*. Click **More info → Run anyway**.

### Linux Packages

\`\`\`bash
# AppImage (portable)
chmod +x Vessel_*.AppImage && ./Vessel_*.AppImage

# Debian / Ubuntu
sudo apt install ./Vessel_*.deb

# Fedora / RHEL
sudo dnf install ./Vessel-*.rpm

# Flatpak
flatpak install --user Vessel_*_amd64.flatpak
flatpak run dev.falsis.vessel
\`\`\`

### Optional: External \`mpv\` Backend (Desktop)

Vessel plays HLS, MP4, WebM, and MPEG-TS natively inside its built-in player. Installing \`mpv\` in your \`PATH\` unlocks one-click handoff for MKV, HEVC/H.265, and complex multi-track audio on Desktop:

\`\`\`bash
# macOS
brew install mpv

# Windows
winget install mpv.net

# Ubuntu / Debian
sudo apt install mpv
\`\`\`

## Local Data Directory (\`<VesselRoot>\`)

Everything Vessel stores stays on your device inside \`<VesselRoot>\`:

\`\`\`text
<VesselRoot>/
├── storage.db     # SQLite (WAL + FTS5): library, watch progress, plugins, domain grants, IPTV, cache
├── downloads/     # Offline media, master.m3u8, local segments, bundled audio & subtitles
├── plugins/       # Installed .plugin.vessel archives and extracted runtime files
├── themes/        # Imported *.theme.vessel custom color palettes
├── locales/       # Custom <lang>.json UI translations (loaded alongside 12 built-in languages)
└── backups/       # Exported *.backup.vessel JSON snapshots
\`\`\`

> Under Linux Flatpak, \`<VesselRoot>\` defaults to \`~/.var/app/dev.falsis.vessel/data/dev.falsis.vessel\`.

## Building from Source

Requires **Rust 1.89+**, **Node.js 20+**, and **pnpm 10+**:

\`\`\`bash
git clone https://github.com/falsisdev/vessel.git
cd vessel
pnpm install
pnpm --filter @vessel/desktop tauri dev
\`\`\`
`,
  },
];
