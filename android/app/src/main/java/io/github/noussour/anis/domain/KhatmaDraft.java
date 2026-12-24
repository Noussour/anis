package io.github.noussour.anis.domain;

import java.time.LocalDate;

/** The values a person chooses for a khatma. {@code groupId} is 0 for a khatma recited alone. */
public record KhatmaDraft(
        String name,
        KhatmaKind kind,
        long groupId,
        LocalDate firstEvening,
        int nights,
        int rakaat,
        int start,
        int target,
        String note) {}
