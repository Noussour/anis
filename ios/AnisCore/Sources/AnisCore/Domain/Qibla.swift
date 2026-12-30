import Foundation

/// Great-circle direction to the Kaaba, in degrees from true north.
public enum Qibla {
    private static let kaaba = (latitude: 21.4225241 * .pi / 180, longitude: 39.8261818)

    public static func trueBearing(latitude: Double, longitude: Double) -> Double {
        let phi = latitude * .pi / 180
        let delta = (kaaba.longitude - longitude) * .pi / 180
        let x = cos(phi) * tan(kaaba.latitude) - sin(phi) * cos(delta)
        let bearing = atan2(sin(delta), x) * 180 / .pi
        return bearing < 0 ? bearing + 360 : bearing
    }

    /// Where the ring of the compass goes so that `heading` is at the top, by the short way from where it is now. It is
    /// always `-heading`, give or take whole turns: adding the movements instead would keep any error forever.
    public static func ringAngle(heading: Double, from angle: Double?) -> Double {
        guard let angle else { return -heading }
        return angle + (-heading - angle).remainder(dividingBy: 360)
    }
}
