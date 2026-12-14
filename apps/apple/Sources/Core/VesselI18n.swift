import Foundation
import SwiftUI

/// Loads Vessel's 12 shared `locales/<lang>.json` translation bundles with `en` fallback.
/// Works seamlessly in SwiftPM (Xcode Run), `.app` bundles, and iOS/macOS app targets.
@MainActor
final class VesselI18n: ObservableObject {
    static let supportedLanguages: [(code: String, name: String)] = [
        ("en", "English"),
        ("tr", "Türkçe"),
        ("de", "Deutsch"),
        ("es", "Español"),
        ("fr", "Français"),
        ("it", "Italiano"),
        ("pt", "Português"),
        ("ru", "Русский"),
        ("ar", "العربية"),
        ("fa", "فارسی"),
        ("ja", "日本語"),
        ("zh", "中文"),
    ]

    @Published private(set) var currentLanguage: String = "en"
    @Published private(set) var revision: Int = 0
    var locale: String { currentLanguage }
    var isRTL: Bool { currentLanguage == "ar" || currentLanguage == "fa" }

    private var activeTable: [String: Any] = [:]
    private var fallbackTable: [String: Any] = [:]

    init() {
        fallbackTable = Self.loadLocaleJSON(code: "en")
        let preferred = Locale.preferredLanguages.first?.prefix(2).lowercased() ?? "en"
        let initial = Self.supportedLanguages.contains(where: { $0.code == preferred }) ? String(preferred) : "en"
        setLanguage(initial)
    }

    func setLanguage(_ code: String) {
        let normalized = code.trimmingCharacters(in: .whitespacesAndNewlines).lowercased()
        let valid = Self.supportedLanguages.contains(where: { $0.code == normalized }) ? normalized : "en"
        currentLanguage = valid
        if valid == "en" {
            activeTable = fallbackTable
        } else {
            let loaded = Self.loadLocaleJSON(code: valid)
            activeTable = loaded.isEmpty ? fallbackTable : loaded
        }
        revision &+= 1
        objectWillChange.send()
    }

    func t(_ key: String, fallback: String? = nil, args: [String: String] = [:]) -> String {
        var resolved = lookup(key, in: activeTable)
            ?? lookup(key, in: fallbackTable)
            ?? fallback
            ?? key
        for (k, v) in args {
            resolved = resolved.replacingOccurrences(of: "{\(k)}", with: v)
        }
        return resolved
    }

    private func lookup(_ dotKey: String, in table: [String: Any]) -> String? {
        if let direct = table[dotKey] as? String {
            return direct
        }
        let parts = dotKey.split(separator: ".").map(String.init)
        var cursor: Any? = table
        for part in parts {
            guard let dict = cursor as? [String: Any] else { return nil }
            cursor = dict[part]
        }
        return cursor as? String
    }

    private static func loadLocaleJSON(code: String) -> [String: Any] {
        var candidates: [URL?] = []
        #if SWIFT_PACKAGE
        candidates.append(Bundle.module.url(forResource: code, withExtension: "json", subdirectory: "Locales"))
        candidates.append(Bundle.module.url(forResource: code, withExtension: "json"))
        #endif
        candidates.append(Bundle.main.url(forResource: code, withExtension: "json", subdirectory: "Locales"))
        candidates.append(Bundle.main.url(forResource: code, withExtension: "json"))
        candidates.append(Bundle.main.resourceURL?.appendingPathComponent("Locales/\(code).json"))
        for bundle in Bundle.allBundles {
            candidates.append(bundle.url(forResource: code, withExtension: "json", subdirectory: "Locales"))
            candidates.append(bundle.resourceURL?.appendingPathComponent("Locales/\(code).json"))
        }
        for url in candidates.compactMap({ $0 }) {
            if let data = try? Data(contentsOf: url),
               let obj = try? JSONSerialization.jsonObject(with: data) as? [String: Any] {
                return obj
            }
        }
        return [:]
    }
}
