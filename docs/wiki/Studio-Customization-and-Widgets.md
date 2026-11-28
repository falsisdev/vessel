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

## 2. 12-Column Dense Bento Studio, Catalog Widgets & Interactive Dice

Click **Studio** in the Home hero or page headers (`Search`, `Library`, `Live TV`, `Downloads`, `Details`, `Settings`) to edit screen layouts live:

- **Screen Blueprints:** Isolated blueprints per device (`desktop`, `mobile`, `tv`) across every screen (`home`, `details`, `player_hud`, `search`, `library`, `live_tv`, `downloads`, `settings`).
- **Dense Bento Grid & Drag-Drop Reorder:** Widgets pack automatically with CSS Grid `dense` flow across `3c`–`12c` widths and `1r`–`3r` row heights, reorder via pointer drag or arrows, and are cleanly **removed** (rather than left dimmed) when deleted—re-adding anytime via the **Widget Store**.
- **Contextual Target Screen & Top Insertion:** Opening the Widget Store from any page targets that active page by default and inserts added widgets at the **top** of the screen list.
- **Desktop Feeds Unified Into Studio & Catalogs Store:** On Desktop, the separate legacy Home "Feeds" button/modal is replaced directly by Studio controls on Hero + Catalogs and per-plugin / per-category catalog widgets (`plugin_catalog::...` & `plugin_catalog_all::...`) inside the **Widget Store**.
- **Interactive "What Should I Watch?" Dice Widget:** Animated `Dices` widget supporting both **Recommendation Card** and **Instant Open** modes across `All` / `Planned` / `Catalogs`.
- **Player HUD Configurator:** Toggle top-bar HUD pills directly inside Player Settings → **Studio HUD Buttons**.

---

## 3. Built-in Workspace Profiles & Live Theme Studio

Switch profiles anytime from the Tab Strip, Customize Palette, Automations modal, or Settings:

| Profile | Description |
| :--- | :--- |
| **`standard`** | Classic Nuvio-inspired full-bleed Hero + Continue Watching + Catalog Rails |
| **`cinema_minimal`** | Distraction-free compact cinema focus with tabs disabled |
| **`arc_station`** | Vertical sidebar tab strip, Arc-style workspaces, & glass highlights |
| **`bento_power`** | Multi-column 12-col dashboard combining Hero, Stats, IPTV, & Plugin DSL widgets |
| **`kodi_dashboard`** | Compact information-dense media center layout + side-by-side panels |

### Live Theme Studio & Visual Tokens
Open **Theme Studio** to edit and preview colors live (`bgBase`, `bgSurface`, `bgElevated`, `textPrimary`, `textMuted`, `accent`, `accentSecondary`, `border`), adjust **Border Radius**, **UI Scale**, **Font Family**, optional **Surface Glass Blur** (disabled by default for zero idle GPU cost), and optional **Adaptive Artwork Accent** (`requestIdleCallback`-scheduled dominant poster color extraction), then save as a user `.theme.vessel` theme.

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
