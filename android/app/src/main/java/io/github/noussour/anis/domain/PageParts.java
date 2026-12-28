package io.github.noussour.anis.domain;

import java.util.ArrayList;
import java.util.List;

/**
 * Cuts a page that is longer than the screen. No part is much shorter than the others, so that a
 * single line is never left alone.
 */
public final class PageParts {
    /** Lines from {@code start} until before {@code end}. */
    public record Part(int start, int end) {}

    private PageParts() {}

    /**
     * {@code staysWithNext} says, for each line, that it cannot be the last one of a part: the name
     * of a surah, or the line before the end of a rak'a.
     */
    public static List<Part> split(List<Boolean> staysWithNext, int capacity) {
        int most = Math.max(capacity, 1);
        int lines = staysWithNext.size();
        List<Part> parts = new ArrayList<>();
        for (int start = 0; start < lines; ) {
            int left = lines - start;
            int partsLeft = (left + most - 1) / most;
            int full = start + (left + partsLeft - 1) / partsLeft;
            int end = full;
            while (end > start && end < lines && staysWithNext.get(end - 1)) {
                end--;
            }
            if (end == start) {
                end = full; // Nothing can stay together on such a small screen.
            }
            parts.add(new Part(start, end));
            start = end;
        }
        return parts;
    }
}
