#!/usr/bin/env python3
"""Write shared/fixtures/*.json from the reference code. Java and Swift must reproduce every value."""
import datetime
import hashlib
import json
import math
import sys
from pathlib import Path

SHARED = Path(__file__).resolve().parent.parent / "shared"
sys.path.insert(0, str(SHARED / "reference"))
from moon import phase  # noqa: E402
from planner import Mushaf, load_change_percent, plan  # noqa: E402
from prayer import times  # noqa: E402
from schedule import LAST_NIGHT, night_number, schedule  # noqa: E402
from search import normalize  # noqa: E402
from stories import stories  # noqa: E402

LAST = 6214
KAABA = (21.4225241, 39.8261818)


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


def prayer():
    spec = json.loads((SHARED / "spec" / "prayer.json").read_text())
    cities = {city["code"]: city for city in json.loads((SHARED / "spec" / "cities.json").read_text())}
    cases = []
    for code in ("16", "31", "25", "11", "37", "54"):
        for day in ("2027-02-08", "2027-03-09", "2027-06-21", "2027-12-21", "2028-02-29"):
            city = cities[code]
            cases.append({"city": code, "date": day, "minutes": times(datetime.date.fromisoformat(day), city["latitude"],
                                                                      city["longitude"], spec["utcOffsetHours"], spec)})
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
    for name, value in {"planner": planner(), "schedule": schedules(), "stories": stories(mushaf()), "prayer": prayer(),
                        "moon": moon(), "search": search(), "qibla": qibla(), "password": password()}.items():
        path = SHARED / "fixtures" / f"{name}.json"
        compact = name in ("planner", "schedule")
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
