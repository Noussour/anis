import SwiftUI

extension View {
    /// Interface text. Scales with the person's text size. Never use it for Quran text.
    func anisText(_ style: TypeStyle) -> some View {
        font(.custom(style.fontName, size: style.size, relativeTo: style.reference))
            .lineSpacing(max(0, style.line - style.size * 1.25))
    }
}

extension TypeStyle {
    fileprivate var reference: Font.TextStyle {
        switch self {
        case .display: .largeTitle
        case .title: .title
        case .heading: .title3
        case .body: .body
        case .label: .callout
        case .caption: .footnote
        }
    }
}

extension Duration {
    var seconds: Double { Double(components.seconds) + Double(components.attoseconds) / 1e18 }
}

/// The one warm action of a screen.
struct AccentButtonStyle: ButtonStyle {
    func makeBody(configuration: Configuration) -> some View {
        configuration.label
            .anisText(.heading)
            .foregroundStyle(Color(.anisOnAccent))
            .frame(maxWidth: .infinity, minHeight: Size.touch + Space.x2)
            .background(Color(.anisAccent), in: .capsule)
            .opacity(configuration.isPressed ? 0.8 : 1)
            .contentShape(.capsule)
    }
}

extension ButtonStyle where Self == AccentButtonStyle {
    static var accent: AccentButtonStyle { AccentButtonStyle() }
}

/// Eight-point star, the frame used around night, surah and verse numbers.
nonisolated struct EightPointStar: InsettableShape {
    var inset: CGFloat = 0

    func path(in rect: CGRect) -> Path {
        let radius = min(rect.width, rect.height) / 2 - inset
        let inner = radius * cos(.pi / 4) / cos(.pi / 8)
        return Path { path in
            for index in 0..<16 {
                let angle = Double(index) * .pi / 8 - .pi / 2
                let length = index.isMultiple(of: 2) ? radius : inner
                let point = CGPoint(x: rect.midX + length * cos(angle), y: rect.midY + length * sin(angle))
                index == 0 ? path.move(to: point) : path.addLine(to: point)
            }
            path.closeSubpath()
        }
    }

    func inset(by amount: CGFloat) -> EightPointStar {
        EightPointStar(inset: inset + amount)
    }
}

struct StarBadge: View {
    let number: Int
    @ScaledMetric(relativeTo: .footnote) private var side: CGFloat = 44

    var body: some View {
        Text(number, format: .number)
            .anisText(.caption)
            .foregroundStyle(Color(.anisPrimary))
            .frame(width: side, height: side)
            .background(Color(.anisSurfaceTint), in: EightPointStar())
            .overlay(EightPointStar().strokeBorder(Color(.anisOutline), lineWidth: Stroke.control))
    }
}

/// The only gradient in the interface: the sky at Maghrib.
extension ShapeStyle where Self == LinearGradient {
    static var dusk: LinearGradient {
        LinearGradient(
            colors: [Color(.anisHeroStart), Color(.anisHeroMiddle), Color(.anisHeroEnd)],
            startPoint: .top, endPoint: .bottom)
    }
}
