package io.github.noussour.anis.domain;

/**
 * How fast the text goes on without the microphone (FR-053). The speed is from 1 to 10: 110 to 380
 * letters per minute. 67 reciters of Warsh take 114 to 300, see docs/voice-following.md.
 */
public final class Pace {
    /** After a pause of the screen, the text must not jump to catch up. */
    private static final double LONGEST_STEP = 0.5;

    private final double lettersPerSecond;

    public Pace(int speed) {
        lettersPerSecond = (80 + 30 * speed) / 60.0;
    }

    public double letters(double seconds) {
        return Math.min(Math.max(seconds, 0), LONGEST_STEP) * lettersPerSecond;
    }
}
