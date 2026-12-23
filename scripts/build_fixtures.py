#!/usr/bin/env python3
"""Write shared/fixtures/*.json from the reference code. Java and Swift must reproduce every value."""
import hashlib
import json
import math
import sys
from pathlib import Path

SHARED = Path(__file__).resolve().parent.parent / "shared"
sys.path.insert(0, str(SHARED / "reference"))
from planner import Mushaf, load_change_percent, plan  # noqa: E402
from search import normalize  # noqa: E402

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


def main():
    stale = []
    for name, value in {"planner": planner(), "search": search(), "qibla": qibla(), "password": password()}.items():
        path = SHARED / "fixtures" / f"{name}.json"
        content = json.dumps(value, ensure_ascii=False, separators=(",", ":") if name == "planner" else None,
                             indent=None if name == "planner" else 2) + "\n"
        if not path.exists() or path.read_text(encoding="utf-8") != content:
            stale.append(path.name)
            if "--check" not in sys.argv:
                path.write_text(content, encoding="utf-8")
    if "--check" in sys.argv and stale:
        sys.exit(f"stale fixtures: {', '.join(stale)}. Run `make fixtures`.")
    print("fixtures: up to date" if not stale else f"fixtures: wrote {', '.join(stale)}")


if __name__ == "__main__":
    main()
