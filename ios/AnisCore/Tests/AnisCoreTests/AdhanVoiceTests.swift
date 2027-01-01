import Testing

@testable import AnisCore

struct AdhanVoiceTests {
    // AC-067-1, AC-067-2
    @Test func everyPrayerHasTheAdhanMadeForIt() {
        for call in Call.allCases {
            let voice = AdhanVoice.of(call, choice: "asim")
            switch call {
            case .sunrise: #expect(voice == nil)
            case .fajr: #expect(voice?.isForFajr == true)
            default: #expect(voice?.id == "asim")
            }
        }
    }

    // AC-067-4
    @Test func theSoundOfThePhoneIsForEveryPrayer() {
        for call in Call.allCases { #expect(AdhanVoice.of(call, choice: "") == nil) }
    }

    @Test func aVoiceThatLeftTheAppIsReplaced() {
        #expect(AdhanVoice.of(.asr, choice: "nobody") == AdhanVoice.choices.first)
    }

    // AC-067-3: every licence and site can be shown.
    @Test func everyRecordingHasItsSource() {
        #expect(AdhanVoice.choices.count == AdhanVoice.all.count - 1)
        for voice in AdhanVoice.all { #expect(!voice.licence.isEmpty && !voice.site.isEmpty) }
    }
}
