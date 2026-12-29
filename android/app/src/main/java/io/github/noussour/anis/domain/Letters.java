package io.github.noussour.anis.domain;

/**
 * The letters of a verse as the speech model writes them: no marks, no numbers, one form for each
 * letter. Only for comparing. The text on the screen is never made from them.
 */
public final class Letters {
    private static final String KEPT = "ءابتثجحخدذرزسشصضطظعغفقكلمنهوي";
    private static final String FROM = "أإآٱٲٳىئےیؤةک";
    private static final String TO = "ااااااييييوهك";

    private Letters() {}

    public static String of(CharSequence text) {
        StringBuilder letters = new StringBuilder(text.length());
        for (int i = 0; i < text.length(); i++) {
            char letter = text.charAt(i);
            int form = FROM.indexOf(letter);
            if (form >= 0) {
                letter = TO.charAt(form);
            }
            if (KEPT.indexOf(letter) >= 0) {
                letters.append(letter);
            }
        }
        return letters.toString();
    }

    /**
     * The letters, with one space between the words. A word without letters, like a number, does
     * not count.
     */
    public static String words(String text) {
        StringBuilder words = new StringBuilder(text.length());
        for (String word : text.split(" ")) {
            String letters = of(word);
            if (!letters.isEmpty()) {
                words.append(words.length() == 0 ? "" : " ").append(letters);
            }
        }
        return words.toString();
    }
}
