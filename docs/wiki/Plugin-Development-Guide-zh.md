> 🌐 [English](Plugin-Development-Guide) · [Türkçe](Plugin-Development-Guide-tr) · [Español](Plugin-Development-Guide-es) · [Deutsch](Plugin-Development-Guide-de) · [Français](Plugin-Development-Guide-fr) · [Русский](Plugin-Development-Guide-ru) · [日本語](Plugin-Development-Guide-ja) · **中文** · [API Reference](Plugin-API-Reference) · [首页](Home-zh)

# 插件开发分步指南

**Vessel** 插件使用 **TypeScript** (`.ts`) 或 **JavaScript** (`.js`) 编写，运行在隔离的 **QuickJS** 沙箱中，并通过内置 **oxc** 实时剥离类型 — 本地开发无需 Node.js 或打包工具。

> 完整接口签名、枚举与 `vessel.d.ts` 定义请参阅 **[Plugin API Reference](Plugin-API-Reference)**。

---

## 第 1 步 — 运行时规则（QuickJS + `oxc`）
- **仅使用可擦除 TypeScript 语法：** 禁止 `enum`、`namespace` 与构造函数参数属性（`private x: string`）。请使用 `as const` 与联合类型（`"movie" | "series" | "live"`）。
- **允许的导入：** `import { definePlugin, http, html, crypto, storage, archive, unpack, evalWithEnv } from "vessel";` 以及带扩展名的相对路径导入（`./helpers.ts`）。禁止 Node.js 内置模块。
- **域名安全策略：** 所有出站域名必须在 `manifest.json` 的 `domains` 中声明，并保持 `allowAnyHttps: false`。
- **禁止吞掉 `[VesselDomainBlockedError]`：** 在 `catch` 中务必重新抛出该错误，以便弹出用户授权提示。

---

## 第 2 步 — 编写 `manifest.json` 与 `index.ts`

```json
{
  "schemaVersion": 1,
  "id": "my-catalog",
  "name": "My Catalog",
  "version": "1.0.0",
  "entry": "index.ts",
  "capabilities": ["vod", "search"],
  "contentTypes": ["movie", "series"],
  "languages": ["zh", "en"],
  "domains": ["example.org", "*.example.org"],
  "allowAnyHttps": false
}
```

```ts
import { definePlugin, http, html } from "vessel";

export default definePlugin({
  async getHomeFeed() {
    const res = await http.get("https://example.org/");
    const doc = html.parse(res.text()); // 请调用 res.text() / res.json() / res.bytes()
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

## 第 3 步 — `vessel.*` API 速查
- **`vessel.http`:** `get`, `post`, `request` → `{ status, url, headers, text(encoding?), json(), bytes() }`
- **`vessel.html`:** `parse(markup)` → `select`, `selectOne`, `text`, `attr`, `attrs`, `html`, `children`, `parent`
- **`vessel.crypto`:** `base64Encode/Decode/DecodeBytes`, `hexEncode/Decode`, `md5`, `sha1`, `sha256`, `hmacSha256`, `aesEncrypt/Decrypt`, `rc4`
- **`vessel.storage`:** `get`, `set`, `remove`, `getSetting`
- **`vessel.archive`:** `unzipEntries(bytes)`, `gunzip(bytes)`, `decodeText(bytes, encoding?)`
- **`vessel.unpack` & `vessel.evalWithEnv`:** `p,a,c,k,e,d` 解包与隔离执行。
- **扩展能力：** `subtitles` (`searchSubtitles`, `resolveSubtitle`)、`live_tv`、`debrid`、`uiModules` (`renderModule`, `onModuleAction`)。

---

## 第 4 步 — Dev Mode 本地测试与发布
1. 打开 **扩展 → 检查来源**，粘贴本地插件目录路径即可安装并实时重载。
2. 在 `repo.json` 中将 `sourcePath` 设为指向 `manifest.json` 的完整 HTTPS URL，或将目录打包为 `.plugin.vessel`（`.zip`）。
