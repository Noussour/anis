import CryptoKit
import Foundation
import GRDB

/// One verse of the Warsh text, exactly as the source gives it.
public struct Verse: Codable, Equatable, FetchableRecord, Identifiable, Sendable {
    public let id: Int
    public let text: String

    /// The text to give to a text engine. The font expects the signs in the order of the source, but engines sort them
    /// and merge some with their letter. A sign then lands on another letter, or a letter loses its dots. An invisible
    /// mark (U+061C) between the two keeps them as written. See docs/religious-content.md.
    public var drawable: String {
        let range = NSRange(location: 0, length: text.utf16.count)
        return Self.sorted.stringByReplacingMatches(in: text, range: range, withTemplate: "\u{061C}")
    }

    /// The words of a `drawable` text that the font of the Warsh print writes with the dots of the Maghreb. The font of
    /// the Qaloon print has the same letters and signs with the usual dots, so it draws them. See
    /// docs/religious-content.md.
    public static func usualDots(in drawable: String) -> [NSRange] {
        let whole = NSRange(location: 0, length: drawable.utf16.count)
        return usualDots.matches(in: drawable, range: whole).map(\.range)
    }

    /// A word with a fa, a qaf, or a nun as its last letter. A nun alone keeps the first font: in the other one, its
    /// signs touch each other. The same rule as in scripts/build_drawing.py and in the Android app.
    private static let usualDots: NSRegularExpression = {
        let letter = #"\u0621-\u063A\u0641-\u064A\u06D2"#
        let end = #"[^ \u00A0\#(letter)]*"#
        return rule(
            #"[^ \u00A0]*(?:[\u0641\u0642][^ \u00A0]*|[\#(letter)]\#(end)\u0646\#(end)(?=[ \u00A0]|$))"#)
    }()

    private static func rule(_ pattern: String) -> NSRegularExpression {
        guard let expression = try? NSRegularExpression(pattern: pattern) else {
            fatalError("A rule for the letters of the Quran is not valid")
        }
        return expression
    }

    /// Between two signs that a text engine would sort or merge. The same rule as in scripts/build_drawing.py and in the
    /// Android app.
    private static let sorted: NSRegularExpression = {
        let rules = [
            #"(?<=[\u06DF\u06EA\u06EC\u06D6\u0653])(?=[\u064E-\u0650\u0652\u0670])"#,
            #"(?<=[\u064A\u0652\u0653\u0670])(?=\u0654)"#,
            #"(?<=[\u0627\u0670])(?=\u0653)"#,
            #"(?<=[\u064F\u0650])(?=[\u06E7\u06E8])"#,
        ]
        return rule(rules.joined(separator: "|"))
    }()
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
