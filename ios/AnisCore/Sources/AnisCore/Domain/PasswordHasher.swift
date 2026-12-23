import CommonCrypto
import Foundation

/// PBKDF2-HMAC-SHA256. Slow on purpose: call it away from the main actor.
public enum PasswordHasher {
    public static let iterations = 600_000
    private static let keyLength = 32
    private static let saltLength = 16

    public static func newSalt() -> Data {
        var generator = SystemRandomNumberGenerator()
        return Data((0..<saltLength).map { _ in UInt8.random(in: .min ... .max, using: &generator) })
    }

    public static func hash(_ password: String, salt: Data, iterations: Int) -> Data {
        var key = [UInt8](repeating: 0, count: keyLength)
        let salt = [UInt8](salt)
        let status = CCKeyDerivationPBKDF(
            CCPBKDFAlgorithm(kCCPBKDF2), password, password.utf8.count, salt, salt.count,
            CCPseudoRandomAlgorithm(kCCPRFHmacAlgSHA256), UInt32(iterations), &key, key.count)
        precondition(status == kCCSuccess, "PBKDF2 failed with status \(status)")
        return Data(key)
    }

    public static func matches(_ password: String, salt: Data, iterations: Int, expected: Data) -> Bool {
        let actual = hash(password, salt: salt, iterations: iterations)
        guard actual.count == expected.count else { return false }
        return zip(actual, expected).reduce(UInt8(0)) { $0 | ($1.0 ^ $1.1) } == 0
    }
}
