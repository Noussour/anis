package io.github.noussour.anis.ui.prayer;

import android.os.Bundle;
import android.view.View;
import androidx.annotation.DrawableRes;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import io.github.noussour.anis.R;
import io.github.noussour.anis.databinding.ActivityRemindersBinding;
import io.github.noussour.anis.databinding.ViewSecondBinding;
import io.github.noussour.anis.domain.Call;
import io.github.noussour.anis.ui.Words;
import java.time.Duration;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/** How long before each prayer the phone reminds of it (FR-061). */
public class RemindersActivity extends NotifyingScreen {
    /** Minutes, 0 for no reminder. */
    private static final int[] LEADS = {0, 5, 10, 15, 20, 30, 45, 60};

    /** Sunrise is not a prayer. */
    private static final List<Call> PRAYERS =
            List.of(Call.FAJR, Call.DHUHR, Call.JUMUAH, Call.ASR, Call.MAGHRIB, Call.ISHA);

    private final Map<Call, ViewSecondBinding> rows = new EnumMap<>(Call.class);
    private ActivityRemindersBinding views;
    private ViewSecondBinding all;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        views = ActivityRemindersBinding.inflate(getLayoutInflater());
        show(views.getRoot(), views.toolbar);
        views.blocked.setOnClickListener(view -> openNotificationSettings());
        all = addRow(R.drawable.ic_alarm, getString(R.string.adhan_all), PRAYERS);
        for (Call call : PRAYERS) {
            rows.put(call, addRow(PrayerIcon.of(call), new Words(this).call(call), List.of(call)));
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        showChoices(); // The person may come back from the settings of the phone.
    }

    private ViewSecondBinding addRow(@DrawableRes int icon, String name, List<Call> calls) {
        ViewSecondBinding row = ViewSecondBinding.inflate(getLayoutInflater(), views.rows, true);
        row.icon.setImageResource(icon);
        row.title.setText(name);
        row.action.setVisibility(View.GONE);
        row.row.setOnClickListener(view -> choose(name, calls));
        return row;
    }

    @Override
    protected void showChoices() {
        int common = lead(PRAYERS);
        rows.forEach((call, row) -> row.caption.setText(words(lead(List.of(call)))));
        all.caption.setText(common < 0 ? getString(R.string.adhan_mixed) : words(common));
        boolean blocked = common != 0 && !Reminder.isAllowed(this);
        views.blocked.setVisibility(blocked ? View.VISIBLE : View.GONE);
    }

    /** The minutes that these prayers share, or -1. */
    private int lead(List<Call> calls) {
        int lead = app.settings().reminderLead(calls.get(0));
        for (Call call : calls) {
            if (app.settings().reminderLead(call) != lead) {
                return -1;
            }
        }
        return lead;
    }

    private String words(int lead) {
        return lead == 0
                ? getString(R.string.reminders_none)
                : getString(
                        R.string.reminders_lead,
                        new Words(this).duration(Duration.ofMinutes(lead)));
    }

    private void choose(String name, List<Call> calls) {
        String[] choices = new String[LEADS.length];
        int chosen = -1;
        for (int i = 0; i < LEADS.length; i++) {
            choices[i] = words(LEADS[i]);
            if (LEADS[i] == lead(calls)) {
                chosen = i;
            }
        }
        new MaterialAlertDialogBuilder(this)
                .setTitle(name)
                .setSingleChoiceItems(
                        choices,
                        chosen,
                        (dialog, position) -> {
                            dialog.dismiss();
                            remind(calls, LEADS[position]);
                        })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private void remind(List<Call> calls, int lead) {
        Runnable change =
                () -> {
                    for (Call call : calls) {
                        app.settings().setReminderLead(call, lead);
                    }
                    Reminder.schedule(app);
                };
        if (lead == 0) {
            change.run();
            showChoices();
        } else {
            ifAllowed(change);
        }
    }
}
