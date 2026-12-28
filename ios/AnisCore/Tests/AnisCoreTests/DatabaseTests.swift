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

    /// A person who already uses the app loses nothing, and their khatmas are tarawih.
    @Test func anUpgradeKeepsEveryRow() throws {
        let writer = try DatabaseQueue()
        try UserDatabase.migrator().migrate(writer, upTo: "0001_init")
        let sql = try String(contentsOf: Shared.folder.appending(path: "fixtures/user-version-1.sql"), encoding: .utf8)
        try writer.write { try $0.execute(sql: sql) }
        let before = try writer.read(Self.rows)
        #expect(before.map(\.count) == [2, 3, 3, 1])

        let database = try UserDatabase(writer: writer)
        #expect(try database.writer.read(Self.rows) == before)
        try database.writer.write { db in
            #expect(try String.fetchAll(db, sql: "SELECT DISTINCT kind FROM khatma") == ["TARAWIH"])
            #expect(try Row.fetchAll(db, sql: "PRAGMA foreign_key_check").isEmpty)
            try db.execute(
                sql: """
                    INSERT INTO khatma (owner_id, name, kind, start_date, nights, rakaat)
                    VALUES (1, 'New', 'DAILY', '2027-05-01', 365, 1)
                    """)
            #expect(db.lastInsertedRowID == 4)
        }
    }

    private static func rows(_ db: Database) throws -> [[Row]] {
        try [
            """
            SELECT id, owner_id, group_id, name, riwaya, start_date, nights, rakaat, start_verse, target_verse, status,
              note, created_at, updated_at FROM khatma ORDER BY id
            """, "SELECT * FROM night_log ORDER BY id", "SELECT * FROM rakaa_log ORDER BY night_log_id, rakaa",
            "SELECT * FROM membership",
        ].map { try Row.fetchAll(db, sql: $0) }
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
