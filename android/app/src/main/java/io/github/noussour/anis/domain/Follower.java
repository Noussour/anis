package io.github.noussour.anis.domain;

/**
 * Finds where a person is in a known passage, from the letters a speech model hears (FR-054). The
 * same rules as in shared/reference/follower.py, which explains the numbers. It never corrects or
 * judges.
 */
public final class Follower {
    private static final int BACK = 120;
    private static final int AHEAD = 250;
    private static final int SHORTEST = 10;
    private static final double MOST_ERRORS = 0.3;
    private static final double DISTANCE_COST = 0.001;
    private static final int FAR = 25;
    private static final int BEHIND = 20;
    private static final int FAR_LETTERS = 24;
    private static final int CONFIRM = 2;
    private static final int CONFIRM_FAR = 4;
    private static final int AGREE_BACK = 6;
    private static final int AGREE_AHEAD = 30;
    private static final int NEARLY = 2;
    private static final double WAIT = 3.5;
    private static final int LOOK_LETTERS = 16;
    private static final int CONFIRM_LOOK = 3;
    private static final double CLEAR = 0.1;

    private final Passage passage;
    private int position;
    private int verse;
    private int last;
    private int agreed;
    private double since = -1;

    /** Where the search ends while the place of the person is not known, or 0. */
    private int lookUntil;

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
        verse = passage.verseAt(place);
        last = place;
        agreed = 0;
        since = -1;
        lookUntil = 0;
    }

    /**
     * The person starts anywhere between these letters. Nothing is known until the place is found.
     */
    public void look(int from, int until) {
        move(from);
        lookUntil = Math.min(until + AHEAD, passage.length());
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
     * {@code heard} is what the model wrote for the last 7 seconds, and {@code now} is in seconds.
     * Returns whether it was found.
     */
    public boolean hear(String heard, boolean isPause, double now) {
        boolean found = locate(heard);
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

    private boolean locate(String all) {
        // The window cuts the first letter.
        String heard = all.length() > SHORTEST + 1 ? all.substring(1) : all;
        if (heard.length() < SHORTEST) {
            agreed = 0;
            return false;
        }
        int first = isLooking() ? position : Math.max(0, position - BACK);
        int until = isLooking() ? lookUntil : Math.min(passage.length(), position + AHEAD);
        int[] costs = costs(heard, passage.letters.substring(first, until));
        if (isLooking()) {
            return look(first, costs, heard.length());
        }
        int best = 0;
        double bestScore = Double.MAX_VALUE;
        for (int i = 0; i < costs.length; i++) {
            double score =
                    costs[i] / (double) heard.length()
                            + DISTANCE_COST * Math.abs(first + i - position);
            if (score < bestScore) {
                best = i;
                bestScore = score;
            }
        }
        if (costs[best] / (double) heard.length() > MOST_ERRORS) {
            agreed = 0;
            return false;
        }
        int end = first + best;
        agree(end);
        boolean far = end > position + FAR || end < position - BEHIND;
        if (agreed >= (far ? CONFIRM_FAR : CONFIRM) && (!far || heard.length() >= FAR_LETTERS)) {
            position = end;
        }
        return true;
    }

    private boolean look(int first, int[] costs, int count) {
        int best = 0;
        for (int i = 1; i < costs.length; i++) {
            best = costs[i] < costs[best] ? i : best;
        }
        int other = count;
        for (int i = 0; i < costs.length; i++) {
            other = Math.abs(i - best) > AGREE_AHEAD ? Math.min(other, costs[i]) : other;
        }
        // A verse that is twice on the page says nothing alone.
        if (costs[best] / (double) count > MOST_ERRORS
                || (other - costs[best]) / (double) count < CLEAR) {
            agreed = 0;
            return false;
        }
        agree(first + best);
        if (agreed < CONFIRM_LOOK || count < LOOK_LETTERS) {
            return false;
        }
        position = last;
        lookUntil = 0;
        return true;
    }

    private void agree(int end) {
        boolean agrees = agreed > 0 && end - last >= -AGREE_BACK && end - last <= AGREE_AHEAD;
        agreed = agrees ? agreed + 1 : 1;
        last = end;
    }

    /**
     * Fewest changes between what was heard and any part of the passage that ends at each letter.
     */
    private static int[] costs(String heard, String near) {
        int[] costs = new int[near.length() + 1];
        for (int row = 0; row < heard.length(); row++) {
            int diagonal = costs[0];
            costs[0] = row + 1;
            for (int column = 0; column < near.length(); column++) {
                int above = costs[column + 1];
                int same = heard.charAt(row) == near.charAt(column) ? 0 : 1;
                costs[column + 1] = Math.min(diagonal + same, Math.min(above, costs[column]) + 1);
                diagonal = above;
            }
        }
        return costs;
    }
}
