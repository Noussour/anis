package io.github.noussour.anis.domain;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.chrono.HijrahDate;
import java.time.temporal.ChronoField;

/**
 * What a khatma is made for. In the names of the code a "night" is one part of the plan, also for a
 * day of {@link #DAILY}. The rules are in docs/planner.md. The order is the one of the form.
 */
public enum KhatmaKind {
    /** Read on ordinary days, for as long as the person wants. It has no rak'at. */
    DAILY(366, 999, 30, 1, 0),
    /** Recited in prayer. People pray after midnight, so a night lasts until noon the next day. */
    TARAWIH(30, 30, 29, 8, 12);

    private static final int SHABAN = 8;
    private static final int RAMADAN = 9;

    private final int mostNights;
    private final int lastNight;
    private final int defaultNights;
    private final int defaultRakaat;
    private final int firstHour;

    KhatmaKind(int mostNights, int lastNight, int defaultNights, int defaultRakaat, int firstHour) {
        this.mostNights = mostNights;
        this.lastNight = lastNight;
        this.defaultNights = defaultNights;
        this.defaultRakaat = defaultRakaat;
        this.firstHour = firstHour;
    }

    /** The kind that a new khatma proposes: tarawih only when Ramadan is near, or here. */
    public static KhatmaKind usualOn(LocalDate date) {
        return month(date) == SHABAN || isRamadan(date) ? TARAWIH : DAILY;
    }

    static boolean isRamadan(LocalDate date) {
        return month(date) == RAMADAN;
    }

    private static int month(LocalDate date) {
        return HijrahDate.from(date).get(ChronoField.MONTH_OF_YEAR);
    }

    /** The longest plan a person may choose. */
    public int mostNights() {
        return mostNights;
    }

    /** The last night that can be recited. The ones after the plan are a reserve. */
    public int lastNight() {
        return lastNight;
    }

    public int defaultNights() {
        return defaultNights;
    }

    public int defaultRakaat() {
        return defaultRakaat;
    }

    /** The date that this moment belongs to. */
    public LocalDate dateOf(LocalDateTime now) {
        return now.minusHours(firstHour).toLocalDate();
    }
}
