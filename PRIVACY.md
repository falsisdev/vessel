# Privacy Policy — Vessel

**Last updated:** December 20, 2026

Vessel is a local-first, open-source media center. We do not operate central user-tracking servers, sell data, or display ads.

## 1. Local Storage
Your library, watch progress, preferences, installed plugins, and cached metadata are stored locally on your own device in a local SQLite database.

## 2. Third-Party Integrations (Optional)
Vessel only communicates with third-party services when you explicitly enable or connect them:

- **Watch Trackers (Trakt, AniList, Simkl):** Used solely to authenticate your account, import your watchlists/history, and sync your watch progress. OAuth tokens are stored encrypted/locally in your operating system's secure credential store (Keychain / SecretService / Android Keystore) and are never sent to Vessel developers.
- **Cloud Sync (Google Drive, WebDAV):** Optional encrypted/user-owned backup sync directly between your devices and your own cloud storage.
- **Metadata & Catalog Services (TMDB, Cinemeta, AniList):** Used to fetch posters, descriptions, and episode metadata.
- **Debrid Providers & Community Plugins:** Requests are sent only to domains you explicitly approve via Vessel's domain permission prompt.

## 3. Data Deletion
You can disconnect any third-party account at any time in **Settings → Integrations / Watch Trackers**, which immediately removes stored tokens from your device. Uninstalling Vessel or deleting its local data directory removes all local data permanently.

## 4. Third-Party Notices
Vessel uses Trakt but is not endorsed or certified by Trakt.

## 5. Contact
For privacy questions or issues, please open an issue at [github.com/falsisdev/vessel](https://github.com/falsisdev/vessel/issues).
