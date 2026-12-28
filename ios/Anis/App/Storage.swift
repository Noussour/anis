import Foundation

/// Where this phone keeps what a person writes and chooses.
nonisolated enum Storage {
    #if DEBUG
        /// The screen tests start the app with the name of an empty place of their own, so they never see, change or
        /// delete the real data. A release build does not have this.
        private static let test = ProcessInfo.processInfo.environment["ANIS_TEST_STORAGE"]

        static var folder: URL {
            test.map { .temporaryDirectory.appending(path: $0) } ?? .applicationSupportDirectory
        }

        static var defaults: UserDefaults { test.flatMap(UserDefaults.init(suiteName:)) ?? .standard }
    #else
        static var folder: URL { .applicationSupportDirectory }
        static var defaults: UserDefaults { .standard }
    #endif
}
