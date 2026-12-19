import type { DocPage } from './types';

export const DEVELOPER_DOCS: DocPage[] = [
  {
    slug: 'extensions-and-shortcodes',
    section: 'developers',
    title: 'Extensions, Shortcodes & Stremio v3',
    shortTitle: 'Extensions & Shortcodes',
    summary:
      'Every supported source format, how the live Shortcode Store works, Trust Badges, and Vessel’s DNS-resolved SSRF & Domain Permission system.',
    readTime: '5 min read',
    markdown: `
Vessel executes community plugins inside isolated **QuickJS** sandboxes (\`vessel-plugin-rt\`) and supports native Vessel repositories, Stremio v3 addons, and open-source Nuvio scrapers.

## Supported Install Formats

Paste any of the following into **Extensions → Add Source** (or click **Install in Vessel** on the [Addons Store](/addons)):

| Format | Example | Behavior |
| :--- | :--- | :--- |
| **Shortcode** | \`anthology\`, \`beacon\`, \`torrentio\` | Resolved live from the official Shortcode Registry with zero-network fallback |
| **Deep Link** | \`vessel://install?src=anthology\` | Opens Vessel and pre-fills the source installer |
| **GitHub Shorthand** | \`gh:owner/repo\` or \`gh:owner/repo@v2/subpath\` | Resolves \`repo.json\` or \`manifest.json\` on \`main\`/\`master\` or a specific tag |
| **GitLab Shorthand** | \`gl:group/project[@ref][/subpath]\` | Resolves GitLab repositories cleanly |
| **Direct HTTPS URL** | \`https://example.org/repo.json\` | Loads repository indexes, single \`manifest.json\`, or \`.plugin.vessel\` archives |
| **Stremio v3 Addon** | \`https://v3-cinemeta.strem.io/manifest.json\` | Automatically wraps \`catalog\`, \`meta\`, \`stream\`, and \`subtitles\` resources |
| **Nuvio Providers** | \`https://.../providers.json\` | Wraps compatible open-source JS/TS Nuvio scraper bundles |
| **Local Dev Mode** | \`/path/to/my-plugin\` | Loads \`manifest.json\` and relative \`.ts\`/\`.js\` modules directly from disk |

> **Open-Source Policy:** Obfuscated/packed closed-source bundles and compiled Android DEX (\`CloudStream .cs3\`) binaries are rejected by \`vessel-plugin-rt\`.

## Domain Policy & SSRF Protection

Every HTTP request made by a plugin passes through Vessel's \`DomainPolicy\`:

1. **SSRF Hard Block (Zero Override):** Private, loopback, and link-local IP ranges (\`127.0.0.0/8\`, \`10.0.0.0/8\`, \`172.16.0.0/12\`, \`192.168.0.0/16\`, \`169.254.0.0/16\`, \`::1\`, \`fc00::/7\`) are blocked **after DNS resolution** and on every redirect hop.
2. **Manifest Allowlist:** Hosts declared in \`manifest.json\` (\`"domains"\`) are allowed automatically.
3. **Interactive Permission Prompt:** If a plugin contacts an undeclared host, Vessel pauses execution and asks you to **Allow Once**, **Always Allow**, or **Reject** (\`[VesselDomainBlockedError]\`).
4. **Hybrid WebView & Cloudflare Verification:** When a source or Stremio v3 addon hits a Cloudflare challenge, Vessel runs a single-flight hidden system WebView (global quota \`1\`, IPC/popups/downloads blocked) and persists \`Cookie\` + \`User-Agent\` in SQLite (shared with \`vessel-proxy\`). Interactive Turnstile/CAPTCHA gates never auto-open popups — Vessel surfaces \`[VesselChallengeRequiredError]\` with a user-triggered **Verify in Browser** button on Desktop & Android Phone/Tablet (and a clear notice on Android TV).

You can inspect or revoke permissions anytime under **Extensions → Allowed Domains**.

## Trust Badges & Submitting Your Source

Trust badges (**Official** vs **Community**) are never read from \`manifest.json\` — they are assigned exclusively by Vessel's \`SourceResolver\`.

Want to list your repository in the web directory or request a Shortcode? Test it with the [Live Manifest Validator](/validator) and submit it via the [Submission Form](/submit).
`,
  },
  {
    slug: 'plugin-sdk',
    section: 'developers',
    title: 'Plugin Development & SDK Reference',
    shortTitle: 'Plugin SDK',
    summary:
      'Write TypeScript/JavaScript plugins for Vessel using oxc + QuickJS, manifest.json, repo.json, built-in vessel.* APIs, and settingsSchema.',
    readTime: '7 min read',
    markdown: `
Vessel plugins are written in **TypeScript (\`.ts\`)** or **JavaScript (\`.js\` / \`.mjs\`)**. Vessel strips TypeScript types natively with **\`oxc\`**, caches compiled bytecode in SQLite, and executes modules inside **QuickJS** — no Node.js runtime or bundler is required for local development.

## Minimal Plugin Structure

\`\`\`text
my-plugin/
├── manifest.json
├── index.ts
└── shared/
    └── helper.ts   # Optional relative ES6 module (".." escapes are blocked)
\`\`\`

## \`manifest.json\` Schema (\`schemaVersion: 1\`)

\`\`\`json
{
  "schemaVersion": 1,
  "id": "my-provider",
  "name": "My Provider",
  "version": "1.0.0",
  "author": "YourHandle",
  "description": "Catalog and stream resolver for My Provider.",
  "entry": "index.ts",
  "icon": "https://example.org/icon.png",
  "minCoreVersion": "0.7.0",
  "capabilities": ["vod", "search", "subtitles"],
  "contentTypes": ["movie", "series"],
  "languages": ["en"],
  "domains": ["example.org", "cdn.example.org"],
  "allowAnyHttps": false,
  "settingsSchema": [
    {
      "key": "mirrorUrl",
      "label": "Mirror Base URL",
      "type": "text",
      "default": "https://example.org"
    },
    {
      "key": "apiToken",
      "label": "API Token",
      "type": "secret"
    }
  ]
}
\`\`\`

- **Allowed \`capabilities\`:** \`vod\`, \`search\`, \`live_tv\`, \`subtitles\`, \`extractor\`, \`stream\`, \`debrid\`
- **Allowed \`contentTypes\`:** \`movie\`, \`series\`, \`anime\`, \`live\`
- **Allowed \`settingsSchema[].type\`:** \`text\`, \`secret\`, \`toggle\`, \`select\`

## Writing \`index.ts\` with \`definePlugin\`

\`\`\`ts
import { definePlugin, http, html, storage } from "vessel";

export default definePlugin({
  async getHomeFeed() {
    const base = (await storage.getSetting("mirrorUrl")) || "https://example.org";
    const res = await http.get(base);
    const doc = html.parse(res.text());
    return {
      sections: [
        {
          id: "featured",
          title: "Featured",
          items: doc.select(".card").map((el) => ({
            id: el.attr("data-id") || "",
            title: el.selectFirst("h3")?.text().trim() || "Untitled",
            type: "movie",
            posterUrl: el.selectFirst("img")?.attr("src") || undefined,
          })),
        },
      ],
    };
  },

  async search(query) {
    return [];
  },

  async getDetails(id) {
    return { id, title: "Example", type: "movie" };
  },

  async getStreams(id) {
    return [
      {
        label: "1080p HLS",
        url: "https://cdn.example.org/master.m3u8",
        headers: { Referer: "https://example.org/" },
        flags: ["requires_proxy"],
      },
    ];
  },
});
\`\`\`

## Built-in \`vessel.*\` SDK Modules

| Module | Purpose |
| :--- | :--- |
| \`vessel.http\` | SSRF-guarded HTTP client (\`get\`, \`post\`, \`request\`) honoring \`domains\` allowlist, automatic Cloudflare session resolution, and optional \`{ webview: true }\` JS-rendered fetches |
| \`vessel.html.parse\` | Fast Rust \`scraper\` CSS selector engine (\`select\`, \`selectFirst\`, \`attr\`, \`text\`) |
| \`vessel.crypto\` | AES-CBC/GCM/CTR/ECB, HMAC-SHA256, MD5/SHA1/SHA256, RC4, Hex & Base64 |
| \`vessel.archive\` | \`unzipEntries\`, \`gunzip\`, and \`decodeText\` (UTF-8, \`windows-1254\`, \`iso-8859-9\`) |
| \`vessel.storage\` | Per-plugin isolated KV store and \`getSetting(key)\` for \`settingsSchema\` values |
| \`vessel.unpack\` | Dean Edwards P.A.C.K.E.R unpacker for embedded video host scripts |
| \`vessel.evalWithEnv\` | Sandboxed expression evaluator for host extractors |

## Strict TypeScript Constraints (\`oxc\` + QuickJS)

Because \`oxc\` performs zero-bundle type stripping:

- **Forbidden:** \`enum\`, \`namespace\`, constructor parameter properties (\`private x: string\`), CommonJS (\`require\`), Node built-ins (\`node:fs\`), and direct \`.json\` imports.
- **Required:** Use \`import type { ... }\` for type-only imports and explicit \`.ts\` extensions on relative imports (\`./shared/helper.ts\`).
- **Never swallow \`[VesselDomainBlockedError]\` or \`[VesselChallengeRequiredError]\`:** Always rethrow both so Vessel can prompt the user for domain permission or browser verification.

## Publishing a Repository (\`repo.json\`)

\`\`\`json
{
  "schemaVersion": 1,
  "id": "dev.example.repo",
  "name": "Example Vessel Repo",
  "description": "Curated TypeScript plugins for Vessel.",
  "author": "YourHandle",
  "plugins": [
    {
      "id": "my-provider",
      "name": "My Provider",
      "version": "1.0.0",
      "sourcePath": "https://raw.githubusercontent.com/owner/repo/main/plugins/my-provider/manifest.json",
      "contentTypes": ["movie", "series"],
      "languages": ["en"]
    }
  ]
}
\`\`\`

Validate your \`repo.json\` live with the [Manifest Validator](/validator) and submit it on [/submit](/submit).
`,
  },
  {
    slug: 'architecture',
    section: 'developers',
    title: 'Engine Architecture & Workspace Crates',
    shortTitle: 'Architecture',
    summary:
      'Inside Vessel’s 14-crate Rust workspace, UniFFI mobile bindings, RAM-aware QuickJS plugin pooling, and authenticated loopback proxy.',
    readTime: '5 min read',
    markdown: `
Vessel separates core media engineering from platform UI shells by consolidating all logic inside a modular Rust Cargo workspace.

## Workspace Crates

| Crate | Responsibility |
| :--- | :--- |
| \`vessel-domain\` | Core models, \`VesselError\`, port traits, \`SkipSegment\`, \`ThemeSpec\`, and \`UiPreferences\` |
| \`vessel-storage\` | SQLite (\`WAL\` + \`FTS5\`) single-writer actor, watch progress, snapshots, backups, secrets |
| \`vessel-auth\` | Unified OAuth (loopback PKCE / deep-link / TV Device Code) & OS Keyring \`SecretStore\` |
| \`vessel-proxy\` | Local \`127.0.0.1:0\` HTTP/HLS, P2P Range & offline file proxy with \`HMAC-SHA256\` signing |
| \`vessel-plugin-rt\` | QuickJS + \`oxc\` TS runtime, SDK bridges, Stremio v3 & Nuvio shims, Gist \`SourceResolver\` |
| \`vessel-debrid\` | Real-Debrid, TorBox, AllDebrid, Premiumize & community Debrid orchestration |
| \`vessel-torrent\` | Embedded \`librqbit\` P2P BitTorrent sequential streaming & ephemeral cache cleanup |
| \`vessel-metadata\` | AniList / TMDB / Cinemeta / Jikan / Kitsu / AniZip + multi-source skip segments |
| \`vessel-trackers\` | Bidirectional scrobbling & sync queue (Trakt, Simkl, AniList, MAL, Kitsu) |
| \`vessel-iptv\` | Xtream Codes, M3U+, XMLTV EPG parsing, and SQLite FTS5 channel search |
| \`vessel-downloader\` | Concurrent HTTP Range & parallel AES-128 HLS/P2P offline downloader |
| \`vessel-player-mpv\` | Native external \`mpv\` JSON IPC controller |
| \`vessel-engine\` | Pure-Rust \`VesselEngine\` facade orchestrating all subsystems |
| \`vessel-ffi\` | \`UniFFI\` bridge powering Android Kotlin native bindings |

## RAM-Aware Sandbox Pool

\`vessel-plugin-rt\` tunes QuickJS sandbox budgets dynamically based on device class:

| Environment | Heap Limit / Plugin | Warm Slots | Idle TTL |
| :--- | :--- | :--- | :--- |
| **Desktop** (macOS / Windows / Linux) | \`28 MiB\` | \`6\` warm sandboxes | \`2 minutes\` |
| **Android TV & Low-RAM Devices** | \`12 MiB\` | \`1\` warm sandbox | \`30 seconds\` |

## Error Contract

Every error surfaced by Rust crates uses a structured prefix so UI shells and plugins can handle failures deterministically:

\`[Vessel<Variant>Error]: <message>\` — for example \`[VesselNetworkError]\`, \`[VesselTimeoutError]\`, \`[VesselStorageError]\`, \`[VesselDomainBlockedError]\`, and \`[VesselChallengeRequiredError]\`.
`,
  },
];
