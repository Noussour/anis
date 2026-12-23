package io.github.noussour.anis.ui.tarawih;

import android.graphics.Typeface;
import android.util.TypedValue;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import io.github.noussour.anis.R;
import io.github.noussour.anis.data.Verse;
import io.github.noussour.anis.databinding.ItemPrayerMarkBinding;
import io.github.noussour.anis.databinding.ItemPrayerVerseBinding;
import io.github.noussour.anis.domain.PrayerText;
import io.github.noussour.anis.ui.Words;
import java.util.List;

/** The verses of the night and the marks where each rak'a stops. */
final class TarawihAdapter extends BaseAdapter {
    private static final int MARK = 0;
    private static final int VERSE = 1;

    private final PrayerText text;
    private final List<Verse> verses;
    private final Typeface font;
    private final int size;

    /** {@code verses} are those of the whole night, in order. */
    TarawihAdapter(PrayerText text, List<Verse> verses, Typeface font, int size) {
        this.text = text;
        this.verses = verses;
        this.font = font;
        this.size = size;
    }

    @Override
    public int getCount() {
        return text.rows().size();
    }

    @Override
    public PrayerText.Row getItem(int position) {
        return text.rows().get(position);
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
        return getItem(position).isMark() ? MARK : VERSE;
    }

    @Override
    public boolean areAllItemsEnabled() {
        return false;
    }

    /** A row never reacts to a touch, so the list keeps no selection that could move the text. */
    @Override
    public boolean isEnabled(int position) {
        return false;
    }

    @Override
    public View getView(int position, View recycled, ViewGroup parent) {
        LayoutInflater inflater = LayoutInflater.from(parent.getContext());
        PrayerText.Row row = getItem(position);
        if (row.isMark()) {
            ItemPrayerMarkBinding views =
                    recycled == null
                            ? ItemPrayerMarkBinding.inflate(inflater, parent, false)
                            : ItemPrayerMarkBinding.bind(recycled);
            views.mark.setText(new Words(parent.getContext()).number(row.rakaa()));
            views.mark.setContentDescription(
                    parent.getContext().getString(R.string.prayer_stop, row.rakaa()));
            return views.getRoot();
        }
        ItemPrayerVerseBinding views;
        if (recycled == null) {
            views = ItemPrayerVerseBinding.inflate(inflater, parent, false);
            views.verse.setTypeface(font);
            // The size is for a distance, so the text size of the phone does not change it.
            views.verse.setTextSize(TypedValue.COMPLEX_UNIT_DIP, size);
            views.getRoot().setTag(views);
        } else {
            views = (ItemPrayerVerseBinding) recycled.getTag();
        }
        Verse verse = verses.get(row.verse() - verses.get(0).id());
        views.surah.setVisibility(verse.number() == 1 ? View.VISIBLE : View.GONE);
        views.surah.setText(
                parent.getContext().getString(R.string.reader_surah, verse.surahNameArabic()));
        views.verse.setVerse(verse.drawable());
        return views.getRoot();
    }
}
