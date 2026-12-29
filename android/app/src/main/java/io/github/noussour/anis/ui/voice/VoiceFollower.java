package io.github.noussour.anis.ui.voice;

import io.github.noussour.anis.domain.Band;
import io.github.noussour.anis.domain.Pause;
import io.github.noussour.anis.domain.PrayerFollower;
import io.github.noussour.anis.domain.Transcript;

/**
 * Follows a voice in a known passage. It keeps the last 4 seconds of sound in memory, and the
 * letters of the last 8. One thread uses it, except {@link #move} and {@link #look}.
 */
public final class VoiceFollower {
    /** Samples per second of the sound it expects, in one channel. */
    static final int RATE = 16_000;

    /** Samples in one piece. */
    static final int PIECE = RATE * Pause.PIECE_MILLIS / 1000;

    private static final int WINDOW = 40 * PIECE;
    private static final int PIECES_PER_ANSWER = 2;

    /**
     * What the model wrote, and when each part was said, in seconds from the start of the sound.
     */
    record Written(String[] parts, float[] times) {}

    /** Writes the letters of some sound. */
    interface Recognizer {
        Written write(float[] sound);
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
    private Transcript transcript = new Transcript();
    private float[] sound = new float[0];
    private int pieces;
    private int waiting;
    private boolean forgets;

    VoiceFollower(PrayerFollower follower) {
        this.follower = follower;
    }

    /** The person moved the text by hand. What was said before does not count. */
    synchronized void move(int place) {
        forgets = true;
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
     * Adds one piece of sound. There is an answer after each 0.2 seconds and null in between. When
     * the piece is late, no answer is made: a slow phone never falls behind the voice.
     */
    Answer add(Recognizer recognizer, float[] piece, boolean late) {
        synchronized (this) {
            if (forgets) {
                sound = new float[0];
                transcript = new Transcript();
                forgets = false;
            }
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
        String heard = "";
        double now = pieces * Pause.PIECE_MILLIS / 1000.0;
        if (pause.isVoice()) {
            Written written = recognizer.write(sound);
            double start = now - sound.length / (double) RATE;
            // The first window is not cut, so its first letters are right.
            boolean whole = sound.length < WINDOW;
            heard = transcript.add(written.parts(), written.times(), start, whole, now);
        }
        synchronized (this) {
            if (forgets) {
                return null; // The person moved while the model was working.
            }
            boolean found = follower.hear(heard, pause.isPause(), now);
            int place = follower.isLooking() ? -1 : follower.place();
            return new Answer(place, follower.band(), found, follower.hasLeft());
        }
    }
}
