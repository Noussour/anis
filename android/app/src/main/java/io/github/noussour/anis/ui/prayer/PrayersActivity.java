package io.github.noussour.anis.ui.prayer;

import android.Manifest;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.View;
import android.widget.AdapterView;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.core.content.ContextCompat;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import io.github.noussour.anis.R;
import io.github.noussour.anis.databinding.ActivityPrayersBinding;
import io.github.noussour.anis.domain.City;
import io.github.noussour.anis.domain.Moon;
import io.github.noussour.anis.domain.PrayerClock;
import io.github.noussour.anis.domain.PrayerTimes;
import io.github.noussour.anis.ui.Ask;
import io.github.noussour.anis.ui.Fields;
import io.github.noussour.anis.ui.Screen;
import io.github.noussour.anis.ui.Words;
import io.github.noussour.anis.ui.tarawih.PrepareActivity;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.function.IntConsumer;

/** Times of today for one city, computed on the phone, and the reminder before tarawih. */
public class PrayersActivity extends Screen {
    private static final int[] LEADS = {5, 10, 15, 30, 45, 60};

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
    private ActivityResultLauncher<String> permission;
    private List<City> cities;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        views = ActivityPrayersBinding.inflate(getLayoutInflater());
        showSection(views.getRoot(), R.id.section_prayers);
        permission =
                registerForActivityResult(
                        new ActivityResultContracts.RequestPermission(),
                        granted -> {
                            if (granted) {
                                turnReminder(true);
                            } else {
                                explainBlocked();
                            }
                        });
        darkenStatusBar();
        countdown = new Countdown(app, this::showTimes);
        cities = app.prayers().cities();
        views.unverified.setVisibility(
                app.prayers().method().verified() ? View.GONE : View.VISIBLE);
        views.unverified.setOnClickListener(
                view -> Ask.tell(this, R.string.prayers_unverified, R.string.prayers_about));
        views.city.setOnClickListener(view -> chooseCity());
        views.prayNow.setOnClickListener(view -> PrepareActivity.prayNow(this));
        views.qibla.setOnClickListener(
                view -> startActivity(new Intent(this, QiblaActivity.class)));
        setUpReminder();
    }

    @Override
    protected void onStart() {
        super.onStart();
        ContextCompat.registerReceiver(
                this,
                everyMinute,
                new IntentFilter(Intent.ACTION_TIME_TICK),
                ContextCompat.RECEIVER_NOT_EXPORTED);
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
        showReminder();
    }

    @Override
    protected void onPause() {
        super.onPause();
        countdown.stop();
    }

    private void chooseCity() {
        Words words = new Words(this);
        String[] names = new String[cities.size()];
        int current = 0;
        for (int i = 0; i < names.length; i++) {
            names[i] = words.city(cities.get(i));
            if (cities.get(i).code().equals(app.settings().city())) {
                current = i;
            }
        }
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.field_city)
                .setSingleChoiceItems(
                        names,
                        current,
                        (dialog, position) -> {
                            Reminder.useCity(app, cities.get(position).code());
                            showTimes();
                            dialog.dismiss();
                        })
                .setNegativeButton(R.string.cancel, null)
                .show();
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
        views.arc.show(times, clock.hour(now), start.prayer(), Moon.ofEvening(today));
        PrayerRows.show(views.times, times, start.prayer());
    }

    private void setUpReminder() {
        Words words = new Words(this);
        List<String> choices = new ArrayList<>();
        int selected = 0;
        for (int i = 0; i < LEADS.length; i++) {
            choices.add(
                    getString(
                            R.string.reminder_lead, words.duration(Duration.ofMinutes(LEADS[i]))));
            if (LEADS[i] == app.settings().reminderLead()) {
                selected = i;
            }
        }
        Fields.fill(views.lead, choices, selected);
        views.lead.setOnItemSelectedListener(
                new OnChoice(position -> {
                    app.settings().setReminderLead(LEADS[position]);
                    Reminder.schedule(app);
                }));
        views.reminder.setOnClickListener(view -> onReminderTapped());
    }

    private void showReminder() {
        boolean on = app.settings().reminder() && Reminder.isAllowed(this);
        views.reminder.setChecked(on);
        views.lead.setVisibility(on ? View.VISIBLE : View.GONE);
    }

    private void onReminderTapped() {
        if (!views.reminder.isChecked() || Reminder.isAllowed(this)) {
            turnReminder(views.reminder.isChecked());
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            permission.launch(Manifest.permission.POST_NOTIFICATIONS);
        } else {
            explainBlocked();
        }
    }

    private void turnReminder(boolean on) {
        app.settings().setReminder(on);
        Reminder.schedule(app);
        showReminder();
    }

    private void explainBlocked() {
        showReminder();
        Intent open =
                new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                        .putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName());
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.reminder_blocked_title)
                .setMessage(R.string.reminder_blocked_body)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(
                        R.string.reminder_open_settings, (dialog, button) -> startActivity(open))
                .show();
    }

    /** A Spinner also calls its listener once when it is filled, which changes nothing here. */
    private record OnChoice(IntConsumer action) implements AdapterView.OnItemSelectedListener {
        @Override
        public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
            action.accept(position);
        }

        @Override
        public void onNothingSelected(AdapterView<?> parent) {}
    }
}
