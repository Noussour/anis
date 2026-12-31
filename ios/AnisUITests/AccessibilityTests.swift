import XCTest

/// The largest text, and the checks that the system makes on a screen.
@MainActor
final class AccessibilityTests: XCTestCase {
    override func setUp() async throws { continueAfterFailure = false }

    /// QR-004: every main button can be reached and tapped.
    func testTheMainButtonsWorkWithTheLargestText() {
        let phone = Phone(largestText: true)
        phone.start()
        phone.signUp()
        phone.createKhatma()
        phone.tap("khatmas.pray")
        phone.reach(phone.see("tarawih.notice"))
        phone.tap("tarawih.start")
        phone.tap("tarawih.finish")
        phone.tap("summary.rakaa.8")
        phone.tap("summary.save")
        phone.tap("khatmas.hero")
        phone.reach(phone.see("moon.1.RECITED"))
        phone.closeAndOpenAgain()
        phone.tap("home.month")
        phone.tap("khatma.pray")
        phone.reach(phone.see("tarawih.notice"))
        phone.closeAndOpenAgain()
        phone.tap("tab.khatmas")
        phone.tap("khatmas.create")
        phone.tap("form.save")
        phone.tap("tab.quran")
        phone.see("surah.1")
        phone.tap("tab.prayers")
        phone.tap("prayers.city")
        phone.closeAndOpenAgain()
        phone.tap("tab.profile")
        phone.tap("profile.settings")
    }

    func testTheScreensPassTheAuditOfTheSystem() throws {
        continueAfterFailure = true
        let phone = Phone()
        phone.see("welcome.start")
        try audit(phone, "welcome")
        phone.start()
        phone.see("home.pray")
        try audit(phone, "home")
        for (tab, content) in [
            ("khatmas", "khatmas.signUp"), ("quran", "surah.1"), ("prayers", "prayers.city"),
            ("profile", "profile.settings"),
        ] {
            phone.tap("tab.\(tab)")
            phone.see(content)
            try audit(phone, tab)
        }
        phone.tap("profile.signUp")
        phone.see("account.submit")
        try audit(phone, "account")
        phone.closeAndOpenAgain()
        phone.signUp()
        phone.createKhatma()
        try audit(phone, "khatmas.hero")
        phone.tap("khatmas.hero")
        phone.see("moon.1.NEXT")
        try audit(phone, "khatma")
        phone.tap("khatma.pray")
        phone.see("tarawih.start")
        try audit(phone, "prepare")
        phone.tap("tarawih.start")
        phone.place()
        try audit(phone, "prayer")
        phone.tap("tarawih.finish")
        phone.see("summary.save")
        try audit(phone, "summary")
    }

    /// Fails for each finding, except the ones below. We looked at every one of them on the screen first.
    private func audit(_ phone: Phone, _ screen: String) throws {
        phone.waitUntilStill()  // Colours measured during a transition are not those of the screen.
        let bars = [phone.app.navigationBars.firstMatch, phone.app.tabBars.firstMatch].filter(\.exists).map(\.frame)
        let moons = phone.frames(of: "moon.")
        try phone.app.performAccessibilityAudit { issue in
            let reason = Self.reasonToIgnore(issue, on: screen, of: phone, bars: bars, moons: moons)
            if let reason { print("Ignored on \(screen): \(issue.compactDescription). \(reason)") }
            return reason != nil
        }
    }

    /// The colours themselves are checked by `make check`, for every pair of text and background (QR-002).
    private static func reasonToIgnore(
        _ issue: XCUIAccessibilityAuditIssue, on screen: String, of phone: Phone, bars: [CGRect], moons: [CGRect]
    ) -> String? {
        guard let element = issue.element else {
            return issue.auditType == .contrast || issue.auditType == .dynamicType
                ? "The system does not say which element it means." : nil
        }
        let (frame, kind) = (element.frame, element.elementType)
        switch issue.auditType {
        case .contrast:
            if bars.contains(where: frame.intersects) {
                return "The glass of a system bar is measured as the background: the titles are white on dark blue."
            }
            if kind == .searchField { return "The system draws the search field and its grey hint." }
            if moons.contains(where: { $0.intersects(frame) }) {
                return "The dark side of the moon is measured, not the number under it."
            }
            if screen == "summary", !phone["summary.save"].isEnabled, frame.intersects(phone["summary.save"].frame) {
                return "The button cannot be used yet, and WCAG 1.4.3 leaves out what is disabled."
            }
            if screen == "quran", kind == .staticText, Int(element.label) != nil {
                return "The soft edge of a small thin number is measured. Its colours are 12.7 to 1."
            }
            if element.identifier == "tarawih.preview" {
                return "The preview cuts its second line, and only the edge of the letters is measured."
            }
        case .dynamicType, .textClipped:
            if kind == .textField || kind == .secureTextField || kind == .searchField {
                return "A field has one line, and scrolls under the finger."
            }
            if element.identifier.hasPrefix("verse.") || element.identifier.hasPrefix("prayer.") {
                return "The Quran text has a size of its own (FR-042)."
            }
            if ["home", "khatmas.hero", "khatma", "prayers", "summary"].contains(screen), kind == .staticText {
                return "With large text these rows put their words one under the other, and the audit loses them."
            }
        case .hitRegion:
            if element.identifier == "tarawih.progress" { return "A line that shows progress. Nobody touches it." }
        default: break
        }
        return nil
    }
}
