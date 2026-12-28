import Testing

@testable import AnisCore

struct RibbonTests {
    /// The same cases as RibbonTest on Android.
    @Test(
        arguments: [
            (12, 10...20, 21, 21),  // The next page.
            (12, 10...20, 15, 15),  // A little further on the same one.
            (12, 10...20, 22, nil),  // Verses were skipped.
            (12, 10...20, 12, nil),  // Nothing was read.
            (12, 10...20, 3, nil),  // Looking back.
            (300, 10...20, 21, nil),  // Reading somewhere else.
            (21, 10...20, 21, nil),
        ] as [(Int, ClosedRange<Int>, Int, Int?)])
    func followsOnlySomeoneWhoReadsOn(ribbon: Int, shown: ClosedRange<Int>, first: Int, next: Int?) {
        #expect(Ribbon.next(from: ribbon, shown: shown, first: first) == next)
    }
}
