/// Understands a date typed in a search field, such as 8/2/2027, 02/2027, "8 February" or 2027.
public enum DateSearch {
    /// Names used in Algeria, in the other Arab countries, and in English.
    private static let months = [
        ["جانفي", "يناير", "january"], ["فيفري", "فبراير", "february"], ["مارس", "march"],
        ["أفريل", "أبريل", "april"], ["ماي", "مايو", "may"], ["جوان", "يونيو", "june"],
        ["جويلية", "يوليو", "july"], ["أوت", "أغسطس", "august"], ["سبتمبر", "september"],
        ["أكتوبر", "october"], ["نوفمبر", "november"], ["ديسمبر", "december"],
    ]
    private static let shortestName = 3

    /// A LIKE pattern for a date stored as 2027-02-08, or nil when the text is not a date.
    public static func pattern(_ text: String) -> String? {
        let parts = text.split { $0.isWhitespace || "/.-،,".contains($0) }.map(String.init)
        guard (1...3).contains(parts.count) else { return nil }
        var (day, month, year) = (0, 0, 0)
        var small: [Int] = []
        for part in parts {
            switch part.wholeNumber {
            case let number? where (1000...9999).contains(number) && year == 0: year = number
            case let number? where (1...31).contains(number): small.append(number)
            case nil where month == 0:
                guard let named = Self.month(part) else { return nil }
                month = named
            default: return nil
            }
        }
        switch (month > 0, small.count) {
        case (_, 0): break
        case (true, 1): day = small[0]
        case (false, 2):
            let yearFirst = parts[0].wholeNumber == year
            (day, month) = yearFirst ? (small[1], small[0]) : (small[0], small[1])
        case (false, 1) where year > 0: month = small[0]
        default: return nil
        }
        guard month <= 12 else { return nil }
        return "\(year == 0 ? "____" : String(year))-\(two(month))-\(two(day))"
    }

    private static func two(_ value: Int) -> String {
        value == 0 ? "__" : (value < 10 ? "0\(value)" : "\(value)")
    }

    private static func month(_ word: String) -> Int? {
        let latin = word.lowercased()
        let arabic = SearchText.normalize(word)
        return months.firstIndex { names in
            names.contains { name in
                !arabic.isEmpty && SearchText.normalize(name) == arabic
                    || latin.count >= shortestName && name.hasPrefix(latin)
            }
        }.map { $0 + 1 }
    }
}
