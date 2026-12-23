import Foundation
import GRDB
import Testing

@testable import AnisCore

struct DatabaseTests {
    @Test func createsTheUserDatabaseFromTheSharedFiles() async throws {
        let database = try UserDatabase.inMemory()
        let foreignKeys = try await database.writer.read { db in
            #expect(try db.tableExists("khatma"))
            #expect(try db.viewExists("group_role"))
            return try Int.fetchOne(db, sql: "PRAGMA foreign_keys")
        }
        #expect(foreignKeys == 1)
    }

    @Test func keepsTheUserDatabaseOutOfBackups() throws {
        let url = FileManager.default.temporaryDirectory.appending(path: "\(UUID().uuidString).db")
        defer { try? FileManager.default.removeItem(at: url) }
        _ = try UserDatabase.onDisk(at: url)
        #expect(try url.resourceValues(forKeys: [.isExcludedFromBackupKey]).isExcludedFromBackup == true)
    }

    @Test(.enabled(if: Shared.hasQuran, "Run `make quran` first"))
    func opensTheVerifiedQuran() throws {
        let quran = try QuranDatabase(database: Shared.quran, manifest: Shared.manifest)
        #expect(try quran.mushaf().last == 6214)
        #expect(try quran.verse(id: 6214)?.pageLast == 604)
        #expect(try quran.verse(id: 6215) == nil)
    }

    @Test(.enabled(if: Shared.hasQuran, "Run `make quran` first"))
    func refusesAChangedText() throws {
        let copy = FileManager.default.temporaryDirectory.appending(path: "\(UUID().uuidString).db")
        try FileManager.default.copyItem(at: Shared.quran, to: copy)
        defer { try? FileManager.default.removeItem(at: copy) }
        let writer = try DatabaseQueue(path: copy.path(percentEncoded: false))
        try writer.write { try $0.execute(sql: "UPDATE verse SET text = text || ' ' WHERE id = 1") }
        try writer.close()
        #expect(throws: QuranDatabase.Failure.textDoesNotMatch) {
            try QuranDatabase(database: copy, manifest: Shared.manifest)
        }
    }
}
