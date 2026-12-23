package io.github.noussour.anis.ui.quran;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.text.Layout;
import android.text.Spanned;
import android.text.style.RelativeSizeSpan;
import android.util.TypedValue;
import android.view.ContextThemeWrapper;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import io.github.noussour.anis.App;
import io.github.noussour.anis.R;
import io.github.noussour.anis.data.Settings;
import io.github.noussour.anis.data.Verse;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

/** A word of the Quran cut between two lines would be a mistake in the text. */
@RunWith(AndroidJUnit4.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 37, qualifiers = "w360dp-h640dp-xhdpi")
public class QuranTextViewTest {
    /** One verse in this many is enough to meet the widest words quickly. */
    private static final int STEP = 5;

    @Test
    public void neverCutsAWord() throws Exception {
        App app = ApplicationProvider.getApplicationContext();
        QuranTextView view = row(app);
        List<Verse> verses = app.quran().between(0, app.quran().index().verses());
        for (int size : new int[] {Settings.TARAWIH_SIZE_PER_METRE, Settings.TARAWIH_SIZE_MAX}) {
            view.setTextSize(TypedValue.COMPLEX_UNIT_DIP, size);
            for (int i = 0; i < verses.size(); i += STEP) {
                String text = verses.get(i).drawable().toString();
                view.setVerse(text);
                view.measure(
                        View.MeasureSpec.makeMeasureSpec(640, View.MeasureSpec.EXACTLY),
                        View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
                Layout layout = view.getLayout();
                for (int line = 1; line < layout.getLineCount(); line++) {
                    int start = layout.getLineStart(line);
                    assertTrue(
                            "verse " + verses.get(i).id() + " at " + size,
                            Character.isWhitespace(text.charAt(start - 1)));
                }
            }
        }
    }

    /** Android 15 made lines wider than the screen, which hid whole words (FR-051). */
    @Test
    public void keepsEveryLineOnTheScreen() throws Exception {
        App app = ApplicationProvider.getApplicationContext();
        QuranTextView view = row(app);
        List<Verse> verses = app.quran().between(0, app.quran().index().verses());
        for (int size :
                new int[] {Settings.TARAWIH_SIZE_PER_METRE, 130, Settings.TARAWIH_SIZE_MAX}) {
            view.setTextSize(TypedValue.COMPLEX_UNIT_DIP, size);
            for (int i = 0; i < verses.size(); i += STEP) {
                view.setVerse(verses.get(i).drawable());
                view.measure(
                        View.MeasureSpec.makeMeasureSpec(640, View.MeasureSpec.EXACTLY),
                        View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
                Layout layout = view.getLayout();
                for (int line = 0; line < layout.getLineCount(); line++) {
                    assertTrue(
                            "verse " + verses.get(i).id() + " at " + size,
                            layout.getLineMax(line) <= layout.getWidth() + 1);
                }
            }
        }
    }

    /** The row of the tarawih screen, with its margins, draws all that the text engine draws. */
    @Test
    public void cutsNoPartOfALetter() throws Exception {
        App app = ApplicationProvider.getApplicationContext();
        Context theme = new ContextThemeWrapper(app, R.style.Theme_Anis_Prayer);
        FrameLayout list = new FrameLayout(theme);
        int margin = app.getResources().getDimensionPixelSize(R.dimen.space_5);
        list.setPadding(margin, 0, margin, 0);
        list.setClipToPadding(false);
        list.setClipChildren(false);
        LayoutInflater.from(theme).inflate(R.layout.item_prayer_verse, list, true);
        QuranTextView view = list.findViewById(R.id.verse);
        view.setTypeface(QuranFont.get(app));
        List<Verse> verses = app.quran().between(0, app.quran().index().verses());
        for (int size :
                new int[] {Settings.TARAWIH_SIZE_PER_METRE, 130, Settings.TARAWIH_SIZE_MAX}) {
            view.setTextSize(TypedValue.COMPLEX_UNIT_DIP, size);
            for (int i = 0; i < verses.size(); i += 12 * STEP) {
                view.setVerse(verses.get(i).drawable());
                list.measure(
                        View.MeasureSpec.makeMeasureSpec(720, View.MeasureSpec.EXACTLY),
                        View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
                list.layout(0, 0, 720, list.getMeasuredHeight());
                long shown = ink(list.getHeight(), 0, list::draw);
                long whole =
                        ink(
                                list.getHeight(),
                                margin + view.getTotalPaddingLeft(),
                                view.getLayout()::draw);
                assertTrue("verse " + verses.get(i).id() + " is drawn", whole > 0);
                assertEquals("verse " + verses.get(i).id() + " at " + size, whole, shown);
            }
        }
    }

    /** How much is drawn, on a canvas with room at both sides of the screen. */
    private static long ink(int height, int left, Consumer<Canvas> drawing) {
        int side = 200;
        Bitmap bitmap =
                Bitmap.createBitmap((720 + 2 * side) / 4, height / 4 + 1, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        canvas.scale(0.25f, 0.25f);
        canvas.translate(side + left, 0);
        drawing.accept(canvas);
        int[] pixels = new int[bitmap.getWidth() * bitmap.getHeight()];
        bitmap.getPixels(pixels, 0, bitmap.getWidth(), 0, 0, bitmap.getWidth(), bitmap.getHeight());
        bitmap.recycle();
        long ink = 0;
        for (int pixel : pixels) {
            ink += Color.alpha(pixel);
        }
        return ink;
    }

    /** A row is used again for another verse and another size. Nothing of the last one stays. */
    @Test
    public void drawsAUsedRowLikeANewOne() throws Exception {
        App app = ApplicationProvider.getApplicationContext();
        List<Verse> verses = app.quran().between(0, 300);
        QuranTextView used = row(app);
        int[] sizes = {Settings.READING_SIZE_MIN, Settings.TARAWIH_SIZE_MAX};
        for (int i = 0; i < verses.size(); i++) {
            int size = sizes[i / 2 % 2];
            QuranTextView fresh = row(app);
            for (QuranTextView view : List.of(used, fresh)) {
                view.setTextSize(TypedValue.COMPLEX_UNIT_DIP, size);
                view.setVerse(verses.get(i).drawable());
                view.measure(
                        View.MeasureSpec.makeMeasureSpec(640, View.MeasureSpec.EXACTLY),
                        View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
                view.layout(0, 0, 640, view.getMeasuredHeight());
            }
            assertEquals(verses.get(i).drawable(), used.getText().toString());
            assertEquals(smallerWords(fresh), smallerWords(used));
            if (size == Settings.READING_SIZE_MIN) {
                assertEquals(List.of(), smallerWords(used));
                assertEquals(fresh.getMeasuredHeight(), used.getMeasuredHeight());
            }
        }
    }

    /** Where the words drawn smaller start and end, and how small they are. */
    private static List<String> smallerWords(QuranTextView view) {
        List<String> words = new ArrayList<>();
        if (view.getText() instanceof Spanned text) {
            for (RelativeSizeSpan word : text.getSpans(0, text.length(), RelativeSizeSpan.class)) {
                words.add(
                        text.getSpanStart(word)
                                + "-"
                                + text.getSpanEnd(word)
                                + " "
                                + word.getSizeChange());
            }
        }
        return words;
    }

    private static QuranTextView row(App app) {
        QuranTextView view =
                new QuranTextView(new ContextThemeWrapper(app, R.style.Theme_Anis), null);
        view.setTypeface(QuranFont.get(app));
        view.setLayoutParams(new ViewGroup.LayoutParams(640, ViewGroup.LayoutParams.WRAP_CONTENT));
        return view;
    }
}
