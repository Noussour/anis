/// The ribbon of the mushaf: the one verse where the person stopped reading (FR-041).
public enum Ribbon {
    /// How long new verses must stay on the screen before the ribbon follows. Turning pages to look for something is
    /// faster than reading.
    public static let rest = Duration.seconds(5)

    /// Where the ribbon goes when these verses were on the screen, and now `first` is the first one. Nil when it stays:
    /// it follows someone who reads on from it, and never someone who looks at another place.
    public static func next(from ribbon: Int, shown: ClosedRange<Int>, first: Int) -> Int? {
        shown.contains(ribbon) && first > ribbon && first <= shown.upperBound + 1 ? first : nil
    }
}
