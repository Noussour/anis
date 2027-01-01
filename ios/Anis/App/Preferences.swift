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

    var welcomeSeen: Bool { didSet { defaults.set(welcomeSeen, forKey: "welcomeSeen") } }
    var theme: Theme { didSet { defaults.set(theme.rawValue, forKey: "theme") } }
    var readingSize: Double { didSet { defaults.set(readingSize, forKey: "readingSize") } }
    var tarawihSize: Double { didSet { defaults.set(tarawihSize, forKey: "tarawihSize") } }
    var advance: Advance { didSet { defaults.set(advance.rawValue, forKey: "advance") } }
    /// How the text moves in a prayer from any place, outside a khatma. The voice, until the person chooses.
    var placeAdvance: Advance { didSet { defaults.set(placeAdvance.rawValue, forKey: "placeAdvance") } }
    var speed: Int { didSet { defaults.set(speed, forKey: "speed") } }
    /// Where a reading outside a khatma starts: where the last one stopped, until the person chooses another place.
    var startVerse: Int { didSet { defaults.set(startVerse, forKey: "startVerse") } }
    /// City of a guest. A person has one in the account.
    var guestCity: String { didSet { defaults.set(guestCity, forKey: "city") } }
    /// What the phone announces when it starts. Nothing, until the person chooses (AC-062-1).
    var announced: Set<Call> { didSet { defaults.set(announced.map(\.rawValue).sorted(), forKey: "announced") } }
    /// The recording of the adhan, or empty for the usual sound of the phone.
    var voice: String { didSet { defaults.set(voice, forKey: "voice") } }
    /// Minutes before each prayer that has a reminder.
    var leads: [Call: Int] {
        didSet {
            defaults.set(Dictionary(uniqueKeysWithValues: leads.map { ($0.key.rawValue, $0.value) }), forKey: "leads")
        }
    }

    @ObservationIgnored private let defaults: UserDefaults

    init(defaults: UserDefaults = Storage.defaults) {
        self.defaults = defaults
        defaults.register(defaults: [
            "readingSize": Double(Size.mushafReading), "tarawihSize": Double(Size.mushafTarawih), "speed": 4,
            "city": City.defaultCode, "reminderLead": 15, "startVerse": 1,
            "voice": AdhanVoice.choices.first?.id ?? "",
        ])
        welcomeSeen = defaults.bool(forKey: "welcomeSeen")
        theme = defaults.string(forKey: "theme").flatMap(Theme.init) ?? .dark
        readingSize = defaults.double(forKey: "readingSize").clamped(to: Self.readingSizes)
        tarawihSize = defaults.double(forKey: "tarawihSize").clamped(to: Self.tarawihSizes)
        advance = defaults.string(forKey: "advance").flatMap(Advance.init) ?? .tap
        placeAdvance = defaults.string(forKey: "placeAdvance").flatMap(Advance.init) ?? .voice
        speed = defaults.integer(forKey: "speed").clamped(to: Pace.speeds)
        startVerse = defaults.integer(forKey: "startVerse")
        guestCity = defaults.string(forKey: "city") ?? City.defaultCode
        announced = Set((defaults.stringArray(forKey: "announced") ?? []).compactMap(Call.init))
        voice = defaults.string(forKey: "voice") ?? ""
        if let saved = defaults.dictionary(forKey: "leads") as? [String: Int] {
            leads = Dictionary(
                uniqueKeysWithValues: saved.compactMap { key, lead in Call(rawValue: key).map { ($0, lead) } })
        } else {
            // An older version had one reminder, before Isha (AC-061-3).
            leads = defaults.bool(forKey: "reminder") ? [.isha: defaults.integer(forKey: "reminderLead")] : [:]
        }
    }
}

extension Comparable {
    func clamped(to range: ClosedRange<Self>) -> Self { min(max(self, range.lowerBound), range.upperBound) }
}
