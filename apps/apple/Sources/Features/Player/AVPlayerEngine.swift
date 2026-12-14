import AVFoundation
import AVKit
import SwiftUI

#if os(iOS)
struct AVPlayerSurfaceView: UIViewRepresentable {
    let player: AVPlayer
    var aspectMode: String = "fit"
    let onLayerReady: (AVPlayerLayer) -> Void

    private var gravity: AVLayerVideoGravity {
        switch aspectMode {
        case "fill": return .resizeAspectFill
        case "stretch": return .resize
        default: return .resizeAspect
        }
    }

    func makeUIView(context: Context) -> PlayerLayerUIView {
        let view = PlayerLayerUIView()
        view.playerLayer.player = player
        view.playerLayer.videoGravity = gravity
        onLayerReady(view.playerLayer)
        return view
    }

    func updateUIView(_ uiView: PlayerLayerUIView, context: Context) {
        if uiView.playerLayer.player !== player {
            uiView.playerLayer.player = player
        }
        if uiView.playerLayer.videoGravity != gravity {
            uiView.playerLayer.videoGravity = gravity
        }
    }

    final class PlayerLayerUIView: UIView {
        override static var layerClass: AnyClass { AVPlayerLayer.self }
        var playerLayer: AVPlayerLayer { layer as! AVPlayerLayer }
    }
}
#else
struct AVPlayerSurfaceView: NSViewRepresentable {
    let player: AVPlayer
    var aspectMode: String = "fit"
    let onLayerReady: (AVPlayerLayer) -> Void

    private var gravity: AVLayerVideoGravity {
        switch aspectMode {
        case "fill": return .resizeAspectFill
        case "stretch": return .resize
        default: return .resizeAspect
        }
    }

    func makeNSView(context: Context) -> NSView {
        let view = NSView()
        view.wantsLayer = true
        let playerLayer = AVPlayerLayer(player: player)
        playerLayer.videoGravity = gravity
        playerLayer.autoresizingMask = [.layerWidthSizable, .layerHeightSizable]
        view.layer = playerLayer
        onLayerReady(playerLayer)
        return view
    }

    func updateNSView(_ nsView: NSView, context: Context) {
        if let playerLayer = nsView.layer as? AVPlayerLayer {
            if playerLayer.player !== player { playerLayer.player = player }
            if playerLayer.videoGravity != gravity { playerLayer.videoGravity = gravity }
        }
    }
}
#endif

/// Built-in OS native video player surface (`AVPlayerViewController` on iOS/iPadOS, `AVPlayerView` on macOS).
#if os(iOS)
struct NativeSystemPlayerView: UIViewControllerRepresentable {
    let player: AVPlayer

    func makeUIViewController(context: Context) -> AVPlayerViewController {
        let ctrl = AVPlayerViewController()
        ctrl.player = player
        ctrl.showsPlaybackControls = true
        ctrl.allowsPictureInPicturePlayback = true
        ctrl.canStartPictureInPictureAutomaticallyFromInline = true
        return ctrl
    }

    func updateUIViewController(_ uiViewController: AVPlayerViewController, context: Context) {
        if uiViewController.player !== player {
            uiViewController.player = player
        }
    }
}
#else
struct NativeSystemPlayerView: NSViewRepresentable {
    let player: AVPlayer

    func makeNSView(context: Context) -> AVPlayerView {
        let view = AVPlayerView()
        view.player = player
        view.controlsStyle = .floating
        view.showsFullScreenToggleButton = true
        view.allowsPictureInPicturePlayback = true
        view.updatesNowPlayingInfoCenter = true
        return view
    }

    func updateNSView(_ nsView: AVPlayerView, context: Context) {
        if nsView.player !== player {
            nsView.player = player
        }
    }
}
#endif

/// Manages AVPictureInPictureController for native iOS, iPadOS, and macOS Picture-in-Picture.
final class VesselPiPBridge: NSObject, AVPictureInPictureControllerDelegate {
    private var pipController: AVPictureInPictureController?
    var onPiPStateChanged: ((Bool) -> Void)?

    func attach(layer: AVPlayerLayer) {
        guard AVPictureInPictureController.isPictureInPictureSupported() else { return }
        if let existing = pipController, existing.playerLayer === layer {
            return
        }
        let ctrl = AVPictureInPictureController(playerLayer: layer)
        ctrl?.delegate = self
        #if os(iOS)
        ctrl?.canStartPictureInPictureAutomaticallyFromInline = true
        #endif
        pipController = ctrl
    }

    var isSupported: Bool {
        AVPictureInPictureController.isPictureInPictureSupported()
    }

    func togglePiP() {
        guard let pipController else { return }
        if pipController.isPictureInPictureActive {
            pipController.stopPictureInPicture()
        } else {
            pipController.startPictureInPicture()
        }
    }

    func pictureInPictureControllerDidStartPictureInPicture(_ pictureInPictureController: AVPictureInPictureController) {
        onPiPStateChanged?(true)
    }

    func pictureInPictureControllerDidStopPictureInPicture(_ pictureInPictureController: AVPictureInPictureController) {
        onPiPStateChanged?(false)
    }
}
