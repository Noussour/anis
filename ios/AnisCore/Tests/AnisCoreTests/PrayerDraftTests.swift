import Foundation
import Testing

@testable import AnisCore

/// QR-007, FR-057: a prayer that was interrupted, from its first verse to its confirmation. The database is a file, so
/// that a restart opens it again.
final class PrayerDraftTests {
    private static let password = "ramadan-2027"
    private static let start = Date(timeIntervalSince1970: 1_802_116_800)
    private static let night = Night(start: 100, end: 140, rakaaEnds: [110, 120, 130, 140])

    private let folder = URL.temporaryDirectory.appending(path: "PrayerDraftTests-\(UUID())")
    private let suite = "PrayerDraftTests-\(UUID())"
    private var accounts: AccountRepository
    private var khatmas: KhatmaRepository
    private var drafts: PrayerDraftStore
    private let sara: Int64
    private let khatma: Int64

    init() throws {
        try FileManager.default.createDirectory(at: folder, withIntermediateDirectories: true)
        (accounts, khatmas, drafts) = try Self.open(folder, suite)
        sara = try Self.signUp("Sara", accounts)
        khatma = try khatmas.create(Self.plan(), by: sara)
        try khatmas.logNight(1, of: khatma, by: sara, end: 100)
    }

    deinit {
        UserDefaults.standard.removePersistentDomain(forName: suite)
        try? FileManager.default.removeItem(at: folder)
    }

    @Test func thePlaceIsFoundAgainAfterARestart() throws {
        var draft = started(khatma)
        drafts.save(draft, of: sara)
        for rakaa in 1...3 {
            draft.move(toRow: 11 * rakaa, rakaat: rakaa, at: Self.start + Double(300 * rakaa))
            drafts.save(draft, of: sara)
            try restart()
            #expect(drafts.read(of: sara) == draft)
        }
        #expect(drafts.read(of: sara)?.minutes == 15)
        #expect(try logs().count == 1, "nothing is saved before the person confirms")
    }

    /// FR-058: the surahs that were recited count, and not the ones that were only proposed.
    @Test func knowsTheOtherVersesThatWereRecited() throws {
        var draft = PrayerDraft(
            khatmaID: nil, nightNumber: 0, night: .chosen([10..<13, 40..<42], of: 100), started: Self.start)
        #expect(draft.isEveryday)
        draft.move(toRow: 4, rakaat: 1, at: Self.start)
        #expect(draft.heard == nil)
        draft.leave(at: 71, of: 100)
        #expect(draft.night.isAnywhere && draft.isEveryday && draft.row == 70)
        for row in [70, 71, 71, 72] { draft.move(toRow: row, rakaat: 0, at: Self.start) }
        #expect(draft.heard == [11, 12, 13, 71, 72, 73])
        drafts.save(draft, of: nil)
        try restart()
        #expect(drafts.read(of: nil) == draft)
    }

    /// The app may be closed after the night is saved and before the draft is dropped.
    @Test func aPrayerConfirmedTwiceIsOneNight() throws {
        drafts.save(started(khatma, row: 22, rakaat: 2, seconds: 600), of: sara)
        try confirm(drafts.read(of: sara), by: sara)
        try restart()
        try confirm(drafts.read(of: sara), by: sara)
        #expect(
            try logs() == [
                NightLog(night: 1, start: 0, end: 100, minutes: nil),
                NightLog(night: 2, start: 100, end: 120, minutes: 10),
            ])
        #expect(try khatmas.rakaaEnds(ofNight: 2, khatma: khatma, by: sara) == [110, 120])
        drafts.clear(of: sara)
        try restart()
        #expect(drafts.read(of: sara) == nil)
        #expect(try logs().count == 2)
    }

    @Test func aPrayerThatIsDroppedLeavesNothing() throws {
        drafts.save(started(khatma, row: 22, rakaat: 2), of: sara)
        drafts.clear(of: sara)
        try restart()
        #expect(drafts.read(of: sara) == nil)
        #expect(try logs().count == 1)
    }

    @Test func twoAccountsNeverMixTheirPrayers() throws {
        let omar = try Self.signUp("Omar", accounts)
        let other = try khatmas.create(Self.plan(), by: omar)
        let first = started(khatma, row: 11, rakaat: 1)
        let second = started(other, row: 33, rakaat: 3)
        let guest = started(nil)
        drafts.save(first, of: sara)
        drafts.save(second, of: omar)
        drafts.save(guest, of: nil)
        try restart()
        #expect(drafts.read(of: sara) == first)
        #expect(drafts.read(of: omar) == second)
        #expect(drafts.read(of: nil) == guest)
        drafts.clear(of: omar)
        #expect(drafts.read(of: sara) == first)
        #expect(throws: NotAllowed.self, "nobody confirms in the khatma of another person") {
            try khatmas.logNight(2, of: khatma, by: omar, end: 120)
        }
    }

    /// An id is never used again, so a new khatma or account does not get an old prayer.
    @Test func aDeletedKhatmaTakesNoPrayer() throws {
        drafts.save(started(khatma, row: 22, rakaat: 2), of: sara)
        try khatmas.delete(khatma, by: sara)
        let next = try khatmas.create(Self.plan(), by: sara)
        try restart()
        #expect(throws: NotAllowed.self) { try confirm(drafts.read(of: sara), by: sara) }
        #expect(try khatmas.logs(of: next, by: sara).isEmpty)

        #expect(try accounts.delete(sara, password: Self.password) == .deleted)
        #expect(try drafts.read(of: Self.signUp("Sara", accounts)) == nil, "a new account")
    }

    @Test func aKhatmaThatBecameShorterRefusesVersesAfterItsEnd() throws {
        drafts.save(started(khatma, row: 33, rakaat: 3), of: sara)
        try khatmas.update(khatma, with: Self.plan(target: 125), by: sara)
        try restart()
        let draft = try #require(drafts.read(of: sara))
        #expect(throws: KhatmaRepository.Failure.doesNotFitRecitedNights) { try confirm(draft, by: sara) }
        #expect(try logs().count == 1, "a refused night changes nothing")
        // The form proposes the last verse that still fits.
        let shorter = try #require(try khatmas.find(khatma, for: sara))
        let limits = NightLimits(of: draft.nightNumber, khatma: shorter, logs: try logs())
        #expect(limits.start == 100 && limits.end == 125)
        let ends = PrayerText(night: draft.night).confirmedEnds(rakaat: 3, end: limits.end)
        try khatmas.logNight(draft.nightNumber, of: khatma, by: sara, end: limits.end, rakaaEnds: ends)
        #expect(try khatmas.rakaaEnds(ofNight: 2, khatma: khatma, by: sara) == [110, 120, 125])
        #expect(try khatmas.find(khatma, for: sara)?.percent == 100)
    }

    /// The clock of the phone may move during a prayer, or the text is opened again the day after.
    @Test func theMinutesStayBetweenTheLimitsOfTheForm() {
        #expect(started(khatma, row: 22, rakaat: 2, seconds: -3600).minutes == 0)
        #expect(started(khatma, row: 22, rakaat: 2, seconds: 86_400).minutes == 600)
    }

    /// QR-008: what the app wrote before the store had its own file.
    @Test func aPrayerSavedByAnOlderVersionIsRead() throws {
        let old = """
            {"khatmaID":3,"nightNumber":2,"night":{"start":100,"end":140,"rakaaEnds":[110,120,130,140]},"row":22,
             "rakaat":2,"started":823809600,"seen":823810200}
            """
        let defaults = try #require(UserDefaults(suiteName: suite))
        defaults.set(Data(old.utf8), forKey: "prayerDraft.\(sara)")
        #expect(drafts.read(of: sara) == started(3, row: 22, rakaat: 2, seconds: 600))
    }

    /// What the summary does when the person accepts the estimate.
    private func confirm(_ waiting: PrayerDraft?, by user: Int64) throws {
        let draft = try #require(waiting)
        let text = PrayerText(night: draft.night)
        let end = text.end(after: draft.rakaat)
        try khatmas.logNight(
            draft.nightNumber, of: #require(draft.khatmaID), by: user, end: end, minutes: draft.minutes,
            rakaaEnds: text.confirmedEnds(rakaat: draft.rakaat, end: end))
    }

    /// A day of reading has no rak'at: the verse before the first one on the screen is proposed.
    @Test func aDayOfReadingStopsAtTheScreen() {
        var day = PrayerDraft(
            khatmaID: 1, nightNumber: 1, night: Night(start: 100, end: 170, rakaaEnds: [170]), started: Self.start)
        #expect(day.kind == .daily)
        #expect(day.readUntil == 100)
        day.move(toRow: 33, rakaat: 0, at: Self.start)
        #expect(day.readUntil == 133)
        day.move(toRow: 60, rakaat: 1, at: Self.start)
        #expect(day.readUntil == 170)
        #expect(started(1).kind == .tarawih)
    }

    /// FR-058: chosen verses are a prayer, even with one rak'a, and they come back after a restart.
    @Test(arguments: [[], [5..<9], [20..<22, 4..<5]]) func chosenVersesAreFoundAgain(_ rakaat: [Range<Int>]) throws {
        let draft = PrayerDraft(
            khatmaID: nil, nightNumber: 0, night: .chosen(rakaat, of: 6214), started: Self.start)
        #expect(draft.kind == .tarawih)
        drafts.save(draft, of: sara)
        try restart()
        #expect(drafts.read(of: sara) == draft)
    }

    private func started(_ khatma: Int64?, row: Int = 0, rakaat: Int = 0, seconds: Double = 0) -> PrayerDraft {
        var draft = PrayerDraft(khatmaID: khatma, nightNumber: 2, night: Self.night, started: Self.start)
        draft.move(toRow: row, rakaat: rakaat, at: Self.start + seconds)
        return draft
    }

    private func logs() throws -> [NightLog] { try khatmas.logs(of: khatma, by: sara) }

    private func restart() throws { (accounts, khatmas, drafts) = try Self.open(folder, suite) }

    private static func open(_ folder: URL, _ suite: String) throws
        -> (AccountRepository, KhatmaRepository, PrayerDraftStore)
    {
        let database = try UserDatabase.onDisk(at: folder.appending(path: "user.db"))
        let defaults = try #require(UserDefaults(suiteName: suite))
        return (AccountRepository(database), KhatmaRepository(database), PrayerDraftStore(defaults))
    }

    private static func signUp(_ name: String, _ accounts: AccountRepository) throws -> Int64 {
        try accounts.signUp(
            name: name, email: "\(name)@example.org", password: password, city: "16", school: .maliki
        ).id
    }

    private static func plan(target: Int = 6214) throws -> KhatmaDraft {
        KhatmaDraft(name: "Ramadan", kind: .tarawih, firstEvening: try #require(Day(iso: "2027-02-07")), target: target)
    }
}
