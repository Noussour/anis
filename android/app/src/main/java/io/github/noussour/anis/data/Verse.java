package io.github.noussour.anis.data;

/** One verse of the Warsh text, exactly as the source gives it. */
public record Verse(
        int id,
        int surah,
        String surahNameArabic,
        String surahNameLatin,
        int number,
        String text,
        int pageFirst,
        int pageLast) {

    /**
     * The text to give to a text engine. In seven words, the Unicode order of the marks would
     * separate a mark from its letter. An invisible joiner (U+034F) keeps the order of the source,
     * see docs/religious-content.md.
     */
    public String drawable() {
        return text.replace("\u0627\u0670\u0653", "\u0627\u0670\u034F\u0653")
                .replace("\u064F\u06E8", "\u064F\u034F\u06E8");
    }
}
