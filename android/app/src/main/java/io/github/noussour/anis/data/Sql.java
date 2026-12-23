package io.github.noussour.anis.data;

/** Values for the question marks of a query. */
final class Sql {
    private Sql() {}

    static String[] arguments(Object... values) {
        String[] texts = new String[values.length];
        for (int i = 0; i < values.length; i++) {
            texts[i] = String.valueOf(values[i]);
        }
        return texts;
    }

    /** A LIKE pattern that finds the text anywhere. Use it with {@code ESCAPE '\'}. */
    static String contains(String text) {
        return "%" + text.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%";
    }
}
