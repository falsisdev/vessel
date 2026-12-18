import Foundation
#if canImport(VesselFFIBindings)
import VesselFFIBindings
#endif

#if canImport(VesselFFIBindings) || canImport(vessel_ffiFFI)
// When VesselFFI.xcframework + UniFFI Swift bindings are linked, `VesselMobileCore`,
// `EngineEventListener`, and `NativeSecretBridge` are directly available in the module.

final class AppleEventListenerAdapter: EngineEventListener {
    private let handler: @Sendable (String) -> Void

    init(_ handler: @escaping @Sendable (String) -> Void) {
        self.handler = handler
    }

    func onEventJson(eventJson: String) {
        handler(eventJson)
    }
}

final class AppleKeychainBridgeAdapter: NativeSecretBridge {
    private let store = AppleKeychainSecretStore.shared

    func getSecret(key: String) -> String? {
        store.getSecret(key: key)
    }

    func setSecret(key: String, value: String) {
        store.setSecret(key: key, value: value)
    }

    func deleteSecret(key: String) {
        store.deleteSecret(key: key)
    }

    func listSecretKeys() -> [String] {
        store.listSecretKeys()
    }
}
#endif

/// Thread-safe async bridge to the shared Rust `crates/vessel-ffi` (`VesselMobileCore`) engine.
/// Uses real UniFFI bindings when `VesselFFI.xcframework` is linked, and a compile-safe
/// local fallback stub when building SwiftUI standalone without Rust artifacts.
final class VesselCoreBridge: @unchecked Sendable {
    static let shared = VesselCoreBridge()

    private let decoder: JSONDecoder = {
        let d = JSONDecoder()
        d.keyDecodingStrategy = .convertFromSnakeCase
        return d
    }()

    private let encoder: JSONEncoder = {
        let e = JSONEncoder()
        return e
    }()

    private let workQueue = DispatchQueue(label: "dev.falsis.vessel.ffi", qos: .userInitiated, attributes: .concurrent)

    #if canImport(VesselFFIBindings) || canImport(vessel_ffiFFI)
    private var core: VesselMobileCore?
    #endif

    private(set) var isNativeCoreLinked: Bool = {
        #if canImport(VesselFFIBindings) || canImport(vessel_ffiFFI)
        return true
        #else
        return false
        #endif
    }()

    func open(onEvent: @escaping @Sendable (String) -> Void) throws {
        let fm = FileManager.default
        let appSupport = try fm.url(
            for: .applicationSupportDirectory,
            in: .userDomainMask,
            appropriateFor: nil,
            create: true
        )
        #if os(macOS)
        let rootDir = appSupport.appendingPathComponent("VesselNative", isDirectory: true)
        #else
        let rootDir = appSupport.appendingPathComponent("Vessel", isDirectory: true)
        #endif
        let dataDir = rootDir.appendingPathComponent("data", isDirectory: true)
        try fm.createDirectory(at: dataDir, withIntermediateDirectories: true)

        #if canImport(VesselFFIBindings) || canImport(vessel_ffiFFI)
        let listener = AppleEventListenerAdapter(onEvent)
        let secretBridge = AppleKeychainBridgeAdapter()
        self.core = try VesselMobileCore.open(
            rootDir: rootDir.path,
            dataDir: dataDir.path,
            listener: listener,
            secretBridge: secretBridge
        )
        let ramMb = ProcessInfo.processInfo.physicalMemory / (1024 * 1024)
        self.core?.configureDeviceMemory(ramMb: ramMb, isTv: false)
        #else
        _ = onEvent
        #endif
    }

    func shutdown() {
        #if canImport(VesselFFIBindings) || canImport(vessel_ffiFFI)
        core?.shutdown()
        core = nil
        #endif
    }

    // MARK: - Generic Async Runner

    private func run<T: Sendable>(_ work: @escaping @Sendable () throws -> T) async throws -> T {
        try await withCheckedThrowingContinuation { cont in
            workQueue.async {
                do {
                    cont.resume(returning: try work())
                } catch {
                    cont.resume(throwing: error)
                }
            }
        }
    }

    private func decode<T: Decodable>(_ type: T.Type, from json: String) throws -> T {
        guard let data = json.data(using: .utf8) else {
            throw NSError(domain: "VesselFFI", code: -1, userInfo: [NSLocalizedDescriptionKey: "[VesselSerializationError]: invalid UTF-8"])
        }
        return try decoder.decode(type, from: data)
    }

    private func encode<T: Encodable>(_ value: T) throws -> String {
        let data = try encoder.encode(value)
        return String(data: data, encoding: .utf8) ?? "{}"
    }

    // MARK: - Engine Info & Preferences

    func getEngineInfo() async throws -> EngineInfo {
        try await run { [self] in
            #if canImport(VesselFFIBindings) || canImport(vessel_ffiFFI)
            guard let core else { return EngineInfo() }
            return try decode(EngineInfo.self, from: try core.getEngineInfoJson())
            #else
            return EngineInfo(version: "0.7.21", installedPluginCount: 2)
            #endif
        }
    }

    func getUiPreferences() async throws -> UiPreferences {
        try await run { [self] in
            #if canImport(VesselFFIBindings) || canImport(vessel_ffiFFI)
            guard let core else { return UiPreferences() }
            if let raw = try? core.getAppSettingJson(key: "apple_ui_preferences"),
               let decoded = try? decode(UiPreferences.self, from: raw) {
                return decoded
            }
            return UiPreferences()
            #else
            return UiPreferences()
            #endif
        }
    }

    func saveUiPreferences(_ prefs: UiPreferences) async throws {
        let json = try encode(prefs)
        try await run { [self] in
            #if canImport(VesselFFIBindings) || canImport(vessel_ffiFFI)
            try core?.setAppSettingJson(key: "apple_ui_preferences", valueJson: json)
            #endif
        }
    }

    func listThemes() async throws -> [ThemeSpec] {
        try await run { [self] in
            #if canImport(VesselFFIBindings) || canImport(vessel_ffiFFI)
            guard let core else { return VesselThemeManager.builtinThemes }
            return try decode([ThemeSpec].self, from: try core.listThemesJson())
            #else
            return VesselThemeManager.builtinThemes
            #endif
        }
    }

    func importTheme(json: String) async throws -> ThemeSpec {
        try await run { [self] in
            #if canImport(VesselFFIBindings) || canImport(vessel_ffiFFI)
            guard let core else {
                return try decode(ThemeSpec.self, from: json)
            }
            let out = try core.importThemeJson(themeJson: json)
            return try decode(ThemeSpec.self, from: out)
            #else
            return try decode(ThemeSpec.self, from: json)
            #endif
        }
    }

    func setAlwaysProxy(_ enabled: Bool) async throws {
        try await run { [self] in
            #if canImport(VesselFFIBindings) || canImport(vessel_ffiFFI)
            try core?.setAlwaysProxy(enabled: enabled)
            #endif
        }
    }

    func setMetadataEnabled(_ enabled: Bool) async throws {
        try await run { [self] in
            #if canImport(VesselFFIBindings) || canImport(vessel_ffiFFI)
            try core?.setMetadataEnabled(enabled: enabled)
            #endif
        }
    }

    func setTmdbApiKey(_ key: String?) async throws {
        try await run { [self] in
            #if canImport(VesselFFIBindings) || canImport(vessel_ffiFFI)
            try core?.setTmdbApiKey(apiKey: key)
            #endif
        }
    }

    func clearRuntimeCaches() async {
        _ = try? await run { [self] in
            #if canImport(VesselFFIBindings) || canImport(vessel_ffiFFI)
            core?.clearRuntimeCaches()
            #endif
        }
    }

    // MARK: - Home, Search, Details & Streams

    func startHomeFeedsStream(pluginIds: [String]? = nil) async throws {
        _ = try await run { [self] () -> Bool in
            #if canImport(VesselFFIBindings) || canImport(vessel_ffiFFI)
            _ = try core?.startHomeFeedsStream(pluginIds: pluginIds)
            #endif
            return true
        }
    }

    func getHomeFeeds(pluginIds: [String]? = nil) async throws -> [HomeSection] {
        try await run { [self] in
            #if canImport(VesselFFIBindings) || canImport(vessel_ffiFFI)
            guard let core else { return [] }
            let raw = try core.getHomeFeedsJson(pluginIds: pluginIds)
            return decodeHomeShelves(from: raw)
            #else
            return []
            #endif
        }
    }

    func getCachedHomeFeeds() async throws -> [HomeSection] {
        try await run { [self] in
            #if canImport(VesselFFIBindings) || canImport(vessel_ffiFFI)
            guard let core else { return [] }
            let raw = try core.getCachedHomeFeedsJson(pluginIds: nil)
            return decodeHomeShelves(from: raw)
            #else
            return []
            #endif
        }
    }

    private func decodeHomeShelves(from json: String) -> [HomeSection] {
        struct RustMediaSummary: Decodable {
            var nativeId: String
            var pluginId: String?
            var type: String?
            var isAnime: Bool?
            var title: String
            var year: Int?
            var poster: String?
            var backdrop: String?
            var rating: Double?
        }
        struct RustHomeSection: Decodable {
            var id: String?
            var title: String
            var items: [RustMediaSummary]
        }
        struct RustHomeShelfResult: Decodable {
            var pluginId: String
            var pluginName: String
            var sections: [RustHomeSection]
        }
        guard let shelves = try? decode([RustHomeShelfResult].self, from: json) else {
            return (try? decode([HomeSection].self, from: json)) ?? []
        }
        var out: [HomeSection] = []
        for shelf in shelves {
            for (idx, sec) in shelf.sections.enumerated() where !sec.items.isEmpty {
                let items = sec.items.map { m in
                    MediaItem(
                        pluginId: m.pluginId ?? shelf.pluginId,
                        nativeId: m.nativeId,
                        title: m.title,
                        mediaType: m.type ?? "movie",
                        posterUrl: m.poster,
                        backdropUrl: m.backdrop ?? m.poster,
                        year: m.year,
                        rating: m.rating,
                        isAnime: m.isAnime
                    )
                }
                out.append(HomeSection(
                    id: "\(shelf.pluginId)::\(sec.id ?? "\(idx)")",
                    pluginId: shelf.pluginId,
                    pluginName: shelf.pluginName,
                    title: sec.title,
                    items: items
                ))
            }
        }
        return out
    }

    func searchStreams(query: String, pluginIds: [String]? = nil) async throws {
        try await run { [self] in
            #if canImport(VesselFFIBindings) || canImport(vessel_ffiFFI)
            _ = try core?.searchStreams(query: query, filtersJson: nil, page: 1, pluginIds: pluginIds)
            #endif
        }
    }

    func cancelSearch() async {
        _ = try? await run { [self] in
            #if canImport(VesselFFIBindings) || canImport(vessel_ffiFFI)
            core?.cancelSearch()
            #endif
        }
    }

    static func parseMediaDetails(from obj: [String: Any], fallbackPluginId: String, fallbackNativeId: String) -> MediaDetails {
        let title = obj["title"] as? String ?? fallbackNativeId
        let originalTitle = obj["originalTitle"] as? String ?? obj["original_title"] as? String
        let mediaType = obj["type"] as? String ?? obj["mediaType"] as? String ?? "movie"
        let isAnime = obj["isAnime"] as? Bool ?? obj["is_anime"] as? Bool
        let poster = obj["poster"] as? String ?? obj["posterUrl"] as? String
        let backdrop = obj["backdrop"] as? String ?? obj["backdropUrl"] as? String ?? poster
        let trailerUrl = obj["trailerUrl"] as? String ?? obj["trailer_url"] as? String
        let status = obj["status"] as? String
        let overview = obj["synopsis"] as? String ?? obj["overview"] as? String
        let year = (obj["year"] as? NSNumber)?.intValue
        let rating = (obj["rating"] as? NSNumber)?.doubleValue
        let genres = obj["genres"] as? [String]

        var extIds: ExternalIds? = nil
        if let ext = obj["externalIds"] as? [String: Any] {
            extIds = ExternalIds(
                imdbId: ext["imdb"] as? String ?? ext["imdbId"] as? String,
                tmdbId: (ext["tmdb"] as? NSNumber)?.stringValue ?? ext["tmdb"] as? String ?? ext["tmdbId"] as? String,
                anilistId: (ext["anilist"] as? NSNumber)?.stringValue ?? ext["anilistId"] as? String,
                malId: (ext["mal"] as? NSNumber)?.stringValue ?? ext["malId"] as? String,
                tvdbId: (ext["tvdb"] as? NSNumber)?.stringValue ?? ext["tvdbId"] as? String
            )
        }

        let rawEpisodes = obj["episodes"] as? [[String: Any]] ?? []
        var seasonBuckets: [Int: [EpisodeItem]] = [:]
        for ep in rawEpisodes {
            let streamId = (ep["streamId"] as? String) ?? (ep["nativeId"] as? String) ?? ""
            guard !streamId.isEmpty else { continue }
            let sNum = (ep["season"] as? NSNumber)?.intValue ?? (ep["seasonNumber"] as? NSNumber)?.intValue ?? 1
            let eNum = (ep["episode"] as? NSNumber)?.intValue ?? (ep["episodeNumber"] as? NSNumber)?.intValue ?? 1
            let epItem = EpisodeItem(
                nativeId: streamId,
                seasonNumber: sNum,
                episodeNumber: eNum,
                title: ep["title"] as? String,
                overview: ep["overview"] as? String,
                thumbnailUrl: ep["thumbnail"] as? String ?? ep["thumbnailUrl"] as? String,
                airDate: ep["airDate"] as? String ?? ep["air_date"] as? String,
                durationMinutes: (ep["durationMinutes"] as? NSNumber)?.intValue
            )
            seasonBuckets[sNum, default: []].append(epItem)
        }

        let seasons: [SeasonItem] = seasonBuckets.keys.sorted().map { sNum in
            let eps = (seasonBuckets[sNum] ?? []).sorted { $0.episodeNumber < $1.episodeNumber }
            return SeasonItem(seasonNumber: sNum, name: nil, episodes: eps)
        }

        return MediaDetails(
            pluginId: obj["pluginId"] as? String ?? fallbackPluginId,
            nativeId: obj["nativeId"] as? String ?? fallbackNativeId,
            title: title,
            originalTitle: originalTitle,
            mediaType: mediaType,
            isAnime: isAnime,
            posterUrl: poster,
            backdropUrl: backdrop,
            trailerUrl: trailerUrl,
            status: status,
            overview: overview,
            year: year,
            rating: rating,
            genres: genres,
            cast: nil,
            seasons: seasons.isEmpty ? nil : seasons,
            externalIds: extIds
        )
    }

    func getDetails(pluginId: String, nativeId: String, preferredLang: String? = nil) async throws -> MediaDetails {
        try await run { [self] in
            #if canImport(VesselFFIBindings) || canImport(vessel_ffiFFI)
            guard let core else {
                throw NSError(domain: "VesselFFI", code: -2, userInfo: [NSLocalizedDescriptionKey: "Engine not initialized"])
            }
            let raw = try core.getDetailsJson(pluginId: pluginId, nativeId: nativeId, preferredLang: preferredLang)
            guard let data = raw.data(using: .utf8),
                  let obj = try JSONSerialization.jsonObject(with: data) as? [String: Any] else {
                throw NSError(domain: "VesselFFI", code: -3, userInfo: [NSLocalizedDescriptionKey: "Invalid MediaDetail JSON"])
            }
            return Self.parseMediaDetails(from: obj, fallbackPluginId: pluginId, fallbackNativeId: nativeId)
            #else
            return MediaDetails(pluginId: pluginId, nativeId: nativeId, title: nativeId, mediaType: "movie")
            #endif
        }
    }

    private static func parseStreamCandidates(from raw: String, fallbackPluginId: String) -> [StreamCandidate] {
        guard let data = raw.data(using: .utf8),
              let parsed = try? JSONSerialization.jsonObject(with: data) else {
            return []
        }
        let arr: [[String: Any]]
        if let direct = parsed as? [[String: Any]] {
            arr = direct
        } else if let obj = parsed as? [String: Any], let nested = obj["streams"] as? [[String: Any]] {
            arr = nested
        } else {
            return []
        }

        return arr.compactMap { s -> StreamCandidate? in
            guard let url = s["url"] as? String, !url.isEmpty else { return nil }
            let pluginLabel = s["pluginName"] as? String
            let rawLabel = s["label"] as? String ?? s["quality"] as? String ?? "Stream"
            let label = (pluginLabel != nil && !rawLabel.contains(pluginLabel!)) ? "[\(pluginLabel!)] \(rawLabel)" : rawLabel
            let kind = s["kind"] as? String ?? s["format"] as? String ?? "auto"
            let headers = s["headers"] as? [String: String]
            let flags = s["flags"] as? [String]
            let rawSubs = s["subtitles"] as? [[String: Any]] ?? []
            let subs: [StreamSubtitle] = rawSubs.compactMap { sub in
                let sourceObj = sub["source"] as? [String: Any]
                guard let sUrl = (sourceObj?["url"] as? String) ?? (sub["url"] as? String), !sUrl.isEmpty else { return nil }
                let lang = sub["lang"] as? String ?? sub["language"] as? String ?? "und"
                let sLabel = sub["label"] as? String ?? lang.uppercased()
                return StreamSubtitle(url: sUrl, language: lang, label: sLabel, format: sub["format"] as? String)
            }
            return StreamCandidate(
                url: url,
                label: label,
                quality: s["quality"] as? String,
                format: kind,
                headers: headers,
                flags: flags,
                subtitles: subs.isEmpty ? nil : subs,
                isLive: kind == "live",
                pluginId: s["pluginId"] as? String ?? fallbackPluginId
            )
        }
    }

    func getStreams(
        pluginId: String,
        nativeId: String,
        episodeNativeId: String?,
        season: Int = 1,
        episode: Int = 1,
        isMovie: Bool = false,
        externalIds: ExternalIds? = nil
    ) async throws -> [StreamCandidate] {
        var extDict: [String: Any] = [:]
        if let ext = externalIds {
            if let imdb = ext.imdbId, !imdb.isEmpty { extDict["imdb"] = imdb }
            if let tmdbStr = ext.tmdbId, let tmdbNum = UInt64(tmdbStr) { extDict["tmdb"] = tmdbNum }
            if let aniStr = ext.anilistId, let aniNum = UInt64(aniStr) { extDict["anilist"] = aniNum }
            if let malStr = ext.malId, let malNum = UInt64(malStr) { extDict["mal"] = malNum }
            if let tvdbStr = ext.tvdbId, let tvdbNum = UInt64(tvdbStr) { extDict["tvdb"] = tvdbNum }
        }
        let extJson: String? = extDict.isEmpty
            ? nil
            : (try? JSONSerialization.data(withJSONObject: extDict)).flatMap { String(data: $0, encoding: .utf8) }

        return try await run { [self] in
            #if canImport(VesselFFIBindings) || canImport(vessel_ffiFFI)
            guard let core else { return [] }
            let epId = episodeNativeId ?? nativeId
            var firstError: Error? = nil

            do {
                let raw = try core.getStreamsWithExternalIdsJson(
                    pluginId: pluginId,
                    nativeId: nativeId,
                    episodeId: epId,
                    season: UInt32(max(1, season)),
                    episode: UInt32(max(1, episode)),
                    absoluteEpisode: nil,
                    isMovie: isMovie,
                    externalIdsJson: extJson
                )
                let candidates = Self.parseStreamCandidates(from: raw, fallbackPluginId: pluginId)
                if !candidates.isEmpty { return candidates }
            } catch {
                if error.localizedDescription.contains("VesselDomainBlockedError") {
                    throw error
                }
                firstError = error
            }

            do {
                let fallbackRaw = try core.getStreamsJson(pluginId: pluginId, episodeId: epId)
                let fallbackCandidates = Self.parseStreamCandidates(from: fallbackRaw, fallbackPluginId: pluginId)
                if !fallbackCandidates.isEmpty { return fallbackCandidates }
            } catch {
                if error.localizedDescription.contains("VesselDomainBlockedError") {
                    throw error
                }
                if firstError == nil { firstError = error }
            }

            if let firstError {
                throw firstError
            }
            return []
            #else
            return []
            #endif
        }
    }

    func discoverCrossSourceMatches(
        title: String,
        originalTitle: String? = nil,
        mediaType: String,
        year: Int?,
        excludePluginId: String,
        externalIds: ExternalIds?
    ) async throws -> [CrossSourceMatch] {
        _ = externalIds
        return try await run { [self] in
            #if canImport(VesselFFIBindings) || canImport(vessel_ffiFFI)
            guard let core else { return [] }
            let json = try core.discoverCrossSourceMatchesJson(
                excludePluginId: excludePluginId,
                title: title,
                originalTitle: originalTitle,
                year: year.map { UInt16($0) },
                mediaType: mediaType
            )
            guard let data = json.data(using: .utf8),
                  let arr = try? JSONSerialization.jsonObject(with: data) as? [[String: Any]] else {
                return []
            }
            return arr.compactMap { m -> CrossSourceMatch? in
                guard let pid = m["pluginId"] as? String,
                      let nid = m["nativeId"] as? String else { return nil }
                let mTitle = m["matchedTitle"] as? String ?? m["title"] as? String ?? nid
                let pName = m["pluginName"] as? String ?? pid
                let poster = m["poster"] as? String ?? m["posterUrl"] as? String
                let yr = (m["year"] as? NSNumber)?.intValue
                return CrossSourceMatch(
                    pluginId: pid,
                    pluginName: pName,
                    nativeId: nid,
                    title: mTitle,
                    year: yr,
                    posterUrl: poster,
                    mediaType: m["mediaType"] as? String ?? mediaType
                )
            }
            #else
            return []
            #endif
        }
    }

    struct MetadataSearchHitModel: Identifiable, Equatable {
        let canonicalId: String
        let provider: String
        let title: String
        let originalTitle: String?
        let year: Int?
        let mediaType: String?
        let posterUrl: String?
        let synopsis: String?
        var id: String { "\(provider)::\(canonicalId)" }
    }

    func searchMetadata(query: String, provider: String = "all", preferredLang: String = "en") async throws -> [MetadataSearchHitModel] {
        try await run { [self] in
            #if canImport(VesselFFIBindings) || canImport(vessel_ffiFFI)
            guard let core else { return [] }
            let raw = try core.searchMetadataJson(query: query, provider: provider, preferredLang: preferredLang)
            guard let data = raw.data(using: .utf8),
                  let obj = try? JSONSerialization.jsonObject(with: data) as? [String: Any],
                  let hits = obj["hits"] as? [[String: Any]] else {
                return []
            }
            return hits.compactMap { h in
                guard let cid = h["canonicalId"] as? String,
                      let title = h["title"] as? String else { return nil }
                return MetadataSearchHitModel(
                    canonicalId: cid,
                    provider: h["provider"] as? String ?? "metadata",
                    title: title,
                    originalTitle: h["originalTitle"] as? String,
                    year: (h["year"] as? NSNumber)?.intValue,
                    mediaType: h["mediaType"] as? String,
                    posterUrl: h["poster"] as? String,
                    synopsis: h["synopsis"] as? String
                )
            }
            #else
            return []
            #endif
        }
    }

    func setMetadataOverride(pluginId: String, nativeId: String, canonicalId: String?, isDisabled: Bool = false) async throws {
        try await run { [self] in
            #if canImport(VesselFFIBindings) || canImport(vessel_ffiFFI)
            try core?.setMetadataOverride(
                pluginId: pluginId,
                nativeId: nativeId,
                canonicalId: canonicalId,
                isDisabled: isDisabled
            )
            #endif
        }
    }

    func preparePlaybackUrl(candidate: StreamCandidate) async throws -> String {
        let validKinds: Set<String> = ["hls", "dash", "mpeg_ts", "mp4", "mkv", "webm", "auto", "embed", "torrent"]
        let rawKind = (candidate.format ?? "").lowercased()
        let safeKind: String = {
            if validKinds.contains(rawKind) { return rawKind }
            let u = candidate.url.lowercased()
            if u.contains(".m3u8") { return "hls" }
            if u.contains(".mpd") { return "dash" }
            if u.contains(".mp4") { return "mp4" }
            if u.contains(".mkv") { return "mkv" }
            return "auto"
        }()
        let validFlags: Set<String> = ["subtitled", "dubbed", "multi_audio", "hdr", "direct", "requires_proxy"]
        let safeFlags = (candidate.flags ?? []).filter { validFlags.contains($0.lowercased()) }

        var rustCandidate: [String: Any] = [
            "url": candidate.url,
            "kind": safeKind,
            "label": candidate.label,
            "headers": candidate.headers ?? [:],
            "flags": safeFlags,
            "subtitles": [],
        ]
        if let q = candidate.quality, !q.isEmpty {
            rustCandidate["quality"] = q
        }
        let data = try JSONSerialization.data(withJSONObject: rustCandidate)
        let json = String(data: data, encoding: .utf8) ?? "{}"
        return try await run { [self] in
            #if canImport(VesselFFIBindings) || canImport(vessel_ffiFFI)
            guard let core else { return candidate.url }
            return (try? core.preparePlaybackUrl(candidateJson: json)) ?? candidate.url
            #else
            return candidate.url
            #endif
        }
    }

    func getLinkedSources(pluginId: String, nativeId: String) async throws -> [LinkedSourceModel] {
        try await run { [self] in
            #if canImport(VesselFFIBindings) || canImport(vessel_ffiFFI)
            guard let core else { return [] }
            let raw = try core.getLinkedSourcesJson(pluginId: pluginId, nativeId: nativeId)
            guard let data = raw.data(using: .utf8),
                  let arr = try? JSONSerialization.jsonObject(with: data) as? [[String: Any]] else {
                return []
            }
            return arr.compactMap { obj in
                guard let pid = obj["pluginId"] as? String,
                      let nid = obj["nativeId"] as? String else { return nil }
                return LinkedSourceModel(
                    pluginId: pid,
                    pluginName: obj["pluginName"] as? String,
                    nativeId: nid,
                    title: obj["title"] as? String ?? nid,
                    posterUrl: obj["poster"] as? String ?? obj["posterUrl"] as? String
                )
            }
            #else
            return []
            #endif
        }
    }

    func setLinkedSources(pluginId: String, nativeId: String, sources: [LinkedSourceModel]) async throws -> [LinkedSourceModel] {
        let dicts: [[String: Any]] = sources.map { s in
            var d: [String: Any] = [
                "pluginId": s.pluginId,
                "nativeId": s.nativeId,
                "title": s.title,
            ]
            if let pn = s.pluginName { d["pluginName"] = pn }
            if let p = s.posterUrl { d["poster"] = p }
            return d
        }
        let data = try JSONSerialization.data(withJSONObject: dicts)
        let json = String(data: data, encoding: .utf8) ?? "[]"
        return try await run { [self] in
            #if canImport(VesselFFIBindings) || canImport(vessel_ffiFFI)
            guard let core else { return sources }
            _ = try core.setLinkedSourcesJson(pluginId: pluginId, nativeId: nativeId, sourcesJson: json)
            return sources
            #else
            return sources
            #endif
        }
    }

    func batchMarkEpisodesWatched(
        pluginId: String,
        nativeId: String,
        title: String,
        posterUrl: String?,
        backdropUrl: String?,
        episodes: [EpisodeItem],
        completed: Bool
    ) async throws {
        var payload: [String: Any] = [
            "pluginId": pluginId,
            "nativeId": nativeId,
            "title": title,
            "completed": completed,
            "episodes": episodes.map { ep -> [String: Any] in
                var d: [String: Any] = [
                    "streamId": ep.nativeId,
                    "season": max(1, ep.seasonNumber),
                    "episode": max(1, ep.episodeNumber),
                ]
                if let t = ep.title { d["episodeTitle"] = t }
                return d
            },
        ]
        if let p = posterUrl { payload["posterUrl"] = p }
        if let b = backdropUrl { payload["backdropUrl"] = b }
        let data = try JSONSerialization.data(withJSONObject: payload)
        let json = String(data: data, encoding: .utf8) ?? "{}"
        try await run { [self] in
            #if canImport(VesselFFIBindings) || canImport(vessel_ffiFFI)
            try core?.batchMarkEpisodesWatchedJson(payloadJson: json)
            #endif
        }
    }

    func searchSubtitles(query: String, imdbId: String?, language: String?) async throws -> [StreamSubtitle] {
        let payload: [String: Any?] = [
            "query": query,
            "imdbId": imdbId,
            "language": language,
        ]
        let data = try JSONSerialization.data(withJSONObject: payload.compactMapValues { $0 })
        let payloadJson = String(data: data, encoding: .utf8) ?? "{}"
        return try await run { [self] in
            #if canImport(VesselFFIBindings) || canImport(vessel_ffiFFI)
            guard let core else { return [] }
            let json = try core.searchSubtitlesJson(queryJson: payloadJson, targetPlugins: nil)
            return try decode([StreamSubtitle].self, from: json)
            #else
            return []
            #endif
        }
    }

    // MARK: - Progress, Library & Downloads

    private static func parseWatchProgressList(from raw: String) -> [WatchProgressItem] {
        guard let data = raw.data(using: .utf8),
              let arr = try? JSONSerialization.jsonObject(with: data) as? [[String: Any]] else {
            return []
        }
        return arr.compactMap { obj in
            let media = obj["media"] as? [String: Any]
            let pid = media?["pluginId"] as? String ?? obj["pluginId"] as? String ?? ""
            let nid = media?["nativeId"] as? String ?? obj["nativeId"] as? String ?? ""
            guard !pid.isEmpty, !nid.isEmpty else { return nil }
            let streamId = obj["streamId"] as? String ?? obj["episodeNativeId"] as? String
            let title = obj["title"] as? String ?? nid
            let epTitle = obj["episodeTitle"] as? String
            let season = (obj["season"] as? NSNumber)?.intValue ?? (obj["seasonNumber"] as? NSNumber)?.intValue
            let episode = (obj["episode"] as? NSNumber)?.intValue ?? (obj["episodeNumber"] as? NSNumber)?.intValue
            let pos = (obj["positionMs"] as? NSNumber)?.uint64Value ?? 0
            let dur = (obj["durationMs"] as? NSNumber)?.uint64Value ?? 0
            return WatchProgressItem(
                pluginId: pid,
                nativeId: nid,
                episodeNativeId: streamId,
                title: title,
                episodeTitle: epTitle,
                seasonNumber: season,
                episodeNumber: episode,
                posterUrl: obj["posterUrl"] as? String,
                backdropUrl: obj["backdropUrl"] as? String,
                mediaType: obj["mediaType"] as? String ?? (season != nil ? "series" : "movie"),
                positionMs: pos,
                durationMs: dur,
                updatedAt: (obj["updatedAt"] as? NSNumber)?.int64Value
            )
        }
    }

    func listContinueWatching(limit: UInt32 = 24) async throws -> [WatchProgressItem] {
        try await run { [self] in
            #if canImport(VesselFFIBindings) || canImport(vessel_ffiFFI)
            guard let core else { return [] }
            let raw = try core.listContinueWatchingJson(limit: limit)
            return Self.parseWatchProgressList(from: raw)
            #else
            return []
            #endif
        }
    }

    func listMediaWatchProgress(pluginId: String, nativeId: String) async throws -> [WatchProgressItem] {
        try await run { [self] in
            #if canImport(VesselFFIBindings) || canImport(vessel_ffiFFI)
            guard let core else { return [] }
            let raw = try core.listMediaWatchProgressJson(pluginId: pluginId, nativeId: nativeId)
            return Self.parseWatchProgressList(from: raw)
            #else
            return []
            #endif
        }
    }

    func recordProgress(_ progress: WatchProgressItem) async throws {
        let nowIso = ISO8601DateFormatter().string(from: Date())
        let ratio = progress.durationMs > 0 ? Double(progress.positionMs) / Double(progress.durationMs) : 0
        var dict: [String: Any] = [
            "media": [
                "pluginId": progress.pluginId,
                "nativeId": progress.nativeId,
            ],
            "streamId": progress.episodeNativeId ?? progress.nativeId,
            "season": max(1, progress.seasonNumber ?? 1),
            "episode": max(1, progress.episodeNumber ?? 1),
            "title": progress.title,
            "positionMs": progress.positionMs,
            "durationMs": progress.durationMs,
            "completed": ratio >= 0.90,
            "lastWatchedAt": nowIso,
        ]
        if let epTitle = progress.episodeTitle { dict["episodeTitle"] = epTitle }
        if let poster = progress.posterUrl { dict["posterUrl"] = poster }
        if let backdrop = progress.backdropUrl { dict["backdropUrl"] = backdrop }
        let data = try JSONSerialization.data(withJSONObject: dict)
        let json = String(data: data, encoding: .utf8) ?? "{}"
        try await run { [self] in
            #if canImport(VesselFFIBindings) || canImport(vessel_ffiFFI)
            try core?.recordProgressJson(progressJson: json)
            #endif
        }
    }

    func deleteWatchProgress(pluginId: String, nativeId: String) async throws {
        try await run { [self] in
            #if canImport(VesselFFIBindings) || canImport(vessel_ffiFFI)
            try core?.deleteWatchProgress(pluginId: pluginId, nativeId: nativeId)
            #endif
        }
    }

    func listLibrary(status: String? = nil) async throws -> [LibraryItemModel] {
        try await run { [self] in
            #if canImport(VesselFFIBindings) || canImport(vessel_ffiFFI)
            guard let core else { return [] }
            let raw = try core.listLibraryJson(status: status)
            guard let data = raw.data(using: .utf8),
                  let arr = try? JSONSerialization.jsonObject(with: data) as? [[String: Any]] else {
                return []
            }
            return arr.compactMap { obj in
                let media = obj["media"] as? [String: Any]
                let pid = media?["pluginId"] as? String ?? obj["pluginId"] as? String ?? ""
                let nid = media?["nativeId"] as? String ?? obj["nativeId"] as? String ?? ""
                guard !pid.isEmpty, !nid.isEmpty else { return nil }
                return LibraryItemModel(
                    pluginId: pid,
                    nativeId: nid,
                    title: obj["title"] as? String ?? nid,
                    mediaType: obj["mediaType"] as? String ?? "movie",
                    status: obj["status"] as? String ?? "watching",
                    posterUrl: obj["posterUrl"] as? String ?? obj["poster"] as? String,
                    backdropUrl: obj["backdropUrl"] as? String,
                    year: (obj["year"] as? NSNumber)?.intValue,
                    rating: (obj["rating"] as? NSNumber)?.doubleValue,
                    updatedAt: (obj["updatedAt"] as? NSNumber)?.int64Value
                )
            }
            #else
            return []
            #endif
        }
    }

    func upsertLibraryItem(_ item: LibraryItemModel) async throws {
        let nowIso = ISO8601DateFormatter().string(from: Date())
        let normalizedType: String = {
            let t = item.mediaType.lowercased()
            if t == "series" || t == "live" { return t }
            return "movie"
        }()
        var dict: [String: Any] = [
            "media": [
                "pluginId": item.pluginId,
                "nativeId": item.nativeId,
            ],
            "mediaType": normalizedType,
            "isAnime": false,
            "title": item.title,
            "status": item.status,
            "addedAt": nowIso,
            "updatedAt": nowIso,
        ]
        if let poster = item.posterUrl { dict["posterUrl"] = poster }
        if let yr = item.year { dict["year"] = yr }
        let data = try JSONSerialization.data(withJSONObject: dict)
        let json = String(data: data, encoding: .utf8) ?? "{}"
        try await run { [self] in
            #if canImport(VesselFFIBindings) || canImport(vessel_ffiFFI)
            try core?.upsertLibraryJson(itemJson: json)
            #endif
        }
    }

    func deleteLibraryItem(pluginId: String, nativeId: String) async throws {
        try await run { [self] in
            #if canImport(VesselFFIBindings) || canImport(vessel_ffiFFI)
            try core?.deleteLibraryItem(pluginId: pluginId, nativeId: nativeId)
            #endif
        }
    }

    func getLibraryStats() async throws -> LibraryStats {
        try await run { [self] in
            #if canImport(VesselFFIBindings) || canImport(vessel_ffiFFI)
            guard let core else { return LibraryStats() }
            return try decode(LibraryStats.self, from: try core.getLibraryStatsJson())
            #else
            return LibraryStats()
            #endif
        }
    }

    func listDownloads() async throws -> [DownloadItemModel] {
        try await run { [self] in
            #if canImport(VesselFFIBindings) || canImport(vessel_ffiFFI)
            guard let core else { return [] }
            return try decode([DownloadItemModel].self, from: try core.listDownloadsJson())
            #else
            return []
            #endif
        }
    }

    func pauseDownload(id: String) async throws {
        try await run { [self] in
            #if canImport(VesselFFIBindings) || canImport(vessel_ffiFFI)
            try core?.pauseDownload(downloadId: id)
            #endif
        }
    }

    func resumeDownload(id: String) async throws {
        try await run { [self] in
            #if canImport(VesselFFIBindings) || canImport(vessel_ffiFFI)
            _ = try core?.resumeDownloadJson(downloadId: id)
            #endif
        }
    }

    func deleteDownload(id: String) async throws {
        try await run { [self] in
            #if canImport(VesselFFIBindings) || canImport(vessel_ffiFFI)
            try core?.deleteDownload(downloadId: id)
            #endif
        }
    }

    // MARK: - IPTV / Live TV

    func listIptvProfiles() async throws -> [IptvProfileModel] {
        try await run { [self] in
            #if canImport(VesselFFIBindings) || canImport(vessel_ffiFFI)
            guard let core else { return [] }
            return try decode([IptvProfileModel].self, from: try core.listIptvProfilesJson())
            #else
            return []
            #endif
        }
    }

    func upsertIptvProfile(name: String, kind: String, url: String, username: String?, password: String?, epgUrl: String?) async throws -> IptvProfileModel {
        let payload: [String: Any?] = [
            "name": name,
            "kind": kind,
            "url": url,
            "username": username,
            "password": password,
            "epgUrl": epgUrl,
        ]
        let data = try JSONSerialization.data(withJSONObject: payload.compactMapValues { $0 })
        let json = String(data: data, encoding: .utf8) ?? "{}"
        return try await run { [self] in
            #if canImport(VesselFFIBindings) || canImport(vessel_ffiFFI)
            guard let core else {
                return IptvProfileModel(id: UUID().uuidString, name: name, kind: kind, url: url)
            }
            let out = try core.upsertIptvProfileJson(payloadJson: json)
            return try decode(IptvProfileModel.self, from: out)
            #else
            return IptvProfileModel(id: UUID().uuidString, name: name, kind: kind, url: url)
            #endif
        }
    }

    func deleteIptvProfile(id: String) async throws {
        try await run { [self] in
            #if canImport(VesselFFIBindings) || canImport(vessel_ffiFFI)
            try core?.deleteIptvProfile(profileId: id)
            #endif
        }
    }

    func syncIptvProfile(id: String) async throws -> UInt32 {
        try await run { [self] in
            #if canImport(VesselFFIBindings) || canImport(vessel_ffiFFI)
            guard let core else { return 0 }
            return try core.syncIptvProfile(profileId: id)
            #else
            return 0
            #endif
        }
    }

    func searchIptvChannels(profileId: String, query: String?, group: String?, favoritesOnly: Bool) async throws -> [IptvChannelModel] {
        try await run { [self] in
            #if canImport(VesselFFIBindings) || canImport(vessel_ffiFFI)
            guard let core else { return [] }
            let json = try core.searchIptvChannelsJson(
                profileId: profileId,
                query: query,
                groupTitle: group,
                favoritesOnly: favoritesOnly,
                limit: 300
            )
            return try decode([IptvChannelModel].self, from: json)
            #else
            return []
            #endif
        }
    }

    func listIptvGroups(profileId: String) async throws -> [String] {
        try await run { [self] in
            #if canImport(VesselFFIBindings) || canImport(vessel_ffiFFI)
            guard let core else { return [] }
            return try core.listIptvGroups(profileId: profileId)
            #else
            return []
            #endif
        }
    }

    func setIptvFavorite(channelId: Int64, isFavorite: Bool) async throws {
        try await run { [self] in
            #if canImport(VesselFFIBindings) || canImport(vessel_ffiFFI)
            try core?.setIptvFavorite(channelId: channelId, isFavorite: isFavorite)
            #endif
        }
    }

    func getEpgNowNext(profileId: String, tvgId: String) async throws -> EpgNowNext {
        try await run { [self] in
            #if canImport(VesselFFIBindings) || canImport(vessel_ffiFFI)
            guard let core else { return EpgNowNext() }
            let json = try core.getEpgNowNextJson(profileId: profileId, tvgId: tvgId, nowTs: nil)
            return try decode(EpgNowNext.self, from: json)
            #else
            return EpgNowNext()
            #endif
        }
    }

    // MARK: - Plugins & Shortcode Store

    func listPlugins() async throws -> [InstalledPlugin] {
        try await run { [self] in
            #if canImport(VesselFFIBindings) || canImport(vessel_ffiFFI)
            guard let core else { return [] }
            let raw = try core.listPluginsJson()
            guard let data = raw.data(using: .utf8),
                  let arr = try JSONSerialization.jsonObject(with: data) as? [[String: Any]] else {
                return []
            }
            return arr.compactMap { entry -> InstalledPlugin? in
                guard let manifest = entry["manifest"] as? [String: Any],
                      let id = manifest["id"] as? String,
                      let name = manifest["name"] as? String else {
                    return nil
                }
                let version = manifest["version"] as? String ?? "1.0.0"
                let enabled = entry["enabled"] as? Bool ?? true
                let sourceType = entry["sourceType"] as? String ?? entry["source_type"] as? String
                let repoId = entry["repoId"] as? String ?? entry["repo_id"] as? String
                let repoIconUrl = entry["repoIconUrl"] as? String ?? entry["repo_icon_url"] as? String
                let sourceUrl = entry["sourceUrl"] as? String ?? entry["source_url"] as? String
                let allowedDomains = (entry["allowedDomains"] as? [String]) ?? (manifest["domains"] as? [String])

                let schemaRaw = manifest["settingsSchema"] as? [[String: Any]] ?? []
                let schema: [PluginSettingField] = schemaRaw.compactMap { f in
                    guard let key = f["key"] as? String, let label = f["label"] as? String else { return nil }
                    let kind = (f["type"] as? String) ?? (f["kind"] as? String) ?? "text"
                    let defVal: String? = {
                        if let s = f["default"] as? String { return s }
                        if let b = f["default"] as? Bool { return b ? "true" : "false" }
                        if let n = f["default"] as? NSNumber { return n.stringValue }
                        return nil
                    }()
                    let opts: [String]? = (f["options"] as? [[String: Any]])?.compactMap {
                        ($0["value"] as? String) ?? ($0["label"] as? String)
                    } ?? (f["options"] as? [String])
                    return PluginSettingField(
                        key: key,
                        label: label,
                        kind: kind,
                        description: f["placeholder"] as? String ?? f["description"] as? String,
                        defaultValue: defVal,
                        options: opts
                    )
                }

                return InstalledPlugin(
                    id: id,
                    name: name,
                    version: version,
                    description: manifest["description"] as? String,
                    author: manifest["author"] as? String,
                    icon: manifest["icon"] as? String,
                    language: manifest["language"] as? String,
                    contentTypes: manifest["contentTypes"] as? [String],
                    capabilities: manifest["capabilities"] as? [String],
                    domains: allowedDomains,
                    enabled: enabled,
                    isBuiltin: sourceType == "builtin" || id.hasPrefix("vessel.builtin.") || id == "titles-container" || id == "subtitles-container",
                    repoId: repoId,
                    repoIconUrl: repoIconUrl,
                    repoUrl: sourceUrl,
                    settingsSchema: schema.isEmpty ? nil : schema
                )
            }
            #else
            return []
            #endif
        }
    }

    func resolveSource(rawInput: String) async throws -> ResolvedSourceResult {
        try await run { [self] in
            #if canImport(VesselFFIBindings) || canImport(vessel_ffiFFI)
            guard let core else {
                throw NSError(domain: "VesselFFI", code: -2, userInfo: [NSLocalizedDescriptionKey: "Engine not initialized"])
            }
            let raw = try core.resolveSourceJson(rawInput: rawInput)
            guard let data = raw.data(using: .utf8),
                  let obj = try JSONSerialization.jsonObject(with: data) as? [String: Any] else {
                throw NSError(domain: "VesselFFI", code: -3, userInfo: [NSLocalizedDescriptionKey: "Invalid source response"])
            }
            let resolvedUrl = obj["resolvedUrl"] as? String ?? obj["resolved_url"] as? String ?? rawInput
            let badge = obj["badge"] as? String ?? "community"

            if let repo = obj["repo"] as? [String: Any] {
                let repoId = repo["id"] as? String
                let name = repo["name"] as? String ?? rawInput
                let desc = repo["description"] as? String
                let rawPlugins = repo["plugins"] as? [[String: Any]] ?? []
                let plugins: [ResolvedRepoPlugin] = rawPlugins.compactMap { p in
                    guard let pid = p["id"] as? String, let pname = p["name"] as? String else { return nil }
                    let target = (p["downloadUrl"] as? String)
                        ?? (p["sourcePath"] as? String)
                        ?? (p["download_url"] as? String)
                        ?? (p["source_path"] as? String)
                        ?? ""
                    guard !target.isEmpty else { return nil }
                    return ResolvedRepoPlugin(
                        id: pid,
                        name: pname,
                        version: p["version"] as? String ?? "1.0.0",
                        description: p["description"] as? String,
                        iconUrl: p["iconUrl"] as? String ?? p["icon_url"] as? String,
                        installTarget: target
                    )
                }
                return ResolvedSourceResult(
                    isRepository: true,
                    repoId: repoId,
                    name: name,
                    description: desc,
                    resolvedUrl: resolvedUrl,
                    badge: badge,
                    plugins: plugins
                )
            }

            let manifest = obj["manifest"] as? [String: Any] ?? [:]
            let pid = manifest["id"] as? String ?? rawInput
            let pname = manifest["name"] as? String ?? rawInput
            let pver = manifest["version"] as? String ?? "1.0.0"
            return ResolvedSourceResult(
                isRepository: false,
                repoId: nil,
                name: pname,
                description: manifest["description"] as? String,
                resolvedUrl: resolvedUrl,
                badge: badge,
                plugins: [
                    ResolvedRepoPlugin(
                        id: pid,
                        name: pname,
                        version: pver,
                        description: manifest["description"] as? String,
                        iconUrl: manifest["icon"] as? String,
                        installTarget: resolvedUrl
                    ),
                ]
            )
            #else
            return ResolvedSourceResult(isRepository: false, repoId: nil, name: rawInput, description: nil, resolvedUrl: rawInput, badge: "community", plugins: [])
            #endif
        }
    }

    func installSinglePackage(rawInput: String, repoId: String? = nil) async throws {
        try await run { [self] in
            #if canImport(VesselFFIBindings) || canImport(vessel_ffiFFI)
            _ = try core?.installSourceJson(rawInput: rawInput, repoId: repoId)
            #endif
        }
    }

    /// Resolves any shortcode, repo URL, or single plugin URL and installs all resolved plugins with live progress.
    func installSource(
        rawInput: String,
        onProgress: (@Sendable (InstallProgressState) -> Void)? = nil
    ) async throws -> Int {
        let resolved = try await resolveSource(rawInput: rawInput)
        if !resolved.isRepository {
            onProgress?(InstallProgressState(sourceName: resolved.name, completed: 0, total: 1, currentPluginName: resolved.name))
            try await installSinglePackage(rawInput: resolved.resolvedUrl, repoId: nil)
            onProgress?(InstallProgressState(sourceName: resolved.name, completed: 1, total: 1, currentPluginName: resolved.name))
            return 1
        }
        let total = resolved.plugins.count
        var installedCount = 0
        for (idx, plugin) in resolved.plugins.enumerated() {
            onProgress?(InstallProgressState(sourceName: resolved.name, completed: idx, total: total, currentPluginName: plugin.name))
            if (try? await installSinglePackage(rawInput: plugin.installTarget, repoId: resolved.repoId ?? resolved.name)) != nil {
                installedCount += 1
            }
        }
        onProgress?(InstallProgressState(sourceName: resolved.name, completed: total, total: total, currentPluginName: ""))
        return installedCount
    }

    func listShortcodeStore() async throws -> [ShortcodeStoreEntry] {
        try await run { [self] in
            #if canImport(VesselFFIBindings) || canImport(vessel_ffiFFI)
            guard let core else { return [] }
            let raw = try core.listShortcodeStoreJson()
            struct RustShortcodeEntry: Decodable {
                var primaryShortcode: String
                var name: String
                var description: String?
                var resolvedUrl: String
                var trustBadge: String?
                var pluginCount: Int?
                var pluginsPreview: [ShortcodeStorePluginPreview]?
            }
            if let entries = try? decode([RustShortcodeEntry].self, from: raw) {
                return entries.map { e in
                    ShortcodeStoreEntry(
                        shortcode: e.primaryShortcode,
                        name: e.name,
                        description: e.description,
                        sourceUrl: e.resolvedUrl,
                        trustBadge: e.trustBadge,
                        pluginCount: e.pluginCount,
                        plugins: e.pluginsPreview
                    )
                }
            }
            return (try? decode([ShortcodeStoreEntry].self, from: raw)) ?? []
            #else
            return []
            #endif
        }
    }

    func setPluginEnabled(id: String, enabled: Bool) async throws {
        try await run { [self] in
            #if canImport(VesselFFIBindings) || canImport(vessel_ffiFFI)
            try core?.setPluginEnabled(pluginId: id, enabled: enabled)
            #endif
        }
    }

    func uninstallPlugin(id: String) async throws {
        try await run { [self] in
            #if canImport(VesselFFIBindings) || canImport(vessel_ffiFFI)
            try core?.uninstallPlugin(pluginId: id)
            #endif
        }
    }

    func updateAllPlugins() async throws {
        try await run { [self] in
            #if canImport(VesselFFIBindings) || canImport(vessel_ffiFFI)
            _ = try core?.updateAllPluginsJson()
            #endif
        }
    }

    func grantPluginDomain(pluginId: String, domain: String) async throws {
        try await run { [self] in
            #if canImport(VesselFFIBindings) || canImport(vessel_ffiFFI)
            try core?.grantPluginDomain(pluginId: pluginId, domain: domain, permanent: true)
            #endif
        }
    }

    func getPluginSettings(pluginId: String) async throws -> [String: String] {
        try await run { [self] in
            #if canImport(VesselFFIBindings) || canImport(vessel_ffiFFI)
            guard let core else { return [:] }
            let json = try core.getPluginSettingsJson(pluginId: pluginId)
            guard let data = json.data(using: .utf8),
                  let dict = try JSONSerialization.jsonObject(with: data) as? [String: Any] else {
                return [:]
            }
            return dict.mapValues { "\($0)" }
            #else
            return [:]
            #endif
        }
    }

    func setPluginSettings(pluginId: String, values: [String: Any]) async throws {
        let data = try JSONSerialization.data(withJSONObject: values)
        let json = String(data: data, encoding: .utf8) ?? "{}"
        try await run { [self] in
            #if canImport(VesselFFIBindings) || canImport(vessel_ffiFFI)
            try core?.setPluginSettingsJson(pluginId: pluginId, valuesJson: json)
            #endif
        }
    }

    // MARK: - Backup, Debrid, Trackers & Cloud Sync

    func exportBackup(includeSecrets: Bool) async throws -> String {
        try await run { [self] in
            #if canImport(VesselFFIBindings) || canImport(vessel_ffiFFI)
            guard let core else { return "{}" }
            return try core.exportBackupJson(includeSecrets: includeSecrets)
            #else
            return "{\"schemaVersion\":1,\"exportedBy\":\"Vessel-Apple\"}"
            #endif
        }
    }

    func importBackup(json: String, mode: String = "merge") async throws {
        try await run { [self] in
            #if canImport(VesselFFIBindings) || canImport(vessel_ffiFFI)
            try core?.importBackupJson(backupJson: json, mode: mode)
            #endif
        }
    }

    func getDebridOverview() async throws -> DebridOverview {
        try await run { [self] in
            #if canImport(VesselFFIBindings) || canImport(vessel_ffiFFI)
            guard let core else { return DebridOverview() }
            return try decode(DebridOverview.self, from: try core.getDebridOverviewJson())
            #else
            return DebridOverview()
            #endif
        }
    }

    func saveDebridApiKey(provider: String, apiKey: String) async throws {
        try await run { [self] in
            #if canImport(VesselFFIBindings) || canImport(vessel_ffiFFI)
            try core?.saveDebridApiKey(provider: provider, apiKey: apiKey)
            #endif
        }
    }

    func removeDebridCredentials(provider: String) async throws {
        try await run { [self] in
            #if canImport(VesselFFIBindings) || canImport(vessel_ffiFFI)
            try core?.removeDebridCredentials(provider: provider)
            #endif
        }
    }

    func listTrackerAccounts() async throws -> [TrackerAccountModel] {
        try await run { [self] in
            #if canImport(VesselFFIBindings) || canImport(vessel_ffiFFI)
            guard let core else { return [] }
            return try decode([TrackerAccountModel].self, from: try core.listTrackerAccountsJson())
            #else
            return [
                TrackerAccountModel(provider: "simkl", connected: false, autoScrobble: true),
                TrackerAccountModel(provider: "trakt", connected: false, autoScrobble: true),
                TrackerAccountModel(provider: "anilist", connected: false, autoScrobble: true),
                TrackerAccountModel(provider: "mal", connected: false, autoScrobble: true),
                TrackerAccountModel(provider: "kitsu", connected: false, autoScrobble: true),
            ]
            #endif
        }
    }

    func disconnectTracker(provider: String) async throws {
        try await run { [self] in
            #if canImport(VesselFFIBindings) || canImport(vessel_ffiFFI)
            try core?.disconnectTracker(provider: provider)
            #endif
        }
    }

    func completeOAuthCallback(url: String) async throws -> String {
        try await run { [self] in
            #if canImport(VesselFFIBindings) || canImport(vessel_ffiFFI)
            guard let core else { return "ok" }
            return try core.completeOauthCallbackUri(callbackUri: url)
            #else
            return "ok"
            #endif
        }
    }

    func getCloudSyncStatus() async throws -> CloudSyncStatusModel {
        try await run { [self] in
            #if canImport(VesselFFIBindings) || canImport(vessel_ffiFFI)
            guard let core else { return CloudSyncStatusModel() }
            return try decode(CloudSyncStatusModel.self, from: try core.getCloudSyncStatusJson())
            #else
            return CloudSyncStatusModel()
            #endif
        }
    }

    struct CloudPairingPromptModel: Equatable {
        let pin: String
        let qrPayload: String
        let expiresInSecs: Int
    }

    func vesselCloudCreateKey() async throws -> String {
        try await run { [self] in
            #if canImport(VesselFFIBindings) || canImport(vessel_ffiFFI)
            guard let core else { return "" }
            let raw = try core.vesselCloudCreateKeyJson()
            if let data = raw.data(using: .utf8),
               let obj = try? JSONSerialization.jsonObject(with: data) as? [String: Any],
               let key = obj["recoveryKey"] as? String ?? obj["key"] as? String {
                return key
            }
            return (try? core.vesselCloudGetRecoveryKey()) ?? raw
            #else
            return ""
            #endif
        }
    }

    func vesselCloudGetRecoveryKey() async throws -> String {
        try await run { [self] in
            #if canImport(VesselFFIBindings) || canImport(vessel_ffiFFI)
            guard let core else { return "" }
            return try core.vesselCloudGetRecoveryKey()
            #else
            return ""
            #endif
        }
    }

    func vesselCloudStartPairing() async throws -> CloudPairingPromptModel {
        try await run { [self] in
            #if canImport(VesselFFIBindings) || canImport(vessel_ffiFFI)
            guard let core else { return CloudPairingPromptModel(pin: "", qrPayload: "", expiresInSecs: 0) }
            let raw = try core.vesselCloudStartPairingJson()
            guard let data = raw.data(using: .utf8),
                  let obj = try? JSONSerialization.jsonObject(with: data) as? [String: Any] else {
                return CloudPairingPromptModel(pin: "", qrPayload: "", expiresInSecs: 0)
            }
            let pin = obj["pin"] as? String ?? obj["code"] as? String ?? ""
            let qr = obj["qrPayload"] as? String ?? obj["uri"] as? String ?? "vessel://pair?pin=\(pin)"
            let exp = (obj["expiresInSecs"] as? NSNumber)?.intValue ?? 300
            return CloudPairingPromptModel(pin: pin, qrPayload: qr, expiresInSecs: exp)
            #else
            return CloudPairingPromptModel(pin: "123456", qrPayload: "vessel://pair?pin=123456", expiresInSecs: 300)
            #endif
        }
    }

    func vesselCloudPollPairing(pin: String) async throws -> Bool {
        try await run { [self] in
            #if canImport(VesselFFIBindings) || canImport(vessel_ffiFFI)
            guard let core else { return false }
            return try core.vesselCloudPollPairingJson(pin: pin) != nil
            #else
            return false
            #endif
        }
    }

    func vesselCloudApprovePairing(pin: String) async throws {
        try await run { [self] in
            #if canImport(VesselFFIBindings) || canImport(vessel_ffiFFI)
            try core?.vesselCloudApprovePairing(pin: pin)
            #endif
        }
    }

    func vesselCloudConnectKey(_ key: String) async throws {
        try await run { [self] in
            #if canImport(VesselFFIBindings) || canImport(vessel_ffiFFI)
            _ = try core?.vesselCloudConnectKeyJson(recoveryKey: key)
            #endif
        }
    }

    func vesselCloudSyncNow() async throws {
        try await run { [self] in
            #if canImport(VesselFFIBindings) || canImport(vessel_ffiFFI)
            _ = try core?.vesselCloudSyncNowJson()
            #endif
        }
    }

    func vesselCloudDisconnect() async throws {
        try await run { [self] in
            #if canImport(VesselFFIBindings) || canImport(vessel_ffiFFI)
            try core?.vesselCloudDisconnect()
            #endif
        }
    }

    func setCloudSyncAuto(_ enabled: Bool) async throws {
        try await run { [self] in
            #if canImport(VesselFFIBindings) || canImport(vessel_ffiFFI)
            try core?.setCloudSyncAuto(enabled: enabled)
            #endif
        }
    }
}
