package io.github.noussour.anis.domain;

import java.util.ArrayList;
import java.util.List;

/**
 * The rows of the tarawih screen: the verses of each rak'a, then the mark where it stops. The next
 * rak'a follows its mark, so its first lines are visible before the current one ends.
 */
public final class PrayerText {
    /** {@code verse} is 0 on the mark that ends the rak'a. */
    public record Row(int rakaa, int verse) {
        public boolean isMark() {
            return verse == 0;
        }
    }

    private final Night night;
    private final List<Row> rows = new ArrayList<>();

    public PrayerText(Night night) {
        this.night = night;
        int start = night.start();
        for (int i = 0; i < night.rakaaEnds().size(); i++) {
            for (int verse = start + 1; verse <= night.rakaaEnds().get(i); verse++) {
                rows.add(new Row(i + 1, verse));
            }
            rows.add(new Row(i + 1, 0));
            start = night.rakaaEnds().get(i);
        }
    }

    public List<Row> rows() {
        return rows;
    }

    public int rakaat() {
        return night.rakaaEnds().size();
    }

    /**
     * How many rak'at were probably finished. {@code top} is the first visible row, and {@code
     * mark} the first visible mark or -1. It is an estimate, so the person confirms it.
     */
    public int finished(int top, int mark) {
        return mark >= 0 ? rows.get(mark).rakaa() : rows.get(top).rakaa() - 1;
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
