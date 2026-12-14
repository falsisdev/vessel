// swift-tools-version: 5.10
import Foundation
import PackageDescription

let generatedDir = URL(fileURLWithPath: #filePath)
    .deletingLastPathComponent()
    .appendingPathComponent("Generated")
let hasGeneratedFFI = FileManager.default.fileExists(
    atPath: generatedDir.appendingPathComponent("VesselFFI.xcframework").path
)

var targets: [Target] = []
var appDependencies: [Target.Dependency] = []
var appLinkerSettings: [LinkerSetting] = []

if hasGeneratedFFI {
    targets.append(
        .binaryTarget(
            name: "VesselFFI",
            path: "Generated/VesselFFI.xcframework"
        )
    )
    targets.append(
        .target(
            name: "VesselFFIBindings",
            dependencies: ["VesselFFI"],
            path: "Generated/Swift"
        )
    )
    appDependencies.append("VesselFFIBindings")
    appLinkerSettings.append(contentsOf: [
        .linkedLibrary("sqlite3"),
        .linkedLibrary("z"),
        .linkedFramework("Security"),
        .linkedFramework("SystemConfiguration"),
    ])
}

targets.append(
    .executableTarget(
        name: "VesselApple",
        dependencies: appDependencies,
        path: "Sources",
        resources: [
            .copy("Resources/Locales"),
        ],
        linkerSettings: appLinkerSettings
    )
)

let package = Package(
    name: "VesselApple",
    platforms: [
        .iOS(.v17),
        .macOS(.v14),
    ],
    products: [
        .executable(name: "VesselApple", targets: ["VesselApple"]),
    ],
    targets: targets
)
