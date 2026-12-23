package io.github.noussour.anis.domain;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Every night of a khatma for one person: recited, missed, next or later. The rules are in
 * docs/planner.md and shared/fixtures/schedule.json proves them.
 *
 * @param next the night to recite now, 0 when nothing is left to plan
 * @param loadChange how much heavier each remaining night is than first planned, in percent
 */
public record Schedule(int position, int next, int nightsLeft, int loadChange, List<Entry> nights) {
    public static final int LAST_NIGHT = 30;
    private static final int NOON = 12;

    public enum State {
        RECITED,
        MISSED,
        NEXT,
        LATER,
        FREE
    }

    /** One night. {@code verses} is null when the night is missed or free. */
    public record Entry(int night, State state, Night verses) {}

    public Schedule {
        nights = List.copyOf(nights);
    }

    /** A night belongs to its evening until noon the next day: people pray after midnight. */
    public static int nightNumber(LocalDate firstEvening, LocalDateTime now) {
        return (int) ChronoUnit.DAYS.between(firstEvening, evening(now)) + 1;
    }

    /** The date of the evening that this night belongs to. */
    public static LocalDate evening(LocalDateTime now) {
        return now.getHour() >= NOON ? now.toLocalDate() : now.toLocalDate().minusDays(1);
    }

    public static Schedule of(Planner planner, Khatma khatma, List<NightLog> logs, int today) {
        TreeMap<Integer, NightLog> recited = new TreeMap<>();
        int position = khatma.start();
        for (NightLog log : logs) {
            recited.put(log.night(), log);
            position = Math.max(position, log.end());
        }
        int lastRecited = recited.isEmpty() ? 0 : recited.lastKey();
        boolean finished = position >= khatma.target();
        int firstOpen = Math.max(lastRecited + 1, Math.min(today, LAST_NIGHT + 1));

        Map<Integer, Night> planned = new TreeMap<>();
        int next = 0;
        int left = 0;
        int loadChange = 0;
        if (!finished && firstOpen <= LAST_NIGHT) {
            // After the planned nights, a reserve night takes everything left.
            left = Math.max(khatma.nights() - firstOpen + 1, 1);
            next = firstOpen;
            int night = firstOpen;
            for (Night verses : planner.plan(position, khatma.target(), left, khatma.rakaat())) {
                planned.put(night++, verses);
            }
            if (firstOpen > 1) {
                loadChange =
                        planner.loadChangePercent(
                                khatma.start(), khatma.target(), khatma.nights(), position, left);
            }
        }

        int count = Math.max(Math.max(khatma.nights(), lastRecited), next);
        List<Entry> nights = new ArrayList<>(count);
        for (int night = 1; night <= count; night++) {
            NightLog log = recited.get(night);
            if (log != null) {
                Night verses = new Night(log.start(), log.end(), List.of());
                nights.add(new Entry(night, State.RECITED, verses));
            } else if (planned.containsKey(night)) {
                State state = night == next ? State.NEXT : State.LATER;
                nights.add(new Entry(night, state, planned.get(night)));
            } else {
                boolean free = finished && night > lastRecited;
                nights.add(new Entry(night, free ? State.FREE : State.MISSED, null));
            }
        }
        return new Schedule(position, next, left, loadChange, nights);
    }

    /** The night to recite now, or null. */
    public Entry nextEntry() {
        return next == 0 ? null : nights.get(next - 1);
    }
}
