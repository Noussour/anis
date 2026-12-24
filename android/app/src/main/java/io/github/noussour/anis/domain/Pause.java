package io.github.noussour.anis.domain;

import java.util.Arrays;

/**
 * Says whether the voice pauses: the last 0.3 seconds are much softer than the loud parts of the
 * last 7. It never looks at words.
 */
public final class Pause {
    /** Length of one piece of sound. */
    public static final int PIECE_MILLIS = 100;

    private static final int PIECES = 70;
    private static final int RECENT = 3;
    private static final double SOFTER = 12;

    private final double[] levels = new double[PIECES];
    private int count;

    public void add(double decibels) {
        if (count == PIECES) {
            System.arraycopy(levels, 1, levels, 0, PIECES - 1);
            count--;
        }
        levels[count++] = decibels;
    }

    public boolean isPause() {
        if (count == 0) {
            return true;
        }
        double loudest = -Double.MAX_VALUE;
        for (int i = Math.max(0, count - RECENT); i < count; i++) {
            loudest = Math.max(loudest, levels[i]);
        }
        double[] ordered = Arrays.copyOf(levels, count);
        Arrays.sort(ordered);
        return loudest < ordered[(count - 1) * 4 / 5] - SOFTER;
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
