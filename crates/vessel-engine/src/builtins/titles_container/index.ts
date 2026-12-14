import { definePlugin, http, storage } from "vessel";

const CINEMETA_BASE = "https://v3-cinemeta.strem.io";
const TMDB_BASE = "https://api.themoviedb.org/3";

interface CinemetaMeta {
  id?: string;
  imdb_id?: string;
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
  season?: number;
  episode?: number;
  number?: number;
  overview?: string;
  description?: string;
  thumbnail?: string;
  released?: string;
  firstAired?: string;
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

function mapSummary(meta: CinemetaMeta, fallbackType: "movie" | "series") {
  const imdbId = String(meta.imdb_id ?? meta.id ?? "").trim();
  if (!imdbId) return null;
  const mediaType = toMediaType(meta.type ?? fallbackType);
  return {
    nativeId: toNativeId(mediaType, imdbId),
    type: mediaType,
    isAnime: false,
    title: String(meta.name ?? imdbId).trim(),
    year: parseYear(meta),
    poster: meta.poster || undefined,
    rating: parseRating(meta.imdbRating),
  };
}

async function fetchJson<T>(url: string): Promise<T | null> {
  try {
    const res = await http.get(url, {
      headers: { Accept: "application/json" },
    });
    if (res.status < 200 || res.status >= 300) return null;
    return JSON.parse(res.body) as T;
  } catch (err) {
    if (String(err).includes("VesselDomainBlockedError")) throw err;
    return null;
  }
}

async function fetchCatalog(
  kind: "movie" | "series",
  catalogId: string,
  extra?: string,
): Promise<CinemetaMeta[]> {
  const path = extra
    ? `${CINEMETA_BASE}/catalog/${kind}/${catalogId}/${extra}.json`
    : `${CINEMETA_BASE}/catalog/${kind}/${catalogId}.json`;
  const data = await fetchJson<{ metas?: CinemetaMeta[] }>(path);
  return Array.isArray(data?.metas) ? data.metas : [];
}

async function getOptionalTmdbLocalization(
  imdbId: string,
  mediaType: "movie" | "series",
): Promise<{ title?: string; synopsis?: string; tmdbId?: number } | null> {
  const apiKey = String((await storage.get("setting:tmdbApiKey")) ?? "").trim();
  if (!apiKey) return null;
  const lang = String((await storage.get("setting:language")) ?? "tr-TR").trim() || "tr-TR";
  const url = `${TMDB_BASE}/find/${encodeURIComponent(imdbId)}?api_key=${encodeURIComponent(apiKey)}&external_source=imdb_id&language=${encodeURIComponent(lang)}`;
  const data = await fetchJson<{
    movie_results?: Array<{ id?: number; title?: string; overview?: string }>;
    tv_results?: Array<{ id?: number; name?: string; overview?: string }>;
  }>(url);
  if (!data) return null;
  if (mediaType === "movie" && data.movie_results && data.movie_results.length > 0) {
    const first = data.movie_results[0];
    return {
      title: first?.title || undefined,
      synopsis: first?.overview || undefined,
      tmdbId: typeof first?.id === "number" && first.id > 0 ? first.id : undefined,
    };
  }
  if (mediaType === "series" && data.tv_results && data.tv_results.length > 0) {
    const first = data.tv_results[0];
    return {
      title: first?.name || undefined,
      synopsis: first?.overview || undefined,
      tmdbId: typeof first?.id === "number" && first.id > 0 ? first.id : undefined,
    };
  }
  return null;
}

export default definePlugin({
  async getHomeFeed() {
    const [topMovies, topSeries, ratedMovies, ratedSeries] = await Promise.all([
      fetchCatalog("movie", "top"),
      fetchCatalog("series", "top"),
      fetchCatalog("movie", "imdbRating"),
      fetchCatalog("series", "imdbRating"),
    ]);

    const sections = [];
    const mapList = (list: CinemetaMeta[], kind: "movie" | "series") =>
      list
        .slice(0, 24)
        .map((m) => mapSummary(m, kind))
        .filter((x): x is NonNullable<typeof x> => x !== null);

    const popMovies = mapList(topMovies, "movie");
    if (popMovies.length > 0) {
      sections.push({
        id: "titles-popular-movies",
        title: "Popüler Filmler",
        layout: "carousel",
        items: popMovies,
      });
    }
    const popSeries = mapList(topSeries, "series");
    if (popSeries.length > 0) {
      sections.push({
        id: "titles-popular-series",
        title: "Popüler Diziler",
        layout: "carousel",
        items: popSeries,
      });
    }
    const topRatedMovies = mapList(ratedMovies, "movie");
    if (topRatedMovies.length > 0) {
      sections.push({
        id: "titles-top-rated-movies",
        title: "En Yüksek Puanlı Filmler",
        layout: "carousel",
        items: topRatedMovies,
      });
    }
    const topRatedSeries = mapList(ratedSeries, "series");
    if (topRatedSeries.length > 0) {
      sections.push({
        id: "titles-top-rated-series",
        title: "En Yüksek Puanlı Diziler",
        layout: "carousel",
        items: topRatedSeries,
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
    const [movies, series] = await Promise.all([
      fetchCatalog("movie", "top", encoded),
      fetchCatalog("series", "top", encoded),
    ]);

    const items = [];
    const maxLen = Math.max(movies.length, series.length);
    for (let i = 0; i < maxLen && items.length < 40; i += 1) {
      const m = movies[i];
      if (m) {
        const mapped = mapSummary(m, "movie");
        if (mapped) items.push(mapped);
      }
      const s = series[i];
      if (s) {
        const mapped = mapSummary(s, "series");
        if (mapped) items.push(mapped);
      }
    }
    return { items, hasMore: false };
  },

  async getDetails(nativeId: string) {
    const { type, imdbId } = parseNativeId(nativeId);
    const data = await fetchJson<{ meta?: CinemetaMeta }>(
      `${CINEMETA_BASE}/meta/${type}/${encodeURIComponent(imdbId)}.json`,
    );
    const meta = data?.meta;
    if (!meta) {
      throw new Error(`Title not found in Cinemeta: ${nativeId}`);
    }

    const localized = await getOptionalTmdbLocalization(imdbId, type);
    const episodes =
      type === "series" && Array.isArray(meta.videos)
        ? meta.videos
            .filter((v) => typeof v.season === "number" && v.season > 0)
            .map((v, idx) => {
              const season = Number(v.season ?? 1);
              const episode = Number(v.episode ?? v.number ?? idx + 1);
              return {
                streamId: `${type}:${imdbId}:${season}:${episode}`,
                season,
                episode,
                title: v.title || v.name || undefined,
                overview: v.overview || v.description || undefined,
                thumbnail: v.thumbnail || undefined,
                airDate: formatAirDate(v.released ?? v.firstAired),
                tags: [],
              };
            })
            .sort((a, b) => (a.season - b.season) || (a.episode - b.episode))
        : type === "movie"
          ? [
              {
                streamId: `movie:${imdbId}`,
                season: 1,
                episode: 1,
                title: localized?.title || meta.name || imdbId,
                airDate: formatAirDate(meta.releaseInfo),
                tags: [],
              },
            ]
          : [];

    return {
      nativeId: toNativeId(type, imdbId),
      type,
      isAnime: false,
      title: localized?.title || meta.name || imdbId,
      originalTitle: meta.name || undefined,
      year: parseYear(meta),
      synopsis: localized?.synopsis || meta.description || undefined,
      poster: meta.poster || undefined,
      backdrop: meta.background || undefined,
      genres: Array.isArray(meta.genres) ? meta.genres : [],
      rating: parseRating(meta.imdbRating),
      status: meta.status || undefined,
      externalIds: {
        imdb: imdbId.startsWith("tt") ? imdbId : undefined,
        tmdb: localized?.tmdbId,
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
