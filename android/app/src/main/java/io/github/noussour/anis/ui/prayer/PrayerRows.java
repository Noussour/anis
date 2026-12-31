package io.github.noussour.anis.ui.prayer;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.TableLayout;
import io.github.noussour.anis.R;
import io.github.noussour.anis.databinding.ItemPrayerBinding;
import io.github.noussour.anis.domain.Prayer;
import io.github.noussour.anis.domain.PrayerClock;
import io.github.noussour.anis.domain.PrayerTimes;
import io.github.noussour.anis.ui.LargeText;
import io.github.noussour.anis.ui.Words;
import java.time.Instant;
import java.time.LocalDate;

/** The times of a day, one row for each prayer. */
public final class PrayerRows {
    private PrayerRows() {}

    /** What each row gets beside its time. */
    interface OnRow {
        void show(Prayer prayer, ItemPrayerBinding row);
    }

    /** The day of {@code now}, with the minutes since the last prayer and until the next one. */
    public static void show(TableLayout table, PrayerClock clock, Instant now) {
        Words words = new Words(table.getContext());
        PrayerClock.Start next = clock.next(now);
        // After midnight, the last prayer is the Isha of yesterday, which is not in the table.
        PrayerClock.Start last = clock.last(now);
        LocalDate today = clock.today(now);
        Prayer begun = last.day().equals(today) ? last.prayer() : null;
        show(
                table,
                clock.times(today),
                next.prayer(),
                (prayer, row) -> {
                    // Every row keeps the column, so that the times stay in line.
                    row.left.setVisibility(View.INVISIBLE);
                    if (prayer == next.prayer()) {
                        row.left.setVisibility(View.VISIBLE);
                        row.left.setText(words.until(next, now));
                        row.left.setTextColor(row.name.getTextColors());
                    } else if (prayer == begun) {
                        row.left.setVisibility(View.VISIBLE);
                        row.left.setText(words.since(last, now));
                    }
                });
    }

    static void show(TableLayout table, PrayerTimes times, Prayer next, OnRow onRow) {
        Context context = table.getContext();
        Words words = new Words(context);
        table.removeAllViews();
        for (Prayer prayer : Prayer.values()) {
            ItemPrayerBinding row =
                    ItemPrayerBinding.inflate(LayoutInflater.from(context), table, false);
            LargeText.stack(row.title);
            row.icon.setImageResource(PrayerIcon.of(prayer));
            row.name.setText(words.prayer(prayer));
            row.time.setText(words.time(times.of(prayer)));
            if (prayer == next) {
                row.icon.setImageTintList(context.getColorStateList(R.color.anis_accent_text));
                row.name.setTextAppearance(R.style.TextAppearance_Anis_Heading);
                row.time.setTextAppearance(R.style.TextAppearance_Anis_Heading);
            }
            // Sunrise is the end of Fajr, not a prayer.
            int colour =
                    context.getColor(
                            prayer == next
                                    ? R.color.anis_accent_text
                                    : prayer == Prayer.SUNRISE
                                            ? R.color.anis_text_muted
                                            : R.color.anis_text);
            row.name.setTextColor(colour);
            row.time.setTextColor(colour);
            onRow.show(prayer, row);
            table.addView(row.getRoot());
        }
    }
}
