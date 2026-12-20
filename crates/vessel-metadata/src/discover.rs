//! External discovery catalogs (TMDB, Cinemeta, AniList) and weekly airing schedules.

use std::time::{Duration, SystemTime, UNIX_EPOCH};

use serde::{Deserialize, Serialize};
use vessel_domain::{ExternalIds, MediaType, VesselError, VesselResult};

use crate::clients::MetaEndpoints;

const DISCOVER_TIMEOUT: Duration = Duration::from_secs(10);

/// Filter parameters for external discovery catalogs independent of installed streaming plugins.
#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(default, rename_all = "camelCase")]
pub struct DiscoverCatalogQuery {
    /// `"movie" | "series" | "anime"`
    pub media_type: String,
    /// Optional genre label (e.g., `"Action"`, `"Drama"`, `"Sci-Fi"`).
    pub genre: Option<String>,
    /// Optional release year (e.g., `2025`).
    pub year: Option<u16>,
    /// `"popular" | "rating" | "latest"`
    pub sort: String,
    /// Optional ISO-639-1 original language filter (e.g., `"tr"`, `"ko"`, `"ja"`, `"en"`).
    pub language: Option<String>,
    /// Optional minimum vote/rating filter (e.g., `7`).
    pub min_rating: Option<u8>,
    /// 1-based page number.
    pub page: u32,
}

/// Single media entry returned by the Discover Catalog engine.
#[derive(Debug, Clone, PartialEq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct DiscoverCatalogItem {
    pub canonical_id: String,
    pub native_id: String,
    pub provider: String,
    pub title: String,
    pub media_type: MediaType,
    pub is_anime: bool,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub poster: Option<String>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub backdrop: Option<String>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub year: Option<u16>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub rating: Option<f32>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub synopsis: Option<String>,
    #[serde(default)]
    pub genres: Vec<String>,
    pub external_ids: ExternalIds,
}

/// Paginated response for Discover Catalog browsing.
#[derive(Debug, Clone, Default, PartialEq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct DiscoverCatalogPage {
    pub items: Vec<DiscoverCatalogItem>,
    pub page: u32,
    pub has_more: bool,
    pub source: String,
}

/// Upcoming or today's airing episode entry for the Discover release calendar.
#[derive(Debug, Clone, PartialEq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct AiringScheduleEntry {
    pub id: String,
    pub title: String,
    pub media_type: MediaType,
    pub is_anime: bool,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub poster: Option<String>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub episode: Option<u32>,
    pub airing_at_epoch_ms: i64,
    pub source: String,
    pub plugin_id: String,
    pub native_id: String,
}

fn build_http() -> VesselResult<reqwest::Client> {
    vessel_domain::http_client_builder()
        .connect_timeout(Duration::from_secs(5))
        .timeout(DISCOVER_TIMEOUT)
        .build()
        .map_err(|e| VesselError::Network(format!("build discover client: {e}")))
}

/// Queries TMDB (when key available), AniList (for anime), or keyless Cinemeta for Discover catalogs.
pub async fn fetch_discover_catalog(
    endpoints: &MetaEndpoints,
    query: &DiscoverCatalogQuery,
    preferred_lang: &str,
    tmdb_api_key: Option<&str>,
) -> VesselResult<DiscoverCatalogPage> {
    let page = query.page.max(1);
    let mtype = query.media_type.trim().to_ascii_lowercase();
    if mtype == "anime" {
        return fetch_anilist_discover(endpoints, query, page).await;
    }

    if let Some(key) = tmdb_api_key.map(str::trim).filter(|s| !s.is_empty())
        && let Ok(res) = fetch_tmdb_discover(endpoints, query, preferred_lang, key, page).await
        && !res.items.is_empty()
    {
        return Ok(res);
    }

    fetch_cinemeta_discover(endpoints, query, page).await
}

async fn fetch_anilist_discover(
    endpoints: &MetaEndpoints,
    query: &DiscoverCatalogQuery,
    page: u32,
) -> VesselResult<DiscoverCatalogPage> {
    let http = build_http()?;
    let sort = match query.sort.as_str() {
        "rating" => "SCORE_DESC",
        "latest" => "START_DATE_DESC",
        _ => "TRENDING_DESC",
    };
    let gql = r#"
        query ($page: Int, $sort: [MediaSort], $genre: String, $year: Int, $minScore: Int) {
            Page(page: $page, perPage: 24) {
                pageInfo { hasNextPage }
                media(type: ANIME, sort: $sort, genre: $genre, seasonYear: $year, averageScore_greater: $minScore, isAdult: false) {
                    id
                    idMal
                    format
                    seasonYear
                    averageScore
                    description(asHtml: false)
                    genres
                    title { romaji english }
                    coverImage { extraLarge large }
                    bannerImage
                }
            }
        }
    "#;
    let mut vars = serde_json::json!({
        "page": page,
        "sort": [sort],
    });
    if let Some(g) = query.genre.as_deref().map(str::trim).filter(|s| !s.is_empty()) {
        vars["genre"] = serde_json::Value::String(g.to_owned());
    }
    if let Some(y) = query.year {
        vars["year"] = serde_json::Value::from(y);
    }
    if let Some(min_r) = query.min_rating.filter(|r| *r > 0) {
        vars["minScore"] = serde_json::Value::from((min_r as u32) * 10);
    }

    let resp = http
        .post(&endpoints.anilist_graphql)
        .json(&serde_json::json!({ "query": gql, "variables": vars }))
        .send()
        .await
        .map_err(|e| VesselError::Network(format!("anilist discover: {e}")))?;
    if !resp.status().is_success() {
        return Err(VesselError::Network(format!(
            "anilist discover HTTP {}",
            resp.status()
        )));
    }
    let val: serde_json::Value = resp
        .json()
        .await
        .map_err(|e| VesselError::Network(format!("decode anilist discover: {e}")))?;
    let has_more = val
        .pointer("/data/Page/pageInfo/hasNextPage")
        .and_then(|v| v.as_bool())
        .unwrap_or(false);
    let mut items = Vec::new();
    if let Some(arr) = val.pointer("/data/Page/media").and_then(|v| v.as_array()) {
        for m in arr {
            let Some(id) = m.get("id").and_then(|v| v.as_u64()) else {
                continue;
            };
            let title = m
                .pointer("/title/english")
                .and_then(|v| v.as_str())
                .or_else(|| m.pointer("/title/romaji").and_then(|v| v.as_str()))
                .unwrap_or("Anime")
                .to_owned();
            let fmt = m.get("format").and_then(|v| v.as_str()).unwrap_or("");
            let media_type = if fmt == "MOVIE" {
                MediaType::Movie
            } else {
                MediaType::Series
            };
            let rating = m
                .get("averageScore")
                .and_then(|v| v.as_f64())
                .map(|s| (s / 10.0) as f32);
            let genres = m
                .get("genres")
                .and_then(|v| v.as_array())
                .map(|gs| {
                    gs.iter()
                        .filter_map(|g| g.as_str().map(str::to_owned))
                        .collect()
                })
                .unwrap_or_default();
            items.push(DiscoverCatalogItem {
                canonical_id: format!("anilist:{id}"),
                native_id: format!("anilist:{id}"),
                provider: "anilist".into(),
                title,
                media_type,
                is_anime: true,
                poster: m
                    .pointer("/coverImage/extraLarge")
                    .or_else(|| m.pointer("/coverImage/large"))
                    .and_then(|v| v.as_str())
                    .map(str::to_owned),
                backdrop: m
                    .get("bannerImage")
                    .and_then(|v| v.as_str())
                    .map(str::to_owned),
                year: m
                    .get("seasonYear")
                    .and_then(|v| v.as_u64())
                    .and_then(|y| u16::try_from(y).ok()),
                rating,
                synopsis: m
                    .get("description")
                    .and_then(|v| v.as_str())
                    .map(str::to_owned),
                genres,
                external_ids: ExternalIds {
                    anilist: Some(id),
                    mal: m.get("idMal").and_then(|v| v.as_u64()),
                    ..Default::default()
                },
            });
        }
    }
    Ok(DiscoverCatalogPage {
        items,
        page,
        has_more,
        source: "anilist".into(),
    })
}

fn tmdb_genre_id(name: &str, is_tv: bool) -> Option<&'static str> {
    let g = name.trim().to_ascii_lowercase();
    match (g.as_str(), is_tv) {
        ("action", false) => Some("28"),
        ("action", true) => Some("10759"),
        ("adventure", false) => Some("12"),
        ("adventure", true) => Some("10759"),
        ("animation", _) => Some("16"),
        ("comedy", _) => Some("35"),
        ("crime", _) => Some("80"),
        ("documentary", _) => Some("99"),
        ("drama", _) => Some("18"),
        ("family", _) => Some("10751"),
        ("fantasy", false) => Some("14"),
        ("fantasy", true) => Some("10765"),
        ("horror", false) => Some("27"),
        ("mystery", _) => Some("9648"),
        ("romance", _) => Some("10749"),
        ("sci-fi" | "science fiction", false) => Some("878"),
        ("sci-fi" | "science fiction", true) => Some("10765"),
        ("thriller", false) => Some("53"),
        _ => None,
    }
}

async fn fetch_tmdb_discover(
    endpoints: &MetaEndpoints,
    query: &DiscoverCatalogQuery,
    preferred_lang: &str,
    api_key: &str,
    page: u32,
) -> VesselResult<DiscoverCatalogPage> {
    let http = build_http()?;
    let is_tv = query.media_type.eq_ignore_ascii_case("series");
    let kind = if is_tv { "tv" } else { "movie" };
    let sort_by = match query.sort.as_str() {
        "rating" => "vote_average.desc",
        "latest" => {
            if is_tv {
                "first_air_date.desc"
            } else {
                "primary_release_date.desc"
            }
        }
        _ => "popularity.desc",
    };
    let lang = if preferred_lang.starts_with("tr") {
        "tr-TR"
    } else {
        "en-US"
    };
    let mut params: Vec<(&str, String)> = vec![
        ("api_key", api_key.to_owned()),
        ("language", lang.to_owned()),
        ("sort_by", sort_by.to_owned()),
        ("page", page.to_string()),
        ("include_adult", "false".to_owned()),
    ];
    if query.sort == "rating" {
        params.push(("vote_count.gte", "150".to_owned()));
    }
    if let Some(min_r) = query.min_rating.filter(|r| *r > 0) {
        params.push(("vote_average.gte", min_r.to_string()));
    }
    if let Some(y) = query.year {
        params.push((
            if is_tv {
                "first_air_date_year"
            } else {
                "primary_release_year"
            },
            y.to_string(),
        ));
    }
    if let Some(lang_filter) = query
        .language
        .as_deref()
        .map(str::trim)
        .filter(|s| !s.is_empty())
    {
        params.push(("with_original_language", lang_filter.to_owned()));
    }
    if let Some(g) = query.genre.as_deref()
        && let Some(gid) = tmdb_genre_id(g, is_tv)
    {
        params.push(("with_genres", gid.to_owned()));
    }

    let url = format!("{}/discover/{kind}", endpoints.tmdb_api_base.trim_end_matches('/'));
    let resp = http
        .get(&url)
        .query(&params)
        .send()
        .await
        .map_err(|e| VesselError::Network(format!("tmdb discover: {e}")))?;
    if !resp.status().is_success() {
        return Err(VesselError::Network(format!(
            "tmdb discover HTTP {}",
            resp.status()
        )));
    }
    let val: serde_json::Value = resp
        .json()
        .await
        .map_err(|e| VesselError::Network(format!("decode tmdb discover: {e}")))?;
    let total_pages = val.get("total_pages").and_then(|v| v.as_u64()).unwrap_or(1) as u32;
    let img_base = endpoints.tmdb_image_base.trim_end_matches('/');
    let mut items = Vec::new();
    if let Some(arr) = val.get("results").and_then(|v| v.as_array()) {
        for row in arr {
            let Some(id) = row.get("id").and_then(|v| v.as_u64()) else {
                continue;
            };
            let title = row
                .get(if is_tv { "name" } else { "title" })
                .and_then(|v| v.as_str())
                .unwrap_or("Untitled")
                .to_owned();
            let date_str = row
                .get(if is_tv {
                    "first_air_date"
                } else {
                    "release_date"
                })
                .and_then(|v| v.as_str())
                .unwrap_or("");
            let year = date_str.get(0..4).and_then(|s| s.parse::<u16>().ok());
            items.push(DiscoverCatalogItem {
                canonical_id: format!("tmdb:{id}"),
                native_id: format!("tmdb:{kind}:{id}"),
                provider: "tmdb".into(),
                title,
                media_type: if is_tv {
                    MediaType::Series
                } else {
                    MediaType::Movie
                },
                is_anime: false,
                poster: row
                    .get("poster_path")
                    .and_then(|v| v.as_str())
                    .map(|p| format!("{img_base}/w500{p}")),
                backdrop: row
                    .get("backdrop_path")
                    .and_then(|v| v.as_str())
                    .map(|p| format!("{img_base}/w1280{p}")),
                year,
                rating: row
                    .get("vote_average")
                    .and_then(|v| v.as_f64())
                    .filter(|v| *v > 0.0)
                    .map(|v| v as f32),
                synopsis: row
                    .get("overview")
                    .and_then(|v| v.as_str())
                    .filter(|s| !s.trim().is_empty())
                    .map(str::to_owned),
                genres: Vec::new(),
                external_ids: ExternalIds {
                    tmdb: Some(id),
                    ..Default::default()
                },
            });
        }
    }
    Ok(DiscoverCatalogPage {
        items,
        page,
        has_more: page < total_pages,
        source: "tmdb".into(),
    })
}

async fn fetch_cinemeta_discover(
    endpoints: &MetaEndpoints,
    query: &DiscoverCatalogQuery,
    page: u32,
) -> VesselResult<DiscoverCatalogPage> {
    let http = build_http()?;
    let is_tv = query.media_type.eq_ignore_ascii_case("series");
    let kind = if is_tv { "series" } else { "movie" };
    let catalog = match query.sort.as_str() {
        "rating" => "imdbRating",
        "latest" => "year",
        _ => "top",
    };
    let skip = (page.saturating_sub(1)) * 20;
    let mut extras = Vec::new();
    if let Some(g) = query.genre.as_deref().map(str::trim).filter(|s| !s.is_empty()) {
        extras.push(format!("genre={}", g.replace(' ', "%20")));
    }
    if skip > 0 {
        extras.push(format!("skip={skip}"));
    }
    let base = endpoints.cinemeta_base.trim_end_matches('/');
    let url = if extras.is_empty() {
        format!("{base}/catalog/{kind}/{catalog}.json")
    } else {
        format!("{base}/catalog/{kind}/{catalog}/{}.json", extras.join("&"))
    };
    let resp = http
        .get(&url)
        .send()
        .await
        .map_err(|e| VesselError::Network(format!("cinemeta discover: {e}")))?;
    if !resp.status().is_success() {
        return Err(VesselError::Network(format!(
            "cinemeta discover HTTP {}",
            resp.status()
        )));
    }
    let val: serde_json::Value = resp
        .json()
        .await
        .map_err(|e| VesselError::Network(format!("decode cinemeta discover: {e}")))?;
    let mut items = Vec::new();
    let mut raw_count = 0usize;
    if let Some(arr) = val.get("metas").and_then(|v| v.as_array()) {
        raw_count = arr.len();
        for row in arr {
            let Some(imdb_id) = row.get("id").and_then(|v| v.as_str()) else {
                continue;
            };
            let title = row
                .get("name")
                .and_then(|v| v.as_str())
                .unwrap_or("Untitled")
                .to_owned();
            let year = row
                .get("releaseInfo")
                .or_else(|| row.get("year"))
                .and_then(|v| {
                    v.as_u64()
                        .or_else(|| v.as_str().and_then(|s| s.get(0..4)?.parse().ok()))
                })
                .and_then(|y| u16::try_from(y).ok());
            if let Some(filter_year) = query.year
                && year != Some(filter_year)
            {
                continue;
            }
            let rating = row
                .get("imdbRating")
                .and_then(|v| {
                    v.as_f64()
                        .or_else(|| v.as_str().and_then(|s| s.parse().ok()))
                })
                .map(|r| r as f32);
            if let Some(min_r) = query.min_rating.filter(|r| *r > 0)
                && rating.unwrap_or(0.0) < min_r as f32
            {
                continue;
            }
            let genres = row
                .get("genres")
                .and_then(|v| v.as_array())
                .map(|gs| {
                    gs.iter()
                        .filter_map(|g| g.as_str().map(str::to_owned))
                        .collect()
                })
                .unwrap_or_default();
            items.push(DiscoverCatalogItem {
                canonical_id: format!("imdb:{imdb_id}"),
                native_id: format!("{kind}:{imdb_id}"),
                provider: "cinemeta".into(),
                title,
                media_type: if is_tv {
                    MediaType::Series
                } else {
                    MediaType::Movie
                },
                is_anime: false,
                poster: row
                    .get("poster")
                    .and_then(|v| v.as_str())
                    .map(str::to_owned),
                backdrop: row
                    .get("background")
                    .and_then(|v| v.as_str())
                    .map(str::to_owned),
                year,
                rating,
                synopsis: row
                    .get("description")
                    .and_then(|v| v.as_str())
                    .filter(|s| !s.trim().is_empty())
                    .map(str::to_owned),
                genres,
                external_ids: ExternalIds {
                    imdb: Some(imdb_id.to_owned()),
                    ..Default::default()
                },
            });
        }
    }
    Ok(DiscoverCatalogPage {
        items,
        page,
        has_more: raw_count >= 20,
        source: "cinemeta".into(),
    })
}

/// Fetches the upcoming 7-day seasonal anime airing schedule from AniList (keyless).
pub async fn fetch_weekly_anime_airing_schedule(
    endpoints: &MetaEndpoints,
) -> VesselResult<Vec<AiringScheduleEntry>> {
    let http = build_http()?;
    let now_secs = SystemTime::now()
        .duration_since(UNIX_EPOCH)
        .map(|d| d.as_secs() as i64)
        .unwrap_or(0);
    let end_secs = now_secs + 7 * 86_400;
    let gql = r#"
        query ($start: Int, $end: Int) {
            Page(page: 1, perPage: 40) {
                airingSchedules(airingAt_greater: $start, airingAt_lesser: $end, sort: TIME) {
                    id
                    episode
                    airingAt
                    media {
                        id
                        isAdult
                        title { english romaji }
                        coverImage { large }
                    }
                }
            }
        }
    "#;
    let resp = http
        .post(&endpoints.anilist_graphql)
        .json(&serde_json::json!({
            "query": gql,
            "variables": { "start": now_secs, "end": end_secs }
        }))
        .send()
        .await
        .map_err(|e| VesselError::Network(format!("anilist airing schedule: {e}")))?;
    if !resp.status().is_success() {
        return Err(VesselError::Network(format!(
            "anilist schedule HTTP {}",
            resp.status()
        )));
    }
    let val: serde_json::Value = resp
        .json()
        .await
        .map_err(|e| VesselError::Network(format!("decode anilist schedule: {e}")))?;
    let mut out = Vec::new();
    if let Some(arr) = val
        .pointer("/data/Page/airingSchedules")
        .and_then(|v| v.as_array())
    {
        for row in arr {
            let Some(media) = row.get("media") else {
                continue;
            };
            if media.get("isAdult").and_then(|v| v.as_bool()) == Some(true) {
                continue;
            }
            let Some(al_id) = media.get("id").and_then(|v| v.as_u64()) else {
                continue;
            };
            let title = media
                .pointer("/title/english")
                .and_then(|v| v.as_str())
                .or_else(|| media.pointer("/title/romaji").and_then(|v| v.as_str()))
                .unwrap_or("Anime")
                .to_owned();
            let airing_at = row.get("airingAt").and_then(|v| v.as_i64()).unwrap_or(0);
            out.push(AiringScheduleEntry {
                id: format!("anilist-air-{al_id}-{}", row.get("episode").and_then(|v| v.as_u64()).unwrap_or(0)),
                title,
                media_type: MediaType::Series,
                is_anime: true,
                poster: media
                    .pointer("/coverImage/large")
                    .and_then(|v| v.as_str())
                    .map(str::to_owned),
                episode: row
                    .get("episode")
                    .and_then(|v| v.as_u64())
                    .and_then(|e| u32::try_from(e).ok()),
                airing_at_epoch_ms: airing_at * 1000,
                source: "anilist".into(),
                plugin_id: "titles-container".into(),
                native_id: format!("anilist:{al_id}"),
            });
        }
    }
    Ok(out)
}
