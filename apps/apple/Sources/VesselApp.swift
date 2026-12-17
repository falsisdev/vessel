import SwiftUI
#if os(macOS)
import AppKit

final class VesselMacAppDelegate: NSObject, NSApplicationDelegate {
    func applicationDidFinishLaunching(_ notification: Notification) {
        // Essential when running as a SwiftPM executable from Xcode or CLI:
        // promotes process to a foreground GUI app so TextFields accept keyboard focus
        // and native macOS Fullscreen works reliably.
        NSApp.setActivationPolicy(.regular)
        NSApp.activate(ignoringOtherApps: true)
        DispatchQueue.main.async {
            for window in NSApp.windows {
                window.collectionBehavior.insert(.fullScreenPrimary)
                window.makeKeyAndOrderFront(nil)
            }
        }
    }

    func applicationShouldHandleReopen(_ sender: NSApplication, hasVisibleWindows flag: Bool) -> Bool {
        if !flag {
            NSApp.windows.first?.makeKeyAndOrderFront(nil)
        }
        NSApp.activate(ignoringOtherApps: true)
        return true
    }
}
#endif

@main
struct VesselAppleApp: App {
    #if os(macOS)
    @NSApplicationDelegateAdaptor(VesselMacAppDelegate.self) private var macDelegate
    #endif
    @StateObject private var appState = VesselAppState()
    @StateObject private var updater = AppUpdater.shared

    var body: some Scene {
        WindowGroup {
            VesselRootShell(
                themeManager: appState.themeManager,
                i18n: appState.i18n,
                player: appState.playerController
            )
            .environmentObject(appState)
            #if os(macOS)
            .frame(minWidth: 1020, minHeight: 680)
            #endif
            .onAppear {
                #if os(macOS)
                NSApp.setActivationPolicy(.regular)
                NSApp.activate(ignoringOtherApps: true)
                DispatchQueue.main.async {
                    for window in NSApp.windows {
                        window.collectionBehavior.insert(.fullScreenPrimary)
                    }
                }
                #endif
                appState.bootstrap()
                #if os(macOS)
                Task {
                    try? await Task.sleep(nanoseconds: 2_500_000_000)
                    await updater.checkForUpdates(silent: true)
                }
                #endif
            }
            #if os(macOS)
            .alert(item: $updater.availableUpdate) { info in
                Alert(
                    title: Text("Vessel v\(info.version)"),
                    message: Text(info.assetName.map { "Vessel v\(info.version) (\($0)) is ready to install." } ?? "A new version of Vessel Native is available."),
                    primaryButton: .default(Text("Download & Install")) {
                        Task { await updater.downloadAndOpenUpdate() }
                    },
                    secondaryButton: .cancel()
                )
            }
            #endif
            .onOpenURL { url in
                appState.handleIncomingURL(url)
            }
        }
        #if os(macOS)
        .windowStyle(.hiddenTitleBar)
        .defaultSize(width: 1340, height: 860)
        .commands {
            CommandGroup(after: .appInfo) {
                Button("Check for Updates…") {
                    Task { await updater.checkForUpdates(silent: false) }
                }
            }
            CommandGroup(after: .windowSize) {
                Button("Toggle Full Screen") {
                    NSApp.keyWindow?.toggleFullScreen(nil)
                }
                .keyboardShortcut("f", modifiers: [.command, .control])
            }
            CommandMenu("Playback") {
                Button("Play / Pause") {
                    appState.playerController.togglePlayPause()
                }
                .keyboardShortcut(.space, modifiers: [])

                Button("Seek Backward 10s") {
                    appState.playerController.seek(by: -10)
                }
                .keyboardShortcut(.leftArrow, modifiers: [])

                Button("Seek Forward 10s") {
                    appState.playerController.seek(by: 10)
                }
                .keyboardShortcut(.rightArrow, modifiers: [])

                Button("Mute / Unmute") {
                    appState.playerController.toggleMute()
                }
                .keyboardShortcut("m", modifiers: [])

                Divider()

                Button("Toggle Mini Player") {
                    if appState.playerController.presentationMode == .fullscreen {
                        appState.playerController.minimizeToMiniPlayer()
                    } else if appState.playerController.hasActiveSession {
                        appState.playerController.expandToFullscreen()
                    }
                }
                .keyboardShortcut("p", modifiers: [.command, .shift])
            }
        }
        #endif
    }
}
