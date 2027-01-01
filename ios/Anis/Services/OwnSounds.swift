import AnisCore
import Foundation

/// The adhans that the person added, in the folder where the system looks for the sounds of notifications (FR-067).
enum OwnSounds {
    private nonisolated static let folder = URL.libraryDirectory.appending(path: "Sounds")

    /// Copies the opening of a file that the person chose. Each copy has a new name, because the system can keep an
    /// old sound in memory under the same one.
    @concurrent static func add(_ file: URL) async throws -> AdhanVoice {
        let isScoped = file.startAccessingSecurityScopedResource()
        defer { if isScoped { file.stopAccessingSecurityScopedResource() } }
        try FileManager.default.createDirectory(at: folder, withIntermediateDirectories: true)
        let copy = folder.appending(path: "\(UUID().uuidString).caf")
        do {
            try NotificationSound.make(from: file, to: copy)
        } catch {
            try? FileManager.default.removeItem(at: copy)
            throw error
        }
        return AdhanVoice(name: file.deletingPathExtension().lastPathComponent, file: copy.lastPathComponent)
    }

    static func remove(_ voice: AdhanVoice) {
        try? FileManager.default.removeItem(at: folder.appending(path: voice.file))
    }

    /// Where a voice is: with the sounds of the person, or in the app.
    static func url(of voice: AdhanVoice) -> URL? {
        let own = folder.appending(path: voice.file)
        return FileManager.default.fileExists(atPath: own.path())
            ? own : Bundle.main.url(forResource: voice.file, withExtension: nil)
    }
}
