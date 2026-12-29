package io.github.noussour.anis.domain;

import androidx.annotation.Nullable;

/**
 * How well the letters fit each place around the last one, when a person can stop anywhere and go
 * on from another place, for example to say a verse again. The same rules as in
 * shared/reference/follower.py, which explains the numbers: hundredths of a letter.
 */
final class Paths {
    static final int MOST = 1000;
    private static final int FITS = 100;
    private static final int OTHER = 200;
    private static final int GAP = 150;
    private static final int HELD = 20;
    private static final int INSIDE = 100;
    private static final int AWAY = 300;
    private static final int NEAR = 400;

    /** The first place. */
    final int first;

    int[] fits;

    /** Where the path to each place began. */
    int[] begins;

    /**
     * Where each path was when the guess began, or -1 when it began in the guess. Null for the
     * letters that count.
     */
    @Nullable int[] reached;

    private char letter;

    Paths(int first, int last) {
        this.first = first;
        fits = new int[last - first + 1];
        begins = places();
    }

    private Paths(Paths other) {
        first = other.first;
        fits = other.fits;
        begins = other.begins;
        letter = other.letter;
        reached = places();
    }

    private int[] places() {
        int[] places = new int[fits.length];
        for (int i = 0; i < places.length; i++) {
            places[i] = first + i;
        }
        return places;
    }

    /** The same paths, to go on with letters that do not count yet. */
    Paths guess() {
        return new Paths(this);
    }

    /** The same paths between two other places. */
    Paths between(int from, int until) {
        Paths moved = new Paths(from, until);
        moved.letter = letter;
        for (int i = 0; i < moved.fits.length; i++) {
            int before = from + i - first;
            if (before >= 0 && before < fits.length) {
                moved.fits[i] = fits[before];
                moved.begins[i] = begins[before];
            }
        }
        return moved;
    }

    void hear(char heard, Passage passage, int near) {
        int[] nextFits = new int[fits.length];
        int[] nextBegins = new int[fits.length];
        int[] nextReached = reached == null ? null : new int[fits.length];
        nextBegins[0] = first;
        if (reached != null) {
            nextReached[0] = -1;
        }
        boolean held = heard == letter;
        letter = heard;
        for (int i = 0; i + 1 < fits.length; i++) {
            int place = first + i;
            int fit = fits[i];
            int begin = begins[i];
            int at = reached == null ? -1 : reached[i];
            int start =
                    (passage.isWord(place) ? 0 : -INSIDE)
                            - (Math.abs(place - near) >= NEAR ? AWAY : 0);
            if (start > fit) {
                fit = start;
                begin = place;
                at = -1;
            }
            boolean right = passage.letters.charAt(place) == heard;
            fit += right ? FITS : -OTHER;
            int more = fits[i + 1] - (held && right ? HELD : GAP);
            if (more > fit) {
                fit = more;
                begin = begins[i + 1];
                at = reached == null ? -1 : reached[i + 1];
            }
            if (nextFits[i] - GAP > fit) {
                fit = nextFits[i] - GAP;
                begin = nextBegins[i];
                at = reached == null ? -1 : nextReached[i];
            }
            if (fit <= 0) {
                fit = 0;
                begin = place + 1;
                at = -1;
            }
            nextFits[i + 1] = Math.min(fit, MOST);
            nextBegins[i + 1] = begin;
            if (reached != null) {
                nextReached[i + 1] = at;
            }
        }
        fits = nextFits;
        begins = nextBegins;
        reached = nextReached;
    }

    /** The voice paused: a new start is as probable as going on. */
    void rest() {
        for (int i = 0; i < fits.length; i++) {
            fits[i] /= 2;
        }
    }

    /** The person was found at this place, after letters that began at {@code begin}. */
    void found(int place, int begin, int fit) {
        fits[place - first] = fit;
        begins[place - first] = begin;
    }
}
