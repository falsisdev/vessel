> 🌐 **English** · [Türkçe](Home-tr) · [Plugin SDK](Plugin-Development-SDK) · [Wiki Home](Home)

# Themes, Appearance & Shortcuts

Vessel focuses on a fast, distraction-free, media-first interface across **Desktop**, **Android**, and **Android TV** while still offering deep appearance customization and event-driven shortcuts.

---

## 1. Streamlined Desktop Navigation & Command Palette

- **Persisted Collapsible Left Sidebar:** Toggle between the expanded sidebar (icons + labels) and compact icon rail via the bottom **Collapse/Expand** button or **`Cmd/Ctrl + B`**. Your choice is saved across app restarts.
- **Native macOS Overlay Title Bar:** Seamless window chrome with integrated drag region on macOS.
- **Global Command Palette (`Cmd/Ctrl + K`):** Open the Spotlight-style palette from any screen to search your Library, jump straight to any section (`Cmd/Ctrl + 1..6`), launch **Theme Studio** / **Shortcuts**, or trigger a global multi-plugin search.
- **Sidebar Update Badges & Plugin Health:** Subtle dot indicators appear on **Extensions** or **Settings** only when updates are available, and **Extensions** displays live per-plugin latency/health badges (`ms` green/amber, `Timeout`/`Error` red).
- **Desktop Player Ergonomics:** Clean Android-matched circular top HUD, OS **MediaSession** hardware media keys & Now Playing metadata, hover timeline skip-segment labels, and **drag-and-drop local subtitles** (`.srt`, `.vtt`, `.ass`, `.ssa`).
- **Note on Retired Workspace Features:** Legacy Bento drag-and-drop grids, Widget Store, Desktop/Tablet Browser Tabs, and 4-pane Split View were retired to keep startup fast, memory low, and layouts clean and consistent across platforms.

---

## 2. Live Theme Studio, Preview Skeletons & Continue Watching Cards

- **Live Theme Studio:** Edit and preview all theme color tokens (`bgBase`, `bgSurface`, `bgElevated`, `textPrimary`, `textMuted`, `accent`, `accentSecondary`, `border`, `success`, `warning`, `danger`) using either the color picker or **direct hex text input** (`#RRGGBB`), adjust **Border Radius**, **UI Scale**, optional **Surface Glass Blur**, and optional **Adaptive Artwork Accent**, then save or import `.theme.vessel` files. Closing without saving cleanly reverts unsaved live preview changes.
- **UI Preview Skeletons:** Appearance and **Continue Watching** card customization (layout, card size, progress bar style, badges) include instant live preview skeletons inside **Settings**.
- **Home Feeds Ordering:** Reorder or hide catalog shelves and pick spotlight hero sources directly from the **Home Feeds** modal on the Home screen.

---

## 3. Shortcuts & Event-Driven Automations

- **Event-Driven Automations (`AutomationRule`):** Trigger theme changes, player profile overrides, or notifications on **`app_launch`**, **`screen_enter`**, **`playback_start`**, **`playback_end`**, **`fullscreen_changed`**, or scheduled **`time_schedule`** (`HH:mm`). Starts empty by default with zero idle CPU overhead.
- **Background Playback Mode:** Configure what happens when leaving the player on Desktop (**Mini Preview**, **Audio Bar Only**, or **Pause & Close**).
