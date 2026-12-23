package io.github.noussour.anis.domain;

/**
 * Where a recitation may stop, and how many letters come before each stop. A position is a verse
 * boundary: 0 is before the first verse, {@link #last()} is after the last one.
 */
public final class Mushaf {
    static final int VERSE = 0;
    static final int DIVISION = 1;
    static final int SURAH = 2;

    private final int[] lettersUntil;
    private final int[] rank;

    public Mushaf(int[] lettersUntil, int[] surahEnds, int[] divisionEnds) {
        this.lettersUntil = lettersUntil.clone();
        this.rank = new int[lettersUntil.length];
        for (int position : divisionEnds) {
            rank[position] = DIVISION;
        }
        for (int position : surahEnds) {
            rank[position] = SURAH;
        }
    }

    public int last() {
        return lettersUntil.length - 1;
    }

    /** Letters between two positions. Long, because the planner multiplies it. */
    long letters(int from, int to) {
        return (long) lettersUntil[to] - lettersUntil[from];
    }

    int rank(int position) {
        return rank[position];
    }
}
