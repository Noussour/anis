package io.github.noussour.anis.domain;

/**
 * Says whether someone is speaking, from the loudness of short pieces of sound. It learns the noise
 * of the room, such as a fan, and never looks at words. The numbers are starting points, to adjust
 * on real phones.
 */
public final class VoiceActivity {
    public static final int FRAME_MILLIS = 100;

    /** A voice is at least this much louder than the room, in decibels. */
    private static final double MARGIN = 8;

    /** A cough or a door is shorter than this. */
    private static final int FRAMES_TO_START = 3;

    /** A breath between two verses is shorter than this. */
    private static final int FRAMES_TO_STOP = 15;

    /** The room is learned quickly when it gets quieter and slowly when it gets louder. */
    private static final double RISE_PER_FRAME = 0.02;

    private double room = Double.NaN;
    private int loud;
    private int quiet;
    private boolean speaking;

    /** Adds one piece of sound and returns true while a voice is heard. */
    public boolean add(double decibels) {
        if (Double.isNaN(room) || decibels < room) {
            room = decibels;
        } else {
            room += RISE_PER_FRAME;
        }
        if (decibels > room + MARGIN) {
            loud++;
            quiet = 0;
        } else {
            quiet++;
            loud = 0;
        }
        if (loud >= FRAMES_TO_START) {
            speaking = true;
        } else if (quiet >= FRAMES_TO_STOP) {
            speaking = false;
        }
        return speaking;
    }

    /** Loudness of 16-bit samples. 0 is the loudest, and complete silence is -90. */
    public static double decibels(short[] samples, int count) {
        double sum = 0;
        for (int i = 0; i < count; i++) {
            sum += (double) samples[i] * samples[i];
        }
        double level = count == 0 ? 0 : Math.sqrt(sum / count) / Short.MAX_VALUE;
        return Math.max(20 * Math.log10(Math.max(level, 1e-9)), -90);
    }
}
