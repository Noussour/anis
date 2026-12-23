import SwiftUI

struct PlanView: View {
    @State private var model = PlanModel()
    @Environment(\.locale) private var locale

    var body: some View {
        Group {
            switch model.state {
            case .loading:
                ProgressView().frame(maxWidth: .infinity, maxHeight: .infinity)
            case .ready(let rows):
                list(rows)
            case .failed:
                ContentUnavailableView {
                    Label {
                        Text("plan.failure.title")
                    } icon: {
                        Image(.iconWarning)
                    }
                } description: {
                    Text("plan.failure.body")
                }
            }
        }
        .background(Color(.anisBackground))
        .navigationTitle("plan.title")
        .task { await model.load() }
    }

    private func list(_ rows: [PlanModel.Row]) -> some View {
        ScrollView {
            LazyVStack(spacing: Space.x3) {
                summary
                ForEach(rows, content: row)
                Text("plan.verified")
                    .anisText(.caption)
                    .foregroundStyle(Color(.anisTextMuted))
                    .multilineTextAlignment(.center)
                    .padding(Space.x4)
            }
            .padding(.horizontal, Space.x4)
        }
    }

    private var summary: some View {
        VStack(alignment: .leading, spacing: Space.x4) {
            Text("plan.example").anisText(.heading)
            HStack(alignment: .top, spacing: Space.x5) {
                figure(PlanModel.nights, "plan.nights")
                figure(PlanModel.rakaat, "plan.rakaat")
                figure(PlanModel.pages, "plan.pages")
            }
        }
        .foregroundStyle(Color(.anisOnHero))
        .frame(maxWidth: .infinity, alignment: .leading)
        .padding(Space.x5)
        .background(.dusk, in: .rect(cornerRadius: Radius.card))
    }

    private func figure(_ value: Int, _ label: LocalizedStringKey) -> some View {
        VStack(alignment: .leading, spacing: Space.x1) {
            Text(value, format: .number).anisText(.title)
            Text(label).anisText(.caption)
        }
        .accessibilityElement(children: .combine)
    }

    private func row(_ row: PlanModel.Row) -> some View {
        let surah = locale.language.languageCode == .arabic ? row.surahArabic : row.surahLatin
        return HStack(spacing: Space.x3) {
            StarBadge(number: row.id).accessibilityLabel(Text("plan.night \(row.id)"))
            VStack(alignment: .leading, spacing: Space.x1) {
                Text("plan.stop \(surah) \(row.verse)")
                    .anisText(.label)
                    .foregroundStyle(Color(.anisText))
                Text("plan.page \(row.page)")
                    .anisText(.caption)
                    .foregroundStyle(Color(.anisTextMuted))
            }
            Spacer(minLength: 0)
        }
        .padding(Space.x3)
        .background(Color(.anisSurface), in: .rect(cornerRadius: Radius.card))
        .overlay(
            RoundedRectangle(cornerRadius: Radius.card).strokeBorder(Color(.anisOutline), lineWidth: Stroke.hairline)
        )
        .accessibilityElement(children: .combine)
    }
}

#Preview { NavigationStack { PlanView() } }
