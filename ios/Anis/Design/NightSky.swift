import AnisCore
import SwiftUI

extension EnvironmentValues {
    /// Night everywhere, except on home.
    @Entry var skyHour = SkyHour.night
}

/// The colours of one sky.
extension SkyHour {
    fileprivate var sky: Color {
        switch self {
        case .dawn: Color(.anisSkyDawn)
        case .day: Color(.anisSkyDay)
        case .dusk: Color(.anisSkyDusk)
        case .night: Color(.anisSky)
        }
    }

    fileprivate var shape: Color {
        switch self {
        case .dawn: Color(.anisSkyDawnShape)
        case .day: Color(.anisSkyDayShape)
        case .dusk: Color(.anisSkyDuskShape)
        case .night: Color(.anisSkyShape)
        }
    }

    /// The light over the hills.
    fileprivate var glow: Color? {
        switch self {
        case .dawn: Color(.anisSkyDawnGlow)
        case .day: Color(.anisSkyDayGlow)
        case .dusk: Color(.anisSkyDuskGlow)
        case .night: nil
        }
    }

    /// The dark part of the moon.
    fileprivate var line: Color {
        switch self {
        case .dawn: Color(.anisSkyDawnLine)
        case .dusk: Color(.anisSkyDuskLine)
        case .day, .night: Color(.anisSkyLine)
        }
    }

    fileprivate var stars: Double {
        switch self {
        case .dawn: 0.45
        case .day: 0
        case .dusk: 0.3
        case .night: 1
        }
    }
}

/// The sky of the app: flat layers, no gradient.
private struct NightScene: View {
    let hasTown: Bool
    @Environment(\.skyHour) private var hour

    var body: some View {
        ZStack(alignment: .bottom) {
            hour.sky.ignoresSafeArea(edges: .horizontal)
            if hasTown { NightTown() }
        }
        .accessibilityHidden(true)
    }
}

/// The night behind a whole window: the sky, and one town from side to side. The town stands on the ground that lies
/// behind the bars at the bottom.
struct WideScene: View {
    @Environment(\.layoutDirection) private var direction
    @Environment(\.skyHour) private var hour

    /// Low enough to leave the sky to the content. Bars that come and go do not change it.
    static func townHeight(in window: GeometryProxy) -> CGFloat {
        let insets = window.safeAreaInsets
        return ((window.size.height + insets.top + insets.bottom) * 0.2).clamped(to: 64...176)
    }

    var body: some View {
        GeometryReader { geometry in
            let town = Self.townHeight(in: geometry)
            VStack(spacing: 0) {
                hour.sky
                ZStack(alignment: .bottom) {
                    Hills(height: town)
                    Scenery(image: .artTownWide, height: town, ratio: 8).foregroundStyle(Color(.anisSkyGround))
                    Scenery(image: .artTownWideLights, height: town, ratio: 8, isColoured: hour != .day)
                        .foregroundStyle(hour.shape)
                }
                .background(hour.sky)
                // The mosque is on the side of the first part, where nothing hides it.
                .scaleEffect(x: direction == .rightToLeft ? -1 : 1)
                Color(.anisSkyGround).frame(height: geometry.safeAreaInsets.bottom)
            }
            .ignoresSafeArea()
        }
        .ignoresSafeArea(.keyboard)
        .accessibilityHidden(true)
    }
}

/// Puts the sky behind the content and the town under it. A low screen has no room for the town.
private struct Sky: ViewModifier {
    let hasTown: Bool
    @Environment(\.pane) private var pane
    @State private var width: CGFloat = 0

    func body(content: Content) -> some View {
        if pane.isBeside {
            // The scene is behind the whole window. The content stands above its town when there is room.
            content
                .frame(maxWidth: .infinity)
                .padding(.vertical, Space.x2)
                .frame(minHeight: max(0, (pane.height ?? 0) - pane.town))
        } else {
            let hasTown = hasTown && !pane.isShort
            content
                .frame(maxWidth: .infinity)
                .padding(.bottom, hasTown ? NightTown.height(for: width) + Space.x3 : Space.x5)
                .background { NightScene(hasTown: hasTown) }
                .onGeometryChange(for: CGFloat.self) {
                    $0.size.width
                } action: {
                    width = $0
                }
        }
    }
}

extension View {
    func onSky(hasTown: Bool = true) -> some View { modifier(Sky(hasTown: hasTown)) }

    /// A screen that starts in the sky and ends on the ground, also when it is pulled beyond its ends.
    func skyScreen() -> some View { modifier(SkyScreen()) }

    /// The bar at the top of a sky.
    func skyBar() -> some View { modifier(SkyBar()) }

    /// The part of a sky screen that lies on the ground.
    func ground() -> some View { modifier(Ground()) }
}

private struct SkyScreen: ViewModifier {
    @Environment(\.skyHour) private var hour

    func body(content: Content) -> some View {
        content
            .background {
                VStack(spacing: 0) {
                    hour.sky
                    Color(.anisBackground)
                }
                .ignoresSafeArea()
            }
            .skyBar()
    }
}

private struct SkyBar: ViewModifier {
    @Environment(\.skyHour) private var hour

    func body(content: Content) -> some View {
        content
            .navigationBarTitleDisplayMode(.inline)
            .toolbarBackground(hour.sky, for: .navigationBar)
            .toolbarColorScheme(.dark, for: .navigationBar)
    }
}

private struct Ground: ViewModifier {
    @Environment(\.pane) private var pane

    func body(content: Content) -> some View {
        content
            .frame(maxWidth: Room.readable, alignment: .leading)
            .frame(maxWidth: .infinity, alignment: .top)
            .background { if !pane.isBeside { Color(.anisBackground).ignoresSafeArea(edges: [.horizontal, .bottom]) } }
    }
}

extension View {
    /// Stars around a picture, as wide as its part of the scene.
    func starry(_ height: CGFloat) -> some View {
        frame(maxWidth: .infinity)
            .background(alignment: .bottom) { Stars(height: height).padding(.horizontal, Space.x4).clipped() }
    }
}

/// Never behind text: a small dot beside Arabic letters would read as a part of them.
struct Stars: View {
    let height: CGFloat
    @Environment(\.skyHour) private var hour

    var body: some View {
        Scenery(image: .artStars, height: height, ratio: 2, isColoured: true).opacity(hour.stars)
    }
}

/// The hills behind a town, and the light over them.
private struct Hills: View {
    let height: CGFloat
    @Environment(\.skyHour) private var hour

    var body: some View {
        ZStack(alignment: .bottom) {
            if let glow = hour.glow {
                Scenery(image: .artHills, height: height, ratio: 4)
                    .foregroundStyle(glow)
                    .padding(.bottom, height * 0.36)
            }
            Scenery(image: .artHills, height: height, ratio: 4)
                .foregroundStyle(hour.shape)
                .padding(.bottom, height * 0.18)
        }
    }
}

/// A drawing in the middle. It goes on at both sides, also under a sidebar or a notch, mirrored so that the ends meet.
private struct Scenery: View {
    let image: ImageResource
    let height: CGFloat
    /// Width for a height of 1.
    let ratio: CGFloat
    /// Has its own colours, instead of the colour of the scene.
    var isColoured = false

    var body: some View {
        Color.clear
            .frame(height: height)
            .overlay {
                HStack(spacing: 0) {
                    ForEach(-2...2, id: \.self) { place in
                        Image(image)
                            .renderingMode(isColoured ? .original : .template)
                            .resizable()
                            .frame(width: height * ratio, height: height)
                            .scaleEffect(x: place.isMultiple(of: 2) ? 1 : -1)
                    }
                }
                .fixedSize()
            }
            .environment(\.layoutDirection, .leftToRight)
            .accessibilityHidden(true)
    }
}

/// A town at night. Its ground has the colour of the screen, so the scene flows into it.
struct NightTown: View {
    /// Width of the drawing for a height of 1.
    private static let ratio: CGFloat = 4

    @State private var width: CGFloat = 0
    @Environment(\.skyHour) private var hour

    /// Grows with the window, but never becomes the subject of the screen.
    static func height(for width: CGFloat) -> CGFloat { (width / ratio).clamped(to: 112...176) }

    var body: some View {
        let height = Self.height(for: width)
        ZStack(alignment: .bottom) {
            Hills(height: height)
            Scenery(image: .artTown, height: height, ratio: Self.ratio)
                .foregroundStyle(Color(.anisBackground))
            // By day, the windows show the hills behind them.
            Scenery(image: .artTownLights, height: height, ratio: Self.ratio, isColoured: hour != .day)
                .foregroundStyle(hour.shape)
        }
        .onGeometryChange(for: CGFloat.self) {
            $0.size.width
        } action: {
            width = $0
        }
        .accessibilityHidden(true)
    }
}

/// The lit part of the moon, as seen in the evening from North Africa. It is a real object, so Arabic does not mirror
/// it.
nonisolated struct LitMoon: Shape {
    /// Degrees: 0 new, 90 first quarter, 180 full, 270 last quarter.
    let phase: Double

    var layoutDirectionBehavior: LayoutDirectionBehavior { .fixed }

    func path(in rect: CGRect) -> Path {
        let radius = min(rect.width, rect.height) / 2
        let edge = cos(phase * .pi / 180)
        let isGrowing = phase < 180
        // The crescent leans: a growing moon is lit from the lower right, a shrinking one from the lower left.
        let turn = (isGrowing ? 1.0 : -1.0) * 35 * .pi / 180
        func point(_ across: Double, _ angle: Double) -> CGPoint {
            let (x, y) = (across * cos(angle), sin(angle))
            return CGPoint(
                x: rect.midX + radius * (x * cos(turn) - y * sin(turn)),
                y: rect.midY + radius * (x * sin(turn) + y * cos(turn)))
        }
        let angles = stride(from: -90.0, through: 90, by: 3).map { $0 * .pi / 180 }
        return Path { path in
            path.addLines(angles.map { point(isGrowing ? 1 : -1, $0) })
            path.addLines(angles.reversed().map { point(isGrowing ? edge : -edge, $0) })
            path.closeSubpath()
        }
    }
}

struct MoonView: View {
    let phase: Double
    var light = Color(.anisOnSky)
    @Environment(\.skyHour) private var hour

    var body: some View {
        Circle()
            .fill(hour.line)
            .overlay { LitMoon(phase: phase).fill(light) }
            .aspectRatio(1, contentMode: .fit)
    }
}

/// The large moon of tonight, with three seas. In a day sky, the sun.
struct TonightMoon: View {
    let phase: Double
    @Environment(\.skyHour) private var hour

    var body: some View {
        if hour == .day {
            Circle().fill(Color(.anisSkyDaySun)).aspectRatio(1, contentMode: .fit).accessibilityHidden(true)
        } else {
            moon
        }
    }

    private var moon: some View {
        MoonView(phase: phase)
            .overlay {
                GeometryReader { geometry in
                    let side = geometry.size.width
                    ForEach([[0.62, 0.34, 0.17], [0.42, 0.62, 0.22], [0.7, 0.68, 0.11]], id: \.self) { sea in
                        Circle()
                            .fill(Color(.anisSkyLine).opacity(0.22))
                            .frame(width: side * sea[2])
                            .position(x: side * sea[0], y: side * sea[1])
                    }
                }
            }
            .environment(\.layoutDirection, .leftToRight)
            .accessibilityHidden(true)
    }
}
