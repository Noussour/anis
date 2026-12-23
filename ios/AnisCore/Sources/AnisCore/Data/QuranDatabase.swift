import CryptoKit
import Foundation
import GRDB

public struct Verse: Codable, Equatable, FetchableRecord, Sendable {
    public let id: Int
    public let surahNameArabic: String
    public let surahNameLatin: String
    public let number: Int
    public let text: String
    public let pageLast: Int
}

/// The read-only Quran database made by scripts/build_quran.py.
public struct QuranDatabase: Sendable {
    public enum Failure: Error {
        case textDoesNotMatch
    }

    private struct Manifest: Decodable {
        let textSha256: String
    }

    private let reader: DatabaseQueue

    /// Opens the database only when its text has the digest recorded in the manifest.
    public init(database: URL, manifest: URL) throws {
        var configuration = Configuration()
        configuration.readonly = true
        reader = try DatabaseQueue(path: database.path(percentEncoded: false), configuration: configuration)
        let expected = try JSONDecoder().decode(Manifest.self, from: Data(contentsOf: manifest)).textSha256
        guard try textDigest() == expected else { throw Failure.textDoesNotMatch }
    }

    public func mushaf() throws -> Mushaf {
        try reader.read { db in
            Mushaf(
                lettersUntil: [0] + (try Int.fetchAll(db, sql: "SELECT letters_until FROM verse ORDER BY id")),
                surahEnds: try Int.fetchAll(db, sql: "SELECT first_verse_id + verse_count - 1 FROM surah"),
                divisionEnds: try Int.fetchAll(db, sql: "SELECT id - 1 FROM verse WHERE opens_division = 1 AND id > 1"))
        }
    }

    public func verse(id: Int) throws -> Verse? {
        try reader.read { db in
            try Verse.fetchOne(
                db,
                sql: """
                    SELECT v.id, s.name_ar AS surahNameArabic, s.name_latin AS surahNameLatin, v.number, v.text,
                           v.page_last AS pageLast
                    FROM verse v JOIN surah s ON s.number = v.surah WHERE v.id = ?
                    """,
                arguments: [id])
        }
    }

    private func textDigest() throws -> String {
        try reader.read { db in
            var hash = SHA256()
            var isFirst = true
            let texts = try String.fetchCursor(db, sql: "SELECT text FROM verse ORDER BY id")
            while let text = try texts.next() {
                if !isFirst { hash.update(data: Data([0x0A])) }
                hash.update(data: Data(text.utf8))
                isFirst = false
            }
            return hash.finalize().map { String(format: "%02x", $0) }.joined()
        }
    }
}
