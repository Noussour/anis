package io.github.noussour.anis.ui.tarawih;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.view.ContextThemeWrapper;
import android.view.View;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import io.github.noussour.anis.App;
import io.github.noussour.anis.R;
import io.github.noussour.anis.data.Settings;
import io.github.noussour.anis.data.Verse;
import io.github.noussour.anis.domain.Letters;
import io.github.noussour.anis.domain.Night;
import io.github.noussour.anis.domain.Passage;
import io.github.noussour.anis.domain.PrayerText;
import io.github.noussour.anis.ui.quran.QuranFont;
import java.util.List;
import java.util.stream.Collectors;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

/** Every word of the prayer is on one page, whole and in its order. */
@RunWith(AndroidJUnit4.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 37, qualifiers = "w360dp-h640dp-xhdpi")
public class PrayerPagesTest {
    private static final int WIDTH = 720;
    private static final int HEIGHT = 1100;
    private static final int[] SIZES = {
        Settings.TARAWIH_SIZE_MIN, Settings.TARAWIH_SIZE_PER_METRE, 130, Settings.TARAWIH_SIZE_MAX
    };

    private App app;

    @Before
    public void setUp() {
        app = ApplicationProvider.getApplicationContext();
    }

    /** Also at the end of the mushaf, where short surahs follow each other. */
    @Test
    public void showsEveryWordOnceAndWhole() throws Exception {
        for (Night night : List.of(new Night(100, 180, List.of(140, 180)), lastPages())) {
            for (int size : SIZES) {
                checkWords(night, size);
            }
        }
    }

    private void checkWords(Night night, int size) throws Exception {
        List<Verse> verses = app.quran().between(night.start(), night.end());
        PrayerPages pages = pages(night, verses, size);
        StringBuilder shown = new StringBuilder();
        int end = 0;
        for (int i = 0; i < pages.count(); i++) {
            PrayerPages.Page page = pages.page(i);
            for (int part = 0; part < page.parts().size(); part++) {
                assertEquals("nothing between two parts", end, page.startOf(part));
                end = page.endOf(part);
                // The name of a surah can fill a small screen alone.
                assertTrue(end == page.startOf(part) || page.partAt(end - 1) == part);
                for (PrayerPages.Line line : page.linesOf(part)) {
                    if (line.letters() != null) {
                        assertEquals("one line", 1, line.letters().getLineCount());
                        assertTrue(line.letters().getLineMax(0) <= line.letters().getWidth() + 1);
                        shown.append(line.letters().getText()).append(' ');
                    }
                }
            }
        }
        assertEquals(
                "at " + size,
                verses.stream()
                        .map(verse -> verse.drawable().strip())
                        .collect(Collectors.joining(" ")),
                shown.toString().trim());
    }

    /** The first words of the next page are really its first words. */
    @Test
    public void announcesTheNextPage() throws Exception {
        Night night = new Night(100, 180, List.of(140, 180));
        List<Verse> verses = app.quran().between(night.start(), night.end());
        for (int size : SIZES) {
            PrayerPages pages = pages(night, verses, size);
            int seen = 0;
            for (int i = 0; i < pages.count(); i++) {
                PrayerPages.Page page = pages.page(i);
                for (int part = 0; part < page.parts().size(); part++) {
                    var reminder = pages.reminder(page, part);
                    if (reminder == null) {
                        continue;
                    }
                    seen++;
                    boolean inside = part + 1 < page.parts().size();
                    PrayerPages.Page nextPage = inside ? page : pages.page(i + 1);
                    String next =
                            nextPage.linesOf(inside ? part + 1 : 0).stream()
                                    .filter(line -> line.letters() != null)
                                    .map(line -> line.letters().getText())
                                    .collect(Collectors.joining(" "));
                    // A small screen can have less words than the reminder.
                    String words = reminder.getText().toString();
                    String shared = next.length() < words.length() ? next : words;
                    assertTrue(next, words.startsWith(shared) && next.contains(shared));
                    assertTrue(Letters.of(next).startsWith(Letters.of(shared)));
                }
            }
            assertTrue(seen > 0);
        }
    }

    /** What the text engine draws is inside the screen, also the tails and the highest signs. */
    @Test
    public void cutsNoPartOfALetter() throws Exception {
        Night night = new Night(100, 180, List.of(140, 180));
        List<Verse> verses = app.quran().between(night.start(), night.end());
        for (int size : SIZES) {
            PrayerPages pages = pages(night, verses, size);
            for (int i = 0; i < pages.count(); i++) {
                PrayerPages.Page page = pages.page(i);
                for (int part = 0; part < page.parts().size(); part += 3) {
                    PrayerPageView view =
                            new PrayerPageView(
                                    new ContextThemeWrapper(app, R.style.Theme_Anis_Prayer),
                                    pages,
                                    page,
                                    part);
                    view.measure(
                            View.MeasureSpec.makeMeasureSpec(WIDTH, View.MeasureSpec.EXACTLY),
                            View.MeasureSpec.makeMeasureSpec(HEIGHT, View.MeasureSpec.EXACTLY));
                    view.layout(0, 0, WIDTH, HEIGHT);
                    assertEquals(
                            "page " + page.page().number() + " part " + part + " at " + size,
                            0,
                            inkOutside(view));
                }
            }
        }
    }

    /** Points drawn beside, above or below the screen. */
    private static int inkOutside(View view) {
        int side = 100;
        Bitmap bitmap =
                Bitmap.createBitmap(WIDTH + 2 * side, HEIGHT + 2 * side, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        canvas.translate(side, side);
        view.draw(canvas);
        int[] pixels = new int[bitmap.getWidth() * bitmap.getHeight()];
        bitmap.getPixels(pixels, 0, bitmap.getWidth(), 0, 0, bitmap.getWidth(), bitmap.getHeight());
        int ink = 0;
        for (int i = 0; i < pixels.length; i++) {
            int x = i % bitmap.getWidth() - side;
            int y = i / bitmap.getWidth() - side;
            boolean inside = x >= 0 && x < WIDTH && y >= 0 && y < HEIGHT;
            ink += !inside && Color.alpha(pixels[i]) > 0 ? 1 : 0;
        }
        bitmap.recycle();
        return ink;
    }

    private Night lastPages() throws Exception {
        int end = app.quran().index().verses();
        return new Night(end - 60, end, List.of(end));
    }

    private PrayerPages pages(Night night, List<Verse> verses, int size) throws Exception {
        PrayerText text = new PrayerText(night);
        return new PrayerPages(
                text,
                text.pages(app.quran().index()::firstPageOf),
                new Passage(verses.stream().map(verse -> Letters.of(verse.text())).toList()),
                verses,
                QuranFont.get(app),
                size * app.getResources().getDisplayMetrics().density,
                new PrayerPages.Room(
                        WIDTH,
                        HEIGHT,
                        app.getResources().getDimensionPixelSize(R.dimen.space_4),
                        app.getResources().getDimensionPixelSize(R.dimen.space_2),
                        app.getResources().getDimensionPixelSize(R.dimen.prayer_mark),
                        app.getResources().getDisplayMetrics().density));
    }
}
