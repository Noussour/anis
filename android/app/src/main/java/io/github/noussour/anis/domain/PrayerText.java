package io.github.noussour.anis.domain;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntUnaryOperator;

/**
 * The text of one prayer: the verses of each rak'a, then the mark where it stops, on the pages of
 * the mushaf.
 */
public final class PrayerText {
    /** {@code verse} is 0 on the mark that ends the rak'a. */
    public record Row(int rakaa, int verse) {
        public boolean isMark() {
            return verse == 0;
        }
    }

    /**
     * A page of the mushaf, or the part of it that belongs to one rak'a.
     *
     * @param number its number in the mushaf
     * @param start its first row
     * @param end the row after its last verse, equal to {@code start} for a rak'a without verses
     * @param endsRakaa whether the rak'a stops at the end of this page
     */
    public record Page(int number, int rakaa, int start, int end, boolean endsRakaa) {}

    private final Night night;
    private final List<Row> rows = new ArrayList<>();

    public PrayerText(Night night) {
        this.night = night;
        List<Night.Part> parts = night.parts();
        for (int i = 0; i < parts.size(); i++) {
            for (int verse = parts.get(i).start() + 1; verse <= parts.get(i).end(); verse++) {
                rows.add(new Row(i + 1, verse));
            }
            rows.add(new Row(i + 1, 0));
        }
    }

    public List<Row> rows() {
        return rows;
    }

    public int rakaat() {
        return night.rakaaEnds().size();
    }

    /**
     * A verse belongs to the page where it starts, as in the reader. A new rak'a also starts a new
     * page. {@code pageOf} gives the page of a verse.
     */
    public List<Page> pages(IntUnaryOperator pageOf) {
        List<Page> pages = new ArrayList<>();
        int start = 0;
        for (int row = 0; row < rows.size(); row++) {
            Row here = rows.get(row);
            if (here.isMark()) {
                if (row == 0 || rows.get(row - 1).isMark()) {
                    int number = pageOf.applyAsInt(Math.max(endAfter(here.rakaa()), 1));
                    pages.add(new Page(number, here.rakaa(), row, row, true));
                }
                start = row + 1;
                continue;
            }
            int number = pageOf.applyAsInt(here.verse());
            Row next = rows.get(row + 1);
            if (next.isMark() || pageOf.applyAsInt(next.verse()) != number) {
                pages.add(new Page(number, here.rakaa(), start, row + 1, next.isMark()));
                start = row + 1;
            }
        }
        return pages;
    }

    /** How many verses this many rak'at have. */
    public int versesIn(int rakaat) {
        int verses = 0;
        for (Night.Part part : night.parts().subList(0, rakaat)) {
            verses += part.end() - part.start();
        }
        return verses;
    }

    /** The last verse of this many rak'at. */
    public int endAfter(int rakaat) {
        return rakaat == 0 ? night.start() : night.rakaaEnds().get(rakaat - 1);
    }

    /**
     * Where each confirmed rak'a stopped, when the last one stopped at {@code end}. A person may
     * stop before or after the plan.
     */
    public List<Integer> confirmed(int rakaat, int end) {
        List<Integer> ends = new ArrayList<>();
        for (int rakaa = 1; rakaa < rakaat; rakaa++) {
            ends.add(Math.min(endAfter(rakaa), end));
        }
        if (rakaat > 0) {
            ends.add(end);
        }
        return ends;
    }
}
