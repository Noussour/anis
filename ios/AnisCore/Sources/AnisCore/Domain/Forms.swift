import Foundation

/// Why a form refuses a value. The interface owns the words.
public enum Problem: Equatable, Sendable {
    case required, tooLong, badEmail, shortPassword, differentPasswords, emailTaken, wrongPassword
    case badNights, nightsAlreadyRecited, badRakaat, emptyRange, rangeAlreadyRecited
    case badVerse, beforeNightStart, afterLimit, badMinutes
}

/// Rules of the sign up, login, profile and password forms. Every method returns all problems.
public enum AccountForm {
    public enum Field: Hashable, Sendable {
        case name, email, currentPassword, password, confirmation
    }

    public static let shortestPassword = 8
    public static let longestName = 60

    public static func signUp(name: String, email: String, password: String, confirmation: String) -> [Field: Problem] {
        profile(name: name, email: email)
            .merging(newPassword(password, confirmation: confirmation)) { first, _ in first }
    }

    public static func logIn(email: String, password: String) -> [Field: Problem] {
        var problems: [Field: Problem] = [:]
        problems[.email] = emailProblem(email)
        problems[.password] = password.isEmpty ? .required : nil
        return problems
    }

    public static func profile(name: String, email: String) -> [Field: Problem] {
        var problems: [Field: Problem] = [:]
        problems[.name] = nameProblem(name)
        problems[.email] = emailProblem(email)
        return problems
    }

    public static func changePassword(current: String, new: String, confirmation: String) -> [Field: Problem] {
        var problems = newPassword(new, confirmation: confirmation)
        problems[.currentPassword] = current.isEmpty ? .required : nil
        return problems
    }

    /// Shared by people, groups and khatmas: the database has the same limit.
    public static func nameProblem(_ name: String) -> Problem? {
        let name = name.trimmed
        if name.isEmpty { return .required }
        // SQLite counts code points.
        return name.unicodeScalars.count > longestName ? .tooLong : nil
    }

    public static func emailProblem(_ email: String) -> Problem? {
        let email = email.trimmed
        if email.isEmpty { return .required }
        return email.wholeMatch(of: /[^\s@]+@[^\s@]+\.[^\s@]+/) == nil ? .badEmail : nil
    }

    private static func newPassword(_ password: String, confirmation: String) -> [Field: Problem] {
        if password.isEmpty { return [.password: .required] }
        if password.count < shortestPassword { return [.password: .shortPassword] }
        return password == confirmation ? [:] : [.confirmation: .differentPasswords]
    }
}

extension String {
    var trimmed: String { trimmingCharacters(in: .whitespacesAndNewlines) }

    /// The whole number written here, in Western or in Arabic digits.
    public var wholeNumber: Int? {
        let digits = trimmed.map(\.wholeNumberValue)
        guard !digits.isEmpty, digits.count <= 6, digits.allSatisfy({ $0.map((0...9).contains) == true }) else {
            return nil
        }
        return digits.reduce(0) { $0 * 10 + ($1 ?? 0) }
    }
}
