import AnisCore
import Foundation
import Observation

enum Launch {
    case loading
    case ready(AppModel)
    case failed

    static func open() async -> Launch {
        do {
            let library = try await openLibrary()
            return .ready(AppModel(library: library, account: try library.accounts.current()))
        } catch {
            return .failed
        }
    }

    /// The digest of the Quran text takes a moment, so this runs away from the main actor.
    @concurrent
    private static func openLibrary() async throws -> Library {
        guard let database = Bundle.main.url(forResource: "quran", withExtension: "db"),
            let manifest = Bundle.main.url(forResource: "manifest", withExtension: "json")
        else { throw CocoaError(.fileNoSuchFile) }
        let folder = URL.applicationSupportDirectory
        try FileManager.default.createDirectory(at: folder, withIntermediateDirectories: true)
        return try Library(
            quran: QuranDatabase(database: database, manifest: manifest),
            user: .onDisk(at: folder.appending(path: "user.db")))
    }
}

/// What every screen shares: the data, who is logged in, and the prayer waiting for a confirmation.
@Observable
final class AppModel {
    let library: Library
    private let drafts = PrayerDraftStore()
    private(set) var account: Account?
    /// A screen reloads when this changes: `.task(id: app.changes)`.
    private(set) var changes = 0
    private(set) var draft: PrayerDraft?
    /// The tarawih screens, over everything else.
    var tarawih: TarawihEntry?
    /// Place in the mushaf, one for each person (FR-041). 0 before the first reading.
    var readingVerse: Int { didSet { Stored.saveReadingVerse(readingVerse, of: account?.id) } }

    init(library: Library, account: Account?) {
        self.library = library
        self.account = account
        draft = drafts.read(of: account?.id)
        readingVerse = Stored.readingVerse(of: account?.id)
    }

    var index: MushafIndex { library.index }

    /// A night of a real khatma is confirmed before the next one starts.
    var waitingDraft: PrayerDraft? { draft?.khatmaID == nil ? nil : draft }

    func pray(_ plan: KhatmaPlan) {
        tarawih = waitingDraft.map(TarawihEntry.confirm) ?? .prepare(plan)
    }

    /// A prayer of any time of the day, with the verses that the person wants.
    func prayWithChosenVerses() {
        tarawih = waitingDraft.map(TarawihEntry.confirm) ?? .choose
    }

    // MARK: Data

    /// Runs away from the main actor (QR-006).
    @concurrent
    func read<Value: Sendable>(_ work: @escaping @Sendable (Library) throws -> Value) async throws -> Value {
        try work(library)
    }

    /// Like `read`, then tells every screen to reload.
    func write<Value: Sendable>(_ work: @escaping @Sendable (Library) throws -> Value) async throws -> Value {
        let value = try await read(work)
        changes += 1
        return value
    }

    /// The khatma of tonight. A guest gets the example, a person without a khatma gets nil.
    func currentPlan() async throws -> KhatmaPlan? {
        let (user, now, offset) = (account?.id, Date.now, TimeZone.current.secondsFromGMT())
        return try await read { library in
            guard let user else { return try library.examplePlan(at: now, secondsFromUTC: offset) }
            guard let current = try library.khatmas.current(for: user) else { return nil }
            return try library.plan(of: current.id, for: user, at: now, secondsFromUTC: offset)
        }
    }

    func plan(of khatma: Int64) async throws -> KhatmaPlan? {
        guard let user = account?.id else { return nil }
        let (now, offset) = (Date.now, TimeZone.current.secondsFromGMT())
        return try await read { try $0.plan(of: khatma, for: user, at: now, secondsFromUTC: offset) }
    }

    // MARK: Account

    /// Shows the session that `work` opened, changed or closed.
    @discardableResult
    func updateAccount<Value: Sendable>(_ work: @escaping @Sendable (Library) throws -> Value) async throws -> Value {
        let value = try await read(work)
        account = try await read { try $0.accounts.current() }
        draft = drafts.read(of: account?.id)
        readingVerse = Stored.readingVerse(of: account?.id)
        changes += 1
        return value
    }

    func delete(_ account: Account, password: String) async throws -> AccountRepository.Deletion {
        let result = try await updateAccount { try $0.accounts.delete(account.id, password: password) }
        if result == .deleted {
            drafts.clear(of: account.id)
            Stored.forget(account.id)
        }
        return result
    }

    // MARK: Prayer waiting for a confirmation

    func save(_ draft: PrayerDraft?) {
        self.draft = draft
        if let draft { drafts.save(draft, of: account?.id) } else { drafts.clear(of: account?.id) }
    }

    // MARK: Prayer times

    /// The city of the account, else the one chosen on this phone.
    func clock(_ preferences: Preferences) -> PrayerClock {
        PrayerClock(city: PrayerSpec.city(account?.city ?? preferences.guestCity), method: PrayerSpec.method)
    }

    func setCity(_ code: String, _ preferences: Preferences) async throws {
        guard var account else {
            preferences.guestCity = code
            return
        }
        account.city = code
        let changed = account
        try await updateAccount { try $0.accounts.update(changed) }
    }
}

/// How the tarawih screens open: before a prayer, or to confirm the last one.
enum TarawihEntry: Identifiable {
    case prepare(KhatmaPlan)
    /// The person chooses the verses, outside of any khatma.
    case choose
    case confirm(PrayerDraft)

    var id: String {
        switch self {
        case .prepare(let plan): "prepare \(plan.khatma.id)"
        case .choose: "choose"
        case .confirm(let draft): "confirm \(draft.started)"
        }
    }
}

/// The place of one person in the mushaf, outside of the database because it changes while reading.
private enum Stored {
    private static let defaults = UserDefaults.standard

    private static func key(_ user: Int64?) -> String { "readingVerse.\(user ?? 0)" }

    static func readingVerse(of user: Int64?) -> Int { defaults.integer(forKey: key(user)) }

    static func saveReadingVerse(_ verse: Int, of user: Int64?) { defaults.set(verse, forKey: key(user)) }

    static func forget(_ user: Int64) { defaults.removeObject(forKey: key(user)) }
}
