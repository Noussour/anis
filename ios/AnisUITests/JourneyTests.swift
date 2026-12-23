import XCTest

/// The main journeys of docs/PRD.md, each one in an app that nobody has used.
@MainActor
final class JourneyTests: XCTestCase {
    override func setUp() async throws { continueAfterFailure = false }

    /// FR-006
    func testAGuestStartsWithTheExample() {
        let phone = Phone()
        phone.start()
        phone.see("home.pray")
        phone.tap("home.month")
        phone.see("night.1.NEXT")
        phone.closeAndOpenAgain()
        phone.see("home.example")  // The welcome is shown once.
    }

    func testAnAccountOpensAndClosesASession() {
        let phone = Phone()
        phone.start()
        let person = Phone.Person()
        phone.signUp(person)
        phone.closeAndOpenAgain()  // FR-002: the session survives a restart.
        phone.tap("tab.profile")
        phone.see("profile.person")

        phone.tap("profile.logOut")
        phone.tap("profile.logIn")
        phone.doNotSee("profile.person")
        phone.write(person.email, in: "account.email")
        phone.write("0987654321\n", in: "account.password")
        phone.see("account.wrong")  // AC-002-1

        phone.rewrite(person.password + "\n", in: "account.password")
        phone.see("profile.person")
    }

    /// FR-010, FR-011
    func testANewKhatmaIsOnHomeAndInTheList() {
        let phone = Phone()
        phone.start()
        phone.signUp()
        phone.tap("tab.khatmas")
        phone.tap("khatmas.create")
        phone.tap("form.save")
        phone.tap("khatmas.row")
        phone.see("night.1.NEXT")
        phone.see("night.29.LATER")  // AC-010-1
        phone.tap("tab.home")
        phone.see("home.night.1")
        phone.see("home.pray")
    }

    func testANightInArabic() { prayANight(Phone(.arabic)) }
    func testANightInEnglish() { prayANight(Phone(.english)) }

    private func prayANight(_ phone: Phone) {
        phone.start()
        phone.signUp()
        phone.createKhatma()
        phone.tap("home.pray")
        phone.tap("tarawih.start")

        // FR-052
        guard let first = phone.restingPlace() else { return }
        phone.tapForward()
        guard let second = phone.restingPlace(after: first) else { return }
        XCTAssert(first.isBefore(second))
        phone.tapForward()
        guard let third = phone.restingPlace(after: second) else { return }
        XCTAssert(second.isBefore(third))
        phone.tapBack()
        guard let back = phone.restingPlace(after: third) else { return }
        XCTAssert(back.isBefore(third))
        phone.see("tarawih.rakaa.1")

        // FR-057: nothing is finished yet, so there is nothing to save before the person says so.
        phone.tap("tarawih.finish")
        XCTAssertFalse(phone.see("summary.save").isEnabled)
        phone.tap("summary.rakaa.2")
        let wheels = phone.app.pickerWheels.allElementsBoundByIndex
        XCTAssertEqual(wheels.count, 2)
        let afterTwo = wheels.map { $0.value as? String }
        phone.tap("summary.rakaa.8")
        phone.wait(for: "the last verse to follow the rak'at") { wheels.map { $0.value as? String } != afterTwo }
        XCTAssert(phone["summary.rakaa.8"].isSelected)
        phone.tap("summary.save")

        phone.see("home.night.2")
        phone.doNotSee("home.confirm")
        phone.tap("home.month")
        phone.see("night.1.RECITED")
        phone.see("night.2.NEXT")
    }

    /// QR-007
    func testClosingTheAppKeepsThePlaceInThePrayer() {
        // In Arabic, `adjust` looks for the thumb of the slider at the wrong end.
        let phone = Phone(.english)
        phone.start()
        phone.signUp()
        phone.createKhatma()
        phone.tap("home.pray")
        phone.see("tarawih.size").adjust(toNormalizedSliderPosition: 0)  // More text for each tap.
        phone.tap("tarawih.start")
        var place = phone.restingPlace()
        for _ in 0..<40 where !phone["tarawih.rakaa.2"].exists {
            phone.tapForward()
            place = phone.restingPlace(after: place)
        }
        phone.see("tarawih.rakaa.2")

        phone.closeAndOpenAgain()
        phone.doNotSee("home.pray")
        phone.tap("home.confirm")
        XCTAssert(phone.see("summary.rakaa.1").isSelected)
        XCTAssertFalse(phone["summary.rakaa.2"].isSelected)
        phone.tap("summary.back")
        phone.see("tarawih.rakaa.2")
        XCTAssertEqual(phone.restingPlace()?.row, place?.row)
    }

    func testTheQuranIsSearchedAndRead() {
        let phone = Phone()
        phone.start()
        phone.tap("tab.quran")
        phone.see("surah.1")
        let search = phone.app.searchFields.firstMatch

        // FR-030. One letter that no surah has in its name, so that the verses come first.
        search.tap()
        search.typeText("ظ")
        let verses = phone.app.descendants(matching: .any).matching(
            NSPredicate(format: "identifier BEGINSWITH 'verse.'"))
        phone.wait(for: "a verse to be found") { verses.firstMatch.exists }
        search.typeText(XCUIKeyboardKey.delete.rawValue + "zzzz")
        phone.see("search.nothing")  // AC-030-2

        // FR-040
        search.typeText(String(repeating: XCUIKeyboardKey.delete.rawValue, count: 4) + "300")
        phone.tap("page.300")
        phone.see("reader.page.300")
        goBack(phone)
        search.tap()
        search.typeText(String(repeating: XCUIKeyboardKey.delete.rawValue, count: 3) + "\n")
        phone.tap("surah.2")
        phone.see("reader.page.2")
        goBack(phone)
        phone.see("surah.2")

        // FR-041
        phone.closeAndOpenAgain()
        phone.tap("home.read")
        phone.see("reader.page.2")
    }

    private func goBack(_ phone: Phone) { phone.app.navigationBars.buttons["BackButton"].firstMatch.tap() }

    /// FR-080
    func testEverySectionOpensByATapAndByADrag() {
        let phone = Phone()
        phone.start()
        let sections = [
            ("tab.khatmas", "khatmas.signUp"), ("tab.quran", "surah.1"), ("tab.prayers", "prayers.city"),
            ("tab.profile", "profile.settings"), ("tab.home", "home.pray"),
        ]
        for (tab, content) in sections {
            phone.tap(tab)
            phone.see(content)
            XCTAssert(phone[tab].isSelected)
        }
        for ((from, _), (to, content)) in zip([sections[4]] + sections, sections) {
            phone[from].press(forDuration: 0.5, thenDragTo: phone[to])
            phone.see(content)
            phone.wait(for: "\(to) to be selected") { phone[to].isSelected }
        }
    }
}
