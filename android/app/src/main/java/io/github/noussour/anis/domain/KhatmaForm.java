package io.github.noussour.anis.domain;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/** Rules of the khatma form. The same limits are constraints of the database. */
public final class KhatmaForm {
    private static final int MAX_RAKAAT = 40;

    public enum Field {
        NAME,
        GROUP,
        NIGHTS,
        RAKAAT,
        RANGE
    }

    private KhatmaForm() {}

    /**
     * @param needsGroup the person chose a group khatma
     * @param logs nights already recited, empty for a new khatma
     * @param savedNights the number of nights before the change, 0 for a new khatma. It stays
     *     allowed when a night of the reserve was recited after them
     */
    public static Map<Field, Problem> check(
            KhatmaDraft draft, boolean needsGroup, List<NightLog> logs, int savedNights) {
        Map<Field, Problem> problems = new EnumMap<>(Field.class);
        Problem badName = AccountForm.checkName(draft.name());
        if (badName != null) {
            problems.put(Field.NAME, badName);
        }
        if (needsGroup && draft.groupId() == 0) {
            problems.put(Field.GROUP, Problem.NO_GROUP);
        }
        int lastNight = 0;
        int position = draft.start();
        for (NightLog log : logs) {
            lastNight = Math.max(lastNight, log.night());
            position = Math.max(position, log.end());
        }
        if (draft.nights() < 1 || draft.nights() > draft.kind().mostNights()) {
            problems.put(Field.NIGHTS, Problem.BAD_NIGHTS);
        } else if (draft.nights() < lastNight && draft.nights() != savedNights) {
            problems.put(Field.NIGHTS, Problem.NIGHTS_ALREADY_RECITED);
        }
        if (!isRakaat(draft.kind(), draft.rakaat())) {
            problems.put(Field.RAKAAT, Problem.BAD_RAKAAT);
        }
        if (draft.target() <= draft.start()) {
            problems.put(Field.RANGE, Problem.EMPTY_RANGE);
        } else if (draft.target() < position) {
            problems.put(Field.RANGE, Problem.RANGE_ALREADY_RECITED);
        }
        return problems;
    }

    private static boolean isRakaat(KhatmaKind kind, int rakaat) {
        return kind == KhatmaKind.DAILY
                ? rakaat == kind.defaultRakaat()
                : rakaat >= 2 && rakaat <= MAX_RAKAAT && rakaat % 2 == 0;
    }

    /** Returns -1 when the text is not a whole number. Accepts Arabic and Western digits. */
    public static int number(String text) {
        try {
            return Integer.parseInt(text.trim());
        } catch (NumberFormatException e) {
            return -1;
        }
    }
}
