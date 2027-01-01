import Foundation

/// A recording of the adhan that the app brings, from shared/adhan/manifest.json, or one that the person added.
public struct AdhanVoice: Equatable, Identifiable, Sendable {
    /// Among the voices, the one that the person added.
    public static let own = "own"

    public let id: String
    public let arabic: String
    public let english: String
    /// When it was recorded and where it was published, as far as it is known. Empty for the person's own.
    public let source: String
    /// The opening: the system refuses a notification sound longer than 30 seconds.
    public let file: String

    /// A recording that the person added.
    public init(name: String, file: String) {
        id = Self.own
        arabic = name
        english = name
        source = ""
        self.file = file
    }

    private struct Manifest: Decodable { let voices: [AdhanVoice] }

    /// The recordings that the app brings. None has the words that only the adhan of Fajr has.
    public static let all: [AdhanVoice] = (PrayerSpec.load("adhan") as Manifest).voices

    /// The recording for the start of `call`. Nil for the usual sound of the phone: when the person chose it, with an
    /// empty `choice`, and at sunrise, which is not a prayer. The adhan of Fajr has two more phrases, so only the
    /// recording that the person added for it can announce it. The first voice replaces one that left the app.
    public static func of(_ call: Call, choice: String, own: AdhanVoice?, fajr: AdhanVoice?) -> AdhanVoice? {
        if call == .fajr { return fajr }
        if choice.isEmpty || call == .sunrise { return nil }
        if choice == Self.own, let own { return own }
        return all.first { $0.id == choice } ?? all.first
    }
}

extension AdhanVoice: Decodable {
    private enum CodingKeys: String, CodingKey { case id, ar, en, year, page }

    public init(from decoder: any Decoder) throws {
        let values = try decoder.container(keyedBy: CodingKeys.self)
        id = try values.decode(String.self, forKey: .id)
        arabic = try values.decode(String.self, forKey: .ar)
        english = try values.decode(String.self, forKey: .en)
        let site = try values.decode(URL.self, forKey: .page).host() ?? ""
        source = try "\(values.decode(String.self, forKey: .year)), \(site)"
        file = "adhan_\(id).caf"
    }
}
