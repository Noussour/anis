package io.github.noussour.anis.domain;

import java.time.LocalDate;

/**
 * A plan to finish a range of the Quran, as one person sees it. Verses are boundaries: 0 is before
 * the first verse. {@code groupId} is 0 for a khatma recited alone. {@code position} is the
 * furthest verse this person recited.
 */
public record Khatma(
        long id,
        String name,
        KhatmaKind kind,
        long groupId,
        String groupName,
        boolean editable,
        LocalDate firstEvening,
        int nights,
        int rakaat,
        int start,
        int target,
        Status status,
        String note,
        int position) {
    /** Order of the filter list. */
    public enum Status {
        ACTIVE,
        PAUSED,
        FINISHED
    }

    public boolean isGroup() {
        return groupId != 0;
    }

    /** Share of the verses already recited, rounded down so that 100 means finished. */
    public int percent() {
        return (int) ((position - start) * 100L / (target - start));
    }
}
