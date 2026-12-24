package io.github.noussour.anis.ui.tarawih;

import io.github.noussour.anis.domain.Follower;
import io.github.noussour.anis.domain.Letters;
import io.github.noussour.anis.domain.Passage;
import io.github.noussour.anis.domain.Pause;

/**
 * Follows a voice in a known passage. It keeps the last 7 seconds of sound in memory and forgets
 * the rest. One thread uses it, except {@link #move}.
 */
final class VoiceFollower {
    /** Samples per second of the sound it expects, in one channel. */
    static final int RATE = 16_000;

    /** Samples in one piece. */
    static final int PIECE = RATE * Pause.PIECE_MILLIS / 1000;

    private static final int WINDOW = 70 * PIECE;
    private static final int PIECES_PER_ANSWER = 5;

    /** Writes the letters of some sound. */
    interface Recognizer {
        String write(float[] sound);
    }

    /**
     * @param place the letter being recited
     * @param found false in silence and for words that are not in the passage
     */
    record Answer(int place, boolean found) {}

    private final Recognizer recognizer;
    private final Follower follower;
    private final Pause pause = new Pause();
    private float[] sound = new float[0];
    private int pieces;
    private int waiting;

    VoiceFollower(Recognizer recognizer, Passage passage, int place) {
        this.recognizer = recognizer;
        follower = new Follower(passage);
        follower.move(place);
    }

    /** The person moved the text by hand. */
    synchronized void move(int place) {
        follower.move(place);
    }

    /**
     * Adds one piece of sound. There is an answer after each half second and null in between. When
     * the piece is late, no answer is made: a slow phone never falls behind the voice.
     */
    Answer add(float[] piece, boolean late) {
        int kept = Math.min(sound.length, WINDOW - piece.length);
        float[] next = new float[kept + piece.length];
        System.arraycopy(sound, sound.length - kept, next, 0, kept);
        System.arraycopy(piece, 0, next, kept, piece.length);
        sound = next;
        pause.add(Pause.decibels(piece));
        pieces++;
        waiting++;
        if (waiting < PIECES_PER_ANSWER || late) {
            return null;
        }
        waiting = 0;
        String heard = Letters.of(recognizer.write(sound));
        synchronized (this) {
            double now = pieces * Pause.PIECE_MILLIS / 1000.0;
            boolean found = follower.hear(heard, pause.isPause(), now);
            return new Answer(follower.place(), found);
        }
    }
}
