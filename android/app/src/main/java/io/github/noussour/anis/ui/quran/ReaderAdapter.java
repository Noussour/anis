package io.github.noussour.anis.ui.quran;

import android.content.Context;
import android.graphics.Typeface;
import android.util.TypedValue;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.ListView;
import androidx.annotation.Nullable;
import io.github.noussour.anis.data.MushafIndex;
import io.github.noussour.anis.data.Surah;
import io.github.noussour.anis.data.Verse;
import io.github.noussour.anis.databinding.ItemSurahTitleBinding;
import io.github.noussour.anis.databinding.ItemVerseBinding;
import io.github.noussour.anis.domain.Band;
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

    @Nullable private Band band;

    /** The verse that was opened, and the one that the person touched, or 0. */
    private int opened;

    private int chosen;

    /** The verse where the person stopped, or 0. */
    private int ribbon;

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

    // After each of these, showStates updates the rows on the screen.

    /** {@code letters} are the ones of this verse that are recited. */
    void setRecited(int verse, @Nullable Band letters) {
        recited = verse;
        band = letters;
    }

    void setOpened(int verse) {
        opened = verse;
    }

    void setChosen(int verse) {
        chosen = verse;
    }

    void setRibbon(int verse) {
        ribbon = verse;
    }

    void showStates(ListView list) {
        for (int i = 0; i < list.getChildCount(); i++) {
            showState(list.getChildAt(i), list.getFirstVisiblePosition() + i);
        }
    }

    /** One verse has the band: the one touched, or opened. Of the one recited, only its words. */
    private void showState(View row, int position) {
        boolean isRecited = chosen == 0 && recited > 0;
        if (row instanceof QuranTextView text) {
            text.setRecited(isRecited && position == rowOf(recited) ? band : null);
        }
        int here = chosen > 0 ? chosen : isRecited ? 0 : opened;
        row.setActivated(here > 0 && position == rowOf(here));
        row.setSelected(ribbon > 0 && position == rowOf(ribbon));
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
        return !isTitle(position);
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
        text.setTextSize(TypedValue.COMPLEX_UNIT_PX, QuranFont.pixels(text.getContext(), size));
        text.setVerse(getItem(position).drawable());
        showState(text, position);
        return text;
    }
}
