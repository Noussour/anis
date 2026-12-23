import AnisCore
import Foundation
import Observation

@Observable
final class PlanModel {
    struct Row: Identifiable, Sendable {
        let id: Int
        let surahArabic: String
        let surahLatin: String
        let verse: Int
        let page: Int
    }

    enum State {
        case loading
        case ready([Row])
        case failed
    }

    nonisolated static let nights = 29
    nonisolated static let rakaat = 8
    nonisolated static let pages = 604

    private(set) var state = State.loading

    func load() async {
        do {
            state = .ready(try await Self.rows())
        } catch {
            state = .failed
        }
    }

    /// Verifying the text reads the whole database, so it runs away from the main actor.
    @concurrent
    private static func rows() async throws -> [Row] {
        guard let database = Bundle.main.url(forResource: "quran", withExtension: "db"),
            let manifest = Bundle.main.url(forResource: "manifest", withExtension: "json")
        else { throw CocoaError(.fileNoSuchFile) }
        let quran = try QuranDatabase(database: database, manifest: manifest)
        let mushaf = try quran.mushaf()
        let plan = try Planner(mushaf: mushaf).plan(from: 0, to: mushaf.last, nights: nights, rakaat: rakaat)
        return try plan.enumerated().map { index, night in
            guard let verse = try quran.verse(id: night.end) else { throw CocoaError(.fileReadCorruptFile) }
            return Row(
                id: index + 1, surahArabic: verse.surahNameArabic, surahLatin: verse.surahNameLatin,
                verse: verse.number, page: verse.pageLast)
        }
    }
}
