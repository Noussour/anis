package io.github.noussour.anis.ui.khatma;

import android.os.Bundle;
import android.view.View;
import io.github.noussour.anis.data.MushafIndex;
import io.github.noussour.anis.databinding.ActivityPlanBinding;
import io.github.noussour.anis.databinding.FooterPlanBinding;
import io.github.noussour.anis.databinding.HeaderPlanBinding;
import io.github.noussour.anis.ui.LargeText;
import io.github.noussour.anis.ui.Screen;
import io.github.noussour.anis.ui.Words;

/** The example plan of a guest: where each night of a full khatma stops. */
public class PlanActivity extends Screen {
    private ActivityPlanBinding views;
    private HeaderPlanBinding header;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        views = ActivityPlanBinding.inflate(getLayoutInflater());
        show(views.getRoot(), views.toolbar);
        header = HeaderPlanBinding.inflate(getLayoutInflater(), views.nights, false);
        LargeText.stack(header.figures);
        views.nights.addHeaderView(header.getRoot(), null, false);
        views.nights.addFooterView(
                FooterPlanBinding.inflate(getLayoutInflater(), views.nights, false).getRoot(),
                null,
                false);
        load(() -> KhatmaState.example(app), this::show);
    }

    private void show(KhatmaState example) {
        Words words = new Words(this);
        MushafIndex index = example.index();
        header.nights.setText(words.number(example.khatma().nights()));
        header.rakaat.setText(words.number(example.khatma().rakaat()));
        header.pages.setText(words.number(index.lastPageOf(index.verses())));
        views.loading.setVisibility(View.GONE);
        views.nights.setAdapter(new NightAdapter(example));
    }

    @Override
    protected void onFailure(Exception e) {
        views.loading.setVisibility(View.GONE);
        views.nights.setVisibility(View.GONE);
        views.failure.getRoot().setVisibility(View.VISIBLE);
    }
}
