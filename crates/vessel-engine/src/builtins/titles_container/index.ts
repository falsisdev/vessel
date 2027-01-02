import { definePlugin, http, storage } from "vessel";

const CINEMETA_BASE = "https://v3-cinemeta.strem.io";
const IMDB_SUGGEST_BASE = "https://v3.sg.media-imdb.com/suggestion";
const TVMAZE_BASE = "https://api.tvmaze.com";
const TMDB_BASE = "https://api.themoviedb.org/3";
const TMDB_IMAGE_BASE = "https://image.tmdb.org/t/p";

interface CinemetaMeta {
  id?: string;
  imdb_id?: string;
  moviedb_id?: number | string;
  tvdb_id?: number | string;
  type?: string;
  name?: string;
  poster?: string;
  background?: string;
  description?: string;
  releaseInfo?: string;
  year?: string | number;
  imdbRating?: string | number;
  genres?: string[];
  runtime?: string;
  status?: string;
  videos?: CinemetaVideo[];
}

interface CinemetaVideo {
  id?: string;
  title?: string;
  name?: string;
  season?: number | string;
  episode?: number | string;
  number?: number | string;
  overview?: string;
  description?: string;
  thumbnail?: string;
  released?: string;
  firstAired?: string;
}

interface ImdbSuggestItem {
  id?: string;
  l?: string;
  q?: string;
  qid?: string;
  y?: number;
  i?: {
    imageUrl?: string;
  };
}

interface TvMazeShow {
  id?: number;
  summary?: string;
  image?: { medium?: string; original?: string };
  genres?: string[];
  rating?: { average?: number };
}

interface TvMazeShowImage {
  type?: string;
  resolutions?: {
    original?: { url?: string };
    medium?: { url?: string };
  };
}

interface TvMazeEpisode {
  season?: number;
  number?: number;
  name?: string;
  summary?: string;
  airdate?: string;
  image?: { medium?: string; original?: string };
}

interface MediaSummaryItem {
  nativeId: string;
  type: "movie" | "series";
  isAnime: boolean;
  title: string;
  year?: number;
  poster?: string;
  rating?: number;
}

function cleanImageUrl(raw: string | undefined | null): string | undefined {
  if (!raw) return undefined;
  const trimmed = String(raw).trim();
  if (!trimmed) return undefined;
  if (trimmed.toLowerCase().includes("metahub.space")) return undefined;
  return trimmed;
}

function stripHtml(raw: string | undefined | null): string | undefined {
  if (!raw) return undefined;
  const cleaned = String(raw)
    .replace(/<[^>]+>/g, " ")
    .replace(/&amp;/g, "&")
    .replace(/&quot;/g, "\"")
    .replace(/&#39;|&apos;/g, "'")
    .replace(/&lt;/g, "<")
    .replace(/&gt;/g, ">")
    .replace(/\s+/g, " ")
    .trim();
  return cleaned || undefined;
}

function parseYear(meta: CinemetaMeta): number | undefined {
  const raw = String(meta.year ?? meta.releaseInfo ?? "");
  const m = raw.match(/\b(19|20)\d{2}\b/);
  return m ? Number(m[0]) : undefined;
}

function parseRating(val: string | number | undefined): number | undefined {
  if (val === undefined || val === null || val === "") return undefined;
  const n = Number(val);
  return Number.isFinite(n) && n > 0 ? Math.round(n * 10) / 10 : undefined;
}

function parsePositiveInt(val: string | number | undefined): number | undefined {
  if (val === undefined || val === null || val === "") return undefined;
  const n = Number(val);
  return Number.isFinite(n) && n > 0 ? Math.floor(n) : undefined;
}

function toMediaType(raw: string | undefined): "movie" | "series" {
  return raw === "series" ? "series" : "movie";
}

function toNativeId(type: "movie" | "series", imdbId: string): string {
  return `${type}:${imdbId}`;
}

function parseNativeId(nativeId: string): { type: "movie" | "series"; imdbId: string } {
  if (nativeId.startsWith("series:")) {
    return { type: "series", imdbId: nativeId.slice("series:".length) };
  }
  if (nativeId.startsWith("movie:")) {
    return { type: "movie", imdbId: nativeId.slice("movie:".length) };
  }
  return { type: "movie", imdbId: nativeId };
}

function formatAirDate(raw: string | undefined): string | undefined {
  if (!raw) return undefined;
  const trimmed = raw.trim();
  const iso = trimmed.match(/^(\d{4}-\d{2}-\d{2})/);
  return iso ? iso[1] : undefined;
}

async function readSetting(key: string): Promise<string> {
  try {
    const s = storage as unknown as {
      getSetting?: (k: string) => Promise<string | boolean | null | undefined>;
      get?: (k: string) => Promise<string | null | undefined>;
    };
    if (typeof s.getSetting === "function") {
      const val = await s.getSetting(key);
      if (val !== null && val !== undefined) return String(val).trim();
    }
    if (typeof s.get === "function") {
      const val = await s.get(`setting:${key}`);
      if (val !== null && val !== undefined) return String(val).trim();
    }
  } catch {
    // Ignore storage read errors
  }
  return "";
}

const POSTER_CACHE_KEY = "poster_cache_v1";
const POSTER_CACHE_MAX = 500;
let memPosterCache: Record<string, string> | null = null;

async function loadPosterCache(): Promise<Record<string, string>> {
  if (memPosterCache) return memPosterCache;
  try {
    const s = storage as unknown as {
      get?: (k: string) => Promise<string | null | undefined>;
    };
    if (typeof s.get === "function") {
      const raw = await s.get(POSTER_CACHE_KEY);
      if (raw && typeof raw === "string") {
        const parsed = JSON.parse(raw) as unknown;
        if (parsed && typeof parsed === "object" && !Array.isArray(parsed)) {
          memPosterCache = parsed as Record<string, string>;
          return memPosterCache;
        }
      }
    }
  } catch {
    // Ignore cache read failures
  }
  memPosterCache = {};
  return memPosterCache;
}

async function savePosterCache(cache: Record<string, string>): Promise<void> {
  try {
    const keys = Object.keys(cache);
    if (keys.length > POSTER_CACHE_MAX) {
      const trimmed: Record<string, string> = {};
      for (const k of keys.slice(keys.length - POSTER_CACHE_MAX)) {
        trimmed[k] = cache[k]!;
      }
      memPosterCache = trimmed;
      cache = trimmed;
    }
    const s = storage as unknown as {
      set?: (k: string, v: string) => Promise<void>;
    };
    if (typeof s.set === "function") {
      await s.set(POSTER_CACHE_KEY, JSON.stringify(cache));
    }
  } catch {
    // Ignore cache write failures
  }
}

async function fetchJson<T>(url: string, timeoutMs = 8000): Promise<T | null> {
  try {
    const res = await http.get(url, {
      headers: { Accept: "application/json" },
      timeoutMs,
    });
    if (res.status < 200 || res.status >= 300) return null;
    const rawText = typeof res.text === "function" ? res.text() : "";
    if (!rawText) return null;
    return JSON.parse(rawText) as T;
  } catch (err) {
    if (String(err).includes("VesselDomainBlockedError")) throw err;
    return null;
  }
}

async function fetchCatalog(
  kind: "movie" | "series",
  catalogId: string,
  extra?: string,
  timeoutMs = 6000,
): Promise<CinemetaMeta[]> {
  const path = extra
    ? `${CINEMETA_BASE}/catalog/${kind}/${catalogId}/${extra}.json`
    : `${CINEMETA_BASE}/catalog/${kind}/${catalogId}.json`;
  const data = await fetchJson<{ metas?: CinemetaMeta[] }>(path, timeoutMs);
  return Array.isArray(data?.metas) ? data.metas : [];
}

async function fetchImdbSuggestByQuery(query: string, timeoutMs = 5000): Promise<ImdbSuggestItem[]> {
  const clean = query.trim().toLowerCase();
  if (!clean) return [];
  const firstCh = clean.match(/[a-z0-9]/)?.[0] ?? "a";
  const url = `${IMDB_SUGGEST_BASE}/${firstCh}/${encodeURIComponent(clean)}.json`;
  const data = await fetchJson<{ d?: ImdbSuggestItem[] }>(url, timeoutMs);
  return Array.isArray(data?.d) ? data.d : [];
}

async function fetchImdbPoster(imdbId: string, timeoutMs = 2500): Promise<string | undefined> {
  const id = imdbId.trim().toLowerCase();
  if (!id.startsWith("tt")) return undefined;
  const items = await fetchImdbSuggestByQuery(id, timeoutMs);
  const hit = items.find((it) => String(it.id ?? "").toLowerCase() === id) ?? items[0];
  return cleanImageUrl(hit?.i?.imageUrl);
}

async function runWithConcurrency<T, R>(
  items: T[],
  limit: number,
  worker: (item: T) => Promise<R>,
): Promise<R[]> {
  const results = new Array<R>(items.length);
  let nextIdx = 0;
  const workers = Array.from({ length: Math.min(limit, items.length) }, async () => {
    while (nextIdx < items.length) {
      const idx = nextIdx;
      nextIdx += 1;
      results[idx] = await worker(items[idx]!);
    }
  });
  await Promise.all(workers);
  return results;
}

function mapSummary(meta: CinemetaMeta, fallbackType: "movie" | "series"): MediaSummaryItem | null {
  const imdbId = String(meta.imdb_id ?? meta.id ?? "").trim();
  if (!imdbId) return null;
  const mediaType = toMediaType(meta.type ?? fallbackType);
  return {
    nativeId: toNativeId(mediaType, imdbId),
    type: mediaType,
    isAnime: false,
    title: String(meta.name ?? imdbId).trim(),
    year: parseYear(meta),
    poster: cleanImageUrl(meta.poster),
    rating: parseRating(meta.imdbRating),
  };
}

async function fillMissingPosters(
  items: MediaSummaryItem[],
  deadlineEpochMs: number,
): Promise<MediaSummaryItem[]> {
  const cache = await loadPosterCache();
  const missing: MediaSummaryItem[] = [];
  for (const item of items) {
    if (item.poster) continue;
    const { imdbId } = parseNativeId(item.nativeId);
    const cached = cache[imdbId.toLowerCase()];
    if (cached) {
      item.poster = cached;
    } else {
      missing.push(item);
    }
  }
  if (missing.length === 0) return items;

  // Hard stop launching new requests 1.6s before deadline so in-flight HTTP calls
  // always finish well under the engine's home-feed timeout.
  const launchCutoff = deadlineEpochMs - 1600;
  let dirty = false;
  await runWithConcurrency(missing, 16, async (item) => {
    const now = Date.now();
    if (now >= launchCutoff) return;
    const reqTimeout = Math.min(1600, Math.max(500, deadlineEpochMs - now));
    const { imdbId } = parseNativeId(item.nativeId);
    const poster = await fetchImdbPoster(imdbId, reqTimeout);
    if (poster) {
      item.poster = poster;
      cache[imdbId.toLowerCase()] = poster;
      dirty = true;
    }
  });
  if (dirty) {
    await savePosterCache(cache);
  }
  return items;
}

async function getOptionalTmdbDetails(
  imdbId: string,
  mediaType: "movie" | "series",
): Promise<{
  title?: string;
  synopsis?: string;
  poster?: string;
  backdrop?: string;
  tmdbId?: number;
} | null> {
  const apiKey = await readSetting("tmdbApiKey");
  if (!apiKey) return null;
  const rawLang = await readSetting("language");
  const lang = !rawLang || rawLang.toLowerCase() === "auto" ? "en-US" : rawLang;
  const url = `${TMDB_BASE}/find/${encodeURIComponent(imdbId)}?api_key=${encodeURIComponent(apiKey)}&external_source=imdb_id&language=${encodeURIComponent(lang)}`;
  const data = await fetchJson<{
    movie_results?: Array<{
      id?: number;
      title?: string;
      overview?: string;
      poster_path?: string;
      backdrop_path?: string;
    }>;
    tv_results?: Array<{
      id?: number;
      name?: string;
      overview?: string;
      poster_path?: string;
      backdrop_path?: string;
    }>;
  }>(url);
  if (!data) return null;
  const first =
    mediaType === "movie"
      ? data.movie_results?.[0]
      : data.tv_results?.[0];
  if (!first) return null;
  const title = "title" in first ? first.title : "name" in first ? first.name : undefined;
  return {
    title: title || undefined,
    synopsis: first.overview || undefined,
    poster: first.poster_path ? `${TMDB_IMAGE_BASE}/w780${first.poster_path}` : undefined,
    backdrop: first.backdrop_path ? `${TMDB_IMAGE_BASE}/w1280${first.backdrop_path}` : undefined,
    tmdbId: typeof first.id === "number" && first.id > 0 ? first.id : undefined,
  };
}

async function fetchTvMazeEnrichment(imdbId: string): Promise<{
  poster?: string;
  backdrop?: string;
  synopsis?: string;
  episodes: Map<string, { title?: string; overview?: string; thumbnail?: string; airDate?: string }>;
} | null> {
  const show = await fetchJson<TvMazeShow>(
    `${TVMAZE_BASE}/lookup/shows?imdb=${encodeURIComponent(imdbId)}`,
    8000,
  );
  if (!show?.id) return null;

  const [images, eps] = await Promise.all([
    fetchJson<TvMazeShowImage[]>(`${TVMAZE_BASE}/shows/${show.id}/images`, 8000),
    fetchJson<TvMazeEpisode[]>(`${TVMAZE_BASE}/shows/${show.id}/episodes`, 8000),
  ]);

  let poster = cleanImageUrl(show.image?.original ?? show.image?.medium);
  let backdrop: string | undefined;
  if (Array.isArray(images)) {
    const bg = images.find((img) => img.type === "background");
    backdrop = cleanImageUrl(bg?.resolutions?.original?.url ?? bg?.resolutions?.medium?.url);
    if (!poster) {
      const p = images.find((img) => img.type === "poster");
      poster = cleanImageUrl(p?.resolutions?.original?.url ?? p?.resolutions?.medium?.url);
    }
  }

  const epMap = new Map<string, { title?: string; overview?: string; thumbnail?: string; airDate?: string }>();
  if (Array.isArray(eps)) {
    for (const ep of eps) {
      const s = parsePositiveInt(ep.season);
      const n = parsePositiveInt(ep.number);
      if (!s || !n) continue;
      epMap.set(`${s}:${n}`, {
        title: ep.name?.trim() || undefined,
        overview: stripHtml(ep.summary),
        thumbnail: cleanImageUrl(ep.image?.original ?? ep.image?.medium),
        airDate: formatAirDate(ep.airdate),
      });
    }
  }

  return {
    poster,
    backdrop,
    synopsis: stripHtml(show.summary),
    episodes: epMap,
  };
}

interface CatalogTitleSet {
  popularMovies: string;
  popularSeries: string;
  topRatedMovies: string;
  topRatedSeries: string;
}

const CATALOG_TITLES: Record<string, CatalogTitleSet> = {
  en: {
    popularMovies: "Popular Movies",
    popularSeries: "Popular Series",
    topRatedMovies: "Top Rated Movies",
    topRatedSeries: "Top Rated Series",
  },
  tr: {
    popularMovies: "Popüler Filmler",
    popularSeries: "Popüler Diziler",
    topRatedMovies: "En Yüksek Puanlı Filmler",
    topRatedSeries: "En Yüksek Puanlı Diziler",
  },
  ar: {
    popularMovies: "أفلام شائعة",
    popularSeries: "مسلسلات شائعة",
    topRatedMovies: "أعلى الأفلام تقييماً",
    topRatedSeries: "أعلى المسلسلات تقييماً",
  },
  de: {
    popularMovies: "Beliebte Filme",
    popularSeries: "Beliebte Serien",
    topRatedMovies: "Bestbewertete Filme",
    topRatedSeries: "Bestbewertete Serien",
  },
  es: {
    popularMovies: "Películas Populares",
    popularSeries: "Series Populares",
    topRatedMovies: "Películas Mejor Valoradas",
    topRatedSeries: "Series Mejor Valoradas",
  },
  fa: {
    popularMovies: "فیلم‌های محبوب",
    popularSeries: "سریال‌های محبوب",
    topRatedMovies: "برترین فیلم‌ها",
    topRatedSeries: "برترین سریال‌ها",
  },
  fr: {
    popularMovies: "Films Populaires",
    popularSeries: "Séries Populaires",
    topRatedMovies: "Films Les Mieux Notés",
    topRatedSeries: "Séries Les Mieux Notées",
  },
  it: {
    popularMovies: "Film Popolari",
    popularSeries: "Serie Popolari",
    topRatedMovies: "Film Più Votati",
    topRatedSeries: "Serie Più Votate",
  },
  ja: {
    popularMovies: "人気の映画",
    popularSeries: "人気のシリーズ",
    topRatedMovies: "高評価の映画",
    topRatedSeries: "高評価のシリーズ",
  },
  pt: {
    popularMovies: "Filmes Populares",
    popularSeries: "Séries Populares",
    topRatedMovies: "Filmes Mais Bem Avaliados",
    topRatedSeries: "Séries Mais Bem Avaliadas",
  },
  ru: {
    popularMovies: "Популярные фильмы",
    popularSeries: "Популярные сериалы",
    topRatedMovies: "Фильмы с высоким рейтингом",
    topRatedSeries: "Сериалы с высоким рейтингом",
  },
  zh: {
    popularMovies: "热门电影",
    popularSeries: "热门剧集",
    topRatedMovies: "高分电影",
    topRatedSeries: "高分剧集",
  },
};

function getCatalogTitles(rawLang: string): CatalogTitleSet {
  const code = rawLang.trim().toLowerCase().split(/[-_]/)[0] ?? "en";
  return CATALOG_TITLES[code] ?? CATALOG_TITLES.en!;
}

export default definePlugin({
  async getHomeFeed() {
    const startedAt = Date.now();
    const rawLang = await readSetting("language");
  const lang = !rawLang || rawLang.toLowerCase() === "auto" ? "en-US" : rawLang;
    const titles = getCatalogTitles(lang);
    const [topMovies, topSeries, ratedMovies, ratedSeries] = await Promise.all([
      fetchCatalog("movie", "top", undefined, 4500),
      fetchCatalog("series", "top", undefined, 4500),
      fetchCatalog("movie", "imdbRating", undefined, 4500),
      fetchCatalog("series", "imdbRating", undefined, 4500),
    ]);

    const mapList = (list: CinemetaMeta[], kind: "movie" | "series") =>
      list
        .slice(0, 16)
        .map((m) => mapSummary(m, kind))
        .filter((x): x is MediaSummaryItem => x !== null);

    const popMovies = mapList(topMovies, "movie");
    const popSeries = mapList(topSeries, "series");
    const topRatedMovies = mapList(ratedMovies, "movie");
    const topRatedSeries = mapList(ratedSeries, "series");

    // Interleave shelves so the first visible cards of every shelf resolve posters first,
    // backed by persistent poster cache + strict time budget so getHomeFeed never times out.
    const uniqueByKey = new Map<string, MediaSummaryItem>();
    const shelves = [popMovies, popSeries, topRatedMovies, topRatedSeries];
    const maxLen = Math.max(...shelves.map((s) => s.length));
    for (let i = 0; i < maxLen; i += 1) {
      for (const shelf of shelves) {
        const item = shelf[i];
        if (item && !uniqueByKey.has(item.nativeId)) {
          uniqueByKey.set(item.nativeId, item);
        }
      }
    }
    const uniqueItems = Array.from(uniqueByKey.values());
    await fillMissingPosters(uniqueItems, startedAt + 7500);
    const posterMap = new Map<string, string>();
    for (const item of uniqueItems) {
      if (item.poster) posterMap.set(item.nativeId, item.poster);
    }
    const attachPosters = (list: MediaSummaryItem[]) =>
      list.map((it) => ({ ...it, poster: it.poster ?? posterMap.get(it.nativeId) }));

    const sections = [];
    const s1 = attachPosters(popMovies);
    if (s1.length > 0) {
      sections.push({
        id: "titles-popular-movies",
        title: titles.popularMovies,
        layout: "poster",
        items: s1,
      });
    }
    const s2 = attachPosters(popSeries);
    if (s2.length > 0) {
      sections.push({
        id: "titles-popular-series",
        title: titles.popularSeries,
        layout: "poster",
        items: s2,
      });
    }
    const s3 = attachPosters(topRatedMovies);
    if (s3.length > 0) {
      sections.push({
        id: "titles-top-rated-movies",
        title: titles.topRatedMovies,
        layout: "poster",
        items: s3,
      });
    }
    const s4 = attachPosters(topRatedSeries);
    if (s4.length > 0) {
      sections.push({
        id: "titles-top-rated-series",
        title: titles.topRatedSeries,
        layout: "poster",
        items: s4,
      });
    }
    return { sections };
  },

  async search(query: string, page = 1) {
    const q = String(query ?? "").trim();
    if (!q || page > 1) {
      return { items: [], hasMore: false };
    }
    const encoded = `search=${encodeURIComponent(q)}`;
    const [imdbHits, movies, series] = await Promise.all([
      fetchImdbSuggestByQuery(q),
      fetchCatalog("movie", "top", encoded),
      fetchCatalog("series", "top", encoded),
    ]);

    const seen = new Set<string>();
    const items: MediaSummaryItem[] = [];

    for (const hit of imdbHits) {
      const imdbId = String(hit.id ?? "").trim();
      const title = String(hit.l ?? "").trim();
      if (!imdbId.startsWith("tt") || !title) continue;
      const qid = String(hit.qid ?? hit.q ?? "").toLowerCase();
      if (qid.includes("game") || qid.includes("podcast") || qid.includes("music")) continue;
      const mediaType: "movie" | "series" =
        qid.includes("series") || qid.includes("tv") ? "series" : "movie";
      if (seen.has(imdbId)) continue;
      seen.add(imdbId);
      items.push({
        nativeId: toNativeId(mediaType, imdbId),
        type: mediaType,
        isAnime: false,
        title,
        year: typeof hit.y === "number" ? hit.y : undefined,
        poster: cleanImageUrl(hit.i?.imageUrl),
      });
    }

    const maxLen = Math.max(movies.length, series.length);
    for (let i = 0; i < maxLen && items.length < 30; i += 1) {
      const m = movies[i];
      if (m) {
        const mapped = mapSummary(m, "movie");
        if (mapped) {
          const { imdbId } = parseNativeId(mapped.nativeId);
          if (!seen.has(imdbId)) {
            seen.add(imdbId);
            items.push(mapped);
          }
        }
      }
      const s = series[i];
      if (s) {
        const mapped = mapSummary(s, "series");
        if (mapped) {
          const { imdbId } = parseNativeId(mapped.nativeId);
          if (!seen.has(imdbId)) {
            seen.add(imdbId);
            items.push(mapped);
          }
        }
      }
    }

    await fillMissingPosters(items.slice(0, 18), Date.now() + 3500);
    return { items: items.slice(0, 30), hasMore: false };
  },

  async getDetails(nativeId: string) {
    const { type, imdbId } = parseNativeId(nativeId);
    const [cinemetaRes, localized, tvmaze] = await Promise.all([
      fetchJson<{ meta?: CinemetaMeta }>(
        `${CINEMETA_BASE}/meta/${type}/${encodeURIComponent(imdbId)}.json`,
      ),
      getOptionalTmdbDetails(imdbId, type),
      type === "series" ? fetchTvMazeEnrichment(imdbId) : Promise.resolve(null),
    ]);
    const meta = cinemetaRes?.meta;
    if (!meta && !tvmaze && !localized) {
      throw new Error(`Title not found in Cinemeta: ${nativeId}`);
    }

    let poster = localized?.poster ?? cleanImageUrl(meta?.poster) ?? tvmaze?.poster;
    if (!poster) {
      poster = await fetchImdbPoster(imdbId);
    }
    const backdrop = localized?.backdrop ?? cleanImageUrl(meta?.background) ?? tvmaze?.backdrop;

    const episodes =
      type === "series"
        ? (() => {
            const rawVideos = Array.isArray(meta?.videos) ? meta.videos : [];
            const mapped = rawVideos
              .map((v, idx) => {
                const season = parsePositiveInt(v.season);
                const episode = parsePositiveInt(v.episode ?? v.number ?? idx + 1);
                if (!season || !episode) return null;
                const tvmEp = tvmaze?.episodes.get(`${season}:${episode}`);
                return {
                  streamId: `${type}:${imdbId}:${season}:${episode}`,
                  season,
                  episode,
                  title: (v.title || v.name || tvmEp?.title || "").trim() || undefined,
                  overview: (v.overview || v.description || tvmEp?.overview || "").trim() || undefined,
                  thumbnail: cleanImageUrl(v.thumbnail) ?? tvmEp?.thumbnail,
                  airDate: formatAirDate(v.released ?? v.firstAired) ?? tvmEp?.airDate,
                  tags: [],
                };
              })
              .filter((x): x is NonNullable<typeof x> => x !== null)
              .sort((a, b) => a.season - b.season || a.episode - b.episode);

            if (mapped.length > 0) return mapped;
            if (tvmaze && tvmaze.episodes.size > 0) {
              return Array.from(tvmaze.episodes.entries())
                .map(([key, ep]) => {
                  const [sStr, eStr] = key.split(":");
                  const season = Number(sStr);
                  const episode = Number(eStr);
                  return {
                    streamId: `${type}:${imdbId}:${season}:${episode}`,
                    season,
                    episode,
                    title: ep.title,
                    overview: ep.overview,
                    thumbnail: ep.thumbnail,
                    airDate: ep.airDate,
                    tags: [],
                  };
                })
                .sort((a, b) => a.season - b.season || a.episode - b.episode);
            }
            return [];
          })()
        : [
            {
              streamId: `movie:${imdbId}`,
              season: 1,
              episode: 1,
              title: localized?.title || meta?.name || imdbId,
              airDate: formatAirDate(meta?.releaseInfo),
              tags: [],
            },
          ];

    return {
      nativeId: toNativeId(type, imdbId),
      type,
      isAnime: false,
      title: localized?.title || meta?.name || imdbId,
      originalTitle: meta?.name || undefined,
      year: meta ? parseYear(meta) : undefined,
      synopsis: localized?.synopsis || meta?.description || tvmaze?.synopsis || undefined,
      poster,
      backdrop,
      genres: Array.isArray(meta?.genres) ? meta.genres : [],
      rating: meta ? parseRating(meta.imdbRating) : undefined,
      status: meta?.status || undefined,
      externalIds: {
        imdb: imdbId.startsWith("tt") ? imdbId : undefined,
        tmdb: localized?.tmdbId ?? parsePositiveInt(meta?.moviedb_id),
        tvdb: parsePositiveInt(meta?.tvdb_id),
      },
      episodes,
      relations: [],
    };
  },

  async getStreams() {
    // Catalog-only built-in provider; streams are resolved via cross-source discovery or linked plugins.
    return { streams: [] };
  },
});
