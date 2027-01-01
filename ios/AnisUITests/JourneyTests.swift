import XCTest

/// The main journeys of docs/PRD.md, each one in an app that nobody has used.
@MainActor
final class JourneyTests: XCTestCase {
    override func setUp() async throws { continueAfterFailure = false }

    /// FR-006, AC-081-1
    func testAGuestStartsWithThePrayer() {
        let phone = Phone()
        phone.start()
        phone.see("home.read")
        phone.tap("tab.khatmas")
        phone.tap("khatmas.example")
        phone.see("moon.1.NEXT")
        phone.closeAndOpenAgain()
        phone.see("home.pray")  // The welcome is shown once.
    }

    /// FR-058, AC-050-2: without the microphone, the prayer starts with touches.
    func testAnEverydayPrayerWithoutTheMicrophone() {
        // Before the app opens, because the system closes an open app that loses a permission.
        XCUIApplication().resetAuthorizationStatus(for: .microphone)
        let phone = Phone()
        phone.start()
        phone.tap("home.pray")
        phone.tap("tarawih.start")
        let question = XCUIApplication(bundleIdentifier: "com.apple.springboard").alerts.firstMatch
        phone.wait(for: "the question of the system") { question.exists }
        // "Don't Allow", in the language of the phone. The question ignores a tap while it is still opening.
        phone.wait(for: "the question to close") {
            if question.exists { question.buttons.element(boundBy: 0).tap() }
            return !question.waitForExistence(timeout: 1)
        }
        let answer = phone.app.alerts.firstMatch
        phone.wait(for: "the app to offer touches") { answer.exists }
        answer.buttons.matching(identifier: "tarawih.start").firstMatch.tap()
        phone.place()
        phone.tap("tarawih.finish")
        phone.tap("summary.done")
        phone.see("home.pray")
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

    /// FR-010, AC-010-1, AC-011-1
    func testANewKhatmaStandsAboveTheList() {
        let phone = Phone()
        phone.start()
        phone.signUp()
        phone.createKhatma()
        phone.see("khatmas.pray")
        phone.tap("khatmas.hero")
        phone.see("moon.1.NEXT")
        phone.see("moon.29.LATER")
        phone.tap("night.after.2")  // AC-012-1
        phone.see("night.after.4")
        phone.doNotSee("night.after.2")
        phone.tap("tab.home")
        phone.see("home.month")
    }

    func testANightInArabic() { prayANight(Phone(.arabic)) }
    func testANightInEnglish() { prayANight(Phone(.english)) }

    private func prayANight(_ phone: Phone) {
        phone.start()
        phone.signUp()
        phone.createKhatma()
        phone.tap("khatmas.pray")
        phone.tap("tarawih.start")

        // FR-052
        guard let first = phone.place() else { return }
        phone.tapForward()
        guard let second = phone.place(after: first) else { return }
        XCTAssertLessThan(first, second)
        phone.tapForward()
        guard let third = phone.place(after: second) else { return }
        XCTAssertLessThan(second, third)
        phone.tapBack()
        guard let back = phone.place(after: third) else { return }
        XCTAssertLessThan(back, third)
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

        phone.tap("khatmas.hero")
        phone.see("moon.1.RECITED")
        phone.see("moon.2.NEXT")

        // AC-015-2
        phone.tap("moon.1.RECITED")
        phone.tap("night.log")
        phone.tap("night.delete")
        let confirm = phone.app.buttons.matching(identifier: "night.deleteNow").firstMatch
        phone.wait(for: "the question before a night is deleted") { confirm.exists && confirm.isHittable }
        confirm.tap()
        phone.see("moon.1.NEXT")
        phone.see("moon.2.LATER")
    }

    /// QR-007
    func testClosingTheAppKeepsThePlaceInThePrayer() {
        // In Arabic, `adjust` looks for the thumb of the slider at the wrong end.
        let phone = Phone(.english)
        phone.start()
        phone.signUp()
        phone.createKhatma()
        phone.tap("khatmas.pray")
        phone.see("tarawih.size").adjust(toNormalizedSliderPosition: 0)  // More text for each tap.
        phone.tap("tarawih.start")
        var place = phone.place()
        for _ in 0..<40 where !phone["tarawih.rakaa.2"].exists {
            phone.tapForward()
            place = phone.place(after: place)
        }
        phone.see("tarawih.rakaa.2")

        phone.closeAndOpenAgain()
        phone.doNotSee("home.pray")  // AC-081-4
        phone.tap("home.confirm")
        XCTAssert(phone.see("summary.rakaa.1").isSelected)
        XCTAssertFalse(phone["summary.rakaa.2"].isSelected)
        phone.tap("summary.back")
        phone.see("tarawih.rakaa.2")
        XCTAssertEqual(phone.place()?.page, place?.page)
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
        let bar = phone.app.navigationBars.firstMatch
        let title = bar.identifier
        XCTAssertNotNil(title.last?.wholeNumberValue, title)
        phone.app.swipeUp(velocity: .slow)
        phone.wait(for: "the title to follow the text") { bar.identifier != title }  // AC-041-0
        goBack(phone)
        search.tap()
        search.typeText(String(repeating: XCUIKeyboardKey.delete.rawValue, count: 3) + "\n")
        phone.tap("surah.2")
        phone.see("reader.page.2")
        goBack(phone)
        phone.see("surah.2")

        // AC-041-3: the first reading put the ribbon, and opening a surah did not move it.
        phone.closeAndOpenAgain()
        phone.tap("home.read")
        phone.see("reader.page.300")
    }

    private func goBack(_ phone: Phone) { phone.app.navigationBars.buttons["BackButton"].firstMatch.tap() }

    /// AC-060-1: on the usual phone, the note is above the bar of the sections before anybody scrolls.
    func testThePrayerTimesSayTheyAreEstimatedWithoutScrolling() {
        let phone = Phone()
        phone.start()
        phone.tap("tab.prayers")
        let note = phone.see("prayers.unverified")
        let bar = phone["tab.prayers"]
        phone.wait(for: "the note to be above the bar") { note.frame.maxY <= bar.frame.minY }
    }

    /// AC-065-5: a city of another country, found by its name, with the others of its country under it afterwards.
    func testACityOfAnotherCountryIsChosen() {
        let phone = Phone(.english)
        phone.start()
        phone.tap("tab.prayers")
        phone.tap("prayers.city")
        phone.wait(for: "the capital to be chosen") { phone["city.16"].exists || phone["city.01"].exists }
        let field = phone.app.searchFields.firstMatch
        field.tap()
        field.typeText("paris")
        phone.tap("city.2988507")
        phone.doNotSee("city.2988507")
        phone.closeAndOpenAgain()
        phone.tap("tab.prayers")
        phone.tap("prayers.city")
        phone.wait(for: "it to be kept, before every other city") { phone["city.2988507"].isSelected }
        // AC-065-6
        field.tap()
        field.typeText("jerusalem")
        phone.see("city.281184")
        XCTAssertEqual(phone["city.281184"].label, "Jerusalem, Palestine")
    }

    /// AC-060-5: only Asr moves, and the choice is kept.
    func testAsrOfTheHanafiSchoolIsLater() {
        let phone = Phone(.english)
        phone.start()
        phone.tap("tab.prayers")
        let (asr, maghrib) = (phone.see("prayers.asr").label, phone.see("prayers.maghrib").label)
        phone.reach(phone["prayers.asrTime"])
        phone.tap("prayers.asrTime")
        phone.app.buttons["Hanafi: later"].firstMatch.tap()
        phone.wait(for: "Asr to move") { phone["prayers.asr"].label != asr }
        XCTAssertEqual(phone["prayers.maghrib"].label, maghrib)
        phone.closeAndOpenAgain()
        phone.tap("tab.prayers")
        phone.wait(for: "the choice to be kept") { phone["prayers.asrTime"].label.contains("Hanafi") }
    }

    /// AC-066-1, AC-062-7: the system asks when a sound is turned on, and the list shows it at once.
    func testAPrayerIsAnnouncedOnceItIsChosen() {
        let phone = Phone(.english)
        phone.start()
        phone.tap("tab.prayers")
        phone.tap("prayers.fajr")
        phone.see("call.sound").buttons.element(boundBy: 0).tap()
        phone.allowNotifications(until: "the sound to be chosen") {
            phone["call.sound"].buttons.element(boundBy: 0).isSelected
        }
        phone.see("call.lead")
        // AC-067-1: a touch chooses a voice, and it stays chosen.
        phone.tap("call.voice")
        phone.tap("voice.ismail")
        phone.wait(for: "the voice to be chosen") { phone["voice.ismail"].isSelected }
        XCTAssertFalse(phone["voice.minshawi"].isSelected)
        // AC-067-7
        phone.see("voice.add")
        phone.see("voice.addFajr")
        phone.app.navigationBars.buttons.firstMatch.tap()
        phone.tap("call.close")
        phone.wait(for: "the row to say it") { phone["prayers.fajr"].label.contains("Sound") }
        XCTAssertFalse(phone["prayers.isha"].label.contains("Sound"))
        // Sunrise is not a prayer, so it has no reminder (AC-066-2).
        phone.tap("prayers.sunrise")
        phone.see("call.sound")
        XCTAssertFalse(phone["call.lead"].exists)
        phone.tap("call.close")
        // It is still there after the app was closed.
        phone.closeAndOpenAgain()
        phone.tap("tab.prayers")
        phone.wait(for: "the choice to be kept") { phone["prayers.fajr"].label.contains("Sound") }
    }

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
