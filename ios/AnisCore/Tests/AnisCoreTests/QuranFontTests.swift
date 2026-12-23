import AnisCore
import CoreText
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
        #expect(verses.count { Array($0.drawable.unicodeScalars) != Array($0.text.unicodeScalars) } == 7)

        var (count, onTheLine) = (0, 0)
        for text in verses.map(\.drawable) {
            for (glyph, height) in Self.layout(text, font) where Self.raised.contains(glyph) {
                count += 1
                if height == 0 { onTheLine += 1 }
            }
        }
        #expect(count == 179_672)
        #expect(onTheLine == 0)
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
