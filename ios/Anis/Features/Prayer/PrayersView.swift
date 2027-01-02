import AnisCore
import SwiftUI

/// The day as an arc, then the same times in words.
struct PrayersView: View {
    @Environment(AppModel.self) private var app
    @Environment(Preferences.self) private var preferences
    @Environment(\.locale) private var locale
    @State private var choosesCity = false
    @State private var explains = false
    @State private var choice: Choice?

    private struct Choice: Identifiable {
        let calls: [Call]
        var id: [Call] { calls }
    }

    var body: some View {
        @Bindable var preferences = preferences
        let clock = app.clock(preferences)
        TwoPanes(scene: .town) {
            BetweenPrayers().onSky(hasTown: false)
        } second: {
            VStack(spacing: 0) {
                PrayerRows { choice = Choice(calls: [$0]) }
                if !PrayerSpec.isVerified { unverified }
                Button {
                    choice = Choice(calls: Call.prayers)
                } label: {
                    row("prayers.notifications", .iconBell)
                }
                .buttonStyle(.plain)
                .accessibilityIdentifier("prayers.notifications")
                Line()
                NavigationLink {
                    QiblaView()
                } label: {
                    row("qibla.title", .iconKaaba)
                }
                .buttonStyle(.plain)
                Line()
                // The schools do not start Asr at the same time, and the person knows theirs (AC-060-5).
                Menu {
                    Picker("asr.title", selection: $preferences.hanafiAsr) {
                        Text("asr.standardWho").tag(false)
                        Text("asr.hanafiWho").tag(true)
                    }
                } label: {
                    row("asr.title", .iconAsr, value: preferences.hanafiAsr ? "asr.hanafi" : "asr.standard")
                }
                .buttonStyle(.plain)
                .accessibilityIdentifier("prayers.asrTime")
            }
            .anisText(.body)
            .foregroundStyle(Color(.anisText))
            .padding(.horizontal, Space.x5)
            .padding(.bottom, Space.x6)
            .ground()
        }
        .glanceText()
        .navigationTitle(clock.city.name(in: locale))
        .skyScreen()
        .toolbar {
            ToolbarItem {
                Button {
                    choosesCity = true
                } label: {
                    IconLabel("prayers.city", .iconPlace)
                }
                .accessibilityIdentifier("prayers.city")
            }
        }
        .sheet(isPresented: $choosesCity) {
            CityList(selected: clock.city.code) { code in Task { try? await app.setCity(code, preferences) } }
        }
        .sheet(item: $choice) { CallSheet(calls: $0.calls) }
        .alert("prayers.unverified", isPresented: $explains) {
            Button("action.close", role: .cancel) {}
        } message: {
            Text("about.prayers")
        }
    }

    private func row(_ title: LocalizedStringKey, _ icon: ImageResource, value: LocalizedStringKey? = nil) -> some View
    {
        HStack {
            IconLabel(title, icon)
            Spacer()
            if let value { Text(value).foregroundStyle(Color(.anisTextMuted)) }
            Image(.iconChevron).foregroundStyle(Color(.anisTextMuted))
        }
        .frame(minHeight: 60)
        .contentShape(.rect)
    }

    private var unverified: some View {
        VStack(spacing: 0) {
            Button {
                explains = true
            } label: {
                HStack {
                    IconLabel("prayers.unverified", .iconInfo)
                    Spacer(minLength: 0)
                }
                .anisText(.caption)
                .foregroundStyle(Color(.anisTextMuted))
                .frame(minHeight: Size.touch)
                .contentShape(.rect)
            }
            .buttonStyle(.plain)
            .accessibilityIdentifier("prayers.unverified")
            Line()
        }
    }
}

/// The last prayer and the next one, at the two ends of the day as an arc (FR-064).
private struct BetweenPrayers: View {
    @Environment(AppModel.self) private var app
    @Environment(Preferences.self) private var preferences
    @Environment(\.pane) private var pane
    @Environment(\.locale) private var locale
    @Environment(\.dynamicTypeSize) private var typeSize

    var body: some View {
        let clock = app.clock(preferences)
        let isLarge = typeSize.isAccessibilitySize
        TimelineView(.everyMinute) { context in
            let now = context.date
            let last = clock.last(before: now)
            let next = clock.next(after: now)
            VStack(spacing: pane.isShort || pane.isTight ? Space.x2 : Space.x4) {
                RowOrColumn(alignment: .top) {
                    end(last, clock, last.since(now, in: locale), .leading)
                    end(next, clock, next.until(now, in: locale), isLarge ? .leading : .trailing)
                        // The next prayer is the only one in gold.
                        .foregroundStyle(Color(.anisSkyAccent))
                }
                DayArc(
                    times: clock.times(on: clock.today(at: now)), now: clock.dayFraction(at: now) * 1440,
                    next: next.prayer
                )
                // Short enough for the note under the times to be seen without scrolling (AC-060-1).
                .frame(height: pane.isShort || pane.isTight ? 130 : 170)
            }
            .frame(maxWidth: Room.readable)
            .foregroundStyle(Color(.anisOnSky))
            .padding(.horizontal, Space.x5)
            .padding(.top, pane.isShort ? Space.x1 : Space.x4)
        }
    }

    private func end(_ prayer: PrayerClock.Start, _ clock: PrayerClock, _ minutes: Text, _ side: HorizontalAlignment)
        -> some View
    {
        VStack(alignment: side, spacing: 0) {
            // On Friday, Jumu'ah as in the list below.
            Text(Call(prayer.prayer, on: clock.today(at: prayer.start)).name).anisText(.title)
            minutes.anisText(.label)
        }
        .frame(maxWidth: .infinity, alignment: Alignment(horizontal: side, vertical: .top))
        .accessibilityElement(children: .combine)
    }
}

/// The times of today, in words.
struct PrayerRows: View {
    /// Opens the choices of one prayer. Without it, as on home, a row says the minutes and cannot be touched. The prayer
    /// times say them above the arc, so there the list only says "Now".
    var choose: ((Call) -> Void)?

    @Environment(\.pane) private var pane
    @Environment(\.locale) private var locale
    @Environment(AppModel.self) private var app
    @Environment(Preferences.self) private var preferences
    @Environment(\.dynamicTypeSize) private var typeSize

    var body: some View {
        let clock = app.clock(preferences)
        TimelineView(.everyMinute) { context in
            let now = context.date
            let next = clock.next(after: now)
            let last = clock.last(before: now)
            let today = clock.today(at: now)
            VStack(spacing: 0) {
                ForEach(Prayer.allCases, id: \.self) { prayer in
                    let start = clock.start(of: prayer, on: today)
                    let isNext = prayer == next.prayer && start == next.start
                    // After midnight, the last prayer is the Isha of yesterday, which is not in the list.
                    let isLast = prayer == last.prayer && start == last.start
                    let call = Call(prayer, on: today)
                    HStack(spacing: Space.x4) {
                        Image(prayer.icon).foregroundStyle(isNext ? Color(.anisAccentText) : Color(.anisTextMuted))
                        PrayerRow {
                            (choose == nil ? Text(prayer.name) : Text(call.name)).anisText(isNext ? .heading : .body)
                            if choose != nil, prayer == clock.current(at: now), isLast { NowTag() }
                        } time: {
                            if choose == nil, isLast || isNext {
                                (isNext ? next.until(now, in: locale) : last.since(now, in: locale))
                                    .anisText(.caption)
                                    .foregroundStyle(isNext ? Color(.anisAccentText) : Color(.anisTextMuted))
                            }
                            Text(start, format: clock.timeFormat).anisText(isNext ? .heading : .body)
                        }
                        .frame(maxWidth: .infinity, alignment: .leading)
                        if choose != nil { state(of: call) }
                    }
                    .foregroundStyle(
                        isNext ? Color(.anisAccentText) : prayer == .sunrise ? Color(.anisTextMuted) : Color(.anisText)
                    )
                    // At the largest text sizes, a time stays with its own name.
                    .padding(.vertical, Space.x2)
                    .frame(minHeight: pane.lineHeight)
                    .accessibilityElement(children: .combine)
                    .opening(choose.map { choose in { choose(call) } })
                    .accessibilityIdentifier("prayers.\(prayer.rawValue)")
                    Line()
                }
            }
        }
    }

    /// A picture only where something sounds. The others keep its place, so that the times stay in line. The largest
    /// words need that place.
    @ViewBuilder private func state(of call: Call) -> some View {
        let sounds = preferences.announced.contains(call)
        if sounds || !typeSize.isAccessibilitySize {
            Image(.iconSound)
                .foregroundStyle(Color(.anisTextMuted))
                .opacity(sounds ? 1 : 0)
                .accessibilityLabel("adhan.sound")
                .accessibilityHidden(!sounds)
        }
    }
}

extension View {
    /// A button when there is something to open.
    @ViewBuilder fileprivate func opening(_ action: (() -> Void)?) -> some View {
        if let action {
            Button(action: action) { contentShape(.rect) }.buttonStyle(.plain)
        } else {
            self
        }
    }
}

/// A name and its time at the two ends of one line, at every text size, so that the times can be compared.
private struct PrayerRow<Name: View, Time: View>: View {
    @ViewBuilder let name: Name
    @ViewBuilder let time: Time

    @Environment(\.dynamicTypeSize) private var typeSize

    var body: some View {
        let isLarge = typeSize.isAccessibilitySize
        let names = isLarge ? AnyLayout(VStackLayout(alignment: .leading, spacing: 0)) : row
        let times = isLarge ? AnyLayout(VStackLayout(alignment: .trailing, spacing: 0)) : row
        HStack(spacing: Space.x4) {
            names { name }
                // A long name becomes a little smaller instead of breaking.
                .lineLimit(1)
                .minimumScaleFactor(0.7)
            Spacer(minLength: 0)
            times { time }.fixedSize()
        }
    }

    private var row: AnyLayout { AnyLayout(HStackLayout(spacing: Space.x3)) }
}

/// Beside the prayer whose time it is.
private struct NowTag: View {
    var body: some View {
        Text("prayers.now")
            .anisText(.caption)
            .foregroundStyle(Color(.anisText))
            .padding(.horizontal, Space.x2)
            .background(Color(.anisSurfaceTint), in: .capsule)
    }
}

/// The day as the path of the sun, which crosses the horizon at sunrise and at Maghrib.
/// The sun travels to its place once, when the screen opens.
private struct DayArc: View {
    let times: PrayerTimes
    /// Minutes after midnight.
    let now: Double
    let next: Prayer

    @State private var way = 0.0
    @Environment(\.accessibilityReduceMotion) private var reducesMotion

    var body: some View {
        DayLine(times: times, now: now, next: next, way: reducesMotion ? 1 : way)
            .onAppear {
                withAnimation(.easeOut(duration: 0.9)) { way = 1 }
            }
            .accessibilityHidden(true)
    }
}

private struct DayLine: View, @MainActor Animatable {
    let times: PrayerTimes
    let now: Double
    let next: Prayer
    /// How far the sun has come on its way to this minute, from 0 to 1.
    var way: Double

    @Environment(\.layoutDirection) private var direction

    var animatableData: Double {
        get { way }
        set { way = newValue }
    }

    var body: some View {
        GeometryReader { geometry in
            let size = geometry.size
            Path { path in
                path.move(to: CGPoint(x: 0, y: horizon(size)))
                path.addLine(to: CGPoint(x: size.width, y: horizon(size)))
            }
            .stroke(Color(.anisSkyLine), style: StrokeStyle(lineWidth: 1, dash: [2, 5]))
            Path { $0.addLines(minutes(from: shown, to: last).map { point($0, size) }) }
                .stroke(Color(.anisSkyLine), style: Self.line(2))
            trail(size)
            ForEach(Prayer.allCases.filter { $0 != next }, id: \.self) { prayer in
                dot(prayer).position(point(Double(times[prayer]), size))
            }
            marker.position(point(shown, size))
            // In front, or the sun would hide it in the last minutes.
            Circle().fill(Color(.anisSkyAccent)).frame(width: 14).position(point(Double(times[next]), size))
        }
        .environment(\.layoutDirection, .leftToRight)
    }

    /// The part that is over, like the tail of a comet: its wide end is now.
    /// In Arabic the day goes from right to left, and the line says so without a sign.
    private func trail(_ size: CGSize) -> some View {
        Canvas { context, _ in
            let minutes = minutes(from: first, to: shown)
            for (start, end) in zip(minutes, minutes.dropFirst()) {
                let width = 1 + 4 * (end - first) / (shown - first)
                let part = Path { $0.addLines([point(start, size), point(end, size)]) }
                context.stroke(part, with: .color(Color(.anisOnSky)), style: Self.line(width))
            }
        }
    }

    private static func line(_ width: Double) -> StrokeStyle {
        StrokeStyle(lineWidth: width, lineCap: .round, lineJoin: .round)
    }

    /// Full is over, and a ring is still to come.
    @ViewBuilder private func dot(_ prayer: Prayer) -> some View {
        // Sunrise is the end of Fajr, not a prayer.
        let width: Double = prayer == .sunrise ? 5 : 9
        if Double(times[prayer]) <= shown {
            Circle().fill(Color(.anisOnSky)).frame(width: width)
        } else {
            Circle().fill(Color(.anisSky)).stroke(Color(.anisOnSkyMuted), lineWidth: 2).frame(width: width)
        }
    }

    /// The sun of home, in its own colour: gold is for the next prayer.
    @ViewBuilder private var marker: some View {
        if (Double(times[.sunrise])...Double(times[.maghrib])).contains(shown) {
            ZStack {
                Circle().fill(Color(.anisSkyDaySun).opacity(0.25)).frame(width: 34)
                Circle().fill(Color(.anisSkyDaySun)).frame(width: 24)
            }
        } else {
            // On the line, it would hide the prayer that has just started.
            MoonView(phase: Moon(evening: .today).phase).frame(width: 18).offset(y: -24)
        }
    }

    /// The minute that is drawn: now, or a moment before it while the sun travels.
    private var shown: Double { first + way * (now.clamped(to: first...last) - first) }

    private func minutes(from start: Double, to end: Double) -> [Double] {
        start < end ? Array(stride(from: start, to: end, by: 6)) + [end] : []
    }

    private var first: Double { Double(times[.fajr]) - 40 }
    private var last: Double { Double(times[.isha]) + 40 }
    private func horizon(_ size: CGSize) -> Double { size.height * 0.68 }

    private func point(_ minute: Double, _ size: CGSize) -> CGPoint {
        let (rise, set) = (Double(times[.sunrise]), Double(times[.maghrib]))
        let height = cos((minute - (rise + set) / 2) / (set - rise) * .pi)
        let part = (minute - first) / (last - first)
        let x = 18 + (direction == .rightToLeft ? 1 - part : part) * (size.width - 36)
        return CGPoint(x: x, y: horizon(size) - height * (horizon(size) - 20))
    }
}

extension Prayer {
    var name: LocalizedStringKey {
        switch self {
        case .fajr: "prayer.fajr"
        case .sunrise: "prayer.sunrise"
        case .dhuhr: "prayer.dhuhr"
        case .asr: "prayer.asr"
        case .maghrib: "prayer.maghrib"
        case .isha: "prayer.isha"
        }
    }

    var icon: ImageResource {
        switch self {
        case .fajr: .iconFajr
        case .sunrise: .iconSunrise
        case .dhuhr: .iconSun
        case .asr: .iconAsr
        case .maghrib: .iconSunset
        case .isha: .iconIsha
        }
    }
}

extension PrayerClock {
    /// The hour of the city, whatever the phone says.
    var timeFormat: Date.FormatStyle {
        var format = Date.FormatStyle(date: .omitted, time: .shortened)
        format.timeZone = city.timeZone
        return format
    }
}

extension City {
    func name(in locale: Locale) -> String { locale.language.languageCode == .arabic ? arabic : english }
    /// The system calls Palestine "Palestinian Territories".
    nonisolated func countryName(in locale: Locale) -> String {
        if country == "PS" { return String(localized: "country.palestine") }
        return locale.localizedString(forRegionCode: country) ?? country
    }
}

/// A row that shows the city and opens the list.
struct CityPicker: View {
    @Binding var code: String
    @State private var chooses = false
    @Environment(\.locale) private var locale

    var body: some View {
        Button {
            chooses = true
        } label: {
            LabeledContent {
                Text(verbatim: PrayerSpec.city(code).name(in: locale))
            } label: {
                IconLabel("prayers.city", .iconPlace)
            }
        }
        .foregroundStyle(Color(.anisText))
        .sheet(isPresented: $chooses) { CityList(selected: code) { code = $0 } }
    }
}

private struct CityList: View {
    let selected: String
    let choose: (String) -> Void

    @State private var text = ""
    /// Nil for a moment, while the names are prepared.
    @State private var search: CitySearch?
    @State private var cities: [City] = []
    @Environment(\.locale) private var locale
    @Environment(\.dismiss) private var dismiss

    var body: some View {
        NavigationStack {
            List(cities) { city in
                Button {
                    choose(city.code)
                    dismiss()
                } label: {
                    HStack {
                        Text(verbatim: name(of: city)).anisText(.body)
                        Spacer(minLength: 0)
                        if city.code == selected { Image(.iconCheck) }
                    }
                    .foregroundStyle(Color(.anisText))
                    .contentShape(.rect)
                }
                .accessibilityAddTraits(city.code == selected ? .isSelected : [])
                .accessibilityIdentifier("city.\(city.code)")
                .rowStyle()
            }
            .anisBackground()
            .overlay {
                if search != nil, cities.isEmpty { Text("prayers.noCity").anisText(.body) }
            }
            .searchable(text: $text, placement: .navigationBarDrawer(displayMode: .always))
            .task {
                let (home, locale) = (home, locale)
                let ready = await Task.detached {
                    CitySearch(PrayerSpec.cities, home: home) { $0.countryName(in: locale) }
                }.value
                cities = ready.search(text)
                search = ready
            }
            .onChange(of: text) { cities = search?.search(text) ?? [] }
            .navigationTitle("prayers.city")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button {
                        dismiss()
                    } label: {
                        IconLabel("action.cancel", .iconClose)
                    }
                }
            }
        }
    }

    private var home: String { PrayerSpec.city(selected).country }

    /// With its country, except in the country of the person.
    private func name(of city: City) -> String {
        let name = city.name(in: locale)
        if city.country == home { return name }
        return String(localized: "city.in \(name) \(city.countryName(in: locale))")
    }
}
