package io.github.noussour.anis.domain;

import java.time.LocalDate;

/**
 * The moon of one evening, to draw it. Same formula as shared/reference/moon.py, from Jean Meeus,
 * Astronomical Algorithms. shared/fixtures/moon.json proves it.
 *
 * @param phase degrees from 0 to 360: 0 is new, 90 first quarter, 180 full, 270 last quarter
 */
public record Moon(double phase) {
    /** From 1970-01-01 to 2000-01-01 12:00, at 19:00 UTC, about Isha in Algeria. */
    private static final double OFFSET = 19.0 / 24 - 10_957.5;

    public static Moon ofEvening(LocalDate day) {
        double centuries = (day.toEpochDay() + OFFSET) / 36_525;
        double elongation = 297.8501921 + 445_267.1114034 * centuries;
        double sun = 357.5291092 + 35_999.0502909 * centuries;
        double moon = 134.9633964 + 477_198.8675055 * centuries;
        double phase =
                elongation
                        + 6.289 * sine(moon)
                        - 2.100 * sine(sun)
                        + 1.274 * sine(2 * elongation - moon)
                        + 0.658 * sine(2 * elongation)
                        + 0.214 * sine(2 * moon)
                        + 0.110 * sine(elongation);
        return new Moon((phase % 360 + 360) % 360);
    }

    /** Before the full moon. */
    public boolean isGrowing() {
        return phase < 180;
    }

    /** Part of the disc that is lit, from 0 to 1. */
    public double lit() {
        return (1 - Math.cos(Math.toRadians(phase))) / 2;
    }

    private static double sine(double degrees) {
        return Math.sin(Math.toRadians(degrees));
    }
}
