package io.github.noussour.anis.domain;

import java.util.ArrayList;
import java.util.List;

/**
 * The letters of the last 8 seconds, from windows of sound that are shorter, so that an answer
 * needs less work. Each window writes its own letters again, because the last ones change when more
 * is heard. The older ones stay.
 */
public final class Transcript {
    private static final double KEPT = 8;

    /** At the start of a window, the letters are often wrong. Never a multiple of 0.02. */
    private static final double EDGE = 0.81;

    private record Heard(char letter, double time) {}

    private List<Heard> letters = new ArrayList<>();

    /**
     * Returns all the letters that are kept.
     *
     * @param written what the model wrote for a window
     * @param times when each of them was said, in seconds from the start of the window
     * @param start when the window starts, in seconds
     * @param whole nothing was said before the window, so its first letters are not cut
     */
    public String add(String[] written, float[] times, double start, boolean whole, double now) {
        double edge = whole ? start : start + EDGE;
        List<Heard> kept = new ArrayList<>();
        for (Heard heard : letters) {
            if (heard.time > now - KEPT && heard.time < edge) {
                kept.add(heard);
            }
        }
        for (int i = 0; i < written.length; i++) {
            double time = start + times[i];
            if (time >= edge) {
                for (char letter : Letters.of(written[i]).toCharArray()) {
                    kept.add(new Heard(letter, time));
                }
            }
        }
        letters = kept;
        StringBuilder text = new StringBuilder();
        for (Heard heard : kept) {
            text.append(heard.letter);
        }
        return text.toString();
    }
}
