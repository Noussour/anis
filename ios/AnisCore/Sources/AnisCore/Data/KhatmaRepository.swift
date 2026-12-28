import Foundation
import GRDB

/// Khatmas and the nights recited. A person sees their own khatmas and those of their groups. Only the owner or the
/// leader of the group changes them; everyone logs their own nights.
public struct KhatmaRepository: Sendable {
    public enum Failure: Error {
        /// The change would leave a recited night outside the khatma.
        case doesNotFitRecitedNights
    }

    private static let select = """
        SELECT k.*, g.name AS group_name, (k.owner_id IS NOT NULL OR g.leader_id = :user) AS editable,
          COALESCE((SELECT MAX(l.end_verse) FROM night_log l WHERE l.khatma_id = k.id AND l.user_id = :user),
            k.start_verse) AS position
        FROM khatma k LEFT JOIN khatma_group g ON g.id = k.group_id
        WHERE (k.owner_id = :user OR k.group_id IN (SELECT r.group_id FROM group_role r WHERE r.user_id = :user))
        """

    private let writer: DatabaseQueue

    public init(_ database: UserDatabase) {
        writer = database.writer
    }

    public func list(for user: Int64, matching filter: KhatmaFilter = KhatmaFilter()) throws -> [Khatma] {
        var sql = Self.select
        var values: [String: (any DatabaseValueConvertible)?] = ["user": user]
        let text = filter.text.trimmed
        if !text.isEmpty {
            values["text"] = containing(text)
            values["date"] = DateSearch.pattern(text) ?? containing(text)
            sql += """
                 AND (k.name LIKE :text ESCAPE '\\' OR k.start_date LIKE :date ESCAPE '\\' OR g.name LIKE :text ESCAPE '\\'
                  OR EXISTS (SELECT 1 FROM group_role r JOIN user u ON u.id = r.user_id
                    WHERE r.group_id = k.group_id AND u.display_name LIKE :text ESCAPE '\\'))
                """
        }
        if let inGroup = filter.inGroup { sql += " AND k.group_id IS \(inGroup ? "NOT " : "")NULL" }
        if let status = filter.status {
            sql += " AND k.status = :status"
            values["status"] = status.rawValue
        }
        if let from = filter.from {
            sql += " AND k.start_date >= :from"
            values["from"] = from.isoText
        }
        if let to = filter.to {
            sql += " AND k.start_date <= :to"
            values["to"] = to.isoText
        }
        // The names of the columns are fixed here. Only values come from the person.
        let column =
            switch filter.sort {
            case .name: "k.name COLLATE NOCASE"
            case .startDate: "k.start_date"
            case .progress: "(position - k.start_verse) * 1.0 / (k.target_verse - k.start_verse)"
            }
        sql += " ORDER BY \(column) \(filter.descending ? "DESC" : "ASC"), k.id DESC"
        return try writer.read { db in
            try Row.fetchAll(db, sql: sql, arguments: StatementArguments(values)).map(Self.khatma)
        }
    }

    /// Nil when the khatma does not exist or is not visible to this person.
    public func find(_ khatma: Int64, for user: Int64) throws -> Khatma? {
        try writer.read { try Self.find($0, khatma, for: user) }
    }

    /// The active khatma this person worked on last.
    public func current(for user: Int64) throws -> Khatma? {
        try writer.read { db in
            try Row.fetchOne(
                db,
                sql: Self.select + """
                     AND k.status = 'ACTIVE' AND position < k.target_verse
                     ORDER BY COALESCE((SELECT MAX(l.logged_at) FROM night_log l
                       WHERE l.khatma_id = k.id AND l.user_id = :user), k.created_at) DESC, k.id DESC LIMIT 1
                    """,
                arguments: ["user": user]
            ).map(Self.khatma)
        }
    }

    public func create(_ draft: KhatmaDraft, by user: Int64) throws -> Int64 {
        try writer.write { db in
            if let group = draft.groupID { try GroupRepository.requireLeader(db, user, of: group) }
            try db.execute(
                sql: """
                    INSERT INTO khatma (owner_id, group_id, name, kind, start_date, nights, rakaat, start_verse,
                                        target_verse, note)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                    """,
                arguments: [
                    draft.groupID == nil ? user : nil, draft.groupID, draft.name.trimmed, draft.kind.rawValue,
                    draft.firstEvening.isoText, draft.nights, draft.rakaat, draft.start, draft.target,
                    draft.note.trimmed,
                ])
            return db.lastInsertedRowID
        }
    }

    /// Changes everything but the owner. Nights already recited stay as they are, and then the kind and the start do too.
    public func update(_ khatma: Int64, with draft: KhatmaDraft, by user: Int64) throws {
        try writer.write { db in
            let old = try Self.requireEditable(db, khatma, for: user)
            let logs = try Self.logs(db, of: khatma)
            guard draft.problems(logs: logs, savedNights: old.draft.nights).isEmpty,
                logs.isEmpty || draft.start == old.draft.start && draft.kind == old.draft.kind
            else {
                throw Failure.doesNotFitRecitedNights
            }
            try db.execute(
                sql: """
                    UPDATE khatma SET name = ?, kind = ?, start_date = ?, nights = ?, rakaat = ?, start_verse = ?,
                      target_verse = ?, note = ? WHERE id = ?
                    """,
                arguments: [
                    draft.name.trimmed, draft.kind.rawValue, draft.firstEvening.isoText, draft.nights, draft.rakaat,
                    draft.start, draft.target, draft.note.trimmed, khatma,
                ])
            try Self.updateFinished(db, khatma)
        }
    }

    public func setPaused(_ khatma: Int64, _ isPaused: Bool, by user: Int64) throws {
        try writer.write { db in
            try Self.requireEditable(db, khatma, for: user)
            let status: Khatma.Status = isPaused ? .paused : .active
            try db.execute(
                sql: "UPDATE khatma SET status = ? WHERE id = ? AND status <> 'FINISHED'",
                arguments: [status.rawValue, khatma])
        }
    }

    /// Also deletes its nights.
    public func delete(_ khatma: Int64, by user: Int64) throws {
        try writer.write { db in
            try Self.requireEditable(db, khatma, for: user)
            try db.execute(sql: "DELETE FROM khatma WHERE id = ?", arguments: [khatma])
        }
    }

    /// The nights this person recited.
    public func logs(of khatma: Int64, by user: Int64) throws -> [NightLog] {
        try writer.read { try Self.logs($0, of: khatma, by: user) }
    }

    /// The nights of everyone, for the person who may change the khatma.
    public func everyonesLogs(of khatma: Int64, for user: Int64) throws -> [NightLog] {
        try writer.read { db in
            try Self.requireEditable(db, khatma, for: user)
            return try Self.logs(db, of: khatma)
        }
    }

    /// Everyone of the group with their own progress, in the order of the names. It is no ranking.
    public func people(of khatma: Int64, for user: Int64) throws -> [MemberProgress] {
        try writer.read { db in
            guard try Self.find(db, khatma, for: user) != nil else { throw NotAllowed() }
            return try Row.fetchAll(
                db,
                sql: """
                    SELECT u.id, u.display_name, (COALESCE((SELECT MAX(l.end_verse) FROM night_log l
                        WHERE l.khatma_id = k.id AND l.user_id = u.id), k.start_verse) - k.start_verse) * 100
                      / (k.target_verse - k.start_verse)
                    FROM khatma k JOIN group_role r ON r.group_id = k.group_id JOIN user u ON u.id = r.user_id
                    WHERE k.id = ? ORDER BY u.display_name COLLATE NOCASE
                    """,
                arguments: [khatma]
            ).map { MemberProgress(id: $0[0], name: $0[1], percent: $0[2]) }
        }
    }

    /// Saves the last verse of a night, and the end of each rak'a the person confirmed. A second call for the same
    /// night replaces the first one. The next logged night then starts at this verse.
    public func logNight(
        _ night: Int, of khatmaID: Int64, by user: Int64, end: Int, minutes: Int? = nil, rakaaEnds: [Int] = []
    ) throws {
        try writer.write { db in
            guard let khatma = try Self.find(db, khatmaID, for: user) else { throw NotAllowed() }
            let limits = NightLimits(of: night, khatma: khatma, logs: try Self.logs(db, of: khatmaID, by: user))
            guard (1...khatma.draft.kind.lastNight).contains(night), limits.problem(endingAt: end) == nil else {
                throw Failure.doesNotFitRecitedNights
            }
            let mine: StatementArguments = ["khatma": khatmaID, "user": user, "night": night]
            try db.execute(
                sql: "DELETE FROM night_log WHERE khatma_id = :khatma AND user_id = :user AND night = :night",
                arguments: mine)
            try db.execute(
                sql: """
                    INSERT INTO night_log (khatma_id, user_id, night, start_verse, end_verse, minutes)
                    VALUES (?, ?, ?, ?, ?, ?)
                    """,
                arguments: [khatmaID, user, night, limits.start, end, minutes])
            let log = db.lastInsertedRowID
            for (index, rakaaEnd) in rakaaEnds.enumerated() {
                try db.execute(
                    sql: "INSERT INTO rakaa_log (night_log_id, rakaa, end_verse, confirmed) VALUES (?, ?, ?, 1)",
                    arguments: [log, index + 1, rakaaEnd])
            }
            try db.execute(
                sql: """
                    UPDATE night_log SET start_verse = :end WHERE khatma_id = :khatma AND user_id = :user
                      AND night = (SELECT MIN(night) FROM night_log
                        WHERE khatma_id = :khatma AND user_id = :user AND night > :night)
                    """,
                arguments: ["end": end, "khatma": khatmaID, "user": user, "night": night])
            // A rak'a that now ends before its night starts belongs to the night before.
            try db.execute(
                sql: """
                    DELETE FROM rakaa_log
                    WHERE night_log_id IN (SELECT id FROM night_log WHERE khatma_id = ? AND user_id = ?)
                      AND end_verse <= (SELECT start_verse FROM night_log WHERE id = rakaa_log.night_log_id)
                    """,
                arguments: [khatmaID, user])
            try Self.updateFinished(db, khatmaID)
        }
    }

    /// Forgets what this person logged for one night. The next logged night then starts earlier.
    public func deleteNight(_ night: Int, of khatmaID: Int64, by user: Int64) throws {
        try writer.write { db in
            guard let khatma = try Self.find(db, khatmaID, for: user) else { throw NotAllowed() }
            try db.execute(
                sql: "DELETE FROM night_log WHERE khatma_id = ? AND user_id = ? AND night = ?",
                arguments: [khatmaID, user, night])
            let limits = NightLimits(of: night, khatma: khatma, logs: try Self.logs(db, of: khatmaID, by: user))
            try db.execute(
                sql: """
                    UPDATE night_log SET start_verse = :start WHERE khatma_id = :khatma AND user_id = :user
                      AND night = (SELECT MIN(night) FROM night_log
                        WHERE khatma_id = :khatma AND user_id = :user AND night > :night)
                    """,
                arguments: ["start": limits.start, "khatma": khatmaID, "user": user, "night": night])
            try Self.updateFinished(db, khatmaID)
        }
    }

    /// Saves a night from its form. The rak'at confirmed after a prayer stay when only the minutes change.
    public func correctNight(_ night: Int, of khatmaID: Int64, by user: Int64, end: Int, minutes: Int?) throws {
        let confirmed = try rakaaEnds(ofNight: night, khatma: khatmaID, by: user)
        try logNight(
            night, of: khatmaID, by: user, end: end, minutes: minutes, rakaaEnds: confirmed.last == end ? confirmed : []
        )
    }

    /// End of each rak'a confirmed on one night, empty when the night was logged by hand.
    public func rakaaEnds(ofNight night: Int, khatma: Int64, by user: Int64) throws -> [Int] {
        try writer.read { db in
            try Int.fetchAll(
                db,
                sql: """
                    SELECT r.end_verse FROM rakaa_log r JOIN night_log l ON l.id = r.night_log_id
                    WHERE l.khatma_id = ? AND l.user_id = ? AND l.night = ? ORDER BY r.rakaa
                    """,
                arguments: [khatma, user, night])
        }
    }

    /// A khatma is finished when everyone who recites it reached the last verse.
    static func updateFinished(_ db: Database, _ khatma: Int64) throws {
        try db.execute(
            sql: """
                UPDATE khatma SET updated_at = datetime('now'), status = CASE
                    WHEN NOT EXISTS (
                      SELECT 1 FROM (
                        SELECT owner_id AS person FROM khatma WHERE id = :id
                        UNION
                        SELECT r.user_id FROM group_role r JOIN khatma k ON k.group_id = r.group_id WHERE k.id = :id)
                      WHERE person IS NOT NULL AND NOT EXISTS (
                        SELECT 1 FROM night_log l WHERE l.khatma_id = :id AND l.user_id = person
                          AND l.end_verse >= khatma.target_verse))
                    THEN 'FINISHED'
                    WHEN status = 'FINISHED' THEN 'ACTIVE'
                    ELSE status END
                WHERE id = :id
                """,
            arguments: ["id": khatma])
    }

    private static func find(_ db: Database, _ khatma: Int64, for user: Int64) throws -> Khatma? {
        try Row.fetchOne(db, sql: select + " AND k.id = :khatma", arguments: ["user": user, "khatma": khatma])
            .map(Self.khatma)
    }

    @discardableResult
    private static func requireEditable(_ db: Database, _ khatma: Int64, for user: Int64) throws -> Khatma {
        guard let found = try find(db, khatma, for: user), found.isEditable else { throw NotAllowed() }
        return found
    }

    /// The nights of one person, or of everyone when `user` is nil.
    private static func logs(_ db: Database, of khatma: Int64, by user: Int64? = nil) throws -> [NightLog] {
        try Row.fetchAll(
            db,
            sql: """
                SELECT night, start_verse, end_verse, minutes FROM night_log
                WHERE khatma_id = :khatma AND (:user IS NULL OR user_id = :user) ORDER BY night
                """,
            arguments: ["khatma": khatma, "user": user]
        ).map { NightLog(night: $0[0], start: $0[1], end: $0[2], minutes: $0[3]) }
    }

    private static func khatma(_ row: Row) throws -> Khatma {
        guard let firstEvening = Day(iso: row["start_date"]), let status = Khatma.Status(rawValue: row["status"]),
            let kind = KhatmaKind(rawValue: row["kind"])
        else {
            throw DatabaseError(resultCode: .SQLITE_CORRUPT)
        }
        return Khatma(
            id: row["id"],
            draft: KhatmaDraft(
                name: row["name"], kind: kind, groupID: row["group_id"], firstEvening: firstEvening,
                nights: row["nights"],
                rakaat: row["rakaat"], start: row["start_verse"], target: row["target_verse"], note: row["note"] ?? ""),
            groupName: row["group_name"], isEditable: row["editable"], status: status, position: row["position"])
    }
}

/// A LIKE pattern for "contains this text", to use with ESCAPE '\'.
func containing(_ text: String) -> String {
    "%" + text.replacing(/[\\%_]/) { "\\" + $0.output } + "%"
}
