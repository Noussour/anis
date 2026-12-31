package io.github.noussour.anis.ui.prayer;

import android.Manifest;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.Nullable;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import io.github.noussour.anis.R;
import io.github.noussour.anis.domain.Call;
import io.github.noussour.anis.domain.CallMode;
import io.github.noussour.anis.ui.Screen;
import java.util.List;

/** A screen that turns notifications on. It asks for the permission then, never before. */
abstract class NotifyingScreen extends Screen {
    private ActivityResultLauncher<String> permission;
    private Runnable whenAllowed;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        permission =
                registerForActivityResult(
                        new ActivityResultContracts.RequestPermission(),
                        granted -> {
                            Runnable then = whenAllowed;
                            whenAllowed = null;
                            if (!granted) {
                                explainBlocked();
                            } else if (then != null) { // Null when the phone was turned meanwhile.
                                then.run();
                            }
                            showChoices();
                        });
    }

    /** Shows again what is on and what is off. */
    protected abstract void showChoices();

    protected final void ifAllowed(Runnable then) {
        if (Reminder.isAllowed(this)) {
            then.run();
            showChoices();
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            whenAllowed = then;
            app.settings().setNotificationsAsked();
            permission.launch(Manifest.permission.POST_NOTIFICATIONS);
        } else {
            explainBlocked();
            showChoices();
        }
    }

    protected final void setCallMode(Call call, CallMode mode) {
        Runnable change =
                () -> {
                    app.settings().setCallMode(call, mode);
                    Adhan.schedule(app);
                };
        if (mode == CallMode.OFF) {
            change.run();
            showChoices();
        } else {
            ifAllowed(change);
        }
    }

    /** 0 minutes for no reminder. */
    protected final void remind(List<Call> calls, int lead) {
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

    private void explainBlocked() {
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.reminder_blocked_title)
                .setMessage(R.string.reminder_blocked_body)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(
                        R.string.reminder_open_settings,
                        (dialog, button) -> openNotificationSettings())
                .show();
    }

    protected final void openNotificationSettings() {
        startActivity(
                new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                        .putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName()));
    }
}
