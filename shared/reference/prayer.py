"""Reference prayer times. Parameters come from shared/spec/prayer.json, sources from docs/religious-content.md.

Low precision solar coordinates of the Astronomical Almanac, as published by https://praytimes.org/calculation.
Results are minutes after the midnight that starts the day, at the hour of the city. Isha can be after the next one.
"""
import math

NAMES = ("fajr", "sunrise", "dhuhr", "asr", "maghrib", "isha")
HORIZON = 0.833  # Refraction and half of the sun's disc, in degrees.
FARTHEST = 65  # The sun rises and sets every day of the year up to this latitude.


def _sin(x): return math.sin(math.radians(x))
def _cos(x): return math.cos(math.radians(x))
def _tan(x): return math.tan(math.radians(x))


def _sun(day):
    """Declination in degrees and equation of time in hours, `day` days after 2000-01-01 12:00 UTC."""
    anomaly = (357.529 + 0.98560028 * day) % 360
    mean = (280.459 + 0.98564736 * day) % 360
    longitude = (mean + 1.915 * _sin(anomaly) + 0.020 * _sin(2 * anomaly)) % 360
    tilt = 23.439 - 0.00000036 * day
    declination = math.degrees(math.asin(_sin(tilt) * _sin(longitude)))
    ascension = math.degrees(math.atan2(_cos(tilt) * _sin(longitude), _cos(longitude))) / 15 % 24
    return declination, (mean / 15 - ascension + 12) % 24 - 12


def _hours_from_noon(altitude, latitude, declination):
    """NaN when the sun never has this altitude on that day."""
    cosine = (_sin(altitude) - _sin(latitude) * _sin(declination)) / (_cos(latitude) * _cos(declination))
    return math.degrees(math.acos(cosine)) / 15 if abs(cosine) <= 1 else math.nan


def times(date, latitude, longitude, utc_offset_hours, method, is_ramadan=False):
    midnight = date.toordinal() - 730120 - 0.5  # Ordinal 730120 is 2000-01-01.

    def at(guess, side, altitude):
        # The sun moves during the day, so its place is computed at the time found, twice.
        hour = guess
        for _ in range(3):
            declination, equation = _sun(midnight + (hour - utc_offset_hours) / 24)
            noon = 12 + utc_offset_hours - longitude / 15 - equation
            angle = altitude(declination) if callable(altitude) else altitude
            hour = noon + side * (_hours_from_noon(angle, latitude, declination) if side else 0)
        return hour

    def afternoon(declination):
        return math.degrees(math.atan(1 / (method["asrShadow"] + _tan(abs(latitude - declination)))))

    sunrise, sunset = at(6, -1, -HORIZON), at(18, 1, -HORIZON)
    if math.isnan(sunrise + sunset):
        # The sun does not rise or set on this day, so the day of the nearest place where it does is used.
        return times(date, math.copysign(FARTHEST, latitude), longitude, utc_offset_hours, method, is_ramadan)
    night = 24 - (sunset - sunrise)

    def twilight(guess, side, angle, edge):
        # Far from the equator the sky may stay bright all night. Then the twilight is a part of the night.
        hour, longest = at(guess, side, -angle), angle / 60 * night
        return hour if abs(hour - edge) <= longest else edge + side * longest  # A comparison with NaN is false.

    dusk = at(18, 1, -method["maghribAngle"]) if "maghribAngle" in method else sunset
    maghrib = (sunset if math.isnan(dusk) else dusk) + method["maghribOffsetMinutes"] / 60
    if "ishaMinutes" in method:
        isha = maghrib + method["ishaMinutesInRamadan" if is_ramadan else "ishaMinutes"] / 60
    else:
        isha = twilight(19, 1, method["ishaAngle"], sunset)
    hours = (twilight(5, -1, method["fajrAngle"], sunrise), sunrise, at(12, 0, 0), at(15, 1, afternoon), maghrib, isha)
    minutes = [math.floor(hour * 60 + 0.5) for hour in hours]
    minutes[4] = math.ceil(hours[4] * 60)  # Never early: people break their fast at Maghrib.
    return dict(zip(NAMES, minutes))
