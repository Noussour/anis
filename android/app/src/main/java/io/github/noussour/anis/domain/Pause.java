package io.github.noussour.anis.domain;

import java.util.Arrays;

/**
 * Says from the loudness alone whether somebody speaks, and whether the voice pauses. It never
 * looks at words.
 */
public final class Pause {
    /** Length of one piece of sound. */
    public static final int PIECE_MILLIS = 100;

    private static final int PIECES = 70;
    private static final int RECENT = 3;
    private static final double SOFTER = 12;
    private static final int ROOM = 300;
    private static final int SPOKEN = 15;
    private static final double LOUDER = 6;

    private final double[] levels = new double[ROOM];
    private int count;

    public void add(double decibels) {
        if (count == ROOM) {
            System.arraycopy(levels, 1, levels, 0, ROOM - 1);
            count--;
        }
        levels[count++] = decibels;
    }

    /** The last 0.3 seconds are much softer than the loud parts of the last 7. */
    public boolean isPause() {
        double[] ordered = ordered(PIECES);
        return count == 0 || loudest(RECENT) < ordered[(ordered.length - 1) * 4 / 5] - SOFTER;
    }

    /**
     * Something in the last 1.5 seconds was louder than the room, which is the softest tenth of the
     * last 30 seconds. Without it, what the model writes was said by nobody: in silence it can
     * invent whole sentences.
     */
    public boolean isVoice() {
        return count > 0 && loudest(SPOKEN) >= ordered(ROOM)[(count - 1) / 10] + LOUDER;
    }

    private double loudest(int pieces) {
        double loudest = -Double.MAX_VALUE;
        for (int i = Math.max(0, count - pieces); i < count; i++) {
            loudest = Math.max(loudest, levels[i]);
        }
        return loudest;
    }

    private double[] ordered(int pieces) {
        double[] ordered = Arrays.copyOfRange(levels, Math.max(0, count - pieces), count);
        Arrays.sort(ordered);
        return ordered;
    }

    /** Loudness of samples between -1 and 1. 0 is the loudest, and complete silence is -90. */
    public static double decibels(float[] samples) {
        double energy = 0;
        for (float sample : samples) {
            energy += (double) sample * sample;
        }
        double mean = samples.length == 0 ? 0 : energy / samples.length;
        return Math.max(10 * Math.log10(Math.max(mean, 1e-18)), -90);
    }
}
