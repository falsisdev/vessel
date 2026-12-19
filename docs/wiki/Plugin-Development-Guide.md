> 🌐 **English** · [Türkçe](Plugin-Development-Guide-tr) · [Español](Plugin-Development-Guide-es) · [Deutsch](Plugin-Development-Guide-de) · [Français](Plugin-Development-Guide-fr) · [Русский](Plugin-Development-Guide-ru) · [日本語](Plugin-Development-Guide-ja) · [中文](Plugin-Development-Guide-zh) · [API Reference](Plugin-API-Reference) · [Wiki Home](Home)

# Step-by-Step Plugin Development Guide

This guide walks you from an empty folder to a tested, packaged, and publishable **Vessel** TypeScript plugin. Vessel runs every plugin natively in an isolated **QuickJS** sandbox with an embedded **oxc** TypeScript stripper—so you do **not** need Node.js, Webpack, or a bundler during local development.

> Looking for exact method signatures, return schemas, and `vessel.d.ts` definitions? See the **[Complete Plugin API Reference](Plugin-API-Reference)**.

---

## Step 1 — Understand the Runtime Rules

Before writing code, keep these QuickJS + `oxc` constraints in mind:

1. **Pure Erasable TypeScript Only:** `oxc` strips TypeScript type annotations at load time. Avoid `enum`, `namespace`, and constructor parameter properties (`constructor(private x: string)`). Use `as const` objects and union types (`type Kind = "movie" | "series" | "live"`) instead.
2. **Allowed Imports:**
   - Virtual SDK module: `import { definePlugin, http, html, crypto, storage, archive, unpack, evalWithEnv } from "vessel";` (or use `globalThis.vessel.*` directly).
   - Relative ES6 imports inside your plugin folder (with explicit `.ts` / `.js` extension): `import { parseCard } from "./helpers.ts";`. Parent-directory escapes (`../`) are blocked.
   - **No Node.js built-ins** (`node:fs`, `node:crypto`, `node:path`) and **no external `npm` packages** in runtime code (built-in compatibility shims exist for `cheerio`, `crypto-js`, `axios`, and `path`).
3. **Domain Security:** Every outbound host your plugin contacts must be listed in `manifest.json` → `domains` (wildcards like `*.example.org` match both apex and subdomains). Keep `allowAnyHttps: false`.
4. **Never Swallow `[VesselDomainBlockedError]`:** If you wrap `http.get(...)` in `try { ... } catch (err)`, always rethrow errors containing `VesselDomainBlockedError` so Vessel can show the user the *Allow Once / Always Allow* permission prompt.

---

## Step 2 — Create Your Plugin Folder & `manifest.json`

Create a directory on your machine (for example `~/vessel-plugins/my-catalog/`):

```text
my-catalog/
├── manifest.json
├── index.ts
└── helpers.ts        # optional relative module
```

Create `manifest.json`:

```json
{
  "schemaVersion": 1,
  "id": "my-catalog",
  "name": "My Catalog",
  "version": "1.0.0",
  "author": "Your Name",
  "description": "Step-by-step sample VOD and search plugin for Vessel.",
  "entry": "index.ts",
  "icon": "https://example.org/icon.png",
  "minCoreVersion": "0.7.0",
  "capabilities": ["vod", "search"],
  "contentTypes": ["movie", "series"],
  "languages": ["en"],
  "domains": [
    "example.org",
    "*.example.org"
  ],
  "allowAnyHttps": false,
  "isAdult": false,
  "files": ["helpers.ts"],
  "settingsSchema": [
    {
      "key": "mirrorUrl",
      "label": "Mirror Base URL",
      "type": "text",
      "default": "https://example.org",
      "placeholder": "https://example.org"
    },
    {
      "key": "preferDub",
      "label": "Prefer Dubbed Streams",
      "type": "toggle",
      "default": false
    }
  ]
}
```

> **Checklist:**
> - `id` must be lowercase alphanumeric with `-` or `_` (e.g. `my-catalog`).
> - List every extra relative file you import in `files` if you package via raw GitHub URLs.
> - For anime plugins, add `"anime"` to `contentTypes`, but always set `type: "series"` (or `"movie"`) and `isAnime: true` in your returned media items.

---

## Step 3 — Write a Shared Helper (`helpers.ts`)

Create `helpers.ts` for safe HTTP fetching (properly rethrowing domain blocks) and reading user settings:

```ts
import { http, storage } from "vessel";

export function rethrowIfDomainBlocked(err: unknown): void {
  const msg = String(err);
  if (msg.includes("VesselDomainBlockedError") || msg.includes("VesselChallengeRequiredError")) {
    throw err;
  }
}

export async function getBaseUrl(): Promise<string> {
  const custom = await storage.getSetting("mirrorUrl");
  const base = typeof custom === "string" && custom.trim() ? custom.trim() : "https://example.org";
  return base.replace(/\/+$/, "");
}

export async function fetchHtml(url: string): Promise<string | null> {
  try {
    const res = await http.get(url, {
      headers: { Accept: "text/html,application/xhtml+xml" },
      timeoutMs: 12000,
    });
    if (res.status < 200 || res.status >= 300) return null;
    return res.text();
  } catch (err) {
    rethrowIfDomainBlocked(err);
    return null;
  }
}
```

> **Important:** `http.get` returns a response with **methods** `res.text(encoding?)`, `res.json()`, and `res.bytes()`—there is **no** `res.body` property.

---

## Step 4 — Implement the Core Provider (`index.ts`)

Every VOD/Search plugin exports `getHomeFeed`, `search`, `getDetails`, and `getStreams` via `definePlugin(...)`:

```ts
import { definePlugin, html, http, storage } from "vessel";
import { fetchHtml, getBaseUrl, rethrowIfDomainBlocked } from "./helpers.ts";

export default definePlugin({
  async getHomeFeed(cursor?: string | null) {
    const base = await getBaseUrl();
    const pageUrl = cursor ? `${base}/trending?page=${encodeURIComponent(cursor)}` : `${base}/`;
    const markup = await fetchHtml(pageUrl);
    if (!markup) return { sections: [], nextCursor: null };

    const doc = html.parse(markup);
    const items = doc.select(".card").map((card) => {
      const href = card.selectOne("a")?.attr("href") ?? "";
      const title = card.selectOne(".card-title")?.text().trim() ?? "";
      const poster = card.selectOne("img")?.attr("src") ?? undefined;
      const isSeries = href.includes("/series/");
      return {
        nativeId: href,
        type: (isSeries ? "series" : "movie") as "movie" | "series",
        isAnime: false,
        title,
        poster: poster ? new URL(poster, base).href : undefined,
      };
    }).filter((it) => it.nativeId && it.title);

    return {
      sections: [
        {
          id: "trending",
          title: "Trending Now",
          layout: "poster",
          items,
        },
      ],
      nextCursor: null,
    };
  },

  async search(query: string, _filters: Record<string, string>, page = 1) {
    const q = query.trim();
    if (!q) return { items: [], hasNextPage: false };

    const base = await getBaseUrl();
    const markup = await fetchHtml(`${base}/search?q=${encodeURIComponent(q)}&page=${page}`);
    if (!markup) return { items: [], hasNextPage: false };

    const doc = html.parse(markup);
    const items = doc.select(".search-item").map((el) => ({
      nativeId: el.attr("data-id") ?? "",
      type: (el.attr("data-type") === "series" ? "series" : "movie") as "movie" | "series",
      isAnime: false,
      title: el.selectOne("h3")?.text().trim() ?? "",
      year: Number(el.attr("data-year")) || undefined,
      poster: el.selectOne("img")?.attr("src") ?? undefined,
    })).filter((it) => it.nativeId && it.title);

    return {
      items,
      hasNextPage: doc.selectOne("a.next-page") !== null,
    };
  },

  async getDetails(nativeId: string) {
    const base = await getBaseUrl();
    const url = new URL(nativeId, base).href;
    const markup = await fetchHtml(url);
    if (!markup) throw new Error(`Failed to load details: ${nativeId}`);

    const doc = html.parse(markup);
    const isSeries = nativeId.includes("/series/");
    const episodes = doc.select(".episode-row").map((row, idx) => ({
      streamId: row.attr("data-stream-id") ?? `${nativeId}#ep-${idx + 1}`,
      season: Number(row.attr("data-season")) || 1,
      episode: Number(row.attr("data-episode")) || idx + 1,
      title: row.selectOne(".ep-title")?.text().trim() || undefined,
      overview: row.selectOne(".ep-desc")?.text().trim() || undefined,
      thumbnail: row.selectOne("img")?.attr("src") || undefined,
      tags: ["sub" as const],
    }));

    return {
      nativeId,
      type: (isSeries ? "series" : "movie") as "movie" | "series",
      isAnime: false,
      title: doc.selectOne("h1")?.text().trim() || nativeId,
      synopsis: doc.selectOne(".synopsis")?.text().trim() || undefined,
      poster: doc.selectOne("img.poster")?.attr("src") || undefined,
      backdrop: doc.selectOne("img.backdrop")?.attr("src") || undefined,
      genres: doc.select(".genre-tag").map((g) => g.text().trim()).filter(Boolean),
      externalIds: {
        imdb: doc.selectOne("[data-imdb]")?.attr("data-imdb") || undefined,
      },
      episodes: episodes.length > 0 ? episodes : [
        { streamId: nativeId, season: 1, episode: 1, tags: [] },
      ],
    };
  },

  async getStreams(streamId: string) {
    const base = await getBaseUrl();
    const preferDub = Boolean(await storage.getSetting("preferDub"));

    try {
      const res = await http.get(`${base}/api/streams?id=${encodeURIComponent(streamId)}`);
      if (res.status < 200 || res.status >= 300) return { streams: [], subtitles: [] };
      const data = res.json<{
        hlsUrl?: string;
        subUrl?: string;
      }>();
      if (!data.hlsUrl) return { streams: [], subtitles: [] };

      return {
        streams: [
          {
            url: data.hlsUrl,
            kind: "hls",
            quality: "1080p",
            label: "Primary CDN • 1080p",
            language: "en",
            audioType: preferDub ? "dub" : "sub",
            priority: 100,
            isDefault: true,
            // Always set requires_proxy when Referer/Origin/custom User-Agent is needed
            flags: ["requires_proxy"],
            headers: {
              Referer: `${base}/`,
              Origin: base,
            },
            subtitles: data.subUrl
              ? [
                  {
                    source: { kind: "url", url: data.subUrl, headers: {} },
                    lang: "en",
                    label: "English",
                    format: "vtt",
                    isDefault: true,
                  },
                ]
              : [],
          },
        ],
        subtitles: [],
      };
    } catch (err) {
      rethrowIfDomainBlocked(err);
      return { streams: [], subtitles: [] };
    }
  },
});
```

---

## Step 5 — Handling Streams, Headers, Proxy, and Subtitles

- **Adaptive HLS (`master.m3u8`):** Always return the master playlist URL rather than stripping down to a single variant so the player's quality selector and multi-audio tracks work properly.
- **Protected CDNs (`requires_proxy`):** Whenever a stream requires `Referer`, `Origin`, `Cookie`, or a custom `User-Agent`, include those headers in `headers` AND add `"requires_proxy"` to `flags`. Vessel routes the stream through its authenticated `127.0.0.1` loopback proxy and rewrites HLS segments/AES-128 keys automatically.
- **Unpacking Obfuscated Embeds:**
  ```ts
  import { unpack } from "vessel";
  const unpacked = unpack(obfuscatedScript); // Dean Edwards p,a,c,k,e,d
  ```

---

## Step 6 — Building Specialized Plugins

### A. External Subtitle Provider (`capabilities: ["subtitles"]`)

Subtitle plugins implement `searchSubtitles(query)` and `resolveSubtitle(id)` and can decompress `.zip`/`.gz` archives or decode CP1254/UTF-8 text natively via `vessel.archive`:

```ts
import { definePlugin, http, archive } from "vessel";

export default definePlugin({
  async searchSubtitles(query: {
    title: string;
    mediaType: "movie" | "series" | "live";
    season?: number;
    episode?: number;
    externalIds?: { imdb?: string; tmdb?: number };
    preferredLanguages?: string[];
  }) {
    const imdb = query.externalIds?.imdb;
    if (!imdb) return [];
    const res = await http.get(`https://subs.example.org/search?imdb=${encodeURIComponent(imdb)}`);
    const rows = res.json<Array<{ id: string; lang: string; name: string }>>();
    return rows.map((r) => ({
      id: r.id,
      lang: r.lang,
      label: r.name,
      format: "srt",
      sourceName: "MySubs",
    }));
  },

  async resolveSubtitle(subtitleId: string) {
    const res = await http.get(`https://subs.example.org/download/${encodeURIComponent(subtitleId)}.zip`);
    const entries = archive.unzipEntries(res.bytes());
    const srt = entries.find((e) => e.name.toLowerCase().endsWith(".srt"));
    if (!srt) throw new Error("No .srt file inside archive");
    return {
      format: "srt",
      source: {
        kind: "inline_content",
        content: srt.text("windows-1254"), // auto-detects UTF-8 / BOM / CP1254 when omitted
      },
    };
  },
});
```

### B. Live TV Plugin (`capabilities: ["live_tv"]`)

Set `"capabilities": ["live_tv"]` and `"contentTypes": ["live"]`. Return items with `type: "live"` in `getHomeFeed()` and return direct HLS (`kind: "hls"`) or MPEG-TS (`kind: "mpeg_ts"`) streams from `getStreams(streamId)`. Vessel automatically places Live TV plugins in the dedicated **Live TV** tab without cluttering the VOD home feed.

### C. Declarative Studio Widgets (`uiModules`)

Declare `uiModules` in `manifest.json` (with `surface: "home_widget" | "navbar_page" | "navbar_popover" | "details_widget" | "live_tv_widget"`) and export `renderModule(moduleId, context)` + `onModuleAction(moduleId, actionId, payload)`. See [Plugin API Reference](Plugin-API-Reference#6-declarative-ui-dsl-rendermodule--onmoduleaction) for the full list of 26 safe DSL nodes and action intents.

---

## Step 7 — Test Live in Dev Mode

1. Open **Vessel** (Desktop or Android).
2. Go to **Extensions → Inspect Source**.
3. Paste the absolute path to your plugin folder (e.g. `/Users/you/vessel-plugins/my-catalog`) and click **Install**.
4. Open the **Home**, **Search**, **Details**, and **Player** screens to test every hook.
5. Whenever you edit `index.ts`, click **Reload / Refresh** in Extensions—`oxc` recompiles immediately.
6. Use `console.log(...)` / `console.warn(...)` inside your plugin to inspect runtime output via Vessel's `PluginLog` stream.

---

## Step 8 — Package & Publish (`repo.json` + `.plugin.vessel`)

### Option A: Publish as a Git Repository (`repo.json`)

Place `repo.json` at your repository root. **Important:** `sourcePath` must be a full raw URL pointing directly to the plugin's `manifest.json` (or a `downloadUrl` pointing to a `.plugin.vessel` archive):

```json
{
  "schemaVersion": 1,
  "id": "dev.yourname.repo",
  "name": "My Vessel Repository",
  "description": "Community TypeScript plugins for Vessel",
  "author": "Your Name",
  "website": "https://github.com/yourname/my-vessel-repo",
  "iconUrl": "https://raw.githubusercontent.com/yourname/my-vessel-repo/main/icon.png",
  "plugins": [
    {
      "id": "my-catalog",
      "name": "My Catalog",
      "version": "1.0.0",
      "description": "Sample VOD and search plugin",
      "capabilities": ["vod", "search"],
      "contentTypes": ["movie", "series"],
      "languages": ["en"],
      "sourcePath": "https://raw.githubusercontent.com/yourname/my-vessel-repo/main/plugins/my-catalog/manifest.json"
    }
  ]
}
```

Users can then install your entire repository by pasting `gh:yourname/my-vessel-repo` into **Extensions → Inspect Source**.

### Option B: Standalone `.plugin.vessel` Archive

Zip the contents of your plugin folder so `manifest.json` sits at the root of the archive:

```bash
cd my-catalog
zip -r ../my-catalog.plugin.vessel manifest.json index.ts helpers.ts
```

Compute its SHA-256 checksum (`shasum -a 256 my-catalog.plugin.vessel`) and optionally attach `downloadUrl` + `sha256` to your `repo.json` entry.

---

## Step 9 — Common Pitfalls & Troubleshooting

| Symptom | Root Cause | Fix |
| :--- | :--- | :--- |
| `JSON.parse(undefined)` / empty catalog | Reading `res.body` instead of `res.text()` / `res.json()` | Always call `res.text()` or `res.json()` |
| Permission prompt never appears | `try { ... } catch {}` swallowed `[VesselDomainBlockedError]` | Call `rethrowIfDomainBlocked(err)` in every `catch` block |
| `oxc` syntax error on load | Used `enum`, `namespace`, or `constructor(private x: string)` | Replace with `as const` objects and explicit field declarations |
| Stream fails with 403 in player | CDN requires `Referer` / `Origin` header | Add `headers` AND `flags: ["requires_proxy"]` to the stream |
| Anime doesn't match AniList / AniSkip | Returned `type: "anime"` instead of `type: "series"` + `isAnime: true` | Keep `type` strictly `"movie" \| "series" \| "live"` and set `isAnime: true` |
| `unrecognized source format` in `repo.json` | Used relative `"plugins/foo"` in `sourcePath` | Use full raw HTTPS URL to `manifest.json` or a `.plugin.vessel` `downloadUrl` |
