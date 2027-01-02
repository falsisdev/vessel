> 🌐 **English** · [Türkçe](Plugin-API-Reference-tr) · [Step-by-Step Guide](Plugin-Development-Guide) · [SDK Overview](Plugin-Development-SDK) · [Wiki Home](Home)

# Complete Plugin API Reference

This page is the authoritative reference for the **Vessel Plugin Runtime (`vessel-plugin-rt`)**—covering every `manifest.json` field, domain enum, provider hook, `vessel.*` host bridge, compatibility shim, error code, and a ready-to-use `vessel.d.ts` declaration file.

---

## 1. Runtime & Sandbox Constraints

| Property | Value |
| :--- | :--- |
| Engine | Embedded **QuickJS** (`rquickjs`) + **oxc** TypeScript type-stripper |
| Heap Memory Limit | `32 MiB` per plugin sandbox (`DEFAULT_MEMORY_LIMIT_BYTES`) |
| Call Stack Limit | `512 KiB` (`DEFAULT_MAX_STACK_SIZE_BYTES`) |
| Execution Watchdog | `15s` default (`30s`+ extended window for `getStreams`) |
| Warm LRU Pool | `18` concurrent sandboxes (`5-minute` idle TTL; scaled down automatically on low-RAM Android TV) |
| HTTP Timeout | Default `15,000 ms`, max `30,000 ms`, max `10` redirect hops |
| Archive Limits | Max `64` ZIP entries, `4 MiB` per entry, `16 MiB` total uncompressed |
| Module Format | ES Modules (`import` / `export`) with relative `.ts`/`.js` imports inside package root (`..` blocked) |
| Forbidden TS Syntax | `enum`, `namespace`, parameter properties (`private x: string`), Node.js built-ins |

---

## 2. `manifest.json` Complete Reference

| Field | Type | Required | Description |
| :--- | :--- | :---: | :--- |
| `schemaVersion` | `1` | Yes | Manifest format version (must be `1`). |
| `id` | `string` | Yes | Unique lowercase identifier (`[a-z0-9._-]`). |
| `name` | `string` | Yes | Human-readable display name shown in UI and Continue Watching badges. |
| `version` | `string` | Yes | SemVer string (e.g. `"1.2.0"`). |
| `entry` | `string` | Yes | Entry module path relative to package root (e.g. `"index.ts"`). |
| `capabilities` | `PluginCapability[]` | Yes | Non-empty list of roles: `"vod"`, `"search"`, `"live_tv"`, `"subtitles"`, `"extractor"`, `"stream"`, `"debrid"`. |
| `author` | `string` | No | Maintainer or organization name. |
| `description` | `string` | No | Short summary shown in Extensions & Store. |
| `icon` | `string` | No | HTTPS URL to square plugin logo. |
| `minCoreVersion` | `string` | No | Minimum required Vessel core SemVer. |
| `contentTypes` | `ContentCategory[]` | No | `"movie"`, `"series"`, `"anime"`, `"live"`. Used for catalog filtering & routing. |
| `languages` | `string[]` | No | ISO 639-1 codes (`["en", "tr"]`) or `["all"]`. |
| `domains` | `string[]` | No | Allowed outbound hostnames. Wildcards like `"*.example.org"` match both `example.org` and `sub.example.org`. |
| `allowAnyHttps` | `boolean` | No | Default `false`. Keep `false` so domain security & user prompts remain active. |
| `isAdult` | `boolean` | No | Default `false`. Marks 18+ sources for Safe Mode filtering. |
| `files` | `string[]` | No | Additional relative `.ts`/`.js` files to download when installed from raw remote URLs. |
| `settingsSchema` | `PluginSettingField[]` | No | Declarative settings rendered automatically in Plugin Details → Settings. |
| `uiModules` | `PluginUiModuleDecl[]` | No | Declarative native widgets/pages rendered in Vessel Studio / Home / Live TV. |
| `configureUrl` | `string` | No | Optional external configuration URL (used by compatible Stremio/addon manifests). |
| `titlesIntegration` | `"auto" \| "merge" \| "standalone" \| "exclude"` | No | Controls how the plugin integrates with `Titles Container` in Search & auto cross-source stream aggregation (default `"auto"`). Users can override per plugin in Settings. |

### `settingsSchema` Field Schema

```ts
interface PluginSettingField {
  key: string;
  label: string;
  type: "text" | "secret" | "toggle" | "select";
  default?: string | boolean;
  required?: boolean;
  placeholder?: string;
  options?: Array<{ label: string; value: string }>; // for type === "select"
}
```

### `uiModules` Declaration Schema

```ts
interface PluginUiModuleDecl {
  id: string;
  title: string;
  description?: string;
  surface: "navbar_page" | "navbar_popover" | "home_widget" | "details_widget" | "live_tv_widget";
  icon?: string;
  defaultCols?: number;          // default 6 (1..12)
  minCols?: number;              // default 3
  maxCols?: number;              // default 12
  defaultHeight?: string;        // default "standard"
  refreshIntervalSecs?: number;
  permissions?: {
    resizable?: boolean;         // default true
    allowStyleOverride?: boolean;// default true
    removable?: boolean;         // default true
  };
}
```

---

## 3. Domain Enums & Data Models

| Enum | Allowed String Values |
| :--- | :--- |
| `PluginCapability` | `"vod"` · `"search"` · `"live_tv"` · `"subtitles"` · `"extractor"` · `"stream"` · `"debrid"` |
| `ContentCategory` | `"movie"` · `"series"` · `"anime"` · `"live"` |
| `MediaType` | `"movie"` · `"series"` · `"live"` *(never `"anime"`—use `isAnime: true`)* |
| `EpisodeTag` | `"sub"` · `"dub"` · `"raw"` |
| `StreamKind` | `"hls"` · `"dash"` · `"mpeg_ts"` · `"mp4"` · `"mkv"` · `"webm"` · `"auto"` · `"embed"` · `"torrent"` |
| `AudioType` | `"sub"` · `"dub"` · `"original"` |
| `StreamFlag` | `"subtitled"` · `"dubbed"` · `"multi_audio"` · `"hdr"` · `"direct"` · `"requires_proxy"` |
| `SubtitleFormat` | `"srt"` · `"ass"` · `"ssa"` · `"vtt"` |
| `SkipSegmentType` | `"intro"` · `"recap"` · `"credits"` · `"preview"` |

---

## 4. Provider Lifecycle Hooks (`index.ts`)

Export via `export default definePlugin({ ... })` (or named exports):

### VOD / Search / Live TV Hooks

| Method | Signature | Description |
| :--- | :--- | :--- |
| `getHomeFeed` | `(cursor?: string \| null) => Promise<HomeFeed>` | Returns home shelves (`sections[]`) and optional `nextCursor`. |
| `search` | `(query: string, filters: Record<string, string>, page: number) => Promise<SearchPage>` | Searches titles. `page` starts at `1`. |
| `getDetails` | `(nativeId: string) => Promise<MediaDetail>` | Returns full metadata, `externalIds`, and `episodes[]` (or lazy `seasons[]`). |
| `getSeasonEpisodes` | `(nativeId: string, seasonId: string) => Promise<Episode[]>` | Called lazily when user expands a season declared in `getDetails().seasons`. |
| `getStreams` | `(streamId: string) => Promise<StreamResult>` | Resolves playable streams, headers, flags, inline subtitles, and skip segments. |

### Subtitle Provider Hooks (`capabilities: ["subtitles"]`)

| Method | Signature | Description |
| :--- | :--- | :--- |
| `searchSubtitles` | `(query: SubtitleQuery) => Promise<SubtitleCandidate[]>` | Searches external subtitle databases by title, year, season/episode, and `externalIds`. |
| `resolveSubtitle` | `(subtitleId: string) => Promise<ResolvedSubtitle>` | Downloads, extracts, and returns `{ format, source: { kind: "url" \| "inline_content", ... } }`. |

### Community Debrid Provider Hooks (`capabilities: ["debrid"]`)

| Method | Signature | Description |
| :--- | :--- | :--- |
| `accountStatus` | `() => Promise<DebridAccountStatus>` | Returns account validity, username, and premium expiry. |
| `checkCached` | `(hashes: string[]) => Promise<Record<string, boolean>>` | Checks instant-cache availability for torrent info-hashes. |
| `resolveMagnet` | `(magnet: string, fileIndex?: number \| null) => Promise<ResolvedHttpLink>` | Resolves a magnet/torrent to a direct HTTPS stream URL. |
| `listCloud` | `() => Promise<DebridCloudItem[]>` | Lists cached/cloud torrent entries. |
| `deleteCloud` | `(torrentId: string) => Promise<void>` | Deletes a cloud entry. |
| `unrestrictLink` | `(link: string) => Promise<ResolvedHttpLink>` | Unrestricts a hoster link to a direct stream URL. |

### Declarative UI DSL Hooks (`uiModules`)

| Method | Signature | Description |
| :--- | :--- | :--- |
| `renderModule` | `(moduleId: string, context: Record<string, unknown>) => Promise<UiDocument>` | Returns a declarative UI tree (`schemaVersion: 1`, `root`). |
| `onModuleAction` | `(moduleId: string, actionId: string, payload: unknown) => Promise<UiDocument>` | Handles interactive control events and returns an updated `UiDocument`. |

---

## 5. Host SDK Modules (`import { ... } from "vessel"`)

All bridges are available both via `import { http, html, crypto, storage, archive, unpack, evalWithEnv, definePlugin } from "vessel"` and on `globalThis.vessel`.

### 5.1 `vessel.http`

Asynchronous, SSRF-protected HTTP client backed by Tokio + `reqwest` (`rustls`).

- `http.get(url: string, opts?: HttpOptions): Promise<HttpResponse>`
- `http.post(url: string, body?: unknown, opts?: HttpOptions): Promise<HttpResponse>`
- `http.request(opts: HttpRequestOptions): Promise<HttpResponse>`

```ts
interface HttpOptions {
  headers?: Record<string, string>;
  timeoutMs?: number;        // default 15000, max 30000
  followRedirects?: boolean; // default true (max 10 hops; every hop checked by DomainPolicy + SSRF)
  webview?: boolean;         // default false; load rendered HTML via isolated system WebView (max 15s, global quota 1)
}

interface HttpResponse {
  status: number;
  url: string;                          // final URL after redirects
  headers: Record<string, string>;      // lowercased header names
  text(encoding?: string): string;      // UTF-8 / Content-Type charset / explicit label / CP1254 fallback
  json<T = unknown>(): T;               // parses UTF-8 JSON body
  bytes(): Uint8Array;                  // raw response bytes (for ZIP/GZIP/binary)
}
```

> **Automatic Cloudflare Handling:** Plugins do **not** need to set `webview: true` for standard Cloudflare challenges. When `reqwest` hits a `403/503` Cloudflare challenge, Vessel automatically attempts a silent single-flight WebView check, persists `Cookie` + `User-Agent` in SQLite (shared with `vessel-proxy`), falls back to the WebView body on strict TLS mismatch (`GET`), or throws `[VesselChallengeRequiredError]` so the UI shows a non-intrusive **Verify in Browser** button.

### 5.2 `vessel.html`

Native Rust HTML5 parser (`scraper`).

- `html.parse(markup: string): HtmlDocument`
- **`HtmlDocument`:** `select(css): HtmlElement[]`, `selectOne(css): HtmlElement | null`, `html(): string`
- **`HtmlElement`:** `tagName()`, `text()`, `ownText()`, `html()`, `outerHtml()`, `attr(name)`, `attrs()`, `hasClass(name)`, `matches(css)`, `select(css)`, `selectOne(css)`, `children()`, `parent()`, `next()`, `prev()`

### 5.3 `vessel.crypto`

Native Rust cryptographic and encoding primitives:

- `base64Encode(input: string | Uint8Array): string`
- `base64Decode(b64: string): string`
- `base64DecodeBytes(b64: string): Uint8Array`
- `hexEncode(input: string | Uint8Array): string`
- `hexDecode(hex: string): Uint8Array`
- `md5(input: string): string`
- `sha1(input: string): string`
- `sha256(input: string): string`
- `hmacSha256(key: string, message: string): string`
- `aesEncrypt(plain: string, key: string, iv?: string, mode?: "cbc" | "ctr" | "ecb" | "gcm"): string`
- `aesDecrypt(cipher: string, key: string, iv?: string, mode?: "cbc" | "ctr" | "ecb" | "gcm"): string`
- `rc4(data: string | Uint8Array, key: string): Uint8Array`

### 5.4 `vessel.storage`

Isolated per-plugin persistent SQLite KV store + read-only access to user-configured `settingsSchema` values:

- `storage.get<T = unknown>(key: string): Promise<T | null>`
- `storage.set(key: string, value: unknown): Promise<void>`
- `storage.remove(key: string): Promise<void>`
- `storage.getSetting<T = string | boolean>(key: string): Promise<T | null>`

### 5.5 `vessel.archive`

Native Rust archive extraction & character-set decoding (ideal for subtitle packages):

- `archive.unzipEntries(bytes: Uint8Array | string): ArchiveEntry[]`
  - Each `ArchiveEntry` has `{ name: string, bytes: Uint8Array, text(encoding?: string): string }`.
  - Enforces zip-bomb limits: max `64` entries, `4 MiB` per entry, `16 MiB` total.
- `archive.gunzip(bytes: Uint8Array | string): Uint8Array`
- `archive.decodeText(bytes: Uint8Array | string, encoding?: string): string`
  - Decoding order: explicit label (e.g. `"windows-1254"`, `"iso-8859-9"`) → BOM sniff → strict UTF-8 → Windows-1254 fallback.

### 5.6 `vessel.unpack` & `vessel.evalWithEnv`

- `unpack(packedJs: string): string` — Unpacks Dean Edwards `eval(function(p,a,c,k,e,d){...})` scripts in Rust.
- `evalWithEnv(script: string, env?: { url?: string; userAgent?: string; cookies?: string }): Promise<unknown>` — Evaluates isolated embed scripts inside an ephemeral sandbox.

### 5.7 Web Polyfills & CommonJS Compatibility Shims

Automatically available in every sandbox without extra bundling:
- **Web Globals:** `fetch()`, `Headers`, `URL`, `URLSearchParams`, `TextEncoder`, `TextDecoder`, `atob`, `btoa`, `setTimeout`, `clearTimeout`, `queueMicrotask`, `AbortController`, `AbortSignal`, `console.{log, info, warn, error, debug}`
- **CommonJS `require(...)`:** `"cheerio"`, `"cheerio-without-node-native"`, `"react-native-cheerio"`, `"crypto-js"` (also `globalThis.CryptoJS`), `"axios"`, `"path"`, and sandbox-safe stub `"fs"`.

---

## 6. Declarative UI DSL (`renderModule` & `onModuleAction`)

- **Limits:** `MAX_DSL_DEPTH = 16`, `MAX_DSL_NODES = 500`. Raw HTML/JS/CSS injection is forbidden.
- **Node Types (`type`):**
  - **Layout:** `row`, `column`, `grid`, `card`, `tabs`, `accordion`, `split_pane`, `scroll_row`, `spacer`
  - **Media & Schedule:** `media_card_row`, `hero_banner`, `episode_row`, `live_channel_chip`, `timeline`, `calendar_grid`, `countdown`
  - **Data & Status:** `stat_tile`, `progress_bar`, `sparkline`, `key_value_table`, `badge`, `live_dot`, `markdown_text`, `poster_thumb`
  - **Controls:** `button`, `button_group`, `search_box`, `filter_chips`, `select`, `toggle`, `slider`
- **Action Intents (`action.kind`):** `open_details`, `play_stream`, `open_search`, `navigate_module`, `run_plugin_action`, `refresh_module`, `show_toast`

---

## 7. Systematic Error Taxonomy

All host errors follow `[Vessel<Variant>Error]: <message>`:

| Error Tag | Meaning |
| :--- | :--- |
| `[VesselDomainBlockedError]` | Host is not in `manifest.json` `domains` and not yet approved by the user. **Always rethrow** so Vessel shows the permission dialog. |
| `[VesselChallengeRequiredError]` | Source hit an interactive Cloudflare/bot challenge (Turnstile/CAPTCHA). **Always rethrow** so Vessel shows the **Verify in Browser** banner. |
| `[VesselNetworkError]` | DNS failure, TLS error, connection reset, or redirect limit exceeded. |
| `[VesselTimeoutError]` | Request or QuickJS call exceeded the timeout watchdog. |
| `[VesselInvalidInputError]` | Invalid URL, HTTP method, malformed manifest, or schema mismatch. |
| `[VesselStorageError]` | SQLite KV or settings persistence failure. |

---

## 8. Copy-Paste `vessel.d.ts` (for IDE Autocomplete)

Save this as `vessel.d.ts` in your plugin workspace (never imported at runtime—only used by TypeScript/VS Code):

```ts
declare module "vessel" {
  export type MediaType = "movie" | "series" | "live";
  export type EpisodeTag = "sub" | "dub" | "raw";
  export type StreamKind = "hls" | "dash" | "mpeg_ts" | "mp4" | "mkv" | "webm" | "auto" | "embed" | "torrent";
  export type AudioType = "sub" | "dub" | "original";
  export type StreamFlag = "subtitled" | "dubbed" | "multi_audio" | "hdr" | "direct" | "requires_proxy";
  export type SubtitleFormat = "srt" | "ass" | "ssa" | "vtt";
  export type SkipSegmentType = "intro" | "recap" | "credits" | "preview";

  export interface ExternalIds {
    tmdb?: number;
    imdb?: string;
    tvdb?: number;
    anilist?: number;
    mal?: number;
    kitsu?: number;
    simkl?: number;
  }

  export interface MediaSummary {
    nativeId: string;
    type: MediaType;
    isAnime?: boolean;
    title: string;
    year?: number;
    poster?: string;
    backdrop?: string;
    rating?: number;
    subtitle?: string;
  }

  export interface HomeSection {
    id: string;
    title: string;
    layout?: "poster" | "landscape" | "carousel" | "hero";
    items: MediaSummary[];
  }

  export interface HomeFeed {
    sections: HomeSection[];
    nextCursor?: string | null;
  }

  export interface SearchPage {
    items: MediaSummary[];
    hasNextPage?: boolean;
    hasMore?: boolean;
  }

  export interface Episode {
    streamId: string;
    season: number;
    episode: number;
    absoluteEpisode?: number;
    title?: string;
    overview?: string;
    thumbnail?: string;
    airDate?: string;
    tags?: EpisodeTag[];
  }

  export interface SeasonSummary {
    id: string;
    season: number;
    title?: string;
    episodeCount?: number;
  }

  export interface MediaDetail {
    nativeId: string;
    type: MediaType;
    isAnime?: boolean;
    title: string;
    originalTitle?: string;
    year?: number;
    synopsis?: string;
    poster?: string;
    backdrop?: string;
    trailerUrl?: string;
    genres?: string[];
    rating?: number;
    status?: string;
    externalIds?: ExternalIds;
    seasons?: SeasonSummary[];
    episodes: Episode[];
    relations?: MediaSummary[];
  }

  export type SubtitleSource =
    | { kind: "url"; url: string; headers?: Record<string, string> }
    | { kind: "inline_content"; content: string };

  export interface SubtitleTrack {
    id?: string;
    source: SubtitleSource;
    lang: string;
    label: string;
    format: SubtitleFormat;
    isDefault?: boolean;
  }

  export interface SkipSegment {
    type: SkipSegmentType;
    startMs: number;
    endMs?: number;
  }

  export interface StreamCandidate {
    url: string;
    kind?: StreamKind;
    quality?: string;
    label?: string;
    language?: string;
    audioType?: AudioType;
    priority?: number;
    isDefault?: boolean;
    flags?: StreamFlag[];
    headers?: Record<string, string>;
    needsExtractor?: boolean;
    subtitles?: SubtitleTrack[];
    skipSegments?: SkipSegment[];
  }

  export interface StreamResult {
    streams: StreamCandidate[];
    subtitles?: SubtitleTrack[];
  }

  export interface HttpOptions {
    headers?: Record<string, string>;
    timeoutMs?: number;
    followRedirects?: boolean;
    webview?: boolean;
  }

  export interface HttpResponse {
    status: number;
    url: string;
    headers: Record<string, string>;
    text(encoding?: string): string;
    json<T = unknown>(): T;
    bytes(): Uint8Array;
  }

  export interface HtmlElement {
    tagName(): string;
    text(): string;
    ownText(): string;
    html(): string;
    outerHtml(): string;
    attr(name: string): string | null;
    attrs(): Record<string, string>;
    hasClass(name: string): boolean;
    matches(css: string): boolean;
    select(css: string): HtmlElement[];
    selectOne(css: string): HtmlElement | null;
    children(): HtmlElement[];
    parent(): HtmlElement | null;
    next(): HtmlElement | null;
    prev(): HtmlElement | null;
  }

  export interface HtmlDocument {
    select(css: string): HtmlElement[];
    selectOne(css: string): HtmlElement | null;
    html(): string;
  }

  export interface ArchiveEntry {
    name: string;
    bytes: Uint8Array;
    text(encoding?: string): string;
  }

  export function definePlugin<T extends Record<string, unknown>>(plugin: T): T;

  export const http: {
    get(url: string, opts?: HttpOptions): Promise<HttpResponse>;
    post(url: string, body?: unknown, opts?: HttpOptions): Promise<HttpResponse>;
    request(opts: HttpOptions & { method?: string; url: string; body?: unknown }): Promise<HttpResponse>;
  };

  export const html: {
    parse(markup: string): HtmlDocument;
  };

  export const crypto: {
    base64Encode(input: string | Uint8Array): string;
    base64Decode(b64: string): string;
    base64DecodeBytes(b64: string): Uint8Array;
    hexEncode(input: string | Uint8Array): string;
    hexDecode(hex: string): Uint8Array;
    md5(input: string): string;
    sha1(input: string): string;
    sha256(input: string): string;
    hmacSha256(key: string, message: string): string;
    aesEncrypt(plain: string, key: string, iv?: string, mode?: "cbc" | "ctr" | "ecb" | "gcm"): string;
    aesDecrypt(cipher: string, key: string, iv?: string, mode?: "cbc" | "ctr" | "ecb" | "gcm"): string;
    rc4(data: string | Uint8Array, key: string): Uint8Array;
  };

  export const storage: {
    get<T = unknown>(key: string): Promise<T | null>;
    set(key: string, value: unknown): Promise<void>;
    remove(key: string): Promise<void>;
    getSetting<T = string | boolean>(key: string): Promise<T | null>;
  };

  export const archive: {
    unzipEntries(bytes: Uint8Array | string): ArchiveEntry[];
    gunzip(bytes: Uint8Array | string): Uint8Array;
    decodeText(bytes: Uint8Array | string, encoding?: string): string;
  };

  export function unpack(packedJs: string): string;
  export function evalWithEnv(
    script: string,
    env?: { url?: string; userAgent?: string; cookies?: string },
  ): Promise<unknown>;
}
```
