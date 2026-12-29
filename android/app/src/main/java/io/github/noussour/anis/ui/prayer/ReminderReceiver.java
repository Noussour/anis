package io.github.noussour.anis.ui.prayer;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import io.github.noussour.anis.App;

/**
 * Wakes up for the alarms of the prayers. The system forgets alarms when the phone restarts, so it
 * also wakes up then, and when the clock, the language or the app changes.
 */
public class ReminderReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        String action = intent.getAction();
        if (action == null) {
            return;
        }
        App app = App.of(context);
        switch (action) {
            case Reminder.ACTION -> {
                if (app.settings().reminder()) {
                    Reminder.show(app);
                }
                Reminder.schedule(app);
            }
            case Adhan.ACTION -> {
                Adhan.show(app);
                Adhan.schedule(app);
            }
            case NextPrayer.ACTION -> NextPrayer.refresh(app);
            case Intent.ACTION_BOOT_COMPLETED,
                    Intent.ACTION_MY_PACKAGE_REPLACED,
                    Intent.ACTION_TIME_CHANGED,
                    Intent.ACTION_TIMEZONE_CHANGED,
                    Intent.ACTION_LOCALE_CHANGED ->
                    Alarms.schedule(app);
            default -> {}
        }
    }
}
