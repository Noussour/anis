package io.github.noussour.anis.ui.prayer;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import androidx.core.view.ViewCompat;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import io.github.noussour.anis.R;
import io.github.noussour.anis.databinding.ActivityPrayersBinding;
import io.github.noussour.anis.databinding.ItemPrayerBinding;
import io.github.noussour.anis.domain.Call;
import io.github.noussour.anis.domain.CallMode;
import io.github.noussour.anis.domain.Moon;
import io.github.noussour.anis.domain.Prayer;
import io.github.noussour.anis.domain.PrayerClock;
import io.github.noussour.anis.domain.PrayerTimes;
import io.github.noussour.anis.ui.Ask;
import io.github.noussour.anis.ui.LargeText;
import io.github.noussour.anis.ui.Words;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;

/**
 * Times of today for one city, computed on the phone. A touch on a prayer opens how it is
 * announced. The other notifications and the qibla are one tap away.
 */
public class PrayersActivity extends NotifyingScreen {
    private ActivityPrayersBinding views;
    private EveryMinute minutes;

    /** Null until a prayer is touched. */
    private CallSheet sheet;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        views = ActivityPrayersBinding.inflate(getLayoutInflater());
        showSection(views.getRoot(), R.id.section_prayers);
        darkenStatusBar();
        minutes = new EveryMinute(this, this::showTimes);
        views.unverified.setVisibility(app.prayers().isVerified() ? View.GONE : View.VISIBLE);
        views.unverified.setOnClickListener(
                view -> Ask.tell(this, R.string.prayers_unverified, R.string.prayers_about));
        views.city.setOnClickListener(view -> startActivity(new Intent(this, CityActivity.class)));
        views.notifications.setOnClickListener(
                view -> startActivity(new Intent(this, AdhanActivity.class)));
        views.qibla.setOnClickListener(
                view -> startActivity(new Intent(this, QiblaActivity.class)));
        views.asr.setOnClickListener(view -> chooseAsr());
        if (LargeText.isOn(this)) {
            putFirstThingsFirst();
        }
    }

    /**
     * Very large text leaves no room for the picture. The next prayer and the warning about the
     * times stay in the first view (AC-060-1).
     */
    private void putFirstThingsFirst() {
        views.arc.setVisibility(View.GONE);
        moveToTop(views.ends, views.next);
        LargeText.stack(views.ends);
        views.nextName.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_START);
        views.nextLeft.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_START);
        moveToTop(views.day, views.unverified);
        views.links.setMaxColumns(1);
    }

    /** AC-060-5: the schools do not start Asr at the same time, and the person knows theirs. */
    private void chooseAsr() {
        CharSequence[] names = {
            getString(R.string.asr_standard_who), getString(R.string.asr_hanafi_who)
        };
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.asr_title)
                .setSingleChoiceItems(
                        names,
                        app.settings().hanafiAsr() ? 1 : 0,
                        (dialog, which) -> {
                            app.settings().setHanafiAsr(which == 1);
                            Alarms.schedule(app);
                            showTimes();
                            dialog.dismiss();
                        })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private static void moveToTop(ViewGroup parent, View child) {
        parent.removeView(child);
        parent.addView(child, 0);
    }

    @Override
    protected void onStart() {
        super.onStart();
        minutes.start();
        Locator.follow(app, this::showTimes);
    }

    @Override
    protected void onStop() {
        super.onStop();
        minutes.stop();
    }

    @Override
    protected void onResume() {
        super.onResume();
        showChoices();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (sheet != null) {
            sheet.close();
        }
    }

    private void showTimes() {
        Words words = new Words(this);
        PrayerClock clock = Reminder.clock(app);
        Instant now = app.instant();
        LocalDate today = clock.today(now);
        PrayerTimes times = clock.times(today);
        PrayerClock.Start last = clock.last(now);
        PrayerClock.Start next = clock.next(now);
        views.city.setText(words.city(app.prayers().city(app.settings().city())));
        int school = app.settings().hanafiAsr() ? R.string.asr_hanafi : R.string.asr_standard;
        views.asr.setText(
                getString(R.string.adhan_state, getString(R.string.asr_title), getString(school)));
        views.lastName.setText(words.call(last.call()));
        views.lastSince.setText(words.since(last, now));
        views.nextName.setText(words.call(next.call()));
        views.nextLeft.setText(words.until(next, now));
        views.arc.show(times, clock.hour(now), next.prayer(), Moon.ofEvening(today));
        // After midnight it is still the Isha of yesterday, which is not in the table.
        Prayer current = last.day().equals(today) ? clock.current(now) : null;
        PrayerRows.show(
                views.times,
                times,
                next.prayer(),
                (prayer, row) -> {
                    row.now.setVisibility(prayer == current ? View.VISIBLE : View.GONE);
                    showCall(Call.of(prayer, today), times.of(prayer), row);
                });
    }

    @Override
    protected void showChoices() {
        showTimes();
        if (sheet != null) {
            sheet.showChoices();
        }
    }

    /** What the phone does at this time, and the sheet where it changes. */
    private void showCall(Call call, LocalTime time, ItemPrayerBinding row) {
        CallMode mode = app.settings().callMode(call);
        row.name.setText(new Words(this).call(call));
        row.call.setVisibility(mode == CallMode.OFF ? View.INVISIBLE : View.VISIBLE);
        row.call.setImageResource(CallIcon.of(mode));
        row.open.setVisibility(View.VISIBLE);
        row.getRoot().setBackgroundResource(R.drawable.row_touch);
        ViewCompat.setStateDescription(row.getRoot(), new Words(this).callMode(mode));
        row.getRoot()
                .setOnClickListener(
                        view -> sheet = new CallSheet(this, app.settings(), call, time));
    }
}
