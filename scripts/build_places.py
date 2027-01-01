"""Writes shared/spec/world.tsv: the cities of every country but Algeria, whose list is shared/spec/cities.json.

Run by hand, about once a year, because GeoNames changes every day and the result is committed:

    python3 -m venv /tmp/places && /tmp/places/bin/pip install pygeomag==1.1.0
    /tmp/places/bin/python scripts/build_places.py <folder for the downloads, 210 MB>

Cities, names and time zones: https://www.geonames.org, CC BY 4.0. Compass: World Magnetic Model 2025, public domain.
"""
import collections
import re
import sys
import urllib.request
import zipfile
from pathlib import Path

from pygeomag import GeoMag

SITE = "https://download.geonames.org/export/dump/"
OUTPUT = Path(__file__).resolve().parent.parent / "shared" / "spec" / "world.tsv"
PEOPLE = 100_000  # Every city this large,
LARGEST = 20  # the largest ones of each country, even small, and its capital.
DATE = 2027.1
# A phone of 2017 does not know the newest names. These older ones have the same hours, in its list and in today's.
OLDER_ZONES = {"Europe/Kyiv": "Europe/Kiev", "America/Nuuk": "America/Godthab", "Asia/Qostanay": "Asia/Almaty",
               "America/Ciudad_Juarez": "America/Denver", "America/Coyhaique": "America/Punta_Arenas"}
# A decision of the owner of the app, 2 January 2027: Al-Quds is in Palestine. Its clock stays the one of GeoNames.
COUNTRIES = {"281184": "PS"}
# Parts of a city, and places that are gone.
NOT_CITIES = {"PPLX", "PPLH", "PPLQ", "PPLW", "PPLCH"}


def download(folder, name):
    path = folder / name
    if not path.exists():
        request = urllib.request.Request(SITE + name, headers={"User-Agent": "AnisBuild/1.0"})
        with urllib.request.urlopen(request) as source, open(path, "wb") as target:
            while block := source.read(1 << 20):
                target.write(block)
    return path


def rows(path):
    if path.suffix == ".zip":
        with zipfile.ZipFile(path) as archive, archive.open(path.stem + ".txt") as file:
            for line in file:
                yield line.decode().rstrip("\n").split("\t")
    else:
        for line in path.read_text(encoding="utf-8").splitlines():
            yield line.split("\t")


def chosen(cities):
    countries = collections.defaultdict(list)
    for city in cities:
        # A number is a district: "Paris 15 Vaugirard".
        if city[7] not in NOT_CITIES and city[8] != "DZ" and not re.search("[0-9]", city[1]):
            countries[city[8]].append(city)
    result = []
    for group in countries.values():
        group.sort(key=lambda city: (-int(city[14]), city[0]))
        result += [city for place, city in enumerate(group)
                   if place < LARGEST or int(city[14]) >= PEOPLE or city[7] == "PPLC"]
    return sorted(result, key=lambda city: (-int(city[14]), city[0]))


def best(names, pattern):
    """The preferred name, else the first one. Never a nickname or a name of the past."""
    usable = [name for name in names if "1" not in name[6:8] and re.fullmatch(pattern, name[3])]
    return next((name[3] for name in usable if name[4] == "1"), usable[0][3] if usable else "")


def main(folder):
    folder.mkdir(parents=True, exist_ok=True)
    cities = chosen(rows(download(folder, "cities15000.zip")))
    regions = {row[0]: row[1] for row in rows(download(folder, "admin1CodesASCII.txt"))}
    names = collections.defaultdict(lambda: collections.defaultdict(list))
    wanted = {city[0] for city in cities}
    for name in rows(download(folder, "alternateNamesV2.zip")):
        if name[2] in ("ar", "en", "fr") and name[1] in wanted:
            names[name[1]][name[2]].append(name + [""] * 4)
    field = GeoMag(coefficients_file="wmm/WMM_2025.COF")
    table = []
    for city in cities:
        known, (latitude, longitude) = names[city[0]], (float(city[4]), float(city[5]))
        english = next((name[3] for name in known["en"] if name[4] == "1"), city[1])
        table.append([city[0], english, best(known["ar"], "[\u0620-\u06ff \u200c-]+"), best(known["fr"], "[^\u0250-\u1dff]+"),
                      COUNTRIES.get(city[0], city[8]), OLDER_ZONES.get(city[17], city[17]), f"{latitude:.3f}", f"{longitude:.3f}",
                      f"{field.calculate(glat=latitude, glon=longitude, alt=0, time=DATE).d:.1f}", city[10]])
    # Two cities of one country with the same name also get the name of their region.
    for column in (1, 2, 3):
        same = collections.Counter((row[4], row[column]) for row in table)
        twice = [row for row in table if row[column] and same[row[4], row[column]] > 1]
        for row in twice:
            region = regions.get(f"{row[4]}.{row[9]}", "")
            row[column] += f" ({region})" if region and column != 2 else ""
            if column == 2:
                row[column] = ""  # No Arabic name for the region, so the Latin one of the city is shown.
    for row in table:
        row[3] = "" if row[3] == row[1] else row[3]
    OUTPUT.write_text("".join("\t".join(row[:9]) + "\n" for row in table), encoding="utf-8")
    print(f"places: {len(table)} cities, {sum(bool(row[2]) for row in table)} with an Arabic name")


if __name__ == "__main__":
    main(Path(sys.argv[1]))
