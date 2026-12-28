package io.github.noussour.anis.domain;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * One planned night: the verses after {@code start} up to {@code end}, cut into one part per rak'a.
 *
 * @param rakaaStarts where each rak'a starts, when the person chose its verses. Null in a plan,
 *     where each one goes on from the one before. Empty when nothing was chosen: the voice says
 *     where the person is in the Quran.
 */
public record Night(int start, int end, List<Integer> rakaaEnds, List<Integer> rakaaStarts) {
    /** The verses after {@code start} up to {@code end}. */
    public record Part(int start, int end) {}

    public Night {
        rakaaEnds = List.copyOf(rakaaEnds);
        rakaaStarts = rakaaStarts == null ? null : List.copyOf(rakaaStarts);
    }

    public Night(int start, int end, List<Integer> rakaaEnds) {
        this(start, end, rakaaEnds, null);
    }

    /**
     * A prayer outside a khatma, with the verses of each rak'a in any order. {@code verses} are all
     * the ones of the Quran.
     */
    public static Night chosen(List<Part> rakaat, int verses) {
        if (rakaat.isEmpty()) {
            return new Night(0, verses, List.of(verses), List.of());
        }
        return new Night(
                rakaat.get(0).start(),
                rakaat.get(rakaat.size() - 1).end(),
                rakaat.stream().map(Part::end).collect(Collectors.toList()),
                rakaat.stream().map(Part::start).collect(Collectors.toList()));
    }

    /** The verses of each rak'a. */
    public List<Part> parts() {
        List<Part> parts = new ArrayList<>();
        int from = start;
        for (int i = 0; i < rakaaEnds.size(); i++) {
            int first = isChosen() && !isAnywhere() ? rakaaStarts.get(i) : from;
            parts.add(new Part(first, rakaaEnds.get(i)));
            from = rakaaEnds.get(i);
        }
        return parts;
    }

    /** A prayer outside a khatma. */
    public boolean isChosen() {
        return rakaaStarts != null;
    }

    /** The whole Quran, where the voice finds the person. */
    public boolean isAnywhere() {
        return isChosen() && rakaaStarts.isEmpty();
    }

    /** With more nights than verses, some nights have nothing. */
    public boolean isEmpty() {
        return !isChosen() && start == end;
    }
}
