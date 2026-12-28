import CoreLocation
import Observation

/// The magnetic compass. It needs no location: the city gives the correction to true north.
@Observable
final class Compass: NSObject {
    /// Degrees from magnetic north, or nil before the first reading.
    private(set) var heading: Double?
    /// Largest error in degrees. Negative when the reading is not valid.
    private(set) var accuracy = -1.0
    let isAvailable: Bool

    @ObservationIgnored private let manager = CLLocationManager()

    override init() {
        #if DEBUG
            // The Simulator has no compass: launch with `-debugHeading 90 -debugHeadingError 40` to see the screen.
            let debugHeading = UserDefaults.standard.string(forKey: "debugHeading").flatMap(Double.init)
            isAvailable = CLLocationManager.headingAvailable() || debugHeading != nil
            super.init()
            if let debugHeading {
                let debugError = UserDefaults.standard.string(forKey: "debugHeadingError").flatMap(Double.init)
                (heading, accuracy) = (debugHeading, debugError ?? 5)
            }
        #else
            isAvailable = CLLocationManager.headingAvailable()
            super.init()
        #endif
        manager.delegate = self
        manager.headingFilter = 1
    }

    func start() {
        if CLLocationManager.headingAvailable() { manager.startUpdatingHeading() }
    }

    func stop() { manager.stopUpdatingHeading() }

    /// The top of the interface, so that the compass also works when the phone is turned.
    func setOrientation(_ orientation: CLDeviceOrientation) { manager.headingOrientation = orientation }
}

extension Compass: @MainActor CLLocationManagerDelegate {
    func locationManager(_ manager: CLLocationManager, didUpdateHeading newHeading: CLHeading) {
        (heading, accuracy) = (newHeading.magneticHeading, newHeading.headingAccuracy)
    }

    func locationManagerShouldDisplayHeadingCalibration(_ manager: CLLocationManager) -> Bool { true }
}
