import Foundation
import SwiftUI

/// Central observable state container shared across all Apple SwiftUI views.
@MainActor
final class VesselAppState: ObservableObject {
    @Published var isEngineReady: Bool = false
    @Published var engineInfo: EngineInfo = EngineInfo()
    @Published var uiPreferences: UiPreferences = UiPreferences()
    @Published var lastError: String?
    @Published var toastMessage: String?

    // Domain collections
    @Published var homeSections: [HomeSection] = []
    @Published var isLoadingHome: Bool = false
    @Published var continueWatching: [WatchProgressItem] = []
    @Published var searchResults: [MediaItem] = []
    @Published var isSearching: Bool = false
    @Published var libraryItems: [LibraryItemModel] = []
    @Published var libraryStats: LibraryStats = LibraryStats()
    @Published var downloads: [DownloadItemModel] = []
    @Published var plugins: [InstalledPlugin] = []
    @Published var shortcodeStore: [ShortcodeStoreEntry] = []
    @Published var iptvProfiles: [IptvProfileModel] = []
    @Published var installProgress: InstallProgressState?
    @Published var enrichedDetails: [String: MediaDetails] = [:]
    @Published var automationRules: [AppleAutomationRule] = []
    @Published var playerProfiles: [ApplePlayerProfile] = []

    func pluginDisplayName(for pluginId: String) -> String {
        if let name = plugins.first(where: { $0.id == pluginId })?.name, !name.isEmpty {
            return name
        }
        return pluginId
    }

    func saveAutomationRules(_ rules: [AppleAutomationRule]) {
        automationRules = rules
        if let data = try? JSONEncoder().encode(rules) {
            UserDefaults.standard.set(data, forKey: "vessel_apple_automation_rules_v1")
        }
    }

    func savePlayerProfiles(_ profiles: [ApplePlayerProfile]) {
        playerProfiles = profiles
        if let data = try? JSONEncoder().encode(profiles) {
            UserDefaults.standard.set(data, forKey: "vessel_apple_player_profiles_v1")
        }
    }

    private func loadLocalAutomations() {
        if let raw = UserDefaults.standard.data(forKey: "vessel_apple_automation_rules_v1"),
           let decoded = try? JSONDecoder().decode([AppleAutomationRule].self, from: raw) {
            automationRules = decoded
        }
        if let raw = UserDefaults.standard.data(forKey: "vessel_apple_player_profiles_v1"),
           let decoded = try? JSONDecoder().decode([ApplePlayerProfile].self, from: raw) {
            playerProfiles = decoded
        }
    }

    func isLiveTvPlugin(_ pluginId: String) -> Bool {
        let lower = pluginId.lowercased()
        if lower.hasSuffix("-tv") || lower.contains("canli") || lower.contains("iptv") {
            return true
        }
        if let plugin = plugins.first(where: { $0.id == pluginId }) {
            if plugin.contentTypes?.contains(where: { $0.lowercased() == "live" }) == true {
                return true
            }
        }
        return false
    }

    // Security prompt for [VesselDomainBlockedError]
    @Published var pendingDomainPrompt: DomainPermissionRequest?

    // Navigation
    @Published var selectedDetailItem: MediaItem?
    @Published var requestedDestination: String? = nil

    let bridge = VesselCoreBridge.shared
    let themeManager = VesselThemeManager()
    let i18n = VesselI18n()
    let playerController = PlayerController()

    func bootstrap() {
        guard !isEngineReady else { return }
        loadLocalAutomations()
        do {
            try bridge.open { [weak self] eventJson in
                Task { @MainActor [weak self] in
                    self?.handleEngineEventJson(eventJson)
                }
            }
            isEngineReady = true
            Task {
                await loadInitialState()
            }
        } catch {
            lastError = error.localizedDescription
        }
    }

    func loadInitialState() async {
        async let infoTask = try? bridge.getEngineInfo()
        async let prefsTask = try? bridge.getUiPreferences()
        async let themesTask = try? bridge.listThemes()
        async let pluginsTask = try? bridge.listPlugins()
        async let cwTask = try? bridge.listContinueWatching()
        async let cachedHomeTask = try? bridge.getCachedHomeFeeds()
        async let iptvTask = try? bridge.listIptvProfiles()

        if let info = await infoTask {
            engineInfo = info
        }
        if let prefs = await prefsTask {
            uiPreferences = prefs
            themeManager.selectTheme(id: prefs.themeId)
            i18n.setLanguage(prefs.language)
            playerController.preferredEngineMode = prefs.playerEngine
            playerController.uiStyle = prefs.playerUiStyle
            playerController.dualSubPrefs = prefs.dualSubtitles
        }
        if let themes = await themesTask {
            themeManager.mergeRemoteThemes(themes)
        }
        if let list = await pluginsTask {
            plugins = list
        }
        if let cw = await cwTask {
            continueWatching = cw
        }
        if let cached = await cachedHomeTask, !cached.isEmpty {
            homeSections = cached.filter { !isLiveTvPlugin($0.pluginId) && !$0.items.allSatisfy { $0.mediaType.lowercased() == "live" } }
        }
        if let profiles = await iptvTask {
            iptvProfiles = profiles
        }

        await refreshHomeFeeds()
    }

    func refreshHomeFeeds() async {
        isLoadingHome = true
        defer { isLoadingHome = false }
        do {
            try await bridge.startHomeFeedsStream()
            let sections = try await bridge.getHomeFeeds()
            let filtered = sections.filter { !isLiveTvPlugin($0.pluginId) && !$0.items.allSatisfy { $0.mediaType.lowercased() == "live" } }
            if !filtered.isEmpty {
                homeSections = filtered
            }
            continueWatching = (try? await bridge.listContinueWatching()) ?? continueWatching
        } catch {
            handleError(error)
        }
    }

    func refreshLibrary() async {
        libraryItems = (try? await bridge.listLibrary()) ?? libraryItems
        libraryStats = (try? await bridge.getLibraryStats()) ?? libraryStats
        continueWatching = (try? await bridge.listContinueWatching()) ?? continueWatching
    }

    func refreshDownloads() async {
        downloads = (try? await bridge.listDownloads()) ?? downloads
    }

    func refreshPlugins() async {
        plugins = (try? await bridge.listPlugins()) ?? plugins
    }

    func savePreferences(_ updated: UiPreferences) async {
        uiPreferences = updated
        themeManager.selectTheme(id: updated.themeId)
        i18n.setLanguage(updated.language)
        playerController.preferredEngineMode = updated.playerEngine
        playerController.uiStyle = updated.playerUiStyle
        playerController.dualSubPrefs = updated.dualSubtitles
        do {
            try await bridge.saveUiPreferences(updated)
        } catch {
            handleError(error)
        }
    }

    func handleIncomingURL(_ url: URL) {
        guard url.scheme?.lowercased() == "vessel" else { return }
        Task {
            do {
                let result = try await bridge.completeOAuthCallback(url: url.absoluteString)
                showToast("OAuth: \(result)")
            } catch {
                handleError(error)
            }
        }
    }

    func grantPendingDomain() async {
        guard let req = pendingDomainPrompt else { return }
        do {
            try await bridge.grantPluginDomain(pluginId: req.pluginId, domain: req.domain)
            pendingDomainPrompt = nil
            showToast("\(req.domain) permitted")
        } catch {
            handleError(error)
        }
    }

    func showToast(_ message: String) {
        toastMessage = message
        Task {
            try? await Task.sleep(nanoseconds: 2_600_000_000)
            if toastMessage == message {
                toastMessage = nil
            }
        }
    }

    func handleError(_ error: Error) {
        let msg = error.localizedDescription
        if msg.contains("VesselDomainBlockedError") {
            let domain = extractDomain(from: msg) ?? "unknown"
            pendingDomainPrompt = DomainPermissionRequest(
                pluginId: "active",
                pluginName: "Plugin",
                domain: domain,
                message: msg
            )
            return
        }
        lastError = msg
        showToast(msg)
    }

    private func extractDomain(from text: String) -> String? {
        let pattern = #"([a-zA-Z0-9-]+\.)+[a-zA-Z]{2,}"#
        guard let regex = try? NSRegularExpression(pattern: pattern),
              let match = regex.firstMatch(in: text, range: NSRange(text.startIndex..., in: text)),
              let range = Range(match.range, in: text) else {
            return nil
        }
        return String(text[range])
    }

    private func handleEngineEventJson(_ json: String) {
        guard let data = json.data(using: .utf8),
              let obj = try? JSONSerialization.jsonObject(with: data) as? [String: Any],
              let kind = obj["type"] as? String ?? obj["kind"] as? String else {
            return
        }
        switch kind {
        case "home_feed_partial_result", "home_section_loaded":
            let pluginId = obj["pluginId"] as? String ?? ""
            guard !isLiveTvPlugin(pluginId) else { return }
            let pluginName = obj["pluginName"] as? String
            if let sectionsArr = obj["sections"] as? [[String: Any]] {
                for (idx, secObj) in sectionsArr.enumerated() {
                    let title = secObj["title"] as? String ?? pluginName ?? "Catalog"
                    let secId = "\(pluginId)::\(secObj["id"] as? String ?? "\(idx)")"
                    let rawItems = secObj["items"] as? [[String: Any]] ?? []
                    let items = rawItems.compactMap { parseMediaItem($0, fallbackPluginId: pluginId) }
                    guard !items.isEmpty else { continue }
                    if items.allSatisfy({ $0.mediaType.lowercased() == "live" }) { continue }
                    let section = HomeSection(id: secId, pluginId: pluginId, pluginName: pluginName, title: title, items: items)
                    if let existingIdx = homeSections.firstIndex(where: { $0.id == secId }) {
                        homeSections[existingIdx] = section
                    } else {
                        homeSections.append(section)
                    }
                }
            }
        case "home_feed_completed":
            isLoadingHome = false
        case "metadata_enriched":
            let pluginId = obj["pluginId"] as? String ?? ""
            let nativeId = obj["nativeId"] as? String ?? ""
            if let detObj = obj["detail"] as? [String: Any], !pluginId.isEmpty, !nativeId.isEmpty {
                let enriched = VesselCoreBridge.parseMediaDetails(
                    from: detObj,
                    fallbackPluginId: pluginId,
                    fallbackNativeId: nativeId
                )
                enrichedDetails["\(pluginId)::\(nativeId)"] = enriched
            }
        case "search_partial_result", "search_result":
            let pluginId = obj["pluginId"] as? String ?? ""
            if let rawItems = obj["items"] as? [[String: Any]] {
                let parsed = rawItems.compactMap { parseMediaItem($0, fallbackPluginId: pluginId) }
                let existing = Set(searchResults.map(\.id))
                let fresh = parsed.filter { !existing.contains($0.id) }
                searchResults.append(contentsOf: fresh)
            }
        case "search_completed":
            isSearching = false
        case "domain_permission_requested":
            if let pid = obj["pluginId"] as? String, let domain = obj["domain"] as? String {
                pendingDomainPrompt = DomainPermissionRequest(
                    pluginId: pid,
                    pluginName: plugins.first(where: { $0.id == pid })?.name ?? pid,
                    domain: domain,
                    message: "Plugin '\(pid)' requested access to \(domain)."
                )
            }
        case "download_progress", "download_completed":
            Task { await refreshDownloads() }
        default:
            break
        }
    }

    private func parseMediaItem(_ dict: [String: Any], fallbackPluginId: String) -> MediaItem? {
        guard let nativeId = dict["nativeId"] as? String ?? dict["native_id"] as? String,
              let title = dict["title"] as? String else {
            return nil
        }
        let pid = dict["pluginId"] as? String ?? dict["plugin_id"] as? String ?? fallbackPluginId
        let mType = dict["type"] as? String ?? dict["mediaType"] as? String ?? "movie"
        let poster = dict["poster"] as? String ?? dict["posterUrl"] as? String
        let backdrop = dict["backdrop"] as? String ?? dict["backdropUrl"] as? String ?? poster
        let year = dict["year"] as? Int
        let rating = (dict["rating"] as? NSNumber)?.doubleValue
        let isAnime = dict["isAnime"] as? Bool
        return MediaItem(
            pluginId: pid,
            nativeId: nativeId,
            title: title,
            mediaType: mType,
            posterUrl: poster,
            backdropUrl: backdrop,
            year: year,
            rating: rating,
            isAnime: isAnime
        )
    }
}
