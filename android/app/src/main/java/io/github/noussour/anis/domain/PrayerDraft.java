package io.github.noussour.anis.domain;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * A prayer, or a part of a daily khatma, that was started and is not confirmed yet. {@code userId}
 * and {@code khatmaId} are 0 for the example plan of a guest, and for verses that the person chose.
 *
 * @param row first visible row of the text
 * @param rakaat rak'at probably finished
 * @param seen last time the text was on the screen
 * @param heard verses recited in an everyday prayer, once the person left the ones proposed for it,
 *     or null before
 */
public record PrayerDraft(
        long userId,
        long khatmaId,
        int night,
        Night verses,
        int row,
        int rakaat,
        Instant started,
        Instant seen,
        List<Integer> heard) {
    public PrayerDraft {
        heard = heard == null ? null : List.copyOf(heard);
    }

    /** A prayer that starts now. */
    public PrayerDraft(long userId, long khatmaId, int night, Night verses, Instant now) {
        this(userId, khatmaId, night, verses, 0, 0, now, now, null);
    }

    public PrayerDraft at(int newRow, int newRakaat, Instant now) {
        List<Integer> verse = heard;
        if (heard != null && (heard.isEmpty() || heard.get(heard.size() - 1) != newRow + 1)) {
            verse = new ArrayList<>(heard);
            verse.add(newRow + 1);
        }
        return new PrayerDraft(
                userId, khatmaId, night, verses, newRow, newRakaat, started, now, verse);
    }

    public PrayerDraft startedAt(Instant now) {
        return new PrayerDraft(userId, khatmaId, night, verses, now);
    }

    /**
     * The person recites other verses than the proposed ones, at this one. The text is now the
     * whole Quran, where the voice finds them. The proposed verses before the last place were
     * recited.
     */
    public PrayerDraft leftAt(int verse, int allVerses) {
        List<Integer> recited = new ArrayList<>();
        for (PrayerText.Row line : new PrayerText(verses).rows().subList(0, row)) {
            if (!line.isMark()) {
                recited.add(line.verse());
            }
        }
        Night everywhere = Night.chosen(List.of(), allVerses);
        return new PrayerDraft(
                userId, khatmaId, night, everywhere, verse - 1, 0, started, seen, recited);
    }

    /** Verses were proposed for this prayer. It always follows the voice. */
    public boolean isEveryday() {
        return heard != null || verses.isChosen() && !verses.isAnywhere();
    }

    /** Whether at least half of these verses was recited, after the person left the others. */
    public boolean hasHeard(int start, int end) {
        long count =
                heard == null
                        ? 0
                        : heard.stream().distinct().filter(v -> v > start && v <= end).count();
        return 2 * count >= end - start;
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
