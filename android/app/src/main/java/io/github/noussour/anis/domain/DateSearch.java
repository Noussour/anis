package io.github.noussour.anis.domain;

import java.text.Normalizer;
import java.util.List;
import java.util.Locale;

/** Understands a date typed in a search field, such as 8/2/2027, 02/2027, "8 February" or 2027. */
public final class DateSearch {
    /** Names used in Algeria, in the other Arab countries, in English and in French. */
    private static final List<List<String>> MONTHS =
            List.of(
                    List.of("جانفي", "يناير", "january", "janvier"),
                    List.of("فيفري", "فبراير", "february", "fevrier"),
                    List.of("مارس", "march", "mars"),
                    List.of("أفريل", "أبريل", "april", "avril"),
                    List.of("ماي", "مايو", "may", "mai"),
                    List.of("جوان", "يونيو", "june", "juin"),
                    List.of("جويلية", "يوليو", "july", "juillet"),
                    List.of("أوت", "أغسطس", "august", "aout"),
                    List.of("سبتمبر", "september", "septembre"),
                    List.of("أكتوبر", "october", "octobre"),
                    List.of("نوفمبر", "november", "novembre"),
                    List.of("ديسمبر", "december", "decembre"));

    private static final int SHORTEST_NAME = 3;

    private DateSearch() {}

    /** A LIKE pattern for a date stored as 2027-02-08, or null when the text is not a date. */
    public static String pattern(String text) {
        String[] parts = text.trim().split("[\\s/.\\-،,]+");
        if (parts.length > 3) {
            return null;
        }
        int day = 0;
        int month = 0;
        int year = 0;
        int[] small = new int[3];
        int count = 0;
        for (String part : parts) {
            int number = KhatmaForm.number(part);
            if (number >= 1000 && number <= 9999 && year == 0) {
                year = number;
            } else if (number > 0 && number <= 31) {
                small[count++] = number;
            } else if (number < 0 && month == 0 && monthOf(part) > 0) {
                month = monthOf(part);
            } else {
                return null;
            }
        }
        boolean yearFirst = KhatmaForm.number(parts[0]) >= 1000;
        if (month > 0 && count == 1) {
            day = small[0];
        } else if (month == 0 && count == 2) {
            day = yearFirst ? small[1] : small[0];
            month = yearFirst ? small[0] : small[1];
        } else if (month == 0 && count == 1 && year > 0) {
            month = small[0];
        } else if (count > 0) {
            return null;
        }
        if (month > 12) {
            return null;
        }
        return (year == 0 ? "____" : String.valueOf(year)) + "-" + two(month) + "-" + two(day);
    }

    private static String two(int value) {
        return value == 0 ? "__" : String.format(Locale.ROOT, "%02d", value);
    }

    private static int monthOf(String word) {
        String latin =
                Normalizer.normalize(word, Normalizer.Form.NFD)
                        .replaceAll("\\p{Mn}", "")
                        .toLowerCase(Locale.ROOT);
        String arabic = SearchText.normalize(word);
        for (int i = 0; i < MONTHS.size(); i++) {
            for (String name : MONTHS.get(i)) {
                boolean same =
                        SearchText.normalize(name).equals(arabic) && !arabic.isEmpty()
                                || latin.length() >= SHORTEST_NAME && name.startsWith(latin);
                if (same) {
                    return i + 1;
                }
            }
        }
        return 0;
    }
}
