package io.github.noussour.anis.ui.tarawih;

import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.text.Layout;
import android.text.Spannable;
import android.text.SpannableStringBuilder;
import android.text.StaticLayout;
import android.text.TextDirectionHeuristics;
import android.text.TextPaint;
import androidx.annotation.Nullable;
import io.github.noussour.anis.data.Verse;
import io.github.noussour.anis.domain.Letters;
import io.github.noussour.anis.domain.PageParts;
import io.github.noussour.anis.domain.Passage;
import io.github.noussour.anis.domain.PrayerText;
import io.github.noussour.anis.ui.quran.QuranFont;
import io.github.noussour.anis.ui.quran.QuranTextView;
import java.util.ArrayList;
import java.util.List;

/**
 * Makes the pages of a prayer for one size of the letters and of the screen. A page of the mushaf
 * that is longer than the screen scrolls, and a tap goes on by one of its parts.
 */
final class PrayerPages {
    /** A verse on a line, from 0 in the passage, and where it is from the left edge. */
    record Place(int verse, float left, float right) {}

    /**
     * One line. The name of a surah and the room for the mark have no letters.
     *
     * @param letters null for the others
     * @param surah null for the others
     * @param end letters of the prayer before the end of the line
     */
    record Line(@Nullable Layout letters, @Nullable String surah, int end, List<Place> verses) {
        boolean isMark() {
            return letters == null && surah == null;
        }
    }

    /**
     * @param start letters of the prayer before this page
     */
    record Page(PrayerText.Page page, List<Line> lines, List<PageParts.Part> parts, int start) {
        /** Letters of the prayer before this line. */
        int startOf(int line) {
            return line == 0 ? start : lines.get(line - 1).end();
        }

        /** Letters of the prayer before the end of this page. */
        int end() {
            return lines.isEmpty() ? start : lines.get(lines.size() - 1).end();
        }

        /** The line with this letter. */
        int lineAt(int place) {
            for (int line = 0; line < lines.size(); line++) {
                if (lines.get(line).end() > place) {
                    return line;
                }
            }
            return Math.max(lines.size() - 1, 0);
        }
    }

    /** The measures of the screen, in pixels. */
    record Room(int width, int height, int side, int mark, float density) {}

    private static final float NEXT_WIDTH = 0.42f;

    private final PrayerText text;
    private final List<PrayerText.Page> pages;
    private final Passage passage;
    private final List<Verse> verses;
    private final TextPaint paint;
    private final TextPaint next;
    private final int width;
    private final int lineHeight;

    /** Lines on the screen, above the first words of the next page. */
    private final int capacity;

    private final int marks;
    private final Room room;

    /** Verses of the passage before each row: the marks have no letters. */
    private final int[] versesBefore;

    /** Letters of the prayer before each page. */
    private final int[] starts;

    PrayerPages(
            PrayerText text,
            List<PrayerText.Page> pages,
            Passage passage,
            List<Verse> verses,
            Typeface font,
            float letters,
            Room room) {
        this.text = text;
        this.pages = pages;
        this.passage = passage;
        this.verses = verses;
        this.room = room;
        paint = paint(font, letters);
        next =
                paint(
                        font,
                        Math.max(24 * room.density(), Math.min(letters / 2, 64 * room.density())));
        lineHeight = height(paint);
        // The last letter of a line can be drawn beyond its end.
        int tail = Math.max(0, (int) Math.ceil(letters * QuranTextView.TAIL) - room.side());
        width = Math.max(1, room.width() - 2 * room.side() - tail);
        capacity = Math.max(1, (room.height() - height(next)) / lineHeight);
        // An ordinary reading has one part, so nothing stops inside it.
        marks = text.rakaat() > 1 ? (room.mark() + lineHeight - 1) / lineHeight : 0;
        versesBefore = new int[text.rows().size() + 1];
        for (int row = 0; row < text.rows().size(); row++) {
            versesBefore[row + 1] = versesBefore[row] + (text.rows().get(row).isMark() ? 0 : 1);
        }
        starts = new int[pages.size()];
        for (int i = 0; i < starts.length; i++) {
            starts[i] = passage.startOf(versesBefore[pages.get(i).start()]);
        }
    }

    private static TextPaint paint(Typeface font, float size) {
        TextPaint paint = new TextPaint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
        paint.setTypeface(font);
        paint.setTextSize(size);
        return paint;
    }

    private static int height(TextPaint paint) {
        Paint.FontMetrics font = paint.getFontMetrics();
        return (int) Math.ceil(font.descent - font.ascent);
    }

    Room room() {
        return room;
    }

    int lineHeight() {
        return lineHeight;
    }

    int capacity() {
        return capacity;
    }

    /** From the top of a line to the foot of its letters. */
    int ascent() {
        return (int) Math.ceil(-paint.getFontMetrics().ascent);
    }

    int count() {
        return pages.size();
    }

    TextPaint paint() {
        return paint;
    }

    TextPaint nextPaint() {
        return next;
    }

    /** How much of this rak'a is before a letter, from 0 to 1. */
    float progress(int rakaa, int place) {
        int start = passage.startOf(text.versesIn(rakaa - 1));
        int end = passage.startOf(text.versesIn(rakaa));
        return Math.max(0, Math.min((place - start) / (float) Math.max(end - start, 1), 1));
    }

    /** The verse of a row, from 0. For a mark, the one after it. */
    int verseOf(int row) {
        return Math.min(versesBefore[row], Math.max(passage.verses() - 1, 0));
    }

    int rowOf(int verse) {
        for (int row = 0; row < text.rows().size(); row++) {
            if (!text.rows().get(row).isMark() && versesBefore[row] == verse) {
                return row;
            }
        }
        return 0;
    }

    /** The page that shows this letter. */
    int pageAt(int place) {
        int page = 0;
        while (page + 1 < starts.length && starts[page + 1] <= place) {
            page++;
        }
        return page;
    }

    Page page(int index) {
        PrayerText.Page page = pages.get(index);
        int first = versesBefore[page.start()];
        List<Line> lines = new ArrayList<>();
        List<Integer> paragraph = new ArrayList<>();
        for (int verse = first; verse < first + page.end() - page.start(); verse++) {
            Verse content = verses.get(verse);
            if (content.number() == 1) {
                addLines(paragraph, lines);
                paragraph.clear();
                lines.add(
                        new Line(
                                null,
                                content.surahNameArabic(),
                                passage.startOf(verse),
                                List.of()));
            }
            paragraph.add(verse);
        }
        addLines(paragraph, lines);
        List<Boolean> together = new ArrayList<>();
        for (Line line : lines) {
            together.add(line.surah() != null);
        }
        if (page.endsRakaa() && marks > 0) {
            int end = lines.isEmpty() ? starts[index] : lines.get(lines.size() - 1).end();
            if (!together.isEmpty()) {
                together.set(together.size() - 1, true);
            }
            for (int i = 0; i < marks; i++) {
                lines.add(new Line(null, null, end, List.of()));
                together.add(i < marks - 1);
            }
        }
        return new Page(page, lines, PageParts.split(together, capacity), starts[index]);
    }

    /**
     * The first words of the page after this one, as in old manuscripts, or null. Never a part of a
     * word.
     */
    @Nullable
    Layout reminder(Page page) {
        int end = page.end();
        int verse = passage.verseAt(end);
        if (page.page().endsRakaa() || verse >= verses.size()) {
            return null;
        }
        int seen = passage.startOf(verse);
        if (seen == end && verses.get(verse).number() == 1) {
            return null; // A new surah starts with its name.
        }
        String[] words = verses.get(verse).drawable().split(" ");
        int first = 0;
        for (; first < words.length; first++) {
            int letters = Letters.of(words[first]).length();
            // A sign without letters says nothing.
            if (seen >= end && letters > 0) {
                break;
            }
            seen += letters;
        }
        for (int last = Math.min(first + 3, words.length); last > first; last--) {
            Spannable some = QuranFont.write(String.join(" ", List.of(words).subList(first, last)));
            float wide = Layout.getDesiredWidth(some, next);
            if (wide < room.width() * NEXT_WIDTH) {
                return layout(some, next, (int) Math.ceil(wide) + 1);
            }
        }
        return null;
    }

    private void addLines(List<Integer> paragraph, List<Line> lines) {
        if (paragraph.isEmpty()) {
            return;
        }
        SpannableStringBuilder whole = new SpannableStringBuilder();
        int[] from = new int[paragraph.size()];
        int[] to = new int[paragraph.size()];
        for (int i = 0; i < from.length; i++) {
            if (i > 0) {
                whole.append(' ');
            }
            from[i] = whole.length();
            whole.append(
                    QuranTextView.fit(
                            QuranFont.write(verses.get(paragraph.get(i)).drawable().strip()),
                            paint,
                            width));
            to[i] = whole.length();
        }
        Layout breaks = layout(whole, paint, width);
        int end = passage.startOf(paragraph.get(0));
        for (int i = 0; i < breaks.getLineCount(); i++) {
            int start = breaks.getLineStart(i);
            int stop = breaks.getLineVisibleEnd(i);
            // Alone, a line is drawn whole: nothing of its marks is cut by the line above it.
            CharSequence content = whole.subSequence(start, stop);
            Layout line = layout(content, paint, width);
            end += Letters.of(content).length();
            List<Place> places = new ArrayList<>();
            for (int j = 0; j < from.length; j++) {
                int first = Math.max(from[j], start) - start;
                int last = Math.min(to[j], stop) - start;
                if (first < last) {
                    places.add(place(paragraph.get(j), line, first, last));
                }
            }
            lines.add(new Line(line, null, end, places));
        }
    }

    private static Place place(int verse, Layout line, int first, int last) {
        Path shape = new Path();
        line.getSelectionPath(first, last, shape);
        RectF bounds = new RectF();
        shape.computeBounds(bounds, true);
        return new Place(verse, bounds.left, bounds.right);
    }

    private static Layout layout(CharSequence text, TextPaint paint, int width) {
        return StaticLayout.Builder.obtain(text, 0, text.length(), paint, width)
                .setTextDirection(TextDirectionHeuristics.RTL)
                .setIncludePad(false)
                .build();
    }
}
