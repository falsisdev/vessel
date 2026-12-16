> 🌐 [English](Plugin-Development-Guide) · [Türkçe](Plugin-Development-Guide-tr) · [Español](Plugin-Development-Guide-es) · **Deutsch** · [Français](Plugin-Development-Guide-fr) · [Русский](Plugin-Development-Guide-ru) · [日本語](Plugin-Development-Guide-ja) · [中文](Plugin-Development-Guide-zh) · [API Reference](Plugin-API-Reference) · [Startseite](Home-de)

# Schritt-für-Schritt-Anleitung zur Plugin-Entwicklung

**Vessel**-Plugins werden in **TypeScript** (`.ts`) oder **JavaScript** (`.js`) geschrieben und in isolierten **QuickJS**-Sandboxes mit integriertem **oxc**-Type-Stripper ausgeführt — ganz ohne Node.js oder Bundler.

> Vollständige Typen, Enums und `vessel.d.ts`: **[Plugin API Reference](Plugin-API-Reference)**.

---

## Schritt 1 — Runtime-Regeln (QuickJS + `oxc`)
- **Nur erasable TypeScript:** Kein `enum`, kein `namespace` und keine Parameter-Properties (`private x: string`). Nutze `as const`-Objekte und Union-Types (`"movie" | "series" | "live"`).
- **Erlaubte Imports:** `import { definePlugin, http, html, crypto, storage, archive, unpack, evalWithEnv } from "vessel";` sowie relative Imports mit Dateiendung (`./helpers.ts`). Node.js-Module sind blockiert.
- **Domain-Sicherheit:** Alle ausgehenden Hosts müssen in `manifest.json` → `domains` stehen (`allowAnyHttps: false`).
- **`[VesselDomainBlockedError]` niemals verschlucken:** In jedem `catch`-Block erneut werfen, damit Vessel den Freigabe-Dialog anzeigen kann.

---

## Schritt 2 — Ordnerstruktur & `manifest.json`

```json
{
  "schemaVersion": 1,
  "id": "mein-katalog",
  "name": "Mein Katalog",
  "version": "1.0.0",
  "author": "Dein Name",
  "entry": "index.ts",
  "capabilities": ["vod", "search"],
  "contentTypes": ["movie", "series"],
  "languages": ["de", "en"],
  "domains": ["beispiel.org", "*.beispiel.org"],
  "allowAnyHttps": false,
  "settingsSchema": [
    { "key": "mirrorUrl", "label": "Basis-URL", "type": "text", "default": "https://beispiel.org" }
  ]
}
```

---

## Schritt 3 — `index.ts` implementieren

```ts
import { definePlugin, http, html, storage } from "vessel";

const rethrowIfBlocked = (err: unknown) => {
  if (String(err).includes("VesselDomainBlockedError")) throw err;
};

export default definePlugin({
  async getHomeFeed(_cursor?: string | null) {
    const base = String((await storage.getSetting("mirrorUrl")) ?? "https://beispiel.org").replace(/\/+$/, "");
    try {
      const res = await http.get(`${base}/`);
      const doc = html.parse(res.text()); // Immer res.text() / res.json() / res.bytes() verwenden
      const items = doc.select(".card").map((el) => ({
        nativeId: el.selectOne("a")?.attr("href") ?? "",
        type: "movie" as const,
        isAnime: false,
        title: el.selectOne("h3")?.text().trim() ?? "",
        poster: el.selectOne("img")?.attr("src") ?? undefined,
      })).filter((it) => it.nativeId && it.title);
      return { sections: [{ id: "home", title: "Beliebt", layout: "poster", items }], nextCursor: null };
    } catch (err) {
      rethrowIfBlocked(err);
      return { sections: [], nextCursor: null };
    }
  },

  async search(query: string, _filters: Record<string, string>, page = 1) {
    return { items: [], hasNextPage: false };
  },

  async getDetails(nativeId: string) {
    return {
      nativeId,
      type: "movie" as const,
      isAnime: false,
      title: "Demo",
      episodes: [{ streamId: nativeId, season: 1, episode: 1, tags: [] }],
    };
  },

  async getStreams(streamId: string) {
    return {
      streams: [
        {
          url: `https://cdn.beispiel.org/${streamId}/master.m3u8`,
          kind: "hls" as const,
          quality: "1080p",
          label: "CDN • 1080p",
          flags: ["requires_proxy" as const],
          headers: { Referer: "https://beispiel.org/" },
        },
      ],
      subtitles: [],
    };
  },
});
```

---

## Schritt 4 — `vessel.*` API-Kurzreferenz
- **`vessel.http`:** `get`, `post`, `request` → `{ status, url, headers, text(encoding?), json(), bytes() }`
- **`vessel.html`:** `parse(markup)` → `select`, `selectOne`, `text`, `attr`, `attrs`, `html`, `children`, `parent`
- **`vessel.crypto`:** `base64Encode/Decode/DecodeBytes`, `hexEncode/Decode`, `md5`, `sha1`, `sha256`, `hmacSha256`, `aesEncrypt/Decrypt`, `rc4`
- **`vessel.storage`:** `get`, `set`, `remove`, `getSetting`
- **`vessel.archive`:** `unzipEntries(bytes)`, `gunzip(bytes)`, `decodeText(bytes, encoding?)`
- **`vessel.unpack` & `vessel.evalWithEnv`:** Dean-Edwards-Entpacker & isolierte Ausführung.
- **Weitere Capabilities:** `subtitles` (`searchSubtitles`, `resolveSubtitle`), `live_tv`, `debrid`, `uiModules` (`renderModule`, `onModuleAction`).

---

## Schritt 5 — Im Dev-Modus testen & veröffentlichen
1. Öffne **Erweiterungen → Quelle prüfen**, füge den lokalen Ordnerpfad ein und installiere.
2. Für Repositories setze `sourcePath` in `repo.json` auf die vollständige HTTPS-URL deiner `manifest.json` oder verpacke den Ordner als `.plugin.vessel` (`.zip`).
