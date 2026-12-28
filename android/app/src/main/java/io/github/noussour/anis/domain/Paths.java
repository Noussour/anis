package io.github.noussour.anis.domain;

/**
 * Fewest wrong letters between what was heard and some text, for a person who can also stop
 * anywhere and go on from another place, for example to say some words again. The same as {@code
 * paths} in shared/reference/follower.py.
 *
 * @param costs for each place in the text where what was heard can end
 * @param begins where the text that was said last, without going elsewhere, begins
 */
record Paths(int[] costs, int[] begins) {
    /** Wrong letters that it costs to go on from the start of a word, or from another letter. */
    private static final int AGAIN_WORD = 2;

    private static final int AGAIN = 5;

    /**
     * @param starts whether a word starts at each place, from {@code from}
     */
    static Paths of(String heard, String text, int from, int until, boolean[] starts) {
        int places = until - from + 1;
        int[] cost = new int[places];
        int[] begin = new int[places];
        for (int j = 0; j < places; j++) {
            begin[j] = j;
        }
        int[] after = new int[places];
        int[] first = new int[places];
        for (int i = 0; i < heard.length(); i++) {
            if (i > 0) {
                goElsewhere(cost, begin, starts);
            }
            after[0] = cost[0] + 1;
            first[0] = begin[0];
            for (int j = 1; j < places; j++) {
                int other = cost[j - 1] + (heard.charAt(i) == text.charAt(from + j - 1) ? 0 : 1);
                int more = cost[j] + 1;
                int less = after[j - 1] + 1;
                after[j] = Math.min(other, Math.min(more, less));
                first[j] =
                        other <= Math.min(more, less)
                                ? begin[j - 1]
                                : more <= less ? begin[j] : first[j - 1];
            }
            int[] spare = cost;
            cost = after;
            after = spare;
            spare = begin;
            begin = first;
            first = spare;
        }
        return new Paths(cost, begin);
    }

    private static void goElsewhere(int[] cost, int[] begin, boolean[] starts) {
        int fewest = Integer.MAX_VALUE;
        for (int now : cost) {
            fewest = Math.min(fewest, now);
        }
        for (int j = 0; j < cost.length; j++) {
            int there = fewest + (starts[j] ? AGAIN_WORD : AGAIN);
            if (cost[j] > there) {
                cost[j] = there;
                begin[j] = j;
            }
        }
    }
}
