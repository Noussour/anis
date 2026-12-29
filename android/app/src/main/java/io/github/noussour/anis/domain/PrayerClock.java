package io.github.noussour.anis.domain;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.function.Predicate;

/** Answers "what comes next" for one city, at the hour of that city whatever the phone says. */
public final class PrayerClock {
    /** How long the time since the start of a prayer is shown, before the next one. */
    public static final Duration JUST_STARTED = Duration.ofMinutes(30);

    /** The start of one line of the day. */
    public record Start(Prayer prayer, LocalDate day, LocalTime time, Instant instant) {
        public Call call() {
            return Call.of(prayer, day);
        }
    }

    /**
     * What the timer shows. {@code left} is until the start of the next prayer, and negative while
     * a prayer has just started.
     */
    public record Countdown(Start start, Duration left) {
        public boolean isAhead() {
            return !left.isNegative() && !left.isZero();
        }
    }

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

    /** The first start after {@code now} that is wanted, or null when none is in eight days. */
    public Start after(Instant now, Predicate<Start> wanted) {
        LocalDate today = today(now);
        for (int day = 0; day <= 8; day++) { // One Friday at least.
            LocalDate date = today.plusDays(day);
            PrayerTimes times = times(date);
            for (Prayer prayer : Prayer.values()) {
                Start start = start(prayer, date, times);
                if (start.instant().isAfter(now) && wanted.test(start)) {
                    return start;
                }
            }
        }
        return null;
    }

    /** The line of the day that started less than {@link #JUST_STARTED} ago, or null. */
    public Start justStarted(Instant now) {
        LocalDate today = today(now);
        PrayerTimes times = times(today);
        Start last = null;
        for (Prayer prayer : Prayer.values()) {
            Start start = start(prayer, today, times);
            if (!start.instant().isAfter(now) && start.instant().plus(JUST_STARTED).isAfter(now)) {
                last = start;
            }
        }
        return last;
    }

    /** The prayer that has just started, or else the next one. Sunrise is not a prayer. */
    public Countdown countdown(Instant now) {
        Start start = justStarted(now);
        if (start == null || start.prayer() == Prayer.SUNRISE) {
            start = after(now, one -> one.prayer() != Prayer.SUNRISE);
        }
        return new Countdown(start, Duration.between(now, start.instant()));
    }

    private Start start(Prayer prayer, LocalDate date, PrayerTimes times) {
        return new Start(prayer, date, times.of(prayer), instant(date, times.of(prayer)));
    }

    /** When the words of the countdown change: another prayer, its start, or another day. */
    public Instant nextChange(Instant now) {
        Countdown shown = countdown(now);
        Instant start = shown.start().instant();
        Instant change = shown.isAhead() ? start : start.plus(JUST_STARTED);
        Instant midnight = instant(today(now).plusDays(1), LocalTime.MIDNIGHT);
        return midnight.isBefore(change) ? midnight : change;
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
