import AnisCore
import SwiftUI

/// The sky of the app: flat layers, no gradient.
struct NightScene: View {
    var hasTown = true
    var hasStars = true
    @Environment(\.verticalSizeClass) private var height

    var body: some View {
        ZStack(alignment: .bottom) {
            Color(.anisSky)
            // Only near the top: a small dot beside Arabic letters would read as a part of them. A phone on its side has
            // no empty sky for them.
            if hasStars, height != .compact {
                Color.clear
                    .overlay(alignment: .top) { Image(.artStars).resizable().scaledToFill().frame(height: 200) }
                    .clipped()
            }
            if hasTown { NightTown() }
        }
        .ignoresSafeArea(edges: .horizontal)
        .accessibilityHidden(true)
    }
}

/// Puts the sky behind the content and the town under it. A phone on its side is too low for the town.
private struct AboveTown: ViewModifier {
    let hasStars: Bool
    @Environment(\.verticalSizeClass) private var height

    func body(content: Content) -> some View {
        let hasTown = height != .compact
        content
            .padding(.bottom, hasTown ? NightTown.height + Space.x3 : Space.x5)
            .background { NightScene(hasTown: hasTown, hasStars: hasStars) }
    }
}

extension View {
    func aboveTown(hasStars: Bool = true) -> some View { modifier(AboveTown(hasStars: hasStars)) }

    /// A screen that starts in the sky and ends on the ground, also when it is pulled beyond its ends.
    func skyScreen() -> some View {
        background {
            VStack(spacing: 0) {
                Color(.anisSky)
                Color(.anisBackground)
            }
            .ignoresSafeArea()
        }
        .navigationBarTitleDisplayMode(.inline)
        .toolbarBackground(Color(.anisSky), for: .navigationBar)
        .toolbarColorScheme(.dark, for: .navigationBar)
    }

    /// The part of a sky screen that lies on the ground.
    func ground() -> some View {
        frame(maxWidth: .infinity, alignment: .leading)
            .background { Color(.anisBackground).ignoresSafeArea(edges: .horizontal) }
    }
}

/// A town at night. Its ground has the colour of the screen, so the scene flows into it.
struct NightTown: View {
    static let height: CGFloat = 112

    var body: some View {
        ZStack(alignment: .bottom) {
            layer(.artHills).foregroundStyle(Color(.anisSkyShape)).padding(.bottom, Space.x5)
            layer(.artTown).foregroundStyle(Color(.anisBackground))
            layer(.artTownLights)
        }
        .frame(height: Self.height, alignment: .bottom)
        .environment(\.layoutDirection, .leftToRight)
        .accessibilityHidden(true)
    }

    private func layer(_ image: ImageResource) -> some View {
        Color.clear
            .frame(height: Self.height)
            .overlay(alignment: .bottom) {
                Image(image).renderingMode(image == .artTownLights ? .original : .template).resizable().scaledToFill()
            }
            .clipped()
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

    var body: some View {
        Circle()
            .fill(Color(.anisSkyLine))
            .overlay { LitMoon(phase: phase).fill(light) }
            .aspectRatio(1, contentMode: .fit)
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
