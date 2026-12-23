import SwiftUI
import UIKit

@main
struct AnisApp: App {
    @AppStorage("welcomeSeen") private var welcomeSeen = false

    init() {
        // SwiftUI has no modifier for the navigation title font.
        let bar = UINavigationBar.appearance()
        bar.largeTitleTextAttributes = Self.titleAttributes(.title, scaledLike: .largeTitle)
        bar.titleTextAttributes = Self.titleAttributes(.label, scaledLike: .headline)
    }

    var body: some Scene {
        WindowGroup {
            Group {
                if welcomeSeen {
                    NavigationStack { PlanView() }
                } else {
                    WelcomeView { welcomeSeen = true }
                }
            }
            .animation(.easeInOut(duration: Motion.calm.seconds), value: welcomeSeen)
            .tint(Color(.anisPrimary))
        }
    }

    private static func titleAttributes(_ style: TypeStyle, scaledLike reference: UIFont.TextStyle)
        -> [NSAttributedString.Key: Any]
    {
        guard let font = UIFont(name: style.fontName, size: style.size) else { return [:] }
        return [
            .font: UIFontMetrics(forTextStyle: reference).scaledFont(for: font),
            .foregroundColor: UIColor(resource: .anisText),
        ]
    }
}
