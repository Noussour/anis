import SwiftUI

struct WelcomeView: View {
    let start: () -> Void
    @State private var logsIn = false

    var body: some View {
        ScrollView {
            VStack(spacing: Space.x5) {
                TonightMoon(phase: 45).frame(width: 150)
                Text("welcome.title")
                    .anisText(.display)
                    .foregroundStyle(Color(.anisOnSky))
                    .multilineTextAlignment(.center)
                    .accessibilityAddTraits(.isHeader)
            }
            .padding(Space.x6)
            .frame(maxWidth: .infinity)
            .containerRelativeFrame(.vertical) { height, _ in height * 0.8 }
        }
        .scrollBounceBehavior(.basedOnSize)
        .safeAreaInset(edge: .bottom, spacing: 0) {
            VStack(spacing: Space.x3) {
                Button("welcome.start", action: start).buttonStyle(.accent)
                Button("welcome.logIn") { logsIn = true }
                    .anisText(.label)
                    .foregroundStyle(Color(.anisText))
                    .frame(minHeight: Size.touch)
            }
            .padding(.horizontal, Space.x6)
            .padding(.top, NightTown.height)
            .background(alignment: .top) {
                VStack(spacing: 0) {
                    NightTown()
                    Color(.anisBackground).ignoresSafeArea()
                }
            }
        }
        .background { NightScene(hasTown: false).ignoresSafeArea() }
        .sheet(isPresented: $logsIn) { AccountEntryView(mode: .logIn, onDone: start) }
    }
}
