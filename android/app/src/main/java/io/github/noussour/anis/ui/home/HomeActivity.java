package io.github.noussour.anis.ui.home;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.graphics.Rect;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.DrawableRes;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import io.github.noussour.anis.R;
import io.github.noussour.anis.data.MushafIndex;
import io.github.noussour.anis.data.Settings;
import io.github.noussour.anis.databinding.ActivityHomeBinding;
import io.github.noussour.anis.databinding.ViewSecondBinding;
import io.github.noussour.anis.domain.Account;
import io.github.noussour.anis.domain.KhatmaKind;
import io.github.noussour.anis.domain.Moon;
import io.github.noussour.anis.domain.Prayer;
import io.github.noussour.anis.domain.PrayerClock;
import io.github.noussour.anis.domain.PrayerDraft;
import io.github.noussour.anis.domain.Schedule;
import io.github.noussour.anis.domain.SkyHour;
import io.github.noussour.anis.ui.LargeText;
import io.github.noussour.anis.ui.Room;
import io.github.noussour.anis.ui.Screen;
import io.github.noussour.anis.ui.Words;
import io.github.noussour.anis.ui.group.GroupsActivity;
import io.github.noussour.anis.ui.khatma.KhatmaActivity;
import io.github.noussour.anis.ui.khatma.KhatmaFormActivity;
import io.github.noussour.anis.ui.khatma.KhatmaState;
import io.github.noussour.anis.ui.prayer.EveryMinute;
import io.github.noussour.anis.ui.prayer.Locator;
import io.github.noussour.anis.ui.prayer.NextPrayer;
import io.github.noussour.anis.ui.prayer.PrayerIcon;
import io.github.noussour.anis.ui.prayer.PrayerRows;
import io.github.noussour.anis.ui.prayer.QiblaActivity;
import io.github.noussour.anis.ui.prayer.Reminder;
import io.github.noussour.anis.ui.quran.ReaderActivity;
import io.github.noussour.anis.ui.tarawih.KnownSurahsActivity;
import io.github.noussour.anis.ui.tarawih.PrepareActivity;
import io.github.noussour.anis.ui.tarawih.SummaryActivity;
import java.time.Instant;

/**
 * Main screen: what to recite in the prayer of this hour (FR-081). The khatma comes second, except
 * in the night of its tarawih. Then the tools of the app.
 */
public class HomeActivity extends Screen {
    private ActivityHomeBinding views;
    private EveryMinute minutes;
    private ActivityResultLauncher<String> permission;

    /** Null until it was read once. */
    private State state;

    /**
     * What the screen shows. {@code account} is null for a guest. {@code khatma} is null for a
     * person without an active khatma. {@code waiting} was not confirmed, or is null. {@code
     * ribbon} is the verse where reading stopped, or 0.
     */
    private record State(
            Account account,
            KhatmaState khatma,
            PrayerDraft waiting,
            MushafIndex index,
            int ribbon) {}

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        views = ActivityHomeBinding.inflate(getLayoutInflater());
        showSection(views.getRoot(), R.id.section_home);
        darkenStatusBar();
        minutes = new EveryMinute(this, this::showHour);
        LargeText.stack(views.nextWords);
        LargeText.pair(views.tools);
        views.tonight.setVisibility(View.INVISIBLE);
        views.known.setOnClickListener(view -> KnownSurahsActivity.open(this));
        views.qibla.setOnClickListener(view -> open(QiblaActivity.class));
        fill(
                views.knownRow,
                R.drawable.ic_heart,
                getString(R.string.home_known),
                view -> KnownSurahsActivity.open(this));
        fill(
                views.qiblaRow,
                R.drawable.ic_kaaba,
                getString(R.string.qibla_title),
                view -> open(QiblaActivity.class));
        views.nextPrayer.setOnClickListener(view -> openSection(R.id.section_prayers));
        views.times.setOnClickListener(view -> openSection(R.id.section_prayers));
        showTimes();
        views.groups.setOnClickListener(view -> open(GroupsActivity.class));
        permission =
                registerForActivityResult(
                        new ActivityResultContracts.RequestPermission(),
                        granted -> NextPrayer.refresh(app));
        if (NextPrayer.hasToAsk(app)) {
            askToShowNextPrayer();
        }
    }

    /** Once, and with the reason before the question of the system (FR-063). */
    private void askToShowNextPrayer() {
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.next_prayer_title)
                .setMessage(R.string.next_prayer_ask)
                .setNegativeButton(R.string.battery_later, null)
                .setPositiveButton(
                        R.string.next_prayer_allow,
                        (dialog, button) -> {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                permission.launch(Manifest.permission.POST_NOTIFICATIONS);
                            }
                        })
                .setOnDismissListener(dialog -> {
                    if (!isChangingConfigurations()) {
                        app.settings().setNotificationsAsked();
                    }
                })
                .show();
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
        showHour();
        load(
                this::read,
                read -> {
                    state = read;
                    show();
                });
    }

    @Override
    protected void onStop() {
        super.onStop();
        minutes.stop();
    }

    @Override
    protected void onStart() {
        super.onStart();
        minutes.start();
        Locator.follow(app, this::showHour);
        NextPrayer.refresh(app);
    }

    /** Everything that depends on the hour. Again each minute. */
    private void showHour() {
        views.moon.show(Moon.ofEvening(app.now().toLocalDate()));
        SkyHour hour = SkyHour.of(Reminder.clock(app).current(app.instant()));
        views.moon.show(hour);
        views.panes.showSky(hour);
        showNextPrayer();
        if (state != null) {
            show();
        }
    }

    private State read() throws Exception {
        Account account = app.accounts().current();
        long user = account == null ? Settings.GUEST : account.id();
        MushafIndex index = app.quran().index();
        int ribbon = app.settings().readingVerse(user);
        return account == null
                ? new State(null, KhatmaState.example(app), null, index, ribbon)
                : new State(
                        account,
                        KhatmaState.current(app, user),
                        app.drafts().read(user),
                        index,
                        ribbon);
    }

    private void showNextPrayer() {
        Words words = new Words(this);
        PrayerClock clock = Reminder.clock(app);
        Instant now = app.instant();
        PrayerRows.show(views.times, clock, now);
        PrayerClock.Start next = clock.next(now);
        views.nextIcon.setImageResource(PrayerIcon.of(next.prayer()));
        views.nextName.setText(words.prayer(next.prayer()));
        views.nextTime.setText(words.time(next.time()));
        views.nextLeft.setText(words.until(next, now));
    }

    private void show() {
        KhatmaState khatma = state.khatma();
        boolean own = khatma != null && !khatma.isExample();
        views.groups.setVisibility(state.account() == null ? View.GONE : View.VISIBLE);
        views.month.setVisibility(own ? View.VISIBLE : View.GONE);
        boolean few = state.account() == null && !own;
        views.tools.setVisibility(few ? View.GONE : View.VISIBLE);
        views.knownRow.getRoot().setVisibility(few ? View.VISIBLE : View.GONE);
        views.qiblaRow.getRoot().setVisibility(few ? View.VISIBLE : View.GONE);
        views.month.setOnClickListener(view -> KhatmaActivity.open(this, khatma.khatma().id()));
        views.tonightLabel.setVisibility(View.GONE);
        views.facts.setVisibility(View.GONE);
        views.started.setVisibility(View.GONE);
        views.second.getRoot().setVisibility(View.GONE);
        showReading(state.index(), state.ribbon());
        Prayer prayer = Reminder.clock(app).current(app.instant());
        if (state.waiting() != null) {
            views.tonightRange.setText(
                    state.waiting().kind() == KhatmaKind.DAILY
                            ? R.string.home_waiting_daily
                            : R.string.home_waiting);
            offer(
                    R.string.home_confirm,
                    R.drawable.ic_check,
                    view -> SummaryActivity.open(this, state.account().id()));
        } else if (khatma != null && khatma.comesFirst(prayer)) {
            showTarawih(khatma);
            showSecond(
                    prayerIcon(prayer),
                    prayerName(prayer),
                    null,
                    R.string.home_pray,
                    view -> PrepareActivity.prayNow(this));
        } else {
            views.tonightRange.setText(prayerName(prayer));
            showStart(prayer);
            offer(R.string.verses_pray, R.drawable.ic_arch, view -> PrepareActivity.prayNow(this));
            if (own) {
                showKhatma(khatma);
            }
        }
        views.tonight.setVisibility(View.VISIBLE);
    }

    /** When this prayer started. A voluntary one has no start. */
    private void showStart(@Nullable Prayer prayer) {
        if (prayer == null) {
            return;
        }
        Words words = new Words(this);
        PrayerClock.Start start = Reminder.clock(app).last(app.instant());
        views.started.setVisibility(View.VISIBLE);
        views.started.setText(
                getString(
                        R.string.two_facts,
                        words.time(start.time()),
                        words.since(start, app.instant())));
    }

    private void showTarawih(KhatmaState khatma) {
        Words words = new Words(this);
        Schedule.Entry next = khatma.schedule().nextEntry();
        views.tonightLabel.setVisibility(View.VISIBLE);
        views.tonightLabel.setText(
                khatma.isExample() ? getString(R.string.home_example) : place(khatma, next));
        views.tonightRange.setText(words.range(khatma.index(), next.verses()));
        views.facts.setVisibility(View.VISIBLE);
        words.showPages(views.pages, khatma.index(), next.verses());
        words.showRakaat(views.rakaat, next.verses().rakaaEnds().size());
        offer(
                R.string.home_pray,
                R.drawable.ic_arch,
                view -> PrepareActivity.open(this, khatma.khatma().id()));
    }

    /** Reading goes on where the ribbon is (FR-041). */
    private void showReading(MushafIndex index, int ribbon) {
        boolean started = ribbon > 0;
        fill(
                views.reading,
                started ? R.drawable.ic_bookmark_on : R.drawable.ic_bookmark,
                started ? new Words(this).place(index, ribbon) : getString(R.string.quran_title),
                started ? getString(R.string.home_stopped, index.firstPageOf(ribbon)) : null,
                started ? R.string.home_continue : R.string.home_read,
                view -> ReaderActivity.open(this, 0));
    }

    /** The khatma as one quiet line, under the prayer. */
    private void showKhatma(KhatmaState khatma) {
        Schedule.Entry next = khatma.schedule().nextEntry();
        boolean daily = khatma.khatma().kind() == KhatmaKind.DAILY;
        if (next == null) {
            showSecond(
                    R.drawable.ic_moon,
                    getString(daily ? R.string.khatma_over_daily : R.string.khatma_over),
                    null,
                    R.string.khatmas_new,
                    view -> open(KhatmaFormActivity.class));
        } else if (next.verses().isEmpty()) {
            showSecond(
                    R.drawable.ic_moon,
                    getString(R.string.night_nothing),
                    place(khatma, next),
                    R.string.home_month,
                    view -> KhatmaActivity.open(this, khatma.khatma().id()));
        } else {
            showSecond(
                    daily ? R.drawable.ic_quran : R.drawable.ic_arch,
                    new Words(this).range(khatma.index(), next.verses()),
                    place(khatma, next),
                    daily ? R.string.home_read : R.string.home_pray,
                    view -> PrepareActivity.open(this, khatma.khatma().id()));
        }
    }

    private String place(KhatmaState khatma, Schedule.Entry next) {
        boolean daily = khatma.khatma().kind() == KhatmaKind.DAILY;
        return getString(
                daily ? R.string.day_of : R.string.night_of,
                next.night(),
                khatma.khatma().nights());
    }

    private String prayerName(@Nullable Prayer prayer) {
        return prayer == null ? getString(R.string.pray_voluntary) : new Words(this).prayer(prayer);
    }

    @DrawableRes
    private static int prayerIcon(@Nullable Prayer prayer) {
        return prayer == null ? R.drawable.ic_moon : PrayerIcon.of(prayer);
    }

    private void offer(@StringRes int action, @DrawableRes int icon, View.OnClickListener run) {
        views.pray.setText(action);
        views.pray.setIconResource(icon);
        views.pray.setOnClickListener(run);
    }

    private void showSecond(
            @DrawableRes int icon,
            String title,
            @Nullable String caption,
            @StringRes int action,
            View.OnClickListener run) {
        views.second.getRoot().setVisibility(View.VISIBLE);
        fill(views.second, icon, title, caption, action, run);
    }

    /** A row that only opens a screen. */
    private static void fill(
            ViewSecondBinding line, @DrawableRes int icon, String title, View.OnClickListener run) {
        line.icon.setImageResource(icon);
        line.title.setText(title);
        line.caption.setVisibility(View.GONE);
        line.action.setVisibility(View.GONE);
        line.row.setOnClickListener(run);
    }

    private static void fill(
            ViewSecondBinding line,
            @DrawableRes int icon,
            String title,
            @Nullable String caption,
            @StringRes int action,
            View.OnClickListener run) {
        line.icon.setImageResource(icon);
        line.title.setText(title);
        line.caption.setVisibility(caption == null ? View.GONE : View.VISIBLE);
        line.caption.setText(caption);
        line.action.setText(action);
        line.row.setOnClickListener(run);
    }
}
