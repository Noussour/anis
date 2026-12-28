import Foundation
import GRDB

/// What each person knows by heart, on this phone only. A guest is nil and has a list too.
public struct RecallRepository: Sendable {
    private let writer: DatabaseQueue

    public init(_ database: UserDatabase) { writer = database.writer }

    public func all(of user: Int64?) throws -> [Int: Recall] {
        try writer.read { try Self.all($0, user) }
    }

    /// The person marks a surah as known by heart, or not. What the prayers said about it is forgotten.
    public func set(_ surah: Int, isKnown: Bool, of user: Int64?) throws {
        try writer.write { db in
            if isKnown {
                try Self.save(db, surah, Recall(step: Recalls.known, last: 0), user)
            } else {
                try db.execute(sql: "DELETE FROM recall WHERE user_id IS ? AND surah = ?", arguments: [user, surah])
            }
        }
    }

    /// After a prayer. `byHeart` holds the answers of the person. A surah without one only counts as recited now.
    public func rate(_ surahs: [Int], byHeart: [Int: Bool], of user: Int64?, at instant: Date) throws {
        let now = Int(instant.timeIntervalSince1970)
        try writer.write { db in
            let memory = try Self.all(db, user)
            for surah in surahs {
                let old = memory[surah] ?? Recall(step: 0, last: 0)
                let new = byHeart[surah].map { old.rated(byHeart: $0, at: now) } ?? Recall(step: old.step, last: now)
                try Self.save(db, surah, new, user)
            }
        }
    }

    private static func all(_ db: Database, _ user: Int64?) throws -> [Int: Recall] {
        let rows = try Row.fetchAll(
            db, sql: "SELECT surah, step, recited_at FROM recall WHERE user_id IS ?", arguments: [user])
        return rows.reduce(into: [:]) { $0[$1["surah"]] = Recall(step: $1["step"], last: $1["recited_at"]) }
    }

    private static func save(_ db: Database, _ surah: Int, _ recall: Recall, _ user: Int64?) throws {
        try db.execute(
            sql: "INSERT OR REPLACE INTO recall (user_id, surah, step, recited_at) VALUES (?, ?, ?, ?)",
            arguments: [user, surah, recall.step, recall.last])
    }
}
