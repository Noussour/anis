import AnisCore
import SwiftUI

struct KhatmasView: View {
    @Environment(AppModel.self) private var app
    @State private var khatmas: [Khatma]?
    /// Known after a search without any condition. While a search is being cleared, an empty list says nothing yet.
    @State private var hasNone = false
    @State private var filter = KhatmaFilter()
    @State private var creates = false
    @State private var filters = false
    @State private var signsUp = false
    @State private var selection: Int64?
    @Environment(\.horizontalSizeClass) private var width

    var body: some View {
        Group {
            if app.account == nil {
                NavigationStack { guest.navigationTitle("tab.khatmas").toolbarTitleDisplayMode(.inlineLarge) }
            } else if let khatmas {
                if hasNone {
                    NavigationStack { empty.navigationTitle("tab.khatmas").toolbarTitleDisplayMode(.inlineLarge) }
                } else {
                    listAndDetail(khatmas)
                }
            } else {
                Color(.anisBackground).ignoresSafeArea()
            }
        }
        .task(id: Query(filter: filter, changes: app.changes)) { await load() }
        .sheet(isPresented: $creates) { KhatmaForm(khatma: nil) }
        .sheet(isPresented: $filters) { KhatmaFilterSheet(filter: $filter) }
        .sheet(isPresented: $signsUp) { AccountEntryView(mode: .signUp) }
    }

    private struct Query: Equatable {
        let filter: KhatmaFilter
        let changes: Int
    }

    private var guest: some View {
        EmptyScreen(art: .artEmptyKhatma, title: "khatmas.first") {
            Button("account.signUp") { signsUp = true }.buttonStyle(.accent).accessibilityIdentifier("khatmas.signUp")
            NavigationLink {
                KhatmaView(id: nil)
            } label: {
                IconLabel("home.example", .iconMoon)
            }.buttonStyle(.quiet).accessibilityIdentifier("khatmas.example")
        }
    }

    private var empty: some View {
        EmptyScreen(art: .artEmptyKhatma, title: "khatmas.first") {
            Button {
                creates = true
            } label: {
                IconLabel("khatmas.new", .iconPlus)
            }.buttonStyle(.accent).accessibilityIdentifier("khatmas.create")
        }
    }

    /// Side by side in a wide window, one after the other in a narrow one.
    private func listAndDetail(_ khatmas: [Khatma]) -> some View {
        ListAndDetail {
            list(khatmas).navigationTitle("tab.khatmas").toolbarTitleDisplayMode(.inlineLarge)
        } detail: {
            if let selection {
                KhatmaView(id: selection) { self.selection = nil }.id(selection)
            } else {
                Color(.anisBackground).ignoresSafeArea()
            }
        }
        .onChange(of: [width == .regular, selection == nil], initial: true) {
            // Next to the list, an empty place would say nothing.
            if width == .regular, selection == nil { selection = khatmas.first?.id }
        }
    }

    private func list(_ khatmas: [Khatma]) -> some View {
        List(khatmas, selection: $selection) { khatma in
            NavigationLink(value: khatma.id) { KhatmaRow(khatma: khatma) }
                .accessibilityIdentifier("khatmas.row")
                .navigationLinkIndicatorVisibility(.hidden)
                .plainRowStyle(isSelected: width == .regular && khatma.id == selection)
        }
        .listStyle(.plain)
        .anisBackground()
        .overlay {
            if khatmas.isEmpty {
                ContentUnavailableView {
                    IconLabel("search.nothing", .iconSearch)
                } actions: {
                    Button("filter.clear") { filter = KhatmaFilter() }.buttonStyle(.quiet)
                }
            }
        }
        .searchable(text: $filter.text, prompt: "khatmas.search")
        .toolbar {
            ToolbarItem {
                Button {
                    filters = true
                } label: {
                    IconLabel("filter.title", .iconFilter)
                }
                .overlay(alignment: .topTrailing) {
                    if filter.hasConditions { Circle().fill(Color(.anisAccent)).frame(width: 8, height: 8) }
                }
            }
            ToolbarItem {
                Button {
                    creates = true
                } label: {
                    IconLabel("khatmas.new", .iconPlus)
                }
                .accessibilityIdentifier("khatmas.create")
            }
        }
    }

    private func load() async {
        guard let user = app.account?.id else {
            khatmas = nil
            return
        }
        let filter = filter
        let found = (try? await app.read { try $0.khatmas.list(for: user, matching: filter) }) ?? []
        // A newer search is already on its way.
        guard !Task.isCancelled else { return }
        khatmas = found
        hasNone = found.isEmpty && !filter.hasConditions && filter.text.isEmpty
    }
}

private struct KhatmaRow: View {
    let khatma: Khatma
    @Environment(\.locale) private var locale

    var body: some View {
        HStack(spacing: Space.x3) {
            ProgressRing(percent: khatma.percent)
            VStack(alignment: .leading, spacing: 0) {
                Text(verbatim: khatma.draft.name).anisText(.label).foregroundStyle(Color(.anisText))
                ViewThatFits(in: .horizontal) {
                    HStack(spacing: Space.x3) { facts }
                    VStack(alignment: .leading, spacing: Space.x1) { facts }.fixedSize(
                        horizontal: false, vertical: true)
                }
                .anisText(.caption)
                .foregroundStyle(Color(.anisTextMuted))
            }
            Spacer(minLength: 0)
            if khatma.status == .paused {
                Image(.iconPause).foregroundStyle(Color(.anisTextMuted)).accessibilityLabel("khatma.paused")
            }
        }
        .padding(.vertical, Space.x1)
        .accessibilityElement(children: .combine)
    }

    @ViewBuilder private var facts: some View {
        Text(Double(khatma.percent) / 100, format: .percent)
        Text(khatma.draft.firstEvening.formatted(.dateTime.day().month().year(), in: locale))
        if let group = khatma.groupName {
            HStack(spacing: Space.x1) {
                Image(.iconGroup).resizable().frame(width: 16, height: 16)
                Text(verbatim: group)
            }
        }
    }
}

private struct KhatmaFilterSheet: View {
    @Binding var filter: KhatmaFilter
    @Environment(\.dismiss) private var dismiss

    var body: some View {
        NavigationStack {
            AnisForm {
                Section {
                    Picker(selection: $filter.sort) {
                        Text("sort.date").tag(KhatmaFilter.Sort.startDate)
                        Text("sort.name").tag(KhatmaFilter.Sort.name)
                        Text("sort.progress").tag(KhatmaFilter.Sort.progress)
                    } label: {
                        IconLabel("filter.sort", .iconSort)
                    }
                    Toggle("sort.descending", isOn: $filter.descending)
                }
                Section {
                    Picker(selection: $filter.inGroup) {
                        Text("filter.any").tag(Bool?.none)
                        Text("khatma.alone").tag(Bool?.some(false))
                        Text("khatma.group").tag(Bool?.some(true))
                    } label: {
                        IconLabel("filter.type", .iconGroup)
                    }
                    Picker(selection: $filter.status) {
                        Text("filter.any").tag(Khatma.Status?.none)
                        Text("khatma.active").tag(Khatma.Status?.some(.active))
                        Text("khatma.paused").tag(Khatma.Status?.some(.paused))
                        Text("khatma.finished").tag(Khatma.Status?.some(.finished))
                    } label: {
                        IconLabel("filter.status", .iconInfo)
                    }
                }
                Section {
                    OptionalDate(title: "filter.from", day: $filter.from)
                    OptionalDate(title: "filter.to", day: $filter.to)
                }
            }
            .navigationTitle("filter.title")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("filter.clear") {
                        let text = filter.text
                        filter = KhatmaFilter()
                        filter.text = text
                    }
                }
                ToolbarItem(placement: .confirmationAction) {
                    Button {
                        dismiss()
                    } label: {
                        IconLabel("action.done", .iconCheck)
                    }
                }
            }
        }
        .presentationDetents([.medium, .large])
    }
}

private struct OptionalDate: View {
    let title: LocalizedStringKey
    @Binding var day: Day?

    var body: some View {
        Toggle(
            isOn: Binding {
                day != nil
            } set: {
                day = $0 ? .today : nil
            }
        ) { IconLabel(title, .iconCalendar) }
        if let day {
            DatePicker(
                title,
                selection: Binding {
                    day.startInUTC
                } set: {
                    self.day = Day($0, secondsFromUTC: 0)
                },
                displayedComponents: .date
            )
            .labelsHidden()
            .environment(\.timeZone, .gmt)
        }
    }
}
