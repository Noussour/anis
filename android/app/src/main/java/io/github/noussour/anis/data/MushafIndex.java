package io.github.noussour.anis.data;

import java.util.List;

/** Surahs and pages in memory, so that a screen can name any verse without a query. */
public final class MushafIndex {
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
