package io.github.noussour.anis.ui.plan;

import android.os.Bundle;
import android.view.View;
import io.github.noussour.anis.data.QuranDatabase;
import io.github.noussour.anis.data.Verse;
import io.github.noussour.anis.databinding.ActivityPlanBinding;
import io.github.noussour.anis.databinding.FooterPlanBinding;
import io.github.noussour.anis.databinding.HeaderPlanBinding;
import io.github.noussour.anis.domain.Mushaf;
import io.github.noussour.anis.domain.Night;
import io.github.noussour.anis.domain.Planner;
import io.github.noussour.anis.ui.Screen;
import java.io.IOException;
import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.List;

/** Shows where each night of a full khatma stops. */
public class PlanActivity extends Screen {
    private static final int NIGHTS = 29;
    private static final int RAKAAT = 8;
    private static final int PAGES = 604;

    private ActivityPlanBinding views;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        views = ActivityPlanBinding.inflate(getLayoutInflater());
        show(views.getRoot(), views.toolbar);

        HeaderPlanBinding header =
                HeaderPlanBinding.inflate(getLayoutInflater(), views.nights, false);
        NumberFormat numbers =
                NumberFormat.getInstance(getResources().getConfiguration().getLocales().get(0));
        header.nights.setText(numbers.format(NIGHTS));
        header.rakaat.setText(numbers.format(RAKAAT));
        header.pages.setText(numbers.format(PAGES));
        views.nights.addHeaderView(header.getRoot(), null, false);
        views.nights.addFooterView(
                FooterPlanBinding.inflate(getLayoutInflater(), views.nights, false).getRoot(),
                null,
                false);

        load(() -> rows(app.quran()), this::show);
    }

    @Override
    protected void onFailure(Exception e) {
        views.loading.setVisibility(View.GONE);
        views.nights.setVisibility(View.GONE);
        views.failure.setVisibility(View.VISIBLE);
    }

    private static List<NightRow> rows(QuranDatabase quran) throws IOException {
        Mushaf mushaf = quran.mushaf();
        List<NightRow> rows = new ArrayList<>(NIGHTS);
        for (Night night : new Planner(mushaf).plan(0, mushaf.last(), NIGHTS, RAKAAT)) {
            Verse end = quran.verse(night.end());
            rows.add(
                    new NightRow(
                            rows.size() + 1,
                            end.surahNameArabic(),
                            end.surahNameLatin(),
                            end.number(),
                            end.pageLast()));
        }
        return rows;
    }

    private void show(List<NightRow> rows) {
        views.loading.setVisibility(View.GONE);
        views.nights.setAdapter(new NightAdapter(rows));
    }
}
