import XCTest

/// The app in the hands of a person. Everything is found by its identifier, never by its words, and nothing here reads
/// the text of the Quran.
@MainActor
final class Phone {
    enum Language: String {
        case arabic = "ar"
        case english = "en"
    }

    static let patience: TimeInterval = 20

    let app = XCUIApplication()

    /// Opens an app that nobody has used. Its data goes in an empty place with a new name, see `Storage` in the app.
    init(_ language: Language = .arabic, largestText: Bool = false) {
        app.launchEnvironment["ANIS_TEST_STORAGE"] = "test-\(UUID().uuidString)"
        app.launchArguments = ["-AppleLanguages", "(\(language.rawValue))", "-AppleLocale", "\(language.rawValue)_DZ"]
        if largestText {
            app.launchArguments += [
                "-UIPreferredContentSizeCategoryName", "UICTContentSizeCategoryAccessibilityXXXL",
            ]
        }
        app.launch()
    }

    /// Closes the app at once, then opens it with the same data.
    func closeAndOpenAgain() {
        app.terminate()
        app.launch()
    }

    // MARK: Finding

    subscript(_ identifier: String) -> XCUIElement {
        app.descendants(matching: .any).matching(identifier: identifier).firstMatch
    }

    @discardableResult
    func see(_ identifier: String, file: StaticString = #filePath, line: UInt = #line) -> XCUIElement {
        let element = self[identifier]
        wait(for: "\(identifier) to be on the screen", file: file, line: line) { element.exists }
        return element
    }

    func doNotSee(_ identifier: String, file: StaticString = #filePath, line: UInt = #line) {
        let element = self[identifier]
        wait(for: "\(identifier) to leave the screen", file: file, line: line) { !element.exists }
    }

    /// Looks at once, then ten times a second. The waits of XCTest look once a second, which doubles the time of a run.
    func wait(for what: String, file: StaticString = #filePath, line: UInt = #line, until isTrue: () -> Bool) {
        let end = Date(timeIntervalSinceNow: Self.patience)
        while !isTrue() {
            guard Date.now < end else { return XCTFail("Waited for \(what)", file: file, line: line) }
            RunLoop.current.run(until: Date(timeIntervalSinceNow: 0.1))
        }
    }

    /// Until two pictures in a row are the same.
    func waitUntilStill(file: StaticString = #filePath, line: UInt = #line) {
        var last: Data?
        wait(for: "the screen to stop moving", file: file, line: line) {
            let now = self.app.screenshot().pngRepresentation
            defer { last = now }
            return now == last
        }
    }

    /// The frames of everything whose identifier starts like this.
    func frames(of prefix: String) -> [CGRect] {
        (try? app.snapshot().all { $0.identifier.hasPrefix(prefix) }.map(\.frame)) ?? []
    }

    // MARK: Touching

    /// Taps it when a finger could, and scrolls to it first when it is under the edge of the screen.
    func tap(_ identifier: String, file: StaticString = #filePath, line: UInt = #line) {
        let element = see(identifier, file: file, line: line)
        reach(element, file: file, line: line)
        element.tap()
    }

    func reach(_ element: XCUIElement, file: StaticString = #filePath, line: UInt = #line) {
        for _ in 0..<8 where !element.isHittable { app.swipeUp(velocity: .slow) }
        wait(for: "\(element) to be reachable", file: file, line: line) { element.exists && element.isHittable }
    }

    func write(_ text: String, in identifier: String, file: StaticString = #filePath, line: UInt = #line) {
        // The icon and the problem of a field have its identifier too.
        let kinds: [XCUIElement.ElementType] = [.textField, .secureTextField]
        see(identifier, file: file, line: line)
        let field = kinds.map { app.descendants(matching: $0).matching(identifier: identifier).firstMatch }
            .first(where: \.exists)
        guard let field else { return XCTFail("\(identifier) is not a field", file: file, line: line) }
        field.tap()
        field.typeText(text)
    }

    /// The same, in place of what is there.
    func rewrite(_ text: String, in identifier: String, file: StaticString = #filePath, line: UInt = #line) {
        let delete = String(repeating: XCUIKeyboardKey.delete.rawValue, count: 20)
        write(delete + text, in: identifier, file: file, line: line)
    }

    /// Says yes to the system, which asks only once for each installation, and not always at once.
    func allowNotifications(
        until what: String, file: StaticString = #filePath, line: UInt = #line, _ isTrue: () -> Bool
    ) {
        let question = XCUIApplication(bundleIdentifier: "com.apple.springboard").alerts.firstMatch
        wait(for: what, file: file, line: line) {
            if question.exists { question.buttons.element(boundBy: 1).tap() }
            return isTrue()
        }
    }

    // MARK: Going somewhere

    func start(file: StaticString = #filePath, line: UInt = #line) {
        tap("welcome.start", file: file, line: line)
        see("home.pray", file: file, line: line)
    }

    struct Person {
        let name = "Test"
        let email = "test@example.com"
        /// Digits only: with an Arabic keyboard, the Simulator loses Latin letters in a password field.
        let password = "1234567890"
    }

    /// From the profile of a guest.
    func signUp(_ person: Person = Person(), file: StaticString = #filePath, line: UInt = #line) {
        tap("tab.profile", file: file, line: line)
        tap("profile.signUp", file: file, line: line)
        write(person.name, in: "account.name", file: file, line: line)
        write(person.email, in: "account.email", file: file, line: line)
        write(String(person.password.prefix(1)), in: "account.password", file: file, line: line)
        // At the first letter of a new password, the system offers its own and covers the form.
        if app.buttons["GenerateStrongPasswordButton"].waitForExistence(timeout: Self.patience) {
            // On a busy computer the sheet is still moving, and the first tap can miss it.
            wait(for: "the password of the system to close", file: file, line: line) {
                guard self.app.buttons["GenerateStrongPasswordButton"].exists else { return true }
                let close = self.app.buttons["xmark"]
                // With the largest text, the system says that nothing can touch it. A finger can.
                if close.exists { close.coordinate(withNormalizedOffset: CGVector(dx: 0.5, dy: 0.5)).tap() }
                return false
            }
        }
        rewrite(person.password, in: "account.password", file: file, line: line)
        // The return key sends the form, as for a person who does not close the keyboard.
        write(person.password + "\n", in: "account.passwordAgain", file: file, line: line)
        see("profile.person", file: file, line: line)
    }

    /// A tarawih khatma with the values that the form proposes. It starts tonight.
    func createKhatma(file: StaticString = #filePath, line: UInt = #line) {
        tap("tab.khatmas", file: file, line: line)
        tap("khatmas.create", file: file, line: line)
        // Outside Sha'ban and Ramadan the form proposes a daily one (AC-010-3).
        tap("form.kind.TARAWIH", file: file, line: line)
        tap("form.save", file: file, line: line)
        see("khatmas.hero", file: file, line: line)
    }

    // MARK: Praying

    /// Where the text stands: a page of the prayer, and its first line on the screen. The app names the page like this, so
    /// nothing here reads a verse.
    struct Place: Comparable {
        let page: Int
        let line: Int

        init?(_ identifier: String) {
            let numbers = identifier.split(separator: ".").compactMap { Int($0) }
            guard identifier.hasPrefix("prayer."), numbers.count == 2 else { return nil }
            (page, line) = (numbers[0], numbers[1])
        }

        static func < (left: Place, right: Place) -> Bool { (left.page, left.line) < (right.page, right.line) }
    }

    private var place: Place? {
        let page = app.descendants(matching: .any).matching(NSPredicate(format: "identifier BEGINSWITH 'prayer.'"))
        return page.firstMatch.exists ? Place(page.firstMatch.identifier) : nil
    }

    /// The place once it is another one than `old`.
    @discardableResult
    func place(after old: Place? = nil, file: StaticString = #filePath, line: UInt = #line) -> Place? {
        var now: Place?
        wait(for: "the text to move", file: file, line: line) {
            now = self.place
            return now != nil && now != old
        }
        return now
    }

    func tapForward() { app.coordinate(withNormalizedOffset: CGVector(dx: 0.5, dy: 0.8)).tap() }
    func tapBack() { app.coordinate(withNormalizedOffset: CGVector(dx: 0.5, dy: 0.3)).tap() }
}

extension XCUIElementSnapshot {
    /// Itself and everything inside it that is wanted.
    fileprivate func all(_ isWanted: (any XCUIElementSnapshot) -> Bool) -> [any XCUIElementSnapshot] {
        (isWanted(self) ? [self] : []) + children.flatMap { $0.all(isWanted) }
    }
}
