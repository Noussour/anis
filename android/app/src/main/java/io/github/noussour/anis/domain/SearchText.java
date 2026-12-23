package io.github.noussour.anis.domain;

/**
 * Makes Arabic text comparable for search. Apply it to the query; the database already stores the
 * verse in this form. Never show its result as Quran text.
 */
public final class SearchText {
    private static final String DROPPED = "\u0621\u0622\u0623\u0625\u0627\u0671\u0640";

    private SearchText() {}

    public static String normalize(String text) {
        StringBuilder kept = new StringBuilder(text.length());
        for (int i = 0; i < text.length(); i++) {
            char c =
                    switch (text.charAt(i)) {
                        case '\u0649', '\u06d2', '\u0626' -> '\u064a';
                        case '\u0624' -> '\u0648';
                        case '\u0629' -> '\u0647';
                        default -> text.charAt(i);
                    };
            if (Character.getType(c) == Character.SPACE_SEPARATOR) {
                kept.append(' ');
            } else if (c >= '\u0621' && c <= '\u064a' && DROPPED.indexOf(c) < 0) {
                kept.append(c);
            }
        }
        return kept.toString().trim().replaceAll(" +", " ");
    }
}
