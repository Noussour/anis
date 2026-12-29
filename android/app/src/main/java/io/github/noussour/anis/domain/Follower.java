package io.github.noussour.anis.domain;

import java.util.ArrayDeque;
import java.util.Deque;

/**
 * Finds where a person is in a known passage, from the letters a speech model hears (FR-054). The
 * same rules as in shared/reference/follower.py, which explains the numbers. It never corrects or
 * judges.
 */
public final class Follower {
    private static final int AHEAD = 250;
    private static final int LONGEST = 64;
    private static final double MOST_ERRORS = 0.3;
    private static final int FAR_LETTERS = 24;
    private static final int AGREE_BACK = 6;
    private static final int AGREE_AHEAD = 30;
    private static final int DISTANCE = 300;
    private static final int ALIVE = 300;
    private static final int KNOWN = 400;
    private static final int SURE = 800;
    private static final int CLEAR_PATH = 200;
    private static final int SAME_ENDS = 3;
    private static final int STEP_BACK = 2;
    private static final int STEP_AHEAD = 30;
    private static final int FEW = 3;
    private static final int TIMES = 3;
    private static final int MISSED = 6;
    private static final int LONG = 20;
    private static final int QUIET = 3;
    private static final int FRAME = 1500;
    private static final int SHIFT = 500;
    private static final double KEPT = 8;
    private static final int SKIPPED = 4;
    private static final int NEARLY = 2;
    private static final double WAIT = 3.5;
    private static final int SEARCH_LETTERS = 16;
    private static final double SEARCH_SECONDS = 1;
    private static final double CLEAR = 0.15;
    private static final double ELSEWHERE = 0.15;
    private static final int AROUND = 1500;
    private static final double OPENING_ERRORS = 0.25;
    private static final double OPENING_SECONDS = 1.5;
    private static final double OPENING_GAP = 20;

    private final Passage passage;
    private int position;

    /** The first letter that was heard without a gap until the position, or -1. */
    private int first = -1;

    private int verse;

    /** When the answers of a search began to agree, or -1. */
    private double farFrom = -1;

    private double openingFrom = -1;
    private int lastFar;
    private double since = -1;

    /** Where the page ends while the place of the person is not known, or 0. */
    private int lookUntil;

    /** The part whose opening was heard, or -1. */
    private int opened = -1;

    private double heardOpening = Double.NEGATIVE_INFINITY;

    /** A letter that counts, and the time of its answer. */
    private record Said(char letter, double time) {}

    /** The letters of the last 8 seconds. */
    private final Deque<Said> recent = new ArrayDeque<>();

    private Paths paths;

    /** The place in the middle of the paths. */
    private int middle;

    /** Where a path begins that is not near the last place, or -1, and how many answers say it. */
    private int elsewhere = -1;

    private int times;

    /** Letters since the person was last followed. */
    private int missed;

    /** Answers without a voice until now. */
    private int quiet;

    public Follower(Passage passage) {
        this.passage = passage;
        move(0);
    }

    /** Letters recited since the start of the passage. */
    public int position() {
        return position;
    }

    /** The verse being recited, or the number of verses when everything is finished. */
    public int verse() {
        return verse;
    }

    /** The person moved the text by hand. */
    public void move(int place) {
        position = place;
        first = -1;
        verse = passage.verseAt(place);
        farFrom = -1;
        since = -1;
        lookUntil = 0;
        recent.clear();
        elsewhere = -1;
        times = 0;
        missed = 0;
        quiet = 0;
        frame(place, place);
    }

    private void frame(int from, int until) {
        middle = position;
        paths = new Paths(frameStart(from), frameEnd(until));
    }

    private static int frameStart(int place) {
        return Math.max(0, place - FRAME);
    }

    private int frameEnd(int place) {
        return Math.min(passage.length(), place + FRAME);
    }

    /**
     * The person starts anywhere, probably between these letters. Nothing is known until the place
     * is found.
     */
    public void look(int from, int until) {
        move(from);
        lookUntil = until + AHEAD;
        frame(from, until);
    }

    public boolean isLooking() {
        return lookUntil > 0;
    }

    /** The letter to show: never in the next verse before the current one is surely finished. */
    public int place() {
        if (verse == passage.verses()) {
            return passage.length();
        }
        return Math.min(Math.max(position, passage.startOf(verse)), passage.endOf(verse) - 1);
    }

    /**
     * The letters to show as recited: from the first one heard in the verse to the last one, and at
     * least one. A word that was not heard yet is outside, and nothing says that it is missing.
     */
    public Band band() {
        int shown = Math.min(verse, passage.verses() - 1);
        if (shown > 0 && first >= 0 && position <= passage.startOf(shown) + NEARLY) {
            // It is finished, and nothing of the next one was heard: the band waits there.
            shown--;
        }
        int start = passage.startOf(shown);
        int end = passage.endOf(shown);
        int place = Math.min(Math.max(position, start), end - 1);
        int from = Math.min(Math.max(first < 0 ? place : first, start), place);
        return new Band(from, place == end - 1 ? end : Math.max(place, from + 1));
    }

    /** The letters from {@code from} to this place were heard. */
    private void arrive(int place, int from) {
        boolean goesOn = first >= 0 && from <= position + SKIPPED && place >= first;
        first = goesOn ? Math.min(from, first) : from;
        position = place;
    }

    /** The last {@code count} letters were heard before this place. */
    void go(int place, int count) {
        move(place);
        int begin = Math.max(0, place - count);
        arrive(place, begin);
        paths.found(place, begin, SURE);
    }

    /** Letters heard without a gap until the position. */
    int heard() {
        return position - first;
    }

    /**
     * @param heard the letters since the last answer. Nothing in silence
     * @param now in seconds
     * @return whether the person was found
     */
    public boolean hear(Transcript.Heard heard, boolean isPause, double now) {
        while (!recent.isEmpty() && now - recent.peekFirst().time >= KEPT) {
            recent.removeFirst();
        }
        for (char letter : heard.said().toCharArray()) {
            recent.addLast(new Said(letter, now));
        }
        quiet = isPause || heard.isNothing() ? quiet + 1 : 0;
        if (quiet == QUIET) {
            paths.rest();
        }
        String text = heard.isNothing() ? "" : lastLetters(heard.guess());
        boolean found = isNear(heard);
        if (found) {
            farFrom = -1;
        } else {
            found = passage.isSearched() && search(text, now);
        }
        listenForOpening(text, found, now);
        int reached = passage.verseAt(position + NEARLY);
        int sure = passage.verseAt(position - NEARLY - 1);
        if (reached > Math.max(sure, verse)) {
            since = since < 0 ? now : since;
            if (isPause || now - since >= WAIT) {
                sure = reached;
                since = -1;
            }
        } else {
            since = -1;
        }
        if (sure > verse || position < passage.startOf(verse) - NEARLY - 2) {
            verse = sure;
        }
        return found;
    }

    /**
     * Heard once more, the opening says that the next part begins, even when the end of the last
     * one was not heard.
     */
    private void listenForOpening(String heard, boolean found, double now) {
        if (found
                || passage.opening.isEmpty()
                || heard.length() < FAR_LETTERS
                || fewest(heard, passage.opening) / (double) heard.length() > OPENING_ERRORS) {
            openingFrom = -1;
            return;
        }
        openingFrom = openingFrom < 0 ? now : openingFrom;
        if (now - openingFrom < OPENING_SECONDS) {
            return;
        }
        boolean isNew = now - heardOpening >= OPENING_GAP;
        heardOpening = now;
        if (!isNew) {
            return;
        }
        int part = passage.partAt(position);
        if (!passage.isLast(part)) {
            // Without an earlier opening, half of the part says that it was recited.
            int first = passage.startOfPart(part);
            int next = passage.startOfPart(part + 1);
            if (opened == part || opened < 0 && 2 * (position - first) >= next - first) {
                part++;
                move(next);
            }
        }
        opened = part;
    }

    private static int fewest(String heard, String text) {
        int fewest = heard.length();
        for (int cost : costs(heard, text, 0, text.length())) {
            fewest = Math.min(fewest, cost);
        }
        return fewest;
    }

    private String lastLetters(String guess) {
        StringBuilder text = new StringBuilder();
        for (Said said : recent) {
            text.append(said.letter);
        }
        text.append(guess);
        return text.substring(Math.max(0, text.length() - LONGEST));
    }

    private boolean isNear(Transcript.Heard heard) {
        if (Math.abs(position - middle) > SHIFT) {
            middle = position;
            paths = paths.between(frameStart(position), frameEnd(position));
        }
        for (char letter : heard.said().toCharArray()) {
            paths.hear(letter, passage, position);
        }
        if (heard.isNothing()) {
            return false;
        }
        missed += heard.said().length();
        Paths all = paths.guess();
        for (char letter : heard.guess().toCharArray()) {
            all.hear(letter, passage, position);
        }
        int best = -1;
        for (int i = 0; i < all.fits.length; i++) {
            if (all.fits[i] >= ALIVE && (best < 0 || score(all, i) > score(all, best))) {
                best = i;
            }
        }
        if (best < 0) {
            elsewhere = -1;
            return false;
        }
        int end = all.first + best;
        int begin = all.begins[best];
        int reached = all.reached[best];
        if (goesOn(end, begin, all.fits[best])) {
            elsewhere = -1;
            missed = 0;
            if (reached > Math.max(begin, position - STEP_BACK - 1)) {
                arrive(reached, begin);
            }
            return true;
        }
        // Two surahs can share some words, so other words before them ask for more.
        boolean lost = missed + heard.guess().length() - (end - begin) > MISSED;
        if (all.fits[best] < SURE
                || lost && end - begin < LONG
                || score(all, best) - other(all, best) < CLEAR_PATH
                || passage.isCommon(end, end - begin)) {
            elsewhere = -1;
            return false;
        }
        times = elsewhere == begin ? times + 1 : 1;
        elsewhere = begin;
        if (reached < begin + FEW && times < TIMES) {
            return false;
        }
        lookUntil = 0;
        first = -1;
        elsewhere = -1;
        since = -1;
        missed = 0;
        arrive(Math.max(reached, begin + 1), begin);
        verse = passage.verseAt(position - 1);
        return true;
    }

    /**
     * Whether this path goes on from the last place, or starts there when nothing was heard yet.
     */
    private boolean goesOn(int end, int begin, int fit) {
        return !isLooking()
                && end >= position - STEP_BACK
                && end <= position + STEP_AHEAD
                && begin <= position + SKIPPED
                && (first >= 0 || begin >= position - STEP_BACK && fit >= KNOWN);
    }

    private int score(Paths all, int i) {
        return all.fits[i] - Math.min(DISTANCE, Math.abs(all.first + i - position));
    }

    /** The best score of another path, or 0. */
    private int other(Paths all, int best) {
        int other = Integer.MIN_VALUE;
        for (int i = 0; i < all.fits.length; i++) {
            if (all.fits[i] >= ALIVE
                    && all.begins[i] != all.begins[best]
                    && Math.abs(i - best) > SAME_ENDS) {
                other = Math.max(other, score(all, i));
            }
        }
        return other == Integer.MIN_VALUE ? 0 : other;
    }

    /**
     * Looks in the whole passage. A place must be much better than every other one, and more so
     * when it is far.
     */
    private boolean search(String heard, double now) {
        if (heard.length() < SEARCH_LETTERS) {
            farFrom = -1;
            return false;
        }
        double count = heard.length();
        int from = isLooking() ? position : position - AROUND;
        int until = isLooking() ? lookUntil : position + AROUND;
        int[] costs = costs(heard, passage.letters, 0, passage.length());
        double[] scores = new double[costs.length];
        int end = 0;
        for (int i = 0; i < costs.length; i++) {
            scores[i] = costs[i] / count + (i >= from && i <= until ? 0 : ELSEWHERE);
            end = scores[i] < scores[end] ? i : end;
        }
        double other = 1;
        for (int i = 0; i < scores.length; i++) {
            other = Math.abs(i - end) > AGREE_AHEAD ? Math.min(other, scores[i]) : other;
        }
        if (costs[end] / count > MOST_ERRORS
                || other - scores[end] < CLEAR
                || passage.isCommon(end, heard.length())) {
            farFrom = -1;
            return false;
        }
        farFrom = farFrom < 0 || !agrees(end, lastFar) ? now : farFrom;
        lastFar = end;
        if (now - farFrom < SEARCH_SECONDS) {
            return false;
        }
        go(end, heard.length());
        return true;
    }

    private static boolean agrees(int end, int last) {
        return end - last >= -AGREE_BACK && end - last <= AGREE_AHEAD;
    }

    /**
     * Fewest changes between what was heard and any part of the text that ends at each letter, from
     * before the first one. Each column of the usual table is kept in the bits of two numbers
     * (Myers, 1999, doi.org/10.1145/316542.316550), so that the whole Quran takes a few
     * milliseconds.
     */
    private static int[] costs(String heard, String text, int from, int until) {
        // The place of each letter in the block of Arabic of Unicode, where all of them are.
        long[] places = new long[256];
        for (int row = 0; row < heard.length(); row++) {
            places[heard.charAt(row) & 255] |= 1L << row;
        }
        long high = 1L << (heard.length() - 1);
        long more = -1;
        long less = 0;
        int[] costs = new int[until - from + 1];
        costs[0] = heard.length();
        for (int i = 1; i < costs.length; i++) {
            long same = places[text.charAt(from + i - 1) & 255];
            long down = same | less;
            long across = (((same & more) + more) ^ more) | same;
            long up = less | ~(across | more);
            long lower = more & across;
            int change = (up & high) != 0 ? 1 : (lower & high) != 0 ? -1 : 0;
            costs[i] = costs[i - 1] + change;
            more = (lower << 1) | ~(down | (up << 1));
            less = (up << 1) & down;
        }
        return costs;
    }
}
