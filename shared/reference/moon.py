"""Reference moon phase, to draw the moon of each night.

Formula 48.4 of Jean Meeus, Astronomical Algorithms, 2nd edition, 1998. It is good to about one degree, far less than
an eye can see in a drawing.
"""
import math

EVENING = 19  # UTC, about Isha in Algeria.
DAY_2000 = 10957.5  # 2000-01-01 12:00 UTC, in days since 1970-01-01.


def phase(day, hour=EVENING):
    """Angle in degrees on the evening of `day`, counted from 1970-01-01. 0 is new, 90 first quarter, 180 full."""
    t = (day + hour / 24 - DAY_2000) / 36525
    elongation = 297.8501921 + 445267.1114034 * t
    sun = 357.5291092 + 35999.0502909 * t
    moon = 134.9633964 + 477198.8675055 * t

    def sin(angle):
        return math.sin(math.radians(angle))

    return (elongation + 6.289 * sin(moon) - 2.100 * sin(sun) + 1.274 * sin(2 * elongation - moon)
            + 0.658 * sin(2 * elongation) + 0.214 * sin(2 * moon) + 0.110 * sin(elongation)) % 360


def lit(angle):
    """Part of the disc that is lit, from 0 to 1."""
    return (1 - math.cos(math.radians(angle))) / 2
