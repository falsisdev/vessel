import SwiftUI

@main
struct VesselAppleApp: App {
    @StateObject private var store = VesselCoreStore()

    var body: some Scene {
        WindowGroup {
            VesselRootShell()
                .environmentObject(store)
                .preferredColorScheme(.dark)
        }
        #if os(macOS)
        .windowStyle(.titleBar)
        .windowToolbarStyle(.unified)
        #endif
    }
}

enum VesselTab: String, CaseIterable, Identifiable {
    case home = "Ana Sayfa"
    case search = "Ara"
    case library = "Kütüphane"
    case liveTv = "Canlı TV"
    case extensions = "Eklentiler"
    case settings = "Ayarlar"

    var id: String { rawValue }

    var systemImage: String {
        switch self {
        case .home: return "house.fill"
        case .search: return "magnifyingglass"
        case .library: return "books.vertical.fill"
        case .liveTv: return "tv.fill"
        case .extensions: return "puzzlepiece.extension.fill"
        case .settings: return "gearshape.fill"
        }
    }
}

struct VesselRootShell: View {
    @EnvironmentObject private var store: VesselCoreStore
    @State private var selectedTab: VesselTab = .home

    var body: some View {
        #if os(macOS)
        NavigationSplitView {
            List(VesselTab.allCases, selection: $selectedTab) { tab in
                Label(tab.rawValue, systemImage: tab.systemImage)
                    .tag(tab)
            }
            .navigationTitle("Vessel")
        } detail: {
            tabContent(selectedTab)
        }
        #else
        TabView(selection: $selectedTab) {
            ForEach(VesselTab.allCases) { tab in
                NavigationStack {
                    tabContent(tab)
                }
                .tabItem {
                    Label(tab.rawValue, systemImage: tab.systemImage)
                }
                .tag(tab)
            }
        }
        #endif
    }

    @ViewBuilder
    private func tabContent(_ tab: VesselTab) -> some View {
        switch tab {
        case .home:
            VesselPlaceholderScreen(
                title: "Vessel",
                subtitle: "Rust Core (vessel-ffi) + Native SwiftUI & AVPlayer / MPVKit",
                systemImage: "sparkles.tv"
            )
        case .search:
            VesselPlaceholderScreen(
                title: "Ara",
                subtitle: "Built-in Titles Container ve tüm kurulu eklentilerde paralel arama.",
                systemImage: "magnifyingglass"
            )
        case .library:
            VesselPlaceholderScreen(
                title: "Kütüphane",
                subtitle: "İzlemeye Devam Et, izlenenler ve çevrimdışı indirmeler.",
                systemImage: "books.vertical"
            )
        case .liveTv:
            VesselPlaceholderScreen(
                title: "Canlı TV",
                subtitle: "Canlı TV eklentileri, M3U/Xtream ve Canlıya Al / Yenile destekli oynatıcı.",
                systemImage: "tv"
            )
        case .extensions:
            VesselPlaceholderScreen(
                title: "Eklentiler & Kısa Kod Mağazası",
                subtitle: "Titles Container, Subtitles Container ve Kısa Kodlu Eklenti Mağazası.",
                systemImage: "puzzlepiece.extension"
            )
        case .settings:
            VesselPlaceholderScreen(
                title: "Ayarlar",
                subtitle: "Görünüm & Tema, Çift Altyazı, Kestirmeler ve Yedekleme (v\(store.appVersion)).",
                systemImage: "gearshape"
            )
        }
    }
}

struct VesselPlaceholderScreen: View {
    let title: String
    let subtitle: String
    let systemImage: String

    var body: some View {
        VStack(spacing: 14) {
            Image(systemName: systemImage)
                .font(.system(size: 44, weight: .semibold))
                .foregroundStyle(.purple)
            Text(title)
                .font(.title2.bold())
            Text(subtitle)
                .font(.subheadline)
                .foregroundStyle(.secondary)
                .multilineTextAlignment(.center)
                .padding(.horizontal, 28)
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .navigationTitle(title)
    }
}
