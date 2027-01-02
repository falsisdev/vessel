> 🌐 [English](Plugin-API-Reference) · **Türkçe** · [Adım Adım Kılavuz](Plugin-Development-Guide-tr) · [Eklentiler & SDK](Extensions-and-SDK-tr) · [Türkçe Ana Sayfa](Home-tr)

# Tam Eklenti API Referansı

Bu sayfa **Vessel Eklenti Çalışma Zamanı (`vessel-plugin-rt`)** için eksiksiz teknik referanstır: tüm `manifest.json` alanları, domain enum'ları, sağlayıcı metotları, `vessel.*` köprü API'leri, uyumluluk katmanı, hata kodları ve kopyala-yapıştır `vessel.d.ts` dosyasını içerir.

---

## 1. Sandbox ve Çalışma Zamanı Sınırları

| Özellik | Değer |
| :--- | :--- |
| Motor | Gömülü **QuickJS** (`rquickjs`) + **oxc** TypeScript soyucu |
| Bellek (Heap) Sınırı | Eklenti başına `32 MiB` (`DEFAULT_MEMORY_LIMIT_BYTES`) |
| Çağrı Yığını (Stack) | `512 KiB` (`DEFAULT_MAX_STACK_SIZE_BYTES`) |
| Zaman Aşımı (Watchdog) | Varsayılan `15 sn` (`getStreams` için `30 sn`+ genişletilmiş süre) |
| Sıcak LRU Havuzu | `18` eşzamanlı sandbox (`5 dk` boşta kalma TTL; düşük RAM Android TV'de otomatik daraltılır) |
| HTTP Sınırları | Varsayılan `15.000 ms`, azami `30.000 ms`, en fazla `10` yönlendirme (her adımda DomainPolicy + SSRF kontrolü) |
| Arşiv Sınırları | En fazla `64` ZIP dosyası, dosya başı `4 MiB`, toplam `16 MiB` açılmış boyut |
| Modül Biçimi | ES Modülleri (`import` / `export`), paket içi göreceli `.ts`/`.js` (`..` yasak) |
| Yasak TS Sözdizimi | `enum`, `namespace`, constructor parametre özellikleri (`private x: string`), Node.js modülleri |

---

## 2. `manifest.json` Tam Referansı

| Alan | Tip | Zorunlu | Açıklama |
| :--- | :--- | :---: | :--- |
| `schemaVersion` | `1` | Evet | Manifest şema sürümü (`1` olmalıdır). |
| `id` | `string` | Evet | Benzersiz küçük harfli kimlik (`[a-z0-9._-]`). |
| `name` | `string` | Evet | Arayüzde ve İzlemeye Devam Et rozetlerinde görünen eklenti adı. |
| `version` | `string` | Evet | SemVer sürüm numarası (ör. `"1.2.0"`). |
| `entry` | `string` | Evet | Paket köküne göre giriş dosyası (ör. `"index.ts"`). |
| `capabilities` | `PluginCapability[]` | Evet | Boş olmayan yetenek listesi: `"vod"`, `"search"`, `"live_tv"`, `"subtitles"`, `"extractor"`, `"stream"`, `"debrid"`. |
| `author` | `string` | Hayır | Geliştirici veya ekip adı. |
| `description` | `string` | Hayır | Eklentiler ve Mağaza ekranında görünen kısa açıklama. |
| `icon` | `string` | Hayır | Kare eklenti logosu HTTPS adresi. |
| `minCoreVersion` | `string` | Hayır | Gereken en düşük Vessel çekirdek sürümü. |
| `contentTypes` | `ContentCategory[]` | Hayır | `"movie"`, `"series"`, `"anime"`, `"live"`. Katalog filtreleme ve yönlendirme için kullanılır. |
| `languages` | `string[]` | Hayır | ISO 639-1 dil kodları (`["tr", "en"]`) veya `["all"]`. |
| `domains` | `string[]` | Hayır | İzin verilen alan adları. `"*.ornek.org"` hem kök hem alt alan adlarını kapsar. |
| `allowAnyHttps` | `boolean` | Hayır | Varsayılan `false`. Güvenlik için `false` bırakılmalıdır. |
| `isAdult` | `boolean` | Hayır | Varsayılan `false`. Güvenli Mod filtrelemesi için 18+ işareti. |
| `files` | `string[]` | Hayır | Uzak ham URL kurulumunda indirilecek ek `.ts`/`.js` dosyaları. |
| `settingsSchema` | `PluginSettingField[]` | Hayır | Eklenti Detay → Ayarlar ekranında otomatik oluşturulan ayarlar. |
| `uiModules` | `PluginUiModuleDecl[]` | Hayır | Deklaratif yerel widget/sayfa tanımları. |
| `configureUrl` | `string` | Hayır | Harici yapılandırma bağlantısı (opsiyonel). |
| `titlesIntegration` | `"auto" \| "merge" \| "standalone" \| "exclude"` | Hayır | Eklentinin Arama ve otomatik çapraz-kaynak birleştirmede `Titles Container` ile davranışını belirler (varsayılan `"auto"`). Kullanıcı Ayarlar'dan eklenti bazlı ezebilir. |

---

## 3. Alan Enum'ları

| Enum | Geçerli Değerler |
| :--- | :--- |
| `PluginCapability` | `"vod"` · `"search"` · `"live_tv"` · `"subtitles"` · `"extractor"` · `"stream"` · `"debrid"` |
| `ContentCategory` | `"movie"` · `"series"` · `"anime"` · `"live"` |
| `MediaType` | `"movie"` · `"series"` · `"live"` *(asla `"anime"` değil — `isAnime: true` kullanın)* |
| `EpisodeTag` | `"sub"` · `"dub"` · `"raw"` |
| `StreamKind` | `"hls"` · `"dash"` · `"mpeg_ts"` · `"mp4"` · `"mkv"` · `"webm"` · `"auto"` · `"embed"` · `"torrent"` |
| `AudioType` | `"sub"` · `"dub"` · `"original"` |
| `StreamFlag` | `"subtitled"` · `"dubbed"` · `"multi_audio"` · `"hdr"` · `"direct"` · `"requires_proxy"` |
| `SubtitleFormat` | `"srt"` · `"ass"` · `"ssa"` · `"vtt"` |
| `SkipSegmentType` | `"intro"` · `"recap"` · `"credits"` · `"preview"` |
| `SettingFieldType` | `"text"` · `"secret"` · `"toggle"` · `"select"` |
| `PluginUiModuleSurface` | `"navbar_page"` · `"navbar_popover"` · `"home_widget"` · `"details_widget"` · `"live_tv_widget"` |

---

## 4. Sağlayıcı Yaşam Döngüsü Metotları (`index.ts`)

### VOD / Arama / Canlı TV
- `getHomeFeed(cursor?: string | null): Promise<HomeFeed>` — Ana sayfa raflarını (`sections[]`) ve opsiyonel `nextCursor` döndürür.
- `search(query: string, filters: Record<string, string>, page: number): Promise<SearchPage>` — Başlık arar (`page` 1'den başlar).
- `getDetails(nativeId: string): Promise<MediaDetail>` — Tam detay, `externalIds` ve `episodes[]` (veya tembel `seasons[]`) döndürür.
- `getSeasonEpisodes(nativeId: string, seasonId: string): Promise<Episode[]>` — Kullanıcı bir sezonu açtığında tembel yüklenir.
- `getStreams(streamId: string): Promise<StreamResult>` — Oynatılabilir akışlar, başlıklar, bayraklar, altyazılar ve skip aralıklarını döndürür.

### Harici Altyazı (`capabilities: ["subtitles"]`)
- `searchSubtitles(query: SubtitleQuery): Promise<SubtitleCandidate[]>`
- `resolveSubtitle(subtitleId: string): Promise<ResolvedSubtitle>`

### Topluluk Debrid (`capabilities: ["debrid"]`)
- `accountStatus(): Promise<DebridAccountStatus>`
- `checkCached(hashes: string[]): Promise<Record<string, boolean>>`
- `resolveMagnet(magnet: string, fileIndex?: number | null): Promise<ResolvedHttpLink>`
- `listCloud(): Promise<DebridCloudItem[]>`
- `deleteCloud(torrentId: string): Promise<void>`
- `unrestrictLink(link: string): Promise<ResolvedHttpLink>`

### Deklaratif UI DSL (`uiModules`)
- `renderModule(moduleId: string, context: Record<string, unknown>): Promise<UiDocument>`
- `onModuleAction(moduleId: string, actionId: string, payload: unknown): Promise<UiDocument>`

---

## 5. Yerleşik SDK Köprüleri (`import { ... } from "vessel"`)

### 5.1 `vessel.http`
Tokio + `reqwest` (`rustls`) tabanlı, SSRF ve `DomainPolicy` korumalı asenkron HTTP istemcisi:
- `http.get(url, opts?)`, `http.post(url, body?, opts?)`, `http.request({ method, url, body?, headers?, timeoutMs?, followRedirects?, webview? })`
  - `webview: true` isteğe bağlı olarak SPA/JS-render sayfalar için yalıtılmış sistem WebView'ından yanıt çeker (azami `15 sn`, uygulama geneli eşzamanlı kota `1`, yine `DomainPolicy` + SSRF kontrollü).
  - Standart Cloudflare engelleri için `webview: true` gerekmez: çekirdek `403/503` Cloudflare imzasını otomatik algılar, sessiz single-flight WebView ile `Cookie` + `User-Agent` oturumunu SQLite'a kaydedip (`vessel-proxy` ile paylaşarak) isteği yineler; etkileşim gerekiyorsa `[VesselChallengeRequiredError]` fırlatır.
- **Yanıt (`HttpResponse`):**
  - `status: number`, `url: string` (yönlendirme sonrası son adres), `headers: Record<string, string>` (küçük harfli)
  - `text(encoding?: string): string` (UTF-8 / Content-Type / açık kodlama / Windows-1254 yedeği)
  - `json<T>(): T`
  - `bytes(): Uint8Array`

### 5.2 `vessel.html`
Rust `scraper` HTML5 ayrıştırıcısı:
- `const doc = html.parse(markup)` → `doc.select(css)`, `doc.selectOne(css)`, `doc.html()`
- Eleman metotları: `tagName()`, `text()`, `ownText()`, `html()`, `outerHtml()`, `attr(name)`, `attrs()`, `hasClass(name)`, `matches(css)`, `select(css)`, `selectOne(css)`, `children()`, `parent()`, `next()`, `prev()`

### 5.3 `vessel.crypto`
- `base64Encode`, `base64Decode`, `base64DecodeBytes`, `hexEncode`, `hexDecode`
- `md5`, `sha1`, `sha256`, `hmacSha256`
- `aesEncrypt(plain, key, iv?, mode?)`, `aesDecrypt(cipher, key, iv?, mode?)` (`cbc` | `ctr` | `ecb` | `gcm`)
- `rc4(data, key)`

### 5.4 `vessel.storage`
Eklentiye özel izole SQLite KV deposu + `settingsSchema` değer okuyucu:
- `storage.get(key)`, `storage.set(key, value)`, `storage.remove(key)`
- `storage.getSetting(key)` *(kullanıcının Ayarlar'dan girdiği `settingsSchema` değerini okur)*

### 5.5 `vessel.archive`
Rust tabanlı arşiv açıcı ve karakter kodlama çözücü:
- `archive.unzipEntries(bytes)` → `Array<{ name: string, bytes: Uint8Array, text(encoding?: string): string }>` (en fazla 64 dosya, 4 MiB/dosya, 16 MiB toplam)
- `archive.gunzip(bytes)` → `Uint8Array`
- `archive.decodeText(bytes, encoding?)` → `string` (açık kodlama → BOM → UTF-8 → Windows-1254 sırasıyla çözer)

### 5.6 `vessel.unpack` & `vessel.evalWithEnv`
- `unpack(packedJs)` — Dean Edwards `p,a,c,k,e,d` betiklerini Rust içinde çözer.
- `evalWithEnv(script, { url?, userAgent?, cookies? })` — Gömülü betikleri geçici izole sandbox içinde çalıştırır.

### 5.7 Web Polyfill'leri ve CommonJS Uyumluluk Şimleri
- **Web API'leri:** `fetch`, `Headers`, `URL`, `URLSearchParams`, `TextEncoder`, `TextDecoder`, `atob`, `btoa`, `setTimeout`, `clearTimeout`, `queueMicrotask`, `AbortController`, `AbortSignal`, `console.{log, info, warn, error, debug}`
- **CommonJS `require(...)`:** `"cheerio"`, `"crypto-js"` (`globalThis.CryptoJS`), `"axios"`, `"path"` ve güvenli boş `"fs"` şimi.

---

## 6. Deklaratif UI DSL (`renderModule` & `onModuleAction`)

- **Sınırlar:** `MAX_DSL_DEPTH = 16`, `MAX_DSL_NODES = 500`. Ham HTML/CSS/JS enjeksiyonu yasaktır.
- **Desteklenen Düğüm Tipleri (`type`):**
  - **Yerleşim:** `row`, `column`, `grid`, `card`, `tabs`, `accordion`, `split_pane`, `scroll_row`, `spacer`
  - **Medya & Takvim:** `media_card_row`, `hero_banner`, `episode_row`, `live_channel_chip`, `timeline`, `calendar_grid`, `countdown`
  - **Veri & Durum:** `stat_tile`, `progress_bar`, `sparkline`, `key_value_table`, `badge`, `live_dot`, `markdown_text`, `poster_thumb`
  - **Etkileşim:** `button`, `button_group`, `search_box`, `filter_chips`, `select`, `toggle`, `slider`
- **Aksiyon Türleri (`action.kind`):** `open_details`, `play_stream`, `open_search`, `navigate_module`, `run_plugin_action`, `refresh_module`, `show_toast`

---

## 7. Sistematik Hata Kodları

| Hata Etiketi | Anlamı |
| :--- | :--- |
| `[VesselDomainBlockedError]` | Alan adı `manifest.json` içinde yok ve kullanıcı henüz onaylamadı. **Mutlaka yukarı fırlatın.** |
| `[VesselChallengeRequiredError]` | Kaynak etkileşimli Cloudflare/bot doğrulamasına (Turnstile/CAPTCHA) takıldı. **Mutlaka yukarı fırlatın** ki Vessel **Tarayıcıda Doğrula** butonunu gösterebilsin. |
| `[VesselNetworkError]` | DNS, TLS, bağlantı sıfırlama veya yönlendirme sınırı hatası. |
| `[VesselTimeoutError]` | İstek veya QuickJS çağrısı zaman aşımına uğradı. |
| `[VesselInvalidInputError]` | Geçersiz URL, HTTP metodu, bozuk manifest veya şema uyuşmazlığı. |
| `[VesselStorageError]` | SQLite KV veya ayar okuma/yazma hatası. |

---

## 8. IDE Otomatik Tamamlama İçin `vessel.d.ts`

Tam TypeScript tip tanımları için İngilizce referanstaki kopyala-yapıştır bloğunu ([Plugin-API-Reference#8-copy-paste-vesseldts-for-ide-autocomplete](Plugin-API-Reference#8-copy-paste-vesseldts-for-ide-autocomplete)) doğrudan projenize `vessel.d.ts` olarak ekleyebilirsiniz.
