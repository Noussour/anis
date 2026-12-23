import CoreText
import Foundation

/// The font of the King Fahd Complex, made readable for Core Text.
///
/// Its main rule for placing vowels carries the flags "ignore base letters" and "ignore ligatures". Such a rule can
/// never find the letter under the vowel. Other text engines overlook these two flags. Core Text obeys them, and then
/// draws most vowels on top of the letters. The flags are cleared in memory, and the file stays as published.
public enum QuranFont {
    private static let markToBase = 4
    private static let ignoresBasesAndLigatures: UInt8 = 0x02 | 0x04

    public static func descriptor(of file: URL) throws -> CTFontDescriptor {
        let data = clearingFlags(try Data(contentsOf: file)) as CFData
        guard let descriptor = (CTFontManagerCreateFontDescriptorsFromData(data) as? [CTFontDescriptor])?.first else {
            throw CocoaError(.fileReadCorruptFile)
        }
        return descriptor
    }

    /// Walks the font file: list of tables, GPOS table, list of lookups. All numbers are big-endian.
    static func clearingFlags(_ font: Data) -> Data {
        var bytes = [UInt8](font)
        func short(_ at: Int) -> Int { Int(bytes[at]) << 8 | Int(bytes[at + 1]) }
        func long(_ at: Int) -> Int { short(at) << 16 | short(at + 2) }

        for table in 0..<short(4) {
            let record = 12 + 16 * table
            guard bytes[record..<record + 4].elementsEqual("GPOS".utf8) else { continue }
            let positions = long(record + 8)
            let lookups = positions + short(positions + 8)
            for index in 0..<short(lookups) {
                let lookup = lookups + short(lookups + 2 + 2 * index)
                if short(lookup) == markToBase { bytes[lookup + 3] &= ~ignoresBasesAndLigatures }
            }
        }
        return Data(bytes)
    }
}
