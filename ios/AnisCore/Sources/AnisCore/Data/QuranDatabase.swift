import CryptoKit
import Foundation
import GRDB

/// One verse of the Warsh text, exactly as the source gives it.
public struct Verse: Codable, Equatable, FetchableRecord, Identifiable, Sendable {
    public let id: Int
    public let text: String

    /// The text to give to a text engine. In seven words, the Unicode order of the marks would separate a mark from its
    /// letter. An invisible joiner (U+034F) keeps the order of the source, see docs/religious-content.md.
    public var drawable: String {
        text
            .replacingOccurrences(
                of: "\u{0627}\u{0670}\u{0653}", with: "\u{0627}\u{0670}\u{034F}\u{0653}", options: .literal
            )
            .replacingOccurrences(of: "\u{064F}\u{06E8}", with: "\u{064F}\u{034F}\u{06E8}", options: .literal)
    }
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

    /// Surahs and pages, to name any verse.
    public func index() throws -> MushafIndex {
        try reader.read { db in
            let surahs = try Row.fetchAll(
                db,
                sql: """
                    SELECT s.number, s.name_ar, s.name_latin, s.verse_count, s.first_verse_id, v.page_first
                    FROM surah s JOIN verse v ON v.id = s.first_verse_id ORDER BY s.number
                    """
            ).map {
                Surah(
                    number: $0[0], nameArabic: $0[1], nameLatin: $0[2], verses: $0[3], firstVerse: $0[4], page: $0[5])
            }
            return MushafIndex(
                surahs: surahs,
                pageFirst: try Int.fetchAll(db, sql: "SELECT page_first FROM verse ORDER BY id"),
                pageLast: try Int.fetchAll(db, sql: "SELECT page_last FROM verse ORDER BY id"))
        }
    }

    /// The verses after boundary `start` up to boundary `end`.
    public func verses(from start: Int, to end: Int) throws -> [Verse] {
        try reader.read { db in
            try Verse.fetchAll(
                db, sql: "SELECT id, text FROM verse WHERE id > ? AND id <= ? ORDER BY id", arguments: [start, end])
        }
    }

    /// Verses that contain the words, in the order of the mushaf. Marks and hamza are ignored. Nothing is found when
    /// the query has no Arabic letter.
    public func search(_ query: String, limit: Int) throws -> [Verse] {
        let words = SearchText.normalize(query)
        if words.isEmpty { return [] }
        return try reader.read { db in
            try Verse.fetchAll(
                db, sql: "SELECT id, text FROM verse WHERE search_text LIKE ? ESCAPE '\\' ORDER BY id LIMIT ?",
                arguments: [containing(words), limit])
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
