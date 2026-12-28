import Foundation
import GRDB
import Testing

@testable import AnisCore

/// Real SQLite database, no mock.
struct RepositoryTests {
    private static let password = "ramadan-2027"
    private static let last = 6214

    private let database: UserDatabase
    private let accounts: AccountRepository
    private let groups: GroupRepository
    private let khatmas: KhatmaRepository

    init() throws {
        database = try .inMemory()
        accounts = AccountRepository(database)
        groups = GroupRepository(database)
        khatmas = KhatmaRepository(database)
    }

    // MARK: Accounts

    // AC-001-1, AC-002-1
    @Test func signsUpLogsOutAndLogsIn() throws {
        #expect(try accounts.current() == nil)
        let sara = try signUp("Sara")
        #expect(try accounts.current() == sara)
        #expect(throws: AccountRepository.Failure.emailTaken) { try signUp("Sara", email: "SARA@example.org") }
        try accounts.logOut()
        #expect(try accounts.current() == nil)
        #expect(try accounts.logIn(email: "sara@example.org", password: "wrong-password") == nil)
        #expect(try accounts.logIn(email: "nobody@example.org", password: Self.password) == nil)
        #expect(try accounts.current() == nil)
        #expect(try accounts.logIn(email: " SARA@example.org ", password: Self.password) == sara)
    }

    // AC-003-1, AC-004-1
    @Test func editsTheProfileAndThePassword() throws {
        _ = try signUp("Omar")
        var sara = try signUp("Sara")
        sara.name = "Sara B"
        sara.city = "31"
        sara.school = .hanafi
        try accounts.update(sara)
        #expect(try accounts.current() == sara)
        var thief = sara
        thief.email = "omar@example.org"
        #expect(throws: AccountRepository.Failure.emailTaken) { try accounts.update(thief) }
        #expect(try !accounts.changePassword(of: sara.id, from: "wrong", to: "another-password"))
        #expect(try accounts.changePassword(of: sara.id, from: Self.password, to: "another-password"))
        #expect(try accounts.logIn(email: sara.email, password: Self.password) == nil)
        #expect(try accounts.logIn(email: sara.email, password: "another-password") != nil)
    }

    // AC-005-1, AC-005-2
    @Test func deletesAnAccountWithItsData() throws {
        let omar = try signUp("Omar").id
        let sara = try signUp("Sara").id
        let circle = try groups.create(named: "Family", by: omar)
        #expect(try groups.add(email: "sara@example.org", to: circle, by: omar) == .added)
        let own = try khatmas.create(draft("Mine"), by: omar)
        try khatmas.logNight(1, of: own, by: omar, end: 100, rakaaEnds: [50, 100])

        #expect(try accounts.delete(omar, password: "wrong") == .wrongPassword)
        #expect(try accounts.delete(omar, password: Self.password) == .leadsAGroup)
        #expect(try khatmas.find(own, for: omar) != nil)
        try groups.handOver(circle, to: sara, by: omar)
        #expect(try accounts.delete(omar, password: Self.password) == .deleted)
        for table in ["khatma", "night_log", "rakaa_log", "membership"] {
            #expect(try count(table) == 0, "\(table)")
        }
        // A group without anyone else leaves with its leader.
        #expect(try accounts.delete(sara, password: Self.password) == .deleted)
        #expect(try count("khatma_group") == 0)
        #expect(try count("session") == 0)
    }

    // MARK: Roles

    // AC-007-2
    @Test func aMemberReadsAndLogsButChangesNothing() throws {
        let sara = try signUp("Sara").id
        let omar = try signUp("Omar").id
        let circle = try groups.create(named: "Family", by: omar)
        #expect(try groups.add(email: "nobody@example.org", to: circle, by: omar) == .unknownEmail)
        #expect(try groups.add(email: "sara@example.org", to: circle, by: omar) == .added)
        #expect(try groups.add(email: "sara@example.org", to: circle, by: omar) == .alreadyMember)
        let shared = try khatmas.create(draft("Ours", group: circle), by: omar)
        #expect(try khatmas.find(shared, for: sara)?.isEditable == false)

        #expect(throws: NotAllowed.self) { try groups.rename(circle, to: "Mine", by: sara) }
        #expect(throws: NotAllowed.self) { try groups.delete(circle, by: sara) }
        #expect(throws: NotAllowed.self) { try groups.add(email: "omar@example.org", to: circle, by: sara) }
        #expect(throws: NotAllowed.self) { try groups.remove(omar, from: circle, by: sara) }
        #expect(throws: NotAllowed.self) { try groups.handOver(circle, to: sara, by: sara) }
        #expect(throws: NotAllowed.self) { try khatmas.create(draft("Second", group: circle), by: sara) }
        #expect(throws: NotAllowed.self) { try khatmas.update(shared, with: draft("Mine"), by: sara) }
        #expect(throws: NotAllowed.self) { try khatmas.setPaused(shared, true, by: sara) }
        #expect(throws: NotAllowed.self) { try khatmas.delete(shared, by: sara) }
        #expect(throws: NotAllowed.self) { try khatmas.everyonesLogs(of: shared, for: sara) }

        try khatmas.logNight(1, of: shared, by: sara, end: 100)
        #expect(try khatmas.find(shared, for: sara)?.position == 100)
        #expect(try khatmas.find(shared, for: omar)?.position == 0, "each person has a position")
        #expect(try khatmas.people(of: shared, for: omar).map(\.name) == ["Omar", "Sara"])
    }

    @Test func aStrangerSeesNothing() throws {
        let omar = try signUp("Omar").id
        let circle = try groups.create(named: "Family", by: omar)
        let own = try khatmas.create(draft("Mine"), by: omar)
        let stranger = try signUp("Sara").id
        #expect(try khatmas.find(own, for: stranger) == nil)
        #expect(try khatmas.list(for: stranger).isEmpty)
        #expect(try groups.find(circle, for: stranger) == nil)
        #expect(throws: NotAllowed.self) { try groups.people(of: circle, for: stranger) }
        #expect(throws: NotAllowed.self) { try khatmas.logNight(1, of: own, by: stranger, end: 10) }
        #expect(throws: NotAllowed.self) { try khatmas.people(of: own, for: stranger) }
    }

    // AC-020-1
    @Test func theFormerLeaderIsAMember() throws {
        let sara = try signUp("Sara").id
        let omar = try signUp("Omar").id
        let circle = try groups.create(named: "Family", by: omar)
        _ = try groups.add(email: "sara@example.org", to: circle, by: omar)
        #expect(try groups.all(for: sara).first?.members == ["Omar", "Sara"])
        try groups.handOver(circle, to: sara, by: omar)
        #expect(try groups.find(circle, for: omar)?.role == .member)
        #expect(try groups.people(of: circle, for: sara).map(\.role) == [.leader, .member])
        try groups.remove(omar, from: circle, by: omar)
        #expect(try groups.all(for: omar).isEmpty, "a member may leave")
    }

    // MARK: Khatmas

    // FR-010 to FR-014
    @Test func createsEditsPausesAndDeletes() throws {
        let sara = try signUp("Sara").id
        let id = try khatmas.create(draft(" Ramadan "), by: sara)
        let khatma = try #require(try khatmas.find(id, for: sara))
        #expect(khatma.draft.name == "Ramadan")
        #expect(khatma.status == .active && khatma.isEditable && !khatma.isGroup)
        #expect(try khatmas.current(for: sara) == khatma)

        var change = khatma.draft
        change.start = 3000
        change.nights = 20
        try khatmas.update(id, with: change, by: sara)
        #expect(try khatmas.find(id, for: sara)?.position == 3000)
        #expect(try khatmas.find(id, for: sara)?.percent == 0)

        try khatmas.setPaused(id, true, by: sara)
        #expect(try khatmas.current(for: sara) == nil)
        try khatmas.setPaused(id, false, by: sara)
        try khatmas.logNight(1, of: id, by: sara, end: 3100)
        try khatmas.delete(id, by: sara)
        #expect(try khatmas.find(id, for: sara) == nil)
        #expect(try count("night_log") == 0)
    }

    // AC-015-2
    @Test func aDeletedNightGivesItsVersesBack() throws {
        let sara = try signUp("Sara").id
        let id = try khatmas.create(draft("Ramadan"), by: sara)
        try khatmas.logNight(1, of: id, by: sara, end: 100, rakaaEnds: [50, 100])
        try khatmas.logNight(2, of: id, by: sara, end: 200, minutes: 40, rakaaEnds: [150, 200])
        try khatmas.logNight(3, of: id, by: sara, end: Self.last)
        #expect(try khatmas.find(id, for: sara)?.status == .finished)
        try khatmas.deleteNight(2, of: id, by: sara)
        #expect(
            try khatmas.logs(of: id, by: sara) == [
                NightLog(night: 1, start: 0, end: 100, minutes: nil),
                NightLog(night: 3, start: 100, end: Self.last, minutes: nil),
            ])
        #expect(try khatmas.rakaaEnds(ofNight: 2, khatma: id, by: sara) == [])
        #expect(try khatmas.rakaaEnds(ofNight: 1, khatma: id, by: sara) == [50, 100])
        try khatmas.deleteNight(3, of: id, by: sara)
        #expect(try khatmas.find(id, for: sara)?.position == 100)
        #expect(try khatmas.find(id, for: sara)?.status == .active)
        let stranger = try signUp("Omar").id
        #expect(throws: NotAllowed.self) { try khatmas.deleteNight(1, of: id, by: stranger) }
        #expect(try khatmas.logs(of: id, by: sara).count == 1)
    }

    // AC-015-1
    @Test func loggingANightTwiceKeepsOneEntryAndMovesTheNextOne() throws {
        let sara = try signUp("Sara").id
        let id = try khatmas.create(draft("Ramadan"), by: sara)
        try khatmas.logNight(1, of: id, by: sara, end: 100, minutes: 45, rakaaEnds: [50, 100])
        try khatmas.logNight(2, of: id, by: sara, end: 200)
        try khatmas.logNight(1, of: id, by: sara, end: 120, rakaaEnds: [120])
        let logs = [
            NightLog(night: 1, start: 0, end: 120, minutes: nil),
            NightLog(night: 2, start: 120, end: 200, minutes: nil),
        ]
        #expect(try khatmas.logs(of: id, by: sara) == logs)
        #expect(try khatmas.rakaaEnds(ofNight: 1, khatma: id, by: sara) == [120])
        #expect(throws: KhatmaRepository.Failure.doesNotFitRecitedNights) {
            try khatmas.logNight(1, of: id, by: sara, end: 201)
        }
        #expect(try khatmas.logs(of: id, by: sara) == logs, "a refused night changes nothing")
    }

    // FR-015
    @Test func aMissedNightProposesWhereItStarts() throws {
        let sara = try signUp("Sara").id
        let id = try khatmas.create(draft("Ramadan"), by: sara)
        try khatmas.logNight(3, of: id, by: sara, end: 300)
        let khatma = try #require(try khatmas.find(id, for: sara))
        let last = NightLimits(of: 4, khatma: khatma, logs: try khatmas.logs(of: id, by: sara))
        #expect(last.end == khatma.draft.target)
        #expect(last.proposal(logged: nil, planned: nil) == 301, "one tap must not finish the khatma")
        #expect(last.proposal(logged: nil, planned: 420) == 420)
        #expect(last.proposal(logged: 350, planned: 420) == 350)
        try khatmas.logNight(5, of: id, by: sara, end: 500)
        let between = NightLimits(of: 4, khatma: khatma, logs: try khatmas.logs(of: id, by: sara))
        #expect(between.proposal(logged: nil, planned: nil) == 301, "nor take the verses of the next night")
        #expect(between.proposal(logged: 900, planned: nil) == 500)
    }

    // FR-015: a rak'a never ends before its night starts.
    @Test func aLongerNightTakesTheRakaatOfTheNextOne() throws {
        let sara = try signUp("Sara").id
        let id = try khatmas.create(draft("Ramadan"), by: sara)
        try khatmas.logNight(1, of: id, by: sara, end: 100)
        try khatmas.logNight(2, of: id, by: sara, end: 200, rakaaEnds: [125, 150, 175, 200])
        try khatmas.logNight(1, of: id, by: sara, end: 150)
        #expect(try khatmas.rakaaEnds(ofNight: 2, khatma: id, by: sara) == [175, 200])
        // A prayer planned before the night before was corrected.
        try khatmas.logNight(2, of: id, by: sara, end: 200, rakaaEnds: [125, 150, 175, 200])
        #expect(try khatmas.rakaaEnds(ofNight: 2, khatma: id, by: sara) == [175, 200])
    }

    // FR-013
    @Test func aKhatmaWithAReserveNightCanBeRenamed() throws {
        let sara = try signUp("Sara").id
        let id = try khatmas.create(draft("Ramadan"), by: sara)
        try khatmas.logNight(30, of: id, by: sara, end: 100)
        try khatmas.update(id, with: draft("New name"), by: sara)
        #expect(try khatmas.find(id, for: sara)?.draft.name == "New name")
    }

    @Test func changingOnlyTheMinutesKeepsTheConfirmedRakaat() throws {
        let sara = try signUp("Sara").id
        let id = try khatmas.create(draft("Ramadan"), by: sara)
        try khatmas.logNight(1, of: id, by: sara, end: 100, minutes: 45, rakaaEnds: [50, 100])
        try khatmas.correctNight(1, of: id, by: sara, end: 100, minutes: 60)
        #expect(try khatmas.rakaaEnds(ofNight: 1, khatma: id, by: sara) == [50, 100])
        #expect(try khatmas.logs(of: id, by: sara).map(\.minutes) == [60])
        try khatmas.correctNight(1, of: id, by: sara, end: 90, minutes: 60)
        #expect(try khatmas.rakaaEnds(ofNight: 1, khatma: id, by: sara) == [])
    }

    // FR-013
    @Test func theLeaderKeepsTheNightsOfTheMembers() throws {
        let sara = try signUp("Sara").id
        let omar = try signUp("Omar").id
        let circle = try groups.create(named: "Family", by: omar)
        _ = try groups.add(email: "sara@example.org", to: circle, by: omar)
        let id = try khatmas.create(draft("Ours", group: circle), by: omar)
        try khatmas.logNight(3, of: id, by: sara, end: 500)
        for (start, target, nights) in [(0, 400, 29), (10, Self.last, 29), (0, Self.last, 2)] {
            var wrong = draft("Ours", group: circle)
            wrong.start = start
            wrong.target = target
            wrong.nights = nights
            #expect(throws: KhatmaRepository.Failure.doesNotFitRecitedNights) {
                try khatmas.update(id, with: wrong, by: omar)
            }
        }
        var shorter = draft("Ours", group: circle)
        shorter.target = 500
        try khatmas.update(id, with: shorter, by: omar)
        #expect(try khatmas.find(id, for: sara)?.percent == 100)
    }

    // FR-017
    @Test func finishesWithTheLastVerseOfTheLastPerson() throws {
        let sara = try signUp("Sara").id
        let omar = try signUp("Omar").id
        let circle = try groups.create(named: "Family", by: omar)
        _ = try groups.add(email: "sara@example.org", to: circle, by: omar)
        let id = try khatmas.create(draft("Ours", group: circle), by: omar)
        try khatmas.logNight(1, of: id, by: omar, end: Self.last)
        #expect(try khatmas.find(id, for: omar)?.status == .active)
        try khatmas.logNight(1, of: id, by: sara, end: Self.last)
        #expect(try khatmas.find(id, for: omar)?.status == .finished)
        try khatmas.logNight(1, of: id, by: sara, end: 6000)
        #expect(try khatmas.find(id, for: omar)?.status == .active, "corrected")
        #expect(try accounts.delete(sara, password: Self.password) == .deleted)
        #expect(try khatmas.find(id, for: omar)?.status == .finished, "nobody else is left")
    }

    // FR-031 to FR-033
    @Test func searchesFiltersAndSorts() throws {
        let sara = try signUp("Sara").id
        let omar = try signUp("Omar").id
        let circle = try groups.create(named: "Family", by: omar)
        _ = try groups.add(email: "sara@example.org", to: circle, by: omar)
        let alone = try khatmas.create(draft("Alone 100%", day: "2027-02-07"), by: omar)
        _ = try khatmas.create(draft("Together", group: circle, day: "2027-03-10"), by: omar)
        try khatmas.logNight(1, of: alone, by: omar, end: 3000)

        func names(_ change: (inout KhatmaFilter) -> Void) throws -> [String] {
            var filter = KhatmaFilter()
            change(&filter)
            return try khatmas.list(for: omar, matching: filter).map(\.draft.name)
        }
        #expect(try names { _ in } == ["Together", "Alone 100%"])
        #expect(try names { $0.text = "alone" } == ["Alone 100%"])
        #expect(try names { $0.text = "0%" } == ["Alone 100%"])
        #expect(try names { $0.text = "_" } == [])
        #expect(try names { $0.text = "sara" } == ["Together"])
        #expect(try names { $0.text = "7 فيفري" } == ["Alone 100%"])
        #expect(try names { $0.inGroup = true } == ["Together"])
        #expect(try names { $0.status = .paused } == [])
        #expect(try names { $0.to = Day(iso: "2027-02-28") } == ["Alone 100%"])
        #expect(try names { $0.sort = .progress } == ["Alone 100%", "Together"])
        #expect(
            try names {
                $0.sort = .name
                $0.descending = false
            } == ["Alone 100%", "Together"])
        #expect(try khatmas.list(for: sara).map(\.draft.name) == ["Together"])
    }

    // MARK: Quran

    // FR-030, FR-040
    @Test(.enabled(if: Shared.hasQuran, "Run `make quran` first"))
    func findsSurahsVersesAndPages() throws {
        let quran = try QuranDatabase(database: Shared.quran, manifest: Shared.manifest)
        let index = try quran.index()
        #expect(index.surahs.count == 114 && index.verses == Self.last && index.pages == 604)
        #expect(index.surahs(matching: "al baqarah").map(\.number) == [2])
        #expect(index.surahs(matching: "سورة البقرة").map(\.number) == [2])
        #expect(index.surahs(matching: "١٨").map(\.number) == [18])
        for text in ["2:255", "٢:٢٥٥", "البقرة 255", "Al-Baqarah 255"] {
            #expect(index.verse(at: text) == 262, "\(text)")
        }
        #expect(index.verse(at: "2:286") == nil)
        #expect(index.verse(at: "255") == nil)
        #expect(index.firstVerse(ofPage: 1) == 1)
        #expect(index.firstVerse(ofPage: 604).map(index.lastPage) == 604)
        #expect(index.firstVerse(ofPage: 605) == nil)
        #expect(index.verses(startingOnPage: 1) == 1..<8)
        #expect((1...604).reduce(0) { $0 + index.verses(startingOnPage: $1).count } == Self.last)
        for verse in [1, 7, 8, 292, 293, Self.last] {
            #expect(index.surah(ofVerse: verse).start + index.number(ofVerse: verse) == verse)
        }

        let found = try quran.search("الرحمن", limit: 3)
        #expect(found.count == 3)
        for verse in found { #expect(try quran.verses(from: verse.id - 1, to: verse.id) == [verse]) }
        #expect(try quran.search("%", limit: 3).isEmpty)
        #expect(try quran.verses(from: 0, to: 7).map(\.id) == Array(1...7))
    }

    // FR-010, FR-013: a khatma of a year, and its kind is fixed once something is logged.
    @Test func aDailyKhatmaGoesOnAfterItsPlan() throws {
        let sara = try signUp("Sara").id
        let first = try #require(Day(iso: "2027-05-01"))
        let daily = KhatmaDraft(name: "Mine", kind: .daily, firstEvening: first, nights: 365, target: Self.last)
        let id = try khatmas.create(draft("Ramadan"), by: sara)
        try khatmas.update(id, with: daily, by: sara)
        #expect(try khatmas.find(id, for: sara)?.draft == daily)
        try khatmas.logNight(1, of: id, by: sara, end: 20)
        #expect(throws: KhatmaRepository.Failure.doesNotFitRecitedNights) {
            try khatmas.update(id, with: draft("Ramadan"), by: sara)
        }
        try khatmas.logNight(999, of: id, by: sara, end: 40)
        let prayed = try khatmas.create(draft("Ramadan"), by: sara)
        for (khatma, night) in [(id, 0), (id, 1000), (prayed, 31)] {
            #expect(throws: KhatmaRepository.Failure.doesNotFitRecitedNights) {
                try khatmas.logNight(night, of: khatma, by: sara, end: 40)
            }
        }
    }

    private func signUp(_ name: String, email: String? = nil) throws -> Account {
        try accounts.signUp(
            name: name, email: email ?? "\(name.lowercased())@example.org", password: Self.password, city: "16",
            school: .maliki)
    }

    private func draft(_ name: String, group: Int64? = nil, day: String = "2027-02-07") -> KhatmaDraft {
        KhatmaDraft(name: name, kind: .tarawih, groupID: group, firstEvening: Day(iso: day)!, target: Self.last)
    }

    private func count(_ table: String) throws -> Int? {
        try database.writer.read { try Int.fetchOne($0, sql: "SELECT COUNT(*) FROM \(table)") }
    }
}
