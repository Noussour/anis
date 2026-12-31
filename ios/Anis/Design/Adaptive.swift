import SwiftUI

/// Sizes at which a layout changes. They come from the room of the window, never from the kind of device.
/// See "Every screen size" in docs/design-system.md.
nonisolated enum Room {
    /// From here, two parts of a screen fit next to each other.
    static let twoPanes: CGFloat = 600
    /// The same in a low window, where one under the other would show almost nothing of the second.
    static let twoPanesWhenShort: CGFloat = 520
    /// Under this height, no picture takes the place of a control.
    static let short: CGFloat = 480
    /// From this height, a month of moons leaves room for the town.
    static let high: CGFloat = 900
    /// Under this height between the bars, the sky of home gives its spare room to what is below it.
    static let tight: CGFloat = 740
    /// The widest line of text that is still comfortable to read.
    static let readable: CGFloat = 672
    /// The widest button.
    static let button: CGFloat = 480

    /// Two parts fit side by side. The largest text sizes need the whole width.
    static func isBeside(_ window: GeometryProxy, _ typeSize: DynamicTypeSize) -> Bool {
        let (width, insets) = (window.size.width, window.safeAreaInsets)
        // Behind the bars and the keyboard too: a keyboard does not turn an upright window on its side.
        let height = window.size.height + insets.top + insets.bottom
        return width >= (height < short ? twoPanesWhenShort : twoPanes) && width > height
            && !typeSize.isAccessibilitySize
    }
}

/// The room of one part of a screen.
nonisolated struct Pane: Equatable {
    /// Nil outside of `TwoPanes`.
    var height: CGFloat?
    var isBeside = false
    /// The height of the town under a scene.
    var town: CGFloat = 0

    var isShort: Bool { (height ?? .infinity) < Room.short }
    /// An upright phone of the usual size, where home and the prayer times need its whole height.
    var isTight: Bool { !isBeside && (height ?? .infinity) < Room.tight }

    /// The least height of a row of two lines, and of one line.
    var rowHeight: CGFloat { isShort ? 52 : 64 }
    var lineHeight: CGFloat { isShort ? 46 : isTight ? 52 : 56 }
}

extension EnvironmentValues {
    @Entry var pane = Pane()
}

/// One picture from edge to edge, behind two parts that are side by side.
enum PaneScene {
    case none
    /// For a first part that fills the height itself. Only a high window has room for a town under it.
    case sky
    case town
}

/// Two parts of one screen: one under the other, or side by side when the window is wide. When an iPhone Duo is half
/// folded, each part stays on its own side of the fold.
///
/// Side by side, the first part is in the sky of its scene, and the second one is a panel in front of it.
struct TwoPanes<First: View, Second: View, Footer: View>: View {
    let scene: PaneScene
    @ViewBuilder let first: First
    @ViewBuilder let second: Second
    /// Stays at the bottom, under the second part.
    @ViewBuilder let footer: Footer

    @Environment(\.dynamicTypeSize) private var typeSize

    init(
        scene: PaneScene = .none, @ViewBuilder first: () -> First, @ViewBuilder second: () -> Second,
        @ViewBuilder footer: () -> Footer = { EmptyView() }
    ) {
        self.scene = scene
        self.first = first()
        self.second = second()
        self.footer = footer()
    }

    var body: some View {
        GeometryReader { geometry in
            let size = geometry.size
            let fold = geometry.fold
            if let fold, fold.width > fold.height {
                VStack(spacing: fold.height) {
                    pane(first, Pane(height: fold.minY)).frame(height: fold.minY)
                    withFooter(pane(second, Pane(height: size.height - fold.maxY)))
                }
            } else if fold != nil || Room.isBeside(geometry, typeSize) {
                let hasTown = scene == .town || scene == .sky && size.height >= Room.high
                let town = hasTown ? WideScene.townHeight(in: geometry) : 0
                // Short parts would leave most of an iPad empty under them, so they meet in the middle.
                let isMiddle = scene == .none && size.height >= Room.short
                let beside = Pane(height: size.height, isBeside: true, town: town)
                HStack(spacing: fold?.width ?? 0) {
                    pane(first, beside, middle: isMiddle).frame(width: fold?.minX ?? size.width / 2)
                    if scene != .none {
                        Fitted {
                            second
                        } footer: {
                            footer
                        }
                        .panel()
                        .environment(\.pane, beside)
                    } else if isMiddle {
                        Fitted {
                            second
                        } footer: {
                            footer
                        }
                        .frame(maxWidth: .infinity, maxHeight: .infinity)
                        .environment(\.pane, beside)
                    } else {
                        withFooter(pane(second, beside))
                    }
                }
                .background {
                    switch scene {
                    case .town: WideScene()
                    case .sky: if hasTown { WideScene() } else { Color(.anisSky).ignoresSafeArea() }
                    case .none: EmptyView()
                    }
                }
            } else {
                withFooter(
                    ScrollView {
                        VStack(spacing: 0) {
                            first
                            second
                        }
                        .environment(\.pane, Pane(height: size.height))
                    }
                    .scrollBounceBehavior(.basedOnSize))
            }
        }
    }

    /// An empty footer would take the height of the whole screen, and the content would scroll out of sight.
    @ViewBuilder private func withFooter(_ content: some View) -> some View {
        if Footer.self == EmptyView.self {
            content
        } else {
            content.safeAreaInset(edge: .bottom, spacing: 0) { footer }
        }
    }

    private func pane(_ content: some View, _ pane: Pane, middle: Bool = false) -> some View {
        ScrollView { content.environment(\.pane, pane).frame(minHeight: middle ? pane.height : nil) }
            .scrollBounceBehavior(.basedOnSize)
    }
}

/// As high as its content, and scrolls when that is too high.
private struct Fitted<Content: View, Footer: View>: View {
    @ViewBuilder let content: Content
    @ViewBuilder let footer: Footer
    @State private var height: CGFloat?

    var body: some View {
        VStack(spacing: 0) {
            ScrollView {
                content.onGeometryChange(for: CGFloat.self) {
                    $0.size.height
                } action: {
                    height = $0
                }
            }
            .scrollBounceBehavior(.basedOnSize)
            .frame(maxHeight: height)
            footer
        }
    }
}

extension View {
    /// Looks like a sheet in front of the night, in the middle of its side.
    func panel() -> some View {
        background(Color(.anisBackground))
            .clipShape(.rect(cornerRadius: Radius.card))
            .frame(maxWidth: Room.readable)
            .padding([.horizontal, .top], Space.x3)
            // Hides the town down to its ground.
            .padding(.bottom, Space.x1)
            .frame(maxWidth: .infinity, maxHeight: .infinity)
    }
}

/// A list. In a wide and low window it is a panel in front of the night, and a picture stands beside it.
struct SceneList<Picture: View, Rows: View>: View {
    /// Where the list has the whole window, it can hold the picture itself.
    @ViewBuilder let rows: (_ isBeside: Bool) -> Rows
    @ViewBuilder let picture: Picture

    @Environment(\.dynamicTypeSize) private var typeSize

    var body: some View {
        GeometryReader { geometry in
            if Room.isBeside(geometry, typeSize) {
                HStack(spacing: 0) {
                    ViewThatFits(in: .vertical) {
                        picture
                        ScrollView { picture }
                    }
                    .padding(.horizontal, Space.x6)
                    .padding(.bottom, WideScene.townHeight(in: geometry))
                    .frame(maxWidth: .infinity, maxHeight: .infinity)
                    // The bar at the top is empty on this side.
                    .ignoresSafeArea(edges: .top)
                    .ignoresSafeArea(.keyboard)
                    rows(true).contentMargins(.vertical, Space.x2, for: .scrollContent).panel()
                }
                .environment(\.pane, Pane(height: geometry.size.height, isBeside: true))
                .background { WideScene() }
                .skyBar()
                .toolbarBackgroundVisibility(.hidden, for: .navigationBar)
            } else {
                rows(false)
            }
        }
    }
}

/// A list only as high as its rows, so a short one does not leave an empty sheet in its panel.
private struct FittedRows: ViewModifier {
    let isOn: Bool
    @State private var height: CGFloat?

    func body(content: Content) -> some View {
        content
            .onScrollGeometryChange(for: CGFloat.self) {
                $0.contentSize.height + $0.contentInsets.top + $0.contentInsets.bottom
            } action: { _, new in
                if new > 0 { height = new }
            }
            .frame(maxHeight: isOn ? height : nil)
    }
}

extension View {
    /// For a screen of a few words that is read at a glance. At the two largest sizes of the system, three rows fill the
    /// window and nothing can be compared, so the words stop at 235%.
    func glanceText() -> some View { dynamicTypeSize(...DynamicTypeSize.accessibility3) }

    func fitsRows(_ isOn: Bool) -> some View { modifier(FittedRows(isOn: isOn)) }
}

/// Things side by side. At the largest text sizes they go one under the other, because a row would cut the words.
struct RowOrColumn<Content: View>: View {
    var alignment = VerticalAlignment.center
    var spacing = Space.x4
    @ViewBuilder let content: Content

    @Environment(\.dynamicTypeSize) private var typeSize

    var body: some View {
        let layout =
            typeSize.isAccessibilitySize
            ? AnyLayout(VStackLayout(alignment: .leading, spacing: min(spacing, Space.x3)))
            : AnyLayout(HStackLayout(alignment: alignment, spacing: spacing))
        layout { content }
    }
}

/// A row of a form or of a menu. At the largest text sizes the icon goes above the word, which needs the whole width.
struct MenuLabelStyle: LabelStyle {
    @Environment(\.dynamicTypeSize) private var typeSize

    func makeBody(configuration: Configuration) -> some View {
        if typeSize.isAccessibilitySize {
            VStack(alignment: .leading, spacing: Space.x1) {
                configuration.icon
                configuration.title
            }
        } else {
            Label(configuration)
        }
    }
}

/// A list and what is chosen in it.
struct ListAndDetail<Content: View, Detail: View>: View {
    @ViewBuilder let list: Content
    @ViewBuilder let detail: Detail

    /// When an iPhone Duo is closed, the list comes back, unless the person opened something.
    @State private var column = NavigationSplitViewColumn.sidebar
    @Environment(\.verticalSizeClass) private var height
    @Environment(\.horizontalSizeClass) private var width

    var body: some View {
        NavigationSplitView(preferredCompactColumn: $column) {
            list.navigationSplitViewColumnWidth(min: 300, ideal: 340, max: 400)
        } detail: {
            NavigationStack { detail }
        }
        .navigationSplitViewStyle(.balanced)
        // A large iPhone on its side is wide enough for two columns, but too low for what they hold.
        .environment(\.horizontalSizeClass, height == .compact ? .compact : width)
        // On iPad the columns start under the bar of the sections, and would leave a black band behind it.
        .background { Color(.anisBackground).ignoresSafeArea() }
    }
}

extension GeometryProxy {
    /// Where the screen is folded now. Nil on a flat screen.
    var fold: CGRect? {
        if #available(iOS 27.1, *) { reservedRegions(kind: .division).first?.frame } else { nil }
    }
}

extension View {
    /// Keeps text and rows at a comfortable width, in the middle of a wide window.
    func readable() -> some View { frame(maxWidth: Room.readable).frame(maxWidth: .infinity) }

    /// The same for a list or a form, which still scrolls from edge to edge.
    func readableRows() -> some View { modifier(ReadableRows()) }
}

private struct ReadableRows: ViewModifier {
    @State private var margin: CGFloat = 0

    func body(content: Content) -> some View {
        content
            .contentMargins(.horizontal, margin > 0 ? margin : nil, for: .scrollContent)
            .onGeometryChange(for: CGFloat.self) {
                max(0, ($0.size.width - Room.readable) / 2)
            } action: {
                margin = $0
            }
    }
}
