package io.github.noussour.anis.domain;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import io.github.noussour.anis.domain.Blocks.Line;
import io.github.noussour.anis.domain.PrayerText.Row;
import java.util.ArrayList;
import java.util.Arrays;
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

    /** FR-057. */
    @Test
    public void estimatesTheRakaat() {
        assertEquals("the first one is not finished", 0, text.finished(0, -1));
        assertEquals("its mark is visible", 1, text.finished(0, 2));
        assertEquals(1, text.finished(3, -1));
        assertEquals(3, text.finished(5, 7));
        assertEquals(10, text.endAfter(0));
        assertEquals(13, text.endAfter(2));
    }

    /** FR-057: the person may have stopped before or after the planned verse. */
    @Test
    public void keepsTheConfirmedEndsInOrder() {
        assertEquals(List.of(), text.confirmed(0, 10));
        assertEquals(List.of(12, 13, 15), text.confirmed(3, 15));
        assertEquals(List.of(12, 14), text.confirmed(2, 14));
        assertEquals(List.of(11, 11), text.confirmed(2, 11));
    }

    /** FR-052: the last two full lines stay on the screen, in both directions. */
    @Test
    public void aTapKeepsTwoLines() {
        List<Line> lines = new ArrayList<>();
        for (int top = -50; top < 1000; top += 100) {
            lines.add(new Line(top, top + 100));
        }
        // Full lines start at 50, 150 … 850. The last two start at 750 and 850.
        assertEquals(750, Blocks.forward(lines, 1000));
        // The first two end at 150 and 250.
        assertEquals(-750, Blocks.back(lines, 1000));
    }

    @Test
    public void aTapAlwaysMoves() {
        List<Line> huge = List.of(new Line(-100, 700), new Line(700, 1500));
        assertEquals(500, Blocks.forward(huge, 1000));
        assertEquals(-500, Blocks.back(huge, 1000));
        assertEquals(500, Blocks.forward(List.of(), 1000));
    }

    /** FR-053: the speed is exact over a minute, although a frame moves less than one pixel. */
    @Test
    public void scrollsAtTheChosenSpeed() {
        SlowScroll scroll = new SlowScroll(4, 100);
        int moved = 0;
        long frame = 16_666_667;
        for (long time = 0; time < 60_000_000_000L; time += frame) {
            moved += scroll.pixels(frame);
        }
        assertEquals(22 * 100, moved, 2);
        assertTrue("no jump after a pause", scroll.pixels(60_000_000_000L) < 10);
    }

    /** FR-053: scrolls while a voice is heard and stops in silence. */
    @Test
    public void hearsAVoiceAboveTheRoom() {
        VoiceActivity voice = new VoiceActivity();
        assertFalse("a fan", feed(voice, -50, 50));
        assertFalse("a door", feed(voice, -20, 2));
        assertFalse(feed(voice, -50, 5));
        assertTrue(feed(voice, -30, 5));
        assertTrue("a breath", feed(voice, -50, 10));
        assertTrue(feed(voice, -30, 600));
        assertFalse("ruku'", feed(voice, -50, 20));
    }

    @Test
    public void learnsALouderRoom() {
        VoiceActivity voice = new VoiceActivity();
        feed(voice, -60, 10);
        assertTrue("a fan starts", feed(voice, -45, 5));
        assertFalse("and becomes the room", feed(voice, -45, 600));
        assertTrue(feed(voice, -25, 5));
    }

    @Test
    public void measuresLoudness() {
        short[] silence = new short[100];
        assertEquals(-90, VoiceActivity.decibels(silence, 100), 0);
        assertEquals(-90, VoiceActivity.decibels(silence, 0), 0);
        short[] full = new short[100];
        Arrays.fill(full, Short.MAX_VALUE);
        assertEquals(0, VoiceActivity.decibels(full, 100), 1e-9);
    }

    private static boolean feed(VoiceActivity voice, double decibels, int frames) {
        boolean heard = false;
        for (int i = 0; i < frames; i++) {
            heard = voice.add(decibels);
        }
        return heard;
    }
}
