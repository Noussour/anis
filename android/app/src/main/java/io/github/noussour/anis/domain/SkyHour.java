package io.github.noussour.anis.domain;

/** How the sky of home looks in the time of a prayer. It never tells the exact time. */
public enum SkyHour {
    DAWN,
    DAY,
    DUSK,
    NIGHT;

    /** {@code prayer} is null between sunrise and Dhuhr, see {@link PrayerClock#current}. */
    public static SkyHour of(Prayer prayer) {
        if (prayer == null) {
            return DAY;
        }
        return switch (prayer) {
            case FAJR -> DAWN;
            case SUNRISE, DHUHR, ASR -> DAY;
            case MAGHRIB -> DUSK;
            case ISHA -> NIGHT;
        };
    }
}
