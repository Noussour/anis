package io.github.noussour.anis.domain;

/** Turns a speed into whole pixels per frame without losing the parts of a pixel. */
public final class SlowScroll {
    private static final double SLOWEST = 6;
    private static final double STEP = 4;
    private static final double MINUTE = 60e9;

    /** After a pause of the screen, the text must not jump to catch up. */
    private static final long LONGEST_FRAME = 100_000_000;

    private final double pixelsPerNano;
    private double rest;

    /** {@code speed} is from 1 to 10: 10 to 46 lines per minute. */
    public SlowScroll(int speed, int lineHeight) {
        pixelsPerNano = (SLOWEST + STEP * speed) * lineHeight / MINUTE;
    }

    public int pixels(long nanos) {
        rest += Math.min(nanos, LONGEST_FRAME) * pixelsPerNano;
        int whole = (int) rest;
        rest -= whole;
        return whole;
    }
}
