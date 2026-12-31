import SwiftUI

/// First screen, in one page: what Anis is for (FR-082). It asks for nothing.
struct WelcomeView: View {
    let start: () -> Void
    @State private var logsIn = false

    var body: some View {
        GeometryReader { geometry in
            // A low screen has the buttons beside the title.
            let isShort = geometry.size.height < Room.short
            Group {
                if isShort {
                    HStack(spacing: Space.x6) {
                        // Words on the houses are hard to read.
                        page
                            .padding(.bottom, WideScene.townHeight(in: geometry))
                            .frame(maxWidth: .infinity)
                        buttons(Color(.anisOnSky)).frame(maxWidth: .infinity)
                    }
                    .padding(Space.x6)
                } else {
                    VStack(spacing: 0) {
                        page.padding(Space.x6).frame(maxHeight: .infinity)
                        NightTown().ignoresSafeArea(edges: .horizontal)
                        buttons(Color(.anisText))
                            .padding(.horizontal, Space.x6)
                            .frame(maxWidth: .infinity)
                            .background { Color(.anisBackground).ignoresSafeArea() }
                    }
                }
            }
            .frame(maxWidth: .infinity, maxHeight: .infinity)
            .background { if isShort { WideScene() } else { Color(.anisSky).ignoresSafeArea() } }
        }
        .sheet(isPresented: $logsIn) { AccountEntryView(mode: .logIn, onDone: start) }
    }

    /// Never scrolls. The words take their room first, so the picture is the first to become smaller (AC-082-5).
    private var page: some View {
        VStack(spacing: Space.x4) {
            Image(.artPrayerPage)
                .resizable()
                .scaledToFit()
                .frame(minHeight: 48, maxHeight: 180)
                .starry(260)
                .accessibilityHidden(true)
            Text("welcome.title")
                .anisText(.display)
                .foregroundStyle(Color(.anisOnSky))
                .minimumScaleFactor(0.4)
                .accessibilityAddTraits(.isHeader)
                .layoutPriority(1)
            Text("welcome.body")
                .anisText(.body)
                .foregroundStyle(Color(.anisOnSky))
                .minimumScaleFactor(0.4)
                .layoutPriority(1)
        }
        .multilineTextAlignment(.center)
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
