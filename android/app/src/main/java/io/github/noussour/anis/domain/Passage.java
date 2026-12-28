package io.github.noussour.anis.domain;

import java.util.BitSet;
import java.util.List;
import java.util.Set;

/**
 * The letters of some verses, one after the other, as {@link Letters#words} writes them. A place in
 * it is a number of letters, without the spaces, and verses are counted from 0.
 */
public final class Passage {
    final String letters;
    private final int[] ends;

    /** Whether a word starts at each place. A person may start again there. */
    private final BitSet words = new BitSet();

    private final Set<Integer> common;
    private final boolean searched;

    /** Al-Fatiha, when it is said before each part but is not in the passage, or nothing. */
    final String opening;

    /** The first verse of each part. */
    private final List<Integer> parts;

    /** A known part, where the person is always near the last place. */
    public Passage(List<String> verses) {
        this(verses, Set.of(), false, "", List.of(0));
    }

    /** A part that is searched everywhere, where nothing is said before the verses. */
    public Passage(List<String> verses, Set<Integer> common) {
        this(verses, common, true, "", List.of(0));
    }

    /**
     * @param common verses whose words a person also says outside them, like the words before a
     *     recitation: hearing them does not say where the person is
     * @param searched whether a person who is not near the last place is looked for everywhere
     * @param opening what is said before each part and is not in the verses. The text never moves
     *     to it
     * @param parts the first verse of each part
     */
    public Passage(
            List<String> verses,
            Set<Integer> common,
            boolean searched,
            String opening,
            List<Integer> parts) {
        this.searched = searched;
        this.opening = opening.replace(" ", "");
        this.parts = parts;
        this.common = common;
        StringBuilder joined = new StringBuilder();
        ends = new int[verses.size()];
        for (int i = 0; i < ends.length; i++) {
            for (String word : verses.get(i).split(" ")) {
                words.set(joined.length());
                joined.append(word);
            }
            ends[i] = joined.length();
        }
        letters = joined.toString();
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

    /** Whether a word starts at each place, from {@code from} to {@code until}. */
    boolean[] starts(int from, int until) {
        boolean[] starts = new boolean[until - from + 1];
        for (int i = 0; i < starts.length; i++) {
            starts[i] = words.get(from + i);
        }
        return starts;
    }

    int partAt(int place) {
        int part = 0;
        while (part + 1 < parts.size() && startOfPart(part + 1) <= place) {
            part++;
        }
        return part;
    }

    int startOfPart(int part) {
        return startOf(parts.get(part));
    }

    boolean isLast(int part) {
        return part + 1 == parts.size();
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
