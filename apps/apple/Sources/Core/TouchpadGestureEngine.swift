import Foundation
import SwiftUI
#if os(macOS)
import AppKit
#endif

/// Global + Player-aware macOS Multitouch Trackpad gesture engine.
/// Uses a real `NSView` indirect-touch responder (`VesselTouchpadBridgeView`) for genuine
/// 3-finger & 4-finger `NSTouch` tap/swipe detection, plus `NSEvent` local monitoring for
/// 2-finger scrollWheel, pinch (`magnify`), smart-magnify, and system `swipe` events.
@MainActor
final class TouchpadGestureEngine: ObservableObject {
    @Published var lastFeedback: String? = nil

    #if os(macOS)
    private var monitor: Any? = nil
    private var touchStartPositions: [ObjectIdentifier: NSPoint] = [:]
    private var maxTouchCount: Int = 0
    private var touchStartTime: TimeInterval = 0
    private var gestureTriggeredThisSequence: Bool = false
    private var pinchAccum: CGFloat = 0
    private weak var boundAppState: VesselAppState?
    private var onNavigateBack: (() -> Void)?
    private var onSwitchTabDelta: ((Int) -> Void)?
    #endif
    private var feedbackTask: Task<Void, Never>? = nil

    func start(
        appState: VesselAppState,
        onNavigateBack: @escaping () -> Void,
        onSwitchTabDelta: @escaping (Int) -> Void
    ) {
        #if os(macOS)
        stop()
        self.boundAppState = appState
        self.onNavigateBack = onNavigateBack
        self.onSwitchTabDelta = onSwitchTabDelta

        let mask: NSEvent.EventTypeMask = [.scrollWheel, .magnify, .smartMagnify, .swipe]
        monitor = NSEvent.addLocalMonitorForEvents(matching: mask) { [weak self] event in
            guard let self else { return event }
            return self.handleMonitorEvent(event)
        }
        #else
        _ = appState
        _ = onNavigateBack
        _ = onSwitchTabDelta
        #endif
    }

    func stop() {
        #if os(macOS)
        if let monitor {
            NSEvent.removeMonitor(monitor)
            self.monitor = nil
        }
        #endif
        feedbackTask?.cancel()
    }

    func showFeedback(_ text: String) {
        withAnimation(.spring(response: 0.22, dampingFraction: 0.84)) {
            lastFeedback = text
        }
        feedbackTask?.cancel()
        feedbackTask = Task {
            try? await Task.sleep(nanoseconds: 950_000_000)
            guard !Task.isCancelled else { return }
            await MainActor.run {
                withAnimation(.easeOut(duration: 0.2)) {
                    lastFeedback = nil
                }
            }
        }
    }

    #if os(macOS)
    // Called directly from `VesselTouchpadNSView` indirect multitouch callbacks
    func handleTouchesBegan(_ event: NSEvent, in view: NSView) {
        let touches = event.touches(matching: .touching, in: view)
        if touchStartPositions.isEmpty {
            touchStartTime = event.timestamp
            maxTouchCount = 0
            gestureTriggeredThisSequence = false
        }
        if touches.count > maxTouchCount {
            maxTouchCount = touches.count
        }
        for t in touches {
            let key = ObjectIdentifier(t.identity as AnyObject)
            if touchStartPositions[key] == nil {
                touchStartPositions[key] = t.normalizedPosition
            }
        }
    }

    func handleTouchesMoved(_ event: NSEvent, in view: NSView) {
        guard let appState = boundAppState, !gestureTriggeredThisSequence else { return }
        let touches = event.touches(matching: .touching, in: view)
        if touches.count > maxTouchCount {
            maxTouchCount = touches.count
            for t in touches {
                let key = ObjectIdentifier(t.identity as AnyObject)
                if touchStartPositions[key] == nil {
                    touchStartPositions[key] = t.normalizedPosition
                }
            }
        }
        guard maxTouchCount == 3 || maxTouchCount == 4, touches.count >= 3 else { return }

        var sumDx: CGFloat = 0
        var sumDy: CGFloat = 0
        var counted: CGFloat = 0
        for t in touches {
            let key = ObjectIdentifier(t.identity as AnyObject)
            if let start = touchStartPositions[key] {
                sumDx += (t.normalizedPosition.x - start.x)
                sumDy += (t.normalizedPosition.y - start.y)
                counted += 1
            }
        }
        guard counted >= 3 else { return }

        let avgDx = sumDx / counted
        let avgDy = sumDy / counted
        let threshold: CGFloat = 0.12
        let prefs = appState.uiPreferences.touchpad
        let player = appState.playerController
        let inPlayer = player.hasActiveSession && player.presentationMode == .fullscreen && player.uiStyle != "system"

        if maxTouchCount == 3 {
            if abs(avgDx) > threshold && abs(avgDx) > abs(avgDy) {
                gestureTriggeredThisSequence = true
                let action = avgDx < 0 ? prefs.threeFingerSwipeLeft : prefs.threeFingerSwipeRight
                executeAction(action, appState: appState)
            } else if abs(avgDy) > threshold && abs(avgDy) >= abs(avgDx) {
                gestureTriggeredThisSequence = true
                let action = avgDy > 0 ? prefs.threeFingerSwipeUp : prefs.threeFingerSwipeDown
                executeAction(action, appState: appState)
            }
        } else if maxTouchCount == 4 && abs(avgDx) > threshold && abs(avgDx) > abs(avgDy) {
            gestureTriggeredThisSequence = true
            if prefs.fourFingerSwipeHorizontal == "switch_tab" {
                onSwitchTabDelta?(avgDx < 0 ? 1 : -1)
            } else if prefs.fourFingerSwipeHorizontal == "next_prev_episode" && inPlayer {
                executeAction(avgDx < 0 ? "next_episode" : "prev_episode", appState: appState)
            }
        }
    }

    func handleTouchesEnded(_ event: NSEvent, in view: NSView) {
        let remaining = event.touches(matching: .touching, in: view)
        if remaining.isEmpty {
            let elapsed = event.timestamp - touchStartTime
            if let appState = boundAppState, !gestureTriggeredThisSequence && elapsed < 0.30 {
                let prefs = appState.uiPreferences.touchpad
                if maxTouchCount == 3 && prefs.threeFingerTap != "none" {
                    executeAction(prefs.threeFingerTap, appState: appState)
                } else if maxTouchCount == 4 && prefs.fourFingerTap != "none" {
                    executeAction(prefs.fourFingerTap, appState: appState)
                }
            }
            touchStartPositions.removeAll()
            maxTouchCount = 0
            gestureTriggeredThisSequence = false
        }
    }

    private func handleMonitorEvent(_ event: NSEvent) -> NSEvent? {
        guard let appState = boundAppState else { return event }
        let prefs = appState.uiPreferences.touchpad
        let player = appState.playerController
        let inPlayer = player.hasActiveSession && player.presentationMode == .fullscreen && player.uiStyle != "system"

        // 1. Pinch / Magnify gesture
        if event.type == .magnify {
            guard prefs.pinchGesture != "none" else { return event }
            pinchAccum += event.magnification
            if abs(pinchAccum) > 0.20 {
                let isExpand = pinchAccum > 0
                pinchAccum = 0
                if prefs.pinchGesture == "aspect_ratio" && inPlayer {
                    player.cycleAspectMode()
                    showFeedback(player.aspectMode.uppercased())
                    return nil
                } else if prefs.pinchGesture == "fullscreen" {
                    if isExpand || inPlayer {
                        NSApp.keyWindow?.toggleFullScreen(nil)
                        showFeedback("Fullscreen")
                        return nil
                    }
                }
            }
            return event
        }

        // 2. Smart Magnify (2-finger double tap on trackpad)
        if event.type == .smartMagnify && inPlayer {
            player.cycleAspectMode()
            showFeedback(player.aspectMode.uppercased())
            return nil
        }

        // 3. System Swipe (3-finger horizontal/vertical swipe when macOS delivers NSEvent.swipe)
        if event.type == .swipe {
            if event.deltaX > 0 {
                executeAction(prefs.threeFingerSwipeLeft, appState: appState)
                return nil
            } else if event.deltaX < 0 {
                executeAction(prefs.threeFingerSwipeRight, appState: appState)
                return nil
            } else if event.deltaY > 0 {
                executeAction(prefs.threeFingerSwipeUp, appState: appState)
                return nil
            } else if event.deltaY < 0 {
                executeAction(prefs.threeFingerSwipeDown, appState: appState)
                return nil
            }
        }

        // 4. 2-Finger Scroll inside Fullscreen Custom Player
        if event.type == .scrollWheel && inPlayer {
            let natural = prefs.naturalScroll || appState.uiPreferences.naturalTouchpadScroll
            let sign: Double = natural ? 1.0 : -1.0
            let sens = max(0.4, min(2.5, prefs.scrollSensitivity))
            let dx = Double(event.scrollingDeltaX)
            let dy = Double(event.scrollingDeltaY)

            if abs(dx) > abs(dy) && abs(dx) > 1.2 {
                switch prefs.twoFingerHorizontal {
                case "seek" where !player.isLive:
                    player.seek(by: dx * sign * 0.18 * sens)
                    showFeedback(formatTime(player.currentTime))
                    return nil
                case "volume":
                    player.setVolume(player.volume + Float(dx * sign * 0.008 * sens))
                    showFeedback("🔊 \(Int(player.volume * 100))%")
                    return nil
                default:
                    break
                }
            } else if abs(dy) > 1.2 {
                switch prefs.twoFingerVertical {
                case "volume":
                    player.setVolume(player.volume + Float(dy * sign * 0.008 * sens))
                    showFeedback("🔊 \(Int(player.volume * 100))%")
                    return nil
                case "seek" where !player.isLive:
                    player.seek(by: dy * sign * 0.18 * sens)
                    showFeedback(formatTime(player.currentTime))
                    return nil
                default:
                    break
                }
            }
        }

        return event
    }

    private func executeAction(_ action: String, appState: VesselAppState) {
        let player = appState.playerController
        switch action {
        case "play_pause":
            if player.hasActiveSession {
                player.togglePlayPause()
                showFeedback(player.isPlaying ? "▶︎" : "❚❚")
            }
        case "mute":
            if player.hasActiveSession {
                player.toggleMute()
                showFeedback(player.isMuted ? "🔇" : "🔊")
            }
        case "toggle_fullscreen", "fullscreen":
            NSApp.keyWindow?.toggleFullScreen(nil)
            showFeedback("Fullscreen")
        case "exit_fullscreen":
            if let win = NSApp.keyWindow, win.styleMask.contains(.fullScreen) {
                win.toggleFullScreen(nil)
            }
        case "mini_player":
            if player.hasActiveSession {
                if player.presentationMode == .fullscreen {
                    player.minimizeToMiniPlayer()
                    showFeedback("Mini Player")
                } else {
                    player.expandToFullscreen()
                }
            }
        case "aspect_ratio":
            if player.hasActiveSession {
                player.cycleAspectMode()
                showFeedback(player.aspectMode.uppercased())
            }
        case "seek_back":
            if player.hasActiveSession && !player.isLive {
                player.seek(by: -10)
                showFeedback("-10s")
            }
        case "seek_forward":
            if player.hasActiveSession && !player.isLive {
                player.seek(by: 10)
                showFeedback("+10s")
            }
        case "next_episode":
            if let idx = player.currentEpisodeIndex, idx + 1 < player.allEpisodes.count {
                Task { await player.playEpisode(at: idx + 1) }
                showFeedback("Next Episode")
            }
        case "prev_episode":
            if let idx = player.currentEpisodeIndex, idx > 0 {
                Task { await player.playEpisode(at: idx - 1) }
                showFeedback("Prev Episode")
            }
        case "volume_up":
            player.setVolume(player.volume + 0.1)
            showFeedback("🔊 \(Int(player.volume * 100))%")
        case "volume_down":
            player.setVolume(player.volume - 0.1)
            showFeedback("🔊 \(Int(player.volume * 100))%")
        case "back":
            onNavigateBack?()
        case "search":
            appState.requestedDestination = "search"
        case "switch_tab":
            onSwitchTabDelta?(1)
        default:
            break
        }
    }

    private func formatTime(_ seconds: TimeInterval) -> String {
        guard seconds.isFinite && seconds >= 0 else { return "0:00" }
        let total = Int(seconds)
        let h = total / 3600
        let m = (total % 3600) / 60
        let s = total % 60
        return h > 0 ? String(format: "%d:%02d:%02d", h, m, s) : String(format: "%d:%02d", m, s)
    }
    #endif
}

#if os(macOS)
/// Invisible background NSView that receives genuine macOS Trackpad indirect multitouch events
/// (`touchesBegan/Moved/Ended`) without intercepting any mouse clicks (`hitTest` returns `nil`).
struct VesselTouchpadBridgeView: NSViewRepresentable {
    let engine: TouchpadGestureEngine

    func makeNSView(context: Context) -> TouchpadResponderNSView {
        let v = TouchpadResponderNSView()
        v.engine = engine
        v.allowedTouchTypes = [.indirect]
        v.wantsRestingTouches = false
        return v
    }

    func updateNSView(_ nsView: TouchpadResponderNSView, context: Context) {
        nsView.engine = engine
    }

    final class TouchpadResponderNSView: NSView {
        weak var engine: TouchpadGestureEngine?

        override func hitTest(_ point: NSPoint) -> NSView? {
            return nil
        }

        override func touchesBegan(with event: NSEvent) {
            Task { @MainActor [weak self] in
                guard let self else { return }
                self.engine?.handleTouchesBegan(event, in: self)
            }
            super.touchesBegan(with: event)
        }

        override func touchesMoved(with event: NSEvent) {
            Task { @MainActor [weak self] in
                guard let self else { return }
                self.engine?.handleTouchesMoved(event, in: self)
            }
            super.touchesMoved(with: event)
        }

        override func touchesEnded(with event: NSEvent) {
            Task { @MainActor [weak self] in
                guard let self else { return }
                self.engine?.handleTouchesEnded(event, in: self)
            }
            super.touchesEnded(with: event)
        }

        override func touchesCancelled(with event: NSEvent) {
            Task { @MainActor [weak self] in
                guard let self else { return }
                self.engine?.handleTouchesEnded(event, in: self)
            }
            super.touchesCancelled(with: event)
        }
    }
}
#endif
