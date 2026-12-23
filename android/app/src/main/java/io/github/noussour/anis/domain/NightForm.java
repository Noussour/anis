package io.github.noussour.anis.domain;

import java.util.List;

/** Where a night starts, and how far it may go. */
public record NightForm(int start, int limit) {
    private static final int MAX_MINUTES = 600;

    /**
     * A night starts where the one before it stopped. It may reach the end of the next logged
     * night, which then starts later, or the target when there is none.
     */
    public static NightForm of(Khatma khatma, List<NightLog> logs, int night) {
        int start = khatma.start();
        int limit = khatma.target();
        int nextNight = Integer.MAX_VALUE;
        for (NightLog log : logs) {
            if (log.night() < night) {
                start = Math.max(start, log.end());
            } else if (log.night() > night && log.night() < nextNight) {
                nextNight = log.night();
                limit = log.end();
            }
        }
        return new NightForm(start, limit);
    }

    /** {@code end} is -1 when the chosen verse does not exist. */
    public Problem checkEnd(int end) {
        if (end < 0) {
            return Problem.BAD_VERSE;
        }
        if (end < start) {
            return Problem.BEFORE_NIGHT_START;
        }
        return end > limit ? Problem.AFTER_LIMIT : null;
    }

    public static Problem checkMinutes(String text) {
        if (text.trim().isEmpty()) {
            return null;
        }
        int minutes = KhatmaForm.number(text);
        return minutes < 0 || minutes > MAX_MINUTES ? Problem.BAD_MINUTES : null;
    }
}
