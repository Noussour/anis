import Foundation
import Testing

@testable import AnisCore

struct FormTests {
    // AC-001-2, AC-003-1
    @Test func refusesABadSignUp() {
        #expect(
            AccountForm.signUp(name: " ", email: "sara", password: "short", confirmation: "") == [
                .name: .required, .email: .badEmail, .password: .shortPassword,
            ])
        #expect(
            AccountForm.signUp(name: "Sara", email: "sara@example.org", password: "ramadan-2027", confirmation: "x")
                == [.confirmation: .differentPasswords])
        #expect(
            AccountForm.signUp(
                name: "Sara", email: " sara@example.org ", password: "ramadan-2027", confirmation: "ramadan-2027"
            ).isEmpty)
        #expect(AccountForm.nameProblem(String(repeating: "a", count: 61)) == .tooLong)
    }

    // AC-010-2
    @Test func refusesABadKhatma() {
        var draft = KhatmaDraft(
            name: "", kind: .tarawih, firstEvening: Day(number: 0), nights: 31, rakaat: 7, start: 10, target: 10)
        #expect(
            draft.problems() == [.name: .required, .nights: .badNights, .rakaat: .badRakaat, .range: .emptyRange])
        draft = KhatmaDraft(name: "Ramadan", kind: .tarawih, firstEvening: Day(number: 0), nights: 4, target: 300)
        let logs = [NightLog(night: 5, start: 0, end: 301, minutes: nil)]
        #expect(draft.problems(logs: logs) == [.nights: .nightsAlreadyRecited, .range: .rangeAlreadyRecited])
        #expect(draft.problems().isEmpty)
    }

    // FR-010: a daily khatma lasts a year at most and has no rak'at.
    @Test func aDailyKhatmaHasItsOwnLimits() {
        var draft = KhatmaDraft(name: "Mine", kind: .daily, firstEvening: Day(number: 0), nights: 366, target: 6214)
        #expect(draft.problems().isEmpty)
        draft.nights = 367
        draft.rakaat = 8
        #expect(draft.problems() == [.nights: .badNights, .rakaat: .badRakaat])
        draft.change(to: .tarawih)
        #expect(draft.problems().isEmpty)
        #expect(draft.nights == 29)
    }

    // FR-013: the 30th night is a reserve, and must not block a change of name.
    @Test func aReserveNightDoesNotBlockTheForm() {
        let reserve = [NightLog(night: 30, start: 0, end: 250, minutes: nil)]
        var draft = KhatmaDraft(
            name: "New name", kind: .tarawih, firstEvening: Day(number: 0), nights: 29, target: 250)
        #expect(draft.problems(logs: reserve, savedNights: 29).isEmpty)
        draft.nights = 28
        #expect(draft.problems(logs: reserve, savedNights: 29) == [.nights: .nightsAlreadyRecited])
    }

    @Test func readsBothKindsOfDigits() {
        #expect("286".wholeNumber == 286)
        #expect(" ٢٨٦ ".wholeNumber == 286)
        #expect("".wholeNumber == nil)
        #expect("-3".wholeNumber == nil)
        #expect("½".wholeNumber == nil)
    }

    // FR-031
    @Test(arguments: [
        ("2027-02-08", "2027-02-08"), ("8/2/2027", "2027-02-08"), ("٠٨/٠٢/٢٠٢٧", "2027-02-08"),
        ("8 فيفري 2027", "2027-02-08"), ("February 8, 2027", "2027-02-08"), ("8 فبراير", "____-02-08"),
        ("feb", "____-02-__"), ("02/2027", "2027-02-__"), ("2027", "2027-__-__"), ("أوت", "____-08-__"),
    ])
    func understandsADate(_ text: String, _ pattern: String) {
        #expect(DateSearch.pattern(text) == pattern)
    }

    @Test(arguments: ["ختمة رمضان", "Ramadan 1448 family night", "8", "8/13/2027", "Sara", ""])
    func leavesOtherWordsAlone(_ text: String) {
        #expect(DateSearch.pattern(text) == nil)
    }
}
