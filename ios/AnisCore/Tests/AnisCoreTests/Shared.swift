import Foundation

@testable import AnisCore

/// Files of the repository's shared folder, read in place.
enum Shared {
    static let folder = URL(filePath: #filePath).appending(path: "../../../../../shared").standardized

    static func fixture<Value: Decodable>(_ name: String, as type: Value.Type = Value.self) throws -> Value {
        try json("fixtures/\(name).json")
    }

    static func json<Value: Decodable>(_ path: String) throws -> Value {
        try JSONDecoder().decode(Value.self, from: Data(contentsOf: folder.appending(path: path)))
    }

    private struct Index: Decodable {
        let lettersUntil, surahEnds, divisionEnds: [Int]
    }

    static func mushaf() throws -> Mushaf {
        let index: Index = try json("spec/warsh-index.json")
        return Mushaf(lettersUntil: index.lettersUntil, surahEnds: index.surahEnds, divisionEnds: index.divisionEnds)
    }

    static let quran = folder.appending(path: "build/quran.db")
    static let manifest = folder.appending(path: "quran/manifest.json")
    static var hasQuran: Bool { FileManager.default.fileExists(atPath: quran.path(percentEncoded: false)) }
}
