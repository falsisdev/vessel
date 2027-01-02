//! Metadata HTTP clients (AniList GraphQL, TMDB v3, keyless Cinemeta fallback) & fuzzy matching.

use std::collections::{BTreeMap, BTreeSet};
use std::time::Duration;

use scraper::{Html, Selector};
use serde::{Deserialize, Serialize};
use vessel_domain::{
    ContentRating, Episode, ExternalIds, MediaDetail, MediaSummary, MediaType, VesselError,
    VesselResult,
};

use crate::coordinates::{CanonicalEpisodeMeta, SeasonSpan, season_episode_to_absolute};
use crate::merge::{CanonicalMetadata, canonical_id_from_external_ids};

/// Minimum similarity confidence required for heuristic matching without explicit `ExternalIds`.
pub const MIN_MATCH_CONFIDENCE: f32 = 0.65;

const METADATA_TIMEOUT: Duration = Duration::from_secs(10);

/// Configurable upstream metadata API base URLs (overridable in tests).
#[derive(Debug, Clone)]
pub struct MetaEndpoints {
    pub anilist_graphql: String,
    pub tmdb_api_base: String,
    pub tmdb_image_base: String,
    pub cinemeta_base: String,
    pub jikan_base: String,
    pub kitsu_base: String,
    pub simkl_base: String,
    pub imdb_suggest_base: String,
}

impl Default for MetaEndpoints {
    fn default() -> Self {
        Self {
            anilist_graphql: "https://graphql.anilist.co".into(),
            tmdb_api_base: "https://api.themoviedb.org/3".into(),
            tmdb_image_base: "https://image.tmdb.org/t/p".into(),
            cinemeta_base: "https://v3-cinemeta.strem.io".into(),
            jikan_base: "https://api.jikan.moe/v4".into(),
            kitsu_base: "https://kitsu.io/api/edge".into(),
            simkl_base: "https://api.simkl.com".into(),
            imdb_suggest_base: "https://v3.sg.media-imdb.com/suggestion".into(),
        }
    }
}

/// Filter selecting which metadata database(s) interactive Fix Match search queries.
#[derive(Debug, Clone, Copy, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "snake_case")]
pub enum MetadataProviderFilter {
    #[default]
    All,
    Tmdb,
    Imdb,
    Simkl,
    Anilist,
    Mal,
    Kitsu,
}

/// Interactive search result shown in the Fix Match picker across providers.
#[derive(Debug, Clone, PartialEq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct MetadataSearchHit {
    pub canonical_id: String,
    pub provider: String,
    pub title: String,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub original_title: Option<String>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub year: Option<u16>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub media_type: Option<String>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub poster: Option<String>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub synopsis: Option<String>,
    pub external_ids: ExternalIds,
}

/// Combined search hits and non-fatal provider guidance notes (e.g. missing optional API keys).
#[derive(Debug, Clone, Default, PartialEq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct MetadataSearchResponse {
    pub hits: Vec<MetadataSearchHit>,
    #[serde(default)]
    pub notes: Vec<String>,
}

fn clean_search_title(input: &str) -> String {
    let mut s = input.trim().to_string();
    // Strip trailing/inline bracketed and parenthesized annotations such as [TR], (2024), (Dub).
    for (open, close) in [('(', ')'), ('[', ']')] {
        while let Some(start) = s.find(open) {
            let Some(end_rel) = s[start..].find(close) else {
                break;
            };
            let inner = &s[start + 1..start + end_rel];
            let inner_lc = inner.trim().to_ascii_lowercase();
            let is_noise = inner_lc.len() <= 4 && inner_lc.chars().all(|c| c.is_ascii_digit())
                || [
                    "tr", "en", "sub", "dub", "dublaj", "altyazi", "altyazı", "hd", "fhd", "1080p",
                    "720p", "4k", "tv", "ova",
                ]
                .iter()
                .any(|tag| inner_lc.contains(tag));
            if is_noise || start > 0 {
                s.replace_range(start..=start + end_rel, " ");
            } else {
                break;
            }
        }
    }

    let noise_words = [
        "1080p",
        "720p",
        "480p",
        "2160p",
        "4k",
        "hdr",
        "bluray",
        "webrip",
        "web-dl",
        "türkçe",
        "turkce",
        "dublaj",
        "altyazı",
        "altyazi",
        "altyazılı",
        "izle",
        "sezon",
        "season",
        "part",
        "cour",
    ];
    let tokens: Vec<&str> = s
        .split_whitespace()
        .filter(|tok| {
            let lc = tok
                .trim_matches(|c: char| !c.is_alphanumeric())
                .to_ascii_lowercase();
            !lc.is_empty() && !noise_words.contains(&lc.as_str())
        })
        .collect();
    let cleaned = tokens.join(" ");
    if cleaned.is_empty() {
        input.trim().to_owned()
    } else {
        cleaned
    }
}

fn encode_path_segment(input: &str) -> String {
    let mut out = String::with_capacity(input.len());
    for byte in input.as_bytes() {
        let ch = *byte as char;
        if ch.is_ascii_alphanumeric() || matches!(ch, '-' | '_' | '.' | '~') {
            out.push(ch);
        } else {
            out.push_str(&format!("%{:02X}", byte));
        }
    }
    out
}

fn normalize_tokens(input: &str) -> BTreeSet<String> {
    input
        .to_ascii_lowercase()
        .split(|c: char| !c.is_alphanumeric())
        .filter(|tok| !tok.is_empty())
        .map(str::to_owned)
        .collect()
}

/// Computes normalized token-overlap + year proximity confidence in `[0.0, 1.0]`.
pub fn title_match_confidence(
    query_title: &str,
    query_year: Option<u16>,
    candidate_titles: &[&str],
    candidate_year: Option<u16>,
) -> f32 {
    let cleaned_query = clean_search_title(query_title);
    let q_tokens_raw = normalize_tokens(query_title);
    let q_tokens_clean = normalize_tokens(&cleaned_query);
    if q_tokens_raw.is_empty() && q_tokens_clean.is_empty() {
        return 0.0;
    }

    let mut best_text_score = 0.0_f32;
    for candidate in candidate_titles {
        let c_tokens = normalize_tokens(candidate);
        if c_tokens.is_empty() {
            continue;
        }
        for q_tokens in [&q_tokens_raw, &q_tokens_clean] {
            if q_tokens.is_empty() {
                continue;
            }
            let intersection = q_tokens.intersection(&c_tokens).count() as f32;
            let union = q_tokens.union(&c_tokens).count() as f32;
            let jaccard = if union > 0.0 {
                intersection / union
            } else {
                0.0
            };
            best_text_score = best_text_score.max(jaccard);
            // Boost clean subset containment when query is slightly noisier or shorter than canonical title.
            if q_tokens.len() >= 2 && q_tokens.is_subset(&c_tokens) {
                let ratio = (q_tokens.len() as f32 / c_tokens.len() as f32).max(0.72);
                best_text_score = best_text_score.max(ratio);
            }
        }
    }

    match (query_year, candidate_year) {
        (Some(qy), Some(cy)) => {
            let diff = qy.abs_diff(cy);
            if diff <= 1 {
                (best_text_score + 0.15).min(1.0)
            } else if diff > 3 {
                (best_text_score - 0.30).max(0.0)
            } else {
                best_text_score
            }
        }
        _ => best_text_score,
    }
}

fn map_tmdb_lang(preferred_lang: &str) -> String {
    let clean = preferred_lang.trim().replace('_', "-");
    if clean.is_empty() || clean.eq_ignore_ascii_case("auto") {
        return "en-US".into();
    }
    if clean.contains('-') {
        let mut parts = clean.splitn(2, '-');
        let lang = parts.next().unwrap_or("en").to_ascii_lowercase();
        let region = parts.next().unwrap_or("").to_ascii_uppercase();
        if !lang.is_empty() && !region.is_empty() {
            return format!("{lang}-{region}");
        }
        return lang;
    }
    let lower = clean.to_ascii_lowercase();
    match lower.as_str() {
        "ar" => "ar-SA".into(),
        "de" => "de-DE".into(),
        "en" => "en-US".into(),
        "es" => "es-ES".into(),
        "fa" => "fa-IR".into(),
        "fr" => "fr-FR".into(),
        "he" | "iw" => "he-IL".into(),
        "hi" => "hi-IN".into(),
        "id" => "id-ID".into(),
        "it" => "it-IT".into(),
        "ja" => "ja-JP".into(),
        "ko" => "ko-KR".into(),
        "nl" => "nl-NL".into(),
        "pl" => "pl-PL".into(),
        "pt" => "pt-BR".into(),
        "ro" => "ro-RO".into(),
        "ru" => "ru-RU".into(),
        "sv" => "sv-SE".into(),
        "th" => "th-TH".into(),
        "tr" => "tr-TR".into(),
        "uk" => "uk-UA".into(),
        "vi" => "vi-VN".into(),
        "zh" => "zh-CN".into(),
        _ if lower.len() == 2 && lower.chars().all(|c| c.is_ascii_alphabetic()) => lower,
        _ => "en-US".into(),
    }
}

#[derive(Serialize)]
struct AniListRequest {
    query: &'static str,
    variables: serde_json::Value,
}

#[derive(Deserialize)]
struct AniListResponse {
    data: Option<AniListData>,
}

#[derive(Deserialize)]
struct AniListData {
    #[serde(rename = "Media")]
    media: Option<AniListMedia>,
    #[serde(rename = "Page")]
    page: Option<AniListPage>,
}

#[derive(Deserialize)]
struct AniListPage {
    #[serde(default)]
    media: Vec<AniListMedia>,
}

fn youtube_watch_url(id_or_url: &str) -> Option<String> {
    let trimmed = id_or_url.trim();
    if trimmed.is_empty() {
        return None;
    }
    if trimmed.starts_with("http://") || trimmed.starts_with("https://") {
        return Some(trimmed.to_owned());
    }
    if trimmed
        .chars()
        .all(|c| c.is_ascii_alphanumeric() || c == '-' || c == '_')
        && (6..=20).contains(&trimmed.len())
    {
        return Some(format!("https://www.youtube.com/watch?v={trimmed}"));
    }
    None
}

#[derive(Deserialize)]
#[serde(rename_all = "camelCase")]
struct AniListMedia {
    id: u64,
    id_mal: Option<u64>,
    title: Option<AniListTitle>,
    description: Option<String>,
    season_year: Option<u16>,
    average_score: Option<f32>,
    genres: Option<Vec<String>>,
    cover_image: Option<AniListCover>,
    banner_image: Option<String>,
    episodes: Option<u32>,
    trailer: Option<AniListTrailer>,
}

#[derive(Deserialize)]
struct AniListTrailer {
    id: Option<String>,
    site: Option<String>,
}

#[derive(Deserialize)]
struct AniListTitle {
    romaji: Option<String>,
    english: Option<String>,
    native: Option<String>,
}

#[derive(Deserialize)]
#[serde(rename_all = "camelCase")]
struct AniListCover {
    extra_large: Option<String>,
    large: Option<String>,
}

const ANILIST_BY_ID_QUERY: &str = r#"
query ($id: Int!) {
  Media(id: $id, type: ANIME) {
    id
    idMal
    title { romaji english native }
    description(asHtml: false)
    seasonYear
    averageScore
    genres
    coverImage { extraLarge large }
    bannerImage
    episodes
    trailer { id site }
  }
}
"#;

const ANILIST_SEARCH_QUERY: &str = r#"
query ($search: String!) {
  Page(page: 1, perPage: 8) {
    media(search: $search, type: ANIME, sort: [SEARCH_MATCH, POPULARITY_DESC]) {
      id
      idMal
      title { romaji english native }
      description(asHtml: false)
      seasonYear
      averageScore
      genres
      coverImage { extraLarge large }
      bannerImage
      episodes
      trailer { id site }
    }
  }
}
"#;

fn anilist_to_canonical(media: AniListMedia) -> CanonicalMetadata {
    let title_obj = media.title.as_ref();
    let title = title_obj
        .and_then(|t| t.english.clone().or_else(|| t.romaji.clone()))
        .unwrap_or_else(|| format!("AniList #{}", media.id));
    let original_title = title_obj.and_then(|t| t.native.clone().or_else(|| t.romaji.clone()));
    let poster = media
        .cover_image
        .as_ref()
        .and_then(|c| c.extra_large.clone().or_else(|| c.large.clone()));
    let trailer_url = media.trailer.and_then(|t| {
        if t.site
            .as_deref()
            .is_some_and(|s| s.eq_ignore_ascii_case("youtube"))
        {
            t.id.as_deref().and_then(youtube_watch_url)
        } else {
            None
        }
    });
    let external_ids = ExternalIds {
        anilist: Some(media.id),
        mal: media.id_mal,
        ..ExternalIds::default()
    };
    let season_spans = media
        .episodes
        .filter(|count| *count > 0)
        .map(|count| {
            vec![SeasonSpan {
                season: 1,
                episode_count: count,
            }]
        })
        .unwrap_or_default();

    CanonicalMetadata {
        canonical_id: format!("anilist:{}", media.id),
        external_ids,
        title,
        original_title,
        year: media.season_year,
        synopsis: media.description,
        synopsis_lang: Some("en".into()),
        poster,
        backdrop: media.banner_image,
        logo: None,
        trailer_url,
        genres: media.genres.unwrap_or_default(),
        rating: media.average_score.map(|s| s / 10.0),
        season_spans,
        episodes: Vec::new(),
    }
}

#[derive(Deserialize)]
struct TmdbDetail {
    id: u64,
    title: Option<String>,
    name: Option<String>,
    original_title: Option<String>,
    original_name: Option<String>,
    overview: Option<String>,
    poster_path: Option<String>,
    backdrop_path: Option<String>,
    vote_average: Option<f32>,
    release_date: Option<String>,
    first_air_date: Option<String>,
    #[serde(default)]
    genres: Vec<TmdbGenre>,
    #[serde(default)]
    seasons: Vec<TmdbSeason>,
    external_ids: Option<TmdbExternalIds>,
    videos: Option<TmdbVideoList>,
    images: Option<TmdbImageList>,
}

#[derive(Deserialize)]
struct TmdbImageList {
    #[serde(default)]
    logos: Vec<TmdbImage>,
}

#[derive(Deserialize)]
struct TmdbImage {
    file_path: Option<String>,
    iso_639_1: Option<String>,
    vote_average: Option<f32>,
    vote_count: Option<u32>,
    width: Option<u32>,
}

fn pick_best_tmdb_logo(logos: &[TmdbImage], base_lang: &str, image_base: &str) -> Option<String> {
    let mut best: Option<(i64, String)> = None;
    for img in logos {
        let Some(raw_path) = img.file_path.as_deref() else {
            continue;
        };
        let path = raw_path.trim();
        if path.is_empty() || !path.starts_with('/') {
            continue;
        }
        let lang_score: i64 = match img.iso_639_1.as_deref().map(str::trim) {
            Some(l) if l.eq_ignore_ascii_case(base_lang) => 300,
            Some(l) if l.eq_ignore_ascii_case("en") => 200,
            None | Some("") => 100,
            Some(_) => 10,
        };
        let path_lc = path.to_ascii_lowercase();
        let format_score: i64 = if path_lc.ends_with(".png") {
            40
        } else if path_lc.ends_with(".webp") {
            25
        } else {
            0
        };
        let vote_score = (img.vote_average.unwrap_or(0.0) * 5.0) as i64;
        let count_score = img.vote_count.unwrap_or(0).min(20) as i64;
        let width_bonus = match img.width.unwrap_or(0) {
            w if w >= 500 => 15,
            w if w >= 300 => 8,
            _ => 0,
        };
        let total = lang_score + format_score + vote_score + count_score + width_bonus;
        let size = if path_lc.ends_with(".svg") {
            "original"
        } else {
            "w500"
        };
        let url = format!("{image_base}/{size}{path}");
        if best.as_ref().is_none_or(|(score, _)| total > *score) {
            best = Some((total, url));
        }
    }
    best.map(|(_, url)| url)
}

#[derive(Deserialize)]
struct TmdbVideoList {
    #[serde(default)]
    results: Vec<TmdbVideo>,
}

#[derive(Deserialize)]
struct TmdbVideo {
    key: Option<String>,
    site: Option<String>,
    #[serde(rename = "type")]
    kind: Option<String>,
    official: Option<bool>,
    iso_639_1: Option<String>,
}

#[derive(Deserialize)]
struct TmdbGenre {
    name: String,
}

#[derive(Deserialize)]
struct TmdbSeason {
    #[serde(default)]
    season_number: i32,
    #[serde(default)]
    episode_count: i32,
}

#[derive(Deserialize)]
struct TmdbExternalIds {
    imdb_id: Option<String>,
    tvdb_id: Option<serde_json::Value>,
}

#[derive(Deserialize)]
struct TmdbSearchResponse {
    #[serde(default)]
    results: Vec<TmdbSearchItem>,
}

#[derive(Deserialize)]
struct TmdbSearchItem {
    id: u64,
    media_type: Option<String>,
    title: Option<String>,
    name: Option<String>,
    original_title: Option<String>,
    original_name: Option<String>,
    overview: Option<String>,
    poster_path: Option<String>,
    release_date: Option<String>,
    first_air_date: Option<String>,
}

#[derive(Deserialize)]
struct JikanListResponse {
    #[serde(default)]
    data: Vec<JikanAnime>,
}

#[derive(Deserialize)]
struct JikanSingleResponse {
    data: Option<JikanAnime>,
}

#[derive(Deserialize)]
struct JikanAnime {
    mal_id: u64,
    title: Option<String>,
    title_english: Option<String>,
    title_japanese: Option<String>,
    synopsis: Option<String>,
    year: Option<u16>,
    score: Option<f32>,
    episodes: Option<u32>,
    aired: Option<JikanAired>,
    images: Option<JikanImages>,
    trailer: Option<JikanTrailer>,
    #[serde(default)]
    genres: Vec<JikanNamed>,
}

#[derive(Deserialize)]
struct JikanTrailer {
    youtube_id: Option<String>,
    url: Option<String>,
}

#[derive(Deserialize)]
struct JikanAired {
    from: Option<String>,
}

#[derive(Deserialize)]
struct JikanImages {
    jpg: Option<JikanImageSet>,
    webp: Option<JikanImageSet>,
}

#[derive(Deserialize)]
struct JikanImageSet {
    large_image_url: Option<String>,
    image_url: Option<String>,
}

#[derive(Deserialize)]
struct JikanNamed {
    name: String,
}

#[derive(Deserialize)]
struct KitsuListResponse {
    #[serde(default)]
    data: Vec<KitsuItem>,
}

#[derive(Deserialize)]
struct KitsuSingleResponse {
    data: Option<KitsuItem>,
}

#[derive(Deserialize)]
struct KitsuItem {
    id: String,
    attributes: KitsuAttributes,
}

#[derive(Deserialize)]
#[serde(rename_all = "camelCase")]
struct KitsuAttributes {
    canonical_title: Option<String>,
    #[serde(default)]
    titles: BTreeMap<String, Option<String>>,
    synopsis: Option<String>,
    start_date: Option<String>,
    average_rating: Option<String>,
    episode_count: Option<u32>,
    poster_image: Option<KitsuImage>,
    cover_image: Option<KitsuImage>,
    youtube_video_id: Option<String>,
}

#[derive(Deserialize)]
struct KitsuImage {
    large: Option<String>,
    medium: Option<String>,
    original: Option<String>,
}

#[derive(Deserialize)]
struct ImdbSuggestEnvelope {
    #[serde(default)]
    d: Vec<ImdbSuggestItem>,
}

#[derive(Deserialize)]
struct ImdbSuggestItem {
    id: String,
    l: Option<String>,
    q: Option<String>,
    qid: Option<String>,
    y: Option<u16>,
    i: Option<ImdbSuggestImg>,
}

#[derive(Deserialize)]
struct ImdbSuggestImg {
    #[serde(rename = "imageUrl")]
    image_url: Option<String>,
}

#[derive(Deserialize)]
struct SimklSearchItem {
    title: Option<String>,
    year: Option<u16>,
    poster: Option<String>,
    #[serde(rename = "type")]
    kind: Option<String>,
    ids: Option<SimklIds>,
}

#[derive(Deserialize)]
struct SimklIds {
    simkl: Option<u64>,
    simkl_id: Option<u64>,
    imdb: Option<String>,
    tmdb: Option<serde_json::Value>,
    mal: Option<serde_json::Value>,
    anilist: Option<serde_json::Value>,
    kitsu: Option<serde_json::Value>,
}

#[derive(Deserialize)]
struct SimklDetail {
    title: Option<String>,
    en_title: Option<String>,
    year: Option<u16>,
    overview: Option<String>,
    poster: Option<String>,
    fanart: Option<String>,
    total_episodes: Option<u32>,
    #[serde(default)]
    genres: Vec<String>,
    ratings: Option<SimklRatings>,
    ids: Option<SimklIds>,
}

#[derive(Deserialize)]
struct SimklRatings {
    simkl: Option<SimklRatingScore>,
}

#[derive(Deserialize)]
struct SimklRatingScore {
    rating: Option<f32>,
}

#[derive(Deserialize)]
struct TmdbSeasonDetail {
    #[serde(default)]
    episodes: Vec<TmdbEpisode>,
}

#[derive(Deserialize)]
struct TmdbEpisode {
    episode_number: u32,
    name: Option<String>,
    overview: Option<String>,
    still_path: Option<String>,
    air_date: Option<String>,
}

#[derive(Deserialize)]
struct CinemetaMetaEnvelope {
    meta: Option<CinemetaMeta>,
}

#[derive(Deserialize)]
struct CinemetaCatalogEnvelope {
    #[serde(default)]
    metas: Vec<CinemetaMeta>,
}

#[derive(Deserialize)]
#[serde(rename_all = "camelCase")]
struct CinemetaMeta {
    id: String,
    name: Option<String>,
    description: Option<String>,
    poster: Option<String>,
    background: Option<String>,
    #[serde(default)]
    genres: Vec<String>,
    imdb_rating: Option<serde_json::Value>,
    release_info: Option<String>,
    year: Option<serde_json::Value>,
    #[serde(rename = "moviedb_id")]
    moviedb_id: Option<serde_json::Value>,
    #[serde(rename = "tvdb_id")]
    tvdb_id: Option<serde_json::Value>,
    #[serde(default)]
    videos: Vec<CinemetaVideo>,
    #[serde(default)]
    trailers: Vec<CinemetaTrailer>,
    #[serde(default)]
    trailer_streams: Vec<CinemetaTrailerStream>,
}

#[derive(Deserialize)]
struct TmdbFindResponse {
    #[serde(default)]
    movie_results: Vec<TmdbFindItem>,
    #[serde(default)]
    tv_results: Vec<TmdbFindItem>,
}

#[derive(Deserialize)]
struct TmdbFindItem {
    id: u64,
}

#[derive(Deserialize)]
struct TvMazeShow {
    id: u64,
    summary: Option<String>,
    image: Option<TvMazeImage>,
    #[serde(default)]
    genres: Vec<String>,
    rating: Option<TvMazeRating>,
}

#[derive(Deserialize)]
struct TvMazeRating {
    average: Option<f32>,
}

#[derive(Deserialize)]
struct TvMazeImage {
    medium: Option<String>,
    original: Option<String>,
}

#[derive(Deserialize)]
struct TvMazeShowImage {
    #[serde(rename = "type")]
    kind: Option<String>,
    resolutions: Option<TvMazeImageResolutions>,
}

#[derive(Deserialize)]
struct TvMazeImageResolutions {
    original: Option<TvMazeImageUrl>,
    medium: Option<TvMazeImageUrl>,
}

#[derive(Deserialize)]
struct TvMazeImageUrl {
    url: Option<String>,
}

#[derive(Deserialize)]
struct TvMazeEpisode {
    season: Option<u32>,
    number: Option<u32>,
    name: Option<String>,
    summary: Option<String>,
    airdate: Option<String>,
    image: Option<TvMazeImage>,
}

/// Drops dead or unreachable external image hosts (e.g. `metahub.space` which fails TLS/reset
/// in many regions) so working fallbacks can fill poster, backdrop, and episode stills.
fn sanitize_external_image_url(raw: Option<String>) -> Option<String> {
    let trimmed = raw?.trim().to_owned();
    if trimmed.is_empty() {
        return None;
    }
    let lower = trimmed.to_ascii_lowercase();
    if lower.contains("metahub.space") {
        return None;
    }
    Some(trimmed)
}

pub(crate) fn apply_tmdb_auth(req: reqwest::RequestBuilder, api_key: &str) -> reqwest::RequestBuilder {
    let key = api_key.trim();
    if key.starts_with("eyJ") && key.contains('.') {
        req.bearer_auth(key)
    } else {
        req.query(&[("api_key", key)])
    }
}

fn sanitize_episode_thumbnail_url(raw: Option<String>) -> Option<String> {
    let trimmed = raw?.trim().to_owned();
    if trimmed.is_empty() {
        return None;
    }
    Some(trimmed)
}

fn strip_html_tags(raw: &str) -> String {
    let mut out = String::with_capacity(raw.len());
    let mut in_tag = false;
    for ch in raw.chars() {
        match ch {
            '<' => in_tag = true,
            '>' => in_tag = false,
            _ if !in_tag => out.push(ch),
            _ => {}
        }
    }
    out.replace("&amp;", "&")
        .replace("&quot;", "\"")
        .replace("&#39;", "'")
        .replace("&apos;", "'")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .split_whitespace()
        .collect::<Vec<_>>()
        .join(" ")
}

#[derive(Deserialize)]
struct CinemetaTrailer {
    source: Option<String>,
    #[serde(rename = "type")]
    kind: Option<String>,
}

#[derive(Deserialize)]
#[serde(rename_all = "camelCase")]
struct CinemetaTrailerStream {
    yt_id: Option<String>,
}

#[derive(Deserialize)]
#[serde(rename_all = "camelCase")]
struct CinemetaVideo {
    season: Option<serde_json::Value>,
    episode: Option<serde_json::Value>,
    number: Option<serde_json::Value>,
    name: Option<String>,
    title: Option<String>,
    overview: Option<String>,
    description: Option<String>,
    thumbnail: Option<String>,
    released: Option<String>,
}

#[derive(Deserialize)]
#[serde(rename_all = "camelCase")]
struct AniZipResponse {
    #[serde(default)]
    episodes: BTreeMap<String, AniZipEpisode>,
    mappings: Option<AniZipMappings>,
}

#[derive(Deserialize)]
#[serde(rename_all = "camelCase")]
struct AniZipMappings {
    imdb_id: Option<String>,
    themoviedb_id: Option<u64>,
    mal_id: Option<u64>,
}

#[derive(Deserialize)]
#[serde(rename_all = "camelCase")]
struct AniZipEpisode {
    season_number: Option<u32>,
    episode_number: Option<u32>,
    absolute_episode_number: Option<u32>,
    title: Option<BTreeMap<String, String>>,
    overview: Option<String>,
    image: Option<String>,
    air_date: Option<String>,
}

fn parse_year_prefix(s: Option<&str>) -> Option<u16> {
    s.and_then(|raw| raw.get(0..4)?.parse::<u16>().ok())
}

fn parse_cinemeta_year(meta: &CinemetaMeta) -> Option<u16> {
    if let Some(val) = &meta.year {
        if let Some(num) = val.as_u64() {
            return u16::try_from(num).ok();
        }
        if let Some(text) = val.as_str() {
            return parse_year_prefix(Some(text));
        }
    }
    parse_year_prefix(meta.release_info.as_deref())
}

fn json_val_to_u32(val: Option<&serde_json::Value>) -> Option<u32> {
    let v = val?;
    if let Some(u) = v.as_u64() {
        u32::try_from(u).ok()
    } else if let Some(s) = v.as_str() {
        s.trim().parse::<u32>().ok()
    } else {
        None
    }
}

fn json_val_to_u64(val: Option<&serde_json::Value>) -> Option<u64> {
    let v = val?;
    if let Some(u) = v.as_u64() {
        (u > 0).then_some(u)
    } else if let Some(s) = v.as_str() {
        s.trim().parse::<u64>().ok().filter(|&u| u > 0)
    } else {
        None
    }
}

fn json_val_to_f32(val: Option<&serde_json::Value>) -> Option<f32> {
    let v = val?;
    if let Some(f) = v.as_f64() {
        (f.is_finite() && f > 0.0).then_some(f as f32)
    } else if let Some(s) = v.as_str() {
        s.trim()
            .parse::<f32>()
            .ok()
            .filter(|f| f.is_finite() && *f > 0.0)
    } else {
        None
    }
}

fn cinemeta_to_canonical(meta: CinemetaMeta) -> CanonicalMetadata {
    let year = parse_cinemeta_year(&meta);
    let mut season_counts: BTreeMap<u32, u32> = BTreeMap::new();
    for video in &meta.videos {
        let s = json_val_to_u32(video.season.as_ref());
        let e = json_val_to_u32(video.episode.as_ref().or(video.number.as_ref()));
        if let (Some(season), Some(_ep)) = (s, e)
            && season > 0
        {
            *season_counts.entry(season).or_insert(0) += 1;
        }
    }
    let season_spans: Vec<SeasonSpan> = season_counts
        .into_iter()
        .map(|(season, episode_count)| SeasonSpan {
            season,
            episode_count,
        })
        .collect();
    let episodes: Vec<CanonicalEpisodeMeta> = meta
        .videos
        .into_iter()
        .filter_map(|video| {
            let season = json_val_to_u32(video.season.as_ref())?;
            let episode = json_val_to_u32(video.episode.as_ref().or(video.number.as_ref()))?;
            if season == 0 || episode == 0 {
                return None;
            }
            let title = video
                .title
                .or(video.name)
                .map(|t| t.trim().to_owned())
                .filter(|t| !t.is_empty());
            let overview = video
                .overview
                .or(video.description)
                .map(|o| o.trim().to_owned())
                .filter(|o| !o.is_empty());
            let thumbnail = sanitize_episode_thumbnail_url(video.thumbnail);
            let air_date = video
                .released
                .map(|d| d.trim().to_owned())
                .filter(|d| !d.is_empty());
            Some(CanonicalEpisodeMeta {
                season,
                episode,
                absolute_episode: season_episode_to_absolute(&season_spans, season, episode),
                title,
                overview,
                thumbnail,
                air_date,
            })
        })
        .collect();
    let imdb = meta.id.starts_with("tt").then(|| meta.id.clone());
    let tmdb = json_val_to_u64(meta.moviedb_id.as_ref());
    let tvdb = json_val_to_u64(meta.tvdb_id.as_ref());
    let rating = json_val_to_f32(meta.imdb_rating.as_ref());
    let trailer_url = meta
        .trailers
        .iter()
        .filter(|t| {
            t.kind
                .as_deref()
                .is_none_or(|k| k.eq_ignore_ascii_case("trailer"))
        })
        .find_map(|t| t.source.as_deref().and_then(youtube_watch_url))
        .or_else(|| {
            meta.trailers
                .iter()
                .find_map(|t| t.source.as_deref().and_then(youtube_watch_url))
        })
        .or_else(|| {
            meta.trailer_streams
                .iter()
                .find_map(|s| s.yt_id.as_deref().and_then(youtube_watch_url))
        });

    CanonicalMetadata {
        canonical_id: format!("imdb:{}", meta.id),
        external_ids: ExternalIds {
            imdb: imdb.clone(),
            tmdb,
            tvdb,
            ..ExternalIds::default()
        },
        title: meta.name.unwrap_or_else(|| meta.id.clone()),
        original_title: None,
        year,
        synopsis: meta.description,
        synopsis_lang: Some("en".into()),
        poster: sanitize_external_image_url(meta.poster),
        backdrop: sanitize_external_image_url(meta.background),
        logo: None,
        trailer_url,
        genres: meta.genres,
        rating,
        season_spans,
        episodes,
    }
}

/// HTTP metadata lookup client supporting AniList, TMDB, and keyless Cinemeta fallback.
#[derive(Debug, Clone)]
pub struct MetadataClients {
    http: reqwest::Client,
    endpoints: MetaEndpoints,
}

impl Default for MetadataClients {
    fn default() -> Self {
        Self::new(MetaEndpoints::default())
    }
}

impl MetadataClients {
    /// Creates a metadata client pointing at `endpoints`.
    pub fn new(endpoints: MetaEndpoints) -> Self {
        let http = vessel_domain::http_client_builder()
            .timeout(METADATA_TIMEOUT)
            .build()
            .expect("build metadata reqwest client");
        Self { http, endpoints }
    }

    /// Borrows the configured metadata upstream endpoints.
    pub fn endpoints(&self) -> &MetaEndpoints {
        &self.endpoints
    }

    /// Resolves canonical metadata via exact IDs first, then safe confidence-scored search.
    pub async fn resolve_for_detail(
        &self,
        detail: &MediaDetail,
        preferred_lang: &str,
        tmdb_api_key: Option<&str>,
    ) -> VesselResult<Option<CanonicalMetadata>> {
        self.resolve_for_detail_with_keys(detail, preferred_lang, tmdb_api_key, None)
            .await
    }

    /// Resolves canonical metadata with optional TMDB API key and optional Simkl Client ID.
    /// Individual provider errors degrade gracefully to subsequent fallbacks rather than aborting enrichment.
    pub async fn resolve_for_detail_with_keys(
        &self,
        detail: &MediaDetail,
        preferred_lang: &str,
        tmdb_api_key: Option<&str>,
        simkl_client_id: Option<&str>,
    ) -> VesselResult<Option<CanonicalMetadata>> {
        if let Some(anilist_id) = detail.external_ids.anilist
            && let Ok(Some(mut meta)) = self.fetch_anilist_by_id(anilist_id).await
        {
            self.enrich_anime_episodes_by(
                "anilist_id",
                anilist_id,
                preferred_lang,
                tmdb_api_key,
                &mut meta,
            )
            .await;
            self.fill_missing_trailer(detail.media_type, preferred_lang, tmdb_api_key, &mut meta)
                .await;
            return Ok(Some(meta));
        }

        if let Some(mal_id) = detail.external_ids.mal
            && let Ok(Some(mut meta)) = self.fetch_mal_by_id(mal_id).await
        {
            self.enrich_anime_episodes_by(
                "mal_id",
                mal_id,
                preferred_lang,
                tmdb_api_key,
                &mut meta,
            )
            .await;
            self.fill_missing_trailer(detail.media_type, preferred_lang, tmdb_api_key, &mut meta)
                .await;
            return Ok(Some(meta));
        }

        if let Some(kitsu_id) = detail.external_ids.kitsu
            && let Ok(Some(mut meta)) = self.fetch_kitsu_by_id(kitsu_id).await
        {
            self.enrich_anime_episodes_by(
                "kitsu_id",
                kitsu_id,
                preferred_lang,
                tmdb_api_key,
                &mut meta,
            )
            .await;
            self.fill_missing_trailer(detail.media_type, preferred_lang, tmdb_api_key, &mut meta)
                .await;
            return Ok(Some(meta));
        }

        if let Some(simkl_id) = detail.external_ids.simkl
            && let Some(client_id) = simkl_client_id.filter(|k| !k.trim().is_empty())
            && let Ok(Some(mut meta)) = self
                .fetch_simkl_by_id(simkl_id, detail.media_type, client_id)
                .await
        {
            self.fill_missing_trailer(detail.media_type, preferred_lang, tmdb_api_key, &mut meta)
                .await;
            return Ok(Some(meta));
        }

        if let Some(tmdb_id) = detail.external_ids.tmdb
            && let Some(key) = tmdb_api_key.filter(|k| !k.trim().is_empty())
            && let Ok(Some(mut meta)) = self
                .fetch_tmdb_by_id(tmdb_id, detail.media_type, preferred_lang, key)
                .await
        {
            self.fill_missing_trailer(detail.media_type, preferred_lang, tmdb_api_key, &mut meta)
                .await;
            return Ok(Some(meta));
        }

        if let Some(ref imdb_id) = detail.external_ids.imdb {
            if let Some(key) = tmdb_api_key.filter(|k| !k.trim().is_empty())
                && let Ok(Some(mut meta)) = self
                    .fetch_tmdb_by_imdb(imdb_id, detail.media_type, preferred_lang, key)
                    .await
            {
                if meta.external_ids.imdb.is_none() {
                    meta.external_ids.imdb = Some(imdb_id.clone());
                }
                self.fill_missing_trailer(
                    detail.media_type,
                    preferred_lang,
                    tmdb_api_key,
                    &mut meta,
                )
                .await;
                return Ok(Some(meta));
            }
            if let Ok(Some(mut meta)) = self
                .fetch_cinemeta_any_type(imdb_id, detail.media_type)
                .await
            {
                self.enrich_imdb_canonical(
                    imdb_id,
                    detail.media_type,
                    preferred_lang,
                    tmdb_api_key,
                    &mut meta,
                )
                .await;
                return Ok(Some(meta));
            }
        }

        let candidate_queries: Vec<&str> = {
            let mut q = Vec::with_capacity(2);
            if !detail.title.trim().is_empty() {
                q.push(detail.title.as_str());
            }
            if let Some(ref orig) = detail.original_title {
                let trimmed = orig.trim();
                if !trimmed.is_empty() && !trimmed.eq_ignore_ascii_case(detail.title.trim()) {
                    q.push(trimmed);
                }
            }
            q
        };

        if detail.is_anime {
            for query in &candidate_queries {
                if let Ok(Some(mut meta)) = self.search_anilist_confident(query, detail.year).await
                {
                    if let Some(anilist_id) = meta.external_ids.anilist {
                        self.enrich_anime_episodes_by(
                            "anilist_id",
                            anilist_id,
                            preferred_lang,
                            tmdb_api_key,
                            &mut meta,
                        )
                        .await;
                    }
                    self.fill_missing_trailer(
                        detail.media_type,
                        preferred_lang,
                        tmdb_api_key,
                        &mut meta,
                    )
                    .await;
                    return Ok(Some(meta));
                }
            }
        }

        if let Some(key) = tmdb_api_key.filter(|k| !k.trim().is_empty()) {
            for query in &candidate_queries {
                if let Ok(Some(mut meta)) = self
                    .search_tmdb_confident(
                        query,
                        detail.year,
                        detail.media_type,
                        preferred_lang,
                        key,
                    )
                    .await
                {
                    self.fill_missing_trailer(
                        detail.media_type,
                        preferred_lang,
                        tmdb_api_key,
                        &mut meta,
                    )
                    .await;
                    return Ok(Some(meta));
                }
            }
        }

        for query in &candidate_queries {
            if let Ok(Some(mut meta)) = self
                .search_cinemeta_confident(query, detail.year, detail.media_type)
                .await
            {
                if let Some(imdb_id) = meta.external_ids.imdb.clone() {
                    self.enrich_imdb_canonical(
                        &imdb_id,
                        detail.media_type,
                        preferred_lang,
                        tmdb_api_key,
                        &mut meta,
                    )
                    .await;
                }
                return Ok(Some(meta));
            }
        }

        Ok(None)
    }

    async fn fill_missing_trailer(
        &self,
        media_type: MediaType,
        preferred_lang: &str,
        tmdb_api_key: Option<&str>,
        meta: &mut CanonicalMetadata,
    ) {
        if meta.trailer_url.is_some() {
            return;
        }
        if let (Some(tmdb_id), Some(key)) = (
            meta.external_ids.tmdb,
            tmdb_api_key.filter(|k| !k.trim().is_empty()),
        ) && let Ok(Some(tmdb_meta)) = self
            .fetch_tmdb_by_id(tmdb_id, media_type, preferred_lang, key)
            .await
            && tmdb_meta.trailer_url.is_some()
        {
            meta.trailer_url = tmdb_meta.trailer_url;
            return;
        }
        if let Some(ref imdb_id) = meta.external_ids.imdb
            && let Ok(Some(cm_meta)) = self.fetch_cinemeta_any_type(imdb_id, media_type).await
            && cm_meta.trailer_url.is_some()
        {
            meta.trailer_url = cm_meta.trailer_url;
        }
    }

    async fn fetch_anilist_by_id(&self, id: u64) -> VesselResult<Option<CanonicalMetadata>> {
        let candidates = self
            .execute_anilist_candidates(AniListRequest {
                query: ANILIST_BY_ID_QUERY,
                variables: serde_json::json!({ "id": id }),
            })
            .await?;
        Ok(candidates.into_iter().next().map(anilist_to_canonical))
    }

    async fn enrich_anime_episodes_by(
        &self,
        id_param: &str,
        id_value: u64,
        preferred_lang: &str,
        tmdb_api_key: Option<&str>,
        meta: &mut CanonicalMetadata,
    ) {
        // Keep test harnesses deterministic & offline when endpoints target localhost mocks.
        if self.endpoints.anilist_graphql.contains("127.0.0.1")
            || self.endpoints.anilist_graphql.contains("localhost")
        {
            return;
        }

        let url = format!("https://api.ani.zip/mappings?{id_param}={id_value}");
        if let Ok(resp) = self.http.get(&url).send().await
            && resp.status().is_success()
            && let Ok(body) = resp.json::<AniZipResponse>().await
        {
            if let Some(maps) = body.mappings {
                meta.external_ids.imdb = meta.external_ids.imdb.clone().or(maps.imdb_id);
                meta.external_ids.tmdb = meta.external_ids.tmdb.or(maps.themoviedb_id);
                meta.external_ids.mal = meta.external_ids.mal.or(maps.mal_id);
            }

            let mut season_counts: BTreeMap<u32, u32> = BTreeMap::new();
            let mut eps = Vec::new();
            for (key, ep) in body.episodes {
                let ep_num = ep
                    .episode_number
                    .or_else(|| key.parse::<u32>().ok())
                    .unwrap_or(0);
                let season_num = ep.season_number.unwrap_or(1);
                if ep_num == 0 || season_num == 0 {
                    continue;
                }
                *season_counts.entry(season_num).or_insert(0) += 1;
                let title = ep.title.and_then(|map| {
                    let pick_non_generic = |lang: &str| {
                        map.get(lang)
                            .map(|s| s.trim().to_owned())
                            .filter(|s| !crate::coordinates::is_generic_episode_title(s))
                    };
                    pick_non_generic(preferred_lang)
                        .or_else(|| pick_non_generic("en"))
                        .or_else(|| pick_non_generic("x-jat"))
                        .or_else(|| pick_non_generic("ja"))
                        .or_else(|| {
                            map.values()
                                .map(|s| s.trim().to_owned())
                                .find(|s| !crate::coordinates::is_generic_episode_title(s))
                        })
                });
                eps.push(CanonicalEpisodeMeta {
                    season: season_num,
                    episode: ep_num,
                    absolute_episode: ep.absolute_episode_number,
                    title,
                    overview: ep
                        .overview
                        .map(|s| s.trim().to_owned())
                        .filter(|s| !s.is_empty()),
                    thumbnail: ep
                        .image
                        .map(|s| s.trim().to_owned())
                        .filter(|s| !s.is_empty()),
                    air_date: ep
                        .air_date
                        .map(|s| s.trim().to_owned())
                        .filter(|s| !s.is_empty()),
                });
            }
            if !eps.is_empty() {
                eps.sort_by_key(|e| (e.season, e.episode, e.absolute_episode));
                meta.episodes = eps;
                if season_counts.len() > 1 || !season_counts.is_empty() {
                    meta.season_spans = season_counts
                        .into_iter()
                        .map(|(season, episode_count)| SeasonSpan {
                            season,
                            episode_count,
                        })
                        .collect();
                }
                return;
            }
        }

        // Secondary fallback if AniZip had no episodes: check TMDB (if key present) or Cinemeta by IMDb ID.
        if let (Some(tmdb_id), Some(key)) = (
            meta.external_ids.tmdb,
            tmdb_api_key.filter(|k| !k.trim().is_empty()),
        ) && let Ok(Some(tmdb_meta)) = self
            .fetch_tmdb_by_id(tmdb_id, MediaType::Series, preferred_lang, key)
            .await
            && !tmdb_meta.episodes.is_empty()
        {
            meta.episodes = tmdb_meta.episodes;
            if !tmdb_meta.season_spans.is_empty() {
                meta.season_spans = tmdb_meta.season_spans;
            }
            return;
        }
        if let Some(ref imdb_id) = meta.external_ids.imdb
            && let Ok(Some(cm_meta)) = self.fetch_cinemeta_by_id(imdb_id, MediaType::Series).await
            && !cm_meta.episodes.is_empty()
        {
            meta.episodes = cm_meta.episodes;
            if !cm_meta.season_spans.is_empty() {
                meta.season_spans = cm_meta.season_spans;
            }
        }
    }

    async fn search_anilist_confident(
        &self,
        title: &str,
        year: Option<u16>,
    ) -> VesselResult<Option<CanonicalMetadata>> {
        let clean = clean_search_title(title);
        let candidates = self
            .execute_anilist_candidates(AniListRequest {
                query: ANILIST_SEARCH_QUERY,
                variables: serde_json::json!({ "search": clean }),
            })
            .await?;

        let best = candidates
            .into_iter()
            .filter_map(|media| {
                let mut cand_titles: Vec<&str> = Vec::new();
                if let Some(ref t) = media.title {
                    if let Some(ref e) = t.english {
                        cand_titles.push(e.as_str());
                    }
                    if let Some(ref r) = t.romaji {
                        cand_titles.push(r.as_str());
                    }
                    if let Some(ref n) = t.native {
                        cand_titles.push(n.as_str());
                    }
                }
                let confidence =
                    title_match_confidence(title, year, &cand_titles, media.season_year);
                (confidence >= MIN_MATCH_CONFIDENCE)
                    .then(|| (confidence, anilist_to_canonical(media)))
            })
            .max_by(|a, b| a.0.total_cmp(&b.0));

        Ok(best.map(|(_, meta)| meta))
    }

    async fn execute_anilist_candidates(
        &self,
        body: AniListRequest,
    ) -> VesselResult<Vec<AniListMedia>> {
        let resp = self
            .http
            .post(&self.endpoints.anilist_graphql)
            .json(&body)
            .send()
            .await
            .map_err(|err| VesselError::Network(format!("AniList request failed: {err}")))?;
        if !resp.status().is_success() {
            return Ok(Vec::new());
        }
        let parsed: AniListResponse = resp
            .json()
            .await
            .map_err(|err| VesselError::Network(format!("decode AniList response: {err}")))?;
        let Some(data) = parsed.data else {
            return Ok(Vec::new());
        };
        if let Some(page) = data.page
            && !page.media.is_empty()
        {
            return Ok(page.media);
        }
        Ok(data.media.into_iter().collect())
    }

    async fn fetch_tmdb_by_id(
        &self,
        id: u64,
        media_type: MediaType,
        preferred_lang: &str,
        api_key: &str,
    ) -> VesselResult<Option<CanonicalMetadata>> {
        let kind = match media_type {
            MediaType::Movie => "movie",
            MediaType::Series | MediaType::Live => "tv",
        };
        let lang = map_tmdb_lang(preferred_lang);
        let base_lang = lang.split('-').next().unwrap_or("en");
        let url = format!(
            "{}/{kind}/{id}?language={lang}&append_to_response=external_ids,videos,images&include_video_language={base_lang},en,null&include_image_language={base_lang},en,null",
            self.endpoints.tmdb_api_base
        );
        let resp = apply_tmdb_auth(self.http.get(&url), api_key)
            .send()
            .await
            .map_err(|err| VesselError::Network(format!("TMDB detail failed: {err}")))?;
        if !resp.status().is_success() {
            return Ok(None);
        }
        let detail: TmdbDetail = resp
            .json()
            .await
            .map_err(|err| VesselError::Network(format!("decode TMDB detail: {err}")))?;

        let poster = detail
            .poster_path
            .as_ref()
            .map(|p| format!("{}/w780{p}", self.endpoints.tmdb_image_base));
        let backdrop = detail
            .backdrop_path
            .as_ref()
            .map(|p| format!("{}/w1280{p}", self.endpoints.tmdb_image_base));
        let imdb_id = detail.external_ids.as_ref().and_then(|e| e.imdb_id.clone());
        let logo = detail
            .images
            .as_ref()
            .and_then(|imgs| pick_best_tmdb_logo(&imgs.logos, base_lang, &self.endpoints.tmdb_image_base));
        let external_ids = ExternalIds {
            tmdb: Some(detail.id),
            imdb: imdb_id,
            tvdb: detail
                .external_ids
                .as_ref()
                .and_then(|e| json_val_to_u64(e.tvdb_id.as_ref())),
            ..ExternalIds::default()
        };
        let canonical_id = canonical_id_from_external_ids(&external_ids, media_type)
            .unwrap_or_else(|| format!("tmdb:{kind}:{}", detail.id));
        let year = parse_year_prefix(
            detail
                .release_date
                .as_deref()
                .or(detail.first_air_date.as_deref()),
        );
        let season_spans: Vec<SeasonSpan> = detail
            .seasons
            .into_iter()
            .filter(|s| s.season_number > 0 && s.episode_count > 0)
            .map(|s| SeasonSpan {
                season: s.season_number as u32,
                episode_count: s.episode_count as u32,
            })
            .collect();

        let mut episodes: Vec<CanonicalEpisodeMeta> = Vec::new();
        if kind == "tv" && !season_spans.is_empty() {
            let mut set = tokio::task::JoinSet::new();
            for span in season_spans.iter().take(12) {
                let s_num = span.season;
                let s_url = format!(
                    "{}/tv/{}/season/{}?language={}",
                    self.endpoints.tmdb_api_base, detail.id, s_num, lang
                );
                let http = self.http.clone();
                let img_base = self.endpoints.tmdb_image_base.clone();
                let auth_key = api_key.to_owned();
                set.spawn(async move {
                    let resp = apply_tmdb_auth(http.get(&s_url), &auth_key)
                        .send()
                        .await
                        .ok()?;
                    if !resp.status().is_success() {
                        return None;
                    }
                    let body: TmdbSeasonDetail = resp.json().await.ok()?;
                    Some((s_num, img_base, body.episodes))
                });
            }
            while let Some(res) = set.join_next().await {
                if let Ok(Some((s_num, img_base, eps))) = res {
                    for ep in eps {
                        if ep.episode_number == 0 {
                            continue;
                        }
                        episodes.push(CanonicalEpisodeMeta {
                            season: s_num,
                            episode: ep.episode_number,
                            absolute_episode: season_episode_to_absolute(
                                &season_spans,
                                s_num,
                                ep.episode_number,
                            ),
                            title: ep.name.filter(|s| !s.trim().is_empty()),
                            overview: ep.overview.filter(|s| !s.trim().is_empty()),
                            thumbnail: ep.still_path.map(|p| format!("{img_base}/w500{p}")),
                            air_date: ep.air_date.filter(|s| !s.trim().is_empty()),
                        });
                    }
                }
            }
            episodes.sort_by_key(|e| (e.season, e.episode));
        }

        let synopsis_lang = detail
            .overview
            .as_deref()
            .filter(|o| !o.trim().is_empty())
            .map(|_| preferred_lang.to_owned());
        let trailer_url = detail.videos.and_then(|vlist| {
            let mut ranked: Vec<(i32, String)> = vlist
                .results
                .into_iter()
                .filter_map(|v| {
                    if !v
                        .site
                        .as_deref()
                        .is_some_and(|s| s.eq_ignore_ascii_case("youtube"))
                    {
                        return None;
                    }
                    let url = v.key.as_deref().and_then(youtube_watch_url)?;
                    let mut score = 0;
                    if v.kind
                        .as_deref()
                        .is_some_and(|k| k.eq_ignore_ascii_case("trailer"))
                    {
                        score += 100;
                    } else if v
                        .kind
                        .as_deref()
                        .is_some_and(|k| k.eq_ignore_ascii_case("teaser"))
                    {
                        score += 50;
                    }
                    if v.official.unwrap_or(false) {
                        score += 20;
                    }
                    if v.iso_639_1
                        .as_deref()
                        .is_some_and(|l| l.eq_ignore_ascii_case(base_lang))
                    {
                        score += 10;
                    } else if v
                        .iso_639_1
                        .as_deref()
                        .is_some_and(|l| l.eq_ignore_ascii_case("en"))
                    {
                        score += 5;
                    }
                    Some((score, url))
                })
                .collect();
            ranked.sort_by_key(|a| std::cmp::Reverse(a.0));
            ranked.into_iter().next().map(|(_, u)| u)
        });

        Ok(Some(CanonicalMetadata {
            canonical_id,
            external_ids,
            title: detail
                .title
                .or(detail.name)
                .unwrap_or_else(|| format!("TMDB #{}", detail.id)),
            original_title: detail.original_title.or(detail.original_name),
            year,
            synopsis: detail.overview.filter(|o| !o.trim().is_empty()),
            synopsis_lang,
            poster,
            backdrop,
            logo,
            trailer_url,
            genres: detail.genres.into_iter().map(|g| g.name).collect(),
            rating: detail.vote_average,
            season_spans,
            episodes,
        }))
    }

    async fn search_tmdb_confident(
        &self,
        title: &str,
        year: Option<u16>,
        media_type: MediaType,
        preferred_lang: &str,
        api_key: &str,
    ) -> VesselResult<Option<CanonicalMetadata>> {
        let kind = match media_type {
            MediaType::Movie => "movie",
            MediaType::Series | MediaType::Live => "tv",
        };
        let clean = clean_search_title(title);
        let lang = map_tmdb_lang(preferred_lang);
        let resp = apply_tmdb_auth(
            self.http
                .get(format!("{}/search/{kind}", self.endpoints.tmdb_api_base))
                .query(&[("query", clean.as_str()), ("language", &lang)]),
            api_key,
        )
        .send()
        .await
            .map_err(|err| VesselError::Network(format!("TMDB search failed: {err}")))?;
        if !resp.status().is_success() {
            return Ok(None);
        }
        let body: TmdbSearchResponse = resp
            .json()
            .await
            .map_err(|err| VesselError::Network(format!("decode TMDB search: {err}")))?;

        let best = body
            .results
            .into_iter()
            .filter_map(|item| {
                let t1 = item.title.as_deref().or(item.name.as_deref()).unwrap_or("");
                let t2 = item
                    .original_title
                    .as_deref()
                    .or(item.original_name.as_deref())
                    .unwrap_or("");
                let cand_year = parse_year_prefix(
                    item.release_date
                        .as_deref()
                        .or(item.first_air_date.as_deref()),
                );
                let score = title_match_confidence(title, year, &[t1, t2], cand_year);
                (score >= MIN_MATCH_CONFIDENCE).then_some((score, item.id))
            })
            .max_by(|a, b| a.0.total_cmp(&b.0));

        match best {
            Some((_, id)) => {
                self.fetch_tmdb_by_id(id, media_type, preferred_lang, api_key)
                    .await
            }
            None => Ok(None),
        }
    }

    async fn fetch_cinemeta_by_id(
        &self,
        imdb_id: &str,
        media_type: MediaType,
    ) -> VesselResult<Option<CanonicalMetadata>> {
        let kind = match media_type {
            MediaType::Movie => "movie",
            MediaType::Series | MediaType::Live => "series",
        };
        let url = format!(
            "{}/meta/{kind}/{imdb_id}.json",
            self.endpoints.cinemeta_base
        );
        let resp = self
            .http
            .get(&url)
            .send()
            .await
            .map_err(|err| VesselError::Network(format!("Cinemeta detail failed: {err}")))?;
        if !resp.status().is_success() {
            return Ok(None);
        }
        let parsed: CinemetaMetaEnvelope = resp
            .json()
            .await
            .map_err(|err| VesselError::Network(format!("decode Cinemeta detail: {err}")))?;
        Ok(parsed.meta.map(cinemeta_to_canonical))
    }

    async fn search_cinemeta_confident(
        &self,
        title: &str,
        year: Option<u16>,
        media_type: MediaType,
    ) -> VesselResult<Option<CanonicalMetadata>> {
        let kind = match media_type {
            MediaType::Movie => "movie",
            MediaType::Series | MediaType::Live => "series",
        };
        let clean = clean_search_title(title);
        let url = format!(
            "{}/catalog/{kind}/top/search={}.json",
            self.endpoints.cinemeta_base,
            encode_path_segment(&clean)
        );
        let resp = self
            .http
            .get(&url)
            .send()
            .await
            .map_err(|err| VesselError::Network(format!("Cinemeta search failed: {err}")))?;
        if !resp.status().is_success() {
            return Ok(None);
        }
        let parsed: CinemetaCatalogEnvelope = resp
            .json()
            .await
            .map_err(|err| VesselError::Network(format!("decode Cinemeta catalog: {err}")))?;

        let best = parsed
            .metas
            .into_iter()
            .filter_map(|meta| {
                let name = meta.name.as_deref().unwrap_or("");
                let cand_year = parse_cinemeta_year(&meta);
                let score = title_match_confidence(title, year, &[name], cand_year);
                (score >= MIN_MATCH_CONFIDENCE).then_some((score, meta))
            })
            .max_by(|a, b| a.0.total_cmp(&b.0));

        match best {
            Some((_, hit)) => match self.fetch_cinemeta_by_id(&hit.id, media_type).await? {
                Some(full) => Ok(Some(full)),
                None => Ok(Some(cinemeta_to_canonical(hit))),
            },
            None => Ok(None),
        }
    }

    async fn fetch_cinemeta_any_type(
        &self,
        imdb_id: &str,
        preferred: MediaType,
    ) -> VesselResult<Option<CanonicalMetadata>> {
        if let Some(hit) = self.fetch_cinemeta_by_id(imdb_id, preferred).await? {
            return Ok(Some(hit));
        }
        let alt = match preferred {
            MediaType::Movie => MediaType::Series,
            MediaType::Series | MediaType::Live => MediaType::Movie,
        };
        self.fetch_cinemeta_by_id(imdb_id, alt).await
    }

    async fn fetch_tmdb_by_imdb(
        &self,
        imdb_id: &str,
        preferred: MediaType,
        preferred_lang: &str,
        api_key: &str,
    ) -> VesselResult<Option<CanonicalMetadata>> {
        let lang = map_tmdb_lang(preferred_lang);
        let url = format!(
            "{}/find/{}?external_source=imdb_id&language={lang}",
            self.endpoints.tmdb_api_base,
            encode_path_segment(imdb_id)
        );
        let resp = apply_tmdb_auth(self.http.get(&url), api_key)
            .send()
            .await
            .map_err(|err| VesselError::Network(format!("TMDB find by IMDb failed: {err}")))?;
        if !resp.status().is_success() {
            return Ok(None);
        }
        let parsed: TmdbFindResponse = resp
            .json()
            .await
            .map_err(|err| VesselError::Network(format!("decode TMDB find: {err}")))?;
        let candidate = match preferred {
            MediaType::Movie => parsed
                .movie_results
                .first()
                .map(|m| (m.id, MediaType::Movie))
                .or_else(|| parsed.tv_results.first().map(|t| (t.id, MediaType::Series))),
            MediaType::Series | MediaType::Live => parsed
                .tv_results
                .first()
                .map(|t| (t.id, MediaType::Series))
                .or_else(|| {
                    parsed
                        .movie_results
                        .first()
                        .map(|m| (m.id, MediaType::Movie))
                }),
        };
        match candidate {
            Some((tmdb_id, kind)) => {
                self.fetch_tmdb_by_id(tmdb_id, kind, preferred_lang, api_key)
                    .await
            }
            None => Ok(None),
        }
    }

    async fn fetch_imdb_suggest_poster(&self, imdb_id: &str) -> Option<String> {
        let trimmed = imdb_id.trim();
        let first_ch = trimmed
            .chars()
            .next()
            .map(|c| c.to_ascii_lowercase())
            .unwrap_or('t');
        let url = format!(
            "{}/{}/{}.json",
            self.endpoints.imdb_suggest_base,
            first_ch,
            encode_path_segment(&trimmed.to_ascii_lowercase())
        );
        let resp = self.http.get(&url).send().await.ok()?;
        if !resp.status().is_success() {
            return None;
        }
        let parsed: ImdbSuggestEnvelope = resp.json().await.ok()?;
        parsed
            .d
            .into_iter()
            .find(|item| item.id.eq_ignore_ascii_case(trimmed))
            .and_then(|item| item.i)
            .and_then(|img| img.image_url)
            .filter(|u| !u.trim().is_empty())
    }

    /// Fills dead `metahub.space` artwork and missing/partial episode metadata on IMDb/Cinemeta
    /// matches using TMDB (if key present), TVMaze (keyless series), and IMDb Suggest (keyless poster).
    async fn enrich_imdb_canonical(
        &self,
        imdb_id: &str,
        media_type: MediaType,
        preferred_lang: &str,
        tmdb_api_key: Option<&str>,
        meta: &mut CanonicalMetadata,
    ) {
        if self.endpoints.cinemeta_base.contains("127.0.0.1")
            || self.endpoints.cinemeta_base.contains("localhost")
        {
            return;
        }

        // 1. If a TMDB API key is configured and Cinemeta gave us moviedb_id, upgrade fully from TMDB.
        if let (Some(tmdb_id), Some(key)) = (
            meta.external_ids.tmdb,
            tmdb_api_key.filter(|k| !k.trim().is_empty()),
        ) && let Ok(Some(tmdb_meta)) = self
            .fetch_tmdb_by_id(tmdb_id, media_type, preferred_lang, key)
            .await
        {
            if tmdb_meta.poster.is_some() {
                meta.poster = tmdb_meta.poster;
            }
            if tmdb_meta.backdrop.is_some() {
                meta.backdrop = tmdb_meta.backdrop;
            }
            if tmdb_meta
                .synopsis
                .as_deref()
                .is_some_and(|s| !s.trim().is_empty())
            {
                meta.synopsis = tmdb_meta.synopsis;
                meta.synopsis_lang = tmdb_meta.synopsis_lang;
            }
            if !tmdb_meta.title.trim().is_empty() {
                meta.title = tmdb_meta.title;
            }
            if tmdb_meta.trailer_url.is_some() && meta.trailer_url.is_none() {
                meta.trailer_url = tmdb_meta.trailer_url;
            }
            if !tmdb_meta.episodes.is_empty() {
                meta.episodes = tmdb_meta.episodes;
                meta.season_spans = tmdb_meta.season_spans;
            }
            return;
        }

        // 2. For series (or anything with episodes), query TVMaze (free & keyless) for working
        //    poster, backdrop, and full episode titles, descriptions, air dates, and still thumbnails.
        let is_series_like = media_type == MediaType::Series || !meta.episodes.is_empty();
        if is_series_like
            && let Ok(resp) = self
                .http
                .get(format!(
                    "https://api.tvmaze.com/lookup/shows?imdb={}",
                    encode_path_segment(imdb_id)
                ))
                .send()
                .await
            && resp.status().is_success()
            && let Ok(show) = resp.json::<TvMazeShow>().await
        {
            if meta.poster.is_none() {
                meta.poster = show
                    .image
                    .as_ref()
                    .and_then(|img| img.original.clone().or_else(|| img.medium.clone()));
            }
            if meta.synopsis.as_deref().is_none_or(|s| s.trim().is_empty())
                && let Some(ref sum) = show.summary
            {
                let cleaned = strip_html_tags(sum);
                if !cleaned.is_empty() {
                    meta.synopsis = Some(cleaned);
                }
            }
            if meta.genres.is_empty() && !show.genres.is_empty() {
                meta.genres = show.genres;
            }
            if meta.rating.is_none() {
                meta.rating = show.rating.and_then(|r| r.average);
            }

            let images_url = format!("https://api.tvmaze.com/shows/{}/images", show.id);
            let episodes_url = format!("https://api.tvmaze.com/shows/{}/episodes", show.id);
            let (images_res, episodes_res) = tokio::join!(
                self.http.get(&images_url).send(),
                self.http.get(&episodes_url).send()
            );

            if let Ok(img_resp) = images_res
                && img_resp.status().is_success()
                && let Ok(imgs) = img_resp.json::<Vec<TvMazeShowImage>>().await
            {
                if meta.backdrop.is_none() {
                    meta.backdrop = imgs
                        .iter()
                        .find(|img| img.kind.as_deref() == Some("background"))
                        .and_then(|img| img.resolutions.as_ref())
                        .and_then(|r| {
                            r.original
                                .as_ref()
                                .and_then(|u| u.url.clone())
                                .or_else(|| r.medium.as_ref().and_then(|u| u.url.clone()))
                        });
                }
                if meta.poster.is_none() {
                    meta.poster = imgs
                        .iter()
                        .find(|img| img.kind.as_deref() == Some("poster"))
                        .and_then(|img| img.resolutions.as_ref())
                        .and_then(|r| {
                            r.original
                                .as_ref()
                                .and_then(|u| u.url.clone())
                                .or_else(|| r.medium.as_ref().and_then(|u| u.url.clone()))
                        });
                }
            }

            if let Ok(ep_resp) = episodes_res
                && ep_resp.status().is_success()
                && let Ok(tvm_eps) = ep_resp.json::<Vec<TvMazeEpisode>>().await
                && !tvm_eps.is_empty()
            {
                let mut tvm_map: BTreeMap<(u32, u32), &TvMazeEpisode> = BTreeMap::new();
                for ep in &tvm_eps {
                    if let (Some(s), Some(n)) = (ep.season, ep.number)
                        && s > 0
                        && n > 0
                    {
                        tvm_map.insert((s, n), ep);
                    }
                }
                if meta.episodes.is_empty() {
                    let mut season_counts: BTreeMap<u32, u32> = BTreeMap::new();
                    for &(s, _) in tvm_map.keys() {
                        *season_counts.entry(s).or_insert(0) += 1;
                    }
                    meta.season_spans = season_counts
                        .into_iter()
                        .map(|(season, episode_count)| SeasonSpan {
                            season,
                            episode_count,
                        })
                        .collect();
                    meta.episodes = tvm_map
                        .iter()
                        .map(|(&(season, episode), ep)| CanonicalEpisodeMeta {
                            season,
                            episode,
                            absolute_episode: season_episode_to_absolute(
                                &meta.season_spans,
                                season,
                                episode,
                            ),
                            title: ep.name.clone().filter(|t| !t.trim().is_empty()),
                            overview: ep
                                .summary
                                .as_deref()
                                .map(strip_html_tags)
                                .filter(|s| !s.is_empty()),
                            thumbnail: ep.image.as_ref().and_then(|img| {
                                img.original.clone().or_else(|| img.medium.clone())
                            }),
                            air_date: ep.airdate.clone().filter(|d| !d.trim().is_empty()),
                        })
                        .collect();
                } else {
                    for existing in &mut meta.episodes {
                        if let Some(ep) = tvm_map.get(&(existing.season, existing.episode)) {
                            if existing
                                .title
                                .as_deref()
                                .is_none_or(|t| t.trim().is_empty())
                            {
                                existing.title = ep.name.clone().filter(|t| !t.trim().is_empty());
                            }
                            if existing
                                .overview
                                .as_deref()
                                .is_none_or(|o| o.trim().is_empty())
                            {
                                existing.overview = ep
                                    .summary
                                    .as_deref()
                                    .map(strip_html_tags)
                                    .filter(|s| !s.is_empty());
                            }
                            if existing.thumbnail.is_none() {
                                existing.thumbnail = ep.image.as_ref().and_then(|img| {
                                    img.original.clone().or_else(|| img.medium.clone())
                                });
                            }
                            if existing.air_date.is_none() {
                                existing.air_date =
                                    ep.airdate.clone().filter(|d| !d.trim().is_empty());
                            }
                        }
                    }
                }
            }
        }

        // 3. Always ensure a working high-res poster via IMDb Suggest (m.media-amazon.com) when missing.
        if meta.poster.is_none() {
            meta.poster = self.fetch_imdb_suggest_poster(imdb_id).await;
        }
    }

    async fn fetch_mal_by_id(&self, mal_id: u64) -> VesselResult<Option<CanonicalMetadata>> {
        let url = format!("{}/anime/{mal_id}/full", self.endpoints.jikan_base);
        let resp = self.http.get(&url).send().await.map_err(|err| {
            VesselError::Network(format!("[VesselNetworkError]: Jikan detail failed: {err}"))
        })?;
        if !resp.status().is_success() {
            return Ok(None);
        }
        let parsed: JikanSingleResponse = resp.json().await.map_err(|err| {
            VesselError::Network(format!("[VesselNetworkError]: decode Jikan detail: {err}"))
        })?;
        Ok(parsed.data.map(jikan_to_canonical))
    }

    async fn fetch_kitsu_by_id(&self, kitsu_id: u64) -> VesselResult<Option<CanonicalMetadata>> {
        let url = format!("{}/anime/{kitsu_id}", self.endpoints.kitsu_base);
        let resp = self
            .http
            .get(&url)
            .header("Accept", "application/vnd.api+json")
            .send()
            .await
            .map_err(|err| {
                VesselError::Network(format!("[VesselNetworkError]: Kitsu detail failed: {err}"))
            })?;
        if !resp.status().is_success() {
            return Ok(None);
        }
        let parsed: KitsuSingleResponse = resp.json().await.map_err(|err| {
            VesselError::Network(format!("[VesselNetworkError]: decode Kitsu detail: {err}"))
        })?;
        Ok(parsed.data.and_then(kitsu_to_canonical))
    }

    async fn fetch_simkl_by_id(
        &self,
        simkl_id: u64,
        preferred: MediaType,
        client_id: &str,
    ) -> VesselResult<Option<CanonicalMetadata>> {
        let paths = match preferred {
            MediaType::Movie => ["movies", "anime", "tv"],
            MediaType::Series | MediaType::Live => ["tv", "anime", "movies"],
        };
        for kind_path in paths {
            let url = format!(
                "{}/{kind_path}/{simkl_id}?extended=full&client_id={client_id}",
                self.endpoints.simkl_base
            );
            let Ok(resp) = self.http.get(&url).send().await else {
                continue;
            };
            if !resp.status().is_success() {
                continue;
            }
            if let Ok(detail) = resp.json::<SimklDetail>().await {
                return Ok(Some(simkl_to_canonical(simkl_id, detail)));
            }
        }
        Ok(None)
    }

    /// Interactive title search across TMDB, IMDb, Simkl, AniList, MyAnimeList, and Kitsu for Fix Match.
    pub async fn search_interactive(
        &self,
        query: &str,
        provider: MetadataProviderFilter,
        preferred_lang: &str,
        tmdb_api_key: Option<&str>,
        simkl_client_id: Option<&str>,
    ) -> MetadataSearchResponse {
        let clean = clean_search_title(query);
        let q = if clean.is_empty() {
            query.trim().to_owned()
        } else {
            clean
        };
        if q.is_empty() {
            return MetadataSearchResponse::default();
        }

        let tmdb_key = tmdb_api_key
            .map(str::trim)
            .filter(|k| !k.is_empty())
            .map(str::to_owned);
        let simkl_key = simkl_client_id
            .map(str::trim)
            .filter(|k| !k.is_empty())
            .map(str::to_owned);

        let want =
            |p: MetadataProviderFilter| provider == MetadataProviderFilter::All || provider == p;
        let mut notes = Vec::new();

        if want(MetadataProviderFilter::Simkl) && simkl_key.is_none() {
            notes.push("Simkl search requires a Simkl Client ID in Settings (or enter a manual Simkl ID below).".into());
        }

        let anilist_fut = async {
            if want(MetadataProviderFilter::Anilist) {
                self.search_anilist_hits(&q).await
            } else {
                Vec::new()
            }
        };
        let mal_fut = async {
            if want(MetadataProviderFilter::Mal) {
                self.search_mal_hits(&q).await
            } else {
                Vec::new()
            }
        };
        let kitsu_fut = async {
            if want(MetadataProviderFilter::Kitsu) {
                self.search_kitsu_hits(&q).await
            } else {
                Vec::new()
            }
        };
        let imdb_fut = async {
            if want(MetadataProviderFilter::Imdb) {
                self.search_imdb_hits(&q).await
            } else {
                Vec::new()
            }
        };
        let tmdb_fut = async {
            if want(MetadataProviderFilter::Tmdb) {
                if let Some(ref key) = tmdb_key {
                    self.search_tmdb_hits(&q, preferred_lang, key).await
                } else {
                    self.search_tmdb_hits_keyless(&q, preferred_lang).await
                }
            } else {
                Vec::new()
            }
        };
        let simkl_fut = async {
            if want(MetadataProviderFilter::Simkl) {
                if let Some(ref cid) = simkl_key {
                    self.search_simkl_hits(&q, cid).await
                } else {
                    Vec::new()
                }
            } else {
                Vec::new()
            }
        };

        let (tmdb_hits, imdb_hits, simkl_hits, anilist_hits, mal_hits, kitsu_hits) = tokio::join!(
            tmdb_fut,
            imdb_fut,
            simkl_fut,
            anilist_fut,
            mal_fut,
            kitsu_fut
        );

        let mut hits = Vec::new();
        hits.extend(tmdb_hits);
        hits.extend(imdb_hits);
        hits.extend(simkl_hits);
        hits.extend(anilist_hits);
        hits.extend(mal_hits);
        hits.extend(kitsu_hits);

        MetadataSearchResponse { hits, notes }
    }

    async fn search_anilist_hits(&self, query: &str) -> Vec<MetadataSearchHit> {
        let Ok(items) = self
            .execute_anilist_candidates(AniListRequest {
                query: ANILIST_SEARCH_QUERY,
                variables: serde_json::json!({ "search": query }),
            })
            .await
        else {
            return Vec::new();
        };
        items
            .into_iter()
            .map(|m| {
                let c = anilist_to_canonical(m);
                MetadataSearchHit {
                    canonical_id: c.canonical_id,
                    provider: "anilist".into(),
                    title: c.title,
                    original_title: c.original_title,
                    year: c.year,
                    media_type: Some("anime".into()),
                    poster: c.poster,
                    synopsis: c.synopsis.map(|s| s.chars().take(220).collect()),
                    external_ids: c.external_ids,
                }
            })
            .collect()
    }

    async fn search_mal_hits(&self, query: &str) -> Vec<MetadataSearchHit> {
        // Primary: MyAnimeList official prefix search (no API key, resilient when Jikan is slow/blocked).
        if let Ok(hits) = self.search_mal_prefix_hits(query).await
            && !hits.is_empty()
        {
            return hits;
        }
        // Fallback: Jikan v4 with a short 4s timeout.
        let Ok(resp) = self
            .http
            .get(format!("{}/anime", self.endpoints.jikan_base))
            .query(&[("q", query), ("limit", "8")])
            .timeout(Duration::from_secs(4))
            .send()
            .await
        else {
            return Vec::new();
        };
        if !resp.status().is_success() {
            return Vec::new();
        }
        let Ok(parsed) = resp.json::<JikanListResponse>().await else {
            return Vec::new();
        };
        parsed
            .data
            .into_iter()
            .map(|item| {
                let c = jikan_to_canonical(item);
                MetadataSearchHit {
                    canonical_id: c.canonical_id,
                    provider: "mal".into(),
                    title: c.title,
                    original_title: c.original_title,
                    year: c.year,
                    media_type: Some("anime".into()),
                    poster: c.poster,
                    synopsis: c.synopsis.map(|s| s.chars().take(220).collect()),
                    external_ids: c.external_ids,
                }
            })
            .collect()
    }

    async fn search_mal_prefix_hits(&self, query: &str) -> VesselResult<Vec<MetadataSearchHit>> {
        #[derive(Deserialize)]
        struct MalPrefixResp {
            #[serde(default)]
            categories: Vec<MalPrefixCategory>,
        }
        #[derive(Deserialize)]
        struct MalPrefixCategory {
            #[serde(rename = "type")]
            kind: Option<String>,
            #[serde(default)]
            items: Vec<MalPrefixItem>,
        }
        #[derive(Deserialize)]
        struct MalPrefixItem {
            id: u64,
            name: String,
            image_url: Option<String>,
            payload: Option<MalPrefixPayload>,
        }
        #[derive(Deserialize)]
        struct MalPrefixPayload {
            start_year: Option<u16>,
            media_type: Option<String>,
        }

        let resp = self
            .http
            .get("https://myanimelist.net/search/prefix.json")
            .header(
                "User-Agent",
                "Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) AppleWebKit/537.36",
            )
            .query(&[("type", "anime"), ("keyword", query)])
            .timeout(Duration::from_secs(6))
            .send()
            .await
            .map_err(|err| VesselError::Network(format!("mal prefix search: {err}")))?;
        if !resp.status().is_success() {
            return Ok(Vec::new());
        }
        let parsed: MalPrefixResp = resp
            .json()
            .await
            .map_err(|err| VesselError::Network(format!("decode mal prefix: {err}")))?;

        let mut out = Vec::new();
        for cat in parsed.categories {
            if cat.kind.as_deref() != Some("anime") {
                continue;
            }
            for item in cat.items.into_iter().take(8) {
                let year = item.payload.as_ref().and_then(|p| p.start_year);
                let sub = item
                    .payload
                    .as_ref()
                    .and_then(|p| p.media_type.as_deref())
                    .unwrap_or("anime");
                out.push(MetadataSearchHit {
                    canonical_id: format!("mal:{}", item.id),
                    provider: "mal".into(),
                    title: item.name,
                    original_title: None,
                    year,
                    media_type: Some(if sub.eq_ignore_ascii_case("Movie") {
                        "movie".into()
                    } else {
                        "anime".into()
                    }),
                    poster: item.image_url,
                    synopsis: None,
                    external_ids: ExternalIds {
                        mal: Some(item.id),
                        ..ExternalIds::default()
                    },
                });
            }
        }
        Ok(out)
    }

    async fn search_kitsu_hits(&self, query: &str) -> Vec<MetadataSearchHit> {
        let Ok(resp) = self
            .http
            .get(format!("{}/anime", self.endpoints.kitsu_base))
            .header("Accept", "application/vnd.api+json")
            .query(&[("filter[text]", query), ("page[limit]", "8")])
            .send()
            .await
        else {
            return Vec::new();
        };
        if !resp.status().is_success() {
            return Vec::new();
        }
        let Ok(parsed) = resp.json::<KitsuListResponse>().await else {
            return Vec::new();
        };
        parsed
            .data
            .into_iter()
            .filter_map(kitsu_to_canonical)
            .map(|c| MetadataSearchHit {
                canonical_id: c.canonical_id,
                provider: "kitsu".into(),
                title: c.title,
                original_title: c.original_title,
                year: c.year,
                media_type: Some("anime".into()),
                poster: c.poster,
                synopsis: c.synopsis.map(|s| s.chars().take(220).collect()),
                external_ids: c.external_ids,
            })
            .collect()
    }

    async fn search_imdb_hits(&self, query: &str) -> Vec<MetadataSearchHit> {
        let first_ch = query
            .chars()
            .find(|c| c.is_ascii_alphanumeric())
            .map(|c| c.to_ascii_lowercase())
            .unwrap_or('a');
        let suggest_url = format!(
            "{}/{}/{}.json",
            self.endpoints.imdb_suggest_base,
            first_ch,
            encode_path_segment(&query.to_ascii_lowercase())
        );

        let mut out = Vec::new();
        if let Ok(resp) = self.http.get(&suggest_url).send().await
            && resp.status().is_success()
            && let Ok(parsed) = resp.json::<ImdbSuggestEnvelope>().await
        {
            for item in parsed.d {
                if !item.id.starts_with("tt") {
                    continue;
                }
                let Some(title) = item.l.filter(|s| !s.trim().is_empty()) else {
                    continue;
                };
                let qid = item
                    .qid
                    .as_deref()
                    .or(item.q.as_deref())
                    .unwrap_or("")
                    .to_ascii_lowercase();
                let media_type = if qid.contains("series") || qid.contains("tv") {
                    "series"
                } else {
                    "movie"
                };
                out.push(MetadataSearchHit {
                    canonical_id: format!("imdb:{}", item.id),
                    provider: "imdb".into(),
                    title,
                    original_title: None,
                    year: item.y,
                    media_type: Some(media_type.into()),
                    poster: item.i.and_then(|img| img.image_url),
                    synopsis: None,
                    external_ids: ExternalIds {
                        imdb: Some(item.id),
                        ..ExternalIds::default()
                    },
                });
                if out.len() >= 8 {
                    return out;
                }
            }
        }

        if out.is_empty() {
            for kind in ["series", "movie"] {
                let url = format!(
                    "{}/catalog/{kind}/top/search={}.json",
                    self.endpoints.cinemeta_base,
                    encode_path_segment(query)
                );
                if let Ok(resp) = self.http.get(&url).send().await
                    && resp.status().is_success()
                    && let Ok(parsed) = resp.json::<CinemetaCatalogEnvelope>().await
                {
                    for meta in parsed.metas.into_iter().take(5) {
                        if !meta.id.starts_with("tt") {
                            continue;
                        }
                        let year = parse_cinemeta_year(&meta);
                        let title = meta.name.unwrap_or_else(|| meta.id.clone());
                        out.push(MetadataSearchHit {
                            canonical_id: format!("imdb:{}", meta.id),
                            provider: "imdb".into(),
                            title,
                            original_title: None,
                            year,
                            media_type: Some(kind.into()),
                            poster: sanitize_external_image_url(meta.poster),
                            synopsis: meta.description.map(|s| s.chars().take(220).collect()),
                            external_ids: ExternalIds {
                                imdb: Some(meta.id),
                                ..ExternalIds::default()
                            },
                        });
                    }
                }
            }
        }
        out
    }

    async fn search_tmdb_hits(
        &self,
        query: &str,
        preferred_lang: &str,
        api_key: &str,
    ) -> Vec<MetadataSearchHit> {
        let lang = map_tmdb_lang(preferred_lang);
        let Ok(resp) = apply_tmdb_auth(
            self.http
                .get(format!("{}/search/multi", self.endpoints.tmdb_api_base))
                .query(&[("query", query), ("language", &lang)]),
            api_key,
        )
        .send()
        .await
        else {
            return Vec::new();
        };
        if !resp.status().is_success() {
            return Vec::new();
        }
        let Ok(body) = resp.json::<TmdbSearchResponse>().await else {
            return Vec::new();
        };
        body.results
            .into_iter()
            .filter_map(|item| {
                let mtype = match item.media_type.as_deref() {
                    Some("movie") => "movie",
                    Some("tv") => "tv",
                    _ => return None,
                };
                let title = item.title.or(item.name)?;
                let original_title = item.original_title.or(item.original_name);
                let year = parse_year_prefix(
                    item.release_date
                        .as_deref()
                        .or(item.first_air_date.as_deref()),
                );
                let poster = item
                    .poster_path
                    .map(|p| format!("{}/w342{p}", self.endpoints.tmdb_image_base));
                Some(MetadataSearchHit {
                    canonical_id: format!("tmdb:{mtype}:{}", item.id),
                    provider: "tmdb".into(),
                    title,
                    original_title,
                    year,
                    media_type: Some(if mtype == "tv" {
                        "series".into()
                    } else {
                        "movie".into()
                    }),
                    poster,
                    synopsis: item
                        .overview
                        .filter(|s| !s.trim().is_empty())
                        .map(|s| s.chars().take(220).collect()),
                    external_ids: ExternalIds {
                        tmdb: Some(item.id),
                        ..ExternalIds::default()
                    },
                })
            })
            .take(8)
            .collect()
    }

    async fn search_tmdb_hits_keyless(
        &self,
        query: &str,
        preferred_lang: &str,
    ) -> Vec<MetadataSearchHit> {
        let lang = map_tmdb_lang(preferred_lang);
        let Ok(resp) = self
            .http
            .get("https://www.themoviedb.org/search")
            .header(
                "User-Agent",
                "Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) AppleWebKit/537.36",
            )
            .query(&[("query", query), ("language", &lang)])
            .timeout(Duration::from_secs(7))
            .send()
            .await
        else {
            return Vec::new();
        };
        if !resp.status().is_success() {
            return Vec::new();
        }
        let Ok(html_text) = resp.text().await else {
            return Vec::new();
        };

        let doc = Html::parse_document(&html_text);
        let Ok(card_sel) = Selector::parse("div[data-object-id]") else {
            return Vec::new();
        };
        let Ok(link_sel) = Selector::parse("a[data-media-type][href]") else {
            return Vec::new();
        };
        let Ok(h2_span_sel) = Selector::parse("h2 span") else {
            return Vec::new();
        };
        let Ok(date_sel) = Selector::parse("span.release_date") else {
            return Vec::new();
        };
        let Ok(img_sel) = Selector::parse("img.poster") else {
            return Vec::new();
        };
        let Ok(p_sel) = Selector::parse("p") else {
            return Vec::new();
        };

        let mut out = Vec::new();
        for card in doc.select(&card_sel) {
            if out.len() >= 8 {
                break;
            }
            let Some(link) = card.select(&link_sel).next() else {
                continue;
            };
            let media_type_attr = link.value().attr("data-media-type").unwrap_or_default();
            let mtype = match media_type_attr {
                "movie" => "movie",
                "tv" => "tv",
                _ => continue,
            };
            let href = link.value().attr("href").unwrap_or_default();
            let Some(tmdb_id) = parse_tmdb_id_from_href(href, mtype) else {
                continue;
            };

            let mut spans = card.select(&h2_span_sel);
            let title = spans
                .next()
                .map(|s| s.text().collect::<String>().trim().to_owned())
                .filter(|s| !s.is_empty());
            let Some(title) = title else {
                continue;
            };
            let original_title = spans
                .next()
                .map(|s| {
                    s.text()
                        .collect::<String>()
                        .trim()
                        .trim_start_matches('(')
                        .trim_end_matches(')')
                        .trim()
                        .to_owned()
                })
                .filter(|s| !s.is_empty());

            let year = card
                .select(&date_sel)
                .next()
                .map(|s| s.text().collect::<String>())
                .and_then(|s| {
                    s.split(|c: char| !c.is_ascii_digit())
                        .find(|tok| tok.len() == 4)
                        .and_then(|tok| tok.parse::<u16>().ok())
                });

            let poster = card
                .select(&img_sel)
                .next()
                .and_then(|img| img.value().attr("src"))
                .map(|src| {
                    src.replace("w94_and_h141_face", "w342")
                        .replace("w188_and_h282_face", "w342")
                });

            let synopsis = card
                .select(&p_sel)
                .next()
                .map(|p| p.text().collect::<String>().trim().to_owned())
                .filter(|s| !s.is_empty())
                .map(|s| s.chars().take(220).collect());

            out.push(MetadataSearchHit {
                canonical_id: format!("tmdb:{mtype}:{tmdb_id}"),
                provider: "tmdb".into(),
                title,
                original_title,
                year,
                media_type: Some(if mtype == "tv" {
                    "series".into()
                } else {
                    "movie".into()
                }),
                poster,
                synopsis,
                external_ids: ExternalIds {
                    tmdb: Some(tmdb_id),
                    ..ExternalIds::default()
                },
            });
        }
        out
    }

    async fn search_simkl_hits(&self, query: &str, client_id: &str) -> Vec<MetadataSearchHit> {
        let mut out = Vec::new();
        for kind in ["tv", "anime", "movie"] {
            let Ok(resp) = self
                .http
                .get(format!("{}/search/{kind}", self.endpoints.simkl_base))
                .query(&[("q", query), ("limit", "4"), ("client_id", client_id)])
                .send()
                .await
            else {
                continue;
            };
            if !resp.status().is_success() {
                continue;
            }
            let Ok(items) = resp.json::<Vec<SimklSearchItem>>().await else {
                continue;
            };
            for item in items {
                let Some(ids) = item.ids else { continue };
                let Some(simkl_id) = ids.simkl.or(ids.simkl_id) else {
                    continue;
                };
                let Some(title) = item.title.filter(|s| !s.trim().is_empty()) else {
                    continue;
                };
                let poster = item
                    .poster
                    .map(|p| format!("https://simkl.in/posters/{p}_m.jpg"));
                let mtype = item.kind.unwrap_or_else(|| {
                    if kind == "movie" {
                        "movie".into()
                    } else if kind == "anime" {
                        "anime".into()
                    } else {
                        "series".into()
                    }
                });
                out.push(MetadataSearchHit {
                    canonical_id: format!("simkl:{simkl_id}"),
                    provider: "simkl".into(),
                    title,
                    original_title: None,
                    year: item.year,
                    media_type: Some(mtype),
                    poster,
                    synopsis: None,
                    external_ids: simkl_ids_to_external(simkl_id, &ids),
                });
            }
        }
        out
    }

    /// Multilingual `Titles Container` search across TMDB (localized in `preferred_lang` with keyless fallback),
    /// IMDb Suggest, and AniList, deduplicating overlapping hits into `MediaSummary` cards with `external_ids`.
    pub async fn search_titles_multilingual(
        &self,
        query: &str,
        preferred_lang: &str,
        tmdb_api_key: Option<&str>,
    ) -> Vec<MediaSummary> {
        let q = query.trim();
        if q.is_empty() {
            return Vec::new();
        }
        let clean_key = tmdb_api_key
            .map(str::trim)
            .filter(|k| !k.is_empty());

        let tmdb_fut = async {
            if let Some(key) = clean_key {
                let hits = self.search_tmdb_hits(q, preferred_lang, key).await;
                if !hits.is_empty() {
                    return hits;
                }
            }
            self.search_tmdb_hits_keyless(q, preferred_lang).await
        };
        let imdb_fut = self.search_imdb_hits(q);
        let anilist_fut = self.search_anilist_hits(q);

        let (tmdb_hits, imdb_hits, anilist_hits) = tokio::join!(tmdb_fut, imdb_fut, anilist_fut);

        let mut results: Vec<MediaSummary> = Vec::new();

        // Helper to match an incoming hit against an already-added entry by normalized title + year + type.
        let find_overlap = |items: &[MediaSummary],
                            title: &str,
                            orig: Option<&str>,
                            year: Option<u16>,
                            mtype: MediaType|
         -> Option<usize> {
            let norm_t = clean_search_title(title).to_lowercase();
            let norm_o = orig.map(|s| clean_search_title(s).to_lowercase());
            items.iter().position(|existing| {
                if existing.media_type != mtype {
                    return false;
                }
                if let (Some(ey), Some(ny)) = (existing.year, year)
                    && ey.abs_diff(ny) > 1
                {
                    return false;
                }
                let et = clean_search_title(&existing.title).to_lowercase();
                let eo = existing
                    .original_title
                    .as_deref()
                    .map(|s| clean_search_title(s).to_lowercase());
                let title_eq = (!norm_t.is_empty() && (et == norm_t || eo.as_deref() == Some(norm_t.as_str())))
                    || norm_o.as_deref().is_some_and(|no| {
                        !no.is_empty() && (et == no || eo.as_deref() == Some(no))
                    });
                title_eq
            })
        };

        // 1. TMDB localized results first (provides localized title + originalTitle + tmdb ID).
        for hit in tmdb_hits {
            let Some(tmdb_id) = hit.external_ids.tmdb else {
                continue;
            };
            let mtype = match hit.media_type.as_deref() {
                Some("series") | Some("tv") => MediaType::Series,
                _ => MediaType::Movie,
            };
            let kind = if mtype == MediaType::Series {
                "series"
            } else {
                "movie"
            };
            results.push(MediaSummary {
                native_id: format!("{kind}:tmdb:{tmdb_id}"),
                plugin_id: None,
                media_type: mtype,
                is_anime: false,
                title: hit.title,
                original_title: hit.original_title,
                year: hit.year,
                poster: hit.poster,
                backdrop: None,
                logo: None,
                rating: None,
                external_ids: Some(hit.external_ids),
            });
        }

        // 2. Merge IMDb hits into overlapping TMDB entries (upgrading external_ids.imdb), or append unique entries.
        for hit in imdb_hits {
            let Some(ref imdb_id) = hit.external_ids.imdb else {
                continue;
            };
            let mtype = match hit.media_type.as_deref() {
                Some("series") | Some("tv") => MediaType::Series,
                _ => MediaType::Movie,
            };
            if let Some(idx) = find_overlap(
                &results,
                &hit.title,
                hit.original_title.as_deref(),
                hit.year,
                mtype,
            ) {
                let existing = &mut results[idx];
                let ids = existing.external_ids.get_or_insert_with(ExternalIds::default);
                if ids.imdb.is_none() {
                    ids.imdb = Some(imdb_id.clone());
                }
                if existing.poster.is_none() {
                    existing.poster = hit.poster;
                }
                if existing.original_title.is_none() && hit.title != existing.title {
                    existing.original_title = Some(hit.title);
                }
            } else {
                let kind = if mtype == MediaType::Series {
                    "series"
                } else {
                    "movie"
                };
                results.push(MediaSummary {
                    native_id: format!("{kind}:{imdb_id}"),
                    plugin_id: None,
                    media_type: mtype,
                    is_anime: false,
                    title: hit.title,
                    original_title: hit.original_title,
                    year: hit.year,
                    poster: hit.poster,
                    backdrop: None,
                    logo: None,
                    rating: None,
                    external_ids: Some(hit.external_ids),
                });
            }
        }

        // 3. Merge AniList hits (tagging overlapping items as anime + attaching anilist ID) or append anime-only entries.
        for hit in anilist_hits {
            let Some(al_id) = hit.external_ids.anilist else {
                continue;
            };
            let mtype = match hit.media_type.as_deref() {
                Some("movie") => MediaType::Movie,
                _ => MediaType::Series,
            };
            if let Some(idx) = find_overlap(
                &results,
                &hit.title,
                hit.original_title.as_deref(),
                hit.year,
                mtype,
            ) {
                let existing = &mut results[idx];
                existing.is_anime = true;
                let ids = existing.external_ids.get_or_insert_with(ExternalIds::default);
                if ids.anilist.is_none() {
                    ids.anilist = Some(al_id);
                }
                if existing.poster.is_none() {
                    existing.poster = hit.poster;
                }
            } else {
                results.push(MediaSummary {
                    native_id: format!("anime:anilist:{al_id}"),
                    plugin_id: None,
                    media_type: mtype,
                    is_anime: true,
                    title: hit.title,
                    original_title: hit.original_title,
                    year: hit.year,
                    poster: hit.poster,
                    backdrop: None,
                    logo: None,
                    rating: None,
                    external_ids: Some(hit.external_ids),
                });
            }
        }

        results.truncate(24);
        results
    }

    /// Resolves a full localized `MediaDetail` for `Titles Container` `native_id`s:
    /// - `movie:tmdb:<id>` / `series:tmdb:<id>`
    /// - `movie:tt<id>` / `series:tt<id>` (via TMDB when key available, else falls back to Cinemeta)
    /// - `anime:anilist:<id>` (via AniList + AniZip episode/ID mapping)
    pub async fn resolve_titles_container_detail(
        &self,
        native_id: &str,
        preferred_lang: &str,
        tmdb_api_key: Option<&str>,
    ) -> VesselResult<Option<MediaDetail>> {
        let clean_key = tmdb_api_key.map(str::trim).filter(|k| !k.is_empty());

        let (media_type, is_anime, canonical) = if let Some(rest) =
            native_id.strip_prefix("movie:tmdb:")
        {
            let Ok(id) = rest.trim().parse::<u64>() else {
                return Ok(None);
            };
            let Some(key) = clean_key else {
                return Ok(None);
            };
            let meta = self
                .fetch_tmdb_by_id(id, MediaType::Movie, preferred_lang, key)
                .await?;
            (MediaType::Movie, false, meta)
        } else if let Some(rest) = native_id.strip_prefix("series:tmdb:") {
            let Ok(id) = rest.trim().parse::<u64>() else {
                return Ok(None);
            };
            let Some(key) = clean_key else {
                return Ok(None);
            };
            let meta = self
                .fetch_tmdb_by_id(id, MediaType::Series, preferred_lang, key)
                .await?;
            (MediaType::Series, false, meta)
        } else if let Some(rest) = native_id.strip_prefix("anime:anilist:") {
            let Ok(id) = rest.trim().parse::<u64>() else {
                return Ok(None);
            };
            let mut meta = self.fetch_anilist_by_id(id).await?;
            if let Some(ref mut m) = meta {
                self.enrich_anime_episodes_by("anilist_id", id, preferred_lang, clean_key, m)
                    .await;
            }
            let mt = if meta
                .as_ref()
                .is_some_and(|m| m.episodes.len() == 1 && m.season_spans.is_empty())
            {
                MediaType::Movie
            } else {
                MediaType::Series
            };
            (mt, true, meta)
        } else if let Some(imdb_id) = native_id
            .strip_prefix("movie:")
            .filter(|id| id.starts_with("tt"))
        {
            let meta = if let Some(key) = clean_key {
                self.fetch_tmdb_by_imdb(imdb_id, MediaType::Movie, preferred_lang, key)
                    .await
                    .ok()
                    .flatten()
            } else {
                None
            };
            (MediaType::Movie, false, meta)
        } else if let Some(imdb_id) = native_id
            .strip_prefix("series:")
            .filter(|id| id.starts_with("tt"))
        {
            let meta = if let Some(key) = clean_key {
                self.fetch_tmdb_by_imdb(imdb_id, MediaType::Series, preferred_lang, key)
                    .await
                    .ok()
                    .flatten()
            } else {
                None
            };
            (MediaType::Series, false, meta)
        } else {
            return Ok(None);
        };

        let Some(mut meta) = canonical else {
            return Ok(None);
        };

        // Detect anime from TMDB Animation genre + Japanese original title or AniList ID.
        let detected_anime = is_anime
            || meta.external_ids.anilist.is_some()
            || (meta
                .genres
                .iter()
                .any(|g| g.eq_ignore_ascii_case("animation") || g.eq_ignore_ascii_case("animasyon"))
                && meta.original_title.as_deref().is_some_and(|o| {
                    o.chars().any(|c| ('\u{3040}'..='\u{30FF}').contains(&c) || ('\u{4E00}'..='\u{9FFF}').contains(&c))
                }));

        // If TV series has no episodes from TMDB (or anime has spans), ensure at least canonical episode slots.
        let id_token = if let Some(ref imdb) = meta.external_ids.imdb {
            imdb.clone()
        } else if let Some(tmdb) = meta.external_ids.tmdb {
            format!("tmdb:{tmdb}")
        } else if let Some(al) = meta.external_ids.anilist {
            format!("anilist:{al}")
        } else {
            native_id.to_owned()
        };

        let episodes: Vec<Episode> = match media_type {
            MediaType::Movie => vec![Episode {
                stream_id: format!("movie:{id_token}"),
                season: 1,
                episode: 1,
                absolute_episode: Some(1),
                title: Some(meta.title.clone()),
                overview: meta.synopsis.clone(),
                thumbnail: meta.backdrop.clone().or_else(|| meta.poster.clone()),
                air_date: None,
                tags: Vec::new(),
            }],
            MediaType::Series | MediaType::Live => {
                if !meta.episodes.is_empty() {
                    meta.episodes.sort_by_key(|e| (e.season, e.episode));
                    meta.episodes
                        .into_iter()
                        .map(|ep| Episode {
                            stream_id: format!("series:{id_token}:{}:{}", ep.season, ep.episode),
                            season: ep.season,
                            episode: ep.episode,
                            absolute_episode: ep.absolute_episode,
                            title: ep.title,
                            overview: ep.overview,
                            thumbnail: ep.thumbnail,
                            air_date: ep.air_date,
                            tags: Vec::new(),
                        })
                        .collect()
                } else {
                    let mut out = Vec::new();
                    let mut abs = 1u32;
                    for span in &meta.season_spans {
                        for ep_num in 1..=span.episode_count {
                            out.push(Episode {
                                stream_id: format!(
                                    "series:{id_token}:{}:{}",
                                    span.season, ep_num
                                ),
                                season: span.season,
                                episode: ep_num,
                                absolute_episode: Some(abs),
                                title: None,
                                overview: None,
                                thumbnail: None,
                                air_date: None,
                                tags: Vec::new(),
                            });
                            abs += 1;
                        }
                    }
                    out
                }
            }
        };

        Ok(Some(MediaDetail {
            native_id: native_id.to_owned(),
            plugin_id: None,
            media_type,
            is_anime: detected_anime,
            title: meta.title,
            original_title: meta.original_title,
            year: meta.year,
            synopsis: meta.synopsis,
            poster: meta.poster,
            backdrop: meta.backdrop,
            logo: meta.logo,
            trailer_url: meta.trailer_url,
            genres: meta.genres,
            rating: meta.rating,
            status: None,
            content_rating: ContentRating::Sfw,
            external_ids: meta.external_ids,
            seasons: None,
            episodes,
            relations: Vec::new(),
        }))
    }

    /// Fetches a language-agnostic map of `iso_639_1 -> localized title` from TMDB `/translations`
    /// (when a TMDB ID & key are available) so cross-source search can query any language plugin
    /// using its native localized title without hardcoding specific languages.
    pub async fn fetch_localized_titles(
        &self,
        external_ids: &ExternalIds,
        media_type: MediaType,
        tmdb_api_key: Option<&str>,
    ) -> BTreeMap<String, String> {
        let mut titles = BTreeMap::new();
        let Some(key) = tmdb_api_key.map(str::trim).filter(|k| !k.is_empty()) else {
            return titles;
        };

        let mut tmdb_id = external_ids.tmdb;
        let kind = match media_type {
            MediaType::Movie => "movie",
            MediaType::Series | MediaType::Live => "tv",
        };

        if tmdb_id.is_none()
            && let Some(ref imdb_id) = external_ids.imdb
        {
            let find_url = format!(
                "{}/find/{}?external_source=imdb_id",
                self.endpoints.tmdb_api_base, imdb_id
            );
            if let Ok(resp) = apply_tmdb_auth(self.http.get(&find_url), key)
                .timeout(Duration::from_secs(4))
                .send()
                .await
                && resp.status().is_success()
                && let Ok(val) = resp.json::<serde_json::Value>().await
            {
                let key_name = if kind == "movie" {
                    "movie_results"
                } else {
                    "tv_results"
                };
                tmdb_id = val
                    .get(key_name)
                    .and_then(|v| v.as_array())
                    .and_then(|arr| arr.first())
                    .and_then(|item| item.get("id"))
                    .and_then(|v| v.as_u64());
            }
        }

        let Some(id) = tmdb_id else {
            return titles;
        };

        let url = format!("{}/{kind}/{id}/translations", self.endpoints.tmdb_api_base);
        let Ok(resp) = apply_tmdb_auth(self.http.get(&url), key)
            .timeout(Duration::from_secs(4))
            .send()
            .await
        else {
            return titles;
        };
        if !resp.status().is_success() {
            return titles;
        }
        let Ok(val) = resp.json::<serde_json::Value>().await else {
            return titles;
        };
        if let Some(arr) = val.get("translations").and_then(|v| v.as_array()) {
            for entry in arr {
                let Some(iso) = entry
                    .get("iso_639_1")
                    .and_then(|v| v.as_str())
                    .map(|s| s.trim().to_ascii_lowercase())
                    .filter(|s| !s.is_empty())
                else {
                    continue;
                };
                let localized = entry
                    .get("data")
                    .and_then(|d| {
                        d.get("title")
                            .or_else(|| d.get("name"))
                            .and_then(|v| v.as_str())
                    })
                    .map(str::trim)
                    .filter(|s| !s.is_empty());
                if let Some(t) = localized {
                    titles.entry(iso).or_insert_with(|| t.to_owned());
                }
            }
        }
        titles
    }
}

fn json_u64(val: Option<&serde_json::Value>) -> Option<u64> {
    let v = val?;
    v.as_u64()
        .or_else(|| v.as_str()?.trim().parse::<u64>().ok())
}

fn parse_tmdb_id_from_href(href: &str, mtype: &str) -> Option<u64> {
    let prefix = format!("/{mtype}/");
    let rest = href.split(&prefix).nth(1)?;
    let digits: String = rest.chars().take_while(|c| c.is_ascii_digit()).collect();
    digits.parse::<u64>().ok()
}

fn simkl_ids_to_external(simkl_id: u64, ids: &SimklIds) -> ExternalIds {
    ExternalIds {
        simkl: Some(simkl_id),
        imdb: ids.imdb.clone().filter(|s| !s.trim().is_empty()),
        tmdb: json_u64(ids.tmdb.as_ref()),
        mal: json_u64(ids.mal.as_ref()),
        anilist: json_u64(ids.anilist.as_ref()),
        kitsu: json_u64(ids.kitsu.as_ref()),
        ..ExternalIds::default()
    }
}

fn simkl_to_canonical(simkl_id: u64, d: SimklDetail) -> CanonicalMetadata {
    let external_ids = d
        .ids
        .as_ref()
        .map(|ids| simkl_ids_to_external(simkl_id, ids))
        .unwrap_or(ExternalIds {
            simkl: Some(simkl_id),
            ..ExternalIds::default()
        });
    let season_spans = d
        .total_episodes
        .filter(|c| *c > 0)
        .map(|c| {
            vec![SeasonSpan {
                season: 1,
                episode_count: c,
            }]
        })
        .unwrap_or_default();
    CanonicalMetadata {
        canonical_id: format!("simkl:{simkl_id}"),
        external_ids,
        title: d
            .en_title
            .or(d.title)
            .unwrap_or_else(|| format!("Simkl #{simkl_id}")),
        original_title: None,
        year: d.year,
        synopsis: d.overview.filter(|s| !s.trim().is_empty()),
        synopsis_lang: Some("en".into()),
        poster: d
            .poster
            .map(|p| format!("https://simkl.in/posters/{p}_m.jpg")),
        backdrop: d
            .fanart
            .map(|f| format!("https://simkl.in/fanart/{f}_medium.jpg")),
        logo: None,
        trailer_url: None,
        genres: d.genres,
        rating: d.ratings.and_then(|r| r.simkl).and_then(|s| s.rating),
        season_spans,
        episodes: Vec::new(),
    }
}

fn jikan_to_canonical(a: JikanAnime) -> CanonicalMetadata {
    let year = a
        .year
        .or_else(|| parse_year_prefix(a.aired.as_ref().and_then(|x| x.from.as_deref())));
    let poster = a.images.and_then(|imgs| {
        imgs.jpg
            .and_then(|j| j.large_image_url.or(j.image_url))
            .or_else(|| imgs.webp.and_then(|w| w.large_image_url.or(w.image_url)))
    });
    let title = a
        .title_english
        .clone()
        .or_else(|| a.title.clone())
        .unwrap_or_else(|| format!("MAL #{}", a.mal_id));
    let season_spans = a
        .episodes
        .filter(|c| *c > 0)
        .map(|c| {
            vec![SeasonSpan {
                season: 1,
                episode_count: c,
            }]
        })
        .unwrap_or_default();
    let trailer_url = a.trailer.and_then(|t| {
        t.youtube_id
            .as_deref()
            .and_then(youtube_watch_url)
            .or_else(|| t.url.as_deref().and_then(youtube_watch_url))
    });
    CanonicalMetadata {
        canonical_id: format!("mal:{}", a.mal_id),
        external_ids: ExternalIds {
            mal: Some(a.mal_id),
            ..ExternalIds::default()
        },
        title,
        original_title: a.title_japanese.or(a.title),
        year,
        synopsis: a.synopsis.filter(|s| !s.trim().is_empty()),
        synopsis_lang: Some("en".into()),
        poster,
        backdrop: None,
        logo: None,
        trailer_url,
        genres: a.genres.into_iter().map(|g| g.name).collect(),
        rating: a.score,
        season_spans,
        episodes: Vec::new(),
    }
}

fn kitsu_to_canonical(item: KitsuItem) -> Option<CanonicalMetadata> {
    let id = item.id.trim().parse::<u64>().ok()?;
    let attrs = item.attributes;
    let title = attrs
        .titles
        .get("en")
        .and_then(|o| o.clone())
        .or_else(|| attrs.titles.get("en_jp").and_then(|o| o.clone()))
        .or(attrs.canonical_title.clone())
        .unwrap_or_else(|| format!("Kitsu #{id}"));
    let original_title = attrs
        .titles
        .get("ja_jp")
        .and_then(|o| o.clone())
        .or(attrs.canonical_title);
    let poster = attrs
        .poster_image
        .and_then(|i| i.large.or(i.original).or(i.medium));
    let backdrop = attrs
        .cover_image
        .and_then(|i| i.large.or(i.original).or(i.medium));
    let rating = attrs
        .average_rating
        .as_deref()
        .and_then(|s| s.parse::<f32>().ok())
        .map(|v| v / 10.0);
    let season_spans = attrs
        .episode_count
        .filter(|c| *c > 0)
        .map(|c| {
            vec![SeasonSpan {
                season: 1,
                episode_count: c,
            }]
        })
        .unwrap_or_default();
    Some(CanonicalMetadata {
        canonical_id: format!("kitsu:{id}"),
        external_ids: ExternalIds {
            kitsu: Some(id),
            ..ExternalIds::default()
        },
        title,
        original_title,
        year: parse_year_prefix(attrs.start_date.as_deref()),
        synopsis: attrs.synopsis.filter(|s| !s.trim().is_empty()),
        synopsis_lang: Some("en".into()),
        poster,
        backdrop,
        logo: None,
        trailer_url: attrs
            .youtube_video_id
            .as_deref()
            .and_then(youtube_watch_url),
        genres: Vec::new(),
        rating,
        season_spans,
        episodes: Vec::new(),
    })
}
