import AnisCore
import SwiftUI

/// Turn the phone until the Kaaba reaches the mark at the top.
struct QiblaView: View {
    /// Above this error the dial would lie, so it is not shown.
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
        Group {
            if !compass.isAvailable {
                dial(bearing: bearing, heading: 0) {
                    Text("qibla.noCompass").anisText(.body)
                }
            } else if let magnetic = compass.heading, (0...Self.largestError).contains(compass.accuracy) {
                let heading = magnetic + city.declination
                dial(bearing: bearing, heading: heading) {
                    Instruction(turn: turn(bearing, heading), isAligned: isAligned)
                }
                .onChange(of: heading, initial: true) { align(turn(bearing, heading)) }
            } else {
                calibration(bearing: bearing)
            }
        }
        .foregroundStyle(Color(.anisOnSky))
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .background { if height == .compact { WideScene() } else { Color(.anisSky).ignoresSafeArea() } }
        .navigationTitle("qibla.title")
        .navigationBarTitleDisplayMode(.inline)
        .toolbarColorScheme(.dark, for: .navigationBar)
        .sensoryFeedback(trigger: isAligned) { _, isNow in isNow ? .alignment : nil }
        .onAppear { compass.start() }
        .onDisappear { compass.stop() }
        // Turning the device always moves the compass, also when the window keeps its size.
        .onChange(of: compass.heading, initial: true) { followInterface() }
    }

    private func dial(bearing: Double, heading: Double, @ViewBuilder words: () -> some View) -> some View {
        TwoPanes {
            DialRoom { QiblaDial(bearing: bearing, heading: heading, isAligned: isAligned) }
        } second: {
            WordsRoom {
                words()
                angle(bearing)
                if compass.accuracy > Self.roughError {
                    Text("qibla.rough \(Int(compass.accuracy.rounded()))")
                        .anisText(.label)
                        .foregroundStyle(Color(.anisOnSkyMuted))
                }
            }
        }
    }

    private func angle(_ bearing: Double) -> some View {
        Text("qibla.angle \(Int(bearing.rounded())) \(app.clock(preferences).city.name(in: locale))")
            .anisText(.label)
            .foregroundStyle(Color(.anisOnSkyMuted))
    }

    private func calibration(bearing: Double) -> some View {
        VStack(spacing: Space.x6) {
            Image(.iconFigureEight).resizable().scaledToFit().frame(width: 160).accessibilityHidden(true)
            Text("qibla.calibrate").anisText(.heading).multilineTextAlignment(.center)
            angle(bearing).multilineTextAlignment(.center)
        }
        .padding(Space.x8)
        .scrollsWhenShort()
    }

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

/// The ring turns with the phone. The Kaaba sits on it, at its direction from true north.
private struct QiblaDial: View {
    let bearing: Double
    let heading: Double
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
                    Image(.iconKaaba)
                        .resizable()
                        .foregroundStyle(isAligned ? Color(.anisOnSkyAccent) : Color(.anisOnSky))
                        .padding(13)
                        .frame(width: 60, height: 60)
                        .background(isAligned ? Color(.anisSkyAccent) : Color(.anisSkyShape), in: .circle)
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
        .onChange(of: heading) { old, new in
            withAnimation(reducesMotion ? nil : .easeOut(duration: Motion.quick.seconds)) {
                angle = turned - (new - old).remainder(dividingBy: 360)
            }
        }
    }

    private var turned: Double { angle ?? -heading }
}
