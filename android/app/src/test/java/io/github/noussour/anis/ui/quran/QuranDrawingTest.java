package io.github.noussour.anis.ui.quran;

import static org.junit.Assert.assertEquals;

import android.graphics.fonts.Font;
import android.graphics.text.PositionedGlyphs;
import android.graphics.text.TextRunShaper;
import android.text.Spannable;
import android.text.TextPaint;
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
    public void drawsEveryVerseAsTheFontsExpect() throws Exception {
        App app = app();
        TextPaint paint = new TextPaint();
        TextPaint usualDots = new TextPaint();
        for (TextPaint font : List.of(paint, usualDots)) {
            font.setTypeface(QuranFont.get(app));
            font.setTextSize(100);
        }
        new QuranFont.UsualDots().updateDrawState(usualDots);
        JSONObject expected = new JSONObject(SharedFiles.text("fixtures/drawing.json"));

        int marks = 0;
        int words = 0;
        List<String> texts = new ArrayList<>();
        List<String> glyphs = new ArrayList<>();
        for (Verse verse : app.quran().between(0, app.quran().index().verses())) {
            String text = verse.drawable();
            assertEquals(verse.text(), text.replace(MARK, ""));
            marks += text.length() - verse.text().length();
            texts.add(text);
            Spannable written = QuranFont.write(text);
            List<String> drawn = new ArrayList<>();
            for (int start = 0, end; start < text.length(); start = end) {
                end = written.nextSpanTransition(start, text.length(), QuranFont.UsualDots.class);
                boolean isUsual =
                        written.getSpans(start, end, QuranFont.UsualDots.class).length > 0;
                words += isUsual ? 1 : 0;
                drawn.addAll(glyphs(text, start, end, isUsual ? usualDots : paint));
            }
            glyphs.add(drawn.stream().sorted().collect(Collectors.joining(" ")));
        }
        assertEquals(expected.getInt("marks"), marks);
        assertEquals(expected.getInt("usualDots"), words);
        assertEquals(expected.getString("textSha256"), sha256(texts));
        assertEquals(expected.getString("glyphsSha256"), sha256(glyphs));
    }

    /** The glyphs of a part of the text, each after the first letter of the name of its font. */
    private static List<String> glyphs(String text, int start, int end, TextPaint paint) {
        // The context is the whole text, as when a line is drawn.
        PositionedGlyphs run = shape(text, start, end, paint);
        // The fonts have no unbreakable space, so Android takes it from another one.
        Font font = shape("\u0644", 0, 1, paint).getFont(0);
        String name = paint.getTypeface() == QuranFont.get(app()) ? "w" : "q";
        return IntStream.range(0, run.glyphCount())
                .filter(i -> run.getFont(i).equals(font) && run.getGlyphId(i) != INVISIBLE)
                .mapToObj(i -> name + run.getGlyphId(i))
                .collect(Collectors.toList());
    }

    private static PositionedGlyphs shape(String text, int start, int end, TextPaint paint) {
        return TextRunShaper.shapeTextRun(
                text, start, end - start, 0, text.length(), 0, 0, true, paint);
    }

    private static App app() {
        return ApplicationProvider.getApplicationContext();
    }

    private static String sha256(List<String> lines) throws Exception {
        byte[] bytes = String.join("\n", lines).getBytes(StandardCharsets.UTF_8);
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
    }
}
