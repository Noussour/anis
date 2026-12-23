package io.github.noussour.anis.ui.quran;

import android.content.res.Resources;
import android.graphics.Typeface;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import androidx.annotation.DrawableRes;
import io.github.noussour.anis.R;
import io.github.noussour.anis.data.Surah;
import io.github.noussour.anis.data.Verse;
import io.github.noussour.anis.databinding.ItemContinueBinding;
import io.github.noussour.anis.databinding.ItemSurahBinding;
import io.github.noussour.anis.databinding.ItemVerseFoundBinding;
import io.github.noussour.anis.ui.LargeText;
import io.github.noussour.anis.ui.Words;
import java.util.List;

/** The surahs, or what a search found. A row is a surah, a verse or a place to open. */
final class QuranAdapter extends BaseAdapter {
    /** The last place read, or a page. */
    record Place(int verse, String text, @DrawableRes int icon) {}

    private static final int PLACE = 0;
    private static final int SURAH = 1;
    private static final int VERSE = 2;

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
        return 3;
    }

    @Override
    public int getItemViewType(int position) {
        Object row = getItem(position);
        if (row instanceof Place) {
            return PLACE;
        }
        return row instanceof Surah ? SURAH : VERSE;
    }

    @Override
    public View getView(int position, View recycled, ViewGroup parent) {
        LayoutInflater inflater = LayoutInflater.from(parent.getContext());
        Object row = getItem(position);
        if (row instanceof Place place) {
            ItemContinueBinding views =
                    recycled == null
                            ? ItemContinueBinding.inflate(inflater, parent, false)
                            : ItemContinueBinding.bind(recycled);
            views.place.setText(place.text());
            views.place.setCompoundDrawablesRelativeWithIntrinsicBounds(place.icon(), 0, 0, 0);
            return views.getRoot();
        } else if (row instanceof Surah surah) {
            ItemSurahBinding views = surahViews(inflater, recycled, parent);
            Words words = new Words(parent.getContext());
            views.number.setText(words.number(surah.number()));
            views.name.setText(words.surah(surah));
            Resources resources = parent.getResources();
            views.verses.setText(
                    resources.getQuantityString(
                            R.plurals.verses_count, surah.verses(), surah.verses()));
            views.page.setText(resources.getString(R.string.page_short, surah.page()));
            views.page.setContentDescription(resources.getString(R.string.page, surah.page()));
            return views.getRoot();
        }
        ItemVerseFoundBinding views = verseViews(inflater, recycled, parent);
        Verse verse = (Verse) row;
        views.text.setVerse(verse.drawable());
        views.place.setText(new Words(parent.getContext()).place(verse));
        return views.getRoot();
    }

    private ItemSurahBinding surahViews(LayoutInflater inflater, View recycled, ViewGroup parent) {
        if (recycled != null) {
            return (ItemSurahBinding) recycled.getTag();
        }
        ItemSurahBinding views = ItemSurahBinding.inflate(inflater, parent, false);
        LargeText.stack(views.words);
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
