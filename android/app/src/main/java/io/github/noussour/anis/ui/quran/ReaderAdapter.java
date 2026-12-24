package io.github.noussour.anis.ui.quran;

import android.content.Context;
import android.graphics.Typeface;
import android.util.TypedValue;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import io.github.noussour.anis.data.MushafIndex;
import io.github.noussour.anis.data.Surah;
import io.github.noussour.anis.data.Verse;
import io.github.noussour.anis.databinding.ItemSurahTitleBinding;
import io.github.noussour.anis.databinding.ItemVerseBinding;
import io.github.noussour.anis.ui.Words;
import java.util.List;

/** One row per verse, and one title before each surah. */
final class ReaderAdapter extends BaseAdapter {
    private static final int TITLE = 0;
    private static final int VERSE = 1;

    private final List<Verse> verses;
    private final MushafIndex index;
    private final Typeface font;
    private int size;

    /** The verse being recited, or 0. */
    private int recited;

    ReaderAdapter(List<Verse> verses, MushafIndex index, Typeface font, int size) {
        this.verses = verses;
        this.index = index;
        this.font = font;
        this.size = size;
    }

    void setSize(int newSize) {
        size = newSize;
        notifyDataSetChanged();
    }

    /** The list must update the rows it already shows. */
    void setRecited(int verse) {
        recited = verse;
    }

    boolean isRecited(int position) {
        return recited > 0 && position == rowOf(recited);
    }

    /** The row of the verse itself, also when a title is before it. */
    int rowOf(int verse) {
        return verse - 1 + index.surahOf(verse).number();
    }

    /** The title of the surah for its first verse, otherwise the verse itself. */
    int positionOf(int verse) {
        Surah surah = index.surahOf(verse);
        int titlesBefore = surah.number() - (verse == surah.firstVerse() ? 1 : 0);
        return verse - 1 + titlesBefore;
    }

    /** The verse on this row, or the first verse of the surah whose title is there. */
    int verseAt(int position) {
        int low = 0;
        int high = index.surahs().size() - 1;
        while (low < high) {
            int middle = (low + high + 1) / 2;
            if (positionOf(index.surahs().get(middle).firstVerse()) <= position) {
                low = middle;
            } else {
                high = middle - 1;
            }
        }
        Surah surah = index.surahs().get(low);
        int row = position - positionOf(surah.firstVerse());
        return surah.firstVerse() + Math.max(row - 1, 0);
    }

    private boolean isTitle(int position) {
        return positionOf(verseAt(position)) == position
                && index.surahOf(verseAt(position)).firstVerse() == verseAt(position);
    }

    @Override
    public int getCount() {
        return verses.size() + index.surahs().size();
    }

    @Override
    public Verse getItem(int position) {
        return verses.get(verseAt(position) - 1);
    }

    @Override
    public long getItemId(int position) {
        return position;
    }

    @Override
    public int getViewTypeCount() {
        return 2;
    }

    @Override
    public int getItemViewType(int position) {
        return isTitle(position) ? TITLE : VERSE;
    }

    @Override
    public boolean areAllItemsEnabled() {
        return false;
    }

    @Override
    public boolean isEnabled(int position) {
        return false;
    }

    @Override
    public View getView(int position, View recycled, ViewGroup parent) {
        Context context = parent.getContext();
        LayoutInflater inflater = LayoutInflater.from(context);
        if (getItemViewType(position) == TITLE) {
            ItemSurahTitleBinding views =
                    recycled == null
                            ? ItemSurahTitleBinding.inflate(inflater, parent, false)
                            : ItemSurahTitleBinding.bind(recycled);
            Surah surah = index.surahOf(verseAt(position));
            views.name.setText(new Words(context).surah(surah));
            return views.getRoot();
        }
        QuranTextView text;
        if (recycled == null) {
            text = ItemVerseBinding.inflate(inflater, parent, false).getRoot();
            text.setTypeface(font);
        } else {
            text = (QuranTextView) recycled;
        }
        text.setTextSize(TypedValue.COMPLEX_UNIT_SP, size);
        text.setVerse(getItem(position).drawable());
        text.setActivated(isRecited(position));
        return text;
    }
}
