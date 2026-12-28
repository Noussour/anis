import AnisCore
import SwiftUI

/// Log in or create an account, in one sheet.
struct AccountEntryView: View {
    nonisolated enum Mode {
        case logIn, signUp
    }

    @State private var mode: Mode
    private let onDone: () -> Void

    @Environment(AppModel.self) private var app
    @Environment(Preferences.self) private var preferences
    @Environment(\.dismiss) private var dismiss
    @State private var name = ""
    @State private var email = ""
    @State private var password = ""
    @State private var confirmation = ""
    @State private var problems: [AccountForm.Field: Problem] = [:]
    @State private var isWrong = false
    @State private var isWorking = false
    @State private var failed = false

    init(mode: Mode, onDone: @escaping () -> Void = {}) {
        self.mode = mode
        self.onDone = onDone
    }

    var body: some View {
        NavigationStack {
            SceneList { isBeside in
                AnisForm {
                    Section {
                        if mode == .signUp {
                            FormField("account.name", .iconProfile, text: $name, problem: problems[.name])
                                .textContentType(.name)
                                .accessibilityIdentifier("account.name")
                        }
                        FormField("account.email", .iconMail, text: $email, problem: problems[.email])
                            .textContentType(.username)
                            .keyboardType(.emailAddress)
                            .textInputAutocapitalization(.never)
                            .autocorrectionDisabled()
                            .accessibilityIdentifier("account.email")
                        FormField(
                            "account.password", .iconKey, text: $password, problem: problems[.password], isSecret: true
                        )
                        .textContentType(mode == .signUp ? .newPassword : .password)
                        .accessibilityIdentifier("account.password")
                        if mode == .signUp {
                            FormField(
                                "account.passwordAgain", .iconKey, text: $confirmation,
                                problem: problems[.confirmation],
                                isSecret: true
                            )
                            .textContentType(.newPassword)
                            .accessibilityIdentifier("account.passwordAgain")
                        }
                        if isWrong {
                            Label {
                                Text("account.wrong")
                            } icon: {
                                Image(.iconWarning)
                            }
                            .anisText(.caption)
                            .foregroundStyle(Color(.anisDanger))
                            .accessibilityIdentifier("account.wrong")
                        }
                    } header: {
                        if !isBeside { badge.padding(.vertical, Space.x6) }
                    } footer: {
                        if mode == .signUp {
                            Label {
                                Text("account.onThisPhone")
                            } icon: {
                                Image(.iconLock)
                            }.anisText(.caption)
                        }
                    }
                    Section {
                        Button {
                            submit()
                        } label: {
                            if isWorking {
                                ProgressView()
                            } else {
                                Text(mode == .signUp ? "account.signUp" : "account.logIn")
                            }
                        }
                        .buttonStyle(.accent)
                        .disabled(isWorking)
                        .accessibilityIdentifier("account.submit")
                        Button(mode == .signUp ? "account.haveOne" : "account.signUp") {
                            mode = mode == .signUp ? .logIn : .signUp
                            problems = [:]
                            isWrong = false
                        }
                        .anisText(.label)
                        .foregroundStyle(Color(.anisText))
                        .frame(maxWidth: .infinity, minHeight: Size.touch)
                        .buttonStyle(.plain)
                    }
                    .listRowBackground(Color.clear)
                    .listRowInsets(EdgeInsets())
                    .listRowSeparator(.hidden)
                }
            } picture: {
                badge.padding(Space.x4).starry(150)
            }
            .motion(Motion.calm, value: mode)
            .submitLabel(.done)
            .onSubmit(submit)
            .navigationTitle(mode == .signUp ? "account.signUp" : "account.logIn")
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
        .failureAlert($failed)
    }

    private var badge: some View { InitialBadge(name: name).scaleEffect(1.6).frame(maxWidth: .infinity) }

    private func submit() {
        isWrong = false
        problems =
            mode == .signUp
            ? AccountForm.signUp(name: name, email: email, password: password, confirmation: confirmation)
            : AccountForm.logIn(email: email, password: password)
        guard problems.isEmpty else { return }
        isWorking = true
        Task {
            await enter()
            isWorking = false
        }
    }

    private func enter() async {
        let (mode, name, email, password, city) = (mode, name, email, password, preferences.guestCity)
        do {
            let account = try await app.updateAccount { library in
                mode == .signUp
                    ? try library.accounts.signUp(
                        name: name, email: email, password: password, city: city, school: .maliki)
                    : try library.accounts.logIn(email: email, password: password)
            }
            if account == nil {
                isWrong = true
            } else {
                dismiss()
                onDone()
            }
        } catch AccountRepository.Failure.emailTaken {
            problems[.email] = .emailTaken
        } catch {
            failed = true
        }
    }
}

/// A field with its icon and, under it, why its value is refused.
struct FormField: View {
    let title: LocalizedStringKey
    let icon: ImageResource
    @Binding var text: String
    let problem: Problem?
    let isSecret: Bool

    init(
        _ title: LocalizedStringKey, _ icon: ImageResource, text: Binding<String>, problem: Problem?,
        isSecret: Bool = false
    ) {
        self.title = title
        self.icon = icon
        _text = text
        self.problem = problem
        self.isSecret = isSecret
    }

    var body: some View {
        VStack(alignment: .leading, spacing: Space.x1) {
            HStack(spacing: Space.x3) {
                Image(icon).foregroundStyle(Color(.anisTextMuted)).accessibilityHidden(true)
                let prompt = Text(title).foregroundStyle(Color(.anisTextMuted))
                if isSecret {
                    SecureField(title, text: $text, prompt: prompt)
                } else {
                    TextField(title, text: $text, prompt: prompt)
                }
            }
            .accessibilityLabel(title)
            .frame(minHeight: 32)
            if let problem { ProblemText(problem: problem) }
        }
    }
}
