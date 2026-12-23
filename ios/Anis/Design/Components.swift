import AnisCore
import CoreText
import SwiftUI

// MARK: Text

extension Font {
    /// For a part of a text that also has another style. Everything else uses `anisText`.
    static func anis(_ style: TypeStyle) -> Font {
        .custom(style.fontName, size: style.size, relativeTo: style.reference)
    }
}

extension View {
    /// Interface text. Scales with the person's text size. Never use it for Quran text.
    func anisText(_ style: TypeStyle) -> some View {
        font(.anis(style))
            .lineSpacing(max(0, style.line - style.size * 1.25))
    }

    /// Quran text, only in the font of the Complex. The person sets the size inside the app.
    func quranText(size: Double) -> some View {
        font(Font(UIFont.quran(size: size)))
            .multilineTextAlignment(.leading)
            .frame(maxWidth: .infinity, alignment: .leading)
            .environment(\.layoutDirection, .rightToLeft)
    }

    /// One plain screen: our background behind a system list or form.
    func anisBackground() -> some View {
        readableRows().scrollContentBackground(.hidden).background(Color(.anisBackground))
    }
}

extension UIFont {
    private static let quranDescriptor: CTFontDescriptor = {
        // Without its font the app must not show Quran text at all.
        guard let file = Bundle.main.url(forResource: "warsh", withExtension: "ttf"),
            let descriptor = try? QuranFont.descriptor(of: file)
        else { fatalError("The Quran font is missing from the app") }
        return descriptor
    }()

    static func quran(size: Double) -> UIFont { CTFontCreateWithFontDescriptor(quranDescriptor, size, nil) as UIFont }
}

extension NSAttributedString {
    /// A text of the Quran for lines of this width. A word that is wider than the line is drawn smaller: cutting it
    /// between two lines would change how it is read. See docs/religious-content.md.
    static func quran(_ text: String, size: Double, width: Double) -> NSMutableAttributedString {
        let result = NSMutableAttributedString(string: text, attributes: [.font: UIFont.quran(size: size)])
        guard width > 1 else { return result }
        for word in text.split(separator: " ") {
            let range = NSRange(word.startIndex..<word.endIndex, in: text)
            var fitted = size
            while case let measured = result.attributedSubstring(from: range).size().width, measured > width - 1 {
                // Measured again after each step, because each size rounds its letters its own way.
                fitted *= min((width - 1) / measured, 0.99)
                result.addAttribute(.font, value: UIFont.quran(size: fitted), range: range)
            }
        }
        return result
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

/// One of our icons with its word.
struct IconLabel: View {
    let title: LocalizedStringKey
    let icon: ImageResource

    init(_ title: LocalizedStringKey, _ icon: ImageResource) {
        self.title = title
        self.icon = icon
    }

    var body: some View {
        Label {
            Text(title)
        } icon: {
            Image(icon)
        }
    }
}

// MARK: Motion

extension View {
    /// Shows a change of `value` instead of jumping to it. Nothing moves when the person asked for less motion.
    func motion(_ duration: Duration, value: some Equatable) -> some View {
        modifier(CalmMotion(duration: duration, value: value))
    }
}

private struct CalmMotion<Value: Equatable>: ViewModifier {
    let duration: Duration
    let value: Value
    @Environment(\.accessibilityReduceMotion) private var reducesMotion

    func body(content: Content) -> some View {
        content.animation(reducesMotion ? nil : .easeInOut(duration: duration.seconds), value: value)
    }
}

// MARK: Buttons

/// The one gold action of a screen: what to do now.
struct AccentButtonStyle: ButtonStyle {
    @Environment(\.isEnabled) private var isEnabled

    func makeBody(configuration: Configuration) -> some View {
        configuration.label
            .anisText(.heading)
            .foregroundStyle(Color(.anisOnAccent))
            .multilineTextAlignment(.center)
            .padding(.horizontal, Space.x6)
            .padding(.vertical, Space.x2)
            .frame(maxWidth: Room.button, minHeight: Size.touch)
            .background(Color(.anisSkyAccent), in: .button(height: Size.touch))
            .opacity(configuration.isPressed ? 0.8 : isEnabled ? 1 : 0.4)
            .contentShape(.button(height: Size.touch))
            .hoverEffect(.lift)
            .frame(maxWidth: .infinity)
    }
}

/// Everything else a screen offers.
struct QuietButtonStyle: ButtonStyle {
    var onSky = false
    @Environment(\.isEnabled) private var isEnabled

    func makeBody(configuration: Configuration) -> some View {
        configuration.label
            .anisText(.label)
            .foregroundStyle(onSky ? Color(.anisOnSky) : Color(.anisText))
            .multilineTextAlignment(.center)
            .padding(.horizontal, Space.x5)
            .padding(.vertical, Space.x2)
            .frame(minHeight: Size.touch)
            .background(onSky ? Color(.anisSkyShape) : Color(.anisSurfaceTint), in: .button(height: Size.touch))
            .opacity(configuration.isPressed ? 0.7 : isEnabled ? 1 : 0.4)
            .contentShape(.button(height: Size.touch))
            .hoverEffect(.lift)
    }
}

extension Shape where Self == RoundedRectangle {
    /// A pill at its usual height. When large text makes the button higher, the corners stay the same, so that they do
    /// not cut into the lines.
    fileprivate static func button(height: CGFloat) -> RoundedRectangle { RoundedRectangle(cornerRadius: height / 2) }
}

extension ButtonStyle where Self == AccentButtonStyle {
    static var accent: AccentButtonStyle { AccentButtonStyle() }
}

extension ButtonStyle where Self == QuietButtonStyle {
    static var quiet: QuietButtonStyle { QuietButtonStyle() }
    static var quietOnSky: QuietButtonStyle { QuietButtonStyle(onSky: true) }
}

/// A picture in a circle, then one or two words. Goes inside a button or a link.
struct TileLabel: View {
    let title: LocalizedStringKey
    let icon: ImageResource
    var isSelected = false
    @Environment(\.dynamicTypeSize) private var typeSize

    init(_ title: LocalizedStringKey, _ icon: ImageResource, isSelected: Bool = false) {
        self.title = title
        self.icon = icon
        self.isSelected = isSelected
    }

    var body: some View {
        // Large words need the whole width, so they go beside the picture.
        let isLarge = typeSize.isAccessibilitySize
        let layout = isLarge ? AnyLayout(HStackLayout(spacing: Space.x4)) : AnyLayout(VStackLayout(spacing: Space.x2))
        layout {
            Image(icon)
                .foregroundStyle(isSelected ? Color(.anisOnPrimary) : Color(.anisText))
                .frame(width: Size.touch, height: Size.touch)
                .background(isSelected ? Color(.anisPrimary) : Color(.anisSurfaceTint), in: .circle)
            Text(title)
                .anisText(.caption)
                .foregroundStyle(Color(.anisText))
                .multilineTextAlignment(isLarge ? .leading : .center)
        }
        .frame(maxWidth: .infinity, alignment: isLarge ? .leading : .center)
        .contentShape(.rect)
        .hoverEffect()
        .motion(Motion.quick, value: isSelected)
        .accessibilityElement(children: .combine)
        .accessibilityAddTraits(isSelected ? .isSelected : [])
    }
}

// MARK: Shapes

/// A mihrab arch: one rak'a.
nonisolated struct Arch: Shape {
    func path(in rect: CGRect) -> Path {
        let shoulder = rect.minY + rect.width * 0.62
        return Path { path in
            path.move(to: CGPoint(x: rect.minX, y: rect.maxY))
            path.addLine(to: CGPoint(x: rect.minX, y: shoulder))
            path.addQuadCurve(
                to: CGPoint(x: rect.midX, y: rect.minY),
                control: CGPoint(x: rect.minX, y: rect.minY + rect.width * 0.18))
            path.addQuadCurve(
                to: CGPoint(x: rect.maxX, y: shoulder), control: CGPoint(x: rect.maxX, y: rect.minY + rect.width * 0.18)
            )
            path.addLine(to: CGPoint(x: rect.maxX, y: rect.maxY))
            path.closeSubpath()
        }
    }
}

/// First letter of a person's name. There is no photo of anyone in the app.
struct InitialBadge: View {
    let name: String

    // The name beside it needs the room more.
    var body: some View { Initial(name: name).dynamicTypeSize(...DynamicTypeSize.accessibility1) }
}

private struct Initial: View {
    let name: String
    @ScaledMetric(relativeTo: .body) private var side: CGFloat = 36

    var body: some View {
        Group {
            if let initial = name.first {
                Text(verbatim: String(initial)).anisText(.heading)
            } else {
                Image(.iconProfile)
            }
        }
        .foregroundStyle(Color(.anisOnPrimary))
        .frame(width: side, height: side)
        .background(Color(.anisPrimary), in: Arch())
        .accessibilityHidden(true)
    }
}

/// How far a khatma is, as a ring. The number goes next to it.
struct ProgressRing: View {
    let percent: Int
    var side: CGFloat = 32

    var body: some View {
        ZStack {
            Circle().stroke(Color(.anisOutline), lineWidth: 4)
            Circle()
                .trim(from: 0, to: Double(percent) / 100)
                .stroke(Color(.anisAccent), style: StrokeStyle(lineWidth: 4, lineCap: .round))
                .rotationEffect(.degrees(-90))
            if percent == 100 {
                Image(.iconCheck).resizable().frame(width: side / 2, height: side / 2).foregroundStyle(Color(.anisText))
            }
        }
        .frame(width: side, height: side)
        // Like a clock, a ring turns the same way in every language.
        .environment(\.layoutDirection, .leftToRight)
        .accessibilityHidden(true)
    }
}

/// What an empty screen shows: a picture, a few words, one action.
struct EmptyScreen<Actions: View>: View {
    let art: ImageResource
    let title: LocalizedStringKey
    @ViewBuilder let actions: Actions

    var body: some View {
        VStack(spacing: Space.x4) {
            Image(art).resizable().scaledToFit().frame(maxWidth: 168).accessibilityHidden(true)
            Text(title)
                .anisText(.heading)
                .foregroundStyle(Color(.anisText))
                .multilineTextAlignment(.center)
            actions
        }
        .padding(Space.x6)
        .scrollsWhenShort()
        .background(Color(.anisBackground))
    }
}

extension View {
    /// In the middle of the screen, or scrolling when the screen is too low for it.
    func scrollsWhenShort() -> some View {
        GeometryReader { geometry in
            ScrollView { frame(maxWidth: .infinity, minHeight: geometry.size.height) }
                .scrollBounceBehavior(.basedOnSize)
        }
    }
}

/// Content of a plain row that opens a screen: what it is, its value now, and an arrow.
struct LinkRow: View {
    let title: LocalizedStringKey
    let icon: ImageResource
    let value: String?

    @ScaledMetric(relativeTo: .callout) private var side: CGFloat = 20

    init(_ title: LocalizedStringKey, _ icon: ImageResource, value: String? = nil) {
        self.title = title
        self.icon = icon
        self.value = value
    }

    var body: some View {
        HStack(spacing: Space.x3) {
            Image(icon).resizable().frame(width: side, height: side).foregroundStyle(Color(.anisPrimary))
            ViewThatFits(in: .horizontal) {
                HStack(spacing: Space.x3) {
                    name
                    Spacer(minLength: 0)
                    detail
                }
                VStack(alignment: .leading) {
                    name
                    detail
                }
                .frame(maxWidth: .infinity, alignment: .leading)
            }
            Image(.iconChevron).resizable().frame(width: 14, height: 14).foregroundStyle(Color(.anisTextMuted))
        }
        .padding(.vertical, Space.x2)
        .frame(minHeight: 50)
        .contentShape(.rect)
        .hoverEffect()
        .accessibilityElement(children: .combine)
    }

    private var name: some View { Text(title).anisText(.label).foregroundStyle(Color(.anisText)) }

    @ViewBuilder private var detail: some View {
        if let value { Text(verbatim: value).anisText(.caption).foregroundStyle(Color(.anisTextMuted)) }
    }
}

/// Thin line between rows.
struct Line: View {
    var body: some View {
        Color(.anisOutline).frame(height: Stroke.hairline)
    }
}

extension View {
    /// Something could not be saved or read. The person can only try again.
    func failureAlert(_ isPresented: Binding<Bool>) -> some View {
        alert("failure.action", isPresented: isPresented) {
            Button("action.close", role: .cancel) {}
        } message: {
            Text("failure.actionBody")
        }
    }
}

/// A form in the colours of the app.
struct AnisForm<Content: View>: View {
    @ViewBuilder let content: Content

    var body: some View {
        Form {
            Group { content }.rowStyle()
        }
        .listSectionSpacing(Space.x4)
        .contentMargins(.top, Space.x2, for: .scrollContent)
        .anisText(.body)
        .foregroundStyle(Color(.anisText))
        .anisBackground()
    }
}

extension View {
    /// Rows of a form or of a settings list.
    func rowStyle() -> some View {
        listRowBackground(Color(.anisSurface)).listRowSeparatorTint(Color(.anisOutline))
    }

    /// Rows of a list that lies directly on the background. The line runs under the whole row.
    func plainRowStyle(isSelected: Bool = false) -> some View {
        frame(minHeight: Size.touch - 2 * Space.x1)
            .listRowInsets(EdgeInsets(top: Space.x1, leading: Space.x5, bottom: Space.x1, trailing: Space.x5))
            .listRowSeparator(.hidden)
            .listRowBackground(
                ZStack(alignment: .bottom) {
                    isSelected ? Color(.anisSurfaceTint) : .clear
                    Line().padding(.horizontal, Space.x5)
                })
    }
}
