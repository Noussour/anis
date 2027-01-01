#!/usr/bin/env python3
"""Write shared/fixtures/*.json from the reference code. Java and Swift must reproduce every value."""
import datetime
import hashlib
import json
import math
import random
import sys
import zoneinfo
from pathlib import Path

SHARED = Path(__file__).resolve().parent.parent / "shared"
sys.path.insert(0, str(SHARED / "reference"))
from follower import LETTERS, Follower, Pause, PrayerFollower, Transcript, letters, lit, words  # noqa: E402
from moon import phase  # noqa: E402
from planner import Mushaf, load_change_percent, plan  # noqa: E402
from prayer import times  # noqa: E402
from recall import KNOWN, rate, suggest  # noqa: E402
from schedule import LAST_NIGHT, night_number, schedule  # noqa: E402
from search import normalize  # noqa: E402
from stories import stories  # noqa: E402

LAST = 6214
KAABA = (21.4225241, 39.8261818)
# Each one has something the others do not: summer time, a night without darkness, a day without sunset, half hours.
WORLD = {"Paris": "2988507", "Stockholm": "2673730", "Reykjavik": "3413829", "Murmansk": "524305", "Mecca": "104515",
         "New York": "5128581", "Kathmandu": "1283240", "Auckland": "2193733", "Jakarta": "1642911", "Tehran": "112931",
         "Lisbon": "2267057"}
KARACHI = "1174872"
# Of the year 1448, in the Umm al-Qura calendar.
RAMADAN = {datetime.date(2027, 2, 8) + datetime.timedelta(days=day) for day in range(29)}


def mushaf():
    index = json.loads((SHARED / "spec" / "warsh-index.json").read_text())
    return Mushaf(index["lettersUntil"], index["surahEnds"], index["divisionEnds"])


def planner():
    m = mushaf()
    cases = []

    def add(name, start, target, nights, rakaat):
        cases.append({"name": name, "start": start, "target": target, "nights": nights, "rakaat": rakaat,
                      "plan": plan(m, start, target, nights, rakaat)})

    add("whole Quran, 29 nights, 8 rakaat", 0, LAST, 29, 8)
    add("whole Quran, 30 nights, 8 rakaat", 0, LAST, 30, 8)
    add("whole Quran, 29 nights, 20 rakaat", 0, LAST, 29, 20)
    add("whole Quran in one night", 0, LAST, 1, 2)
    add("last ten nights from the middle", 3153, LAST, 10, 8)
    add("fewer verses than rakaat", LAST - 3, LAST, 1, 8)
    add("already finished", LAST, LAST, 2, 8)

    tenth = cases[0]["plan"][9]["end"]
    add("night 11 missed", tenth, LAST, 18, 8)
    add("nights 11 to 13 missed", tenth, LAST, 16, 8)
    changes = [{"start": 0, "target": LAST, "nights": 29, "position": tenth, "nightsLeft": left,
                "percent": load_change_percent(m, 0, LAST, 29, tenth, left)} for left in (19, 18, 16)]
    return {"cases": cases, "loadChanges": changes}


def follower():
    """Made-up letters, never the Quran."""
    dice = random.Random(604)
    alphabet = sorted(LETTERS)

    def word(length):
        return "".join(alphabet[int(dice.random() * len(alphabet))] for _ in range(length))

    def listen(sound, rate, answers):
        """What `Transcript` gives for each answer. A letter counts half a second after it was said. The letters after it
        are a guess, and the model also guesses a few that nobody said. 6% of the letters are wrong."""
        written = [c and (alphabet[int(dice.random() * len(alphabet))] if dice.random() < 0.06 else c) for c in sound]
        counted = 0
        for step in range(1, answers * len(sound) // rate):
            until = step * rate // answers
            if not any(sound[max(0, until - 3 * rate // 2):until]):
                yield step, until, "", ""  # Silence
                continue
            settled = max(counted, until - rate // 2)
            guess = [c for c in written[settled:until] if c] + [c for c in sound[until:until + int(dice.random() * 6)] if c]
            yield step, until, "".join(c for c in written[counted:settled] if c), "".join(guess)
            counted = settled

    def follow(verses, said, common=(), searches=False, moves=None, looks=None, opening="", parts=(0,), rate=4, answers=2):
        """`said` holds texts, and numbers for seconds of silence. `moves` and `looks` are by step and by the text said."""
        passage = Follower(verses, common, searches, opening, parts)
        sound, starts = [], []  # Letter by letter, and None for silence
        for part in said:
            starts.append(answers * len(sound) // rate + 1)
            sound += [None] * int(part * rate) if isinstance(part, (int, float)) else list(part)
        looks = {starts[part]: span for part, span in (looks or {}).items()}
        steps = []
        for step, until, counts, guess in listen(sound, rate, answers):
            case = {"said": counts, "guess": guess, "pause": sound[until - 1] is None, "now": step / answers}
            if step in (moves or {}):
                case["move"] = passage.start(moves[step])
                passage.move(case["move"])
            if step in looks:
                case["look"] = [passage.start(verse) for verse in looks[step]]
                passage.look(*case["look"])
            case["found"] = passage.hear(counts, guess, case["pause"], case["now"])
            case |= {"position": passage.position, "verse": passage.verse, "place": passage.place,
                     "band": passage.band, "looking": passage.is_looking}
            steps.append(case)
        return {"verses": verses, "common": list(common), "searches": searches, "opening": opening,
                "parts": list(parts), "steps": steps}

    # A person recites, repeats a verse, stops, says something else and goes on.
    v = [word(n) for n in (22, 9, 41, 30, 64, 18, 35, 120, 27, 50, 33, 45)]
    v[6] = v[3][:24] + word(11)  # Two verses that begin alike
    near = follow(v, [v[0], v[1], 0.75, v[2], 0.75, v[3], v[3], v[4], 0.75, v[5], 0.75, v[6], 15, word(90), 7.5,
                      v[7], 0.5, v[8], 0.5, v[9], 0.5, v[10], 0.5, v[11], 3], moves={40: 1, 150: 8})
    # Fast, with words that are not understood, then one word in the middle of a verse.
    fast = follow(v, [v[0], v[1], v[2], word(30), v[4][20:], v[5], v[6], 4, v[7][8:22], 4], rate=10)
    # The first verse, a word of the second one, the first verse again, then nothing.
    again = follow([word(n) for n in (30, 26, 24, 33)], [])
    again = follow(again["verses"], [again["verses"][0], 3, again["verses"][1][:5], 3, again["verses"][0], 20], rate=6)
    # Short verses to the last one, the second and the third again, and the end of a verse twice.
    s = [word(n) for n in (17, 12, 11, 19, 18, 18, 25)]
    back = follow(s, [*s, 0.5, s[1], 0.5, s[2], s[3], s[3][8:], s[4], 5], rate=8, answers=4)
    shown = [sum(len(verse) for verse in s[:i]) <= step["band"][0] for step in back["steps"] for i in (6,)]
    assert True in shown and back["steps"][-1]["band"][1] == sum(len(verse) for verse in s[:5])
    # Verses made of words. A person takes a breath and says the last four words again, or the last two.
    v = [[word(n) for n in lengths] for lengths in ((4, 6, 3, 5, 7), (5, 2, 6, 4, 3, 7, 4, 5, 3, 6), (6, 3, 5, 4, 8, 2, 5))]
    breath = follow([" ".join(verse) for verse in v],
                    ["".join(part) if isinstance(part, list) else part for part in
                     (v[0], v[1][:8], 0.75, v[1][4:], v[2][:5], 0.75, v[2][3:], 5)], rate=8, answers=4)
    bands = [step["band"] for step in breath["steps"]]
    assert any(a[1] - b[1] > 8 for a, b in zip(bands, bands[1:])) and bands[-1][1] == len("".join(map("".join, v)))
    # A person starts on the page or not, after words that are also in verse 60 and two letters more, and goes on far away.
    w = [word(20 + int(dice.random() * 50)) for _ in range(150)]
    w[90] = w[12]  # Twice, so the nearest one is the right one
    far = follow(w, [w[60] + w[61][:2], 4, w[12], w[13], w[100], w[101], w[102], word(60), 2, w[60], w[3], w[4], 8, w[60][-20:],
                     w[90], w[91], w[92], 3], common=[60], searches=True, looks={0: (10, 15), 12: (88, 95)})

    # Prayers of four rak'at with verses in the first two. The opening is said four times. The end of the first part is
    # heard in the first prayer, and not in the second one. In the third one, the first opening is not heard.
    o, p = word(140), [word(n) for n in (20, 31, 26, 24, 17, 22)]
    after = [2, word(12), 6, word(12), 8, word(12), 3]
    prayers = [follow(p, [*first, *after, o, 1, *p[3:], *after, o, *after, o, *after], opening=o, parts=(0, 3))
               for first in ([o, 1, *p[:3]], [o, 1, p[0], word(40)], [word(30), 6, p[0], p[1], word(15)])]

    # Everyday prayers. Verses 10 to 13 and 30 to 32 are proposed, and verses 0 to 2 are the opening, which is common.
    q = [word(18 + int(dice.random() * 30)) for _ in range(60)]
    opening, parts = "".join(q[:3]), [(10, 14), (30, 33)]

    def pray(first, second, moves=None):
        proposed = [verse for start, end in parts for verse in q[start:end]]
        whole = Follower(q, [0, 1, 2], True)
        follower = PrayerFollower(Follower(proposed, opening=opening, parts=(0, 4)), whole,
                                  [whole.start(start) for start, _ in parts])
        sound = []
        for part in [opening, 1, *first, 2, word(12), 8, opening, 1, *second, 3]:
            sound += [None] * (part * 4) if isinstance(part, int) else list(part)
        steps = []
        for step, until, counts, guess in listen(sound, 4, 2):
            case = {"said": counts, "guess": guess, "pause": sound[until - 1] is None, "now": step / 2}
            if step in (moves or {}):
                case["move"] = moves[step]
                follower.move(moves[step])
            case |= {"found": follower.hear(counts, guess, case["pause"], case["now"]), "left": follower.has_left,
                     "position": follower.current.position, "place": follower.current.place,
                     "band": follower.current.band}
            steps.append(case)
        return {"whole": q, "common": [0, 1, 2], "parts": parts, "opening": opening, "steps": steps}

    # As proposed, another surah first, another one second, and the proposed ones in the other order.
    everyday = [pray(q[10:14], q[30:33]), pray(q[44:48], q[30:33], {130: 5}), pray(q[10:14], q[50:54], {20: 30}),
                pray(q[30:33], q[10:14])]
    assert [any(step["left"] for step in prayer["steps"]) for prayer in everyday] == [False, True, True, False]

    pause, levels = Pause(), []
    for i in range(560):  # A voice, a long silence, then a louder room, a voice in it, and the room again
        room = -50 if i < 260 else -34
        is_silent = i % 23 > 17 or 120 < i < 330 or i > 450
        level = round(room + (0 if is_silent else 28 if i < 260 else 9) + 4 * dice.random(), 2)
        pause.add(level)
        levels.append([level, pause.is_pause, pause.is_voice])
    spelled = " ".join(chr(c) for c in range(0x0621, 0x06D4) if chr(c).isalpha() or 0x064B <= c <= 0x0670)
    # Windows of 4 seconds. The model writes the rest of the verse before it is said, pressed at the end of the sound, and
    # what was cut, pressed at the start. A letter is held from 5 to 7 seconds, and one is heard wrong for a moment.
    verse = word(60)
    times = [0.12 + 0.16 * i + (2 if i > 30 else 0) for i in range(60)]
    transcript, windows, all_said = Transcript(), [], ""
    for step in range(1, 66):
        now, start = round(0.2 * step, 1), max(0, round(0.2 * step - 4, 1))
        inside = [i for i in range(60) if start <= times[i] < now - 0.1]
        before = [i for i in range(max(0, inside[0] - 3), inside[0])] if inside else []
        after = [i for i in range(60) if times[i] >= now - 0.1][:step % 5 + 2]
        heard = [[verse[i], round(0.04 * k, 2)] for k, i in enumerate(before)]
        heard += [["\u0628" if step == 20 and i == inside[-4] else verse[i], round(times[i] - start, 2)] for i in inside]
        heard += [[" ", round(now - start - 0.3, 2)]]
        heard += [[verse[i] + "\u064e", round(now - start - 0.04 * (len(after) - k), 2)] for k, i in enumerate(after)]
        said, guess = transcript.add(heard, start, now)
        windows.append({"start": start, "now": now, "written": heard, "said": said, "guess": guess})
        all_said += said
        assert len(all_said) <= sum(time < now for time in times) + 1  # Never what was not said yet
    assert verse in [all_said[:i] + all_said[i + 1:] for i in range(61)]  # Every letter once, and the wrong one
    # Words, a sign before one of them, and the number of a verse after another one.
    text = " ".join([word(3), word(5), "\u06de", word(2), word(4), "\u0661\u0662", word(6)])
    bands = [{"start": start, "band": band, "lit": lit(text, start, band)} for start, band in [
        (0, (0, 1)), (0, (2, 4)), (0, (3, 8)), (0, (8, 9)), (0, (9, 14)), (0, (13, 14)), (0, (14, 20)), (0, (20, 30)),
        (100, (0, 100)), (100, (90, 104)), (100, (107, 112)), (100, (119, 400))]]
    return {"cases": [near, far, *prayers, fast, again, back, breath], "prayers": everyday, "words": {"text": text, "bands": bands}, "windows": windows, "levels": levels, "letters": {"input": spelled, "output": letters(spelled), "words": words(" " + spelled + "  \u0661 ")}}


def recalls():
    """A person who knows nothing, then one who knows some surahs, for some days."""
    day, dice, cases = 86400, random.Random(114), []

    def add(memory, now, shown=()):
        found = suggest(memory, now, shown)
        cases.append({"memory": [[s, *memory[s]] for s in sorted(memory)], "now": now, "shown": list(shown),
                      "expected": found})
        return found

    for known in ((), (1, 2), range(1, 9), range(1, 38)):
        memory, now = {115 - n: (KNOWN, 0) for n in known}, 20000 * day
        if known:
            memory[67] = (KNOWN, now - 9 * day)  # A longer surah, that the person chose alone.
        for prayer in range(14):
            now += day // 5
            pair = add(memory, now)
            if prayer % 3 == 0:
                pair = add(memory, now, pair)
            for surah in pair:
                step = memory.get(surah, (0, 0))[0]
                memory[surah] = (rate(step, dice.random() < 0.7), now)
    return {"rates": [[step, rate(step, True), rate(step, False)] for step in range(7)], "cases": cases}


def schedules():
    m = mushaf()
    ideal = [night["end"] for night in plan(m, 0, LAST, 29, 8)]
    kept = [(n + 1, ([0] + ideal)[n], ideal[n]) for n in range(10)]
    whole = {"kind": "TARAWIH", "start": 0, "target": LAST, "nights": 29, "rakaat": 8}
    short = {"kind": "TARAWIH", "start": 0, "target": 292, "nights": 3, "rakaat": 8}
    cases = []

    def add(name, khatma, logs, today):
        cases.append({"name": name, **khatma, "logs": [list(log) for log in logs], "today": today,
                      "expected": schedule(m, **khatma, logs=logs, today=today)})

    add("before the first night", short, [], -3)
    add("first night", whole, [], 1)
    add("ten nights kept, tonight is the eleventh", whole, kept, 11)
    add("ten nights kept, already recited tonight", whole, kept, 10)
    add("night 11 missed", whole, kept, 12)
    add("nights 11 to 13 missed", whole, kept, 14)
    add("recited less than planned", short, [(1, 0, 40)], 2)
    add("recited more than planned", short, [(1, 0, 200)], 2)
    add("gap between two logged nights", short, [(1, 0, 90), (3, 90, 200)], 3)
    add("planned nights are over, reserve night", short, [(1, 0, 90)], 4)
    add("after the thirtieth night", short, [(1, 0, 90)], 31)
    add("finished early", short, [(1, 0, 292)], 2)

    # Without rak'at: each day has one part, which ends where the day ends.
    week = {"kind": "DAILY", "start": 0, "target": LAST, "nights": 7, "rakaat": 1}
    season = {**week, "nights": 90}
    year = {**week, "nights": 365}
    days = [night["end"] for night in plan(m, 0, LAST, 90, 1)]
    read = [(n + 1, ([0] + days)[n], days[n]) for n in range(20)]
    add("daily, first of seven days", week, [], 1)
    add("daily, first of ninety days", season, [], 1)
    add("daily, twenty of ninety days read", season, read, 21)
    add("daily, five of ninety days missed", season, read, 26)
    add("daily, day 40 of a year, nothing read", year, [], 40)
    add("daily, the last planned day", week, [(1, 0, 900), (5, 900, 4000)], 7)
    add("daily, after the planned days", week, [(1, 0, 900), (5, 900, 4000)], 12)
    evening = datetime.date(2027, 2, 7)
    clock = ("2027-02-07T20:30", "2027-02-08T01:15", "2027-02-08T11:59", "2027-02-08T12:00", "2027-02-06T21:00",
             "2027-03-08T21:00")
    # The end of a year, then the end of February in a leap year.
    others = (("2027-12-30", "2028-01-01T00:40"), ("2027-12-30", "2028-01-01T12:00"), ("2028-02-28", "2028-03-01T09:00"))
    numbers = [{"kind": kind, "firstEvening": first, "now": now,
                "night": night_number(datetime.date.fromisoformat(first), datetime.datetime.fromisoformat(now), kind)}
               for kind in LAST_NIGHT for first, now in [(evening.isoformat(), now) for now in clock] + list(others)]
    # The same instant for a person who travels: the clock of the place decides.
    instant = datetime.datetime(2027, 2, 10, 10, 30, tzinfo=datetime.timezone.utc)
    travels = [{"kind": kind, "firstEvening": evening.isoformat(), "instant": instant.strftime("%Y-%m-%dT%H:%M:%SZ"),
                "minutesFromUtc": minutes, "night": night_number(
                    evening, instant.astimezone(datetime.timezone(datetime.timedelta(minutes=minutes))), kind)}
               for kind in LAST_NIGHT for minutes in (-660, 60, 89, 90, 120, 809, 810, 840)]
    # The first and last days of Sha'ban and Ramadan in the Umm al-Qura calendar, and ordinary days around them.
    usual = [{"date": date, "kind": kind} for kind, dates in {
        "DAILY": ("2026-01-19", "2026-03-20", "2026-12-24", "2027-01-08", "2027-03-09", "2027-06-15", "2028-12-16",
                  "2029-02-14"),
        "TARAWIH": ("2026-01-20", "2026-03-19", "2027-01-09", "2027-02-08", "2027-03-08", "2028-12-17", "2029-02-13"),
    }.items() for date in dates]
    return {"cases": cases, "nightNumbers": numbers, "travels": travels, "usualKinds": usual}


def places():
    """The cities of both lists, with their time zone and their method."""
    spec = json.loads((SHARED / "spec" / "prayer.json").read_text())
    result = {city["code"]: (city["latitude"], city["longitude"], "Africa/Algiers", spec["methods"]["algeria"])
              for city in json.loads((SHARED / "spec" / "cities.json").read_text())}
    for line in (SHARED / "spec" / "world.tsv").read_text(encoding="utf-8").splitlines():
        code, _, _, _, country, zone, latitude, longitude, _ = line.split("\t")
        method = spec["countries"].get(country, spec["otherCountries"])
        result[code] = (float(latitude), float(longitude), zone, spec["methods"][method])
    return result


def prayer_times(place, day):
    latitude, longitude, zone, method = place
    noon = datetime.datetime.combine(day, datetime.time(12), zoneinfo.ZoneInfo(zone))
    return times(day, latitude, longitude, noon.utcoffset().total_seconds() / 3600, method, day in RAMADAN), noon


def prayer():
    cities, cases = places(), []
    days = [(code, ("2027-02-08", "2027-03-09", "2027-06-21", "2027-12-21", "2028-02-29"))
            for code in ("16", "31", "25", "11", "37", "54")]
    # In Ramadan, after it, in the longest and the shortest day, and where the clocks change.
    days += [(code, ("2027-02-15", "2027-03-14", "2027-03-28", "2027-06-21", "2027-12-21")) for code in WORLD.values()]
    for code, dates in days:
        for day in dates:
            minutes, _ = prayer_times(cities[code], datetime.date.fromisoformat(day))
            cases.append({"city": code, "date": day, "minutes": minutes})
    shadow = json.loads((SHARED / "spec" / "prayer.json").read_text())["hanafiAsrShadow"]
    for code in ("16", KARACHI, *(WORLD[name] for name in ("Paris", "Reykjavik", "Murmansk", "Auckland"))):
        *place, method = cities[code]
        for day in ("2027-02-15", "2027-06-21", "2027-12-21"):
            minutes, _ = prayer_times((*place, {**method, "asrShadow": shadow}), datetime.date.fromisoformat(day))
            cases.append({"city": code, "date": day, "hanafi": True, "minutes": minutes})
    return cases


def prayer_clock():
    """The last prayer and the next one around midnight, when Isha may belong to the day before."""
    cities, cases = places(), []
    for code, hours in ((WORLD["Reykjavik"], ("2027-06-21T23:55", "2027-06-22T00:10", "2027-06-22T01:00", "2027-06-22T02:30")),
                        (WORLD["New York"], ("2027-03-13T23:30", "2027-03-14T03:30", "2027-03-14T12:00")),
                        (WORLD["Kathmandu"], ("2027-06-21T00:10", "2027-06-21T12:10")),
                        ("16", ("2027-02-08T00:10", "2027-02-08T09:00"))):
        for hour in hours:
            now = datetime.datetime.fromisoformat(hour).replace(tzinfo=zoneinfo.ZoneInfo(cities[code][2]))
            starts = []
            for shift in (-2, -1, 0, 1, 2):
                day = now.date() + datetime.timedelta(days=shift)
                minutes, noon = prayer_times(cities[code], day)
                midnight = noon.astimezone(datetime.timezone.utc) - datetime.timedelta(hours=12)
                starts += [(midnight + datetime.timedelta(minutes=minute), name, day.isoformat())
                           for name, minute in minutes.items() if name != "sunrise"]
            last = max(start for start in starts if start[0] <= now)
            following = min(start for start in starts if start[0] > now)
            cases.append({"city": code, "now": now.astimezone(datetime.timezone.utc).strftime("%Y-%m-%dT%H:%M:%SZ"),
                          **{name: {"prayer": start[1], "day": start[2], "start": start[0].strftime("%Y-%m-%dT%H:%M:%SZ")}
                             for name, start in (("last", last), ("next", following))}})
    return cases


def moon():
    first = (datetime.date(2027, 2, 7) - datetime.date(1970, 1, 1)).days
    return [{"date": (datetime.date(1970, 1, 1) + datetime.timedelta(days=day)).isoformat(), "phase": round(phase(day), 2)}
            for day in (*range(first, first + 30), first - 1000, first + 5000)]


def search():
    # Everyday words only. Never put Quran text in a fixture.
    words = ["كِتَاب", "الكتابُ", "مَدْرَسَة", "مدرسه", "سؤال", "شيء", "  بيت   كبير ", "علـــم", "رأى", "abc 12", ""]
    return [{"input": word, "output": normalize(word)} for word in words]


def qibla():
    cities = {"Algiers": (36.7538, 3.0588), "Oran": (35.6971, -0.6308), "Constantine": (36.3650, 6.6147),
              "Tamanrasset": (22.7850, 5.5228)}
    result = []
    for name, (latitude, longitude) in cities.items():
        phi, kaaba = math.radians(latitude), math.radians(KAABA[0])
        delta = math.radians(KAABA[1] - longitude)
        bearing = math.degrees(math.atan2(math.sin(delta), math.cos(phi) * math.tan(kaaba) - math.sin(phi) * math.cos(delta)))
        result.append({"city": name, "latitude": latitude, "longitude": longitude, "trueBearing": round(bearing % 360, 2)})
    return {"kaaba": {"latitude": KAABA[0], "longitude": KAABA[1]}, "toleranceDegrees": 0.05, "cases": result}


def password():
    # Made-up test values, never real credentials.
    password_text, salt, rounds = "ليلة-Test-2026", bytes(range(16)), 600_000
    key = hashlib.pbkdf2_hmac("sha256", password_text.encode(), salt, rounds, 32)
    return {"algorithm": "PBKDF2-HMAC-SHA256", "password": password_text, "saltHex": salt.hex(),
            "iterations": rounds, "keyHex": key.hex()}


def by_step(told):
    """One step on each line, so that a story can be read from one day to the next."""
    def line(value):
        return json.dumps(value, ensure_ascii=False)

    written = []
    for story in told:
        steps = ",\n".join("  " + line(step) for step in story["steps"])
        head = line({key: value for key, value in story.items() if key not in ("steps", "logs")})
        written.append(f'{head[:-1]}, "steps": [\n{steps}],\n "logs": {line(story["logs"])}}}')
    return "[" + ",\n".join(written) + "]\n"


def main():
    stale = []
    for name, value in {"planner": planner(), "schedule": schedules(), "stories": stories(mushaf()), "prayer": prayer(), "prayer-clock": prayer_clock(),
                        "moon": moon(), "search": search(), "qibla": qibla(), "password": password(),
                        "follower": follower(), "recall": recalls()}.items():
        path = SHARED / "fixtures" / f"{name}.json"
        compact = name in ("planner", "schedule", "follower", "recall")
        content = json.dumps(value, ensure_ascii=False, separators=(",", ":") if compact else None,
                             indent=None if compact else 2) + "\n"
        if name == "stories":
            content = by_step(value)
        if not path.exists() or path.read_text(encoding="utf-8") != content:
            stale.append(path.name)
            if "--check" not in sys.argv:
                path.write_text(content, encoding="utf-8")
    if "--check" in sys.argv and stale:
        sys.exit(f"stale fixtures: {', '.join(stale)}. Run `make fixtures`.")
    print("fixtures: up to date" if not stale else f"fixtures: wrote {', '.join(stale)}")


if __name__ == "__main__":
    main()
