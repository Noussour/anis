package io.github.noussour.anis.data;

import io.github.noussour.anis.domain.Night;

/** One surah with its Warsh numbering. */
public record Surah(
        int number, String nameArabic, String nameLatin, int verses, int firstVerse, int page) {
    /** Boundary before the first verse. */
    public int start() {
        return firstVerse - 1;
    }

    /** Boundary after the last verse. */
    public int end() {
        return firstVerse + verses - 1;
    }

    /** Its verses, from one boundary to the other. */
    public Night.Part part() {
        return new Night.Part(start(), end());
    }

    /** Boundary after verse {@code number}, or -1 when the surah has no such verse. */
    public int endOf(int number) {
        return number < 1 || number > verses ? -1 : start() + number;
    }
}
