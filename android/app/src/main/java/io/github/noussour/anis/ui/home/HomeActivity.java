package io.github.noussour.anis.ui.home;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Rect;
import android.os.Bundle;
import android.view.View;
import androidx.annotation.DrawableRes;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import io.github.noussour.anis.R;
import io.github.noussour.anis.databinding.ActivityHomeBinding;
import io.github.noussour.anis.domain.Account;
import io.github.noussour.anis.domain.KhatmaKind;
import io.github.noussour.anis.domain.Moon;
import io.github.noussour.anis.domain.PrayerClock;
import io.github.noussour.anis.domain.PrayerDraft;
import io.github.noussour.anis.domain.Schedule;
import io.github.noussour.anis.ui.LargeText;
import io.github.noussour.anis.ui.Room;
import io.github.noussour.anis.ui.Screen;
import io.github.noussour.anis.ui.Words;
import io.github.noussour.anis.ui.group.GroupsActivity;
import io.github.noussour.anis.ui.khatma.KhatmaActivity;
import io.github.noussour.anis.ui.khatma.KhatmaFormActivity;
import io.github.noussour.anis.ui.khatma.KhatmaState;
import io.github.noussour.anis.ui.prayer.PrayerIcon;
import io.github.noussour.anis.ui.prayer.PrayerRows;
import io.github.noussour.anis.ui.prayer.QiblaActivity;
import io.github.noussour.anis.ui.prayer.Reminder;
import io.github.noussour.anis.ui.quran.ReaderActivity;
import io.github.noussour.anis.ui.tarawih.PrepareActivity;
import io.github.noussour.anis.ui.tarawih.SummaryActivity;

/** Main screen: where the person stands today, then the tools of the app. */
public class HomeActivity extends Screen {
    private ActivityHomeBinding views;

    /**
     * What the screen shows. {@code account} is null for a guest. {@code khatma} is null for a
     * person without an active khatma. {@code waiting} was not confirmed, or is null.
     */
    private record State(Account account, KhatmaState khatma, PrayerDraft waiting) {}

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        views = ActivityHomeBinding.inflate(getLayoutInflater());
        showSection(views.getRoot(), R.id.section_home);
        darkenStatusBar();
        LargeText.stack(views.nextPrayer);
        views.tonight.setVisibility(View.INVISIBLE);
        views.reading.setOnClickListener(view -> ReaderActivity.open(this, 0));
        views.prayNow.setOnClickListener(view -> PrepareActivity.prayNow(this));
        views.qibla.setOnClickListener(view -> open(QiblaActivity.class));
        views.nextPrayer.setOnClickListener(view -> openSection(R.id.section_prayers));
        views.times.setOnClickListener(view -> openSection(R.id.section_prayers));
        showTimes();
        views.groups.setOnClickListener(view -> open(GroupsActivity.class));
    }

    @Override
    protected void onFold(@Nullable Rect fold) {
        super.onFold(fold);
        showTimes();
    }

    /** The whole day where there is room for it, or only the next prayer. */
    private void showTimes() {
        boolean wholeDay = views.panes.isBeside() ? !Room.isLow(this) : Room.isTall(this);
        views.nextPrayer.setVisibility(wholeDay ? View.GONE : View.VISIBLE);
        views.times.setVisibility(wholeDay ? View.VISIBLE : View.GONE);
    }

    private void open(Class<? extends Activity> screen) {
        startActivity(new Intent(this, screen));
    }

    @Override
    protected void onResume() {
        super.onResume();
        views.moon.show(Moon.ofEvening(app.now().toLocalDate()));
        showNextPrayer();
        load(this::read, this::show);
    }

    private State read() throws Exception {
        Account account = app.accounts().current();
        return account == null
                ? new State(null, KhatmaState.example(app), null)
                : new State(
                        account,
                        KhatmaState.current(app, account.id()),
                        app.drafts().read(account.id()));
    }

    private void showNextPrayer() {
        Words words = new Words(this);
        PrayerClock clock = Reminder.clock(app);
        PrayerClock.Next next = clock.next(app.instant());
        PrayerRows.show(views.times, clock.times(clock.today(app.instant())), next.prayer());
        views.nextIcon.setImageResource(PrayerIcon.of(next.prayer()));
        views.nextName.setText(words.prayer(next.prayer()));
        views.nextTime.setText(words.time(next.time()));
        views.nextLeft.setText(words.duration(next.left()));
    }

    private void show(State state) {
        KhatmaState khatma = state.khatma();
        views.groups.setVisibility(state.account() == null ? View.GONE : View.VISIBLE);
        views.month.setVisibility(khatma == null ? View.GONE : View.VISIBLE);
        views.month.setOnClickListener(view -> KhatmaActivity.open(this, khatma.khatma().id()));
        Schedule.Entry next = khatma == null ? null : khatma.schedule().nextEntry();
        boolean daily = khatma != null && khatma.khatma().kind() == KhatmaKind.DAILY;
        if (state.waiting() != null) {
            showOnly(
                    state.waiting().kind() == KhatmaKind.DAILY
                            ? R.string.home_waiting_daily
                            : R.string.home_waiting);
            offer(
                    R.string.home_confirm,
                    R.drawable.ic_check,
                    view -> SummaryActivity.open(this, state.account().id()));
        } else if (next == null) {
            if (khatma == null) {
                showOnly(R.string.khatmas_first);
            } else {
                showOnly(daily ? R.string.khatma_over_daily : R.string.khatma_over);
            }
            offer(R.string.khatmas_new, R.drawable.ic_plus, view -> open(KhatmaFormActivity.class));
        } else if (next.verses().isEmpty()) {
            showOnly(R.string.night_nothing);
            views.pray.setVisibility(View.GONE);
        } else {
            showNight(khatma, next);
            offer(
                    daily ? R.string.home_read : R.string.home_pray,
                    daily ? R.drawable.ic_quran : R.drawable.ic_arch,
                    view -> PrepareActivity.open(this, khatma.khatma().id()));
        }
        views.tonight.setVisibility(View.VISIBLE);
    }

    private void showNight(KhatmaState khatma, Schedule.Entry next) {
        Words words = new Words(this);
        boolean daily = khatma.khatma().kind() == KhatmaKind.DAILY;
        views.tonightLabel.setVisibility(View.VISIBLE);
        views.tonightLabel.setText(
                khatma.isExample()
                        ? getString(R.string.home_example)
                        : getString(
                                daily ? R.string.day_of : R.string.night_of,
                                next.night(),
                                khatma.khatma().nights()));
        views.tonightRange.setText(words.range(khatma.index(), next.verses()));
        views.facts.setVisibility(View.VISIBLE);
        words.showPages(views.pages, khatma.index(), next.verses());
        words.showRakaat(views.rakaat, daily ? 0 : next.verses().rakaaEnds().size());
    }

    private void showOnly(@StringRes int title) {
        views.tonightLabel.setVisibility(View.GONE);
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
