/// Makes Arabic text comparable for search. Apply it to the query; the database already stores the
/// verse in this form. Never show its result as Quran text.
public enum SearchText {
    private static let dropped: Set<Unicode.Scalar> = [
        "\u{0621}", "\u{0622}", "\u{0623}", "\u{0625}", "\u{0627}", "\u{0671}", "\u{0640}",
    ]

    public static func normalize(_ text: String) -> String {
        var kept = String.UnicodeScalarView()
        for scalar in text.unicodeScalars {
            let letter: Unicode.Scalar =
                switch scalar {
                case "\u{0649}", "\u{06D2}", "\u{0626}": "\u{064A}"
                case "\u{0624}": "\u{0648}"
                case "\u{0629}": "\u{0647}"
                default: scalar
                }
            if letter.properties.generalCategory == .spaceSeparator {
                kept.append(" ")
            } else if ("\u{0621}"..."\u{064A}").contains(letter), !dropped.contains(letter) {
                kept.append(letter)
            }
        }
        return String(kept).split(separator: " ").joined(separator: " ")
    }
}
