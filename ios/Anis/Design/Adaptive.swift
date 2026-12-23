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
    /// The widest line of text that is still comfortable to read.
    static let readable: CGFloat = 672
    /// The widest button.
    static let button: CGFloat = 480
}

/// The room of one part of a screen.
nonisolated struct Pane: Equatable {
    /// Nil outside of `TwoPanes`.
    var height: CGFloat?
    var isBeside = false

    var isShort: Bool { (height ?? .infinity) < Room.short }
}

extension EnvironmentValues {
    @Entry var pane = Pane()
}

/// Two parts of one screen: one under the other, or side by side when the window is wide. When an iPhone Duo is half
/// folded, each part stays on its own side of the fold.
struct TwoPanes<First: View, Second: View, Footer: View>: View {
    @ViewBuilder let first: First
    @ViewBuilder let second: Second
    /// Stays at the bottom, under the second part.
    @ViewBuilder let footer: Footer

    @Environment(\.dynamicTypeSize) private var typeSize

    init(
        @ViewBuilder first: () -> First, @ViewBuilder second: () -> Second,
        @ViewBuilder footer: () -> Footer = { EmptyView() }
    ) {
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
                    pane(second, Pane(height: size.height - fold.maxY))
                        .safeAreaInset(edge: .bottom, spacing: 0) { bar }
                }
            } else if fold != nil || isWide(size) {
                let side = fold?.minX ?? size.width / 2
                HStack(spacing: fold?.width ?? 0) {
                    pane(first, Pane(height: size.height, isBeside: true)).frame(width: side)
                    pane(second, Pane(height: size.height, isBeside: true))
                        .safeAreaInset(edge: .bottom, spacing: 0) { bar }
                }
            } else {
                ScrollView {
                    VStack(spacing: 0) {
                        first
                        second
                    }
                    .environment(\.pane, Pane(height: size.height))
                }
                .safeAreaInset(edge: .bottom, spacing: 0) { bar }
            }
        }
    }

    /// In a stack, because an inset with no view at all lets the person scroll the whole screen away.
    private var bar: some View { VStack(spacing: 0) { footer } }

    /// The largest text sizes need the whole width.
    private func isWide(_ size: CGSize) -> Bool {
        let least = size.height < Room.short ? Room.twoPanesWhenShort : Room.twoPanes
        return size.width >= least && size.width > size.height && !typeSize.isAccessibilitySize
    }

    private func pane(_ content: some View, _ pane: Pane) -> some View {
        ScrollView { content.environment(\.pane, pane) }.scrollBounceBehavior(.basedOnSize)
    }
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

/// A row of a menu. At the largest text sizes the icon goes above the word, which needs the whole width.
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

    var body: some View {
        NavigationSplitView(preferredCompactColumn: $column) {
            list.navigationSplitViewColumnWidth(min: 300, ideal: 340, max: 400)
        } detail: {
            NavigationStack { detail }
        }
        .navigationSplitViewStyle(.balanced)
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
