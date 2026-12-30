import AnisCore
import SwiftUI

/// Turn the phone until the Kaaba reaches the mark at the top.
struct QiblaView: View {
    /// Above this error the words ask to move the phone and never say that the qibla is ahead.
    private static let largestError = 35.0
    /// Above this error the screen says how wrong the compass may be.
    private static let roughError = 20.0

    @Environment(AppModel.self) private var app
    @Environment(Preferences.self) private var preferences
    @Environment(\.locale) private var locale
    @Environment(\.verticalSizeClass) private var height
    @State private var compass = Compass()
    @State private var isAligned = false

    var body: some View {
        let city = app.clock(preferences).city
        let bearing = Qibla.trueBearing(latitude: city.latitude, longitude: city.longitude)
        GeometryReader { window in
            Group {
                if !compass.isAvailable {
                    dial(bearing: bearing, heading: 0) {
                        Text("qibla.noCompass").anisText(.body)
                    }
                } else {
                    let heading = (compass.heading ?? 0) + city.declination
                    dial(bearing: bearing, heading: heading) {
                        if isExact {
                            Instruction(turn: turn(bearing, heading), isAligned: isAligned)
                        } else {
                            Text("qibla.calibrate").anisText(.title)
                        }
                    }
                    .onChange(of: heading, initial: true) { align(turn(bearing, heading)) }
                }
            }
            // Upright, the town stands under the words.
            .padding(.bottom, height == .compact ? 0 : WideScene.townHeight(in: window))
        }
        .foregroundStyle(Color(.anisOnSky))
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .background { WideScene() }
        .navigationTitle("qibla.title")
        .navigationBarTitleDisplayMode(.inline)
        .toolbarColorScheme(.dark, for: .navigationBar)
        .sensoryFeedback(trigger: isAligned) { _, isNow in isNow && isExact ? .alignment : nil }
        .onAppear { compass.start() }
        .onDisappear { compass.stop() }
        // Turning the device always moves the compass, also when the window keeps its size.
        .onChange(of: compass.heading, initial: true) { followInterface() }
    }

    private func dial(bearing: Double, heading: Double, @ViewBuilder words: () -> some View) -> some View {
        TwoPanes {
            DialRoom {
                QiblaDial(
                    bearing: bearing, heading: heading, error: compass.isAvailable ? max(compass.accuracy, 0) : 0,
                    isAligned: isAligned)
            }
        } second: {
            WordsRoom {
                words()
                Text("qibla.angle \(Int(bearing.rounded())) \(app.clock(preferences).city.name(in: locale))")
                    .anisText(.label)
                    .foregroundStyle(Color(.anisOnSkyMuted))
                if compass.accuracy > Self.roughError {
                    Text("qibla.rough \(Int(compass.accuracy.rounded()))")
                        .anisText(.label)
                        .foregroundStyle(Color(.anisOnSkyMuted))
                }
            }
        }
    }

    private var isExact: Bool { compass.heading != nil && (0...Self.largestError).contains(compass.accuracy) }

    /// Degrees to turn, from -180 (left) to 180 (right).
    private func turn(_ bearing: Double, _ heading: Double) -> Double {
        (bearing - heading).remainder(dividingBy: 360)
    }

    /// Enters at 4 degrees and leaves at 7, so that a hand that shakes does not make it blink.
    private func align(_ turn: Double) { isAligned = abs(turn) <= (isAligned ? 7 : 4) }

    private func followInterface() {
        let scene = UIApplication.shared.connectedScenes.compactMap { $0 as? UIWindowScene }.first
        // An interface turned to the left is a device turned to the right.
        switch scene?.effectiveGeometry.interfaceOrientation {
        case .landscapeLeft: compass.setOrientation(.landscapeRight)
        case .landscapeRight: compass.setOrientation(.landscapeLeft)
        case .portraitUpsideDown: compass.setOrientation(.portraitUpsideDown)
        default: compass.setOrientation(.portrait)
        }
    }
}

/// The dial, as large as its part of the screen allows.
private struct DialRoom<Content: View>: View {
    @ViewBuilder let dial: Content
    @Environment(\.pane) private var pane

    var body: some View {
        let height = pane.height ?? 0
        let isAlone = pane.isBeside || pane.isShort
        dial
            .frame(maxWidth: (isAlone ? height - 2 * Space.x5 : height * 0.55).clamped(to: 160...480))
            .frame(maxWidth: .infinity, minHeight: isAlone ? height : height * 0.68)
            .padding(.horizontal, Space.x5)
    }
}

private struct WordsRoom<Content: View>: View {
    @ViewBuilder let words: Content
    @Environment(\.pane) private var pane

    var body: some View {
        VStack(spacing: Space.x2) { words }
            .multilineTextAlignment(.center)
            .padding(.horizontal, Space.x8)
            .padding(.bottom, Space.x5)
            .frame(maxWidth: .infinity, minHeight: pane.isBeside || pane.isShort ? pane.height : nil)
    }
}

private struct Instruction: View {
    let turn: Double
    let isAligned: Bool

    var body: some View {
        let degrees = Int(abs(turn).rounded())
        Group {
            if isAligned {
                Text("qibla.ahead")
            } else if turn > 0 {
                Text("qibla.right \(degrees)")
            } else {
                Text("qibla.left \(degrees)")
            }
        }
        .anisText(.title)
        .contentTransition(.numericText())
    }
}

/// The ring turns with the phone. The Kaaba sits on it, at its direction from true north. The band around it is as wide
/// as the error of the compass.
private struct QiblaDial: View {
    let bearing: Double
    let heading: Double
    /// In degrees. 0 when nobody knows.
    let error: Double
    let isAligned: Bool

    /// Follows the heading without going around when it passes north.
    @State private var angle: Double?
    @Environment(\.accessibilityReduceMotion) private var reducesMotion

    var body: some View {
        GeometryReader { geometry in
            let side = min(geometry.size.width, geometry.size.height)
            let radius = side / 2 - 34
            ZStack {
                Circle().stroke(Color(.anisSkyLine), lineWidth: 2).padding(34)
                ZStack {
                    ForEach(0..<36, id: \.self) { tick in
                        Capsule()
                            .fill(Color(.anisSkyLine))
                            .frame(width: 2, height: tick.isMultiple(of: 9) ? 16 : 8)
                            .offset(y: -radius + 14)
                            .rotationEffect(.degrees(Double(tick) * 10))
                    }
                    Text("qibla.north")
                        .anisText(.label)
                        .foregroundStyle(Color(.anisOnSkyMuted))
                        .rotationEffect(.degrees(-turned))
                        .offset(y: -radius + 40)
                    Circle()
                        .trim(from: 0, to: min(error / 180, 1))
                        .stroke(
                            Color(.anisSkyAccent),
                            style: StrokeStyle(lineWidth: 6, lineCap: .round)
                        )
                        .rotationEffect(.degrees(bearing - 90 - min(error, 180)))
                        .padding(34)
                        .opacity(error > 0 ? 1 : 0)
                    Image(.iconKaaba)
                        .resizable()
                        .foregroundStyle(Color(.anisOnSkyAccent))
                        .padding(13)
                        .frame(width: 60, height: 60)
                        .background(Color(.anisSkyAccent), in: .circle)
                        .rotationEffect(.degrees(-bearing - turned))
                        .offset(y: -radius)
                        .rotationEffect(.degrees(bearing))
                }
                .rotationEffect(.degrees(turned))
                Arch()
                    .fill(isAligned ? Color(.anisSkyAccent) : Color(.anisSkyShape))
                    .frame(width: side * 0.24, height: side * 0.32)
                Circle()
                    .trim(from: 0, to: 0.06)
                    .stroke(
                        isAligned ? Color(.anisSkyAccent) : Color(.anisOnSky),
                        style: StrokeStyle(lineWidth: 5, lineCap: .round)
                    )
                    .rotationEffect(.degrees(-90 - 10.8))
                    .padding(1)
            }
            .frame(width: side, height: side)
            .position(x: geometry.size.width / 2, y: geometry.size.height / 2)
        }
        .aspectRatio(1, contentMode: .fit)
        .environment(\.layoutDirection, .leftToRight)
        .accessibilityHidden(true)
        .animation(reducesMotion ? nil : .easeOut(duration: Motion.calm.seconds), value: error)
        .onChange(of: heading, initial: true) { _, new in
            // The ring starts in its place, and only then glides.
            withAnimation(reducesMotion || angle == nil ? nil : .easeOut(duration: Motion.quick.seconds)) {
                angle = Qibla.ringAngle(heading: new, from: angle)
            }
        }
    }

    private var turned: Double { angle ?? -heading }
}
