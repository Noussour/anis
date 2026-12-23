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
        int pageLast) {}
