package io.github.noussour.anis.ui.quran;

import static org.junit.Assert.assertEquals;

import android.graphics.Paint;
import android.graphics.fonts.Font;
import android.graphics.text.PositionedGlyphs;
import android.graphics.text.TextRunShaper;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import io.github.noussour.anis.App;
import io.github.noussour.anis.SharedFiles;
import io.github.noussour.anis.data.Verse;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

/**
 * Lays out the whole Quran with the text engine of Android. A sign on another letter, or a letter
 * without its dots, would make the text wrong. See docs/religious-content.md.
 */
@RunWith(AndroidJUnit4.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 37)
public class QuranDrawingTest {
    private static final String MARK = "\u061C";

    /** The glyph of a space or of an invisible character. */
    private static final int INVISIBLE = 1;

    @Test
    public void drawsEveryVerseAsTheFontExpects() throws Exception {
        App app = ApplicationProvider.getApplicationContext();
        Paint paint = new Paint();
        paint.setTypeface(QuranFont.get(app));
        paint.setTextSize(100);
        JSONObject expected = new JSONObject(SharedFiles.text("fixtures/drawing.json"));

        int marks = 0;
        List<String> texts = new ArrayList<>();
        List<String> glyphs = new ArrayList<>();
        for (Verse verse : app.quran().between(0, app.quran().index().verses())) {
            String text = verse.drawable();
            assertEquals(verse.text(), text.replace(MARK, ""));
            marks += text.length() - verse.text().length();
            texts.add(text);
            glyphs.add(glyphs(text, paint));
        }
        assertEquals(expected.getInt("marks"), marks);
        assertEquals(expected.getString("textSha256"), sha256(texts));
        assertEquals(expected.getString("glyphsSha256"), sha256(glyphs));
    }

    private static String glyphs(String text, Paint paint) {
        PositionedGlyphs run =
                TextRunShaper.shapeTextRun(
                        text, 0, text.length(), 0, text.length(), 0, 0, true, paint);
        Font font = run.getFont(run.glyphCount() - 1); // The first letter of a verse.
        return IntStream.range(0, run.glyphCount())
                // The font has no unbreakable space, so Android takes it from another one.
                .filter(i -> run.getFont(i).equals(font) && run.getGlyphId(i) != INVISIBLE)
                .map(run::getGlyphId)
                .sorted()
                .mapToObj(String::valueOf)
                .collect(Collectors.joining(" "));
    }

    private static String sha256(List<String> lines) throws Exception {
        byte[] bytes = String.join("\n", lines).getBytes(StandardCharsets.UTF_8);
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
    }
}
