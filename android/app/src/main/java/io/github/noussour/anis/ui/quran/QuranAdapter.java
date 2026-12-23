package io.github.noussour.anis.ui.quran;

import android.graphics.Typeface;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import io.github.noussour.anis.R;
import io.github.noussour.anis.data.Surah;
import io.github.noussour.anis.data.Verse;
import io.github.noussour.anis.databinding.ItemContinueBinding;
import io.github.noussour.anis.databinding.ItemLabelBinding;
import io.github.noussour.anis.databinding.ItemSurahBinding;
import io.github.noussour.anis.databinding.ItemVerseFoundBinding;
import io.github.noussour.anis.ui.Words;
import java.util.List;

/** The surahs, or what a search found. A row is a surah, a verse, a label or the last place. */
final class QuranAdapter extends BaseAdapter {
    /** Names the rows below it. */
    record Label(String text) {}

    /** The last place read. */
    record Place(int verse, String text) {}

    private static final int LABEL = 0;
    private static final int PLACE = 1;
    private static final int SURAH = 2;
    private static final int VERSE = 3;

    private final List<Object> rows;
    private final Typeface font;

    QuranAdapter(List<Object> rows, Typeface font) {
        this.rows = rows;
        this.font = font;
    }

    @Override
    public int getCount() {
        return rows.size();
    }

    @Override
    public Object getItem(int position) {
        return rows.get(position);
    }

    @Override
    public long getItemId(int position) {
        return position;
    }

    @Override
    public int getViewTypeCount() {
        return 4;
    }

    @Override
    public int getItemViewType(int position) {
        Object row = getItem(position);
        if (row instanceof Label) {
            return LABEL;
        } else if (row instanceof Place) {
            return PLACE;
        }
        return row instanceof Surah ? SURAH : VERSE;
    }

    @Override
    public boolean areAllItemsEnabled() {
        return false;
    }

    @Override
    public boolean isEnabled(int position) {
        return getItemViewType(position) != LABEL;
    }

    @Override
    public View getView(int position, View recycled, ViewGroup parent) {
        LayoutInflater inflater = LayoutInflater.from(parent.getContext());
        Object row = getItem(position);
        if (row instanceof Label label) {
            ItemLabelBinding views =
                    recycled == null
                            ? ItemLabelBinding.inflate(inflater, parent, false)
                            : ItemLabelBinding.bind(recycled);
            views.label.setText(label.text());
            return views.getRoot();
        } else if (row instanceof Place place) {
            ItemContinueBinding views =
                    recycled == null
                            ? ItemContinueBinding.inflate(inflater, parent, false)
                            : ItemContinueBinding.bind(recycled);
            views.place.setText(place.text());
            return views.getRoot();
        } else if (row instanceof Surah surah) {
            ItemSurahBinding views = surahViews(inflater, recycled, parent);
            Words words = new Words(parent.getContext());
            views.number.setText(words.number(surah.number()));
            views.name.setText(words.surah(surah));
            views.facts.setText(
                    parent.getContext()
                            .getString(R.string.quran_surah_facts, surah.verses(), surah.page()));
            return views.getRoot();
        }
        ItemVerseFoundBinding views = verseViews(inflater, recycled, parent);
        Verse verse = (Verse) row;
        views.text.setText(verse.drawable());
        views.place.setText(new Words(parent.getContext()).place(verse));
        return views.getRoot();
    }

    private ItemSurahBinding surahViews(LayoutInflater inflater, View recycled, ViewGroup parent) {
        if (recycled != null) {
            return (ItemSurahBinding) recycled.getTag();
        }
        ItemSurahBinding views = ItemSurahBinding.inflate(inflater, parent, false);
        views.getRoot().setTag(views);
        return views;
    }

    private ItemVerseFoundBinding verseViews(
            LayoutInflater inflater, View recycled, ViewGroup parent) {
        if (recycled != null) {
            return (ItemVerseFoundBinding) recycled.getTag();
        }
        ItemVerseFoundBinding views = ItemVerseFoundBinding.inflate(inflater, parent, false);
        views.text.setTypeface(font);
        views.getRoot().setTag(views);
        return views;
    }
}
