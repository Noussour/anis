package io.github.noussour.anis.ui.home;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import androidx.annotation.DrawableRes;
import androidx.annotation.StringRes;
import io.github.noussour.anis.R;
import io.github.noussour.anis.data.MushafIndex;
import io.github.noussour.anis.data.Settings;
import io.github.noussour.anis.databinding.ActivityHomeBinding;
import io.github.noussour.anis.domain.Account;
import io.github.noussour.anis.domain.City;
import io.github.noussour.anis.domain.Moon;
import io.github.noussour.anis.domain.PrayerClock;
import io.github.noussour.anis.domain.Qibla;
import io.github.noussour.anis.domain.Schedule;
import io.github.noussour.anis.ui.LargeText;
import io.github.noussour.anis.ui.Screen;
import io.github.noussour.anis.ui.Words;
import io.github.noussour.anis.ui.group.GroupsActivity;
import io.github.noussour.anis.ui.khatma.KhatmaActivity;
import io.github.noussour.anis.ui.khatma.KhatmaFormActivity;
import io.github.noussour.anis.ui.khatma.KhatmaState;
import io.github.noussour.anis.ui.prayer.PrayerRows;
import io.github.noussour.anis.ui.prayer.PrayersActivity;
import io.github.noussour.anis.ui.prayer.QiblaActivity;
import io.github.noussour.anis.ui.prayer.Reminder;
import io.github.noussour.anis.ui.quran.ReaderActivity;
import io.github.noussour.anis.ui.sky.MoonCell;
import io.github.noussour.anis.ui.tarawih.PrepareActivity;
import io.github.noussour.anis.ui.tarawih.SummaryActivity;
import java.time.LocalDate;
import java.util.List;

/** Main screen: where the person stands tonight, then the tools of the app. */
public class HomeActivity extends Screen {
    /** Nights shown at once, this one in the middle. */
    private static final int NIGHTS = 7;

    private ActivityHomeBinding views;

    /**
     * What the screen shows. {@code account} is null for a guest. {@code khatma} is null for a
     * person without an active khatma. {@code waiting} is true when a prayer was not confirmed.
     * {@code reading} names the last verse read, and is empty before the first one.
     */
    private record State(
            Account account, KhatmaState khatma, boolean waiting, String reading, int groups) {}

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        views = ActivityHomeBinding.inflate(getLayoutInflater());
        showSection(views.getRoot(), R.id.section_home);
        darkenStatusBar();
        LargeText.stack(views.verses);
        views.tonight.setVisibility(View.INVISIBLE);
        views.reading.setOnClickListener(view -> ReaderActivity.open(this, 0));
        views.qibla.setOnClickListener(view -> open(QiblaActivity.class));
        views.nextPrayer.setOnClickListener(view -> open(PrayersActivity.class));
        views.groups.setOnClickListener(view -> open(GroupsActivity.class));
    }

    private void open(Class<? extends Activity> screen) {
        startActivity(new Intent(this, screen));
    }

    @Override
    protected void onResume() {
        super.onResume();
        showPrayers();
        City city = app.prayers().city(app.settings().city());
        long angle = Math.round(Qibla.trueBearing(city.latitude(), city.longitude()));
        views.qibla.setValue(getString(R.string.degrees, angle));
        load(this::read, this::show);
    }

    private State read() throws Exception {
        Account account = app.accounts().current();
        MushafIndex index = app.quran().index();
        int last = app.settings().readingVerse(account == null ? Settings.GUEST : account.id());
        String reading =
                last > 0 && last <= index.verses() ? new Words(this).place(index, last) : "";
        return account == null
                ? new State(null, KhatmaState.example(app), false, reading, 0)
                : new State(
                        account,
                        KhatmaState.current(app, account.id()),
                        app.drafts().read(account.id()) != null,
                        reading,
                        app.groups().all(account.id()).size());
    }

    private void showPrayers() {
        PrayerClock clock = Reminder.clock(app);
        PrayerRows.showBrief(
                views.nextPrayer,
                clock.times(clock.today(app.instant())),
                clock.next(app.instant()).prayer());
    }

    private void show(State state) {
        KhatmaState khatma = state.khatma();
        views.reading.setName(
                state.reading().isEmpty() ? R.string.reader_title : R.string.home_read);
        views.reading.setValue(state.reading());
        views.groups.setVisibility(state.account() == null ? View.GONE : View.VISIBLE);
        views.groups.setValue(state.groups() == 0 ? "" : new Words(this).number(state.groups()));
        Schedule.Entry next = khatma == null ? null : khatma.schedule().nextEntry();
        showSky(khatma, next);
        views.month.setVisibility(khatma == null ? View.GONE : View.VISIBLE);
        if (khatma != null) {
            showMonth(khatma);
        }
        if (state.waiting()) {
            showOnly(R.string.home_waiting);
            offer(
                    R.string.home_confirm,
                    R.drawable.ic_check,
                    view -> SummaryActivity.open(this, state.account().id()));
        } else if (next == null) {
            showOnly(khatma == null ? R.string.khatmas_first : R.string.khatma_over);
            offer(R.string.khatmas_new, R.drawable.ic_plus, view -> open(KhatmaFormActivity.class));
        } else if (next.verses().isEmpty()) {
            showOnly(R.string.night_nothing);
            views.pray.setVisibility(View.GONE);
        } else {
            showNight(khatma, next);
            offer(
                    R.string.home_pray,
                    R.drawable.ic_arch,
                    view -> PrepareActivity.open(this, khatma.khatma().id()));
        }
        views.tonight.setVisibility(View.VISIBLE);
    }

    /** The night and its date, or only the date when no night is planned. */
    private void showSky(KhatmaState khatma, Schedule.Entry next) {
        LocalDate date = next == null ? app.now().toLocalDate() : khatma.dateOf(next.night());
        String day = new Words(this).day(date);
        views.moon.show(Moon.ofEvening(date));
        views.tonightDate.setVisibility(next == null ? View.GONE : View.VISIBLE);
        views.tonightDate.setText(day);
        if (next == null) {
            views.tonightLabel.setText(day);
        } else if (khatma.isExample()) {
            views.tonightLabel.setText(R.string.home_example);
        } else {
            views.tonightLabel.setText(
                    getString(R.string.night_of, next.night(), khatma.khatma().nights()));
        }
    }

    /** The nights around the next one, or the last ones when nothing is left. */
    private void showMonth(KhatmaState khatma) {
        List<Schedule.Entry> nights = khatma.schedule().nights();
        int next = khatma.schedule().next();
        int middle = next == 0 ? nights.size() : next;
        int start = Math.max(0, Math.min(middle - 1 - NIGHTS / 2, nights.size() - NIGHTS));
        views.month.removeAllViews();
        for (Schedule.Entry entry :
                nights.subList(start, Math.min(start + NIGHTS, nights.size()))) {
            Moon moon = Moon.ofEvening(khatma.dateOf(entry.night()));
            MoonCell cell = new MoonCell(this, entry.night(), entry.state(), moon, true);
            // The row is one button, and the next screen says the state of each night.
            cell.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            views.month.addView(cell);
        }
        views.month.setOnClickListener(view -> KhatmaActivity.open(this, khatma.khatma().id()));
    }

    private void showNight(KhatmaState khatma, Schedule.Entry next) {
        Words words = new Words(this);
        views.tonightRange.setText(words.tonight(khatma.index(), next.verses()));
        views.facts.setVisibility(View.VISIBLE);
        views.facts.setText(words.length(khatma.index(), next.verses()));
    }

    private void showOnly(@StringRes int title) {
        views.facts.setVisibility(View.GONE);
        views.tonightRange.setText(title);
    }

    private void offer(@StringRes int action, @DrawableRes int icon, View.OnClickListener run) {
        views.pray.setVisibility(View.VISIBLE);
        views.pray.setText(action);
        views.pray.setIconResource(icon);
        views.pray.setOnClickListener(run);
    }
}
