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

## 2. 12-Column Visual Bento Studio & Widget Store

Click **Studio** in the Home hero or **Customize Navigation Bar → Studio Mode** to edit screen layouts live:

- **Screen Blueprints:** Separate isolated blueprints per device class (`desktop`, `mobile`, `tv`) stored per workspace profile across `home`, `details`, `player_hud`, `search`, `library`, `live_tv`, `downloads`, and `settings`.
- **12-Column Responsive Bento Grid (Desktop):** Resize cards across `3c`, `4c`, `6c`, `9c`, or `12c` widths, reorder sections up/down, hide unused blocks, and configure Hero buttons (`Watch Now` / `More Info`).
- **Player HUD Configurator:** Open Player Settings → **Studio HUD Buttons** to show/hide top-bar pills (`Details`, `Lock`, `Episodes`, `Sources`, `Audio`, `Subtitles`, `Stats`, `MPV`).
- **Vessel Widget Store:** Browse and add built-in blocks (`Spotlight Hero`, `Continue Watching`, `Library Stats`, `Quick Random`, `Live TV Quick Switch`, `Plugin Catalogs`) as well as sandboxed **Declarative UI DSL widgets** provided by installed plugins!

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
- **Up to 4-Pane Split View:** Switch instantly between **`1x`**, **`2x Horizontal`**, **`2x Vertical`**, **`3x`**, and **`4x` Quad** view to browse Search, Library, Live TV, or even a Player stream side by side.
- **Background Playback Controller:** Leaving a playing tab keeps audio/video controls accessible in a draggable **Mini Preview** window or compact **Music Bar** (or automatically pauses if set to `Pause`).

---

## 5. Shortcuts-Style Automation Engine & LAN PIN TV Sync

- **Event-Driven Automations (`AutomationRule`):** Trigger workspace switches, theme changes, tab actions, or notifications on **`app_launch`**, **`screen_enter`**, **`playback_start`**, **`playback_end`**, **`fullscreen_changed`**, or scheduled **`time_schedule`** (`HH:mm`). Zero CPU overhead when no time rules are configured.
- **Companion LAN TV Blueprint Sync:** Export a Desktop Studio blueprint over a temporary **180-second PIN-protected local HTTP server** (`host:port` + 6-digit PIN) and import it straight onto Android TV / Tablet in **Settings → Vessel Studio → Masaüstünden Aktar (PIN)**.
- **Android Mobile & TV Ergonomics:** Phone/Tablet screens use touch dialogs and up/down controls; Android TV uses D-Pad focusable **`OK -> Arrow Keys -> OK`** Studio ordering inside **Vessel Studio**.
