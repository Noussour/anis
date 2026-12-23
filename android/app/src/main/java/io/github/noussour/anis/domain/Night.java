package io.github.noussour.anis.domain;

import java.util.List;

/**
 * One planned night: the verses after {@code start} up to {@code end}, cut into one part per rak'a.
 */
public record Night(int start, int end, List<Integer> rakaaEnds) {
    public Night {
        rakaaEnds = List.copyOf(rakaaEnds);
    }
}
