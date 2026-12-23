package io.github.noussour.anis.data;

import io.github.noussour.anis.domain.SearchText;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Surahs and pages in memory, so that a screen can name any verse without a query. */
public final class MushafIndex {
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
            if (named || text.trim().equals(String.valueOf(surah.number()))) {
                found.add(surah);
            }
        }
        return found;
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

    /** Number of this verse in its surah. */
    public int numberOf(int verse) {
        return verse - surahOf(verse).start();
    }

    public int firstPageOf(int verse) {
        return pageFirst[verse - 1];
    }

    public int lastPageOf(int verse) {
        return pageLast[verse - 1];
    }
}
