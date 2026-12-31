package io.github.noussour.anis.ui.prayer;

import android.view.View;
import androidx.core.view.ViewCompat;
import com.google.android.material.bottomsheet.BottomSheetBehavior;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.chip.Chip;
import io.github.noussour.anis.R;
import io.github.noussour.anis.data.Settings;
import io.github.noussour.anis.databinding.ItemLeadBinding;
import io.github.noussour.anis.databinding.SheetCallBinding;
import io.github.noussour.anis.domain.Call;
import io.github.noussour.anis.domain.CallMode;
import io.github.noussour.anis.ui.LargeText;
import io.github.noussour.anis.ui.Words;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;

/** Everything about the announcement of one prayer, over the times of the day (FR-066). */
final class CallSheet {
    private final NotifyingScreen screen;
    private final Settings settings;
    private final Call call;
    private final BottomSheetDialog dialog;
    private final SheetCallBinding views;
    private final Map<CallMode, MaterialButton> modes;

    CallSheet(NotifyingScreen screen, Settings settings, Call call, LocalTime time) {
        this.screen = screen;
        this.settings = settings;
        this.call = call;
        dialog = new BottomSheetDialog(screen);
        views = SheetCallBinding.inflate(dialog.getLayoutInflater());
        modes =
                Map.of(
                        CallMode.SOUND, views.sound,
                        CallMode.VIBRATE, views.vibrate,
                        CallMode.OFF, views.off);
        Words words = new Words(screen);
        views.icon.setImageResource(PrayerIcon.of(call));
        views.name.setText(words.call(call));
        views.time.setText(words.time(time));
        modes.forEach((mode, button) -> {
            button.setText(words.callMode(mode));
            button.setOnClickListener(view -> screen.setCallMode(call, mode));
        });
        LargeText.stack(views.modes);
        // Sunrise is the end of Fajr, not a prayer to get ready for.
        int reminders = call == Call.SUNRISE ? View.GONE : View.VISIBLE;
        views.leadTitle.setVisibility(reminders);
        views.leads.setVisibility(reminders);
        for (int lead : Reminder.LEADS) {
            Chip chip =
                    ItemLeadBinding.inflate(dialog.getLayoutInflater(), views.leads, false)
                            .getRoot();
            chip.setText(
                    lead == 0
                            ? screen.getString(R.string.reminders_none)
                            : screen.getString(R.string.duration_minutes, lead));
            chip.setTag(lead);
            chip.setOnClickListener(view -> screen.remind(List.of(call), lead));
            views.leads.addView(chip);
        }
        dialog.setContentView(views.getRoot());
        dialog.setTitle(words.call(call)); // For a screen reader.
        dialog.getBehavior().setSkipCollapsed(true);
        dialog.getBehavior().setState(BottomSheetBehavior.STATE_EXPANDED);
        ViewCompat.setAccessibilityHeading(views.name, true);
        showChoices();
        dialog.show();
    }

    /** What is saved, which is not always the last touch: the permission can be refused. */
    void showChoices() {
        modes.forEach((mode, button) -> button.setChecked(mode == settings.callMode(call)));
        for (int i = 0; i < views.leads.getChildCount(); i++) {
            Chip chip = (Chip) views.leads.getChildAt(i);
            chip.setChecked(chip.getTag().equals(settings.reminderLead(call)));
        }
    }

    void close() {
        dialog.dismiss();
    }
}
