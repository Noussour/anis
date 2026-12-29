package io.github.noussour.anis.domain;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.function.Predicate;
import java.util.function.ToIntFunction;

/** Answers "what comes next" for one city, at the hour of that city whatever the phone says. */
public final class PrayerClock {
    /** An announcement is of no use later than this after the start. */
    public static final Duration JUST_STARTED = Duration.ofMinutes(30);

    /** The start of one line of the day. */
    public record Start(Prayer prayer, LocalDate day, LocalTime time, Instant instant) {
        public Call call() {
            return Call.of(prayer, day);
        }
    }

    /**
     * What the timer shows. {@code left} is until the start of the prayer, and negative since it
     * started.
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

    /** The first prayer after {@code now}. Sunrise is not a prayer. */
    public Start next(Instant now) {
        return after(now, start -> start.prayer() != Prayer.SUNRISE);
    }

    /** The prayer that started last, maybe yesterday. */
    private Start last(Instant now) {
        for (LocalDate date = today(now); ; date = date.minusDays(1)) {
            PrayerTimes times = times(date);
            for (int i = Prayer.values().length - 1; i >= 0; i--) {
                Prayer prayer = Prayer.values()[i];
                Start start = start(prayer, date, times);
                if (prayer != Prayer.SUNRISE && !start.instant().isAfter(now)) {
                    return start;
                }
            }
        }
    }

    /**
     * The last prayer until the middle of the time between two prayers, then the next one, so that
     * the timer always names the nearest.
     */
    public Countdown countdown(Instant now) {
        Start last = last(now);
        Start next = next(now);
        Start nearest = now.isBefore(middle(last, next)) ? last : next;
        return new Countdown(nearest, Duration.between(now, nearest.instant()));
    }

    private static Instant middle(Start last, Start next) {
        return last.instant().plus(Duration.between(last.instant(), next.instant()).dividedBy(2));
    }

    private Start start(Prayer prayer, LocalDate date, PrayerTimes times) {
        return new Start(prayer, date, times.of(prayer), instant(date, times.of(prayer)));
    }

    /** When the words of the countdown change: another prayer, its start, or another day. */
    public Instant nextChange(Instant now) {
        Countdown shown = countdown(now);
        Instant start = shown.start().instant();
        Instant change = shown.isAhead() ? start : middle(shown.start(), next(now));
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

    /**
     * When the next reminder comes, or null without any. {@code lead} gives the minutes before each
     * prayer, 0 for none.
     */
    public Instant nextReminder(Instant now, ToIntFunction<Call> lead) {
        LocalDate today = today(now);
        for (int day = 0; day <= 8; day++) { // One Friday at least.
            LocalDate date = today.plusDays(day);
            PrayerTimes times = times(date);
            Instant first = null;
            for (Prayer prayer : Prayer.values()) {
                Start start = start(prayer, date, times);
                int minutes = lead.applyAsInt(start.call());
                Instant reminder = start.instant().minus(Duration.ofMinutes(minutes));
                if (minutes > 0
                        && reminder.isAfter(now)
                        && (first == null || reminder.isBefore(first))) {
                    first = reminder;
                }
            }
            if (first != null) {
                return first;
            }
        }
        return null;
    }

    /** The prayer to remind of now, or null when it has started or is still too far. */
    public Start toRemind(Instant now, ToIntFunction<Call> lead) {
        Start next = after(now, start -> lead.applyAsInt(start.call()) > 0);
        if (next == null) {
            return null;
        }
        Duration minutes = Duration.ofMinutes(lead.applyAsInt(next.call()));
        return next.instant().minus(minutes).isAfter(now) ? null : next;
    }

    private Instant instant(LocalDate date, LocalTime time) {
        return date.atTime(time).toInstant(method.zone());
    }
}
