package io.github.noussour.anis.ui.quran;

import static org.junit.Assert.assertTrue;

import android.text.Layout;
import android.util.TypedValue;
import android.view.ContextThemeWrapper;
import android.view.View;
import android.view.ViewGroup;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import io.github.noussour.anis.App;
import io.github.noussour.anis.R;
import io.github.noussour.anis.data.Settings;
import io.github.noussour.anis.data.Verse;
import java.util.List;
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
        QuranTextView view =
                new QuranTextView(new ContextThemeWrapper(app, R.style.Theme_Anis), null);
        view.setTypeface(QuranFont.get(app));
        view.setLayoutParams(new ViewGroup.LayoutParams(640, ViewGroup.LayoutParams.WRAP_CONTENT));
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
}
