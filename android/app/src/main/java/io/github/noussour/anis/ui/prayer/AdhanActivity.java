package io.github.noussour.anis.ui.prayer;

import android.content.Intent;
import android.media.Ringtone;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Bundle;
import android.os.PowerManager;
import android.provider.Settings;
import android.view.View;
import androidx.annotation.DrawableRes;
import androidx.annotation.StringRes;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import io.github.noussour.anis.R;
import io.github.noussour.anis.databinding.ActivityAdhanBinding;
import io.github.noussour.anis.databinding.ItemCallBinding;
import io.github.noussour.anis.databinding.ViewSecondBinding;
import io.github.noussour.anis.domain.Call;
import io.github.noussour.anis.domain.CallMode;
import io.github.noussour.anis.ui.LargeText;
import io.github.noussour.anis.ui.Words;
import java.util.EnumMap;
import java.util.Map;
import java.util.function.Consumer;

/**
 * How each prayer is announced, with one tap for each choice (FR-062), and the next prayer among
 * the notifications (FR-063).
 */
public class AdhanActivity extends NotifyingScreen {
    private final Map<Call, ItemCallBinding> rows = new EnumMap<>(Call.class);
    private ActivityAdhanBinding views;
    private ItemCallBinding all;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        views = ActivityAdhanBinding.inflate(getLayoutInflater());
        show(views.getRoot(), views.toolbar);
        Words words = new Words(this);
        all = addRow(R.drawable.ic_bell, getString(R.string.adhan_all), this::setAll);
        for (Call call : Call.values()) {
            rows.put(
                    call,
                    addRow(PrayerIcon.of(call), words.call(call), mode -> setCallMode(call, mode)));
        }
        views.blocked.setOnClickListener(view -> openNotificationSettings());
        fill(views.sound, R.drawable.ic_sound, R.string.adhan_sound_title, R.string.adhan_change);
        views.sound.row.setOnClickListener(
                view -> startActivity(new Intent(this, AdhanSoundActivity.class)));
        views.reminders.icon.setImageResource(R.drawable.ic_alarm);
        views.reminders.title.setText(R.string.reminders_title);
        views.reminders.caption.setVisibility(View.GONE);
        views.reminders.action.setText(R.string.reader_open);
        views.reminders.row.setOnClickListener(
                view -> startActivity(new Intent(this, RemindersActivity.class)));
        fill(views.battery, R.drawable.ic_clock, R.string.battery_title, R.string.battery_action);
        views.battery.caption.setText(R.string.battery_why);
        views.battery.row.setOnClickListener(view -> explainBattery());
        views.next.setOnClickListener(view -> turnNext(views.next.isChecked()));
    }

    @Override
    protected void onResume() {
        super.onResume();
        showChoices(); // The person may come back from the settings of the phone.
        NextPrayer.refresh(app);
    }

    private ItemCallBinding addRow(@DrawableRes int icon, String name, Consumer<CallMode> choose) {
        ItemCallBinding row = ItemCallBinding.inflate(getLayoutInflater(), views.calls, true);
        row.icon.setImageResource(icon);
        row.name.setText(name);
        LargeText.stack(row.row);
        for (CallMode mode : CallMode.values()) {
            MaterialButton button = button(row, mode);
            button.setContentDescription(
                    getString(R.string.adhan_state, name, new Words(this).callMode(mode)));
            button.setOnClickListener(view -> choose.accept(mode));
        }
        return row;
    }

    private static MaterialButton button(ItemCallBinding row, CallMode mode) {
        return switch (mode) {
            case SOUND -> row.sound;
            case VIBRATE -> row.vibrate;
            case OFF -> row.off;
        };
    }

    private static void fill(
            ViewSecondBinding line,
            @DrawableRes int icon,
            @StringRes int title,
            @StringRes int action) {
        line.icon.setImageResource(icon);
        line.title.setText(title);
        line.action.setText(action);
    }

    /** Sunrise is not a prayer, so it keeps its own choice. */
    private void setAll(CallMode mode) {
        Runnable change =
                () -> {
                    for (Call call : Call.values()) {
                        if (call != Call.SUNRISE) {
                            app.settings().setCallMode(call, mode);
                        }
                    }
                    Adhan.schedule(app);
                };
        if (mode == CallMode.OFF) {
            change.run();
            showChoices();
        } else {
            ifAllowed(change);
        }
    }

    @Override
    protected void showChoices() {
        CallMode common = app.settings().callMode(Call.FAJR);
        boolean anyCall = false;
        boolean anySound = false;
        for (Map.Entry<Call, ItemCallBinding> row : rows.entrySet()) {
            CallMode mode = app.settings().callMode(row.getKey());
            show(row.getValue(), mode);
            anyCall |= mode != CallMode.OFF;
            anySound |= mode == CallMode.SOUND;
            if (row.getKey() != Call.SUNRISE && mode != common) {
                common = null;
            }
        }
        show(all, common);
        boolean next = app.settings().nextPrayerShown();
        boolean allowed = Reminder.isAllowed(this);
        views.next.setChecked(next && allowed);
        views.blocked.setVisibility((anyCall || next) && !allowed ? View.VISIBLE : View.GONE);
        views.sound.getRoot().setVisibility(anySound ? View.VISIBLE : View.GONE);
        PowerManager power = getSystemService(PowerManager.class);
        boolean mayBeLate = !power.isIgnoringBatteryOptimizations(getPackageName());
        views.battery.getRoot().setVisibility(anyCall && mayBeLate ? View.VISIBLE : View.GONE);
        if (anySound) {
            showSound();
        }
    }

    /** {@code mode} is null when the prayers have different ones. */
    private void show(ItemCallBinding row, CallMode mode) {
        if (mode == null) {
            row.modes.clearChecked();
            row.state.setText(R.string.adhan_mixed);
        } else {
            row.modes.check(button(row, mode).getId());
            row.state.setText(new Words(this).callMode(mode));
        }
    }

    private void showSound() {
        String voice = app.settings().callVoice();
        if (voice != null) {
            views.sound.caption.setText(new Words(this).voice(app.voices().voice(voice)));
            views.sound.caption.setVisibility(View.VISIBLE);
            return;
        }
        load(
                () -> {
                    Ringtone sound = RingtoneManager.getRingtone(app, Adhan.sound(app, Call.ASR));
                    return sound == null ? "" : sound.getTitle(this);
                },
                name -> {
                    views.sound.caption.setText(name);
                    views.sound.caption.setVisibility(name.isEmpty() ? View.GONE : View.VISIBLE);
                });
    }

    private void turnNext(boolean on) {
        Runnable change =
                () -> {
                    app.settings().setNextPrayerShown(on);
                    NextPrayer.refresh(app);
                };
        if (on) {
            ifAllowed(change);
        } else {
            change.run();
        }
    }

    /** Shown only to a person who asked for the adhan, and never by itself. */
    private void explainBattery() {
        Intent open =
                new Intent(
                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.fromParts("package", getPackageName(), null));
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.battery_title)
                .setMessage(R.string.battery_steps)
                .setNegativeButton(R.string.battery_later, null)
                .setPositiveButton(
                        R.string.reminder_open_settings, (dialog, button) -> startActivity(open))
                .show();
    }
}
