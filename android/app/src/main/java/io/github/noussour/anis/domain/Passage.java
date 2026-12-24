package io.github.noussour.anis.domain;

import java.util.List;

/**
 * The letters of some verses, one after the other, as {@link Letters} writes them. A place in it is
 * a number of letters, and verses are counted from 0.
 */
public final class Passage {
    final String letters;
    private final int[] ends;

    public Passage(List<String> verses) {
        letters = String.join("", verses);
        ends = new int[verses.size()];
        int end = 0;
        for (int i = 0; i < ends.length; i++) {
            end += verses.get(i).length();
            ends[i] = end;
        }
    }

    public int length() {
        return letters.length();
    }

    public int verses() {
        return ends.length;
    }

    public int startOf(int verse) {
        return verse == 0 ? 0 : ends[verse - 1];
    }

    public int endOf(int verse) {
        return ends[verse];
    }

    /** The verse of this letter, or the number of verses after the last letter. */
    public int verseAt(int place) {
        int verse = 0;
        while (verse < ends.length && ends[verse] <= place) {
            verse++;
        }
        return verse;
    }
}
