package io.github.noussour.anis.domain;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import io.github.noussour.anis.domain.PageParts.Part;
import io.github.noussour.anis.domain.PrayerText.Page;
import io.github.noussour.anis.domain.PrayerText.Row;
import java.util.ArrayList;
import java.util.List;
import org.junit.Test;

public class TarawihTest {
    private final PrayerText text = new PrayerText(new Night(10, 15, List.of(12, 13, 15)));

    /** FR-051: every verse once, and a mark at the end of each rak'a. */
    @Test
    public void cutsThePortionIntoRakaat() {
        assertEquals(
                List.of(
                        new Row(1, 11),
                        new Row(1, 12),
                        new Row(1, 0),
                        new Row(2, 13),
                        new Row(2, 0),
                        new Row(3, 14),
                        new Row(3, 15),
                        new Row(3, 0)),
                text.rows());
        assertEquals(3, text.rakaat());
    }

    /** FR-057: the person may have stopped before or after the planned verse. */
    @Test
    public void keepsTheConfirmedEndsInOrder() {
        assertEquals(List.of(), text.confirmed(0, 10));
        assertEquals(List.of(12, 13, 15), text.confirmed(3, 15));
        assertEquals(List.of(12, 14), text.confirmed(2, 14));
        assertEquals(List.of(11, 11), text.confirmed(2, 11));
    }

    /** FR-052: the pages of the mushaf, and a new one for each rak'a. */
    @Test
    public void followsThePagesOfTheMushaf() {
        PrayerText uneven = new PrayerText(new Night(10, 15, List.of(12, 12, 15)));
        // Verses 1 to 11 are on page 1, 12 and 13 on page 2, 14 and 15 on page 3.
        assertEquals(
                List.of(
                        new Page(1, 1, 0, 1, false),
                        new Page(2, 1, 1, 2, true),
                        new Page(2, 2, 3, 3, true),
                        new Page(2, 3, 4, 5, false),
                        new Page(3, 3, 5, 7, true)),
                uneven.pages(verse -> verse <= 11 ? 1 : verse <= 13 ? 2 : 3));
    }

    /** FR-052 */
    @Test
    public void cutsALongPageIntoEvenParts() {
        assertEquals(List.of(new Part(0, 6)), split(6, 6, -1));
        assertEquals(List.of(new Part(0, 5), new Part(5, 9), new Part(9, 13)), split(13, 6, -1));
        assertEquals(
                "the name of a surah goes with its first line",
                List.of(new Part(0, 3), new Part(3, 7)),
                split(7, 4, 3));
        assertEquals(List.of(new Part(0, 1), new Part(1, 2)), split(2, 1, 0));
        assertEquals(List.of(), split(0, 6, -1));
    }

    private static List<Part> split(int lines, int capacity, int together) {
        List<Boolean> stays = new ArrayList<>();
        for (int i = 0; i < lines; i++) {
            stays.add(i == together);
        }
        return PageParts.split(stays, capacity);
    }

    /** FR-053 */
    @Test
    public void goesOnAtAFixedPaceWithoutCatchingUp() {
        Pace pace = new Pace(4);
        assertEquals(1, pace.letters(0.3), 1e-9);
        assertEquals(pace.letters(0.5), pace.letters(30), 0);
        assertEquals(0, pace.letters(-1), 0);
    }

    /** FR-058: any verses, in any order. */
    @Test
    public void keepsTheChosenVersesInTheirOrder() {
        Night night = Night.chosen(List.of(new Night.Part(20, 22), new Night.Part(4, 5)), 6214);
        PrayerText chosen = new PrayerText(night);
        List<PrayerText.Row> rows =
                List.of(
                        new PrayerText.Row(1, 21),
                        new PrayerText.Row(1, 22),
                        new PrayerText.Row(1, 0),
                        new PrayerText.Row(2, 5),
                        new PrayerText.Row(2, 0));
        assertEquals(rows, chosen.rows());
        assertEquals(2, chosen.versesIn(1));
        assertEquals(3, chosen.versesIn(2));
    }

    /** FR-058 */
    @Test
    public void isAnywhereWhenNothingIsChosen() {
        Night anywhere = Night.chosen(List.of(), 6214);
        assertTrue(anywhere.isAnywhere());
        assertFalse(anywhere.isEmpty());
        assertEquals(List.of(new Night.Part(0, 6214)), anywhere.parts());
        assertFalse(new Night(3, 3, List.of(3)).isChosen());
    }
}
