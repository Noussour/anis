package io.github.noussour.anis.ui.tarawih;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.RectF;
import android.text.Layout;
import android.view.ContextThemeWrapper;
import android.view.View;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import io.github.noussour.anis.App;
import io.github.noussour.anis.R;
import io.github.noussour.anis.data.Settings;
import io.github.noussour.anis.data.Verse;
import io.github.noussour.anis.domain.Band;
import io.github.noussour.anis.domain.Letters;
import io.github.noussour.anis.domain.Night;
import io.github.noussour.anis.domain.Passage;
import io.github.noussour.anis.domain.PrayerText;
import io.github.noussour.anis.ui.quran.QuranFont;
import io.github.noussour.anis.ui.quran.QuranTextView;
import java.nio.ByteBuffer;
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
            assertEquals("nothing between two pages", end, page.startOf(0));
            end = page.end();
            for (int number = 0; number < page.lines().size(); number++) {
                PrayerPages.Line line = page.lines().get(number);
                if (line.letters() != null) {
                    assertEquals("one line", 1, line.letters().getLineCount());
                    assertTrue(line.letters().getLineMax(0) <= line.letters().getWidth() + 1);
                    shown.append(line.letters().getText()).append(' ');
                    assertEquals(number, page.lineAt(page.startOf(number)));
                    assertEquals(number, page.lineAt(line.end() - 1));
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

    /** FR-054: one recited word does not light up its verse. */
    @Test
    public void lightsOnlyTheRecitedWords() throws Exception {
        Night night = new Night(100, 180, List.of(140, 180));
        List<Verse> verses = app.quran().between(night.start(), night.end());
        PrayerPages.Page page = pages(night, verses, SIZES[1]).page(0);
        for (int i = 0; i < page.lines().size(); i++) {
            Layout line = page.lines().get(i).letters();
            if (line == null) {
                continue;
            }
            int count = page.lines().get(i).end() - page.startOf(i);
            List<RectF> whole = QuranTextView.places(line, new Band(0, count));
            List<RectF> word = QuranTextView.places(line, new Band(0, 1));
            assertEquals(1, whole.size());
            assertEquals(1, word.size());
            assertEquals("a line starts at the right", whole.get(0).right, word.get(0).right, 1);
            boolean isOneWord = !line.getText().toString().trim().contains(" ");
            assertTrue(isOneWord || word.get(0).width() < whole.get(0).width());
            assertEquals(List.of(), QuranTextView.places(line, new Band(-9, -1)));
        }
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
                var reminder = pages.reminder(pages.page(i));
                if (reminder == null) {
                    continue;
                }
                seen++;
                String next =
                        pages.page(i + 1).lines().stream()
                                .filter(line -> line.letters() != null)
                                .map(line -> line.letters().getText())
                                .collect(Collectors.joining(" "));
                String words = reminder.getText().toString();
                assertTrue(next, next.contains(words));
                assertTrue(Letters.of(next).startsWith(Letters.of(words)));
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
                View text =
                        new PrayerPageView(
                                        new ContextThemeWrapper(app, R.style.Theme_Anis_Prayer),
                                        pages,
                                        page,
                                        () -> {})
                                .text();
                text.measure(
                        View.MeasureSpec.makeMeasureSpec(WIDTH, View.MeasureSpec.EXACTLY),
                        View.MeasureSpec.UNSPECIFIED);
                text.layout(0, 0, WIDTH, text.getMeasuredHeight());
                assertEquals("page " + page.page().number() + " at " + size, 0, inkOutside(text));
            }
        }
    }

    /** Points drawn beside, above or below the page. One byte for each is enough. */
    private static int inkOutside(View view) {
        int side = 100;
        int height = view.getHeight();
        Bitmap bitmap =
                Bitmap.createBitmap(WIDTH + 2 * side, height + 2 * side, Bitmap.Config.ALPHA_8);
        Canvas canvas = new Canvas(bitmap);
        canvas.translate(side, side);
        view.draw(canvas);
        byte[] points = new byte[bitmap.getAllocationByteCount()];
        bitmap.copyPixelsToBuffer(ByteBuffer.wrap(points));
        int row = bitmap.getRowBytes();
        int ink = 0;
        for (int i = 0; i < points.length; i++) {
            int x = i % row - side;
            int y = i / row - side;
            boolean inside = x >= 0 && x < WIDTH && y >= 0 && y < height;
            ink += !inside && points[i] != 0 ? 1 : 0;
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
                new Passage(verses.stream().map(verse -> Letters.words(verse.text())).toList()),
                verses,
                QuranFont.get(app),
                size * app.getResources().getDisplayMetrics().density,
                new PrayerPages.Room(
                        WIDTH,
                        HEIGHT,
                        app.getResources().getDimensionPixelSize(R.dimen.space_4),
                        app.getResources().getDimensionPixelSize(R.dimen.prayer_mark),
                        app.getResources().getDisplayMetrics().density));
    }
}
