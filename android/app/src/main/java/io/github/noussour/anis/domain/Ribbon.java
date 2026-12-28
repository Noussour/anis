package io.github.noussour.anis.domain;

/** The ribbon of the mushaf: the one verse where the person stopped reading (FR-041). */
public final class Ribbon {
    /**
     * How long new verses must stay on the screen before the ribbon follows. Looking for something
     * is faster than reading.
     */
    public static final int REST_MILLIS = 5000;

    private Ribbon() {}

    /**
     * Where the ribbon goes when the verses from {@code from} to {@code to} were on the screen, and
     * now {@code first} is the first one. It follows someone who reads on from it, and never
     * someone who looks at another place.
     */
    public static int next(int ribbon, int from, int to, int first) {
        boolean readsOn = from <= ribbon && ribbon <= to && first > ribbon && first <= to + 1;
        return readsOn ? first : ribbon;
    }
}
