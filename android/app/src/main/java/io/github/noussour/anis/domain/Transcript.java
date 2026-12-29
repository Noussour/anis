package io.github.noussour.anis.domain;

import java.util.ArrayList;
import java.util.List;

/**
 * Follows each letter from one window of sound to the next, and says which ones were really said.
 * The model writes a verse that it knows before its end is said, with the last letters pressed
 * together at the end of the sound. When more is heard, those letters move, and the ones that were
 * said stay. The same rules as in shared/reference/follower.py. Times are in hundredths of a
 * second.
 */
public final class Transcript {
    /** How long a letter must hold still to count. */
    private static final int SETTLED = 40;

    /** How much it may move meanwhile. */
    private static final int STILL = 10;

    /** How much a letter can move between two windows and be the same one. */
    private static final int SAME = 45;

    private static final int CUT = 4;

    /**
     * The letters of one window.
     *
     * @param said the letters that count from now on
     * @param guess the ones after them, that perhaps nobody said yet
     */
    public record Heard(String said, String guess) {
        /** Silence. */
        public static final Heard NOTHING = new Heard("", "");

        boolean isNothing() {
            return said.isEmpty() && guess.isEmpty();
        }
    }

    private static final class Letter {
        final char letter;
        final int time;

        /** Where it began to hold still, and since when. */
        int place;

        int since;
        boolean counts;

        Letter(char letter, int time, int now) {
            this.letter = letter;
            this.time = time;
            place = time;
            since = now;
        }
    }

    private List<Letter> written = new ArrayList<>();

    /** The time of the last letter that counts. */
    private int end = -CUT - 1;

    /**
     * @param parts what the model wrote for a window
     * @param times when each part was said, in seconds from the start of the window
     * @param start when the window starts, in seconds
     */
    public Heard add(String[] parts, float[] times, double start, double now) {
        int answer = hundredths(now);
        List<Letter> letters = new ArrayList<>();
        for (int i = 0; i < parts.length; i++) {
            for (char letter : Letters.of(parts[i]).toCharArray()) {
                letters.add(new Letter(letter, hundredths(start) + hundredths(times[i]), answer));
            }
        }
        int last = join(written, letters);
        written = letters;
        if (last >= 0) {
            end = Math.max(end, letters.get(last).time);
        }
        StringBuilder said = new StringBuilder();
        StringBuilder guess = new StringBuilder();
        for (Letter letter : letters.subList(last + 1, letters.size())) {
            if (last < 0 && letter.time <= end + CUT) {
                continue;
            }
            guess.append(letter.letter);
            if (answer - letter.since >= SETTLED) {
                letter.counts = true;
                end = letter.time;
                // The ones before it were said too.
                said.append(guess);
                guess.setLength(0);
            }
        }
        return new Heard(said.toString(), guess.toString());
    }

    private static int hundredths(double seconds) {
        return (int) Math.round(100 * seconds);
    }

    /**
     * Finds the letters that are the same in two windows: in the same order, and as near as
     * possible. Returns the last new one that counts already, or -1.
     */
    private static int join(List<Letter> old, List<Letter> letters) {
        int[][] best = new int[old.size() + 1][letters.size() + 1];
        for (int i = old.size() - 1; i >= 0; i--) {
            for (int j = letters.size() - 1; j >= 0; j--) {
                int apart = Math.abs(old.get(i).time - letters.get(j).time);
                boolean same = old.get(i).letter == letters.get(j).letter && apart <= SAME;
                int both = same ? best[i + 1][j + 1] + 100 - apart : 0;
                best[i][j] = Math.max(both, Math.max(best[i + 1][j], best[i][j + 1]));
            }
        }
        int last = -1;
        int i = 0;
        int j = 0;
        while (i < old.size() && j < letters.size()) {
            if (best[i][j] == best[i + 1][j]) {
                i++;
            } else if (best[i][j] == best[i][j + 1]) {
                j++;
            } else {
                Letter before = old.get(i++);
                Letter letter = letters.get(j);
                if (Math.abs(letter.time - before.place) <= STILL) {
                    letter.place = before.place;
                    letter.since = before.since;
                }
                letter.counts = before.counts;
                last = letter.counts ? j : last;
                j++;
            }
        }
        return last;
    }
}
