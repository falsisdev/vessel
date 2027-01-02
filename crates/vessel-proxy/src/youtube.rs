//! Native YouTube video & live stream resolver via multi-client InnerTube API.
//!
//! Resolves any YouTube URL (`watch?v=`, `youtu.be/`, `/embed/`, `/shorts/`, `/live/`, `/v/`)
//! into a directly playable adaptive HLS manifest (with audio, up to 1080p60 + live support)
//! or verified progressive MP4 fallback, plus official WebVTT caption tracks.

use std::collections::{BTreeMap, HashSet};
use std::time::Duration;

use reqwest::header::{CONTENT_TYPE, RANGE, USER_AGENT};
use url::Url;
use vessel_domain::{StreamKind, SubtitleFormat, SubtitleSource, SubtitleTrack};

const INNERTUBE_PLAYER_ENDPOINT: &str =
    "https://www.youtube.com/youtubei/v1/player?prettyPrint=false";
const INNERTUBE_TIMEOUT: Duration = Duration::from_secs(8);
const PROBE_TIMEOUT: Duration = Duration::from_secs(5);

/// Resolved upstream YouTube playback target returned by [`resolve_youtube_playback`].
#[derive(Debug, Clone)]
pub struct ResolvedYouTubePlayback {
    pub video_id: String,
    pub stream_url: String,
    pub kind: StreamKind,
    pub user_agent: String,
    pub quality: Option<String>,
    pub is_live: bool,
    pub title: Option<String>,
    pub subtitles: Vec<SubtitleTrack>,
}

/// Prepared local proxy playback target for a YouTube video.
#[derive(Debug, Clone)]
pub struct PreparedYouTubePlayback {
    pub playback_url: String,
    pub kind: StreamKind,
    pub is_live: bool,
    pub subtitles: Vec<SubtitleTrack>,
}

struct InnerTubeClientProfile {
    name: &'static str,
    user_agent: &'static str,
    client_json: fn() -> serde_json::Value,
}

fn client_profiles() -> &'static [InnerTubeClientProfile] {
    static PROFILES: &[InnerTubeClientProfile] = &[
        // Primary: returns full H.264 + AAC HLS master playlists (VOD up to 1080p60 + Live)
        // without GVS PO-token 403 rejection.
        InnerTubeClientProfile {
            name: "IOS_PRODUCER",
            user_agent: "com.google.ios.youtubeproducer/0.147.945 (iPhone16,2; U; CPU iOS 18_3_2 like Mac OS X;)",
            client_json: || {
                serde_json::json!({
                    "clientName": "IOS_PRODUCER",
                    "clientVersion": "0.147.945",
                    "deviceMake": "Apple",
                    "deviceModel": "iPhone16,2",
                    "osName": "iPhone",
                    "osVersion": "18.3.2.22D82",
                    "hl": "en",
                    "gl": "US"
                })
            },
        },
        // Secondary: visionOS client (HLS + high-bitrate formats when available).
        InnerTubeClientProfile {
            name: "VISIONOS",
            user_agent: "Mozilla/5.0 (Macintosh; Intel Mac OS X 15_7_3) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/26.0 Safari/605.1.15",
            client_json: || {
                serde_json::json!({
                    "clientName": "VISIONOS",
                    "clientVersion": "1.02",
                    "deviceMake": "Apple",
                    "deviceModel": "RealityDevice17,1",
                    "osName": "visionOS",
                    "osVersion": "26.5.23O471",
                    "hl": "en",
                    "gl": "US"
                })
            },
        },
        // Tertiary: standard iOS client (HLS VOD & live fallback).
        InnerTubeClientProfile {
            name: "IOS",
            user_agent: "com.google.ios.youtube/21.26.4 (iPhone16,2; U; CPU iOS 18_3_2 like Mac OS X;)",
            client_json: || {
                serde_json::json!({
                    "clientName": "IOS",
                    "clientVersion": "21.26.4",
                    "deviceMake": "Apple",
                    "deviceModel": "iPhone16,2",
                    "osName": "iPhone",
                    "osVersion": "18.3.2.22D82",
                    "hl": "en",
                    "gl": "US"
                })
            },
        },
        // Quaternary: Android client (live HLS fallback + progressive formats).
        InnerTubeClientProfile {
            name: "ANDROID",
            user_agent: "com.google.android.youtube/21.26.364 (Linux; U; Android 11) gzip",
            client_json: || {
                serde_json::json!({
                    "clientName": "ANDROID",
                    "clientVersion": "21.26.364",
                    "androidSdkVersion": 30,
                    "osName": "Android",
                    "osVersion": "11",
                    "hl": "en",
                    "gl": "US"
                })
            },
        },
        // Final fallback: Android VR (occasionally returns progressive MP4 when others omit HLS).
        InnerTubeClientProfile {
            name: "ANDROID_VR",
            user_agent: "com.google.android.apps.youtube.vr.oculus/1.65.10 (Linux; U; Android 12L; eureka-user Build/SQ3A.220605.009.A1) gzip",
            client_json: || {
                serde_json::json!({
                    "clientName": "ANDROID_VR",
                    "clientVersion": "1.65.10",
                    "deviceMake": "Oculus",
                    "deviceModel": "Quest 3",
                    "androidSdkVersion": 32,
                    "osName": "Android",
                    "osVersion": "12L",
                    "hl": "en",
                    "gl": "US"
                })
            },
        },
    ];
    PROFILES
}

/// Validates a YouTube video ID (`6..=20` URL-safe ASCII characters).
pub fn is_valid_youtube_id(id: &str) -> bool {
    let trimmed = id.trim();
    let len = trimmed.len();
    if !(6..=20).contains(&len) {
        return false;
    }
    if matches!(
        trimmed.to_ascii_lowercase().as_str(),
        "watch" | "embed" | "shorts" | "playlist" | "channel" | "results" | "feed" | "live"
    ) {
        return false;
    }
    trimmed
        .bytes()
        .all(|b| b.is_ascii_alphanumeric() || b == b'-' || b == b'_')
}

/// Extracts a validated YouTube video ID from any supported YouTube URL format.
pub fn extract_youtube_video_id(raw_url: &str) -> Option<String> {
    let trimmed = raw_url.trim();
    if trimmed.is_empty() {
        return None;
    }
    let parsed = Url::parse(trimmed).ok()?;
    if !matches!(parsed.scheme(), "http" | "https") {
        return None;
    }
    let host = parsed.host_str()?.to_ascii_lowercase();
    let is_short_host = host == "youtu.be" || host == "www.youtu.be";
    let is_yt_host = matches!(
        host.as_str(),
        "youtube.com"
            | "www.youtube.com"
            | "m.youtube.com"
            | "music.youtube.com"
            | "youtube-nocookie.com"
            | "www.youtube-nocookie.com"
    );
    if !is_short_host && !is_yt_host {
        return None;
    }

    let segments: Vec<&str> = parsed
        .path_segments()
        .map(|it| it.filter(|s| !s.is_empty()).collect())
        .unwrap_or_default();

    if is_short_host {
        let candidate = segments.first().copied()?;
        return is_valid_youtube_id(candidate).then(|| candidate.to_owned());
    }

    // Standard `/watch?v=...` or `/watch_popup?v=...`
    if segments
        .first()
        .is_some_and(|s| *s == "watch" || *s == "watch_popup")
    {
        for (k, v) in parsed.query_pairs() {
            if k == "v" && is_valid_youtube_id(&v) {
                return Some(v.into_owned());
            }
        }
    }

    // Path-based `/embed/<id>`, `/shorts/<id>`, `/live/<id>`, `/v/<id>`, `/e/<id>`
    if let (Some(prefix), Some(candidate)) = (segments.first().copied(), segments.get(1).copied())
        && matches!(prefix, "embed" | "shorts" | "live" | "v" | "e")
        && is_valid_youtube_id(candidate)
    {
        return Some(candidate.to_owned());
    }

    // Fallback: any YouTube URL carrying a `v=<id>` query parameter
    for (k, v) in parsed.query_pairs() {
        if k == "v" && is_valid_youtube_id(&v) {
            return Some(v.into_owned());
        }
    }

    None
}

/// Returns `true` when `raw_url` points to a resolvable YouTube video or live stream.
pub fn is_youtube_url(raw_url: &str) -> bool {
    extract_youtube_video_id(raw_url).is_some()
}

struct ClientPlayerResponse {
    hls_url: Option<String>,
    progressive_mp4: Option<(String, Option<String>)>,
    max_quality: Option<String>,
    is_live: bool,
    title: Option<String>,
    subtitles: Vec<SubtitleTrack>,
}

fn extract_captions(json: &serde_json::Value, user_agent: &str) -> Vec<SubtitleTrack> {
    let Some(tracks) = json
        .pointer("/captions/playerCaptionsTracklistRenderer/captionTracks")
        .and_then(|v| v.as_array())
    else {
        return Vec::new();
    };

    let mut manual_langs = HashSet::new();
    for trk in tracks {
        let is_asr = trk.get("kind").and_then(|v| v.as_str()) == Some("asr");
        if !is_asr && let Some(lang) = trk.get("languageCode").and_then(|v| v.as_str()) {
            manual_langs.insert(lang.to_ascii_lowercase());
        }
    }

    let mut out = Vec::new();
    let mut seen_langs = HashSet::new();
    for trk in tracks {
        let Some(base_url) = trk
            .get("baseUrl")
            .and_then(|v| v.as_str())
            .filter(|u| u.starts_with("http://") || u.starts_with("https://"))
        else {
            continue;
        };
        let lang = trk
            .get("languageCode")
            .and_then(|v| v.as_str())
            .unwrap_or("und")
            .trim()
            .to_owned();
        let lang_lower = lang.to_ascii_lowercase();
        let is_asr = trk.get("kind").and_then(|v| v.as_str()) == Some("asr");
        if is_asr && manual_langs.contains(&lang_lower) {
            continue;
        }
        if !seen_langs.insert(lang_lower) {
            continue;
        }

        let name = trk
            .pointer("/name/simpleText")
            .and_then(|v| v.as_str())
            .or_else(|| {
                trk.pointer("/name/runs/0/text")
                    .and_then(|v| v.as_str())
            })
            .unwrap_or(&lang);
        let label = if is_asr {
            format!("{name} (YouTube Auto)")
        } else {
            format!("{name} (YouTube)")
        };
        let vtt_url = if base_url.contains("fmt=") {
            base_url.to_owned()
        } else if base_url.contains('?') {
            format!("{base_url}&fmt=vtt")
        } else {
            format!("{base_url}?fmt=vtt")
        };

        let mut headers = BTreeMap::new();
        headers.insert("User-Agent".to_owned(), user_agent.to_owned());

        out.push(SubtitleTrack {
            id: Some(format!("yt:{lang}")),
            source: SubtitleSource::Url {
                url: vtt_url,
                headers,
            },
            lang,
            label,
            format: SubtitleFormat::Vtt,
            is_default: false,
        });
        if out.len() >= 12 {
            break;
        }
    }
    out
}

fn best_progressive_mp4(streaming: &serde_json::Value) -> Option<(String, Option<String>)> {
    let formats = streaming.get("formats").and_then(|v| v.as_array())?;
    let mut best: Option<(u64, String, Option<String>)> = None;
    for fmt in formats {
        let Some(url) = fmt
            .get("url")
            .and_then(|v| v.as_str())
            .filter(|u| !u.is_empty())
        else {
            continue;
        };
        let mime = fmt.get("mimeType").and_then(|v| v.as_str()).unwrap_or("");
        if !mime.contains("video/mp4") {
            continue;
        }
        let height = fmt.get("height").and_then(|v| v.as_u64()).unwrap_or(0);
        let quality = fmt
            .get("qualityLabel")
            .and_then(|v| v.as_str())
            .map(str::to_owned)
            .or_else(|| (height > 0).then(|| format!("{height}p")));
        let score = match fmt.get("itag").and_then(|v| v.as_u64()) {
            Some(22) => 10_000,
            Some(18) => 5_000,
            _ => height,
        };
        if best.as_ref().is_none_or(|(s, _, _)| score > *s) {
            best = Some((score, url.to_owned(), quality));
        }
    }
    best.map(|(_, url, q)| (url, q))
}

fn max_video_height_label(streaming: &serde_json::Value) -> Option<String> {
    let mut max_h = 0u64;
    for key in ["adaptiveFormats", "formats"] {
        if let Some(arr) = streaming.get(key).and_then(|v| v.as_array()) {
            for fmt in arr {
                let mime = fmt.get("mimeType").and_then(|v| v.as_str()).unwrap_or("");
                if !mime.starts_with("video/") {
                    continue;
                }
                let h = fmt.get("height").and_then(|v| v.as_u64()).unwrap_or(0);
                if h > max_h {
                    max_h = h;
                }
            }
        }
    }
    (max_h > 0).then(|| format!("{max_h}p"))
}

async fn query_profile(
    client: &reqwest::Client,
    video_id: &str,
    profile: &InnerTubeClientProfile,
) -> Option<ClientPlayerResponse> {
    let body = serde_json::json!({
        "videoId": video_id,
        "context": { "client": (profile.client_json)() },
        "contentCheckOk": true,
        "racyCheckOk": true
    });
    let resp = client
        .post(INNERTUBE_PLAYER_ENDPOINT)
        .header(USER_AGENT, profile.user_agent)
        .header(CONTENT_TYPE, "application/json")
        .json(&body)
        .timeout(INNERTUBE_TIMEOUT)
        .send()
        .await
        .ok()?;
    if !resp.status().is_success() {
        return None;
    }
    let json: serde_json::Value = resp.json().await.ok()?;
    let streaming = json.get("streamingData")?;

    let video_details = json.get("videoDetails");
    let is_live = video_details
        .and_then(|v| v.get("isLiveContent"))
        .and_then(|v| v.as_bool())
        .unwrap_or(false)
        && video_details
            .and_then(|v| v.get("isLive"))
            .and_then(|v| v.as_bool())
            .unwrap_or(true);
    let title = video_details
        .and_then(|v| v.get("title"))
        .and_then(|v| v.as_str())
        .map(str::to_owned);

    let hls_url = streaming
        .get("hlsManifestUrl")
        .and_then(|v| v.as_str())
        .filter(|u| u.starts_with("http://") || u.starts_with("https://"))
        .map(str::to_owned);
    let progressive_mp4 = best_progressive_mp4(streaming);
    let max_quality = max_video_height_label(streaming).or_else(|| {
        progressive_mp4
            .as_ref()
            .and_then(|(_, q)| q.clone())
            .or_else(|| is_live.then(|| "Live".to_owned()))
    });
    let subtitles = extract_captions(&json, profile.user_agent);

    if hls_url.is_none() && progressive_mp4.is_none() {
        return None;
    }

    Some(ClientPlayerResponse {
        hls_url,
        progressive_mp4,
        max_quality,
        is_live,
        title,
        subtitles,
    })
}

async fn probe_url_accessible(client: &reqwest::Client, url: &str, user_agent: &str) -> bool {
    match client
        .get(url)
        .header(USER_AGENT, user_agent)
        .header(RANGE, "bytes=0-1023")
        .timeout(PROBE_TIMEOUT)
        .send()
        .await
    {
        Ok(resp) => resp.status().is_success() || resp.status().as_u16() == 206,
        Err(_) => false,
    }
}

/// Resolves a YouTube video ID to a directly playable HLS (preferred) or verified progressive MP4 stream.
pub async fn resolve_youtube_playback(
    client: &reqwest::Client,
    video_id: &str,
) -> Option<ResolvedYouTubePlayback> {
    if !is_valid_youtube_id(video_id) {
        return None;
    }

    let mut fallback_mp4: Option<ResolvedYouTubePlayback> = None;
    let mut best_subtitles: Vec<SubtitleTrack> = Vec::new();

    for profile in client_profiles() {
        let Some(parsed) = query_profile(client, video_id, profile).await else {
            continue;
        };
        if best_subtitles.is_empty() && !parsed.subtitles.is_empty() {
            best_subtitles = parsed.subtitles.clone();
        }

        if let Some(hls_url) = parsed.hls_url {
            let subs = if parsed.subtitles.is_empty() {
                best_subtitles
            } else {
                parsed.subtitles
            };
            return Some(ResolvedYouTubePlayback {
                video_id: video_id.to_owned(),
                stream_url: hls_url,
                kind: StreamKind::Hls,
                user_agent: profile.user_agent.to_owned(),
                quality: parsed.max_quality,
                is_live: parsed.is_live,
                title: parsed.title,
                subtitles: subs,
            });
        }

        if fallback_mp4.is_none()
            && let Some((mp4_url, quality)) = parsed.progressive_mp4
            && probe_url_accessible(client, &mp4_url, profile.user_agent).await
        {
            fallback_mp4 = Some(ResolvedYouTubePlayback {
                video_id: video_id.to_owned(),
                stream_url: mp4_url,
                kind: StreamKind::Mp4,
                user_agent: profile.user_agent.to_owned(),
                quality,
                is_live: parsed.is_live,
                title: parsed.title,
                subtitles: if parsed.subtitles.is_empty() {
                    best_subtitles.clone()
                } else {
                    parsed.subtitles
                },
            });
        }
        let _ = profile.name;
    }

    fallback_mp4
}

/// Resolves a trailer stream URL + matching User-Agent (preferring direct MP4 for `<video>` elements,
/// falling back to adaptive HLS).
pub async fn resolve_youtube_trailer_stream(
    client: &reqwest::Client,
    video_id: &str,
) -> Option<(String, String)> {
    if !is_valid_youtube_id(video_id) {
        return None;
    }
    let mut hls_fallback: Option<(String, String)> = None;
    for profile in client_profiles() {
        let Some(parsed) = query_profile(client, video_id, profile).await else {
            continue;
        };
        if let Some((mp4_url, _)) = parsed.progressive_mp4
            && probe_url_accessible(client, &mp4_url, profile.user_agent).await
        {
            return Some((mp4_url, profile.user_agent.to_owned()));
        }
        if hls_fallback.is_none()
            && let Some(hls_url) = parsed.hls_url
        {
            hls_fallback = Some((hls_url, profile.user_agent.to_owned()));
        }
    }
    hls_fallback
}

#[cfg(test)]
mod tests {
    use super::{extract_youtube_video_id, is_valid_youtube_id, is_youtube_url};

    #[test]
    fn extracts_youtube_video_ids_from_all_url_variants() {
        assert_eq!(
            extract_youtube_video_id("https://www.youtube.com/watch?v=DkAHxvoA2Q8").as_deref(),
            Some("DkAHxvoA2Q8")
        );
        assert_eq!(
            extract_youtube_video_id("https://m.youtube.com/watch?list=PL123&v=aqz-KE-bpKQ&t=12")
                .as_deref(),
            Some("aqz-KE-bpKQ")
        );
        assert_eq!(
            extract_youtube_video_id("https://youtu.be/dQw4w9WgXcQ?si=abcdef").as_deref(),
            Some("dQw4w9WgXcQ")
        );
        assert_eq!(
            extract_youtube_video_id("https://www.youtube-nocookie.com/embed/Way9Dexny3w?autoplay=1")
                .as_deref(),
            Some("Way9Dexny3w")
        );
        assert_eq!(
            extract_youtube_video_id("https://www.youtube.com/live/wQyRme4Sans?feature=share")
                .as_deref(),
            Some("wQyRme4Sans")
        );
        assert_eq!(
            extract_youtube_video_id("https://www.youtube.com/shorts/abcDEF12345").as_deref(),
            Some("abcDEF12345")
        );
    }

    #[test]
    fn rejects_non_youtube_and_malformed_urls() {
        assert!(!is_youtube_url("https://evil-youtube.com/watch?v=dQw4w9WgXcQ"));
        assert!(!is_youtube_url("https://cdn.example.com/video.m3u8"));
        assert!(!is_youtube_url("https://www.youtube.com/watch"));
        assert!(!is_youtube_url("https://www.youtube.com/embed/shorts"));
        assert!(!is_valid_youtube_id("../etc/passwd"));
        assert!(!is_valid_youtube_id("abc"));
    }

    #[tokio::test]
    #[ignore = "live network smoke test against YouTube InnerTube"]
    async fn live_smoke_proxies_youtube_vod_hls_and_mid_segment() {
        let server = crate::ProxyServer::start().await.expect("start proxy");
        let prepared = server
            .prepare_youtube_playback("DkAHxvoA2Q8")
            .await
            .expect("resolve Kurtlar Vadisi 1. Bolum");
        assert_eq!(prepared.kind, vessel_domain::StreamKind::Hls);
        assert!(prepared.playback_url.ends_with("/yt/DkAHxvoA2Q8/master.m3u8"));

        let http = reqwest::Client::new();
        let master = http
            .get(&prepared.playback_url)
            .send()
            .await
            .expect("fetch master")
            .error_for_status()
            .expect("master 200")
            .text()
            .await
            .expect("master text");
        assert!(master.contains("#EXTM3U"));
        let variant_url = master
            .lines()
            .map(str::trim)
            .find(|ln| ln.starts_with(&server.base_url()))
            .expect("rewritten local proxy variant url");

        let variant = http
            .get(variant_url)
            .send()
            .await
            .expect("fetch variant")
            .error_for_status()
            .expect("variant 200")
            .text()
            .await
            .expect("variant text");
        assert!(variant.contains("#EXTM3U"));
        let seg_urls: Vec<&str> = variant
            .lines()
            .map(str::trim)
            .filter(|ln| ln.starts_with(&server.base_url()))
            .collect();
        assert!(seg_urls.len() > 20, "expected full episode segments");
        let mid_seg = seg_urls[seg_urls.len() / 2];
        let seg_bytes = http
            .get(mid_seg)
            .send()
            .await
            .expect("fetch mid segment")
            .error_for_status()
            .expect("mid segment 200")
            .bytes()
            .await
            .expect("segment bytes");
        assert!(seg_bytes.len() > 10_000, "expected real media segment bytes");
    }
}
