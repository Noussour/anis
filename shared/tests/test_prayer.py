import datetime
import json
import sys
import unittest
from pathlib import Path

SHARED = Path(__file__).resolve().parent.parent
sys.path.insert(0, str(SHARED / "reference"))
from prayer import times  # noqa: E402

SPEC = json.loads((SHARED / "spec" / "prayer.json").read_text())

# Read on 2026-12-23 from https://api.aladhan.com/v1/timings, method 19 (Algeria), an independent program.
# Order: Fajr, sunrise, Dhuhr, Asr, sunset, Isha.
ALADHAN = [
    (36.7538, 3.0588, "2027-02-08", "06:16 07:44 13:02 15:56 18:20 19:43"),
    (36.7538, 3.0588, "2027-06-15", "03:37 05:28 12:48 16:40 20:08 21:52"),
    (36.7538, 3.0588, "2027-10-05", "05:20 06:46 12:36 15:55 18:26 19:47"),
    (35.6971, -0.6308, "2027-02-08", "06:30 07:57 13:17 16:13 18:37 19:58"),
    (36.3650, 6.6147, "2027-06-15", "03:25 05:15 12:34 16:25 19:53 21:36"),
    (22.7850, 5.5228, "2027-02-08", "05:58 07:14 12:52 16:05 18:30 19:42"),
    (22.7850, 5.5228, "2027-06-15", "04:26 05:53 12:38 15:56 19:24 20:45"),
]


class PrayerTest(unittest.TestCase):
    def test_agrees_with_an_independent_program_within_a_minute(self):
        for latitude, longitude, day, expected in ALADHAN:
            found = times(datetime.date.fromisoformat(day), latitude, longitude, SPEC["utcOffsetHours"],
                          {**SPEC, "maghribOffsetMinutes": 0})
            for name, text in zip(found, expected.split()):
                hours, minutes = map(int, text.split(":"))
                self.assertLessEqual(abs(found[name] - hours * 60 - minutes), 1, f"{day} {name}")

    def test_maghrib_in_algiers_is_the_latest_of_the_three_sources(self):
        found = times(datetime.date(2027, 2, 8), 36.7538, 3.0588, SPEC["utcOffsetHours"], SPEC)
        self.assertEqual(18 * 60 + 24, found["maghrib"])

    def test_has_every_wilaya_once(self):
        cities = json.loads((SHARED / "spec" / "cities.json").read_text())
        self.assertEqual([f"{number:02}" for number in range(1, 59)], [city["code"] for city in cities])
        for city in cities:
            self.assertTrue(18 < city["latitude"] < 38 and -9 < city["longitude"] < 12, city["en"])
