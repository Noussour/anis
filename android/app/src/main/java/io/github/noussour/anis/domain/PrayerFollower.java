package io.github.noussour.anis.domain;

import java.util.List;

/**
 * Follows an everyday prayer (FR-054). The person is expected in the verses proposed for it, and
 * may recite others. The same rules as {@code PrayerFollower} in shared/reference/follower.py.
 */
public final class PrayerFollower {
    private final Passage passage;

    /** Follows the proposed verses. */
    private final Follower chosen;

    /** Looks in the whole Quran while the person is not in the proposed verses, or null. */
    private final Follower whole;

    /** Where each part of the proposed verses starts in the whole Quran, in letters. */
    private final List<Integer> starts;

    private boolean left;

    /** Only this passage is expected. */
    public PrayerFollower(Passage passage) {
        this(passage, null, List.of());
    }

    public PrayerFollower(Passage passage, Passage quran, List<Integer> starts) {
        this.passage = passage;
        this.starts = starts;
        chosen = new Follower(passage);
        whole = quran == null ? null : new Follower(quran);
        expect();
    }

    /** What is expected. */
    public Passage passage() {
        return passage;
    }

    private Follower current() {
        return left ? whole : chosen;
    }

    /**
     * The person recites verses that were not proposed. From then on, places are in the whole
     * Quran.
     */
    public boolean hasLeft() {
        return left;
    }

    public boolean isLooking() {
        return current().isLooking();
    }

    public int position() {
        return current().position();
    }

    /** The letter to show. */
    public int place() {
        return current().place();
    }

    /** The letters to show as recited. */
    public Band band() {
        return current().band();
    }

    /** The person moved the text by hand. */
    public void move(int place) {
        current().move(place);
        expect();
    }

    /** The person starts anywhere, probably between these letters. */
    public void look(int from, int until) {
        current().look(from, until);
    }

    /** Returns whether the person was found. */
    public boolean hear(String heard, boolean isPause, double now) {
        if (left) {
            return whole.hear(heard, isPause, now);
        }
        if (chosen.hear(heard, isPause, now)) {
            expect();
            return true;
        }
        if (whole == null || !whole.hear(heard, isPause, now)) {
            return false;
        }
        int here = placeInChosen(whole.position());
        if (here < 0) {
            left = true;
        } else {
            chosen.move(here);
            chosen.arrive(here, Math.max(0, here - whole.heard()));
            expect();
        }
        return true;
    }

    /** The verses of the current part are a little more probable than the others. */
    private void expect() {
        if (whole != null && !left) {
            int part = passage.partAt(chosen.position());
            whole.look(starts.get(part), starts.get(part) + lengthOf(part));
        }
    }

    private int lengthOf(int part) {
        int end = passage.isLast(part) ? passage.length() : passage.startOfPart(part + 1);
        return end - passage.startOfPart(part);
    }

    private int placeInChosen(int place) {
        for (int part = 0; part < starts.size(); part++) {
            int inside = place - starts.get(part);
            if (inside > 0 && inside <= lengthOf(part)) {
                return passage.startOfPart(part) + inside;
            }
        }
        return -1;
    }
}
