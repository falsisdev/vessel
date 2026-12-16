> 🌐 [English](Plugin-Development-Guide) · [Türkçe](Plugin-Development-Guide-tr) · **Español** · [Deutsch](Plugin-Development-Guide-de) · [Français](Plugin-Development-Guide-fr) · [Русский](Plugin-Development-Guide-ru) · [日本語](Plugin-Development-Guide-ja) · [中文](Plugin-Development-Guide-zh) · [API Reference](Plugin-API-Reference) · [Inicio](Home-es)

# Guía Paso a Paso para Desarrollar Plugins en Vessel

Los plugins de **Vessel** se escriben en **TypeScript** (`.ts`) o **JavaScript** (`.js`) y se ejecutan en un sandbox aislado **QuickJS** con compilación instantánea mediante **oxc** (sin Node.js ni empaquetadores).

> Referencia técnica completa (`vessel.d.ts`, todos los enums y hooks): **[Plugin API Reference](Plugin-API-Reference)**.

---

## Paso 1 — Reglas del Runtime (QuickJS + `oxc`)
- **TypeScript borrable:** No uses `enum`, `namespace` ni propiedades en el constructor (`private x: string`). Usa objetos `as const` y tipos unión (`"movie" | "series" | "live"`).
- **Importaciones permitidas:** `import { definePlugin, http, html, crypto, storage, archive, unpack, evalWithEnv } from "vessel";` y rutas relativas con extensión explícita (`./helpers.ts`). No se permiten módulos de Node.js (`node:fs`, `node:crypto`).
- **Seguridad de dominios:** Declara todos los hosts salientes en `manifest.json` → `domains` y mantén `allowAnyHttps: false`.
- **Nunca ocultes `[VesselDomainBlockedError]`:** Re-lanza siempre ese error en bloques `catch` para que Vessel muestre el diálogo de permiso al usuario.

---

## Paso 2 — Estructura y `manifest.json`

```json
{
  "schemaVersion": 1,
  "id": "mi-catalogo",
  "name": "Mi Catálogo",
  "version": "1.0.0",
  "author": "Tu Nombre",
  "entry": "index.ts",
  "capabilities": ["vod", "search"],
  "contentTypes": ["movie", "series"],
  "languages": ["es", "en"],
  "domains": ["ejemplo.org", "*.ejemplo.org"],
  "allowAnyHttps": false,
  "settingsSchema": [
    { "key": "mirrorUrl", "label": "URL Base", "type": "text", "default": "https://ejemplo.org" }
  ]
}
```

---

## Paso 3 — Implementar `index.ts`

```ts
import { definePlugin, http, html, storage } from "vessel";

const rethrowIfBlocked = (err: unknown) => {
  if (String(err).includes("VesselDomainBlockedError")) throw err;
};

export default definePlugin({
  async getHomeFeed(_cursor?: string | null) {
    const base = String((await storage.getSetting("mirrorUrl")) ?? "https://ejemplo.org").replace(/\/+$/, "");
    try {
      const res = await http.get(`${base}/`);
      const doc = html.parse(res.text()); // Usa res.text() / res.json() / res.bytes() (no existe res.body)
      const items = doc.select(".card").map((el) => ({
        nativeId: el.selectOne("a")?.attr("href") ?? "",
        type: "movie" as const,
        isAnime: false,
        title: el.selectOne("h3")?.text().trim() ?? "",
        poster: el.selectOne("img")?.attr("src") ?? undefined,
      })).filter((it) => it.nativeId && it.title);
      return { sections: [{ id: "home", title: "Populares", layout: "poster", items }], nextCursor: null };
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
          url: `https://cdn.ejemplo.org/${streamId}/master.m3u8`,
          kind: "hls" as const,
          quality: "1080p",
          label: "CDN • 1080p",
          flags: ["requires_proxy" as const],
          headers: { Referer: "https://ejemplo.org/" },
        },
      ],
      subtitles: [],
    };
  },
});
```

---

## Paso 4 — Referencia Rápida de la API `vessel.*`
- **`vessel.http`:** `get(url, opts?)`, `post(url, body?, opts?)`, `request(opts)` → `{ status, url, headers, text(encoding?), json(), bytes() }`
- **`vessel.html`:** `parse(markup)` → `select`, `selectOne`, `text`, `attr`, `attrs`, `html`, `children`, `parent`, `next`, `prev`
- **`vessel.crypto`:** `base64Encode/Decode/DecodeBytes`, `hexEncode/Decode`, `md5`, `sha1`, `sha256`, `hmacSha256`, `aesEncrypt/Decrypt`, `rc4`
- **`vessel.storage`:** `get`, `set`, `remove`, `getSetting`
- **`vessel.archive`:** `unzipEntries(bytes)`, `gunzip(bytes)`, `decodeText(bytes, encoding?)`
- **`vessel.unpack` & `vessel.evalWithEnv`:** Desempaquetado `p,a,c,k,e,d` y evaluación aislada.
- **Capacidades adicionales:** `subtitles` (`searchSubtitles`, `resolveSubtitle`), `live_tv`, `debrid` (`accountStatus`, `checkCached`, `resolveMagnet`, `unrestrictLink`), `uiModules` (`renderModule`, `onModuleAction`).

---

## Paso 5 — Probar en Dev Mode y Publicar
1. Abre **Extensiones → Inspeccionar fuente**, pega la ruta local de tu carpeta y haz clic en **Instalar**.
2. Para publicar un repositorio, añade `repo.json` con `sourcePath` apuntando a la URL HTTPS completa de tu `manifest.json`, o empaqueta como `.plugin.vessel` (`.zip` con `manifest.json` en la raíz).
