package io.github.noussour.anis.domain;

import java.time.Duration;
import java.time.Instant;

/**
 * A prayer that was started and is not confirmed yet. {@code userId} and {@code khatmaId} are 0 for
 * the example plan of a guest.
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

    public boolean isExample() {
        return khatmaId == 0;
    }

    /** Inside the limits of the form, even when the clock of the phone was changed meanwhile. */
    public int minutes() {
        long minutes = Duration.between(started, seen).toMinutes();
        return (int) Math.max(0, Math.min(minutes, NightForm.MAX_MINUTES));
    }
}
