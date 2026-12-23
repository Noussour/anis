package io.github.noussour.anis.ui.home;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import io.github.noussour.anis.R;
import io.github.noussour.anis.data.MushafIndex;
import io.github.noussour.anis.databinding.ActivityHomeBinding;
import io.github.noussour.anis.domain.Account;
import io.github.noussour.anis.domain.KhatmaForm;
import io.github.noussour.anis.domain.Mushaf;
import io.github.noussour.anis.domain.Night;
import io.github.noussour.anis.domain.Planner;
import io.github.noussour.anis.ui.Screen;
import io.github.noussour.anis.ui.Words;
import io.github.noussour.anis.ui.plan.PlanActivity;

/** Main screen: tonight first, then the other parts of the app. */
public class HomeActivity extends Screen {
    private ActivityHomeBinding views;

    /** What the screen shows. {@code account} is null for a guest. */
    private record State(Account account, MushafIndex index, Night tonight) {}

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        views = ActivityHomeBinding.inflate(getLayoutInflater());
        showSection(views.getRoot(), views.sections.getRoot(), R.id.section_home);
        views.plan.setOnClickListener(view -> startActivity(new Intent(this, PlanActivity.class)));
        views.tonightProgress.setVisibility(View.GONE);
        views.settings.setVisibility(View.GONE);
        views.tiles.setVisibility(View.GONE);
    }

    @Override
    protected void onResume() {
        super.onResume();
        views.day.setText(new Words(this).day(app.now().toLocalDate()));
        load(this::read, this::show);
    }

    private State read() throws Exception {
        Mushaf mushaf = app.quran().mushaf();
        Night first =
                new Planner(mushaf)
                        .plan(
                                0,
                                mushaf.last(),
                                KhatmaForm.DEFAULT_NIGHTS,
                                KhatmaForm.DEFAULT_RAKAAT)
                        .get(0);
        return new State(app.accounts().current(), app.quran().index(), first);
    }

    private void show(State state) {
        Words words = new Words(this);
        views.greeting.setText(
                state.account() == null
                        ? getString(R.string.home_greeting)
                        : getString(R.string.home_greeting_name, state.account().name()));
        views.tonightLabel.setText(R.string.home_example);
        views.tonightRange.setText(
                words.range(state.index(), state.tonight().start(), state.tonight().end()));
        views.tonightPages.setText(
                words.pages(state.index(), state.tonight().start(), state.tonight().end()));
    }
}
