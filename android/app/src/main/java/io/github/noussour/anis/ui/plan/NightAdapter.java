package io.github.noussour.anis.ui.plan;

import android.content.res.Resources;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import io.github.noussour.anis.R;
import io.github.noussour.anis.databinding.ItemNightBinding;
import java.text.NumberFormat;
import java.util.List;
import java.util.Locale;

/** Custom adapter with recycled rows. */
final class NightAdapter extends BaseAdapter {
    private final List<NightRow> rows;

    NightAdapter(List<NightRow> rows) {
        this.rows = List.copyOf(rows);
    }

    @Override
    public int getCount() {
        return rows.size();
    }

    @Override
    public NightRow getItem(int position) {
        return rows.get(position);
    }

    @Override
    public long getItemId(int position) {
        return getItem(position).night();
    }

    @Override
    public boolean isEnabled(int position) {
        return false; // Rows only inform for now.
    }

    @Override
    public View getView(int position, View recycled, ViewGroup parent) {
        ItemNightBinding views;
        if (recycled == null) {
            views =
                    ItemNightBinding.inflate(
                            LayoutInflater.from(parent.getContext()), parent, false);
            views.getRoot().setTag(views);
        } else {
            views = (ItemNightBinding) recycled.getTag();
        }
        NightRow row = getItem(position);
        Resources resources = parent.getResources();
        Locale locale = resources.getConfiguration().getLocales().get(0);
        boolean english = locale.getLanguage().equals("en");
        views.number.setText(NumberFormat.getInstance(locale).format(row.night()));
        views.number.setContentDescription(resources.getString(R.string.plan_night, row.night()));
        views.stop.setText(
                resources.getString(
                        R.string.plan_stop,
                        english ? row.surahLatin() : row.surahArabic(),
                        row.verse()));
        views.page.setText(resources.getString(R.string.plan_page, row.page()));
        return views.getRoot();
    }
}
