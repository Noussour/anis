package io.github.noussour.anis.domain;

import androidx.annotation.Nullable;

/**
 * What the band is behind: the letters or characters from {@code from} until before {@code until}.
 */
public record Band(int from, int until) {
    /**
     * The characters of this text with the band: whole words, from the first to the last one with a
     * letter of it, or null. The number of a verse goes with the word before it, and any other sign
     * with the word after it. The same rule as in shared/reference/follower.py.
     *
     * @param start letters before the text
     */
    @Nullable
    public Band in(CharSequence text, int start) {
        Band found = null;
        int before = start;
        int place = 0;
        while (place < text.length()) {
            int end = place;
            while (end < text.length() && text.charAt(end) != ' ') {
                end++;
            }
            int count = Letters.of(text.subSequence(place, end)).length();
            int first = before;
            int last = before + Math.max(count, 1);
            if (count == 0 && end > place && Character.isDigit(text.charAt(place))) {
                first = before - 1;
                last = before;
            }
            if (end > place && first < until && last > from) {
                found = new Band(found == null ? place : found.from, end);
            }
            before += count;
            place = end + 1;
        }
        return found;
    }

    /** The same letters, counted from this one. */
    public Band after(int start) {
        return new Band(from - start, until - start);
    }
}
