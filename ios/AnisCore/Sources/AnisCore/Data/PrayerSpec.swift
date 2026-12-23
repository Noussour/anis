import Foundation

/// The cities and the prayer time parameters of shared/spec. Both files are part of the app.
public enum PrayerSpec {
    public static let cities: [City] = load("cities")
    public static let method: PrayerMethod = load("prayer")

    public static func city(_ code: String) -> City {
        cities.first { $0.code == code } ?? cities.first { $0.code == City.defaultCode } ?? cities[0]
    }

    private static func load<Value: Decodable>(_ name: String) -> Value {
        guard let url = Bundle.module.url(forResource: name, withExtension: "json"),
            let value = try? JSONDecoder().decode(Value.self, from: Data(contentsOf: url))
        else { preconditionFailure("\(name).json is part of the app") }
        return value
    }
}
