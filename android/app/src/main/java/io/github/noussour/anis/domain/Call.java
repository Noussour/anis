package io.github.noussour.anis.domain;

import java.time.DayOfWeek;
import java.time.LocalDate;

/** What can be announced, in the order of the day. Each one has its own {@link CallMode}. */
public enum Call {
    FAJR,
    SUNRISE,
    DHUHR,
    /** Takes the place of Dhuhr on Friday. */
    JUMUAH,
    ASR,
    MAGHRIB,
    ISHA;

    public static Call of(Prayer prayer, LocalDate day) {
        return switch (prayer) {
            case FAJR -> FAJR;
            case SUNRISE -> SUNRISE;
            case DHUHR -> day.getDayOfWeek() == DayOfWeek.FRIDAY ? JUMUAH : DHUHR;
            case ASR -> ASR;
            case MAGHRIB -> MAGHRIB;
            case ISHA -> ISHA;
        };
    }
}
