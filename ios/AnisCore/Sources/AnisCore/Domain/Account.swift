/// Schools of law. Anis stores the choice and never derives a ruling from it.
public enum School: String, CaseIterable, Sendable {
    case maliki = "MALIKI"
    case hanafi = "HANAFI"
    case shafii = "SHAFII"
    case hanbali = "HANBALI"
}

/// A person who has an account on this phone. The password never leaves the data layer.
public struct Account: Equatable, Identifiable, Sendable {
    public let id: Int64
    public var name: String
    public var email: String
    public var city: String
    public var school: School

    public init(id: Int64, name: String, email: String, city: String, school: School) {
        self.id = id
        self.name = name
        self.email = email
        self.city = city
        self.school = school
    }
}

public enum Role: String, Sendable {
    case leader = "LEADER"
    case member = "MEMBER"
}

/// A khatma group as one of its people sees it. `people` includes the leader, and `members` holds their names with the
/// leader first.
public struct KhatmaGroup: Equatable, Hashable, Identifiable, Sendable {
    public let id: Int64
    public let name: String
    public let role: Role
    public let people: Int
    public let members: [String]

    public var leads: Bool { role == .leader }
}

public struct Member: Equatable, Identifiable, Sendable {
    public let id: Int64
    public let name: String
    public let role: Role
}

/// How far one person of a group is in a shared khatma.
public struct MemberProgress: Equatable, Identifiable, Sendable {
    public let id: Int64
    public let name: String
    public let percent: Int
}
