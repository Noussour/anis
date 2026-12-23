import Foundation

/// The moon of one evening, to draw it. Same formula as shared/reference/moon.py, from Jean Meeus, Astronomical
/// Algorithms. shared/fixtures/moon.json proves it.
public struct Moon: Equatable, Sendable {
    /// From 1970-01-01 to 2000-01-01 12:00, at 19:00 UTC, about Isha in Algeria.
    private static let offset = 19.0 / 24 - 10_957.5

    /// Degrees from 0 to 360: 0 is new, 90 first quarter, 180 full, 270 last quarter.
    public let phase: Double

    public init(evening day: Day) {
        let centuries = (Double(day.number) + Self.offset) / 36_525
        let elongation = 297.8501921 + 445_267.1114034 * centuries
        let sun = 357.5291092 + 35_999.0502909 * centuries
        let moon = 134.9633964 + 477_198.8675055 * centuries
        func sine(_ angle: Double) -> Double { sin(angle.radians) }
        // One step at a time: the compiler is slow on a long sum.
        var phase = elongation + 6.289 * sine(moon) - 2.100 * sine(sun)
        phase += 1.274 * sine(2 * elongation - moon) + 0.658 * sine(2 * elongation)
        phase += 0.214 * sine(2 * moon) + 0.110 * sine(elongation)
        self.phase = phase.wrapped(by: 360)
    }

    /// Before the full moon.
    public var isGrowing: Bool { phase < 180 }
    /// Part of the disc that is lit, from 0 to 1.
    public var lit: Double { (1 - cos(phase.radians)) / 2 }
}
