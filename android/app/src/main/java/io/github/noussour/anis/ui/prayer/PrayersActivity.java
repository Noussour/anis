package io.github.noussour.anis.ui.prayer;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.Bundle;
import android.view.View;
import androidx.core.content.ContextCompat;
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
import io.github.noussour.anis.ui.Words;
import java.time.Instant;
import java.time.LocalDate;

/**
 * Times of today for one city, computed on the phone, and how each prayer is announced. The
 * notifications, the reminders and the qibla are one tap away.
 */
public class PrayersActivity extends NotifyingScreen {
    /** The system sends this every minute, only while the screen is visible. */
    private final BroadcastReceiver everyMinute =
            new BroadcastReceiver() {
                @Override
                public void onReceive(Context context, Intent intent) {
                    showTimes();
                }
            };

    private ActivityPrayersBinding views;
    private Countdown countdown;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        views = ActivityPrayersBinding.inflate(getLayoutInflater());
        showSection(views.getRoot(), R.id.section_prayers);
        darkenStatusBar();
        countdown = new Countdown(app, this::showTimes);
        views.unverified.setVisibility(
                app.prayers().method().verified() ? View.GONE : View.VISIBLE);
        views.unverified.setOnClickListener(
                view -> Ask.tell(this, R.string.prayers_unverified, R.string.prayers_about));
        views.city.setOnClickListener(view -> startActivity(new Intent(this, CityActivity.class)));
        views.notifications.setOnClickListener(
                view -> startActivity(new Intent(this, AdhanActivity.class)));
        views.reminders.setOnClickListener(
                view -> startActivity(new Intent(this, RemindersActivity.class)));
        views.qibla.setOnClickListener(
                view -> startActivity(new Intent(this, QiblaActivity.class)));
    }

    @Override
    protected void onStart() {
        super.onStart();
        ContextCompat.registerReceiver(
                this,
                everyMinute,
                new IntentFilter(Intent.ACTION_TIME_TICK),
                ContextCompat.RECEIVER_NOT_EXPORTED);
        Locator.follow(app, this::showTimes);
    }

    @Override
    protected void onStop() {
        super.onStop();
        unregisterReceiver(everyMinute);
    }

    @Override
    protected void onResume() {
        super.onResume();
        countdown.start();
        showChoices();
    }

    @Override
    protected void onPause() {
        super.onPause();
        countdown.stop();
    }

    private void showTimes() {
        Words words = new Words(this);
        PrayerClock clock = Reminder.clock(app);
        Instant now = app.instant();
        LocalDate today = clock.today(now);
        PrayerTimes times = clock.times(today);
        PrayerClock.Start start = clock.countdown(now).start();
        views.city.setText(words.city(app.prayers().city(app.settings().city())));
        views.nextName.setText(words.prayer(start.prayer()));
        views.nextTime.setText(words.time(start.time()));
        countdown.into(views.nextLeft, true);
        Prayer next = clock.next(now).prayer();
        views.arc.show(times, clock.hour(now), next, Moon.ofEvening(today));
        PrayerRows.show(views.times, times, next, (prayer, row) -> showCall(prayer, today, row));
    }

    @Override
    protected void showChoices() {
        showTimes();
    }

    /** The icon in a row of the table: the three ways to announce that prayer. */
    private void showCall(Prayer prayer, LocalDate today, ItemPrayerBinding row) {
        Words words = new Words(this);
        Call call = Call.of(prayer, today);
        CallMode mode = app.settings().callMode(call);
        row.call.setVisibility(View.VISIBLE);
        row.call.setIconResource(CallIcon.of(mode));
        row.call.setContentDescription(
                getString(R.string.adhan_state, words.call(call), words.callMode(mode)));
        row.call.setOnClickListener(view -> chooseMode(call));
    }

    private void chooseMode(Call call) {
        Words words = new Words(this);
        CallMode[] modes = CallMode.values();
        String[] names = new String[modes.length];
        for (int i = 0; i < names.length; i++) {
            names[i] = words.callMode(modes[i]);
        }
        new MaterialAlertDialogBuilder(this)
                .setTitle(words.call(call))
                .setSingleChoiceItems(
                        names,
                        app.settings().callMode(call).ordinal(),
                        (dialog, position) -> {
                            dialog.dismiss();
                            setCallMode(call, modes[position]);
                        })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }
}
