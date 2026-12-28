import Foundation
import GRDB

/// The person has no right to do this. A hidden button is not a permission, so the repositories check.
public struct NotAllowed: Error {
    public init() {}
}

/// Groups and their people. Every change checks the role of `user`.
public struct GroupRepository: Sendable {
    public enum Addition: Sendable {
        case added, alreadyMember, unknownEmail
    }

    private static let select = """
        SELECT g.id, g.name, r.role, (SELECT COUNT(*) FROM group_role p WHERE p.group_id = g.id) AS people
        FROM khatma_group g JOIN group_role r ON r.group_id = g.id WHERE r.user_id = ?
        """

    private let writer: DatabaseQueue

    public init(_ database: UserDatabase) {
        writer = database.writer
    }

    public func all(for user: Int64) throws -> [KhatmaGroup] {
        try writer.read { db in
            let rows = try Row.fetchAll(db, sql: Self.select + " ORDER BY g.name COLLATE NOCASE", arguments: [user])
            let names = try Self.memberNames(db, of: rows.map { $0["id"] as Int64 })
            return rows.map { Self.group($0, members: names[$0["id"]] ?? []) }
        }
    }

    /// Nil when the group does not exist or this person is not in it.
    public func find(_ group: Int64, for user: Int64) throws -> KhatmaGroup? {
        try writer.read { db in
            guard let row = try Row.fetchOne(db, sql: Self.select + " AND g.id = ?", arguments: [user, group]) else {
                return nil
            }
            let names = try Self.memberNames(db, of: [group])
            return Self.group(row, members: names[group] ?? [])
        }
    }

    /// The leader first, then the members by name.
    public func people(of group: Int64, for user: Int64) throws -> [Member] {
        try writer.read { db in
            guard try Self.role(db, of: user, in: group) != nil else { throw NotAllowed() }
            return try Row.fetchAll(
                db,
                sql: """
                    SELECT u.id, u.display_name, r.role FROM group_role r JOIN user u ON u.id = r.user_id
                    WHERE r.group_id = ? ORDER BY r.role, u.display_name COLLATE NOCASE
                    """,
                arguments: [group]
            ).map { Member(id: $0[0], name: $0[1], role: Role(rawValue: $0[2]) ?? .member) }
        }
    }

    public func create(named name: String, by user: Int64) throws -> Int64 {
        try writer.write { db in
            try db.execute(
                sql: "INSERT INTO khatma_group (name, leader_id) VALUES (?, ?)", arguments: [name.trimmed, user])
            return db.lastInsertedRowID
        }
    }

    public func rename(_ group: Int64, to name: String, by user: Int64) throws {
        try change(group, by: user) { db in
            try db.execute(sql: "UPDATE khatma_group SET name = ? WHERE id = ?", arguments: [name.trimmed, group])
        }
    }

    /// Also deletes the khatmas of the group.
    public func delete(_ group: Int64, by user: Int64) throws {
        try change(group, by: user) { db in
            try db.execute(sql: "DELETE FROM khatma_group WHERE id = ?", arguments: [group])
        }
    }

    /// Adds an account of this phone.
    public func add(email: String, to group: Int64, by user: Int64) throws -> Addition {
        try change(group, by: user) { db in
            guard
                let newcomer = try Int64.fetchOne(
                    db, sql: "SELECT id FROM user WHERE email = ?", arguments: [email.trimmed])
            else { return .unknownEmail }
            guard try Self.role(db, of: newcomer, in: group) == nil else { return .alreadyMember }
            try Self.insert(db, newcomer, into: group)
            try Self.updateKhatmas(db, of: group)
            return .added
        }
    }

    /// The leader removes a member, or a member leaves. The leader hands over before leaving.
    public func remove(_ member: Int64, from group: Int64, by user: Int64) throws {
        try writer.write { db in
            if user != member { try Self.requireLeader(db, user, of: group) }
            try Self.delete(db, member, from: group)
            try Self.updateKhatmas(db, of: group)
        }
    }

    /// The former leader becomes a member.
    public func handOver(_ group: Int64, to member: Int64, by user: Int64) throws {
        try change(group, by: user) { db in
            guard try Self.role(db, of: member, in: group) == .member else { throw NotAllowed() }
            try db.execute(sql: "UPDATE khatma_group SET leader_id = ? WHERE id = ?", arguments: [member, group])
            try Self.delete(db, member, from: group)
            try Self.insert(db, user, into: group)
        }
    }

    /// A khatma is finished when everyone is, so it depends on who is in the group.
    static func updateKhatmas(_ db: Database, of group: Int64) throws {
        for khatma in try Int64.fetchAll(db, sql: "SELECT id FROM khatma WHERE group_id = ?", arguments: [group]) {
            try KhatmaRepository.updateFinished(db, khatma)
        }
    }

    static func requireLeader(_ db: Database, _ user: Int64, of group: Int64) throws {
        guard try role(db, of: user, in: group) == .leader else { throw NotAllowed() }
    }

    private static func role(_ db: Database, of user: Int64, in group: Int64) throws -> Role? {
        try String.fetchOne(
            db, sql: "SELECT role FROM group_role WHERE group_id = ? AND user_id = ?", arguments: [group, user]
        ).flatMap(Role.init)
    }

    private static func insert(_ db: Database, _ user: Int64, into group: Int64) throws {
        try db.execute(sql: "INSERT INTO membership (group_id, user_id) VALUES (?, ?)", arguments: [group, user])
    }

    private static func delete(_ db: Database, _ user: Int64, from group: Int64) throws {
        try db.execute(sql: "DELETE FROM membership WHERE group_id = ? AND user_id = ?", arguments: [group, user])
    }

    private static func memberNames(_ db: Database, of groups: [Int64]) throws -> [Int64: [String]] {
        guard !groups.isEmpty else { return [:] }
        let placeholders = Array(repeating: "?", count: groups.count).joined(separator: ",")
        let rows = try Row.fetchAll(
            db,
            sql: """
                SELECT r.group_id, u.display_name FROM group_role r JOIN user u ON u.id = r.user_id
                WHERE r.group_id IN (\(placeholders))
                ORDER BY r.group_id, r.role, u.display_name COLLATE NOCASE
                """,
            arguments: StatementArguments(groups)
        )
        var names: [Int64: [String]] = [:]
        for row in rows {
            names[row[0], default: []].append(row[1])
        }
        return names
    }

    private static func group(_ row: Row, members: [String]) -> KhatmaGroup {
        KhatmaGroup(
            id: row["id"], name: row["name"], role: Role(rawValue: row["role"]) ?? .member,
            people: row["people"], members: members)
    }

    private func change<Value>(_ group: Int64, by user: Int64, _ work: (Database) throws -> Value) throws -> Value {
        try writer.write { db in
            try Self.requireLeader(db, user, of: group)
            return try work(db)
        }
    }
}
