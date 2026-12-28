package io.github.noussour.anis.domain;

/**
 * How well a person knows one surah.
 *
 * @param step times in a row by heart, up to 6
 * @param last seconds since 1970, or 0 when it was never recited here
 */
public record Recall(int step, long last) {
    /** From this step, the surah counts as known. */
    public static final int KNOWN = 3;

    public boolean isKnown() {
        return step >= KNOWN;
    }

    /** After one more recitation. */
    public Recall rated(boolean byHeart, long now) {
        int next = byHeart ? Math.min(step + 1, Recalls.LAST_STEP) : Math.min(step, KNOWN) - 1;
        return new Recall(Math.max(next, 0), now);
    }
}
