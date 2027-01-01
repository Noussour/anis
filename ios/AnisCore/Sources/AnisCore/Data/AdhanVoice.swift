import Foundation

/// A recording of the adhan that the app brings, from shared/adhan/manifest.json.
public struct AdhanVoice: Decodable, Equatable, Identifiable, Sendable {
    public let id: String
    public let arabic: String
    public let english: String
    /// True when it has the words that only the adhan of Fajr has.
    public let isForFajr: Bool
    public let licence: String
    private let page: URL

    /// Where the recording was published.
    public var site: String { page.host() ?? "" }
    /// The opening: the system refuses a notification sound longer than 30 seconds.
    public var file: String { "adhan_\(id).caf" }

    private enum CodingKeys: String, CodingKey {
        case id, licence, page
        case arabic = "ar"
        case english = "en"
        case isForFajr = "fajr"
    }

    private struct Manifest: Decodable { let voices: [AdhanVoice] }

    public static let all: [AdhanVoice] = (PrayerSpec.load("adhan") as Manifest).voices
    /// What the person chooses from.
    public static let choices = all.filter { !$0.isForFajr }

    /// The recording for the start of `call`. Nil for the usual sound of the phone: when the person chose it, with an
    /// empty `choice`, and at sunrise, which is not a prayer. Fajr always has its own, because its adhan has two more
    /// phrases. The first voice replaces one that left the app.
    public static func of(_ call: Call, choice: String) -> AdhanVoice? {
        if choice.isEmpty || call == .sunrise { return nil }
        if call == .fajr { return all.first(where: \.isForFajr) }
        return choices.first { $0.id == choice } ?? choices.first
    }
}
