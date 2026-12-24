/// A plan to finish a range of the Quran, as one person sees it. Verses are boundaries: 0 is before the first one.
public struct Khatma: Equatable, Identifiable, Sendable {
    public enum Status: String, CaseIterable, Sendable {
        case active = "ACTIVE"
        case paused = "PAUSED"
        case finished = "FINISHED"
    }

    /// 0 for the example plan of a guest.
    public let id: Int64
    public let draft: KhatmaDraft
    public let groupName: String?
    /// The owner, or the leader of the group.
    public let isEditable: Bool
    public let status: Status
    /// The furthest verse this person recited.
    public let position: Int

    /// The plan a guest sees: the whole Quran with the default values, starting today.
    public static func example(_ kind: KhatmaKind, firstEvening: Day, lastVerse: Int) -> Khatma {
        Khatma(
            id: 0, draft: KhatmaDraft(name: "", kind: kind, firstEvening: firstEvening, target: lastVerse),
            groupName: nil, isEditable: false, status: .active, position: 0)
    }

    public var isExample: Bool { id == 0 }
    public var isGroup: Bool { draft.groupID != nil }

    /// Share of the verses already recited, rounded down so that 100 means finished.
    public var percent: Int { (position - draft.start) * 100 / (draft.target - draft.start) }

    public func day(ofNight night: Int) -> Day { draft.firstEvening + (night - 1) }
}

/// The values a person chooses for a khatma.
public struct KhatmaDraft: Equatable, Sendable {
    public var name: String
    /// Fixed once something is recited. Change it with `change(to:)`.
    public private(set) var kind: KhatmaKind
    /// Nil for a khatma recited alone.
    public var groupID: Int64?
    public var firstEvening: Day
    public var nights: Int
    public var rakaat: Int
    public var start: Int
    public var target: Int
    public var note: String

    public init(
        name: String, kind: KhatmaKind, groupID: Int64? = nil, firstEvening: Day, nights: Int? = nil,
        rakaat: Int? = nil, start: Int = 0, target: Int, note: String = ""
    ) {
        self.name = name
        self.kind = kind
        self.groupID = groupID
        self.firstEvening = firstEvening
        self.nights = nights ?? kind.defaultNights
        self.rakaat = rakaat ?? kind.defaultRakaat
        self.start = start
        self.target = target
        self.note = note
    }

    /// The numbers of one kind mean nothing for the other, so they start again.
    public mutating func change(to kind: KhatmaKind) {
        self.kind = kind
        nights = kind.defaultNights
        rakaat = kind.defaultRakaat
    }

    public enum Field: Hashable, Sendable {
        case name, nights, rakaat, range
    }

    /// `logs` are the nights already recited by anyone, and `savedNights` the number of nights before the change. That
    /// number stays allowed when a night of the reserve was recited after them.
    public func problems(logs: [NightLog] = [], savedNights: Int? = nil) -> [Field: Problem] {
        var problems: [Field: Problem] = [:]
        problems[.name] = AccountForm.nameProblem(name)
        if !kind.nightRange.contains(nights) {
            problems[.nights] = .badNights
        } else if nights < logs.map(\.night).max() ?? 0, nights != savedNights {
            problems[.nights] = .nightsAlreadyRecited
        }
        if !kind.rakaatRange.contains(rakaat) || kind == .tarawih && !rakaat.isMultiple(of: 2) {
            problems[.rakaat] = .badRakaat
        }
        if target <= start {
            problems[.range] = .emptyRange
        } else if target < logs.map(\.end).max() ?? start {
            problems[.range] = .rangeAlreadyRecited
        }
        return problems
    }
}

/// What the khatma list shows, and in which order. Nil means "any". Every condition applies.
public struct KhatmaFilter: Equatable, Sendable {
    public enum Sort: CaseIterable, Sendable {
        case startDate, name, progress
    }

    public var text = ""
    public var inGroup: Bool?
    public var status: Khatma.Status?
    public var from: Day?
    public var to: Day?
    public var sort = Sort.startDate
    public var descending = true

    public init() {}

    /// The search text has its own field, so it does not count here.
    public var hasConditions: Bool { inGroup != nil || status != nil || from != nil || to != nil }
}

/// What one person really recited on one night. `minutes` is nil when not given.
public struct NightLog: Equatable, Sendable {
    public let night: Int
    public let start: Int
    public let end: Int
    public let minutes: Int?

    public init(night: Int, start: Int, end: Int, minutes: Int?) {
        self.night = night
        self.start = start
        self.end = end
        self.minutes = minutes
    }
}

/// Where a night starts, and how far it may go.
public struct NightLimits: Equatable, Sendable {
    public static let minutes = 0...600

    public let start: Int
    public let end: Int

    /// A night starts where the one before it stopped. It may reach the end of the next logged night, which then
    /// starts later, or the target when there is none.
    public init(of night: Int, khatma: Khatma, logs: [NightLog]) {
        start = max(khatma.draft.start, logs.filter { $0.night < night }.map(\.end).max() ?? 0)
        end = logs.filter { $0.night > night }.min { $0.night < $1.night }?.end ?? khatma.draft.target
    }

    /// `verse` is nil when the chosen verse does not exist.
    public func problem(endingAt verse: Int?) -> Problem? {
        guard let verse else { return .badVerse }
        if verse < start { return .beforeNightStart }
        return verse > end ? .afterLimit : nil
    }

    /// The verse that the form shows first: what was logged, else what was planned, else where the night starts. Never
    /// the furthest verse, because saving it without a look would finish the khatma.
    public func proposal(logged: Int?, planned: Int?) -> Int {
        min(max(logged ?? planned ?? start, min(start + 1, end)), end)
    }
}
