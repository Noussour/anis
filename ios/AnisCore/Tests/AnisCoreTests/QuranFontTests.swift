import AnisCore
import CoreText
import CryptoKit
import Foundation
import Testing

/// A vowel drawn on its letter instead of above it would make the text wrong, so every verse is laid out.
struct QuranFontTests {
    /// Glyphs of fatha, damma, shadda and sukun. All of them belong above the line.
    private static let raised: Set<CGGlyph> = [85, 86, 88, 89]
    private static let size = 100.0

    @Test func placesTheVowelsAboveTheLetters() throws {
        let fonts = try Fonts()
        let last = 6214
        let verses = try QuranDatabase(database: Shared.quran, manifest: Shared.manifest).verses(from: 0, to: last)
        #expect(verses.count == last)

        var (count, onTheLine) = (0, 0)
        for text in verses.map(\.drawable) {
            for (_, glyph, height) in Self.layout(text, fonts) where Self.raised.contains(glyph) {
                count += 1
                if height == 0 { onTheLine += 1 }
            }
        }
        #expect(count == 179_523)
        #expect(onTheLine == 0)
    }

    /// The font expects the signs in the order of the source. See docs/religious-content.md.
    @Test func drawsEveryVerseAsTheFontsExpect() throws {
        struct Drawing: Decodable {
            let marks, usualDots: Int
            let textSha256, glyphsSha256: String
        }
        let expected: Drawing = try Shared.fixture("drawing")
        let fonts = try Fonts()
        let verses = try QuranDatabase(database: Shared.quran, manifest: Shared.manifest).verses(from: 0, to: 6214)

        for verse in verses {
            let source = verse.drawable.unicodeScalars.filter { $0 != "\u{061C}" }
            #expect(Array(source) == Array(verse.text.unicodeScalars))
        }
        #expect(verses.map { $0.drawable.utf16.count - $0.text.utf16.count }.reduce(0, +) == expected.marks)
        #expect(Self.sha256(verses.map(\.drawable)) == expected.textSha256)
        #expect(verses.map { Verse.usualDots(in: $0.drawable).count }.reduce(0, +) == expected.usualDots)
        let glyphs = verses.map { verse in
            Self.layout(verse.drawable, fonts).filter { !Self.invisible.contains($0.glyph) }
                .map { "\($0.font)\($0.glyph)" }.sorted().joined(separator: " ")
        }
        #expect(Self.sha256(glyphs) == expected.glyphsSha256)
    }

    /// A space or an invisible character, and what Core Text leaves when it removes a glyph.
    private static let invisible: Set<CGGlyph> = [1, 0xFFFF]

    private static func sha256(_ lines: [String]) -> String {
        SHA256.hash(data: Data(lines.joined(separator: "\n").utf8)).map { String(format: "%02x", $0) }.joined()
    }

    private struct Fonts {
        let warsh, qaloon: CTFont

        init() throws {
            func font(_ name: String) throws -> CTFont {
                let file = Shared.folder.appending(path: "build/\(name).ttf")
                return CTFontCreateWithFontDescriptor(try QuranFont.descriptor(of: file), QuranFontTests.size, nil)
            }
            (warsh, qaloon) = (try font("warsh"), try font("qaloon"))
        }
    }

    /// Each glyph with the first letter of the name of its font, and its height above the line.
    private static func layout(_ text: String, _ fonts: Fonts) -> [(font: String, glyph: CGGlyph, height: Double)] {
        let key = NSAttributedString.Key(kCTFontAttributeName as String)
        let name = NSAttributedString.Key("font")
        let string = NSMutableAttributedString(string: text, attributes: [key: fonts.warsh, name: "w"])
        for word in Verse.usualDots(in: text) { string.addAttributes([key: fonts.qaloon, name: "q"], range: word) }
        let line = CTLineCreateWithAttributedString(string)
        let runs = CTLineGetGlyphRuns(line) as? [CTRun] ?? []
        return runs.flatMap { run in
            let count = CTRunGetGlyphCount(run)
            let font = (CTRunGetAttributes(run) as? [NSAttributedString.Key: Any])?[name] as? String ?? ""
            var glyphs = [CGGlyph](repeating: 0, count: count)
            var points = [CGPoint](repeating: .zero, count: count)
            CTRunGetGlyphs(run, CFRange(), &glyphs)
            CTRunGetPositions(run, CFRange(), &points)
            return zip(glyphs, points).map { (font, $0, Double($1.y)) }
        }
    }
}
