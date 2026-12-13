> 🌐 **English** · [Türkçe](Home-tr) · [Plugin SDK](Plugin-Development-SDK) · [Wiki Home](Home)

# Vessel Studio: Modular UI, Widgets, Browser Tabs & Automation

**Vessel Studio** (introduced in **v0.5.0**) transforms Vessel from a fixed-layout streaming center into a fully modular workspace where every bar, screen region, theme token, tab pane, and plugin widget can be tailored cleanly without sacrificing native frame rates.

---

## 1. Modular Toolbar & System Section Customization

Enter **Customize Navigation Bar** (either via the pencil icon in the sidebar/navbar or **Settings → Appearance & UI Customization**):

- **Pointer-Event Drag & Drop Reordering:** Smoothly drag navigation modules (`Home`, `Search`, `Library`, `Live TV`, `Downloads`, `Extensions`) across the bar or drop hidden icons back into the Hidden Tray.
- **Independent System Section:** Drag and reorder **Customize / Done** and **Settings** independently inside the System section, and dock the System section at either the **`End`** (bottom/right) or **`Start`** (top/left) edge.
- **4 Edges & 6 Toolbar Modes:** Pin the bar to **`Left`**, **`Right`**, **`Top`**, or **`Bottom`** across `Expanded Sidebar`, `Pinned Sidebar`, `Collapsed Rail`, `Floating Bottom Dock`, `Top Navbar`, or `Hidden`.

---

## 2. 12-Column Dense Bento Studio (Desktop: Home, Library & Search Only)

Starting with **v0.6.5**, **Vessel Studio** is intentionally lightweight and focused:
- **Desktop:** Studio edits only **Home**, **Library**, and **Search** content layouts (removed from Live TV, Details, Downloads, and Settings).
- **Android & Android TV:** Vessel Studio and Workspace Profiles are completely removed for lower RAM usage and simpler UX; Top Bar & Navigation, Appearance & Theme (with live preview skeletons), Continue Watching card styling, and TV / Shortcuts settings live directly inside **Settings**.
- **Workspace Profiles Removed:** All platforms use a single unified layout configuration (existing profiles automatically migrate to the active configuration without data loss).
- **Independent Shortcuts:** Automation rules are decoupled from Studio and start **empty by default** on fresh installations.

---

## 3. Live Theme Studio, UI Preview Skeletons & Continue Watching Cards

### Live Theme Studio & Visual Tokens
Open **Theme Studio** to edit and preview colors live (`bgBase`, `bgSurface`, `bgElevated`, `textPrimary`, `textMuted`, `accent`, `accentSecondary`, `border`), adjust **Border Radius**, **UI Scale**, **Font Family**, optional **Surface Glass Blur** (disabled by default for zero idle GPU cost), and optional **Adaptive Artwork Accent**, then save or import `.theme.vessel` files. Every appearance, navigation, and **Continue Watching** card setting includes an instant **UI Preview Skeleton**.

---

## 4. Desktop Browser Tabs, 4-Pane Split View & Background Media

Enable **Desktop Browser Tabs** in Settings or the Customize Palette (optionally available on large non-TV Android Tablets too; never shown on Phones or Android TV):

- **Multi-Tab Navigation:** Ctrl/Cmd+Click or Middle-Click any media poster card to open Details in a background tab, pin favorite tabs, and group tabs with color tags.
- **Up to 4-Pane OS-Style Snap Split View:** Drag any tab into the main viewport to summon edge & corner **Snap Drop Zones** (Left/Right/Top/Bottom `50%`, 4 corners for `3x`/`4x`, or Center `1x`), or use the compact Split menu in the tab bar toolbar to switch between **`1x`**, **`2x Horizontal`**, **`2x Vertical`**, **`3x`**, and **`4x`**.
- **Background Playback Controller:** Leaving a playing tab keeps audio/video controls accessible in a draggable **Mini Preview** window or compact **Music Bar** (or automatically pauses if set to `Pause`).

---

## 5. Shortcuts-Style Automation Engine & LAN PIN TV Sync

- **Event-Driven Automations (`AutomationRule`):** Trigger workspace switches, theme changes, tab actions, or notifications on **`app_launch`**, **`screen_enter`**, **`playback_start`**, **`playback_end`**, **`fullscreen_changed`**, or scheduled **`time_schedule`** (`HH:mm`). Zero CPU overhead when no time rules are configured.
- **Companion LAN TV Blueprint Sync:** Export a Desktop Studio blueprint over a temporary **180-second PIN-protected local HTTP server** (`host:port` + 6-digit PIN) and import it straight onto Android TV / Tablet in **Settings → Vessel Studio → Masaüstünden Aktar (PIN)**.
- **Android Mobile & TV Ergonomics:** Phone/Tablet screens use touch dialogs and up/down controls; Android TV uses D-Pad focusable **`OK -> Arrow Keys -> OK`** Studio ordering inside **Vessel Studio**.
