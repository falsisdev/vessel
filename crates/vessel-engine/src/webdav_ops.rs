//! Lightweight WebDAV media directory browser and Range-proxy stream resolver.

use std::collections::BTreeMap;

use base64::Engine as _;
use base64::engine::general_purpose::STANDARD;
use quick_xml::Reader;
use quick_xml::events::Event;
use reqwest::Method;
use serde::{Deserialize, Serialize};
use url::Url;
use vessel_domain::{
    StreamCandidate, StreamFlag, StreamKind, VesselError, VesselResult, http_client_builder,
};

const MEDIA_EXTENSIONS: &[&str] = &[
    "mp4", "mkv", "webm", "avi", "mov", "m4v", "ts", "m3u8", "mp3", "flac", "aac", "m4a",
];

#[derive(Debug, Clone, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct WebDavEntry {
    pub name: String,
    pub url: String,
    pub is_dir: bool,
    pub size_bytes: Option<u64>,
    pub content_type: Option<String>,
}

fn build_auth_header(username: Option<&str>, password: Option<&str>) -> Option<String> {
    let user = username?.trim();
    if user.is_empty() {
        return None;
    }
    let pass = password.unwrap_or_default();
    let encoded = STANDARD.encode(format!("{user}:{pass}").as_bytes());
    Some(format!("Basic {encoded}"))
}

fn is_media_filename(name: &str) -> bool {
    let lower = name.trim().to_ascii_lowercase();
    MEDIA_EXTENSIONS
        .iter()
        .any(|ext| lower.ends_with(&format!(".{ext}")))
}

/// Issues a `PROPFIND (Depth: 1)` request against a WebDAV folder URL and returns child folders & media files.
pub async fn list_webdav_directory(
    base_url: &str,
    username: Option<&str>,
    password: Option<&str>,
) -> VesselResult<Vec<WebDavEntry>> {
    let parsed = Url::parse(base_url.trim())
        .map_err(|err| VesselError::InvalidInput(format!("invalid WebDAV url: {err}")))?;
    if !matches!(parsed.scheme(), "http" | "https") {
        return Err(VesselError::InvalidInput(
            "WebDAV url must use http:// or https://".into(),
        ));
    }

    let client = http_client_builder()
        .connect_timeout(std::time::Duration::from_secs(10))
        .timeout(std::time::Duration::from_secs(20))
        .build()
        .map_err(|err| VesselError::Network(format!("build webdav client: {err}")))?;

    let method = Method::from_bytes(b"PROPFIND")
        .map_err(|err| VesselError::Network(format!("webdav method: {err}")))?;
    let mut req = client
        .request(method, parsed.clone())
        .header("Depth", "1")
        .header("Content-Type", "application/xml; charset=utf-8")
        .body(r#"<?xml version="1.0" encoding="utf-8"?><d:propfind xmlns:d="DAV:"><d:prop><d:displayname/><d:getcontentlength/><d:getcontenttype/><d:resourcetype/></d:prop></d:propfind>"#);

    if let Some(auth) = build_auth_header(username, password) {
        req = req.header("Authorization", auth);
    }

    let resp = req
        .send()
        .await
        .map_err(|err| VesselError::Network(format!("webdav propfind: {err}")))?;
    let status = resp.status();
    let body = resp
        .text()
        .await
        .map_err(|err| VesselError::Network(format!("webdav read body: {err}")))?;
    if !status.is_success() && status.as_u16() != 207 {
        return Err(VesselError::Network(format!(
            "webdav HTTP {status}: {}",
            body.trim()
        )));
    }

    parse_propfind_xml(&parsed, &body)
}

/// Parses WebDAV `207 Multi-Status` XML responses into clean folder/media entries.
pub fn parse_propfind_xml(base: &Url, xml_text: &str) -> VesselResult<Vec<WebDavEntry>> {
    let mut reader = Reader::from_str(xml_text);
    reader.config_mut().trim_text(true);

    let mut entries = Vec::new();
    let mut current_tag = String::new();
    let mut in_response = false;
    let mut href = String::new();
    let mut display_name = String::new();
    let mut size_bytes: Option<u64> = None;
    let mut content_type: Option<String> = None;
    let mut is_dir = false;
    let mut buf = Vec::new();

    let base_path = base.path().trim_end_matches('/');

    loop {
        match reader.read_event_into(&mut buf) {
            Ok(Event::Start(ref e)) => {
                let name = e.local_name().as_ref().to_ascii_lowercase();
                if name == "response" {
                    in_response = true;
                    href.clear();
                    display_name.clear();
                    size_bytes = None;
                    content_type = None;
                    is_dir = false;
                } else if in_response {
                    if name == "collection" {
                        is_dir = true;
                    }
                    current_tag = name;
                }
            }
            Ok(Event::Empty(ref e)) => {
                let name = e.local_name().as_ref().to_ascii_lowercase();
                if in_response && name == "collection" {
                    is_dir = true;
                }
            }
            Ok(Event::Text(ref e)) if in_response => {
                let txt = e.as_ref().trim().to_owned();
                if !txt.is_empty() {
                    match current_tag.as_str() {
                        "href" => href = txt,
                        "displayname" => display_name = txt,
                        "getcontentlength" => size_bytes = txt.parse::<u64>().ok(),
                        "getcontenttype" => content_type = Some(txt),
                        _ => {}
                    }
                }
            }
            Ok(Event::End(ref e)) => {
                let name = e.local_name().as_ref().to_ascii_lowercase();
                if name == "response" && in_response {
                    in_response = false;
                    if let Ok(resolved) = base.join(href.trim()) {
                        let resolved_path = resolved.path().trim_end_matches('/');
                        if resolved_path != base_path && !resolved_path.is_empty() {
                            let fallback_name = resolved
                                .path_segments()
                                .and_then(|mut s| s.rfind(|seg| !seg.is_empty()))
                                .unwrap_or("item");
                            let decoded_name =
                                url::form_urlencoded::parse(fallback_name.as_bytes())
                                    .map(|(k, v)| {
                                        if v.is_empty() {
                                            k.into_owned()
                                        } else {
                                            format!("{k}={v}")
                                        }
                                    })
                                    .collect::<String>();
                            let final_name = if display_name.is_empty() {
                                if decoded_name.is_empty() {
                                    fallback_name.to_owned()
                                } else {
                                    decoded_name
                                }
                            } else {
                                display_name.clone()
                            };
                            if is_dir || is_media_filename(&final_name) {
                                entries.push(WebDavEntry {
                                    name: final_name,
                                    url: resolved.to_string(),
                                    is_dir,
                                    size_bytes,
                                    content_type: content_type.clone(),
                                });
                            }
                        }
                    }
                }
                current_tag.clear();
            }
            Ok(Event::Eof) => break,
            Err(err) => {
                return Err(VesselError::Network(format!("parse webdav xml: {err}")));
            }
            _ => {}
        }
        buf.clear();
    }

    entries.sort_by(|a, b| b.is_dir.cmp(&a.is_dir).then_with(|| a.name.cmp(&b.name)));
    Ok(entries)
}

/// Builds a `StreamCandidate` with optional Basic Auth header so `vessel-proxy` streams WebDAV media via HTTP Range.
pub fn build_webdav_stream_candidate(
    title: &str,
    media_url: &str,
    username: Option<&str>,
    password: Option<&str>,
) -> StreamCandidate {
    let mut headers = BTreeMap::new();
    if let Some(auth) = build_auth_header(username, password) {
        headers.insert("Authorization".to_owned(), auth);
    }
    let lower = media_url.to_ascii_lowercase();
    let kind = if lower.contains(".m3u8") {
        StreamKind::Hls
    } else if lower.contains(".mkv") {
        StreamKind::Mkv
    } else if lower.contains(".mp4") || lower.contains(".m4v") {
        StreamKind::Mp4
    } else if lower.contains(".webm") {
        StreamKind::Webm
    } else {
        StreamKind::Auto
    };
    let has_auth = !headers.is_empty();
    StreamCandidate {
        url: media_url.trim().to_owned(),
        kind,
        quality: None,
        label: title.trim().to_owned(),
        language: None,
        audio_type: None,
        priority: None,
        is_default: true,
        flags: if has_auth {
            vec![StreamFlag::RequiresProxy]
        } else {
            Vec::new()
        },
        headers,
        needs_extractor: false,
        subtitles: Vec::new(),
        skip_segments: Vec::new(),
        plugin_id: Some("webdav".to_owned()),
        plugin_name: Some("WebDAV".to_owned()),
        torrent: None,
        debrid_cache: None,
    }
}

#[cfg(test)]
mod tests {
    use url::Url;

    use super::{build_webdav_stream_candidate, parse_propfind_xml};

    #[test]
    fn parses_webdav_multistatus_folders_and_videos() {
        let base = Url::parse("https://nas.example.com/media/").expect("url");
        let xml = r#"<?xml version="1.0" encoding="utf-8"?>
        <D:multistatus xmlns:D="DAV:">
          <D:response>
            <D:href>/media/</D:href>
            <D:propstat><D:prop><D:resourcetype><D:collection/></D:resourcetype></D:prop></D:propstat>
          </D:response>
          <D:response>
            <D:href>/media/Anime/</D:href>
            <D:propstat><D:prop><D:displayname>Anime</D:displayname><D:resourcetype><D:collection/></D:resourcetype></D:prop></D:propstat>
          </D:response>
          <D:response>
            <D:href>/media/Movie.2026.1080p.mkv</D:href>
            <D:propstat><D:prop><D:getcontentlength>1048576</D:getcontentlength><D:getcontenttype>video/x-matroska</D:getcontenttype></D:prop></D:propstat>
          </D:response>
          <D:response>
            <D:href>/media/readme.txt</D:href>
            <D:propstat><D:prop><D:getcontentlength>128</D:getcontentlength></D:prop></D:propstat>
          </D:response>
        </D:multistatus>"#;

        let items = parse_propfind_xml(&base, xml).expect("parse");
        assert_eq!(items.len(), 2);
        assert!(items[0].is_dir);
        assert_eq!(items[0].name, "Anime");
        assert!(!items[1].is_dir);
        assert_eq!(items[1].name, "Movie.2026.1080p.mkv");
        assert_eq!(items[1].size_bytes, Some(1_048_576));

        let cand =
            build_webdav_stream_candidate("Movie", &items[1].url, Some("alice"), Some("secret"));
        assert!(
            cand.headers
                .get("Authorization")
                .unwrap()
                .starts_with("Basic ")
        );
    }
}
