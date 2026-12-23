// swift-tools-version: 6.2
import PackageDescription

let settings: [SwiftSetting] = [
    .enableUpcomingFeature("NonisolatedNonsendingByDefault"),
    .enableUpcomingFeature("InferIsolatedConformances"),
    .enableUpcomingFeature("MemberImportVisibility"),
]

let package = Package(
    name: "AnisCore",
    defaultLocalization: "ar",
    platforms: [.iOS(.v18), .macOS(.v15)],
    products: [.library(name: "AnisCore", targets: ["AnisCore"])],
    dependencies: [.package(url: "https://github.com/groue/GRDB.swift.git", exact: "7.12.1")],
    targets: [
        .target(
            name: "AnisCore",
            dependencies: [.product(name: "GRDB", package: "GRDB.swift")],
            // Links to shared/db/user and shared/spec
            resources: [.copy("Resources/user"), .copy("Resources/cities.json"), .copy("Resources/prayer.json")],
            swiftSettings: settings
        ),
        .testTarget(name: "AnisCoreTests", dependencies: ["AnisCore"], swiftSettings: settings),
    ]
)
