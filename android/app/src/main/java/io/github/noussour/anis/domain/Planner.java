package io.github.noussour.anis.domain;

import java.util.ArrayList;
import java.util.List;

/**
 * Khatma planner. The rules are in docs/planner.md and shared/fixtures/planner.json proves them.
 */
public final class Planner {
    private static final int TOLERANCE_PERCENT = 15;

    private final Mushaf mushaf;

    public Planner(Mushaf mushaf) {
        this.mushaf = mushaf;
    }

    /** Replanning is the same call, made from the verse the person really reached. */
    public List<Night> plan(int start, int target, int nights, int rakaat) {
        List<Night> result = new ArrayList<>(nights);
        int from = start;
        for (int end : split(start, target, nights)) {
            result.add(new Night(from, end, split(from, end, rakaat)));
            from = end;
        }
        return result;
    }

    /** How much heavier each remaining night is than first planned, in percent, rounded half up. */
    public int loadChangePercent(int start, int target, int nights, int position, int nightsLeft) {
        long planned = mushaf.letters(start, target) * nightsLeft;
        long actual = mushaf.letters(position, target) * nights;
        return (int) Math.floorDiv((actual - planned) * 200 + planned, 2 * planned);
    }

    /**
     * Cuts the verses between two positions into near-equal parts and returns the end of each part.
     */
    List<Integer> split(int start, int end, int parts) {
        if (parts < 1 || start < 0 || start > end || end > mushaf.last()) {
            throw new IllegalArgumentException(
                    "invalid range " + start + ".." + end + " in " + parts);
        }
        long total = mushaf.letters(start, end);
        List<Integer> stops = new ArrayList<>(parts);
        int previous = start;
        for (int part = 1; part < parts; part++) {
            previous = closestStop(start, end, previous, parts, total * part, total);
            stops.add(previous);
        }
        stops.add(end);
        return stops;
    }

    /**
     * Prefers a surah end, then a division end, inside the tolerance; otherwise the closest verse
     * end.
     */
    private int closestStop(int start, int end, int previous, int parts, long ideal, long total) {
        int best = previous;
        int bestRank = -1;
        long bestDistance = 0;
        for (int position = previous; position <= end; position++) {
            // Multiplied by the number of parts, so the arithmetic stays in whole numbers.
            long reached = mushaf.letters(start, position) * parts;
            long distance = Math.abs(reached - ideal);
            boolean near = distance * 100 <= total * TOLERANCE_PERCENT;
            int rank = near ? mushaf.rank(position) : Mushaf.VERSE;
            if (rank > bestRank || (rank == bestRank && distance < bestDistance)) {
                best = position;
                bestRank = rank;
                bestDistance = distance;
            }
            if (reached > ideal && !near) {
                break;
            }
        }
        return best;
    }
}
