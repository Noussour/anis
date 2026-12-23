import Foundation
import GRDB

/// Accounts of this phone and the open session. It hashes passwords: call it away from the main actor.
public struct AccountRepository: Sendable {
    public enum Failure: Error {
        /// Another account already uses this email.
        case emailTaken
    }

    public enum Deletion: Sendable {
        case deleted, wrongPassword
        /// The person leads a group that has other members. Nothing was deleted.
        case leadsAGroup
    }

    private let writer: DatabaseQueue

    public init(_ database: UserDatabase) {
        writer = database.writer
    }

    /// Creates the account and opens its session.
    public func signUp(name: String, email: String, password: String, city: String, school: School) throws -> Account {
        let salt = PasswordHasher.newSalt()
        let hash = PasswordHasher.hash(password, salt: salt, iterations: PasswordHasher.iterations)
        return try refusingTakenEmail {
            try writer.write { db in
                try db.execute(
                    sql: """
                        INSERT INTO user (display_name, email, city, school, password_hash, password_salt,
                                          password_iterations)
                        VALUES (?, ?, ?, ?, ?, ?, ?)
                        """,
                    arguments: [
                        name.trimmed, email.trimmed, city, school.rawValue, hash, salt, PasswordHasher.iterations,
                    ])
                let id = db.lastInsertedRowID
                try Self.openSession(db, id)
                return Account(id: id, name: name.trimmed, email: email.trimmed, city: city, school: school)
            }
        }
    }

    /// Returns nil for an unknown email and for a wrong password, after the same work.
    public func logIn(email: String, password: String) throws -> Account? {
        let id = try writer.read {
            try Int64.fetchOne($0, sql: "SELECT id FROM user WHERE email = ?", arguments: [email.trimmed])
        }
        guard try passwordMatches(id, password), let id else { return nil }
        try writer.write { try Self.openSession($0, id) }
        return try current()
    }

    public func logOut() throws {
        try writer.write { try $0.execute(sql: "DELETE FROM session") }
    }

    /// The person who is logged in, or nil for a guest.
    public func current() throws -> Account? {
        try writer.read { db in
            try Row.fetchOne(
                db,
                sql: """
                    SELECT u.id, u.display_name, u.email, u.city, u.school
                    FROM session s JOIN user u ON u.id = s.user_id
                    """
            ).map { row in
                Account(
                    id: row["id"], name: row["display_name"], email: row["email"],
                    city: row["city"] ?? City.defaultCode, school: School(rawValue: row["school"]) ?? .maliki)
            }
        }
    }

    public func update(_ account: Account) throws {
        try refusingTakenEmail {
            try writer.write { db in
                try db.execute(
                    sql: "UPDATE user SET display_name = ?, email = ?, city = ?, school = ? WHERE id = ?",
                    arguments: [
                        account.name.trimmed, account.email.trimmed, account.city, account.school.rawValue, account.id,
                    ])
            }
        }
    }

    /// Returns false and changes nothing when the current password is wrong.
    public func changePassword(of id: Int64, from current: String, to new: String) throws -> Bool {
        guard try passwordMatches(id, current) else { return false }
        let salt = PasswordHasher.newSalt()
        let hash = PasswordHasher.hash(new, salt: salt, iterations: PasswordHasher.iterations)
        try writer.write { db in
            try db.execute(
                sql: "UPDATE user SET password_hash = ?, password_salt = ?, password_iterations = ? WHERE id = ?",
                arguments: [hash, salt, PasswordHasher.iterations, id])
        }
        return true
    }

    /// Deletes the account with its khatmas, logs, memberships and session.
    public func delete(_ id: Int64, password: String) throws -> Deletion {
        guard try passwordMatches(id, password) else { return .wrongPassword }
        do {
            try writer.write { db in
                let groups = try Int64.fetchAll(
                    db, sql: "SELECT group_id FROM membership WHERE user_id = ?", arguments: [id])
                // Nobody else uses these groups, so they leave with their leader.
                try db.execute(
                    sql: "DELETE FROM khatma_group WHERE leader_id = ? AND id NOT IN (SELECT group_id FROM membership)",
                    arguments: [id])
                try db.execute(sql: "DELETE FROM user WHERE id = ?", arguments: [id])
                for group in groups { try GroupRepository.updateKhatmas(db, of: group) }
            }
            return .deleted
        } catch let error as DatabaseError where error.resultCode == .SQLITE_CONSTRAINT {
            return .leadsAGroup  // ON DELETE RESTRICT.
        }
    }

    private static func openSession(_ db: Database, _ id: Int64) throws {
        try db.execute(sql: "INSERT OR REPLACE INTO session (id, user_id) VALUES (1, ?)", arguments: [id])
    }

    private func passwordMatches(_ id: Int64?, _ password: String) throws -> Bool {
        let row = try writer.read {
            try Row.fetchOne(
                $0, sql: "SELECT password_salt, password_iterations, password_hash FROM user WHERE id = ?",
                arguments: [id])
        }
        guard let row else {
            // As long as a real check, so the time does not reveal that nobody has this email.
            _ = PasswordHasher.hash(
                password, salt: PasswordHasher.newSalt(), iterations: PasswordHasher.iterations)
            return false
        }
        return PasswordHasher.matches(password, salt: row[0], iterations: row[1], expected: row[2])
    }

    /// Only the email can break a rule that the forms did not check. Anything else is a bug.
    private func refusingTakenEmail<Value>(_ change: () throws -> Value) throws -> Value {
        do {
            return try change()
        } catch let error as DatabaseError where error.message?.contains("user.email") == true {
            throw Failure.emailTaken
        }
    }
}
