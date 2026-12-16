> 🌐 [English](Plugin-Development-Guide) · [Türkçe](Plugin-Development-Guide-tr) · [Español](Plugin-Development-Guide-es) · [Deutsch](Plugin-Development-Guide-de) · **Français** · [Русский](Plugin-Development-Guide-ru) · [日本語](Plugin-Development-Guide-ja) · [中文](Plugin-Development-Guide-zh) · [API Reference](Plugin-API-Reference) · [Accueil](Home-fr)

# Guide Étape par Étape de Développement de Plugins

Les plugins **Vessel** sont écrits en **TypeScript** (`.ts`) ou **JavaScript** (`.js`) et exécutés dans un bac à sable **QuickJS** isolé avec suppression de types **oxc** intégrée — aucun Node.js ni bundler requis.

> Référence complète des types, enums et `vessel.d.ts` : **[Plugin API Reference](Plugin-API-Reference)**.

---

## Étape 1 — Règles du Runtime (QuickJS + `oxc`)
- **TypeScript effaçable uniquement :** Évitez `enum`, `namespace` et `constructor(private x: string)`. Utilisez `as const` et des types union (`"movie" | "series" | "live"`).
- **Imports autorisés :** `import { definePlugin, http, html, crypto, storage, archive, unpack, evalWithEnv } from "vessel";` et imports relatifs avec extension explicite (`./helpers.ts`).
- **Sécurité des domaines :** Déclarez chaque hôte dans `manifest.json` → `domains` et conservez `allowAnyHttps: false`.
- **Ne jamais masquer `[VesselDomainBlockedError]` :** Relancez toujours cette erreur dans les blocs `catch`.

---

## Étape 2 — Créer `manifest.json` & `index.ts`

```json
{
  "schemaVersion": 1,
  "id": "mon-catalogue",
  "name": "Mon Catalogue",
  "version": "1.0.0",
  "author": "Votre Nom",
  "entry": "index.ts",
  "capabilities": ["vod", "search"],
  "contentTypes": ["movie", "series"],
  "languages": ["fr", "en"],
  "domains": ["exemple.org", "*.exemple.org"],
  "allowAnyHttps": false
}
```

```ts
import { definePlugin, http, html } from "vessel";

export default definePlugin({
  async getHomeFeed() {
    const res = await http.get("https://exemple.org/");
    const doc = html.parse(res.text()); // Utilisez res.text() / res.json() / res.bytes()
    return { sections: [], nextCursor: null };
  },
  async search(query: string, _filters: Record<string, string>, page = 1) {
    return { items: [], hasNextPage: false };
  },
  async getDetails(nativeId: string) {
    return { nativeId, type: "movie" as const, isAnime: false, title: "Demo", episodes: [] };
  },
  async getStreams(streamId: string) {
    return {
      streams: [{ url: `https://cdn.exemple.org/${streamId}/master.m3u8`, kind: "hls" as const, flags: ["requires_proxy" as const], headers: { Referer: "https://exemple.org/" } }],
      subtitles: [],
    };
  },
});
```

---

## Étape 3 — Résumé de l'API `vessel.*`
- **`vessel.http`:** `get`, `post`, `request` → `{ status, url, headers, text(encoding?), json(), bytes() }`
- **`vessel.html`:** `parse(markup)` → `select`, `selectOne`, `text`, `attr`, `attrs`, `html`, `children`, `parent`
- **`vessel.crypto`:** `base64Encode/Decode/DecodeBytes`, `hexEncode/Decode`, `md5`, `sha1`, `sha256`, `hmacSha256`, `aesEncrypt/Decrypt`, `rc4`
- **`vessel.storage`:** `get`, `set`, `remove`, `getSetting`
- **`vessel.archive`:** `unzipEntries(bytes)`, `gunzip(bytes)`, `decodeText(bytes, encoding?)`
- **`vessel.unpack` & `vessel.evalWithEnv`:** Dépaquetage `p,a,c,k,e,d` et exécution isolée.
- **Autres capacités :** `subtitles` (`searchSubtitles`, `resolveSubtitle`), `live_tv`, `debrid`, `uiModules` (`renderModule`, `onModuleAction`).

---

## Étape 4 — Tester en Dev Mode & Publier
1. Ouvrez **Extensions → Inspecter la source** et collez le chemin local de votre dossier.
2. Dans `repo.json`, renseignez `sourcePath` avec l'URL HTTPS complète vers `manifest.json`, ou compressez en `.plugin.vessel`.
