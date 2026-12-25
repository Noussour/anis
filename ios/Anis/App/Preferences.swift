import AnisCore
import Foundation
import Observation
import SwiftUI

/// Choices of this phone. The language is a choice of the system: see Settings, Anis, Language.
@Observable
final class Preferences {
    enum Theme: String, CaseIterable {
        case dark, light, system

        var style: UIUserInterfaceStyle {
            switch self {
            case .dark: .dark
            case .light: .light
            case .system: .unspecified
            }
        }
    }

    /// How the text moves during the prayer.
    enum Advance: String, CaseIterable {
        case tap, scroll, voice
    }

    static let readingSizes = 20.0...48.0
    /// From half a metre to two metres.
    static let tarawihSizes = 44.0...174.0
    static let reminderLeads = [5, 10, 15, 30, 45, 60]

    var welcomeSeen: Bool { didSet { defaults.set(welcomeSeen, forKey: "welcomeSeen") } }
    var theme: Theme { didSet { defaults.set(theme.rawValue, forKey: "theme") } }
    var readingSize: Double { didSet { defaults.set(readingSize, forKey: "readingSize") } }
    var tarawihSize: Double { didSet { defaults.set(tarawihSize, forKey: "tarawihSize") } }
    var advance: Advance { didSet { defaults.set(advance.rawValue, forKey: "advance") } }
    var speed: Int { didSet { defaults.set(speed, forKey: "speed") } }
    /// The verses of each rak'a in the last prayer outside a khatma, because people often recite the same ones.
    var chosenRakaat: [Range<Int>] {
        didSet { defaults.set(try? JSONEncoder().encode(chosenRakaat), forKey: "chosenRakaat") }
    }
    /// City of a guest. A person has one in the account.
    var guestCity: String { didSet { defaults.set(guestCity, forKey: "city") } }
    var reminds: Bool { didSet { defaults.set(reminds, forKey: "reminder") } }
    /// Minutes before Isha.
    var reminderLead: Int { didSet { defaults.set(reminderLead, forKey: "reminderLead") } }

    @ObservationIgnored private let defaults: UserDefaults

    init(defaults: UserDefaults = .standard) {
        self.defaults = defaults
        defaults.register(defaults: [
            "readingSize": Double(Size.mushafReading), "tarawihSize": Double(Size.mushafTarawih), "speed": 4,
            "city": City.defaultCode, "reminderLead": 15,
        ])
        welcomeSeen = defaults.bool(forKey: "welcomeSeen")
        theme = defaults.string(forKey: "theme").flatMap(Theme.init) ?? .dark
        readingSize = defaults.double(forKey: "readingSize").clamped(to: Self.readingSizes)
        tarawihSize = defaults.double(forKey: "tarawihSize").clamped(to: Self.tarawihSizes)
        advance = defaults.string(forKey: "advance").flatMap(Advance.init) ?? .tap
        speed = defaults.integer(forKey: "speed").clamped(to: Pace.speeds)
        let chosen = defaults.data(forKey: "chosenRakaat")
        chosenRakaat = chosen.flatMap { try? JSONDecoder().decode([Range<Int>].self, from: $0) } ?? []
        guestCity = defaults.string(forKey: "city") ?? City.defaultCode
        reminds = defaults.bool(forKey: "reminder")
        reminderLead = defaults.integer(forKey: "reminderLead")
    }
}

extension Comparable {
    func clamped(to range: ClosedRange<Self>) -> Self { min(max(self, range.lowerBound), range.upperBound) }
}
