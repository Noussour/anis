package io.github.noussour.anis.domain;

import java.time.Duration;
import java.time.Instant;

/**
 * A prayer, or a part of a daily khatma, that was started and is not confirmed yet. {@code userId}
 * and {@code khatmaId} are 0 for the example plan of a guest, and for verses that the person chose.
 *
 * @param row first visible row of the text
 * @param rakaat rak'at probably finished
 * @param seen last time the text was on the screen
 */
public record PrayerDraft(
        long userId,
        long khatmaId,
        int night,
        Night verses,
        int row,
        int rakaat,
        Instant started,
        Instant seen) {
    public PrayerDraft at(int newRow, int newRakaat, Instant now) {
        return new PrayerDraft(userId, khatmaId, night, verses, newRow, newRakaat, started, now);
    }

    public PrayerDraft startedAt(Instant now) {
        return new PrayerDraft(userId, khatmaId, night, verses, 0, 0, now, now);
    }

    /**
     * Tarawih has two rak'at at least, and a day of reading is one part. Verses that a person chose
     * are for a prayer.
     */
    public KhatmaKind kind() {
        return verses.rakaaEnds().size() == 1 && !verses.isChosen()
                ? KhatmaKind.DAILY
                : KhatmaKind.TARAWIH;
    }

    /**
     * Where a day of reading probably stopped: its end, or the verse before the first one on the
     * screen. It is an estimate, so the person confirms it.
     */
    public int readUntil() {
        return rakaat > 0 ? verses.end() : Math.min(verses.start() + row, verses.end());
    }

    public boolean isExample() {
        return khatmaId == 0;
    }

    /** Inside the limits of the form, even when the clock of the phone was changed meanwhile. */
    public int minutes() {
        long minutes = Duration.between(started, seen).toMinutes();
        return (int) Math.max(0, Math.min(minutes, NightForm.MAX_MINUTES));
    }
}
