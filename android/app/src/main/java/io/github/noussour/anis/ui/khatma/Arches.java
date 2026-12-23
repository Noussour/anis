package io.github.noussour.anis.ui.khatma;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.ViewGroup;
import io.github.noussour.anis.R;
import io.github.noussour.anis.data.MushafIndex;
import io.github.noussour.anis.databinding.ItemRakaaBinding;
import io.github.noussour.anis.ui.Words;
import java.util.List;

/** The rak'at of one night as arches, each with the verse where it stops. */
final class Arches {
    private Arches() {}

    static void show(ViewGroup parent, MushafIndex index, int start, List<Integer> ends) {
        Context context = parent.getContext();
        Words words = new Words(context);
        parent.removeAllViews();
        for (int i = 0; i < ends.size(); i++) {
            // A short night may stop its first rak'at before the first verse.
            int end = Math.max(ends.get(i), 1);
            int before = i == 0 ? start + 1 : Math.max(ends.get(i - 1), 1);
            // The surah is written only when it changes.
            boolean sameSurah = i > 0 && index.surahOf(before).equals(index.surahOf(end));
            ItemRakaaBinding views =
                    ItemRakaaBinding.inflate(LayoutInflater.from(context), parent, false);
            views.number.setText(words.number(i + 1));
            views.stop.setText(
                    sameSurah ? words.number(index.numberOf(end)) : words.place(index, end));
            views.getRoot()
                    .setContentDescription(
                            context.getString(R.string.rakaa_stop, i + 1, words.place(index, end)));
            parent.addView(views.getRoot());
        }
    }
}
