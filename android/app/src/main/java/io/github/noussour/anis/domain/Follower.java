package io.github.noussour.anis.domain;

/**
 * Finds where a person is in a known passage, from the letters a speech model hears (FR-054). The
 * same rules as in shared/reference/follower.py, which explains the numbers. It never corrects or
 * judges.
 */
public final class Follower {
    private static final int BACK = 250;
    private static final int AHEAD = 250;
    private static final int SHORTEST = 10;
    private static final int LONGEST = 64;
    private static final double MOST_ERRORS = 0.3;
    private static final double DISTANCE_COST = 0.01;
    private static final int FAR = 25;
    private static final int BEHIND = 2;
    private static final int FAR_LETTERS = 24;
    private static final double FEW_ERRORS = 0.1;
    private static final double SURE_ERRORS = 0.25;
    private static final double SURE_CLEAR = 1;
    private static final int SURE_LETTERS = 6;
    private static final double SURE_SECONDS = 0.4;
    private static final double UNSURE_SECONDS = 1.5;
    private static final int AGREE_BACK = 6;
    private static final int AGREE_AHEAD = 30;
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
    private int last;
    private int agreed;

    /** When the answers began to agree. The other ones are -1 when they do not. */
    private double agreedFrom;

    private double farFrom = -1;
    private double openingFrom = -1;
    private int lastFar;
    private double since = -1;

    /** Where the page ends while the place of the person is not known, or 0. */
    private int lookUntil;

    /** The part whose opening was heard, or -1. */
    private int opened = -1;

    private double heardOpening = Double.NEGATIVE_INFINITY;

    public Follower(Passage passage) {
        this.passage = passage;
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
        last = place;
        agreed = 0;
        farFrom = -1;
        since = -1;
        lookUntil = 0;
    }

    /**
     * The person starts anywhere, probably between these letters. Nothing is known until the place
     * is found.
     */
    public void look(int from, int until) {
        move(from);
        lookUntil = until + AHEAD;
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
    void arrive(int place, int from) {
        boolean goesOn = first >= 0 && from <= position + SKIPPED && place >= first;
        first = goesOn ? Math.min(from, first) : from;
        position = place;
    }

    /** Letters heard without a gap until the position. */
    int heard() {
        return position - first;
    }

    /**
     * {@code heard} is what the model wrote for the last 8 seconds, and {@code now} is in seconds.
     * Returns whether it was found.
     */
    public boolean hear(String heard, boolean isPause, double now) {
        boolean found = locate(heard, now);
        listenForOpening(heard, found, now);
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
    private void listenForOpening(String all, boolean found, double now) {
        String heard = all.substring(Math.max(0, all.length() - LONGEST));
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

    private boolean locate(String all, double now) {
        // The window cuts the first letter.
        int cut = all.length() > SHORTEST + 1 ? 1 : 0;
        String heard = all.substring(Math.max(cut, all.length() - LONGEST));
        if (heard.length() < SHORTEST) {
            agreed = 0;
            farFrom = -1;
            return false;
        }
        if (!isLooking() && isNear(heard, now)) {
            farFrom = -1;
            return true;
        }
        agreed = 0;
        return passage.isSearched() && search(heard, now);
    }

    private boolean isNear(String heard, double now) {
        int from = Math.max(0, position - BACK);
        int until = Math.min(passage.length(), position + AHEAD);
        Paths paths = Paths.of(heard, passage.letters, from, until, passage.starts(from, until));
        double[] scores = new double[paths.costs().length];
        int best = 0;
        for (int i = 0; i < scores.length; i++) {
            scores[i] = paths.costs()[i] + DISTANCE_COST * Math.abs(from + i - position);
            best = scores[i] < scores[best] ? i : best;
        }
        int end = from + best;
        double errors = paths.costs()[best] / (double) heard.length();
        boolean small = end >= position - BEHIND && end <= position + FAR;
        if (errors > MOST_ERRORS || !small && passage.isCommon(end, heard.length())) {
            return false;
        }
        if (agreed == 0 || !agrees(end, last)) {
            agreed = 0;
            agreedFrom = now;
        }
        agreed++;
        last = end;
        int said = best - paths.begins()[best];
        boolean moves;
        if (small) {
            moves = agreed > 1 || errors <= FEW_ERRORS;
        } else {
            boolean sure =
                    errors <= SURE_ERRORS
                            && said >= SURE_LETTERS
                            && other(scores, best, said, heard.length()) - scores[best]
                                    >= SURE_CLEAR;
            moves =
                    agreed > 1
                            && now - agreedFrom >= (sure ? SURE_SECONDS : UNSURE_SECONDS)
                            && (sure || heard.length() >= FAR_LETTERS);
        }
        if (moves) {
            arrive(end, from + paths.begins()[best]);
        }
        return true;
    }

    /** The best score that is not of the same place. */
    private static double other(double[] scores, int best, int said, int count) {
        int around = Math.max(6, Math.min(AGREE_AHEAD, said / 2));
        double other = Double.MAX_VALUE;
        for (int i = 0; i < scores.length; i++) {
            other = Math.abs(i - best) > around ? Math.min(other, scores[i]) : other;
        }
        return other == Double.MAX_VALUE ? count : other;
    }

    /**
     * Looks in the whole passage. A place must be much better than every other one, and more so
     * when it is far.
     */
    private boolean search(String heard, double now) {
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
        if (now - farFrom < SEARCH_SECONDS || heard.length() < SEARCH_LETTERS) {
            return false;
        }
        move(end);
        arrive(end, Math.max(0, end - heard.length()));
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
