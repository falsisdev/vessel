import Foundation
#if os(macOS)
import AppKit
#endif

struct GitHubReleaseAsset: Decodable {
    let name: String
    let browser_download_url: String
}

struct GitHubLatestRelease: Decodable {
    let tag_name: String
    let html_url: String
    let body: String?
    let assets: [GitHubReleaseAsset]
}

struct AppleUpdateInfo: Identifiable, Equatable {
    var id: String { version }
    let version: String
    let releaseNotes: String
    let downloadURL: URL?
    let htmlURL: URL
}

@MainActor
final class AppUpdater: ObservableObject {
    static let shared = AppUpdater()

    @Published var availableUpdate: AppleUpdateInfo?
    @Published var isChecking = false
    @Published var isDownloading = false
    @Published var downloadProgress: Double = 0
    @Published var statusMessage: String?

    var currentVersion: String {
        (Bundle.main.infoDictionary?["CFBundleShortVersionString"] as? String) ?? "0.7.21"
    }

    func checkForUpdates(silent: Bool = true) async {
        guard !isChecking else { return }
        isChecking = true
        defer { isChecking = false }

        guard let url = URL(string: "https://api.github.com/repos/falsisdev/vessel/releases/latest") else { return }
        var req = URLRequest(url: url)
        req.setValue("application/vnd.github+json", forHTTPHeaderField: "Accept")
        req.setValue("Vessel-Apple/\(currentVersion)", forHTTPHeaderField: "User-Agent")

        do {
            let (data, response) = try await URLSession.shared.data(for: req)
            guard let http = response as? HTTPURLResponse, (200...299).contains(http.statusCode) else { return }
            let rel = try JSONDecoder().decode(GitHubLatestRelease.self, from: data)
            let remote = rel.tag_name.trimmingCharacters(in: CharacterSet(charactersIn: "vV "))
            if Self.isNewerVersion(remote, than: currentVersion) {
                let preferredAsset = rel.assets.first(where: { asset in
                    let n = asset.name.lowercased()
                    return (n.contains("native") || n.contains("macos") || n.contains("darwin")) && (n.hasSuffix(".dmg") || n.hasSuffix(".zip"))
                }) ?? rel.assets.first(where: { $0.name.lowercased().hasSuffix(".dmg") })
                availableUpdate = AppleUpdateInfo(
                    version: remote,
                    releaseNotes: rel.body ?? "",
                    downloadURL: preferredAsset.flatMap { URL(string: $0.browser_download_url) },
                    htmlURL: URL(string: rel.html_url) ?? url
                )
            } else if !silent {
                statusMessage = "Vessel v\(currentVersion) is up to date."
            }
        } catch {
            if !silent {
                statusMessage = error.localizedDescription
            }
        }
    }

    func downloadAndOpenUpdate() async {
        guard let info = availableUpdate, !isDownloading else { return }
        #if os(macOS)
        guard let url = info.downloadURL else {
            NSWorkspace.shared.open(info.htmlURL)
            return
        }
        isDownloading = true
        downloadProgress = 0.1
        defer { isDownloading = false }

        do {
            let (tempURL, _) = try await URLSession.shared.download(from: url)
            downloadProgress = 0.9
            let downloadsDir = FileManager.default.urls(for: .downloadsDirectory, in: .userDomainMask).first
                ?? FileManager.default.temporaryDirectory
            let destURL = downloadsDir.appendingPathComponent(url.lastPathComponent)
            try? FileManager.default.removeItem(at: destURL)
            try FileManager.default.moveItem(at: tempURL, to: destURL)
            downloadProgress = 1.0
            NSWorkspace.shared.open(destURL)
            availableUpdate = nil
        } catch {
            statusMessage = error.localizedDescription
            NSWorkspace.shared.open(info.htmlURL)
        }
        #endif
    }

    static func isNewerVersion(_ remote: String, than local: String) -> Bool {
        let rParts = remote.split(separator: ".").map { Int($0) ?? 0 }
        let lParts = local.split(separator: ".").map { Int($0) ?? 0 }
        let maxLen = max(rParts.count, lParts.count)
        for i in 0..<maxLen {
            let r = i < rParts.count ? rParts[i] : 0
            let l = i < lParts.count ? lParts[i] : 0
            if r != l { return r > l }
        }
        return false
    }
}
