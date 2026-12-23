import SwiftUI
import UIKit

@main
struct AnisApp: App {
    @State private var launch = Launch.loading
    @State private var preferences = Preferences()

    init() {
        // SwiftUI has no modifier for the navigation title font.
        let bar = UINavigationBar.appearance()
        bar.largeTitleTextAttributes = Self.titleAttributes(.title, scaledLike: .largeTitle)
        bar.titleTextAttributes = Self.titleAttributes(.label, scaledLike: .headline)
    }

    var body: some Scene {
        WindowGroup {
            Group {
                switch launch {
                case .loading:
                    Color(.anisSky).ignoresSafeArea()
                case .ready(let app):
                    RootView().environment(app)
                case .failed:
                    FailureView()
                }
            }
            .environment(preferences)
            .tint(Color(.anisPrimary))
            .onChange(of: preferences.theme, initial: true) { apply(preferences.theme) }
            .task { launch = await Launch.open() }
        }
    }

    /// On the window, because `preferredColorScheme` would also decide the colour of the clock on the night sky.
    private func apply(_ theme: Preferences.Theme) {
        for case let scene as UIWindowScene in UIApplication.shared.connectedScenes {
            for window in scene.windows {
                window.overrideUserInterfaceStyle = theme.style
                // Seen for a moment while the window changes size.
                window.backgroundColor = UIColor(resource: .anisBackground)
            }
        }
    }

    private static func titleAttributes(_ style: TypeStyle, scaledLike reference: UIFont.TextStyle)
        -> [NSAttributedString.Key: Any]
    {
        guard let font = UIFont(name: style.fontName, size: style.size) else { return [:] }
        return [.font: UIFontMetrics(forTextStyle: reference).scaledFont(for: font)]
    }
}

/// AC-040-1: when the text does not match its digest, nothing of it is shown.
private struct FailureView: View {
    var body: some View {
        ContentUnavailableView {
            Label {
                Text("failure.title")
            } icon: {
                Image(.iconWarning)
            }
        } description: {
            Text("failure.body")
        }
        .background(Color(.anisBackground))
    }
}
