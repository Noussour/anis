package io.github.noussour.anis.domain;

import java.util.List;
import java.util.Set;

/**
 * The letters of some verses, one after the other, as {@link Letters} writes them. A place in it is
 * a number of letters, and verses are counted from 0.
 */
public final class Passage {
    final String letters;
    private final int[] ends;
    private final Set<Integer> common;
    private final boolean searched;

    /** A known part, where the person is always near the last place. */
    public Passage(List<String> verses) {
        this(verses, Set.of(), false);
    }

    /**
     * @param common verses whose words a person also says outside them, like the words before a
     *     recitation: hearing them does not say where the person is
     * @param searched whether a person who is not near the last place is looked for everywhere
     */
    public Passage(List<String> verses, Set<Integer> common, boolean searched) {
        this.searched = searched;
        this.common = common;
        letters = String.join("", verses);
        ends = new int[verses.size()];
        int end = 0;
        for (int i = 0; i < ends.length; i++) {
            end += verses.get(i).length();
            ends[i] = end;
        }
    }

    public boolean isSearched() {
        return searched;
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

    /**
     * Whether what was heard is common: its end, or its middle, because the end can be a few
     * letters too far.
     */
    boolean isCommon(int end, int count) {
        return isCommon(end) || isCommon(end - count / 2);
    }

    private boolean isCommon(int place) {
        for (int verse : common) {
            if (startOf(verse) < place && place <= endOf(verse)) {
                return true;
            }
        }
        return false;
    }
}
