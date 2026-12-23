import SwiftUI

struct WelcomeView: View {
    let start: () -> Void

    var body: some View {
        ScrollView {
            VStack(spacing: Space.x6) {
                Image(.artHeroDusk)
                    .resizable()
                    .scaledToFit()
                    .frame(maxHeight: 380)
                    .accessibilityHidden(true)
                VStack(spacing: Space.x3) {
                    Text("welcome.title")
                        .anisText(.display)
                        .foregroundStyle(Color(.anisText))
                        .accessibilityAddTraits(.isHeader)
                    Text("welcome.body")
                        .anisText(.body)
                        .foregroundStyle(Color(.anisTextMuted))
                }
                .multilineTextAlignment(.center)
            }
            .padding(Space.x6)
        }
        .scrollBounceBehavior(.basedOnSize)
        .safeAreaInset(edge: .bottom) {
            Button("welcome.start", action: start)
                .buttonStyle(.accent)
                .padding(.horizontal, Space.x6)
                .padding(.vertical, Space.x4)
                .background(Color(.anisBackground))
        }
        .background(Color(.anisBackground))
    }
}

#Preview { WelcomeView {} }
