# Shared specification data

| File | Content | Made by |
|---|---|---|
| `warsh-index.json` | Letter counts and stop positions for each Warsh verse. Numbers only, no Quran text. | `scripts/build_quran.py` |
| `prayer.json` | Prayer time methods, the country of each, and their verification status. | Hand, with sources in `docs/religious-content.md` |
| `cities.json` | The 58 wilaya capitals of Algeria with coordinates. | Hand, from [Wikidata](https://www.wikidata.org) (CC0) on 2026-12-23 |
| `world.tsv` | The other countries: every city above 100,000 people, the 20 largest of each country and the capitals. Number, English, Arabic and French name, country, time zone, latitude, longitude, magnetic declination. | `scripts/build_places.py`, from [GeoNames](https://www.geonames.org) (CC BY 4.0) on 2027-01-01 |
| `wording.json` | Which Android string matches which iPhone string, and a reason for each difference. `scripts/check_wording.py` compares them. | Hand |
