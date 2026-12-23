import AnisCore
import SwiftUI

struct GroupsView: View {
    @Environment(AppModel.self) private var app
    @State private var groups: [KhatmaGroup]?
    @State private var creates = false

    var body: some View {
        Group {
            if let groups, groups.isEmpty {
                EmptyScreen(art: .artGroupKhatma, title: "groups.first") {
                    Button {
                        creates = true
                    } label: {
                        IconLabel("groups.new", .iconPlus)
                    }.buttonStyle(.accent)
                }
            } else {
                List(groups ?? []) { group in
                    NavigationLink {
                        GroupView(id: group.id)
                    } label: {
                        row(group)
                    }
                    .plainRowStyle()
                }
                .listStyle(.plain)
                .anisBackground()
                .toolbar {
                    ToolbarItem {
                        Button {
                            creates = true
                        } label: {
                            IconLabel("groups.new", .iconPlus)
                        }
                    }
                }
            }
        }
        .navigationTitle("groups.title")
        .navigationBarTitleDisplayMode(.inline)
        .task(id: app.changes) { await load() }
        .nameAlert("groups.new", action: "group.create", isPresented: $creates) { name in
            guard let user = app.account?.id else { return }
            _ = try await app.write { try $0.groups.create(named: name, by: user) }
        }
    }

    private func row(_ group: KhatmaGroup) -> some View {
        RowOrColumn {
            InitialBadge(name: group.name)
            Text(verbatim: group.name).anisText(.label).foregroundStyle(Color(.anisText))
            Spacer(minLength: 0)
            Label {
                Text(group.people, format: .number)
            } icon: {
                Image(.iconGroup)
            }
            .anisText(.caption)
            .foregroundStyle(Color(.anisTextMuted))
            .accessibilityLabel(Text("groups.people \(group.people)"))
        }
    }

    private func load() async {
        guard let user = app.account?.id else { return }
        groups = (try? await app.read { try $0.groups.all(for: user) }) ?? []
    }
}

struct GroupView: View {
    let id: Int64

    @Environment(AppModel.self) private var app
    @Environment(\.dismiss) private var dismiss
    @State private var group: KhatmaGroup?
    @State private var people: [Member] = []
    @State private var question: Question?
    @State private var adds = false
    @State private var renames = false
    @State private var failed = false

    private enum Question: Equatable {
        case remove(Member)
        case handOver(Member)
        case leave, delete

        var isHandOver: Bool {
            if case .handOver = self { true } else { false }
        }
    }

    var body: some View {
        List {
            ForEach(people) { person in
                row(person)
                    .rowStyle()
                    .swipeActions {
                        if canManage(person) {
                            Button {
                                question = .remove(person)
                            } label: {
                                IconLabel("action.remove", .iconTrash)
                            }
                            .tint(Color(.anisDanger))
                        }
                    }
            }
            if group?.leads == true {
                Button {
                    adds = true
                } label: {
                    IconLabel("group.add", .iconUserPlus)
                }.rowStyle()
            }
        }
        .anisText(.body)
        .foregroundStyle(Color(.anisText))
        .anisBackground()
        .navigationTitle(group?.name ?? "")
        .navigationBarTitleDisplayMode(.inline)
        .toolbar { ToolbarItem { menu } }
        .task(id: app.changes) { await load() }
        .confirmationDialog(
            title,
            isPresented: Binding {
                question != nil
            } set: {
                if !$0 { question = nil }
            }, titleVisibility: .visible,
            presenting: question
        ) { question in
            Button(verb(question), role: question.isHandOver ? nil : .destructive) { Task { await answer(question) } }
        } message: {
            Text(consequence($0))
        }
        .nameAlert("group.rename", action: "action.save", isPresented: $renames) { name in
            guard let user = app.account?.id else { return }
            try await app.write { try $0.groups.rename(id, to: name, by: user) }
        }
        .sheet(isPresented: $adds) { AddMemberView(group: id) }
        .failureAlert($failed)
    }

    private func canManage(_ person: Member) -> Bool { group?.leads == true && person.id != app.account?.id }

    private func row(_ person: Member) -> some View {
        RowOrColumn {
            InitialBadge(name: person.name)
            Text(verbatim: person.name)
            Spacer(minLength: 0)
            if person.role == .leader {
                Text("role.leader").anisText(.caption).foregroundStyle(Color(.anisTextMuted))
            }
            if canManage(person) {
                Menu {
                    Button {
                        question = .handOver(person)
                    } label: {
                        IconLabel("group.handOver", .iconArch)
                    }
                    Button(role: .destructive) {
                        question = .remove(person)
                    } label: {
                        IconLabel("group.remove", .iconTrash)
                    }
                } label: {
                    Image(.iconMore).frame(width: Size.touch, height: Size.touch).contentShape(.rect)
                }
                .accessibilityLabel(Text("group.actions \(person.name)"))
            }
        }
        .alignmentGuide(.listRowSeparatorLeading) { $0[.leading] }
    }

    private var menu: some View {
        Menu {
            if group?.leads == true {
                Button {
                    renames = true
                } label: {
                    IconLabel("group.rename", .iconEdit)
                }
                Button(role: .destructive) {
                    question = .delete
                } label: {
                    IconLabel("group.delete", .iconTrash)
                }
            } else {
                Button(role: .destructive) {
                    question = .leave
                } label: {
                    IconLabel("group.leave", .iconLogout)
                }
            }
        } label: {
            IconLabel("action.more", .iconMore)
        }
    }

    private var title: LocalizedStringKey {
        switch question {
        case .remove(let person): "group.removeTitle \(person.name)"
        case .handOver(let person): "group.handOverTitle \(person.name)"
        case .leave: "group.leaveTitle \(group?.name ?? "")"
        case .delete: "group.deleteTitle \(group?.name ?? "")"
        case nil: ""
        }
    }

    private func consequence(_ question: Question) -> LocalizedStringKey {
        switch question {
        case .remove: "group.removeBody"
        case .handOver: "group.handOverBody"
        case .leave: "group.leaveBody"
        case .delete: "group.deleteBody"
        }
    }

    private func verb(_ question: Question) -> LocalizedStringKey {
        switch question {
        // One word: the system cuts a longer one in two at the largest text size.
        case .remove: "action.remove"
        case .handOver: "group.handOver"
        case .leave: "group.leave"
        case .delete: "action.delete"
        }
    }

    private func answer(_ question: Question) async {
        guard let user = app.account?.id else { return }
        do {
            try await app.write { [id] library in
                switch question {
                case .remove(let person): try library.groups.remove(person.id, from: id, by: user)
                case .handOver(let person): try library.groups.handOver(id, to: person.id, by: user)
                case .leave: try library.groups.remove(user, from: id, by: user)
                case .delete: try library.groups.delete(id, by: user)
                }
            }
        } catch {
            failed = true
        }
    }

    private func load() async {
        guard let user = app.account?.id,
            let found = try? await app.read({ [id] in try $0.groups.find(id, for: user) })
        else {
            dismiss()
            return
        }
        group = found
        people = (try? await app.read { [id] in try $0.groups.people(of: id, for: user) }) ?? []
    }
}

private struct AddMemberView: View {
    let group: Int64
    @Environment(AppModel.self) private var app
    @Environment(\.dismiss) private var dismiss
    @State private var email = ""
    @State private var problem: LocalizedStringKey?

    var body: some View {
        NavigationStack {
            AnisForm {
                Section {
                    FormField("account.email", .iconMail, text: $email, problem: nil)
                        .keyboardType(.emailAddress)
                        .textInputAutocapitalization(.never)
                        .autocorrectionDisabled()
                } footer: {
                    Text(problem ?? "group.addHelp")
                        .anisText(.caption)
                        .foregroundStyle(problem == nil ? Color(.anisTextMuted) : Color(.anisDanger))
                }
            }
            .navigationTitle("group.add")
            .navigationBarTitleDisplayMode(.inline)
            .saveToolbar(canSave: AccountForm.emailProblem(email) == nil) { await add() }
        }
        .presentationDetents([.medium])
    }

    private func add() async {
        guard let user = app.account?.id else { return }
        let (group, email) = (group, email)
        switch try? await app.write({ try $0.groups.add(email: email, to: group, by: user) }) {
        case .added: dismiss()
        case .alreadyMember: problem = "group.alreadyMember"
        case .unknownEmail: problem = "group.unknownEmail"
        case nil: problem = "failure.action"
        }
    }
}

extension View {
    /// Asks for the name of a group in a system alert.
    fileprivate func nameAlert(
        _ title: LocalizedStringKey, action: LocalizedStringKey, isPresented: Binding<Bool>,
        save: @escaping (String) async throws -> Void
    ) -> some View {
        modifier(NameAlert(title: title, action: action, isPresented: isPresented, save: save))
    }
}

private struct NameAlert: ViewModifier {
    let title: LocalizedStringKey
    let action: LocalizedStringKey
    @Binding var isPresented: Bool
    let save: (String) async throws -> Void
    @State private var name = ""
    @State private var failed = false

    func body(content: Content) -> some View {
        content
            .alert(title, isPresented: $isPresented) {
                TextField("group.name", text: $name)
                Button(action) {
                    let name = name
                    self.name = ""
                    Task {
                        do { try await save(name) } catch { failed = true }
                    }
                }
                .disabled(AccountForm.nameProblem(name) != nil)
                Button("action.cancel", role: .cancel) {}
            }
            .failureAlert($failed)
    }
}
