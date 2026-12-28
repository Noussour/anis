import Foundation

/// All the data of the app. Opening it verifies the whole Quran text, so do it away from the main actor.
public struct Library: Sendable {
    public let quran: QuranDatabase
    public let index: MushafIndex
    public let planner: Planner
    public let accounts: AccountRepository
    public let groups: GroupRepository
    public let khatmas: KhatmaRepository
    public let recalls: RecallRepository

    public init(quran: QuranDatabase, user: UserDatabase) throws {
        self.quran = quran
        index = try quran.index()
        planner = Planner(mushaf: try quran.mushaf())
        accounts = AccountRepository(user)
        groups = GroupRepository(user)
        khatmas = KhatmaRepository(user)
        recalls = RecallRepository(user)
    }

    /// The plan of a khatma for one person, at this instant. Nil when the khatma is not visible to them.
    public func plan(of khatma: Int64, for user: Int64, at instant: Date, secondsFromUTC: Int) throws -> KhatmaPlan? {
        guard let khatma = try khatmas.find(khatma, for: user) else { return nil }
        return try KhatmaPlan(
            khatma: khatma, logs: try khatmas.logs(of: khatma.id, by: user), planner: planner, at: instant,
            secondsFromUTC: secondsFromUTC)
    }

    /// What a guest sees: a whole khatma that starts today.
    public func examplePlan(at instant: Date, secondsFromUTC: Int) throws -> KhatmaPlan {
        let kind = KhatmaKind.usual(on: Day(instant, secondsFromUTC: secondsFromUTC))
        let first = kind.day(at: instant, secondsFromUTC: secondsFromUTC)
        return try KhatmaPlan(
            khatma: .example(kind, firstEvening: first, lastVerse: index.verses), logs: [], planner: planner,
            at: instant, secondsFromUTC: secondsFromUTC)
    }
}

/// A khatma, the nights one person recited, and the nights that are left.
public struct KhatmaPlan: Equatable, Sendable {
    public let khatma: Khatma
    public let logs: [NightLog]
    public let schedule: Schedule
    /// The number of today. It may be below 1, or above the last night of the plan.
    let today: Int

    init(khatma: Khatma, logs: [NightLog], planner: Planner, at instant: Date, secondsFromUTC: Int) throws {
        self.khatma = khatma
        self.logs = logs
        today = Schedule.night(
            at: instant, of: khatma.draft.kind, firstEvening: khatma.draft.firstEvening, secondsFromUTC: secondsFromUTC)
        schedule = try Schedule(planner: planner, khatma: khatma, logs: logs, today: today)
    }

    /// Whether this khatma is what the person came for (FR-081): a tarawih of tonight, not recited yet, at the hour of
    /// `prayer`. At any other hour, the everyday prayer comes first.
    public func comesFirst(at prayer: Prayer?) -> Bool {
        guard khatma.draft.kind == .tarawih, prayer == .isha, let next = schedule.next else { return false }
        return next.night == today && next.verses?.isEmpty == false
    }

    public func log(ofNight night: Int) -> NightLog? { logs.first { $0.night == night } }
}
