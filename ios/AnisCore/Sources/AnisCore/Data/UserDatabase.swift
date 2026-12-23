import Foundation
import GRDB

/// Accounts, groups, khatmas and logs. The schema is shared/db/user, one numbered file per version.
public struct UserDatabase: Sendable {
    let writer: DatabaseQueue

    /// Kept out of iCloud and computer backups, like on Android: this data never leaves the phone.
    public static func onDisk(at url: URL) throws -> UserDatabase {
        let database = try UserDatabase(writer: DatabaseQueue(path: url.path(percentEncoded: false)))
        var file = url
        var values = URLResourceValues()
        values.isExcludedFromBackup = true
        try file.setResourceValues(values)
        return database
    }

    public static func inMemory() throws -> UserDatabase {
        try UserDatabase(writer: DatabaseQueue())
    }

    private init(writer: DatabaseQueue) throws {
        self.writer = writer
        try Self.migrator().migrate(writer)
    }

    /// A released migration file never changes: the file name is its identity on every phone.
    private static func migrator() throws -> DatabaseMigrator {
        var migrator = DatabaseMigrator()
        let files = (Bundle.module.urls(forResourcesWithExtension: "sql", subdirectory: "user") ?? [])
            .sorted { $0.lastPathComponent < $1.lastPathComponent }
        for file in files {
            let sql = try String(contentsOf: file, encoding: .utf8)
            migrator.registerMigration(file.deletingPathExtension().lastPathComponent) { try $0.execute(sql: sql) }
        }
        return migrator
    }
}
