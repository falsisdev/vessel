> 🌐 [English](Plugin-Development-Guide) · **Türkçe** · [Español](Plugin-Development-Guide-es) · [Deutsch](Plugin-Development-Guide-de) · [Français](Plugin-Development-Guide-fr) · [Русский](Plugin-Development-Guide-ru) · [日本語](Plugin-Development-Guide-ja) · [中文](Plugin-Development-Guide-zh) · [API Referansı](Plugin-API-Reference-tr) · [Türkçe Ana Sayfa](Home-tr)

# Adım Adım Eklenti Geliştirme Kılavuzu

Bu rehber, boş bir klasörden başlayarak test edilmiş, paketlenmiş ve yayınlanmaya hazır bir **Vessel** TypeScript eklentisi geliştirmenizi adım adım anlatır. Vessel her eklentiyi izole bir **QuickJS** sandbox'ında ve yerleşik **oxc** TypeScript soyucusuyla çalıştırır; yani geliştirme sırasında **Node.js veya Webpack/Vite gerekmez**.

> Tüm metot imzaları, dönüş şemaları ve `vessel.d.ts` tip tanımları için **[Tam Eklenti API Referansı](Plugin-API-Reference-tr)** sayfasına bakın.

---

## Adım 1 — Çalışma Zamanı Kurallarını Anlayın

Koda geçmeden önce QuickJS + `oxc` kurallarını bilmek hataları en baştan önler:

1. **Yalnızca Silinebilir (Erasable) TypeScript:** `oxc` yükleme anında TypeScript tiplerini soyar. `enum`, `namespace` ve constructor parametre özellikleri (`constructor(private x: string)`) **kullanmayın**. Yerine `as const` nesneleri ve union tipler (`type Kind = "movie" | "series" | "live"`) kullanın.
2. **İzin Verilen İçe Aktarmalar (`import`):**
   - Sanal SDK modülü: `import { definePlugin, http, html, crypto, storage, archive, unpack, evalWithEnv } from "vessel";` (veya doğrudan `globalThis.vessel.*`).
   - Eklenti klasörü içindeki göreceli ES6 modülleri (`.ts` / `.js` uzantısı açıkça yazılır): `import { fetchHtml } from "./helpers.ts";`. Üst dizine kaçış (`../`) engellenir.
   - **Node.js yerleşik modülleri** (`node:fs`, `node:crypto`, `node:path`) ve harici `npm` paketleri **yasaktır** (`cheerio`, `crypto-js`, `axios`, `path` için yerleşik uyumluluk katmanı mevcuttur).
3. **Alan Adı Güvenliği:** Eklentinin istek attığı her alan adı `manifest.json` içindeki `domains` listesinde bulunmalıdır (`*.ornek.org` hem kök hem alt alan adlarını kapsar). `allowAnyHttps` daima `false` bırakılmalıdır.
4. **`[VesselDomainBlockedError]` Asla Yutulmaz:** `http.get(...)` çağrısını `try / catch` içine alıyorsanız, `VesselDomainBlockedError` içeren hataları mutlaka yeniden fırlatın ki Vessel kullanıcıya *Bir Kez İzin Ver / Her Zaman İzin Ver* penceresini gösterebilsin.

---

## Adım 2 — Eklenti Klasörü ve `manifest.json` Oluşturma

Bilgisayarınızda yeni bir klasör açın (ör. `~/vessel-plugins/ornek-katalog/`):

```text
ornek-katalog/
├── manifest.json
├── index.ts
└── helpers.ts        # opsiyonel yardımcı modül
```

`manifest.json` dosyasını oluşturun:

```json
{
  "schemaVersion": 1,
  "id": "ornek-katalog",
  "name": "Örnek Katalog",
  "version": "1.0.0",
  "author": "Adınız",
  "description": "Vessel için adım adım örnek VOD ve arama eklentisi.",
  "entry": "index.ts",
  "icon": "https://ornek.org/ikon.png",
  "minCoreVersion": "0.7.0",
  "capabilities": ["vod", "search"],
  "contentTypes": ["movie", "series"],
  "languages": ["tr", "en"],
  "domains": [
    "ornek.org",
    "*.ornek.org"
  ],
  "allowAnyHttps": false,
  "isAdult": false,
  "files": ["helpers.ts"],
  "settingsSchema": [
    {
      "key": "mirrorUrl",
      "label": "Güncel Site Adresi",
      "type": "text",
      "default": "https://ornek.org",
      "placeholder": "https://ornek.org"
    },
    {
      "key": "preferDub",
      "label": "Türkçe Dublajı Önceliklendir",
      "type": "toggle",
      "default": false
    }
  ]
}
```

> **Kontrol Listesi:**
> - `id` yalnızca küçük harf, rakam, `-`, `_`, `.` içermelidir.
> - Uzak GitHub ham bağlantısı üzerinden kurulum yapılacaksa içe aktardığınız tüm ek dosyaları `files` dizisine yazın.
> - Anime eklentilerinde `contentTypes` içine `"anime"` ekleyin, ancak dönen içeriklerde `type: "series"` (veya `"movie"`) ve `isAnime: true` kullanın (`type: "anime"` yasaktır).

---

## Adım 3 — Yardımcı Modül (`helpers.ts`)

Alan adı bloklama hatalarını koruyan güvenli HTTP yardımcısı ve ayar okuyucu:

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
  const base = typeof custom === "string" && custom.trim() ? custom.trim() : "https://ornek.org";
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

> **Önemli:** `http.get` dönüş nesnesinde `res.body` alanı **yoktur**; daima `res.text(encoding?)`, `res.json()` veya `res.bytes()` metotlarını çağırın.

---

## Adım 4 — Ana Eklenti Kodunu Yazma (`index.ts`)

```ts
import { definePlugin, html, http, storage } from "vessel";
import { fetchHtml, getBaseUrl, rethrowIfDomainBlocked } from "./helpers.ts";

export default definePlugin({
  async getHomeFeed(cursor?: string | null) {
    const base = await getBaseUrl();
    const url = cursor ? `${base}/populer?sayfa=${encodeURIComponent(cursor)}` : `${base}/`;
    const markup = await fetchHtml(url);
    if (!markup) return { sections: [], nextCursor: null };

    const doc = html.parse(markup);
    const items = doc.select(".card").map((card) => {
      const href = card.selectOne("a")?.attr("href") ?? "";
      const title = card.selectOne(".card-title")?.text().trim() ?? "";
      const poster = card.selectOne("img")?.attr("src") ?? undefined;
      const isSeries = href.includes("/dizi/");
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
        { id: "populer", title: "Öne Çıkanlar", layout: "poster", items },
      ],
      nextCursor: null,
    };
  },

  async search(query: string, _filters: Record<string, string>, page = 1) {
    const q = query.trim();
    if (!q) return { items: [], hasNextPage: false };

    const base = await getBaseUrl();
    const markup = await fetchHtml(`${base}/ara?q=${encodeURIComponent(q)}&sayfa=${page}`);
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
      hasNextPage: doc.selectOne("a.sonraki-sayfa") !== null,
    };
  },

  async getDetails(nativeId: string) {
    const base = await getBaseUrl();
    const markup = await fetchHtml(new URL(nativeId, base).href);
    if (!markup) throw new Error(`Detay yüklenemedi: ${nativeId}`);

    const doc = html.parse(markup);
    const isSeries = nativeId.includes("/dizi/");
    const episodes = doc.select(".bolum-satiri").map((row, idx) => ({
      streamId: row.attr("data-stream-id") ?? `${nativeId}#b-${idx + 1}`,
      season: Number(row.attr("data-sezon")) || 1,
      episode: Number(row.attr("data-bolum")) || idx + 1,
      title: row.selectOne(".bolum-adi")?.text().trim() || undefined,
      overview: row.selectOne(".bolum-ozeti")?.text().trim() || undefined,
      thumbnail: row.selectOne("img")?.attr("src") || undefined,
      tags: ["sub" as const],
    }));

    return {
      nativeId,
      type: (isSeries ? "series" : "movie") as "movie" | "series",
      isAnime: false,
      title: doc.selectOne("h1")?.text().trim() || nativeId,
      synopsis: doc.selectOne(".ozet")?.text().trim() || undefined,
      poster: doc.selectOne("img.afis")?.attr("src") || undefined,
      backdrop: doc.selectOne("img.arkaplan")?.attr("src") || undefined,
      genres: doc.select(".tur").map((g) => g.text().trim()).filter(Boolean),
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
      const res = await http.get(`${base}/api/yayin?id=${encodeURIComponent(streamId)}`);
      if (res.status < 200 || res.status >= 300) return { streams: [], subtitles: [] };
      const data = res.json<{ hlsUrl?: string; subUrl?: string }>();
      if (!data.hlsUrl) return { streams: [], subtitles: [] };

      return {
        streams: [
          {
            url: data.hlsUrl,
            kind: "hls",
            quality: "1080p",
            label: "Ana Sunucu • 1080p",
            language: "tr",
            audioType: preferDub ? "dub" : "sub",
            priority: 100,
            isDefault: true,
            // Referer / Origin / özel User-Agent gerektiren tüm akışlarda requires_proxy ekleyin
            flags: ["requires_proxy"],
            headers: {
              Referer: `${base}/`,
              Origin: base,
            },
            subtitles: data.subUrl
              ? [
                  {
                    source: { kind: "url", url: data.subUrl, headers: {} },
                    lang: "tr",
                    label: "Türkçe",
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

## Adım 5 — Yayınlar, Proxy, HLS ve Obfuscated Gömülü Oynatıcılar

- **Adaptif HLS (`master.m3u8`):** Kalite seçicinin ve çoklu ses parçalarının çalışması için alt akış yerine daima ana `master.m3u8` adresini döndürün.
- **Korumalı CDN'ler (`requires_proxy`):** `Referer`, `Origin`, `Cookie` veya özel `User-Agent` gereken her akışta `headers` nesnesiyle birlikte `flags: ["requires_proxy"]` tanımlayın. Vessel, yayını `127.0.0.1` HMAC-SHA256 yerel proxy'sinden geçirip HLS segmentlerini ve AES-128 anahtarlarını otomatik yeniden yazar.
- **Packer Çözme:** Dean Edwards `eval(function(p,a,c,k,e,d){...})` kodları için `unpack(script)` kullanın.

---

## Adım 6 — Özel Eklenti Türleri

### A. Harici Altyazı Sağlayıcısı (`capabilities: ["subtitles"]`)

`searchSubtitles(query)` ve `resolveSubtitle(subtitleId)` metotlarını uygulayın; `.zip` / `.gz` paketlerini ve `windows-1254` Türkçe karakter kodlamalarını `vessel.archive` ile doğrudan Rust üzerinde çözün:

```ts
import { definePlugin, http, archive } from "vessel";

export default definePlugin({
  async searchSubtitles(query) {
    const imdb = query.externalIds?.imdb;
    if (!imdb) return [];
    const res = await http.get(`https://altyazi.ornek.org/ara?imdb=${encodeURIComponent(imdb)}`);
    return res.json<Array<{ id: string; lang: string; name: string }>>().map((r) => ({
      id: r.id,
      lang: r.lang,
      label: r.name,
      format: "srt",
      sourceName: "OrnekAltyazi",
    }));
  },

  async resolveSubtitle(subtitleId: string) {
    const res = await http.get(`https://altyazi.ornek.org/indir/${encodeURIComponent(subtitleId)}.zip`);
    const entries = archive.unzipEntries(res.bytes());
    const srt = entries.find((e) => e.name.toLowerCase().endsWith(".srt"));
    if (!srt) throw new Error("Arşivde .srt dosyası bulunamadı");
    return {
      format: "srt",
      source: {
        kind: "inline_content",
        content: srt.text("windows-1254"),
      },
    };
  },
});
```

### B. Canlı TV Eklentisi (`capabilities: ["live_tv"]`)

`"capabilities": ["live_tv"]` ve `"contentTypes": ["live"]` tanımlayın; `getHomeFeed()` içinde `type: "live"` kanallarını döndürün. Vessel bu eklentileri VOD ana sayfasını doldurmadan doğrudan **Canlı TV** sekmesinde listeler.

### C. Deklaratif Widget / Studio Modülleri (`uiModules`)

`manifest.json` içine `uiModules` ekleyip `renderModule(moduleId, context)` ve `onModuleAction(moduleId, actionId, payload)` metotlarını dışa aktarın. Tüm 26 güvenli bileşen ve aksiyon için [Tam Eklenti API Referansı](Plugin-API-Reference-tr#6-deklaratif-ui-dsl-rendermodule--onmoduleaction) sayfasına bakın.

---

## Adım 7 — Dev Mode ile Canlı Test

1. Vessel'ı açın → **Eklentiler → Kaynak İncele** bölümüne girin.
2. Klasörünüzün tam yolunu (ör. `/Users/adiniz/vessel-plugins/ornek-katalog`) yapıştırıp **Kur** deyin.
3. Ana Sayfa, Arama, Detay ve Oynatıcı ekranlarında eklentinizi test edin.
4. `index.ts` dosyasını düzenledikten sonra eklentiyi yenilemeniz yeterlidir; `oxc` anında yeniden derler.

---

## Adım 8 — Paketleme ve Depo Yayınlama (`repo.json` & `.plugin.vessel`)

### Git Deposu (`repo.json`)

Depo köküne `repo.json` ekleyin. **Önemli:** `sourcePath` göreli yol değil, `manifest.json` dosyasına doğrudan ulaşan **tam HTTPS ham adresi** olmalıdır:

```json
{
  "schemaVersion": 1,
  "id": "dev.adiniz.repo",
  "name": "Vessel Eklenti Depom",
  "description": "Topluluk TypeScript eklentileri",
  "author": "Adınız",
  "website": "https://github.com/kullanici/vessel-depo",
  "iconUrl": "https://raw.githubusercontent.com/kullanici/vessel-depo/main/icon.png",
  "plugins": [
    {
      "id": "ornek-katalog",
      "name": "Örnek Katalog",
      "version": "1.0.0",
      "description": "Örnek VOD ve arama eklentisi",
      "capabilities": ["vod", "search"],
      "contentTypes": ["movie", "series"],
      "languages": ["tr", "en"],
      "sourcePath": "https://raw.githubusercontent.com/kullanici/vessel-depo/main/plugins/ornek-katalog/manifest.json"
    }
  ]
}
```

Kullanıcılar **Eklentiler → Kaynak İncele** kutusuna `gh:kullanici/vessel-depo` yazarak tüm deponuzu tek seferde kurabilir.

### Tekil `.plugin.vessel` Paketi

```bash
cd ornek-katalog
zip -r ../ornek-katalog.plugin.vessel manifest.json index.ts helpers.ts
```

---

## Adım 9 — Sık Karşılaşılan Hatalar ve Çözümleri

| Belirti | Kök Neden | Çözüm |
| :--- | :--- | :--- |
| `JSON.parse(undefined)` / boş katalog | `res.text()` yerine olmayan `res.body` okundu | Her zaman `res.text()` veya `res.json()` kullanın |
| Alan adı izin penceresi açılmıyor | `catch` bloğu `[VesselDomainBlockedError]` hatasını yuttu | Her `catch` içinde `rethrowIfDomainBlocked(err)` çağırın |
| Yüklerken `oxc` sözdizimi hatası | `enum`, `namespace` veya `constructor(private x: string)` kullanıldı | `as const` nesneleri ve açık alan tanımları kullanın |
| Oynatıcıda 403 hatası | CDN `Referer` / `Origin` başlığı istiyor | Akışa `headers` ve `flags: ["requires_proxy"]` ekleyin |
| Anime AniList / AniSkip ile eşleşmiyor | `type: "anime"` döndürüldü | `type: "series"` (veya `"movie"`) + `isAnime: true` kullanın |
| `unrecognized source format` hatası | `repo.json` içinde göreli `sourcePath` yazıldı | `manifest.json` için tam `https://raw.githubusercontent.com/...` adresi yazın |
