import AnisCore
import Foundation
import SwiftUI

/// How the app names verses, pages, dates and times.
extension Surah {
    func name(in locale: Locale) -> String {
        locale.language.languageCode == .arabic ? nameArabic : nameLatin
    }
}

extension MushafIndex {
    /// "An-Nisa 36", for the verse with this place in the mushaf.
    func name(ofVerse verse: Int, in locale: Locale) -> String {
        "\(surah(ofVerse: verse).name(in: locale)) \(number(ofVerse: verse).formatted(.number.locale(locale)))"
    }

    /// "An-Nisa 36 – 175" or "Al-Baqarah 253 – Al Imran 92".
    func range(_ night: Night, in locale: Locale) -> String {
        let first = name(ofVerse: night.start + 1, in: locale)
        let sameSurah = surah(ofVerse: night.start + 1) == surah(ofVerse: night.end)
        let last =
            sameSurah
            ? number(ofVerse: night.end).formatted(.number.locale(locale)) : name(ofVerse: night.end, in: locale)
        return night.start + 1 == night.end ? first : "\(first) – \(last)"
    }

    /// What the plan asks for each day or night, from one boundary to another.
    func pagesEach(from start: Int, to end: Int, parts: Int) -> Int {
        let pages = lastPage(ofVerse: end) - firstPage(ofVerse: start + 1) + 1
        return (pages + parts - 1) / parts
    }

    /// "84 – 106"
    func pages(_ night: Night, in locale: Locale) -> String {
        let first = firstPage(ofVerse: night.start + 1)
        let last = lastPage(ofVerse: night.end)
        return first == last ? first.formatted(.number.locale(locale)) : (first...last).text(in: locale)
    }
}

extension ClosedRange<Int> {
    /// Digits have no direction, so Arabic needs the mark that keeps the first number on the right.
    func text(in locale: Locale) -> String {
        let format = IntegerFormatStyle<Int>.number.locale(locale)
        let mark = locale.language.characterDirection == .rightToLeft ? "\u{200F}" : ""
        return "\(mark)\(lowerBound.formatted(format)) – \(upperBound.formatted(format))"
    }
}

/// How each kind of khatma speaks: a daily one has days that are read, not nights that are prayed.
extension KhatmaKind {
    static var usualToday: KhatmaKind { usual(on: .today) }

    /// The date of now. After midnight, the night of tarawih is still the one before.
    var today: Day { day(at: .now, secondsFromUTC: TimeZone.current.secondsFromGMT()) }

    var name: LocalizedStringKey { self == .daily ? "khatma.kind.daily" : "khatma.kind.tarawih" }
    var icon: ImageResource { self == .daily ? .iconQuran : .iconArch }
    var defaultName: String { String(localized: self == .daily ? "khatma.defaultName.daily" : "khatma.defaultName") }
    /// The one button that starts.
    var start: LocalizedStringKey { self == .daily ? "home.read" : "home.pray" }

    func part(_ number: Int) -> LocalizedStringKey {
        self == .daily ? "day.number \(number)" : "night.number \(number)"
    }

    func pagesEach(_ pages: Int) -> LocalizedStringKey {
        self == .daily ? "khatma.pagesEachDay \(pages)" : "khatma.pagesEachNight \(pages)"
    }

    func name(of state: Schedule.State) -> LocalizedStringResource {
        switch state {
        case .recited: "night.state.recited"
        case .missed: "night.state.missed"
        case .next: self == .daily ? "day.state.next" : "night.state.next"
        case .later: "night.state.later"
        case .free: "night.state.free"
        }
    }
}

extension Day {
    static var today: Day { Day(.now, secondsFromUTC: TimeZone.current.secondsFromGMT()) }

    /// Dates are stored without a time zone, so they are written in UTC.
    func formatted(_ style: Date.FormatStyle, in locale: Locale) -> String {
        var style = style.locale(locale)
        style.timeZone = .gmt
        return startInUTC.formatted(style)
    }
}

extension Problem {
    var text: LocalizedStringResource {
        switch self {
        case .required: "problem.required"
        case .tooLong: "problem.tooLong"
        case .badEmail: "problem.badEmail"
        case .shortPassword: "problem.shortPassword"
        case .differentPasswords: "problem.differentPasswords"
        case .emailTaken: "problem.emailTaken"
        case .wrongPassword: "problem.wrongPassword"
        case .nightsAlreadyRecited: "problem.nightsAlreadyRecited"
        case .rangeAlreadyRecited: "problem.rangeAlreadyRecited"
        case .emptyRange: "problem.emptyRange"
        // The controls of the iPhone app cannot produce these values.
        case .badNights, .badRakaat, .badVerse, .beforeNightStart, .afterLimit, .badMinutes: "problem.required"
        }
    }
}

/// "28 min ago" or "In 51 min" (FR-064).
extension PrayerClock.Start {
    /// In the first minute of a prayer, the word is "Now".
    func since(_ now: Date, in locale: Locale) -> Text {
        let minutes = minutes(since: now)
        return minutes == 0 ? Text("prayers.now") : Text("prayers.since \(PrayerClock.duration(minutes, in: locale))")
    }

    func until(_ now: Date, in locale: Locale) -> Text {
        Text("prayers.in \(PrayerClock.duration(minutes(until: now), in: locale))")
    }
}

extension PrayerClock {
    /// "1 hr, 20 min"
    static func duration(_ minutes: Int, in locale: Locale) -> String {
        Duration.seconds(minutes * 60)
            .formatted(.units(allowed: [.hours, .minutes], width: .abbreviated).locale(locale))
    }
}

extension Call {
    var name: LocalizedStringResource {
        switch self {
        case .fajr: "prayer.fajr"
        case .sunrise: "prayer.sunrise"
        case .dhuhr: "prayer.dhuhr"
        case .jumuah: "prayer.jumuah"
        case .asr: "prayer.asr"
        case .maghrib: "prayer.maghrib"
        case .isha: "prayer.isha"
        }
    }
}

/// Seconds as "1 h 20 min".
struct Countdown: View {
    let seconds: Double

    var body: some View {
        Text(
            Duration.seconds((max(seconds, 0) / 60).rounded(.up) * 60),
            format: .units(allowed: [.hours, .minutes], width: .abbreviated))
    }
}
