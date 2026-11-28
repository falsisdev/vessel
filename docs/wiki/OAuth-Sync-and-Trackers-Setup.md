> 🌐 **English** · [Türkçe](Home-tr) · [Wiki Home](Home)

# OAuth 2.0, Google Drive Cloud Sync & Watch Trackers Setup

Vessel keeps all OAuth credentials in your OS hardware-backed keyring (`Keyring` on macOS/Windows/Linux, Android `KeyStore` AES-256-GCM) and never routes authentication through third-party Vessel servers. Because each user self-hosts their OAuth client, you register a free OAuth App once per provider and paste the `Client ID` (plus optional `Client Secret`) into **Settings → Cloud Sync** or **Watch Trackers**.

---

## Redirect URIs Used by Vessel

| Platform | Flow | Redirect URI to Whitelist |
| :--- | :--- | :--- |
| **Desktop** (`macOS` / `Windows` / `Linux`) | Loopback PKCE | `http://127.0.0.1` *(Desktop binds a local ephemeral loopback port per authorization)* |
| **Android / Android TV** | App Link PKCE | `vessel://oauth/callback` |

> Each provider card inside **Settings → Cloud Sync / Watch Trackers** includes a one-click **Copy Redirect URI**, **Open Developer Portal**, and inline **Setup Guide**, and automatically opens **OAuth Client Settings** if you click Connect before saving a `Client ID`.

---

## 1. Google Drive Sync (`appDataFolder`)

1. Open [Google Cloud Console — Credentials](https://console.cloud.google.com/apis/credentials) and create or select a project.
2. Enable the **Google Drive API** under *APIs & Services → Library*.
3. Under *OAuth consent screen*, select **External** (or Internal), add your account under *Test users* if unpublished, and add scope `https://www.googleapis.com/auth/drive.appdata`.
4. Under *Create Credentials → OAuth client ID*:
   - On **Desktop**: choose **Desktop app** (automatically allows `http://127.0.0.1` loopback redirects), copy **Client ID** and **Client Secret**.
   - On **Android**: configure an **OAuth Client** matching `vessel://oauth/callback` (or Web/Desktop PKCE flow supported by your client).
5. Paste the `Client ID` / `Client Secret` in **Settings → Cloud Sync → OAuth Client**, save, and click **Connect Google Drive**.

Vessel stores encrypted library state, dual-coordinate watch progress, manual metadata overrides, and SQLite **deletion tombstones** in the private `appDataFolder` using Last-Write-Wins (LWW) conflict resolution.

---

## 2. Trakt (`OAuth 2.0 + Device Code`)

1. Visit [Trakt OAuth Applications](https://trakt.tv/oauth/applications) → **New Application**.
2. Add redirect URI (`http://127.0.0.1` for Desktop / `vessel://oauth/callback` for Android).
3. Save **Client ID** and **Client Secret** inside **Watch Trackers → Trakt → OAuth Client**.
4. Click **Connect OAuth** (or TV **Device Code** flow where shown).

---

## 3. AniList

1. Visit [AniList Developer Clients](https://anilist.co/settings/developer) → **Create New Client**.
2. Set Redirect URL (`http://127.0.0.1` on Desktop or `vessel://oauth/callback` on Android).
3. Copy **Client ID** (and **Client Secret** if required) into Vessel → **Watch Trackers → AniList**.

---

## 4. Simkl, MyAnimeList (MAL) & Kitsu

- **Simkl:** Register an app at [Simkl Developer Apps](https://simkl.com/settings/developer/), copy `Client ID` & `Client Secret`.
- **MyAnimeList:** Create an API client at [MAL API Config](https://myanimelist.net/apiconfig) (supports PKCE with `App Link` or `Loopback` redirect URI).
- **Kitsu:** Register client credentials or use password/OAuth slot in **Watch Trackers → Kitsu**.

> Offline or queued scrobble updates remain in SQLite (`tracker_queue`) and flush automatically when connectivity returns or when clicking **Flush Queue**.
