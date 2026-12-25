package io.github.noussour.anis.domain;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.ToLongFunction;

/**
 * Which two surahs to propose for a prayer, so that they change and come back before they are
 * forgotten. The same rules as in shared/reference/recall.py. The reasons are in
 * docs/everyday-prayer.md.
 */
public final class Recalls {
    /** Days before a surah comes back, for each step. */
    private static final int[] GAPS = {0, 0, 0, 1, 3, 7, 21};

    static final int LAST_STEP = GAPS.length - 1;
    private static final int DAY = 86_400;
    private static final int FIRST = 114;
    private static final int LAST = 78;

    private Recalls() {}

    /**
     * Two surahs in the order of the mushaf. One is being learned, the other is known and waits for
     * the longest time. {@code shown} were already proposed for this prayer, and count as just
     * recited.
     */
    public static List<Integer> suggest(
            Map<Integer, Recall> memory, long now, List<Integer> shown) {
        Map<Integer, Long> last = new HashMap<>();
        memory.forEach((surah, recall) -> last.put(surah, recall.last()));
        for (int i = 0; i < shown.size(); i++) {
            last.put(shown.get(i), now + i);
        }
        List<Integer> review = new ArrayList<>();
        memory.forEach((surah, recall) -> {
            if (recall.isKnown()) {
                review.add(surah);
            }
        });
        sort(review, surah -> last.get(surah) + (long) GAPS[memory.get(surah).step()] * DAY);
        // Two are learned at a time, or three when nothing is known, so that no surah is in every
        // prayer.
        int learned = review.isEmpty() ? 3 : 2;
        List<Integer> learning = new ArrayList<>();
        for (int surah = FIRST; surah >= LAST && learning.size() < learned; surah--) {
            Recall recall = memory.get(surah);
            if (recall == null || !recall.isKnown()) {
                learning.add(surah);
            }
        }
        sort(learning, surah -> last.getOrDefault(surah, 0L));
        List<Integer> pair =
                new ArrayList<>(learning.subList(0, Math.min(learned - 1, learning.size())));
        for (int i = 0; i < review.size() && pair.size() < 2; i++) {
            pair.add(review.get(i));
        }
        Collections.sort(pair);
        return pair;
    }

    /** The earliest first, and the last surah of the mushaf first when they are equal. */
    private static void sort(List<Integer> surahs, ToLongFunction<Integer> moment) {
        surahs.sort(Comparator.comparingLong(moment).thenComparing(Comparator.reverseOrder()));
    }
}
