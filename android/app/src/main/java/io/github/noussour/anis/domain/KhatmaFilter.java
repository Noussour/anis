package io.github.noussour.anis.domain;

import java.time.LocalDate;

/** What the khatma list shows, and in which order. Null means "any". Every condition applies. */
public record KhatmaFilter(
        String text,
        Boolean inGroup,
        Khatma.Status status,
        LocalDate from,
        LocalDate to,
        Sort sort,
        boolean descending) {
    /** Order of the sort list. */
    public enum Sort {
        START_DATE,
        NAME,
        PROGRESS
    }

    public static final KhatmaFilter ALL =
            new KhatmaFilter("", null, null, null, null, Sort.START_DATE, true);

    public boolean isActive() {
        return !text.trim().isEmpty()
                || inGroup != null
                || status != null
                || from != null
                || to != null;
    }
}
