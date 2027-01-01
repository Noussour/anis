// swift-tools-version: 6.2
import PackageDescription

let settings: [SwiftSetting] = [
    .enableUpcomingFeature("NonisolatedNonsendingByDefault"),
    .enableUpcomingFeature("InferIsolatedConformances"),
    .enableUpcomingFeature("MemberImportVisibility"),
]

let sherpa = "https://github.com/k2-fsa/sherpa-onnx/releases/download/xcframework/"
let runtime = "https://github.com/csukuangfj/onnxruntime-libs/releases/download/v1.28.2/"

let package = Package(
    name: "AnisCore",
    defaultLocalization: "ar",
    platforms: [.iOS(.v18), .macOS(.v15)],
    products: [
        .library(name: "AnisCore", targets: ["AnisCore"]),
        .library(name: "AnisVoice", targets: ["AnisVoice"]),
    ],
    dependencies: [.package(url: "https://github.com/groue/GRDB.swift.git", exact: "7.12.1")],
    targets: [
        .target(
            name: "AnisCore",
            dependencies: [.product(name: "GRDB", package: "GRDB.swift")],
            // Links to shared/db/user, shared/spec and shared/adhan
            resources: [
                .copy("Resources/user"), .copy("Resources/cities.json"), .copy("Resources/prayer.json"),
                .copy("Resources/adhan.json"), .copy("Resources/world.tsv"),
            ],
            swiftSettings: settings
        ),
        .target(
            name: "AnisVoice",
            dependencies: [
                "AnisCore",
                .target(name: "SherpaOnnxIOS", condition: .when(platforms: [.iOS])),
                .target(name: "SherpaOnnxMacOS", condition: .when(platforms: [.macOS])),
                .target(name: "OnnxRuntimeIOS", condition: .when(platforms: [.iOS])),
                .target(name: "OnnxRuntimeMacOS", condition: .when(platforms: [.macOS])),
            ],
            swiftSettings: settings,
            linkerSettings: [.linkedLibrary("c++")]
        ),
        // The files of the sherpa-onnx package itself. Its repository is not used, because every build would copy all
        // of its history. macOS is for `voice-check` only.
        .binaryTarget(
            name: "SherpaOnnxIOS", url: sherpa + "sherpa-onnx-v2.0.4-ios-static.xcframework.zip",
            checksum: "4a4e58ea56acfb240003cb2fcf15c88117b3afbc75e779ab7fa12c7a005c8979"),
        .binaryTarget(
            name: "SherpaOnnxMacOS", url: sherpa + "sherpa-onnx-v2.0.4-macos-static.xcframework.zip",
            checksum: "6bf091daa974d63f63230b5f444d6439108d068e27d0f394e7465ab349e194b6"),
        .binaryTarget(
            name: "OnnxRuntimeIOS", url: runtime + "onnxruntime-ios-static-xcframework-1.28.2.xcframework.zip",
            checksum: "2c2299acbb461d26d4bac4bc85985d40e7c7177ed6072703ae0846d88b0b4599"),
        .binaryTarget(
            name: "OnnxRuntimeMacOS", url: runtime + "onnxruntime-macos-static-xcframework-1.28.2.xcframework.zip",
            checksum: "cb0b0bec912c77229517c463e28a3fac9674c521f9599919efff1ef2b42f3da0"),
        .executableTarget(
            name: "voice-check", dependencies: ["AnisCore", "AnisVoice"], path: "Sources/VoiceCheck",
            swiftSettings: settings),
        .testTarget(name: "AnisCoreTests", dependencies: ["AnisCore"], swiftSettings: settings),
    ]
)
