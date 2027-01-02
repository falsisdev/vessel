//! Automatic cross-source discovery, strict remake-safe scoring, search-context handoff,
//! short-TTL pre-match caching, and post-details verification gates.

use std::collections::{BTreeMap, HashMap, HashSet};
use std::time::{Duration, Instant};

use vessel_domain::{
    ContentCategory, CrossSourceConfidence, CrossSourceMatch, CrossSourcePreferences, ExternalIds,
    MediaDetail, MediaSummary, MediaType, PluginCapability, PluginManifest, TitlesIntegrationMode,
};

use crate::builtins;

/// Short-lived RAM TTL for pre-matched cross-source discoveries (8 minutes).
pub const CROSS_SOURCE_CACHE_TTL: Duration = Duration::from_secs(480);
/// RAM TTL for recent search results reused for zero-request Search-Context Handoff (10 minutes).
pub const SEARCH_CONTEXT_TTL: Duration = Duration::from_secs(600);
/// RAM TTL for TMDB localized translation maps (15 minutes).
pub const LOCALIZED_TITLES_TTL: Duration = Duration::from_secs(900);
const MAX_SEARCH_SNAPSHOTS: usize = 4;
const MAX_CROSS_SOURCE_ENTRIES: usize = 48;
const MAX_LOCALIZED_TITLE_ENTRIES: usize = 48;
const MAX_AFFINITY_ENTRIES: usize = 64;

/// A single search session's per-plugin results kept in RAM for zero-cost handoff into Details.
#[derive(Debug, Clone)]
pub struct SearchContextSnapshot {
    pub search_id: String,
    pub query: String,
    pub created_at: Instant,
    pub by_plugin: HashMap<String, Vec<MediaSummary>>,
}

/// Bounded RAM ring of recent searches used to immediately discover cross-source candidates
/// when the user taps a search card without issuing duplicate `search()` calls.
#[derive(Debug, Default)]
pub struct SearchContextCache {
    snapshots: Vec<SearchContextSnapshot>,
}

impl SearchContextCache {
    pub fn begin_search(&mut self, search_id: String, query: String) {
        self.prune();
        self.snapshots.retain(|s| s.search_id != search_id);
        self.snapshots.push(SearchContextSnapshot {
            search_id,
            query,
            created_at: Instant::now(),
            by_plugin: HashMap::new(),
        });
        if self.snapshots.len() > MAX_SEARCH_SNAPSHOTS {
            let overflow = self.snapshots.len() - MAX_SEARCH_SNAPSHOTS;
            self.snapshots.drain(0..overflow);
        }
    }

    pub fn record_plugin_results(
        &mut self,
        search_id: &str,
        plugin_id: &str,
        items: Vec<MediaSummary>,
    ) {
        if items.is_empty() {
            return;
        }
        if let Some(snap) = self.snapshots.iter_mut().find(|s| s.search_id == search_id) {
            snap.by_plugin.insert(plugin_id.to_owned(), items);
        }
    }

    /// Returns cached items from recent searches grouped by `plugin_id` (newest search wins per plugin).
    pub fn recent_items_by_plugin(&mut self) -> HashMap<String, Vec<MediaSummary>> {
        self.prune();
        let mut merged: HashMap<String, Vec<MediaSummary>> = HashMap::new();
        for snap in &self.snapshots {
            for (pid, items) in &snap.by_plugin {
                merged.insert(pid.clone(), items.clone());
            }
        }
        merged
    }

    pub fn clear(&mut self) {
        self.snapshots.clear();
    }

    fn prune(&mut self) {
        let now = Instant::now();
        self.snapshots
            .retain(|s| now.saturating_duration_since(s.created_at) < SEARCH_CONTEXT_TTL);
    }
}

/// Cached cross-source discovery outcome for a single title.
#[derive(Debug, Clone, Default)]
pub struct CachedCrossSourceDiscovery {
    pub auto_matches: Vec<CrossSourceMatch>,
    pub review_matches: Vec<CrossSourceMatch>,
    pub searched_plugins: HashSet<String>,
}

/// Short-TTL RAM cache for background pre-match discoveries on Details pages.
#[derive(Debug, Default)]
pub struct CrossSourceDiscoveryCache {
    entries: HashMap<String, (Instant, CachedCrossSourceDiscovery)>,
    in_flight: HashSet<String>,
}

impl CrossSourceDiscoveryCache {
    pub fn media_key(plugin_id: &str, native_id: &str) -> String {
        format!("{plugin_id}::{native_id}")
    }

    pub fn get_fresh(&mut self, key: &str) -> Option<CachedCrossSourceDiscovery> {
        let now = Instant::now();
        self.entries
            .retain(|_, (ts, _)| now.saturating_duration_since(*ts) < CROSS_SOURCE_CACHE_TTL);
        self.entries.get(key).map(|(_, d)| d.clone())
    }

    pub fn mark_in_flight(&mut self, key: &str) -> bool {
        self.in_flight.insert(key.to_owned())
    }

    pub fn clear_in_flight(&mut self, key: &str) {
        self.in_flight.remove(key);
    }

    pub fn put(&mut self, key: String, discovery: CachedCrossSourceDiscovery) {
        let now = Instant::now();
        self.entries
            .retain(|_, (ts, _)| now.saturating_duration_since(*ts) < CROSS_SOURCE_CACHE_TTL);
        if self.entries.len() >= MAX_CROSS_SOURCE_ENTRIES
            && let Some(oldest) = self
                .entries
                .iter()
                .min_by_key(|(_, (ts, _))| *ts)
                .map(|(k, _)| k.clone())
        {
            self.entries.remove(&oldest);
        }
        self.entries.insert(key, (now, discovery));
    }

    pub fn invalidate_media(&mut self, plugin_id: &str, native_id: &str) {
        self.entries.remove(&Self::media_key(plugin_id, native_id));
    }

    pub fn clear(&mut self) {
        self.entries.clear();
        self.in_flight.clear();
    }
}

/// Short-TTL RAM cache for `iso_639_1 -> localized title` maps fetched from TMDB translations.
#[derive(Debug, Default)]
pub struct LocalizedTitlesCache {
    entries: HashMap<String, (Instant, BTreeMap<String, String>)>,
}

impl LocalizedTitlesCache {
    pub fn get_fresh(&mut self, key: &str) -> Option<BTreeMap<String, String>> {
        let now = Instant::now();
        self.entries
            .retain(|_, (ts, _)| now.saturating_duration_since(*ts) < LOCALIZED_TITLES_TTL);
        self.entries.get(key).map(|(_, map)| map.clone())
    }

    pub fn put(&mut self, key: String, titles: BTreeMap<String, String>) {
        let now = Instant::now();
        self.entries
            .retain(|_, (ts, _)| now.saturating_duration_since(*ts) < LOCALIZED_TITLES_TTL);
        if self.entries.len() >= MAX_LOCALIZED_TITLE_ENTRIES
            && let Some(oldest) = self
                .entries
                .iter()
                .min_by_key(|(_, (ts, _))| *ts)
                .map(|(k, _)| k.clone())
        {
            self.entries.remove(&oldest);
        }
        self.entries.insert(key, (now, titles));
    }

    pub fn clear(&mut self) {
        self.entries.clear();
    }
}

/// Tracks which plugins succeeded in returning playable streams for a title in prior episodes,
/// so subsequent episode switches prioritize working providers in Phase 1 while still checking
/// all other eligible providers silently in Phase 2.
#[derive(Debug, Default)]
pub struct EpisodeSourceAffinity {
    by_media: HashMap<String, (Instant, HashSet<String>)>,
}

impl EpisodeSourceAffinity {
    pub fn record_success(&mut self, media_key: &str, plugin_id: &str) {
        let now = Instant::now();
        if self.by_media.len() >= MAX_AFFINITY_ENTRIES
            && !self.by_media.contains_key(media_key)
            && let Some(oldest) = self
                .by_media
                .iter()
                .min_by_key(|(_, (ts, _))| *ts)
                .map(|(k, _)| k.clone())
        {
            self.by_media.remove(&oldest);
        }
        let entry = self
            .by_media
            .entry(media_key.to_owned())
            .or_insert_with(|| (now, HashSet::new()));
        entry.0 = now;
        entry.1.insert(plugin_id.to_owned());
    }

    pub fn prioritized_plugins(&self, media_key: &str) -> HashSet<String> {
        self.by_media
            .get(media_key)
            .map(|(_, set)| set.clone())
            .unwrap_or_default()
    }

    pub fn clear(&mut self) {
        self.by_media.clear();
    }
}

/// Resolves the effective `TitlesIntegrationMode` for a plugin, giving user overrides priority over manifest defaults.
pub fn effective_titles_integration(
    manifest: &PluginManifest,
    prefs: &CrossSourcePreferences,
) -> TitlesIntegrationMode {
    prefs
        .plugin_overrides
        .get(manifest.id.as_str())
        .copied()
        .unwrap_or(manifest.titles_integration)
}

/// Returns `true` when `manifest` should be hidden from duplicate global search rows because its
/// streams automatically merge into `Titles Container` (unless the user or manifest opted into `standalone`/`exclude`).
pub fn should_hide_in_global_search(
    manifest: &PluginManifest,
    prefs: &CrossSourcePreferences,
) -> bool {
    let pid = manifest.id.as_str();
    if pid == builtins::TITLES_CONTAINER_ID || pid == builtins::SUBTITLES_CONTAINER_ID {
        return false;
    }
    if !prefs.enabled {
        return false;
    }
    if prefs.disabled_plugin_ids.iter().any(|id| id == pid) {
        return false;
    }
    match effective_titles_integration(manifest, prefs) {
        TitlesIntegrationMode::Merge => true,
        TitlesIntegrationMode::Auto => manifest.capabilities.contains(&PluginCapability::Stream),
        TitlesIntegrationMode::Standalone | TitlesIntegrationMode::Exclude => false,
    }
}

/// Returns `true` if a `PluginCapability::Stream` addon is eligible for automatic ID-based stream resolution.
pub fn is_eligible_stream_addon(
    manifest: &PluginManifest,
    prefs: &CrossSourcePreferences,
    legacy_disabled: &HashSet<String>,
    excluded_for_media: &HashSet<String>,
    primary_plugin_id: &str,
) -> bool {
    let pid = manifest.id.as_str();
    if pid == primary_plugin_id
        || pid == builtins::TITLES_CONTAINER_ID
        || pid == builtins::SUBTITLES_CONTAINER_ID
    {
        return false;
    }
    if !manifest.capabilities.contains(&PluginCapability::Stream) {
        return false;
    }
    if excluded_for_media.contains(pid) || legacy_disabled.contains(pid) {
        return false;
    }
    if prefs.disabled_plugin_ids.iter().any(|id| id == pid) {
        return false;
    }
    effective_titles_integration(manifest, prefs) != TitlesIntegrationMode::Exclude
}

/// Returns `true` if a VOD/Search plugin should be queried during automatic cross-source discovery.
#[allow(clippy::too_many_arguments)]
pub fn is_eligible_vod_cross_source(
    manifest: &PluginManifest,
    prefs: &CrossSourcePreferences,
    exclude_plugin_id: Option<&str>,
    excluded_for_media: &HashSet<String>,
    stream_addon_ids: &HashSet<String>,
    target_type: MediaType,
    is_anime: bool,
) -> bool {
    let pid = manifest.id.as_str();
    if pid == builtins::TITLES_CONTAINER_ID || pid == builtins::SUBTITLES_CONTAINER_ID {
        return false;
    }
    if exclude_plugin_id == Some(pid) {
        return false;
    }
    if excluded_for_media.contains(pid) || stream_addon_ids.contains(pid) {
        return false;
    }
    if prefs.disabled_plugin_ids.iter().any(|id| id == pid) {
        return false;
    }
    if effective_titles_integration(manifest, prefs) == TitlesIntegrationMode::Exclude {
        return false;
    }
    if !manifest.capabilities.contains(&PluginCapability::Vod)
        || !manifest.capabilities.contains(&PluginCapability::Search)
    {
        return false;
    }
    if !manifest.content_types.is_empty() {
        let matches_cat = if is_anime {
            manifest.content_types.contains(&ContentCategory::Anime)
                || (target_type == MediaType::Movie
                    && manifest.content_types.contains(&ContentCategory::Movie))
        } else {
            match target_type {
                MediaType::Movie => manifest.content_types.contains(&ContentCategory::Movie),
                MediaType::Series => manifest.content_types.contains(&ContentCategory::Series),
                MediaType::Live => manifest.content_types.contains(&ContentCategory::Live),
            }
        };
        if !matches_cat {
            return false;
        }
    }
    true
}

/// Strips trailing parenthetical years/tags and punctuation for Unicode-safe cross-language title comparison.
pub fn normalize_match_title(raw: &str) -> String {
    let mut cleaned = raw.trim().to_owned();
    // Remove trailing parenthetical release year or format markers such as "(2019)" or "[4K]".
    loop {
        let trimmed = cleaned.trim_end();
        let stripped = if trimmed.ends_with(')')
            && let Some(open) = trimmed.rfind('(')
        {
            let inner = trimmed[open + 1..trimmed.len() - 1].trim();
            if inner.len() == 4 && inner.chars().all(|c| c.is_ascii_digit()) {
                Some(trimmed[..open].trim_end().to_owned())
            } else {
                None
            }
        } else if trimmed.ends_with(']')
            && let Some(open) = trimmed.rfind('[')
        {
            let inner = trimmed[open + 1..trimmed.len() - 1].trim();
            if inner.len() <= 12 {
                Some(trimmed[..open].trim_end().to_owned())
            } else {
                None
            }
        } else {
            None
        };
        match stripped {
            Some(next) if !next.is_empty() => cleaned = next,
            _ => break,
        }
    }

    cleaned
        .to_lowercase()
        .chars()
        .map(|c| {
            if c.is_alphanumeric() {
                c
            } else if c == '\'' || c == '\u{2019}' {
                // Keep contractions together (e.g. "Don't" -> "dont" or uniform spacing)
                ' '
            } else {
                ' '
            }
        })
        .collect::<String>()
        .split_whitespace()
        .collect::<Vec<_>>()
        .join(" ")
}

/// Returns `true` for very short single-word titles (e.g. `"It"`, `"Her"`, `"Lost"`, `"Dune"`, `"Dark"`)
/// where matching without year or external ID confirmation carries high false-positive / remake risk.
pub fn is_generic_short_title(norm_title: &str) -> bool {
    let words: Vec<&str> = norm_title.split_whitespace().collect();
    words.len() <= 1 && norm_title.chars().count() < 6
}

/// Returns `true` when both `ExternalIds` specify the same external authority with matching values.
pub fn external_ids_match(a: &ExternalIds, b: &ExternalIds) -> bool {
    if let (Some(ia), Some(ib)) = (&a.imdb, &b.imdb)
        && !ia.trim().is_empty()
        && ia.eq_ignore_ascii_case(ib.trim())
    {
        return true;
    }
    if let (Some(ta), Some(tb)) = (a.tmdb, b.tmdb)
        && ta > 0
        && ta == tb
    {
        return true;
    }
    if let (Some(aa), Some(ab)) = (a.anilist, b.anilist)
        && aa > 0
        && aa == ab
    {
        return true;
    }
    if let (Some(tva), Some(tvb)) = (a.tvdb, b.tvdb)
        && tva > 0
        && tva == tvb
    {
        return true;
    }
    false
}

/// Returns `true` when both `ExternalIds` share at least one populated authority whose values disagree.
pub fn external_ids_conflict(a: &ExternalIds, b: &ExternalIds) -> bool {
    if let (Some(ia), Some(ib)) = (&a.imdb, &b.imdb)
        && !ia.trim().is_empty()
        && !ib.trim().is_empty()
        && !ia.trim().eq_ignore_ascii_case(ib.trim())
    {
        return true;
    }
    if let (Some(ta), Some(tb)) = (a.tmdb, b.tmdb)
        && ta > 0
        && tb > 0
        && ta != tb
    {
        return true;
    }
    if let (Some(aa), Some(ab)) = (a.anilist, b.anilist)
        && aa > 0
        && ab > 0
        && aa != ab
    {
        return true;
    }
    if let (Some(tva), Some(tvb)) = (a.tvdb, b.tvdb)
        && tva > 0
        && tvb > 0
        && tva != tvb
    {
        return true;
    }
    false
}

/// Language-agnostic query selection for a target plugin using `manifest.languages` (ISO-639-1),
/// the title's localized translations map, its current localized `title`, and `original_title`.
/// Returns 1 primary query plus at most 1 distinct fallback query.
pub fn pick_queries_for_plugin(
    manifest: &PluginManifest,
    title: &str,
    original_title: Option<&str>,
    app_lang: &str,
    localized_titles: &BTreeMap<String, String>,
) -> Vec<String> {
    let app_iso = app_lang
        .trim()
        .to_ascii_lowercase()
        .split(['-', '_'])
        .next()
        .unwrap_or("en")
        .to_owned();
    let plugin_langs: Vec<String> = manifest
        .languages
        .iter()
        .map(|l| {
            l.trim()
                .to_ascii_lowercase()
                .split(['-', '_'])
                .next()
                .unwrap_or("")
                .to_owned()
        })
        .filter(|l| !l.is_empty() && l != "all" && l != "multi" && l != "*")
        .collect();

    let mut queries: Vec<String> = Vec::new();
    fn push_unique_query(queries: &mut Vec<String>, raw: &str) {
        let trimmed = raw.trim();
        if trimmed.is_empty() {
            return;
        }
        let norm = normalize_match_title(trimmed);
        if norm.is_empty() {
            return;
        }
        if !queries.iter().any(|q| normalize_match_title(q) == norm) {
            queries.push(trimmed.to_owned());
        }
    }

    // 1. Prefer an exact language match from TMDB translations or the active app-language title.
    for lang in &plugin_langs {
        if let Some(t) = localized_titles.get(lang) {
            push_unique_query(&mut queries, t);
            break;
        }
        if lang == &app_iso {
            push_unique_query(&mut queries, title);
            break;
        }
    }

    // 2. For universal/foreign plugins without a localized translation hit, prefer originalTitle first.
    if queries.is_empty() {
        if let Some(orig) = original_title {
            push_unique_query(&mut queries, orig);
        }
        if queries.is_empty()
            && let Some(en) = localized_titles.get("en")
        {
            push_unique_query(&mut queries, en);
        }
        push_unique_query(&mut queries, title);
    }

    // 3. Add at most 1 distinct fallback query (originalTitle <-> title) for sites that index the other variant.
    if queries.len() < 2 {
        if let Some(orig) = original_title {
            push_unique_query(&mut queries, orig);
        }
        if queries.len() < 2 {
            push_unique_query(&mut queries, title);
        }
        if queries.len() < 2
            && let Some(en) = localized_titles.get("en")
        {
            push_unique_query(&mut queries, en);
        }
    }

    queries.truncate(2);
    queries
}

/// Target title context used for strict remake-safe cross-source candidate classification.
#[derive(Debug, Clone)]
pub struct MatchTarget<'a> {
    pub title: &'a str,
    pub original_title: Option<&'a str>,
    pub year: Option<u16>,
    pub media_type: MediaType,
    pub external_ids: &'a ExternalIds,
    pub localized_titles: &'a BTreeMap<String, String>,
}

impl<'a> MatchTarget<'a> {
    pub fn normalized_known_titles(&self) -> Vec<String> {
        let mut out = Vec::new();
        let mut push = |raw: &str| {
            let n = normalize_match_title(raw);
            if !n.is_empty() && !out.contains(&n) {
                out.push(n);
            }
        };
        push(self.title);
        if let Some(orig) = self.original_title {
            push(orig);
        }
        for val in self.localized_titles.values() {
            push(val);
        }
        out
    }
}

/// Evaluates a single plugin's search results against `target` with balanced remake & false-positive protection:
/// - Rejects Film <-> Series mismatches, conflicting `ExternalIds`, and year mismatches (`|y1 - y2| > 1`).
/// - Assigns `Verified` when `ExternalIds` match.
/// - Assigns `High` on exact title match + year agreement, or unique non-generic exact title when the site omits years.
/// - Downgrades yearless duplicate titles (remake ambiguity), short generic titles (`"It"`, `"Lost"`, `"Dune"`),
///   and partial matches (`55..=84`) to `NeedsReview` so they are never auto-streamed blindly.
pub fn pick_best_plugin_match(
    plugin_id: &str,
    plugin_name: &str,
    plugin_icon_url: Option<&str>,
    target: &MatchTarget<'_>,
    items: &[MediaSummary],
) -> Option<CrossSourceMatch> {
    let known_titles = target.normalized_known_titles();
    if known_titles.is_empty() || items.is_empty() {
        return None;
    }

    // Count how many distinct items in this plugin share the same normalized title (remake ambiguity signal).
    let mut exact_title_counts: HashMap<String, usize> = HashMap::new();
    for item in items {
        if item.media_type != target.media_type {
            continue;
        }
        let norm = normalize_match_title(&item.title);
        if !norm.is_empty() {
            *exact_title_counts.entry(norm).or_insert(0) += 1;
        }
    }

    let mut best: Option<CrossSourceMatch> = None;

    for item in items {
        // Hard reject #1: Movie <-> Series mismatch.
        if item.media_type != target.media_type {
            continue;
        }

        // Hard reject #2: Conflicting external IDs.
        if let Some(ref cand_ids) = item.external_ids {
            if external_ids_conflict(target.external_ids, cand_ids) {
                continue;
            }
            if external_ids_match(target.external_ids, cand_ids) {
                return Some(CrossSourceMatch {
                    plugin_id: plugin_id.to_owned(),
                    plugin_name: plugin_name.to_owned(),
                    plugin_icon_url: plugin_icon_url.map(str::to_owned),
                    native_id: item.native_id.clone(),
                    matched_title: item.title.clone(),
                    year: item.year,
                    poster: item.poster.clone(),
                    score: 100,
                    confidence: CrossSourceConfidence::Verified,
                    match_reason: Some("id_match".into()),
                });
            }
        }

        // Hard reject #3: Explicit year mismatch (> 1 year difference -> remake / different release).
        if let (Some(ty), Some(cy)) = (target.year, item.year)
            && ty.abs_diff(cy) > 1
        {
            continue;
        }

        let norm_cand = normalize_match_title(&item.title);
        let norm_cand_orig = item
            .original_title
            .as_deref()
            .map(normalize_match_title)
            .filter(|s| !s.is_empty());
        if norm_cand.is_empty() {
            continue;
        }

        let exact_match = known_titles.iter().any(|q| {
            q == &norm_cand || norm_cand_orig.as_deref().is_some_and(|no| no == q)
        });

        let (score, confidence, reason) = if exact_match {
            match (target.year, item.year) {
                (Some(ty), Some(cy)) if ty == cy => (98u8, CrossSourceConfidence::High, "exact_title_year"),
                (Some(_), Some(_)) => (95u8, CrossSourceConfidence::High, "exact_title_near_year"),
                _ => {
                    // Candidate site omitted release year: apply balanced remake protection.
                    let duplicate_count = exact_title_counts.get(&norm_cand).copied().unwrap_or(1);
                    if duplicate_count >= 2 {
                        (78u8, CrossSourceConfidence::NeedsReview, "ambiguous_multiple_titles")
                    } else if is_generic_short_title(&norm_cand) {
                        (76u8, CrossSourceConfidence::NeedsReview, "short_title_without_year")
                    } else {
                        (90u8, CrossSourceConfidence::High, "exact_unique_title")
                    }
                }
            }
        } else {
            // Partial / token-overlap match: never auto-streamed, surfaced only for review if >= 55.
            let mut partial_best = 0u8;
            for q in &known_titles {
                let q_words: HashSet<&str> = q.split_whitespace().collect();
                let c_words: HashSet<&str> = norm_cand.split_whitespace().collect();
                let overlap = q_words.intersection(&c_words).count();
                let denom = q_words.len().max(c_words.len()).max(1);
                let jaccard = ((overlap * 76) / denom) as u8;
                let mut s = jaccard;
                if (norm_cand.contains(q) || q.contains(&norm_cand)) && overlap >= 2 {
                    s = s.max(66);
                }
                if let (Some(ty), Some(cy)) = (target.year, item.year)
                    && ty == cy
                {
                    s = s.saturating_add(8);
                }
                partial_best = partial_best.max(s.min(84));
            }
            if partial_best < 55 {
                continue;
            }
            (partial_best, CrossSourceConfidence::NeedsReview, "partial_title")
        };

        let is_better = best.as_ref().is_none_or(|b| {
            confidence_rank(confidence) > confidence_rank(b.confidence)
                || (confidence == b.confidence && score > b.score)
        });
        if is_better {
            best = Some(CrossSourceMatch {
                plugin_id: plugin_id.to_owned(),
                plugin_name: plugin_name.to_owned(),
                plugin_icon_url: plugin_icon_url.map(str::to_owned),
                native_id: item.native_id.clone(),
                matched_title: item.title.clone(),
                year: item.year,
                poster: item.poster.clone(),
                score,
                confidence,
                match_reason: Some(reason.into()),
            });
        }
    }

    best
}

fn confidence_rank(c: CrossSourceConfidence) -> u8 {
    match c {
        CrossSourceConfidence::Verified => 3,
        CrossSourceConfidence::High => 2,
        CrossSourceConfidence::NeedsReview => 1,
    }
}

/// Post-details verification gate executed right after fetching a scraper's `MediaDetail`
/// and BEFORE invoking `getStreams()`. Rejects mismatches discovered only on the detail page
/// (e.g., conflicting IMDb/TMDB IDs, conflicting release year > 1, or Movie <-> Series mismatch).
pub fn verify_candidate_detail(
    target_type: MediaType,
    target_year: Option<u16>,
    target_ids: &ExternalIds,
    candidate_detail: &MediaDetail,
) -> bool {
    if candidate_detail.media_type != target_type {
        return false;
    }
    if external_ids_conflict(target_ids, &candidate_detail.external_ids) {
        return false;
    }
    if let (Some(ty), Some(cy)) = (target_year, candidate_detail.year)
        && ty.abs_diff(cy) > 1
    {
        return false;
    }
    true
}

#[cfg(test)]
mod tests {
    use super::*;
    use vessel_domain::PluginId;

    fn dummy_summary(
        native_id: &str,
        title: &str,
        year: Option<u16>,
        media_type: MediaType,
        external_ids: Option<ExternalIds>,
    ) -> MediaSummary {
        MediaSummary {
            native_id: native_id.into(),
            plugin_id: None,
            media_type,
            is_anime: false,
            title: title.into(),
            original_title: None,
            year,
            poster: None,
            backdrop: None,
            logo: None,
            rating: None,
            external_ids,
        }
    }

    fn dummy_manifest(id: &str, caps: Vec<PluginCapability>, langs: Vec<&str>) -> PluginManifest {
        PluginManifest {
            schema_version: 1,
            id: PluginId::new(id).expect("id"),
            name: id.into(),
            version: "1.0.0".into(),
            author: None,
            description: None,
            entry: "index.ts".into(),
            icon: None,
            min_core_version: None,
            capabilities: caps,
            content_types: vec![ContentCategory::Movie, ContentCategory::Series],
            languages: langs.into_iter().map(str::to_owned).collect(),
            domains: Vec::new(),
            allow_any_https: false,
            is_adult: false,
            files: Vec::new(),
            settings_schema: Vec::new(),
            ui_modules: Vec::new(),
            configure_url: None,
            titles_integration: TitlesIntegrationMode::Auto,
        }
    }

    #[test]
    fn rejects_remake_year_mismatch_and_type_mismatch() {
        let ids = ExternalIds::default();
        let trans = BTreeMap::new();
        let target = MatchTarget {
            title: "The Lion King",
            original_title: None,
            year: Some(2019),
            media_type: MediaType::Movie,
            external_ids: &ids,
            localized_titles: &trans,
        };

        let items = vec![
            dummy_summary("m1", "The Lion King", Some(1994), MediaType::Movie, None),
            dummy_summary("s1", "The Lion King", Some(2019), MediaType::Series, None),
        ];
        assert!(pick_best_plugin_match("p1", "P1", None, &target, &items).is_none());
    }

    #[test]
    fn downgrades_yearless_short_and_duplicate_titles_to_needs_review() {
        let ids = ExternalIds::default();
        let trans = BTreeMap::new();

        // Short generic title without year -> NeedsReview
        let short_target = MatchTarget {
            title: "Dune",
            original_title: None,
            year: Some(2021),
            media_type: MediaType::Movie,
            external_ids: &ids,
            localized_titles: &trans,
        };
        let short_hit = pick_best_plugin_match(
            "p1",
            "P1",
            None,
            &short_target,
            &[dummy_summary("d1", "Dune", None, MediaType::Movie, None)],
        )
        .expect("should return review candidate");
        assert_eq!(short_hit.confidence, CrossSourceConfidence::NeedsReview);

        // Duplicate yearless entries (remake ambiguity) -> NeedsReview
        let dup_target = MatchTarget {
            title: "The Lion King",
            original_title: None,
            year: Some(2019),
            media_type: MediaType::Movie,
            external_ids: &ids,
            localized_titles: &trans,
        };
        let dup_hit = pick_best_plugin_match(
            "p1",
            "P1",
            None,
            &dup_target,
            &[
                dummy_summary("lk1", "The Lion King", None, MediaType::Movie, None),
                dummy_summary("lk2", "The Lion King", None, MediaType::Movie, None),
            ],
        )
        .expect("should return review candidate");
        assert_eq!(dup_hit.confidence, CrossSourceConfidence::NeedsReview);

        // Unique non-generic exact title without year -> High
        let unique_hit = pick_best_plugin_match(
            "p1",
            "P1",
            None,
            &dup_target,
            &[dummy_summary("lk1", "The Lion King", None, MediaType::Movie, None)],
        )
        .expect("should match unique exact title");
        assert_eq!(unique_hit.confidence, CrossSourceConfidence::High);
    }

    #[test]
    fn picks_language_agnostic_queries_for_any_locale() {
        let mut trans = BTreeMap::new();
        trans.insert("de".into(), "Der König der Löwen".into());
        trans.insert("es".into(), "El rey león".into());
        trans.insert("ja".into(), "ライオン・キング".into());
        trans.insert("en".into(), "The Lion King".into());

        let de_plugin = dummy_manifest("de-site", vec![PluginCapability::Vod, PluginCapability::Search], vec!["de"]);
        let q_de = pick_queries_for_plugin(&de_plugin, "Aslan Kral", Some("The Lion King"), "tr", &trans);
        assert_eq!(q_de[0], "Der König der Löwen");
        assert_eq!(q_de[1], "The Lion King");

        let ja_plugin = dummy_manifest("ja-site", vec![PluginCapability::Vod, PluginCapability::Search], vec!["ja"]);
        let q_ja = pick_queries_for_plugin(&ja_plugin, "Aslan Kral", Some("The Lion King"), "tr", &trans);
        assert_eq!(q_ja[0], "ライオン・キング");

        let global_plugin = dummy_manifest("global", vec![PluginCapability::Vod, PluginCapability::Search], vec!["all"]);
        let q_global = pick_queries_for_plugin(&global_plugin, "Aslan Kral", Some("The Lion King"), "tr", &trans);
        assert_eq!(q_global[0], "The Lion King");
        assert_eq!(q_global[1], "Aslan Kral");
    }

    #[test]
    fn respects_titles_integration_manifest_and_user_overrides() {
        let mut stream_manifest = dummy_manifest(
            "anthology-plus",
            vec![PluginCapability::Vod, PluginCapability::Search, PluginCapability::Stream],
            vec!["tr"],
        );
        let mut prefs = CrossSourcePreferences::default();

        // Auto + Stream capability -> hidden from duplicate search rows
        assert!(should_hide_in_global_search(&stream_manifest, &prefs));

        // Developer opts into Standalone -> visible in search
        stream_manifest.titles_integration = TitlesIntegrationMode::Standalone;
        assert!(!should_hide_in_global_search(&stream_manifest, &prefs));

        // User overrides back to Merge -> hidden again
        prefs
            .plugin_overrides
            .insert("anthology-plus".into(), TitlesIntegrationMode::Merge);
        assert!(should_hide_in_global_search(&stream_manifest, &prefs));

        // Standard VOD scraper (no Stream) -> visible in search by default
        let vod_manifest = dummy_manifest(
            "hdfilmcehennemi",
            vec![PluginCapability::Vod, PluginCapability::Search],
            vec!["tr"],
        );
        assert!(!should_hide_in_global_search(&vod_manifest, &prefs));
    }
}
