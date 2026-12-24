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

    /// "84 – 106"
    func pages(_ night: Night, in locale: Locale) -> String {
        let first = firstPage(ofVerse: night.start + 1)
        let last = lastPage(ofVerse: night.end)
        let format = IntegerFormatStyle<Int>.number.locale(locale)
        // Digits have no direction, so Arabic needs the mark that keeps the first page on the right.
        let mark = locale.language.characterDirection == .rightToLeft ? "\u{200F}" : ""
        return first == last ? first.formatted(format) : "\(mark)\(first.formatted(format)) – \(last.formatted(format))"
    }
}

extension Day {
    static var today: Day { Day(.now, secondsFromUTC: TimeZone.current.secondsFromGMT()) }

    /// The evening of this night: after midnight it is still the one before.
    static var tonight: Day { Schedule.evening(at: .now, secondsFromUTC: TimeZone.current.secondsFromGMT()) }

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

/// Seconds as "1 h 20 min".
struct Countdown: View {
    let seconds: Double

    var body: some View {
        Text(
            Duration.seconds((max(seconds, 0) / 60).rounded(.up) * 60),
            format: .units(allowed: [.hours, .minutes], width: .abbreviated))
    }
}
