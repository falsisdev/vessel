> 🌐 [English](Plugin-Development-Guide) · [Türkçe](Plugin-Development-Guide-tr) · [Español](Plugin-Development-Guide-es) · [Deutsch](Plugin-Development-Guide-de) · [Français](Plugin-Development-Guide-fr) · [Русский](Plugin-Development-Guide-ru) · **日本語** · [中文](Plugin-Development-Guide-zh) · [API Reference](Plugin-API-Reference) · [ホーム](Home-ja)

# ステップバイステップ プラグイン開発ガイド

**Vessel** プラグインは **TypeScript** (`.ts`) または **JavaScript** (`.js`) で記述され、組み込みの **oxc** 型ストリッパーと隔離された **QuickJS** サンドボックス上で動作します（Node.js やバンドラー不要）。

> 完全な型定義・列挙型・`vessel.d.ts` は **[Plugin API Reference](Plugin-API-Reference)** をご覧ください。

---

## ステップ 1 — ランタイム制約（QuickJS + `oxc`）
- **消去可能な TypeScript のみ使用:** `enum`、`namespace`、`constructor(private x: string)` は使用不可。`as const` と Union 型（`"movie" | "series" | "live"`）を使用してください。
- **許可されるインポート:** `import { definePlugin, http, html, crypto, storage, archive, unpack, evalWithEnv } from "vessel";` および拡張子付きの相対インポート（`./helpers.ts`）。
- **ドメインセキュリティ:** 通信先のホストはすべて `manifest.json` の `domains` に記載し、`allowAnyHttps: false` を維持してください。
- **`[VesselDomainBlockedError]` を握りつぶさない:** `catch` 内で必ず再スローしてください。

---

## ステップ 2 — `manifest.json` と `index.ts`

```json
{
  "schemaVersion": 1,
  "id": "my-catalog",
  "name": "My Catalog",
  "version": "1.0.0",
  "entry": "index.ts",
  "capabilities": ["vod", "search"],
  "contentTypes": ["anime", "series"],
  "languages": ["ja", "en"],
  "domains": ["example.org", "*.example.org"],
  "allowAnyHttps": false
}
```

```ts
import { definePlugin, http, html } from "vessel";

export default definePlugin({
  async getHomeFeed() {
    const res = await http.get("https://example.org/");
    const doc = html.parse(res.text()); // res.text() / res.json() / res.bytes() を使用
    return { sections: [], nextCursor: null };
  },
  async search(query: string, _filters: Record<string, string>, page = 1) {
    return { items: [], hasNextPage: false };
  },
  async getDetails(nativeId: string) {
    // アニメでも type は "series" または "movie" を指定し、isAnime: true を設定
    return { nativeId, type: "series" as const, isAnime: true, title: "Demo", episodes: [] };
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

## ステップ 3 — `vessel.*` API クイックリファレンス
- **`vessel.http`:** `get`, `post`, `request` → `{ status, url, headers, text(encoding?), json(), bytes() }`
- **`vessel.html`:** `parse(markup)` → `select`, `selectOne`, `text`, `attr`, `attrs`, `html`, `children`, `parent`
- **`vessel.crypto`:** `base64Encode/Decode/DecodeBytes`, `hexEncode/Decode`, `md5`, `sha1`, `sha256`, `hmacSha256`, `aesEncrypt/Decrypt`, `rc4`
- **`vessel.storage`:** `get`, `set`, `remove`, `getSetting`
- **`vessel.archive`:** `unzipEntries(bytes)`, `gunzip(bytes)`, `decodeText(bytes, encoding?)`
- **`vessel.unpack` & `vessel.evalWithEnv`:** `p,a,c,k,e,d` 解凍と隔離実行。
- **その他の機能:** `subtitles` (`searchSubtitles`, `resolveSubtitle`), `live_tv`, `debrid`, `uiModules` (`renderModule`, `onModuleAction`)。

---

## ステップ 4 — Dev Mode でのテストと公開
1. **拡張機能 → ソースを検査** にローカルフォルダのパスを貼り付けてインストールします。
2. `repo.json` の `sourcePath` には `manifest.json` への完全な HTTPS URL を指定するか、`.plugin.vessel`（`.zip`）としてパッケージ化します。
