import Foundation

/// Keeps the prayer that is not confirmed yet, so that closing the app loses at most the current rak'a (QR-007). Each
/// account has at most one, and nil is a guest. It is outside of the database because it changes during a prayer.
public struct PrayerDraftStore {
    private let defaults: UserDefaults

    public init(_ defaults: UserDefaults = .standard) {
        self.defaults = defaults
    }

    public func save(_ draft: PrayerDraft, of user: Int64?) {
        guard let data = try? JSONEncoder().encode(draft) else { return }
        defaults.set(data, forKey: key(user))
    }

    /// Nil when no prayer waits for a confirmation.
    public func read(of user: Int64?) -> PrayerDraft? {
        defaults.data(forKey: key(user)).flatMap { try? JSONDecoder().decode(PrayerDraft.self, from: $0) }
    }

    public func clear(of user: Int64?) {
        defaults.removeObject(forKey: key(user))
    }

    private func key(_ user: Int64?) -> String { "prayerDraft.\(user ?? 0)" }
}
