package io.github.noussour.anis.domain;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

/** Answers "what comes next" for one city, at the hour of that city whatever the phone says. */
public final class PrayerClock {
    /** The next prayer and how long until it starts. */
    public record Next(Prayer prayer, LocalTime time, Duration left) {}

    private final City city;
    private final PrayerTimes.Method method;

    public PrayerClock(City city, PrayerTimes.Method method) {
        this.city = city;
        this.method = method;
    }

    public LocalDate today(Instant now) {
        return LocalDateTime.ofInstant(now, method.zone()).toLocalDate();
    }

    public LocalTime hour(Instant now) {
        return LocalDateTime.ofInstant(now, method.zone()).toLocalTime();
    }

    public PrayerTimes times(LocalDate date) {
        return PrayerTimes.of(date, city.latitude(), city.longitude(), method);
    }

    public Next next(Instant now) {
        LocalDate today = today(now);
        for (LocalDate date = today; ; date = date.plusDays(1)) {
            PrayerTimes times = times(date);
            for (Prayer prayer : Prayer.values()) {
                Instant start = instant(date, times.of(prayer));
                if (prayer != Prayer.SUNRISE && start.isAfter(now)) {
                    return new Next(prayer, times.of(prayer), Duration.between(now, start));
                }
            }
        }
    }

    /**
     * The prayer whose time it is. Null between sunrise and Dhuhr, when only voluntary prayers are
     * left. The night until Fajr belongs to Isha.
     */
    public Prayer current(Instant now) {
        LocalDate today = today(now);
        PrayerTimes times = times(today);
        Prayer begun = Prayer.ISHA;
        for (Prayer prayer : Prayer.values()) {
            if (!instant(today, times.of(prayer)).isAfter(now)) {
                begun = prayer;
            }
        }
        return begun == Prayer.SUNRISE ? null : begun;
    }

    /** The next moment that is {@code lead} minutes before an Isha. */
    public Instant nextReminder(Instant now, int lead) {
        LocalDate date = today(now);
        while (true) {
            Instant reminder = instant(date, times(date).isha()).minus(Duration.ofMinutes(lead));
            if (reminder.isAfter(now)) {
                return reminder;
            }
            date = date.plusDays(1);
        }
    }

    private Instant instant(LocalDate date, LocalTime time) {
        return date.atTime(time).toInstant(method.zone());
    }
}
