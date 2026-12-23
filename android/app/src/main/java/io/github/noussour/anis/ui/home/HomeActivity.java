package io.github.noussour.anis.ui.home;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import io.github.noussour.anis.R;
import io.github.noussour.anis.data.MushafIndex;
import io.github.noussour.anis.databinding.ActivityHomeBinding;
import io.github.noussour.anis.domain.Account;
import io.github.noussour.anis.domain.City;
import io.github.noussour.anis.domain.PrayerClock;
import io.github.noussour.anis.domain.PrayerDraft;
import io.github.noussour.anis.domain.Qibla;
import io.github.noussour.anis.domain.Schedule;
import io.github.noussour.anis.ui.Screen;
import io.github.noussour.anis.ui.Words;
import io.github.noussour.anis.ui.group.GroupsActivity;
import io.github.noussour.anis.ui.khatma.KhatmaActivity;
import io.github.noussour.anis.ui.khatma.KhatmaFormActivity;
import io.github.noussour.anis.ui.khatma.KhatmaState;
import io.github.noussour.anis.ui.khatma.PlanActivity;
import io.github.noussour.anis.ui.prayer.PrayersActivity;
import io.github.noussour.anis.ui.prayer.QiblaActivity;
import io.github.noussour.anis.ui.quran.QuranActivity;
import io.github.noussour.anis.ui.quran.ReaderActivity;
import io.github.noussour.anis.ui.settings.SettingsActivity;
import io.github.noussour.anis.ui.tarawih.PrepareActivity;
import io.github.noussour.anis.ui.tarawih.SummaryActivity;

/** Main screen: tonight first, then the other parts of the app. */
public class HomeActivity extends Screen {
    private ActivityHomeBinding views;

    /**
     * What the screen shows. {@code account} is null for a guest. {@code khatma} is null for a
     * person without an active khatma.
     */
    private record State(Account account, KhatmaState khatma, MushafIndex index) {}

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        views = ActivityHomeBinding.inflate(getLayoutInflater());
        showSection(views.getRoot(), views.sections.getRoot(), R.id.section_home);
        views.tonight.setVisibility(View.INVISIBLE);
        views.settings.setOnClickListener(
                view -> startActivity(new Intent(this, SettingsActivity.class)));
        views.reading.setOnClickListener(view -> ReaderActivity.open(this, 0));
        views.search.setOnClickListener(view -> QuranActivity.openSearch(this));
        views.qibla.setOnClickListener(
                view -> startActivity(new Intent(this, QiblaActivity.class)));
        views.nextPrayer.setOnClickListener(
                view -> startActivity(new Intent(this, PrayersActivity.class)));
        views.confirm.setOnClickListener(view -> SummaryActivity.open(this));
        views.groups.setOnClickListener(
                view -> startActivity(new Intent(this, GroupsActivity.class)));
    }

    @Override
    protected void onResume() {
        super.onResume();
        views.day.setText(new Words(this).day(app.now().toLocalDate()));
        showPrayers();
        load(this::read, this::show);
    }

    private State read() throws Exception {
        Account account = app.accounts().current();
        return new State(
                account,
                account == null ? KhatmaState.example(app) : KhatmaState.current(app, account.id()),
                app.quran().index());
    }

    private void show(State state) {
        views.greeting.setText(
                state.account() == null
                        ? getString(R.string.home_greeting)
                        : getString(R.string.home_greeting_name, state.account().name()));
        showTonight(state);
        showReading(state.index());
        PrayerDraft draft = app.drafts().read();
        boolean waiting =
                draft != null
                        && !draft.isExample()
                        && state.account() != null
                        && draft.userId() == state.account().id();
        views.unconfirmed.setVisibility(waiting ? View.VISIBLE : View.GONE);
        views.tonight.setVisibility(View.VISIBLE);
    }

    private void showPrayers() {
        Words words = new Words(this);
        City city = app.prayers().city(app.settings().city());
        PrayerClock.Next next = new PrayerClock(city, app.prayers().method()).next(app.instant());
        views.nextPrayerText.setText(
                getString(
                        R.string.home_next_prayer,
                        words.prayer(next.prayer()),
                        words.time(next.time()),
                        words.duration(next.left())));
        long bearing = Math.round(Qibla.trueBearing(city.latitude(), city.longitude()));
        views.qiblaDetail.setText(getString(R.string.home_qibla_detail, bearing));
    }

    private void showReading(MushafIndex index) {
        int last = app.settings().readingVerse();
        boolean started = last > 0 && last <= index.verses();
        views.readingTitle.setText(started ? R.string.home_reading : R.string.home_reading_start);
        views.readingDetail.setText(
                started ? new Words(this).place(index, last) : getString(R.string.quran_riwaya));
    }

    private void showTonight(State state) {
        KhatmaState khatma = state.khatma();
        Schedule.Entry next = khatma == null ? null : khatma.schedule().nextEntry();
        boolean guest = state.account() == null;
        views.tonightProgress.setVisibility(khatma == null || guest ? View.GONE : View.VISIBLE);
        if (khatma == null) {
            views.tonightLabel.setText(R.string.home_tonight);
            views.tonightRange.setText(R.string.home_no_khatma);
            views.tonightPages.setText(R.string.home_no_khatma_body);
            views.plan.setVisibility(View.GONE);
            views.pray.setVisibility(View.VISIBLE);
            views.pray.setText(R.string.home_create);
            views.pray.setIconResource(R.drawable.ic_plus);
            views.pray.setOnClickListener(
                    view -> startActivity(new Intent(this, KhatmaFormActivity.class)));
            return;
        }
        Words words = new Words(this);
        views.pray.setVisibility(next == null ? View.GONE : View.VISIBLE);
        views.pray.setText(R.string.home_pray);
        views.pray.setIconResource(R.drawable.ic_arch);
        views.pray.setOnClickListener(view -> PrepareActivity.open(this, khatma.khatma().id()));
        views.plan.setVisibility(View.VISIBLE);
        views.plan.setOnClickListener(view -> {
            if (guest) {
                startActivity(new Intent(this, PlanActivity.class));
            } else {
                KhatmaActivity.open(this, khatma.khatma().id());
            }
        });
        if (next == null) {
            views.tonightLabel.setText(khatma.khatma().name());
            views.tonightRange.setText(R.string.khatma_over_title);
            views.tonightPages.setText(R.string.khatma_over_body);
            return;
        }
        views.tonightLabel.setText(
                guest
                        ? getString(R.string.home_example)
                        : getString(
                                R.string.two_facts,
                                khatma.khatma().name(),
                                getString(
                                        R.string.night_of,
                                        next.night(),
                                        khatma.khatma().nights())));
        views.tonightRange.setText(
                words.range(khatma.index(), next.verses().start(), next.verses().end()));
        views.tonightPages.setText(
                words.pages(khatma.index(), next.verses().start(), next.verses().end()));
        views.tonightProgress.setProgress(khatma.khatma().percent());
    }
}
