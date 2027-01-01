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
        let clock = app.clock(preferences)
        TwoPanes(scene: .town) {
            BetweenPrayers().onSky(hasTown: false)
        } second: {
            VStack(spacing: 0) {
                PrayerRows { choice = Choice(calls: [$0]) }
                if !clock.method.isVerified { unverified }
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

    private func row(_ title: LocalizedStringKey, _ icon: ImageResource) -> some View {
        HStack {
            IconLabel(title, icon)
            Spacer()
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

/// The sun crosses the horizon at sunrise and at Maghrib. In Arabic the day goes from right to left.
private struct DayArc: View {
    let times: PrayerTimes
    /// Minutes after midnight.
    let now: Double
    let next: Prayer

    @Environment(\.layoutDirection) private var direction

    var body: some View {
        GeometryReader { geometry in
            let size = geometry.size
            Path { path in
                path.move(to: CGPoint(x: 0, y: horizon(size)))
                path.addLine(to: CGPoint(x: size.width, y: horizon(size)))
            }
            .stroke(Color(.anisSkyLine), style: StrokeStyle(lineWidth: 1, dash: [2, 5]))
            day(to: last, size).stroke(Color(.anisSkyLine), style: Self.line)
            // In Arabic the day goes from right to left. The part that is over is bright, to say so.
            day(to: shown, size).stroke(Color(.anisOnSky), style: Self.line)
            ForEach(Prayer.allCases, id: \.self) { prayer in
                dot(prayer).position(point(Double(times[prayer]), size))
            }
            marker(size).position(point(shown, size))
        }
        .environment(\.layoutDirection, .leftToRight)
        .accessibilityHidden(true)
    }

    private static let line = StrokeStyle(lineWidth: 3, lineCap: .round, lineJoin: .round)

    /// Gold is the next prayer, full is over, and a ring is still to come.
    @ViewBuilder private func dot(_ prayer: Prayer) -> some View {
        // Sunrise is the end of Fajr, not a prayer.
        let width: Double = prayer == .sunrise ? 5 : prayer == next ? 14 : 9
        if prayer == next {
            Circle().fill(Color(.anisSkyAccent)).frame(width: width)
        } else if Double(times[prayer]) <= now {
            Circle().fill(Color(.anisOnSky)).frame(width: width)
        } else {
            Circle().fill(Color(.anisSky)).stroke(Color(.anisOnSkyMuted), lineWidth: 2).frame(width: width)
        }
    }

    /// The only thing that moves, with an arrow that shows where it goes.
    @ViewBuilder private func marker(_ size: CGSize) -> some View {
        if (Double(times[.sunrise])...Double(times[.maghrib])).contains(now) {
            ZStack {
                Circle().fill(Color(.anisSkyDaySun).opacity(0.25)).frame(width: 32)
                ForEach(0..<8) { ray in
                    Capsule().fill(Color(.anisSkyDaySun)).frame(width: 7, height: 3)
                        .offset(x: 19)
                        .rotationEffect(.degrees(Double(ray) * 45))
                }
                Circle().fill(Color(.anisSkyDaySun)).frame(width: 26)
                Arrow().stroke(Color(.anisOnSkyAccent), style: Self.arrow).frame(width: 12, height: 9)
                    .rotationEffect(heading(size))
            }
        } else {
            ZStack {
                MoonView(phase: Moon(evening: .today).phase).frame(width: 18)
                if shown > first, shown < last {
                    // Inside the moon, it would hide the phase.
                    Arrow().stroke(Color(.anisOnSky), style: Self.arrow).frame(width: 12, height: 9)
                        .offset(x: 20)
                        .rotationEffect(heading(size))
                }
            }
            // On the line, it would hide the prayer that has just started.
            .offset(y: -24)
        }
    }

    private static let arrow = StrokeStyle(lineWidth: 2.5, lineCap: .round, lineJoin: .round)

    private var shown: Double { now.clamped(to: first...last) }

    /// The way of the line at this minute.
    private func heading(_ size: CGSize) -> Angle {
        let (before, after) = (point(shown - 1, size), point(shown + 1, size))
        return .radians(atan2(after.y - before.y, after.x - before.x))
    }

    private func day(to end: Double, _ size: CGSize) -> Path {
        Path { path in
            guard end > first else { return }
            path.addLines((Array(stride(from: first, to: end, by: 6)) + [end]).map { point($0, size) })
        }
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

/// It points to the right. Without its tail, it looks like a clock in the sun.
private nonisolated struct Arrow: Shape {
    func path(in rect: CGRect) -> Path {
        let tip = CGPoint(x: rect.maxX, y: rect.midY)
        let back = rect.maxX - rect.height / 2
        return Path { path in
            path.addLines([CGPoint(x: rect.minX, y: rect.midY), tip])
            path.addLines([CGPoint(x: back, y: rect.minY), tip, CGPoint(x: back, y: rect.maxY)])
        }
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
        format.timeZone = TimeZone(secondsFromGMT: method.secondsFromUTC) ?? .gmt
        return format
    }
}

extension City {
    func name(in locale: Locale) -> String { locale.language.languageCode == .arabic ? arabic : english }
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
                        Text(verbatim: city.name(in: locale)).anisText(.body)
                        Spacer(minLength: 0)
                        if city.code == selected { Image(.iconCheck) }
                    }
                    .foregroundStyle(Color(.anisText))
                    .contentShape(.rect)
                }
                .accessibilityAddTraits(city.code == selected ? .isSelected : [])
                .rowStyle()
            }
            .anisBackground()
            .searchable(text: $text, placement: .navigationBarDrawer(displayMode: .always))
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

    private var cities: [City] {
        text.isEmpty
            ? PrayerSpec.cities
            : PrayerSpec.cities.filter {
                $0.arabic.localizedStandardContains(text) || $0.english.localizedStandardContains(text)
            }
    }
}
