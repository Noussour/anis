/// How the sky of home looks in the time of a prayer. It never tells the exact time.
public enum SkyHour: Sendable {
    case dawn, day, dusk, night

    /// `prayer` is nil between sunrise and Dhuhr, see `PrayerClock.current`.
    public init(_ prayer: Prayer?) {
        self =
            switch prayer {
            case .fajr: .dawn
            case nil, .sunrise, .dhuhr, .asr: .day
            case .maghrib: .dusk
            case .isha: .night
            }
    }
}
