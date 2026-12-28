import AnisCore
import SwiftUI

struct ProfileView: View {
    @Environment(AppModel.self) private var app
    @State private var entry: AccountEntryView.Mode?

    var body: some View {
        SceneList { isBeside in
            list(isBeside)
        } picture: {
            if let account = app.account { personOnSky(account) } else { guest }
        }
        .anisText(.body)
        .foregroundStyle(Color(.anisText))
        .navigationTitle("tab.profile")
        .sheet(item: $entry) { AccountEntryView(mode: $0) }
    }

    private func list(_ isBeside: Bool) -> some View {
        List {
            if !isBeside {
                Section {
                    if let account = app.account { person(account) } else { guest }
                }
                .listRowBackground(Color.clear)
                .listRowSeparator(.hidden)
            }
            Section {
                if app.account != nil {
                    NavigationLink {
                        GroupsView()
                    } label: {
                        IconLabel("groups.title", .iconGroup)
                    }
                    NavigationLink {
                        PasswordView()
                    } label: {
                        IconLabel("password.title", .iconKey)
                    }
                }
                NavigationLink {
                    SettingsView()
                } label: {
                    IconLabel("settings.title", .iconSettings)
                }
                .accessibilityIdentifier("profile.settings")
            }
            .rowStyle()
            if app.account != nil {
                Section {
                    Button {
                        Task { try? await app.updateAccount { try $0.accounts.logOut() } }
                    } label: {
                        IconLabel("account.logOut", .iconLogout)
                    }
                    .accessibilityIdentifier("profile.logOut")
                }
                .rowStyle()
            }
        }
        .labelStyle(MenuLabelStyle())
        .anisBackground()
    }

    private func person(_ account: Account) -> some View {
        NavigationLink {
            EditProfileView(account: account)
        } label: {
            RowOrColumn {
                InitialBadge(name: account.name)
                VStack(alignment: .leading, spacing: Space.x1) {
                    Text(verbatim: account.name).anisText(.heading)
                    Text(verbatim: account.email)
                        .anisText(.caption)
                        .foregroundStyle(Color(.anisTextMuted))
                        .lineLimit(1)
                        .minimumScaleFactor(0.5)
                }
            }
            .padding(.vertical, Space.x2)
        }
        .accessibilityHint("action.edit")
        .accessibilityIdentifier("profile.person")
    }

    private func personOnSky(_ account: Account) -> some View {
        VStack(spacing: Space.x3) {
            InitialBadge(name: account.name).scaleEffect(1.6).padding(Space.x4)
            Text(verbatim: account.name).skyTitle()
            Text(verbatim: account.email).anisText(.label).foregroundStyle(Color(.anisOnSkyMuted))
            NavigationLink {
                EditProfileView(account: account)
            } label: {
                IconLabel("action.edit", .iconEdit)
            }
            .buttonStyle(.quietOnSky)
            .padding(.top, Space.x2)
        }
    }

    private var guest: some View {
        VStack(spacing: Space.x4) {
            Image(.artGroupKhatma).resizable().scaledToFit().frame(maxWidth: 220, maxHeight: 180).accessibilityHidden(
                true)
            Button("account.signUp") { entry = .signUp }.buttonStyle(.accent).accessibilityIdentifier("profile.signUp")
            Button("account.logIn") { entry = .logIn }.buttonStyle(.quiet).accessibilityIdentifier("profile.logIn")
        }
        .frame(maxWidth: .infinity)
    }
}

extension AccountEntryView.Mode: Identifiable {
    var id: Self { self }
}

struct EditProfileView: View {
    @State private var account: Account
    @State private var problems: [AccountForm.Field: Problem] = [:]
    @State private var deletes = false
    @State private var failed = false
    @Environment(AppModel.self) private var app
    @Environment(\.dismiss) private var dismiss
    @Environment(\.locale) private var locale

    init(account: Account) {
        self.account = account
    }

    var body: some View {
        AnisForm {
            Section {
                FormField("account.name", .iconProfile, text: $account.name, problem: problems[.name])
                    .textContentType(.name)
                FormField("account.email", .iconMail, text: $account.email, problem: problems[.email])
                    .keyboardType(.emailAddress)
                    .textInputAutocapitalization(.never)
                    .autocorrectionDisabled()
            }
            Section {
                CityPicker(code: $account.city)
                Picker(selection: $account.school) {
                    ForEach(School.allCases, id: \.self) { Text($0.name).tag($0) }
                } label: {
                    IconLabel("account.school", .iconArch)
                }
            }
            Section {
                Button(role: .destructive) {
                    deletes = true
                } label: {
                    IconLabel("account.delete", .iconTrash)
                }
                .foregroundStyle(Color(.anisDanger))
            }
        }
        .navigationTitle("profile.edit")
        .navigationBarTitleDisplayMode(.inline)
        .toolbar {
            ToolbarItem(placement: .confirmationAction) {
                Button {
                    Task { await save() }
                } label: {
                    IconLabel("action.save", .iconCheck)
                }
            }
        }
        .sheet(isPresented: $deletes) { DeleteAccountView(account: account) }
        .failureAlert($failed)
    }

    private func save() async {
        problems = AccountForm.profile(name: account.name, email: account.email)
        guard problems.isEmpty else { return }
        let account = account
        do {
            try await app.updateAccount { try $0.accounts.update(account) }
            dismiss()
        } catch AccountRepository.Failure.emailTaken {
            problems[.email] = .emailTaken
        } catch {
            failed = true
        }
    }
}

extension School {
    var name: LocalizedStringResource {
        switch self {
        case .maliki: "school.maliki"
        case .hanafi: "school.hanafi"
        case .shafii: "school.shafii"
        case .hanbali: "school.hanbali"
        }
    }
}

struct PasswordView: View {
    @Environment(AppModel.self) private var app
    @Environment(\.dismiss) private var dismiss
    @State private var current = ""
    @State private var new = ""
    @State private var confirmation = ""
    @State private var problems: [AccountForm.Field: Problem] = [:]
    @State private var isWorking = false
    @State private var failed = false

    var body: some View {
        AnisForm {
            FormField(
                "password.current", .iconLock, text: $current, problem: problems[.currentPassword], isSecret: true
            )
            .textContentType(.password)
            FormField("password.new", .iconKey, text: $new, problem: problems[.password], isSecret: true)
                .textContentType(.newPassword)
            FormField(
                "account.passwordAgain", .iconKey, text: $confirmation, problem: problems[.confirmation], isSecret: true
            )
            .textContentType(.newPassword)
        }
        .navigationTitle("password.title")
        .navigationBarTitleDisplayMode(.inline)
        .toolbar {
            ToolbarItem(placement: .confirmationAction) {
                Button {
                    Task { await save() }
                } label: {
                    IconLabel("action.save", .iconCheck)
                }.disabled(isWorking)
            }
        }
        .failureAlert($failed)
    }

    private func save() async {
        problems = AccountForm.changePassword(current: current, new: new, confirmation: confirmation)
        guard problems.isEmpty, let user = app.account?.id else { return }
        isWorking = true
        defer { isWorking = false }
        let (current, new) = (current, new)
        do {
            if try await app.read({ try $0.accounts.changePassword(of: user, from: current, to: new) }) {
                dismiss()
            } else {
                problems[.currentPassword] = .wrongPassword
            }
        } catch {
            failed = true
        }
    }
}

/// Deleting asks for the password, because it cannot be undone.
private struct DeleteAccountView: View {
    let account: Account
    @Environment(AppModel.self) private var app
    @Environment(\.dismiss) private var dismiss
    @State private var password = ""
    @State private var problem: Problem?
    @State private var leads = false
    @State private var isWorking = false
    @State private var failed = false

    var body: some View {
        NavigationStack {
            AnisForm {
                Section {
                    FormField("account.password", .iconLock, text: $password, problem: problem, isSecret: true)
                        .textContentType(.password)
                } footer: {
                    Text(leads ? "account.deleteLeader" : "account.deleteBody").anisText(.caption)
                }
                Button(role: .destructive) {
                    Task { await delete() }
                } label: {
                    IconLabel("account.delete", .iconTrash)
                }
                .foregroundStyle(Color(.anisDanger))
                .disabled(password.isEmpty || isWorking)
            }
            .navigationTitle("account.delete")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button {
                        dismiss()
                    } label: {
                        IconLabel("action.cancel", .iconClose)
                    }
                }
            }
        }
        .presentationDetents([.medium])
        .failureAlert($failed)
    }

    private func delete() async {
        isWorking = true
        defer { isWorking = false }
        do {
            switch try await app.delete(account, password: password) {
            case .deleted: dismiss()
            case .wrongPassword: problem = .wrongPassword
            case .leadsAGroup: leads = true
            }
        } catch {
            failed = true
        }
    }
}
