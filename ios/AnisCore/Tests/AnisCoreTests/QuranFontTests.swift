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
        let file = Shared.folder.appending(path: "build/warsh.ttf")
        let font = CTFontCreateWithFontDescriptor(try QuranFont.descriptor(of: file), Self.size, nil)
        let last = 6214
        let verses = try QuranDatabase(database: Shared.quran, manifest: Shared.manifest).verses(from: 0, to: last)
        #expect(verses.count == last)

        var (count, onTheLine) = (0, 0)
        for text in verses.map(\.drawable) {
            for (glyph, height) in Self.layout(text, font) where Self.raised.contains(glyph) {
                count += 1
                if height == 0 { onTheLine += 1 }
            }
        }
        #expect(count == 179_528)
        #expect(onTheLine == 0)
    }

    /// The font expects the signs in the order of the source. See docs/religious-content.md.
    @Test func drawsEveryVerseAsTheFontExpects() throws {
        struct Drawing: Decodable {
            let marks: Int
            let textSha256, glyphsSha256: String
        }
        let expected: Drawing = try Shared.fixture("drawing")
        let file = Shared.folder.appending(path: "build/warsh.ttf")
        let font = CTFontCreateWithFontDescriptor(try QuranFont.descriptor(of: file), Self.size, nil)
        let verses = try QuranDatabase(database: Shared.quran, manifest: Shared.manifest).verses(from: 0, to: 6214)

        for verse in verses {
            let source = verse.drawable.unicodeScalars.filter { $0 != "\u{061C}" }
            #expect(Array(source) == Array(verse.text.unicodeScalars))
        }
        #expect(verses.map { $0.drawable.utf16.count - $0.text.utf16.count }.reduce(0, +) == expected.marks)
        #expect(Self.sha256(verses.map(\.drawable)) == expected.textSha256)
        let glyphs = verses.map { verse in
            Self.layout(verse.drawable, font).map(\.0).filter { !Self.invisible.contains($0) }.sorted()
                .map(String.init).joined(separator: " ")
        }
        #expect(Self.sha256(glyphs) == expected.glyphsSha256)
    }

    /// A space or an invisible character, and what Core Text leaves when it removes a glyph.
    private static let invisible: Set<CGGlyph> = [1, 0xFFFF]

    private static func sha256(_ lines: [String]) -> String {
        SHA256.hash(data: Data(lines.joined(separator: "\n").utf8)).map { String(format: "%02x", $0) }.joined()
    }

    private static func layout(_ text: String, _ font: CTFont) -> [(CGGlyph, Double)] {
        let key = NSAttributedString.Key(kCTFontAttributeName as String)
        let line = CTLineCreateWithAttributedString(NSAttributedString(string: text, attributes: [key: font]))
        let runs = CTLineGetGlyphRuns(line) as? [CTRun] ?? []
        return runs.flatMap { run in
            let count = CTRunGetGlyphCount(run)
            var glyphs = [CGGlyph](repeating: 0, count: count)
            var points = [CGPoint](repeating: .zero, count: count)
            CTRunGetGlyphs(run, CFRange(), &glyphs)
            CTRunGetPositions(run, CFRange(), &points)
            return zip(glyphs, points.map { Double($0.y) }).map { ($0, $1) }
        }
    }
}
