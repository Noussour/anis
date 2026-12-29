package io.github.noussour.anis.ui.prayer;

import android.content.Context;
import android.view.LayoutInflater;
import android.widget.TableLayout;
import android.widget.TextView;
import io.github.noussour.anis.R;
import io.github.noussour.anis.databinding.ItemPrayerBinding;
import io.github.noussour.anis.domain.Prayer;
import io.github.noussour.anis.domain.PrayerTimes;
import io.github.noussour.anis.ui.Words;

/** The times of a day, one row for each prayer. */
public final class PrayerRows {
    private PrayerRows() {}

    /** Makes {@code next} stand out. Returns the place of its timer, which is hidden. */
    public static TextView show(TableLayout table, PrayerTimes times, Prayer next) {
        Context context = table.getContext();
        Words words = new Words(context);
        table.removeAllViews();
        TextView left = null;
        for (Prayer prayer : Prayer.values()) {
            ItemPrayerBinding row =
                    ItemPrayerBinding.inflate(LayoutInflater.from(context), table, false);
            row.icon.setImageResource(PrayerIcon.of(prayer));
            row.name.setText(words.prayer(prayer));
            row.time.setText(words.time(times.of(prayer)));
            if (prayer == next) {
                left = row.left;
                row.icon.setImageTintList(context.getColorStateList(R.color.anis_accent_text));
                row.name.setTextAppearance(R.style.TextAppearance_Anis_Heading);
                row.time.setTextAppearance(R.style.TextAppearance_Anis_Heading);
            }
            if (prayer == Prayer.SUNRISE) { // The end of Fajr, not a prayer.
                row.name.setTextColor(context.getColor(R.color.anis_text_muted));
                row.time.setTextColor(context.getColor(R.color.anis_text_muted));
            }
            table.addView(row.getRoot());
        }
        return left;
    }
}
