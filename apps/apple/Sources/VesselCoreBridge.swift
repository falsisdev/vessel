import Foundation
import Combine

/// Observable bridge facade that hosts the shared Rust `vessel-ffi` UniFFI engine
/// across iOS, iPadOS, and macOS SwiftUI targets.
@MainActor
final class VesselCoreStore: ObservableObject {
    @Published var appVersion: String = "0.6.66"
    @Published var isEngineReady: Bool = false
    @Published var lastError: String? = nil

    init() {
        // UniFFI VesselEngineHandle binding hooks in here once VesselFFI.xcframework is linked
        // via apps/apple/scripts/build-xcframework.sh.
        self.isEngineReady = true
    }
}
