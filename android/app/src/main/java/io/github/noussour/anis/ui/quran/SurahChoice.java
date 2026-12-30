package io.github.noussour.anis.ui.quran;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import io.github.noussour.anis.R;
import io.github.noussour.anis.data.Surah;
import io.github.noussour.anis.databinding.ItemSurahBinding;
import io.github.noussour.anis.ui.Words;
import java.util.List;

/** The surahs to go to from the reader, as in the list of the Quran. The one being read is gold. */
final class SurahChoice extends ArrayAdapter<Surah> {
    private final int current;
    private final Words words;

    SurahChoice(Context context, List<Surah> surahs, int current) {
        super(context, 0, surahs);
        this.current = current;
        words = new Words(context);
    }

    @NonNull
    @Override
    public View getView(int position, @Nullable View old, @NonNull ViewGroup parent) {
        ItemSurahBinding row =
                old == null
                        ? ItemSurahBinding.inflate(
                                LayoutInflater.from(parent.getContext()), parent, false)
                        : ItemSurahBinding.bind(old);
        Surah surah = getItem(position);
        int side = getContext().getResources().getDimensionPixelSize(R.dimen.space_6);
        row.getRoot().setPadding(side, 0, side, 0);
        row.number.setText(words.number(surah.number()));
        row.name.setText(words.surah(surah));
        row.page.setText(words.number(surah.page()));
        row.page.setContentDescription(getContext().getString(R.string.page, surah.page()));
        boolean read = surah.number() == current;
        row.name.setTextColor(
                getContext().getColor(read ? R.color.anis_accent_text : R.color.anis_text));
        return row.getRoot();
    }
}
