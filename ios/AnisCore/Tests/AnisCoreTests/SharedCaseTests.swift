import Foundation
import Testing

@testable import AnisCore

struct SharedCaseTests {
    struct SearchCase: Decodable, Sendable {
        let input, output: String
    }

    @Test(arguments: try Shared.fixture("search", as: [SearchCase].self))
    func normalizesSearchText(_ expected: SearchCase) {
        #expect(SearchText.normalize(expected.input) == expected.output)
    }

    struct QiblaFixture: Decodable {
        struct Case: Decodable {
            let city: String
            let latitude, longitude, trueBearing: Double
        }
        let toleranceDegrees: Double
        let cases: [Case]
    }

    @Test func pointsToTheKaaba() throws {
        let fixture: QiblaFixture = try Shared.fixture("qibla")
        for expected in fixture.cases {
            let bearing = Qibla.trueBearing(latitude: expected.latitude, longitude: expected.longitude)
            #expect(abs(bearing - expected.trueBearing) <= fixture.toleranceDegrees, "\(expected.city)")
        }
    }

    /// The Kaaba is at the top exactly when the person faces it, whatever the compass said before.
    @Test func theRingAlwaysAgreesWithTheCompass() {
        var angle: Double?
        for heading in [2.2, 202, 207, 262, 352, 12, 105, 285, 104.9, -3, 361] {
            let next = Qibla.ringAngle(heading: heading, from: angle)
            #expect(abs((next + heading).remainder(dividingBy: 360)) < 1e-9)
            if let angle { #expect(abs(next - angle) <= 180 + 1e-9) }
            angle = next
        }
        #expect(Qibla.ringAngle(heading: 90, from: 45) == -90)  // A wrong place does not last.
    }

    struct PasswordFixture: Decodable {
        let password, saltHex, keyHex: String
        let iterations: Int
    }

    @Test func hashesPasswordsLikeAndroid() throws {
        let fixture: PasswordFixture = try Shared.fixture("password")
        let salt = Data(hex: fixture.saltHex)
        let key = Data(hex: fixture.keyHex)
        #expect(PasswordHasher.hash(fixture.password, salt: salt, iterations: fixture.iterations) == key)
        #expect(PasswordHasher.matches(fixture.password, salt: salt, iterations: fixture.iterations, expected: key))
        #expect(!PasswordHasher.matches("wrong", salt: salt, iterations: fixture.iterations, expected: key))
    }
}

extension Data {
    fileprivate init(hex: String) {
        self.init(
            stride(from: 0, to: hex.count, by: 2).map { offset in
                let start = hex.index(hex.startIndex, offsetBy: offset)
                return UInt8(hex[start..<hex.index(start, offsetBy: 2)], radix: 16)!
            })
    }
}
