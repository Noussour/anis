import Foundation

/// The cities and the prayer time parameters of shared/spec. The files are part of the app.
public enum PrayerSpec {
    /// The capitals of the wilayas.
    private static let algeria: [City] = (load("cities") as [Capital]).map(\.city)
    /// The rest of the world, the largest cities first. Read only when somebody needs it.
    private static let world: [City] = readWorld()
    private static let byCode = Dictionary(uniqueKeysWithValues: world.map { ($0.code, $0) })
    private static let parameters: Parameters = load("prayer")

    public static var cities: [City] { algeria + world }
    /// False until somebody compared the times with an official table.
    public static var isVerified: Bool { parameters.status == "verified" }

    public static func city(_ code: String) -> City {
        algeria.first { $0.code == code } ?? byCode[code] ?? algeria.first { $0.code == City.defaultCode } ?? algeria[0]
    }

    /// The method of the country of this city.
    public static func method(of city: City) -> PrayerMethod {
        let name = parameters.countries[city.country] ?? parameters.otherCountries
        guard let method = parameters.methods[name] else { preconditionFailure("prayer.json has no \(name)") }
        return method
    }

    /// `hanafi` is for the Asr of the Hanafi school, which is later.
    public static func clock(_ code: String, hanafi: Bool = false) -> PrayerClock {
        let city = city(code)
        var method = method(of: city)
        if hanafi { method.asrShadow = parameters.hanafiAsrShadow }
        return PrayerClock(city: city, method: method)
    }

    private struct Parameters: Decodable {
        let status, otherCountries: String
        let hanafiAsrShadow: Double
        let countries: [String: String]
        let methods: [String: PrayerMethod]
    }

    private struct Capital: Decodable {
        let code, ar, en: String
        let fr: String?
        let latitude, longitude, declination: Double

        var city: City {
            City(
                code: code, arabic: ar, english: en, french: fr ?? en, country: "DZ",
                timeZone: zone("Africa/Algiers", longitude), latitude: latitude, longitude: longitude,
                declination: declination)
        }
    }

    /// One city a line. An empty name is the same as the English one.
    private static func readWorld() -> [City] {
        guard let url = Bundle.module.url(forResource: "world", withExtension: "tsv"),
            let text = try? String(contentsOf: url, encoding: .utf8)
        else { preconditionFailure("world.tsv is part of the app") }
        var zones: [Substring: TimeZone] = [:]
        return text.split(separator: "\n").map { line in
            let parts = line.split(separator: "\t", omittingEmptySubsequences: false)
            guard parts.count == 9, let latitude = Double(parts[6]), let longitude = Double(parts[7]),
                let declination = Double(parts[8])
            else { preconditionFailure("world.tsv: \(line)") }
            let timeZone = zones[parts[5]] ?? zone(String(parts[5]), longitude)
            zones[parts[5]] = timeZone
            func name(_ part: Int) -> String { String(parts[part].isEmpty ? parts[1] : parts[part]) }
            return City(
                code: String(parts[0]), arabic: name(2), english: name(1), french: name(3), country: String(parts[4]),
                timeZone: timeZone, latitude: latitude, longitude: longitude, declination: declination)
        }
    }

    /// An old phone may not know a new zone. The sun then gives the hour, without summer time.
    private static func zone(_ name: String, _ longitude: Double) -> TimeZone {
        TimeZone(identifier: name) ?? TimeZone(secondsFromGMT: Int((longitude / 15).rounded()) * 3600) ?? .gmt
    }

    static func load<Value: Decodable>(_ name: String) -> Value {
        guard let url = Bundle.module.url(forResource: name, withExtension: "json"),
            let value = try? JSONDecoder().decode(Value.self, from: Data(contentsOf: url))
        else { preconditionFailure("\(name).json is part of the app") }
        return value
    }
}
