package io.github.noussour.anis.ui.quran;

import static org.junit.Assert.assertEquals;

import android.graphics.Typeface;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import io.github.noussour.anis.data.MushafIndex;
import io.github.noussour.anis.data.QuranDatabase;
import io.github.noussour.anis.data.Surah;
import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public class ReaderAdapterTest {
    /** FR-041: the place saved is the place shown again, for every verse of the mushaf. */
    @Test
    public void everyVerseHasItsRow() throws Exception {
        QuranDatabase quran = new QuranDatabase(ApplicationProvider.getApplicationContext());
        MushafIndex index = quran.index();
        ReaderAdapter adapter =
                new ReaderAdapter(quran.between(0, index.verses()), index, Typeface.DEFAULT, 28);
        assertEquals(6214 + 114, adapter.getCount());
        int titles = 0;
        for (int row = 0; row < adapter.getCount(); row++) {
            titles += adapter.getItemViewType(row) == 0 ? 1 : 0;
        }
        assertEquals(114, titles);
        for (int verse = 1; verse <= index.verses(); verse++) {
            assertEquals(verse, adapter.verseAt(adapter.positionOf(verse)));
        }
        Surah last = index.surahs().get(113);
        assertEquals(last.end(), adapter.verseAt(adapter.getCount() - 1));
    }
}
