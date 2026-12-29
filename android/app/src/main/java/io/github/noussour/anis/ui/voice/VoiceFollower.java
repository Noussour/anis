package io.github.noussour.anis.ui.voice;

import io.github.noussour.anis.domain.Band;
import io.github.noussour.anis.domain.Letters;
import io.github.noussour.anis.domain.Pause;
import io.github.noussour.anis.domain.PrayerFollower;

/**
 * Follows a voice in a known passage. It keeps the last 7 seconds of sound in memory and forgets
 * the rest. One thread uses it, except {@link #move} and {@link #look}.
 */
public final class VoiceFollower {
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
     * @param place the letter being recited, or -1 while the person is looked for
     * @param band the letters to show as recited
     * @param found false in silence and for words that are not in the passage
     * @param left the person recites verses that are not in the passage: {@code place} is now in
     *     the whole Quran
     */
    public record Answer(int place, Band band, boolean found, boolean left) {}

    private final PrayerFollower follower;
    private final Pause pause = new Pause();
    private float[] sound = new float[0];
    private int pieces;
    private int waiting;
    private boolean forgets;

    VoiceFollower(PrayerFollower follower) {
        this.follower = follower;
    }

    /** The person moved the text by hand. */
    synchronized void move(int place) {
        follower.move(place);
    }

    /**
     * The person starts anywhere, probably between these letters. What was said before does not
     * count.
     */
    synchronized void look(int from, int until) {
        forgets = true;
        follower.look(from, until);
    }

    /**
     * Adds one piece of sound. There is an answer after each half second and null in between. When
     * the piece is late, no answer is made: a slow phone never falls behind the voice.
     */
    Answer add(Recognizer recognizer, float[] piece, boolean late) {
        synchronized (this) {
            sound = forgets ? new float[0] : sound;
            forgets = false;
        }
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
        // In silence, the model can write words that nobody said.
        String heard = pause.isVoice() ? Letters.of(recognizer.write(sound)) : "";
        synchronized (this) {
            if (forgets) {
                return null; // The person moved while the model was working.
            }
            double now = pieces * Pause.PIECE_MILLIS / 1000.0;
            boolean found = follower.hear(heard, pause.isPause(), now);
            int place = follower.isLooking() ? -1 : follower.place();
            return new Answer(place, follower.band(), found, follower.hasLeft());
        }
    }
}
