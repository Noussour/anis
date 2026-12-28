import SwiftUI

struct WelcomeView: View {
    let start: () -> Void
    @State private var logsIn = false
    @Environment(\.dynamicTypeSize) private var typeSize

    var body: some View {
        GeometryReader { geometry in
            // A low screen has the buttons beside the title.
            let isShort = geometry.size.height < Room.short
            ScrollView {
                Group {
                    if isShort {
                        HStack(spacing: Space.x6) {
                            title(moon: 96).frame(maxWidth: .infinity)
                            buttons(Color(.anisOnSky)).frame(maxWidth: .infinity)
                        }
                    } else {
                        title(moon: typeSize.isAccessibilitySize ? 96 : 150)
                    }
                }
                .padding(Space.x6)
                .frame(maxWidth: .infinity)
                // Very large words are higher than the window, and scroll.
                .modifier(Centred(part: typeSize.isAccessibilitySize ? nil : isShort ? 1 : 0.8))
            }
            .scrollBounceBehavior(.basedOnSize)
            .safeAreaInset(edge: .bottom, spacing: 0) {
                VStack(spacing: 0) {
                    if !isShort {
                        NightTown().ignoresSafeArea(edges: .horizontal)
                        buttons(Color(.anisText))
                            .padding(.horizontal, Space.x6)
                            .frame(maxWidth: .infinity)
                            .background { Color(.anisBackground).ignoresSafeArea() }
                    }
                }
            }
            .background { if isShort { WideScene() } else { Color(.anisSky).ignoresSafeArea() } }
        }
        .sheet(isPresented: $logsIn) { AccountEntryView(mode: .logIn, onDone: start) }
    }

    private func title(moon: CGFloat) -> some View {
        VStack(spacing: Space.x5) {
            TonightMoon(phase: 45)
                .frame(width: moon)
                .starry(moon * 1.6)
            Text("welcome.title")
                .anisText(.display)
                .foregroundStyle(Color(.anisOnSky))
                .multilineTextAlignment(.center)
                .fixedSize(horizontal: false, vertical: true)
                .accessibilityAddTraits(.isHeader)
        }
    }

    private func buttons(_ quiet: Color) -> some View {
        VStack(spacing: Space.x3) {
            Button("welcome.start", action: start).buttonStyle(.accent).accessibilityIdentifier("welcome.start")
            Button {
                logsIn = true
            } label: {
                // Inside the button, or only the words could be tapped.
                Text("welcome.logIn").anisText(.label).frame(minHeight: Size.touch).contentShape(.rect)
            }
            .foregroundStyle(quiet)
            .accessibilityIdentifier("welcome.logIn")
        }
    }
}

/// In the middle of this part of the window.
private struct Centred: ViewModifier {
    let part: CGFloat?

    func body(content: Content) -> some View {
        if let part { content.containerRelativeFrame(.vertical) { height, _ in height * part } } else { content }
    }
}
