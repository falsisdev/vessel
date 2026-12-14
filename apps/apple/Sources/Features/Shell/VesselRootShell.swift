import SwiftUI

enum VesselSidebarDestination: String, CaseIterable, Identifiable {
    case home
    case liveTv
    case search
    case library
    case downloads
    case extensions
    case settings

    var id: String { rawValue }

    @MainActor
    func title(i18n: VesselI18n) -> String {
        switch self {
        case .home: return i18n.t("nav.home", fallback: "Home")
        case .liveTv: return i18n.t("nav.live_tv", fallback: "Live TV")
        case .search: return i18n.t("nav.search", fallback: "Search")
        case .library: return i18n.t("nav.library", fallback: "Library")
        case .downloads: return i18n.t("nav.downloads", fallback: "Downloads")
        case .extensions: return i18n.t("nav.extensions", fallback: "Extensions")
        case .settings: return i18n.t("nav.settings", fallback: "Settings")
        }
    }

    var systemImage: String {
        switch self {
        case .home: return "house.fill"
        case .liveTv: return "tv.fill"
        case .search: return "magnifyingglass"
        case .library: return "books.vertical.fill"
        case .downloads: return "arrow.down.circle.fill"
        case .extensions: return "puzzlepiece.extension.fill"
        case .settings: return "gearshape.fill"
        }
    }
}

/// iPhone compact 5-tab layout (matching Android; Extensions & Downloads inside Settings).
enum VesselCompactTab: String, CaseIterable, Identifiable {
    case home
    case liveTv
    case search
    case library
    case settings

    var id: String { rawValue }

    var destination: VesselSidebarDestination {
        switch self {
        case .home: return .home
        case .liveTv: return .liveTv
        case .search: return .search
        case .library: return .library
        case .settings: return .settings
        }
    }
}

struct VesselRootShell: View {
    @EnvironmentObject private var appState: VesselAppState
    @ObservedObject var themeManager: VesselThemeManager
    @ObservedObject var i18n: VesselI18n
    @ObservedObject var player: PlayerController

    #if os(iOS)
    @Environment(\.horizontalSizeClass) private var horizontalSizeClass
    #endif

    @Namespace private var navNamespace
    @State private var selectedDest: VesselSidebarDestination = .home
    @State private var navPath = NavigationPath()
    @State private var hoveredDest: VesselSidebarDestination?
    @State private var showSplash: Bool = true
    @State private var sidebarCollapsed: Bool = false
    @StateObject private var touchpadEngine = TouchpadGestureEngine()

    private var palette: VesselPalette { themeManager.palette }

    private var useCompactTabs: Bool {
        #if os(macOS)
        return false
        #else
        return horizontalSizeClass == .compact
        #endif
    }

    var body: some View {
        ZStack {
            #if os(macOS)
            VesselTouchpadBridgeView(engine: touchpadEngine)
                .ignoresSafeArea()
            #endif

            // Ambient themed canvas background
            ZStack {
                palette.bgBase
                RadialGradient(
                    colors: [palette.accent.opacity(palette.spec.isDark ? 0.09 : 0.06), .clear],
                    center: .topLeading,
                    startRadius: 20,
                    endRadius: 680
                )
            }
            .ignoresSafeArea()

            // Main Adaptive Shell (stays hidden until splash finishes for a clean reveal)
            Group {
                if useCompactTabs {
                    compactPhoneShell
                } else {
                    desktopAndIpadShell
                }
            }
            .opacity(showSplash ? 0 : 1)
            .scaleEffect(showSplash ? 0.985 : 1.0)
            .animation(.easeOut(duration: 0.42), value: showSplash)

            // Persistent in-app Mini Player / Audio-Only bar
            if player.hasActiveSession && player.presentationMode != .fullscreen {
                VStack {
                    Spacer()
                    FloatingMiniPlayerBar(player: player, palette: palette)
                        .frame(maxWidth: 520)
                        .padding(.horizontal, 16)
                        .padding(.bottom, useCompactTabs ? 82 : 18)
                }
                .transition(.move(edge: .bottom).combined(with: .opacity))
                .zIndex(40)
            }

            // Fullscreen persistent player overlay
            if player.hasActiveSession && player.presentationMode == .fullscreen {
                PlayerView(player: player, appState: appState, palette: palette, i18n: i18n)
                    .ignoresSafeArea()
                    .transition(.opacity)
                    .zIndex(50)
            }

            // Toast Notification
            if let toast = appState.toastMessage {
                VStack {
                    Spacer()
                    HStack(spacing: 8) {
                        Image(systemName: "sparkles")
                            .foregroundStyle(palette.accent)
                        Text(toast)
                            .font(.subheadline.weight(.medium))
                            .foregroundStyle(palette.textPrimary)
                    }
                    .padding(.horizontal, 16)
                    .padding(.vertical, 10)
                    .vesselGlass(palette: palette, cornerRadius: 999, elevation: 1.2)
                    .padding(.bottom, useCompactTabs ? 96 : 26)
                }
                .transition(.move(edge: .bottom).combined(with: .opacity))
                .zIndex(70)
            }

            // Global Touchpad Gesture Feedback Pill
            if let fb = touchpadEngine.lastFeedback {
                Text(fb)
                    .font(.subheadline.bold().monospacedDigit())
                    .foregroundStyle(.white)
                    .padding(.horizontal, 16)
                    .padding(.vertical, 9)
                    .background(.ultraThinMaterial, in: Capsule())
                    .overlay(Capsule().strokeBorder(.white.opacity(0.22), lineWidth: 1))
                    .transition(.scale(scale: 0.92).combined(with: .opacity))
                    .zIndex(80)
            }

            // Signature Vessel Splash Animation
            if showSplash {
                VesselSplashView(palette: palette) {
                    withAnimation(.easeOut(duration: 0.35)) {
                        showSplash = false
                    }
                }
                .zIndex(100)
            }
        }
        .preferredColorScheme(palette.colorScheme)
        .tint(palette.accent)
        .environment(\.layoutDirection, i18n.isRTL ? .rightToLeft : .leftToRight)
        .onAppear {
            touchpadEngine.start(
                appState: appState,
                onNavigateBack: {
                    if !navPath.isEmpty {
                        navPath.removeLast()
                    }
                },
                onSwitchTabDelta: { delta in
                    let tabs = visibleSidebarDestinations
                    guard let idx = tabs.firstIndex(of: selectedDest), !tabs.isEmpty else { return }
                    let next = (idx + delta + tabs.count) % tabs.count
                    withAnimation(.spring(response: 0.32, dampingFraction: 0.85)) {
                        navPath = NavigationPath()
                        selectedDest = tabs[next]
                    }
                }
            )
        }
        .onDisappear {
            touchpadEngine.stop()
        }
        .sheet(item: $appState.pendingDomainPrompt) { req in
            PluginDomainPromptSheet(
                request: req,
                palette: palette,
                onAllow: { Task { await appState.grantPendingDomain() } },
                onDeny: { appState.pendingDomainPrompt = nil }
            )
            .presentationDetents([.medium])
        }
        .animation(.spring(response: 0.32, dampingFraction: 0.82), value: selectedDest)
        .animation(.spring(response: 0.3, dampingFraction: 0.82), value: sidebarCollapsed)
        .animation(.easeInOut(duration: 0.22), value: player.presentationMode)
        .animation(.easeInOut(duration: 0.2), value: appState.toastMessage)
        .onChange(of: appState.requestedDestination) { _, destRaw in
            guard let destRaw, let dest = VesselSidebarDestination(rawValue: destRaw) else { return }
            withAnimation(.spring(response: 0.34, dampingFraction: 0.85)) {
                navPath = NavigationPath()
                selectedDest = dest
            }
            appState.requestedDestination = nil
        }
    }

    // MARK: - macOS & iPadOS Floating Liquid Glass Sidebar Shell

    private var visibleSidebarDestinations: [VesselSidebarDestination] {
        let hidden = Set(appState.uiPreferences.hiddenNavModules)
        return VesselSidebarDestination.allCases.filter { dest in
            if dest == .home || dest == .search || dest == .settings { return true }
            return !hidden.contains(dest.rawValue)
        }
    }

    private var desktopAndIpadShell: some View {
        let isRight = appState.uiPreferences.navPosition == "right"
        return HStack(spacing: 0) {
            if !isRight {
                floatingSidebar
                    .padding(.leading, 12)
                    .padding(.vertical, 12)
                    #if os(macOS)
                    .padding(.top, 26)
                    #endif
            }

            NavigationStack(path: $navPath) {
                destinationView(selectedDest, isCompactPhone: false)
                    .frame(maxWidth: .infinity, maxHeight: .infinity)
                    #if os(macOS)
                    .toolbar(.hidden, for: .windowToolbar)
                    #endif
            }
            .id(selectedDest)
            .transition(.asymmetric(
                insertion: .opacity.combined(with: .offset(y: 10)),
                removal: .opacity
            ))
            .frame(maxWidth: .infinity, maxHeight: .infinity)

            if isRight {
                floatingSidebar
                    .padding(.trailing, 12)
                    .padding(.vertical, 12)
                    #if os(macOS)
                    .padding(.top, 26)
                    #endif
            }
        }
        .onChange(of: appState.uiPreferences.sidebarCompact) { _, val in
            sidebarCollapsed = val
        }
    }

    private var floatingSidebar: some View {
        VStack(alignment: .leading, spacing: 8) {
            // Brand Header (clean vertical stack when collapsed so logo & toggle never collide)
            if sidebarCollapsed {
                VStack(spacing: 10) {
                    VesselLogoMark(palette: palette, size: 26)
                    Button {
                        sidebarCollapsed.toggle()
                    } label: {
                        Image(systemName: "sidebar.right")
                            .font(.caption.weight(.semibold))
                            .foregroundStyle(palette.textMuted)
                            .frame(width: 28, height: 28)
                            .background(palette.bgElevated.opacity(0.6), in: RoundedRectangle(cornerRadius: 8, style: .continuous))
                    }
                    .buttonStyle(.plain)
                }
                .frame(maxWidth: .infinity)
                .padding(.top, 12)
                .padding(.bottom, 6)
            } else {
                HStack(spacing: 10) {
                    VesselLogoMark(palette: palette, size: 26)
                    VStack(alignment: .leading, spacing: 1) {
                        Text("Vessel")
                            .font(.system(size: 15, weight: .bold))
                            .foregroundStyle(palette.textPrimary)
                        Text("v\(appState.engineInfo.version)")
                            .font(.system(size: 10, weight: .medium, design: .monospaced))
                            .foregroundStyle(palette.textMuted)
                    }
                    Spacer()
                    Button {
                        sidebarCollapsed.toggle()
                    } label: {
                        Image(systemName: "sidebar.left")
                            .font(.caption.weight(.semibold))
                            .foregroundStyle(palette.textMuted)
                            .frame(width: 26, height: 26)
                            .background(palette.bgElevated.opacity(0.6), in: RoundedRectangle(cornerRadius: 7, style: .continuous))
                    }
                    .buttonStyle(.plain)
                }
                .padding(.horizontal, 12)
                .padding(.top, 12)
                .padding(.bottom, 10)
            }

            Divider().overlay(palette.border.opacity(0.4)).padding(.horizontal, 10)

            // Primary navigation items
            ScrollView(.vertical, showsIndicators: false) {
                VStack(spacing: 4) {
                    ForEach(visibleSidebarDestinations) { dest in
                        sidebarItem(dest)
                    }
                }
                .padding(.horizontal, 8)
                .padding(.vertical, 6)
            }

            Spacer()

            // Footer: Core Status + Active Theme Pill
            if !sidebarCollapsed {
                VStack(alignment: .leading, spacing: 6) {
                    HStack(spacing: 6) {
                        Circle()
                            .fill(appState.bridge.isNativeCoreLinked ? palette.success : palette.warning)
                            .frame(width: 7, height: 7)
                        Text(appState.bridge.isNativeCoreLinked ? "Rust Core Active" : "Preview Mode")
                            .font(.caption2.weight(.semibold))
                            .foregroundStyle(palette.textMuted)
                        Spacer()
                        Text("\(appState.plugins.count)")
                            .font(.caption2.bold().monospacedDigit())
                            .foregroundStyle(palette.accent)
                    }

                    HStack(spacing: 6) {
                        Circle().fill(palette.accent).frame(width: 8, height: 8)
                        Text(themeManager.activeTheme.name)
                            .font(.caption2.weight(.medium))
                            .foregroundStyle(palette.textPrimary)
                            .lineLimit(1)
                        Spacer()
                    }
                }
                .padding(10)
                .background(palette.bgElevated.opacity(0.55), in: RoundedRectangle(cornerRadius: 12, style: .continuous))
                .overlay(RoundedRectangle(cornerRadius: 12, style: .continuous).strokeBorder(palette.border.opacity(0.45), lineWidth: 0.8))
                .padding(10)
            }
        }
        .frame(width: sidebarCollapsed ? 68 : 226)
        .frame(maxHeight: .infinity)
        .vesselGlass(palette: palette, cornerRadius: 20, elevation: 1.0)
    }

    private func sidebarItem(_ dest: VesselSidebarDestination) -> some View {
        let isSelected = selectedDest == dest
        let isHovered = hoveredDest == dest

        return Button {
            navPath = NavigationPath()
            selectedDest = dest
        } label: {
            HStack(spacing: 11) {
                Image(systemName: dest.systemImage)
                    .font(.system(size: 14, weight: isSelected ? .bold : .medium))
                    .foregroundStyle(isSelected ? Color.black : (isHovered ? palette.textPrimary : palette.textMuted))
                    .frame(width: 22)

                if !sidebarCollapsed {
                    Text(dest.title(i18n: i18n))
                        .font(.system(size: 13.5, weight: isSelected ? .bold : .medium))
                        .foregroundStyle(isSelected ? Color.black : (isHovered ? palette.textPrimary : palette.textMuted))
                        .lineLimit(1)
                    Spacer()
                }
            }
            .padding(.horizontal, sidebarCollapsed ? 10 : 12)
            .padding(.vertical, 10)
            .frame(maxWidth: .infinity, alignment: sidebarCollapsed ? .center : .leading)
            .background {
                if isSelected {
                    RoundedRectangle(cornerRadius: 12, style: .continuous)
                        .fill(
                            LinearGradient(
                                colors: [palette.accent, palette.accentSecondary.opacity(0.92)],
                                startPoint: .topLeading,
                                endPoint: .bottomTrailing
                            )
                        )
                        .matchedGeometryEffect(id: "sidebarActivePill", in: navNamespace)
                        .shadow(color: palette.accent.opacity(0.35), radius: 8, y: 3)
                } else if isHovered {
                    RoundedRectangle(cornerRadius: 12, style: .continuous)
                        .fill(palette.bgElevated.opacity(0.75))
                }
            }
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        .onHover { hovering in
            hoveredDest = hovering ? dest : (hoveredDest == dest ? nil : hoveredDest)
        }
    }

    // MARK: - iPhone Floating Liquid Glass 5-Tab Shell

    private var compactPhoneShell: some View {
        ZStack(alignment: .bottom) {
            NavigationStack {
                destinationView(selectedDest, isCompactPhone: true)
                    .frame(maxWidth: .infinity, maxHeight: .infinity)
            }
            .padding(.bottom, 68)

            HStack(spacing: 4) {
                ForEach(VesselCompactTab.allCases) { tab in
                    let isSelected = selectedDest == tab.destination
                    Button {
                        selectedDest = tab.destination
                    } label: {
                        VStack(spacing: 3) {
                            Image(systemName: tab.destination.systemImage)
                                .font(.system(size: 16, weight: isSelected ? .bold : .medium))
                            Text(tab.destination.title(i18n: i18n))
                                .font(.system(size: 10, weight: isSelected ? .bold : .medium))
                                .lineLimit(1)
                        }
                        .foregroundStyle(isSelected ? Color.black : palette.textMuted)
                        .frame(maxWidth: .infinity)
                        .padding(.vertical, 8)
                        .background {
                            if isSelected {
                                Capsule()
                                    .fill(palette.accent)
                                    .matchedGeometryEffect(id: "phoneActiveTab", in: navNamespace)
                            }
                        }
                    }
                    .buttonStyle(.plain)
                }
            }
            .padding(6)
            .vesselGlass(palette: palette, cornerRadius: 999, elevation: 1.3)
            .padding(.horizontal, 14)
            .padding(.bottom, 8)
        }
    }

    @ViewBuilder
    private func destinationView(_ dest: VesselSidebarDestination, isCompactPhone: Bool) -> some View {
        switch dest {
        case .home:
            HomeView(palette: palette, i18n: i18n)
        case .liveTv:
            LiveTvView(palette: palette, i18n: i18n)
        case .search:
            SearchView(palette: palette, i18n: i18n)
        case .library:
            LibraryView(palette: palette, i18n: i18n)
        case .downloads:
            DownloadsView(palette: palette, i18n: i18n)
        case .extensions:
            ExtensionsView(palette: palette, i18n: i18n)
        case .settings:
            SettingsView(palette: palette, i18n: i18n, showEmbeddedExtensionsAndDownloads: isCompactPhone)
        }
    }
}
