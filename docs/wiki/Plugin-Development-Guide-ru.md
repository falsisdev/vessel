> 🌐 [English](Plugin-Development-Guide) · [Türkçe](Plugin-Development-Guide-tr) · [Español](Plugin-Development-Guide-es) · [Deutsch](Plugin-Development-Guide-de) · [Français](Plugin-Development-Guide-fr) · **Русский** · [日本語](Plugin-Development-Guide-ja) · [中文](Plugin-Development-Guide-zh) · [API Reference](Plugin-API-Reference) · [Главная](Home-ru)

# Пошаговое руководство по разработке плагинов

Плагины **Vessel** пишутся на **TypeScript** (`.ts`) или **JavaScript** (`.js`) и выполняются в изолированной песочнице **QuickJS** со встроенным **oxc**-компилятором — без Node.js и сборщиков.

> Полный справочник типов, перечислений и `vessel.d.ts`: **[Plugin API Reference](Plugin-API-Reference)**.

---

## Шаг 1 — Ограничения среды (QuickJS + `oxc`)
- **Только стираемый TypeScript:** Не используйте `enum`, `namespace` и свойства в конструкторе (`private x: string`). Используйте `as const` и union-типы (`"movie" | "series" | "live"`).
- **Разрешённые импорты:** `import { definePlugin, http, html, crypto, storage, archive, unpack, evalWithEnv } from "vessel";` и относительные импорты с расширением (`./helpers.ts`).
- **Безопасность доменов:** Укажите все домены в `manifest.json` → `domains` и оставьте `allowAnyHttps: false`.
- **Не подавляйте `[VesselDomainBlockedError]`:** Всегда пробрасывайте эту ошибку в `catch`, чтобы пользователь увидел запрос разрешения.

---

## Шаг 2 — `manifest.json` и `index.ts`

```json
{
  "schemaVersion": 1,
  "id": "my-catalog",
  "name": "My Catalog",
  "version": "1.0.0",
  "entry": "index.ts",
  "capabilities": ["vod", "search"],
  "contentTypes": ["movie", "series"],
  "languages": ["ru", "en"],
  "domains": ["example.org", "*.example.org"],
  "allowAnyHttps": false
}
```

```ts
import { definePlugin, http, html } from "vessel";

export default definePlugin({
  async getHomeFeed() {
    const res = await http.get("https://example.org/");
    const doc = html.parse(res.text()); // Всегда используйте res.text() / res.json() / res.bytes()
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
      streams: [{ url: `https://cdn.example.org/${streamId}/master.m3u8`, kind: "hls" as const, flags: ["requires_proxy" as const], headers: { Referer: "https://example.org/" } }],
      subtitles: [],
    };
  },
});
```

---

## Шаг 3 — Краткий справочник API `vessel.*`
- **`vessel.http`:** `get`, `post`, `request` → `{ status, url, headers, text(encoding?), json(), bytes() }`
- **`vessel.html`:** `parse(markup)` → `select`, `selectOne`, `text`, `attr`, `attrs`, `html`, `children`, `parent`
- **`vessel.crypto`:** `base64Encode/Decode/DecodeBytes`, `hexEncode/Decode`, `md5`, `sha1`, `sha256`, `hmacSha256`, `aesEncrypt/Decrypt`, `rc4`
- **`vessel.storage`:** `get`, `set`, `remove`, `getSetting`
- **`vessel.archive`:** `unzipEntries(bytes)`, `gunzip(bytes)`, `decodeText(bytes, encoding?)`
- **`vessel.unpack` & `vessel.evalWithEnv`:** Распаковка `p,a,c,k,e,d` и изолированное выполнение.
- **Дополнительные роли:** `subtitles` (`searchSubtitles`, `resolveSubtitle`), `live_tv`, `debrid`, `uiModules` (`renderModule`, `onModuleAction`).

---

## Шаг 4 — Тестирование в Dev Mode и публикация
1. Откройте **Расширения → Проверить источник** и вставьте путь к локальной папке плагина.
2. В `repo.json` указывайте полный HTTPS URL к `manifest.json` в поле `sourcePath`, либо упакуйте файлы в `.plugin.vessel` (`.zip`).
