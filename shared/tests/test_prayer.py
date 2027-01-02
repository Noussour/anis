import datetime
import json
import sys
import unittest
import zoneinfo
from pathlib import Path

SHARED = Path(__file__).resolve().parent.parent
sys.path.insert(0, str(SHARED / "reference"))
from prayer import times  # noqa: E402

SPEC = json.loads((SHARED / "spec" / "prayer.json").read_text())
ALGERIA = SPEC["methods"]["algeria"]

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

# Read on 2027-01-01 from the same program, with the method of each city and latitudeAdjustmentMethod 3 (angle based).
WORLD = [
    ("france", 48.8534, 2.3488, "Europe/Paris", "2027-02-15",
     "06:50 07:59 13:05 15:41 18:11 19:20"),  # Paris
    ("france", 48.8534, 2.3488, "Europe/Paris", "2027-06-21",
     "04:13 05:47 13:52 18:10 21:58 23:32"),  # Paris
    ("france", 48.8534, 2.3488, "Europe/Paris", "2027-12-21",
     "07:23 08:41 12:49 14:39 16:56 18:14"),  # Paris
    ("league", 51.5085, -0.1257, "Europe/London", "2027-02-15",
     "05:23 07:15 12:15 14:44 17:15 19:01"),  # London
    ("league", 51.5085, -0.1257, "Europe/London", "2027-06-21",
     "02:31 04:43 13:02 17:25 21:21 23:27"),  # London
    ("league", 51.5085, -0.1257, "Europe/London", "2027-12-21",
     "05:59 08:04 11:58 13:37 15:53 17:51"),  # London
    ("league", 59.3294, 18.0687, "Europe/Stockholm", "2027-02-15",
     "05:07 07:24 12:02 14:04 16:41 18:50"),  # Stockholm
    ("league", 59.3294, 18.0687, "Europe/Stockholm", "2027-06-21",
     "01:54 03:31 12:49 17:30 22:08 23:40"),  # Stockholm
    ("league", 59.3294, 18.0687, "Europe/Stockholm", "2027-12-21",
     "06:02 08:43 11:46 12:42 14:48 17:21"),  # Stockholm
    ("makkah", 21.4266, 39.8256, "Asia/Riyadh", "2027-02-15",
     "05:34 06:52 12:35 15:52 18:18 20:18"),  # Makkah
    ("makkah", 21.4266, 39.8256, "Asia/Riyadh", "2027-06-21",
     "04:11 05:39 12:22 15:42 19:06 20:36"),  # Makkah
    ("makkah", 21.4266, 39.8256, "Asia/Riyadh", "2027-12-21",
     "05:32 06:54 12:19 15:23 17:43 19:13"),  # Makkah
    ("southEastAsia", -6.2146, 106.8451, "Asia/Jakarta", "2027-02-15",
     "04:38 05:58 12:07 15:20 18:16 19:27"),  # Jakarta
    ("southEastAsia", -6.2146, 106.8451, "Asia/Jakarta", "2027-06-21",
     "04:38 06:01 11:54 15:16 17:47 19:02"),  # Jakarta
    ("southEastAsia", -6.2146, 106.8451, "Asia/Jakarta", "2027-12-21",
     "04:10 05:36 11:50 15:18 18:05 19:21"),  # Jakarta
    ("northAmerica", 40.7143, -74.006, "America/New_York", "2027-02-15",
     "05:34 06:50 12:10 15:05 17:31 18:47"),  # New York
    ("northAmerica", 40.7143, -74.006, "America/New_York", "2027-06-21",
     "03:45 05:25 12:58 16:58 20:31 22:11"),  # New York
    ("northAmerica", 40.7143, -74.006, "America/New_York", "2027-12-21",
     "05:54 07:16 11:54 14:14 16:32 17:54"),  # New York
    ("egypt", 30.0626, 31.2497, "Africa/Cairo", "2027-02-15",
     "05:08 06:35 12:09 15:18 17:43 19:01"),  # Cairo
    ("egypt", 30.0626, 31.2497, "Africa/Cairo", "2027-06-21",
     "04:08 05:54 12:57 16:32 19:59 21:33"),  # Cairo
    ("egypt", 30.0626, 31.2497, "Africa/Cairo", "2027-12-21",
     "05:14 06:47 11:53 14:41 16:59 18:22"),  # Cairo
    ("league", -36.8485, 174.7635, "Pacific/Auckland", "2027-02-15",
     "05:17 06:51 13:35 17:20 20:18 21:47"),  # Auckland
    ("league", -36.8485, 174.7635, "Pacific/Auckland", "2027-06-21",
     "06:01 07:34 12:23 14:54 17:12 18:40"),  # Auckland
    ("league", -36.8485, 174.7635, "Pacific/Auckland", "2027-12-21",
     "04:06 05:58 13:19 17:10 20:39 22:24"),  # Auckland
    ("league", 27.7017, 85.3206, "Asia/Kathmandu", "2027-02-15",
     "05:23 06:41 12:18 15:29 17:55 19:09"),  # Kathmandu
    ("league", 27.7017, 85.3206, "Asia/Kathmandu", "2027-06-21",
     "03:36 05:09 12:05 15:35 19:02 20:29"),  # Kathmandu
    ("league", 27.7017, 85.3206, "Asia/Kathmandu", "2027-12-21",
     "05:26 06:50 12:02 14:54 17:13 18:32"),  # Kathmandu
    ("league", 64.1355, -21.8954, "Atlantic/Reykjavik", "2027-02-15",
     "06:41 09:24 13:42 15:22 18:01 20:34"),  # Reykjavik
    ("league", 64.1355, -21.8954, "Atlantic/Reykjavik", "2027-06-21",
     "02:04 02:55 13:29 18:22 00:03 00:52"),  # Reykjavik
    ("league", 64.1355, -21.8954, "Atlantic/Reykjavik", "2027-12-21",
     "07:53 11:22 13:26 13:47 15:29 18:48"),  # Reykjavik
]


# Asr of the Hanafi school. Read on 2027-01-02 from the same program, with school=1: February, June, December.
HANAFI = [
    ("algeria", 36.7538, 3.0588, "Africa/Algiers", "16:47 17:56 15:56"),
    ("karachi", 24.8608, 67.0104, "Asia/Karachi", "16:49 17:16 16:12"),
    ("karachi", 34.5289, 69.1725, "Asia/Kabul", "15:56 16:57 15:08"),
    ("karachi", 23.7104, 90.4074, "Asia/Dhaka", "16:17 16:40 15:40"),
    ("league", 41.2647, 69.2163, "Asia/Tashkent", "16:13 17:40 15:16"),
    ("league", 51.5085, -0.1257, "Europe/London", "15:24 18:40 14:07"),
]


def minutes_apart(found, text):
    """In the shortest way, because the other program forgets the day of an Isha after midnight."""
    hours, minutes = map(int, text.split(":"))
    return abs((found - hours * 60 - minutes + 720) % 1440 - 720)


def hanafi(name):
    return {**SPEC["methods"][name], "asrShadow": SPEC["hanafiAsrShadow"]}


class PrayerTest(unittest.TestCase):
    def test_agrees_with_an_independent_program_within_a_minute(self):
        for latitude, longitude, day, expected in ALADHAN:
            found = times(datetime.date.fromisoformat(day), latitude, longitude, 1,
                          {**ALGERIA, "maghribOffsetMinutes": 0})
            for name, text in zip(found, expected.split()):
                self.assertLessEqual(minutes_apart(found[name], text), 1, f"{day} {name}")

    def test_agrees_with_it_in_the_rest_of_the_world(self):
        for name, latitude, longitude, zone, day, expected in WORLD:
            noon = datetime.datetime.fromisoformat(day + "T12:00").replace(tzinfo=zoneinfo.ZoneInfo(zone))
            found = times(noon.date(), latitude, longitude, noon.utcoffset().total_seconds() / 3600,
                          {**SPEC["methods"][name], "maghribOffsetMinutes": 0}, is_ramadan=day == "2027-02-15")
            for prayer, text in zip(found, expected.split()):
                # Where the sun stays low, Asr moves fast and the two programs round its place differently.
                allowed = 2 if prayer == "asr" and latitude > 55 else 1
                self.assertLessEqual(minutes_apart(found[prayer], text), allowed, f"{zone} {day} {prayer}")

    def test_asr_of_the_hanafi_school_agrees_with_it_and_moves_nothing_else(self):
        for name, latitude, longitude, zone, expected in HANAFI:
            for day, text in zip(("2027-02-15", "2027-06-21", "2027-12-21"), expected.split()):
                noon = datetime.datetime.fromisoformat(day + "T12:00").replace(tzinfo=zoneinfo.ZoneInfo(zone))
                usual, later = (times(noon.date(), latitude, longitude, noon.utcoffset().total_seconds() / 3600, method)
                                for method in (SPEC["methods"][name], hanafi(name)))
                self.assertLessEqual(minutes_apart(later["asr"], text), 1, f"{zone} {day}")
                self.assertLess(usual["asr"], later["asr"])
                self.assertEqual(usual, {**later, "asr": usual["asr"]})

    def test_every_day_has_its_six_times_in_order_everywhere(self):
        latitudes = {}
        for line in (SHARED / "spec" / "world.tsv").read_text(encoding="utf-8").splitlines():
            parts = line.split("\t")
            latitudes.setdefault(SPEC["countries"].get(parts[4], SPEC["otherCountries"]), []).append(float(parts[6]))
        for name, places in latitudes.items():
            for latitude in {min(places), sum(places) / len(places), max(places), *(45, 50, 60, 65) * (name == "league")}:
                for day in range(0, 365, 3):
                    for method in (SPEC["methods"][name], hanafi(name)):
                        found = times(datetime.date(2027, 1, 1) + datetime.timedelta(days=day), latitude, 0, 0, method,
                                      is_ramadan=True)
                        self.assertEqual(sorted(found.values()), list(found.values()), f"{name} {latitude} {day}")
                        self.assertLess(found["isha"], found["fajr"] + 1440, f"{name} {latitude} {day}")

    def test_maghrib_in_algiers_is_the_latest_of_the_three_sources(self):
        found = times(datetime.date(2027, 2, 8), 36.7538, 3.0588, 1, ALGERIA)
        self.assertEqual(18 * 60 + 24, found["maghrib"])

    def test_has_every_wilaya_once(self):
        cities = json.loads((SHARED / "spec" / "cities.json").read_text())
        self.assertEqual([f"{number:02}" for number in range(1, 59)], [city["code"] for city in cities])
        for city in cities:
            self.assertTrue(18 < city["latitude"] < 38 and -9 < city["longitude"] < 12, city["en"])

    def test_every_city_of_the_world_can_be_used(self):
        rows = [line.split("\t") for line in (SHARED / "spec" / "world.tsv").read_text(encoding="utf-8").splitlines()]
        self.assertEqual(len(rows), len({row[0] for row in rows}))
        self.assertTrue(all(len(row[0]) > 2 for row in rows), "two digits are a wilaya")
        known, countries = zoneinfo.available_timezones(), {row[4] for row in rows}
        for code, english, _, _, country, zone, latitude, longitude, declination in rows:
            self.assertTrue(english and len(country) == 2 and zone in known, code)
            self.assertTrue(abs(float(latitude)) < 80 and abs(float(longitude)) <= 180, code)
            self.assertLess(abs(float(declination)), 90, code)
        self.assertLessEqual(set(SPEC["countries"]) - {"DZ"}, countries)
        self.assertNotIn("DZ", countries)
        where = {row[0]: row[4] for row in rows}
        self.assertEqual(("PS", "EH"), (where["281184"], where["2462881"]), "Al-Quds and Laayoune")
        self.assertLessEqual({*SPEC["countries"].values(), SPEC["otherCountries"]}, set(SPEC["methods"]))
