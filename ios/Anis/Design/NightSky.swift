import AnisCore
import SwiftUI

/// The sky of the app: flat layers, no gradient.
struct NightScene: View {
    var hasTown = true
    var hasStars = true

    var body: some View {
        ZStack(alignment: .bottom) {
            Color(.anisSky).ignoresSafeArea(edges: .horizontal)
            if hasStars { Stars(height: 200).frame(maxHeight: .infinity, alignment: .top) }
            if hasTown { NightTown() }
        }
        .accessibilityHidden(true)
    }
}

/// Puts the sky behind the content and the town under it. A low screen has no room for the town. Beside another part,
/// the sky fills the whole height.
private struct Sky: ViewModifier {
    let hasTown: Bool
    @Environment(\.pane) private var pane
    @State private var width: CGFloat = 0

    func body(content: Content) -> some View {
        let hasTown = hasTown && !pane.isShort
        content
            .frame(maxWidth: .infinity)
            .padding(.bottom, hasTown ? NightTown.height(for: width) + Space.x3 : Space.x5)
            .frame(minHeight: pane.isBeside ? pane.height : nil)
            .background { NightScene(hasTown: hasTown, hasStars: false) }
            // Also when the screen is pulled down.
            .background { Color(.anisSky).padding(.top, -Room.short).padding(.bottom, Space.x12) }
            // Also behind the bars under it.
            .background { if pane.isBeside, !hasTown { Color(.anisSky).padding([.bottom, .leading], -Room.short) } }
            .onGeometryChange(for: CGFloat.self) {
                $0.size.width
            } action: {
                width = $0
            }
    }
}

extension View {
    func onSky(hasTown: Bool = true) -> some View { modifier(Sky(hasTown: hasTown)) }

    /// A screen that starts in the sky and ends on the ground, also when it is pulled beyond its ends.
    func skyScreen() -> some View {
        background {
            GeometryReader { geometry in
                VStack(spacing: 0) {
                    Color(.anisSky).frame(height: geometry.safeAreaInsets.top)
                    Color(.anisBackground)
                }
                .ignoresSafeArea()
            }
        }
        .navigationBarTitleDisplayMode(.inline)
        .toolbarBackground(Color(.anisSky), for: .navigationBar)
        .toolbarColorScheme(.dark, for: .navigationBar)
    }

    /// The part of a sky screen that lies on the ground.
    func ground() -> some View { modifier(Ground()) }
}

private struct Ground: ViewModifier {
    @Environment(\.pane) private var pane

    func body(content: Content) -> some View {
        content
            .frame(maxWidth: Room.readable, alignment: .leading)
            .frame(maxWidth: .infinity, minHeight: pane.isBeside ? pane.height : nil, alignment: .top)
            .background { Color(.anisBackground).ignoresSafeArea(edges: [.horizontal, .bottom]) }
    }
}

/// Never behind text: a small dot beside Arabic letters would read as a part of them.
struct Stars: View {
    let height: CGFloat

    var body: some View { Scenery(image: .artStars, height: height, ratio: 2, isColoured: true) }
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

    /// Grows with the window, but never becomes the subject of the screen.
    static func height(for width: CGFloat) -> CGFloat { (width / ratio).clamped(to: 96...176) }

    var body: some View {
        let height = Self.height(for: width)
        ZStack(alignment: .bottom) {
            Scenery(image: .artHills, height: height, ratio: Self.ratio)
                .foregroundStyle(Color(.anisSkyShape))
                .padding(.bottom, height * 0.18)
            Scenery(image: .artTown, height: height, ratio: Self.ratio)
                .foregroundStyle(Color(.anisBackground))
            Scenery(image: .artTownLights, height: height, ratio: Self.ratio, isColoured: true)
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
    var dark = Color(.anisSkyLine)

    var body: some View {
        Circle()
            .fill(dark)
            .overlay { LitMoon(phase: phase).fill(light) }
            .aspectRatio(1, contentMode: .fit)
    }
}

/// The moon of one night on the background of a screen: a gold ring tonight, a broken outline when nothing was written.
/// A recited night gets its tick from the view around it, because the ring here is only blue.
struct NightMoon: View {
    let state: Schedule.State
    let phase: Double
    var ringsRecited = false

    @Environment(\.colorScheme) private var theme
    /// The number under it carries the meaning, so the drawing stops growing first.
    @ScaledMetric(relativeTo: .footnote) private var scaled: CGFloat = 26
    private var side: CGFloat { min(scaled, 40) }

    var body: some View {
        moon
            .frame(width: side, height: side)
            .padding(3)
            .overlay {
                switch state {
                case .next: Circle().strokeBorder(Color(.anisAccent), lineWidth: 2)
                case .recited where ringsRecited:
                    Circle().strokeBorder(Color(.anisPrimary), lineWidth: Stroke.control)
                default: EmptyView()
                }
            }
    }

    @ViewBuilder private var moon: some View {
        switch state {
        case .recited, .next, .later:
            if theme == .dark {
                MoonView(phase: phase, light: Color(.anisOnSkyMuted))
            } else {
                // The lit part is the pale one here too. On white, only a line keeps a full moon visible.
                MoonView(phase: phase, light: Color(.anisOutline), dark: Color(.anisOutlineStrong))
                    .overlay { Circle().strokeBorder(Color(.anisOutlineStrong), lineWidth: Stroke.hairline) }
            }
        case .missed, .free:
            Circle().strokeBorder(
                Color(.anisOutlineStrong), style: StrokeStyle(lineWidth: Stroke.control, dash: [3, 4]))
        }
    }
}

/// The large moon of tonight, with three seas.
struct TonightMoon: View {
    let phase: Double

    var body: some View {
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
