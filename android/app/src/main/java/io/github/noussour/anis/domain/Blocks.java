package io.github.noussour.anis.domain;

import java.util.List;
import java.util.stream.Collectors;

/** How far the text moves for one tap (FR-052). Distances are in pixels from the top edge. */
public final class Blocks {
    /** Lines that stay visible, so that the eye finds its place again. */
    private static final int KEPT = 2;

    /** One line of text on the screen. */
    public record Line(int top, int bottom) {}

    private Blocks() {}

    /**
     * The second last full line comes to the top. The text always moves, even with huge letters.
     */
    public static int forward(List<Line> lines, int height) {
        List<Line> full = full(lines, height);
        int distance = full.size() > KEPT ? full.get(full.size() - KEPT).top() : 0;
        return distance > 0 ? distance : height / 2;
    }

    /** The second full line goes to the bottom. The result is negative. */
    public static int back(List<Line> lines, int height) {
        List<Line> full = full(lines, height);
        int distance = full.size() > KEPT ? height - full.get(KEPT - 1).bottom() : 0;
        return -(distance > 0 ? distance : height / 2);
    }

    private static List<Line> full(List<Line> lines, int height) {
        return lines.stream()
                .filter(line -> line.top() >= 0 && line.bottom() <= height)
                .collect(Collectors.toList());
    }
}
