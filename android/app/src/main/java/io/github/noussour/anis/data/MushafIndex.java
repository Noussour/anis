package io.github.noussour.anis.data;

import io.github.noussour.anis.domain.KhatmaForm;
import io.github.noussour.anis.domain.Night;
import io.github.noussour.anis.domain.SearchText;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Surahs and pages in memory, so that a screen can name any verse without a query. */
public final class MushafIndex {
    /**
     * A name or a number, then the digits of any language. Android refuses UNICODE_CHARACTER_CLASS.
     */
    private static final Pattern NUMBERED_VERSE =
            Pattern.compile("(.*[^\\s\\p{Z}:])[\\s\\p{Z}:]+(\\p{Nd}+)");

    /** The word "surah" as the search text writes it, often typed before the name. */
    private static final String SURAH_WORD = SearchText.normalize("سورة") + " ";

    private final List<Surah> surahs;
    private final int[] pageFirst;
    private final int[] pageLast;

    MushafIndex(List<Surah> surahs, int[] pageFirst, int[] pageLast) {
        this.surahs = List.copyOf(surahs);
        this.pageFirst = pageFirst;
        this.pageLast = pageLast;
    }

    public List<Surah> surahs() {
        return surahs;
    }

    public int verses() {
        return pageLast.length;
    }

    public int pages() {
        return pageLast[pageLast.length - 1];
    }

    /** Surahs whose Arabic or Latin name contains the text, or whose number it is. */
    public List<Surah> search(String text) {
        String arabic = SearchText.normalize(text);
        if (arabic.startsWith(SURAH_WORD)) {
            arabic = arabic.substring(SURAH_WORD.length());
        }
        String latin = latin(text);
        List<Surah> found = new ArrayList<>();
        for (Surah surah : surahs) {
            boolean named =
                    (!arabic.isEmpty() && SearchText.normalize(surah.nameArabic()).contains(arabic))
                            || (!latin.isEmpty() && latin(surah.nameLatin()).contains(latin));
            if (named || KhatmaForm.number(text) == surah.number()) {
                found.add(surah);
            }
        }
        return found;
    }

    /** The verse written as "2:255" or as the name of a surah and a number, or 0. */
    public int verseAt(String text) {
        Matcher parts = NUMBERED_VERSE.matcher(text.trim());
        if (!parts.matches()) {
            return 0;
        }
        int number = KhatmaForm.number(parts.group(2));
        for (Surah surah : search(parts.group(1))) {
            if (surah.endOf(number) > 0) {
                return surah.endOf(number);
            }
        }
        return 0;
    }

    /** Letters a to z only, so that "al baqarah" finds a name written with marks and a dash. */
    private static String latin(String text) {
        return Normalizer.normalize(text, Normalizer.Form.NFD)
                .toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z]", "");
    }

    /** The surah that holds this verse. */
    public Surah surahOf(int verse) {
        if (verse < 1 || verse > verses()) {
            throw new IllegalArgumentException("no verse " + verse);
        }
        int low = 0;
        int high = surahs.size() - 1;
        while (low < high) {
            int middle = (low + high + 1) / 2;
            if (surahs.get(middle).firstVerse() <= verse) {
                low = middle;
            } else {
                high = middle - 1;
            }
        }
        return surahs.get(low);
    }

    /**
     * The surah that these verses fill, or null. Al-Fatiha never counts, because it belongs to
     * every rak'a.
     */
    public Surah surahFilling(Night.Part verses) {
        for (Surah surah : surahs.subList(1, surahs.size())) {
            if (surah.part().equals(verses)) {
                return surah;
            }
        }
        return null;
    }

    /** Number of this verse in its surah. */
    public int numberOf(int verse) {
        return verse - surahOf(verse).start();
    }

    /**
     * The verses that hold the words said before a recitation, An-Nahl 98 and An-Naml 30. Hearing
     * these words does not mean that the person recites these verses.
     */
    public List<Integer> saidBeforeReciting() {
        return List.of(surahs.get(15).endOf(98), surahs.get(26).endOf(30));
    }

    /**
     * Verses that are recited in prayer without being the ones that the person chose: Al-Fatiha,
     * and the two above.
     */
    public List<Integer> saidInPrayer() {
        List<Integer> verses = new ArrayList<>(saidBeforeReciting());
        for (int verse = 1; verse <= surahs.get(0).end(); verse++) {
            verses.add(verse);
        }
        return verses;
    }

    public int firstPageOf(int verse) {
        return pageFirst[verse - 1];
    }

    public int lastPageOf(int verse) {
        return pageLast[verse - 1];
    }
}
