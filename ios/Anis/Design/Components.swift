import AnisCore
import CoreText
import SwiftUI

// MARK: Text

extension View {
    /// Interface text. Scales with the person's text size. Never use it for Quran text.
    func anisText(_ style: TypeStyle) -> some View {
        font(.custom(style.fontName, size: style.size, relativeTo: style.reference))
            .lineSpacing(max(0, style.line - style.size * 1.25))
    }

    /// Quran text, only in the fonts of the Complex. The person sets the size inside the app. The text comes from
    /// `Text(quran:size:)`.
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

extension Text {
    /// The `drawable` text of a verse, with the usual dots.
    init(quran text: String, size: Double) {
        self.init(AttributedString(.quran(text, size: size)))
    }
}

extension UIFont {
    private static let warsh = descriptor("warsh")
    private static let qaloon = descriptor("qaloon")

    private static func descriptor(_ name: String) -> CTFontDescriptor {
        // Without its fonts the app must not show Quran text at all.
        guard let file = Bundle.main.url(forResource: name, withExtension: "ttf"),
            let descriptor = try? QuranFont.descriptor(of: file)
        else { fatalError("A Quran font is missing from the app") }
        return descriptor
    }

    /// `usualDots` is for the words that `Verse.usualDots` finds.
    static func quran(size: Double, usualDots: Bool = false) -> UIFont {
        CTFontCreateWithFontDescriptor(usualDots ? qaloon : warsh, size, nil) as UIFont
    }
}

extension NSAttributedString {
    /// A `drawable` text of the Quran, with the usual dots.
    static func quran(_ text: String, size: Double) -> NSMutableAttributedString {
        let result = NSMutableAttributedString(string: text, attributes: [.font: UIFont.quran(size: size)])
        let usual = UIFont.quran(size: size, usualDots: true)
        for word in Verse.usualDots(in: text) { result.addAttribute(.font, value: usual, range: word) }
        return result
    }

    /// The same for lines of this width. A word that is wider than the line is drawn smaller: cutting it
    /// between two lines would change how it is read. See docs/religious-content.md.
    static func quran(_ text: String, size: Double, width: Double) -> NSMutableAttributedString {
        let result = quran(text, size: size)
        guard width > 1 else { return result }
        let usual = Set(Verse.usualDots(in: text))
        for word in text.split(separator: " ") {
            let range = NSRange(word.startIndex..<word.endIndex, in: text)
            var fitted = size
            while case let measured = result.attributedSubstring(from: range).size().width, measured > width - 1 {
                // Measured again after each step, because each size rounds its letters its own way.
                fitted *= min((width - 1) / measured, 0.99)
                result.addAttribute(
                    .font, value: UIFont.quran(size: fitted, usualDots: usual.contains(range)), range: range)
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
    @Environment(\.dynamicTypeSize) private var typeSize

    /// Round ends for one line of words. Two lines keep the same corners, so that the words stay inside.
    private var shape: some Shape { .rect(cornerRadius: (Size.touch + Space.x2) / 2) }

    func makeBody(configuration: Configuration) -> some View {
        configuration.label
            .anisText(.heading)
            .foregroundStyle(Color(.anisOnAccent))
            .multilineTextAlignment(.center)
            .labelStyle(ButtonLabelStyle())
            .fixedSize(horizontal: false, vertical: true)
            .padding(.horizontal, typeSize.isAccessibilitySize ? Space.x4 : Space.x6)
            .padding(.vertical, Space.x1)
            .frame(maxWidth: Room.button, minHeight: Size.touch + Space.x2)
            .background(Color(.anisSkyAccent), in: shape)
            .opacity(configuration.isPressed ? 0.8 : isEnabled ? 1 : 0.4)
            .contentShape(shape)
            .hoverEffect(.lift)
            .frame(maxWidth: .infinity)
    }
}

/// Everything else a screen offers.
struct QuietButtonStyle: ButtonStyle {
    var onSky = false
    @Environment(\.isEnabled) private var isEnabled
    @Environment(\.dynamicTypeSize) private var typeSize

    private var shape: some Shape { .rect(cornerRadius: Size.touch / 2) }

    func makeBody(configuration: Configuration) -> some View {
        configuration.label
            .anisText(.label)
            .foregroundStyle(onSky ? Color(.anisOnSky) : Color(.anisText))
            .multilineTextAlignment(.center)
            .labelStyle(ButtonLabelStyle())
            .fixedSize(horizontal: false, vertical: true)
            .padding(.horizontal, typeSize.isAccessibilitySize ? Space.x4 : Space.x5)
            .padding(.vertical, Space.x1)
            .frame(minHeight: Size.touch)
            .background(onSky ? Color(.anisSkyShape) : Color(.anisSurfaceTint), in: shape)
            .opacity(configuration.isPressed ? 0.7 : isEnabled ? 1 : 0.4)
            .contentShape(shape)
            .hoverEffect(.lift)
    }
}

/// The picture beside the words, or above them when they need the whole width. Without it, a list moves the two apart.
private struct ButtonLabelStyle: LabelStyle {
    func makeBody(configuration: Configuration) -> some View {
        ViewThatFits(in: .horizontal) {
            HStack(spacing: Space.x2) {
                configuration.icon
                configuration.title.lineLimit(1)
            }
            VStack(spacing: 0) {
                configuration.icon
                configuration.title
            }
        }
    }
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
                .frame(width: 60, height: 60)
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

/// Eight-point star, the frame of surah numbers.
nonisolated struct EightPointStar: Shape {
    func path(in rect: CGRect) -> Path {
        let radius = min(rect.width, rect.height) / 2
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
}

struct StarBadge: View {
    let number: Int

    // The name beside it needs the room more.
    var body: some View { Star(number: number).dynamicTypeSize(...DynamicTypeSize.accessibility1) }
}

private struct Star: View {
    let number: Int
    @ScaledMetric(relativeTo: .footnote) private var side: CGFloat = 44

    var body: some View {
        Text(number, format: .number)
            .anisText(.caption)
            .foregroundStyle(Color(.anisText))
            .frame(width: side, height: side)
            .background(Color(.anisSurfaceTint), in: EightPointStar())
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
    @ScaledMetric(relativeTo: .body) private var side: CGFloat = 44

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
    var side: CGFloat = 44
    var track: Color = Color(.anisOutline)
    var fill: Color = Color(.anisAccent)

    var body: some View {
        ZStack {
            Circle().stroke(track, lineWidth: 5)
            Circle()
                .trim(from: 0, to: Double(percent) / 100)
                .stroke(fill, style: StrokeStyle(lineWidth: 5, lineCap: .round))
                .rotationEffect(.degrees(-90))
            if percent == 100 {
                Image(.iconCheck).foregroundStyle(Color(.anisText))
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

    @Environment(\.dynamicTypeSize) private var typeSize

    var body: some View {
        GeometryReader { geometry in
            if Room.isBeside(geometry, typeSize) {
                TwoPanes(scene: .town) {
                    picture.starry(200).onSky()
                } second: {
                    words
                }
                .skyBar()
            } else {
                VStack(spacing: 0) {
                    picture
                    words
                }
                .scrollsWhenShort()
                .background(Color(.anisBackground))
            }
        }
    }

    private var picture: some View {
        Image(art).resizable().scaledToFit().frame(maxWidth: 220, maxHeight: 200).accessibilityHidden(true)
    }

    private var words: some View {
        VStack(spacing: Space.x5) {
            Text(title)
                .anisText(.heading)
                .foregroundStyle(Color(.anisText))
                .multilineTextAlignment(.center)
                .fixedSize(horizontal: false, vertical: true)
            actions
        }
        .frame(maxWidth: .infinity)
        .padding(Space.x6)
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
        .labelStyle(MenuLabelStyle())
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
    func plainRowStyle(isSelected: Bool = false) -> some View { modifier(PlainRow(isSelected: isSelected)) }
}

private struct PlainRow: ViewModifier {
    let isSelected: Bool
    @Environment(\.pane) private var pane

    func body(content: Content) -> some View {
        content
            .listRowSeparator(.hidden)
            .listRowInsets(
                EdgeInsets(
                    top: pane.isShort ? Space.x1 : Space.x3, leading: Space.x5,
                    bottom: pane.isShort ? Space.x1 : Space.x3,
                    trailing: Space.x5)
            )
            .listRowBackground(
                ZStack(alignment: .bottom) {
                    isSelected ? Color(.anisSurfaceTint) : .clear
                    Line().padding(.horizontal, Space.x5)
                })
    }
}

/// Finds something in the list under it, where the bar at the top has no room for a search.
struct SearchField: View {
    let prompt: LocalizedStringKey
    @Binding var text: String

    var body: some View {
        HStack(spacing: Space.x3) {
            Image(.iconSearch).foregroundStyle(Color(.anisTextMuted)).accessibilityHidden(true)
            TextField(prompt, text: $text).anisText(.body).autocorrectionDisabled().submitLabel(.search)
            if !text.isEmpty {
                Button {
                    text = ""
                } label: {
                    IconLabel("action.cancel", .iconClose).labelStyle(.iconOnly)
                }
            }
        }
        .foregroundStyle(Color(.anisText))
        .padding(.horizontal, Space.x4)
        .frame(minHeight: Size.touch)
        .background(Color(.anisSurfaceTint), in: .capsule)
        .padding(.horizontal, Space.x3)
        .padding(.top, Space.x3)
    }
}
