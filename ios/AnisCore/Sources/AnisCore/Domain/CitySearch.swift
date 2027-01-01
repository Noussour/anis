import Foundation

/// Finds a city by its name, like `Cities` of Android.
public struct CitySearch: Sendable {
    private struct Names: Sendable {
        let city: City
        let latin: [String]
        let arabic, country: String

        /// 0 when a name starts with the query, 1 when one has it inside, 2 for its country, nil for none.
        func rank(_ query: String, _ arabicQuery: String) -> Int? {
            let named = latin.map { ($0, query) } + (arabicQuery.isEmpty ? [] : [(arabic, arabicQuery)])
            if query.isEmpty || city.code == query || named.contains(where: { $0.hasPrefix($1) }) { return 0 }
            if named.contains(where: { $0.contains($1) }) { return 1 }
            return country.hasPrefix(arabicQuery.isEmpty ? query : arabicQuery) ? 2 : nil
        }
    }

    private let names: [Names]

    /// Prepares the search, which takes a moment: call it in the background. The cities of `home` come first, and
    /// `country` gives the name of a country in the language of the screen.
    public init(_ cities: [City], home: String, country: (City) -> String) {
        let sorted = cities.filter { $0.country == home } + cities.filter { $0.country != home }
        names = sorted.map { city in
            let country = country(city)
            let arabicCountry = SearchText.normalize(country)
            return Names(
                city: city, latin: [Self.latin(city.english), Self.latin(city.french)],
                arabic: SearchText.normalize(city.arabic),
                country: arabicCountry.isEmpty ? Self.latin(country) : arabicCountry)
        }
    }

    /// Cities whose Arabic name, Latin name, number or country has these letters. The names that start with them come
    /// first, then the largest cities. All of them for "".
    public func search(_ query: String) -> [City] {
        let (latin, arabic) = (Self.latin(query), SearchText.normalize(query))
        var ranks: [[City]] = [[], [], []]
        for name in names {
            if let rank = name.rank(latin, arabic) { ranks[rank].append(name.city) }
        }
        return Array(ranks.joined())
    }

    /// Without accents, capitals or signs, so that "bejaia" finds "Béjaïa".
    private static func latin(_ text: String) -> String {
        text.folding(options: [.diacriticInsensitive, .caseInsensitive], locale: nil)
            .filter { !"'’\u{2010}-".contains($0) }
            .trimmingCharacters(in: .whitespaces)
    }
}
