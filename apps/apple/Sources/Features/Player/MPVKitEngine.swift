import SwiftUI

#if canImport(Libmpv)
import Libmpv
#endif

/// Hybrid MPVKit (`libmpv` + `libass`) surface for MKV, HEVC/AC3/DTS, and styled `.ass`/`.ssa` anime subtitles.
/// Compiles cleanly both when `MPVKit` SwiftPM package is linked and in lightweight standalone builds.
struct MPVKitSurfaceView: View {
    let url: URL?
    let isPlaying: Bool
    let subtitleUrl: URL?

    static var isAvailable: Bool {
        #if canImport(Libmpv)
        return true
        #else
        return false
        #endif
    }

    var body: some View {
        #if canImport(Libmpv)
        MPVNativeRenderView(url: url, isPlaying: isPlaying, subtitleUrl: subtitleUrl)
        #else
        ZStack {
            Color.black
            VStack(spacing: 8) {
                Image(systemName: "film.stack")
                    .font(.largeTitle)
                    .foregroundStyle(.purple)
                Text("MPVKit Engine Active")
                    .font(.headline)
                    .foregroundStyle(.white)
                Text("Link MPVKit SwiftPM package via XcodeGen for libmpv + libass rendering.")
                    .font(.caption)
                    .foregroundStyle(.secondary)
                    .multilineTextAlignment(.center)
                    .padding(.horizontal, 24)
            }
        }
        #endif
    }
}

#if canImport(Libmpv)
#if os(iOS)
private struct MPVNativeRenderView: UIViewRepresentable {
    let url: URL?
    let isPlaying: Bool
    let subtitleUrl: URL?

    func makeUIView(context: Context) -> UIView {
        let view = UIView()
        view.backgroundColor = .black
        context.coordinator.setup(in: view)
        if let url { context.coordinator.load(url: url) }
        return view
    }

    func updateUIView(_ uiView: UIView, context: Context) {
        context.coordinator.setPaused(!isPlaying)
        if let url, context.coordinator.lastLoadedUrl != url {
            context.coordinator.load(url: url)
        }
        if let sub = subtitleUrl, context.coordinator.lastSubtitleUrl != sub {
            context.coordinator.addSubtitle(url: sub)
        }
    }

    func makeCoordinator() -> MPVCoordinator { MPVCoordinator() }
}
#else
private struct MPVNativeRenderView: NSViewRepresentable {
    let url: URL?
    let isPlaying: Bool
    let subtitleUrl: URL?

    func makeNSView(context: Context) -> NSView {
        let view = NSView()
        view.wantsLayer = true
        context.coordinator.setup(in: view)
        if let url { context.coordinator.load(url: url) }
        return view
    }

    func updateNSView(_ nsView: NSView, context: Context) {
        context.coordinator.setPaused(!isPlaying)
        if let url, context.coordinator.lastLoadedUrl != url {
            context.coordinator.load(url: url)
        }
        if let sub = subtitleUrl, context.coordinator.lastSubtitleUrl != sub {
            context.coordinator.addSubtitle(url: sub)
        }
    }

    func makeCoordinator() -> MPVCoordinator { MPVCoordinator() }
}
#endif

private final class MPVCoordinator {
    private var mpv: OpaquePointer?
    var lastLoadedUrl: URL?
    var lastSubtitleUrl: URL?

    func setup(in view: AnyObject) {
        guard mpv == nil, let handle = mpv_create() else { return }
        var wid = Int64(Int(bitPattern: Unmanaged.passUnretained(view).toOpaque()))
        mpv_set_option(handle, "wid", MPV_FORMAT_INT64, &wid)
        mpv_set_option_string(handle, "vo", "gpu-next")
        mpv_set_option_string(handle, "hwdec", "videotoolbox")
        mpv_set_option_string(handle, "sub-ass", "yes")
        mpv_initialize(handle)
        self.mpv = handle
    }

    func load(url: URL) {
        guard let mpv else { return }
        lastLoadedUrl = url
        let cmd: [String?] = ["loadfile", url.absoluteString, nil]
        var cArgs = cmd.map { $0.flatMap { strdup($0) } }
        defer { cArgs.forEach { if let p = $0 { free(p) } } }
        cArgs.withUnsafeMutableBufferPointer { buf in
            mpv_command(mpv, buf.baseAddress)
        }
    }

    func addSubtitle(url: URL) {
        guard let mpv else { return }
        lastSubtitleUrl = url
        let cmd: [String?] = ["sub-add", url.absoluteString, "select", nil]
        var cArgs = cmd.map { $0.flatMap { strdup($0) } }
        defer { cArgs.forEach { if let p = $0 { free(p) } } }
        cArgs.withUnsafeMutableBufferPointer { buf in
            mpv_command(mpv, buf.baseAddress)
        }
    }

    func setPaused(_ paused: Bool) {
        guard let mpv else { return }
        var flag: Int32 = paused ? 1 : 0
        mpv_set_property(mpv, "pause", MPV_FORMAT_FLAG, &flag)
    }

    deinit {
        if let mpv {
            mpv_terminate_destroy(mpv)
        }
    }
}
#endif
