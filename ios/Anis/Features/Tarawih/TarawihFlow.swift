import AnisCore
import SwiftUI

/// Prepare, pray, confirm. Nothing is asked after the prayer starts.
struct TarawihFlow: View {
    private enum Stage {
        /// Nil outside a khatma.
        case prepare(KhatmaPlan?)
        case pray(PrayerDraft)
        case confirm(PrayerDraft)
    }

    @State private var stage: Stage
    @Environment(AppModel.self) private var app
    @Environment(Preferences.self) private var preferences
    @Environment(\.dismiss) private var dismiss

    init(entry: TarawihEntry) {
        stage =
            switch entry {
            case .prepare(let plan): .prepare(plan)
            case .now: .prepare(nil)
            case .confirm(let draft): .confirm(draft)
            }
    }

    var body: some View {
        switch stage {
        case .prepare(let plan):
            NavigationStack {
                PrepareView(plan: plan) { draft in
                    app.save(draft)
                    stage = .pray(draft)
                }
            }
        case .pray(let draft):
            PrayerView(draft: draft) { stage = .confirm(app.draft ?? draft) }
        case .confirm(let draft):
            NavigationStack {
                SummaryView(draft: draft) {
                    stage = .pray(draft)
                } close: {
                    // The next reading goes on from here.
                    if draft.night.isAnywhere, !draft.isEveryday, draft.row > 0 {
                        preferences.startVerse = min(draft.row + 1, app.index.verses)
                    }
                    app.save(nil)
                    dismiss()
                }
            }
        }
    }
}
